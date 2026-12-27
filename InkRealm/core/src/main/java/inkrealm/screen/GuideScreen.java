package inkrealm.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import inkrealm.core.Assets;
import inkrealm.core.InkFiles;
import inkrealm.core.InkGame;
import inkrealm.ui.GuidePanel;
import inkrealm.ui.InkUI;

/** 1.10.14 独立的玩法介绍界面（主菜单与暂停菜单均可进入）。 */
public class GuideScreen extends InkScreen {
    private Texture bg;
    private GuidePanel panel;

    public GuideScreen(InkGame game) {
        super(game);
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        buildUi();
    }

    private void buildUi() {
        root.setFillParent(true);
        root.center();
        panel = new GuidePanel();
        panel.onClose(new Runnable() {
            @Override public void run() { game.go(new MainMenuScreen(game)); }
        });
        Table holder = new Table();
        holder.center();
        holder.add(panel).width(GuidePanel.PW).height(GuidePanel.PH);
        root.add(holder).center();
        root.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ESCAPE) { game.go(new MainMenuScreen(game)); return true; }
                return false;
            }
        });
        stage.addActor(root);
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_title");
        stage.setKeyboardFocus(root);
    }

    @Override protected void drawBackground(float delta) {
        Gdx.gl.glClearColor(0.055f, 0.07f, 0.075f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        batch.setColor(1f, 1f, 1f, 0.26f);
        LoginScreen.drawCover(batch, bg, 0, 0, W, H);
        batch.setColor(0.05f, 0.065f, 0.07f, 0.78f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        batch.setColor(Color.WHITE);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        if (bg != null) bg.dispose();
    }
}
