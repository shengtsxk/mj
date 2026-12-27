package inkrealm.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonValue;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.core.Session;
import inkrealm.core.VoiceService;
import inkrealm.core.save.PlayerState;
import inkrealm.entity.CharacterModel;
import inkrealm.core.save.SaveManager;
import inkrealm.core.save.WorldMeta;
import inkrealm.entity.ItemDrop;
import inkrealm.entity.Mob;
import inkrealm.entity.Player;
import inkrealm.entity.RemotePlayer;
import inkrealm.gfx.RenderOptions;
import inkrealm.net.NetClient;
import inkrealm.ui.GuidePanel;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkUI;
import inkrealm.ui.InventoryPanel;
import inkrealm.ui.SettingsPanel;
import inkrealm.ui.SmeltPanel;
import inkrealm.ui.SocialPanel;
import inkrealm.ui.StackHolder;
import inkrealm.ui.TouchControls;
import inkrealm.ui.TradePanel;
import inkrealm.world.BlockDef;
import inkrealm.world.BlockHit;
import inkrealm.world.Blocks;
import inkrealm.world.Chunk;
import inkrealm.world.Crafting;
import inkrealm.world.ItemDef;
import inkrealm.world.RealmGen;
import inkrealm.world.World;
import inkrealm.world.WorldGen;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Core gameplay: first-person voxel building, ray-traced ink rendering, HUD, chat, friends, voice and multiplayer sync. */
public class GameScreen extends InkScreen {
    // ---- world / player
    private final World world;
    private final WorldMeta meta;
    private final PlayerState st;
    private final NetClient net;
    private final boolean multiplayer;
    private final Player player = new Player();
    private final PerspectiveCamera cam;
    private final RenderOptions opt = new RenderOptions();
    private final Vector3 tmpEye = new Vector3(), tmpDir = new Vector3(), tmpBack = new Vector3(), tmpRay = new Vector3();
    private final int[] hotbar;
    private final int[] counts;
    /** 1.10.13: 36 槽行囊（0-8 快捷栏 + 9-35 背包）中每格武器的剩余耐久。 */
    private final int[] durability;
    private boolean creative;
    private int selected;
    private final boolean mobile;
    private final VoiceService voice;
    private final TouchControls touch;
    private final InputMultiplexer inputMux;

    // ---- game state
    private int overlay = 0; // 0 playing, 1 pause, 2 settings, 3 social, 4 inventory, 5 trade
    private boolean leftToMenu = false, disposed = false;
    private float autoSaveTimer = 0f, playSession = 0f;
    private float breakCD = 0f, placeCD = 0f, handSwing = 0f, bobPhase = 0f, movingAmt = 0f, walkDist = 0f;
    private float lookGrace = 0f;
    private boolean cursorWasPlaying = false;
    private float blockNameToast = 0f, toastTimer = 0f, chatVisibleTimer = 0f, lastNoAuthToast = -10f;
    private String blockName = "", toastText = "";
    private boolean showDebug = false;
    private BlockHit hit;
    // ---- 1.9.4 挖掘进度（按住持续挖，时长按 Minecraft 硬度/工具速度公式）、触屏瞄准方向与箭矢
    private float mineProgress = 0f, mineSoundCD = 0f, bowCharge = 0f;
    private int mineX = Integer.MIN_VALUE, mineY, mineZ;
    private boolean touchAimActive = false;
    private float tapDirX = 0f, tapDirY = 0f, tapDirZ = -1f;
    private static final class ArrowShot {
        float x, y, z, vx, vy, vz, life = 4.5f, power = 1f;
        final float[] draw = new float[6];
    }
    private final Array<ArrowShot> arrowShots = new Array<ArrowShot>();
    private final Array<float[]> arrowDraw = new Array<float[]>();
    // ---- 1.5.0 third-person character model (人物建模)
    private CharacterModel characterModel;
    private long modelStamp = -1L;
    private float modelCheckTimer = 0f;
    private boolean leftDown = false, rightDown = false, prevRightDown = false, prevTouchBreak = false, prevTouchPlace = false;
    private long lastJumpTap = 0L;
    private boolean sprintLatch = false;
    /** 1.9.1: 房主作弊开关（单机默认开启；联机仅房主可 /cheats on|off），以及无敌模式。 */
    private boolean cheatsEnabled = true;
    private boolean godMode = false;
    private float underwaterCooldown = 0f;
    // ---- 1.10.14 位面 / 传送门 / 熔岩 / 近水环境音
    private float portalCooldown = 0f, lavaTick = 0f, lavaMsgCD = 0f;
    private float waterScanTimer = 0f, waterTarget = 0f, waterAmbient = 0f;
    private int realmSettled = -1;
    private boolean realmBossPending = false;
    private final java.util.HashSet<Integer> spawnedBossTypes = new java.util.HashSet<Integer>();
    private float saveShowTimer = 0f;
    private String fpsTextCache; private int fpsTextVal = -1; private float fpsTextW;
    private float fpsAccum = 0f; private int fpsFrames = 0; private int smoothFps = 60;
    // 1.10.20: dev-only backend benchmark (INKREALM_BENCH=warmupSeconds,runSeconds) writes logs/bench.txt then exits.
    private boolean benchParsed = false, benchEnabled = false, benchDone = false;
    private float benchWarm = 3f, benchRun = 10f, benchElapsed = 0f;
    private int benchFrames = 0;
    private float[] benchSamples = new float[32768];
    /** 1.9.2 Android-only adaptive resolution: lowers FBO scale when FPS drops, raises it back near the user's setting. */
    private final boolean mobileGpu;
    private float mobileDynScale = -1f, mobileScaleCap = -1f, mobileScaleTimer = 0f;
    // 1.9.0 平滑视角：触屏/鼠标转动先写入目标角度，镜头按帧指数追随，消除移动时的抖动
    private float viewYaw = 0f, viewPitch = 0f; private boolean viewInit = false;
    private final Vector3 hudProj = new Vector3();
    // 1.9.5 Android 性能：HUD 每帧上百次颜色临时对象全部改用 1024 槽环形 Color 池，消除每帧 ~60 次 Color 分配。
    private static final Color[] HUD_COL_RING = new Color[2048];
    static { for (int i = 0; i < HUD_COL_RING.length; i++) HUD_COL_RING[i] = new Color(); }
    private int hudColIdx = 0;
    private Color col(float r, float g, float b, float a) {
        Color c = HUD_COL_RING[hudColIdx];
        hudColIdx = (hudColIdx + 1) & 2047;
        c.set(r, g, b, a);
        return c;
    }

    // ---- network / social / voice
    private final Map<String, RemotePlayer> remotes = new HashMap<String, RemotePlayer>();
    private final Array<RemotePlayer> renderRemotes = new Array<RemotePlayer>();
    private float moveSendTimer = 0f, pingTimer = 0f;
    private int lastSocialVersion = -1;
    private boolean voiceActive = false;
    private String lastVoiceFrom = ""; private float lastVoiceTime = -10f;
    private boolean voiceErrorShown = false;
    private String pauseSub = "";

    // ---- chat
    private static class ChatLine {
        String from, text, time = ""; Color color; float t0; boolean system;
        // 1.9.6: wrapped text/width cached per chat line until the viewport width changes.
        String renderFull, renderBody; float renderTw; float renderW = -1f;
    }
    private String lastDmFrom = "";
    private final Array<ChatLine> chatLines = new Array<ChatLine>();
    private boolean chatOpen = false;
    private TextField chatField;
    private StackHolder chatBar;

    // ---- overlays
    private Table pauseLayer, settingsLayer, socialLayer, inventoryLayer, tradeLayer, smeltLayer, guideLayer;
    private GuidePanel activeGuide;
    private boolean inventoryTableMode = false;
    private TradePanel tradePanel;
    private SmeltPanel smeltPanel;
    // ---- 1.7.0 farming, light HUD, horse riding & villager breeding
    private boolean showLight = false;
    private float farmTimer = 0f, breedTimer = 1.2f;
    private final java.util.HashMap<Long, Float> cropGrowth = new java.util.HashMap<Long, Float>();
    // ---- 1.6.0 signs, climate, combat feel, city hints
    private StackHolder signBar;
    private TextField signField;
    private boolean signOpen = false;
    private int signEditX, signEditY, signEditZ;
    private float slashTimer = 0f;
    private int slashSide = 1, slashSeq = 0;
    private float bodyWarmth = 50f, tempTick = 0f, tempWarnTimer = 0f, tempBodyC = 36.8f;
    private int tempState = 0;
    private float envHeat = 0f, envCool = 0f, tempScanTimer = 0f;
    private String weatherHint = "";
    private long lastCityKey = Long.MIN_VALUE;
    private Table pauseButtons;
    private Label pauseInfo;
    private SettingsPanel settingsPanel;
    private SocialPanel socialPanel;
    private final TextureRegion[] tileRegions = new TextureRegion[256];
    // ---- 1.3.0 survival: mobs, health, armour, circuits
    private final Array<Mob> mobs = new Array<Mob>();
    /** 1.9.6: reusable raycast results (aim + third-person camera probe) and sword-sweep target list. */
    private final BlockHit aimHit = new BlockHit(), thirdHit = new BlockHit();
    private final Array<Mob> sweepScratch = new Array<Mob>();
    private int nextMobId = 1;
    private float mobSpawnTimer = 2.2f, circuitTimer = 0f, hurtFlash = 0f, playerAttackCD = 0f;
    // ---- 1.10.19: dropped item entities, pickup feed, drowning oxygen, fish spawn timer & bed respawn point
    private final Array<ItemDrop> drops = new Array<ItemDrop>();
    private static final class PickupNotice {
        int id, count; String text; float life;
        PickupNotice(int id, int count, String text) { this.id = id; this.count = count; this.text = text; this.life = 3.6f; }
    }
    private final Array<PickupNotice> pickupNotices = new Array<PickupNotice>();
    private float breath = 100f, drownTick = 0f, drownWarnCD = 0f, fishSpawnTimer = 1.6f;
    private boolean hasBedSpawn = false;
    private float bedSpawnX = 0f, bedSpawnY = 0f, bedSpawnZ = 0f;
    private int bedBlockX = 0, bedBlockY = 0, bedBlockZ = 0;
    /** 1.9.3 environmental weather: sky exposure (0 sheltered under roof/cave, 1 open sky) & blood-moon night tracker. */
    private float skyExposure = 1f, skyExposureTarget = 1f;
    private boolean bloodNightPrev = false;
    private float circuitAccum = 0f;
    private float playerHp = 100f;
    /** 1.10.13 survival vitals: hunger 0..20 (cooked food), stamina 0..100, fall tracking. */
    private float hunger = 20f, stamina = 100f;
    private float hungerDrainAcc = 0f, starveTick = 0f, hungerRegenTick = 0f, staminaRegenDelay = 0f, staminaWarnCD = 0f;
    private boolean prevJumpDown = false;
    private float lowStaminaMsgCD = 0f;
    private final int[] armor = new int[4];
    // ---- 1.2.0 sky / calendar / weather
    private final inkrealm.world.WorldCalendar.Sample sky = new inkrealm.world.WorldCalendar.Sample();
    private int weatherOverride = -1;

    // ---- 1.9.6 HUD text/width caches: rebuild strings & glyph layouts only when the displayed values change.
    // Previously top bar / look pill / vitals / mob labels / hotbar counts allocated dozens of Strings per frame.
    private static final String[] SLOT_LABELS = {"1", "2", "3", "4", "5", "6", "7", "8", "9"};
    private static final String[] TIPS_MOBILE = {
            "① 左下摇杆行走，推满即疾跑；右侧滑动转视角。",
            "② 轻点方块放置、轻点生物攻击（与电脑同一套伤害/横扫/扣血）；长按方块挖掘、长按生物攻击。",
            "③ 右上「包」打开 27 格背包 + 9 格快捷栏与合成；吃熟食补饱食度、饱食充足缓慢回血，武器有耐久。",
            "④ 点「聊」输入 /help 看完整指令；/gm creative 切创造；房主可 /cheats on。"
    };
    private static final String[] TIPS_DESKTOP = {
            "① WASD 行走 · 空格跳跃 · Shift 潜行/下降 · Ctrl 或 R 疾跑（手机推满摇杆）。",
            "② 左键挖掘/攻击（持剑触发挥墨斩击）· 右键放置方块/使用工作台 · 滚轮或 1-9 选物品。",
            "③ E 打开 27+9 格背包与合成 · 吃熟食补饱食度 · 剑/弓有耐久 · T/Enter 聊天 · F5 视角 · L 光照。",
            "④ 输入 /help 查看指令集；/cheats on|off 开关作弊（联机仅房主可开），/gm creative 随时切模式。"
    };
    private static boolean sameStr(String a, String b) { return a == b || (a != null && a.equals(b)); }
    private final String[] countLabels = new String[9];
    private final int[] countLabelVals = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE,
            Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
    private int blockPillId = -1;
    private String blockPillText = "";
    private int clockCacheMin = -1;
    private String clockCacheStr = "00:00";
    private String vitalsCache;
    private int vitalsHpKey = Integer.MIN_VALUE, vitalsArmorKey = Integer.MIN_VALUE;
    private boolean vitalsShieldKey;
    private float vitalsW;
    private String vitalsHungerCache, vitalsStaminaCache;
    private int vitalsHungerKey = Integer.MIN_VALUE, vitalsStaminaKey = Integer.MIN_VALUE;
    private String tempLabelCache;
    private int tempLabelBodyKey = Integer.MIN_VALUE;
    private String tempLabelHintKey;
    private float tempLabelW;
    private String topLineCache;
    private float topLineW;
    private int topMinute = -1, topSeason = -1, topMonth = -1, topDay = -1, topRt = -1, topCreative = -1, topMulti = -1, topDim = -1; private float topTempKey = -999f;
    private String topWeather, topMoon, topSeasonName, topName, topServer;
    private String lookLabelCache;
    private float lookLabelW;
    private int lookKeyId = -1, lookKeyX, lookKeyY, lookKeyZ, lookKeyD10 = -1, lookKeyAux = -1;
    private String lookSignShown;
    private float lookSignW;
    private String lookSignSrc;
    private int lookSignId = -1;
    private String worldTypeLower = "";

    public GameScreen(InkGame game, World world, WorldMeta meta, PlayerState st, NetClient net) {
        super(game);
        this.world = world; this.meta = meta; this.st = st; this.net = net;
        this.worldTypeLower = world.worldType == null ? "" : world.worldType.toLowerCase(java.util.Locale.US);
        this.multiplayer = net != null;
        this.mobile = PlatformHost.get().isMobile();
        this.mobileGpu = this.mobile;
        this.hotbar = new int[Crafting.INV_SIZE]; this.counts = new int[Crafting.INV_SIZE]; this.durability = new int[Crafting.INV_SIZE];
        if (st.hotbar == null || st.hotbar.length < 9) {
            st.hotbar = PlayerState.creativeDefault().hotbar;
        }
        if (st.counts == null || st.counts.length < 9) st.counts = new int[9];
        if (st.durability == null || st.durability.length < 9) st.durability = new int[9];
        System.arraycopy(st.hotbar, 0, hotbar, 0, Math.min(9, st.hotbar.length));
        System.arraycopy(st.counts, 0, counts, 0, Math.min(9, st.counts.length));
        System.arraycopy(st.durability, 0, durability, 0, Math.min(9, st.durability.length));
        // 1.10.13: 旧存档 9 格自动扩容为 36 格 MC 式行囊；第 9..35 格为空背包。
        this.creative = st.creative;
        Crafting.normalize(hotbar, counts, durability);
        for (int i = 0; i < Crafting.INV_SIZE; i++) if (Crafting.isWeapon(hotbar[i]) && durability[i] <= 0) durability[i] = Crafting.maxDurability(hotbar[i]);
        this.selected = MathUtils.clamp(st.selected, 0, 8);
        if (st.armor == null || st.armor.length < 4) st.armor = new int[4];
        System.arraycopy(st.armor, 0, armor, 0, 4);
        playerHp = (st.hp > 0f && st.hp <= 100f) ? st.hp : 100f;
        breath = 100f; drownTick = 0f;
        hasBedSpawn = st.hasBedSpawn; bedSpawnX = st.bedSpawnX; bedSpawnY = st.bedSpawnY; bedSpawnZ = st.bedSpawnZ;
        bedBlockX = st.bedBlockX; bedBlockY = st.bedBlockY; bedBlockZ = st.bedBlockZ;
        hunger = (st.hunger >= 0f && st.hunger <= 20f) ? st.hunger : 20f;
        stamina = (st.stamina >= 0f && st.stamina <= 100f) ? st.stamina : 100f;
        if (multiplayer) creative = !"survival".equals(net.mode);
        cheatsEnabled = !multiplayer;
        if (!mobileGpu) game.settings.rtMode = MathUtils.clamp(meta.rtMode, 0, 2);
        else game.settings.rtMode = 0; // 安卓轻量管线不做屏幕空间光追，避免手机掉帧
        if (!creative && !st.gotStarterSilver) {
            st.gotStarterSilver = true;
            Crafting.give(hotbar, counts, durability, Blocks.SILVER, 30);
        }

        syncCharacterModel(true);
        player.teleport(st.x, st.y, st.z, st.yaw, st.pitch);
        player.flying = (creative || hasWings()) && st.flying;
        if (!st.hasPosition) {
            int[] sp = world.generator.findSpawn();
            player.teleport(sp[0] + 0.5f, sp[1] + 1.2f, sp[2] + 0.5f, bestSpawnYaw(sp), -7f);
            st.hasPosition = true;
            st.x = player.pos.x; st.y = player.pos.y; st.z = player.pos.z;
        }
        realmSettled = RealmGen.dimensionAt((int) Math.floor(player.pos.x), (int) Math.floor(player.pos.z));
        realmBossPending = realmSettled != RealmGen.DIM_OVERWORLD;
        cam = new PerspectiveCamera(game.settings.fov, 16f / 9f, 720f);
        cam.near = 0.08f; cam.far = 640f; cam.update();
        opt.viewDistance = mobileGpu ? Math.min(game.settings.viewDistance, 6) : MathUtils.clamp(game.settings.viewDistance, 3, 64);
        opt.rtMode = mobileGpu ? 0 : game.settings.rtMode;
        opt.inkStrength = game.settings.inkStrength;
        opt.drawHand = true;

        voice = PlatformHost.get().createVoiceService();
        if (voice != null) voice.setVolume(game.settings.voiceVolume);

        buildChat();
        buildSignBar();
        buildOverlays();

        touch = new TouchControls(new TouchControls.Callback() {
            @Override public void onLook(float dx, float dy) { addLook(dx, dy, true); }
            @Override public void onJump() { onJumpTap(); }
            @Override public void onFlyToggle() { toggleFly(); }
            @Override public void onBreak(boolean down) { if (down) breakCD = 0f; }
            @Override public void onPlace(boolean down) { if (down) placeCD = 0f; }
            @Override public void onHotbar(int index) { selectSlot(index); }
            @Override public void onMenu() { openPause(); }
            @Override public void onChat() { openChat(""); }
            @Override public void onSocial() { openSocial(); }
            @Override public void onVoice(boolean down) { if (down) startVoice(); else stopVoice(); }
            @Override public void onBackpack() { openInventory(); }
        });
        touch.creative = creative;
        touch.flying = player.flying;
        touch.setVisible(false);
        touch.setTouchable(Touchable.disabled);
        stage.addActor(touch);
        // keep interactive layers above touch controls: they are re-added now
        stage.addActor(chatBar);
        stage.addActor(pauseLayer);
        stage.addActor(settingsLayer);
        stage.addActor(socialLayer);
        stage.addActor(inventoryLayer);
        stage.addActor(signBar);
        stage.addActor(tradeLayer);
        stage.addActor(smeltLayer);
        stage.addActor(guideLayer);

        inputMux = new InputMultiplexer(stage, gameplayInput, new InputAdapter() {
            @Override public boolean keyDown(int keycode) {
                if (overlay == 4 && (keycode == Input.Keys.E || keycode == Input.Keys.ESCAPE)) { setOverlay(0); return true; }
                if (overlay == 3 && (keycode == Input.Keys.O || keycode == Input.Keys.ESCAPE)) { setOverlay(0); return true; }
                if (overlay == 5 && keycode == Input.Keys.ESCAPE) { setOverlay(0); return true; }
                if (overlay == 6 && keycode == Input.Keys.ESCAPE) { setOverlay(0); return true; }
                if (overlay == 7 && (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.E)) { setOverlay(1); return true; }
                if (overlay == 1 && keycode == Input.Keys.ESCAPE) { setOverlay(0); return true; }
                return false;
            }
        });
        if (multiplayer) initNetwork();
    }

    // ====================================================================== setup helpers
    private float bestSpawnYaw(int[] sp) {
        // Face the most open, downhill vista from the spawn point instead of staring into a hillside.
        return world.generator.bestVistaYaw(sp);
    }

