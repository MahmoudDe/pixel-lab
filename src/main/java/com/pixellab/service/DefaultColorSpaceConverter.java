package com.pixellab.service;

import com.pixellab.model.ColorSpaceType;

import java.util.Locale;

/**
 * Placeholder converter — RGB pass-through until you add real transforms.
 */
public final class DefaultColorSpaceConverter implements ColorSpaceConverter {

    @Override
    public double[] toRgb(double[] components, ColorSpaceType from) {
        if (from == ColorSpaceType.RGB && components.length >= 3) {
            return components.clone();
        }
        return new double[] {0, 0, 0};
    }

    @Override
    public double[] fromRgb(double[] rgb, ColorSpaceType to) {
        if (to == ColorSpaceType.RGB && rgb.length >= 3) {
            return rgb.clone();
        }
        return new double[] {0, 0, 0};
    }

    @Override
    public String format(ColorSpaceType space, double[] components) {
        StringBuilder sb = new StringBuilder(space.name()).append(" → (");
        for (int i = 0; i < components.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(String.format(Locale.ROOT, "%.0f", components[i]));
        }
        sb.append(')');
        return sb.toString();
    }
}
