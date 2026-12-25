package inkrealm.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Real hardware / runtime configuration probe used by the settings "设备配置" page.
 * Reads CPU, RAM, OS, GL renderer/version, VRAM (NVX / ATI GL extensions), display mode and
 * checks whether vendor upscaler runtime DLLs are present on the machine.
 */
public final class SystemInfo {
    public static String cpuName = "未知处理器";
    public static int cpuCores = 0;
    public static long ramMb = 0;
    public static int vramMb = 0;
    public static int maxTextureSize = 0;
    public static float maxAniso = 0f;
    public static String osName = "";
    public static String osVersion = "";
    public static String arch = "";
    public static String javaVersion = "";
    public static String displayInfo = "";
    public static String javaHome = "";
    public static boolean detected = false;
    /** Vendor SDK runtime files that were actually found (nvngx_dlss.dll etc.), empty when none. */
    public static final List<String> vendorRuntimeFound = new ArrayList<String>();
    public static boolean vulkanRuntimePresent = false;

    private SystemInfo() {}

    public static synchronized void detect() {
        if (detected) return;
        detected = true;
        try { cpuCores = Runtime.getRuntime().availableProcessors(); } catch (Throwable ignored) {}
        try { arch = System.getProperty("os.arch", ""); } catch (Throwable ignored) {}
        try { osName = System.getProperty("os.name", ""); } catch (Throwable ignored) {}
        try { osVersion = System.getProperty("os.version", ""); } catch (Throwable ignored) {}
        try { javaVersion = System.getProperty("java.version", ""); } catch (Throwable ignored) {}
        try { javaHome = System.getProperty("java.home", ""); } catch (Throwable ignored) {}
        cpuName = detectCpu();
        ramMb = detectRamMb();
        vramMb = detectVramMb();
        try {
            if (Gdx.gl != null) {
                maxTextureSize = glInt("glGetInteger", 0x0D33); // GL_MAX_TEXTURE_SIZE
                maxAniso = glFloat("glGetFloat", 0x84FF);        // GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT
                if (!(maxAniso > 0f) || maxAniso > 64f) maxAniso = 0f;
            }
        } catch (Throwable ignored) {}
        try {
            if (Gdx.graphics != null) {
                Graphics.DisplayMode dm = Gdx.graphics.getDisplayMode();
                if (dm != null) displayInfo = dm.width + "×" + dm.height + " @ " + Math.round(dm.refreshRate) + " Hz";
                else displayInfo = Gdx.graphics.getWidth() + "×" + Gdx.graphics.getHeight();
            }
        } catch (Throwable ignored) {}
        if (displayInfo == null || displayInfo.isEmpty()) displayInfo = "未知显示输出";
        detectVendorRuntimes();
        detectVulkan();
    }

    /** Re-runs the hardware probe (called by the 重新检测 button on the 配置检测 page). */
    public static synchronized void forceDetect() {
        detected = false;
        vendorRuntimeFound.clear();
        cpuName = "未知处理器"; ramMb = 0; vramMb = 0; maxTextureSize = 0; maxAniso = 0f; displayInfo = "";
        detect();
    }

