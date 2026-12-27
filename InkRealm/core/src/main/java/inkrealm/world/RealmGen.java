package inkrealm.world;

/**
 * 1.10.14 幽冥地府 / 九霄天庭维度：以世界远端坐标作为独立位面，共用同一存档与区块系统。
 * 地府：熔岩湖遍布的赤黑冥土，中心有幽冥门与阎罗殿。
 * 天庭：云海上的浮空玉台与金桥，中心南天门，三座偏殿各有一位大天尊。
 */
public final class RealmGen {
    public static final int DIM_OVERWORLD = 0, DIM_UNDERWORLD = 1, DIM_HEAVEN = 2;
    public static final int WORLD_SPLIT = 500000;
    public static final int UNDER_X = 1_000_000, HEAVEN_X = -1_000_000;
    public static final int UNDER_HUB_Y = 35, HEAVEN_HUB_Y = 84;
    public static final int LAVA_LEVEL = 31;
    public static final int PORTAL_Z = -3;
    public static final int UNDER_ARENA_Z = 36;
    public static final int HEAVEN_ARENA_DX = 44, HEAVEN_ARENA_Z = 44;
    public static final int VOID_Y = Integer.MIN_VALUE;

    private static final Noise RN = new Noise(0x1A2B3C4D5E6F7788L);

    private RealmGen() {}

    public static int dimensionAt(int x, int z) {
        if (x >= WORLD_SPLIT) return DIM_UNDERWORLD;
        if (x <= -WORLD_SPLIT) return DIM_HEAVEN;
        return DIM_OVERWORLD;
    }

    public static String dimensionName(int dim) {
        return dim == DIM_UNDERWORLD ? "幽冥地府" : (dim == DIM_HEAVEN ? "九霄天庭" : "人间");
    }

    /** World coordinate where the player steps out of the return portal in each realm. */
    public static float spawnX(int dim) { return (dim == DIM_UNDERWORLD ? UNDER_X : HEAVEN_X) + 0.5f; }
    public static float spawnY(int dim) { return (dim == DIM_UNDERWORLD ? UNDER_HUB_Y : HEAVEN_HUB_Y) + 1.02f; }
    public static float spawnZ(int dim) { return PORTAL_Z + 2.0f; }

    /** Returns the floor height of a stamped hub/arena/bridge, or VOID_Y when not inside a structure. */
    public static int structureFloorAt(int dim, int x, int z) {
        if (dim == DIM_UNDERWORLD) {
            if (disk(x, z, UNDER_X, 0, 11)) return UNDER_HUB_Y;
            if (disk(x, z, UNDER_X, UNDER_ARENA_Z, 12)) return UNDER_HUB_Y;
            if (Math.abs(x - UNDER_X) <= 1 && z >= 10 && z <= UNDER_ARENA_Z - 8) return UNDER_HUB_Y;
            return VOID_Y;
        }
        if (dim == DIM_HEAVEN) {
            if (disk(x, z, HEAVEN_X, 0, 12)) return HEAVEN_HUB_Y;
            if (disk(x, z, HEAVEN_X + HEAVEN_ARENA_DX, 0, 12)) return HEAVEN_HUB_Y;
            if (disk(x, z, HEAVEN_X - HEAVEN_ARENA_DX, 0, 12)) return HEAVEN_HUB_Y;
            if (disk(x, z, HEAVEN_X, HEAVEN_ARENA_Z, 12)) return HEAVEN_HUB_Y;
            if (Math.abs(z) <= 1 && Math.abs(x - HEAVEN_X) <= HEAVEN_ARENA_DX + 1) return HEAVEN_HUB_Y;
            if (Math.abs(x - HEAVEN_X) <= 1 && z >= 11 && z <= HEAVEN_ARENA_Z + 1) return HEAVEN_HUB_Y;
            return VOID_Y;
        }
        return VOID_Y;
    }

    private static boolean disk(int x, int z, int cx, int cz, int r) {
        int dx = x - cx, dz = z - cz;
        return dx * dx + dz * dz <= r * r;
    }

