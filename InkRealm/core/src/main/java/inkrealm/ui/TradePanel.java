package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import inkrealm.core.Assets;
import inkrealm.world.BlockDef;
import inkrealm.world.Blocks;
import inkrealm.world.Crafting;

/** 1.6.0: ancient-town trader panel — buy/sell with silver taels, and hire a worker for 25 taels. */
public class TradePanel extends StackHolder {
    public static final float PW = 760f, PH = 660f;
    public static final int HIRE_PRICE = 25;
    public interface HireAction { boolean hire(); }

    private final int[] hotbar, counts;
    private final HireAction onHire;
    private final Runnable onClose;
    private Label silverLabel, status;
    private Table content;
    private String note = "与行商交易 · 银两可在城中赚取，也可用银锭兑换";

    private static final int[][] BUY = {
            {Blocks.TORCH, 4, 3},
            {Blocks.BEAST_MEAT, 2, 4},
            {Blocks.ICE_BLOCK, 2, 5},
            {Blocks.ICED_TEA, 1, 3},
            {Blocks.BAMBOO_UMBRELLA, 1, 12},
            {Blocks.FUR_COAT, 1, 18},
            {Blocks.WHEAT_SEED, 4, 3},
            {Blocks.RICE_SEED, 4, 3},
            {Blocks.CORN_SEED, 4, 4},
            {Blocks.POTATO, 3, 4},
            {Blocks.SADDLE, 1, 32},
            {Blocks.GRAPHITE, 2, 6}
    };
    // NOTE 1.7.0: villagers / traders never sell diamonds or emeralds (high-tier goods stay player-mined only).
    private static final int[][] SELL = {
            {Blocks.COAL, 4, 2},
            {Blocks.BEAST_HIDE, 1, 3},
            {Blocks.COPPER_INGOT, 4, 3},
            {Blocks.IRON_INGOT, 2, 5},
            {Blocks.SILVER_INGOT, 1, 4},
            {Blocks.GOLD_INGOT, 1, 12},
            {Blocks.EMERALD, 1, 20},
            {Blocks.DIAMOND, 1, 35}
    };

