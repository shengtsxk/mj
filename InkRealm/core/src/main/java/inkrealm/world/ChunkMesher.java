package inkrealm.world;

import java.util.Arrays;

/** Builds culled, ambient-occluded vertex arrays. Thread-safe: works only on snapshots. */
public final class ChunkMesher {
    public static final int FLOATS_PER_VERTEX = 9; // pos3, uv2, color4 (rgb shade, a emission)
    private static final int SNAP = 18;
    private static final int SNAP2 = SNAP * SNAP;
    /** 1.9.2 Android: lighter 3D prop/crop geometry (still real cuboids, just fewer hidden/duplicate parts). */
    public static volatile boolean liteProps = false;
    /**
     * 1.9.7: below this world Y is deep cave/mining geometry. Surface terrain tops sit at y=27..99, so everything
     * below y=0 (~80% of a chunk's vertices) is only visible once the player digs into / falls into a cave.
     * Surface builds skip those layers completely; underground builds split them into a separate deep mesh.
     */
    public static final float DEEP_CUTOFF = 0f;
    private static final float[][] CROP_STEMS = {{0.46f, 0.46f}, {0.52f, 0.50f}, {0.43f, 0.56f}};

    // Face order: +X, -X, +Y, -Y, +Z, -Z
    private static final int[] NX = { 1, -1, 0, 0, 0, 0};
    private static final int[] NY = { 0, 0, 1, -1, 0, 0};
    private static final int[] NZ = { 0, 0, 0, 0, 1, -1};
    private static final int[] UX = { 0, 0, 1, 1, 1, -1};
    private static final int[] UY = { 0, 0, 0, 0, 0, 0};
    private static final int[] UZ = {-1, 1, 0, 0, 0, 0};
    private static final int[] VX = { 0, 0, 0, 0, 0, 0};
    private static final int[] VY = { 1, 1, 0, 0, 1, 1};
    private static final int[] VZ = { 0, 0, -1, 1, 0, 0};
    private static final int[] BX = { 1, 0, 0, 0, 0, 1};
    private static final int[] BY = { 0, 0, 1, 0, 0, 0};
    private static final int[] BZ = { 1, 0, 1, 0, 1, 0};
    private static final float[] SHADE = { 0.86f, 0.72f, 1.0f, 0.56f, 0.92f, 0.78f};
    private static final int[] VA = {-1, 1, 1, -1};
    private static final int[] VB = {-1, -1, 1, 1};
    private static final float[] AO = {0.50f, 0.68f, 0.84f, 1.0f};
    private static final int[] QUAD = {0, 1, 2, 2, 3, 0};
    // 1.10.5: per-face / per-corner constants hoisted out of the inner loop. FACE_OFF is the snapshot index
    // delta to the face-adjacent cell; AO_D1/D2/DC are the index deltas to the three AO occluder cells;
    // CDX/CDY/CDZ are the corner offsets from the block origin (replacing per-corner ternaries).
    private static final int[] FACE_OFF = new int[6];
    private static final int[][] AO_D1 = new int[6][4], AO_D2 = new int[6][4], AO_DC = new int[6][4];
    private static final float[][] CDX = new float[6][4], CDY = new float[6][4], CDZ = new float[6][4];
    /** 1.10.10: exact per-id seed part of Noise.hash2(x+cx*16, z+cz*16+y*131, id*17+5). */
    private static final int HASH_C1 = 374761393, HASH_C2 = 668265263, HASH_C3 = 1274126177;
    private static final int[] HASH_ID = new int[Blocks.MAX_BLOCKS];
    /** 1.10.10: 1-byte prop kind per block id so normal cubes skip the torch/bed/campfire/... compare chain. */
    private static final byte[] SPECIAL_KIND = new byte[Blocks.MAX_BLOCKS];
    /** 1.10.8: precomputed atlas UV per tile index (col * 1/8 + inset etc.); removes 2 integer divisions per face. */
    private static final int TILE_UV_MAX = 1024;
    private static final float[] TILE_U0 = new float[TILE_UV_MAX], TILE_U1 = new float[TILE_UV_MAX];
    private static final float[] TILE_VT = new float[TILE_UV_MAX], TILE_VB = new float[TILE_UV_MAX];
    static {
        final float txt0 = 1f / Blocks.ATLAS_COLS, tvt0 = 1f / Blocks.ATLAS_ROWS, ins0 = 0.0012f;
        for (int t = 0; t < TILE_UV_MAX; t++) {
            int col = t % Blocks.ATLAS_COLS, row = (t / Blocks.ATLAS_COLS) % Blocks.ATLAS_ROWS;
            TILE_U0[t] = col * txt0 + ins0; TILE_U1[t] = (col + 1) * txt0 - ins0;
            TILE_VT[t] = row * tvt0 + ins0; TILE_VB[t] = (row + 1) * tvt0 - ins0;
        }
        for (int i = 0; i < HASH_ID.length; i++) HASH_ID[i] = (i * 17 + 5) * HASH_C3;
        SPECIAL_KIND[Blocks.TORCH] = 1;
        SPECIAL_KIND[Blocks.BED] = 2;
        SPECIAL_KIND[Blocks.CAMPFIRE] = 3;
        SPECIAL_KIND[Blocks.PRESSURE_PLATE] = 4;
        SPECIAL_KIND[Blocks.SIGN_LARGE] = 5;
        SPECIAL_KIND[Blocks.SIGN_SMALL] = 5;
        SPECIAL_KIND[Blocks.SUNFLOWER] = 6;
        SPECIAL_KIND[Blocks.INK_ROSE] = 7;
        SPECIAL_KIND[Blocks.ORCHID_POT] = 8;
        for (int f = 0; f < 6; f++) {
            FACE_OFF[f] = NX[f] + NY[f] * SNAP2 + NZ[f] * SNAP;
            for (int vi = 0; vi < 4; vi++) {
                int a = VA[vi], b = VB[vi];
                int d1 = a * (UX[f] + UY[f] * SNAP2 + UZ[f] * SNAP);
                int d2 = b * (VX[f] + VY[f] * SNAP2 + VZ[f] * SNAP);
                AO_D1[f][vi] = d1; AO_D2[f][vi] = d2; AO_DC[f][vi] = d1 + d2;
                CDX[f][vi] = BX[f] + (a > 0 ? UX[f] : 0) + (b > 0 ? VX[f] : 0);
                CDY[f][vi] = BY[f] + (a > 0 ? UY[f] : 0) + (b > 0 ? VY[f] : 0);
                CDZ[f][vi] = BZ[f] + (a > 0 ? UZ[f] : 0) + (b > 0 ? VZ[f] : 0);
            }
        }
    }

