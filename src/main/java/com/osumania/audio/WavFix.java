package com.osumania.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * libGDX only plays 16-bit PCM WAV files, but osu! skins and beatmaps ship hitsounds as 24-bit, 32-bit, 8-bit or
 * 32-bit float WAVs. This rewrites such a file as a plain 16-bit PCM WAV with the same channels and sample rate.
 * Pure Java, no libGDX.
 */
public final class WavFix {
    private WavFix() {}

    /**
     * @return the file as 16-bit PCM WAV bytes, or null when it cannot be read or converted
     *         (not a WAV, more than 2 channels, a compressed format, ...)
     */
    public static byte[] to16BitPcm(byte[] wav) {
        try {
            return convert(wav);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static byte[] convert(byte[] wav) {
        if (wav == null || wav.length < 12) return null;
        ByteBuffer in = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        if (in.getInt(0) != 0x46464952 || in.getInt(8) != 0x45564157) return null;

        int format = -1, channels = 0, rate = 0, bits = 0;
        int dataStart = -1, dataLen = 0;
        int pos = 12;
        while (pos + 8 <= wav.length) {
            int id = in.getInt(pos);
            long size = in.getInt(pos + 4) & 0xFFFFFFFFL;
            int body = pos + 8;
            if (id == 0x20746d66) {
                if (size < 16 || body + 16 > wav.length) return null;
                format = in.getShort(body) & 0xFFFF;
                channels = in.getShort(body + 2) & 0xFFFF;
                rate = in.getInt(body + 4);
                bits = in.getShort(body + 14) & 0xFFFF;
                if (format == 0xFFFE && size >= 26 && body + 26 <= wav.length) format = in.getShort(body + 24) & 0xFFFF;
            } else if (id == 0x61746164) {
                dataStart = body;
                dataLen = (int) Math.min(size, wav.length - body);   // a streamed file may claim more than it has
                break;
            }
            long next = body + size + (size & 1);   // chunks are padded to an even size
            if (next > wav.length) break;
            pos = (int) next;
        }
        if (format < 0 || dataStart < 0 || channels < 1 || channels > 2 || rate <= 0) return null;
        boolean pcm = format == 1, flt = format == 3;
        if (!pcm && !flt) return null;
        if (pcm && bits != 8 && bits != 16 && bits != 24 && bits != 32) return null;
        if (flt && bits != 32 && bits != 64) return null;

        int bytesPer = bits / 8;
        int samples = dataLen / bytesPer;
        samples -= samples % channels;   // whole frames only
        byte[] out = new byte[44 + samples * 2];
        ByteBuffer o = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN);
        o.putInt(0x46464952).putInt(36 + samples * 2).putInt(0x45564157);
        o.putInt(0x20746d66).putInt(16).putShort((short) 1).putShort((short) channels).putInt(rate)
                .putInt(rate * channels * 2).putShort((short) (channels * 2)).putShort((short) 16);
        o.putInt(0x61746164).putInt(samples * 2);

        for (int i = 0; i < samples; i++) {
            int p = dataStart + i * bytesPer;
            short s;
            if (pcm) {
                switch (bits) {
                    case 8:  s = (short) (((wav[p] & 0xFF) - 128) << 8); break;
                    case 16: s = in.getShort(p); break;
                    case 24: s = (short) ((wav[p + 1] & 0xFF) | (wav[p + 2] << 8)); break;   // the top 16 bits
                    default: s = (short) (in.getInt(p) >> 16); break;
                }
            } else {
                double v = bits == 32 ? in.getFloat(p) : in.getDouble(p);
                if (Double.isNaN(v)) v = 0;
                s = (short) Math.round(Math.max(-1.0, Math.min(1.0, v)) * 32767.0);
            }
            o.putShort(s);
        }
        return out;
    }
}