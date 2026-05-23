package com.pixellab.service;

import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.Image;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Saves the current display image to disk (requirement 10).
 */
public final class ImageExportService {

    public void save(Image image, File destination) throws IOException {
        if (image == null || destination == null) {
            throw new IllegalArgumentException("image and destination are required");
        }
        BufferedImage buffered = SwingFXUtils.fromFXImage(image, null);
        if (buffered == null) {
            throw new IOException("Could not convert image for export");
        }
        String name = destination.getName().toLowerCase();
        String format = name.endsWith(".png") ? "png" : "jpg";
        ImageIO.write(buffered, format, destination);
    }
}
