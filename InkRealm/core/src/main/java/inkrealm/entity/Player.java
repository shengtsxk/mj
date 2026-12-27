package inkrealm.entity;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import inkrealm.world.Blocks;
import inkrealm.world.Chunk;
import inkrealm.world.World;

/** First-person voxel avatar with swept AABB collisions, flying, sprinting and swimming. */
public class Player {
    public static final float HALF_W = 0.29f;
    public static final float HEIGHT = 1.8f;
    public static final float EYE = 1.62f;
    public final Vector3 pos = new Vector3();
    public final Vector3 vel = new Vector3();
    public float yaw = 35f, pitch = -10f; // degrees; yaw follows libGDX camera convention (positive = left)
    public boolean onGround = false, flying = false, inWater = false, headInWater = false, sprinting = false;
    /** 1.10.14: 熔岩中（物理上按液体浮沉，伤害与视觉由 GameScreen 处理）。 */
    public boolean inLava = false, headInLava = false;
    private static final float EPS = 0.0008f;

    public Vector3 eye(Vector3 out) { return out.set(pos.x, pos.y + (sneaking ? 1.42f : EYE), pos.z); }
    public boolean sneaking = false;
    /** 1.7.0: the horse currently ridden (null when on foot). Movement is driven by GameScreen while set. */
    public Mob riding = null;

    public Vector3 lookDir(Vector3 out) {
        float yr = yaw * MathUtils.degreesToRadians, pr = pitch * MathUtils.degreesToRadians;
        float cp = MathUtils.cos(pr);
        return out.set(-MathUtils.sin(yr) * cp, MathUtils.sin(pr), -MathUtils.cos(yr) * cp);
    }

    public void teleport(float x, float y, float z, float yaw, float pitch) {
        pos.set(x, y, z); vel.setZero(); this.yaw = yaw; this.pitch = pitch; onGround = false;
    }

    private boolean solid(World w, int x, int y, int z) { return Blocks.isSolid(w.getBlock(x, y, z)); }

    private float collideX(World w, float x, float y, float z, float d) {
        if (d == 0) return 0;
        int by0 = (int) Math.floor(y + EPS), by1 = (int) Math.floor(y + HEIGHT - EPS);
        int bz0 = (int) Math.floor(z - HALF_W + EPS), bz1 = (int) Math.floor(z + HALF_W - EPS);
        float limit = d;
        if (d > 0) {
            int bx1 = (int) Math.floor(x + HALF_W + d);
            int bx0 = (int) Math.floor(x + HALF_W + EPS);
            for (int bx = bx0; bx <= bx1; bx++) {
                boolean hit = false;
                for (int by = by0; by <= by1 && !hit; by++) for (int bz = bz0; bz <= bz1; bz++) if (solid(w, bx, by, bz)) { hit = true; break; }
                if (hit) { limit = Math.min(limit, bx - HALF_W - EPS - x); break; }
            }
        } else {
            int bx0 = (int) Math.floor(x - HALF_W + d);
            int bx1 = (int) Math.floor(x - HALF_W - EPS);
            for (int bx = bx1; bx >= bx0; bx--) {
                boolean hit = false;
                for (int by = by0; by <= by1 && !hit; by++) for (int bz = bz0; bz <= bz1; bz++) if (solid(w, bx, by, bz)) { hit = true; break; }
                if (hit) { limit = Math.max(limit, bx + 1 + HALF_W + EPS - x); break; }
            }
        }
        return limit;
    }

    private float collideZ(World w, float x, float y, float z, float d) {
        if (d == 0) return 0;
        int by0 = (int) Math.floor(y + EPS), by1 = (int) Math.floor(y + HEIGHT - EPS);
        int bx0 = (int) Math.floor(x - HALF_W + EPS), bx1 = (int) Math.floor(x + HALF_W - EPS);
        float limit = d;
        if (d > 0) {
            int bz1 = (int) Math.floor(z + HALF_W + d);
            int bz0 = (int) Math.floor(z + HALF_W + EPS);
            for (int bz = bz0; bz <= bz1; bz++) {
                boolean hit = false;
                for (int by = by0; by <= by1 && !hit; by++) for (int bx = bx0; bx <= bx1; bx++) if (solid(w, bx, by, bz)) { hit = true; break; }
                if (hit) { limit = Math.min(limit, bz - HALF_W - EPS - z); break; }
            }
        } else {
            int bz0 = (int) Math.floor(z - HALF_W + d);
            int bz1 = (int) Math.floor(z - HALF_W - EPS);
            for (int bz = bz1; bz >= bz0; bz--) {
                boolean hit = false;
                for (int by = by0; by <= by1 && !hit; by++) for (int bx = bx0; bx <= bx1; bx++) if (solid(w, bx, by, bz)) { hit = true; break; }
                if (hit) { limit = Math.max(limit, bz + 1 + HALF_W + EPS - z); break; }
            }
        }
        return limit;
    }

