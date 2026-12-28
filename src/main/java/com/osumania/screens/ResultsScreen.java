package com.osumania.screens;

import java.util.List;
import java.util.Locale;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import com.osumania.chart.Chart;
import com.osumania.core.Leaderboard;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.gameplay.HitStats;
import com.osumania.gameplay.Judgement;
import com.osumania.gameplay.Replay;
import com.osumania.gameplay.ScoreManager;
import com.osumania.ui.Backdrop;
import com.osumania.ui.Button;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Theme;

public class ResultsScreen extends MenuScreen {
    private final Chart chart;
    private final ScoreManager score;
    private final int rank;   // place on this chart's leaderboard (1 = new best)
    private boolean analysis;       // card B shows the hit timing analysis instead of the score and judgements
    private Button analysisBtn;
    private static final int GRAPH_LIMIT_MS = 100;   // the hit error graph runs from -100 ms (early) to +100 ms (late)

    /** @param replay the inputs of this run (saved with the score when it makes the list), or null for Auto runs */
    public ResultsScreen(OsuManiaGame game, Chart chart, ScoreManager score, Replay replay) {
        super(game);
        this.chart = chart;
        this.score = score;
        this.rank = (score.failed || score.unranked) ? 0 : Leaderboard.add(chart, score, replay);   // failed and Auto runs are not saved
        title = "Results";
        subtitle = chart.displayName()
                + (score.mods.isEmpty() ? "" : "   |   " + score.mods + (score.unranked ? " (not saved)" : ""));
        showBottomBar = true;
        slideWidgets = false;
        scores = Leaderboard.top(chart, 5);
        if (Settings.showBackground && chart.background != null) {
            backdrop = new Backdrop();
            backdrop.set(chart.background);
            backdropDim = Math.max(0.55f, Settings.backgroundDim / 100f);
        }
        addButton("Song Select", 24, 14, 190, 44, Button.Style.SECONDARY, this::onBack);
        analysisBtn = addButton("Analysis", 232, 14, 190, 44, Button.Style.SECONDARY, this::toggleAnalysis);
        addButton("Retry", 1000, 9, 252, 54, Button.Style.PRIMARY, () -> game.switchTo(new PlayScreen(game, chart)));
        if (replay != null && replay.size() > 0) {   // also for a failed run, which is not saved but can still be watched now
            addButton("Watch replay", 718, 14, 260, 44, Button.Style.SECONDARY,
                    () -> game.showScreen(new PlayScreen(game, chart, replay, this)));
        }
    }

    private void toggleAnalysis() {
        analysis = !analysis;
        analysisBtn.label = analysis ? "Summary" : "Analysis";
    }

    @Override
    protected boolean onKey(int keycode) {
        if (keycode == com.badlogic.gdx.Input.Keys.TAB) {
            toggleAnalysis();
            return true;
        }
        return false;
    }

    // three cards: grade and accuracy | score and judgement breakdown | this chart and best scores
    private static final float CARD_Y = 96, CARD_H = 532, TOP = CARD_Y + CARD_H;
    private static final float A_X = 24, A_W = 330, B_X = 374, B_W = 450, C_X = 844, C_W = 412;
    private final List<Leaderboard.Entry> scores;

    private float rise() {
        return (1f - Draw.easeOutCubic(time / 0.5f)) * 60f;
    }

