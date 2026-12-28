package com.osumania.chart;

import java.io.File;
import java.io.IOException;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/** Imports osu! beatmap packs (.osz, which are zip files) into the songs folder. */
public final class OszImporter {
    /** importFile() result: this pack was imported before, so nothing was done. */
    public static final int ALREADY = OszExtractor.ALREADY;

    private OszImporter() {}

    /**
     * Unzips one .osz into songs/&lt;name&gt;/. Returns the number of osu!mania charts it holds, ALREADY if the folder
     * exists, or 0 if the pack has no osu!mania charts (nothing is kept). Videos and other files are kept.
     */
    public static int importFile(File osz) throws IOException {
        File root = Gdx.files.local("songs").file().getAbsoluteFile();
        return OszExtractor.extract(osz, root, com.osumania.core.Settings.convertStandard);
    }

    /** Imports every .osz sitting loose in songs/ and moves it into songs/imported/. Returns charts imported. */
    public static int importPending() {
        FileHandle root = Gdx.files.local("songs");
        if (!root.exists()) return 0;
        int total = 0;
        for (FileHandle f : root.list(".osz")) {
            try {
                int r = importFile(f.file());
                if (r > 0) total += r;
                FileHandle done = root.child("imported");
                done.mkdirs();
                f.copyTo(done);
                f.delete();
            } catch (Exception e) {
                Gdx.app.error("OszImporter", "Could not import " + f.name(), e);
            }
        }
        return total;
    }
}
