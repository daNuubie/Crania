package com.osumania.ui;

import java.util.Objects;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/** Holds the one chart background image that is currently shown. */
public final class Backgrounds {
    private static Texture tex;
    private static String path;

    private Backgrounds() {}

    /** Show this image (null = no background). Reloads only when the file changes. */
    public static void set(FileHandle file) {
        String p = file == null ? null : file.path();
        if (Objects.equals(p, path)) return;
        dispose();
        path = p;
        if (file != null && file.exists()) {
            try {
                tex = new Texture(file, true);
                tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
            } catch (Exception e) {
                Gdx.app.error("Backgrounds", "Could not load " + file.path(), e);
                tex = null;
            }
        }
    }

    public static boolean has() {
        return tex != null;
    }

    /** Draws the image scaled to cover the w x h area. SpriteBatch must be begun. */
    public static void draw(SpriteBatch b, float w, float h) {
        if (tex == null) return;
        float s = Math.max(w / tex.getWidth(), h / tex.getHeight());
        float tw = tex.getWidth() * s, th = tex.getHeight() * s;
        b.setColor(1f, 1f, 1f, 1f);
        b.draw(tex, (w - tw) / 2f, (h - th) / 2f, tw, th);
    }

    public static void dispose() {
        if (tex != null) tex.dispose();
        tex = null;
        path = null;
    }
}
