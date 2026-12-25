package inkrealm.screen;

import inkrealm.core.InkFiles;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.save.SaveManager;
import inkrealm.core.save.WorldMeta;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkUI;
import inkrealm.ui.StackHolder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class WorldSelectScreen extends InkScreen {
    private Texture bg;
    private Table listTable, detailInner;
    private Array<WorldMeta> saves = new Array<WorldMeta>();
    private int selectedIndex = -1;
    private boolean deleteArmed = false;
    private WorldMeta deleteArmedMeta;
    private Label countLabel;

    public WorldSelectScreen(InkGame game) {
        super(game);
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        buildUi();
        reload();
    }

    private void buildUi() {
        root.setFillParent(true);
        root.top();

        Table header = new Table();
        header.pad(28, 40, 18, 40);
        InkButton back = new InkButton("‹ 返 回", InkButton.PAPER, 20, true, 116, 44, new Runnable() {
            @Override public void run() { game.go(new MainMenuScreen(game)); }
        });
        header.add(back).width(116).height(44).padRight(22).bottom();
        Table titles = new Table();
        titles.add(InkUI.label("山 河 卷 宗", Assets.t64, InkUI.TEXT)).left();
        titles.row();
        countLabel = InkUI.label("你的存档 · 选中一卷继续旅程", Assets.b16, InkUI.TEXT_MUTED);
        titles.add(countLabel).left().padTop(-2);
        header.add(titles).left().expandX();
        InkButton newBtn = new InkButton("＋ 开启新世界", InkButton.PRIMARY, 24, true, 204, 50, new Runnable() {
            @Override public void run() { game.go(new NewWorldScreen(game)); }
        });
        header.add(newBtn).width(204).height(50).right().bottom();
        root.add(header).growX().row();

        Image rule = new Image(InkUI.whiteRegion); rule.setColor(InkUI.TEXT.r, InkUI.TEXT.g, InkUI.TEXT.b, 0.12f);
        root.add(rule).growX().height(1).padLeft(40).padRight(40).padBottom(16).row();

        Table body = new Table();
        body.padLeft(44).padRight(44).padBottom(30);

        listTable = new Table();
        listTable.top().left();
        ScrollPane pane = new ScrollPane(listTable);
        ScrollPane.ScrollPaneStyle ss = new ScrollPane.ScrollPaneStyle();
        NinePatchDrawable track = InkUI.patch8.tint(new Color(0.25f, 0.30f, 0.29f, 0.12f));
        NinePatchDrawable knob = InkUI.patch8.tint(new Color(0.25f, 0.34f, 0.31f, 0.55f));
        tracksize(track, 8); tracksize(knob, 8);
        ss.vScroll = track; ss.vScrollKnob = knob;
        pane.setStyle(ss);
        pane.setScrollingDisabled(true, false);
        pane.setOverscroll(false, false);
        pane.setFadeScrollBars(true);
        pane.setSmoothScrolling(true);
        pane.setScrollbarsOnTop(true);
        pane.setForceScroll(false, true);
        body.add(pane).width(620).height(540).top().left().padRight(30);

        StackHolder detail = new StackHolder();
        detail.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.86f), 1f);
        detailInner = new Table();
        detailInner.top().left();
        detailInner.pad(30, 34, 28, 34);
        detail.content(detailInner);
        body.add(detail).width(530).height(540).top().left().expandX().fillX();

        root.add(body).expand().fill().top().row();

        root.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ESCAPE) { game.go(new MainMenuScreen(game)); return true; }
                return false;
            }
        });
        stage.addActor(root);
    }

    private static void tracksize(NinePatchDrawable d, float w) {
        d.setMinWidth(w); d.setMinHeight(w);
        d.setLeftWidth(0); d.setRightWidth(0); d.setTopHeight(0); d.setBottomHeight(0);
    }

    private void reload() {
        saves = SaveManager.list();
        if (selectedIndex >= saves.size) selectedIndex = saves.size - 1;
        if (selectedIndex < 0 && saves.size > 0) selectedIndex = 0;
        deleteArmed = false; deleteArmedMeta = null;
        countLabel.setText(saves.size == 0 ? "尚无卷宗 · 开启你的第一幅水墨山河" : "共 " + saves.size + " 卷存档 · 选中一卷继续旅程");
        listTable.clearChildren();
        if (saves.size == 0) {
            Table empty = new Table();
            empty.add(InkUI.label("卷 宗 空 空", Assets.t46, InkUI.TEXT_MUTED)).padBottom(10).row();
            empty.add(InkUI.label("山河静候落笔。点击右上角「开启新世界」，\n选一幅地貌，便能执笔作画。", Assets.b19, InkUI.TEXT_MUTED)).padBottom(18).row();
            empty.add(new InkButton("开 启 新 世 界", InkButton.PRIMARY, 26, true, 240, 54, new Runnable() {
                @Override public void run() { game.go(new NewWorldScreen(game)); }
            })).width(240).height(54);
            listTable.add(empty).width(600).height(420);
        } else {
            for (int i = 0; i < saves.size; i++) {
                final int idx = i;
                StackHolder card = buildCard(saves.get(i), i == selectedIndex);
                card.addListener(new ClickListener() {
                    @Override public void clicked(InputEvent event, float x, float y) {
                        if (idx != selectedIndex) {
                            selectedIndex = idx;
                            deleteArmed = false;
                            if (Assets.audio != null) Assets.audio.click();
                            reload();
                        }
                    }
                });
                listTable.add(card).width(592).height(106).padBottom(14).left().row();
            }
        }
        buildDetail();
    }

    private StackHolder buildCard(final WorldMeta m, boolean sel) {
        StackHolder holder = new StackHolder();
        final Color base = sel ? new Color(1f, 0.985f, 0.955f, 0.97f) : new Color(1f, 0.985f, 0.955f, 0.62f);
        holder.background(InkUI.patch22, base, 1f);
        Table t = new Table();
        t.pad(0, 0, 0, 16);
        Image bar = new Image(InkUI.patch8);
        bar.setColor(InkUI.VERMILION.r, InkUI.VERMILION.g, InkUI.VERMILION.b, sel ? 1f : 0f);
        t.add(bar).width(7).growY().padRight(16);
        Table info = new Table();
        info.left();
        Table r1 = new Table();
        r1.add(InkUI.label(trunc(m.name, 14), Assets.b26, sel ? InkUI.TEXT : InkUI.INK_SOFT)).left();
        r1.add().expandX().minWidth(10);
        r1.add(InkUI.label(m.modeName(), Assets.b16, "survival".equals(m.mode) ? InkUI.VERMILION : InkUI.CELADON_D)).right();
        info.add(r1).growX().row();
        info.add(InkUI.label(m.typeName() + "  ·  种子 " + m.seed + "  ·  " + fmt(m.lastPlayed, "MM-dd HH:mm"), Assets.b16, InkUI.TEXT_MUTED)).left().padTop(4).row();
        String rtName = m.rtMode == 2 ? "光追·极致" : (m.rtMode == 1 ? "光追·标准" : "光追·关闭");
        info.add(InkUI.label("光追 " + rtName + "  ·  游玩 " + duration(m.playtimeSeconds), Assets.b14, new Color(0.44f, 0.47f, 0.45f, 1f))).left().padTop(4).row();
        t.add(info).growX().height(94).top().padTop(8);
        holder.content(t);
        holder.setTouchable(Touchable.enabled);
        holder.addListener(new InputListener() {
            @Override public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1 && holder.getColor().a == 1f) holder.setColor(1f, 1f, 1f, 1f);
            }
        });
        return holder;
    }

    private void buildDetail() {
        detailInner.clearChildren();
        detailInner.top().left();
        if (saves.size == 0 || selectedIndex < 0) {
            detailInner.add(InkUI.label("尚 无 卷 宗", Assets.t46, InkUI.TEXT)).left().padBottom(10).row();
            detailInner.add(InkUI.label("每一幅山河，都始于一次落笔。\n选择世界类型、种子与模式，\n即可生成属于你的方寸天地。", Assets.b19, InkUI.TEXT_MUTED)).left().padBottom(20).row();
            return;
        }
        final WorldMeta m = saves.get(selectedIndex);
        detailInner.add(InkUI.label(trunc(m.name, 14), Assets.t46, InkUI.TEXT)).left().row();
        detailInner.add(InkUI.label(describe(m.worldType), Assets.b16, InkUI.TEXT_MUTED, true)).width(455).left().padTop(4).padBottom(14).row();
        Image stroke = new Image(InkUI.brushRegion);
        stroke.setColor(InkUI.CELADON_D.r, InkUI.CELADON_D.g, InkUI.CELADON_D.b, 0.8f);
        detailInner.add(stroke).width(170).height(10).left().padBottom(12).row();

        Table rows = new Table();
        addRow(rows, "世界类型", m.typeName());
        addRow(rows, "游戏模式", m.modeName());
        addRow(rows, "山河种子", String.valueOf(m.seed));
        addRow(rows, "水墨光追", m.rtMode == 2 ? "极致（多次步进 + 体积光）" : (m.rtMode == 1 ? "标准（实时阴影与描边）" : "关闭"));
        addRow(rows, "落笔时间", fmt(m.created, "yyyy-MM-dd HH:mm"));
        addRow(rows, "上次游玩", fmt(m.lastPlayed, "yyyy-MM-dd HH:mm"));
        addRow(rows, "累计时光", duration(m.playtimeSeconds));
        detailInner.add(rows).width(455).left().row();
        detailInner.add().expandY().row();

        Table actions = new Table();
        InkButton enter = new InkButton("进 入 世 界", InkButton.PRIMARY, 28, true, 286, 58, new Runnable() {
            @Override public void run() { game.startSingleWorld(m); }
        });
        final InkButton del = new InkButton(deleteArmed && deleteArmedMeta == m ? "再点一次确认" : "删除存档", InkButton.DANGER, 20, true, 158, 50, null);
        del.addListener(new InputListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (button == 0) {
                    if (deleteArmed && deleteArmedMeta == m) {
                        SaveManager.delete(m);
                        if (Assets.audio != null) Assets.audio.sfx("open", 0.8f, 0.7f);
                        selectedIndex = -1; deleteArmed = false; deleteArmedMeta = null;
                        reload();
                    } else {
                        deleteArmed = true; deleteArmedMeta = m;
                        buildDetail();
                    }
                    return true;
                }
                return false;
            }
        });
        actions.add(enter).width(286).height(58).padRight(12);
        actions.add(del).width(158).height(50);
        detailInner.add(actions).left().row();
        detailInner.add(InkUI.label("提示：进入世界后会自动保存进度；存档可在暂停菜单中手动保存。", Assets.b14, InkUI.TEXT_MUTED)).left().padTop(10).row();
    }

    private void addRow(Table t, String k, String v) {
        t.add(InkUI.label(k, Assets.b16, InkUI.TEXT_MUTED)).width(110).left().padBottom(8);
        t.add(InkUI.label(v, Assets.b19, InkUI.TEXT)).left().padBottom(8).row();
    }

    private static String describe(String type) {
        if ("bamboo".equals(type)) return "万竿墨竹掩映幽径，竹亭石灯隐现，雾气氤氲，灯影摇曳。适合隐居造园。";
        if ("snow".equals(type)) return "寒江素雪，千峰留白，覆雪亭台与墨梅朱砂相映。一幅天然的水墨留白卷。";
        if ("islands".equals(type)) return "云海之上浮岛星罗，观海亭与花洲错落，适合搭桥连岛、创造奇观。";
        if ("ocean".equals(type)) return "无垠沧浪，深海盆地与零星岛屿相连，海面下沙洲起伏，适合航海探索与跨海造桥。";
        if ("desert".equals(type)) return "风过沙丘如波，绿洲低洼处积水成泉，石灯古亭散落沙海，适合商道远征与绿洲筑城。";
        if ("jiangnan".equals(type)) return "河网湖汊纵横，低平草甸与竹林桃梅临水而生，亭台石碑错落，适合水乡造镇、曲水流觞。";
        return "青绿重峦，古松迎客，四角亭、石碑与花洲点缀草甸清溪。最经典的开卷之选。";
    }

    private static String fmt(long ms, String pat) {
        if (ms <= 0) return "—";
        return new SimpleDateFormat(pat, Locale.CHINA).format(new Date(ms));
    }

    private static String duration(long sec) {
        if (sec < 60) return "不足 1 分钟";
        long min = sec / 60;
        if (min < 60) return min + " 分钟";
        return (min / 60) + " 小时 " + (min % 60) + " 分";
    }

    private static String trunc(String s, int max) {
        if (s == null) return "无题";
        return s.length() <= max ? s : s.substring(0, max) + "…";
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
        batch.setColor(1f, 1f, 1f, 0.42f);
        LoginScreen.drawCover(batch, bg, 0, 0, W, H);
        batch.setColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 0.80f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        // soft drifting ink blots
        float t = elapsed;
        batch.setColor(0.35f, 0.44f, 0.42f, 0.06f);
        batch.draw(InkUI.circleRegion, W * 0.72f + (float) Math.sin(t * 0.1f) * 30f, H * 0.55f, W * 0.5f, W * 0.5f);
        batch.setColor(0.35f, 0.44f, 0.42f, 0.05f);
        batch.draw(InkUI.circleRegion, -W * 0.12f, -H * 0.2f, W * 0.5f, W * 0.5f);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        bg.dispose();
    }
}