    /** Top solid block for a realm column (not counting lava). Heaven void columns return VOID_Y. */
    public static int heightAt(int dim, int x, int z) {
        if (dim == DIM_UNDERWORLD) {
            int sf = structureFloorAt(dim, x, z);
            if (sf != VOID_Y) return sf;
            float lake = RN.fbm2(x * 0.0062f + 301f, z * 0.0062f - 217f, 2);
            float hill = RN.fbm2(x * 0.021f - 47f, z * 0.021f + 83f, 2);
            float ridge = RN.noise2(x * 0.043f + 9f, z * 0.043f - 31f);
            if (lake < -0.035f) return 22 + (int) (hill * 2.2f + ridge * 1.5f); // 熔岩海盆
            return 35 + (int) (hill * 4.8f + ridge * 1.8f + Math.max(0f, lake) * 4f);
        }
        if (dim == DIM_HEAVEN) {
            int sf = structureFloorAt(dim, x, z);
            if (sf != VOID_Y) return sf;
            float isle = RN.fbm2(x * 0.0078f + 501f, z * 0.0078f - 803f, 2);
            float detail = RN.fbm2(x * 0.022f - 13f, z * 0.022f + 57f, 2);
            if (isle < -0.045f) return VOID_Y;
            float top = 76f + isle * 17f + detail * 6f;
            return Math.max(70, Math.min(103, (int) top));
        }
        return VOID_Y;
    }

    /** Generates a full 16x428x16 chunk for the underworld or heaven. */
    public static void generate(Chunk c, int baseWx, int baseWz, int dim) {
        int[] heights = new int[Chunk.SX * Chunk.SZ];
        for (int z = 0; z < Chunk.SZ; z++) {
            for (int x = 0; x < Chunk.SX; x++) {
                int wx = baseWx + x, wz = baseWz + z;
                int h = heightAt(dim, wx, wz);
                heights[z * Chunk.SX + x] = h;
                if (dim == DIM_UNDERWORLD) fillUnderColumn(c, x, z, wx, wz, h);
                else fillHeavenColumn(c, x, z, wx, wz, h);
            }
        }
        stampDecorations(c, baseWx, baseWz, dim, heights);
        stampHubPortal(c, baseWx, baseWz, dim);
        c.generated = true;
    }

    private static void fillUnderColumn(Chunk c, int x, int z, int wx, int wz, int h) {
        if (h <= VOID_Y) return;
        int yMin = Chunk.MIN_Y;
        int yBed = Math.min(h, yMin + 3);
        for (int y = yMin; y <= yBed; y++) c.set(x, y, z, Blocks.BEDROCK);
        int stoneTop = Math.max(yBed + 1, h - 3);
        for (int y = yBed + 1; y <= stoneTop; y++) c.set(x, y, z, (y & 7) == 0 ? Blocks.STONE_DARK : Blocks.NETHER_BRICK);
        float patch = RN.noise2(wx * 0.055f + 17f, wz * 0.055f - 29f);
        int top = patch > 0.33f ? Blocks.SOUL_SAND : Blocks.NETHER_BRICK;
        for (int y = stoneTop + 1; y <= h; y++) c.set(x, y, z, top);
        int surface = h;
        if (h < LAVA_LEVEL) {
            for (int y = h + 1; y <= LAVA_LEVEL; y++) c.set(x, y, z, Blocks.LAVA);
            // 少量熔岩上的黑色玄武岩礁
            if (h == LAVA_LEVEL - 1 && hash(wx, wz, 711) > 0.86f) c.set(x, LAVA_LEVEL - 1, z, Blocks.NETHER_BRICK);
            surface = Math.max(h, LAVA_LEVEL);
        } else if (h > LAVA_LEVEL + 2 && hash(wx, wz, 733) > 0.9975f && c.get(x, h + 1, z) == Blocks.AIR) {
            c.set(x, h + 1, z, Blocks.HELL_FIRE);
        }
        c.surface[z * Chunk.SX + x] = surface;
    }

    private static void fillHeavenColumn(Chunk c, int x, int z, int wx, int wz, int h) {
        if (h <= VOID_Y) { c.surface[z * Chunk.SX + x] = 0; return; }
        int thick = 5 + (int) (hash(wx, wz, 811) * 3f);
        int y0 = Math.max(Chunk.MIN_Y + 1, h - thick);
        for (int y = y0; y <= h; y++) {
            int id;
            if (y == h) {
                float p = RN.noise2(wx * 0.07f - 8f, wz * 0.07f + 21f);
                id = p > 0.38f ? Blocks.HEAVEN_BRICK : (p < -0.34f ? Blocks.CLOUD_BLOCK : Blocks.HEAVEN_STONE);
            } else {
                id = ((y - y0) & 1) == 0 ? Blocks.HEAVEN_STONE : Blocks.CLOUD_BLOCK;
            }
            c.set(x, y, z, id);
        }
        c.surface[z * Chunk.SX + x] = h;
        // 浮空仙岛上的祥云灯柱 / 玉柱
        if (hash(wx, wz, 829) > 0.9982f) {
            int topY = Math.min(Chunk.MAX_Y - 9, h + 5);
            for (int y = h + 1; y < topY; y++) c.set(x, y, z, Blocks.HEAVEN_PILLAR);
            c.set(x, topY, z, Blocks.CLOUD_BLOCK);
            c.set(x, topY + 1, z, Blocks.CLOUD_BLOCK);
        }
    }

