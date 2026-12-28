package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScrollMapTest {
    private static List<TimingPoint> points(TimingPoint... tps) {
        List<TimingPoint> l = new ArrayList<>();
        for (TimingPoint t : tps) l.add(t);
        return l;
    }

    @Test
    void noSvMeansFlat() {
        ScrollMap m = new ScrollMap(points(new TimingPoint(0, 120)), true);
        assertTrue(m.isFlat());
        assertEquals(1234.0, m.pos(1234.0), 0.0);
        assertEquals(1.0, m.multiplierAt(5000), 0.0);
    }

    @Test
    void disabledMeansFlatEvenWithSvPoints() {
        TimingPoint bpm = new TimingPoint(0, 120);
        ScrollMap m = new ScrollMap(points(bpm, TimingPoint.sv(1000, 2.0, bpm)), false);
        assertTrue(m.isFlat());
        assertEquals(2000.0, m.pos(2000.0), 0.0);
    }

    @Test
    void doubleSpeedSectionAccumulatesPosition() {
        TimingPoint bpm = new TimingPoint(0, 120);
        ScrollMap m = new ScrollMap(points(bpm, TimingPoint.sv(1000, 2.0, bpm)), true);
        assertFalse(m.isFlat());
        assertEquals(500.0, m.pos(500), 1e-9);
        assertEquals(1000.0, m.pos(1000), 1e-9);
        assertEquals(3000.0, m.pos(2000), 1e-9);
        assertEquals(2.0, m.multiplierAt(1500), 1e-9);
    }

    @Test
    void redPointResetsSpeedToOne() {
        TimingPoint bpm = new TimingPoint(0, 120);
        ScrollMap m = new ScrollMap(points(bpm, TimingPoint.sv(1000, 2.0, bpm), new TimingPoint(3000, 120)), true);
        assertEquals(5000.0, m.pos(3000), 1e-9);
        assertEquals(6000.0, m.pos(4000), 1e-9);
        assertEquals(1.0, m.multiplierAt(4000), 1e-9);
    }

    @Test
    void multiplierIsClamped() {
        TimingPoint bpm = new TimingPoint(0, 120);
        ScrollMap m = new ScrollMap(points(bpm, TimingPoint.sv(1000, 50.0, bpm)), true);
        assertEquals(ScrollMap.MAX, m.multiplierAt(2000), 1e-9);
    }

    @Test
    void positionNeverGoesBackwards() {
        TimingPoint bpm = new TimingPoint(0, 120);
        ScrollMap m = new ScrollMap(points(bpm, TimingPoint.sv(500, 0.5, bpm), TimingPoint.sv(1500, 4.0, bpm),
                new TimingPoint(2500, 120)), true);
        double prev = m.pos(-100);
        for (int t = -90; t <= 5000; t += 10) {
            double p = m.pos(t);
            assertTrue(p >= prev, "pos went backwards at t=" + t);
            prev = p;
        }
    }

    // ---- notes that follow the BPM ----

    @Test
    void bpmScrollMakesFasterSectionsScrollFaster() {
        TimingPoint a = new TimingPoint(0, 120), b = new TimingPoint(1000, 240);
        ScrollMap m = new ScrollMap(points(a, b), true, true, 120);
        assertEquals(1.0, m.multiplierAt(500), 1e-9);
        assertEquals(2.0, m.multiplierAt(1500), 1e-9);
        assertEquals(3000.0, m.pos(2000), 1e-9);   // 1000 at 1x, then 1000 ms at 2x
    }

    @Test
    void bpmScrollOffLeavesTheScrollAlone() {
        TimingPoint a = new TimingPoint(0, 120), b = new TimingPoint(1000, 240);
        assertTrue(new ScrollMap(points(a, b), true, false, 120).isFlat());
    }

    @Test
    void svStacksOnTheBpmScaling() {
        TimingPoint a = new TimingPoint(0, 120), b = new TimingPoint(1000, 240);
        ScrollMap m = new ScrollMap(points(a, b, TimingPoint.sv(2000, 1.5, b)), true, true, 120);
        assertEquals(3.0, m.multiplierAt(2500), 1e-9);
    }

    @Test
    void svCanBeLeftOutOfTheEditorView() {
        TimingPoint a = new TimingPoint(0, 120);
        ScrollMap m = new ScrollMap(points(a, TimingPoint.sv(1000, 2.0, a)), false, true, 120);
        assertTrue(m.isFlat());
    }

    @Test
    void timeAtIsTheInverseOfPos() {
        TimingPoint a = new TimingPoint(0, 120), b = new TimingPoint(1000, 240), c = new TimingPoint(3000, 60);
        ScrollMap m = new ScrollMap(points(a, b, c), true, true, 120);
        for (double t = -500; t <= 6000; t += 137) assertEquals(t, m.timeAt(m.pos(t)), 1e-6);
    }

    @Test
    void theBaseBpmIsTheOneUsedForLongest() {
        List<TimingPoint> l = points(new TimingPoint(0, 60), new TimingPoint(1000, 180), new TimingPoint(5000, 120));
        assertEquals(180.0, ScrollMap.dominantBpm(l, 7000), 1e-9);
        assertEquals(120.0, ScrollMap.dominantBpm(l, 60000), 1e-9);
        assertEquals(0.0, ScrollMap.dominantBpm(points(), 1000), 0.0);
    }

    @Test
    void byBpmModeUsesTheBpmItselfEvenWithOneBpmPoint() {
        List<TimingPoint> l = points(new TimingPoint(0, 240));
        ScrollMap m = ScrollMap.forMode(l, true, ScrollMap.MODE_ABSOLUTE, 60000);
        assertFalse(m.isFlat());
        assertEquals(2.0, m.multiplierAt(1000), 1e-9);
        assertEquals(1.0, ScrollMap.forMode(points(new TimingPoint(0, 120)), true, ScrollMap.MODE_ABSOLUTE, 60000).multiplierAt(5), 1e-9);
    }

    @Test
    void withinTheSongModeIgnoresASingleBpm() {
        assertTrue(ScrollMap.forMode(points(new TimingPoint(0, 240)), true, ScrollMap.MODE_RELATIVE, 60000).isFlat());
    }

    @Test
    void offModeIsFlat() {
        assertTrue(ScrollMap.forMode(points(new TimingPoint(0, 240), new TimingPoint(5000, 90)), true, ScrollMap.MODE_OFF, 60000).isFlat());
    }

    @Test
    void theBaseBpmChoosesWhatScrollsAtOneTimes() {
        List<TimingPoint> l = points(new TimingPoint(0, 300));
        assertEquals(2.5, ScrollMap.forMode(l, true, ScrollMap.MODE_ABSOLUTE, 60000).multiplierAt(10), 1e-9);
        assertEquals(1.0, ScrollMap.forMode(l, true, ScrollMap.MODE_ABSOLUTE, 60000, 300).multiplierAt(10), 1e-9);
        assertEquals(1.25, ScrollMap.forMode(l, true, ScrollMap.MODE_ABSOLUTE, 60000, 240).multiplierAt(10), 1e-9);
    }
}
