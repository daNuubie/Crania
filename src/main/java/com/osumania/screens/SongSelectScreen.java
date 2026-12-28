package com.osumania.screens;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import com.osumania.chart.Chart;
import com.osumania.chart.ChartLibrary;
import com.osumania.core.FileChooser;
import com.osumania.core.Leaderboard;
import com.osumania.core.NewMaps;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.gameplay.Mods;
import com.osumania.gameplay.Replay;
import com.osumania.ui.Backdrop;
import com.osumania.ui.Button;
import com.osumania.chart.TimingPoint;
import com.osumania.ui.CardArt;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Icons;
import com.osumania.ui.SlantButton;
import com.osumania.ui.Theme;
import com.osumania.ui.Toast;

/**
 * Song select in the osu!lazer layout: a song info card and the records on the left, a big search bar, the key
 * filter and the song cards (with their pictures) on the right, slanted buttons along the bottom.
 */
public class SongSelectScreen extends MenuScreen implements Refreshable {
    // ---- layout (1280x720 virtual units)
    // The list stops above the PLAY button (centre y 14, radius 92 + ring + hover), so its rows never slide under the circle.
    private static final float LIST_X = 640, LIST_TOP = 596, LIST_BOT = 122;
    private static final float FOOT_H = 64;   // height of the bottom bar (Back, Mods, Random, Import)
    private static final float VIEW_H = LIST_TOP - LIST_BOT;
    private static final float BAR_X = 1269;
    private static final float HEAD_H = 76, DIFF_H = 66, GAP = 6, DIFF_INDENT = 22, SLANT = 10;
    private static final float ARC_R = 760;                       // cards curve away from the selected one
    private static final float PAD = VIEW_H / 2f - HEAD_H / 2f;   // lets the first and last card reach the middle
    private static final float SEARCH_X = 656, SEARCH_Y = 648, SEARCH_W = 596, SEARCH_H = 58;
    private static final float INFO_TOP = 720, INFO_BOT = 480;
    private static final float TAB_Y = 440;
    private static final float LB_X = 8, LB_W = 540, LB_TOP = 378, LB_ROW = 52, LB_GAP = 6;
    private static final int LB_ROWS = 5;
    private static final float PLAY_X = 1190, PLAY_Y = 14, PLAY_R = 92;
    private static final Color SHADOW = new Color(0f, 0f, 0f, 0.7f);
    private static final Color CARD = new Color(0.10f, 0.10f, 0.15f, 0.93f);
    private static final Color CARD_HOVER = new Color(0.17f, 0.17f, 0.25f, 0.95f);
    private static final Color CARD_SEL = new Color(0.93f, 0.93f, 0.98f, 0.97f);
    private static final Color DIFF_SEL = new Color(0.82f, 0.78f, 0.98f, 0.98f);
    private static final Color PILL_GREEN = new Color(0.62f, 0.90f, 0.40f, 0.97f);
    private static final Color NEW_PILL = new Color(1f, 0.42f, 0.60f, 0.98f);   // the NEW badge of freshly imported songs
    private static final float NEW_W = 46f;
    private static final Color DARK_TEXT = new Color(0.08f, 0.08f, 0.11f, 1f);
    private static final Color AVATAR = new Color(0.95f, 0.52f, 0.20f, 1f);
    private static final String USER = System.getProperty("user.name", "Player");

    private static final String[] SORTS = {"Title", "Artist", "BPM", "Length", "Recent"};
    private static final String[] CHIP_LABELS = {"All", "4K", "5K", "6K", "7K", "8K+"};
    private static final int[] CHIP_KEYS = {0, 4, 5, 6, 7, 8};

    // remembered while the game is open, so coming back from a song keeps your place
    private static String lastChartId = "";
    private static String lastSearch = "";
    private static int lastSort = 0, lastKeys = 0;

    private static final Map<Chart, Double> NPS = new java.util.concurrent.ConcurrentHashMap<>();

    static double nps(Chart c) {
        return NPS.computeIfAbsent(c, Chart::nps);
    }

    

    

    private final List<SongSet> all = new ArrayList<>();
    private final List<SongSet> sets = new ArrayList<>();
    private final List<SongRow> rows = new ArrayList<>();
    private final Map<Object, float[]> anim = new IdentityHashMap<>();
    private final Random random = new Random();
    private final Rectangle clip = new Rectangle(), scissor = new Rectangle();

    private SongSet selSet;
    private Chart selChart;
    private String search = "";
    private int sort, keyFilter;
    private float scroll, scrollTarget, contentH;
    private boolean dragBar;

    private float[] density = new float[0];
    private List<Leaderboard.Entry> scores = new ArrayList<>();

    private Chart shownBg;
    private String shownBgPath = "";
    private float bgTimer;

    private Button sortBtn, modsPill;
    private SlantButton modsBtn, randomBtn, practiceBtn;
    private SongSet pendingDelete;   // non-null while the "delete this song?" box is open
    private final List<Button> chips = new ArrayList<>();

    

    private final Map<Chart, DiffText> diffTexts = new IdentityHashMap<>();
    private final Color fillC = new Color(), litC = new Color(), pillC = new Color();
    private static final Color STAR_YELLOW = new Color(1f, 0.90f, 0.40f, 1f);
    private static final Color ARTIST_SEL = new Color(0.25f, 0.25f, 0.33f, 1f);
    private static final Color DIM_SEL = new Color(0.25f, 0.25f, 0.32f, 1f);
    private static final Color DIM_NORMAL = new Color(1f, 1f, 1f, 0.8f);

    private boolean loading;      // the song list is being read in the background
    private int loadGen;          // only the newest background load is used
    private int toastedNew;       // how many new maps the last "new maps" message already counted

    private final CardArt art = new CardArt();
    private final float[] artVerts = new float[20];
    private final Map<Chart, String> bestGrade = new IdentityHashMap<>();
    private int infoTab = 1;                  // 0 = Details, 1 = Records

    // right-click menu
    private boolean menuOpen;
    private float menuX, menuY;
    private final List<String> menuLabels = new ArrayList<>();
    private final List<Runnable> menuActions = new ArrayList<>();
    private static final float MENU_W = 236, MENU_ITEM = 40;

    public SongSelectScreen(OsuManiaGame game) {
        super(game);
        title = "Song Select";
        showBottomBar = true;
        backdrop = new Backdrop();
        sort = lastSort;
        keyFilter = lastKeys;
        search = lastSearch;

        showTopBar = false;
        showBottomBar = false;   // the bottom bar is drawn here, so the round Play button can sit on top of it
        showBubbles = false;

        // the search box is drawn here; the key filter chips sit in a strip under it
        float cx = 732;
        for (int i = 0; i < CHIP_KEYS.length; i++) {
            final int code = CHIP_KEYS[i];
            Button b = addButton(CHIP_LABELS[i], cx, 607, 44, 34, Button.Style.TAB, () -> setKeyFilter(code));
            b.small = true;
            chips.add(b);
            cx += 47;
        }

        // under the song info: ranking source, sort and the selected mods
        sortBtn = addButton("", 222, 393, 190, 34, Button.Style.SECONDARY, this::cycleSort);
        sortBtn.small = true;
        modsPill = addButton("Selected mods", 420, 393, 190, 34, Button.Style.SECONDARY, this::openMods);
        modsPill.small = true;

        // bottom bar (Play is the round button, drawn in drawShapesExtra)
        widgets.add(new SlantButton("Back", Icons.BACK, 24, 9, 190, 46, true, false, this::onBack));
        modsBtn = new SlantButton("Mods", Icons.SETTINGS, 330, 9, 112, 46, false, true, this::openMods);
        widgets.add(modsBtn);
        randomBtn = new SlantButton("Random", Icons.SHUFFLE, 450, 9, 112, 46, false, true, this::pickRandom);
        widgets.add(randomBtn);
        widgets.add(new SlantButton("Import", Icons.IMPORT, 570, 9, 112, 46, false, true, () -> FileChooser.pickOsz(game)));
        practiceBtn = new SlantButton("Practice", Icons.PLAY, 690, 9, 126, 46, false, true, this::startPractice);
        widgets.add(practiceBtn);

        updateControls();
        reload(lastChartId);
    }

