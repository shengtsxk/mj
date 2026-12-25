package inkrealm.sdk;

/** Safe, deterministic view passed to mod populators. Coordinates are chunk-local. */
public interface WorldGenView {
    int SIZE_X = 16;
    int SIZE_Y = 72;
    int SIZE_Z = 16;
    long getSeed();
    int getBlock(int localX, int y, int localZ);
    void setBlock(int localX, int y, int localZ, int blockId);
    /** Highest solid terrain block in the chunk-local column. */
    int getSurfaceY(int localX, int localZ);
    int getSeaLevel();
    /** Deterministic hash helper for reproducible decoration. */
    int hash(int x, int y, int z, int salt);
}
