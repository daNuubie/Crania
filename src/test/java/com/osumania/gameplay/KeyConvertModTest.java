package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class KeyConvertModTest {
    @Test
    void aPickedKeyCountSurvivesTheBitFieldAndScoresLess() {
        for (int k = 1; k <= 9; k++) {
            Mods.clear();
            Mods.setKeyTarget(k);
            Mods.State s = Mods.current();
            Mods.clear();
            Mods.State back = Mods.State.fromBits(s.toBits());
            assertEquals(k, back.keyTarget);
            assertTrue(back.convertsKeys());
            assertEquals("KC" + k, s.summary());
            assertEquals(0.9, s.multiplier(), 1e-9);
        }
        assertEquals(0, Mods.State.fromBits(0).keyTarget);
        assertFalse(Mods.State.fromBits(0).convertsKeys());
    }

    @Test
    void offIsTheDefaultAndClearTurnsItOff() {
        Mods.clear();
        assertEquals(0, Mods.keyTarget);
        assertFalse(Mods.any());
        Mods.setKeyTarget(5);
        assertTrue(Mods.any());
        Mods.clear();
        assertEquals(0, Mods.keyTarget);
    }

    @Test
    void theTargetIsKeptInRange() {
        Mods.clear();
        Mods.setKeyTarget(12);
        assertEquals(9, Mods.keyTarget);
        Mods.setKeyTarget(-3);
        assertEquals(0, Mods.keyTarget);
        Mods.clear();
    }

    @Test
    void itSitsNextToSpeedAndOtherModsInTheBitField() {
        Mods.clear();
        Mods.setHidden(true);
        Mods.setRate(1.5);
        Mods.setKeyTarget(6);
        Mods.State s = Mods.current();
        Mods.clear();
        Mods.State b = Mods.State.fromBits(s.toBits());
        assertTrue(b.hidden);
        assertEquals(1.5, b.rate, 1e-9);
        assertEquals(6, b.keyTarget);
        assertEquals(3, b.count());
    }

    @Test
    void replaysFromTheOldOnOffSwitchStillConvertTheOldWay() {
        int oldBits = 1 << 13;   // the old keyConvert flag, no target bits
        Mods.State s = Mods.State.fromBits(oldBits);
        assertEquals(-1, s.keyTarget);
        assertTrue(s.convertsKeys());
        assertEquals("KC", s.summary());
        assertEquals(0.9, s.multiplier(), 1e-9);
        assertEquals(oldBits, s.toBits());
    }
}
