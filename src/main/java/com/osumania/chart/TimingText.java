package com.osumania.chart;

import java.util.Locale;

/** Reading and writing the numbers of timing points as text (what the editor's timing panel shows and accepts). */
public final class TimingText {
    private TimingText() {}

    /** "1:23.450", "1:23", seconds with a point ("83.45") or whole milliseconds ("83450"); -1 when it is not a time. */
    public static long parseTime(String s) {
        s = s.trim();
        try {
            double ms;
            if (s.indexOf(':') >= 0) {
                String[] p = s.split(":", -1);
                if (p.length != 2 || p[0].isEmpty() || p[1].isEmpty()) return -1;
                ms = (Long.parseLong(p[0]) * 60 + Double.parseDouble(p[1])) * 1000.0;
            } else if (s.indexOf('.') >= 0) {
                ms = Double.parseDouble(s) * 1000.0;
            } else {
                ms = Long.parseLong(s);
            }
            if (Double.isNaN(ms) || ms < 0 || ms > 36_000_000) return -1;
            return Math.round(ms);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /** A plain number such as a BPM or a speed; NaN when it is not one. */
    public static double parseNumber(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException ex) {
            return Double.NaN;
        }
    }

    /** "1:23.450" for a time in ms. */
    public static String fmtTime(long ms) {
        ms = Math.max(0, ms);
        return String.format(Locale.ROOT, "%d:%02d.%03d", ms / 60000, (ms / 1000) % 60, ms % 1000);
    }

    /** 128.0, 128.5 or 128.25: as many decimals as the value needs (at most two, at least one). */
    public static String fmtBpm(double bpm) {
        double r = Math.round(bpm * 100) / 100.0;
        if (Math.abs(r * 10 - Math.rint(r * 10)) < 1e-9) return String.format(Locale.ROOT, "%.1f", r);
        return String.format(Locale.ROOT, "%.2f", r);
    }
}
