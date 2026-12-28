package com.osumania.chart;

import java.util.ArrayList;
import java.util.List;

/** Turns the raw lines the parser read into {@link SourceObject}s: one normalised form for all three source modes. */
final class SourceAdapter {
    private SourceAdapter() {}

    static List<SourceObject> adapt(List<StdConverter.Obj> raw, List<TimingPoint> timing, double sliderMultiplier,
                                    SourceObject.Mode mode) {
        List<SourceObject> out = new ArrayList<>(raw.size());
        for (StdConverter.Obj o : raw) {
            long end = StdConverter.endOf(o, timing, sliderMultiplier);
            SourceObject.Kind kind = o.spinnerEnd >= 0 ? SourceObject.Kind.SPIN
                    : (o.slider ? SourceObject.Kind.LONG : SourceObject.Kind.TAP);
            double nx = clamp01(o.x / 512.0), ny = clamp01(o.y / 384.0);
            SourceObject.Colour colour = SourceObject.Colour.NONE;
            boolean big = false;
            switch (mode) {
                case TAIKO:   // only a drum side and a size: no position at all
                    nx = Double.NaN;
                    ny = Double.NaN;
                    colour = (o.hitSound & (2 | 8)) != 0 ? SourceObject.Colour.KAT : SourceObject.Colour.DON;
                    big = (o.hitSound & 4) != 0;
                    break;
                case CATCH:   // the catcher only moves sideways: the height means nothing
                    ny = 0.5;
                    break;
                default:
                    break;
            }
            out.add(new SourceObject(kind, nx, ny, o.time, end, colour, big, o.newCombo, o.hitSound,
                    new SourceObject.SampleInfo(o.normalSet, o.additionSet, o.index, o.volume, o.file)));
        }
        return out;
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