    // ---------------- data ----------------

    /** Reads the song folders on a background thread, so opening Song Select never freezes on a big library. */
    private void reload(String keepId) {
        final int gen = ++loadGen;
        loading = true;
        Thread t = new Thread(() -> {
            final List<SongSet> built = new ArrayList<>();
            try {
                Map<String, SongSet> map = new LinkedHashMap<>();
                for (Chart c : ChartLibrary.all()) {
                    String key = c.source != null ? c.source.parent().path() : "demo";
                    map.computeIfAbsent(key, k -> new SongSet()).charts.add(c);
                }
                java.util.List<String> folders = new ArrayList<>();
                for (SongSet st : map.values()) {
                    st.finish();
                    Chart first = st.charts.get(0);
                    st.folder = first.source != null ? first.source.parent().name() : null;
                    if (st.folder != null) folders.add(st.folder);
                    built.add(st);
                }
                NewMaps.sync(folders);
                for (SongSet st : built) st.fresh = NewMaps.isNew(st.folder);
            } catch (Throwable e) {
                Gdx.app.error("SongSelect", "Could not read the song list", e);
            }
            Gdx.app.postRunnable(() -> {
                if (gen != loadGen) return;   // a newer load took over, or the screen is gone
                loading = false;
                bestGrade.clear();
                anim.clear();
                diffTexts.clear();
                all.clear();
                all.addAll(built);
                applyFilter(keepId);
                scroll = scrollTarget;
                int fresh = newCount();
                if (fresh > toastedNew) {
                    com.osumania.ui.Toast.show(fresh + (fresh == 1 ? " new map" : " new maps") + " (F4 jumps to the next one)");
                }
                toastedNew = fresh;
            });
        }, "song-loader");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void refresh() {
        reload(selChart != null ? selChart.id() : lastChartId);
    }

    private Comparator<SongSet> comparator() {
        switch (sort) {
            case 1:
                return Comparator.comparing((SongSet s) -> s.artist.toLowerCase())
                        .thenComparing((SongSet s) -> s.title.toLowerCase());
            case 2:
                return Comparator.comparingDouble((SongSet s) -> s.bpmMax);
            case 3:
                return Comparator.comparingLong((SongSet s) -> s.length);
            case 4:
                return (a, b) -> Long.compare(b.added, a.added);
            default:
                return Comparator.comparing((SongSet s) -> s.title.toLowerCase());
        }
    }

    private void applyFilter(String keepId) {
        String q = search.trim().toLowerCase();
        String[] toks = q.isEmpty() ? new String[0] : q.split("\\s+");
        sets.clear();
        for (SongSet s : all) {
            s.view = new ArrayList<>();
            s.keys = null;
            for (Chart c : s.charts) {
                if (keyFilter != 0 && !(keyFilter >= 8 ? c.keys >= 8 : c.keys == keyFilter)) continue;
                if (toks.length > 0) {
                    String hay = (s.title + " " + s.artist + " " + s.creator + " " + c.version + " " + c.keys + "k").toLowerCase();
                    boolean ok = true;
                    for (String t : toks) {
                        if (!hay.contains(t)) { ok = false; break; }
                    }
                    if (!ok) continue;
                }
                s.view.add(c);
            }
            if (!s.view.isEmpty()) sets.add(s);
        }
        sets.sort(comparator());

        SongSet foundSet = null;
        Chart want = null;
        for (SongSet s : sets) {
            for (Chart c : s.view) {
                if (keepId != null && !keepId.isEmpty() && c.id().equals(keepId)) { foundSet = s; want = c; }
                else if (want == null && c == selChart) { foundSet = s; want = c; }
            }
        }
        if (want == null && !sets.isEmpty()) {
            foundSet = sets.get(0);
            want = foundSet.view.get(0);
        }
        selSet = foundSet;
        selChart = want;
        rebuildRows();
        scrollToSelected();
        scroll = scrollTarget;
        onSelectionChanged();
    }

    private void rebuildRows() {
        rows.clear();
        float y = PAD;
        for (SongSet s : sets) {
            rows.add(row(s, null, y, HEAD_H));
            y += HEAD_H + GAP;
            if (s == selSet) {
                for (Chart c : s.view) {
                    rows.add(row(s, c, y, DIFF_H));
                    y += DIFF_H + GAP;
                }
            }
        }
        contentH = y + PAD;
    }

    private SongRow row(SongSet s, Chart c, float y, float h) {
        SongRow r = new SongRow();
        r.set = s;
        r.chart = c;
        r.y = y;
        r.h = h;
        r.index = rows.size();
        return r;
    }

    private void scrollToSelected() {
        float max = Math.max(0f, contentH - VIEW_H);
        for (SongRow r : rows) {
            boolean hit = selChart != null ? r.chart == selChart : (r.chart == null && r.set == selSet);
            if (hit) {
                scrollTarget = r.y + r.h / 2f - VIEW_H / 2f;
                break;
            }
        }
        scrollTarget = Math.max(0f, Math.min(max, scrollTarget));
    }

    // ---------------- selection ----------------

    /** The player has looked at this song: its NEW badge goes away for good. */
    private void markSeen(SongSet s) {
        if (s != null && s.fresh) {
            s.fresh = false;
            NewMaps.markSeen(s.folder);
        }
    }

    private int newCount() {
        int n = 0;
        for (SongSet s : all) if (s.fresh) n++;
        return n;
    }

    /** F4: select the next song (below the current one, then wrapping round) that has a NEW badge. */
    private void jumpToNew() {
        if (sets.isEmpty()) return;
        int from = selSet == null ? -1 : sets.indexOf(selSet);
        for (int i = 1; i <= sets.size(); i++) {
            SongSet s = sets.get((from + i + sets.size()) % sets.size());
            if (!s.fresh) continue;
            if (s == selSet) {
                markSeen(s);
                scrollToSelected();
            } else {
                selectSet(s);
            }
            return;
        }
        com.osumania.ui.Toast.show("No new maps");
    }

    private void selectSet(SongSet s) {
        markSeen(s);
        if (s == selSet || s.view.isEmpty()) return;
        Chart pick = null;
        if (selChart != null) {   // keep the same key count and a similar difficulty
            double best = Double.MAX_VALUE;
            for (Chart c : s.view) {
                double d = (c.keys == selChart.keys ? 0 : 1000) + Math.abs(nps(c) - nps(selChart));
                if (d < best) { best = d; pick = c; }
            }
        }
        if (pick == null) pick = s.view.get(0);
        selSet = s;
        selChart = pick;
        afterSelect();
    }

    private void selectChart(Chart c) {
        markSeen(selSet);
        if (c == selChart) return;
        selChart = c;
        afterSelect();
    }

    private void afterSelect() {
        rebuildRows();
        scrollToSelected();
        onSelectionChanged();
    }

    private void onSelectionChanged() {
        if (selChart == null) {
            density = new float[0];
            scores = new ArrayList<>();
            return;
        }
        lastChartId = selChart.id();
        density = selChart.density(64);
        scores = Leaderboard.top(selChart, LB_ROWS);
    }

    private void moveSet(int d) {
        if (sets.isEmpty() || selSet == null) return;
        int i = Math.max(0, Math.min(sets.size() - 1, sets.indexOf(selSet) + d));
        selectSet(sets.get(i));
    }

    private void moveChart(int d) {
        if (selSet == null || selChart == null) return;
        int i = Math.max(0, Math.min(selSet.view.size() - 1, selSet.view.indexOf(selChart) + d));
        selectChart(selSet.view.get(i));
    }

    private void pickRandom() {
        if (sets.size() < 2) return;
        SongSet s;
        do {
            s = sets.get(random.nextInt(sets.size()));
        } while (s == selSet);
        selectSet(s);
    }

    private void startSelected() {
        if (selChart == null) return;
        markSeen(selSet);
        lastChartId = selChart.id();
        game.switchTo(new PlayScreen(game, selChart));
    }

    /** Practice mode: loop a section, set checkpoints, change the speed. Nothing is saved. */
    private void startPractice() {
        if (selChart == null) return;
        markSeen(selSet);
        lastChartId = selChart.id();
        game.switchTo(new PlayScreen(game, selChart, true));
    }

    private void cycleSort() {
        sort = (sort + 1) % SORTS.length;
        lastSort = sort;
        updateControls();
        applyFilter(selChart != null ? selChart.id() : "");
    }

    private void setKeyFilter(int code) {
        keyFilter = code;
        lastKeys = code;
        updateControls();
        applyFilter(selChart != null ? selChart.id() : "");
    }

    private void updateControls() {
        sortBtn.label = "Sort: " + SORTS[sort];
        for (int i = 0; i < chips.size(); i++) chips.get(i).selected = CHIP_KEYS[i] == keyFilter;
    }

    private void applySearch() {
        lastSearch = search;
        applyFilter(selChart != null ? selChart.id() : "");
    }

    // ---------------- per-frame ----------------

    private float rowTop(SongRow r) {
        return LIST_TOP + scroll - r.y;
    }

    private float intro(SongRow r) {
        float t = (time - 0.15f - Math.min(r.index, 8) * 0.05f) / 0.5f;
        return t >= 1f ? 0f : (1f - Draw.easeOutCubic(t)) * 140f;
    }

    private float[] anim(SongRow r) {
        Object k = r.chart != null ? r.chart : r.set;
        return anim.computeIfAbsent(k, o -> new float[2]);
    }

    /** Left edge of a card. Cards curve away from the middle of the list and the selected one sticks out. */
    private float rowX(SongRow r, float selT, float hoverT) {
        float dy = (rowTop(r) - r.h / 2f) - (LIST_BOT + VIEW_H / 2f);
        float arc = ARC_R - (float) Math.sqrt(Math.max(0f, ARC_R * ARC_R - dy * dy));
        return LIST_X + (r.chart != null ? DIFF_INDENT : 0f) + arc - 34f * selT - 12f * hoverT + intro(r);
    }

    private boolean isSelected(SongRow r) {
        return r.chart != null ? r.chart == selChart : r.set == selSet;
    }

    private boolean hovered(SongRow r) {
        if (mouse.y < LIST_BOT || mouse.y > LIST_TOP) return false;
        float top = rowTop(r);
        return mouse.x >= rowX(r, 0f, 0f) && mouse.y <= top && mouse.y >= top - r.h;
    }

    private boolean overPlay(float mx, float my) {
        float dx = mx - PLAY_X, dy = my - PLAY_Y;
        return dx * dx + dy * dy <= PLAY_R * PLAY_R;
    }

    @Override
    protected void update(float dt) {
        art.frame();
        for (com.osumania.ui.Widget wd : widgets) wd.enabled = pendingDelete == null;
        randomBtn.enabled &= selChart != null;
        practiceBtn.enabled &= selChart != null;
        float max = Math.max(0f, contentH - VIEW_H);
        scrollTarget = Math.max(0f, Math.min(max, scrollTarget));
        if (!dragBar) {
            scroll += (scrollTarget - scroll) * Math.min(1f, 14f * dt);
            if (Math.abs(scrollTarget - scroll) < 0.05f) scroll = scrollTarget;
        }
        for (SongRow r : rows) {
            float[] a = anim(r);
            float top = rowTop(r);
            if (top < LIST_BOT - 200f || top - r.h > LIST_TOP + 200f) {   // far off screen: no animation to show, just be in the right state
                a[0] = isSelected(r) ? 1f : 0f;
                a[1] = 0f;
                continue;
            }
            a[0] += ((isSelected(r) ? 1f : 0f) - a[0]) * Math.min(1f, 12f * dt);
            a[1] += ((hovered(r) ? 1f : 0f) - a[1]) * Math.min(1f, 14f * dt);
        }

        backdropDim = Math.max(0.35f, Settings.backgroundDim / 100f - 0.15f);
        if (selChart != shownBg) {
            bgTimer += dt;
            if (bgTimer >= 0.15f) applyBackdrop(selChart);
        } else {
            bgTimer = 0f;
        }
    }

    private void applyBackdrop(Chart c) {
        shownBg = c;
        bgTimer = 0f;
        if (c != null && game.menuMusic() != null) game.menuMusic().preview(c);
        String path = (c != null && c.background != null) ? c.background.path() : "";
        if (path.equals(shownBgPath) && !path.isEmpty()) return;
        shownBgPath = path;
        FileHandle bg = (Settings.showBackground && c != null) ? c.background : null;
        backdrop.set(bg);
    }

    // ---------------- drawing ----------------

    private boolean beginClip(Matrix4 transform) {
        clip.set(0, LIST_BOT, W, VIEW_H);
        ScissorStack.calculateScissors(camera, viewport.getScreenX(), viewport.getScreenY(),
                viewport.getScreenWidth(), viewport.getScreenHeight(), transform, clip, scissor);
        return ScissorStack.pushScissors(scissor);
    }

    private float leftSlide() {
        return -(1f - Draw.easeOutCubic(time / 0.45f)) * 70f;
    }

    /** Parallelogram: the left edge leans, so cards get the osu! slanted look. */
    private void slantRect(float x, float y, float w, float h, float slant) {
        shapes.triangle(x, y, x + w, y, x + w, y + h);
        shapes.triangle(x, y, x + w, y + h, x + slant, y + h);
    }

    private void shText(BitmapFont f, String s, float x, float midY, float w, int align, Color c) {
        Draw.text(batch, f, s, x + 1.5f, midY - 1.5f, w, align, SHADOW);
        Draw.text(batch, f, s, x, midY, w, align, c);
    }

    /** The key counts of a set (at most 5) with their label and pill width, built once per filter change. */
    private static int[] keysOf(SongSet s) {
        if (s.keys == null) {
            List<Integer> ks = new ArrayList<>();
            for (Chart c : s.view) if (!ks.contains(c.keys)) ks.add(c.keys);
            ks.sort(null);
            int n = Math.min(5, ks.size());
            s.keys = new int[n];
            s.keyText = new String[n];
            s.pillW = new float[n];
            for (int i = 0; i < n; i++) {
                s.keys[i] = ks.get(i);
                s.keyText[i] = s.keys[i] + "K";
                s.pillW[i] = Draw.textWidth(Fonts.small, s.keyText[i]) + 16f;
            }
        }
        return s.keys;
    }

    private DiffText diffText(Chart c) {
        DiffText d = diffTexts.get(c);
        if (d == null) {
            d = new DiffText();
            d.version = Draw.fit(Fonts.body, c.version, 340);
            d.mapped = "mapped by " + Draw.fit(Fonts.small, c.creator == null ? "" : c.creator, 150);
            d.mapX = Math.min(340f, Draw.textWidth(Fonts.body, c.version)) + 14f;
            d.stars = String.format(Locale.US, "%.2f", stars(c));
            d.info = c.keys + "K   " + String.format(Locale.US, "%.1f nps   %d notes", nps(c), c.notes.size());
            diffTexts.put(c, d);
        }
        return d;
    }

    private static String bpmShort(double lo, double hi) {
        long a = Math.round(lo), b = Math.round(hi);
        return a == b ? String.valueOf(a) : a + "-" + b;
    }

    private static String fmtLen(long ms) {
        long s = ms / 1000;
        return (s / 60) + ":" + String.format(Locale.US, "%02d", s % 60);
    }

    // ---- small helpers for the lazer look ----

    /** Star rating from a strain model (streams, chords, jacks and holds), see DifficultyRating. Not osu!'s numbers, but consistent. */
    private static final Map<Chart, Double> STARS = new java.util.concurrent.ConcurrentHashMap<>();

    private static double stars(Chart c) {
        return STARS.computeIfAbsent(c, com.osumania.chart.DifficultyRating::stars);
    }

    private static String ago(long when) {
        long sec = Math.max(0, (System.currentTimeMillis() - when) / 1000);
        if (sec < 60) return "now";
        if (sec < 3600) return (sec / 60) + "min";
        if (sec < 86400) return (sec / 3600) + "h";
        long d = sec / 86400;
        if (d < 30) return d + (d == 1 ? "day" : "dys");
        if (d < 365) return (d / 30) + ((d / 30) == 1 ? "mo" : "mos");
        return (d / 365) + "yr";
    }

    private String bestGradeOf(Chart c) {
        return bestGrade.computeIfAbsent(c, k -> {
            List<Leaderboard.Entry> l = Leaderboard.top(k, 1);
            return l.isEmpty() ? "" : l.get(0).grade;
        });
    }

    private void pillShape(float x, float y, float w, float h, Color c) {
        shapes.setColor(c);
        Draw.roundRect(shapes, x, y, w, h, h / 2f);
    }

    private void starShape(float cx, float cy, float r, Color c) {
        shapes.setColor(c);
        float[] px = new float[10], py = new float[10];
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5;
            float rr = (i % 2 == 0) ? r : r * 0.42f;
            px[i] = cx + (float) Math.cos(a) * rr;
            py[i] = cy + (float) Math.sin(a) * rr;
        }
        for (int i = 0; i < 10; i++) {
            int j = (i + 1) % 10;
            shapes.triangle(cx, cy, px[i], py[i], px[j], py[j]);
        }
    }