    private float collideY(World w, float x, float y, float z, float d) {
        if (d == 0) return 0;
        int bx0 = (int) Math.floor(x - HALF_W + EPS), bx1 = (int) Math.floor(x + HALF_W - EPS);
        int bz0 = (int) Math.floor(z - HALF_W + EPS), bz1 = (int) Math.floor(z + HALF_W - EPS);
        float limit = d;
        if (d > 0) {
            int by1 = (int) Math.floor(y + HEIGHT + d);
            int by0 = (int) Math.floor(y + HEIGHT + EPS);
            for (int by = by0; by <= by1; by++) {
                boolean hit = false;
                for (int bx = bx0; bx <= bx1 && !hit; bx++) for (int bz = bz0; bz <= bz1; bz++) if (solid(w, bx, by, bz)) { hit = true; break; }
                if (hit) { limit = Math.min(limit, by - HEIGHT - EPS - y); break; }
            }
        } else {
            int by0 = (int) Math.floor(y + d);
            int by1 = (int) Math.floor(y + EPS);
            for (int by = by1; by >= by0; by--) {
                boolean hit = false;
                for (int bx = bx0; bx <= bx1 && !hit; bx++) for (int bz = bz0; bz <= bz1; bz++) if (solid(w, bx, by, bz)) { hit = true; break; }
                if (hit) { limit = Math.max(limit, by + 1 + EPS - y); break; }
            }
        }
        return limit;
    }

    /**
     * @param fwd +1 forward, -1 back; strafe +1 right, -1 left
     */
    public void update(World world, float dt, float fwd, float strafe, boolean jump, boolean descend, boolean wantSprint) {
        dt = Math.min(dt, 0.05f);
        if (dt <= 0f) return;
        if (riding != null) { onGround = true; inWater = false; headInWater = false; inLava = false; headInLava = false; return; }
        // water state
        int fx = (int) Math.floor(pos.x), fz = (int) Math.floor(pos.z);
        inWater = Blocks.isLiquid(world.getBlock(fx, (int) Math.floor(pos.y + 0.2f), fz))
                || Blocks.isLiquid(world.getBlock(fx, (int) Math.floor(pos.y + 0.9f), fz));
        headInWater = Blocks.isLiquid(world.getBlock(fx, (int) Math.floor(pos.y + EYE), fz));
        inLava = world.getBlock(fx, (int) Math.floor(pos.y + 0.2f), fz) == Blocks.LAVA
                || world.getBlock(fx, (int) Math.floor(pos.y + 0.9f), fz) == Blocks.LAVA;
        headInLava = world.getBlock(fx, (int) Math.floor(pos.y + EYE), fz) == Blocks.LAVA;
        if (inLava) inWater = false;
        boolean fluid = inWater || inLava;

        float yr = yaw * MathUtils.degreesToRadians;
        float fX = -MathUtils.sin(yr), fZ = -MathUtils.cos(yr);
        float rX = MathUtils.cos(yr), rZ = -MathUtils.sin(yr);
        float wx = fX * fwd + rX * strafe, wz = fZ * fwd + rZ * strafe;
        float wl = (float) Math.sqrt(wx * wx + wz * wz);
        if (wl > 1f) { wx /= wl; wz /= wl; }
        sprinting = wantSprint && fwd > 0.25f && !sneaking;
        float speed = flying ? (sprinting ? 14.5f : 9.5f) : (fluid ? (inLava ? 2.2f : 2.9f) : (sprinting ? 6.3f : (sneaking ? 1.7f : 4.5f)));
        float accel = flying ? 7f : (onGround ? 14f : (fluid ? 5f : 4.2f));
        float k = 1f - (float) Math.exp(-accel * dt);
        vel.x += (wx * speed - vel.x) * k;
        vel.z += (wz * speed - vel.z) * k;

        if (flying) {
            float vy = (jump ? 1f : 0f) - (descend ? 1f : 0f);
            float vs = sprinting ? 9f : 6.5f;
            vel.y += (vy * vs - vel.y) * (1f - (float) Math.exp(-9f * dt));
        } else if (fluid) {
            if (inLava) {
                vel.y += (jump ? 11f : -8.5f) * dt;
                vel.y = MathUtils.clamp(vel.y, -3.0f, 2.8f);
            } else {
                vel.y += (jump ? 15f : -7.5f) * dt;
                vel.y = MathUtils.clamp(vel.y, -3.2f, 3.8f);
                if (jump && onGround) vel.y = 3.6f;
            }
        } else {
            vel.y -= 27f * dt;
            if (vel.y < -52f) vel.y = -52f;
            if (jump && onGround) { vel.y = 8.6f; onGround = false; }
        }

        float dx = vel.x * dt, dy = vel.y * dt, dz = vel.z * dt;
        float mx = collideX(world, pos.x, pos.y, pos.z, dx);
        if (mx != dx) vel.x = 0; pos.x += mx;
        float mz = collideZ(world, pos.x, pos.y, pos.z, dz);
        if (mz != dz) vel.z = 0; pos.z += mz;
        float my = collideY(world, pos.x, pos.y, pos.z, dy);
        if (my != dy) {
            if (dy < 0) onGround = true; else if (flying) { /* bumped head */ }
            vel.y = 0;
        } else if (dy < 0) {
            onGround = false;
        }
        pos.y += my;
        // safety floor / ceiling (1.9.0: 基岩层约 -300，顶部 128)
        if (pos.y < Chunk.MIN_Y + 2f) { pos.y = Chunk.MIN_Y + 2f; vel.y = 0; }
        if (pos.y > Chunk.MAX_Y + 8f) { pos.y = Chunk.MAX_Y + 8f; vel.y = 0; }
    }
}
