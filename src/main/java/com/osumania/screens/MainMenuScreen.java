package com.osumania.screens;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import com.osumania.audio.MenuMusic;
import com.osumania.core.Changelog;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.ui.Button;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Icons;
import com.osumania.ui.MenuItem;
import com.osumania.ui.Theme;

public class MainMenuScreen extends MenuScreen {
    private static final float CX = 330, CY = 380;
    private static final float NP_X = 24, NP_Y = 24, NP_W = 480, NP_H = 72;

    public MainMenuScreen(OsuManiaGame game) {
        super(game);
        showTopBar = false;
        float bx = 690, bw = 520;
        widgets.add(new MenuItem(MenuItem.Kind.PRIMARY, "Play", "Pick a song and start playing", Icons.PLAY,
                bx, 462, bw, 84, () -> game.switchTo(new SongSelectScreen(game))));
        widgets.add(new MenuItem(MenuItem.Kind.ROW, "Chart Editor", "Make and edit your own charts", Icons.EDITOR,
                bx, 374, bw, 68, () -> game.switchTo(new EditorMenuScreen(game))));
        widgets.add(new MenuItem(MenuItem.Kind.ROW, "Settings", "Controls, audio, graphics and interface", Icons.SETTINGS,
                bx, 296, bw, 68, () -> game.switchTo(new SettingsScreen(game))));
        MenuItem log = new MenuItem(MenuItem.Kind.ROW, "Update Log", "See what is new in v" + Changelog.latestVersion(), Icons.LOG,
                bx, 218, bw, 68, () -> game.switchTo(new ChangelogScreen(game)));
        if (!Changelog.latestVersion().isEmpty() && !Changelog.latestVersion().equals(Settings.lastSeenLog)) {
            log.badge = "NEW";   // there is something you have not read yet
        }
        widgets.add(log);
        widgets.add(new MenuItem(MenuItem.Kind.ROW, "Exit", "Close the game", Icons.EXIT,
                bx, 140, bw, 68, () -> game.quit()));
        skipBtn = addButton("Next", NP_X + NP_W - 96, NP_Y + 19, 78, 34, Button.Style.SECONDARY, () -> {
            if (music() != null) music().skip();
        });
        skipBtn.small = true;
    }

    private Button skipBtn;
    private float shownPulse;

    private MenuMusic music() {
        return game.menuMusic();
    }

    /** Loudness for ring bar i of n, mirrored left/right so the ring is symmetrical. */
    private float barLevel(int i, int n) {
        MenuMusic m = music();
        int k = i < n / 2 ? i : n - 1 - i;
        float lv = m == null ? -1f : m.level(-(long) k * 28);
        if (lv < 0f) {   // no analysis yet: fake it from the beat
            return shownPulse * (0.45f + 0.35f * (float) Math.sin(k * 0.8f + time * 5f));
        }
        return lv;
    }

    @Override
    protected void update(float dt) {
        float target = music() == null ? 0f : music().pulse();
        shownPulse += (target - shownPulse) * Math.min(1f, 18f * dt);   // smooth, but still snappy on the beat
        skipBtn.visible = music() != null && music().playing();
    }

    private float logoScale() {
        float intro = Draw.easeOutBack(time / 0.9f);
        float pulse = 1f + 0.02f * (float) Math.sin(time * 3f) + 0.05f * shownPulse;
        return Math.max(0.01f, intro * pulse);
    }

    @Override
    protected void drawShapesExtra() {
        float sc = logoScale();
        // loudness ring around the logo
        if (music() != null && music().playing()) {
            int bars = 64;
            float inner = 208f * sc;
            float fadeIn = Draw.clamp01(time / 1.2f);
            for (int i = 0; i < bars; i++) {
                float len = 5f + barLevel(i, bars) * 52f;
                shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0.6f * fadeIn);
                shapes.rect(CX - 2.5f, CY + inner, 2.5f, -inner, 5f, len, 1f, 1f, i * 360f / bars);
            }
        }
        // expanding ripples
        for (int k = 0; k < 2; k++) {
            float age = (time * 0.6f + k * 0.5f) % 1f;
            shapes.setColor(1f, 0.4f, 0.67f, 0.16f * (1f - age) * Draw.clamp01(time / 1.2f));
            shapes.circle(CX, CY, 185 * sc + age * 150f, 90);
        }
        shapes.setColor(1f, 0.4f, 0.67f, 0.22f);
        shapes.circle(CX, CY, 205 * sc, 90);
        shapes.setColor(Theme.ACCENT);
        shapes.circle(CX, CY, 180 * sc, 90);
        shapes.setColor(Theme.ACCENT_DARK);
        shapes.circle(CX, CY, 152 * sc, 90);

        if (music() != null && music().playing()) {
            Draw.panel(shapes, NP_X, NP_Y, NP_W, NP_H, 16, Theme.GLASS);
            // little equaliser bars
            for (int i = 0; i < 4; i++) {
                float lv = Math.max(0.15f, Math.min(1f, shownPulse * 0.7f + 0.3f * (0.5f + 0.5f * (float) Math.sin(time * 6f + i * 1.7f))));
                shapes.setColor(Theme.ACCENT);
                Draw.roundRect(shapes, NP_X + 20 + i * 8, NP_Y + 20, 5, 6 + 26 * lv, 2.5f);
            }
        }
    }

    @Override
    protected void drawExtra() {
        float sc = logoScale();
        float a = Draw.clamp01((time - 0.3f) / 0.4f);
        Draw.textScaled(batch, Fonts.title, "Crania", CX - 200, CY + 12, 400, Align.center, new Color(1f, 1f, 1f, a), sc);
        Draw.textScaled(batch, Fonts.small, "a bootleg mania game", CX - 200, CY - 38, 400, Align.center,
                new Color(Theme.ACCENT_LIGHT.r, Theme.ACCENT_LIGHT.g, Theme.ACCENT_LIGHT.b, a), sc);
        Draw.text(batch, Fonts.small, "v" + Changelog.latestVersion() + "   |   drop .osz files onto the window to import",
                W - 640, 30, 616, Align.right, Theme.TEXT_DIM);
        if (music() != null && music().playing()) {
            Draw.text(batch, Fonts.small, Draw.caps("Now playing"), NP_X + 64, NP_Y + NP_H - 20, 200, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.body, Draw.fit(Fonts.body, music().nowPlaying(), NP_W - 64 - 110),
                    NP_X + 64, NP_Y + 26, NP_W - 64 - 110, Align.left, Theme.TEXT);
        }
    }

    @Override
    protected void onBack() {
        game.quit();
    }
}
