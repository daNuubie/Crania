package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** A small button in the settings look: dark, or orange when selected. */
public class BoChip extends Widget {
    public String label;
    public boolean selected;
    private final Runnable onClick;
    private float anim;

    public BoChip(String label, float x, float y, float w, float h, Runnable onClick) {
        super(x, y, w, h);
        this.label = label;
        this.onClick = onClick;
    }

    @Override
    public void tick(float dt, boolean hover) {
        super.tick(dt, hover);
        anim = approach(anim, selected ? 1f : 0f, dt, 18f);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float k = Math.max(anim, hoverT * 0.45f);
        float rad = Math.min(12f, h / 2f);
        s.setColor(0.10f + 0.04f * hoverT, 0.10f + 0.04f * hoverT, 0.10f + 0.04f * hoverT, 0.88f);
        Draw.roundRect(s, x, y, w, h, rad);
        if (k > 0.01f) {
            Color l = BoStyle.SEL_L, r = BoStyle.SEL_R;
            Draw.gradientRoundRect(s, x, y, w, h, rad, new Color(l.r, l.g, l.b, k), new Color(r.r, r.g, r.b, k));
        }
    }

    @Override
    public void drawText(SpriteBatch b) {
        Draw.text(b, Fonts.body, label, x, y + h / 2f, w, Align.center, selected ? Theme.TEXT : BoStyle.TEXT);
    }

    @Override
    public boolean press(float mx, float my) {
        pressT = 1f;
        onClick.run();
        return true;
    }
}
