package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** A box showing a bound key. Click it, then press a key to rebind. */
public class KeyBox extends Widget {
    public String text;
    public boolean listening;
    private final Runnable onClick;
    private float pulse;

    public KeyBox(float x, float y, float w, float h, String text, Runnable onClick) {
        super(x, y, w, h);
        this.text = text;
        this.onClick = onClick;
    }

    @Override
    public void tick(float dt, boolean hover) {
        super.tick(dt, hover);
        pulse += dt;
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float g = listening ? 2f + 2f * (float) Math.sin(pulse * 8f) : 2.5f * hoverT - 3f * Ease.outCubic(pressT);
        if (listening) {
            float k = 0.5f + 0.5f * (float) Math.sin(pulse * 8f);
            Color l = BoStyle.SEL_L, r = BoStyle.SEL_R;
            Color a = new Color(l).lerp(r, k);
            s.rect(x - g, y - g, w + 2 * g, h + 2 * g, a, r, r, a);
        } else {
            float v = 0.11f + 0.05f * hoverT;
            s.setColor(v, v, v, 0.92f);
            s.rect(x - g, y - g, w + 2 * g, h + 2 * g);
            s.setColor(1f, 1f, 1f, 0.10f);
            s.rect(x - g, y - g, w + 2 * g, 1.5f);
        }
    }

    @Override
    public void drawText(SpriteBatch b) {
        String t = listening ? "..." : (text == null ? "?" : text);
        Draw.text(b, t.length() > 4 ? Fonts.small : Fonts.heading, t, x, y + h / 2f, w, Align.center, Theme.TEXT);
    }

    @Override
    public boolean press(float mx, float my) {
        pressT = 1f;
        onClick.run();
        return true;
    }
}
