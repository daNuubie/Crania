package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.files.FileHandle;

class SpamSectionTest {
    private static Chart parse(String text) throws Exception {
        File f = File.createTempFile("spam", ".osu");
        f.deleteOnExit();
        Files.writeString(f.toPath(), text);
        Chart c = OsuChartParser.parse(new FileHandle(f));
        assertNotNull(c);
        return c;
    }

    private static final String SRC = "osu file format v14\n[General]\nMode: 3\n[Difficulty]\nCircleSize:4\n"
            + "[TimingPoints]\n0,500,4,2,0,60,1,0\n[HitObjects]\n64,192,1000,1,0,0:0:0:0:\n"
            + "[SpamSections]\n5000,7000,0\n9000,9500,12\n";

    @Test
    void sectionsAreReadFromTheFile() throws Exception {
        Chart c = parse(SRC);
        assertEquals(2, c.spam.size());
        assertEquals(5000, c.spam.get(0).start);
        assertEquals(7000, c.spam.get(0).end);
        assertEquals(12, c.spam.get(1).need);
        assertEquals(1, c.notes.size());
    }

    @Test
    void writeThenParseKeepsTheSections() throws Exception {
        Chart a = parse(SRC);
        Chart b = parse(OsuChartWriter.write(a));
        assertEquals(2, b.spam.size());
        assertEquals(5000, b.spam.get(0).start);
        assertEquals(9500, b.spam.get(1).end);
        assertEquals(12, b.spam.get(1).need);
        assertEquals(1, b.notes.size());
    }

    @Test
    void aChartWithoutSectionsWritesNoSection() throws Exception {
        Chart a = parse(SRC);
        a.spam.clear();
        assertFalse(OsuChartWriter.write(a).contains("SpamSections"));
    }

    @Test
    void badLinesAreSkipped() throws Exception {
        Chart c = parse(SRC + "oops\n8000,7000\n");
        assertEquals(2, c.spam.size());
    }

    @Test
    void requiredPressesFollowTheLength() {
        assertEquals(18, new SpamSection(0, 2000).required());
        assertEquals(SpamSection.MIN_REQUIRED, new SpamSection(0, 250).required());
        assertEquals(30, new SpamSection(0, 2000, 30).required());
    }

    @Test
    void overlapAndContains() {
        SpamSection s = new SpamSection(1000, 2000);
        assertTrue(s.contains(1000) && s.contains(2000) && !s.contains(2001));
        assertTrue(s.overlaps(1500, 1600));
        assertTrue(s.overlaps(900, 1000));
        assertFalse(s.overlaps(2100, 3000));
        assertEquals(1000, new SpamSection(2000, 1000).start);   // given the wrong way round
    }

    @Test
    void theChartLengthIncludesTheLastSection() {
        Chart c = new Chart();
        c.notes.add(new Note(0, 1000));
        c.spam.add(new SpamSection(4000, 6000));
        assertEquals(6000, c.lengthMs());
    }

    @Test
    void keyConvertKeepsTheSections() {
        Chart c = new Chart();
        c.keys = 4;
        c.notes.add(new Note(0, 1000));
        c.spam.add(new SpamSection(4000, 6000));
        assertEquals(1, KeyConverter.convert(c, 6).spam.size());
    }
}
