package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ScrollSpeedTest {
    @Test
    void theEndsOfTheRange() {
        assertEquals(0.25, ScrollSpeed.multiplier(ScrollSpeed.MIN), 1e-6);
        assertEquals(1.0, ScrollSpeed.multiplier(ScrollSpeed.DEFAULT), 1e-6);
        assertEquals(7.0, ScrollSpeed.multiplier(ScrollSpeed.MAX), 1e-6);
        assertEquals(200, ScrollSpeed.pxPerSec(ScrollSpeed.MIN), 1e-3);
        assertEquals(800, ScrollSpeed.pxPerSec(ScrollSpeed.DEFAULT), 1e-3);
        assertEquals(2800, ScrollSpeed.pxPerSec(ScrollSpeed.MAX), 1e-3);
    }

    @Test
    void fasterSettingsAlwaysScrollFaster() {
        float prev = -1;
        for (int u = ScrollSpeed.MIN; u <= ScrollSpeed.MAX; u++) {
            float px = ScrollSpeed.pxPerSec(u);
            assertTrue(px > prev, "step " + u);
            prev = px;
        }
    }

    @Test
    void oldSettingsKeepTheirOnScreenSpeed() {
        for (int u = ScrollSpeed.MIN; u <= ScrollSpeed.MAX; u++) assertEquals(u, ScrollSpeed.fromPx(ScrollSpeed.pxPerSec(u)));
        assertEquals(ScrollSpeed.MAX, ScrollSpeed.fromPx(99999));
        assertEquals(ScrollSpeed.MIN, ScrollSpeed.fromPx(10));
        assertEquals(20, ScrollSpeed.fromPx(800));
    }

    @Test
    void labels() {
        assertEquals("0.25x", ScrollSpeed.label(5));
        assertEquals("1.00x", ScrollSpeed.label(20));
        assertEquals("3.50x", ScrollSpeed.label(70));
    }
}
