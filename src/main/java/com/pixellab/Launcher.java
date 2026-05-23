package com.pixellab;

import javafx.application.Application;

/**
 * JVM entry point; delegates to JavaFX {@link PixelLabApplication}.
 */
public final class Launcher {

    public static void main(String[] args) {
        Application.launch(PixelLabApplication.class, args);
    }

    private Launcher() {}
}
