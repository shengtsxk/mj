package inkrealm.sdk;

/** API exposed to mods while they are being enabled. */
public interface ModContext {
    String getModId();
    /** Registers a new block and returns its runtime numeric id. */
    int registerBlock(BlockSpec spec);
    /** Registers a callback that runs after terrain generation for every chunk. */
    void addPopulator(Populator populator);
    void log(String message);
}
