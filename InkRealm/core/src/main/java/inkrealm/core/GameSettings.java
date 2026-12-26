package inkrealm.core;

import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonWriter;
import inkrealm.core.mods.ModLoader;

/** Persistent player settings shared by menus and gameplay. */
public class GameSettings {
    public static final int[][] RESOLUTIONS = {{1280, 720}, {1600, 900}, {1920, 1080}, {2560, 1440}, {3840, 2160}, {0, 0}};
    public static final String[] DISPLAY_MODE_NAMES = {"窗口", "无边框窗口", "独占全屏", "全屏"};
    public static final String[] RESOLUTION_NAMES = {"1280×720", "1600×900", "1920×1080", "2560×1440", "3840×2160", "跟随显示器"};
    public static final String[] DISPLAY_NAMES = {"窗口", "无边框窗口", "独占全屏", "全屏"};
    public static final String[] UPSCALER_NAMES = {"自动检测", "DLSS", "FSR", "XeSS", "关闭"};
    public static final String[] AA_NAMES = {"关闭", "FXAA", "FXAA 极致", "电影级 · FXAA+锐化"};
    public static final String[] TEX_NAMES = {"低 · 近邻采样", "中 · 双线性", "高 · 4× 各向异性", "影视级 · 16× 各向异性"};
    public static final String[] SHADOW_NAMES = {"低 · 快速", "中 · 标准", "高 · 细腻", "影视级 · 多重步进"};
    public static final String[] POST_NAMES = {"关闭", "标准", "高", "影视级"};
    public static final String[] BLUR_NAMES = {"关闭", "标准", "强"};
    public static final String[] WIND_NAMES = {"无风", "微风", "清风", "大风"};
    public static final String[] PARTICLE_NAMES = {"关闭", "少", "标准", "多"};
    public static final String[] GPU_RT_NAMES = {"关闭", "自动检测", "强制开启"};
    public static final String[] PRESET_NAMES = {"低 · 流畅优先", "中 · 均衡", "高 · 光追全开", "影视级 · 全特效"};

    public int viewDistance = 7;
    public float renderScale = 0.9f;
    public int rtMode = 1;            // 游戏自带水墨光追：0 off, 1 standard, 2 ultra
    public int gpuRtChoice = 1;       // 显卡光追特性：0 off, 1 auto detect, 2 force on
    public float rtStrength = 1.35f;   // 光追强度 0..2.0（1.9.0 上限放大）
    public float inkStrength = 0.82f;
    public int fov = 72;
    public int maxFps = 120;          // 0 = unlimited
    public boolean vsync = true;
    public int aaMode = 1;            // 0 off, 1 FXAA, 2 FXAA ultra, 3 FXAA + sharpen
    public int textureQuality = 2;    // 0 nearest, 1 bilinear, 2 bilinear + 4x aniso, 3 bilinear + 16x aniso
    public int shadowQuality = 2;     // 0 fast .. 3 cinematic (ray steps / AO samples / volumetric rays)
    public int postQuality = 2;       // 0 off, 1 standard, 2 high, 3 cinematic (bloom, grain, vignette)
    public int motionBlur = 0;        // 0 off, 1 standard, 2 strong (camera motion blur)
    public int superSample = 25;      // 0..100 超采样清晰度 (reconstruction sharpen strength)
    public int windLevel = 2;         // 0 none, 1 breeze, 2 fresh, 3 gale (clouds, rain, water)
    public int particleDensity = 2;   // 0 off, 1 low, 2 normal, 3 high
    public boolean thirdPerson = false; // F5 第三人称（显示人物建模）
    public int upscaler = 0;          // 0 auto, 1 DLSS-style, 2 FSR-style, 3 XeSS-style, 4 off
    public boolean frameGen = false;  // vendor frame generation (only exposed when GpuCaps.frameGenCapable)
    public int qualityPreset = 1;     // 0 smooth, 1 balanced, 2 high, 3 ultra
    public int displayMode = 0;       // 0 windowed, 1 borderless window, 2 exclusive fullscreen, 3 fullscreen
    public int renderBackend = 0;     // 0 auto, 1 OpenGL, 2 Vulkan, 3 DirectX 11, 4 DirectX 12
    public int resIndex = 0;          // index into RESOLUTIONS, last = follow monitor
    public float sensitivity = 1.0f;
    public boolean invertY = true; // 1.9.1 安卓默认开启 Y 轴翻转（桌面可在设置里关闭）
    public float touchSensitivity = 1.0f;
    public float masterVolume = 0.8f;
    public float musicVolume = 0.65f;
    public float sfxVolume = 0.85f;
    public float voiceVolume = 0.9f;
    public boolean showFps = false;
    public boolean smoothCamera = true;
    public boolean autoSave = true;
    public boolean particles = true;
    public boolean fullscreen = false; // legacy mirror of displayMode >= 2
    public boolean cinematicBloom = true; // 青绿氛围溢光（后处理泛光）
    public boolean autoLogin = true;      // 下次自动登录（本地设备令牌，启动即静默进入）
    public float uiScale = 1f;
    public String playerName = "";
    public String lastServer = "127.0.0.1:25570";
    public String lastLobby = "192.168.10.8:8790";   // 1.8.0 远程联机大厅：墨境主服务器地址（InkMaster HTTP 端口）
    // 1.9.0 自动连服：记住上次进入的世界，进入联机大厅后自动刷新并直连
    public boolean autoConnect = true;
    public String lastRoomId = "";
    public String lastRoomName = "";
    // ---- 1.9.1 云层与细节设置（参照截图：云品质/云层距离/天气半径/可视树叶/平滑光照/群系过渡/实体渲染/实体阴影/晕影/区块淡入/Mipmap）
    public static final String[] CLOUD_NAMES = {"低 · 平面云", "中 · 体积云", "高 · 写实云", "影视级 · 超写实云"};
    public static final String[] MIPMAP_NAMES = {"关闭", "2×", "4×", "8×", "16× 各向异性"};
    public int cloudQuality = 2;
    public int cloudDistance = 128;
    public int weatherRadius = 64;
    public boolean translucentLeaves = true;
    public boolean smoothLighting = true;
    public int biomeBlend = 5;
    public int entityDistance = 100;
    public boolean entityShadows = true;
    public boolean vignette = true;
    public float chunkFade = 0.75f;
    public int mipmapLevel = 3;
    public int cloudLayer2 = 1; // 第二层高云
    public float bloomStrength = 1.25f;

