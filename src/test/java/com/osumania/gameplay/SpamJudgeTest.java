package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SpamJudgeTest {
    @Test
    void shareOfPressesDecidesTheJudgement() {
        assertEquals(Judgement.MARVELOUS, SpamJudge.judge(20, 20));
        assertEquals(Judgement.MARVELOUS, SpamJudge.judge(50, 20));   // more than needed is fine
        assertEquals(Judgement.PERFECT, SpamJudge.judge(17, 20));
        assertEquals(Judgement.GREAT, SpamJudge.judge(13, 20));
        assertEquals(Judgement.GOOD, SpamJudge.judge(9, 20));
        assertEquals(Judgement.BAD, SpamJudge.judge(4, 20));
        assertEquals(Judgement.MISS, SpamJudge.judge(2, 20));
        assertEquals(Judgement.MISS, SpamJudge.judge(0, 20));
    }

    @Test
    void neverBelowOneRequiredPress() {
        assertEquals(Judgement.MARVELOUS, SpamJudge.judge(1, 0));
    }
}
