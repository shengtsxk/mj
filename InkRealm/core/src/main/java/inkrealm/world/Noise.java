package inkrealm.world;

/** Deterministic improved Perlin noise used by terrain, sky-style decoration and textures. */
public final class Noise {
    private final int[] p = new int[512];

    public Noise(long seed) {
        int[] perm = new int[256];
        for (int i = 0; i < 256; i++) perm[i] = i;
        long s = seed * 6364136223846793005L + 1442695040888963407L;
        for (int i = 255; i > 0; i--) {
            s = s * 6364136223846793005L + 1L;
            int j = (int) ((s >>> 33) % (i + 1));
            int t = perm[i]; perm[i] = perm[j]; perm[j] = t;
        }
        for (int i = 0; i < 512; i++) p[i] = perm[i & 255];
    }

    static float fade(float t) { return t * t * t * (t * (t * 6 - 15) + 10); }
    private static float lerp(float t, float a, float b) { return a + t * (b - a); }
    // 1.10.9: 8-way branchy grad() replaced by linear coefficient tables (same products/sums as the switch).
    private static final float[] G2X = {1f, -1f, 1f, -1f, 1f, -1f, 0f, 0f};
    private static final float[] G2Y = {1f, 1f, -1f, -1f, 0f, 0f, 1f, -1f};
    private static float grad(int hash, float x, float y) {
        int h = hash & 7;
        return G2X[h] * x + G2Y[h] * y;
    }
    // 1.9.8 性能：把 grad3 的 16 种梯度预展开为线性系数表，去掉每次采样的分支与条件选择。
    // 原公式对 x/y/z 是线性的（只有两个轴带 ±1 系数），查表点积结果与旧实现数值一致。
    private static final float[] G3X = new float[16], G3Y = new float[16], G3Z = new float[16];
    static {
        for (int h = 0; h < 16; h++) {
            float ux = h < 8 ? 1f : 0f, uy = h < 8 ? 0f : 1f;
            float vx = h < 4 ? 0f : (h == 12 || h == 14 ? 1f : 0f);
            float vy = h < 4 ? 1f : 0f, vz = h < 4 ? 0f : (h == 12 || h == 14 ? 0f : 1f);
            float su = (h & 1) == 0 ? 1f : -1f, sv = (h & 2) == 0 ? 1f : -1f;
            G3X[h] = su * ux + sv * vx;
            G3Y[h] = su * uy + sv * vy;
            G3Z[h] = sv * vz;
        }
    }
    private static float grad3(int hash, float x, float y, float z) {
        int h = hash & 15;
        return G3X[h] * x + G3Y[h] * y + G3Z[h] * z;
    }

