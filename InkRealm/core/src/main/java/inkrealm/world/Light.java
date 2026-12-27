package inkrealm.world;

/** 1.7.0 per-block light sampler (sky light + emissive block light) used by crops and the L-key light HUD. */
public final class Light {
    private Light() {}

    /** 0 at midnight .. 1 at noon. */
    public static float dayFactor(float timeOfDay) {
        float t = timeOfDay - 0.25f; // dawn 0.25, noon 0.5, dusk 0.75
        float s = (float) Math.sin(t * Math.PI * 2f);
        return Math.max(0f, Math.min(1f, (s + 0.25f) / 1.25f));
    }

    /** Sky light 0..15 at (x,y,z): daylight dimmed 2 levels per opaque block overhead, faint moon fill at night. */
    public static int sky(World w, int x, int y, int z) {
        int dim = RealmGen.dimensionAt(x, z);
        if (dim == RealmGen.DIM_UNDERWORLD) return 0;
        if (dim == RealmGen.DIM_HEAVEN) return 15;
        int blockers = 0;
        for (int yy = y + 1; yy < Chunk.MAX_Y; yy++) {
            int id = w.getBlock(x, yy, z);
            if (id != 0 && id != Blocks.WATER && Blocks.isOpaque(id)) {
                blockers++;
                if (blockers >= 7) break;
            }
        }
        int base = Math.round(15f * (0.28f + 0.72f * dayFactor(w.timeOfDay)));
        return Math.max(0, base - blockers * 2);
    }

    /** Emissive block light 0..15 from torches, lanterns, campfires, furnaces, lava-like sources within 7 blocks. */
    public static int block(World w, int x, int y, int z) {
        int best = 0;
        for (int dy = -5; dy <= 5; dy++) {
            int yy = y + dy;
            if (yy < Chunk.MIN_Y || yy >= Chunk.MAX_Y) continue;
            for (int dz = -5; dz <= 5; dz++) for (int dx = -5; dx <= 5; dx++) {
                int id = w.getBlock(x + dx, yy, z + dz);
                if (id == 0) continue;
                BlockDef d = Blocks.def(id);
                if (d == null || d.luminance <= 0.02f) continue;
                int dist = (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dist > 6) continue;
                int lv = Math.round(d.luminance * 15f * (1f - dist / 7f));
                if (lv > best) best = lv;
            }
        }
        return Math.min(15, best);
    }

    public static int combined(World w, int x, int y, int z) { return Math.max(sky(w, x, y, z), block(w, x, y, z)); }
}