package inkrealm.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.Assets;
import inkrealm.core.GameSettings;
import inkrealm.core.GpuCaps;
import inkrealm.core.PlatformHost;
import inkrealm.core.SystemInfo;

/**
 * Dark, two-column "label above value" settings panel (modelled after the reference 画面设置 screen).
 * Four tabs: 画面设置 / 光追·光影 / 超分·后端 / 操作·系统. Every control is wired to a real renderer or engine option
 * and takes effect immediately (saved to config/settings.json on each change).
 */
public class SettingsPanel extends StackHolder {
    public static final float PANEL_W = 1120f, PANEL_H = 600f;
    private static final float COL_W = 500f;
    private final GameSettings s;
    private final Runnable onChange, onClose;
    private int tab = 0;

    private InkSlider renderScale, viewDist, inkStrength, rtStrength, superSample, sens, volMaster, volMusic, volSfx, volVoice;
    private InkToggle particles, smoothCam, vsync, invertY, showFps, autoSave, autoLogin, frameGen;
    private java.util.List<Integer> upVals;
    private InkCycle quality, displayMode, resolution, upscaler, aaMode, rtMode, gpuRt, fps, uiScale, renderBackend,
            textureQuality, shadowQuality, postQuality, motionBlur, particleDensity, windLevel, shaderPackCycle, resourcePackCycle;
    private Label backendNote;
    private static final int[] FPS_VALUES = {30, 60, 90, 120, 144, 0};
    private static final float[] UI_SCALES = {1.0f, 0.9f, 0.8f};
    private static final String[] TAB_NAMES = {"画面设置", "光追 · 光影", "云与细节", "超分 · 后端", "操作 · 系统"};
    private static final String[] TAB_TITLES = {"画面设置", "光线追踪与光影", "云层、天气与细节", "超分辨率与渲染后端", "操作、界面与系统"};

    public SettingsPanel(final GameSettings s, final Runnable onChange, final Runnable onClose) {
        this.s = s; this.onChange = onChange; this.onClose = onClose;
        background(InkUI.patch28, new Color(0.045f, 0.058f, 0.062f, 0.90f), 1f);
        setSize(PANEL_W, PANEL_H);
        build();
    }

    private void changed() {
        s.normalize();
        s.save();
        if (onChange != null) onChange.run();
    }

    private void applyDisplay() {
        try {
            if (PlatformHost.get() == null || PlatformHost.get().isMobile()) return;
            int m = s.displayMode;
            int w = m == 3 ? 0 : s.resWidth();
            int h = m == 3 ? 0 : s.resHeight();
            PlatformHost.get().setDisplay(m, w, h);
        } catch (Throwable ignored) {}
    }

    private void switchTab(final int idx) {
        Gdx.app.postRunnable(new Runnable() {
            @Override public void run() { tab = idx; build(); }
        });
    }

    private InkCycle cycle(String label, String[] options, int index, InkUI.IntListener l) {
        InkCycle c = new InkCycle(label, options, index, COL_W, l);
        c.dark = true;
        return c;
    }
    private InkSlider slider(String label, float min, float max, float step, float value, InkUI.FloatListener l) {
        InkSlider sl = new InkSlider(label, min, max, step, value, COL_W, l);
        sl.dark = true;
        return sl;
    }
    private InkToggle toggle(String label, boolean value, InkUI.BoolListener l) {
        InkToggle t = new InkToggle(label, value, COL_W, l);
        t.dark = true;
        return t;
    }

    private void add(Table col, com.badlogic.gdx.scenes.scene2d.Actor a, float h) {
        col.add(a).width(COL_W).height(h).left().padBottom(3).row();
    }

    private Label line(String text, com.badlogic.gdx.graphics.Color color, int size) {
        Label l = InkUI.label(text, size >= 24 ? Assets.t24 : Assets.body(size), color);
        l.setWrap(true);
        l.setAlignment(Align.left);
        return l;
    }

