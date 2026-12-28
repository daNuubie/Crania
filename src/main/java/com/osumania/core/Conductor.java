package com.osumania.core;

import java.io.File;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.files.FileHandle;
import com.osumania.audio.RateAudio;

/**
 * The single source of truth for "what time is it in the song".
 * Uses the audio position when a song is loaded, otherwise a nanoTime clock.
 *
 * The audio position only advances in coarse steps on some backends (OpenAL reports it per buffer, often every
 * 10-20 ms), which makes hit timing jitter. So between two position updates the clock is extended with
 * System.nanoTime(), and it never runs backwards. A real jump (a seek, or the audio drifting) re-syncs to the audio.
 */
public class Conductor {
    /** Largest gap (ms) between the smoothed clock and the audio position that still counts as smoothing, not a seek. */
    private static final double RESYNC_MS = 60;
    /** How far (ms) the clock may run ahead of the last audio position update. Stops it racing on if audio stalls. */
    private static final double MAX_EXTRAPOLATE_MS = 100;

    private final Music music;
    private final long leadInMs;     // silence before playback starts
    private final long startMs;      // song position to start from (0 = beginning)
    private long startNanos;
    private boolean musicStarted;

    private double lastRawMs = Double.NaN;
    private long lastRawNanos;               // when that position first appeared
    private double lastReturnedMs = Double.NaN;

    private boolean paused;
    private long frozenMs, pausedAtNanos;

    // playback rate (replays): libgdx cannot change the speed of a Music, so at any rate other than 1.0 the song is
    // paused and the clock runs on System.nanoTime() instead, scaled by the rate.
    private double rate = 1.0;
    private boolean clockMode;
    private double clockBaseMs;
    private long clockBaseNanos;

    // the song ended on its own (a stopped libgdx Music reports position 0): carry on from the nanoTime clock
    private boolean audioEnded;
    private double endBaseMs;        // audio position (without offsetMs) when the song ended
    private long endBaseNanos;

    // audio at another rate (replays): a sped-up / slowed-down copy of the song plays next to the nanoTime clock,
    // which stays the master. See RateAudio. Needs setRateSource().
    private FileHandle rateSource;
    private Music rateMusic;
    private double rateMusicRate;
    private float rateVolume = 1f;
    private long lastRateSyncNanos;
    private volatile boolean building;
    private boolean preservePitch;   // rates 0.5x-2x keep the pitch (Half / Double Time, practice); others move it
    private double pendingRate;      // > 0: waiting for the song at this rate before the clock starts (live play)
    private final java.util.Map<Double, File> rateFiles = new ConcurrentHashMap<>();
    private final Set<Double> rateFailed = ConcurrentHashMap.newKeySet();

    /** User calibration: positive = judge later. */
    public long offsetMs = 0;

    public Conductor(Music music, long leadInMs, long startMs) {
        this.music = music;
        this.leadInMs = leadInMs;
        this.startMs = startMs;
    }

    public void start() {
        startNanos = System.nanoTime();
        musicStarted = false;
        lastRawMs = Double.NaN;
        lastReturnedMs = Double.NaN;
        audioEnded = false;
    }

    /** The song file, so the music can follow the playback rate (replays). Without it any other rate is silent. */
    public void setRateSource(FileHandle song) {
        this.rateSource = song;
        if (song == null || Gdx.audio == null) return;
        // decode the song now, in the background: mp3 / ogg take seconds, and a rate change should not have to wait for it
        Thread t = new Thread(() -> {
            try {
                RateAudio.decode(song);
            } catch (Throwable e) {
                Gdx.app.error("Conductor", "Could not prepare the song for other speeds", e);
            }
        }, "rate-audio-prepare");
        t.setDaemon(true);
        t.start();
    }

    /** True: rates from 0.5x to 2x change the speed of the music without changing its pitch. Set before the rate. */
    public void setPreservePitch(boolean v) {
        preservePitch = v;
    }