    /** Stamps the return portal at the realm hub and clears a safe landing apron around it. */
    private static void stampHubPortal(Chunk c, int baseWx, int baseWz, int dim) {
        int baseX = dim == DIM_UNDERWORLD ? UNDER_X : HEAVEN_X;
        int floor = dim == DIM_UNDERWORLD ? UNDER_HUB_Y : HEAVEN_HUB_Y;
        int pz = PORTAL_Z;
        // clear the portal interior and approach corridor
        for (int z = pz; z <= pz + 4; z++) {
            for (int x = baseX - 3; x <= baseX + 2; x++) {
                for (int y = floor + 1; y <= floor + 9; y++) put(c, baseWx, baseWz, x, y, z, Blocks.AIR);
            }
        }
        // obsidian frame around a 4-wide x 3-high opening (outer 6 x 5)
        for (int x = baseX - 3; x <= baseX + 2; x++) {
            for (int y = floor; y <= floor + 4; y++) {
                boolean frame = x == baseX - 3 || x == baseX + 2 || y == floor || y == floor + 4;
                if (frame) put(c, baseWx, baseWz, x, y, pz, Blocks.OBSIDIAN);
                else put(c, baseWx, baseWz, x, y, pz, dim == DIM_UNDERWORLD ? Blocks.UNDERWORLD_PORTAL : Blocks.HEAVEN_PORTAL);
            }
        }
        // little gateway pylons flanking the frame
        for (int side = -1; side <= 1; side += 2) {
            for (int y = floor + 1; y <= floor + 6; y++) put(c, baseWx, baseWz, baseX + side * 5, y, pz, Blocks.OBSIDIAN);
            put(c, baseWx, baseWz, baseX + side * 5, floor + 1, pz + 1, Blocks.HELL_FIRE);
        }
    }

    /** Stamped floors override natural terrain so hubs, bridges and boss arenas are flat, lit and connected. */
    private static void stampDecorations(Chunk c, int baseWx, int baseWz, int dim, int[] heights) {
        int baseX = dim == DIM_UNDERWORLD ? UNDER_X : HEAVEN_X;
        int floor = dim == DIM_UNDERWORLD ? UNDER_HUB_Y : HEAVEN_HUB_Y;
        for (int z = 0; z < Chunk.SZ; z++) {
            for (int x = 0; x < Chunk.SX; x++) {
                int wx = baseWx + x, wz = baseWz + z;
                int sf = structureFloorAt(dim, wx, wz);
                if (sf == VOID_Y) continue;
                int topFloor = (dim == DIM_HEAVEN && sf == HEAVEN_HUB_Y) ? Blocks.HEAVEN_BRICK : Blocks.NETHER_BRICK;
                if (dim == DIM_UNDERWORLD) {
                    topFloor = (((wx + wz) & 15) == 0) ? Blocks.SOUL_SAND : Blocks.NETHER_BRICK;
                } else {
                    int dx = Math.abs(wx - baseX), dz = Math.abs(wz);
                    if ((dx + dz) % 11 == 0) topFloor = Blocks.HEAVEN_PILLAR; // inlaid gold walkway
                }
                int depth = dim == DIM_UNDERWORLD ? 5 : 7;
                for (int y = sf; y >= sf - depth && y > Chunk.MIN_Y + 2; y--) c.set(x, y, z, (y == sf) ? topFloor : (dim == DIM_UNDERWORLD ? Blocks.NETHER_BRICK : Blocks.HEAVEN_STONE));
                for (int y = sf + 1; y <= Math.min(Chunk.MAX_Y - 2, sf + 11); y++) c.set(x, y, z, Blocks.AIR);
                c.surface[z * Chunk.SX + x] = sf;
            }
        }
        // perimeter lanterns around hub and boss arenas (only written from the chunk that owns each point)
        stampRingPillars(c, baseWx, baseWz, dim, baseX, 0, 10, dim == DIM_UNDERWORLD ? UNDER_HUB_Y : HEAVEN_HUB_Y);
        if (dim == DIM_UNDERWORLD) {
            stampRingPillars(c, baseWx, baseWz, dim, baseX, UNDER_ARENA_Z, 11, UNDER_HUB_Y);
            stampGateArch(c, baseWx, baseWz, dim, baseX, UNDER_HUB_Y, 9);
        } else {
            stampRingPillars(c, baseWx, baseWz, dim, baseX + HEAVEN_ARENA_DX, 0, 11, HEAVEN_HUB_Y);
            stampRingPillars(c, baseWx, baseWz, dim, baseX - HEAVEN_ARENA_DX, 0, 11, HEAVEN_HUB_Y);
            stampRingPillars(c, baseWx, baseWz, dim, baseX, HEAVEN_ARENA_Z, 11, HEAVEN_HUB_Y);
            stampGateArch(c, baseWx, baseWz, dim, baseX, HEAVEN_HUB_Y, 9);
        }
    }

