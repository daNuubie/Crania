package com.osumania.chart;

import java.io.File;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * The file work of importing an .osz (a zip) into a songs folder. No libGDX in here, so it can be tested on its own.
 * {@link OszImporter} is the game-facing wrapper.
 */
final class OszExtractor {
    /** Result: the folder already exists, so nothing was done. */
    static final int ALREADY = -1;

    /** Most data one pack may unpack to. Stops a small zip that expands into a huge one (a zip bomb). */
    static final long MAX_UNPACKED_BYTES = 2L * 1024 * 1024 * 1024;

    private static final Pattern MANIA = Pattern.compile("(?m)^\\s*Mode\\s*:\\s*3\\s*$");
    private static final Pattern MODE_LINE = Pattern.compile("(?m)^\\s*Mode\\s*:\\s*(\\d+)\\s*$");

    /** True for a chart the game can play: mania, or (when asked) standard, taiko or catch (Mode 0, 1, 2 or no Mode line). */
    static boolean playable(String osuText, boolean acceptStandard) {
        if (MANIA.matcher(osuText).find()) return true;
        if (!acceptStandard) return false;
        java.util.regex.Matcher m = MODE_LINE.matcher(osuText);
        if (!m.find()) return true;
        String mode = m.group(1);
        return mode.equals("0") || mode.equals("1") || mode.equals("2");
    }

    /** Written into each imported folder so the same pack is recognised later (and a different one with the same name is not). */
    private static final String HASH_FILE = ".osz-sha1";

    private OszExtractor() {}

    private static final Pattern RESERVED = Pattern.compile("(?i)^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?$");

    /** Makes every part of a zip entry path legal on Windows: bad characters become '_', no trailing dot or space, no CON/NUL etc. */
    static String safePath(String entryName) {
        StringBuilder sb = new StringBuilder();
        for (String part : entryName.split("/")) {
            if (part.isEmpty() || part.equals(".")) continue;
            if (part.equals("..")) return "";   // path traversal: drop the file
            String c = part.replaceAll("[\\\\:*?\"<>|\\p{Cntrl}]", "_").replaceAll("[. ]+$", "");
            if (c.isEmpty()) c = "_";
            if (RESERVED.matcher(c).matches()) c = "_" + c;
            if (sb.length() > 0) sb.append('/');
            sb.append(c);
        }
        return sb.toString();
    }

