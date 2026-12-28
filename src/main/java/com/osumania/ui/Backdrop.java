package com.osumania.ui;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.PixmapTextureData;

/**
 * A full-screen chart background image with a cross-fade when it changes.
 * The picture is decoded on a background thread, so changing it never freezes a frame; the old picture stays
 * visible until the new one is ready, then they cross-fade.
 */
public class Backdrop {
    /** Pictures bigger than this are shrunk while loading: they cover a 1280x720 layout, and big textures are slow to upload. */
    private static final int MAX_W = 2048, MAX_H = 1152;
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "backdrop-loader");
        t.setDaemon(true);
        return t;
    });

    private Texture cur, prev;
    private float curAlpha = 1f;

    private final Object lock = new Object();
    private int ticket;            // guarded by lock: only the newest request is used
    private boolean waiting;       // a picture was asked for and has not arrived (render thread only)
    private boolean hasResult;
    private Pixmap result;         // guarded by lock, null with hasResult = unreadable picture

    /** Fade to a new image (null = fade to nothing). */
    public void set(FileHandle file) {
        if (prev != null) prev.dispose();
        prev = cur;
        cur = null;
        curAlpha = 0f;
        final int mine;
        synchronized (lock) {
            mine = ++ticket;
            if (result != null) result.dispose();
            result = null;
            hasResult = false;
        }
        waiting = file != null && file.exists();
        if (!waiting) return;
        final FileHandle f = file;
        LOADER.execute(() -> {
            Pixmap p = null;
            synchronized (lock) {
                if (mine != ticket) return;   // a newer picture was asked for already
            }
            try {
                p = shrink(new Pixmap(f));
            } catch (Throwable e) {
                Gdx.app.error("Backdrop", "Could not load " + f.path(), e);
            }
            synchronized (lock) {
                if (mine != ticket) {
                    if (p != null) p.dispose();
                    return;
                }
                result = p;
                hasResult = true;
            }
        });
    }

    private static Pixmap shrink(Pixmap src) {
        int w = src.getWidth(), h = src.getHeight();
        if (w <= MAX_W && h <= MAX_H) return src;
        float s = Math.min(MAX_W / (float) w, MAX_H / (float) h);
        int nw = Math.max(1, Math.round(w * s)), nh = Math.max(1, Math.round(h * s));
        Pixmap out = new Pixmap(nw, nh, src.getFormat());
        out.setFilter(Pixmap.Filter.BiLinear);
        out.drawPixmap(src, 0, 0, w, h, 0, 0, nw, nh);
        src.dispose();
        return out;
    }

    public void update(float dt) {
        if (waiting) {
            Pixmap p = null;
            boolean got;
            synchronized (lock) {
                got = hasResult;
                if (got) {
                    p = result;
                    result = null;
                    hasResult = false;
                }
            }
            if (got) {
                waiting = false;
                if (p != null) {
                    try {
                        cur = new Texture(new PixmapTextureData(p, null, true, true));
                        cur.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
                    } catch (RuntimeException e) {
                        cur = null;
                    }
                }
            }
        }
        if (!waiting && curAlpha < 1f) {
            curAlpha = Math.min(1f, curAlpha + dt * 3.5f);
            if (curAlpha >= 1f && prev != null) {
                prev.dispose();
                prev = null;
            }
        }
    }

    /** dim = 0 (full brightness) to 1 (black). Draw inside batch.begin()/end(), 1280x720 coordinates. */
    public void draw(SpriteBatch b, float dim, float alpha) {
        drawTex(b, prev, dim, (1f - curAlpha) * alpha);
        drawTex(b, cur, dim, curAlpha * alpha);
    }

    private void drawTex(SpriteBatch b, Texture t, float dim, float a) {
        if (t == null || a <= 0f) return;
        float s = Math.max(1280f / t.getWidth(), 720f / t.getHeight());
        float w = t.getWidth() * s, h = t.getHeight() * s;
        float br = 1f - Math.max(0f, Math.min(1f, dim));
        b.setColor(br, br, br, a);
        b.draw(t, (1280f - w) / 2f, (720f - h) / 2f, w, h);
        b.setColor(1f, 1f, 1f, 1f);
    }

    public void dispose() {
        synchronized (lock) {
            ticket++;   // anything still loading is thrown away
            if (result != null) result.dispose();
            result = null;
            hasResult = false;
        }
        waiting = false;
        if (cur != null) cur.dispose();
        if (prev != null) prev.dispose();
        cur = null;
        prev = null;
    }
}
