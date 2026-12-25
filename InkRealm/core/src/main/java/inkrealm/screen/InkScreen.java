package inkrealm.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.ui.InkUI;

public abstract class InkScreen extends ScreenAdapter {
    protected final InkGame game;
    protected final Stage stage;
    protected final ExtendViewport viewport;
    protected Table root;
    protected float elapsed;
    private boolean leaving;

    public InkScreen(InkGame game) {
        this.game = game;
        float sc = uiScaleOf();
        this.viewport = new ExtendViewport(1280f / sc, 720f / sc);
        this.stage = new Stage(viewport);
        root = new Table();
        root.setFillParent(true);
    }

    /** Reads the persisted UI scale (0.8 – 1.1); larger world units make every control proportionally smaller. */
    protected float uiScaleOf() {
        float sc = 1f;
        try { if (game != null && game.settings != null) sc = game.settings.uiScale; } catch (Throwable ignored) {}
        return Math.max(0.75f, Math.min(1.15f, sc));
    }

    /** Re-applies the UI scale immediately; called on show() and live from the settings screen. */
    public void applyUiScale() {
        float sc = uiScaleOf();
        viewport.setMinWorldWidth(1280f / sc);
        viewport.setMinWorldHeight(720f / sc);
        if (Gdx.graphics != null) viewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
    }

    protected void setupStage() {
        stage.clear();
        root = new Table();
        root.setFillParent(true);
        stage.addActor(root);
    }

    @Override public void show() {
        applyUiScale();
        Gdx.input.setCursorCatched(false);
        Gdx.input.setInputProcessor(stage);
        onShown();
        fadeIn();
    }

    protected void fadeIn() {
        Image veil = new Image(InkUI.whiteRegion);
        veil.setColor(0.065f, 0.08f, 0.085f, 1f);
        veil.setFillParent(true);
        stage.addActor(veil);
        veil.addAction(Actions.sequence(Actions.fadeOut(0.42f, Interpolation.fade), Actions.run(new Runnable() {
            @Override public void run() { veil.remove(); }
        })));
    }

    protected void onShown() {}

    public void leaveToScreen(final InkScreen next) {
        if (leaving) return;
        leaving = true;
        final Image v = new Image(InkUI.whiteRegion);
        v.setColor(0.065f, 0.08f, 0.085f, 0f);
        v.setFillParent(true);
        stage.addActor(v);
        v.addAction(Actions.sequence(Actions.fadeIn(0.18f, Interpolation.fade), Actions.run(new Runnable() {
            @Override public void run() { Gdx.app.postRunnable(new Runnable() { @Override public void run() { game.setScreenNow(next); } }); }
        })));
    }

    public void leaveToRunnable(final Runnable r) {
        if (leaving) return;
        leaving = true;
        final Image v = new Image(InkUI.whiteRegion);
        v.setColor(0.065f, 0.08f, 0.085f, 0f);
        v.setFillParent(true);
        stage.addActor(v);
        v.addAction(Actions.sequence(Actions.fadeIn(0.18f, Interpolation.fade), Actions.run(new Runnable() {
            @Override public void run() { Gdx.app.postRunnable(r); }
        })));
    }

    @Override public void render(float delta) {
        delta = Math.min(delta, 0.05f);
        elapsed += delta;
        drawBackground(delta);
        stage.act(delta);
        stage.draw();
        afterDraw(delta);
    }

    protected void drawBackground(float delta) {
        Gdx.gl.glClearColor(0.92f, 0.89f, 0.83f, 1f);
        Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT);
    }
    protected void afterDraw(float delta) {}

    @Override public void resize(int width, int height) {
        viewport.update(width, height, true);
        onResize(width, height);
    }
    protected void onResize(int width, int height) {}

    @Override public void hide() {
        if (!(game.getScreen() instanceof inkrealm.screen.GameScreen)) Gdx.input.setCursorCatched(false);
    }

    @Override public void dispose() {
        try { stage.dispose(); } catch (Throwable ignored) {}
    }

    /** Full-window painting-style background actor drawn behind a table. */
    public static class WashActor extends Actor {
        public Color top = new Color(InkUI.PAPER_HI);
        public Color bottom = new Color(InkUI.PAPER);
        public Color blot = new Color(0.45f, 0.52f, 0.50f, 0.16f);
        public boolean dark = false;
        private float t = 0f;
        public WashActor(boolean dark) { this.dark = dark; if (dark) { top = new Color(0.075f, 0.095f, 0.10f, 1f); bottom = new Color(0.15f, 0.19f, 0.20f, 1f); blot = new Color(0.58f, 0.66f, 0.63f, 0.10f); } }
        @Override public void act(float delta) { super.act(delta); t += delta; }
        @Override public void draw(Batch batch, float parentAlpha) {
            float x = getX(), y = getY(), w = getWidth(), h = getHeight();
            batch.setColor(bottom); batch.draw(InkUI.whiteRegion, x, y, w, h);
            batch.setColor(top); batch.draw(InkUI.whiteRegion, x, y + h * 0.45f, w, h * 0.55f);
            // soft floating ink blots
            float dx = (float) Math.sin(t * 0.12f) * 26f, dy = (float) Math.cos(t * 0.09f) * 16f;
            batch.setColor(blot.r, blot.g, blot.b, blot.a * parentAlpha);
            batch.draw(InkUI.circleRegion, x + w * 0.72f + dx, y + h * 0.58f + dy, w * 0.46f, w * 0.46f);
            batch.setColor(blot.r * 0.8f, blot.g * 0.8f, blot.b * 0.8f, blot.a * 0.65f * parentAlpha);
            batch.draw(InkUI.circleRegion, x - w * 0.10f - dx * 0.5f, y - h * 0.18f, w * 0.52f, w * 0.52f);
            batch.setColor(1f, 1f, 1f, 1f);
            // paper fiber tile
            if (!dark) {
                batch.setColor(1f, 1f, 1f, 0.35f * parentAlpha);
                for (float gx = x; gx < x + w; gx += 256) for (float gy = y; gy < y + h; gy += 256) batch.draw(InkUI.paperTile.getRegion(), gx, gy, 256, 256);
                batch.setColor(1f, 1f, 1f, 1f);
            }
        }
    }
}
