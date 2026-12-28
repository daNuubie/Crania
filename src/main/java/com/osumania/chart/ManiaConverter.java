package com.osumania.chart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The converter proper: source objects in, mania notes out. Same input always gives the same chart (no random
 * numbers; ties are broken by a fixed formula), which matters because scores and replays are stored per chart.
 *
 * For every moment in the song ("event": one object, or several stacked on the same time):
 *  1. {@link PatternPlanner} says which lane a stair, trill or roll would use;
 *  2. {@link AccentModel} says how big a chord the emphasis earns, and the density and budget limits trim it;
 *  3. {@link LanePlacer} picks each lane by cost: position, pattern, cooldown, hands, balance, held lanes;
 *  4. long objects become holds only when they last long enough for this BPM and the player has fingers free.
 */
final class ManiaConverter {
    private ManiaConverter() {}

    static List<Note> convert(List<SourceObject> source, int keys, List<TimingPoint> timing, ConvertOptions opt) {
        List<SourceObject> objs = new ArrayList<>(source);
        objs.sort(Comparator.comparingLong(SourceObject::time));   // stable: stacked objects keep their order

        LanePlacer lp = new LanePlacer(keys);
        PatternPlanner pp = new PatternPlanner();
        ArrayDeque<Long> lastSecond = new ArrayDeque<>();
        List<Note> out = new ArrayList<>();
        int events = 0, chordEvents = 0;
        SourceObject prev = null;
        int i = 0;
        while (i < objs.size()) {
            List<SourceObject> ev = new ArrayList<>();
            SourceObject first = objs.get(i);
            while (i < objs.size() && objs.get(i).time() - first.time() <= 3) ev.add(objs.get(i++));
            long t = first.time();

            TimingPoint red = redAt(timing, t);
            double beatLen = red == null || red.beatLength <= 0 ? 500.0 : red.beatLength;
            long cooldown = opt.cooldownMs(beatLen);
            long minHold = opt.minHoldMs(beatLen);
            long releaseGap = opt.releaseGapMs(beatLen);
            boolean streamy = prev != null && t - prev.time() <= beatLen * 0.5;

            while (!lastSecond.isEmpty() && t - lastSecond.peekFirst() > 1000) lastSecond.pollFirst();
            int density = lastSecond.size();

            double desired = pp.plan(first, beatLen, keys, lp.lastLane, lp.prevLane);

            // chord size: stacked objects are always kept; the accent model may add more to a plain tap
            int want = ev.size();
            if (first.kind() == SourceObject.Kind.TAP && ev.size() == 1) {
                int size = AccentModel.sizeFor(AccentModel.score(first, prev, red, beatLen));
                size = Math.min(size, Math.min(keys, AccentModel.densityCap(density, opt.maxChord())));
                boolean bigDrum = first.big() && first.colour() != SourceObject.Colour.NONE;   // a big taiko note is always two-handed
                boolean inBudget = bigDrum || chordEvents + 1 <= opt.chordBudget() * (events + 1) + 0.5;
                if (bigDrum) size = Math.max(size, Math.min(2, AccentModel.densityCap(density, opt.maxChord())));
                if (size > 1 && inBudget) want = size;
            }
            want = Math.min(want, keys);

            int chosen = 0, placed = 0, primary = -1;
            double[] extraWants = null;
            for (int k = 0; k < want; k++) {
                boolean extra = k >= ev.size();
                SourceObject s = extra ? first : ev.get(k);
                double target = extra ? Double.NaN : (s.hasSpatial() ? KeySelector.scaleToLane(s.nx(), keys) : Double.NaN);
                double wantLane = k == 0 ? desired : Double.NaN;
                if (extra && extraWants != null) wantLane = extraWants[k - ev.size()];
                int group = s.colour() == SourceObject.Colour.NONE ? (1 << keys) - 1 : KeySelector.taikoGroup(s.colour(), keys);
                int lane = lp.pick(t, target, wantLane, cooldown, streamy, chosen, group, want);
                if (lane < 0) {
                    if (k == 0) break;   // every lane is held: drop the event, like osu! does
                    continue;
                }
                if (k == 0) {
                    primary = lane;
                    extraWants = extraLanes(lane, keys);
                }
                chosen |= 1 << lane;
                boolean hold = !extra && s.kind() != SourceObject.Kind.TAP && s.duration() >= minHold
                        && lp.holdAllowed(s.time(), lane);
                Note n = hold ? new Note(lane, s.time(), s.end()) : new Note(lane, s.time());
                copySample(n, s);
                out.add(n);
                lp.commit(lane, s.time(), hold ? s.end() : -1, releaseGap);
                placed++;
            }
            if (primary < 0) continue;
            lp.endEvent(primary, placed);
            events++;
            if (placed > 1) chordEvents++;
            lastSecond.addLast(t);
            prev = first;
        }
        return out;
    }

    /** Lanes a chord adds to a first lane, in order: the other hand's mirror, the next finger inward, and its mirror. */
    static double[] extraLanes(int primary, int keys) {
        int mirror = keys - 1 - primary;
        int inward = primary < keys / 2 ? primary + 1 : primary - 1;
        inward = Math.max(0, Math.min(keys - 1, inward));
        return new double[]{mirror, inward, keys - 1 - inward};
    }

    private static void copySample(Note n, SourceObject s) {
        n.hitSound = s.hitSound();
        n.normalSet = s.sample().normalSet();
        n.additionSet = s.sample().additionSet();
        n.sampleIndex = s.sample().index();
        n.volume = s.sample().volume();
        n.sampleFile = s.sample().file();
    }

    /** The BPM (red) point in effect at a time; the first one before it; null with no timing at all. */
    static TimingPoint redAt(List<TimingPoint> timing, long t) {
        TimingPoint cur = null, first = null;
        for (TimingPoint p : timing) {
            if (!p.uninherited || p.beatLength <= 0) continue;
            if (first == null) first = p;
            if (p.time <= t) cur = p;
        }
        return cur != null ? cur : first;
    }
}
