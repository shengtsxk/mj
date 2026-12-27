package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import inkrealm.core.Assets;
import inkrealm.world.BlockDef;
import inkrealm.world.Blocks;
import inkrealm.world.Crafting;
import inkrealm.world.ItemDef;
import java.util.HashMap;
import java.util.Map;

/**
 * 1.10.14 玩法介绍：独立入口、分页指引，以及覆盖全部物品/方块的「山河图鉴」。
 * 图鉴自动遍历 Blocks 注册表（含 mod 物品），为每一个条目生成类型、数值、描述、配方与用途。
 */
public class GuidePanel extends StackHolder {
    public static final float PW = 1040f, PH = 660f;
    private static final int ITEMS_PER_PAGE = 6;
    private static final String[] TABS = {"山河指引", "生存战斗", "地府天庭", "全物品图鉴"};
    private static final Array<BlockDef> INDEX = new Array<BlockDef>();
    private static final Map<Integer, String> KEY_DESCS = new HashMap<Integer, String>();
    private static boolean indexed = false;

    private int tab = 0, itemPage = 0;
    private Table root;

    public GuidePanel() {
        ensureIndex();
        background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.975f), 1f);
        setSize(PW, PH);
        root = new Table();
        root.top();
        root.pad(16, 24, 14, 24);
        content(root);
        rebuild();
    }

    private static void ensureIndex() {
        if (indexed) return;
        indexed = true;
        Crafting.init();
        for (int i = 0; i < Blocks.count(); i++) {
            BlockDef d = Blocks.all().get(i);
            if (d == null || d.id == Blocks.AIR || d.hidden) continue;
            INDEX.add(d);
        }
        KEY_DESCS.put(Blocks.CRAFTING_TABLE, "四方木案，匠作之始。右键打开工作台，可解锁阴符、仙符、青鸾羽翼、烟花火箭、阎罗剑、诛仙剑等玄门配方。");
        KEY_DESCS.put(Blocks.OBSIDIAN, "玄曜石：水遇岩浆凝结而成的漆黑晶岩。硬度极高、需钻石镐采集，用来砌筑幽冥门与南天门的 4×3 门框。");
        KEY_DESCS.put(Blocks.NETHER_BRICK, "幽冥地府的赤黑砖石，构成阎罗殿、黄泉桥与浮屠的平台。");
        KEY_DESCS.put(Blocks.SOUL_SAND, "地府熔岩海边的魂砂，踩上去微微下陷，泛着幽蓝磷光。");
        KEY_DESCS.put(Blocks.HELL_FIRE, "地府不灭的地狱火，亮度极高，靠近会被灼伤，慎入。");
        KEY_DESCS.put(Blocks.HEAVEN_BRICK, "天阶玉砖：天庭宫殿与金桥的铺地玉砖，映着金霞。");
        KEY_DESCS.put(Blocks.HEAVEN_STONE, "云纹玉：浮空仙岛的岩体，温润生光。");
        KEY_DESCS.put(Blocks.HEAVEN_PILLAR, "盘龙金柱：天宫廊柱，柱顶嵌祥云灯。");
        KEY_DESCS.put(Blocks.CLOUD_BLOCK, "祥云块：轻软发光的云团，可作灯饰与浮空装饰。");
        KEY_DESCS.put(Blocks.NETHER_CATALYST, "阴符（幽冥引魂幡）：在工作台旁以玄曜石、魂晶、碳制成。对人间搭好的 6×5 玄曜石外框（内部净空 4 宽×3 高）右键即可点燃幽冥门。");
        KEY_DESCS.put(Blocks.HEAVEN_CATALYST, "仙符（南天接引令）：在工作台旁以玄曜石、仙魄、金锭制成。对同一规格门框右键即可点燃南天门。");
        KEY_DESCS.put(Blocks.WINGS, "青鸾羽翼：装备在快捷栏/行囊中持有即可按 F（手机飞行键）御风飞行；生存飞行持续消耗体力，落地或收起后自动结束。");
        KEY_DESCS.put(Blocks.FIREWORK, "烟花火箭：飞行中右键借用烟花推力向上冲刺并沿视线前冲，落地时也能把你带上半空。");
        KEY_DESCS.put(Blocks.WATER_BUCKET, "水桶：右键在指定位置倾泻一格水；水与岩浆相邻会立即凝成玄曜石并腾起白雾。可反复舀取？本作中为一次性道具。");
        KEY_DESCS.put(Blocks.LAVA_BUCKET, "岩浆桶：右键放置一格熔岩，流动的熔岩会灼烧玩家；与水相邻时同样凝成玄曜石。");
        KEY_DESCS.put(Blocks.SOUL_ORB, "魂晶：鬼、黑白无常、牛头马面掉落的幽蓝结晶，用于制作阴符、青鸾羽翼、阎罗剑。");
        KEY_DESCS.put(Blocks.IMMORTAL_ESSENCE, "仙魄：天兵、天将、仙人掉落的金色灵魄，用于制作仙符、羽翼、烟花与诛仙剑。");
        KEY_DESCS.put(Blocks.YAMA_SEAL, "阎罗令：击败地府大首领阎罗王所得令牌，阎罗剑的核心材料。");
        KEY_DESCS.put(Blocks.JADE_EDICT, "玉帝法旨：击败天庭大首领玉皇大帝所得的赤金法旨，象征天界权柄。");
        KEY_DESCS.put(Blocks.NINE_TURN_PILL, "九转金丹：太上老君掉落，属于熟食。食用后饱食大幅回复并可缓慢回血。");
        KEY_DESCS.put(Blocks.HUNYUAN_ORB, "混元珠：击败大首领元始天尊所得，蕴含开天辟地的混元之气，可铸诛仙剑。");
        KEY_DESCS.put(Blocks.ZHU_XIAN_SWORD, "诛仙剑：品阶最高的神剑，伤害 24，耐久 3000，挥动时墨痕横扫前方扇形内的全部敌人（无目标上限）。");
        KEY_DESCS.put(Blocks.YAMA_SWORD, "阎罗剑：地府至宝，伤害 19，耐久 2200，横扫范围极广。");
        KEY_DESCS.put(Blocks.BOW, "猎弓：右键蓄力（手机点按拉满）射出箭矢，命中造成 8.5~14 点伤害，消耗行囊中的箭；蓄满会损耗弓的耐久。");
        KEY_DESCS.put(Blocks.ARROW, "箭矢：猎弓的弹药，每次射击消耗 1 支。");
        KEY_DESCS.put(Blocks.CAMPFIRE, "篝火：周围 4 格提供暖意，可驱散寒冷与风雪，夜间照明。");
        KEY_DESCS.put(Blocks.BED, "床：3 松木板 + 3 白羊毛合成（比旧版省去兽皮）。夜晚或雷雨天右键可一觉睡到天明，把重生点设在床边并恢复 25 点生命；死亡后会在床边醒来（单机）。床为立体模型，四腿木框、床垫、枕头与折叠被子俱全。");
        KEY_DESCS.put(Blocks.RAW_FISH, "生鱼：鲤鱼、鲫鱼、锦鲤被击败后掉落的食材，可少量回血；2 生鱼 + 1 煤炭可烤成「烤鱼 ×2」，也可用熔炉烹饪。");
        KEY_DESCS.put(Blocks.COOKED_FISH, "烤鱼：熟食，食用后恢复饱食度并可缓慢回血；由 2 生鱼 + 1 煤炭合成。");
        KEY_DESCS.put(Blocks.FURNACE, "熔炉：右键打开冶炼面板，把矿石炼成金属锭，也可烹饪熟食。");
        KEY_DESCS.put(Blocks.TORCH, "火把：最早的立体光源，照亮洞窟并带来微弱暖意。");
        KEY_DESCS.put(Blocks.LANTERN, "纸灯笼：立体悬灯，暖光盈盈，水面上映出摇曳灯影。");
        KEY_DESCS.put(Blocks.COAL, "煤炭：燃料与合成材料，可由煤矿石获得，也用于阴符、烟花等配方。");
        KEY_DESCS.put(Blocks.IRON_INGOT, "铁锭：铁矿石在熔炉中冶炼而成，用于工具、装备与烟花火箭。");
        KEY_DESCS.put(Blocks.GOLD_INGOT, "金锭：金矿石熔炼而成，用于仙符、诛仙剑与华美建筑。");
        KEY_DESCS.put(Blocks.DIAMOND, "钻石：地底深处稀有的蓝白宝石，用于打造高阶工具、护甲与神剑基胚。");
        KEY_DESCS.put(Blocks.BEAST_HIDE, "兽皮：狩猎动物所得，可制作兽皮大衣、青鸾羽翼。");
        KEY_DESCS.put(Blocks.INK_CRYSTAL, "墨晶：墨晶矿石的结晶，承载云昭·曦月灵韵，是许多法宝的材料。");
    }

    public void open(int t) {
        tab = Math.max(0, Math.min(TABS.length - 1, t));
        if (tab != 3) itemPage = 0;
        rebuild();
    }

    private void rebuild() {
        root.clearChildren();
        Table header = new Table();
        header.add(InkUI.label("山 河 秘 卷 · 玩 法 介 绍", Assets.t32, InkUI.TEXT)).left().padRight(18);
        for (int i = 0; i < TABS.length; i++) {
            final int ti = i;
            InkButton b = new InkButton(TABS[i], i == tab ? InkButton.PRIMARY : InkButton.PAPER, 17, false, 128, 38, new Runnable() {
                @Override public void run() { open(ti); }
            });
            header.add(b).width(128).height(38).padRight(6);
        }
        header.add().expandX();
        header.add(new InkButton("关 闭", InkButton.INK, 18, false, 92, 38, new Runnable() {
            @Override public void run() { if (onClose != null) onClose.run(); }
        })).width(92).height(38).right();
        root.add(header).growX().padBottom(8).row();
        if (tab == 0) root.add(textScroll(GUIDE_BASICS)).width(PW - 48f).height(PH - 92f).row();
        else if (tab == 1) root.add(textScroll(GUIDE_SURVIVAL)).width(PW - 48f).height(PH - 92f).row();
        else if (tab == 2) root.add(textScroll(GUIDE_REALMS)).width(PW - 48f).height(PH - 92f).row();
        else root.add(buildItemPage()).width(PW - 48f).height(PH - 92f).row();
    }

    private Runnable onClose;
    public GuidePanel onClose(Runnable r) { onClose = r; return this; }

    private ScrollPane textScroll(String[] paragraphs) {
        Table t = new Table();
        t.top().left();
        for (int i = 0; i < paragraphs.length; i++) {
            String line = paragraphs[i];
            boolean head = line.startsWith("【");
            Label l = InkUI.label(line, head ? Assets.t24 : Assets.body(17), head ? InkUI.VERMILION : InkUI.TEXT, true);
            t.add(l).width(PW - 96f).left().padBottom(head ? 4 : 9).row();
        }
        ScrollPane sp = new ScrollPane(t);
        ScrollPane.ScrollPaneStyle ss = new ScrollPane.ScrollPaneStyle();
        ss.vScroll = InkUI.patch8.tint(new Color(0.25f, 0.30f, 0.29f, 0.12f));
        ss.vScrollKnob = InkUI.patch8.tint(new Color(0.25f, 0.34f, 0.31f, 0.55f));
        sp.setStyle(ss);
        sp.setScrollingDisabled(true, false);
        sp.setOverscroll(false, false);
        sp.setFadeScrollBars(false);
        sp.setSmoothScrolling(true);
        sp.setScrollbarsOnTop(true);
        sp.setForceScroll(false, true);
        return sp;
    }

    private Table buildItemPage() {
        Table page = new Table();
        page.top().left();
        int pages = Math.max(1, (INDEX.size + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE);
        itemPage = Math.max(0, Math.min(pages - 1, itemPage));
        Table grid = new Table();
        grid.top().left();
        int start = itemPage * ITEMS_PER_PAGE, end = Math.min(INDEX.size, start + ITEMS_PER_PAGE);
        for (int i = start; i < end; i++) {
            BlockDef d = INDEX.get(i);
            Table card = new Table();
            card.top().left();
            card.pad(7, 10, 7, 10);
            card.setBackground(InkUI.patch16.tint(new Color(0.93f, 0.90f, 0.83f, 0.62f)));
            card.add(InkUI.label(d.name, Assets.t24, InkUI.TEXT)).left().padRight(8);
            card.add(InkUI.label(typeOf(d), Assets.b14, InkUI.VERMILION)).left().expandX().row();
            card.add(InkUI.label(statsOf(d), Assets.b14, InkUI.TEXT_MUTED, true)).colspan(3).width(470).left().padTop(1).row();
            card.add(InkUI.label(descOf(d), Assets.b14, InkUI.TEXT, true)).colspan(3).width(470).left().padTop(1).row();
            String rec = recipeOf(d.id);
            if (!rec.isEmpty()) card.add(InkUI.label(rec, Assets.b14, InkUI.CELADON_D, true)).colspan(3).width(470).left().padTop(1).row();
            grid.add(card).width(488).height(154).pad(3);
            if ((i - start) % 2 == 1) grid.row();
        }
        if ((end - start) % 2 == 1) grid.add().width(488).height(154);
        page.add(grid).height(492).left().row();
        Table foot = new Table();
        foot.add(new InkButton("◀ 上 页", InkButton.PAPER, 17, false, 112, 36, new Runnable() {
            @Override public void run() { itemPage = Math.max(0, itemPage - 1); rebuild(); }
        })).width(112).height(36).padRight(10);
        foot.add(InkUI.label("图鉴 " + (itemPage + 1) + " / " + pages + " · 共收录 " + INDEX.size + " 种方块与物品（逐个介绍）", Assets.b16, InkUI.TEXT_MUTED)).padRight(10);
        foot.add(new InkButton("下 页 ▶", InkButton.PAPER, 17, false, 112, 36, new Runnable() {
            @Override public void run() { itemPage = Math.min(pages - 1, itemPage + 1); rebuild(); }
        })).width(112).height(36);
        page.add(foot).padTop(6).row();
        return page;
    }

    private static String typeOf(BlockDef d) {
        ItemDef it = Blocks.item(d.id);
        if (it != null) {
            switch (it.type) {
                case ItemDef.TOOL_PICK: return "镐 · 采掘工具";
                case ItemDef.TOOL_SWORD: return "剑 · 武器";
                case ItemDef.TOOL_AXE: return "斧 · 伐木工具";
                case ItemDef.TOOL_HOE: return "锄 · 农耕工具";
                case ItemDef.TOOL_SHOVEL: return "铲 · 土方工具";
                case ItemDef.SHIELD: return "盾 · 防具";
                case ItemDef.ARMOR: return "护甲";
                case ItemDef.FOOD: return Crafting.isCookedFood(it.id) ? "熟食" : "食材";
                case ItemDef.CURRENCY: return "货币";
                default: return "物品 · 材料";
            }
        }
        if (d.liquid) return "液体方块";
        if (d.luminance >= 0.5f) return "建筑 · 光源方块";
        if (!d.breakable) return "特殊方块";
        return d.placeable ? "建筑 · 自然方块" : "方块";
    }

    private static String statsOf(BlockDef d) {
        ItemDef it = Blocks.item(d.id);
        StringBuilder sb = new StringBuilder();
        if (it != null) {
            if (it.isTool()) {
                sb.append("品阶 ").append(it.tier + 1).append(" · 伤害 ").append(fmt(it.damage)).append(" · 速度 ").append(fmt(it.speed));
                int dur = Crafting.maxDurability(d.id);
                if (dur > 0) sb.append(" · 耐久 ").append(dur);
            } else if (it.isArmor()) {
                sb.append("护甲 +").append(it.armorPoints).append(it.armorSlot == 0 ? " · 头盔" : (it.armorSlot == 1 ? " · 胸甲" : (it.armorSlot == 2 ? " · 护腿" : " · 靴子")));
            } else if (it.type == ItemDef.SHIELD) {
                sb.append("持于行囊即生效 · 护甲 +").append(it.armorPoints);
            } else if (it.type == ItemDef.FOOD) {
                sb.append("食用回复生命 ").append(fmt(it.foodHeal));
                if (Crafting.isCookedFood(it.id)) sb.append(" · 熟食补饱食 +").append(Crafting.hungerValue(it.id));
                else sb.append(" · 生食不补饱食");
            } else if (it.type == ItemDef.CURRENCY) {
                sb.append("可在古城/行商交易 · 银锭可合成银两");
            } else {
                sb.append("材料 · 可堆叠 64");
            }
            return sb.toString();
        }
        if (d.liquid) return "液体 · 可流动 · 不可挖掘";
        sb.append("方块 · 硬度 ").append(fmt(d.hardness));
        if (d.luminance > 0f) sb.append(" · 亮度 ").append(Math.round(d.luminance * 100)).append("%");
        if (!d.breakable) sb.append(" · 不可破坏");
        else {
            int tool = Blocks.harvestTool(d.id);
            sb.append(" · 采集：").append(tool == Blocks.HARVEST_PICK ? ("镐（" + tierName(Blocks.harvestTier(d.id)) + "级及以上）") : "徒手/任意工具");
        }
        return sb.toString();
    }

    private static String tierName(int t) {
        String[] names = {"木", "石", "墨铁", "黄金", "白银", "钻石", "绿宝石", "钨金", "玄铁", "星陨", "神金", "仙晶", "混元"};
        return t >= 0 && t < names.length ? names[t] : String.valueOf(t);
    }
    private static String fmt(float v) { return String.format(java.util.Locale.US, v == Math.round(v) ? "%.0f" : "%.1f", v); }

    private static String descOf(BlockDef d) {
        String k = KEY_DESCS.get(d.id);
        if (k != null) return k;
        ItemDef it = Blocks.item(d.id);
        if (it != null) {
            if (it.isTool()) return "《云昭·曦月》" + typeOf(d) + "，可在工作台/行囊合成台制作（按材料配方解锁），右键或左键使用。";
            if (it.isArmor()) return "护甲部件，空手点击行囊中的它即可穿戴，提供额外护甲并减免所受伤害。";
            if (it.type == ItemDef.FOOD) return Crafting.isCookedFood(it.id) ? "熟食，空手点击食用：补满饱食度并靠饱食缓慢回血。" : "生食材，可放入熔炉/篝火烹饪成熟食，或直接少量回复生命。";
            return "《云昭·曦月》中的材料物品，可通过采集、怪物掉落、冶炼或合成获得。";
        }
        if (d.liquid) return "流动的液体方块，可用桶倾倒；水与岩浆相遇会凝为玄曜石。";
        if (d.luminance > 0f) return d.name + "：会发光的方块，可在黑暗中提供照明并参与建筑装饰。";
        if (d.key != null && (d.key.contains("ore") || d.name.contains("矿"))) return d.name + "：生成于地下矿脉，用镐挖掘；金属矿需在熔炉中冶炼成锭。";
        if (d.key != null && (d.key.contains("log") || d.key.contains("leaves") || d.key.contains("blossom") || d.key.contains("bamboo"))) return d.name + "：树木/竹类自然方块，可作木材、装饰与燃料。";
        if (d.placeable) return d.name + "：可放置于世界的方块，用于建造家园、城池或机关。";
        return d.name + "：《云昭·曦月》收录的方块/物品。";
    }

    private static String recipeOf(int id) {
        StringBuilder made = new StringBuilder(), used = new StringBuilder();
        for (int i = 0; i < Crafting.recipes().size; i++) {
            Crafting.Recipe r = Crafting.recipes().get(i);
            if (r.out == id) {
                if (made.length() > 0) made.append("；");
                made.append(r.name).append(r.needsTable ? "（需工作台）" : "").append("：");
                for (int j = 0; j < r.inputs.length; j++) {
                    BlockDef in = Blocks.def(r.inputs[j][0]);
                    if (j > 0) made.append("+");
                    made.append(in == null ? "?" : in.name).append("×").append(r.inputs[j][1]);
                }
            }
            for (int[] in : r.inputs) {
                if (in[0] == id) {
                    if (used.length() > 0) used.append("、");
                    used.append(r.name);
                    break;
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        if (made.length() > 0) sb.append("合成：").append(made);
        if (used.length() > 0) { if (sb.length() > 0) sb.append(" ｜ "); sb.append("用于：").append(used); }
        return sb.toString();
    }

    private static final String[] GUIDE_BASICS = {
            "【第一步 · 选世界】",
            "主菜单可选田园、雪原、竹林、沙漠等世界风貌；进入后双击 W（手机推满摇杆）疾跑。开局建议先撸树 → 合成工作台 → 石镐 → 熔炉，再下矿寻找煤炭、铁与墨晶。",
            "【电脑操作】",
            "WASD 行走 · 空格跳跃（飞行时上升）· Shift 潜行/飞行下降 · Ctrl 或 R 疾跑 · F3 调试 · L 光照强度 · F5 切换第一/第三人称。左键长按挖掘/攻击（持剑横扫扇面内全部目标）；右键放置方块或与工作台/熔炉/床/告示牌/闸刀等交互；滚轮或 1~9 切换快捷栏，E 打开行囊，O 好友，Enter/T 聊天，V 语音。",
            "【手机操作（专属优化）】",
            "左下摇杆行走，推满自动疾跑；右侧滑动转视角。手指点在哪里就选中哪里：轻点方块面放置，长按方块按硬度与工具速度逐级挖掘，轻点/长按生物进行攻击（与电脑同一套伤害、横扫、耐久），不需要先对准准星。右上按钮可打开背包、聊天、社交、飞行与暂停。",
            "【背包与合成】",
            "E 打开 27 格背包 + 9 格快捷栏。空手点格子拿起整组；手中有物时点空格放下、点同类合并、点异类交换；熟食/护甲空手点击即可直接食用或穿戴；右键（手机再点一下）可拆分一半。物品用完自动清空格子，不显示 0。",
            "【工作台】",
            "工作台是玄门配方的钥匙：先把工作台放在地上，右键打开它（或站在工作台 5 格内按 E），合成台会标注「工作台已启用」，可制作阴符、仙符、青鸾羽翼、烟花火箭、阎罗剑、诛仙剑；普通配方随时可做。",
            "【世界与昼夜】",
            "【区块规格】每个区块横向固定 16×16 格（1 区块 = 256 格平面），纵向为整列 428 层（地表最高 128 格 + 地底约 300 格基岩）；视野距离、预加载圈数、存档与联机同步全部按 16×16 区块计算，与《我的世界》Java 版一致。",
            "每日循环、每月 15 满月，正月即无月；每年 7 月 15 中元血月，当夜刷怪概率与频率 ×3。四季轮转、雨雪风雷皆为环境变化：躲进山洞或屋檐下，雨雪、寒风与屏幕滤镜会从你身上消失，而不是永远挂屏。",
            "【水体与声音】",
            "湖面采用参考图风格：镜面天空反射、多层动态波纹、菲涅尔、夕阳金色波光与灯笼倒影；靠近湖泊河流会淡入可循环的流水环境音，进入水中会有水花声。",
            "【包与扩展】",
            "设置里可切换自定义光影包/资源包与画质；所有扩展包只改本地表现，退出时自动还原。"
    };

    private static final String[] GUIDE_SURVIVAL = {
            "【生命 · 饱食 · 体力】",
            "生命 100；饱食 0~20，由熟食补充（生食只少量回血，不补饱食）；饱食 ≥16 时每 0.5 秒缓慢回血并轻耗饱食；归零后每 4 秒扣 1 血。体力 0~100：疾跑、起跳、攻击、挖掘消耗体力，耗尽后需停下歇息；饱食越高恢复越快。",
            "【温度 · 严寒 · 酷暑】",
            "高海拔与雪原会降温，过低进入「严寒」，每 3 秒扣 1 血；靠近篝火、灯笼、火把、钨丝灯，穿兽皮大衣或躲进屋内可回暖。酷暑则靠近冰块、水域或撑竹骨伞、喝冰镇凉茶降温。地府与天庭无温度伤害。",
            "【武器与耐久】",
            "工具分木、石、墨铁、黄金、白银、钻石、绿宝石、钨金等品阶，伤害/速度/耐久逐级提升；剑有独立攻击冷却与横扫——挥剑时前方扇形内所有敌对目标都会受到 68% 溅射伤害，不设命中上限。弓可蓄力射箭。攻击、蓄射会消耗武器 1 点耐久，归零损毁并清空该格。",
            "【挖掘规则】",
            "按《我的世界》式公式：挖掘时间 = 方块硬度 × 工具适配系数 ÷ 工具速度；矿石与硬岩需要足够等级的镐才掉落，否则敲碎无掉落。长按/按住左键持续挖掘，进度随工具速度累积。",
            "【夜行妖物】",
            "夜间与地下深处生成墨傀、白骨妖、山魈、赤魇等妖物；狼群会呼朋引伴，动物受惊会逃窜；狗会跟随主人，古城村民夜晚回家躲避危险，还能繁衍并招募工人。",
            "【水 · 岩浆 · 玄曜石】",
            "用木桶+冰块合成水桶、木桶+碳+墨晶合成岩浆桶；右键倒出对应液体。当水流与岩浆方块相邻时，岩浆立刻凝成玄曜石（并冒蒸汽）。这是搭建跨位面传送门的唯一材料来源。",
            "【陆生与水生 · 鱼类】",
            "陆地生物只在干燥的草地、泥土与沙滩上刷新，不会刷进水里，也不会主动走进湖泊河流；鲤鱼、鲫鱼、锦鲤只在 2 格以上深的水体中独立刷新（水生物种单独计数、单独上限 12 条，不占陆地生物名额）。鱼只能在水中三轴游动，被冲上岸会扑腾并在约 2.4 秒后窒息死亡，掉落「生鱼」；生鱼可烤成烤鱼（熟食）补充饱食度。陆地与水域的刷新互不越界。",
            "【溺水机制】",
            "头部完全没入水中会开始消耗氧气：满氧气 100，约 10 秒耗尽；氧气耗尽后每秒扣 2 点生命，并出现蓝色溺水警示与红晕。浮出水面（哪怕只是把头露出水面）会快速回气；创造模式与无敌模式不会溺水。水中会在屏幕中央显示氧气条与剩余秒数。",
            "【掉落物实体与拾取提示】",
            "挖掘方块、收获作物、击败生物时，战利品不再凭空塞进行囊，而是以旋转的立体小方块掉在原地（有弹跳、重力与水面漂浮）。靠近 3.4 格会被自动吸附，0.95 格内收入行囊；背包满时多余数量留在地上。屏幕左上依次显示「拾取「物品」×n」提示（保留约 3.6 秒），准星上方也会提示最近掉落物的名称、数量与距离。",
            "【农业 · 冶炼 · 电路】",
            "锄头开垦泥土为耕地，邻水 4 格内自动湿润；播下小麦/稻谷/玉米/马铃薯种子，长成后收获并留种。熔炉把矿石炼成锭、把生肉烤成熟食。电路系统含铜导线、闸刀、信号灯、压力板、太阳能板、水轮、手摇发电机、蓄电池、活塞、感应器、发射器、延迟器、红外线与信号强度检测器。",
            "【月相与血月】",
            "初一新月无月，随日期盈亏直到十五满月；每年 7 月 15 血月挂空，妖物躁动：刷怪上限、生成速度与敌对概率翻 3 倍。满月与血月也会影响水面与夜空的月色。"
    };

    private static final String[] GUIDE_REALMS = {
            "【搭建幽冥门（4 宽 × 3 高）】",
            "① 先用镐采集玄曜石（水+岩浆凝结，或从地府带出）；② 在地面砌一个 6×5 的玄曜石外框，内部净空留出 4 格宽 × 3 格高（宽比高 4:3）；③ 在工作台旁用 1 玄曜石+2 魂晶+1 碳合成「阴符」；④ 手持阴符对着玄曜石门框正面右键（门框可南北或东西朝向），内部立刻充满幽蓝幽冥门；⑤ 走进门内即刻穿越（传送后有 3 秒冷却）。",
            "【搭建南天门（天庭）】",
            "同样的 6×5 玄曜石框、内部净空 4 宽×3 高，用工作台合成「仙符」（玄曜石+2 仙魄+金锭）右键点燃，即化作金色南天门，踏入飞升九霄天庭。",
            "【幽冥地府】",
            "穿过幽冥门后抵达地府中心玄曜黑台，四周熔岩海翻涌、赤霄蔽空。地府常暗，所有鬼差与妖魔都会主动追杀你：鬼（血薄量大）、黑无常、白无常、牛头、马面；击败它们掉落魂晶，偶尔掉兽皮。向南走过黄泉桥即是阎罗殿，大首领「阎罗王」镇守于此，血厚且会远程神罚，击败必掉阎罗令与大量魂晶。殿中返回门可随时回到人间出发点。",
            "【九霄天庭】",
            "穿过南天门落在金霞云台，浮空玉岛之间由金桥相连。天庭永昼，但满殿神仙皆怀恶意：天兵、天将、仙人巡游索命；沿金桥分别挑战三殿大首领——东殿「玉皇大帝」（掉落玉帝法旨）、西殿「太上老君」（掉落九转金丹）、南殿「元始天尊」（掉落混元珠）。首领血量 2200~2800，近身重击外还能远程神罚，建议备足熟食、羽翼与高阶武器。",
            "【羽翼飞行与烟花火箭】",
            "在工作台旁以 3 仙魄+2 魂晶+2 兽皮+2 墨晶合成青鸾羽翼，放在行囊任意格即生效。按 F（手机飞行键）或创造模式双击空格起飞；飞行中空格上升、Shift/下降键下降，生存飞行每秒消耗体力，体力耗尽会自动落地。飞行时右键烟花火箭：获得向上冲力并沿视线前冲，是跨越浮空岛与逃命的好帮手。",
            "【首领掉落与神兵】",
            "阎罗令+钻石剑+2 魂晶 → 阎罗剑（伤害 19，耐久 2200）；混元珠+钻石剑+2 金锭 → 诛仙剑（伤害 24，耐久 3000）。两把神剑都拥有无上限的扇形横扫。九转金丹为顶级熟食，补满饱食并缓慢回血。",
            "【离开位面】",
            "每个位面的中心平台都保留一座返回传送门（地府为幽冥门、天庭为南天门），走进去即可回到你进入前在人间的位置。离开时该位面的怪物与首领会被重置，下次进入首领将重新镇守。"
    };
}