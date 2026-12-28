package com.osumania.chart;

/** A timing point from a .osu file: either a BPM point (uninherited) or a sample/volume point. */
public class TimingPoint {
    public long time;
    public double bpm;
    public double beatLength;     // raw value from the file (negative for inherited points)
    public int meter = 4;
    public int sampleSet = 2;     // 1 normal, 2 soft, 3 drum
    public int sampleIndex = 0;
    public int volume = 60;
    public int effects = 0;
    public boolean uninherited = true;

    public TimingPoint(long time, double bpm) {
        this.time = time;
        this.bpm = bpm;
        this.beatLength = 60000.0 / bpm;
    }

    public TimingPoint(long time, double beatLength, int meter, int sampleSet, int sampleIndex,
                       int volume, boolean uninherited, int effects) {
        this.time = time;
        this.beatLength = beatLength;
        this.meter = meter;
        this.sampleSet = sampleSet;
        this.sampleIndex = sampleIndex;
        this.volume = volume;
        this.uninherited = uninherited;
        this.effects = effects;
        this.bpm = (uninherited && beatLength > 0) ? 60000.0 / beatLength : 0;
    }

    /** Smallest and largest scroll velocity multiplier the game allows. */
    public static final double SV_MIN = 0.1, SV_MAX = 10.0;

    /** A scroll velocity (inherited, "green") point: mult 1.0 = normal speed. */
    public static TimingPoint sv(long time, double mult, TimingPoint like) {
        TimingPoint t = new TimingPoint(time, -100.0, 4, 2, 0, 60, false, 0);
        if (like != null) {
            t.meter = like.meter;
            t.sampleSet = like.sampleSet;
            t.sampleIndex = like.sampleIndex;
            t.volume = like.volume;
        }
        t.setSvMultiplier(mult);
        return t;
    }

    /** Scroll velocity multiplier of an inherited point (1.0 for BPM points). */
    public double svMultiplier() {
        if (uninherited || beatLength >= 0) return 1.0;
        return Math.max(SV_MIN, Math.min(SV_MAX, -100.0 / beatLength));
    }

    public void setSvMultiplier(double mult) {
        double m = Math.max(SV_MIN, Math.min(SV_MAX, mult));
        uninherited = false;
        beatLength = -100.0 / m;
        bpm = 0;
    }

    /** True for a scroll velocity point (inherited, negative beat length). */
    public boolean isSv() {
        return !uninherited && beatLength < 0;
    }

    public double beatLengthMs() {
        return 60000.0 / bpm;
    }

    /** The value to write to a .osu file. */
    public double rawBeatLength() {
        return uninherited ? 60000.0 / bpm : beatLength;
    }
}
