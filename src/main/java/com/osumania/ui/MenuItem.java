package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/**
 * A list entry with an icon, a title and an optional grey line under it.
 * PRIMARY = the big pink call to action, ROW = a card that slides on hover, NAV = a side menu entry.
 */
public class MenuItem extends Widget {
    public enum Kind { PRIMARY, ROW, NAV }

    public String label;
    public String sub = "";
    public String badge;
    public boolean selected;      // NAV only
    private final Kind kind;
    private final int icon;
    private final Runnable onClick;

    public MenuItem(Kind kind, String label, String sub, int icon, float x, float y, float w, float h, Runnable onClick) {
        super(x, y, w, h);
        this.kind = kind;
        this.label = label;
        this.sub = sub == null ? "" : sub;
        this.icon = icon;
        this.onClick = onClick;
    }

    private float slide() {
        return kind == Kind.ROW ? 8f * Ease.outCubic(hoverT) : 0f;
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float x0 = x + slide();
        float r = kind == Kind.NAV ? 12f : 16f;
        float press = 2f * Ease.outCubic(pressT);

        if (kind == Kind.PRIMARY) {
            s.setColor(0f, 0f, 0f, 0.26f);
            Draw.roundRect(s, x0, y - 4, w, h, r);
            s.setColor(new Color(Theme.ACCENT).lerp(Theme.ACCENT_LIGHT, hoverT * 0.8f));
            Draw.roundRect(s, x0, y - press, w, h, r);
            s.setColor(1f, 1f, 1f, 0.18f);
            s.rect(x0 + r, y + h - 2 - press, w - 2 * r, 2f);
            Icons.draw(s, icon, x0 + 38, y + h / 2f - press, 28, Color.WHITE);
        } else if (kind == Kind.ROW) {
            s.setColor(0f, 0f, 0f, 0.20f);
            Draw.roundRect(s, x0, y - 3, w, h, r);
            s.setColor(new Color(Theme.GLASS_LIGHT).lerp(Theme.PANEL_HOVER, hoverT * 0.85f));
            Draw.roundRect(s, x0, y - press, w, h, r);
            s.setColor(1f, 1f, 1f, 0.06f);
            s.rect(x0 + r, y + h - 1.5f - press, w - 2 * r, 1.5f);
            s.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, hoverT);
            Draw.roundRect(s, x0 + 8, y + 14 - press, 4, h - 28, 2);
            Icons.draw(s, icon, x0 + 38, y + h / 2f - press, 24,
                    new Color(Theme.ACCENT_LIGHT).lerp(Color.WHITE, hoverT * 0.6f));
        } else {
            if (selected) {
                s.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0.16f);
                Draw.roundRect(s, x, y, w, h, r);
                s.setColor(Theme.ACCENT);
                Draw.roundRect(s, x + 4, y + 12, 4, h - 24, 2);
            } else if (hoverT > 0.02f) {
                s.setColor(1f, 1f, 1f, 0.06f * hoverT);
                Draw.roundRect(s, x, y, w, h, r);
            }
            Icons.draw(s, icon, x + 34, y + h / 2f, 22, selected ? Theme.ACCENT_LIGHT : Theme.TEXT_DIM);
        }

        if (badge != null) {
            s.setColor(Theme.ACCENT);
            Draw.roundRect(s, x0 + w - 78f, y + h / 2f - 13f, 60f, 26f, 13f);
        }
    }

    @Override
    public void drawText(SpriteBatch b) {
        float x0 = x + slide();
        float tx = x0 + (kind == Kind.NAV ? 62 : 76);
        float tw = w - (tx - x0) - (badge != null ? 90 : 24);
        Color main = (kind == Kind.NAV && !selected) ? Theme.TEXT_DIM : Theme.TEXT;
        Color dim = kind == Kind.PRIMARY ? new Color(1f, 1f, 1f, 0.85f) : Theme.TEXT_DIM;
        if (sub.isEmpty()) {
            Draw.text(b, Fonts.body, label, tx, y + h / 2f, tw, Align.left, main);
        } else {
            Draw.text(b, Fonts.body, label, tx, y + h * 0.66f, tw, Align.left, main);
            Draw.text(b, Fonts.small, Draw.fit(Fonts.small, sub, tw), tx, y + h * 0.26f, tw, Align.left, dim);
        }
        if (badge != null) {
            Draw.text(b, Fonts.small, badge, x0 + w - 78f, y + h / 2f, 60f, Align.center, Theme.TEXT);
        }
    }

    @Override
    public boolean press(float mx, float my) {
        pressT = 1f;
        if (onClick != null) onClick.run();
        return true;
    }
}
