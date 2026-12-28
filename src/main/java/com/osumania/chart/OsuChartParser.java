package com.osumania.chart;

import java.util.ArrayList;
import java.util.List;

import com.badlogic.gdx.files.FileHandle;

/**
 * Reads osu! (.osu) files into a Chart. Mode 3 (mania) files are read as they are. Modes 0 (standard), 1 (taiko) and 2 (catch) are
 * converted to mania by {@link StdConverter} when asked to; those files, and any other mode, when
 * conversion is off, give null.
 */
public final class OsuChartParser {
    private OsuChartParser() {}

    private static final class Raw {
        int x, time, end = -1, hitSound, normalSet, additionSet, index, volume;
        String file = "";
    }

    /** "Normal" / "Soft" / "Drum" (or 1 / 2 / 3) to the sample set number; anything else is Soft. */
    static int sampleSetFrom(String v) {
        String t = v.trim().toLowerCase();
        if (t.equals("normal") || t.equals("1")) return 1;
        if (t.equals("drum") || t.equals("3")) return 3;
        return 2;
    }

    public static Chart parse(FileHandle file) {
        return parse(file, false);
    }

    /** @param convertStandard true to turn osu! standard maps (Mode 0, or no Mode line) into mania charts */
    public static Chart parse(FileHandle file, boolean convertStandard) {
        String text = file.readString("UTF-8");
        if (text.startsWith("\uFEFF")) text = text.substring(1);

        Chart c = new Chart();
        c.source = file;
        c.title = "Untitled";
        c.artist = "";
        c.version = "Normal";

        int mode = 0;   // like osu!, a file with no Mode line is a standard map
        double sliderMultiplier = 1.4, circleSize = 4;
        String section = "";
        List<Raw> objects = new ArrayList<>();
        List<StdConverter.Obj> stdObjects = new ArrayList<>();
        List<SpamSection> spam = new ArrayList<>();

        for (String rawLine : text.split("\r?\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("//")) continue;
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length() - 1);
                continue;
            }
            try {
                switch (section) {
                    case "General": {
                        String k = key(line), v = value(line);
                        if (k.equals("AudioFilename")) c.audioFileName = v;
                        else if (k.equals("Mode")) mode = Integer.parseInt(v);
                        else if (k.equals("SampleSet")) c.sampleSet = sampleSetFrom(v);
                        else if (k.equals("Countdown")) c.countdown = Math.max(0, Math.min(3, Integer.parseInt(v)));
                        else if (k.equals("CountdownOffset")) c.countdownOffset = Math.max(0, Math.min(8, Integer.parseInt(v)));
                        else if (k.equals("WidescreenStoryboard")) c.widescreenStoryboard = v.equals("1");
                        else if (k.equals("EpilepsyWarning")) c.epilepsyWarning = v.equals("1");
                        else if (k.equals("SkinPreference")) c.skinPreference = v;
                        else if (k.equals("SpecialStyle")) c.specialStyle = v.equals("1");
                        break;
                    }
                    case "Metadata": {
                        String k = key(line), v = value(line);
                        if (k.equals("Title")) c.title = v;
                        else if (k.equals("Artist")) c.artist = v;
                        else if (k.equals("Version")) c.version = v;
                        else if (k.equals("Creator")) c.creator = v;
                        else if (k.equals("TitleUnicode")) c.titleUnicode = v;
                        else if (k.equals("ArtistUnicode")) c.artistUnicode = v;
                        else if (k.equals("Source")) c.songSource = v;
                        else if (k.equals("Tags")) c.tags = v;
                        break;
                    }
                    case "Difficulty": {
                        String k = key(line), v = value(line);
                        if (k.equals("CircleSize")) {
                            circleSize = Double.parseDouble(v);
                            c.keys = Math.max(1, (int) Float.parseFloat(v));
                        } else if (k.equals("SliderMultiplier")) sliderMultiplier = Double.parseDouble(v);
                        else if (k.equals("OverallDifficulty")) c.od = Double.parseDouble(v);
                        else if (k.equals("HPDrainRate")) c.hp = Double.parseDouble(v);
                        break;
                    }
                    case "Events": {
                        String[] p = line.split(",");
                        String kind = p[0].trim();
                        if (c.videoFile == null && p.length >= 3
                                && (kind.equalsIgnoreCase("Video") || kind.equals("1"))) {
                            c.videoOffsetMs = Long.parseLong(p[1].trim());
                            c.videoFile = unquote(p[2].trim());
                        } else if (c.backgroundFile == null && p.length >= 3
                                && kind.equals("0") && p[1].trim().equals("0")) {
                            c.backgroundFile = unquote(p[2].trim());
                        }
                        break;
                    }
                    case "TimingPoints": {
                        String[] p = line.split(",");
                        long time = Math.round(Double.parseDouble(p[0].trim()));
                        double beatLength = Double.parseDouble(p[1].trim());
                        // older files have no "uninherited" column: a negative beat length is then a scroll (SV) point
                        boolean uninherited = p.length >= 7 ? p[6].trim().equals("1") : beatLength > 0;
                        if (uninherited && beatLength <= 0) break;
                        c.timing.add(new TimingPoint(time, beatLength, intAt(p, 2, 4), intAt(p, 3, 1),
                                intAt(p, 4, 0), intAt(p, 5, 60), uninherited, intAt(p, 7, 0)));
                        break;
                    }
                    case "HitObjects": {
                        String[] p = line.split(",");
                        int type = Integer.parseInt(p[3].trim());
                        if (mode != 3) {   // a standard map: keep its circles, sliders and spinners for the converter
                            StdConverter.Obj o = readStd(p, type);
                            if (o != null) stdObjects.add(o);
                            break;
                        }
                        Raw r = new Raw();
                        r.x = Integer.parseInt(p[0].trim());
                        r.time = Integer.parseInt(p[2].trim());
                        r.hitSound = intAt(p, 4, 0);
                        if ((type & 128) != 0) {
                            if (p.length <= 5) break;
                            String[] parts = p[5].split(":");
                            r.end = Integer.parseInt(parts[0].trim());
                            fill(r, parts, 1);
                        } else if ((type & 1) != 0) {
                            if (p.length > 5) fill(r, p[5].split(":"), 0);
                        } else {
                            break;
                        }
                        objects.add(r);
                        break;
                    }
                    case "SpamSections": {   // this game's own section: start,end[,need] (osu! skips sections it does not know)
                        String[] p = line.split(",");
                        long a = Long.parseLong(p[0].trim()), b = Long.parseLong(p[1].trim());
                        if (b > a) spam.add(new SpamSection(a, b, intAt(p, 2, 0)));
                        break;
                    }
                    default:
                        break;
                }
            } catch (RuntimeException e) {
                // skip lines we cannot read
            }
        }

