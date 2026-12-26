package inkrealm.world;

import com.badlogic.gdx.utils.Array;

/** Survival crafting recipes: tools, armour, torches and the electrical progression chain. */
public final class Crafting {
    public static final class Recipe {
        public final int id;
        public final String name;
        /** pairs of {itemId, count} consumed from the hotbar. */
        public final int[][] inputs;
        public final int out, outCount;
        Recipe(int id, String name, int[][] inputs, int out, int outCount) {
            this.id = id; this.name = name; this.inputs = inputs; this.out = out; this.outCount = outCount;
        }
    }

    private static final Array<Recipe> RECIPES = new Array<Recipe>();
    private static boolean inited = false;

    private Crafting() {}

    private static void add(String name, int out, int outCount, int... io) {
        int[][] inputs = new int[io.length / 2][2];
        for (int i = 0; i < inputs.length; i++) { inputs[i][0] = io[i * 2]; inputs[i][1] = io[i * 2 + 1]; }
        RECIPES.add(new Recipe(RECIPES.size, name, inputs, out, outCount));
    }

    public static synchronized void init() {
        if (inited) return;
        inited = true;
        Blocks.initCore();
        add("木镐", Blocks.WOOD_PICK, 1, Blocks.PLANKS, 3, Blocks.LOG, 2);
        add("石镐", Blocks.STONE_PICK, 1, Blocks.STONE, 3, Blocks.LOG, 2);
        add("墨铁镐", Blocks.IRON_PICK, 1, Blocks.IRON_INGOT, 3, Blocks.LOG, 2);
        add("木剑", Blocks.WOOD_SWORD, 1, Blocks.PLANKS, 2, Blocks.LOG, 1);
        add("石剑", Blocks.STONE_SWORD, 1, Blocks.STONE, 2, Blocks.LOG, 1);
        add("墨铁剑", Blocks.IRON_SWORD, 1, Blocks.IRON_INGOT, 2, Blocks.LOG, 1);
        add("石斧", Blocks.STONE_AXE, 1, Blocks.STONE, 3, Blocks.LOG, 2);
        add("墨铁斧", Blocks.IRON_AXE, 1, Blocks.IRON_INGOT, 3, Blocks.LOG, 2);
        add("石锄", Blocks.STONE_HOE, 1, Blocks.STONE, 2, Blocks.LOG, 2);
        add("石铲", Blocks.STONE_SHOVEL, 1, Blocks.STONE, 2, Blocks.LOG, 2);
        add("火把 ×2", Blocks.TORCH, 2, Blocks.COAL, 1, Blocks.PLANKS, 1);
        add("松木盾牌", Blocks.SHIELD, 1, Blocks.PLANKS, 4, Blocks.STEEL_GEAR, 1);
        add("墨铁头盔", Blocks.IRON_HELMET, 1, Blocks.IRON_INGOT, 4);
        add("墨铁胸甲", Blocks.IRON_CHEST, 1, Blocks.IRON_INGOT, 6);
        add("墨铁护腿", Blocks.IRON_LEGS, 1, Blocks.IRON_INGOT, 5);
        add("墨铁靴子", Blocks.IRON_BOOTS, 1, Blocks.IRON_INGOT, 3);
        add("精钢齿轮", Blocks.STEEL_GEAR, 1, Blocks.IRON_INGOT, 2, Blocks.COPPER_INGOT, 1);
        add("铜导线 ×2", Blocks.COPPER_WIRE, 2, Blocks.COPPER_INGOT, 1);
        add("墨境电路板", Blocks.CIRCUIT_BOARD, 1, Blocks.COPPER_WIRE, 2, Blocks.PLANKS, 1);
        add("微芯片", Blocks.MICROCHIP, 1, Blocks.COPPER_WIRE, 2, Blocks.INK_CRYSTAL, 1);
        add("闸刀开关", Blocks.BLADE_SWITCH, 1, Blocks.COPPER_INGOT, 2, Blocks.PLANKS, 2);
        add("信号灯", Blocks.SIGNAL_LAMP, 1, Blocks.COPPER_WIRE, 1, Blocks.INK_CRYSTAL, 1);
        add("感应压力板", Blocks.PRESSURE_PLATE, 1, Blocks.COPPER_INGOT, 2, Blocks.PLANKS, 1);
        // ---- 1.6.0 mining & metal tools (gold / silver / diamond / emerald / tungsten)
        int[] ing = {Blocks.GOLD_INGOT, Blocks.SILVER_INGOT, Blocks.DIAMOND, Blocks.EMERALD, Blocks.TUNGSTEN_INGOT};
        int[] base = {Blocks.GOLD_PICK, Blocks.SILVER_PICK, Blocks.DIAMOND_PICK, Blocks.EMERALD_PICK, Blocks.TUNGSTEN_PICK};
        String[] mn = {"黄金", "银", "钻石", "绿宝石", "钨金"};
        for (int m = 0; m < 5; m++) {
            add(mn[m] + "镐", base[m], 1, ing[m], 3, Blocks.PLANKS, 2);
            add(mn[m] + "剑", base[m] + 1, 1, ing[m], 2, Blocks.PLANKS, 1);
            add(mn[m] + "斧", base[m] + 2, 1, ing[m], 3, Blocks.PLANKS, 2);
            add(mn[m] + "锄", base[m] + 3, 1, ing[m], 2, Blocks.PLANKS, 2);
            add(mn[m] + "铲", base[m] + 4, 1, ing[m], 2, Blocks.PLANKS, 2);
        }
        // ---- 1.6.0 carbon chain & battery / power generators
        add("石墨", Blocks.GRAPHITE, 1, Blocks.CARBON, 2);
        add("银两 ×4", Blocks.SILVER, 4, Blocks.SILVER_INGOT, 1);
        add("蓄电池", Blocks.BATTERY, 1, Blocks.COPPER_INGOT, 3, Blocks.GRAPHITE, 2, Blocks.CARBON, 1);
        add("太阳能板", Blocks.SOLAR_PANEL, 1, Blocks.COPPER_INGOT, 2, Blocks.INK_CRYSTAL, 2, Blocks.CIRCUIT_BOARD, 1);
        add("水轮发电机", Blocks.WATER_WHEEL, 1, Blocks.COPPER_INGOT, 3, Blocks.STEEL_GEAR, 2, Blocks.PLANKS, 2);
        add("手摇发电机", Blocks.HAND_CRANK, 1, Blocks.COPPER_INGOT, 2, Blocks.STEEL_GEAR, 1, Blocks.PLANKS, 1);
        // ---- 1.6.0 advanced circuit machines
        add("活塞", Blocks.PISTON, 1, Blocks.PLANKS, 3, Blocks.IRON_INGOT, 2, Blocks.COPPER_WIRE, 1);
        add("发射器", Blocks.EMITTER, 1, Blocks.STONE, 3, Blocks.COPPER_WIRE, 2, Blocks.CIRCUIT_BOARD, 1);
        add("延迟器", Blocks.DELAY_BLOCK, 1, Blocks.MICROCHIP, 1, Blocks.COPPER_WIRE, 2, Blocks.PLANKS, 1);
        add("红外线感应器", Blocks.INFRARED, 1, Blocks.MICROCHIP, 1, Blocks.INK_CRYSTAL, 1, Blocks.COPPER_WIRE, 1);
        add("信号强度检测器", Blocks.THRESHOLD, 1, Blocks.MICROCHIP, 1, Blocks.COPPER_WIRE, 2, Blocks.SIGNAL_LAMP, 1);
        // ---- 1.6.0 signs, temperature solutions & gear
        add("告示牌·大字", Blocks.SIGN_LARGE, 1, Blocks.PLANKS, 3, Blocks.INK_CRYSTAL, 1);
        add("告示牌·小字", Blocks.SIGN_SMALL, 1, Blocks.PLANKS, 2, Blocks.COAL, 1);
        add("篝火", Blocks.CAMPFIRE, 1, Blocks.PLUM_LOG, 3, Blocks.COAL, 2);
        add("冰块 ×2", Blocks.ICE_BLOCK, 2, Blocks.SNOW, 4);
        add("兽皮大衣", Blocks.FUR_COAT, 1, Blocks.BEAST_HIDE, 4, Blocks.PLANKS, 2);
        add("竹骨伞", Blocks.BAMBOO_UMBRELLA, 1, Blocks.BAMBOO, 4, Blocks.PLANKS, 2);
        add("冰镇凉茶", Blocks.ICED_TEA, 1, Blocks.PLUM_BLOSSOM, 2, Blocks.SNOW, 1);
        // ---- 1.7.0 gold / diamond armour
        add("黄金头盔", Blocks.GOLD_HELMET, 1, Blocks.GOLD_INGOT, 5);
        add("黄金胸甲", Blocks.GOLD_CHEST, 1, Blocks.GOLD_INGOT, 8);
        add("黄金护腿", Blocks.GOLD_LEGS, 1, Blocks.GOLD_INGOT, 7);
        add("黄金靴子", Blocks.GOLD_BOOTS, 1, Blocks.GOLD_INGOT, 4);
        add("钻石头盔", Blocks.DIAMOND_HELMET, 1, Blocks.DIAMOND, 5);
        add("钻石胸甲", Blocks.DIAMOND_CHEST, 1, Blocks.DIAMOND, 8);
        add("钻石护腿", Blocks.DIAMOND_LEGS, 1, Blocks.DIAMOND, 7);
        add("钻石靴子", Blocks.DIAMOND_BOOTS, 1, Blocks.DIAMOND, 4);
        // ---- 1.7.0 saddles, smelting, electric motor & ancient architecture
        add("马鞍", Blocks.SADDLE, 1, Blocks.BEAST_HIDE, 4, Blocks.IRON_INGOT, 1);
        add("熔炉", Blocks.FURNACE, 1, Blocks.STONE, 8);
        add("电动马达", Blocks.ELECTRIC_MOTOR, 1, Blocks.COPPER_INGOT, 4, Blocks.STEEL_GEAR, 2, Blocks.SILVER_INGOT, 1, Blocks.COPPER_WIRE, 4);
        add("汉白玉 ×2", Blocks.HANBAIYU, 2, Blocks.STONE, 4, Blocks.INK_CRYSTAL, 1);
        add("青石砖 ×4", Blocks.QINGBRICK, 4, Blocks.STONE, 4);
        add("金琉璃瓦 ×2", Blocks.GOLD_GLAZED, 2, Blocks.GOLD_INGOT, 1, Blocks.QINGBRICK, 2);
        add("绿琉璃瓦 ×2", Blocks.GREEN_GLAZED, 2, Blocks.EMERALD, 1, Blocks.QINGBRICK, 2);
        add("雕花木窗 ×2", Blocks.CARVED_WINDOW, 2, Blocks.PLANKS, 3, Blocks.INK_CRYSTAL, 1);
        add("朱漆门 ×2", Blocks.RED_DOOR, 2, Blocks.PLANKS, 4, Blocks.RED_PILLAR, 1);
        // ---- 1.7.0 seeds (harvested crops can be re-sown)
        add("小麦种子 ×2", Blocks.WHEAT_SEED, 2, Blocks.WHEAT, 1);
        add("稻谷种子 ×2", Blocks.RICE_SEED, 2, Blocks.RICE, 1);
        add("玉米种子 ×2", Blocks.CORN_SEED, 2, Blocks.CORN, 1);
        // ---- 1.9.0 bed, coal & wood axe recipes
        add("床", Blocks.BED, 1, Blocks.PLANKS, 3, Blocks.BEAST_HIDE, 3);
        add("煤炭 ×2", Blocks.COAL, 2, Blocks.CARBON, 1, Blocks.PLANKS, 1, Blocks.LOG, 1);
        add("木斧", Blocks.WOOD_AXE, 1, Blocks.PLANKS, 3, Blocks.LOG, 2);
        // ---- 1.9.1 新物品配方
        int bronze = Blocks.id("bronze_ingot"), cake = Blocks.id("osmanthus_cake"), bambooRice = Blocks.id("bamboo_rice"),
                darkSword = Blocks.id("dark_iron_sword"), bronzeSword = Blocks.id("bronze_sword"), bronzePick = Blocks.id("bronze_pick"),
                honey = Blocks.id("honey_jar"), jade = Blocks.id("jade_pendant"), bronzeIngot = Blocks.id("bronze_ingot");
        if (bronze > 0) add("青铜锭 ×2", bronze, 2, Blocks.COPPER_ORE, 2, Blocks.COAL, 1);
        if (cake > 0 && honey > 0) add("桂花糕 ×2", cake, 2, Blocks.WHEAT, 2, honey, 1);
        if (bambooRice > 0) add("竹筒饭 ×2", bambooRice, 2, Blocks.RICE, 2, Blocks.BAMBOO, 1);
        if (darkSword > 0) add("玄铁剑", darkSword, 1, Blocks.IRON_INGOT, 4, Blocks.CARBON, 2);
        if (bronzeSword > 0) add("青铜剑", bronzeSword, 1, bronzeIngot, 2, Blocks.PLANKS, 1);
        if (bronzePick > 0) add("青铜镐", bronzePick, 1, bronzeIngot, 3, Blocks.PLANKS, 2);
        if (jade > 0) add("玉佩", jade, 1, Blocks.INK_JADE, 2, Blocks.COPPER_WIRE, 1);

    }

