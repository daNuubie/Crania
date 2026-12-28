package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.osumania.chart.SourceObject.Colour;
import com.osumania.chart.SourceObject.Kind;

class ManiaConverterTest {
    private static final ConvertOptions OPT = ConvertOptions.defaults();

    private static List<TimingPoint> bpm(double bpm) {
        List<TimingPoint> t = new ArrayList<>();
        t.add(new TimingPoint(0, bpm));
        return t;
    }

    private static SourceObject tap(double nx, long t) {
        return new SourceObject(Kind.TAP, nx, 0.5, t, t, Colour.NONE, false, false, 0, SourceObject.SampleInfo.NONE);
    }

    private static SourceObject tap(double nx, long t, int hitSound) {
        return new SourceObject(Kind.TAP, nx, 0.5, t, t, Colour.NONE, false, false, hitSound, SourceObject.SampleInfo.NONE);
    }

    private static SourceObject slider(double nx, long t, long end) {
        return new SourceObject(Kind.LONG, nx, 0.5, t, end, Colour.NONE, false, false, 0, SourceObject.SampleInfo.NONE);
    }

    private static SourceObject drum(Colour c, long t, boolean big) {
        return new SourceObject(Kind.TAP, Double.NaN, Double.NaN, t, t, c, big, false, big ? 4 : 0, SourceObject.SampleInfo.NONE);
    }

    private static List<Note> run(List<SourceObject> src, int keys, double bpm) {
        List<Note> n = ManiaConverter.convert(src, keys, bpm(bpm), OPT);
        n.sort(java.util.Comparator.comparingLong((Note a) -> a.time).thenComparingInt(a -> a.lane));
        return n;
    }

    // ---- 1. models and key counts ----

    @Test
    void explicitKeyCountWinsAndIsClamped() {
        List<SourceObject> s = List.of(tap(0.5, 1000));
        assertEquals(5, KeySelector.choose(s, 4, 5, SourceObject.Mode.STANDARD, OPT.withKeys(5)));
        assertEquals(9, KeySelector.choose(s, 4, 5, SourceObject.Mode.STANDARD, OPT.withKeys(40)));
        assertEquals(7, KeySelector.choose(s, 4, 5, SourceObject.Mode.STANDARD, OPT));   // few sliders: 7
    }

    @Test
    void denseMapsAreLiftedToSixKeysAndTaikoDefaultsToFour() {
        List<SourceObject> dense = new ArrayList<>();
        for (int i = 0; i < 40; i++) dense.add(slider(0.5, 1000 + i * 50L, 1000 + i * 50L + 30));   // mostly long: 4 or 5 keys
        assertTrue(KeySelector.peakPerSecond(dense) >= 12);
        assertTrue(KeySelector.choose(dense, 4, 3, SourceObject.Mode.STANDARD, OPT) >= 6);
        List<SourceObject> few = List.of(drum(Colour.DON, 1000, false), drum(Colour.KAT, 1500, false));
        assertEquals(4, KeySelector.choose(few, 4, 5, SourceObject.Mode.TAIKO, OPT));
    }

    @Test
    void xScalesToLaneSpace() {
        assertEquals(-0.5, KeySelector.scaleToLane(0, 4), 1e-9);
        assertEquals(3.5, KeySelector.scaleToLane(1, 4), 1e-9);
        assertEquals(1.5, KeySelector.scaleToLane(0.5, 4), 1e-9);
        assertEquals(3.5, KeySelector.scaleToLane(5, 4), 1e-9);   // out of range is clamped
    }

    // ---- 2. anti-jack, hands, patterns ----

    @Test
    void sameLaneIsNeverReusedInsideTheCooldown() {
        for (double bpm : new double[]{90, 140, 200, 260}) {
            List<SourceObject> s = new ArrayList<>();
            double gap = 60000.0 / bpm / 4;   // 16th notes, all on one spot: the worst case for jacks
            for (int i = 0; i < 80; i++) s.add(tap(0.5, 1000 + Math.round(i * gap)));
            List<Note> n = run(s, 4, bpm);
            long cooldown = OPT.cooldownMs(60000.0 / bpm);
            long[] last = new long[4];
            java.util.Arrays.fill(last, Long.MIN_VALUE / 4);
            int violations = 0;
            for (Note x : n) {
                if (x.time - last[x.lane] < cooldown) violations++;
                last[x.lane] = x.time;
            }
            // 4 lanes at 16ths of 260 BPM cannot always keep the cooldown; elsewhere it must hold exactly
            if (bpm <= 200) assertEquals(0, violations, "bpm " + bpm);
            else assertTrue(violations < n.size() / 4, "bpm " + bpm + " violations " + violations);
        }
    }

