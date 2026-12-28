package com.osumania.gameplay;

import java.util.ArrayList;
import java.util.List;

import com.osumania.chart.Note;

/**
 * Finds the stretches of a chart without any notes (the intro, a break in the middle) so the player can skip them.
 * A gap counts when it is at least {@link #MIN_GAP_MS} long; skipping lands {@link #LEAD_MS} before the next note.
 * Holds count as busy until their end. Pure logic, no drawing.
 */
public final class SkipGaps {
    /** Shortest stretch without notes that offers a skip. */
    public static final long MIN_GAP_MS = 6000;
    /** How long before the next note the skip lands, so the player can get ready. */
    public static final long LEAD_MS = 2000;
    /** After the last note of a break, how long to wait before the skip is offered (so it does not flash up mid-hit). */
    public static final long SHOW_AFTER_MS = 600;
    /** Skipping must jump at least this far, otherwise it is not offered. */
    public static final long MIN_JUMP_MS = 1500;

    private final List<long[]> gaps = new ArrayList<>();

    /**
     * @param notes   the notes that will really be played (after Hold Off and so on); any order
     * @param startMs where the song starts (0 for a normal run)
     */
    public SkipGaps(List<Note> notes, long startMs) {
        List<Note> sorted = new ArrayList<>(notes);
        sorted.sort((a, b) -> Long.compare(a.time, b.time));
        long coveredUntil = startMs;
        boolean first = true;
        for (Note n : sorted) {
            if (n.time < startMs) continue;
            if (n.time - coveredUntil >= MIN_GAP_MS) {
                // the intro can be skipped from the very first frame (even during the lead-in)
                gaps.add(new long[]{first ? Long.MIN_VALUE / 4 : coveredUntil + SHOW_AFTER_MS, n.time});
            }
            first = false;
            coveredUntil = Math.max(coveredUntil, Math.max(n.time, n.endTime));
        }
    }

    /** The time to jump to when skipping at time {@code t}, or -1 when there is nothing to skip right now. */
    public long targetAt(long t) {
        for (long[] g : gaps) {
            if (t < g[0]) return -1;       // gaps are in order: the rest are later
            long target = g[1] - LEAD_MS;
            if (target - t >= MIN_JUMP_MS) return target;
            if (t < g[1]) return -1;       // inside this gap but too close to its end
        }
        return -1;
    }

    public int count() {
        return gaps.size();
    }
}
