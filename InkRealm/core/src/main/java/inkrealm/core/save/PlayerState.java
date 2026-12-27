package inkrealm.core.save;

import inkrealm.world.Blocks;

public class PlayerState {
    public float x, y, z;
    public float yaw = 0f, pitch = 0f; // degrees, camera convention
    public boolean hasPosition = false;
    public int selected = 0;
    /** 1.10.13 MC 式行囊：0-8 为快捷栏，9-35 为 27 格背包（共 36 槽，旧存档 9 格由 GameScreen 自动扩容）。 */
    public int[] hotbar = new int[36];
    public int[] counts = new int[36];
    /** 1.10.13 武器逐格耐久（与 hotbar 同下标；0 表示非武器或已损毁）。 */
    public int[] durability = new int[36];
    /** 1.10.13 饱食度 0..20（吃熟食增加，充足时缓慢回血）与体力值 0..100。 */
    public float hunger = 20f;
    public float stamina = 100f;
    public boolean flying = false;
    /** 1.3.0 survival vitals: health (100 max) and equipped armour items [helmet, chest, legs, boots]. */
    public float hp = 100f;
    public int[] armor = new int[4];
    /** 1.10.14 跨位面传送：记录进入地府/天庭前在人间的位置，从返回门走出时回到原处。 */
    public boolean portalReturnSet = false;
    public float portalReturnX, portalReturnY, portalReturnZ;
    /** 1.6.0: survival players receive 30 silver once for trading with villagers. */
    public boolean gotStarterSilver = false;
    /** 1.10.19: bed respawn point set by sleeping; persisted with the world. */
    public boolean hasBedSpawn = false;
    public float bedSpawnX, bedSpawnY, bedSpawnZ;
    public int bedBlockX, bedBlockY, bedBlockZ;

    public static PlayerState creativeDefault() {
        PlayerState s = new PlayerState();
        int[] ids = {Blocks.GRASS, Blocks.PLANKS, Blocks.STONE_BRICKS, Blocks.LANTERN,
                Blocks.TUNGSTEN_BULB, Blocks.COPPER_WIRE, Blocks.CIRCUIT_BOARD, Blocks.SUNFLOWER, Blocks.INK_ROSE};
        for (int i = 0; i < 9; i++) { s.hotbar[i] = ids[i]; s.counts[i] = 0; }
        return s;
    }

    public static PlayerState survivalDefault() {
        PlayerState s = new PlayerState();
        int[] ids = {Blocks.WOOD_PICK, Blocks.WOOD_SWORD, Blocks.PLANKS, Blocks.STONE, Blocks.LOG, Blocks.LANTERN, Blocks.GRASS, Blocks.TORCH, 0};
        int[] cnt = {1, 1, 16, 14, 10, 6, 12, 6, 0};
        for (int i = 0; i < 9; i++) { s.hotbar[i] = ids[i]; s.counts[i] = cnt[i]; }
        s.durability[0] = 0;
        s.durability[1] = inkrealm.world.Crafting.maxDurability(Blocks.WOOD_SWORD);
        return s;
    }

    public boolean isCreative() { return counts == null || creative; }
    public boolean creative = true;
}
