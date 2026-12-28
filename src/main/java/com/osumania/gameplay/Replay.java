package com.osumania.gameplay;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/**
 * A recorded run: every key press and release with its song time, plus everything that changes how those inputs are
 * judged (mods, lane order, timing windows, ghost tapping, audio offset). Playing the inputs back through the same
 * judging code gives the same score, so the file holds inputs only, not results.
 *
 * Files live in replays/ next to the game. The leaderboard keeps the file name of each saved score's replay.
 */
public final class Replay {
    public static final String DIR = "replays/";
    private static final int MAGIC = 0x4F4D5231;   // "OMR1"
    /** File format version. 2 added {@link #judgeRules}. Version 1 files still load (judgeRules = 0, "legacy"). */
    private static final int VERSION = 2;
    /**
     * Version of the judging rules (hit windows, hold release, ghost tapping) this build plays back with. Raise it every
     * time a change could make an old replay score differently, so old replays can be told apart and flagged.
     * 1 = v0.14.4 rules (empty-lane presses never miss, ghost tapping mode also sets hold forgiveness).
     * 2 = a hold held through its end is judged MARVELOUS (it was PERFECT, so releasing a few ms early scored higher).
     */
    public static final int JUDGE_RULES = 2;
    private static final int MAX_EVENTS = 2_000_000;   // a sanity limit when reading a damaged file

    // what was played
    public String chartId = "", title = "", version = "";
    public int keys;
    public int noteCount;          // notes in the chart when recorded; a different count means the chart was edited

    // how it was judged
    public int modBits;
    public int[] laneMap = new int[0];   // chart lane -> screen lane (Mirror / Random)
    public int offsetMs;           // audio offset in settings when recorded
    public int windowMode;         // Settings.hitWindowMode when recorded
    public boolean ghostTapping = true;
    public int judgeRules = JUDGE_RULES;   // judging rules version when recorded; 0 = a version 1 file (before rules were tracked)

    // the result, only for showing in lists (the playback works it out again)
    public long when;
    public long score;
    public double accuracy;
    public int maxCombo;
    public String grade = "D";
    public boolean failed;

    private int[] times = new int[512];
    private byte[] codes = new byte[512];   // (lane << 1) | (down ? 1 : 0)
    private int size;

    /** Adds a key press (down) or release (up) at a song time in ms (the same clock the judging uses). */
    public void add(long timeMs, int lane, boolean down) {
        if (size >= MAX_EVENTS || lane < 0 || lane > 63) return;
        if (size == times.length) {
            times = Arrays.copyOf(times, size * 2);
            codes = Arrays.copyOf(codes, size * 2);
        }
        times[size] = (int) timeMs;
        codes[size] = (byte) ((lane << 1) | (down ? 1 : 0));
        size++;
    }

    public int size() {
        return size;
    }

    /** True when the judging rules have changed since this replay was recorded, so it may score a little differently. */
    public boolean isLegacy() {
        return judgeRules != JUDGE_RULES;
    }

    /** Checks that every event fits the chart's lane count; a damaged or mismatched file is rejected instead of crashing. */
    public boolean fitsKeys(int chartKeys) {
        for (int i = 0; i < size; i++) {
            if (laneAt(i) >= chartKeys) return false;
        }
        return true;
    }

    public long timeAt(int i) {
        return times[i];
    }

    public int laneAt(int i) {
        return (codes[i] & 0xFF) >> 1;
    }

    public boolean downAt(int i) {
        return (codes[i] & 1) != 0;
    }

    /** Copies the final numbers of a run into the header (for lists). */
    public void setResult(ScoreManager s, long whenMs) {
        when = whenMs;
        score = s.score;
        accuracy = s.accuracy();
        maxCombo = s.maxCombo;
        grade = s.grade();
        failed = s.failed;
    }

    // ---------------- file format ----------------

