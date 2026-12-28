package com.osumania.ui;

import java.util.function.BooleanSupplier;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/**
 * A square tile for one key count: "4K" over a little piano that has that many white keys (drawn from shapes, no
 * image files). keys = 0 is the "Off" tile. The picked tile is lit in the accent colour.
 */
public class KeyTile extends Widget {
    private static final Color BODY = new Color(0.075f, 0.058f, 0.07f, 1f);
    private static final Color BODY_HOT = new Color(0.16f, 0.12f, 0.17f, 1f);
    private static final Color BLACK_KEY = new Color(0.05f, 0.04f, 0.055f, 1f);
    private static final Color TMP = new Color();

    public final int keys;
    private final BooleanSupplier selected;
    private final Runnable onClick;
    private float sel = -1f;   // 0 = not picked, 1 = picked (animated)

    public KeyTile(int keys, float x, float y, float w, float h, BooleanSupplier selected, Runnable onClick) {
        super(x, y, w, h);
        this.keys = keys;
        this.selected = selected;
        this.onClick = onClick;
    }

    @Override
    public void tick(float dt, boolean hover) {
        super.tick(dt, hover);
        float target = selected.getAsBoolean() ? 1f : 0f;
        sel = sel < 0f ? target : approach(sel, target, dt, 16f);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float k = sel < 0f ? (selected.getAsBoolean() ? 1f : 0f) : sel;
        float grow = hoverT * 3f - 2f * Ease.outCubic(pressT);
        float r = 18f;
        s.setColor(0f, 0f, 0f, 0.28f);
        Draw.roundRect(s, x - grow, y - grow - 4f, w + 2 * grow, h + 2 * grow, r);
        if (k > 0.01f) {   // accent frame, fades in when picked
            s.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, k);
            Draw.roundRect(s, x - grow - 4f, y - grow - 4f, w + 2 * grow + 8f, h + 2 * grow + 8f, r + 4f);
        }
        TMP.set(BODY).lerp(BODY_HOT, Math.max(hoverT * 0.6f, k * 0.5f));
        s.setColor(TMP);
        Draw.roundRect(s, x - grow, y - grow, w + 2 * grow, h + 2 * grow, r);
        s.setColor(1f, 1f, 1f, 0.07f);   // thin highlight along the top edge
        s.rect(x - grow + r, y + h + grow - 1.5f, w + 2 * grow - 2 * r, 1.5f);

        float cx = x + w / 2f, iconW = w * 0.80f, iconH = h * 0.36f, iconY = y + h * 0.17f;
        float a = 0.78f + 0.22f * Math.max(hoverT, k);
        if (keys == 0) drawOff(s, cx, iconY + iconH / 2f, Math.min(iconW, iconH) * 0.46f, a);
        else drawPiano(s, keys, cx, iconY, iconW, iconH, a);
    }

    /** A ring with a bar through it. */
    private static void drawOff(ShapeRenderer s, float cx, float cy, float r, float a) {
        s.setColor(1f, 1f, 1f, a);
        s.circle(cx, cy, r, 40);
        s.setColor(BODY);
        s.circle(cx, cy, r - 6f, 40);
        s.setColor(1f, 1f, 1f, a);
        float d = (r + 2f) * 0.7071f, t = 3.2f;   // a bar from top right to bottom left, t thick
        s.triangle(cx + d - t, cy + d + t, cx + d + t, cy + d - t, cx - d + t, cy - d - t);
        s.triangle(cx + d - t, cy + d + t, cx - d + t, cy - d - t, cx - d - t, cy - d + t);
    }

    /**
     * A piano seen from the player's side: wider at the bottom than the top, white keys with black keys between them
     * (none between E-F and B-C, like a real keyboard). One key is as wide as 1/9 of the icon, so 9K fills it.
     */
    static void drawPiano(ShapeRenderer s, int n, float cx, float y0, float maxW, float ih, float alpha) {
        float kw = maxW / 9f;
        float bottom = n * kw, top = bottom * 0.66f, y1 = y0 + ih;
        float tw = top / n;
        float gapB = 1.4f, gapT = 0.9f;
        s.setColor(1f, 1f, 1f, alpha);
        for (int i = 0; i < n; i++) {
            float bl = cx - bottom / 2f + i * kw + gapB, br = cx - bottom / 2f + (i + 1) * kw - gapB;
            float tl = cx - top / 2f + i * tw + gapT, tr = cx - top / 2f + (i + 1) * tw - gapT;
            s.triangle(bl, y0, br, y0, tr, y1);
            s.triangle(bl, y0, tr, y1, tl, y1);
        }
        s.setColor(BLACK_KEY);
        float f = 0.42f;   // black keys start this far up the white ones
        for (int i = 0; i + 1 < n; i++) {
            int note = i % 7;
            if (note == 2 || note == 6) continue;
            float bx = cx - bottom / 2f + (i + 1) * kw, tx = cx - top / 2f + (i + 1) * tw;
            float midX = bx + (tx - bx) * f;
            float halfMid = (kw + (tw - kw) * f) * 0.27f, halfTop = tw * 0.27f;
            s.triangle(midX - halfMid, y0 + ih * f, midX + halfMid, y0 + ih * f, tx + halfTop, y1);
            s.triangle(midX - halfMid, y0 + ih * f, tx + halfTop, y1, tx - halfTop, y1);
        }
    }

    @Override
    public void drawText(SpriteBatch b) {
        String t = keys == 0 ? "Off" : keys + "K";
        Draw.text(b, Fonts.title, t, x, y + h * 0.77f, w, Align.center, Theme.TEXT);
    }

    @Override
    public boolean press(float mx, float my) {
        pressT = 1f;
        onClick.run();
        return true;
    }
}
