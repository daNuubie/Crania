package com.osumania.gameplay;

import java.util.Arrays;

/**
 * Timing of every note hit in a run (not the misses): song time of the note and how far off the press was, in real
 * milliseconds (negative = early, positive = late). Gives the numbers the results screen shows: unstable rate,
 * mean offset, early / late counts.
 */
public final class HitStats {
    private int[] times = new int[256];
    private int[] errors = new int[256];
    private int size;

    /** @param noteTimeMs when the note was due (song ms), @param errorMs hit error in real ms (negative = early) */
    public void add(long noteTimeMs, long errorMs) {
        if (size == times.length) {
            times = Arrays.copyOf(times, size * 2);
            errors = Arrays.copyOf(errors, size * 2);
        }
        times[size] = (int) noteTimeMs;
        errors[size] = (int) errorMs;
        size++;
    }

    public int size() {
        return size;
    }

    public int timeAt(int i) {
        return times[i];
    }

    public int errorAt(int i) {
        return errors[i];
    }

    /** Average hit error in ms (negative = you hit early on average). 0 with no hits. */
    public double mean() {
        if (size == 0) return 0;
        long sum = 0;
        for (int i = 0; i < size; i++) sum += errors[i];
        return sum / (double) size;
    }

    /** Standard deviation of the hit errors in ms. 0 with fewer than two hits. */
    public double deviation() {
        if (size < 2) return 0;
        double m = mean(), acc = 0;
        for (int i = 0; i < size; i++) {
            double d = errors[i] - m;
            acc += d * d;
        }
        return Math.sqrt(acc / size);
    }

    /** Unstable rate: ten times the standard deviation, as osu! shows it. Lower is steadier. */
    public double unstableRate() {
        return deviation() * 10.0;
    }

    public int early() {
        int n = 0;
        for (int i = 0; i < size; i++) if (errors[i] < 0) n++;
        return n;
    }

    public int late() {
        int n = 0;
        for (int i = 0; i < size; i++) if (errors[i] > 0) n++;
        return n;
    }

    /** Smallest and largest error seen, as {min, max}. {0, 0} with no hits. */
    public int[] range() {
        if (size == 0) return new int[]{0, 0};
        int lo = errors[0], hi = errors[0];
        for (int i = 1; i < size; i++) {
            lo = Math.min(lo, errors[i]);
            hi = Math.max(hi, errors[i]);
        }
        return new int[]{lo, hi};
    }

    /** How many hits fall in each of {@code bins} equal slices of [-limitMs, +limitMs]; hits outside are clamped to the ends. */
    public int[] histogram(int bins, int limitMs) {
        int[] h = new int[Math.max(1, bins)];
        double span = 2.0 * limitMs;
        for (int i = 0; i < size; i++) {
            double p = (errors[i] + limitMs) / span;
            int b = (int) Math.floor(p * h.length);
            h[Math.max(0, Math.min(h.length - 1, b))]++;
        }
        return h;
    }
}
