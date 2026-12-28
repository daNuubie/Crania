package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

public class Button extends Widget {
    public enum Style { PRIMARY, SECONDARY, TAB }

    public String label;
    public Runnable onClick;
    public Style style;
    public boolean selected;
    public boolean small;
    public String badge;       // small pill on the right, e.g. "NEW" (null = none)
    private float anim;        // 0..1 hover animation

    public Button(String label, float x, float y, float w, float h, Style style, Runnable onClick) {
        super(x, y, w, h);
        this.label = label;
        this.style = style;
        this.onClick = onClick;
    }

    @Override
    public void tick(float dt, boolean hover) {
        anim = approach(anim, (hover && enabled) ? 1f : 0f, dt, 16f);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        Color a, b;
        if (!enabled) {
            a = b = Theme.PANEL;
        } else if (style == Style.PRIMARY) {
            a = Theme.ACCENT;
            b = Theme.ACCENT_LIGHT;
        } else if (style == Style.TAB && selected) {
            a = Theme.ACCENT_DARK;
            b = Theme.ACCENT;
        } else {
            a = Theme.PANEL_LIGHT;
            b = Theme.PANEL_HOVER;
        }
        float grow = anim * 3f;
        float r = Math.min(18f, h / 2f);
        if (enabled) {
            s.setColor(0f, 0f, 0f, 0.20f);
            Draw.roundRect(s, x - grow, y - grow - 3f, w + 2 * grow, h + 2 * grow, r);
        }
        s.setColor(a.r + (b.r - a.r) * anim, a.g + (b.g - a.g) * anim, a.b + (b.b - a.b) * anim, 1f);
        Draw.roundRect(s, x - grow, y - grow, w + 2 * grow, h + 2 * grow, r);
        if (badge != null && enabled) {
            s.setColor(Theme.ACCENT);
            Draw.roundRect(s, x + w - 78f, y + h / 2f - 13f, 60f, 26f, 13f);
        }
    }

    @Override
    public void drawText(SpriteBatch b) {
        Draw.text(b, small ? Fonts.small : Fonts.body, label, x, y + h / 2f, w, Align.center,
                enabled ? Theme.TEXT : Theme.TEXT_DIM);
        if (badge != null && enabled) {
            Draw.text(b, Fonts.small, badge, x + w - 78f, y + h / 2f, 60f, Align.center, Theme.TEXT);
        }
    }

    @Override
    public boolean press(float mx, float my) {
        if (!enabled || onClick == null) return false;
        onClick.run();
        return true;
    }
}
