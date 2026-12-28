package com.osumania.core;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.osumania.audio.MenuMusic;
import com.osumania.chart.OszImporter;
import com.osumania.screens.EditorMenuScreen;
import com.osumania.screens.EditorScreen;
import com.osumania.screens.IntroScreen;
import com.osumania.screens.MainMenuScreen;
import com.osumania.screens.OutroScreen;
import com.osumania.screens.PlayScreen;
import com.osumania.screens.Refreshable;
import com.osumania.ui.Fonts;
import com.osumania.ui.Toast;

public class OsuManiaGame extends Game {
    private static final float OUT_T = 0.22f, IN_T = 0.32f;

    private enum Phase { NONE, OUT, IN }

    private final OrthographicCamera ovCam = new OrthographicCamera();
    private final Viewport ovView = new FitViewport(1280, 720, ovCam);
    private ShapeRenderer ovShapes;
    private SpriteBatch ovBatch;

    private MenuMusic menuMusic;
    /** .osz imports (hashing + unzipping) run here, one at a time, so a big pack never freezes the window. */
    private final ExecutorService importer = Executors.newSingleThreadExecutor(r -> new Thread(r, "osz-import"));
    private boolean quitting;
    private Phase phase = Phase.NONE;
    private float phaseT;
    private Screen pending;
    private boolean disposeOld;

    @Override
    public void create() {
        Fonts.init();
        Settings.load();
        Gdx.files.local("songs").mkdirs();
        if (Settings.fullscreen) Settings.applyFullscreen();
        Settings.applyGraphics();
        ovShapes = new ShapeRenderer();
        ovBatch = new SpriteBatch();

        com.osumania.video.VideoDecoder.warmUp();
        menuMusic = new MenuMusic();
        menuMusic.init();
        boolean intro = Settings.introOutro;
        menuMusic.setActive(!intro);   // no menu music under the intro
        setScreen(intro ? new IntroScreen(this) : new MainMenuScreen(this));
        importPendingAsync();
    }

    /** Imports .osz files left loose in songs/ without holding up the first frame. */
    private void importPendingAsync() {
        importer.execute(() -> {
            final int imported = OszImporter.importPending();
            if (imported <= 0) return;
            Gdx.app.postRunnable(() -> {
                Toast.show("Imported " + imported + " chart" + (imported == 1 ? "" : "s") + " from .osz files");
                refreshAfterImport();
            });
        });
    }

    private void refreshAfterImport() {
        Screen s = getScreen();
        if (s instanceof Refreshable) ((Refreshable) s).refresh();
        if (menuMusic != null) menuMusic.reload();   // new songs can be menu music too
    }

    // ---------------- screen switching with a fade ----------------

    /** Fade to another screen and dispose the one we leave. */
    public void switchTo(Screen next) {
        startTransition(next, true);
    }

    /** Fade to another screen but keep the old one alive (it will be shown again later). */
    public void showScreen(Screen next) {
        startTransition(next, false);
    }

    /** Quit the game. Plays the goodbye screen first when it is turned on. */
    public void quit() {
        if (!Settings.introOutro) {
            Gdx.app.exit();
            return;
        }
        quitting = true;
    }

    /** Called when the window's close button is pressed. Returns true if the window may close right now. */
    public boolean onCloseRequested() {
        if (!Settings.introOutro || getScreen() instanceof OutroScreen) return true;   // pressing it twice closes at once
        quit();
        return false;
    }

    /** The background music player (never null once the game has started). */
    public MenuMusic menuMusic() {
        return menuMusic;
    }

    private void startTransition(Screen next, boolean dispose) {
        if (phase == Phase.OUT) return;
        // menus play music, gameplay and the editor do not
        if (menuMusic != null) menuMusic.setActive(!(next instanceof PlayScreen || next instanceof EditorScreen
                || next instanceof IntroScreen || next instanceof OutroScreen));
        if (phase == Phase.IN) phaseT = (1f - phaseT / IN_T) * OUT_T; // continue from the current fade level
        else phaseT = 0f;
        pending = next;
        disposeOld = dispose;
        phase = Phase.OUT;
        Gdx.input.setInputProcessor(null);
    }

