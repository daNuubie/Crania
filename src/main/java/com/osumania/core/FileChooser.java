package com.osumania.core;

import java.io.File;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.filechooser.FileNameExtensionFilter;

import com.badlogic.gdx.Gdx;
import com.osumania.ui.Toast;

/** Native-looking "open file" dialogs: .osz beatmap packs and audio files for new charts. */
public final class FileChooser {
    private FileChooser() {}

    /** Pick one song (.mp3, .ogg, .wav) from anywhere on the computer. The callback runs on the game thread. */
    public static void pickAudio(final java.util.function.Consumer<File> onPick) {
        SwingUtilities.invokeLater(() -> {
            try {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception e) {
                    Gdx.app.log("FileChooser", "System look and feel not available, using the default: " + e);
                }
                File home = new File(System.getProperty("user.home"));
                File start = new File(home, "Music");
                if (!start.isDirectory()) start = new File(home, "Downloads");
                JFileChooser fc = new JFileChooser(start);
                fc.setDialogTitle("Choose a song for the new chart");
                fc.setFileFilter(new FileNameExtensionFilter("Audio files (*.mp3, *.ogg, *.wav)", "mp3", "ogg", "wav"));
                if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    final File f = fc.getSelectedFile();
                    Gdx.app.postRunnable(() -> onPick.accept(f));
                }
            } catch (Throwable t) {
                Gdx.app.error("FileChooser", "File dialog failed", t);
                Gdx.app.postRunnable(() -> Toast.show("File dialog unavailable. Drag the audio file into the window instead."));
            }
        });
    }

    public static void pickOsz(final OsuManiaGame game) {
        SwingUtilities.invokeLater(() -> {
            try {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception e) {
                    Gdx.app.log("FileChooser", "System look and feel not available, using the default: " + e);
                }
                JFileChooser fc = new JFileChooser(new File(System.getProperty("user.home"), "Downloads"));
                fc.setDialogTitle("Import osu! beatmaps (.osz)");
                fc.setMultiSelectionEnabled(true);
                fc.setFileFilter(new FileNameExtensionFilter("osu! beatmap packs (*.osz)", "osz"));
                if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    final File[] files = fc.getSelectedFiles();
                    Gdx.app.postRunnable(() -> game.importFiles(files));
                }
            } catch (Throwable t) {
                Gdx.app.error("FileChooser", "File dialog failed", t);
                Gdx.app.postRunnable(() -> Toast.show("File dialog unavailable. Drag the .osz into the window instead."));
            }
        });
    }
}
