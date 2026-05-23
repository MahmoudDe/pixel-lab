package com.pixellab.service;

import com.pixellab.model.ColorSpaceType;

import java.util.Locale;

/** Formats a picked RGB pixel across all assignment color spaces. */
public final class ColorValueFormatter {

    private ColorValueFormatter() {}

    public static String formatAll(int r, int g, int b) {
        StringBuilder sb = new StringBuilder();
        for (ColorSpaceType type : ColorSpaceType.values()) {
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            sb.append(format(type, r, g, b));
        }
        return sb.toString();
    }

    public static String format(ColorSpaceType type, int r, int g, int b) {
        double[] c = ColorSpaceMath.fromRgb(r, g, b, type);
        return switch (type) {
            case RGB -> String.format(Locale.ROOT, "RGB → (%d, %d, %d)", r, g, b);
            case CMYK -> String.format(Locale.ROOT,
                    "CMYK → (%.0f, %.0f, %.0f, %.0f)", c[0], c[1], c[2], c[3]);
            case HSV -> String.format(Locale.ROOT,
                    "HSV → (%.0f, %.0f%%, %.0f%%)", c[0], c[1], c[2]);
            case YUV -> String.format(Locale.ROOT,
                    "YUV → (%.0f, %.0f, %.0f)", c[0], c[1], c[2]);
            case LAB -> String.format(Locale.ROOT,
                    "LAB → (%.0f, %.0f, %.0f)", c[0], c[1], c[2]);
            case YCBCR -> String.format(Locale.ROOT,
                    "YCbCr → (%.0f, %.0f, %.0f)", c[0], c[1], c[2]);
        };
    }
}
