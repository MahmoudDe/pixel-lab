package com.pixellab.service;

import com.pixellab.model.ColorSpaceType;

/**
 * Converts between color spaces; implement formulas here for requirements 2–5.
 */
public interface ColorSpaceConverter {

    double[] toRgb(double[] components, ColorSpaceType from);

    double[] fromRgb(double[] rgb, ColorSpaceType to);

    String format(ColorSpaceType space, double[] components);
}