    public static final class MeshData {
        public final int cx, cz, version;
        public final float[] opaque, water, deep;
        /** True when this build included the underground layers (deep may still be null if the chunk has no caves). */
        public final boolean builtDeep;
        public MeshData(int cx, int cz, int version, float[] opaque, float[] water, float[] deep, boolean builtDeep) {
            this.cx = cx; this.cz = cz; this.version = version; this.opaque = opaque; this.water = water; this.deep = deep; this.builtDeep = builtDeep;
        }
    }

    private static final class Builder {
        float[] a;
        int n = 0; // floats used
        Builder(int capFloats) { a = new float[capFloats]; }
        void ensure(int more) {
            if (n + more > a.length) a = Arrays.copyOf(a, Math.max(a.length * 2, n + more));
        }
        int vertex(float x, float y, float z, float u, float v, float r, float g, float b, float e) {
            ensure(FLOATS_PER_VERTEX);
            a[n++] = x; a[n++] = y; a[n++] = z; a[n++] = u; a[n++] = v;
            a[n++] = r; a[n++] = g; a[n++] = b; a[n++] = e;
            return n;
        }
        float[] trim() { return n == 0 ? null : Arrays.copyOf(a, n); }
    }

    // 1.9.7 Android: reuse mesh-thread scratch buffers across chunk builds. Previously every chunk allocated
    // a 4096-vertex Builder and doubled/copied it ~6 times up to ~2x final size -> ~10MB of garbage per remesh.
    private static final ThreadLocal<Builder> OP_SCRATCH = ThreadLocal.withInitial(() -> new Builder(24576 * 9));
    private static final ThreadLocal<Builder> WA_SCRATCH = ThreadLocal.withInitial(() -> new Builder(2048 * 9));
    /** 1.9.9: per-thread scratch for one cube face: [0..3] baked vertex shade, [4..15] xyz of the 4 corners. */
    private static final ThreadLocal<float[]> FACE_TMP = ThreadLocal.withInitial(() -> new float[16]);

    private ChunkMesher() {}

    /** 1.9.10: x/z always lie in [-1..16] (18x18 padded grid) for every caller, so only the y bounds can fail. */
    private static int snapAt(short[] snap, int x, int yi, int z) {
        if (yi < 0 || yi >= Chunk.SY) return 0;
        return snap[yi * SNAP2 + (z + 1) * SNAP + x + 1] & 0xFFFF;
    }

    private static boolean occl(short[] snap, int x, int yi, int z) {
        return Blocks.OPAQUE[snapAt(snap, x, yi, z)];
    }

    /** snap must be 18 x SY x 18 (16-bit ids), ordered (yi * 18 + (z+1)) * 18 + (x+1). */
    public static MeshData build(short[] snap, int cx, int cz, int version) {
        return build(snap, cx, cz, version, true);
    }

