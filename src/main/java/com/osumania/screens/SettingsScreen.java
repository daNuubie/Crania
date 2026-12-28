package com.osumania.screens;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;
import com.osumania.gameplay.ScrollSpeed;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.ui.BoChip;
import com.osumania.ui.BoHeader;
import com.osumania.ui.BoRow;
import com.osumania.ui.BoStyle;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Icons;
import com.osumania.ui.KeyBox;
import com.osumania.ui.NoteSkin;
import com.osumania.ui.Theme;
import com.osumania.ui.Widget;

/**
 * Settings, laid out like a console shooter's options menu: tabs along the top, a list of dark rows grouped under
 * section titles (the selected row is orange), and a description panel on the right.
 * Mouse: hover selects, click changes, right click goes back one step, wheel scrolls.
 * Keyboard: Up / Down select, Left / Right change, Enter changes, R resets the option, Q / E switch tab.
 */
public class SettingsScreen extends MenuScreen {
    private static final String[] TABS = {"Gameplay", "Controls", "Audio", "Graphics", "Interface"};
    private static final String[] DESCS = {
            "How the game plays and what shows behind the notes",
            "The key for each lane, set separately for 4K to 7K",
            "Volume, hit sounds and menu music",
            "Display and performance",
            "How notes look and what shows on screen while you play"};
    private static final int CONTROLS = 1;
    private static final int[] TAB_ICONS = {Icons.GAMEPLAY, Icons.CONTROLS, Icons.AUDIO, Icons.GRAPHICS, Icons.INTERFACE};

    // layout (1280x720)
    private static final float LIST_X = 60, LIST_W = 620, LIST_TOP = 548, LIST_BOT = 92;
    private static final float VIEW_H = LIST_TOP - LIST_BOT;
    private static final float ROW_H = 52, ROW_GAP = 4, HEAD_H = 52;
    private static final float PANEL_X = 740, PANEL_W = 470;
    private static final float BAR_X = LIST_X + LIST_W + 14;
    private static final float TAB_Y = 594, TAB_H = 42;
    private static final float PREV_Y = 100;

    private final List<List<Widget>> tabWidgets = new ArrayList<>();
    private final List<List<BoRow>> tabRows = new ArrayList<>();
    private final float[] tabBottom = new float[TABS.length];   // y where a tab's content ends (before scrolling)
    private final List<Widget> current = new ArrayList<>();
    private final Map<Widget, Float> baseY = new IdentityHashMap<>();
    private final float[] tabX = new float[TABS.length], tabW = new float[TABS.length];

    private int tab = 0, sel = 0, keyMode = 4, listeningLane = -1;
    private String notice = "";
    private KeyBox[] boxes = new KeyBox[0];
    private float scroll, scrollTarget, maxScroll;
    private boolean draggingBar;
    private float dragGrabY, lastMx = -1, lastMy = -1;
    private final Rectangle backHint = new Rectangle();
    private float indX = Float.NaN, indW;       // the tab highlight slides to the chosen tab

    // used while the tab rows are being built
    private int buildTab;
    private float cursor;

    public SettingsScreen(OsuManiaGame game) {
        super(game);
        title = "Settings";
        showTopBar = false;
        showBubbles = false;
        showBottomBar = false;
        slideWidgets = false;
        widgetClip = new Rectangle(LIST_X - 8, LIST_BOT, LIST_W + 16, VIEW_H);

        for (int i = 0; i < TABS.length; i++) {
            tabWidgets.add(new ArrayList<>());
            tabRows.add(new ArrayList<>());
        }
        buildGameplay();
        buildAudio();
        buildGraphics();
        buildInterface();
        buildControls();
        selectTab(0);
    }

    // ---------------- building the rows ----------------

    private void begin(int t) {
        buildTab = t;
        cursor = LIST_TOP;
    }

    private void end() {
        tabBottom[buildTab] = cursor;
    }

    private void header(String text) {
        if (cursor != LIST_TOP) cursor -= 16;
        put(new BoHeader(text, LIST_X, cursor - HEAD_H, LIST_W, HEAD_H));
        cursor -= HEAD_H + 6;
    }

    private BoRow row(BoRow r, String hint) {
        r.x = LIST_X;
        r.y = cursor - ROW_H;
        r.hint = hint;
        put(r);
        cursor -= ROW_H + ROW_GAP;
        return r;
    }

