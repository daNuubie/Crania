package com.osumania.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.audio.Music;

/** The replay playback rate: the clock runs scaled, the song is silent off 1.0x, and 1.0x puts the song back. */
class ConductorTest {

    private static final class Calls {
        final List<String> log = new ArrayList<>();
        boolean playing;
        float position;
    }

    /** A Music that only records what it is told (a Proxy, so it does not need audio hardware). */
    private static Music fakeMusic(Calls c) {
        return (Music) Proxy.newProxyInstance(Music.class.getClassLoader(), new Class<?>[]{Music.class}, (proxy, m, args) -> {
            switch (m.getName()) {
                case "play": c.log.add("play"); c.playing = true; return null;
                case "pause": c.log.add("pause"); c.playing = false; return null;
                case "setPosition": c.log.add("setPosition"); c.position = (Float) args[0]; return null;
                case "getPosition": return c.position;
                case "isPlaying": return c.playing;
                default:
                    Class<?> r = m.getReturnType();
                    if (r == boolean.class) return false;
                    if (r == float.class) return 0f;
                    if (r == int.class) return 0;
                    return null;
            }
        });
    }

    @Test
    void clockRunsAtTheRateAndContinuesWhenBackTo1x() throws Exception {
        Conductor c = new Conductor(null, 0, 0);
        c.start();
        c.setRate(4.0);
        long a = c.getTimeMs();
        Thread.sleep(100);
        long b = c.getTimeMs();
        c.setRate(1.0);                        // measured back to back: building an assert message can take longer than the check
        long back = c.getTimeMs();
        Thread.sleep(50);
        long later = c.getTimeMs();
        assertTrue(b - a >= 380, "4x should advance at least 380 ms in 100 ms, got " + (b - a));
        assertTrue(Math.abs(back - b) <= 30, "no jump when the rate changes: " + b + " -> " + back);
        assertTrue(later - back >= 45 && later - back <= 400, "1x again, got " + (later - back));
    }

    @Test
    void rateIsClampedAndReported() {
        Conductor c = new Conductor(null, 0, 0);
        c.start();
        c.setRate(100);
        assertEquals(7.0, c.getRate(), 0.0);
        c.setRate(0.01);
        assertEquals(0.25, c.getRate(), 0.0);
    }

    @Test
    void songIsSilentOffOneXAndComesBack() {
        Calls calls = new Calls();
        Conductor c = new Conductor(fakeMusic(calls), 0, 0);
        c.start();
        c.getTimeMs();                         // lead-in is 0, so the song starts now
        assertTrue(calls.playing);
        c.setRate(2.0);
        assertFalse(calls.playing, "the song is paused at 2x");
        c.setRate(1.0);
        assertTrue(calls.playing, "the song plays again at 1x");
        assertTrue(calls.log.contains("setPosition"), "and is put back at the clock's position");
    }

    @Test
    void pauseAndResumeKeepTheSongOffAtOtherRates() {
        Calls calls = new Calls();
        Conductor c = new Conductor(fakeMusic(calls), 0, 0);
        c.start();
        c.getTimeMs();
        c.setRate(0.5);
        c.pause();
        c.resume();
        assertFalse(calls.playing, "resuming at 0.5x must not restart the song");
    }

    @Test
    void rateChangeWhilePausedIsIgnored() {
        Conductor c = new Conductor(null, 0, 0);
        c.start();
        c.pause();
        c.setRate(2.0);
        assertEquals(1.0, c.getRate(), 0.0);
    }

    @Test
    void songThatEndsOnItsOwnKeepsTheClockGoing() throws Exception {
        Calls calls = new Calls();
        Conductor c = new Conductor(fakeMusic(calls), 0, 0);
        c.start();
        c.getTimeMs();                 // starts the song
        calls.position = 5f;           // five seconds in
        long before = c.getTimeMs();
        assertTrue(before >= 4900 && before < 5300, "clock follows the song: " + before);
        calls.playing = false;         // libgdx stops a finished Music and then reports position 0
        calls.position = 0f;
        Thread.sleep(60);
        long after = c.getTimeMs();
        assertTrue(after >= before && after < before + 400, "the clock carries on instead of jumping to 0: " + after);
        Thread.sleep(60);
        assertTrue(c.getTimeMs() > after, "and keeps moving");
    }

    @Test
    void seekJumpsTheSongForwardAndKeepsTheClockContinuous() {
        Calls calls = new Calls();
        Conductor c = new Conductor(fakeMusic(calls), 0, 0);
        c.start();
        c.getTimeMs();                          // the song starts
        assertTrue(c.seekTo(9000));
        assertEquals(9.0f, calls.position, 0.001f, "the song jumps to 9 s");
    }

    @Test
    void seekWithoutMusicMovesTheNanoClock() {
        Conductor c = new Conductor(null, 2000, 0);
        c.start();                              // time starts at -2000 (lead-in)
        assertTrue(c.seekTo(8000));
        long t = c.getTimeMs();
        assertTrue(t >= 8000 && t < 8200, "clock should be at about 8000, got " + t);
    }

    @Test
    void seekDuringTheLeadInStartsTheSongAtTheTarget() {
        Calls calls = new Calls();
        Conductor c = new Conductor(fakeMusic(calls), 2000, 0);
        c.start();
        assertTrue(c.seekTo(8000));
        assertTrue(calls.playing);
        assertEquals(8.0f, calls.position, 0.001f);
    }

    @Test
    void seekIsRefusedBackwardsWhilePausedAndAtOtherRates() {
        Conductor c = new Conductor(null, 0, 0);
        c.start();
        assertFalse(c.seekTo(-5000), "not backwards");
        c.setRate(2.0);
        assertFalse(c.seekTo(60000), "not at another rate");
        c.setRate(1.0);
        c.pause();
        assertFalse(c.seekTo(60000), "not while paused");
    }
}