    private StackHolder card(String title, String[] lines, float height) {
        StackHolder c = new StackHolder();
        c.background(InkUI.patch28, new Color(0.30f, 0.36f, 0.38f, 1f), 0.34f);
        Table ct = new Table();
        ct.top().left().pad(12, 16, 10, 16);
        ct.add(InkUI.label(title, Assets.t24, InkUI.TEXT_LIGHT)).left().padBottom(6).colspan(2).row();
        for (String ln : lines) {
            if (ln == null) continue;
            if (ln.startsWith("## ")) {
                ct.add(InkUI.label(ln.substring(3), Assets.body(16), InkUI.CELADON_BRIGHT)).left().padTop(4).padBottom(2).row();
            } else {
                ct.add(line(ln, InkUI.TEXT_LIGHT_MUTED, 15)).width(COL_W - 36f).left().padBottom(2).row();
            }
        }
        c.content(ct);
        return c;
    }

    private void build() {
        final Table root = new Table();
        root.top().left();
        root.pad(12, 34, 10, 34);

        // ============ title bar (画面设置 + thin rule)
        Table titleRow = new Table();
        titleRow.add(InkUI.label(TAB_TITLES[tab], Assets.t46, InkUI.TEXT_LIGHT)).left().expandX().left();
        titleRow.add(InkUI.label("更改即时生效并自动保存  ·  " + GpuCaps.label(GpuCaps.recommendedUpscaler), Assets.b14, InkUI.TEXT_LIGHT_MUTED)).right();
        root.add(titleRow).width(PANEL_W - 68f).left().padBottom(2).row();
        Image rule = new Image(InkUI.whiteRegion);
        rule.setColor(1f, 1f, 1f, 0.42f);
        root.add(rule).width(PANEL_W - 68f).height(1.2f).padBottom(8).row();

        // ============ tab bar
        Table tabBar = new Table();
        tabBar.left();
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int idx = i;
            boolean active = i == tab;
            InkButton b = new InkButton(TAB_NAMES[i], active ? InkButton.PRIMARY : InkButton.INK, 20, true, 162, 34, new Runnable() {
                @Override public void run() { if (idx != tab) switchTab(idx); }
            });
            tabBar.add(b).width(162).height(34).padRight(8);
        }
        root.add(tabBar).width(PANEL_W - 68f).left().padBottom(4).row();

        // ============ tab body
        StackHolder bodyHost = new StackHolder();
        Table page = new Table();
        page.top().left().pad(4, 0, 2, 0);
        if (tab == 0) buildGraphicsPage(page);
        else if (tab == 1) buildRayPage(page);
        else if (tab == 2) buildDetailPage(page);
        else if (tab == 3) buildUpscalerPage(page);
        else buildSystemPage(page);
        bodyHost.content(page);
        root.add(bodyHost).width(PANEL_W - 68f).height(395f).top().row();

        // ============ footer
        Table footer = new Table();
        footer.add(InkUI.label(GameSettings.isMobilePlatform()
                ? "手机已启用轻量渲染管线：简化云层、关闭屏幕空间光追/泛光并自动调节渲染精度；画质等级会联动手机档位"
                : "提示：画质等级会联动下方全部画质选项；部分选项（DLSS / FSR / XeSS / 帧生成）仅在检测到对应显卡时出现", Assets.b14, InkUI.TEXT_LIGHT_MUTED)).left().expandX().left();
        InkButton reset = new InkButton("恢复默认", InkButton.INK, 20, true, 130, 40, new Runnable() {
            @Override public void run() {
                GameSettings d = GameSettings.defaultsForPlatform();
                s.copyFrom(d);
                s.normalize();
                s.save();
                inkrealm.core.Session.rememberByDefault = s.autoLogin;
                try { if (inkrealm.core.Session.loggedIn) inkrealm.core.Session.setRemember(s.autoLogin); } catch (Throwable ignored) {}
                applyDisplay();
                inkrealm.core.Assets.applyTextureQuality(s.textureQuality);
                if (onChange != null) onChange.run();
                refreshWidgets();
            }
        });
        InkButton done = new InkButton("完 成", InkButton.PRIMARY, 22, true, 150, 40, new Runnable() {
            @Override public void run() { s.save(); if (onClose != null) onClose.run(); }
        });
        footer.add(reset).width(130).height(40).padRight(10);
        footer.add(done).width(150).height(40);
        root.add(footer).width(PANEL_W - 68f).padTop(2).growX();