    private void buildChat() {
        chatBar = new StackHolder();
        chatBar.background(InkUI.patch22, new Color(0.055f, 0.07f, 0.075f, 0.86f), 1f);
        Table t = new Table();
        t.left();
        t.pad(6, 14, 6, 12);
        t.add(InkUI.label("对 话", Assets.b19, new Color(0.88f, 0.80f, 0.62f, 0.95f))).padRight(12);
        chatField = InkUI.textField("说点什么…（Enter 发送 · Esc 取消 · /help 查看指令）", 19, 860, 42, false);
        chatField.setMaxLength(160);
        chatField.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) { submitChat(); return true; }
                if (keycode == Input.Keys.ESCAPE) { closeChat(); return true; }
                return false;
            }
        });
        t.add(chatField).width(860).height(42);
        chatBar.content(t);
        chatBar.setBounds(24, 98, 960, 54);
        chatBar.setVisible(false);
        chatBar.setTouchable(Touchable.disabled);
    }

    private void buildSignBar() {
        signBar = new StackHolder();
        signBar.background(InkUI.patch22, new Color(0.055f, 0.07f, 0.075f, 0.90f), 1f);
        Table t = new Table();
        t.left();
        t.pad(6, 14, 6, 12);
        t.add(InkUI.label("题 字", Assets.b19, new Color(0.88f, 0.80f, 0.62f, 0.95f))).padRight(12);
        signField = InkUI.textField("在告示牌上题字（Enter 落笔 · Esc 取消）", 19, 760, 42, false);
        signField.setMaxLength(48);
        signField.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) { commitSign(); return true; }
                if (keycode == Input.Keys.ESCAPE) { closeSign(); return true; }
                return false;
            }
        });
        t.add(signField).width(760).height(42);
        signBar.content(t);
        signBar.setSize(940, 54);
        signBar.setVisible(false);
        signBar.setTouchable(Touchable.disabled);
        // Capture ESC / Enter before the focused TextField can swallow them.
        stage.addCaptureListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (!signOpen) return false;
                if (keycode == Input.Keys.ESCAPE) { closeSign(); return true; }
                if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) { commitSign(); return true; }
                return false;
            }
        });
    }

    private void openSignEditor(int x, int y, int z) {
        if (overlay != 0 || chatOpen) return;
        signEditX = x; signEditY = y; signEditZ = z;
        int id = world.getBlock(x, y, z);
        if (id != Blocks.SIGN_LARGE && id != Blocks.SIGN_SMALL) return;
        closeChatSilently();
        String cur = world.signAt(x, y, z);
        signField.setText(cur == null ? "" : cur);
        signOpen = true;
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        signBar.setBounds(W / 2f - 470f, H / 2f + 56f, 940f, 54f);
        signBar.setVisible(true);
        signBar.setTouchable(Touchable.enabled);
        stage.setKeyboardFocus(signField);
        updateCursorAndControls();
    }

    private void commitSign() {
        if (!signOpen) return;
        String text = signField.getText() == null ? "" : signField.getText().trim();
        if (text.length() > 48) text = text.substring(0, 48);
        world.setSign(signEditX, signEditY, signEditZ, text);
        if (Assets.audio != null) Assets.audio.click();
        toast(text.isEmpty() ? "已擦去告示牌字迹" : "题字已落于告示牌（" + defName(world.getBlock(signEditX, signEditY, signEditZ)) + "）");
        closeSign();
    }

    private void closeSign() {
        if (!signOpen) return;
        signOpen = false;
        if (signBar != null) {
            signBar.setVisible(false);
            signBar.setTouchable(Touchable.disabled);
        }
        try { stage.setKeyboardFocus(null); } catch (Throwable ignored) {}
        updateCursorAndControls();
    }

    private void closeSignSilently() {
        if (!signOpen) return;
        signOpen = false;
        if (signBar != null) { signBar.setVisible(false); signBar.setTouchable(Touchable.disabled); }
    }

    private static Table darkLayer() {
        Table layer = new Table();
        layer.setFillParent(true);
        layer.setBackground(new TextureRegionDrawable(InkUI.whiteRegion));
        layer.setColor(0.035f, 0.05f, 0.055f, 0.66f);
        layer.setVisible(false);
        layer.setTouchable(Touchable.disabled);
        layer.addListener(new InputListener() {
            @Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) { return true; }
        });
        return layer;
    }

    private void buildOverlays() {
        // ---------------- pause
        pauseLayer = darkLayer();
        StackHolder pp = new StackHolder();
        pp.background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.97f), 1f);
        pp.setSize(480, 600);
        Table pc = new Table();
        pc.top();
        pc.pad(24, 34, 22, 34);
        pc.add(InkUI.label("暂 停 · 山 河 小 憩", Assets.t46, InkUI.TEXT)).padBottom(4).row();
        pauseInfo = InkUI.label("", Assets.b16, InkUI.TEXT_MUTED);
        pc.add(pauseInfo).width(410).padBottom(12).row();
        pauseButtons = new Table();
        pc.add(pauseButtons).width(410).row();
        pc.add().expandY().row();
        pc.add(InkUI.label("WASD 行走 · 双击 W / R 冲刺 · 空格 跳跃/上浮 · Shift 潜行/下降\nF 飞行(创造) · 左键 凿除 · 右键 放置 · 滚轮/1-9 切换方块\nE 方块图鉴 · O 社交好友 · 按住 V 传音 · Enter/T 聊天 · F3 调试", Assets.b14, InkUI.TEXT_MUTED, true)).width(410).left().padTop(8).row();
        pp.content(pc);
        pauseLayer.add(pp).width(480).height(600);
        pauseLayer.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE) { setOverlay(0); return true; }
                return false;
            }
        });

        // ---------------- settings
        settingsLayer = darkLayer();
        settingsPanel = new SettingsPanel(game.settings, new Runnable() {
            @Override public void run() {
                game.settings.applyAudio();
                if (voice != null) voice.setVolume(game.settings.voiceVolume);
                meta.rtMode = game.settings.rtMode;
                applySettingsToOpt();
                if (Assets.renderer != null) Assets.renderer.rtSupported = true;
                applyUiScale();
            }
        }, new Runnable() {
            @Override public void run() { setOverlay(0); }
        });
        settingsLayer.add(settingsPanel).width(SettingsPanel.PANEL_W).height(SettingsPanel.PANEL_H);
        settingsLayer.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE) { game.settings.save(); setOverlay(0); return true; }
                return false;
            }
        });

        // ---------------- social
        socialLayer = darkLayer();
        socialPanel = new SocialPanel(net, new Runnable() {
            @Override public void run() { setOverlay(0); }
        }, new SocialPanel.Whisper() {
            @Override public void whisper(final String name) {
                setOverlay(0);
                Gdx.app.postRunnable(new Runnable() {
                    @Override public void run() { openChat("/w " + name + " "); }
                });
            }
        });
        socialLayer.add(socialPanel).width(SocialPanel.PW).height(SocialPanel.PH);
        socialLayer.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE) { setOverlay(0); return true; }
                return false;
            }
        });

        // ---------------- inventory
        inventoryLayer = darkLayer();
        inventoryLayer.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.E) { setOverlay(0); return true; }
                return false;
            }
        });

        // ---------------- 1.6.0 ancient-town trading panel
        tradeLayer = darkLayer();
        tradeLayer.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE) { setOverlay(0); return true; }
                return false;
            }
        });

        // ---------------- 1.7.0 furnace smelting panel
        smeltLayer = darkLayer();
        smeltLayer.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE) { setOverlay(0); return true; }
                return false;
            }
        });

        // ---------------- 1.10.14 玩法介绍（独立卷轴面板）
        guideLayer = darkLayer();
        guideLayer.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.E) { setOverlay(1); return true; }
                return false;
            }
        });
    }

    private void initNetwork() {
        net.listener = new NetClient.Listener() {
            @Override public void onDisconnected(String reason) {
                if (disposed || leftToMenu) return;
                if (net != null) net.listener = null;
                addSystem("与服务器的连接已断开：" + reason);
                pauseSub = "连接已断开：" + reason;
                stopVoice();
                openPause();
            }
        };
        lastSocialVersion = net.socialVersion;
        String me = net.username;
        for (String n : net.playersSnapshot()) if (n != null && !n.equals(me)) ensureRemote(n, true);
    }

    private RemotePlayer ensureRemote(String name, boolean snap) {
        if (name == null || name.isEmpty()) return null;
        RemotePlayer rp = remotes.get(name);
        if (rp == null) {
            rp = new RemotePlayer(name);
            remotes.put(name, rp);
            renderRemotes.add(rp);
        }
        return rp;
    }

    // ====================================================================== input
    private final InputProcessor gameplayInput = new InputAdapter() {
        @Override public boolean keyDown(int keycode) {
            if (overlay != 0 || chatOpen || signOpen) return false;
            if (keycode == Input.Keys.ESCAPE) { openPause(); return true; }
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.T || keycode == Input.Keys.SLASH) {
                final String prefix = keycode == Input.Keys.SLASH ? "/" : "";
                // Defer one frame so the same keystroke's keyTyped event cannot leak a stray 't' or '/' into the field.
                Gdx.app.postRunnable(new Runnable() { @Override public void run() { if (overlay == 0 && !chatOpen) openChat(prefix); } });
                return true;
            }
            if (keycode == Input.Keys.E) { openInventory(); return true; }
            if (keycode == Input.Keys.O) { openSocial(); return true; }
            if (keycode == Input.Keys.V) { startVoice(); return true; }
            if (keycode == Input.Keys.F) { toggleFly(); return true; }
            if (keycode == Input.Keys.F3) { showDebug = !showDebug; return true; }
            if (keycode == Input.Keys.L) {
                showLight = !showLight;
                toast(showLight ? "光照强度显示已开启 · 右侧面板显示天空光 / 方块光 / 综合光（再按 L 关闭）" : "光照强度显示已关闭");
                return true;
            }
            if (keycode == Input.Keys.F5) {
                game.settings.thirdPerson = !game.settings.thirdPerson;
                game.settings.save();
                toast(game.settings.thirdPerson ? "第三人称 · 人物模型已显示（F5 切回）" : "第一人称视角（F5 切到第三人称）");
                return true;
            }
            if (keycode == Input.Keys.SPACE) { onJumpTap(); return true; }
            if (keycode >= Input.Keys.NUM_1 && keycode <= Input.Keys.NUM_9) { selectSlot(keycode - Input.Keys.NUM_1); return true; }
            return false;
        }
        @Override public boolean keyUp(int keycode) {
            if (keycode == Input.Keys.V) { stopVoice(); return true; }
            if (keycode == Input.Keys.W) sprintLatch = false;
            return false;
        }
        @Override public boolean touchDown(int screenX, int screenY, int pointer, int button) {
            if (overlay != 0 || chatOpen || signOpen) return false;
            if (button == Input.Buttons.LEFT) { leftDown = true; breakCD = 0f; return true; }
            if (button == Input.Buttons.RIGHT) { rightDown = true; placeCD = 0f; return true; }
            if (button == Input.Buttons.MIDDLE) { pickBlock(); return true; }
            return false;
        }
        @Override public boolean touchUp(int screenX, int screenY, int pointer, int button) {
            if (button == Input.Buttons.LEFT) leftDown = false;
            if (button == Input.Buttons.RIGHT) rightDown = false;
            return false;
        }
        @Override public boolean scrolled(float amountX, float amountY) {
            if (overlay != 0 || chatOpen || signOpen) return false;
            if (amountY != 0) { selectSlot((selected + (amountY > 0 ? 1 : 8)) % 9); return true; }
            return false;
        }
    };

    private void addLook(float dx, float dy, boolean touchLook) {
        if (overlay != 0 || chatOpen || signOpen) return;
        float s = game.settings.sensitivity * (touchLook ? game.settings.touchSensitivity * 2.15f : 0.13f);
        if (!touchLook) { dx = MathUtils.clamp(dx, -90f, 90f); dy = MathUtils.clamp(dy, -90f, 90f); }
        player.yaw -= dx * s;
        player.pitch -= dy * s * (game.settings.invertY ? -1f : 1f);
        player.pitch = MathUtils.clamp(player.pitch, -89f, 89f);
    }

    private void onJumpTap() {
        long now = System.nanoTime();
        if (creative && now - lastJumpTap < 300_000_000L) { toggleFly(); lastJumpTap = 0L; }
        else lastJumpTap = now;
    }

    private boolean hasWings() {
        for (int i = 0; i < Crafting.INV_SIZE && i < hotbar.length; i++) {
            if (hotbar[i] == Blocks.WINGS && (creative || counts[i] > 0)) return true;
        }
        return false;
    }

    private void toggleFly() {
        boolean wing = creative || hasWings();
        if (!wing) { toast("生存模式无法御风飞行 · 需在行囊携带「青鸾羽翼」"); return; }
        if (!player.flying && !creative && stamina <= 0.8f) { warnLowStamina(); return; }
        player.flying = !player.flying;
        player.vel.y = 0f;
        touch.flying = player.flying;
        if (creative) toast(player.flying ? "御风而行 · 飞行开启（空格升 / Shift 降）" : "落地生根 · 飞行关闭");
        else toast(player.flying ? "青鸾展翼 · 飞行开启（消耗体力 · 空格升 / Shift 降 · 右键烟花冲刺）" : "青鸾收翼 · 飞行关闭");
    }

    private void selectSlot(int i) {
        if (i < 0 || i > 8) return;
        if (selected != i) { selected = i; blockNameToast = 2.2f; }
    }

    // ====================================================================== overlays & chat
    private void setOverlay(int o) {
        if (overlay == o && o != 0) return;
        if (overlay == 4 && o != 4 && activeInventory != null) activeInventory.stashCursor();
        overlay = o;
        boolean showPause = o == 1, showSet = o == 2, showSoc = o == 3, showInv = o == 4, showTrade = o == 5, showSmelt = o == 6, showGuide = o == 7;
        closeSignSilently();
        if (pauseLayer != null) {
            pauseLayer.setVisible(showPause);
            pauseLayer.setTouchable(showPause ? Touchable.enabled : Touchable.disabled);
            if (showPause) rebuildPauseButtons();
        }
        if (settingsLayer != null) {
            settingsLayer.setVisible(showSet);
            settingsLayer.setTouchable(showSet ? Touchable.enabled : Touchable.disabled);
        }
        if (socialLayer != null) {
            socialLayer.setVisible(showSoc);
            socialLayer.setTouchable(showSoc ? Touchable.enabled : Touchable.disabled);
            if (showSoc) { socialPanel.refresh(); }
        }
        if (inventoryLayer != null) {
            inventoryLayer.setVisible(showInv);
            inventoryLayer.setTouchable(showInv ? Touchable.enabled : Touchable.disabled);
        }
        if (tradeLayer != null) {
            tradeLayer.setVisible(showTrade);
            tradeLayer.setTouchable(showTrade ? Touchable.enabled : Touchable.disabled);
            if (showTrade && tradePanel != null) tradePanel.refresh();
        }
        if (smeltLayer != null) {
            smeltLayer.setVisible(showSmelt);
            smeltLayer.setTouchable(showSmelt ? Touchable.enabled : Touchable.disabled);
        }
        if (guideLayer != null) {
            guideLayer.setVisible(showGuide);
            guideLayer.setTouchable(showGuide ? Touchable.enabled : Touchable.disabled);
            if (showGuide) openGuideLayer();
        }
        if (o != 0) { stopVoice(); closeChatSilently(); }
        updateCursorAndControls();
        if (o == 1) stage.setKeyboardFocus(pauseLayer);
        else if (o == 2) stage.setKeyboardFocus(settingsLayer);
        else if (o == 3) stage.setKeyboardFocus(socialLayer);
        else if (o == 4) stage.setKeyboardFocus(inventoryLayer);
        else if (o == 5) stage.setKeyboardFocus(tradeLayer);
        else if (o == 6) stage.setKeyboardFocus(smeltLayer);
        else if (o == 7) stage.setKeyboardFocus(guideLayer);
        else stage.setKeyboardFocus(null);
    }

    private void openGuideLayer() {
        if (activeGuide == null) {
            activeGuide = new GuidePanel();
            activeGuide.onClose(new Runnable() {
                @Override public void run() { setOverlay(1); }
            });
        }
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        float pw = Math.min(GuidePanel.PW, W - 60f), ph = Math.min(GuidePanel.PH, H - 50f);
        guideLayer.clearChildren();
        guideLayer.add(activeGuide).width(pw).height(ph);
    }

    private void updateCursorAndControls() {
        boolean playing = overlay == 0 && !chatOpen && !signOpen;
        boolean showTouch = mobile && playing;
        if (touch != null) {
            touch.setVisible(showTouch);
            touch.setTouchable(showTouch ? Touchable.enabled : Touchable.disabled);
            if (!showTouch) { touch.moveX = touch.moveY = 0f; touch.breaking = touch.placing = false; touch.jumpHeld = touch.descendHeld = false; }
        }
        if (chatBar != null) {
            chatBar.setVisible(chatOpen);
            chatBar.setTouchable(chatOpen ? Touchable.enabled : Touchable.disabled);
        }
        if (signBar != null) {
            signBar.setVisible(signOpen);
            signBar.setTouchable(signOpen ? Touchable.enabled : Touchable.disabled);
        }
        boolean wasPlaying = cursorWasPlaying;
        cursorWasPlaying = playing;
        if (playing && !wasPlaying && !mobile) lookGrace = 0.22f;
        try { Gdx.input.setCursorCatched(playing && !mobile); } catch (Throwable ignored) {}
    }

    private void openPause() {
        if (overlay != 0) return;
        if (pauseSub == null || pauseSub.isEmpty() || !pauseSub.startsWith("连接已断开")) pauseSub = (multiplayer ? "联机 · " : "卷宗 · ") + meta.name + " · " + (creative ? "创造" : "生存");
        setOverlay(1);
    }

    private void openTrade(final Mob trader) {
        if (overlay != 0) return;
        tradePanel = new TradePanel(hotbar, counts, new TradePanel.HireAction() {
            @Override public boolean hire() {
                if (Crafting.countOf(hotbar, counts, Blocks.SILVER) < TradePanel.HIRE_PRICE) return false;
                float wx = trader != null ? trader.x + 1.2f : player.pos.x + 1.2f;
                float wz = trader != null ? trader.z + 0.8f : player.pos.z + 0.8f;
                float wy = player.pos.y;
                int bx = (int) Math.floor(wx), bz = (int) Math.floor(wz);
                int gy = (int) Math.floor(wy);
                int ground = -1;
                for (int yy = gy + 2; yy >= gy - 5; yy--) {
                    if (Blocks.isSolid(world.getBlock(bx, yy, bz))) { ground = yy; break; }
                }
                if (ground < 0) ground = gy - 1;
                Mob w = new Mob(Mob.WORKER, bx + 0.5f, ground + 1f, bz + 0.5f);
                w.id = nextMobId++;
                w.hired = true;
                w.workTimer = 8f + (float) Math.random() * 6f;
                mobs.add(w);
                Crafting.take(hotbar, counts, Blocks.SILVER, TradePanel.HIRE_PRICE);
                toast("已招募工人 · 他会跟随你，并定时带回采集所得");
                return true;
            }
        }, new Runnable() {
            @Override public void run() { setOverlay(0); }
        });
        tradePanel.setNote(trader != null && trader.type == Mob.MERCHANT ? "行商 · 以银两互通有无（银锭可合成银两）" : "村民 · 买卖山货，也可招募工人");
        tradeLayer.clearChildren();
        tradeLayer.add(tradePanel).width(TradePanel.PW).height(TradePanel.PH);
        setOverlay(5);
    }

    private void openSmelt() {
        if (overlay != 0) return;
        smeltPanel = new SmeltPanel(hotbar, counts, new Runnable() {
            @Override public void run() { setOverlay(0); }
        });
        smeltLayer.clearChildren();
        smeltLayer.add(smeltPanel).width(SmeltPanel.PW).height(SmeltPanel.PH);
        setOverlay(6);
    }

    private void openSocial() {
        if (overlay != 0) return;
        socialPanel.refresh();
        setOverlay(3);
    }


    /** 1.9.1: casts the voxel pick ray through a stage-space touch point (not the crosshair).
     *  1.9.2 fix: run stage coordinates through the real 3D perspective camera's inverse view-projection
     *  instead of the 2D stage viewport, so mobile tap-to-place / tap-to-break lands exactly under the finger. */
    private BlockHit rayFromStage(float sx, float sy, float reach) {
        float W = Math.max(1f, viewport.getWorldWidth()), H = Math.max(1f, viewport.getWorldHeight());
        float nx = (sx / W) * 2f - 1f;
        float ny = (sy / H) * 2f - 1f;
        if (cam.far <= 1f) return null;
        cam.update();
        tmpRay.set(nx, ny, 1f).prj(cam.invProjectionView);
        tmpDir.set(tmpRay.x - cam.position.x, tmpRay.y - cam.position.y, tmpRay.z - cam.position.z);
        if (tmpDir.len2() < 1e-8f) return null;
        tmpDir.nor();
        tapDirX = tmpDir.x; tapDirY = tmpDir.y; tapDirZ = tmpDir.z;
        tmpBack.set(cam.position);
        return world.raycast(tmpBack, tmpDir, reach, aimHit);
    }

    private void openInventory() {
        if (overlay != 0) return;
        inventoryTableMode = nearCraftingTable();
        showInventoryPanel();
        setOverlay(4);
    }

    /** 1.10.14 工作台：右键直接打开合成面板并启用需工作台的玄门配方。 */
    private void openInventoryAtTable() {
        if (overlay != 0) return;
        inventoryTableMode = true;
        showInventoryPanel();
        setOverlay(4);
        toast("工作台已启用 · 玄门配方已经解锁");
    }

    private boolean nearCraftingTable() {
        int bx = (int) Math.floor(player.pos.x), by = (int) Math.floor(player.pos.y + 1f), bz = (int) Math.floor(player.pos.z);
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) for (int dy = -2; dy <= 2; dy++) {
            if (world.getBlock(bx + dx, by + dy, bz + dz) == Blocks.CRAFTING_TABLE) return true;
        }
        return false;
    }

    /** Rebuilds the palette/crafting panel in place (used after each craft so costs refresh immediately). */
    private InventoryPanel activeInventory;
    private void showInventoryPanel() {
        InventoryPanel ip = new InventoryPanel(creative, hotbar, counts, durability, new inkrealm.ui.InkUI.IntListener() {
            @Override public void changed(int id) {
                ItemDef it = Blocks.item(id);
                if (!creative && it != null && it.isArmor()) { equipArmorFromHotbar(id, it); return; }
                if (!creative && it != null && it.type == ItemDef.FOOD) { eatFood(it); return; }
                if (Blocks.isHidden(id) && !creative) return;
                hotbar[selected] = id;
                if (creative) { counts[selected] = 0; durability[selected] = 0; }
                Crafting.normalize(hotbar, counts, durability);
                blockNameToast = 2.2f;
                toast("「" + defName(id) + "」已放入第 " + (selected + 1) + " 格");
                setOverlay(0);
            }
        }, new inkrealm.ui.InkUI.IntListener() {
            @Override public void changed(int rid) {
                if (rid < 0 || rid >= Crafting.recipes().size) return;
                Crafting.Recipe r = Crafting.recipes().get(rid);
                if (Crafting.craft(r, hotbar, counts, durability, inventoryTableMode)) {
                    toast("已合成「" + r.name + "」");
                    if (Assets.audio != null) Assets.audio.sfx("open", 1f, 0.62f);
                    showInventoryPanel();
                } else {
                    toast(r.needsTable && !inventoryTableMode ? "需先放置工作台并右键打开，才能合成「" + r.name + "」" : "材料不足 · 无法合成「" + r.name + "」");
                }
            }
        }, inventoryTableMode, new Runnable() { @Override public void run() { setOverlay(0); } });
        activeInventory = ip;
        inventoryLayer.clearChildren();
        inventoryLayer.add(ip).width(InventoryPanel.PW).height(InventoryPanel.PH);
    }

    private void equipArmorFromHotbar(int id, ItemDef it) {
        for (int i = 0; i < Crafting.INV_SIZE; i++) {
            if (hotbar[i] == id && counts[i] > 0) {
                counts[i]--;
                if (counts[i] <= 0) { counts[i] = 0; hotbar[i] = Blocks.AIR; durability[i] = 0; }
                int old = armor[it.armorSlot];
                armor[it.armorSlot] = id;
                if (old != 0) Crafting.give(hotbar, counts, durability, old, 1);
                Crafting.normalize(hotbar, counts, durability);
                toast("已穿戴「" + it.name + "」 · 护甲 +" + armorTotal());
                if (overlay == 4) showInventoryPanel();
                return;
            }
        }
    }

    /** 1.10.13: 进食 —— 熟食增加饱食度（并靠饱食缓慢回血），生食只回少量生命。 */
    private void eatFood(ItemDef it) {
        for (int i = 0; i < Crafting.INV_SIZE; i++) {
            if (hotbar[i] == it.id && counts[i] > 0) {
                boolean cooked = Crafting.isCookedFood(it.id);
                boolean special = it.id == Blocks.ICED_TEA || it.id == Blocks.GOLDEN_APPLE || it.id == Blocks.ENCHANTED_APPLE;
                if (!special) {
                    if (cooked && hunger >= 19.9f) { toast("饱食已满，留着「" + it.name + "」吧"); return; }
                    if (!cooked && playerHp >= 99.5f) { toast("生食不回饱食 · 煮熟后再吃可增加饱食并缓慢回血（当前生命已满）"); return; }
                }
                counts[i]--;
                if (counts[i] <= 0) { counts[i] = 0; hotbar[i] = Blocks.AIR; durability[i] = 0; }
                if (cooked) {
                    int hv = Crafting.hungerValue(it.id);
                    float before = hunger;
                    hunger = Math.min(20f, hunger + hv);
                    if (it.id == Blocks.GOLDEN_APPLE) playerHp = Math.min(100f, playerHp + 8f);
                    else if (it.id == Blocks.ENCHANTED_APPLE) playerHp = Math.min(100f, playerHp + 20f);
                    if (it.id == Blocks.ICED_TEA) {
                        bodyWarmth = Math.max(0f, bodyWarmth - 26f);
                        toast("饮下「冰镇凉茶」 · 暑气顿消 · 饱食 +" + Math.round(hunger - before));
                    } else {
                        toast("食用熟食「" + it.name + "」 · 饱食 +" + Math.round(hunger - before) + "（饱食充足时缓慢回血）");
                    }
                } else {
                    float heal = Math.min(8f, Math.max(1.5f, it.foodHeal * 0.3f));
                    playerHp = Math.min(100f, playerHp + heal);
                    toast("食用生食「" + it.name + "」 · 生命 +" + String.format(java.util.Locale.US, "%.1f", heal) + "（不增加饱食度）");
                }
                if (Assets.audio != null) Assets.audio.sfx("open", 1f, 0.8f);
                if (overlay == 4) showInventoryPanel();
                return;
            }
        }
    }

    private void rebuildPauseButtons() {
        pauseInfo.setText(pauseSub);
        pauseButtons.clearChildren();
        pauseButtons.add(new InkButton("继 续 旅 程", InkButton.PRIMARY, 26, true, 400, 52, new Runnable() {
            @Override public void run() { setOverlay(0); }
        })).width(400).height(52).padBottom(9).row();
        String saveLabel = multiplayer ? "保存进度（联机自动同步）" : "保 存 进 度";
        InkButton saveBtn = new InkButton(saveLabel, InkButton.PAPER, 20, true, 400, 44, new Runnable() {
            @Override public void run() {
                if (multiplayer) { toast("联机世界由服务器实时保存，无需手动存档"); setOverlay(0); return; }
                saveNow(); setOverlay(0);
            }
        });
        pauseButtons.add(saveBtn).width(400).height(44).padBottom(9).row();
        pauseButtons.add(new InkButton("设 置", InkButton.PAPER, 20, true, 400, 44, new Runnable() {
            @Override public void run() { setOverlay(2); }
        })).width(400).height(44).padBottom(9).row();
        pauseButtons.add(new InkButton("玩 法 介 绍", InkButton.CELADON, 20, true, 400, 44, new Runnable() {
            @Override public void run() { setOverlay(7); }
        })).width(400).height(44).padBottom(9).row();
        pauseButtons.add(new InkButton(multiplayer ? "断开连接 · 返回标题" : "保存并返回标题", InkButton.INK, 20, true, 400, 44, new Runnable() {
            @Override public void run() { leaveGame(); }
        })).width(400).height(44);
    }

    private void openChat(String prefix) {
        if (overlay != 0 || chatOpen) return;
        chatOpen = true;
        chatField.setText(prefix == null ? "" : prefix);
        chatField.setCursorPosition(chatField.getText().length());
        updateCursorAndControls();
        stage.setKeyboardFocus(chatField);
        chatField.setFocusTraversal(true);
        try { if (Gdx.input.isPeripheralAvailable(Input.Peripheral.OnscreenKeyboard)) Gdx.input.setOnscreenKeyboardVisible(true); } catch (Throwable ignored) {}
    }

    private void closeChat() {
        if (!chatOpen) return;
        chatOpen = false;
        chatField.setText("");
        stage.setKeyboardFocus(null);
        try { if (Gdx.input.isPeripheralAvailable(Input.Peripheral.OnscreenKeyboard)) Gdx.input.setOnscreenKeyboardVisible(false); } catch (Throwable ignored) {}
        updateCursorAndControls();
    }

    private void closeChatSilently() {
        if (!chatOpen) return;
        chatOpen = false;
        if (chatField != null) chatField.setText("");
        try { if (Gdx.input.isPeripheralAvailable(Input.Peripheral.OnscreenKeyboard)) Gdx.input.setOnscreenKeyboardVisible(false); } catch (Throwable ignored) {}
    }

    private void submitChat() {
        if (!chatOpen) return;
        String text = chatField.getText() == null ? "" : chatField.getText().trim();
        closeChat();
        if (text.isEmpty()) return;
        if (text.startsWith("/")) { handleCommand(text); updateCursorAndControls(); return; }
        if (multiplayer) {
            if (net.connected) { net.sendChat(text); addChat(myName(), text, false); }
            else toast("尚未连接到服务器，消息未发送");
        } else {
            addChat(myName(), text, false);
        }
        chatVisibleTimer = 6.5f;
        updateCursorAndControls();
    }

    private String myName() {
        if (Session.username != null && !Session.username.isEmpty()) return Session.username;
        if (net != null && net.username != null && !net.username.isEmpty()) return net.username;
        return "旅人";
    }

    private boolean isCheatOwner() { return !multiplayer || (net != null && net.isOwner); }

    private boolean isCheatCommand(String c) {
        return "/gamemode".equals(c) || "/gm".equals(c) || "/time".equals(c) || "/weather".equals(c) || "/season".equals(c)
                || "/day".equals(c) || "/mob".equals(c) || "/summon".equals(c) || "/city".equals(c) || "/kit".equals(c)
                || "/kit17".equals(c) || "/heal".equals(c) || "/fly".equals(c) || "/give".equals(c) || "/tp".equals(c)
                || "/god".equals(c) || "/kill".equals(c) || "/speed".equals(c);
    }

    private void handleCommand(String text) {
        String[] p = text.split(" ", 3);
        String cmd = p[0].toLowerCase();
        if ("/gm".equals(cmd)) cmd = "/gamemode";
        if ("/summon".equals(cmd)) cmd = "/mob";
        if ("/cheats".equals(cmd) || "/cheat".equals(cmd)) {
            if (!isCheatOwner()) { addSystem("仅房主可以切换作弊开关（联机房间首位进入者即房主）"); return; }
            if (p.length < 2) { addSystem("作弊开关：" + (cheatsEnabled ? "开" : "关") + " · 用法 /cheats on|off（仅房主可用）"); return; }
            String v = p[1].toLowerCase();
            if ("on".equals(v) || "true".equals(v) || "1".equals(v) || "开".equals(v)) { cheatsEnabled = true; addSystem("作弊已开启 · 可随时 /gamemode creative|survival 切换模式，/give 取物，/tp 传送，/god 无敌"); }
            else if ("off".equals(v) || "false".equals(v) || "0".equals(v) || "关".equals(v)) { cheatsEnabled = false; godMode = false; addSystem("作弊已关闭 · 仅保留 /spawn /help /w /friend 等普通指令"); }
            else addSystem("用法：/cheats on 或 /cheats off");
            return;
        }
        if (isCheatCommand(cmd) && !cheatsEnabled) {
            addSystem("作弊指令已关闭 · " + (isCheatOwner() ? "输入 /cheats on 开启" : "仅房主可输入 /cheats on 开启"));
            return;
        }
        if ("/help".equals(cmd) || "/commands".equals(cmd)) {
            addSystem("【基础】/help 指令集 · /spawn 回出生点 · /cheats on|off 作弊开关(仅房主) · /gm creative|survival 切模式(别名 /gamemode)");
            addSystem("【世界】/time 0~1 或 day|noon|night · /weather clear|rain|thunder|snow|fog|auto · /season spring|summer|autumn|winter · /day <数字>");
            addSystem("【作弊】/give <物品key|名称> [数量] · /tp <x> <y> <z> · /god 无敌 · /fly 飞行 · /heal 回满 · /mob <生物> [距离]（含 carp/crucian/koi 三种鱼） · /city 去古城 · /kit /kit17");
            addSystem("【社交】/w 名字 消息 私信 · /r 消息 回复私信 · /friend 名字 加好友 · 联机时作弊开关仅房主可用，可随时切换游戏模式");
            addSystem("键盘：WASD移动 · Shift潜行 · Ctrl/R疾跑 · 空格跳 · E背包 · 左键挖/攻 · 右键放/用 · T聊天 · F5视角 · L光照 · F1调试 · Esc菜单");
            return;
        }
        if ("/spawn".equals(cmd)) {
            int[] sp = world.generator.findSpawn();
            player.teleport(sp[0] + 0.5f, sp[1] + 1.2f, sp[2] + 0.5f, player.yaw, 0f);
            toast("已回到落笔之处");
            return;
        }
        if ("/fly".equals(cmd)) { toggleFly(); return; }
        if ("/time".equals(cmd)) {
            if (multiplayer) { addSystem("联机世界的时辰由服务器统一掌控"); return; }
            if (p.length >= 2) {
                String tv = p[1].toLowerCase();
                if ("day".equals(tv) || "noon".equals(tv)) { world.timeOfDay = 0.5f; toast("时辰已调至正午"); return; }
                if ("morning".equals(tv)) { world.timeOfDay = 0.25f; toast("时辰已调至清晨"); return; }
                if ("sunset".equals(tv) || "dusk".equals(tv)) { world.timeOfDay = 0.75f; toast("时辰已调至黄昏"); return; }
                if ("night".equals(tv) || "midnight".equals(tv)) { world.timeOfDay = 0.0f; toast("时辰已调至子夜"); return; }
                try { float v = Float.parseFloat(p[1]); world.timeOfDay = MathUtils.clamp(v, 0f, 1f); toast("时辰已调至 " + clockText()); return; } catch (Exception ignored) {}
            }
            addSystem("用法：/time 0.25（0=子夜 · 0.25=清晨 · 0.5=正午 · 0.75=黄昏）");
            return;
        }
        if ("/weather".equals(cmd)) {
            if (p.length < 2) { addSystem("用法：/weather clear|cloudy|overcast|rain|thunder|snow|fog|auto（晴/多云/阴/小雨/雷阵雨/落雪/大雾）"); return; }
            int w = inkrealm.world.WorldCalendar.parseWeather(p[1]);
            if (w == -1) { addSystem("未知天气 · clear / cloudy / overcast / rain / thunder / snow / fog / auto"); return; }
            weatherOverride = (w == -2) ? -1 : w;
            inkrealm.world.WorldCalendar.sample(world.dayCount, world.timeOfDay, world.worldType, weatherOverride, sky);
            addSystem(w == -2 ? "天气恢复自然轮转 · 今日 " + sky.weatherName : "天气已改为：" + sky.weatherName + (multiplayer ? "（本地视野，服务器时间同步）" : "（本卷宗内有效）"));
            return;
        }
        if ("/season".equals(cmd)) {
            if (p.length < 2) { addSystem("用法：/season spring|summer|autumn|winter（春/夏/秋/冬）"); return; }
            int sn = inkrealm.world.WorldCalendar.parseSeason(p[1]);
            if (sn < 0) { addSystem("未知季节 · spring / summer / autumn / winter"); return; }
            if (multiplayer) { addSystem("联机世界的季节随服务器统一时间推进"); return; }
            world.dayCount = inkrealm.world.WorldCalendar.dayCountForSeason(world.dayCount, sn);
            inkrealm.world.WorldCalendar.sample(world.dayCount, world.timeOfDay, world.worldType, weatherOverride, sky);
            addSystem("时节流转至 " + sky.seasonName + "季 · " + sky.month + "月" + sky.dayOfMonth + "日 · " + sky.weatherName + " " + sky.temperature + "°C");
            return;
        }
        if ("/day".equals(cmd)) {
            if (multiplayer) { addSystem("联机世界的日期由服务器统一掌控"); return; }
            if (p.length >= 2) {
                try {
                    world.dayCount = Math.max(0, Integer.parseInt(p[1]));
                    inkrealm.world.WorldCalendar.sample(world.dayCount, world.timeOfDay, world.worldType, weatherOverride, sky);
                    addSystem("日期已跳至 第" + sky.year + "年 " + sky.month + "月" + sky.dayOfMonth + "日 · " + sky.seasonName + "季 · " + sky.weatherName);
                    return;
                } catch (Exception ignored) {}
            }
            addSystem("用法：/day 30（第 0 天为 3月1日春始，每 365 天一年）");
            return;
        }
        if ("/gamemode".equals(cmd)) {
            String arg = p.length >= 2 ? p[1].toLowerCase() : "";
            boolean toCreative = "creative".equals(arg) || "c".equals(arg) || "1".equals(arg) || "创造".equals(arg);
            boolean toSurvival = "survival".equals(arg) || "s".equals(arg) || "0".equals(arg) || "生存".equals(arg);
            if (toCreative || toSurvival) {
                creative = toCreative;
                meta.mode = creative ? "creative" : "survival";
                st.creative = creative;
                if (!creative) {
                    player.flying = false; touch.flying = false;
                    if (!st.gotStarterSilver) { st.gotStarterSilver = true; Crafting.give(hotbar, counts, durability, Blocks.SILVER, 30); addSystem("行囊中备有 30 两纹银，可去古城集市交易或招募工人"); }
                }
                touch.creative = creative;
                addSystem("游戏模式已切换为：" + (creative ? "创造" : "生存"));
            } else addSystem("用法：/gamemode creative 或 /gamemode survival");
            return;
        }
        if ("/mob".equals(cmd)) {
            String kind = p.length >= 2 ? p[1].toLowerCase() : "deer";
            int type;
            if (kind.equals("boar")) type = Mob.BOAR;
            else if (kind.equals("wolf")) type = Mob.WOLF;
            else if (kind.equals("deer")) type = Mob.DEER;
            else if (kind.equals("horse")) type = Mob.HORSE;
            else if (kind.equals("sheep")) type = Mob.SHEEP;
            else if (kind.equals("pig")) type = Mob.PIG;
            else if (kind.equals("cow")) type = Mob.COW;
            else if (kind.equals("dog")) type = Mob.DOG;
            else if (kind.equals("chicken")) type = Mob.CHICKEN;
            else if (kind.equals("duck")) type = Mob.DUCK;
            else if (kind.equals("swallow")) type = Mob.SWALLOW;
            else if (kind.equals("goose")) type = Mob.GOOSE;
            else if (kind.equals("villager")) type = Mob.VILLAGER;
            else if (kind.equals("merchant")) type = Mob.MERCHANT;
            else if (kind.equals("worker")) type = Mob.WORKER;
            else if (kind.equals("carp") || kind.equals("鲤鱼")) type = Mob.CARP;
            else if (kind.equals("crucian") || kind.equals("鲫鱼")) type = Mob.CRUCIAN;
            else if (kind.equals("koi") || kind.equals("锦鲤")) type = Mob.KOI;
            else if (kind.startsWith("b")) type = Mob.BOAR;
            else if (kind.startsWith("w")) type = Mob.WOLF;
            else type = Mob.DEER;
            float dist = 3.5f;
            if (p.length >= 3) { try { dist = MathUtils.clamp(Float.parseFloat(p[2]), 1.5f, 24f); } catch (Exception ignored) {} }
            float dx = (float) -Math.sin(player.yaw * MathUtils.degreesToRadians);
            float dz = (float) -Math.cos(player.yaw * MathUtils.degreesToRadians);
            float mx = player.pos.x + dx * dist, mz = player.pos.z + dz * dist;
            int bx = (int) Math.floor(mx), bz = (int) Math.floor(mz);
            int gy = (int) Math.floor(player.pos.y + 1.5f), ground = -1;
            for (int yy = gy; yy >= gy - 8; yy--) { if (Blocks.isSolid(world.getBlock(bx, yy, bz))) { ground = yy; break; } }
            if (ground < 0) ground = (int) Math.floor(player.pos.y);
            float spawnY = ground + 1f;
            if (type == Mob.CARP || type == Mob.CRUCIAN || type == Mob.KOI) {
                int y0 = (int) Math.floor(player.pos.y + 8f);
                for (int yy = y0; yy >= (int) Math.floor(player.pos.y - 8f); yy--) {
                    if (world.getBlock(bx, yy, bz) == Blocks.WATER && world.getBlock(bx, yy - 1, bz) == Blocks.WATER) { spawnY = yy - 0.80f; break; }
                }
            }
            Mob m = new Mob(type, bx + 0.5f, spawnY, bz + 0.5f);
            m.id = nextMobId++;
            m.tx = m.x; m.tz = m.z; m.wanderTimer = 6f;
            mobs.add(m);
            addSystem("已唤来「" + m.name() + "」");
            return;
        }
        if ("/city".equals(cmd)) {
            int[] ct = world.generator.cityNear(player.pos.x, player.pos.z, 300f);
            if (ct == null) { addSystem("方寸之内未寻到古城 · 可向远方探索（古城随机分布，间距不一，约 120 至 260 格）"); return; }
            int tx = ct[0] + 7, tz = ct[1] + 1;
            player.teleport(tx + 0.5f, ct[2] + 2.2f, tz + 0.5f, player.yaw, -4f);
            player.vel.set(0f, 0f, 0f);
            addSystem("已抵达最近的古城中心（" + ct[0] + ", " + ct[1] + "）· 周围可寻村民、行商与工人");
            return;
        }
        if ("/kit".equals(cmd)) {
            int[] ids = {Blocks.DIAMOND_SWORD, Blocks.BATTERY, Blocks.SOLAR_PANEL, Blocks.HAND_CRANK, Blocks.COPPER_WIRE,
                    Blocks.SIGNAL_LAMP, Blocks.THRESHOLD, Blocks.SIGN_LARGE, Blocks.CAMPFIRE};
            for (int i = 0; i < 9; i++) { hotbar[i] = ids[i]; counts[i] = creative ? 0 : 64; durability[i] = Crafting.isWeapon(ids[i]) ? Crafting.maxDurability(ids[i]) : 0; }
            selected = 0;
            toast("已备好 1.6.0 演示套装（钻石剑/电源/电路/告示牌/篝火）");
            return;
        }
        if ("/kit17".equals(cmd)) {
            int[] ids = {Blocks.DIAMOND_PICK, Blocks.FURNACE, Blocks.WHEAT_SEED, Blocks.RICE_SEED, Blocks.CORN_SEED,
                    Blocks.POTATO, Blocks.SADDLE, Blocks.ELECTRIC_MOTOR, Blocks.DIAMOND_CHEST};
            for (int i = 0; i < 9; i++) { hotbar[i] = ids[i]; counts[i] = creative ? 0 : 16; durability[i] = Crafting.isWeapon(ids[i]) ? Crafting.maxDurability(ids[i]) : 0; }
            selected = 0;
            toast("已备好 1.7.0 演示套装（钻石镐/熔炉/种子/马铃薯/马鞍/电动马达/钻石胸甲）");
            return;
        }
        if ("/heal".equals(cmd)) {
            playerHp = 100f; hunger = 20f; stamina = 100f; breath = 100f; drownTick = 0f;
            bodyWarmth = 50f; tempState = 0;
            toast("生命已回满 100 / 100 · 饱食与体力已回满 · 体温已复常");
            return;
        }
        if ("/god".equals(cmd)) { godMode = !godMode; addSystem("无敌模式：" + (godMode ? "开启（免疫一切伤害）" : "关闭")); return; }
        if ("/give".equals(cmd)) {
            if (p.length < 2) { addSystem("用法：/give <物品key 或中文名> [数量]，例如 /give diamond 16 或 /give 钻石镐 1"); return; }
            String key = p[1].trim();
            int id = Blocks.id(key);
            if (id <= 0 || Blocks.def(id) == null) {
                for (int i = 0; i < Blocks.all().size; i++) {
                    BlockDef d = Blocks.all().get(i);
                    if (d != null && (d.name.equals(key) || d.name.contains(key))) { id = d.id; break; }
                }
            }
            if (id <= 0 || Blocks.def(id) == null) { addSystem("未找到物品「" + key + "」· 可用 key 例如 diamond / iron_pick / torch / oak_planks 或中文名"); return; }
            int n = 16;
            if (p.length >= 3) { try { n = MathUtils.clamp(Integer.parseInt(p[2]), 1, 999); } catch (Exception ignored) {} }
            int left = Crafting.give(hotbar, counts, durability, id, n);
            addSystem("已给予「" + defName(id) + "」×" + (n - left) + (left > 0 ? "（快捷栏已满，余 " + left + " 未放入）" : ""));
            return;
        }
        if ("/tp".equals(cmd)) {
            if (p.length < 3) { addSystem("用法：/tp <x> <y> <z>（当前坐标 " + String.format(java.util.Locale.US, "%.1f %.1f %.1f", player.pos.x, player.pos.y, player.pos.z) + "）"); return; }
            String[] xyz = p[1].trim().split("\\s+");
            if (xyz.length < 3) { String[] more = (p[1] + " " + p[2]).trim().split("\\s+"); xyz = more; }
            if (xyz.length >= 3) {
                try {
                    float tx = Float.parseFloat(xyz[0]), ty = Float.parseFloat(xyz[1]), tz = Float.parseFloat(xyz[2]);
                    player.teleport(tx, ty, tz, player.yaw, player.pitch); player.vel.setZero();
                    addSystem(String.format(java.util.Locale.US, "已传送至 %.1f / %.1f / %.1f", tx, ty, tz)); return;
                } catch (Exception ignored) {}
            }
            addSystem("用法：/tp <x> <y> <z>");
            return;
        }
        if ("/speed".equals(cmd)) { addSystem("默认疾跑已强化：按住 Ctrl 或 R，手机推满摇杆即可疾跑（视野会轻微拉伸）"); return; }
        if ("/r".equals(cmd)) {
            if (!multiplayer) { addSystem("单机模式下没有可私信的旅人"); return; }
            if (lastDmFrom == null || lastDmFrom.isEmpty()) { addSystem("还没有可回复的私信对象；用 /w 好友名 消息 发起私信"); return; }
            String msg = text.length() > 2 ? text.substring(2).trim() : "";
            if (msg.isEmpty()) { addSystem("用法：/r 回复内容（回复上一位私信你的旅人 " + lastDmFrom + "）"); return; }
            net.sendDm(lastDmFrom, msg);
            addSystem("你对 " + lastDmFrom + " 私语：" + msg);
            return;
        }
        if ("/w".equals(cmd)) {
            if (!multiplayer) { addSystem("单机模式下没有可私信的旅人"); return; }
            if (p.length < 3) { addSystem("用法：/w 好友名字 消息内容"); return; }
            net.sendDm(p[1], p[2]);
            addSystem("你对 " + p[1] + " 私语：" + p[2]);
            return;
        }
        if ("/friend".equals(cmd)) {
            if (!multiplayer) { addSystem("联机后才能添加好友"); return; }
            if (p.length < 2) { addSystem("用法：/friend 旅人名字"); return; }
            net.friendReq(p[1]);
            addSystem("已向 " + p[1] + " 发送好友请求");
            return;
        }
        addSystem("未知指令 · 输入 /help 查看可用指令");
    }

    private void addChat(String from, String text, boolean fromOther) {
        ChatLine l = new ChatLine();
        l.from = from; l.text = text; l.time = clockText(); l.color = InkUI.PAPER_HI; l.t0 = elapsed; l.system = false;
        chatLines.add(l);
        while (chatLines.size > 60) chatLines.removeIndex(0);
        chatVisibleTimer = 7.5f;
        if (fromOther && Assets.audio != null) Assets.audio.sfx("message", 1f, 0.7f);
    }

    private void addSystem(String text) {
        ChatLine l = new ChatLine();
        l.from = null; l.text = text; l.time = clockText(); l.color = new Color(0.93f, 0.82f, 0.56f, 1f); l.t0 = elapsed; l.system = true;
        chatLines.add(l);
        while (chatLines.size > 60) chatLines.removeIndex(0);
        chatVisibleTimer = 7.5f;
    }

    private void addDm(String from, String text) {
        ChatLine l = new ChatLine();
        l.from = "私信 · " + from; l.text = text; l.time = clockText(); lastDmFrom = from; l.color = new Color(0.98f, 0.66f, 0.52f, 1f); l.t0 = elapsed; l.system = false;
        chatLines.add(l);
        while (chatLines.size > 60) chatLines.removeIndex(0);
        chatVisibleTimer = 7.5f;
        if (Assets.audio != null) Assets.audio.sfx("message", 1f, 0.75f);
    }

    private void toast(String s) { toastText = s == null ? "" : s; toastTimer = 2.4f; }

    // ====================================================================== voice
    private void startVoice() {
        if (multiplayer) {
            if (net == null || !net.connected) { toast("尚未连接到服务器"); return; }
            if (voiceActive) return;
            boolean ok = false;
            try { ok = voice != null && voice.start(); } catch (Throwable ignored) {}
            if (!ok) {
                if (!voiceErrorShown) {
                    voiceErrorShown = true;
                    addSystem("无法开启麦克风：" + (voice == null ? "当前平台未提供录音设备" : voice.status()));
                }
                return;
            }
            voiceActive = true;
            if (voice != null) voice.setVolume(game.settings.voiceVolume);
            if (Assets.audio != null) Assets.audio.sfx("voice_on", 1f, 0.7f);
        } else {
            if (!voiceErrorShown) { voiceErrorShown = true; addSystem("语音传音仅在联机房间中可用（按住 V 说话，经服务器实时转发）"); }
        }
    }

    private void stopVoice() {
        if (!voiceActive) return;
        voiceActive = false;
        try { if (voice != null) voice.stop(); } catch (Throwable ignored) {}
        if (Assets.audio != null) Assets.audio.sfx("voice_off", 1f, 0.6f);
    }

    // ====================================================================== gameplay loop
    @Override protected void onShown() {
        Gdx.input.setInputProcessor(inputMux);
        Gdx.input.setCursorCatched(!mobile);
        if (Assets.audio != null) Assets.audio.playMusic("bgm_ink");
        PlatformHost.get().setKeepScreenOn(true);
        setOverlay(0);
    }

    @Override public void resize(int width, int height) {
        viewport.update(width, height, true);
        onResize(width, height);
    }

    @Override protected void onResize(int width, int height) {
        if (cam != null) {
            cam.viewportWidth = viewport.getWorldWidth();
            cam.viewportHeight = viewport.getWorldHeight();
            cam.update();
        }
    }

    @Override public void pause() {
        super.pause();
        if (!multiplayer && !leftToMenu) saveNowSilent();
        stopVoice();
    }

    @Override public void hide() {
        stopVoice();
        try { Gdx.input.setCursorCatched(false); } catch (Throwable ignored) {}
        PlatformHost.get().setKeepScreenOn(false);
        super.hide();
    }

    private void saveNowSilent() {
        try {
            st.x = player.pos.x; st.y = player.pos.y; st.z = player.pos.z;
            st.yaw = player.yaw; st.pitch = player.pitch; st.hasPosition = true;
            st.selected = selected; st.hotbar = hotbar; st.counts = counts; st.durability = durability;
            st.creative = creative; st.flying = player.flying;
            st.hp = playerHp; st.armor = armor;
            st.hunger = hunger; st.stamina = stamina;
            meta.timeOfDay = world.timeOfDay;
            meta.dayCount = world.dayCount;
            meta.rtMode = game.settings.rtMode;
            meta.mode = creative ? "creative" : "survival";
            SaveManager.save(world, meta, st);
        } catch (Throwable t) { System.err.println("[InkRealm] save failed: " + t); }
    }

    private void saveNow() {
        if (multiplayer) { toast("联机世界由服务器实时保存"); return; }
        saveNowSilent();
        toast("已落款保存 · 进度不会丢失");
        if (Assets.audio != null) Assets.audio.sfx("open", 1f, 0.5f);
        saveShowTimer = 1.2f;
    }

    private void leaveGame() {
        if (leftToMenu) return;
        leftToMenu = true;
        stopVoice();
        if (!multiplayer) saveNowSilent();
        if (net != null) { net.listener = null; try { net.disconnect(); } catch (Throwable ignored) {} }
        try { Gdx.input.setCursorCatched(false); } catch (Throwable ignored) {}
        PlatformHost.get().setKeepScreenOn(false);
        leaveToScreen(new MainMenuScreen(game));
    }

    private void processNetwork(float delta) {
        if (!multiplayer) return;
        // incoming chat / dm
        Array<NetClient.ChatEvent> cs = net.drainChats();
        for (int i = 0; i < cs.size; i++) {
            NetClient.ChatEvent e = cs.get(i);
            if (e.from == null || e.from.equals(net.username)) continue;
            if (!e.text.startsWith("[私信]")) addChat(e.from, e.text, true);
        }
        Array<NetClient.DmEvent> ds = net.drainDms();
        for (int i = 0; i < ds.size; i++) {
            NetClient.DmEvent e = ds.get(i);
            if (e.from != null && !e.from.equals(net.username)) addDm(e.from, e.text);
        }
        Array<String> js = net.drainJoined();
        for (int i = 0; i < js.size; i++) {
            String n = js.get(i);
            if (n != null && !n.isEmpty() && !n.equals(net.username)) addSystem("旅人「" + n + "」踏入了这幅山河");
        }
        Array<String> ls = net.drainLeft();
        for (int i = 0; i < ls.size; i++) {
            String n = ls.get(i);
            if (n == null) continue;
            RemotePlayer rp = remotes.remove(n);
            if (rp != null) renderRemotes.removeValue(rp, true);
            if (!n.equals(net.username)) addSystem("旅人「" + n + "」暂别山河");
        }
        Array<NetClient.BlockEvent> bes = net.drainBlocks();
        for (int i = 0; i < bes.size; i++) {
            NetClient.BlockEvent e = bes.get(i);
            world.applyEdit(e.x, e.y, e.z, e.id);
        }
        Array<NetClient.MoveEvent> ms = net.drainMoves();
        for (int i = 0; i < ms.size; i++) {
            NetClient.MoveEvent e = ms.get(i);
            if (e.name == null || e.name.equals(net.username)) continue;
            RemotePlayer rp = ensureRemote(e.name, true);
            rp.setTarget(e.x, e.y, e.z, e.yaw, e.pitch, e.moving, !rp.initialized);
        }
        Array<String> reqs = net.drainFriendRequests();
        for (int i = 0; i < reqs.size; i++) {
            String n = reqs.get(i);
            addSystem("收到来自「" + n + "」的好友请求 · 按 O 打开社交面板接受");
            if (overlay == 3) socialPanel.refresh();
        }
        Array<String> fev = net.drainFriendEvents();
        for (int i = 0; i < fev.size; i++) addSystem(fev.get(i));
        if (net.socialVersion != lastSocialVersion) {
            lastSocialVersion = net.socialVersion;
            if (overlay == 3) socialPanel.refresh();
        }
        // voice frames: send & receive
        if (voice != null) {
            if (voiceActive) {
                for (int n = 0; n < 3; n++) {
                    byte[] frame = voice.pollFrame();
                    if (frame == null) break;
                    if (net.connected && frame.length > 0) net.sendVoice(inkrealm.core.B64.encode(frame));
                }
            }
            Array<NetClient.VoiceEvent> vs = net.drainVoices();
            for (int i = 0; i < vs.size; i++) {
                NetClient.VoiceEvent e = vs.get(i);
                if (e.from == null || e.from.equals(net.username)) continue;
                try {
                    byte[] pcm = inkrealm.core.B64.decode(e.data);
                    if (voiceActive) voice.enqueuePlayback(pcm);
                    else voice.enqueuePlayback(pcm);
                    lastVoiceFrom = e.from; lastVoiceTime = elapsed;
                } catch (Throwable ignored) {}
            }
        }
        // remote interpolation
        for (int i = 0; i < renderRemotes.size; i++) renderRemotes.get(i).update(delta);
        // shared time
        world.timeOfDay += (net.timeOfDay - world.timeOfDay) * Math.min(1f, delta * 1.5f);
        if (world.timeOfDay < 0f) world.timeOfDay += 1f;
        // outgoing movement & heartbeat
        moveSendTimer += delta;
        if (moveSendTimer >= 0.075f) {
            moveSendTimer = 0f;
            float hs = (float) Math.hypot(player.vel.x, player.vel.z);
            net.sendMove(player.pos.x, player.pos.y, player.pos.z, player.yaw, player.pitch, hs > 0.4f || !player.onGround);
        }
        pingTimer += delta;
        if (pingTimer > 8f) { pingTimer = 0f; net.ping(); }
    }

    private void processPlaying(float delta) {
        // ---------- look input
        if (!mobile) {
            if (lookGrace > 0f) {
                lookGrace -= delta;
                Gdx.input.getDeltaX(); Gdx.input.getDeltaY();
            } else {
                int dx = Gdx.input.getDeltaX(), dy = Gdx.input.getDeltaY();
                if (dx != 0 || dy != 0) addLook(dx, dy, false);
            }
        }
        // ---------- keyboard / touch movement
        float fwd = 0f, strafe = 0f;
        boolean jump = false, descend = false, sprint = false;
        if (!mobile) {
            if (Gdx.input.isKeyPressed(Input.Keys.W)) fwd += 1f;
            if (Gdx.input.isKeyPressed(Input.Keys.S)) fwd -= 1f;
            if (Gdx.input.isKeyPressed(Input.Keys.D)) strafe += 1f;
            if (Gdx.input.isKeyPressed(Input.Keys.A)) strafe -= 1f;
            jump = Gdx.input.isKeyPressed(Input.Keys.SPACE);
            descend = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
            sprint = sprintLatch || Gdx.input.isKeyPressed(Input.Keys.R) || Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT);
            if (player.flying) player.sneaking = false;
            else player.sneaking = (Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT)) && !sprint;
            if (player.flying) { descend = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT); jump = Gdx.input.isKeyPressed(Input.Keys.SPACE); }
        } else {
            float my = touch.moveY, mx = touch.moveX;
            fwd = my; strafe = mx;
            jump = touch.jumpHeld; descend = touch.descendHeld;
            player.sneaking = false;
            sprint = Math.hypot(mx, my) > 0.92f;
            // 1.9.1: 安卓自动跳跃 —— 前进方向被 1 格方块挡住时自动起跳（类似基岩版）
            if (!player.flying && player.riding == null && player.onGround && Math.hypot(fwd, strafe) > 0.2f) {
                float yr = player.yaw * MathUtils.degreesToRadians;
                float fx = -MathUtils.sin(yr), fz = -MathUtils.cos(yr);
                float rx = MathUtils.cos(yr), rz = -MathUtils.sin(yr);
                float dxx = fwd * fx + strafe * rx, dzz = fwd * fz + strafe * rz;
                float dl = (float) Math.hypot(dxx, dzz);
                if (dl > 0.01f) {
                    int ax = (int) Math.floor(player.pos.x + dxx / dl * 0.72f);
                    int az = (int) Math.floor(player.pos.z + dzz / dl * 0.72f);
                    int fy = (int) Math.floor(player.pos.y + 0.12f);
                    if (Blocks.isSolid(world.getBlock(ax, fy, az)) && !Blocks.isSolid(world.getBlock(ax, fy + 1, az)) && !Blocks.isSolid(world.getBlock(ax, fy + 2, az))) jump = true;
                }
            }
        }
        if (player.flying) { /* jump = ascend, descend = down */ }
        else if (player.inWater) descend = false;
        // 1.10.13: 体力耗尽无法疾跑；起跳/疾跑消耗体力（两端一致）
        if (!creative && stamina <= 0.5f) sprint = false;
        boolean wasOnGround = player.onGround;
        float preLandVelY = player.vel.y;
        boolean wasJumpPrev = prevJumpDown;
        if (player.riding != null) updateRiding(delta, fwd, jump, descend, sprint);
        else player.update(world, delta, fwd, strafe, jump, descend, sprint);
        // 1.10.13: MC 风格坠落伤害 —— 无论安卓/电脑，超过约 3 格下落统一扣血
        if (!creative && !player.flying && player.riding == null && !wasOnGround && player.onGround
                && !player.inWater && preLandVelY < -12.5f) {
            float fallDmg = (-preLandVelY - 12.5f) * 1.1f;
            if (fallDmg >= 0.5f) {
                damagePlayer(fallDmg);
                toast("坠落受伤 · 下落 " + String.format(java.util.Locale.US, "%.1f", fallDmg) + " 点生命");
            }
        }
        if (!creative) {
            if (sprint && player.onGround && !player.flying && Math.hypot(fwd, strafe) > 0.2f) spendStamina(delta * 5.5f);
            if (jump && !wasJumpPrev && player.onGround) spendStamina(1.0f);
        }
        prevJumpDown = jump;

        // ---------- 1.10.14 位面状态 / 羽翼体力 / 熔岩灼烧 / 传送门触发
        touch.hasWings = hasWings();
        int dimNow = currentDimension();
        if (dimNow != realmSettled) {
            onRealmChanged(dimNow);
        } else if (realmBossPending) {
            realmBossPending = false;
            if (dimNow != RealmGen.DIM_OVERWORLD) ensureRealmMobs();
        }
        if (player.flying && !creative) {
            spendStamina(delta * 2.2f);
            if (stamina <= 0.5f) {
                player.flying = false;
                touch.flying = false;
                player.vel.y = Math.min(player.vel.y, 0f);
                toast("体力耗尽 · 青鸾羽翼难以支撑，落回地面");
            }
        }
        if (lavaMsgCD > 0f) lavaMsgCD -= delta;
        if (!creative && (player.inLava || world.getBlock((int) Math.floor(player.pos.x), (int) Math.floor(player.pos.y + 0.2f), (int) Math.floor(player.pos.z)) == Blocks.LAVA)) {
            lavaTick += delta;
            if (lavaTick >= 0.8f) {
                lavaTick = 0f;
                damagePlayer(4f);
                if (lavaMsgCD <= 0f) { lavaMsgCD = 2.6f; toast("熔岩灼身 · 速离熔岩，否则持续被灼烧"); }
            }
        } else lavaTick = 0f;
        checkPortalTeleport(delta);

        // splash when entering water
        underwaterCooldown -= delta;
        if (player.inWater && underwaterCooldown <= 0f) {
            underwaterCooldown = 3.0f;
            if (Assets.audio != null) Assets.audio.sfx("splash", 0.9f, 0.5f);
        }
        // footsteps & bob
        float hs = (float) Math.hypot(player.vel.x, player.vel.z);
        boolean stepping = player.onGround && hs > 0.8f;
        if (stepping) {
            walkDist += hs * delta;
            bobPhase += hs * delta * 1.9f;
            if (walkDist > 2.3f) {
                walkDist = 0f;
                if (Assets.audio != null) Assets.audio.sfx("step", 0.85f + (float) Math.random() * 0.3f, 0.32f);
            }
        }
        float targetMove = stepping ? Math.min(1f, hs / 4.5f) : 0f;
        movingAmt += (targetMove - movingAmt) * Math.min(1f, delta * 8f);

        // ambient petals / atmosphere
        if (game.settings.particles && game.settings.particleDensity > 0 && Math.random() < delta * 2.2f * (game.settings.particleDensity == 1 ? 0.5f : (game.settings.particleDensity == 2 ? 1f : 1.7f))) {
            float px = player.pos.x + (float) (Math.random() - 0.5f) * 16f;
            float pz = player.pos.z + (float) (Math.random() - 0.5f) * 16f;
            float py = player.pos.y + 4f + (float) Math.random() * 5f;
            if (world.getBlock((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz)) == Blocks.AIR) {
                boolean red = "bamboo".equals(world.worldType) || Math.random() < 0.25f;
                Assets.renderer.particles().spawnPetal(px, py, pz, red);
            }
        }

        // ---------- raycast and block interaction
        tmpEye.set(player.pos.x, player.pos.y + (player.sneaking ? 1.42f : Player.EYE), player.pos.z);
        player.lookDir(tmpDir);
        float reach = creative ? 6.2f : 5.4f;
        hit = world.raycast(tmpEye, tmpDir, reach, aimHit);
        // 1.9.4: 安卓触屏 —— 手指点/按在哪里，就只以该落点的射线选方块；落点没有方块时绝不再回退到准星。
        touchAimActive = mobile && (touch.breaking || touch.aimTap || touch.placing);
        if (touchAimActive) {
            hit = rayFromStage(touch.aimX, touch.aimY, reach);
        }
        // 1.10.13: 消费轻点（放下方块 / 轻点生物攻击），与电脑左键共用同一套伤害、攻速、横扫与耐久逻辑。
        boolean tapNow = mobile && touch.consumeTapPlace();
        if (tapNow) touchAimActive = true;
        breakCD -= delta; placeCD -= delta; playerAttackCD -= delta;
        if (hurtFlash > 0f) hurtFlash -= delta;
        handSwing = Math.max(0f, handSwing - delta * 4.4f);
        boolean bowHeld = hotbar[selected] == Blocks.BOW;
        if (bowHeld && !mobile && rightDown) {
            bowCharge = Math.min(1f, bowCharge + delta / 0.75f);
            handSwing = Math.max(handSwing, 0.25f);
        }
        boolean bowRelease = bowHeld && !mobile && prevRightDown && !rightDown && bowCharge > 0.08f;
        if (bowRelease) { shootBow(MathUtils.clamp(bowCharge, 0.35f, 1f)); bowCharge = 0f; }
        if (bowHeld && !rightDown && mobile && !touch.placing) bowCharge = 0f;

        boolean wantBreak = leftDown || (mobile && touch.breaking);
        boolean wantPlace = rightDown || (mobile && (touch.placing || tapNow));
        if (tapNow) {
            // 安卓：轻点落在生物身上 -> 近战/射箭（和电脑一致）；落在方块/空地 -> 放置方块。
            if (mobUnderTouchRay(bowHeld ? 48f : 4.9f) != null) {
                if (bowHeld) { if (breakCD <= 0f) { shootBow(1f); breakCD = 0.52f; } }
                else tryAttackMob();
                wantPlace = false;
            } else {
                wantPlace = true;
            }
        }
        if (wantBreak) {
            ItemDef wh = Blocks.item(hotbar[selected]);
            boolean sword = wh != null && wh.type == ItemDef.TOOL_SWORD;
            if (bowHeld) {
                resetMining();
                if (breakCD <= 0f) { if (requireStamina(4f)) shootBow(1f); breakCD = 0.52f; bowCharge = 0f; }
            } else if (!tryAttackMob()) {
                if (sword) {
                    if (playerAttackCD <= 0f && requireStamina(3f)) {
                        doWeaponSlash(wh, MathUtils.clamp(wh.damage / 7f, 0.45f, 1.35f));
                        playerAttackCD = 0.34f;
                    }
                    breakCD = 0.38f;
                    resetMining();
                } else if (breakCD <= 0f) {
                    if (creative || stamina > 0.5f) {
                        updateMining(delta);
                        if (!creative && mineProgress > 0f) spendStamina(delta * 1.3f);
                    } else {
                        resetMining();
                        warnLowStamina();
                    }
                }
            } else resetMining();
        } else resetMining();
        if (wantPlace && placeCD <= 0f && !(bowHeld && !mobile && rightDown) && !bowRelease) { tryPlace(); }
        prevRightDown = rightDown;
        updateArrows(delta);
        updateMobs(delta);
        updateDrops(delta);
        updateCircuit(delta);
        updateTemperature(delta);
        updateVitals(delta);
        updateDrowning(delta);
        updateFarming(delta);
        // ---------- 1.10.14 近水环境音：靠近湖河/入水时淡入，离开后淡出
        waterScanTimer -= delta;
        if (waterScanTimer <= 0f) {
            waterScanTimer = 0.32f;
            int wbx = (int) Math.floor(player.pos.x), wby = (int) Math.floor(player.pos.y + 0.3f), wbz = (int) Math.floor(player.pos.z);
            float best = 0f;
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    for (int dy = -2; dy <= 3; dy++) {
                        if (world.getBlock(wbx + dx, wby + dy, wbz + dz) == Blocks.WATER) {
                            float d = (float) Math.sqrt(dx * dx + dz * dz + dy * dy * 0.8f);
                            float f = 1f - d / 9.6f;
                            if (f > best) best = f;
                        }
                    }
                }
            }
            waterTarget = Math.min(0.62f, Math.max(0f, best) * 0.55f);
            if (player.inWater) waterTarget = Math.max(waterTarget, 0.44f);
        }
        waterAmbient += (waterTarget - waterAmbient) * Math.min(1f, delta * 3.2f);
        if (Assets.audio != null) Assets.audio.setWaterAmbient(waterAmbient);
        if (slashTimer > 0f) slashTimer = Math.max(0f, slashTimer - delta);
        int[] cityNow = world.generator.cityNear(player.pos.x, player.pos.z, 40f);
        if (cityNow != null) {
            long ck = ((long) cityNow[0] << 32) ^ (cityNow[1] & 0xffffffffL);
            if (ck != lastCityKey) {
                lastCityKey = ck;
                toast("已入古城 · 右键村民/行商可交易；右键工人可花 25 两招募");
                addSystem("古城内：行商收购矿石、出售补给；码头集市可花 25 两银招募工人随行采集");
            }
        }
        if (mobile) {
            if (!prevTouchBreak && touch.breaking) breakCD = 0f;
            if (!prevTouchPlace && touch.placing) placeCD = 0f;
            prevTouchBreak = touch.breaking; prevTouchPlace = touch.placing;
        }
        // timers
        if (blockNameToast > 0) blockNameToast -= delta;
        if (toastTimer > 0) toastTimer -= delta;
        if (saveShowTimer > 0) saveShowTimer -= delta;
        if (chatVisibleTimer > 0) chatVisibleTimer -= delta;
        if (!multiplayer) {
            playSession += delta;
            world.timeOfDay += delta * world.timeRate * 0.85f;
            if (world.timeOfDay >= 1f) { world.timeOfDay -= 1f; world.dayCount++; }
            autoSaveTimer += delta;
            if (autoSaveTimer >= 45f) {
                autoSaveTimer = 0f;
                if (game.settings.autoSave) { saveNowSilent(); saveShowTimer = 1.2f; }
            }
        }
    }

    private int playSecondAcc = 0;
    private float playSecondTimer = 0f;

    private boolean isOre(int id) {
        return id == Blocks.COAL_ORE || id == Blocks.IRON_ORE || id == Blocks.COPPER_ORE || id == Blocks.GOLD_ORE || id == Blocks.INK_CRYSTAL_ORE
                || id == Blocks.DIAMOND_ORE || id == Blocks.CARBON_ORE || id == Blocks.SILVER_ORE || id == Blocks.EMERALD_ORE || id == Blocks.TUNGSTEN_ORE;
    }

    private int oreDrop(int oreId) {
        if (oreId == Blocks.COAL_ORE) return Blocks.COAL;
        // 1.7.0 smelting chain: metal ores now drop ore blocks which must be smelted in a furnace into ingots
        if (oreId == Blocks.IRON_ORE) return Blocks.IRON_ORE;
        if (oreId == Blocks.COPPER_ORE) return Blocks.COPPER_ORE;
        if (oreId == Blocks.GOLD_ORE) return Blocks.GOLD_ORE;
        if (oreId == Blocks.DIAMOND_ORE) return Blocks.DIAMOND;
        if (oreId == Blocks.CARBON_ORE) return Blocks.CARBON;
        if (oreId == Blocks.SILVER_ORE) return Blocks.SILVER_ORE;
        if (oreId == Blocks.EMERALD_ORE) return Blocks.EMERALD;
        if (oreId == Blocks.TUNGSTEN_ORE) return Blocks.TUNGSTEN_ORE;
        return Blocks.INK_CRYSTAL;
    }

    /** Tool affinity multiplier: pickaxe for stone/ores, axe for wood, shovel for soil, hoe for plants, sword for foliage. */
    private float toolMultiplier(ItemDef held, int blockId) {
        if (held == null || !held.isTool()) return 1f;
        BlockDef d = Blocks.def(blockId);
        String key = d == null || d.key == null ? "" : d.key;
        switch (held.type) {
            case ItemDef.TOOL_PICK:
                if (isOre(blockId) || blockId == Blocks.STONE || blockId == Blocks.STONE_DARK || blockId == Blocks.STONE_BRICKS || blockId == Blocks.CIRCUIT_BOARD) return held.speed;
                break;
            case ItemDef.TOOL_AXE:
                if (key.contains("log") || key.contains("plank") || key.contains("bamboo") || key.contains("wood") || key.contains("box") || blockId == Blocks.PLANKS || blockId == Blocks.TOOLBOX) return held.speed;
                break;
            case ItemDef.TOOL_SHOVEL:
                if (blockId == Blocks.DIRT || blockId == Blocks.GRASS || blockId == Blocks.SAND || blockId == Blocks.SNOW || blockId == Blocks.MOSS_STONE) return held.speed;
                break;
            case ItemDef.TOOL_HOE:
                if (blockId == Blocks.LEAVES || blockId == Blocks.PEACH_LEAVES || blockId == Blocks.WILLOW_LEAVES || blockId == Blocks.CHERRY_LEAVES
                        || blockId == Blocks.SUNFLOWER || blockId == Blocks.INK_ROSE || blockId == Blocks.ORCHID_POT || isCropBlock(blockId)
                        || key.contains("bamboo") || key.contains("leaf") || key.contains("blossom")) return Math.max(held.speed * 1.6f, 3f);
                break;
            case ItemDef.TOOL_SWORD:
                if (blockId == Blocks.LEAVES || blockId == Blocks.PEACH_LEAVES || blockId == Blocks.WILLOW_LEAVES || blockId == Blocks.CHERRY_LEAVES
                        || blockId == Blocks.SUNFLOWER || blockId == Blocks.INK_ROSE) return Math.max(held.speed * 1.5f, 2.5f);
                break;
        }
        return 1f;
    }

    private void breakBlockNow() {
        if (hit == null) return;
        int id = world.getBlock(hit.x, hit.y, hit.z);
        if (id == Blocks.AIR || !Blocks.isBreakable(id)) { breakCD = 0.12f; return; }
        BlockDef def = Blocks.def(id);
        ItemDef held = Blocks.item(hotbar[selected]);
        boolean ore = isOre(id);
        // 1.9.0: 每个方块有最低工具等级；等级不足仍能敲碎，但不会掉落
        int needTier = Blocks.harvestTier(id);
        int needTool = Blocks.harvestTool(id);
        boolean hasTier = needTool == Blocks.HARVEST_ANY || (held != null && held.type == ItemDef.TOOL_PICK && held.tier >= needTier);
        boolean canHarvest = creative || hasTier;
        int bx = hit.x, by = hit.y, bz = hit.z;
        if (!world.setBlock(bx, by, bz, Blocks.AIR, true)) { breakCD = 0.12f; return; }
        long brokenKey = World.posKey(bx, by, bz);
        world.signs.remove(brokenKey);
        world.blockFacing.remove(brokenKey);
        world.thresholdLevel.remove(brokenKey);
        world.batteryCharge.remove(brokenKey);
        world.crankSpin.remove(brokenKey);
        world.delayState.remove(brokenKey); world.delayTarget.remove(brokenKey); world.delayTimer.remove(brokenKey);
        if (id == Blocks.PISTON) {
            int f = world.facingAt(bx, by, bz);
            int hx = bx + World.FDX[f], hz = bz + World.FDZ[f];
            if (world.getBlock(hx, by, hz) == Blocks.PISTON_HEAD) world.setBlock(hx, by, hz, Blocks.AIR, false);
        }
        if (multiplayer) { if (net.connected) net.sendBlock(bx, by, bz, Blocks.AIR); }
        Assets.renderer.particles().spawnBlockBreak(world, bx, by, bz, id, 14);
        if (Assets.audio != null) Assets.audio.sfx("break", 0.9f + (float) Math.random() * 0.25f, 0.72f);
        handSwing = 1f;
        if (!creative) {
            float dx = bx + 0.5f, dy = by + 0.45f, dz = bz + 0.5f;
            if (isCropBlock(id)) {
                int stage = (id - Blocks.WHEAT_0) % 3;
                int seed = cropSeedFor(id), prod = cropProduceFor(id);
                spawnDrop(seed, 1, dx, dy, dz);
                if (stage == 2) {
                    spawnDrop(prod, 2, dx, dy, dz);
                    toast("收获「" + defName(prod) + "」×2 · 留种「" + defName(seed) + "」×1 · 掉落物已落地");
                } else {
                    toast("收起青苗 · 返还「" + defName(seed) + "」×1（成熟后可得粮食与更多种子）");
                }
            } else if (id == Blocks.FARMLAND || id == Blocks.FARMLAND_MOIST) {
                int aboveId = world.getBlock(bx, by + 1, bz);
                if (isCropBlock(aboveId)) {
                    world.setBlock(bx, by + 1, bz, Blocks.AIR, false);
                    if (multiplayer && net.connected) net.sendBlock(bx, by + 1, bz, Blocks.AIR);
                    spawnDrop(cropSeedFor(aboveId), 1, dx, by + 1.45f, dz);
                }
                spawnDrop(id == Blocks.FARMLAND_MOIST ? Blocks.FARMLAND : id, 1, dx, dy, dz);
            } else if (!canHarvest) {
                toast("工具等级不足 · 「" + defName(id) + "」碎裂却没有掉落（需要 " + Blocks.toolTierName(needTier) + " 或更高级的镐）");
            } else {
                int drop = ore ? oreDrop(id) : id;
                spawnDrop(drop, 1, dx, dy, dz);
                if (ore) toast("采得「" + defName(drop) + "」×1 · 掉落物落地（靠近自动拾取）" + (isSmeltableOre(drop) ? " · 可冶炼成锭" : ""));
            }
        }
        breakCD = 0.10f;
        if (isCircuitBlock(id)) { circuitTimer = 0f; updateCircuit(0f); }
    }

    // ===================== 1.9.4 Minecraft-style hold-to-mine =====================
    private void resetMining() {
        mineProgress = 0f; mineX = Integer.MIN_VALUE; mineSoundCD = 0f;
    }

    private static float miningHardness(int id, BlockDef def) {
        if (def == null) return 0.6f;
        String k = def.key.toLowerCase(java.util.Locale.US);
        if (k.contains("bedrock")) return -1f;
        if (k.contains("obsidian")) return 50f;
        if (k.contains("diamond_ore") || k.contains("emerald_ore") || k.contains("tungsten_ore")) return 4.5f;
        if (k.contains("_ore")) return 3.0f;
        if (k.contains("brick")) return 2.0f;
        if (k.contains("stone") || k.contains("cobble") || k.contains("granite") || k.contains("diorite") || k.contains("andesite")) return 1.5f;
        if (k.contains("log") || k.contains("planks") || k.contains("wood") || k.contains("craft") || k.contains("bookshelf") || k.contains("chest")) return 2.0f;
        if (k.contains("dirt") || k.contains("grass") || k.contains("sand") || k.contains("gravel") || k.contains("clay") || k.contains("farmland")) return 0.55f;
        if (k.contains("leaves") || k.contains("flower") || k.contains("rose") || k.contains("orchid") || k.contains("sapling") || k.contains("wheat") || k.contains("corn") || k.contains("potato") || k.contains("rice") || k.contains("crop")) return 0.15f;
        if (k.contains("glass") || k.contains("ice") || k.contains("lantern") || k.contains("torch") || k.contains("sign") || k.contains("carpet") || k.contains("flower_pot")) return 0.25f;
        if (k.contains("iron_block") || k.contains("gold_block") || k.contains("diamond_block") || k.contains("emerald_block") || k.contains("copper_block") || k.contains("silver_block") || k.contains("tungsten_block") || k.contains("furnace") || k.contains("anvil")) return 4.0f;
        if (k.contains("wool") || k.contains("hay") || k.contains("moss") || k.contains("snow")) return 0.4f;
        if (k.contains("bed") || k.contains("fence") || k.contains("ladder") || k.contains("rail") || k.contains("piston") || k.contains("battery") || k.contains("solar") || k.contains("wheel") || k.contains("crank")) return 1.2f;
        return MathUtils.clamp(def.hardness * 1.8f + 0.25f, 0.2f, 8f);
    }

    /** MC-style break time: hardness × (1.5 if the tool class works, 5 if wrong class) ÷ tool speed. */
    private float breakTimeSeconds(int id, ItemDef held) {
        BlockDef def = Blocks.def(id);
        float hard = miningHardness(id, def);
        if (hard < 0f) return 99999f;
        if (hard <= 0.001f) return 0.06f;
        float mult = toolMultiplier(held, id);
        int needTool = Blocks.harvestTool(id);
        boolean rightClass = mult > 1.05f;
        float factor;
        if (needTool == Blocks.HARVEST_PICK) factor = rightClass ? (canHarvestWith(held, id) ? 1.5f : 5f) : 5f;
        else factor = 1.5f;
        if (held != null && held.type == ItemDef.TOOL_SWORD && rightClass) factor = 1.5f;
        float speed = Math.max(1f, mult);
        return MathUtils.clamp(hard * factor / speed, 0.06f, 45f);
    }

    private static boolean canHarvestWith(ItemDef held, int id) {
        int need = Blocks.harvestTool(id);
        if (need == Blocks.HARVEST_ANY) return true;
        if (held == null) return false;
        if (need == Blocks.HARVEST_PICK) return held.type == ItemDef.TOOL_PICK && held.tier >= Blocks.harvestTier(id);
        return true;
    }

    private void updateMining(float delta) {
        if (hit == null) { resetMining(); return; }
        int id = world.getBlock(hit.x, hit.y, hit.z);
        if (id == Blocks.AIR || !Blocks.isBreakable(id)) { resetMining(); return; }
        if (hit.x != mineX || hit.y != mineY || hit.z != mineZ) {
            mineX = hit.x; mineY = hit.y; mineZ = hit.z; mineProgress = 0f; mineSoundCD = 0f;
        }
        ItemDef held = Blocks.item(hotbar[selected]);
        float need = breakTimeSeconds(id, held);
        if (creative || need <= 0.07f) {
            breakBlockNow(); resetMining(); return;
        }
        mineProgress += delta / need;
        handSwing = Math.max(handSwing, 0.34f + 0.28f * (float) Math.abs(Math.sin(mineProgress * Math.PI * 5f)));
        mineSoundCD -= delta;
        if (mineSoundCD <= 0f) {
            mineSoundCD = 0.21f;
            if (Assets.audio != null) Assets.audio.sfx("mine", 0.92f + (float) Math.random() * 0.22f, 0.42f);
            Assets.renderer.particles().spawnBlockBreak(world, mineX, mineY, mineZ, id, 2);
        }
        if (mineProgress >= 1f) {
            breakBlockNow();
            resetMining();
        }
    }

    private static boolean isCircuitBlock(int id) {
        return id == Blocks.COPPER_WIRE || id == Blocks.CIRCUIT_BOARD || id == Blocks.MICROCHIP || id == Blocks.BLADE_SWITCH
                || id == Blocks.BLADE_SWITCH_ON || id == Blocks.SIGNAL_LAMP || id == Blocks.SIGNAL_LAMP_ON || id == Blocks.PRESSURE_PLATE
                || id == Blocks.BATTERY || id == Blocks.SOLAR_PANEL || id == Blocks.WATER_WHEEL || id == Blocks.HAND_CRANK
                || id == Blocks.PISTON || id == Blocks.EMITTER || id == Blocks.DELAY_BLOCK || id == Blocks.INFRARED || id == Blocks.THRESHOLD
                || id == Blocks.ELECTRIC_MOTOR;
    }

    private static boolean isDirectional(int id) {
        return id == Blocks.PISTON || id == Blocks.EMITTER || id == Blocks.INFRARED || id == Blocks.DELAY_BLOCK || id == Blocks.THRESHOLD
                || id == Blocks.ELECTRIC_MOTOR;
    }

    // ---- 1.7.0 farming helpers
    private static boolean isCropBlock(int id) { return id >= Blocks.WHEAT_0 && id <= Blocks.POTATO_2; }
    private static boolean isSmeltableOre(int id) {
        return id == Blocks.IRON_ORE || id == Blocks.COPPER_ORE || id == Blocks.GOLD_ORE || id == Blocks.SILVER_ORE
                || id == Blocks.TUNGSTEN_ORE || id == Blocks.CARBON_ORE;
    }
    private static int cropSeedFor(int cropId) {
        int k = (cropId - Blocks.WHEAT_0) / 3;
        return k == 0 ? Blocks.WHEAT_SEED : (k == 1 ? Blocks.RICE_SEED : (k == 2 ? Blocks.CORN_SEED : Blocks.POTATO));
    }
    private static int cropProduceFor(int cropId) {
        int k = (cropId - Blocks.WHEAT_0) / 3;
        return k == 0 ? Blocks.WHEAT : (k == 1 ? Blocks.RICE : (k == 2 ? Blocks.CORN : Blocks.POTATO));
    }
    private static int cropStageBase(int itemId) {
        if (itemId == Blocks.WHEAT_SEED) return Blocks.WHEAT_0;
        if (itemId == Blocks.RICE_SEED) return Blocks.RICE_0;
        if (itemId == Blocks.CORN_SEED) return Blocks.CORN_0;
        if (itemId == Blocks.POTATO) return Blocks.POTATO_0;
        return 0;
    }

    private int facingFromYaw() {
        float yr = player.yaw * MathUtils.degreesToRadians;
        float lx = -(float) Math.sin(yr), lz = -(float) Math.cos(yr);
        if (Math.abs(lx) > Math.abs(lz)) return lx > 0 ? 1 : 3;
        return lz > 0 ? 2 : 0;
    }

    private static String facingName(int f) {
        return f == 0 ? "北(-Z)" : (f == 1 ? "东(+X)" : (f == 2 ? "南(+Z)" : "西(-X)"));
    }

    /** Right-click an existing machine / sign / power block. Returns true if handled (no placement). */
    private boolean interactMachineBlock(int x, int y, int z, int id) {
        long pk = World.posKey(x, y, z);
        if (id == Blocks.SIGN_LARGE || id == Blocks.SIGN_SMALL) {
            openSignEditor(x, y, z);
            return true;
        }
        if (id == Blocks.FURNACE) {
            openSmelt();
            handSwing = 1f;
            return true;
        }
        if (id == Blocks.CRAFTING_TABLE) {
            openInventoryAtTable();
            handSwing = 1f;
            return true;
        }
        if (id == Blocks.BATTERY) {
            float ch = world.batteryCharge.getOrDefault(pk, 320f);
            float net = 0f;
            toast(String.format(java.util.Locale.US, "蓄电池 · %.0f / 1000（%d%%）· 输出信号 12 · 可用太阳能/水轮/手摇充电", ch, (int) (ch / 10f)));
            handSwing = 1f;
            return true;
        }
        if (id == Blocks.HAND_CRANK) {
            world.crankSpin.put(pk, Math.max(4f, world.crankSpin.getOrDefault(pk, 0f)) + 6.0f);
            // immediate spark into nearby batteries (solver keeps charging while spinning)
            int charged = 0;
            for (Map.Entry<Long, Float> e : world.batteryCharge.entrySet()) {
                long bk = e.getKey();
                int bx = World.keyX(bk), by = World.keyY(bk), bz = World.keyZ(bk);
                if (Math.abs(bx - x) <= 12 && Math.abs(by - y) <= 6 && Math.abs(bz - z) <= 12) {
                    world.batteryCharge.put(bk, Math.min(1000f, e.getValue() + 12f));
                    charged++;
                }
            }
            if (Assets.audio != null) Assets.audio.sfx("place", 1.3f, 0.35f);
            handSwing = 1f;
            updateCircuit(0f);
            toast(charged > 0 ? "手摇发电机运转 · 已为 " + charged + " 节蓄电池充能" : "手摇发电机运转 · 请用铜导线连接蓄电池");
            return true;
        }
        if (id == Blocks.THRESHOLD) {
            int cur = world.threatLevelAt(x, y, z);
            int nt = cur >= 15 ? 1 : cur + 1;
            world.thresholdLevel.put(pk, nt);
            updateCircuit(0f);
            if (Assets.audio != null) Assets.audio.sfx("click", 1.0f + nt * 0.03f, 0.3f);
            toast("信号强度检测器 · 阈值 ≥ " + nt + " 时向前方输出 15 级电流（输入在背面 " + facingName((world.facingAt(x, y, z) + 2) & 3) + "）");
            return true;
        }
        if (isDirectional(id)) {
            int nf = (world.facingAt(x, y, z) + 1) & 3;
            world.setFacing(x, y, z, nf);
            updateCircuit(0f);
            toast(defName(id) + " 朝向已转为 " + facingName(nf));
            return true;
        }
        if (id == Blocks.SOLAR_PANEL) {
            boolean day = world.timeOfDay > 0.20f && world.timeOfDay < 0.80f;
            toast(day ? "太阳能板 · 白昼发电 3.2/s，连接蓄电池储能" : "太阳能板 · 夜间不发电，待天明自动蓄电");
            return true;
        }
        if (id == Blocks.WATER_WHEEL) {
            boolean water = world.getBlock(x + 1, y, z) == Blocks.WATER || world.getBlock(x - 1, y, z) == Blocks.WATER
                    || world.getBlock(x, y, z + 1) == Blocks.WATER || world.getBlock(x, y, z - 1) == Blocks.WATER || world.getBlock(x, y + 1, z) == Blocks.WATER;
            toast(water ? "水轮发电机 · 水流充沛，发电 5.0/s" : "水轮发电机 · 需紧邻方块水才能转动发电");
            return true;
        }
        if (id == Blocks.CAMPFIRE) {
            toast("篝火 · 周围 4 格内取暖（寒冬可防冻伤）");
            return true;
        }
        if (id == Blocks.ICE_BLOCK) {
            toast("冰块 · 周围 4 格内降温（酷暑可防中暑）");
            return true;
        }
        return false;
    }

    /** Picks a villager / merchant / worker under the crosshair for right-click conversation. */
    private Mob pickTownMob() {
        if (mobs.size == 0) return null;
        tmpEye.set(player.pos.x, player.pos.y + (player.sneaking ? 1.42f : Player.EYE), player.pos.z);
        player.lookDir(tmpDir);
        Mob best = null; float bestAlong = 4.6f;
        for (int i = 0; i < mobs.size; i++) {
            Mob m = mobs.get(i);
            if (!m.alive || !m.isTown()) continue;
            float dx = m.x - tmpEye.x, dy = (m.y + 1.2f) - tmpEye.y, dz = m.z - tmpEye.z;
            float along = dx * tmpDir.x + dy * tmpDir.y + dz * tmpDir.z;
            if (along < 0.3f || along > 4.6f) continue;
            float d2 = dx * dx + dy * dy + dz * dz - along * along;
            if (d2 < 1.1f * 1.1f && along < bestAlong) { bestAlong = along; best = m; }
        }
        return best;
    }

    private void interactTownMob(Mob m) {
        if (m.baby) {
            toast("幼童还在蹒跚学步，长大成人后才会交易与做工");
            return;
        }
        if (m.type == Mob.WORKER && !m.hired) {
            if (Crafting.countOf(hotbar, counts, Blocks.SILVER) >= TradePanel.HIRE_PRICE) {
                Crafting.take(hotbar, counts, Blocks.SILVER, TradePanel.HIRE_PRICE);
                m.hired = true;
                m.workTimer = 8f + (float) Math.random() * 6f;
                toast("已招募工人 · 花费 " + TradePanel.HIRE_PRICE + " 两，他会跟随你并带回采集所得");
                if (Assets.audio != null) Assets.audio.click();
            } else {
                toast("招募工人需 " + TradePanel.HIRE_PRICE + " 两纹银（可用银锭合成，或向行商出售矿石）");
            }
            return;
        }
        if (m.type == Mob.WORKER && m.hired) {
            toast("工人已为你效力 · 继续跟随采集（每约 18 秒带回材料）");
            return;
        }
        openTrade(m);
    }



    // ===================== 1.9.4 弓与箭矢 =====================
    private void shootBow(float power) {
        if (!creative && Crafting.countOf(hotbar, counts, Blocks.ARROW) <= 0) {
            toast("没有箭矢 · 用 2 木棍 + 1 铁锭 + 1 燧石 可合成 4 支箭");
            if (Assets.audio != null) Assets.audio.click();
            placeCD = 0.3f;
            return;
        }
        if (!creative) {
            if (!requireStamina(4f)) { placeCD = 0.25f; return; }
            Crafting.take(hotbar, counts, Blocks.ARROW, 1);
        }
        float dx, dy, dz;
        if (touchAimActive) { dx = tapDirX; dy = tapDirY; dz = tapDirZ; }
        else { player.lookDir(tmpDir); dx = tmpDir.x; dy = tmpDir.y; dz = tmpDir.z; }
        float dl = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dl < 0.01f) { dx = 0f; dy = 0f; dz = -1f; dl = 1f; }
        dx /= dl; dy /= dl; dz /= dl;
        float spread = 0.014f * (1f - power * 0.45f);
        dx += (float) (Math.random() - 0.5) * spread; dy += (float) (Math.random() - 0.5) * spread; dz += (float) (Math.random() - 0.5) * spread;
        dl = (float) Math.sqrt(dx * dx + dy * dy + dz * dz); dx /= dl; dy /= dl; dz /= dl;
        ArrowShot a = new ArrowShot();
        float eyeY = player.pos.y + (player.sneaking ? 1.42f : Player.EYE);
        a.x = player.pos.x + dx * 0.55f; a.y = eyeY - 0.08f + dy * 0.55f; a.z = player.pos.z + dz * 0.55f;
        float sp = 34f + power * 20f;
        a.vx = dx * sp; a.vy = dy * sp + 1.2f; a.vz = dz * sp; a.power = power;
        arrowShots.add(a);
        handSwing = 1f;
        if (Assets.audio != null) Assets.audio.sfx("bow", 0.95f + power * 0.18f, 0.85f);
        placeCD = Math.max(placeCD, 0.34f);
        if (!creative) damageHeldWeapon("弓弦崩断 · 猎弓已损毁");
    }

    // ===================== 1.10.13 武器耐久 / 体力 / 饱食 公共逻辑（安卓与电脑共用） =====================
    private void warnLowStamina() {
        if (lowStaminaMsgCD > 0f) return;
        lowStaminaMsgCD = 1.6f;
        toast("体力耗尽 · 停下歇息片刻（饱食度越高恢复越快）");
    }

    private boolean requireStamina(float amount) {
        if (creative) return true;
        if (stamina < amount) { warnLowStamina(); return false; }
        spendStamina(amount);
        return true;
    }

    private void spendStamina(float amount) {
        if (creative || amount <= 0f) return;
        stamina = Math.max(0f, stamina - amount);
        staminaRegenDelay = 0.9f;
    }

    /** 消耗当前手持武器 1 点耐久；归零则清空槽位（永远不会留下 0 个的残影）。 */
    private boolean damageHeldWeapon(String breakMsg) {
        if (creative) return false;
        if (!Crafting.isWeapon(hotbar[selected])) return false;
        String name = defName(hotbar[selected]);
        boolean broke = Crafting.damageWeapon(hotbar, counts, durability, selected, 1);
        if (broke) {
            toast("「" + name + "」耐久耗尽 · " + breakMsg);
            if (Assets.audio != null) Assets.audio.sfx("break", 0.7f, 0.85f);
            blockNameToast = 2.0f;
        }
        return broke;
    }

    /** 1.10.13: 安卓触屏点按落点射线检测生物（用当前 tapDir，匹配电脑左键攻击手感）。 */
    private Mob mobUnderTouchRay(float maxDist) {
        if (mobs.size == 0 || player.riding != null) return null;
        float dx = tapDirX, dy = tapDirY, dz = tapDirZ;
        float dl = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dl < 0.001f) return null;
        dx /= dl; dy /= dl; dz /= dl;
        tmpEye.set(player.pos.x, player.pos.y + (player.sneaking ? 1.42f : Player.EYE), player.pos.z);
        Mob target = null; float best = maxDist;
        for (int i = 0; i < mobs.size; i++) {
            Mob m = mobs.get(i);
            if (!m.alive || m.isTown()) continue;
            float ex = m.x - tmpEye.x, ey = (m.y + m.height() * 0.55f) - tmpEye.y, ez = m.z - tmpEye.z;
            float along = ex * dx + ey * dy + ez * dz;
            if (along < 0.25f || along > best) continue;
            float d2 = ex * ex + ey * ey + ez * ez - along * along;
            float rad = Math.max(0.95f, m.radius() + 0.42f);
            if (d2 < rad * rad) { best = along; target = m; }
        }
        return target;
    }

    /** 1.10.13: 饱食度、体力值与缓慢回血、饥饿伤害（不区分平台）。 */
    private void updateVitals(float delta) {
        if (delta <= 0f) return;
        if (lowStaminaMsgCD > 0f) lowStaminaMsgCD -= delta;
        if (staminaWarnCD > 0f) staminaWarnCD -= delta;
        if (creative) { hunger = 20f; stamina = 100f; return; }
        // 饱食度随时间缓慢下降；疾跑时消耗更快（攻击/挖掘在各自动作中额外计入）
        float drainPerSec = player.sprinting ? 0.030f : (Math.abs(player.vel.x) + Math.abs(player.vel.z) > 0.5f ? 0.018f : 0.012f);
        hungerDrainAcc += delta * drainPerSec;
        if (hungerDrainAcc >= 1f) {
            int sub = (int) hungerDrainAcc; hungerDrainAcc -= sub;
            hunger = Math.max(0f, hunger - sub);
        }
        // 体力恢复：停止消耗 0.9s 后恢复，饱食度高恢复更快
        if (staminaRegenDelay > 0f) {
            staminaRegenDelay -= delta;
        } else {
            float regen = hunger >= 14f ? 11f : (hunger >= 6f ? 7f : (hunger > 0f ? 4f : 1.5f));
            stamina = Math.min(100f, stamina + regen * delta);
        }
        // 饱食充足（>=16）缓慢回血：每 0.5 秒 +0.25 生命，并缓慢消耗饱食度
        if (hunger >= 16f && playerHp < 100f && hunger > 0f) {
            hungerRegenTick += delta;
            if (hungerRegenTick >= 0.5f) {
                hungerRegenTick = 0f;
                playerHp = Math.min(100f, playerHp + 0.25f);
                hunger = Math.max(0f, hunger - 0.035f);
            }
        } else hungerRegenTick = 0f;
        // 饥饿：饱食度归零后每 4 秒扣 1 点生命（两端一致）
        if (hunger <= 0f && playerHp > 1f) {
            starveTick += delta;
            if (starveTick >= 4f) {
                starveTick = 0f;
                damagePlayer(1.0f);
                if (staminaWarnCD <= 0f) { staminaWarnCD = 12f; toast("饥肠辘辘 · 饱食度归零会持续损耗生命，快吃熟食补充"); }
            }
        } else starveTick = 0f;
    }

    private void updateArrows(float delta) {
        if (arrowShots.size == 0) { arrowDraw.clear(); return; }
        float dt = Math.min(0.05f, Math.max(0.001f, delta));
        for (int i = arrowShots.size - 1; i >= 0; i--) {
            ArrowShot a = arrowShots.get(i);
            a.life -= dt;
            boolean dead = a.life <= 0f;
            float sub = dt / 2f;
            for (int step = 0; step < 2 && !dead; step++) {
                a.vy -= 13f * sub;
                float nx = a.x + a.vx * sub, ny = a.y + a.vy * sub, nz = a.z + a.vz * sub;
                for (int k = 0; k < mobs.size; k++) {
                    Mob m = mobs.get(k);
                    if (!m.alive || m.isTown()) continue;
                    float dx = nx - m.x, dy = ny - (m.y + m.height() * 0.52f), dz = nz - m.z;
                    float rad = m.radius() + 0.38f;
                    if (dx * dx + dy * dy + dz * dz < rad * rad && Math.abs(dy) < m.height() * 0.65f + 0.3f) {
                        float dmg = 8.5f + 5.5f * a.power;
                        applyMobHit(m, dmg, a.vx * 0.018f, a.vz * 0.018f);
                        if (m.hp <= 0f) onMobSlain(m);
                        Assets.renderer.particles().spawnBlockBreak(world, (int) Math.floor(nx), (int) Math.floor(ny), (int) Math.floor(nz), Blocks.LOG, 4);
                        if (Assets.audio != null) Assets.audio.sfx("arrow_hit", 0.95f + (float) Math.random() * 0.15f, 0.8f);
                        dead = true; break;
                    }
                }
                if (dead) break;
                int bx = (int) Math.floor(nx), by = (int) Math.floor(ny), bz = (int) Math.floor(nz);
                int bid = world.getBlock(bx, by, bz);
                if (bid != Blocks.AIR && Blocks.isSolid(bid)) {
                    Assets.renderer.particles().spawnBlockBreak(world, bx, by, bz, bid, 3);
                    if (Assets.audio != null) Assets.audio.sfx("arrow_hit", 0.8f, 0.55f);
                    dead = true; break;
                }
                a.x = nx; a.y = ny; a.z = nz;
            }
            if (dead) arrowShots.removeIndex(i);
        }
    }

    // ===================== 1.10.14 幽冥地府 / 九霄天庭 · 传送门 / 液体 / 烟花 =====================
    private int currentDimension() {
        return RealmGen.dimensionAt((int) Math.floor(player.pos.x), (int) Math.floor(player.pos.z));
    }

    private void setRealmBlock(int x, int y, int z, int id) {
        if (world.setBlock(x, y, z, id, true) && multiplayer && net != null && net.connected) net.sendBlock(x, y, z, id);
    }

    private boolean consumeOneSelected() {
        if (creative) return true;
        if (counts[selected] <= 0) return false;
        counts[selected]--;
        if (counts[selected] <= 0) { counts[selected] = 0; hotbar[selected] = Blocks.AIR; durability[selected] = 0; }
        return true;
    }

    /** 玄曜石框：外框 6 宽 × 5 高，内部净空 4 宽 × 3 高（4:3），可沿 X 轴或 Z 轴朝向。 */
    private boolean frameValidPlane(int axis, int fixed, int u, int y) {
        for (int iu = -1; iu <= 4; iu++) {
            for (int iy = -1; iy <= 3; iy++) {
                boolean border = iu == -1 || iu == 4 || iy == -1 || iy == 3;
                int bx = axis == 0 ? u + iu : fixed;
                int bz = axis == 0 ? fixed : u + iu;
                int b = world.getBlock(bx, y + iy, bz);
                if (border) {
                    if (b != Blocks.OBSIDIAN) return false;
                } else {
                    if (b != Blocks.AIR && b != Blocks.UNDERWORLD_PORTAL && b != Blocks.HEAVEN_PORTAL && Blocks.isSolid(b)) return false;
                }
            }
        }
        return true;
    }

    private boolean tryIgnitePortal(int cx, int cy, int cz, int portalId) {
        for (int axis = 0; axis < 2; axis++) {
            int fixed = axis == 0 ? cz : cx;
            int cu = axis == 0 ? cx : cz;
            for (int u = cu - 4; u <= cu + 1; u++) {
                for (int y = cy - 3; y <= cy + 1; y++) {
                    if (!frameValidPlane(axis, fixed, u, y)) continue;
                    for (int iu = 0; iu < 4; iu++) {
                        for (int iy = 0; iy < 3; iy++) {
                            int bx = axis == 0 ? u + iu : fixed;
                            int bz = axis == 0 ? fixed : u + iu;
                            setRealmBlock(bx, y + iy, bz, portalId);
                            Assets.renderer.particles().spawnPlacePuff(bx, y + iy, bz, portalId);
                        }
                    }
                    if (Assets.audio != null) Assets.audio.sfx("update", portalId == Blocks.UNDERWORLD_PORTAL ? 0.72f : 1.18f, 0.85f);
                    handSwing = 1f;
                    return true;
                }
            }
        }
        return false;
    }

    /** 水与岩浆相邻时凝成玄曜石；返回是否发生了凝结。 */
    private boolean reactLiquidsAt(int x, int y, int z) {
        int id = world.getBlock(x, y, z);
        if (id != Blocks.WATER && id != Blocks.LAVA) return false;
        final int[] dx = {1, -1, 0, 0, 0, 0}, dy = {0, 0, 1, -1, 0, 0}, dz = {0, 0, 0, 0, 1, -1};
        boolean any = false;
        if (id == Blocks.WATER) {
            for (int i = 0; i < 6; i++) {
                int nx = x + dx[i], ny = y + dy[i], nz = z + dz[i];
                if (world.getBlock(nx, ny, nz) == Blocks.LAVA) {
                    setRealmBlock(nx, ny, nz, Blocks.OBSIDIAN);
                    Assets.renderer.particles().spawnPlacePuff(nx, ny, nz, Blocks.OBSIDIAN);
                    any = true;
                }
            }
        } else {
            for (int i = 0; i < 6; i++) {
                if (world.getBlock(x + dx[i], y + dy[i], z + dz[i]) == Blocks.WATER) {
                    setRealmBlock(x, y, z, Blocks.OBSIDIAN);
                    Assets.renderer.particles().spawnPlacePuff(x, y, z, Blocks.OBSIDIAN);
                    any = true;
                    break;
                }
            }
        }
        if (any) {
            if (Assets.audio != null) Assets.audio.sfx("splash", 0.65f, 0.85f);
            handSwing = 1f;
            placeCD = 0.35f;
            toast("水遇岩浆 · 凝成玄曜石（可砌 6×5 门框，内留 4×3）");
        }
        return any;
    }

    private void onRealmChanged(int newDim) {
        realmSettled = newDim;
        realmBossPending = false;
        spawnedBossTypes.clear();
        if (newDim != RealmGen.DIM_OVERWORLD) ensureRealmMobs();
    }

    private void ensureRealmMobs() {
        int dim = currentDimension();
        if (dim == RealmGen.DIM_UNDERWORLD) {
            spawnBossOnce(Mob.YAMA, RealmGen.UNDER_X + 0.5f, RealmGen.UNDER_HUB_Y + 1f, RealmGen.UNDER_ARENA_Z + 0.5f);
        } else if (dim == RealmGen.DIM_HEAVEN) {
            spawnBossOnce(Mob.JADE_EMPEROR, RealmGen.HEAVEN_X + RealmGen.HEAVEN_ARENA_DX + 0.5f, RealmGen.HEAVEN_HUB_Y + 1f, 0.5f);
            spawnBossOnce(Mob.TAISHANG_LAOJUN, RealmGen.HEAVEN_X - RealmGen.HEAVEN_ARENA_DX + 0.5f, RealmGen.HEAVEN_HUB_Y + 1f, 0.5f);
            spawnBossOnce(Mob.YUANSHI_TIANZUN, RealmGen.HEAVEN_X + 0.5f, RealmGen.HEAVEN_HUB_Y + 1f, RealmGen.HEAVEN_ARENA_Z + 0.5f);
        }
    }

    private void spawnBossOnce(int type, float x, float y, float z) {
        if (!spawnedBossTypes.add(type)) return;
        Mob b = new Mob(type, x, y, z);
        b.id = nextMobId++;
        b.tx = x; b.tz = z;
        b.wanderTimer = 1.2f;
        b.aggro = true;
        mobs.add(b);
    }

    private void enterRealm(int targetDim) {
        if (targetDim == RealmGen.DIM_OVERWORLD) return;
        if (currentDimension() == RealmGen.DIM_OVERWORLD) {
            st.portalReturnX = player.pos.x; st.portalReturnY = player.pos.y; st.portalReturnZ = player.pos.z;
            st.portalReturnSet = true;
        }
        mobs.clear(); arrowShots.clear(); arrowDraw.clear(); spawnedBossTypes.clear();
        drops.clear(); pickupNotices.clear();
        breath = 100f; drownTick = 0f;
        player.vel.set(0f, 0f, 0f);
        player.flying = false;
        if (touch != null) touch.flying = false;
        player.teleport(RealmGen.spawnX(targetDim), RealmGen.spawnY(targetDim), RealmGen.spawnZ(targetDim), 180f, -3f);
        portalCooldown = 3f;
        skyExposure = 1f; skyExposureTarget = 1f;
        tempState = 0; tempTick = 0f; bodyWarmth = 50f; weatherHint = "灵气护体 · 寒暑不侵";
        onRealmChanged(targetDim);
        if (targetDim == RealmGen.DIM_UNDERWORLD) {
            toast("步入幽冥地府 · 赤霄熔岩，鬼差环伺");
            addSystem("地府：熔岩海遍布，鬼/黑无常/白无常/牛头/马面会主动索命；沿黄泉桥南行可挑战大首领阎罗王。身后幽冥门可返回人间。");
        } else {
            toast("飞升九霄天庭 · 金霞云海，群仙怀恶");
            addSystem("天庭：沿金桥可往东殿玉皇大帝、西殿太上老君、南殿元始天尊；天兵/天将/仙人皆会主动围攻。身后南天门可返回人间。");
        }
        if (Assets.audio != null) Assets.audio.sfx("join", 0.78f, 0.72f);
    }

    private void leaveRealm() {
        float tx, ty, tz;
        if (st.portalReturnSet) {
            tx = st.portalReturnX; ty = st.portalReturnY; tz = st.portalReturnZ;
            st.portalReturnSet = false;
        } else {
            int[] sp = world.generator.findSpawn();
            tx = sp[0] + 0.5f; ty = sp[1] + 1.2f; tz = sp[2] + 0.5f;
        }
        mobs.clear(); arrowShots.clear(); arrowDraw.clear(); spawnedBossTypes.clear();
        drops.clear(); pickupNotices.clear();
        breath = 100f; drownTick = 0f;
        player.vel.set(0f, 0f, 0f);
        player.flying = false;
        if (touch != null) touch.flying = false;
        player.teleport(tx, ty, tz, player.yaw, player.pitch);
        portalCooldown = 3f;
        skyExposure = 1f; skyExposureTarget = 1f;
        onRealmChanged(RealmGen.DIM_OVERWORLD);
        toast("穿过归途之门 · 回到人间");
        if (Assets.audio != null) Assets.audio.sfx("update", 0.88f, 0.72f);
    }

    private void checkPortalTeleport(float delta) {
        if (portalCooldown > 0f) portalCooldown = Math.max(0f, portalCooldown - delta);
        if (portalCooldown > 0f || overlay != 0) return;
        int cx = (int) Math.floor(player.pos.x), cz = (int) Math.floor(player.pos.z);
        int fy = (int) Math.floor(player.pos.y + 0.12f);
        int hy = (int) Math.floor(player.pos.y + Player.EYE);
        int b1 = world.getBlock(cx, fy, cz), b2 = world.getBlock(cx, hy, cz);
        int portal = (b1 == Blocks.UNDERWORLD_PORTAL || b1 == Blocks.HEAVEN_PORTAL) ? b1
                : ((b2 == Blocks.UNDERWORLD_PORTAL || b2 == Blocks.HEAVEN_PORTAL) ? b2 : 0);
        if (portal == 0) return;
        int dim = RealmGen.dimensionAt(cx, cz);
        if (dim == RealmGen.DIM_OVERWORLD) enterRealm(portal == Blocks.UNDERWORLD_PORTAL ? RealmGen.DIM_UNDERWORLD : RealmGen.DIM_HEAVEN);
        else leaveRealm();
    }

    private void launchFirework() {
        if (!consumeOneSelected()) { placeCD = 0.25f; return; }
        player.lookDir(tmpDir);
        float hx = tmpDir.x, hz = tmpDir.z, hl = (float) Math.hypot(hx, hz);
        if (hl < 0.01f) { hx = 0f; hz = -1f; hl = 1f; }
        hx /= hl; hz /= hl;
        if (player.flying) {
            player.vel.y = Math.max(player.vel.y, 0f) + 9.2f;
            player.vel.x += hx * 6.4f; player.vel.z += hz * 6.4f;
            toast("烟花火箭 · 借势冲刺（飞行续力）");
        } else {
            player.vel.y = Math.max(player.vel.y, 0f) + 8.4f;
            player.vel.x += hx * 2.6f; player.vel.z += hz * 2.6f;
            player.onGround = false;
            toast("烟花火箭 · 腾空而起！");
        }
        float px = player.pos.x, py = player.pos.y + 0.9f, pz = player.pos.z;
        int bx = (int) Math.floor(px), by = (int) Math.floor(py), bz = (int) Math.floor(pz);
        Assets.renderer.particles().spawnBlockBreak(world, bx, by, bz, Blocks.CLOUD_BLOCK, 8);
        Assets.renderer.particles().spawnBlockBreak(world, bx, by, bz, Blocks.GLOWSTONE, 6);
        if (Assets.audio != null) { Assets.audio.sfx("bow", 1.32f, 0.85f); Assets.audio.sfx("swing", 0.8f, 0.5f); }
        handSwing = 1f;
        placeCD = 0.42f;
        if (blockNameToast <= 0f) blockNameToast = 0.8f;
    }

    private void tryPlace() {
        if (hotbar[selected] == Blocks.BOW) { shootBow(1f); placeCD = 0.38f; return; }
        if (hit == null) { placeCD = 0.15f; return; }
        if (player.riding == null && hotbar[selected] == Blocks.SADDLE) {
            Mob steed = pickMount();
            if (steed != null) { tryMount(steed); placeCD = 0.32f; return; }
        }
        Mob town = pickTownMob();
        if (town != null) {
            
            interactTownMob(town);
            placeCD = 0.32f;
            return;
        }
        // Interact first: toggling a blade switch is a right-click on the switch block itself (any held item).
        int targetId = world.getBlock(hit.x, hit.y, hit.z);
        if (targetId == Blocks.BLADE_SWITCH || targetId == Blocks.BLADE_SWITCH_ON) {
            int nx = targetId == Blocks.BLADE_SWITCH ? Blocks.BLADE_SWITCH_ON : Blocks.BLADE_SWITCH;
            if (world.setBlock(hit.x, hit.y, hit.z, nx, true)) {
                if (multiplayer) { if (net.connected) net.sendBlock(hit.x, hit.y, hit.z, nx); }
                Assets.renderer.particles().spawnPlacePuff(hit.x, hit.y, hit.z, nx);
                if (Assets.audio != null) Assets.audio.sfx("place", nx == Blocks.BLADE_SWITCH_ON ? 1.15f : 0.82f, 0.7f);
                handSwing = 1f;
                placeCD = 0.25f;
                circuitTimer = 0f;
                updateCircuit(0f);
                toast(nx == Blocks.BLADE_SWITCH_ON ? "闸刀合上 · 电流沿导线奔涌" : "闸刀断开 · 电路归于沉寂");
            }
            return;
        }
        if (targetId == Blocks.BED) {
            boolean night = world.timeOfDay < 0.22f || world.timeOfDay > 0.80f;
            boolean storm = sky.thunder > 0.5f;
            if (!night && !storm) {
                toast("天色尚早 · 等到夜晚或雷雨天，右键床铺即可安睡到天明并设置重生点");
                placeCD = 0.3f;
                return;
            }
            if (multiplayer) {
                toast("多人联机中暂不支持睡觉跳过夜晚（单机可睡到天明并设重生点）");
                placeCD = 0.3f;
                return;
            }
            world.timeOfDay = 0.27f;
            bedSpawnX = hit.x + 0.5f; bedSpawnY = hit.y + 1.05f; bedSpawnZ = hit.z + 0.5f;
            bedBlockX = hit.x; bedBlockY = hit.y; bedBlockZ = hit.z;
            hasBedSpawn = true;
            st.hasBedSpawn = true; st.bedSpawnX = bedSpawnX; st.bedSpawnY = bedSpawnY; st.bedSpawnZ = bedSpawnZ;
            st.bedBlockX = bedBlockX; st.bedBlockY = bedBlockY; st.bedBlockZ = bedBlockZ;
            playerHp = Math.min(100f, playerHp + 25f);
            breath = 100f; drownTick = 0f;
            handSwing = 1f;
            placeCD = 0.4f;
            toast("安然入梦 · 一觉到天明，重生点已设在床边，生命恢复 25");
            if (Assets.audio != null) Assets.audio.sfx("update", 0.80f, 0.72f);
            return;
        }
        if (interactMachineBlock(hit.x, hit.y, hit.z, targetId)) { placeCD = 0.25f; return; }
        int id = hotbar[selected];
        if (id == Blocks.AIR) { placeCD = 0.2f; return; }
        // ---- 1.10.14 位面与玄门道具（优先于普通物品/方块放置）
        if (id == Blocks.NETHER_CATALYST || id == Blocks.HEAVEN_CATALYST) {
            if (targetId == Blocks.OBSIDIAN && tryIgnitePortal(hit.x, hit.y, hit.z, id == Blocks.NETHER_CATALYST ? Blocks.UNDERWORLD_PORTAL : Blocks.HEAVEN_PORTAL)) {
                if (!creative) consumeOneSelected();
                toast(id == Blocks.NETHER_CATALYST ? "阴符燃起 · 幽冥门洞开（踏入即可前往地府）" : "仙符流光 · 南天门开启（踏入即可飞升天庭）");
                placeCD = 0.35f;
            } else {
                toast("需先用玄曜石搭成外框 6 宽×5 高、内部净空 4 宽×3 高的门框，再对玄曜石右键使用" + (id == Blocks.NETHER_CATALYST ? "阴符" : "仙符"));
                if (Assets.audio != null) Assets.audio.click();
                placeCD = 0.3f;
            }
            return;
        }
        if (id == Blocks.WATER_BUCKET || id == Blocks.LAVA_BUCKET) {
            int px = hit.px, py = hit.py, pz = hit.pz;
            if (py < Chunk.MIN_Y + 1 || py >= Chunk.MAX_Y - 1) return;
            int cur = world.getBlock(px, py, pz);
            if (cur != Blocks.AIR && Blocks.isSolid(cur)) { placeCD = 0.15f; return; }
            int fluidId = id == Blocks.WATER_BUCKET ? Blocks.WATER : Blocks.LAVA;
            setRealmBlock(px, py, pz, fluidId);
            if (!creative) consumeOneSelected();
            Assets.renderer.particles().spawnPlacePuff(px, py, pz, fluidId);
            if (Assets.audio != null) Assets.audio.sfx("splash", fluidId == Blocks.WATER ? 1.0f : 0.62f, 0.78f);
            handSwing = 1f;
            placeCD = 0.32f;
            reactLiquidsAt(px, py, pz);
            return;
        }
        if (id == Blocks.WINGS) {
            toggleFly();
            handSwing = 1f;
            placeCD = 0.35f;
            return;
        }
        if (id == Blocks.FIREWORK) { launchFirework(); return; }
        ItemDef itemDef = Blocks.item(id);
        if (itemDef != null) {
            // Tools simply swing; food is eaten from the belt; armour is worn via the inventory list.
            if (itemDef.type == ItemDef.FOOD) {
                // 1.7.0: potatoes double as seed — right-clicking farmland plants them instead of eating
                if (id == Blocks.POTATO && plantOnFarmland(Blocks.POTATO_0, hit.x, hit.y, hit.z, targetId)) return;
                eatFood(itemDef);
                placeCD = 0.55f;
            } else if (id == Blocks.SADDLE) {
                if (player.riding == null) toast("马鞍 · 对准一匹马右键即可骑乘（需靠近到 5 格以内）");
                handSwing = 1f;
                placeCD = 0.3f;
            } else if (id == Blocks.WHEAT_SEED || id == Blocks.RICE_SEED || id == Blocks.CORN_SEED) {
                if (!plantOnFarmland(cropStageBase(id), hit.x, hit.y, hit.z, targetId)) {
                    toast("种子需播在耕地上 · 先用锄右键开垦泥土/草地，邻水 4 格内可湿润耕地");
                }
                handSwing = 1f;
                placeCD = 0.25f;
            } else if (itemDef.type == ItemDef.TOOL_HOE && (targetId == Blocks.DIRT || targetId == Blocks.GRASS || targetId == Blocks.MOSS_STONE)
                    && world.getBlock(hit.x, hit.y + 1, hit.z) == Blocks.AIR) {
                if (world.setBlock(hit.x, hit.y, hit.z, Blocks.FARMLAND, true)) {
                    if (multiplayer && net.connected) net.sendBlock(hit.x, hit.y, hit.z, Blocks.FARMLAND);
                    Assets.renderer.particles().spawnPlacePuff(hit.x, hit.y, hit.z, Blocks.FARMLAND);
                    if (Assets.audio != null) Assets.audio.sfx("place", 0.86f, 0.62f);
                    handSwing = 1f;
                    placeCD = 0.32f;
                    toast("已用锄开垦耕地 · 4 格内有水会自动转为湿润耕地");
                    return;
                }
            } else {
                handSwing = 1f;
                placeCD = 0.22f;
                if (itemDef.isArmor() && !creative) equipArmorFromHotbar(id, itemDef);
            }
            return;
        }
        if (Blocks.isHidden(id) && !creative) { placeCD = 0.2f; return; }
        if (!creative && counts[selected] <= 0) { toast("第 " + (selected + 1) + " 格已用尽 · 去采集或切换方块"); placeCD = 0.25f; return; }
        int px = hit.px, py = hit.py, pz = hit.pz;
        
        if (py < Chunk.MIN_Y || py >= Chunk.MAX_Y) return;
        int cur = world.getBlock(px, py, pz);
        if (cur != Blocks.AIR && !(Blocks.isLiquid(cur) && Blocks.isSolid(id))) { placeCD = 0.15f; return; }
        if (Blocks.isSolid(id)) {
            float minX = px, maxX = px + 1, minY = py, maxY = py + 1, minZ = pz, maxZ = pz + 1;
            float pMinX = player.pos.x - Player.HALF_W + 0.001f, pMaxX = player.pos.x + Player.HALF_W - 0.001f;
            float pMinY = player.pos.y + 0.001f, pMaxY = player.pos.y + Player.HEIGHT - 0.001f;
            float pMinZ = player.pos.z - Player.HALF_W + 0.001f, pMaxZ = player.pos.z + Player.HALF_W - 0.001f;
            if (pMaxX > minX && pMinX < maxX && pMaxY > minY && pMinY < maxY && pMaxZ > minZ && pMinZ < maxZ) { placeCD = 0.2f; return; }
        }
        if (!world.setBlock(px, py, pz, id, true)) { placeCD = 0.2f; return; }
        if (multiplayer) { if (net.connected) net.sendBlock(px, py, pz, id); }
        if (!creative) {
            counts[selected]--;
            if (counts[selected] <= 0) { counts[selected] = 0; hotbar[selected] = Blocks.AIR; durability[selected] = 0; }
        }
        if (isDirectional(id)) world.setFacing(px, py, pz, facingFromYaw());
        if (id == Blocks.THRESHOLD) world.thresholdLevel.put(World.posKey(px, py, pz), 8);
        if (id == Blocks.BATTERY) world.batteryCharge.put(World.posKey(px, py, pz), 320f);
        Assets.renderer.particles().spawnPlacePuff(px, py, pz, id);
        if (Assets.audio != null) Assets.audio.sfx("place", 0.95f + (float) Math.random() * 0.2f, 0.72f);
        handSwing = 1f;
        placeCD = 0.22f;
        if (blockNameToast <= 0f) blockNameToast = 0.6f;
        if (isCircuitBlock(id)) { circuitTimer = 0f; updateCircuit(0f); }
        if (id == Blocks.SIGN_LARGE || id == Blocks.SIGN_SMALL) {
            openSignEditor(px, py, pz);
        }
    }

    private void pickBlock() {
        if (hit == null) return;
        int id = world.getBlock(hit.x, hit.y, hit.z);
        if (id == Blocks.AIR) return;
        for (int i = 0; i < 9; i++) {
            if (hotbar[i] == id && (creative || counts[i] > 0)) { selectSlot(i); toast("已选取「" + defName(id) + "」"); return; }
        }
        for (int i = 9; i < Crafting.INV_SIZE; i++) {
            if (hotbar[i] == id && counts[i] > 0) {
                // swap picked block into selected hotbar slot MC-style
                int oldId = hotbar[selected], oldCnt = counts[selected], oldDur = durability[selected];
                hotbar[selected] = id; counts[selected] = 1; durability[selected] = 0;
                hotbar[i] = oldId; counts[i] = oldCnt; durability[i] = oldDur;
                selectSlot(selected); blockNameToast = 2.2f;
                toast("已从背包取出「" + defName(id) + "」到第 " + (selected + 1) + " 格");
                return;
            }
        }
        hotbar[selected] = id;
        counts[selected] = creative ? 0 : 1;
        durability[selected] = Crafting.isWeapon(id) ? Crafting.maxDurability(id) : 0;
        blockNameToast = 2.2f;
        toast("「" + defName(id) + "」已放入第 " + (selected + 1) + " 格");
    }

    private void addBlockToHotbar(int id) {
        if (Crafting.give(hotbar, counts, durability, id, 1) > 0) toast("行囊已满（36 格）· 按 E 整理物品或合成装备");
        if (Assets.audio != null) Assets.audio.sfx("pickup", 0.92f + (float) Math.random() * 0.2f, 0.58f);
    }

    private String defName(int id) {
        BlockDef d = Blocks.def(id);
        return d == null ? "未知方块" : d.name;
    }

    private TextureRegion regionFor(int tile) {
        int t = MathUtils.clamp(tile, 0, 255);
        if (tileRegions[t] == null) tileRegions[t] = new TextureRegion(Assets.atlas, (t % 8) * 16, (t / 8) * 16, 16, 16);
        return tileRegions[t];
    }

    private int clockMinuteNow() {
        int mins = (int) (world.timeOfDay * 24f * 60f);
        return ((mins % 1440) + 1440) % 1440;
    }

    /** 1.9.6: cached HH:mm — rebuilt only when the in-game minute ticks (was a Formatter allocation every frame). */
    private String clockText() {
        int mins = clockMinuteNow();
        if (mins != clockCacheMin) {
            clockCacheMin = mins;
            int h = mins / 60, m = mins % 60;
            clockCacheStr = (h < 10 ? "0" : "") + h + ":" + (m < 10 ? "0" : "") + m;
        }
        return clockCacheStr;
    }

    private void applySettingsToOpt() {
        float cap = MathUtils.clamp(game.settings.renderScale, 0.5f, 1f);
        if (mobileGpu) {
            if (mobileScaleCap < 0f || Math.abs(cap - mobileScaleCap) > 0.002f) {
                mobileScaleCap = cap;
                mobileDynScale = cap; // user changed render scale -> restart adaptive scale from the new setting
                mobileScaleTimer = 0f;
            }
            opt.renderScale = mobileDynScale > 0f ? mobileDynScale : cap;
            // Android lite pipeline: these desktop-only effects are hard-disabled so a saved desktop-style config cannot slow phones down
            opt.rtMode = 0; opt.rtStrength = 0f; opt.gpuRt = 0; opt.upscaler = 0; opt.frameGen = false;
            opt.motionBlur = 0; opt.cinematicBloom = false; opt.shadowQuality = 0; opt.entityShadows = false;
            opt.aaMode = Math.min(game.settings.aaMode, 1);
            opt.superSample = Math.min(game.settings.superSample, 25);
            opt.entityDistance = Math.min(game.settings.entityDistance, 72);
            opt.cloudQuality = Math.min(game.settings.cloudQuality, 3);
        } else {
            opt.renderScale = cap;
            opt.rtMode = game.settings.rtMode;
            opt.rtStrength = game.settings.rtStrength;
            opt.gpuRt = inkrealm.core.GpuCaps.effectiveGpuRt(game.settings) ? 1 : 0;
            opt.upscaler = inkrealm.core.GpuCaps.effectiveUpscaler(game.settings);
            opt.frameGen = inkrealm.core.GpuCaps.effectiveFrameGen(game.settings);
            opt.aaMode = game.settings.aaMode;
            opt.cinematicBloom = game.settings.postQuality >= 1 && game.settings.cinematicBloom;
            opt.shadowQuality = game.settings.shadowQuality;
            opt.motionBlur = game.settings.motionBlur;
            opt.superSample = game.settings.superSample;
            opt.entityDistance = game.settings.entityDistance;
            opt.entityShadows = game.settings.entityShadows;
            opt.cloudQuality = game.settings.cloudQuality;
        }
        opt.inkStrength = game.settings.inkStrength;
        opt.postQuality = game.settings.postQuality;
        opt.particleDensity = game.settings.particleDensity;
        opt.cloudDistance = game.settings.cloudDistance;
        opt.weatherRadius = game.settings.weatherRadius;
        opt.translucentLeaves = game.settings.translucentLeaves; opt.smoothLighting = game.settings.smoothLighting;
        opt.vignette = game.settings.vignette;
        opt.chunkFade = game.settings.chunkFade; opt.bloomStrength = game.settings.bloomStrength;
        inkrealm.core.Packs.Grade pg = inkrealm.core.Packs.grade();
        opt.packSat = pg.saturation; opt.packContrast = pg.contrast; opt.packBright = pg.brightness;
        opt.packWarmth = pg.warmth; opt.packVignette = pg.vignette;
        arrowDraw.clear();
        for (int i = 0; i < arrowShots.size; i++) {
            ArrowShot a = arrowShots.get(i);
            a.draw[0] = a.x; a.draw[1] = a.y; a.draw[2] = a.z; a.draw[3] = a.vx; a.draw[4] = a.vy; a.draw[5] = a.vz;
            arrowDraw.add(a.draw);
        }
        opt.arrows = arrowDraw.size > 0 ? arrowDraw : null;
    }

    /** Reloads config/character.json whenever the launcher (or another tool) replaces it. */
    private void syncCharacterModel(boolean force) {
        try {
            com.badlogic.gdx.files.FileHandle f = PlatformHost.get().dataFile("config/character.json");
            long stamp = f.exists() ? f.lastModified() : 0L;
            if (force || stamp != modelStamp) {
                modelStamp = stamp;
                characterModel = CharacterModel.loadActive(PlatformHost.get().dataFile("config"));
            }
        } catch (Throwable t) {
            if (characterModel == null) characterModel = CharacterModel.defaultModel();
        }
        if (characterModel == null) characterModel = CharacterModel.defaultModel();
    }

    // ====================================================================== frame update & rendering
    @Override protected void drawBackground(float delta) {
        // 1.10.20: use the raw frame delta for FPS display & benchmark (InkScreen clamps delta to 50ms for simulation,
        // which made the FPS badge and benchmark top out at 20 FPS on slow frames).
        float rawDelta = delta;
        try { rawDelta = Math.max(delta, com.badlogic.gdx.Gdx.graphics.getDeltaTime()); } catch (Throwable ignored) {}
        fpsAccum += rawDelta; fpsFrames++;
        if (fpsAccum >= 0.5f) { smoothFps = Math.round(fpsFrames / fpsAccum); fpsAccum = 0f; fpsFrames = 0; }
        benchTick(rawDelta);
        if (mobileGpu && overlay == 0 && !chatOpen && !signOpen && mobileDynScale > 0f) {
            mobileScaleTimer += delta;
            if (mobileScaleTimer >= 1.0f) {
                mobileScaleTimer = 0f;
                if (smoothFps > 0 && smoothFps < 32 && mobileDynScale > 0.50f) {
                    mobileDynScale = Math.max(0.50f, mobileDynScale - 0.06f);
                } else if (smoothFps > 52 && mobileDynScale < mobileScaleCap) {
                    mobileDynScale = Math.min(mobileScaleCap, mobileDynScale + 0.025f);
                }
            }
        }
        playSecondTimer += delta;
        if (playSecondTimer >= 1f) {
            playSecondTimer -= 1f;
            if (!multiplayer && !leftToMenu) meta.playtimeSeconds += 1;
        }
        if (overlay == 0 && !chatOpen && !signOpen) processPlaying(delta);
        else {
            handSwing = Math.max(0f, handSwing - delta * 4.4f);
            if (blockNameToast > 0) blockNameToast -= delta;
            if (toastTimer > 0) toastTimer -= delta;
            if (chatVisibleTimer > 0) chatVisibleTimer -= delta;
            handBobDecay(delta);
            // ambient time still flows for local worlds while paused? keep world frozen visually except clock
        }
        if (overlay == 2 && settingsPanel != null) {
            applySettingsToOpt();
        }
        processNetwork(delta);
        if (!multiplayer) {
            // time advances in processPlaying only; if paused, keep it frozen (cinematic pause)
        }

        int viewDist = MathUtils.clamp(game.settings.viewDistance, 3, mobileGpu ? 6 : 64);
        int preloadDist = MathUtils.clamp(game.settings.preloadChunks, 0, 8);
        world.update(player.pos.x, player.pos.z, viewDist, preloadDist);
        // 1.9.3: far plane scales with render distance (up to 64 chunks ≈ 1024 blocks)
        float wantFar = Math.max(640f, (viewDist + 2) * Chunk.SX * 1.35f);
        if (Math.abs(cam.far - wantFar) > 0.5f) { cam.far = wantFar; }

        // smooth fov kick
        float targetFov = game.settings.fov + (player.sprinting ? (player.flying ? 7f : 4f) : 0f);
        cam.fieldOfView += (targetFov - cam.fieldOfView) * Math.min(1f, delta * 7f);
        cam.viewportWidth = viewport.getWorldWidth();
        cam.viewportHeight = viewport.getWorldHeight();
        tmpEye.set(player.pos.x, player.pos.y + (player.sneaking ? 1.42f : Player.EYE), player.pos.z);
        if (!viewInit) { viewYaw = player.yaw; viewPitch = player.pitch; viewInit = true; }
        float dyaw = player.yaw - viewYaw;
        while (dyaw > 180f) dyaw -= 360f;
        while (dyaw < -180f) dyaw += 360f;
        if (Math.abs(dyaw) > 50f) { viewYaw = player.yaw; viewPitch = player.pitch; dyaw = 0f; }
        // 1.10.16: 「丝滑镜头阻尼」真正生效；电脑端提高跟随速度（60/s），掉帧超过 120ms 时直接对齐输入，
        // 不再在卡顿后拖着镜头追赶造成晃动/转不动；关闭该选项时完全 1:1 跟手（类似 MC 原版手感）。
        if (!game.settings.smoothCamera || delta > 0.12f) {
            viewYaw = player.yaw;
            viewPitch = player.pitch;
        } else {
            float lookK = 1f - (float) Math.exp(-Math.max(0.001f, delta) * (mobile ? 24f : 60f));
            viewYaw += dyaw * lookK;
            viewPitch += (player.pitch - viewPitch) * lookK;
        }
        // 移动镜头不再大幅上下晃动（手机端几乎贴地平稳）
        float bobK = mobile ? 0.18f : 0.5f;
        float bobY = (float) Math.sin(bobPhase * 2f) * 0.048f * movingAmt * bobK;
        float bobX = (float) Math.cos(bobPhase) * 0.032f * movingAmt * bobK;
        float yr = viewYaw * MathUtils.degreesToRadians;
        tmpEye.x += bobX * MathUtils.cos(yr);
        tmpEye.z -= bobX * MathUtils.sin(yr);
        tmpEye.y += bobY;
        float pr2 = viewPitch * MathUtils.degreesToRadians;
        float cp2 = MathUtils.cos(pr2);
        tmpDir.set(-MathUtils.sin(yr) * cp2, MathUtils.sin(pr2), -MathUtils.cos(yr) * cp2);
        if (game.settings.thirdPerson) {
            float dist = 4.4f;
            try {
                tmpBack.set(-tmpDir.x, -tmpDir.y, -tmpDir.z);
                BlockHit bh = world.raycast(tmpEye, tmpBack, dist, thirdHit);
                if (bh != null) dist = Math.max(1.1f, Math.min(dist, bh.distance - 0.35f));
            } catch (Throwable ignored) {}
            cam.position.set(tmpEye.x - tmpDir.x * dist, tmpEye.y - tmpDir.y * dist + 0.42f, tmpEye.z - tmpDir.z * dist);
        } else {
            cam.position.set(tmpEye);
        }
        cam.direction.set(tmpDir);
        cam.up.set(0f, 1f, 0f);
        cam.update();

        opt.timeOfDay = world.timeOfDay;
        opt.dimension = currentDimension();
        applySettingsToOpt();
        opt.viewDistance = viewDist;
        inkrealm.world.WorldCalendar.sample(world.dayCount, world.timeOfDay, world.worldType, weatherOverride, sky);
        opt.dayCount = world.dayCount;
        opt.season = sky.season;
        opt.dayOfYear = sky.dayOfYear;
        opt.weather = sky.weather;
        opt.cloud = sky.cloud;
        opt.precipitation = sky.precip;
        opt.snowfall = sky.snow;
        opt.thunder = sky.thunder;
        opt.weatherFog = sky.fog;
        opt.wet = sky.wet;
        opt.windAngle = sky.windAngle;
        float wm = game.settings.windLevel <= 0 ? 0f : (game.settings.windLevel == 1 ? 0.55f : (game.settings.windLevel == 2 ? 1f : 1.55f));
        opt.windStrength = sky.windStrength * wm;
        opt.moonPhase = sky.moonPhase;
        opt.bloodMoon = sky.bloodMoon;
        skyExposure += (skyExposureTarget - skyExposure) * Math.min(1f, Math.max(0f, delta) * 6.5f);
        if (Math.abs(skyExposure - skyExposureTarget) < 0.004f) skyExposure = skyExposureTarget;
        opt.skyExposure = skyExposure;
        boolean bloodNightNow = sky.bloodMoon && (world.timeOfDay < 0.23f || world.timeOfDay > 0.78f);
        if (overlay == 0 && !chatOpen) {
            if (bloodNightNow && !bloodNightPrev) addSystem("血月当空 · 妖物躁动：今夜刷怪概率与频率提升至 3 倍");
            else if (!bloodNightNow && bloodNightPrev) addSystem("血月隐去 · 夜色恢复如常");
            bloodNightPrev = bloodNightNow;
        }
        opt.handBlockId = hotbar[selected];
        opt.handSwing = handSwing;
        opt.handBob = movingAmt;
        opt.drawHand = overlay == 0 && !chatOpen && !game.settings.thirdPerson && hotbar[selected] != Blocks.AIR;
        opt.drawOutline = overlay == 0 && !chatOpen && hit != null;
        opt.outline = hit;
        opt.drawParticles = game.settings.particles;
        opt.thirdPerson = game.settings.thirdPerson && overlay == 0 && !chatOpen;
        opt.selfX = player.pos.x; opt.selfY = player.pos.y; opt.selfZ = player.pos.z;
        opt.selfYaw = viewYaw;
        opt.selfWalk = bobPhase * 2.4f;
        opt.selfModel = characterModel;
        modelCheckTimer += delta;
        if (modelCheckTimer > 1.0f) { modelCheckTimer = 0f; syncCharacterModel(false); }
        opt.cinematic = false;
        opt.remotes = (multiplayer && renderRemotes.size > 0) ? renderRemotes : null;
        opt.mobs = mobs.size > 0 ? mobs : null;
        opt.drops = drops.size > 0 ? drops : null;
        opt.timeSeconds = elapsed;
        opt.deltaSeconds = delta;
        Assets.renderer.render(world, cam, opt);

        // ---------- HUD & overlays drawn with the stage batch
        Batch b = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        hudColIdx = 0;
        b.begin();
        b.setProjectionMatrix(stage.getCamera().combined);

        if (player.headInWater) {
            b.setColor(0.14f, 0.32f, 0.34f, 0.34f);
            b.draw(InkUI.whiteRegion, 0, 0, W, H);
            b.setColor(1f, 1f, 1f, 1f);
        }
        if (overlay == 0 && breath <= 0f && player.headInWater) {
            b.setColor(0.10f, 0.20f, 0.36f, 0.24f);
            b.draw(InkUI.whiteRegion, 0, 0, W, H);
            b.setColor(1f, 1f, 1f, 1f);
        }
        if (hurtFlash > 0f) {
            b.setColor(0.78f, 0.12f, 0.09f, Math.min(0.34f, hurtFlash * 0.62f));
            b.draw(InkUI.whiteRegion, 0, 0, W, H);
            b.setColor(1f, 1f, 1f, 1f);
        }
        if (overlay == 0 && !chatOpen && !creative) {
            if (tempState == -1) {
                b.setColor(0.42f, 0.62f, 0.95f, MathUtils.clamp((22f - bodyWarmth) / 22f, 0f, 1f) * 0.16f + 0.04f);
                b.draw(InkUI.whiteRegion, 0, 0, W, H);
                b.setColor(1f, 1f, 1f, 1f);
            } else if (tempState == 1) {
                b.setColor(1f, 0.40f, 0.14f, MathUtils.clamp((bodyWarmth - 78f) / 22f, 0f, 1f) * 0.18f + 0.04f);
                b.draw(InkUI.whiteRegion, 0, 0, W, H);
                b.setColor(1f, 1f, 1f, 1f);
            }
        }
        if (overlay == 0 && !chatOpen) drawCrosshair(b, W, H);
        if (overlay == 0 && !chatOpen && mineProgress > 0f) drawMineProgress(b, W, H);
        if (overlay == 0 && !chatOpen) drawSlashHud(b, W, H);
        if (overlay == 0) drawHotbar(b, W, H, delta);
        if (overlay == 0 && !creative) drawVitals(b, W, H);
        if (overlay == 0 && !creative) drawOxygenHud(b, W, H);
        if (overlay == 0 && !chatOpen) drawMobHealth(b, W, H);
        if (overlay == 0 && !chatOpen) drawDropsHud(b, W, H);
        if (overlay == 0 && showLight) drawLightHud(b, W, H);
        if (overlay == 0 && !chatOpen && !showDebug) drawLookInfo(b, W, H);
        if (overlay == 0 && game.settings.showFps) drawFpsBadge(b, W, H);
        if (overlay == 0) drawTopInfo(b, W, H);
        if (overlay == 0 && !chatOpen) drawTutorialAndHints(b, W, H);
        if (showDebug && overlay == 0) drawDebug(b, W, H);
        if (overlay == 0 || chatOpen) drawChatLog(b, W, H);
        drawVoiceIndicator(b, W, H);
        drawToasts(b, W, H);
        if (saveShowTimer > 0f && overlay == 0) {
            drawPill(b, "墨迹已干 · 进度已自动落款", W / 2f, 104f, col(0.30f, 0.44f, 0.39f, 0.80f));
        }
        b.setColor(1f, 1f, 1f, 1f);
        b.end();
    }

    // ====================================================================== 1.3.0 survival systems
    private int armorTotal() {
        int pts = 0;
        for (int i = 0; i < 4; i++) { ItemDef it = Blocks.item(armor[i]); if (it != null && it.isArmor()) pts += it.armorPoints; }
        boolean shield = false;
        for (int i = 0; i < Crafting.INV_SIZE; i++) if (hotbar[i] == Blocks.SHIELD && (creative || counts[i] > 0)) { shield = true; break; }
        if (shield) pts += 4;
        return pts;
    }

    private void damagePlayer(float amount) {
        if (creative || godMode) return;
        float reduce = Math.min(0.78f, armorTotal() * 0.035f);
        playerHp = Math.max(0f, playerHp - amount * (1f - reduce));
        hurtFlash = 0.6f;
        if (Assets.audio != null) Assets.audio.sfx("break", 0.55f, 0.5f);
        if (playerHp <= 0f) {
            if (hasBedSpawn && world.getBlock(bedBlockX, bedBlockY, bedBlockZ) != Blocks.BED) {
                hasBedSpawn = false; st.hasBedSpawn = false;
            }
            if (hasBedSpawn) {
                player.teleport(bedSpawnX, bedSpawnY, bedSpawnZ, player.yaw, -7f);
                player.vel.set(0f, 0f, 0f);
                playerHp = 100f; breath = 100f; drownTick = 0f;
                hurtFlash = 0.9f;
                toast("墨魂重聚 · 你在床边重生点醒来，行囊仍在");
            } else {
                int[] sp = world.generator.findSpawn();
                player.teleport(sp[0] + 0.5f, sp[1] + 1.2f, sp[2] + 0.5f, bestSpawnYaw(sp), -7f);
                player.vel.set(0f, 0f, 0f);
                playerHp = 100f; breath = 100f; drownTick = 0f;
                hurtFlash = 0.9f;
                toast("墨魂重聚 · 你在出生点醒来，行囊仍在");
            }
        }
    }

    // ====================================================================== 1.10.19 drowning, fish, item drops & pickup UI
    private void updateDrowning(float delta) {
        if (creative || godMode) { breath = 100f; drownTick = 0f; return; }
        if (player.headInWater) {
            breath = Math.max(0f, breath - delta * 10f);
            if (breath <= 0f) {
                drownTick += delta;
                if (drownTick >= 1f) { drownTick -= 1f; damagePlayer(2f); }
                if (drownWarnCD <= 0f) { drownWarnCD = 4f; toast("氧气耗尽 · 正在溺水！快浮出水面换气"); }
            } else drownTick = 0f;
        } else {
            breath = Math.min(100f, breath + delta * 35f);
            drownTick = 0f;
        }
        if (drownWarnCD > 0f) drownWarnCD -= delta;
    }

    private void drawOxygenHud(Batch b, float W, float H) {
        if (!player.headInWater && breath >= 99.5f) return;
        float bw = 320f, bh = 48f, bx = W / 2f - bw / 2f, by = H / 2f + 116f;
        InkUI.fillRound(b, 12f, bx, by, bw, bh, col(0.05f, 0.065f, 0.08f, 0.66f), 1f);
        float r = MathUtils.clamp(breath / 100f, 0f, 1f);
        InkUI.fillRound(b, 5f, bx + 12f, by + 10f, bw - 24f, 12f, col(0.12f, 0.15f, 0.18f, 0.85f), 1f);
        if (r > 0.003f) InkUI.fillRound(b, 5f, bx + 12f, by + 10f, Math.max(4f, (bw - 24f) * r), 12f,
                breath < 30f ? col(0.90f, 0.36f, 0.28f, 0.96f) : col(0.42f, 0.78f, 0.92f, 0.95f), 1f);
        String s = player.headInWater
                ? (breath <= 0f ? "溺水！快浮出水面换气 · 每秒 -2 血" : String.format(java.util.Locale.US, "氧气 %.1f 秒（头部入水）", breath * 0.1f))
                : String.format(java.util.Locale.US, "露出水面 · 回气 %.0f%%", breath);
        InkUI.drawText(b, Assets.body(14), s, bx + bw / 2f, by + 32f, breath <= 0f ? col(1f, 0.72f, 0.62f, 0.98f) : col(0.92f, 0.97f, 1f, 0.96f), 1f, Align.center);
    }

    private void spawnDrop(int id, int count, float x, float y, float z) {
        if (id == Blocks.AIR || count <= 0) return;
        for (int i = 0; i < drops.size; i++) {
            ItemDrop d = drops.get(i);
            if (d.alive && d.id == id && d.age < 8f && Math.abs(d.x - x) < 1.6f && Math.abs(d.y - y) < 1.6f && Math.abs(d.z - z) < 1.6f) {
                d.count += count; d.pickupDelay = Math.max(d.pickupDelay, 0.25f); return;
            }
        }
        double a = Math.random() * Math.PI * 2.0;
        float sp = 0.9f + (float) Math.random() * 1.3f;
        drops.add(new ItemDrop(id, count, x, y, z, (float) Math.cos(a) * sp, 2.6f + (float) Math.random() * 1.3f, (float) Math.sin(a) * sp));
        while (drops.size > 160) drops.removeIndex(0);
    }

    private void addPickupNotice(int id, int got) {
        if (got <= 0) return;
        if (pickupNotices.size > 0) {
            PickupNotice top = pickupNotices.get(0);
            if (top.id == id && top.life > 2.4f) {
                top.count += got;
                top.text = "拾取「" + defName(id) + "」×" + top.count;
                top.life = 3.6f;
                return;
            }
        }
        pickupNotices.insert(0, new PickupNotice(id, got, "拾取「" + defName(id) + "」×" + got));
        while (pickupNotices.size > 5) pickupNotices.pop();
    }

    private void updateDrops(float delta) {
        for (int i = pickupNotices.size - 1; i >= 0; i--) {
            PickupNotice n = pickupNotices.get(i);
            n.life -= delta;
            if (n.life <= 0f) pickupNotices.removeIndex(i);
        }
        if (drops.size == 0) return;
        float dt = Math.min(0.05f, delta);
        float px = player.pos.x, py = player.pos.y, pz = player.pos.z;
        for (int i = drops.size - 1; i >= 0; i--) {
            ItemDrop d = drops.get(i);
            d.age += dt;
            if (d.pickupDelay > 0f) d.pickupDelay -= dt;
            int bx = (int) Math.floor(d.x), bz = (int) Math.floor(d.z);
            boolean liquid = Blocks.isLiquid(world.getBlock(bx, (int) Math.floor(d.y + 0.12f), bz));
            if (liquid) {
                d.vy += 7.5f * dt;
                if (d.vy > 1.1f) d.vy = 1.1f;
                float fr = Math.max(0f, 1f - dt * 4.0f);
                d.vx *= fr; d.vz *= fr;
            } else {
                d.vy -= 17f * dt;
                float fr = Math.max(0f, 1f - dt * 6f);
                d.vx *= fr; d.vz *= fr;
                if (Math.abs(d.vx) < 0.01f) d.vx = 0f;
                if (Math.abs(d.vz) < 0.01f) d.vz = 0f;
            }
            int feetY = (int) Math.floor(d.y + 0.18f);
            float nx = d.x + d.vx * dt;
            if (!Blocks.isSolid(world.getBlock((int) Math.floor(nx), feetY, bz))) d.x = nx; else d.vx = 0f;
            float nz = d.z + d.vz * dt;
            if (!Blocks.isSolid(world.getBlock((int) Math.floor(d.x), feetY, (int) Math.floor(nz)))) d.z = nz; else d.vz = 0f;
            float ny = d.y + d.vy * dt;
            int nb = (int) Math.floor(ny + 0.02f);
            if (Blocks.isSolid(world.getBlock((int) Math.floor(d.x), nb, (int) Math.floor(d.z)))) {
                if (d.vy < 0f) { d.y = nb + 1.01f; d.vy = 0f; } else d.vy = 0f;
            } else if (d.vy < 0f) {
                int below = (int) Math.floor(d.y + 0.02f);
                if (Blocks.isSolid(world.getBlock((int) Math.floor(d.x), below, (int) Math.floor(d.z))) && ny < below + 1.01f) { d.y = below + 1.01f; d.vy = 0f; }
                else d.y = ny;
            } else d.y = ny;
            if (d.y < Chunk.MIN_Y - 4f) d.alive = false;
            // magnetize & collect
            float dx = px - d.x, dy = (py + 0.85f) - (d.y + 0.2f), dz = pz - d.z;
            float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d.pickupDelay <= 0f && dist < 3.4f && dist > 0.001f) {
                float pull = Math.min(1f, dt * (8.5f - Math.min(4f, dist)));
                d.x += dx * pull; d.y += dy * pull; d.z += dz * pull;
                d.vx = 0f; d.vy = 0f; d.vz = 0f;
                dx = px - d.x; dy = (py + 0.85f) - (d.y + 0.2f); dz = pz - d.z;
                dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            }
            if (d.pickupDelay <= 0f && dist < 0.95f) {
                int left = Crafting.give(hotbar, counts, durability, d.id, d.count);
                int got = d.count - left;
                if (got > 0) {
                    d.count = left;
                    addPickupNotice(d.id, got);
                    if (Assets.audio != null) Assets.audio.sfx("pickup", 1.0f + (float) Math.random() * 0.16f, 0.62f);
                    if (left <= 0) d.alive = false; else d.pickupDelay = 0.6f;
                }
            }
            if (d.alive && d.age > 0.2f) {
                for (int j = i - 1; j >= 0; j--) {
                    ItemDrop o = drops.get(j);
                    if (!o.alive || o.id != d.id) continue;
                    if (Math.abs(o.x - d.x) < 1.0f && Math.abs(o.y - d.y) < 1.0f && Math.abs(o.z - d.z) < 1.0f) {
                        o.count += d.count; d.alive = false; break;
                    }
                }
            }
            if (!d.alive) drops.removeIndex(i);
        }
    }

    private void drawDropsHud(Batch b, float W, float H) {
        float y = H - 86f;
        for (int i = 0; i < pickupNotices.size; i++) {
            PickupNotice n = pickupNotices.get(i);
            float a = MathUtils.clamp(n.life / 0.5f, 0f, 1f);
            float tw = InkUI.textWidth(Assets.body(16), n.text);
            float pw = tw + 46f, x = 18f;
            InkUI.fillRound(b, 12f, x, y - 16f, pw, 32f, col(0.05f, 0.065f, 0.07f, 0.68f * a), a);
            InkUI.fillRound(b, 4f, x + 10f, y - 5f, 10f, 10f, col(0.85f, 0.74f, 0.46f, 0.95f * a), a);
            InkUI.drawText(b, Assets.body(16), n.text, x + 26f, y, col(0.98f, 0.95f, 0.88f, a), a, Align.left);
            y -= 38f;
        }
        if (overlay != 0 || chatOpen || drops.size == 0) return;
        ItemDrop near = null; float best = 4.6f;
        for (int i = 0; i < drops.size; i++) {
            ItemDrop d = drops.get(i);
            if (!d.alive) continue;
            float dx = d.x - player.pos.x, dy = d.y - (player.pos.y + 0.9f), dz = d.z - player.pos.z;
            float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist < best) { best = dist; near = d; }
        }
        if (near == null) return;
        String s = "附近掉落物 · " + defName(near.id) + " ×" + near.count
                + String.format(java.util.Locale.US, " · %.1f 格 · 靠近自动拾取", best);
        float tw = InkUI.textWidth(Assets.body(15), s);
        float cx = W / 2f, cy = H / 2f + 76f;
        InkUI.fillRound(b, 14f, cx - tw / 2f - 20f, cy - 15f, tw + 40f, 30f, col(0.05f, 0.065f, 0.07f, 0.58f), 1f);
        InkUI.drawText(b, Assets.body(15), s, cx, cy, col(0.98f, 0.94f, 0.84f, 0.96f), 1f, Align.center);
    }

    private void drawVitals(Batch b, float W, float H) {
        float bw = 480f, bh = 100f, bx = W / 2f - bw / 2f, by = TouchControls.HOTBAR_Y + 68f;
        InkUI.fillRound(b, 12f, bx, by, bw, bh, col(0.05f, 0.065f, 0.07f, 0.68f), 1f);
        float barW = bw - 24f, barX = bx + 12f;
        // --- health row (top)
        float ratio = MathUtils.clamp(playerHp / 100f, 0f, 1f);
        Color hpCol = ratio > 0.5f ? col(0.66f, 0.82f, 0.62f, 0.95f) : (ratio > 0.25f ? col(0.93f, 0.74f, 0.36f, 0.95f) : col(0.88f, 0.34f, 0.28f, 0.95f));
        InkUI.fillRound(b, 6f, barX, by + 77f, barW, 17f, col(0.12f, 0.15f, 0.17f, 0.82f), 1f);
        if (ratio > 0.002f) InkUI.fillRound(b, 6f, barX, by + 77f, Math.max(4f, barW * ratio), 17f, hpCol, 1f);
        int hpInt = (int) Math.ceil(playerHp), arm = armorTotal();
        boolean shield = false;
        for (int i = 0; i < Crafting.INV_SIZE; i++) if (hotbar[i] == Blocks.SHIELD && (creative || counts[i] > 0)) { shield = true; break; }
        if (vitalsCache == null || vitalsHpKey != hpInt || vitalsArmorKey != arm || vitalsShieldKey != shield) {
            vitalsCache = "生命 " + hpInt + " / 100    护甲 " + arm + (shield ? " · 持盾" : "");
            vitalsW = InkUI.textWidth(Assets.body(14), vitalsCache);
            vitalsHpKey = hpInt; vitalsArmorKey = arm; vitalsShieldKey = shield;
        }
        InkUI.drawText(b, Assets.body(14), vitalsCache, bx + bw / 2f, by + 83f, col(0.98f, 0.97f, 0.92f, 0.97f), 1f, Align.center);
        // --- hunger row: 饱食度 0..20（熟食补充，充足时缓慢回血）
        int hq = Math.round(MathUtils.clamp(hunger, 0f, 20f));
        float hr = MathUtils.clamp(hunger / 20f, 0f, 1f);
        InkUI.fillRound(b, 5f, barX, by + 57f, barW, 13f, col(0.12f, 0.15f, 0.17f, 0.82f), 1f);
        if (hr > 0.002f) InkUI.fillRound(b, 5f, barX, by + 57f, Math.max(4f, barW * hr), 13f,
                hq >= 16 ? col(0.88f, 0.66f, 0.30f, 0.96f) : (hq > 0 ? col(0.80f, 0.52f, 0.26f, 0.94f) : col(0.82f, 0.32f, 0.24f, 0.95f)), 1f);
        if (vitalsHungerCache == null || vitalsHungerKey != hq) {
            vitalsHungerCache = "饱食 " + hq + " / 20 · " + (hq >= 16 ? "缓慢回血中" : (hq >= 6 ? "吃熟食补充" : "饥饿 · 快吃熟食"));
            vitalsHungerKey = hq;
        }
        InkUI.drawText(b, Assets.body(12), vitalsHungerCache, bx + bw / 2f, by + 61f, col(0.99f, 0.96f, 0.88f, 0.98f), 1f, Align.center);
        // --- stamina row: 体力值 0..100
        int sq = Math.round(MathUtils.clamp(stamina, 0f, 100f));
        float sr = MathUtils.clamp(stamina / 100f, 0f, 1f);
        InkUI.fillRound(b, 5f, barX, by + 39f, barW, 12f, col(0.12f, 0.15f, 0.17f, 0.82f), 1f);
        if (sr > 0.002f) InkUI.fillRound(b, 5f, barX, by + 39f, Math.max(4f, barW * sr), 12f,
                sq > 35 ? col(0.42f, 0.72f, 0.76f, 0.95f) : col(0.85f, 0.55f, 0.32f, 0.95f), 1f);
        if (vitalsStaminaCache == null || vitalsStaminaKey != sq) {
            vitalsStaminaCache = "体力 " + sq + " / 100" + (sq < 15 ? " · 歇息恢复中" : "");
            vitalsStaminaKey = sq;
        }
        InkUI.drawText(b, Assets.body(12), vitalsStaminaCache, bx + bw / 2f, by + 42.5f, col(0.97f, 0.98f, 0.96f, 0.97f), 1f, Align.center);
        // --- body-temperature row (bottom)
        float tr = MathUtils.clamp(bodyWarmth / 100f, 0f, 1f);
        Color tc;
        if (bodyWarmth < 18f) tc = col(0.44f, 0.66f, 0.96f, 0.96f);
        else if (bodyWarmth < 34f) tc = col(0.50f, 0.78f, 0.90f, 0.92f);
        else if (bodyWarmth > 82f) tc = col(0.96f, 0.40f, 0.24f, 0.96f);
        else if (bodyWarmth > 66f) tc = col(0.96f, 0.68f, 0.32f, 0.92f);
        else tc = col(0.58f, 0.80f, 0.64f, 0.92f);
        InkUI.fillRound(b, 5f, barX, by + 21f, barW, 12f, col(0.12f, 0.15f, 0.17f, 0.80f), 1f);
        if (tr > 0.002f) InkUI.fillRound(b, 5f, barX, by + 21f, Math.max(4f, barW * tr), 12f, tc, 1f);
        b.setColor(0.95f, 0.92f, 0.82f, 0.40f);
        b.draw(InkUI.whiteRegion, barX + barW * 0.18f, by + 19f, 1.5f, 16f);
        b.draw(InkUI.whiteRegion, barX + barW * 0.82f, by + 19f, 1.5f, 16f);
        b.setColor(1f, 1f, 1f, 1f);
        int bodyKey = Math.round(tempBodyC * 10f);
        if (tempLabelCache == null || tempLabelBodyKey != bodyKey || tempLabelHintKey != weatherHint) {
            tempLabelCache = String.format(java.util.Locale.US, "体温 %.1f°C · %s", bodyKey / 10f, weatherHint);
            tempLabelW = InkUI.textWidth(Assets.body(12), tempLabelCache);
            tempLabelBodyKey = bodyKey; tempLabelHintKey = weatherHint;
        }
        InkUI.drawText(b, Assets.body(12), tempLabelCache, bx + bw / 2f, by + 24.5f, col(0.99f, 0.975f, 0.93f, 0.99f), 1f, Align.center);
    }

    /** Ink-brush slash arc drawn across the screen while a weapon swing is in flight. */
    private void drawSlashHud(Batch b, float W, float H) {
        if (slashTimer <= 0f) return;
        float p = 1f - slashTimer / 0.44f;
        p = MathUtils.clamp(p, 0f, 1f);
        float a = (float) Math.sin(p * MathUtils.PI);
        if (a <= 0.02f) return;
        float cx = W / 2f, cy = H / 2f;
        float side = slashSide;
        // main brush body: a tapered ink crescent composed of overlapping soft strokes
        for (int i = 0; i < 34; i++) {
            float u = i / 33f;
            float angDeg = (-64f + 128f * u) * side;
            float ang = angDeg * MathUtils.degreesToRadians;
            float rad = 150f + 92f * (float) Math.sin(u * MathUtils.PI) + p * 16f;
            float px = cx + (float) Math.sin(ang) * rad;
            float py = cy - (float) Math.cos(ang) * rad * 0.86f + 22f;
            float size = 14f + 44f * (float) Math.sin(u * MathUtils.PI);
            float rot = angDeg + 90f * side;
            float al = a * (0.20f + 0.46f * (float) Math.sin(u * MathUtils.PI));
            b.setColor(0.035f, 0.04f, 0.045f, al);
            b.draw(InkUI.whiteRegion, px - size / 2f, py - size * 0.30f, size / 2f, size * 0.30f, size, size * 0.60f, 1f, 1f, rot);
            // pale ink halo just behind the core stroke
            b.setColor(0.35f, 0.37f, 0.38f, al * 0.42f);
            b.draw(InkUI.whiteRegion, px - size * 0.7f, py - size * 0.42f, size * 0.7f, size * 0.42f, size * 1.4f, size * 0.84f, 1f, 1f, rot);
        }
        // dry-brush flying-white streaks and droplets at the outer edge
        for (int i = 0; i < 14; i++) {
            float u = i / 13f;
            float angDeg = (-48f + 96f * u) * side;
            float ang = angDeg * MathUtils.degreesToRadians;
            float rad = 236f + 46f * u + p * 22f;
            float px = cx + (float) Math.sin(ang) * rad;
            float py = cy - (float) Math.cos(ang) * rad * 0.86f + 22f;
            float len = 30f + 62f * (1f - u);
            float rot = angDeg + 92f * side;
            b.setColor(0.03f, 0.035f, 0.04f, a * (0.26f + 0.34f * (1f - u)));
            b.draw(InkUI.whiteRegion, px - len / 2f, py - 2.0f, len / 2f, 2.0f, len, 4.0f, 1f, 1f, rot);
            if ((i & 1) == 0) {
                b.setColor(0.04f, 0.045f, 0.05f, a * 0.55f);
                b.draw(InkUI.whiteRegion, px + 18f, py + 10f, 4f, 4f, 5.5f + (i % 3) * 2.2f, 5.5f + (i % 3) * 2.2f, 1f, 1f, 0f);
            }
        }
        b.setColor(1f, 1f, 1f, 1f);
    }

    private void updateCircuit(float delta) {
        circuitTimer -= delta;
        circuitAccum += delta;
        if (circuitTimer <= 0f) {
            circuitTimer = 0.2f;
            if (!world.hasCircuitBlocks()) { circuitAccum = 0f; return; }
            float solveDelta = delta <= 0f ? 0.2f : Math.max(0.05f, Math.min(0.5f, circuitAccum));
            circuitAccum = 0f;
            java.util.ArrayList<float[]> ents = new java.util.ArrayList<float[]>();
            ents.add(new float[]{player.pos.x, player.pos.y + 0.4f, player.pos.z});
            for (int i = 0; i < mobs.size; i++) {
                Mob m = mobs.get(i);
                if (m.alive) ents.add(new float[]{m.x, m.y + 0.4f, m.z});
            }
            world.powerEntities = ents;
            world.recomputeCircuit(player.pos.x, player.pos.y, player.pos.z, solveDelta);
            processEmitterHits();
        }
    }

    /** Consumes shots fired by emitter blocks this circuit tick: ray-vs-mob hit, 10 damage, ink puff. */
    private void processEmitterHits() {
        float[] h;
        while ((h = world.emitterHits.poll()) != null) {
            if (h.length < 6) continue;
            float ox = h[0], oy = h[1], oz = h[2];
            float dx = h[3], dz = h[5];
            float len = (float) Math.hypot(dx, dz);
            if (len < 0.001f) continue;
            dx /= len; dz /= len;
            Mob target = null; float best = 15f;
            for (int i = 0; i < mobs.size; i++) {
                Mob m = mobs.get(i);
                if (!m.alive || m.isTown()) continue;
                float rx = m.x - ox, rz = m.z - oz;
                float along = rx * dx + rz * dz;
                if (along < 0.3f || along > 15f || along >= best) continue;
                float side = Math.abs(rx * -dz + rz * dx);
                float ry = (m.y + m.height() * 0.5f) - oy;
                if (side < Math.max(0.75f, m.radius() + 0.2f) && Math.abs(ry) < 1.6f) { best = along; target = m; }
            }
            if (target != null) {
                target.hp -= 10f;
                target.hurtFlash = 0.32f;
                target.aggro = true;
                Assets.renderer.particles().spawnBlockBreak(world, (int) Math.floor(target.x), (int) Math.floor(target.y + 0.6f), (int) Math.floor(target.z), Blocks.COPPER_WIRE, 7);
                if (target.hp <= 0f) target.alive = false;
            } else {
                int ex = (int) Math.floor(ox + dx * 5f), ey = (int) Math.floor(oy), ez = (int) Math.floor(oz + dz * 5f);
                if (world.getBlock(ex, ey, ez) == Blocks.AIR) Assets.renderer.particles().spawnPlacePuff(ex, ey, ez, Blocks.COPPER_WIRE);
            }
        }
    }

    private boolean tryAttackMob() {
        if (mobs.size == 0 || player.riding != null) return false;
        tmpEye.set(player.pos.x, player.pos.y + (player.sneaking ? 1.42f : Player.EYE), player.pos.z);
        // 安卓触屏长按/轻点以手指落点方向为准；电脑以准星方向为准 —— 共用后续全部伤害/横扫/耐久逻辑。
        if (touchAimActive) tmpDir.set(tapDirX, tapDirY, tapDirZ);
        else player.lookDir(tmpDir);
        ItemDef held = Blocks.item(hotbar[selected]);
        boolean sword = held != null && held.type == ItemDef.TOOL_SWORD;
        Mob target = null; float best = 4.9f;
        for (int i = 0; i < mobs.size; i++) {
            Mob m = mobs.get(i);
            if (!m.alive || m.isTown()) continue;
            float dx = m.x - tmpEye.x, dy = (m.y + m.height() * 0.55f) - tmpEye.y, dz = m.z - tmpEye.z;
            float along = dx * tmpDir.x + dy * tmpDir.y + dz * tmpDir.z;
            if (along < 0.3f || along > 4.9f) continue;
            float d2 = dx * dx + dy * dy + dz * dz - along * along;
            float rad = Math.max(0.88f, m.radius() + 0.35f);
            if (d2 < rad * rad && along < best) { best = along; target = m; }
        }
        // 1.9.4: 剑挥舞范围伤害 —— 以玩家前方水平扇形（约 160°）横扫范围内全部额外目标，不设上限
        Array<Mob> swept = null; int sweptCount = 0;
        if (sword) {
            float fx = tmpDir.x, fz = tmpDir.z;
            float fl = (float) Math.hypot(fx, fz);
            if (fl < 0.01f) {
                fx = -(float) Math.sin(player.yaw * MathUtils.degreesToRadians);
                fz = -(float) Math.cos(player.yaw * MathUtils.degreesToRadians);
                fl = 1f;
            }
            fx /= fl; fz /= fl;
            float tier = held.tier;
            float sweepRad = 3.0f + Math.max(0f, tier) * 0.12f;
            swept = sweepScratch;
            swept.clear();
            for (int i = 0; i < mobs.size; i++) {
                Mob m = mobs.get(i);
                if (!m.alive || m.isTown() || m == target) continue;
                float dx = m.x - player.pos.x, dz = m.z - player.pos.z;
                float hd = (float) Math.hypot(dx, dz);
                if (hd < 0.05f || hd > sweepRad + m.radius()) continue;
                if (Math.abs((m.y + 0.5f) - player.pos.y) > 2.6f) continue;
                float dot = (dx * fx + dz * fz) / hd;
                if (dot < 0.15f) continue;
                swept.add(m); sweptCount++;
            }
        }
        if (target == null && sweptCount == 0) return false;
        if (playerAttackCD > 0f) return true;
        if (!requireStamina(4f)) return true;
        playerAttackCD = sword ? 0.46f : (held != null && held.type == ItemDef.TOOL_AXE ? 0.68f : 0.48f);
        float dmg = 1.6f;
        if (held != null) {
            if (sword) dmg = held.damage;
            else if (held.isTool()) dmg = Math.max(1.6f, held.damage * 0.8f);
        }
        int hitCount = 0;
        if (target != null) {
            float kb = 0.85f;
            applyMobHit(target, dmg, tmpDir.x * kb, tmpDir.z * kb);
            if (target.hp <= 0f) onMobSlain(target);
            hitCount++;
        }
        float sweepDmg = Math.max(1.5f, dmg * 0.68f);
        for (int i = 0; i < sweptCount; i++) {
            Mob m = swept.get(i);
            if (m == null || !m.alive) continue;
            float dx = m.x - player.pos.x, dz = m.z - player.pos.z;
            float l = (float) Math.hypot(dx, dz);
            if (l < 0.01f) { dx = tmpDir.x; dz = tmpDir.z; l = 1f; }
            float kb = 0.55f;
            applyMobHit(m, sweepDmg, dx / l * kb, dz / l * kb);
            if (m.hp <= 0f) onMobSlain(m);
            hitCount++;
        }
        float power = sword ? MathUtils.clamp(held.damage / 7f, 0.45f, 1.35f) : 0.55f;
        if (hitCount > 1) power = Math.min(1.65f, power * 1.18f);
        doWeaponSlash(held, power);
        if (hitCount > 1) toast("剑势横扫 · 一剑命中 " + hitCount + " 个目标");
        if (!creative) damageHeldWeapon("剑身寸断 · 已从行囊中消失");
        return true;
    }

    /** Applies one melee/sweep hit: damage, hit flash, aggro, knockback and ink hit particles. */
    private void applyMobHit(Mob target, float dmg, float kbx, float kbz) {
        target.hp -= dmg;
        target.hurtFlash = 0.32f;
        target.aggro = true;
        target.x += kbx; target.z += kbz;
        Assets.renderer.particles().spawnBlockBreak(world, (int) Math.floor(target.x), (int) Math.floor(target.y + 0.6f), (int) Math.floor(target.z), Blocks.LOG, 5);
        if (Assets.audio != null) Assets.audio.sfx("break", 0.62f, 0.85f);
    }

    /** Handles kill rewards, MC-style item drops on the ground & death toast for one mob. */
    private void onMobSlain(Mob target) {
        if (target == null || !target.alive) return;
        target.alive = false;
        if (!creative) {
            String got;
            int type = target.type;
            float lx = target.x, ly = target.y + 0.45f, lz = target.z;
            if (type == Mob.GHOST) { spawnDrop(Blocks.SOUL_ORB, 1, lx, ly, lz); got = "魂晶 ×1"; }
            else if (type == Mob.BLACK_WARDEN || type == Mob.WHITE_WARDEN) { spawnDrop(Blocks.SOUL_ORB, 2, lx, ly, lz); got = "魂晶 ×2"; }
            else if (type == Mob.BULL_HEAD || type == Mob.HORSE_FACE) { spawnDrop(Blocks.SOUL_ORB, 2, lx, ly, lz); if (Math.random() < 0.4) spawnDrop(Blocks.BEAST_HIDE, 1, lx, ly, lz); got = "魂晶 ×2 · 兽皮(偶得)"; }
            else if (type == Mob.YAMA) { spawnDrop(Blocks.YAMA_SEAL, 1, lx, ly, lz); spawnDrop(Blocks.SOUL_ORB, 4, lx, ly, lz); got = "阎罗令 ×1 · 魂晶 ×4"; }
            else if (type == Mob.HEAVEN_SOLDIER) { spawnDrop(Blocks.IMMORTAL_ESSENCE, 1, lx, ly, lz); got = "仙魄 ×1"; }
            else if (type == Mob.HEAVEN_GENERAL) { spawnDrop(Blocks.IMMORTAL_ESSENCE, 2, lx, ly, lz); got = "仙魄 ×2"; }
            else if (type == Mob.IMMORTAL) { spawnDrop(Blocks.IMMORTAL_ESSENCE, 1, lx, ly, lz); got = "仙魄 ×1"; }
            else if (type == Mob.JADE_EMPEROR) { spawnDrop(Blocks.JADE_EDICT, 1, lx, ly, lz); spawnDrop(Blocks.IMMORTAL_ESSENCE, 5, lx, ly, lz); got = "玉帝法旨 ×1 · 仙魄 ×5"; }
            else if (type == Mob.TAISHANG_LAOJUN) { spawnDrop(Blocks.NINE_TURN_PILL, 2, lx, ly, lz); spawnDrop(Blocks.IMMORTAL_ESSENCE, 4, lx, ly, lz); got = "九转金丹 ×2 · 仙魄 ×4"; }
            else if (type == Mob.YUANSHI_TIANZUN) { spawnDrop(Blocks.HUNYUAN_ORB, 1, lx, ly, lz); spawnDrop(Blocks.IMMORTAL_ESSENCE, 6, lx, ly, lz); got = "混元珠 ×1 · 仙魄 ×6"; }
            else if (type == Mob.INK_GHOUL) { spawnDrop(Blocks.INK_CRYSTAL, 2, lx, ly, lz); spawnDrop(Blocks.COAL, 1, lx, ly, lz); got = "墨晶 ×2 · 煤炭 ×1"; }
            else if (type == Mob.BONE_FIEND) { spawnDrop(Blocks.BEAST_HIDE, 2, lx, ly, lz); spawnDrop(Blocks.CARBON, 1, lx, ly, lz); got = "兽皮 ×2 · 碳 ×1"; }
            else if (type == Mob.STONE_APE) { spawnDrop(Blocks.SILVER_ORE, 1, lx, ly, lz); spawnDrop(Blocks.BEAST_MEAT, 2, lx, ly, lz); got = "银矿 ×1 · 兽肉 ×2"; }
            else if (type == Mob.CRIMSON_FIEND) { spawnDrop(Blocks.CARBON, 2, lx, ly, lz); spawnDrop(Blocks.INK_CRYSTAL, 1, lx, ly, lz); got = "碳 ×2 · 墨晶 ×1"; }
            else if (type == Mob.WOLF) { spawnDrop(Blocks.INK_CRYSTAL, 1, lx, ly, lz); got = "墨晶 ×1"; }
            else if (type == Mob.BOAR) { spawnDrop(Blocks.BEAST_MEAT, 2, lx, ly, lz); spawnDrop(Blocks.BEAST_HIDE, 1, lx, ly, lz); got = "兽肉 ×2 · 兽皮 ×1"; }
            else if (type == Mob.HORSE || type == Mob.COW) { spawnDrop(Blocks.BEAST_HIDE, 2, lx, ly, lz); spawnDrop(Blocks.BEAST_MEAT, 2, lx, ly, lz); got = "兽皮 ×2 · 兽肉 ×2"; }
            else if (type == Mob.SHEEP) { spawnDrop(Blocks.BEAST_HIDE, 2, lx, ly, lz); spawnDrop(Blocks.BEAST_MEAT, 1, lx, ly, lz); spawnDrop(Blocks.WHITE_WOOL, 2, lx, ly, lz); got = "兽皮 ×2 · 兽肉 ×1 · 白羊毛 ×2"; }
            else if (type == Mob.PIG) { spawnDrop(Blocks.BEAST_MEAT, 2, lx, ly, lz); got = "兽肉 ×2"; }
            else if (type == Mob.DOG) { spawnDrop(Blocks.BEAST_HIDE, 1, lx, ly, lz); got = "兽皮 ×1"; }
            else if (type == Mob.CHICKEN || type == Mob.DUCK || type == Mob.SWALLOW) { spawnDrop(Blocks.BEAST_MEAT, 1, lx, ly, lz); got = "兽肉 ×1"; }
            else if (type == Mob.GOOSE) { spawnDrop(Blocks.BEAST_MEAT, 2, lx, ly, lz); got = "兽肉 ×2"; }
            else if (type == Mob.CARP || type == Mob.CRUCIAN || type == Mob.KOI) {
                int fn = 1 + (Math.random() < 0.35 ? 1 : 0);
                spawnDrop(Blocks.RAW_FISH, fn, lx, ly, lz);
                got = "生鱼 ×" + fn + "（可烤成烤鱼）";
            }
            else { spawnDrop(Blocks.BEAST_HIDE, 1, lx, ly, lz); spawnDrop(Blocks.BEAST_MEAT, 1, lx, ly, lz); got = "兽皮 ×1 · 兽肉 ×1"; }
            toast("狩猎「" + target.name() + "」 · 掉落 " + got + " · 靠近自动拾取");
        } else {
            toast("「" + target.name() + "」化作一缕墨烟");
        }
    }

    /** Weapon swing: ink-slash particles along the forward arc plus a hand-drawn HUD ink stroke. */
    private void doWeaponSlash(ItemDef held, float power) {
        handSwing = 1f;
        slashTimer = 0.44f;
        slashSide = (slashSeq++ & 1) == 0 ? 1 : -1;
        tmpEye.set(player.pos.x, player.pos.y + (player.sneaking ? 1.42f : Player.EYE), player.pos.z);
        player.lookDir(tmpDir);
        float hx = tmpDir.x, hz = tmpDir.z;
        float hl = (float) Math.hypot(hx, hz);
        if (hl < 0.01f) { hx = -(float) Math.sin(player.yaw * MathUtils.degreesToRadians); hz = -(float) Math.cos(player.yaw * MathUtils.degreesToRadians); hl = 1f; }
        hx /= hl; hz /= hl;
        Assets.renderer.particles().spawnInkSlash(player.pos.x + hx * 0.5f, player.pos.y + 1.25f, player.pos.z + hz * 0.5f, hx, hz, power);
        if (Assets.audio != null) Assets.audio.sfx("swing", 1.05f + (float) Math.random() * 0.12f, 0.55f);
    }

    // ====================================================================== 1.7.0 farming, light HUD, riding & smelting helpers
    private boolean plantOnFarmland(int cropBlock, int fx, int fy, int fz, int targetId) {
        if (cropBlock == 0) return false;
        if (targetId != Blocks.FARMLAND && targetId != Blocks.FARMLAND_MOIST) return false;
        if (world.getBlock(fx, fy + 1, fz) != Blocks.AIR) return false;
        if (!creative && counts[selected] <= 0) { toast("这一格已用尽 · 去收获作物或用种子合成补充"); placeCD = 0.25f; return true; }
        if (!world.setBlock(fx, fy + 1, fz, cropBlock, true)) return false;
        if (multiplayer && net.connected) net.sendBlock(fx, fy + 1, fz, cropBlock);
        if (!creative) {
            counts[selected]--;
            if (counts[selected] <= 0) { counts[selected] = 0; hotbar[selected] = Blocks.AIR; durability[selected] = 0; }
        }
        Assets.renderer.particles().spawnPlacePuff(fx, fy + 1, fz, cropBlock);
        if (Assets.audio != null) Assets.audio.sfx("place", 1.22f, 0.5f);
        handSwing = 1f;
        placeCD = 0.24f;
        toast("已播下「" + defName(cropBlock) + "」· 邻水湿润耕地长得更快，按 L 查看光照");
        return true;
    }

    /** Periodic 0.5s farm tick around the player: irrigate farmland near water and grow crops with enough light. */
    private void updateFarming(float delta) {
        farmTimer -= delta;
        if (farmTimer > 0f) return;
        farmTimer = 0.5f;
        int px = (int) Math.floor(player.pos.x), py = (int) Math.floor(player.pos.y), pz = (int) Math.floor(player.pos.z);
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                for (int dy = -2; dy <= 3; dy++) {
                    int x = px + dx, y = py + dy, z = pz + dz;
                    int id = world.getBlock(x, y, z);
                    if (id == Blocks.FARMLAND || id == Blocks.FARMLAND_MOIST) {
                        boolean water = false;
                        for (int wx = -4; wx <= 4 && !water; wx++) for (int wz = -4; wz <= 4 && !water; wz++) {
                            if (Math.abs(wx) + Math.abs(wz) > 6) continue;
                            int a = world.getBlock(x + wx, y, z + wz);
                            int b = world.getBlock(x + wx, y + 1, z + wz);
                            if (a == Blocks.WATER || b == Blocks.WATER) water = true;
                        }
                        int want = water ? Blocks.FARMLAND_MOIST : Blocks.FARMLAND;
                        if (want != id && world.setBlock(x, y, z, want, false)) {
                            if (multiplayer && net.connected) net.sendBlock(x, y, z, want);
                        }
                    } else if (isCropBlock(id)) {
                        int below = world.getBlock(x, y - 1, z);
                        if (below != Blocks.FARMLAND && below != Blocks.FARMLAND_MOIST) {
                            world.setBlock(x, y, z, Blocks.AIR, false);
                            continue;
                        }
                        int stage = (id - Blocks.WHEAT_0) % 3;
                        if (stage >= 2) continue;
                        if (inkrealm.world.Light.combined(world, x, y, z) < 6) continue;
                        long k = World.posKey(x, y, z);
                        float acc = cropGrowth.getOrDefault(k, 0f) + (below == Blocks.FARMLAND_MOIST ? 1f : 0.22f);
                        if (acc >= 8f) {
                            int next = id + 1;
                            if (world.setBlock(x, y, z, next, false)) {
                                if (multiplayer && net.connected) net.sendBlock(x, y, z, next);
                                cropGrowth.remove(k);
                                Assets.renderer.particles().spawnPlacePuff(x, y, z, next);
                            }
                        } else cropGrowth.put(k, acc);
                    }
                }
            }
        }
        if (cropGrowth.size() > 400) cropGrowth.clear();
    }

    /** Picks a horse (or mule-like steed) under the crosshair for mounting. */
    private Mob pickMount() {
        if (mobs.size == 0) return null;
        tmpEye.set(player.pos.x, player.pos.y + (player.sneaking ? 1.42f : Player.EYE), player.pos.z);
        player.lookDir(tmpDir);
        Mob best = null; float bestAlong = 5.4f;
        for (int i = 0; i < mobs.size; i++) {
            Mob m = mobs.get(i);
            if (!m.alive || m.type != Mob.HORSE) continue;
            float dx = m.x - tmpEye.x, dy = (m.y + 1.1f) - tmpEye.y, dz = m.z - tmpEye.z;
            float along = dx * tmpDir.x + dy * tmpDir.y + dz * tmpDir.z;
            if (along < 0.3f || along > 5.4f) continue;
            float d2 = dx * dx + dy * dy + dz * dz - along * along;
            if (d2 < 1.45f * 1.45f && along < bestAlong) { bestAlong = along; best = m; }
        }
        return best;
    }

    private void tryMount(Mob horse) {
        if (player.riding != null || horse == null) return;
        if (!creative) {
            if (counts[selected] <= 0) { toast("没有马鞍 · 用 4 张兽皮 + 1 块铁锭合成"); return; }
            counts[selected]--;
            if (counts[selected] <= 0) { counts[selected] = 0; hotbar[selected] = Blocks.AIR; durability[selected] = 0; }
        }
        player.riding = horse;
        horse.aggro = false; horse.tx = horse.x; horse.tz = horse.z;
        handSwing = 1f;
        if (Assets.audio != null) Assets.audio.sfx("place", 1.15f, 0.62f);
        toast("翻身上马 · W 前行 / 鼠标转向 / R 疾驰 / S 缓退 / 空格跃动 / Shift 下马");
    }

    /** Horseback control: mouse yaw steers, W/S drive forward/back, R gallops, Shift dismounts (saddle refunded). */
    private void updateRiding(float delta, float fwd, boolean jump, boolean descend, boolean sprint) {
        Mob h = player.riding;
        if (h == null || !h.alive) { player.riding = null; return; }
        if (descend) {
            player.riding = null;
            float rx = (float) Math.cos(player.yaw * MathUtils.degreesToRadians), rz = -(float) Math.sin(player.yaw * MathUtils.degreesToRadians);
            float ox = h.x + rx * 1.4f, oz = h.z + rz * 1.4f;
            int bx = (int) Math.floor(ox), bz = (int) Math.floor(oz), gy = (int) Math.floor(h.y);
            int ground = -1;
            for (int yy = gy + 1; yy >= gy - 5; yy--) if (Blocks.isSolid(world.getBlock(bx, yy, bz))) { ground = yy; break; }
            if (ground < 0) { ox = h.x; oz = h.z; ground = gy - 1; }
            player.pos.set(ox, Math.max(ground + 1f, h.y), oz);
            player.vel.set(0f, 0f, 0f);
            Crafting.give(hotbar, counts, durability, Blocks.SADDLE, 1);
            toast("翻身下马 · 马鞍已收回行囊");
            return;
        }
        float speed = fwd > 0.15f ? (sprint ? 10.5f : 7.0f) : (fwd < -0.15f ? -2.4f : 0f);
        float yr = player.yaw * MathUtils.degreesToRadians;
        h.yaw = player.yaw;
        if (Math.abs(speed) > 0.01f) {
            float vx = (float) -Math.sin(yr) * speed, vz = (float) -Math.cos(yr) * speed;
            moveMob(h, vx, vz, delta);
            h.walkPhase += delta * Math.abs(speed) * 2.2f;
            player.vel.set(vx, 0f, vz);
            if (jump && h.walkPhase % 6.283f < 0.5f) h.y += 0.0f;
            if (jump && h.hurtFlash <= 0f && (h.walkPhase % 2.0f) < 0.2f) {
                // gentle hopping flourish while galloping
                h.walkPhase += 0.01f;
            }
        } else {
            h.walkPhase += delta * 0.8f;
            player.vel.set(0f, 0f, 0f);
        }
        player.pos.set(h.x, h.y + 1.02f, h.z);
        player.onGround = true;
    }

    /** 1.7.0 L-key light panel: sky light, block light and combined level for the targeted block (or the player's feet). */
    private void drawLightHud(Batch b, float W, float H) {
        int tx, ty, tz;
        boolean looking = hit != null;
        if (looking) { tx = hit.x; ty = hit.y; tz = hit.z; }
        else { tx = (int) Math.floor(player.pos.x); ty = (int) Math.floor(player.pos.y); tz = (int) Math.floor(player.pos.z); }
        int skyL = inkrealm.world.Light.sky(world, tx, ty, tz);
        int blkL = inkrealm.world.Light.block(world, tx, ty, tz);
        int lv = Math.max(skyL, blkL);
        float w = 292f, h = 204f, x = W - w - 18f, y = H * 0.34f;
        InkUI.fillRound(b, 14f, x, y, w, h, col(0.045f, 0.06f, 0.065f, 0.76f), 1f);
        InkUI.fillRound(b, 4f, x + 14f, y + h - 38f, 6f, 22f, col(0.91f, 0.80f, 0.56f, 0.95f), 1f);
        InkUI.drawText(b, Assets.t24, "光 照 强 度", x + 28f, y + h - 27f, col(0.97f, 0.94f, 0.87f, 0.97f), 1f, Align.left);
        InkUI.drawText(b, Assets.body(14), (looking ? "注视方块  " : "立足之处  ") + tx + ", " + ty + ", " + tz, x + 16f, y + h - 62f, col(0.78f, 0.82f, 0.80f, 0.92f), 1f, Align.left);
        InkUI.drawText(b, Assets.body(16), "天空光   " + skyL + " / 15", x + 16f, y + h - 92f, col(0.95f, 0.88f, 0.62f, 0.96f), 1f, Align.left);
        InkUI.drawText(b, Assets.body(16), "方块光   " + blkL + " / 15", x + 16f, y + h - 118f, col(0.95f, 0.88f, 0.62f, 0.96f), 1f, Align.left);
        InkUI.drawText(b, Assets.body(16), "综合光   " + lv + " / 15  " + (lv >= 6 ? "· 作物可生长" : "· 作物停滞"), x + 16f, y + h - 144f,
                lv >= 6 ? col(0.74f, 0.92f, 0.72f, 0.98f) : col(0.96f, 0.66f, 0.56f, 0.98f), 1f, Align.left);
        float bx = x + 16f, by = y + 40f, bw = w - 32f, bh = 10f;
        InkUI.fillRound(b, 4f, bx, by, bw, bh, col(1f, 1f, 1f, 0.14f), 1f);
        InkUI.fillRound(b, 4f, bx, by, bw * MathUtils.clamp(lv / 15f, 0f, 1f), bh, col(0.94f, 0.82f, 0.52f, 0.95f), 1f);
        InkUI.fillRound(b, 2f, bx + bw * 6f / 15f - 1f, by - 3f, 2f, bh + 6f, col(1f, 1f, 1f, 0.72f), 1f);
        InkUI.drawText(b, Assets.body(12), "L 键关闭 · 白线为作物所需最低光照 6", x + 16f, y + 14f, col(0.72f, 0.76f, 0.74f, 0.82f), 1f, Align.left);
    }

    /** 1.10.14 地府 / 天庭的专属刷怪表与上限（始终敌对追击）。 */
    private void spawnRealmMob(float delta, int dim) {
        int cap = dim == RealmGen.DIM_UNDERWORLD ? 16 : 14;
        int alive = 0;
        for (int i = 0; i < mobs.size; i++) {
            Mob m = mobs.get(i);
            if (m.alive && (m.isUnderworldMob() || m.isHeavenMob()) && !m.isBoss()) alive++;
        }
        mobSpawnTimer -= delta;
        if (mobSpawnTimer > 0f || alive >= cap) return;
        mobSpawnTimer = 2.1f + (float) Math.random() * 2.3f;
        float ang = (float) (Math.random() * Math.PI * 2.0);
        float dist = 11f + (float) Math.random() * 10f;
        int bx = (int) Math.floor(player.pos.x + Math.cos(ang) * dist);
        int bz = (int) Math.floor(player.pos.z + Math.sin(ang) * dist);
        int h = RealmGen.heightAt(dim, bx, bz);
        if (h <= RealmGen.VOID_Y || h >= Chunk.MAX_Y - 6) return;
        int surf = world.getBlock(bx, h, bz);
        if (surf == Blocks.AIR || Blocks.isLiquid(surf) || Blocks.isLiquid(world.getBlock(bx, h + 1, bz))) return;
        int above = world.getBlock(bx, h + 1, bz);
        if (Blocks.isSolid(above)) return;
        int type;
        double r = Math.random();
        if (dim == RealmGen.DIM_UNDERWORLD) {
            if (r < 0.40) type = Mob.GHOST;
            else if (r < 0.60) type = Mob.BLACK_WARDEN;
            else if (r < 0.80) type = Mob.WHITE_WARDEN;
            else if (r < 0.91) type = Mob.BULL_HEAD;
            else type = Mob.HORSE_FACE;
        } else {
            if (r < 0.52) type = Mob.HEAVEN_SOLDIER;
            else if (r < 0.76) type = Mob.IMMORTAL;
            else type = Mob.HEAVEN_GENERAL;
        }
        Mob m = new Mob(type, bx + 0.5f, h + 1.02f, bz + 0.5f);
        m.id = nextMobId++;
        m.wanderTimer = 1f + (float) Math.random() * 2f;
        m.tx = player.pos.x; m.tz = player.pos.z;
        m.aggro = true;
        mobs.add(m);
    }

    /** 1.10.19: count living land creatures (everything except fish) so fish get their own separate cap. */
    private int countNonAquatic() {
        int n = 0;
        for (int i = 0; i < mobs.size; i++) {
            Mob m = mobs.get(i);
            if (m.alive && !m.isAquatic()) n++;
        }
        return n;
    }

    private int countAquatic() {
        int n = 0;
        for (int i = 0; i < mobs.size; i++) {
            Mob m = mobs.get(i);
            if (m.alive && m.isAquatic()) n++;
        }
        return n;
    }

    /** 1.10.19: spawn fish strictly inside 2-deep water columns — never on land. */
    private boolean spawnFishAt(int bx, int bz) {
        int th = world.generator.heightAt(bx, bz);
        int topStart = Math.min(Chunk.MAX_Y - 3, Math.max(th + 8, Math.max(WorldGen.SEA_LEVEL + 1, (int) Math.floor(player.pos.y) + 8)));
        int stopY = Math.max(Chunk.MIN_Y + 3, Math.min(th, WorldGen.SEA_LEVEL) + 1);
        for (int y = topStart; y >= stopY; y--) {
            int b = world.getBlock(bx, y, bz);
            if (b != Blocks.WATER) continue;
            // first WATER cell scanned from the top = water surface of this column
            int up = world.getBlock(bx, y + 1, bz);
            if (up != Blocks.AIR && up != Blocks.WATER) return false;
            if (Blocks.isSolid(up)) return false;
            if (world.getBlock(bx, y - 1, bz) != Blocks.WATER) return false; // need at least 2 water blocks for a fish
            double r = Math.random();
            int type = r < 0.50 ? Mob.CARP : (r < 0.82 ? Mob.CRUCIAN : Mob.KOI);
            Mob m = new Mob(type, bx + 0.5f, y - 0.80f, bz + 0.5f);
            m.id = nextMobId++;
            m.yaw = (float) (Math.random() * 360.0);
            m.wanderTimer = 1.2f + (float) Math.random() * 2.6f;
            m.tx = m.x; m.tz = m.z;
            mobs.add(m);
            return true;
        }
        return false;
    }

    private void maybeSpawnFish(float delta) {
        fishSpawnTimer -= delta;
        if (fishSpawnTimer > 0f) return;
        int fishCount = countAquatic();
        final int fishCap = 12;
        if (fishCount >= fishCap) { fishSpawnTimer = 1.8f; return; }
        fishSpawnTimer = 2.0f + (float) Math.random() * 2.8f;
        int spawned = 0;
        for (int attempt = 0; attempt < 7 && fishCount + spawned < fishCap; attempt++) {
            float ang = (float) (Math.random() * Math.PI * 2.0);
            float dist = 5f + (float) Math.random() * 16f;
            int bx = (int) Math.floor(player.pos.x + Math.cos(ang) * dist);
            int bz = (int) Math.floor(player.pos.z + Math.sin(ang) * dist);
            if (spawnFishAt(bx, bz)) spawned++;
        }
    }

    private void maybeSpawnMob(float delta) {
        int playerDim = currentDimension();
        if (playerDim != RealmGen.DIM_OVERWORLD) { spawnRealmMob(delta, playerDim); return; }
        maybeSpawnFish(delta);
        boolean nightNow = world.timeOfDay < 0.23f || world.timeOfDay > 0.78f;
        // 1.9.3 七月十五血月之夜：刷怪频率 ×3（间隔 /3、上限 ×3、敌对妖物概率 ×3）
        boolean bloodNight = sky.bloodMoon && nightNow;
        int mobCap = bloodNight ? 42 : 14;
        int landCount = countNonAquatic();
        mobSpawnTimer -= delta;
        if (mobSpawnTimer > 0f || landCount >= mobCap) return;
        mobSpawnTimer = (2.9f + (float) Math.random() * 3.6f) / (bloodNight ? 3f : 1f);
        float ang = (float) (Math.random() * Math.PI * 2.0);
        float dist = 12f + (float) Math.random() * 12f;
        int bx = (int) Math.floor(player.pos.x + Math.cos(ang) * dist);
        int bz = (int) Math.floor(player.pos.z + Math.sin(ang) * dist);
        int h = world.generator.heightAt(bx, bz);
        if (h <= Chunk.MIN_Y + 4 || h >= Chunk.MAX_Y - 12) return;
        // 1.10.19 陆生生物只在干燥陆地刷新：海平面以下、水面、水柱内一律不刷
        if (h < WorldGen.SEA_LEVEL) return;
        int surf = world.getBlock(bx, h, bz);
        if (surf == Blocks.AIR || Blocks.isLiquid(surf) || !Blocks.isSolid(surf)) return;
        int above = world.getBlock(bx, h + 1, bz);
        if (above != Blocks.AIR && (Blocks.isLiquid(above) || Blocks.isSolid(above))) return;
        if (Blocks.isLiquid(world.getBlock(bx, h + 2, bz))) return;
        boolean night = nightNow;
        int[] city = world.generator.cityNear(player.pos.x, player.pos.z, 62f);
        double r = Math.random();
        int type;
        int hostiles = 0;
        for (int mi = 0; mi < mobs.size; mi++) if (mobs.get(mi).isHostile()) hostiles++;
        boolean deep = player.pos.y < world.generator.heightAt((int) Math.floor(player.pos.x), (int) Math.floor(player.pos.z)) - 9;
        if (bloodNight) {
            // 血月：敌对生成概率 0.36×3 → 必出妖物（上限 8×3=24），优先高级妖物
            if (hostiles < 24) {
                double mr = Math.random();
                if (mr < 0.24) type = Mob.INK_GHOUL;
                else if (mr < 0.46) type = Mob.BONE_FIEND;
                else if (mr < 0.68) type = Mob.STONE_APE;
                else type = Mob.CRIMSON_FIEND;
            } else type = Mob.WOLF;
        } else if (city != null && !night) {
            if (r < 0.34) type = Mob.VILLAGER;
            else if (r < 0.50) type = Mob.MERCHANT;
            else if (r < 0.58) type = Mob.WORKER;
            else if (r < 0.66) type = Mob.HORSE;
            else if (r < 0.76) type = Mob.DOG;
            else if (r < 0.88) type = Mob.CHICKEN;
            else type = Mob.DUCK;
        } else if (city != null) {
            if (r < 0.25) type = Mob.VILLAGER;
            else if (r < 0.42) type = Mob.WORKER;
            else if (r < 0.62) type = Mob.DOG;
            else if (r < 0.80) type = Mob.WOLF;
            else type = Mob.BOAR;
        } else if (night || deep) {
            // 1.9.0: 夜晚与地下深处刷出更强的妖物（墨傀/白骨妖/山魈/赤魇）
            if (hostiles < 8 && r < (night ? 0.36 : 0.24)) {
                double mr = Math.random();
                if (mr < 0.30) type = Mob.INK_GHOUL;
                else if (mr < 0.55) type = Mob.BONE_FIEND;
                else if (mr < 0.75) type = Mob.STONE_APE;
                else type = Mob.CRIMSON_FIEND;
            } else if (r < 0.66) type = Mob.WOLF;
            else if (r < 0.86) type = Mob.BOAR;
            else if (r < 0.94) type = Mob.DEER;
            else type = Mob.HORSE;
        } else {
            if (r < 0.10) type = Mob.HORSE;
            else if (r < 0.21) type = Mob.SHEEP;
            else if (r < 0.32) type = Mob.PIG;
            else if (r < 0.42) type = Mob.COW;
            else if (r < 0.52) type = Mob.DOG;
            else if (r < 0.62) type = Mob.CHICKEN;
            else if (r < 0.72) type = Mob.DUCK;
            else if (r < 0.80) type = Mob.SWALLOW;
            else if (r < 0.88) type = Mob.GOOSE;
            else if (r < 0.95) type = Mob.DEER;
            else if (r < 0.98) type = Mob.BOAR;
            else type = Mob.WOLF;
        }
        Mob m = new Mob(type, bx + 0.5f, h + 1f, bz + 0.5f);
        m.id = nextMobId++;
        m.wanderTimer = 1.5f + (float) Math.random() * 3f;
        m.tx = m.x; m.tz = m.z;
        mobs.add(m);
    }

    private void workerGather(Mob w) {
        double r = Math.random();
        int id, n;
        if (r < 0.20) { id = Blocks.PLANKS; n = 3; }
        else if (r < 0.34) { id = Blocks.COAL; n = 2; }
        else if (r < 0.46) { id = Blocks.COPPER_INGOT; n = 2; }
        else if (r < 0.58) { id = Blocks.IRON_INGOT; n = 2; }
        else if (r < 0.70) { id = Blocks.SILVER; n = 3; }
        else if (r < 0.80) { id = Blocks.CARBON; n = 2; }
        else if (r < 0.88) { id = Blocks.GRAPHITE; n = 1; }
        else if (r < 0.95) { id = Blocks.EMERALD; n = 1; }
        else { id = Blocks.DIAMOND; n = 1; }
        int left = Crafting.give(hotbar, counts, durability, id, n);
        int got = n - left;
        if (got > 0) toast("工人携「" + defName(id) + "」×" + got + (left > 0 ? "（快捷栏已满）" : " 归来"));
        else toast("工人满载而归，但快捷栏已满");
    }

    private void updateMobs(float delta) {
        float px = player.pos.x, py = player.pos.y, pz = player.pos.z;
        boolean night = world.timeOfDay < 0.23f || world.timeOfDay > 0.78f;
        maybeSpawnMob(delta);
        // ---- 1.7.0 villager family life: pairs of adults inside a city raise children who grow up into villagers
        breedTimer -= delta;
        if (breedTimer <= 0f) {
            breedTimer = 3.0f;
            boolean dayNow = world.timeOfDay > 0.22f && world.timeOfDay < 0.80f;
            int[] cityB = world.generator.cityNear(px, pz, 62f);
            if (cityB != null && dayNow && countNonAquatic() < 20) {
                int adults = 0; Mob a = null, b = null;
                for (int i = 0; i < mobs.size; i++) {
                    Mob m = mobs.get(i);
                    if (m.type != Mob.VILLAGER || m.baby || !m.alive) continue;
                    adults++;
                    if (m.breedCD > 0f) continue;
                    if (a == null) a = m;
                    else if (b == null && Math.abs(m.x - a.x) < 8f && Math.abs(m.z - a.z) < 8f) { b = m; break; }
                }
                if (a != null && b != null && adults < 8) {
                    a.breedCD = 42f; b.breedCD = 42f;
                    Mob baby = new Mob(Mob.VILLAGER, (a.x + b.x) * 0.5f, Math.min(a.y, b.y), (a.z + b.z) * 0.5f);
                    baby.baby = true; baby.babyTimer = 40f; baby.id = nextMobId++;
                    baby.tx = baby.x; baby.tz = baby.z; baby.wanderTimer = 2f;
                    mobs.add(baby);
                    toast("古城添丁 · 村民诞下一名幼童（40 秒后长大成人）");
                }
            }
        }
        for (int i = mobs.size - 1; i >= 0; i--) {
            Mob m = mobs.get(i);
            if (!m.alive) { mobs.removeIndex(i); continue; }
            if (m.hurtFlash > 0f) m.hurtFlash -= delta;
            if (m.attackCD > 0f) m.attackCD -= delta;
            if (m.fleeTimer > 0f) m.fleeTimer -= delta;
            if (m.alertTimer > 0f) m.alertTimer -= delta;
            if (m == player.riding) { m.walkPhase += delta * 5f; continue; }
            if (m.breedCD > 0f) m.breedCD -= delta;
            if (m.baby) {
                m.babyTimer -= delta;
                if (m.babyTimer <= 0f) {
                    m.baby = false; m.maxHp = 30f; m.hp = 30f;
                    toast("幼童已长大成人 · 开始在城中帮忙营生");
                }
            }
            float dxp = px - m.x, dzp = pz - m.z, dyp = py - m.y;
            float dist = (float) Math.sqrt(dxp * dxp + dzp * dzp + dyp * dyp);
            boolean realmMob = m.isUnderworldMob() || m.isHeavenMob();
            float despawnDist = m.isAquatic() ? 44f : (m.hired ? 110f : (m.isBoss() ? 260f : (realmMob ? 110f : 70f)));
            if (dist > despawnDist || m.y < Chunk.MIN_Y - 2f) { mobs.removeIndex(i); continue; }
            // ---- 1.10.19 fish: three-axis swimming confined to water; suffocates when beached on land
            if (m.isAquatic()) {
                updateFish(m, delta);
                if (m.hp <= 0f && m.alive) { onMobSlain(m); mobs.removeIndex(i); }
                continue;
            }
            boolean mobInRealm = RealmGen.dimensionAt((int) Math.floor(m.x), (int) Math.floor(m.z)) != RealmGen.DIM_OVERWORLD;
            m.wanderTimer -= delta;

            // ---- hired worker: follows the player, catches up if left behind, collects every ~18s
            if (m.type == Mob.WORKER && m.hired) {
                if (dist > 46f && Math.abs(dyp) < 12f) {
                    double a = Math.random() * Math.PI * 2.0;
                    int bx = (int) Math.floor(px + Math.cos(a) * 2.5), bz = (int) Math.floor(pz + Math.sin(a) * 2.5);
                    int gy = (int) Math.floor(py);
                    for (int yy = gy + 2; yy >= gy - 5; yy--) {
                        if (Blocks.isSolid(world.getBlock(bx, yy, bz))) { m.x = bx + 0.5f; m.z = bz + 0.5f; m.y = yy + 1f; m.tx = m.x; m.tz = m.z; break; }
                    }
                } else if (dist > 4.2f) {
                    m.tx = px; m.tz = pz;
                    float sp = m.speed() * (dist > 13f ? 1.25f : 1.0f);
                    float dx = m.tx - m.x, dz = m.tz - m.z, tl = (float) Math.hypot(dx, dz);
                    if (tl > 0.3f) {
                        float vx = dx / tl * sp, vz = dz / tl * sp;
                        moveMob(m, vx, vz, delta);
                        m.yaw = turnTowardYaw(m.yaw, (float) Math.toDegrees(Math.atan2(-vx, -vz)), delta * 540f);
                        m.walkPhase += delta * sp * 2.6f;
                    }
                } else {
                    if (m.wanderTimer <= 0f && (float) Math.hypot(m.tx - m.x, m.tz - m.z) < 0.6f) {
                        m.wanderTimer = 2.4f + (float) Math.random() * 3f;
                        float a = (float) (Math.random() * Math.PI * 2.0), d = 1.2f + (float) Math.random() * 2.4f;
                        m.tx = px + (float) Math.cos(a) * d; m.tz = pz + (float) Math.sin(a) * d;
                    }
                    float dx = m.tx - m.x, dz = m.tz - m.z, tl = (float) Math.hypot(dx, dz);
                    if (tl > 0.25f) {
                        float vx = dx / tl * m.speed() * 0.4f, vz = dz / tl * m.speed() * 0.4f;
                        moveMob(m, vx, vz, delta);
                        m.yaw = turnTowardYaw(m.yaw, (float) Math.toDegrees(Math.atan2(-vx, -vz)), delta * 420f);
                        m.walkPhase += delta * 1.6f;
                    }
                }
                m.workTimer -= delta;
                if (m.workTimer <= 0f) {
                    m.workTimer = 17f + (float) Math.random() * 8f;
                    if (dist < 26f) workerGather(m);
                }
                continue;
            }

            boolean chasing = false, fleeing = false;
            float speed = m.speed() * 0.55f;
            float chaseRange = m.isBoss() ? 27f : (mobInRealm ? 22f : 15f);
            if (!creative && !m.isTown() && dist < chaseRange && Math.abs(dyp) < (mobInRealm ? 10f : 7f)) {
                if (m.isMonster() && (mobInRealm || night || m.aggro || dist < 12f)) chasing = true;
                else if (m.type == Mob.WOLF && (night || m.aggro)) chasing = true;
                else if (m.type == Mob.BOAR && (m.aggro || (night && dist < 9f))) chasing = true;
            }
            // ---- 1.9.1 Minecraft-like AI: passive animals panic when the player gets close or sprints at them
            if (!creative && !m.isHostile() && !m.isTown() && m.type != Mob.DOG && dist < (player.sprinting ? 6.0f : 4.0f) && Math.abs(dyp) < 5f) {
                m.fleeTimer = 2.8f;
                m.aggro = true;
            }
            if (m.fleeTimer > 0f && !m.isHostile() && !m.isTown()) fleeing = true;
            // ---- 1.9.1: dogs accompany nearby players (stay ~3 blocks behind, never block movement)
            boolean followMaster = m.type == Mob.DOG && !creative && dist < 18f && dist > 3.4f && !fleeing;
            // ---- 1.9.1: townsfolk rush toward the city center at night or when a monster is near
            boolean townEvade = false;
            float evadeDx = 0f, evadeDz = 0f;
            if (m.isTown() && !m.hired && !creative) {
                Mob threat = null; float best = 12f;
                for (int k = 0; k < mobs.size; k++) {
                    Mob o = mobs.get(k);
                    if (o.isHostile() && o.alive) {
                        float dd = (float) Math.hypot(o.x - m.x, o.z - m.z);
                        if (dd < best) { best = dd; threat = o; }
                    }
                }
                if (threat != null) {
                    float ax = m.x - threat.x, az = m.z - threat.z, al = Math.max(0.01f, (float) Math.hypot(ax, az));
                    evadeDx = ax / al; evadeDz = az / al; townEvade = true;
                } else if (night) {
                    int[] ct = world.generator.cityNear(m.x, m.z, 90f);
                    if (ct != null && Math.hypot(ct[0] - m.x, ct[1] - m.z) > 3.5) {
                        float ax = ct[0] - m.x, az = ct[1] - m.z, al = Math.max(0.01f, (float) Math.hypot(ax, az));
                        evadeDx = ax / al; evadeDz = az / al; townEvade = true;
                    }
                }
            }
            if (chasing) {
                m.aggro = true;
                // 1.9.1: pack alert — wolves call nearby wolves to hunt together
                if (m.type == Mob.WOLF && m.alertTimer <= 0f) {
                    m.alertTimer = 5f;
                    for (int k = 0; k < mobs.size; k++) {
                        Mob o = mobs.get(k);
                        if (o != m && o.type == Mob.WOLF && o.alive && Math.hypot(o.x - m.x, o.z - m.z) < 11f) o.aggro = true;
                    }
                }
                // 1.9.1: circle/strafe while closing in (more dynamic than walking straight at the player)
                float sideX = 0f, sideZ = 0f;
                if (dist > 2.6f && (m.isHostile() || m.type == Mob.WOLF)) {
                    float pl = Math.max(0.01f, (float) Math.hypot(dxp, dzp));
                    float nx = dxp / pl, nz = dzp / pl;
                    float sw = (float) Math.sin(elapsed * 0.9f + m.strafePhase) * Math.min(3.2f, dist * 0.45f);
                    sideX = -nz * sw; sideZ = nx * sw;
                    // wounded monsters briefly back off before lunging again
                    if (m.hp < m.maxHp * 0.35f && Math.sin(elapsed * 1.3f + m.strafePhase) > 0.55f) { sideX -= nx * 2.6f; sideZ -= nz * 2.6f; }
                }
                m.tx = px + sideX; m.tz = pz + sideZ;
                speed = m.speed() * (m.type == Mob.WOLF ? 1.02f : (m.isMonster() ? 1.0f : 0.94f));
                float reachM = m.isBoss() ? 3.5f : (m.isMonster() ? 2.1f : 1.85f);
                if (dist < reachM && Math.abs(dyp) < (m.isBoss() ? 3.4f : 2.4f) && m.attackCD <= 0f) {
                    m.attackCD = m.isBoss() ? 1.55f : (m.type == Mob.STONE_APE ? 1.6f : 1.25f);
                    if (m.attackDamage() > 0f) damagePlayer(m.attackDamage());
                }
                // 首领神罚：20 格内隔空降下劫火 / 天雷
                if (m.isBoss() && dist < 20f && dist > 2.4f && m.attackCD <= 0f) {
                    m.attackCD = 2.8f;
                    damagePlayer(m.attackDamage() * 0.72f);
                    int fx = (int) Math.floor(px), fy = (int) Math.floor(py + 1.0f), fz = (int) Math.floor(pz);
                    Assets.renderer.particles().spawnBlockBreak(world, fx, fy, fz, m.type == Mob.YAMA ? Blocks.HELL_FIRE : Blocks.GLOWSTONE, 12);
                    if (Assets.audio != null) Assets.audio.sfx("update", m.type == Mob.YAMA ? 0.62f : 1.28f, 0.42f);
                }
            } else if (fleeing) {
                float inv = 1f / Math.max(0.01f, (float) Math.sqrt(dxp * dxp + dzp * dzp));
                m.tx = m.x - dxp * inv * 7f; m.tz = m.z - dzp * inv * 7f;
                if (m.wanderTimer <= 0f) m.wanderTimer = 1.4f;
                speed = m.speed() * 1.3f;
            } else if (townEvade) {
                m.tx = m.x + evadeDx * 5f; m.tz = m.z + evadeDz * 5f;
                speed = m.speed() * 1.25f;
                if (m.wanderTimer <= 0f) m.wanderTimer = 1.0f;
            } else if (followMaster) {
                float ang = m.strafePhase + elapsed * 0.35f;
                m.tx = px + (float) Math.cos(ang) * 2.6f; m.tz = pz + (float) Math.sin(ang) * 2.6f;
                speed = m.speed() * 0.95f;
            } else if (m.wanderTimer <= 0f && (float) Math.hypot(m.tx - m.x, m.tz - m.z) < 0.7f) {
                m.wanderTimer = 2f + (float) Math.random() * 4f;
                float a = (float) (Math.random() * Math.PI * 2.0), d = 2f + (float) Math.random() * 6f;
                if (m.isTown()) d = 2f + (float) Math.random() * 4f;
                // grazing pause for farm animals (stand still 1-3s before picking a new spot)
                if (m.isFarm() && !m.isBird() && Math.random() < 0.28f) { m.tx = m.x; m.tz = m.z; m.wanderTimer = 3.5f; }
                else { m.tx = m.x + (float) Math.cos(a) * d; m.tz = m.z + (float) Math.sin(a) * d; }
                if (m.aggro && dist > 18f) m.aggro = false;
            }
            float dx = m.tx - m.x, dz = m.tz - m.z;
            float tl = (float) Math.hypot(dx, dz);
            if (tl > 0.25f) {
                float vx = dx / tl * speed, vz = dz / tl * speed;
                moveMob(m, vx, vz, delta);
                // 1.9.4: 行走时身体自动转向前进方向（平滑转身，配合渲染朝向修复不再倒着走）
                m.yaw = turnTowardYaw(m.yaw, (float) Math.toDegrees(Math.atan2(-vx, -vz)), delta * (m.isBird() ? 620f : 460f));
                m.walkPhase += delta * speed * 2.6f;
            } else {
                m.walkPhase += delta * 0.8f;
                // 1.9.4: 站立时自动转头看向靠近的玩家
                if (!m.isBird() && dist < 8f && Math.abs(dyp) < 4f) {
                    float ty = (float) Math.toDegrees(Math.atan2(-(px - m.x), -(pz - m.z)));
                    m.yaw = turnTowardYaw(m.yaw, ty, delta * 260f);
                }
            }
        }
    }

    /** 1.9.4: smoothly turns a creature's yaw toward the target direction by at most maxStep degrees. */
    private static float turnTowardYaw(float cur, float target, float maxStep) {
        float d = target - cur;
        while (d > 180f) d -= 360f;
        while (d < -180f) d += 360f;
        if (Math.abs(d) <= maxStep) return target;
        return cur + Math.signum(d) * maxStep;
    }

    /** Player body-temperature model: ambient climate + altitude/weather + nearby heat/cool blocks + gear. */
    private void updateTemperature(float delta) {
        if (delta <= 0f) return;
        // 1.10.14 地府/天庭为灵气护体位面：不受寒暑与天气影响
        if (RealmGen.dimensionAt((int) Math.floor(player.pos.x), (int) Math.floor(player.pos.z)) != RealmGen.DIM_OVERWORLD) {
            bodyWarmth += (50f - bodyWarmth) * Math.min(1f, delta * 2f);
            tempBodyC = 35.2f + bodyWarmth * 0.036f;
            tempState = 0; tempTick = 0f; tempWarnTimer = 0f;
            weatherHint = "灵气护体 · 寒暑不侵"; skyExposureTarget = 1f; envHeat = 0f; envCool = 0f;
            return;
        }
        boolean night = world.timeOfDay < 0.22f || world.timeOfDay > 0.80f;
        tempScanTimer -= delta;
        if (tempScanTimer <= 0f) {
            tempScanTimer = 0.25f;
            float heat = 0f, cool = 0f;
            int bx0 = (int) Math.floor(player.pos.x), by0 = (int) Math.floor(player.pos.y + 1f), bz0 = (int) Math.floor(player.pos.z);
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    for (int dy = -2; dy <= 3; dy++) {
                        int b = world.getBlock(bx0 + dx, by0 + dy, bz0 + dz);
                        if (b == Blocks.AIR) continue;
                        float d = (float) Math.sqrt(dx * dx + dy * dy * 1.6f + dz * dz);
                        if (b == Blocks.CAMPFIRE) {
                            heat += 11f / (1f + d * 0.42f);
                            if (Math.random() < 0.35) Assets.renderer.particles().spawnTorchFlame(bx0 + dx + 0.5f, by0 + dy + 0.85f, bz0 + dz + 0.5f);
                        }
                        else if (b == Blocks.LANTERN) heat += 2.6f / (1f + d * 0.35f);
                        else if (b == Blocks.TORCH) {
                            heat += 2.0f / (1f + d * 0.35f);
                            if (Math.random() < 0.16) Assets.renderer.particles().spawnTorchFlame(bx0 + dx + 0.5f, by0 + dy + 0.86f, bz0 + dz + 0.5f);
                        }
                        else if (b == Blocks.TUNGSTEN_BULB) heat += 3.4f / (1f + d * 0.35f);
                        else if (b == Blocks.ICE_BLOCK) cool += 11f / (1f + d * 0.42f);
                        else if (b == Blocks.WATER && d < 3.4f) cool += 2.4f / (1f + d * 0.25f);
                    }
                }
            }
            // 1.9.3: scan the whole column above the player's eyes to tell whether they are exposed to the sky.
            // The same result gives roof shade AND suppresses snow/rain screen overlay in caves and houses.
            int eyeY = (int) Math.floor(player.pos.y + (player.sneaking ? 1.42f : Player.EYE));
            boolean covered = player.headInWater;
            if (!covered) {
                for (int yy = eyeY + 1; yy < Chunk.MAX_Y; yy++) {
                    int b = world.getBlock(bx0, yy, bz0);
                    if (b != Blocks.AIR && !Blocks.isLiquid(b) && Blocks.isSolid(b)) { covered = true; break; }
                }
            }
            boolean shade = covered;
            skyExposureTarget = covered ? 0f : 1f;
            if (shade && sky.precip < 0.3f) cool += 3.2f;
            envHeat = Math.min(28f, heat);
            envCool = Math.min(28f, cool);
        }
        float amb = sky.temperature;
        amb -= Math.max(0f, player.pos.y - 34f) * 0.30f;
        String wt = worldTypeLower;
        if (wt.contains("snow")) amb -= 10f;
        else if (wt.contains("desert")) amb += 8f;
        if (night) amb -= 4f;
        amb -= sky.precip * 3.5f * skyExposureTarget;
        float target = 50f + (amb - 18f) * 1.25f + envHeat - envCool;
        boolean fur = false;
        for (int i = 0; i < armor.length; i++) if (armor[i] == Blocks.FUR_COAT) fur = true;
        if (fur) target += 12f;
        boolean umbrella = false;
        for (int i = 0; i < Crafting.INV_SIZE; i++) if (hotbar[i] == Blocks.BAMBOO_UMBRELLA && (creative || counts[i] > 0)) { umbrella = true; break; }
        if (umbrella && target > 54f) target -= 15f;
        target = MathUtils.clamp(target, 0f, 100f);
        bodyWarmth += (target - bodyWarmth) * Math.min(1f, delta * 0.11f);
        bodyWarmth = MathUtils.clamp(bodyWarmth, 0f, 100f);
        tempBodyC = 35.2f + bodyWarmth * 0.036f;
        int ns = bodyWarmth < 12f ? -1 : (bodyWarmth > 84f ? 1 : 0);
        if (tempState != 0 && ns == 0) {
            if (tempState == -1 && bodyWarmth <= 19f) ns = -1;
            else if (tempState == 1 && bodyWarmth >= 77f) ns = 1;
        }
        tempState = ns;
        if (tempState == -1) weatherHint = "严寒 · 靠近篝火/火把，穿兽皮大衣或到低处避寒";
        else if (tempState == 1) weatherHint = "酷暑 · 靠近冰块/水边，撑竹骨伞，喝冰镇凉茶";
        else weatherHint = target < 34f ? "偏凉" : (target > 68f ? "偏热" : "舒适");
        if (tempWarnTimer > 0f) tempWarnTimer -= delta;
        if (!creative) {
            if (tempState != 0) {
                tempTick += delta;
                // 1.9.1: 寒冷每 3 秒扣 1 点血，酷暑 2.6 秒扣 1.4 点血
                float interval = tempState == -1 ? 3.0f : 2.6f;
                if (tempTick >= interval) {
                    tempTick = 0f;
                    damagePlayer(tempState == -1 ? 1.0f : 1.4f);
                    if (tempWarnTimer <= 0f) { tempWarnTimer = 9f; toast((tempState == -1 ? "寒意渐重 · " : "暑气蒸腾 · ") + weatherHint); }
                }
            } else {
                tempTick = 0f;
                if (playerHp < 100f && bodyWarmth > 20f && bodyWarmth < 80f && hunger > 0f) playerHp = Math.min(100f, playerHp + delta * 0.15f);
            }
        }
    }

    /** 1.10.19 鱼类 AI：只在水中三轴游动、贴水层起伏；被冲上岸则扑腾并在约 2.4 秒后窒息而亡。 */
    private void updateFish(Mob m, float delta) {
        float cy = m.y + 0.35f;
        int cx = (int) Math.floor(m.x), cz = (int) Math.floor(m.z), ccy = (int) Math.floor(cy);
        boolean inWater = world.getBlock(cx, ccy, cz) == Blocks.WATER
                || world.getBlock(cx, (int) Math.floor(m.y + 0.60f), cz) == Blocks.WATER;
        if (!inWater) {
            m.airTime += delta;
            m.yVel -= 16f * delta;
            float ny = m.y + m.yVel * delta;
            int gy = (int) Math.floor(ny + 0.05f);
            if (m.yVel < 0f && Blocks.isSolid(world.getBlock(cx, gy, cz))) {
                ny = gy + 1.02f; m.yVel = 0f;
                if (m.airTime > 0.6f && Math.random() < delta * 3.0f) m.yVel = 2.8f + (float) Math.random() * 1.2f;
            }
            m.y = ny;
            m.yaw += delta * 140f;
            m.walkPhase += delta * 10f;
            if (m.airTime > 2.4f) m.hp -= delta * 4.5f;
            return;
        }
        m.airTime = 0f;
        int bottom = ccy, top = ccy;
        while (bottom > Chunk.MIN_Y + 2 && world.getBlock(cx, bottom - 1, cz) == Blocks.WATER) bottom--;
        while (top < Chunk.MAX_Y - 2 && world.getBlock(cx, top + 1, cz) == Blocks.WATER) top++;
        // gentle vertical bobbing confined inside the local water column
        float midCenter = (bottom + top + 1) * 0.5f;
        float amp = Math.min(0.65f, Math.max(0f, (top - bottom) * 0.22f));
        float wantCenter = midCenter + (float) Math.sin(m.walkPhase * 0.7f + m.id) * amp;
        if (wantCenter > top + 0.72f) wantCenter = top + 0.72f;
        if (wantCenter < bottom + 0.42f) wantCenter = bottom + 0.42f;
        float ny = m.y + (wantCenter - 0.35f - m.y) * Math.min(1f, delta * 1.6f);
        if (world.getBlock(cx, (int) Math.floor(ny + 0.35f), cz) == Blocks.WATER) m.y = ny;
        // wander targets constrained to water cells
        m.wanderTimer -= delta;
        float cx0 = m.x, cz0 = m.z;
        if (m.wanderTimer <= 0f || (float) Math.hypot(m.tx - cx0, m.tz - cz0) < 0.5f) {
            m.wanderTimer = 1.8f + (float) Math.random() * 2.8f;
            float a = (float) (Math.random() * Math.PI * 2.0), d = 1.4f + (float) Math.random() * 3.6f;
            float ntx = m.x + (float) Math.cos(a) * d, ntz = m.z + (float) Math.sin(a) * d;
            int tbx = (int) Math.floor(ntx), tbz = (int) Math.floor(ntz);
            int ty = (int) Math.floor(m.y + 0.35f);
            if (world.getBlock(tbx, ty, tbz) == Blocks.WATER) { m.tx = ntx; m.tz = ntz; }
            else {
                m.tx = m.x - (float) Math.cos(a) * 1.6f;
                m.tz = m.z - (float) Math.sin(a) * 1.6f;
            }
        }
        float dx = m.tx - m.x, dz = m.tz - m.z, tl = (float) Math.hypot(dx, dz);
        if (tl > 0.15f) {
            float sp = m.speed() * 0.72f;
            float vx = dx / tl * sp, vz = dz / tl * sp;
            float nx = m.x + vx * delta, nz = m.z + vz * delta;
            int fy = (int) Math.floor(m.y + 0.35f);
            if (world.getBlock((int) Math.floor(nx), fy, (int) Math.floor(nz)) == Blocks.WATER) {
                m.x = nx; m.z = nz;
                m.yaw = turnTowardYaw(m.yaw, (float) Math.toDegrees(Math.atan2(-vx, -vz)), delta * 260f);
                m.walkPhase += delta * sp * 2.2f;
            } else {
                m.tx = m.x; m.tz = m.z;
                m.wanderTimer = 0.4f + (float) Math.random() * 0.8f;
            }
        } else {
            m.walkPhase += delta * 0.9f;
        }
    }

    private void moveMob(Mob m, float vx, float vz, float dt) {
        float nx = m.x + vx * dt, nz = m.z + vz * dt;
        int fx = (int) Math.floor(nx), fz = (int) Math.floor(nz);
        int wallY = (int) Math.floor(m.y + 0.55f);
        // 1.10.19 陆生生物不进入水中：发现落脚点/胸口是水就折返另选方向
        if (!m.isAquatic()) {
            int feetY = (int) Math.floor(m.y + 0.2f);
            if (Blocks.isLiquid(world.getBlock(fx, feetY, fz)) || Blocks.isLiquid(world.getBlock(fx, feetY + 1, fz))) {
                m.tx = m.x; m.tz = m.z;
                m.wanderTimer = 0.5f + (float) Math.random() * 1.2f;
                return;
            }
        }
        int wall = world.getBlock(fx, wallY, fz);
        if (Blocks.isSolid(wall)) {
            // try stepping up one block; otherwise stay and pick a new direction
            int up = world.getBlock(fx, wallY + 1, fz);
            if (!Blocks.isSolid(up) && !Blocks.isSolid(world.getBlock(fx, wallY + 2, fz))) {
                // stepped terrain is handled by the ground scan below only when the wall is ≤1 high
                int gy2 = (int) Math.floor(m.y + 1.2f);
                for (int yy = gy2; yy >= gy2 - 2; yy--) {
                    if (Blocks.isSolid(world.getBlock(fx, yy, fz)) && !Blocks.isSolid(world.getBlock(fx, yy + 1, fz)) && !Blocks.isSolid(world.getBlock(fx, yy + 2, fz))) {
                        m.x = nx; m.z = nz;
                        m.y += Math.min(4.5f * dt, (yy + 1f) - m.y < 0f ? 0f : Math.min(4.5f * dt, (yy + 1f) - m.y));
                        return;
                    }
                }
            }
            // 1.9.5 AI: 撞到树干/墙角时沿空闲的一侧滑行绕开，不再原地发呆（工人跟随与动物游荡更顺畅）
            int cx = (int) Math.floor(m.x), cz = (int) Math.floor(m.z);
            boolean xFree = !Blocks.isSolid(world.getBlock(fx, wallY, cz)) && !Blocks.isSolid(world.getBlock(fx, wallY + 1, cz));
            boolean zFree = !Blocks.isSolid(world.getBlock(cx, wallY, fz)) && !Blocks.isSolid(world.getBlock(cx, wallY + 1, fz));
            if (xFree && zFree) {
                if (Math.abs(vx) >= Math.abs(vz)) nz = m.z; else nx = m.x;
            } else if (xFree) {
                nz = m.z;
            } else if (zFree) {
                nx = m.x;
            } else {
                m.tx = m.x; m.tz = m.z;
                m.wanderTimer = 0.3f + (float) Math.random() * 0.8f;
                return;
            }
            fx = (int) Math.floor(nx); fz = (int) Math.floor(nz);
        }
        // find the highest solid surface under the destination (up to 1.5 blocks above feet)
        int top = (int) Math.floor(m.y + 1.5f);
        int ground = -1;
        for (int yy = top; yy >= Math.max(0, top - 8); yy--) {
            if (Blocks.isSolid(world.getBlock(fx, yy, fz))) { ground = yy; break; }
        }
        if (ground < 0) {
            // walk off an edge and fall
            m.x = nx; m.z = nz; m.y -= 6.5f * dt;
            return;
        }
        float gy = ground + 1f;
        if (gy > m.y + 1.15f) { m.tx = m.x; m.tz = m.z; m.wanderTimer = 0.4f; return; }
        m.x = nx; m.z = nz;
        m.y += (gy - m.y) * Math.min(1f, dt * 12f);
    }

    private void handBobDecay(float delta) {
        movingAmt += (0f - movingAmt) * Math.min(1f, delta * 6f);
    }

    private void drawCrosshair(Batch b, float W, float H) {
        float cx = W / 2f, cy = H / 2f;
        boolean onBlock = hit != null;
        Color c = onBlock ? col(0.96f, 0.86f, 0.64f, 0.95f) : col(0.98f, 0.95f, 0.88f, 0.88f);
        float s = onBlock ? 6f : 5f, t = 2f;
        b.setColor(0.05f, 0.06f, 0.06f, 0.55f);
        b.draw(InkUI.whiteRegion, cx - s - 1f, cy - t / 2f - 1f, s * 2f + 2f, t + 2f);
        b.draw(InkUI.whiteRegion, cx - t / 2f - 1f, cy - s - 1f, t + 2f, s * 2f + 2f);
        b.setColor(c);
        b.draw(InkUI.whiteRegion, cx - s, cy - t / 2f, s * 2f, t);
        b.draw(InkUI.whiteRegion, cx - t / 2f, cy - s, t, s * 2f);
        b.setColor(1f, 1f, 1f, 1f);
    }

    private void drawMineProgress(Batch b, float W, float H) {
        float cx = W / 2f, cy = H / 2f - 22f;
        float bw = 74f, bh = 6f, p = MathUtils.clamp(mineProgress, 0f, 1f);
        b.setColor(0.04f, 0.05f, 0.055f, 0.72f);
        b.draw(InkUI.whiteRegion, cx - bw / 2f - 1.5f, cy - 1.5f, bw + 3f, bh + 3f);
        b.setColor(0.94f, 0.83f, 0.55f, 0.95f);
        b.draw(InkUI.whiteRegion, cx - bw / 2f, cy, bw * p, bh);
        b.setColor(1f, 1f, 1f, 1f);
    }

    private void drawHotbar(Batch b, float W, float H, float delta) {
        float slot = TouchControls.SLOT, gap = TouchControls.GAP, y0 = TouchControls.HOTBAR_Y;
        float hx = TouchControls.hotbarX(W);
        // selected slot indicator & name
        InkUI.fillRound(b, 14f, hx - 10f, y0 - 8f, TouchControls.HOTBAR_TOTAL + 20f, slot + 24f, col(0.04f, 0.055f, 0.06f, 0.42f), 1f);
        for (int i = 0; i < 9; i++) {
            boolean sel = i == selected;
            float sx = hx + i * (slot + gap);
            float sy = y0 + (sel ? 5f : 0f);
            if (sel) {
                InkUI.fillRound(b, 12f, sx - 3f, sy - 3f, slot + 6f, slot + 6f, col(0.95f, 0.86f, 0.64f, 0.95f), 1f);
            }
            InkUI.fillRound(b, 10f, sx, sy, slot, slot, col(0.065f, 0.085f, 0.09f, sel ? 0.78f : 0.56f), 1f);
            int id = hotbar[i];
            // 1.10.13: 生存模式下用完的槽位彻底清空（AIR），绝不绘制 0 个的残影。
            if (!creative && id != Blocks.AIR && counts[i] <= 0) { hotbar[i] = Blocks.AIR; counts[i] = 0; durability[i] = 0; id = Blocks.AIR; }
            if (id != Blocks.AIR) {
                BlockDef def = Blocks.def(id);
                if (def != null) {
                    b.setColor(1f, 1f, 1f, sel ? 1f : 0.88f);
                    b.draw(regionFor(def.topTile), sx + slot / 2f - 19f, sy + slot / 2f - 19f, 38f, 38f);
                    b.setColor(1f, 1f, 1f, 1f);
                }
            }
            InkUI.drawText(b, Assets.body(14), SLOT_LABELS[i], sx + 7f, sy + slot - 11f, col(0.92f, 0.88f, 0.78f, sel ? 0.92f : 0.6f), 1f, Align.left);
            if (!creative && id != Blocks.AIR) {
                int c = counts[i];
                if (c > 1) {
                    if (countLabels[i] == null || countLabelVals[i] != c) {
                        countLabelVals[i] = c;
                        countLabels[i] = Integer.toString(c);
                    }
                    InkUI.drawText(b, Assets.body(14), countLabels[i], sx + slot - 7f, sy + 11f, col(0.98f, 0.94f, 0.84f, 0.95f), 1f, Align.right);
                }
                // 1.10.13: 武器耐久条
                if (Crafting.isWeapon(id)) {
                    int max = Crafting.maxDurability(id);
                    int dv = durability[i] > 0 ? durability[i] : max;
                    float dr = max <= 0 ? 1f : MathUtils.clamp(dv / (float) max, 0f, 1f);
                    float bw = slot - 18f, bx = sx + 9f, by = sy + 5f;
                    b.setColor(0.03f, 0.04f, 0.045f, 0.85f);
                    b.draw(InkUI.whiteRegion, bx - 1f, by - 1f, bw + 2f, 5f);
                    b.setColor(dr > 0.5f ? 0.42f : (dr > 0.22f ? 0.92f : 0.90f), dr > 0.5f ? 0.84f : (dr > 0.22f ? 0.72f : 0.28f), dr > 0.5f ? 0.48f : 0.20f, 0.98f);
                    b.draw(InkUI.whiteRegion, bx, by, Math.max(1f, bw * dr), 3f);
                    b.setColor(1f, 1f, 1f, 1f);
                }
            }
        }
        int selId = hotbar[selected];
        float nameAlpha = MathUtils.clamp(blockNameToast / 0.5f, 0f, 1f);
        if (nameAlpha > 0f && selId != Blocks.AIR) {
            int dk = selId * 131 + (Crafting.isWeapon(selId) ? durability[selected] : 0);
            if (blockPillId != dk) {
                blockPillId = dk;
                BlockDef d = Blocks.def(selId);
                String nm = d == null ? "" : d.name + (d.modded ? " · 模组" : "");
                if (!creative && Crafting.isWeapon(selId)) {
                    int max = Crafting.maxDurability(selId);
                    nm += "  耐久 " + (durability[selected] > 0 ? durability[selected] : max) + "/" + max;
                }
                blockPillText = nm;
            }
            drawPillAlpha(b, blockPillText, W / 2f, y0 + slot + 34f, col(0.055f, 0.07f, 0.075f, 0.62f), nameAlpha);
        }
        // survival hint for hand when empty
        if (selId == Blocks.AIR) {
            InkUI.drawText(b, Assets.body(14), "空手 · 按 E 打开背包与合成（含 27 格背包）", W / 2f, y0 + slot + 22f, col(0.94f, 0.90f, 0.82f, 0.75f), 1f, Align.center);
        }
    }

    // ====================================================================== 1.3.0 experience HUD (mob hp / look block / fps)
    /** Projects every visible mob into HUD space and draws a compact name + health bar above its head. */
    private int barVisFrame = 0;

    private void drawMobHealth(Batch b, float W, float H) {
        if (mobs.size == 0) return;
        int barVisTick = (barVisFrame++ >> (mobileGpu ? 2 : 1));
        int vx = viewport.getScreenX(), vy = viewport.getScreenY();
        int vw = Math.max(1, viewport.getScreenWidth()), vh = Math.max(1, viewport.getScreenHeight());
        for (int i = 0; i < mobs.size; i++) {
            Mob m = mobs.get(i);
            if (!m.alive || m.hp <= 0f) continue;
            float topY = m.y + m.hoverOffset() + m.height() + 0.16f;
            float dx = m.x - cam.position.x, dy = topY - cam.position.y, dz = m.z - cam.position.z;
            float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist > 26f || dist < 0.6f) continue;
            float facing = dx * cam.direction.x + dy * cam.direction.y + dz * cam.direction.z;
            if (facing <= 0.35f) continue;
            // 1.9.10: the 12-step voxel line-of-sight test is only refreshed every 4 frames (2 on desktop);
            // at blood moon (42 mobs) this cuts ~500 getBlock ray steps/frame on phones with no visible lag.
            if (m.barVisTick != barVisTick) {
                m.barVisTick = barVisTick;
                m.barVis = mobVisible(m);
            }
            if (!m.barVis) continue;
            hudProj.set(m.x, topY, m.z);
            cam.project(hudProj, vx, vy, vw, vh);
            if (hudProj.z < -1f || hudProj.z > 1f) continue;
            float wx = (hudProj.x - vx) / vw * W;
            float wy = (hudProj.y - vy) / vh * H;
            if (wx < -70f || wx > W + 70f || wy < -30f || wy > H + 40f) continue;
            float alpha = MathUtils.clamp((26f - dist) / 5f, 0f, 1f);
            if (m.aggro) alpha = Math.min(1f, alpha + 0.25f);
            float ratio = MathUtils.clamp(m.hp / Math.max(1f, m.maxHp), 0f, 1f);
            float bw = 86f, bh = 9f;
            InkUI.fillRound(b, 6f, wx - bw / 2f - 2.5f, wy - 2.5f, bw + 5f, bh + 5f, col(0.035f, 0.05f, 0.055f, 0.72f), alpha);
            Color hpCol = ratio > 0.6f ? col(0.62f, 0.84f, 0.60f, 1f)
                    : (ratio > 0.3f ? col(0.93f, 0.73f, 0.38f, 1f) : col(0.90f, 0.38f, 0.31f, 1f));
            if (ratio > 0.015f) InkUI.fillRound(b, 4f, wx - bw / 2f, wy, Math.max(4f, bw * ratio), bh, hpCol, alpha);
            int hpInt = (int) Math.ceil(m.hp), maxInt = (int) m.maxHp;
            if (m.hudLabel == null || m.hudLabelHp != hpInt || m.hudLabelMax != maxInt || m.hudLabelAggro != m.aggro || m.hudLabelBaby != m.baby) {
                m.hudLabel = m.name() + "  " + hpInt + "/" + maxInt + (m.aggro ? "  · 攻击" : "");
                m.hudLabelW = InkUI.textWidth(Assets.body(14), m.hudLabel);
                m.hudLabelHp = hpInt; m.hudLabelMax = maxInt; m.hudLabelAggro = m.aggro; m.hudLabelBaby = m.baby;
            }
            String label = m.hudLabel;
            float tw = m.hudLabelW;
            InkUI.fillRound(b, 9f, wx - tw / 2f - 9f, wy + bh + 5f, tw + 18f, 22f, col(0.035f, 0.05f, 0.055f, 0.64f), alpha);
            InkUI.drawText(b, Assets.body(14), label, wx, wy + bh + 16f, col(0.98f, 0.95f, 0.88f, 1f), alpha, Align.center);
        }
    }

    /** Cheap voxel line-of-sight test so health bars never shine through walls or tree canopies. */
    private boolean mobVisible(Mob m) {
        float x0 = cam.position.x, y0 = cam.position.y, z0 = cam.position.z;
        float dx = m.x - x0, dy = (m.y + 0.7f) - y0, dz = m.z - z0;
        for (int s = 2; s < 14; s++) {
            float t = s / 14f;
            int bx = MathUtils.floor(x0 + dx * t), by = MathUtils.floor(y0 + dy * t), bz = MathUtils.floor(z0 + dz * t);
            int id = world.getBlock(bx, by, bz);
            if (id == Blocks.AIR) continue;
            BlockDef d = Blocks.def(id);
            if (d != null && d.solid && !d.liquid) return false;
        }
        return true;
    }

    /** 1.9.6: cheap state hash for look-pill hints (battery %, facing, threshold); avoids rebuilding the string each frame. */
    private int lookAuxKey(int id, int x, int y, int z) {
        if (id == Blocks.BATTERY) return (int) Math.floor(world.batteryCharge.getOrDefault(World.posKey(x, y, z), 320f));
        if (id == Blocks.THRESHOLD) return world.threatLevelAt(x, y, z);
        if (id == Blocks.DELAY_BLOCK || id == Blocks.PISTON || id == Blocks.EMITTER || id == Blocks.INFRARED || id == Blocks.ELECTRIC_MOTOR) return world.facingAt(x, y, z);
        return 0;
    }

    /** Persistent "what am I looking at" pill below the top bar: block name, interaction hint and distance. */
    private void drawLookInfo(Batch b, float W, float H) {
        if (hit == null) return;
        int id = world.getBlock(hit.x, hit.y, hit.z);
        if (id == Blocks.AIR) return;
        BlockDef d = Blocks.def(id);
        if (d == null) return;
        float dx = hit.x + 0.5f - cam.position.x, dy = hit.y + 0.5f - cam.position.y, dz = hit.z + 0.5f - cam.position.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        int d10 = (int) (dist * 10f + 0.5f);
        int aux = lookAuxKey(id, hit.x, hit.y, hit.z);
        if (lookLabelCache == null || lookKeyId != id || lookKeyX != hit.x || lookKeyY != hit.y || lookKeyZ != hit.z || lookKeyD10 != d10 || lookKeyAux != aux) {
            String hint = lookHint(id, hit.x, hit.y, hit.z);
            String mineHint;
            int ht = Blocks.harvestTier(id);
            if (Blocks.harvestTool(id) == Blocks.HARVEST_PICK) mineHint = "  ·  需 " + Blocks.toolTierName(ht) + " 开采";
            else mineHint = "  ·  徒手/任意工具可采";
            lookLabelCache = d.name + (d.modded ? " · 模组" : "") + mineHint + hint
                    + String.format(java.util.Locale.US, "  ·  %.1f 格", d10 / 10f);
            lookLabelW = InkUI.textWidth(Assets.body(16), lookLabelCache);
            lookKeyId = id; lookKeyX = hit.x; lookKeyY = hit.y; lookKeyZ = hit.z; lookKeyD10 = d10; lookKeyAux = aux;
        }
        String label = lookLabelCache;
        float tw = lookLabelW;
        float cx = W / 2f, cy = H - 72f;
        InkUI.fillRound(b, 14f, cx - tw / 2f - 24f, cy - 17f, tw + 48f, 34f, col(0.045f, 0.06f, 0.065f, 0.56f), 1f);
        InkUI.fillRound(b, 4f, cx - tw / 2f - 9f, cy - 4f, 8f, 8f, col(0.91f, 0.80f, 0.56f, 0.95f), 1f);
        InkUI.drawText(b, Assets.body(16), label, cx + 4f, cy, col(0.97f, 0.94f, 0.87f, 0.95f), 1f, Align.center);

        // ---- large / small signboards: show their carved text right under the block name
        if (id == Blocks.SIGN_LARGE || id == Blocks.SIGN_SMALL) {
            String txt = world.signAt(hit.x, hit.y, hit.z);
            boolean hasText = txt != null && !txt.isEmpty();
            boolean big = id == Blocks.SIGN_LARGE;
            if (lookSignShown == null || lookSignId != id || !sameStr(txt, lookSignSrc)) {
                lookSignShown = hasText ? (txt.length() > 16 ? txt.substring(0, 16) + "…" : txt) : "（空告示牌 · 右键题字）";
                lookSignW = InkUI.textWidth(big ? Assets.t24 : Assets.body(16), lookSignShown);
                lookSignSrc = txt; lookSignId = id;
            }
            String shown = lookSignShown;
            com.badlogic.gdx.graphics.g2d.BitmapFont f = big ? Assets.t24 : Assets.body(16);
            float sw = lookSignW;
            float bw = Math.min(W - 80f, sw + 64f);
            float sy = cy - (big ? 76f : 58f);
            float bh = big ? 56f : 38f;
            InkUI.fillRound(b, 14f, cx - bw / 2f, sy - bh / 2f, bw, bh, col(0.045f, 0.06f, 0.065f, hasText ? 0.80f : 0.54f), 1f);
            InkUI.fillRound(b, 3f, cx - bw / 2f + 10f, sy - bh / 2f + 7f, bw - 20f, bh - 14f, col(0.93f, 0.88f, 0.74f, hasText ? 0.92f : 0.62f), 1f);
            InkUI.drawText(b, f, shown, cx, sy, col(0.06f, 0.065f, 0.07f, hasText ? 0.96f : 0.62f), 1f, Align.center);
        }
    }

    private String lookHint(int id, int x, int y, int z) {
        if (id == Blocks.BLADE_SWITCH || id == Blocks.BLADE_SWITCH_ON) return "  ·  右键扳动";
        if (id == Blocks.BATTERY) return String.format(java.util.Locale.US, "  ·  电量 %.0f/1000  ·  右键查看", world.batteryCharge.getOrDefault(World.posKey(x, y, z), 320f));
        if (id == Blocks.HAND_CRANK) return "  ·  右键手摇发电";
        if (id == Blocks.SOLAR_PANEL) return "  ·  白昼发电 3.2/s";
        if (id == Blocks.WATER_WHEEL) return "  ·  邻水发电 5.0/s";
        if (id == Blocks.THRESHOLD) return "  ·  阈值≥" + world.threatLevelAt(x, y, z) + "  ·  右键调阈值";
        if (id == Blocks.DELAY_BLOCK) return "  ·  延迟 1.2s  ·  右键转向（当前 " + facingName(world.facingAt(x, y, z)) + "）";
        if (id == Blocks.PISTON) return "  ·  活塞  ·  右键转向（当前 " + facingName(world.facingAt(x, y, z)) + "）";
        if (id == Blocks.EMITTER) return "  ·  发射器  ·  右键转向（当前 " + facingName(world.facingAt(x, y, z)) + "）";
        if (id == Blocks.INFRARED) return "  ·  红外感应  ·  右键转向（当前 " + facingName(world.facingAt(x, y, z)) + "）";
        if (id == Blocks.SIGN_LARGE) return "  ·  大字告示牌  ·  右键题字";
        if (id == Blocks.SIGN_SMALL) return "  ·  小字告示牌  ·  右键题字";
        if (id == Blocks.CAMPFIRE) return "  ·  取暖热源";
        if (id == Blocks.ICE_BLOCK) return "  ·  消暑冷源";
        if (id == Blocks.PRESSURE_PLATE) return "  ·  踩踏输出信号";
        if (id == Blocks.SIGNAL_LAMP) return "  ·  通电点亮";
        if (id == Blocks.FURNACE) return "  ·  熔炉  ·  右键开炉冶炼（矿石 + 燃料 → 金属锭）";
        if (id == Blocks.ELECTRIC_MOTOR) return "  ·  电动马达  ·  通电后向前方输出脉冲电流  ·  右键转向（当前 " + facingName(world.facingAt(x, y, z)) + "）";
        if (id == Blocks.FARMLAND) return "  ·  干耕地  ·  4 格内有水即转湿润  ·  可播种";
        if (id == Blocks.FARMLAND_MOIST) return "  ·  湿润耕地  ·  作物生长更快  ·  可播种";
        if (isCropBlock(id)) {
            int st = (id - Blocks.WHEAT_0) % 3;
            return "  ·  " + (st == 2 ? "已成熟 · 左键收获" : "生长中（第 " + (st + 1) + "/3 阶段，需综合光 ≥ 6）");
        }
        return "";
    }

    /** Top-right FPS badge (follows the 显示帧率 toggle in settings). */
    private void drawFpsBadge(Batch b, float W, float H) {
        // 1.9.8: cache the badge string + measured width; previously built "NN FPS" and ran glyph measurement every frame.
        if (fpsTextCache == null || fpsTextVal != smoothFps) {
            fpsTextVal = smoothFps;
            fpsTextCache = smoothFps + " FPS";
            fpsTextW = InkUI.textWidth(Assets.body(15), fpsTextCache);
        }
        String txt = fpsTextCache;
        float tw = fpsTextW;
        float x = W - 16f - tw - 24f;
        InkUI.fillRound(b, 9f, x, H - 44f, tw + 24f, 30f, col(0.05f, 0.065f, 0.07f, 0.46f), 1f);
        Color c = smoothFps >= 50 ? col(0.82f, 0.93f, 0.82f, 0.95f)
                : (smoothFps >= 28 ? col(0.98f, 0.88f, 0.60f, 0.98f) : col(0.98f, 0.56f, 0.46f, 1f));
        InkUI.drawText(b, Assets.body(15), txt, x + 12f, H - 29f, c, 1f, Align.left);
    }

    /** 1.9.1: 新手教程卡片 + 电脑端常驻按键提示。 */
    private void drawTutorialAndHints(Batch b, float W, float H) {
        float t = elapsed;
        if (!mobile) {
            String keys = "WASD 移动 · Shift 潜行 · Ctrl/R 疾跑 · 空格 跳/飞升 · E 背包 · 左键 挖/攻 · 右键 放/用 · T 聊天/指令 · F5 视角 · L 光照 · F1 调试 · Esc 菜单";
            InkUI.drawText(b, Assets.body(13), keys, 18f, H - 60f, col(0.96f, 0.93f, 0.85f, 0.78f), 1f, Align.left);
        }
        if (t < 44f) {
            float a = MathUtils.clamp((44f - t) / 5f, 0f, 1f);
            float pw = Math.min(470f, W - 36f), ph = mobile ? 158f : 178f, px = 16f, py = H - 82f - ph;
            InkUI.fillRound(b, 14f, px, py, pw, ph, col(0.045f, 0.06f, 0.065f, 0.80f * a), 1f);
            InkUI.fillRound(b, 4f, px + 12f, py + ph - 30f, 6f, 18f, col(0.91f, 0.80f, 0.56f, 0.95f * a), 1f);
            InkUI.drawText(b, Assets.t24, "新手教程 · 山河初行", px + 26f, py + ph - 24f, col(0.97f, 0.94f, 0.86f, a), 1f, Align.left);
            String[] tips = mobile ? TIPS_MOBILE : TIPS_DESKTOP;
            for (int i = 0; i < tips.length; i++) {
                InkUI.drawText(b, Assets.body(14), tips[i], px + 18f, py + ph - 58f - i * 27f, col(0.90f, 0.90f, 0.86f, 0.92f * a), 1f, Align.left);
            }
        }
    }

    private void drawTopInfo(Batch b, float W, float H) {
        int minute = clockMinuteNow();
        String sname = multiplayer ? (net.serverName == null ? meta.name : net.serverName) : meta.name;
        int rt = game.settings.rtMode;
        int mp = multiplayer ? 1 : 0, cr = creative ? 1 : 0;
        int dim = currentDimension();
        if (topLineCache == null || minute != topMinute || sky.season != topSeason || sky.month != topMonth || sky.dayOfMonth != topDay
                || sky.temperature != topTempKey || rt != topRt || cr != topCreative || mp != topMulti || dim != topDim
                || !sameStr(sky.weatherName, topWeather) || !sameStr(sky.moonName, topMoon) || !sameStr(sky.seasonName, topSeasonName) || !sameStr(sname, topName)) {
            String head = (multiplayer ? "联机 · " + (net.serverName == null ? meta.name : net.serverName) : "卷宗 · " + meta.name) + "  ·  " + (creative ? "创造" : "生存");
            String realmPart;
            if (dim == RealmGen.DIM_UNDERWORLD) realmPart = "  ·  幽冥地府 · 赤霄熔岩 · 鬼差索命";
            else if (dim == RealmGen.DIM_HEAVEN) realmPart = "  ·  九霄天庭 · 金霞云海 · 群仙怀恶";
            else realmPart = "  ·  " + sky.seasonName + "季 " + sky.month + "月" + sky.dayOfMonth + "日  " + clockText()
                    + "  ·  " + sky.weatherName + " " + sky.temperature + "°C"
                    + "  ·  " + sky.moonName;
            topLineCache = head + realmPart
                    + "  ·  " + (rt == 2 ? "光追·极致" : (rt == 1 ? "光追·标准" : "光追·关闭"));
            topLineW = InkUI.textWidth(Assets.body(16), topLineCache);
            topMinute = minute; topSeason = sky.season; topMonth = sky.month; topDay = sky.dayOfMonth;
            topTempKey = sky.temperature; topRt = rt; topCreative = cr; topMulti = mp; topDim = dim;
            topWeather = sky.weatherName; topMoon = sky.moonName; topSeasonName = sky.seasonName; topName = sname;
        }
        String line = topLineCache;
        float tw = topLineW;
        InkUI.fillRound(b, 10f, 16f, H - 44f, tw + 26f, 30f, col(0.05f, 0.065f, 0.07f, 0.42f), 1f);
        InkUI.drawText(b, Assets.body(16), line, 29f, H - 29f, col(0.95f, 0.92f, 0.85f, 0.92f), 1f, Align.left);
    }

    /** 1.10.20 benchmark harness: only active when INKREALM_BENCH / -Dinkrealm.bench is set. */
    private void benchTick(float delta) {
        if (benchDone) return;
        if (!benchParsed) {
            benchParsed = true;
            String cfg = System.getProperty("inkrealm.bench");
            if (cfg == null || cfg.trim().isEmpty()) cfg = System.getenv("INKREALM_BENCH");
            if (cfg != null && !cfg.trim().isEmpty()) {
                try {
                    String[] ps = cfg.trim().split(",");
                    if (ps.length >= 2) { benchWarm = Float.parseFloat(ps[0].trim()); benchRun = Float.parseFloat(ps[1].trim()); }
                    else { benchWarm = 2f; benchRun = Float.parseFloat(ps[0].trim()); }
                    if (benchWarm < 0f) benchWarm = 0f;
                    if (benchRun < 0.5f) benchRun = 0.5f;
                    benchEnabled = true;
                    System.out.println("[InkRealm] BENCH cfg=" + cfg + " warm=" + benchWarm + " run=" + benchRun);
                } catch (Throwable ignored) { benchEnabled = false; }
            }
        }
        if (!benchEnabled) return;
        // Only count frames where the world is actually being rendered & simulated.
        if (overlay != 0 || chatOpen || signOpen || leftToMenu) return;
        benchElapsed += Math.min(delta, 0.5f);
        if (benchElapsed < benchWarm) return;
        float d = Math.min(delta, 0.5f);
        if (d > 0f && benchFrames < benchSamples.length) benchSamples[benchFrames++] = d;
        if (benchElapsed - benchWarm < benchRun) return;
        benchDone = true;
        int n = benchFrames;
        String line;
        if (n <= 0) {
            line = "BENCH FAILED: no frames captured";
        } else {
            float[] arr = java.util.Arrays.copyOf(benchSamples, n);
            java.util.Arrays.sort(arr);
            double sum = 0.0;
            for (int i = 0; i < n; i++) sum += arr[i];
            double avgMs = sum / n * 1000.0;
            double avgFps = avgMs > 0.0 ? 1000.0 / avgMs : 0.0;
            double p50 = arr[Math.min(n - 1, (int) Math.floor(0.50 * (n - 1)))] * 1000.0;
            double p95 = arr[Math.min(n - 1, (int) Math.floor(0.95 * (n - 1)))] * 1000.0;
            double p99 = arr[Math.min(n - 1, (int) Math.floor(0.99 * (n - 1)))] * 1000.0;
            double minMs = arr[0] * 1000.0, maxMs = arr[n - 1] * 1000.0;
            line = String.format(java.util.Locale.US,
                    "BENCH %.2f fps | avgMs %.2f | p50 %.2f | p95 %.2f | p99 %.2f | minMs %.2f | maxMs %.2f | frames %d | run %.2fs | backend %s | requested %d | gles %s | lite %s | gl %s | view %d | scale %.2f | window %dx%d",
                    avgFps, avgMs, p50, p95, p99, minMs, maxMs, n, benchRun,
                    inkrealm.core.RenderBackend.activeName, inkrealm.core.RenderBackend.requested,
                    inkrealm.core.RenderBackend.glesContext, inkrealm.core.RenderBackend.litePipeline,
                    inkrealm.core.RenderBackend.contextInfo, opt.viewDistance, opt.renderScale,
                    Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
        try { PlatformHost.get().dataFile("logs/bench.txt").writeString(line + "\n", true, "UTF-8"); } catch (Throwable ignored) {}
        System.out.println("[InkRealm] " + line);
        Gdx.app.exit();
    }

    private void drawDebug(Batch b, float W, float H) {
        int cx = (int) Math.floor(player.pos.x) >> Chunk.SHIFT, cz = (int) Math.floor(player.pos.z) >> Chunk.SHIFT;
        String dir = player.yaw > -45 && player.yaw <= 45 ? "北(-Z)" : (player.yaw > 45 && player.yaw <= 135 ? "西(-X)" : (player.yaw > -135 && player.yaw <= -45 ? "东(+X)" : "南(+Z)"));
        String[] lines = {
                "云昭·曦月 InkRealm " + PlatformHost.get().getAppVersion() + "  ·  FPS " + smoothFps,
                String.format(java.util.Locale.US, "XYZ %.2f / %.2f / %.2f  区块 %d, %d（16×16）  朝向 %s", player.pos.x, player.pos.y, player.pos.z, cx, cz, dir),
                String.format(java.util.Locale.US, "yaw %.1f  pitch %.1f  vel %.2f  %s", player.yaw, player.pitch, Math.hypot(player.vel.x, player.vel.z), player.onGround ? "着地" : (player.inWater ? "水中" : (player.flying ? "飞行" : "腾空"))),
                "世界 " + world.worldType + "  seed " + world.seed + "  已载入区块 " + world.chunks.size(),
                "时辰 " + clockText() + "  (" + String.format(java.util.Locale.US, "%.3f", world.timeOfDay) + ")  天 " + world.dayCount,
                "历法 第" + sky.year + "年 · " + sky.seasonName + "季 · " + sky.month + "月" + sky.dayOfMonth + "日  天气 " + sky.weatherName + (sky.forced ? "(强制)" : "") + "  " + sky.temperature + "°C",
                String.format(java.util.Locale.US, "云量 %.2f  降水 %.2f  积雪 %.2f  雾 %.2f  风速 %.2f  月相 %.2f(%s)  露天 %.2f", sky.cloud, sky.precip, sky.snow, sky.fog, sky.windStrength, sky.moonPhase, sky.moonName, skyExposure),
                "渲染 " + (int) (opt.renderScale * 100) + "%  视距 " + opt.viewDistance + "  预加载 " + world.preloadDistance + "  内置光追 " + opt.rtMode + "  强度 " + String.format(java.util.Locale.US, "%.2f", opt.rtStrength),
                "显卡光追 " + (opt.gpuRt > 0 ? "开(高步数)" : "关") + "  超分 " + inkrealm.core.GpuCaps.strategyName(opt.upscaler) + "  帧生成 " + (opt.frameGen ? "开" : "关") + "  抗锯齿 " + inkrealm.core.GameSettings.AA_NAMES[MathUtils.clamp(opt.aaMode, 0, 2)],
                "渲染后端 " + inkrealm.core.RenderBackend.label() + "  (" + inkrealm.core.RenderBackend.note + ")  ·  着色器 " + (inkrealm.core.RenderBackend.glesPipeline() ? "GLES 轻量" : "完整"),
                "模组 " + inkrealm.core.mods.ModLoader.MODS.size + " 个 (启用 " + inkrealm.core.mods.ModLoader.enabledCount() + ")  远程旅人 " + remotes.size() + (multiplayer ? "  " + net.host + ":" + net.port : ""),
                "生物 " + mobs.size + " 只（陆 " + countNonAquatic() + " · 鱼 " + countAquatic() + "）  掉落物 " + drops.size + "  生命 " + (int) playerHp + "/100  护甲 " + armorTotal() + "  电路 通电" + world.circuitPoweredCount + " 节点/亮灯" + world.circuitLitLamps
        };
        float y = H - 62f, maxW = 0f;
        for (String l : lines) maxW = Math.max(maxW, InkUI.textWidth(Assets.body(14), l));
        float extraH = 30f;
        InkUI.fillRound(b, 10f, 14f, y - lines.length * 23f - extraH, maxW + 26f, lines.length * 23f + extraH + 10f, col(0.04f, 0.055f, 0.06f, 0.58f), 1f);
        for (int i = 0; i < lines.length; i++) {
            InkUI.drawText(b, Assets.body(14), lines[i], 27f, y - i * 23f, col(0.86f, 0.94f, 0.88f, 0.94f), 1f, Align.left);
        }
        // selected block id info
        int id = hotbar[selected];
        InkUI.drawText(b, Assets.body(14), "手持 " + defName(id) + " (id " + id + ")", 27f, y - lines.length * 23f - 2f, col(0.94f, 0.86f, 0.66f, 0.9f), 1f, Align.left);
    }

    private void drawChatLog(Batch b, float W, float H) {
        float baseY = chatOpen ? 184f : 108f;
        float maxAge = 9f;
        int shown = 0;
        float lineH = 28f;
        // 1.9.4 聊天优化：带时辰时间戳、频道颜色、更宽的换行与清晰半透明墨色底，固定渲染最近 10 条
        int maxShown = chatOpen ? 11 : 8;
        for (int i = chatLines.size - 1; i >= 0 && shown < maxShown; i--) {
            ChatLine l = chatLines.get(i);
            float age = elapsed - l.t0;
            if (!chatOpen && chatVisibleTimer <= 0f && age > maxAge) continue;
            float alpha = chatOpen ? 1f : MathUtils.clamp(1f - (age - (maxAge - 1.2f)) / 1.2f, 0f, 1f);
            if (!chatOpen && chatVisibleTimer > 0f) alpha = 1f;
            if (alpha <= 0f) continue;
            String timeStr = l.time == null ? "" : l.time;
            // 1.9.6: wrap/measure once per line & viewport width, then reuse every frame while the message is visible.
            if (l.renderW != W) {
                String body = l.system ? "· " + l.text : l.text;
                String header = l.system ? "" : l.from;
                float timeW = 50f;
                float headW = header.isEmpty() ? 0f : InkUI.textWidth(Assets.body(19), header) + 12f;
                String full = (header.isEmpty() ? "" : header + "  ") + body;
                float tw = timeW + InkUI.textWidth(Assets.body(19), full);
                float avail = Math.max(160f, W - 88f - timeW - headW);
                float bodyW = InkUI.textWidth(Assets.body(19), body);
                if (bodyW > avail) {
                    int maxChars = Math.max(8, (int) (avail / Math.max(1f, bodyW) * body.length()));
                    if (body.length() > maxChars) body = body.substring(0, maxChars - 1) + "…";
                    full = (header.isEmpty() ? "" : header + "  ") + body;
                    tw = timeW + InkUI.textWidth(Assets.body(19), full);
                }
                l.renderBody = body; l.renderFull = full; l.renderTw = tw; l.renderW = W;
            }
            String body = l.renderBody, full = l.renderFull;
            float tw = l.renderTw;
            float y = baseY + shown * lineH;
            float boxW = Math.min(W - 36f, tw + 26f);
            darkRect(b, 20f, y - 14f, boxW, 26f, (l.system ? 0.30f : 0.44f) * alpha);
            float x = 31f;
            if (!timeStr.isEmpty()) {
                InkUI.drawText(b, Assets.body(14), timeStr, x, y - 1f, col(0.80f, 0.80f, 0.74f, 0.62f * alpha), alpha, Align.left);
            }
            x += 50f;
            if (!l.system && l.from != null) {
                float fw = InkUI.textWidth(Assets.body(19), l.from);
                InkUI.drawText(b, Assets.body(19), l.from, x, y, l.from.startsWith("私信") ? col(0.98f, 0.72f, 0.56f, alpha) : col(0.96f, 0.83f, 0.60f, alpha), alpha, Align.left);
                float tx = l.from.startsWith("私信") ? x + fw + 8f : x + fw + 12f;
                InkUI.drawText(b, Assets.body(19), body, tx, y, col(l.color.r, l.color.g, l.color.b, alpha), alpha, Align.left);
            } else {
                InkUI.drawText(b, Assets.body(19), full, x, y, col(l.color.r, l.color.g, l.color.b, alpha), alpha, Align.left);
            }
            shown++;
        }
        if (chatOpen) {
            String tip = "Enter 发送 · Esc 取消 · /w 名字 私信 · /r 回复私信 · /help 指令 · O 好友";
            InkUI.drawText(b, Assets.body(14), tip, 32f, 84f, col(0.90f, 0.88f, 0.80f, 0.70f), 1f, Align.left);
        } else if (chatVisibleTimer > 0f) {
            InkUI.drawText(b, Assets.body(14), "Enter 聊天 · O 好友 · 按住 V 传音", 26f, baseY - 30f, col(0.94f, 0.91f, 0.84f, 0.45f * Math.min(1f, chatVisibleTimer)), 1f, Align.left);
        }
    }

    private void drawVoiceIndicator(Batch b, float W, float H) {
        if (!multiplayer) return;
        float y = H - 38f;
        if (voiceActive) {
            float p = 0.55f + 0.45f * (float) Math.sin(elapsed * 8f);
            String s = "● 正在传音…（松开 V 结束）";
            drawPill(b, s, W / 2f, y, col(0.35f, 0.13f, 0.10f, 0.72f * p + 0.16f));
        } else if (elapsed - lastVoiceTime < 1.4f) {
            float a = MathUtils.clamp((1.4f - (elapsed - lastVoiceTime)) / 0.4f, 0f, 1f);
            drawPillAlpha(b, "♪ " + lastVoiceFrom + " 正在传音…", W / 2f, y, col(0.10f, 0.16f, 0.15f, 0.70f), a);
        }
    }

    private void drawToasts(Batch b, float W, float H) {
        if (toastTimer > 0f && toastText != null && !toastText.isEmpty() && overlay == 0) {
            float a = MathUtils.clamp(toastTimer / 0.35f, 0f, 1f);
            drawPillAlpha(b, toastText, W / 2f, 86f, col(0.06f, 0.075f, 0.08f, 0.72f), a);
        }
    }

    private void darkRect(Batch b, float x, float y, float w, float h, float alpha) {
        b.setColor(0.04f, 0.055f, 0.06f, alpha);
        b.draw(InkUI.whiteRegion, x, y, w, h);
        b.setColor(1f, 1f, 1f, 1f);
    }

    private void drawPill(Batch b, String text, float cx, float cy, Color bg) { drawPillAlpha(b, text, cx, cy, bg, 1f); }

    private void drawPillAlpha(Batch b, String text, float cx, float cy, Color bg, float alpha) {
        float tw = InkUI.textWidth(Assets.body(19), text);
        float w = tw + 36f, h = 34f;
        InkUI.fillRound(b, 17f, cx - w / 2f, cy - h / 2f, w, h, col(bg.r, bg.g, bg.b, bg.a * alpha), alpha);
        InkUI.drawText(b, Assets.body(19), text, cx, cy, col(0.98f, 0.95f, 0.88f, alpha), alpha, Align.center);
    }

    @Override public void dispose() {
        if (disposed) { super.dispose(); return; }
        disposed = true;
        if (!leftToMenu && !multiplayer) saveNowSilent();
        if (net != null) { net.listener = null; try { net.disconnect(); } catch (Throwable ignored) {} }
        if (voice != null) { try { voice.dispose(); } catch (Throwable ignored) {} }
        try { world.dispose(); } catch (Throwable ignored) {}
        try { Gdx.input.setCursorCatched(false); } catch (Throwable ignored) {}
        PlatformHost.get().setKeepScreenOn(false);
        super.dispose();
    }
}
