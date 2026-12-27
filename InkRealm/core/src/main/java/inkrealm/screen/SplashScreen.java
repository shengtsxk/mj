package inkrealm.screen;

import inkrealm.core.InkFiles;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.Session;
import inkrealm.ui.InkUI;
import com.badlogic.gdx.utils.Align;

public class SplashScreen extends InkScreen {
    private final Texture bg, icon;
    private boolean leaving;
    private float t = 0f;

    public SplashScreen(InkGame game) {
        super(game);
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        icon = new Texture(InkFiles.asset("ui/icon.png"));
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_title");
    }

    @Override protected void drawBackground(float delta) {
        t += delta;
        Gdx.gl.glClearColor(0.05f, 0.065f, 0.07f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        batch.setColor(Color.WHITE);
        batch.draw(bg, 0, 0, W, H);
        // dark ink wash overlay
        batch.setColor(0.04f, 0.055f, 0.06f, 0.62f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        float fadeIn = Math.min(1f, t / 0.8f);
        float rise = (1f - fadeIn) * 18f;
        // icon medallion
        float size = Math.min(142f, H * 0.22f);
        float ix = W / 2f - size / 2f, iy = H * 0.60f + rise;
        batch.setColor(0.04f, 0.05f, 0.055f, 0.5f * fadeIn);
        batch.draw(InkUI.circleRegion, ix - 12, iy - 12, size + 24, size + 24);
        batch.setColor(1f, 1f, 1f, fadeIn);
        batch.draw(icon, ix, iy, size, size);
        InkUI.drawText(batch, Assets.t140, "云昭·曦月", W / 2f, H * 0.44f + rise, InkUI.PAPER_HI, fadeIn, Align.center);
        InkUI.drawText(batch, Assets.b22, "一 笔 开 天 地 · 方 寸 见 山 河", W / 2f, H * 0.36f + rise, new Color(0.86f, 0.82f, 0.73f, 1f), fadeIn, Align.center);
        // brush loading bar
        float bw = 300f, bx = W / 2f - bw / 2f, by = H * 0.20f;
        InkUI.fillRound(batch, 4f, bx, by, bw, 6f, new Color(1f, 1f, 1f, 0.16f * fadeIn), 1f);
        float p = Math.min(1f, t / 1.9f);
        batch.setColor(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, fadeIn);
        batch.draw(InkUI.brushRegion, bx - 6, by - 5, (bw + 12) * p, 16f);
        String tip = t < 0.80f ? "研墨中…" : (t < 1.35f ? "铺展宣纸…" : (Session.loggedIn && Session.autoLoginUsed ? "欢迎，" + Session.username + " · 已自动登录" : "唤醒山河…"));
        InkUI.drawText(batch, Assets.b16, tip, W / 2f, by - 28f, new Color(0.82f, 0.80f, 0.74f, 0.85f), fadeIn, Align.center);
        InkUI.drawText(batch, Assets.b14, "云昭·曦月 " + inkrealm.core.PlatformHost.get().getAppVersion() + "  ·  INKREALM", W / 2f, H * 0.095f, new Color(0.80f, 0.78f, 0.72f, 0.55f), fadeIn, Align.center);
        batch.setColor(Color.WHITE);
        batch.end();
        if (t > 2.05f && !leaving) {
            leaving = true;
            if (Session.loggedIn) leaveToScreen(new MainMenuScreen(game));
            else leaveToScreen(new LoginScreen(game));
        }
    }

    @Override public void dispose() {
        super.dispose();
        bg.dispose(); icon.dispose();
    }
}
