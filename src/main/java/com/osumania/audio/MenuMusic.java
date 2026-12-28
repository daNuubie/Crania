package com.osumania.audio;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.osumania.chart.Chart;
import com.osumania.chart.ChartLibrary;
import com.osumania.chart.TimingPoint;
import com.osumania.core.Settings;

/**
 * Background music for the menus.
 *
 * Plays a random song from your library (or the built-in theme when there are no songs), crossfades
 * between tracks, previews the selected chart in song select, goes quiet while you play or edit,
 * and exposes the beat and loudness so the menu can move with the music.
 */
public class MenuMusic {
    private static final class Voice {
        final Music music;
        final Chart chart;
        float vol;               // this voice's own fade, 0..1
        boolean paused, waveTried;
        Waveform wave;

        Voice(Music music, Chart chart) {
            this.music = music;
            this.chart = chart;
        }
    }

    private final List<Chart> pool = new ArrayList<>();
    private final List<Voice> dying = new ArrayList<>();
    private final Random random = new Random();
    private Chart builtin;
    private Voice cur;
    private boolean active = true;       // false while a song is being played or edited
    private float gain;                  // overall fade for the screen context
    private volatile boolean wantNext;
    private volatile boolean loading;
    private boolean broken;              // audio is not available at all
    private int failures;
    private float retry;

    public void init() {
        builtin = new Chart();
        builtin.title = "Crania Theme";
        builtin.artist = "Crania";
        builtin.bpm = 100;
        builtin.timing.add(new TimingPoint(0, 100));
        builtin.audio = Gdx.files.internal("music/menu.wav");
        reload();
    }

    /** Looks for songs again (after an import). Runs in the background. */
    public void reload() {
        if (loading) return;
        loading = true;
        Thread t = new Thread(() -> {
            final List<Chart> found = new ArrayList<>();
            try {
                Set<String> seen = new HashSet<>();
                for (Chart c : ChartLibrary.load()) {
                    if (c.audio == null || !c.audio.exists()) continue;
                    if (seen.add(c.audio.path())) found.add(c);
                }
            } catch (Throwable e) {
                // keep whatever we found
                com.osumania.core.Log.warn("MenuMusic", "Could not read the whole song list for menu music", e);
            }
            Gdx.app.postRunnable(() -> {
                pool.clear();
                pool.addAll(found);
                loading = false;
            });
        }, "menu-music-scan");
        t.setDaemon(true);
        t.start();
    }

    private boolean wantsAudio() {
        return Settings.menuMusic && !broken;
    }

    /** Menus: true. Gameplay and the editor: false (the music fades out and pauses). */
    public void setActive(boolean on) {
        active = on;
    }

    // ---------------- choosing and starting tracks ----------------

    private static long startPoint(Chart c, boolean isBuiltin) {
        return isBuiltin ? 0 : (long) (c.lengthMs() * 0.35);   // skip the intro, like a preview
    }

    public void playNext() {
        if (!wantsAudio()) return;
        Chart pick;
        if (pool.isEmpty()) {
            pick = builtin;
        } else {
            pick = pool.get(random.nextInt(pool.size()));
            if (pool.size() > 1 && cur != null && pick == cur.chart) {
                pick = pool.get((pool.indexOf(pick) + 1) % pool.size());
            }
        }
        start(pick, startPoint(pick, pick == builtin));
    }

    /** Song select calls this when you pick a chart. */
    public void preview(Chart c) {
        if (!Settings.songPreview || !wantsAudio() || c == null || c.audio == null || !c.audio.exists()) return;
        if (cur != null && cur.chart.audio != null && cur.chart.audio.path().equals(c.audio.path())) return;
        start(c, startPoint(c, false));
    }

