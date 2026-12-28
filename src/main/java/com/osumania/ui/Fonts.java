package com.osumania.ui;

import java.util.IdentityHashMap;
import java.util.Map;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;

/**
 * Crisp TrueType fonts (Poppins).
 *
 * The game lays everything out in a 1280x720 virtual space that is scaled to the window.
 * If the fonts were only built at 1x they would be stretched (blurry) in fullscreen, so they are
 * rebuilt at the window's real pixel size and drawn at 1/scale to keep the same layout size.
 */
public final class Fonts {
    public static BitmapFont small;    // 20 units
    public static BitmapFont body;     // 26 units
    public static BitmapFont heading;  // 34 units
    public static BitmapFont title;    // 56 units
    public static BitmapFont huge;     // 120 units, digits, grade letters and the word FAILED

    private static final String HUGE_CHARS = "0123456789SABCDFILE";
    private static final float STEP = 1f / 16f;      // font scales are rounded to this
    private static final float SETTLE = 0.35f;       // seconds the window must stay the same size

    private static final Map<BitmapFont, Float> base = new IdentityHashMap<>();
    private static FreeTypeFontGenerator reg, semi, bold;
    private static float built = -1f;   // scale the current fonts were built for
    private static float wanted = 1f;   // scale we want once the window settles
    private static float steady;
    private static float viewScale = 1f;

    private Fonts() {}

    public static void init() {
        viewScale = measure();
        wanted = quantize(viewScale);
        try {
            reg = new FreeTypeFontGenerator(Gdx.files.internal("fonts/Poppins-Regular.ttf"));
            semi = new FreeTypeFontGenerator(Gdx.files.internal("fonts/Poppins-SemiBold.ttf"));
            bold = new FreeTypeFontGenerator(Gdx.files.internal("fonts/Poppins-Bold.ttf"));
            rebuild(wanted);
        } catch (Throwable t) {
            Gdx.app.error("Fonts", "Could not load TrueType fonts, using the built-in font", t);
            disposeGenerators();
            base.clear();
            small = fallback(1.1f);
            body = fallback(1.5f);
            heading = fallback(2.0f);
            title = fallback(3.2f);
            huge = fallback(6.5f);
            built = wanted;
        }
    }

    // ---------------- scale tracking ----------------

    private static float measure() {
        if (Gdx.graphics == null) return 1f;
        int w = Gdx.graphics.getBackBufferWidth(), h = Gdx.graphics.getBackBufferHeight();
        if (w <= 0 || h <= 0) return 1f;
        return Math.min(w / 1280f, h / 720f);
    }

    private static float quantize(float s) {
        s = Math.max(0.5f, Math.min(4f, s));
        return Math.round(s / STEP) * STEP;
    }

    /** Call when the window size changes (including fullscreen switches). */
    public static void onResize() {
        viewScale = measure();
        wanted = quantize(viewScale);
        steady = 0f;
    }

    /** Call once per frame before drawing. Rebuilds the fonts after the window size has settled. */
    public static void update(float dt) {
        if (reg == null || Math.abs(wanted - built) < 1e-4f) return;
        steady += dt;
        if (steady < SETTLE) return;
        try {
            rebuild(wanted);
        } catch (Throwable t) {
            Gdx.app.error("Fonts", "Could not rebuild fonts for the new window size", t);
            built = wanted; // keep the old ones, do not retry every frame
        }
    }

    /** Real pixels per virtual unit (1.0 at 1280x720, 1.5 at 1920x1080). */
    public static float viewScale() {
        return viewScale;
    }

    /** Snap a virtual coordinate to a whole screen pixel so text stays sharp. */
    public static float snap(float v) {
        float s = viewScale;
        return Math.round(v * s) / s;
    }

    /** The font's normal draw scale (1/ratio). Draw.textScaled multiplies this. */
    public static float baseScale(BitmapFont f) {
        Float v = base.get(f);
        return v == null ? 1f : v;
    }

    // ---------------- building ----------------

    private static void rebuild(float scale) {
        BitmapFont[] old = {small, body, heading, title, huge};
        base.clear();
        small = make(reg, 20, FreeTypeFontGenerator.DEFAULT_CHARS, scale);
        body = make(reg, 26, FreeTypeFontGenerator.DEFAULT_CHARS, scale);
        heading = make(semi, 34, FreeTypeFontGenerator.DEFAULT_CHARS, scale);
        title = make(bold, 56, FreeTypeFontGenerator.DEFAULT_CHARS, scale);
        huge = make(bold, 120, HUGE_CHARS, scale);
        built = scale;
        for (BitmapFont f : old) if (f != null) f.dispose();
    }

    private static BitmapFont make(FreeTypeFontGenerator gen, int size, String chars, float scale) {
        int px = Math.max(8, Math.round(size * scale));
        FreeTypeFontParameter p = new FreeTypeFontParameter();
        p.size = px;
        p.characters = chars;
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        BitmapFont f = gen.generateFont(p);
        float ratio = px / (float) size;       // built pixels per virtual unit
        float s = 1f / ratio;
        f.getData().setScale(s);
        f.setUseIntegerPositions(false);       // Draw.text snaps to real pixels itself
        base.put(f, s);
        return f;
    }

    private static BitmapFont fallback(float scale) {
        BitmapFont f = new BitmapFont();
        f.getData().setScale(scale);
        f.setUseIntegerPositions(false);
        base.put(f, scale);
        return f;
    }

    private static void disposeGenerators() {
        if (reg != null) reg.dispose();
        if (semi != null) semi.dispose();
        if (bold != null) bold.dispose();
        reg = semi = bold = null;
    }

    public static void dispose() {
        if (small != null) small.dispose();
        if (body != null) body.dispose();
        if (heading != null) heading.dispose();
        if (title != null) title.dispose();
        if (huge != null) huge.dispose();
        disposeGenerators();
    }
}
