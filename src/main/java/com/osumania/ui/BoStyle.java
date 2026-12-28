package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;

/**
 * Colours for the settings screen. They come from {@link Theme}, so Settings looks like the rest of the game:
 * deep purple rows and a pink selection.
 */
public final class BoStyle {
    public static final Color SEL_L = new Color(Theme.ACCENT_DARK);
    public static final Color SEL_R = new Color(Theme.ACCENT);
    public static final Color SEL_TEXT = new Color(Theme.ACCENT_LIGHT);
    public static final Color ROW = new Color(0.07f, 0.06f, 0.13f, 0.84f);
    public static final Color ROW_VALUE = new Color(0.14f, 0.125f, 0.24f, 0.86f);
    public static final Color WELL = new Color(Theme.INPUT);
    public static final Color TEXT = new Color(0.96f, 0.95f, 1f, 1f);
    public static final Color TEXT_DIM = new Color(Theme.TEXT_DIM);

    private BoStyle() {}
}
