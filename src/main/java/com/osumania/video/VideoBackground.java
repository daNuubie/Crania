package com.osumania.video;

import java.nio.ByteBuffer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

/**
 * A chart's background video, kept in step with the song clock.
 * Call update() every frame (outside batch.begin/end), then draw() inside a begun SpriteBatch.
 * The video fades in when its first frame arrives, so the chart's background picture shows until then.
 */
public final class VideoBackground {
    private final VideoDecoder decoder;
    private final long offsetMs;

    private Pixmap pixmap;
    private Texture texture;
    private float alpha;

    public static boolean available() {
        return VideoDecoder.available();
    }

    /**
     * @param offsetMs      the chart's video offset: video time 0 happens at this song time
     * @param firstSongMs   the song time when playback begins (negative during the lead-in)
     */
    public VideoBackground(FileHandle video, long offsetMs, long firstSongMs) {
        this.offsetMs = offsetMs;
        this.decoder = new VideoDecoder(video.file(), firstSongMs - offsetMs);
        this.decoder.start();
    }

    /** songMs is the audio position, without the player's calibration offset. */
    public void update(long songMs, float dt) {
        VideoDecoder.Frame f = decoder.frameFor(songMs - offsetMs);
        if (f != null) {
            upload(f);
            decoder.release(f);
        }
        if (texture != null) alpha = Math.min(1f, alpha + dt * 2.5f);
    }

    private void upload(VideoDecoder.Frame f) {
        if (pixmap == null) {
            pixmap = new Pixmap(VideoDecoder.W, VideoDecoder.H, Pixmap.Format.RGB888);
            texture = new Texture(pixmap);
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        }
        ByteBuffer pixels = pixmap.getPixels();
        pixels.clear();
        pixels.put(f.data, 0, VideoDecoder.FRAME_BYTES);
        pixels.rewind();
        texture.draw(pixmap, 0, 0);
    }

    /** dim = 0 (full brightness) to 1 (black). 1280x720 coordinates. */
    public void draw(SpriteBatch b, float dim) {
        if (texture == null || alpha <= 0f) return;
        float br = 1f - Math.max(0f, Math.min(1f, dim));
        b.setColor(br, br, br, alpha);
        b.draw(texture, 0f, 0f, 1280f, 720f);
        b.setColor(1f, 1f, 1f, 1f);
    }

    public void dispose() {
        decoder.stop();
        if (texture != null) texture.dispose();
        if (pixmap != null) pixmap.dispose();
        texture = null;
        pixmap = null;
    }
}
