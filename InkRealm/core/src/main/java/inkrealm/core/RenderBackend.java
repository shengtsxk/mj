package inkrealm.core;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import java.util.Locale;

/**
 * Real graphics-backend selection for 云昭·曦月.
 *
 * <p>Unlike the old placeholder implementation (which only changed a label), the desktop launcher reads
 * the saved preference <b>before</b> creating the GLFW window and requests the matching native context:
 * OpenGL 2.0 compatibility, OpenGL 3.2+ (higher GL context), ANGLE (GLES 2.0 translated to Direct3D 11
 * on Windows / Metal on macOS / OpenGL on Linux) or the lightweight GLES-shader pipeline. The actual
 * context is then detected from GL_VERSION / GL_RENDERER so F3 and the settings page always show what
 * is really running; if a context cannot be created the launcher falls back to OpenGL 2.0 and reports
 * the reason instead of crashing.</p>
 *
 * <p>Switching needs a restart because GLFW/ANGLE contexts own every GL object (FBOs, shaders, textures)
 * and cannot be swapped live without rebuilding the whole application — the settings page therefore
 * persists the choice and tells the player to restart.</p>
 */
public final class RenderBackend {
    public static final int AUTO = 0, OPENGL = 1, GL32 = 2, ANGLE_D3D11 = 3, LITE = 4;
    public static final int COUNT = 5;
    /** 0 自动检测 · 1 OpenGL 2.0 · 2 OpenGL 3.2 · 3 DirectX 11 / ANGLE · 4 轻量 GLES 管线 */
    public static final String[] NAMES = {"自动检测", "OpenGL 2.0 兼容", "OpenGL 3.2 性能", "DirectX 11 · ANGLE", "轻量 GLES 管线"};
    public static final String[] CYCLE_NAMES = {
            "自动检测 · 推荐",
            "OpenGL 2.0 · 兼容最广",
            "OpenGL 3.2 · 性能上下文",
            "DirectX 11 · ANGLE（Win）",
            "轻量管线 · GLES 着色器"
    };

    public static int requested = AUTO;
    public static String activeName = "OpenGL";
    public static String contextInfo = "";
    public static String note = "";
    public static boolean glesContext = false;
    public static boolean angleActive = false;
    public static boolean litePipeline = false;
    public static boolean glesPipeline = false;
    public static boolean fallback = false;
    public static String fallbackReason = "";

    private RenderBackend() {}

    private static String safe(String s) { return s == null ? "" : s.trim(); }

    private static boolean isAndroid() {
        try { return Gdx.app != null && Gdx.app.getType() == Application.ApplicationType.Android; }
        catch (Throwable ignored) { return false; }
    }