    private static String sha1(File f) throws IOException {
        try (InputStream in = Files.newInputStream(f.toPath())) {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) md.update(buf, 0, r);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    private static String readText(File f) {
        try {
            return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return "";
        }
    }

    /**
     * Unzips one .osz into songsRoot/&lt;name&gt;/.
     *
     * @return the number of playable charts in it (osu!mania, plus standard ones when accepted); 0 when the pack has none (the folder is removed again);
     *         {@link #ALREADY} when songsRoot/&lt;name&gt; already exists
     * @throws IOException if the file is not a readable zip or is too big (a half-written folder is removed first)
     */
    static int extract(File osz, File songsRoot) throws IOException {
        return extract(osz, songsRoot, false);
    }

    /** Same, and with acceptStandard osu! standard charts count as charts too (they are converted when played). */
    static int extract(File osz, File songsRoot, boolean acceptStandard) throws IOException {
        String name = osz.getName().replaceAll("(?i)\\.osz$", "").replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        // Windows cannot use a folder name that ends in dots or spaces ("Title..." -> "Bad pathname"), or CON/NUL etc.
        name = name.replaceAll("[. ]+$", "").trim();
        if (RESERVED.matcher(name).matches()) name = "_" + name;
        if (name.isEmpty()) name = "Imported";

        songsRoot.mkdirs();
        String hash = sha1(osz);
        File dest = new File(songsRoot, name);
        for (int n = 2; dest.exists(); n++) {
            File marker = new File(dest, HASH_FILE);
            // same pack again -> already imported. Old imports have no marker: keep treating those as already imported.
            if (marker.exists() ? hash.equals(readText(marker)) : holdsCharts(dest, osz)) return ALREADY;
            dest = new File(songsRoot, name + " (" + n + ")");   // a different pack with the same file name
        }
        dest.mkdirs();

        boolean keep = false;
        try {
            String destPath = dest.getCanonicalPath() + File.separator;
            long total = 0;
            int written = 0, skipped = 0;
            try (ZipFile zip = open(osz)) {
                String strip = commonRoot(zip);   // some packs wrap everything in one folder; charts must sit directly in songs/<name>/
                byte[] buf = new byte[16384];
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    if (e.isDirectory()) continue;
                    String entryName = e.getName().replace('\\', '/');
                    if (!strip.isEmpty() && entryName.startsWith(strip)) entryName = entryName.substring(strip.length());
                    if (entryName.isEmpty()) continue;
                    if (entryName.toLowerCase().endsWith(".osb")) continue;   // storyboards: not used
                    entryName = safePath(entryName);   // Windows cannot hold names like "a:b?.png" (osu! itself renames them)
                    if (entryName.isEmpty()) continue;
                    File out;
                    try {
                        out = new File(dest, entryName).getCanonicalFile();
                    } catch (IOException bad) {
                        skipped++;                                               // an unusable file name: skip that file, keep the pack
                        continue;
                    }
                    if (!out.getPath().startsWith(destPath)) continue;          // never write outside the folder
                    out.getParentFile().mkdirs();
                    try (InputStream in = zip.getInputStream(e); FileOutputStream fo = new FileOutputStream(out)) {
                        int r;
                        while ((r = in.read(buf)) > 0) {
                            total += r;
                            if (total > MAX_UNPACKED_BYTES) throw new IOException("Pack is too large to import");
                            fo.write(buf, 0, r);
                        }
                        written++;
                    } catch (java.io.FileNotFoundException bad) {
                        skipped++;   // the OS refused this file name (reserved name, too long ...): skip just this file
                    }
                }
            }

            if (written == 0 && skipped > 0) throw new IOException("Could not write any file of the pack (" + skipped + " skipped)");
            int mania = 0;
            File[] files = dest.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (!f.getName().toLowerCase().endsWith(".osu")) continue;
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        if (playable(text, acceptStandard)) mania++;
                    } catch (IOException ignored) {
                        // skip an unreadable chart
                    }
                }
            }
            keep = mania > 0;
            if (keep) Files.write(new File(dest, HASH_FILE).toPath(), hash.getBytes(StandardCharsets.UTF_8));
            return mania;
        } finally {
            if (!keep) deleteRecursive(dest);   // no charts, or the import failed half way
        }
    }

    /**
     * For a folder without a hash marker (an older import, or one made by hand): true when every .osu file the pack
     * contains is already in that folder, so a different pack that only shares the file name is not mistaken for it.
     */
    private static boolean holdsCharts(File dir, File osz) {
        try (ZipFile zip = open(osz)) {
            boolean any = false;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                String n = e.getName().replace('\\', '/');
                if (e.isDirectory() || !n.toLowerCase().endsWith(".osu")) continue;
                any = true;
                if (!new File(dir, n.substring(n.lastIndexOf('/') + 1)).exists()) return false;
            }
            return any;
        } catch (IOException ex) {
            return true;   // cannot tell: keep the old behaviour and do not touch the folder
        }
    }

    /** If every file sits inside one folder and no .osu is at the top level, returns that folder's prefix ("Name/"), else "". */
    private static String commonRoot(ZipFile zip) {
        String root = null;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry e = entries.nextElement();
            String n = e.getName().replace('\\', '/');
            int slash = n.indexOf('/');
            if (slash < 0) {
                if (!e.isDirectory() && n.toLowerCase().endsWith(".osu")) return "";
                if (!e.isDirectory()) return "";                                         // loose file at the top: nothing to strip
                continue;
            }
            String first = n.substring(0, slash + 1);
            if (root == null) root = first;
            else if (!root.equals(first)) return "";
        }
        return root == null ? "" : root;
    }

    /** Opens the zip, checking it is complete. Names that are not valid UTF-8 (old packs) are read as Latin-1. */
    private static ZipFile open(File osz) throws IOException {
        try {
            return new ZipFile(osz, StandardCharsets.UTF_8);
        } catch (ZipException | IllegalArgumentException e) {
            return new ZipFile(osz, StandardCharsets.ISO_8859_1);   // throws again if the zip is really broken
        }
    }

    private static void deleteRecursive(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRecursive(k);
        f.delete();
    }
}
