package com.osumania.ui;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

public class Toggle extends Widget {
    private final String label;
    private final BooleanSupplier getter;
    private final Consumer<Boolean> setter;
    private float knob = -1f;   // 0 = off, 1 = on (animated)
    public String hint = "";    // small grey line under the label
    public String tag = "";     // short value right before the switch, like "x0.9" (kept out of the hint so it is never cut off)
    public boolean divider = true;

    public Toggle(String label, float x, float y, float w, float h,
                  BooleanSupplier getter, Consumer<Boolean> setter) {
        super(x, y, w, h);
        this.label = label;
        this.getter = getter;
        this.setter = setter;
    }

    @Override
    public void tick(float dt, boolean hover) {
        float target = getter.getAsBoolean() ? 1f : 0f;
        knob = knob < 0f ? target : approach(knob, target, dt, 18f);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float k = knob < 0f ? (getter.getAsBoolean() ? 1f : 0f) : knob;
        if (divider) {
            s.setColor(1f, 1f, 1f, 0.06f);
            s.rect(x, y, w, 1f);
        }
        float px = x + w - 58, py = y + h / 2f - 14;
        float r0 = Theme.PANEL_LIGHT.r, g0 = Theme.PANEL_LIGHT.g, b0 = Theme.PANEL_LIGHT.b;
        s.setColor(r0 + (Theme.ACCENT.r - r0) * k, g0 + (Theme.ACCENT.g - g0) * k, b0 + (Theme.ACCENT.b - b0) * k, 1f);
        Draw.roundRect(s, px, py, 52, 28, 14);
        s.setColor(1f, 1f, 1f, 1f);
        s.circle(px + 14 + 24 * k, py + 14, 10f + 1.2f * hoverT, 24);
    }

    @Override
    public void drawText(SpriteBatch b) {
        float tw = tag.isEmpty() ? 0f : 74f;   // room for the tag between the text and the switch
        float textW = w - 80 - tw;
        if (hint.isEmpty()) {
            Draw.text(b, Fonts.body, label, x, y + h / 2f, textW, Align.left, Theme.TEXT);
        } else {
            Draw.text(b, Fonts.body, label, x, y + h * 0.70f, textW, Align.left, Theme.TEXT);
            Draw.text(b, Fonts.small, Draw.fit(Fonts.small, hint, textW), x, y + h * 0.22f, textW, Align.left, Theme.TEXT_DIM);
        }
        if (!tag.isEmpty()) {
            Draw.text(b, Fonts.small, tag, x + w - 70 - tw, y + h / 2f, tw, Align.right, Theme.ACCENT_LIGHT);
        }
    }

    @Override
    public boolean press(float mx, float my) {
        setter.accept(!getter.getAsBoolean());
        return true;
    }
}
