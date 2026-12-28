package com.osumania.video;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Decodes a video file into raw RGB frames by running ffmpeg as a child process and reading its output pipe.
 * No libGDX in here, so it can be tested on its own.
 *
 * Frames are scaled and cropped to 640x360 (16:9, "cover" style) at 30 fps. A small pool of buffers keeps memory
 * fixed: when the pool is empty the decoder thread waits, and ffmpeg waits behind it on the pipe.
 *
 * ffmpeg is looked up in ./ffmpeg/, ./, the PATH, and finally the copy that ships inside the game's libraries
 * (the org.bytedeco "ffmpeg" artifact, which Gradle downloads and makeDist copies into lib/). So nothing needs to be
 * installed by hand. Without any of them {@link #available()} is false and nothing plays.
 */
public final class VideoDecoder {
    public static final int W = 640, H = 360, FPS = 30;
    public static final int FRAME_BYTES = W * H * 3;   // rgb24
    private static final int POOL = 8;

    /** One decoded picture and the video time it belongs to. */
    public static final class Frame {
        public final byte[] data;
        public final long ptsMs;

        Frame(byte[] data, long ptsMs) {
            this.data = data;
            this.ptsMs = ptsMs;
        }
    }

    // ---------------- finding ffmpeg ----------------

    private static String ffmpeg;   // null = not looked up yet, "" = not found

    /** True when an ffmpeg program can be started. The first call checks, later calls are free. */
    public static boolean available() {
        return !ffmpegPath().isEmpty();
    }

    private static synchronized String ffmpegPath() {
        if (ffmpeg != null) return ffmpeg;
        boolean win = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        String exe = win ? "ffmpeg.exe" : "ffmpeg";
        List<String> candidates = new ArrayList<>();
        candidates.add(new File("ffmpeg", exe).getAbsolutePath());
        candidates.add(new File(exe).getAbsolutePath());
        candidates.add(exe);
        for (String c : candidates) {
            if (works(c)) {
                ffmpeg = c;
                return ffmpeg;
            }
        }
        String bundled = bundledFfmpeg();
        if (bundled != null && works(bundled)) {
            ffmpeg = bundled;
            return ffmpeg;
        }
        ffmpeg = "";
        return ffmpeg;
    }

    /**
     * The ffmpeg program that comes with the bytedeco "ffmpeg" library. It is unpacked once into ~/.javacpp/cache.
     * Looked up by reflection so the game still compiles and runs when that library is not on the classpath.
     */
    private static String bundledFfmpeg() {
        try {
            Class<?> loader = Class.forName("org.bytedeco.javacpp.Loader");
            Class<?> program = Class.forName("org.bytedeco.ffmpeg.ffmpeg");
            Object path = loader.getMethod("load", Class.class).invoke(null, program);
            return path == null ? null : path.toString();
        } catch (Throwable t) {
            com.osumania.core.Log.info("VideoDecoder", "The bundled ffmpeg library is not available (" + t.getClass().getSimpleName() + ")");
            return null;
        }
    }

    /** Finds ffmpeg on a background thread so the first video does not wait for it (unpacking takes a moment once). */
    public static void warmUp() {
        Thread t = new Thread(VideoDecoder::available, "ffmpeg-lookup");
        t.setDaemon(true);
        t.start();
    }

    private static boolean works(String program) {
        Process p = null;
        try {
            p = new ProcessBuilder(program, "-version")
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!p.waitFor(5, TimeUnit.SECONDS)) return false;
            return p.exitValue() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            if (p != null) p.destroyForcibly();
        }
    }

    // ---------------- one decoding session ----------------

    private final File file;
    private final long startMs;
    private final ArrayBlockingQueue<Frame> ready = new ArrayBlockingQueue<>(POOL);
    private final ArrayBlockingQueue<byte[]> free = new ArrayBlockingQueue<>(POOL);
    private volatile Process process;
    private volatile boolean stopped, ended, failed;
    private Thread thread;

    /** @param startMs where in the video to start decoding (ms, 0 = the beginning) */
    public VideoDecoder(File file, long startMs) {
        this.file = file.getAbsoluteFile();
        this.startMs = Math.max(0, startMs);
        for (int i = 0; i < POOL; i++) free.add(new byte[FRAME_BYTES]);
    }

    public void start() {
        thread = new Thread(this::run, "video-decoder");
        thread.setDaemon(true);
        thread.start();
    }

    /** Stops decoding and kills ffmpeg. Safe to call more than once. */
    public void stop() {
        stopped = true;
        Process p = process;
        if (p != null) p.destroyForcibly();
        if (thread != null) thread.interrupt();
    }

    /** True when ffmpeg could not start or could not read this file (no frame will ever come). */
    public boolean hasFailed() {
        return failed;
    }

    /** True when the whole video has been read. Frames may still be waiting to be shown. */
    public boolean hasEnded() {
        return ended;
    }

    /**
     * The newest frame whose time is at or before videoMs, or null if there is none yet. Older frames are dropped.
     * Give the frame back with {@link #release} when its pixels are copied. Call from one thread only.
     */
    public Frame frameFor(long videoMs) {
        Frame latest = null;
        Frame f;
        while ((f = ready.peek()) != null && f.ptsMs <= videoMs) {
            ready.poll();
            if (latest != null) free.offer(latest.data);
            latest = f;
        }
        return latest;
    }

    public void release(Frame f) {
        if (f != null) free.offer(f.data);
    }

    private void run() {
        Process p = null;
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add(ffmpegPath());
            cmd.add("-v");
            cmd.add("error");
            cmd.add("-nostdin");
            // a chart folder is untrusted: only plain files may be opened (no playlists that point at the network)
            cmd.add("-protocol_whitelist");
            cmd.add("file");
            if (startMs > 0) {
                cmd.add("-ss");
                cmd.add(String.format(Locale.ROOT, "%.3f", startMs / 1000.0));
            }
            cmd.add("-i");
            cmd.add(file.getPath());
            cmd.add("-an");
            cmd.add("-sn");
            cmd.add("-vf");
            cmd.add("fps=" + FPS + ",scale=" + W + ":" + H
                    + ":force_original_aspect_ratio=increase:flags=fast_bilinear,crop=" + W + ":" + H);
            cmd.add("-pix_fmt");
            cmd.add("rgb24");
            cmd.add("-f");
            cmd.add("rawvideo");
            cmd.add("pipe:1");

            p = new ProcessBuilder(cmd)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            process = p;
            if (stopped) return;
            p.getOutputStream().close();

            DataInputStream in = new DataInputStream(new BufferedInputStream(p.getInputStream(), 1 << 16));
            long index = 0;
            while (!stopped) {
                byte[] buf = free.take();
                try {
                    in.readFully(buf, 0, FRAME_BYTES);
                } catch (EOFException e) {
                    free.offer(buf);
                    break;
                }
                ready.offer(new Frame(buf, startMs + index * 1000L / FPS));
                index++;
            }
            if (index == 0 && !stopped) failed = true;   // ffmpeg produced nothing: unreadable file or unsupported format
            ended = true;
        } catch (InterruptedException e) {
            // stop() was called
        } catch (IOException e) {
            if (!stopped) failed = true;
        } finally {
            if (p != null) p.destroyForcibly();
        }
    }
}
