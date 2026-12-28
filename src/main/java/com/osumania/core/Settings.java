package com.osumania.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;
import com.osumania.gameplay.ScrollSpeed;

/** Player settings, saved between runs. */
public final class Settings {
    public static final int SCROLL_MIN = ScrollSpeed.MIN, SCROLL_MAX = ScrollSpeed.MAX;   // steps of 0.05x: 5 = 0.25x, 20 = 1.0x (normal), 140 = 7.0x
    public static final String[] SONG_INFO_NAMES = {"Timer", "Progress bar", "Off"};
    public static final int OFFSET_MIN = -300, OFFSET_MAX = 300;
    public static final int MIN_KEYS = 1, MAX_KEYS = 9;

    public static int scrollMul = ScrollSpeed.DEFAULT;   // 1.0x
    public static int offsetMs = 0;
    public static int masterVolume = 100, musicVolume = 70, effectVolume = 80;
    public static int backgroundDim = 70;
    public static boolean showBackground = true;
    public static boolean showVideo = true;      // play the chart's background video (needs ffmpeg)
    public static boolean showHpBar = true;
    /** Charts that change scroll speed (SV, green lines) always do. Core feature, not an option. */
    public static final boolean scrollVelocity = true;
    /** BPM scrolling is always "Song changes only": the song's main BPM scrolls at your scroll speed, and only BPM changes inside the song speed things up or slow them down. Core feature, not an option. */
    public static final int bpmScrollMode = 1;
    /** osu! standard maps are always turned into mania charts. Core feature, not an option. */
    public static final boolean convertStandard = true;
    public static boolean hitSounds = true;
    public static boolean hitEffects = true;
    public static boolean hitErrorBar = true;
    /** The ghost tapping mode: 0 = ManiaClassic (osu!mania timing, precise long notes), 1 = CraniaClassic (default), 2 = FNF. */
    public static int hitWindowMode = 1;
    public static final String[] HIT_WINDOW_NAMES = {"ManiaClassic", "CraniaClassic", "FNF"};
    public static boolean showFps = false;
    public static String lastSeenLog = "";   // newest update log version you opened
    // gameplay interface
    public static boolean showCombo = true, comboBump = true, showJudgement = true;
    public static boolean showScore = true;
    public static int songInfo = 0;               // 0 timer under the song name, 1 progress bar, 2 off
    public static boolean showCounters = true;   // live MARVELOUS / PERFECT / ... counts while playing
    // how the notes look
    public static int noteStyle = 1;          // 0 Bar, 1 Circle, 2 Arrow
    public static int noteColors = 3;         // 0 Alternate, 1 osu!, 2 Lane colors, 3 Lavender
    public static int noteSize = 115;
    public static int holdOpacity = 45;       // percent, the trail of a hold note
    public static int comboSize = 100;
    public static int comboOpacity = 90;
    public static int comboPos = 0;
    public static final String[] COMBO_POSITIONS = {"Center", "Top", "Bottom", "Left side", "Right side"};
    // menu music
    public static boolean menuMusic = true, songPreview = true;
    public static boolean introOutro = true, voiceLines = true;   // welcome and goodbye screens, spoken lines
    public static boolean fullscreen = false;
    public static boolean vsync = false;

    /** binds[k] = key codes for k-key mode (k = 1..9). */
    public static final int[][] binds = new int[MAX_KEYS + 1][];

    static {
        for (int k = MIN_KEYS; k <= MAX_KEYS; k++) binds[k] = defaults(k);
    }

    private Settings() {}

    /** 1.0x = 400 px/s. */
    /** 0.25x to 7.0x, see {@link ScrollSpeed}. */
    public static float scrollPxPerSec() { return ScrollSpeed.pxPerSec(scrollMul); }
    public static float musicVol() { return masterVolume / 100f * musicVolume / 100f; }
    public static float effectVol() { return masterVolume / 100f * effectVolume / 100f; }

