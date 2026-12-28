package com.osumania.screens;

import java.util.ArrayList;
import java.util.List;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import com.badlogic.gdx.utils.Align;
import com.osumania.core.Changelog;
import com.osumania.core.OsuManiaGame;
import com.osumania.core.Settings;
import com.osumania.ui.Button;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Theme;

/** The update log: every version with what is new, improved or fixed. Content comes from assets/changelog.txt. */
public class ChangelogScreen extends MenuScreen {
    private static final float LIST_X = 140, LIST_W = 1000, LIST_TOP = 640, LIST_BOT = 84;
    private static final float VIEW_H = LIST_TOP - LIST_BOT;
    private static final float BAR_X = LIST_X + LIST_W + 16;
    private static final float PAD = 24, HEAD_H = 62, TAG_W = 118;
    private static final float TEXT_X = PAD + TAG_W + 16;
    private static final float TEXT_W = LIST_W - TEXT_X - PAD;

    private static final class Box {
        Changelog.Release rel;
        float y, h;
        float[] itemY, itemH;
        boolean latest, open;
    }

    private final List<Box> boxes = new ArrayList<>();
    private final Rectangle clip = new Rectangle(), scissor = new Rectangle();
    private final java.util.Set<String> toggled = new java.util.HashSet<>();   // releases the player opened or closed
    private float scroll, scrollTarget, contentH;
    private boolean dragBar;

    public ChangelogScreen(OsuManiaGame game) {
        super(game);
        title = "Update Log";
        showBottomBar = true;
        addButton("Back", 24, 13, 130, 46, Button.Style.SECONDARY, this::onBack);

        Settings.lastSeenLog = Changelog.latestVersion();
        Settings.save();
        layout();
    }

    private void layout() {
        boxes.clear();
        float y = 0;
        boolean first = true;
        for (Changelog.Release r : Changelog.load()) {
            Box b = new Box();
            b.rel = r;
            b.y = y;
            b.latest = first;
            first = false;
            b.open = b.latest != toggled.contains(r.version);   // only the newest starts open
            int n = b.open ? r.items.size() : 0;
            b.itemY = new float[n];
            b.itemH = new float[n];
            float iy = HEAD_H;
            for (int i = 0; i < n; i++) {
                float th = Draw.wrappedHeight(Fonts.small, r.items.get(i).text, TEXT_W);
                b.itemH[i] = Math.max(36f, th + 16f);
                b.itemY[i] = iy;
                iy += b.itemH[i];
            }
            b.h = b.open ? iy + 16 : HEAD_H;
            boxes.add(b);
            y += b.h + 12;
        }
        contentH = y;
    }

    private static Color tagColor(String tag) {
        switch (tag) {
            case "NEW": return new Color(0.45f, 1f, 0.60f, 1f);
            case "IMPROVED": return new Color(0.45f, 0.72f, 1f, 1f);
            case "FIXED": return new Color(1f, 0.66f, 0.36f, 1f);
            case "CHANGED": return new Color(0.80f, 0.56f, 1f, 1f);
            case "REMOVED": return new Color(1f, 0.42f, 0.46f, 1f);
            default: return new Color(0.75f, 0.75f, 0.86f, 1f);
        }
    }

    private float boxTop(Box b) {
        return LIST_TOP + scroll - b.y;
    }

    private boolean beginClip(Matrix4 transform) {
        clip.set(0, LIST_BOT, W, VIEW_H);
        ScissorStack.calculateScissors(camera, viewport.getScreenX(), viewport.getScreenY(),
                viewport.getScreenWidth(), viewport.getScreenHeight(), transform, clip, scissor);
        return ScissorStack.pushScissors(scissor);
    }

    @Override
    protected void update(float dt) {
        float max = Math.max(0f, contentH - VIEW_H);
        scrollTarget = Math.max(0f, Math.min(max, scrollTarget));
        if (!dragBar) {
            scroll += (scrollTarget - scroll) * Math.min(1f, 14f * dt);
            if (Math.abs(scrollTarget - scroll) < 0.05f) scroll = scrollTarget;
        }
    }

    @Override
    protected void drawShapesExtra() {
        shapes.flush();
        boolean clipped = beginClip(shapes.getTransformMatrix());
        for (Box b : boxes) {
            float top = boxTop(b);
            if (top < LIST_BOT || top - b.h > LIST_TOP) continue;
            Draw.panel(shapes, LIST_X, top - b.h, LIST_W, b.h, 18, Theme.GLASS);
            if (b.latest) shapes.setColor(Theme.ACCENT);
            else shapes.setColor(0.45f, 0.40f, 0.62f, 1f);
            Draw.roundRect(shapes, LIST_X + 12, top - HEAD_H + 16, 6, HEAD_H - 32, 3);
            shapes.setColor(1f, 1f, 1f, 0.08f);
            shapes.rect(LIST_X + PAD, top - HEAD_H, LIST_W - 2 * PAD, 1);
            for (int i = 0; i < b.itemY.length; i++) {
                float itemTop = top - b.itemY[i];
                shapes.setColor(tagColor(b.rel.items.get(i).tag));
                Draw.roundRect(shapes, LIST_X + PAD, itemTop - 34, TAG_W, 24, 12);
            }
        }
        shapes.flush();
        if (clipped) ScissorStack.popScissors();

        if (contentH > VIEW_H) {
            shapes.setColor(1f, 1f, 1f, 0.06f);
            Draw.roundRect(shapes, BAR_X, LIST_BOT, 6, VIEW_H, 3);
            float thumbH = Math.max(36f, VIEW_H * VIEW_H / contentH);
            float t = scroll / (contentH - VIEW_H);
            shapes.setColor(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, dragBar ? 1f : 0.7f);
            Draw.roundRect(shapes, BAR_X, LIST_TOP - thumbH - t * (VIEW_H - thumbH), 6, thumbH, 3);
        }
    }

