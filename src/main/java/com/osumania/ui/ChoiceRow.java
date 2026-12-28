package com.osumania.ui;

import java.util.function.Supplier;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/**
 * A settings row like {@link Toggle}, but its right side is a pill showing the current choice ("Off", "4K") and
 * clicking the row opens a screen to change it.
 */
public class ChoiceRow extends Widget {
    private static final float PILL_W = 96f;
    private static final Color TMP = new Color();

    private final String label;
    private final Supplier<String> value;
    private final java.util.function.BooleanSupplier active;
    private final Runnable onClick;
    public String hint = "";
    public String tag = "";      // short value before the pill, like "x0.9"
    public boolean divider = true;

    public ChoiceRow(String label, float x, float y, float w, float h, Supplier<String> value,
                     java.util.function.BooleanSupplier active, Runnable onClick) {
        super(x, y, w, h);
        this.label = label;
        this.value = value;
        this.active = active;
        this.onClick = onClick;
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        if (divider) {
            s.setColor(1f, 1f, 1f, 0.06f);
            s.rect(x, y, w, 1f);
        }
        float px = x + w - PILL_W - 6f, py = y + h / 2f - 14f;
        if (active.getAsBoolean()) TMP.set(Theme.ACCENT).lerp(Theme.ACCENT_LIGHT, hoverT);
        else TMP.set(Theme.PANEL_LIGHT).lerp(Theme.PANEL_HOVER, hoverT);
        s.setColor(TMP);
        Draw.roundRect(s, px - hoverT * 2f, py - hoverT * 2f, PILL_W + hoverT * 4f, 28f + hoverT * 4f, 14f + hoverT * 2f);
    }

    @Override
    public void drawText(SpriteBatch b) {
        float tw = tag.isEmpty() ? 0f : 74f;
        float textW = w - PILL_W - 28f - tw;
        if (hint.isEmpty()) {
            Draw.text(b, Fonts.body, label, x, y + h / 2f, textW, Align.left, Theme.TEXT);
        } else {
            Draw.text(b, Fonts.body, label, x, y + h * 0.70f, textW, Align.left, Theme.TEXT);
            Draw.text(b, Fonts.small, Draw.fit(Fonts.small, hint, textW), x, y + h * 0.22f, textW, Align.left, Theme.TEXT_DIM);
        }
        float px = x + w - PILL_W - 6f;
        if (!tag.isEmpty()) {
            Draw.text(b, Fonts.small, tag, px - 10f - tw, y + h / 2f, tw, Align.right, Theme.ACCENT_LIGHT);
        }
        Draw.text(b, Fonts.small, value.get(), px, y + h / 2f, PILL_W, Align.center, Theme.TEXT);
    }

    @Override
    public boolean press(float mx, float my) {
        pressT = 1f;
        onClick.run();
        return true;
    }
}
