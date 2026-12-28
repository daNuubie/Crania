package com.osumania.ui;

import java.util.function.Consumer;

import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;

/** A single-line text box. The owning screen routes keyboard input to the focused field. */
public class TextField extends Widget {
    public final String label;
    public String text;
    public boolean focused;
    public int maxLen = 60;
    public Runnable onPress;            // screen uses this to move focus
    public Consumer<String> onChange;

    private float blink;
    private final GlyphLayout layout = new GlyphLayout();

    public TextField(String label, float x, float y, float w, float h, String text) {
        super(x, y, w, h);
        this.label = label;
        this.text = text == null ? "" : text;
    }

    public void type(char c) {
        if (c < 32 || c > 126 || text.length() >= maxLen) return;
        text += c;
        changed();
    }

    public void backspace() {
        if (text.isEmpty()) return;
        text = text.substring(0, text.length() - 1);
        changed();
    }

    private void changed() {
        blink = 0f;
        if (onChange != null) onChange.accept(text);
    }

    @Override
    public void tick(float dt, boolean hover) {
        blink += dt;
    }

    @Override
    public void drawShape(ShapeRenderer s, boolean hover) {
        if (focused) {
            s.setColor(Theme.ACCENT);
            Draw.roundRect(s, x - 2, y - 2, w + 4, h + 4, 14);
        }
        s.setColor(Theme.INPUT);
        Draw.roundRect(s, x, y, w, h, 12);
    }

    @Override
    public void drawText(SpriteBatch b) {
        Draw.text(b, Fonts.small, label, x, y + h + 14, w, Align.left, Theme.TEXT_DIM);
        String shown = text;
        layout.setText(Fonts.body, shown.isEmpty() ? " " : shown);
        while (shown.length() > 1 && layout.width > w - 40) {   // too long for the box: show the end, where the cursor is
            shown = shown.substring(1);
            layout.setText(Fonts.body, shown);
        }
        Draw.text(b, Fonts.body, shown, x + 14, y + h / 2f, w - 28, Align.left, Theme.TEXT);
        if (focused && (blink % 1f) < 0.55f) {
            layout.setText(Fonts.body, shown.isEmpty() ? " " : shown);
            float cx = x + 14 + (shown.isEmpty() ? 0 : layout.width) + 2;
            Draw.text(b, Fonts.body, "|", cx, y + h / 2f, 10, Align.left, Theme.ACCENT_LIGHT);
        }
    }

    @Override
    public boolean press(float mx, float my) {
        if (onPress != null) onPress.run();
        return true;
    }
}
