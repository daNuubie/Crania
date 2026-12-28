package com.osumania.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.badlogic.gdx.Gdx;

/** Imports .osz beatmap packs (zip files) into the songs folder. */
public final class Importer {
    private static final Pattern MANIA = Pattern.compile("(?m)^\\s*Mode\\s*:\\s*3\\s*$");

    private Importer() {}

    /** Extracts the .osz into songs/<name>/. Returns how many osu!mania charts it contained (0 = none, folder removed). */
    public static int importOsz(File osz) throws IOException {
        String base = osz.getName().replaceAll("(?i)\\.osz$", "").replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (base.isEmpty()) base = "imported";
        File root = Gdx.files.local("songs").file().getAbsoluteFile();
        root.mkdirs();
        File dest = new File(root, base);
        int n = 2;
        while (dest.exists()) {
            dest = new File(root, base + " (" + n + ")");
            n++;
        }
        dest.mkdirs();
        String destPath = dest.getCanonicalPath() + File.separator;

        try (ZipFile zip = new ZipFile(osz, StandardCharsets.UTF_8)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (e.isDirectory()) continue;
                String name = e.getName().replace('\\', '/');
                String lower = name.toLowerCase();
                if (lower.endsWith(".avi") || lower.endsWith(".mp4") || lower.endsWith(".flv")
                        || lower.endsWith(".wmv") || lower.endsWith(".mov") || lower.endsWith(".mkv")
                        || lower.endsWith(".webm") || lower.endsWith(".m4v") || lower.endsWith(".osb")) continue;
                File out = new File(dest, name).getCanonicalFile();
                if (!out.getPath().startsWith(destPath)) continue; // block paths that escape the folder
                out.getParentFile().mkdirs();
                try (InputStream in = zip.getInputStream(e); OutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384];
                    int r;
                    while ((r = in.read(buf)) > 0) os.write(buf, 0, r);
                }
            }
        }

        int mania = 0;
        File[] files = dest.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!f.getName().toLowerCase().endsWith(".osu")) continue;
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    if (MANIA.matcher(text).find()) mania++;
                } catch (IOException e) {
                    Gdx.app.error("Importer", "Could not read " + f.getName(), e);
                }
            }
        }
        if (mania == 0) deleteRecursive(dest);
        return mania;
    }

    /** Moves an imported .osz from the songs folder into songs/_imported/ (best effort). */
    public static void archive(File osz) {
        try {
            File root = Gdx.files.local("songs").file().getAbsoluteFile();
            if (!osz.getAbsoluteFile().getParentFile().equals(root)) return;
            File dir = new File(root, "_imported");
            dir.mkdirs();
            Files.move(osz.toPath(), new File(dir, osz.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Gdx.app.error("Importer", "Could not move " + osz.getName() + " to _imported", e);
        }
    }

    /** All .osz files sitting directly in the songs folder. */
    public static File[] findPending() {
        File root = Gdx.files.local("songs").file();
        File[] found = root.listFiles((d, name) -> name.toLowerCase().endsWith(".osz"));
        return found == null ? new File[0] : found;
    }

    private static void deleteRecursive(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRecursive(k);
        f.delete();
    }
}
