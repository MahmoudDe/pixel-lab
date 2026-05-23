package com.pixellab.model;

import java.io.File;
import java.util.Locale;

/**
 * File-level metadata shown in the sidebar (requirement 8).
 */
public record ImageMetadata(
        String fileName,
        String format,
        long sizeBytes,
        double width,
        double height
) {
    public static ImageMetadata fromFile(File file, double width, double height) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        String format = dot > 0 ? name.substring(dot + 1).toUpperCase(Locale.ROOT) : "—";
        return new ImageMetadata(name, format, file.length(), width, height);
    }

    public String sizeLabel() {
        if (sizeBytes < 1024) {
            return sizeBytes + " B";
        }
        if (sizeBytes < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f KB", sizeBytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.2f MB", sizeBytes / (1024.0 * 1024.0));
    }
}
