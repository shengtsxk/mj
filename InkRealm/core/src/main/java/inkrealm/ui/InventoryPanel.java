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
import inkrealm.world.ItemDef;
import java.util.HashSet;

/**
 * 1.10.13 MC-style inventory:
 *  - survival: 27-slot backpack (slots 9..35) + 9-slot hotbar (slots 0..8), click to pick up / place / merge / swap,
 *    click cooked food or armour with an empty hand to use it directly, plus the crafting bench;
 *  - creative: the category-filtered block & item palette.
 * Depleted stacks are always cleared to AIR, so a "0" stack is never drawn.
 */
public class InventoryPanel extends StackHolder {
    public static final float PW = 860f, PH = 610f;
    private static final float SLOT = 48f, GAP = 5f, RECIPE_H = 60f;
    private final boolean creative;
    private final int[] hotbar, counts, durability;
    private final InkUI.IntListener onPick, onCraft;
    private final Runnable onClose;
    private final boolean atTable;
    private final HashSet<Integer> owned = new HashSet<Integer>();
    private final Array<BlockDef> entries = new Array<BlockDef>();
    private final Array<BlockDef> shown = new Array<BlockDef>();
    private final int perPage;
    private int gridPage = 0, recipePage = 0, category = 0;
    private static final String[] CATS = {"全部", "建筑", "自然", "矿物", "工具", "装备", "食物", "电力", "材料", "其他"};
    private Label status;
    private Table content;
    // 1.10.13: the stack currently held on the mouse/finger (MC cursor stack), with its weapon durability.
    private int cursorId = Blocks.AIR, cursorCount = 0, cursorDur = 0;
    private String notice = "";

    public InventoryPanel(boolean creative, int[] hotbar, int[] counts, final InkUI.IntListener onPick, final Runnable onClose) {
        this(creative, hotbar, counts, null, onPick, null, onClose);
    }

    public InventoryPanel(boolean creative, int[] hotbar, int[] counts, final InkUI.IntListener onPick,
                          final InkUI.IntListener onCraft, final Runnable onClose) {
        this(creative, hotbar, counts, null, onPick, onCraft, onClose);
    }

    public InventoryPanel(boolean creative, int[] hotbar, int[] counts, int[] durability,
                          final InkUI.IntListener onPick, final InkUI.IntListener onCraft, final Runnable onClose) {
        this(creative, hotbar, counts, durability, onPick, onCraft, false, onClose);
    }