    public static int[] defaults(int k) {
        switch (k) {
            case 1:  return new int[]{Input.Keys.SPACE};
            case 2:  return new int[]{Input.Keys.F, Input.Keys.J};
            case 3:  return new int[]{Input.Keys.F, Input.Keys.SPACE, Input.Keys.J};
            case 4:  return new int[]{Input.Keys.D, Input.Keys.F, Input.Keys.J, Input.Keys.K};
            case 5:  return new int[]{Input.Keys.D, Input.Keys.F, Input.Keys.SPACE, Input.Keys.J, Input.Keys.K};
            case 6:  return new int[]{Input.Keys.S, Input.Keys.D, Input.Keys.F, Input.Keys.J, Input.Keys.K, Input.Keys.L};
            case 7:  return new int[]{Input.Keys.S, Input.Keys.D, Input.Keys.F, Input.Keys.SPACE, Input.Keys.J, Input.Keys.K, Input.Keys.L};
            case 8:  return new int[]{Input.Keys.A, Input.Keys.S, Input.Keys.D, Input.Keys.F, Input.Keys.J, Input.Keys.K, Input.Keys.L, Input.Keys.SEMICOLON};
            default: return new int[]{Input.Keys.A, Input.Keys.S, Input.Keys.D, Input.Keys.F, Input.Keys.SPACE, Input.Keys.J, Input.Keys.K, Input.Keys.L, Input.Keys.SEMICOLON};
        }
    }

    public static void resetBinds(int k) {
        binds[k] = defaults(k);
    }

    /** Key codes for a chart with this many lanes. Unsupported counts get padding (unbound lanes). */
    public static int[] bindsFor(int keys) {
        int k = clamp(keys, MIN_KEYS, MAX_KEYS);
        if (keys == k) return binds[k];
        int[] r = new int[keys];
        for (int i = 0; i < keys; i++) r[i] = i < binds[k].length ? binds[k][i] : Input.Keys.UNKNOWN;
        return r;
    }

    public static void load() {
        Preferences p = Gdx.app.getPreferences("osumania");
        if (p.contains("scrollX20")) scrollMul = p.getInteger("scrollX20", ScrollSpeed.DEFAULT);
        else if (p.contains("scrollX")) scrollMul = p.getInteger("scrollX", 10) * 2;
        else if (p.contains("scrollMul")) scrollMul = ScrollSpeed.fromPx(p.getInteger("scrollMul", 20) * 40f);   // the old 0.5x to 7x scale
        else if (p.contains("scrollSpeed")) scrollMul = ScrollSpeed.fromPx(p.getInteger("scrollSpeed", 800));   // the oldest px/s setting
        scrollMul = clamp(scrollMul, SCROLL_MIN, SCROLL_MAX);
        offsetMs = clamp(p.getInteger("offsetMs", 0), OFFSET_MIN, OFFSET_MAX);
        masterVolume = clamp(p.getInteger("masterVolume", 100), 0, 100);
        musicVolume = clamp(p.getInteger("musicVolume", 70), 0, 100);
        effectVolume = clamp(p.getInteger("effectVolume", 80), 0, 100);
        backgroundDim = clamp(p.getInteger("backgroundDim", 70), 0, 100);
        showBackground = p.getBoolean("showBackground", true);
        showVideo = p.getBoolean("showVideo", true);
        showHpBar = p.getBoolean("showHpBar", true);
        hitSounds = p.getBoolean("hitSounds", true);
        hitEffects = p.getBoolean("hitEffects", true);
        hitErrorBar = p.getBoolean("hitErrorBar", true);
        hitWindowMode = clamp(p.getInteger("hitWindowMode", 1), 0, 2);
        showFps = p.getBoolean("showFps", false);
        lastSeenLog = p.getString("lastSeenLog", "");
        showCombo = p.getBoolean("showCombo", true);
        comboBump = p.getBoolean("comboBump", true);
        showJudgement = p.getBoolean("showJudgement", true);
        showScore = p.getBoolean("showScore", true);
        songInfo = p.contains("songInfo") ? clamp(p.getInteger("songInfo", 0), 0, 2) : (p.getBoolean("showProgress", true) ? 0 : 2);
        showCounters = p.getBoolean("showCounters", true);
        noteStyle = clamp(p.getInteger("noteStyle", 1), 0, 4);
        noteColors = clamp(p.getInteger("noteColors", 3), 0, 3);
        noteSize = clamp(p.getInteger("noteSize", 115), 60, 130);
        if (!p.getBoolean("lookV2", false)) {   // first run of the osu!mania look: move everyone to it once, they can change it back
            noteStyle = 1;
            noteColors = 3;
            noteSize = 115;
        }
        holdOpacity = clamp(p.getInteger("holdOpacity", 45), 10, 100);
        comboSize = clamp(p.getInteger("comboSize", 100), 50, 150);
        comboOpacity = clamp(p.getInteger("comboOpacity", 90), 10, 100);
        comboPos = clamp(p.getInteger("comboPos", 0), 0, COMBO_POSITIONS.length - 1);
        menuMusic = p.getBoolean("menuMusic", true);
        songPreview = p.getBoolean("songPreview", true);
        introOutro = p.getBoolean("introOutro", true);
        voiceLines = p.getBoolean("voiceLines", true);
        fullscreen = p.getBoolean("fullscreen", false);
        vsync = p.getBoolean("vsync", false);
        for (int k = MIN_KEYS; k <= MAX_KEYS; k++) {
            binds[k] = parseBinds(p.getString("binds" + k, ""), k);
        }
    }

