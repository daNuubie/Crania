package com.osumania.screens;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.utils.Align;
import com.osumania.core.OsuManiaGame;
import com.osumania.gameplay.Mods;
import com.osumania.ui.Button;
import com.osumania.ui.ChoiceRow;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Stepper;
import com.osumania.ui.Theme;
import com.osumania.ui.Toggle;

/** Pick gameplay modifiers. Opened from Song Select (Mods button or F1); Back returns to it. */
public class ModsScreen extends MenuScreen {
    private static final float CARD_X = 40, CARD_Y = 88, CARD_W = 1200, CARD_H = 548;
    private static final float COL_GAP = 40, ROW_H = 60;
    private static final float WIDTH = (CARD_W - 56 - COL_GAP) / 2f;
    private final int[] filled = new int[2];   // rows placed so far in the left and the right column

    private final MenuScreen back;
    private KeyConvertScreen keyScreen;   // made on first use, then reused

    public ModsScreen(OsuManiaGame game, MenuScreen back) {
        super(game);
        this.back = back;
        title = "Mods";
        showBottomBar = true;
        slideWidgets = false;

        addButton("Back", 24, 14, 124, 44, Button.Style.SECONDARY, this::onBack);
        addButton("Clear all", 166, 14, 150, 44, Button.Style.SECONDARY, Mods::clear);

        // left column: difficulty and failing, right column: how the notes look and which notes you get
        row(0, "Easy", "Hit windows and HP drain are twice as forgiving", "x0.5",
                () -> Mods.easy, Mods::setEasy);
        row(0, "Hard Rock", "Tighter hit windows and faster HP drain", "x1.06",
                () -> Mods.hardRock, Mods::setHardRock);
        row(0, "No Fail", "Keep playing when HP runs out", "x0.5",
                () -> Mods.noFail, Mods::setNoFail);
        row(0, "Sudden Death", "The run fails on your first MISS", "",
                () -> Mods.suddenDeath, Mods::setSuddenDeath);
        row(0, "Perfect", "The run fails on anything below PERFECT", "",
                () -> Mods.perfect, Mods::setPerfect);
        row(0, "Auto", "The game plays the chart for you. Not saved, no replay", "",
                () -> Mods.auto, Mods::setAuto);
        choiceRow(0, "Key Convert", "Play charts as 1K to 9K", "x0.9",
                () -> Mods.keyTargetText(Mods.keyTarget), () -> Mods.keyTarget != 0, this::openKeyConvert);
        row(1, "Hidden", "Notes fade out before the hit line", "x1.06",
                () -> Mods.hidden, Mods::setHidden);
        row(1, "Fade In", "Notes only show up close to the hit line", "x1.06",
                () -> Mods.fadeIn, Mods::setFadeIn);
        row(1, "Flashlight", "Notes show only in a small band above the line", "x1.12",
                () -> Mods.flashlight, Mods::setFlashlight);
        row(1, "Mirror", "Flips the lanes left to right", "",
                () -> Mods.mirror, Mods::setMirror);
        row(1, "Random", "Shuffles the lanes every time you play", "",
                () -> Mods.random, Mods::setRandom);
        row(1, "Hold Off", "Hold notes become single taps", "x0.9",
                () -> Mods.holdOff, Mods::setHoldOff);
        row(1, "No Release", "Letting go of a hold is never judged", "x0.9",
                () -> Mods.noRelease, Mods::setNoRelease);

        // song speed: Half Time below 1.00x, Double Time above. A full-width row under both columns, so it never
        // squeezes into the last toggle row
        float sw = 760, sx = CARD_X + (CARD_W - sw) / 2f;
        widgets.add(new Stepper("Song speed  (Half / Double Time, the pitch stays)", sx, CARD_Y + 26, sw, 66,
                () -> speedText(),
                () -> Mods.setRate(Mods.rate - 0.25), () -> Mods.setRate(Mods.rate - Mods.RATE_STEP),
                () -> Mods.setRate(Mods.rate + Mods.RATE_STEP), () -> Mods.setRate(Mods.rate + 0.25)));
    }

    private static String speedText() {
        String code = Mods.rateCode(Mods.rate);
        return String.format(Locale.US, "%.2fx", Mods.rate) + (code.isEmpty() ? "" : (Mods.rate < 1 ? "  HT" : "  DT"))
                + String.format(Locale.US, "  (score x%.2f)", Mods.rateMultiplier(Mods.rate));
    }

    private void openKeyConvert() {
        if (keyScreen == null) keyScreen = new KeyConvertScreen(game, this);
        game.showScreen(keyScreen);
    }

    /** Adds the next row under the ones already in the column; its right side opens a screen instead of switching. */
    private void choiceRow(int col, String label, String hint, String tag, Supplier<String> value, BooleanSupplier active,
                           Runnable open) {
        int line = filled[col]++;
        float x = CARD_X + 28 + col * (WIDTH + COL_GAP);
        ChoiceRow r = new ChoiceRow(label, x, CARD_Y + CARD_H - 18 - ROW_H * (line + 1), WIDTH, ROW_H, value, active, open);
        r.hint = hint;
        r.tag = tag;
        widgets.add(r);
    }

    /** Adds the next toggle under the ones already in the column (0 = left, 1 = right). */
    private void row(int col, String label, String hint, String tag, BooleanSupplier get, Consumer<Boolean> set) {
        int line = filled[col]++;
        float x = CARD_X + 28 + col * (WIDTH + COL_GAP);
        Toggle t = new Toggle(label, x, CARD_Y + CARD_H - 18 - ROW_H * (line + 1), WIDTH, ROW_H, get, set);
        t.hint = hint;
        t.tag = tag;
        widgets.add(t);
    }

    @Override
    protected void drawShapesExtra() {
        Draw.panel(shapes, CARD_X, CARD_Y, CARD_W, CARD_H, 20, Theme.GLASS);
        shapes.setColor(1f, 1f, 1f, 0.08f);   // line between the toggles and the song speed row
        shapes.rect(CARD_X + 28, CARD_Y + 104, CARD_W - 56, 1f);
    }

    @Override
    protected void drawExtra() {
        String active = Mods.any() ? Mods.summary() : "none";
        Draw.text(batch, Fonts.body, "Active: " + active, 340, 36, 400, Align.left, Theme.TEXT_DIM);
        Draw.text(batch, Fonts.body, String.format(Locale.US, "Score multiplier  x%.2f", Mods.multiplier()),
                W - 440, 36, 400, Align.right, Theme.ACCENT_LIGHT);
    }

    @Override
    public void dispose() {
        super.dispose();
        if (keyScreen != null) keyScreen.dispose();
    }

    @Override
    protected boolean onKey(int keycode) {
        if (keycode == Input.Keys.F1) {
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