    private void put(Widget w) {
        w.scrollable = true;
        baseY.put(w, w.y);
        tabWidgets.get(buildTab).add(w);
        if (w instanceof BoRow) tabRows.get(buildTab).add((BoRow) w);
    }

    private static BoRow toggle(String label, boolean def, java.util.function.BooleanSupplier get, java.util.function.Consumer<Boolean> set) {
        return BoRow.toggle(label, LIST_W, ROW_H, def, get, set);
    }

    private static BoRow slider(String label, int min, int max, int step, int def, String unit,
                                java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
        return BoRow.slider(label, LIST_W, ROW_H, min, max, step, def, v -> v + unit, get, set);
    }

    private static BoRow choice(String label, String[] options, int def, java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
        return BoRow.choice(label, LIST_W, ROW_H, options, def, get, set);
    }

    private void buildGameplay() {
        begin(0);
        header("Play");
        row(BoRow.slider("Scroll speed", LIST_W, ROW_H, Settings.SCROLL_MIN, Settings.SCROLL_MAX, 1, ScrollSpeed.DEFAULT,
                ScrollSpeed::label, () -> Settings.scrollMul, v -> Settings.scrollMul = v),
                "0.25x is the slowest, 1.00x the normal speed, 7.00x the fastest. F3 / F4 change it while playing.");
        row(slider("Audio offset", Settings.OFFSET_MIN, Settings.OFFSET_MAX, 1, 0, " ms",
                () -> Settings.offsetMs, v -> Settings.offsetMs = v),
                "Raise it if you hit early, lower it if you hit late.");
        row(choice("Ghost tapping", Settings.HIT_WINDOW_NAMES, 1, () -> Settings.hitWindowMode, v -> Settings.hitWindowMode = v),
                "Pressing an empty lane is never a MISS. ManiaClassic: original osu!mania timing, long notes need a precise hold and release. CraniaClassic (default): a little wider MARVELOUS and PERFECT windows and more forgiving long note releases. FNF: the widest and most forgiving.");
        header("Visuals");
        row(slider("Background dim", 0, 100, 5, 70, " %", () -> Settings.backgroundDim, v -> Settings.backgroundDim = v),
                "How dark the chart background is.");
        row(toggle("Show chart background", true, () -> Settings.showBackground, v -> Settings.showBackground = v),
                "Show the chart's picture behind the notes.");
        row(toggle("Hit effects", true, () -> Settings.hitEffects, v -> Settings.hitEffects = v),
                "Hit bursts, lane glow and other small effects.");
        row(toggle("Hit error bar", true, () -> Settings.hitErrorBar, v -> Settings.hitErrorBar = v),
                "Shows how early or late each hit was.");
        row(toggle("Show HP bar", true, () -> Settings.showHpBar, v -> Settings.showHpBar = v),
                "A health bar beside the lanes. Misses drain it, good hits refill it.");
        end();
    }

    private void buildAudio() {
        begin(2);
        header("Volume");
        row(slider("Master volume", 0, 100, 5, 100, " %", () -> Settings.masterVolume, v -> Settings.masterVolume = v), "Overall loudness of the game.");
        row(slider("Music volume", 0, 100, 5, 70, " %", () -> Settings.musicVolume, v -> Settings.musicVolume = v), "Songs and menu music.");
        row(slider("Effect volume", 0, 100, 5, 80, " %", () -> Settings.effectVolume, v -> Settings.effectVolume = v), "Hit sounds and other effects.");
        header("Sounds");
        row(toggle("Hitsounds in gameplay", true, () -> Settings.hitSounds, v -> Settings.hitSounds = v),
                "Play the chart's hit sounds when you hit notes.");
        row(toggle("Menu music", true, () -> Settings.menuMusic, v -> Settings.menuMusic = v),
                "Play songs from your library in the menus.");
        row(toggle("Song previews", true, () -> Settings.songPreview, v -> Settings.songPreview = v),
                "Play the selected song while you browse in song select.");
        header("Welcome and goodbye");
        row(toggle("Intro and outro", true, () -> Settings.introOutro, v -> Settings.introOutro = v),
                "Play the welcome screen when the game starts and the goodbye screen when it closes.");
        row(toggle("Voice lines", true, () -> Settings.voiceLines, v -> Settings.voiceLines = v),
                "Spoken hello and goodbye during the intro and outro.");
        end();
    }