    private boolean stretches(double r) {
        return preservePitch && r >= RateAudio.MIN_STRETCH && r <= RateAudio.MAX_STRETCH;
    }

    /**
     * Starts the clock at another speed (Half / Double Time) for a live run. The clock waits, still showing the
     * lead-in start, until the song at that speed is ready, so the music never starts late. Needs setRateSource().
     */
    public void startAtRate(double r) {
        start();
        r = Math.max(0.25, Math.min(7.0, r));
        if (r == 1.0) return;
        if (rateSource == null || music == null || Gdx.audio == null || r > RateAudio.MAX_RATE) {
            enterClockMode(r);   // no song to wait for: just run the clock at that speed (silent)
            return;
        }
        pendingRate = r;
        buildRateFile(r);
    }

    private void enterClockMode(double r) {
        rate = r;
        clockMode = true;
        clockBaseMs = startMs - leadInMs + offsetMs;
        clockBaseNanos = System.nanoTime();
    }

    /** What the replay label should add: "" when the music follows the rate, otherwise why it does not (yet). */
    public String rateAudioNote() {
        if (!clockMode || rate == 1.0) return "";
        if (rateSource == null || rate > RateAudio.MAX_RATE || rateFailed.contains(rate)) return "  (music off)";
        return rateMusic == null ? "  (loading music)" : "";
    }

    /** Volume of the music that plays at another rate (the normal music is set by its owner). */
    public void setVolume(float v) {
        rateVolume = v;
        if (rateMusic != null) rateMusic.setVolume(v);
    }

    /** Stops all sound for good, for example when the run failed. */
    public void pauseAudio() {
        if (music != null) music.pause();
        if (rateMusic != null) rateMusic.pause();
    }

    /** Frees the rate music and the temporary files made for it. Safe to call twice. */
    public void dispose() {
        stopRateMusic();
        deleteRateFiles();
    }

    private void deleteRateFiles() {
        for (File f : rateFiles.values()) RateAudio.discard(f);
        rateFiles.clear();
    }

    /** Freezes the clock and pauses the song. The time reported while paused does not move. */
    public void pause() {
        if (paused) return;
        frozenMs = getTimeMs();
        paused = true;
        pausedAtNanos = System.nanoTime();
        if (music != null && musicStarted && !clockMode) music.pause();
        if (rateMusic != null) rateMusic.pause();
    }

    /** Continues from where pause() stopped. */
    public void resume() {
        if (!paused) return;
        paused = false;
        long pausedFor = System.nanoTime() - pausedAtNanos;
        startNanos += pausedFor;   // the lead-in / nanoTime clock must not count the pause
        endBaseNanos += pausedFor;
        if (clockMode) {
            clockBaseMs = frozenMs;
            clockBaseNanos = System.nanoTime();
            if (rateMusic != null) {
                rateMusic.play();
                seekRateMusic();
            }
        } else if (music != null && musicStarted && !audioEnded) {
            music.play();
        }
        lastRawMs = Double.NaN;
        lastReturnedMs = Double.NaN;
    }

    public boolean isPaused() {
        return paused;
    }

    public double getRate() {
        return rate;
    }

    /**
     * Plays the song clock faster or slower (0.25 to 7). The song follows (with its pitch) up to
     * {@link RateAudio#MAX_RATE} when {@link #setRateSource} was given; otherwise, and above that, it is silent.
     * Going back to 1.0 puts the song back at the right place. Ignored while paused.
     */
    public void setRate(double newRate) {
        newRate = Math.max(0.25, Math.min(7.0, newRate));
        if (paused || newRate == rate) return;
        long cur = getTimeMs();   // the time before the change, which the new clock continues from
        long now = System.nanoTime();
        boolean wasClock = clockMode;
        rate = newRate;
        stopRateMusic();   // a new rate needs a new copy of the song
        deleteRateFiles();
        if (newRate != 1.0) {
            clockBaseMs = cur;
            clockBaseNanos = now;
            if (!wasClock && music != null && musicStarted && !audioEnded) music.pause();
            clockMode = true;
            return;
        }
        clockMode = false;
        long pos = cur - offsetMs;
        if (audioEnded) {   // the song is already over: keep counting on the clock
            endBaseMs = pos;
            endBaseNanos = now;
        } else if (music != null && pos >= startMs) {
            music.play();
            music.setPosition(pos / 1000f);
            musicStarted = true;
            lastRawMs = Double.NaN;
            lastReturnedMs = Double.NaN;
        } else {   // still in the lead-in (or no song): carry on from the nanoTime clock
            startNanos = now - (pos - startMs + leadInMs) * 1_000_000L;
            musicStarted = false;
        }
    }

