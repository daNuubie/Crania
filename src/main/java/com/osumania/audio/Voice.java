package com.osumania.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.osumania.core.Settings;

/**
 * Spoken lines and stings for the intro and outro.
 *
 * A line is looked up first in the "voice" folder next to the game (so you can drop in your own
 * recording: voice/welcome.wav, voice/goodbye.wav, .ogg and .mp3 work too), then in the built-in assets.
 */
public final class Voice {
    public static final class Clip {
        public final Sound sound;
        public final float seconds;   // length, used to time the screens

        Clip(Sound sound, float seconds) {
            this.sound = sound;
            this.seconds = seconds;
        }

        public void play() {
            if (sound != null) sound.play(Settings.effectVol());
        }

        public void dispose() {
            if (sound != null) sound.dispose();
        }
    }

    private Voice() {}

    /** Loads a clip by name (for example "welcome"). Never throws; the clip has no sound if nothing could be loaded. */
    public static Clip load(String name, float fallbackSeconds) {
        FileHandle f = findCustom(name);
        if (f == null) {
            FileHandle builtin = Gdx.files.internal("voice/" + name + ".wav");
            if (builtin.exists()) f = builtin;
        }
        if (f == null) return new Clip(null, fallbackSeconds);
        try {
            Sound s = Gdx.audio.newSound(f);
            float secs = f.extension().equalsIgnoreCase("wav") ? wavSeconds(f, fallbackSeconds) : spiSeconds(f, fallbackSeconds);
            return new Clip(s, secs);
        } catch (Throwable t) {
            Gdx.app.error("Voice", "Could not load " + f.path(), t);
            return new Clip(null, fallbackSeconds);
        }
    }

    private static FileHandle findCustom(String name) {
        for (String ext : new String[]{"wav", "ogg", "mp3"}) {
            FileHandle f = Gdx.files.local("voice/" + name + "." + ext);
            if (f.exists() && !f.isDirectory()) return f;
        }
        return null;
    }

    /** Length of an .ogg or .mp3 file, read through the mp3spi / vorbisspi libraries the game already ships. */
    private static float spiSeconds(FileHandle f, float fallback) {
        try {
            javax.sound.sampled.AudioFileFormat fmt = javax.sound.sampled.AudioSystem.getAudioFileFormat(f.file());
            Object d = fmt.properties().get("duration");
            if (d instanceof Number) {
                float s = ((Number) d).longValue() / 1_000_000f;
                if (s > 0.05f) return s;
            }
        } catch (Throwable t) {
            // no decoder or unreadable header: use the guess
            com.osumania.core.Log.info("Voice", "Could not read the length of " + f.name() + ", using the default (" + t.getClass().getSimpleName() + ")");
        }
        return fallback;
    }

    /** Length of a PCM .wav file in seconds, read from its header. */
    private static float wavSeconds(FileHandle f, float fallback) {
        try {
            byte[] h = f.readBytes();
            if (h.length < 44 || h[0] != 'R' || h[1] != 'I' || h[2] != 'F' || h[3] != 'F') return fallback;
            int pos = 12, byteRate = 0, dataSize = 0;
            while (pos + 8 <= h.length) {
                String id = new String(h, pos, 4, "US-ASCII");
                int size = (h[pos + 4] & 0xFF) | (h[pos + 5] & 0xFF) << 8 | (h[pos + 6] & 0xFF) << 16 | (h[pos + 7] & 0xFF) << 24;
                if (id.equals("fmt ") && pos + 20 <= h.length) {
                    byteRate = (h[pos + 16] & 0xFF) | (h[pos + 17] & 0xFF) << 8 | (h[pos + 18] & 0xFF) << 16 | (h[pos + 19] & 0xFF) << 24;
                } else if (id.equals("data")) {
                    dataSize = size > 0 ? size : h.length - pos - 8;
                    break;
                }
                pos += 8 + size + (size & 1);
            }
            if (byteRate <= 0 || dataSize <= 0) return fallback;
            return dataSize / (float) byteRate;
        } catch (Throwable t) {
            com.osumania.core.Log.info("Voice", "Could not read the .wav header of " + f.name() + ", using the default length (" + t.getClass().getSimpleName() + ")");
            return fallback;
        }
    }
}
