package com.osumania.gameplay;

import com.osumania.chart.KeyConverter;

/**
 * Gameplay modifiers, picked on the Mods screen (Song Select > Mods, or F1). They last until the game closes, so a
 * leftover Auto can never surprise you tomorrow.
 *
 * Use the set methods: they turn off the mods that cannot be combined with the one you switch on.
 * A play screen takes a {@link State} snapshot once per run, so the picture cannot change under a running chart and a
 * replay can carry the mods of the run it recorded.
 */
public final class Mods {
    public static boolean easy, hardRock, noFail, hidden, fadeIn, flashlight, mirror, random, holdOff, noRelease,
            suddenDeath, perfect, auto;
    /**
     * Key Convert: 0 = off, 1 to 9 = play every chart with that many keys. (-1 is the old on/off Key Convert; only
     * a replay made with it carries that.)
     */
    public static int keyTarget;
    /** Song speed: below 1 is Half Time, above 1 is Double Time. The pitch stays the same. 0.5 to 2.0 in steps of 0.05. */
    public static double rate = 1.0;
    private static final int RATE_SHIFT = 16;   // the rate lives above the flag bits of a mod bit field (bits 16-23)
    private static final int KEY_SHIFT = 24;    // Key Convert target, 4 bits (bits 24-27); 0 = off
    private static final int LEGACY_KEY_BIT = 13;   // the old Key Convert switch: bit 13 set, no target bits
    public static final double RATE_MIN = 0.5, RATE_MAX = 2.0, RATE_STEP = 0.05;

    private Mods() {}

    public static void setRate(double v) {
        rate = snapRate(v);
    }

    /** Rounds to the nearest step and keeps it in range, so the same rate always compares equal. */
    public static double snapRate(double v) {
        double r = Math.round(Math.max(RATE_MIN, Math.min(RATE_MAX, v)) / RATE_STEP) * RATE_STEP;
        return Math.round(r * 100.0) / 100.0;
    }

    /** Score multiplier for a rate: faster is worth more (1.5x = x1.12), slower is worth less (0.75x = x0.7). */
    public static double rateMultiplier(double r) {
        if (r > 1.0) return 1.0 + 0.24 * (r - 1.0);
        if (r < 1.0) return Math.max(0.3, 1.0 - 1.2 * (1.0 - r));
        return 1.0;
    }

    /** "HT 0.75x" / "DT 1.25x", or "" at normal speed. */
    public static String rateCode(double r) {
        if (Math.abs(r - 1.0) < 1e-9) return "";
        return String.format(java.util.Locale.US, "%s %.2fx", r < 1.0 ? "HT" : "DT", r);
    }

    public static void setEasy(boolean v) {
        easy = v;
        if (v) hardRock = false;
    }

    public static void setHardRock(boolean v) {
        hardRock = v;
        if (v) easy = false;
    }

    public static void setNoFail(boolean v) {
        noFail = v;
        if (v) { suddenDeath = false; perfect = false; }
    }

    public static void setHidden(boolean v) {
        hidden = v;
        if (v) { fadeIn = false; flashlight = false; }
    }

    public static void setFadeIn(boolean v) {
        fadeIn = v;
        if (v) { hidden = false; flashlight = false; }
    }

    public static void setFlashlight(boolean v) {
        flashlight = v;
        if (v) { hidden = false; fadeIn = false; }
    }

    public static void setMirror(boolean v) {
        mirror = v;
        if (v) random = false;
    }

    public static void setRandom(boolean v) {
        random = v;
        if (v) mirror = false;
    }

    public static void setHoldOff(boolean v) {
        holdOff = v;
        if (v) noRelease = false;
    }

    public static void setNoRelease(boolean v) {
        noRelease = v;
        if (v) holdOff = false;
    }

    public static void setSuddenDeath(boolean v) {
        suddenDeath = v;
        if (v) { perfect = false; auto = false; noFail = false; }
    }

    public static void setPerfect(boolean v) {
        perfect = v;
        if (v) { suddenDeath = false; auto = false; noFail = false; }
    }

    /** 0 = off, 1 to 9 = play every chart with that many keys. */
    public static void setKeyTarget(int k) {
        keyTarget = Math.max(0, Math.min(KeyConverter.MAX_KEYS, k));
    }

    /** "Off", or "4K". */
    public static String keyTargetText(int k) {
        if (k == 0) return "Off";
        return k < 0 ? "KC" : k + "K";
    }

    public static void setAuto(boolean v) {
        auto = v;
        if (v) { suddenDeath = false; perfect = false; }
    }

    public static void clear() {
        easy = hardRock = noFail = hidden = fadeIn = flashlight = mirror = random = holdOff = noRelease = false;
        suddenDeath = perfect = auto = false;
        keyTarget = 0;
        rate = 1.0;
    }

    /** The mods that are on right now, frozen. */
    public static State current() {
        return new State(easy, hardRock, noFail, hidden, fadeIn, flashlight, mirror, random, holdOff, noRelease,
                suddenDeath, perfect, auto, keyTarget, rate);
    }

    public static int count() {
        return current().count();
    }

    public static boolean any() {
        return count() > 0;
    }

    /** Score multiplier of the active mods. */
    public static double multiplier() {
        return current().multiplier();
    }

    /** Short names of the active mods, like "EZ HD". Empty when there are none. */
    public static String summary() {
        return current().summary();
    }

