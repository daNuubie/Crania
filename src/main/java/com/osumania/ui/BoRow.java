package com.osumania.ui;

import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/**
 * One option row in the settings list: the name on the left, the value on the right. Three kinds:
 * a switch (On / Off), a slider (number with a track) and a choice (a list of names, shown with a chevron).
 * The selected row is drawn orange. All three work from the mouse and from the keyboard.
 */
public class BoRow extends Widget {
    public enum Kind { SWITCH, SLIDER, CHOICE }

    public final Kind kind;
    public final String label;
    public String hint = "";          // shown in the description panel
    public boolean preview;           // the description panel also shows the note preview for this row
    public boolean selected;
    public final String[] options;    // CHOICE only

    private final int min, max, step, def;
    private final IntSupplier getter;
    private final IntConsumer setter;
    private final Function<Integer, String> fmt;
    private boolean dragging;
    private float selT;
    private float swT = Float.NaN;       // switch position 0..1, animated
    private float shown = Float.NaN;

    private BoRow(Kind kind, String label, float x, float y, float w, float h, int min, int max, int step, int def,
                  String[] options, Function<Integer, String> fmt, IntSupplier getter, IntConsumer setter) {
        super(x, y, w, h);
        this.kind = kind;
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = step;
        this.def = def;
        this.options = options;
        this.fmt = fmt;
        this.getter = getter;
        this.setter = setter;
    }

    public static BoRow toggle(String label, float w, float h, boolean def,
                               java.util.function.BooleanSupplier get, java.util.function.Consumer<Boolean> set) {
        return new BoRow(Kind.SWITCH, label, 0, 0, w, h, 0, 1, 1, def ? 1 : 0, null, v -> v == 1 ? "On" : "Off",
                () -> get.getAsBoolean() ? 1 : 0, v -> set.accept(v == 1));
    }

    public static BoRow slider(String label, float w, float h, int min, int max, int step, int def,
                               Function<Integer, String> fmt, IntSupplier get, IntConsumer set) {
        return new BoRow(Kind.SLIDER, label, 0, 0, w, h, min, max, step, def, null, fmt, get, set);
    }

    public static BoRow choice(String label, float w, float h, String[] options, int def, IntSupplier get, IntConsumer set) {
        return new BoRow(Kind.CHOICE, label, 0, 0, w, h, 0, options.length - 1, 1, def, options, v -> options[v], get, set);
    }

    // ----- keyboard / mouse actions -----

    /** Left / right: a switch flips, a choice moves through its list (wrapping), a slider moves one step. */
    public void adjust(int dir) {
        int cur = getter.getAsInt();
        switch (kind) {
            case SWITCH: setter.accept(cur == 1 ? 0 : 1); break;
            case CHOICE: setter.accept((cur + dir + options.length) % options.length); break;
            default: setter.accept(Math.max(min, Math.min(max, cur + dir * step)));
        }
    }

    /** Enter / click: a switch flips, a choice goes to the next entry. A slider ignores it. */
    public void activate() {
        if (kind != Kind.SLIDER) adjust(1);
    }

    public void resetToDefault() {
        setter.accept(def);
    }

    public String valueText() {
        return fmt.apply(getter.getAsInt());
    }

    public int current() {
        return getter.getAsInt();
    }

    public String defaultText() {
        return fmt.apply(def);
    }

    // ----- layout of the value side -----

    private float valueX() { return x + w * 0.50f; }
    private float wellX() { return valueX() + 14; }
    private static final float WELL_W = 92;
    private float trackX() { return wellX() + WELL_W + 16; }
    private float trackW() { return x + w - 20 - trackX(); }

    @Override
    public void tick(float dt, boolean hover) {
        super.tick(dt, hover);
        selT = approach(selT, selected ? 1f : 0f, dt, 20f);
        if (kind == Kind.SWITCH) {
            float goal = getter.getAsInt() == 1 ? 1f : 0f;
            swT = Float.isNaN(swT) ? goal : approach(swT, goal, dt, 20f);
        }
        float t = (getter.getAsInt() - min) / (float) Math.max(1, max - min);
        shown = Float.isNaN(shown) ? t : approach(shown, t, dt, 22f);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float midY = y + h / 2f;
        float rad = 10f;
        s.setColor(BoStyle.ROW);
        Draw.roundRect(s, x, y, w, h, rad);
        s.setColor(BoStyle.ROW_VALUE);
        Draw.roundRect(s, valueX() + 4, y + 5, x + w - valueX() - 9, h - 10, 8);   // the value sits in an inset well
        if (selT > 0.01f) {
            Color l = BoStyle.SEL_L, r = BoStyle.SEL_R;
            Draw.gradientRoundRect(s, x, y, w, h, rad, new Color(l.r, l.g, l.b, selT), new Color(r.r, r.g, r.b, selT));
            s.setColor(1f, 1f, 1f, 0.18f * selT);
            s.rect(x + rad, y + h - 1.5f, w - 2 * rad, 1.5f);
        }

        if (kind == Kind.SWITCH) {
            float t = Float.isNaN(swT) ? 0f : swT;
            float px = x + w - 20 - 52, py = midY - 13;
            if (selected) s.setColor(0.03f + 0.97f * t, 0.03f + 0.97f * t, 0.03f + 0.97f * t, 0.30f + 0.55f * t);
            else s.setColor(0.03f + 0.97f * t, 0.03f + 0.59f * t, 0.03f + 0.11f * t, 0.95f - 0.10f * t);
            Draw.roundRect(s, px, py, 52, 26, 13);
            s.setColor(1f, 1f, 1f, 0.55f + 0.45f * t);
            s.circle(px + 14 + 24 * t, midY, 8.5f, 24);
        } else if (kind == Kind.SLIDER) {
            s.setColor(BoStyle.WELL);
            Draw.roundRect(s, wellX(), midY - 15, WELL_W, 30, 8);
            float frac = Float.isNaN(shown) ? 0f : shown;
            s.setColor(Theme.INPUT);
            Draw.roundRect(s, trackX(), midY - 3, trackW(), 6, 3);
            s.setColor(1f, 1f, 1f, selected ? 1f : 0.80f);
            Draw.roundRect(s, trackX(), midY - 3, Math.max(6f, trackW() * frac), 6, 3);
            s.circle(trackX() + trackW() * frac, midY, 9f, 24);
        } else {
            float cx = x + w - 34;
            s.setColor(1f, 1f, 1f, 0.95f);
            s.rectLine(cx - 8, midY + 3, cx, midY - 5, 2.5f);
            s.rectLine(cx, midY - 5, cx + 8, midY + 3, 2.5f);
        }
    }

    @Override
    public void drawText(SpriteBatch b) {
        float midY = y + h / 2f;
        Draw.text(b, Fonts.body, Draw.fit(Fonts.body, label, w * 0.5f - 34), x + 20, midY, w * 0.5f - 30, Align.left, selected ? Theme.TEXT : BoStyle.TEXT);
        if (kind == Kind.SLIDER) {
            Draw.text(b, Fonts.small, valueText(), wellX(), midY, WELL_W, Align.center, Theme.TEXT);
        } else {
            Draw.text(b, Fonts.body, valueText(), valueX() + 18, midY, w * 0.5f - 90, Align.left, Theme.TEXT);
        }
    }

    @Override
    public boolean press(float mx, float my) {
        if (kind == Kind.SLIDER) {
            if (mx >= trackX() - 12 && mx <= trackX() + trackW() + 12) {
                dragging = true;
                setFrom(mx);
            }
            return true;
        }
        activate();
        return true;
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