    /** 0 = fully visible, 1 = fully black. */
    public float fadeAlpha() {
        if (phase == Phase.OUT) return Math.min(1f, phaseT / OUT_T);
        if (phase == Phase.IN) return Math.max(0f, 1f - phaseT / IN_T);
        return 0f;
    }

    @Override
    public void render() {
        float dt = Gdx.graphics.getDeltaTime();
        if (phase == Phase.OUT) {
            phaseT += dt;
            if (phaseT >= OUT_T) {
                Screen old = getScreen();
                setScreen(pending);
                if (disposeOld && old != null && old != pending) old.dispose();
                pending = null;
                phase = Phase.IN;
                phaseT = 0f;
            }
        } else if (phase == Phase.IN) {
            phaseT += dt;
            if (phaseT >= IN_T) phase = Phase.NONE;
        }

        if (quitting && phase != Phase.OUT && !(getScreen() instanceof OutroScreen)) {
            startTransition(new OutroScreen(this), true);
        }
        if (menuMusic != null) menuMusic.update(dt);
        Fonts.update(dt);   // rebuild fonts at the new size once the window has settled
        super.render();

        // overlay: fade to black + toast
        ovView.apply();
        ovShapes.setProjectionMatrix(ovCam.combined);
        ovBatch.setProjectionMatrix(ovCam.combined);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        float a = fadeAlpha();
        if (a > 0.001f) {
            ovShapes.begin(ShapeRenderer.ShapeType.Filled);
            ovShapes.setColor(0f, 0f, 0f, a);
            ovShapes.rect(-20, -20, 1320, 760);
            ovShapes.end();
        }
        Toast.update(dt);
        Toast.draw(ovShapes, ovBatch);
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        ovView.update(width, height, true);
        Fonts.onResize();
    }

    // ---------------- importing .osz files ----------------

    public void onFilesDropped(final String[] paths) {
        Gdx.app.postRunnable(() -> {
            List<File> files = new ArrayList<>();
            for (String p : paths) files.add(new File(p));
            Screen s = getScreen();
            if (s instanceof EditorMenuScreen) {   // an audio file dropped here starts a new chart, like osu!
                for (File f : files) {
                    if (EditorMenuScreen.isAudioFile(f)) {
                        ((EditorMenuScreen) s).importAudio(f);
                        return;
                    }
                }
            }
            importFiles(files.toArray(new File[0]));
        });
    }

    /** Import beatmap packs in the background, then refresh the current screen's song list. Call on the GL thread. */
    public void importFiles(final File[] files) {
        Toast.show(files.length == 1 ? "Importing..." : "Importing " + files.length + " files...");
        importer.execute(() -> {
            int sets = 0, charts = 0, dup = 0, bad = 0, noMania = 0;
            for (File f : files) {
                if (!f.getName().toLowerCase().endsWith(".osz")) { bad++; continue; }
                try {
                    int r = OszImporter.importFile(f);
                    if (r == OszImporter.ALREADY) dup++;
                    else if (r == 0) noMania++;   // a pack with no osu!mania charts is not kept
                    else { sets++; charts += r; }
                } catch (Exception e) {
                    Gdx.app.error("Import", "Could not import " + f.getName(), e);
                    bad++;
                }
            }
            final String msg;
            if (sets > 0) msg = "Imported " + sets + " beatmap" + (sets == 1 ? "" : "s") + " (" + charts + " charts)";
            else if (dup > 0) msg = "Already imported";
            else if (noMania > 0 && bad == 0) msg = "No playable charts found in " + (noMania == 1 ? "that file" : "those files");
            else msg = bad > 0 ? "Those files could not be imported. Drop .osz files." : "Drop .osz files to import them";
            Gdx.app.postRunnable(() -> {
                Toast.show(msg);
                refreshAfterImport();
            });
        });
    }

    @Override
    public void dispose() {
        importer.shutdown();   // lets a running import finish, so no half-unpacked folder is left
        super.dispose();
        Screen s = getScreen();
        if (s != null) s.dispose();
        if (menuMusic != null) menuMusic.dispose();
        if (ovShapes != null) ovShapes.dispose();
        if (ovBatch != null) ovBatch.dispose();
        Fonts.dispose();
    }
}
