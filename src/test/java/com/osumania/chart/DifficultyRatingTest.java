package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class DifficultyRatingTest {
    private static List<Note> stream(int keys, double nps, double seconds) {
        List<Note> l = new ArrayList<>();
        int i = 0;
        for (double t = 0; t < seconds * 1000; t += 1000.0 / nps) l.add(new Note(i++ % keys, (long) t));
        return l;
    }

    @Test
    void faster_isHarder() {
        double slow = DifficultyRating.stars(stream(4, 4, 60), 4);
        double fast = DifficultyRating.stars(stream(4, 10, 60), 4);
        assertTrue(fast > slow + 1.0);
    }

    @Test
    void aSteadyStreamIsNearTheOldEstimate() {
        assertEquals(5.4, DifficultyRating.stars(stream(4, 8, 120), 4), 0.5);
    }

    @Test
    void jacksAreHarderThanTheSameSpeedAcrossLanes() {
        List<Note> jack = new ArrayList<>();
        for (double t = 0; t < 60000; t += 125) jack.add(new Note(0, (long) t));
        assertTrue(DifficultyRating.stars(jack, 4) > DifficultyRating.stars(stream(4, 8, 60), 4));
    }

    @Test
    void aHardSectionCountsAndTinyChartsAreSafe() {
        List<Note> mixed = stream(4, 3, 100);
        for (Note n : stream(4, 16, 8)) mixed.add(new Note(n.lane, n.time + 50000));
        assertTrue(DifficultyRating.stars(mixed, 4) > DifficultyRating.stars(stream(4, 3, 100), 4) + 2.0);
        assertEquals(0.0, DifficultyRating.stars(new ArrayList<>(), 4), 1e-9);
        List<Note> one = new ArrayList<>();
        one.add(new Note(0, 1000));
        assertEquals(0.0, DifficultyRating.stars(one, 4), 1e-9);
    }
}
