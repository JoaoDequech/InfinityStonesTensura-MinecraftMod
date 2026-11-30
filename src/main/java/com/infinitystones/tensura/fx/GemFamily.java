package com.infinitystones.tensura.fx;

import net.minecraft.util.Mth;

/**
 * Maps each Infinity Stone family to its canonical colour pair and sound prefix.
 * All colours are stored as packed 0xAARRGGBB ints with full alpha so they can be
 * passed straight into particle tinting and GUI overlays.
 */
public enum GemFamily {
    POWER(0xFFFF4444, 0xFFFF8800, "power"),
    TIME(0xFF44FF44, 0xFFFFFF44, "time"),
    SPACE(0xFF8844FF, 0xFF4488FF, "space"),
    REALITY(0xFFFF8844, 0xFFFF44AA, "reality"),
    SOUL(0xFFFFFFFF, 0xFFFFD700, "soul"),
    MIND(0xFFFFFF44, 0xFF44FFFF, "mind");

    private final int primaryColor;
    private final int secondaryColor;
    private final String soundPrefix;

    GemFamily(int primaryColor, int secondaryColor, String soundPrefix) {
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
        this.soundPrefix = soundPrefix;
    }

    public int primaryColor() { return primaryColor; }
    public int secondaryColor() { return secondaryColor; }
    public String soundPrefix() { return soundPrefix; }

    /** Linearly interpolate between primary and secondary based on a 0-1 factor. */
    public int lerpColor(float t) {
        float c = Mth.clamp(t, 0F, 1F);
        int a = 0xFF;
        int r = (int) Mth.lerp(c, (primaryColor >> 16) & 0xFF, (secondaryColor >> 16) & 0xFF);
        int g = (int) Mth.lerp(c, (primaryColor >> 8) & 0xFF, (secondaryColor >> 8) & 0xFF);
        int b = (int) Mth.lerp(c, primaryColor & 0xFF, secondaryColor & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Extract red component as 0-1 float for particle tinting. */
    public float red(int color) { return ((color >> 16) & 0xFF) / 255F; }
    /** Extract green component as 0-1 float for particle tinting. */
    public float green(int color) { return ((color >> 8) & 0xFF) / 255F; }
    /** Extract blue component as 0-1 float for particle tinting. */
    public float blue(int color) { return (color & 0xFF) / 255F; }
}