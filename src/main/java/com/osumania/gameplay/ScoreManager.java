package com.osumania.gameplay;

public class ScoreManager {
    public int combo, maxCombo, judged;
    public long score;
    private final int[] counts = new int[Judgement.ALL.length];
    private long accPoints;   // accuracy weights, kept as an integer so 100% is exact
    private final double hpDrain;

    /** Health, 0..1. Starts full. The play screen ends the run when it reaches 0 (unless No Fail is on). */
    public double hp = 1.0;
    /** Set by the play screen when the run ended because HP ran out. A failed run grades as F. */
    public boolean failed;
    /** Score multiplier from the mods (1.0 = none). */
    public double multiplier = 1.0;
    /** True for runs that are not saved to the leaderboard (Auto). */
    public boolean unranked;
    /** Short names of the mods used, like "EZ HD". */
    public String mods = "";
    /** Timing of every note hit, for the results screen. */
    public final HitStats hits = new HitStats();
    /** Playback rate of the run (1.0 = normal, 1.5 = Double Time). Shown on the results screen. */
    public double rate = 1.0;

    public ScoreManager() {
        this(8);
    }

    /** @param hpDrain the chart's HP Drain value (0-10) */
    public ScoreManager(double hpDrain) {
        this.hpDrain = hpDrain;
    }

    public void register(Judgement j) {
        counts[j.ordinal()]++;
        judged++;
        hp = Math.max(0.0, Math.min(1.0, hp + j.hpChange(hpDrain)));
        accPoints += j.accuracyPoints();
        if (j.breaksCombo) {
            combo = 0;
        } else {
            combo++;
            maxCombo = Math.max(maxCombo, combo);
        }
        score += Math.round(j.points * (1.0 + Math.min(combo, 100) / 100.0) * multiplier);
    }

    public int count(Judgement j) {
        return counts[j.ordinal()];
    }

    /** osu!mania accuracy, 0-100: (300*MAX + 300*PERFECT + 200*GREAT + 100*GOOD + 50*BAD) / (300 * judgements). */
    public double accuracy() {
        if (judged == 0) return 100.0;
        if (accPoints == 300L * judged) return 100.0;
        return accPoints * 100.0 / (300.0 * judged);
    }

    /** True when every judgement so far was MARVELOUS or PERFECT. */
    public boolean perfect() {
        return judged > 0 && accPoints == 300L * judged;
    }

    public String grade() {
        if (failed) return "F";
        if (perfect()) return "SS";
        double a = accuracy();
        if (a > 95.0) return "S";
        if (a > 90.0) return "A";
        if (a > 80.0) return "B";
        if (a > 70.0) return "C";
        return "D";
    }
}
