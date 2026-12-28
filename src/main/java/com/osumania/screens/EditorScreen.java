package com.osumania.screens;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;
import com.osumania.audio.HitSounds;
import com.osumania.chart.Chart;
import com.osumania.chart.Note;
import com.osumania.chart.OsuChartWriter;
import com.osumania.chart.ScrollMap;
import com.osumania.chart.SpamSection;
import com.osumania.chart.TimingPoint;
import com.osumania.chart.TimingText;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.ui.Backdrop;
import com.osumania.ui.Button;
import com.osumania.ui.DiffSlider;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Stepper;
import com.osumania.ui.TextField;
import com.osumania.ui.Theme;
import com.osumania.ui.Toast;
import com.osumania.ui.Toggle;
import com.osumania.ui.Widget;

/**
 * Chart editor in the style of Rhythm Plus / the osu!mania editor: a vertical timeline with the
 * playhead near the bottom. Scrub with the wheel, click to place notes, drag for holds,
 * right-click to delete, click notes to select them for copy / paste / mirror / hitsounds.
 */
public class EditorScreen extends MenuScreen {
    private static final int LANE_W = 90;
    private static final int PLAY_Y = 160;
    private static final float NOTE_H = 14f;
    private static final float ROW_H = 44f;
    private static final int[] DIVS = {1, 2, 3, 4, 6, 8, 12, 16};

    private static final Color CYAN = new Color(0.30f, 0.92f, 1f, 1f);
    private static final Color INK = new Color(0.02f, 0.07f, 0.10f, 1f);
    private static final Color SOFT = new Color(0.85f, 0.90f, 0.95f, 1f);
    private static final Color PANEL_BG = new Color(0.035f, 0.05f, 0.075f, 0.94f);
    private static final Color CARD_BG = new Color(1f, 1f, 1f, 0.05f);
    private static final Color NOTE_A = new Color(0.40f, 0.95f, 1f, 1f);
    private static final Color NOTE_B = new Color(0.30f, 0.88f, 1f, 1f);
    private static final Color SPAM = new Color(1f, 0.62f, 0.25f, 1f);
    private static final Color SPAM_TEXT = new Color(1f, 0.62f, 0.25f, 0.95f);
    private static final Color NOTE_SEL = new Color(1f, 0.85f, 0.30f, 1f);
    private static final Color DOT_WHISTLE = new Color(0.30f, 0.90f, 1f, 1f);
    private static final Color DOT_FINISH = new Color(1f, 0.55f, 0.20f, 1f);
    private static final Color DOT_CLAP = new Color(0.45f, 1f, 0.45f, 1f);

    private interface Cmd {
        void redo();
        void undo();
    }

    private final Chart chart;
    private final TimingPoint tp;
    private final Music music;
    private final HitSounds hitBank;
    private int stageW, stageX;

    private double time = 0, prevTime = 0;
    private boolean playing;
    private int zoom = 300;
    private int snapIdx = 3;
    private boolean hitSounds = true;
    private boolean dirty, confirmExit;
    // smoothed audio clock (OpenAL reports its position in coarse steps, which made the playfield stutter)
    private double lastRawMs = Double.NaN;
    private long lastRawNanos;
    // timeline strip above the footer: click or drag to seek
    private static final float TL_X = 312, TL_Y = 32, TL_W = 560, TL_H = 8;
    // note overview strip on the far right: click or drag to seek
    private static final float MM_X = 1262, MM_Y = 88, MM_W = 10, MM_H = 548;
    private boolean scrubMini;
    private boolean scrubbing;
    // layout (1280x720): a left and right side panel, the timeline in the middle, header and footer bars
    private static final float SIDE_X = 24, RIGHT_X = 984, SIDE_Y = 88, SIDE_W = 248, RIGHT_W = 272, SIDE_H = 548;
    private static final float MX = 260, MY = 104, MW = 760, MH = 512;
    private static final float SX = 187, SY = 70, SW = 906, SH = 580;    // the Song Setup dialog (wider: more fields)
    private static final String[] VIDEO_EXT = {"mp4", "avi", "flv", "mkv", "webm", "mov", "m4v", "wmv"};

    /** Flat editor-style button: soft grey, cyan when it is the main action or the selected tool. */
    private static final class Chip extends Widget {
        String label;
        final Runnable onClick;
        boolean selected, accent;

        Chip(String label, float x, float y, float w, float h, Runnable onClick) {
            super(x, y, w, h);
            this.label = label;
            this.onClick = onClick;
        }

        @Override
        public void drawShape(ShapeRenderer s, boolean hover) {
            if (!enabled) s.setColor(1f, 1f, 1f, 0.03f);
            else if (accent) s.setColor(CYAN.r, CYAN.g, CYAN.b, 0.85f + 0.15f * hoverT);
            else if (selected) s.setColor(1f, 1f, 1f, 0.15f + 0.05f * hoverT);
            else s.setColor(1f, 1f, 1f, 0.06f + 0.08f * hoverT);
            Draw.roundRect(s, x, y, w, h, Math.min(10f, h / 2f));
        }

        @Override
        public void drawText(SpriteBatch b) {
            Color c = !enabled ? Theme.TEXT_DIM : accent ? INK : selected ? Color.WHITE : SOFT;
            Draw.text(b, Fonts.small, label, x, y + h / 2f, w, Align.center, c);
        }

        @Override
        public boolean press(float mx, float my) {
            if (!enabled || onClick == null) return false;
            onClick.run();
            return true;
        }
    }

    private enum Tool { SELECT, NOTE, HOLD, SPAM }

    private Tool tool = Tool.NOTE;
    private Chip playBtn, toolSelect, toolNote, toolHold, toolSpam, undoBtn, redoBtn, snapBtn;
    private final List<Chip> selChips = new ArrayList<>();
    // left panel: collapsible Options, rows that open the timing and setup windows
    private boolean optionsOpen;
    private Widget optSnap, optZoom, optHit;
    private float rowOptY = 476f, rowTimingY, rowSetupY;


    private boolean spamDragging;
    private long spamStart, spamEnd;

    private boolean dragging;
    private int dragLane;
    private long dragStart, dragEnd;

    private final Set<Note> selected = new HashSet<>();
    private final List<Note> clipboard = new ArrayList<>();
    private final Deque<Cmd> undoStack = new ArrayDeque<>();
    private final Deque<Cmd> redoStack = new ArrayDeque<>();

    // song setup overlay
    private boolean setupOpen;
    private final List<Widget> setupWidgets = new ArrayList<>();
    private TextField titleField, artistField, creatorField, versionField, sourceField, tagsField, focus;
    private List<String> videoOptions = new ArrayList<>();
    private int videoIndex;
    private List<String> bgOptions = new ArrayList<>();
    private int bgIndex;
    private TextField skinField;
    // Song Setup tabs (General, Difficulty, Audio, Design, Advanced)
    private static final String[] SETUP_TABS = {"General", "Difficulty", "Audio", "Design", "Advanced"};
    private static final String[] SAMPLE_SETS = {"Normal", "Soft", "Drum"};
    private static final String[] COUNTDOWNS = {"None", "Normal", "Half speed", "Double speed"};
    private static final float TAB_W = 124, TAB_H = 34, TAB_GAP = 8, TAB_Y = SY + SH - 116;
    private int setupTab;
    private final List<List<Widget>> setupTabWidgets = new ArrayList<>();
    private Button setupDone;
    private int setupVolume = 60;      // sample volume used by "Apply to all timing points"
    private long lastKeyBlockToast;

    // timing overlay: BPM points and scroll velocity points
    private static final float TROW_PITCH = 48, TROW_H = 44;
    private static final int TROWS = 8;
    private boolean timingOpen;
    private final List<Widget> timingWidgets = new ArrayList<>();
    private TimingPoint selTp;
    private int tScroll;
    private Stepper tpBpmStepper, tpSvStepper;

    // the beat grid for the visible part of the timeline (follows every BPM point), refilled each frame
    private final double[] gT = new double[8192];
    private final byte[] gK = new byte[8192];     // 0 sub-beat, 1 beat, 2 measure
    private final int[] gM = new int[8192];       // measure number (kind 2 only)
    private int gN;

    public EditorScreen(OsuManiaGame game, Chart chart) {
        super(game);
        this.chart = chart;
        this.tp = chart.firstTiming();
        this.stageW = chart.keys * LANE_W;
        this.stageX = (W - stageW) / 2;
        showBubbles = false;
        slideWidgets = false;
        chart.sortNotes();

        backdrop = new Backdrop();
        if (Settings.showBackground && chart.background != null) backdrop.set(chart.background);

        Music m = null;
        try {
            if (chart.audio != null && chart.audio.exists()) {
                m = Gdx.audio.newMusic(chart.audio);
                m.setVolume(Settings.musicVol());
            }
        } catch (Exception e) {
            Gdx.app.error("Editor", "Could not load audio", e);
        }
        this.music = m;
        this.hitBank = new HitSounds(chart);
        this.hitBank.preload();

        showBottomBar = true;

        showTopBar = false;      // this screen draws its own header and footer
        showBottomBar = false;

        // header: edit tools in the middle, actions on the right
        toolSelect = chip("Select", 448, 665, 96, 40, () -> tool = Tool.SELECT);
        toolNote = chip("Note", 550, 665, 80, 40, () -> tool = Tool.NOTE);
        toolHold = chip("Hold", 636, 665, 80, 40, () -> tool = Tool.HOLD);
        toolSpam = chip("Spam", 722, 665, 84, 40, () -> tool = Tool.SPAM);
        undoBtn = chip("Undo", 822, 665, 64, 40, this::undo);
        redoBtn = chip("Redo", 892, 665, 64, 40, this::redo);
        chip("Save", 968, 665, 74, 40, this::save);
        Chip test = chip("Test Play", 1050, 665, 110, 40, this::testPlay);
        test.accent = true;
        chip("Exit", 1168, 665, 88, 40, this::requestExit);

        // footer: play, snap and zoom (the time and the seek bar are drawn in drawShapesExtra / drawExtra)
        playBtn = chip("Play", 24, 16, 88, 40, this::togglePlay);
        playBtn.accent = true;
        snapBtn = chip("Snap 1/4", 976, 16, 108, 40, () -> snapIdx = (snapIdx + 1) % DIVS.length);
        chip("-", 1096, 16, 36, 40, () -> zoom = Math.max(100, zoom - 50));
        chip("+", 1196, 16, 36, 40, () -> zoom = Math.min(1200, zoom + 50));

        // right panel: what you can do with the selected notes
        float bx = RIGHT_X + 16, bw = 116, bx2 = bx + bw + 8;
        selChips.add(chip("Mirror", bx, 406, bw, 34, this::mirror));
        selChips.add(chip("Delete", bx2, 406, bw, 34, this::deleteSelected));
        selChips.add(chip("Whistle (W)", bx, 366, bw, 34, () -> toggleSound(2)));
        selChips.add(chip("Finish (E)", bx2, 366, bw, 34, () -> toggleSound(4)));
        selChips.add(chip("Clap (R)", bx, 326, bw, 34, () -> toggleSound(8)));
        chip("Select all", bx2, 326, bw, 34, () -> { selected.clear(); selected.addAll(chart.notes); });

        // left panel, under the Options row (positions are set every frame by layoutLeft)
        float px = SIDE_X + 16, pw = SIDE_W - 32;
        optSnap = new Stepper("Snap", px, 0, pw, 64,
                () -> "1/" + DIVS[snapIdx],
                null, () -> changeSnap(-1), () -> changeSnap(1), null);
        optZoom = new Stepper("Zoom (px/s)", px, 0, pw, 64,
                () -> String.valueOf(zoom),
                () -> zoom = Math.max(100, zoom - 100), () -> zoom = Math.max(100, zoom - 25),
                () -> zoom = Math.min(1200, zoom + 25), () -> zoom = Math.min(1200, zoom + 100));
        Toggle ths = new Toggle("Hit sounds", px, 0, pw, 40, () -> hitSounds, v -> hitSounds = v);
        ths.divider = false;
        optHit = ths;
        widgets.add(optSnap);
        widgets.add(optZoom);
        widgets.add(optHit);
        layoutLeft();

        buildSetup();
        buildTiming();
        chart.sortTiming();
    }

