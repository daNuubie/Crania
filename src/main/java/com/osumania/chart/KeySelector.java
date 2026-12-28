package com.osumania.chart;

import java.util.List;

/** Chooses how many lanes a converted chart gets, and turns a normalised x position into lane space. */
final class KeySelector {
    static final int MIN_KEYS = 1, MAX_KEYS = 9;

    private KeySelector() {}

    /**
     * An explicit {@link ConvertOptions#keys()} wins. Otherwise: taiko gets 4 (Don in the middle, Kat on the outside),
     * 6 when it is very dense; standard and catch use osu!'s own idea (circle size, overall difficulty, share of
     * sliders and spinners, see {@link StdConverter#keyCount}), and very dense maps are lifted to at least 6 lanes
     * so a stream does not have to cycle through four fingers.
     */
    static int choose(List<SourceObject> objs, double circleSize, double od, SourceObject.Mode mode, ConvertOptions opt) {
        if (opt.keys() > 0) return clamp(opt.keys());
        double peak = peakPerSecond(objs);
        if (mode == SourceObject.Mode.TAIKO) return peak >= 10 ? 6 : 4;
        int longOnes = 0;
        for (SourceObject o : objs) if (o.kind() != SourceObject.Kind.TAP) longOnes++;
        int keys = StdConverter.keyCount(objs.size(), longOnes, circleSize, od);
        if (peak >= 12 && keys < 6) keys = 6;
        return clamp(keys);
    }

    /** Where a normalised x (0..1) sits in lane units: 0.0 is the centre of the first lane, keys - 1 the centre of the last. */
    static double scaleToLane(double nx, int keys) {
        double n = Math.max(0, Math.min(1, nx));
        return n * keys - 0.5;
    }

    /** The most objects inside any 1000 ms window. Expects objects sorted by time. */
    static double peakPerSecond(List<SourceObject> sorted) {
        int best = 0, lo = 0;
        for (int hi = 0; hi < sorted.size(); hi++) {
            while (sorted.get(hi).time() - sorted.get(lo).time() >= 1000) lo++;
            best = Math.max(best, hi - lo + 1);
        }
        return best;
    }

    /**
     * Lanes a taiko colour lives on: Don in the middle, Kat on both outsides, so the two drums stay apart.
     * Bit i set = lane i. With 1 to 3 keys there is a single Don lane, with 4 two, and so on (see DON_COUNT).
     */
    static int taikoGroup(SourceObject.Colour colour, int keys) {
        int donCount = DON_COUNT[Math.max(1, Math.min(MAX_KEYS, keys))];
        int start = (keys - donCount) / 2;
        int don = 0;
        for (int l = start; l < start + donCount; l++) don |= 1 << l;
        int all = (1 << keys) - 1;
        if (colour == SourceObject.Colour.DON) return don;
        int kat = all & ~don;
        return kat == 0 ? all : kat;
    }

    private static final int[] DON_COUNT = {0, 1, 1, 1, 2, 3, 2, 3, 4, 3};

    private static int clamp(int k) {
        return Math.max(MIN_KEYS, Math.min(MAX_KEYS, k));
    }
}