    /**
     * Jumps forward to the given time (the same clock getTimeMs() reports, so with the calibration offset), for the
     * skip button. Only at normal speed, while playing and while the song is still going. Returns false when it
     * did nothing (paused, another rate, song already over, or a time that is not ahead of now).
     */
    public boolean seekTo(long timeMs) {
        if (paused || clockMode || audioEnded || timeMs <= getTimeMs()) return false;
        long pos = timeMs - offsetMs;
        if (music == null) {
            startNanos = System.nanoTime() - (pos - startMs + leadInMs) * 1_000_000L;
            return true;
        }
        if (!musicStarted) {   // still in the lead-in: start the song right at the target
            music.play();
            musicStarted = true;
        }
        music.setPosition(Math.max(0, pos) / 1000f);
        lastRawMs = Double.NaN;
        lastReturnedMs = Double.NaN;
        return true;
    }

    /**
     * Jumps to any time, forward or back (practice mode). Same clock as getTimeMs(), so with the calibration offset.
     * Works at every speed. Returns false when it did nothing (paused, or still waiting for the song at another speed).
     */
    public boolean jumpTo(long timeMs) {
        if (paused || pendingRate > 0) return false;
        long pos = Math.max(0, timeMs - offsetMs);
        if (clockMode) {
            clockBaseMs = timeMs;
            clockBaseNanos = System.nanoTime();
            if (rateMusic != null) {
                if (!rateMusic.isPlaying()) rateMusic.play();
                seekRateMusic();
            }
            return true;
        }
        audioEnded = false;
        if (music == null) {
            startNanos = System.nanoTime() - (pos - startMs + leadInMs) * 1_000_000L;
            return true;
        }
        if (!musicStarted) {
            music.play();
            musicStarted = true;
        } else if (!music.isPlaying()) {
            music.play();
        }
        music.setPosition(pos / 1000f);
        lastRawMs = Double.NaN;
        lastReturnedMs = Double.NaN;
        return true;
    }

    public long getTimeMs() {
        if (paused) return frozenMs;
        if (pendingRate > 0) {
            if (!rateFiles.containsKey(pendingRate) && !rateFailed.contains(pendingRate)) {
                return startMs - leadInMs + offsetMs;   // song not ready yet: the lead-in has not started
            }
            double r = pendingRate;
            pendingRate = 0;
            start();
            enterClockMode(r);
        }
        if (clockMode) {
            updateRateAudio();
            return Math.round(clockBaseMs + (System.nanoTime() - clockBaseNanos) / 1_000_000.0 * rate);
        }
        long elapsed = (System.nanoTime() - startNanos) / 1_000_000L;
        if (music == null) {
            return elapsed - leadInMs + startMs + offsetMs;
        }
        if (!musicStarted) {
            if (elapsed < leadInMs) return elapsed - leadInMs + startMs + offsetMs;
            music.play();
            if (startMs > 0) music.setPosition(startMs / 1000f);
            musicStarted = true;
            lastRawMs = Double.NaN;
            lastReturnedMs = Double.NaN;
        }
        if (audioEnded) return Math.round(endBaseMs + (System.nanoTime() - endBaseNanos) / 1_000_000.0) + offsetMs;
        return Math.round(smoothedAudioMs()) + offsetMs;
    }

    // ---- audio at another rate ----