    @Test
    void aStreamOnOneSpotAlternatesInsteadOfJacking() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 24; i++) s.add(tap(0.5, 1000 + i * 125L));   // 8ths at 120 BPM... 16ths at 120 would be 125
        List<Note> n = run(s, 7, 120);
        for (int i = 1; i < n.size(); i++) assertNotEquals(n.get(i - 1).lane, n.get(i).lane);
        long distinct = n.stream().map(x -> x.lane).distinct().count();
        assertTrue(distinct >= 3, "should spread over several lanes, used " + distinct);
    }

    @Test
    void aSweepBecomesAStaircase() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 8; i++) s.add(tap(0.1 + i * 0.1, 1000 + i * 200L));   // left to right, 200 ms apart at 120 BPM
        List<Note> n = run(s, 7, 120);
        int steps = 0;
        for (int i = 1; i < n.size(); i++) if (n.get(i).lane - n.get(i - 1).lane == 1) steps++;
        assertTrue(steps >= 4, "expected mostly one-lane steps, got " + steps);
        PatternPlanner pp = new PatternPlanner();
        double d = Double.NaN;
        for (int i = 0; i < 4; i++) d = pp.plan(s.get(i), 500, 7, i, i - 1);
        assertEquals(PatternPlanner.Pattern.STAIRCASE, pp.last);
        assertEquals(4.0, d, 1e-9);
    }

    @Test
    void aLongSweepWalksBackAtTheEdgeInsteadOfBouncing() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 16; i++) s.add(tap(0.02 + i * 0.06, 1000 + i * 200L));   // one slow sweep across the screen
        List<Note> n = ManiaConverter.convert(s, 4, bpm(120), OPT.withMaxChord(1));
        n.sort(java.util.Comparator.comparingLong((Note a) -> a.time));
        int ones = 0;
        for (int i = 1; i < n.size(); i++) {
            assertNotEquals(n.get(i - 1).lane, n.get(i).lane);
            if (Math.abs(n.get(i).lane - n.get(i - 1).lane) == 1) ones++;
        }
        assertTrue(ones >= n.size() * 0.7, "mostly single steps: " + ones + " of " + n.size());
        boolean up = false, down = false;
        for (int i = 1; i < n.size(); i++) {
            int d = n.get(i).lane - n.get(i - 1).lane;
            up |= d > 0;
            down |= d < 0;
        }
        assertTrue(up && down, "the staircase turns round at an edge");
    }

    @Test
    void aBigLeapSwitchesHands() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 6; i++) s.add(tap(i % 2 == 0 ? 0.08 : 0.92, 1000 + i * 250L));   // far left <-> far right
        List<Note> n = ManiaConverter.convert(s, 4, bpm(120), OPT.withMaxChord(1));   // no chords: one note per leap
        n.sort(java.util.Comparator.comparingLong((Note a) -> a.time));
        for (int i = 1; i < n.size(); i++) {
            boolean leftA = n.get(i - 1).lane < 2, leftB = n.get(i).lane < 2;
            assertNotEquals(leftA, leftB, "leap " + i + " should change hand");
        }
        PatternPlanner pp = new PatternPlanner();
        pp.plan(s.get(0), 500, 4, -1, -1);
        pp.plan(s.get(1), 500, 4, 0, -1);
        assertEquals(PatternPlanner.Pattern.JUMP, pp.last);
    }

    @Test
    void hardAndEasySectionsDoNotLeaveOneHandTired() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 60; i++) s.add(tap(0.5, 1000 + i * 150L));
        List<Note> n = run(s, 6, 120);
        int run = 0, longest = 0, prevHand = -1;
        for (Note x : n) {
            int h = x.lane < 3 ? 0 : 1;
            run = h == prevHand ? run + 1 : 1;
            longest = Math.max(longest, run);
            prevHand = h;
        }
        assertTrue(longest <= 4, "longest single-hand run was " + longest);
    }

    // ---- 3. chords ----

    @Test
    void finishMakesAJumpAndFinishOnTheDownbeatMakesAHand() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 10; i++) s.add(tap(0.5, 100 + i * 300L));   // plain notes first, so the chord budget has room
        s.add(tap(0.5, 4250, 4));   // finish between beats (score 2): a jump
        s.add(tap(0.5, 8000, 4));   // finish on the first beat of a bar at 120 BPM (score 3.5): a hand
        List<Note> n = run(s, 6, 120);
        List<Note> jump = n.stream().filter(x -> x.time == 4250).toList();
        assertEquals(2, jump.size());
        assertNotEquals(jump.get(0).lane < 3, jump.get(1).lane < 3, "one note per hand");
        List<Note> hand = n.stream().filter(x -> x.time == 8000).toList();
        assertEquals(3, hand.size());
        int mask = 0;
        for (Note x : hand) mask |= 1 << x.lane;
        assertTrue(new LanePlacer(6).comfortable(mask));
    }

    @Test
    void chordsRespectTheHandSpanAndTheDensityLimit() {
        LanePlacer lp = new LanePlacer(8);
        assertTrue(lp.comfortable(0b00000111));    // three neighbours on one hand
        assertFalse(lp.comfortable(0b00001001));   // lanes 0 and 3 on one hand: a 4 lane stretch
        assertTrue(lp.comfortable(0b00010001));    // one note per hand
        assertEquals(1, AccentModel.densityCap(9, 4));
        assertEquals(2, AccentModel.densityCap(6, 4));
        assertEquals(4, AccentModel.densityCap(2, 4));
        assertEquals(1, AccentModel.sizeFor(1.9));
        assertEquals(2, AccentModel.sizeFor(2.0));
        assertEquals(3, AccentModel.sizeFor(3.5));
        assertEquals(4, AccentModel.sizeFor(5.0));
    }

    @Test
    void noChordIsEverAStretch() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 40; i++) s.add(tap(((i * 37) % 100) / 100.0, 1000 + i * 1000L, 4 | 8 | 2));   // strong accents
        for (int keys : new int[]{4, 6, 7, 8, 9}) {
            List<Note> n = run(s, keys, 120);
            LanePlacer lp = new LanePlacer(keys);
            java.util.Map<Long, Integer> masks = new java.util.HashMap<>();
            for (Note x : n) masks.merge(x.time, 1 << x.lane, (a, b) -> a | b);
            for (int m : masks.values()) assertTrue(lp.comfortable(m), keys + "K mask " + Integer.toBinaryString(m));
        }
    }

    @Test
    void chordsStayInsideTheBudget() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 100; i++) s.add(tap(0.5, 1000 + i * 700L, 4));   // every note is accented
        List<Note> n = run(s, 6, 120);
        long events = n.stream().map(x -> x.time).distinct().count();
        long chords = n.size() - events;
        assertTrue(chords <= 0.3 * events + 1, chords + " chords in " + events + " events");
        assertTrue(chords > 0);
    }

    @Test
    void stackedObjectsBecomeAChord() {
        List<SourceObject> s = List.of(tap(0.2, 1000), tap(0.8, 1000));
        List<Note> n = run(s, 4, 120);
        assertEquals(2, n.size());
        assertNotEquals(n.get(0).lane, n.get(1).lane);
    }

    // ---- 4. holds ----

    @Test
    void holdThresholdScalesWithTheBpm() {
        assertEquals(125, OPT.minHoldMs(500));    // 120 BPM: a quarter beat
        assertEquals(100, OPT.minHoldMs(250));    // 240 BPM: the floor
        assertEquals(250, OPT.minHoldMs(1000));   // 60 BPM: a quarter beat
        assertEquals(300, OPT.minHoldMs(4000));   // the ceiling
        List<SourceObject> s = List.of(slider(0.5, 1000, 1180));   // 180 ms
        assertTrue(run(s, 4, 120).get(0).isHold());
        assertFalse(run(s, 4, 60).get(0).isHold());   // slow song: 180 ms is under a quarter beat
    }

    @Test
    void aHeldLaneTakesNothingUntilReleasedPlusTheGap() {
        List<SourceObject> s = new ArrayList<>();
        s.add(slider(0.5, 1000, 3000));
        for (int i = 0; i < 12; i++) s.add(tap(0.5, 1200 + i * 150L));
        s.add(tap(0.5, 3010));
        List<Note> n = run(s, 6, 120);
        Note hold = n.stream().filter(Note::isHold).findFirst().orElseThrow();
        for (Note x : n) {
            if (x == hold || x.lane != hold.lane) continue;
            assertTrue(x.time < hold.time || x.time >= hold.endTime + OPT.releaseGapMs(500), "note at " + x.time + " in the held lane");
        }
    }

    @Test
    void aHandKeepsAFingerFree() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 6; i++) s.add(slider(0.1 + i * 0.15, 1000 + i * 20L, 4000));   // six long sliders at once
        List<Note> n = run(s, 6, 120);
        long holds = n.stream().filter(Note::isHold).count();
        assertTrue(holds <= 3, "at most half the lanes held, got " + holds);
        for (int h = 0; h < 2; h++) {
            final int hh = h;
            assertTrue(n.stream().filter(Note::isHold).filter(x -> (x.lane < 3 ? 0 : 1) == hh).count() <= 2);
        }
    }

    // ---- 5. taiko and catch ----

    @Test
    void taikoPutsDonInTheMiddleAndKatOutside() {
        assertEquals(0b0110, KeySelector.taikoGroup(Colour.DON, 4));
        assertEquals(0b1001, KeySelector.taikoGroup(Colour.KAT, 4));
        assertEquals(0b0011100, KeySelector.taikoGroup(Colour.DON, 7));
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 16; i++) s.add(drum(i % 4 == 3 ? Colour.KAT : Colour.DON, 1000 + i * 250L, false));
        List<Note> n = run(s, 4, 120);
        for (int i = 0; i < n.size(); i++) {
            boolean kat = i % 4 == 3;
            assertEquals(kat, n.get(i).lane == 0 || n.get(i).lane == 3, "note " + i);
        }
    }

    @Test
    void taikoRunsOfOneColourAlternateLanesAndHands() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 20; i++) s.add(drum(Colour.DON, 1000 + i * 250L, false));
        List<Note> n = run(s, 4, 120);
        for (int i = 1; i < n.size(); i++) assertNotEquals(n.get(i - 1).lane, n.get(i).lane);
        List<SourceObject> kats = new ArrayList<>();
        for (int i = 0; i < 20; i++) kats.add(drum(Colour.KAT, 1000 + i * 250L, false));
        List<Note> k = run(kats, 7, 120);
        assertTrue(k.stream().map(x -> x.lane).distinct().count() >= 3, "kat spreads over several lanes");
    }

    @Test
    void aBigTaikoNoteIsATwoHandedJumpOfTheSameColour() {
        List<SourceObject> s = List.of(drum(Colour.KAT, 1000, true));
        List<Note> n = run(s, 4, 120);
        assertEquals(2, n.size());
        assertEquals(0, n.get(0).lane);
        assertEquals(3, n.get(1).lane);
    }

    @Test
    void aCatcherStandingStillDoesNotSpamOneLane() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 40; i++) s.add(tap(0.5, 1000 + i * 100L));   // fruit after fruit on the same x
        List<Note> n = run(s, 5, 150);
        for (int i = 1; i < n.size(); i++) assertNotEquals(n.get(i - 1).lane, n.get(i).lane);
        int[] use = new int[5];
        for (Note x : n) use[x.lane]++;
        int max = 0;
        for (int u : use) max = Math.max(max, u);
        assertTrue(max <= n.size() * 0.5, "no lane carries more than half: " + java.util.Arrays.toString(use));
    }

    // ---- everything ----

    @Test
    void sameInputGivesTheSameChart() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 200; i++) s.add(tap(((i * 53) % 100) / 100.0, 1000 + i * 120L, (i % 7 == 0) ? 4 : 0));
        List<Note> a = run(s, 7, 150), b = run(s, 7, 150);
        assertEquals(a.size(), b.size());
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i).lane, b.get(i).lane);
            assertEquals(a.get(i).time, b.get(i).time);
        }
    }

    @Test
    void everyConvertedLaneIsInRangeForEveryKeyCount() {
        List<SourceObject> s = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            long t = 1000 + i * 90L;
            s.add(i % 17 == 0 ? slider((i % 10) / 10.0, t, t + 400) : tap(((i * 29) % 100) / 100.0, t, i % 9 == 0 ? 12 : 0));
        }
        for (int keys = 1; keys <= 9; keys++) {
            for (Note n : run(s, keys, 140)) assertTrue(n.lane >= 0 && n.lane < keys, keys + "K lane " + n.lane);
        }
    }

    @Test
    void convertWiresModeAndOptionsThrough() {
        Chart c = new Chart();
        c.od = 5;
        c.timing.add(new TimingPoint(0, 120));
        List<StdConverter.Obj> objs = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            StdConverter.Obj o = new StdConverter.Obj();
            o.x = 256;
            o.y = 192;
            o.time = 1000 + i * 250L;
            o.hitSound = i % 2 == 0 ? 0 : 2;   // whistle = kat
            objs.add(o);
        }
        StdConverter.convert(c, objs, 1.4, 4, SourceObject.Mode.TAIKO, ConvertOptions.defaults().withKeys(4));
        assertEquals(4, c.keys);
        assertTrue(c.converted);
        for (int i = 0; i < c.notes.size(); i++) {
            boolean kat = c.notes.get(i).lane == 0 || c.notes.get(i).lane == 3;
            assertEquals(i % 2 == 1, kat);
        }
    }
}
