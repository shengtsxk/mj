package inkrealm.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import java.util.regex.Pattern;

/**
 * Detects the active GPU vendor / renderer at runtime and decides which vendor upscalers
 * (DLSS / FSR / XeSS) and frame-generation tiers are actually available on this machine.
 *
 * <p>Only features that are genuinely detected are advertised to the settings UI: DLSS needs an
 * NVIDIA RTX card (frame generation additionally needs RTX 40/50), FSR needs an AMD Radeon GPU
 * (frame generation additionally needs RX 7000/9000), XeSS needs an Intel Arc GPU (frame
 * generation additionally needs Arc B / Battlemage). Software renderers advertise nothing.</p>
 */
public final class GpuCaps {
    public static final int UP_AUTO = 0, UP_DLSS = 1, UP_FSR = 2, UP_XEESS = 3, UP_OFF = 4;
    public static final int RT_OFF = 0, RT_AUTO = 1, RT_FORCE = 2;

    public static String vendor = "尚未检测";
    public static String renderer = "尚未检测";
    public static String glVersion = "";
    public static boolean nvidia, amd, intel, apple, software, rtFeature, dlssCapable, xessCapable, fsrCapable;
    /** True only when the detected GPU family supports vendor frame generation (DLSS 3 / FSR 3 / XeSS 2). */
    public static boolean frameGenCapable = false;
    public static String frameGenLabel = "";
    public static int recommendedUpscaler = UP_OFF;
    public static boolean detected = false;

    private GpuCaps() {}

    public static synchronized void detect() {
        detected = true;
        String v = "", r = "", ver = "";
        try {
            if (Gdx.gl != null) {
                v = safe(Gdx.gl.glGetString(GL20.GL_VENDOR));
                r = safe(Gdx.gl.glGetString(GL20.GL_RENDERER));
                ver = safe(Gdx.gl.glGetString(GL20.GL_VERSION));
            }
        } catch (Throwable ignored) {}
        vendor = v.isEmpty() ? "未知厂商" : v;
        renderer = r.isEmpty() ? "未知渲染器" : r;
        glVersion = ver;
        String all = (vendor + " " + renderer).toLowerCase();
        String norm = all.replaceAll("[^a-z0-9]+", " ").replaceAll("\\b(tm|r)\\b", " ").replaceAll("\\s+", " ").trim();
        software = all.contains("llvmpipe") || all.contains("swiftshader") || all.contains("softpipe")
                || all.contains("software") || all.contains("mesa offscreen");
        nvidia = all.contains("nvidia") || all.contains("geforce") || all.contains("quadro");
        amd = all.contains("amd") || all.contains("radeon") || all.contains("advanced micro devices");
        intel = all.contains("intel");
        apple = all.contains("apple");

        // ---- NVIDIA: DLSS on RTX, DLSS 3 frame generation on RTX 40/50 series
        dlssCapable = nvidia && !software && Pattern.compile("\\brtx\\b").matcher(norm).find();
        int rtxModel = dlssCapable ? numberAfter(norm, norm.indexOf("rtx") + 3) : 0;
        boolean rtx40 = dlssCapable && rtxModel >= 40;

        // ---- AMD: FSR on any Radeon, FSR 3 frame generation on RX 7000/9000
        fsrCapable = amd && !software;
        int rxModel = 0;
        if (fsrCapable) {
            int ri = norm.indexOf(" rx");
            if (ri >= 0) rxModel = numberAfter(norm, ri + 3);
        }
        boolean rx7000 = fsrCapable && rxModel >= 7000;

        // ---- Intel: XeSS on Arc, XeSS 2 frame generation on Arc B (Battlemage)
        xessCapable = intel && !software && Pattern.compile("\\barc\\b").matcher(norm).find();
        boolean arcB = xessCapable && Pattern.compile("\\barc\\s*b\\s*\\d{3}\\b").matcher(norm).find();

        frameGenCapable = false;
        frameGenLabel = "";
        if (rtx40) { frameGenCapable = true; frameGenLabel = "帧生成 · DLSS 3"; }
        else if (rx7000) { frameGenCapable = true; frameGenLabel = "帧生成 · FSR 3"; }
        else if (arcB) { frameGenCapable = true; frameGenLabel = "帧生成 · XeSS 2"; }

        if (dlssCapable) recommendedUpscaler = UP_DLSS;
        else if (xessCapable) recommendedUpscaler = UP_XEESS;
        else if (fsrCapable) recommendedUpscaler = UP_FSR;
        else recommendedUpscaler = UP_OFF;

        rtFeature = !software && (dlssCapable || xessCapable || rxModel >= 6000
                || all.contains("radeon pro") || rtxModel >= 20);
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }

