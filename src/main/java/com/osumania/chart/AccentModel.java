package com.osumania.chart;

/**
 * Scores how much musical emphasis a hit object carries and turns the score into a chord size.
 * The score adds up: a finish hitsound (+2), a clap (+1), a whistle (+0.5), the first beat of a bar (+1.5),
 * another beat (+0.5), a new combo (+0.5), and a big leap on screen within a beat (+1 to +2).
 * Score 2 makes a jump (2 notes), 3.5 a hand (3 notes), 5 a quad (4 notes).
 */
final class AccentModel {
    static final double JUMP_AT = 2.0, HAND_AT = 3.5, QUAD_AT = 5.0;
    /** A note this close (ms) to a beat line counts as being on the beat. */
    static final double ON_BEAT_MS = 25;
    /** Screen distance from which a leap adds to the score. */
    static final double LEAP_DIST = 0.45;

    private AccentModel() {}

    static double score(SourceObject o, SourceObject prev, TimingPoint red, double beatLen) {
        double a = 0;
        if (o.finish() || o.big()) a += 2.0;
        if (o.clap()) a += 1.0;
        if (o.whistle()) a += 0.5;
        if (o.newCombo()) a += 0.5;
        if (red != null && beatLen > 0) {
            double beats = (o.time() - red.time) / beatLen;
            double nearest = Math.rint(beats);
            if (Math.abs(beats - nearest) * beatLen <= ON_BEAT_MS) {
                int idx = (int) Math.floorMod((long) nearest, (long) Math.max(1, red.meter));
                a += idx == 0 ? 1.5 : 0.5;
            }
        }
        if (prev != null && prev.hasSpatial() && o.hasSpatial()) {
            long gap = o.time() - prev.time();
            double d = Math.hypot(o.nx() - prev.nx(), (o.ny() - prev.ny()) * 0.75);
            if (gap > 0 && gap <= beatLen && d >= LEAP_DIST) a += 1.0 + Math.min(1.0, (d - LEAP_DIST) * 2);
        }
        return a;
    }

    /** Chord size a score earns, before any limit: 1 (single), 2, 3 or 4. */
    static int sizeFor(double score) {
        if (score >= QUAD_AT) return 4;
        if (score >= HAND_AT) return 3;
        if (score >= JUMP_AT) return 2;
        return 1;
    }

    /** Biggest chord the local note density allows: none in dense streams, jumps only in busy ones. */
    static int densityCap(int eventsInLastSecond, int maxChord) {
        if (eventsInLastSecond >= 9) return 1;
        if (eventsInLastSecond >= 6) return Math.min(2, maxChord);
        return maxChord;
    }
}
