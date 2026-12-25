package inkrealm.world;

/** Result of a voxel raycast. */
public class BlockHit {
    public int x, y, z;          // hit block
    public int px, py, pz;       // adjacent block (placement position)
    public int face;             // 0..5, normal facing the player
    public float distance;
}