    @Override
    protected void drawExtra() {
        Draw.text(batch, Fonts.small, "Current version  v" + Changelog.latestVersion(), W - 380, H - 36, 340, Align.right, Theme.TEXT_DIM);

        batch.flush();
        boolean clipped = beginClip(batch.getTransformMatrix());
        for (Box b : boxes) {
            float top = boxTop(b);
            if (top < LIST_BOT || top - b.h > LIST_TOP) continue;
            Changelog.Release r = b.rel;
            float midY = top - HEAD_H / 2f;
            String ver = "v" + r.version;
            Draw.text(batch, Fonts.heading, ver, LIST_X + 34, midY, 200, Align.left, b.latest ? Theme.ACCENT_LIGHT : Theme.TEXT);
            float vw = Draw.textWidth(Fonts.heading, ver);
            if (!r.title.isEmpty()) {
                Draw.text(batch, Fonts.body, Draw.fit(Fonts.body, r.title, LIST_W - 340 - vw), LIST_X + 34 + vw + 22, midY, LIST_W, Align.left, Theme.TEXT);
            }
            Draw.text(batch, Fonts.body, b.open ? "-" : "+", LIST_X + LIST_W - PAD - 200, midY, 30, Align.center, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.small, r.date, LIST_X + LIST_W - PAD - 160, midY, 160, Align.right, Theme.TEXT_DIM);

            for (int i = 0; i < b.itemY.length; i++) {
                Changelog.Item it = r.items.get(i);
                float itemTop = top - b.itemY[i];
                Draw.text(batch, Fonts.small, it.tag, LIST_X + PAD, itemTop - 22, TAG_W, Align.center, new Color(0.05f, 0.04f, 0.10f, 1f));
                Draw.textWrapped(batch, Fonts.small, it.text, LIST_X + TEXT_X, itemTop - 10, TEXT_W, Theme.TEXT);
            }
        }
        if (boxes.isEmpty()) {
            Draw.text(batch, Fonts.body, "No update log found.", LIST_X, 380, LIST_W, Align.center, Theme.TEXT_DIM);
            Draw.text(batch, Fonts.small, "Put your entries in assets/changelog.txt", LIST_X, 340, LIST_W, Align.center, Theme.TEXT_DIM);
        }
        batch.flush();
        if (clipped) ScissorStack.popScissors();

        Draw.text(batch, Fonts.small, "Click a version to open or close it",
                170, 36, 940, Align.center, Theme.TEXT_DIM);
    }

    private void dragBarTo(float my) {
        float max = contentH - VIEW_H;
        if (max <= 0f) return;
        float thumbH = Math.max(36f, VIEW_H * VIEW_H / contentH);
        float t = (LIST_TOP - my - thumbH / 2f) / (VIEW_H - thumbH);
        scrollTarget = scroll = Math.max(0f, Math.min(1f, t)) * max;
    }

    @Override
    protected boolean onTouch(float mx, float my) {
        if (contentH > VIEW_H && mx >= BAR_X - 10 && mx <= BAR_X + 16 && my >= LIST_BOT && my <= LIST_TOP) {
            dragBar = true;
            dragBarTo(my);
            return true;
        }
        if (mx < LIST_X || mx > LIST_X + LIST_W || my < LIST_BOT || my > LIST_TOP) return false;
        for (Box b : boxes) {
            float top = boxTop(b);
            if (my <= top && my >= top - HEAD_H) {
                if (!toggled.remove(b.rel.version)) toggled.add(b.rel.version);
                layout();
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onDrag(float mx, float my) {
        if (dragBar) dragBarTo(my);
    }

    @Override
    protected void onRelease(float mx, float my) {
        dragBar = false;
    }

    @Override
    protected void onScroll(float amount) {
        scrollTarget += amount * 90f;
    }

    @Override
    protected boolean onKey(int keycode) {
        switch (keycode) {
            case Input.Keys.UP: scrollTarget -= 70; return true;
            case Input.Keys.DOWN: scrollTarget += 70; return true;
            case Input.Keys.PAGE_UP: scrollTarget -= VIEW_H * 0.85f; return true;
            case Input.Keys.PAGE_DOWN: scrollTarget += VIEW_H * 0.85f; return true;
            case Input.Keys.HOME: scrollTarget = 0; return true;
            case Input.Keys.END: scrollTarget = Math.max(0f, contentH - VIEW_H); return true;
            default: return false;
        }
    }

    @Override
    protected void onBack() {
        game.switchTo(new MainMenuScreen(game));
    }
}
