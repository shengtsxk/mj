package inkrealm.gfx;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import inkrealm.world.BlockDef;
import inkrealm.world.Blocks;
import inkrealm.world.World;
import java.util.ArrayList;
import java.util.Random;

/** Billboard particles for breaking ink blocks and drifting plum petals. */
public class Particles {
    private static final int MAX = 260;
    /** Spawn density multiplier driven by GameSettings.particleDensity (0 = none). */
    public float density = 1f;
    private int scaled(int n) { return density <= 0f ? 0 : Math.max(1, Math.round(n * density)); }
    private static final int FLOATS_PER_VERTEX = 9;
    private static final int FLOATS_PER_QUAD = 6 * FLOATS_PER_VERTEX;
    private static final class P {
        float x, y, z, vx, vy, vz, life, maxLife, size, gravity, drag, rot, vr;
        int tile;
        float r, g, b, a;
        boolean glow;
    }
    private final ArrayList<P> list = new ArrayList<P>();
    private final Random rnd = new Random(20261222L);
    private final float[] buf = new float[MAX * FLOATS_PER_QUAD];
    private final Mesh mesh;
    private final VertexAttributes attrs;
    private static final int[] QUAD_VERT = {0, 1, 2, 2, 3, 0};
    private static final float[] SIGN = {-1f, 1f, 1f, -1f};
    private final com.badlogic.gdx.math.Vector3 rightTmp = new com.badlogic.gdx.math.Vector3();

