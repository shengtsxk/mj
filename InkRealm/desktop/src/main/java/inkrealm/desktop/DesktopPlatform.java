package inkrealm.desktop;

import com.badlogic.gdx.files.FileHandle;
import inkrealm.core.Platform;
import inkrealm.core.VoiceService;
import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Properties;

/** Desktop implementation of Platform: files live in the release directory, local server spawns InkServer.jar. */
public class DesktopPlatform implements Platform {
    private final File home;
    private String appVersion = "1.9.1";
    private int appBuild = 0;

    public DesktopPlatform() {
        String h = System.getProperty("inkrealm.home");
        if (h == null || h.isEmpty()) h = System.getenv("INKREALM_HOME");
        if (h == null || h.isEmpty()) {
            File cwd = new File(System.getProperty("user.dir", "."));
            if (new File(cwd, "InkRealm.jar").exists() || new File(cwd, "InkServer.jar").exists() || new File(cwd, "mods").isDirectory()) h = cwd.getAbsolutePath();
            else h = new File(System.getProperty("user.home", "."), "InkRealm").getAbsolutePath();
        }
        home = new File(h);
        if (!home.exists()) home.mkdirs();
        for (String d : new String[]{"mods", "config", "saves", "content", "logs"}) new File(home, d).mkdirs();
        try {
            InputStream in = DesktopPlatform.class.getResourceAsStream("/version.properties");
            if (in != null) {
                Properties p = new Properties();
                p.load(in);
                String v = p.getProperty("version", "").trim();
                if (!v.isEmpty()) appVersion = v;
                try { appBuild = Integer.parseInt(p.getProperty("build", "0").trim()); } catch (Throwable ignored) {}
                String b = p.getProperty("build", "").trim();
                if (!b.isEmpty()) { try { appBuild = Integer.parseInt(b); } catch (Throwable ignored) {} }
                in.close();
            }
        } catch (Throwable ignored) {}
        String override = System.getProperty("inkrealm.version");
        if (override != null && !override.trim().isEmpty()) appVersion = override.trim();
    }

    public File homeDir() { return home; }

    @Override public boolean isMobile() { return false; }

    @Override public FileHandle dataFile(String relativePath) { return new FileHandle(new File(home, relativePath)); }

    @Override public VoiceService createVoiceService() { return new DesktopVoiceService(); }

