package com.pixellab.service;

import com.pixellab.model.ColorSpaceType;

/**
 * RGB-centric color space conversions. Components use assignment ranges:
 * RGB 0–255, CMYK 0–100, HSV H 0–360 / S,V 0–100, YUV & YCbCr 0–255, LAB L 0–100 / a,b ~ -128–127.
 */
public final class ColorSpaceMath {

    private ColorSpaceMath() {}

    public static double[] fromRgb(int r, int g, int b, ColorSpaceType space) {
        return switch (space) {
            case RGB -> new double[] {r, g, b};
            case CMYK -> rgbToCmyk(r, g, b);
            case HSV -> rgbToHsv(r, g, b);
            case YUV -> rgbToYuv(r, g, b);
            case LAB -> rgbToLab(r, g, b);
            case YCBCR -> rgbToYcbcr(r, g, b);
        };
    }

    public static int[] toRgb(double[] c, ColorSpaceType space) {
        return switch (space) {
            case RGB -> clampRgb(c);
            case CMYK -> cmykToRgb(c);
            case HSV -> hsvToRgb(c);
            case YUV -> yuvToRgb(c);
            case LAB -> labToRgb(c);
            case YCBCR -> ycbcrToRgb(c);
        };
    }

    private static double[] rgbToCmyk(int r, int g, int b) {
        double rd = r / 255.0;
        double gd = g / 255.0;
        double bd = b / 255.0;
        double k = 1.0 - Math.max(rd, Math.max(gd, bd));
        if (k >= 1.0 - 1e-6) {
            return new double[] {0, 0, 0, 100};
        }
        double c = (1.0 - rd - k) / (1.0 - k);
        double m = (1.0 - gd - k) / (1.0 - k);
        double y = (1.0 - bd - k) / (1.0 - k);
        return new double[] {c * 100, m * 100, y * 100, k * 100};
    }

    private static int[] cmykToRgb(double[] c) {
        double cyan = clamp(c[0], 0, 100) / 100.0;
        double magenta = clamp(c[1], 0, 100) / 100.0;
        double yellow = clamp(c[2], 0, 100) / 100.0;
        double key = clamp(c[3], 0, 100) / 100.0;
        int r = (int) Math.round(255 * (1 - cyan) * (1 - key));
        int g = (int) Math.round(255 * (1 - magenta) * (1 - key));
        int b = (int) Math.round(255 * (1 - yellow) * (1 - key));
        return clampRgb(new double[] {r, g, b});
    }

    private static double[] rgbToHsv(int r, int g, int b) {
        double rd = r / 255.0;
        double gd = g / 255.0;
        double bd = b / 255.0;
        double max = Math.max(rd, Math.max(gd, bd));
        double min = Math.min(rd, Math.min(gd, bd));
        double delta = max - min;
        double h;
        if (delta < 1e-6) {
            h = 0;
        } else if (max == rd) {
            h = 60 * (((gd - bd) / delta) % 6);
        } else if (max == gd) {
            h = 60 * (((bd - rd) / delta) + 2);
        } else {
            h = 60 * (((rd - gd) / delta) + 4);
        }
        if (h < 0) {
            h += 360;
        }
        double s = max < 1e-6 ? 0 : (delta / max) * 100;
        double v = max * 100;
        return new double[] {h, s, v};
    }

    private static int[] hsvToRgb(double[] c) {
        double h = clamp(c[0], 0, 360);
        double s = clamp(c[1], 0, 100) / 100.0;
        double v = clamp(c[2], 0, 100) / 100.0;
        double cVal = v * s;
        double x = cVal * (1 - Math.abs((h / 60.0) % 2 - 1));
        double m = v - cVal;
        double rp;
        double gp;
        double bp;
        if (h < 60) {
            rp = cVal; gp = x; bp = 0;
        } else if (h < 120) {
            rp = x; gp = cVal; bp = 0;
        } else if (h < 180) {
            rp = 0; gp = cVal; bp = x;
        } else if (h < 240) {
            rp = 0; gp = x; bp = cVal;
        } else if (h < 300) {
            rp = x; gp = 0; bp = cVal;
        } else {
            rp = cVal; gp = 0; bp = x;
        }
        return clampRgb(new double[] {
                (rp + m) * 255, (gp + m) * 255, (bp + m) * 255
        });
    }

