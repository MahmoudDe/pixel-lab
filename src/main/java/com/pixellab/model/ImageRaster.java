package com.pixellab.model;

import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**
 * Immutable snapshot of image pixels (ARGB) for non-destructive edits.
 */
public final class ImageRaster {

    private final int width;
    private final int height;
    private final int[] argb;

    private ImageRaster(int width, int height, int[] argb) {
        this.width = width;
        this.height = height;
        this.argb = argb;
    }

    public static ImageRaster fromImage(Image image) {
        if (image == null) {
            throw new IllegalArgumentException("image is null");
        }
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        if (w <= 0 || h <= 0) {
            throw new IllegalStateException("image dimensions not ready");
        }
        PixelReader reader = image.getPixelReader();
        if (reader == null) {
            throw new IllegalStateException("no pixel reader");
        }
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                pixels[y * w + x] = reader.getArgb(x, y);
            }
        }
        return new ImageRaster(w, h, pixels);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** Internal buffer; do not mutate. */
    public int[] pixels() {
        return argb;
    }

    public int[] copyPixels() {
        return argb.clone();
    }

    public Image toImage(int[] processed) {
        if (processed.length != argb.length) {
            throw new IllegalArgumentException("pixel buffer size mismatch");
        }
        WritableImage image = new WritableImage(width, height);
        writePixels(image.getPixelWriter(), processed);
        return image;
    }

    public void writePixels(PixelWriter writer, int[] processed) {
        writer.setPixels(
                0, 0, width, height,
                PixelFormat.getIntArgbInstance(),
                processed, 0, width);
    }
}
