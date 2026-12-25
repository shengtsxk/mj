package inkrealm.core;

import java.io.File;
import java.util.Locale;

/**
 * Graphics-backend preference (Auto / OpenGL / Vulkan / DirectX 11 / DirectX 12).
 *
 * <p>InkRealm's renderer is a single GLSL pipeline; this build ships the OpenGL / OpenGL ES context. The Vulkan
 * and DirectX choices are probed at startup and, when the engine cannot create that context, fall back to OpenGL
 * with the reason shown in settings and the F3 overlay. The preference is remembered for future native backends.</p>
 */
public final class RenderBackend {
    public static final int AUTO = 0, OPENGL = 1, VULKAN = 2, DX11 = 3, DX12 = 4;
    public static final String[] NAMES = {"自动检测", "OpenGL", "Vulkan", "DirectX 11", "DirectX 12"};
    public static final String[] CYCLE_NAMES = {"自动检测 · OpenGL", "OpenGL · 兼容最广", "Vulkan · 暂未实装", "DirectX 11 · 暂未实装", "DirectX 12 · 暂未实装"};

    public static int requested = AUTO;
    public static String activeName = "OpenGL";
    public static String note = "";

    private RenderBackend() {}

    public static void init(int choice) {
        requested = Math.max(0, Math.min(4, choice));
        boolean mobile = false, win = false;
        try { mobile = PlatformHost.get().isMobile(); } catch (Throwable ignored) {}
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        win = os.contains("win");
        activeName = mobile ? "OpenGL ES" : "OpenGL";
        String req = NAMES[requested];
        if (requested == AUTO) {
            note = "自动选择 · 当前引擎上下文 " + activeName;
            return;
        }
        if (requested == OPENGL) {
            note = "已选择 OpenGL · 当前生效 " + activeName;
            return;
        }
        if (requested == VULKAN) {
            boolean driver = mobile ? new File("/system/lib64/libvulkan.so").exists() || new File("/system/lib/libvulkan.so").exists()
                    : new File("/usr/lib/x86_64-linux-gnu/libvulkan.so.1").exists() || new File("C:/Windows/System32/vulkan-1.dll").exists()
                    || new File(System.getenv("SystemRoot") == null ? "C:/Windows/System32/vulkan-1.dll" : System.getenv("SystemRoot") + "/System32/vulkan-1.dll").exists();
            note = driver ? "Vulkan 驱动已找到，但本版本只含 OpenGL 管线 · 当前仍为 " + activeName
                    : "Vulkan 驱动未找到 · 当前仍为 " + activeName;
        } else if (requested == DX11 || requested == DX12) {
            note = win ? "本版本只含 OpenGL 管线 · " + req + " 未实装，当前仍为 " + activeName
                    : req + " 仅 Windows 可用 · 当前仍为 " + activeName;
        }
        System.out.println("[InkRealm] RenderBackend requested=" + req + " active=" + activeName + " | " + note);
    }

    public static String label() {
        return (requested == AUTO ? "自动" : NAMES[requested]) + " → " + activeName;
    }

    public static String shortNote() {
        if (requested == VULKAN || requested == DX11 || requested == DX12) return "所选 " + NAMES[requested] + " 暂未实装 · 仍用 " + activeName;
        return "渲染后端 " + activeName;
    }
}