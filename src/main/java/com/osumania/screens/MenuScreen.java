package com.osumania.screens;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.osumania.core.OsuManiaGame;
import com.osumania.ui.Backdrop;
import com.osumania.ui.Button;
import com.osumania.ui.Draw;
import com.osumania.ui.Fonts;
import com.osumania.ui.Theme;
import com.osumania.ui.Widget;

/** Shared code for menu screens: background, top bar, widgets, animations, mouse and key handling. */
public abstract class MenuScreen extends ScreenAdapter {
    protected static final int W = 1280, H = 720;

    protected final OsuManiaGame game;
    protected final OrthographicCamera camera = new OrthographicCamera();
    protected final Viewport viewport = new FitViewport(W, H, camera);
    protected final ShapeRenderer shapes = new ShapeRenderer();
    protected final SpriteBatch batch = new SpriteBatch();
    protected final List<Widget> widgets = new ArrayList<>();
    protected final Vector2 mouse = new Vector2();
    protected String title = "";
    protected boolean showTopBar = true;
    protected boolean showBubbles = true;
    protected boolean showBottomBar = false;  // footer bar (Back button etc. sit on it)
    protected String subtitle = "";           // small grey text after the title
    protected boolean slideWidgets = true;   // widgets slide in from the right when the screen opens
    protected Backdrop backdrop;             // optional chart background (subclass creates it)
    protected float backdropDim = 0.6f;
    protected float time;                    // seconds since the screen opened
    /** When set, widgets with scrollable = true are drawn and clicked only inside this rectangle (virtual 1280x720 units). */
    protected Rectangle widgetClip;


    private Widget active;
    private final Matrix4 tmp = new Matrix4();
    private final Rectangle scissor = new Rectangle();
    private final float[] bx = new float[14], by = new float[14], br = new float[14], bs = new float[14];

    protected MenuScreen(OsuManiaGame game) {
        this.game = game;
        Random r = new Random(11);
        for (int i = 0; i < bx.length; i++) {
            bx[i] = r.nextFloat() * W;
            by[i] = r.nextFloat() * H;
            br[i] = 25f + r.nextFloat() * 80f;
            bs[i] = 8f + r.nextFloat() * 18f;
        }
    }

    // ----- hooks for subclasses -----
    protected List<Widget> getWidgets() { return widgets; }
    protected void onBack() {}
    protected boolean onKey(int keycode) { return false; }
    protected void onTyped(char c) {}
    protected boolean onTouch(float mx, float my) { return false; }
    protected boolean onRightClick(float mx, float my) { return false; }
    protected void onDrag(float mx, float my) {}
    protected void onRelease(float mx, float my) {}
    protected void onScroll(float amount) {}
    protected void update(float delta) {}
    /** ShapeRenderer is begun. Drawn after the background, before widgets. */
    protected void drawShapesExtra() {}
    /** SpriteBatch is begun. Drawn after widget text. */
    protected void drawExtra() {}

    protected Button addButton(String label, float x, float y, float w, float h,
                               Button.Style style, Runnable onClick) {
        Button b = new Button(label, x, y, w, h, style, onClick);
        widgets.add(b);
        return b;
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                updateMouse();
                if (button == Input.Buttons.RIGHT) return onRightClick(mouse.x, mouse.y);
                if (button != Input.Buttons.LEFT) return false;
                for (Widget wd : new ArrayList<>(getWidgets())) {
                    if (over(wd) && wd.press(mouse.x, mouse.y)) {
                        active = wd;
                        return true; // stop: the press may have started a screen change
                    }
                }
                return onTouch(mouse.x, mouse.y);
            }

            @Override
            public boolean touchDragged(int sx, int sy, int pointer) {
                updateMouse();
                if (active != null) {
                    active.drag(mouse.x, mouse.y);
                    return true;
                }
                onDrag(mouse.x, mouse.y);
                return true;
            }

            @Override
            public boolean touchUp(int sx, int sy, int pointer, int button) {
                updateMouse();
                if (active != null) {
                    active.release();
                    active = null;
                    return true;
                }
                onRelease(mouse.x, mouse.y);
                return true;
            }

            @Override
            public boolean scrolled(float amountX, float amountY) {
                onScroll(amountY);
                return true;
            }

            @Override
            public boolean keyDown(int keycode) {
                if (onKey(keycode)) return true;
                if (keycode == Input.Keys.ESCAPE) {
                    onBack();
                    return true;
                }
                return false;
            }

