package com.osumania.screens;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.badlogic.gdx.files.FileHandle;
import com.osumania.chart.Chart;

/** All difficulties of one song, with the values the song-select cards show. */
final class SongSet {
    final List<Chart> charts = new ArrayList<>();
    List<Chart> view = new ArrayList<>();   // charts that pass the current filters
    String title = "", artist = "", creator = "";
    double bpmMin, bpmMax, maxNps;
    long length, added;
    FileHandle art;     // a background picture for the card, or null
    // drawing caches: built on first use, cleared when the filters change the view
    int[] keys;
    String[] keyText;
    float[] pillW;
    String titleFit, artistFit;
    String folder;      // the song folder name (null for the built-in demo)
    boolean fresh;      // freshly imported and not looked at yet: the card shows a NEW badge

    void finish() {
        charts.sort(Comparator.comparingInt((Chart c) -> c.keys).thenComparingDouble(c -> SongSelectScreen.nps(c)));
        Chart f = charts.get(0);
        title = f.title;
        artist = f.artist == null ? "" : f.artist;
        creator = f.creator == null ? "" : f.creator;
        bpmMin = Double.MAX_VALUE;
        for (Chart c : charts) {
            if (art == null && c.background != null) art = c.background;
            double[] r = c.bpmRange();
            bpmMin = Math.min(bpmMin, r[0]);
            bpmMax = Math.max(bpmMax, r[1]);
            length = Math.max(length, c.lengthMs());
            maxNps = Math.max(maxNps, SongSelectScreen.nps(c));
            if (c.source != null) added = Math.max(added, c.source.lastModified());
        }
    }
}
