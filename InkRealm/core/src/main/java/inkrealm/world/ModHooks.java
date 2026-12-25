package inkrealm.world;

import com.badlogic.gdx.utils.Array;
import inkrealm.sdk.Populator;

/** Runtime hooks filled by the mod loader; consumed by WorldGen on worker threads. */
public final class ModHooks {
    public static final Array<Populator> POPULATORS = new Array<Populator>();
    public static final Array<ScatterRule> SCATTERS = new Array<ScatterRule>();

    public static class ScatterRule {
        public int blockId;
        public String[] on = {"grass"};
        public int count = 1;
        /** Probability (0..1) that a chunk gets an attempt at all, so rare decorations stay rare. */
        public float chance = 1f;
        public int minY = 0, maxY = 71;
        public String[] worldTypes; // null = all
        public boolean allowWaterEdge;
    }

    public static void clear() {
        POPULATORS.clear();
        SCATTERS.clear();
    }
    private ModHooks() {}
}