    private static double[] rgbToYuv(int r, int g, int b) {
        double y = 0.299 * r + 0.587 * g + 0.114 * b;
        double u = -0.14713 * r - 0.28886 * g + 0.436 * b + 128;
        double v = 0.615 * r - 0.51499 * g - 0.10001 * b + 128;
        return new double[] {y, u, v};
    }

    private static int[] yuvToRgb(double[] c) {
        double y = c[0];
        double u = c[1];
        double v = c[2];
        int r = (int) Math.round(y + 1.13983 * (v - 128));
        int g = (int) Math.round(y - 0.39465 * (u - 128) - 0.58060 * (v - 128));
        int b = (int) Math.round(y + 2.03211 * (u - 128));
        return clampRgb(new double[] {r, g, b});
    }

    private static double[] rgbToYcbcr(int r, int g, int b) {
        double y = 0.299 * r + 0.587 * g + 0.114 * b;
        double cb = 128 - 0.168736 * r - 0.331264 * g + 0.5 * b;
        double cr = 128 + 0.5 * r - 0.418688 * g - 0.081312 * b;
        return new double[] {y, cb, cr};
    }

    private static int[] ycbcrToRgb(double[] c) {
        double y = c[0];
        double cb = c[1];
        double cr = c[2];
        int r = (int) Math.round(y + 1.402 * (cr - 128));
        int g = (int) Math.round(y - 0.344136 * (cb - 128) - 0.714136 * (cr - 128));
        int b = (int) Math.round(y + 1.772 * (cb - 128));
        return clampRgb(new double[] {r, g, b});
    }

    private static double[] rgbToLab(int r, int g, int b) {
        double sr = pivot(r / 255.0);
        double sg = pivot(g / 255.0);
        double sb = pivot(b / 255.0);
        double x = (0.4124564 * sr + 0.3575761 * sg + 0.1804375 * sb) / 0.95047;
        double y = (0.2126729 * sr + 0.7151522 * sg + 0.0721750 * sb) / 1.00000;
        double z = (0.0193339 * sr + 0.1191920 * sg + 0.9503041 * sb) / 1.08883;
        double fx = pivotLab(x);
        double fy = pivotLab(y);
        double fz = pivotLab(z);
        double l = 116 * fy - 16;
        double a = 500 * (fx - fy);
        double bStar = 200 * (fy - fz);
        return new double[] {l, a, bStar};
    }

    private static int[] labToRgb(double[] c) {
        double l = c[0];
        double a = c[1];
        double bStar = c[2];
        double fy = (l + 16) / 116.0;
        double fx = a / 500.0 + fy;
        double fz = fy - bStar / 200.0;
        double x = 0.95047 * invPivotLab(fx);
        double y = 1.00000 * invPivotLab(fy);
        double z = 1.08883 * invPivotLab(fz);
        double sr = 3.2404542 * x - 1.5371385 * y - 0.4985314 * z;
        double sg = -0.9692660 * x + 1.8760108 * y + 0.0415560 * z;
        double sb = 0.0556434 * x - 0.2040259 * y + 1.0572252 * z;
        return clampRgb(new double[] {
                invPivot(sr) * 255, invPivot(sg) * 255, invPivot(sb) * 255
        });
    }

    private static double pivot(double n) {
        return n > 0.04045 ? Math.pow((n + 0.055) / 1.055, 2.4) : n / 12.92;
    }

    private static double invPivot(double n) {
        return n > 0.0031308 ? 1.055 * Math.pow(n, 1 / 2.4) - 0.055 : 12.92 * n;
    }

    private static double pivotLab(double n) {
        return n > 0.008856 ? Math.cbrt(n) : (7.787 * n) + (16.0 / 116.0);
    }

    private static double invPivotLab(double n) {
        double n3 = n * n * n;
        return n3 > 0.008856 ? n3 : (n - 16.0 / 116.0) / 7.787;
    }

    private static int[] clampRgb(double[] rgb) {
        return new int[] {
                (int) clamp(rgb[0], 0, 255),
                (int) clamp(rgb[1], 0, 255),
                (int) clamp(rgb[2], 0, 255)
        };
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    public static double clampChannel(ColorSpaceType space, int channelIndex, double value) {
        return switch (space) {
            case RGB, YUV, YCBCR -> clamp(value, 0, 255);
            case CMYK, HSV -> channelIndex == 0 && space == ColorSpaceType.HSV
                    ? clamp(value, 0, 360)
                    : clamp(value, 0, 100);
            case LAB -> channelIndex == 0 ? clamp(value, 0, 100) : clamp(value, -128, 127);
        };
    }
}