    public Particles() {
        attrs = new VertexAttributes(
                new VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
                new VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, "a_texCoord0"),
                new VertexAttribute(VertexAttributes.Usage.ColorUnpacked, 4, "a_color"));
        mesh = new Mesh(false, MAX * 6, 0, attrs);
    }

    public void clear() { list.clear(); }

    public void spawnBlockBreak(World world, int bx, int by, int bz, int blockId, int count) {
        BlockDef def = Blocks.def(blockId);
        if (def == null) return;
        int total = scaled(count);
        for (int i = 0; i < total && list.size() < MAX; i++) {
            P p = new P();
            p.x = bx + 0.15f + rnd.nextFloat() * 0.7f;
            p.y = by + 0.15f + rnd.nextFloat() * 0.7f;
            p.z = bz + 0.15f + rnd.nextFloat() * 0.7f;
            p.vx = (rnd.nextFloat() - 0.5f) * 5.2f;
            p.vy = 1.4f + rnd.nextFloat() * 4.2f;
            p.vz = (rnd.nextFloat() - 0.5f) * 5.2f;
            p.life = 0.45f + rnd.nextFloat() * 0.55f;
            p.maxLife = p.life;
            p.size = 0.06f + rnd.nextFloat() * 0.075f;
            p.gravity = -14f;
            p.drag = 0.985f;
            p.tile = rnd.nextFloat() < 0.22f ? Blocks.TILE_INK_SPLAT : (rnd.nextBoolean() ? def.sideTile : def.topTile);
            p.r = 0.88f + rnd.nextFloat() * 0.12f; p.g = p.r; p.b = p.r; p.a = 1f;
            p.glow = def.luminance > 0.5f;
            list.add(p);
        }
    }


    /** 1.9.1: live ember/flame sparks rising from a real 3D torch or campfire. */
    public void spawnTorchFlame(float x, float y, float z) {
        if (density <= 0f || list.size() >= MAX) return;
        P p = new P();
        p.x = x + (rnd.nextFloat() - 0.5f) * 0.16f;
        p.y = y;
        p.z = z + (rnd.nextFloat() - 0.5f) * 0.16f;
        p.vx = (rnd.nextFloat() - 0.5f) * 0.28f;
        p.vy = 0.55f + rnd.nextFloat() * 0.65f;
        p.vz = (rnd.nextFloat() - 0.5f) * 0.28f;
        p.life = 0.32f + rnd.nextFloat() * 0.42f;
        p.maxLife = p.life;
        p.size = 0.075f + rnd.nextFloat() * 0.065f;
        p.gravity = 0.25f;
        p.drag = 0.94f;
        p.tile = Blocks.def(Blocks.TORCH) == null ? Blocks.TILE_INK_SPLAT : Blocks.def(Blocks.TORCH).topTile;
        p.r = 1.0f; p.g = 0.62f + rnd.nextFloat() * 0.25f; p.b = 0.20f + rnd.nextFloat() * 0.18f; p.a = 0.92f;
        p.rot = rnd.nextFloat() * 6.28f; p.vr = (rnd.nextFloat() - 0.5f) * 2f;
        p.glow = true;
        list.add(p);
    }

    public void spawnPetal(float x, float y, float z, boolean red) {
        if (density <= 0f || list.size() >= MAX) return;
        P p = new P();
        p.x = x; p.y = y; p.z = z;
        p.vx = (rnd.nextFloat() - 0.5f) * 0.5f + 0.25f;
        p.vy = -0.25f - rnd.nextFloat() * 0.3f;
        p.vz = (rnd.nextFloat() - 0.5f) * 0.5f;
        p.life = 3.2f + rnd.nextFloat() * 2.4f;
        p.maxLife = p.life;
        p.size = 0.075f + rnd.nextFloat() * 0.045f;
        p.gravity = -0.35f;
        p.drag = 0.992f;
        p.tile = Blocks.TILE_PETAL;
        p.r = red ? 1.0f : 0.88f; p.g = red ? 0.98f : 0.94f; p.b = red ? 0.95f : 0.85f; p.a = 0.95f;
        p.rot = rnd.nextFloat() * 6.28f; p.vr = (rnd.nextFloat() - 0.5f) * 2.2f;
        list.add(p);
    }

    public void spawnPlacePuff(float x, float y, float z, int blockId) {
        BlockDef def = Blocks.def(blockId);
        if (def == null) return;
        int total = scaled(6);
        for (int i = 0; i < total && list.size() < MAX; i++) {
            P p = new P();
            float ang = rnd.nextFloat() * 6.283f;
            p.x = x + 0.5f + (float) Math.cos(ang) * 0.45f;
            p.y = y + 0.08f + rnd.nextFloat() * 0.2f;
            p.z = z + 0.5f + (float) Math.sin(ang) * 0.45f;
            p.vx = (float) Math.cos(ang) * 1.4f; p.vy = 0.6f + rnd.nextFloat() * 0.8f; p.vz = (float) Math.sin(ang) * 1.4f;
            p.life = 0.35f + rnd.nextFloat() * 0.25f; p.maxLife = p.life; p.size = 0.055f + rnd.nextFloat() * 0.03f;
            p.gravity = -2.5f; p.drag = 0.93f; p.tile = Blocks.TILE_INK_SPLAT;
            p.r = p.g = p.b = 0.9f; p.a = 0.85f;
            list.add(p);
        }
    }

    /** 1.6.0: ink-brush slash trail left along a weapon's swing arc in front of the player. */
    public void spawnInkSlash(float x, float y, float z, float dx, float dz, float power) {
        if (density <= 0f) return;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len < 0.001f) { dx = 0f; dz = -1f; len = 1f; }
        dx /= len; dz /= len;
        float px = -dz, pz = dx;
        int total = Math.min(26, Math.max(8, scaled(Math.round(18 * power))));
        for (int i = 0; i < total && list.size() < MAX; i++) {
            float t = total <= 1 ? 0.5f : i / (float) (total - 1);
            float ang = (t - 0.5f) * 2.25f;
            float dist = 1.45f + 0.85f * (float) Math.sin(t * Math.PI);
            float fx = dx * (float) Math.cos(ang) + px * (float) Math.sin(ang);
            float fz = dz * (float) Math.cos(ang) + pz * (float) Math.sin(ang);
            P p = new P();
            p.x = x + fx * dist + (rnd.nextFloat() - 0.5f) * 0.12f;
            p.y = y + 0.95f + (t - 0.5f) * 0.95f + (rnd.nextFloat() - 0.5f) * 0.15f;
            p.z = z + fz * dist + (rnd.nextFloat() - 0.5f) * 0.12f;
            float tang = (t < 0.5f ? -1f : 1f) * (1.8f + rnd.nextFloat() * 2.2f);
            p.vx = px * tang * (-fz) + fx * 0.8f;
            p.vy = 0.35f + rnd.nextFloat() * 0.7f;
            p.vz = pz * tang * (fx) + fz * 0.8f;
            p.life = 0.32f + rnd.nextFloat() * 0.28f;
            p.maxLife = p.life;
            p.size = 0.085f + rnd.nextFloat() * 0.13f;
            p.gravity = -1.6f;
            p.drag = 0.90f;
            p.tile = Blocks.TILE_INK_SPLAT;
            p.rot = rnd.nextFloat() * 6.28f;
            p.vr = (rnd.nextFloat() - 0.5f) * 5f;
            boolean pale = rnd.nextFloat() < 0.16f;
            p.r = pale ? 0.86f : 0.055f + rnd.nextFloat() * 0.05f;
            p.g = pale ? 0.85f : p.r + 0.008f;
            p.b = pale ? 0.80f : p.r + 0.015f;
            p.a = pale ? 0.65f : 0.92f;
            list.add(p);
        }
    }

    public void update(float dt, World world) {
        // 1.9.6: index-based backward sweep with swap-remove — no Iterator allocation every frame on Android.
        for (int i = list.size() - 1; i >= 0; i--) {
            P p = list.get(i);
            p.life -= dt;
            if (p.life <= 0f) {
                int last = list.size() - 1;
                if (i != last) list.set(i, list.get(last));
                list.remove(last);
                continue;
            }
            p.vy += p.gravity * dt;
            p.vx *= p.drag; p.vz *= p.drag; if (p.tile == Blocks.TILE_PETAL) p.vy *= 0.985f;
            float nx = p.x + p.vx * dt, ny = p.y + p.vy * dt, nz = p.z + p.vz * dt;
            if (p.gravity < -2f && world != null && Blocks.isSolid(world.getBlock((int) Math.floor(nx), (int) Math.floor(ny), (int) Math.floor(nz)))) {
                p.vy = -p.vy * 0.25f; p.vx *= 0.6f; p.vz *= 0.6f;
            } else {
                p.x = nx; p.y = ny; p.z = nz;
            }
            p.rot += p.vr * dt;
        }
    }

    public void render(ShaderProgram shader, PerspectiveCamera cam, Texture atlas, float time) {
        if (list.isEmpty()) return;
        int n = 0;
        // 1.9.2 Android GC fix: no Vector3.cpy() / temporary float[] per particle (old path allocated ~8 arrays*260 every frame)
        float dx = cam.direction.x, dy = cam.direction.y, dz = cam.direction.z;
        float upx = cam.up.x, upy = cam.up.y, upz = cam.up.z;
        rightTmp.set(dy * upz - dz * upy, dz * upx - dx * upz, dx * upy - dy * upx);
        if (rightTmp.len2() > 1e-8f) rightTmp.nor();
        float rx = rightTmp.x * 1f, ry = rightTmp.y * 1f, rz = rightTmp.z * 1f;
        float ux = cam.up.x, uy = cam.up.y, uz = cam.up.z;
        final float tileU = 1f / Blocks.ATLAS_COLS, tileV = 1f / Blocks.ATLAS_ROWS;
        for (int pi = 0; pi < list.size(); pi++) {
            P p = list.get(pi);
            float fade = Math.min(1f, p.life / Math.min(0.35f, p.maxLife * 0.5f));
            float half = p.size * (p.tile == Blocks.TILE_PETAL ? 1f : (0.7f + 0.3f * (p.life / p.maxLife)));
            float cosR = (float) Math.cos(p.rot), sinR = (float) Math.sin(p.rot);
            int col = p.tile % Blocks.ATLAS_COLS, row = (p.tile / Blocks.ATLAS_COLS) % Blocks.ATLAS_ROWS;
            float u0 = col * tileU, u1 = (col + 1) * tileU, vt = row * tileV, vb = (row + 1) * tileV;
            float br = p.glow ? 1.5f : 1.0f;
            float cr = p.r * br, cg = p.g * br, cb = p.b * br, ca = p.a * fade;
            for (int q = 0; q < 6; q++) {
                int vi = QUAD_VERT[q];
                // rotate the four corners in the billboard plane: corner signs are (-,-),(+,-),(+,+),(-,+)
                float sx = SIGN[vi], sy = (vi == 0 || vi == 3) ? -1f : 1f;
                float wx = sx * half, wy = sy * half;
                float plx = wx * cosR - wy * sinR, ply = wx * sinR + wy * cosR;
                buf[n++] = p.x + rx * plx + ux * ply;
                buf[n++] = p.y + ry * plx + uy * ply;
                buf[n++] = p.z + rz * plx + uz * ply;
                buf[n++] = (vi == 0 || vi == 3) ? u0 : u1;
                buf[n++] = (vi < 2) ? vb : vt;
                buf[n++] = cr; buf[n++] = cg; buf[n++] = cb;
                buf[n++] = ca;
            }
        }
        mesh.setVertices(buf, 0, n);
        mesh.render(shader, GL20.GL_TRIANGLES);
    }

    public void dispose() { mesh.dispose(); }
}
