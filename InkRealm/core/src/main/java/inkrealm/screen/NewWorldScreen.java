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
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.save.SaveManager;
import inkrealm.core.save.WorldMeta;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkCards;
import inkrealm.ui.InkCycle;
import inkrealm.ui.InkUI;
import inkrealm.ui.StackHolder;

public class NewWorldScreen extends InkScreen {
    private Texture bg;
    private TextField nameField, seedField;
    private InkCards typeCards, modeCards;
    private InkCycle rtCycle;
    private Label previewTitle, previewBody, previewFeatures, previewSeed;
    private Image accentBar;
    private static final String[] TYPES = {"shanshui", "bamboo", "snow", "islands", "ocean", "desert", "jiangnan"};
    private static final String[] NAMES = {"青绿山水", "墨竹幽林", "寒江雪岭", "云梦群岛", "沧浪大洋", "大漠孤烟", "江南水乡"};
    private static final String[] SUBS = {"重峦 · 古松 · 清溪", "万竿 · 幽径 · 灯影", "素雪 · 寒江 · 墨梅", "云海 · 浮岛 · 飞瀑", "深海 · 群岛 · 潮声", "沙丘 · 绿洲 · 孤亭", "河网 · 桃梅 · 石桥"};
    private static final String[] DESCS = {
            "青绿重峦层叠，古松迎客而立。开阔草甸之间清溪蜿蜒，大陆架外更有浩瀚海盆，是云昭·曦月最经典的开卷之选。",
            "万竿墨竹掩映石径，雾气氤氲，林间纸灯摇曳。适合隐居造园、听风品茗。",
            "千峰留白，寒江素雪，梅骨点点朱砂。每一步都是天然的水墨留白长卷。",
            "云海之上浮岛星罗棋布，飞瀑自岛缘垂落。适合架桥连岛、尽情创造奇观。",
            "无垠沧浪，深海盆地与零星岛屿相连，海底沙洲起伏如浪。适合扬帆航海、跨海造桥与海岛筑城",
            "风过沙丘如波，绿洲低洼处积水成泉。石灯古亭散落沙海，大漠孤烟直，长河落日圆。",
            "河网湖汊纵横，低平草甸上竹林桃梅临水而生。亭台石碑错落，最适合水乡造镇、曲水流觞。"
    };
    private static final String[] FEATURES = {
            "• 高耸青绿山峦与蜿蜒溪谷\n• 古松、墨梅、修竹与四角亭点缀\n• 石灯小径、墨玉碑刻与落英花洲\n• 夜里灯笼点光源照亮亭台与水面",
            "• 成片墨竹、竹节高地与曲径\n• 竹亭、石灯与听泉小筑隐现林间\n• 纸灯笼与荧光苔石灯火摇曳\n• 雾气更浓，体积光穿过竹影",
            "• 素雪覆盖的山脊、雪原与冰湖\n• 覆雪四角亭、雪中石灯与墨玉碑\n• 墨梅疏影与落英雪坡\n• 清冷月色、暖灯倒影与淡青描边",
            "• 悬空岛屿、云海深渊与飞瀑\n• 观海亭、石灯双柱与花洲点缀\n• 沙洲浅滩与青瓷色海面波光\n• 最开阔的远景、云海日出与月夜星辉",
            "• 一望无际的深海与连绵沙洲海底\n• 散落的海岛、山脊与观海亭\n• 浅滩沙滩、海岛松林与墨梅\n• 开阔海平线、日出月升与雨雾海面",
            "• 连绵沙丘、沙脊与砾石岩台\n• 低洼绿洲自动积水成泉\n• 沙海中的石灯古亭与墨玉碑刻\n• 炎热气温、干燥少雨与烈日光影",
            "• 纵横交错的河流湖汊与沙岸\n• 桃梅、墨竹与青松临水成林\n• 水边亭台、石灯与花洲错落\n• 温润气候、烟雨朦胧与水乡月色"
    };
    private static final String[] RANDOM_NAMES = {"听松小筑", "烟雨江南", "寒江独钓", "云起青岚", "墨竹山居", "半山听雨", "一苇渡江", "松间明月"};
    private int nameIdx;

    public NewWorldScreen(InkGame game) {
        super(game);
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        nameIdx = (int) (Math.random() * RANDOM_NAMES.length);
        buildUi();
        refreshPreview();
    }

