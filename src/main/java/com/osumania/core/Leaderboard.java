package com.osumania.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.osumania.chart.Chart;
import com.osumania.gameplay.Replay;
import com.osumania.gameplay.ScoreManager;

/** Local top scores per chart, saved in scores/scores.tsv. */
public final class Leaderboard {
    public static final int KEEP = 10;

    public static final class Entry {
        public long when;
        public long score;
        public double accuracy;
        public int maxCombo;
        public String grade = "D";
        public String replay = "";   // file name in replays/, empty when this score has no replay
        public String mods = "";     // short mod names of the run, like "HD DT 1.25x"; empty for none
    }

    private static Map<String, List<Entry>> data;

    private Leaderboard() {}

    private static FileHandle file() {
        return Gdx.files.local("scores/scores.tsv");
    }

    private static synchronized Map<String, List<Entry>> data() {
        if (data != null) return data;
        data = new HashMap<>();
        FileHandle f = file();
        if (!f.exists()) return data;
        try {
            for (String line : f.readString("UTF-8").split("\r?\n")) {
                String[] p = line.split("\t");
                if (p.length < 6) continue;
                try {
                    Entry e = new Entry();
                    e.when = Long.parseLong(p[1]);
                    e.score = Long.parseLong(p[2]);
                    e.accuracy = Double.parseDouble(p[3]);
                    e.maxCombo = Integer.parseInt(p[4]);
                    e.grade = p[5];
                    if (p.length >= 7) e.replay = p[6];
                    if (p.length >= 8) e.mods = p[7];
                    data.computeIfAbsent(p[0], k -> new ArrayList<>()).add(e);
                } catch (NumberFormatException ignored) {
                    // skip bad line
                }
            }
        } catch (Exception ex) {
            Gdx.app.error("Leaderboard", "Could not read scores", ex);
        }
        for (List<Entry> l : data.values()) sort(l);
        return data;
    }

    private static void sort(List<Entry> l) {
        l.sort(Comparator.comparingLong((Entry e) -> e.score).reversed());
    }

    private static synchronized void save() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<Entry>> m : data().entrySet()) {
            String id = m.getKey().replace('\t', ' ').replace('\n', ' ');
            for (Entry e : m.getValue()) {
                sb.append(id).append('\t').append(e.when).append('\t').append(e.score).append('\t')
                  .append(e.accuracy).append('\t').append(e.maxCombo).append('\t').append(e.grade).append('\t').append(e.replay.replace('\t', ' '))
                  .append('\t').append(e.mods.replace('\t', ' ')).append('\n');
            }
        }
        try {
            // write to a temp file first so a crash half way never leaves a broken scores file
            FileHandle tmp = Gdx.files.local("scores/scores.tsv.tmp");
            tmp.writeString(sb.toString(), false, "UTF-8");
            try {
                java.nio.file.Files.move(tmp.file().toPath(), file().file().toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException notAtomic) {
                java.nio.file.Files.move(tmp.file().toPath(), file().file().toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ex) {
            Gdx.app.error("Leaderboard", "Could not save scores", ex);
        }
    }

    /** Best scores for a chart, highest first (at most n). */
    public static synchronized List<Entry> top(Chart c, int n) {
        List<Entry> l = data().get(c.id());
        if (l == null) return new ArrayList<>();
        return new ArrayList<>(l.subList(0, Math.min(n, l.size())));
    }

    /** The saved replay of a score, or null when it has none or the file is gone. */
    public static Replay loadReplay(Entry e) {
        return e == null || e.replay.isEmpty() ? null : Replay.load(e.replay);
    }

    /** Deletes every local score of a chart, and their replays. */
    public static synchronized void clear(Chart c) {
        List<Entry> l = data().remove(c.id());
        if (l != null) for (Entry e : l) Replay.delete(e.replay);
        save();
    }

    /**
     * Records a finished run. Returns its rank (1 = best) or 0 if it did not make the top list.
     * A run that makes the list also gets its replay saved; a score that falls off the list takes its replay with it.
     *
     * @param replay the recorded inputs of the run, or null when there is none
     */
    public static synchronized int add(Chart c, ScoreManager s, Replay replay) {
        Entry e = new Entry();
        e.when = System.currentTimeMillis();
        e.score = s.score;
        e.accuracy = s.accuracy();
        e.maxCombo = s.maxCombo;
        e.grade = s.grade();
        e.mods = s.mods;
        List<Entry> l = data().computeIfAbsent(c.id(), k -> new ArrayList<>());
        l.add(e);
        sort(l);
        int rank = l.indexOf(e) + 1;
        if (rank <= KEEP && replay != null && replay.size() > 0) {
            replay.setResult(s, e.when);
            e.replay = replay.save();
        }
        while (l.size() > KEEP) Replay.delete(l.remove(l.size() - 1).replay);
        if (rank > KEEP) rank = 0;
        save();
        return rank;
    }
}
