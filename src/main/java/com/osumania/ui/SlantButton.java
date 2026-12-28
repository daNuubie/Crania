package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/**
 * A slanted bottom-bar button like the ones in osu!lazer: a parallelogram with an icon and a label.
 * iconTop puts the icon above a small label (Mods, Random); otherwise the icon sits left of the label (Back).
 */
public class SlantButton extends Widget {
    private static final float SLANT = 14f;
    private static final Color DARK_A = new Color(0.13f, 0.12f, 0.19f, 0.96f);
    private static final Color DARK_B = new Color(0.24f, 0.22f, 0.34f, 0.98f);

    public String label;
    public String badge;           // small pill at the top right (null = none)
    private final int icon;
    private final boolean primary, iconTop;
    private final Runnable onClick;
    private float anim;

    public SlantButton(String label, int icon, float x, float y, float w, float h,
                       boolean primary, boolean iconTop, Runnable onClick) {
        super(x, y, w, h);
        this.label = label;
        this.icon = icon;
        this.primary = primary;
        this.iconTop = iconTop;
        this.onClick = onClick;
    }

    @Override
    public void tick(float dt, boolean hover) {
        super.tick(dt, hover);
        anim = approach(anim, hover ? 1f : 0f, dt, 16f);
    }

    private static void quad(ShapeRenderer s, float x, float y, float w, float h) {
        s.triangle(x, y, x + w - SLANT, y, x + w, y + h);
        s.triangle(x, y, x + w, y + h, x + SLANT, y + h);
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        float g = anim * 2f + pressT * 2f;
        s.setColor(0f, 0f, 0f, 0.30f);
        quad(s, x - g + 2f, y - g - 3f, w + 2 * g, h + 2 * g);
        Color a = primary ? Theme.ACCENT_DARK : DARK_A, b = primary ? Theme.ACCENT : DARK_B;
        s.setColor(a.r + (b.r - a.r) * anim, a.g + (b.g - a.g) * anim, a.b + (b.b - a.b) * anim, enabled ? a.a : 0.35f);
        quad(s, x - g, y - g, w + 2 * g, h + 2 * g);
        s.setColor(1f, 1f, 1f, 0.10f + 0.06f * anim);   // soft highlight along the top edge
        s.rect(x + SLANT, y + h - 1.5f, w - SLANT * 2, 1.5f);

        Color ic = Theme.TEXT;
        if (iconTop) Icons.draw(s, icon, x + w / 2f, y + h - 15f, 20, ic);
        else Icons.draw(s, icon, x + 34f, y + h / 2f, 22, ic);
        if (badge != null) {
            s.setColor(Theme.ACCENT);
            Draw.roundRect(s, x + w - 38f, y + h - 22f, 26f, 18f, 9f);
        }
    }

    @Override
    public void drawText(SpriteBatch b) {
        Color tc = enabled ? Theme.TEXT : Theme.TEXT_DIM;
        if (iconTop) Draw.text(b, Fonts.small, label, x, y + 12f, w, Align.center, tc);
        else Draw.text(b, Fonts.body, label, x + 52f, y + h / 2f, w - 70f, Align.center, tc);
        if (badge != null) Draw.text(b, Fonts.small, badge, x + w - 38f, y + h - 13f, 26f, Align.center, Theme.TEXT);
    }

    @Override
    public boolean press(float mx, float my) {
        pressT = 1f;
        if (onClick != null) onClick.run();
        return true;
    }
}
