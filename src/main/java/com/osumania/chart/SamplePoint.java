package com.osumania.chart;

/** Hit sound settings from a timing line in a .osu file. set: 1 normal, 2 soft, 3 drum. */
public class SamplePoint {
    public final long time;
    public final int set;
    public final int index;
    public final int volume;

    public SamplePoint(long time, int set, int index, int volume) {
        this.time = time;
        this.set = set;
        this.index = index;
        this.volume = volume;
    }
}
