package inkrealm.world;

import inkrealm.sdk.Populator;
import inkrealm.sdk.WorldGenView;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReferenceArray;

/** Deterministic ink-landscape terrain generator shared by client, server and Android. */
public final class WorldGen {
    public static final int SEA_LEVEL = 27;
    public final long seed;
    public final String type;
    private final Noise n2, cave;

    // ---- 1.9.0 地形融合：11 种地貌按气候场（大陆度/温度/湿度/山脊/丘陵）概率交错刷新
    public static final int BIOME_SHANSHUI = 0, BIOME_BAMBOO = 1, BIOME_SNOW = 2, BIOME_ISLANDS = 3, BIOME_OCEAN = 4,
            BIOME_DESERT = 5, BIOME_JIANGNAN = 6, BIOME_PLATEAU = 7, BIOME_MOUNTAINS = 8, BIOME_PLAINS = 9, BIOME_BASIN = 10;
    public static final String[] BIOME_KEYS = {"shanshui", "bamboo", "snow", "islands", "ocean", "desert", "jiangnan",
            "plateau", "mountains", "plains", "basin"};
    public static final String[] BIOME_NAMES = {"青绿山水", "墨竹幽林", "寒江雪岭", "云梦群岛", "沧浪大洋", "大漠孤烟", "江南水乡",
            "云上高原", "苍茫山脉", "阡陌平原", "栖霞盆地"};

    private static final class Climate {
        float cont, temp, moist, ridge, hill, detail;
        int biome;
    }
    /** 1.9.6 性能：每个线程复用一份气候缓冲区，世界生成与查询不再每列 new Climate()。 */
    private final ThreadLocal<Climate> climateScratch = new ThreadLocal<Climate>() {
        @Override protected Climate initialValue() { return new Climate(); }
    };

    public WorldGen(long seed, String type) {
        this.seed = seed;
        this.type = type == null ? "shanshui" : type;
        this.n2 = new Noise(seed);
        this.cave = new Noise(seed ^ 0x5DEECE66DL);
    }