    public InventoryPanel(boolean creative, int[] hotbar, int[] counts, int[] durability,
                          final InkUI.IntListener onPick, final InkUI.IntListener onCraft, boolean atTable, final Runnable onClose) {
        this.atTable = atTable;
        this.creative = creative;
        this.hotbar = hotbar;
        this.counts = counts;
        this.durability = durability != null ? durability : new int[hotbar == null ? 36 : hotbar.length];
        this.onPick = onPick;
        this.onCraft = onCraft;
        this.onClose = onClose;
        this.perPage = creative ? 45 : 27;
        Crafting.init();
        if (!creative && hotbar != null && counts != null) Crafting.normalize(hotbar, counts, this.durability);
        if (hotbar != null && counts != null) for (int i = 0; i < hotbar.length && i < counts.length; i++) if (counts[i] > 0) owned.add(hotbar[i]);
        for (int i = 0; i < Blocks.count(); i++) {
            BlockDef d = Blocks.all().get(i);
            if (d != null && d.id != Blocks.AIR && !d.hidden) entries.add(d);
        }
        applyFilter();
        background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.97f), 1f);
        setSize(PW, PH);
        content = new Table();
        content.top().left();
        content.pad(14, 24, 10, 24);
        rebuild();
    }

    /** Returns the held cursor stack to the inventory (called on close, ESC, and before crafting). */
    public boolean stashCursor() {
        if (cursorId == Blocks.AIR || cursorCount <= 0) { cursorId = Blocks.AIR; cursorCount = 0; cursorDur = 0; return true; }
        int left = Crafting.give(hotbar, counts, durability, cursorId, cursorCount);
        if (left <= 0) {
            cursorId = Blocks.AIR; cursorCount = 0; cursorDur = 0;
            Crafting.normalize(hotbar, counts, durability);
            return true;
        }
        cursorCount = left;
        return false;
    }

    private static int categoryOf(BlockDef d) {
        String k = d.key == null ? "" : d.key.toLowerCase(java.util.Locale.US);
        ItemDef it = Blocks.item(d.id);
        if (it != null) {
            if (it.type == ItemDef.ARMOR) return 5;
            if (it.type == ItemDef.TOOL_PICK || it.type == ItemDef.TOOL_SWORD
                    || it.type == ItemDef.TOOL_AXE || it.type == ItemDef.TOOL_HOE
                    || it.type == ItemDef.TOOL_SHOVEL || k.contains("coat") || k.contains("umbrella")) return 4;
            if (it.type == ItemDef.FOOD || k.contains("seed") || k.contains("wheat") || k.contains("rice")
                    || k.contains("corn") || k.contains("potato") || k.contains("tea") || k.contains("meat")) return 6;
            if (it.type == ItemDef.CURRENCY || it.type == ItemDef.MATERIAL) return 8;
            return 9;
        }
        if (k.contains("ore") || d.name.contains("矿")) return 3;
        if (k.contains("wire") || k.contains("circuit") || k.contains("chip") || k.contains("switch") || k.contains("gear")
                || k.contains("bulb") || k.contains("battery") || k.contains("solar") || k.contains("wheel") || k.contains("crank")
                || k.contains("piston") || k.contains("emitter") || k.contains("delay") || k.contains("infrared") || k.contains("threshold")
                || k.contains("motor") || k.contains("lamp") || k.contains("toolbox")) return 7;
        if (k.contains("grass") || k.contains("dirt") || k.contains("stone") || k.contains("log") || k.contains("leaves")
                || k.contains("sand") || k.contains("snow") || k.contains("water") || k.contains("bedrock") || k.contains("flower")
                || k.contains("orchid") || k.contains("sunflower") || k.contains("rose") || k.contains("farmland")
                || k.contains("wheat") || k.contains("rice") || k.contains("corn") || k.contains("potato")) return 2;
        if (d.placeable) return 1;
        return 9;
    }

    private void applyFilter() {
        shown.clear();
        for (int i = 0; i < entries.size; i++) {
            BlockDef d = entries.get(i);
            if (category == 0 || categoryOf(d) == category) shown.add(d);
        }
    }

    private boolean contains(int id) { return owned.contains(id); }

    private void rebuild() {
        content.clearChildren();
        int invLen = hotbar == null ? 36 : hotbar.length;
        Table head = new Table();
        head.add(InkUI.label(creative ? "方 块 图 鉴" : "背 包 · 行 囊", Assets.t46, InkUI.TEXT)).left().expandX();
        head.add(new InkButton("关 闭", InkButton.PAPER, 18, true, 92, 38, new Runnable() {
            @Override public void run() {
                if (!stashCursor()) { notice = "行囊已满，手中物品放不下 · 先腾出一格"; rebuild(); return; }
                if (onClose != null) onClose.run();
            }
        })).width(92).height(38).right();
        content.add(head).width(PW - 48f).padBottom(2).row();
        if (creative) rebuildCreative(invLen);
        else rebuildSurvival(invLen);
        String base = creative ? "点 上一页 / 下一页 翻看图鉴 · E 或 Esc 关闭"
                : "点格子拿起/放下 · 同类合并 · 异类交换 · 空手点熟食直接吃/盔甲直接穿 · Esc 关闭（会自动收回手中物品）";
        status = InkUI.label(notice != null && !notice.isEmpty() ? notice : base, Assets.b16, InkUI.VERMILION);
        if (notice != null && !notice.isEmpty()) notice = "";
        content.add(status).width(PW - 48f).left().padTop(4).row();
        super.content(content);
    }

    // ====================================================================== creative palette
    private void rebuildCreative(int invLen) {
        content.add(InkUI.label("创造模式 · 点击任意方块、工具或装备放入当前快捷栏槽位", Assets.b14, InkUI.TEXT_MUTED)).left().padBottom(4).row();
        Table catBar = new Table();
        catBar.left();
        for (int ci = 0; ci < CATS.length; ci++) {
            final int idx = ci;
            InkButton cb = new InkButton(CATS[ci], ci == category ? InkButton.PRIMARY : InkButton.PAPER, 14, true, 68, 26, new Runnable() {
                @Override public void run() { category = idx; gridPage = 0; applyFilter(); rebuild(); }
            });
            catBar.add(cb).width(68).height(26).padRight(3);
        }
        content.add(catBar).width(PW - 48f).left().padBottom(4).row();

        int gridPages = Math.max(1, (shown.size + perPage - 1) / perPage);
        gridPage = Math.max(0, Math.min(gridPages - 1, gridPage));
        Table grid = new Table();
        grid.top().left();
        int start = gridPage * perPage, end = Math.min(shown.size, start + perPage);
        int col = 0;
        float cell = 66f, cellH = 64f;
        for (int i = start; i < end; i++) {
            final BlockDef def = shown.get(i);
            grid.add(new TileActor(def, true, cellH, new Runnable() {
                @Override public void run() {
                    if (onPick != null) onPick.changed(def.id);
                }
            })).width(cell).height(cellH).pad(1);
            col++;
            if (col % 9 == 0) grid.row();
        }
        int remain = perPage - (end - start);
        for (int k = 0; k < remain; k++) {
            grid.add().width(cell).height(cellH).pad(1);
            col++;
            if (col % 9 == 0) grid.row();
        }
        content.add(pageBar(gridPage, gridPages, new InkUI.IntListener() {
            @Override public void changed(int d) { gridPage += d; rebuild(); }
        }, CATS[category] + " · 共 " + shown.size + " 项")).width(PW - 48f).padTop(1).row();
        content.add(grid).width(PW - 48f).height(332).left().row();
    }

    // ====================================================================== survival MC inventory
    private void rebuildSurvival(int invLen) {
        content.add(InkUI.label("生存模式 · 27 格背包 + 9 格快捷栏 · 点击格子拿起/放下，空手点熟食直接吃、点盔甲直接穿", Assets.b14, InkUI.TEXT_MUTED)).left().padBottom(6).row();

        Table body = new Table();
        body.top().left();

        // left: 3 rows backpack (9..35) + 1 row hotbar (0..8)
        Table left = new Table();
        left.top().left();
        left.add(InkUI.label("背 包 · 27 格", Assets.t24, InkUI.TEXT)).left().padBottom(2).row();
        Table bagGrid = new Table();
        bagGrid.top().left();
        int bc = 0;
        for (int idx = 9; idx < Math.min(36, invLen); idx++) {
            bagGrid.add(new SlotActor(idx)).width(SLOT).height(SLOT).pad(1.5f);
            bc++;
            if (bc % 9 == 0) bagGrid.row();
        }
        left.add(bagGrid).left().row();
        left.add(InkUI.label("快 捷 栏 · 数字键 1-9 对应此排（放在这里的物品才会显示在屏幕下方）", Assets.b14, InkUI.TEXT_MUTED)).left().padTop(5).padBottom(2).row();
        Table hbGrid = new Table();
        hbGrid.top().left();
        for (int idx = 0; idx < Math.min(9, invLen); idx++) {
            hbGrid.add(new SlotActor(idx)).width(SLOT).height(SLOT).pad(1.5f);
        }
        left.add(hbGrid).left().row();
        body.add(left).left().top().padRight(16);

        // right: cursor + controls summary
        Table right = new Table();
        right.top().left();
        right.add(new CursorActor()).width(280).height(102).left().padBottom(6).row();
        right.add(InkUI.label("行 囊 说 明", Assets.t24, InkUI.TEXT)).left().padBottom(2).row();
        String[] tips = {
                "· 空手点格子：拿起整组；熟食直接吃、盔甲直接穿",
                "· 手中有物：点空格放下 · 点同类合并 · 点异类交换",
                "· 方块/材料/食物每组 64；武器/工具/盔甲/弓每格 1",
                "· 用尽的格子自动清空，不再显示 0",
                "· 剑与弓命中 -1 耐久，归零损毁并清空该格",
                "· 关闭或合成前，手中物品会自动放回背包"
        };
        for (String t : tips) right.add(InkUI.label(t, Assets.b14, InkUI.TEXT_MUTED)).left().padBottom(1).row();
        body.add(right).width(284).left().top();
        content.add(body).width(PW - 48f).height(260).left().row();

        // crafting bench with 6 recipes per page
        int rp = 6;
        int recipePages = Math.max(1, (Crafting.recipes().size + rp - 1) / rp);
        recipePage = Math.max(0, Math.min(recipePages - 1, recipePage));
        Table rhead = new Table();
        rhead.add(InkUI.label("合 成 台", Assets.t24, InkUI.TEXT)).left().padRight(10);
        rhead.add(InkUI.label((atTable ? "工作台已启用 · " : "") + "已解锁需工作台的玄门配方 · 材料从行囊自动取用", Assets.b14, InkUI.TEXT_MUTED)).left().expandX();
        rhead.add(pager(recipePage, recipePages, new InkUI.IntListener() {
            @Override public void changed(int d) { recipePage += d; rebuild(); }
        })).right();
        content.add(rhead).width(PW - 48f).padTop(2).padBottom(1).row();
        Table rgrid = new Table();
        rgrid.top().left();
        int rs = recipePage * rp, re = Math.min(Crafting.recipes().size, rs + rp);
        int rc = 0;
        for (int i = rs; i < re; i++) {
            final Crafting.Recipe r = Crafting.recipes().get(i);
            rgrid.add(new RecipeActor(r, Crafting.canCraft(r, hotbar, counts, atTable), new Runnable() {
                @Override public void run() {
                    if (cursorId != Blocks.AIR && !stashCursor()) { notice = "行囊已满，先把手中物品放下再合成"; rebuild(); return; }
                    if (!Crafting.canCraft(r, hotbar, counts, atTable)) { notice = (r.needsTable && !atTable) ? "需靠近或打开工作台才能合成「" + r.name + "」" : "材料不足：" + recipeCost(r); rebuild(); return; }
                    if (onCraft != null) onCraft.changed(r.id);
                }
            })).width(262).height(RECIPE_H).pad(2.5f);
            rc++;
            if (rc % 3 == 0) rgrid.row();
        }
        content.add(rgrid).width(PW - 48f).height(132).left().row();
    }

    private static String recipeCost(Crafting.Recipe r) {
        StringBuilder sb = new StringBuilder();
        for (int[] in : r.inputs) {
            BlockDef d = Blocks.def(in[0]);
            if (sb.length() > 0) sb.append(" + ");
            sb.append(d == null ? "?" : d.name).append("×").append(in[1]);
        }
        return sb.toString();
    }

    private void handleSlotClick(int idx) {
        if (hotbar == null || counts == null || idx < 0 || idx >= hotbar.length) return;
        if (idx >= counts.length) return;
        Crafting.normalize(hotbar, counts, durability);
        int sid = hotbar[idx], sc = counts[idx];
        if (cursorId == Blocks.AIR || cursorCount <= 0) {
            if (sid == Blocks.AIR || sc <= 0) { rebuild(); return; }
            ItemDef it = Blocks.item(sid);
            // MC right-click style shortcut: empty hand on food / armour uses it directly.
            if (it != null && it.isArmor()) { if (onPick != null) { onPick.changed(sid); return; } }
            if (it != null && it.type == ItemDef.FOOD) { if (onPick != null) { onPick.changed(sid); return; } }
            cursorId = sid; cursorCount = sc; cursorDur = durability.length > idx ? durability[idx] : 0;
            hotbar[idx] = Blocks.AIR; counts[idx] = 0;
            if (durability.length > idx) durability[idx] = 0;
            notice = "已拿起「" + defName(sid) + "」×" + sc;
            rebuild();
            return;
        }
        // holding a stack
        if (sid == Blocks.AIR || sc <= 0) {
            hotbar[idx] = cursorId; counts[idx] = cursorCount;
            if (durability.length > idx) durability[idx] = cursorDur;
            notice = "已放下「" + defName(cursorId) + "」×" + cursorCount;
            cursorId = Blocks.AIR; cursorCount = 0; cursorDur = 0;
            Crafting.normalize(hotbar, counts, durability);
            rebuild();
            return;
        }
        int max = Crafting.maxStack(cursorId);
        if (sid == cursorId && max > 1 && sc < max) {
            int add = Math.min(cursorCount, max - sc);
            counts[idx] = sc + add; cursorCount -= add;
            notice = "合并「" + defName(sid) + "」×" + add;
            if (cursorCount <= 0) { cursorId = Blocks.AIR; cursorCount = 0; cursorDur = 0; }
            Crafting.normalize(hotbar, counts, durability);
            rebuild();
            return;
        }
        // swap
        int oldDur = durability.length > idx ? durability[idx] : 0;
        hotbar[idx] = cursorId; counts[idx] = cursorCount;
        if (durability.length > idx) durability[idx] = cursorDur;
        cursorId = sid; cursorCount = sc; cursorDur = oldDur;
        notice = "已交换「" + defName(cursorId) + "」与「" + defName(hotbar[idx]) + "」";
        Crafting.normalize(hotbar, counts, durability);
        rebuild();
    }

    private static String defName(int id) {
        BlockDef d = Blocks.def(id);
        ItemDef it = Blocks.item(id);
        if (d != null) return d.name;
        if (it != null) return Blocks.def(it.id) == null ? "物品" : Blocks.def(it.id).name;
        return "未知物品";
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

    /** One MC-style inventory slot: dark bevel frame, item icon, count (only when >1), weapon durability bar. */
    private class SlotActor extends Actor {
        final int index;
        SlotActor(final int index) {
            this.index = index;
            setTouchable(Touchable.enabled);
            addListener(new ClickListener() {
                @Override public void clicked(InputEvent event, float x, float y) {
                    if (Assets.audio != null) Assets.audio.click();
                    handleSlotClick(SlotActor.this.index);
                }
            });
        }
        @Override public void draw(Batch batch, float pa) {
            float x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean selectedRow = index < 9;
            InkUI.fillRound(batch, 2f, x, y, w, h, new Color(0.045f, 0.05f, 0.055f, 0.97f), pa);
            InkUI.fillRound(batch, 2f, x + 1.2f, y + 1.2f, w - 2.4f, h - 2.4f, new Color(0.42f, 0.43f, 0.45f, 0.98f), pa);
            InkUI.fillRound(batch, 1.5f, x + 2.4f, y + 2.4f, w - 4.8f, h - 4.8f, new Color(0.17f, 0.185f, 0.20f, 0.98f), pa);
            InkUI.fillRound(batch, 1.5f, x + 3.3f, y + 3.3f, w - 6.6f, h - 6.6f, selectedRow ? new Color(0.25f, 0.265f, 0.285f, 0.98f) : new Color(0.225f, 0.238f, 0.255f, 0.98f), pa);
            int id = index < hotbar.length ? hotbar[index] : Blocks.AIR;
            int c = index < counts.length ? counts[index] : 0;
            if (id != Blocks.AIR && c > 0) {
                BlockDef def = Blocks.def(id);
                if (def != null) {
                    TextureRegion reg = new TextureRegion(Assets.atlas, (def.topTile % 8) * 16, (def.topTile / 8) * 16, 16, 16);
                    batch.setColor(1f, 1f, 1f, pa);
                    batch.draw(reg, x + w / 2f - 17f, y + h / 2f - 17f, 34f, 34f);
                    batch.setColor(Color.WHITE);
                }
                if (c > 1) InkUI.drawText(batch, Assets.body(14), Integer.toString(c), x + w - 6f, y + 9f, new Color(0.99f, 0.95f, 0.85f, 0.98f), pa, Align.right);
                if (Crafting.isWeapon(id)) {
                    int max = Crafting.maxDurability(id);
                    int dv = index < durability.length ? durability[index] : 0;
                    if (dv <= 0) dv = max;
                    float dr = max <= 0 ? 1f : Math.max(0f, Math.min(1f, dv / (float) max));
                    float bw = w - 14f, bx = x + 7f, by = y + 5f;
                    batch.setColor(0.02f, 0.025f, 0.03f, 0.9f);
                    batch.draw(InkUI.whiteRegion, bx - 1f, by - 1f, bw + 2f, 5f);
                    batch.setColor(dr > 0.5f ? 0.42f : (dr > 0.22f ? 0.92f : 0.90f), dr > 0.5f ? 0.84f : (dr > 0.22f ? 0.72f : 0.28f), dr > 0.5f ? 0.48f : 0.20f, 0.98f);
                    batch.draw(InkUI.whiteRegion, bx, by, Math.max(1f, bw * dr), 3f);
                    batch.setColor(Color.WHITE);
                }
            }
        }
    }

    /** Shows the stack held on the cursor with its name, count and weapon durability. */
    private class CursorActor extends Actor {
        @Override public void draw(Batch batch, float pa) {
            float x = getX(), y = getY(), w = getWidth(), h = getHeight();
            InkUI.fillRound(batch, 10f, x, y, w, h, new Color(0.055f, 0.07f, 0.075f, 0.92f), pa);
            InkUI.fillRound(batch, 8f, x + 2f, y + 2f, w - 4f, h - 4f, new Color(0.11f, 0.13f, 0.145f, 0.94f), pa);
            InkUI.drawText(batch, Assets.body(14), "手 中 物 品", x + 14f, y + h - 22f, new Color(0.92f, 0.86f, 0.72f, 0.9f), pa, Align.left);
            if (cursorId == Blocks.AIR || cursorCount <= 0) {
                InkUI.drawText(batch, Assets.body(15), "空手 · 点击左侧格子拿起物品", x + w / 2f, y + h / 2f - 8f, new Color(0.86f, 0.84f, 0.78f, 0.7f), pa, Align.center);
                return;
            }
            BlockDef def = Blocks.def(cursorId);
            if (def != null) {
                TextureRegion reg = new TextureRegion(Assets.atlas, (def.topTile % 8) * 16, (def.topTile / 8) * 16, 16, 16);
                batch.setColor(1f, 1f, 1f, pa);
                batch.draw(reg, x + 16f, y + 22f, 48f, 48f);
                batch.setColor(Color.WHITE);
            }
            String nm = defName(cursorId);
            InkUI.drawText(batch, Assets.body(16), nm, x + 76f, y + h - 52f, InkUI.TEXT, pa, Align.left);
            String cnt = "×" + cursorCount;
            InkUI.drawText(batch, Assets.body(15), cnt, x + 76f, y + h - 76f, new Color(0.99f, 0.93f, 0.78f, 0.96f), pa, Align.left);
            if (Crafting.isWeapon(cursorId)) {
                int max = Crafting.maxDurability(cursorId);
                int dv = cursorDur > 0 ? cursorDur : max;
                InkUI.drawText(batch, Assets.body(14), "耐久 " + dv + " / " + max, x + 76f, y + 26f, new Color(0.66f, 0.86f, 0.70f, 0.95f), pa, Align.left);
            }
        }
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
            float lift = hover * 2f;
            InkUI.fillRound(batch, 2f, x, y, w, h, new Color(0.055f, 0.06f, 0.065f, 0.96f), pa);
            InkUI.fillRound(batch, 2f, x + 1.2f, y + 1.2f, w - 2.4f, h - 2.4f, new Color(0.40f, 0.41f, 0.43f, 0.98f), pa);
            InkUI.fillRound(batch, 1.5f, x + 2.6f, y + 2.6f, w - 5.2f, h - 5.2f, new Color(0.19f, 0.20f, 0.22f, 0.98f), pa);
            Color inner = hover > 0.02f ? new Color(0.30f, 0.33f, 0.36f, 0.98f) : new Color(0.245f, 0.255f, 0.275f, 0.98f);
            InkUI.fillRound(batch, 1.5f, x + 3.6f, y + 3.6f, w - 7.2f, h - 7.2f, inner, pa);
            float s = 36f;
            if (!allowed) batch.setColor(0.26f, 0.26f, 0.28f, 0.62f * pa); else batch.setColor(1f, 1f, 1f, pa);
            batch.draw(region, x + w / 2f - s / 2f, y + 16f + lift, s, s);
            batch.setColor(Color.WHITE);
            String nm = def.name.length() > 4 ? def.name.substring(0, 4) : def.name;
            InkUI.drawText(batch, Assets.body(11), nm, x + w / 2f, y + 5f, allowed ? new Color(0.94f, 0.94f, 0.92f, 0.96f) : new Color(0.58f, 0.58f, 0.58f, 0.8f), pa, Align.center);
            if (!def.placeable) {
                InkUI.drawText(batch, Assets.body(10), "◆", x + w - 10f, y + h - 22f, new Color(1.0f, 0.82f, 0.40f, 0.85f), pa, Align.center);
            }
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
            batch.draw(region, x + 8, y + h / 2f - 17, 34, 34);
            batch.setColor(Color.WHITE);
            InkUI.drawText(batch, Assets.body(15), r.name, x + 48, y + h - 20, craftable ? InkUI.TEXT : InkUI.TEXT_MUTED, pa, Align.left);
            StringBuilder cost = new StringBuilder();
            for (int[] in : r.inputs) {
                BlockDef d = Blocks.def(in[0]);
                if (cost.length() > 0) cost.append("+");
                cost.append(d == null ? "?" : d.name).append("×").append(in[1]);
            }
            String c = cost.toString();
            if (c.length() > 14) c = c.substring(0, 13) + "…";
            InkUI.drawText(batch, Assets.body(13), c, x + 48, y + 11, craftable ? InkUI.CELADON_D : InkUI.TEXT_MUTED, pa, Align.left);
        }
    }
}
