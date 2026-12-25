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

    private static float fade(float t) { return t * t * t * (t * (t * 6 - 15) + 10); }
    private static float lerp(float t, float a, float b) { return a + t * (b - a); }
    private static float grad(int hash, float x, float y) {
        switch (hash & 7) {
            case 0: return x + y; case 1: return -x + y; case 2: return x - y; case 3: return -x - y;
            case 4: return x; case 5: return -x; case 6: return y; default: return -y;
        }
    }
    private static float grad3(int hash, float x, float y, float z) {
        int h = hash & 15;
        float u = h < 8 ? x : y;
        float v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    public float noise2(float x, float y) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        float xf = x - xi, yf = y - yi;
        int X = xi & 255, Y = yi & 255;
        float u = fade(xf), v = fade(yf);
        int aa = p[p[X] + Y], ab = p[p[X] + Y + 1], ba = p[p[X + 1] + Y], bb = p[p[X + 1] + Y + 1];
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
