package com.osumania.screens;

import com.osumania.chart.Chart;

/** One line of the song-select list: a set header card or one difficulty card. */
final class SongRow {
    SongSet set;
    Chart chart;
    float y, h;         // distance from the top of the list content
    int index;
}
