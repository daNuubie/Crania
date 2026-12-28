package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RateModTest {
    @AfterEach
    void reset() {
        Mods.clear();
    }

    @Test
    void rateSurvivesTheBitFieldAndShowsInTheSummary() {
        Mods.clear();
        Mods.setHidden(true);
        Mods.setRate(1.25);
        Mods.State s = Mods.current();
        Mods.clear();
        Mods.State back = Mods.State.fromBits(s.toBits());
        assertEquals(1.25, back.rate, 1e-9);
        assertTrue(back.hidden);
        assertEquals("HD DT 1.25x", back.summary());
        assertEquals(2, back.count());
    }

    @Test
    void oldReplaysHaveNormalSpeed() {
        assertEquals(1.0, Mods.State.fromBits(0).rate, 1e-9);
        assertEquals(1.0, Mods.State.fromBits(0x3FFF).rate, 1e-9);
        assertEquals("", Mods.State.fromBits(0).summary());
    }

    @Test
    void rateIsSnappedAndClamped() {
        Mods.setRate(0.1);
        assertEquals(0.5, Mods.rate, 1e-9);
        Mods.setRate(9);
        assertEquals(2.0, Mods.rate, 1e-9);
        Mods.setRate(1.07);
        assertEquals(1.05, Mods.rate, 1e-9);
        Mods.clear();
        assertEquals(1.0, Mods.rate, 1e-9);
    }

    @Test
    void scoreMultiplierFollowsTheSpeed() {
        assertEquals(1.0, Mods.rateMultiplier(1.0), 1e-9);
        assertEquals(1.12, Mods.rateMultiplier(1.5), 1e-9);
        assertEquals(0.7, Mods.rateMultiplier(0.75), 1e-9);
        assertTrue(Mods.rateMultiplier(0.5) >= 0.3);
    }
}