    private void start(Chart c, long fromMs) {
        if (c.audio == null || broken) return;
        try {
            Music m = Gdx.audio.newMusic(c.audio);
            m.setLooping(c == builtin);
            m.setVolume(0f);
            m.play();
            if (fromMs > 0) m.setPosition(fromMs / 1000f);
            final Voice v = new Voice(m, c);
            m.setOnCompletionListener(mm -> {
                if (cur == v) wantNext = true;
            });
            if (cur != null) {
                dying.add(cur);
            }
            cur = v;
            failures = 0;
        } catch (Throwable t) {
            Gdx.app.error("MenuMusic", "Could not play " + c.audio.path(), t);
            if (++failures >= 3) broken = true;   // no audio device, or every file is unreadable
            retry = 2f;
        }
    }

    public void skip() {
        playNext();
    }

    // ---------------- per frame ----------------

    public void update(float dt) {
        boolean on = wantsAudio() && active;
        gain += ((on ? 1f : 0f) - gain) * Math.min(1f, 4f * dt);

        if (retry > 0f) retry -= dt;
        if (on && cur == null && !loading && retry <= 0f) playNext();
        if (wantNext) {
            wantNext = false;
            playNext();
        }

        for (Iterator<Voice> it = dying.iterator(); it.hasNext(); ) {
            Voice v = it.next();
            v.vol -= dt / 0.6f;
            if (v.vol <= 0f) {
                v.music.dispose();
                it.remove();
            } else {
                v.music.setVolume(v.vol * gain * Settings.musicVol());
            }
        }

        if (cur != null) {
            cur.vol = Math.min(1f, cur.vol + dt / 1.0f);
            cur.music.setVolume(cur.vol * gain * Settings.musicVol());
            if (!on && gain < 0.02f) {
                if (!cur.paused) {
                    cur.music.pause();
                    cur.paused = true;
                }
            } else if (cur.paused && on) {
                cur.music.play();
                cur.paused = false;
            }
        }
    }

    // ---------------- what the menu reads ----------------

    public boolean playing() {
        return cur != null && !cur.paused && gain > 0.05f;
    }

    public String nowPlaying() {
        return cur == null ? "" : cur.chart.title;
    }

    private static long posMs(Voice v) {
        return (long) (v.music.getPosition() * 1000f);
    }

    private static TimingPoint bpmPoint(Chart c, long pos) {
        TimingPoint best = null, first = null;
        for (TimingPoint t : c.timing) {
            if (!t.uninherited || t.bpm <= 0) continue;
            if (first == null) first = t;
            if (t.time <= pos) best = t;
        }
        return best != null ? best : first;
    }

    /** 1.0 right on the beat, dropping to 0 before the next one. 0 when nothing is playing. */
    public float pulse() {
        Voice v = cur;
        if (v == null || v.paused || gain < 0.05f) return 0f;
        long pos = posMs(v);
        TimingPoint tp = bpmPoint(v.chart, pos);
        if (tp == null) return 0f;
        double len = 60000.0 / tp.bpm;
        double phase = (((pos - tp.time) % len) + len) % len / len;
        return (float) Math.exp(-phase * 5.0) * Math.min(1f, v.vol) * Math.min(1f, gain);
    }

    /** Loudness 0..1 at (now + offsetMs). Returns -1 when the song has not been analysed (yet). */
    public float level(long offsetMs) {
        Voice v = cur;
        if (v == null || v.paused) return 0f;
        if (v.wave == null && !v.waveTried) {
            v.waveTried = true;
            try {
                v.wave = Waveform.load(v.chart.audio);
            } catch (Throwable e) {
                v.wave = null;
                com.osumania.core.Log.warn("MenuMusic", "Could not analyse the menu song for the logo animation", e);
            }
        }
        Waveform w = v.wave;
        if (w == null || w.failed) return -1f;
        float[] pk = w.peaks;
        if (pk == null) return -1f;
        int i = (int) ((posMs(v) + offsetMs) / Waveform.BUCKET_MS);
        if (i < 0 || i >= pk.length) return 0f;
        return pk[i] * Math.min(1f, v.vol) * Math.min(1f, gain);
    }

    /** Closes every open song file (Windows cannot move a folder with a file in use). Call reload() afterwards. */
    public void release() {
        dispose();
        pool.clear();
    }

    public void dispose() {
        if (cur != null) cur.music.dispose();
        for (Voice v : dying) v.music.dispose();
        cur = null;
        dying.clear();
    }
}
