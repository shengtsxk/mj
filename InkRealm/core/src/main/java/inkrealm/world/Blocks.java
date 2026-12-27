package inkrealm.world;

import com.badlogic.gdx.utils.Array;
import inkrealm.sdk.BlockSpec;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Global block registry. Core ids are fixed; mods append from id 32. */
public final class Blocks {
    public static final int AIR = 0;
    public static final int GRASS = 1, DIRT = 2, STONE = 3, STONE_DARK = 4, LOG = 5, LEAVES = 6,
            BAMBOO = 7, WATER = 8, SAND = 9, SNOW = 10, LANTERN = 11, PLANKS = 12, STONE_BRICKS = 13,
            PLUM_LOG = 14, PLUM_BLOSSOM = 15, MOSS_STONE = 16, PAPER_WALL = 17, ROOF_TILE = 18,
            RED_PILLAR = 19, INK_JADE = 20, CELADON = 21,
            COPPER_WIRE = 22, CIRCUIT_BOARD = 23, MICROCHIP = 24, BLADE_SWITCH = 25, TUNGSTEN_BULB = 26,
            STEEL_GEAR = 27, TOOLBOX = 28, ORCHID_POT = 29, SUNFLOWER = 30, INK_ROSE = 31;
    // ---- 1.3.0 world blocks (64+ keeps the 32..63 range free for data mods from earlier saves)
    public static final int COAL_ORE = 64, IRON_ORE = 65, COPPER_ORE = 66, GOLD_ORE = 67, INK_CRYSTAL_ORE = 68,
            TORCH = 69, PRESSURE_PLATE = 70, SIGNAL_LAMP = 71, SIGNAL_LAMP_ON = 72, BLADE_SWITCH_ON = 73;
    // ---- 1.3.0 items (non-placeable): 3 tiers x 5 tool classes
    public static final int WOOD_PICK = 80, STONE_PICK = 81, IRON_PICK = 82,
            WOOD_SWORD = 83, STONE_SWORD = 84, IRON_SWORD = 85,
            WOOD_AXE = 86, STONE_AXE = 87, IRON_AXE = 88,
            WOOD_HOE = 89, STONE_HOE = 90, IRON_HOE = 91,
            WOOD_SHOVEL = 92, STONE_SHOVEL = 93, IRON_SHOVEL = 94,
            SHIELD = 95, IRON_HELMET = 96, IRON_CHEST = 97, IRON_LEGS = 98, IRON_BOOTS = 99,
            COAL = 100, IRON_INGOT = 101, COPPER_INGOT = 102, GOLD_INGOT = 103, INK_CRYSTAL = 104,
            BEAST_HIDE = 105, BEAST_MEAT = 106;
    // ---- 1.6.0 mining, power grid, machines, signs, temperature & currency (ids 101..157, tiles 101..157)
    // NOTE: ids 100..106 are already taken by 1.3.0 items (COAL..BEAST_MEAT); 1.6.0 blocks/items live in 160..217
    public static final int DIAMOND_ORE = 160, CARBON_ORE = 161, SILVER_ORE = 162, EMERALD_ORE = 163, TUNGSTEN_ORE = 164,
            BATTERY = 165, SOLAR_PANEL = 166, WATER_WHEEL = 167, HAND_CRANK = 168,
            PISTON = 169, PISTON_HEAD = 170, EMITTER = 171, DELAY_BLOCK = 172, INFRARED = 173, THRESHOLD = 174,
            SIGN_LARGE = 175, SIGN_SMALL = 176, CAMPFIRE = 177, ICE_BLOCK = 178;
    public static final int DIAMOND = 180, CARBON = 181, GRAPHITE = 182, SILVER_INGOT = 183, EMERALD = 184, TUNGSTEN_INGOT = 185, SILVER = 186;
    public static final int GOLD_PICK = 190, GOLD_SWORD = 191, GOLD_AXE = 192, GOLD_HOE = 193, GOLD_SHOVEL = 194,
            SILVER_PICK = 195, SILVER_SWORD = 196, SILVER_AXE = 197, SILVER_HOE = 198, SILVER_SHOVEL = 199,
            DIAMOND_PICK = 200, DIAMOND_SWORD = 201, DIAMOND_AXE = 202, DIAMOND_HOE = 203, DIAMOND_SHOVEL = 204,
            EMERALD_PICK = 205, EMERALD_SWORD = 206, EMERALD_AXE = 207, EMERALD_HOE = 208, EMERALD_SHOVEL = 209,
            TUNGSTEN_PICK = 210, TUNGSTEN_SWORD = 211, TUNGSTEN_AXE = 212, TUNGSTEN_HOE = 213, TUNGSTEN_SHOVEL = 214,
            FUR_COAT = 215, BAMBOO_UMBRELLA = 216, ICED_TEA = 217;
    // ---- 1.7.0 farming, smelting, electric motor, ancient building materials, mount & armour (ids 218..255, tiles 160..198)
    public static final int FARMLAND = 218, FARMLAND_MOIST = 219,
            WHEAT_0 = 220, WHEAT_1 = 221, WHEAT_2 = 222,
            RICE_0 = 223, RICE_1 = 224, RICE_2 = 225,
            CORN_0 = 226, CORN_1 = 227, CORN_2 = 228,
            POTATO_0 = 229, POTATO_1 = 230, POTATO_2 = 231,
            FURNACE = 232, ELECTRIC_MOTOR = 233,
            HANBAIYU = 234, QINGBRICK = 235, GOLD_GLAZED = 236, GREEN_GLAZED = 237, CARVED_WINDOW = 238, RED_DOOR = 239,
            SADDLE = 240, WHEAT_SEED = 241, RICE_SEED = 242, CORN_SEED = 243,
            WHEAT = 244, RICE = 245, CORN = 246, POTATO = 247,
            GOLD_HELMET = 248, GOLD_CHEST = 249, GOLD_LEGS = 250, GOLD_BOOTS = 251,
            DIAMOND_HELMET = 252, DIAMOND_CHEST = 253, DIAMOND_LEGS = 254, DIAMOND_BOOTS = 255;
    public static final int MAX_BLOCKS = 512;
    // ---- 1.9.0 bedrock, new blossom trees & bed (16-bit ids from 256; tiles 199..207)
    public static final int BEDROCK = 256, PEACH_LOG = 257, PEACH_LEAVES = 258,
            WILLOW_LOG = 259, WILLOW_LEAVES = 260, CHERRY_LOG = 261, CHERRY_LEAVES = 262, BED = 263;
    // ---- 1.9.2 Minecraft-style expansion blocks (ids 264..285, reusing atlas tiles 11..190)
    public static final int GLASS_BLOCK = 264, BOOKSHELF = 265, CRAFTING_TABLE = 266, HAY_BALE = 267, MOSSY_BRICKS = 268,
            WHITE_WOOL = 269, RED_WOOL = 270, BLUE_WOOL = 271, YELLOW_WOOL = 272, PUMPKIN = 273, MELON = 274,
            PACKED_ICE = 275, OBSIDIAN = 276, GLOWSTONE = 277, BRICK_BLOCK = 278, DARK_PLANKS = 279,
            BAMBOO_PLANK_BLOCK = 280, STONE_SLAB_BLOCK = 281, SOUL_LANTERN = 282, WHITE_WALL_BLOCK = 283,
            MOSAIC_WINDOW = 284, CARVED_STONE = 285;
    // ---- 1.9.2 Minecraft-style expansion items (ids 430..459)
    public static final int STICK = 430, APPLE = 431, GOLDEN_APPLE = 432, ENCHANTED_APPLE = 433, BREAD = 434,
            COOKED_BEEF = 435, COOKED_PORK = 436, BAKED_POTATO = 437, PUMPKIN_PIE = 438, CAKE_ITEM = 439,
            BOW = 440, ARROW = 441, CARROT = 442, MELON_SLICE = 443, IRON_NUGGET = 444, GOLD_NUGGET = 445,
            CHARCOAL = 446, BUCKET = 447, BOWL = 448, SHEARS = 449, FLINT = 450, NAME_TAG = 451,
            EMERALD_HELMET = 452, EMERALD_CHEST = 453, EMERALD_LEGS = 454, EMERALD_BOOTS = 455,
            TUNGSTEN_HELMET = 456, TUNGSTEN_CHEST = 457, TUNGSTEN_LEGS = 458, TUNGSTEN_BOOTS = 459;
    // ---- 1.10.14 幽冥地府 / 九霄天庭 / 羽翼烟花 (blocks 286..295, tiles 218..227)
    public static final int LAVA = 286, UNDERWORLD_PORTAL = 287, HEAVEN_PORTAL = 288,
            NETHER_BRICK = 289, SOUL_SAND = 290, HELL_FIRE = 291,
            HEAVEN_BRICK = 292, HEAVEN_STONE = 293, HEAVEN_PILLAR = 294, CLOUD_BLOCK = 295;
    // ---- 1.10.14 items (ids 460..473, tiles 228..241)
    public static final int NETHER_CATALYST = 460, HEAVEN_CATALYST = 461, WINGS = 462, FIREWORK = 463,
            WATER_BUCKET = 464, LAVA_BUCKET = 465, SOUL_ORB = 466, IMMORTAL_ESSENCE = 467,
            YAMA_SEAL = 468, JADE_EDICT = 469, NINE_TURN_PILL = 470, HUNYUAN_ORB = 471,
            ZHU_XIAN_SWORD = 472, YAMA_SWORD = 473;
    // ---- 1.10.19 鱼类物品 (ids 474..475, tiles 242..243)
    public static final int RAW_FISH = 474, COOKED_FISH = 475;
    /** Harvest tool classes for the "工具等级 ≥ 方块等级才掉落" rule. */
    public static final int HARVEST_ANY = 0, HARVEST_PICK = 1;
    private static final int[] MIN_TIER = new int[MAX_BLOCKS];
    private static final int[] HARVEST_TOOL = new int[MAX_BLOCKS];
    private static final String[] TOOL_TIER_CN = {"木", "石", "墨铁", "黄金", "白银", "钻石", "绿宝石", "钨金"};
    public static final int ATLAS_COLS = 8, ATLAS_ROWS = 32, TILE_PX = 16;
    public static final int TILE_BAMBOO_LANTERN = 24, TILE_BAMBOO_PLANK = 25, TILE_MOON_LANTERN = 26,
            TILE_JADE_BRICK = 27, TILE_PINE_LANTERN = 28, TILE_CLOUD_PLANK = 29, TILE_INK_SPLAT = 30, TILE_PETAL = 31;

