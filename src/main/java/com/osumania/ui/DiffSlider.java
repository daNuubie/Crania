package com.osumania.ui;

import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/**
 * A Song Setup style slider, like osu!'s: a title, a track with tick marks and the words at both ends
 * ("Easy" / "Insane"), the value on the right and a one line description under it.
 * Values are whole numbers (use tenths for 0.1 precision). Holding Shift switches from {@code step} to {@code fineStep}.
 * A disabled slider is drawn dim and ignores the mouse.
 */
public class DiffSlider extends Widget {
    public static final float ROW_H = 88f;
    private static final int TICKS = 10;

    private final String label, lowLabel, highLabel;
    private final int min, max, step, fineStep;
    private final Function<Integer, String> fmt;
    private final IntSupplier getter;
    private final IntConsumer setter;
    public String hint = "";
    private boolean dragging;
    private float shown = Float.NaN;

    public DiffSlider(String label, String lowLabel, String highLabel, float x, float y, float w,
                      int min, int max, int step, int fineStep, Function<Integer, String> fmt,
                      IntSupplier getter, IntConsumer setter) {
        super(x, y, w, ROW_H);
        this.label = label;
        this.lowLabel = lowLabel;
        this.highLabel = highLabel;
        this.min = min;
        this.max = max;
        this.step = Math.max(1, step);
        this.fineStep = Math.max(1, fineStep);
        this.fmt = fmt;
        this.getter = getter;
        this.setter = setter;
    }

    private float trackX() { return x + 250f; }
    private float trackW() { return w - 250f - 130f; }
    private float trackMidY() { return y + h - 26f; }
    private float target() { return Math.max(0f, Math.min(1f, (getter.getAsInt() - min) / (float) (max - min))); }

    @Override
    public void tick(float dt, boolean hover) {
        super.tick(dt, hover);
        float t = target();
        shown = Float.isNaN(shown) ? t : approach(shown, t, dt, 22f);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float a = enabled ? 1f : 0.4f;
        float frac = Float.isNaN(shown) ? target() : shown;
        float midY = trackMidY();
        s.setColor(1f, 1f, 1f, 0.06f);
        s.rect(x, y, w, 1f);
        s.setColor(Theme.INPUT.r, Theme.INPUT.g, Theme.INPUT.b, a);
        Draw.roundRect(s, trackX(), midY - 4, trackW(), 8, 4);
        s.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, a);
        Draw.roundRect(s, trackX(), midY - 4, Math.max(8f, trackW() * frac), 8, 4);
        s.setColor(1f, 1f, 1f, 0.25f * a);
        for (int i = 0; i <= TICKS; i++) s.rect(trackX() + trackW() * i / TICKS - 0.5f, midY - 18, 1f, 6f);
        s.setColor(1f, 1f, 1f, a);
        s.circle(trackX() + trackW() * frac, midY, dragging ? 12 : 10, 28);
    }

    @Override
    public void drawText(SpriteBatch b) {
        float a = enabled ? 1f : 0.45f;
        float midY = trackMidY();
        Draw.text(b, Fonts.body, label, x, midY, 236, Align.left, Draw.withAlpha(Theme.TEXT, a));
        Draw.text(b, Fonts.small, lowLabel, trackX(), y + 36, 120, Align.left, Draw.withAlpha(Theme.TEXT_DIM, a));
        Draw.text(b, Fonts.small, highLabel, trackX() + trackW() - 120, y + 36, 120, Align.right, Draw.withAlpha(Theme.TEXT_DIM, a));
        Draw.text(b, Fonts.body, fmt.apply(getter.getAsInt()), x + w - 110, midY, 110, Align.right,
                Draw.withAlpha(Theme.ACCENT_LIGHT, a));
        if (!hint.isEmpty()) {
            Draw.text(b, Fonts.small, Draw.fit(Fonts.small, hint, w - 20), x, y + 12, w - 20, Align.left,
                    Draw.withAlpha(Theme.TEXT_DIM, a));
        }
    }

    @Override
    public boolean press(float mx, float my) {
        if (!enabled) return false;
        if (mx >= trackX() - 20 && mx <= trackX() + trackW() + 20 && Math.abs(my - trackMidY()) <= 24) {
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

    private static boolean shiftDown() {
        return Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
    }

    private void setFrom(float mx) {
        float f = Math.max(0f, Math.min(1f, (mx - trackX()) / trackW()));
        int raw = min + Math.round(f * (max - min));
        int st = shiftDown() ? fineStep : step;
        int snapped = min + Math.round((raw - min) / (float) st) * st;
        snapped = Math.max(min, Math.min(max, snapped));
        if (snapped != getter.getAsInt()) setter.accept(snapped);
    }
}
