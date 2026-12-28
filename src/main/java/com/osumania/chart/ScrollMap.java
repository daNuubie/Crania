package com.osumania.chart;

import java.util.ArrayList;
import java.util.List;

/**
 * Scroll velocity (SV). Turns song time into "scroll position": the distance the notes have travelled at 1.0x.
 * Green (inherited) timing points set the speed multiplier (-100 / beatLength, so -50 = 2.0x); a red (BPM) point
 * resets it to 1.0x, like osu! stable. The multiplier is kept between {@link #MIN} and {@link #MAX}.
 *
 * Notes are drawn at  HIT_Y + (pos(noteTime) - pos(now)) * pxPerSecond / 1000.  pos() only grows, so notes never
 * swap order on screen and the "stop drawing above the screen" shortcut stays valid. Judging never uses it: hit
 * windows are always in real milliseconds.
 */
public final class ScrollMap {
    public static final double MIN = 0.1, MAX = 10.0;

    private final double[] start, mult, base;   // base[i] = scroll position at start[i]
    private final boolean flat;

    /** @param enabled false gives a map where pos(t) == t (no SV) */
    public ScrollMap(List<TimingPoint> timing, boolean enabled) {
        this(timing, enabled, false, 0);
    }

    /**
     * @param sv         false ignores the green (SV) points
     * @param bpmScroll  true makes the notes scroll in proportion to the BPM: a section at twice the base BPM scrolls
     *                   twice as fast (so a beat always takes the same distance on screen)
     * @param baseBpm    the BPM that scrolls at 1.0x, see {@link #dominantBpm}
     */
    public ScrollMap(List<TimingPoint> timing, boolean sv, boolean bpmScroll, double baseBpm) {
        List<TimingPoint> sorted = new ArrayList<>(timing);
        sorted.sort((a, b) -> Long.compare(a.time, b.time));   // stable: same-time points keep file order
        List<double[]> seg = new ArrayList<>();
        boolean any = false;
        double factor = 1.0;
        for (TimingPoint tp : sorted) {
            double m = 1.0;
            if (tp.uninherited) {
                if (bpmScroll && baseBpm > 0 && tp.beatLength > 0) factor = (60000.0 / tp.beatLength) / baseBpm;
                m = factor;   // a BPM point resets the SV to 1.0x, as before
            } else {
                double svm = sv && tp.beatLength < 0 ? -100.0 / tp.beatLength : 1.0;
                m = svm * factor;
            }
            m = Math.max(MIN, Math.min(MAX, m));
            if (m != 1.0) any = true;
            if (!seg.isEmpty() && seg.get(seg.size() - 1)[0] == tp.time) seg.get(seg.size() - 1)[1] = m;   // same time: the later point wins
            else seg.add(new double[]{tp.time, m});
        }
        flat = !any;
        int n = flat ? 0 : seg.size();
        start = new double[n];
        mult = new double[n];
        base = new double[n];
        for (int i = 0; i < n; i++) {
            start[i] = seg.get(i)[0];
            mult[i] = seg.get(i)[1];
            base[i] = i == 0 ? start[0] : base[i - 1] + (start[i] - start[i - 1]) * mult[i - 1];
        }
    }

    /**
     * The BPM that scrolls at 1.0x when notes follow the BPM: the one the chart spends the most time at (so a short
     * dummy first point does not decide it). 0 when there is no BPM point.
     */
    public static double dominantBpm(List<TimingPoint> timing, long endMs) {
        List<TimingPoint> reds = new ArrayList<>();
        for (TimingPoint p : timing) if (p.uninherited && p.beatLength > 0) reds.add(p);
        if (reds.isEmpty()) return 0;
        reds.sort((a, b) -> Long.compare(a.time, b.time));
        long end = Math.max(endMs, reds.get(reds.size() - 1).time + 1);
        java.util.Map<Long, Long> time = new java.util.LinkedHashMap<>();   // bpm * 100 -> ms spent there
        for (int i = 0; i < reds.size(); i++) {
            long from = i == 0 ? Math.min(0, reds.get(0).time) : reds.get(i).time;
            long to = i + 1 < reds.size() ? reds.get(i + 1).time : end;
            long key = Math.round(60000.0 / reds.get(i).beatLength * 100);
            time.merge(key, Math.max(0, to - from), Long::sum);
        }
        long bestKey = -1, bestTime = -1;
        for (java.util.Map.Entry<Long, Long> e : time.entrySet()) {
            if (e.getValue() > bestTime) { bestTime = e.getValue(); bestKey = e.getKey(); }
        }
        return bestKey / 100.0;
    }

    /** The BPM that scrolls at 1.0x in "By BPM" mode: 120 BPM is the normal speed, 240 BPM twice as fast. */
    public static final double REFERENCE_BPM = 120.0;
    public static final int MODE_OFF = 0, MODE_RELATIVE = 1, MODE_ABSOLUTE = 2;

    /**
     * The scroll map for a "BPM changes scroll speed" mode: 0 = off, 1 = relative to the BPM the song spends the longest
     * at (only changes inside a song count), 2 = by BPM (120 BPM = 1.0x, so the BPM itself sets the speed).
     */
    public static ScrollMap forMode(List<TimingPoint> timing, boolean sv, int mode, long endMs) {
        return forMode(timing, sv, mode, endMs, REFERENCE_BPM);
    }

    /** Same, with the BPM that scrolls at 1.0x in "Follow BPM" mode chosen by the player (the "Base BPM" setting). */
    public static ScrollMap forMode(List<TimingPoint> timing, boolean sv, int mode, long endMs, double baseBpm) {
        if (mode == MODE_ABSOLUTE) return new ScrollMap(timing, sv, true, baseBpm > 0 ? baseBpm : REFERENCE_BPM);
        if (mode == MODE_RELATIVE) return new ScrollMap(timing, sv, true, dominantBpm(timing, endMs));
        return new ScrollMap(timing, sv, false, 0);
    }

    /** The song time that has this scroll position (the inverse of {@link #pos}). */
    public double timeAt(double p) {
        if (flat || p < start[0]) return p;
        int lo = 0, hi = start.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (base[mid] <= p) lo = mid; else hi = mid - 1;
        }
        return start[lo] + (p - base[lo]) / mult[lo];
    }

    /** True when the chart has no speed changes (or SV is off): pos(t) == t. */
    public boolean isFlat() {
        return flat;
    }

    /** Scroll position for a song time in ms. */
    public double pos(double t) {
        if (flat || t < start[0]) return t;
        int lo = 0, hi = start.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (start[mid] <= t) lo = mid; else hi = mid - 1;
        }
        return base[lo] + (t - start[lo]) * mult[lo];
    }

    /** Speed multiplier in effect at a song time (1.0 before the first point or when flat). */
    public double multiplierAt(double t) {
        if (flat || t < start[0]) return 1.0;
        int lo = 0, hi = start.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (start[mid] <= t) lo = mid; else hi = mid - 1;
        }
        return mult[lo];
    }
}
