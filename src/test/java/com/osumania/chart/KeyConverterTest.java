package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class KeyConverterTest {
    private static Chart chart(int keys) {
        Chart c = new Chart();
        c.keys = keys;
        c.timing.add(new TimingPoint(0, 120));
        return c;
    }

    @Test
    void targetKeys() {
        assertEquals(4, KeyConverter.targetKeys(5));
        assertEquals(4, KeyConverter.targetKeys(7));
        assertEquals(7, KeyConverter.targetKeys(4));
        assertEquals(3, KeyConverter.targetKeys(3));
    }

    @Test
    void sevenKeyFoldsToFourAndKeepsHolds() {
        Chart c = chart(7);
        for (int i = 0; i < 7; i++) c.notes.add(new Note(i, 1000 + i * 500L));
        c.notes.add(new Note(6, 5000, 6000));
        Chart k = KeyConverter.convert(c);
        assertEquals(4, k.keys);
        assertEquals(8, k.notes.size());
        assertTrue(k.notes.get(7).isHold());
        assertEquals(6000, k.notes.get(7).endTime);
        for (Note n : k.notes) assertTrue(n.lane >= 0 && n.lane < 4);
        assertEquals(7, c.keys);   // the original is untouched
    }

    @Test
    void aWideChordIsThinnedNotStacked() {
        Chart c = chart(7);
        for (int i = 0; i < 7; i++) c.notes.add(new Note(i, 1000));
        Chart k = KeyConverter.convert(c);
        assertEquals(4, k.notes.size());
        Set<Integer> lanes = new HashSet<>();
        for (Note n : k.notes) lanes.add(n.lane);
        assertEquals(4, lanes.size());
    }

    @Test
    void fourKeySpreadsOverSevenLanes() {
        Chart c = chart(4);
        for (int i = 0; i < 40; i++) c.notes.add(new Note(i % 4, 1000 + i * 200L));
        Chart k = KeyConverter.convert(c);
        assertEquals(7, k.keys);
        assertEquals(40, k.notes.size());
        Set<Integer> lanes = new HashSet<>();
        for (Note n : k.notes) {
            assertTrue(n.lane >= 0 && n.lane < 7);
            lanes.add(n.lane);
        }
        assertEquals(7, lanes.size());
    }

    @Test
    void noNoteStartsInsideAHoldOnItsLane() {
        Chart c = chart(5);
        c.notes.add(new Note(0, 1000, 3000));
        c.notes.add(new Note(1, 1500));   // folds onto the same lane as the hold
        Chart k = KeyConverter.convert(c);
        assertEquals(2, k.notes.size());
        assertNotEquals(k.notes.get(0).lane, k.notes.get(1).lane);
    }

    @Test
    void sameChartSameResult() {
        Chart c = chart(4);
        for (int i = 0; i < 30; i++) c.notes.add(new Note(i % 4, 1000 + i * 150L));
        Chart a = KeyConverter.convert(c), b = KeyConverter.convert(c);
        for (int i = 0; i < a.notes.size(); i++) assertEquals(a.notes.get(i).lane, b.notes.get(i).lane);
    }

    @Test
    void chartsWithOtherKeyCountsAreLeftAlone() {
        Chart c = chart(3);
        assertSame(c, KeyConverter.convert(c));
    }

    // ---- Key Convert with a picked key count (1K to 9K) ----

    private static Chart busy(int keys) {
        Chart c = chart(keys);
        for (int i = 0; i < 60; i++) c.notes.add(new Note(i % keys, 1000 + i * 180L));
        c.notes.add(new Note(keys - 1, 20000, 21500));   // a hold on the last lane
        return c;
    }

    @Test
    void resolveGivesThePickedCount() {
        assertEquals(5, KeyConverter.resolve(7, 5));
        assertEquals(9, KeyConverter.resolve(4, 9));
        assertEquals(6, KeyConverter.resolve(6, 0));              // 0 = off
        assertEquals(KeyConverter.targetKeys(7), KeyConverter.resolve(7, KeyConverter.LEGACY));
        assertEquals(9, KeyConverter.resolve(4, 12));             // never above 9K
    }

    @Test
    void everyPickedCountComesOutWithThatManyLanesAndNoOverlap() {
        for (int from = 1; from <= 9; from++) {
            for (int to = 1; to <= 9; to++) {
                Chart k = KeyConverter.convert(busy(from), to);
                assertEquals(to, k.keys, from + "K -> " + to + "K");
                long[] busyUntil = new long[to];
                java.util.Arrays.fill(busyUntil, Long.MIN_VALUE);
                for (Note n : k.notes) {
                    assertTrue(n.lane >= 0 && n.lane < to, from + "K -> " + to + "K lane " + n.lane);
                    assertTrue(busyUntil[n.lane] < n.time, "note inside a hold, " + from + "K -> " + to + "K");
                    busyUntil[n.lane] = n.isHold() ? n.endTime : n.time;
                }
            }
        }
    }

    @Test
    void goingUpKeepsEveryNoteAndUsesTheNewLanes() {
        for (int to = 5; to <= 9; to++) {
            Chart c = busy(4);
            Chart k = KeyConverter.convert(c, to);
            assertEquals(c.notes.size(), k.notes.size(), "4K -> " + to + "K");
            Set<Integer> lanes = new HashSet<>();
            for (Note n : k.notes) lanes.add(n.lane);
            assertEquals(to, lanes.size(), "4K -> " + to + "K uses every lane");
        }
    }

    @Test
    void oneKeySpreadsFromTheMiddle() {
        Chart c = chart(1);
        for (int i = 0; i < 40; i++) c.notes.add(new Note(0, 1000 + i * 200L));
        Chart k = KeyConverter.convert(c, 9);
        assertEquals(40, k.notes.size());
        Set<Integer> lanes = new HashSet<>();
        for (Note n : k.notes) lanes.add(n.lane);
        assertEquals(9, lanes.size());
    }

    @Test
    void goingToOneKeyKeepsOneNoteAtATime() {
        Chart k = KeyConverter.convert(busy(7), 1);
        assertEquals(1, k.keys);
        long end = Long.MIN_VALUE;
        for (Note n : k.notes) {
            assertEquals(0, n.lane);
            assertTrue(n.time > end);
            end = n.isHold() ? n.endTime : n.time;
        }
        assertFalse(k.notes.isEmpty());
    }

    @Test
    void holdsStayHoldsWhenGoingUp() {
        Chart c = chart(4);
        c.notes.add(new Note(2, 1000, 2500));
        Chart k = KeyConverter.convert(c, 8);
        assertEquals(1, k.notes.size());
        assertTrue(k.notes.get(0).isHold());
        assertEquals(2500, k.notes.get(0).endTime);
    }

    @Test
    void pickingTheChartsOwnCountChangesNothing() {
        Chart c = busy(6);
        assertSame(c, KeyConverter.convert(c, 6));
        assertSame(c, KeyConverter.convert(c, 0));
    }

    @Test
    void theOldOnOffVersionIsUnchanged() {
        // 4K -> 7K used 0, +1, -1 steps; the picked version with the same counts must give the same lanes
        Chart c = busy(4);
        Chart old = KeyConverter.convert(c), picked = KeyConverter.convert(c, 7);
        assertEquals(old.notes.size(), picked.notes.size());
        for (int i = 0; i < old.notes.size(); i++) assertEquals(old.notes.get(i).lane, picked.notes.get(i).lane);
    }

    @Test
    void sideOffsets() {
        assertArrayEquals(new int[]{0, 1, -1}, KeyConverter.sideOffsets(1));
        assertArrayEquals(new int[]{0, 1, -1, 2, -2}, KeyConverter.sideOffsets(2));
        assertEquals(1, KeyConverter.maxSideStep(4, 7));
        assertEquals(4, KeyConverter.maxSideStep(1, 9));
    }
}