    public float noise2(float x, float y) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float xf = x - xi, yf = y - yi;
        int X = xi & 255, Y = yi & 255;
        float u = fade(xf), v = fade(yf);
        int A = p[X] + Y, B = p[X + 1] + Y;
        int aa = p[A], ab = p[A + 1], ba = p[B], bb = p[B + 1];
        return lerp(v, lerp(u, grad(aa, xf, yf), grad(ba, xf - 1, yf)),
                lerp(u, grad(ab, xf, yf - 1), grad(bb, xf - 1, yf - 1)));
    }

    public float noise3(float x, float y, float z) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
        float xf = x - xi, yf = y - yi, zf = z - zi;
        int X = xi & 255, Y = yi & 255, Z = zi & 255;
        float u = fade(xf), v = fade(yf), w = fade(zf);
        int A = p[X] + Y, AA = p[A] + Z, AB = p[A + 1] + Z;
        int B = p[X + 1] + Y, BA = p[B] + Z, BB = p[B + 1] + Z;
        return lerp(w,
                lerp(v, lerp(u, grad3(p[AA], xf, yf, zf), grad3(p[BA], xf - 1, yf, zf)),
                        lerp(u, grad3(p[AB], xf, yf - 1, zf), grad3(p[BB], xf - 1, yf - 1, zf))),
                lerp(v, lerp(u, grad3(p[AA + 1], xf, yf, zf - 1), grad3(p[BA + 1], xf - 1, yf, zf - 1)),
                        lerp(u, grad3(p[AB + 1], xf, yf - 1, zf - 1), grad3(p[BB + 1], xf - 1, yf - 1, zf - 1))));
    }

    /**
     * 1.9.8 性能：固定 (x,z)、只沿 y 轴连续采样的列采样器。预计算 x/z 的格点、小数、fade 与 p[X]/p[X+1]，
     * 每次 sample(y) 只做 y 方向的 8 个梯度查表，结果与 noise3(x,y,z) 完全一致（同一运算顺序）。
     */
    public static final class Col {
        private int[] p;
        private int Z, pX, pX1;
        private float xf, xf1, zf, zf1, u, w;
        // 1.9.8: cache the 8 corner gradient coefficients for the current y lattice cell. Consecutive layers
        // usually share the same y cell (ore noise ~6 layers, cave noise ~15 layers), so the 12 perm lookups
        // and 24 gradient-table lookups are skipped on most calls while producing bit-identical values.
        // 1.10.2: stored as 24 scalar fields instead of float[24] — measured ~16% faster per samplePre on
        // Android-class JVMs (no array header, no bounds checks, JIT keeps them in registers).
        private float g0, g1, g2, g3, g4, g5, g6, g7, g8, g9, g10, g11;
        private float g12, g13, g14, g15, g16, g17, g18, g19, g20, g21, g22, g23;
        private int lastYi = Integer.MIN_VALUE;
        /** 1.10.1: reusable empty sampler for thread-local pooling (call reset before use). */
        public Col() {}
        public Col(Noise n, float x, float z) { reset(n, x, z); }
        public void reset(Noise n, float x, float z) {
            p = n.p;
            int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
            xf = x - xi; xf1 = xf - 1f; zf = z - zi; zf1 = zf - 1f;
            int X = xi & 255;
            Z = zi & 255;
            pX = p[X]; pX1 = p[X + 1];
            u = fade(xf); w = fade(zf);
            lastYi = Integer.MIN_VALUE;
        }
        private void loadCell(int Y) {
            int A = pX + Y, AA = p[A] + Z, AB = p[A + 1] + Z;
            int B = pX1 + Y, BA = p[B] + Z, BB = p[B + 1] + Z;
            int h;
            h = p[AA];      set0(h);
            h = p[BA];      set3(h);
            h = p[AB];      set6(h);
            h = p[BB];      set9(h);
            h = p[AA + 1];  set12(h);
            h = p[BA + 1];  set15(h);
            h = p[AB + 1];  set18(h);
            h = p[BB + 1];  set21(h);
        }
        // 1.10.9: xf/xf1/zf/zf1 are fixed for the whole column, so fold them into the x/z gradient fields
        // here, once per y lattice cell (every ~9-24 layers), instead of multiplying them again on every sample.
        // samplePre then computes (g0 + g1*yf) + g2 - bit-identical to (G3X*xf + G3Y*yf) + G3Z*zf.
        private void set0(int h)  { int m = h & 15; g0 = G3X[m] * xf;  g1 = G3Y[m]; g2 = G3Z[m] * zf; }
        private void set3(int h)  { int m = h & 15; g3 = G3X[m] * xf1; g4 = G3Y[m]; g5 = G3Z[m] * zf; }
        private void set6(int h)  { int m = h & 15; g6 = G3X[m] * xf;  g7 = G3Y[m]; g8 = G3Z[m] * zf; }
        private void set9(int h)  { int m = h & 15; g9 = G3X[m] * xf1; g10 = G3Y[m]; g11 = G3Z[m] * zf; }
        private void set12(int h) { int m = h & 15; g12 = G3X[m] * xf;  g13 = G3Y[m]; g14 = G3Z[m] * zf1; }
        private void set15(int h) { int m = h & 15; g15 = G3X[m] * xf1; g16 = G3Y[m]; g17 = G3Z[m] * zf1; }
        private void set18(int h) { int m = h & 15; g18 = G3X[m] * xf;  g19 = G3Y[m]; g20 = G3Z[m] * zf1; }
        private void set21(int h) { int m = h & 15; g21 = G3X[m] * xf1; g22 = G3Y[m]; g23 = G3Z[m] * zf1; }
        public float sample(float y) {
            int yi = (int) Math.floor(y);
            float yf = y - yi;
            return samplePre(yi, yf, yf - 1f, fade(yf));
        }
        /**
         * 1.10.1: same arithmetic as sample(y), but the y-lattice floor / fractions / fade arrive precomputed.
         * WorldGen precomputes them once per layer for all 256 columns of a chunk (the noise argument depends
         * only on y), so floor()+fade() are no longer repeated ~172k times per chunk.
         */
        public float samplePre(int yi, float yf, float yf1, float v) {
            if (yi != lastYi) { lastYi = yi; loadCell(yi & 255); }
            float n000 = g0 + g1 * yf  + g2;
            float n100 = g3 + g4 * yf  + g5;
            float n010 = g6 + g7 * yf1 + g8;
            float n110 = g9 + g10 * yf1 + g11;
            float n001 = g12 + g13 * yf  + g14;
            float n101 = g15 + g16 * yf  + g17;
            float n011 = g18 + g19 * yf1 + g20;
            float n111 = g21 + g22 * yf1 + g23;
            return lerp(w,
                    lerp(v, lerp(u, n000, n100), lerp(u, n010, n110)),
                    lerp(v, lerp(u, n001, n101), lerp(u, n011, n111)));
        }
    }

    /** Creates a reusable column sampler for fixed (x,z) and varying y. */
    public Col column(float x, float z) { return new Col(this, x, z); }

    public float fbm2(float x, float y, int octaves) {
        float amp = 0.5f, freq = 1f, sum = 0f, norm = 0f;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise2(x * freq, y * freq);
            norm += amp; amp *= 0.5f; freq *= 2.03f;
        }
        return sum / norm;
    }

    /** Ridged multifractal in [0,1], sharp mountain crests near 1. */
    public float ridged(float x, float y, int octaves) {
        float amp = 0.55f, freq = 1f, sum = 0f, norm = 0f, prev = 1f;
        for (int i = 0; i < octaves; i++) {
            float n = 1f - Math.abs(noise2(x * freq, y * freq));
            n *= n;
            sum += n * amp * prev;
            norm += amp;
            prev = Math.min(1f, n * 1.6f);
            amp *= 0.5f; freq *= 2.07f;
        }
        return sum / norm;
    }

    public static float hash2(int x, int z, int seed) {
        int h = x * 374761393 + z * 668265263 + seed * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }
}
