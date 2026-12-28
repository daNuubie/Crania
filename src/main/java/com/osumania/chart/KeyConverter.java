package com.osumania.chart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * The Key Convert mod: every chart is played with the key count you pick (1K to 9K). Always gives the same result
 * for the same chart and target, so a replay plays back the same way. No libGDX in here.
 *
 * Down (more keys than the target): each lane folds onto the lane at the same relative place. Notes that would land
 * on a busy lane move to the nearest free one; when every lane is busy the note is dropped, so wide chords get thinner.
 * Up (fewer keys than the target): the chart's lanes spread over the new lanes, and taps step to the lanes next to
 * theirs in a fixed 0, +1, -1, +2, -2 ... pattern (as far as the gap between two old lanes allows) so the lanes in
 * between get used. Holds stay on their own lane. A 1K chart spreads from the middle lane.
 *
 * {@link #LEGACY} is the old on/off version (5K and up play as 4K, 4K plays as 7K). Replays made with it still use it.
 */
public final class KeyConverter {
    public static final int MIN_KEYS = 1, MAX_KEYS = 9;
    /** Target value of the old Key Convert switch. Not offered on the Mods screen any more, but old replays carry it. */
    public static final int LEGACY = -1;
    public static final int DOWN_TO = 4, UP_TO = 7;

    private KeyConverter() {}

    /** Key count a chart with this many keys is played with under the old on/off Key Convert (unchanged for 1 to 3 keys). */
    public static int targetKeys(int keys) {
        if (keys >= 5) return DOWN_TO;
        if (keys == 4) return UP_TO;
        return keys;
    }

    /** The key count a chart with {@code from} keys is played with for a target (0 = off, {@link #LEGACY}, or 1 to 9). */
    public static int resolve(int from, int target) {
        if (target == LEGACY) return targetKeys(from);
        if (target < MIN_KEYS) return from;
        return Math.min(target, MAX_KEYS);
    }

    /** The old on/off conversion. */
    public static Chart convert(Chart src) {
        return convert(src, LEGACY);
    }

    /** How far a tap may step sideways when spreading {@code from} lanes over {@code to} lanes. */
    static int maxSideStep(int from, int to) {
        if (from <= 1) return Math.max(1, (to - 1) / 2);
        return Math.max(1, (to - 1) / (from - 1) / 2);
    }

    /** 0, +1, -1, +2, -2 ... up to the given step. */
    static int[] sideOffsets(int maxStep) {
        int[] r = new int[2 * maxStep + 1];
        for (int i = 1; i <= maxStep; i++) {
            r[2 * i - 1] = i;
            r[2 * i] = -i;
        }
        return r;
    }

    /** A converted copy, or the same chart when there is nothing to convert. The original is never changed. */
    public static Chart convert(Chart src, int target) {
        int from = src.keys, to = resolve(from, target);
        if (to == from) return src;

        Chart c = new Chart();
        c.spam.addAll(src.spam);   // sections cover every lane, so they carry over as they are
        c.title = src.title;
        c.artist = src.artist;
        c.version = src.version + " (" + to + "K)";
        c.creator = src.creator;
        c.audioFileName = src.audioFileName;
        c.audio = src.audio;
        c.backgroundFile = src.backgroundFile;
        c.background = src.background;
        c.titleUnicode = src.titleUnicode;
        c.artistUnicode = src.artistUnicode;
        c.songSource = src.songSource;
        c.tags = src.tags;
        c.videoFile = src.videoFile;
        c.videoOffsetMs = src.videoOffsetMs;
        c.video = src.video;
        c.source = src.source;
        c.bpm = src.bpm;
        c.od = src.od;
        c.hp = src.hp;
        c.converted = src.converted;
        c.keys = to;
        c.timing.addAll(src.timing);

        List<Note> sorted = new ArrayList<>(src.notes);
        sorted.sort(Comparator.comparingLong((Note n) -> n.time).thenComparingInt(n -> n.lane));

        int[] offsets = sideOffsets(maxSideStep(from, to));
        long[] busyUntil = new long[to];
        Arrays.fill(busyUntil, Long.MIN_VALUE);
        int taps = 0;
        for (Note n : sorted) {
            int lane;
            if (from > to) {
                lane = (int) ((long) n.lane * to / from);
            } else {
                lane = from == 1 ? (to - 1) / 2 : n.lane * (to - 1) / (from - 1);
                if (!n.isHold()) lane += offsets[taps++ % offsets.length];
            }
            lane = Math.max(0, Math.min(to - 1, lane));
            lane = StdConverter.freeLane(busyUntil, lane, n.time);
            if (lane < 0) continue;   // every lane is held right now: drop this note
            Note m = n.copyAt(n.time);
            m.lane = lane;
            c.notes.add(m);
            busyUntil[lane] = m.isHold() ? m.endTime : m.time;
        }
        c.sortNotes();
        return c;
    }
}
