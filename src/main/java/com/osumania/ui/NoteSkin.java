package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/**
 * How notes and key receptors look in play: the shape (bar, circle, arrow), the colour scheme and the size.
 * Everything is drawn with a ShapeRenderer in Filled mode, centred on a lane, so one set of rules covers every
 * key count (4K to 7K) and every style. Used by PlayScreen.
 */
public final class NoteSkin {
    public static final int BAR = 0, CIRCLE = 1, ARROW = 2, DIAMOND = 3, RING = 4;
    public static final String[] STYLES = {"Bar", "Circle", "Arrow", "Diamond", "Ring"};
    public static final String[] SCHEMES = {"Alternate", "osu!", "Lane colors", "Lavender"};

    // arrow directions (also used for the per-lane colours)
    private static final int LEFT = 0, DOWN = 1, UP = 2, RIGHT = 3, CENTER = 4;

    private static final Color WHITE = new Color(0.96f, 0.96f, 1f, 1f);
    private static final Color BLUE = new Color(0.45f, 0.80f, 1f, 1f);
    private static final Color YELLOW = new Color(1f, 0.82f, 0.30f, 1f);
    private static final Color LAVENDER = new Color(0.76f, 0.65f, 0.93f, 1f);   // one colour for every lane, like the osu!mania skin
    private static final Color[] DIR_COLORS = {
            new Color(0.78f, 0.30f, 0.80f, 1f),   // left: purple
            new Color(0.10f, 0.78f, 1f, 1f),      // down: cyan
            new Color(0.12f, 0.88f, 0.36f, 1f),   // up: green
            new Color(1f, 0.30f, 0.32f, 1f),      // right: red
            YELLOW};

    private static final float BASE = 80f;        // note size in pixels at 100 %
    private static final float BAR_W = 90f, BAR_H = 32f;
    private static final Color RECEPTOR = new Color(0.62f, 0.66f, 0.82f, 1f);
    private static final Color HOLE = new Color(0.03f, 0.03f, 0.08f, 1f);

    private static final float[] PX = new float[8], PY = new float[8];

    private NoteSkin() {}

    /** The arrow a lane points to: ← ↓ ↑ → for 4K, with the middle lane of odd key counts as a centre note. */
    public static int direction(int lane, int keys) {
        int half = keys / 2;
        if (lane < half) return new int[]{LEFT, DOWN, UP}[lane % 3];
        if (keys % 2 == 1 && lane == half) return CENTER;
        return new int[]{RIGHT, UP, DOWN}[(keys - 1 - lane) % 3];
    }

    /** Colour of a lane's notes for a colour scheme. The returned colour is shared: do not change it. */
    public static Color color(int lane, int keys, int scheme) {
        switch (scheme) {
            case 1: {   // osu!mania: mirrored white / blue, a yellow middle lane
                if (keys % 2 == 1 && lane == keys / 2) return YELLOW;
                return Math.min(lane, keys - 1 - lane) % 2 == 0 ? WHITE : BLUE;
            }
            case 2:
                return DIR_COLORS[direction(lane, keys)];
            case 3:
                return LAVENDER;
            default:
                return lane % 2 == 0 ? WHITE : BLUE;
        }
    }

    /** Note size in pixels (width of a circle or arrow) for the size setting in percent. */
    public static float size(int percent) {
        return BASE * percent / 100f;
    }

    /**
     * A note, or a hold with its body. (cx, yHead) is the centre of the head; yTail is where a hold ends (yTail >=
     * yHead; equal for a normal note). alpha fades everything, bodyAlpha only the hold body.
     */
    public static void note(ShapeRenderer s, int style, int lane, int keys, float cx, float yHead, float yTail,
                            boolean hold, Color base, float alpha, float bodyAlpha, int sizePercent) {
        float size = size(sizePercent);
        int dir = direction(lane, keys);
        if (style == ARROW && dir == CENTER) style = CIRCLE;   // a middle lane has no arrow to point with
        if (hold) {
            float w = style == BAR ? (BAR_W - 18f) * sizePercent / 100f : style == CIRCLE || style == RING ? size * 0.80f
                    : style == DIAMOND ? size * 0.50f : size * 0.36f;
            float len = Math.max(0f, yTail - yHead);
            s.setColor(base.r, base.g, base.b, bodyAlpha * alpha);
            s.rect(cx - w / 2f, yHead, w, len);
            if (style != BAR) {
                s.arc(cx, yHead + len, w / 2f, 0f, 180f, 14);
            }
        }
        switch (style) {
            case CIRCLE: circle(s, cx, yHead, size / 2f, base, alpha); break;
            case ARROW: arrow(s, dir, cx, yHead, size, base, alpha); break;
            case DIAMOND:
                pale(s, base, alpha);
                diamond(s, cx, yHead, size * 0.56f);
                s.setColor(base.r, base.g, base.b, alpha);
                diamond(s, cx, yHead, size * 0.56f - 5f);
                break;
            case RING:
                circle(s, cx, yHead, size / 2f, base, alpha);
                s.setColor(HOLE.r, HOLE.g, HOLE.b, alpha);
                s.circle(cx, yHead, size * 0.31f, 32);
                s.setColor(base.r, base.g, base.b, alpha);
                s.circle(cx, yHead, size * 0.16f, 24);
                break;
            default: {
                float k = sizePercent / 100f;
                float x = cx - BAR_W * k / 2f, y = yHead - BAR_H * k / 2f;
                pale(s, base, alpha);
                Draw.roundRect(s, x, y, BAR_W * k, BAR_H * k, 9f * k);
                s.setColor(base.r, base.g, base.b, alpha);
                Draw.roundRect(s, x + 3f, y + 3f, BAR_W * k - 6f, BAR_H * k - 6f, 7f * k);
                s.setColor(1f, 1f, 1f, 0.75f * alpha);
                s.rect(x + 12f * k, yHead - 2f * k, BAR_W * k - 24f * k, 4f * k);
            }
        }
    }

