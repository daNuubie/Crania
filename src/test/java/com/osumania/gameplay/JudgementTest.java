package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class JudgementTest {
    @Test
    void windowsAtOd8ManiaClassic() {
        assertEquals(16, Judgement.MARVELOUS.window(8, 0));
        assertEquals(40, Judgement.PERFECT.window(8, 0));
        assertEquals(73, Judgement.GREAT.window(8, 0));
        assertEquals(103, Judgement.GOOD.window(8, 0));
        assertEquals(127, Judgement.BAD.window(8, 0));
        assertEquals(164, Judgement.MISS.window(8, 0));
    }

    @Test
    void widerModesWidenOnlyTheTopTwoWindows() {
        assertEquals(24, Judgement.MARVELOUS.window(8, 1));
        assertEquals(52, Judgement.PERFECT.window(8, 1));
        assertEquals(Judgement.GREAT.window(8, 0), Judgement.GREAT.window(8, 2));
        assertEquals(Judgement.BAD.window(8, 0), Judgement.BAD.window(8, 2));
    }

    @Test
    void windowsNeverOverlapOrShrink() {
        for (int mode = 0; mode <= 2; mode++) {
            for (double od = 0; od <= 10; od += 0.5) {
                int prev = -1;
                for (Judgement j : Judgement.values()) {
                    int w = j.window(od, mode);
                    assertTrue(w >= prev, j + " window shrank at od=" + od + " mode=" + mode);
                    prev = w;
                }
            }
        }
    }

    @Test
    void fromDeltaPicksTheTightestJudgementAtEachEdge() {
        assertEquals(Judgement.MARVELOUS, Judgement.fromDelta(0, 8, 0));
        assertEquals(Judgement.MARVELOUS, Judgement.fromDelta(16, 8, 0));
        assertEquals(Judgement.PERFECT, Judgement.fromDelta(17, 8, 0));
        assertEquals(Judgement.PERFECT, Judgement.fromDelta(40, 8, 0));
        assertEquals(Judgement.GREAT, Judgement.fromDelta(41, 8, 0));
        assertEquals(Judgement.GOOD, Judgement.fromDelta(74, 8, 0));
        assertEquals(Judgement.BAD, Judgement.fromDelta(127, 8, 0));
    }

    @Test
    void holdForgivenessGrowsFromManiaClassicToFnf() {
        assertEquals(1.0, Judgement.holdForgiveness(0), 0.0);
        assertTrue(Judgement.holdForgiveness(1) > Judgement.holdForgiveness(0));
        assertTrue(Judgement.holdForgiveness(2) > Judgement.holdForgiveness(1));
        assertEquals(Judgement.holdForgiveness(0), Judgement.holdForgiveness(-5), 0.0);
        assertEquals(Judgement.holdForgiveness(2), Judgement.holdForgiveness(9), 0.0);
    }

    @Test
    void tooFarFromTheNoteIsNoJudgement() {
        assertNull(Judgement.fromDelta(128, 8, 0));
        assertNull(Judgement.fromDelta(1000, 8, 0));
    }
}
