package com.osumania.audio;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.osumania.chart.Chart;
import com.osumania.chart.Note;
import com.osumania.chart.TimingPoint;
import com.osumania.core.Settings;

/**
 * Plays osu!-style hitsounds. Looks for samples in the song folder first
 * (e.g. soft-hitclap.wav, normal-hitnormal2.wav, or a custom file named in the chart),
 * then falls back to the built-in samples in assets/samples.
 */
public class HitSounds {
    private static final String[] EXTS = {".wav", ".ogg", ".mp3"};

    private final Chart chart;
    private final FileHandle dir;
    private final Map<String, Sound> cache = new HashMap<>();
    private final Set<String> missing = new HashSet<>();
    private final java.util.List<java.io.File> tempFiles = new java.util.ArrayList<>();   // converted copies, deleted on dispose

    public HitSounds(Chart chart) {
        this.chart = chart;
        this.dir = chart.source != null ? chart.source.parent() : null;
    }

    /** Load every sample the chart uses now, so the first hit does not stutter. */
    public void preload() {
        for (Note n : chart.notes) trigger(n, true);
        builtin("combobreak");
    }

    public void play(Note n) {
        trigger(n, false);
    }

    /** The combo break sound: always the built-in DJ scratch (assets/samples/combobreak.wav), whatever the song folder has. */
    public void playMiss() {
        float v = Math.min(1f, Settings.effectVol());
        if (v <= 0f) return;
        Sound s = builtin("combobreak");
        if (s != null) s.play(v);
    }

    /** A sample from assets/samples only (the song folder is not searched). */
    private Sound builtin(String base) {
        String key = "builtin:" + base;
        if (cache.containsKey(key)) return cache.get(key);
        if (missing.contains(key)) return null;
        FileHandle f = Gdx.files.internal("samples/" + base + ".wav");
        return load(key, f.exists() ? f : null);
    }

    private void trigger(Note n, boolean dry) {
        TimingPoint tp = chart.timingAt(n.time);
        int normalSet = n.normalSet != 0 ? n.normalSet : tp.sampleSet;
        int additionSet = n.additionSet != 0 ? n.additionSet : normalSet;
        int index = n.sampleIndex != 0 ? n.sampleIndex : tp.sampleIndex;
        int vol = n.volume != 0 ? n.volume : tp.volume;
        float v = Math.min(1f, vol / 100f * Settings.effectVol());
        if (v <= 0f && !dry) return;

        Sound custom = (n.sampleFile != null && !n.sampleFile.isEmpty()) ? customSample(n.sampleFile) : null;
        if (custom != null) {
            if (!dry) custom.play(v);
        } else {
            playType(normalSet, "hitnormal", index, v, dry);
        }
        if ((n.hitSound & 2) != 0) playType(additionSet, "hitwhistle", index, v, dry);
        if ((n.hitSound & 4) != 0) playType(additionSet, "hitfinish", index, v, dry);
        if ((n.hitSound & 8) != 0) playType(additionSet, "hitclap", index, v, dry);
    }

    private void playType(int set, String type, int index, float v, boolean dry) {
        Sound s = lookup(setName(set) + "-" + type, index);
        if (s != null && !dry) s.play(v);
    }

    private static String setName(int set) {
        switch (set) {
            case 2: return "soft";
            case 3: return "drum";
            default: return "normal";
        }
    }

    private Sound lookup(String base, int index) {
        String key = base + (index >= 2 ? String.valueOf(index) : "");
        if (cache.containsKey(key)) return cache.get(key);
        if (missing.contains(key)) return null;

        FileHandle found = null;
        if (dir != null) {
            for (String e : EXTS) {
                FileHandle f = dir.child(key + e);
                if (f.exists()) { found = f; break; }
            }
        }
        if (found == null) {
            FileHandle f = Gdx.files.internal("samples/" + base + ".wav");
            if (f.exists()) found = f;
        }
        return load(key, found);
    }

    private Sound customSample(String name) {
        String key = "file:" + name;
        if (cache.containsKey(key)) return cache.get(key);
        if (missing.contains(key)) return null;
        FileHandle found = null;
        if (dir != null) {
            FileHandle f = dir.child(name);
            if (f.exists()) found = f;
        }
        return load(key, found);
    }

    private Sound load(String key, FileHandle f) {
        if (f == null) {
            missing.add(key);
            return null;
        }
        try {
            Sound s = Gdx.audio.newSound(f);
            cache.put(key, s);
            return s;
        } catch (Exception e) {
            // libGDX only plays 16-bit PCM WAV; many hitsounds are 24-bit, 32-bit or float. Convert and try again.
            Sound s = f.extension().equalsIgnoreCase("wav") ? loadConverted(f) : null;
            if (s != null) {
                cache.put(key, s);
                return s;
            }
            Gdx.app.error("HitSounds", "Could not load sample " + f.path(), e);
            missing.add(key);
            return null;
        }
    }

    /** Plays a WAV that libGDX rejects by rewriting it as 16-bit PCM in a temporary file. Null when that does not work. */
    private Sound loadConverted(FileHandle f) {
        java.io.File tmp = null;
        try {
            byte[] fixed = WavFix.to16BitPcm(f.readBytes());
            if (fixed == null) return null;
            tmp = java.io.File.createTempFile("osumania-hit-", ".wav");
            tmp.deleteOnExit();
            java.nio.file.Files.write(tmp.toPath(), fixed);
            Sound s = Gdx.audio.newSound(Gdx.files.absolute(tmp.getPath()));
            tempFiles.add(tmp);
            return s;
        } catch (Exception | LinkageError e) {
            if (tmp != null) tmp.delete();
            return null;
        }
    }

    public void dispose() {
        for (Sound s : cache.values()) s.dispose();
        cache.clear();
        for (java.io.File t : tempFiles) t.delete();
        tempFiles.clear();
    }
}
