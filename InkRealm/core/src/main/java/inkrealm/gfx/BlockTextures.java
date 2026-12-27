package inkrealm.gfx;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import inkrealm.world.Blocks;
import java.util.Random;

/** Generates the 8x8 ink-wash block atlas procedurally (no external texture files needed). */
public final class BlockTextures {
    private static final int T = 16;
    private static final int SIZE_W = 8 * T, SIZE_H = 32 * T;

    private BlockTextures() {}

    // LibGDX RGBA8888 packs red in the most significant byte: 0xRRGGBBAA.
    private static int rgb(float r, float g, float b) { return rgba(r, g, b, 1f); }
    private static int rgba(float r, float g, float b, float a) {
        return (clamp8(r) << 24) | (clamp8(g) << 16) | (clamp8(b) << 8) | clamp8(a);
    }
    private static int clamp8(float v) { return Math.min(255, Math.max(0, Math.round(v * 255f))); }
    private static int mul(int c, float f) {
        int r = Math.min(255, Math.max(0, Math.round(((c >>> 24) & 255) * f)));
        int g = Math.min(255, Math.max(0, Math.round(((c >>> 16) & 255) * f)));
        int b = Math.min(255, Math.max(0, Math.round(((c >>> 8) & 255) * f)));
        int a = c & 255;
        return (r << 24) | (g << 16) | (b << 8) | a;
    }
    private static float rnd(int x, int y, int salt) {
        int h = x * 73856093 ^ y * 19349663 ^ salt * 83492791;
        h ^= h >>> 13; h *= 1274126177; h ^= h >>> 16;
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }
    private static void fill(Pixmap p, int tile, int color) {
        int ox = (tile % 8) * T, oy = (tile / 8) * T;
        for (int y = 0; y < T; y++) for (int x = 0; x < T; x++) p.drawPixel(ox + x, oy + y, color);
    }
    private static void px(Pixmap p, int tile, int x, int y, int color) {
        if (x < 0 || y < 0 || x >= T || y >= T) return;
        p.drawPixel((tile % 8) * T + x, (tile / 8) * T + y, color);
    }
    private static void noiseFill(Pixmap p, int tile, int c1, int c2, float mix, int salt) {
        int ox = (tile % 8) * T, oy = (tile / 8) * T;
        for (int y = 0; y < T; y++) for (int x = 0; x < T; x++) {
            float r = rnd(x, y, salt);
            p.drawPixel(ox + x, oy + y, r < mix ? c2 : mul(c1, 0.94f + rnd(x, y, salt + 7) * 0.12f));
        }
    }

