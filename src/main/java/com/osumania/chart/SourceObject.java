package com.osumania.chart;

/**
 * One hit object of a non-mania map, in a form that does not care which game it came from.
 * Positions are normalised to 0..1 (nx left to right, ny top to bottom); NaN means "this mode has no position"
 * (taiko only has Don and Kat, so the converter must not invent a spatial layout for it).
 * No libGDX in here, so the whole converter can be tested on its own.
 */
record SourceObject(Kind kind, double nx, double ny, long time, long end, Colour colour, boolean big,
                    boolean newCombo, int hitSound, SampleInfo sample) {

    /** TAP = circle / Don / Kat / fruit. LONG = slider / drumroll / juice stream. SPIN = spinner / swell / bananas. */
    enum Kind { TAP, LONG, SPIN }

    /** Taiko drum side. NONE for every other mode. */
    enum Colour { NONE, DON, KAT }

    /** Which game the map was made for. The number is the Mode line of the .osu file. */
    enum Mode {
        STANDARD(0), TAIKO(1), CATCH(2);

        final int osuMode;

        Mode(int osuMode) {
            this.osuMode = osuMode;
        }

        static Mode of(int osuMode) {
            for (Mode m : values()) if (m.osuMode == osuMode) return m;
            throw new IllegalArgumentException("not a convertible mode: " + osuMode);
        }
    }

    /** The osu! hitsample of an object, copied onto every note made from it. */
    record SampleInfo(int normalSet, int additionSet, int index, int volume, String file) {
        static final SampleInfo NONE = new SampleInfo(0, 0, 0, 0, "");
    }

    boolean hasSpatial() {
        return !Double.isNaN(nx);
    }

    long duration() {
        return Math.max(0, end - time);
    }

    /** Whistle (2), finish (4) and clap (8) bits of the hitsound. */
    boolean finish() {
        return (hitSound & 4) != 0;
    }

    boolean clap() {
        return (hitSound & 8) != 0;
    }

    boolean whistle() {
        return (hitSound & 2) != 0;
    }
}
