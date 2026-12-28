package com.osumania.chart;

/**
 * Looks at how an object moved on screen compared with the one before and says which lane a recognisable
 * key pattern would use, instead of leaving the choice to chance.
 *
 *  JUMP       a big leap on screen: no pattern, the position decides and the hands switch
 *  STAIRCASE  notes sweeping one way: step one lane per note, and at the edge walk back (1 2 3 4 3 2 1)
 *  TRILL      notes staying on one spot: swap between the last two lanes (a b a b), up to 6 notes
 *  ROLL       the spot goes on: walk the lanes one by one and turn at the edges (1 2 3 4 3 2 1)
 *
 * Anything slower than half a beat between objects is not a stream and gets no pattern (FREE).
 */
final class PatternPlanner {
    enum Pattern { FREE, JUMP, TRILL, ROLL, STAIRCASE }

    /** Screen distance (0..1 of the playfield width) from which a move counts as a jump. */
    static final double JUMP_DIST = 0.40;
    /** Sideways move (0..1) below which an object counts as staying on the same spot. */
    static final double SWEEP_EPS = 0.025;

    Pattern last = Pattern.FREE;
    private boolean has;
    private double px, py;
    private long pt;
    private int sweepDir, sweepRun, staticRun, rollDir = 1, walk = 1;

    /** Returns the lane the pattern wants for this object, or NaN. Call once per event, in time order. */
    double plan(SourceObject o, double beatLen, int keys, int lastLane, int prevLane) {
        double desired = Double.NaN;
        last = Pattern.FREE;
        if (!o.hasSpatial()) {   // taiko has no positions: only the cost model shapes it
            has = false;
            resetRuns();
            return desired;
        }
        if (has) {
            long gap = o.time() - pt;
            double dx = o.nx() - px;
            double dist = Math.hypot(dx, (o.ny() - py) * 0.75);
            if (gap > beatLen) {
                resetRuns();
            } else if (dist >= JUMP_DIST) {
                last = Pattern.JUMP;
                resetRuns();
            } else if (gap <= beatLen * 0.55) {
                int s = Math.abs(dx) >= SWEEP_EPS ? (dx > 0 ? 1 : -1) : 0;
                if (s != 0) {
                    sweepRun = (s == sweepDir) ? sweepRun + 1 : 1;
                    sweepDir = s;
                    staticRun = 0;
                    if (sweepRun >= 2 && lastLane >= 0) {
                        last = Pattern.STAIRCASE;
                        if (sweepRun == 2) walk = sweepDir;   // a new sweep starts walking the way it moves on screen
                        int d = lastLane + walk;
                        if (d < 0 || d >= keys) {   // the edge: walk back instead of bouncing on the spot
                            walk = -walk;
                            d = lastLane + walk;
                        }
                        desired = Math.max(0, Math.min(keys - 1, d));
                    }
                } else {
                    staticRun++;
                    sweepRun = 0;
                    sweepDir = 0;
                    if (staticRun >= 2 && lastLane >= 0) {
                        if ((staticRun - 2) % 10 < 6 && prevLane >= 0 && prevLane != lastLane) {
                            last = Pattern.TRILL;
                            desired = prevLane;
                        } else {
                            last = Pattern.ROLL;
                            int d = lastLane + rollDir;
                            if (d < 0 || d >= keys) {
                                rollDir = -rollDir;
                                d = lastLane + rollDir;
                            }
                            desired = Math.max(0, Math.min(keys - 1, d));
                        }
                    }
                }
            } else {
                resetRuns();
            }
        }
        has = true;
        px = o.nx();
        py = o.ny();
        pt = o.time();
        return desired;
    }

    private void resetRuns() {
        sweepDir = 0;
        sweepRun = 0;
        staticRun = 0;
    }
}
