package inkrealm.core;

public final class PlatformHost {
    private static Platform platform;
    public static void set(Platform p) { platform = p; }
    public static Platform get() {
        if (platform == null) throw new IllegalStateException("Platform not initialised");
        return platform;
    }
}
