package com.osumania.core;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;

public class Main {
    public static void main(String[] args) {
        final OsuManiaGame game = new OsuManiaGame();
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Crania");
        // Portable settings: when a .prefs folder with the settings file sits next to the game (the exe kit puts one
        // there), the settings are read and saved inside the game folder instead of the user folder.
        if (new java.io.File(".prefs/osumania").exists()) {
            config.setPreferencesConfig(".prefs/", Files.FileType.Local);
        }
        // window / taskbar icon, several sizes so every OS can pick the one it needs (files in assets/icons)
        config.setWindowIcon(Files.FileType.Internal, "icons/icon256.png", "icons/icon128.png", "icons/icon64.png",
                "icons/icon48.png", "icons/icon32.png", "icons/icon16.png");
        config.setWindowedMode(1280, 720);
        config.setResizable(true);
        config.useVsync(false);
        config.setForegroundFPS(240);
        config.setBackBufferConfig(8, 8, 8, 8, 16, 0, 4); // 4x MSAA
        config.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override
            public boolean closeRequested() {
                return game.onCloseRequested();   // plays the outro first when it is on
            }

            @Override
            public void filesDropped(String[] files) {
                game.onFilesDropped(files);
            }
        });
        new Lwjgl3Application(game, config);
    }
}
