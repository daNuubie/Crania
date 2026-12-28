package com.osumania.audio;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Arrays;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import com.badlogic.gdx.files.FileHandle;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.MP3Decoder;
import javazoom.jl.decoder.OutputBuffer;

/** Decodes an audio file on a background thread into volume peaks (one value per BUCKET_MS). */
public class Waveform {
    public static final int BUCKET_MS = 10;

    public volatile float[] peaks;   // 0..1, null until ready
    public volatile boolean done;
    public volatile boolean failed;

    private float[] buf = new float[4096];
    private int count;

    public static Waveform load(final File file) {
        final Waveform w = new Waveform();
        Thread t = new Thread(() -> {
            try {
                if (file.getName().toLowerCase().endsWith(".mp3")) {
                    try (InputStream raw = new BufferedInputStream(new FileInputStream(file), 1 << 16)) {
                        w.decodeMp3(raw);
                    }
                } else {
                    try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
                        w.decode(in);
                    }
                }
            } catch (Throwable e) {
                w.failed = true;
                com.osumania.core.Log.warn("Waveform", "Could not read the audio for the waveform", e);
            } finally {
                w.done = true;
            }
        }, "waveform-decoder");
        t.setDaemon(true);
        t.start();
        return w;
    }

    /** Works for any file handle, including assets packed inside the game. */
    public static Waveform load(final FileHandle handle) {
        final Waveform w = new Waveform();
        Thread t = new Thread(() -> {
            try (InputStream raw = new BufferedInputStream(handle.read(), 1 << 16)) {
                if ("mp3".equalsIgnoreCase(handle.extension())) {
                    w.decodeMp3(raw);
                } else {
                    try (AudioInputStream in = AudioSystem.getAudioInputStream(raw)) {
                        w.decode(in);
                    }
                }
            } catch (Throwable e) {
                w.failed = true;
                com.osumania.core.Log.warn("Waveform", "Could not read the audio for the waveform", e);
            } finally {
                w.done = true;
            }
        }, "waveform-decoder");
        t.setDaemon(true);
        t.start();
        return w;
    }

    private void push(float v) {
        if (count == buf.length) buf = Arrays.copyOf(buf, buf.length * 2);
        buf[count++] = v;
    }

    private void decode(AudioInputStream in) throws Exception {
        AudioFormat base = in.getFormat();
        AudioFormat dec = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, base.getSampleRate(), 16,
                base.getChannels(), base.getChannels() * 2, base.getSampleRate(), false);
        try (AudioInputStream pcm = AudioSystem.getAudioInputStream(dec, in)) {
            int ch = dec.getChannels();
            int frameSize = ch * 2;
            int framesPerBucket = Math.max(1, (int) (dec.getSampleRate() / 1000f * BUCKET_MS));
            byte[] data = new byte[frameSize * 8192];
            int have = 0;
            float max = 0f;
            int framesInBucket = 0;
            while (true) {
                int r = pcm.read(data, have, data.length - have);
                if (r < 0) break;
                have += r;
                int frames = have / frameSize;
                for (int f = 0; f < frames; f++) {
                    int b = f * frameSize;
                    float amp = 0f;
                    for (int c = 0; c < ch; c++) {
                        short s = (short) ((data[b + 2 * c + 1] << 8) | (data[b + 2 * c] & 0xFF));
                        amp = Math.max(amp, Math.abs(s) / 32768f);
                    }
                    if (amp > max) max = amp;
                    if (++framesInBucket >= framesPerBucket) {
                        push(max);
                        max = 0f;
                        framesInBucket = 0;
                    }
                }
                int used = frames * frameSize;
                System.arraycopy(data, used, data, 0, have - used);
                have -= used;
            }
            if (framesInBucket > 0) push(max);
        }
        finish();
    }

    /**
     * mp3 goes through libgdx's own decoder (the one that plays the song), not through javax.sound: mp3spi's JLayer
     * clashes with the modified JLayer inside libgdx (NoSuchMethodError). RateAudio does the same.
     */
    private void decodeMp3(InputStream raw) throws Exception {
        Bitstream bitstream = new Bitstream(raw);
        MP3Decoder decoder = new MP3Decoder();
        OutputBuffer buffer = null;
        int ch = 2, framesPerBucket = 1, framesInBucket = 0;
        float max = 0f;
        try {
            while (true) {
                Header h = bitstream.readFrame();
                if (h == null) break;
                if (buffer == null) {
                    ch = h.mode() == Header.SINGLE_CHANNEL ? 1 : 2;
                    buffer = new OutputBuffer(ch, false);
                    decoder.setOutputBuffer(buffer);
                    framesPerBucket = Math.max(1, (int) (h.getSampleRate() / 1000f * BUCKET_MS));
                }
                try {
                    decoder.decodeFrame(h, bitstream);
                } catch (Exception ignored) {
                    // JLayer sometimes throws on a damaged frame; libgdx skips it the same way
                }
                bitstream.closeFrame();
                int len = buffer.reset();
                byte[] data = buffer.getBuffer();
                int frameSize = ch * 2;
                for (int b = 0; b + frameSize <= len; b += frameSize) {
                    float amp = 0f;
                    for (int c = 0; c < ch; c++) {
                        short sm = (short) ((data[b + 2 * c + 1] << 8) | (data[b + 2 * c] & 0xFF));
                        amp = Math.max(amp, Math.abs(sm) / 32768f);
                    }
                    if (amp > max) max = amp;
                    if (++framesInBucket >= framesPerBucket) {
                        push(max);
                        max = 0f;
                        framesInBucket = 0;
                    }
                }
            }
        } finally {
            try {
                bitstream.close();
            } catch (Exception ignored) {
                // nothing left to free
            }
        }
        if (buffer == null) throw new java.io.IOException("Empty MP3");
        if (framesInBucket > 0) push(max);
        finish();
    }

    /** Turns the collected buckets into peaks scaled to 0..1. */
    private void finish() {
        float[] out = Arrays.copyOf(buf, count);
        float top = 0.01f;
        for (float v : out) top = Math.max(top, v);
        for (int i = 0; i < out.length; i++) out[i] = (float) Math.pow(out[i] / top, 0.6);
        peaks = out;
    }
}