        content(root);
    }

    private Table column(String head) {
        Table c = new Table();
        c.top().left();
        c.add(InkUI.label(head, Assets.t24, InkUI.TEXT_LIGHT)).left().padBottom(4).row();
        return c;
    }

    // ======================================================= tab 0: 画面设置（参考截图同款两列标签+值）
    private void buildGraphicsPage(Table page) {
        Table left = column("基础画面");
        quality = cycle("画质等级", GameSettings.PRESET_NAMES, s.qualityPreset, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.applyQualityPreset(i);
                inkrealm.core.Assets.applyTextureQuality(s.textureQuality);
                try { Gdx.graphics.setVSync(s.vsync); Gdx.graphics.setForegroundFPS(s.maxFps); } catch (Throwable ignored) {}
                SettingsPanel.this.changed();
                refreshWidgets();
            }
        });
        add(left, quality, 50);

        displayMode = cycle("显示模式", GameSettings.DISPLAY_MODE_NAMES, s.displayMode, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.displayMode = i;
                s.fullscreen = i >= 2;
                SettingsPanel.this.changed();
                applyDisplay();
            }
        });
        add(left, displayMode, 50);

        resolution = cycle("显示分辨率", GameSettings.RESOLUTION_NAMES, s.resIndex, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.resIndex = i;
                SettingsPanel.this.changed();
                if (s.displayMode != 3) applyDisplay();
            }
        });
        add(left, resolution, 50);

        superSample = slider("超采样清晰度", 0f, 100f, 1f, s.superSample, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.superSample = Math.round(v); SettingsPanel.this.changed(); }
        });
        add(left, superSample, 50);

        float vdMax = GameSettings.isMobilePlatform() ? 6f : 64f;
        viewDist = slider(GameSettings.isMobilePlatform() ? "视野距离" : "视野距离（最高64）", 3f, vdMax, 1f, Math.min(s.viewDistance, vdMax), new InkUI.FloatListener() {
            @Override public void changed(float v) { s.viewDistance = Math.round(v); SettingsPanel.this.changed(); }
        });
        viewDist.suffix = " 区块";
        add(left, viewDist, 50);

        aaMode = cycle("抗锯齿", GameSettings.AA_NAMES, s.aaMode, new InkUI.IntListener() {
            @Override public void changed(int i) { s.aaMode = i; SettingsPanel.this.changed(); }
        });
        add(left, aaMode, 50);

        inkStrength = slider("水墨笔意", 0.3f, 1.0f, 0.05f, s.inkStrength, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.inkStrength = v; SettingsPanel.this.changed(); }
        });
        inkStrength.suffix = "%";
        add(left, inkStrength, 50);

        Table right = column("材质 · 光影 · 特效");
        textureQuality = cycle("贴图质量", GameSettings.TEX_NAMES, s.textureQuality, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.textureQuality = i;
                inkrealm.core.Assets.applyTextureQuality(i);
                SettingsPanel.this.changed();
            }
        });
        add(right, textureQuality, 50);

        shadowQuality = cycle("阴影质量", GameSettings.SHADOW_NAMES, s.shadowQuality, new InkUI.IntListener() {
            @Override public void changed(int i) { s.shadowQuality = i; SettingsPanel.this.changed(); }
        });
        add(right, shadowQuality, 50);

        postQuality = cycle("后期处理", GameSettings.POST_NAMES, s.postQuality, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.postQuality = i;
                s.cinematicBloom = i >= 1;
                SettingsPanel.this.changed();
            }
        });
        add(right, postQuality, 50);

        motionBlur = cycle("动态模糊", GameSettings.BLUR_NAMES, s.motionBlur, new InkUI.IntListener() {
            @Override public void changed(int i) { s.motionBlur = i; SettingsPanel.this.changed(); }
        });
        add(right, motionBlur, 50);

        renderScale = slider("渲染精度", 0.5f, 1.0f, 0.05f, s.renderScale, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.renderScale = v; SettingsPanel.this.changed(); }
        });
        renderScale.suffix = "%";
        add(right, renderScale, 50);

        particleDensity = cycle("粒子密度", GameSettings.PARTICLE_NAMES, s.particleDensity, new InkUI.IntListener() {
            @Override public void changed(int i) { s.particleDensity = i; SettingsPanel.this.changed(); }
        });
        add(right, particleDensity, 50);

        windLevel = cycle("环境风力", GameSettings.WIND_NAMES, s.windLevel, new InkUI.IntListener() {
            @Override public void changed(int i) { s.windLevel = i; SettingsPanel.this.changed(); }
        });
        add(right, windLevel, 50);

        page.add(left).width(COL_W).top().padRight(28);
        page.add(right).width(COL_W).top();
    }

    // ======================================================= tab 1: 光追 · 光影
    private void buildRayPage(Table page) {
        Table left = column("光线追踪");
        rtMode = cycle("游戏内置光追", new String[]{"关闭", "标准 · 实时阴影与体积光", "极致 · 多次步进 + 浓墨描边"}, s.rtMode, new InkUI.IntListener() {
            @Override public void changed(int i) { s.rtMode = i; SettingsPanel.this.changed(); }
        });
        add(left, rtMode, 50);

        gpuRt = cycle("显卡光追特性", GameSettings.GPU_RT_NAMES, s.gpuRtChoice, new InkUI.IntListener() {
            @Override public void changed(int i) { s.gpuRtChoice = i; SettingsPanel.this.changed(); refreshWidgets(); }
        });
        add(left, gpuRt, 50);

        rtStrength = slider("全景光线追踪强度", 0.2f, 2.0f, 0.05f, s.rtStrength, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.rtStrength = v; SettingsPanel.this.changed(); }
        });
        rtStrength.suffix = "%";
        add(left, rtStrength, 50);

        Table right = column("显卡检测与光影说明");
        StackHolder gpuCard = card("显卡自动检测", new String[]{
                GpuCaps.summary().replace("\n", "  ·  "),
                "— " + GpuCaps.activeSummary(s).split("\n")[0]
        }, 150);
        right.add(gpuCard).width(COL_W).height(134).padBottom(10).row();
        StackHolder note = card("光影系统说明", new String[]{
                "· 游戏内置光追：屏幕空间光线步进，负责接触阴影、环境光遮蔽与体积光；",
                "· 显卡光追特性：在检测到 RT 特性时叠加更高步数与双层体积光（不依赖 DXR/Vulkan）；",
                "· 强度联动：全景光线追踪强度同时改变内置光追与显卡光追的混合比例；",
                "· 阴影质量（画面设置页）控制步进数、AO 采样数与体积光光线数；",
                "· 后期处理控制溢光强度、胶片颗粒与暗角（关闭 = 无溢光/无颗粒/无暗角）。"
        }, 220);
        right.add(note).width(COL_W).height(226).row();

        page.add(left).width(COL_W).top().padRight(28);
        page.add(right).width(COL_W).top();
    }

    // ======================================================= tab 2: 超分 · 后端 · 配置检测
    /** 1.9.1: 按参考截图新增的云层/天气/细节设置页（真实驱动渲染选项并持久化）。 */
    private void buildDetailPage(Table page) {
        Table left = column("天空 · 云层 · 天气");
        add(left, cycle("云品质", GameSettings.CLOUD_NAMES, s.cloudQuality, new InkUI.IntListener() {
            @Override public void changed(int i) { s.cloudQuality = i; SettingsPanel.this.changed(); }
        }), 50);
        add(left, slider("云层距离（区块）", 32f, 256f, 16f, s.cloudDistance, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.cloudDistance = Math.round(v); SettingsPanel.this.changed(); }
        }), 50);
        add(left, toggle("双层高云", s.cloudLayer2 != 0, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.cloudLayer2 = v ? 1 : 0; SettingsPanel.this.changed(); }
        }), 50);
        add(left, slider("天气效果半径", 16f, 128f, 8f, s.weatherRadius, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.weatherRadius = Math.round(v); SettingsPanel.this.changed(); }
        }), 50);
        add(left, toggle("可视树叶（半透）", s.translucentLeaves, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.translucentLeaves = v; SettingsPanel.this.changed(); }
        }), 50);
        add(left, toggle("平滑光照", s.smoothLighting, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.smoothLighting = v; SettingsPanel.this.changed(); }
        }), 50);
        add(left, slider("群系过渡距离（格）", 1f, 16f, 1f, s.biomeBlend, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.biomeBlend = Math.round(v); SettingsPanel.this.changed(); }
        }), 50);

        Table right = column("实体 · 画面细节");
        add(right, slider("实体渲染距离", 50f, 150f, 5f, s.entityDistance, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.entityDistance = Math.round(v); SettingsPanel.this.changed(); }
        }), 50);
        add(right, toggle("实体阴影", s.entityShadows, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.entityShadows = v; SettingsPanel.this.changed(); }
        }), 50);
        add(right, toggle("显示晕影", s.vignette, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.vignette = v; SettingsPanel.this.changed(); }
        }), 50);
        add(right, slider("区块淡入时长（秒）", 0.05f, 2f, 0.05f, s.chunkFade, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.chunkFade = v; SettingsPanel.this.changed(); }
        }), 50);
        add(right, cycle("Mipmap 级别", GameSettings.MIPMAP_NAMES, s.mipmapLevel, new InkUI.IntListener() {
            @Override public void changed(int i) { s.mipmapLevel = i; SettingsPanel.this.changed(); }
        }), 50);
        add(right, slider("高光溢光强度", 0.6f, 2.0f, 0.05f, s.bloomStrength, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.bloomStrength = v; SettingsPanel.this.changed(); }
        }), 50);
        Label note = line("影视级写实渲染：金色体积光、双层体积云、晚霞彩虹与雪山大气透视会随云品质/天气半径联动；真光追强度在「光追 · 光影」页调节。", InkUI.TEXT_LIGHT_MUTED, 14);
        right.add(note).width(COL_W).left().padTop(4).row();

        page.add(left).width(COL_W).top().padRight(28);
        page.add(right).width(COL_W).top();
    }

    private void buildUpscalerPage(Table page) {
        Table left = column("超分与后端");
        if (GpuCaps.anyUpscaler()) {
            java.util.List<String> upNames = new java.util.ArrayList<String>();
            upVals = new java.util.ArrayList<Integer>();
            upNames.add("自动检测 → " + GpuCaps.label(GpuCaps.recommendedUpscaler)); upVals.add(Integer.valueOf(GpuCaps.UP_AUTO));
            if (GpuCaps.dlssCapable) { upNames.add("DLSS · NVIDIA RTX"); upVals.add(Integer.valueOf(GpuCaps.UP_DLSS)); }
            if (GpuCaps.fsrCapable) { upNames.add("FSR · AMD Radeon"); upVals.add(Integer.valueOf(GpuCaps.UP_FSR)); }
            if (GpuCaps.xessCapable) { upNames.add("XeSS · Intel Arc"); upVals.add(Integer.valueOf(GpuCaps.UP_XEESS)); }
            upNames.add("关闭 · 原生渲染"); upVals.add(Integer.valueOf(GpuCaps.UP_OFF));
            int upIdx = upVals.indexOf(Integer.valueOf(s.upscaler));
            if (upIdx < 0) upIdx = 0;
            upscaler = cycle("超分辨率采样", upNames.toArray(new String[0]), upIdx, new InkUI.IntListener() {
                @Override public void changed(int i) { s.upscaler = upVals.get(i).intValue(); SettingsPanel.this.changed(); refreshWidgets(); }
            });
            add(left, upscaler, 50);
            if (GpuCaps.frameGenCapable) {
                frameGen = toggle(GpuCaps.frameGenLabel + "（插帧补间）", s.frameGen, new InkUI.BoolListener() {
                    @Override public void changed(boolean v) { s.frameGen = v; SettingsPanel.this.changed(); refreshWidgets(); }
                });
                add(left, frameGen, 50);
            } else frameGen = null;
        } else {
            upscaler = null; upVals = null; frameGen = null;
            left.add(line("未检测到 DLSS / FSR / XeSS 显卡 · 超分与帧生成入口已隐藏", InkUI.TEXT_LIGHT_MUTED, 15)).width(COL_W).left().padBottom(8).row();
        }

        renderBackend = cycle("渲染后端", inkrealm.core.RenderBackend.CYCLE_NAMES, s.renderBackend, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.renderBackend = i;
                inkrealm.core.RenderBackend.init(i);
                if (backendNote != null) backendNote.setText(inkrealm.core.RenderBackend.note);
                SettingsPanel.this.changed();
            }
        });
        add(left, renderBackend, 50);
        backendNote = line(inkrealm.core.RenderBackend.note, InkUI.TEXT_LIGHT_MUTED, 15);
        left.add(backendNote).width(COL_W).left().padTop(2).padBottom(6).row();

        String sdk = SystemInfo.sdkStatusLine();
        StackHolder sdkCard = card("厂商超分 SDK 状态", sdk.split("\n"), 120);
        left.add(sdkCard).width(COL_W).height(112).row();

        Table right = column("配置检测");
        String[] sysLines = SystemInfo.systemLines();
        StackHolder sysCard = card("设备配置检测（实时读取）", sysLines, 250);
        right.add(sysCard).width(COL_W).height(238).padBottom(8).row();
        Table btnRow = new Table();
        InkButton rescan = new InkButton("重新检测配置", InkButton.CELADON, 20, true, 170, 38, new Runnable() {
            @Override public void run() {
                try { GpuCaps.detect(); SystemInfo.forceDetect(); } catch (Throwable ignored) {}
                Gdx.app.postRunnable(new Runnable() { @Override public void run() { build(); } });
            }
        });
        btnRow.add(rescan).width(170).height(38).left();
        btnRow.add(InkUI.label("  ·  " + GpuCaps.activeSummary(s).replace("\n", "  ·  "), Assets.b14, InkUI.TEXT_LIGHT_MUTED)).left().expandX().left();
        right.add(btnRow).width(COL_W).left().row();

        page.add(left).width(COL_W).top().padRight(28);
        page.add(right).width(COL_W).top();
    }

    // ======================================================= tab 3: 操作 · 系统
    private void buildSystemPage(Table page) {
        Table left = column("操作 · 声音");
        sens = slider("镜头灵敏度", 0.3f, 2.5f, 0.1f, s.sensitivity, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.sensitivity = v; SettingsPanel.this.changed(); }
        });
        add(left, sens, 50);
        volMaster = slider("主音量", 0f, 1f, 0.05f, s.masterVolume, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.masterVolume = v; SettingsPanel.this.changed(); }
        });
        volMaster.suffix = "%";
        add(left, volMaster, 50);
        volMusic = slider("配乐", 0f, 1f, 0.05f, s.musicVolume, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.musicVolume = v; SettingsPanel.this.changed(); }
        });
        volMusic.suffix = "%";
        add(left, volMusic, 50);
        volSfx = slider("音效", 0f, 1f, 0.05f, s.sfxVolume, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.sfxVolume = v; SettingsPanel.this.changed(); }
        });
        volSfx.suffix = "%";
        add(left, volSfx, 50);
        volVoice = slider("语音音量", 0f, 1f, 0.05f, s.voiceVolume, new InkUI.FloatListener() {
            @Override public void changed(float v) { s.voiceVolume = v; SettingsPanel.this.changed(); }
        });
        volVoice.suffix = "%";
        add(left, volVoice, 50);
        invertY = toggle("反转 Y 轴", s.invertY, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.invertY = v; SettingsPanel.this.changed(); }
        });
        add(left, invertY, 50);
        smoothCam = toggle("丝滑镜头阻尼", s.smoothCamera, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.smoothCamera = v; SettingsPanel.this.changed(); }
        });
        add(left, smoothCam, 50);

        Table right = column("系统 · 界面");
        int fpsIdx = 3;
        for (int i = 0; i < FPS_VALUES.length; i++) if (FPS_VALUES[i] == s.maxFps) fpsIdx = i;
        fps = cycle("帧率上限", new String[]{"30 帧", "60 帧", "90 帧", "120 帧", "144 帧", "无限制"}, fpsIdx, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.maxFps = FPS_VALUES[i];
                SettingsPanel.this.changed();
                try { Gdx.graphics.setForegroundFPS(s.maxFps); } catch (Throwable ignored) {}
            }
        });
        add(right, fps, 50);

        int uiIdx = 0;
        for (int i = 0; i < UI_SCALES.length; i++) if (Math.abs(UI_SCALES[i] - s.uiScale) < 0.01f) uiIdx = i;
        uiScale = cycle("界面字号", new String[]{"标准 100%", "紧凑 90%", "小巧 80%"}, uiIdx, new InkUI.IntListener() {
            @Override public void changed(int i) { s.uiScale = UI_SCALES[i]; SettingsPanel.this.changed(); }
        });
        add(right, uiScale, 50);

        // 1.9.4 自定义光影包 / 资源包（放在 用户目录/InkRealm/packs 下，首次运行自动生成示例）
        final String[] spList = inkrealm.core.Packs.list(true);
        String[] spDisp = new String[spList.length];
        int spIdx = 0;
        for (int i = 0; i < spList.length; i++) {
            spDisp[i] = inkrealm.core.Packs.displayName(spList[i]);
            if (spList[i].equals(s.shaderPack)) spIdx = i;
        }
        shaderPackCycle = cycle("光影包", spDisp, spIdx, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.shaderPack = (i >= 0 && i < spList.length) ? spList[i] : "";
                Assets.applyPacks(s);
                SettingsPanel.this.changed();
            }
        });
        add(right, shaderPackCycle, 50);

        final String[] rpList = inkrealm.core.Packs.list(false);
        String[] rpDisp = new String[rpList.length];
        int rpIdx = 0;
        for (int i = 0; i < rpList.length; i++) {
            rpDisp[i] = inkrealm.core.Packs.displayName(rpList[i]);
            if (rpList[i].equals(s.resourcePack)) rpIdx = i;
        }
        resourcePackCycle = cycle("资源包", rpDisp, rpIdx, new InkUI.IntListener() {
            @Override public void changed(int i) {
                s.resourcePack = (i >= 0 && i < rpList.length) ? rpList[i] : "";
                Assets.applyPacks(s);
                SettingsPanel.this.changed();
            }
        });
        add(right, resourcePackCycle, 50);

        vsync = toggle("垂直同步", s.vsync, new InkUI.BoolListener() {
            @Override public void changed(boolean v) {
                s.vsync = v; SettingsPanel.this.changed();
                try { Gdx.graphics.setVSync(v); } catch (Throwable ignored) {}
            }
        });
        add(right, vsync, 50);

        showFps = toggle("显示帧率", s.showFps, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.showFps = v; SettingsPanel.this.changed(); }
        });
        add(right, showFps, 50);

        autoSave = toggle("自动保存", s.autoSave, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.autoSave = v; SettingsPanel.this.changed(); }
        });
        add(right, autoSave, 50);

        autoLogin = toggle("下次自动登录", s.autoLogin, new InkUI.BoolListener() {
            @Override public void changed(boolean v) {
                s.autoLogin = v;
                inkrealm.core.Session.rememberByDefault = v;
                try { if (inkrealm.core.Session.loggedIn) inkrealm.core.Session.setRemember(v); } catch (Throwable ignored) {}
                SettingsPanel.this.changed();
            }
        });
        add(right, autoLogin, 50);

        particles = toggle("环境粒子特效", s.particles, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { s.particles = v; SettingsPanel.this.changed(); }
        });
        add(right, particles, 50);

        page.add(left).width(COL_W).top().padRight(28);
        page.add(right).width(COL_W).top();
    }

    private void refreshWidgets() {
        if (quality != null) quality.setIndex(s.qualityPreset);
        if (displayMode != null) displayMode.setIndex(s.displayMode);
        if (resolution != null) resolution.setIndex(s.resIndex);
        if (renderBackend != null) renderBackend.setIndex(s.renderBackend);
        if (backendNote != null) backendNote.setText(inkrealm.core.RenderBackend.note);
        if (renderScale != null) renderScale.setValue(s.renderScale);
        if (viewDist != null) viewDist.setValue(s.viewDistance);
        if (inkStrength != null) inkStrength.setValue(s.inkStrength);
        if (superSample != null) superSample.setValue(s.superSample);
        if (upscaler != null && upVals != null) { int k = upVals.indexOf(Integer.valueOf(s.upscaler)); upscaler.setIndex(k < 0 ? 0 : k); }
        if (frameGen != null) frameGen.setValue(s.frameGen && GpuCaps.frameGenCapable);
        if (aaMode != null) aaMode.setIndex(s.aaMode);
        if (textureQuality != null) textureQuality.setIndex(s.textureQuality);
        if (shadowQuality != null) shadowQuality.setIndex(s.shadowQuality);
        if (postQuality != null) postQuality.setIndex(s.postQuality);
        if (motionBlur != null) motionBlur.setIndex(s.motionBlur);
        if (particleDensity != null) particleDensity.setIndex(s.particleDensity);
        if (windLevel != null) windLevel.setIndex(s.windLevel);
        if (particles != null) particles.setValue(s.particles);
        if (rtMode != null) rtMode.setIndex(s.rtMode);
        if (rtStrength != null) rtStrength.setValue(s.rtStrength);
        if (gpuRt != null) gpuRt.setIndex(s.gpuRtChoice);
        if (smoothCam != null) smoothCam.setValue(s.smoothCamera);
        if (sens != null) sens.setValue(s.sensitivity);
        if (volMaster != null) volMaster.setValue(s.masterVolume);
        if (volMusic != null) volMusic.setValue(s.musicVolume);
        if (volSfx != null) volSfx.setValue(s.sfxVolume);
        if (volVoice != null) volVoice.setValue(s.voiceVolume);
        if (vsync != null) vsync.setValue(s.vsync);
        if (invertY != null) invertY.setValue(s.invertY);
        if (shaderPackCycle != null) { String[] l = inkrealm.core.Packs.list(true); for (int i = 0; i < l.length; i++) if (l[i].equals(s.shaderPack)) shaderPackCycle.setIndex(i); }
        if (resourcePackCycle != null) { String[] l = inkrealm.core.Packs.list(false); for (int i = 0; i < l.length; i++) if (l[i].equals(s.resourcePack)) resourcePackCycle.setIndex(i); }
        if (showFps != null) showFps.setValue(s.showFps);
        if (autoSave != null) autoSave.setValue(s.autoSave);
        if (autoLogin != null) autoLogin.setValue(s.autoLogin);
        if (fps != null) { for (int i = 0; i < FPS_VALUES.length; i++) if (FPS_VALUES[i] == s.maxFps) fps.setIndex(i); }
        if (uiScale != null) { for (int i = 0; i < UI_SCALES.length; i++) if (Math.abs(UI_SCALES[i] - s.uiScale) < 0.01f) uiScale.setIndex(i); }
    }
}