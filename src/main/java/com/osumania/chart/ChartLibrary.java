package com.osumania.chart;

import java.util.ArrayList;
import java.util.List;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/** Finds playable charts: every .osu file inside songs/<folder>/ that is mania, or standard when conversion is on. */
public final class ChartLibrary {
    private ChartLibrary() {}

    /** All charts found in the songs folder. (The generated demo chart is no longer added; Chart.demo() is still there.) */
    public static List<Chart> all() {
        return new ArrayList<>(load());
    }

    /**
     * Finds a file named inside a .osu file. Tolerates different upper/lower case, backslashes and
     * sub folders (osu! maps are often made on other systems). For images it also accepts the same
     * name with another picture extension. Returns null when nothing matches.
     */
    public static FileHandle resolve(FileHandle dir, String name, boolean image) {
        if (name == null) return null;
        String n = name.trim().replace('\\', '/');
        while (n.startsWith("./")) n = n.substring(2);
        while (n.startsWith("/")) n = n.substring(1);
        if (n.isEmpty()) return null;

        FileHandle exact = dir.child(n);
        if (exact.exists() && !exact.isDirectory()) return exact;

        FileHandle cur = dir;
        String[] parts = n.split("/");
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty() || part.equals(".")) continue;
            FileHandle next = cur.child(part);
            if (!next.exists()) {
                next = null;
                for (FileHandle f : cur.list()) {
                    if (f.name().equalsIgnoreCase(part)) { next = f; break; }
                }
            }
            if (next == null && image && i == parts.length - 1) next = sameNameImage(cur, part);
            if (next == null) return null;
            cur = next;
        }
        return cur.isDirectory() ? null : cur;
    }

    /** Like resolve(), but the file must really sit inside the song folder (a chart cannot point elsewhere on disk). */
    public static FileHandle resolveVideo(FileHandle dir, String name) {
        FileHandle f = resolve(dir, name, false);
        if (f == null) return null;
        try {
            String root = dir.file().getCanonicalPath() + java.io.File.separator;
            return f.file().getCanonicalPath().startsWith(root) ? f : null;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private static FileHandle sameNameImage(FileHandle dir, String fileName) {
        int dot = fileName.lastIndexOf('.');
        String stem = dot > 0 ? fileName.substring(0, dot) : fileName;
        for (FileHandle f : dir.list()) {
            if (f.isDirectory()) continue;
            String ext = f.extension().toLowerCase();
            if ((ext.equals("jpg") || ext.equals("jpeg") || ext.equals("png") || ext.equals("bmp"))
                    && f.nameWithoutExtension().equalsIgnoreCase(stem)) return f;
        }
        return null;
    }

    /** Charts found on disk only. */
    public static List<Chart> load() {
        List<Chart> out = new ArrayList<>();
        FileHandle root = Gdx.files.local("songs");
        if (!root.exists() || !root.isDirectory()) return out;

        for (FileHandle dir : root.list()) {
            if (!dir.isDirectory()) continue;
            for (FileHandle f : dir.list(".osu")) {
                try {
                    Chart c = OsuChartParser.parse(f, com.osumania.core.Settings.convertStandard);
                    if (c == null) continue; // not a mania chart (or a standard map with conversion off)
                    FileHandle a = resolve(dir, c.audioFileName, false);
                    if (a != null) c.audio = a;
                    FileHandle b = resolve(dir, c.backgroundFile, true);
                    if (b != null) c.background = b;
                    FileHandle v = resolveVideo(dir, c.videoFile);
                    if (v != null) c.video = v;
                    out.add(c);
                } catch (Exception e) {
                    Gdx.app.error("ChartLibrary", "Could not load " + f.path(), e);
                }
            }
        }
        out.sort((a, b) -> {
            int r = a.title.compareToIgnoreCase(b.title);
            return r != 0 ? r : a.version.compareToIgnoreCase(b.version);
        });
        return out;
    }
}
