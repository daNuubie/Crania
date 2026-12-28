package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class StdConverterTest {
    private static StdConverter.Obj circle(int x, long t) {
        StdConverter.Obj o = new StdConverter.Obj();
        o.x = x;
        o.time = t;
        return o;
    }

    private static StdConverter.Obj slider(int x, long t, double length, int slides) {
        StdConverter.Obj o = circle(x, t);
        o.slider = true;
        o.length = length;
        o.slides = slides;
        return o;
    }

    private static Chart chart(double od) {
        Chart c = new Chart();
        c.od = od;
        c.timing.add(new TimingPoint(0, 120));   // 500 ms per beat
        return c;
    }

    @Test
    void keyCountFollowsTheOsuRules() {
        assertEquals(7, StdConverter.keyCount(100, 10, 4, 5));   // few sliders: 7 keys
        assertEquals(6, StdConverter.keyCount(100, 25, 4, 5));   // some sliders, low OD
        assertEquals(7, StdConverter.keyCount(100, 25, 4, 8));   // some sliders, high OD
        assertEquals(4, StdConverter.keyCount(100, 70, 4, 3));   // mostly sliders, low OD
        assertEquals(5, StdConverter.keyCount(100, 70, 4, 6));   // mostly sliders, higher OD
        assertEquals(6, StdConverter.keyCount(100, 40, 4, 5));   // in between: OD + 1
        assertEquals(4, StdConverter.keyCount(0, 0, 4, 0) == 7 ? 4 : 0);   // no objects: still in range
    }

    @Test
    void circlesGoToTheLaneUnderTheirX() {
        Chart c = chart(5);
        List<StdConverter.Obj> o = new ArrayList<>();
        o.add(circle(10, 1000));
        o.add(circle(500, 2000));
        StdConverter.convert(c, o, 1.4, 4);
        assertEquals(7, c.keys);
        assertEquals(0, c.notes.get(0).lane);
        assertEquals(6, c.notes.get(1).lane);
        assertTrue(c.converted);
        assertTrue(c.version.endsWith("(converted)"));
    }

    @Test
    void sliderBecomesAHoldWithItsTravelTime() {
        Chart c = chart(5);
        List<StdConverter.Obj> o = new ArrayList<>();
        o.add(slider(100, 1000, 140, 1));   // 140 px at 1.4 * 100 px per beat = 1 beat = 500 ms
        o.add(slider(300, 3000, 140, 2));   // two passes = 1000 ms
        StdConverter.convert(c, o, 1.4, 4);
        assertTrue(c.notes.get(0).isHold());
        assertEquals(1500, c.notes.get(0).endTime);
        assertEquals(4000, c.notes.get(1).endTime);
    }

    @Test
    void greenLinesChangeSliderLengthButNotTheScroll() {
        Chart c = chart(5);
        c.timing.add(TimingPoint.sv(500, 2.0, null));   // 2x slider velocity
        List<StdConverter.Obj> o = new ArrayList<>();
        o.add(slider(100, 1000, 140, 1));
        StdConverter.convert(c, o, 1.4, 4);
        assertEquals(1250, c.notes.get(0).endTime);                  // half the time at 2x
        assertTrue(new ScrollMap(c.timing, true).isFlat());          // scroll speed stays constant
    }

    @Test
    void shortSlidersAndSpinnersHandling() {
        Chart c = chart(5);
        List<StdConverter.Obj> o = new ArrayList<>();
        o.add(slider(100, 1000, 10, 1));    // about 36 ms: a tap
        StdConverter.Obj sp = circle(256, 3000);
        sp.spinnerEnd = 5000;
        o.add(sp);
        StdConverter.convert(c, o, 1.4, 4);
        assertFalse(c.notes.get(0).isHold());
        assertTrue(c.notes.get(1).isHold());
        assertEquals(5000, c.notes.get(1).endTime);
    }

    @Test
    void quickRepeatsInOneLaneAreSpreadOut() {
        Chart c = chart(5);
        List<StdConverter.Obj> o = new ArrayList<>();
        for (int i = 0; i < 6; i++) o.add(circle(256, 1000 + i * 100L));   // a stream on one spot
        StdConverter.convert(c, o, 1.4, 4);
        for (int i = 1; i < c.notes.size(); i++) assertNotEquals(c.notes.get(i - 1).lane, c.notes.get(i).lane);
    }

    @Test
    void aNoteNeverStartsInsideAHoldOnItsLane() {
        Chart c = chart(5);
        List<StdConverter.Obj> o = new ArrayList<>();
        o.add(slider(256, 1000, 280, 1));   // 1000 ms hold
        o.add(circle(256, 1200));
        StdConverter.convert(c, o, 1.4, 4);
        assertEquals(2, c.notes.size());
        Note hold = c.notes.get(0), tap = c.notes.get(1);
        assertNotEquals(hold.lane, tap.lane);
    }

    @Test
    void everyLaneIsInRange() {
        Chart c = chart(5);
        List<StdConverter.Obj> o = new ArrayList<>();
        for (int x = -20; x <= 540; x += 20) o.add(circle(x, 1000 + x * 10L + 300));
        StdConverter.convert(c, o, 1.4, 4);
        for (Note n : c.notes) assertTrue(n.lane >= 0 && n.lane < c.keys);
    }
}
