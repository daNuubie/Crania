package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

public final class Draw {
    private static final GlyphLayout L = new GlyphLayout();

    private Draw() {}

    /**
     * Filled rounded rectangle. ShapeRenderer must be in Filled mode.
     * Built from non-overlapping pieces, so translucent colors look right too.
     */
    public static void roundRect(ShapeRenderer s, float x, float y, float w, float h, float r) {
        r = Math.min(r, Math.min(w, h) / 2f);
        if (r < 0.5f) {
            s.rect(x, y, w, h);
            return;
        }
        int seg = Math.max(6, Math.min(32, Math.round(r * Fonts.viewScale() * 0.6f)));
        s.rect(x + r, y, w - 2 * r, h);
        s.rect(x, y + r, r, h - 2 * r);
        s.rect(x + w - r, y + r, r, h - 2 * r);
        s.arc(x + r, y + r, r, 180f, 90f, seg);
        s.arc(x + w - r, y + r, r, 270f, 90f, seg);
        s.arc(x + w - r, y + h - r, r, 0f, 90f, seg);
        s.arc(x + r, y + h - r, r, 90f, 90f, seg);
    }

    /** Rounded rectangle whose colour runs from left to right. ShapeRenderer must be in Filled mode. */
    public static void gradientRoundRect(ShapeRenderer s, float x, float y, float w, float h, float r, Color left, Color right) {
        r = Math.min(r, Math.min(w, h) / 2f);
        if (r < 0.5f) {
            s.rect(x, y, w, h, left, right, right, left);
            return;
        }
        int seg = Math.max(6, Math.min(32, Math.round(r * Fonts.viewScale() * 0.6f)));
        s.setColor(left);
        s.rect(x, y + r, r, h - 2 * r);
        s.arc(x + r, y + r, r, 180f, 90f, seg);
        s.arc(x + r, y + h - r, r, 90f, 90f, seg);
        s.setColor(right);
        s.rect(x + w - r, y + r, r, h - 2 * r);
        s.arc(x + w - r, y + r, r, 270f, 90f, seg);
        s.arc(x + w - r, y + h - r, r, 0f, 90f, seg);
        s.rect(x + r, y, w - 2 * r, h, left, right, right, left);
    }

    /** A rounded panel with a soft drop shadow. */
    public static void panel(ShapeRenderer s, float x, float y, float w, float h, float r, Color fill) {
        s.setColor(0f, 0f, 0f, 0.16f);
        roundRect(s, x - 5, y - 9, w + 10, h + 10, r + 5);
        s.setColor(0f, 0f, 0f, 0.14f);
        roundRect(s, x - 2, y - 4, w + 4, h + 4, r + 2);
        s.setColor(fill);
        roundRect(s, x, y, w, h, r);
        s.setColor(1f, 1f, 1f, 0.07f);                     // soft highlight along the top edge
        s.rect(x + r, y + h - 1.5f, w - 2 * r, 1.5f);
    }

    /** A horizontal gradient bar (left colour to right colour). */
    public static void gradientBar(ShapeRenderer s, float x, float y, float w, float h, Color left, Color right) {
        s.rect(x, y, w, h, left, right, right, left);
    }

    /** Thin divider line. */
    public static void divider(ShapeRenderer s, float x, float y, float w) {
        s.setColor(1f, 1f, 1f, 0.07f);
        s.rect(x, y, w, 1f);
    }

    /** Section label text, like TIMING or SHORTCUTS. */
    public static String caps(String s) {
        return s.toUpperCase(java.util.Locale.ROOT);
    }

    private static float alignOffset(int align, float width, float textWidth) {
        if (Align.isRight(align)) return width - textWidth;
        if (Align.isCenterHorizontal(align)) return (width - textWidth) / 2f;
        return 0f;
    }

    /** Text vertically centered on midY, aligned inside [x, x+width]. Snapped to whole pixels. */
    public static void text(SpriteBatch b, BitmapFont f, String s, float x, float midY,
                            float width, int align, Color c) {
        f.setColor(c);
        L.setText(f, s);
        float px = Fonts.snap(x + alignOffset(align, width, L.width));
        float py = Fonts.snap(midY + f.getCapHeight() / 2f);
        f.draw(b, L, px, py);
    }

    /** Same as text() but scaled (used for pops and bumps). */
    public static void textScaled(SpriteBatch b, BitmapFont f, String s, float x, float midY,
                                  float width, int align, Color c, float scale) {
        float base = Fonts.baseScale(f);
        f.getData().setScale(base * scale);
        f.setColor(c);
        L.setText(f, s);
        float px = Fonts.snap(x + alignOffset(align, width, L.width));
        float py = Fonts.snap(midY + f.getCapHeight() / 2f);
        f.draw(b, L, px, py);
        f.getData().setScale(base);
    }

    /** Word-wrapped text starting at topY. Returns the height used. */
    public static float textWrapped(SpriteBatch b, BitmapFont f, String s, float x, float topY,
                                    float width, Color c) {
        f.setColor(c);
        L.setText(f, s, 0, s.length(), c, width, Align.left, true, null);
        f.draw(b, L, Fonts.snap(x), Fonts.snap(topY));
        return L.height;
    }

    /** Height a word-wrapped text would use. */
    public static float wrappedHeight(BitmapFont f, String s, float width) {
        L.setText(f, s, 0, s.length(), Color.WHITE, width, Align.left, true, null);
        return L.height;
    }

    public static float textWidth(BitmapFont f, String s) {
        L.setText(f, s);
        return L.width;
    }

    /** Shortens a string with "..." so it fits in maxWidth. */
    public static String fit(BitmapFont f, String s, float maxWidth) {
        if (textWidth(f, s) <= maxWidth) return s;
        int n = s.length();
        while (n > 1 && textWidth(f, s.substring(0, n) + "...") > maxWidth) n--;
        return s.substring(0, Math.max(0, n)) + "...";
    }

    public static float clamp01(float t) {
        return Math.max(0f, Math.min(1f, t));
    }

    public static float easeOutCubic(float t) {
        t = clamp01(t);
        float u = 1f - t;
        return 1f - u * u * u;
    }

    /** Overshoots slightly then settles (the osu! "pop" feel). */
    public static float easeOutBack(float t) {
        t = clamp01(t);
        float c1 = 1.70158f, c3 = c1 + 1f;
        float u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    public static Color withAlpha(Color c, float a) {
        return new Color(c.r, c.g, c.b, a);
    }
}
