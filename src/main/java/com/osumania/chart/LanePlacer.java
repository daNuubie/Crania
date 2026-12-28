package com.osumania.chart;

/**
 * Remembers what every lane and both hands have been doing, and picks the best lane for the next note by cost.
 * Lanes that are held, or already part of the current chord, are never offered. Everything else is a soft cost,
 * so the placer always finds something sensible instead of getting stuck:
 *
 *  - spatial: stay near where the object was on screen
 *  - pattern: follow the lane the pattern planner asked for (stairs, trills, rolls)
 *  - cooldown: a lane used a moment ago is very expensive (anti-jack / anti-vibro)
 *  - jack: the lane just used is a bit expensive even after the cooldown
 *  - hand: in a stream, staying on the same hand again and again costs more every time
 *  - balance: lanes that carry more than their share of the notes cost more
 *  - recent: the last three lanes cost a little, so a pattern keeps moving
 *  - group: lanes outside the wanted group (taiko colour) cost extra, but less than the cooldown, so they are the overflow
 *  - chord: inside a chord each hand takes its fair share, and one hand never stretches over more than 3 lanes
 */
final class LanePlacer {
    static final long NEVER = Long.MIN_VALUE / 4;
    /** Widest stretch (lanes, counting both ends) one hand may play in one chord. */
    static final int MAX_SPAN = 3;

    private static final double W_SPATIAL = 1.0, W_PATTERN = 3.0, W_COOLDOWN = 100.0, W_JACK = 6.0,
            W_HAND = 1.2, W_BALANCE = 3.0, W_RECENT = 0.8, W_GROUP = 8.0, W_CHORD_HAND = 6.0;

    final int keys;
    /** 0 = left hand, 1 = right hand, 2 = the centre lane of an odd key count (either hand). */
    final int[] hand;
    final long[] lastUse, busyUntil;
    private final int[] usage;
    private int total;
    int lastLane = -1, prevLane = -1;
    private int lastHand = -1, handRun;
    private final int[] recent = {-1, -1, -1};

    LanePlacer(int keys) {
        this.keys = keys;
        hand = new int[keys];
        lastUse = new long[keys];
        busyUntil = new long[keys];
        usage = new int[keys];
        for (int l = 0; l < keys; l++) {
            hand[l] = l < keys / 2 ? 0 : (l >= keys - keys / 2 ? 1 : 2);
            lastUse[l] = NEVER;
            busyUntil[l] = NEVER;
        }
    }

    /** Lane ids the hand plays, as a bit mask. */
    int handMask(int h) {
        int m = 0;
        for (int l = 0; l < keys; l++) if (hand[l] == h) m |= 1 << l;
        return m;
    }

    /**
     * The cheapest allowed lane for a note, or -1 when every lane is held or refused.
     *
     * @param target    where the object sat, in lane units (NaN = no position)
     * @param desired   the lane a pattern wants (NaN = no pattern)
     * @param cooldown  the same-lane gap in ms below which a lane counts as "just used"
     * @param streamy   true when the previous event was close enough that the hands should alternate
     * @param chosen    bit mask of lanes this event already uses (never offered again)
     * @param group     bit mask of preferred lanes (all ones = no preference)
     * @param chordSize how many lanes this event will have in total (1 = a single note)
     */
    int pick(long time, double target, double desired, long cooldown, boolean streamy, int chosen, int group, int chordSize) {
        int best = -1;
        double bestCost = Double.MAX_VALUE;
        int perHand = (chordSize + 1) / 2;
        for (int l = 0; l < keys; l++) {
            if ((chosen >> l & 1) != 0) continue;
            if (busyUntil[l] > time) continue;             // column lock: a held lane takes nothing until released
            if (chordSize > 1 && !comfortable(chosen | 1 << l)) continue;
            double cost = 0;
            if (!Double.isNaN(target)) cost += W_SPATIAL * Math.abs(l - target);
            if (!Double.isNaN(desired)) cost += W_PATTERN * Math.abs(l - desired);
            long since = time - lastUse[l];
            if (since < cooldown) cost += W_COOLDOWN * (1.0 + (double) (cooldown - since) / cooldown);
            if (l == lastLane) cost += W_JACK;
            if (chordSize <= 1) {
                if (streamy && hand[l] != 2 && hand[l] == lastHand) cost += W_HAND * (1 + 0.5 * Math.min(handRun, 4));
            } else if (hand[l] != 2 && handCount(chosen, hand[l]) + 1 > perHand) {
                cost += W_CHORD_HAND;
            }
            cost += W_BALANCE * ((total == 0 ? 0 : usage[l] / (double) total) - 1.0 / keys);
            for (int r : recent) if (r == l) cost += W_RECENT;
            if ((group >> l & 1) == 0) cost += W_GROUP;
            cost += 1e-3 * Math.floorMod(l * 31L + time / 7, (long) keys);   // deterministic tie-break, no random numbers
            if (cost < bestCost) {
                bestCost = cost;
                best = l;
            }
        }
        return best;
    }

    /** True when no hand in this lane set plays more than 3 lanes, or stretches over more than {@link #MAX_SPAN}. */
    boolean comfortable(int mask) {
        for (int h = 0; h < 2; h++) {
            int lo = Integer.MAX_VALUE, hi = -1, n = 0;
            for (int l = 0; l < keys; l++) {
                if (hand[l] != h || (mask >> l & 1) == 0) continue;
                n++;
                lo = Math.min(lo, l);
                hi = Math.max(hi, l);
            }
            if (n > 3 || (n > 0 && hi - lo + 1 > MAX_SPAN)) return false;
        }
        return true;
    }

    private int handCount(int mask, int h) {
        return Integer.bitCount(mask & handMask(h));
    }

    /**
     * Can a hold start now in this lane? At most half the lanes may be held at once, and a hand always keeps one
     * finger free, so the player can still hit the notes that arrive during the hold. This is the release balancing.
     */
    boolean holdAllowed(long time, int lane) {
        int active = 0, inHand = 0;
        for (int l = 0; l < keys; l++) {
            if (busyUntil[l] <= time) continue;
            active++;
            if (hand[l] != 2 && hand[l] == hand[lane]) inHand++;
        }
        if (active + 1 > Math.max(1, keys / 2)) return false;
        return hand[lane] == 2 || inHand + 1 <= Math.max(1, keys / 2 - 1);
    }

    /** Records a note: the lane is "just used", and while a hold lasts (plus the release gap) it is locked. */
    void commit(int lane, long time, long holdEnd, long releaseGap) {
        lastUse[lane] = time;
        busyUntil[lane] = holdEnd > time ? holdEnd + releaseGap : NEVER;
        usage[lane]++;
        total++;
        recent[2] = recent[1];
        recent[1] = recent[0];
        recent[0] = lane;
    }

    /** Closes an event (one note or one chord): updates the "last lane" and the hand streak. */
    void endEvent(int primaryLane, int notes) {
        prevLane = lastLane;
        lastLane = primaryLane;
        int h = notes > 1 ? -1 : hand[primaryLane];
        handRun = (h >= 0 && h == lastHand) ? handRun + 1 : (h >= 0 ? 1 : 0);
        lastHand = h;
    }
}
