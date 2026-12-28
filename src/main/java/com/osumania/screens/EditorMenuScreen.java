package com.osumania.screens;

import java.io.File;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Align;
import com.osumania.chart.Chart;
import com.osumania.chart.ChartLibrary;
import com.osumania.chart.OsuChartWriter;
import com.osumania.chart.TimingPoint;
import com.osumania.core.FileChooser;
import com.osumania.core.OsuManiaGame;
import com.osumania.ui.Button;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Icons;
import com.osumania.ui.Theme;
import com.osumania.ui.Toast;

/** Pick audio to make a new chart, or pick an existing chart to edit. */
public class EditorMenuScreen extends MenuScreen implements Refreshable {
    // layout (1280x720): two cards side by side under the header, footer bar below
    private static final float CARD_Y = 88, CARD_H = 548, CARD_W = 604, L_CARD_X = 24, R_CARD_X = 652;
    private static final float ROW_H = 58, ROW_PITCH = 66;
    private static final int R_ROWS = 6;
    // the drop zone on the left card: a dashed rectangle under the header and the key count chips
    private static final float ZONE_X = L_CARD_X + 28, ZONE_Y = CARD_Y + 28, ZONE_W = CARD_W - 56,
            ZONE_H = (CARD_Y + CARD_H - 82 - 14 - 38 - 22) - (CARD_Y + 28);
    private static final float R_ROW_TOP = CARD_Y + CARD_H - 82 - 14;

    private List<Chart> charts = ChartLibrary.load();
    private int scrollR = 0, keys = 4;
    private final List<Button> chips = new ArrayList<>();
    private final Map<Chart, Double> nps = new IdentityHashMap<>();

    public EditorMenuScreen(OsuManiaGame game) {
        super(game);
        title = "Chart Editor";
        subtitle = "Make a new chart or open one of yours";
        showBottomBar = true;

        // key count chips
        float cx = L_CARD_X + 28 + 118, cy = CARD_Y + CARD_H - 82 - 14 - 38;
        for (int k = 4; k <= 7; k++) {
            final int kk = k;
            Button b = addButton(k + "K", cx + (k - 4) * 78, cy, 70, 38, Button.Style.TAB, () -> setKeys(kk));
            b.small = true;
            chips.add(b);
        }
        setKeys(4);

        addButton("Back", 24, 14, 124, 44, Button.Style.SECONDARY, this::onBack);
        addButton("Import .osz", 160, 14, 176, 44, Button.Style.SECONDARY, () -> FileChooser.pickOsz(game));
    }

    private void setKeys(int k) {
        keys = k;
        for (int i = 0; i < chips.size(); i++) chips.get(i).selected = (i + 4 == k);
    }

    @Override
    public void refresh() {
        charts = ChartLibrary.load();
        scrollR = 0;
    }

    public static boolean isAudioFile(File f) {
        String n = f.getName().toLowerCase(Locale.ROOT);
        return f.isFile() && (n.endsWith(".mp3") || n.endsWith(".ogg") || n.endsWith(".wav"));
    }

    /** Start a new chart from a song anywhere on the computer (file dialog or drag and drop). */
    public void importAudio(File f) {
        if (f == null || !isAudioFile(f)) {
            Toast.show("Pick an .mp3, .ogg or .wav file");
            return;
        }
        createChart(Gdx.files.absolute(f.getAbsolutePath()));
    }

    private static String canon(FileHandle f) {
        try {
            return f.file().getCanonicalPath();
        } catch (java.io.IOException e) {
            return f.file().getAbsolutePath();
        }
    }

    private float rightY(int i) { return R_ROW_TOP - ROW_H - i * ROW_PITCH; }

    private boolean hit(float mx, float my, float x, float y, float w) {
        return mx >= x && mx <= x + w && my >= y && my <= y + ROW_H;
    }

    private double nps(Chart c) {
        return nps.computeIfAbsent(c, Chart::nps);
    }

    private boolean inZone(float mx, float my) {
        return mx >= ZONE_X && mx <= ZONE_X + ZONE_W && my >= ZONE_Y && my <= ZONE_Y + ZONE_H;
    }