    private static String[][] infoChips(Chart c) {
        double[] br = c.bpmRange();
        return new String[][]{
                {"LENGTH", fmtLen(c.lengthMs())},
                {"BPM", bpmShort(br[0], br[1])},
                {"NOTES", String.valueOf(c.notes.size())},
                {"HOLDS", Math.round(c.holdRatio() * 100) + "%"}};
    }

    private static float chipW(String[] ch) {
        return Draw.textWidth(Fonts.small, ch[0]) + Draw.textWidth(Fonts.small, ch[1]) + 34f;
    }

    // Column widths fit each label ("Accuracy" and "HP Drain" are wider than the rest); the six columns end at x 540, left of the song list.
    private static final float[] STAT_W = {72, 76, 64, 72, 104, 104};
    private static final float STAT_PAD = 14;   // gap between one column's text/bar and the next column

    /** Left edge of stat column i, relative to the panel's lx. */
    private static float statX(int i) {
        float x = 24;
        for (int k = 0; k < i; k++) x += STAT_W[k];
        return x;
    }
    private static final String[] STAT_NAMES = {"Notes", "Holds", "Keys", "Speed", "Accuracy", "HP Drain"};

    private static String[] statValues(Chart c) {
        return new String[]{String.valueOf(c.notes.size()), Math.round(c.holdRatio() * 100) + "%", c.keys + "K",
                String.format(Locale.US, "%.1f", nps(c)), String.format(Locale.US, "%.1f", c.od), String.format(Locale.US, "%.1f", c.hp)};
    }

