package com.osumania.chart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.badlogic.gdx.files.FileHandle;

/** The one internal chart model. Gameplay, the .osu importer/exporter and the editor all use this. */
public class Chart {
    public String title = "Untitled";
    public String artist = "";
    public String version = "Normal";
    public String creator = "OsuMania";
    /** Original-script names from the .osu (TitleUnicode / ArtistUnicode). Kept so saving does not lose them; "" = same as title / artist. */
    public String titleUnicode = "", artistUnicode = "";
    public String songSource = "";          // Source: metadata (the anime / game / album)
    public String tags = "";                // Tags: metadata, space separated
    // Song Setup: audio / design / advanced options, saved in [General] of the .osu
    public int sampleSet = 2;               // default sample set: 1 Normal, 2 Soft, 3 Drum
    public int countdown = 0;               // 0 none, 1 normal, 2 half speed, 3 double speed
    public int countdownOffset = 0;
    public boolean widescreenStoryboard = false;
    public boolean epilepsyWarning = false;
    public String skinPreference = "";      // preferred skin folder name, "" = the player's own skin
    public boolean specialStyle = false;    // osu!mania "N+1" style
    public String audioFileName = null;
    public FileHandle audio = null;
    public String backgroundFile = null;    // as written in the .osu [Events]
    public FileHandle background = null;
    public String videoFile = null;         // as written in the .osu [Events] (Video line)
    public long videoOffsetMs = 0;          // video start time relative to the song, ms
    public FileHandle video = null;
    public FileHandle source = null;        // the .osu file this chart was loaded from / saves to
    public double bpm = 120;
    public double od = 8;                   // Overall Difficulty (hit windows)
    public double hp = 8;
    public int keys = 4;
    /** True when this chart was made from an osu! standard map (circles, sliders, spinners) by {@link StdConverter}. */
    public boolean converted = false;
    public final List<TimingPoint> timing = new ArrayList<>();
    public final List<Note> notes = new ArrayList<>();
    /** Spam (mash) sections, sorted by start time. See {@link SpamSection}. */
    public final List<SpamSection> spam = new ArrayList<>();

    /** Sorts timing points by time; at the same time the BPM point comes before the scroll point. */
    public void sortTiming() {
        timing.sort((a, b) -> {
            int r = Long.compare(a.time, b.time);
            if (r != 0) return r;
            return Boolean.compare(b.uninherited, a.uninherited);
        });
    }

    /** The scroll velocity multiplier in effect at a time (same rules as gameplay: a BPM point resets it to 1.0). */
    public double svAt(double t) {
        return new ScrollMap(timing, true).multiplierAt(t);
    }

    /** The BPM (red) point in effect at a time; the first one for times before it. */
    public TimingPoint bpmPointAt(double t) {
        TimingPoint r = null;
        for (TimingPoint p : timing) {
            if (!p.uninherited || p.bpm <= 0) continue;
            if (p.time <= t) r = p;
            else break;
        }
        return r != null ? r : firstTiming();
    }

    /** Start time of the next BPM point after the given one, or Long.MAX_VALUE. */
    public long nextBpmTime(TimingPoint cur) {
        boolean seen = false;
        for (TimingPoint p : timing) {
            if (!p.uninherited || p.bpm <= 0) continue;
            if (seen) return p.time;
            if (p == cur) seen = true;
        }
        return Long.MAX_VALUE;
    }

    public void sortNotes() {
        notes.sort(Comparator.comparingLong((Note n) -> n.time).thenComparingInt(n -> n.lane));
    }

    public void sortSpam() {
        spam.sort(Comparator.comparingLong((SpamSection s) -> s.start));
    }

    /** The spam section that touches [a, b], or null. */
    public SpamSection spamIn(long a, long b) {
        for (SpamSection s : spam) if (s.overlaps(a, b)) return s;
        return null;
    }

    /** The first BPM (uninherited) timing point; created if missing. The editor edits this one. */
    public TimingPoint firstTiming() {
        for (TimingPoint t : timing) if (t.uninherited && t.bpm > 0) return t;
        TimingPoint t = new TimingPoint(0, bpm);
        timing.add(0, t);
        return t;
    }

    /** The timing point in effect at a time (for hitsound sets and volume). */
    public TimingPoint timingAt(long t) {
        TimingPoint r = null;
        for (TimingPoint p : timing) {
            if (p.time <= t) r = p;
            else break;
        }
        return r != null ? r : firstTiming();
    }

    /** Time of the last note (or hold end) in ms. */
    public long lengthMs() {
        long m = 0;
        for (Note n : notes) m = Math.max(m, Math.max(n.time, n.endTime));
        for (SpamSection s : spam) m = Math.max(m, s.end);
        return m;
    }

    /** Average notes per second between the first and the last note. */
    public double nps() {
        if (notes.isEmpty()) return 0;
        long first = Long.MAX_VALUE;
        for (Note n : notes) first = Math.min(first, n.time);
        double sec = Math.max(1.0, (lengthMs() - first) / 1000.0);
        return notes.size() / sec;
    }

    /** Share of notes that are holds, 0..1. */
    public double holdRatio() {
        if (notes.isEmpty()) return 0;
        int h = 0;
        for (Note n : notes) if (n.isHold()) h++;
        return h / (double) notes.size();
    }

    /** Note density over the song, normalised to 0..1, in the given number of slices. */
    public float[] density(int buckets) {
        float[] d = new float[buckets];
        if (notes.isEmpty()) return d;
        long first = Long.MAX_VALUE;
        for (Note n : notes) first = Math.min(first, n.time);
        double span = Math.max(1, lengthMs() - first);
        float max = 0f;
        for (Note n : notes) {
            int i = (int) Math.min(buckets - 1, Math.max(0, (n.time - first) / span * buckets));
            d[i] += 1f;
            max = Math.max(max, d[i]);
        }
        if (max > 0f) for (int i = 0; i < buckets; i++) d[i] /= max;
        return d;
    }

    /** {lowest, highest} BPM over all BPM (non-inherited) timing points. */
    public double[] bpmRange() {
        double lo = Double.MAX_VALUE, hi = 0;
        for (TimingPoint t : timing) {
            if (t.uninherited && t.bpm > 0) {
                lo = Math.min(lo, t.bpm);
                hi = Math.max(hi, t.bpm);
            }
        }
        if (hi <= 0) lo = hi = bpm;
        return new double[]{lo, hi};
    }

    /** Stable key for this chart (used by the leaderboard). */
    public String id() {
        if (source != null) return source.path().replace('\\', '/');
        return title + "|" + version + "|" + keys;
    }

    public String displayName() {
        return (artist == null || artist.isEmpty()) ? title : artist + " - " + title;
    }

    /** A small generated chart so the game runs with no files at all. */
    public static Chart demo() {
        Chart c = new Chart();
        c.title = "Demo (generated)";
        c.version = "Demo";
        c.bpm = 140;
        c.keys = 4;
        c.timing.add(new TimingPoint(0, 140));
        double eighth = 60000.0 / c.bpm / 2.0;
        long start = 1000;
        int[] pattern = {0, 2, 1, 3, 0, 3, 1, 2};
        for (int i = 0; i < 128; i++) {
            long t = start + Math.round(i * eighth);
            c.notes.add(new Note(pattern[i % 8], t));
            if (i % 8 == 7) {
                c.notes.add(new Note((pattern[i % 8] + 2) % 4, t));
            }
        }
        c.sortNotes();
        return c;
    }
}
