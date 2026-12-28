package com.osumania.audio;

/**
 * Changes the speed of 16-bit PCM audio without changing its pitch (WSOLA: overlap-add of short Hann-windowed
 * pieces, each piece picked from a small search range so it lines up with the one before it).
 * Good for rates from about 0.5x to 2x, which is what Half Time / Double Time need.
 */
public final class TimeStretch {
    private static final int WIN = 2048;          // piece length (samples) at 44.1 kHz; scaled for other sample rates
    private static final int SEARCH_FRACTION = 4; // search +- WIN / 4 around the nominal position
    private static final int STRIDE = 4;          // compare every 4th sample and every 2nd position: fast enough, good enough

    private TimeStretch() {}

    /**
     * @param in interleaved samples
     * @param rate 2.0 = twice as fast (output is half as long), 0.5 = half speed
     * @return interleaved samples of the stretched audio, same sample rate and channel count
     */
    public static short[] stretch(short[] in, int channels, int sampleRate, double rate) {
        if (channels < 1) throw new IllegalArgumentException("channels");
        if (rate <= 0) throw new IllegalArgumentException("rate");
        int frames = in.length / channels;
        if (frames == 0 || Math.abs(rate - 1.0) < 1e-9) return in.clone();

        int win = Math.max(256, (int) Math.round(WIN * sampleRate / 44100.0));
        win &= ~1;
        int hop = win / 2;
        int range = win / SEARCH_FRACTION;
        double inStep = hop * rate;

        // mono mix, used only for finding the best alignment (every channel then uses the same offset)
        int pad = win + 2 * range + 8;
        float[] mono = new float[frames + pad];
        for (int i = 0; i < frames; i++) {
            int s = 0;
            for (int c = 0; c < channels; c++) s += in[i * channels + c];
            mono[i] = s / (float) channels;
        }

        float[] hann = new float[win];
        for (int i = 0; i < win; i++) hann[i] = (float) (0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / win));

        int outFrames = (int) Math.ceil(frames / rate);
        int pieces = outFrames / hop + 2;
        float[][] out = new float[channels][(pieces + 1) * hop + win];

        int prev = 0;   // where the last piece started in the input
        for (int k = 0; k < pieces; k++) {
            int nominal = (int) Math.round(k * inStep);
            int pos;
            if (k == 0) {
                pos = 0;
            } else {
                // the natural continuation of the last piece is what the new piece's start should look like
                int target = prev + hop;
                int lo = Math.max(0, nominal - range), hi = nominal + range;
                if (lo > frames) lo = frames;
                if (hi > frames) hi = frames;
                double best = Double.MAX_VALUE;
                pos = Math.max(lo, Math.min(hi, nominal));
                for (int cand = lo; cand <= hi; cand += 2) {
                    double diff = 0;
                    for (int i = 0; i < hop; i += STRIDE) diff += Math.abs(mono[cand + i] - mono[target + i]);
                    if (diff < best) {
                        best = diff;
                        pos = cand;
                    }
                }
            }
            prev = pos;
            int o = k * hop;
            for (int c = 0; c < channels; c++) {
                float[] oc = out[c];
                for (int i = 0; i < win; i++) {
                    int src = pos + i;
                    if (src >= frames) break;
                    oc[o + i] += hann[i] * in[src * channels + c];
                }
            }
        }

        short[] res = new short[outFrames * channels];
        for (int c = 0; c < channels; c++) {
            for (int i = 0; i < outFrames; i++) {
                float v = out[c][i];
                if (v > 32767f) v = 32767f;
                else if (v < -32768f) v = -32768f;
                res[i * channels + c] = (short) Math.round(v);
            }
        }
        return res;
    }
}