    private static float[] statRatios(Chart c) {
        return new float[]{Math.min(1f, c.notes.size() / 1500f), (float) c.holdRatio(), Math.min(1f, c.keys / 10f),
                (float) Math.min(1.0, nps(c) / 20.0), (float) Math.min(1.0, c.od / 10.0), (float) Math.min(1.0, c.hp / 10.0)};
    }

    private float lbRowY(int i) {
        return LB_TOP - i * (LB_ROW + LB_GAP) - LB_ROW;
    }

    private float lbShift(int i) {
        return 62f - 12f * i;   // the rows fan out like in lazer
    }

    private int totalCharts() {
        int n = 0;
        for (SongSet st : sets) n += st.view.size();
        return n;
    }

    @Override
    protected void drawShapesExtra() {
        float lx = leftSlide();

        // readability gradient behind the left column
        shapes.rect(0, FOOT_H, 660, H - FOOT_H, new Color(0f, 0f, 0f, 0.50f), new Color(0f, 0f, 0f, 0f),
                new Color(0f, 0f, 0f, 0f), new Color(0f, 0f, 0f, 0.50f));

        if (selChart != null) {
            Chart c = selChart;
            // info card
            Color d0 = new Color(0f, 0f, 0f, 0.84f), d1 = new Color(0f, 0f, 0f, 0f);
            shapes.rect(lx, INFO_BOT, 700, INFO_TOP - INFO_BOT, d0, d1, d1, d0);
            Draw.gradientBar(shapes, lx, INFO_BOT - 2, 680, 2, Draw.withAlpha(Theme.ACCENT2, 0.9f), Draw.withAlpha(Theme.ACCENT2, 0f));

            String kt = c.keys + "K MANIA";
            pillShape(24 + lx, 686, Draw.textWidth(Fonts.small, kt) + 24, 24, PILL_GREEN);

            float cx = 24 + lx;
            for (String[] ch : infoChips(c)) {
                float w = chipW(ch);
                pillShape(cx, 590, w, 28, new Color(0.03f, 0.03f, 0.06f, 0.88f));
                cx += w + 8;
            }

            // difficulty strip: estimated stars, difficulty name, mapper
            shapes.setColor(0f, 0f, 0f, 0.55f);
            Draw.roundRect(shapes, 16 + lx, 544, 592, 36, 10);
            pillShape(22 + lx, 548, 84, 28, Theme.diffColor(nps(c)));
            starShape(40 + lx, 562, 8f, DARK_TEXT);

            // stat bars
            float[] ratio = statRatios(c);
            for (int i = 0; i < 6; i++) {
                float bx = statX(i) + lx;
                float bw = STAT_W[i] - STAT_PAD;
                shapes.setColor(1f, 1f, 1f, 0.14f);
                shapes.rect(bx, 492, bw, 3);
                shapes.setColor(1f, 1f, 1f, 0.92f);
                shapes.rect(bx, 492, Math.max(2f, bw * ratio[i]), 3);
            }

            // tabs: Details | Records
            float tx = 24 + lx;
            float dw = Draw.textWidth(Fonts.body, "Details"), rw = Draw.textWidth(Fonts.body, "Records");
            shapes.setColor(Theme.ACCENT2);
            if (infoTab == 0) shapes.rect(tx, TAB_Y - 6, dw, 2.5f);
            else shapes.rect(tx + dw + 36, TAB_Y - 6, rw, 2.5f);

            // ranking source (a label: records here are always your local ones)
            shapes.setColor(0.03f, 0.025f, 0.07f, 0.92f);
            Draw.roundRect(shapes, 24 + lx, 393, 190, 34, 17);

            if (infoTab == 1) {
                for (int i = 0; i < Math.min(scores.size(), LB_ROWS); i++) {
                    float x = LB_X + lx + lbShift(i), y = lbRowY(i);
                    shapes.setColor(0f, 0f, 0f, 0.25f);
                    slantRect(x - 2, y - 3, LB_W, LB_ROW, 10);
                    shapes.setColor(0.17f, 0.17f, 0.21f, 0.90f);
                    slantRect(x, y, LB_W, LB_ROW, 10);
                    Color g = Theme.gradeColor(scores.get(i).grade);
                    shapes.setColor(g.r * 0.85f, g.g * 0.85f, g.b * 0.85f, 0.95f);
                    slantRect(x + LB_W - 76, y, 76, LB_ROW, 10);
                    shapes.setColor(AVATAR);
                    Draw.roundRect(shapes, x + 40, y + (LB_ROW - 38) / 2f, 38, 38, 9);
                    if (!scores.get(i).replay.isEmpty()) {   // a small play triangle: click the row to watch the replay
                        shapes.setColor(DARK_TEXT);
                        shapes.triangle(x + LB_W - 20, y + LB_ROW - 18, x + LB_W - 20, y + LB_ROW - 6, x + LB_W - 10, y + LB_ROW - 12);
                    }
                }
            } else {
                float gx = 24 + lx, gy = 84, gw = 560, gh = 104;   // rows end at y 223, the label sits at 204, the graph at 84-188
                shapes.setColor(0f, 0f, 0f, 0.55f);
                Draw.roundRect(shapes, gx, gy, gw, gh, 10);
                Color dc = Theme.diffColor(nps(c));
                int n = density.length;
                float bw = (gw - 16f) / Math.max(1, n);
                for (int i = 0; i < n; i++) {
                    float bh = Math.max(2f, density[i] * (gh - 14f));
                    shapes.setColor(dc.r, dc.g, dc.b, 0.35f + 0.6f * density[i]);
                    shapes.rect(gx + 8 + i * bw + 0.5f, gy + 7, Math.max(1f, bw - 1f), bh);
                }
            }
        }

        // search box and key filter strip
        boolean has = !search.isEmpty();
        shapes.setColor(has ? Theme.ACCENT : new Color(1f, 1f, 1f, 0.12f));
        Draw.roundRect(shapes, SEARCH_X - 1.5f, SEARCH_Y - 1.5f, SEARCH_W + 3f, SEARCH_H + 3f, 14f);
        shapes.setColor(0.03f, 0.025f, 0.07f, 0.95f);
        Draw.roundRect(shapes, SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H, 12f);
        Icons.draw(shapes, Icons.SEARCH, SEARCH_X + SEARCH_W - 34, SEARCH_Y + SEARCH_H / 2f, 22, Theme.TEXT);
        shapes.setColor(0f, 0f, 0f, 0.45f);
        Draw.roundRect(shapes, 656, 604, 596, 40, 12);

        // cards, clipped so they slide under the top controls and the bottom bar
        shapes.flush();
        boolean clipped = beginClip(shapes.getTransformMatrix());
        for (SongRow r : rows) {
            float top = rowTop(r);
            if (top < LIST_BOT || top - r.h > LIST_TOP) continue;
            float[] a = anim(r);
            float x = rowX(r, a[0], a[1]), y = top - r.h, w = W - x + 40f;
            boolean sel = a[0] > 0.5f;
            Color fill;
            if (r.chart == null) {
                fill = fillC.set(CARD).lerp(CARD_HOVER, a[1]).lerp(CARD_SEL, a[0]);
            } else {
                Color d = Theme.diffColor(nps(r.chart));
                fillC.set(d.r * 0.50f + 0.05f, d.g * 0.50f + 0.05f, d.b * 0.50f + 0.08f, 0.94f);
                litC.set(d.r * 0.75f + 0.1f, d.g * 0.75f + 0.1f, d.b * 0.75f + 0.1f, 0.96f);
                fill = fillC.lerp(litC, a[1] * 0.6f).lerp(DIFF_SEL, a[0]);
            }
            shapes.setColor(0f, 0f, 0f, 0.28f);
            slantRect(x - 2, y - 4, w, r.h, SLANT);
            shapes.setColor(fill);
            slantRect(x, y, w, r.h, SLANT);
            if (r.chart == null) {
                // key mode pills and one coloured dot per difficulty, like the ranked pill in lazer
                float px = x + 26;
                keysOf(r.set);
                if (r.set.fresh) {
                    pillShape(px, top - 72, NEW_W, 20, NEW_PILL);
                    px += NEW_W + 6f;
                }
                for (int i = 0; i < r.set.pillW.length; i++) {
                    float pw = r.set.pillW[i];
                    pillShape(px, top - 72, pw, 20, PILL_GREEN);
                    px += pw + 6f;
                }
                int dots = Math.min(8, r.set.view.size());
                for (int i = 0; i < dots; i++) {
                    Color dc = Theme.diffColor(nps(r.set.view.get(i)));
                    shapes.setColor(dc.r, dc.g, dc.b, 1f);
                    shapes.circle(px + 8 + i * 13, top - 62, 4.5f, 12);
                }
            } else {
                Chart c = r.chart;
                String grade = bestGradeOf(c);
                float bx = x + 24;
                if (!grade.isEmpty()) {
                    Color g = Theme.gradeColor(grade);
                    shapes.setColor(g.r, g.g, g.b, 1f);
                    Draw.roundRect(shapes, bx, y + 7, 28, 26, 7);
                    bx += 36;
                }
                Color dc = Theme.diffColor(nps(c));
                pillC.set(dc.r * 0.35f + 0.05f, dc.g * 0.35f + 0.05f, dc.b * 0.35f + 0.08f, 1f);
                if (sel) pillC.set(dc.r * 0.55f, dc.g * 0.55f, dc.b * 0.55f, 1f);
                pillShape(bx, y + 8, 76, 24, pillC);
                starShape(bx + 14, y + 20, 7f, sel ? Color.WHITE : STAR_YELLOW);
                // difficulty dots (notes per second), after the star pill
                int lit = Math.min(10, (int) Math.round(nps(c) / 1.7));
                for (int i = 0; i < 10; i++) {
                    float al = i < lit ? 1f : 0.28f;
                    if (sel) shapes.setColor(0.08f, 0.08f, 0.11f, al);
                    else shapes.setColor(1f, 1f, 1f, al);
                    shapes.circle(bx + 76 + 16 + i * 11, y + 20, 3.4f, 12);
                }
            }
        }
        shapes.flush();
        if (clipped) ScissorStack.popScissors();

        // scrollbar
        if (contentH > VIEW_H) {
            shapes.setColor(1f, 1f, 1f, 0.06f);
            Draw.roundRect(shapes, BAR_X, LIST_BOT, 5, VIEW_H, 2);
            float thumbH = Math.max(36f, VIEW_H * VIEW_H / contentH);
            float t = scroll / (contentH - VIEW_H);
            shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, dragBar ? 1f : 0.7f);
            Draw.roundRect(shapes, BAR_X, LIST_TOP - thumbH - t * (VIEW_H - thumbH), 5, thumbH, 2);
        }