    /** The big dashed rectangle: a faint fill, a dashed outline, and the waveform icon. Lights up under the mouse. */
    private void drawDropZone() {
        boolean hover = inZone(mouse.x, mouse.y);
        shapes.setColor(1f, 1f, 1f, hover ? 0.06f : 0.025f);
        Draw.roundRect(shapes, ZONE_X, ZONE_Y, ZONE_W, ZONE_H, 16);
        if (hover) shapes.setColor(Theme.ACCENT_LIGHT.r, Theme.ACCENT_LIGHT.g, Theme.ACCENT_LIGHT.b, 0.95f);
        else shapes.setColor(1f, 1f, 1f, 0.32f);
        float t = 2f, dash = 16f, gap = 11f;
        dashedLine(ZONE_X, ZONE_Y, ZONE_X + ZONE_W, ZONE_Y, t, dash, gap);
        dashedLine(ZONE_X + ZONE_W, ZONE_Y, ZONE_X + ZONE_W, ZONE_Y + ZONE_H, t, dash, gap);
        dashedLine(ZONE_X + ZONE_W, ZONE_Y + ZONE_H, ZONE_X, ZONE_Y + ZONE_H, t, dash, gap);
        dashedLine(ZONE_X, ZONE_Y + ZONE_H, ZONE_X, ZONE_Y, t, dash, gap);
        Icons.draw(shapes, Icons.EDITOR, ZONE_X + ZONE_W / 2f, ZONE_Y + ZONE_H / 2f + 40, 56,
                hover ? Theme.ACCENT_LIGHT : Theme.TEXT_DIM);
    }

    /** A dashed straight line made of short filled segments (the colour is set by the caller). */
    private void dashedLine(float x1, float y1, float x2, float y2, float thick, float dash, float gap) {
        float len = (float) Math.hypot(x2 - x1, y2 - y1);
        float ux = (x2 - x1) / len, uy = (y2 - y1) / len;
        // spread the dashes evenly so every side starts and ends with a dash
        int n = Math.max(1, Math.round((len + gap) / (dash + gap)));
        float d = (len - (n - 1) * gap) / n;
        for (int i = 0; i < n; i++) {
            float a = i * (d + gap), b = a + d;
            shapes.rectLine(x1 + ux * a, y1 + uy * a, x1 + ux * b, y1 + uy * b, thick);
        }
    }

    @Override
    protected void drawShapesExtra() {
        Draw.panel(shapes, L_CARD_X, CARD_Y, CARD_W, CARD_H, 20, Theme.GLASS);
        Draw.panel(shapes, R_CARD_X, CARD_Y, CARD_W, CARD_H, 20, Theme.GLASS);
        Draw.divider(shapes, L_CARD_X + 28, CARD_Y + CARD_H - 82, CARD_W - 56);
        Draw.divider(shapes, R_CARD_X + 28, CARD_Y + CARD_H - 82, CARD_W - 56);

        float rx = R_CARD_X + 16, rw = CARD_W - 32;
        drawDropZone();
        for (int i = 0; i < R_ROWS && scrollR + i < charts.size(); i++) {
            Chart c = charts.get(scrollR + i);
            boolean hover = hit(mouse.x, mouse.y, rx, rightY(i), rw);
            shapes.setColor(0f, 0f, 0f, 0.18f);
            Draw.roundRect(shapes, rx, rightY(i) - 3, rw, ROW_H, 14);
            shapes.setColor(hover ? Theme.PANEL_HOVER : Theme.GLASS_LIGHT);
            Draw.roundRect(shapes, rx, rightY(i), rw, ROW_H, 14);
            shapes.setColor(Theme.diffColor(nps(c)));
            Draw.roundRect(shapes, rx + 10, rightY(i) + 9, 5, ROW_H - 18, 2.5f);
            shapes.setColor(0f, 0f, 0f, 0.35f);
            Draw.roundRect(shapes, rx + rw - 14 - 44, rightY(i) + (ROW_H - 24) / 2f, 44, 24, 12);
        }
    }

