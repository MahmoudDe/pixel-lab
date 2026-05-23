package com.pixellab.service;

import com.pixellab.model.ColorSpaceType;
import com.pixellab.model.ImageRaster;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

/**
 * Builds grayscale previews for each channel of the active color space.
 */
public final class ChannelPreviewService {

    public Image[] buildPreviews(ImageRaster raster, ColorSpaceType space) {
        int w = raster.width();
        int h = raster.height();
        int channels = space.channelCount();
        Image[] images = new Image[channels];
        int[] src = raster.pixels();

        for (int ch = 0; ch < channels; ch++) {
            int[] gray = new int[src.length];
            for (int i = 0; i < src.length; i++) {
                int argb = src[i];
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                double[] components = ColorSpaceMath.fromRgb(r, g, b, space);
                int level = toGrayLevel(components[ch], space, ch);
                gray[i] = (0xFF << 24) | (level << 16) | (level << 8) | level;
            }
            WritableImage img = new WritableImage(w, h);
            img.getPixelWriter().setPixels(
                    0, 0, w, h, PixelFormat.getIntArgbInstance(), gray, 0, w);
            images[ch] = img;
        }
        return images;
    }

    private static int toGrayLevel(double value, ColorSpaceType space, int channel) {
        double max = switch (space) {
            case RGB, YUV, YCBCR -> 255;
            case CMYK, HSV -> channel == 0 && space == ColorSpaceType.HSV ? 360 : 100;
            case LAB -> channel == 0 ? 100 : 255;
        };
        if (space == ColorSpaceType.LAB && channel > 0) {
            value += 128;
            max = 255;
        }
        int level = (int) Math.round((value / max) * 255);
        return Math.min(255, Math.max(0, level));
    }
}