    public void copyFrom(GameSettings o) {
        viewDistance = o.viewDistance; renderScale = o.renderScale; rtMode = o.rtMode; gpuRtChoice = o.gpuRtChoice;
        rtStrength = o.rtStrength; inkStrength = o.inkStrength; fov = o.fov; maxFps = o.maxFps; vsync = o.vsync;
        aaMode = o.aaMode; upscaler = o.upscaler; frameGen = o.frameGen; qualityPreset = o.qualityPreset; displayMode = o.displayMode;
        textureQuality = o.textureQuality; shadowQuality = o.shadowQuality; postQuality = o.postQuality;
        motionBlur = o.motionBlur; superSample = o.superSample; windLevel = o.windLevel; particleDensity = o.particleDensity;
        thirdPerson = o.thirdPerson;
        renderBackend = o.renderBackend;
        resIndex = o.resIndex; sensitivity = o.sensitivity; invertY = o.invertY; touchSensitivity = o.touchSensitivity;
        masterVolume = o.masterVolume; musicVolume = o.musicVolume; sfxVolume = o.sfxVolume; voiceVolume = o.voiceVolume;
        showFps = o.showFps; smoothCamera = o.smoothCamera; autoSave = o.autoSave; particles = o.particles;
        fullscreen = o.fullscreen; cinematicBloom = o.cinematicBloom; autoLogin = o.autoLogin;
        uiScale = o.uiScale; playerName = o.playerName; lastServer = o.lastServer; lastLobby = o.lastLobby;
        autoConnect = o.autoConnect; lastRoomId = o.lastRoomId; lastRoomName = o.lastRoomName;
        cloudQuality = o.cloudQuality; cloudDistance = o.cloudDistance; weatherRadius = o.weatherRadius;
        translucentLeaves = o.translucentLeaves; smoothLighting = o.smoothLighting; biomeBlend = o.biomeBlend;
        entityDistance = o.entityDistance; entityShadows = o.entityShadows; vignette = o.vignette;
        chunkFade = o.chunkFade; mipmapLevel = o.mipmapLevel; cloudLayer2 = o.cloudLayer2; bloomStrength = o.bloomStrength;
    }

    public int resWidth() {
        if (resIndex < 0 || resIndex >= RESOLUTIONS.length) return 0;
        return RESOLUTIONS[resIndex][0];
    }

    public int resHeight() {
        if (resIndex < 0 || resIndex >= RESOLUTIONS.length) return 0;
        return RESOLUTIONS[resIndex][1];
    }

    public boolean isFullscreenMode() { return displayMode >= 2; }

