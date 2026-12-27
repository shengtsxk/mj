package inkrealm.core;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Texture;
import inkrealm.core.mods.ModLoader;
import inkrealm.core.save.SaveManager;
import inkrealm.core.save.WorldMeta;
import inkrealm.net.NetClient;
import inkrealm.screen.InkScreen;
import inkrealm.screen.LoadingScreen;
import inkrealm.screen.MainMenuScreen;
import inkrealm.screen.SplashScreen;
import inkrealm.ui.InkUI;
import inkrealm.world.Blocks;

public class InkGame extends Game {
    public GameSettings settings;
    public Platform platform;

    @Override public void create() {
        platform = PlatformHost.get();
        installCrashLogger();
        Blocks.initCore();
        settings = GameSettings.load();
        Session.rememberByDefault = settings.autoLogin;
        Session.initFromEnvironment(settings.autoLogin);
        // 1.10.20: detect the real graphics context BEFORE Assets.init() constructs InkRenderer, so GLSL
        // version headers (GLES 1.00 vs desktop 1.20) match the active ANGLE/OpenGL context.
        RenderBackend.init(settings.renderBackend);
        ModLoader.loadAll();
        Assets.init(settings);
        GpuCaps.detect();
        SystemInfo.detect();
        if (!GpuCaps.frameGenCapable) settings.frameGen = false;
        try { Gdx.graphics.setForegroundFPS(settings.maxFps); } catch (Throwable ignored) {}
        try { Gdx.graphics.setVSync(settings.vsync); } catch (Throwable ignored) {}
        InkUI.init(settings);
        if (!platform.isMobile()) {
            try {
                if (settings.displayMode > 0 || settings.fullscreen) {
                    platform.setDisplay(settings.displayMode, settings.resWidth(), settings.resHeight());
                }
            } catch (Throwable ignored) {}
        }
        // 每次启动自动检查更新（后台静默检查，发现新版本后在主菜单提示）
        UpdateService.checkOnLaunch();
        setScreen(new SplashScreen(this));
    }

    /** Records uncaught exceptions (including Android runtime crashes) to logs/crash.log for diagnosis. */
    private static void installCrashLogger() {
        try {
            final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override public void uncaughtException(Thread t, Throwable e) {
                    try {
                        java.io.StringWriter sw = new java.io.StringWriter();
                        e.printStackTrace(new java.io.PrintWriter(sw));
                        com.badlogic.gdx.files.FileHandle f = PlatformHost.get().dataFile("logs/crash.log");
                        com.badlogic.gdx.files.FileHandle old = PlatformHost.get().dataFile("logs/crash.prev.log");
                        try { if (f.exists() && old != null) { if (old.exists()) old.delete(); f.copyTo(old); } } catch (Throwable ignored) {}
                        f.writeString("[" + new java.util.Date() + "] thread=" + t.getName() + "\n" + sw + "\n", true, "UTF-8");
                    } catch (Throwable ignored) {}
                    System.err.println("[InkRealm] uncaught on " + t.getName() + ": " + e);
                    if (prev != null) prev.uncaughtException(t, e);
                }
            });
        } catch (Throwable ignored) {}
    }

    /** Fade out the current ink screen then switch. */
    public void go(final InkScreen next) {
        final Screen cur = getScreen();
        if (cur instanceof InkScreen) ((InkScreen) cur).leaveToScreen(next);
        else setScreenNow(next);
    }

    public void goWithFade(final InkScreen next) { go(next); }

    /** Actual switch, always invoked on the render thread between frames. */
    public void setScreenNow(Screen next) {
        Screen old = getScreen();
        setScreen(next);
        if (old != null && old != next && old instanceof InkScreen) {
            try { old.dispose(); } catch (Throwable ignored) {}
        }
    }

    /** Launch a new or saved single-player world through the loading screen. */
    public void startSingleWorld(WorldMeta meta) {
        SaveManager.Loaded loaded = SaveManager.load(meta);
        if (meta.timeOfDay <= 0f) meta.timeOfDay = 0.34f;
        loaded.world.timeOfDay = meta.timeOfDay;
        loaded.world.dayCount = Math.max(0, meta.dayCount);
        go(new LoadingScreen(this, loaded.world, loaded.meta, loaded.player, null, null));
    }

    /** Launch the shared world after a successful multiplayer auth. */
    public void startMultiWorld(NetClient client) {
        go(new LoadingScreen(this, null, null, null, client, client.serverName));
    }

    public void quit() {
        Gdx.app.exit();
    }
}
