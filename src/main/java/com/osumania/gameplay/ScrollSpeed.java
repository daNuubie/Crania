package com.osumania.gameplay;

import java.util.Locale;

/**
 * The scroll speed setting. It is stored in steps of 0.05x: 5 = 0.25x (slowest), 20 = 1.0x (normal), 140 = 7.0x (fastest).
 * 1.0x is 800 px/s; below it the speed falls in a straight line to 200 px/s at 0.25x, above it rises in a straight
 * line to 2800 px/s at 7.0x.
 */
public final class ScrollSpeed {
    public static final int MIN = 5, MAX = 140, DEFAULT = 20, PER_X = 20;
    public static final float NORMAL_PX = 800f, FASTEST_PX = 2800f;

    private ScrollSpeed() {}

    public static float multiplier(int units) {
        return units / (float) PER_X;
    }

    public static float pxPerSec(int units) {
        float x = multiplier(units);
        if (x <= 1f) return NORMAL_PX * x;
        return NORMAL_PX + (x - 1f) * (FASTEST_PX - NORMAL_PX) / 6f;
    }

    /** The setting for a speed in px/s (settings saved by older versions), kept in range. */
    public static int fromPx(float px) {
        float x = px <= NORMAL_PX ? px / NORMAL_PX : 1f + (px - NORMAL_PX) * 6f / (FASTEST_PX - NORMAL_PX);
        return clamp(Math.round(x * PER_X));
    }

    public static int clamp(int units) {
        return Math.max(MIN, Math.min(MAX, units));
    }

    /** "1.00x", "0.25x". */
    public static String label(int units) {
        return String.format(Locale.ROOT, "%.2fx", multiplier(units));
    }
}