        // bottom bar, then the round Play button on top of it
        shapes.setColor(0f, 0f, 0f, 0.20f);
        shapes.rect(0, 64, W, 6);
        shapes.setColor(0.03f, 0.025f, 0.06f, 0.94f);
        shapes.rect(0, 0, W, 64);
        Draw.gradientBar(shapes, 0, 62, W, 2, Theme.ACCENT, Draw.withAlpha(Theme.ACCENT, 0f));
        float playA = selChart != null ? 1f : 0.3f;
        float hov = selChart != null && overPlay(mouse.x, mouse.y) ? 1f : 0f;
        float r = PLAY_R + hov * 4f;
        shapes.setColor(1f, 1f, 1f, 0.16f);
        shapes.circle(PLAY_X, PLAY_Y, r + 8f, 72);
        shapes.setColor(Theme.ACCENT_DARK.r, Theme.ACCENT_DARK.g, Theme.ACCENT_DARK.b, playA);
        shapes.circle(PLAY_X, PLAY_Y, r, 72);
        shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, playA);
        shapes.circle(PLAY_X, PLAY_Y, r - 10f, 72);
    }

    /** The song's picture on the right of a card, fading in from the left. */
    private void drawArt(Texture t, float x, float y, float h, float rightAlpha, float shade) {
        float ax = x + (W - x) * 0.40f, right = W + 40f;
        float rw = right - ax;
        if (rw < 8f) return;
        float u0 = 0f, u1 = 1f, v0 = 0f, v1 = 1f;
        float reg = rw / h;
        if (reg > CardArt.ASPECT) {
            float f = CardArt.ASPECT / reg;
            v0 = 0.5f - f / 2f;
            v1 = 0.5f + f / 2f;
        } else {
            float f = reg / CardArt.ASPECT;
            u0 = 0.5f - f / 2f;
            u1 = 0.5f + f / 2f;
        }
        float cl = Color.toFloatBits(shade, shade, shade, 0f), cr = Color.toFloatBits(shade, shade, shade, rightAlpha);
        float[] v = artVerts;
        v[0] = ax;      v[1] = y;     v[2] = cl; v[3] = u0; v[4] = v1;
        v[5] = ax;      v[6] = y + h; v[7] = cl; v[8] = u0; v[9] = v0;
        v[10] = ax + rw; v[11] = y + h; v[12] = cr; v[13] = u1; v[14] = v0;
        v[15] = ax + rw; v[16] = y;     v[17] = cr; v[18] = u1; v[19] = v1;
        batch.draw(t, v, 0, 20);
    }

    @Override
    protected void drawExtra() {
        float lx = leftSlide();

        if (selChart == null) {
            String msg = loading ? "Loading songs..." : all.isEmpty() ? "No songs yet" : "Nothing matches";
            Draw.text(batch, Fonts.heading, msg, 0, 320, 640, Align.center, Theme.TEXT);
            if (!loading) Draw.textWrapped(batch, Fonts.small, all.isEmpty()
                            ? "Drop .osz files onto the window, or press Import."
                            : "Try a different search or filter.",
                    120, 280, 400, Theme.TEXT_DIM);
        } else {
            drawInfoText(lx);
        }

        // search box text
        float stx = SEARCH_X + 22;
        if (search.isEmpty()) {
            Draw.text(batch, Fonts.body, "Search...", stx, SEARCH_Y + 38, 420, Align.left, Theme.TEXT_DIM);
        } else {
            String t = search + ((System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
            while (t.length() > 1 && Draw.textWidth(Fonts.body, t) > 500) t = t.substring(1);
            Draw.text(batch, Fonts.body, t, stx, SEARCH_Y + 38, 520, Align.left, Theme.TEXT);
        }
        Draw.text(batch, Fonts.small, String.format(Locale.US, "%,d matches", totalCharts()), stx, SEARCH_Y + 16, 300, Align.left, Theme.ACCENT_LIGHT);
        Draw.text(batch, Fonts.small, "KEYS", 672, 624, 56, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, sets.size() + (sets.size() == 1 ? " set" : " sets"), 1000, 624, 238, Align.right, Theme.TEXT_DIM);

        // card pictures and text
        batch.flush();
        boolean clipped = beginClip(batch.getTransformMatrix());
        for (SongRow r : rows) {
            if (r.chart != null || r.set.art == null) continue;
            float top = rowTop(r);
            if (top < LIST_BOT - 360f || top - r.h > LIST_TOP + 360f) continue;
            if (top < LIST_BOT || top - r.h > LIST_TOP) {   // just off screen: start loading its picture so it is ready when it scrolls in
                art.get(r.set.art);
                continue;
            }
            Texture tex = art.get(r.set.art);
            if (tex == null) continue;
            float[] a = anim(r);
            float x = rowX(r, a[0], a[1]);
            drawArt(tex, x, top - r.h, r.h, 0.55f + 0.40f * a[0], 0.85f + 0.15f * a[0]);
        }
        for (SongRow r : rows) {
            float top = rowTop(r);
            if (top < LIST_BOT || top - r.h > LIST_TOP) continue;
            float[] a = anim(r);
            float x = rowX(r, a[0], a[1]), y = top - r.h;
            boolean sel = a[0] > 0.5f;
            if (r.chart == null) {
                SongSet st = r.set;
                String artist = st.artist.isEmpty() ? "Unknown artist" : st.artist;
                if (st.titleFit == null) {
                    st.titleFit = Draw.fit(Fonts.body, st.title, 500);
                    st.artistFit = Draw.fit(Fonts.small, artist, 500);
                }
                if (sel) {
                    Draw.text(batch, Fonts.body, st.titleFit, x + 26, top - 20, 520, Align.left, DARK_TEXT);
                    Draw.text(batch, Fonts.small, st.artistFit, x + 26, top - 42, 520, Align.left, ARTIST_SEL);
                } else {
                    shText(Fonts.body, st.titleFit, x + 26, top - 20, 520, Align.left, Theme.TEXT);
                    shText(Fonts.small, st.artistFit, x + 26, top - 42, 520, Align.left, Theme.TEXT_DIM);
                }
                float px = x + 26;
                keysOf(st);
                if (st.fresh) {
                    Draw.text(batch, Fonts.small, "NEW", px, top - 62, NEW_W, Align.center, DARK_TEXT);
                    px += NEW_W + 6f;
                }
                for (int i = 0; i < st.keys.length; i++) {
                    Draw.text(batch, Fonts.small, st.keyText[i], px, top - 62, st.pillW[i], Align.center, DARK_TEXT);
                    px += st.pillW[i] + 6f;
                }
            } else {
                Chart c = r.chart;
                Color tc = sel ? DARK_TEXT : Theme.TEXT;
                Color dim = sel ? DIM_SEL : DIM_NORMAL;
                DiffText dt = diffText(c);
                Draw.text(batch, Fonts.body, dt.version, x + 24, top - 22, 360, Align.left, tc);
                Draw.text(batch, Fonts.small, dt.mapped, x + 24 + dt.mapX, top - 22, 220, Align.left, dim);
                String grade = bestGradeOf(c);
                float bx = x + 24;
                if (!grade.isEmpty()) {
                    Draw.text(batch, Fonts.small, grade, bx, y + 20, 28, Align.center, DARK_TEXT);
                    bx += 36;
                }
                Draw.text(batch, Fonts.small, dt.stars, bx + 26, y + 20, 48, Align.left, Theme.TEXT);
                Draw.text(batch, Fonts.small, dt.info, W - 330, y + 20, 270, Align.right, dim);
            }
        }

        batch.flush();
        if (clipped) ScissorStack.popScissors();

        // the hint sits between the Practice button (ends ~826) and the PLAY circle (starts ~1100)
        Draw.text(batch, Fonts.small, "Enter to play", 842, 42, 240, Align.center, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, "Right click for more", 842, 22, 240, Align.center, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.heading, "PLAY", PLAY_X - 80, 62, 160, Align.center, Theme.TEXT);

        if (menuOpen) drawMenu();
        if (pendingDelete != null) drawDeleteBox();
    }

    private void drawInfoText(float lx) {
        Chart c = selChart;
        String artist = (c.artist == null || c.artist.isEmpty()) ? "Unknown artist" : c.artist;
        String kt = c.keys + "K MANIA";
        float kw = Draw.textWidth(Fonts.small, kt) + 24;
        Draw.text(batch, Fonts.small, kt, 24 + lx, 698, kw, Align.center, DARK_TEXT);
        shText(Fonts.heading, Draw.fit(Fonts.heading, c.title, 610), 24 + lx, 660, 630, Align.left, Theme.TEXT);
        shText(Fonts.body, Draw.fit(Fonts.body, artist, 610), 24 + lx, 630, 630, Align.left, Theme.TEXT);

        float cx = 24 + lx;
        for (String[] ch : infoChips(c)) {
            float lw = Draw.textWidth(Fonts.small, ch[0]);
            Draw.text(batch, Fonts.small, ch[0], cx + 12, 604, lw + 4, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.small, ch[1], cx + 12 + lw + 8, 604, 120, Align.left, Theme.TEXT);
            cx += chipW(ch) + 8;
        }

        // difficulty strip
        Draw.text(batch, Fonts.small, String.format(Locale.US, "%.2f", stars(c)), 54 + lx, 562, 48, Align.left, DARK_TEXT);
        Color dc = Theme.diffColor(nps(c));
        Color nameC = new Color(dc.r * 0.5f + 0.5f, dc.g * 0.5f + 0.5f, dc.b * 0.5f + 0.5f, 1f);
        String ver = Draw.fit(Fonts.small, c.version, 220);
        Draw.text(batch, Fonts.small, ver, 118 + lx, 562, 230, Align.left, nameC);
        Draw.text(batch, Fonts.small, "mapped by " + Draw.fit(Fonts.small, c.creator == null ? "" : c.creator, 220),
                118 + lx + Draw.textWidth(Fonts.small, ver) + 12, 562, 300, Align.left, Theme.TEXT_DIM);

        // stats
        String[] vals = statValues(c);
        for (int i = 0; i < 6; i++) {
            float bx = statX(i) + lx;
            Draw.text(batch, Fonts.small, STAT_NAMES[i], bx, 526, STAT_W[i], Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.small, vals[i], bx, 507, STAT_W[i], Align.left, Theme.TEXT);
        }

        // tabs
        float tx = 24 + lx;
        float dw = Draw.textWidth(Fonts.body, "Details");
        Draw.text(batch, Fonts.body, "Details", tx, TAB_Y + 16, dw + 4, Align.left, infoTab == 0 ? Theme.TEXT : Theme.TEXT_DIM);
        Draw.text(batch, Fonts.body, "Records", tx + dw + 36, TAB_Y + 16, 120, Align.left, infoTab == 1 ? Theme.TEXT : Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, "Ranking   Local", 24 + lx + 18, 410, 170, Align.left, Theme.TEXT);

        if (infoTab == 1) {
            if (scores.isEmpty()) {
                shText(Fonts.body, "No records yet", LB_X + lx, LB_TOP - 70, 560, Align.center, Theme.TEXT);
                shText(Fonts.small, "Play this chart to set your first one.", LB_X + lx, LB_TOP - 102, 560, Align.center, Theme.TEXT_DIM);
            }
            for (int i = 0; i < Math.min(scores.size(), LB_ROWS); i++) {
                Leaderboard.Entry e = scores.get(i);
                float x = LB_X + lx + lbShift(i), y = lbRowY(i), my = y + LB_ROW / 2f;
                Draw.text(batch, Fonts.small, "#" + (i + 1), x + 12, my, 28, Align.left, Theme.TEXT_DIM);
                Draw.text(batch, Fonts.body, USER.isEmpty() ? "P" : USER.substring(0, 1).toUpperCase(Locale.ROOT), x + 40, my, 38, Align.center, DARK_TEXT);
                Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, USER, 108), x + 90, y + 34, 112, Align.left, Theme.TEXT);
                Draw.text(batch, Fonts.small, ago(e.when), x + 90, y + 14, 112, Align.left, Theme.TEXT_DIM);
                Draw.text(batch, Fonts.small, "COMBO", x + 200, y + 36, 84, Align.left, Theme.TEXT_DIM);
                Draw.text(batch, Fonts.small, e.maxCombo + "x", x + 200, y + 15, 84, Align.left, Theme.TEXT);
                Draw.text(batch, Fonts.small, "ACC", x + 270, y + 36, 80, Align.left, Theme.TEXT_DIM);
                Draw.text(batch, Fonts.small, String.format(Locale.US, "%.2f%%", e.accuracy), x + 270, y + 15, 80, Align.left, Theme.TEXT);
                Draw.text(batch, Fonts.body, String.valueOf(e.score), x + 340, my, 112, Align.right, Theme.TEXT);   // ends at x+452, the grade badge starts at x+464
                Draw.text(batch, Fonts.heading, e.grade, x + LB_W - 70, my, 70, Align.center, DARK_TEXT);
            }
        } else {
            int svPoints = 0;
            for (TimingPoint p : c.timing) if (p.isSv()) svPoints++;
            double[] br = c.bpmRange();
            String[][] lines = {
                    {"Mapper", c.creator == null ? "-" : c.creator},
                    {"Folder", c.source != null ? c.source.parent().name() : "built-in"},
                    {"BPM", bpmShort(br[0], br[1])},
                    {"Length", fmtLen(c.lengthMs())},
                    {"Scroll points", String.valueOf(svPoints)},
                    {"Difficulty", "est. " + String.format(Locale.US, "%.2f", stars(c)) + " stars"}};
            for (int i = 0; i < lines.length; i++) {
                float y = 366 - i * 26;
                Draw.text(batch, Fonts.small, lines[i][0], 24 + lx, y, 150, Align.left, Theme.TEXT_DIM);
                Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, lines[i][1], 400), 180 + lx, y, 410, Align.left, Theme.TEXT);
            }
            Draw.text(batch, Fonts.small, "NOTE DENSITY", 24 + lx, 204, 200, Align.left, Theme.TEXT_DIM);
        }
    }

    // ---------------- right-click menu ----------------

    private void openMenu(float mx, float my) {
        menuLabels.clear();
        menuActions.clear();
        menuLabels.add("Play");
        menuActions.add(this::startSelected);
        if (selChart != null && selChart.source != null) {
            menuLabels.add("Edit in editor");
            menuActions.add(() -> {
                lastChartId = selChart.id();
                game.switchTo(new EditorScreen(game, selChart));
            });
        }
        if (!scores.isEmpty()) {
            menuLabels.add("Delete local scores");
            menuActions.add(() -> {
                Leaderboard.clear(selChart);
                bestGrade.clear();
                onSelectionChanged();
                Toast.show("Local scores deleted");
            });
        }
        if (selSet != null && selChart != null && selChart.source != null) {
            menuLabels.add("Delete song...");
            menuActions.add(() -> pendingDelete = selSet);
        }
        float mh = menuLabels.size() * MENU_ITEM + 12;
        menuX = Math.max(8, Math.min(mx, W - MENU_W - 8));
        menuY = Math.max(8, Math.min(my - mh, H - mh - 8));
        menuOpen = true;
    }

    private float menuHeight() {
        return menuLabels.size() * MENU_ITEM + 12;
    }

    private int menuItemAt(float mx, float my) {
        float mh = menuHeight();
        if (mx < menuX || mx > menuX + MENU_W || my < menuY || my > menuY + mh) return -1;
        int i = (int) ((menuY + mh - 6 - my) / MENU_ITEM);
        return i >= 0 && i < menuLabels.size() ? i : -1;
    }

    private void drawMenu() {
        float mh = menuHeight();
        int hover = menuItemAt(mouse.x, mouse.y);
        batch.end();   // the menu needs shapes on top of everything the batch drew
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        Draw.panel(shapes, menuX, menuY, MENU_W, mh, 12, new Color(0.06f, 0.055f, 0.10f, 0.98f));
        if (hover >= 0) {
            float iy = menuY + mh - 6 - (hover + 1) * MENU_ITEM;
            shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0.30f);
            Draw.roundRect(shapes, menuX + 6, iy + 1, MENU_W - 12, MENU_ITEM - 2, 8);
        }
        shapes.end();
        batch.begin();
        for (int i = 0; i < menuLabels.size(); i++) {
            float iy = menuY + mh - 6 - (i + 1) * MENU_ITEM;
            Draw.text(batch, Fonts.small, menuLabels.get(i), menuX + 22, iy + MENU_ITEM / 2f, MENU_W - 30, Align.left,
                    i == hover ? Theme.TEXT : new Color(0.85f, 0.85f, 0.92f, 1f));
        }
    }

    // ---------------- deleting a song ----------------

    private void drawDeleteBox() {
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0f, 0f, 0f, 0.70f);
        shapes.rect(0, 0, W, H);
        Draw.panel(shapes, 390, 260, 500, 210, 18, new Color(0.08f, 0.07f, 0.13f, 1f));
        shapes.setColor(1f, 1f, 1f, 0.12f);
        Draw.roundRect(shapes, 420, 285, 210, 48, 20);
        shapes.setColor(Theme.ACCENT);
        Draw.roundRect(shapes, 650, 285, 210, 48, 20);
        shapes.end();
        batch.begin();
        Draw.text(batch, Fonts.heading, "Delete this song?", 390, 435, 500, Align.center, Theme.TEXT);
        Draw.text(batch, Fonts.body, Draw.fit(Fonts.body, pendingDelete.title, 460), 390, 394, 500, Align.center, Theme.TEXT);
        Draw.text(batch, Fonts.small, "Its files are removed for good. This cannot be undone.", 390, 362, 500, Align.center, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.body, "Cancel", 420, 309, 210, Align.center, Theme.TEXT);
        Draw.text(batch, Fonts.body, "Delete", 650, 309, 210, Align.center, Theme.TEXT);
    }

    /** Permanently removes the song's folder. There is no undo. */
    private void deleteSong(SongSet s) {
        try {
            java.io.File dir = s.charts.get(0).source.parent().file().getCanonicalFile();
            // only ever a folder that sits directly inside songs/
            if (!Gdx.files.local("songs").file().getCanonicalFile().equals(dir.getParentFile())) {
                Toast.show("This song is not inside the songs folder");
                return;
            }
            int i = sets.indexOf(s);
            SongSet next = sets.size() < 2 ? null : sets.get(i + 1 < sets.size() ? i + 1 : i - 1);
            String keep = next == null ? "" : next.view.get(0).id();

            if (game.menuMusic() != null) game.menuMusic().release();
            try {
                deleteTree(dir.toPath());
            } finally {
                if (game.menuMusic() != null) game.menuMusic().reload();
            }
            selSet = null;
            selChart = null;
            all.remove(s);
            sets.remove(s);
            rows.clear();
            onSelectionChanged();
            reload(keep);
            Toast.show("Song deleted");
        } catch (java.io.IOException e) {
            Gdx.app.error("SongSelect", "Could not delete the song", e);
            Toast.show("Could not delete every file. One may be in use.");
            reload("");
        }
    }

    /** Deletes a folder and all that is in it. Links are removed, never followed. */
    private static void deleteTree(java.nio.file.Path root) throws java.io.IOException {
        java.nio.file.Files.walkFileTree(root, new java.nio.file.SimpleFileVisitor<java.nio.file.Path>() {
            @Override
            public java.nio.file.FileVisitResult visitFile(java.nio.file.Path f, java.nio.file.attribute.BasicFileAttributes a)
                    throws java.io.IOException {
                java.nio.file.Files.delete(f);
                return java.nio.file.FileVisitResult.CONTINUE;
            }

            @Override
            public java.nio.file.FileVisitResult postVisitDirectory(java.nio.file.Path d, java.io.IOException e)
                    throws java.io.IOException {
                if (e != null) throw e;
                java.nio.file.Files.delete(d);
                return java.nio.file.FileVisitResult.CONTINUE;
            }
        });
    }

    // ---------------- input ----------------

    private void dragBarTo(float my) {
        float max = contentH - VIEW_H;
        if (max <= 0f) return;
        float thumbH = Math.max(36f, VIEW_H * VIEW_H / contentH);
        float t = (LIST_TOP - my - thumbH / 2f) / (VIEW_H - thumbH);
        scrollTarget = scroll = Math.max(0f, Math.min(1f, t)) * max;
    }

    @Override
    protected boolean onTouch(float mx, float my) {
        if (pendingDelete != null) {
            if (my >= 285 && my <= 333) {
                if (mx >= 420 && mx <= 630) pendingDelete = null;
                else if (mx >= 650 && mx <= 860) {
                    SongSet s = pendingDelete;
                    pendingDelete = null;
                    deleteSong(s);
                }
            }
            return true;
        }
        if (menuOpen) {
            int i = menuItemAt(mx, my);
            menuOpen = false;
            if (i >= 0) menuActions.get(i).run();
            return true;
        }
        if (selChart != null && mx < 640 && my >= TAB_Y && my <= TAB_Y + 32) {
            float dw = Draw.textWidth(Fonts.body, "Details");
            if (mx >= 24 && mx <= 24 + dw) { infoTab = 0; return true; }
            if (mx >= 24 + dw + 36 && mx <= 24 + dw + 36 + 100) { infoTab = 1; return true; }
        }
        if (selChart != null && infoTab == 1) {
            float lx = leftSlide();
            for (int i = 0; i < Math.min(scores.size(), LB_ROWS); i++) {
                float x = LB_X + lx + lbShift(i), y = lbRowY(i);
                if (mx >= x && mx <= x + LB_W && my >= y && my <= y + LB_ROW) {
                    watchReplay(scores.get(i));
                    return true;
                }
            }
        }
        if (overPlay(mx, my)) {
            startSelected();
            return true;
        }
        if (contentH > VIEW_H && mx >= BAR_X - 10 && my >= LIST_BOT && my <= LIST_TOP) {
            dragBar = true;
            dragBarTo(my);
            return true;
        }
        if (my < LIST_BOT || my > LIST_TOP) return false;
        for (SongRow r : rows) {
            float top = rowTop(r);
            if (my > top || my < top - r.h) continue;
            float[] a = anim(r);
            if (mx < rowX(r, a[0], a[1])) continue;
            if (r.chart == null) {
                if (r.set == selSet) startSelected();
                else selectSet(r.set);
            } else {
                if (r.chart == selChart) startSelected();
                else selectChart(r.chart);
            }
            return true;
        }
        return false;
    }

    private SongRow rowAt(float mx, float my) {
        if (my < LIST_BOT || my > LIST_TOP) return null;
        for (SongRow r : rows) {
            float top = rowTop(r);
            if (my > top || my < top - r.h) continue;
            float[] a = anim(r);
            if (mx < rowX(r, a[0], a[1])) continue;
            return r;
        }
        return null;
    }

    @Override
    protected boolean onRightClick(float mx, float my) {
        if (pendingDelete != null) return true;
        if (menuOpen) {
            menuOpen = false;
            return true;
        }
        SongRow r = rowAt(mx, my);
        if (r == null) return false;
        if (r.chart != null) selectChart(r.chart);
        else selectSet(r.set);
        openMenu(mx, my);
        return true;
    }

    @Override
    protected void onDrag(float mx, float my) {
        if (dragBar) dragBarTo(my);
    }

    @Override
    protected void onRelease(float mx, float my) {
        dragBar = false;
    }

    @Override
    protected void onScroll(float amount) {
        if (pendingDelete != null) return;
        menuOpen = false;
        scrollTarget += amount * 90f;
    }

    @Override
    protected void onTyped(char c) {
        if (pendingDelete != null) return;
        if (c >= 32 && c < 127 && search.length() < 40) {
            search += c;
            applySearch();
        }
    }

    @Override
    protected boolean onKey(int keycode) {
        if (pendingDelete != null) {
            if (keycode == Input.Keys.ESCAPE) pendingDelete = null;
            return true;
        }
        switch (keycode) {
            case Input.Keys.FORWARD_DEL:
                if (selSet != null && selChart != null && selChart.source != null) {
                    menuOpen = false;
                    pendingDelete = selSet;
                }
                return true;
            case Input.Keys.BACKSPACE:
                if (!search.isEmpty()) {
                    search = search.substring(0, search.length() - 1);
                    applySearch();
                }
                return true;
            case Input.Keys.TAB:
                infoTab = 1 - infoTab;
                return true;
            case Input.Keys.ESCAPE:
                if (menuOpen) {
                    menuOpen = false;
                    return true;
                }
                if (!search.isEmpty()) {
                    search = "";
                    applySearch();
                    return true;
                }
                return false;
            case Input.Keys.UP: moveSet(-1); return true;
            case Input.Keys.DOWN: moveSet(1); return true;
            case Input.Keys.LEFT: moveChart(-1); return true;
            case Input.Keys.RIGHT: moveChart(1); return true;
            case Input.Keys.PAGE_UP: moveSet(-5); return true;
            case Input.Keys.PAGE_DOWN: moveSet(5); return true;
            case Input.Keys.HOME: if (!sets.isEmpty()) selectSet(sets.get(0)); return true;
            case Input.Keys.END: if (!sets.isEmpty()) selectSet(sets.get(sets.size() - 1)); return true;
            case Input.Keys.F1: openMods(); return true;
            case Input.Keys.F2: pickRandom(); return true;
            case Input.Keys.F3: startPractice(); return true;
            case Input.Keys.F4: jumpToNew(); return true;
            case Input.Keys.ENTER: startSelected(); return true;
            default: return false;
        }
    }

    /** Click on a record: watch its replay. */
    private void watchReplay(Leaderboard.Entry e) {
        if (selChart == null) return;
        if (e.replay.isEmpty()) {
            Toast.show("This score has no replay");
            return;
        }
        Replay r = Leaderboard.loadReplay(e);
        if (r == null) {
            Toast.show("The replay file is missing or damaged");
            return;
        }
        lastChartId = selChart.id();
        game.showScreen(new PlayScreen(game, selChart, r, this));
    }

    private void openMods() {
        game.showScreen(new ModsScreen(game, this));
    }

    @Override
    public void show() {
        super.show();
        modsBtn.badge = Mods.any() ? String.valueOf(Mods.count()) : null;
        modsPill.label = Mods.any() ? "Selected mods (" + Mods.count() + ")" : "Selected mods";
    }

    @Override
    public void dispose() {
        loadGen++;   // a song list still loading is thrown away
        art.dispose();
        super.dispose();
    }

    @Override
    protected void onBack() {
        game.switchTo(new MainMenuScreen(game));
    }
}
