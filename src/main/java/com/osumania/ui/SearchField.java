package com.osumania.ui;

import java.util.function.Supplier;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** A pill-shaped search box. The screen owns the text and feeds it typed characters. */
public class SearchField extends Widget {
    private static final Color FILL = new Color(0.03f, 0.02f, 0.08f, 0.95f);
    private static final Color EDGE = new Color(1f, 1f, 1f, 0.12f);

    private final Supplier<String> text;
    private final String placeholder;

    public SearchField(float x, float y, float w, float h, Supplier<String> text, String placeholder) {
        super(x, y, w, h);
        this.text = text;
        this.placeholder = placeholder;
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        boolean has = !text.get().isEmpty();
        s.setColor(has ? Theme.ACCENT : EDGE);
        Draw.roundRect(s, x - 1.5f, y - 1.5f, w + 3f, h + 3f, h / 2f + 1.5f);
        s.setColor(FILL);
        Draw.roundRect(s, x, y, w, h, h / 2f);
    }

    @Override
    public void drawText(SpriteBatch b) {
        String t = text.get();
        float maxW = w - 48f;
        if (t.isEmpty()) {
            Draw.text(b, Fonts.small, placeholder, x + 20, y + h / 2f, maxW, Align.left, Theme.TEXT_DIM);
            return;
        }
        if ((System.currentTimeMillis() / 500) % 2 == 0) t += "|";
        while (t.length() > 1 && Draw.textWidth(Fonts.small, t) > maxW) t = t.substring(1);
        Draw.text(b, Fonts.small, t, x + 20, y + h / 2f, maxW, Align.left, Theme.TEXT);
    }
}