    public void write(OutputStream os) throws IOException {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(os));
        out.writeInt(MAGIC);
        out.writeInt(VERSION);
        out.writeUTF(chartId);
        out.writeUTF(title);
        out.writeUTF(version);
        out.writeInt(keys);
        out.writeInt(noteCount);
        out.writeInt(modBits);
        out.writeInt(laneMap.length);
        for (int l : laneMap) out.writeInt(l);
        out.writeInt(offsetMs);
        out.writeInt(windowMode);
        out.writeBoolean(ghostTapping);
        out.writeInt(judgeRules);
        out.writeLong(when);
        out.writeLong(score);
        out.writeDouble(accuracy);
        out.writeInt(maxCombo);
        out.writeUTF(grade);
        out.writeBoolean(failed);
        out.writeInt(size);
        for (int i = 0; i < size; i++) {
            out.writeInt(times[i]);
            out.writeByte(codes[i]);
        }
        out.flush();
    }

    public static Replay read(InputStream is) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(is));
        if (in.readInt() != MAGIC) throw new IOException("Not a replay file");
        int v = in.readInt();
        if (v < 1 || v > VERSION) throw new IOException("Unsupported replay version " + v);
        Replay r = new Replay();
        r.chartId = in.readUTF();
        r.title = in.readUTF();
        r.version = in.readUTF();
        r.keys = in.readInt();
        r.noteCount = in.readInt();
        r.modBits = in.readInt();
        int lanes = in.readInt();
        if (lanes < 0 || lanes > 64) throw new IOException("Bad lane map");
        if (r.keys < 1 || r.keys > 64) throw new IOException("Bad key count");
        r.laneMap = new int[lanes];
        for (int i = 0; i < lanes; i++) {
            r.laneMap[i] = in.readInt();
            if (r.laneMap[i] < 0 || r.laneMap[i] >= Math.max(lanes, r.keys)) throw new IOException("Bad lane map");
        }
        r.offsetMs = in.readInt();
        r.windowMode = in.readInt();
        r.ghostTapping = in.readBoolean();
        r.judgeRules = v >= 2 ? in.readInt() : 0;
        r.when = in.readLong();
        r.score = in.readLong();
        r.accuracy = in.readDouble();
        r.maxCombo = in.readInt();
        r.grade = in.readUTF();
        r.failed = in.readBoolean();
        int n = in.readInt();
        if (n < 0 || n > MAX_EVENTS) throw new IOException("Bad event count");
        r.times = new int[Math.max(16, n)];
        r.codes = new byte[Math.max(16, n)];
        for (int i = 0; i < n; i++) {
            r.times[i] = in.readInt();
            r.codes[i] = in.readByte();
        }
        r.size = n;
        return r;
    }

    // ---------------- files in replays/ ----------------

    /** Writes this replay to replays/ and returns its file name, or "" when it could not be saved. */
    public String save() {
        String stem = Integer.toHexString(chartId.hashCode()) + "_" + when;
        String name = stem + ".osr";
        for (int n = 2; Gdx.files.local(DIR + name).exists(); n++) name = stem + "_" + n + ".osr";   // never overwrite another replay
        try (OutputStream os = Gdx.files.local(DIR + name).write(false)) {
            write(os);
            return name;
        } catch (Exception e) {
            Gdx.app.error("Replay", "Could not save replay", e);
            return "";
        }
    }

    /** Reads a saved replay by file name, or null when the file is missing or damaged. */
    public static Replay load(String name) {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\")) return null;
        FileHandle f = Gdx.files.local(DIR + name);
        if (!f.exists()) return null;
        try (InputStream is = f.read()) {
            return read(is);
        } catch (Exception e) {
            Gdx.app.error("Replay", "Could not read replay " + name, e);
            return null;
        }
    }

    /** Deletes a saved replay file (used when its score drops off the leaderboard). */
    public static void delete(String name) {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\")) return;
        try {
            FileHandle f = Gdx.files.local(DIR + name);
            if (f.exists()) f.delete();
        } catch (Exception e) {
            Gdx.app.error("Replay", "Could not delete replay " + name, e);
        }
    }
}