    /** Reads the model number that directly follows a keyword (e.g. "rtx 4060" -> 4060, "rtx a4000" -> 0). */
    private static int numberAfter(String norm, int from) {
        int j = from;
        while (j < norm.length() && norm.charAt(j) == ' ') j++;
        if (j >= norm.length() || !Character.isDigit(norm.charAt(j))) return 0;
        int k = j;
        while (k < norm.length() && Character.isDigit(norm.charAt(k))) k++;
        try { return Integer.parseInt(norm.substring(j, k)); } catch (Throwable ignored) { return 0; }
    }

    /** Any vendor upscaler detected on this machine (controls whether the upscaler row is shown at all). */
    public static boolean anyUpscaler() { return dlssCapable || fsrCapable || xessCapable; }

    public static String label(int choice) {
        switch (choice) {
            case UP_DLSS: return "DLSS";
            case UP_FSR: return "FSR";
            case UP_XEESS: return "XeSS";
            case UP_OFF: return "关闭";
            default: return anyUpscaler() ? ("自动 → " + label(recommendedUpscaler)) : "自动检测";
        }
    }

    public static String strategyName(int effective) {
        switch (effective) {
            case UP_DLSS: return "DLSS 风格（空间重建）";
            case UP_FSR: return "FSR 风格（空间超分）";
            case UP_XEESS: return "XeSS 风格（空间重建）";
            default: return "关闭（原生渲染）";
        }
    }

    /** Resolve the actually used upscaler (1 DLSS-style, 2 FSR-style, 3 XeSS-style, 0 off). */
    public static int effectiveUpscaler(GameSettings s) {
        if (s == null) return 0;
        int want = s.upscaler;
        if (want == UP_OFF) return 0;
        if (want == UP_AUTO) return anyUpscaler() ? recommendedUpscaler : 0;
        if (want == UP_DLSS) return dlssCapable ? UP_DLSS : fallback();
        if (want == UP_XEESS) return xessCapable ? UP_XEESS : fallback();
        if (want == UP_FSR) return fsrCapable ? UP_FSR : fallback();
        return 0;
    }

    private static int fallback() { return anyUpscaler() ? recommendedUpscaler : 0; }

    /** Frame generation is only effective when the hardware tier supports it AND the user enabled it. */
    public static boolean effectiveFrameGen(GameSettings s) {
        return s != null && s.frameGen && frameGenCapable;
    }

    public static boolean effectiveGpuRt(GameSettings s) {
        if (s == null) return false;
        if (s.gpuRtChoice == RT_FORCE) return true;
        if (s.gpuRtChoice == RT_AUTO) return rtFeature;
        return false;
    }

    public static String summary() {
        String up;
        if (dlssCapable) up = "已检测到 DLSS";
        else if (xessCapable) up = "已检测到 XeSS";
        else if (fsrCapable) up = "已检测到 FSR";
        else up = "未检测到 DLSS / FSR / XeSS";
        String fg = frameGenCapable ? frameGenLabel.replace("帧生成 · ", "") + " 可用" : "未检测到支持硬件";
        String rt = rtFeature ? "支持 · 自动启用高步数" : "未检测到 · 自动模式关闭";
        return "显卡厂商：" + shorten(vendor, 22)
                + "\n渲染器：" + shorten(renderer, 24)
                + "\n超分硬件：" + up
                + "\n帧生成：" + fg + (software ? "  ·  软件渲染" : "")
                + "\n显卡光追：" + rt;
    }

    public static String activeSummary(GameSettings s) {
        int up = effectiveUpscaler(s);
        String fallback = "";
        if (s != null && s.upscaler != UP_AUTO && s.upscaler != UP_OFF && up != s.upscaler) {
            fallback = "（未检测到 " + label(s.upscaler) + "，改用 " + (up == 0 ? "原生" : label(up)) + "）";
        }
        return "生效：" + strategyName(up) + fallback
                + "\n帧生成：" + (effectiveFrameGen(s) ? "已开启（插帧补间）" : "关闭")
                + "  ·  显卡光追：" + (effectiveGpuRt(s) ? "高步数" : "关");
    }

    public static String shorten(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}