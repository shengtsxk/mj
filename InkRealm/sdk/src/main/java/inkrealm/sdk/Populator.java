package inkrealm.sdk;

/** Called for each generated chunk so mods can place their own blocks. */
public interface Populator {
    /**
     * @param view a deterministic view of the chunk and its surface heights
     * @param chunkX chunk x coordinate
     * @param chunkZ chunk z coordinate
     * @param worldType "shanshui", "bamboo", "snow" or "islands"
     */
    void populate(WorldGenView view, int chunkX, int chunkZ, String worldType);
}
