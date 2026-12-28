package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** A section title in the settings list, like NOTES or TIMING, with a line under it. Not clickable. */
public class BoHeader extends Widget {
    private final String text;

    public BoHeader(String text, float x, float y, float w, float h) {
        super(x, y, w, h);
        this.text = Draw.caps(text);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        s.rect(x, y + 4, w, 1.5f, new Color(1f, 1f, 1f, 0.55f), new Color(1f, 1f, 1f, 0.04f),
                new Color(1f, 1f, 1f, 0.04f), new Color(1f, 1f, 1f, 0.55f));
        s.setColor(BoStyle.SEL_L);
        Draw.roundRect(s, x, y + h / 2f - 6f, 4f, 20f, 2f);   // small accent mark before the title
    }

    @Override
    public void drawText(SpriteBatch b) {
        Draw.text(b, Fonts.body, text, x + 16f, y + h / 2f + 4f, w - 16f, Align.left, BoStyle.TEXT);
    }
}
