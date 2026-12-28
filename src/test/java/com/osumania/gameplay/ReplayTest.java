package com.osumania.gameplay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import org.junit.jupiter.api.Test;

/** The replay file format: write then read gives the same run, old files still load, damaged files are refused. */
class ReplayTest {

    private static Replay sample() {
        Replay r = new Replay();
        r.chartId = "song|4K";
        r.title = "Song";
        r.version = "4K Hard";
        r.keys = 4;
        r.noteCount = 120;
        r.modBits = 5;
        r.laneMap = new int[]{3, 2, 1, 0};
        r.offsetMs = -12;
        r.windowMode = 1;
        r.when = 1_700_000_000_000L;
        r.score = 912_345;
        r.accuracy = 97.25;
        r.maxCombo = 88;
        r.grade = "S";
        r.add(1000, 0, true);
        r.add(1040, 0, false);
        r.add(1500, 3, true);
        r.add(2600, 3, false);
        return r;
    }

    private static byte[] bytes(Replay r) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        r.write(out);
        return out.toByteArray();
    }

    @Test
    void roundTripKeepsEverything() throws IOException {
        Replay a = sample();
        Replay b = Replay.read(new ByteArrayInputStream(bytes(a)));
        assertEquals(a.chartId, b.chartId);
        assertEquals(a.title, b.title);
        assertEquals(a.version, b.version);
        assertEquals(a.keys, b.keys);
        assertEquals(a.noteCount, b.noteCount);
        assertEquals(a.modBits, b.modBits);
        assertArrayEquals(a.laneMap, b.laneMap);
        assertEquals(a.offsetMs, b.offsetMs);
        assertEquals(a.windowMode, b.windowMode);
        assertEquals(a.when, b.when);
        assertEquals(a.score, b.score);
        assertEquals(a.accuracy, b.accuracy, 0.0);
        assertEquals(a.maxCombo, b.maxCombo);
        assertEquals(a.grade, b.grade);
        assertEquals(a.size(), b.size());
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.timeAt(i), b.timeAt(i));
            assertEquals(a.laneAt(i), b.laneAt(i));
            assertEquals(a.downAt(i), b.downAt(i));
        }
    }

    @Test
    void newReplayUsesCurrentRules() throws IOException {
        Replay b = Replay.read(new ByteArrayInputStream(bytes(sample())));
        assertEquals(Replay.JUDGE_RULES, b.judgeRules);
        assertFalse(b.isLegacy());
    }

    @Test
    void versionOneFileLoadsAsLegacy() throws IOException {
        // the old layout: no judging rules field
        Replay a = sample();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bo);
        out.writeInt(0x4F4D5231);
        out.writeInt(1);
        out.writeUTF(a.chartId);
        out.writeUTF(a.title);
        out.writeUTF(a.version);
        out.writeInt(a.keys);
        out.writeInt(a.noteCount);
        out.writeInt(a.modBits);
        out.writeInt(a.laneMap.length);
        for (int l : a.laneMap) out.writeInt(l);
        out.writeInt(a.offsetMs);
        out.writeInt(a.windowMode);
        out.writeBoolean(true);
        out.writeLong(a.when);
        out.writeLong(a.score);
        out.writeDouble(a.accuracy);
        out.writeInt(a.maxCombo);
        out.writeUTF(a.grade);
        out.writeBoolean(false);
        out.writeInt(a.size());
        for (int i = 0; i < a.size(); i++) {
            out.writeInt((int) a.timeAt(i));
            out.writeByte((a.laneAt(i) << 1) | (a.downAt(i) ? 1 : 0));
        }
        out.flush();
        Replay b = Replay.read(new ByteArrayInputStream(bo.toByteArray()));
        assertEquals(0, b.judgeRules);
        assertTrue(b.isLegacy());
        assertEquals(a.size(), b.size());
        assertEquals(a.score, b.score);
    }

    @Test
    void refusesWrongMagicAndFutureVersion() throws IOException {
        byte[] good = bytes(sample());
        byte[] badMagic = good.clone();
        badMagic[0] ^= 0x7F;
        assertThrows(IOException.class, () -> Replay.read(new ByteArrayInputStream(badMagic)));
        byte[] future = good.clone();
        future[7] = 99;   // the low byte of the version int
        assertThrows(IOException.class, () -> Replay.read(new ByteArrayInputStream(future)));
    }

    @Test
    void refusesTruncatedFile() throws IOException {
        byte[] good = bytes(sample());
        byte[] cut = java.util.Arrays.copyOf(good, good.length - 3);
        assertThrows(IOException.class, () -> Replay.read(new ByteArrayInputStream(cut)));
    }

    @Test
    void refusesLaneMapOutsideTheStage() throws IOException {
        Replay a = sample();
        a.laneMap = new int[]{0, 1, 2, 9};
        byte[] data = bytes(a);
        assertThrows(IOException.class, () -> Replay.read(new ByteArrayInputStream(data)));
    }

    @Test
    void fitsKeysChecksEveryEvent() {
        Replay a = sample();
        assertTrue(a.fitsKeys(4));
        assertFalse(a.fitsKeys(3));   // an event in lane 3 does not fit a 3 key chart
    }

    @Test
    void addIgnoresBadLanesAndGrows() {
        Replay r = new Replay();
        r.add(0, -1, true);
        r.add(0, 64, true);
        assertEquals(0, r.size());
        for (int i = 0; i < 5000; i++) r.add(i, i % 7, i % 2 == 0);
        assertEquals(5000, r.size());
        assertEquals(4999, r.timeAt(4999));
        assertEquals(4999 % 7, r.laneAt(4999));
        assertFalse(r.downAt(4999));
    }
}
