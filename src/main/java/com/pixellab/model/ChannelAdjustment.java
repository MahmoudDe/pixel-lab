package com.pixellab.model;

/**
 * Per-channel gain (0–1) and on/off state for the active color space.
 */
public record ChannelAdjustment(double gain, boolean enabled) {

    public static ChannelAdjustment full() {
        return new ChannelAdjustment(1.0, true);
    }
}