    private void buildGraphics() {
        begin(3);
        header("Display");
        row(toggle("Fullscreen", false, () -> Settings.fullscreen, v -> { Settings.fullscreen = v; Settings.applyFullscreen(); }),
                "Switch between a window and fullscreen.");
        row(toggle("VSync", false, () -> Settings.vsync, v -> { Settings.vsync = v; Settings.applyGraphics(); }),
                "Smoother picture, but can add a little input delay.");
        row(toggle("Show FPS counter", false, () -> Settings.showFps, v -> Settings.showFps = v),
                "Shows the frame rate while you play.");
        header("Background");
        row(toggle("Play background video", true, () -> Settings.showVideo, v -> Settings.showVideo = v),
                "Charts with a video show it behind the notes.");
        end();
    }

    private void buildInterface() {
        begin(4);
        header("Notes");
        BoRow style = row(choice("Note style", NoteSkin.STYLES, 1, () -> Settings.noteStyle, v -> Settings.noteStyle = v),
                "The shape of the notes. Every style except Bar also draws a target at the hit line that lights up when you press the key.");
        BoRow colors = row(choice("Note colors", NoteSkin.SCHEMES, 3, () -> Settings.noteColors, v -> Settings.noteColors = v),
                "Lavender is one color for every lane. The others alternate colors or give each lane its own.");
        BoRow size = row(slider("Note size", 60, 130, 5, 115, " %", () -> Settings.noteSize, v -> Settings.noteSize = v),
                "Make the notes bigger or smaller.");
        BoRow trail = row(slider("Hold trail opacity", 10, 100, 5, 45, " %", () -> Settings.holdOpacity, v -> Settings.holdOpacity = v),
                "How solid the trail of a long note is. It gets brighter while you hold it.");
        style.preview = colors.preview = size.preview = trail.preview = true;
        header("Combo");
        row(toggle("Show combo", true, () -> Settings.showCombo, v -> Settings.showCombo = v), "Show the combo counter while you play.");
        row(slider("Combo size", 50, 150, 5, 100, " %", () -> Settings.comboSize, v -> Settings.comboSize = v), "Make the combo bigger or smaller.");
        row(slider("Combo opacity", 10, 100, 5, 90, " %", () -> Settings.comboOpacity, v -> Settings.comboOpacity = v), "Lower it to see the notes better.");
        row(choice("Combo position", Settings.COMBO_POSITIONS, 0, () -> Settings.comboPos, v -> Settings.comboPos = v), "Where the combo sits on screen.");
        row(toggle("Combo pop animation", true, () -> Settings.comboBump, v -> Settings.comboBump = v), "The combo number bounces when it grows.");
        header("Heads-up display");
        row(toggle("Show judgement text", true, () -> Settings.showJudgement, v -> Settings.showJudgement = v), "MARVELOUS, PERFECT, GREAT and so on.");
        row(toggle("Show score and accuracy", true, () -> Settings.showScore, v -> Settings.showScore = v), "Score, accuracy and misses in the top right corner.");
        row(choice("Song info", Settings.SONG_INFO_NAMES, 0, () -> Settings.songInfo, v -> Settings.songInfo = v),
                "Timer: the song name at the top left with the time below it. Progress bar: a thin bar across the top of the screen. Off: neither.");
        row(toggle("Judgement counters", true, () -> Settings.showCounters, v -> Settings.showCounters = v),
                "Live count of MARVELOUS, PERFECT, GREAT, GOOD, BAD and MISS on the right.");
        end();
    }