    private void buildUi() {
        root.setFillParent(true);
        root.top();
        Table header = new Table();
        header.pad(12, 40, 6, 40);
        InkButton back = new InkButton("‹ 返 回", InkButton.PAPER, 20, true, 116, 42, new Runnable() {
            @Override public void run() { game.go(new WorldSelectScreen(game)); }
        });
        header.add(back).width(116).height(42).padRight(20).bottom();
        Table titles = new Table();
        titles.add(InkUI.label("开 启 新 世 界", Assets.t46, InkUI.TEXT)).left();
        titles.row();
        titles.add(InkUI.label("落笔成山，泼墨为河 · 每一步都是新的风景", Assets.b16, InkUI.TEXT_MUTED)).left();
        header.add(titles).left().expandX();
        root.add(header).growX().row();

        Table body = new Table();
        body.padLeft(42).padRight(42).padBottom(22).top();

        // ---------------- form card (left)
        StackHolder form = new StackHolder();
        form.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.90f), 1f);
        Table formT = new Table();
        formT.top().left();
        formT.pad(22, 28, 20, 28);
        formT.add(section("世 界 名 称", "给你的山河取一个雅号")).left().padBottom(6).row();
        nameField = InkUI.textField("例如：听松小筑", 20, 588, 46, false);
        nameField.setText(RANDOM_NAMES[nameIdx]);
        nameField.setMaxLength(20);
        formT.add(nameField).width(588).height(46).left().padBottom(14).row();

        Table seedRow = new Table();
        seedRow.add(section("山 河 种 子", "相同的种子与类型会生成同一片山河")).left().expandX();
        final InkButton randBtn = new InkButton("随 机", InkButton.PAPER, 18, true, 90, 38, null);
        seedRow.add(randBtn).width(90).height(38).right().padTop(8);
        formT.add(seedRow).width(588).padBottom(6).row();
        Table seedInput = new Table();
        seedField = InkUI.textField("留空则随机", 20, 480, 46, false);
        seedField.setMaxLength(18);
        seedField.setText("" + (100000000L + (long) (Math.random() * 899999999L)));
        seedInput.add(seedField).width(480).height(46).padRight(10);
        randBtn.addListener(new InputListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (button == 0) { seedField.setText("" + (100000000L + (long) (Math.random() * 899999999L))); refreshPreview(); return true; }
                return false;
            }
        });
        formT.add(seedInput).width(588).left().padBottom(14).row();

        formT.add(section("世 界 类 型", "七种水墨地貌 · 山海相连 · 无限延伸")).left().padBottom(6).row();
        typeCards = new InkCards(NAMES, SUBS, 0, 588, 106, new InkUI.IntListener() {
            @Override public void changed(int i) { refreshPreview(); }
        });
        formT.add(typeCards).width(588).height(106).left().padBottom(14).row();

        formT.add(section("游 戏 模 式", "创造无拘无束，生存自给自足")).left().padBottom(6).row();
        modeCards = new InkCards(new String[]{"创造模式", "生存模式"}, new String[]{"无限方块 · 自由飞行", "采集资源 · 逐步建造"}, 0, 588, 84, new InkUI.IntListener() {
            @Override public void changed(int i) {}
        });
        formT.add(modeCards).width(588).height(84).left().padBottom(12).row();

        rtCycle = new InkCycle("水墨光追", new String[]{"关闭 · 流畅优先", "标准 · 实时阴影与描边", "极致 · 多次步进与体积光"}, game.settings.rtMode, 588, new InkUI.IntListener() {
            @Override public void changed(int i) {}
        });
        formT.add(rtCycle).width(588).height(46).left();
        form.content(formT);
        body.add(form).width(644).height(566).top().left().padRight(26);

        // ---------------- preview & start (right)
        Table right = new Table();
        right.top();
        StackHolder preview = new StackHolder();
        preview.background(InkUI.patch22, new Color(0.075f, 0.095f, 0.10f, 0.90f), 1f);
        Table pT = new Table();
        pT.top().left();
        pT.pad(22, 26, 20, 26);
        Image st = new Image(InkUI.brushRegion); st.setColor(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 0.9f);
        pT.add(st).width(130).height(10).left().padBottom(6).row();
        previewTitle = InkUI.label("", Assets.t46, InkUI.PAPER_HI);
        pT.add(previewTitle).left().row();
        previewSeed = InkUI.label("", Assets.b16, new Color(0.84f, 0.80f, 0.70f, 0.78f));
        pT.add(previewSeed).left().padTop(2).padBottom(8).row();
        previewBody = InkUI.label("", Assets.b19, new Color(0.92f, 0.90f, 0.84f, 0.95f), true);
        pT.add(previewBody).width(400).left().padBottom(12).row();
        previewFeatures = InkUI.label("", Assets.b16, new Color(0.82f, 0.86f, 0.82f, 0.86f), true);
        pT.add(previewFeatures).width(400).left().padBottom(8).row();
        preview.content(pT);
        right.add(preview).width(460).height(376).top().padBottom(16).row();

        InkButton start = new InkButton("落 笔 · 开 启 山 河", InkButton.PRIMARY, 32, true, 460, 62, new Runnable() {
            @Override public void run() { createWorld(); }
        });
        right.add(start).width(460).height(62).padBottom(10).row();
        InkButton shuffle = new InkButton("换 一 组 灵 感", InkButton.INK, 22, true, 460, 46, new Runnable() {
            @Override public void run() {
                nameIdx = (nameIdx + 1) % RANDOM_NAMES.length;
                nameField.setText(RANDOM_NAMES[nameIdx]);
                seedField.setText("" + (100000000L + (long) (Math.random() * 899999999L)));
                refreshPreview();
            }
        });
        right.add(shuffle).width(460).height(46).padBottom(10).row();
        right.add(InkUI.label("新世界将在云端生成，并支持随时保存与继续。", Assets.b14, new Color(0.92f, 0.90f, 0.84f, 0.66f))).left().padLeft(4);
        body.add(right).width(460).top().left();
        root.add(body).expand().fill().top().row();

        root.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ESCAPE) { game.go(new WorldSelectScreen(game)); return true; }
                return false;
            }
        });
        stage.addActor(root);
    }

    private Table section(String title, String hint) {
        Table t = new Table();
        t.left();
        t.add(InkUI.label(title, Assets.b19, InkUI.TEXT)).left().padRight(10);
        t.add(InkUI.label(hint, Assets.b14, InkUI.TEXT_MUTED)).left().padBottom(1);
        return t;
    }

    private void refreshPreview() {
        int i = Math.max(0, Math.min(TYPES.length - 1, typeCards == null ? 0 : typeCards.selected));
        previewTitle.setText(NAMES[i] + "  ·  " + TYPES[i]);
        String sd = seedField == null ? "" : seedField.getText().trim();
        previewSeed.setText("山河种子  " + (sd.isEmpty() ? "随机" : sd) + "   ·   " + (modeCards != null && modeCards.selected == 1 ? "生存模式" : "创造模式"));
        previewBody.setText(DESCS[i]);
        previewFeatures.setText(FEATURES[i].replace("素 Snow", "素雪"));
        previewBody.setWrap(true);
    }

    private long parseSeed() {
        String s = seedField.getText() == null ? "" : seedField.getText().trim();
        if (s.isEmpty()) return (long) (Math.random() * 900000000L) + 100000000L;
        try { return Long.parseLong(s); } catch (Exception e) {}
        long h = 1125899906842597L;
        for (int i = 0; i < s.length(); i++) h = 31L * h + s.charAt(i);
        return h;
    }

    private void createWorld() {
        String name = nameField.getText() == null ? "" : nameField.getText().trim();
        if (name.isEmpty()) name = RANDOM_NAMES[nameIdx];
        int ti = Math.max(0, Math.min(TYPES.length - 1, typeCards.selected));
        String mode = modeCards != null && modeCards.selected == 1 ? "survival" : "creative";
        long seed = parseSeed();
        WorldMeta meta = SaveManager.create(name, seed, TYPES[ti], mode);
        meta.rtMode = game.settings.rtMode;
        meta.timeOfDay = 0.32f;
        SaveManager.touchMeta(meta);
        if (Assets.audio != null) Assets.audio.sfx("open", 0.9f, 1f);
        game.startSingleWorld(meta);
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
        batch.setColor(1f, 1f, 1f, 0.38f);
        LoginScreen.drawCover(batch, bg, 0, 0, W, H);
        batch.setColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 0.84f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        float t = elapsed;
        batch.setColor(0.35f, 0.44f, 0.42f, 0.055f);
        batch.draw(InkUI.circleRegion, W * 0.66f + (float) Math.sin(t * 0.1f) * 24f, H * 0.45f, W * 0.52f, W * 0.52f);
        batch.setColor(0.35f, 0.44f, 0.42f, 0.05f);
        batch.draw(InkUI.circleRegion, -W * 0.14f, -H * 0.22f, W * 0.5f, W * 0.5f);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        bg.dispose();
    }
}
