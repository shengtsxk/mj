package inkrealm.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;

/** Entry point of the LWJGL3 desktop build. */
public final class DesktopLauncher {
    private DesktopLauncher() {}

    public static void main(String[] args) {
        DesktopPlatform platform = new DesktopPlatform();
        PlatformHost.set(platform);
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("云昭·曦月 · InkRealm");
        config.setWindowedMode(1280, 720);
        config.setWindowSizeLimits(960, 540, -1, -1);
        config.setResizable(true);
        config.setForegroundFPS(120);
        config.setIdleFPS(30);
        config.setSamples(0);
        config.setDepthBits(24);
        config.useVsync(true);
        config.setBackBufferConfig(8, 8, 8, 8, 24, 0, 2);
        try { config.setWindowIcon("ui/icon.png"); } catch (Throwable ignored) {}
        try { config.setWindowIcon(com.badlogic.gdx.Files.FileType.Classpath, "ui/icon.png"); } catch (Throwable ignored) {}
        final DesktopPlatform plat = platform;
        new Lwjgl3Application(new InkGame(), config);
    }
}
