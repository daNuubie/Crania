package com.osumania.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.File;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.files.FileHandle;

/** The sped-up copy of a song: same samples, a different sample rate, so it lasts 1 / rate as long. */
class RateAudioTest {

    private static File sine(File dir, int sampleRate, double seconds) throws Exception {
        int frames = (int) (sampleRate * seconds);
        byte[] d = new byte[frames * 4];   // stereo, 16 bit
        for (int i = 0; i < frames; i++) {
            short v = (short) (Math.sin(i * 2 * Math.PI * 440 / sampleRate) * 12000);
            for (int c = 0; c < 2; c++) {
                d[(i * 2 + c) * 2] = (byte) v;
                d[(i * 2 + c) * 2 + 1] = (byte) (v >> 8);
            }
        }
        File f = new File(dir, "src.wav");
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(d), new AudioFormat(sampleRate, 16, 2, true, false), frames),
                AudioFileFormat.Type.WAVE, f);
        return f;
    }

    @Test
    void rateScalesTheLength() throws Exception {
        File dir = java.nio.file.Files.createTempDirectory("ratetest").toFile();
        File src = sine(dir, 44100, 1.0);
        for (double rate : new double[]{0.5, 1.5, 2.0, 4.0}) {
            File out = RateAudio.make(new FileHandle(src), rate);
            try (AudioInputStream in = AudioSystem.getAudioInputStream(out)) {
                AudioFormat f = in.getFormat();
                assertEquals(44100 * rate, f.getSampleRate(), 1.0);
                assertEquals(2, f.getChannels());
                assertEquals(1.0 / rate, in.getFrameLength() / (double) f.getSampleRate(), 0.001);
            } finally {
                out.delete();
            }
        }
        src.delete();
        dir.delete();
    }
}
