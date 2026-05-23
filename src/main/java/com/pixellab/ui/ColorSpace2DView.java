package com.pixellab.ui;

import com.pixellab.model.ColorSpaceType;
import com.pixellab.service.ColorSpaceMath;
import com.pixellab.theme.AppColors;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * 2D slice of the active color space; click to pick a color.
 */
public final class ColorSpace2DView extends Canvas {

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
            int[] rgb = mapClick(e.getX(), e.getY());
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
        this.pickedR = r;
        this.pickedG = g;
        this.pickedB = b;
        redraw();
    }

    public void redraw() {
        GraphicsContext gc = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        gc.setFill(Color.web(AppColors.toHex(AppColors.SURFACE_ELEVATED)));
        gc.fillRect(0, 0, w, h);

        int steps = 48;
        for (int y = 0; y < steps; y++) {
            for (int x = 0; x < steps; x++) {
                double u = x / (double) (steps - 1);
                double v = y / (double) (steps - 1);
                int[] rgb = sampleAt(u, v);
                gc.setFill(Color.rgb(rgb[0], rgb[1], rgb[2]));
                gc.fillRect(u * w, v * h, w / steps + 1, h / steps + 1);
            }
        }

        double[] c = ColorSpaceMath.fromRgb(pickedR, pickedG, pickedB, space);
        double px = componentToU(c, 0) * w;
        double py = componentToV(c, 1) * h;
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(2);
        gc.strokeOval(px - 5, py - 5, 10, 10);
        gc.setStroke(Color.BLACK);
        gc.setLineWidth(1);
        gc.strokeOval(px - 5, py - 5, 10, 10);
    }

    private int[] mapClick(double x, double y) {
        double u = Math.max(0, Math.min(1, x / getWidth()));
        double v = Math.max(0, Math.min(1, y / getHeight()));
        return sampleAt(u, v);
    }

    private int[] sampleAt(double u, double v) {
        return switch (space) {
            case RGB -> new int[] {
                    (int) (u * 255), (int) (v * 255), (pickedB & 0xFF)
            };
            case HSV -> ColorSpaceMath.toRgb(new double[] {
                    u * 360, v * 100, Math.max(pickedB / 255.0 * 100, 50)
            }, ColorSpaceType.HSV);
            case CMYK -> ColorSpaceMath.toRgb(new double[] {
                    u * 100, v * 100, 0, 0
            }, ColorSpaceType.CMYK);
            default -> {
                double[] comps = ColorSpaceMath.fromRgb(pickedR, pickedG, pickedB, space);
                comps[0] = u * maxFor(space, 0);
                comps[1] = v * maxFor(space, 1);
                yield ColorSpaceMath.toRgb(comps, space);
            }
        };
    }

    private static double maxFor(ColorSpaceType space, int ch) {
        return switch (space) {
            case RGB, YUV, YCBCR -> 255;
            case CMYK, HSV -> ch == 0 && space == ColorSpaceType.HSV ? 360 : 100;
            case LAB -> ch == 0 ? 100 : 127;
        };
    }

    private double componentToU(double[] c, int index) {
        double max = maxFor(space, index);
        double min = (space == ColorSpaceType.LAB && index > 0) ? -128 : 0;
        return (c[index] - min) / (max - min);
    }

    private double componentToV(double[] c, int index) {
        return componentToU(c, index);
    }
}
