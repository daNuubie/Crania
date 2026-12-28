package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TimingTextTest {
    @Test
    void timesCanBeTypedInThreeWays() {
        assertEquals(83450, TimingText.parseTime("1:23.450"));
        assertEquals(83000, TimingText.parseTime("1:23"));
        assertEquals(83450, TimingText.parseTime("83.45"));
        assertEquals(83450, TimingText.parseTime("83450"));
        assertEquals(0, TimingText.parseTime("0"));
        assertEquals(125000, TimingText.parseTime(" 2:05 "));
    }

    @Test
    void badTimesAreRejected() {
        assertEquals(-1, TimingText.parseTime(""));
        assertEquals(-1, TimingText.parseTime(":"));
        assertEquals(-1, TimingText.parseTime("1:"));
        assertEquals(-1, TimingText.parseTime("1:2:3"));
        assertEquals(-1, TimingText.parseTime("abc"));
        assertEquals(-1, TimingText.parseTime("1..2"));
        assertEquals(-1, TimingText.parseTime("-5"));
    }

    @Test
    void timeShowsAsMinutesSecondsAndMs() {
        assertEquals("1:23.450", TimingText.fmtTime(83450));
        assertEquals("0:00.005", TimingText.fmtTime(5));
        assertEquals(83450, TimingText.parseTime(TimingText.fmtTime(83450)));
    }

    @Test
    void bpmKeepsOnlyTheDecimalsItNeeds() {
        assertEquals("128.0", TimingText.fmtBpm(128));
        assertEquals("128.5", TimingText.fmtBpm(128.5));
        assertEquals("128.25", TimingText.fmtBpm(128.25));
        assertEquals(128.25, TimingText.parseNumber("128.25"), 0);
        assertTrue(Double.isNaN(TimingText.parseNumber("x")));
    }
}
