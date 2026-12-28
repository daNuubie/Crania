package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HitStatsTest {
    @Test
    void emptyStatsAreZero() {
        HitStats h = new HitStats();
        assertEquals(0, h.size());
        assertEquals(0.0, h.mean(), 1e-9);
        assertEquals(0.0, h.unstableRate(), 1e-9);
        assertArrayEquals(new int[]{0, 0}, h.range());
    }

    @Test
    void meanUnstableRateAndEarlyLate() {
        HitStats h = new HitStats();
        int[] errs = {-10, -10, 10, 10, 0};
        for (int i = 0; i < errs.length; i++) h.add(i * 500L, errs[i]);
        assertEquals(0.0, h.mean(), 1e-9);
        assertEquals(Math.sqrt(80.0) * 10.0, h.unstableRate(), 1e-9);   // variance (4 * 100) / 5 = 80
        assertEquals(2, h.early());
        assertEquals(2, h.late());
        assertArrayEquals(new int[]{-10, 10}, h.range());
    }

    @Test
    void histogramClampsToTheEnds() {
        HitStats h = new HitStats();
        h.add(0, -500);
        h.add(0, 500);
        h.add(0, 0);
        int[] bins = h.histogram(10, 100);
        assertEquals(1, bins[0]);
        assertEquals(1, bins[9]);
        assertEquals(3, java.util.Arrays.stream(bins).sum());
    }

    @Test
    void growsPastItsFirstSize() {
        HitStats h = new HitStats();
        for (int i = 0; i < 1000; i++) h.add(i, i % 7 - 3);
        assertEquals(1000, h.size());
        assertEquals(997 % 7 - 3, h.errorAt(997));
    }
}
