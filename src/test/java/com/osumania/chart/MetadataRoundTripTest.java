package com.osumania.chart;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.files.FileHandle;

/** Saving a chart must not lose the metadata an imported .osu carries (original-script names, source, tags, video). */
class MetadataRoundTripTest {
    private static Chart parse(String text) throws Exception {
        File f = File.createTempFile("meta", ".osu");
        f.deleteOnExit();
        Files.writeString(f.toPath(), text);
        Chart c = OsuChartParser.parse(new FileHandle(f));
        assertNotNull(c);
        return c;
    }

    private static final String SRC = "osu file format v14\n[General]\nAudioFilename: a.mp3\nMode: 3\n"
            + "[Metadata]\nTitle:Okaerinasai (tomatomerde Remix)\nTitleUnicode:\u304a\u304b\u3048\u308a\u306a\u3055\u3044 (tomatomerde Remix)\n"
            + "Artist:Sakamoto Maaya\nArtistUnicode:\u5742\u672c\u771f\u7dbe\nCreator:Azer\nVersion:Collab\n"
            + "Source:Tamayura ~hitotose~\nTags:Tamayura&Bass RLC\n"
            + "[Difficulty]\nCircleSize:4\nOverallDifficulty:8\nHPDrainRate:7\n"
            + "[Events]\nVideo,-150,\"bg.mp4\",0,0\n"
            + "[TimingPoints]\n0,500,4,2,0,60,1,0\n[HitObjects]\n64,192,1000,1,0,0:0:0:0:\n";

    @Test
    void parserKeepsTheExtraMetadata() throws Exception {
        Chart c = parse(SRC);
        assertEquals("Okaerinasai (tomatomerde Remix)", c.title);
        assertTrue(c.titleUnicode.startsWith("\u304a\u304b"));
        assertEquals("\u5742\u672c\u771f\u7dbe", c.artistUnicode);
        assertEquals("Tamayura ~hitotose~", c.songSource);
        assertEquals("Tamayura&Bass RLC", c.tags);
        assertEquals("bg.mp4", c.videoFile);
        assertEquals(-150, c.videoOffsetMs);
    }

    @Test
    void writeThenParseGivesTheSameMetadata() throws Exception {
        Chart a = parse(SRC);
        Chart b = parse(OsuChartWriter.write(a));
        assertEquals(a.title, b.title);
        assertEquals(a.titleUnicode, b.titleUnicode);
        assertEquals(a.artist, b.artist);
        assertEquals(a.artistUnicode, b.artistUnicode);
        assertEquals(a.creator, b.creator);
        assertEquals(a.songSource, b.songSource);
        assertEquals(a.tags, b.tags);
        assertEquals(a.videoFile, b.videoFile);
        assertEquals(a.videoOffsetMs, b.videoOffsetMs);
    }

    @Test
    void emptyUnicodeFallsBackToTheRomanisedNameAndLineBreaksAreRemoved() throws Exception {
        Chart c = new Chart();
        c.title = "Song\nTwo";
        c.artist = "Me";
        String out = OsuChartWriter.write(c);
        assertTrue(out.contains("Title:Song Two\n"));
        assertTrue(out.contains("TitleUnicode:Song Two\n"));
        assertTrue(out.contains("ArtistUnicode:Me\n"));
        assertTrue(out.contains("Source:\n"));
    }

    @Test
    void songSetupOptionsSurviveASaveAndLoad() throws Exception {
        Chart a = parse(SRC);
        a.sampleSet = 3;
        a.countdown = 2;
        a.countdownOffset = 2;
        a.widescreenStoryboard = true;
        a.epilepsyWarning = true;
        a.skinPreference = "My Skin";
        a.specialStyle = true;
        Chart b = parse(OsuChartWriter.write(a));
        assertEquals(3, b.sampleSet);
        assertEquals(2, b.countdown);
        assertEquals(2, b.countdownOffset);
        assertTrue(b.widescreenStoryboard);
        assertTrue(b.epilepsyWarning);
        assertEquals("My Skin", b.skinPreference);
        assertTrue(b.specialStyle);
    }

    @Test
    void defaultSongSetupOptionsWriteTheSameLinesAsBefore() {
        String out = OsuChartWriter.write(new Chart());
        assertTrue(out.contains("Countdown: 0\n"));
        assertTrue(out.contains("SampleSet: Soft\n"));
        assertTrue(out.contains("SpecialStyle: 0\n"));
        assertTrue(out.contains("WidescreenStoryboard: 0\n"));
        assertFalse(out.contains("EpilepsyWarning"));
        assertFalse(out.contains("SkinPreference"));
        assertFalse(out.contains("CountdownOffset"));
    }
}
