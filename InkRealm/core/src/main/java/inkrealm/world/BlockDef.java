package inkrealm.world;

public class BlockDef {
    public final int id;
    public final String key;
    public final String name;
    public final int topTile, sideTile, bottomTile;
    public final float luminance, hardness;
    public final boolean solid, liquid, breakable;
    public final boolean modded;
    /** False for icons-only items (tools, armour, ingots, food) that live in the same numeric id space. */
    public boolean placeable = true;
    /** Hidden helper states (lit signal lamp, closed switch) that should not clutter the creative palette. */
    public boolean hidden = false;
    /** 1.9.6: precomputed cold-white light hue (moon lantern / soul fire / bamboo glow); avoids per-frame toLowerCase(). */
    public final boolean coolLight;
    /** 1.10.8: per-face tile lookup { +X, -X, +Y, -Y, +Z, -Z }; avoids a virtual call per face in the mesher. */
    public final int[] faceTiles;

    public BlockDef(int id, String key, String name, int topTile, int sideTile, int bottomTile,
                    float luminance, float hardness, boolean solid, boolean liquid, boolean breakable, boolean modded) {
        this.id = id; this.key = key; this.name = name;
        this.topTile = topTile; this.sideTile = sideTile; this.bottomTile = bottomTile;
        this.luminance = luminance; this.hardness = hardness;
        this.solid = solid; this.liquid = liquid; this.breakable = breakable; this.modded = modded;
        String lk = key == null ? "" : key.toLowerCase(java.util.Locale.ROOT);
        this.coolLight = (name != null && name.contains("月")) || lk.contains("moon") || lk.contains("bamboo") || lk.contains("soul");
        this.faceTiles = new int[]{sideTile, sideTile, topTile, bottomTile, sideTile, sideTile};
    }

    public int tileForFace(int face) {
        if (face == 2) return topTile;
        if (face == 3) return bottomTile;
        return sideTile;
    }
}
