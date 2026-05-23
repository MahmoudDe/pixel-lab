package com.pixellab.service;

import com.pixellab.model.ChannelAdjustment;
import com.pixellab.model.ColorSpaceType;
import com.pixellab.model.ImageRaster;

import java.util.stream.IntStream;

/**
 * Applies channel edits and palette reduction on a pixel snapshot (parallel, buffered).
 */
public final class ImageProcessingService {

    private int[] workBuffer = new int[0];

    public int[] apply(
            ImageRaster source,
            ColorSpaceType space,
            ChannelAdjustment[] adjustments,
            int paletteColors) {

        int[] in = source.pixels();
        int[] out = ensureBuffer(in.length);

        if (isIdentity(adjustments, paletteColors)) {
            System.arraycopy(in, 0, out, 0, in.length);
            return out;
        }

        int channels = space.channelCount();
        boolean quantize = paletteColors > 0 && paletteColors < 256;

        IntStream.range(0, in.length).parallel().forEach(i -> {
            int argb = in[i];
            int a = (argb >> 24) & 0xFF;
            int r = (argb >> 16) & 0xFF;
            int g = (argb >> 8) & 0xFF;
            int b = argb & 0xFF;

            double[] components = ColorSpaceMath.fromRgb(r, g, b, space);
            for (int c = 0; c < channels && c < components.length; c++) {
                ChannelAdjustment adj = c < adjustments.length ? adjustments[c] : ChannelAdjustment.full();
                if (!adj.enabled()) {
                    components[c] = neutralChannel(space, c);
                } else {
                    components[c] *= adj.gain();
                    components[c] = ColorSpaceMath.clampChannel(space, c, components[c]);
                }
            }

            int[] rgb = ColorSpaceMath.toRgb(components, space);
            if (quantize) {
                rgb = quantize(rgb, paletteColors);
            }
            out[i] = (a << 24) | (rgb[0] << 16) | (rgb[1] << 8) | rgb[2];
        });
        return out;
    }

    private int[] ensureBuffer(int length) {
        if (workBuffer.length != length) {
            workBuffer = new int[length];
        }
        return workBuffer;
    }

    private static boolean isIdentity(ChannelAdjustment[] adjustments, int paletteColors) {
        if (paletteColors >= 256) {
            for (ChannelAdjustment adj : adjustments) {
                if (!adj.enabled() || adj.gain() < 0.999) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    private static double neutralChannel(ColorSpaceType space, int channel) {
        return switch (space) {
            case RGB, YUV, YCBCR -> 0;
            case CMYK -> channel == 3 ? 100 : 0;
            case HSV -> 0;
            case LAB -> channel == 0 ? 0 : 0;
        };
    }

    private static int[] quantize(int[] rgb, int paletteColors) {
        int levels = Math.max(2, (int) Math.round(Math.cbrt(paletteColors)));
        int step = Math.max(1, 256 / levels);
        return new int[] {
                quantizeChannel(rgb[0], step),
                quantizeChannel(rgb[1], step),
                quantizeChannel(rgb[2], step)
        };
    }

    private static int quantizeChannel(int value, int step) {
        int q = (value / step) * step + step / 2;
        return Math.min(255, Math.max(0, q));
    }
}
