package com.osumania.ui;

import java.util.function.Supplier;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** Label + value with small buttons: [<<] [<] value [>] [>>]. The big buttons are optional (pass null). */
public class Stepper extends Widget {
    private static final float GAP = 2f, ROW_H = 40f;
    private static final Color VALUE_BG = Theme.INPUT;

    private final String label;
    private final Supplier<String> value;
    private final Runnable decBig, decFine, incFine, incBig;
    private final boolean big;
    private final float bw, valueW;
    /** Clicking the value box calls this (to let the player type a value). Null = the box is not clickable. */
    public Runnable onValue;
    /** True while the value is being typed; the box gets an accent frame. */
    public java.util.function.BooleanSupplier editing;

    public Stepper(String label, float x, float y, float w, float h, Supplier<String> value,
                   Runnable decBig, Runnable decFine, Runnable incFine, Runnable incBig) {
        super(x, y, w, h);
        this.label = label;
        this.value = value;
        this.decBig = decBig;
        this.decFine = decFine;
        this.incFine = incFine;
        this.incBig = incBig;
        this.big = decBig != null && incBig != null;
        this.bw = big ? (w < 240f ? 30f : 34f) : 44f;
        int n = big ? 4 : 2;
        this.valueW = w - n * bw - n * GAP;
    }

    // x positions of each zone
    private float xDecBig() { return x; }
    private float xDec() { return big ? x + bw + GAP : x; }
    private float xValue() { return big ? x + 2 * bw + 2 * GAP : x + bw + GAP; }
    private float xInc() { return xValue() + valueW + GAP; }
    private float xIncBig() { return xInc() + bw + GAP; }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float ry = y + 2f;
        s.setColor(new Color(Theme.PANEL_LIGHT).lerp(Theme.PANEL_HOVER, hoverT));
        if (big) Draw.roundRect(s, xDecBig(), ry, bw, ROW_H, 10);
        Draw.roundRect(s, xDec(), ry, bw, ROW_H, 10);
        Draw.roundRect(s, xInc(), ry, bw, ROW_H, 10);
        if (big) Draw.roundRect(s, xIncBig(), ry, bw, ROW_H, 10);
        if (editing != null && editing.getAsBoolean()) {
            s.setColor(Theme.ACCENT);
            Draw.roundRect(s, xValue() - 2f, ry - 2f, valueW + 4f, ROW_H + 4f, 12);
        } else if (onValue != null && hoverT > 0.01f) {   // a hint that the value can be clicked
            s.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0.5f * hoverT);
            Draw.roundRect(s, xValue() - 1f, ry - 1f, valueW + 2f, ROW_H + 2f, 11);
        }
        s.setColor(VALUE_BG);
        Draw.roundRect(s, xValue(), ry, valueW, ROW_H, 10);
    }

    @Override
    public void drawText(SpriteBatch b) {
        float midY = y + 2f + ROW_H / 2f;
        Draw.text(b, Fonts.small, label, x, y + h - 10f, w, Align.left, Theme.TEXT_DIM);
        if (big) Draw.text(b, Fonts.small, "<<", xDecBig(), midY, bw, Align.center, Theme.TEXT);
        Draw.text(b, Fonts.small, "<", xDec(), midY, bw, Align.center, Theme.TEXT);
        Draw.text(b, Fonts.small, ">", xInc(), midY, bw, Align.center, Theme.TEXT);
        if (big) Draw.text(b, Fonts.small, ">>", xIncBig(), midY, bw, Align.center, Theme.TEXT);
        Draw.text(b, Fonts.body, value.get(), xValue(), midY, valueW, Align.center, Theme.ACCENT_LIGHT);
    }

    @Override
    public boolean press(float mx, float my) {
        pressT = 1f;
        if (my < y + 2f || my > y + 2f + ROW_H) return false;
        if (big && inZone(mx, xDecBig())) { decBig.run(); return true; }
        if (inZone(mx, xDec())) { decFine.run(); return true; }
        if (inZone(mx, xInc())) { incFine.run(); return true; }
        if (big && inZone(mx, xIncBig())) { incBig.run(); return true; }
        if (onValue != null && mx >= xValue() && mx <= xValue() + valueW) { onValue.run(); return true; }
        return false;
    }

    private boolean inZone(float mx, float zx) {
        return mx >= zx && mx <= zx + bw;
    }
}
