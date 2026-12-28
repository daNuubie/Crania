package com.osumania.screens;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.utils.Align;
import com.osumania.audio.Voice;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Theme;

/**
 * The welcome screen: a rising whoosh, the logo hits, a voice says hello. Press any key or click to skip.
 * Turn it off in Settings > Audio ("Intro and outro").
 */
public class IntroScreen extends MenuScreen {
    private static final float CX = 640, CY = 380;
    private static final float IMPACT = 1.3f;
    private static final float VOICE_AT = 1.45f;
    private static final String LINE = "Welcome to Crania";

    private final Voice.Clip sting = Voice.load("intro_sting", 3.8f);
    private final Voice.Clip voice = Settings.voiceLines ? Voice.load("welcome", 2.4f) : null;
    private final float end;
    private boolean started, voicePlayed, leaving;

    public IntroScreen(OsuManiaGame game) {
        super(game);
        showTopBar = false;
        slideWidgets = false;
        shapes.setAutoShapeType(true);   // lets drawShapesExtra switch between filled shapes and ring outlines
        end = Math.min(6f, VOICE_AT + (voice != null ? voice.seconds : 1.2f) + 0.5f);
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
        if (time >= end) finish();
    }

    private void finish() {
        if (leaving) return;
        leaving = true;
        game.switchTo(new MainMenuScreen(game));
    }

    @Override
    protected void drawShapesExtra() {
        float t = time;
        // black until the logo lands, then it clears to reveal the menu background
        float black = t < IMPACT ? 1f : 1f - Draw.easeOutCubic((t - IMPACT) / 0.9f);
        shapes.setColor(0f, 0f, 0f, black);
        shapes.rect(0, 0, W, H);

        // rings that close in on the centre before the hit
        if (t > 0.2f && t < IMPACT + 0.05f) {
            float p = Draw.clamp01((t - 0.2f) / (IMPACT - 0.2f));
            shapes.set(ShapeType.Line);
            for (int i = 0; i < 3; i++) {
                float r = 190f + (520f + i * 80f - 190f) * (1f - (float) Math.pow(p, 1.6));
                shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0.65f * p * (1f - i * 0.25f));
                shapes.circle(CX, CY, r, 120);
            }
            shapes.set(ShapeType.Filled);
        }

        if (t >= IMPACT) {
            float a = t - IMPACT;
            // flash and shock waves
            if (a < 0.35f) {
                shapes.setColor(1f, 1f, 1f, 0.30f * (1f - a / 0.35f));
                shapes.rect(0, 0, W, H);
            }
            if (a < 1.1f) {
                shapes.set(ShapeType.Line);
                for (int i = 0; i < 3; i++) {
                    float ra = a - i * 0.08f;
                    if (ra <= 0f) continue;
                    shapes.setColor(Theme.ACCENT_LIGHT.r, Theme.ACCENT_LIGHT.g, Theme.ACCENT_LIGHT.b, 0.55f * (1f - ra / 1.1f));
                    shapes.circle(CX, CY, 190f + ra * 820f, 120);
                }
                shapes.set(ShapeType.Filled);
            }

            // the logo, popping in
            float s = Math.max(0.01f, Draw.easeOutBack(a / 0.7f));
            s *= 1f + 0.02f * (float) Math.sin(t * 6f) * Math.max(0f, 1f - a / 2f);

            // loudness ring that settles after the hit
            float fade = (float) Math.exp(-a * 2.0);
            for (int i = 0; i < 64; i++) {
                int k = i < 32 ? i : 63 - i;
                float lv = fade * (0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(k * 1.9f + a * 9f)));
                shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0.6f * Draw.clamp01(a * 4f));
                shapes.rect(CX - 2.5f, CY + 208f * s, 2.5f, -208f * s, 5f, 5f + lv * 56f, 1f, 1f, i * 360f / 64f);
            }
            shapes.setColor(1f, 0.4f, 0.67f, 0.12f);
            shapes.circle(CX, CY, 240 * s, 90);
            shapes.setColor(1f, 0.4f, 0.67f, 0.22f);
            shapes.circle(CX, CY, 205 * s, 90);
            shapes.setColor(Theme.ACCENT);
            shapes.circle(CX, CY, 180 * s, 90);
            shapes.setColor(Theme.ACCENT_DARK);
            shapes.circle(CX, CY, 152 * s, 90);
        }
    }

    @Override
    protected void drawExtra() {
        float t = time;
        if (t >= IMPACT) {
            float a = t - IMPACT;
            float s = Math.max(0.01f, Draw.easeOutBack(a / 0.7f));
            Draw.textScaled(batch, Fonts.title, "Crania", CX - 200, CY + 12, 400, Align.center,
                    new Color(1f, 1f, 1f, Draw.clamp01(a * 5f)), s);
            Draw.text(batch, Fonts.small, "rhythm game", CX - 200, CY - 38, 400, Align.center,
                    new Color(Theme.ACCENT_LIGHT.r, Theme.ACCENT_LIGHT.g, Theme.ACCENT_LIGHT.b, Draw.clamp01((a - 0.6f) * 3f)));
        }
        if (t >= VOICE_AT) {
            // the spoken line, typed out as it is said
            float span = Math.max(0.6f, voice != null ? voice.seconds * 0.6f : 1.0f);
            int chars = (int) (LINE.length() * Draw.clamp01((t - VOICE_AT) / span));
            Draw.text(batch, Fonts.heading, LINE.substring(0, chars), 0, 118, W, Align.center, Theme.TEXT);
        }
        if (t > 1.0f) {
            float a = 0.55f * Draw.clamp01((t - 1.0f) * 2f) * (1f - Draw.clamp01((t - (end - 0.5f)) * 2f));
            Draw.text(batch, Fonts.small, "Press any key to skip", 0, 40, W, Align.center,
                    new Color(Theme.TEXT_DIM.r, Theme.TEXT_DIM.g, Theme.TEXT_DIM.b, a));
        }
    }

    @Override
    protected boolean onKey(int keycode) {
        if (time > 0.4f) finish();
        return true;
    }

    @Override
    protected boolean onTouch(float mx, float my) {
        if (time > 0.4f) finish();
        return true;
    }

    @Override
    protected void onBack() {
        finish();
    }

    @Override
    public void dispose() {
        sting.dispose();
        if (voice != null) voice.dispose();
        super.dispose();
    }
}