    public static void save() {
        Preferences p = Gdx.app.getPreferences("osumania");
        p.putInteger("scrollX20", scrollMul);
        p.putInteger("offsetMs", offsetMs);
        p.putInteger("masterVolume", masterVolume);
        p.putInteger("musicVolume", musicVolume);
        p.putInteger("effectVolume", effectVolume);
        p.putInteger("backgroundDim", backgroundDim);
        p.putBoolean("showBackground", showBackground);
        p.putBoolean("showVideo", showVideo);
        p.putBoolean("showHpBar", showHpBar);
        p.putBoolean("hitSounds", hitSounds);
        p.putBoolean("hitEffects", hitEffects);
        p.putBoolean("hitErrorBar", hitErrorBar);
        p.putInteger("hitWindowMode", hitWindowMode);
        p.putBoolean("showFps", showFps);
        p.putString("lastSeenLog", lastSeenLog);
        p.putBoolean("showCombo", showCombo);
        p.putBoolean("comboBump", comboBump);
        p.putBoolean("showJudgement", showJudgement);
        p.putBoolean("showScore", showScore);
        p.putInteger("songInfo", songInfo);
        p.putBoolean("showCounters", showCounters);
        p.putBoolean("lookV2", true);
        p.putInteger("noteStyle", noteStyle);
        p.putInteger("noteColors", noteColors);
        p.putInteger("noteSize", noteSize);
        p.putInteger("holdOpacity", holdOpacity);
        p.putInteger("comboSize", comboSize);
        p.putInteger("comboOpacity", comboOpacity);
        p.putInteger("comboPos", comboPos);
        p.putBoolean("menuMusic", menuMusic);
        p.putBoolean("songPreview", songPreview);
        p.putBoolean("introOutro", introOutro);
        p.putBoolean("voiceLines", voiceLines);
        p.putBoolean("fullscreen", fullscreen);
        p.putBoolean("vsync", vsync);
        for (int k = MIN_KEYS; k <= MAX_KEYS; k++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < binds[k].length; i++) {
                if (i > 0) sb.append(',');
                sb.append(binds[k][i]);
            }
            p.putString("binds" + k, sb.toString());
        }
        p.flush();
    }

    public static void applyFullscreen() {
        if (fullscreen) Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        else Gdx.graphics.setWindowedMode(1280, 720);
    }

    public static void applyGraphics() {
        Gdx.graphics.setVSync(vsync);
    }

    private static int[] parseBinds(String s, int k) {
        try {
            String[] parts = s.split(",");
            if (parts.length != k) return defaults(k);
            int[] r = new int[k];
            for (int i = 0; i < k; i++) r[i] = Integer.parseInt(parts[i].trim());
            return r;
        } catch (NumberFormatException e) {
            return defaults(k);
        }
    }

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