    /** Tiles 40..49: 1.2.0 real-world electronics, tools and flowering plants. */
    private static void paintExtraTiles(Pixmap p) {
        // 40 铜导线 — copper traces & solder vias on an insulated dark board
        noiseFill(p, 40, rgb(0.11f, 0.16f, 0.16f), rgb(0.17f, 0.23f, 0.22f), 0.35f, 401);
        for (int x = 0; x < 16; x++) {
            px(p, 40, x, 6, rgb(0.52f, 0.30f, 0.16f));
            px(p, 40, x, 7, rgb(0.76f, 0.45f, 0.24f));
            px(p, 40, x, 8, rgb(0.94f, 0.65f, 0.36f));
            px(p, 40, x, 9, rgb(0.46f, 0.26f, 0.14f));
        }
        for (int cy = 1; cy <= 14; cy += 12) {
            for (int cx = 3; cx <= 12; cx += 9) {
                for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
                    int d2 = dx * dx + dy * dy;
                    if (d2 <= 2) px(p, 40, cx + dx, cy + dy, d2 == 0 ? rgb(0.12f, 0.16f, 0.16f) : rgb(0.88f, 0.60f, 0.31f));
                    else if (d2 <= 4) px(p, 40, cx + dx, cy + dy, rgb(0.55f, 0.34f, 0.18f));
                }
            }
        }
        // 41 云昭电路板 — dark green PCB with celadon-gold traces and a central chip
        noiseFill(p, 41, rgb(0.07f, 0.17f, 0.14f), rgb(0.10f, 0.22f, 0.18f), 0.35f, 411);
        for (int i = 1; i < 15; i++) {
            px(p, 41, i, 2, rgb(0.28f, 0.56f, 0.45f));
            px(p, 41, 2, i, rgb(0.24f, 0.50f, 0.40f));
            px(p, 41, i, 13, rgb(0.34f, 0.62f, 0.49f));
            px(p, 41, 13, i, rgb(0.26f, 0.52f, 0.41f));
        }
        for (int i = 5; i <= 10; i++) {
            px(p, 41, 6, i, rgb(0.38f, 0.66f, 0.52f));
            px(p, 41, i, 9, rgb(0.38f, 0.66f, 0.52f));
            px(p, 41, 10, i, rgb(0.28f, 0.54f, 0.42f));
        }
        for (int[] pad : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}, {6, 5}, {10, 10}}) {
            px(p, 41, pad[0], pad[1], rgb(0.92f, 0.76f, 0.36f));
            px(p, 41, pad[0] + 1, pad[1], rgb(0.72f, 0.58f, 0.26f));
            px(p, 41, pad[0], pad[1] + 1, rgb(0.72f, 0.58f, 0.26f));
        }
        for (int y = 6; y <= 8; y++) for (int x = 7; x <= 9; x++) px(p, 41, x, y, y == 6 ? rgb(0.30f, 0.32f, 0.32f) : rgb(0.13f, 0.14f, 0.15f));
        px(p, 41, 8, 7, rgb(0.78f, 0.62f, 0.28f));
        // 42 微芯片 — epoxy DIP package with silver pins and gold bond pad
        noiseFill(p, 42, rgb(0.14f, 0.15f, 0.16f), rgb(0.19f, 0.20f, 0.21f), 0.3f, 421);
        for (int y = 1; y <= 14; y += 3) {
            for (int x = 1; x <= 3; x++) { px(p, 42, x, y, rgb(0.76f, 0.79f, 0.80f)); px(p, 42, x, y + 1, rgb(0.52f, 0.55f, 0.57f)); }
            for (int x = 12; x <= 14; x++) { px(p, 42, x, y, rgb(0.76f, 0.79f, 0.80f)); px(p, 42, x, y + 1, rgb(0.52f, 0.55f, 0.57f)); }
        }
        for (int y = 3; y <= 12; y++) for (int x = 4; x <= 11; x++) {
            int c = (y == 3) ? rgb(0.28f, 0.30f, 0.31f) : rgb(0.11f, 0.12f, 0.13f);
            px(p, 42, x, y, c);
        }
        for (int y = 6; y <= 9; y++) for (int x = 6; x <= 9; x++) px(p, 42, x, y, (x == 7 && y == 7) ? rgb(0.86f, 0.70f, 0.34f) : rgb(0.30f, 0.33f, 0.34f));
        px(p, 42, 5, 4, rgb(0.78f, 0.66f, 0.36f)); px(p, 42, 10, 11, rgb(0.60f, 0.50f, 0.28f));
        // 43 闸刀开关 — porcelain base, copper terminals and red-handled steel blade
        noiseFill(p, 43, rgb(0.82f, 0.80f, 0.73f), rgb(0.74f, 0.72f, 0.65f), 0.3f, 431);
        for (int i = 0; i < 16; i++) {
            px(p, 43, i, 0, rgb(0.38f, 0.38f, 0.34f)); px(p, 43, i, 15, rgb(0.38f, 0.38f, 0.34f));
            px(p, 43, 0, i, rgb(0.38f, 0.38f, 0.34f)); px(p, 43, 15, i, rgb(0.38f, 0.38f, 0.34f));
        }
        for (int[] sc : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
            px(p, 43, sc[0], sc[1], rgb(0.50f, 0.50f, 0.46f)); px(p, 43, sc[0] + 1, sc[1], rgb(0.66f, 0.66f, 0.62f));
        }
        for (int y = 2; y <= 4; y++) for (int x = 7; x <= 8; x++) px(p, 43, x, y, rgb(0.72f, 0.44f, 0.22f));
        for (int y = 11; y <= 13; y++) for (int x = 7; x <= 8; x++) px(p, 43, x, y, rgb(0.72f, 0.44f, 0.22f));
        for (int t = 0; t <= 10; t++) {
            int bx = 7 + (t * 5) / 10, by = 12 - (t * 8) / 10;
            px(p, 43, bx, by, rgb(0.82f, 0.85f, 0.86f));
            px(p, 43, bx + 1, by, rgb(0.46f, 0.50f, 0.52f));
        }
        for (int dy = 0; dy < 3; dy++) for (int dx = 0; dx < 3; dx++) px(p, 43, 11 + dx, 2 + dy, (dx == 0 && dy == 0) ? rgb(0.92f, 0.42f, 0.32f) : rgb(0.70f, 0.20f, 0.16f));
        // 44 钨丝灯泡 — warm glass bulb, white-hot zigzag filament and screw cap
        fill(p, 44, rgb(0.20f, 0.17f, 0.14f));
        for (int y = 0; y < 13; y++) for (int x = 0; x < 16; x++) {
            float dx = x - 7.5f, dy = y - 6.0f;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < 6.4f) {
                float k = Math.max(0.0f, 1f - d / 6.4f);
                float r0 = 0.86f + 0.14f * k, g0 = 0.62f + 0.36f * k, b0 = 0.26f + 0.56f * k * k;
                if (d > 5.6f) { r0 = 0.62f; g0 = 0.45f; b0 = 0.26f; }
                px(p, 44, x, y, rgb(r0, g0, b0));
            }
        }
        for (int y = 12; y < 16; y++) for (int x = 4; x <= 11; x++) {
            if (y == 12) px(p, 44, x, y, rgb(0.80f, 0.80f, 0.78f));
            else px(p, 44, x, y, (y % 2 == 0) ? rgb(0.58f, 0.59f, 0.60f) : rgb(0.36f, 0.37f, 0.39f));
        }
        for (int i = 0; i < 7; i++) {
            int fx = 5 + i;
            px(p, 44, fx, (i % 2 == 0) ? 6 : 8, rgb(1.0f, 1.0f, 0.94f));
            px(p, 44, fx, 7, rgb(1.0f, 0.98f, 0.86f));
        }
        px(p, 44, 5, 9, rgb(0.86f, 0.86f, 0.82f)); px(p, 44, 11, 9, rgb(0.86f, 0.86f, 0.82f));
        px(p, 44, 4, 4, rgb(1.0f, 0.99f, 0.92f)); px(p, 44, 5, 3, rgb(1.0f, 0.97f, 0.86f));
        // 45 精钢齿轮 — eight-tooth machined steel gear with hub and axle hole
        fill(p, 45, rgb(0.22f, 0.26f, 0.30f));
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float dx = x - 7.5f, dy = y - 7.5f;
            float r = (float) Math.sqrt(dx * dx + dy * dy);
            float ang = (float) Math.atan2(dy, dx);
            float tooth = (float) Math.cos(ang * 8f);
            float outer = 5.9f + tooth * 1.15f;
            if (r < 2.0f) px(p, 45, x, y, rgb(0.10f, 0.12f, 0.14f));
            else if (r < 2.7f) px(p, 45, x, y, dx + dy < 0 ? rgb(0.74f, 0.79f, 0.82f) : rgb(0.34f, 0.38f, 0.42f));
            else if (r < outer) {
                float shade = 0.82f + 0.18f * tooth + (dx + dy) * -0.025f;
                if (r > 4.7f && r < 5.15f) shade *= 0.72f;
                px(p, 45, x, y, rgb(0.50f * shade, 0.56f * shade, 0.60f * shade));
            } else if (r < outer + 0.8f) px(p, 45, x, y, rgb(0.16f, 0.19f, 0.22f));
        }
        // 46 工具箱 — celadon-teal steel toolbox with handle and brass latches
        fill(p, 46, rgb(0.19f, 0.40f, 0.43f));
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            boolean border = x == 0 || y == 0 || x == 15 || y == 15;
            if (border) px(p, 46, x, y, rgb(0.10f, 0.16f, 0.18f));
            else if (y == 7) px(p, 46, x, y, rgb(0.11f, 0.20f, 0.22f));
            else if (y == 8 && x > 1 && x < 14) px(p, 46, x, y, rgb(0.29f, 0.52f, 0.54f));
            else if (x + y == 12 || x + y == 13) px(p, 46, x, y, rgb(0.27f, 0.50f, 0.52f));
            else if (y >= 10 && y <= 13 && x >= 2 && x <= 13) px(p, 46, x, y, (y == 13) ? rgb(0.23f, 0.46f, 0.49f) : rgb(0.22f, 0.46f, 0.49f));
        }
        for (int x = 4; x <= 11; x++) { px(p, 46, x, 1, rgb(0.14f, 0.20f, 0.22f)); px(p, 46, x, 2, rgb(0.80f, 0.82f, 0.80f)); }
        for (int y = 2; y <= 3; y++) { px(p, 46, 4, y, rgb(0.14f, 0.20f, 0.22f)); px(p, 46, 11, y, rgb(0.14f, 0.20f, 0.22f)); }
        for (int dy = 0; dy < 2; dy++) { px(p, 46, 3, 7 + dy, rgb(0.92f, 0.76f, 0.36f)); px(p, 46, 12, 7 + dy, rgb(0.92f, 0.76f, 0.36f)); }
        px(p, 46, 2, 12, rgb(0.55f, 0.70f, 0.70f)); px(p, 46, 13, 12, rgb(0.55f, 0.70f, 0.70f));
        // 47 兰草盆栽 — celadon pot with arching orchid leaves & pale blossoms
        noiseFill(p, 47, rgb(0.86f, 0.87f, 0.81f), rgb(0.80f, 0.82f, 0.76f), 0.3f, 471);
        for (int y = 9; y < 16; y++) for (int x = 3; x <= 12; x++) {
            int c;
            if (x == 3 || x == 12 || y == 15) c = rgb(0.18f, 0.28f, 0.28f);
            else if (y == 9) c = rgb(0.62f, 0.74f, 0.69f);
            else if (y == 14) c = rgb(0.28f, 0.40f, 0.38f);
            else c = (x > 9) ? rgb(0.32f, 0.44f, 0.43f) : rgb(0.41f, 0.55f, 0.52f);
            px(p, 47, x, y, c);
        }
        int[] tipX = {1, 4, 8, 11, 14};
        int[] tipY = {4, 1, 0, 2, 5};
        for (int s = 0; s < 5; s++) {
            int bend = (s < 2 || s == 4) ? -1 : 1;
            for (int t = 0; t <= 12; t++) {
                float f = t / 12f;
                int lx = Math.round(7.5f + (tipX[s] - 7.5f) * f + (float) Math.sin(f * Math.PI) * bend * 1.4f);
                int ly = Math.round(9f + (tipY[s] - 9f) * f);
                px(p, 47, lx, ly, rgb(0.22f + 0.04f * (s % 2), 0.40f + 0.05f * (s % 3), 0.25f));
                if (t % 4 == 2) px(p, 47, lx + 1, ly, rgb(0.30f, 0.48f, 0.31f));
            }
        }
        for (int[] fl : new int[][]{{2, 3}, {13, 4}}) {
            px(p, 47, fl[0], fl[1], rgb(0.93f, 0.89f, 0.95f));
            px(p, 47, fl[0] + 1, fl[1], rgb(0.84f, 0.78f, 0.90f));
            px(p, 47, fl[0], fl[1] - 1, rgb(0.88f, 0.84f, 0.93f));
            px(p, 47, fl[0], fl[1] + 1, rgb(0.96f, 0.86f, 0.62f));
        }
        // 48 向日葵 — golden petals, dark seed disc, broad leaves on a green stalk
        noiseFill(p, 48, rgb(0.86f, 0.89f, 0.83f), rgb(0.80f, 0.84f, 0.78f), 0.3f, 481);
        for (int y = 9; y < 16; y++) for (int x = 7; x <= 8; x++) px(p, 48, x, y, (x == 7) ? rgb(0.25f, 0.44f, 0.24f) : rgb(0.19f, 0.35f, 0.20f));
        for (int[] lf : new int[][]{{4, 12}, {5, 12}, {5, 13}, {6, 13}, {10, 13}, {11, 13}, {10, 14}, {11, 14}, {4, 11}, {11, 12}}) {
            px(p, 48, lf[0], lf[1], pxLeaf(lf[0], lf[1]));
        }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float dx = x - 7.5f, dy = y - 6.3f;
            float r = (float) Math.sqrt(dx * dx + dy * dy);
            float ang = (float) Math.atan2(dy, dx);
            float lobe = (float) Math.cos(ang * 12f);
            if (r < 2.75f) px(p, 48, x, y, (rnd(x, y, 483) < 0.35f) ? rgb(0.20f, 0.13f, 0.08f) : rgb(0.33f, 0.22f, 0.11f));
            else if (r < 3.25f) px(p, 48, x, y, rgb(0.62f, 0.42f, 0.15f));
            else if (r < 5.0f + lobe * 1.3f && lobe > -0.25f) {
                float k = Math.max(0f, Math.min(1f, (r - 3.0f) / 3.6f));
                px(p, 48, x, y, (lobe > 0.55f) ? rgb(0.99f, 0.87f, 0.30f) : rgb(0.94f - 0.10f * k, 0.76f - 0.16f * k, 0.18f));
            }
        }
        for (int y = 8; y <= 15; y++) for (int x = 7; x <= 8; x++) px(p, 48, x, y, (x == 7) ? rgb(0.25f, 0.44f, 0.24f) : rgb(0.19f, 0.35f, 0.20f));
        // 49 墨红玫瑰 — layered crimson rose bloom with ink shading and thorns
        noiseFill(p, 49, rgb(0.86f, 0.88f, 0.83f), rgb(0.80f, 0.83f, 0.78f), 0.3f, 491);
        for (int y = 8; y < 16; y++) for (int x = 7; x <= 8; x++) px(p, 49, x, y, (x == 7) ? rgb(0.22f, 0.37f, 0.23f) : rgb(0.15f, 0.28f, 0.18f));
        px(p, 49, 9, 12, rgb(0.13f, 0.22f, 0.15f)); px(p, 49, 6, 14, rgb(0.13f, 0.22f, 0.15f));
        for (int[] lf : new int[][]{{4, 11}, {5, 11}, {5, 12}, {6, 12}, {10, 12}, {11, 12}, {11, 13}, {12, 13}, {5, 10}, {11, 11}}) {
            px(p, 49, lf[0], lf[1], pxLeaf(lf[0], lf[1]));
        }
        for (int y = 0; y < 13; y++) for (int x = 0; x < 16; x++) {
            float dx = x - 7.5f, dy = y - 5.6f;
            float r = (float) Math.sqrt(dx * dx + dy * dy);
            float ang = (float) Math.atan2(dy, dx);
            if (r < 5.1f) {
                float swirl = (float) Math.sin(ang * 3f + r * 2.1f);
                float petal = (float) Math.sin(r * 3.4f - ang * 2f);
                float k = 0.75f + 0.25f * swirl;
                float rr = 0.55f + 0.30f * k, gg = 0.09f + 0.12f * k, bb = 0.13f + 0.10f * k;
                if (petal > 0.55f) { rr *= 0.62f; gg *= 0.60f; bb *= 0.62f; }
                if (dx + dy < -3.4f && r > 2.0f) { rr = Math.min(1f, rr + 0.16f); gg += 0.10f; bb += 0.08f; }
                if (r < 1.4f) { rr *= 0.70f; gg *= 0.65f; bb *= 0.70f; }
                if (r > 4.4f) { rr *= 0.78f; gg *= 0.72f; bb *= 0.74f; }
                px(p, 49, x, y, rgb(rr, gg, bb));
            }
        }
    }

    private static int pxLeaf(int x, int y) {
        int h = (x * 31 + y * 17) & 3;
        return h == 0 ? rgb(0.30f, 0.50f, 0.28f) : (h == 1 ? rgb(0.20f, 0.39f, 0.22f) : rgb(0.24f, 0.44f, 0.25f));
    }


    // ================================================================ 1.3.0 icons & blocks (tiles 64..100)
    private static void box(Pixmap p, int tile, int x0, int y0, int x1, int y1, int c) {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) px(p, tile, x, y, c);
    }
    private static void disc(Pixmap p, int tile, float cx, float cy, float r, int c) {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float dx = x + 0.5f - cx, dy = y + 0.5f - cy;
            if (dx * dx + dy * dy <= r * r) px(p, tile, x, y, c);
        }
    }
    private static void seg(Pixmap p, int tile, int x0, int y0, int x1, int y1, int c, int thick) {
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx - dy;
        while (true) {
            for (int oy = 0; oy < thick; oy++) for (int ox = 0; ox < thick; ox++) px(p, tile, x0 + ox, y0 + oy, c);
            if (x0 == x1 && y0 == y1) break;
            int e2 = err * 2;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
        }
    }

    private static void paintNewTiles(Pixmap p) {
        int wood = rgb(0.62f, 0.44f, 0.26f), woodD = rgb(0.40f, 0.27f, 0.16f), woodH = rgb(0.78f, 0.60f, 0.38f);
        int[] headCol = {rgb(0.74f, 0.55f, 0.32f), rgb(0.60f, 0.63f, 0.62f), rgb(0.82f, 0.86f, 0.88f)};
        int[] headHi = {rgb(0.86f, 0.68f, 0.43f), rgb(0.78f, 0.81f, 0.80f), rgb(0.94f, 0.97f, 0.98f)};
        int[] headLo = {rgb(0.48f, 0.34f, 0.19f), rgb(0.38f, 0.41f, 0.41f), rgb(0.55f, 0.60f, 0.63f)};
        // tiles 64..78: five tool classes x three tiers (wood / stone / ink-iron)
        for (int tier = 0; tier < 3; tier++) {
            int c = headCol[tier], hi = headHi[tier], lo = headLo[tier];
            // pick 64..66
            int t = 64 + tier;
            fill(p, t, rgb(0.97f, 0.95f, 0.90f));
            seg(p, t, 4, 13, 10, 6, woodD, 2); seg(p, t, 4, 12, 10, 5, wood, 1);
            seg(p, t, 5, 4, 8, 2, hi, 2); seg(p, t, 8, 2, 11, 2, c, 2); seg(p, t, 11, 2, 14, 5, c, 2);
            seg(p, t, 6, 5, 9, 4, lo, 1); seg(p, t, 11, 4, 13, 6, lo, 1);
            // sword 67..69
            t = 67 + tier;
            fill(p, t, rgb(0.97f, 0.95f, 0.90f));
            seg(p, t, 4, 13, 6, 11, woodD, 2); seg(p, t, 4, 12, 6, 10, wood, 1);
            seg(p, t, 7, 10, 13, 3, c, 2); seg(p, t, 8, 9, 14, 2, hi, 1);
            seg(p, t, 6, 8, 10, 12, lo, 2); px(p, t, 7, 9, hi); px(p, t, 13, 4, hi);
            // axe 70..72
            t = 70 + tier;
            fill(p, t, rgb(0.97f, 0.95f, 0.90f));
            seg(p, t, 4, 13, 10, 6, woodD, 2); seg(p, t, 4, 12, 10, 5, wood, 1);
            for (int y = 2; y <= 8; y++) for (int x = 9; x <= 14; x++) {
                if ((x - 9) + Math.abs(y - 5) <= 4) px(p, t, x, y, (x >= 13 || y <= 3) ? hi : ((x == 9 || y >= 7) ? lo : c));
            }
            // hoe 73..75
            t = 73 + tier;
            fill(p, t, rgb(0.97f, 0.95f, 0.90f));
            seg(p, t, 4, 13, 10, 6, woodD, 2); seg(p, t, 4, 12, 10, 5, wood, 1);
            seg(p, t, 8, 3, 14, 3, c, 2); seg(p, t, 13, 3, 13, 6, lo, 2); seg(p, t, 9, 3, 13, 3, hi, 1);
            // shovel 76..78
            t = 76 + tier;
            fill(p, t, rgb(0.97f, 0.95f, 0.90f));
            seg(p, t, 4, 13, 9, 8, woodD, 2); seg(p, t, 4, 12, 9, 7, wood, 1);
            disc(p, t, 11f, 4.6f, 3.2f, lo); disc(p, t, 11f, 4.6f, 2.6f, c); disc(p, t, 10.3f, 3.9f, 1.1f, hi);
        }
        // armour 79..82 (ink-iron with celadon trim)
        int iron = rgb(0.78f, 0.82f, 0.85f), ironD = rgb(0.42f, 0.48f, 0.52f), ironH = rgb(0.94f, 0.97f, 0.98f), trim = rgb(0.34f, 0.56f, 0.48f);
        for (int t = 79; t <= 82; t++) fill(p, t, rgb(0.97f, 0.95f, 0.90f));
        // helmet
        for (int y = 2; y <= 11; y++) for (int x = 3; x <= 12; x++) {
            float dx = x - 7.5f, dy = y - 8f;
            if (dx * dx / 26f + dy * dy / 34f <= 1f) px(p, 79, x, y, y <= 4 ? ironH : (y >= 10 ? ironD : iron));
        }
        box(p, 79, 7, 2, 8, 11, trim); box(p, 79, 3, 10, 12, 11, ironD); box(p, 79, 5, 6, 10, 7, 0x18202460);
        // chestplate
        box(p, 80, 4, 3, 11, 12, iron); box(p, 80, 2, 4, 4, 8, iron); box(p, 80, 11, 4, 13, 8, iron);
        box(p, 80, 6, 3, 9, 4, 0x18202460); box(p, 80, 7, 3, 8, 13, trim); box(p, 80, 4, 11, 11, 12, ironD);
        box(p, 80, 5, 5, 5, 9, ironH); box(p, 80, 2, 6, 4, 8, ironD);
        // leggings
        box(p, 81, 4, 3, 11, 5, iron); box(p, 81, 4, 5, 6, 13, iron); box(p, 81, 9, 5, 11, 13, iron);
        box(p, 81, 4, 3, 11, 4, trim); box(p, 81, 5, 6, 5, 12, ironH); box(p, 81, 10, 6, 10, 12, ironH);
        box(p, 81, 4, 12, 6, 13, ironD); box(p, 81, 9, 12, 11, 13, ironD);
        // boots
        box(p, 82, 3, 4, 7, 11, iron); box(p, 82, 8, 4, 12, 11, iron);
        box(p, 82, 2, 10, 7, 12, ironD); box(p, 82, 8, 10, 13, 12, ironD); box(p, 82, 3, 4, 12, 5, trim);
        box(p, 82, 4, 6, 4, 10, ironH); box(p, 82, 9, 6, 9, 10, ironH);
        // 83 shield
        fill(p, 83, rgb(0.97f, 0.95f, 0.90f));
        for (int y = 2; y <= 13; y++) for (int x = 3; x <= 12; x++) {
            float d = Math.max(Math.abs(x - 7.5f) / 4.6f, Math.abs(y - 7.6f) / 5.4f);
            if (d <= 1f) px(p, 83, x, y, d > 0.82f ? ironD : (d > 0.72f ? iron : ((x + y) % 4 == 0 ? woodD : wood)));
        }
        box(p, 83, 7, 4, 8, 11, ironH); box(p, 83, 5, 7, 10, 8, ironH); disc(p, 83, 8f, 7.8f, 1.4f, trim);
        // 84..88 materials
        fill(p, 84, rgb(0.97f, 0.95f, 0.90f));
        disc(p, 84, 6f, 9.5f, 3.4f, rgb(0.12f, 0.13f, 0.14f)); disc(p, 84, 10.5f, 8f, 2.7f, rgb(0.17f, 0.18f, 0.19f));
        disc(p, 84, 9f, 11.5f, 2.2f, rgb(0.20f, 0.21f, 0.22f)); px(p, 84, 5, 8, rgb(0.45f, 0.48f, 0.48f)); px(p, 84, 10, 7, rgb(0.40f, 0.42f, 0.42f));
        int[] ingotCol = {rgb(0.80f, 0.84f, 0.86f), rgb(0.84f, 0.48f, 0.24f), rgb(0.94f, 0.76f, 0.26f)};
        int[] ingotHi = {rgb(0.96f, 0.98f, 0.99f), rgb(0.97f, 0.66f, 0.38f), rgb(1.0f, 0.90f, 0.48f)};
        for (int i = 0; i < 3; i++) {
            int t = 85 + i;
            fill(p, t, rgb(0.97f, 0.95f, 0.90f));
            for (int y = 6; y <= 12; y++) {
                int inset = (y <= 7) ? 1 : 0;
                box(p, t, 3 + inset, y, 12 - inset, y, (y <= 7) ? ingotHi[i] : (y >= 11 ? mul(ingotCol[i], 0.62f) : ingotCol[i]));
            }
            box(p, t, 5, 7, 11, 7, ingotHi[i]); box(p, t, 4, 10, 11, 10, mul(ingotCol[i], 0.78f));
        }
        // ink crystal
        fill(p, 88, rgb(0.97f, 0.95f, 0.90f));
        for (int y = 2; y <= 13; y++) for (int x = 3; x <= 12; x++) {
            int dx = Math.abs(x - 7), dy = Math.abs(y - 7);
            if (dx + dy <= 4 + (y % 2 == 0 ? 1 : 0)) px(p, 88, x, y, dx + dy <= 2 ? rgb(0.72f, 0.90f, 0.92f) : (dx >= 3 ? rgb(0.18f, 0.34f, 0.46f) : rgb(0.28f, 0.52f, 0.66f)));
        }
        box(p, 88, 7, 3, 7, 10, rgb(0.90f, 0.98f, 0.98f));
        // 89 hide
        fill(p, 89, rgb(0.97f, 0.95f, 0.90f));
        disc(p, 89, 7.5f, 8f, 4.6f, rgb(0.52f, 0.34f, 0.19f)); disc(p, 89, 7.5f, 8f, 3.3f, rgb(0.68f, 0.48f, 0.28f));
        box(p, 89, 3, 4, 5, 5, rgb(0.52f, 0.34f, 0.19f)); box(p, 89, 10, 4, 12, 5, rgb(0.52f, 0.34f, 0.19f));
        box(p, 89, 3, 11, 5, 12, rgb(0.52f, 0.34f, 0.19f)); box(p, 89, 10, 11, 12, 12, rgb(0.52f, 0.34f, 0.19f));
        // 90 meat
        fill(p, 90, rgb(0.97f, 0.95f, 0.90f));
        disc(p, 90, 8f, 8.5f, 4.6f, rgb(0.52f, 0.16f, 0.14f)); disc(p, 90, 8f, 8.5f, 3.6f, rgb(0.76f, 0.28f, 0.24f));
        disc(p, 90, 9f, 7.4f, 1.4f, rgb(0.92f, 0.62f, 0.54f)); seg(p, 90, 4, 12, 12, 4, rgb(0.94f, 0.90f, 0.80f), 2);
        // 91..95 ore blocks (stone base + coloured ore flecks)
        int stoneA = rgb(0.43f, 0.45f, 0.42f), stoneB = rgb(0.35f, 0.37f, 0.35f);
        int[][] oreCols = {
                {rgb(0.10f, 0.11f, 0.12f), rgb(0.24f, 0.25f, 0.26f)},
                {rgb(0.80f, 0.68f, 0.52f), rgb(0.95f, 0.86f, 0.74f)},
                {rgb(0.82f, 0.48f, 0.25f), rgb(0.96f, 0.66f, 0.36f)},
                {rgb(0.92f, 0.74f, 0.24f), rgb(1.0f, 0.90f, 0.48f)},
                {rgb(0.30f, 0.52f, 0.66f), rgb(0.62f, 0.84f, 0.90f)}
        };
        for (int i = 0; i < 5; i++) {
            int t = 91 + i;
            noiseFill(p, t, stoneA, stoneB, 0.45f, 910 + i);
            int[] spots = {3, 4, 10, 5, 5, 11, 11, 10, 8, 7, 13, 12, 2, 10, 12, 3};
            for (int k = 0; k < spots.length; k += 2) {
                int sx = spots[k], sy = spots[k + 1];
                box(p, t, sx, sy, sx + 1, sy + 1, oreCols[i][0]);
                px(p, t, sx, sy, oreCols[i][1]);
            }
        }
        // 96 torch
        fill(p, 96, rgb(0.97f, 0.95f, 0.90f));
        box(p, 96, 7, 6, 8, 14, woodD); box(p, 96, 7, 7, 7, 13, wood);
        disc(p, 96, 7.8f, 4.5f, 2.8f, rgb(0.94f, 0.48f, 0.16f)); disc(p, 96, 7.8f, 4.5f, 1.8f, rgb(1.0f, 0.80f, 0.32f)); disc(p, 96, 7.8f, 4.2f, 0.9f, rgb(1.0f, 0.96f, 0.72f));
        // 97 pressure plate
        fill(p, 97, rgb(0.97f, 0.95f, 0.90f));
        box(p, 97, 2, 6, 13, 10, woodD); box(p, 97, 3, 7, 12, 9, wood); box(p, 97, 3, 7, 12, 7, woodH);
        box(p, 97, 6, 6, 9, 10, rgb(0.82f, 0.50f, 0.26f)); px(p, 97, 7, 8, rgb(0.98f, 0.84f, 0.50f));
        // 98 signal lamp off / 99 on
        for (int t = 98; t <= 99; t++) {
            boolean on = t == 99;
            fill(p, t, rgb(0.12f, 0.14f, 0.15f));
            box(p, t, 3, 3, 12, 12, rgb(0.28f, 0.31f, 0.32f));
            box(p, t, 4, 4, 11, 11, on ? rgb(1.0f, 0.86f, 0.46f) : rgb(0.20f, 0.25f, 0.27f));
            if (on) { box(p, t, 5, 5, 10, 10, rgb(1.0f, 0.93f, 0.66f)); box(p, t, 6, 6, 9, 9, rgb(1.0f, 0.98f, 0.86f)); }
            else { seg(p, t, 5, 5, 10, 10, rgb(0.34f, 0.42f, 0.44f), 1); seg(p, t, 10, 5, 5, 10, rgb(0.34f, 0.42f, 0.44f), 1); }
            box(p, t, 7, 1, 8, 3, rgb(0.40f, 0.44f, 0.46f)); box(p, t, 7, 12, 8, 14, rgb(0.40f, 0.44f, 0.46f));
        }
        // 100 closed blade switch
        fill(p, 100, rgb(0.82f, 0.80f, 0.73f));
        for (int i = 0; i < 16; i++) {
            px(p, 100, i, 0, rgb(0.38f, 0.38f, 0.34f)); px(p, 100, i, 15, rgb(0.38f, 0.38f, 0.34f));
            px(p, 100, 0, i, rgb(0.38f, 0.38f, 0.34f)); px(p, 100, 15, i, rgb(0.38f, 0.38f, 0.34f));
        }
        for (int y = 2; y <= 4; y++) for (int x = 7; x <= 8; x++) px(p, 100, x, y, rgb(0.72f, 0.44f, 0.22f));
        for (int y = 11; y <= 13; y++) for (int x = 7; x <= 8; x++) px(p, 100, x, y, rgb(0.72f, 0.44f, 0.22f));
        for (int t = 0; t <= 10; t++) {
            int bx = 7 - (t * 5) / 10, by = 3 + (t * 8) / 10;
            px(p, 100, bx, by, rgb(0.82f, 0.85f, 0.86f)); px(p, 100, bx + 1, by, rgb(0.46f, 0.50f, 0.52f));
        }
        for (int dy = 0; dy < 3; dy++) for (int dx = 0; dx < 3; dx++) px(p, 100, 2 + dx, 11 + dy, (dx == 0 && dy == 0) ? rgb(0.44f, 0.90f, 0.58f) : rgb(0.20f, 0.62f, 0.36f));
    }


    private static void paintTool(Pixmap p, int t, int kind, int c1, int c2, int handle, int handleD) {
        // kind: 0 pick, 1 sword, 2 axe, 3 hoe, 4 shovel
        fill(p, t, rgb(0.95f, 0.93f, 0.88f));
        if (kind == 0) { seg(p, t, 4, 11, 11, 4, handle, 2); seg(p, t, 5, 12, 12, 5, handleD, 1); seg(p, t, 3, 9, 12, 3, c1, 2); seg(p, t, 4, 8, 12, 2, c2, 1); seg(p, t, 12, 3, 13, 7, c1, 2); }
        else if (kind == 1) { seg(p, t, 3, 12, 12, 3, handle, 2); seg(p, t, 6, 10, 13, 3, c1, 2); seg(p, t, 7, 9, 13, 2, c2, 1); seg(p, t, 10, 6, 14, 2, c1, 1); seg(p, t, 2, 13, 4, 12, c1, 2); }
        else if (kind == 2) { seg(p, t, 3, 12, 11, 4, handle, 2); seg(p, t, 9, 3, 13, 8, c1, 2); seg(p, t, 11, 2, 14, 6, c2, 1); seg(p, t, 8, 6, 11, 3, c2, 1); }
        else if (kind == 3) { seg(p, t, 4, 12, 12, 4, handle, 2); seg(p, t, 9, 3, 13, 4, c1, 2); seg(p, t, 11, 3, 13, 6, c1, 2); seg(p, t, 10, 2, 13, 2, c2, 1); }
        else { seg(p, t, 4, 12, 11, 5, handle, 2); seg(p, t, 9, 2, 14, 7, c1, 2); seg(p, t, 10, 2, 14, 5, c2, 1); seg(p, t, 13, 7, 14, 9, c1, 2); }
    }

    /** 1.6.0: new ores (101..105), power blocks (106..119), signs & campfire, materials (125..131), tools (132..156), climate gear (157..159). */
    private static void paintV2Tiles(Pixmap p) {
        final int PAPER = rgb(0.95f, 0.93f, 0.88f);
        final int INK = rgb(0.10f, 0.12f, 0.13f);
        final int WOOD = rgb(0.58f, 0.42f, 0.25f), WOODD = rgb(0.36f, 0.26f, 0.17f), WOODH = rgb(0.74f, 0.58f, 0.36f);
        final int METAL = rgb(0.50f, 0.54f, 0.56f), METALL = rgb(0.78f, 0.82f, 0.84f), METALD = rgb(0.27f, 0.30f, 0.32f);
        final int COPPER = rgb(0.80f, 0.46f, 0.24f), COPPERL = rgb(0.96f, 0.68f, 0.40f);
        final int GOLD = rgb(0.93f, 0.74f, 0.26f), GOLDL = rgb(1.0f, 0.92f, 0.56f);
        final int SILVER = rgb(0.80f, 0.84f, 0.88f), SILVERL = rgb(0.96f, 0.98f, 1.0f);
        final int DIAMOND = rgb(0.30f, 0.82f, 0.88f), DIAMONDL = rgb(0.78f, 0.98f, 1.0f);
        final int EMERALD = rgb(0.20f, 0.72f, 0.42f), EMERALDL = rgb(0.62f, 0.96f, 0.74f);
        final int TUNG = rgb(0.44f, 0.44f, 0.46f), TUNGL = rgb(0.72f, 0.70f, 0.66f);
        final int stoneA = rgb(0.44f, 0.46f, 0.44f), stoneB = rgb(0.35f, 0.37f, 0.35f);
        // 101..105 ores
        int[] oreA = {rgb(0.18f, 0.62f, 0.70f), rgb(0.09f, 0.10f, 0.11f), rgb(0.62f, 0.68f, 0.72f), rgb(0.12f, 0.52f, 0.30f), rgb(0.20f, 0.20f, 0.24f)};
        int[] oreB = {DIAMONDL, rgb(0.30f, 0.32f, 0.34f), SILVERL, EMERALDL, rgb(0.86f, 0.72f, 0.36f)};
        for (int i = 0; i < 5; i++) {
            int t = 101 + i;
            noiseFill(p, t, stoneA, stoneB, 0.45f, 1100 + i);
            int[] spots = {2, 3, 9, 4, 4, 11, 11, 9, 7, 6, 13, 12, 2, 10, 12, 2, 6, 8};
            for (int k = 0; k < spots.length; k += 2) {
                int sx = spots[k], sy = spots[k + 1];
                box(p, t, sx, sy, sx + 1, sy + 1, oreA[i]);
                px(p, t, sx, sy, oreB[i]);
            }
        }
        // 106 battery: copper top / lightning mark
        fill(p, 106, rgb(0.16f, 0.19f, 0.20f));
        box(p, 106, 3, 2, 12, 13, METAL); box(p, 106, 4, 3, 11, 12, rgb(0.22f, 0.27f, 0.30f));
        box(p, 106, 2, 4, 3, 8, COPPER); box(p, 106, 12, 4, 13, 8, COPPER); box(p, 106, 2, 10, 3, 12, COPPERL); box(p, 106, 12, 10, 13, 12, COPPERL);
        seg(p, 106, 8, 3, 6, 8, GOLDL, 2); seg(p, 106, 6, 8, 9, 8, GOLDL, 2); seg(p, 106, 9, 8, 7, 12, GOLDL, 2);
        // 107 solar top / 108 side / 109 bottom
        for (int t : new int[]{107, 108, 109}) {
            fill(p, t, rgb(0.84f, 0.86f, 0.82f));
            box(p, t, 1, 1, 14, 14, rgb(0.20f, 0.38f, 0.58f));
            for (int k = 0; k < 16; k += 3) { for (int x = 2; x < 14; x++) px(p, t, x, k + 1, rgb(0.82f, 0.90f, 0.94f)); for (int y = 2; y < 14; y++) px(p, t, k + 1, y, rgb(0.82f, 0.90f, 0.94f)); }
            if (t == 107) { disc(p, t, 12f, 4f, 2.2f, GOLDL); disc(p, t, 12f, 4f, 1.2f, rgb(1f, 0.98f, 0.86f)); }
            if (t == 108) { box(p, t, 1, 1, 14, 3, METAL); box(p, t, 1, 12, 14, 14, METAL); }
        }
        // 110 water wheel
        fill(p, 110, rgb(0.13f, 0.28f, 0.42f));
        disc(p, 110, 7.5f, 7.5f, 7.4f, WOODD); disc(p, 110, 7.5f, 7.5f, 6.2f, WOOD);
        for (int k = 0; k < 8; k++) { double a = k * Math.PI / 4; seg(p, 110, 7, 7, 7 + (int)(Math.cos(a) * 5.8), 7 + (int)(Math.sin(a) * 5.8), k % 2 == 0 ? WOODH : METALL, 1); }
        disc(p, 110, 7.5f, 7.5f, 1.6f, COPPER);
        // 111 hand crank base
        fill(p, 111, WOOD); for (int y = 2; y < 14; y += 3) for (int x = 0; x < 16; x++) px(p, 111, x, y, WOODD);
        disc(p, 111, 7.5f, 8f, 4.4f, METALD); disc(p, 111, 7.5f, 8f, 3.2f, METAL); disc(p, 111, 8.5f, 7f, 1.2f, COPPERL);
        seg(p, 111, 7, 8, 12, 3, rgb(0.86f, 0.68f, 0.32f), 2);
        // 112 piston side, 113 top, 114 head hidden
        fill(p, 112, METAL); box(p, 112, 0, 0, 15, 2, METALL); box(p, 112, 0, 13, 15, 15, METALD);
        box(p, 112, 2, 4, 13, 6, WOOD); box(p, 112, 2, 9, 13, 11, WOOD); for (int x = 3; x < 13; x += 3) { box(p, 112, x, 4, x, 11, WOODD); }
        fill(p, 113, METAL); box(p, 113, 2, 2, 13, 13, rgb(0.34f, 0.38f, 0.40f)); box(p, 113, 4, 4, 11, 11, WOOD); box(p, 113, 5, 5, 10, 10, WOODH);
        fill(p, 114, WOOD); box(p, 114, 0, 0, 15, 2, METALL); box(p, 114, 0, 13, 15, 15, METALD); box(p, 114, 1, 6, 14, 9, WOODH);
        // 115 emitter side / 116 top / 117 bottom
        fill(p, 115, rgb(0.22f, 0.24f, 0.25f)); box(p, 115, 1, 1, 14, 14, METAL); box(p, 115, 3, 3, 12, 12, rgb(0.18f, 0.20f, 0.21f));
        disc(p, 115, 7.5f, 7.5f, 3.4f, rgb(0.56f, 0.22f, 0.12f)); disc(p, 115, 7.5f, 7.5f, 2.2f, rgb(0.95f, 0.44f, 0.18f)); disc(p, 115, 7.5f, 7.5f, 1.0f, rgb(1f, 0.86f, 0.48f));
        for (int y = 2; y < 14; y += 4) for (int x = 2; x < 14; x += 4) px(p, 115, x, y, COPPERL);
        fill(p, 116, rgb(0.26f, 0.28f, 0.29f)); box(p, 116, 2, 2, 13, 13, COPPER); box(p, 116, 4, 4, 11, 11, rgb(0.22f, 0.24f, 0.25f)); disc(p, 116, 7.5f, 7.5f, 2.2f, METALL);
        fill(p, 117, rgb(0.24f, 0.26f, 0.27f)); box(p, 117, 2, 2, 13, 13, METALD);
        // 118 delay: circuit amber clock
        fill(p, 118, rgb(0.16f, 0.28f, 0.24f)); box(p, 118, 1, 1, 14, 14, rgb(0.20f, 0.34f, 0.29f));
        seg(p, 118, 2, 3, 13, 3, COPPERL, 1); seg(p, 118, 2, 12, 13, 12, COPPERL, 1);
        disc(p, 118, 7.5f, 7.5f, 4.0f, rgb(0.92f, 0.84f, 0.58f)); seg(p, 118, 7, 7, 7, 4, INK, 1); seg(p, 118, 7, 7, 10, 9, INK, 1); disc(p, 118, 7.5f, 7.5f, 1f, rgb(0.74f, 0.28f, 0.20f));
        // 119 infrared sensor
        fill(p, 119, rgb(0.17f, 0.18f, 0.20f)); box(p, 119, 1, 1, 14, 14, METAL);
        disc(p, 119, 7.5f, 7.5f, 4.2f, rgb(0.28f, 0.10f, 0.10f)); disc(p, 119, 7.5f, 7.5f, 2.6f, rgb(0.82f, 0.22f, 0.18f)); disc(p, 119, 6.5f, 6.5f, 1.0f, rgb(1f, 0.72f, 0.62f));
        for (int i = 0; i < 4; i++) px(p, 119, 2 + i * 3, 14, COPPERL);
        // 120 threshold gauge
        fill(p, 120, rgb(0.20f, 0.22f, 0.24f)); box(p, 120, 1, 2, 14, 13, rgb(0.88f, 0.86f, 0.78f));
        for (int k = 0; k < 8; k++) { int x = 2 + k * 1.5f > 13 ? 13 : (int)(2 + k * 1.55f); px(p, 120, x, 11, k < 4 ? rgb(0.28f, 0.62f, 0.36f) : rgb(0.82f, 0.30f, 0.22f)); px(p, 120, x, 10, METALD); }
        seg(p, 120, 8, 11, 11, 4, rgb(0.74f, 0.22f, 0.18f), 1); disc(p, 120, 8f, 11f, 1.2f, METAL);
        // 121 large sign / 122 small sign
        for (int t = 121; t <= 122; t++) {
            fill(p, t, WOODD); box(p, t, 1, 1, 14, 14, rgb(0.94f, 0.90f, 0.80f));
            if (t == 121) { // two bold brush characters
                box(p, t, 3, 3, 6, 4, INK); box(p, t, 4, 4, 5, 8, INK); box(p, t, 3, 8, 6, 9, INK); box(p, t, 3, 5, 6, 6, INK);
                box(p, t, 9, 3, 12, 4, INK); seg(p, t, 9, 5, 12, 8, INK, 2); seg(p, t, 12, 5, 9, 8, INK, 1); box(p, t, 9, 9, 12, 11, INK);
            } else { // lines of small script
                for (int r = 0; r < 5; r++) for (int x = 3; x < (r % 2 == 0 ? 13 : 11); x += 2) px(p, t, x, 3 + r * 2, INK);
            }
            box(p, t, 7, 14, 8, 15, WOOD);
        }
        // 123 campfire
        fill(p, 123, rgb(0.22f, 0.19f, 0.16f));
        seg(p, 123, 2, 12, 13, 10, WOOD, 2); seg(p, 123, 3, 10, 14, 12, WOODD, 2);
        disc(p, 123, 7.5f, 9f, 4.2f, rgb(0.86f, 0.32f, 0.12f)); disc(p, 123, 7.5f, 8f, 3.0f, rgb(1f, 0.56f, 0.16f)); disc(p, 123, 7.5f, 7f, 1.8f, rgb(1f, 0.84f, 0.36f)); disc(p, 123, 7.5f, 6f, 0.9f, rgb(1f, 0.98f, 0.78f));
        // 124 ice block
        fill(p, 124, rgb(0.70f, 0.86f, 0.94f));
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if ((x + y * 3) % 7 == 0) px(p, 124, x, y, rgb(0.88f, 0.96f, 1f));
        seg(p, 124, 2, 4, 8, 2, rgb(0.92f, 0.98f, 1f), 1); seg(p, 124, 8, 2, 13, 9, rgb(0.86f, 0.94f, 1f), 1); seg(p, 124, 4, 11, 11, 13, rgb(0.60f, 0.80f, 0.90f), 1);
        // 125..131 materials
        fill(p, 125, PAPER); // diamond gem
        seg(p, 125, 8, 3, 12, 8, DIAMOND, 3); seg(p, 125, 8, 3, 4, 8, DIAMOND, 3); seg(p, 125, 4, 8, 8, 13, rgb(0.20f, 0.62f, 0.72f), 2); seg(p, 125, 12, 8, 8, 13, rgb(0.20f, 0.62f, 0.72f), 2); seg(p, 125, 6, 7, 8, 5, DIAMONDL, 1);
        fill(p, 126, PAPER); // carbon chunk
        disc(p, 126, 8f, 8.5f, 4.6f, rgb(0.10f, 0.11f, 0.12f)); disc(p, 126, 7f, 7.2f, 2.4f, rgb(0.28f, 0.30f, 0.32f)); disc(p, 126, 10f, 10f, 1.5f, rgb(0.40f, 0.42f, 0.44f));
        fill(p, 127, PAPER); // graphite block
        for (int r = 0; r < 3; r++) { box(p, 127, 3 + r, 4 + r * 3, 12 - r, 6 + r * 3, rgb(0.24f, 0.25f, 0.27f)); for (int x = 4 + r; x < 12 - r; x++) px(p, 127, x, 4 + r * 3, rgb(0.52f, 0.54f, 0.56f)); }
        fill(p, 128, PAPER); // silver ingot
        box(p, 128, 3, 6, 12, 10, SILVER); box(p, 128, 4, 4, 11, 6, SILVERL); box(p, 128, 2, 10, 13, 11, rgb(0.56f, 0.60f, 0.66f)); px(p, 128, 7, 5, rgb(1f, 1f, 1f));
        fill(p, 129, PAPER); // emerald gem
        disc(p, 129, 7.5f, 8f, 4.7f, EMERALD); disc(p, 129, 7.5f, 8f, 3.1f, EMERALDL); seg(p, 129, 5, 6, 7, 4, rgb(0.86f, 1f, 0.90f), 1);
        fill(p, 130, PAPER); // tungsten ingot
        box(p, 130, 3, 6, 12, 10, TUNG); box(p, 130, 4, 4, 11, 6, TUNGL); box(p, 130, 2, 10, 13, 11, rgb(0.26f, 0.26f, 0.28f)); box(p, 130, 4, 4, 5, 5, GOLDL);
        fill(p, 131, PAPER); // silver tael sycee
        disc(p, 131, 8f, 9f, 5.0f, SILVER); disc(p, 131, 8f, 8f, 3.6f, SILVERL); box(p, 131, 6, 4, 9, 6, rgb(0.62f, 0.68f, 0.74f)); box(p, 131, 6, 3, 9, 4, SILVERL);
        // 132..156 tools
        int[][] pal = {{GOLD, GOLDL, COPPER, WOODD}, {SILVER, SILVERL, rgb(0.60f, 0.64f, 0.68f), WOODD},
                {DIAMOND, DIAMONDL, rgb(0.16f, 0.54f, 0.62f), WOODD}, {EMERALD, EMERALDL, rgb(0.10f, 0.44f, 0.26f), WOODD},
                {TUNG, TUNGL, GOLD, WOODD}};
        for (int m = 0; m < 5; m++) for (int k = 0; k < 5; k++) paintTool(p, 132 + m * 5 + k, k, pal[m][0], pal[m][1], WOOD, WOODD);
        // 157 fur coat
        fill(p, 157, PAPER);
        box(p, 157, 4, 3, 11, 13, rgb(0.56f, 0.40f, 0.25f)); box(p, 157, 5, 4, 10, 12, rgb(0.74f, 0.56f, 0.36f));
        box(p, 157, 2, 4, 4, 8, rgb(0.56f, 0.40f, 0.25f)); box(p, 157, 11, 4, 13, 8, rgb(0.56f, 0.40f, 0.25f));
        box(p, 157, 6, 2, 9, 4, rgb(0.94f, 0.92f, 0.84f)); box(p, 157, 7, 5, 8, 12, WOODD); for (int y = 5; y < 13; y += 2) px(p, 157, 8, y, GOLDL);
        // 158 bamboo umbrella
        fill(p, 158, PAPER);
        for (int a = 0; a < 8; a++) { double ang = Math.PI + a * Math.PI / 7; seg(p, 158, 8, 9, 8 + (int)(Math.cos(ang) * 6.5), 9 + (int)(Math.sin(ang) * 4.5), rgb(0.62f, 0.76f, 0.46f), 1); }
        seg(p, 158, 8, 9, 8, 14, WOODD, 2); box(p, 158, 6, 2, 10, 4, rgb(0.48f, 0.64f, 0.34f)); seg(p, 158, 5, 8, 11, 8, WOOD, 1);
        // 159 iced tea
        fill(p, 159, PAPER);
        box(p, 159, 4, 5, 11, 13, rgb(0.86f, 0.96f, 1f)); box(p, 159, 5, 6, 10, 12, rgb(0.60f, 0.36f, 0.18f)); box(p, 159, 4, 3, 11, 5, rgb(0.74f, 0.86f, 0.92f));
        seg(p, 159, 9, 3, 12, 1, rgb(0.90f, 0.32f, 0.24f), 2); box(p, 159, 6, 7, 7, 8, rgb(0.92f, 0.98f, 1f)); box(p, 159, 8, 9, 9, 10, rgb(0.80f, 0.92f, 0.98f));
    }


    /** 1.7.0 tiles 160..198: farmland, crops (cut-out cross sprites), furnace, motor, ancient materials, armour. */
    private static void paint17Tiles(Pixmap p) {
        final int CLEAR = 0x00000000;
        // 160 farmland top — dry tilled soil with furrows
        noiseFill(p, 160, rgb(0.42f, 0.30f, 0.20f), rgb(0.50f, 0.36f, 0.24f), 0.35f, 1601);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (y % 4 == 1) px(p, 160, x, y, rgb(0.30f, 0.21f, 0.14f));
            if (y % 4 == 2 && (x + y) % 3 == 0) px(p, 160, x, y, rgb(0.56f, 0.41f, 0.27f));
        }
        // 161 moist farmland top — dark wet loam with cool sheen
        noiseFill(p, 161, rgb(0.25f, 0.19f, 0.15f), rgb(0.31f, 0.24f, 0.18f), 0.35f, 1611);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (y % 4 == 1) px(p, 161, x, y, rgb(0.14f, 0.11f, 0.10f));
            if (y % 4 == 2 && (x + y) % 4 == 0) px(p, 161, x, y, rgb(0.40f, 0.45f, 0.44f));
        }
        // 162 farmland side — packed earth
        noiseFill(p, 162, rgb(0.40f, 0.29f, 0.20f), rgb(0.47f, 0.34f, 0.23f), 0.35f, 1621);
        for (int x = 0; x < 16; x++) px(p, 162, x, 0, rgb(0.55f, 0.40f, 0.26f));
        // 163..165 wheat stages (cut-out sprites: transparent background)
        paintCropStages(p, 163, new int[]{
                1603, 1613
        }, new float[]{0.55f, 0.85f, 1.0f}, new float[]{0.55f, 0.42f, 0.16f}, 0.78f, 0.62f);
        // 166..168 rice stages
        paintCropStages(p, 166, new int[]{1663, 1673}, new float[]{0.42f, 0.72f, 0.92f}, new float[]{0.35f, 0.55f, 0.14f}, 0.66f, 0.52f);
        // 169..171 corn stages
        paintCropStages(p, 169, new int[]{1693, 1703}, new float[]{0.38f, 0.78f, 0.96f}, new float[]{0.48f, 0.62f, 0.20f}, 1.0f, 0.95f);
        // 172..174 potato stages
        paintCropStages(p, 172, new int[]{1723, 1733}, new float[]{0.40f, 0.70f, 0.90f}, new float[]{0.32f, 0.50f, 0.18f}, 0.52f, 0.72f);
        // 175 furnace — stone frame with glowing hearth mouth
        noiseFill(p, 175, rgb(0.36f, 0.38f, 0.38f), rgb(0.43f, 0.45f, 0.45f), 0.35f, 1751);
        for (int i = 0; i < 16; i++) {
            px(p, 175, i, 0, rgb(0.22f, 0.23f, 0.24f)); px(p, 175, i, 15, rgb(0.22f, 0.23f, 0.24f));
            px(p, 175, 0, i, rgb(0.27f, 0.28f, 0.29f)); px(p, 175, 15, i, rgb(0.19f, 0.20f, 0.21f));
        }
        for (int y = 6; y < 14; y++) for (int x = 4; x < 12; x++) {
            float d = Math.abs(x - 7.5f) / 4f + Math.abs(y - 10f) / 4f;
            px(p, 175, x, y, d < 0.45f ? rgb(1.0f, 0.86f, 0.42f) : (d < 0.8f ? rgb(0.96f, 0.48f, 0.14f) : rgb(0.28f, 0.10f, 0.06f)));
        }
        for (int x = 3; x < 13; x += 2) px(p, 175, x, 14, rgb(0.20f, 0.12f, 0.08f));
        // 176 electric motor — copper coils, iron housing and a spinning brass rotor mark
        noiseFill(p, 176, rgb(0.23f, 0.25f, 0.27f), rgb(0.29f, 0.31f, 0.33f), 0.3f, 1761);
        for (int y = 3; y < 13; y++) for (int x = 2; x < 14; x++) {
            boolean coil = (x >= 4 && x <= 6) || (x >= 9 && x <= 11);
            if (coil && y >= 4 && y <= 11) px(p, 176, x, y, (y % 2 == 0) ? rgb(0.82f, 0.46f, 0.22f) : rgb(0.58f, 0.30f, 0.14f));
        }
        for (int y = 5; y < 11; y++) for (int x = 7; x < 9; x++) px(p, 176, x, y, rgb(0.86f, 0.74f, 0.36f));
        px(p, 176, 7, 7, rgb(0.22f, 0.25f, 0.27f)); px(p, 176, 8, 8, rgb(0.22f, 0.25f, 0.27f));
        for (int x = 2; x < 14; x++) { px(p, 176, x, 2, rgb(0.13f, 0.14f, 0.15f)); px(p, 176, x, 13, rgb(0.13f, 0.14f, 0.15f)); }
        // 177 汉白玉 — pale marble with soft grey veins
        noiseFill(p, 177, rgb(0.92f, 0.91f, 0.87f), rgb(0.96f, 0.95f, 0.92f), 0.3f, 1771);
        for (int i = 0; i < 3; i++) {
            int y0 = 2 + i * 5;
            for (int x = 0; x < 16; x++) px(p, 177, x, y0 + (int) Math.round(Math.sin((x + i * 3) * 0.7f) * 1.2f), rgb(0.74f, 0.74f, 0.72f));
        }
        for (int y = 0; y < 16; y++) { px(p, 177, 0, y, rgb(0.80f, 0.80f, 0.77f)); px(p, 177, 15, y, rgb(0.80f, 0.80f, 0.77f)); }
        // 178 青石砖 — blue-grey bricks with pale mortar
        noiseFill(p, 178, rgb(0.36f, 0.42f, 0.44f), rgb(0.42f, 0.48f, 0.50f), 0.3f, 1781);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            boolean m = (y % 4 == 0) || ((y / 4) % 2 == 0 ? x == 0 || x == 8 : x == 4 || x == 12);
            if (m) px(p, 178, x, y, rgb(0.63f, 0.67f, 0.66f));
            else if (y % 4 == 1 && (x % 8 == 2)) px(p, 178, x, y, rgb(0.50f, 0.56f, 0.58f));
        }
        // 179 金琉璃瓦 — golden glazed roof tiles
        paintGlazed(p, 179, rgb(0.96f, 0.78f, 0.28f), rgb(0.99f, 0.90f, 0.52f), rgb(0.62f, 0.42f, 0.12f));
        // 180 绿琉璃瓦 — green glazed roof tiles
        paintGlazed(p, 180, rgb(0.24f, 0.58f, 0.42f), rgb(0.52f, 0.82f, 0.62f), rgb(0.10f, 0.30f, 0.22f));
        // 181 雕花木窗 — lattice window with paper backing
        fill(p, 181, rgb(0.90f, 0.85f, 0.72f));
        for (int i = 0; i < 16; i++) {
            px(p, 181, i, 0, rgb(0.33f, 0.20f, 0.12f)); px(p, 181, i, 1, rgb(0.45f, 0.28f, 0.16f)); px(p, 181, i, 15, rgb(0.26f, 0.15f, 0.09f));
            px(p, 181, 0, i, rgb(0.40f, 0.25f, 0.14f)); px(p, 181, 1, i, rgb(0.45f, 0.28f, 0.16f)); px(p, 181, 15, i, rgb(0.26f, 0.15f, 0.09f));
        }
        for (int i = 2; i < 14; i++) { px(p, 181, i, 7, rgb(0.42f, 0.26f, 0.15f)); px(p, 181, 7, i, rgb(0.42f, 0.26f, 0.15f)); }
        for (int i = 3; i < 6; i++) { px(p, 181, i, 3, rgb(0.42f, 0.26f, 0.15f)); px(p, 181, 15 - i, 3, rgb(0.42f, 0.26f, 0.15f)); px(p, 181, i, 12, rgb(0.42f, 0.26f, 0.15f)); px(p, 181, 15 - i, 12, rgb(0.42f, 0.26f, 0.15f)); }
        // 182 朱漆门 — vermilion planks with gold studs & ring pulls
        noiseFill(p, 182, rgb(0.68f, 0.17f, 0.12f), rgb(0.78f, 0.23f, 0.16f), 0.3f, 1821);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (x == 7 || x == 8 || y == 0 || y == 15) px(p, 182, x, y, rgb(0.30f, 0.08f, 0.06f));
        }
        int[] sy = {3, 6, 10, 13};
        for (int yy : sy) for (int xx : new int[]{2, 5, 10, 13}) px(p, 182, xx, yy, rgb(0.95f, 0.80f, 0.36f));
        for (int y = 7; y < 11; y++) for (int x = 5; x < 11; x++) if (y == 7 || y == 10 || x == 5 || x == 10) px(p, 182, x, y, rgb(0.90f, 0.72f, 0.30f));
        // 183 saddle (item icon)
        fill(p, 183, CLEAR);
        for (int y = 4; y < 12; y++) for (int x = 2; x < 14; x++) {
            float dx = (x - 7.5f) / 6.2f, dy = (y - 6.2f) / 2.6f;
            float d = dx * dx + dy * dy;
            if (d < 1f && y <= 9) px(p, 183, x, y, d < 0.45f ? rgb(0.56f, 0.32f, 0.16f) : rgb(0.42f, 0.23f, 0.12f));
        }
        for (int y = 9; y < 14; y++) { px(p, 183, 2, y, rgb(0.30f, 0.17f, 0.09f)); px(p, 183, 13, y, rgb(0.30f, 0.17f, 0.09f)); }
        for (int x = 4; x < 12; x++) px(p, 183, x, 9, rgb(0.86f, 0.68f, 0.34f));
        // seeds: 184 wheat, 185 rice, 186 corn
        fill(p, 184, CLEAR);
        for (int i = 0; i < 7; i++) {
            int x = 3 + (int) (rnd(i, 1, 1841) * 9), y = 4 + (int) (rnd(i, 2, 1843) * 8);
            px(p, 184, x, y, rgb(0.90f, 0.76f, 0.34f)); px(p, 184, x + 1, y, rgb(0.76f, 0.60f, 0.22f)); px(p, 184, x, y + 1, rgb(0.72f, 0.56f, 0.20f));
        }
        fill(p, 185, CLEAR);
        for (int i = 0; i < 7; i++) {
            int x = 3 + (int) (rnd(i, 1, 1851) * 9), y = 4 + (int) (rnd(i, 2, 1853) * 8);
            px(p, 185, x, y, rgb(0.82f, 0.86f, 0.52f)); px(p, 185, x + 1, y, rgb(0.66f, 0.70f, 0.36f)); px(p, 185, x, y + 1, rgb(0.58f, 0.62f, 0.30f));
        }
        fill(p, 186, CLEAR);
        for (int i = 0; i < 8; i++) {
            int x = 3 + (i % 4) * 3 - 1, y = 5 + (i / 4) * 4;
            px(p, 186, x, y, rgb(0.98f, 0.82f, 0.22f)); px(p, 186, x + 1, y, rgb(0.94f, 0.74f, 0.14f)); px(p, 186, x, y + 1, rgb(0.88f, 0.66f, 0.10f)); px(p, 186, x + 1, y + 1, rgb(0.82f, 0.58f, 0.08f));
        }
        // 187 potato
        fill(p, 187, CLEAR);
        for (int y = 4; y < 12; y++) for (int x = 3; x < 13; x++) {
            float dx = (x - 7.5f) / 4.8f, dy = (y - 7.5f) / 3.4f;
            if (dx * dx + dy * dy < 1f) px(p, 187, x, y, (dx * dx + dy * dy) > 0.7f ? rgb(0.50f, 0.36f, 0.20f) : rgb(0.68f, 0.52f, 0.30f));
        }
        px(p, 187, 6, 6, rgb(0.36f, 0.24f, 0.13f)); px(p, 187, 9, 8, rgb(0.36f, 0.24f, 0.13f)); px(p, 187, 7, 10, rgb(0.36f, 0.24f, 0.13f));
        // 188 wheat sheaf
        fill(p, 188, CLEAR);
        for (int x = 5; x < 11; x++) for (int y = 2 + (x % 2); y < 14; y++) px(p, 188, x, y, (y % 3 == 0 && x % 2 == 0) ? rgb(0.94f, 0.80f, 0.36f) : rgb(0.82f, 0.64f, 0.24f));
        for (int x = 4; x < 12; x++) px(p, 188, x, 9, rgb(0.52f, 0.30f, 0.14f));
        // 189 rice sheaf (greener grain)
        fill(p, 189, CLEAR);
        for (int x = 5; x < 11; x++) for (int y = 3 + (x % 2); y < 14; y++) px(p, 189, x, y, (y % 3 == 0) ? rgb(0.86f, 0.88f, 0.54f) : rgb(0.66f, 0.74f, 0.34f));
        for (int x = 4; x < 12; x++) px(p, 189, x, 10, rgb(0.42f, 0.44f, 0.20f));
        // 190 corn cob
        fill(p, 190, CLEAR);
        for (int y = 3; y < 13; y++) for (int x = 6; x < 10; x++) {
            boolean kernel = ((x + y) % 2 == 0);
            px(p, 190, x, y, kernel ? rgb(0.99f, 0.86f, 0.28f) : rgb(0.90f, 0.70f, 0.14f));
        }
        for (int y = 6; y < 14; y++) { px(p, 190, 5, y, rgb(0.30f, 0.56f, 0.22f)); px(p, 190, 10, y, rgb(0.30f, 0.56f, 0.22f)); }
        for (int x = 5; x < 11; x++) px(p, 190, x, 13, rgb(0.22f, 0.44f, 0.16f));
        // 191..194 gold armour
        paintArmor(p, 191, rgb(0.96f, 0.80f, 0.30f), rgb(0.99f, 0.92f, 0.60f), rgb(0.60f, 0.42f, 0.10f));
        // 195..198 diamond armour
        paintArmor(p, 195, rgb(0.42f, 0.84f, 0.86f), rgb(0.78f, 0.97f, 0.98f), rgb(0.16f, 0.46f, 0.52f));
    }

    /** Paints a 3-stage cut-out crop sprite set (3 consecutive tiles) with blades growing with stage. */
    private static void paintCropStages(Pixmap p, int tile0, int[] salts, float[] heights, float[] cols, float spread, float headSize) {
        final int CLEAR = 0x00000000;
        for (int st = 0; st < 3; st++) {
            int t = tile0 + st;
            fill(p, t, CLEAR);
            float h = heights[st] * 15f;
            int blades = 5 + st * 2;
            for (int i = 0; i < blades; i++) {
                float fx = 2.5f + (i + 0.5f) * (11f / blades) + (rnd(i, st, salts[0]) - 0.5f) * 1.6f;
                int x0 = Math.round(fx);
                int top = 15 - Math.round(h * (0.75f + rnd(i, st + 7, salts[1]) * 0.25f));
                float bend = (rnd(i, st + 3, salts[0] + 11) - 0.5f) * 4.2f * spread;
                int c = rgb(cols[0] * (0.82f + rnd(i, st, salts[1]) * 0.3f), cols[1] * (0.85f + rnd(i, 4, salts[0]) * 0.3f), cols[2]);
                int cd = mul(c, 0.72f);
                for (int y = 15; y >= top; y--) {
                    float k = (15 - y) / Math.max(1f, h);
                    int x = x0 + Math.round(bend * k * k);
                    px(p, t, x, y, k > 0.55f ? c : cd);
                    if (k > 0.8f) px(p, t, x + 1, y, c);
                }
                if (st == 2) {
                    int hx = x0 + Math.round(bend);
                    int hh = Math.max(2, Math.round(headSize * 3f));
                    for (int dy = 0; dy < hh; dy++) {
                        px(p, t, hx, top + dy, rgb(cols[0] * 1.12f, cols[1] * 1.08f, cols[2] * 1.05f));
                        px(p, t, hx + 1, top + dy + 1, mul(c, 1.05f));
                    }
                }
            }
        }
    }

    /** Glazed roof tiles: half-cylinder columns with bright highlight and dark seams. */
    private static void paintGlazed(Pixmap p, int t, int base, int hi, int dark) {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int col = x % 4;
            int c;
            if (col == 0) c = dark;
            else if (col == 1) c = mul(base, 0.90f);
            else if (col == 2) c = (y % 5 < 3) ? hi : base;
            else c = mul(base, 0.78f);
            if (y % 5 == 0) c = mul(c, 0.70f);
            px(p, t, x, y, c);
        }
    }

    /** Armour icons: tile, tile+1 helmet, tile+2 chest, tile+3 legs, tile+4 boots are NOT used; tile..tile+3 = helm/chest/legs/boots. */
    private static void paintArmor(Pixmap p, int base, int c0, int hi, int dark) {
        final int CLEAR = 0x00000000;
        // helmet
        fill(p, base, CLEAR);
        for (int y = 3; y < 12; y++) for (int x = 3; x < 13; x++) {
            float dx = (x - 7.5f) / 5.0f, dy = (y - 7.5f) / 4.6f;
            if (dx * dx + dy * dy < 1f && !(y > 8 && x > 6 && x < 9)) {
                int c = dy < -0.35f ? hi : (dx > 0.3f ? c0 : (dx < -0.45f ? dark : c0));
                px(p, base, x, y, c);
            }
        }
        for (int x = 3; x < 13; x++) px(p, base, x, 11, dark);
        // chestplate
        int tc = base + 1;
        fill(p, tc, CLEAR);
        for (int y = 3; y < 13; y++) for (int x = 2; x < 14; x++) {
            boolean body = x >= 4 && x <= 11;
            boolean shoulder = y >= 3 && y <= 7 && (x == 2 || x == 3 || x == 12 || x == 13);
            if (body || shoulder) {
                int c = (y < 5) ? hi : (x >= 11 ? dark : c0);
                if (body && y == 6 && (x == 7 || x == 8)) c = dark;
                px(p, tc, x, y, c);
            }
        }
        for (int x = 4; x < 12; x++) px(p, tc, x, 13, dark);
        // leggings
        int tl = base + 2;
        fill(p, tl, CLEAR);
        for (int y = 3; y < 14; y++) for (int x = 4; x < 12; x++) {
            if (x == 7 || x == 8) continue;
            px(p, tl, x, y, (x >= 9 || y < 5) ? (x >= 9 ? dark : hi) : c0);
        }
        for (int x = 4; x < 12; x++) if (x != 7 && x != 8) px(p, tl, x, 3, hi);
        // boots
        int tb = base + 3;
        fill(p, tb, CLEAR);
        for (int y = 8; y < 13; y++) for (int x = 3; x < 13; x++) {
            if ((x >= 3 && x <= 6) || (x >= 9 && x <= 12)) {
                boolean toe = y >= 11;
                px(p, tb, x, y, toe ? dark : ((x == 4 || x == 10) && y == 9 ? hi : c0));
            }
        }
    }


    /** 1.9.0: bedrock, peach / willow / cherry trees & bed (tiles 199..207). */
    private static void paint19Tiles(Pixmap p) {
        // 199 peach log — warm red-brown bark with fine vertical grain
        noiseFill(p, 199, rgb(0.40f, 0.23f, 0.17f), rgb(0.50f, 0.30f, 0.21f), 0.34f, 1901);
        for (int x = 0; x < 16; x++) {
            if (rnd(x, 0, 1902) > 0.45f) {
                int y0 = (int)(rnd(x, 1, 1903) * 16), len = 4 + (int)(rnd(x, 2, 1904) * 9);
                for (int y = y0; y < y0 + len; y++) px(p, 199, x, y % 16, rnd(x, y, 1905) > 0.45f ? rgb(0.26f, 0.14f, 0.10f) : rgb(0.60f, 0.38f, 0.27f));
            }
        }
        for (int y = 3; y < 16; y += 6) for (int x = 0; x < 16; x++) if (rnd(x, y, 1906) > 0.72f) px(p, 199, x, y, rgb(0.68f, 0.46f, 0.34f));
        // 200 peach blossom leaves — pink-white petals among small green leaves
        noiseFill(p, 200, rgb(0.90f, 0.60f, 0.68f), rgb(0.98f, 0.80f, 0.84f), 0.55f, 1907);
        for (int i = 0; i < 26; i++) {
            int x = (int)(rnd(i, 1, 1908) * 15), y = (int)(rnd(i, 2, 1909) * 15);
            float r = rnd(i, 3, 1910);
            if (r > 0.52f) {
                px(p, 200, x, y, rgb(0.99f, 0.91f, 0.92f)); px(p, 200, (x + 1) & 15, y, rgb(0.96f, 0.74f, 0.80f));
                px(p, 200, x, (y + 1) & 15, rgb(0.90f, 0.48f, 0.60f));
            } else if (r > 0.30f) {
                px(p, 200, x, y, rgb(0.42f, 0.56f, 0.30f)); px(p, 200, (x + 1) & 15, y, rgb(0.30f, 0.44f, 0.24f));
            } else {
                px(p, 200, x, y, rgb(0.84f, 0.42f, 0.54f));
            }
        }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (rnd(x, y, 1911) < 0.10f) px(p, 200, x, y, 0x00000000);
        // 201 willow log — grey-green bark
        noiseFill(p, 201, rgb(0.33f, 0.38f, 0.28f), rgb(0.40f, 0.45f, 0.32f), 0.34f, 1912);
        for (int x = 0; x < 16; x += 2) {
            int y0 = (int)(rnd(x, 1, 1913) * 16), len = 5 + (int)(rnd(x, 2, 1914) * 8);
            for (int y = y0; y < y0 + len; y++) px(p, 201, x, y % 16, rnd(x, y, 1915) > 0.5f ? rgb(0.22f, 0.27f, 0.19f) : rgb(0.50f, 0.55f, 0.40f));
        }
        // 202 willow leaves — fresh drooping green strands
        noiseFill(p, 202, rgb(0.40f, 0.62f, 0.30f), rgb(0.55f, 0.75f, 0.38f), 0.45f, 1916);
        for (int x = 1; x < 16; x += 2) {
            int y0 = (int)(rnd(x, 0, 1917) * 16), len = 4 + (int)(rnd(x, 1, 1918) * 9);
            for (int y = y0; y < y0 + len; y++) {
                float r = rnd(x, y, 1919);
                px(p, 202, x, y % 16, r > 0.55f ? rgb(0.66f, 0.84f, 0.44f) : rgb(0.28f, 0.48f, 0.22f));
            }
        }
        for (int i = 0; i < 10; i++) px(p, 202, (int)(rnd(i, 1, 1920) * 16), (int)(rnd(i, 2, 1921) * 16), rgb(0.80f, 0.92f, 0.55f));
        // 203 cherry log — dark reddish bark with horizontal lenticels
        noiseFill(p, 203, rgb(0.26f, 0.15f, 0.14f), rgb(0.34f, 0.20f, 0.18f), 0.36f, 1922);
        for (int y = 1; y < 16; y += 4) {
            int x0 = (int)(rnd(y, 3, 1923) * 10), len = 3 + (int)(rnd(y, 4, 1924) * 5);
            for (int k = 0; k < len; k++) px(p, 203, (x0 + k) & 15, y, rgb(0.55f, 0.37f, 0.32f));
        }
        for (int i = 0; i < 10; i++) px(p, 203, (int)(rnd(i, 1, 1925) * 16), (int)(rnd(i, 2, 1926) * 16), rgb(0.15f, 0.08f, 0.08f));
        // 204 cherry blossom leaves — soft pale pink canopy with deeper pink clusters
        noiseFill(p, 204, rgb(0.93f, 0.68f, 0.76f), rgb(0.99f, 0.85f, 0.89f), 0.55f, 1927);
        for (int i = 0; i < 24; i++) {
            int x = (int)(rnd(i, 1, 1928) * 15), y = (int)(rnd(i, 2, 1929) * 15);
            float r = rnd(i, 3, 1930);
            if (r > 0.58f) {
                px(p, 204, x, y, rgb(1.0f, 0.95f, 0.96f)); px(p, 204, (x + 1) & 15, y, rgb(0.99f, 0.82f, 0.87f));
            } else if (r > 0.28f) {
                px(p, 204, x, y, rgb(0.86f, 0.46f, 0.60f));
            } else {
                px(p, 204, x, y, rgb(0.76f, 0.34f, 0.48f)); px(p, 204, x, (y + 1) & 15, rgb(0.84f, 0.44f, 0.56f));
            }
        }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (rnd(x, y, 1931) < 0.10f) px(p, 204, x, y, 0x00000000);
        // 205 bed top — white pillow strip + folded indigo quilt
        fill(p, 205, rgb(0.88f, 0.86f, 0.80f));
        for (int y = 0; y < 5; y++) for (int x = 1; x < 15; x++) {
            float e = (x == 1 || x == 14 || y == 0 || y == 4) ? 0.82f : 1f;
            px(p, 205, x, y, rgb(0.95f * e, 0.94f * e, 0.90f * e));
        }
        for (int y = 5; y < 16; y++) for (int x = 0; x < 16; x++) {
            boolean border = y == 5 || x == 0 || x == 15 || y == 15;
            int c = border ? rgb(0.20f, 0.28f, 0.42f) : (((x + y) % 5 == 0) ? rgb(0.48f, 0.58f, 0.72f) : rgb(0.31f, 0.42f, 0.58f));
            px(p, 205, x, y, c);
        }
        // 206 bed side — wood frame + white mattress + blanket
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int c;
            if (y < 4) c = rgb(0.94f, 0.93f, 0.89f); // pillow
            else if (y < 7) c = rgb(0.85f, 0.83f, 0.77f);
            else if (y < 12) c = rgb(0.31f, 0.42f, 0.58f);
            else if (y == 12) c = rgb(0.20f, 0.28f, 0.42f);
            else c = (y == 13) ? rgb(0.48f, 0.33f, 0.22f) : rgb(0.36f, 0.24f, 0.16f);
            if (y >= 13 && (x == 0 || x == 15)) c = rgb(0.28f, 0.18f, 0.12f);
            px(p, 206, x, y, c);
        }
        // 207 bedrock — high-contrast dark mottled stone
        noiseFill(p, 207, rgb(0.13f, 0.13f, 0.15f), rgb(0.30f, 0.30f, 0.33f), 0.55f, 1932);
        for (int i = 0; i < 42; i++) {
            int x = (int)(rnd(i, 1, 1933) * 16), y = (int)(rnd(i, 2, 1934) * 16);
            float r = rnd(i, 3, 1935);
            px(p, 207, x, y, r > 0.62f ? rgb(0.44f, 0.44f, 0.48f) : rgb(0.05f, 0.05f, 0.06f));
        }
    }


    /** 1.10.14: 地府/天庭方块 218..227 与羽翼/烟花/符箓/神兵 228..241。 */
    private static void paintRealmTiles(Pixmap p) {
        // 218 lava — bright molten crust with golden veins
        noiseFill(p, 218, rgb(0.95f, 0.32f, 0.04f), rgb(1.0f, 0.72f, 0.16f), 0.36f, 2181);
        for (int i = 0; i < 22; i++) {
            int x = (int)(rnd(i,1,2182) * 15), y = (int)(rnd(i,2,2183) * 15);
            int c = rnd(i,3,2184) > 0.55f ? rgb(1.0f, 0.92f, 0.48f) : rgb(0.55f, 0.10f, 0.02f);
            px(p, 218, x, y, c); px(p, 218, x + 1, y, c); if (rnd(i,4,2185) > 0.4f) px(p, 218, x, y + 1, c);
        }
        // 219 underworld portal — violet-magenta vortex
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float dx = x - 7.5f, dy = y - 7.5f, d = (float) Math.sqrt(dx * dx + dy * dy);
            float sw = (float) Math.sin(Math.atan2(dy, dx) * 3f + d * 0.85f);
            float k = Math.max(0f, 1f - d / 10.5f);
            float r = 0.20f + 0.30f * k + 0.12f * sw, g = 0.03f + 0.10f * k, b = 0.30f + 0.42f * k + 0.14f * sw;
            px(p, 219, x, y, rgb(r, g, b));
        }
        for (int i = 0; i < 8; i++) px(p, 219, 4 + (i * 5) % 9, 3 + (i * 7) % 10, rgb(0.94f, 0.62f, 1.0f));
        // 220 heaven portal — golden-white radiance
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float dx = x - 7.5f, dy = y - 7.5f, d = (float) Math.sqrt(dx * dx + dy * dy);
            float ray = 0.5f + 0.5f * (float) Math.sin(Math.atan2(dy, dx) * 6f + d * 0.6f);
            float k = Math.max(0f, 1f - d / 10.5f);
            px(p, 220, x, y, rgb(0.62f + 0.38f * k + 0.18f * ray, 0.58f + 0.34f * k, 0.36f + 0.52f * k * k + 0.1f * ray));
        }
        // 221 nether brick — dark crimson brick and mortar
        noiseFill(p, 221, rgb(0.27f, 0.07f, 0.08f), rgb(0.40f, 0.11f, 0.11f), 0.34f, 2211);
        for (int y = 3; y < 16; y += 5) for (int x = 0; x < 16; x++) px(p, 221, x, y, rgb(0.10f, 0.035f, 0.04f));
        for (int row = 0; row < 3; row++) {
            int off = (row & 1) * 4;
            for (int x = off; x < 16; x += 8) for (int y = row * 5 + 1; y < Math.min(16, row * 5 + 5); y++) px(p, 221, x, y, rgb(0.11f, 0.04f, 0.045f));
        }
        for (int i = 0; i < 12; i++) px(p, 221, (int)(rnd(i,1,2212)*16), (int)(rnd(i,2,2213)*16), rgb(0.55f, 0.18f, 0.16f));
        // 222 soul sand — ash brown-teal with ghostly faces
        noiseFill(p, 222, rgb(0.25f, 0.21f, 0.19f), rgb(0.36f, 0.34f, 0.30f), 0.40f, 2221);
        for (int[] f : new int[][]{{3,4},{10,9}}) {
            px(p, 222, f[0], f[1], rgb(0.06f, 0.09f, 0.10f)); px(p, 222, f[0] + 2, f[1], rgb(0.06f, 0.09f, 0.10f));
            px(p, 222, f[0] + 1, f[1] + 2, rgb(0.06f, 0.09f, 0.10f)); px(p, 222, f[0] + 1, f[1] + 3, rgb(0.74f, 0.86f, 0.82f));
        }
        // 223 hell fire — layered orange/gold flame body
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float fx = Math.abs(x - 7.5f) / 8f, fy = y / 15f;
            float wave = 0.55f + 0.28f * (float) Math.sin(x * 1.3f + y * 0.45f);
            float c = Math.max(0f, 1f - fx * 1.45f - (1f - fy) * wave * 0.7f);
            float r = 0.55f + 0.45f * c, g = 0.12f + 0.78f * c * c, b = 0.03f + 0.30f * c * c * c;
            px(p, 223, x, y, rgb(r, g, b));
        }
        // 224 heaven brick — warm white-gold jade brick
        noiseFill(p, 224, rgb(0.84f, 0.81f, 0.72f), rgb(0.94f, 0.91f, 0.83f), 0.32f, 2241);
        for (int y = 0; y < 16; y += 8) for (int x = 0; x < 16; x++) px(p, 224, x, y, rgb(0.68f, 0.56f, 0.36f));
        for (int row = 0; row < 2; row++) { int off = row * 8; for (int y = row * 8; y < row * 8 + 8; y++) px(p, 224, off, y, rgb(0.72f, 0.60f, 0.38f)); }
        for (int i = 0; i < 5; i++) px(p, 224, (int)(rnd(i,2,2242)*16), (int)(rnd(i,3,2243)*16), rgb(1.0f, 0.96f, 0.82f));
        // 225 heaven stone — pale blue jade with cloud swirls
        noiseFill(p, 225, rgb(0.68f, 0.78f, 0.84f), rgb(0.80f, 0.88f, 0.92f), 0.38f, 2251);
        for (int i = 0; i < 3; i++) for (int k = 0; k < 9; k++) {
            int x = (i * 6 + k) % 16, y = (i * 5 + (k * k) / 9) % 15;
            px(p, 225, x, y, rgb(0.95f, 0.97f, 0.99f)); px(p, 225, x, y + 1, rgb(0.55f, 0.68f, 0.78f));
        }
        // 226 heaven pillar — vermilion column wrapped with gold dragon
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float e = 1f - Math.abs(x - 7.5f) / 8f;
            px(p, 226, x, y, rgb(0.48f + 0.20f * e, 0.10f + 0.06f * e, 0.07f + 0.03f * e));
        }
        for (int i = 0; i < 16; i++) { int gx = 3 + (int)(Math.sin(i * 0.8f) * 3.5f + 3.5f); px(p, 226, gx, i, rgb(0.95f, 0.76f, 0.30f)); px(p, 226, gx + 1, i, rgb(0.72f, 0.52f, 0.18f)); }
        px(p, 226, 0, 0, rgb(0.82f, 0.64f, 0.26f)); px(p, 226, 15, 15, rgb(0.82f, 0.64f, 0.26f));
        // 227 cloud block — soft white cloud puff with pale pink shade
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float n = (float)Math.sin(x * 0.7f) * 0.5f + (float)Math.cos(y * 0.55f) * 0.5f + rnd(x,y,2271) * 0.35f;
            px(p, 227, x, y, n > 0.28f ? rgb(1.0f, 0.985f, 0.97f) : (n > -0.18f ? rgb(0.89f, 0.91f, 0.96f) : rgb(0.76f, 0.82f, 0.92f)));
        }
        // ---- items 228..241
        // 228 阴符 — black-purple talisman with crimson seal
        fill(p, 228, rgb(0.05f, 0.03f, 0.08f));
        for (int y = 1; y < 15; y++) for (int x = 4; x < 12; x++) px(p, 228, x, y, (y % 4 == 0) ? rgb(0.28f, 0.10f, 0.38f) : rgb(0.16f, 0.07f, 0.24f));
        for (int y = 4; y <= 11; y++) { px(p, 228, 8, y, rgb(0.92f, 0.70f, 0.28f)); if ((y & 1) == 0) { px(p, 228, 7, y, rgb(0.92f, 0.70f, 0.28f)); px(p, 228, 9, y, rgb(0.92f, 0.70f, 0.28f)); } }
        for (int y = 9; y <= 11; y++) for (int x = 6; x <= 10; x++) px(p, 228, x, y, rgb(0.80f, 0.14f, 0.12f));
        // 229 仙符 — ivory/gold talisman with cyan cloud
        fill(p, 229, rgb(0.90f, 0.85f, 0.68f));
        for (int y = 1; y < 15; y++) for (int x = 4; x < 12; x++) px(p, 229, x, y, (y % 5 == 0) ? rgb(0.83f, 0.68f, 0.38f) : rgb(0.96f, 0.92f, 0.78f));
        for (int k = 0; k < 7; k++) { px(p, 229, 6 + k, 8, rgb(0.26f, 0.62f, 0.72f)); px(p, 229, 9 - k, 7, rgb(0.36f, 0.74f, 0.80f)); }
        for (int y = 4; y <= 6; y++) for (int x = 7; x <= 9; x++) px(p, 229, x, y, rgb(0.92f, 0.74f, 0.26f));
        // 230 羽翼 — cyan-white feathered wings
        fill(p, 230, rgb(0.10f, 0.13f, 0.16f));
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 7; i++) {
            int bx = 7 + side * (2 + i), by = 11 - (i * 6) / 7;
            for (int k = 0; k < 5; k++) px(p, 230, bx + side * (k / 3), by - k, k == 4 ? rgb(0.58f, 0.86f, 0.96f) : (k % 2 == 0 ? rgb(0.90f, 0.97f, 1.0f) : rgb(0.74f, 0.90f, 0.96f)));
        }
        for (int y = 4; y <= 12; y++) px(p, 230, 7, y, rgb(0.95f, 0.82f, 0.42f));
        // 231 烟花火箭 — red/gold rocket with stick
        fill(p, 231, rgb(0.10f, 0.12f, 0.14f));
        for (int y = 3; y <= 11; y++) for (int x = 5; x <= 10; x++) px(p, 231, x, y, (x == 5 || x == 10) ? rgb(0.72f, 0.18f, 0.14f) : ((y + x) % 3 == 0 ? rgb(0.98f, 0.84f, 0.40f) : rgb(0.90f, 0.32f, 0.22f)));
        for (int x = 6; x <= 9; x++) px(p, 231, x, 2, rgb(0.98f, 0.86f, 0.42f));
        px(p, 231, 7, 1, rgb(1.0f, 0.96f, 0.70f)); px(p, 231, 8, 1, rgb(1.0f, 0.96f, 0.70f));
        for (int y = 12; y <= 15; y++) px(p, 231, 7, y, rgb(0.60f, 0.42f, 0.22f));
        // 232 水桶 — wooden pail with blue water
        fill(p, 232, rgb(0.09f, 0.10f, 0.11f));
        for (int y = 4; y <= 13; y++) for (int x = 3; x <= 12; x++) px(p, 232, x, y, y <= 6 ? rgb(0.22f, 0.56f, 0.90f) : ((x & 1) == 0 ? rgb(0.50f, 0.34f, 0.20f) : rgb(0.40f, 0.26f, 0.15f)));
        for (int x = 3; x <= 12; x++) { px(p, 232, x, 4, rgb(0.74f, 0.84f, 0.92f)); px(p, 232, x, 9, rgb(0.26f, 0.27f, 0.28f)); }
        for (int x = 4; x <= 11; x++) px(p, 232, x, 14, rgb(0.28f, 0.18f, 0.10f));
        // 233 岩浆桶 — pail glowing orange
        fill(p, 233, rgb(0.09f, 0.10f, 0.11f));
        for (int y = 4; y <= 13; y++) for (int x = 3; x <= 12; x++) px(p, 233, x, y, y <= 6 ? rgb(1.0f, 0.66f, 0.14f) : ((x & 1) == 0 ? rgb(0.46f, 0.28f, 0.16f) : rgb(0.34f, 0.20f, 0.12f)));
        for (int x = 3; x <= 12; x++) { px(p, 233, x, 4, rgb(1.0f, 0.92f, 0.48f)); px(p, 233, x, 9, rgb(0.32f, 0.20f, 0.14f)); }
        for (int x = 4; x <= 11; x++) px(p, 233, x, 14, rgb(0.24f, 0.14f, 0.08f));
        // 234 魂晶 — ghostly aqua crystal
        fill(p, 234, rgb(0.08f, 0.09f, 0.12f));
        for (int y = 2; y <= 13; y++) { int w = (int)((6.0f - Math.abs(y - 7.5f) * 0.55f)); for (int x = 8 - w; x <= 7 + w; x++) px(p, 234, x, y, (x - 8 + y) % 4 == 0 ? rgb(0.82f, 1.0f, 0.96f) : rgb(0.28f, 0.82f, 0.72f)); }
        px(p, 234, 6, 5, rgb(0.95f, 1.0f, 0.98f)); px(p, 234, 9, 9, rgb(0.70f, 0.98f, 0.90f));
        // 235 仙魄 — golden-white wisp
        fill(p, 235, rgb(0.08f, 0.09f, 0.12f));
        for (int y = 3; y <= 13; y++) for (int x = 4; x <= 11; x++) { float dx = x - 7.5f, dy = y - 7.5f, d = (float)Math.sqrt(dx*dx + dy*dy); if (d < 4.5f) px(p, 235, x, y, d < 2f ? rgb(1.0f, 0.97f, 0.78f) : (d < 3.4f ? rgb(1.0f, 0.84f, 0.38f) : rgb(0.80f, 0.62f, 0.24f))); }
        for (int i = 0; i < 4; i++) px(p, 235, 4 + i * 2, 13 - (i & 1), rgb(1.0f, 0.92f, 0.56f));
        // 236 阎罗令 — black-red jade token with flame seal
        fill(p, 236, rgb(0.07f, 0.05f, 0.06f));
        for (int y = 2; y <= 13; y++) for (int x = 4; x <= 11; x++) px(p, 236, x, y, (x == 4 || x == 11 || y == 2 || y == 13) ? rgb(0.78f, 0.58f, 0.22f) : rgb(0.24f, 0.05f, 0.07f));
        for (int y = 5; y <= 10; y++) for (int x = 6; x <= 9; x++) px(p, 236, x, y, (x + y) % 3 == 0 ? rgb(0.96f, 0.36f, 0.18f) : rgb(0.62f, 0.10f, 0.10f));
        // 237 玉帝法旨 — gold scroll with red seal
        fill(p, 237, rgb(0.08f, 0.09f, 0.11f));
        for (int y = 4; y <= 11; y++) for (int x = 2; x <= 13; x++) px(p, 237, x, y, (y == 4 || y == 11) ? rgb(0.76f, 0.56f, 0.22f) : rgb(0.96f, 0.86f, 0.50f));
        for (int y = 3; y <= 12; y++) { px(p, 237, 1, y, rgb(0.62f, 0.38f, 0.18f)); px(p, 237, 14, y, rgb(0.62f, 0.38f, 0.18f)); }
        for (int y = 6; y <= 9; y++) for (int x = 7; x <= 9; x++) px(p, 237, x, y, rgb(0.78f, 0.14f, 0.12f));
        // 238 九转金丹 — glowing golden pill on red aura
        fill(p, 238, rgb(0.10f, 0.08f, 0.08f));
        for (int y = 2; y <= 13; y++) for (int x = 2; x <= 13; x++) { float dx = x - 7.5f, dy = y - 7.5f, d = (float)Math.sqrt(dx*dx + dy*dy); if (d < 5.6f) px(p, 238, x, y, d < 3.6f ? (dx + dy < -1.5f ? rgb(1.0f, 0.98f, 0.82f) : rgb(0.98f, 0.78f, 0.24f)) : (d < 4.8f ? rgb(0.72f, 0.36f, 0.12f) : rgb(0.48f, 0.12f, 0.10f))); }
        // 239 混元珠 — swirling yin-yang pearl
        fill(p, 239, rgb(0.08f, 0.09f, 0.11f));
        for (int y = 2; y <= 13; y++) for (int x = 2; x <= 13; x++) { float dx = x - 7.5f, dy = y - 7.5f, d = (float)Math.sqrt(dx*dx + dy*dy); if (d < 5.8f) { boolean a = (dy < 0 && Math.hypot(dx + 2.2f, dy + 2.4f) > 2.2f) || Math.hypot(dx + 2.2f, dy + 2.4f) < 1.2f || (dy > 0 && Math.hypot(dx - 2.2f, dy - 2.4f) < 2.2f && Math.hypot(dx - 2.2f, dy - 2.4f) > 1.2f); px(p, 239, x, y, a ? rgb(0.10f, 0.11f, 0.14f) : rgb(0.94f, 0.92f, 0.82f)); } }
        // 240 诛仙剑 — radiant gold-white blade with cyan edge
        fill(p, 240, rgb(0.09f, 0.10f, 0.12f));
        for (int i = 0; i < 10; i++) { px(p, 240, 12 - i, 2 + i, rgb(0.98f, 0.97f, 0.88f)); px(p, 240, 13 - i, 2 + i, rgb(0.56f, 0.86f, 0.94f)); px(p, 240, 11 - i, 2 + i, rgb(0.88f, 0.72f, 0.32f)); }
        for (int i = 0; i < 4; i++) { px(p, 240, 3 + i, 12 - i, rgb(0.90f, 0.74f, 0.32f)); px(p, 240, 4 + i, 11 - i, rgb(0.50f, 0.34f, 0.14f)); }
        px(p, 240, 2, 13, rgb(0.92f, 0.24f, 0.18f)); px(p, 240, 3, 14, rgb(0.92f, 0.24f, 0.18f)); px(p, 240, 1, 12, rgb(0.74f, 0.18f, 0.14f));
        // 241 阎罗剑 — crimson-black blade with ember edge
        fill(p, 241, rgb(0.09f, 0.08f, 0.09f));
        for (int i = 0; i < 10; i++) { px(p, 241, 12 - i, 2 + i, rgb(0.80f, 0.20f, 0.16f)); px(p, 241, 13 - i, 2 + i, rgb(1.0f, 0.56f, 0.20f)); px(p, 241, 11 - i, 2 + i, rgb(0.22f, 0.08f, 0.10f)); }
        for (int i = 0; i < 4; i++) { px(p, 241, 3 + i, 12 - i, rgb(0.40f, 0.28f, 0.16f)); px(p, 241, 4 + i, 11 - i, rgb(0.24f, 0.16f, 0.10f)); }
        px(p, 241, 2, 13, rgb(0.90f, 0.76f, 0.34f)); px(p, 241, 3, 14, rgb(0.90f, 0.76f, 0.34f));
        // 242 生鱼 — silver-blue fish with tail fin and eye
        fill(p, 242, rgb(0.08f, 0.11f, 0.14f));
        for (int x = 2; x <= 10; x++) {
            int yc = 8 + (x == 5 ? -1 : 0);
            for (int dy = -2; dy <= 2; dy++) {
                if (Math.abs(dy) == 2 && (x < 4 || x > 8)) continue;
                float rgb0 = dy >= 1 ? 0.88f : (dy == 0 ? 0.54f : (dy == -1 ? 0.40f : 0.26f));
                float g = dy >= 1 ? 0.94f : (dy == 0 ? 0.74f : (dy == -1 ? 0.58f : 0.38f));
                float b = dy >= 1 ? 0.95f : (dy == 0 ? 0.86f : (dy == -1 ? 0.72f : 0.52f));
                px(p, 242, x, yc + dy, rgb(rgb0, g, b));
            }
        }
        for (int i = 0; i < 4; i++) {
            px(p, 242, 11 + i, 8, rgb(0.34f, 0.52f, 0.66f));
            px(p, 242, 11 + i, 6 + (i < 2 ? 0 : 0), rgb(0.56f, 0.76f, 0.86f));
            px(p, 242, 11 + i, 10 - (i < 2 ? 0 : 0), rgb(0.44f, 0.62f, 0.76f));
        }
        px(p, 242, 3, 8, rgb(0.96f, 0.98f, 0.96f)); px(p, 242, 4, 8, rgb(0.06f, 0.08f, 0.10f));
        px(p, 242, 7, 11, rgb(0.34f, 0.50f, 0.62f)); px(p, 242, 7, 5, rgb(0.30f, 0.46f, 0.58f));
        // 243 烤鱼 — golden roasted fish on ember plate
        fill(p, 243, rgb(0.13f, 0.09f, 0.07f));
        for (int x = 2; x <= 10; x++) {
            for (int dy = -2; dy <= 2; dy++) {
                if (Math.abs(dy) == 2 && (x < 4 || x > 8)) continue;
                px(p, 243, x, 8 + dy, dy >= 1 ? rgb(0.96f, 0.78f, 0.44f) : (dy == 0 ? rgb(0.82f, 0.52f, 0.22f) : (dy == -1 ? rgb(0.68f, 0.38f, 0.16f) : rgb(0.46f, 0.22f, 0.10f))));
            }
        }
        for (int i = 0; i < 4; i++) {
            px(p, 243, 11 + i, 8, rgb(0.70f, 0.36f, 0.14f));
            px(p, 243, 11 + i, 6, rgb(0.92f, 0.68f, 0.34f));
            px(p, 243, 11 + i, 10, rgb(0.80f, 0.48f, 0.20f));
        }
        px(p, 243, 4, 8, rgb(0.98f, 0.92f, 0.72f)); px(p, 243, 5, 8, rgb(0.16f, 0.08f, 0.06f));
        for (int x = 3; x <= 9; x++) px(p, 243, x, 5 + (x % 2), rgb(0.36f, 0.18f, 0.08f));
        px(p, 243, 6, 12, rgb(0.94f, 0.88f, 0.72f)); px(p, 243, 8, 13, rgb(0.86f, 0.76f, 0.56f));
    }

    /** 1.9.0 texture realism pass: per-pixel grain, top-left key light and bottom-right shade for every opaque tile. */
    private static void realismPass(Pixmap p) {
        for (int t = 0; t < 199; t++) {
            if (t == 30 || t == 31) continue;
            int ox = (t % Blocks.ATLAS_COLS) * T, oy = (t / Blocks.ATLAS_COLS) * T;
            for (int y = 0; y < T; y++) {
                for (int x = 0; x < T; x++) {
                    int rgba = p.getPixel(ox + x, oy + y);
                    int a = rgba & 0xff;
                    if (a < 128) continue;
                    int r = (rgba >>> 24) & 0xff, g = (rgba >>> 16) & 0xff, b = (rgba >>> 8) & 0xff;
                    float grain = tileHash(x * 7 + t * 131, y * 5 + t * 17) * 0.085f - 0.042f;
                    float k = 1f + grain;
                    if (y == 0) k += 0.03f; else if (y == T - 1) k -= 0.04f;
                    if (x == 0) k += 0.015f; else if (x == T - 1) k -= 0.022f;
                    r = Math.min(255, Math.round(r * k));
                    g = Math.min(255, Math.round(g * k));
                    b = Math.min(255, Math.round(b * k));
                    p.drawPixel(ox + x, oy + y, (r << 24) | (g << 16) | (b << 8) | a);
                }
            }
        }
    }

    private static float tileHash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }

    public static Texture createAtlasTexture() {
        Pixmap p = buildAtlasPixmap();
        Texture tex = new Texture(p);
        tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
        return tex;
    }

    /** Builds the procedural base atlas pixmap (caller owns/disposes it). Used by resource-pack overlays. */
    public static Pixmap buildAtlasPixmap() {
        Pixmap p = new Pixmap(SIZE_W, SIZE_H, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        p.setColor(0xf2ecddff); p.fill();

        final int PAPER = rgb(0.93f, 0.90f, 0.84f);
        final int INK = rgb(0.11f, 0.13f, 0.13f);
        final int CHAR = rgb(0.22f, 0.25f, 0.25f);
        final int GRAY = rgb(0.55f, 0.59f, 0.58f);
        final int PALE = rgb(0.74f, 0.77f, 0.74f);
        final int CELADON = rgb(0.49f, 0.60f, 0.54f);
        final int CELADON_L = rgb(0.63f, 0.73f, 0.66f);
        final int CELADON_D = rgb(0.35f, 0.47f, 0.41f);
        final int PINE = rgb(0.10f, 0.30f, 0.13f);
        final int PINE_M = rgb(0.17f, 0.40f, 0.18f);
        final int PINE_L = rgb(0.28f, 0.54f, 0.26f);
        final int VERM = rgb(0.72f, 0.24f, 0.17f);
        final int VERM_D = rgb(0.47f, 0.14f, 0.11f);
        final int GOLD = rgb(0.80f, 0.63f, 0.36f);
        final int SNOW = rgb(0.93f, 0.94f, 0.92f);
        final int WATER_D = rgb(0.06f, 0.24f, 0.48f);
        final int WATER_M = rgb(0.10f, 0.34f, 0.62f);
        final int WATER_L = rgb(0.26f, 0.52f, 0.80f);

        // 0 grass top
        noiseFill(p, 0, rgb(0.29f, 0.56f, 0.21f), rgb(0.40f, 0.67f, 0.28f), 0.30f, 11);
        for (int i = 0; i < 16; i++) {
            int x = (int)(rnd(i, 3, 1) * 14), y = (int)(rnd(i, 7, 2) * 16);
            px(p, 0, x, y, rnd(i, 9, 5) > 0.45f ? rgb(0.20f, 0.42f, 0.14f) : rgb(0.55f, 0.76f, 0.34f));
            if (rnd(i, 1, 3) > 0.5f) px(p, 0, x + 1, y, rgb(0.20f, 0.42f, 0.14f));
        }
        // 1 grass side
        noiseFill(p, 1, rgb(0.45f, 0.32f, 0.20f), rgb(0.55f, 0.40f, 0.26f), 0.35f, 21);
        for (int x = 0; x < 16; x++) {
            int drop = 3 + (rnd(x, 5, 23) > 0.55f ? 1 : 0) + (rnd(x, 8, 29) > 0.8f ? 1 : 0);
            for (int y = 0; y < drop; y++) px(p, 1, x, y, y == 0 ? rgb(0.20f, 0.42f, 0.14f) : (rnd(x, y, 31) > 0.5f ? rgb(0.29f, 0.56f, 0.21f) : rgb(0.42f, 0.68f, 0.30f)));
        }
        // 2 dirt
        noiseFill(p, 2, rgb(0.46f, 0.32f, 0.21f), rgb(0.58f, 0.42f, 0.27f), 0.32f, 41);
        for (int i = 0; i < 12; i++) px(p, 2, (int)(rnd(i, 1, 43) * 16), (int)(rnd(i, 2, 47) * 16), rnd(i, 3, 49) > 0.5f ? rgb(0.25f, 0.17f, 0.10f) : rgb(0.68f, 0.52f, 0.35f));
        // 3 stone
        noiseFill(p, 3, rgb(0.48f, 0.49f, 0.51f), rgb(0.57f, 0.58f, 0.60f), 0.30f, 51);
        for (int i = 0; i < 7; i++) {
            int y = (int)(rnd(i, 4, 53) * 16), x0 = (int)(rnd(i, 5, 57) * 12), len = 2 + (int)(rnd(i, 6, 59) * 4);
            for (int k = 0; k < len; k++) px(p, 3, x0 + k, y, i % 2 == 0 ? rgb(0.39f, 0.40f, 0.42f) : rgb(0.67f, 0.68f, 0.70f));
        }
        for (int i = 0; i < 4; i++) {
            int x = 2 + i * 4 + (int)(rnd(i, 2, 61) * 2), y0 = 2 + (int)(rnd(i, 3, 63) * 7);
            px(p, 3, x, y0, rgb(0.22f, 0.23f, 0.25f)); px(p, 3, x + 1, y0 + 1, rgb(0.39f, 0.40f, 0.42f)); px(p, 3, x + 1, y0 + 2, rgb(0.39f, 0.40f, 0.42f));
        }
        // 4 stone dark
        noiseFill(p, 4, rgb(0.26f, 0.27f, 0.29f), rgb(0.33f, 0.34f, 0.36f), 0.35f, 71);
        for (int i = 0; i < 8; i++) {
            int x = (int)(rnd(i, 5, 73) * 16), y0 = (int)(rnd(i, 6, 79) * 10), len = 2 + (int)(rnd(i, 7, 83) * 4);
            for (int k = 0; k < len; k++) px(p, 4, x + (k % 2 == 0 ? 0 : 1), y0 + k, i % 3 == 0 ? rgb(0.44f, 0.45f, 0.48f) : rgb(0.17f, 0.18f, 0.20f));
        }
        // 5 log side
        noiseFill(p, 5, rgb(0.30f, 0.26f, 0.22f), rgb(0.36f, 0.30f, 0.25f), 0.32f, 91);
        for (int x = 0; x < 16; x++) {
            if (rnd(x, 1, 93) > 0.55f) {
                int y0 = (int)(rnd(x, 2, 95) * 16), len = 3 + (int)(rnd(x, 3, 97) * 8);
                for (int y = y0; y < y0 + len; y++) px(p, 5, x, y % 16, rnd(x, y, 99) > 0.4f ? rgb(0.18f, 0.15f, 0.13f) : rgb(0.43f, 0.36f, 0.28f));
            }
        }
        // 6 log top
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float d = Math.max(Math.abs(x - 7.5f), Math.abs(y - 7.5f)) / 8f + rnd(x, y, 101) * 0.08f;
            int c;
            if (d > 0.86f) c = rgb(0.22f, 0.18f, 0.15f);
            else if (d > 0.66f) c = rgb(0.53f, 0.45f, 0.34f);
            else if (d > 0.48f) c = rgb(0.38f, 0.32f, 0.25f);
            else if (d > 0.28f) c = rgb(0.62f, 0.53f, 0.40f);
            else c = rgb(0.47f, 0.39f, 0.29f);
            px(p, 6, x, y, c);
        }
        // 7 pine leaves
        noiseFill(p, 7, PINE_M, PINE, 0.45f, 111);
        for (int i = 0; i < 26; i++) {
            int x = (int)(rnd(i, 1, 113) * 15), y = (int)(rnd(i, 2, 115) * 15);
            float r = rnd(i, 3, 117);
            px(p, 7, x, y, r > 0.62f ? PINE_L : (r > 0.28f ? PINE : rgb(0.12f, 0.20f, 0.18f)));
            if (r > 0.4f) px(p, 7, x + 1, y + 1, PINE_M);
        }
        // 8 bamboo side
        noiseFill(p, 8, rgb(0.44f, 0.62f, 0.27f), rgb(0.54f, 0.71f, 0.34f), 0.30f, 121);
        for (int x = 0; x < 16; x += 4) for (int y = 0; y < 16; y++) px(p, 8, x, y, mul(rgb(0.56f, 0.65f, 0.43f), 1.08f));
        for (int x = 1; x < 16; x += 4) for (int y = 0; y < 16; y++) px(p, 8, x + 1, y, rgb(0.38f, 0.47f, 0.31f));
        for (int x = 0; x < 16; x++) { px(p, 8, x, 5, rgb(0.30f, 0.39f, 0.25f)); px(p, 8, x, 13, rgb(0.30f, 0.39f, 0.25f)); px(p, 8, x, 4, rgb(0.68f, 0.75f, 0.53f)); px(p, 8, x, 12, rgb(0.68f, 0.75f, 0.53f)); }
        // 9 bamboo top
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float d = (float) Math.sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)) / 8f + rnd(x, y, 123) * 0.04f;
            int c = d > 0.9f ? rgb(0.28f, 0.36f, 0.23f) : d > 0.65f ? rgb(0.47f, 0.56f, 0.38f) : d > 0.42f ? rgb(0.66f, 0.73f, 0.52f) : rgb(0.81f, 0.84f, 0.66f);
            px(p, 9, x, y, c);
        }
        // 10 water
        noiseFill(p, 10, WATER_M, WATER_D, 0.35f, 131);
        for (int i = 0; i < 10; i++) {
            int y = 1 + (int)(rnd(i, 1, 133) * 14), x0 = (int)(rnd(i, 2, 135) * 12), len = 2 + (int)(rnd(i, 3, 137) * 4);
            for (int k = 0; k < len; k++) px(p, 10, x0 + k, y + (k == len / 2 && len > 2 ? -1 : 0), i % 3 == 0 ? WATER_L : (i % 3 == 1 ? rgb(0.18f, 0.44f, 0.72f) : WATER_L));
        }
        // 11 sand
        noiseFill(p, 11, rgb(0.84f, 0.77f, 0.55f), rgb(0.92f, 0.85f, 0.64f), 0.35f, 141);
        for (int i = 0; i < 14; i++) px(p, 11, (int)(rnd(i, 2, 143) * 16), (int)(rnd(i, 4, 145) * 16), rnd(i, 5, 147) > 0.5f ? rgb(0.72f, 0.65f, 0.46f) : rgb(0.96f, 0.91f, 0.74f));
        // 12 snow
        noiseFill(p, 12, SNOW, rgb(0.97f, 0.97f, 0.95f), 0.35f, 151);
        for (int i = 0; i < 10; i++) {
            int x = (int)(rnd(i, 1, 153) * 14), y = (int)(rnd(i, 2, 155) * 15), len = 2 + (int)(rnd(i, 3, 157) * 3);
            for (int k = 0; k < len; k++) px(p, 12, x + k, y, k == 1 ? rgb(0.79f, 0.84f, 0.85f) : rgb(0.85f, 0.89f, 0.89f));
        }
        // 13 lantern
        fill(p, 13, rgb(0.99f, 0.87f, 0.58f));
        for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) {
            int c = ((x == 7 || x == 8) || (y == 7 || y == 8)) ? rgb(0.72f, 0.31f, 0.20f) : mul(rgb(0.99f, 0.88f, 0.60f), 0.93f + 0.08f * rnd(x, y, 161));
            px(p, 13, x, y, c);
        }
        for (int i = 0; i < 16; i++) {
            px(p, 13, i, 0, CHAR); px(p, 13, i, 1, VERM_D); px(p, 13, i, 15, CHAR); px(p, 13, i, 14, VERM_D);
            px(p, 13, 0, i, VERM_D); px(p, 13, 1, i, CHAR); px(p, 13, 15, i, VERM_D); px(p, 13, 14, i, CHAR);
        }
        // 15 planks
        noiseFill(p, 14, rgb(0.62f, 0.46f, 0.28f), rgb(0.70f, 0.53f, 0.33f), 0.3f, 171);
        for (int y : new int[]{0, 5, 10, 15}) for (int x = 0; x < 16; x++) px(p, 14, x, y, rgb(0.33f, 0.27f, 0.21f));
        for (int i = 0; i < 12; i++) {
            int x = (int)(rnd(i, 2, 173) * 12), y = (int)(rnd(i, 3, 175) * 13);
            for (int k = 0; k < 3; k++) if (y % 5 != 0) px(p, 14, x + k, y, i % 2 == 0 ? rgb(0.52f, 0.44f, 0.34f) : rgb(0.78f, 0.69f, 0.54f));
        }
        // 15 stone bricks
        noiseFill(p, 15, rgb(0.50f, 0.51f, 0.53f), rgb(0.59f, 0.60f, 0.62f), 0.3f, 181);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            boolean mortar = (y % 4 == 0) || ((y / 4) % 2 == 0 ? x == 0 || x == 8 : x == 4 || x == 12);
            if (mortar) px(p, 15, x, y, rgb(0.24f, 0.25f, 0.27f));
            else if ((y % 4 == 1) && ((y / 4) % 2 == 0 ? (x == 1 || x == 9) : (x == 5 || x == 13))) px(p, 15, x, y, rgb(0.68f, 0.69f, 0.71f));
        }
        // 16 plum log
        noiseFill(p, 16, rgb(0.23f, 0.21f, 0.21f), rgb(0.29f, 0.25f, 0.24f), 0.3f, 191);
        for (int x = 0; x < 16; x++) if (x % 3 == 0) for (int y = 0; y < 16; y++) if (rnd(x, y, 193) > 0.35f) px(p, 16, x, y, rgb(0.14f, 0.13f, 0.14f));
        for (int i = 0; i < 6; i++) px(p, 16, (int)(rnd(i, 1, 195) * 14) + 1, (int)(rnd(i, 2, 197) * 14) + 1, i % 2 == 0 ? VERM : rgb(0.85f, 0.52f, 0.44f));
        // 17 plum blossom
        noiseFill(p, 17, rgb(0.22f, 0.28f, 0.26f), rgb(0.28f, 0.35f, 0.32f), 0.35f, 201);
        for (int i = 0; i < 9; i++) {
            int cx = 2 + (int)(rnd(i, 1, 203) * 11), cy = 2 + (int)(rnd(i, 2, 205) * 11);
            int c = i % 3 == 0 ? rgb(0.92f, 0.68f, 0.60f) : (i % 3 == 1 ? rgb(0.80f, 0.31f, 0.22f) : rgb(0.93f, 0.82f, 0.74f));
            px(p, 17, cx, cy, rgb(0.65f, 0.24f, 0.18f));
            px(p, 17, cx + 1, cy, c); px(p, 17, cx - 1, cy, mul(c, 0.9f)); px(p, 17, cx, cy + 1, c); px(p, 17, cx, cy - 1, mul(c, 0.95f));
        }
        // 18 moss stone
        noiseFill(p, 18, rgb(0.55f, 0.60f, 0.56f), rgb(0.63f, 0.67f, 0.62f), 0.3f, 211);
        for (int i = 0; i < 5; i++) {
            int x0 = (int)(rnd(i, 1, 213) * 12), y0 = (int)(rnd(i, 2, 215) * 13), w = 2 + (int)(rnd(i, 3, 217) * 3);
            for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < w; dx++) if (rnd(x0 + dx, y0 + dy, 219) > 0.25f)
                px(p, 18, x0 + dx, y0 + dy, rnd(dx, dy + i, 221) > 0.5f ? rgb(0.32f, 0.45f, 0.36f) : rgb(0.45f, 0.58f, 0.45f));
        }
        // 19 paper wall
        noiseFill(p, 19, rgb(0.90f, 0.87f, 0.80f), rgb(0.94f, 0.91f, 0.85f), 0.35f, 231);
        for (int i = 0; i < 6; i++) for (int k = 0; k < 4; k++) px(p, 19, (int)(rnd(i, 1, 233) * 12) + k, (int)(rnd(i, 2, 235) * 16), rgb(0.83f, 0.80f, 0.73f));
        for (int i = 0; i < 16; i++) { px(p, 19, i, 0, rgb(0.78f, 0.75f, 0.68f)); px(p, 19, 0, i, rgb(0.80f, 0.77f, 0.70f)); }
        // 20 roof tile
        noiseFill(p, 20, rgb(0.27f, 0.33f, 0.36f), rgb(0.33f, 0.40f, 0.43f), 0.3f, 241);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int col = x % 4;
            if (col == 0) px(p, 20, x, y, rgb(0.15f, 0.19f, 0.21f));
            else if (col == 1 && y % 8 >= 1 && y % 8 <= 5) px(p, 20, x, y, rgb(0.46f, 0.54f, 0.57f));
            if (y % 8 == 0) px(p, 20, x, y, mul(rgb(0.30f, 0.37f, 0.40f), 0.72f));
        }
        // 21 red pillar
        noiseFill(p, 21, rgb(0.60f, 0.20f, 0.15f), rgb(0.68f, 0.25f, 0.18f), 0.3f, 251);
        for (int y = 0; y < 16; y++) {
            px(p, 21, 0, y, rgb(0.36f, 0.11f, 0.09f)); px(p, 21, 1, y, rgb(0.48f, 0.15f, 0.12f));
            px(p, 21, 4, y, rgb(0.76f, 0.33f, 0.23f)); px(p, 21, 5, y, rgb(0.72f, 0.28f, 0.20f));
            px(p, 21, 14, y, rgb(0.48f, 0.15f, 0.12f)); px(p, 21, 15, y, rgb(0.34f, 0.10f, 0.08f));
        }
        // 22 ink jade
        noiseFill(p, 22, rgb(0.15f, 0.20f, 0.21f), rgb(0.19f, 0.25f, 0.26f), 0.35f, 261);
        for (int i = 0; i < 4; i++) {
            int x = (int)(rnd(i, 1, 263) * 10) + 2, y = (int)(rnd(i, 2, 265) * 8) + 4;
            for (int k = 0; k < 5; k++) px(p, 22, x + k, y - k + 2, i % 2 == 0 ? rgb(0.34f, 0.46f, 0.44f) : rgb(0.47f, 0.61f, 0.57f));
        }
        // 23 celadon
        noiseFill(p, 23, rgb(0.65f, 0.76f, 0.69f), rgb(0.72f, 0.82f, 0.76f), 0.3f, 271);
        for (int i = 0; i < 5; i++) {
            int x = (int)(rnd(i, 1, 273) * 12) + 1, y = (int)(rnd(i, 2, 275) * 12) + 2;
            px(p, 23, x, y, rgb(0.45f, 0.58f, 0.52f)); px(p, 23, x + 1, y + 1, rgb(0.52f, 0.64f, 0.57f)); px(p, 23, x + 2, y + 1, rgb(0.52f, 0.64f, 0.57f)); px(p, 23, x + 3, y, rgb(0.45f, 0.58f, 0.52f));
        }
        // 24 bamboo lantern (mod)
        fill(p, 24, rgb(0.99f, 0.84f, 0.52f));
        for (int i = 0; i < 16; i++) {
            px(p, 24, i, 0, rgb(0.22f, 0.30f, 0.22f)); px(p, 24, i, 1, rgb(0.42f, 0.55f, 0.36f)); px(p, 24, i, 15, rgb(0.22f, 0.30f, 0.22f));
            px(p, 24, 0, i, rgb(0.40f, 0.53f, 0.34f)); px(p, 24, 1, i, rgb(0.23f, 0.31f, 0.22f)); px(p, 24, 15, i, rgb(0.40f, 0.53f, 0.34f)); px(p, 24, 14, i, rgb(0.23f, 0.31f, 0.22f));
        }
        for (int y = 4; y < 13; y++) for (int x = 4; x < 13; x++) if (y == 8 || x == 8) px(p, 24, x, y, rgb(0.42f, 0.55f, 0.36f));
        // 25 bamboo plank (mod)
        noiseFill(p, 25, rgb(0.60f, 0.66f, 0.45f), rgb(0.67f, 0.72f, 0.50f), 0.3f, 251);
        for (int y : new int[]{0, 5, 10, 15}) for (int x = 0; x < 16; x++) px(p, 25, x, y, rgb(0.31f, 0.38f, 0.25f));
        for (int x = 3; x < 16; x += 7) for (int y = 0; y < 16; y++) if (y % 5 != 0) px(p, 25, x, y, rgb(0.45f, 0.53f, 0.33f));
        // 26 moon lantern (mod)
        fill(p, 26, rgb(0.90f, 0.95f, 0.93f));
        for (int i = 0; i < 16; i++) {
            px(p, 26, i, 0, rgb(0.18f, 0.25f, 0.29f)); px(p, 26, i, 15, rgb(0.18f, 0.25f, 0.29f));
            px(p, 26, 0, i, rgb(0.25f, 0.35f, 0.40f)); px(p, 26, 15, i, rgb(0.25f, 0.35f, 0.40f)); px(p, 26, 1, i, CHAR); px(p, 26, 14, i, CHAR);
        }
        for (int y = 3; y < 13; y++) for (int x = 3; x < 13; x++) {
            if (x == 7 || x == 8 || y == 7 || y == 8) px(p, 26, x, y, rgb(0.37f, 0.51f, 0.58f));
            else if ((x + y) % 5 == 0) px(p, 26, x, y, PAPER);
        }
        // 27 jade brick (mod)
        noiseFill(p, 27, rgb(0.57f, 0.72f, 0.64f), rgb(0.65f, 0.79f, 0.71f), 0.3f, 271);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            boolean mortar = (y % 4 == 0) || ((y / 4) % 2 == 0 ? x == 0 || x == 8 : x == 4 || x == 12);
            if (mortar) px(p, 27, x, y, rgb(0.79f, 0.88f, 0.82f));
            else if (x == 3 && y == 2) px(p, 27, x, y, rgb(0.38f, 0.54f, 0.47f));
        }
        // 28 pine lantern (mod)
        fill(p, 28, rgb(0.99f, 0.81f, 0.47f));
        for (int i = 0; i < 16; i++) {
            px(p, 28, i, 0, rgb(0.17f, 0.23f, 0.20f)); px(p, 28, i, 1, rgb(0.26f, 0.37f, 0.32f)); px(p, 28, i, 15, rgb(0.17f, 0.23f, 0.20f));
            px(p, 28, 0, i, rgb(0.26f, 0.37f, 0.32f)); px(p, 28, 1, i, rgb(0.17f, 0.23f, 0.20f)); px(p, 28, 15, i, rgb(0.26f, 0.37f, 0.32f)); px(p, 28, 14, i, rgb(0.17f, 0.23f, 0.20f));
        }
        for (int y = 3; y < 13; y++) for (int x = 3; x < 13; x++) if (x == 7 || y == 7) px(p, 28, x, y, rgb(0.26f, 0.37f, 0.32f));
        // 29 cloud plank (mod)
        noiseFill(p, 29, rgb(0.76f, 0.75f, 0.70f), rgb(0.83f, 0.82f, 0.77f), 0.3f, 291);
        for (int y : new int[]{0, 5, 10, 15}) for (int x = 0; x < 16; x++) px(p, 29, x, y, rgb(0.40f, 0.45f, 0.47f));
        for (int i = 0; i < 8; i++) { int x = (int)(rnd(i, 1, 293) * 12), y = 2 + (int)(rnd(i, 2, 295) * 3) * 5; for (int k = 0; k < 3; k++) px(p, 29, x + k, y, rgb(0.56f, 0.62f, 0.64f)); }
        // 30 ink splat particle (transparent background)
        fill(p, 30, 0x00000000);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float dx = x - 7.5f, dy = y - 7.5f, d = (float) Math.sqrt(dx * dx + dy * dy);
            float wobble = 1.6f * (float) Math.sin(Math.atan2(dy, dx) * 5f + 1.3f);
            if (d < 4.2f + wobble) px(p, 30, x, y, d < 2.2f ? rgb(0.08f, 0.10f, 0.11f) : rgb(0.18f, 0.21f, 0.22f));
        }
        // 31 petal particle
        fill(p, 31, 0x00000000);
        for (int y = 6; y < 10; y++) for (int x = 6; x < 10; x++) {
            if ((x == 6 || x == 9) && (y == 6 || y == 9)) continue;
            px(p, 31, x, y, (x == 7 && y == 7) ? rgb(0.96f, 0.86f, 0.76f) : rgb(0.82f, 0.34f, 0.25f));
        }
        // remaining tiles: paneled rice paper swatches
        for (int t = 32; t < 256; t++) fill(p, t, t % 2 == 0 ? PAPER : rgb(0.86f, 0.83f, 0.77f));
        // 1.2.0 real-world electronics, tools & plants (tiles 40..49) — must be painted AFTER the swatch fill
        paintExtraTiles(p);
        // 1.3.0 tools, armour, ores, materials and circuit blocks (tiles 64..100)
        paintNewTiles(p);
        paintV2Tiles(p);
        // 1.7.0 farmland, crops, furnace, electric motor, ancient materials, saddle, produce & gold/diamond armour (tiles 160..198)
        paint17Tiles(p);
        // 1.9.0 bedrock, peach/willow/cherry trees & bed (tiles 199..207) + global realism pass
        paint19Tiles(p);
        paintRealmTiles(p);
        realismPass(p);

        String dump = System.getProperty("inkrealm.dumpAtlas");
        if (dump != null) {
            try { com.badlogic.gdx.graphics.PixmapIO.writePNG(com.badlogic.gdx.Gdx.files.absolute(dump), p); } catch (Throwable ignored) {}
        }
        return p;
    }
}
