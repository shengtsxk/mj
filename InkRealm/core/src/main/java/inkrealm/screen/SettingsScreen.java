package inkrealm.screen;

import inkrealm.core.InkFiles;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkUI;
import inkrealm.ui.SettingsPanel;

public class SettingsScreen extends InkScreen {
    private Texture bg;
    private boolean fromPause;
    private SettingsPanel panel;

    public SettingsScreen(InkGame game) { this(game, false); }

    public SettingsScreen(InkGame game, boolean fromPause) {
        super(game);
        this.fromPause = fromPause;
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        buildUi();
    }

    private void buildUi() {
        root.setFillParent(true);
        root.top();
        Table header = new Table();
        header.pad(12, 40, 4, 40);
        InkButton back = new InkButton("‹ 返 回", InkButton.PAPER, 20, true, 116, 42, new Runnable() {
            @Override public void run() { close(); }
        });
        header.add(back).width(116).height(42).padRight(20).bottom();
        Table titles = new Table();
        titles.add(InkUI.label("设 置", Assets.t46, InkUI.TEXT)).left();
        titles.row();
        titles.add(InkUI.label("调校水墨笔意与光追画质，找到属于你的丝滑山河", Assets.b16, InkUI.TEXT_MUTED)).left();
        header.add(titles).left().expandX();
        root.add(header).growX().row();

        final Runnable onChange = new Runnable() {
            @Override public void run() {
                game.settings.applyAudio();
                applyUiScale();
            }
        };
        panel = new SettingsPanel(game.settings, onChange, new Runnable() {
            @Override public void run() { close(); }
        });
        root.add(panel).width(SettingsPanel.PANEL_W).height(SettingsPanel.PANEL_H).top().padTop(2).row();
        root.add(InkUI.label("云昭·曦月 " + PlatformHost.get().getAppVersion() + "  ·  设置即时生效并自动保存", Assets.b14, InkUI.TEXT_MUTED)).expandY().top().padTop(10);

        root.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ESCAPE) { close(); return true; }
                return false;
            }
        });
        stage.addActor(root);
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_title");
        stage.setKeyboardFocus(root);
    }

    private void close() {
        game.settings.applyAudio();
        game.settings.save();
        if (fromPause) game.go(new MainMenuScreen(game));
        else game.go(new MainMenuScreen(game));
    }

    @Override protected void drawBackground(float delta) {
        Gdx.gl.glClearColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        batch.setColor(1f, 1f, 1f, 0.36f);
        LoginScreen.drawCover(batch, bg, 0, 0, W, H);
        batch.setColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 0.42f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        batch.setColor(0.35f, 0.44f, 0.42f, 0.055f);
        batch.draw(InkUI.circleRegion, W * 0.7f + (float) Math.sin(elapsed * 0.1f) * 24f, H * 0.35f, W * 0.5f, W * 0.5f);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        bg.dispose();
    }
}
