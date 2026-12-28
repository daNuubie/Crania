package com.osumania.screens;

import com.badlogic.gdx.graphics.Color;

/** One line of text in the practice panel (rebuilt every frame by PlayScreen). */
final class PracticeText {
    final String s;
    final float x, y, w;
    final int align;
    final Color c;

    PracticeText(String s, float x, float y, float w, int align, Color c) {
        this.s = s;
        this.x = x;
        this.y = y;
        this.w = w;
        this.align = align;
        this.c = c;
    }
}
