package inkrealm.screen;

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
import com.badlogic.gdx.utils.Timer;
import inkrealm.core.Assets;
import inkrealm.core.InkFiles;
import inkrealm.core.InkGame;
import inkrealm.core.Packs;
import inkrealm.core.PlatformHost;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkToggle;
import inkrealm.ui.InkUI;
import inkrealm.ui.StackHolder;

/** 1.10.15 资源包 / 光影包工坊：与模组管理一致的导入、启用、打开目录与刷新体验。 */
public class PacksScreen extends InkScreen {
    private final boolean fromSettings;
    private Texture bg;
    private Table listTable;
    private Label summaryLabel;
    private int tab = 0; // 0 资源包, 1 光影包
    private String notice = "";
    private boolean pollingPack = false;

    public PacksScreen(InkGame game, boolean fromSettings) {
        super(game);
        this.fromSettings = fromSettings;
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        buildUi();
        rescan();
    }

    private boolean shader() { return tab == 1; }

    private void goBack() {
        if (fromSettings) game.go(new SettingsScreen(game));
        else game.go(new MainMenuScreen(game));
    }

    private void buildUi() {
        root.setFillParent(true);
        root.top();
        Table header = new Table();
        header.pad(12, 40, 8, 40);
        InkButton back = new InkButton("‹ 返 回", InkButton.PAPER, 20, true, 116, 42, new Runnable() {
            @Override public void run() { goBack(); }
        });
        header.add(back).width(116).height(42).padRight(16).bottom();

        Table tt = new Table();
        tt.add(InkUI.label(shader() ? "光 影 工 坊" : "资 源 工 坊", Assets.t46, InkUI.TEXT)).left();
        tt.row();
        summaryLabel = InkUI.label("资源包与光影包", Assets.b16, InkUI.TEXT_MUTED);
        tt.add(summaryLabel).left();
        header.add(tt).left().expandX();

        InkButton tabRp = new InkButton("资 源 包", tab == 0 ? InkButton.CELADON : InkButton.PAPER, 19, true, 104, 40, new Runnable() {
            @Override public void run() { if (tab != 0) { tab = 0; notice = ""; Gdx.app.postRunnable(new Runnable() { @Override public void run() { rebuildUi(); } }); } }
        });
        InkButton tabSp = new InkButton("光 影 包", tab == 1 ? InkButton.CELADON : InkButton.PAPER, 19, true, 104, 40, new Runnable() {
            @Override public void run() { if (tab != 1) { tab = 1; notice = ""; Gdx.app.postRunnable(new Runnable() { @Override public void run() { rebuildUi(); } }); } }
        });
        header.add(tabRp).width(104).height(40).padRight(8).bottom();
        header.add(tabSp).width(104).height(40).padRight(12).bottom();

        InkButton imp = new InkButton(shader() ? "导入光影包" : "导入资源包", InkButton.CELADON, 19, true, 138, 42, new Runnable() {
            @Override public void run() { pickImport(); }
        });
        header.add(imp).width(138).height(42).padRight(8).bottom();
        InkButton open = new InkButton("打开目录", InkButton.PAPER, 19, true, 108, 42, new Runnable() {
            @Override public void run() {
                try {
                    FileHandle r = Packs.root();
                    if (r != null) PlatformHost.get().openFolder(r.child(shader() ? "shaderpacks" : "resourcepacks"));
                } catch (Throwable ignored) {}
            }
        });
        header.add(open).width(108).height(42).padRight(8).bottom();
        InkButton refresh = new InkButton("刷新", InkButton.PRIMARY, 19, true, 82, 42, new Runnable() {
            @Override public void run() { notice = ""; rescan(); }
        });
        header.add(refresh).width(82).height(42).bottom();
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
        pane.setForceScroll(false, false);
        body.add(pane).width(752).height(548).top().left().padRight(26);

        StackHolder guide = new StackHolder();
        guide.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.92f), 1f);
        Table g = new Table();
        g.top().left(); g.pad(22, 26, 20, 26);
        g.add(InkUI.label(shader() ? "光 影 指 南" : "资 源 指 南", Assets.t32, InkUI.TEXT)).left().padBottom(8).row();
        g.add(InkUI.label(shader() ? "让山河换一种光色" : "给世界换一套新衣", Assets.b16, InkUI.TEXT_MUTED)).left().padBottom(10).row();
        String[] tips = shader() ? new String[]{
                "① 光影包支持 .zip 压缩包或单个 pack.json，点击右上角「导入光影包」选择文件即可。",
                "② pack.json 可写 name、description 与调色参数：saturation（饱和度 0~2）、contrast（对比度 0~2）、brightness（亮度 0~2）、warmth（暖色 -1~1）、vignette（暗角 0~1）。",
                "③ 压缩包内可以直接放 pack.json，也可以再套一层文件夹（如 水墨柔光/pack.json），导入时自动识别。",
                "④ 点右侧开关「使用中」立即生效，无需重启；也可以先放入文件夹后点击「打开目录」与「刷新」。",
                "⑤ 光影包与资源包可同时启用，调色与贴图叠加生效。"
        } : new String[]{
                "① 资源包支持 .zip 压缩包或单个 pack.json，点击右上角「导入资源包」选择文件即可。",
                "② 贴图目录 textures/：放入 atlas.png 可整张替换图集（128×512，8列×32行，每格16×16）；或放入 0.png、2.png、3.png 等单格贴图覆盖对应方块。",
                "③ pack.json 可写 name、description 以及 saturation / contrast / brightness / warmth / vignette 调色参数。",
                "④ 点右侧开关「使用中」立即生效，无需重启；也可以先放入文件夹后点击「打开目录」与「刷新」。",
                "⑤ 支持多套资源包并存，随时切换回「原版」；与光影包同时启用时叠加生效。"
        };
        for (String tip : tips) g.add(InkUI.label(tip, Assets.b16, InkUI.TEXT, true)).width(356).left().padBottom(8).row();
        g.add().height(4).row();
        g.add(InkUI.label(shader() ? "光 影 包 目 录" : "资 源 包 目 录", Assets.b19, InkUI.CELADON_D)).left().padTop(6).padBottom(4).row();
        String p = "";
        try {
            FileHandle r = Packs.root();
            if (r != null) p = r.child(shader() ? "shaderpacks" : "resourcepacks").path();
        } catch (Throwable ignored) {}
        g.add(InkUI.label(p, Assets.b14, InkUI.TEXT_MUTED, true)).width(356).left().row();
        g.add().expandY().row();
        g.add(InkUI.label("已内置示例：资源包「青翠草木」，光影包「水墨柔光」「冷月清辉」。", Assets.b14, InkUI.TEXT_MUTED, true)).width(356).left().padTop(8).row();
        guide.content(g);
        body.add(guide).width(410).height(548).top().left();

        root.add(body).expand().fill().top().row();
        root.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ESCAPE) { goBack(); return true; }
                return false;
            }
        });
        stage.addActor(root);
    }

    private void rebuildUi() {
        stage.clear();
        root = new Table();
        root.setFillParent(true);
        buildUi();
        rescan();
        stage.setKeyboardFocus(root);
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
        String[] list = Packs.list(shader());
        String active = shader() ? game.settings.shaderPack : game.settings.resourcePack;
        int count = Math.max(0, list.length - 1);
        summaryLabel.setText((shader() ? "光影包" : "资源包") + " · 共 " + count + " 个自定义包 · 当前："
                + (active == null || active.isEmpty() ? "原版" : Packs.displayName(active, shader()))
                + (notice == null || notice.isEmpty() ? "" : "  ·  " + notice));
        listTable.clearChildren();
        for (int i = 0; i < list.length; i++) {
            final String folder = list[i];
            boolean isActive = folder.isEmpty() ? (active == null || active.isEmpty()) : folder.equals(active);
            StackHolder card = new StackHolder();
            card.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, isActive ? 0.95f : 0.78f), 1f);
            Table t = new Table();
            t.top().left(); t.pad(14, 18, 12, 16);
            Table head = new Table();
            head.left();
            head.add(InkUI.label(Packs.displayName(folder, shader()), Assets.b26, isActive ? InkUI.TEXT : InkUI.TEXT_MUTED)).left().padRight(10);
            if (isActive) head.add(InkUI.label("当前使用", Assets.b16, InkUI.CELADON_D)).left().padRight(10);
            head.add().expandX();
            InkToggle tg = new InkToggle(isActive ? "使用中" : "未启用", isActive, 128, new InkUI.BoolListener() {
                @Override public void changed(boolean v) {
                    if (shader()) game.settings.shaderPack = v ? folder : "";
                    else game.settings.resourcePack = v ? folder : "";
                    game.settings.normalize();
                    game.settings.save();
                    Assets.applyPacks(game.settings);
                    notice = v ? "已启用 " + Packs.displayName(folder, shader()) : "已切换为原版";
                    Gdx.app.postRunnable(new Runnable() { @Override public void run() { rescan(); } });
                }
            });
            head.add(tg).width(128).height(36).right();
            t.add(head).width(690).row();
            t.add(InkUI.label(Packs.description(folder, shader()), Assets.b16, InkUI.TEXT_MUTED, true)).width(690).left().padTop(4).row();
            t.add(InkUI.label(Packs.summary(folder, shader()), Assets.b14, InkUI.CELADON_D, true)).width(690).left().padTop(6).row();
            card.content(t);
            listTable.add(card).width(730).height(126).padBottom(12).left().row();
        }
    }

    private void pickImport() {
        final boolean wantShader = shader();
        if (pollingPack) return;
        try {
            FileHandle f = PlatformHost.get().pickPackFile();
            if (f != null) { doImport(f, wantShader); return; }
            if (PlatformHost.get().isMobile()) {
                pollingPack = true;
                notice = "请选择 .zip 压缩包或 pack.json…";
                rescan();
                Timer.schedule(new Timer.Task() {
                    int n = 0;
                    @Override public void run() {
                        FileHandle got = null;
                        try { got = PlatformHost.get().takePickedPackFile(); } catch (Throwable ignored) {}
                        if (got != null) {
                            cancel(); pollingPack = false;
                            doImport(got, wantShader);
                        } else if (PlatformHost.get().isPackPickerFinished() || ++n > 500) {
                            cancel(); pollingPack = false; notice = "未选择文件"; rescan();
                        }
                    }
                }, 0.25f, 0.25f);
            } else {
                notice = "已取消导入";
                rescan();
            }
        } catch (Throwable t) {
            pollingPack = false;
            notice = "打开文件选择器失败";
            rescan();
        }
    }

    private void doImport(FileHandle f, boolean wantShader) {
        String folder = Packs.importPack(f, wantShader);
        if (folder != null) {
            if (wantShader) game.settings.shaderPack = folder;
            else game.settings.resourcePack = folder;
            game.settings.normalize();
            game.settings.save();
            Assets.applyPacks(game.settings);
            notice = "已导入并启用：" + Packs.displayName(folder, wantShader);
            if (notice.length() > 34) notice = "已导入并启用：" + folder;
        } else {
            notice = "导入失败：" + (Packs.lastImportError == null || Packs.lastImportError.isEmpty() ? "文件格式不支持" : Packs.lastImportError);
        }
        Gdx.app.postRunnable(new Runnable() { @Override public void run() { rescan(); } });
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
        if (bg != null) bg.dispose();
    }
}
