package com.osumania.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import com.osumania.audio.Voice;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.core.WindowFx;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Theme;

/**
 * The goodbye screen: a voice says goodbye, then the whole window fades away and the game closes.
 * Shown when you press Exit or close the window. Press any key or click to hurry it along.
 */
public class OutroScreen extends MenuScreen {
    private static final float CX = 640, CY = 390;
    private static final float VOICE_AT = 0.35f;
    private static final float FADE = 0.8f;
    private static final String LINE = "See you next time";

    private final Voice.Clip sting = Voice.load("outro_sting", 2.6f);
    private final Voice.Clip voice = Settings.voiceLines ? Voice.load("goodbye", 2.3f) : null;
    private float fadeStart;
    private boolean started, voicePlayed, closed;

    public OutroScreen(OsuManiaGame game) {
        super(game);
        showTopBar = false;
        slideWidgets = false;
        fadeStart = VOICE_AT + (voice != null ? voice.seconds : 0.8f) + 0.15f;
    }

    private float fade() {
        return Draw.clamp01((time - fadeStart) / FADE);
    }

    @Override
    protected void update(float dt) {
        if (!started) {
            started = true;
            sting.play();
        }
        if (voice != null && !voicePlayed && time >= VOICE_AT) {
            voicePlayed = true;
            voice.play();
        }
        float f = fade();
        if (f > 0f) WindowFx.setOpacity(1f - Draw.easeOutCubic(f));
        if (!closed && f >= 1f) {
            closed = true;
            WindowFx.setOpacity(0f);
            Gdx.app.exit();
        }
    }

    @Override
    protected void drawShapesExtra() {
        float t = time;
        float in = Draw.clamp01(t / 0.5f);
        float f = fade();
        float s = (0.92f + 0.08f * (1f - f)) * (0.9f + 0.1f * Draw.easeOutCubic(in));
        float gone = 1f - f;
        shapes.setColor(1f, 0.4f, 0.67f, 0.10f * in * gone);
        shapes.circle(CX, CY, 175 * s, 90);
        shapes.setColor(1f, 0.4f, 0.67f, 0.20f * in * gone);
        shapes.circle(CX, CY, 150 * s, 90);
        shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, in * gone);
        shapes.circle(CX, CY, 132 * s, 90);
        shapes.setColor(Theme.ACCENT_DARK.r, Theme.ACCENT_DARK.g, Theme.ACCENT_DARK.b, in * gone);
        shapes.circle(CX, CY, 112 * s, 90);

        // darkens while it fades out (the window itself also turns transparent)
        shapes.setColor(0f, 0f, 0f, (Gdx.graphics.isFullscreen() ? 1f : 0.85f) * Draw.easeOutCubic(f));
        shapes.rect(0, 0, W, H);
    }

    @Override
    protected void drawExtra() {
        float t = time;
        float in = Draw.clamp01(t / 0.5f);
        float gone = 1f - fade();
        Draw.text(batch, Fonts.heading, "Crania", CX - 150, CY + 6, 300, Align.center, new Color(1f, 1f, 1f, in * gone));
        if (t >= VOICE_AT) {
            float span = Math.max(0.6f, voice != null ? voice.seconds * 0.7f : 0.8f);
            int chars = (int) (LINE.length() * Draw.clamp01((t - VOICE_AT) / span));
            Draw.text(batch, Fonts.heading, LINE.substring(0, chars), 0, 190, W, Align.center, new Color(1f, 1f, 1f, gone));
            Draw.text(batch, Fonts.small, "Thanks for playing", 0, 150, W, Align.center,
                    new Color(Theme.TEXT_DIM.r, Theme.TEXT_DIM.g, Theme.TEXT_DIM.b, Draw.clamp01((t - 0.9f) * 2f) * gone));
        }
    }

    private void hurry() {
        if (fade() > 0f) {
            if (!closed) {
                closed = true;
                WindowFx.setOpacity(0f);
                Gdx.app.exit();
            }
        } else {
            time = fadeStart;
        }
    }

    @Override
    protected boolean onKey(int keycode) {
        hurry();
        return true;
    }

    @Override
    protected boolean onTouch(float mx, float my) {
        hurry();
        return true;
    }

    @Override
    protected void onBack() {
        hurry();
    }

    @Override
    public void dispose() {
        sting.dispose();
        if (voice != null) voice.dispose();
        super.dispose();
    }
}