    /** Removes up to {@code amount} of {@code id} from the hotbar; returns the number actually removed. */
    public static int take(int[] hotbar, int[] counts, int id, int amount) {
        int taken = 0;
        if (hotbar == null || counts == null) return 0;
        for (int i = 0; i < hotbar.length && taken < amount; i++) {
            if (hotbar[i] != id || counts[i] <= 0) continue;
            int t = Math.min(amount - taken, counts[i]);
            counts[i] -= t; taken += t;
        }
        return taken;
    }

    /** Number of new 1.6.0 tools crafted for the given material. */
    public static int newTools() { return 25; }


    public static Array<Recipe> recipes() { init(); return RECIPES; }

    public static int countOf(int[] hotbar, int[] counts, int id) {
        if (hotbar == null || counts == null) return 0;
        int n = 0;
        for (int i = 0; i < Math.min(hotbar.length, counts.length); i++) if (hotbar[i] == id) n += Math.max(0, counts[i]);
        return n;
    }

    public static boolean canCraft(Recipe r, int[] hotbar, int[] counts) {
        for (int[] in : r.inputs) if (countOf(hotbar, counts, in[0]) < in[1]) return false;
        return true;
    }

    public static boolean craft(Recipe r, int[] hotbar, int[] counts) {
        if (!canCraft(r, hotbar, counts)) return false;
        for (int[] in : r.inputs) {
            int need = in[1];
            for (int i = 0; i < hotbar.length && need > 0; i++) {
                if (hotbar[i] != in[0] || counts[i] <= 0) continue;
                int take = Math.min(need, counts[i]);
                counts[i] -= take; need -= take;
            }
        }
        give(hotbar, counts, r.out, r.outCount);
        return true;
    }

    /** Stacks into existing slots first, then empty/depleted slots. Returns the number of leftover items. */
    public static int give(int[] hotbar, int[] counts, int id, int amount) {
        int left = amount;
        for (int i = 0; i < hotbar.length && left > 0; i++) {
            if (hotbar[i] == id && counts[i] > 0) { counts[i] += left; left = 0; }
        }
        for (int i = 0; i < hotbar.length && left > 0; i++) {
            if (hotbar[i] == Blocks.AIR || counts[i] <= 0) { hotbar[i] = id; counts[i] = left; left = 0; }
        }
        return left;
    }
}