package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** A small message that slides up from the bottom and fades out. */
public final class Toast {
    private static final float DURATION = 3.2f;
    private static String text = "";
    private static float left = 0f;
    private static final GlyphLayout layout = new GlyphLayout();

    private Toast() {}

    public static void show(String message) {
        text = message;
        left = DURATION;
    }

    public static void update(float dt) {
        if (left > 0f) left -= dt;
    }

    public static boolean active() {
        return left > 0f;
    }

    /** Draw in 1280x720 virtual coordinates. */
    public static void draw(ShapeRenderer s, SpriteBatch b) {
        if (left <= 0f) return;
        float age = DURATION - left;
        float in = Draw.easeOutCubic(age / 0.3f);
        float out = Draw.clamp01(left / 0.5f);
        float a = Math.min(in, out);

        layout.setText(Fonts.body, text);
        float w = layout.width + 60, h = 52;
        float x = (1280 - w) / 2f, y = 40 + (1f - in) * 24f;

        s.begin(ShapeRenderer.ShapeType.Filled);
        s.setColor(0.17f, 0.14f, 0.28f, a);
        Draw.roundRect(s, x, y, w, h, 26);
        s.setColor(1f, 0.40f, 0.67f, a);
        s.rect(x + 22, y + 6, 4, h - 12);
        s.end();

        b.begin();
        Draw.text(b, Fonts.body, text, x + 20, y + h / 2f, w - 20, Align.center, new Color(1f, 1f, 1f, a));
        b.end();
    }
}
