package com.osumania.chart;

public class Note {
    public int lane;
    public final long time;     // ms
    public final long endTime;  // ms, -1 for tap notes

    // osu! hitsound data
    public int hitSound;        // flags: 2 whistle, 4 finish, 8 clap
    public int normalSet, additionSet, sampleIndex, volume;   // 0 = use the timing point
    public String sampleFile = "";

    public Note(int lane, long time) {
        this(lane, time, -1);
    }

    public Note(int lane, long time, long endTime) {
        this.lane = lane;
        this.time = time;
        this.endTime = endTime;
    }

    public boolean isHold() {
        return endTime > time;
    }

    /** A copy moved to a new time (keeps hold length and hitsounds). */
    public Note copyAt(long newTime) {
        long shift = newTime - time;
        Note n = new Note(lane, newTime, isHold() ? endTime + shift : -1);
        n.hitSound = hitSound;
        n.normalSet = normalSet;
        n.additionSet = additionSet;
        n.sampleIndex = sampleIndex;
        n.volume = volume;
        n.sampleFile = sampleFile;
        return n;
    }

    /** A tap note at the same time with the same hitsounds (what Hold Off turns a hold into). */
    public Note asTap() {
        Note n = new Note(lane, time, -1);
        n.hitSound = hitSound;
        n.normalSet = normalSet;
        n.additionSet = additionSet;
        n.sampleIndex = sampleIndex;
        n.volume = volume;
        n.sampleFile = sampleFile;
        return n;
    }
}
