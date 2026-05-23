package com.pixellab.theme;

import javafx.scene.paint.Color;

/** Design tokens for PixelLab (Tokyo Night–inspired). */
public final class AppColors {

    public static final Color BACKGROUND = Color.web("#16161e");
    public static final Color BACKGROUND_ALT = Color.web("#1a1b26");
    public static final Color SURFACE = Color.web("#1f2335");
    public static final Color SURFACE_ELEVATED = Color.web("#24283b");
    public static final Color CARD = Color.web("#292e42");
    public static final Color CARD_HOVER = Color.web("#32364a");
    public static final Color BORDER = Color.web("#3b4261");
    public static final Color BORDER_SUBTLE = Color.web("#292e42");
    public static final Color TEXT_PRIMARY = Color.web("#c0caf5");
    public static final Color TEXT_MUTED = Color.web("#9aa5ce");
    public static final Color TEXT_DIM = Color.web("#565f89");
    public static final Color ACCENT = Color.web("#7aa2f7");
    public static final Color ACCENT_STRONG = Color.web("#bb9af7");
    public static final Color ACCENT_SOFT = Color.web("#7dcfff");
    public static final Color SUCCESS = Color.web("#9ece6a");
    public static final Color WARNING = Color.web("#e0af68");
    public static final Color ERROR = Color.web("#f7768e");

    private AppColors() {}

    public static String toHex(Color c) {
        int r = (int) Math.round(c.getRed() * 255);
        int g = (int) Math.round(c.getGreen() * 255);
        int b = (int) Math.round(c.getBlue() * 255);
        return String.format("#%02x%02x%02x", r, g, b);
    }
}