    /** Apply a quality preset to the rendering related fields. */
    public void applyQualityPreset(int idx) {
        qualityPreset = Math.max(0, Math.min(3, idx));
        switch (qualityPreset) {
            case 0:
                renderScale = 0.65f; viewDistance = 5; rtMode = 0; aaMode = 1; inkStrength = 0.72f;
                textureQuality = 0; shadowQuality = 0; postQuality = 0; motionBlur = 0; superSample = 0;
                windLevel = 1; particleDensity = 1; cinematicBloom = false;
                break;
            case 1:
                renderScale = 0.90f; viewDistance = 7; rtMode = 1; aaMode = 1; inkStrength = 0.82f;
                textureQuality = 1; shadowQuality = 1; postQuality = 1; motionBlur = 0; superSample = 25;
                windLevel = 2; particleDensity = 2; cinematicBloom = true;
                break;
            case 2:
                renderScale = 0.95f; viewDistance = 9; rtMode = 2; aaMode = 1; inkStrength = 0.86f;
                textureQuality = 2; shadowQuality = 2; postQuality = 2; motionBlur = 1; superSample = 25;
                windLevel = 2; particleDensity = 2; cinematicBloom = true;
                break;
            default:
                renderScale = 1.0f; viewDistance = 11; rtMode = 2; aaMode = 3; inkStrength = 0.90f;
                textureQuality = 3; shadowQuality = 3; postQuality = 3; motionBlur = 2; superSample = 40;
                windLevel = 3; particleDensity = 3; cinematicBloom = true;
                break;
        }
        fullscreen = displayMode >= 2;
    }

    public void normalize() {
        viewDistance = clamp(viewDistance, 3, 12);
        renderScale = Math.max(0.5f, Math.min(1.0f, renderScale));
        rtMode = clamp(rtMode, 0, 2);
        gpuRtChoice = clamp(gpuRtChoice, 0, 2);
        rtStrength = Math.max(0f, Math.min(2.0f, rtStrength));
        inkStrength = Math.max(0.3f, Math.min(1.0f, inkStrength));
        fov = clamp(fov, 60, 95);
        aaMode = clamp(aaMode, 0, 3);
        textureQuality = clamp(textureQuality, 0, 3);
        shadowQuality = clamp(shadowQuality, 0, 3);
        postQuality = clamp(postQuality, 0, 3);
        motionBlur = clamp(motionBlur, 0, 2);
        superSample = clamp(superSample, 0, 100);
        windLevel = clamp(windLevel, 0, 3);
        particleDensity = clamp(particleDensity, 0, 3);
        upscaler = clamp(upscaler, 0, 4);
        qualityPreset = clamp(qualityPreset, 0, 3);
        displayMode = clamp(displayMode, 0, 3);
        renderBackend = clamp(renderBackend, 0, 4);
        resIndex = clamp(resIndex, 0, RESOLUTIONS.length - 1);
        cloudQuality = clamp(cloudQuality, 0, 3);
        cloudDistance = clamp(cloudDistance, 32, 256);
        weatherRadius = clamp(weatherRadius, 16, 128);
        biomeBlend = clamp(biomeBlend, 1, 16);
        entityDistance = clamp(entityDistance, 50, 150);
        chunkFade = Math.max(0f, Math.min(2f, chunkFade));
        mipmapLevel = clamp(mipmapLevel, 0, 4);
        cloudLayer2 = clamp(cloudLayer2, 0, 1);
        bloomStrength = Math.max(0.6f, Math.min(2f, bloomStrength));
        if (uiScale <= 0) uiScale = 1f;
        fullscreen = displayMode >= 2;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public void applyAudio() {
        if (Assets.audio != null) Assets.audio.applyVolumes(this);
    }

    public void save() {
        try {
            Json j = new Json();
            j.setOutputType(JsonWriter.OutputType.json);
            ModLoader.ensureDir(PlatformHost.get().dataFile("config"));
            PlatformHost.get().dataFile("config/settings.json").writeString(j.prettyPrint(this), false, "UTF-8");
        } catch (Throwable ignored) {}
    }

    public static GameSettings load() {
        try {
            if (PlatformHost.get().dataFile("config/settings.json").exists()) {
                Json j = new Json();
                GameSettings s = j.fromJson(GameSettings.class, PlatformHost.get().dataFile("config/settings.json").readString("UTF-8"));
                if (s != null) {
                    if (s.fullscreen && s.displayMode == 0) s.displayMode = 3; // migrate 1.1.0 fullscreen flag
                    s.normalize();
                    return s;
                }
            }
        } catch (Throwable ignored) {}
        return new GameSettings();
    }
}