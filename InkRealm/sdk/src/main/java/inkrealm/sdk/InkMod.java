package inkrealm.sdk;

/** Entry point for class-based InkRealm mods (desktop JVM). */
public interface InkMod {
    void onEnable(ModContext context);
    default void onDisable(ModContext context) {}
}
