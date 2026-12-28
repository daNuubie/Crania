package com.osumania.chart;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns an osu! standard map into a mania chart, the way osu! lets you play any standard map in mania.
 * No libGDX in here, so it can be tested on its own.
 *
 * This follows osu!'s idea, not its exact converter: the key count comes from the map's circle size, overall
 * difficulty and how many sliders and spinners it has; the lane starts from the object's x position, then the
 * placement rules in {@link ManiaConverter} shape it into playable patterns (anti-jack cooldown, hand balance,
 * stairs / trills / rolls, accent chords, BPM-scaled holds with column locking). Taiko and catch maps go through
 * the same pipeline. Scroll speed changes are removed (in standard they change slider speed, not how fast things scroll).
 */
final class StdConverter {
    /** A standard hit object as read from the file. */
    static final class Obj {
        int x, y, hitSound, normalSet, additionSet, index, volume;
        boolean newCombo;
        long time;
        long spinnerEnd = -1;
        boolean slider;
        int slides = 1;            // sliders: how many times the ball travels the path
        double length;             // sliders: path length in osu! pixels (one pass)
        String file = "";
    }

    private StdConverter() {}

    /** How many lanes the converted chart gets (4 to 7), from the map's own numbers. */
    static int keyCount(int objects, int slidersAndSpinners, double circleSize, double od) {
        int cs = (int) Math.round(circleSize);
        int odr = (int) Math.round(od);
        double pct = objects == 0 ? 0 : slidersAndSpinners / (double) objects;
        int keys;
        if (pct < 0.2) keys = 7;
        else if (pct < 0.3 || cs >= 5) keys = odr > 5 ? 7 : 6;
        else if (pct > 0.6) keys = odr > 4 ? 5 : 4;
        else keys = Math.max(4, Math.min(odr + 1, 7));
        return Math.max(4, Math.min(7, keys));
    }

    /** Length of the red (BPM) section at a time, in ms per beat. */
    static double beatLengthAt(List<TimingPoint> timing, long time) {
        TimingPoint cur = null, first = null;
        for (TimingPoint p : timing) {
            if (!p.uninherited || p.beatLength <= 0) continue;
            if (first == null) first = p;
            if (p.time <= time) cur = p;
        }
        if (cur == null) cur = first;
        return cur == null ? 500.0 : cur.beatLength;
    }

    /** Slider velocity multiplier at a time: the latest green point, reset to 1.0 by a later red point. */
    static double velocityAt(List<TimingPoint> timing, long time) {
        double m = 1.0;
        for (TimingPoint p : timing) {
            if (p.time > time) break;
            m = p.isSv() ? p.svMultiplier() : 1.0;
        }
        return m;
    }

    /** End time of an object (a slider's travel time, or the spinner's end). Equals its start for a circle. */
    static long endOf(Obj o, List<TimingPoint> timing, double sliderMultiplier) {
        if (o.spinnerEnd >= 0) return Math.max(o.time, o.spinnerEnd);
        if (!o.slider) return o.time;
        double perBeat = Math.max(0.01, sliderMultiplier) * 100.0 * velocityAt(timing, o.time);
        double ms = o.length * Math.max(1, o.slides) / perBeat * beatLengthAt(timing, o.time);
        return o.time + Math.round(ms);
    }

    /**
     * Fills c.notes and sets c.keys from standard objects. c.timing must already be sorted by time.
     * Marks the chart as converted. Same as {@link #convert(Chart, List, double, double, SourceObject.Mode, ConvertOptions)}
     * for a standard map with the default options.
     */
    static void convert(Chart c, List<Obj> objs, double sliderMultiplier, double circleSize) {
        convert(c, objs, sliderMultiplier, circleSize, SourceObject.Mode.STANDARD, ConvertOptions.defaults());
    }

    /** Converts a standard, taiko or catch map: normalise, choose the key count, place the notes (see {@link ManiaConverter}). */
    static void convert(Chart c, List<Obj> objs, double sliderMultiplier, double circleSize,
                        SourceObject.Mode mode, ConvertOptions opt) {
        // end times first, while the timing still has its speed changes (they set how long a slider lasts)
        List<SourceObject> source = SourceAdapter.adapt(objs, c.timing, sliderMultiplier, mode);

        // speed changes move sliders, not the scroll: flatten them (the points stay for hitsound volume and sets)
        for (TimingPoint tp : c.timing) if (tp.isSv()) tp.setSvMultiplier(1.0);

        List<SourceObject> sorted = new ArrayList<>(source);
        sorted.sort(java.util.Comparator.comparingLong(SourceObject::time));
        c.keys = KeySelector.choose(sorted, circleSize, c.od, mode, opt);
        c.notes.addAll(ManiaConverter.convert(sorted, c.keys, c.timing, opt));
        c.sortNotes();
        c.converted = true;
        c.version = c.version + " (converted)";
    }

    /** The wanted lane if it is free at that time, else the nearest free one (left first), else -1. */
    static int freeLane(long[] busyUntil, int want, long time) {
        for (int d = 0; d < busyUntil.length; d++) {
            int a = want - d, b = want + d;
            if (a >= 0 && busyUntil[a] < time) return a;
            if (b < busyUntil.length && busyUntil[b] < time) return b;
        }
        return -1;
    }
}
