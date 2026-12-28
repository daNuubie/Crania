package com.osumania.core;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/**
 * Remembers which song folders the player has already looked at, so freshly imported maps can wear a NEW badge
 * in Song Select. The list is saved in scores/seen-maps.txt (one folder name per line).
 * The first time it runs, every song you already have counts as seen, so only later imports are new.
 */
public final class NewMaps {
    private static final String FILE = "scores/seen-maps.txt";
    private static final Set<String> seen = new HashSet<>();
    private static boolean loaded;

    private NewMaps() {}

    /** Call with the folder names of every song found. Loads the saved list the first time; forgets folders that are gone. */
    public static synchronized void sync(Collection<String> folders) {
        if (!loaded) {
            loaded = true;
            FileHandle f = Gdx.files.local(FILE);
            if (f.exists()) {
                for (String line : f.readString("UTF-8").split("\\r?\\n")) {
                    line = line.trim();
                    if (!line.isEmpty()) seen.add(line);
                }
            } else {
                seen.addAll(folders);   // first run: the maps you already have are not "new"
                save();
                return;
            }
        }
        if (!folders.isEmpty() && seen.retainAll(folders)) save();   // a deleted song that is imported again is new again
    }

    /** True when this song folder has not been looked at yet. */
    public static synchronized boolean isNew(String folder) {
        return folder != null && loaded && !seen.contains(folder);
    }

    /** The player has looked at this song: it stops being new (saved right away). */
    public static synchronized void markSeen(String folder) {
        if (folder != null && seen.add(folder)) save();
    }

    private static void save() {
        try {
            StringBuilder sb = new StringBuilder();
            for (String s : seen) sb.append(s).append('\n');
            Gdx.files.local(FILE).writeString(sb.toString(), false, "UTF-8");
        } catch (Throwable t) {
            Log.warn("NewMaps", "Could not save the list of seen maps", t);
        }
    }
}
