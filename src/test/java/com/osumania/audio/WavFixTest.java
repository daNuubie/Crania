package com.osumania.audio;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import org.junit.jupiter.api.Test;

class WavFixTest {
    /** A WAV with the given format tag / bit depth and raw sample bytes. */
    private static byte[] wav(int tag, int channels, int rate, int bits, byte[] data, boolean extensible) {
        int fmtSize = extensible ? 40 : 16;
        ByteBuffer b = ByteBuffer.allocate(12 + 8 + fmtSize + 8 + data.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(b.capacity() - 8).putInt(0x45564157);
        b.putInt(0x20746d66).putInt(fmtSize).putShort((short) (extensible ? 0xFFFE : tag)).putShort((short) channels)
                .putInt(rate).putInt(rate * channels * bits / 8).putShort((short) (channels * bits / 8)).putShort((short) bits);
        if (extensible) {
            b.putShort((short) 22).putShort((short) bits).putInt(3).putShort((short) tag);
            b.put(new byte[14]);
        }
        b.putInt(0x61746164).putInt(data.length).put(data);
        return b.array();
    }

    private static short[] samples(byte[] out) {
        ByteBuffer b = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(1, b.getShort(20), "PCM");
        assertEquals(16, b.getShort(34), "16 bits");
        int n = b.getInt(40) / 2;
        short[] s = new short[n];
        for (int i = 0; i < n; i++) s[i] = b.getShort(44 + i * 2);
        return s;
    }

    @Test
    void twentyFourBitBecomesItsTop16Bits() {
        // samples: 0x7FFFFF (max), 0x800000 (min), 0x123456
        byte[] d = {(byte) 0xFF, (byte) 0xFF, 0x7F, 0x00, 0x00, (byte) 0x80, 0x56, 0x34, 0x12};
        byte[] out = WavFix.to16BitPcm(wav(1, 1, 44100, 24, d, false));
        assertArrayEquals(new short[]{32767, -32768, 0x1234}, samples(out));
        ByteBuffer b = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(44100, b.getInt(24));
        assertEquals(1, b.getShort(22));
    }

    @Test
    void floatWavBecomesPcmAndIsClamped() {
        ByteBuffer d = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
        d.putFloat(0f).putFloat(0.5f).putFloat(-1f).putFloat(3f);   // 3.0 is beyond full scale
        byte[] out = WavFix.to16BitPcm(wav(3, 2, 48000, 32, d.array(), false));
        assertArrayEquals(new short[]{0, 16384, -32767, 32767}, samples(out));
        assertEquals(2, ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).getShort(22), "stereo is kept");
    }

    @Test
    void extensibleFloatHeaderIsUnderstood() {
        ByteBuffer d = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        d.putFloat(1f).putFloat(-0.5f);
        assertArrayEquals(new short[]{32767, -16383}, samples(WavFix.to16BitPcm(wav(3, 1, 44100, 32, d.array(), true))));
    }

    @Test
    void eightAndThirtyTwoBitPcm() {
        assertArrayEquals(new short[]{0, 127 << 8, -128 << 8},
                samples(WavFix.to16BitPcm(wav(1, 1, 22050, 8, new byte[]{(byte) 128, (byte) 255, 0}, false))));
        ByteBuffer d = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        d.putInt(0x40000000).putInt(Integer.MIN_VALUE);
        assertArrayEquals(new short[]{0x4000, -32768}, samples(WavFix.to16BitPcm(wav(1, 1, 44100, 32, d.array(), false))));
    }

    @Test
    void unsupportedAndDamagedFilesGiveNull() {
        assertNull(WavFix.to16BitPcm(null));
        assertNull(WavFix.to16BitPcm(new byte[]{1, 2, 3}));
        assertNull(WavFix.to16BitPcm(wav(2, 1, 44100, 4, new byte[8], false)), "ADPCM is not handled");
        assertNull(WavFix.to16BitPcm(wav(1, 6, 44100, 24, new byte[36], false)), "libGDX does not play 6 channels");
        byte[] ok = wav(1, 1, 44100, 24, new byte[9], false);
        assertNull(WavFix.to16BitPcm(java.util.Arrays.copyOf(ok, 30)), "cut inside the header");
    }

    @Test
    void aDataChunkThatClaimsTooMuchIsCutToWhatIsThere() {
        byte[] w = wav(1, 1, 44100, 24, new byte[]{1, 2, 3, 4, 5, 6}, false);
        ByteBuffer.wrap(w).order(ByteOrder.LITTLE_ENDIAN).putInt(w.length - 6 - 4, 6000);   // claims 6000 bytes
        assertEquals(2, samples(WavFix.to16BitPcm(w)).length);
    }
}
