package com.osumania.gameplay;

/**
 * How a spam section is judged when it ends: the share of the needed presses that were made. Pure logic, no drawing.
 * Full marks need every press; half the presses is a GOOD; a few presses is a BAD; none is a MISS.
 */
public final class SpamJudge {
    private SpamJudge() {}

    public static Judgement judge(int hits, int required) {
        if (hits <= 0) return Judgement.MISS;
        double r = hits / (double) Math.max(1, required);
        if (r >= 1.0) return Judgement.MARVELOUS;
        if (r >= 0.85) return Judgement.PERFECT;
        if (r >= 0.65) return Judgement.GREAT;
        if (r >= 0.45) return Judgement.GOOD;
        if (r >= 0.15) return Judgement.BAD;
        return Judgement.MISS;
    }
}
