package inkrealm.entity;

/**
 * 1.10.19 Minecraft-style dropped item entity: spawned when blocks/crops/mobs are broken or slain,
 * rendered as a spinning 3D mini cube in the world, magnetised toward the player and picked up into the bag.
 */
public class ItemDrop {
    public int id, count;
    public float x, y, z;
    public float vx, vy, vz;
    public float age = 0f;
    public float spin = (float) (Math.random() * 360.0);
    public float pickupDelay = 0.30f;
    public boolean alive = true;

    public ItemDrop(int id, int count, float x, float y, float z, float vx, float vy, float vz) {
        this.id = id; this.count = count;
        this.x = x; this.y = y; this.z = z;
        this.vx = vx; this.vy = vy; this.vz = vz;
    }
}
