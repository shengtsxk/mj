package inkrealm.screen;

import inkrealm.core.InkFiles;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkUI;
import inkrealm.ui.StackHolder;

public class AboutScreen extends InkScreen {
    private Texture bg, icon;

    public AboutScreen(InkGame game) {
        super(game);
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        icon = new Texture(InkFiles.asset("ui/icon.png"));
        buildUi();
    }

    private void buildUi() {
        root.setFillParent(true);
        root.top();
        Table header = new Table();
        header.pad(12, 40, 8, 40);
        InkButton back = new InkButton("‹ 返 回", InkButton.PAPER, 20, true, 116, 42, new Runnable() {
            @Override public void run() { game.go(new MainMenuScreen(game)); }
        });
        header.add(back).width(116).height(42).padRight(20).bottom();
        Table tt = new Table();
        tt.add(InkUI.label("关 于 云昭·曦月", Assets.t46, InkUI.TEXT)).left();
        tt.row();
        tt.add(InkUI.label("水墨体素沙盒 · Java 桌面与 Android 跨端同游", Assets.b16, InkUI.TEXT_MUTED)).left();
        header.add(tt).left().expandX();
        root.add(header).growX().row();

        Table body = new Table();
        body.padLeft(60).padRight(60).padBottom(26).top();

        // left: brand card
        StackHolder brand = new StackHolder();
        brand.background(InkUI.patch28, new Color(0.075f, 0.095f, 0.10f, 0.92f), 1f);
        Table b = new Table();
        b.top().left(); b.pad(28, 32, 26, 32);
        b.add(new Image(icon)).size(112).padBottom(10).left().row();
        b.add(InkUI.label("云昭·曦月", Assets.t64, InkUI.PAPER_HI)).left().row();
        b.add(InkUI.label("I N K R E A L   ·   山 水 方 界", Assets.b19, new Color(0.86f, 0.82f, 0.72f, 0.9f))).left().padTop(-2).padBottom(12).row();
        Image st = new Image(InkUI.brushRegion); st.setColor(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 0.9f);
        b.add(st).width(170).height(10).left().padBottom(12).row();
        b.add(InkUI.label("版本 " + PlatformHost.get().getAppVersion() + "  ·  构建 2026.12", Assets.b16, new Color(0.84f, 0.82f, 0.76f, 0.78f))).left().row();
        b.add(InkUI.label("一笔开天地，方寸见山河。\n一款以水墨丹青为笔、体素方界为纸的沙盒游戏：\n可筑亭台楼阁，可游松竹梅岭，可与好友隔屏听风。", Assets.b19, new Color(0.92f, 0.90f, 0.85f, 0.95f), true)).width(360).left().padTop(14).row();
        brand.content(b);
        body.add(brand).width(420).height(520).top().left().padRight(26);

        // right: features & credits
        StackHolder info = new StackHolder();
        info.background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.93f), 1f);
        Table i = new Table();
        i.top().left(); i.pad(24, 30, 22, 30);
        i.add(InkUI.label("特 性 一 览", Assets.t32, InkUI.TEXT)).left().padBottom(10).row();
        String[] feats = {
                "◆ 1.9.0 灵境大改：地形最高 128 格、地底 300 格基岩、十一群系按气候交错融合",
                "◆ 新树与妖物：桃树 / 柳树 / 樱花树；墨傀 · 白骨妖 · 山魈 · 赤魇夜出",
                "◆ 工具等级：方块需达标镐级才能掉落，低阶只碎不掉；手机轻点放置 / 长按破坏",
                "◆ 真实满月贴图、远景去雾、光追强度上限 200%；床可睡到天明，新增煤炭配方",
                "◆ 自动连服：组网后进入联机大厅自动刷新并直连上次世界（Tailscale 探测）",
                "◆ 水墨光追渲染：屏幕空间光线步进太阳阴影、深度 AO、体积光与水墨描边",
                "◆ 十一群系山河：青绿山水 / 墨竹幽林 / 寒江雪岭 / 云梦群岛 / 沧浪大洋 / 大漠孤烟 / 江南水乡 / 云上高原 / 苍茫山脉 / 阡陌平原 / 栖霞盆地",
                "◆ 跨端同游：桌面 Java 版与 Android 手机版共用同一联机协议与世界",
                "◆ 模组工坊：数据模组跨端可用，JVM 扩展在桌面加载，支持热启禁用",
                "◆ 启动器：账号登录、模组管理、联机大厅、内嵌更新源增量热更新",
                "◆ 联机社交：服务器世界同步、实时聊天、好友列表、语音对讲",
                "◆ 存档系统：自动保存、多存档卷宗、区块增量持久化"
        };
        for (String f : feats) i.add(InkUI.label(f, Assets.b16, InkUI.TEXT, true)).width(520).left().padBottom(7).row();
        i.add().height(4).row();
        i.add(InkUI.label("技 术 与 致 谢", Assets.t32, InkUI.TEXT)).left().padBottom(8).row();
        i.add(InkUI.label("渲染与跨端：libGDX 1.14 · LWJGL3 · OpenGL ES 2.0；字体：Ma Shan Zheng 与 ZCOOL XiaoWei（SIL OFL 1.1）；图标与山水背景：原创生成。", Assets.b16, InkUI.TEXT_MUTED, true)).width(520).left().padBottom(10).row();
        info.content(i);
        body.add(info).width(600).height(520).top().left();

        root.add(body).expand().fill().top().row();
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
        Gdx.gl.glClearColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        batch.setColor(1f, 1f, 1f, 0.34f);
        LoginScreen.drawCover(batch, bg, 0, 0, W, H);
        batch.setColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 0.86f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        bg.dispose(); icon.dispose();
    }
}
