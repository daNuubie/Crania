package com.osumania.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;

/**
 * Small, cached copies of chart background pictures for the song cards. Full-size backgrounds are decoded and shrunk
 * to 384x216 on a background thread, so scrolling never waits for a JPEG; only the cheap texture upload happens on the
 * render thread (a couple per frame). The least recently used pictures are released, so a library of hundreds of
 * songs stays light on memory.
 *
 * The worker takes the most recently asked-for picture first and drops requests the list has already scrolled past.
 */
public final class CardArt {
    public static final float ASPECT = 16f / 9f;
    private static final int W = 384, H = 216, CAP = 64, UPLOADS_PER_FRAME = 2;
    /** A request nobody has asked for during this many frames is dropped (the card scrolled away). */
    private static final long STALE_FRAMES = 90;

    private static final class Job {
        final String key;
        final FileHandle file;

        Job(String key, FileHandle file) {
            this.key = key;
            this.file = file;
        }
    }

    private static final class Ready {
        final String key;
        final Pixmap pixmap;   // null = the picture could not be read

        Ready(String key, Pixmap pixmap) {
            this.key = key;
            this.pixmap = pixmap;
        }
    }

    private final LinkedHashMap<String, Texture> cache = new LinkedHashMap<>(64, 0.75f, true);
    private final Set<String> failed = new HashSet<>();

    private final Object lock = new Object();
    private final Deque<Job> stack = new ArrayDeque<>();                 // guarded by lock, newest request on top
    private final Set<String> queued = new HashSet<>();                  // guarded by lock: asked for, not uploaded yet
    private final Map<String, Long> wanted = new ConcurrentHashMap<>();  // key -> last frame it was asked for
    private final ConcurrentLinkedQueue<Ready> ready = new ConcurrentLinkedQueue<>();
    private Thread worker;
    private volatile boolean closed;
    private volatile long frameNo;

    /** Call once per frame before asking for textures. Uploads the pictures the worker has finished. */
    public void frame() {
        frameNo++;
        for (int n = 0; n < UPLOADS_PER_FRAME; n++) {
            Ready r = ready.poll();
            if (r == null) break;
            synchronized (lock) {
                queued.remove(r.key);
            }
            wanted.remove(r.key);
            if (r.pixmap == null) {
                failed.add(r.key);
                continue;
            }
            try {
                Texture t = new Texture(r.pixmap);
                t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                cache.put(r.key, t);
                while (cache.size() > CAP) {
                    Iterator<Map.Entry<String, Texture>> it = cache.entrySet().iterator();
                    Map.Entry<String, Texture> eldest = it.next();
                    it.remove();
                    eldest.getValue().dispose();
                }
            } catch (RuntimeException e) {
                failed.add(r.key);
            } finally {
                r.pixmap.dispose();
            }
        }
    }

    /** The shrunk picture, or null when it is not ready yet (try again next frame), missing or unreadable. */
    public Texture get(FileHandle f) {
        if (f == null || closed) return null;
        String key = f.path();
        Texture t = cache.get(key);
        if (t != null) return t;
        if (failed.contains(key)) return null;
        wanted.put(key, frameNo);
        synchronized (lock) {
            if (queued.add(key)) {
                stack.push(new Job(key, f));
                if (worker == null) {
                    worker = new Thread(this::run, "card-art");
                    worker.setDaemon(true);
                    worker.start();
                }
                lock.notifyAll();
            }
        }
        return null;
    }

    private void run() {
        while (true) {
            Job job;
            synchronized (lock) {
                while (stack.isEmpty() && !closed) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (closed) return;
                job = stack.pop();
            }
            Long last = wanted.get(job.key);
            if (last == null || frameNo - last > STALE_FRAMES) {   // scrolled past: it is asked for again if it comes back
                wanted.remove(job.key);
                synchronized (lock) {
                    queued.remove(job.key);
                }
                continue;
            }
            Pixmap small = decode(job.file);
            if (closed) {
                if (small != null) small.dispose();
                return;
            }
            ready.add(new Ready(job.key, small));
        }
    }

    /** Reads the picture and shrinks it to 384x216 (cropped to 16:9). Null when it cannot be read. */
    private static Pixmap decode(FileHandle f) {
        Pixmap src = null, small = null;
        try {
            if (!f.exists()) return null;
            src = new Pixmap(f);
            int sw = src.getWidth(), sh = src.getHeight();
            int cw = sw, ch = sh, cx = 0, cy = 0;
            if (sw * (long) H > sh * (long) W) {   // wider than 16:9: crop the sides
                cw = Math.max(1, Math.round(sh * (float) W / H));
                cx = (sw - cw) / 2;
            } else {
                ch = Math.max(1, Math.round(sw * (float) H / W));
                cy = (sh - ch) / 2;
            }
            small = new Pixmap(W, H, Pixmap.Format.RGBA8888);
            small.setFilter(Pixmap.Filter.BiLinear);
            small.drawPixmap(src, cx, cy, cw, ch, 0, 0, W, H);
            Pixmap out = small;
            small = null;
            return out;
        } catch (Throwable e) {
            Gdx.app.error("CardArt", "Could not read " + f.path(), e);
            return null;
        } finally {
            if (src != null) src.dispose();
            if (small != null) small.dispose();
        }
    }

    public void dispose() {
        synchronized (lock) {
            closed = true;
            stack.clear();
            queued.clear();
            lock.notifyAll();
        }
        Ready r;
        while ((r = ready.poll()) != null) if (r.pixmap != null) r.pixmap.dispose();
        for (Texture t : cache.values()) t.dispose();
        cache.clear();
    }
}
