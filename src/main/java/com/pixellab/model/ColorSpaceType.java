package com.pixellab.model;

/**
 * Color spaces required by the assignment; extend converters per type.
 */
public enum ColorSpaceType {
    RGB("R", "G", "B"),
    CMYK("C", "M", "Y", "K"),
    HSV("H", "S", "V"),
    YUV("Y", "U", "V"),
    LAB("L", "A", "B"),
    YCBCR("Y", "Cb", "Cr");

    private final String[] channelLabels;

    ColorSpaceType(String... channelLabels) {
        this.channelLabels = channelLabels;
    }

    public String[] channelLabels() {
        return channelLabels.clone();
    }

    public int channelCount() {
        return channelLabels.length;
    }

    /** Label shown in the color-space dropdown. */
    public String displayName() {
        return switch (this) {
            case YCBCR -> "YCbCr";
            default -> name();
        };
    }
}
