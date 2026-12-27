package inkrealm.world;

import com.badlogic.gdx.graphics.Mesh;

/**
 * Chunk column: 每个区块横向固定 16 x 16 格（SX=16, SZ=16，1 区块 = 256 格平面），纵向整列共 428 层。
 * 1.9.0: world top raised to y = 128 (区块最高 128), bottom extends down to y = -300 where the
 * unbreakable bedrock floor sits (底层基岩约 300 格). Blocks use 16-bit ids (short[]).
 */
public class Chunk {
    /** 1.10.18: 区块横向规格固定为 16×16（与 Minecraft Java 版一致），全工程坐标换算统一引用这里。 */
    public static final int SHIFT = 4;
    public static final int SX = 1 << SHIFT;          // 16
    public static final int SZ = 1 << SHIFT;          // 16
    public static final int MASK = SX - 1;            // 15
    public static final int AREA = SX * SZ;           // 256 格/层
    static {
        if (SX != 16 || SZ != 16) throw new AssertionError("区块规格必须为 16×16");
    }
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
    /** 1.9.7: y < ChunkMesher.DEEP_CUTOFF 的地下洞穴/矿层网格；地表视角不构建/不上传，仅进入地下时流式补齐。 */
    public Mesh deepMesh;
    /** Version for which the deep mesh was built; -1 = not built / already released. */
    public int deepVersion = -1;
    public boolean meshing = false;
    public boolean meshQueued = false;
    public int uploadedVersion = -1;
    public boolean meshDirty = true;

    /**
     * 1.9.5 性能：区块内发光方块（火把/灯笼/萤石等）的稀疏索引，渲染时只遍历这些条目而不再扫描整块 16×428×16。
     * 每条 long = (yRel << 24) | (lz << 20) | (lx << 16) | blockId；整体替换保证渲染线程读取一致。
     */
    public static final long[] NO_LIGHTS = new long[0];
    public volatile long[] lights = NO_LIGHTS;

    /** 重建本区块的发光方块索引（在区块生成完成或方块编辑后调用）。 */
    public void rebuildLightIndex() {
        int n = 0;
        long[] tmp = new long[24];
        final short[] b = blocks;
        for (int yRel = 0; yRel < SY; yRel++) {
            int base = yRel * 256;
            for (int c = 0; c < 256; c++) {
                int id = b[base + c] & 0xFFFF;
                if (id == 0) continue;
                BlockDef def = Blocks.def(id);
                if (def == null || def.luminance <= 0.5f) continue;
                if (n == tmp.length) {
                    long[] bigger = new long[tmp.length * 2];
                    System.arraycopy(tmp, 0, bigger, 0, n);
                    tmp = bigger;
                }
                tmp[n++] = ((long) yRel << 24) | ((long) (c >> 4) << 20) | ((long) (c & 15) << 16) | (id & 0xFFFFL);
            }
        }
        if (n == 0) { lights = NO_LIGHTS; return; }
        long[] out = new long[n];
        System.arraycopy(tmp, 0, out, 0, n);
        lights = out;
    }

    /**
     * 1.9.7: 方块编辑时增量更新单格光源索引（放置/破坏火把不再扫描整块 16×428×16 = 109,568 格）。
     * newId &lt;= 0 表示该格不再发光；整体替换数组保证渲染线程读取一致。
     */
    public void updateLightIndex(int lx, int y, int lz, int newId) {
        long tag = ((long) (y - MIN_Y) << 24) | ((long) lz << 20) | ((long) lx << 16);
        long[] old = lights;
        int n = old.length;
        int keep = 0;
        for (int i = 0; i < n; i++) if ((old[i] & ~0xFFFFL) != tag) keep++;
        if (keep == 0 && newId <= 0) { lights = NO_LIGHTS; return; }
        int outN = keep + (newId > 0 ? 1 : 0);
        long[] out = new long[outN];
        int m = 0;
        for (int i = 0; i < n; i++) {
            long e = old[i];
            if ((e & ~0xFFFFL) != tag) out[m++] = e;
        }
        if (newId > 0) out[m++] = tag | (newId & 0xFFFFL);
        lights = out;
    }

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
        if (deepMesh != null) { deepMesh.dispose(); deepMesh = null; }
        uploadedVersion = -1;
    }
}