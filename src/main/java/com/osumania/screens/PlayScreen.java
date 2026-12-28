package com.osumania.screens;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.TimeUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.osumania.audio.HitSounds;
import com.osumania.chart.Chart;
import com.osumania.chart.KeyConverter;
import com.osumania.chart.Note;
import com.osumania.chart.ScrollMap;
import com.osumania.chart.SpamSection;
import com.osumania.core.Conductor;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.gameplay.Judgement;
import com.osumania.gameplay.Mods;
import com.osumania.gameplay.Replay;
import com.osumania.gameplay.ScoreManager;
import com.osumania.gameplay.ScrollSpeed;
import com.osumania.gameplay.SkipGaps;
import com.osumania.gameplay.SpamJudge;
import com.osumania.ui.Backdrop;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.NoteSkin;
import com.osumania.ui.Theme;
import com.osumania.ui.Toast;
import com.osumania.video.VideoBackground;

public class PlayScreen extends ScreenAdapter {
    private static final int W = 1280, H = 720;
    private static final int LANE_W = 100;
    private static final int HIT_Y = 150;
    private static final float NOTE_H = 26f;
    private static final long LEAD_IN_MS = 2000;
    private static final long END_DELAY_MS = 2000;
    private static final int FX = 32;
    private static final int ERR = 24;
    private static final long FAIL_SCREEN_MS = 1800;

    private static final Color FLASH_BOTTOM = new Color(1f, 0.40f, 0.67f, 0.35f);
    private static final Color FLASH_TOP = new Color(1f, 0.40f, 0.67f, 0f);
    private static final Color MISS_RED = new Color(1f, 0.35f, 0.35f, 1f);

    private final OsuManiaGame game;
    private final Chart chart;            // the chart as played (Key Convert gives a converted copy)
    private final Chart origChart;        // the chart as it is on disk: what the results screen and the leaderboard use
    private final long startMs;           // where in the song to start (editor test play)
    private final MenuScreen returnTo;
    private final Replay replayIn;        // non-null = watching a replay: the keys are played back, not read
    private final MenuScreen replayBack;  // the screen a replay returns to (kept alive while it plays)
    private final OrthographicCamera camera = new OrthographicCamera();
    private final Viewport viewport = new FitViewport(W, H, camera);
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final boolean[] pressed;
    private final float[] padAnim;
    private final int stageW, stageX;

    private Backdrop backdrop;
    private VideoBackground video;
    private boolean videoWarned;
    private HitSounds hitBank;

    private ScoreManager score;
    private Conductor conductor;
    private Music music;
    private int[] binds;
    private List<List<Note>> laneNotes;
    private int[] nextIdx;
    // spam sections: any lane key counts as a press; the total is judged when the section ends
    private static final Color SPAM_COL = new Color(1f, 0.62f, 0.25f, 1f);
    private static final long MAX_INPUT_LAG_NS = 50_000_000L;   // a key event older than this is not trusted to be a timestamp
    private SpamSection[] spamList = new SpamSection[0];
    private int spamIdx, spamHits, spamTextHits = -1;
    private long spamPulseAt;
    private String spamText = "";
    private Note[] holding;
    private Judgement lastJudgement;
    private long lastJudgementAt;
    private long lastNoteTime;
    private SkipGaps skipGaps;        // stretches without notes that can be skipped (Enter)
    private boolean done, finishing;
    private float intro;
    private int prevCombo;
    private long comboBumpAt;
    private boolean failed;
    private long failedAt;
    private long failTime;       // song time the screen freezes at
    private float hpShown = 1f;

    // short-lived effects (ring buffers)
    private final int[] burstLane = new int[FX];
    private final long[] burstBorn = new long[FX];
    private final Color[] burstColor = new Color[FX];
    private int burstIdx;
    private final int[] ghostLane = new int[FX];
    private final long[] ghostTime = new long[FX], ghostEnd = new long[FX], ghostBorn = new long[FX];
    private int ghostIdx;
    private final float[] errDelta = new float[ERR];
    private final long[] errBorn = new long[ERR];
    private final Color[] errColor = new Color[ERR];
    private int errIdx;
    private float errAvg;   // moving average of recent hit offsets (ms, negative = early)

    // pause menu
    private static final long RESUME_COUNTDOWN_MS = 3000;
    private static final String[] PAUSE_ITEMS = {"Resume", "Retry", "Quit"};
    private static final String[] PRACTICE_PAUSE_ITEMS = {"Resume", "Restart", "Leave practice"};
    private static final float PAUSE_X = 480, PAUSE_W = 320, PAUSE_H = 56;
    private boolean paused;
    private long resumeAt;       // wall clock time the resume countdown ends, 0 = not counting down
    private int pauseSel;
    private final Vector2 mv = new Vector2();

    // feedback
    private final long[] pressAt;   // when each lane was last pressed (for the press flash, hit or not)
    private long comboBreakAt;
    private int comboBreakFrom;
    private boolean scrollDirty;    // scroll speed was changed in play and still has to be saved
    private static final Color OSU_BG = new Color(0.01f, 0.01f, 0.015f, 1f);
    private final Color tmpColor = new Color();
    private final Color tmpFade = new Color();
    private final Color textColor = new Color();   // reused for text so no Color is created per frame
    private static final Color[] JCOL = new Color[Judgement.ALL.length];   // one colour per judgement, never changed
    static {
        for (Judgement j : Judgement.ALL) JCOL[j.ordinal()] = Theme.judgement(j);
    }
    private static final Color HP_SCRATCH = new Color();
    private static final Color FAILED_RED = new Color(1f, 0.35f, 0.35f, 1f);
    // HUD strings, rebuilt only when the numbers change instead of every frame
    private String[] keyLabels = new String[0];
    private String titleStr = "";
    private int timerSecs = -1;
    private String timerStr = "";
    // replay playback rate (F5 / F6)
    private static final float[] RATES = {0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f, 5f, 7f};
    private int rateIdx = 3;                 // 1.0x
    private String replayLabel = "REPLAY";
    private int textJudged = -1, textCombo = -1;
    private String scoreStr = "", accStr = "", missStr = "", comboStr = "";
    private final String[] counterStr = new String[Judgement.ALL.length];
    private static final Color PRESS_TOP = new Color(1f, 0.75f, 0.9f, 0f);
    private static final Color FLASH_BOTTOM_OSU = new Color(1f, 1f, 1f, 0.15f);   // plain light lane glow for the osu!mania look
    private static final Color FLASH_TOP_OSU = new Color(1f, 1f, 1f, 0f);
    private static final Color PRESS_TOP_OSU = new Color(1f, 1f, 1f, 0f);

    // mods, read once per run in reset()
    private double od;                  // overall difficulty used for the hit windows (Easy lowers it)
    private int[] laneMap;              // chart lane -> screen lane (Mirror, Random)
    private boolean hiddenOn, fadeInOn, flashlightOn, autoOn;
    private String modsText = "";
    private Mods.State ms;              // the mods of this run (a replay brings its own)
    private int winMode;                // timing-window mode of this run (a replay brings its own)

    // replays
    private ScrollMap sv;                // scroll velocity: song time -> scroll position (flat when off)
    private Replay recording;           // inputs of this run, null for Auto, replays and editor test play
    private int replayIdx;
    private boolean replayWarned;

    // song speed of this run: Half / Double Time from the mods, times the practice speed. Hit windows follow it.
    private double runRate = 1.0;

    // practice mode (Song Select > Practice): no score saved, no fail, loop a section, checkpoints, speed on the fly
    private final boolean practice;
    private static final float[] PRACTICE_RATES = {0.5f, 0.6f, 0.7f, 0.75f, 0.8f, 0.9f, 1f, 1.1f, 1.2f, 1.25f, 1.3f, 1.4f, 1.5f, 1.75f, 2f};
    private int practiceIdx = 6;             // 1.0x
    private long loopA = -1, loopB = -1;     // loop start / end (song ms), -1 = not set
    private long checkpoint = -1;            // F7 sets it, F8 goes back to it
    private static final long PRE_ROLL_MS = 1000;

    // Practice panel: clickable controls beside the lanes (rebuilt every frame by layoutPractice), so practice has
    // its own look and is not a play screen with a text legend on top
    

    

    private static final String[] PRACTICE_HELP = {
            "[  ]   loop start / end", "\\   clear loop", "F7 / F8   checkpoint set / go",
            ",  .   seek 5 s (Shift 1 s)", "F5 / F6   speed", "R   restart     Esc   pause"};
    private final List<PracticeButton> pBtns = new ArrayList<>();
    private final List<PracticeText> pTexts = new ArrayList<>();
    private float pPx, pPy, pPw, pPh;
    private boolean practiceHelp;                                        // F1 toggles the shortcut list
    private long practiceHelpUntil = TimeUtils.millis() + 8000;    // shown on its own for the first seconds

    public PlayScreen(OsuManiaGame game, Chart chart) {
        this(game, chart, 0, null, null, null, false);
    }

