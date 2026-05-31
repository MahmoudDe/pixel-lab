package com.pixellab.ui;

import com.pixellab.model.ColorSpaceType;
import com.pixellab.service.ColorSpaceMath;
import com.pixellab.theme.AppColors;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * 2D slice of the active color space; click to pick a color at exact (u, v).
 */
public final class ColorSpace2DView extends Canvas {

    private static final int GRID_STEPS = 96;

    private ColorSpaceType space = ColorSpaceType.RGB;
    private int pickedR = 128;
    private int pickedG = 128;
    private int pickedB = 128;
    private PickListener listener;

    @FunctionalInterface
    public interface PickListener {
        void onPick(int r, int g, int b);
    }

    public ColorSpace2DView(double width, double height) {
        super(width, height);
        setOnMouseClicked(e -> {
            double u = clamp01(e.getX() / Math.max(1, getWidth()));
            double v = clamp01(e.getY() / Math.max(1, getHeight()));
            int[] rgb = sampleAt(u, v);
            pickedR = rgb[0];
            pickedG = rgb[1];
            pickedB = rgb[2];
            redraw();
            if (listener != null) {
                listener.onPick(pickedR, pickedG, pickedB);
            }
        });
        redraw();
    }

    public void setPickListener(PickListener listener) {
        this.listener = listener;
    }

    public void setColorSpace(ColorSpaceType space) {
        this.space = space;
        redraw();
    }

    public void setRgb(int r, int g, int b) {
        this.pickedR = clamp8(r);
        this.pickedG = clamp8(g);
        this.pickedB = clamp8(b);
        redraw();
    }

    public void redraw() {
        GraphicsContext gc = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        gc.setFill(Color.web(AppColors.toHex(AppColors.SURFACE_ELEVATED)));
        gc.fillRect(0, 0, w, h);

        int steps = GRID_STEPS;
        double cellW = w / steps;
        double cellH = h / steps;
        for (int y = 0; y < steps; y++) {
            for (int x = 0; x < steps; x++) {
                double u = (x + 0.5) / steps;
                double v = (y + 0.5) / steps;
                int[] rgb = sampleAt(u, v);
                gc.setFill(Color.rgb(rgb[0], rgb[1], rgb[2]));
                gc.fillRect(x * cellW, y * cellH, cellW + 1, cellH + 1);
            }
        }

        double[] c = ColorSpaceMath.fromRgb(pickedR, pickedG, pickedB, space);
        double px = componentToNormalized(c, 0) * w;
        double py = componentToNormalized(c, 1) * h;
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(2);
        gc.strokeOval(px - 5, py - 5, 10, 10);
        gc.setStroke(Color.BLACK);
        gc.setLineWidth(1);
        gc.strokeOval(px - 5, py - 5, 10, 10);
    }

    private int[] sampleAt(double u, double v) {
        u = clamp01(u);
        v = clamp01(v);
        return switch (space) {
            case RGB -> new int[] {
                    clamp8(Math.round(u * 255.0)),
                    clamp8(Math.round(v * 255.0)),
                    pickedB
            };
            case HSV -> ColorSpaceMath.toRgb(new double[] {
                    u * 360.0,
                    v * 100.0,
                    componentForSlice(ColorSpaceType.HSV, 2)
            }, ColorSpaceType.HSV);
            case CMYK -> ColorSpaceMath.toRgb(new double[] {
                    u * 100.0,
                    v * 100.0,
                    0,
                    0
            }, ColorSpaceType.CMYK);
            default -> {
                double[] comps = ColorSpaceMath.fromRgb(pickedR, pickedG, pickedB, space);
                comps[0] = u * maxFor(space, 0);
                comps[1] = v * maxFor(space, 1);
                yield ColorSpaceMath.toRgb(comps, space);
            }
        };
    }

    /** Third-axis value for 2D slice (B in RGB, V in HSV, etc.). */
    private double componentForSlice(ColorSpaceType space, int channelIndex) {
        double[] current = ColorSpaceMath.fromRgb(pickedR, pickedG, pickedB, space);
        if (channelIndex < current.length) {
            return current[channelIndex];
        }
        return maxFor(space, channelIndex) * 0.5;
    }

    private static double maxFor(ColorSpaceType space, int ch) {
        return switch (space) {
            case RGB, YUV, YCBCR -> 255;
            case CMYK -> 100;
            case HSV -> ch == 0 ? 360 : 100;
            case LAB -> ch == 0 ? 100 : 127;
        };
    }

    private double componentToNormalized(double[] c, int index) {
        double max = maxFor(space, index);
        double min = (space == ColorSpaceType.LAB && index > 0) ? -128 : 0;
        return clamp01((c[index] - min) / (max - min));
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static int clamp8(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static int clamp8(long v) {
        return clamp8((int) v);
    }
}
