package com.osumania.audio;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TimeStretchTest {
    private static short[] sine(int sampleRate, int channels, double seconds, double hz) {
        int n = (int) (sampleRate * seconds);
        short[] s = new short[n * channels];
        for (int i = 0; i < n; i++) {
            short v = (short) (12000 * Math.sin(2 * Math.PI * hz * i / sampleRate));
            for (int c = 0; c < channels; c++) s[i * channels + c] = v;
        }
        return s;
    }

    private static double frequency(short[] a, int channels, int sampleRate) {
        int frames = a.length / channels, from = sampleRate / 2, to = frames - sampleRate / 2, crossings = 0;
        for (int i = from + 1; i < to; i++) if ((a[(i - 1) * channels] < 0) != (a[i * channels] < 0)) crossings++;
        return crossings / 2.0 / ((to - from) / (double) sampleRate);
    }

    @Test
    void changesTheLengthButNotThePitch() {
        int sr = 44100;
        short[] in = sine(sr, 2, 6, 440);
        for (double rate : new double[]{0.5, 0.75, 1.25, 1.5, 2.0}) {
            short[] out = TimeStretch.stretch(in, 2, sr, rate);
            assertEquals(in.length / 2 / rate, out.length / 2, 2048, "length at " + rate);
            assertEquals(440.0, frequency(out, 2, sr), 3.0, "pitch at " + rate);
        }
    }

    @Test
    void normalSpeedAndEmptyInputPassThrough() {
        short[] in = sine(22050, 1, 1, 220);
        assertArrayEquals(in, TimeStretch.stretch(in, 1, 22050, 1.0));
        assertEquals(0, TimeStretch.stretch(new short[0], 2, 44100, 1.5).length);
    }
}
