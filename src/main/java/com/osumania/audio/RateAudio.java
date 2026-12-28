package com.osumania.audio;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import com.badlogic.gdx.files.FileHandle;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.MP3Decoder;
import javazoom.jl.decoder.OutputBuffer;

/**
 * Makes a copy of a song that plays faster or slower, so a Music can follow the replay playback rate.
 * libgdx cannot change the speed of a Music, so the copy is a WAV with the same samples but a different sample
 * rate in its header (like turning a record faster: the pitch moves with the speed). A Music can seek in it, which
 * a Sound with setPitch cannot.
 *
 * Two steps, because decoding mp3 / ogg takes seconds: {@link #decode} turns the song into a plain WAV once (and
 * remembers it), then {@link #make} copies that WAV with a new header, which is quick. Both block, so call them
 * on a background thread.
 */
public final class RateAudio {
    /** Fastest rate that still gets sound. Above it the sample rate gets too high for the audio device. */
    public static final double MAX_RATE = 4.0;

    /** A song decoded to 16-bit PCM in a temporary WAV (at its normal speed). */
    public static final class Decoded {
        final File wav;
        final int sampleRate, channels;
        final long dataBytes;
        final String key;

        Decoded(File wav, int sampleRate, int channels, long dataBytes, String key) {
            this.wav = wav;
            this.sampleRate = sampleRate;
            this.channels = channels;
            this.dataBytes = dataBytes;
            this.key = key;
        }
    }

    private static Decoded cached;   // the last song, so a restart or a new rate does not decode again
    private static File stretchFile;   // the last pitch-preserving copy, kept so a restart does not stretch again
    private static String stretchKey = "";

    private RateAudio() {}