    @Override public FileHandle pickModFile() {
        try {
            Frame owner = null;
            for (Frame f : Frame.getFrames()) { if (f.isVisible()) { owner = f; break; } }
            FileDialog fd = new FileDialog(owner, "选择云昭·曦月模组 (.jar)", FileDialog.LOAD);
            fd.setFilenameFilter(new java.io.FilenameFilter() {
                @Override public boolean accept(File dir, String name) {
                    String n = name.toLowerCase();
                    return n.endsWith(".jar") || n.endsWith(".jar.disabled");
                }
            });
            fd.setVisible(true);
            String file = fd.getFile(), dir = fd.getDirectory();
            if (file == null || dir == null) return null;
            File f = new File(dir, file);
            if (!f.exists()) return null;
            return new FileHandle(f);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override public FileHandle pickPackFile() {
        try {
            Frame owner = null;
            for (Frame f : Frame.getFrames()) { if (f.isVisible()) { owner = f; break; } }
            FileDialog fd = new FileDialog(owner, "选择云昭·曦月资源包 / 光影包 (.zip / pack.json)", FileDialog.LOAD);
            fd.setFilenameFilter(new java.io.FilenameFilter() {
                @Override public boolean accept(File dir, String name) {
                    String n = name.toLowerCase();
                    return n.endsWith(".zip") || n.endsWith(".json");
                }
            });
            fd.setVisible(true);
            String file = fd.getFile(), dir = fd.getDirectory();
            if (file == null || dir == null) return null;
            File f = new File(dir, file);
            if (!f.exists()) return null;
            return new FileHandle(f);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override public FileHandle takePickedPackFile() { return null; }

    @Override public void openFolder(FileHandle dir) {
        try {
            if (dir == null) return;
            if (!dir.exists()) dir.mkdirs();
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) Desktop.getDesktop().open(dir.file());
            else new ProcessBuilder("xdg-open", dir.file().getAbsolutePath()).start();
        } catch (Throwable ignored) {}
    }

    private String javaExe() {
        String exe = System.getProperty("os.name", "").toLowerCase().contains("win") ? "java.exe" : "java";
        return new File(System.getProperty("java.home", "."), "bin/" + exe).getAbsolutePath();
    }

    public File serverJar() {
        File f = new File(home, "InkServer.jar");
        if (f.exists()) return f;
        // dev fallback: when launched from build tree
        File alt = new File(home, "server/target/InkServer.jar");
        return alt.exists() ? alt : f;
    }

    @Override public boolean startLocalServer(int port) {
        try {
            if (isLocalServerRunning(port)) return true;
            File jar = serverJar();
            if (!jar.exists()) return false;
            File log = new File(home, "logs/server.log");
            log.getParentFile().mkdirs();
            ProcessBuilder pb = new ProcessBuilder(javaExe(), "-Dfile.encoding=UTF-8", "-jar", jar.getAbsolutePath(),
                    "--port", String.valueOf(port), "--data", new File(home, "server-data").getAbsolutePath(),
                    "--name", "云昭·曦月 · 本地房间");
            pb.directory(jar.getParentFile());
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.appendTo(log));
            pb.start();
            return true;
        } catch (Throwable t) {
            System.err.println("[InkRealm] startLocalServer failed: " + t);
            return false;
        }
    }

    @Override public boolean isLocalServerRunning(int port) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress("127.0.0.1", port), 260);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            try { s.close(); } catch (Throwable ignored) {}
        }
    }

    @Override public void shareText(String text) {
        try { Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null); } catch (Throwable ignored) {}
        System.out.println("[InkRealm] " + text);
    }

    @Override public void setKeepScreenOn(boolean on) {}

    @Override public void setFullscreen(boolean on) {
        try {
            if (com.badlogic.gdx.Gdx.graphics == null) return;
            if (on) {
                com.badlogic.gdx.Graphics.DisplayMode mode = com.badlogic.gdx.Gdx.graphics.getDisplayMode();
                if (!com.badlogic.gdx.Gdx.graphics.isFullscreen()) com.badlogic.gdx.Gdx.graphics.setFullscreenMode(mode);
            } else if (com.badlogic.gdx.Gdx.graphics.isFullscreen()) {
                com.badlogic.gdx.Gdx.graphics.setWindowedMode(1280, 720);
            }
        } catch (Throwable ignored) {}
    }

    private static final int[] FALLBACK_W = {1280, 1600, 1920, 2560, 3840};
    private static final int[] FALLBACK_H = {720, 900, 1080, 1440, 2160};

    @Override public void setDisplay(int mode, int w, int h) {
        try {
            if (com.badlogic.gdx.Gdx.graphics == null) return;
            com.badlogic.gdx.Graphics g = com.badlogic.gdx.Gdx.graphics;
            if (!(g instanceof com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics)) { setFullscreen(mode >= 2); return; }
            com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics lg = (com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics) g;
            com.badlogic.gdx.Graphics.DisplayMode desktop = g.getDisplayMode();
            if (w <= 0 || h <= 0) { w = desktop.width; h = desktop.height; }
            if (mode == 0 || mode == 1) {
                // leave fullscreen first so undecorated toggling is reliable
                if (g.isFullscreen()) g.setWindowedMode(w, h);
                lg.setUndecorated(mode == 1);
                g.setWindowedMode(w, h);
                if (mode == 1) {
                    int sw = desktop.width, sh = desktop.height;
                    lg.getWindow().setPosition(Math.max(0, (sw - w) / 2), Math.max(0, (sh - h) / 2));
                }
            } else if (mode == 2) {
                if (g.isFullscreen()) { g.setWindowedMode(1280, 720); }
                lg.setUndecorated(false);
                com.badlogic.gdx.Graphics.DisplayMode chosen = null;
                for (com.badlogic.gdx.Graphics.DisplayMode dm : g.getDisplayModes()) {
                    if (dm.width == w && dm.height == h) {
                        if (chosen == null || dm.refreshRate > chosen.refreshRate) chosen = dm;
                    }
                }
                if (chosen == null) {
                    // requested resolution unavailable on this monitor: fall back to nearest desktop mode
                    chosen = desktop;
                    for (com.badlogic.gdx.Graphics.DisplayMode dm : g.getDisplayModes()) {
                        if (dm.width == desktop.width && dm.height == desktop.height && dm.refreshRate > chosen.refreshRate) chosen = dm;
                    }
                }
                g.setFullscreenMode(chosen);
            } else {
                if (g.isFullscreen()) { g.setWindowedMode(1280, 720); }
                lg.setUndecorated(false);
                g.setFullscreenMode(desktop);
            }
        } catch (Throwable ignored) {}
    }

    @Override public String getAppVersion() { return appVersion; }

    @Override public int getAppBuild() { return appBuild; }

    @Override public void openBrowser(String url) {
        try {
            if (url == null || url.trim().isEmpty()) return;
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new java.net.URI(url.trim()));
            }
        } catch (Throwable ignored) {}
    }

    @Override public String getHomePath() { return home.getAbsolutePath(); }

    @Override public boolean supportsHotUpdate() { return false; }

    @Override public void restartApp() { /* 桌面端由启动器热更新并在下次启动生效 */ }
}
