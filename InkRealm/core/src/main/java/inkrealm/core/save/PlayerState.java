package inkrealm.core.save;

import inkrealm.world.Blocks;

public class PlayerState {
    public float x, y, z;
    public float yaw = 0f, pitch = 0f; // degrees, camera convention
    public boolean hasPosition = false;
    public int selected = 0;
    public int[] hotbar = new int[9];
    public int[] counts = new int[9];
    public boolean flying = false;
    /** 1.3.0 survival vitals: health (100 max) and equipped armour items [helmet, chest, legs, boots]. */
    public float hp = 100f;
    public int[] armor = new int[4];
    /** 1.6.0: survival players receive 30 silver once for trading with villagers. */
    public boolean gotStarterSilver = false;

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
        return s;
    }

    public boolean isCreative() { return counts == null || creative; }
    public boolean creative = true;
}