        // standard, taiko and catch maps are converted when asked to (mode 0 = standard, 1 = taiko, 2 = catch)
        if (mode != 3 && !(convertStandard && mode >= 0 && mode <= 2)) return null;

        c.sortTiming();   // by time; at the same time the BPM point first, so a scroll point there is not wiped by it
        c.bpm = c.firstTiming().bpm;

        if (mode != 3) {
            StdConverter.convert(c, stdObjects, sliderMultiplier, circleSize,
                    SourceObject.Mode.of(mode), ConvertOptions.defaults());
            return c;
        }

        for (Raw r : objects) {
            int lane = (int) Math.floor(r.x * c.keys / 512.0);
            lane = Math.max(0, Math.min(c.keys - 1, lane));
            Note n = new Note(lane, r.time, r.end);
            n.hitSound = r.hitSound;
            n.normalSet = r.normalSet;
            n.additionSet = r.additionSet;
            n.sampleIndex = r.index;
            n.volume = r.volume;
            n.sampleFile = r.file;
            c.notes.add(n);
        }
        c.sortNotes();
        c.spam.addAll(spam);
        c.sortSpam();
        return c;
    }

    /** One standard hit object line: x,y,time,type,hitSound,params... Returns null for an unreadable one. */
    private static StdConverter.Obj readStd(String[] p, int type) {
        StdConverter.Obj o = new StdConverter.Obj();
        o.x = Integer.parseInt(p[0].trim());
        o.y = intAt(p, 1, 192);
        o.time = Integer.parseInt(p[2].trim());
        o.newCombo = (type & 4) != 0;
        o.hitSound = intAt(p, 4, 0);
        String[] sample = null;
        if ((type & 2) != 0) {              // slider: curve, slides, length, edge sounds, edge sets, hit sample
            if (p.length < 8) return null;
            o.slider = true;
            o.slides = Math.max(1, Integer.parseInt(p[6].trim()));
            o.length = Double.parseDouble(p[7].trim());
            if (p.length > 10) sample = p[10].split(":");
        } else if ((type & 8) != 0) {       // spinner: end time, hit sample
            if (p.length < 6) return null;
            o.spinnerEnd = Integer.parseInt(p[5].trim());
            if (p.length > 6) sample = p[6].split(":");
        } else if ((type & 1) != 0) {
            if (p.length > 5) sample = p[5].split(":");
        } else {
            return null;
        }
        if (sample != null) {
            o.normalSet = safe(sample, 0);
            o.additionSet = safe(sample, 1);
            o.index = safe(sample, 2);
            o.volume = safe(sample, 3);
            o.file = sample.length > 4 ? sample[4].trim() : "";
        }
        return o;
    }

    private static void fill(Raw r, String[] parts, int off) {
        r.normalSet = safe(parts, off);
        r.additionSet = safe(parts, off + 1);
        r.index = safe(parts, off + 2);
        r.volume = safe(parts, off + 3);
        r.file = parts.length > off + 4 ? parts[off + 4].trim() : "";
    }

    private static int safe(String[] a, int i) {
        if (i >= a.length) return 0;
        try {
            return Integer.parseInt(a[i].trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int intAt(String[] p, int i, int def) {
        if (i >= p.length) return def;
        try {
            return Integer.parseInt(p[i].trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String unquote(String f) {
        if (f.length() >= 2 && f.startsWith("\"") && f.endsWith("\"")) return f.substring(1, f.length() - 1);
        return f;
    }

    private static String key(String line) {
        int i = line.indexOf(':');
        return i < 0 ? line : line.substring(0, i).trim();
    }

    private static String value(String line) {
        int i = line.indexOf(':');
        return i < 0 ? "" : line.substring(i + 1).trim();
    }
}
