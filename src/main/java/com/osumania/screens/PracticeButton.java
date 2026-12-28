package com.osumania.screens;

/** One clickable button of the practice panel beside the lanes (rebuilt every frame by PlayScreen). */
final class PracticeButton {
    final String label;
    final float x, y, w, h;
    final boolean on;
    final Runnable act;

    PracticeButton(String label, float x, float y, float w, float h, boolean on, Runnable act) {
        this.label = label;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.on = on;
        this.act = act;
    }

    boolean contains(float px, float py) {
        return px >= x && px <= x + w && py >= y && py <= y + h;
    }
}
