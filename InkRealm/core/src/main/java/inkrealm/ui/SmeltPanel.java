package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import inkrealm.core.Assets;
import inkrealm.world.BlockDef;
import inkrealm.world.Blocks;
import inkrealm.world.Crafting;

/** 1.7.0: furnace smelting panel — consumes ore + fuel (coal / carbon / planks) from the hotbar and yields ingots. */
public class SmeltPanel extends StackHolder {
    public static final float PW = 640f, PH = 430f;
    /** {ore, ingot, count} */
    private static final int[][] RECIPES = {
            {Blocks.IRON_ORE, Blocks.IRON_INGOT, 1},
            {Blocks.COPPER_ORE, Blocks.COPPER_INGOT, 1},
            {Blocks.GOLD_ORE, Blocks.GOLD_INGOT, 1},
            {Blocks.SILVER_ORE, Blocks.SILVER_INGOT, 1},
            {Blocks.TUNGSTEN_ORE, Blocks.TUNGSTEN_INGOT, 1},
            {Blocks.CARBON_ORE, Blocks.CARBON, 2}
    };
    private static final int[] FUELS = {Blocks.COAL, Blocks.CARBON, Blocks.PLANKS, Blocks.LOG};

    private final int[] hotbar, counts;
    private final Runnable onClose;
    private Label status;
    private Table content;
    private String note = "把矿石与燃料放入炉膛：每熔炼一次消耗 1 份燃料（煤 / 碳 / 木板 / 原木）";

    public SmeltPanel(int[] hotbar, int[] counts, Runnable onClose) {
        this.hotbar = hotbar; this.counts = counts; this.onClose = onClose;
        background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.98f), 1f);
        setSize(PW, PH);
        content = new Table();
        content.top().left();
        content.pad(18, 28, 14, 28);
        refresh();
    }

    private static String nm(int id) { BlockDef d = Blocks.def(id); return d == null ? "物品" : d.name; }

    private String fuelSummary() {
        StringBuilder sb = new StringBuilder("燃料余量：");
        for (int f : FUELS) sb.append(nm(f)).append(" ×").append(Crafting.countOf(hotbar, counts, f)).append("  ");
        return sb.toString();
    }

    private void refresh() {
        content.clearChildren();
        Table head = new Table();
        head.add(InkUI.label("熔 炉 冶 炼", Assets.t46, InkUI.TEXT)).left().expandX();
        head.add(new InkButton("离 开", InkButton.PAPER, 18, true, 92, 38, new Runnable() {
            @Override public void run() { if (onClose != null) onClose.run(); }
        })).width(92).height(38).right();
        content.add(head).width(584).padBottom(2).row();
        content.add(InkUI.label(note, Assets.b14, InkUI.TEXT_MUTED)).left().padBottom(3).row();
        content.add(InkUI.label(fuelSummary(), Assets.b16, InkUI.VERMILION)).left().padBottom(6).row();

        for (final int[] o : RECIPES) {
            final int ore = o[0], out = o[1], n = o[2];
            Table row = new Table();
            row.add(InkUI.label(nm(ore) + " → " + nm(out) + " ×" + n, Assets.b19, InkUI.TEXT)).width(250).left();
            row.add(InkUI.label("持有 " + nm(ore) + " ×" + Crafting.countOf(hotbar, counts, ore), Assets.b16, InkUI.TEXT_MUTED)).width(170).left();
            row.add(new InkButton("熔 炼", InkButton.PRIMARY, 15, true, 96, 32, new Runnable() {
                @Override public void run() { smelt(ore, out, n); }
            })).width(96).height(32).right();
            content.add(row).width(584).left().padBottom(4).row();
        }

        status = InkUI.label("右键熔炉打开此面板 · Esc 或 离开 关闭", Assets.b16, InkUI.VERMILION);
        content.add(status).width(584).left().padTop(6).row();
        super.content(content);
    }

    private void smelt(int ore, int out, int n) {
        if (Crafting.countOf(hotbar, counts, ore) < 1) {
            note = "行囊中没有「" + nm(ore) + "」· 去矿脉采掘，或用镐开采矿石方块";
            refresh(); return;
        }
        int fuel = -1;
        for (int f : FUELS) if (Crafting.countOf(hotbar, counts, f) >= 1) { fuel = f; break; }
        if (fuel < 0) {
            note = "炉火将熄 · 需要至少 1 份燃料（煤 / 碳 / 木板 / 原木）";
            refresh(); return;
        }
        Crafting.take(hotbar, counts, ore, 1);
        Crafting.take(hotbar, counts, fuel, 1);
        int left = Crafting.give(hotbar, counts, out, n);
        if (left > 0) {
            Crafting.give(hotbar, counts, ore, 1);
            Crafting.give(hotbar, counts, fuel, 1);
            note = "快捷栏已满，无法放入「" + nm(out) + "」";
        } else {
            note = "炉火熊熊 · 以「" + nm(fuel) + "」为薪，炼得「" + nm(out) + "」×" + n;
            if (Assets.audio != null) Assets.audio.sfx("place", 0.72f, 0.6f);
        }
        refresh();
    }
}