    private static float smoothstep(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    /** Smooth climate field shared by biome classification, height, surface and tree selection. */
    private Climate climateAt(int x, int z) {
        Climate cl = climateScratch.get();
        float fx = x, fz = z;
        float bT = 0f, bM = 0f, bC = 0f;
        // 玩家所选世界类型 = 气候偏置（主色调），其余地貌仍按概率自然交错
        if ("bamboo".equals(type)) bM = 0.16f;
        else if ("snow".equals(type)) bT = -0.20f;
        else if ("islands".equals(type)) bC = -0.15f;
        else if ("ocean".equals(type)) bC = -0.24f;
        else if ("desert".equals(type)) { bT = 0.16f; bM = -0.18f; }
        else if ("jiangnan".equals(type)) bM = 0.18f;
        cl.cont = n2.fbm2(fx * 0.0017f + 11f, fz * 0.0017f - 7f, 3) + bC;
        cl.temp = n2.fbm2(fx * 0.0021f - 40f, fz * 0.0021f + 23f, 3) + bT;
        cl.moist = n2.fbm2(fx * 0.0024f + 70f, fz * 0.0024f + 5f, 3) + bM;
        cl.ridge = n2.ridged(fx * 0.0085f + 3f, fz * 0.0085f - 8f, 4);
        cl.hill = n2.fbm2(fx * 0.013f + 21f, fz * 0.013f - 13f, 3);
        cl.detail = n2.fbm2(fx * 0.05f, fz * 0.05f, 2);
        cl.biome = classify(cl);
        return cl;
    }

    private static int classify(Climate c) {
        if (c.cont < -0.24f) return BIOME_OCEAN;
        if (c.cont < -0.08f) return c.hill > 0.13f ? BIOME_ISLANDS : BIOME_OCEAN;
        if (c.temp < -0.20f) return BIOME_SNOW;
        if (c.temp > 0.25f && c.moist < 0.02f) return BIOME_DESERT;
        if (c.cont > 0.26f && c.ridge > 0.68f) return BIOME_MOUNTAINS;
        if (c.cont > 0.18f && c.ridge > 0.52f) return BIOME_PLATEAU;
        if (c.cont < 0.05f && c.hill < -0.20f && c.moist > -0.08f) return BIOME_BASIN;
        if (c.moist > 0.23f && c.cont < 0.22f) return BIOME_JIANGNAN;
        if (c.moist > 0.04f) return BIOME_BAMBOO;
        if (c.cont < 0.06f && c.ridge < 0.62f) return BIOME_PLAINS;
        return BIOME_SHANSHUI;
    }

    /** Primary biome at a world column (deterministic, cheap enough for HUD/spawn queries). */
    public int biomeAt(int x, int z) { return climateAt(x, z).biome; }
    public String biomeNameAt(int x, int z) {
        int dim = RealmGen.dimensionAt(x, z);
        if (dim != RealmGen.DIM_OVERWORLD) return RealmGen.dimensionName(dim);
        return BIOME_NAMES[biomeAt(x, z)];
    }

    public int heightAt(int x, int z) {
        int dim = RealmGen.dimensionAt(x, z);
        if (dim != RealmGen.DIM_OVERWORLD) {
            int h = RealmGen.heightAt(dim, x, z);
            return h <= RealmGen.VOID_Y ? Chunk.MIN_Y : h;
        }
        return heightFor(climateAt(x, z), x, z);
    }

    private int heightFor(Climate cl, int x, int z) {
        float hill = cl.hill, ridge = cl.ridge, detail = cl.detail;
        float h;
        switch (cl.biome) {
            case BIOME_OCEAN:
                h = 11f + (cl.cont + 0.40f) * 30f + detail * 2f;
                break;
            case BIOME_ISLANDS: {
                float isle = smoothstep(0.10f, 0.36f, hill);
                h = 14f + isle * 23f + smoothstep(0.45f, 0.8f, ridge) * 11f * isle + detail * 1.6f;
                break;
            }
            case BIOME_SNOW:
                h = 27f + hill * 8f + (float) Math.pow(Math.max(0f, ridge - 0.35f), 1.35f) * 62f + detail * 2.6f;
                break;
            case BIOME_DESERT: {
                float dune = (float) Math.sin(x * 0.042f + z * 0.018f + hill * 6.5f);
                float dune2 = (float) Math.sin(z * 0.05f - x * 0.012f + hill * 3.2f);
                float oasis = smoothstep(0.24f, 0.05f, Math.abs(hill + 0.12f));
                h = 30.5f + hill * 7f + dune * 3.6f + dune2 * 2.1f + detail * 1.4f - oasis * 11f;
                break;
            }
            case BIOME_JIANGNAN: {
                float river = n2.fbm2(x * 0.0055f - 20f, z * 0.0055f + 60f, 2);
                h = 28.2f + hill * 4.6f - smoothstep(0.02f, 0.30f, river) * 10.5f + detail * 1.5f;
                break;
            }
            case BIOME_BAMBOO: {
                float lake = smoothstep(0.02f, 0.3f, n2.fbm2(x * 0.006f + 31f, z * 0.006f - 17f, 2));
                h = 27.8f + hill * 9.5f + (ridge - 0.42f) * 16f + detail * 2.4f - lake * 5f;
                break;
            }
            case BIOME_PLATEAU: {
                float flat = smoothstep(0.48f, 0.64f, ridge);
                h = 27f + flat * 31f + hill * 4.5f + (ridge - 0.50f) * 16f + detail * 2f;
                break;
            }
            case BIOME_MOUNTAINS: {
                float m = smoothstep(0.62f, 0.95f, ridge);
                h = 34f + hill * 8f + (float) Math.pow(m, 1.1f) * 70f + detail * 3f;
                break;
            }
            case BIOME_PLAINS:
                h = 30.5f + hill * 3.8f + detail * 1.6f + smoothstep(0.55f, 0.8f, ridge) * 4f;
                break;
            case BIOME_BASIN: {
                float bowl = smoothstep(0.02f, -0.38f, hill);
                h = 26.5f - bowl * 8.5f + hill * 4f + detail * 1.6f;
                break;
            }
            default: { // 青绿山水
                float valley = n2.fbm2(x * 0.004f - 60f, z * 0.004f + 80f, 2);
                float mask = smoothstep(-0.1f, 0.34f, n2.fbm2(x * 0.0034f + 40f, z * 0.0034f - 25f, 2) + 0.2f);
                h = 27f + hill * 8.5f + valley * 4f + ridge * ridge * 46f * mask + detail * 2.8f;
            }
        }
        return Math.max(2, Math.min(Chunk.MAX_Y - 6, (int) h));
    }

    public static int seaLevel() { return SEA_LEVEL; }

    /**
     * 1.10.1: y-lattice tables for the three deep-column 3D noises. Their arguments depend only on y
     * (y*0.065, y*0.045, y*0.17+11.3), so floor / fractional parts / fade are computed once per layer
     * and shared by all 256 columns of every chunk on this generation thread. Also pools the three
     * Noise.Col samplers so chunk generation allocates no sampler objects at all.
     */
    private static final class LayerTables {
        final int[] aYi = new int[Chunk.SY], bYi = new int[Chunk.SY], vYi = new int[Chunk.SY];
        final float[] aYf = new float[Chunk.SY], aYf1 = new float[Chunk.SY], aV = new float[Chunk.SY];
        final float[] bYf = new float[Chunk.SY], bYf1 = new float[Chunk.SY], bV = new float[Chunk.SY];
        final float[] vYf = new float[Chunk.SY], vYf1 = new float[Chunk.SY], vV = new float[Chunk.SY];
        final Noise.Col cA = new Noise.Col(), cB = new Noise.Col(), cV = new Noise.Col();
        LayerTables() {
            for (int k = 0; k < Chunk.SY; k++) {
                int y = Chunk.MIN_Y + k;
                float a = y * 0.065f; int ai = (int) Math.floor(a); float ayf = a - ai;
                aYi[k] = ai; aYf[k] = ayf; aYf1[k] = ayf - 1f; aV[k] = Noise.fade(ayf);
                float b = y * 0.045f; int bi = (int) Math.floor(b); float byf = b - bi;
                bYi[k] = bi; bYf[k] = byf; bYf1[k] = byf - 1f; bV[k] = Noise.fade(byf);
                float v = y * 0.17f + 11.3f; int vi = (int) Math.floor(v); float vyf = v - vi;
                vYi[k] = vi; vYf[k] = vyf; vYf1[k] = vyf - 1f; vV[k] = Noise.fade(vyf);
            }
        }
    }
    private static final ThreadLocal<LayerTables> LAYER_TABLES = ThreadLocal.withInitial(LayerTables::new);

    private void fillColumn(Chunk c, int lx, int lz, int wx, int wz, int h, int hx2, int hz2, LayerTables lt) {
        // 1.9.6: 先取生物群系 id，后续 heightFor 使用同一线程气候缓冲区。
        // 邻列高度 (hx2, hz2) 由 generate() 的共享高度图传入，不再每列重复采样 2 次噪声。
        Climate cl = climateAt(wx, wz);
        int bio = cl.biome;
        int slope = Math.max(Math.abs(hx2 - h), Math.abs(hz2 - h));
        int top, sub, deep = Blocks.STONE;
        boolean underwater = h < SEA_LEVEL;
        int nv = n2.noise2(wx * 0.07f, wz * 0.07f) > 0.28f ? 1 : 0;
        switch (bio) {
            case BIOME_SNOW:
                if (h <= 29) top = underwater ? Blocks.SAND : Blocks.SNOW;
                else if (slope >= 4 || h >= 78) top = Blocks.STONE;
                else top = Blocks.SNOW;
                sub = top == Blocks.STONE ? Blocks.STONE : (top == Blocks.SAND ? Blocks.SAND : Blocks.DIRT);
                break;
            case BIOME_ISLANDS:
                if (h <= SEA_LEVEL + 2) top = Blocks.SAND;
                else if (h >= 66 || slope >= 5) top = h >= 72 ? Blocks.SNOW : Blocks.STONE_DARK;
                else if (slope >= 3) top = Blocks.STONE;
                else top = nv == 1 ? Blocks.MOSS_STONE : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : (top == Blocks.STONE || top == Blocks.STONE_DARK ? Blocks.STONE : Blocks.DIRT);
                break;
            case BIOME_OCEAN:
                if (h <= SEA_LEVEL + 2) top = (h <= 19 && n2.noise2(wx * 0.09f, wz * 0.09f) > 0.1f) ? Blocks.STONE_DARK : Blocks.SAND;
                else if (h >= 58 || slope >= 5) top = Blocks.STONE_DARK;
                else if (slope >= 3) top = Blocks.STONE;
                else top = nv == 1 ? Blocks.MOSS_STONE : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : (top == Blocks.STONE || top == Blocks.STONE_DARK ? Blocks.STONE : Blocks.DIRT);
                break;
            case BIOME_DESERT:
                if (h <= 29) top = Blocks.SAND;
                else if (h >= 64 || slope >= 5) top = Blocks.STONE_DARK;
                else if (slope >= 4 && n2.noise2(wx * 0.1f, wz * 0.1f) > -0.1f) top = Blocks.STONE;
                else top = Blocks.SAND;
                sub = top == Blocks.SAND ? Blocks.SAND : Blocks.STONE;
                break;
            case BIOME_JIANGNAN:
                if (h <= 29) top = Blocks.SAND;
                else if (slope >= 4) top = Blocks.MOSS_STONE;
                else top = nv == 1 ? Blocks.MOSS_STONE : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : (top == Blocks.MOSS_STONE ? Blocks.STONE : Blocks.DIRT);
                break;
            case BIOME_BAMBOO:
                if (h <= 28) top = Blocks.SAND;
                else if (slope >= 4) top = Blocks.MOSS_STONE;
                else top = nv == 1 ? Blocks.MOSS_STONE : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : (top == Blocks.MOSS_STONE ? Blocks.STONE : Blocks.DIRT);
                break;
            case BIOME_PLATEAU:
                if (h <= 29) top = Blocks.SAND;
                else if (h >= 76) top = Blocks.SNOW;
                else if (slope >= 4) top = Blocks.STONE_DARK;
                else if (slope >= 3) top = Blocks.STONE;
                else top = nv == 1 ? Blocks.MOSS_STONE : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : (top == Blocks.STONE || top == Blocks.STONE_DARK ? Blocks.STONE : Blocks.DIRT);
                break;
            case BIOME_MOUNTAINS:
                if (h <= 29) top = Blocks.SAND;
                else if (h >= 86) top = Blocks.SNOW;
                else if (h >= 62 || slope >= 5) top = Blocks.STONE_DARK;
                else if (slope >= 3) top = Blocks.STONE;
                else top = nv == 1 ? Blocks.MOSS_STONE : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : (top == Blocks.STONE || top == Blocks.STONE_DARK ? Blocks.STONE : Blocks.DIRT);
                break;
            case BIOME_PLAINS:
                if (h <= 29) top = Blocks.SAND;
                else top = nv == 1 ? Blocks.GRASS : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : Blocks.DIRT;
                break;
            case BIOME_BASIN:
                if (h <= 29) top = Blocks.SAND;
                else if (slope >= 4) top = Blocks.MOSS_STONE;
                else top = nv == 1 ? Blocks.MOSS_STONE : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : (top == Blocks.MOSS_STONE ? Blocks.STONE : Blocks.DIRT);
                break;
            default: // SHANSHUI
                if (h <= 29) top = Blocks.SAND;
                else if (h >= 86) top = Blocks.SNOW;
                else if (h >= 66 || slope >= 5) top = h >= 70 ? Blocks.SNOW : Blocks.STONE_DARK;
                else if (slope >= 3) top = Blocks.STONE;
                else top = nv == 1 ? Blocks.MOSS_STONE : Blocks.GRASS;
                sub = top == Blocks.SAND ? Blocks.SAND : (top == Blocks.STONE || top == Blocks.STONE_DARK ? Blocks.STONE : Blocks.DIRT);
                break;
        }

        // ---- bedrock floor (基岩) at y = MIN_Y .. MIN_Y+2, jagged top up to MIN_Y+4
        final int by0 = Chunk.MIN_Y;
        c.set(lx, by0, lz, Blocks.BEDROCK);
        c.set(lx, by0 + 1, lz, Blocks.BEDROCK);
        c.set(lx, by0 + 2, lz, Blocks.BEDROCK);
        if (Noise.hash2(wx, wz, 1301) < 0.62f) c.set(lx, by0 + 3, lz, Blocks.BEDROCK);
        if (Noise.hash2(wx + 17, wz - 29, 1307) < 0.28f) c.set(lx, by0 + 4, lz, Blocks.BEDROCK);

        // 1.9.8: pre-fold the constant x/z terms of the three 3D cave/ore noises once per column; per layer only y varies.
        // 1.10.1: samplers are pooled per generation thread and y-lattice values come from LayerTables.
        Noise.Col caveA = lt.cA; caveA.reset(cave, wx * 0.042f, wz * 0.042f);
        Noise.Col caveB = lt.cB; caveB.reset(cave, wx * 0.026f + 50f, wz * 0.026f - 20f);
        Noise.Col veinC = lt.cV; veinC.reset(cave, wx * 0.115f + 31.7f, wz * 0.115f - 17.1f);

        // ---- 1.9.0 deep column: 300 blocks from bedrock up to the surface, caves + depth-gated ores
        // 1.10.1: write straight into the column stride (Chunk.index stride per y = SZ*SX = 256), skipping
        // per-layer bounds checks in Chunk.set, and feed precomputed per-layer y-lattice values into samplePre.
        int colIdx = ((by0 + 3 - Chunk.MIN_Y) * Chunk.SZ + lz) * Chunk.SX + lx;
        short[] blocks = c.blocks; // 1.10.2: hoist array ref so the per-layer store skips the field reload
        for (int y = by0 + 3; y <= h; y++, colIdx += 256) {
            int k = y - Chunk.MIN_Y;
            int b;
            if (y == h) b = top;
            else if (y >= h - 3) b = sub;
            else if (y < by0 + 26 && n2.noise2(wx * 0.1f + y * 0.03f, wz * 0.1f) > 0.16f) b = Blocks.STONE_DARK;
            else b = deep;
            // worm-like caves, kept well below the surface and above the bedrock
            if (y >= by0 + 6 && y <= h - 5) {
                float n = caveA.samplePre(lt.aYi[k], lt.aYf[k], lt.aYf1[k], lt.aV[k]);
                if (Math.abs(n) < 0.052f && caveB.samplePre(lt.bYi[k], lt.bYf[k], lt.bYf1[k], lt.bV[k]) > 0.02f) {
                    b = 0;
                }
            }
            // 1.9.0 mineral veins: depth-based rarity, so every layer down to bedrock has its own ores
            if (b != 0 && y >= by0 + 4 && y <= h - 4) {
                float vein = veinC.samplePre(lt.vYi[k], lt.vYf[k], lt.vYf1[k], lt.vV[k]);
                if (vein > 0.54f) {
                    float r = Noise.hash2(wx * 7 + y * 131, wz * 13 - y * 71, 1301);
                    int depth = h - y;
                    if (depth > 130 && r < 0.07f) b = Blocks.DIAMOND_ORE;
                    else if (depth > 105 && r < 0.14f) b = Blocks.TUNGSTEN_ORE;
                    else if (depth > 80 && r < 0.22f) b = Blocks.EMERALD_ORE;
                    else if (depth > 55 && r < 0.28f) b = Blocks.INK_CRYSTAL_ORE;
                    else if (depth > 35 && r < 0.38f) b = Blocks.GOLD_ORE;
                    else if (depth > 22 && r < 0.48f) b = Blocks.SILVER_ORE;
                    else if (depth > 9 && r < 0.60f) b = Blocks.IRON_ORE;
                    else if (depth > 4 && r < 0.72f) b = Blocks.CARBON_ORE;
                    else if (r < 0.88f) b = Blocks.COPPER_ORE;
                    else b = Blocks.COAL_ORE;
                }
            }
            blocks[colIdx] = (short) b;
        }
        // water
        if (h < SEA_LEVEL) {
            int wi = ((h + 1 - Chunk.MIN_Y) * Chunk.SZ + lz) * Chunk.SX + lx;
            for (int y = h + 1; y <= SEA_LEVEL; y++, wi += 256) blocks[wi] = (short) Blocks.WATER;
        }
        c.surface[lz * Chunk.SX + lx] = h;
    }

    public void generate(Chunk c) {
        Arrays.fill(c.blocks, (short) 0);
        int baseWx = c.cx * Chunk.SX, baseWz = c.cz * Chunk.SZ;
        int realmDim = RealmGen.dimensionAt(baseWx + Chunk.SX / 2, baseWz + Chunk.SZ / 2);
        if (realmDim != RealmGen.DIM_OVERWORLD) {
            RealmGen.generate(c, baseWx, baseWz, realmDim);
            return;
        }
        int[][] heights = new int[Chunk.SX][Chunk.SZ];
        // 1.9.6 性能：一次采样 19×19 邻域高度图（含 +2 格邻列），区块生成的高度噪声计算从 768 次降到 361 次。
        int[][] hh = new int[Chunk.SX + 3][Chunk.SZ + 3];
        for (int z = -1; z <= Chunk.SZ + 1; z++) {
            for (int x = -1; x <= Chunk.SX + 1; x++) {
                hh[x + 1][z + 1] = heightAt(baseWx + x, baseWz + z);
            }
        }
        LayerTables lt = LAYER_TABLES.get();
        for (int z = 0; z < Chunk.SZ; z++) {
            for (int x = 0; x < Chunk.SX; x++) {
                int h = hh[x + 1][z + 1];
                heights[x][z] = h;
                fillColumn(c, x, z, baseWx + x, baseWz + z, h, hh[x + 3][z + 1], hh[x + 1][z + 3], lt);
            }
        }
        boolean city = stampCities(c, baseWx, baseWz, heights);
        if (!city) {
            plantTrees(c, baseWx, baseWz, heights);
            placeStructures(c, baseWx, baseWz, heights);
            plantMeadowFlowers(c, baseWx, baseWz, heights);
        }
        // Let mods decorate this chunk.
        GenView view = new GenView(c);
        for (int i = 0; i < ModHooks.POPULATORS.size; i++) {
            try {
                Populator p = ModHooks.POPULATORS.get(i);
                p.populate(view, c.cx, c.cz, type);
            } catch (Throwable t) {
                System.err.println("[InkRealm] Populator failed: " + t);
            }
        }
        for (int i = 0; i < ModHooks.SCATTERS.size; i++) {
            applyScatter(c, ModHooks.SCATTERS.get(i), baseWx, baseWz);
        }
        c.generated = true;
    }

    // ================================================================== hand-built landmarks
    private static boolean isWoody(int id) {
        return id == Blocks.LOG || id == Blocks.LEAVES || id == Blocks.BAMBOO || id == Blocks.PLUM_LOG || id == Blocks.PLUM_BLOSSOM
                || id == Blocks.PEACH_LOG || id == Blocks.PEACH_LEAVES || id == Blocks.WILLOW_LOG || id == Blocks.WILLOW_LEAVES
                || id == Blocks.CHERRY_LOG || id == Blocks.CHERRY_LEAVES;
    }

    /** Checks that a square footprint sits on dry ground with mild relief and fits inside this chunk. */
    private boolean footprintOk(Chunk c, int[][] heights, int x0, int z0, int rad, int baseY) {
        if (x0 - rad < 1 || x0 + rad > 14 || z0 - rad < 1 || z0 + rad > 14) return false;
        if (baseY <= SEA_LEVEL + 1 || baseY > Chunk.MAX_Y - 16) return false;
        for (int dz = -rad; dz <= rad; dz++) {
            for (int dx = -rad; dx <= rad; dx++) {
                int h = heights[x0 + dx][z0 + dz];
                if (h <= SEA_LEVEL + 1 || Math.abs(h - baseY) > 2) return false;
                int top = c.get(x0 + dx, h, z0 + dz);
                if (top == Blocks.WATER) return false;
                if (top == Blocks.SAND && biomeAt(c.cx * 16 + x0 + dx, c.cz * 16 + z0 + dz) != BIOME_DESERT) return false;
            }
        }
        return true;
    }

    /** Scatter small meadow flower patches (sunflowers, potted orchids, ink roses) outside snowfields. */
    private void plantMeadowFlowers(Chunk c, int baseWx, int baseWz, int[][] heights) {
        int cbio = biomeAt(baseWx + 8, baseWz + 8);
        if (cbio == BIOME_SNOW || cbio == BIOME_DESERT || cbio == BIOME_OCEAN || cbio == BIOME_MOUNTAINS) return;
        int si = (int) (seed ^ (seed >>> 32));
        for (int lz = 2; lz < 14; lz++) {
            for (int lx = 2; lx < 14; lx++) {
                float r = Noise.hash2(baseWx + lx + si, baseWz + lz - si, 5521);
                if (r > 0.014f) continue;
                int h = heights[lx][lz];
                if (h <= SEA_LEVEL + 1 || h >= Chunk.MAX_Y - 4) continue;
                if (c.get(lx, h, lz) != Blocks.GRASS || c.get(lx, h + 1, lz) != 0) continue;
                int pick = ((int) (Noise.hash2(baseWx + lx, baseWz + lz, 771 + si) * 3f)) % 3;
                int flower = pick == 0 ? Blocks.SUNFLOWER : (pick == 1 ? Blocks.ORCHID_POT : Blocks.INK_ROSE);
                for (int dz = 0; dz < 2; dz++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int xx = lx + dx, zz = lz + dz;
                        if (xx >= 14 || zz >= 14) continue;
                        int hh = heights[xx][zz];
                        if (hh != h || c.get(xx, hh, zz) != Blocks.GRASS || c.get(xx, hh + 1, zz) != 0) continue;
                        float r2 = Noise.hash2(baseWx + xx + 13, baseWz + zz + 7, 809 + si);
                        if (r2 < 0.45f) continue;
                        c.set(xx, hh + 1, zz, flower);
                    }
                }
            }
        }
    }

