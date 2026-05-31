package com.pixellab.util;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;

/**
 * Maps a click on a scaled {@link ImageView} to exact ARGB/RGB from the underlying image.
 */
public final class ImageViewPixelPicker {

    private ImageViewPixelPicker() {}

    /**
     * @param view  the image view that received the click
     * @param image the image currently shown (same pixels as on screen)
     * @param sceneX scene X from {@code MouseEvent.getSceneX()}
     * @param sceneY scene Y from {@code MouseEvent.getSceneY()}
     * @return {r,g,b} 0–255 or null if outside the image
     */
    public static int[] pickRgb(ImageView view, Image image, double sceneX, double sceneY) {
        if (view == null || image == null) {
            return null;
        }
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        if (w <= 0 || h <= 0) {
            return null;
        }

        Point2D local = view.sceneToLocal(sceneX, sceneY);
        if (local == null) {
            return null;
        }

        Bounds bounds = view.getBoundsInLocal();
        double viewW = bounds.getWidth();
        double viewH = bounds.getHeight();
        if (viewW <= 0 || viewH <= 0) {
            return null;
        }

        double scale = Math.min(viewW / w, viewH / h);
        double dispW = w * scale;
        double dispH = h * scale;
        double offsetX = bounds.getMinX() + (viewW - dispW) * 0.5;
        double offsetY = bounds.getMinY() + (viewH - dispH) * 0.5;

        double ix = (local.getX() - offsetX) / scale;
        double iy = (local.getY() - offsetY) / scale;
        if (ix < 0 || iy < 0 || ix >= w || iy >= h) {
            return null;
        }

        int x = clamp((int) Math.floor(ix + 0.5), 0, w - 1);
        int y = clamp((int) Math.floor(iy + 0.5), 0, h - 1);

        PixelReader reader = image.getPixelReader();
        if (reader == null) {
            return null;
        }
        return argbToRgb(reader.getArgb(x, y));
    }

    /** Same as {@link #pickRgb} but reads directly from an ARGB buffer (width × height). */
    public static int[] pickRgbFromBuffer(int[] argbPixels, int width, int height,
            ImageView view, double sceneX, double sceneY) {
        if (argbPixels == null || view == null || width <= 0 || height <= 0) {
            return null;
        }
        Point2D local = view.sceneToLocal(sceneX, sceneY);
        if (local == null) {
            return null;
        }

        Bounds bounds = view.getBoundsInLocal();
        double viewW = bounds.getWidth();
        double viewH = bounds.getHeight();
        if (viewW <= 0 || viewH <= 0) {
            return null;
        }

        double scale = Math.min(viewW / width, viewH / height);
        double dispW = width * scale;
        double dispH = height * scale;
        double offsetX = bounds.getMinX() + (viewW - dispW) * 0.5;
        double offsetY = bounds.getMinY() + (viewH - dispH) * 0.5;

        double ix = (local.getX() - offsetX) / scale;
        double iy = (local.getY() - offsetY) / scale;
        if (ix < 0 || iy < 0 || ix >= width || iy >= height) {
            return null;
        }

        int x = clamp((int) Math.floor(ix + 0.5), 0, width - 1);
        int y = clamp((int) Math.floor(iy + 0.5), 0, height - 1);
        return argbToRgb(argbPixels[y * width + x]);
    }

    private static int[] argbToRgb(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        if (a > 0 && a < 255) {
            r = unpremultiply(r, a);
            g = unpremultiply(g, a);
            b = unpremultiply(b, a);
        }
        return new int[] {r, g, b};
    }

    private static int unpremultiply(int channel, int alpha) {
        return Math.min(255, (channel * 255 + alpha / 2) / alpha);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
