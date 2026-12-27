package inkrealm.gfx;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.Vector4;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import inkrealm.core.InkFiles;
import inkrealm.entity.CharacterModel;
import inkrealm.entity.ItemDrop;
import inkrealm.entity.Mob;
import inkrealm.entity.RemotePlayer;
import inkrealm.world.BlockDef;
import inkrealm.world.BlockHit;
import inkrealm.world.Blocks;
import inkrealm.world.ItemDef;
import inkrealm.world.Chunk;
import inkrealm.world.World;

/** Renders the voxel scene into an off-screen FBO and applies the ink-wash + ray-traced post pass. */
public class InkRenderer implements Disposable {
    private static final int GL_DEPTH_COMPONENT24 = 0x81A6;
    private static final int[] NX = { 1, -1, 0, 0, 0, 0};
    private static final int[] NY = { 0, 0, 1, -1, 0, 0};
    private static final int[] NZ = { 0, 0, 0, 0, 1, -1};
    private static final float[] SHADE = { 0.88f, 0.74f, 1.0f, 0.58f, 0.93f, 0.80f};
    private static final float[] FACE_U = { -1, -1, 1, 1, 1, -1};
    private static final float[] FACE_V = { -1, 1, 1, -1, -1, 1};
    // unit cube (centered at origin, extent 0.5) faces in CCW order: +X, -X, +Y, -Y, +Z, -Z
    private static final float[][][] CUBE_FACES = {
            {{0.5f,-0.5f,0.5f},{0.5f,-0.5f,-0.5f},{0.5f,0.5f,-0.5f},{0.5f,0.5f,0.5f}},
            {{-0.5f,-0.5f,-0.5f},{-0.5f,-0.5f,0.5f},{-0.5f,0.5f,0.5f},{-0.5f,0.5f,-0.5f}},
            {{-0.5f,0.5f,0.5f},{0.5f,0.5f,0.5f},{0.5f,0.5f,-0.5f},{-0.5f,0.5f,-0.5f}},
            {{-0.5f,-0.5f,-0.5f},{0.5f,-0.5f,-0.5f},{0.5f,-0.5f,0.5f},{-0.5f,-0.5f,0.5f}},
            {{-0.5f,-0.5f,0.5f},{0.5f,-0.5f,0.5f},{0.5f,0.5f,0.5f},{-0.5f,0.5f,0.5f}},
            {{0.5f,-0.5f,-0.5f},{-0.5f,-0.5f,-0.5f},{-0.5f,0.5f,-0.5f},{0.5f,0.5f,-0.5f}}
    };

    private final Texture atlas;
    private Texture moonTex;
    private boolean moonTried;
    /** 平滑后的玩家露天系数：进山洞/房屋后雨雪屏幕叠加淡出，走出后淡入。 */
    private float skyExposureSm = 1f;
    private final ShaderProgram worldShader, waterShader, spriteShader, skyShader, postShader;
    private final Mesh fsQuad;
    /** 1.9.7: cubeUnit (below) is the CPU template for the per-frame figure batch mesh (figureMesh). */
    private final ShapeRenderer shapeRenderer;
    private final Particles particles = new Particles();

    private int fbo = 0, colorTex = 0, depthTex = 0, fboW = 0, fboH = 0;
    private boolean fboComplete = false;
    public boolean rtSupported = true;

    // hand block cube
    private Mesh handMesh;
    private int handBlockId = -1;
    private float[] handData;

    private final Matrix4 invProjView = new Matrix4();
    private final Matrix4 invProj = new Matrix4();
    private final Matrix4 handMatrix = new Matrix4();
    private final Matrix4 partMatrix = new Matrix4();
    private final Matrix4 prevViewProj = new Matrix4();
    private boolean hasPrevViewProj = false;
    private final Vector3 fgFar = new Vector3(), fgPrev = new Vector3(), fgCur = new Vector3();
    private final Vector4 clipTmp = new Vector4();
    private final Vector3 sunView = new Vector3();
    private final Vector3 envFar = new Vector3();
    private final Array<Chunk> visible = new Array<Chunk>();
    private final Array<Chunk> waterChunks = new Array<Chunk>();
    // 1.9.7 Android 性能：生物/村民/远程玩家/自身/箭矢所有方块部件合并为一个动态网格，每帧只画 1 次。
    // 之前每个部件（每条腿、每根角、每只眼睛）都单独 setUniformMatrix + draw，血月 42 只怪时每帧 >1000 次 draw call。
    private final float[] cubeUnit = new float[36 * 9];
    private float[] figureVerts = new float[36 * 9 * 256];
    private int figureN = 0;
    private Mesh figureMesh;
    private int figureMeshCap = 0;
    /** 1.9.6: allocation-free 64-bucket counting sort scratch for back-to-front water rendering. */
    private final int[] waterBucket = new int[64];
    private Chunk[] waterScratch = new Chunk[64];

    private static final class Env {
        final Vector3 sunDir = new Vector3();
        final Vector3 moonDir = new Vector3();
        final Vector3 light = new Vector3();
        final Vector3 fog = new Vector3();
        final Vector3 sunColor = new Vector3();
        final Vector3 seasonTint = new Vector3(1f, 1f, 1f);
        float day01, sunFactor, skyDayParam, fogDensity, sunVisible, dusk, night;
        // smoothed weather / sky parameters
        float cloud, precip, snow, thunder, fogAmt, wet, lightning;
        float targetCloud, targetPrecip, targetSnow, targetThunder, targetFog, targetWet;
        float windAngle, windStrength, moonPhase;
        boolean envInit;
        final Vector2 sunUV = new Vector2();
    }
    private final Env env = new Env();

    // ---- nearby lantern point lights (updated a few times per second, uploaded as shader uniform arrays)
    private static final int MAX_LIGHTS = 10;
    private final float[] lightPos = new float[MAX_LIGHTS * 3];
    private final float[] lightCol = new float[MAX_LIGHTS * 3];
    private final float[] lightRad = new float[MAX_LIGHTS];
    /** 1.10.1: 1/lightRad uploaded as u_linvr so the world/water shaders skip a division per light per pixel. */
    private final float[] lightInvRad = new float[MAX_LIGHTS];
    /** Per-frame upload copy of light colors with the world-shader flicker already folded in on the CPU. */
    private final float[] lightColUp = new float[MAX_LIGHTS * 3];
    private final int[] lightIds = new int[MAX_LIGHTS];
    private int lightCount = 0;
    private int totalLights = 0;
    private float playerLightFade = 0f;
    private float lightAccum = 1f;
    private float lightLastX = Float.NaN, lightLastY, lightLastZ;

    /**
     * 1.9.2: Android gets lightweight sky/post shaders and cheaper render-side budgets; desktop keeps the full pipeline.
     * 1.10.20: the "轻量 GLES 管线" backend also enables the lightweight shader + budget path on desktop, while
     * ANGLE/Direct3D (GLES2 context) uses the GLES shaders for guaranteed compatibility with ANGLE/D3D11.
     */
    public final boolean mobileGpu;
    /** True when sky/post must use the GLES-friendly lightweight shaders (Android, ANGLE or 轻量管线). */
    public final boolean liteShaders;

    public InkRenderer(Texture atlas) {
        this.atlas = atlas;
        boolean android = false;
        try {
            android = Gdx.app != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Android;
        } catch (Throwable ignored) {}
        this.mobileGpu = android || inkrealm.core.RenderBackend.litePipeline();
        this.liteShaders = android || inkrealm.core.RenderBackend.glesPipeline();
        worldShader = Shaders.compile(Shaders.WORLD_VERT, Shaders.WORLD_FRAG, "world");
        waterShader = Shaders.compile(Shaders.WATER_VERT, Shaders.WATER_FRAG, "water");
        spriteShader = Shaders.compile(Shaders.SPRITE_VERT, Shaders.SPRITE_FRAG, "sprite3d");
        skyShader = Shaders.compile(Shaders.SKY_VERT, liteShaders ? Shaders.SKY_FRAG_LITE : Shaders.SKY_FRAG, liteShaders ? "sky_lite" : "sky");
        postShader = Shaders.compile(Shaders.POST_VERT, liteShaders ? Shaders.POST_FRAG_LITE : Shaders.POST_FRAG, liteShaders ? "post_lite" : "post");

        fsQuad = new Mesh(false, 6, 0, new VertexAttribute(VertexAttributes.Usage.Position, 2, "a_position"));
        fsQuad.setVertices(new float[]{ -1, -1, 1, -1, 1, 1, -1, -1, 1, 1, -1, 1 });

        // unit textured cube used for remote players (paper tile tinted via u_tint)
        float[] cube = cubeUnit;
        int n = 0;
        int paperTile = 32;
        float tx = 1f / Blocks.ATLAS_COLS, ty = 1f / Blocks.ATLAS_ROWS;
        int col = paperTile % Blocks.ATLAS_COLS, row = paperTile / Blocks.ATLAS_COLS;
        float u0 = col * tx, u1 = (col + 1) * tx, vt = row * ty, vb = (row + 1) * ty;
        float[] uvs = {u0, vb, u1, vb, u1, vt, u0, vt};
        int[] quad = {0, 1, 2, 2, 3, 0};
        for (int f = 0; f < 6; f++) {
            for (int q = 0; q < 6; q++) {
                int vi = quad[q];
                cube[n++] = CUBE_FACES[f][vi][0];
                cube[n++] = CUBE_FACES[f][vi][1];
                cube[n++] = CUBE_FACES[f][vi][2];
                cube[n++] = uvs[vi * 2];
                cube[n++] = uvs[vi * 2 + 1];
                float s = SHADE[f];
                cube[n++] = s; cube[n++] = s; cube[n++] = s; cube[n++] = 0f;
            }
        }
        shapeRenderer = new ShapeRenderer();
    }

    public Particles particles() { return particles; }

    private void ensureFbo(int w, int h) {
        w = Math.max(64, w); h = Math.max(64, h);
        if (fbo != 0 && w == fboW && h == fboH) return;
        disposeFbo();
        fboW = w; fboH = h;
        GL20 gl = Gdx.gl;
        boolean desktop = Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Desktop || Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.HeadlessDesktop || Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.WebGL;
        try {
            colorTex = gl.glGenTexture();
            gl.glBindTexture(GL20.GL_TEXTURE_2D, colorTex);
            gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, GL20.GL_RGBA, w, h, 0, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null);
            gl.glTexParameterf(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR);
            gl.glTexParameterf(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR);
            gl.glTexParameterf(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE);
            gl.glTexParameterf(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE);

            depthTex = gl.glGenTexture();
            gl.glBindTexture(GL20.GL_TEXTURE_2D, depthTex);
            // GLES 2.0 requires internalformat == format for depth textures (GL_DEPTH_COMPONENT); a sized
            // internalformat such as GL_DEPTH_COMPONENT16 is rejected with GL_INVALID_VALUE on strict ES2 drivers.
            int internal = desktop ? GL_DEPTH_COMPONENT24 : GL20.GL_DEPTH_COMPONENT;
            int type = desktop ? GL20.GL_UNSIGNED_INT : GL20.GL_UNSIGNED_SHORT;
            gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, internal, w, h, 0, GL20.GL_DEPTH_COMPONENT, type, null);
            gl.glTexParameterf(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_NEAREST);
            gl.glTexParameterf(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_NEAREST);
            gl.glTexParameterf(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE);
            gl.glTexParameterf(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE);