    /** An unchangeable copy of a set of mods. Also what a replay stores (as a bit field). */
    public static final class State {
        public final boolean easy, hardRock, noFail, hidden, fadeIn, flashlight, mirror, random, holdOff, noRelease,
                suddenDeath, perfect, auto;
        /** Key Convert target: 0 = off, 1 to 9 = that many keys, -1 = the old on/off version (old replays). */
        public final int keyTarget;
        /** Song speed of the run (1.0 = normal). */
        public final double rate;

        State(boolean easy, boolean hardRock, boolean noFail, boolean hidden, boolean fadeIn, boolean flashlight,
              boolean mirror, boolean random, boolean holdOff, boolean noRelease, boolean suddenDeath,
              boolean perfect, boolean auto, int keyTarget, double rate) {
            this.rate = rate;
            this.easy = easy;
            this.hardRock = hardRock;
            this.noFail = noFail;
            this.hidden = hidden;
            this.fadeIn = fadeIn;
            this.flashlight = flashlight;
            this.mirror = mirror;
            this.random = random;
            this.holdOff = holdOff;
            this.noRelease = noRelease;
            this.suddenDeath = suddenDeath;
            this.perfect = perfect;
            this.auto = auto;
            this.keyTarget = keyTarget;
        }

        /** True when the run is played with another key count than the chart's own. */
        public boolean convertsKeys() {
            return keyTarget != 0;
        }

        public int count() {
            int n = 0;
            for (boolean b : flags()) if (b) n++;
            if (keyTarget != 0) n++;
            if (rate != 1.0) n++;
            return n;
        }

        public boolean any() {
            return count() > 0;
        }

        private boolean[] flags() {
            return new boolean[]{easy, hardRock, noFail, hidden, fadeIn, flashlight, mirror, random, holdOff,
                    noRelease, suddenDeath, perfect, auto};
        }

        /** Overall Difficulty used for the hit windows. Easy halves it, Hard Rock raises it by 40% (max 10). */
        public double od(double chartOd) {
            if (easy) return chartOd * 0.5;
            if (hardRock) return Math.min(10.0, chartOd * 1.4);
            return chartOd;
        }

        /** HP Drain used for the health bar. Same rules as {@link #od}. */
        public double hp(double chartHp) {
            if (easy) return chartHp * 0.5;
            if (hardRock) return Math.min(10.0, chartHp * 1.4);
            return chartHp;
        }

        /**
         * Score multiplier. Easy and No Fail halve the score, Hold Off, No Release and Key Convert (any key count) take 10% off,
         * Hard Rock, Hidden and Fade In add 6%, Flashlight adds 12%.
         */
        public double multiplier() {
            double m = 1.0;
            if (easy) m *= 0.5;
            if (noFail) m *= 0.5;
            if (holdOff || noRelease) m *= 0.9;
            if (keyTarget != 0) m *= 0.9;
            m *= rateMultiplier(rate);
            if (hardRock) m *= 1.06;
            if (hidden || fadeIn) m *= 1.06;
            if (flashlight) m *= 1.12;
            return m;
        }

        public String summary() {
            StringBuilder sb = new StringBuilder();
            add(sb, easy, "EZ");
            add(sb, hardRock, "HR");
            add(sb, noFail, "NF");
            add(sb, hidden, "HD");
            add(sb, fadeIn, "FI");
            add(sb, flashlight, "FL");
            add(sb, mirror, "MR");
            add(sb, random, "RD");
            add(sb, holdOff, "HO");
            add(sb, noRelease, "NR");
            add(sb, suddenDeath, "SD");
            add(sb, perfect, "PF");
            add(sb, auto, "AT");
            add(sb, keyTarget != 0, keyTarget < 0 ? "KC" : "KC" + keyTarget);
            add(sb, rate != 1.0, rateCode(rate));
            return sb.toString();
        }

        /** Bit field for saving (Auto is never part of a replay, but it keeps its bit). Bit 13 is only the old Key Convert. */
        public int toBits() {
            int bits = 0;
            boolean[] f = flags();
            for (int i = 0; i < f.length; i++) if (f[i]) bits |= 1 << i;
            if (rate != 1.0) bits |= (int) Math.round(rate / RATE_STEP) << RATE_SHIFT;   // 10..40, 0 = normal speed
            if (keyTarget < 0) bits |= 1 << LEGACY_KEY_BIT;
            else if (keyTarget > 0) bits |= (keyTarget & 0xF) << KEY_SHIFT;
            return bits;
        }

        public static State fromBits(int b) {
            int steps = (b >>> RATE_SHIFT) & 0xFF;
            double r = steps == 0 ? 1.0 : snapRate(steps * RATE_STEP);
            int key = bit(b, LEGACY_KEY_BIT) ? KeyConverter.LEGACY : Math.min(KeyConverter.MAX_KEYS, (b >>> KEY_SHIFT) & 0xF);
            return new State(bit(b, 0), bit(b, 1), bit(b, 2), bit(b, 3), bit(b, 4), bit(b, 5), bit(b, 6),
                    bit(b, 7), bit(b, 8), bit(b, 9), bit(b, 10), bit(b, 11), bit(b, 12), key, r);
        }

        private static boolean bit(int b, int i) {
            return (b & (1 << i)) != 0;
        }

        private static void add(StringBuilder sb, boolean on, String code) {
            if (!on) return;
            if (sb.length() > 0) sb.append(' ');
            sb.append(code);
        }
    }
}
