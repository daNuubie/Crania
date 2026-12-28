package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ScoreManagerTest {
    @Test
    void allMarvelousAndPerfectIsExactly100AndSS() {
        ScoreManager s = new ScoreManager(8);
        for (int i = 0; i < 100; i++) s.register(i % 2 == 0 ? Judgement.MARVELOUS : Judgement.PERFECT);
        assertEquals(100.0, s.accuracy(), 0.0);
        assertTrue(s.perfect());
        assertEquals("SS", s.grade());
    }

    @Test
    void accuracyFollowsTheOsuManiaFormula() {
        ScoreManager s = new ScoreManager(8);
        for (int i = 0; i < 9; i++) s.register(Judgement.PERFECT);
        s.register(Judgement.GOOD);
        assertEquals((9 * 300 + 100) * 100.0 / 3000.0, s.accuracy(), 1e-9);
        assertEquals("A", s.grade());
        assertFalse(s.perfect());
    }

    @Test
    void missAndBadBreakComboAndMaxComboIsKept() {
        ScoreManager s = new ScoreManager(8);
        s.register(Judgement.PERFECT);
        s.register(Judgement.GREAT);
        s.register(Judgement.GOOD);
        s.register(Judgement.MISS);
        s.register(Judgement.PERFECT);
        assertEquals(1, s.combo);
        assertEquals(3, s.maxCombo);
        s.register(Judgement.BAD);
        assertEquals(0, s.combo);
        assertEquals(3, s.maxCombo);
    }

    @Test
    void counts() {
        ScoreManager s = new ScoreManager(8);
        s.register(Judgement.PERFECT);
        s.register(Judgement.PERFECT);
        s.register(Judgement.MISS);
        assertEquals(2, s.count(Judgement.PERFECT));
        assertEquals(1, s.count(Judgement.MISS));
        assertEquals(0, s.count(Judgement.GREAT));
        assertEquals(3, s.judged);
    }

    @Test
    void firstHitScoreUsesTheComboAlreadyIncludingIt() {
        ScoreManager s = new ScoreManager(8);
        s.register(Judgement.PERFECT);
        assertEquals(303, s.score);
    }

    @Test
    void multiplierScalesScore() {
        ScoreManager s = new ScoreManager(8);
        s.multiplier = 0.5;
        s.register(Judgement.PERFECT);
        assertEquals(Math.round(300 * 1.01 * 0.5), s.score);
    }

    @Test
    void hpDrainsOnMissAndStaysInRange() {
        ScoreManager s = new ScoreManager(8);
        s.register(Judgement.MISS);
        assertEquals(1.0 - 0.05 * 1.3, s.hp, 1e-9);
        for (int i = 0; i < 100; i++) s.register(Judgement.PERFECT);
        assertEquals(1.0, s.hp, 0.0);
        for (int i = 0; i < 100; i++) s.register(Judgement.MISS);
        assertEquals(0.0, s.hp, 0.0);
    }

    @Test
    void failedRunGradesF() {
        ScoreManager s = new ScoreManager(8);
        s.register(Judgement.PERFECT);
        s.failed = true;
        assertEquals("F", s.grade());
    }
}