            fbo = gl.glGenFramebuffer();
            gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo);
            gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_TEXTURE_2D, colorTex, 0);
            gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_TEXTURE_2D, depthTex, 0);
            int status = gl.glCheckFramebufferStatus(GL20.GL_FRAMEBUFFER);
            fboComplete = status == GL20.GL_FRAMEBUFFER_COMPLETE;
            if (!fboComplete) {
                Gdx.app.error("InkRealm", "FBO incomplete: 0x" + Integer.toHexString(status));
            }
            gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
            gl.glBindTexture(GL20.GL_TEXTURE_2D, 0);
        } catch (Throwable t) {
            Gdx.app.error("InkRealm", "FBO creation failed: " + t);
            fboComplete = false;
        }
    }

    private void disposeFbo() {
        if (Gdx.gl == null) return;
        if (fbo != 0) { Gdx.gl.glDeleteFramebuffer(fbo); fbo = 0; }
        if (colorTex != 0) { Gdx.gl.glDeleteTexture(colorTex); colorTex = 0; }
        if (depthTex != 0) { Gdx.gl.glDeleteTexture(depthTex); depthTex = 0; }
        fboComplete = false;
    }

    public void resize() { if (fbo != 0) { disposeFbo(); fboW = fboH = 0; } }
    

    private static float smoothstep(float a, float b, float x) {
        float t = MathUtils.clamp((x - a) / (b - a), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static final float fract(float x) { return x - (float) Math.floor(x); }

    private void computeEnv(float timeOfDay, PerspectiveCamera cam, RenderOptions opt) {
        float dt = MathUtils.clamp(opt.deltaSeconds, 0f, 0.1f);
        boolean snap = !env.envInit;
        env.envInit = true;
        env.targetCloud = MathUtils.clamp(opt.cloud, 0f, 1f);
        env.targetPrecip = MathUtils.clamp(opt.precipitation, 0f, 1f);
        env.targetSnow = MathUtils.clamp(opt.snowfall, 0f, 1f);
        env.targetThunder = MathUtils.clamp(opt.thunder, 0f, 1f);
        env.targetFog = MathUtils.clamp(opt.weatherFog, 0f, 1f);
        env.targetWet = MathUtils.clamp(opt.wet, 0f, 1f);
        if (snap) {
            env.cloud = env.targetCloud; env.precip = env.targetPrecip; env.snow = env.targetSnow;
            env.thunder = env.targetThunder; env.fogAmt = env.targetFog; env.wet = env.targetWet;
            env.windAngle = opt.windAngle; env.windStrength = opt.windStrength;
            env.moonPhase = opt.moonPhase;
            env.lightning = 0f;
        } else {
            float k = 1f - (float) Math.exp(-dt * 1.1f);
            if (Math.abs(env.targetCloud - env.cloud) > 0.35f) k = 1f - (float) Math.exp(-dt * 3.2f);
            env.cloud += (env.targetCloud - env.cloud) * k;
            env.precip += (env.targetPrecip - env.precip) * k;
            env.snow += (env.targetSnow - env.snow) * k;
            env.thunder += (env.targetThunder - env.thunder) * k;
            env.fogAmt += (env.targetFog - env.fogAmt) * k;
            env.wet += (env.targetWet - env.wet) * k;
            env.windAngle += (opt.windAngle - env.windAngle) * Math.min(1f, k * 0.8f);
            env.windStrength += (opt.windStrength - env.windStrength) * k;
            env.moonPhase = opt.moonPhase;
        }

        // deterministic lightning strikes during thunderstorms
        float flash = 0f;
        if (env.thunder > 0.05f) {
            float slotF = opt.timeSeconds * 0.85f;
            int slot = (int) Math.floor(slotF);
            float rnd = fract((float) Math.sin(slot * 12.9898f + 4.1f) * 43758.5453f);
            if (rnd > 0.72f) {
                float ph = slotF - slot;
                float envlp = (float) Math.exp(-ph * 6.5) * (0.55f + 0.45f * Math.abs((float) Math.sin(ph * 28f + rnd * 9f)));
                flash = env.thunder * envlp;
            }
        }
        env.lightning = flash;

        // seasonal color grade
        int season = MathUtils.clamp(opt.season, 0, 3);
        switch (season) {
            case 0: env.seasonTint.set(0.99f, 1.015f, 0.98f); break;   // spring: fresh green
            case 1: env.seasonTint.set(1.03f, 1.012f, 0.95f); break;   // summer: warm & bright
            case 2: env.seasonTint.set(1.05f, 0.982f, 0.90f); break;   // autumn: amber
            default: env.seasonTint.set(0.925f, 0.985f, 1.05f); break; // winter: cool blue
        }

        // seasonal solar declination (summer sun rides higher, winter lower & shorter day)
        float theta = (timeOfDay - 0.25f) * MathUtils.PI2;
        float decl = (float) Math.sin(MathUtils.PI2 * (opt.dayOfYear - 80f) / 365f);
        float sy = (float) (Math.sin(theta) * (0.86f + 0.15f * decl));
        float cx = (float) Math.cos(theta);
        env.sunDir.set(cx * 0.78f, sy, 0.34f + 0.30f * cx + 0.10f * decl).nor();
        env.moonDir.set(-env.sunDir.x * 0.95f, -env.sunDir.y, -env.sunDir.z * 0.92f + 0.12f * Math.abs(cx)).nor();

        float geoDay = smoothstep(-0.10f, 0.30f, env.sunDir.y);
        float dusk = MathUtils.clamp(1f - Math.abs(env.sunDir.y) * 2.3f, 0f, 1f) * smoothstep(-0.22f, 0.05f, env.sunDir.y);
        float weatherDim = 1f - 0.24f * env.cloud - 0.08f * env.precip - 0.06f * env.snow - 0.04f * env.fogAmt;
        weatherDim = Math.max(0.55f, weatherDim);
        float day01 = geoDay * weatherDim;
        env.day01 = day01;
        env.dusk = dusk * (1f - env.cloud * 0.4f);
        env.night = 1f - geoDay;
        env.skyDayParam = 0.05f + 0.44f * geoDay;

        float lr = MathUtils.lerp(0.40f, MathUtils.lerp(1.08f, 1.12f, dusk * 0.50f), day01);
        float lg = MathUtils.lerp(0.46f, MathUtils.lerp(1.06f, 0.96f, dusk * 0.50f), day01);
        float lb = MathUtils.lerp(0.66f, MathUtils.lerp(1.02f, 0.86f, dusk * 0.50f), day01);
        float stormK = 1f - 0.16f * env.thunder;
        env.light.set(lr * env.seasonTint.x * stormK, lg * env.seasonTint.y * stormK, lb * env.seasonTint.z * stormK);
        env.light.x += 0.50f * flash; env.light.y += 0.58f * flash; env.light.z += 0.78f * flash;

        float fr = MathUtils.lerp(0.08f, MathUtils.lerp(0.56f, 0.92f, dusk * 0.65f), geoDay);
        float fg = MathUtils.lerp(0.11f, MathUtils.lerp(0.76f, 0.72f, dusk * 0.65f), geoDay);
        float fb = MathUtils.lerp(0.19f, MathUtils.lerp(0.94f, 0.54f, dusk * 0.65f), geoDay);
        float greyK = MathUtils.clamp(env.cloud * 0.42f + env.precip * 0.20f + env.fogAmt * 0.50f + env.snow * 0.12f, 0f, 0.80f);
        float gr = MathUtils.lerp(0.10f, 0.66f, geoDay), gg = MathUtils.lerp(0.13f, 0.72f, geoDay), gb = MathUtils.lerp(0.19f, 0.80f, geoDay);
        fr = MathUtils.lerp(fr, gr, greyK); fg = MathUtils.lerp(fg, gg, greyK); fb = MathUtils.lerp(fb, gb, greyK);
        env.fog.set(fr * MathUtils.lerp(1f, env.seasonTint.x, 0.5f), fg * MathUtils.lerp(1f, env.seasonTint.y, 0.5f), fb * MathUtils.lerp(1f, env.seasonTint.z, 0.5f));
        env.fog.x += 0.12f * flash; env.fog.y += 0.14f * flash; env.fog.z += 0.18f * flash;

        // 1.9.0: 远处不再起雾——基础雾密度降到原来的 1/15，只在浓雾/暴雨天保留少量空气透视
        env.fogDensity = (0.055f / Math.max(36f, opt.viewDistance * Chunk.SX))
                * (1f + 0.45f * env.cloud + 0.80f * env.precip + 0.60f * env.snow + 2.2f * env.fogAmt) + env.fogAmt * 0.0012f;
        env.sunColor.set(MathUtils.lerp(0.85f, 1.0f, dusk), MathUtils.lerp(0.40f, 0.72f, dusk), MathUtils.lerp(0.24f, 0.42f, dusk));
        env.sunColor.set(env.sunColor.x * MathUtils.lerp(1f, env.seasonTint.x, 0.3f),
                env.sunColor.y * MathUtils.lerp(1f, env.seasonTint.y, 0.3f),
                env.sunColor.z * MathUtils.lerp(1f, env.seasonTint.z, 0.3f));
        env.sunFactor = smoothstep(-0.04f, 0.08f, env.sunDir.y) * geoDay
                * (1f - 0.86f * env.cloud) * (1f - 0.35f * env.precip) * (1f - 0.40f * env.snow) * (1f - 0.5f * env.fogAmt);
        env.sunFactor = MathUtils.clamp(env.sunFactor, 0f, 1f);

        // 1.10.14 维度环境：地府赤烬幽暗、天庭金霞永昼（屏蔽人间天气与月相干扰）
        if (opt.dimension == 1) {
            env.day01 = 0.30f; env.skyDayParam = 0.22f; env.dusk = 0f; env.night = 0.70f;
            env.light.set(0.52f, 0.29f, 0.25f);
            env.fog.set(0.19f, 0.045f, 0.032f);
            env.fogDensity = 0.0046f;
            env.sunDir.set(0.12f, 0.08f, 0.88f).nor();
            env.moonDir.set(-0.22f, 0.42f, 0.78f).nor();
            env.sunColor.set(1.0f, 0.36f, 0.14f);
            env.sunFactor = 0f; env.sunVisible = 0f;
            env.cloud = 0f; env.precip = 0f; env.snow = 0f; env.thunder = 0f; env.wet = 0f; env.fogAmt = 0f; env.lightning = 0f;
            env.seasonTint.set(1.04f, 0.84f, 0.76f);
        } else if (opt.dimension == 2) {
            env.day01 = 1.0f; env.skyDayParam = 0.50f; env.dusk = 0f; env.night = 0.0f;
            env.light.set(1.14f, 1.08f, 1.02f);
            env.fog.set(0.94f, 0.86f, 0.74f);
            env.fogDensity = 0.0026f;
            env.sunDir.set(0.24f, 0.58f, 0.78f).nor();
            env.moonDir.set(-0.66f, 0.26f, -0.70f).nor();
            env.sunColor.set(1.0f, 0.86f, 0.60f);
            env.sunFactor = 1f; env.sunVisible = 0f;
            env.cloud = 0f; env.precip = 0f; env.snow = 0f; env.thunder = 0f; env.wet = 0f; env.fogAmt = 0f; env.lightning = 0f;
            env.seasonTint.set(1.04f, 1.00f, 0.94f);
        }

        // sun position in view space & screen space for ray-traced shadows and god rays
        float[] v = cam.view.val;
        float sx = env.sunDir.x, sy2 = env.sunDir.y, sz = env.sunDir.z;
        sunView.set(v[Matrix4.M00] * sx + v[Matrix4.M01] * sy2 + v[Matrix4.M02] * sz,
                v[Matrix4.M10] * sx + v[Matrix4.M11] * sy2 + v[Matrix4.M12] * sz,
                v[Matrix4.M20] * sx + v[Matrix4.M21] * sy2 + v[Matrix4.M22] * sz).nor();
        envFar.set(cam.position).mulAdd(env.sunDir, 500f);
        clipTmp.set(envFar.x, envFar.y, envFar.z, 1f);
        float[] pm = cam.combined.val;
        float cw = pm[Matrix4.M03] * clipTmp.x + pm[Matrix4.M13] * clipTmp.y + pm[Matrix4.M23] * clipTmp.z + pm[Matrix4.M33] * clipTmp.w;
        float cxp = pm[Matrix4.M00] * clipTmp.x + pm[Matrix4.M10] * clipTmp.y + pm[Matrix4.M20] * clipTmp.z + pm[Matrix4.M30] * clipTmp.w;
        float cyp = pm[Matrix4.M01] * clipTmp.x + pm[Matrix4.M11] * clipTmp.y + pm[Matrix4.M21] * clipTmp.z + pm[Matrix4.M31] * clipTmp.w;
        env.sunVisible = 0f;
        if (cw > 0.01f) {
            float ux = (cxp / cw) * 0.5f + 0.5f, uy = (cyp / cw) * 0.5f + 0.5f;
            env.sunUV.set(ux, uy);
            if (ux > -0.15f && ux < 1.15f && uy > -0.15f && uy < 1.15f) env.sunVisible = env.sunFactor;
        }
    }

    private final float[] lightBestD = new float[MAX_LIGHTS];
    private final int[] lightBestX = new int[MAX_LIGHTS], lightBestY = new int[MAX_LIGHTS], lightBestZ = new int[MAX_LIGHTS], lightBestId = new int[MAX_LIGHTS];

    private void refreshLights(World world, Vector3 camPos, float dt, int dim) {
        lightAccum += Math.min(0.12f, Math.max(0f, dt));
        float interval = mobileGpu ? 0.55f : 0.22f;
        float moveStep = mobileGpu ? 4.0f : 2.0f;
        boolean moved = Float.isNaN(lightLastX) || Math.abs(camPos.x - lightLastX) > moveStep || Math.abs(camPos.y - lightLastY) > moveStep || Math.abs(camPos.z - lightLastZ) > moveStep;
        if (lightAccum < interval && !moved) return;
        lightAccum = 0f;
        lightLastX = camPos.x; lightLastY = camPos.y; lightLastZ = camPos.z;
        // 1.9.5: read only each chunk's sparse light index (torch/lantern/glowstone cells) instead of scanning
        // millions of voxels per refresh. Keeps the same 9-slot desktop / 3-slot mobile light budget.
        int cap = mobileGpu ? 3 : MAX_LIGHTS - 1;
        int lr = mobileGpu ? 2 : 5;
        float maxDist = mobileGpu ? 34f : 72f;
        float[] bestD = lightBestD; int[] bestX = lightBestX, bestY = lightBestY, bestZ = lightBestZ, bestId = lightBestId;
        int count = 0;
        for (int i = 0; i < cap; i++) bestD[i] = Float.MAX_VALUE;
        int ccx = ((int) Math.floor(camPos.x)) >> Chunk.SHIFT, ccz = ((int) Math.floor(camPos.z)) >> Chunk.SHIFT;
        float maxDist2 = maxDist * maxDist;
        for (int dcx = -lr; dcx <= lr; dcx++) {
            for (int dcz = -lr; dcz <= lr; dcz++) {
                Chunk c = world.getChunk(ccx + dcx, ccz + dcz);
                if (c == null || !c.generated) continue;
                long[] lights = c.lights;
                if (lights == null || lights.length == 0) continue;
                int bx = c.cx << 4, bz = c.cz << 4;
                for (int li = 0; li < lights.length; li++) {
                    long e = lights[li];
                    int id = (int) (e & 0xFFFFL);
                    int wx = bx + (int) ((e >> 16) & 15L);
                    int wz = bz + (int) ((e >> 20) & 15L);
                    int wy = Chunk.MIN_Y + (int) (e >> 24);
                    float ex = wx + 0.5f - camPos.x, ey = wy + 0.5f - camPos.y, ez = wz + 0.5f - camPos.z;
                    float d2 = ex * ex + ey * ey + ez * ez;
                    if (d2 > maxDist2) continue;
                    if (count < cap || d2 < bestD[cap - 1]) {
                        int slot = Math.min(cap - 1, count);
                        while (slot > 0 && d2 < bestD[slot - 1]) {
                            bestD[slot] = bestD[slot - 1]; bestX[slot] = bestX[slot - 1]; bestY[slot] = bestY[slot - 1]; bestZ[slot] = bestZ[slot - 1]; bestId[slot] = bestId[slot - 1];
                            slot--;
                        }
                        bestD[slot] = d2; bestX[slot] = wx; bestY[slot] = wy; bestZ[slot] = wz; bestId[slot] = id;
                        if (count < cap) count++;
                    }
                }
            }
        }
        lightCount = count;
        for (int i = 0; i < count; i++) {
            BlockDef def = Blocks.def(bestId[i]);
            boolean cool = def != null && def.coolLight;
            float lum = def == null ? 1f : def.luminance;
            float inten = (0.92f + lum * 0.62f) * (0.72f + 0.38f * env.night);
            // 1.10.14 地府熔岩海 / 天庭玉灯密集，点光源如果按人间强度叠加会把近处玄曜石与玉砖洗成惨白；
            // 位面内压暗点光，主要亮度交给 computeEnv 的维度环境光，保留灯笼/地狱火局部暖晕。
            if (dim == 1) {
                boolean molten = def != null && (def.id == Blocks.LAVA || def.id == Blocks.HELL_FIRE);
                boolean portal = def != null && (def.id == Blocks.UNDERWORLD_PORTAL || def.id == Blocks.HEAVEN_PORTAL);
                inten *= portal ? 0.08f : (molten ? 0.16f : 0.42f);
            } else if (dim == 2) {
                boolean portal = def != null && (def.id == Blocks.UNDERWORLD_PORTAL || def.id == Blocks.HEAVEN_PORTAL);
                boolean molten = def != null && (def.id == Blocks.LAVA || def.id == Blocks.HELL_FIRE);
                inten *= portal ? 0.08f : (molten ? 0.16f : 0.34f);
            }
            lightPos[i * 3] = bestX[i] + 0.5f; lightPos[i * 3 + 1] = bestY[i] + 0.5f; lightPos[i * 3 + 2] = bestZ[i] + 0.5f;
            if (cool) { lightCol[i * 3] = 0.66f * inten; lightCol[i * 3 + 1] = 0.82f * inten; lightCol[i * 3 + 2] = 1.02f * inten; }
            else { lightCol[i * 3] = 1.00f * inten; lightCol[i * 3 + 1] = 0.64f * inten; lightCol[i * 3 + 2] = 0.32f * inten; }
            float radBase = (mobileGpu ? 11f : 12f) + lum * 4.5f;
            if (dim == 1) radBase *= 0.72f; else if (dim == 2) radBase *= 0.80f;
            lightRad[i] = radBase;
            lightInvRad[i] = 1f / lightRad[i];
        }
    }

    /** 1.9.4 移动光源：手持火把、篝火、灯笼、萤石、矿灯等发光物品时，随身携带一圈不随距离突变的暖光。 */
    private void updatePlayerLight(Vector3 camPos, PerspectiveCamera cam, RenderOptions opt) {
        BlockDef hd = opt.handBlockId > 0 ? Blocks.def(opt.handBlockId) : null;
        boolean emit = opt.drawHand && !opt.cinematic && hd != null && hd.luminance > 0.35f;
        float dt = Math.min(0.1f, Math.max(0f, opt.deltaSeconds));
        playerLightFade += ((emit ? 1f : 0f) - playerLightFade) * Math.min(1f, dt * 12f);
        if (playerLightFade < 0.02f) { totalLights = lightCount; return; }
        if (lightCount >= MAX_LIGHTS) { totalLights = lightCount; return; }
        float lum = hd == null ? 1f : hd.luminance;
        boolean cool = hd != null && hd.coolLight;
        float flick = 0.93f + 0.07f * (float) Math.sin(opt.timeSeconds * 9.1f) * (float) Math.sin(opt.timeSeconds * 3.7f + 1.3f);
        float inten = (0.78f + lum * 0.36f) * playerLightFade * flick;
        int slot = lightCount;
        tempLightPos.set(camPos).mulAdd(cam.direction, 0.45f);
        tempLightPos.y -= 0.18f;
        lightPos[slot * 3] = tempLightPos.x; lightPos[slot * 3 + 1] = tempLightPos.y; lightPos[slot * 3 + 2] = tempLightPos.z;
        if (cool) { lightCol[slot * 3] = 0.62f * inten; lightCol[slot * 3 + 1] = 0.82f * inten; lightCol[slot * 3 + 2] = 1.05f * inten; }
        else { lightCol[slot * 3] = 1.00f * inten; lightCol[slot * 3 + 1] = 0.68f * inten; lightCol[slot * 3 + 2] = 0.36f * inten; }
        lightRad[slot] = 10.5f + lum * 2.8f;
        lightInvRad[slot] = 1f / lightRad[slot];
        totalLights = lightCount + 1;
    }

    private final Vector3 tempLightPos = new Vector3();

    private void setLightUniforms(ShaderProgram sh, float timeSeconds) {
        int n = Math.min(MAX_LIGHTS, totalLights);
        sh.setUniformf("u_lnum", (float) n);
        if (n > 0) {
            sh.setUniform3fv("u_lpos", lightPos, 0, n * 3);
            // 1.10.1: fixed lights carry the shader's old flicker factor (0.90 + 0.10*sin(t*2.7 + i*1.9))
            // baked into their RGB here; the player-carried light slot already has its own flicker.
            for (int i = 0; i < n; i++) {
                float f = i < lightCount ? 0.90f + 0.10f * (float) Math.sin(timeSeconds * 2.7f + i * 1.9f) : 1f;
                lightColUp[i * 3] = lightCol[i * 3] * f;
                lightColUp[i * 3 + 1] = lightCol[i * 3 + 1] * f;
                lightColUp[i * 3 + 2] = lightCol[i * 3 + 2] * f;
            }
            sh.setUniform3fv("u_lcol", lightColUp, 0, n * 3);
            sh.setUniform1fv("u_linvr", lightInvRad, 0, n);
        }
    }

    /** Bucket 0 = farthest (drawn first), 63 = nearest; 16 blocks per bucket, saturating at ~1008 blocks. */
    private static int waterBucketOf(float dist) {
        int d = (int) (dist * 0.0625f);
        if (d > 63) d = 63;
        return 63 - d;
    }

    public void render(World world, PerspectiveCamera cam, RenderOptions opt) {
        int backW = Gdx.graphics.getWidth(), backH = Gdx.graphics.getHeight();
        float scale = MathUtils.clamp(opt.renderScale, 0.4f, 1f);
        ensureFbo((int) (backW * scale), (int) (backH * scale));
        GL20 gl = Gdx.gl;
        cam.update();
        computeEnv(opt.timeOfDay, cam, opt);

        if (!fboComplete) {
            gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
            gl.glViewport(0, 0, backW, backH);
            gl.glClearColor(env.fog.x, env.fog.y, env.fog.z, 1);
            gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
            return;
        }

        gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, fbo);
        gl.glViewport(0, 0, fboW, fboH);
        gl.glDisable(GL20.GL_SCISSOR_TEST);
        gl.glDepthMask(true);
        gl.glDisable(GL20.GL_BLEND);
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glClearColor(env.fog.x, env.fog.y, env.fog.z, 1f);
        gl.glClearDepthf(1f);
        gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        // 1.9.8: bind the atlas BEFORE the opaque terrain pass. Previously the sky pass (now deferred) did this
        // binding; without it texture unit 0 still holds the FBO colour texture from last frame's post pass,
        // causing a framebuffer feedback loop that makes drivers drop the terrain draw.
        gl.glActiveTexture(GL20.GL_TEXTURE0);
        atlas.bind(0);
        // (sky dome is deferred until after the opaque terrain pass — see below)

        gl.glDepthMask(true);
        gl.glEnable(GL20.GL_DEPTH_TEST);
        gl.glDepthFunc(GL20.GL_LEQUAL);
        gl.glEnable(GL20.GL_CULL_FACE);
        gl.glCullFace(GL20.GL_BACK);

        // ---- collect chunks
        visible.clear();
        waterChunks.clear();
        // 1.10.16: 预加载区块已提前生成并建网，但只绘制渲染视距圆内的区块，避免额外 GPU 负担
        final int camCx = ((int) Math.floor(cam.position.x)) >> Chunk.SHIFT, camCz = ((int) Math.floor(cam.position.z)) >> Chunk.SHIFT;
        final float drawBubble2 = (opt.viewDistance + 1.5f) * (opt.viewDistance + 1.5f);
        for (Chunk c : world.chunks.values()) {
            // Keep drawing the last uploaded mesh while an edited chunk is being rebuilt off-thread.
            // Skipping stale chunks here made the whole chunk vanish for a few frames on every block place/break (screen flash).
            if (c.opaqueMesh == null && c.waterMesh == null && c.deepMesh == null) continue;
            float cdx = c.cx - camCx, cdz = c.cz - camCz;
            if (cdx * cdx + cdz * cdz > drawBubble2) continue;
            float mx = c.cx * Chunk.SX + Chunk.SX * 0.5f, mz = c.cz * Chunk.SZ + Chunk.SZ * 0.5f;
            if (!cam.frustum.boundsInFrustum(mx, (Chunk.MIN_Y + Chunk.MAX_Y) * 0.5f, mz, 10.5f, (Chunk.MAX_Y - Chunk.MIN_Y) * 0.5f + 4f, 10.5f)) continue;
            visible.add(c);
            if (c.waterMesh != null) waterChunks.add(c);
        }

        // ---- opaque terrain
        worldShader.begin();
        worldShader.setUniformMatrix("u_projView", cam.combined);
        worldShader.setUniformf("u_camPos", cam.position.x, cam.position.y, cam.position.z);
        worldShader.setUniformf("u_wave", 0f);
        worldShader.setUniformf("u_time", opt.timeSeconds);
        worldShader.setUniformf("u_fogDensity", env.fogDensity);
        worldShader.setUniformf("u_fogColor", env.fog.x, env.fog.y, env.fog.z);
        worldShader.setUniformf("u_light", env.light.x, env.light.y, env.light.z);
        worldShader.setUniformf("u_alpha", 1f);
        worldShader.setUniformf("u_emissive", 0f);
        worldShader.setUniformf("u_tint", 1f, 1f, 1f);
        worldShader.setUniformf("u_seasonTint", env.seasonTint.x, env.seasonTint.y, env.seasonTint.z);
        worldShader.setUniformf("u_wet", env.wet);
        worldShader.setUniformi("u_tex", 0);
        refreshLights(world, cam.position, opt.deltaSeconds, opt.dimension);
        updatePlayerLight(cam.position, cam, opt);
        setLightUniforms(worldShader, opt.timeSeconds);
        // 1.9.7: 地下（y < 0）洞穴几何在进入地下/低露天度时按需流式构建；地表视角不构建也不绘制这 ~80% 的面片。
        boolean drawDeep = cam.position.y < 20f || opt.skyExposure < 0.4f;
        world.setWantDeep(drawDeep);
        for (int i = 0; i < visible.size; i++) {
            Chunk c = visible.get(i);
            if (c.opaqueMesh != null) c.opaqueMesh.render(worldShader, GL20.GL_TRIANGLES);
            if (drawDeep && c.deepMesh != null) c.deepMesh.render(worldShader, GL20.GL_TRIANGLES);
        }
        worldShader.end();

        // ---- sky dome (fullscreen ray reconstruction)
        // 1.9.8: draw the sky AFTER opaque terrain, with depth test GL_LEQUAL and the quad at clip z = 1.0.
        // Terrain writes depth < 1.0, so covered pixels fail the test and mobile GPUs skip the expensive
        // cloud/moon/star shader for all of them (previously the full screen was shaded first, then overdrawn).
        gl.glDepthMask(false);
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glDisable(GL20.GL_BLEND);
        invProjView.set(cam.combined).inv();
        // depth test stays enabled (GL_LEQUAL): the quad is at clip z = 1.0 so covered pixels fail the test
        skyShader.begin();
        if (!moonTried) {
            moonTried = true;
            try {
                moonTex = new Texture(InkFiles.asset("ui/moon.png"));
                moonTex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                moonTex.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
            } catch (Throwable t) { moonTex = null; }
        }
        if (moonTex != null) {
            moonTex.bind(1);
            skyShader.setUniformi("u_moonTex", 1);
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        }
        skyShader.setUniformMatrix("u_invVP", invProjView);
        skyShader.setUniformf("u_camPos", cam.position.x, cam.position.y, cam.position.z);
        skyShader.setUniformf("u_sunDir", env.sunDir.x, env.sunDir.y, env.sunDir.z);
        skyShader.setUniformf("u_time", opt.timeSeconds);
        skyShader.setUniformf("u_day", env.skyDayParam);
        skyShader.setUniformf("u_moonDir", env.moonDir.x, env.moonDir.y, env.moonDir.z);
        skyShader.setUniformf("u_wind", (float) Math.cos(env.windAngle) * env.windStrength, (float) Math.sin(env.windAngle) * env.windStrength);
        skyShader.setUniformf("u_cloud", env.cloud);
        skyShader.setUniformf("u_cloudDist", (float) Math.max(32, opt.cloudDistance));
        skyShader.setUniformf("u_cloudQ", (float) MathUtils.clamp(opt.cloudQuality, 0, 3));
        skyShader.setUniformf("u_precip", env.precip);
        skyShader.setUniformf("u_thunder", env.thunder);
        skyShader.setUniformf("u_fogAmt", env.fogAmt);
        skyShader.setUniformf("u_moonPhase", env.moonPhase);
        skyShader.setUniformf("u_moonBlood", opt.bloodMoon ? 1f : 0f);
        skyShader.setUniformf("u_season", (float) MathUtils.clamp(opt.season, 0, 3));
        skyShader.setUniformf("u_lightning", env.lightning);
        skyShader.setUniformf("u_dim", (float) opt.dimension);
        fsQuad.render(skyShader, GL20.GL_TRIANGLES);
        skyShader.end();

        gl.glDepthMask(true);
        gl.glEnable(GL20.GL_CULL_FACE);

        // ---- remote wanderers
        // 1.9.7: all box-built figures (remotes / self / mobs / arrows) appended to one dynamic mesh -> 1 draw call
        renderFigures(cam, opt, env, gl);

        // ---- ink water (sorted back to front)
        if (waterChunks.size > 0) {
            // 1.9.6: O(n) back-to-front counting sort by 16-block distance buckets (far -> near).
            // Replaces the 1.9.5 insertion sort whose O(n²) cost grew sharply on large lakes / long view distance.
            int wn = waterChunks.size;
            if (wn > 1) {
                if (waterScratch.length < wn) waterScratch = new Chunk[wn + 16];
                final int[] cnt = waterBucket;
                java.util.Arrays.fill(cnt, 0);
                final float camX = cam.position.x, camZ = cam.position.z;
                for (int wi = 0; wi < wn; wi++) {
                    Chunk wc = waterChunks.get(wi);
                    float wdx = wc.cx * Chunk.SX + Chunk.SX * 0.5f - camX, wdz = wc.cz * Chunk.SZ + Chunk.SZ * 0.5f - camZ;
                    float dist = (float) Math.sqrt(wdx * wdx + wdz * wdz);
                    cnt[waterBucketOf(dist)]++;
                }
                int sum = 0;
                for (int b = 0; b < 64; b++) { int c = cnt[b]; cnt[b] = sum; sum += c; }
                for (int wi = 0; wi < wn; wi++) {
                    Chunk wc = waterChunks.get(wi);
                    float wdx = wc.cx * Chunk.SX + Chunk.SX * 0.5f - camX, wdz = wc.cz * Chunk.SZ + Chunk.SZ * 0.5f - camZ;
                    float dist = (float) Math.sqrt(wdx * wdx + wdz * wdz);
                    waterScratch[cnt[waterBucketOf(dist)]++] = wc;
                }
                for (int wi = 0; wi < wn; wi++) waterChunks.set(wi, waterScratch[wi]);
            }
            gl.glEnable(GL20.GL_BLEND);
            gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            gl.glDepthMask(false);
            gl.glDisable(GL20.GL_CULL_FACE);
            atlas.bind(0);
            waterShader.begin();
            waterShader.setUniformMatrix("u_projView", cam.combined);
            waterShader.setUniformf("u_camPos", cam.position.x, cam.position.y, cam.position.z);
            waterShader.setUniformf("u_wave", 1f);
            waterShader.setUniformf("u_time", opt.timeSeconds);
            waterShader.setUniformf("u_fogDensity", env.fogDensity * 0.72f);
            waterShader.setUniformf("u_fogColor", env.fog.x, env.fog.y, env.fog.z);
            waterShader.setUniformf("u_light", env.light.x, env.light.y, env.light.z);
            waterShader.setUniformf("u_alpha", 0.88f);
            waterShader.setUniformf("u_sunDir", env.sunDir.x, env.sunDir.y, env.sunDir.z);
            waterShader.setUniformf("u_sunColor", env.sunColor.x, env.sunColor.y, env.sunColor.z);
            waterShader.setUniformf("u_day01", env.day01);
            waterShader.setUniformf("u_dusk", env.dusk);
            waterShader.setUniformf("u_seasonTint", env.seasonTint.x, env.seasonTint.y, env.seasonTint.z);
            waterShader.setUniformi("u_tex", 0);
            setLightUniforms(waterShader, opt.timeSeconds);
            for (int i = 0; i < waterChunks.size; i++) {
                Mesh m = waterChunks.get(i).waterMesh;
                if (m != null) m.render(waterShader, GL20.GL_TRIANGLES);
            }
            waterShader.end();
            gl.glEnable(GL20.GL_CULL_FACE);
            gl.glDepthMask(true);
            gl.glDisable(GL20.GL_BLEND);
        }

        // ---- particles
        particles.density = opt.particleDensity <= 0 ? 0f : (opt.particleDensity == 1 ? 0.5f : (opt.particleDensity == 2 ? 1f : 1.8f));
        if (opt.drawParticles && !opt.cinematic && opt.particleDensity > 0) {
            particles.update(Math.min(0.1f, Math.max(0f, opt.deltaSeconds)), world);
            gl.glEnable(GL20.GL_BLEND);
            gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            gl.glDepthMask(false);
            gl.glDisable(GL20.GL_CULL_FACE);
            atlas.bind(0);
            spriteShader.begin();
            spriteShader.setUniformMatrix("u_projView", cam.combined);
            spriteShader.setUniformf("u_light", env.light.x, env.light.y, env.light.z);
            spriteShader.setUniformi("u_tex", 0);
            particles.render(spriteShader, cam, atlas, opt.timeSeconds);
            spriteShader.end();
            gl.glEnable(GL20.GL_CULL_FACE);
            gl.glDepthMask(true);
            gl.glDisable(GL20.GL_BLEND);
        } else if (!opt.drawParticles) {
            particles.clear();
        }

        // ---- target block outline
        if (opt.drawOutline && opt.outline != null) {
            gl.glEnable(GL20.GL_DEPTH_TEST);
            gl.glDisable(GL20.GL_CULL_FACE);
            gl.glLineWidth(1.15f);
            shapeRenderer.setProjectionMatrix(cam.combined);
            shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
            shapeRenderer.setColor(0.05f, 0.065f, 0.07f, 1f);
            shapeRenderer.box(opt.outline.x - 0.004f, opt.outline.y - 0.004f, opt.outline.z - 0.004f, 1.008f, 1.008f, 1.008f);
            shapeRenderer.end();
            gl.glLineWidth(1f);
            gl.glEnable(GL20.GL_CULL_FACE);
            gl.glDisable(GL20.GL_BLEND);
            gl.glEnable(GL20.GL_DEPTH_TEST);
            gl.glDepthMask(true);
        }

        // ---- first-person held block
        if (opt.drawHand && opt.handBlockId > 0 && !opt.cinematic) {
            if (handBlockId != opt.handBlockId) rebuildHandMesh(opt.handBlockId);
            if (handMesh != null) {
                gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
                float sw = MathUtils.clamp(opt.handSwing, 0f, 1f);
                float swing = (float) Math.sin(sw * Math.PI);
                float bobX = MathUtils.sin(opt.handBob) * 0.012f;
                float bobY = Math.abs(MathUtils.cos(opt.handBob)) * 0.014f;
                boolean heldTorch = opt.handBlockId == Blocks.TORCH;
                float hs = heldTorch ? 0.40f : 0.27f;
                float hx = heldTorch ? 0.60f : 0.68f, hy = heldTorch ? -0.52f : -0.60f;
                handMatrix.set(cam.projection)
                        .translate(hx - 0.13f * swing + bobX, hy - 0.12f * swing - bobY, -1.10f - 0.05f * swing)
                        .rotate(Vector3.Y, -36f + 24f * swing)
                        .rotate(Vector3.X, 10f - 62f * swing)
                        .rotate(Vector3.Z, 8f * swing)
                        .scale(hs, hs, hs);
                atlas.bind(0);
                gl.glDisable(GL20.GL_CULL_FACE);
                worldShader.begin();
                worldShader.setUniformMatrix("u_projView", handMatrix);
                worldShader.setUniformf("u_camPos", cam.position.x, cam.position.y, cam.position.z);
                worldShader.setUniformf("u_wave", 0f);
                worldShader.setUniformf("u_time", opt.timeSeconds);
                worldShader.setUniformf("u_fogDensity", 0f);
                worldShader.setUniformf("u_fogColor", env.fog.x, env.fog.y, env.fog.z);
                worldShader.setUniformf("u_light", env.light.x, env.light.y, env.light.z);
                worldShader.setUniformf("u_alpha", 1f);
                worldShader.setUniformf("u_emissive", 0f);
                worldShader.setUniformf("u_tint", 1f, 1f, 1f);
                worldShader.setUniformf("u_seasonTint", env.seasonTint.x, env.seasonTint.y, env.seasonTint.z);
                worldShader.setUniformf("u_wet", env.wet * 0.4f);
                worldShader.setUniformf("u_lnum", 0f);
                worldShader.setUniformi("u_tex", 0);
                handMesh.render(worldShader, GL20.GL_TRIANGLES);
                worldShader.end();
                gl.glEnable(GL20.GL_CULL_FACE);
            }
        }

        // ---- post-process to backbuffer
        gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, 0);
        gl.glViewport(0, 0, backW, backH);
        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glDisable(GL20.GL_BLEND);
        gl.glActiveTexture(GL20.GL_TEXTURE0);
        gl.glBindTexture(GL20.GL_TEXTURE_2D, colorTex);
        gl.glActiveTexture(GL20.GL_TEXTURE1);
        gl.glBindTexture(GL20.GL_TEXTURE_2D, depthTex);
        // ---- frame generation (vendor hardware only): estimate the half-frame screen motion of the view axis,
        //      then let the post pass blend a synthesized in-between frame toward the previous view for silky motion.
        float fgOn = 0f, fgX = 0f, fgY = 0f;
        float mvX = 0f, mvY = 0f;
        boolean wantMotion = !mobileGpu && (opt.frameGen || opt.motionBlur > 0);
        if (wantMotion && hasPrevViewProj && opt.deltaSeconds < 0.12f) {
            fgFar.set(cam.direction).scl(400f).add(cam.position);
            fgPrev.set(fgFar).prj(prevViewProj);
            fgCur.set(fgFar).prj(cam.combined);
            float dx = fgCur.x - fgPrev.x;
            float dy = fgCur.y - fgPrev.y;
            float fullMag = (float) Math.sqrt(dx * dx + dy * dy);
            if (fullMag <= 0.24f) {
                mvX = dx * 0.5f; mvY = dy * 0.5f;
                float m2 = (float) Math.sqrt(mvX * mvX + mvY * mvY);
                if (m2 > 0.045f) { mvX *= 0.045f / m2; mvY *= 0.045f / m2; }
                if (m2 < 0.00018f) { mvX = 0f; mvY = 0f; }
            }
            if (opt.frameGen && !mobileGpu) {
                fgX = (dx * 0.25f); fgY = (dy * 0.25f);
                float mag = (float) Math.sqrt(fgX * fgX + fgY * fgY);
                if (mag > 0.12f) { fgX = 0f; fgY = 0f; fgOn = 0f; }
                else if (mag > 0.00015f) {
                    if (mag > 0.05f) { fgX *= 0.05f / mag; fgY *= 0.05f / mag; }
                    fgOn = 1f;
                }
            }
        }
        float motionOn = 0f;
        if (!mobileGpu && opt.motionBlur > 0 && (mvX != 0f || mvY != 0f)) {
            motionOn = opt.motionBlur > 1 ? 2f : 1f;
            if (opt.motionBlur > 1) { mvX *= 1.5f; mvY *= 1.5f; }
        }
        prevViewProj.set(cam.combined);
        hasPrevViewProj = true;
        postShader.begin();
        postShader.setUniformi("u_scene", 0);
        postShader.setUniformi("u_depth", 1);
        postShader.setUniformf("u_texel", 1f / fboW, 1f / fboH);
        invProj.set(cam.projection).inv(); postShader.setUniformMatrix("u_invProj", invProj);
        postShader.setUniformMatrix("u_proj", cam.projection);
        postShader.setUniformf("u_sunView", sunView.x, sunView.y, sunView.z);
        postShader.setUniformf("u_sunUV", env.sunUV.x, env.sunUV.y);
        postShader.setUniformf("u_sunVisible", env.sunVisible);
        postShader.setUniformf("u_sunFactor", env.sunFactor);
        postShader.setUniformf("u_rt", mobileGpu ? 0f : (float) MathUtils.clamp(opt.rtMode, 0, 2));
        postShader.setUniformf("u_rtStrength", mobileGpu ? 0f : opt.rtStrength);
        postShader.setUniformf("u_time", opt.timeSeconds);
        postShader.setUniformf("u_near", cam.near);
        postShader.setUniformf("u_far", cam.far);
        postShader.setUniformf("u_ink", opt.inkStrength);
        postShader.setUniformf("u_fogColor", env.fog.x, env.fog.y, env.fog.z);
        postShader.setUniformf("u_bloom", (!mobileGpu && opt.postQuality >= 1 && opt.cinematicBloom) ? 1f : 0f);
        postShader.setUniformf("u_shadow", mobileGpu ? 0f : (float) MathUtils.clamp(opt.shadowQuality, 0, 3));
        postShader.setUniformf("u_post", (float) MathUtils.clamp(opt.postQuality, 0, 3));
        postShader.setUniformf("u_motion", motionOn);
        postShader.setUniformf("u_motionVec", mvX, mvY);
        postShader.setUniformf("u_night", env.night);
        postShader.setUniformf("u_dusk", env.dusk);
        int up = mobileGpu ? 0 : MathUtils.clamp(opt.upscaler, 0, 3);
        float sharpen = MathUtils.clamp(opt.superSample, 0, 100) / 100f * 0.55f;
        if (mobileGpu) sharpen = Math.min(sharpen, 0.16f);
        if (up > 0) {
            float baseSh = up == 1 ? 0.42f : (up == 3 ? 0.38f : 0.32f);
            float lowRes = 1f - MathUtils.clamp(opt.renderScale, 0.5f, 1f);
            sharpen += baseSh * (0.55f + 1.8f * lowRes);
        }
        if (opt.aaMode >= 3) sharpen += 0.10f;
        postShader.setUniformf("u_gpuRt", (!mobileGpu && opt.gpuRt > 0) ? 1f : 0f);
        postShader.setUniformf("u_aa", (float) MathUtils.clamp(opt.aaMode, 0, mobileGpu ? 1 : 3));
        postShader.setUniformf("u_upscaler", (float) up);
        postShader.setUniformf("u_sharpen", sharpen);
        postShader.setUniformf("u_seasonTint", env.seasonTint.x, env.seasonTint.y, env.seasonTint.z);
        postShader.setUniformf("u_cloud", env.cloud);
        // 1.9.3: precipitation/snow screen overlay is environmental — suppressed under roofs and in caves
        float expTarget = MathUtils.clamp(opt.skyExposure, 0f, 1f);
        skyExposureSm += (expTarget - skyExposureSm) * Math.min(1f, Math.max(0f, opt.deltaSeconds) * 6f);
        if (Math.abs(skyExposureSm - expTarget) < 0.004f) skyExposureSm = expTarget;
        postShader.setUniformf("u_precip", env.precip * skyExposureSm);
        postShader.setUniformf("u_snow", env.snow * skyExposureSm);
        postShader.setUniformf("u_thunder", env.thunder);
        postShader.setUniformf("u_lightning", env.lightning);
        postShader.setUniformf("u_fogAmt", env.fogAmt);
        postShader.setUniformf("u_wet", env.wet);
        postShader.setUniformf("u_frameGen", fgOn);
        postShader.setUniformf("u_fgShift", fgX, fgY);
        postShader.setUniformf("u_packGrade", opt.packSat, opt.packContrast, opt.packBright, opt.packWarmth);
        postShader.setUniformf("u_packVignette", opt.packVignette);
        fsQuad.render(postShader, GL20.GL_TRIANGLES);
        postShader.end();
        gl.glActiveTexture(GL20.GL_TEXTURE0);
        gl.glBindTexture(GL20.GL_TEXTURE_2D, 0);
        gl.glEnable(GL20.GL_DEPTH_TEST);
    }

    private void appendRemotes(PerspectiveCamera cam, RenderOptions opt) {
        for (int i = 0; i < opt.remotes.size; i++) {
            RemotePlayer rp = opt.remotes.get(i);
            if (!rp.initialized) continue;
            float remDx = rp.x - cam.position.x, remDz = rp.z - cam.position.z;
            if (remDx * remDx + remDz * remDz > 96f * 96f) continue;
            if (!cam.frustum.sphereInFrustum(rp.x, rp.y + 1.0f, rp.z, 1.6f)) continue;
            float walk = rp.moving ? (float) Math.sin(rp.walkPhase) * 0.62f : 0f;
            float breathe = (float) Math.sin(opt.timeSeconds * 1.7f + i * 1.3f) * 0.012f;
            float[] rob = rp.robe;
            float rr = rob[0], rg = rob[1], rb = rob[2];
            float[] pants = {0.16f, 0.18f, 0.20f};
            float[] skin = {0.89f, 0.84f, 0.75f};
            float[] hat = {0.45f, 0.38f, 0.28f};
            float[] darkHat = {0.30f, 0.25f, 0.19f};
            // legs (pivot at hip 0.78)
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, -0.14f, 0.78f, 0f, walk, -0.39f, 0.24f, 0.78f, 0.26f, pants);
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, 0.14f, 0.78f, 0f, -walk, -0.39f, 0.24f, 0.78f, 0.26f, pants);
            // robe / torso
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, 0f, 1.12f, 0f, 0f, 0f, 0.52f, 0.74f, 0.30f, rgb(rr * 0.94f, rg * 0.94f, rb * 0.94f));
            // inner collar
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, 0f, 1.42f, 0.035f, 0f, 0f, 0.30f, 0.14f, 0.28f, skin);
            // arms
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, -0.37f, 1.40f, 0f, -walk * 0.8f, -0.32f, 0.20f, 0.66f, 0.24f, rgb(rr * 0.82f, rg * 0.82f, rb * 0.82f));
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, 0.37f, 1.40f, 0f, walk * 0.8f, -0.32f, 0.20f, 0.66f, 0.24f, rgb(rr * 0.82f, rg * 0.82f, rb * 0.82f));
            // head
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, 0f, 1.66f, 0f, 0f, 0f, 0.42f, 0.44f, 0.42f, skin);
            // bamboo hat brim + crown
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, 0f, 1.89f, 0f, 0f, 0f, 0.82f, 0.075f, 0.82f, hat);
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, 0f, 1.96f, 0f, 0f, 0f, 0.40f, 0.16f, 0.40f, darkHat);
            // ribbon accent
            drawPart(cam, rp, rp.x, rp.y + breathe, rp.z, rp.yaw, 0f, 1.50f, 0.16f, 0f, 0f, 0.16f, 0.10f, 0.06f, rgb(Math.min(1f, rr + 0.15f), Math.min(1f, rg + 0.12f), Math.min(1f, rb + 0.10f)));
        }
    }

    /** Draws the player's own selected/uploaded character model (F5 third-person). */
    private void appendSelf(PerspectiveCamera cam, RenderOptions opt) {
        CharacterModel m = opt.selfModel;
        float walk = (float) Math.sin(opt.selfWalk) * 0.62f;
        float breathe = (float) Math.sin(opt.timeSeconds * 1.7f) * 0.012f;
        for (int i = 0; i < m.parts.size(); i++) {
            CharacterModel.Part p = m.parts.get(i);
            float rotX = p.anim(walk);
            partMatrix.set(cam.combined).translate(opt.selfX, opt.selfY + breathe, opt.selfZ).rotate(Vector3.Y, opt.selfYaw - 180f)
                    .translate(p.px, p.py, p.pz).rotate(Vector3.X, (float) Math.toDegrees(rotX))
                    .translate(p.ox, p.oy, p.oz).scale(p.sx, p.sy, p.sz);
            appendCube(partMatrix, p.r, p.g, p.b);
        }
    }

    private void drawPart(PerspectiveCamera cam, RemotePlayer rp, float wx, float wy, float wz, float yaw,
                          float lx, float ly, float lz, float rotX, float offsetY,
                          float sx, float sy, float sz, float[] col) {
        drawPartRaw(cam, wx, wy, wz, yaw, lx, ly, lz, rotX, offsetY, sx, sy, sz, col);
    }

    /** 1.7.0: uniform scale applied to box figures while drawing (0.64 for baby villagers, 1 otherwise). */
    private float mobScale = 1f;
    /** 1.9.10: per-figure base matrix cache — consecutive drawPartRaw calls of one mob share wx/wy/wz/yaw/scale. */
    private final Matrix4 partBase = new Matrix4();
    private boolean partBaseValid = false;
    private float partBaseWx, partBaseWy, partBaseWz, partBaseYaw, partBaseScale;

    private void drawPartRaw(PerspectiveCamera cam, float wx, float wy, float wz, float yaw,
                             float lx, float ly, float lz, float rotX, float offsetY,
                             float sx, float sy, float sz, float[] col) {
        float baseYaw = yaw - 180f;
        if (!partBaseValid || wx != partBaseWx || wy != partBaseWy || wz != partBaseWz
                || baseYaw != partBaseYaw || mobScale != partBaseScale) {
            // 1.10.19 fix: vertices are baked in WORLD space; the shader multiplies by u_projView once.
            // (Setting cam.combined here projected twice and made every box figure / drop / arrow invisible.)
            partBase.idt().translate(wx, wy, wz).scale(mobScale, mobScale, mobScale).rotate(Vector3.Y, baseYaw);
            partBaseWx = wx; partBaseWy = wy; partBaseWz = wz; partBaseYaw = baseYaw; partBaseScale = mobScale;
            partBaseValid = true;
        }
        partMatrix.set(partBase).translate(lx, ly, lz);
        if (rotX != 0f) partMatrix.rotate(Vector3.X, (float) Math.toDegrees(rotX));
        partMatrix.translate(0f, offsetY, 0f).scale(sx, sy, sz);
        // 1.9.7: bake the transformed box (world position + face shade × part tint) into the shared figure buffer.
        appendCube(partMatrix, col[0], col[1], col[2]);
    }

    /** Appends one transformed 36-vertex box to the frame's figure batch. Vertex colors = cube face shade × tint. */
    private void appendCube(Matrix4 m, float cr, float cg, float cb) {
        int need = figureN + 36 * 9;
        if (need > figureVerts.length) {
            int cap = figureVerts.length;
            while (cap < need) cap = cap + (cap >> 1);
            figureVerts = java.util.Arrays.copyOf(figureVerts, cap);
        }
        final float[] out = figureVerts;
        final float[] src = cubeUnit;
        final float[] mv = m.val;
        final float m00 = mv[Matrix4.M00], m01 = mv[Matrix4.M01], m02 = mv[Matrix4.M02], m03 = mv[Matrix4.M03];
        final float m10 = mv[Matrix4.M10], m11 = mv[Matrix4.M11], m12 = mv[Matrix4.M12], m13 = mv[Matrix4.M13];
        final float m20 = mv[Matrix4.M20], m21 = mv[Matrix4.M21], m22 = mv[Matrix4.M22], m23 = mv[Matrix4.M23];
        int n = figureN;
        for (int i = 0; i < 36 * 9; i += 9) {
            float x = src[i], y = src[i + 1], z = src[i + 2];
            out[n++] = m00 * x + m01 * y + m02 * z + m03;
            out[n++] = m10 * x + m11 * y + m12 * z + m13;
            out[n++] = m20 * x + m21 * y + m22 * z + m23;
            out[n++] = src[i + 3];
            out[n++] = src[i + 4];
            float sh = src[i + 5];
            out[n++] = sh * cr;
            out[n++] = sh * cg;
            out[n++] = sh * cb;
            out[n++] = 0f;
        }
        figureN = n;
    }

    private void renderFigures(PerspectiveCamera cam, RenderOptions opt, Env env, GL20 gl) {
        boolean hasRemotes = opt.remotes != null && opt.remotes.size > 0;
        boolean hasSelf = opt.thirdPerson && opt.selfModel != null;
        boolean hasMobs = opt.mobs != null && opt.mobs.size > 0;
        boolean hasDrops = opt.drops != null && opt.drops.size > 0;
        if (!hasRemotes && !hasSelf && !hasMobs && !hasDrops) return;
        figureN = 0;
        partBaseValid = false; // camera matrix changes every frame -> base cache must rebuild once per frame
        if (hasRemotes) appendRemotes(cam, opt);
        if (hasSelf) appendSelf(cam, opt);
        if (hasMobs || hasDrops) appendMobs(cam, opt);
        if (figureN == 0) return;
        int vertexCount = figureN / 9;
        if (figureMesh == null || figureMeshCap < vertexCount) {
            int cap = Math.max(4096, Integer.highestOneBit(Math.max(1, vertexCount - 1)) << 1);
            if (figureMesh != null) figureMesh.dispose();
            figureMesh = new Mesh(false, cap, 0,
                    new VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
                    new VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, "a_texCoord0"),
                    new VertexAttribute(VertexAttributes.Usage.ColorUnpacked, 4, "a_color"));
            figureMeshCap = cap;
        }
        figureMesh.setVertices(figureVerts, 0, figureN);
        gl.glEnable(GL20.GL_DEPTH_TEST);
        gl.glEnable(GL20.GL_CULL_FACE);
        gl.glCullFace(GL20.GL_BACK);
        gl.glDisable(GL20.GL_BLEND);
        atlas.bind(0);
        worldShader.begin();
        worldShader.setUniformMatrix("u_projView", cam.combined);
        worldShader.setUniformf("u_camPos", cam.position.x, cam.position.y, cam.position.z);
        worldShader.setUniformf("u_wave", 0f);
        worldShader.setUniformf("u_time", opt.timeSeconds);
        worldShader.setUniformf("u_fogDensity", 0f);
        worldShader.setUniformf("u_fogColor", env.fog.x, env.fog.y, env.fog.z);
        worldShader.setUniformf("u_light", env.light.x, env.light.y, env.light.z);
        worldShader.setUniformf("u_alpha", 1f);
        worldShader.setUniformf("u_emissive", 0f);
        worldShader.setUniformf("u_tint", 1f, 1f, 1f);
        worldShader.setUniformf("u_seasonTint", env.seasonTint.x, env.seasonTint.y, env.seasonTint.z);
        worldShader.setUniformf("u_wet", 0f);
        worldShader.setUniformf("u_lnum", 0f);
        worldShader.setUniformi("u_tex", 0);
        figureMesh.render(worldShader, GL20.GL_TRIANGLES);
        worldShader.end();
    }

    /**
     * 1.9.5 Android 性能：生物/远程玩家渲染所有颜色不再每帧 new float[]，改用 256 槽环形临时池。
     * drawPartRaw 只同步读取 r/g/b 三个分量，环形槽远多于单个模型使用的颜色数，零 GC 压力。
     */
    private static final float[][] COLOR_RING = new float[256][3];
    private static int colorRingIdx = 0;
    private static float[] rgb(float r, float g, float b) {
        colorRingIdx = (colorRingIdx + 1) & 255;
        float[] c = COLOR_RING[colorRingIdx];
        c[0] = r; c[1] = g; c[2] = b;
        return c;
    }

    private static float[] hurtTint(float[] c, float hurt) {
        if (hurt <= 0f) return c;
        return rgb(c[0] + (1f - c[0]) * hurt * 0.65f, c[1] * (1f - hurt * 0.45f), c[2] * (1f - hurt * 0.45f));
    }

    /** 1.10.19: material colour used for dropped item mini cubes (no per-frame allocations). */
    private static float[] dropColor(int id) {
        if (id == Blocks.GRASS || id == Blocks.LEAVES || id == Blocks.WHEAT || id == Blocks.RICE || id == Blocks.CORN) return rgb(0.38f, 0.60f, 0.30f);
        if (id == Blocks.DIRT) return rgb(0.46f, 0.33f, 0.22f);
        if (id == Blocks.STONE || id == Blocks.STONE_DARK || id == Blocks.STONE_BRICKS || id == Blocks.MOSS_STONE) return rgb(0.56f, 0.58f, 0.58f);
        if (id == Blocks.SAND) return rgb(0.84f, 0.78f, 0.58f);
        if (id == Blocks.LOG || id == Blocks.PLUM_LOG || id == Blocks.PEACH_LOG || id == Blocks.CHERRY_LOG || id == Blocks.WILLOW_LOG) return rgb(0.42f, 0.29f, 0.18f);
        if (id == Blocks.PLANKS || id == Blocks.DARK_PLANKS) return rgb(0.72f, 0.56f, 0.36f);
        if (id == Blocks.COAL || id == Blocks.CHARCOAL) return rgb(0.16f, 0.17f, 0.19f);
        if (id == Blocks.IRON_INGOT || id == Blocks.IRON_ORE) return rgb(0.78f, 0.80f, 0.82f);
        if (id == Blocks.GOLD_INGOT || id == Blocks.GOLD_ORE) return rgb(0.94f, 0.76f, 0.28f);
        if (id == Blocks.DIAMOND || id == Blocks.DIAMOND_ORE) return rgb(0.40f, 0.84f, 0.88f);
        if (id == Blocks.EMERALD || id == Blocks.EMERALD_ORE) return rgb(0.28f, 0.76f, 0.44f);
        if (id == Blocks.SILVER_ORE || id == Blocks.SILVER) return rgb(0.80f, 0.84f, 0.88f);
        if (id == Blocks.WHITE_WOOL) return rgb(0.92f, 0.91f, 0.88f);
        if (id == Blocks.BEAST_HIDE) return rgb(0.50f, 0.34f, 0.22f);
        if (id == Blocks.BEAST_MEAT) return rgb(0.82f, 0.42f, 0.38f);
        if (id == Blocks.WHEAT_SEED || id == Blocks.RICE_SEED || id == Blocks.CORN_SEED) return rgb(0.86f, 0.78f, 0.44f);
        if (id == Blocks.RAW_FISH) return rgb(0.55f, 0.76f, 0.86f);
        if (id == Blocks.COOKED_FISH) return rgb(0.88f, 0.58f, 0.28f);
        if (id == Blocks.SOUL_ORB) return rgb(0.42f, 0.80f, 0.94f);
        if (id == Blocks.IMMORTAL_ESSENCE) return rgb(0.96f, 0.82f, 0.42f);
        if (id == Blocks.INK_CRYSTAL) return rgb(0.24f, 0.32f, 0.38f);
        if (id == Blocks.COPPER_ORE || id == Blocks.COPPER_INGOT) return rgb(0.80f, 0.50f, 0.30f);
        switch (id & 7) {
            case 0: return rgb(0.74f, 0.68f, 0.52f);
            case 1: return rgb(0.56f, 0.64f, 0.72f);
            case 2: return rgb(0.42f, 0.62f, 0.50f);
            case 3: return rgb(0.78f, 0.56f, 0.42f);
            case 4: return rgb(0.64f, 0.54f, 0.74f);
            case 5: return rgb(0.82f, 0.74f, 0.44f);
            case 6: return rgb(0.48f, 0.52f, 0.56f);
            default: return rgb(0.68f, 0.60f, 0.48f);
        }
    }

    /** Renders deer, boars and ink-wolves with simple ink-wash box silhouettes, mirrored to their yaw. */
    private void appendMobs(PerspectiveCamera cam, RenderOptions opt) {
        float mobCull = Math.max(48f, opt.entityDistance);
        if (opt.mobs != null) for (int i = 0; i < opt.mobs.size; i++) {
            Mob m = opt.mobs.get(i);
            if (!m.alive) continue;
            float mobDx = m.x - cam.position.x, mobDz = m.z - cam.position.z;
            if (mobDx * mobDx + mobDz * mobDz > mobCull * mobCull) continue;
            // 1.9.7: batched figure CPU transform only for mobs actually inside the view frustum (skip behind-camera ones).
            if (!cam.frustum.sphereInFrustum(m.x, m.y + 1.1f, m.z, 2.6f)) continue;
            float walk = (float) Math.sin(m.walkPhase) * 0.6f;
            float bob = (float) Math.sin(opt.timeSeconds * 2.1f + i * 1.7f) * 0.015f;
            float hurt = Math.min(1f, m.hurtFlash * 3.2f);
            // 1.9.4 fix: mob models face local -Z while drawPartRaw subtracts 180°, so pass yaw+180 →
            // animals now face their walking direction (no more walking backwards).
            float wx = m.x, wy = m.y + bob, wz = m.z, yaw = m.yaw + 180f;
            if (m.type == Mob.DEER) {
                float[] coat = hurtTint(rgb(0.64f, 0.49f, 0.33f), hurt);
                float[] belly = hurtTint(rgb(0.90f, 0.85f, 0.74f), hurt);
                float[] dark = hurtTint(rgb(0.38f, 0.28f, 0.19f), hurt);
                // legs
                drawPartRaw(cam, wx, wy, wz, yaw, -0.15f, 0.62f, -0.28f, walk, -0.31f, 0.11f, 0.62f, 0.11f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.15f, 0.62f, -0.28f, -walk, -0.31f, 0.11f, 0.62f, 0.11f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.15f, 0.62f, 0.28f, -walk, -0.31f, 0.11f, 0.62f, 0.11f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.15f, 0.62f, 0.28f, walk, -0.31f, 0.11f, 0.62f, 0.11f, dark);
                // torso + belly
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.86f, 0f, 0f, 0f, 0.44f, 0.42f, 0.92f, coat);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.70f, 0.02f, 0f, 0f, 0.36f, 0.14f, 0.74f, belly);
                // neck + head
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.10f, -0.38f, -0.35f, 0f, 0.20f, 0.46f, 0.20f, coat);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.36f, -0.54f, 0f, 0f, 0.24f, 0.24f, 0.34f, coat);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.30f, -0.72f, 0f, 0f, 0.16f, 0.14f, 0.12f, dark);
                // ears + antlers
                drawPartRaw(cam, wx, wy, wz, yaw, -0.16f, 1.45f, -0.50f, 0f, 0f, 0.06f, 0.12f, 0.07f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.16f, 1.45f, -0.50f, 0f, 0f, 0.06f, 0.12f, 0.07f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.10f, 1.56f, -0.50f, 0f, 0f, 0.045f, 0.30f, 0.045f, belly);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.10f, 1.56f, -0.50f, 0f, 0f, 0.045f, 0.30f, 0.045f, belly);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.17f, 1.66f, -0.50f, 0f, 0f, 0.20f, 0.045f, 0.045f, belly);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.17f, 1.66f, -0.50f, 0f, 0f, 0.20f, 0.045f, 0.045f, belly);
                // tail
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.92f, 0.48f, 0.5f, 0f, 0.10f, 0.10f, 0.16f, belly);
            } else if (m.type == Mob.BOAR) {
                float[] coat = hurtTint(rgb(0.50f, 0.37f, 0.28f), hurt);
                float[] dark = hurtTint(rgb(0.33f, 0.24f, 0.18f), hurt);
                float[] tusk = rgb(0.94f, 0.90f, 0.80f);
                float[] snout = hurtTint(rgb(0.62f, 0.44f, 0.40f), hurt);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.18f, 0.42f, -0.26f, walk, -0.21f, 0.14f, 0.42f, 0.14f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.18f, 0.42f, -0.26f, -walk, -0.21f, 0.14f, 0.42f, 0.14f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.18f, 0.42f, 0.26f, -walk, -0.21f, 0.14f, 0.42f, 0.14f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.18f, 0.42f, 0.26f, walk, -0.21f, 0.14f, 0.42f, 0.14f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.56f, 0f, 0f, 0f, 0.56f, 0.50f, 0.92f, coat);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.62f, -0.56f, 0.1f, 0f, 0.42f, 0.40f, 0.34f, coat);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.52f, -0.78f, 0f, 0f, 0.24f, 0.18f, 0.12f, snout);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.14f, 0.64f, -0.74f, 0f, 0f, 0.05f, 0.14f, 0.05f, tusk);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.14f, 0.64f, -0.74f, 0f, 0f, 0.05f, 0.14f, 0.05f, tusk);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.22f, 0.86f, -0.44f, 0f, 0f, 0.08f, 0.14f, 0.08f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.22f, 0.86f, -0.44f, 0f, 0f, 0.08f, 0.14f, 0.08f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.70f, 0.48f, 0f, 0f, 0.06f, 0.20f, 0.06f, dark);
            } else if (m.type == Mob.WOLF) {
                float[] coat = hurtTint(rgb(0.50f, 0.53f, 0.60f), hurt);
                float[] belly = hurtTint(rgb(0.68f, 0.69f, 0.70f), hurt);
                float[] dark = hurtTint(rgb(0.22f, 0.23f, 0.26f), hurt);
                float[] eye = m.aggro ? rgb(1.0f, 0.72f, 0.28f) : rgb(0.90f, 0.86f, 0.56f);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.15f, 0.56f, -0.28f, walk, -0.28f, 0.12f, 0.56f, 0.12f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.15f, 0.56f, -0.28f, -walk, -0.28f, 0.12f, 0.56f, 0.12f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.15f, 0.56f, 0.28f, -walk, -0.28f, 0.12f, 0.56f, 0.12f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.15f, 0.56f, 0.28f, walk, -0.28f, 0.12f, 0.56f, 0.12f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.78f, 0f, 0f, 0f, 0.42f, 0.44f, 0.94f, coat);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.62f, 0.02f, 0f, 0f, 0.34f, 0.14f, 0.76f, belly);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.08f, -0.50f, 0f, 0f, 0.34f, 0.32f, 0.36f, coat);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.00f, -0.74f, 0f, 0f, 0.20f, 0.18f, 0.20f, belly);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.02f, -0.85f, 0f, 0f, 0.09f, 0.07f, 0.05f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.12f, 1.27f, -0.48f, 0f, 0f, 0.09f, 0.16f, 0.09f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.12f, 1.27f, -0.48f, 0f, 0f, 0.09f, 0.16f, 0.09f, dark);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.10f, 1.13f, -0.69f, 0f, 0f, 0.06f, 0.05f, 0.04f, eye);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.10f, 1.13f, -0.69f, 0f, 0f, 0.06f, 0.05f, 0.04f, eye);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.86f, 0.56f, 0.5f + (float) Math.sin(opt.timeSeconds * 6f + i) * 0.12f, 0f, 0.12f, 0.12f, 0.44f, coat);
            } else if (m.isAquatic()) {
                mobScale = 1f;
                // 1.10.19 fish: sleek three-part body, swishing tail fin, side fins and eyes
                float[] bodyC, bellyC, finC, darkC;
                if (m.type == Mob.CARP) {
                    bodyC = hurtTint(rgb(0.80f, 0.46f, 0.20f), hurt); bellyC = hurtTint(rgb(0.95f, 0.82f, 0.58f), hurt);
                    finC = hurtTint(rgb(0.62f, 0.30f, 0.12f), hurt); darkC = rgb(0.10f, 0.07f, 0.05f);
                } else if (m.type == Mob.CRUCIAN) {
                    bodyC = hurtTint(rgb(0.56f, 0.64f, 0.56f), hurt); bellyC = hurtTint(rgb(0.88f, 0.91f, 0.82f), hurt);
                    finC = hurtTint(rgb(0.38f, 0.44f, 0.40f), hurt); darkC = rgb(0.08f, 0.10f, 0.09f);
                } else {
                    bodyC = hurtTint(rgb(0.94f, 0.91f, 0.84f), hurt); bellyC = hurtTint(rgb(0.98f, 0.96f, 0.92f), hurt);
                    finC = hurtTint(rgb(0.88f, 0.24f, 0.15f), hurt); darkC = rgb(0.08f, 0.08f, 0.09f);
                }
                float tailSwing = (float) Math.sin(opt.timeSeconds * 8.5f + i * 1.9f + m.id) * 0.55f;
                float sway = (float) Math.sin(opt.timeSeconds * 3.1f + i) * 0.02f;
                mb(cam, wx, wy, wz, yaw, 0f, 0.36f + sway, 0f, 0.30f, 0.34f, 0.74f, bodyC);
                mb(cam, wx, wy, wz, yaw, 0f, 0.26f + sway, -0.04f, 0.22f, 0.14f, 0.58f, bellyC);
                mb(cam, wx, wy, wz, yaw, 0f, 0.39f + sway, -0.42f, 0.26f, 0.25f, 0.20f, bodyC);
                drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.36f + sway, 0.47f, tailSwing, 0f, 0.055f, 0.34f, 0.30f, finC);
                mb(cam, wx, wy, wz, yaw, 0f, 0.58f + sway, -0.02f, 0.05f, 0.16f, 0.28f, finC);
                drawPartRaw(cam, wx, wy, wz, yaw, -0.19f, 0.30f + sway, -0.08f, 0.35f, 0f, 0.22f, 0.05f, 0.16f, finC);
                drawPartRaw(cam, wx, wy, wz, yaw, 0.19f, 0.30f + sway, -0.08f, 0.35f, 0f, 0.22f, 0.05f, 0.16f, finC);
                mb(cam, wx, wy, wz, yaw, -0.11f, 0.45f + sway, -0.525f, 0.06f, 0.06f, 0.03f, darkC);
                mb(cam, wx, wy, wz, yaw, 0.11f, 0.45f + sway, -0.525f, 0.06f, 0.06f, 0.03f, darkC);
                if (m.type == Mob.KOI) {
                    mb(cam, wx, wy, wz, yaw, 0f, 0.54f + sway, -0.12f, 0.32f, 0.04f, 0.24f, finC);
                    mb(cam, wx, wy, wz, yaw, 0f, 0.53f + sway, 0.20f, 0.28f, 0.04f, 0.20f, finC);
                }
            } else {
                renderExtraMob(cam, m, wx, wy + m.hoverOffset(), wz, yaw, walk, hurt, opt.timeSeconds + i * 1.3f);
            }
        }
        // 1.10.19: dropped item entities — spinning miniature 3D cubes with gentle bob
        if (opt.drops != null && opt.drops.size > 0) {
            for (int i = 0; i < opt.drops.size; i++) {
                ItemDrop d = opt.drops.get(i);
                if (d == null || !d.alive) continue;
                float ddx = d.x - cam.position.x, ddz = d.z - cam.position.z;
                if (ddx * ddx + ddz * ddz > mobCull * mobCull) continue;
                if (!cam.frustum.sphereInFrustum(d.x, d.y + 0.25f, d.z, 0.8f)) continue;
                float[] c = dropColor(d.id);
                float bobY = d.y + 0.20f + (float) Math.sin(opt.timeSeconds * 2.8f + d.spin * 0.05f) * 0.055f;
                float spin = d.spin + opt.timeSeconds * 95f + 180f;
                drawPartRaw(cam, d.x, bobY, d.z, spin, 0f, 0.13f, 0f, 0.35f, 0f, 0.23f, 0.23f, 0.23f, c);
                float[] hi = rgb(Math.min(1f, c[0] * 1.28f + 0.10f), Math.min(1f, c[1] * 1.28f + 0.10f), Math.min(1f, c[2] * 1.28f + 0.10f));
                drawPartRaw(cam, d.x, bobY, d.z, spin, 0f, 0.13f, 0f, -0.35f, 0f, 0.13f, 0.13f, 0.13f, hi);
            }
        }
        // 1.9.4: flying arrows — slender 3D shafts with iron heads and fletching
        if (opt.arrows != null && opt.arrows.size > 0) {
            float[] woodC = {0.56f, 0.38f, 0.20f}, ironC = {0.74f, 0.77f, 0.80f}, fletchC = {0.92f, 0.90f, 0.84f};
            for (int i = 0; i < opt.arrows.size; i++) {
                float[] a = opt.arrows.get(i);
                if (a == null || a.length < 6) continue;
                if (!cam.frustum.sphereInFrustum(a[0], a[1], a[2], 0.9f)) continue;
                float ayaw = (float) Math.toDegrees(Math.atan2(-a[3], -a[5])) + 180f;
                drawPartRaw(cam, a[0], a[1], a[2], ayaw, 0f, 0f, 0.02f, 0f, 0f, 0.055f, 0.055f, 0.88f, woodC);
                drawPartRaw(cam, a[0], a[1], a[2], ayaw, 0f, 0f, -0.46f, 0f, 0f, 0.11f, 0.11f, 0.18f, ironC);
                drawPartRaw(cam, a[0], a[1], a[2], ayaw, 0f, 0f, 0.40f, 0f, 0f, 0.15f, 0.05f, 0.20f, fletchC);
            }
        }
    }

    private void mb(PerspectiveCamera cam, float wx, float wy, float wz, float yaw, float x, float y, float z, float sx, float sy, float sz, float[] c) {
        drawPartRaw(cam, wx, wy, wz, yaw, x, y, z, 0f, 0f, sx, sy, sz, c);
    }

    private void ml(PerspectiveCamera cam, float wx, float wy, float wz, float yaw, float x, float topY, float z, float swing, float len, float w, float d, float[] c) {
        drawPartRaw(cam, wx, wy, wz, yaw, x, topY, z, swing, -len * 0.5f, w, len, d, c);
    }

    /** 1.10.14 地府鬼差与天庭神仙盒式人形：由统一的袍服/头冠/光环/披风部件拼合，各具辨识度。 */
    private void realmHumanoid(PerspectiveCamera cam, float wx, float wy, float wz, float yaw, float walk,
                               float s, float[] robe, float[] trim, float[] skin, float[] dark, float[] glow,
                               float[] hat, float[] capeCol, float t) {
        ml(cam, wx, wy, wz, yaw, -0.17f * s, 1.0f * s, 0f, walk, 1.0f * s, 0.17f * s, 0.19f * s, dark);
        ml(cam, wx, wy, wz, yaw, 0.17f * s, 1.0f * s, 0f, -walk, 1.0f * s, 0.17f * s, 0.19f * s, dark);
        mb(cam, wx, wy, wz, yaw, 0f, 0.48f * s, 0f, 0.62f * s, 0.62f * s, 0.40f * s, robe);      // 下摆
        mb(cam, wx, wy, wz, yaw, 0f, 1.02f * s, 0f, 0.56f * s, 0.74f * s, 0.34f * s, robe);      // 上身
        mb(cam, wx, wy, wz, yaw, 0f, 1.24f * s, 0f, 0.60f * s, 0.12f * s, 0.38f * s, trim);      // 腰带
        mb(cam, wx, wy, wz, yaw, 0f, 1.54f * s, -0.17f * s, 0.20f * s, 0.48f * s, 0.05f * s, trim); // 前襟
        mb(cam, wx, wy, wz, yaw, -0.34f * s, 1.66f * s, 0f, 0.28f * s, 0.24f * s, 0.38f * s, robe);
        mb(cam, wx, wy, wz, yaw, 0.34f * s, 1.66f * s, 0f, 0.28f * s, 0.24f * s, 0.38f * s, robe);
        drawPartRaw(cam, wx, wy, wz, yaw, -0.42f * s, 1.68f * s, 0f, walk * 0.7f + 0.18f, -0.46f * s, 0.15f * s, 0.86f * s, 0.18f * s, robe);
        drawPartRaw(cam, wx, wy, wz, yaw, 0.42f * s, 1.68f * s, 0f, -walk * 0.7f - 0.18f, -0.46f * s, 0.15f * s, 0.86f * s, 0.18f * s, robe);
        mb(cam, wx, wy, wz, yaw, 0f, 1.82f * s, 0f, 0.40f * s, 0.48f * s, 0.38f * s, skin);       // 头
        mb(cam, wx, wy, wz, yaw, -0.10f * s, 2.06f * s, -0.20f * s, 0.075f * s, 0.055f * s, 0.04f * s, glow);
        mb(cam, wx, wy, wz, yaw, 0.10f * s, 2.06f * s, -0.20f * s, 0.075f * s, 0.055f * s, 0.04f * s, glow);
        if (hat != null) {
            mb(cam, wx, wy, wz, yaw, 0f, 2.28f * s, 0.02f * s, 0.50f * s, 0.12f * s, 0.46f * s, hat);
            mb(cam, wx, wy, wz, yaw, 0f, 2.38f * s, 0.02f * s, 0.34f * s, 0.30f * s, 0.32f * s, hat);
        }
        mb(cam, wx, wy, wz, yaw, 0f, 1.70f * s, -0.21f * s, 0.30f * s, 0.09f * s, 0.06f * s, trim);
        if (capeCol != null) {
            drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.86f * s, 0.22f * s, 0.10f + (float) Math.sin(t * 2.0f) * 0.06f, -0.8f * s, 0.72f * s, 1.62f * s, 0.07f * s, capeCol);
        }
    }

    private void realmHalo(PerspectiveCamera cam, float wx, float wy, float wz, float yaw, float s, float[] col) {
        float z = 0.26f * s, y = 2.66f * s, r = 0.62f * s, th = 0.07f * s;
        mb(cam, wx, wy, wz, yaw, 0f, y + r, z, r * 2.1f, th, th, col);
        mb(cam, wx, wy, wz, yaw, 0f, y - r, z, r * 2.1f, th, th, col);
        mb(cam, wx, wy, wz, yaw, -r, y - r, z, th, r * 2.0f, th, col);
        mb(cam, wx, wy, wz, yaw, r, y - r, z, th, r * 2.0f, th, col);
    }

    private void renderRealmMob(PerspectiveCamera cam, Mob m, float wx, float wy, float wz, float yaw, float walk, float hurt, float t) {
        float[] whiteRobe = hurtTint(rgb(0.90f, 0.89f, 0.84f), hurt);
        float[] blackRobe = hurtTint(rgb(0.07f, 0.075f, 0.10f), hurt);
        float[] gold = hurtTint(rgb(0.82f, 0.62f, 0.20f), hurt);
        float[] paleGold = hurtTint(rgb(0.96f, 0.82f, 0.45f), hurt);
        float[] ink = hurtTint(rgb(0.10f, 0.10f, 0.12f), hurt);
        float[] paleSkin = hurtTint(rgb(0.86f, 0.80f, 0.70f), hurt);
        float[] ghostSkin = hurtTint(rgb(0.78f, 0.92f, 0.92f), hurt);
        float[] cyanGlow = rgb(0.45f, 0.95f, 0.98f);
        float[] redGlow = rgb(1.0f, 0.22f, 0.16f);
        float[] goldGlow = rgb(1.0f, 0.84f, 0.38f);
        if (m.type == Mob.GHOST) {
            float[] robe = hurtTint(rgb(0.55f, 0.80f, 0.82f), hurt);
            float[] mist = hurtTint(rgb(0.72f, 0.90f, 0.90f), hurt);
            float sway = (float) Math.sin(t * 2.6f + m.id) * 0.08f;
            mb(cam, wx, wy, wz, yaw, sway * 0.5f, 0.10f, 0.02f, 0.44f, 0.42f, 0.34f, mist);
            mb(cam, wx, wy, wz, yaw, sway, 0.46f, 0f, 0.56f, 0.72f, 0.38f, robe);
            mb(cam, wx, wy, wz, yaw, 0f, 1.04f, 0f, 0.46f, 0.28f, 0.32f, robe);
            mb(cam, wx, wy, wz, yaw, 0f, 1.32f, 0f, 0.40f, 0.42f, 0.36f, ghostSkin);
            mb(cam, wx, wy, wz, yaw, -0.10f, 1.54f, -0.19f, 0.075f, 0.06f, 0.04f, ink);
            mb(cam, wx, wy, wz, yaw, 0.10f, 1.54f, -0.19f, 0.075f, 0.06f, 0.04f, ink);
            mb(cam, wx, wy, wz, yaw, 0f, 1.38f, -0.19f, 0.10f, 0.08f, 0.04f, ink);
            drawPartRaw(cam, wx, wy, wz, yaw, -0.34f, 1.22f, -0.04f, -1.10f + sway, -0.32f, 0.10f, 0.58f, 0.12f, robe);
            drawPartRaw(cam, wx, wy, wz, yaw, 0.34f, 1.22f, -0.04f, -1.10f - sway, -0.32f, 0.10f, 0.58f, 0.12f, robe);
            mb(cam, wx, wy, wz, yaw, 0f, 1.72f, 0.06f, 0.44f, 0.07f, 0.36f, mist);
        } else if (m.type == Mob.BLACK_WARDEN || m.type == Mob.WHITE_WARDEN) {
            boolean isBlack = m.type == Mob.BLACK_WARDEN;
            float[] robe = isBlack ? blackRobe : whiteRobe;
            float[] trim = isBlack ? hurtTint(rgb(0.86f, 0.82f, 0.70f), hurt) : hurtTint(rgb(0.55f, 0.10f, 0.09f), hurt);
            float[] skin = isBlack ? hurtTint(rgb(0.88f, 0.90f, 0.90f), hurt) : hurtTint(rgb(0.95f, 0.90f, 0.85f), hurt);
            float[] hat = isBlack ? blackRobe : whiteRobe;
            float[] glow = isBlack ? cyanGlow : redGlow;
            float[] cape = isBlack ? null : hurtTint(rgb(0.72f, 0.16f, 0.13f), hurt);
            float s = 1.06f;
            realmHumanoid(cam, wx, wy, wz, yaw, walk, s, robe, trim, skin, ink, glow, hat, cape, t);
            mb(cam, wx, wy, wz, yaw, -0.10f * s, 1.99f * s, -0.205f * s, 0.11f * s, 0.11f * s, 0.04f * s, ink);
            mb(cam, wx, wy, wz, yaw, 0.10f * s, 1.99f * s, -0.205f * s, 0.11f * s, 0.11f * s, 0.04f * s, ink);
            mb(cam, wx, wy, wz, yaw, 0f, 1.86f * s, -0.215f * s, 0.13f * s, 0.039f * s, 0.04f * s, redGlow); // 红舌
            mb(cam, wx, wy, wz, yaw, 0f, 2.66f * s, 0.02f * s, 0.24f * s, 0.28f * s, 0.24f * s, trim);  // 高帽顶饰
            // 锁链（黑白无常拘魂链）
            mb(cam, wx, wy, wz, yaw, -0.46f * s, 0.78f * s, -0.20f * s, 0.10f * s, 0.66f * s, 0.10f * s, hurtTint(rgb(0.55f, 0.57f, 0.60f), hurt));
            mb(cam, wx, wy, wz, yaw, -0.46f * s, 0.70f * s, -0.20f * s, 0.20f * s, 0.10f * s, 0.20f * s, hurtTint(rgb(0.62f, 0.64f, 0.68f), hurt));
        } else if (m.type == Mob.BULL_HEAD) {
            float[] hide = hurtTint(rgb(0.34f, 0.25f, 0.19f), hurt);
            float[] dark = hurtTint(rgb(0.16f, 0.12f, 0.10f), hurt);
            float[] horn = hurtTint(rgb(0.88f, 0.84f, 0.72f), hurt);
            float[] robe = hurtTint(rgb(0.28f, 0.10f, 0.10f), hurt);
            float s = 1.14f;
            realmHumanoid(cam, wx, wy, wz, yaw, walk, s, robe, gold, hide, dark, redGlow, null, null, t);
            mb(cam, wx, wy, wz, yaw, 0f, 1.88f * s, -0.28f * s, 0.30f * s, 0.20f * s, 0.22f * s, hurtTint(rgb(0.46f, 0.34f, 0.27f), hurt)); // 牛吻
            mb(cam, wx, wy, wz, yaw, 0f, 1.90f * s, -0.40f * s, 0.20f * s, 0.07f * s, 0.05f * s, dark);
            mb(cam, wx, wy, wz, yaw, -0.34f * s, 2.22f * s, 0.02f * s, 0.13f * s, 0.26f * s, 0.13f * s, horn);
            mb(cam, wx, wy, wz, yaw, -0.46f * s, 2.40f * s, 0.02f * s, 0.22f * s, 0.13f * s, 0.13f * s, horn);
            mb(cam, wx, wy, wz, yaw, 0.34f * s, 2.22f * s, 0.02f * s, 0.13f * s, 0.26f * s, 0.13f * s, horn);
            mb(cam, wx, wy, wz, yaw, 0.46f * s, 2.40f * s, 0.02f * s, 0.22f * s, 0.13f * s, 0.13f * s, horn);
        } else if (m.type == Mob.HORSE_FACE) {
            float[] hide = hurtTint(rgb(0.40f, 0.30f, 0.22f), hurt);
            float[] dark = hurtTint(rgb(0.15f, 0.11f, 0.09f), hurt);
            float[] mane = hurtTint(rgb(0.08f, 0.07f, 0.08f), hurt);
            float[] robe = hurtTint(rgb(0.16f, 0.18f, 0.24f), hurt);
            float s = 1.12f;
            realmHumanoid(cam, wx, wy, wz, yaw, walk, s, robe, hurtTint(rgb(0.72f, 0.72f, 0.68f), hurt), hide, dark, cyanGlow, null, null, t);
            mb(cam, wx, wy, wz, yaw, 0f, 1.84f * s, -0.30f * s, 0.26f * s, 0.24f * s, 0.30f * s, hide); // 马面长吻
            mb(cam, wx, wy, wz, yaw, 0f, 1.84f * s, -0.46f * s, 0.18f * s, 0.12f * s, 0.08f * s, dark);
            mb(cam, wx, wy, wz, yaw, 0f, 2.22f * s, 0.10f * s, 0.10f * s, 0.48f * s, 0.20f * s, mane); // 鬃毛
            mb(cam, wx, wy, wz, yaw, -0.15f * s, 2.30f * s, 0.0f, 0.08f * s, 0.18f * s, 0.08f * s, hide);
            mb(cam, wx, wy, wz, yaw, 0.15f * s, 2.30f * s, 0.0f, 0.08f * s, 0.18f * s, 0.08f * s, hide);
        } else if (m.type == Mob.YAMA) {
            float[] black = hurtTint(rgb(0.06f, 0.055f, 0.07f), hurt);
            float[] crimson = hurtTint(rgb(0.42f, 0.07f, 0.06f), hurt);
            float[] skin = hurtTint(rgb(0.46f, 0.24f, 0.18f), hurt);
            float[] beard = hurtTint(rgb(0.08f, 0.07f, 0.07f), hurt);
            float s = 1.5f;
            realmHumanoid(cam, wx, wy, wz, yaw, walk, s, black, gold, skin, ink, redGlow, black, crimson, t);
            realmHalo(cam, wx, wy, wz, yaw, s, crimson);
            // 冕旒帝冠
            mb(cam, wx, wy, wz, yaw, 0f, 2.50f * s, 0.02f * s, 0.62f * s, 0.11f * s, 0.56f * s, gold);
            for (int i = -2; i <= 2; i++) {
                mb(cam, wx, wy, wz, yaw, i * 0.11f * s, 2.36f * s, -0.22f * s, 0.035f * s, 0.22f * s, 0.035f * s, paleGold);
            }
            // 长须与怒眉
            mb(cam, wx, wy, wz, yaw, 0f, 1.62f * s, -0.21f * s, 0.30f * s, 0.34f * s, 0.10f * s, beard);
            mb(cam, wx, wy, wz, yaw, -0.11f * s, 2.16f * s, -0.21f * s, 0.14f * s, 0.045f * s, 0.05f * s, beard);
            mb(cam, wx, wy, wz, yaw, 0.11f * s, 2.16f * s, -0.21f * s, 0.14f * s, 0.045f * s, 0.05f * s, beard);
            // 手持镇魂笏板
            mb(cam, wx, wy, wz, yaw, 0.52f * s, 0.84f * s, -0.34f * s, 0.10f * s, 0.62f * s, 0.06f * s, paleGold);
        } else if (m.type == Mob.HEAVEN_SOLDIER || m.type == Mob.HEAVEN_GENERAL) {
            boolean general = m.type == Mob.HEAVEN_GENERAL;
            float s = general ? 1.26f : 1.0f;
            float[] armor = general ? hurtTint(rgb(0.76f, 0.54f, 0.16f), hurt) : gold;
            float[] cape = general ? hurtTint(rgb(0.58f, 0.10f, 0.08f), hurt) : null;
            float[] helm = hurtTint(rgb(0.82f, 0.68f, 0.30f), hurt);
            realmHumanoid(cam, wx, wy, wz, yaw, walk, s, armor, paleGold, hurtTint(rgb(0.76f, 0.62f, 0.50f), hurt), ink, goldGlow, helm, cape, t);
            // 盔缨与肩吞
            mb(cam, wx, wy, wz, yaw, 0f, 2.70f * s, 0.02f * s, 0.09f * s, 0.28f * s, 0.09f * s, hurtTint(rgb(0.78f, 0.16f, 0.12f), hurt));
            mb(cam, wx, wy, wz, yaw, -0.40f * s, 1.62f * s, 0f, 0.36f * s, 0.20f * s, 0.42f * s, paleGold);
            mb(cam, wx, wy, wz, yaw, 0.40f * s, 1.62f * s, 0f, 0.36f * s, 0.20f * s, 0.42f * s, paleGold);
            // 神兵长枪 / 方天画戟
            float px = 0.50f * s;
            drawPartRaw(cam, wx, wy, wz, yaw, px, 1.72f * s, -0.20f * s, 0f, -0.92f * s, 0.055f * s, 2.42f * s, 0.055f * s, hurtTint(rgb(0.36f, 0.26f, 0.16f), hurt));
            mb(cam, wx, wy, wz, yaw, px, 2.74f * s, -0.20f * s, 0.11f * s, 0.34f * s, 0.07f * s, hurtTint(rgb(0.90f, 0.92f, 0.95f), hurt));
            if (general) {
                mb(cam, wx, wy, wz, yaw, px - 0.13f * s, 2.80f * s, -0.20f * s, 0.16f * s, 0.10f * s, 0.05f * s, paleGold);
                mb(cam, wx, wy, wz, yaw, px + 0.13f * s, 2.80f * s, -0.20f * s, 0.16f * s, 0.10f * s, 0.05f * s, paleGold);
            }
        } else if (m.type == Mob.IMMORTAL) {
            float[] robe = hurtTint(rgb(0.82f, 0.90f, 0.88f), hurt);
            float[] trim = hurtTint(rgb(0.30f, 0.58f, 0.52f), hurt);
            float[] hair = hurtTint(rgb(0.10f, 0.10f, 0.12f), hurt);
            realmHumanoid(cam, wx, wy, wz, yaw, walk, 1.0f, robe, trim, paleSkin, hurtTint(rgb(0.55f, 0.72f, 0.70f), hurt), cyanGlow, hair, null, t);
            mb(cam, wx, wy, wz, yaw, 0f, 2.56f, 0.02f, 0.16f, 0.20f, 0.16f, hair);           // 道髻
            mb(cam, wx, wy, wz, yaw, 0.48f, 0.90f, -0.28f, 0.07f, 0.72f, 0.07f, trim);         // 拂尘柄
            mb(cam, wx, wy, wz, yaw, 0.48f, 1.62f, -0.28f, 0.22f, 0.26f, 0.18f, whiteRobe);      // 拂尘尾
            mb(cam, wx, wy, wz, yaw, 0f, 1.66f, -0.215f, 0.26f, 0.30f, 0.08f, hurtTint(rgb(0.92f, 0.92f, 0.90f), hurt)); // 白须
        } else if (m.type == Mob.TAISHANG_LAOJUN) {
            float[] robe = hurtTint(rgb(0.86f, 0.85f, 0.79f), hurt);
            float[] trim = hurtTint(rgb(0.52f, 0.58f, 0.62f), hurt);
            float[] silver = hurtTint(rgb(0.80f, 0.82f, 0.84f), hurt);
            float s = 1.46f;
            realmHumanoid(cam, wx, wy, wz, yaw, walk, s, robe, trim, paleSkin, hurtTint(rgb(0.66f, 0.68f, 0.70f), hurt), goldGlow, silver, null, t);
            realmHalo(cam, wx, wy, wz, yaw, s, hurtTint(rgb(0.72f, 0.92f, 0.95f), hurt));
            mb(cam, wx, wy, wz, yaw, 0f, 2.56f * s, 0.02f * s, 0.18f * s, 0.22f * s, 0.18f * s, silver);  // 道髻
            mb(cam, wx, wy, wz, yaw, 0f, 1.56f * s, -0.21f * s, 0.32f * s, 0.46f * s, 0.10f * s, hurtTint(rgb(0.94f, 0.94f, 0.92f), hurt)); // 长白须
            mb(cam, wx, wy, wz, yaw, 0.52f * s, 1.10f * s, -0.12f * s, 0.22f * s, 0.32f * s, 0.22f * s, hurtTint(rgb(0.78f, 0.58f, 0.22f), hurt)); // 紫金葫芦
            mb(cam, wx, wy, wz, yaw, 0.52f * s, 1.40f * s, -0.12f * s, 0.13f * s, 0.14f * s, 0.13f * s, hurtTint(rgb(0.78f, 0.58f, 0.22f), hurt));
        } else if (m.type == Mob.JADE_EMPEROR) {
            float[] robe = hurtTint(rgb(0.84f, 0.64f, 0.17f), hurt);
            float[] trim = hurtTint(rgb(0.66f, 0.12f, 0.09f), hurt);
            float[] beard = hurtTint(rgb(0.88f, 0.88f, 0.86f), hurt);
            float s = 1.48f;
            realmHumanoid(cam, wx, wy, wz, yaw, walk, s, robe, paleGold, hurtTint(rgb(0.86f, 0.74f, 0.56f), hurt), ink, goldGlow, gold, hurtTint(rgb(0.70f, 0.14f, 0.10f), hurt), t);
            realmHalo(cam, wx, wy, wz, yaw, s, goldGlow);
            mb(cam, wx, wy, wz, yaw, 0f, 2.50f * s, 0.02f * s, 0.68f * s, 0.12f * s, 0.58f * s, gold); // 冕板
            for (int i = -2; i <= 2; i++) {
                mb(cam, wx, wy, wz, yaw, i * 0.115f * s, 2.36f * s, -0.23f * s, 0.035f * s, 0.22f * s, 0.035f * s, paleGold);
            }
            mb(cam, wx, wy, wz, yaw, 0f, 1.60f * s, -0.21f * s, 0.28f * s, 0.36f * s, 0.09f * s, beard);
            mb(cam, wx, wy, wz, yaw, 0.54f * s, 1.22f * s, -0.22f * s, 0.08f * s, 0.46f * s, 0.08f * s, paleGold); // 玉笏
        } else if (m.type == Mob.YUANSHI_TIANZUN) {
            float[] robe = hurtTint(rgb(0.30f, 0.18f, 0.46f), hurt);
            float[] trim = hurtTint(rgb(0.88f, 0.74f, 0.36f), hurt);
            float[] hair = hurtTint(rgb(0.10f, 0.09f, 0.13f), hurt);
            float s = 1.48f;
            realmHumanoid(cam, wx, wy, wz, yaw, walk, s, robe, trim, paleSkin, hurtTint(rgb(0.22f, 0.14f, 0.32f), hurt), hurtTint(rgb(0.82f, 0.72f, 1.0f), hurt), null, hurtTint(rgb(0.20f, 0.10f, 0.32f), hurt), t);
            realmHalo(cam, wx, wy, wz, yaw, s, hurtTint(rgb(0.90f, 0.80f, 0.98f), hurt));
            mb(cam, wx, wy, wz, yaw, 0f, 2.30f * s, 0.02f * s, 0.46f * s, 0.18f * s, 0.42f * s, trim); // 莲花冠
            mb(cam, wx, wy, wz, yaw, 0f, 2.48f * s, 0.02f * s, 0.26f * s, 0.26f * s, 0.26f * s, trim);
            mb(cam, wx, wy, wz, yaw, 0f, 1.64f * s, -0.21f * s, 0.26f * s, 0.34f * s, 0.09f * s, hurtTint(rgb(0.92f, 0.92f, 0.94f), hurt)); // 银须
            // 三宝玉如意
            mb(cam, wx, wy, wz, yaw, 0.54f * s, 1.28f * s, -0.26f * s, 0.07f * s, 0.74f * s, 0.07f * s, paleGold);
            mb(cam, wx, wy, wz, yaw, 0.54f * s, 1.98f * s, -0.26f * s, 0.20f * s, 0.14f * s, 0.10f * s, hurtTint(rgb(0.55f, 0.90f, 0.82f), hurt));
        }
    }

    /** 1.6.0: horse, sheep, pig, cow, dog, chicken, duck, swallow, goose, villager, merchant and worker. */
    private void renderExtraMob(PerspectiveCamera cam, Mob m, float wx, float wy, float wz, float yaw, float walk, float hurt, float t) {
        mobScale = m.baby ? 0.62f : 1f;
        if (m.type >= Mob.GHOST && m.type <= Mob.YUANSHI_TIANZUN) {
            renderRealmMob(cam, m, wx, wy, wz, yaw, walk, hurt, t);
            mobScale = 1f;
            return;
        }
        if (m.type == Mob.HORSE) {
            float[] coat = hurtTint(rgb(0.47f, 0.31f, 0.19f), hurt);
            float[] dark = hurtTint(rgb(0.16f, 0.12f, 0.09f), hurt);
            float[] pale = hurtTint(rgb(0.72f, 0.57f, 0.42f), hurt);
            ml(cam, wx, wy, wz, yaw, -0.24f, 0.98f, -0.54f, walk, 0.96f, 0.17f, 0.19f, dark);
            ml(cam, wx, wy, wz, yaw, 0.24f, 0.98f, -0.54f, -walk, 0.96f, 0.17f, 0.19f, dark);
            ml(cam, wx, wy, wz, yaw, -0.24f, 0.98f, 0.54f, -walk, 0.96f, 0.17f, 0.19f, dark);
            ml(cam, wx, wy, wz, yaw, 0.24f, 0.98f, 0.54f, walk, 0.96f, 0.17f, 0.19f, dark);
            mb(cam, wx, wy, wz, yaw, 0f, 1.32f, 0f, 0.64f, 0.64f, 1.52f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 1.16f, 0f, 0.66f, 0.18f, 1.18f, pale);
            mb(cam, wx, wy, wz, yaw, 0f, 1.82f, -0.70f, 0.34f, 0.86f, 0.42f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 2.32f, -0.92f, 0.32f, 0.36f, 0.64f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 2.24f, -1.26f, 0.24f, 0.24f, 0.22f, pale);
            mb(cam, wx, wy, wz, yaw, -0.11f, 2.58f, -0.84f, 0.08f, 0.18f, 0.08f, dark);
            mb(cam, wx, wy, wz, yaw, 0.11f, 2.58f, -0.84f, 0.08f, 0.18f, 0.08f, dark);
            mb(cam, wx, wy, wz, yaw, 0f, 2.28f, -0.56f, 0.11f, 0.78f, 0.26f, dark);
            drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.52f, 0.84f, 0.32f + (float) Math.sin(t * 4.2f) * 0.14f, 0f, 0.11f, 0.72f, 0.14f, dark);
        } else if (m.type == Mob.SHEEP) {
            float[] wool = hurtTint(rgb(0.94f, 0.92f, 0.86f), hurt);
            float[] dark = hurtTint(rgb(0.21f, 0.20f, 0.19f), hurt);
            float[] cream = hurtTint(rgb(0.84f, 0.80f, 0.72f), hurt);
            ml(cam, wx, wy, wz, yaw, -0.20f, 0.48f, -0.36f, walk, 0.46f, 0.13f, 0.15f, dark);
            ml(cam, wx, wy, wz, yaw, 0.20f, 0.48f, -0.36f, -walk, 0.46f, 0.13f, 0.15f, dark);
            ml(cam, wx, wy, wz, yaw, -0.20f, 0.48f, 0.36f, -walk, 0.46f, 0.13f, 0.15f, dark);
            ml(cam, wx, wy, wz, yaw, 0.20f, 0.48f, 0.36f, walk, 0.46f, 0.13f, 0.15f, dark);
            mb(cam, wx, wy, wz, yaw, 0f, 0.80f, 0f, 0.72f, 0.62f, 1.04f, wool);
            mb(cam, wx, wy, wz, yaw, 0f, 1.13f, 0.08f, 0.56f, 0.16f, 0.74f, cream);
            mb(cam, wx, wy, wz, yaw, -0.42f, 0.84f, 0.18f, 0.10f, 0.40f, 0.44f, cream);
            mb(cam, wx, wy, wz, yaw, 0.42f, 0.84f, 0.18f, 0.10f, 0.40f, 0.44f, cream);
            mb(cam, wx, wy, wz, yaw, 0f, 0.95f, -0.62f, 0.34f, 0.36f, 0.36f, dark);
            mb(cam, wx, wy, wz, yaw, 0f, 1.16f, -0.60f, 0.30f, 0.14f, 0.26f, wool);
            mb(cam, wx, wy, wz, yaw, -0.20f, 0.94f, -0.64f, 0.10f, 0.12f, 0.10f, dark);
            mb(cam, wx, wy, wz, yaw, 0.20f, 0.94f, -0.64f, 0.10f, 0.12f, 0.10f, dark);
        } else if (m.type == Mob.PIG) {
            float[] coat = hurtTint(rgb(0.93f, 0.62f, 0.62f), hurt);
            float[] snout = hurtTint(rgb(0.98f, 0.74f, 0.74f), hurt);
            float[] hoof = hurtTint(rgb(0.40f, 0.27f, 0.25f), hurt);
            ml(cam, wx, wy, wz, yaw, -0.20f, 0.40f, -0.34f, walk, 0.38f, 0.14f, 0.15f, hoof);
            ml(cam, wx, wy, wz, yaw, 0.20f, 0.40f, -0.34f, -walk, 0.38f, 0.14f, 0.15f, hoof);
            ml(cam, wx, wy, wz, yaw, -0.20f, 0.40f, 0.34f, -walk, 0.38f, 0.14f, 0.15f, hoof);
            ml(cam, wx, wy, wz, yaw, 0.20f, 0.40f, 0.34f, walk, 0.38f, 0.14f, 0.15f, hoof);
            mb(cam, wx, wy, wz, yaw, 0f, 0.68f, 0f, 0.66f, 0.56f, 1.00f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 0.78f, -0.58f, 0.48f, 0.44f, 0.40f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 0.72f, -0.84f, 0.26f, 0.18f, 0.14f, snout);
            mb(cam, wx, wy, wz, yaw, -0.19f, 1.02f, -0.54f, 0.16f, 0.14f, 0.08f, coat);
            mb(cam, wx, wy, wz, yaw, 0.19f, 1.02f, -0.54f, 0.16f, 0.14f, 0.08f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 0.86f, 0.58f, 0.07f, 0.10f, 0.14f, snout);
            mb(cam, wx, wy, wz, yaw, 0f, 0.90f, 0.64f, 0.09f, 0.12f, 0.06f, coat);
        } else if (m.type == Mob.COW) {
            float[] coat = hurtTint(rgb(0.37f, 0.26f, 0.19f), hurt);
            float[] white = hurtTint(rgb(0.92f, 0.88f, 0.80f), hurt);
            float[] pink = hurtTint(rgb(0.90f, 0.63f, 0.62f), hurt);
            float[] horn = hurtTint(rgb(0.86f, 0.80f, 0.62f), hurt);
            ml(cam, wx, wy, wz, yaw, -0.24f, 0.76f, -0.48f, walk, 0.74f, 0.17f, 0.19f, coat);
            ml(cam, wx, wy, wz, yaw, 0.24f, 0.76f, -0.48f, -walk, 0.74f, 0.17f, 0.19f, coat);
            ml(cam, wx, wy, wz, yaw, -0.24f, 0.76f, 0.48f, -walk, 0.74f, 0.17f, 0.19f, coat);
            ml(cam, wx, wy, wz, yaw, 0.24f, 0.76f, 0.48f, walk, 0.74f, 0.17f, 0.19f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 1.10f, 0f, 0.68f, 0.68f, 1.28f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 1.20f, 0.18f, 0.70f, 0.38f, 0.44f, white);
            mb(cam, wx, wy, wz, yaw, 0.02f, 1.00f, -0.30f, 0.70f, 0.30f, 0.28f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 1.44f, -0.82f, 0.42f, 0.40f, 0.48f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 1.30f, -1.10f, 0.32f, 0.26f, 0.18f, pink);
            mb(cam, wx, wy, wz, yaw, -0.22f, 1.68f, -0.76f, 0.08f, 0.18f, 0.08f, horn);
            mb(cam, wx, wy, wz, yaw, 0.22f, 1.68f, -0.76f, 0.08f, 0.18f, 0.08f, horn);
            mb(cam, wx, wy, wz, yaw, -0.28f, 1.46f, -0.72f, 0.14f, 0.08f, 0.10f, coat);
            mb(cam, wx, wy, wz, yaw, 0.28f, 1.46f, -0.72f, 0.14f, 0.08f, 0.10f, coat);
            drawPartRaw(cam, wx, wy, wz, yaw, 0f, 1.20f, 0.72f, 0.36f + (float) Math.sin(t * 3.6f) * 0.14f, 0f, 0.09f, 0.64f, 0.09f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 0.76f, 0.66f, 0.12f, 0.18f, 0.12f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 0.86f, 0.06f, 0.30f, 0.14f, 0.28f, pink);
        } else if (m.type == Mob.DOG) {
            float[] coat = hurtTint(rgb(0.70f, 0.51f, 0.31f), hurt);
            float[] cream = hurtTint(rgb(0.92f, 0.85f, 0.72f), hurt);
            float[] dark = hurtTint(rgb(0.23f, 0.18f, 0.14f), hurt);
            ml(cam, wx, wy, wz, yaw, -0.16f, 0.52f, -0.28f, walk, 0.50f, 0.11f, 0.13f, coat);
            ml(cam, wx, wy, wz, yaw, 0.16f, 0.52f, -0.28f, -walk, 0.50f, 0.11f, 0.13f, coat);
            ml(cam, wx, wy, wz, yaw, -0.16f, 0.52f, 0.28f, -walk, 0.50f, 0.11f, 0.13f, coat);
            ml(cam, wx, wy, wz, yaw, 0.16f, 0.52f, 0.28f, walk, 0.50f, 0.11f, 0.13f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 0.72f, 0f, 0.38f, 0.38f, 0.82f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 0.62f, -0.18f, 0.32f, 0.14f, 0.44f, cream);
            mb(cam, wx, wy, wz, yaw, 0f, 0.98f, -0.46f, 0.34f, 0.32f, 0.34f, coat);
            mb(cam, wx, wy, wz, yaw, 0f, 0.89f, -0.68f, 0.20f, 0.16f, 0.20f, cream);
            mb(cam, wx, wy, wz, yaw, 0f, 0.90f, -0.80f, 0.09f, 0.08f, 0.07f, dark);
            mb(cam, wx, wy, wz, yaw, -0.20f, 1.02f, -0.43f, 0.10f, 0.24f, 0.10f, dark);
            mb(cam, wx, wy, wz, yaw, 0.20f, 1.02f, -0.43f, 0.10f, 0.24f, 0.10f, dark);
            drawPartRaw(cam, wx, wy, wz, yaw, 0f, 0.94f, 0.46f, 0.75f + (float) Math.sin(t * 8.5f) * 0.28f, 0f, 0.10f, 0.44f, 0.10f, coat);
        } else if (m.type == Mob.CHICKEN) {
            float[] white = hurtTint(rgb(0.96f, 0.94f, 0.89f), hurt);
            float[] cream = hurtTint(rgb(0.86f, 0.84f, 0.78f), hurt);
            float[] red = hurtTint(rgb(0.80f, 0.20f, 0.16f), hurt);
            float[] yel = hurtTint(rgb(0.94f, 0.72f, 0.24f), hurt);
            ml(cam, wx, wy, wz, yaw, -0.12f, 0.34f, 0.02f, walk * 0.5f, 0.34f, 0.05f, 0.05f, yel);
            ml(cam, wx, wy, wz, yaw, 0.12f, 0.34f, 0.02f, -walk * 0.5f, 0.34f, 0.05f, 0.05f, yel);
            mb(cam, wx, wy, wz, yaw, 0f, 0.54f, 0f, 0.38f, 0.36f, 0.54f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 0.88f, -0.30f, 0.24f, 0.24f, 0.24f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 1.04f, -0.30f, 0.06f, 0.14f, 0.20f, red);
            mb(cam, wx, wy, wz, yaw, 0f, 0.86f, -0.47f, 0.09f, 0.08f, 0.15f, yel);
            mb(cam, wx, wy, wz, yaw, 0f, 0.78f, -0.42f, 0.06f, 0.10f, 0.06f, red);
            mb(cam, wx, wy, wz, yaw, -0.22f, 0.56f, 0.02f, 0.06f, 0.24f, 0.34f, cream);
            mb(cam, wx, wy, wz, yaw, 0.22f, 0.56f, 0.02f, 0.06f, 0.24f, 0.34f, cream);
            mb(cam, wx, wy, wz, yaw, 0f, 0.72f, 0.32f, 0.14f, 0.28f, 0.14f, cream);
        } else if (m.type == Mob.DUCK) {
            float[] white = hurtTint(rgb(0.97f, 0.96f, 0.91f), hurt);
            float[] cream = hurtTint(rgb(0.86f, 0.84f, 0.78f), hurt);
            float[] orange = hurtTint(rgb(0.95f, 0.58f, 0.18f), hurt);
            float[] dark = hurtTint(rgb(0.20f, 0.20f, 0.22f), hurt);
            ml(cam, wx, wy, wz, yaw, -0.11f, 0.28f, 0.02f, walk * 0.5f, 0.28f, 0.05f, 0.05f, orange);
            ml(cam, wx, wy, wz, yaw, 0.11f, 0.28f, 0.02f, -walk * 0.5f, 0.28f, 0.05f, 0.05f, orange);
            mb(cam, wx, wy, wz, yaw, 0f, 0.48f, 0f, 0.40f, 0.32f, 0.62f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 0.78f, -0.32f, 0.22f, 0.26f, 0.22f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 0.74f, -0.52f, 0.21f, 0.06f, 0.22f, orange);
            mb(cam, wx, wy, wz, yaw, -0.23f, 0.50f, 0.04f, 0.06f, 0.20f, 0.36f, cream);
            mb(cam, wx, wy, wz, yaw, 0.23f, 0.50f, 0.04f, 0.06f, 0.20f, 0.36f, cream);
            mb(cam, wx, wy, wz, yaw, 0f, 0.60f, 0.36f, 0.14f, 0.14f, 0.18f, white);
            mb(cam, wx, wy, wz, yaw, -0.07f, 0.82f, -0.40f, 0.04f, 0.05f, 0.04f, dark);
            mb(cam, wx, wy, wz, yaw, 0.07f, 0.82f, -0.40f, 0.04f, 0.05f, 0.04f, dark);
        } else if (m.type == Mob.SWALLOW) {
            float[] blue = hurtTint(rgb(0.11f, 0.15f, 0.29f), hurt);
            float[] white = hurtTint(rgb(0.93f, 0.91f, 0.86f), hurt);
            float[] rust = hurtTint(rgb(0.72f, 0.29f, 0.17f), hurt);
            float[] dark = hurtTint(rgb(0.05f, 0.06f, 0.09f), hurt);
            float flap = (float) Math.sin(t * 14f) * 0.16f;
            mb(cam, wx, wy, wz, yaw, 0f, 0f, 0f, 0.22f, 0.18f, 0.42f, blue);
            mb(cam, wx, wy, wz, yaw, 0f, -0.06f, 0.02f, 0.19f, 0.08f, 0.32f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 0.08f, -0.26f, 0.18f, 0.16f, 0.18f, blue);
            mb(cam, wx, wy, wz, yaw, 0f, -0.02f, -0.22f, 0.14f, 0.07f, 0.10f, rust);
            mb(cam, wx, wy, wz, yaw, 0f, 0.06f, -0.37f, 0.06f, 0.05f, 0.10f, dark);
            mb(cam, wx, wy, wz, yaw, -0.33f, 0.04f + flap, 0.02f, 0.50f, 0.045f, 0.24f, blue);
            mb(cam, wx, wy, wz, yaw, 0.33f, 0.04f + flap, 0.02f, 0.50f, 0.045f, 0.24f, blue);
            mb(cam, wx, wy, wz, yaw, -0.10f, 0.02f, 0.38f, 0.07f, 0.04f, 0.46f, blue);
            mb(cam, wx, wy, wz, yaw, 0.10f, 0.02f, 0.38f, 0.07f, 0.04f, 0.46f, blue);
        } else if (m.type == Mob.GOOSE) {
            float[] white = hurtTint(rgb(0.94f, 0.93f, 0.89f), hurt);
            float[] grey = hurtTint(rgb(0.64f, 0.67f, 0.70f), hurt);
            float[] orange = hurtTint(rgb(0.95f, 0.60f, 0.20f), hurt);
            float[] dark = hurtTint(rgb(0.12f, 0.12f, 0.14f), hurt);
            ml(cam, wx, wy, wz, yaw, -0.13f, 0.42f, 0.04f, walk * 0.4f, 0.42f, 0.06f, 0.06f, orange);
            ml(cam, wx, wy, wz, yaw, 0.13f, 0.42f, 0.04f, -walk * 0.4f, 0.42f, 0.06f, 0.06f, orange);
            mb(cam, wx, wy, wz, yaw, 0f, 0.72f, 0f, 0.46f, 0.40f, 0.84f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 1.14f, -0.36f, 0.17f, 0.52f, 0.18f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 1.46f, -0.44f, 0.23f, 0.23f, 0.27f, white);
            mb(cam, wx, wy, wz, yaw, 0f, 1.44f, -0.64f, 0.12f, 0.08f, 0.24f, orange);
            mb(cam, wx, wy, wz, yaw, 0f, 1.44f, -0.78f, 0.10f, 0.07f, 0.06f, dark);
            mb(cam, wx, wy, wz, yaw, -0.27f, 0.74f, 0.04f, 0.06f, 0.28f, 0.54f, grey);
            mb(cam, wx, wy, wz, yaw, 0.27f, 0.74f, 0.04f, 0.06f, 0.28f, 0.54f, grey);
            mb(cam, wx, wy, wz, yaw, 0f, 0.80f, 0.46f, 0.22f, 0.18f, 0.22f, grey);
            // goose neck black mask line
            mb(cam, wx, wy, wz, yaw, 0f, 1.52f, -0.50f, 0.16f, 0.08f, 0.16f, dark);
        } else if (m.type == Mob.INK_GHOUL) {
            // 墨傀：浓墨凝成的瘦长人形，肩生墨角，双眼泛青光，下摆滴墨
            float[] ink = hurtTint(rgb(0.08f, 0.09f, 0.13f), hurt);
            float[] robe = hurtTint(rgb(0.14f, 0.16f, 0.23f), hurt);
            float[] edge = hurtTint(rgb(0.30f, 0.36f, 0.47f), hurt);
            float[] glow = rgb(0.50f, 0.95f, 1.0f);
            float sway = (float) Math.sin(t * 2.2f) * 0.08f;
            ml(cam, wx, wy, wz, yaw, -0.17f, 0.92f, 0f, walk * 0.9f, 0.92f, 0.16f, 0.19f, ink);
            ml(cam, wx, wy, wz, yaw, 0.17f, 0.92f, 0f, -walk * 0.9f, 0.92f, 0.16f, 0.19f, ink);
            mb(cam, wx, wy, wz, yaw, 0f, 1.30f, 0f, 0.48f, 0.72f, 0.30f, robe);
            mb(cam, wx, wy, wz, yaw, 0f, 1.06f, 0f, 0.54f, 0.10f, 0.34f, edge);
            mb(cam, wx, wy, wz, yaw, sway * 0.4f, 0.62f, 0f, 0.60f, 0.58f, 0.38f, ink); // 滴墨下摆
            mb(cam, wx, wy, wz, yaw, -0.26f, 1.68f, 0f, 0.26f, 0.20f, 0.36f, robe); // 肩甲
            mb(cam, wx, wy, wz, yaw, 0.26f, 1.68f, 0f, 0.26f, 0.20f, 0.36f, robe);
            mb(cam, wx, wy, wz, yaw, -0.40f, 1.82f, 0.04f, 0.09f, 0.34f, 0.09f, edge); // 墨角
            mb(cam, wx, wy, wz, yaw, 0.40f, 1.82f, 0.04f, 0.09f, 0.34f, 0.09f, edge);
            drawPartRaw(cam, wx, wy, wz, yaw, -0.34f, 1.56f, 0f, walk * 0.6f + 0.25f, -0.42f, 0.15f, 0.88f, 0.17f, ink);
            drawPartRaw(cam, wx, wy, wz, yaw, 0.34f, 1.56f, 0f, -walk * 0.6f - 0.25f, -0.42f, 0.15f, 0.88f, 0.17f, ink);
            mb(cam, wx, wy, wz, yaw, 0f, 1.98f, -0.02f, 0.36f, 0.38f, 0.34f, robe);
            mb(cam, wx, wy, wz, yaw, 0f, 2.02f, -0.20f, 0.28f, 0.16f, 0.08f, ink);
            mb(cam, wx, wy, wz, yaw, -0.11f, 2.05f, -0.21f, 0.09f, 0.06f, 0.04f, glow);
            mb(cam, wx, wy, wz, yaw, 0.11f, 2.05f, -0.21f, 0.09f, 0.06f, 0.04f, glow);
            mb(cam, wx, wy, wz, yaw, 0f, 2.28f, 0.06f, 0.42f, 0.10f, 0.40f, edge);
        } else if (m.type == Mob.BONE_FIEND) {
            // 白骨妖：森白骨架上覆残甲，眼窝燃着赤火，肋骨根根外露
            float[] bone = hurtTint(rgb(0.90f, 0.88f, 0.80f), hurt);
            float[] ash = hurtTint(rgb(0.58f, 0.56f, 0.52f), hurt);
            float[] dark = hurtTint(rgb(0.13f, 0.12f, 0.14f), hurt);
            float[] ember = rgb(1.0f, 0.36f, 0.18f);
            ml(cam, wx, wy, wz, yaw, -0.14f, 0.98f, 0f, walk, 0.98f, 0.10f, 0.12f, bone);
            ml(cam, wx, wy, wz, yaw, 0.14f, 0.98f, 0f, -walk, 0.98f, 0.10f, 0.12f, bone);
            mb(cam, wx, wy, wz, yaw, 0f, 1.02f, 0f, 0.42f, 0.14f, 0.24f, ash);
            mb(cam, wx, wy, wz, yaw, 0f, 1.36f, 0.02f, 0.09f, 0.78f, 0.09f, bone); // 脊柱
            for (int rb = 0; rb < 4; rb++) {
                float ry = 1.20f + rb * 0.17f;
                mb(cam, wx, wy, wz, yaw, -0.17f, ry, 0f, 0.30f, 0.055f, 0.22f, bone);
                mb(cam, wx, wy, wz, yaw, 0.17f, ry, 0f, 0.30f, 0.055f, 0.22f, bone);
            }
            mb(cam, wx, wy, wz, yaw, -0.26f, 1.58f, 0f, 0.20f, 0.12f, 0.30f, dark); // 残甲肩
            mb(cam, wx, wy, wz, yaw, 0.26f, 1.58f, 0f, 0.20f, 0.12f, 0.30f, dark);
            drawPartRaw(cam, wx, wy, wz, yaw, -0.30f, 1.56f, 0f, walk * 0.7f + 0.2f, -0.36f, 0.09f, 0.78f, 0.10f, bone);
            drawPartRaw(cam, wx, wy, wz, yaw, -0.30f, 1.06f, 0f, 0.9f, 0.16f, 0.05f, 0.34f, 0.05f, bone); // 骨爪
            drawPartRaw(cam, wx, wy, wz, yaw, 0.30f, 1.56f, 0f, -walk * 0.7f - 0.2f, -0.36f, 0.09f, 0.78f, 0.10f, bone);
            drawPartRaw(cam, wx, wy, wz, yaw, 0.30f, 1.06f, 0f, -0.9f, 0.16f, 0.05f, 0.34f, 0.05f, bone);
            mb(cam, wx, wy, wz, yaw, 0f, 1.98f, 0f, 0.34f, 0.34f, 0.36f, bone); // 颅骨
            mb(cam, wx, wy, wz, yaw, 0f, 1.88f, -0.16f, 0.24f, 0.12f, 0.12f, bone);
            mb(cam, wx, wy, wz, yaw, -0.09f, 2.02f, -0.18f, 0.09f, 0.09f, 0.05f, dark);
            mb(cam, wx, wy, wz, yaw, 0.09f, 2.02f, -0.18f, 0.09f, 0.09f, 0.05f, dark);
            mb(cam, wx, wy, wz, yaw, -0.09f, 2.02f, -0.20f, 0.05f, 0.05f, 0.03f, ember);
            mb(cam, wx, wy, wz, yaw, 0.09f, 2.02f, -0.20f, 0.05f, 0.05f, 0.03f, ember);
            mb(cam, wx, wy, wz, yaw, -0.16f, 2.22f, 0.04f, 0.07f, 0.26f, 0.07f, bone); // 骨角
            mb(cam, wx, wy, wz, yaw, 0.16f, 2.22f, 0.04f, 0.07f, 0.26f, 0.07f, bone);
        } else if (m.type == Mob.STONE_APE) {
            // 山魈：披苔巨猿，双臂粗壮垂地，赤鼻白须，怒目而视
            float[] stone = hurtTint(rgb(0.40f, 0.38f, 0.35f), hurt);
            float[] dark = hurtTint(rgb(0.24f, 0.22f, 0.20f), hurt);
            float[] moss = hurtTint(rgb(0.26f, 0.42f, 0.22f), hurt);
            float[] flesh = hurtTint(rgb(0.72f, 0.60f, 0.50f), hurt);
            float[] nose = hurtTint(rgb(0.82f, 0.24f, 0.17f), hurt);
            float[] eye = rgb(1.0f, 0.82f, 0.30f);
            ml(cam, wx, wy, wz, yaw, -0.26f, 0.86f, 0f, walk * 0.7f, 0.86f, 0.26f, 0.28f, dark);
            ml(cam, wx, wy, wz, yaw, 0.26f, 0.86f, 0f, -walk * 0.7f, 0.86f, 0.26f, 0.28f, dark);
            mb(cam, wx, wy, wz, yaw, 0f, 1.28f, 0f, 0.86f, 0.94f, 0.62f, stone);
            mb(cam, wx, wy, wz, yaw, 0f, 1.50f, 0f, 0.90f, 0.42f, 0.66f, moss); // 苔藓肩背
            mb(cam, wx, wy, wz, yaw, -0.50f, 1.66f, 0f, 0.34f, 0.34f, 0.52f, stone); // 石肩
            mb(cam, wx, wy, wz, yaw, 0.50f, 1.66f, 0f, 0.34f, 0.34f, 0.52f, stone);
            // 粗长双臂：肩→肘→拳，蓝灰长拳
            drawPartRaw(cam, wx, wy, wz, yaw, -0.62f, 1.52f, 0f, walk * 0.55f + 0.3f, -0.50f, 0.30f, 0.96f, 0.34f, stone);
            drawPartRaw(cam, wx, wy, wz, yaw, -0.62f, 0.62f, 0f, 0.25f, -0.20f, 0.40f, 0.44f, 0.42f, dark);
            drawPartRaw(cam, wx, wy, wz, yaw, 0.62f, 1.52f, 0f, -walk * 0.55f - 0.3f, -0.50f, 0.30f, 0.96f, 0.34f, stone);
            drawPartRaw(cam, wx, wy, wz, yaw, 0.62f, 0.62f, 0f, -0.25f, -0.20f, 0.40f, 0.44f, 0.42f, dark);
            mb(cam, wx, wy, wz, yaw, 0f, 2.02f, -0.06f, 0.52f, 0.50f, 0.48f, stone); // 头
            mb(cam, wx, wy, wz, yaw, 0f, 1.96f, -0.34f, 0.88f, 0.20f, 0.22f, flesh); // 眉骨
            mb(cam, wx, wy, wz, yaw, 0f, 1.90f, -0.48f, 0.46f, 0.26f, 0.22f, flesh); // 口鼻
            mb(cam, wx, wy, wz, yaw, 0f, 1.92f, -0.60f, 0.16f, 0.18f, 0.08f, nose);
            mb(cam, wx, wy, wz, yaw, -0.20f, 2.04f, -0.36f, 0.10f, 0.07f, 0.06f, eye);
            mb(cam, wx, wy, wz, yaw, 0.20f, 2.04f, -0.36f, 0.10f, 0.07f, 0.06f, eye);
            mb(cam, wx, wy, wz, yaw, 0f, 1.76f, -0.44f, 0.34f, 0.12f, 0.12f, rgb(0.88f, 0.86f, 0.80f)); // 白须
            mb(cam, wx, wy, wz, yaw, -0.50f, 1.86f, 0.02f, 0.16f, 0.12f, 0.16f, moss);
        } else if (m.type == Mob.CRIMSON_FIEND) {
            // 赤魇：赤红小魔，双角如焰，悬浮跳跃，爪间拖着暗红火尾
            float[] red = hurtTint(rgb(0.50f, 0.11f, 0.13f), hurt);
            float[] deep = hurtTint(rgb(0.28f, 0.06f, 0.08f), hurt);
            float[] horn = hurtTint(rgb(0.93f, 0.82f, 0.62f), hurt);
            float[] eye = rgb(1.0f, 0.78f, 0.22f);
            float[] fire = rgb(0.95f, 0.42f, 0.16f);
            float hoverY = 0.22f + 0.10f * (float) Math.sin(t * 5.2f);
            float armS = (float) Math.sin(t * 6f) * 0.35f;
            mb(cam, wx, wy + hoverY, wz, yaw, 0f, 0.95f, 0f, 0.56f, 0.70f, 0.44f, red);
            mb(cam, wx, wy + hoverY, wz, yaw, 0f, 0.78f, -0.12f, 0.42f, 0.22f, 0.26f, deep);
            mb(cam, wx, wy + hoverY, wz, yaw, 0f, 1.42f, -0.02f, 0.42f, 0.40f, 0.40f, red);
            mb(cam, wx, wy + hoverY, wz, yaw, 0f, 1.38f, -0.20f, 0.26f, 0.14f, 0.08f, deep);
            mb(cam, wx, wy + hoverY, wz, yaw, -0.11f, 1.44f, -0.21f, 0.09f, 0.06f, 0.04f, eye);
            mb(cam, wx, wy + hoverY, wz, yaw, 0.11f, 1.44f, -0.21f, 0.09f, 0.06f, 0.04f, eye);
            mb(cam, wx, wy + hoverY, wz, yaw, -0.18f, 1.72f, 0.02f, 0.08f, 0.32f, 0.08f, horn); // 双角
            mb(cam, wx, wy + hoverY, wz, yaw, 0.18f, 1.72f, 0.02f, 0.08f, 0.32f, 0.08f, horn);
            drawPartRaw(cam, wx, wy + hoverY, wz, yaw, -0.34f, 1.24f, 0f, armS + 0.4f, -0.32f, 0.13f, 0.52f, 0.14f, red);
            drawPartRaw(cam, wx, wy + hoverY, wz, yaw, 0.34f, 1.24f, 0f, -armS - 0.4f, -0.32f, 0.13f, 0.52f, 0.14f, red);
            mb(cam, wx, wy + hoverY, wz, yaw, -0.38f, 0.92f, 0f, 0.15f, 0.18f, 0.10f, horn);
            mb(cam, wx, wy + hoverY, wz, yaw, 0.38f, 0.92f, 0f, 0.15f, 0.18f, 0.10f, horn);
            mb(cam, wx, wy + hoverY, wz, yaw, -0.16f, 0.54f, 0f, 0.17f, 0.30f, 0.17f, deep); // 短腿
            mb(cam, wx, wy + hoverY, wz, yaw, 0.16f, 0.54f, 0f, 0.17f, 0.30f, 0.17f, deep);
            // 暗红火尾（随时间摆动）
            drawPartRaw(cam, wx, wy + hoverY, wz, yaw, 0f, 0.70f, 0.34f, 0.55f + (float) Math.sin(t * 7f) * 0.25f, 0.08f, 0.12f, 0.52f, 0.12f, deep);
            drawPartRaw(cam, wx, wy + hoverY, wz, yaw, 0f, 0.66f, 0.62f, 0.55f + (float) Math.sin(t * 7f + 1f) * 0.35f, 0.10f, 0.20f, 0.26f, 0.18f, fire);
        } else if (m.type == Mob.VILLAGER || m.type == Mob.MERCHANT || m.type == Mob.WORKER) {
            float[] robe, sash, hat, skin = hurtTint(rgb(0.95f, 0.78f, 0.62f), hurt), hair = hurtTint(rgb(0.10f, 0.10f, 0.12f), hurt);
            if (m.type == Mob.MERCHANT) { robe = hurtTint(rgb(0.60f, 0.20f, 0.16f), hurt); sash = hurtTint(rgb(0.94f, 0.77f, 0.34f), hurt); hat = hurtTint(rgb(0.11f, 0.11f, 0.13f), hurt); }
            else if (m.type == Mob.WORKER) { robe = hurtTint(rgb(0.45f, 0.35f, 0.23f), hurt); sash = hurtTint(rgb(0.86f, 0.82f, 0.68f), hurt); hat = hurtTint(rgb(0.75f, 0.62f, 0.36f), hurt); }
            else { robe = hurtTint(rgb(0.24f, 0.42f, 0.48f), hurt); sash = hurtTint(rgb(0.86f, 0.82f, 0.68f), hurt); hat = hair; }
            float armSwing = m.hired ? (float) Math.sin(t * 6f) * 0.4f : walk * 0.35f;
            ml(cam, wx, wy, wz, yaw, -0.14f, 0.78f, 0f, walk, 0.78f, 0.20f, 0.24f, robe);
            ml(cam, wx, wy, wz, yaw, 0.14f, 0.78f, 0f, -walk, 0.78f, 0.20f, 0.24f, robe);
            mb(cam, wx, wy, wz, yaw, 0f, 1.14f, 0f, 0.54f, 0.76f, 0.32f, robe);
            mb(cam, wx, wy, wz, yaw, 0f, 0.96f, 0f, 0.56f, 0.11f, 0.35f, sash);
            mb(cam, wx, wy, wz, yaw, 0f, 1.48f, 0f, 0.50f, 0.12f, 0.34f, sash);
            drawPartRaw(cam, wx, wy, wz, yaw, -0.37f, 1.46f, 0f, armSwing, -0.30f, 0.15f, 0.62f, 0.18f, robe);
            drawPartRaw(cam, wx, wy, wz, yaw, 0.37f, 1.46f, 0f, -armSwing, -0.30f, 0.15f, 0.62f, 0.18f, robe);
            mb(cam, wx, wy, wz, yaw, -0.38f, 0.84f, 0f, 0.13f, 0.14f, 0.15f, skin);
            mb(cam, wx, wy, wz, yaw, 0.38f, 0.84f, 0f, 0.13f, 0.14f, 0.15f, skin);
            mb(cam, wx, wy, wz, yaw, 0f, 1.78f, 0f, 0.36f, 0.36f, 0.36f, skin);
            mb(cam, wx, wy, wz, yaw, 0f, 1.80f, -0.18f, 0.06f, 0.07f, 0.04f, hair);
            if (m.type == Mob.WORKER) {
                mb(cam, wx, wy, wz, yaw, 0f, 2.02f, 0f, 0.66f, 0.07f, 0.66f, hat);
                mb(cam, wx, wy, wz, yaw, 0f, 2.12f, 0f, 0.30f, 0.16f, 0.30f, hat);
            } else if (m.type == Mob.MERCHANT) {
                mb(cam, wx, wy, wz, yaw, 0f, 2.00f, 0f, 0.50f, 0.08f, 0.48f, hat);
                mb(cam, wx, wy, wz, yaw, 0f, 2.10f, 0f, 0.30f, 0.16f, 0.30f, hat);
                mb(cam, wx, wy, wz, yaw, 0f, 2.06f, -0.14f, 0.08f, 0.08f, 0.04f, rgb(0.94f, 0.77f, 0.34f));
            } else {
                mb(cam, wx, wy, wz, yaw, 0f, 2.00f, 0.04f, 0.40f, 0.10f, 0.38f, hat);
                mb(cam, wx, wy, wz, yaw, 0f, 2.10f, 0.11f, 0.18f, 0.14f, 0.18f, hat);
            }
            if (m.type == Mob.WORKER && m.hired) {
                mb(cam, wx, wy, wz, yaw, 0.18f, 1.34f, -0.17f, 0.10f, 0.10f, 0.04f, rgb(0.96f, 0.82f, 0.36f));
            }
        }
        mobScale = 1f;
    }

    private void rebuildHandMesh(int blockId) {
        if (handMesh != null) { handMesh.dispose(); handMesh = null; }
        handBlockId = blockId;
        BlockDef def = Blocks.def(blockId);
        if (def == null) return;
        float[] data;
        int n0 = 0;
        if (blockId == Blocks.TORCH) {
            // 1.9.2: fully volumetric hand torch — no sheet: log pommel, shaft, two iron bands, brazier cup, 3D flame crown + 4 flame petals
            float[] tmp = new float[40 * 36 * 9];
            int ft = def.topTile;
            n0 = appendHandBox(tmp, n0, -.19f, .19f, -.54f, -.38f, -.19f, .19f, 5, 0f);
            n0 = appendHandBox(tmp, n0, -.125f, .125f, -.44f, .22f, -.125f, .125f, 12, 0f);
            n0 = appendHandBox(tmp, n0, -.18f, .18f, -.42f, -.31f, -.18f, .18f, 128, 0f);
            n0 = appendHandBox(tmp, n0, -.19f, .19f, .18f, .32f, -.19f, .19f, 128, 0f);
            n0 = appendHandBox(tmp, n0, -.29f, .29f, .30f, .58f, -.29f, .29f, ft, 1f);
            n0 = appendHandBox(tmp, n0, -.17f, .17f, .56f, .82f, -.17f, .17f, ft, 1f);
            n0 = appendHandBox(tmp, n0, -.40f, -.25f, .34f, .58f, -.18f, .18f, ft, 1f);
            n0 = appendHandBox(tmp, n0, .25f, .40f, .34f, .58f, -.18f, .18f, ft, 1f);
            n0 = appendHandBox(tmp, n0, -.18f, .18f, .34f, .58f, -.40f, -.25f, ft, 1f);
            n0 = appendHandBox(tmp, n0, -.18f, .18f, .34f, .58f, .25f, .40f, ft, 1f);
            data = java.util.Arrays.copyOf(tmp, n0);
        } else if (!def.placeable) {
            // 1.9.2: real multi-cuboid 3D held items (swords, tools, armour, ingots, food, bows...) — thin paper slabs removed
            float[] tmp = new float[48 * 36 * 9];
            n0 = appendItemModel(tmp, def, blockId);
            data = java.util.Arrays.copyOf(tmp, n0);
        } else {
            float[] tmp = new float[6 * 6 * 9];
            int n = 0;
            float tx = 1f / Blocks.ATLAS_COLS, ty = 1f / Blocks.ATLAS_ROWS;
            float inset = 0.0012f;
            int[] quad = {0, 1, 2, 2, 3, 0};
            for (int f = 0; f < 6; f++) {
                int tile = def.tileForFace(f);
                int col = tile % Blocks.ATLAS_COLS, row = (tile / Blocks.ATLAS_COLS) % Blocks.ATLAS_ROWS;
                float u0 = col * tx + inset, u1 = (col + 1) * tx - inset, vt = row * ty + inset, vb = (row + 1) * ty - inset;
                float[] uvs = {u0, vb, u1, vb, u1, vt, u0, vt};
                for (int q = 0; q < 6; q++) {
                    int vi = quad[q];
                    tmp[n++] = CUBE_FACES[f][vi][0];
                    tmp[n++] = CUBE_FACES[f][vi][1];
                    tmp[n++] = CUBE_FACES[f][vi][2];
                    tmp[n++] = uvs[vi * 2];
                    tmp[n++] = uvs[vi * 2 + 1];
                    float s = def.luminance > 0.5f ? 1f : SHADE[f];
                    tmp[n++] = s; tmp[n++] = s; tmp[n++] = s;
                    tmp[n++] = def.luminance;
                }
            }
            n0 = n;
            data = java.util.Arrays.copyOf(tmp, n0);
        }
        handData = data;
        handMesh = new Mesh(false, Math.max(36, n0 / 9), 0,
                new VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
                new VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, "a_texCoord0"),
                new VertexAttribute(VertexAttributes.Usage.ColorUnpacked, 4, "a_color"));
        handMesh.setVertices(data);
    }

    /** 1.9.2: builds genuine multi-part, all-axis volumetric models for held non-block items. */
    private static int appendItemModel(float[] out, BlockDef def, int blockId) {
        int n = 0;
        ItemDef it = Blocks.item(blockId);
        int ty = it == null ? -1 : it.type;
        String key = def.key == null ? "" : def.key;
        int tile = def.topTile, wood = 12, log = 5, iron = 128, gold = 87, white = 28, red = 21, stone = 15;
        if (ty == ItemDef.TOOL_SWORD) {
            n = appendHandBox(out, n, -.075f, .075f, -.52f, -.16f, -.07f, .07f, log, 0f);      // grip
            n = appendHandBox(out, n, -.26f, .26f, -.21f, -.10f, -.10f, .10f, gold, 0f);       // crossguard
            n = appendHandBox(out, n, -.11f, .11f, -.12f, .54f, -.065f, .065f, tile, 0f);      // blade
            n = appendHandBox(out, n, -.06f, .06f, .54f, .69f, -.05f, .05f, tile, 0f);         // tip
            n = appendHandBox(out, n, -.028f, .028f, -.08f, .48f, -.095f, -.062f, white, 0.05f); // raised ridge
            n = appendHandBox(out, n, -.10f, .10f, -.57f, -.50f, -.095f, .095f, gold, 0f);     // pommel
        } else if (ty == ItemDef.TOOL_PICK) {
            n = appendHandBox(out, n, -.06f, .06f, -.52f, .30f, -.06f, .06f, log, 0f);
            n = appendHandBox(out, n, -.20f, .20f, .21f, .41f, -.09f, .09f, tile, 0f);
            n = appendHandBox(out, n, -.50f, -.16f, .15f, .33f, -.075f, .075f, tile, 0f);
            n = appendHandBox(out, n, .16f, .50f, .15f, .33f, -.075f, .075f, tile, 0f);
            n = appendHandBox(out, n, -.55f, -.45f, .05f, .20f, -.055f, .055f, tile, 0f);
            n = appendHandBox(out, n, .45f, .55f, .05f, .20f, -.055f, .055f, tile, 0f);
            n = appendHandBox(out, n, -.10f, .10f, .33f, .41f, -.11f, .11f, iron, 0f);
        } else if (ty == ItemDef.TOOL_AXE) {
            n = appendHandBox(out, n, -.065f, .065f, -.52f, .32f, -.065f, .065f, log, 0f);
            n = appendHandBox(out, n, -.18f, .30f, .10f, .46f, -.10f, .10f, tile, 0f);
            n = appendHandBox(out, n, .30f, .52f, .02f, .46f, -.055f, .055f, tile, 0f);
            n = appendHandBox(out, n, .16f, .34f, -.08f, .14f, -.075f, .075f, tile, 0f);
            n = appendHandBox(out, n, -.28f, -.16f, .18f, .38f, -.085f, .085f, tile, 0f);
            n = appendHandBox(out, n, -.11f, .11f, .42f, .49f, -.12f, .12f, iron, 0f);
        } else if (ty == ItemDef.TOOL_SHOVEL) {
            n = appendHandBox(out, n, -.055f, .055f, -.52f, .32f, -.055f, .055f, log, 0f);
            n = appendHandBox(out, n, -.11f, .11f, .26f, .34f, -.11f, .11f, iron, 0f);
            n = appendHandBox(out, n, -.20f, .20f, .32f, .58f, -.075f, .075f, tile, 0f);
            n = appendHandBox(out, n, -.13f, .13f, .58f, .70f, -.06f, .06f, tile, 0f);
            n = appendHandBox(out, n, -.08f, .08f, .70f, .76f, -.045f, .045f, tile, 0f);
        } else if (ty == ItemDef.TOOL_HOE) {
            n = appendHandBox(out, n, -.055f, .055f, -.52f, .32f, -.055f, .055f, log, 0f);
            n = appendHandBox(out, n, -.09f, .12f, .28f, .38f, -.07f, .07f, iron, 0f);
            n = appendHandBox(out, n, .08f, .48f, .30f, .41f, -.065f, .065f, tile, 0f);
            n = appendHandBox(out, n, .39f, .48f, .14f, .34f, -.055f, .055f, tile, 0f);
        } else if (ty == ItemDef.SHIELD) {
            n = appendHandBox(out, n, -.30f, .30f, -.42f, .34f, -.08f, .08f, tile, 0f);
            n = appendHandBox(out, n, -.36f, -.30f, -.46f, .38f, -.10f, .10f, iron, 0f);
            n = appendHandBox(out, n, .30f, .36f, -.46f, .38f, -.10f, .10f, iron, 0f);
            n = appendHandBox(out, n, -.30f, .30f, .34f, .42f, -.10f, .10f, iron, 0f);
            n = appendHandBox(out, n, -.30f, .30f, -.48f, -.40f, -.10f, .10f, iron, 0f);
            n = appendHandBox(out, n, -.12f, .12f, -.12f, .12f, -.14f, -.06f, gold, 0f);
            n = appendHandBox(out, n, -.08f, .08f, -.34f, .12f, .08f, .16f, log, 0f);
        } else if (ty == ItemDef.ARMOR) {
            int slot = it.armorSlot;
            if (slot == 0) {
                n = appendHandBox(out, n, -.29f, .29f, .02f, .34f, -.27f, .27f, tile, 0f);
                n = appendHandBox(out, n, -.38f, .38f, -.10f, .02f, -.34f, .34f, tile, 0f);
                n = appendHandBox(out, n, -.07f, .07f, -.24f, .04f, .25f, .33f, iron, 0f);
                n = appendHandBox(out, n, -.20f, .20f, .34f, .42f, -.18f, .18f, gold, 0f);
            } else if (slot == 1) {
                n = appendHandBox(out, n, -.32f, .32f, -.30f, .32f, -.20f, .20f, tile, 0f);
                n = appendHandBox(out, n, -.50f, -.30f, .08f, .34f, -.22f, .22f, tile, 0f);
                n = appendHandBox(out, n, .30f, .50f, .08f, .34f, -.22f, .22f, tile, 0f);
                n = appendHandBox(out, n, -.20f, .20f, .32f, .42f, -.16f, .16f, gold, 0f);
                n = appendHandBox(out, n, -.24f, .24f, -.22f, -.08f, .20f, .26f, gold, 0f);
            } else if (slot == 2) {
                n = appendHandBox(out, n, -.31f, -.05f, -.48f, .26f, -.18f, .18f, tile, 0f);
                n = appendHandBox(out, n, .05f, .31f, -.48f, .26f, -.18f, .18f, tile, 0f);
                n = appendHandBox(out, n, -.34f, .34f, .20f, .32f, -.20f, .20f, tile, 0f);
                n = appendHandBox(out, n, -.34f, .34f, .26f, .34f, -.22f, .22f, gold, 0f);
            } else {
                n = appendHandBox(out, n, -.32f, -.06f, -.38f, -.02f, -.18f, .26f, tile, 0f);
                n = appendHandBox(out, n, .06f, .32f, -.38f, -.02f, -.18f, .26f, tile, 0f);
                n = appendHandBox(out, n, -.34f, -.04f, -.52f, -.38f, -.22f, .32f, iron, 0f);
                n = appendHandBox(out, n, .04f, .34f, -.52f, -.38f, -.22f, .32f, iron, 0f);
                n = appendHandBox(out, n, -.32f, -.06f, -.04f, .06f, -.20f, .28f, gold, 0f);
                n = appendHandBox(out, n, .06f, .32f, -.04f, .06f, -.20f, .28f, gold, 0f);
            }
        } else if (ty == ItemDef.FOOD) {
            if (key.contains("tea") || key.contains("wine") || key.contains("honey") || key.contains("soup")
                    || key.contains("tangyuan") || key.contains("jar") || key.contains("iced") || key.contains("hong")) {
                n = appendHandBox(out, n, -.23f, .23f, -.42f, .04f, -.20f, .20f, tile, 0f);
                n = appendHandBox(out, n, -.15f, .15f, .04f, .30f, -.13f, .13f, tile, 0f);
                n = appendHandBox(out, n, -.085f, .085f, .30f, .44f, -.085f, .085f, tile, 0f);
                n = appendHandBox(out, n, -.11f, .11f, .44f, .52f, -.11f, .11f, wood, 0f);
                n = appendHandBox(out, n, -.245f, .245f, -.20f, -.02f, -.215f, .215f, white, 0f);
            } else if (key.contains("cake") || key.contains("pie") || key.contains("mooncake")) {
                n = appendHandBox(out, n, -.38f, .38f, -.34f, -.14f, -.32f, .32f, tile, 0f);
                n = appendHandBox(out, n, -.34f, .34f, -.14f, .10f, -.28f, .28f, white, 0f);
                n = appendHandBox(out, n, -.28f, .28f, .10f, .28f, -.23f, .23f, tile, 0f);
                n = appendHandBox(out, n, -.14f, .14f, .28f, .40f, -.12f, .12f, red, 0f);
                n = appendHandBox(out, n, -.05f, .05f, .40f, .48f, -.05f, .05f, gold, 0f);
            } else {
                n = appendHandBox(out, n, -.36f, .36f, -.33f, -.08f, -.30f, .30f, tile, 0f);
                n = appendHandBox(out, n, -.30f, .30f, -.08f, .14f, -.25f, .25f, tile, 0f);
                n = appendHandBox(out, n, -.18f, .18f, .14f, .32f, -.15f, .15f, tile, 0f);
                n = appendHandBox(out, n, -.14f, .14f, .32f, .40f, -.11f, .11f, gold, 0f);
            }
        } else if (ty == ItemDef.CURRENCY) {
            n = appendHandBox(out, n, -.40f, .40f, -.34f, -.18f, -.22f, .22f, tile, 0.12f);
            n = appendHandBox(out, n, -.34f, .34f, -.18f, -.04f, -.16f, .16f, tile, 0.12f);
            n = appendHandBox(out, n, -.28f, .28f, -.04f, .10f, -.14f, .14f, tile, 0.12f);
        } else if (key.equals("bow")) {
            n = appendHandBox(out, n, -.10f, .10f, -.20f, .20f, -.075f, .075f, log, 0f);
            n = appendHandBox(out, n, -.06f, .24f, .18f, .40f, -.06f, .06f, wood, 0f);
            n = appendHandBox(out, n, -.14f, .14f, .38f, .56f, -.05f, .05f, wood, 0f);
            n = appendHandBox(out, n, -.06f, .24f, -.40f, -.18f, -.06f, .06f, wood, 0f);
            n = appendHandBox(out, n, -.14f, .14f, -.56f, -.38f, -.05f, .05f, wood, 0f);
            n = appendHandBox(out, n, -.29f, -.25f, -.52f, .52f, -.025f, .025f, white, 0f);
        } else if (key.equals("arrow")) {
            n = appendHandBox(out, n, -.035f, .035f, -.46f, .50f, -.035f, .035f, wood, 0f);
            n = appendHandBox(out, n, -.12f, .12f, .46f, .62f, -.05f, .05f, iron, 0f);
            n = appendHandBox(out, n, -.14f, -.02f, -.46f, -.26f, -.025f, .025f, white, 0f);
            n = appendHandBox(out, n, .02f, .14f, -.46f, -.26f, -.025f, .025f, white, 0f);
            n = appendHandBox(out, n, -.075f, .075f, -.46f, -.34f, -.025f, .025f, red, 0f);
        } else if (key.contains("stick") || key.contains("rod") || key.contains("flute") || key.contains("brush")
                || key.contains("spyglass") || key.contains("tinderbox") || key.contains("horn") || key.contains("drums")) {
            n = appendHandBox(out, n, -.06f, .06f, -.52f, .44f, -.06f, .06f, tile, 0f);
            n = appendHandBox(out, n, -.095f, .095f, -.42f, -.30f, -.095f, .095f, log, 0f);
            n = appendHandBox(out, n, -.095f, .095f, -.30f, -.20f, -.095f, .095f, gold, 0f);
            if (key.contains("brush")) n = appendHandBox(out, n, -.13f, .13f, .44f, .66f, -.11f, .11f, white, 0f);
            else n = appendHandBox(out, n, -.12f, .12f, .44f, .56f, -.12f, .12f, iron, 0f);
        } else if (key.equals("bucket") || key.equals("bowl")) {
            boolean big = key.equals("bucket");
            float r = big ? 0.36f : 0.34f, h = big ? 0.52f : 0.30f;
            n = appendHandBox(out, n, -r, r, -.46f, -.46f + (big ? 0.10f : 0.16f), -r, r, tile, 0f);
            n = appendHandBox(out, n, -r, -r + 0.09f, -.36f, -.46f + h, -r, r, tile, 0f);
            n = appendHandBox(out, n, r - 0.09f, r, -.36f, -.46f + h, -r, r, tile, 0f);
            n = appendHandBox(out, n, -r, r, -.36f, -.46f + h, -r, -r + 0.09f, tile, 0f);
            n = appendHandBox(out, n, -r, r, -.36f, -.46f + h, r - 0.09f, r, tile, 0f);
            if (big) n = appendHandBox(out, n, -.28f, .28f, -.08f, .02f, -.04f, .04f, iron, 0f);
        } else if (key.equals("shears")) {
            n = appendHandBox(out, n, -.09f, .09f, -.05f, .56f, -.09f, -.02f, tile, 0f);
            n = appendHandBox(out, n, -.09f, .09f, -.05f, .56f, .02f, .09f, tile, 0f);
            n = appendHandBox(out, n, -.28f, -.12f, -.32f, .06f, -.10f, .10f, red, 0f);
            n = appendHandBox(out, n, .12f, .28f, -.32f, .06f, -.10f, .10f, red, 0f);
            n = appendHandBox(out, n, -.08f, .08f, -.12f, .04f, -.12f, .12f, iron, 0f);
        } else if (key.contains("paper") || key.contains("scroll") || key.contains("talisman") || key.contains("name_tag")) {
            n = appendHandBox(out, n, -.34f, .34f, -.30f, .30f, -.045f, .045f, tile, 0f);
            n = appendHandBox(out, n, -.38f, .38f, .30f, .40f, -.11f, .11f, wood, 0f);
            n = appendHandBox(out, n, -.38f, .38f, -.40f, -.30f, -.11f, .11f, wood, 0f);
            n = appendHandBox(out, n, -.15f, .15f, -.25f, .25f, .045f, .075f, red, 0f);
        } else if (key.contains("ingot") || key.contains("nugget") || key.contains("dark_iron") || key.contains("cold_iron")
                || key.contains("meteor_iron") || key.contains("white_copper") || key.contains("bronze_ingot")) {
            if (key.contains("nugget")) {
                n = appendHandBox(out, n, -.20f, .06f, -.22f, .04f, -.18f, .18f, tile, 0f);
                n = appendHandBox(out, n, .02f, .24f, -.14f, .14f, -.14f, .14f, tile, 0f);
                n = appendHandBox(out, n, -.18f, .10f, .04f, .20f, -.12f, .12f, tile, 0f);
            } else {
                n = appendHandBox(out, n, -.42f, .42f, -.34f, -.16f, -.25f, .25f, tile, 0f);
                n = appendHandBox(out, n, -.36f, .36f, -.16f, -.02f, -.20f, .20f, tile, 0f);
                n = appendHandBox(out, n, -.32f, .32f, -.02f, .12f, -.17f, .17f, tile, 0f);
                n = appendHandBox(out, n, -.30f, .30f, -.22f, .24f, -.04f, .04f, tile, 0f);
            }
        } else if (key.contains("diamond") || key.contains("emerald") || key.contains("carbon") || key.contains("graphite")
                || key.contains("coal") || key.contains("crystal") || key.contains("flint") || key.contains("amber")
                || key.contains("agate") || key.contains("mica") || key.contains("glaze") || key.contains("azurite")
                || key.contains("malachite") || key.contains("cinnabar") || key.contains("realgar") || key.contains("gamboge")
                || key.contains("jade") || key.contains("ink_stone") || key.contains("ink_crystal")) {
            n = appendHandBox(out, n, -.16f, .16f, -.20f, .20f, -.16f, .16f, tile, 0.06f);
            n = appendHandBox(out, n, -.24f, .24f, -.08f, .08f, -.12f, .12f, tile, 0.06f);
            n = appendHandBox(out, n, -.12f, .12f, -.08f, .08f, -.24f, .24f, tile, 0.06f);
            n = appendHandBox(out, n, -.10f, .10f, .20f, .34f, -.10f, .10f, tile, 0.06f);
            n = appendHandBox(out, n, -.10f, .10f, -.34f, -.20f, -.10f, .10f, tile, 0.06f);
        } else {
            // generic 3D material/supply parcel: layered crate with strap and knob, never a flat card
            n = appendHandBox(out, n, -.34f, .34f, -.34f, .14f, -.28f, .28f, tile, 0f);
            n = appendHandBox(out, n, -.28f, .28f, .14f, .32f, -.22f, .22f, tile, 0f);
            n = appendHandBox(out, n, -.40f, .40f, -.08f, .04f, -.31f, .31f, wood, 0f);
            n = appendHandBox(out, n, -.12f, .12f, .32f, .44f, -.12f, .12f, gold, 0f);
        }
        return n;
    }

    /** Appends one cuboid to a hand mesh vertex array (pos3 uv2 rgba9) and returns the new write offset. */
    private static int appendHandBox(float[] out, int n, float x0, float x1, float y0, float y1, float z0, float z1, int tile, float em) {
        float tx = 1f / Blocks.ATLAS_COLS, ty = 1f / Blocks.ATLAS_ROWS, inset = 0.0012f;
        int col = tile % Blocks.ATLAS_COLS, row = (tile / Blocks.ATLAS_COLS) % Blocks.ATLAS_ROWS;
        float u0 = col * tx + inset, u1 = (col + 1) * tx - inset, vt = row * ty + inset, vb = (row + 1) * ty - inset;
        float[] uvs = {u0, vb, u1, vb, u1, vt, u0, vt};
        int[] quad = {0, 1, 2, 2, 3, 0};
        for (int f = 0; f < 6; f++) {
            float s = em > 0.5f ? 1f : SHADE[f];
            for (int q = 0; q < 6; q++) {
                int vi = quad[q];
                float cx = CUBE_FACES[f][vi][0], cy = CUBE_FACES[f][vi][1], cz = CUBE_FACES[f][vi][2];
                out[n++] = cx < 0.5f ? x0 : x1;
                out[n++] = cy < 0.5f ? y0 : y1;
                out[n++] = cz < 0.5f ? z0 : z1;
                out[n++] = uvs[vi * 2]; out[n++] = uvs[vi * 2 + 1];
                out[n++] = s; out[n++] = s; out[n++] = s; out[n++] = em;
            }
        }
        return n;
    }

    public void resetHand() { handBlockId = -1; if (handMesh != null) { handMesh.dispose(); handMesh = null; } }

    @Override public void dispose() {
        disposeFbo();
        worldShader.dispose(); waterShader.dispose(); spriteShader.dispose(); skyShader.dispose(); postShader.dispose();
        fsQuad.dispose();
        if (figureMesh != null) { figureMesh.dispose(); figureMesh = null; figureMeshCap = 0; }
        if (handMesh != null) { handMesh.dispose(); handMesh = null; }
        if (moonTex != null) { moonTex.dispose(); moonTex = null; }
        shapeRenderer.dispose();
        particles.dispose();
    }
}
