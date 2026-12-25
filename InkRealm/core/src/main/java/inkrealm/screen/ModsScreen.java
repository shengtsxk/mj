package inkrealm.screen;

import inkrealm.core.InkFiles;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.Array;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.core.mods.ModInfo;
import inkrealm.core.mods.ModLoader;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkToggle;
import inkrealm.ui.InkUI;
import inkrealm.ui.StackHolder;
import java.util.Comparator;

public class ModsScreen extends InkScreen {
    private Texture bg;
    private Table listTable;
    private Label summaryLabel;
    private Array<ModInfo> mods = new Array<ModInfo>();
    private boolean changedPending = false;

    public ModsScreen(InkGame game, boolean fromMenu) {
        super(game);
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        buildUi();
        rescan();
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
        tt.add(InkUI.label("模 组 工 坊", Assets.t46, InkUI.TEXT)).left();
        tt.row();
        summaryLabel = InkUI.label("模组列表", Assets.b16, InkUI.TEXT_MUTED);
        tt.add(summaryLabel).left();
        header.add(tt).left().expandX();
        if (!PlatformHost.get().isMobile()) {
            InkButton imp = new InkButton("导 入 模 组", InkButton.PAPER, 20, true, 140, 42, new Runnable() {
                @Override public void run() { importMod(); }
            });
            header.add(imp).width(140).height(42).padRight(10).bottom();
        }
        InkButton open = new InkButton("打开目录", InkButton.PAPER, 20, true, 120, 42, new Runnable() {
            @Override public void run() { try { PlatformHost.get().openFolder(ModLoader.modsDir()); } catch (Throwable ignored) {} }
        });
        header.add(open).width(120).height(42).padRight(10).bottom();
        InkButton refresh = new InkButton("刷新", InkButton.PRIMARY, 20, true, 96, 42, new Runnable() {
            @Override public void run() { rescan(); }
        });
        header.add(refresh).width(96).height(42).bottom();
        root.add(header).growX().row();

        Table body = new Table();
        body.padLeft(42).padRight(42).padBottom(24).top();

        listTable = new Table();
        listTable.top().left();
        ScrollPane pane = new ScrollPane(listTable);
        ScrollPane.ScrollPaneStyle ss = new ScrollPane.ScrollPaneStyle();
        NinePatchDrawable track = InkUI.patch8.tint(new Color(0.25f, 0.30f, 0.29f, 0.12f));
        NinePatchDrawable knob = InkUI.patch8.tint(new Color(0.25f, 0.34f, 0.31f, 0.55f));
        setSize(track, 8); setSize(knob, 8);
        ss.vScroll = track; ss.vScrollKnob = knob;
        pane.setStyle(ss);
        pane.setScrollingDisabled(true, false);
        pane.setOverscroll(false, false);
        pane.setFadeScrollBars(true);
        pane.setSmoothScrolling(true);
        pane.setScrollbarsOnTop(true);
        pane.setForceScroll(false, true);
        body.add(pane).width(752).height(548).top().left().padRight(26);

        StackHolder guide = new StackHolder();
        guide.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.92f), 1f);
        Table g = new Table();
        g.top().left(); g.pad(22, 26, 20, 26);
        g.add(InkUI.label("模 组 指 南", Assets.t32, InkUI.TEXT)).left().padBottom(8).row();
        g.add(InkUI.label("如何让山河更有个性", Assets.b16, InkUI.TEXT_MUTED)).left().padBottom(10).row();
        String[] tips = {
                "① 每个模组是一个 .jar 文件，放入 mods 目录即可被识别。",
                "② 启用 / 禁用会在 .jar 与 .jar.disabled 之间重命名，重启游戏后生效。",
                "③ 数据模组（方块、自然散布规则）在桌面与 Android 上均可使用。",
                "④ 带 JVM 入口的模组可在桌面执行自定义代码，为世界添加新玩法。",
                "⑤ 联机时世界生成由服务器端启用的模组决定；本地模组决定你的方块外观与额外内容。",
                "⑥ 存档会记录编辑过的方块 ID，卸载模组后相关方块会以空气显示。"
        };
        for (String tip : tips) g.add(InkUI.label(tip, Assets.b16, InkUI.TEXT, true)).width(356).left().padBottom(8).row();
        g.add().height(4).row();
        g.add(InkUI.label("模 组 目 录", Assets.b19, InkUI.CELADON_D)).left().padTop(6).padBottom(4).row();
        Label path = InkUI.label(ModLoader.modsDir().path(), Assets.b14, InkUI.TEXT_MUTED, true);
        g.add(path).width(356).left().row();
        g.add().expandY().row();
        g.add(InkUI.label("已内置两个数据模组：松风雅集、竹月园林。\n启动器的热更新通道还可增量下发新模组与配置。", Assets.b14, InkUI.TEXT_MUTED, true)).width(356).left().padTop(8).row();
        guide.content(g);
        body.add(guide).width(410).height(548).top().left();

        root.add(body).expand().fill().top().row();

        root.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ESCAPE) { game.go(new MainMenuScreen(game)); return true; }
                return false;
            }
        });
        stage.addActor(root);
    }

    private static void setSize(NinePatchDrawable d, float w) {
        d.setMinWidth(w); d.setMinHeight(w);
        d.setLeftWidth(0); d.setRightWidth(0); d.setTopHeight(0); d.setBottomHeight(0);
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_title");
        stage.setKeyboardFocus(root);
    }

    private void rescan() {
        mods.clear();
        FileHandle dir = ModLoader.modsDir();
        ModLoader.ensureDir(dir);
        FileHandle[] fs = dir.list();
        if (fs != null) for (FileHandle f : fs) {
            if (f.isDirectory()) continue;
            String n = f.name();
            if (!n.endsWith(".jar") && !n.endsWith(".jar.disabled")) continue;
            ModInfo info = ModLoader.readInfo(f, n.endsWith(".jar"));
            if (info != null) mods.add(info);
        }
        mods.sort(new Comparator<ModInfo>() {
            @Override public int compare(ModInfo a, ModInfo b) {
                if (a.enabled != b.enabled) return a.enabled ? -1 : 1;
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        rebuild();
    }

    private void rebuild() {
        int en = 0;
        for (ModInfo m : mods) if (m.enabled) en++;
        summaryLabel.setText("共 " + mods.size + " 个模组 · 已启用 " + en + " 个" + (changedPending ? " · 重启游戏后生效" : ""));
        listTable.clearChildren();
        if (mods.size == 0) {
            Table empty = new Table();
            empty.add(InkUI.label("工 坊 尚 空", Assets.t46, InkUI.TEXT_MUTED)).padBottom(8).row();
            empty.add(InkUI.label("点击右上角「导入模组」选择 .jar，或将模组文件\n放入 mods 目录后点击「刷新」。", Assets.b19, InkUI.TEXT_MUTED)).padBottom(4);
            listTable.add(empty).width(730).height(420);
            return;
        }
        for (int i = 0; i < mods.size; i++) {
            final ModInfo m = mods.get(i);
            StackHolder card = new StackHolder();
            card.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, m.enabled ? 0.94f : 0.66f), 1f);
            Table t = new Table();
            t.top().left(); t.pad(14, 18, 12, 16);
            Table head = new Table();
            head.left();
            head.add(InkUI.label(m.name, Assets.b26, m.enabled ? InkUI.TEXT : InkUI.TEXT_MUTED)).left().padRight(10);
            head.add(InkUI.label("v" + m.version, Assets.b16, InkUI.TEXT_MUTED)).left().padRight(10);
            head.add(InkUI.label("by " + m.author, Assets.b14, InkUI.TEXT_MUTED)).left().expandX();
            InkToggle tg = new InkToggle(m.enabled ? "已启用" : "已禁用", m.enabled, 128, new InkUI.BoolListener() {
                @Override public void changed(boolean v) {
                    ModLoader.toggle(m);
                    changedPending = true;
                    if (Assets.audio != null) Assets.audio.sfx("open", 1f, 0.6f);
                    rescan();
                }
            });
            head.add(tg).width(128).height(36).right();
            t.add(head).width(690).row();
            t.add(InkUI.label(m.description == null || m.description.isEmpty() ? "（无描述）" : m.description, Assets.b16, InkUI.TEXT_MUTED, true)).width(690).left().padTop(4).row();
            StringBuilder blocks = new StringBuilder();
            for (String bn : m.blockNames) { if (blocks.length() > 0) blocks.append(" · "); blocks.append(bn); }
            String detail = (blocks.length() > 0 ? "新增方块：" + blocks : "无新增方块") + (m.populateCount > 0 ? "   |   自然分布 " + m.populateCount + " 条" : "")
                    + "   |   " + (m.entry != null && !m.entry.isEmpty() ? "JVM 入口 + 数据模组" : "纯数据模组") + "   |   " + m.fileName;
            t.add(InkUI.label(detail, Assets.b14, InkUI.CELADON_D, true)).width(690).left().padTop(6).row();
            card.content(t);
            listTable.add(card).width(730).height(146).padBottom(12).left().row();
        }
    }

    private void importMod() {
        try {
            FileHandle f = PlatformHost.get().pickModFile();
            if (f != null && f.exists()) {
                ModLoader.importMod(f);
                changedPending = true;
                rescan();
            }
        } catch (Throwable ignored) {}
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
        batch.setColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 0.85f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        batch.setColor(0.35f, 0.44f, 0.42f, 0.055f);
        batch.draw(InkUI.circleRegion, W * 0.7f + (float) Math.sin(elapsed * 0.1f) * 24f, H * 0.4f, W * 0.5f, W * 0.5f);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        bg.dispose();
    }
}
