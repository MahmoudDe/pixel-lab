package com.pixellab.model;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;

import java.io.File;
import java.util.Arrays;
import java.util.Optional;

/**
 * Holds the loaded file, pixel snapshot, and display image for real-time edits.
 */
public final class ImageSession {

    private final ObjectProperty<File> sourceFile = new SimpleObjectProperty<>();
    private final ReadOnlyObjectWrapper<Image> originalImage = new ReadOnlyObjectWrapper<>();
    private final ObjectProperty<Image> displayImage = new SimpleObjectProperty<>();
    private final ObjectProperty<ImageMetadata> metadata = new SimpleObjectProperty<>();
    private final ObjectProperty<ColorSpaceType> activeColorSpace = new SimpleObjectProperty<>(ColorSpaceType.RGB);
    private ImageRaster sourceRaster;
    private WritableImage displayWritable;
    /** Latest processed pixels shown on screen (for accurate color picking). */
    private int[] displayPixels;

    public ReadOnlyObjectProperty<Image> originalImageProperty() {
        return originalImage.getReadOnlyProperty();
    }

    public ObjectProperty<Image> displayImageProperty() {
        return displayImage;
    }

    public ObjectProperty<ImageMetadata> metadataProperty() {
        return metadata;
    }

    public ObjectProperty<ColorSpaceType> activeColorSpaceProperty() {
        return activeColorSpace;
    }

    public Optional<File> sourceFile() {
        return Optional.ofNullable(sourceFile.get());
    }

    public Optional<ImageRaster> sourceRaster() {
        return Optional.ofNullable(sourceRaster);
    }

    public Optional<int[]> displayPixels() {
        return displayPixels == null ? Optional.empty() : Optional.of(displayPixels);
    }

    public boolean hasImage() {
        return sourceRaster != null;
    }

    public void open(File file, Image image) {
        sourceFile.set(file);
        originalImage.set(image);
        displayImage.set(image);
        double w = image.getWidth();
        double h = image.getHeight();
        if (w > 0 && h > 0) {
            metadata.set(ImageMetadata.fromFile(file, w, h));
        }
    }

    public void setSourceRaster(ImageRaster raster) {
        this.sourceRaster = raster;
        this.displayWritable = new WritableImage(raster.width(), raster.height());
        this.displayPixels = Arrays.copyOf(raster.pixels(), raster.pixels().length);
        displayImage.set(displayWritable);
        sourceRaster.writePixels(displayWritable.getPixelWriter(), displayPixels);
    }

    public void updateDisplayPixels(int[] processed) {
        if (sourceRaster == null || displayWritable == null || processed == null) {
            return;
        }
        if (processed.length != sourceRaster.pixels().length) {
            return;
        }
        displayPixels = Arrays.copyOf(processed, processed.length);
        sourceRaster.writePixels(displayWritable.getPixelWriter(), displayPixels);
    }

    public void clear() {
        sourceFile.set(null);
        originalImage.set(null);
        displayImage.set(null);
        metadata.set(null);
        sourceRaster = null;
        displayWritable = null;
        displayPixels = null;
    }
}
