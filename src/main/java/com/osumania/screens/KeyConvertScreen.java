package com.osumania.screens;

import java.util.Locale;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.utils.Align;
import com.osumania.chart.KeyConverter;
import com.osumania.core.OsuManiaGame;
import com.osumania.gameplay.Mods;
import com.osumania.ui.Button;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.KeyTile;
import com.osumania.ui.Theme;

/**
 * Key Convert picker: one tile per key count (Off, 1K to 9K), each with a little piano. Opened from the Mods screen;
 * Back returns to it. The pick is a mod, so it lasts until the game closes.
 */
public class KeyConvertScreen extends MenuScreen {
    private static final float CARD_X = 40, CARD_Y = 88, CARD_W = 1200, CARD_H = 548;
    private static final float TILE_W = 176, TILE_H = 196, GAP = 28;
    private static final int PER_ROW = 5;

    private final MenuScreen back;

    public KeyConvertScreen(OsuManiaGame game, MenuScreen back) {
        super(game);
        this.back = back;
        title = "Key Convert";
        subtitle = "play every chart with this many keys";
        showBottomBar = true;
        slideWidgets = false;

        addButton("Back", 24, 14, 124, 44, Button.Style.SECONDARY, this::onBack);
        addButton("Off", 166, 14, 124, 44, Button.Style.SECONDARY, () -> Mods.setKeyTarget(0));

        // Off, 1K ... 9K in two rows of five, the top row first
        float rowW = PER_ROW * TILE_W + (PER_ROW - 1) * GAP;
        float x0 = CARD_X + (CARD_W - rowW) / 2f;
        float yTop = CARD_Y + CARD_H - 78 - TILE_H, yBottom = yTop - TILE_H - 26;
        for (int k = 0; k <= KeyConverter.MAX_KEYS; k++) {
            final int keys = k;
            int slot = k, col = slot % PER_ROW;
            float y = slot < PER_ROW ? yTop : yBottom;
            widgets.add(new KeyTile(keys, x0 + col * (TILE_W + GAP), y, TILE_W, TILE_H,
                    () -> Mods.keyTarget == keys, () -> Mods.setKeyTarget(keys)));
        }
    }

    @Override
    protected void drawShapesExtra() {
        Draw.panel(shapes, CARD_X, CARD_Y, CARD_W, CARD_H, 20, Theme.GLASS);
    }

    @Override
    protected void drawExtra() {
        Draw.text(batch, Fonts.body, "Pick the key count every chart is played with", CARD_X + 36, CARD_Y + CARD_H - 38,
                CARD_W - 72, Align.left, Theme.TEXT);
        int k = Mods.keyTarget;
        String info;
        if (k == 0) {
            info = "Off: charts are played with their own key count.";
        } else {
            info = "Charts with more keys fold down to " + k + "K and wide chords get thinner. Charts with fewer keys spread out"
                    + " over " + k + " lanes. Score x0.90.";
        }
        Draw.text(batch, Fonts.small, Draw.fit(Fonts.small, info, CARD_W - 72), CARD_X + 36, CARD_Y + 34, CARD_W - 72,
                Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.body, "Active: " + (Mods.any() ? Mods.summary() : "none"), 340, 36, 400, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.body, String.format(Locale.US, "Score multiplier  x%.2f", Mods.multiplier()),
                W - 440, 36, 400, Align.right, Theme.ACCENT_LIGHT);
    }

    @Override
    protected boolean onKey(int keycode) {
        // 0 to 9 (also on the number pad) pick the matching tile
        int d = -1;
        if (keycode >= Input.Keys.NUM_0 && keycode <= Input.Keys.NUM_9) d = keycode - Input.Keys.NUM_0;
        else if (keycode >= Input.Keys.NUMPAD_0 && keycode <= Input.Keys.NUMPAD_9) d = keycode - Input.Keys.NUMPAD_0;
        if (d >= 0) {
            Mods.setKeyTarget(d);
            return true;
        }
        if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.F1) {
            onBack();
            return true;
        }
        return false;
    }

    @Override
    protected void onBack() {
        game.showScreen(back);
    }
}
