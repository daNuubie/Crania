package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.osumania.gameplay.Judgement;

public final class Theme {
    public static final Color BG_TOP = new Color(0.095f, 0.075f, 0.19f, 1f);
    public static final Color BG_BOTTOM = new Color(0.02f, 0.018f, 0.05f, 1f);
    public static final Color ACCENT = new Color(1f, 0.40f, 0.67f, 1f);
    public static final Color ACCENT_LIGHT = new Color(1f, 0.58f, 0.78f, 1f);
    public static final Color ACCENT_DARK = new Color(0.78f, 0.22f, 0.50f, 1f);
    public static final Color PANEL = new Color(0.07f, 0.06f, 0.13f, 1f);
    public static final Color PANEL_LIGHT = new Color(0.14f, 0.125f, 0.24f, 1f);
    public static final Color PANEL_HOVER = new Color(0.21f, 0.185f, 0.34f, 1f);
    public static final Color TEXT = new Color(1f, 1f, 1f, 1f);
    public static final Color TEXT_DIM = new Color(0.68f, 0.65f, 0.80f, 1f);
    public static final Color WARN = new Color(1f, 0.55f, 0.45f, 1f);
    public static final Color BAR = new Color(0.025f, 0.02f, 0.06f, 0.86f);
    public static final Color GLASS = new Color(0.055f, 0.048f, 0.11f, 0.88f);
    public static final Color GLASS_LIGHT = new Color(0.13f, 0.115f, 0.23f, 0.86f);
    public static final Color ACCENT2 = new Color(0.36f, 0.80f, 1f, 1f);
    public static final Color INPUT = new Color(0.04f, 0.035f, 0.085f, 1f);
    public static final Color STROKE = new Color(1f, 1f, 1f, 0.09f);

    private Theme() {}

    private static final float[][] DIFF_STOPS = {
            {0f, 0.40f, 0.70f, 1.00f}, {2.5f, 0.35f, 0.85f, 0.75f}, {5f, 0.45f, 1.00f, 0.50f},
            {7.5f, 1.00f, 0.90f, 0.40f}, {10f, 1.00f, 0.60f, 0.30f}, {13f, 1.00f, 0.32f, 0.40f},
            {17f, 0.75f, 0.40f, 1.00f}};

    /** Colour for a chart's difficulty, from its notes per second (blue = easy, red/purple = hard). */
    public static Color diffColor(double nps) {
        float[][] st = DIFF_STOPS;
        if (nps <= st[0][0]) return new Color(st[0][1], st[0][2], st[0][3], 1f);
        for (int i = 1; i < st.length; i++) {
            if (nps <= st[i][0]) {
                float t = (float) ((nps - st[i - 1][0]) / (st[i][0] - st[i - 1][0]));
                return new Color(st[i - 1][1] + (st[i][1] - st[i - 1][1]) * t,
                        st[i - 1][2] + (st[i][2] - st[i - 1][2]) * t,
                        st[i - 1][3] + (st[i][3] - st[i - 1][3]) * t, 1f);
            }
        }
        float[] l = st[st.length - 1];
        return new Color(l[1], l[2], l[3], 1f);
    }

    public static Color gradeColor(String grade) {
        switch (grade) {
            case "SS": case "S": return new Color(1f, 0.84f, 0.2f, 1f);
            case "A": return new Color(0.45f, 1f, 0.55f, 1f);
            case "B": return new Color(0.45f, 0.65f, 1f, 1f);
            case "C": return new Color(0.85f, 0.55f, 1f, 1f);
            default: return new Color(1f, 0.4f, 0.4f, 1f);
        }
    }

    public static Color judgement(Judgement j) {
        switch (j) {
            case MARVELOUS: return new Color(0.65f, 1f, 1f, 1f);
            case PERFECT:   return new Color(1f, 0.90f, 0.35f, 1f);
            case GREAT:     return new Color(0.45f, 1f, 0.55f, 1f);
            case GOOD:      return new Color(0.45f, 0.65f, 1f, 1f);
            case BAD:       return new Color(0.85f, 0.55f, 1f, 1f);
            default:        return new Color(1f, 0.35f, 0.35f, 1f);
        }
    }
}