    private Chip chip(String label, float x, float y, float w, float h, Runnable r) {
        Chip c = new Chip(label, x, y, w, h, r);
        widgets.add(c);
        return c;
    }

    /** Stacks the left panel: Options row, its content when open, then the Timing and Setup rows. */
    private void layoutLeft() {
        rowOptY = 476f;
        float c = rowOptY - 8f;
        optSnap.visible = optZoom.visible = optHit.visible = optionsOpen;
        if (optionsOpen) {
            optSnap.y = c - 64; c -= 72;
            optZoom.y = c - 64; c -= 72;
            optHit.y = c - 40; c -= 44;
            c -= 4;
        }
        rowTimingY = c - ROW_H;
        rowSetupY = rowTimingY - 8f - ROW_H;
    }

    private static String fmtLen(long ms) {
        ms = Math.max(0, ms);
        return String.format("%d:%02d", ms / 60000, (ms / 1000) % 60);
    }

    private String[] infoChips() {
        return new String[] { chart.keys + "K", String.valueOf(chart.notes.size()), fmtLen(chart.lengthMs()) };
    }

    // ---------------- timing overlay (BPM and scroll velocity points) ----------------

    private void buildTiming() {
        float rx = MX + 390, rw = 340;
        // Each value can be clicked and typed. The arrows still nudge it (time: 10 ms and 1 ms).
        Stepper tpTimeStepper = new Stepper("Time  -  click the value to type", rx, MY + 352, rw, 64,
                () -> editing == Edit.TIME ? editBuf + "|" : selTp == null ? "-" : fmtTime(selTp.time),
                () -> adjustTpTime(-10), () -> adjustTpTime(-1), () -> adjustTpTime(1), () -> adjustTpTime(10));
        tpTimeStepper.onValue = () -> beginEdit(Edit.TIME);
        tpTimeStepper.editing = () -> editing == Edit.TIME;
        timingWidgets.add(tpTimeStepper);
        tpBpmStepper = new Stepper("BPM  -  click the value to type", rx, MY + 280, rw, 64,
                () -> editing == Edit.BPM ? editBuf + "|" : selTp == null || !selTp.uninherited ? "-" : fmtBpm(selTp.bpm),
                () -> adjustTpBpm(-1), () -> adjustTpBpm(-0.1), () -> adjustTpBpm(0.1), () -> adjustTpBpm(1));
        tpBpmStepper.onValue = () -> beginEdit(Edit.BPM);
        tpBpmStepper.editing = () -> editing == Edit.BPM;
        tpSvStepper = new Stepper("Scroll velocity  -  click the value to type", rx, MY + 280, rw, 64,
                () -> editing == Edit.SV ? editBuf + "|" : selTp == null || !selTp.isSv() ? "-" : String.format(Locale.ROOT, "x%.2f", selTp.svMultiplier()),
                () -> adjustTpSv(-0.1), () -> adjustTpSv(-0.01), () -> adjustTpSv(0.01), () -> adjustTpSv(0.1));
        tpSvStepper.onValue = () -> beginEdit(Edit.SV);
        tpSvStepper.editing = () -> editing == Edit.SV;
        timingWidgets.add(tpBpmStepper);
        timingWidgets.add(tpSvStepper);
        timingWidgets.add(new Button("Add BPM here", rx, MY + 218, 162, 44, Button.Style.SECONDARY, this::addBpmHere));
        timingWidgets.add(new Button("Add SV here", rx + 178, MY + 218, 162, 44, Button.Style.SECONDARY, this::addSvHere));
        timingWidgets.add(new Button("Delete point", rx, MY + 162, rw, 44, Button.Style.SECONDARY, this::deleteTp));
        timingWidgets.add(new Button("Done", MX + MW - 32 - 140, MY + 24, 140, 48, Button.Style.PRIMARY, this::closeTiming));
    }

    private void openTiming() {
        editing = Edit.NONE;
        if (playing) togglePlay();
        chart.sortTiming();
        selTp = nearestTp(time);
        tScroll = 0;
        timingOpen = true;
        ensureTpVisible();
    }

    private void closeTiming() {
        editing = Edit.NONE;
        timingOpen = false;
        chart.sortTiming();
        chart.bpm = tp.bpm;
    }

    private TimingPoint nearestTp(double t) {
        TimingPoint best = null;
        for (TimingPoint p : chart.timing) {
            if (p.time <= t) best = p;
        }
        return best != null ? best : (chart.timing.isEmpty() ? null : chart.timing.get(0));
    }

    private void ensureTpVisible() {
        int i = selTp == null ? 0 : chart.timing.indexOf(selTp);
        if (i < 0) i = 0;
        if (i < tScroll) tScroll = i;
        if (i >= tScroll + TROWS) tScroll = i - TROWS + 1;
        tScroll = Math.max(0, Math.min(Math.max(0, chart.timing.size() - TROWS), tScroll));
    }

    private void moveTpSelection(int d) {
        if (chart.timing.isEmpty()) return;
        int i = selTp == null ? 0 : chart.timing.indexOf(selTp);
        i = Math.max(0, Math.min(chart.timing.size() - 1, i + d));
        selTp = chart.timing.get(i);
        ensureTpVisible();
    }

    private float tRowY(int i) { return MY + MH - 84 - TROW_H - i * TROW_PITCH; }

    private void timingChanged() {
        editing = Edit.NONE;
        chart.sortTiming();
        chart.bpm = tp.bpm;
        markDirty();
        ensureTpVisible();
    }

    private void adjustTpTime(long d) {
        if (selTp == null) return;
        selTp.time = Math.max(0, selTp.time + d);
        timingChanged();
    }

    private void adjustTpBpm(double d) {
        if (selTp == null || !selTp.uninherited) return;
        selTp.bpm = Math.max(30, Math.min(400, Math.round((selTp.bpm + d) * 10) / 10.0));
        selTp.beatLength = 60000.0 / selTp.bpm;
        timingChanged();
    }

    private void adjustTpSv(double d) {
        if (selTp == null || !selTp.isSv()) return;
        selTp.setSvMultiplier(Math.round((selTp.svMultiplier() + d) * 100) / 100.0);
        timingChanged();
    }

    // ---- typing a timing value ----

    private enum Edit { NONE, TIME, BPM, SV }
    private Edit editing = Edit.NONE;
    private String editBuf = "";
    private boolean editFresh;   // the first key replaces the old text

    private void beginEdit(Edit e) {
        if (selTp == null) return;
        if (e == Edit.BPM && !selTp.uninherited) return;
        if (e == Edit.SV && !selTp.isSv()) return;
        editing = e;
        editFresh = true;
        editBuf = e == Edit.TIME ? fmtTime(selTp.time) : e == Edit.BPM ? fmtBpm(selTp.bpm)
                : String.format(Locale.ROOT, "%.2f", selTp.svMultiplier());
    }

    private void typeEdit(char c) {
        if (editing == Edit.NONE) return;
        if (c == ',') c = '.';
        boolean ok = (c >= '0' && c <= '9') || c == '.' || (c == ':' && editing == Edit.TIME);
        if (!ok) return;
        if (editFresh) { editBuf = ""; editFresh = false; }
        if (editBuf.length() < 12) editBuf += c;
    }

    private void backspaceEdit() {
        if (editFresh) { editBuf = ""; editFresh = false; }
        else if (!editBuf.isEmpty()) editBuf = editBuf.substring(0, editBuf.length() - 1);
    }

    /** Applies what was typed. A value that cannot be read keeps the box open so it can be fixed. */
    private void commitEdit() {
        if (editing == Edit.NONE || selTp == null) { editing = Edit.NONE; return; }
        Edit e = editing;
        if (e == Edit.TIME) {
            long t = TimingText.parseTime(editBuf);
            if (t < 0) { flash("Time: type 1:23.450, seconds like 83.45, or milliseconds like 83450"); return; }
            selTp.time = t;
        } else if (e == Edit.BPM) {
            double v = TimingText.parseNumber(editBuf);
            if (Double.isNaN(v) || v <= 0) { flash("BPM: type a number like 128 or 128.5"); return; }
            selTp.bpm = Math.max(30, Math.min(400, Math.round(v * 100) / 100.0));
            selTp.beatLength = 60000.0 / selTp.bpm;
        } else {
            double v = TimingText.parseNumber(editBuf);
            if (Double.isNaN(v) || v <= 0) { flash("Scroll velocity: type a number like 1.5"); return; }
            selTp.setSvMultiplier(Math.max(ScrollMap.MIN, Math.min(ScrollMap.MAX, Math.round(v * 100) / 100.0)));
        }
        editing = Edit.NONE;
        timingChanged();
    }

    private static String fmtBpm(double bpm) {
        return TimingText.fmtBpm(bpm);
    }

