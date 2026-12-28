package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.osumania.chart.Note;

class SkipGapsTest {
    private static List<Note> notes(long... times) {
        List<Note> l = new ArrayList<>();
        for (long t : times) l.add(new Note(0, t));
        return l;
    }

    @Test
    void longIntroCanBeSkippedFromTheStartIncludingTheLeadIn() {
        SkipGaps g = new SkipGaps(notes(10000, 10500), 0);
        assertEquals(1, g.count());
        assertEquals(8000, g.targetAt(-1500));
        assertEquals(8000, g.targetAt(3000));
    }

    @Test
    void shortIntroOffersNothing() {
        assertEquals(-1, new SkipGaps(notes(5000, 5500), 0).targetAt(0));
    }

    @Test
    void breakInTheMiddleIsOfferedAfterTheLastHitAndLandsTwoSecondsBefore() {
        SkipGaps g = new SkipGaps(notes(1000, 2000, 12000), 0);
        assertEquals(-1, g.targetAt(2100));      // too soon after the last note
        assertEquals(10000, g.targetAt(2700));
        assertEquals(10000, g.targetAt(8000));
    }

    @Test
    void notOfferedWhenTheJumpWouldBeTiny() {
        SkipGaps g = new SkipGaps(notes(1000, 2000, 12000), 0);
        assertEquals(-1, g.targetAt(9000));      // only 1 s to jump
        assertEquals(-1, g.targetAt(11000));
    }

    @Test
    void aHoldCountsAsBusyUntilItsEnd() {
        List<Note> l = new ArrayList<>();
        l.add(new Note(0, 1000, 9000));          // hold from 1 s to 9 s
        l.add(new Note(1, 12000));
        SkipGaps g = new SkipGaps(l, 0);
        assertEquals(0, g.count());              // 9 s -> 12 s is only 3 s
        assertEquals(-1, g.targetAt(5000));
    }

    @Test
    void noGapMeansNoSkipAndNoNotesAfterStartAreIgnored() {
        assertEquals(0, new SkipGaps(notes(0, 1000, 2000, 3000), 0).count());
        assertEquals(0, new SkipGaps(new ArrayList<>(), 0).count());
        SkipGaps g = new SkipGaps(notes(500, 20000), 15000);   // test play from 15 s: the early note is ignored
        assertEquals(0, g.count());
    }

    @Test
    void severalGapsAreFoundInOrder() {
        SkipGaps g = new SkipGaps(notes(8000, 9000, 20000, 21000, 40000), 0);
        assertEquals(3, g.count());
        assertEquals(6000, g.targetAt(0));
        assertEquals(18000, g.targetAt(10000));
        assertEquals(38000, g.targetAt(22000));
    }
}
