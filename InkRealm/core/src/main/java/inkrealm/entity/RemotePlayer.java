package inkrealm.entity;

/** Networked player rendered as an ink-wash bamboo-hatted wanderer. */
public class RemotePlayer {
    public String name;
    public float x, y, z, yaw, pitch;
    public float tx, ty, tz, tyaw, tpitch;
    public boolean moving;
    public float[] robe = {0.62f, 0.24f, 0.18f};
    public float walkPhase = 0f;
    public long lastUpdate = System.currentTimeMillis();
    public boolean initialized = false;

    public RemotePlayer(String name) {
        this.name = name;
        int h = name.hashCode();
        // muted ink-friendly accents: vermilion, celadon, amber, indigo, plum, pine
        float[][] palette = {
                {0.64f, 0.23f, 0.17f}, {0.31f, 0.48f, 0.41f}, {0.68f, 0.51f, 0.24f},
                {0.27f, 0.35f, 0.50f}, {0.46f, 0.28f, 0.38f}, {0.26f, 0.40f, 0.31f}
        };
        robe = palette[Math.abs(h) % palette.length];
    }

    public void setTarget(float x, float y, float z, float yaw, float pitch, boolean moving, boolean snap) {
        this.tx = x; this.ty = y; this.tz = z; this.tyaw = yaw; this.tpitch = pitch; this.moving = moving;
        this.lastUpdate = System.currentTimeMillis();
        if (snap || !initialized) {
            this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.pitch = pitch; this.initialized = true;
        }
    }

    public void update(float dt) {
        float k = Math.min(1f, dt * 12f);
        float dx = tx - x, dy = ty - y, dz = tz - z;
        float speed = (float) Math.sqrt(dx * dx + dz * dz) / Math.max(dt, 0.0001f);
        x += dx * k; y += dy * k; z += dz * k;
        float dyaw = ((tyaw - yaw + 540f) % 360f) - 180f;
        yaw += dyaw * k;
        pitch += (tpitch - pitch) * k;
        if (speed > 0.6f || moving) walkPhase += dt * Math.min(11f, 4f + speed * 1.2f);
    }
}