            @Override
            public boolean keyTyped(char character) {
                onTyped(character);
                return true;
            }
        });
    }

    /** True when the mouse is over the widget and (for scrollable widgets) inside the clip area. */
    private boolean over(Widget wd) {
        if (!wd.enabled || !wd.visible || !wd.contains(mouse.x, mouse.y)) return false;
        return !wd.scrollable || widgetClip == null || widgetClip.contains(mouse.x, mouse.y);
    }

    private boolean beginWidgetClip(Matrix4 transform) {
        if (widgetClip == null) return false;
        ScissorStack.calculateScissors(camera, viewport.getScreenX(), viewport.getScreenY(),
                viewport.getScreenWidth(), viewport.getScreenHeight(), transform, widgetClip, scissor);
        return ScissorStack.pushScissors(scissor);
    }

    /** SpriteBatch.end() switches blending off, so turn it back on before every shape pass. */
    private void beginShapes() {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeType.Filled);
    }

    /** Draws everything after this call at the given camera zoom (1 = the plain 1280 x 720 layout). Flushes what is pending first. */
    private void setZoom(float z) {
        if (shapes.isDrawing()) shapes.flush();
        if (batch.isDrawing()) batch.flush();
        camera.zoom = z;
        camera.update();
        shapes.setProjectionMatrix(camera.combined);
        batch.setProjectionMatrix(camera.combined);
    }

    protected void updateMouse() {
        mouse.set(Gdx.input.getX(), Gdx.input.getY());
        viewport.unproject(mouse);
    }

    private float slideOffset(int index) {
        if (!slideWidgets) return 0f;
        float t = (time - index * 0.05f) / 0.45f;
        return t >= 1f ? 0f : (1f - Draw.easeOutCubic(t)) * 90f;
    }

    @Override
    public void render(float delta) {
        time += delta;
        update(delta);
        updateMouse();
        if (backdrop != null) backdrop.update(delta);

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        setZoom(1f);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        List<Widget> list = getWidgets();
        for (Widget wd : list) wd.tick(delta, over(wd));

        beginShapes();
        shapes.rect(0, 0, W, H, Theme.BG_BOTTOM, Theme.BG_BOTTOM, Theme.BG_TOP, Theme.BG_TOP);
        if (showBubbles) {
            for (int i = 0; i < bx.length; i++) {
                float y = (by[i] + time * bs[i]) % (H + 2 * br[i]) - br[i];
                float x = bx[i] + (float) Math.sin(time * 0.3f + i) * 20f;
                shapes.setColor(1f, 0.45f, 0.75f, 0.05f);
                shapes.circle(x, y, br[i], 40);
            }
        }
        shapes.end();

        if (backdrop != null) {
            batch.begin();
            backdrop.draw(batch, backdropDim, 1f);
            batch.end();
        }

        beginShapes();
        drawShapesExtra();
        if (showTopBar) {
            shapes.setColor(0f, 0f, 0f, 0.20f);
            shapes.rect(0, H - 77, W, 7);
            shapes.setColor(Theme.BAR);
            shapes.rect(0, H - 70, W, 70);
            Draw.gradientBar(shapes, 0, H - 72, W, 2, Theme.ACCENT, new Color(Theme.ACCENT.r, Theme.ACCENT.g, Theme.ACCENT.b, 0f));
        }
        if (showBottomBar) {
            shapes.setColor(Theme.BAR);
            shapes.rect(0, 0, W, 72);
            shapes.setColor(1f, 1f, 1f, 0.10f);
            shapes.rect(0, 72, W, 1);
        }
        for (int pass = 0; pass < 2; pass++) {
            boolean clipped = false;
            if (pass == 1) { shapes.flush(); clipped = beginWidgetClip(shapes.getTransformMatrix()); }
            for (int i = 0; i < list.size(); i++) {
                Widget wd = list.get(i);
                if (!wd.visible || wd.scrollable != (pass == 1)) continue;
                float dx = slideOffset(i);
                if (dx > 0.01f) { tmp.setToTranslation(dx, 0f, 0f); shapes.setTransformMatrix(tmp); }
                wd.drawShape(shapes, over(wd));
                if (dx > 0.01f) { tmp.idt(); shapes.setTransformMatrix(tmp); }
            }
            if (pass == 1) { shapes.flush(); if (clipped) ScissorStack.popScissors(); }
        }
        shapes.end();

        batch.begin();
        if (showTopBar) {
            Draw.text(batch, Fonts.heading, title, 28, H - 35, 900, Align.left, Theme.TEXT);
            if (!subtitle.isEmpty()) {
                float tw = Draw.textWidth(Fonts.heading, title);
                Draw.text(batch, Fonts.small, subtitle, 28 + tw + 16, H - 37, 600, Align.left, Theme.TEXT_DIM);
            }
        }
        for (int pass = 0; pass < 2; pass++) {
            boolean clipped = false;
            if (pass == 1) { batch.flush(); clipped = beginWidgetClip(batch.getTransformMatrix()); }
            for (int i = 0; i < list.size(); i++) {
                Widget wd = list.get(i);
                if (!wd.visible || wd.scrollable != (pass == 1)) continue;
                float dx = slideOffset(i);
                if (dx > 0.01f) { tmp.setToTranslation(dx, 0f, 0f); batch.setTransformMatrix(tmp); }
                wd.drawText(batch);
                if (dx > 0.01f) { tmp.idt(); batch.setTransformMatrix(tmp); }
            }
            if (pass == 1) { batch.flush(); if (clipped) ScissorStack.popScissors(); }
        }
        drawExtra();
        batch.end();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        shapes.dispose();
        batch.dispose();
        if (backdrop != null) backdrop.dispose();
    }
}