    /**
     * 1.9.7: withDeep=false builds only y >= DEEP_CUTOFF (surface/above-ground view). It skips ~80% of solid
     * layers, making background remeshing much faster and keeping the huge underground vertex data off mobile RAM.
     */
    public static MeshData build(short[] snap, int cx, int cz, int version, boolean withDeep) {
        Builder op = OP_SCRATCH.get(); op.n = 0;
        Builder wa = WA_SCRATCH.get(); wa.n = 0;
        final float[] ftmp = FACE_TMP.get();
        final float worldOx = cx * Chunk.SX, worldOz = cz * Chunk.SZ;
        final float txt = 1f / Blocks.ATLAS_COLS;
        final float tvt = 1f / Blocks.ATLAS_ROWS;
        final float inset = 0.0012f;
        final boolean[] opq = Blocks.OPAQUE;
        // 1.10.10: hoist the world x / z terms of the per-block paint variation hash. As x advances the hash
        // grows by HASH_C1, so the hot x loop replaces two integer multiplies with one add (same mod-2^32 math).
        final int hashWx = (cx * Chunk.SX) * HASH_C1;
        final int yHashStep = 131 * HASH_C2;

        // 1.10.6: vertices are emitted layer by layer in ascending y. Blocks at y<=-2 always produce vertex.y<0
        // (deep) and blocks at y>=0 always produce vertex.y>=0 (surface); only the single layer y==-1 can mix
        // (its top faces sit at y=0.0). Remember where those two layers start so the deep/surface split only
        // scans that one layer instead of every vertex in the chunk.
        int minus1Start = -1, zeroStart = -1;
        for (int yi = 0; yi < Chunk.SY; yi++) {
            final int y = yi + Chunk.MIN_Y;
            if (!withDeep && y < DEEP_CUTOFF) continue;
            final int hashY = y * yHashStep;
            if (withDeep) {
                if (y == -1) minus1Start = op.n;
                else if (y == 0) zeroStart = op.n;
            }
            // 1.9.10: rows are contiguous in the 18x428x18 snapshot; inner layers can index neighbours directly
            // (idx +/- 1, +/- SNAP, +/- SNAP2) with no bounds checks or index multiplies - 300 buried rock
            // layers per column no longer pay 7 snapAt() calls each.
            final boolean innerY = yi > 0 && yi < Chunk.SY - 1;
            for (int z = 0; z < Chunk.SZ; z++) {
                final int rowBase = (yi * SNAP + (z + 1)) * SNAP + 1;
                final int hashZ = hashWx + (z + cz * Chunk.SZ) * HASH_C2 + hashY;
                for (int x = 0; x < Chunk.SX; x++) {
                    final int idx = rowBase + x;
                    int id = snap[idx] & 0xFFFF;
                    if (id == 0) continue;
                    // 1.10.2: reject fully buried opaque cubes BEFORE any BlockDef lookup or special-shape dispatch.
                    // Every special-shape block (torch/bed/campfire/signs/plants/crops) is non-opaque, so this is
                    // bit-identical; deep rock layers (~70% of a chunk) now cost 1 array load + 6 table lookups per cell.
                    if (opq[id]) {
                        boolean buried;
                        if (innerY) {
                            buried = opq[snap[idx + 1] & 0xFFFF] && opq[snap[idx - 1] & 0xFFFF]
                                    && opq[snap[idx + SNAP2] & 0xFFFF] && opq[snap[idx - SNAP2] & 0xFFFF]
                                    && opq[snap[idx + SNAP] & 0xFFFF] && opq[snap[idx - SNAP] & 0xFFFF];
                        } else {
                            buried = opq[snapAt(snap, x + 1, yi, z)] && opq[snapAt(snap, x - 1, yi, z)]
                                    && opq[snapAt(snap, x, yi + 1, z)] && opq[snapAt(snap, x, yi - 1, z)]
                                    && opq[snapAt(snap, x, yi, z + 1)] && opq[snapAt(snap, x, yi, z - 1)];
                        }
                        if (buried) continue;
                    }
                    BlockDef def = Blocks.def(id);
                    if (def == null) continue;
                    if (def.liquid) {
                        for (int f = 0; f < 6; f++) {
                            int nb = innerY ? (snap[idx + NX[f] + NY[f] * SNAP2 + NZ[f] * SNAP] & 0xFFFF)
                                    : snapAt(snap, x + NX[f], yi + NY[f], z + NZ[f]);
                            if (nb != 0) continue; // water only shows against air
                            emitWater(wa, def, x, y, z, f, txt, tvt, inset, worldOx, worldOz);
                        }
                        continue;
                    }
                    int kind = SPECIAL_KIND[id];
                    if (kind != 0) switch (kind) {
                    case 1: {
                        // 1.9.2: fully volumetric 3D torch — stone foot, timber shaft, iron bands, brazier cup and a 3D flame crown
                        emitBox(op, x, y, z, worldOx, worldOz, 0.33f, 0.67f, 0.00f, 0.12f, 0.33f, 0.67f, 3, 0.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.41f, 0.59f, 0.08f, 0.60f, 0.41f, 0.59f, 5, 0.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.36f, 0.64f, 0.18f, 0.29f, 0.36f, 0.64f, 128, 0.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.35f, 0.65f, 0.55f, 0.69f, 0.35f, 0.65f, 128, 0.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.30f, 0.70f, 0.66f, 0.84f, 0.30f, 0.70f, 12, 0.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.26f, 0.74f, 0.80f, 1.00f, 0.26f, 0.74f, def.topTile, 1.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.38f, 0.62f, 0.98f, 1.16f, 0.38f, 0.62f, def.topTile, 1.0f);
                        // four chunky 3D flame petals around the crown (real volume on every axis, never billboard sheets)
                        emitBox(op, x, y, z, worldOx, worldOz, 0.16f, 0.27f, 0.82f, 0.98f, 0.39f, 0.61f, def.topTile, 1.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.73f, 0.84f, 0.82f, 0.98f, 0.39f, 0.61f, def.topTile, 1.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.39f, 0.61f, 0.82f, 0.98f, 0.16f, 0.27f, def.topTile, 1.0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.39f, 0.61f, 0.82f, 0.98f, 0.73f, 0.84f, def.topTile, 1.0f);
                        continue;
                    }
                    case 2: {
                        // 1.9.2: genuine 3D bed — four legs, timber frame, mattress, pillow and folded blanket
                        emitBox(op, x, y, z, worldOx, worldOz, 0.08f, 0.18f, 0.00f, 0.16f, 0.08f, 0.18f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.82f, 0.92f, 0.00f, 0.16f, 0.08f, 0.18f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.08f, 0.18f, 0.00f, 0.16f, 0.82f, 0.92f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.82f, 0.92f, 0.00f, 0.16f, 0.82f, 0.92f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.05f, 0.95f, 0.16f, 0.28f, 0.05f, 0.95f, 14, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.10f, 0.90f, 0.28f, 0.42f, 0.08f, 0.92f, 28, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.18f, 0.82f, 0.42f, 0.52f, 0.10f, 0.32f, 28, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.10f, 0.90f, 0.42f, 0.48f, 0.34f, 0.92f, 21, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.10f, 0.90f, 0.48f, 0.50f, 0.80f, 0.92f, 21, 0f);
                        continue;
                    }
                    case 3: {
                        // 1.9.2: 3D log teepee + stone ring + stacked ember/flame volumes
                        emitBox(op, x, y, z, worldOx, worldOz, 0.08f, 0.92f, 0.00f, 0.13f, 0.32f, 0.46f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.08f, 0.92f, 0.00f, 0.13f, 0.54f, 0.68f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.34f, 0.48f, 0.12f, 0.25f, 0.08f, 0.92f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.54f, 0.68f, 0.12f, 0.25f, 0.08f, 0.92f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.20f, 0.36f, 0.00f, 0.20f, 0.20f, 0.36f, 3, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.64f, 0.80f, 0.00f, 0.20f, 0.64f, 0.80f, 3, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.36f, 0.64f, 0.20f, 0.42f, 0.36f, 0.64f, 123, 1f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.42f, 0.58f, 0.42f, 0.62f, 0.42f, 0.58f, 123, 1f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.47f, 0.53f, 0.62f, 0.78f, 0.47f, 0.53f, def.topTile, 1f);
                        continue;
                    }
                    case 4: {
                        emitBox(op, x, y, z, worldOx, worldOz, 0.06f, 0.94f, 0.00f, 0.10f, 0.06f, 0.94f, def.topTile, def.luminance);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.16f, 0.84f, 0.10f, 0.13f, 0.16f, 0.84f, def.topTile, def.luminance);
                        continue;
                    }
                    case 5: {
                        // 1.9.2: 3D wooden signboard (post + thick board + top cap + foot)
                        boolean lg = id == Blocks.SIGN_LARGE;
                        float bx0 = lg ? 0.05f : 0.14f, bx1 = lg ? 0.95f : 0.86f;
                        float by0 = lg ? 0.48f : 0.56f, by1 = lg ? 0.94f : 0.90f;
                        emitBox(op, x, y, z, worldOx, worldOz, 0.20f, 0.80f, 0.00f, 0.08f, 0.20f, 0.80f, 15, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.44f, 0.56f, 0.06f, by0 + 0.06f, 0.44f, 0.56f, 5, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, bx0, bx1, by0, by1, 0.38f, 0.50f, def.topTile, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.44f, 0.56f, 0.06f, 0.14f, 0.38f, 0.50f, 15, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, bx0 + 0.04f, bx1 - 0.04f, by1, by1 + 0.05f, 0.34f, 0.54f, 19, 0f);
                        continue;
                    }
                    case 6: {
                        // 1.9.2: 3D voxel sunflower — stem, leaves and a thick layered bloom
                        emitBox(op, x, y, z, worldOx, worldOz, 0.45f, 0.55f, 0.00f, 0.72f, 0.45f, 0.55f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.16f, 0.45f, 0.28f, 0.36f, 0.44f, 0.56f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.55f, 0.84f, 0.42f, 0.50f, 0.44f, 0.56f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.30f, 0.70f, 0.68f, 0.90f, 0.30f, 0.70f, def.topTile, 0.08f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.22f, 0.30f, 0.72f, 0.86f, 0.42f, 0.58f, def.topTile, 0.08f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.70f, 0.78f, 0.72f, 0.86f, 0.42f, 0.58f, def.topTile, 0.08f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.42f, 0.58f, 0.90f, 0.98f, 0.24f, 0.38f, def.topTile, 0.08f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.42f, 0.58f, 0.90f, 0.98f, 0.62f, 0.76f, def.topTile, 0.08f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.43f, 0.57f, 0.72f, 0.86f, 0.26f, 0.74f, 130, 0.06f);
                        continue;
                    }
                    case 7: {
                        emitBox(op, x, y, z, worldOx, worldOz, 0.45f, 0.55f, 0.00f, 0.66f, 0.45f, 0.55f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.20f, 0.45f, 0.26f, 0.34f, 0.44f, 0.56f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.55f, 0.80f, 0.38f, 0.46f, 0.44f, 0.56f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.30f, 0.70f, 0.62f, 0.84f, 0.30f, 0.70f, def.topTile, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.24f, 0.32f, 0.68f, 0.80f, 0.40f, 0.60f, def.topTile, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.68f, 0.76f, 0.68f, 0.80f, 0.40f, 0.60f, def.topTile, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.40f, 0.60f, 0.80f, 0.90f, 0.34f, 0.66f, def.topTile, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.42f, 0.58f, 0.63f, 0.75f, 0.28f, 0.72f, 21, 0f);
                        continue;
                    }
                    case 8: {
                        emitBox(op, x, y, z, worldOx, worldOz, 0.18f, 0.82f, 0.00f, 0.08f, 0.18f, 0.82f, 3, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.16f, 0.84f, 0.08f, 0.34f, 0.16f, 0.84f, 12, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.12f, 0.88f, 0.34f, 0.42f, 0.12f, 0.88f, 23, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.20f, 0.80f, 0.42f, 0.46f, 0.20f, 0.80f, 2, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.44f, 0.56f, 0.46f, 0.86f, 0.44f, 0.56f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.24f, 0.44f, 0.58f, 0.66f, 0.42f, 0.58f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.56f, 0.80f, 0.68f, 0.76f, 0.42f, 0.58f, 7, 0f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.32f, 0.68f, 0.82f, 0.98f, 0.32f, 0.68f, def.topTile, 0.04f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.24f, 0.34f, 0.86f, 0.98f, 0.44f, 0.56f, def.topTile, 0.04f);
                        emitBox(op, x, y, z, worldOx, worldOz, 0.66f, 0.76f, 0.86f, 0.98f, 0.44f, 0.56f, def.topTile, 0.04f);
                        continue;
                    }
                    }
                    if (id >= Blocks.WHEAT_0 && id <= Blocks.POTATO_2) {
                        // 1.9.2: 3D voxel crops (stalks, leaves, grain heads/tubers) — crossed paper planes removed
                        emitCrop3D(op, def, id, x, y, z, worldOx, worldOz);
                        continue;
                    }
                    // 1.10.10: bit-identical to Noise.hash2(x+cx*16, z+cz*16+y*131, id*17+5).
                    int h = hashZ + x * HASH_C1 + HASH_ID[id];
                    h = (h ^ (h >>> 13)) * HASH_C3;
                    h = h ^ (h >>> 16);
                    float vary = 0.94f + 0.06f * ((h & 0x7fffffff) / (float) 0x7fffffff);
                    final float em = def.luminance;
                    final boolean flat = em >= 0.5f;
                    final int[] faceTiles = def.faceTiles;
                    for (int f = 0; f < 6; f++) {
                        int nIdx = innerY ? idx + FACE_OFF[f] : 0;
                        int nb = innerY ? (snap[nIdx] & 0xFFFF)
                                : snapAt(snap, x + NX[f], yi + NY[f], z + NZ[f]);
                        if (opq[nb]) continue;
                        int tile = faceTiles[f];
                        float u0 = TILE_U0[tile], u1 = TILE_U1[tile];
                        float vt = TILE_VT[tile], vb = TILE_VB[tile];
                        float shade = SHADE[f];
                        float[] cdx = CDX[f], cdy = CDY[f], cdz = CDZ[f];
                        // 1.10.5: AO neighbour cells are read straight from the snapshot with precomputed index
                        // deltas for inner layers (y in 1..SY-2 always keeps yi+/-1 in range). Previously each of
                        // the 12 AO lookups per face went through non-inlined occl()->snapAt() with a y bounds
                        // check and index multiplies. Output is bit-identical to 1.10.4.
                        if (!flat && innerY) {
                            // 1.10.8: side-1 only depends on the U corner (2 unique values for the 4 corners),
                            // side-2 only on V (2 unique): 8 table reads per face instead of 12 (bit-identical).
                            int[] d1a = AO_D1[f], d2a = AO_D2[f], dca = AO_DC[f];
                            boolean su0 = opq[snap[nIdx + d1a[0]] & 0xFFFF];
                            boolean su1 = opq[snap[nIdx + d1a[1]] & 0xFFFF];
                            boolean sv0 = opq[snap[nIdx + d2a[0]] & 0xFFFF];
                            boolean sv1 = opq[snap[nIdx + d2a[2]] & 0xFFFF];
                            boolean c;
                            int lvl;
                            c = opq[snap[nIdx + dca[0]] & 0xFFFF];
                            lvl = (su0 && sv0) ? 0 : 3 - ((su0 ? 1 : 0) + (sv0 ? 1 : 0) + (c ? 1 : 0));
                            ftmp[4] = x + cdx[0] + worldOx; ftmp[5] = y + cdy[0]; ftmp[6] = z + cdz[0] + worldOz;
                            ftmp[0] = shade * vary * AO[lvl];
                            c = opq[snap[nIdx + dca[1]] & 0xFFFF];
                            lvl = (su1 && sv0) ? 0 : 3 - ((su1 ? 1 : 0) + (sv0 ? 1 : 0) + (c ? 1 : 0));
                            ftmp[7] = x + cdx[1] + worldOx; ftmp[8] = y + cdy[1]; ftmp[9] = z + cdz[1] + worldOz;
                            ftmp[1] = shade * vary * AO[lvl];
                            c = opq[snap[nIdx + dca[2]] & 0xFFFF];
                            lvl = (su1 && sv1) ? 0 : 3 - ((su1 ? 1 : 0) + (sv1 ? 1 : 0) + (c ? 1 : 0));
                            ftmp[10] = x + cdx[2] + worldOx; ftmp[11] = y + cdy[2]; ftmp[12] = z + cdz[2] + worldOz;
                            ftmp[2] = shade * vary * AO[lvl];
                            c = opq[snap[nIdx + dca[3]] & 0xFFFF];
                            lvl = (su0 && sv1) ? 0 : 3 - ((su0 ? 1 : 0) + (sv1 ? 1 : 0) + (c ? 1 : 0));
                            ftmp[13] = x + cdx[3] + worldOx; ftmp[14] = y + cdy[3]; ftmp[15] = z + cdz[3] + worldOz;
                            ftmp[3] = shade * vary * AO[lvl];
                        } else {
                            int nx = x + NX[f], nyi = yi + NY[f], nz = z + NZ[f];
                            for (int vi = 0; vi < 4; vi++) {
                                int a = VA[vi], b = VB[vi];
                                float sc = 1f;
                                if (!flat) {
                                    int ux = UX[f], uy = UY[f], uz = UZ[f], vx = VX[f], vy = VY[f], vz = VZ[f];
                                    boolean s1 = occl(snap, nx + a * ux, nyi + a * uy, nz + a * uz);
                                    boolean s2 = occl(snap, nx + b * vx, nyi + b * vy, nz + b * vz);
                                    boolean c = occl(snap, nx + a * ux + b * vx, nyi + a * uy + b * vy, nz + a * uz + b * vz);
                                    int lvl = (s1 && s2) ? 0 : 3 - ((s1 ? 1 : 0) + (s2 ? 1 : 0) + (c ? 1 : 0));
                                    sc = shade * vary * AO[lvl];
                                }
                                int pi = 4 + vi * 3;
                                ftmp[pi] = x + cdx[vi] + worldOx;
                                ftmp[pi + 1] = y + cdy[vi];
                                ftmp[pi + 2] = z + cdz[vi] + worldOz;
                                ftmp[vi] = sc;
                            }
                        }
                        // 1.10.5: one capacity check for the whole quad instead of six, then direct writes.
                        if (op.n + FLOATS_PER_VERTEX * 6 > op.a.length) op.ensure(FLOATS_PER_VERTEX * 6);
                        float[] oa = op.a;
                        int on = op.n;
                        // 1.10.8: unrolled 6-vertex emission (quad corners 0,1,2,2,3,0) - no QUAD[] indirection,
                        // no uu/vv ternaries, single-pass sequential float writes.
                        float sc;
                        sc = ftmp[0];
                        oa[on] = ftmp[4]; oa[on + 1] = ftmp[5]; oa[on + 2] = ftmp[6]; oa[on + 3] = u0; oa[on + 4] = vb;
                        oa[on + 5] = sc; oa[on + 6] = sc; oa[on + 7] = sc; oa[on + 8] = em; on += 9;
                        sc = ftmp[1];
                        oa[on] = ftmp[7]; oa[on + 1] = ftmp[8]; oa[on + 2] = ftmp[9]; oa[on + 3] = u1; oa[on + 4] = vb;
                        oa[on + 5] = sc; oa[on + 6] = sc; oa[on + 7] = sc; oa[on + 8] = em; on += 9;
                        sc = ftmp[2];
                        oa[on] = ftmp[10]; oa[on + 1] = ftmp[11]; oa[on + 2] = ftmp[12]; oa[on + 3] = u1; oa[on + 4] = vt;
                        oa[on + 5] = sc; oa[on + 6] = sc; oa[on + 7] = sc; oa[on + 8] = em; on += 9;
                        oa[on] = ftmp[10]; oa[on + 1] = ftmp[11]; oa[on + 2] = ftmp[12]; oa[on + 3] = u1; oa[on + 4] = vt;
                        oa[on + 5] = sc; oa[on + 6] = sc; oa[on + 7] = sc; oa[on + 8] = em; on += 9;
                        sc = ftmp[3];
                        oa[on] = ftmp[13]; oa[on + 1] = ftmp[14]; oa[on + 2] = ftmp[15]; oa[on + 3] = u0; oa[on + 4] = vt;
                        oa[on + 5] = sc; oa[on + 6] = sc; oa[on + 7] = sc; oa[on + 8] = em; on += 9;
                        sc = ftmp[0];
                        oa[on] = ftmp[4]; oa[on + 1] = ftmp[5]; oa[on + 2] = ftmp[6]; oa[on + 3] = u0; oa[on + 4] = vb;
                        oa[on + 5] = sc; oa[on + 6] = sc; oa[on + 7] = sc; oa[on + 8] = em; on += 9;
                        op.n = on;
                    }
                }
            }
        }
        float[] opa = op.trim();
        float[] deep = null;
        if (withDeep && opa != null) {
            int totalV = opa.length / 9;
            if (minus1Start < 0) minus1Start = 0;
            if (zeroStart < 0) zeroStart = minus1Start;
            // Only [minus1Start, zeroStart) (the y==-1 layer) can mix deep and surface vertices.
            int mixedDeep = 0;
            for (int i = minus1Start; i < zeroStart; i += 9) if (opa[i + 1] < DEEP_CUTOFF) mixedDeep++;
            int dV = (minus1Start / 9) + mixedDeep;
            if (dV == totalV) { deep = opa; opa = null; }
            else if (dV > 0) {
                float[] surf = new float[(totalV - dV) * 9];
                deep = new float[dV * 9];
                if (minus1Start > 0) System.arraycopy(opa, 0, deep, 0, minus1Start);
                int si = 0, di = minus1Start;
                for (int i = minus1Start; i < zeroStart; i += 9) {
                    if (opa[i + 1] < DEEP_CUTOFF) { System.arraycopy(opa, i, deep, di, 9); di += 9; }
                    else { System.arraycopy(opa, i, surf, si, 9); si += 9; }
                }
                if (zeroStart < opa.length) System.arraycopy(opa, zeroStart, surf, si, opa.length - zeroStart);
                opa = surf;
            }
        }
        return new MeshData(cx, cz, version, opa, wa.trim(), deep, withDeep);
    }

    private static int uxFor(int f) { return UX[f]; }
    private static int uyFor(int f) { return UY[f]; }
    private static int uzFor(int f) { return UZ[f]; }
    private static int vxFor(int f) { return VX[f]; }
    private static int vyFor(int f) { return VY[f]; }
    private static int vzFor(int f) { return VZ[f]; }

    /** Two crossed quads (double-sided) for cut-out crop sprites; uses the block's top tile. */

    /** Emits a textured cuboid inside one block cell (used for 3D torches and thin props). */
    private static void emitBox(Builder op, int x, int y, int z, float worldOx, float worldOz,
                                float x0, float x1, float y0, float y1, float z0, float z1, int tile, float em) {
        float txt = 1f / Blocks.ATLAS_COLS, tvt = 1f / Blocks.ATLAS_ROWS, inset = 0.0012f;
        int col = tile % Blocks.ATLAS_COLS, row = (tile / Blocks.ATLAS_COLS) % Blocks.ATLAS_ROWS;
        float u0 = col * txt + inset, u1 = (col + 1) * txt - inset;
        float vt = row * tvt + inset, vb = (row + 1) * tvt - inset;
        for (int f = 0; f < 6; f++) {
            if (liteProps && f == 3) continue; // prop undersides sit on the ground and are never visible on phones
            float shade = em > 0.5f ? 1f : SHADE[f];
            for (int q = 0; q < 6; q++) {
                int vi = QUAD[q];
                int a = VA[vi], b = VB[vi];
                float offU = a > 0 ? 1f : 0f, offV = b > 0 ? 1f : 0f;
                float px = (f < 2) ? (f == 0 ? x1 : x0) : (x0 + (x1 - x0) * offU);
                float py = (f == 2) ? y1 : (f == 3 ? y0 : y0 + (y1 - y0) * offV);
                float pz = (f >= 4) ? (f == 4 ? z1 : z0) : (z0 + (z1 - z0) * offU);
                if (f == 0 || f == 1) { py = y0 + (y1 - y0) * offV; pz = z0 + (z1 - z0) * offU; }
                if (f == 2 || f == 3) { px = x0 + (x1 - x0) * offU; pz = z0 + (z1 - z0) * offV; }
                if (f == 4 || f == 5) { px = x0 + (x1 - x0) * offU; py = y0 + (y1 - y0) * offV; }
                float uu = (vi == 0 || vi == 3) ? u0 : u1;
                float vv = (vi < 2) ? vb : vt;
                op.vertex(px + x + worldOx, py + y, pz + z + worldOz, uu, vv,
                        shade, shade, shade, em);
            }
        }
    }

    /** 1.9.2: volumetric crop model — every stalk, leaf and grain head is a real cuboid. */
    private static void emitCrop3D(Builder op, BlockDef def, int id, int x, int y, int z, float worldOx, float worldOz) {
        int rel = id - Blocks.WHEAT_0;
        int kind = rel / 3, stage = rel % 3;
        float h = 0.26f + stage * 0.23f;
        int leaf = 7;
        boolean lite = liteProps;
        for (int i = 0; i < CROP_STEMS.length; i++) {
            float sx = CROP_STEMS[i][0], sz = CROP_STEMS[i][1];
            float sw = 0.055f + stage * 0.008f;
            float sh = h * (0.82f + i * 0.10f);
            emitBox(op, x, y, z, worldOx, worldOz, sx - sw, sx + sw, 0.02f, 0.02f + sh, sz - sw, sz + sw, leaf, 0f);
            // 3D leaves along the stalk (phone path: one leaf per stalk, desktop keeps the pair)
            emitBox(op, x, y, z, worldOx, worldOz, sx - 0.19f, sx - 0.03f, 0.06f + sh * 0.35f, 0.12f + sh * 0.35f, sz - 0.035f, sz + 0.035f, leaf, 0f);
            if (!lite) emitBox(op, x, y, z, worldOx, worldOz, sx + 0.03f, sx + 0.19f, 0.06f + sh * 0.58f, 0.12f + sh * 0.58f, sz - 0.035f, sz + 0.035f, leaf, 0f);
            // 3D grain/seed head on mature stalks
            if (stage >= 1) {
                float hy = 0.02f + sh;
                float hr = stage == 2 ? 0.10f : 0.065f;
                emitBox(op, x, y, z, worldOx, worldOz, sx - hr, sx + hr, hy - 0.03f, hy + 0.20f, sz - hr * 0.8f, sz + hr * 0.8f, def.topTile, 0f);
                if (!lite) emitBox(op, x, y, z, worldOx, worldOz, sx - hr * 0.55f, sx + hr * 0.55f, hy + 0.20f, hy + 0.28f, sz - hr * 0.55f, sz + hr * 0.55f, def.topTile, 0f);
            }
        }
        if (kind == 3 && stage == 2) {
            // potatoes: thick 3D tubers nestled above the soil
            emitBox(op, x, y, z, worldOx, worldOz, 0.18f, 0.42f, 0.02f, 0.17f, 0.20f, 0.44f, def.topTile, 0f);
            emitBox(op, x, y, z, worldOx, worldOz, 0.56f, 0.84f, 0.02f, 0.19f, 0.54f, 0.82f, def.topTile, 0f);
        }
        if (kind == 2) {
            // corn: chunky cobs against the stalks when mature
            if (stage == 2) {
                emitBox(op, x, y, z, worldOx, worldOz, 0.35f, 0.49f, 0.44f, 0.66f, 0.38f, 0.50f, def.topTile, 0f);
                emitBox(op, x, y, z, worldOx, worldOz, 0.55f, 0.69f, 0.52f, 0.74f, 0.54f, 0.66f, def.topTile, 0f);
            }
        }
    }

    private static void emitCross(Builder op, BlockDef def, int x, int y, int z,
                                  float txt, float tvt, float inset, float worldOx, float worldOz) {
        int tile = def.topTile;
        int col = tile % Blocks.ATLAS_COLS, row = (tile / Blocks.ATLAS_COLS) % Blocks.ATLAS_ROWS;
        float u0 = col * txt + inset, u1 = (col + 1) * txt - inset;
        float vt = row * tvt + inset, vb = (row + 1) * tvt - inset;
        float a0 = 0.08f, a1 = 0.92f, b0 = 0.08f, b1 = 0.92f;
        float h = 1.0f;
        float shade = 0.95f;
        // 1.9.9: static plane offsets (was a float[2][4] allocation per cross plant).
        for (int pi = 0; pi < 8; pi += 4) {
            float x0 = x + a0 + worldOx, z0 = z + b0 + worldOz;
            float x1 = x + a1 + worldOx, z1 = z + b1 + worldOz;
            if (pi == 4) { float t = x0; x0 = x1; x1 = t; z0 = z + b0 + worldOz; z1 = z + b1 + worldOz; }
            // front
            op.vertex(x0, y, z0, u0, vb, shade, shade, shade, 0f);
            op.vertex(x1, y, z1, u1, vb, shade, shade, shade, 0f);
            op.vertex(x1, y + h, z1, u1, vt, shade, shade, shade, 0f);
            op.vertex(x0, y, z0, u0, vb, shade, shade, shade, 0f);
            op.vertex(x1, y + h, z1, u1, vt, shade, shade, shade, 0f);
            op.vertex(x0, y + h, z0, u0, vt, shade, shade, shade, 0f);
            // back
            op.vertex(x1, y, z1, u1, vb, shade, shade, shade, 0f);
            op.vertex(x0, y, z0, u0, vb, shade, shade, shade, 0f);
            op.vertex(x0, y + h, z0, u0, vt, shade, shade, shade, 0f);
            op.vertex(x1, y, z1, u1, vb, shade, shade, shade, 0f);
            op.vertex(x0, y + h, z0, u0, vt, shade, shade, shade, 0f);
            op.vertex(x1, y + h, z1, u1, vt, shade, shade, shade, 0f);
        }
    }

    private static void emitWater(Builder wa, BlockDef def, int x, int y, int z, int f,
                                  float txt, float tvt, float inset, float worldOx, float worldOz) {
        int tile = def.tileForFace(f);
        int col = tile % Blocks.ATLAS_COLS, row = (tile / Blocks.ATLAS_COLS) % Blocks.ATLAS_ROWS;
        float u0 = col * txt + inset, u1 = (col + 1) * txt - inset;
        float vt = row * tvt + inset, vb = (row + 1) * tvt - inset;
        int ux = UX[f], uy = UY[f], uz = UZ[f], vx = VX[f], vy = VY[f], vz = VZ[f];
        float shade = SHADE[f];
        float lower = 0.14f;
        for (int q = 0; q < 6; q++) {
            int vi = QUAD[q];
            int a = VA[vi], b = VB[vi];
            float px = x + BX[f] + (a > 0 ? ux : 0) + (b > 0 ? vx : 0);
            float py = y + BY[f] + (a > 0 ? uy : 0) + (b > 0 ? vy : 0);
            float pz = z + BZ[f] + (a > 0 ? uz : 0) + (b > 0 ? vz : 0);
            // Trim the top surface of water so shorelines look calm and layers read clearly.
            if (py >= y + 1) py -= lower;
            float uu = (vi == 1 || vi == 2) ? u1 : u0;
            float vv = vi >= 2 ? vt : vb;
            wa.vertex(px + worldOx, py, pz + worldOz, uu, vv, shade, shade, shade, 0f);
        }
    }
}
