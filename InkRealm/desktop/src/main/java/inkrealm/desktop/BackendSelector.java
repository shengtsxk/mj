package inkrealm.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration.GLEmulation;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides which native graphics context the desktop build requests. Runs before
 * Lwjgl3Application is constructed, so the setting in config/settings.json really changes the
 * GLFW/EGL window hints (OpenGL 2.0 / OpenGL 3.2 / ANGLE GLES2) instead of only changing a label.
 */
final class BackendSelector {
    static final class Plan {
        final int requested;
        final GLEmulation emulation;
        final int major, minor;
        final String label, detail;
        Plan(int requested, GLEmulation emulation, int major, int minor, String label, String detail) {
            this.requested = requested; this.emulation = emulation; this.major = major; this.minor = minor;
            this.label = label; this.detail = detail;
        }
    }

    private BackendSelector() {}

    static File homeDir() {
        String h = System.getProperty("inkrealm.home");
        if (h == null || h.isEmpty()) h = System.getenv("INKREALM_HOME");
        if (h == null || h.isEmpty()) {
            File cwd = new File(System.getProperty("user.dir", "."));
            if (new File(cwd, "InkRealm.jar").exists() || new File(cwd, "InkServer.jar").exists() || new File(cwd, "mods").isDirectory())
                h = cwd.getAbsolutePath();
            else h = new File(System.getProperty("user.home", "."), "InkRealm").getAbsolutePath();
        }
        return new File(h);
    }

    /** Reads "renderBackend": N from the same config/settings.json GameSettings uses. */
    static int savedChoice() {
        try {
            File f = new File(homeDir(), "config/settings.json");
            if (!f.isFile()) return 0;
            String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            Matcher m = Pattern.compile("\"renderBackend\"\\s*:\\s*(\\d+)").matcher(s);
            if (m.find()) {
                int v = Integer.parseInt(m.group(1));
                return Math.max(0, Math.min(4, v));
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    /** Optional test/override switch: -Dinkrealm.backend=gl|gl32|angle|lite|auto or INKREALM_BACKEND. */
    static int overrideChoice() {
        String v = System.getProperty("inkrealm.backend");
        if (v == null || v.isEmpty()) v = System.getenv("INKREALM_BACKEND");
        if (v == null) return -1;
        v = v.trim().toLowerCase(Locale.ROOT);
        if (v.isEmpty()) return -1;
        if (v.equals("auto") || v.equals("0")) return 0;
        if (v.equals("gl") || v.equals("gl20") || v.equals("opengl") || v.equals("1")) return 1;
        if (v.equals("gl32") || v.equals("gl3") || v.equals("gl32core") || v.equals("2")) return 2;
        if (v.equals("angle") || v.equals("d3d11") || v.equals("dx11") || v.equals("3")) return 3;
        if (v.equals("lite") || v.equals("gles") || v.equals("4")) return 4;
        return -1;
    }

    static int effectiveChoice() {
        int o = overrideChoice();
        return o >= 0 ? o : savedChoice();
    }

    static Plan plan() { return planFor(effectiveChoice()); }

    static Plan planFor(int requested) {
        int req = Math.max(0, Math.min(4, requested));
        boolean mac = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
        int eff = req;
        String autoNote = "";
        if (req == 0) {
            // 1.10.20 benchmark (llvmpipe, same scene): GL20 5.78 fps, GL32 5.81 fps, lite 6.57 fps, ANGLE GLES2 8.87 fps.
            // AUTO therefore prefers the ANGLE/GLES2 pipeline on Windows/Linux (D3D11 on Windows) and falls back to GL20 on failure.
            if (mac) { eff = 1; autoNote = "auto->gl20"; }
            else { eff = 3; autoNote = "auto->angle (best measured fps)"; }
        }
        switch (eff) {
            case 2:
                return new Plan(req, GLEmulation.GL32, 3, 2,
                        (req == 0 ? "自动 · OpenGL 3.2" : "OpenGL 3.2"), autoNote.isEmpty() ? "GL 3.2 context" : autoNote);
            case 3:
                return new Plan(req, GLEmulation.ANGLE_GLES20, 2, 0,
                        (req == 0 ? "自动 · ANGLE（GLES2）" : "DirectX 11 · ANGLE（GLES2）"), "ANGLE EGL/GLES2 context");
            case 4:
                return new Plan(req, GLEmulation.GL20, 2, 0,
                        "轻量管线（OpenGL 2.0 + GLES 着色器）", "GL 2.0 context, lite pipeline");
            default:
                return new Plan(req, GLEmulation.GL20, 2, 0,
                        "OpenGL 2.0 兼容", "GL 2.0 compatibility context");
        }
    }

    static Plan fallback() {
        return new Plan(1, GLEmulation.GL20, 2, 0, "OpenGL 2.0 兼容（回退）", "GL 2.0 fallback");
    }
}