    /** Decodes the song into a temporary WAV, or returns the one made before for the same file. */
    public static synchronized Decoded decode(FileHandle song) throws Exception {
        String key = song.path() + "|" + song.length() + "|" + song.lastModified();
        if (cached != null && cached.key.equals(key) && cached.wav.exists()) return cached;
        if (cached != null) cached.wav.delete();
        cached = null;
        File out = File.createTempFile("osumania-song-", ".wav");
        out.deleteOnExit();
        if ("mp3".equalsIgnoreCase(song.extension())) {
            // Not through javax.sound: mp3spi's JLayer clashes with the modified JLayer inside libgdx (NoSuchMethodError).
            // libgdx's own decoder, the one that plays the song in the game, has no such problem.
            try {
                cached = decodeMp3(song, out, key);
                return cached;
            } catch (Exception e) {
                out.delete();
                throw e;
            }
        }
        try (InputStream raw = new BufferedInputStream(song.read(), 1 << 16);
             AudioInputStream in = AudioSystem.getAudioInputStream(raw)) {
            AudioFormat base = in.getFormat();
            int ch = base.getChannels();
            int sr = Math.round(base.getSampleRate());
            AudioFormat dec = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, base.getSampleRate(), 16, ch, ch * 2,
                    base.getSampleRate(), false);
            long dataBytes = 0;
            try (AudioInputStream pcm = AudioSystem.getAudioInputStream(dec, in);
                 OutputStream os = new java.io.BufferedOutputStream(new FileOutputStream(out), 1 << 16)) {
                os.write(header(0, sr, ch));   // sizes are patched below, once the length is known
                byte[] buf = new byte[1 << 16];
                int r;
                while ((r = pcm.read(buf)) >= 0) {
                    os.write(buf, 0, r);
                    dataBytes += r;
                }
            }
            try (RandomAccessFile f = new RandomAccessFile(out, "rw")) {
                f.write(header(dataBytes, sr, ch));
            }
            cached = new Decoded(out, sr, ch, dataBytes, key);
            return cached;
        } catch (Exception e) {
            out.delete();
            throw e;
        }
    }

    private static Decoded decodeMp3(FileHandle song, File out, String key) throws Exception {
        Bitstream bitstream = new Bitstream(song.read());
        MP3Decoder decoder = new MP3Decoder();
        OutputBuffer buffer = null;
        int channels = 2, sampleRate = 44100;
        long dataBytes = 0;
        try (OutputStream os = new java.io.BufferedOutputStream(new FileOutputStream(out), 1 << 16)) {
            os.write(header(0, sampleRate, channels));
            while (true) {
                Header h = bitstream.readFrame();
                if (h == null) break;
                if (buffer == null) {
                    channels = h.mode() == Header.SINGLE_CHANNEL ? 1 : 2;
                    sampleRate = h.getSampleRate();
                    buffer = new OutputBuffer(channels, false);
                    decoder.setOutputBuffer(buffer);
                }
                try {
                    decoder.decodeFrame(h, bitstream);
                } catch (Exception ignored) {
                    // JLayer sometimes throws on a damaged frame; libgdx skips it the same way
                }
                bitstream.closeFrame();
                int len = buffer.reset();
                os.write(buffer.getBuffer(), 0, len);
                dataBytes += len;
            }
        } finally {
            try {
                bitstream.close();
            } catch (Exception ignored) {
                // nothing left to free
            }
        }
        if (buffer == null) throw new java.io.IOException("Empty MP3: " + song.path());
        try (RandomAccessFile f = new RandomAccessFile(out, "rw")) {
            f.write(header(dataBytes, sampleRate, channels));
        }
        return new Decoded(out, sampleRate, channels, dataBytes, key);
    }

    /** A temporary WAV that plays the decoded song {@code rate} times as fast. A copy of the file with a new header. */
    public static File make(Decoded d, double rate) throws Exception {
        File out = File.createTempFile("osumania-rate-", ".wav");
        out.deleteOnExit();
        try {
            java.nio.file.Files.copy(d.wav.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            int newRate = Math.max(2000, (int) Math.round(d.sampleRate * rate));
            try (RandomAccessFile f = new RandomAccessFile(out, "rw")) {
                f.write(header(d.dataBytes, newRate, d.channels));
            }
        } catch (Exception e) {
            out.delete();
            throw e;
        }
        return out;
    }

    /** Slowest and fastest rate {@link #makeStretched} handles well. Outside it the pitch moves with the speed instead. */
    public static final double MIN_STRETCH = 0.5, MAX_STRETCH = 2.0;

    /**
     * A temporary WAV that plays the decoded song {@code rate} times as fast with the pitch unchanged (Half Time /
     * Double Time). The same file is handed out again for the same song and rate; give it back with {@link #discard}.
     * Blocks for a second or two on a long song, so call it on a background thread.
     */
    public static synchronized File makeStretched(Decoded d, double rate) throws Exception {
        String key = d.key + "|" + rate;
        if (stretchFile != null && stretchKey.equals(key) && stretchFile.exists()) return stretchFile;
        if (stretchFile != null) stretchFile.delete();
        stretchFile = null;
        stretchKey = "";
        byte[] raw = java.nio.file.Files.readAllBytes(d.wav.toPath());
        int n = (int) ((raw.length - 44L) / 2);
        short[] pcm = new short[n];
        for (int i = 0; i < n; i++) pcm[i] = (short) ((raw[44 + 2 * i] & 0xFF) | (raw[45 + 2 * i] << 8));
        raw = null;
        short[] out = TimeStretch.stretch(pcm, d.channels, d.sampleRate, rate);
        pcm = null;
        File f = File.createTempFile("osumania-stretch-", ".wav");
        f.deleteOnExit();
        try (OutputStream os = new java.io.BufferedOutputStream(new FileOutputStream(f), 1 << 16)) {
            os.write(header(out.length * 2L, d.sampleRate, d.channels));
            byte[] buf = new byte[1 << 16];
            int at = 0;
            for (int i = 0; i < out.length; i++) {
                buf[at++] = (byte) out[i];
                buf[at++] = (byte) (out[i] >> 8);
                if (at == buf.length) {
                    os.write(buf, 0, at);
                    at = 0;
                }
            }
            os.write(buf, 0, at);
        } catch (Exception e) {
            f.delete();
            throw e;
        }
        stretchFile = f;
        stretchKey = key;
        return f;
    }

    /** Deletes a file made by {@link #make} or {@link #makeStretched}, except the stretched copy kept for restarts. */
    public static synchronized void discard(File f) {
        if (f == null || f.equals(stretchFile)) return;
        f.delete();
    }

    /** Decode and make in one go (blocking). */
    public static File make(FileHandle song, double rate) throws Exception {
        return make(decode(song), rate);
    }

    /** The 44-byte header of a 16-bit PCM WAV. */
    static byte[] header(long dataBytes, int sampleRate, int channels) {
        byte[] h = new byte[44];
        put(h, 0, "RIFF");
        le32(h, 4, 36 + dataBytes);
        put(h, 8, "WAVE");
        put(h, 12, "fmt ");
        le32(h, 16, 16);
        le16(h, 20, 1);
        le16(h, 22, channels);
        le32(h, 24, sampleRate);
        le32(h, 28, (long) sampleRate * channels * 2);
        le16(h, 32, channels * 2);
        le16(h, 34, 16);
        put(h, 36, "data");
        le32(h, 40, dataBytes);
        return h;
    }

    private static void put(byte[] h, int at, String s) {
        for (int i = 0; i < s.length(); i++) h[at + i] = (byte) s.charAt(i);
    }

    private static void le16(byte[] h, int at, int v) {
        h[at] = (byte) v;
        h[at + 1] = (byte) (v >> 8);
    }

    private static void le32(byte[] h, int at, long v) {
        for (int i = 0; i < 4; i++) h[at + i] = (byte) (v >> (8 * i));
    }
}