    private static final BlockDef[] DEFS = new BlockDef[MAX_BLOCKS];
    /** 1.9.10: flat lookup for isOpaque (hottest call in the mesher: ~19 per solid block + 12 AO tests per face). */
    // 1.10.7: 16-bit lookup table (64 KB). Snapshot ids are already masked with & 0xFFFF, so the mesher can
    // index it directly; with length 65536 the JIT proves `x & 0xFFFF` is in range and drops the bounds check.
    static final boolean[] OPAQUE = new boolean[65536];
    private static final Map<String, Integer> BY_KEY = new LinkedHashMap<String, Integer>();
    private static final Array<BlockDef> ALL = new Array<BlockDef>();
    private static final Map<Integer, ItemDef> ITEMS = new HashMap<Integer, ItemDef>();
    private static int nextCore = 1, nextMod = 32;
    private static boolean inited = false;

    private Blocks() {}

    public static synchronized void initCore() {
        if (inited) return;
        inited = true;
        reg(GRASS, "grass", "青苔草甸", 0, 1, 2, 0f, 0.45f, true, false, true);
        reg(DIRT, "dirt", "墨土", 2, 2, 2, 0f, 0.45f, true, false, true);
        reg(STONE, "stone", "青石", 3, 3, 3, 0f, 0.9f, true, false, true);
        reg(STONE_DARK, "stone_dark", "玄岩", 4, 4, 4, 0f, 1.1f, true, false, true);
        reg(LOG, "log", "古松木", 6, 5, 6, 0f, 0.7f, true, false, true);
        reg(LEAVES, "leaves", "松针", 7, 7, 7, 0f, 0.25f, true, false, true);
        reg(BAMBOO, "bamboo", "墨竹", 9, 8, 9, 0f, 0.5f, true, false, true);
        reg(WATER, "water", "流水", 10, 10, 10, 0f, 99f, false, true, false);
        reg(SAND, "sand", "寒沙", 11, 11, 11, 0f, 0.4f, true, false, true);
        reg(SNOW, "snow", "素雪", 12, 12, 12, 0f, 0.3f, true, false, true);
        reg(LANTERN, "lantern", "纸灯笼", 13, 13, 13, 1.0f, 0.3f, true, false, true);
        reg(PLANKS, "planks", "松木板", 14, 14, 14, 0f, 0.6f, true, false, true);
        reg(STONE_BRICKS, "stone_bricks", "青砖", 15, 15, 15, 0f, 0.9f, true, false, true);
        reg(PLUM_LOG, "plum_log", "梅骨木", 6, 16, 6, 0f, 0.7f, true, false, true);
        reg(PLUM_BLOSSOM, "plum_blossom", "墨梅", 17, 17, 17, 0f, 0.25f, true, false, true);
        reg(MOSS_STONE, "moss_stone", "苔石", 18, 18, 18, 0f, 0.9f, true, false, true);
        reg(PAPER_WALL, "paper_wall", "粉墙", 19, 19, 19, 0f, 0.6f, true, false, true);
        reg(ROOF_TILE, "roof_tile", "青瓦", 20, 20, 20, 0f, 0.8f, true, false, true);
        reg(RED_PILLAR, "red_pillar", "朱漆柱", 21, 21, 21, 0f, 0.7f, true, false, true);
        reg(INK_JADE, "ink_jade", "墨玉", 22, 22, 22, 0f, 1.2f, true, false, true);
        reg(CELADON, "celadon", "青瓷", 23, 23, 23, 0f, 0.8f, true, false, true);
        // ---- 1.2.0 real-world electronics, tools & plants (tiles 40..49)
        reg(COPPER_WIRE, "copper_wire", "铜导线", 40, 40, 40, 0f, 0.35f, true, false, true);
        reg(CIRCUIT_BOARD, "circuit_board", "云昭电路板", 41, 41, 41, 0.12f, 0.5f, true, false, true);
        reg(MICROCHIP, "microchip", "微芯片", 42, 42, 42, 0.20f, 0.5f, true, false, true);
        reg(BLADE_SWITCH, "blade_switch", "闸刀开关", 43, 43, 43, 0.38f, 0.6f, true, false, true);
        reg(TUNGSTEN_BULB, "tungsten_bulb", "钨丝灯泡", 44, 44, 44, 1.0f, 0.35f, true, false, true);
        reg(STEEL_GEAR, "steel_gear", "精钢齿轮", 45, 45, 45, 0f, 0.9f, true, false, true);
        reg(TOOLBOX, "toolbox", "工具箱", 46, 46, 46, 0f, 0.8f, true, false, true);
        reg(ORCHID_POT, "orchid_pot", "兰草盆栽", 47, 47, 47, 0f, 0.3f, false, false, true);
        reg(SUNFLOWER, "sunflower", "向日葵", 48, 48, 48, 0f, 0.25f, false, false, true);
        reg(INK_ROSE, "ink_rose", "墨红玫瑰", 49, 49, 49, 0f, 0.25f, false, false, true);
        // ---- 1.3.0 ores, torch, pressure plate, signal lamp states (tiles 91..100)
        reg(COAL_ORE, "coal_ore", "煤矿石", 91, 91, 91, 0f, 1.5f, true, false, true);
        reg(IRON_ORE, "iron_ore", "铁矿石", 92, 92, 92, 0f, 1.9f, true, false, true);
        reg(COPPER_ORE, "copper_ore", "铜矿石", 93, 93, 93, 0f, 1.6f, true, false, true);
        reg(GOLD_ORE, "gold_ore", "金矿石", 94, 94, 94, 0f, 2.2f, true, false, true);
        reg(INK_CRYSTAL_ORE, "ink_crystal_ore", "墨晶矿石", 95, 95, 95, 0f, 2.6f, true, false, true);
        reg(TORCH, "torch", "火把", 96, 96, 96, 1.0f, 0.08f, false, false, true);
        reg(PRESSURE_PLATE, "pressure_plate", "感应压力板", 97, 97, 97, 0.12f, 0.25f, false, false, true);
        reg(SIGNAL_LAMP, "signal_lamp", "信号灯", 98, 98, 98, 0.06f, 0.4f, true, false, true);
        reg(SIGNAL_LAMP_ON, "signal_lamp_on", "信号灯·亮", 99, 99, 99, 1.0f, 0.4f, true, false, true).hidden = true;
        reg(BLADE_SWITCH_ON, "blade_switch_on", "闸刀开关·合", 100, 100, 100, 0.45f, 0.6f, true, false, true).hidden = true;
        regItem(COAL, "coal", "煤炭", 84, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(IRON_INGOT, "iron_ingot", "铁锭", 85, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(COPPER_INGOT, "copper_ingot", "铜锭", 86, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(GOLD_INGOT, "gold_ingot", "金锭", 87, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(INK_CRYSTAL, "ink_crystal", "墨晶", 88, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(BEAST_HIDE, "beast_hide", "兽皮", 89, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(BEAST_MEAT, "beast_meat", "兽肉", 90, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 22);
        // tools: tier 0 wood / 1 stone / 2 iron; tile = 64 + class*3 + tier
        regTool(WOOD_PICK, STONE_PICK, IRON_PICK, "pick", "镐", ItemDef.TOOL_PICK, 64, 2.0f, 3.0f, 4.5f, 2f, 3f, 5f);
        regTool(WOOD_SWORD, STONE_SWORD, IRON_SWORD, "sword", "剑", ItemDef.TOOL_SWORD, 67, 1f, 1f, 1f, 4f, 6f, 9f);
        regTool(WOOD_AXE, STONE_AXE, IRON_AXE, "axe", "斧", ItemDef.TOOL_AXE, 70, 2.6f, 3.8f, 5.2f, 5f, 7f, 9f);
        regTool(WOOD_HOE, STONE_HOE, IRON_HOE, "hoe", "锄", ItemDef.TOOL_HOE, 73, 1.8f, 2.6f, 3.6f, 1f, 2f, 3f);
        regTool(WOOD_SHOVEL, STONE_SHOVEL, IRON_SHOVEL, "shovel", "铲", ItemDef.TOOL_SHOVEL, 76, 2.4f, 3.4f, 4.8f, 2f, 3f, 4f);
        regItem(SHIELD, "shield", "松木盾牌", 83, ItemDef.SHIELD, 0, 0f, 1.5f, -1, 4, 0);
        regItem(IRON_HELMET, "iron_helmet", "墨铁头盔", 79, ItemDef.ARMOR, 0, 0f, 0f, 0, 2, 0);
        regItem(IRON_CHEST, "iron_chest", "墨铁胸甲", 80, ItemDef.ARMOR, 0, 0f, 0f, 1, 6, 0);
        regItem(IRON_LEGS, "iron_legs", "墨铁护腿", 81, ItemDef.ARMOR, 0, 0f, 0f, 2, 4, 0);
        regItem(IRON_BOOTS, "iron_boots", "墨铁靴子", 82, ItemDef.ARMOR, 0, 0f, 0f, 3, 2, 0);

        // ---- 1.6.0 new ores (tiles 101..105)
        reg(DIAMOND_ORE, "diamond_ore", "钻石矿石", 101, 101, 101, 0.06f, 3.6f, true, false, true);
        reg(CARBON_ORE, "carbon_ore", "碳矿石", 102, 102, 102, 0f, 1.8f, true, false, true);
        reg(SILVER_ORE, "silver_ore", "银矿石", 103, 103, 103, 0f, 2.1f, true, false, true);
        reg(EMERALD_ORE, "emerald_ore", "绿宝石矿石", 104, 104, 104, 0.05f, 3.2f, true, false, true);
        reg(TUNGSTEN_ORE, "tungsten_ore", "钨金矿石", 105, 105, 105, 0f, 3.8f, true, false, true);
        // ---- 1.6.0 power grid & machines (tiles 106..115)
        reg(BATTERY, "battery", "蓄电池", 106, 106, 106, 0.08f, 0.9f, true, false, true);
        reg(SOLAR_PANEL, "solar_panel", "太阳能板", 107, 108, 107, 0.04f, 0.8f, true, false, true);
        reg(WATER_WHEEL, "water_wheel", "水轮发电机", 109, 109, 109, 0.02f, 1.2f, true, false, true);
        reg(HAND_CRANK, "hand_crank", "手摇发电机", 110, 110, 110, 0.02f, 0.9f, true, false, true);
        reg(PISTON, "piston", "活塞", 111, 112, 113, 0f, 1.0f, true, false, true);
        reg(PISTON_HEAD, "piston_head", "活塞臂", 114, 114, 114, 0f, 0.8f, true, false, true).hidden = true;
        reg(EMITTER, "emitter", "发射器", 115, 116, 117, 0f, 1.0f, true, false, true);
        reg(DELAY_BLOCK, "delay_block", "延迟器", 118, 118, 118, 0.06f, 0.7f, true, false, true);
        reg(INFRARED, "infrared", "红外线感应器", 119, 119, 119, 0.06f, 0.7f, true, false, true);
        reg(THRESHOLD, "threshold", "信号强度检测器", 120, 120, 120, 0.06f, 0.7f, true, false, true);
        // ---- 1.6.0 signs & temperature blocks (tiles 121..124)
        reg(SIGN_LARGE, "sign_large", "告示牌·大字", 121, 121, 121, 0f, 0.4f, false, false, true);
        reg(SIGN_SMALL, "sign_small", "告示牌·小字", 122, 122, 122, 0f, 0.4f, false, false, true);
        reg(CAMPFIRE, "campfire", "篝火", 123, 123, 123, 1.0f, 0.4f, false, false, true);
        reg(ICE_BLOCK, "ice_block", "冰块", 124, 124, 124, 0.10f, 0.5f, true, false, true);
        // ---- 1.6.0 new materials & currency (tiles 125..131)
        regItem(DIAMOND, "diamond", "钻石", 125, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(CARBON, "carbon", "碳", 126, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(GRAPHITE, "graphite", "石墨", 127, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(SILVER_INGOT, "silver_ingot", "银锭", 128, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(EMERALD, "emerald", "绿宝石", 129, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(TUNGSTEN_INGOT, "tungsten_ingot", "钨锭", 130, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(SILVER, "silver_tael", "银两", 131, ItemDef.CURRENCY, 0, 0f, 0f, -1, 0, 0);
        // ---- 1.6.0 advanced tools: gold / silver / diamond / emerald / tungsten (tiles 132..156)
        int[] tTypes = {ItemDef.TOOL_PICK, ItemDef.TOOL_SWORD, ItemDef.TOOL_AXE, ItemDef.TOOL_HOE, ItemDef.TOOL_SHOVEL};
        String[] tKeys = {"pick", "sword", "axe", "hoe", "shovel"};
        String[] tCn = {"镐", "剑", "斧", "锄", "铲"};
        int[] idBase = {GOLD_PICK, SILVER_PICK, DIAMOND_PICK, EMERALD_PICK, TUNGSTEN_PICK};
        int[] tileBase = {132, 137, 142, 147, 152};
        String[] matKey = {"gold", "silver", "diamond", "emerald", "tungsten"};
        String[] matCn = {"黄金", "银", "钻石", "绿宝石", "钨金"};
        float[][] speeds = {{5.2f, 4.8f, 5.4f, 4.8f, 5.2f}, {5.0f, 4.8f, 5.2f, 4.6f, 5.0f},
                {6.8f, 6.0f, 6.6f, 6.0f, 6.4f}, {6.6f, 6.2f, 6.4f, 6.0f, 6.2f}, {7.6f, 6.4f, 7.2f, 6.6f, 7.0f}};
        // 1.9.4 每级武器伤害都不同：镐/剑/斧/锄/铲 分职业随材质阶梯成长（剑最高、斧次之，镐铲减半）
        float[][] damages = {
                {4f, 11f, 10f, 2f, 4f},
                {5f, 12f, 11f, 2f, 4f},
                {6f, 14f, 13f, 3f, 5f},
                {7f, 16f, 15f, 3f, 6f},
                {8f, 20f, 18f, 4f, 7f}};
        for (int m = 0; m < 5; m++) {
            for (int c = 0; c < 5; c++) {
                regItem(idBase[m] + c, matKey[m] + "_" + tKeys[c], matCn[m] + tCn[c], tileBase[m] + c, tTypes[c], 3 + m,
                        speeds[m][c], damages[m][c], -1, 0, 0);
            }
        }
        // ---- 1.6.0 climate gear & drinks (tiles 157..159)
        regItem(FUR_COAT, "fur_coat", "兽皮大衣", 157, ItemDef.ARMOR, 0, 0f, 0f, 1, 5, 0);
        regItem(BAMBOO_UMBRELLA, "bamboo_umbrella", "竹骨伞", 158, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(ICED_TEA, "iced_tea", "冰镇凉茶", 159, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 12);

        // ---- 1.7.0 farmland & crops (tiles 160..174)
        reg(FARMLAND, "farmland", "耕地", 160, 162, 162, 0f, 0.4f, true, false, true);
        reg(FARMLAND_MOIST, "farmland_moist", "湿润耕地", 161, 162, 162, 0f, 0.4f, true, false, true).hidden = true;
        String[] cropKeys = {"wheat", "rice", "corn", "potato"};
        String[] cropCn = {"小麦", "稻谷", "玉米", "马铃薯"};
        int[] cropBase = {WHEAT_0, RICE_0, CORN_0, POTATO_0};
        int[] cropTile = {163, 166, 169, 172};
        String[] stageCn = {"幼苗", "抽穗", "成熟"};
        for (int c = 0; c < 4; c++) {
            for (int st = 0; st < 3; st++) {
                reg(cropBase[c] + st, cropKeys[c] + "_" + st, cropCn[c] + "（" + stageCn[st] + "）", cropTile[c] + st, cropTile[c] + st, cropTile[c] + st,
                        0f, 0.05f, false, false, true).hidden = true;
            }
        }
        // ---- 1.7.0 furnace, electric motor & ancient Chinese building materials (tiles 175..182)
        reg(FURNACE, "furnace", "熔炉", 175, 175, 175, 0.42f, 1.3f, true, false, true);
        reg(ELECTRIC_MOTOR, "electric_motor", "电动马达", 176, 176, 176, 0.08f, 1.0f, true, false, true);
        reg(HANBAIYU, "hanbaiyu", "汉白玉", 177, 177, 177, 0f, 0.9f, true, false, true);
        reg(QINGBRICK, "qingbrick", "青石砖", 178, 178, 178, 0f, 1.1f, true, false, true);
        reg(GOLD_GLAZED, "gold_glazed", "金琉璃瓦", 179, 179, 179, 0.06f, 0.8f, true, false, true);
        reg(GREEN_GLAZED, "green_glazed", "绿琉璃瓦", 180, 180, 180, 0.06f, 0.8f, true, false, true);
        reg(CARVED_WINDOW, "carved_window", "雕花木窗", 181, 181, 181, 0f, 0.5f, true, false, true);
        reg(RED_DOOR, "red_door", "朱漆门", 182, 182, 182, 0f, 0.8f, true, false, true);
        // ---- 1.7.0 saddle, seeds, crops & armour (tiles 183..198)
        regItem(SADDLE, "saddle", "马鞍", 183, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(WHEAT_SEED, "wheat_seed", "小麦种子", 184, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(RICE_SEED, "rice_seed", "稻谷种子", 185, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(CORN_SEED, "corn_seed", "玉米种子", 186, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(POTATO, "potato", "马铃薯", 187, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 4);
        regItem(WHEAT, "wheat", "小麦", 188, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 6);
        regItem(RICE, "rice", "稻谷", 189, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 5);
        regItem(CORN, "corn", "玉米", 190, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 8);
        regItem(GOLD_HELMET, "gold_helmet", "黄金头盔", 191, ItemDef.ARMOR, 0, 0f, 0f, 0, 2, 0);
        regItem(GOLD_CHEST, "gold_chest", "黄金胸甲", 192, ItemDef.ARMOR, 0, 0f, 0f, 1, 5, 0);
        regItem(GOLD_LEGS, "gold_legs", "黄金护腿", 193, ItemDef.ARMOR, 0, 0f, 0f, 2, 4, 0);
        regItem(GOLD_BOOTS, "gold_boots", "黄金靴子", 194, ItemDef.ARMOR, 0, 0f, 0f, 3, 2, 0);
        regItem(DIAMOND_HELMET, "diamond_helmet", "钻石头盔", 195, ItemDef.ARMOR, 0, 0f, 0f, 0, 3, 0);
        regItem(DIAMOND_CHEST, "diamond_chest", "钻石胸甲", 196, ItemDef.ARMOR, 0, 0f, 0f, 1, 8, 0);
        regItem(DIAMOND_LEGS, "diamond_legs", "钻石护腿", 197, ItemDef.ARMOR, 0, 0f, 0f, 2, 6, 0);
        regItem(DIAMOND_BOOTS, "diamond_boots", "钻石靴子", 198, ItemDef.ARMOR, 0, 0f, 0f, 3, 3, 0);

        // ---- 1.9.0 bedrock floor, peach / willow / cherry trees & bed (tiles 199..207)
        reg(BEDROCK, "bedrock", "基岩", 207, 207, 207, 0f, 999f, true, false, false);
        reg(PEACH_LOG, "peach_log", "桃木", 199, 199, 199, 0f, 0.7f, true, false, true);
        reg(PEACH_LEAVES, "peach_leaves", "桃花", 200, 200, 200, 0f, 0.25f, true, false, true);
        reg(WILLOW_LOG, "willow_log", "柳木", 201, 201, 201, 0f, 0.7f, true, false, true);
        reg(WILLOW_LEAVES, "willow_leaves", "柳叶", 202, 202, 202, 0f, 0.25f, true, false, true);
        reg(CHERRY_LOG, "cherry_log", "樱花木", 203, 203, 203, 0f, 0.7f, true, false, true);
        reg(CHERRY_LEAVES, "cherry_leaves", "樱花", 204, 204, 204, 0f, 0.25f, true, false, true);
        reg(BED, "bed", "床", 205, 206, 206, 0f, 0.4f, false, false, true);
        initExpansion();
        initMinecraftExpansion();
        initRealms();
        initHarvestRules();
        initTrees();
    }


    /** 1.9.1: 超级多物品扩展 —— 12 种古建装饰方块 + 80+ 新物品（材料/名茶名点/神兵法器），复用现有图鉴贴图。 */
    private static void initExpansion() {
        String[][] deco = {
                {"eave_tile", "青瓦飞檐", "18", "0.0", "0.8"}, {"carved_beam", "朱漆雕梁", "19", "0.0", "0.9"},
                {"jade_step", "青玉台阶", "20", "0.0", "1.0"}, {"celadon_brick", "青瓷砖", "21", "0.0", "0.9"},
                {"plaster_wall", "白灰粉墙", "17", "0.0", "0.6"}, {"stone_lantern", "石灯幢", "11", "0.85", "0.8"},
                {"pine_pillar", "松木廊柱", "5", "0.0", "0.8"}, {"gilded_plaque", "鎏金匾额", "19", "0.4", "0.8"},
                {"bamboo_screen", "竹帘隔扇", "25", "0.0", "0.4"}, {"moon_gate", "月洞门框", "16", "0.0", "0.9"},
                {"jade_railing", "汉白玉栏杆", "27", "0.0", "1.0"}, {"ink_lantern_post", "墨竹灯柱", "24", "1.0", "0.6"}
        };
        int did = 320;
        for (int i = 0; i < deco.length; i++) {
            String[] d = deco[i];
            int tile = Integer.parseInt(d[2]);
            reg(did + i, d[0], d[1], tile, tile, tile, Float.parseFloat(d[3]), Float.parseFloat(d[4]), true, false, true);
        }
        // {key, name, tile, typeCode, extra}  typeCode: M=材料 F=食物(extra=回血) S=剑 P=镐
        String[][] items = {
                {"cinnabar", "朱砂", "126", "M", "0"}, {"realgar", "雄黄", "126", "M", "0"}, {"azurite", "石青", "129", "M", "0"},
                {"malachite_pigment", "石绿", "129", "M", "0"}, {"gamboge", "藤黄", "130", "M", "0"}, {"mica", "云母", "125", "M", "0"},
                {"glaze_crystal", "琉璃", "128", "M", "0"}, {"agate", "玛瑙", "125", "M", "0"}, {"amber", "琥珀", "128", "M", "0"},
                {"sandalwood", "檀香", "127", "M", "0"}, {"agarwood", "沉香", "127", "M", "0"}, {"silk_thread", "蚕丝", "188", "M", "0"},
                {"cotton_thread", "棉线", "188", "M", "0"}, {"linen", "麻布", "158", "M", "0"}, {"brocade", "锦缎", "156", "M", "0"},
                {"xuan_paper", "宣纸", "32", "M", "0"}, {"hui_ink", "徽墨", "84", "M", "0"}, {"duan_inkstone", "端砚", "15", "M", "0"},
                {"hu_brush", "湖笔", "76", "M", "0"}, {"bronze_ingot", "青铜锭", "86", "M", "0"}, {"white_copper", "白铜锭", "128", "M", "0"},
                {"brass_ingot", "黄铜锭", "87", "M", "0"}, {"dark_iron", "玄铁锭", "85", "M", "0"}, {"cold_iron", "寒铁锭", "128", "M", "0"},
                {"meteor_iron", "陨铁锭", "130", "M", "0"}, {"gilded_gold", "鎏金锭", "87", "M", "0"}, {"tin_ingot", "锡锭", "128", "M", "0"},
                {"lead_ingot", "铅锭", "85", "M", "0"}, {"nickel_ingot", "镍锭", "128", "M", "0"}, {"titanium_ingot", "钛锭", "130", "M", "0"},
                {"osmanthus_cake", "桂花糕", "187", "F", "8"}, {"qingtuan", "青团", "187", "F", "9"}, {"zongzi", "粽子", "190", "F", "12"},
                {"mooncake", "月饼", "188", "F", "10"}, {"tangyuan", "汤圆", "187", "F", "8"}, {"candied_haw", "冰糖葫芦", "190", "F", "7"},
                {"longjing_tea", "龙井茶", "217", "F", "6"}, {"biluochun", "碧螺春", "217", "F", "6"}, {"pu erh_cake", "普洱茶饼", "217", "F", "7"},
                {"rice_wine", "米酒", "217", "F", "8"}, {"nu'er_hong", "女儿红", "217", "F", "10"}, {"bamboo_rice", "竹筒饭", "189", "F", "11"},
                {"roast_yam", "烤红薯", "190", "F", "9"}, {"beggar_chicken", "叫花鸡", "90", "F", "18"}, {"dongpo_pork", "东坡肉", "90", "F", "16"},
                {"plain_noodle", "阳春面", "188", "F", "10"}, {"xiaolongbao", "小笼包", "187", "F", "11"}, {"lotus_soup", "莲子羹", "217", "F", "9"},
                {"tremella_soup", "银耳汤", "217", "F", "9"}, {"glutinous_rice", "糯米", "188", "F", "5"}, {"sorghum", "高粱", "190", "F", "5"},
                {"sweet_potato", "红薯", "190", "F", "6"}, {"cabbage", "白菜", "187", "F", "4"}, {"radish", "萝卜", "187", "F", "4"},
                {"mushroom", "山菌", "187", "F", "5"}, {"bamboo_shoot", "竹笋", "187", "F", "5"}, {"lotus_root", "莲藕", "187", "F", "6"},
                {"chestnut", "栗子", "188", "F", "6"}, {"walnut", "核桃", "188", "F", "6"}, {"red_date", "红枣", "190", "F", "5"},
                {"goji", "枸杞", "189", "F", "4"}, {"honey_jar", "蜂蜜", "217", "F", "7"}, {"bronze_sword", "青铜剑", "69", "S", "8"},
                {"bronze_pick", "青铜镐", "70", "P", "4"}, {"dark_iron_sword", "玄铁剑", "75", "S", "13"}, {"dark_iron_pick", "玄铁镐", "76", "P", "6"},
                {"cold_iron_sword", "寒铁剑", "72", "S", "15"}, {"cold_iron_pick", "寒铁镐", "73", "P", "7"}, {"meteor_sword", "陨铁剑", "78", "S", "18"},
                {"meteor_pick", "陨铁镐", "79", "P", "8"}, {"peach_wood_sword", "桃木剑", "67", "S", "5"}, {"jade_pendant", "玉佩", "88", "M", "0"},
                {"talisman", "护身符", "32", "M", "0"}, {"sachet", "香囊", "158", "M", "0"}, {"compass", "罗盘", "27", "M", "0"},
                {"spyglass", "望远镜", "79", "M", "0"}, {"tinderbox", "火折子", "96", "M", "0"}, {"miner_lamp", "矿灯", "98", "M", "0"},
                {"fishing_rod", "鱼竿", "77", "M", "0"}, {"bamboo_flute", "竹笛", "25", "M", "0"}, {"war_drum", "战鼓", "155", "M", "0"},
                {"horn", "号角", "154", "M", "0"}, {"ink_stone", "玄晶", "95", "M", "0"}, {"spirit_herb", "灵草", "200", "M", "0"}
        };
        int iid = 340;
        for (int i = 0; i < items.length && iid + i < MAX_BLOCKS; i++) {
            String[] it = items[i];
            String key = it[0].replace(' ', '_');
            String name = it[1];
            int tile = Math.max(0, Math.min(255, Integer.parseInt(it[2])));
            String ty = it[3];
            int ex = Integer.parseInt(it[4]);
            if ("F".equals(ty)) regItem(iid + i, key, name, tile, ItemDef.FOOD, 0, 0f, 0f, -1, 0, ex);
            else if ("S".equals(ty)) regItem(iid + i, key, name, tile, ItemDef.TOOL_SWORD, 4, 1.2f, ex, -1, 0, 0);
            else if ("P".equals(ty)) regItem(iid + i, key, name, tile, ItemDef.TOOL_PICK, Math.min(7, ex), 4.2f + ex * 0.3f, ex, -1, 0, 0);
            else regItem(iid + i, key, name, tile, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        }
    }

    /** 1.9.2: 像 MC 一样继续扩充建材、羊毛、食物、弓箭、工具材料与绿宝石/钨金盔甲。 */
    private static void initMinecraftExpansion() {
        reg(GLASS_BLOCK, "glass_block", "琉璃玻璃", 28, 28, 28, 0.02f, 0.35f, true, false, true);
        reg(BOOKSHELF, "bookshelf", "书架", 25, 5, 25, 0f, 0.6f, true, false, true);
        reg(CRAFTING_TABLE, "crafting_table", "工作台", 46, 14, 14, 0f, 0.7f, true, false, true);
        reg(HAY_BALE, "hay_bale", "干草块", 190, 190, 190, 0f, 0.4f, true, false, true);
        reg(MOSSY_BRICKS, "mossy_bricks", "苔藓石砖", 18, 18, 18, 0f, 1.0f, true, false, true);
        reg(WHITE_WOOL, "white_wool", "白羊毛", 28, 28, 28, 0f, 0.35f, true, false, true);
        reg(RED_WOOL, "red_wool", "红羊毛", 21, 21, 21, 0f, 0.35f, true, false, true);
        reg(BLUE_WOOL, "blue_wool", "青羊毛", 27, 27, 27, 0f, 0.35f, true, false, true);
        reg(YELLOW_WOOL, "yellow_wool", "黄羊毛", 20, 20, 20, 0f, 0.35f, true, false, true);
        reg(PUMPKIN, "pumpkin", "南瓜", 190, 190, 190, 0f, 0.4f, true, false, true);
        reg(MELON, "melon", "西瓜", 187, 187, 187, 0f, 0.4f, true, false, true);
        reg(PACKED_ICE, "packed_ice", "浮冰", 124, 124, 124, 0.04f, 0.55f, true, false, true);
        reg(OBSIDIAN, "obsidian", "玄曜石", 22, 22, 22, 0.05f, 3.6f, true, false, true);
        reg(GLOWSTONE, "glowstone", "萤石灯", 26, 26, 26, 1.0f, 0.4f, true, false, true);
        reg(BRICK_BLOCK, "brick_block", "红砖块", 19, 19, 19, 0f, 0.9f, true, false, true);
        reg(DARK_PLANKS, "dark_planks", "深色木板", 29, 29, 29, 0f, 0.6f, true, false, true);
        reg(BAMBOO_PLANK_BLOCK, "bamboo_planks", "竹木板", 25, 25, 25, 0f, 0.55f, true, false, true);
        reg(STONE_SLAB_BLOCK, "stone_slab_block", "石台阶", 15, 15, 15, 0f, 0.8f, true, false, true);
        reg(SOUL_LANTERN, "soul_lantern", "青灯", 28, 28, 28, 1.0f, 0.45f, true, false, true);
        reg(WHITE_WALL_BLOCK, "white_wall", "素白墙", 17, 17, 17, 0f, 0.6f, true, false, true);
        reg(MOSAIC_WINDOW, "mosaic_window", "冰裂纹窗", 21, 21, 21, 0f, 0.5f, true, false, true);
        reg(CARVED_STONE, "carved_stone", "雕纹青石", 15, 15, 15, 0f, 1.0f, true, false, true);

        regItem(STICK, "stick", "木棍", 14, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(APPLE, "apple", "苹果", 187, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 4);
        regItem(GOLDEN_APPLE, "golden_apple", "金苹果", 187, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 24);
        regItem(ENCHANTED_APPLE, "enchanted_apple", "附魔金苹果", 188, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 40);
        regItem(BREAD, "bread", "面包", 190, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 8);
        regItem(COOKED_BEEF, "cooked_beef", "熟牛肉", 90, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 14);
        regItem(COOKED_PORK, "cooked_pork", "熟猪肉", 90, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 14);
        regItem(BAKED_POTATO, "baked_potato", "烤马铃薯", 190, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 9);
        regItem(PUMPKIN_PIE, "pumpkin_pie", "南瓜派", 187, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 14);
        regItem(CAKE_ITEM, "cake_item", "蛋糕", 188, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 18);
        regItem(BOW, "bow", "猎弓", 77, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(ARROW, "arrow", "箭矢", 76, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(CARROT, "carrot", "胡萝卜", 187, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 4);
        regItem(MELON_SLICE, "melon_slice", "西瓜片", 187, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 4);
        regItem(IRON_NUGGET, "iron_nugget", "铁粒", 128, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(GOLD_NUGGET, "gold_nugget", "金粒", 87, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(CHARCOAL, "charcoal", "木炭", 91, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(BUCKET, "bucket", "木桶", 46, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(BOWL, "bowl", "木碗", 23, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(SHEARS, "shears", "剪刀", 76, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(FLINT, "flint", "燧石", 15, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(NAME_TAG, "name_tag", "命名牌", 32, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(EMERALD_HELMET, "emerald_helmet", "绿宝石头盔", 191, ItemDef.ARMOR, 0, 0f, 0f, 0, 3, 0);
        regItem(EMERALD_CHEST, "emerald_chest", "绿宝石胸甲", 192, ItemDef.ARMOR, 0, 0f, 0f, 1, 8, 0);
        regItem(EMERALD_LEGS, "emerald_legs", "绿宝石护腿", 193, ItemDef.ARMOR, 0, 0f, 0f, 2, 6, 0);
        regItem(EMERALD_BOOTS, "emerald_boots", "绿宝石靴子", 194, ItemDef.ARMOR, 0, 0f, 0f, 3, 3, 0);
        regItem(TUNGSTEN_HELMET, "tungsten_helmet", "钨金头盔", 191, ItemDef.ARMOR, 0, 0f, 0f, 0, 4, 0);
        regItem(TUNGSTEN_CHEST, "tungsten_chest", "钨金胸甲", 192, ItemDef.ARMOR, 0, 0f, 0f, 1, 9, 0);
        regItem(TUNGSTEN_LEGS, "tungsten_legs", "钨金护腿", 193, ItemDef.ARMOR, 0, 0f, 0f, 2, 7, 0);
        regItem(TUNGSTEN_BOOTS, "tungsten_boots", "钨金靴子", 194, ItemDef.ARMOR, 0, 0f, 0f, 3, 4, 0);
    }


    /** 1.10.14: 地府、天庭、传送门、液体与羽翼/烟花等物品。 */
    private static void initRealms() {
        // 熔岩：可流动液体（不是 solid，也不走蓝色水面通道，按发光方块渲染）；水/岩浆相邻生成玄曜石
        BlockDef lava = reg(LAVA, "lava", "熔岩", 218, 218, 218, 1.0f, 99f, false, false, false);
        lava.hidden = true;
        BlockDef up = reg(UNDERWORLD_PORTAL, "underworld_portal", "幽冥门", 219, 219, 219, 0.9f, 99f, false, false, false); up.hidden = true;
        BlockDef hp = reg(HEAVEN_PORTAL, "heaven_portal", "南天门", 220, 220, 220, 0.95f, 99f, false, false, false); hp.hidden = true;
        reg(NETHER_BRICK, "nether_brick", "幽冥岩", 221, 221, 221, 0f, 1.6f, true, false, true);
        reg(SOUL_SAND, "soul_sand", "魂砂", 222, 222, 222, 0.08f, 0.55f, true, false, true);
        reg(HELL_FIRE, "hell_fire", "地狱火", 223, 223, 223, 0.95f, 0.15f, false, false, true);
        reg(HEAVEN_BRICK, "heaven_brick", "天阶玉砖", 224, 224, 224, 0.05f, 1.3f, true, false, true);
        reg(HEAVEN_STONE, "heaven_stone", "云纹玉", 225, 225, 225, 0f, 1.1f, true, false, true);
        reg(HEAVEN_PILLAR, "heaven_pillar", "盘龙金柱", 226, 226, 226, 0.08f, 1.2f, true, false, true);
        reg(CLOUD_BLOCK, "cloud_block", "祥云块", 227, 227, 227, 0.32f, 0.5f, true, false, true);

        regItem(NETHER_CATALYST, "nether_catalyst", "阴符", 228, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(HEAVEN_CATALYST, "heaven_catalyst", "仙符", 229, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(WINGS, "wings", "青鸾羽翼", 230, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(FIREWORK, "firework", "烟花火箭", 231, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(WATER_BUCKET, "water_bucket", "水桶", 232, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(LAVA_BUCKET, "lava_bucket", "岩浆桶", 233, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(SOUL_ORB, "soul_orb", "魂晶", 234, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(IMMORTAL_ESSENCE, "immortal_essence", "仙魄", 235, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(YAMA_SEAL, "yama_seal", "阎罗令", 236, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(JADE_EDICT, "jade_edict", "玉帝法旨", 237, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(NINE_TURN_PILL, "nine_turn_pill", "九转金丹", 238, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 60);
        regItem(HUNYUAN_ORB, "hunyuan_orb", "混元珠", 239, ItemDef.MATERIAL, 0, 0f, 0f, -1, 0, 0);
        regItem(ZHU_XIAN_SWORD, "zhu_xian_sword", "诛仙剑", 240, ItemDef.TOOL_SWORD, 12, 1.55f, 24f, -1, 0, 0);
        regItem(YAMA_SWORD, "yama_sword", "阎罗剑", 241, ItemDef.TOOL_SWORD, 10, 1.45f, 19f, -1, 0, 0);
        regItem(RAW_FISH, "raw_fish", "生鱼", 242, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 4);
        regItem(COOKED_FISH, "cooked_fish", "烤鱼", 243, ItemDef.FOOD, 0, 0f, 0f, -1, 0, 16);
    }

    /** 1.9.0: 每个方块都登记一个最低工具等级；达不到等级时能敲碎但不掉落。 */
    private static void initHarvestRules() {
        // 木镐及以上（tier 0 镐）即可完整采集的石类与浅层矿
        int tame = 0, pick = HARVEST_PICK;
        int[] woodPick = {STONE, STONE_DARK, STONE_BRICKS, MOSS_STONE, COAL_ORE, COPPER_ORE, FURNACE,
                ICE_BLOCK, QINGBRICK, HANBAIYU, ROOF_TILE, GOLD_GLAZED, GREEN_GLAZED,
                BATTERY, SOLAR_PANEL, WATER_WHEEL, HAND_CRANK, PISTON, PISTON_HEAD, EMITTER, DELAY_BLOCK,
                INFRARED, THRESHOLD, SIGNAL_LAMP, SIGNAL_LAMP_ON, BLADE_SWITCH, BLADE_SWITCH_ON, TUNGSTEN_BULB,
                CIRCUIT_BOARD, MICROCHIP, STEEL_GEAR, ELECTRIC_MOTOR, LANTERN, CAMPFIRE};
        for (int id : woodPick) setHarvest(id, tame, pick);
        // 石镐及以上（tier 1）
        int[] stonePick = {IRON_ORE, GOLD_ORE, SILVER_ORE, CARBON_ORE, INK_CRYSTAL_ORE};
        for (int id : stonePick) setHarvest(id, 1, pick);
        // 墨铁镐及以上（tier 2）
        setHarvest(DIAMOND_ORE, 2, pick);
        setHarvest(EMERALD_ORE, 2, pick);
        setHarvest(INK_JADE, 2, pick);
        // 钻石镐及以上（tier 5）
        setHarvest(TUNGSTEN_ORE, 5, pick);
    }

    private static void setHarvest(int id, int tier, int tool) {
        if (id <= 0 || id >= MAX_BLOCKS) return;
        MIN_TIER[id] = tier;
        HARVEST_TOOL[id] = tool;
    }

    /** Appends the 1.9.0 tree species id lists into WorldGen via static arrays. */
    private static void initTrees() {}

    public static int harvestTier(int id) { return (id > 0 && id < MAX_BLOCKS) ? MIN_TIER[id] : 0; }
    public static int harvestTool(int id) { return (id > 0 && id < MAX_BLOCKS) ? HARVEST_TOOL[id] : 0; }
    /** 木镐/石镐/墨铁镐... 的中文名，用于提示。 */
    public static String toolTierName(int tier) {
        int t = Math.max(0, Math.min(TOOL_TIER_CN.length - 1, tier));
        return TOOL_TIER_CN[t] + "镐";
    }

    private static final String[] TIER_NAMES = {"木", "石", "墨铁"};

    private static void regTool(int id0, int id1, int id2, String key, String cn, int type, int baseTile,
                                float s0, float s1, float s2, float d0, float d1, float d2) {
        int[] ids = {id0, id1, id2};
        float[] sp = {s0, s1, s2};
        float[] dm = {d0, d1, d2};
        for (int t = 0; t < 3; t++) {
            regItem(ids[t], key + "_" + t, TIER_NAMES[t] + cn, baseTile + t, type, t, sp[t], dm[t], -1, 0, 0);
        }
    }

    /** Registers a non-placeable item in the shared hotbar id space (BlockDef gives it a name + icon tile). */
    private static void regItem(int id, String key, String name, int tile, int type, int tier,
                                float speed, float damage, int armorSlot, int armorPoints, int foodHeal) {
        BlockDef d = new BlockDef(id, key, name, tile, tile, tile, 0f, 0.3f, false, false, false, false);
        d.placeable = false; d.hidden = false;
        DEFS[id] = d; BY_KEY.put(key, id); ALL.add(d);
        OPAQUE[id] = d.solid && !d.liquid;
        ITEMS.put(id, new ItemDef(id, key, name, tile, type, tier, speed, damage, armorSlot, armorPoints, foodHeal));
    }

    public static ItemDef item(int id) { return ITEMS.get(id); }
    public static boolean isItem(int id) { return ITEMS.containsKey(id); }
    public static boolean isPlaceable(int id) {
        BlockDef d = def(id);
        return d != null && d.placeable && !d.hidden;
    }
    public static boolean isHidden(int id) { BlockDef d = def(id); return d != null && d.hidden; }

    private static BlockDef reg(int id, String key, String name, int top, int side, int bottom,
                            float lum, float hard, boolean solid, boolean liquid, boolean breakable) {
        BlockDef d = new BlockDef(id, key, name, top, side, bottom, lum, hard, solid, liquid, breakable, false);
        DEFS[id] = d; BY_KEY.put(key, id); ALL.add(d);
        OPAQUE[id] = d.solid && !d.liquid;
        return d;
    }

    /** Register a mod block. Prefers the id requested by a data mod (packed in spec), otherwise next free. */
    public static synchronized int registerMod(BlockSpec spec, String modId) {
        int id = -1;
        // spec.key may carry "modid:key"
        String key = spec.key;
        if (BY_KEY.containsKey(key)) return BY_KEY.get(key);
        // allow mods to encounter duplicate enable calls idempotently
        id = nextMod++;
        while (id < MAX_BLOCKS && DEFS[id] != null) id = nextMod++;
        if (id >= MAX_BLOCKS) throw new IllegalStateException("Too many blocks registered");
        int top = spec.topTile >= 0 ? spec.topTile : spec.tile;
        int bottom = spec.bottomTile >= 0 ? spec.bottomTile : spec.tile;
        BlockDef d = new BlockDef(id, key, spec.name, top, spec.tile, bottom, spec.luminance, spec.hardness,
                spec.solid, spec.liquid, spec.breakable, true);
        DEFS[id] = d; BY_KEY.put(key, id); ALL.add(d);
        OPAQUE[id] = d.solid && !d.liquid;
        return id;
    }

    public static BlockDef def(int id) {
        if (id <= 0 || id >= MAX_BLOCKS) return null;
        return DEFS[id];
    }

    public static int id(String key) {
        Integer v = BY_KEY.get(key);
        return v == null ? 0 : v;
    }

    public static boolean isOpaque(int id) {
        return id > 0 && id < MAX_BLOCKS && OPAQUE[id];
    }

    public static boolean isSolid(int id) { BlockDef d = def(id); return d != null && d.solid; }
    public static boolean isLiquid(int id) { BlockDef d = def(id); return d != null && d.liquid; }
    public static boolean isBreakable(int id) { BlockDef d = def(id); return d != null && d.breakable; }
    public static float lightOf(int id) { BlockDef d = def(id); return d == null ? 0f : d.luminance; }

    public static Array<BlockDef> all() { return ALL; }
    public static int count() { return ALL.size; }
}
