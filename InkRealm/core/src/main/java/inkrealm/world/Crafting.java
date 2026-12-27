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
        /** 1.10.14: 高级配方需靠近工作台，或用工作台按钮打开背包合成。 */
        public final boolean needsTable;
        Recipe(int id, String name, int[][] inputs, int out, int outCount, boolean needsTable) {
            this.id = id; this.name = name; this.inputs = inputs; this.out = out; this.outCount = outCount; this.needsTable = needsTable;
        }
    }

    private static final Array<Recipe> RECIPES = new Array<Recipe>();
    private static boolean inited = false;

    private Crafting() {}

    private static void add(String name, int out, int outCount, int... io) { addRecipe(name, out, outCount, false, io); }
    private static void addTable(String name, int out, int outCount, int... io) { addRecipe(name, out, outCount, true, io); }
    private static void addRecipe(String name, int out, int outCount, boolean table, int... io) {
        int[][] inputs = new int[io.length / 2][2];
        for (int i = 0; i < inputs.length; i++) { inputs[i][0] = io[i * 2]; inputs[i][1] = io[i * 2 + 1]; }
        RECIPES.add(new Recipe(RECIPES.size, name, inputs, out, outCount, table));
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
        add("云昭电路板", Blocks.CIRCUIT_BOARD, 1, Blocks.COPPER_WIRE, 2, Blocks.PLANKS, 1);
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
        add("床", Blocks.BED, 1, Blocks.PLANKS, 3, Blocks.WHITE_WOOL, 3);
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

        // ---- 1.9.2 MC 化扩展配方：工作台、书架、羊毛、木棍、火把、面包、苹果、盔甲、弓箭等
        int cottonThread = Blocks.id("cotton_thread"), xuanPaper = Blocks.id("xuan_paper"), cinnabar = Blocks.id("cinnabar"),
                azurite = Blocks.id("azurite"), gamboge = Blocks.id("gamboge"), honeyJar = Blocks.id("honey_jar");
        if (cottonThread > 0) add("白羊毛 ×2", Blocks.WHITE_WOOL, 2, Blocks.BEAST_HIDE, 2, cottonThread, 2);
        if (cinnabar > 0) add("红羊毛 ×2", Blocks.RED_WOOL, 2, Blocks.WHITE_WOOL, 2, cinnabar, 1);
        if (azurite > 0) add("青羊毛 ×2", Blocks.BLUE_WOOL, 2, Blocks.WHITE_WOOL, 2, azurite, 1);
        if (gamboge > 0) add("黄羊毛 ×2", Blocks.YELLOW_WOOL, 2, Blocks.WHITE_WOOL, 2, gamboge, 1);
        add("木棍 ×4", Blocks.STICK, 4, Blocks.PLANKS, 2);
        add("火把 ×4", Blocks.TORCH, 4, Blocks.STICK, 1, Blocks.COAL, 1);
        add("工作台", Blocks.CRAFTING_TABLE, 1, Blocks.PLANKS, 4);
        if (xuanPaper > 0) add("书架", Blocks.BOOKSHELF, 1, Blocks.PLANKS, 6, xuanPaper, 3);
        add("琉璃玻璃 ×2", Blocks.GLASS_BLOCK, 2, Blocks.SAND, 4, Blocks.COAL, 1);
        add("干草块", Blocks.HAY_BALE, 1, Blocks.WHEAT, 9);
        add("小麦 ×9", Blocks.WHEAT, 9, Blocks.HAY_BALE, 1);
        add("苔藓石砖 ×2", Blocks.MOSSY_BRICKS, 2, Blocks.STONE_BRICKS, 2, Blocks.LEAVES, 1);
        add("深色木板 ×2", Blocks.DARK_PLANKS, 2, Blocks.LOG, 1);
        add("竹木板 ×2", Blocks.BAMBOO_PLANK_BLOCK, 2, Blocks.BAMBOO, 2);
        add("石台阶 ×2", Blocks.STONE_SLAB_BLOCK, 2, Blocks.STONE, 2);
        add("红砖块 ×2", Blocks.BRICK_BLOCK, 2, Blocks.DIRT, 4, Blocks.COAL, 1);
        add("浮冰 ×2", Blocks.PACKED_ICE, 2, Blocks.ICE_BLOCK, 2, Blocks.SNOW, 2);
        add("玄曜石 ×2", Blocks.OBSIDIAN, 2, Blocks.STONE, 4, Blocks.COAL, 2, Blocks.INK_CRYSTAL, 2);
        add("萤石灯 ×2", Blocks.GLOWSTONE, 2, Blocks.INK_CRYSTAL, 2, Blocks.COAL, 2);
        add("青灯 ×2", Blocks.SOUL_LANTERN, 2, Blocks.LANTERN, 1, Blocks.INK_CRYSTAL, 1);
        add("素白墙 ×2", Blocks.WHITE_WALL_BLOCK, 2, Blocks.PAPER_WALL, 2, Blocks.SAND, 1);
        add("冰裂纹窗 ×2", Blocks.MOSAIC_WINDOW, 2, Blocks.GLASS_BLOCK, 2, Blocks.PLANKS, 1);
        add("雕纹青石 ×2", Blocks.CARVED_STONE, 2, Blocks.STONE_BRICKS, 2, Blocks.INK_CRYSTAL, 1);
        add("苹果 ×2", Blocks.APPLE, 2, Blocks.PEACH_LEAVES, 3, Blocks.WHEAT, 1);
        add("面包", Blocks.BREAD, 1, Blocks.WHEAT, 3);
        add("金苹果", Blocks.GOLDEN_APPLE, 1, Blocks.APPLE, 1, Blocks.GOLD_INGOT, 8);
        add("附魔金苹果", Blocks.ENCHANTED_APPLE, 1, Blocks.GOLDEN_APPLE, 1, Blocks.DIAMOND, 2, Blocks.EMERALD, 2);
        add("熟牛肉 ×2", Blocks.COOKED_BEEF, 2, Blocks.BEAST_MEAT, 2, Blocks.COAL, 1);
        add("熟猪肉 ×2", Blocks.COOKED_PORK, 2, Blocks.BEAST_MEAT, 2, Blocks.PLANKS, 1);
        add("烤马铃薯 ×2", Blocks.BAKED_POTATO, 2, Blocks.POTATO, 2, Blocks.COAL, 1);
        add("烤鱼 ×2", Blocks.COOKED_FISH, 2, Blocks.RAW_FISH, 2, Blocks.COAL, 1);
        add("南瓜 ×2", Blocks.PUMPKIN, 2, Blocks.WHEAT, 3, Blocks.SUNFLOWER, 1);
        add("西瓜 ×2", Blocks.MELON, 2, Blocks.POTATO, 2, Blocks.LEAVES, 2);
        add("西瓜片 ×4", Blocks.MELON_SLICE, 4, Blocks.MELON, 1);
        add("胡萝卜 ×2", Blocks.CARROT, 2, Blocks.POTATO, 1, Blocks.WHEAT, 1);
        add("南瓜派 ×2", Blocks.PUMPKIN_PIE, 2, Blocks.PUMPKIN, 1, Blocks.WHEAT, 2);
        if (honey > 0) add("蛋糕", Blocks.CAKE_ITEM, 1, Blocks.WHEAT, 3, Blocks.APPLE, 1, honey, 1);
        add("木碗 ×2", Blocks.BOWL, 2, Blocks.PLANKS, 2);
        add("木桶", Blocks.BUCKET, 1, Blocks.PLANKS, 4);
        add("燧石 ×2", Blocks.FLINT, 2, Blocks.STONE, 2, Blocks.COAL, 1);
        add("木炭 ×2", Blocks.CHARCOAL, 2, Blocks.LOG, 1, Blocks.PLANKS, 1);
        add("铁粒 ×9", Blocks.IRON_NUGGET, 9, Blocks.IRON_INGOT, 1);
        add("金粒 ×9", Blocks.GOLD_NUGGET, 9, Blocks.GOLD_INGOT, 1);
        add("铁锭", Blocks.IRON_INGOT, 1, Blocks.IRON_NUGGET, 9);
        add("猎弓", Blocks.BOW, 1, Blocks.STICK, 3, Blocks.PLANKS, 2, Blocks.COPPER_WIRE, 1);
        add("箭矢 ×4", Blocks.ARROW, 4, Blocks.STICK, 2, Blocks.IRON_INGOT, 1, Blocks.FLINT, 1);
        add("剪刀", Blocks.SHEARS, 1, Blocks.IRON_INGOT, 2);
        if (xuanPaper > 0) add("命名牌", Blocks.NAME_TAG, 1, xuanPaper, 2, Blocks.INK_CRYSTAL, 1);
        add("绿宝石头盔", Blocks.EMERALD_HELMET, 1, Blocks.EMERALD, 5);
        add("绿宝石胸甲", Blocks.EMERALD_CHEST, 1, Blocks.EMERALD, 8);
        add("绿宝石护腿", Blocks.EMERALD_LEGS, 1, Blocks.EMERALD, 7);
        add("绿宝石靴子", Blocks.EMERALD_BOOTS, 1, Blocks.EMERALD, 4);
        add("钨金头盔", Blocks.TUNGSTEN_HELMET, 1, Blocks.TUNGSTEN_INGOT, 5);
        add("钨金胸甲", Blocks.TUNGSTEN_CHEST, 1, Blocks.TUNGSTEN_INGOT, 8);
        add("钨金护腿", Blocks.TUNGSTEN_LEGS, 1, Blocks.TUNGSTEN_INGOT, 7);
        add("钨金靴子", Blocks.TUNGSTEN_BOOTS, 1, Blocks.TUNGSTEN_INGOT, 4);

        // ---- 1.10.14 幽冥 / 天庭 / 羽翼 / 烟花（高级配方需工作台）
        add("水桶", Blocks.WATER_BUCKET, 1, Blocks.BUCKET, 1, Blocks.ICE_BLOCK, 2);
        add("岩浆桶", Blocks.LAVA_BUCKET, 1, Blocks.BUCKET, 1, Blocks.CARBON, 2, Blocks.INK_CRYSTAL, 2);
        addTable("阴符 · 幽冥引魂幡", Blocks.NETHER_CATALYST, 1, Blocks.OBSIDIAN, 1, Blocks.SOUL_ORB, 2, Blocks.CARBON, 1);
        addTable("仙符 · 南天接引令", Blocks.HEAVEN_CATALYST, 1, Blocks.OBSIDIAN, 1, Blocks.IMMORTAL_ESSENCE, 2, Blocks.GOLD_INGOT, 1);
        addTable("青鸾羽翼", Blocks.WINGS, 1, Blocks.IMMORTAL_ESSENCE, 3, Blocks.SOUL_ORB, 2, Blocks.BEAST_HIDE, 2, Blocks.INK_CRYSTAL, 2);
        addTable("烟花火箭 ×3", Blocks.FIREWORK, 3, Blocks.IMMORTAL_ESSENCE, 1, Blocks.CARBON, 2, Blocks.STICK, 1);
        addTable("阎罗剑", Blocks.YAMA_SWORD, 1, Blocks.YAMA_SEAL, 1, Blocks.DIAMOND_SWORD, 1, Blocks.SOUL_ORB, 2);
        addTable("诛仙剑", Blocks.ZHU_XIAN_SWORD, 1, Blocks.HUNYUAN_ORB, 1, Blocks.DIAMOND_SWORD, 1, Blocks.GOLD_INGOT, 2);
    }

    // ===================== 1.10.13 MC 式库存管理 / 武器耐久 / 熟食判定 =====================
    public static final int HOTBAR_SIZE = 9, INV_SIZE = 36;

    /** MC-style stack limits: tools, weapons, armour and bows do not stack. */
    public static int maxStack(int id) {
        if (id == Blocks.AIR) return 0;
        ItemDef it = Blocks.item(id);
        if (it != null) {
            if (it.type == ItemDef.ARMOR || it.type == ItemDef.SHIELD || it.isTool()) return 1;
            if (it.id == Blocks.BOW) return 1;
        }
        return 64;
    }

    private static java.util.HashSet<String> swordKeys, cookedKeys;

    private static void initMeta() {
        if (swordKeys != null) return;
        swordKeys = new java.util.HashSet<String>();
        java.util.Collections.addAll(swordKeys, "sword_0", "sword_1", "sword_2", "wood_sword", "stone_sword", "iron_sword", "gold_sword", "silver_sword",
                "diamond_sword", "emerald_sword", "tungsten_sword", "bronze_sword", "dark_iron_sword",
                "cold_iron_sword", "meteor_sword", "peach_wood_sword", "zhu_xian_sword", "yama_sword");
        cookedKeys = new java.util.HashSet<String>();
        java.util.Collections.addAll(cookedKeys, "bread", "cooked_beef", "cooked_pork", "baked_potato", "pumpkin_pie",
                "cake_item", "golden_apple", "enchanted_apple", "iced_tea", "osmanthus_cake", "qingtuan", "zongzi",
                "mooncake", "tangyuan", "candied_haw", "longjing_tea", "biluochun", "pu_erh_cake", "rice_wine",
                "nu'er_hong", "bamboo_rice", "roast_yam", "beggar_chicken", "dongpo_pork", "plain_noodle",
                "xiaolongbao", "lotus_soup", "tremella_soup", "nine_turn_pill", "cooked_fish");
    }

    public static boolean isWeapon(int id) {
        initCoreSafe();
        initMeta();
        if (id == Blocks.BOW) return true;
        ItemDef it = Blocks.item(id);
        if (it != null && it.type == ItemDef.TOOL_SWORD) return true;
        BlockDef d = Blocks.def(id);
        return d != null && d.key != null && swordKeys.contains(d.key);
    }

    /** 1.10.13: 各材质剑与弓的最大耐久（按 MC 风格阶梯）。 */
    public static int maxDurability(int id) {
        initCoreSafe();
        initMeta();
        if (id == Blocks.AIR) return 0;
        if (id == Blocks.BOW) return 384;
        BlockDef d = Blocks.def(id);
        String k = d == null || d.key == null ? "" : d.key;
        if ("sword_0".equals(k) || "wood_sword".equals(k) || "peach_wood_sword".equals(k)) return 80;
        if ("sword_1".equals(k) || "stone_sword".equals(k)) return 131;
        if ("sword_2".equals(k)) return 250;
        if ("bronze_sword".equals(k)) return 360;
        if ("iron_sword".equals(k)) return 250;
        if ("dark_iron_sword".equals(k)) return 620;
        if ("cold_iron_sword".equals(k)) return 800;
        if ("meteor_sword".equals(k)) return 1020;
        if ("gold_sword".equals(k)) return 32;
        if ("silver_sword".equals(k)) return 180;
        if ("diamond_sword".equals(k)) return 1561;
        if ("emerald_sword".equals(k)) return 1280;
        if ("tungsten_sword".equals(k)) return 2031;
        if ("yama_sword".equals(k)) return 2200;
        if ("zhu_xian_sword".equals(k)) return 3000;
        ItemDef it = Blocks.item(id);
        if (it != null && it.type == ItemDef.TOOL_SWORD) return 250 + Math.max(0, it.tier) * 180;
        return 0;
    }

    private static void initCoreSafe() {
        if (Blocks.count() == 0) Blocks.initCore();
    }

    /** 1.10.13: 熟食（可增加饱食度）；生肉、生粮与野果不加饱食度。 */
    public static boolean isCookedFood(int id) {
        initCoreSafe();
        initMeta();
        BlockDef d = Blocks.def(id);
        return d != null && d.key != null && cookedKeys.contains(d.key);
    }

    public static int hungerValue(int id) {
        if (!isCookedFood(id)) return 0;
        ItemDef it = Blocks.item(id);
        int heal = it == null ? 4 : it.foodHeal;
        return Math.max(2, Math.min(12, Math.round(heal * 0.55f)));
    }

    /** Clears depleted or air slots so the UI never shows a "0" stack. */
    public static void normalize(int[] hotbar, int[] counts, int[] dur) {
        if (hotbar == null || counts == null) return;
        for (int i = 0; i < hotbar.length; i++) {
            if (hotbar[i] == Blocks.AIR || counts[i] <= 0) {
                hotbar[i] = Blocks.AIR; counts[i] = 0;
                if (dur != null && i < dur.length) dur[i] = 0;
            }
        }
    }

    /** Damages the weapon in {@code slot}; returns true if it broke and was removed. */
    public static boolean damageWeapon(int[] hotbar, int[] counts, int[] dur, int slot, int amount) {
        if (hotbar == null || counts == null || dur == null || slot < 0 || slot >= hotbar.length) return false;
        int id = hotbar[slot];
        if (!isWeapon(id)) return false;
        int max = maxDurability(id);
        if (max <= 0) return false;
        if (dur[slot] <= 0 || dur[slot] > max) dur[slot] = max;
        dur[slot] -= Math.max(1, amount);
        if (dur[slot] <= 0) {
            hotbar[slot] = Blocks.AIR; counts[slot] = 0; dur[slot] = 0;
            return true;
        }
        return false;
    }

    /** Removes up to {@code amount} of {@code id} from the hotbar; returns the number actually removed. */
    public static int take(int[] hotbar, int[] counts, int id, int amount) {
        int taken = 0;
        if (hotbar == null || counts == null) return 0;
        for (int i = 0; i < hotbar.length && taken < amount; i++) {
            if (hotbar[i] != id || counts[i] <= 0) continue;
            int t = Math.min(amount - taken, counts[i]);
            counts[i] -= t; taken += t;
            if (counts[i] <= 0) { counts[i] = 0; hotbar[i] = Blocks.AIR; }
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

    public static boolean canCraft(Recipe r, int[] hotbar, int[] counts) { return canCraft(r, hotbar, counts, true); }
    public static boolean canCraft(Recipe r, int[] hotbar, int[] counts, boolean atTable) {
        if (r.needsTable && !atTable) return false;
        for (int[] in : r.inputs) if (countOf(hotbar, counts, in[0]) < in[1]) return false;
        return true;
    }

    public static boolean craft(Recipe r, int[] hotbar, int[] counts) {
        return craft(r, hotbar, counts, null);
    }

    public static boolean craft(Recipe r, int[] hotbar, int[] counts, int[] dur) { return craft(r, hotbar, counts, dur, true); }

    public static boolean craft(Recipe r, int[] hotbar, int[] counts, int[] dur, boolean atTable) {
        if (!canCraft(r, hotbar, counts, atTable)) return false;
        for (int[] in : r.inputs) {
            int need = in[1];
            for (int i = 0; i < hotbar.length && need > 0; i++) {
                if (hotbar[i] != in[0] || counts[i] <= 0) continue;
                int take = Math.min(need, counts[i]);
                counts[i] -= take; need -= take;
                if (counts[i] <= 0) {
                    counts[i] = 0; hotbar[i] = Blocks.AIR;
                    if (dur != null && i < dur.length) dur[i] = 0;
                }
            }
        }
        int left = give(hotbar, counts, dur, r.out, r.outCount);
        normalize(hotbar, counts, dur);
        if (left > 0) {
            // Inventory was full: return the excess to the player's slots only (never silently vanish).
            give(hotbar, counts, dur, r.out, left);
        }
        return true;
    }

    /** Stacks into existing slots first, then empty/depleted slots. Returns the number of leftover items. */
    public static int give(int[] hotbar, int[] counts, int id, int amount) {
        return give(hotbar, counts, null, id, amount);
    }

    public static int give(int[] hotbar, int[] counts, int[] dur, int id, int amount) {
        if (hotbar == null || counts == null || id == Blocks.AIR || amount <= 0) return amount;
        initCoreSafe();
        int left = amount;
        int max = maxStack(id);
        if (max > 1) {
            for (int i = 0; i < hotbar.length && left > 0; i++) {
                if (hotbar[i] == id && counts[i] > 0 && counts[i] < max) {
                    int add = Math.min(left, max - counts[i]);
                    counts[i] += add; left -= add;
                }
            }
        }
        for (int i = 0; i < hotbar.length && left > 0; i++) {
            if (hotbar[i] == Blocks.AIR || counts[i] <= 0) {
                int add = Math.min(left, max);
                hotbar[i] = id; counts[i] = add; left -= add;
                if (dur != null && i < dur.length) dur[i] = isWeapon(id) ? maxDurability(id) : 0;
            }
        }
        normalize(hotbar, counts, dur);
        return left;
    }
}