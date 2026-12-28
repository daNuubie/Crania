package com.osumania.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/** Small flat icons drawn with shapes, so the game needs no image files. Draw them in a Filled shape pass. */
public final class Icons {
    public static final int PLAY = 0, EDITOR = 1, SETTINGS = 2, LOG = 3, EXIT = 4,
            GAMEPLAY = 5, CONTROLS = 6, AUDIO = 7, GRAPHICS = 8, INTERFACE = 9,
            BACK = 10, SHUFFLE = 11, IMPORT = 12, SEARCH = 13, NONE = -1;

    private Icons() {}

    /** Draws icon id centred on (cx, cy), roughly size x size units. */
    public static void draw(ShapeRenderer s, int id, float cx, float cy, float size, Color c) {
        if (id < 0) return;
        float u = size / 24f;
        s.setColor(c);
        switch (id) {
            case PLAY:
                s.triangle(cx - 6 * u, cy - 9 * u, cx - 6 * u, cy + 9 * u, cx + 9 * u, cy);
                break;
            case EDITOR: {
                float[] hs = {8, 16, 22, 13, 6};
                for (int i = 0; i < hs.length; i++) {
                    float bx = cx + (i - 2) * 5.2f * u;
                    Draw.roundRect(s, bx - 1.7f * u, cy - hs[i] * u / 2f, 3.4f * u, hs[i] * u, 1.7f * u);
                }
                break;
            }
            case SETTINGS: {
                float[] ks = {-4, 5, -1};
                for (int i = 0; i < 3; i++) {
                    float yy = cy + (7 - i * 7) * u;
                    s.rect(cx - 10 * u, yy - 1.1f * u, 20 * u, 2.2f * u);
                    s.circle(cx + ks[i] * u, yy, 3.4f * u, 16);
                }
                break;
            }
            case LOG:        // list with bullets
                for (int i = 0; i < 3; i++) {
                    float yy = cy + (7 - i * 7) * u;
                    s.circle(cx - 8.5f * u, yy, 1.9f * u, 12);
                    s.rect(cx - 4 * u, yy - 1.1f * u, 14 * u, 2.2f * u);
                }
                break;
            case EXIT:       // an X
                s.rect(cx - 1.3f * u, cy - 9 * u, 1.3f * u, 9 * u, 2.6f * u, 18 * u, 1f, 1f, 45f);
                s.rect(cx - 1.3f * u, cy - 9 * u, 1.3f * u, 9 * u, 2.6f * u, 18 * u, 1f, 1f, -45f);
                break;
            case GAMEPLAY: {
                float[] ny = {5, -2, 8};
                for (int i = 0; i < 3; i++) {
                    float lx = cx + (i - 1) * 8 * u;
                    s.setColor(c.r, c.g, c.b, c.a * 0.35f);
                    s.rect(lx - 0.7f * u, cy - 10 * u, 1.4f * u, 20 * u);
                    s.setColor(c);
                    Draw.roundRect(s, lx - 3.2f * u, cy + ny[i] * u - 2f * u, 6.4f * u, 4f * u, 1.6f * u);
                }
                break;
            }
            case CONTROLS:   // keyboard keys
                for (int i = 0; i < 3; i++) Draw.roundRect(s, cx - 10 * u + i * 7.5f * u, cy + 1.5f * u, 5.5f * u, 6.5f * u, 1.4f * u);
                Draw.roundRect(s, cx - 10 * u, cy - 7.5f * u, 20 * u, 5.5f * u, 1.4f * u);
                break;
            case AUDIO:      // speaker
                s.rect(cx - 10 * u, cy - 3.5f * u, 5 * u, 7 * u);
                s.triangle(cx - 5 * u, cy - 3.5f * u, cx + 3 * u, cy - 9.5f * u, cx + 3 * u, cy + 9.5f * u);
                s.triangle(cx - 5 * u, cy - 3.5f * u, cx + 3 * u, cy + 9.5f * u, cx - 5 * u, cy + 3.5f * u);
                s.rect(cx + 6 * u, cy - 4 * u, 2 * u, 8 * u);
                s.rect(cx + 10 * u, cy - 7 * u, 2 * u, 14 * u);
                break;
            case GRAPHICS:   // monitor
                Draw.roundRect(s, cx - 10.5f * u, cy - 5 * u, 21 * u, 14 * u, 2.2f * u);
                s.rect(cx - 1.6f * u, cy - 8 * u, 3.2f * u, 3.2f * u);
                s.rect(cx - 5.5f * u, cy - 10 * u, 11 * u, 2.2f * u);
                break;
            case INTERFACE:  // window layout
                Draw.roundRect(s, cx - 10.5f * u, cy + 3.5f * u, 21 * u, 6 * u, 1.6f * u);
                Draw.roundRect(s, cx - 10.5f * u, cy - 9.5f * u, 7.5f * u, 11.5f * u, 1.6f * u);
                Draw.roundRect(s, cx - 1.5f * u, cy - 9.5f * u, 12 * u, 11.5f * u, 1.6f * u);
                break;
            case BACK:       // chevron pointing left
                s.rectLine(cx + 4 * u, cy + 8 * u, cx - 4 * u, cy, 3.2f * u);
                s.rectLine(cx - 4 * u, cy, cx + 4 * u, cy - 8 * u, 3.2f * u);
                break;
            case SHUFFLE:    // two crossing arrows
                s.rectLine(cx - 9 * u, cy - 6 * u, cx + 5 * u, cy + 6 * u, 2.4f * u);
                s.rectLine(cx - 9 * u, cy + 6 * u, cx + 5 * u, cy - 6 * u, 2.4f * u);
                s.triangle(cx + 11 * u, cy + 7 * u, cx + 3 * u, cy + 9 * u, cx + 6 * u, cy + 1 * u);
                s.triangle(cx + 11 * u, cy - 7 * u, cx + 3 * u, cy - 9 * u, cx + 6 * u, cy - 1 * u);
                break;
            case IMPORT:     // arrow into a tray
                s.rect(cx - 1.3f * u, cy - 1 * u, 2.6f * u, 10 * u);
                s.triangle(cx - 6 * u, cy - 1 * u, cx + 6 * u, cy - 1 * u, cx, cy - 8 * u);
                s.rect(cx - 9 * u, cy - 11 * u, 18 * u, 2.4f * u);
                break;
            case SEARCH: {
                float rx = cx - 2 * u, ry = cy + 2 * u, rr = 6.5f * u;
                int n = 20;
                for (int i = 0; i < n; i++) {
                    double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
                    s.rectLine(rx + (float) Math.cos(a0) * rr, ry + (float) Math.sin(a0) * rr,
                            rx + (float) Math.cos(a1) * rr, ry + (float) Math.sin(a1) * rr, 2.2f * u);
                }
                s.rectLine(cx + 3 * u, cy - 3 * u, cx + 9 * u, cy - 9 * u, 3f * u);
                break;
            }
            default:
                break;
        }
    }
}
