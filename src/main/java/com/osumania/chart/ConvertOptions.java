package com.osumania.chart;

/**
 * Every number the converter can be tuned with. {@link #defaults()} is what the game uses.
 *
 * @param keys                 lanes to convert to (1..9); 0 = pick from the map (see {@link KeySelector})
 * @param holdBeatFraction     a long object becomes a hold only if it lasts this part of a beat or more ...
 * @param holdFloorMs          ... but never less than this many ms ...
 * @param holdCeilMs           ... and never needs more than this many ms (slow songs would otherwise want huge holds)
 * @param cooldownBeatFraction the same lane may not be used again within this part of a beat ...
 * @param cooldownFloorMs      ... clamped to at least this many ms (so very slow songs still allow repeats) ...
 * @param cooldownCeilMs       ... and at most this many ms
 * @param maxChord             biggest chord the accent model may make: 1 = none, 2 = jumps, 3 = hands, 4 = quads
 * @param chordBudget          at most this share of all events may become chords (0..1)
 */
record ConvertOptions(int keys, double holdBeatFraction, long holdFloorMs, long holdCeilMs,
                      double cooldownBeatFraction, long cooldownFloorMs, long cooldownCeilMs,
                      int maxChord, double chordBudget) {

    static ConvertOptions defaults() {
        return new ConvertOptions(0, 0.25, 100, 300, 1.0 / 3.0, 100, 220, 4, 0.30);
    }

    ConvertOptions withKeys(int k) {
        return new ConvertOptions(k, holdBeatFraction, holdFloorMs, holdCeilMs,
                cooldownBeatFraction, cooldownFloorMs, cooldownCeilMs, maxChord, chordBudget);
    }

    ConvertOptions withMaxChord(int m) {
        return new ConvertOptions(keys, holdBeatFraction, holdFloorMs, holdCeilMs,
                cooldownBeatFraction, cooldownFloorMs, cooldownCeilMs, m, chordBudget);
    }

    /** Same lane may not be hit again within this many ms (the anti-jack / anti-vibro rule), for a beat length. */
    long cooldownMs(double beatLen) {
        return clamp(Math.round(beatLen * cooldownBeatFraction), cooldownFloorMs, cooldownCeilMs);
    }

    /** Shortest long object (ms) that becomes a hold at this beat length; shorter ones are taps. */
    long minHoldMs(double beatLen) {
        return clamp(Math.round(beatLen * holdBeatFraction), holdFloorMs, holdCeilMs);
    }

    /** Breathing room (ms) after a hold ends before its lane takes a new note: the release must not touch the next hit. */
    long releaseGapMs(double beatLen) {
        return clamp(Math.round(beatLen / 8.0), 40, 90);
    }

    private static long clamp(long v, long lo, long hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
