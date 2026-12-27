package inkrealm.gfx;

import com.badlogic.gdx.utils.Array;
import inkrealm.entity.ItemDrop;
import inkrealm.entity.Mob;
import inkrealm.entity.RemotePlayer;
import inkrealm.world.BlockHit;

public class RenderOptions {
    public float timeOfDay = 0.34f;
    public float renderScale = 1f;
    public int rtMode = 1;
    public float rtStrength = 1.35f;
    /** 显卡光追特性增强（更高步数光线步进 / 体积光）: 0 off, 1 on. */
    public int gpuRt = 0;
    /** 超分策略: 0 off, 1 DLSS 风格, 2 FSR 风格, 3 XeSS 风格. */
    public int upscaler = 0;
    /** Vendor frame generation (DLSS 3 / FSR 3 / XeSS 2): only enabled when GpuCaps detected capable hardware. */
    public boolean frameGen = false;
    /** 抗锯齿: 0 off, 1 FXAA, 2 FXAA 极致. */
    public int aaMode = 1;
    public int shadowQuality = 2;
    public int postQuality = 2;
    public int motionBlur = 0;
    public int superSample = 25;
    public int particleDensity = 2;
    public float inkStrength = 0.8f;
    public int cloudQuality = 2, cloudDistance = 128, weatherRadius = 64, entityDistance = 100;
    public boolean translucentLeaves = true, smoothLighting = true, entityShadows = true, vignette = true;
    public float chunkFade = 0.75f, bloomStrength = 1.25f;
    public int viewDistance = 7;
    public int handBlockId = 0;
    public float handSwing = 0f;
    public float handBob = 0f;
    public boolean drawHand = true;
    public boolean drawOutline = true;
    public boolean drawParticles = true;
    public boolean cinematicBloom = true;
    public boolean cinematic = false;
    public BlockHit outline = null;
    public Array<RemotePlayer> remotes = null;
    public Array<Mob> mobs = null;
    /** 1.10.19: dropped item entities rendered as spinning mini 3D cubes. */
    public Array<ItemDrop> drops = null;
    public float timeSeconds = 0f;
    /** 天空与季节系统输入（由 WorldCalendar 采样后填入）。 */
    public int dayCount = 0;
    public int season = 0;
    public int dayOfYear = 59;
    public int weather = 0;
    public float cloud = 0.18f;
    public float precipitation = 0f;
    public float snowfall = 0f;
    public float thunder = 0f;
    public float weatherFog = 0.05f;
    public float wet = 0f;
    public float windAngle = 0.5f;
    public float windStrength = 0.4f;
    public float moonPhase = 0.0f;
    /** 七月十五血月：夜空月亮与月晕染血。 */
    public boolean bloodMoon = false;
    /** 1.10.14 当前所在位面: 0 人间, 1 幽冥地府, 2 九霄天庭。 */
    public int dimension = 0;
    /** 玩家所在位置是否露天（1=露天，0=在山洞/房屋顶下）；遮蔽时屏幕雨雪与季节屏幕滤镜归零。 */
    public float skyExposure = 1f;
    /** Real frame delta used to animate particles (smooth on every refresh rate). */
    public float deltaSeconds = 0.016f;
    /** 1.9.4 自定义光影/资源包调色参数 */
    public float packSat = 1f, packContrast = 1f, packBright = 1f, packWarmth = 0f, packVignette = 0f;
    /** 1.9.4 飞行中的箭矢：每项 {x,y,z,vx,vy,vz} */
    public Array<float[]> arrows = null;
    // ---- third-person player model (人物建模)
    public boolean thirdPerson = false;
    public float selfX = 0f, selfY = 0f, selfZ = 0f;
    public float selfYaw = 0f;
    public float selfWalk = 0f;
    public float[] selfRobe = {0.64f, 0.24f, 0.18f};
    public inkrealm.entity.CharacterModel selfModel = null;
}