    /** The target for a lane at the hit line (not drawn for the Bar style). k = how pressed the key is, 0 to 1. */
    public static void receptor(ShapeRenderer s, int style, int lane, int keys, float cx, float cy, Color base, float k, int sizePercent) {
        if (style == BAR) return;
        float size = size(sizePercent);
        int dir = direction(lane, keys);
        if (style == ARROW && dir == CENTER) style = CIRCLE;
        float a = 0.38f + 0.5f * k;
        float r = RECEPTOR.r + (base.r - RECEPTOR.r) * k;
        float g = RECEPTOR.g + (base.g - RECEPTOR.g) * k;
        float b = RECEPTOR.b + (base.b - RECEPTOR.b) * k;
        if (style == DIAMOND) {
            s.setColor(r, g, b, 0.9f);
            diamond(s, cx, cy, size * 0.56f);
            s.setColor(HOLE.r + (base.r - HOLE.r) * k * 0.5f, HOLE.g + (base.g - HOLE.g) * k * 0.5f,
                    HOLE.b + (base.b - HOLE.b) * k * 0.5f, 0.95f);
            diamond(s, cx, cy, size * 0.56f - 4f);
        } else if (style == CIRCLE || style == RING) {
            // a thin grey ring that fills in while the key is down
            s.setColor(0.70f, 0.70f, 0.74f, 0.85f);
            s.circle(cx, cy, size / 2f, 40);
            s.setColor(HOLE.r, HOLE.g, HOLE.b, 0.95f);
            s.circle(cx, cy, size / 2f - 2.5f, 40);
            if (k > 0.01f) {
                s.setColor(0.52f, 0.52f, 0.56f, 0.85f * k);
                s.circle(cx, cy, size / 2f - 2.5f, 40);
            }
        } else {
            drawArrow(s, dir, cx, cy, size + 6f, r * 0.35f, g * 0.35f, b * 0.35f, 0.9f);
            drawArrow(s, dir, cx, cy, size - 2f, r, g, b, a);
        }
    }

    /** Sets a pale version of the lane colour, used for note rims. */
    private static void pale(ShapeRenderer s, Color c, float a) {
        s.setColor(Math.min(1f, c.r * 0.55f + 0.45f), Math.min(1f, c.g * 0.55f + 0.45f), Math.min(1f, c.b * 0.55f + 0.45f), a);
    }

    private static void diamond(ShapeRenderer s, float cx, float cy, float h) {
        s.triangle(cx - h, cy, cx, cy + h, cx + h, cy);
        s.triangle(cx - h, cy, cx + h, cy, cx, cy - h);
    }

    private static void circle(ShapeRenderer s, float cx, float cy, float r, Color base, float a) {
        // flat fill with a thin pale rim, like an osu!mania circle skin
        s.setColor(Math.min(1f, base.r * 0.55f + 0.45f), Math.min(1f, base.g * 0.55f + 0.45f), Math.min(1f, base.b * 0.55f + 0.45f), a);
        s.circle(cx, cy, r, 40);
        s.setColor(base.r, base.g, base.b, a);
        s.circle(cx, cy, r - 2.5f, 40);
    }

    private static void arrow(ShapeRenderer s, int dir, float cx, float cy, float size, Color base, float a) {
        drawArrow(s, dir, cx, cy, size + 6f, base.r * 0.4f, base.g * 0.4f, base.b * 0.4f, a);
        drawArrow(s, dir, cx, cy, size, base.r, base.g, base.b, a);
    }

    /** A solid arrow pointing the given way, fitted in a size x size square around (cx, cy). */
    private static void drawArrow(ShapeRenderer s, int dir, float cx, float cy, float size, float r, float g, float b, float a) {
        float ang = dir == LEFT ? 90f : dir == DOWN ? 180f : dir == RIGHT ? -90f : 0f;
        float cos = (float) Math.cos(Math.toRadians(ang)), sin = (float) Math.sin(Math.toRadians(ang));
        float h = size / 2f;
        // pointing up: a head (triangle) over a stem (rectangle)
        float[][] tri = {{0, h}, {-h, -0.02f * size}, {h, -0.02f * size}};
        float[][] stem = {{-0.19f * size, -0.02f * size}, {0.19f * size, -0.02f * size}, {0.19f * size, -h * 0.9f}, {-0.19f * size, -h * 0.9f}};
        for (int i = 0; i < 3; i++) place(i, tri[i], cx, cy, cos, sin);
        s.setColor(r, g, b, a);
        s.triangle(PX[0], PY[0], PX[1], PY[1], PX[2], PY[2]);
        for (int i = 0; i < 4; i++) place(i, stem[i], cx, cy, cos, sin);
        s.triangle(PX[0], PY[0], PX[1], PY[1], PX[2], PY[2]);
        s.triangle(PX[0], PY[0], PX[2], PY[2], PX[3], PY[3]);
    }

    private static void place(int i, float[] p, float cx, float cy, float cos, float sin) {
        PX[i] = cx + p[0] * cos - p[1] * sin;
        PY[i] = cy + p[0] * sin + p[1] * cos;
    }
}