    private static String detectCpu() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("linux")) {
                File f = new File("/proc/cpuinfo");
                if (f.isFile()) {
                    BufferedReader r = new BufferedReader(new FileReader(f));
                    try {
                        String line;
                        while ((line = r.readLine()) != null) {
                            int i = line.indexOf("model name");
                            if (i >= 0) {
                                int c = line.indexOf(':');
                                if (c > 0) return line.substring(c + 1).trim();
                            }
                        }
                    } finally { r.close(); }
                }
            } else if (os.contains("win")) {
                String out = runQuick(new String[]{"reg", "query", "HKLM\\HARDWARE\\DESCRIPTION\\System\\CentralProcessor\\0", "/v", "ProcessorNameString"});
                if (out != null) {
                    int i = out.indexOf("REG_SZ");
                    if (i >= 0) {
                        String s = out.substring(i + 6).trim();
                        if (!s.isEmpty()) return s;
                    }
                }
            } else if (os.contains("mac")) {
                String out = runQuick(new String[]{"/usr/sbin/sysctl", "-n", "machdep.cpu.brand_string"});
                if (out != null && !out.trim().isEmpty()) return out.trim();
            }
        } catch (Throwable ignored) {}
        return (System.getProperty("os.arch", "未知") + " 处理器");
    }

    private static String runQuick(String[] cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            StringBuilder sb = new StringBuilder();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) { sb.append(line).append('\n'); if (sb.length() > 2048) break; }
            r.close();
            p.waitFor(350, TimeUnit.MILLISECONDS);
            return sb.toString();
        } catch (Throwable ignored) { return null; }
    }

    private static long detectRamMb() {
        // /proc/meminfo works on Linux and Android without any java.lang.management / java.nio.file
        // classes (neither exists on Android).
        try {
            BufferedReader r = new BufferedReader(new FileReader("/proc/meminfo"));
            try {
                String ln;
                while ((ln = r.readLine()) != null) {
                    if (ln.startsWith("MemTotal:")) {
                        String[] p = ln.replaceAll("[^0-9]", " ").trim().split("\\s+");
                        if (p.length > 0) return Long.parseLong(p[0]) / 1024L;
                    }
                }
            } finally { r.close(); }
        } catch (Throwable ignored) {}
        // Desktop JDK (Windows / macOS): read total physical memory through JMX reflectively so the
        // dex never references java.lang.management types that Android does not ship.
        try {
            Class<?> mf = Class.forName("java.lang.management.ManagementFactory");
            Object ox = mf.getMethod("getOperatingSystemMXBean").invoke(null);
            Class<?> sunOs = Class.forName("com.sun.management.OperatingSystemMXBean");
            Object bytes = sunOs.getMethod("getTotalPhysicalMemorySize").invoke(ox);
            if (bytes instanceof Long && ((Long) bytes) > 0L) return ((Long) bytes) / (1024L * 1024L);
        } catch (Throwable ignored) {}
        return 0;
    }

    private static int glInt(String method, int pname) {
        try {
            Object r = Gdx.gl.getClass().getMethod(method, int.class).invoke(Gdx.gl, pname);
            return r instanceof Number ? ((Number) r).intValue() : 0;
        } catch (Throwable ignored) { return 0; }
    }

    private static float glFloat(String method, int pname) {
        try {
            Object r = Gdx.gl.getClass().getMethod(method, int.class).invoke(Gdx.gl, pname);
            return r instanceof Number ? ((Number) r).floatValue() : 0f;
        } catch (Throwable ignored) { return 0f; }
    }

    private static int detectVramMb() {
        try {
            if (Gdx.gl == null) return 0;
            // GL_NVX_gpu_memory_info: 0x9048 = GPU_MEMORY_INFO_TOTAL_AVAILABLE_MEMORY_NVX (in KB)
            int kb = glInt("glGetInteger", 0x9048);
            if (kb > 0) return kb / 1024;
        } catch (Throwable ignored) {}
        try {
            if (Gdx.gl == null) return 0;
            // GL_ATI_meminfo: 0x87FC returns {vbo free, texture free, renderbuffer free, total} in KB
            java.nio.IntBuffer buf = com.badlogic.gdx.utils.BufferUtils.newIntBuffer(4);
            Gdx.gl.glGetIntegerv(0x87FC, buf);
            buf.position(0);
            int kb = buf.get(0);
            if (kb > 0) return kb / 1024;
        } catch (Throwable ignored) {}
        return 0;
    }

    private static void detectVendorRuntimes() {
        vendorRuntimeFound.clear();
        String sysRoot = System.getenv("SystemRoot");
        if (sysRoot == null || sysRoot.isEmpty()) sysRoot = "C:/Windows";
        File[] dirs = { new File("."), new File(System.getProperty("user.dir", ".")), new File(sysRoot + "/System32") };
        String[] dlls = { "nvngx_dlss.dll", "nvngx_dlssg.dll", "nvngx_dlssd.dll", "amd_fidelityfx_dx12.dll", "libxess.dll", "libxess_dx11.dll" };
        for (String name : dlls) {
            for (File d : dirs) {
                try {
                    if (new File(d, name).isFile()) { vendorRuntimeFound.add(name); break; }
                } catch (Throwable ignored) {}
            }
        }
    }

    private static void detectVulkan() {
        try {
            if (PlatformHost.get() != null && PlatformHost.get().isMobile()) {
                vulkanRuntimePresent = new File("/system/lib64/libvulkan.so").exists() || new File("/system/lib/libvulkan.so").exists();
                return;
            }
            String sr = System.getenv("SystemRoot");
            if (sr == null || sr.isEmpty()) sr = "C:/Windows";
            vulkanRuntimePresent = new File(sr + "/System32/vulkan-1.dll").exists() || new File("/usr/lib/x86_64-linux-gnu/libvulkan.so.1").exists();
        } catch (Throwable ignored) {}
    }

    public static String shortGpu() {
        String r = GpuCaps.renderer;
        if (r == null || r.isEmpty() || "尚未检测".equals(r)) return "尚未检测";
        r = r.replace("(R)", "").replace("(TM)", "").replace("Corporation", "").replace("/PCIe/SSE2", "").replace("/PCIe/SSE", "");
        return r.replaceAll("\\s+", " ").trim();
    }

    /** 系统信息 card lines (processor / GPU / driver / VRAM / RAM / OS / display / Java). */
    public static String[] systemLines() {
        String vram = vramMb > 0 ? (vramMb >= 1024 ? String.format(Locale.US, "%.1f GB", vramMb / 1024f) : vramMb + " MB") : "未知（驱动未暴露）";
        String ram = ramMb > 0 ? String.format(Locale.US, "%.1f GB", ramMb / 1024f) : "未知";
        return new String[] {
                "处理器：" + cpuName + "  ·  " + cpuCores + " 线程",
                "显卡型号：" + shortGpu(),
                "显卡驱动 / GL：" + GpuCaps.shorten(GpuCaps.glVersion == null || GpuCaps.glVersion.isEmpty() ? "未获取" : GpuCaps.glVersion, 34),
                "显存：" + vram + "  ·  最大纹理 " + (maxTextureSize > 0 ? maxTextureSize + "px" : "未知"),
                "系统内存：" + ram + "  ·  Java " + javaVersion + " (" + arch + ")",
                "系统版本：" + osName + " " + osVersion,
                "显示输出：" + displayInfo
        };
    }

    /** Honest vendor SDK integration status. */
    public static String sdkStatusLine() {
        StringBuilder sb = new StringBuilder("厂商 SDK：未集成（DLSS / FSR / XeSS 使用内置同风格空间重建）");
        if (vendorRuntimeFound.isEmpty()) sb.append("\n运行库：未发现 nvngx / fidelityfx / libxess 运行库");
        else sb.append("\n运行库：发现 ").append(join(vendorRuntimeFound));
        sb.append("  ·  Vulkan 运行库：").append(vulkanRuntimePresent ? "已找到" : "未找到");
        return sb.toString();
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) { if (i > 0) sb.append("、"); sb.append(list.get(i)); }
        return sb.toString();
    }
}