    /** Called from InkGame.create() once the real graphics context exists. */
    public static void init(int choice) {
        // The desktop launcher records the real requested option (also covers -Dinkrealm.backend / INKREALM_BACKEND
        // test overrides and automatic fallback), so the reported choice always matches the context actually created.
        try {
            String pr = System.getProperty("inkrealm.backendRequested");
            if (pr != null && !pr.trim().isEmpty()) choice = Integer.parseInt(pr.trim());
        } catch (Throwable ignored) {}
        requested = Math.max(0, Math.min(COUNT - 1, choice));
        boolean mobile = isAndroid();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        boolean win = os.contains("win"), mac = os.contains("mac");

        String ver = "", rnd = "", ven = "";
        try {
            if (Gdx.gl != null) {
                ver = safe(Gdx.gl.glGetString(GL20.GL_VERSION));
                rnd = safe(Gdx.gl.glGetString(GL20.GL_RENDERER));
                ven = safe(Gdx.gl.glGetString(GL20.GL_VENDOR));
            }
        } catch (Throwable ignored) {}
        if (ver.isEmpty() && Gdx.graphics != null) {
            try {
                ver = safe(Gdx.graphics.getGLVersion().getVersionString());
                rnd = safe(Gdx.graphics.getGLVersion().getRendererString());
                ven = safe(Gdx.graphics.getGLVersion().getVendorString());
            } catch (Throwable ignored) {}
        }
        String verU = ver.toUpperCase(Locale.ROOT), rndU = rnd.toUpperCase(Locale.ROOT);

        glesContext = mobile || verU.startsWith("OPENGL ES") || verU.contains("OPENGL ES ") || rndU.contains("ANGLE");
        angleActive = !mobile && glesContext;
        litePipeline = mobile || requested == LITE;
        glesPipeline = mobile || glesContext || litePipeline;

        String fb = "";
        try { fb = safe(System.getProperty("inkrealm.backendFallback")); } catch (Throwable ignored) {}
        fallback = !fb.isEmpty();
        fallbackReason = fb;

        if (mobile) {
            activeName = "OpenGL ES（安卓）";
        } else if (angleActive) {
            if (win) activeName = rndU.contains("D3D11") || rndU.contains("DIRECT3D11") ? "DirectX 11 · ANGLE" : "ANGLE GLES2（D3D11）";
            else if (mac) activeName = "Metal · ANGLE";
            else activeName = "ANGLE · OpenGL ES";
        } else if (requested == LITE) {
            activeName = "OpenGL 轻量管线";
        } else if (requested == GL32 || verU.contains("CORE PROFILE")) {
            // AUTO picks the GL 3.2 context on desktop; detect it from the real context too.
            activeName = "OpenGL 3.2 性能";
        } else {
            activeName = "OpenGL 2.0 兼容";
        }

        String shortVer = ver;
        if (shortVer.length() > 48) shortVer = shortVer.substring(0, 48) + "…";
        String shortRnd = rnd;
        int comma = shortRnd.indexOf(',');
        if (comma > 0) shortRnd = shortRnd.substring(0, comma);
        if (shortRnd.length() > 42) shortRnd = shortRnd.substring(0, 42) + "…";
        contextInfo = shortVer + (shortRnd.isEmpty() ? "" : " · " + shortRnd);

        if (fallback) {
            note = fallbackReason;
        } else if (mobile) {
            note = requested == AUTO || requested == OPENGL
                    ? "安卓原生图形栈 " + shortVer
                    : "安卓始终使用系统 OpenGL ES，已忽略「" + NAMES[requested] + "」";
        } else if (angleActive) {
            String target = win ? "Direct3D 11" : (mac ? "Metal" : "系统 OpenGL");
            note = "ANGLE GLES2 → " + target + " · " + shortVer + (rnd.isEmpty() ? "" : " · " + shortRnd);
        } else if (requested == LITE) {
            note = "轻量天空/后处理着色器 + 手机级渲染预算 · " + shortVer;
        } else if (requested == GL32 || verU.contains("CORE PROFILE")) {
            note = "高级 OpenGL 上下文 · " + shortVer + (rnd.isEmpty() ? "" : " · " + shortRnd);
        } else {
            note = "兼容 OpenGL 2.0+ 上下文 · " + shortVer + (ven.isEmpty() ? "" : " · " + ven);
        }
        System.out.println("[InkRealm] RenderBackend requested=" + NAMES[requested] + " active=" + activeName
                + " gles=" + glesContext + " angle=" + angleActive + " lite=" + litePipeline + " glesPipeline=" + glesPipeline
                + " | GL_VERSION=" + ver + " | GL_RENDERER=" + rnd + " | GL_VENDOR=" + ven
                + (fallback ? " | FALLBACK=" + fallbackReason : ""));
    }

    /** Settings-page preview: the choice is stored now and applied at the next launch (context switch). */
    public static void preview(int choice) {
        int c = Math.max(0, Math.min(COUNT - 1, choice));
        String target = targetName(c);
        if (isAndroid()) {
            note = "已保存：" + target + " · 安卓始终使用系统 OpenGL ES，重启后按新画质选项生效（当前：" + activeName + "）";
        } else {
            note = "已保存：" + target + " · 重启《云昭·曦月》后生效（当前运行：" + activeName + "）";
        }
    }

    public static String targetName(int choice) {
        int c = Math.max(0, Math.min(COUNT - 1, choice));
        switch (c) {
            case OPENGL: return "OpenGL 2.0 兼容";
            case GL32: return "OpenGL 3.2 性能上下文";
            case ANGLE_D3D11: return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")
                    ? "DirectX 11 · ANGLE（D3D11）" : "ANGLE · GLES2";
            case LITE: return "轻量 GLES 管线";
            default: {
                boolean mac = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
                return "自动检测（" + (mac ? "OpenGL 2.0" : "ANGLE，失败自动回退 OpenGL 2.0") + "）";
            }
        }
    }

    public static boolean isGles() { return glesContext; }
    public static boolean litePipeline() { return litePipeline; }
    /** True when shaders must be GLSL ES 1.00 (no #version 120): Android, ANGLE and the lite pipeline. */
    public static boolean glesPipeline() { return glesPipeline; }

    public static String label() {
        return (requested == AUTO ? "自动" : NAMES[requested]) + " → " + activeName;
    }

    public static String shortNote() { return note; }
}