    /** Practice mode: play a chart with a loop, checkpoints and speed control. Nothing is saved. */
    public PlayScreen(OsuManiaGame game, Chart chart, boolean practice) {
        this(game, chart, 0, null, null, null, practice);
    }

    public PlayScreen(OsuManiaGame game, Chart chart, long startMs, MenuScreen returnTo) {
        this(game, chart, startMs, returnTo, null, null, false);
    }

    /** Watch a replay. When it ends (or you leave it) the game goes back to {@code back}, which must stay alive. */
    public PlayScreen(OsuManiaGame game, Chart chart, Replay replay, MenuScreen back) {
        this(game, chart, 0, null, replay, back, false);
    }

    private PlayScreen(OsuManiaGame game, Chart chart, long startMs, MenuScreen returnTo, Replay replay, MenuScreen back,
                       boolean practice) {
        this.game = game;
        this.practice = practice && replay == null && returnTo == null;
        // Key Convert plays a converted copy; editor test play always uses the chart being edited
        Mods.State runMods = replay != null ? Mods.State.fromBits(replay.modBits) : Mods.current();
        this.origChart = chart;
        chart = (runMods.convertsKeys() && returnTo == null) ? KeyConverter.convert(chart, runMods.keyTarget) : chart;
        this.chart = chart;
        this.startMs = startMs;
        this.returnTo = returnTo;
        this.replayIn = replay;
        this.replayBack = back;
        this.pressed = new boolean[chart.keys];
        this.padAnim = new float[chart.keys];
        this.pressAt = new long[chart.keys];
        this.stageW = chart.keys * LANE_W;
        this.stageX = (W - stageW) / 2;
        chart.sortNotes();
        this.titleStr = chart.displayName() + " [" + chart.version + "]";

        if (Settings.showBackground && chart.background != null) {
            backdrop = new Backdrop();
            backdrop.set(chart.background);
        }
        if (Settings.hitSounds) {
            hitBank = new HitSounds(chart);
            hitBank.preload();
        }
        reset();
        if (replayIn != null && !replayWarned) {
            if (replayIn.noteCount != chart.notes.size()) {
                replayWarned = true;
                Toast.show("This chart was edited after the replay was recorded");
            } else if (replayIn.isLegacy()) {
                replayWarned = true;
                Toast.show("Recorded with older judging rules, so the score may differ a little");
            }
        }
    }

    /** The inputs recorded in this run (null for Auto, replays and editor test play). Handed to the results screen. */
    public Replay recording() {
        return recording;
    }

    private void reset() {
        if (music != null) {
            music.dispose();
            music = null;
        }
        if (chart.audio != null && chart.audio.exists()) {
            try {
                music = Gdx.audio.newMusic(chart.audio);
                music.setVolume(Settings.musicVol());
            } catch (Exception e) {
                Gdx.app.error("PlayScreen", "Could not load audio", e);
                music = null;
            }
        }
        binds = Settings.bindsFor(chart.keys);
        keyLabels = new String[Math.min(chart.keys, binds.length)];
        for (int i = 0; i < keyLabels.length; i++) {
            String k = Input.Keys.toString(binds[i]);
            keyLabels[i] = k == null ? "-" : k;
        }
        textJudged = -1;
        textCombo = -1;
        ms = replayIn != null ? Mods.State.fromBits(replayIn.modBits) : Mods.current();
        winMode = replayIn != null ? replayIn.windowMode : Settings.hitWindowMode;
        od = ms.od(chart.od);
        runRate = ms.rate * (practice ? PRACTICE_RATES[practiceIdx] : 1.0);
        score = newScore();
        hiddenOn = ms.hidden;
        fadeInOn = ms.fadeIn;
        flashlightOn = ms.flashlight;
        autoOn = ms.auto;
        modsText = ms.any() ? "Mods: " + ms.summary() : "";
        sv = ScrollMap.forMode(chart.timing, Settings.scrollVelocity, Settings.bpmScrollMode, chart.lengthMs());
        laneMap = new int[chart.keys];
        if (replayIn != null && replayIn.laneMap.length == chart.keys) {
            laneMap = replayIn.laneMap.clone();   // the same lane order, also for Random
        } else {
            for (int i = 0; i < chart.keys; i++) laneMap[i] = ms.mirror ? chart.keys - 1 - i : i;
            if (ms.random) {
                Random rnd = new Random(System.nanoTime());
                for (int i = chart.keys - 1; i > 0; i--) {
                    int j = rnd.nextInt(i + 1);
                    int tmp = laneMap[i];
                    laneMap[i] = laneMap[j];
                    laneMap[j] = tmp;
                }
            }
        }
        replayIdx = 0;
        recording = null;
        if (replayIn == null && !ms.auto && returnTo == null && !practice) {
            recording = new Replay();
            recording.chartId = chart.id();
            recording.title = chart.displayName();
            recording.version = chart.version;
            recording.keys = chart.keys;
            recording.noteCount = chart.notes.size();
            recording.modBits = ms.toBits();
            recording.laneMap = laneMap.clone();
            recording.offsetMs = Settings.offsetMs;
            recording.windowMode = winMode;
            recording.ghostTapping = true;   // kept in the file format; the mode is stored as windowMode
        }
        failed = false;
        hpShown = 1f;
        lastJudgement = null;
        prevCombo = 0;
        done = false;
        intro = 0f;
        lastNoteTime = 0;
        laneNotes = new ArrayList<>();
        for (int i = 0; i < chart.keys; i++) laneNotes.add(new ArrayList<>());
        List<SpamSection> sections = new ArrayList<>();
        for (SpamSection sc : chart.spam) if (sc.end >= startMs) sections.add(sc);
        spamList = sections.toArray(new SpamSection[0]);
        spamIdx = 0;
        spamHits = 0;
        spamTextHits = -1;
        for (Note n : chart.notes) {
            if (n.time < startMs) continue;
            if (chart.spamIn(n.time, Math.max(n.time, n.endTime)) != null) continue;   // a section replaces the notes in it
            Note use = ms.holdOff && n.isHold() ? n.asTap() : n;
            laneNotes.get(laneMap[n.lane]).add(use);
            lastNoteTime = Math.max(lastNoteTime, Math.max(use.time, use.endTime));
        }
        for (SpamSection sc : spamList) lastNoteTime = Math.max(lastNoteTime, sc.end);
        lastNoteTime = Math.max(lastNoteTime, startMs);
        List<Note> played = new ArrayList<>();
        for (List<Note> ln : laneNotes) played.addAll(ln);
        for (SpamSection sc : spamList) played.add(new Note(0, sc.start, sc.end));   // busy time for the skip prompt
        skipGaps = new SkipGaps(played, startMs);
        nextIdx = new int[chart.keys];
        holding = new Note[chart.keys];
        for (int i = 0; i < pressed.length; i++) {
            pressed[i] = false;
            padAnim[i] = 0f;
        }
        for (int i = 0; i < FX; i++) { burstBorn[i] = 0; ghostBorn[i] = 0; }
        for (int i = 0; i < ERR; i++) errBorn[i] = 0;
        errAvg = 0f;
        paused = false;
        resumeAt = 0;
        comboBreakAt = 0;
        comboBreakFrom = 0;
        for (int i = 0; i < pressAt.length; i++) pressAt[i] = 0;
        if (conductor != null) conductor.dispose();   // a restart: free the copy of the song made for the old rate
        conductor = new Conductor(music, LEAD_IN_MS, startMs);
        boolean otherSpeed = replayIn != null || practice || ms.rate != 1.0;
        if (otherSpeed) conductor.setRateSource(chart.audio);   // so the music can follow the rate
        conductor.setPreservePitch(ms.rate != 1.0 || practice);   // Half / Double Time and practice keep the pitch
        conductor.offsetMs = replayIn != null ? replayIn.offsetMs : Settings.offsetMs;
        if (otherSpeed) {   // a restart keeps the chosen replay / practice speed
            conductor.startAtRate(ms.rate * (replayIn != null ? RATES[rateIdx] : practice ? PRACTICE_RATES[practiceIdx] : 1.0));
        } else {
            conductor.start();
        }

        if (video != null) {
            video.dispose();
            video = null;
        }
        if (!practice && Settings.showBackground && Settings.showVideo && chart.video != null && chart.video.exists()) {
            if (VideoBackground.available()) {
                video = new VideoBackground(chart.video, chart.videoOffsetMs, startMs - LEAD_IN_MS);
            } else if (!videoWarned) {
                videoWarned = true;
                Toast.show("Background video could not start");
            }
        }
    }

    private ScoreManager newScore() {
        ScoreManager s = new ScoreManager(ms.hp(chart.hp));
        s.multiplier = ms.multiplier();
        s.unranked = ms.auto || practice;   // Auto and practice runs are never saved
        s.mods = ms.summary();
        s.rate = ms.rate;
        return s;
    }