    @Override
    protected void drawExtra() {
        float top = CARD_Y + CARD_H;
        Draw.text(batch, Fonts.heading, "Import audio", L_CARD_X + 28, top - 38, 400, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, "Drop a song on the window or click the box", L_CARD_X + 28, top - 66, 540, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.heading, "Your charts", R_CARD_X + 28, top - 38, 400, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, "Open a chart to keep editing it", R_CARD_X + 28, top - 66, 540, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, Draw.caps("Key count"), L_CARD_X + 28, CARD_Y + CARD_H - 82 - 14 - 19, 110, Align.left, Theme.TEXT_DIM);

        float rx = R_CARD_X + 16, rw = CARD_W - 32;
        float zy = ZONE_Y + ZONE_H / 2f;
        Draw.text(batch, Fonts.heading, "Import audio files here", ZONE_X, zy - 40, ZONE_W, Align.center, Theme.TEXT);
        Draw.text(batch, Fonts.small, "or click to browse   |   .mp3  .ogg  .wav", ZONE_X, zy - 78, ZONE_W, Align.center, Theme.TEXT_DIM);

        if (charts.isEmpty()) {
            Draw.text(batch, Fonts.body, "No charts yet", rx + 12, 460, rw, Align.left, Theme.TEXT);
            Draw.text(batch, Fonts.small, "Import a song on the left, or press Import .osz.", rx + 12, 430, rw, Align.left, Theme.TEXT_DIM);
        }
        for (int i = 0; i < R_ROWS && scrollR + i < charts.size(); i++) {
            Chart c = charts.get(scrollR + i);
            float y = rightY(i);
            Draw.text(batch, Fonts.body, Draw.fit(Fonts.body, c.displayName(), rw - 130), rx + 28, y + 38, rw - 130, Align.left, Theme.TEXT);
            long sec = c.lengthMs() / 1000;
            Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, c.version, 200) + "   |   " + c.notes.size() + " notes   |   "
                    + (sec / 60) + ":" + String.format(Locale.US, "%02d", sec % 60), rx + 28, y + 15, rw - 130, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.small, c.keys + "K", rx + rw - 14 - 44, y + ROW_H / 2f, 44, Align.center, Theme.TEXT);
        }
        Draw.text(batch, Fonts.small, "Drop an audio file anywhere to start a chart", W - 540, 36, 516, Align.right, Theme.TEXT_DIM);
    }

    @Override
    protected boolean onTouch(float mx, float my) {
        if (inZone(mx, my)) {
            FileChooser.pickAudio(this::importAudio);
            return true;
        }
        for (int i = 0; i < R_ROWS && scrollR + i < charts.size(); i++) {
            if (hit(mx, my, R_CARD_X + 16, rightY(i), CARD_W - 32)) {
                game.switchTo(new EditorScreen(game, charts.get(scrollR + i)));
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onScroll(float amount) {
        int d = (int) Math.signum(amount);
        if (mouse.x >= 640) scrollR = Math.max(0, Math.min(Math.max(0, charts.size() - R_ROWS), scrollR + d));
    }

    private void createChart(FileHandle audioFile) {
        try {
            FileHandle root = Gdx.files.local("songs");
            String stem = audioFile.nameWithoutExtension();
            FileHandle dir;
            FileHandle audioInFolder;

            // audio already inside a song folder is used where it is; anything else (loose in songs/ or from
            // anywhere on the computer) is copied into its own songs/<name>/ folder, like osu! does
            String rootPath = canon(root) + File.separator;
            String parentPath = canon(audioFile.parent()) + File.separator;
            boolean inSongFolder = parentPath.startsWith(rootPath) && !parentPath.equals(rootPath);
            if (inSongFolder) {
                dir = audioFile.parent();
                audioInFolder = audioFile;
            } else {
                dir = root.child(stem.replaceAll("[\\\\/:*?\"<>|]", "_"));
                dir.mkdirs();
                audioInFolder = dir.child(audioFile.name());
                if (!audioInFolder.exists()) audioFile.copyTo(dir);
            }

            // "Artist - Title" file names fill in both fields, like the tags would
            String artist = "", title = stem;
            int dash = stem.indexOf(" - ");
            if (dash > 0 && dash < stem.length() - 3) {
                artist = stem.substring(0, dash).trim();
                title = stem.substring(dash + 3).trim();
            }

            Chart c = new Chart();
            c.title = title;
            c.artist = artist;
            c.keys = keys;
            c.version = keys + "K Normal";
            c.bpm = 120;
            c.timing.add(new TimingPoint(0, 120));
            c.audio = audioInFolder;
            c.audioFileName = audioInFolder.name();

            String base = (stem + " [" + c.version + "]").replaceAll("[\\\\/:*?\"<>|]", "_");
            FileHandle out = dir.child(base + ".osu");
            int n = 2;
            while (out.exists()) {
                out = dir.child(base + " (" + n + ").osu");
                n++;
            }
            c.source = out;
            out.writeString(OsuChartWriter.write(c), false, "UTF-8");

            Toast.show("New " + keys + "K chart from " + audioFile.name() + ". Set the BPM and offset first.");
            game.switchTo(new EditorScreen(game, c));
        } catch (Exception e) {
            Gdx.app.error("EditorMenu", "Could not create chart", e);
            Toast.show("Could not create the chart: " + e.getMessage());
        }
    }

    @Override
    protected void onBack() {
        game.switchTo(new MainMenuScreen(game));
    }
}