    private void addBpmHere() {
        long t = snap(time);
        for (TimingPoint p : chart.timing) {
            if (p.uninherited && Math.abs(p.time - t) <= 1) { selTp = p; ensureTpVisible(); flash("There is already a BPM point here"); return; }
        }
        TimingPoint like = chart.bpmPointAt(t);
        TimingPoint np = new TimingPoint(t, 60000.0 / like.bpm, like.meter, like.sampleSet, like.sampleIndex, like.volume, true, 0);
        chart.timing.add(np);
        selTp = np;
        timingChanged();
        flash("BPM point added at " + fmtTime(t));
    }

    private void addSvHere() {
        long t = snap(time);
        for (TimingPoint p : chart.timing) {
            if (p.isSv() && Math.abs(p.time - t) <= 1) { selTp = p; ensureTpVisible(); flash("There is already a scroll point here"); return; }
        }
        TimingPoint np = TimingPoint.sv(t, chart.svAt(t), chart.timingAt(t));
        chart.timing.add(np);
        selTp = np;
        timingChanged();
        flash("Scroll velocity point added at " + fmtTime(t));
    }

    private void deleteTp() {
        if (selTp == null) { flash("Nothing selected"); return; }
        if (selTp.uninherited) {
            int reds = 0;
            for (TimingPoint p : chart.timing) if (p.uninherited && p.bpm > 0) reds++;
            if (selTp == tp || reds <= 1) { flash("The first BPM point cannot be deleted"); return; }
        }
        int i = chart.timing.indexOf(selTp);
        chart.timing.remove(selTp);
        selTp = chart.timing.isEmpty() ? null : chart.timing.get(Math.max(0, Math.min(chart.timing.size() - 1, i - 1)));
        timingChanged();
    }

    private static String fmtTime(long ms) {
        return TimingText.fmtTime(ms);
    }

    // ---------------- song setup overlay ----------------

    private void buildSetup() {
        float cx = SX + 32, cw = SW - 64;
        for (int i = 0; i < SETUP_TABS.length; i++) setupTabWidgets.add(new ArrayList<>());
        List<Widget> general = setupTabWidgets.get(0), diff = setupTabWidgets.get(1), audio = setupTabWidgets.get(2),
                design = setupTabWidgets.get(3), adv = setupTabWidgets.get(4);

        // ---- General: song and map metadata, background, video ----
        float lw = 240, gap = 14;
        float ax = cx, bx = ax + lw + gap;
        float rx = bx + lw + 28, rw = 320;
        float r1 = SY + 372, r2 = r1 - 90, r3 = r2 - 90;
        artistField = makeField("Artist", ax, r1, lw, chart.artist, s -> { chart.artist = s; markDirty(); });
        titleField = makeField("Title", ax, r2, lw, chart.title, s -> { chart.title = s; markDirty(); });
        creatorField = makeField("Beatmap creator", ax, r3, lw, chart.creator, s -> { chart.creator = s; markDirty(); });
        versionField = makeField("Difficulty name", bx, r1, lw, chart.version, s -> { chart.version = s; markDirty(); });
        sourceField = makeField("Source", bx, r2, lw, chart.songSource, s -> { chart.songSource = s; markDirty(); });
        tagsField = makeField("Tags", bx, r3, lw, chart.tags, s -> { chart.tags = s; markDirty(); });
        tagsField.maxLen = 200;
        sourceField.maxLen = 100;
        for (TextField f : new TextField[] {artistField, titleField, creatorField, versionField, sourceField, tagsField}) {
            general.add(f);
        }
        float sy1 = r1 - 6, step = 90;
        general.add(new Stepper("Background image", rx, sy1, rw, 64,
                () -> fitName(bgOptions.isEmpty() ? "(none)" : bgOptions.get(bgIndex)),
                null, () -> changeBackground(-1), () -> changeBackground(1), null));
        general.add(new Stepper("Background video", rx, sy1 - step, rw, 64,
                () -> fitName(videoOptions.isEmpty() ? "(none)" : videoOptions.get(videoIndex)),
                null, () -> changeVideo(-1), () -> changeVideo(1), null));
        general.add(new Stepper("Video offset (ms)", rx, sy1 - 2 * step, rw, 64,
                () -> String.valueOf(chart.videoOffsetMs),
                () -> adjustVideoOffset(-100), () -> adjustVideoOffset(-10), () -> adjustVideoOffset(10), () -> adjustVideoOffset(100)));

        // ---- Difficulty: HP, key count, approach rate (unused in mania), overall difficulty ----
        DiffSlider hp = new DiffSlider("HP Drain Rate", "Easy", "Insane", cx, SY + 358, cw, 0, 100, 5, 1,
                v -> String.format(Locale.ROOT, "%.1f", v / 10.0),
                () -> (int) Math.round(chart.hp * 10), v -> { chart.hp = v / 10.0; markDirty(); });
        hp.hint = "The constant rate of health-bar drain throughout the song.";
        DiffSlider kc = new DiffSlider("Key Count", "1", "9", cx, SY + 270, cw, 1, 9, 1, 1,
                v -> v + "K", () -> chart.keys, this::setKeys);
        kc.hint = "The column count. Lowering it needs the removed columns to be empty.";
        DiffSlider ar = new DiffSlider("Approach Rate", "Slow", "Fast", cx, SY + 182, cw, 0, 100, 5, 1,
                v -> "n/a", () -> 50, v -> { });
        ar.enabled = false;
        ar.hint = "Not used in osu!mania. The scroll speed is set in Settings.";
        DiffSlider od = new DiffSlider("Overall Difficulty", "Easy", "Insane", cx, SY + 94, cw, 0, 100, 5, 1,
                v -> String.format(Locale.ROOT, "%.1f", v / 10.0),
                () -> (int) Math.round(chart.od * 10), v -> { chart.od = v / 10.0; markDirty(); });
        od.hint = "The harshness of the hit window.";
        diff.add(hp);
        diff.add(kc);
        diff.add(ar);
        diff.add(od);

        // ---- Audio: default sample set and sample volume ----
        audio.add(new Stepper("Default sample set", cx, SY + 360, 320, 64,
                () -> SAMPLE_SETS[Math.max(0, Math.min(2, chart.sampleSet - 1))],
                null, () -> cycleSampleSet(-1), () -> cycleSampleSet(1), null));
        DiffSlider vol = new DiffSlider("Sample volume", "Quiet", "Loud", cx, SY + 262, cw, 5, 100, 5, 1,
                v -> v + " %", () -> setupVolume, v -> setupVolume = v);
        vol.hint = "Written to the timing points when you press Apply.";
        audio.add(vol);
        audio.add(new Button("Apply to all timing points", cx + cw - 320, SY + 368, 320, 48, Button.Style.SECONDARY,
                this::applyAudioToAllPoints));

        // ---- Design: countdown, widescreen, epilepsy warning, skin ----
        design.add(new Stepper("Countdown", cx, SY + 360, 360, 64,
                () -> COUNTDOWNS[Math.max(0, Math.min(3, chart.countdown))],
                null, () -> { chart.countdown = (chart.countdown + 3) % 4; markDirty(); },
                () -> { chart.countdown = (chart.countdown + 1) % 4; markDirty(); }, null));
        design.add(new Stepper("Countdown offset (beats)", cx + 410, SY + 360, 360, 64,
                () -> String.valueOf(chart.countdownOffset),
                null, () -> { chart.countdownOffset = Math.max(0, chart.countdownOffset - 1); markDirty(); },
                () -> { chart.countdownOffset = Math.min(8, chart.countdownOffset + 1); markDirty(); }, null));
        Toggle wide = new Toggle("Widescreen support", cx, SY + 262, 400, 64,
                () -> chart.widescreenStoryboard, v -> { chart.widescreenStoryboard = v; markDirty(); });
        wide.hint = "The storyboard uses a wide screen.";
        Toggle epi = new Toggle("Epilepsy warning", cx + 410, SY + 262, 400, 64,
                () -> chart.epilepsyWarning, v -> { chart.epilepsyWarning = v; markDirty(); });
        epi.hint = "The chart has strobing or flashing effects.";
        design.add(wide);
        design.add(epi);
        skinField = makeField("Preferred skin (folder name)", cx, SY + 170, 360, chart.skinPreference,
                s -> { chart.skinPreference = s; markDirty(); });
        skinField.maxLen = 40;
        design.add(skinField);

        // ---- Advanced: special style ----
        Toggle special = new Toggle("Special style (N+1)", cx, SY + 240, 500, 64,
                () -> chart.specialStyle, v -> { chart.specialStyle = v; markDirty(); });
        special.hint = "Adds a special extra column, like the osu!mania N+1 style.";
        adv.add(special);

        setupDone = new Button("Done", SX + SW - 32 - 140, SY + 24, 140, 48, Button.Style.PRIMARY, this::closeSetup);
        selectSetupTab(0);
    }

    private float setupTabX(int i) {
        return SX + 32 + i * (TAB_W + TAB_GAP);
    }

    private void selectSetupTab(int i) {
        if (focus != null) focus.focused = false;
        focus = null;
        setupTab = Math.max(0, Math.min(SETUP_TABS.length - 1, i));
        setupWidgets.clear();
        setupWidgets.addAll(setupTabWidgets.get(setupTab));
        setupWidgets.add(setupDone);
    }

    private void cycleSampleSet(int d) {
        chart.sampleSet = ((chart.sampleSet - 1 + d + 3) % 3) + 1;
        markDirty();
    }

    /** Writes the default sample set and the sample volume to every timing point. */
    private void applyAudioToAllPoints() {
        for (TimingPoint t : chart.timing) {
            t.sampleSet = chart.sampleSet;
            t.volume = setupVolume;
        }
        markDirty();
        Toast.show("Applied to " + chart.timing.size() + " timing points");
    }

    /** Changes the number of columns. Lowering it is refused while a note sits in a column that would go away. */
    private void setKeys(int k) {
        k = Math.max(1, Math.min(9, k));
        if (k == chart.keys) return;
        if (k < chart.keys) {
            int highest = -1;
            for (Note n : chart.notes) highest = Math.max(highest, n.lane);
            if (highest >= k) {
                long now = System.currentTimeMillis();
                if (now - lastKeyBlockToast > 1500) {
                    lastKeyBlockToast = now;
                    Toast.show("Move or delete the notes in column " + (highest + 1) + " first");
                }
                return;
            }
        }
        chart.keys = k;
        stageW = k * LANE_W;
        stageX = (W - stageW) / 2;
        selected.clear();
        clipboard.clear();
        undoStack.clear();   // earlier steps were made for the old column count
        redoStack.clear();
        markDirty();
    }

    private static String fitName(String s) {
        return s.length() > 18 ? s.substring(0, 15) + "..." : s;
    }

