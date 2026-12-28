package com.osumania.ui;

import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** A labelled row with a draggable slider. Layout: label | track | value. */
public class Slider extends Widget {
    private final String label;
    private final Function<Integer, String> fmt;
    private final int min, max, step;
    private final IntSupplier getter;
    private final IntConsumer setter;
    private boolean dragging;
    public String hint = "";
    public boolean divider = true;
    private float shown = Float.NaN;

    public Slider(String label, float x, float y, float w, float h,
                  int min, int max, int step, String unit,
                  IntSupplier getter, IntConsumer setter) {
        this(label, x, y, w, h, min, max, step, v -> v + unit, getter, setter);
    }

    public Slider(String label, float x, float y, float w, float h,
                  int min, int max, int step, Function<Integer, String> fmt,
                  IntSupplier getter, IntConsumer setter) {
        super(x, y, w, h);
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = step;
        this.fmt = fmt;
        this.getter = getter;
        this.setter = setter;
    }

    private float trackX() { return x + w * 0.50f; }
    private float trackW() { return w - w * 0.50f - 112; }
    private float target() { return (getter.getAsInt() - min) / (float) (max - min); }

    @Override
    public void tick(float dt, boolean hover) {
        float t = target();
        shown = Float.isNaN(shown) ? t : approach(shown, t, dt, 22f);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float midY = y + h / 2f;
        float frac = Float.isNaN(shown) ? target() : shown;
        if (divider) {
            s.setColor(1f, 1f, 1f, 0.06f);
            s.rect(x, y, w, 1f);
        }
        s.setColor(Theme.INPUT);
        Draw.roundRect(s, trackX(), midY - 4, trackW(), 8, 4);
        s.setColor(Theme.ACCENT);
        Draw.roundRect(s, trackX(), midY - 4, Math.max(8f, trackW() * frac), 8, 4);
        s.setColor(1f, 1f, 1f, 1f);
        s.circle(trackX() + trackW() * frac, midY, dragging ? 12 : 10, 28);
    }

    @Override
    public void drawText(SpriteBatch b) {
        float midY = y + h / 2f;
        float lw = w * 0.50f - 24;
        if (hint.isEmpty()) {
            Draw.text(b, Fonts.body, label, x, midY, lw, Align.left, Theme.TEXT);
        } else {
            Draw.text(b, Fonts.body, label, x, y + h * 0.70f, lw, Align.left, Theme.TEXT);
            Draw.text(b, Fonts.small, Draw.fit(Fonts.small, hint, lw), x, y + h * 0.22f, lw, Align.left, Theme.TEXT_DIM);
        }
        Draw.text(b, Fonts.body, fmt.apply(getter.getAsInt()), x + w - 100, midY, 100, Align.right, Theme.ACCENT_LIGHT);
    }

    @Override
    public boolean press(float mx, float my) {
        if (mx >= trackX() - 20 && mx <= trackX() + trackW() + 20) {
            dragging = true;
            setFrom(mx);
            return true;
        }
        return false;
    }

    @Override
    public void drag(float mx, float my) {
        if (dragging) setFrom(mx);
    }

    @Override
    public void release() {
        dragging = false;
    }

    private void setFrom(float mx) {
        float f = Math.max(0f, Math.min(1f, (mx - trackX()) / trackW()));
        int raw = min + Math.round(f * (max - min));
        int snapped = min + Math.round((raw - min) / (float) step) * step;
        setter.accept(Math.max(min, Math.min(max, snapped)));
    }
}
