package inkrealm.sdk;

/** Declarative block definition shared by desktop JVM mods and Android data mods. */
public class BlockSpec {
    public String key;
    public String name;
    /** Tile index in the built-in 8x8 ink texture atlas (mods should use 24..31). */
    public int tile = 24;
    public int topTile = -1;
    public int bottomTile = -1;
    /** 0..1, controls glow in the ink shader. */
    public float luminance = 0f;
    public float hardness = 0.6f;
    public boolean solid = true;
    public boolean liquid = false;
    public boolean breakable = true;

    public BlockSpec() {}

    public BlockSpec(String key, String name, int tile) {
        this.key = key;
        this.name = name;
        this.tile = tile;
    }

    public BlockSpec top(int t) { this.topTile = t; return this; }
    public BlockSpec bottom(int t) { this.bottomTile = t; return this; }
    public BlockSpec glow(float v) { this.luminance = v; return this; }
    public BlockSpec hard(float v) { this.hardness = v; return this; }
}
