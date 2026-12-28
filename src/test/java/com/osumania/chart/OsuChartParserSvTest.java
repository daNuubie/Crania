package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.files.FileHandle;

/** Scroll velocity must survive loading a .osu file, whatever shape its timing lines have. */
class OsuChartParserSvTest {
    private static ScrollMap load(String timingLines) throws Exception {
        File f = File.createTempFile("svtest", ".osu");
        f.deleteOnExit();
        Files.writeString(f.toPath(), "[General]\nAudioFilename: a.wav\nMode: 3\n[Metadata]\nTitle:T\nVersion:V\n"
                + "[Difficulty]\nCircleSize:4\n[TimingPoints]\n" + timingLines + "\n[HitObjects]\n64,192,1000,1,0,0:0:0:0:\n");
        Chart c = OsuChartParser.parse(new FileHandle(f));
        assertNotNull(c);
        return new ScrollMap(c.timing, true);
    }

    @Test
    void modernLinesApplySv() throws Exception {
        ScrollMap m = load("0,500,4,2,0,60,1,0\n4000,-95.238095,4,2,0,60,0,0\n8000,-80,4,2,0,60,0,0");
        assertEquals(1.0, m.multiplierAt(2000), 1e-9);
        assertEquals(1.05, m.multiplierAt(5000), 1e-6);
        assertEquals(1.25, m.multiplierAt(9000), 1e-9);
    }

    @Test
    void oldFilesWithoutTheUninheritedColumnStillApplySv() throws Exception {
        ScrollMap two = load("0,500\n4000,-80");                              // time,beatLength only
        assertEquals(1.25, two.multiplierAt(5000), 1e-9);
        ScrollMap six = load("0,500,4,2,0,60\n4000,-80,4,2,0,60");            // no uninherited / effects columns
        assertEquals(1.25, six.multiplierAt(5000), 1e-9);
        assertFalse(six.isFlat());
    }

    @Test
    void aScrollPointAtTheSameTimeAsABpmPointIsKeptWhateverTheFileOrder() throws Exception {
        ScrollMap greenFirst = load("0,500,4,2,0,60,1,0\n4000,-50,4,2,0,60,0,0\n4000,400,4,2,0,60,1,0");
        assertEquals(2.0, greenFirst.multiplierAt(5000), 1e-9);
        ScrollMap redFirst = load("0,500,4,2,0,60,1,0\n4000,400,4,2,0,60,1,0\n4000,-50,4,2,0,60,0,0");
        assertEquals(2.0, redFirst.multiplierAt(5000), 1e-9);
    }

    @Test
    void twoScrollPointsAtTheSameTimeUseTheLastOne() throws Exception {
        ScrollMap m = load("0,500,4,2,0,60,1,0\n4000,-50,4,2,0,60,0,0\n4000,-80,4,2,0,60,0,0");
        assertEquals(1.25, m.multiplierAt(5000), 1e-9);
    }

    @Test
    void aBpmPointStillResetsTheSpeedLaterOn() throws Exception {
        ScrollMap m = load("0,500,4,2,0,60,1,0\n4000,-50,4,2,0,60,0,0\n8000,400,4,2,0,60,1,0");
        assertEquals(2.0, m.multiplierAt(5000), 1e-9);
        assertEquals(1.0, m.multiplierAt(9000), 1e-9);
    }
}
