package inkrealm.world;

import com.badlogic.gdx.graphics.Mesh;

/**
 * Chunk column: 16 x 428 x 16 blocks.
 * 1.9.0: world top raised to y = 128 (区块最高 128), bottom extends down to y = -300 where the
 * unbreakable bedrock floor sits (底层基岩约 300 格). Blocks use 16-bit ids (short[]).
 */
public class Chunk {
    public static final int SX = 16, SZ = 16;
    /** Absolute lowest block layer (bedrock). */
    public static final int MIN_Y = -300;
    /** Absolute exclusive top (highest placeable block is MAX_Y - 1 = 127). */
    public static final int MAX_Y = 128;
    /** Total vertical layers: MIN_Y .. MAX_Y-1 (428). */
    public static final int SY = MAX_Y - MIN_Y;
    public static final int VOLUME = SX * SY * SZ;
    public final int cx, cz;
    public final short[] blocks = new short[VOLUME];
    public final int[] surface = new int[SX * SZ];
    public volatile boolean generated = false;
    public volatile int version = 0;

    // GL resources, touched only on the render thread.
    public Mesh opaqueMesh, waterMesh;
    public boolean meshing = false;
    public boolean meshQueued = false;
    public int uploadedVersion = -1;
    public boolean meshDirty = true;

    public Chunk(int cx, int cz) { this.cx = cx; this.cz = cz; }

    /** Index into the chunk array for an absolute world y. */
    public static int index(int x, int y, int z) { return ((y - MIN_Y) * SZ + z) * SX + x; }

    public int get(int x, int y, int z) {
        if (x < 0 || x >= SX || z < 0 || z >= SZ || y < MIN_Y || y >= MAX_Y) return 0;
        return blocks[index(x, y, z)] & 0xFFFF;
    }

    public void set(int x, int y, int z, int id) {
        if (x < 0 || x >= SX || z < 0 || z >= SZ || y < MIN_Y || y >= MAX_Y) return;
        blocks[index(x, y, z)] = (short) id;
    }

    public void dispose() {
        if (opaqueMesh != null) { opaqueMesh.dispose(); opaqueMesh = null; }
        if (waterMesh != null) { waterMesh.dispose(); waterMesh = null; }
        uploadedVersion = -1;
    }
}