    private static void stampRingPillars(Chunk c, int baseWx, int baseWz, int dim, int cx, int cz, int r, int floor) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0 + Math.PI / 8.0;
            int px = cx + (int) Math.round(Math.cos(a) * r), pz = cz + (int) Math.round(Math.sin(a) * r);
            if (!inChunk(baseWx, baseWz, px, pz)) continue;
            int lx = px - baseWx, lz = pz - baseWz;
            if (dim == DIM_UNDERWORLD) {
                for (int y = floor + 1; y <= floor + 4; y++) c.set(lx, y, lz, Blocks.OBSIDIAN);
                c.set(lx, floor + 5, lz, Blocks.HELL_FIRE);
            } else {
                for (int y = floor + 1; y <= floor + 5; y++) c.set(lx, y, lz, Blocks.HEAVEN_PILLAR);
                c.set(lx, floor + 6, lz, Blocks.CLOUD_BLOCK);
                c.set(lx, floor + 7, lz, Blocks.GLOWSTONE);
            }
        }
    }

    /** A little paifang gate arch over the bridge leading out of the hub. */
    private static void stampGateArch(Chunk c, int baseWx, int baseWz, int dim, int baseX, int floor, int z) {
        boolean uw = dim == DIM_UNDERWORLD;
        int pillar = uw ? Blocks.NETHER_BRICK : Blocks.HEAVEN_PILLAR;
        int beam = uw ? Blocks.SOUL_SAND : Blocks.HEAVEN_BRICK;
        int cap = uw ? Blocks.OBSIDIAN : Blocks.HEAVEN_BRICK;
        int lamp = uw ? Blocks.HELL_FIRE : Blocks.GLOWSTONE;
        for (int side = -1; side <= 1; side += 2) {
            for (int y = floor + 1; y <= floor + 5; y++) {
                put(c, baseWx, baseWz, baseX + side * 3, y, z, uw && y == floor + 5 ? cap : pillar);
            }
        }
        for (int x = baseX - 4; x <= baseX + 4; x++) {
            put(c, baseWx, baseWz, x, floor + 6, z, beam);
            if ((x & 1) == 0) put(c, baseWx, baseWz, x, floor + 7, z, cap);
        }
        put(c, baseWx, baseWz, baseX, floor + 6, z, lamp);
    }

    private static void put(Chunk c, int baseWx, int baseWz, int wx, int y, int wz, int id) {
        if (y < Chunk.MIN_Y || y >= Chunk.MAX_Y) return;
        int lx = wx - baseWx, lz = wz - baseWz;
        if (lx < 0 || lx >= Chunk.SX || lz < 0 || lz >= Chunk.SZ) return;
        c.set(lx, y, lz, id);
    }
    private static boolean inChunk(int baseWx, int baseWz, int wx, int wz) {
        int lx = wx - baseWx, lz = wz - baseWz;
        return lx >= 0 && lx < Chunk.SX && lz >= 0 && lz < Chunk.SZ;
    }
    private static float hash(int x, int y, int salt) {
        int h = x * 73856093 ^ y * 19349663 ^ salt * 83492791;
        h ^= h >>> 13; h *= 1274126177; h ^= h >>> 16;
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }
}