    private TextField makeField(String label, float x, float y, float w, String text,
                                java.util.function.Consumer<String> onChange) {
        final TextField f = new TextField(label, x, y, w, 44, text);
        f.onChange = onChange;
        f.onPress = () -> focusField(f);
        return f;
    }

    private void focusField(TextField f) {
        if (focus != null) focus.focused = false;
        focus = f;
        f.focused = true;
    }

    private void openSetup() {
        titleField.text = chart.title;
        artistField.text = chart.artist == null ? "" : chart.artist;
        creatorField.text = chart.creator == null ? "" : chart.creator;
        versionField.text = chart.version;
        sourceField.text = chart.songSource == null ? "" : chart.songSource;
        tagsField.text = chart.tags == null ? "" : chart.tags;
        skinField.text = chart.skinPreference == null ? "" : chart.skinPreference;
        setupVolume = chart.firstTiming().volume;
        bgOptions = new ArrayList<>();
        bgOptions.add("(none)");
        bgIndex = 0;
        if (chart.source != null) {
            for (FileHandle f : chart.source.parent().list()) {
                String e = f.extension().toLowerCase();
                if (!f.isDirectory() && (e.equals("png") || e.equals("jpg") || e.equals("jpeg"))) {
                    bgOptions.add(f.name());
                    if (f.name().equals(chart.backgroundFile)) bgIndex = bgOptions.size() - 1;
                }
            }
        }
        videoOptions = new ArrayList<>();
        videoOptions.add("(none)");
        videoIndex = 0;
        if (chart.source != null) {
            for (FileHandle f : chart.source.parent().list()) {
                if (f.isDirectory()) continue;
                String e = f.extension().toLowerCase();
                for (String v : VIDEO_EXT) {
                    if (!v.equals(e)) continue;
                    videoOptions.add(f.name());
                    if (f.name().equals(chart.videoFile)) videoIndex = videoOptions.size() - 1;
                }
            }
        }
        selectSetupTab(0);
        setupOpen = true;
    }

    private void closeSetup() {
        if (focus != null) focus.focused = false;
        focus = null;
        setupOpen = false;
    }

    private void changeBackground(int d) {
        if (bgOptions.size() <= 1) {
            flash("Put .png or .jpg images in the song folder first");
            return;
        }
        bgIndex = (bgIndex + d + bgOptions.size()) % bgOptions.size();
        if (bgIndex == 0) {
            chart.backgroundFile = null;
            chart.background = null;
        } else {
            chart.backgroundFile = bgOptions.get(bgIndex);
            chart.background = chart.source.parent().child(chart.backgroundFile);
        }
        backdrop.set(Settings.showBackground ? chart.background : null);
        markDirty();
    }

    private void changeVideo(int d) {
        if (videoOptions.size() <= 1) {
            flash("Put a video (.mp4, .avi, .mkv, .webm ...) in the song folder first");
            return;
        }
        videoIndex = (videoIndex + d + videoOptions.size()) % videoOptions.size();
        if (videoIndex == 0) {
            chart.videoFile = null;
            chart.video = null;
        } else {
            chart.videoFile = videoOptions.get(videoIndex);
            chart.video = chart.source.parent().child(chart.videoFile);
        }
        markDirty();
    }

    private void adjustVideoOffset(int d) {
        chart.videoOffsetMs = Math.max(-60000, Math.min(60000, chart.videoOffsetMs + d));
        markDirty();
    }

    @Override
    protected List<Widget> getWidgets() {
        return setupOpen ? setupWidgets : timingOpen ? timingWidgets : widgets;
    }

    // ---------------- timing helpers ----------------

    private double stepOf(TimingPoint bp) { return 60000.0 / bp.bpm / DIVS[snapIdx]; }
    private double stepMs() { return stepOf(chart.bpmPointAt(time)); }
    // The timeline follows the BPM (when "BPM changes scroll speed" is not Off, like in play): a section at twice the base
    // BPM is stretched twice as long, so a beat is the same height everywhere. The map is rebuilt every frame in update().
    private ScrollMap map = new ScrollMap(new ArrayList<>(), false);

    private float yOf(double t) { return (float) (PLAY_Y + (map.pos(t) - map.pos(time)) * zoom / 1000.0); }
    private double timeAtY(float y) { return map.timeAt(map.pos(time) + (y - PLAY_Y) * 1000.0 / zoom); }

    private long snap(double t) {
        TimingPoint bp = chart.bpmPointAt(t);
        double step = stepOf(bp);
        long k = Math.round((t - bp.time) / step);
        double r = bp.time + k * step;
        long next = chart.nextBpmTime(bp);
        if (next != Long.MAX_VALUE && r >= next) r = next;   // never snap past the next BPM point
        return Math.round(r);
    }

    private double maxTime() {
        // the song length is not known without decoding it, so do not cap long songs at a minute
        return Math.max(music == null ? 60000 : 600000, chart.lengthMs() + 20000);
    }

    private void changeSnap(int d) {
        snapIdx = Math.max(0, Math.min(DIVS.length - 1, snapIdx + d));
    }

    // ---------------- playback ----------------

    private void togglePlay() {
        if (playing) {
            if (music != null) {
                time = music.getPosition() * 1000.0;
                music.pause();
            }
            playing = false;
        } else {
            if (music != null) {
                music.play();
                music.setPosition((float) (time / 1000.0));
            }
            playing = true;
            prevTime = time;
            lastRawMs = Double.NaN;
        }
    }

    private void seekTo(double ms) {
        time = Math.max(0, Math.min(maxTime(), ms));
        prevTime = time;
        lastRawMs = Double.NaN;
        if (playing && music != null) music.setPosition((float) (time / 1000.0));
    }

    /** Move count grid steps (each 1/perBeat of a beat) along the BPM section at the playhead, landing exactly on grid lines. */
    private void stepBy(int count, double perBeat) {
        TimingPoint bp = chart.bpmPointAt(count < 0 ? time - 0.5 : time);
        double step = 60000.0 / bp.bpm / perBeat;
        double pos = (time - bp.time) / step;
        long k = count > 0 ? (long) Math.floor(pos + 1e-6) : (long) Math.ceil(pos - 1e-6);
        double target = bp.time + (k + count) * step;
        long next = chart.nextBpmTime(bp);
        if (count > 0 && next != Long.MAX_VALUE && target > next) target = next;
        if (count < 0 && target < bp.time && bp != chart.firstTiming()) target = bp.time;
        seekTo(target);
    }

    /** Fills the grid arrays for the visible time range. Every BPM point starts its own grid. */
    private void computeGrid(double tBottom, double tTop) {
        gN = 0;
        int div = DIVS[snapIdx];
        double zpm = zoom / 1000.0;
        List<TimingPoint> reds = new ArrayList<>();
        for (TimingPoint p : chart.timing) if (p.uninherited && p.bpm > 0) reds.add(p);
        if (reds.isEmpty()) reds.add(tp);
        double measuresBefore = 0;
        for (int i = 0; i < reds.size(); i++) {
            TimingPoint bp = reds.get(i);
            double beat = 60000.0 / bp.bpm;
            int meter = Math.max(1, bp.meter);
            double step = beat / div;
            double start = i == 0 ? Double.NEGATIVE_INFINITY : bp.time;
            double end = i + 1 < reds.size() ? reds.get(i + 1).time : Double.POSITIVE_INFINITY;
            double lo = Math.max(start, tBottom), hi = Math.min(end, tTop);
            if (hi >= lo) {
                long kmin = (long) Math.ceil((lo - bp.time) / step - 1e-9);
                long kmax = (long) Math.floor((hi - bp.time) / step + 1e-9);
                float pxStep = (float) (step * zpm * map.multiplierAt(bp.time));
                for (long k = kmin; k <= kmax && gN < gT.length; k++) {
                    double tt = bp.time + k * step;
                    if (tt >= end - 1e-6) break;   // the next BPM point owns this time
                    boolean isBeat = Math.floorMod(k, (long) div) == 0;
                    if (!isBeat && pxStep < 6f) continue;
                    long beatIdx = Math.floorDiv(k, (long) div);
                    boolean measure = isBeat && Math.floorMod(beatIdx, (long) meter) == 0;
                    gT[gN] = tt;
                    gK[gN] = (byte) (measure ? 2 : (isBeat ? 1 : 0));
                    gM[gN] = measure ? (int) Math.floor(measuresBefore) + (int) Math.floorDiv(beatIdx, (long) meter) + 1 : 0;
                    gN++;
                }
            }
            if (i + 1 < reds.size()) measuresBefore += Math.max(0, end - bp.time) / (beat * meter);
        }
    }

    @Override
    protected void update(float dt) {
        backdropDim = Math.max(0.5f, Settings.backgroundDim / 100f);
        map = ScrollMap.forMode(chart.timing, false, Settings.bpmScrollMode, (long) maxTime());
        if (playing) {
            if (music != null) {
                time = smoothedAudioMs();
                if (!music.isPlaying()) playing = false;
            } else {
                time += dt * 1000.0;
            }
            if (hitSounds && time > prevTime) {
                for (Note n : chart.notes) {
                    if (n.time > prevTime && n.time <= time) hitBank.play(n);
                }
            }
        }
        // while the song plays the audio decides the time; do not cut it off at the guessed length
        if (!playing || music == null) time = Math.min(maxTime(), time);
        time = Math.max(0, time);
        if (playing && music == null && time >= maxTime()) playing = false;
        prevTime = time;

        playBtn.label = playing ? "Pause" : "Play";
        toolSelect.selected = tool == Tool.SELECT;
        toolNote.selected = tool == Tool.NOTE;
        toolHold.selected = tool == Tool.HOLD;
        toolSpam.selected = tool == Tool.SPAM;
        snapBtn.label = "Snap 1/" + DIVS[snapIdx];
        undoBtn.enabled = !undoStack.isEmpty();
        redoBtn.enabled = !redoStack.isEmpty();
        boolean anySel = !selected.isEmpty();
        for (Chip c : selChips) c.enabled = anySel;
        layoutLeft();
        if (timingOpen) {
            boolean red = selTp != null && selTp.uninherited;
            tpBpmStepper.visible = red;
            tpSvStepper.visible = !red;
            tpBpmStepper.enabled = tpSvStepper.enabled = selTp != null;
        }
    }

    /** Audio position with the coarse OpenAL steps smoothed out using nanoTime. Never runs backwards. */
    private double smoothedAudioMs() {
        double raw = music.getPosition() * 1000.0;
        if (!music.isPlaying()) {
            lastRawMs = Double.NaN;
            return raw;
        }
        long now = System.nanoTime();
        if (Double.isNaN(lastRawMs) || raw != lastRawMs) {
            lastRawMs = raw;
            lastRawNanos = now;
        }
        double est = raw + Math.min(100.0, (now - lastRawNanos) / 1_000_000.0);
        if (Math.abs(est - time) > 60) return raw;   // a seek or drift: trust the audio
        return Math.max(est, time);
    }

