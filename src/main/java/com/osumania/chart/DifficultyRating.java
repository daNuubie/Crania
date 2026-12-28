package com.osumania.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A star rating from how hard a chart plays, not just how many notes it has. It is a strain model like the one in
 * osu!mania: every note adds strain that fades quickly, so streams, chords, jacks (the same lane again) and long
 * holds add up, while a slow stretch lets it cool down. The chart's rating comes from its hardest stretches, not an
 * average, so one brutal section counts. It will not match osu!'s numbers, but it is the same for every chart, so
 * the list sorts sensibly and there is something to chase.
 */
public final class DifficultyRating {
    private static final double OVERALL_DECAY = 0.30;   // strain left after one second (all lanes together)
    private static final double LANE_DECAY = 0.125;     // the same for one lane: jacks stay hard longer
    private static final double CHORD_BONUS = 0.18;     // each extra note of a chord adds this share of a note
    private static final double HOLD_BONUS = 0.25;      // per second a hold is held, up to HOLD_CAP seconds
    private static final double HOLD_CAP = 1.5;
    private static final double LANE_WEIGHT = 0.45;     // how much the lane's own strain adds to the overall strain
    private static final long SECTION_MS = 400;
    private static final double PEAK_WEIGHT = 0.95;     // each next-hardest section counts 5% less
    /** Evens out the scale: stars = SCALE * strain^POWER, so a steady 8 notes per second lands near 5.4 stars. */
    private static final double SCALE = 1.5, POWER = 0.62;

    private DifficultyRating() {}

    public static double stars(Chart c) {
        return stars(c.notes, c.keys);
    }

    public static double stars(List<Note> notes, int keys) {
        if (notes == null || notes.size() < 2 || keys < 1) return 0;
        List<Note> sorted = new ArrayList<>(notes);
        sorted.sort((a, b) -> Long.compare(a.time, b.time));
        long first = sorted.get(0).time;

        double[] lane = new double[keys];
        long[] laneAt = new long[keys];
        Arrays.fill(laneAt, Long.MIN_VALUE);
        double overall = 0;
        long lastT = first;
        long last = sorted.get(sorted.size() - 1).time;
        double[] peaks = new double[(int) ((last - first) / SECTION_MS) + 1];

        int i = 0;
        while (i < sorted.size()) {
            long t = sorted.get(i).time;
            int j = i;
            while (j < sorted.size() && sorted.get(j).time == t) j++;   // notes at the same time form a chord
            overall *= Math.pow(OVERALL_DECAY, Math.max(1, t - lastT) / 1000.0);
            lastT = t;
            double laneSum = 0;
            for (int k = i; k < j; k++) {
                Note n = sorted.get(k);
                int col = Math.max(0, Math.min(keys - 1, n.lane));
                if (laneAt[col] != Long.MIN_VALUE) lane[col] *= Math.pow(LANE_DECAY, Math.max(1, t - laneAt[col]) / 1000.0);
                double add = 1.0;
                if (n.isHold()) add += HOLD_BONUS * Math.min(HOLD_CAP, (n.endTime - n.time) / 1000.0);
                lane[col] += add;
                laneAt[col] = t;
                laneSum += lane[col];
            }
            int size = j - i;
            overall += 1.0 + CHORD_BONUS * (size - 1);
            double strain = overall + LANE_WEIGHT * (laneSum / size);
            int s = (int) ((t - first) / SECTION_MS);
            if (strain > peaks[s]) peaks[s] = strain;
            i = j;
        }

        Arrays.sort(peaks);   // ascending: walk from the hardest section down
        double sum = 0, weights = 0, w = 1.0;
        for (int k = peaks.length - 1; k >= 0; k--) {
            sum += peaks[k] * w;
            weights += w;
            w *= PEAK_WEIGHT;
        }
        double diff = weights > 0 ? sum / weights : 0;
        return SCALE * Math.pow(Math.max(0, diff), POWER);
    }
}