    private void clearAbove(Chunk c, int lx, int lz, int fromY, int toY) {
        for (int y = Math.max(Chunk.MIN_Y + 1, fromY); y <= Math.min(Chunk.MAX_Y - 1, toY); y++) c.set(lx, y, lz, 0);
    }

    private void placeStructures(Chunk c, int baseWx, int baseWz, int[][] heights) {
        int si = (int) (seed ^ (seed >>> 32));
        float roll = Noise.hash2(c.cx * 131 + 17, c.cz * 173 - 29, si + 4242);
        // Per-biome thresholds: [pavilion, lanternPair, stele, flowerGrove]
        int bio = biomeAt(baseWx + 8, baseWz + 8);
        float tPav, tLamp, tStele, tGrove;
        switch (bio) {
            case BIOME_BAMBOO: tPav = 0.14f; tLamp = 0.27f; tStele = 0.34f; tGrove = 0.48f; break;
            case BIOME_SNOW: tPav = 0.13f; tLamp = 0.25f; tStele = 0.32f; tGrove = 0.42f; break;
            case BIOME_ISLANDS: tPav = 0.12f; tLamp = 0.22f; tStele = 0.27f; tGrove = 0.42f; break;
            case BIOME_OCEAN: tPav = 0.10f; tLamp = 0.20f; tStele = 0.26f; tGrove = 0.42f; break;
            case BIOME_DESERT: tPav = 0.16f; tLamp = 0.30f; tStele = 0.42f; tGrove = 0.0001f; break;
            case BIOME_JIANGNAN: tPav = 0.13f; tLamp = 0.24f; tStele = 0.30f; tGrove = 0.54f; break;
            case BIOME_PLATEAU: tPav = 0.15f; tLamp = 0.27f; tStele = 0.36f; tGrove = 0.48f; break;
            default: tPav = 0.15f; tLamp = 0.27f; tStele = 0.36f; tGrove = 0.55f; break;
        }
        boolean snowy = bio == BIOME_SNOW || bio == BIOME_MOUNTAINS;
        for (int attempt = 0; attempt < 7; attempt++) {
            float rx = Noise.hash2(c.cx * 53 + attempt * 19, c.cz * 71 - attempt * 11, si + 9101);
            float rz = Noise.hash2(c.cx * 37 - attempt * 13, c.cz * 59 + attempt * 23, si + 9203);
            int x0 = 5 + (int) (rx * 5.99f), z0 = 5 + (int) (rz * 5.99f);
            int baseY = heights[x0][z0];
            if (roll < tPav) {
                if (footprintOk(c, heights, x0, z0, 4, baseY) && footprintOk(c, heights, x0, z0, 3, baseY)) {
                    placePavilion(c, heights, x0, z0, baseY, snowy);
                    return;
                }
            } else if (roll < tLamp) {
                if (footprintOk(c, heights, x0, z0, 2, baseY)) { placeLanternPair(c, heights, x0, z0, baseY); return; }
            } else if (roll < tStele) {
                if (footprintOk(c, heights, x0, z0, 3, baseY)) { placeStele(c, heights, x0, z0, baseY); return; }
            } else if (roll < tGrove) {
                if (footprintOk(c, heights, x0, z0, 4, baseY)) { placeFlowerGrove(c, heights, x0, z0, baseY); return; }
            } else return;
        }
    }