    // ---------------- editing ----------------

    private void markDirty() {
        dirty = true;
        confirmExit = false;
        selected.retainAll(new HashSet<>(chart.notes));
    }

    private void exec(Cmd c) {
        c.redo();
        undoStack.push(c);
        redoStack.clear();
        markDirty();
    }

    private void addNote(final Note n) {
        exec(new Cmd() {
            public void redo() { chart.notes.add(n); chart.sortNotes(); }
            public void undo() { chart.notes.remove(n); }
        });
    }

    private void removeNote(final Note n) {
        selected.remove(n);
        exec(new Cmd() {
            public void redo() { chart.notes.remove(n); }
            public void undo() { chart.notes.add(n); chart.sortNotes(); }
        });
    }

    private void undo() {
        if (undoStack.isEmpty()) { flash("Nothing to undo"); return; }
        Cmd c = undoStack.pop();
        c.undo();
        redoStack.push(c);
        markDirty();
    }

    private void redo() {
        if (redoStack.isEmpty()) { flash("Nothing to redo"); return; }
        Cmd c = redoStack.pop();
        c.redo();
        undoStack.push(c);
        markDirty();
    }

    /** A note in this lane that overlaps [start, end], or null. */
    private Note conflict(int lane, long start, long end) {
        for (Note n : chart.notes) {
            if (n.lane != lane) continue;
            long ns = n.time, ne = n.isHold() ? n.endTime : n.time;
            if (start <= ne + 1 && end >= ns - 1) return n;
        }
        return null;
    }

    private void placeTap(int lane, long t) {
        if (chart.spamIn(t, t) != null) { flash("That part is a spam section"); return; }
        if (conflict(lane, t, t) != null) { flash("A note is already there"); return; }
        addNote(new Note(lane, t));
    }

    /** Adds a spam section; any notes inside it go with it (one undo step brings both back). */
    private void addSpam(final SpamSection sec) {
        final List<Note> inside = new ArrayList<>();
        for (Note n : chart.notes) if (n.time <= sec.end && Math.max(n.time, n.endTime) >= sec.start) inside.add(n);
        selected.removeAll(inside);
        exec(new Cmd() {
            public void redo() { chart.notes.removeAll(inside); chart.spam.add(sec); chart.sortSpam(); }
            public void undo() { chart.spam.remove(sec); chart.notes.addAll(inside); chart.sortNotes(); }
        });
        if (!inside.isEmpty()) flash(inside.size() + (inside.size() == 1 ? " note" : " notes") + " replaced by the spam section");
    }

    private void removeSpam(final SpamSection sec) {
        exec(new Cmd() {
            public void redo() { chart.spam.remove(sec); }
            public void undo() { chart.spam.add(sec); chart.sortSpam(); }
        });
    }

    private void deleteSelected() {
        if (selected.isEmpty()) { flash("Nothing selected"); return; }
        final List<Note> list = new ArrayList<>(selected);
        selected.clear();
        exec(new Cmd() {
            public void redo() { chart.notes.removeAll(list); }
            public void undo() { chart.notes.addAll(list); chart.sortNotes(); }
        });
    }

    private void toggleSound(final int flag) {
        if (selected.isEmpty()) { flash("Select notes first (click a note)"); return; }
        final List<Note> list = new ArrayList<>(selected);
        boolean all = true;
        for (Note n : list) if ((n.hitSound & flag) == 0) all = false;
        final boolean set = !all;
        final int[] old = new int[list.size()];
        for (int i = 0; i < old.length; i++) old[i] = list.get(i).hitSound;
        exec(new Cmd() {
            public void redo() {
                for (Note n : list) n.hitSound = set ? (n.hitSound | flag) : (n.hitSound & ~flag);
            }
            public void undo() {
                for (int i = 0; i < old.length; i++) list.get(i).hitSound = old[i];
            }
        });
        String name = flag == 2 ? "Whistle" : flag == 4 ? "Finish" : "Clap";
        flash(name + (set ? " added" : " removed"));
    }

    private void mirror() {
        if (selected.isEmpty()) { flash("Select notes first (click a note)"); return; }
        final List<Note> list = new ArrayList<>(selected);
        final int keys = chart.keys;
        exec(new Cmd() {
            public void redo() { for (Note n : list) n.lane = keys - 1 - n.lane; }
            public void undo() { for (Note n : list) n.lane = keys - 1 - n.lane; }
        });
    }

    private void copySelected() {
        if (selected.isEmpty()) { flash("Nothing selected"); return; }
        clipboard.clear();
        for (Note n : selected) clipboard.add(n.copyAt(n.time));
        flash("Copied " + clipboard.size() + " notes");
    }

    private void paste() {
        if (clipboard.isEmpty()) { flash("Clipboard is empty"); return; }
        long min = Long.MAX_VALUE;
        for (Note n : clipboard) min = Math.min(min, n.time);
        long shift = snap(time) - min;
        final List<Note> add = new ArrayList<>();
        for (Note n : clipboard) add.add(n.copyAt(n.time + shift));
        for (Note n : add) {
            if (conflict(n.lane, n.time, n.isHold() ? n.endTime : n.time) != null) {
                flash("Not enough space to paste here");
                return;
            }
        }
        exec(new Cmd() {
            public void redo() { chart.notes.addAll(add); chart.sortNotes(); }
            public void undo() { chart.notes.removeAll(add); }
        });
        selected.clear();
        selected.addAll(add);
        flash("Pasted " + add.size() + " notes");
    }

    private int laneAt(float mx, float my) {
        if (mx < stageX || mx >= stageX + stageW || my < 88 || my > H - 72) return -1;
        return (int) ((mx - stageX) / LANE_W);
    }

    private Note noteAtY(int lane, float my) {
        for (Note n : chart.notes) {
            if (n.lane != lane) continue;
            float yb = yOf(n.time);
            if (n.isHold()) {
                float yt = yOf(n.endTime);
                if (my >= yb - NOTE_H / 2 && my <= yt + NOTE_H / 2) return n;
            } else if (Math.abs(my - yb) <= NOTE_H / 2 + 4) {
                return n;
            }
        }
        return null;
    }

    private void flash(String msg) {
        Toast.show(msg);
    }

    private void save() {
        try {
            chart.bpm = tp.bpm;
            if (chart.converted) {   // never overwrite the osu! standard map: save the converted chart as its own mania file
                FileHandle std = chart.source;
                FileHandle out = std.parent().child(std.nameWithoutExtension() + " [Mania].osu");
                chart.version = chart.version.replace(" (converted)", "") + " Mania";
                chart.source = out;
                chart.converted = false;
            }
            chart.source.writeString(OsuChartWriter.write(chart), false, "UTF-8");
            dirty = false;
            confirmExit = false;
            flash("Saved");
        } catch (Exception e) {
            Gdx.app.error("Editor", "Save failed", e);
            flash("Save failed: " + e.getMessage());
        }
    }

    private void testPlay() {
        boolean notesAfter = false;
        for (Note n : chart.notes) if (n.time >= (long) time) { notesAfter = true; break; }
        if (!notesAfter) { flash("No notes after the playhead to test"); return; }
        if (playing) togglePlay();
        game.showScreen(new PlayScreen(game, chart, (long) time, this));
    }

    private void requestExit() {
        if (dirty && !confirmExit) {
            confirmExit = true;
            flash("Unsaved changes! Exit again to discard, or Save first.");
            return;
        }
        game.switchTo(new EditorMenuScreen(game));
    }

    @Override
    protected void onBack() {
        requestExit();
    }

    // ---------------- input ----------------