    private void buildControls() {
        List<Widget> c = tabWidgets.get(CONTROLS);
        c.clear();
        c.add(new BoHeader("Key mode", LIST_X, LIST_TOP - HEAD_H, LIST_W, HEAD_H));
        int modes = Settings.MAX_KEYS - Settings.MIN_KEYS + 1;
        float chipGap = 6, chipW = (LIST_W - chipGap * (modes - 1)) / modes;   // 1K to 9K side by side in the list width
        for (int k = Settings.MIN_KEYS; k <= Settings.MAX_KEYS; k++) {
            final int kk = k;
            BoChip chip = new BoChip(k + "K", LIST_X + (k - Settings.MIN_KEYS) * (chipW + chipGap), LIST_TOP - HEAD_H - 8 - 44, chipW, 44, () -> {
                keyMode = kk;
                listeningLane = -1;
                notice = "";
                buildControls();
            });
            chip.selected = (k == keyMode);
            c.add(chip);
        }
        c.add(new BoHeader("Bindings", LIST_X, 372, LIST_W, HEAD_H));

        int n = keyMode;
        float gap = 8;
        float boxW = Math.min(78, (LIST_W - gap * (n - 1)) / n);   // 9 boxes still fit the list
        float total = n * boxW + (n - 1) * gap;
        float sx = LIST_X + (LIST_W - total) / 2f;
        boxes = new KeyBox[n];
        for (int i = 0; i < n; i++) {
            final int lane = i;
            KeyBox kb = new KeyBox(sx + i * (boxW + gap), 262, boxW, 96,
                    Input.Keys.toString(Settings.binds[keyMode][i]), () -> {
                        listeningLane = lane;
                        notice = "";
                        refreshListening();
                    });
            boxes[i] = kb;
            c.add(kb);
        }
        c.add(new BoChip("Reset to default", LIST_X, 100, 210, 44, () -> {
            Settings.resetBinds(keyMode);
            listeningLane = -1;
            notice = "";
            buildControls();
        }));
        refreshListening();
        rebuild();
    }

    private void refreshListening() {
        for (int i = 0; i < boxes.length; i++) boxes[i].listening = (tab == CONTROLS && i == listeningLane);
    }

    private void rebuild() {
        current.clear();
        current.addAll(widgets);
        current.addAll(tabWidgets.get(tab));
    }

    @Override
    protected List<Widget> getWidgets() {
        return current;
    }

    /** Opens a tab by index (used for screenshots and tests). */
    public void openTab(int idx) {
        selectTab(idx);
    }

    private void selectTab(int idx) {
        tab = (idx + TABS.length) % TABS.length;
        scroll = scrollTarget = 0f;
        draggingBar = false;
        listeningLane = -1;
        notice = "";
        sel = 0;
        refreshListening();
        rebuild();
        applyScroll();
        select(0, false);
    }

    // ---------------- selection and scrolling ----------------

    private BoRow currentRow() {
        if (tab == CONTROLS) return null;
        List<BoRow> rows = tabRows.get(tab);
        return sel >= 0 && sel < rows.size() ? rows.get(sel) : null;
    }

    private void select(int i, boolean scrollTo) {
        if (tab == CONTROLS) return;
        List<BoRow> rows = tabRows.get(tab);
        if (rows.isEmpty()) return;
        sel = Math.max(0, Math.min(rows.size() - 1, i));
        for (int k = 0; k < rows.size(); k++) rows.get(k).selected = (k == sel);
        if (scrollTo) ensureVisible(rows.get(sel));
    }

    private void ensureVisible(BoRow r) {
        float by = baseY.get(r);
        if (sel == 0) { scrollTarget = 0f; return; }
        if (by + scrollTarget < LIST_BOT + 8) scrollTarget = LIST_BOT + 8 - by;
        else if (by + ROW_H + scrollTarget > LIST_TOP) scrollTarget = LIST_TOP - (by + ROW_H);
        scrollTarget = Math.max(0f, Math.min(maxScroll, scrollTarget));
    }

    private float computeMaxScroll() {
        if (tab == CONTROLS) return 0f;
        float over = (LIST_TOP - tabBottom[tab]) - VIEW_H;
        return over > 0.5f ? over + 12f : 0f;
    }

    private void applyScroll() {
        maxScroll = computeMaxScroll();
        scrollTarget = Math.max(0f, Math.min(maxScroll, scrollTarget));
        scroll = Math.max(0f, Math.min(maxScroll, scroll));
        if (tab == CONTROLS) return;
        for (Widget w : tabWidgets.get(tab)) {
            Float by = baseY.get(w);
            if (by != null) w.y = by + scroll;
        }
    }

    @Override
    protected void update(float delta) {
        layoutTabs();
        if (Float.isNaN(indX)) { indX = tabX[tab]; indW = tabW[tab]; }
        float k = Math.min(1f, 16f * delta);
        indX += (tabX[tab] - indX) * k;
        indW += (tabW[tab] - indW) * k;
        if (tab == CONTROLS) return;
        scroll += (scrollTarget - scroll) * Math.min(1f, 18f * delta);
        if (Math.abs(scrollTarget - scroll) < 0.3f) scroll = scrollTarget;
        applyScroll();

        // the row under the mouse becomes the selected one, but only while the mouse is moving (keys keep control otherwise)
        updateMouse();
        if (Math.abs(mouse.x - lastMx) > 0.5f || Math.abs(mouse.y - lastMy) > 0.5f) {
            lastMx = mouse.x;
            lastMy = mouse.y;
            if (widgetClip.contains(mouse.x, mouse.y) && !draggingBar) {
                List<BoRow> rows = tabRows.get(tab);
                for (int i = 0; i < rows.size(); i++) {
                    if (rows.get(i).contains(mouse.x, mouse.y)) {
                        if (i != sel) select(i, false);
                        break;
                    }
                }
            }
        }
    }

