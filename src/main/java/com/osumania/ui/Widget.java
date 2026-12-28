package com.osumania.ui;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

public abstract class Widget {
    public float x, y, w, h;
    public boolean enabled = true;
    public boolean visible = true;
    /** Drawn and clicked only inside the screen's widgetClip (a scrolling list). Plain widgets ignore it. */
    public boolean scrollable;
    protected float hoverT;   // 0..1, rises while the mouse is over the widget
    protected float pressT;   // 1 right after a press, fades back to 0

    protected Widget(float x, float y, float w, float h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public boolean contains(float px, float py) {
        return px >= x && px <= x + w && py >= y && py <= y + h;
    }

    /** Called every frame, for hover and toggle animations. */
    public void tick(float dt, boolean hover) {
        hoverT = approach(hoverT, (hover && enabled) ? 1f : 0f, dt, 14f);
        pressT = approach(pressT, 0f, dt, 7f);
    }

    public abstract void drawShape(ShapeRenderer s, boolean hover);

    public void drawText(SpriteBatch b) {}

    /** Returns true if the press was handled. */
    public boolean press(float mx, float my) {
        return false;
    }

    public void drag(float mx, float my) {}

    public void release() {}

    protected static float approach(float cur, float target, float dt, float speed) {
        return cur + (target - cur) * Math.min(1f, speed * dt);
    }
}
