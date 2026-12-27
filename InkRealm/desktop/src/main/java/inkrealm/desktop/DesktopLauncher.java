package inkrealm.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration.GLEmulation;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/** Entry point of the LWJGL3 desktop build. */
public final class DesktopLauncher {
    private DesktopLauncher() {}

    public static void main(String[] args) {
        DesktopPlatform platform = new DesktopPlatform();
        PlatformHost.set(platform);

        // A fallback re-launch carries its explanation through inkrealm.backendFallbackNote; promote it before RenderBackend.init().
        String carriedNote = System.getProperty("inkrealm.backendFallbackNote");
        System.clearProperty("inkrealm.backendFallback");
        System.clearProperty("inkrealm.backendFallbackNote");
        if (carriedNote != null && !carriedNote.trim().isEmpty()) System.setProperty("inkrealm.backendFallback", carriedNote);

        final BackendSelector.Plan plan = BackendSelector.plan();
        System.setProperty("inkrealm.backendRequested", String.valueOf(plan.requested));
        System.setProperty("inkrealm.backendPlan", plan.label);
        System.out.println("[InkRealm] BackendConfig requested=" + plan.requested + " -> " + plan.label + " [" + plan.emulation + " " + plan.major + "." + plan.minor + "] (" + plan.detail + ")");

        try {
            new Lwjgl3Application(new InkGame(), buildConfig(plan));
        } catch (Throwable first) {
            boolean canFallback = plan.emulation != GLEmulation.GL20;
            if (!canFallback || !isContextFailure(first)) {
                if (first instanceof RuntimeException) throw (RuntimeException) first;
                if (first instanceof Error) throw (Error) first;
                throw new RuntimeException(first);
            }
            String msg = first.getMessage() == null ? first.getClass().getSimpleName() : first.getMessage();
            if (msg.length() > 160) msg = msg.substring(0, 160);
            String note = plan.label + " 启动失败（" + msg.replace('\n', ' ') + "），已自动回退到 OpenGL 2.0 兼容";
            System.err.println("[InkRealm] Render backend '" + plan.label + "' failed to start (" + msg + "), relaunching on OpenGL 2.0 fallback");
            first.printStackTrace();
            // LWJGL/GLFW static state cannot be re-initialised in the same JVM after a failed context creation,
            // so start a fresh process pinned to the OpenGL 2.0 compatibility context.
            if (relaunchGl20(note, args)) System.exit(0);
            System.err.println("[InkRealm] Could not launch the OpenGL 2.0 fallback process.");
            throw new RuntimeException(first);
        }
    }

    private static Lwjgl3ApplicationConfiguration buildConfig(BackendSelector.Plan plan) {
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

        if (plan.emulation == GLEmulation.ANGLE_GLES20) {
            config.setOpenGLEmulation(GLEmulation.ANGLE_GLES20, 2, 0);
        } else if (plan.emulation == GLEmulation.GL32) {
            config.setOpenGLEmulation(GLEmulation.GL32, plan.major, plan.minor);
        } else {
            config.setOpenGLEmulation(GLEmulation.GL20, 2, 0);
        }
        return config;
    }

    /** Starts a clean JVM pinned to OpenGL 2.0 (same jar/classpath, home, env and program args) and reports the fallback reason. */
    private static boolean relaunchGl20(String note, String[] args) {
        try {
            String win = System.getProperty("os.name", "").toLowerCase().contains("win") ? "java.exe" : "java";
            String javaBin = new File(System.getProperty("java.home", "."), "bin/" + win).getAbsolutePath();
            List<String> cmd = new ArrayList<String>();
            cmd.add(javaBin);
            cmd.add("-Dfile.encoding=UTF-8");
            cmd.add("-Dinkrealm.home=" + BackendSelector.homeDir().getAbsolutePath());
            cmd.add("-Dinkrealm.backend=gl");
            cmd.add("-Dinkrealm.backendFallbackNote=" + note);
            String ver = System.getProperty("inkrealm.version");
            if (ver != null && !ver.trim().isEmpty()) cmd.add("-Dinkrealm.version=" + ver.trim());
            String jar = ownJarPath();
            if (jar != null) {
                // -jar preserves the manifest Class-Path (lib/*) that loads libGDX/LWJGL and ANGLE dependencies.
                cmd.add("-jar");
                cmd.add(jar);
            } else {
                String cp = System.getProperty("java.class.path", "");
                if (cp.isEmpty()) return false;
                cmd.add("-cp");
                cmd.add(cp);
                cmd.add("inkrealm.desktop.DesktopLauncher");
            }
            if (args != null) for (String a : args) cmd.add(a);
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(new File(System.getProperty("user.dir", ".")));
            pb.inheritIO();
            Process p = pb.start();
            System.err.println("[InkRealm] Relaunched fallback process (OpenGL 2.0 兼容)");
            return true;
        } catch (Throwable t) {
            System.err.println("[InkRealm] Fallback relaunch failed: " + t);
            return false;
        }
    }

    /** Absolute path of the jar this class was loaded from, or null when running from an IDE/classes directory. */
    private static String ownJarPath() {
        try {
            java.security.CodeSource cs = DesktopLauncher.class.getProtectionDomain().getCodeSource();
            if (cs == null || cs.getLocation() == null) return null;
            URI uri = cs.getLocation().toURI();
            if (!"file".equalsIgnoreCase(uri.getScheme())) return null;
            File f = new File(uri);
            return (f.isFile() && f.getName().toLowerCase().endsWith(".jar")) ? f.getAbsolutePath() : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Only retry when window/context creation itself failed, not when gameplay threw later. */
    private static boolean isContextFailure(Throwable t) {
        String m = String.valueOf(t.getMessage());
        String ml = m.toLowerCase();
        if (ml.contains("couldn't create window") || ml.contains("couldn't instantiate gles") || ml.contains("couldn't initialize gles")
                || ml.contains("angle") || ml.contains("glfw") || ml.contains("opengl") || ml.contains("egl") || ml.contains("context")
                || ml.contains("gles")) return true;
        StackTraceElement[] st = t.getStackTrace();
        for (int i = 0; i < st.length && i < 12; i++) {
            String c = st[i].getClassName();
            if (c.contains("Lwjgl3Application") && st[i].getMethodName().contains("createWindow")) return true;
        }
        return false;
    }
}
