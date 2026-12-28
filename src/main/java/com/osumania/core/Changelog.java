package com.osumania.core;

import java.util.ArrayList;
import java.util.List;

import com.badlogic.gdx.Gdx;

/** Reads assets/changelog.txt, the update log shown in the main menu. */
public final class Changelog {
    public static final class Item {
        public final String tag;   // NEW, IMPROVED, FIXED, CHANGED, REMOVED, NOTE
        public final String text;

        Item(String tag, String text) {
            this.tag = tag;
            this.text = text;
        }
    }

    public static final class Release {
        public final String version, date, title;
        public final List<Item> items = new ArrayList<>();

        Release(String version, String date, String title) {
            this.version = version;
            this.date = date;
            this.title = title;
        }
    }

    private static List<Release> cache;

    private Changelog() {}

    public static List<Release> load() {
        if (cache != null) return cache;
        List<Release> out = new ArrayList<>();
        try {
            String text = Gdx.files.internal("changelog.txt").readString("UTF-8");
            Release cur = null;
            for (String raw : text.split("\r?\n")) {
                String line = raw.trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("##")) {
                    String[] p = line.substring(2).trim().split("\\|");
                    cur = new Release(p[0].trim().replaceFirst("^[vV]", ""),
                            p.length > 1 ? p[1].trim() : "", p.length > 2 ? p[2].trim() : "");
                    out.add(cur);
                } else if (line.startsWith("#")) {
                    continue;
                } else if (cur != null && (line.startsWith("-") || line.startsWith("+") || line.startsWith("*"))) {
                    String body = line.substring(1).trim();
                    String tag = "NOTE";
                    int colon = body.indexOf(':');
                    if (colon > 0 && colon <= 9) {
                        String t = canonicalTag(body.substring(0, colon).trim());
                        if (t != null) {
                            tag = t;
                            body = body.substring(colon + 1).trim();
                        }
                    }
                    cur.items.add(new Item(tag, body));
                } else if (cur != null && !cur.items.isEmpty()) {
                    // a wrapped line: it continues the previous item
                    Item last = cur.items.remove(cur.items.size() - 1);
                    cur.items.add(new Item(last.tag, last.text + " " + line));
                }
            }
        } catch (Exception e) {
            Gdx.app.error("Changelog", "Could not read changelog.txt", e);
        }
        cache = out;
        return out;
    }

    private static String canonicalTag(String t) {
        switch (t.toLowerCase()) {
            case "new": case "added": case "add": return "NEW";
            case "improved": case "improve": return "IMPROVED";
            case "fixed": case "fix": return "FIXED";
            case "changed": case "change": return "CHANGED";
            case "removed": case "remove": return "REMOVED";
            case "note": return "NOTE";
            default: return null;
        }
    }

    /** The newest version in the log, like "0.4" (empty if there is no log). */
    public static String latestVersion() {
        List<Release> r = load();
        return r.isEmpty() ? "" : r.get(0).version;
    }
}
