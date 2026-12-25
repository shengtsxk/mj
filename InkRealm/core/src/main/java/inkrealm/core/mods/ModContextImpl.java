package inkrealm.core.mods;

import inkrealm.core.mods.ModInfo;
import inkrealm.sdk.BlockSpec;
import inkrealm.sdk.ModContext;
import inkrealm.sdk.Populator;
import inkrealm.world.Blocks;
import inkrealm.world.ModHooks;

public class ModContextImpl implements ModContext {
    private final ModInfo info;
    public ModContextImpl(ModInfo info) { this.info = info; }
    @Override public String getModId() { return info.id; }
    @Override public int registerBlock(BlockSpec spec) {
        String key = spec.key != null && spec.key.indexOf(':') >= 0 ? spec.key : info.id + ":" + spec.key;
        spec.key = key;
        int id = Blocks.registerMod(spec, info.id);
        if (!info.blockKeys.contains(key, false)) { info.blockKeys.add(key); info.blockNames.add(spec.name); }
        return id;
    }
    @Override public void addPopulator(Populator populator) { ModHooks.POPULATORS.add(populator); }
    @Override public void log(String message) { System.out.println("[Mod:" + info.id + "] " + message); }
}