    @Override
    protected void onScroll(float amount) {
        if (maxScroll <= 0f) return;
        scrollTarget = Math.max(0f, Math.min(maxScroll, scrollTarget + amount * ROW_H));
    }

    private float barTrackY() { return LIST_BOT + 6; }
    private float barTrackH() { return VIEW_H - 12; }
    private float barH() { return Math.max(36f, barTrackH() * VIEW_H / (VIEW_H + maxScroll)); }
    private float barY() { return barTrackY() + (barTrackH() - barH()) * (1f - (maxScroll <= 0f ? 0f : scroll / maxScroll)); }

    // ---------------- input ----------------

    private void layoutTabs() {
        float x = LIST_X + 44;
        for (int i = 0; i < TABS.length; i++) {
            tabW[i] = Draw.textWidth(Fonts.body, Draw.caps(TABS[i])) + 48 + 26;
            tabX[i] = x;
            x += tabW[i] + 6;
        }
    }

    @Override
    protected boolean onTouch(float mx, float my) {
        layoutTabs();
        if (my >= TAB_Y && my <= TAB_Y + TAB_H) {
            for (int i = 0; i < TABS.length; i++) {
                if (mx >= tabX[i] && mx <= tabX[i] + tabW[i]) {
                    selectTab(i);
                    return true;
                }
            }
        }
        if (backHint.contains(mx, my)) {
            onBack();
            return true;
        }
        if (maxScroll > 0f && tab != CONTROLS && mx >= BAR_X - 8 && mx <= BAR_X + 14
                && my >= barTrackY() && my <= barTrackY() + barTrackH()) {
            draggingBar = true;
            float by = barY();
            dragGrabY = (my >= by && my <= by + barH()) ? my - by : barH() / 2f;
            onDrag(mx, my);
            return true;
        }
        return false;
    }