    private boolean ctrl() {
        return Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT) || Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT);
    }

    private boolean shift() {
        return Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
    }

    @Override
    protected boolean onKey(int keycode) {
        if (setupOpen) {
            if (focus != null) {
                if (keycode == Input.Keys.BACKSPACE) focus.backspace();
                else if (keycode == Input.Keys.ENTER || keycode == Input.Keys.ESCAPE || keycode == Input.Keys.TAB) {
                    focus.focused = false;
                    focus = null;
                }
                return true;
            }
            if (keycode == Input.Keys.LEFT) selectSetupTab((setupTab + SETUP_TABS.length - 1) % SETUP_TABS.length);
            else if (keycode == Input.Keys.RIGHT) selectSetupTab((setupTab + 1) % SETUP_TABS.length);
            else if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.ENTER) closeSetup();
            return true;
        }

        if (timingOpen) {
            if (editing != Edit.NONE) {   // typing a value: Enter applies, Esc cancels
                if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) commitEdit();
                else if (keycode == Input.Keys.ESCAPE) editing = Edit.NONE;
                else if (keycode == Input.Keys.BACKSPACE) backspaceEdit();
                return true;
            }
            if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.ENTER) closeTiming();
            else if (keycode == Input.Keys.UP) moveTpSelection(-1);
            else if (keycode == Input.Keys.DOWN) moveTpSelection(1);
            else if (keycode == Input.Keys.FORWARD_DEL) deleteTp();
            return true;
        }

        if (ctrl()) {
            switch (keycode) {
                case Input.Keys.S: save(); return true;
                case Input.Keys.Z: if (shift()) redo(); else undo(); return true;
                case Input.Keys.Y: redo(); return true;
                case Input.Keys.A: selected.clear(); selected.addAll(chart.notes); return true;
                case Input.Keys.C: copySelected(); return true;
                case Input.Keys.X: copySelected(); if (!selected.isEmpty()) deleteSelected(); return true;
                case Input.Keys.V: paste(); return true;
                case Input.Keys.H: mirror(); return true;
                default: return false;
            }
        }
        switch (keycode) {
            case Input.Keys.SPACE: togglePlay(); return true;
            case Input.Keys.UP: stepBy(1, DIVS[snapIdx]); return true;
            case Input.Keys.DOWN: stepBy(-1, DIVS[snapIdx]); return true;
            case Input.Keys.PAGE_UP: stepBy(1, 0.25); return true;
            case Input.Keys.PAGE_DOWN: stepBy(-1, 0.25); return true;
            case Input.Keys.LEFT: changeSnap(-1); return true;
            case Input.Keys.RIGHT: changeSnap(1); return true;
            case Input.Keys.HOME: seekTo(0); return true;
            case Input.Keys.END: seekTo(chart.lengthMs()); return true;
            case Input.Keys.FORWARD_DEL: deleteSelected(); return true;
            case Input.Keys.W: toggleSound(2); return true;
            case Input.Keys.E: toggleSound(4); return true;
            case Input.Keys.R: toggleSound(8); return true;
            default: break;
        }
        int[] b = Settings.bindsFor(chart.keys);
        for (int i = 0; i < chart.keys && i < b.length; i++) {
            if (b[i] == keycode) {
                placeTap(i, snap(time));
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onTyped(char c) {
        if (setupOpen && focus != null) focus.type(c);
        else if (timingOpen) typeEdit(c);
    }

    @Override
    protected void onScroll(float amount) {
        if (timingOpen) {
            tScroll = Math.max(0, Math.min(Math.max(0, chart.timing.size() - TROWS), tScroll + (int) Math.signum(amount)));
            return;
        }
        if (setupOpen) return;
        int dir = -(int) Math.signum(amount);
        if (ctrl()) {
            zoom = Math.max(100, Math.min(1200, zoom + dir * 25));
        } else if (shift()) {
            stepBy(dir, 1);
        } else {
            stepBy(dir, DIVS[snapIdx]);
        }
    }

    @Override
    protected boolean onTouch(float mx, float my) {
        if (timingOpen) {
            if (editing != Edit.NONE) commitEdit();   // clicking somewhere else applies the typed value
            for (int i = 0; i < TROWS && tScroll + i < chart.timing.size(); i++) {
                float ry = tRowY(i);
                if (mx >= MX + 24 && mx <= MX + 24 + 340 && my >= ry && my <= ry + TROW_H) {
                    selTp = chart.timing.get(tScroll + i);
                    return true;
                }
            }
            return true;
        }
        if (setupOpen) {
            for (int i = 0; i < SETUP_TABS.length; i++) {
                float tx = setupTabX(i);
                if (mx >= tx && mx <= tx + TAB_W && my >= TAB_Y && my <= TAB_Y + TAB_H) {
                    selectSetupTab(i);
                    return true;
                }
            }
            if (focus != null) { focus.focused = false; focus = null; }
            return true;
        }
        if (mx >= SIDE_X + 12 && mx <= SIDE_X + SIDE_W - 12) {
            if (my >= rowOptY && my <= rowOptY + ROW_H) { optionsOpen = !optionsOpen; return true; }
            if (my >= rowTimingY && my <= rowTimingY + ROW_H) { openTiming(); return true; }
            if (my >= rowSetupY && my <= rowSetupY + ROW_H) { openSetup(); return true; }
        }
        if (mx >= TL_X - 8 && mx <= TL_X + TL_W + 8 && my >= TL_Y - 10 && my <= TL_Y + TL_H + 12) {
            scrubbing = true;
            scrubTo(mx);
            return true;
        }
        if (mx >= MM_X - 4 && mx <= MM_X + MM_W + 4 && my >= MM_Y && my <= MM_Y + MM_H) {
            scrubMini = true;
            seekTo((my - MM_Y) / MM_H * maxTime());
            return true;
        }
        int lane = laneAt(mx, my);
        if (lane < 0) return false;

        if (tool == Tool.SPAM) {   // drag across the stage to mark a stretch where the player can mash any key
            long t0 = snap(timeAtY(my));
            if (chart.spamIn(t0, t0) != null) { flash("Right-click a spam section to remove it"); return true; }
            spamDragging = true;
            spamStart = t0;
            spamEnd = t0;
            return true;
        }
        Note hit = noteAtY(lane, my);
        if (hit != null) {
            if (ctrl() || shift()) {
                if (!selected.remove(hit)) selected.add(hit);
            } else if (!selected.contains(hit) || selected.size() > 1) {
                selected.clear();
                selected.add(hit);
            }
            return true;
        }
        if (!ctrl() && !shift()) selected.clear();
        if (tool == Tool.SELECT) return true;   // the Select tool never places notes

        long t = snap(timeAtY(my));
        if (conflict(lane, t, t) != null) return true;
        dragging = true;
        dragLane = lane;
        dragStart = t;
        dragEnd = t;
        return true;
    }

    @Override
    protected void onDrag(float mx, float my) {
        if (scrubbing) { scrubTo(mx); return; }
        if (scrubMini) { seekTo(Math.max(0f, Math.min(MM_H, my - MM_Y)) / MM_H * maxTime()); return; }
        if (spamDragging) { spamEnd = snap(timeAtY(my)); return; }
        if (dragging) dragEnd = snap(timeAtY(my));
    }

    @Override
    protected void onRelease(float mx, float my) {
        if (scrubbing) { scrubbing = false; return; }
        if (scrubMini) { scrubMini = false; return; }
        if (spamDragging) {
            spamDragging = false;
            long a = Math.min(spamStart, spamEnd), b = Math.max(spamStart, spamEnd);
            if (b - a < SpamSection.MIN_LENGTH_MS) flash("Drag up the stage to set how long the spam section is");
            else if (chart.spamIn(a, b) != null) flash("Another spam section is in the way");
            else addSpam(new SpamSection(a, b));
            return;
        }
        if (!dragging) return;
        dragging = false;
        long a = Math.min(dragStart, dragEnd), b = Math.max(dragStart, dragEnd);
        if (b - a < stepMs() * 0.5) {
            if (tool != Tool.HOLD) placeTap(dragLane, a);
        } else if (conflict(dragLane, a, b) != null) {
            flash("A note is in the way");
        } else if (chart.spamIn(a, b) != null) {
            flash("That part is a spam section");
        } else {
            addNote(new Note(dragLane, a, b));
        }
    }

    private void scrubTo(float mx) {
        float f = Math.max(0f, Math.min(1f, (mx - TL_X) / TL_W));
        seekTo(f * maxTime());
    }

    @Override
    protected boolean onRightClick(float mx, float my) {
        if (setupOpen || timingOpen) return true;
        int lane = laneAt(mx, my);
        if (lane < 0) return false;
        Note n = noteAtY(lane, my);
        if (n != null) {
            removeNote(n);
        } else {
            long t = (long) timeAtY(my);
            SpamSection sec = chart.spamIn(t, t);
            if (sec != null) removeSpam(sec);
        }
        return true;
    }

    @Override
    public void hide() {
        if (playing) togglePlay();
    }

    // ---------------- drawing ----------------

    private void capsule(Color c, float alpha, float x, float cy, float w) {
        shapes.setColor(c.r, c.g, c.b, 0.18f * alpha);
        Draw.roundRect(shapes, x - 3, cy - NOTE_H / 2f - 3, w + 6, NOTE_H + 6, NOTE_H / 2f + 3);
        shapes.setColor(c.r, c.g, c.b, alpha);
        Draw.roundRect(shapes, x, cy - NOTE_H / 2f, w, NOTE_H, NOTE_H / 2f);
        shapes.setColor(1f, 1f, 1f, 0.35f * alpha);
        Draw.roundRect(shapes, x + 6, cy + 1f, w - 12, 2.5f, 1.2f);
    }

    /** A spam section: a warm band over every lane with bright edges. */
    private void drawSpam(long start, long end, float alpha) {
        float yb = yOf(start), yt = yOf(end);
        if (yb > H + 40 || yt < -40) return;
        shapes.setColor(SPAM.r, SPAM.g, SPAM.b, 0.16f * alpha);
        shapes.rect(stageX, yb, stageW, Math.max(0f, yt - yb));
        shapes.setColor(SPAM.r, SPAM.g, SPAM.b, 0.9f * alpha);
        shapes.rect(stageX, yb - 1.5f, stageW, 3f);
        shapes.rect(stageX, yt - 1.5f, stageW, 3f);
        shapes.setColor(SPAM.r, SPAM.g, SPAM.b, 0.45f * alpha);
        shapes.rect(stageX, yb, 3f, Math.max(0f, yt - yb));
        shapes.rect(stageX + stageW - 3f, yb, 3f, Math.max(0f, yt - yb));
    }

    private void drawNote(Note n, float alpha, boolean isSelected) {
        float x = stageX + n.lane * LANE_W;
        Color base = isSelected ? NOTE_SEL : (n.lane % 2 == 0 ? NOTE_A : NOTE_B);
        float yb = yOf(n.time);
        float nx = x + 6, nw = LANE_W - 12;
        if (n.isHold()) {
            float yt = yOf(n.endTime);
            if (yb > H + 40 || yt < -40) return;
            shapes.setColor(base.r, base.g, base.b, 0.22f * alpha);
            shapes.rect(nx + 8, yb, nw - 16, Math.max(0f, yt - yb));
            capsule(base, alpha, nx, yt, nw);
            capsule(base, alpha, nx, yb, nw);
        } else {
            if (yb > H + 40 || yb < -40) return;
            capsule(base, alpha, nx, yb, nw);
        }
        // hitsound markers, just above the note
        float cx = x + LANE_W / 2f, dy = yb + NOTE_H / 2f + 7f;
        if ((n.hitSound & 2) != 0) { shapes.setColor(DOT_WHISTLE.r, DOT_WHISTLE.g, DOT_WHISTLE.b, alpha); shapes.circle(cx - 14, dy, 3, 12); }
        if ((n.hitSound & 4) != 0) { shapes.setColor(DOT_FINISH.r, DOT_FINISH.g, DOT_FINISH.b, alpha); shapes.circle(cx, dy, 3, 12); }
        if ((n.hitSound & 8) != 0) { shapes.setColor(DOT_CLAP.r, DOT_CLAP.g, DOT_CLAP.b, alpha); shapes.circle(cx + 14, dy, 3, 12); }
    }

    private void drawSpamLabel(long start, long end, int required) {
        float ym = (yOf(start) + yOf(end)) / 2f;
        if (ym < 100 || ym > H - 80) return;
        Draw.text(batch, Fonts.heading, "SPAM", stageX, ym + 4, stageW, Align.center, SPAM_TEXT);
        Draw.text(batch, Fonts.small, required + " presses for full marks", stageX, ym - 22, stageW, Align.center,
                Theme.TEXT_DIM);
    }

    private void drawRow(float y) {
        boolean hov = mouse.x >= SIDE_X + 12 && mouse.x <= SIDE_X + SIDE_W - 12 && mouse.y >= y && mouse.y <= y + ROW_H;
        shapes.setColor(1f, 1f, 1f, hov ? 0.11f : 0.05f);
        Draw.roundRect(shapes, SIDE_X + 12, y, SIDE_W - 24, ROW_H, 12);
    }

    private void drawRowText(String label, String chevron, float y) {
        Draw.text(batch, Fonts.small, label, SIDE_X + 28, y + ROW_H / 2f, 150, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, chevron, SIDE_X + SIDE_W - 48, y + ROW_H / 2f, 24, Align.center, Theme.TEXT_DIM);
    }

    @Override
    protected void drawShapesExtra() {
        // everything behind the editor goes dark (a chart background shows through a little)
        shapes.setColor(0f, 0f, 0f, (Settings.showBackground && chart.background != null) ? 0.80f : 0.97f);
        shapes.rect(0, 0, W, H);

        // side panels
        Draw.panel(shapes, SIDE_X, SIDE_Y, SIDE_W, SIDE_H, 14, PANEL_BG);
        Draw.panel(shapes, RIGHT_X, SIDE_Y, RIGHT_W, SIDE_H, 14, PANEL_BG);
        Draw.divider(shapes, RIGHT_X + 16, 584, RIGHT_W - 32);
        Draw.divider(shapes, RIGHT_X + 16, 452, RIGHT_W - 32);
        Draw.divider(shapes, RIGHT_X + 16, 314, RIGHT_W - 32);

        // song card: title, artist and info pills (text is drawn in drawExtra)
        float cardX = SIDE_X + 12, cardW = SIDE_W - 24;
        shapes.setColor(CARD_BG);
        Draw.roundRect(shapes, cardX, 530, cardW, 92, 12);
        float pillX = cardX + 12;
        for (String t : infoChips()) {
            float pw = Draw.textWidth(Fonts.small, t) + 18;
            shapes.setColor(1f, 1f, 1f, 0.10f);
            Draw.roundRect(shapes, pillX, 538, pw, 24, 12);
            pillX += pw + 6;
        }
        drawRow(rowOptY);
        drawRow(rowTimingY);
        drawRow(rowSetupY);


        double tBottom = timeAtY(0);
        double tTop = timeAtY(H);

        shapes.setColor(0.015f, 0.04f, 0.07f, 0.94f);
        shapes.rect(stageX, 0, stageW, H);

        // beat grid: every BPM point starts its own grid
        computeGrid(tBottom, tTop);
        for (int g = 0; g < gN; g++) {
            float y = yOf(gT[g]);
            if (gK[g] == 2) {
                shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.55f);
                shapes.rect(stageX, y - 1f, stageW, 2.5f);
            } else if (gK[g] == 1) {
                shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.22f);
                shapes.rect(stageX, y - 0.5f, stageW, 1.5f);
            } else {
                shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.07f);
                shapes.rect(stageX, y - 0.5f, stageW, 1f);
            }
        }

        // timing points: red = BPM, green = scroll velocity
        for (TimingPoint p : chart.timing) {
            float y = yOf(p.time);
            if (y < -4 || y > H + 4) continue;
            if (p.isSv()) shapes.setColor(0.35f, 0.95f, 0.50f, 0.85f);
            else shapes.setColor(1f, 0.32f, 0.38f, 0.9f);
            shapes.rect(stageX, y - 1f, stageW, 2f);
            shapes.rect(stageX - 8, y - 4, 8, 8);
            if (p == selTp && timingOpen) shapes.rect(stageX - 14, y - 6, 14, 12);
        }

        for (int i = 1; i < chart.keys; i++) {
            shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.14f);
            shapes.rect(stageX + i * LANE_W - 0.5f, 0, 1f, H);
        }
        for (int e = 0; e <= 1; e++) {
            float ex = stageX + e * stageW;
            shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.07f);
            shapes.rect(ex - 9, 0, 18, H);
            shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.16f);
            shapes.rect(ex - 4, 0, 8, H);
            shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.95f);
            shapes.rect(ex - 1, 0, 2, H);
        }

        for (SpamSection sec : chart.spam) drawSpam(sec.start, sec.end, 1f);
        if (spamDragging) drawSpam(Math.min(spamStart, spamEnd), Math.max(spamStart, spamEnd), 0.6f);

        for (Note n : chart.notes) drawNote(n, 1f, selected.contains(n));

        if (!setupOpen && !timingOpen && tool != Tool.SELECT && tool != Tool.SPAM) {
            if (dragging) {
                long a = Math.min(dragStart, dragEnd), b = Math.max(dragStart, dragEnd);
                drawNote(b - a < stepMs() * 0.5 ? new Note(dragLane, a) : new Note(dragLane, a, b), 0.55f, false);
            } else {
                int lane = laneAt(mouse.x, mouse.y);
                if (lane >= 0) drawNote(new Note(lane, snap(timeAtY(mouse.y))), 0.3f, false);
            }
        }

        // judgement line
        shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.12f);
        shapes.rect(stageX, PLAY_Y - 5, stageW, 10);
        shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.95f);
        shapes.rect(stageX, PLAY_Y - 1, stageW, 2);

        // header and footer bars (they cover whatever scrolls under them)
        shapes.setColor(0.02f, 0.03f, 0.05f, 0.97f);
        shapes.rect(0, H - 70, W, 70);
        Draw.gradientBar(shapes, 0, H - 72, W, 2, new Color(CYAN.r, CYAN.g, CYAN.b, 0.8f), new Color(CYAN.r, CYAN.g, CYAN.b, 0f));
        shapes.setColor(0.02f, 0.03f, 0.05f, 0.97f);
        shapes.rect(0, 0, W, 72);
        shapes.setColor(1f, 1f, 1f, 0.08f);
        shapes.rect(0, 72, W, 1);

        // note overview strip on the right: the whole song, the visible window and the playhead
        double tot = Math.max(1.0, maxTime());
        shapes.setColor(1f, 1f, 1f, 0.06f);
        shapes.rect(MM_X, MM_Y, MM_W, MM_H);
        float lw = (MM_W - 2) / (float) chart.keys;
        shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.55f);
        for (Note n : chart.notes) shapes.rect(MM_X + 1 + n.lane * lw, MM_Y + (float) Math.min(1.0, n.time / tot) * MM_H, lw, 1f);
        float wy0 = MM_Y + (float) Math.max(0.0, Math.min(1.0, tBottom / tot)) * MM_H;
        float wy1 = MM_Y + (float) Math.max(0.0, Math.min(1.0, tTop / tot)) * MM_H;
        shapes.setColor(1f, 1f, 1f, 0.16f);
        shapes.rect(MM_X - 2, wy0, MM_W + 4, Math.max(2f, wy1 - wy0));
        shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 1f);
        shapes.rect(MM_X - 3, MM_Y + (float) Math.min(1.0, time / tot) * MM_H - 1f, MM_W + 6, 2f);

        // seek bar in the footer: progress, timing points, knob
        double total = tot;
        float played = (float) Math.min(1.0, time / total) * TL_W;
        shapes.setColor(1f, 1f, 1f, 0.10f);
        Draw.roundRect(shapes, TL_X, TL_Y, TL_W, TL_H, TL_H / 2f);
        shapes.setColor(CYAN.r, CYAN.g, CYAN.b, 0.9f);
        Draw.roundRect(shapes, TL_X, TL_Y, Math.max(TL_H, played), TL_H, TL_H / 2f);
        for (TimingPoint p : chart.timing) {
            if (p.isSv()) shapes.setColor(0.35f, 0.95f, 0.50f, 0.9f);
            else shapes.setColor(1f, 0.32f, 0.38f, 0.95f);
            shapes.rect(TL_X + (float) Math.min(1.0, p.time / total) * TL_W, TL_Y - 3, 1.5f, TL_H + 6);
        }
        shapes.setColor(1f, 1f, 1f, 1f);
        shapes.circle(TL_X + played, TL_Y + TL_H / 2f, 8f, 24);
        if (timingOpen) {
            shapes.setColor(0f, 0f, 0f, 0.65f);
            shapes.rect(0, 0, W, H);
            Draw.panel(shapes, MX, MY, MW, MH, 24, Theme.GLASS);
            Draw.divider(shapes, MX + 32, MY + MH - 70, MW - 64);
            for (int i = 0; i < TROWS && tScroll + i < chart.timing.size(); i++) {
                TimingPoint p = chart.timing.get(tScroll + i);
                float ry = tRowY(i);
                shapes.setColor(p == selTp ? Theme.ACCENT_DARK : Theme.PANEL_LIGHT);
                Draw.roundRect(shapes, MX + 24, ry, 340, TROW_H, 10);
                if (p.isSv()) shapes.setColor(0.25f, 0.70f, 0.38f, 1f);
                else shapes.setColor(0.85f, 0.25f, 0.32f, 1f);
                Draw.roundRect(shapes, MX + 34, ry + 11, 46, 22, 8);
            }
            if (chart.timing.size() > TROWS) {
                float trackH = TROWS * TROW_PITCH - 4, top = tRowY(0) + TROW_H;
                float thumbH = Math.max(28f, trackH * TROWS / chart.timing.size());
                float f = tScroll / (float) (chart.timing.size() - TROWS);
                shapes.setColor(1f, 1f, 1f, 0.06f);
                Draw.roundRect(shapes, MX + 24 + 346, top - trackH, 5, trackH, 2);
                shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0.8f);
                Draw.roundRect(shapes, MX + 24 + 346, top - thumbH - f * (trackH - thumbH), 5, thumbH, 2);
            }
        }

        if (setupOpen) {
            shapes.setColor(0f, 0f, 0f, 0.65f);
            shapes.rect(0, 0, W, H);
            Draw.panel(shapes, SX, SY, SW, SH, 24, Theme.GLASS);
            for (int i = 0; i < SETUP_TABS.length; i++) {
                shapes.setColor(i == setupTab ? Theme.ACCENT : Theme.PANEL_LIGHT);
                Draw.roundRect(shapes, setupTabX(i), TAB_Y, TAB_W, TAB_H, 12);
            }
            Draw.divider(shapes, SX + 32, SY + SH - 128, SW - 64);
        }
    }

    @Override
    protected void drawExtra() {
        if (timingOpen) {
            float top = MY + MH;
            Draw.text(batch, Fonts.heading, "Timing", MX + 32, top - 38, 400, Align.left, Theme.TEXT);
            Draw.text(batch, Fonts.small, "Esc to close", MX + MW - 232, top - 38, 200, Align.right, Theme.TEXT_DIM);
            for (int i = 0; i < TROWS && tScroll + i < chart.timing.size(); i++) {
                TimingPoint p = chart.timing.get(tScroll + i);
                float my = tRowY(i) + TROW_H / 2f;
                Draw.text(batch, Fonts.small, p.isSv() ? "SV" : "BPM", MX + 34, my, 46, Align.center, Theme.TEXT);
                Draw.text(batch, Fonts.small, fmtTime(p.time), MX + 92, my, 130, Align.left, Theme.TEXT);
                String v = p.isSv() ? String.format("x%.2f", p.svMultiplier()) : fmtBpm(p.bpm) + " BPM";
                Draw.text(batch, Fonts.small, v, MX + 24 + 340 - 14 - 120, my, 120, Align.right, p == selTp ? Theme.TEXT : Theme.ACCENT_LIGHT);
            }
            if (chart.timing.isEmpty()) Draw.text(batch, Fonts.small, "No timing points", MX + 40, MY + 300, 300, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.small, "Points are added at the playhead, snapped to the grid.",
                    MX + 390, MY + 128, 340, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.small, "SV changes how fast notes scroll (x1.00 = normal).",
                    MX + 390, MY + 104, 340, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.small, editing != Edit.NONE ? "Type a value   |   Enter applies   |   Esc cancels"
                    : "Up / Down select   |   Del removes   |   wheel scrolls", MX + 32, MY + 30, 340, Align.left, Theme.TEXT_DIM);
            return;
        }
        if (setupOpen) {
            float top = SY + SH;
            Draw.text(batch, Fonts.heading, "Song Setup", SX + 32, top - 38, 400, Align.left, Theme.TEXT);
            Draw.text(batch, Fonts.small, "Esc to close", SX + SW - 232, top - 38, 200, Align.right, Theme.TEXT_DIM);
            for (int i = 0; i < SETUP_TABS.length; i++) {
                Draw.text(batch, Fonts.small, SETUP_TABS[i], setupTabX(i), TAB_Y + TAB_H / 2f, TAB_W, Align.center,
                        i == setupTab ? Theme.TEXT : Theme.TEXT_DIM);
            }
            float tx = SX + 32;
            switch (setupTab) {
                case 0: {
                    String audioName = chart.audioFileName == null || chart.audioFileName.isEmpty() ? "(none)" : chart.audioFileName;
                    Draw.text(batch, Fonts.small, "Audio: " + Draw.fit(Fonts.small, audioName, 420), tx, SY + 156, 500, Align.left, Theme.TEXT);
                    Draw.text(batch, Fonts.small, "Artist and Title are the romanised names. Original-script names from",
                            tx, SY + 122, 620, Align.left, Theme.TEXT_DIM);
                    Draw.text(batch, Fonts.small, "imported charts (for example Japanese) are kept when you save.",
                            tx, SY + 98, 620, Align.left, Theme.TEXT_DIM);
                    break;
                }
                case 1:
                    Draw.text(batch, Fonts.small, "Hold Shift for precise difficulty adjustment (0.1 steps).",
                            tx, SY + 48, 520, Align.left, Theme.TEXT_DIM);
                    break;
                case 2:
                    Draw.text(batch, Fonts.small, "This chart has " + chart.timing.size() + " timing points. Each point keeps its own sample set and volume,",
                            tx, SY + 196, 760, Align.left, Theme.TEXT_DIM);
                    Draw.text(batch, Fonts.small, "so charts that change hitsounds mid-song keep working. Apply overwrites all of them",
                            tx, SY + 172, 760, Align.left, Theme.TEXT_DIM);
                    Draw.text(batch, Fonts.small, "with the sample set above and the volume above.",
                            tx, SY + 148, 760, Align.left, Theme.TEXT_DIM);
                    break;
                case 3:
                    Draw.text(batch, Fonts.small, "Letterboxing during breaks is not allowed for osu!mania charts.",
                            tx, SY + 120, 700, Align.left, Theme.TEXT_DIM);
                    Draw.text(batch, Fonts.small, "These options are saved in the .osu for osu!. This game does not use them yet.",
                            tx, SY + 96, 760, Align.left, Theme.TEXT_DIM);
                    break;
                default:
                    Draw.text(batch, Fonts.small, "Game mode", tx, SY + 424, 300, Align.left, Theme.TEXT_DIM);
                    Draw.text(batch, Fonts.heading, "osu!mania", tx, SY + 392, 400, Align.left, Theme.TEXT);
                    Draw.text(batch, Fonts.small, "This editor only makes osu!mania charts. Set the key count on the Difficulty tab.",
                            tx, SY + 340, 760, Align.left, Theme.TEXT_DIM);
                    Draw.text(batch, Fonts.small, "Special style is saved in the .osu for osu!. This game does not change the stage for it yet.",
                            tx, SY + 120, 780, Align.left, Theme.TEXT_DIM);
                    break;
            }
            if (setupTab == 0 || setupTab == 3) {
                Draw.text(batch, Fonts.small, "Click a field to type. Enter closes it.   Left / Right switch tab.",
                        tx, SY + 48, 560, Align.left, Theme.TEXT_DIM);
            }
            return;
        }

        // spam section labels (the live drag shows its length too)
        for (SpamSection sec : chart.spam) drawSpamLabel(sec.start, sec.end, sec.required());
        if (spamDragging) {
            long a = Math.min(spamStart, spamEnd), b = Math.max(spamStart, spamEnd);
            if (b - a >= SpamSection.MIN_LENGTH_MS) drawSpamLabel(a, b, new SpamSection(a, b).required());
        }

        // measure numbers
        for (int g = 0; g < gN; g++) {
            if (gK[g] != 2 || gM[g] < 1) continue;
            float y = yOf(gT[g]);
            if (y < 30 || y > H - 80) continue;
            Draw.text(batch, Fonts.small, String.valueOf(gM[g]), stageX - 70, y, 56, Align.right, Theme.TEXT_DIM);
        }

        // timing point labels, inside the stage next to their line
        for (TimingPoint p : chart.timing) {
            float y = yOf(p.time);
            if (y < 30 || y > H - 80) continue;
            String label = p.isSv() ? String.format("x%.2f", p.svMultiplier()) : fmtBpm(p.bpm) + " BPM";
            Draw.text(batch, Fonts.small, label, stageX + 6, y + 12, stageW - 12, p.isSv() ? Align.right : Align.left,
                    p.isSv() ? new Color(0.55f, 1f, 0.65f, 1f) : new Color(1f, 0.55f, 0.58f, 1f));
        }

        // header: song name and artist (the tool and action buttons are widgets)
        String head = chart.title + (dirty ? " *" : "");
        Draw.text(batch, Fonts.body, Draw.fit(Fonts.body, head, 400), 28, H - 26, 400, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, chart.artist == null ? "" : chart.artist, 400), 28, H - 50, 400, Align.left, Theme.TEXT_DIM);

        // left panel: song card and rows
        float cx0 = SIDE_X + 24, cw0 = SIDE_W - 48;
        Draw.text(batch, Fonts.body, Draw.fit(Fonts.body, chart.title, cw0), cx0, 602, cw0, Align.left, Theme.TEXT);
        String sub = (chart.artist == null || chart.artist.isEmpty() ? "" : chart.artist + "  -  ") + chart.version;
        Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, sub, cw0), cx0, 578, cw0, Align.left, Theme.TEXT_DIM);
        float pillX = cx0;
        for (String t : infoChips()) {
            float pw = Draw.textWidth(Fonts.small, t) + 18;
            Draw.text(batch, Fonts.small, t, pillX, 550, pw, Align.center, Theme.TEXT);
            pillX += pw + 6;
        }
        drawRowText("Options", optionsOpen ? "v" : ">", rowOptY);
        drawRowText("Timing & SV", ">", rowTimingY);
        drawRowText("Song Setup", ">", rowSetupY);

        // right panel: note inspector
        float rx = RIGHT_X + 20, rw = RIGHT_W - 40;
        Draw.text(batch, Fonts.body, "Note Inspector", rx, 606, rw, Align.left, Theme.TEXT);
        String l1, l2 = "";
        if (selected.isEmpty()) {
            l1 = "Select a note to inspect";
        } else if (selected.size() == 1) {
            Note sn = selected.iterator().next();
            l1 = "Lane " + (sn.lane + 1) + "  -  " + (sn.isHold() ? "Hold " + (sn.endTime - sn.time) + " ms" : "Tap");
            l2 = "At " + fmtTime(sn.time);
        } else {
            l1 = selected.size() + " notes selected";
        }
        Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, l1, rw), rx, 566, rw, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, l2, rx, 542, rw, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, chart.notes.size() + " notes total", rx, 514, rw, Align.left, Theme.TEXT);
        int[] perLane = new int[chart.keys];
        for (Note n : chart.notes) if (n.lane >= 0 && n.lane < perLane.length) perLane[n.lane]++;
        StringBuilder lanes = new StringBuilder("Lanes: ");
        for (int i = 0; i < perLane.length; i++) lanes.append(i > 0 ? "/" : "").append(perLane[i]);
        Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, lanes.toString(), rw), rx, 490, rw, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, "Chart end at " + fmtTime(chart.lengthMs()), rx, 466, rw, Align.left, Theme.TEXT_DIM);
        if (!chart.spam.isEmpty()) {
            Draw.text(batch, Fonts.small, chart.spam.size() + (chart.spam.size() == 1 ? " spam section" : " spam sections"),
                    rx, 442, rw, Align.left, Theme.TEXT_DIM);
        }

        Draw.text(batch, Fonts.small, Draw.caps("Shortcuts"), rx, 296, rw, Align.left, Theme.TEXT_DIM);
        String[][] keys = {
                {"Space", "Play"}, {"Wheel", "Scrub"}, {"Ctrl+Wheel", "Zoom"}, {"Left/Right", "Snap"},
                {"Lane keys", "Record"}, {"R-click", "Delete"}, {"Ctrl+C/V", "Clipboard"}, {"Ctrl+Z / Y", "Undo"}};
        float hy = 272;
        for (String[] k : keys) {
            Draw.text(batch, Fonts.small, k[0], rx, hy, 124, Align.left, CYAN);
            Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, k[1], rw - 128), rx + 128, hy, rw - 128, Align.left, Theme.TEXT_DIM);
            hy -= 22;
        }

        // footer: time, seek bar end, zoom, audio hint
        int ms = (int) Math.max(0, Math.round(time));
        Draw.text(batch, Fonts.body, String.format("%02d:%02d.%02d", ms / 60000, (ms / 1000) % 60, (ms % 1000) / 10),
                126, 36, 180, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, fmtLen((long) Math.max(0, maxTime())), TL_X + TL_W + 14, 36, 64, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, String.valueOf(zoom), 1132, 36, 64, Align.center, Theme.TEXT);
        String hint = null;
        boolean warn = false;
        if (music == null) { hint = "No audio loaded"; warn = true; }
        if (hint != null) Draw.text(batch, Fonts.small, hint, TL_X, 58, 300, Align.left, warn ? Theme.WARN : Theme.TEXT_DIM);
    }

    @Override
    public void dispose() {
        if (music != null) music.dispose();
        hitBank.dispose();
        super.dispose();
    }
}
