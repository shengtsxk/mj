package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import inkrealm.core.Assets;
import inkrealm.world.BlockDef;
import inkrealm.world.Blocks;
import inkrealm.world.Crafting;
import java.util.HashSet;

/**
 * Block & item palette shown with E. Uses page buttons instead of mouse-wheel scrolling so every entry is
 * reachable with the same tap on phones; survival adds the crafting bench with six recipes per page.
 */
public class InventoryPanel extends StackHolder {
    public static final float PW = 800f, PH = 580f;
    private final boolean creative;
    private final int[] hotbar, counts;
    private final InkUI.IntListener onPick, onCraft;
    private final Runnable onClose;
    private final HashSet<Integer> owned = new HashSet<Integer>();
    private final Array<BlockDef> entries = new Array<BlockDef>();
    private final int perPage, recipeRows = 2;
    private int gridPage = 0, recipePage = 0;
    private Label status;
    private Table content;

    public InventoryPanel(boolean creative, int[] hotbar, int[] counts, final InkUI.IntListener onPick, final Runnable onClose) {
        this(creative, hotbar, counts, onPick, null, onClose);
    }

    public InventoryPanel(boolean creative, int[] hotbar, int[] counts, final InkUI.IntListener onPick,
                          final InkUI.IntListener onCraft, final Runnable onClose) {
        this.creative = creative;
        this.hotbar = hotbar;
        this.counts = counts;
        this.onPick = onPick;
        this.onCraft = onCraft;
        this.onClose = onClose;
        this.perPage = creative ? 28 : 21;
        Crafting.init();
        if (hotbar != null && counts != null) for (int i = 0; i < hotbar.length && i < counts.length; i++) if (counts[i] > 0) owned.add(hotbar[i]);
        for (int i = 0; i < Blocks.count(); i++) {
            BlockDef d = Blocks.all().get(i);
            if (d != null && d.id != Blocks.AIR && !d.hidden) entries.add(d);
        }
        background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.97f), 1f);
        setSize(PW, PH);
        content = new Table();
        content.top().left();
        content.pad(16, 26, 12, 26);
        rebuild();
    }

    private boolean contains(int id) { return owned.contains(id); }

    private void rebuild() {
        content.clearChildren();
        Table head = new Table();
        head.add(InkUI.label(creative ? "方 块 图 鉴" : "背 包 与 合 成", Assets.t46, InkUI.TEXT)).left().expandX();
        head.add(new InkButton("关 闭", InkButton.PAPER, 18, true, 92, 38, new Runnable() {
            @Override public void run() { if (onClose != null) onClose.run(); }
        })).width(92).height(38).right();
        content.add(head).width(748).padBottom(2).row();
        content.add(InkUI.label(creative ? "创造模式 · 点击任意方块、工具或装备放入当前快捷栏槽位"
                : "生存模式 · 采矿石得金属锭 · 点击已拥有的盔甲直接穿戴 · 点击下方配方合成", Assets.b14, InkUI.TEXT_MUTED)).left().padBottom(4).row();

        int gridPages = Math.max(1, (entries.size + perPage - 1) / perPage);
        gridPage = Math.max(0, Math.min(gridPages - 1, gridPage));
        Table grid = new Table();
        grid.top().left();
        int start = gridPage * perPage, end = Math.min(entries.size, start + perPage);
        int col = 0;
        for (int i = start; i < end; i++) {
            final BlockDef def = entries.get(i);
            boolean allowed = creative || contains(def.id);
            grid.add(new TileActor(def, allowed, creative ? 82 : 70, new Runnable() {
                @Override public void run() {
                    if (!creative && !contains(def.id)) {
                        if (status != null) status.setText("尚未拥有「" + def.name + "」，请先去采集、狩猎或合成");
                        return;
                    }
                    if (onPick != null) onPick.changed(def.id);
                }
            })).width(100).height(creative ? 82 : 70).pad(3);
            col++;
            if (col % 7 == 0) grid.row();
        }
        for (int k = end - start; k < perPage; k++) {
            grid.add().width(100).height(creative ? 82 : 70).pad(3);
            col++;
            if (col % 7 == 0) grid.row();
        }
        content.add(pageBar(gridPage, gridPages, new InkUI.IntListener() {
            @Override public void changed(int d) { gridPage += d; rebuild(); }
        }, "物品")).width(748).padTop(1).row();
        content.add(grid).width(748).height(creative ? 344 : 228).left().row();

        if (!creative) {
            int rp = 6;
            int recipePages = Math.max(1, (Crafting.recipes().size + rp - 1) / rp);
            recipePage = Math.max(0, Math.min(recipePages - 1, recipePage));
            Table rhead = new Table();
            rhead.add(InkUI.label("合 成 台", Assets.t24, InkUI.TEXT)).left().padRight(10);
            rhead.add(InkUI.label("材料取自快捷栏 · 矿石需用镐开采", Assets.b14, InkUI.TEXT_MUTED)).left().expandX();
            rhead.add(pager(recipePage, recipePages, new InkUI.IntListener() {
                @Override public void changed(int d) { recipePage += d; rebuild(); }
            })).right();
            content.add(rhead).width(748).padTop(2).padBottom(1).row();
            Table rgrid = new Table();
            rgrid.top().left();
            int rs = recipePage * rp, re = Math.min(Crafting.recipes().size, rs + rp);
            int rc = 0;
            for (int i = rs; i < re; i++) {
                final Crafting.Recipe r = Crafting.recipes().get(i);
                rgrid.add(new RecipeActor(r, Crafting.canCraft(r, hotbar, counts), new Runnable() {
                    @Override public void run() {
                        if (onCraft != null) onCraft.changed(r.id);
                        else if (status != null && !Crafting.canCraft(r, hotbar, counts)) status.setText("材料不足：" + r.name);
                    }
                })).width(240).height(66).pad(3);
                rc++;
                if (rc % 3 == 0) rgrid.row();
            }
            content.add(rgrid).width(748).height(144).left().row();
        }

        status = InkUI.label(creative ? "点 上一页 / 下一页 翻看图鉴 · E 或 Esc 关闭" : "生存模式 · 采煤与金属矿 → 合成工具与墨铁装备 → 搭建电路与信号灯", Assets.b16, InkUI.VERMILION);
        content.add(status).width(748).left().padTop(3).row();
        super.content(content);
    }

    private Table pageBar(int page, int pages, final InkUI.IntListener pager, String what) {
        Table bar = new Table();
        bar.add(pager(page, pages, pager)).left().expandX();
        bar.add(InkUI.label(what + " 第 " + (page + 1) + " / " + pages + " 页", Assets.b14, InkUI.TEXT_MUTED)).right();
        return bar;
    }

    private Table pager(final int page, final int pages, final InkUI.IntListener cb) {
        Table t = new Table();
        InkButton prev = new InkButton("‹ 上一页", InkButton.PAPER, 15, page > 0, 84, 30, new Runnable() {
            @Override public void run() { if (page > 0) cb.changed(-1); }
        });
        InkButton next = new InkButton("下一页 ›", InkButton.PAPER, 15, page < pages - 1, 84, 30, new Runnable() {
            @Override public void run() { if (page < pages - 1) cb.changed(1); }
        });
        t.add(prev).width(84).height(30).padRight(5);
        t.add(next).width(84).height(30);
        return t;
    }

    private static class TileActor extends Actor {
        private final BlockDef def;
        private final TextureRegion region;
        private final boolean allowed;
        private final float tileH;
        private final Runnable action;
        private float hover = 0f;
        private boolean hovered = false;
        TileActor(final BlockDef def, boolean allowed, float tileH, final Runnable action) {
            this.def = def; this.allowed = allowed; this.tileH = tileH; this.action = action;
            this.region = new TextureRegion(Assets.atlas, (def.topTile % 8) * 16, (def.topTile / 8) * 16, 16, 16);
            setTouchable(Touchable.enabled);
            addListener(new ClickListener() {
                @Override public void enter(InputEvent e, float x, float y, int p, Actor from) { if (p == -1) hovered = true; }
                @Override public void exit(InputEvent e, float x, float y, int p, Actor to) { if (p == -1) hovered = false; }
                @Override public void clicked(InputEvent e, float x, float y) {
                    if (Assets.audio != null) Assets.audio.click();
                    if (action != null) action.run();
                }
            });
        }
        @Override public void act(float delta) {
            super.act(delta);
            hover += ((hovered ? 1f : 0f) - hover) * Math.min(1f, delta * 14f);
        }
        @Override public void draw(Batch batch, float pa) {
            float x = getX(), y = getY(), w = getWidth(), h = getHeight();
            float lift = hover * 3f;
            Color bg = allowed ? new Color(InkUI.PAPER_HI.r, InkUI.PAPER_HI.g, InkUI.PAPER_HI.b, 0.86f + 0.12f * hover)
                    : new Color(0.82f, 0.80f, 0.74f, 0.5f);
            InkUI.fillRound(batch, 10f, x + 1, y - 2, w, h, new Color(0, 0, 0, 0.12f), pa);
            InkUI.fillRound(batch, 10f, x, y, w, h, bg, pa);
            if (hover > 0.02f) {
                InkUI.fillRound(batch, 10f, x - 1f, y - 1f, w + 2f, h + 2f, new Color(InkUI.CELADON_D.r, InkUI.CELADON_D.g, InkUI.CELADON_D.b, 0.55f * hover), pa);
                InkUI.fillRound(batch, 9f, x, y, w, h, bg, pa);
            }
            float s = tileH < 78 ? 28f : 32f;
            if (!allowed) batch.setColor(0.3f, 0.3f, 0.3f, 0.55f * pa); else batch.setColor(1, 1, 1, pa);
            batch.draw(region, x + w / 2f - s / 2f, y + h - s - (tileH < 78 ? 7f : 8f) + lift, s, s);
            batch.setColor(Color.WHITE);
            String nm = def.name.length() > 6 ? def.name.substring(0, 6) : def.name;
            InkUI.drawText(batch, Assets.body(14), nm, x + w / 2f, y + 11f, allowed ? InkUI.TEXT : InkUI.TEXT_MUTED, pa, Align.center);
        }
    }

    private static class RecipeActor extends Actor {
        private final Crafting.Recipe r;
        private final boolean craftable;
        private final Runnable action;
        private final TextureRegion region;
        private float hover = 0f;
        private boolean hovered = false;
        RecipeActor(final Crafting.Recipe r, boolean craftable, final Runnable action) {
            this.r = r; this.craftable = craftable; this.action = action;
            BlockDef def = Blocks.def(r.out);
            int tile = def == null ? 0 : def.topTile;
            this.region = new TextureRegion(Assets.atlas, (tile % 8) * 16, (tile / 8) * 16, 16, 16);
            setTouchable(Touchable.enabled);
            addListener(new ClickListener() {
                @Override public void enter(InputEvent e, float x, float y, int p, Actor from) { if (p == -1) hovered = true; }
                @Override public void exit(InputEvent e, float x, float y, int p, Actor to) { if (p == -1) hovered = false; }
                @Override public void clicked(InputEvent e, float x, float y) {
                    if (Assets.audio != null) Assets.audio.click();
                    if (action != null) action.run();
                }
            });
        }
        @Override public void act(float delta) {
            super.act(delta);
            hover += ((hovered ? 1f : 0f) - hover) * Math.min(1f, delta * 14f);
        }
        @Override public void draw(Batch batch, float pa) {
            float x = getX(), y = getY(), w = getWidth(), h = getHeight();
            Color bg = craftable ? new Color(InkUI.PAPER_HI.r, InkUI.PAPER_HI.g, InkUI.PAPER_HI.b, 0.9f) : new Color(0.80f, 0.78f, 0.72f, 0.5f);
            InkUI.fillRound(batch, 10f, x, y, w, h, bg, pa);
            if (craftable && hover > 0.02f) {
                InkUI.fillRound(batch, 10f, x - 1f, y - 1f, w + 2f, h + 2f, new Color(InkUI.CELADON_D.r, InkUI.CELADON_D.g, InkUI.CELADON_D.b, 0.55f * hover), pa);
                InkUI.fillRound(batch, 9f, x, y, w, h, bg, pa);
            }
            batch.setColor(craftable ? 1f : 0.45f, craftable ? 1f : 0.45f, craftable ? 1f : 0.45f, pa);
            batch.draw(region, x + 8, y + h / 2f - 18, 36, 36);
            batch.setColor(Color.WHITE);
            InkUI.drawText(batch, Assets.body(16), r.name, x + 52, y + h - 21, craftable ? InkUI.TEXT : InkUI.TEXT_MUTED, pa, Align.left);
            StringBuilder cost = new StringBuilder();
            for (int[] in : r.inputs) {
                BlockDef d = Blocks.def(in[0]);
                if (cost.length() > 0) cost.append("+");
                cost.append(d == null ? "?" : d.name).append("×").append(in[1]);
            }
            String c = cost.toString();
            if (c.length() > 14) c = c.substring(0, 13) + "…";
            InkUI.drawText(batch, Assets.body(14), c, x + 52, y + 13, craftable ? InkUI.CELADON_D : InkUI.TEXT_MUTED, pa, Align.left);
        }
    }
}