    // ---------------- practice mode ----------------

    private static String clock(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.ROOT, "%d:%02d.%d", s / 60, s % 60, (Math.max(0, ms) % 1000) / 100);
    }

    /** Jumps to a song time and starts judging again from there. The score of the section starts from zero. */
    private void practiceJump(long target) {
        target = Math.max(0, target);
        if (!conductor.jumpTo(target)) return;
        for (int lane = 0; lane < chart.keys; lane++) {
            List<Note> list = laneNotes.get(lane);
            int i = 0;
            while (i < list.size() && list.get(i).time < target) i++;
            nextIdx[lane] = i;
            holding[lane] = null;
            pressed[lane] = false;
        }
        spamHits = 0;
        spamIdx = 0;
        while (spamIdx < spamList.length && spamList[spamIdx].start < target) spamIdx++;
        score = newScore();
        textJudged = -1;
        textCombo = -1;
        prevCombo = 0;
        lastJudgement = null;
        comboBreakAt = 0;
        done = false;
    }

    /** Where the loop starts (a little before, for a run-up), or the checkpoint, or the beginning. */
    private long practiceHome() {
        if (loopA >= 0) return Math.max(0, loopA - PRE_ROLL_MS);
        if (checkpoint >= 0) return Math.max(0, checkpoint - PRE_ROLL_MS);
        return 0;
    }

    /** Keys that only exist in practice mode. Returns true when the key was used. */
    private boolean practiceKey(int keycode) {
        long t = conductor.getTimeMs();
        switch (keycode) {
            case Input.Keys.LEFT_BRACKET:
                loopA = Math.max(0, t);
                if (loopB <= loopA) loopB = -1;
                Toast.show("Loop start " + clock(loopA) + (loopB < 0 ? "  (press ] to set the end)" : ""));
                return true;
            case Input.Keys.RIGHT_BRACKET:
                if (loopA < 0 || t <= loopA) {
                    Toast.show("Set the loop start first with [ (the end must come after it)");
                } else {
                    loopB = t;
                    Toast.show("Loop " + clock(loopA) + " - " + clock(loopB));
                }
                return true;
            case Input.Keys.BACKSLASH:
                loopA = loopB = -1;
                Toast.show("Loop cleared");
                return true;
            case Input.Keys.F7:
                checkpoint = Math.max(0, t);
                Toast.show("Checkpoint " + clock(checkpoint) + "  (F8 goes back to it)");
                return true;
            case Input.Keys.F8:
                if (checkpoint < 0) Toast.show("No checkpoint yet: press F7 where you want one");
                else practiceJump(Math.max(0, checkpoint - PRE_ROLL_MS));
                return true;
            case Input.Keys.COMMA:
            case Input.Keys.PERIOD: {
                boolean shift = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
                long step = shift ? 1000 : 5000;
                practiceJump(t + (keycode == Input.Keys.PERIOD ? step : -step));
                return true;
            }
            default:
                return false;
        }
    }

    private boolean practiceHelpShown() {
        return practiceHelp || TimeUtils.millis() < practiceHelpUntil;
    }

    /** Builds the practice panel (buttons and texts) for this frame, on the left of the lanes or on the right when the left is too narrow. */
    private void layoutPractice(long t) {
        pBtns.clear();
        pTexts.clear();
        float leftRoom = stageX - 50f - 24f;                          // from x 24 to the HP bar
        float rightRoom = W - 24f - (stageX + stageW + 20f);
        boolean left = leftRoom >= 170f || leftRoom >= rightRoom;
        pPw = Math.max(170f, Math.min(250f, left ? leftRoom : rightRoom));
        pPx = left ? 24f : W - 24f - pPw;
        float top = left ? 590f : 430f;                               // the right side has the score and counters above it
        float ix = pPx + 14f, iw = pPw - 28f;
        float cy = top - 14f;

        pTexts.add(new PracticeText("PRACTICE", ix, cy - 10f, 120f, Align.left, Theme.ACCENT));
        pTexts.add(new PracticeText(clock(t), ix + iw - 90f, cy - 10f, 90f, Align.right, Theme.TEXT_DIM));
        cy -= 30f;

        pTexts.add(new PracticeText("SPEED", ix, cy - 8f, 60f, Align.left, Theme.TEXT_DIM));
        String note = conductor.rateAudioNote().trim();
        if (!note.isEmpty()) pTexts.add(new PracticeText(note, ix + 60f, cy - 8f, iw - 60f, Align.right, Theme.TEXT_DIM));
        cy -= 20f;
        float by = cy - 34f;
        pBtns.add(new PracticeButton("-", ix, by, 44f, 34f, false, () -> adjustRate(-1)));
        pBtns.add(new PracticeButton("+", ix + iw - 44f, by, 44f, 34f, false, () -> adjustRate(1)));
        pTexts.add(new PracticeText(String.format(Locale.ROOT, "%.2fx", runRate), ix + 44f, by + 17f, iw - 88f, Align.center, Theme.ACCENT_LIGHT));
        cy = by - 14f;

        pTexts.add(new PracticeText("LOOP", ix, cy - 8f, 50f, Align.left, Theme.TEXT_DIM));
        String lv = loopA >= 0 ? clock(loopA) + " - " + (loopB > loopA ? clock(loopB) : "?") : "not set";
        pTexts.add(new PracticeText(lv, ix + 50f, cy - 8f, iw - 50f, Align.right, loopA >= 0 ? Theme.TEXT : Theme.TEXT_DIM));
        cy -= 20f;
        by = cy - 30f;
        float w3 = (iw - 16f) / 3f;
        pBtns.add(new PracticeButton("Start", ix, by, w3, 30f, loopA >= 0, () -> practiceKey(Input.Keys.LEFT_BRACKET)));
        pBtns.add(new PracticeButton("End", ix + w3 + 8f, by, w3, 30f, loopB > loopA, () -> practiceKey(Input.Keys.RIGHT_BRACKET)));
        pBtns.add(new PracticeButton("Clear", ix + 2f * (w3 + 8f), by, w3, 30f, false, () -> practiceKey(Input.Keys.BACKSLASH)));
        cy = by - 14f;

        pTexts.add(new PracticeText("CHECKPOINT", ix, cy - 8f, 96f, Align.left, Theme.TEXT_DIM));
        pTexts.add(new PracticeText(checkpoint >= 0 ? clock(checkpoint) : "not set", ix + 96f, cy - 8f, iw - 96f, Align.right,
                checkpoint >= 0 ? Theme.TEXT : Theme.TEXT_DIM));
        cy -= 20f;
        by = cy - 30f;
        float w2 = (iw - 8f) / 2f;
        pBtns.add(new PracticeButton("Set here", ix, by, w2, 30f, checkpoint >= 0, () -> practiceKey(Input.Keys.F7)));
        pBtns.add(new PracticeButton("Go back", ix + w2 + 8f, by, w2, 30f, false, () -> practiceKey(Input.Keys.F8)));
        cy = by - 14f;

        by = cy - 34f;
        pBtns.add(new PracticeButton("Restart", ix, by, w2, 34f, false, () -> practiceJump(practiceHome())));
        pBtns.add(new PracticeButton("Exit", ix + w2 + 8f, by, w2, 34f, false, this::exit));
        cy = by - 14f;

        boolean help = practiceHelpShown();
        pTexts.add(new PracticeText(help ? "F1  hide shortcuts" : "F1  show shortcuts", ix, cy - 8f, iw, Align.left, Theme.TEXT_DIM));
        cy -= 22f;
        if (help) {
            for (String line : PRACTICE_HELP) {
                pTexts.add(new PracticeText(Draw.fit(Fonts.small, line, iw), ix, cy - 8f, iw, Align.left, Theme.TEXT));
                cy -= 19f;
            }
        }
        pPy = cy - 6f;
        pPh = top - pPy;
    }

    private void drawPracticeShapes(long t) {
        layoutPractice(t);
        Draw.panel(shapes, pPx, pPy, pPw, pPh, 16, Theme.GLASS);
        mv.set(Gdx.input.getX(), Gdx.input.getY());
        viewport.unproject(mv);
        for (PracticeButton b : pBtns) {
            Color c = b.on ? Theme.ACCENT : (b.contains(mv.x, mv.y) ? Theme.PANEL_HOVER : Theme.PANEL_LIGHT);
            shapes.setColor(c.r, c.g, c.b, b.on ? 0.85f : 0.95f);
            Draw.roundRect(shapes, b.x, b.y, b.w, b.h, 9);
        }
    }

    private void drawPracticeText() {
        for (PracticeText p : pTexts) Draw.text(batch, Fonts.small, p.s, p.x, p.y, p.w, p.align, p.c);
        for (PracticeButton b : pBtns) Draw.text(batch, Fonts.small, b.label, b.x, b.y + b.h / 2f, b.w, Align.center, Theme.TEXT);
    }

    /** Where Enter would jump to right now, or -1 (nothing to skip, or not allowed: paused, failed, replay, other speed). */
    private long skipTarget(long t) {
        if (skipGaps == null || paused || failed || finishing || done || replayIn != null) return -1;
        return skipGaps.targetAt(t);
    }

    private void trySkip() {
        long target = skipTarget(conductor.getTimeMs());
        if (target >= 0) conductor.seekTo(target);
    }

    private void exit() {
        if (finishing) return;
        finishing = true;
        saveScrollIfChanged();
        if (replayIn != null) game.switchTo(replayBack != null ? replayBack : new SongSelectScreen(game));
        else if (returnTo != null) game.switchTo(returnTo);
        else game.switchTo(new SongSelectScreen(game));
    }

    private void saveScrollIfChanged() {
        if (!scrollDirty) return;
        scrollDirty = false;
        Settings.save();
    }

    /** F5 / F6 while watching a replay: slower or faster, from 0.25x to 7x. The music follows up to 4x (the pitch moves with it). */
    private void adjustRate(int step) {
        if (paused || failed) return;
        if (practice) {   // practice: 0.5x to 2x, the music keeps its pitch, hit windows follow the speed
            int pi = Math.max(0, Math.min(PRACTICE_RATES.length - 1, practiceIdx + step));
            if (pi == practiceIdx) return;
            practiceIdx = pi;
            runRate = ms.rate * PRACTICE_RATES[pi];
            conductor.setRate(runRate);
            Toast.show(String.format(Locale.ROOT, "Practice speed %.2fx", runRate));
            return;
        }
        if (replayIn == null) return;
        int i = Math.max(0, Math.min(RATES.length - 1, rateIdx + step));
        if (i == rateIdx) return;
        rateIdx = i;
        conductor.setRate(ms.rate * RATES[i]);
        String r = String.format(Locale.ROOT, "%.2fx", RATES[i]);
        replayLabel = RATES[i] == 1f ? "REPLAY" : "REPLAY  " + r;
        Toast.show("Replay speed " + r);
    }

    /** F3 / F4 while playing: scroll speed in steps of 0.1x (step = 2 setting units). Saved when you leave. */
    private void adjustScroll(int step) {
        int v = Math.max(Settings.SCROLL_MIN, Math.min(Settings.SCROLL_MAX, Settings.scrollMul + step));
        if (v == Settings.scrollMul) return;
        Settings.scrollMul = v;
        scrollDirty = true;
        Toast.show("Scroll speed " + ScrollSpeed.label(v));
    }

    // ---------------- pause ----------------

    private void openPauseMenu() {
        if (paused || failed || finishing || done) return;
        paused = true;
        resumeAt = 0;
        pauseSel = 0;
        conductor.pause();
        for (int i = 0; i < pressed.length; i++) pressed[i] = false;
    }

    private void beginResume() {
        if (paused && resumeAt == 0) resumeAt = TimeUtils.millis() + RESUME_COUNTDOWN_MS;
    }

    private void finishResume() {
        paused = false;
        resumeAt = 0;
        conductor.resume();
        // keys may have changed while paused: pick up what is held now, and let go of holds whose key is up
        long t = conductor.getTimeMs();
        for (int lane = 0; lane < chart.keys && lane < binds.length; lane++) {
            if (autoOn || replayIn != null) continue;
            boolean down = Gdx.input.isKeyPressed(binds[lane]);
            pressed[lane] = down;
            if (!down && holding[lane] != null) {
                if (recording != null) recording.add(t, lane, false);
                judgeRelease(lane, t);
            }
        }
    }

    private void pauseActivate() {
        if (pauseSel == 0) beginResume();
        else if (pauseSel == 1) reset();
        else exit();
    }

    private boolean pauseKey(int keycode) {
        if (resumeAt != 0) {                       // counting down: Esc goes back to the menu
            if (keycode == Input.Keys.ESCAPE) resumeAt = 0;
            return true;
        }
        switch (keycode) {
            case Input.Keys.ESCAPE: beginResume(); break;
            case Input.Keys.R: reset(); break;
            case Input.Keys.UP: pauseSel = (pauseSel + pauseItems().length - 1) % pauseItems().length; break;
            case Input.Keys.DOWN: pauseSel = (pauseSel + 1) % pauseItems().length; break;
            case Input.Keys.ENTER:
            case Input.Keys.SPACE: pauseActivate(); break;
            default: break;
        }
        return true;
    }

    private String[] pauseItems() {
        return practice ? PRACTICE_PAUSE_ITEMS : PAUSE_ITEMS;
    }

    private float pauseItemY(int i) {
        return 380 - i * 72;
    }

    /** The pause menu item under the mouse, or -1. */
    private int pauseItemAt(int sx, int sy) {
        mv.set(sx, sy);
        viewport.unproject(mv);
        for (int i = 0; i < pauseItems().length; i++) {
            if (mv.x >= PAUSE_X && mv.x <= PAUSE_X + PAUSE_W && mv.y >= pauseItemY(i) && mv.y <= pauseItemY(i) + PAUSE_H) return i;
        }
        return -1;
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (paused) return pauseKey(keycode);
                if (keycode == Input.Keys.ESCAPE) {
                    // editor test play and a failed run leave at once; a normal run pauses
                    if (returnTo != null || failed) exit();
                    else openPauseMenu();
                    return true;
                }
                if (keycode == Input.Keys.R) {
                    long home = practice ? practiceHome() : 0;
                    if (practice && home > 0) practiceJump(home);   // practice: back to the loop / checkpoint
                    else reset();
                    return true;
                }
                if ((keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) && skipTarget(conductor.getTimeMs()) >= 0) {
                    trySkip();
                    return true;
                }
                if (keycode == Input.Keys.F3) { adjustScroll(-2); return true; }
                if (keycode == Input.Keys.F4) { adjustScroll(2); return true; }
                if (keycode == Input.Keys.F5) { adjustRate(-1); return true; }
                if (keycode == Input.Keys.F6) { adjustRate(1); return true; }
                if (practice && keycode == Input.Keys.F1) {
                    if (practiceHelpShown()) practiceHelp = false;
                    else practiceHelp = true;
                    practiceHelpUntil = 0;
                    return true;
                }
                int lane = laneForKey(keycode);
                if (lane < 0 && practice && practiceKey(keycode)) return true;
                if (lane < 0) return false;
                if (failed || autoOn || replayIn != null) return true;
                pressed[lane] = true;
                pressAt[lane] = TimeUtils.millis();
                long ts = inputTime();
                if (recording != null) recording.add(ts, lane, true);
                judgePress(lane, ts);
                return true;
            }

            @Override
            public boolean keyUp(int keycode) {
                int lane = laneForKey(keycode);
                if (lane < 0) return false;
                if (autoOn || replayIn != null) return true;
                pressed[lane] = false;
                if (!failed && !paused) {
                    long ts = inputTime();
                    if (recording != null) recording.add(ts, lane, false);
                    judgeRelease(lane, ts);
                }
                return true;
            }

            @Override
            public boolean mouseMoved(int sx, int sy) {
                if (!paused || resumeAt != 0) return false;
                int i = pauseItemAt(sx, sy);
                if (i >= 0) pauseSel = i;
                return true;
            }

            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                if (practice && !paused && !failed && button == Input.Buttons.LEFT) {
                    mv.set(sx, sy);
                    viewport.unproject(mv);
                    for (PracticeButton b : pBtns) {
                        if (b.contains(mv.x, mv.y)) {
                            b.act.run();
                            return true;
                        }
                    }
                    return false;
                }
                if (!paused || resumeAt != 0 || button != Input.Buttons.LEFT) return false;
                int i = pauseItemAt(sx, sy);
                if (i < 0) return true;
                pauseSel = i;
                pauseActivate();
                return true;
            }
        });
    }

    private int laneForKey(int keycode) {
        for (int i = 0; i < binds.length && i < chart.keys; i++) {
            if (binds[i] == keycode) return i;
        }
        return -1;
    }

    /**
     * The song time at which the key event being handled really happened. Events are handed over at the start of a
     * frame, so the plain clock would be up to a frame late; this takes off the time the event waited. A timestamp
     * that is missing or looks wrong (older than 50 ms) is ignored and the plain clock is used.
     */
    private long inputTime() {
        long now = conductor.getTimeMs();
        long ev = Gdx.input.getCurrentEventTime();
        long lag = System.nanoTime() - ev;
        if (ev <= 0 || lag < 0 || lag > MAX_INPUT_LAG_NS) return now;
        return now - Math.round(lag / 1_000_000.0 * runRate);
    }

    /** A press inside a spam section counts towards it and is not judged as a note. */
    private boolean spamPress(int lane, long songTime) {
        if (spamIdx >= spamList.length) return false;
        SpamSection sc = spamList[spamIdx];
        if (!sc.contains(songTime)) return false;
        spamHits++;
        spamPulseAt = TimeUtils.millis();
        if (hitBank != null) hitBank.play(new Note(lane, sc.start));
        return true;
    }

    /** The section is over: judge the presses and move on. */
    private void finishSpam() {
        SpamSection sc = spamList[spamIdx++];
        Judgement j = SpamJudge.judge(spamHits, sc.required());
        spamHits = 0;
        spamTextHits = -1;
        register(j, null, 0, chart.keys / 2);
        if (j == Judgement.MISS && hitBank != null) hitBank.playMiss();
    }

    private void judgePress(int lane, long songTime) {
        if (spamPress(lane, songTime)) return;
        List<Note> list = laneNotes.get(lane);
        int i = nextIdx[lane];
        if (i >= list.size()) { ghostTap(lane); return; }
        Note n = list.get(i);
        long delta = Math.round((songTime - n.time) / runRate); // positive = late; in real ms, so Double Time is tighter
        Judgement j = Judgement.fromDelta(Math.abs(delta), od, winMode);
        if (j == null) { ghostTap(lane); return; }
        nextIdx[lane]++;
        register(j, n, delta, lane);
        if (hitBank != null) hitBank.play(n);
        if (n.isHold()) holding[lane] = n;
    }

    /** A press with no note in reach does nothing: pressing an empty lane is never a MISS, in every ghost tapping mode. */
    private void ghostTap(int lane) {
    }

    private void judgeRelease(int lane, long songTime) {
        Note h = holding[lane];
        if (h == null) return;
        holding[lane] = null;
        if (ms.noRelease) return;          // No Release: letting go is never judged
        long early = Math.round((h.endTime - songTime) / runRate); // positive = released before the end (real ms)
        // ManiaClassic needs a precise release; CraniaClassic and FNF forgive more (the distance is divided by the forgiveness)
        long scaled = Math.round(Math.abs(early) / Judgement.holdForgiveness(winMode));
        Judgement j;
        if (early > 0 && scaled > Judgement.GOOD.window(od, winMode)) j = Judgement.MISS;
        else j = Judgement.fromDelta(scaled, od, winMode);
        if (j == null) j = Judgement.GOOD;
        register(j, j == Judgement.MISS ? h : null, 0, lane);
    }

    private void register(Judgement j, Note n, long delta, int lane) {
        long now = TimeUtils.millis();
        int comboBefore = score.combo;
        score.register(j);
        if (j.breaksCombo && comboBefore >= 10) {
            comboBreakAt = now;
            comboBreakFrom = comboBefore;
            if (j == Judgement.BAD && hitBank != null) hitBank.playMiss();   // a MISS already plays its own sound
        }
        lastJudgement = j;
        lastJudgementAt = now;
        if (score.combo > prevCombo) comboBumpAt = now;
        prevCombo = score.combo;

        // the run ends when HP runs out (unless No Fail), or on a Sudden Death / Perfect slip. Never in editor test play.
        boolean modFail = (ms.suddenDeath && j == Judgement.MISS)
                || (ms.perfect && j.ordinal() > Judgement.PERFECT.ordinal());
        if (!failed && returnTo == null && !practice && ((score.hp <= 0.0 && !ms.noFail) || modFail)) {
            failed = true;
            score.failed = true;
            failedAt = now;
            failTime = conductor.getTimeMs();
            conductor.pauseAudio();
        }

        if (j == Judgement.MISS) {
            if (n != null) {
                if (hitBank != null) hitBank.playMiss();   // once per miss (a hold's lost tail has no note, so no second sound)
                ghostLane[ghostIdx] = lane;
                ghostTime[ghostIdx] = n.time;
                ghostEnd[ghostIdx] = n.endTime;
                ghostBorn[ghostIdx] = now;
                ghostIdx = (ghostIdx + 1) % FX;
            }
        } else {
            burstLane[burstIdx] = lane;
            burstBorn[burstIdx] = now;
            burstColor[burstIdx] = JCOL[j.ordinal()];
            burstIdx = (burstIdx + 1) % FX;
            if (n != null) {
                score.hits.add(n.time, delta);
                errAvg += (delta - errAvg) * 0.12f;
                errDelta[errIdx] = delta;
                errBorn[errIdx] = now;
                errColor[errIdx] = JCOL[j.ordinal()];
                errIdx = (errIdx + 1) % ERR;
            }
        }
    }

    private void update(long t) {
        if (failed) return;
        int badWin = (int) Math.round(Judgement.BAD.window(od, winMode) * runRate);   // in song ms
        if (practice && !failed && loopA >= 0 && loopB > loopA && t >= loopB) {   // loop: back to the start with a run-up
            practiceJump(Math.max(0, loopA - PRE_ROLL_MS));
            return;
        }
        if (replayIn != null) {   // play back the recorded keys, each one judged at the time it was pressed
            while (!failed && replayIdx < replayIn.size() && replayIn.timeAt(replayIdx) <= t) {
                int lane = replayIn.laneAt(replayIdx);
                long et = replayIn.timeAt(replayIdx);
                if (lane < chart.keys) {   // a damaged replay with a lane this chart does not have is skipped
                    if (replayIn.downAt(replayIdx)) {
                        pressed[lane] = true;
                        pressAt[lane] = TimeUtils.millis();
                        judgePress(lane, et);
                    } else {
                        pressed[lane] = false;
                        judgeRelease(lane, et);
                    }
                }
                replayIdx++;
            }
            if (failed) return;
        }
        while (!failed && spamIdx < spamList.length && t > spamList[spamIdx].end) finishSpam();
        boolean spamLive = spamIdx < spamList.length && spamList[spamIdx].contains(t);
        if (autoOn && spamLive) spamHits = Math.max(spamHits, spamList[spamIdx].required());
        for (int lane = 0; lane < chart.keys; lane++) {
            if (failed) return;
            List<Note> list = laneNotes.get(lane);
            if (autoOn) {   // Auto: hit every note exactly on time and hold it to the end
                while (nextIdx[lane] < list.size() && list.get(nextIdx[lane]).time <= t) {
                    Note n = list.get(nextIdx[lane]);
                    nextIdx[lane]++;
                    register(Judgement.MARVELOUS, n, 0, lane);
                    if (hitBank != null) hitBank.play(n);
                    if (n.isHold()) holding[lane] = n;
                    pressAt[lane] = TimeUtils.millis();
                }
                pressed[lane] = holding[lane] != null || TimeUtils.millis() - pressAt[lane] < 70;
            }
            while (!failed && nextIdx[lane] < list.size() && list.get(nextIdx[lane]).time + badWin < t) {
                Note n = list.get(nextIdx[lane]);
                nextIdx[lane]++;
                register(Judgement.MISS, n, 0, lane);
                if (n.isHold() && !ms.noRelease) register(Judgement.MISS, null, 0, lane);
            }
            Note h = holding[lane];
            if (!failed && h != null && t >= h.endTime) {
                holding[lane] = null;
                if (!ms.noRelease) register(Judgement.MARVELOUS, null, 0, lane);   // held to the end = a release at delta 0, same as judgeRelease would give
            }
        }
        if (autoOn && spamLive) {   // Auto mashes too: the pads flicker across the lanes
            int pl = (int) ((t / 60) % chart.keys);
            pressed[pl] = true;
            pressAt[pl] = TimeUtils.millis();
        }
        if (t > lastNoteTime + END_DELAY_MS) done = true;
    }

    /** Note opacity for Hidden (fades out near the hit line), Fade In (only shows near it) and Flashlight (a band only). */
    private float modAlpha(float y) {
        if (!hiddenOn && !fadeInOn && !flashlightOn) return 1f;
        float d = y - HIT_Y;
        if (hiddenOn) return Draw.clamp01((d - 90f) / 150f);
        if (flashlightOn) return Draw.clamp01((d - 40f) / 60f) * Draw.clamp01((330f - d) / 90f);   // a small band only
        return Draw.clamp01((520f - d) / 220f);
    }

    /** Screen height of a song time, with scroll velocity applied. ptNow = sv.pos(now). */
    private float yOf(long time, double ptNow, float scroll) {
        return HIT_Y + (float) (sv.pos(time) - ptNow) * scroll / 1000f;
    }

    /** One note (or hold) in a lane, in the style chosen in the settings. The head is centred on yHead. */
    private void drawNoteShape(ShapeRenderer s, int lane, float yHead, float yTail, boolean hold, Color base, float a, float bodyA) {
        NoteSkin.note(s, Settings.noteStyle, lane, chart.keys, stageX + lane * LANE_W + LANE_W / 2f,
                yHead, yTail, hold, base, a, bodyA, Settings.noteSize);
    }

    @Override
    public void render(float delta) {
        intro += delta;
        if (paused && resumeAt != 0 && TimeUtils.millis() >= resumeAt) finishResume();
        long t = failed ? failTime : conductor.getTimeMs();   // the picture freezes when you fail (and when paused)
        if (!finishing && !paused) update(t);
        if (failed && !finishing && TimeUtils.millis() - failedAt > FAIL_SCREEN_MS) {
            finishing = true;
            if (replayIn != null) game.switchTo(replayBack != null ? replayBack : new SongSelectScreen(game));
            else game.switchTo(new ResultsScreen(game, origChart, score, recording));
        }
        if (done && practice && !finishing) {   // the song ended: practice goes round again instead of the results
            practiceJump(practiceHome());
        }
        if (done && !finishing && !practice) {
            finishing = true;
            if (replayIn != null) game.switchTo(replayBack != null ? replayBack : new SongSelectScreen(game));
            else if (returnTo != null) game.switchTo(returnTo);
            else game.switchTo(new ResultsScreen(game, origChart, score, recording));
        }
        float vol = Settings.musicVol() * (1f - game.fadeAlpha());
        if (music != null) music.setVolume(vol);
        conductor.setVolume(vol);
        if (backdrop != null) backdrop.update(delta);
        if (video != null) video.update(t - conductor.offsetMs, delta);   // the video follows the audio, not your calibration
        hpShown += (float) (score.hp - hpShown) * Math.min(1f, 10f * delta);
        for (int i = 0; i < chart.keys; i++) {
            padAnim[i] += ((pressed[i] ? 1f : 0f) - padAnim[i]) * Math.min(1f, 24f * delta);
        }

        long now = TimeUtils.millis();
        float hudA = Draw.clamp01(intro / 0.7f);
        float scroll = Settings.scrollPxPerSec();
        final double pt = sv.pos(t);   // where the song is on the scroll axis

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        shapes.setProjectionMatrix(camera.combined);
        batch.setProjectionMatrix(camera.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        final boolean osu = Settings.noteStyle != NoteSkin.BAR;   // Circle and Arrow use the plain black osu!mania look
        shapes.begin(ShapeType.Filled);
        if (osu) shapes.rect(0, 0, W, H, OSU_BG, OSU_BG, OSU_BG, OSU_BG);
        else shapes.rect(0, 0, W, H, Theme.BG_BOTTOM, Theme.BG_BOTTOM, Theme.BG_TOP, Theme.BG_TOP);
        shapes.end();

        if (backdrop != null || video != null) {
            batch.begin();
            if (backdrop != null) backdrop.draw(batch, Settings.backgroundDim / 100f, 1f);
            if (video != null) video.draw(batch, Settings.backgroundDim / 100f);
            batch.end();
        }

        // SpriteBatch.end() (used for the background picture) switches blending off, so switch it back on
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeType.Filled);
        shapes.setColor(0f, 0f, 0f, (osu ? 0.82f : 0.55f) * hudA);
        shapes.rect(stageX, 0, stageW, H);
        if (osu) {   // just the two outer edges, no lines between lanes
            shapes.setColor(0.78f, 0.78f, 0.84f, 0.40f * hudA);
            shapes.rect(stageX - 2, 0, 2, H);
            shapes.rect(stageX + stageW, 0, 2, H);
        } else {
            shapes.setColor(1f, 1f, 1f, 0.08f);
            for (int i = 0; i <= chart.keys; i++) shapes.rect(stageX + i * LANE_W - 1, 0, 2, H);
        }

        for (int lane = 0; lane < chart.keys; lane++) {
            if (!pressed[lane]) continue;
            float x = stageX + lane * LANE_W;
            Color fb = osu ? FLASH_BOTTOM_OSU : FLASH_BOTTOM, ft = osu ? FLASH_TOP_OSU : FLASH_TOP;
            shapes.rect(x, HIT_Y, LANE_W, 280, fb, fb, ft, ft);
        }

        // a brighter kick at the moment of each press, whether or not it hit a note
        for (int lane = 0; lane < chart.keys; lane++) {
            long pa = now - pressAt[lane];
            if (pressAt[lane] == 0 || pa < 0 || pa > 170) continue;
            float p = 1f - pa / 170f;
            float x = stageX + lane * LANE_W;
            if (osu) {
                tmpColor.set(1f, 1f, 1f, 0.20f * p);
                shapes.rect(x, HIT_Y, LANE_W, 300, tmpColor, tmpColor, PRESS_TOP_OSU, PRESS_TOP_OSU);
                continue;
            }
            tmpColor.set(1f, 0.75f, 0.9f, 0.45f * p);
            shapes.rect(x, HIT_Y, LANE_W, 330, tmpColor, tmpColor, PRESS_TOP, PRESS_TOP);
            shapes.setColor(1f, 1f, 1f, 0.85f * p);
            shapes.rect(x + 4, HIT_Y - 3, LANE_W - 8, 6);
        }

        // losing a long combo: the stage flashes red
        long breakAge = now - comboBreakAt;
        if (Settings.hitEffects && comboBreakFrom > 0 && breakAge >= 0 && breakAge < 380) {
            float p = 1f - breakAge / 380f;
            shapes.setColor(1f, 0.2f, 0.2f, 0.22f * p);
            shapes.rect(stageX, 0, stageW, H);
            shapes.setColor(1f, 0.3f, 0.3f, 0.85f * p);
            shapes.rect(stageX - 2, 0, 4, H);
            shapes.rect(stageX + stageW - 2, 0, 4, H);
        }

        // missed notes fade out where they were
        for (int i = 0; i < FX; i++) {
            long age = now - ghostBorn[i];
            if (age < 0 || age > 450) continue;
            float a = 0.55f * (1f - age / 450f);
            float yh = yOf(ghostTime[i], pt, scroll);
            float yt = ghostEnd[i] > ghostTime[i] ? yOf(ghostEnd[i], pt, scroll) : yh;
            drawNoteShape(shapes, ghostLane[i], yh, yt, ghostEnd[i] > ghostTime[i], MISS_RED, a, 0.45f);
        }

        // Bar style: the hit line goes under the notes, so it never covers them
        if (!osu) {
            shapes.setColor(Theme.ACCENT);
            shapes.rect(stageX, HIT_Y - 2, stageW, 4);
        }

        // targets at the hit line (every style but Bar)
        if (Settings.noteStyle != NoteSkin.BAR) {
            for (int lane = 0; lane < chart.keys; lane++) {
                NoteSkin.receptor(shapes, Settings.noteStyle, lane, chart.keys, stageX + lane * LANE_W + LANE_W / 2f, HIT_Y,
                        NoteSkin.color(lane, chart.keys, Settings.noteColors), padAnim[lane], Settings.noteSize);
            }
        }

        // spam sections: a band over every lane that warms up as the presses add up
        for (int i = spamIdx; i < spamList.length; i++) {
            SpamSection sc = spamList[i];
            float yStart = yOf(sc.start, pt, scroll);
            if (yStart > H + NOTE_H) break;
            float yb = Math.max(HIT_Y, yStart), yt = yOf(sc.end, pt, scroll);
            if (yt <= yb) continue;
            boolean live = i == spamIdx && sc.contains(t);
            float fill = live ? Math.min(1f, spamHits / (float) sc.required()) : 0f;
            float pulse = live ? Math.max(0f, 1f - (now - spamPulseAt) / 110f) : 0f;
            float a = modAlpha(yb);
            shapes.setColor(SPAM_COL.r, SPAM_COL.g, SPAM_COL.b, (0.13f + 0.22f * fill + 0.12f * pulse) * a);
            shapes.rect(stageX, yb, stageW, yt - yb);
            shapes.setColor(SPAM_COL.r, SPAM_COL.g, SPAM_COL.b, 0.9f * a);
            if (yStart >= HIT_Y) shapes.rect(stageX, yStart - 2f, stageW, 4f);
            shapes.rect(stageX, yt - 2f, stageW, 4f);
            shapes.setColor(SPAM_COL.r, SPAM_COL.g, SPAM_COL.b, 0.5f * a);
            shapes.rect(stageX, yb, 3f, yt - yb);
            shapes.rect(stageX + stageW - 3f, yb, 3f, yt - yb);
        }

        for (int lane = 0; lane < chart.keys; lane++) {
            List<Note> list = laneNotes.get(lane);
            Color base = NoteSkin.color(lane, chart.keys, Settings.noteColors);

            Note h = holding[lane];
            if (h != null) {
                float yTail = yOf(h.endTime, pt, scroll);
                drawNoteShape(shapes, lane, HIT_Y, yTail, true, base, modAlpha(yTail), Math.min(1f, Settings.holdOpacity / 100f + 0.3f));
            }

            for (int i = nextIdx[lane]; i < list.size(); i++) {
                Note n = list.get(i);
                float y = yOf(n.time, pt, scroll);
                if (y > H + NOTE_H) break;
                float yTail = n.isHold() ? yOf(n.endTime, pt, scroll) : y;
                drawNoteShape(shapes, lane, y, yTail, n.isHold(), base, modAlpha(y), Settings.holdOpacity / 100f);
            }
        }

        // hit lighting
        if (Settings.hitEffects) {
            for (int i = 0; i < FX; i++) {
                long age = now - burstBorn[i];
                if (age < 0 || age > 280 || burstColor[i] == null) continue;
                float p = age / 280f;
                Color c = burstColor[i];
                float cx = stageX + burstLane[i] * LANE_W + LANE_W / 2f;
                shapes.setColor(c.r, c.g, c.b, 0.5f * (1f - p));
                shapes.circle(cx, HIT_Y, 18 + 52 * Draw.easeOutCubic(p), 32);
            }
        }

        for (int lane = 0; lane < chart.keys && !osu; lane++) {
            float k = padAnim[lane];
            shapes.setColor(Theme.PANEL_LIGHT.r + (Theme.ACCENT.r - Theme.PANEL_LIGHT.r) * k,
                    Theme.PANEL_LIGHT.g + (Theme.ACCENT.g - Theme.PANEL_LIGHT.g) * k,
                    Theme.PANEL_LIGHT.b + (Theme.ACCENT.b - Theme.PANEL_LIGHT.b) * k, 1f);
            Draw.roundRect(shapes, stageX + lane * LANE_W + 5, 28 - k * 4f, LANE_W - 10, 92, 14);
        }

        // hit error bar
        if (Settings.hitErrorBar) {
            float cx = W / 2f, half = 170f, badWin = Judgement.BAD.window(od, winMode);
            // coloured zones, widest first, so you can see how big each timing window is
            for (Judgement z : HIT_ZONES) {
                float zw = half * Math.min(1f, z.window(od, winMode) / (float) badWin);
                Color zc = JCOL[z.ordinal()];
                shapes.setColor(zc.r, zc.g, zc.b, 0.38f * hudA);
                shapes.rect(cx - zw, 10, zw * 2, 7);
            }
            shapes.setColor(1f, 1f, 1f, 0.7f * hudA);
            shapes.rect(cx - 1, 4, 2, 19);
            // each recent hit as a tick in its judgement colour, fading out
            for (int i = 0; i < ERR; i++) {
                long age = now - errBorn[i];
                if (age < 0 || age > 3000 || errColor[i] == null) continue;
                float px = cx + Math.max(-1f, Math.min(1f, errDelta[i] / badWin)) * half;
                Color c = errColor[i];
                shapes.setColor(c.r, c.g, c.b, (1f - age / 3000f) * hudA);
                shapes.rect(px - 1.5f, 3, 3, 21);
            }
            // average offset marker: a small arrow above the bar, drifts left if you hit early, right if late
            float ax = cx + Math.max(-1f, Math.min(1f, errAvg / badWin)) * half;
            shapes.setColor(1f, 1f, 1f, 0.9f * hudA);
            shapes.triangle(ax - 5, 29, ax + 5, 29, ax, 20);
        }

        // HP bar, left of the lanes
        if (Settings.showHpBar) {
            float bx = stageX - 30f, bw = 12f, bh = 430f;
            float fill = Math.max(0f, Math.min(1f, hpShown));
            shapes.setColor(1f, 1f, 1f, 0.10f * hudA);
            Draw.roundRect(shapes, bx, HIT_Y, bw, bh, 6f);
            if (fill > 0.004f) {
                Color hc = hpColor(fill);
                float pulse = fill < 0.25f ? 0.75f + 0.25f * (float) Math.sin(now / 90.0) : 1f;
                shapes.setColor(hc.r, hc.g, hc.b, hudA * pulse);
                float fh = bh * fill;
                if (fh < bw) shapes.rect(bx, HIT_Y, bw, fh);
                else Draw.roundRect(shapes, bx, HIT_Y, bw, fh, 6f);
            }
        }

        if (Settings.songInfo == 1 || practice) {   // practice needs the bar for its loop and checkpoint marks
            float progress = Math.max(0f, Math.min(1f, (t - startMs) / (float) Math.max(1, lastNoteTime - startMs)));
            shapes.setColor(Theme.ACCENT);
            shapes.rect(0, H - 5, W * progress, 5);
        }
        if (practice) {   // loop (yellow) and checkpoint (blue) on the progress bar
            float span = Math.max(1, lastNoteTime - startMs);
            if (loopA >= 0) {
                float xa = W * Math.max(0f, Math.min(1f, (loopA - startMs) / span));
                float xb = loopB > loopA ? W * Math.max(0f, Math.min(1f, (loopB - startMs) / span)) : xa;
                shapes.setColor(1f, 0.85f, 0.2f, 0.35f);
                shapes.rect(xa, H - 12, Math.max(0f, xb - xa), 12);
                shapes.setColor(1f, 0.85f, 0.2f, 1f);
                shapes.rect(xa - 1.5f, H - 16, 3, 16);
                if (loopB > loopA) shapes.rect(xb - 1.5f, H - 16, 3, 16);
            }
            if (checkpoint >= 0) {
                float xc = W * Math.max(0f, Math.min(1f, (checkpoint - startMs) / span));
                shapes.setColor(0.4f, 0.75f, 1f, 1f);
                shapes.rect(xc - 1.5f, H - 16, 3, 16);
            }
            if (!paused && !failed) drawPracticeShapes(t);
        }
        float failA = failed ? Draw.clamp01((now - failedAt) / 600f) : 0f;
        if (failed) {
            shapes.setColor(0f, 0f, 0f, 0.6f * failA);
            shapes.rect(0, 0, W, H);
        }
        if (paused) {
            shapes.setColor(0f, 0f, 0f, resumeAt == 0 ? 0.68f : 0.4f);
            shapes.rect(0, 0, W, H);
            if (resumeAt == 0) {
                Draw.panel(shapes, PAUSE_X - 40, 176, PAUSE_W + 80, 364, 22, Theme.GLASS);   // taller than the buttons, so the hint sits inside with room around it
                for (int i = 0; i < pauseItems().length; i++) {
                    boolean sel = i == pauseSel;
                    shapes.setColor(sel ? Theme.ACCENT.r : Theme.PANEL_LIGHT.r, sel ? Theme.ACCENT.g : Theme.PANEL_LIGHT.g,
                            sel ? Theme.ACCENT.b : Theme.PANEL_LIGHT.b, sel ? 0.95f : 0.8f);
                    Draw.roundRect(shapes, PAUSE_X, pauseItemY(i), PAUSE_W, PAUSE_H, 16);
                }
            }
        }
        shapes.end();

        batch.begin();
        for (int lane = 0; lane < keyLabels.length; lane++) {
            String k = keyLabels[lane];
            if (Settings.noteStyle != NoteSkin.BAR) {   // small dim key names under the target rings
                Draw.text(batch, Fonts.small, k, stageX + lane * LANE_W, 62, LANE_W, Align.center,
                        fade(padAnim[lane] > 0.5f ? Theme.TEXT : Theme.TEXT_DIM, 0.85f));
                continue;
            }
            Draw.text(batch, k.length() > 2 ? Fonts.small : Fonts.heading, k,
                    stageX + lane * LANE_W, 74 - padAnim[lane] * 4f, LANE_W, Align.center, Theme.TEXT);
        }

        // spam sections: "SPAM" on the band, and the press count while one is live
        for (int i = spamIdx; i < spamList.length; i++) {
            SpamSection sc = spamList[i];
            float yStart = yOf(sc.start, pt, scroll);
            if (yStart > H + NOTE_H) break;
            if (i == spamIdx && sc.contains(t)) {
                if (spamHits != spamTextHits) {
                    spamTextHits = spamHits;
                    spamText = spamHits + " / " + sc.required();
                }
                Draw.text(batch, Fonts.title, spamText, stageX, H * 0.56f, stageW, Align.center, fade(Theme.TEXT, hudA));
                textColor.set(SPAM_COL.r, SPAM_COL.g, SPAM_COL.b, hudA);
                Draw.text(batch, Fonts.body, "MASH ANY KEY", stageX, H * 0.56f + 52f, stageW, Align.center, textColor);
                continue;
            }
            float ym = (Math.max(HIT_Y, yStart) + yOf(sc.end, pt, scroll)) / 2f;
            if (ym < HIT_Y + 40f || ym > H - 50f) continue;
            textColor.set(SPAM_COL.r, SPAM_COL.g, SPAM_COL.b, 0.95f * modAlpha(ym) * hudA);
            Draw.text(batch, Fonts.heading, "SPAM", stageX, ym, stageW, Align.center, textColor);
        }
        if (score.judged != textJudged || score.combo != textCombo) {
            textJudged = score.judged;
            textCombo = score.combo;
            scoreStr = String.valueOf(score.score);
            accStr = String.format(Locale.ROOT, "%.2f%%", score.accuracy());
            missStr = "MISS  " + score.count(Judgement.MISS);
            comboStr = String.valueOf(score.combo);
            for (Judgement j : Judgement.ALL) counterStr[j.ordinal()] = j.label + "   " + score.count(j);
        }
        if (Settings.showScore) {
            Draw.text(batch, Fonts.title, scoreStr, W - 440, H - 60, 400, Align.right, fade(Theme.TEXT, hudA));
            Draw.text(batch, Fonts.body, accStr, W - 440, H - 110, 400, Align.right,
                    fade(Theme.TEXT_DIM, hudA));
            if (!Settings.showCounters) {
                int misses = score.count(Judgement.MISS);
                Draw.text(batch, Fonts.body, missStr, W - 440, H - 150, 400, Align.right,
                        fade(misses == 0 ? Theme.TEXT_DIM : MISS_RED, hudA));
            }
        }
        if (Settings.showCounters) {
            Judgement[] all = Judgement.ALL;
            float y0 = Settings.showScore ? H - 150 : H - 60;
            for (int i = 0; i < all.length; i++) {
                Judgement j = all[i];
                Color jb = JCOL[j.ordinal()];
                Color jc = textColor.set(jb.r, jb.g, jb.b, (score.count(j) == 0 ? 0.55f : 1f) * hudA);
                Draw.text(batch, Fonts.small, counterStr[j.ordinal()], W - 300, y0 - i * 28, 260, Align.right, jc);
            }
        }
        if (Settings.showHpBar) {
            Draw.text(batch, Fonts.small, "HP", stageX - 40, HIT_Y + 430 + 18, 32, Align.center, fade(Theme.TEXT_DIM, hudA));
        }

        if (Settings.showCombo) {
            float size = Settings.comboSize / 100f;
            float bump = Settings.comboBump ? 1f + 0.22f * (1f - Draw.clamp01((now - comboBumpAt) / 140f)) : 1f;
            float cx = stageX, cy = 480, cw = stageW;
            switch (Settings.comboPos) {
                case 1: cy = 585; break;
                case 2: cy = 290; break;                                   // bottom, just above the hit line
                case 3: cw = Math.min(380f, stageX - 30f); cx = stageX - 20f - cw; cy = 360; break;
                case 4: cw = Math.min(380f, W - (stageX + stageW) - 30f); cx = stageX + stageW + 20f; cy = 360; break;
                default: break;
            }
            if (score.combo > 1 && !paused) {   // hidden while paused: it used to show through the pause panel and the resume countdown
                Draw.textScaled(batch, Fonts.huge, comboStr, cx, cy, cw, Align.center,
                        textColor.set(1f, 1f, 1f, Settings.comboOpacity / 100f), bump * size);
            }
            long lostAge = now - comboBreakAt;
            if (comboBreakFrom >= 10 && lostAge >= 0 && lostAge < 600) {
                float p = lostAge / 600f;   // the lost combo sinks and fades in red
                Draw.textScaled(batch, Fonts.huge, String.valueOf(comboBreakFrom), cx, cy - 70f * p, cw, Align.center,
                        textColor.set(1f, 0.3f, 0.3f, (1f - p) * Settings.comboOpacity / 100f), size * (1f - 0.25f * p));
            }
        }
        long age = now - lastJudgementAt;
        if (Settings.showJudgement && lastJudgement != null && age < 500) {
            Color jb = JCOL[lastJudgement.ordinal()];
            Color jc = textColor.set(jb.r, jb.g, jb.b, age < 350 ? 1f : 1f - (age - 350) / 150f);
            float pop = age < 120 ? 1.3f - 0.3f * (age / 120f) : 1f;
            Draw.textScaled(batch, Fonts.heading, lastJudgement.label, stageX, 380, stageW, Align.center, jc, pop);
        }
        if (Settings.songInfo == 0) {   // the song name at the top left, the time right under it
            int secs = (int) (Math.max(0, Math.min(t, lastNoteTime)) / 1000);
            if (secs != timerSecs) {
                timerSecs = secs;
                int total = (int) (lastNoteTime / 1000);
                timerStr = String.format(Locale.ROOT, "%d:%02d / %d:%02d", secs / 60, secs % 60, total / 60, total % 60);
            }
            Draw.text(batch, Fonts.body, titleStr, 30, H - 34, 640, Align.left, fade(Theme.TEXT, 0.85f * hudA));
            Draw.text(batch, Fonts.heading, timerStr, 30, H - 72, 400, Align.left, fade(Theme.TEXT_DIM, hudA));
        } else if (Settings.noteStyle != NoteSkin.BAR) {   // osu!mania look: the song and difficulty sit at the top centre
            Draw.text(batch, Fonts.body, titleStr, 0, H - 46, W, Align.center,
                    fade(Theme.TEXT, 0.80f * hudA));
        } else {
            Draw.text(batch, Fonts.small, chart.displayName(), 30, 30, 600, Align.left, fade(Theme.TEXT_DIM, hudA));
        }
        if (!modsText.isEmpty()) {
            Draw.text(batch, Fonts.small, modsText, 30, 58, 600, Align.left, fade(Theme.ACCENT_LIGHT, hudA));
        }
        if (replayIn != null) {
            Draw.text(batch, Fonts.small, replayLabel + (replayIn != null ? conductor.rateAudioNote() : ""), 30, modsText.isEmpty() ? 58 : 86, 600, Align.left, fade(Theme.ACCENT, hudA));
        }
        if (practice && !paused && !failed) drawPracticeText();
        String hint = practice ? "R restart  |  F3/F4 scroll  |  F1 shortcuts  |  Esc pause"
                : replayIn != null ? "REPLAY  |  R restart  |  F3/F4 scroll  |  F5/F6 rate  |  Esc pause"
                : returnTo != null ? "TEST  |  R restart  |  F3/F4 speed  |  Esc back"
                : "R restart  |  F3/F4 speed  |  Esc pause";
        Draw.text(batch, Fonts.small, hint, W - 530, 30, 500, Align.right, fade(Theme.TEXT_DIM, hudA));
        if (skipTarget(t) >= 0) {
            float pulse = 0.75f + 0.25f * (float) Math.sin(now / 250.0);
            Draw.text(batch, Fonts.body, "Press ENTER to skip", stageX, 130, stageW, Align.center, fade(Theme.ACCENT_LIGHT, hudA * pulse));
        }
        if (failed) {
            Draw.text(batch, Fonts.huge, "FAILED", 0, H / 2f + 20, W, Align.center, textColor.set(FAILED_RED.r, FAILED_RED.g, FAILED_RED.b, failA));
        }
        if (Settings.showFps) {
            Draw.text(batch, Fonts.small, Gdx.graphics.getFramesPerSecond() + " FPS", 30, H - 30, 200, Align.left, Theme.TEXT_DIM);
        }
        if (paused) {
            if (resumeAt == 0) {
                Draw.text(batch, Fonts.heading, "PAUSED", PAUSE_X - 40, 500, PAUSE_W + 80, Align.center, Theme.TEXT);
                for (int i = 0; i < pauseItems().length; i++) {
                    Draw.text(batch, Fonts.body, pauseItems()[i], PAUSE_X, pauseItemY(i) + PAUSE_H / 2f, PAUSE_W, Align.center, Theme.TEXT);
                }
                Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, "Enter select  |  Esc resume", PAUSE_W), PAUSE_X, 202, PAUSE_W, Align.center, Theme.TEXT_DIM);
            } else {
                int left = (int) Math.ceil((resumeAt - now) / 1000.0);
                Draw.text(batch, Fonts.huge, String.valueOf(Math.max(1, left)), 0, H / 2f, W, Align.center, Theme.TEXT);
                Draw.text(batch, Fonts.small, "Get ready  |  Esc to go back", 0, H / 2f - 90, W, Align.center, Theme.TEXT_DIM);
            }
        }
        batch.end();
    }

    /** A colour with another alpha, in a reused object (Draw.withAlpha creates a new Color each call). Use it as an argument only. */
    private Color fade(Color c, float a) {
        return tmpFade.set(c.r, c.g, c.b, a);
    }

    private static final Judgement[] HIT_ZONES = {Judgement.BAD, Judgement.GOOD, Judgement.GREAT, Judgement.PERFECT, Judgement.MARVELOUS};

    /** Green when healthy, yellow around half, red when low. */
    private static Color hpColor(float hp) {
        Color green = JCOL[Judgement.GREAT.ordinal()], yellow = JCOL[Judgement.PERFECT.ordinal()], red = MISS_RED;
        if (hp >= 0.5f) return lerp(yellow, green, (hp - 0.5f) / 0.5f);
        return lerp(red, yellow, hp / 0.5f);
    }

    private static Color lerp(Color a, Color b, float k) {
        return HP_SCRATCH.set(a.r + (b.r - a.r) * k, a.g + (b.g - a.g) * k, a.b + (b.b - a.b) * k, 1f);
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        saveScrollIfChanged();
        shapes.dispose();
        batch.dispose();
        if (music != null) music.dispose();
        if (conductor != null) conductor.dispose();
        if (backdrop != null) backdrop.dispose();
        if (video != null) video.dispose();
        if (hitBank != null) hitBank.dispose();
    }
}