    private void stopRateMusic() {
        if (rateMusic == null) return;
        try {
            rateMusic.dispose();
        } catch (RuntimeException ignored) {
            // the device may already be gone
        }
        rateMusic = null;
    }

    /** Called every frame in clock mode: starts the rate music when its file is ready and keeps it in step. */
    private void updateRateAudio() {
        if (rateSource == null || music == null || paused || Gdx.audio == null) return;
        if (rate > RateAudio.MAX_RATE || rateFailed.contains(rate)) return;
        if (rateMusic == null) {
            File f = rateFiles.get(rate);
            if (f == null) {
                if (!building) buildRateFile(rate);
                return;
            }
            if (clockSongMs() < 0) return;
            try {
                rateMusic = Gdx.audio.newMusic(Gdx.files.absolute(f.getPath()));
                rateMusic.setVolume(rateVolume);
                rateMusic.play();
                rateMusicRate = rate;
                seekRateMusic();
            } catch (RuntimeException e) {
                Gdx.app.error("Conductor", "Could not play the song at " + rate + "x", e);
                rateFailed.add(rate);
                stopRateMusic();
            }
            return;
        }
        long now = System.nanoTime();
        if (now - lastRateSyncNanos < 150_000_000L || !rateMusic.isPlaying()) return;
        double drift = rateMusic.getPosition() * 1000.0 * rateMusicRate - clockSongMs();
        if (Math.abs(drift) > 120) seekRateMusic();
    }

    /** Song position (ms, without the calibration offset) by the clock. */
    private double clockSongMs() {
        return clockBaseMs + (System.nanoTime() - clockBaseNanos) / 1_000_000.0 * rate - offsetMs;
    }

    private void seekRateMusic() {
        lastRateSyncNanos = System.nanoTime();
        double songMs = Math.max(0, paused ? frozenMs - offsetMs : clockSongMs());
        rateMusic.setPosition((float) (songMs / 1000.0 / rateMusicRate));
    }

    private void buildRateFile(final double forRate) {
        building = true;
        Thread t = new Thread(() -> {
            try {
                RateAudio.Decoded dec = RateAudio.decode(rateSource);
                rateFiles.put(forRate, stretches(forRate) ? RateAudio.makeStretched(dec, forRate) : RateAudio.make(dec, forRate));
            } catch (Throwable e) {
                rateFailed.add(forRate);   // no copy: that rate stays silent
                Gdx.app.error("Conductor", "Could not make the song for " + forRate + "x", e);
                Gdx.app.postRunnable(() -> com.osumania.ui.Toast.show("Music is off at this speed (could not prepare it)"));
            } finally {
                building = false;
            }
        }, "rate-audio");
        t.setDaemon(true);
        t.start();
    }

    private double smoothedAudioMs() {
        double raw = music.getPosition() * 1000.0;
        // paused or finished: report the real position and forget the smoothing
        if (!music.isPlaying()) {
            if (!Double.isNaN(lastReturnedMs) && raw < lastReturnedMs - 500) {
                // the song played to its end: libgdx stops it and then reports 0. Carry on from the clock instead.
                audioEnded = true;
                endBaseMs = lastReturnedMs;
                endBaseNanos = System.nanoTime();
                return endBaseMs;
            }
            lastRawMs = Double.NaN;
            lastReturnedMs = raw;
            return raw;
        }
        long now = System.nanoTime();
        if (Double.isNaN(lastRawMs) || raw != lastRawMs) {
            lastRawMs = raw;
            lastRawNanos = now;
        }
        double ahead = Math.min(MAX_EXTRAPOLATE_MS, (now - lastRawNanos) / 1_000_000.0);
        double est = raw + ahead;
        if (!Double.isNaN(lastReturnedMs)) {
            if (Math.abs(est - lastReturnedMs) > RESYNC_MS) est = raw;      // seek or drift: trust the audio
            else if (est < lastReturnedMs) est = lastReturnedMs;            // never go backwards
        }
        lastReturnedMs = est;
        return est;
    }
}
