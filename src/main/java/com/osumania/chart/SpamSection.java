package com.osumania.chart;

/**
 * A spam (mash) section: from start to end the player may hit any lane key as fast as they like. There is no timing
 * to hit; the number of presses decides the judgement when the section ends. Sections cover every lane and never
 * overlap a note or each other (the editor keeps it that way, and play skips notes inside one).
 */
public final class SpamSection {
    /** Presses per second that count as a perfect section when {@link #need} is left on automatic. */
    public static final double AUTO_PRESSES_PER_SECOND = 9.0;
    public static final int MIN_REQUIRED = 4;
    /** Shortest section the editor makes, ms. */
    public static final long MIN_LENGTH_MS = 250;

    public final long start, end;   // ms
    /** Presses for a full MARVELOUS; 0 = work it out from the length. */
    public final int need;

    public SpamSection(long start, long end) {
        this(start, end, 0);
    }

    public SpamSection(long start, long end, int need) {
        this.start = Math.min(start, end);
        this.end = Math.max(start, end);
        this.need = Math.max(0, need);
    }

    /** Presses needed for a full score. */
    public int required() {
        if (need > 0) return need;
        return Math.max(MIN_REQUIRED, (int) Math.round((end - start) / 1000.0 * AUTO_PRESSES_PER_SECOND));
    }

    public boolean contains(long t) {
        return t >= start && t <= end;
    }

    /** True when [a, b] touches this section. */
    public boolean overlaps(long a, long b) {
        return a <= end && b >= start;
    }
}
