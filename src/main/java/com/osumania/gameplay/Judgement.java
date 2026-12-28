package com.osumania.gameplay;

import com.osumania.core.Settings;

public enum Judgement {
    MARVELOUS("MARVELOUS", 320, false),
    PERFECT  ("PERFECT",   300, false),
    GREAT    ("GREAT",     200, false),
    GOOD     ("GOOD",      100, false),
    BAD      ("BAD",        50, true),
    MISS     ("MISS",        0, true);

    /** Cached copy of {@link #values()}: values() clones the array on every call, and judging runs on every key press. */
    public static final Judgement[] ALL = values();

    public final String label;
    public final int points;
    public final boolean breaksCombo;

    Judgement(String label, int points, boolean breaksCombo) {
        this.label = label;
        this.points = points;
        this.breaksCombo = breaksCombo;
    }

    /** Weight in the accuracy formula: osu!mania counts MARVELOUS the same as PERFECT (300). */
    public int accuracyPoints() {
        return this == MARVELOUS ? 300 : points;
    }

    /**
     * HP change for this judgement, as a fraction of the full bar (1.0 = full).
     * Good hits refill a little; BAD and MISS drain more on charts with a high HP Drain value (0-10).
     */
    public double hpChange(double hpDrain) {
        double drain = 0.5 + Math.max(0, Math.min(10, hpDrain)) / 10.0;   // 0.5x (HP 0) to 1.5x (HP 10)
        switch (this) {
            case MARVELOUS: return 0.010;
            case PERFECT:   return 0.008;
            case GREAT:     return 0.004;
            case GOOD:      return 0.0;
            case BAD:       return -0.025 * drain;
            default:        return -0.050 * drain;
        }
    }

    /** Extra ms added to the MARVELOUS and PERFECT windows for each Settings.hitWindowMode (ManiaClassic, CraniaClassic, FNF). */
    private static final int[] MARVELOUS_BONUS = {0, 8, 14};
    private static final int[] PERFECT_BONUS   = {0, 12, 24};

    /**
     * Hit window (ms either side of the note) for a chart's Overall Difficulty, osu!mania style.
     * MARVELOUS and PERFECT are the tight ones, so they get a bonus in CraniaClassic and FNF mode. GREAT and below are
     * the plain osu!mania windows in every mode, and the bonus never lets PERFECT pass GREAT.
     */
    public int window(double od) {
        return window(od, Settings.hitWindowMode);
    }

    /** Same as {@link #window(double)} for an explicit timing-window mode (a replay uses the mode it was played with). */
    public int window(double od, int windowMode) {
        od = Math.max(0, Math.min(10, od));
        int mode = Math.max(0, Math.min(2, windowMode));
        switch (this) {
            case MARVELOUS: return 16 + MARVELOUS_BONUS[mode];
            case PERFECT:   return Math.min((int) (64 - 3 * od) + PERFECT_BONUS[mode], (int) (97 - 3 * od) - 4);
            case GREAT:     return (int) (97 - 3 * od);
            case GOOD:      return (int) (127 - 3 * od);
            case BAD:       return (int) (151 - 3 * od);
            default:        return (int) (188 - 3 * od);
        }
    }

    /**
     * How forgiving long note releases are for a ghost tapping mode (ManiaClassic, CraniaClassic, FNF). 1.0 = the release must be as
     * precise as a tap; 2.5 = a release can be 2.5 times as far from the end and still be judged the same.
     */
    public static double holdForgiveness(int windowMode) {
        switch (Math.max(0, Math.min(2, windowMode))) {
            case 0: return 1.0;
            case 1: return 1.6;
            default: return 2.5;
        }
    }

    /** Returns the judgement for a press, or null if the press is too far from the note. */
    public static Judgement fromDelta(long absDeltaMs, double od) {
        return fromDelta(absDeltaMs, od, Settings.hitWindowMode);
    }

    public static Judgement fromDelta(long absDeltaMs, double od, int windowMode) {
        for (Judgement j : ALL) {
            if (j == MISS) continue;
            if (absDeltaMs <= j.window(od, windowMode)) return j;
        }
        return null;
    }
}