    /** Flat 9x9 clearing with a paved 7x7 base and an open four-pillar ink pavilion with lanterns. */
    private void placePavilion(Chunk c, int[][] heights, int x0, int z0, int baseY, boolean snowy) {
        // clear the whole 9x9 roof footprint first
        for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) clearAbove(c, x0 + dx, z0 + dz, baseY + 2, baseY + 13);
        // paved platform + retaining base
        for (int dz = -3; dz <= 3; dz++) {
            for (int dx = -3; dx <= 3; dx++) {
                int lx = x0 + dx, lz = z0 + dz;
                int floor = (dx == 0 && dz == 0) ? Blocks.CELADON : Blocks.STONE_BRICKS;
                c.set(lx, baseY + 1, lz, floor);
                for (int y = baseY; y >= baseY - 2 && y >= 1; y--) c.set(lx, y, lz, Blocks.STONE_BRICKS);
                c.surface[lz * Chunk.SX + lx] = baseY + 1;
            }
        }
        // steps on the +Z side
        for (int dx = -1; dx <= 1; dx++) {
            clearAbove(c, x0 + dx, z0 + 4, baseY + 2, baseY + 4);
            c.set(x0 + dx, baseY + 1, z0 + 4, Blocks.STONE_BRICKS);
        }
        // four vermilion pillars
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            for (int y = baseY + 2; y <= baseY + 5; y++) c.set(x0 + 3 * sx, y, z0 + 3 * sz, Blocks.RED_PILLAR);
            // low rail between pillars on the sides
            for (int k = 1; k <= 2; k++) {
                c.set(x0 + 3 * sx, baseY + 2, z0 + 3 * sz - k * sz, Blocks.PLANKS);
            }
        }
        // hanging paper lanterns under the eaves
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            c.set(x0 + 2 * sx, baseY + 5, z0 + 2 * sz, Blocks.LANTERN);
            c.set(x0 + 2 * sx, baseY + 6, z0 + 2 * sz, Blocks.PAPER_WALL);
        }
        // stepped hip roof (9x9 -> 7x7 -> 5x5 -> 3x3)
        for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) {
            if (Math.abs(dx) == 4 && Math.abs(dz) == 4) continue;
            c.set(x0 + dx, baseY + 6, z0 + dz, Blocks.ROOF_TILE);
        }
        for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
            if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
            c.set(x0 + dx, baseY + 7, z0 + dz, Blocks.ROOF_TILE);
        }
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
            if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
            c.set(x0 + dx, baseY + 8, z0 + dz, Blocks.ROOF_TILE);
        }
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            if (Math.abs(dx) == 1 && Math.abs(dz) == 1) continue;
            c.set(x0 + dx, baseY + 9, z0 + dz, snowy ? Blocks.SNOW : Blocks.ROOF_TILE);
        }
        c.set(x0, baseY + 10, z0, snowy ? Blocks.SNOW : Blocks.INK_JADE);
    }

    private void lampPost(Chunk c, int lx, int lz, int groundY) {
        clearAbove(c, lx, lz, groundY + 1, groundY + 6);
        c.set(lx, groundY + 1, lz, Blocks.STONE_BRICKS);
        c.set(lx, groundY + 2, lz, Blocks.STONE_BRICKS);
        c.set(lx, groundY + 3, lz, Blocks.LANTERN);
        c.set(lx, groundY + 4, lz, Blocks.ROOF_TILE);
        c.set(lx, groundY + 5, lz, Blocks.INK_JADE);
    }

    /** A pair of stone lantern posts flanking a short paved path, with a couple of plum shrubs. */
    private void placeLanternPair(Chunk c, int[][] heights, int x0, int z0, int baseY) {
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
            if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
            clearAbove(c, x0 + dx, z0 + dz, baseY + 2, baseY + 9);
        }
        // winding stone path 5x3
        for (int dx = -2; dx <= 2; dx++) {
            int lz = z0 + ((dx & 1) == 0 ? 0 : 1) - 1;
            int h = heights[x0 + dx][lz + 1];
            clearAbove(c, x0 + dx, lz, baseY + 2, baseY + 4);
            c.set(x0 + dx, baseY + 1, lz, Blocks.STONE_BRICKS);
            c.surface[lz * Chunk.SX + (x0 + dx)] = baseY + 1;
        }
        lampPost(c, x0 - 2, z0, Math.max(baseY, heights[x0 - 2][z0]));
        lampPost(c, x0 + 2, z0, Math.max(baseY, heights[x0 + 2][z0]));
        // plum shrubs
        for (int i = 0; i < 3; i++) {
            int lx = x0 - 2 + (int) (Noise.hash2(x0 + i * 7, z0 - i * 5, (int) seed + 33) * 4.99f);
            int lz = z0 + (i % 2 == 0 ? -2 : 2);
            int h = heights[lx][lz];
            if (c.get(lx, h + 1, lz) == 0 && h > SEA_LEVEL) c.set(lx, h + 1, lz, Blocks.PLUM_BLOSSOM);
        }
    }

    /** A carved jade stele with a tiled cap, flanked by lanterns and a blossoming plum tree behind it. */
    private void placeStele(Chunk c, int[][] heights, int x0, int z0, int baseY) {
        for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) clearAbove(c, x0 + dx, z0 + dz, baseY + 2, baseY + 11);
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            c.set(x0 + dx, baseY + 1, z0 + dz, Blocks.STONE_BRICKS);
            c.set(x0 + dx, baseY, z0 + dz, Blocks.STONE_BRICKS);
            c.surface[(z0 + dz) * Chunk.SX + (x0 + dx)] = baseY + 1;
        }
        // stele slab facing +Z
        c.set(x0, baseY + 2, z0, Blocks.PAPER_WALL);
        c.set(x0, baseY + 3, z0, Blocks.INK_JADE);
        c.set(x0, baseY + 4, z0, Blocks.ROOF_TILE);
        c.set(x0, baseY + 5, z0, Blocks.INK_JADE);
        // side lanterns on little pedestals
        lampPost(c, x0 - 2, z0 + 1, heights[x0 - 2][z0 + 1]);
        lampPost(c, x0 + 2, z0 + 1, heights[x0 + 2][z0 + 1]);
        // plum tree behind the stele
        int backZ = z0 - 2;
        int h = heights[x0][backZ];
        if (c.get(x0, h + 1, backZ) == 0) growPlum(c, x0, h + 1, backZ, 4);
    }

    /** Natural blossom glade: scattered plum shrubs, a blossom tree or two, and a tiny mossy lamp. */
    private void placeFlowerGrove(Chunk c, int[][] heights, int x0, int z0, int baseY) {
        for (int dz = -4; dz <= 4; dz++) {
            for (int dx = -4; dx <= 4; dx++) {
                if (dx * dx + dz * dz > 20) continue;
                int lx = x0 + dx, lz = z0 + dz;
                int h = heights[lx][lz];
                if (h <= SEA_LEVEL || c.get(lx, h + 1, lz) != 0) continue;
                int g = c.get(lx, h, lz);
                if (g != Blocks.GRASS && g != Blocks.MOSS_STONE && g != Blocks.SNOW) continue;
                float r = Noise.hash2(x0 + dx * 3 + 11, z0 + dz * 5 - 7, (int) seed + 88);
                if (r < 0.34f) c.set(lx, h + 1, lz, Blocks.PLUM_BLOSSOM);
                else if (r > 0.93f && c.get(lx, h + 2, lz) == 0) c.set(lx, h + 1, lz, Blocks.CELADON);
            }
        }
        // one or two blossom trees
        int trees = 1 + (int) (Noise.hash2(x0, z0, (int) seed + 9) * 1.99f);
        for (int t = 0; t < trees; t++) {
            int tx = x0 + (t == 0 ? -2 : 2), tz = z0 + (t == 0 ? 2 : -2);
            int h = heights[tx][tz];
            int g = c.get(tx, h, tz);
            if ((g == Blocks.GRASS || g == Blocks.MOSS_STONE || g == Blocks.SNOW) && c.get(tx, h + 1, tz) == 0) growPlum(c, tx, h + 1, tz, 4);
        }
        // tiny mossy lantern
        int lx = x0 + 1, lz = z0 - 1;
        int h = heights[lx][lz];
        if (c.get(lx, h + 1, lz) == 0) {
            c.set(lx, h + 1, lz, Blocks.MOSS_STONE);
            c.set(lx, h + 2, lz, Blocks.LANTERN);
            c.set(lx, h + 3, lz, Blocks.ROOF_TILE);
        }
    }

    private void applyScatter(Chunk c, ModHooks.ScatterRule rule, int baseWx, int baseWz) {
        if (rule.worldTypes != null) {
            boolean ok = false;
            for (String t : rule.worldTypes) if (t.equals(type)) { ok = true; break; }
            if (!ok) return;
        }
        if (rule.count <= 0 || Blocks.def(rule.blockId) == null) return;
        int salt = (int) (seed ^ (rule.blockId * 7919L) ^ (c.cx * 73856093) ^ (c.cz * 19349663));
        for (int attempt = 0; attempt < rule.count; attempt++) {
            float r1 = Noise.hash2(c.cx * 97 + attempt * 31, c.cz * 57 - attempt * 17, salt);
            float r2 = Noise.hash2(c.cx * 43 - attempt * 29, c.cz * 71 + attempt * 13, salt + 99);
            if (rule.chance < 0.999f) {
                float roll = Noise.hash2(c.cx * 131 + attempt * 17, c.cz * 113 - attempt * 7, salt + 313);
                if (roll > rule.chance) continue;
            }
            int lx = 1 + (int) (r1 * 13.999f), lz = 1 + (int) (r2 * 13.999f);
            if (lx < 1 || lx > 14 || lz < 1 || lz > 14) continue;
            int sy = c.surface[lz * Chunk.SX + lx];
            if (sy < rule.minY || sy > rule.maxY) continue;
            int below = c.get(lx, sy, lz);
            BlockDef bd = Blocks.def(below);
            if (below == 0 || below == Blocks.WATER || bd == null || !bd.solid) continue;
            boolean match = false;
            if (rule.on != null) {
                for (String key : rule.on) {
                    if ("any".equals(key) || "solid".equals(key)) { match = true; break; }
                    BlockDef want = Blocks.def(Blocks.id(key));
                    if (want != null && want.id == below) { match = true; break; }
                }
            }
            if (!match) continue;
            if (sy + 1 < Chunk.MAX_Y && c.get(lx, sy + 1, lz) == 0) c.set(lx, sy + 1, lz, rule.blockId);
        }
    }


    // ================================================================== 1.6.0 walled ancient cities
    /** 1.7.0: irregular city sites — smaller cells, lower chance and extra random skips/jitter so spacing is never fixed. */
    public static final int CITY_CELL = 184, CITY_R = 26;
    private static int cellSpan(float range) {
        int span = (int) Math.ceil(range / CITY_CELL) + 1;
        return Math.max(1, Math.min(6, span));
    }

    /**
     * 1.9.6 性能：古城选址缓存。cityCenter 每次要采样气候与 9 次 heightAt（噪声很重），
     * 过去 HUD 每帧 cityNear() 会重复计算 25 个格子，区块生成也反复查询同样的格子。
     * 结果完全由 seed + 格子坐标决定，因此用 256 槽直接映射缓存（线程安全发布，竞争时重复计算无害）。
     */
    private static final class CitySite {
        final int cellX, cellZ;
        final int[] value;
        CitySite(int cellX, int cellZ, int[] value) { this.cellX = cellX; this.cellZ = cellZ; this.value = value; }
    }
    private final AtomicReferenceArray<CitySite> citySiteCache = new AtomicReferenceArray<CitySite>(256);

    /** Deterministic ancient Chinese city site for a region cell, or null if that cell has none. */
    public int[] cityCenter(int cellX, int cellZ) {
        int slot = ((cellX * 73856093) ^ (cellZ * 19349663)) & 255;
        CitySite e = citySiteCache.get(slot);
        if (e != null && e.cellX == cellX && e.cellZ == cellZ) return e.value;
        int[] v = computeCityCenter(cellX, cellZ);
        citySiteCache.set(slot, new CitySite(cellX, cellZ, v));
        return v;
    }

    private int[] computeCityCenter(int cellX, int cellZ) {
        float roll = Noise.hash2(cellX * 3 + 11, cellZ * 5 - 7, (int) (seed ^ 0x9E3779B9L));
        int bio = biomeAt(cellX * CITY_CELL + 92, cellZ * CITY_CELL + 92);
        float chance = (bio == BIOME_OCEAN || bio == BIOME_ISLANDS) ? 0.22f : (bio == BIOME_SNOW ? 0.26f : 0.44f);
        if (roll > chance) return null;
        // random extra skip: neighbouring cells may be empty even when eligible -> irregular gaps (3..5 cells apart)
        if (Noise.hash2(cellX * 13 + 5, cellZ * 7 + 29, (int) (seed + 0x5F3759DFL)) < 0.34f) return null;
        int span = CITY_CELL - 96;
        int ox = 48 + (int) (Noise.hash2(cellX + 71, cellZ - 37, (int) (seed + 9127)) * span);
        int oz = 48 + (int) (Noise.hash2(cellX - 19, cellZ + 53, (int) (seed + 3331)) * span);
        int cx = cellX * CITY_CELL + ox + (int) Math.round((Noise.hash2(cellX + 3, cellZ + 17, (int) (seed + 7717)) - 0.5f) * 30f);
        int cz = cellZ * CITY_CELL + oz + (int) Math.round((Noise.hash2(cellX - 23, cellZ - 5, (int) (seed + 5521)) - 0.5f) * 30f);
        int base = heightAt(cx, cz);
        if (base <= SEA_LEVEL + 2 || base > Chunk.MAX_Y - 24) return null;
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4.0;
            int h = heightAt(cx + (int) Math.round(Math.cos(a) * 20), cz + (int) Math.round(Math.sin(a) * 20));
            if (h <= SEA_LEVEL + 1 || Math.abs(h - base) > 10) return null;
        }
        return new int[]{cx, cz, base, cellX, cellZ};
    }

    /**
     * 1.9.6 性能：同一区域格 (c0x,c0z,span) 的候选古城集合是固定的，缓存后每帧 cityNear 只做几次减法比较，
     * 不再触发任何噪声计算，也不再为每次查询分配临时集合。
     */
    private static final class CityNearSnap {
        final int c0x, c0z, sp, count;
        final int[][] centers; // canonical cached city arrays (never mutated by callers)
        CityNearSnap(int c0x, int c0z, int sp, int count, int[][] centers) { this.c0x = c0x; this.c0z = c0z; this.sp = sp; this.count = count; this.centers = centers; }
    }
    private volatile CityNearSnap nearSnap;

    /** Closest city center within {@code range} blocks, or null. Zero allocation once the cell region is cached. */
    public int[] cityNear(float x, float z, float range) {
        int fx = (int) Math.floor(x), fz = (int) Math.floor(z);
        int c0x = Math.floorDiv(fx, CITY_CELL), c0z = Math.floorDiv(fz, CITY_CELL);
        int sp = cellSpan(range);
        CityNearSnap snap = nearSnap;
        if (snap == null || snap.c0x != c0x || snap.c0z != c0z || snap.sp != sp) {
            int max = (2 * sp + 1) * (2 * sp + 1);
            int[][] arr = new int[max][];
            int n = 0;
            for (int ix = -sp; ix <= sp; ix++) for (int iz = -sp; iz <= sp; iz++) {
                int[] ct = cityCenter(c0x + ix, c0z + iz);
                if (ct != null) arr[n++] = ct;
            }
            snap = new CityNearSnap(c0x, c0z, sp, n, arr);
            nearSnap = snap;
        }
        int[] best = null;
        float bestD = range * range;
        final int[][] cs = snap.centers;
        for (int i = 0; i < snap.count; i++) {
            int[] ct = cs[i];
            float dx = ct[0] - x, dz = ct[1] - z;
            float dd = dx * dx + dz * dz;
            if (dd < bestD) { bestD = dd; best = ct; }
        }
        return best;
    }

    private static float cityHash(int[] ct, int a, int b, int salt) {
        return Noise.hash2(ct[0] * 17 + a * 31 + salt, ct[1] * 13 + b * 47 - salt, (int) (ct[3] * 733 + ct[4] * 977 + salt * 131));
    }

    private static boolean lotSkipped(int[] ct, int lx, int lz) {
        return cityHash(ct, lx, lz, 3311) < 0.10f;
    }

    /** Returns block at (dx,dz,h) above city base (h=0 -> baseY+1), or -1 for leave air. */
    private static int cityBlockAt(int[] ct, int dx, int dz, int h) {
        final int R = CITY_R;
        int adx = Math.abs(dx), adz = Math.abs(dz);
        if (adx > R || adz > R) return -1;
        int baseY = ct[2];
        // gate plaques on the outer wall line
        boolean ring = (adx >= R - 1) || (adz >= R - 1);
        boolean corner = adx >= R - 2 && adz >= R - 2;
        if (ring) {
            boolean gateX = adz >= R - 1 && adx <= 2;
            boolean gateZ = adx >= R - 1 && adz <= 2;
            if (corner) {
                if (h <= 9) return h == 9 ? Blocks.GOLD_GLAZED : (h == 4 ? Blocks.RED_PILLAR : (h == 0 ? Blocks.HANBAIYU : Blocks.QINGBRICK));
                return h == 10 && ((dx + dz) & 1) == 0 ? Blocks.GOLD_GLAZED : -1;
            }
            if (gateX || gateZ) {
                boolean opening = (gateX && adx <= 1) || (gateZ && adz <= 1);
                if (opening) {
                    if (h <= 3) return 0;
                    if (h == 4) {
                        boolean plaque = (gateX && adz == R - 1 && adx == 0) || (gateZ && adx == R - 1 && adz == 0);
                        return plaque ? Blocks.SIGN_LARGE : Blocks.HANBAIYU;
                    }
                    if (h == 5) return Blocks.GOLD_GLAZED;
                    return -1;
                }
                if (h <= 5) return h == 0 ? Blocks.HANBAIYU : Blocks.QINGBRICK;
                if (h == 6) return ((dx + dz) & 1) == 0 ? Blocks.GOLD_GLAZED : -1;
                return -1;
            }
            if (h <= 6) return h == 0 ? Blocks.HANBAIYU : Blocks.QINGBRICK;
            if (h == 7) return ((dx + dz) & 1) == 0 ? Blocks.GREEN_GLAZED : -1;
            return -1;
        }
        if (adx > R - 1 && adz > R - 1) return -1;
        // central well + pavilion roof
        if (adx <= 2 && adz <= 2) {
            if (h == 0) return (adx == 0 && adz == 0) ? Blocks.WATER : Blocks.HANBAIYU;
            if (h <= 2) return (adx == 2 && adz == 2) ? Blocks.RED_PILLAR : -1;
            if (h == 3) return (adx == 2 || adz == 2) ? Blocks.GREEN_GLAZED : -1;
            if (h == 4) return Blocks.GOLD_GLAZED;
            return -1;
        }
        // street lanterns on both sides of the cross roads
        int lzPos = adz % 9;
        if (h <= 1 && ((adx == 3 && adz >= 5 && adz <= R - 3 && lzPos == 4) || (adz == 3 && adx >= 5 && adx <= R - 3 && (adx % 9) == 4))) {
            return h == 0 ? Blocks.RED_PILLAR : Blocks.LANTERN;
        }
        // residential lots in four quadrants
        if (adx >= 4 && adx <= 24 && adz >= 4 && adz <= 24) {
            int lotX = (dx >= 0 ? 1 : -1) * (adx >= 14 ? 19 : 9);
            int lotZ = (dz >= 0 ? 1 : -1) * (adz >= 14 ? 19 : 9);
            if (lotSkipped(ct, lotX, lotZ)) return -1;
            int hlx = dx - lotX, hlz = dz - lotZ;
            int ax = Math.abs(hlx), az = Math.abs(hlz);
            if (ax <= 5 && az <= 5) {
                int roofMat = cityHash(ct, lotX, lotZ, 771) < 0.42f ? Blocks.GOLD_GLAZED : Blocks.GREEN_GLAZED;
                if (h >= 4 && h <= 9) {
                    boolean roof = (h == 4 && ax <= 5 && az <= 5) || (h == 5 && ax <= 4 && az <= 4)
                            || (h == 6 && ax <= 3 && az <= 3) || (h == 7 && ax <= 2 && az <= 2)
                            || (h == 8 && ax <= 1 && az <= 1) || (h == 9 && ax == 0 && az <= 1);
                    // 1.7.0: ridge trimmed with gilded glazed tiles
                    if (roof) return (h >= 8) ? Blocks.GOLD_GLAZED : roofMat;
                    return -1;
                }
                if (ax <= 4 && az <= 4 && h <= 3) {
                    boolean edge = ax == 4 || az == 4;
                    if (h == 0) return (hlz == 4 && ax == 0) ? 0 : Blocks.PLANKS;
                    if (edge) {
                        boolean door = cityHash(ct, lotX, lotZ, 553) < 0.55f;
                        if (hlz == 4 && ax == 0 && h <= 1) return door ? Blocks.RED_DOOR : 0;
                        if ((ax == 4 && az == 4) || (hlx == 0 && az == 4) || (hlz == 0 && ax == 4)) return Blocks.RED_PILLAR;
                        if (h == 0) return Blocks.HANBAIYU;
                        if (h == 3) return Blocks.QINGBRICK;
                        return (ax == az || (ax == 4 && (az == 2)) || (az == 4 && (ax == 2))) ? Blocks.CARVED_WINDOW : Blocks.CARVED_WINDOW;
                    }
                    if (hlx == 0 && hlz == -2 && h == 2) return Blocks.LANTERN;
                    return -1;
                }
            }
        }
        return -1;
    }

    /** Stamps any ancient city overlapping this chunk (flattened ground, walls, gates, towers, houses, lanterns, well). */
    private boolean stampCities(Chunk c, int baseWx, int baseWz, int[][] heights) {
        final int R = CITY_R;
        int minCellX = Math.floorDiv(baseWx - R - 4, CITY_CELL), maxCellX = Math.floorDiv(baseWx + Chunk.SX + R + 4, CITY_CELL);
        int minCellZ = Math.floorDiv(baseWz - R - 4, CITY_CELL), maxCellZ = Math.floorDiv(baseWz + Chunk.SZ + R + 4, CITY_CELL);
        boolean any = false;
        for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
            for (int cellZ = minCellZ; cellZ <= maxCellZ; cellZ++) {
                int[] ct = cityCenter(cellX, cellZ);
                if (ct == null) continue;
                int cx = ct[0], cz = ct[1], baseY = ct[2];
                if (baseWx + Chunk.SX <= cx - R || baseWx >= cx + R || baseWz + Chunk.SZ <= cz - R || baseWz >= cz + R) continue;
                any = true;
                for (int lz = 0; lz < Chunk.SZ; lz++) {
                    for (int lx = 0; lx < Chunk.SX; lx++) {
                        int wx = baseWx + lx, wz = baseWz + lz;
                        int dx = wx - cx, dz = wz - cz;
                        int adx = Math.abs(dx), adz = Math.abs(dz);
                        if (adx > R + 1 || adz > R + 1) continue;
                        int h0 = heights[lx][lz];
                        // clear terrain above the city terrace and fill depressions below it
                        for (int y = Math.min(h0, baseY) + 1; y <= Math.max(h0, baseY); y++) {
                            c.set(lx, y, lz, h0 < baseY ? (y == baseY ? Blocks.STONE_BRICKS : Blocks.DIRT) : 0);
                        }
                        for (int y = baseY + 1; y <= Math.min(Chunk.MAX_Y - 2, baseY + 12); y++) c.set(lx, y, lz, 0);
                        int ground;
                        if (adx <= 2 || adz <= 2) {
                            ground = ((dx * 3 + dz * 5) & 3) == 0 ? Blocks.HANBAIYU : Blocks.QINGBRICK;
                        } else {
                            boolean lotFloor = false;
                            if (adx >= 4 && adx <= 23 && adz >= 4 && adz <= 23) {
                                int lotX = (dx >= 0 ? 1 : -1) * (adx >= 14 ? 19 : 9);
                                int lotZ = (dz >= 0 ? 1 : -1) * (adz >= 14 ? 19 : 9);
                                if (!lotSkipped(ct, lotX, lotZ) && Math.abs(dx - lotX) <= 4 && Math.abs(dz - lotZ) <= 4) lotFloor = true;
                            }
                            ground = lotFloor ? Blocks.PLANKS : Blocks.MOSS_STONE;
                        }
                        c.set(lx, baseY, lz, ground);
                        for (int h = 0; h <= 11; h++) {
                            int b = cityBlockAt(ct, dx, dz, h);
                            if (b >= 0) c.set(lx, baseY + 1 + h, lz, b);
                        }
                        c.surface[lz * Chunk.SX + lx] = baseY;
                    }
                }
            }
        }
        return any;
    }

    private void plantTrees(Chunk c, int baseWx, int baseWz, int[][] heights) {
        int seedInt = (int) (seed ^ (seed >>> 32));
        for (int z = 3; z <= 12; z++) {
            for (int x = 3; x <= 12; x++) {
                int wx = baseWx + x, wz = baseWz + z;
                int h = heights[x][z];
                if (h < SEA_LEVEL || h > Chunk.MAX_Y - 16) continue;
                int ground = c.get(x, h, z);
                boolean grass = ground == Blocks.GRASS || ground == Blocks.MOSS_STONE;
                boolean snow = ground == Blocks.SNOW;
                boolean sand = ground == Blocks.SAND;
                if (!grass && !snow && !sand) continue;
                int bio = biomeAt(wx, wz);
                float r = Noise.hash2(wx, wz, seedInt + 777);
                float cluster = n2.noise2(wx * 0.055f + 3, wz * 0.055f - 7);
                boolean pine = false, plum = false, bamboo = false, peach = false, willow = false, cherry = false;
                switch (bio) {
                    case BIOME_SNOW:
                        if (snow && r < 0.016f) pine = true;
                        else if (r < 0.020f) plum = true;
                        else if (r < 0.024f) pine = true;
                        break;
                    case BIOME_ISLANDS:
                        if (h <= SEA_LEVEL + 1) continue;
                        if (r < 0.010f) pine = true;
                        else if (r < 0.018f) cherry = true;
                        else if (r < 0.026f) peach = true;
                        else if (r < 0.034f) plum = true;
                        else if (r < 0.052f && h < 46 && !sand) bamboo = true;
                        break;
                    case BIOME_OCEAN:
                        if (h <= SEA_LEVEL + 1 || h > SEA_LEVEL + 28) continue;
                        if (r < 0.012f) pine = true;
                        else if (r < 0.020f) peach = true;
                        else if (r < 0.028f) plum = true;
                        else if (r < 0.052f && h < 44 && !sand) bamboo = true;
                        else if (r < 0.064f) willow = true;
                        break;
                    case BIOME_DESERT:
                        // 大漠绿洲：只在贴近水面的低洼沙地长柳树/桃树
                        if (h > SEA_LEVEL + 1) continue;
                        if (r < 0.035f) willow = true;
                        else if (r < 0.060f) peach = true;
                        break;
                    case BIOME_JIANGNAN:
                        if (h <= SEA_LEVEL) continue;
                        if (r < 0.016f) willow = true;
                        else if (r < 0.032f) peach = true;
                        else if (r < 0.046f) cherry = true;
                        else if (r < 0.058f) plum = true;
                        else if (r < 0.072f) pine = true;
                        break;
                    case BIOME_BAMBOO:
                        if (r < 0.010f) pine = true;
                        else if (r < 0.021f) peach = true;
                        else if (r < 0.031f) willow = true;
                        else if (r < 0.037f) plum = true;
                        else if (r < 0.043f) cherry = true;
                        else if (!snow && h < 46 && r > 0.86f && cluster > -0.12f && !sand) bamboo = true;
                        break;
                    case BIOME_PLAINS:
                        if (r < 0.018f) peach = true;
                        else if (r < 0.032f) cherry = true;
                        else if (r < 0.046f && h <= SEA_LEVEL + 4) willow = true;
                        else if (r < 0.054f) plum = true;
                        break;
                    case BIOME_PLATEAU:
                        if (r < 0.016f) pine = true;
                        else if (r < 0.026f) plum = true;
                        else if (r < 0.036f) cherry = true;
                        else if (h <= SEA_LEVEL + 3 && r < 0.046f) willow = true;
                        break;
                    case BIOME_MOUNTAINS:
                        if (h >= 86) continue;
                        if (r < 0.014f && h < 72) pine = true;
                        else if (r < 0.022f) plum = true;
                        break;
                    case BIOME_BASIN:
                        if (h <= SEA_LEVEL + 1) { if (r < 0.024f) willow = true; }
                        else if (r < 0.020f) peach = true;
                        else if (r < 0.036f) cherry = true;
                        else if (r < 0.052f) willow = true;
                        else if (r < 0.064f && !sand) bamboo = true;
                        else if (r < 0.072f) plum = true;
                        break;
                    default: // SHANSHUI
                        if (r < 0.0085f && h < 72) pine = true;
                        else if (r < 0.0145f) plum = true;
                        else if (r < 0.0235f && h < 68) peach = true;
                        else if (r < 0.0315f && h < 64) cherry = true;
                        else if (r < 0.0395f && h <= SEA_LEVEL + 4) willow = true;
                        else if (r < 0.0605f && h < 44 && cluster > -0.02f && !snow && !sand) bamboo = true;
                }
                if (pine) growPine(c, x, h + 1, z, 4 + (int) (Noise.hash2(wx, wz, seedInt + 31) * 3.99f));
                else if (plum) growPlum(c, x, h + 1, z, 3 + (int) (Noise.hash2(wx, wz, seedInt + 53) * 2.2f));
                else if (peach) growPeach(c, x, h + 1, z, 4 + (int) (Noise.hash2(wx, wz, seedInt + 61) * 1.9f));
                else if (cherry) growCherry(c, x, h + 1, z, 5 + (int) (Noise.hash2(wx, wz, seedInt + 67) * 1.9f));
                else if (willow) growWillow(c, x, h + 1, z, 6 + (int) (Noise.hash2(wx, wz, seedInt + 71) * 1.9f));
                else if (bamboo) growBamboo(c, x, h, z, heights, wx, wz, seedInt);
            }
        }
    }

    /** 1.9.0 桃树：暖褐树干，粉白云团状花冠。 */
    private void growPeach(Chunk c, int x, int y, int z, int height) {
        if (c.get(x, y, z) != 0) return;
        height = Math.max(3, Math.min(6, height));
        for (int i = 0; i < height; i++) c.set(x, y + i, z, Blocks.PEACH_LOG);
        int top = y + height - 1;
        int salt = x * 37 + z * 23 + (int) seed;
        for (int dy = -1; dy <= 1; dy++) {
            int rad = dy == 1 ? 1 : (dy == 0 ? 2 : 2);
            for (int dz = -rad; dz <= rad; dz++) {
                for (int dx = -rad; dx <= rad; dx++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    if (ax + az > rad + 1) continue;
                    if (rad == 2 && ax == 2 && az == 2) continue;
                    if (dx == 0 && dz == 0 && dy < 0) continue;
                    if (Noise.hash2(x + dx + salt, z + dz + dy * 17, salt) < 0.16f && ax + az >= rad) continue;
                    leaf(c, x + dx, top + dy, z + dz, Blocks.PEACH_LEAVES);
                }
            }
        }
        leaf(c, x, top + 2, z, Blocks.PEACH_LEAVES);
        leaf(c, x + 1, top + 1, z, Blocks.PEACH_LEAVES);
        leaf(c, x - 1, top + 1, z, Blocks.PEACH_LEAVES);
        leaf(c, x, top + 1, z + 1, Blocks.PEACH_LEAVES);
        leaf(c, x, top + 1, z - 1, Blocks.PEACH_LEAVES);
    }

    /** 1.9.0 樱花树：深樱褐树干，层叠宽大的粉白花盖。 */
    private void growCherry(Chunk c, int x, int y, int z, int height) {
        if (c.get(x, y, z) != 0) return;
        height = Math.max(4, Math.min(7, height));
        for (int i = 0; i < height; i++) c.set(x, y + i, z, Blocks.CHERRY_LOG);
        int top = y + height - 1;
        int salt = x * 41 + z * 29 + (int) seed;
        for (int dy = -2; dy <= 1; dy++) {
            int rad = (dy == 1) ? 2 : (dy == -2 ? 2 : 3);
            for (int dz = -rad; dz <= rad; dz++) {
                for (int dx = -rad; dx <= rad; dx++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    if (rad == 3 && ax == 3 && az == 3) continue;
                    if (ax + az > rad + 1) continue;
                    if (rad == 2 && ax == 2 && az == 2 && Noise.hash2(x + dx + salt, z + dz - salt, salt) < 0.5f) continue;
                    if (dx == 0 && dz == 0 && dy < 1) continue;
                    if (Noise.hash2(x + dx + salt, z + dz + dy * 19, salt + 5) < 0.18f) continue;
                    leaf(c, x + dx, top + dy, z + dz, Blocks.CHERRY_LEAVES);
                }
            }
        }
        leaf(c, x, top + 2, z, Blocks.CHERRY_LEAVES);
        leaf(c, x + 1, top + 2, z, Blocks.CHERRY_LEAVES);
        leaf(c, x, top + 2, z - 1, Blocks.CHERRY_LEAVES);
    }

    /** 1.9.0 柳树：灰绿树干，圆冠与垂落水面的柳条。 */
    private void growWillow(Chunk c, int x, int y, int z, int height) {
        if (c.get(x, y, z) != 0) return;
        height = Math.max(5, Math.min(8, height));
        for (int i = 0; i < height; i++) c.set(x, y + i, z, Blocks.WILLOW_LOG);
        int top = y + height - 1;
        int salt = x * 43 + z * 31 + (int) seed;
        for (int dy = -1; dy <= 1; dy++) {
            int rad = dy == 1 ? 1 : 2;
            for (int dz = -rad; dz <= rad; dz++) {
                for (int dx = -rad; dx <= rad; dx++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    if (ax + az > rad + 1) continue;
                    if (dx == 0 && dz == 0 && dy < 0) continue;
                    if (Noise.hash2(x + dx + salt, z + dz + dy * 11, salt) < 0.16f && ax + az == rad) continue;
                    leaf(c, x + dx, top + dy, z + dz, Blocks.WILLOW_LEAVES);
                }
            }
        }
        leaf(c, x, top + 2, z, Blocks.WILLOW_LEAVES);
        // 垂柳：沿树冠外圈垂下 2~4 格柳条
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (ax < 1 && az < 1) continue;
                if (ax + az > 3) continue;
                if (ax == 2 && az == 2) continue;
                float r = Noise.hash2(x + dx + salt * 3, z + dz - salt, salt + 77);
                if (r < 0.32f) continue;
                int len = 1 + (int) (r * 3.4f);
                for (int k = 0; k < len; k++) {
                    int ly = top - 1 - k;
                    if (ly <= y + 2) break;
                    if (c.get(x + dx, ly, z + dz) == 0) c.set(x + dx, ly, z + dz, Blocks.WILLOW_LEAVES);
                }
            }
        }
    }

    private void leaf(Chunk c, int x, int y, int z, int id) {
        if (x >= 0 && x < Chunk.SX && z >= 0 && z < Chunk.SZ && y > Chunk.MIN_Y && y < Chunk.MAX_Y) {
            if (c.get(x, y, z) == 0) c.set(x, y, z, id);
        }
    }

    private void growPine(Chunk c, int x, int y, int z, int height) {
        if (c.get(x, y, z) != 0) return;
        height = Math.min(height, 6);
        for (int i = 0; i < height; i++) c.set(x, y + i, z, Blocks.LOG);
        int top = y + height - 1;
        for (int dy = -3; dy <= 1; dy++) {
            int ly = top + dy;
            int rad = dy >= 0 ? 1 : (dy == -3 ? 1 : 2);
            if (dy == -3) rad = 2;
            for (int dz = -rad; dz <= rad; dz++) {
                for (int dx = -rad; dx <= rad; dx++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    if (ax + az > rad + 1) continue;
                    if (rad == 2 && ax == 2 && az == 2) continue;
                    if (dy == 1 && (ax + az > 1)) continue;
                    if (dx == 0 && dz == 0 && ly <= top) continue;
                    leaf(c, x + dx, ly, z + dz, Blocks.LEAVES);
                }
            }
        }
        leaf(c, x, top + 1, z, Blocks.LEAVES);
    }

    private void growPlum(Chunk c, int x, int y, int z, int height) {
        if (c.get(x, y, z) != 0) return;
        for (int i = 0; i < height; i++) c.set(x, y + i, z, Blocks.PLUM_LOG);
        int top = y + height - 1;
        int salt = x * 31 + z * 17 + (int) seed;
        for (int dy = -1; dy <= 1; dy++) {
            int rad = dy == 1 ? 1 : 2;
            for (int dz = -rad; dz <= rad; dz++) {
                for (int dx = -rad; dx <= rad; dx++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    if (ax + az > rad + 1) continue;
                    if (dx == 0 && dz == 0 && dy < 0) continue;
                    if (Noise.hash2(x + dx + salt, z + dz + dy * 13, salt) < 0.22f && ax + az == rad + 1) continue;
                    leaf(c, x + dx, top + dy, z + dz, Blocks.PLUM_BLOSSOM);
                }
            }
        }
        leaf(c, x, top + 2, z, Blocks.PLUM_BLOSSOM);
    }

    private void growBamboo(Chunk c, int x, int h, int z, int[][] heights, int wx, int wz, int seedInt) {
        for (int k = 0; k < 3; k++) {
            int ox = 0, oz = 0;
            if (k > 0) {
                float r = Noise.hash2(wx + k * 7, wz - k * 11, seedInt + 91);
                ox = r < 0.33f ? -1 : (r < 0.66f ? 1 : 0);
                float r2 = Noise.hash2(wx - k * 5, wz + k * 3, seedInt + 191);
                oz = r2 < 0.5f ? -1 : 1;
            }
            int lx = x + ox, lz = z + oz;
            if (lx < 0 || lx >= Chunk.SX || lz < 0 || lz >= Chunk.SZ) continue;
            int base = heights[lx][lz];
            if (base < SEA_LEVEL || base > h + 1) continue;
            int b = c.get(lx, base, lz);
            if (b != Blocks.GRASS && b != Blocks.MOSS_STONE) continue;
            if (c.get(lx, base + 1, lz) != 0) continue;
            int len = 5 + (int) (Noise.hash2(wx + lx, wz + lz, seedInt + 7 + k) * 4.99f);
            len = Math.min(len, Chunk.MAX_Y - base - 3);
            for (int i = 1; i <= len; i++) c.set(lx, base + i, lz, Blocks.BAMBOO);
            // a couple of leaves
            leaf(c, lx + 1, base + len - 1, lz, Blocks.BAMBOO);
            leaf(c, lx, base + len - 2, lz - 1, Blocks.BAMBOO);
            leaf(c, lx - 1, base + len - 3, lz, Blocks.BAMBOO);
        }
    }

    /** Spawn point on dry, fairly flat land near the origin. */
    public int[] findSpawn() {
        int bestX = 0, bestZ = 0, bestScore = Integer.MIN_VALUE;
        final int[][] DIRS = {{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
        for (int r = 6; r <= 96; r += 3) {
            for (int a = 0; a < 16; a++) {
                double ang = a * Math.PI / 8.0 + r * 0.13;
                int x = (int) Math.round(Math.cos(ang) * r);
                int z = (int) Math.round(Math.sin(ang) * r);
                int h = heightAt(x, z);
                if (h <= SEA_LEVEL + 1 || h > 82) continue;
                // Prefer a level clearing: measure the local relief around the candidate column.
                int relief = 0;
                for (int k = 0; k < 8; k++) {
                    int dx = DIRS[k][0], dz = DIRS[k][1];
                    relief = Math.max(relief, Math.abs(heightAt(x + dx * 2, z + dz * 2) - h));
                    relief = Math.max(relief, Math.abs(heightAt(x + dx * 4, z + dz * 4) - h));
                }
                // Prefer a spot that looks out over a valley rather than into a hillside.
                int open = 0;
                boolean nearWater = false;
                for (int k = 0; k < 8; k++) {
                    int dx = DIRS[k][0], dz = DIRS[k][1];
                    int far = heightAt(x + dx * 11, z + dz * 11);
                    if (far < h - 1) open++;
                    if (heightAt(x + dx * 9, z + dz * 9) <= SEA_LEVEL) nearWater = true;
                }
                int slope = Math.max(Math.abs(heightAt(x + 1, z) - h), Math.abs(heightAt(x, z + 1) - h));
                // Avoid spawning inside a bamboo grove or under a trunk: keep a small clearing around the player.
                int seedInt = (int) (seed ^ (seed >>> 32));
                int treeCnt = 0;
                for (int dx = -6; dx <= 6; dx += 2) for (int dz = -6; dz <= 6; dz += 2) {
                    if (Noise.hash2(x + dx, z + dz, seedInt + 777) < 0.034f) treeCnt++;
                }
                int score = 118 - relief * 7 - slope * 8 - Math.abs(h - 38) * 2 - r / 2 + open * 4 + (nearWater ? 15 : 0) - treeCnt * 4;
                if (score > bestScore) { bestScore = score; bestX = x; bestZ = z; }
            }
        }
        int h = heightAt(bestX, bestZ);
        return new int[]{ bestX, Math.max(h + 1, SEA_LEVEL + 1), bestZ };
    }

    /** Picks the yaw that looks out over the most open, downhill vista from a spawn column. */
    public float bestVistaYaw(int[] sp) {
        float bestYaw = 35f, bestScore = Float.MAX_VALUE;
        int h0 = heightAt(sp[0], sp[2]);
        int seedInt = (int) (seed ^ (seed >>> 32));
        for (int i = 0; i < 24; i++) {
            float yaw = i * 15f;
            float r = (float) Math.toRadians(yaw);
            float dx = (float) -Math.sin(r), dz = (float) -Math.cos(r);
            float sum = 0f;
            for (int d = 3; d <= 21; d += 2) {
                int sx = Math.round(sp[0] + dx * d), sz = Math.round(sp[2] + dz * d);
                int h = heightAt(sx, sz);
                sum += (h - h0) + Math.max(0, h - h0) * 1.6f;
                if (d <= 15 && Noise.hash2(sx, sz, seedInt + 777) < 0.034f) sum += 22f;
            }
            if (sum < bestScore) { bestScore = sum; bestYaw = yaw; }
        }
        return bestYaw;
    }

    /** Deterministic GenView for populators, backed by the chunk currently being generated. */
    private final class GenView implements WorldGenView {
        private final Chunk c;
        GenView(Chunk c) { this.c = c; }
        @Override public long getSeed() { return seed; }
        @Override public int getBlock(int x, int y, int z) { return c.get(x, y, z); }
        @Override public void setBlock(int x, int y, int z, int id) {
            if (x >= 0 && x < Chunk.SX && z >= 0 && z < Chunk.SZ && y > Chunk.MIN_Y && y < Chunk.MAX_Y) c.set(x, y, z, id);
        }
        @Override public int getSurfaceY(int x, int z) {
            return c.surface[Math.max(0, Math.min(15, z)) * Chunk.SX + Math.max(0, Math.min(15, x))];
        }
        @Override public int getSeaLevel() { return SEA_LEVEL; }
        @Override public int hash(int x, int y, int z, int salt) {
            return (int) (Noise.hash2(x * 31 + (int) seed, y * 17 + z * 13, salt) * 0x7fffffff);
        }
    }
}
