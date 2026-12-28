package com.osumania.chart;

import java.util.Locale;

/** Writes a Chart as an osu!mania (.osu) file that osu! can also open. */
public final class OsuChartWriter {
    private OsuChartWriter() {}

    /** One metadata value on one line: a line break in a name would break the file. */
    private static String line(String s) {
        return s == null ? "" : s.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static String or(String s, String fallback) {
        return s.isEmpty() ? fallback : s;
    }

    public static String write(Chart c) {
        StringBuilder sb = new StringBuilder();
        sb.append("osu file format v14\n\n");

        sb.append("[General]\n");
        sb.append("AudioFilename: ").append(c.audioFileName == null ? "" : c.audioFileName).append('\n');
        sb.append("AudioLeadIn: 0\n");
        sb.append("PreviewTime: -1\n");
        sb.append("Countdown: ").append(c.countdown).append('\n');
        sb.append("SampleSet: ").append(c.sampleSet == 1 ? "Normal" : c.sampleSet == 3 ? "Drum" : "Soft").append('\n');
        sb.append("StackLeniency: 0.7\n");
        sb.append("Mode: 3\n");
        sb.append("LetterboxInBreaks: 0\n");
        if (c.epilepsyWarning) sb.append("EpilepsyWarning: 1\n");
        if (c.countdownOffset != 0) sb.append("CountdownOffset: ").append(c.countdownOffset).append('\n');
        if (!line(c.skinPreference).isEmpty()) sb.append("SkinPreference: ").append(line(c.skinPreference)).append('\n');
        sb.append("SpecialStyle: ").append(c.specialStyle ? 1 : 0).append('\n');
        sb.append("WidescreenStoryboard: ").append(c.widescreenStoryboard ? 1 : 0).append("\n\n");

        sb.append("[Editor]\n");
        sb.append("DistanceSpacing: 1\n");
        sb.append("BeatDivisor: 4\n");
        sb.append("GridSize: 4\n");
        sb.append("TimelineZoom: 1\n\n");

        sb.append("[Metadata]\n");
        String artist = line(c.artist);
        sb.append("Title:").append(line(c.title)).append('\n');
        sb.append("TitleUnicode:").append(or(line(c.titleUnicode), line(c.title))).append('\n');
        sb.append("Artist:").append(artist).append('\n');
        sb.append("ArtistUnicode:").append(or(line(c.artistUnicode), artist)).append('\n');
        sb.append("Creator:").append(or(line(c.creator), "OsuMania")).append('\n');
        sb.append("Version:").append(line(c.version)).append('\n');
        sb.append("Source:").append(line(c.songSource)).append('\n');
        sb.append("Tags:").append(line(c.tags)).append('\n');
        sb.append("BeatmapID:0\n");
        sb.append("BeatmapSetID:-1\n\n");

        sb.append("[Difficulty]\n");
        sb.append("HPDrainRate:").append(String.format(Locale.ROOT, "%.1f", c.hp)).append('\n');
        sb.append("CircleSize:").append(c.keys).append('\n');
        sb.append("OverallDifficulty:").append(String.format(Locale.ROOT, "%.1f", c.od)).append('\n');
        sb.append("ApproachRate:5\n");
        sb.append("SliderMultiplier:1.4\n");
        sb.append("SliderTickRate:1\n\n");

        sb.append("[Events]\n");
        sb.append("//Background and Video events\n");
        if (c.backgroundFile != null && !c.backgroundFile.isEmpty()) {
            sb.append("0,0,\"").append(c.backgroundFile).append("\",0,0\n");
        }
        if (c.videoFile != null && !c.videoFile.isEmpty()) {
            sb.append("Video,").append(c.videoOffsetMs).append(",\"").append(c.videoFile).append("\",0,0\n");
        }
        sb.append("//Break Periods\n");
        sb.append("//Storyboard Layer 0 (Background)\n");
        sb.append("//Storyboard Layer 1 (Fail)\n");
        sb.append("//Storyboard Layer 2 (Pass)\n");
        sb.append("//Storyboard Layer 3 (Foreground)\n");
        sb.append("//Storyboard Sound Samples\n\n");

        sb.append("[TimingPoints]\n");
        if (c.timing.isEmpty()) c.timing.add(new TimingPoint(0, c.bpm));
        for (TimingPoint tp : c.timing) {
            sb.append(tp.time).append(',')
              .append(String.format(Locale.ROOT, "%.6f", tp.rawBeatLength())).append(',')
              .append(tp.meter).append(',')
              .append(tp.sampleSet).append(',')
              .append(tp.sampleIndex).append(',')
              .append(tp.volume).append(',')
              .append(tp.uninherited ? 1 : 0).append(',')
              .append(tp.effects).append('\n');
        }
        sb.append('\n');

        sb.append("[HitObjects]\n");
        c.sortNotes();
        for (Note n : c.notes) {
            int x = (n.lane * 512 + 256) / c.keys;
            String extras = n.normalSet + ":" + n.additionSet + ":" + n.sampleIndex + ":" + n.volume + ":"
                    + (n.sampleFile == null ? "" : n.sampleFile);
            if (n.isHold()) {
                sb.append(x).append(",192,").append(n.time).append(",128,").append(n.hitSound).append(',')
                  .append(n.endTime).append(':').append(extras).append('\n');
            } else {
                sb.append(x).append(",192,").append(n.time).append(",1,").append(n.hitSound).append(',')
                  .append(extras).append('\n');
            }
        }
        if (!c.spam.isEmpty()) {   // this game's own section; osu! skips what it does not know
            c.sortSpam();
            sb.append("\n[SpamSections]\n");
            for (SpamSection s : c.spam) {
                sb.append(s.start).append(',').append(s.end).append(',').append(s.need).append('\n');
            }
        }
        return sb.toString();
    }
}