    @Override
    protected void drawShapesExtra() {
        float rise = rise();
        float count = Draw.easeOutCubic((time - 0.3f) / 1.2f);
        Draw.panel(shapes, A_X, CARD_Y - rise, A_W, CARD_H, 22, Theme.GLASS);
        Draw.panel(shapes, B_X, CARD_Y - rise, B_W, CARD_H, 22, Theme.GLASS);
        Draw.panel(shapes, C_X, CARD_Y - rise, C_W, CARD_H, 22, Theme.GLASS);

        // card A: glow behind the grade
        Color gc = Theme.gradeColor(score.grade());
        float cx = A_X + A_W / 2f, cy = TOP - 150 - rise;
        shapes.setColor(gc.r, gc.g, gc.b, 0.05f);
        shapes.circle(cx, cy, 138, 64);
        shapes.setColor(gc.r, gc.g, gc.b, 0.09f);
        shapes.circle(cx, cy, 112, 64);
        Draw.divider(shapes, A_X + 28, TOP - 330 - rise, A_W - 56);

        // card B: score divider and judgement bars (or the hit timing graph)
        Draw.divider(shapes, B_X + 28, TOP - 108 - rise, B_W - 56);
        float trackW = B_W - 56;
        int i = 0;
        if (analysis) drawGraphShapes(rise);
        else for (Judgement j : Judgement.ALL) {
            float y = TOP - 160 - i * 62 - rise;
            float a = Draw.clamp01((time - 0.35f - i * 0.08f) / 0.3f);
            shapes.setColor(1f, 1f, 1f, 0.06f * a);
            Draw.roundRect(shapes, B_X + 28, y - 22, trackW, 8, 4);
            if (score.judged > 0 && score.count(j) > 0) {
                Color lc = Theme.judgement(j);
                float fw = Math.max(8f, trackW * score.count(j) / (float) score.judged * count);
                shapes.setColor(lc.r, lc.g, lc.b, a);
                Draw.roundRect(shapes, B_X + 28, y - 22, fw, 8, 4);
            }
            i++;
        }

        // card C: divider, highlight for this run
        Draw.divider(shapes, C_X + 28, TOP - 112 - rise, C_W - 56);
        for (int k = 0; k < scores.size(); k++) {
            if (rank == k + 1) {
                shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0.16f);
                Draw.roundRect(shapes, C_X + 16, TOP - 196 - k * 46 - rise - 16, C_W - 32, 38, 12);
            }
        }
    }

    @Override
    protected void drawExtra() {
        float rise = rise();
        float count = Draw.easeOutCubic((time - 0.3f) / 1.2f);

        // ---- card A: grade, rank, accuracy, combo
        float acx = A_X;
        float gt = (time - 1.3f) / 0.5f;
        if (gt > 0f) {
            float scale = 1f + (1f - Draw.easeOutBack(gt)) * 1.4f;
            Color gc = Theme.gradeColor(score.grade());
            Draw.textScaled(batch, Fonts.huge, score.grade(), acx, TOP - 150 - rise, A_W, Align.center,
                    new Color(gc.r, gc.g, gc.b, Draw.clamp01(gt * 2f)), Math.max(0.2f, scale));
        }
        if (score.failed && time > 1.8f) {
            Draw.text(batch, Fonts.body, "FAILED", acx, TOP - 296 - rise, A_W, Align.center,
                    new Color(1f, 0.35f, 0.35f, Draw.clamp01((time - 1.8f) * 3f)));
        }
        if (rank > 0 && time > 1.8f) {
            Color rc = rank == 1 ? new Color(1f, 0.84f, 0.2f, 1f) : Theme.ACCENT_LIGHT;
            rc.a = Draw.clamp01((time - 1.8f) * 3f);
            Draw.text(batch, Fonts.body, rank == 1 ? "NEW BEST!" : "Rank #" + rank,
                    acx, TOP - 296 - rise, A_W, Align.center, rc);
        }
        Draw.text(batch, Fonts.small, Draw.caps("Accuracy"), acx + 28, TOP - 362 - rise, 260, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.title, String.format(Locale.US, "%.2f%%", score.accuracy() * count),
                acx + 28, TOP - 408 - rise, 280, Align.left, Theme.ACCENT_LIGHT);
        Draw.text(batch, Fonts.small, Draw.caps("Max combo"), acx + 28, TOP - 468 - rise, 260, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.heading, (int) (score.maxCombo * count) + "x", acx + 28, TOP - 500 - rise, 280, Align.left, Theme.TEXT);

        // ---- card B: score and judgements (or the hit timing numbers)
        if (analysis) {
            drawAnalysisText(rise, count);
        } else {
            Draw.text(batch, Fonts.small, Draw.caps("Score"), B_X + 28, TOP - 34 - rise, 300, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.title, String.valueOf((long) (score.score * count)), B_X + 28, TOP - 76 - rise, B_W - 56, Align.left, Theme.TEXT);
        }
        int i = 0;
        if (!analysis) for (Judgement j : Judgement.ALL) {
            float y = TOP - 160 - i * 62 - rise;
            float a = Draw.clamp01((time - 0.35f - i * 0.08f) / 0.3f);
            Color lc = Theme.judgement(j);
            lc.a = a;
            Draw.text(batch, Fonts.body, j.label, B_X + 28, y, 240, Align.left, lc);
            Draw.text(batch, Fonts.body, String.valueOf((int) (score.count(j) * count)), B_X + B_W - 28 - 120, y, 120, Align.right,
                    new Color(1f, 1f, 1f, a));
            i++;
        }

        // ---- card C: this chart and your best scores
        Draw.text(batch, Fonts.heading, Draw.fit(Fonts.heading, chart.title, C_W - 56), C_X + 28, TOP - 38 - rise, C_W - 56, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, chart.version + "   |   " + chart.keys + "K   |   " + (int) chart.bpm + " BPM", C_W - 56),
                C_X + 28, TOP - 74 - rise, C_W - 56, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, Draw.caps("Your best scores"), C_X + 28, TOP - 140 - rise, C_W - 56, Align.left, Theme.TEXT_DIM);
        for (int k = 0; k < scores.size(); k++) {
            Leaderboard.Entry e = scores.get(k);
            float y = TOP - 196 - k * 46 - rise + 3;
            Draw.text(batch, Fonts.small, "#" + (k + 1), C_X + 30, y, 40, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.body, e.grade, C_X + 74, y, 50, Align.left, Theme.gradeColor(e.grade));
            Draw.text(batch, Fonts.small, String.format(Locale.US, "%,d", e.score), C_X + 130, y, 130, Align.left, Theme.TEXT);
            Draw.text(batch, Fonts.small, String.format(Locale.US, "%.2f%%", e.accuracy), C_X + C_W - 28 - 90, y, 90, Align.right, Theme.ACCENT_LIGHT);
            if (!e.mods.isEmpty()) {
                Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, e.mods, 96), C_X + 228, y, 96, Align.left, Theme.TEXT_DIM);
            }
        }
        if (scores.isEmpty()) {
            Draw.text(batch, Fonts.small, "No scores saved yet.", C_X + 28, TOP - 196 - rise, C_W - 56, Align.left, Theme.TEXT_DIM);
        }
    }

    // ---- hit timing analysis ----

    private static final float GRAPH_X = B_X + 28, GRAPH_W = B_W - 56, GRAPH_Y = CARD_Y + 30, GRAPH_H = 190;

    /** The scatter of every hit: song time across, hit error up (late) and down (early). */
    private void drawGraphShapes(float rise) {
        float gy = GRAPH_Y - rise;
        shapes.setColor(1f, 1f, 1f, 0.05f);
        Draw.roundRect(shapes, GRAPH_X, gy, GRAPH_W, GRAPH_H, 12);
        HitStats h = score.hits;
        if (h.size() == 0) return;
        float midY = gy + GRAPH_H / 2f;
        shapes.setColor(1f, 1f, 1f, 0.18f);
        shapes.rect(GRAPH_X + 6, midY - 0.5f, GRAPH_W - 12, 1f);
        int t0 = h.timeAt(0), t1 = h.timeAt(0);
        for (int k = 1; k < h.size(); k++) {
            t0 = Math.min(t0, h.timeAt(k));
            t1 = Math.max(t1, h.timeAt(k));
        }
        float span = Math.max(1, t1 - t0);
        float usable = GRAPH_H / 2f - 8f;
        float a = Draw.clamp01((time - 0.3f) / 0.5f);
        for (int k = 0; k < h.size(); k++) {
            int e = h.errorAt(k);
            Judgement j = Judgement.fromDelta(Math.abs(e), chart.od);
            Color c = Theme.judgement(j == null ? Judgement.BAD : j);
            float px = GRAPH_X + 8 + (GRAPH_W - 16) * (h.timeAt(k) - t0) / span;
            float py = midY + Math.max(-1f, Math.min(1f, e / (float) GRAPH_LIMIT_MS)) * usable;
            shapes.setColor(c.r, c.g, c.b, 0.85f * a);
            shapes.rect(px - 1.25f, py - 1.25f, 2.5f, 2.5f);
        }
        float my = midY + Math.max(-1f, Math.min(1f, (float) h.mean() / GRAPH_LIMIT_MS)) * usable;
        shapes.setColor(1f, 0.85f, 0.2f, 0.9f * a);
        shapes.rect(GRAPH_X + 6, my - 0.75f, GRAPH_W - 12, 1.5f);
    }

    private void drawAnalysisText(float rise, float count) {
        HitStats h = score.hits;
        Draw.text(batch, Fonts.small, Draw.caps("Unstable rate"), B_X + 28, TOP - 34 - rise, 200, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.title, h.size() < 2 ? "-" : String.format(Locale.US, "%.1f", h.unstableRate() * count),
                B_X + 28, TOP - 76 - rise, 200, Align.left, Theme.TEXT);
        Draw.text(batch, Fonts.small, Draw.caps("Mean offset"), B_X + 236, TOP - 34 - rise, 190, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.title, h.size() == 0 ? "-" : String.format(Locale.US, "%+.1f ms", h.mean()),
                B_X + 236, TOP - 76 - rise, 190, Align.left, Theme.ACCENT_LIGHT);
        if (h.size() == 0) {
            Draw.text(batch, Fonts.body, "No hits to analyse.", B_X + 28, TOP - 150 - rise, B_W - 56, Align.left, Theme.TEXT_DIM);
            return;
        }
        int[] range = h.range();
        String[][] rows = {
                {"Early", String.valueOf(h.early())},
                {"Late", String.valueOf(h.late())},
                {"Earliest / latest", range[0] + " / " + (range[1] >= 0 ? "+" : "") + range[1] + " ms"},
                {"Hits", String.valueOf(h.size())}};
        for (int k = 0; k < rows.length; k++) {
            float y = TOP - 142 - k * 38 - rise;
            Draw.text(batch, Fonts.body, rows[k][0], B_X + 28, y, 220, Align.left, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.body, rows[k][1], B_X + B_W - 28 - 200, y, 200, Align.right, Theme.TEXT);
        }
        float top = GRAPH_Y + GRAPH_H - rise;
        Draw.text(batch, Fonts.small, "late", GRAPH_X + 10, top - 12, 80, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, "early", GRAPH_X + 10, GRAPH_Y + 16 - rise, 80, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.small, "Tab: back to the summary", B_X + 28, GRAPH_Y - 12 - rise, B_W - 56, Align.left, Theme.TEXT_DIM);
    }

    @Override
    protected void onBack() {
        game.switchTo(new SongSelectScreen(game));
    }
}