    @Override
    protected boolean onRightClick(float mx, float my) {
        if (tab == CONTROLS || !widgetClip.contains(mx, my)) return false;
        List<BoRow> rows = tabRows.get(tab);
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).contains(mx, my)) {
                select(i, false);
                rows.get(i).adjust(-1);
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onDrag(float mx, float my) {
        if (!draggingBar) return;
        float free = barTrackH() - barH();
        if (free <= 0f) return;
        float thumbBottom = Math.max(barTrackY(), Math.min(barTrackY() + free, my - dragGrabY));
        float frac = 1f - (thumbBottom - barTrackY()) / free;
        scrollTarget = scroll = frac * maxScroll;
    }

    @Override
    protected void onRelease(float mx, float my) {
        draggingBar = false;
    }

    @Override
    protected boolean onKey(int keycode) {
        if (tab == CONTROLS && listeningLane >= 0) {
            if (keycode == Input.Keys.ESCAPE) {
                listeningLane = -1;
                notice = "";
                refreshListening();
                return true;
            }
            if (keycode == Input.Keys.R) {
                notice = "R is reserved for restart. Pick another key.";
                return true;
            }
            int[] b = Settings.binds[keyMode];
            int other = -1;
            for (int i = 0; i < b.length; i++) if (b[i] == keycode) other = i;
            if (other >= 0 && other != listeningLane) b[other] = b[listeningLane];
            b[listeningLane] = keycode;
            listeningLane = -1;
            notice = "";
            buildControls();
            return true;
        }
        if (keycode == Input.Keys.Q) { selectTab(tab - 1); return true; }
        if (keycode == Input.Keys.E || keycode == Input.Keys.TAB) { selectTab(tab + 1); return true; }
        if (tab == CONTROLS) return false;

        BoRow r = currentRow();
        switch (keycode) {
            case Input.Keys.DOWN: select(sel + 1, true); return true;
            case Input.Keys.UP: select(sel - 1, true); return true;
            case Input.Keys.PAGE_DOWN: select(sel + 5, true); return true;
            case Input.Keys.PAGE_UP: select(sel - 5, true); return true;
            case Input.Keys.HOME: select(0, true); return true;
            case Input.Keys.END: select(Integer.MAX_VALUE / 2, true); return true;
            case Input.Keys.LEFT: if (r != null) r.adjust(-1); return true;
            case Input.Keys.RIGHT: if (r != null) r.adjust(1); return true;
            case Input.Keys.ENTER: case Input.Keys.SPACE: if (r != null) r.activate(); return true;
            case Input.Keys.R: if (r != null) r.resetToDefault(); return true;
            default: return false;
        }
    }

    // ---------------- drawing ----------------

    private static final String[][] HINTS = {{"ENTER", "SELECT"}, {"ESC", "BACK"}, {"R", "RESET OPTION TO DEFAULT"}, {"Q E", "SWITCH TAB"}};

    @Override
    protected void drawShapesExtra() {
        // dark backdrop
        Color top = Theme.BG_TOP, bottom = Theme.BG_BOTTOM;   // same backdrop as the main menu
        shapes.rect(0, 0, W, H, bottom, bottom, top, top);
        shapes.setColor(BoStyle.SEL_L.r, BoStyle.SEL_L.g, BoStyle.SEL_L.b, 0.05f);
        shapes.circle(W * 0.18f, H * 0.2f, 360f, 60);

        // tabs
        layoutTabs();
        keyChip(LIST_X, TAB_Y + 6, 30, "Q");
        for (int i = 0; i < TABS.length; i++) {
            if (i == tab || mouse.x < tabX[i] || mouse.x > tabX[i] + tabW[i] || mouse.y < TAB_Y || mouse.y > TAB_Y + TAB_H) continue;
            shapes.setColor(1f, 1f, 1f, 0.07f);
            Draw.roundRect(shapes, tabX[i], TAB_Y, tabW[i], TAB_H, TAB_H / 2f);
        }
        if (!Float.isNaN(indX)) {
            Draw.gradientRoundRect(shapes, indX, TAB_Y, indW, TAB_H, TAB_H / 2f, BoStyle.SEL_L, BoStyle.SEL_R);
        }
        for (int i = 0; i < TABS.length; i++) {
            Icons.draw(shapes, TAB_ICONS[i], tabX[i] + 27, TAB_Y + TAB_H / 2f, 20, i == tab ? Theme.TEXT : BoStyle.TEXT_DIM);
        }
        keyChip(tabX[TABS.length - 1] + tabW[TABS.length - 1] + 8, TAB_Y + 6, 30, "E");
        shapes.setColor(1f, 1f, 1f, 0.10f);
        shapes.rect(LIST_X, TAB_Y - 9, PANEL_X + PANEL_W - LIST_X, 1.5f);
        Draw.gradientBar(shapes, LIST_X, 638, 120, 3, BoStyle.SEL_L, new Color(BoStyle.SEL_R.r, BoStyle.SEL_R.g, BoStyle.SEL_R.b, 0f));

        // scrollbar: a thin line with a brighter thumb
        if (maxScroll > 0f && tab != CONTROLS) {
            shapes.setColor(1f, 1f, 1f, 0.12f);
            Draw.roundRect(shapes, BAR_X + 1, barTrackY(), 2, barTrackH(), 1);
            shapes.setColor(1f, 1f, 1f, draggingBar ? 0.95f : 0.7f);
            Draw.roundRect(shapes, BAR_X, barY(), 4, barH(), 2);
        }
        // description card: the tag chip and the note preview
        Draw.panel(shapes, PANEL_X - 22, LIST_BOT, PANEL_W + 44, 468, 16, Theme.GLASS);
        BoRow r = currentRow();
        float tagW = Draw.textWidth(Fonts.small, Draw.caps(TABS[tab])) + 34;
        shapes.setColor(BoStyle.SEL_L.r, BoStyle.SEL_L.g, BoStyle.SEL_L.b, 0.20f);
        Draw.roundRect(shapes, PANEL_X, 470, tagW, 30, 15);
        if (r != null && r.preview) { layoutDesc(r); drawPreview(); }

        // footer hints
        float x = LIST_X;
        for (int i = 0; i < HINTS.length; i++) {
            float bw = Draw.textWidth(Fonts.small, HINTS[i][0]) + 22;
            shapes.setColor(Theme.PANEL_LIGHT);
            Draw.roundRect(shapes, x, 22, bw, 28, 14);
            float tw = Draw.textWidth(Fonts.small, HINTS[i][1]);
            if (i == 1) backHint.set(x, 14, bw + 10 + tw, 44);
            x += bw + 10 + tw + 34;
        }
    }

    private void keyChip(float x, float y, float s, String letter) {
        shapes.setColor(Theme.PANEL_LIGHT);
        Draw.roundRect(shapes, x, y, s, s, 7);
    }

    /** A few notes and targets in the player's chosen style, so the effect of a change can be seen right away. */
    private void drawPreview() {
        float bx = PANEL_X, by = PREV_Y, bw = PANEL_W, bh = prevH;
        shapes.setColor(0f, 0f, 0f, 0.78f);
        shapes.rect(bx, by, bw, bh);
        shapes.setColor(1f, 1f, 1f, 0.22f);
        shapes.rect(bx, by, 2, bh);
        shapes.rect(bx + bw - 2, by, 2, bh);

        int keys = 4;
        float laneW = 100, lx = bx + (bw - keys * laneW) / 2f, recY = by + 62;
        // squeeze the note spread when the box is short, so the notes never poke out of the top
        float k = Math.max(0.35f, Math.min(1f, (bh - 62 - 50) / 112f));
        int style = Settings.noteStyle, scheme = Settings.noteColors, size = Settings.noteSize;
        if (style == NoteSkin.BAR) {
            shapes.setColor(Theme.ACCENT);
            shapes.rect(lx, recY - 2, keys * laneW, 4);
        }
        for (int lane = 0; lane < keys; lane++) {
            float cx = lx + lane * laneW + laneW / 2f;
            NoteSkin.receptor(shapes, style, lane, keys, cx, recY, NoteSkin.color(lane, keys, scheme), lane == 1 ? 0.9f : 0f, size);
        }
        float[][] notes = {{0, 112, 112}, {1, 0, 86}, {2, 62, 62}, {3, 96, 96}};   // lane, head offset, tail offset
        for (float[] n : notes) {
            int lane = (int) n[0];
            float cx = lx + lane * laneW + laneW / 2f;
            boolean hold = n[2] > n[1];
            NoteSkin.note(shapes, style, lane, keys, cx, recY + n[1] * k, recY + n[2] * k, hold,
                    NoteSkin.color(lane, keys, scheme), 1f, Math.min(1f, Settings.holdOpacity / 100f + (lane == 1 ? 0.3f : 0f)), size);
        }
    }

    // ---- description card layout: heading, tag, text, options / values, preview. Top to bottom, never overlapping. ----
    private static final float DESC_TOP = 452, DESC_BOTTOM = LIST_BOT + 16, DESC_GAP = 14, OPT_LINE = 30, PREVIEW_WANT = 190;
    private BitmapFont descFont = Fonts.small;
    private float descH, optTop, optH, prevH;
    private boolean optInline;

    /** Works out where everything below the description starts. The description uses the small, compact font. */
    private void layoutDesc(BoRow r) {
        BitmapFont[] fonts = {Fonts.small};
        for (int i = 0; i < fonts.length; i++) {
            descFont = fonts[i];
            descH = Draw.wrappedHeight(descFont, r.hint, PANEL_W);
            optInline = r.preview;   // rows with a preview list their choices on one line to save height
            optH = r.kind == BoRow.Kind.CHOICE ? (optInline ? OPT_LINE : r.options.length * OPT_LINE) : 52;
            float need = descH + DESC_GAP + optH + (r.preview ? DESC_GAP + PREVIEW_WANT : 0);
            if (DESC_TOP - need >= DESC_BOTTOM) break;
        }
        optTop = DESC_TOP - descH - DESC_GAP;
        prevH = Math.max(90f, Math.min(230f, optTop - optH - DESC_GAP - PREV_Y));
    }

    @Override
    protected void drawExtra() {
        Draw.text(batch, Fonts.title, "SETTINGS", LIST_X, 664, 700, Align.left, BoStyle.TEXT);

        layoutTabs();
        Draw.text(batch, Fonts.small, "Q", LIST_X, TAB_Y + 21, 30, Align.center, BoStyle.TEXT_DIM);
        Draw.text(batch, Fonts.small, "E", tabX[TABS.length - 1] + tabW[TABS.length - 1] + 8, TAB_Y + 21, 30, Align.center, BoStyle.TEXT_DIM);
        for (int i = 0; i < TABS.length; i++) {
            Draw.text(batch, Fonts.body, Draw.caps(TABS[i]), tabX[i] + 26, TAB_Y + TAB_H / 2f, tabW[i] - 26, Align.center,
                    i == tab ? Theme.TEXT : BoStyle.TEXT_DIM);
        }

        // footer
        float x = LIST_X;
        for (int i = 0; i < HINTS.length; i++) {
            float bw = Draw.textWidth(Fonts.small, HINTS[i][0]) + 22;
            Draw.text(batch, Fonts.small, HINTS[i][0], x, 36, bw, Align.center, Theme.TEXT);
            float tw = Draw.textWidth(Fonts.small, HINTS[i][1]);
            Draw.text(batch, Fonts.small, HINTS[i][1], x + bw + 10, 36, tw + 4, Align.left, BoStyle.TEXT);
            x += bw + 10 + tw + 34;
        }

        if (tab == CONTROLS) {
            for (int i = 0; i < boxes.length; i++) {
                Draw.text(batch, Fonts.small, "Lane " + (i + 1), boxes[i].x - 4, 244, boxes[i].w + 8, Align.center, BoStyle.TEXT_DIM);
            }
            if (listeningLane >= 0) {
                Draw.text(batch, Fonts.body, "Press a key for lane " + (listeningLane + 1) + "...  (Esc to cancel)",
                        LIST_X, 200, LIST_W, Align.left, BoStyle.SEL_TEXT);
            } else {
                Draw.text(batch, Fonts.body, "Click a box, then press the key you want.", LIST_X, 200, LIST_W, Align.left, BoStyle.TEXT);
            }
            Draw.text(batch, Fonts.small, notice.isEmpty() ? "R is reserved for restart. If a key is already used, the two lanes swap." : notice,
                    LIST_X, 168, LIST_W, Align.left, notice.isEmpty() ? BoStyle.TEXT_DIM : Theme.WARN);
            Draw.text(batch, Fonts.heading, "Key bindings", PANEL_X, 530, PANEL_W, Align.left, Theme.TEXT);
            Draw.textWrapped(batch, Fonts.body, DESCS[CONTROLS], PANEL_X, 462, PANEL_W, BoStyle.TEXT);
            return;
        }

        BoRow r = currentRow();
        if (r == null) return;
        Draw.text(batch, Fonts.heading, r.label, PANEL_X, 530, PANEL_W, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, Draw.caps(TABS[tab]), PANEL_X, 485, Draw.textWidth(Fonts.small, Draw.caps(TABS[tab])) + 34, Align.center, BoStyle.SEL_TEXT);
        layoutDesc(r);
        Draw.textWrapped(batch, descFont, r.hint, PANEL_X, DESC_TOP, PANEL_W, BoStyle.TEXT);
        if (r.kind == BoRow.Kind.CHOICE) {
            if (optInline) {
                BitmapFont f = Fonts.small;
                float total = 0;
                for (String o : r.options) total += Draw.textWidth(f, o);
                float gap = Math.max(8f, Math.min(24f, (PANEL_W - total) / Math.max(1, r.options.length - 1)));
                float ox = PANEL_X;
                for (int i = 0; i < r.options.length; i++) {
                    boolean on = i == r.current();
                    float ow = Draw.textWidth(f, r.options[i]);
                    Draw.text(batch, f, r.options[i], ox, optTop - OPT_LINE / 2f, ow + 2, Align.left, on ? BoStyle.SEL_TEXT : BoStyle.TEXT_DIM);
                    ox += ow + gap;
                }
            } else {
                for (int i = 0; i < r.options.length; i++) {
                    boolean on = i == r.current();
                    Draw.text(batch, Fonts.body, r.options[i], PANEL_X, optTop - OPT_LINE / 2f - i * OPT_LINE, PANEL_W, Align.left,
                            on ? BoStyle.SEL_TEXT : BoStyle.TEXT_DIM);
                }
            }
        } else {
            Draw.text(batch, Fonts.small, "CURRENT   " + r.valueText(), PANEL_X, optTop - 14, PANEL_W, Align.left, Theme.TEXT);
            Draw.text(batch, Fonts.small, "DEFAULT   " + r.defaultText(), PANEL_X, optTop - 40, PANEL_W, Align.left, BoStyle.TEXT_DIM);
        }
    }

    @Override
    public void hide() {
        Settings.save();
    }

    @Override
    protected void onBack() {
        game.switchTo(new MainMenuScreen(game));
    }
}