    public TradePanel(int[] hotbar, int[] counts, HireAction onHire, Runnable onClose) {
        this.hotbar = hotbar;
        this.counts = counts;
        this.onHire = onHire;
        this.onClose = onClose;
        background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.98f), 1f);
        setSize(PW, PH);
        content = new Table();
        content.top().left();
        content.pad(18, 28, 14, 28);
        refresh();
    }

    private static String nm(int id) { BlockDef d = Blocks.def(id); return d == null ? "物品" : d.name; }

    public void setNote(String s) { if (s != null) note = s; }
    public void setStatus(String s) { if (status != null) status.setText(s); }

    public void refresh() {
        content.clearChildren();
        Table head = new Table();
        head.add(InkUI.label("古 城 集 市", Assets.t46, InkUI.TEXT)).left().expandX();
        head.add(new InkButton("告 辞", InkButton.PAPER, 18, true, 92, 38, new Runnable() {
            @Override public void run() { if (onClose != null) onClose.run(); }
        })).width(92).height(38).right();
        content.add(head).width(704).padBottom(2).row();
        silverLabel = InkUI.label("囊中银两：" + Crafting.countOf(hotbar, counts, Blocks.SILVER) + " 两", Assets.b19, InkUI.VERMILION);
        content.add(silverLabel).left().padBottom(3).row();
        content.add(InkUI.label(note, Assets.b14, InkUI.TEXT_MUTED)).left().padBottom(4).row();

        Table cols = new Table();
        cols.top();
        Table buy = new Table();
        buy.add(InkUI.label("购 入", Assets.t24, InkUI.TEXT)).left().padBottom(4).row();
        for (int[] o : BUY) {
            String nm = nm(o[0]) + " ×" + o[1];
            buy.add(row(nm, o[2] + " 两", "购 买", new Runnable() {
                int id = o[0], cnt = o[1], price = o[2];
                @Override public void run() { buy(id, cnt, price); }
            })).width(330).height(35).padBottom(2).row();
        }
        cols.add(buy).width(340).top().padRight(24);

        Table sell = new Table();
        sell.add(InkUI.label("售 出", Assets.t24, InkUI.TEXT)).left().padBottom(4).row();
        for (int[] o : SELL) {
            final int id = o[0], cnt = o[1], price = o[2];
            String nm = nm(id) + " ×" + cnt;
            sell.add(row(nm, "+" + price + " 两", "出 售", new Runnable() {
                @Override public void run() { sell(id, cnt, price); }
            })).width(330).height(35).padBottom(2).row();
        }
        cols.add(sell).width(340).top();
        content.add(cols).width(704).left().row();

        Table hire = new Table();
        hire.add(InkUI.label("招募工人（" + HIRE_PRICE + " 两）：跟随左右，每约 18 秒携采集所得归来", Assets.b16, InkUI.TEXT)).left().expandX();
        hire.add(new InkButton("招 募", InkButton.PRIMARY, 16, true, 96, 34, new Runnable() {
            @Override public void run() {
                if (Crafting.countOf(hotbar, counts, Blocks.SILVER) < HIRE_PRICE) { note = "银两不足，招募工人需 " + HIRE_PRICE + " 两"; refresh(); return; }
                if (onHire != null && onHire.hire()) { note = "已招募工人 · 他会跟着你，并定时带回矿石与材料"; refresh(); }
                else { note = "招募失败：附近没有合适的落脚处"; refresh(); }
            }
        })).width(96).height(34).right();
        content.add(hire).width(704).padTop(4).padBottom(4).row();

        status = InkUI.label("点击「购买 / 出售」即可交易 · Esc 或 告辞 离开", Assets.b16, InkUI.VERMILION);
        content.add(status).width(704).left().row();
        super.content(content);
    }

    private Table row(String name, String price, String action, final Runnable r) {
        Table t = new Table();
        Label l = InkUI.label(name, Assets.b16, InkUI.TEXT);
        t.add(l).width(136).left().padRight(6);
        t.add(InkUI.label(price, Assets.b16, InkUI.VERMILION)).width(76).left();
        t.add(new InkButton(action, InkButton.PAPER, 14, true, 78, 30, r)).width(78).height(30).right();
        return t;
    }

    private void buy(int id, int cnt, int price) {
        if (Crafting.countOf(hotbar, counts, Blocks.SILVER) < price) {
            note = "银两不足：还需 " + (price - Crafting.countOf(hotbar, counts, Blocks.SILVER)) + " 两（可用银锭合成银两，或出售矿石）";
            refresh(); return;
        }
        Crafting.take(hotbar, counts, Blocks.SILVER, price);
        int left = Crafting.give(hotbar, counts, id, cnt);
        if (left > 0) {
            // not enough room in hotbar: refund silver and report
            Crafting.give(hotbar, counts, Blocks.SILVER, price);
            note = "快捷栏已满，无法放入「" + nm(id) + "」";
        } else {
            note = "购得 " + nm(id) + " ×" + cnt + "，花去 " + price + " 两";
            if (Assets.audio != null) Assets.audio.click();
        }
        refresh();
    }

    private void sell(int id, int cnt, int price) {
        if (Crafting.countOf(hotbar, counts, id) < cnt) {
            note = "库存不足：需要「" + nm(id) + "」×" + cnt;
            refresh(); return;
        }
        Crafting.take(hotbar, counts, id, cnt);
        int left = Crafting.give(hotbar, counts, Blocks.SILVER, price);
        if (left > 0) {
            // refund item if silver can't fit
            Crafting.give(hotbar, counts, id, cnt);
            note = "行囊放不下银两，先腾出一个快捷栏格子";
        } else {
            note = "售出 " + nm(id) + " ×" + cnt + "，得银 " + price + " 两";
            if (Assets.audio != null) Assets.audio.click();
        }
        refresh();
    }
}