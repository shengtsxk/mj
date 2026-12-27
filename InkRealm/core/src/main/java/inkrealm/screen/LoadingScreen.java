package inkrealm.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.core.save.PlayerState;
import inkrealm.core.save.SaveManager;
import inkrealm.core.save.WorldMeta;
import inkrealm.gfx.RenderOptions;
import inkrealm.net.NetClient;
import inkrealm.ui.InkUI;
import inkrealm.world.World;

public class LoadingScreen extends InkScreen {
    private final World world;
    private final WorldMeta meta;
    private final PlayerState ps;
    private final NetClient client;
    private final String title;
    private final PerspectiveCamera cam;
    private final RenderOptions opt = new RenderOptions();
    private final Vector3 target = new Vector3();
    private final int preRadius;
    private float spawnX, spawnY, spawnZ;
    private int cx, cz;
    private float progress = 0f, shownProgress = 0f;
    private boolean entered = false;
    private String tip = "";
    private float t = 0f;
    private Label pctLabel;

    public LoadingScreen(InkGame game, World world, WorldMeta meta, PlayerState ps, NetClient client, String serverName) {
        super(game);
        this.client = client;
        if (client != null) {
            this.world = new World(client.seed, client.worldType);
            this.world.timeOfDay = client.timeOfDay;
            this.meta = new WorldMeta();
            this.meta.id = "multi";
            this.meta.name = client.serverName;
            this.meta.seed = client.seed;
            this.meta.worldType = client.worldType;
            this.meta.mode = client.mode;
            this.meta.timeOfDay = client.timeOfDay;
            this.meta.rtMode = game.settings.rtMode;
            SaveManager.importEdits(this.world, client.edits);
            this.ps = "survival".equals(client.mode) ? PlayerState.survivalDefault() : PlayerState.creativeDefault();
            this.ps.creative = !"survival".equals(client.mode);
            this.ps.flying = false;
            int[] sp = this.world.generator.findSpawn();
            this.ps.x = sp[0] + 0.5f; this.ps.y = sp[1]; this.ps.z = sp[2] + 0.5f;
            this.ps.yaw = this.world.generator.bestVistaYaw(sp); this.ps.pitch = -8f; this.ps.hasPosition = true;
            this.title = serverName == null ? client.serverName : serverName;
        } else {
            this.world = world;
            this.meta = meta;
            this.ps = ps;
            this.world.timeOfDay = meta.timeOfDay;
            this.title = meta.name;
        }
        this.world.lockedTime = client != null;
        int[] sp2 = { (int) Math.floor(this.ps.x), (int) Math.floor(this.ps.z) };
        this.cx = sp2[0] >> 4; this.cz = sp2[1] >> 4;
        if (!this.ps.hasPosition) {
            int[] sp = this.world.generator.findSpawn();
            this.ps.x = sp[0] + 0.5f; this.ps.y = sp[1] + 1.2f; this.ps.z = sp[2] + 0.5f; this.ps.hasPosition = true;
            this.ps.yaw = this.world.generator.bestVistaYaw(sp); this.ps.pitch = -8f;
            cx = sp[0] >> 4; cz = sp[2] >> 4;
        }
        spawnX = cx * 16 + 8; spawnY = this.world.generator.heightAt((int) spawnX, (int) (cz * 16 + 8)); spawnZ = cz * 16 + 8;
        preRadius = Math.max(3, Math.min(4, game.settings.viewDistance));
        cam = new PerspectiveCamera(62f, 1280f / 720f, 720f);
        cam.near = 0.1f; cam.far = 480f; cam.update();
        opt.cinematic = true; opt.drawHand = false; opt.drawOutline = false; opt.drawParticles = false;
        opt.viewDistance = preRadius;
        tip = pickTip();
        buildUi();
    }

    private String pickTip() {
        try {
            FileHandle f = PlatformHost.get().dataFile("content/tips.txt");
            if (f.exists()) {
                String all = f.readString("UTF-8").trim();
                if (!all.isEmpty()) {
                    String[] parts = all.split("\\r?\\n");
                    java.util.List<String> ls = new java.util.ArrayList<String>();
                    for (String p : parts) { p = p.trim(); if (p.length() > 0) ls.add(p); }
                    if (!ls.isEmpty()) return ls.get((int) (Math.random() * ls.size()));
                }
            }
        } catch (Throwable ignored) {}
        return "按住 V 键可向同屋旅人语音传音；按 O 打开社交面板添加好友。";
    }

    private void buildUi() {
        root.setFillParent(true);
        root.center();
        // no visible card: drawn over the live panorama
        stage.addActor(root);
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_ink");
    }

    @Override protected void drawBackground(float delta) {
        t += delta;
        if (client != null) world.timeOfDay = client.timeOfDay;
        // Keep streaming chunks around the spawn while the panorama shows.
        world.update(spawnX, spawnZ, preRadius);
        int ready = world.loadedCount(cx, cz, 2);
        progress = Math.min(1f, ready / 25f);
        shownProgress += (progress - shownProgress) * Math.min(1f, delta * 4.5f);
        boolean readyAll = world.centerReady(cx, cz) && progress >= 0.999f;
        if (!entered && ((readyAll && t > 1.0f) || (t > 9f && world.centerReady(cx, cz)) || t > 18f)) {
            entered = true;
            if (client != null) client.listener = null;
            leaveToScreen(new GameScreen(game, world, meta, ps, client));
        }

        // orbit the camera around spawn to show the world taking shape
        float ang = t * 0.05f + 0.8f;
        float radius = 16f;
        float gy = spawnY + 11.5f;
        cam.viewportWidth = viewport.getWorldWidth(); cam.viewportHeight = viewport.getWorldHeight();
        cam.position.set(spawnX + MathUtils.cos(ang) * radius, gy, spawnZ + MathUtils.sin(ang) * radius);
        target.set(spawnX, spawnY + 4.6f, spawnZ);
        cam.up.set(0, 1, 0); cam.lookAt(target); cam.update();
        opt.timeOfDay = world.timeOfDay;
        opt.rtMode = meta.rtMode;
        opt.renderScale = Math.min(1f, Math.max(0.6f, game.settings.renderScale));
        opt.inkStrength = game.settings.inkStrength;
        opt.timeSeconds = t;
        Assets.renderer.render(world, cam, opt);

        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        batch.setColor(0.045f, 0.06f, 0.065f, 0.52f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        for (int i = 0; i < 10; i++) {
            batch.setColor(0.045f, 0.06f, 0.065f, 0.34f * (1f - i / 10f));
            batch.draw(InkUI.whiteRegion, 0, H * i / 40f, W, H / 40f + 1f);
        }
        float cxz = W / 2f;
        InkUI.drawText(batch, Assets.b19, "正 在 铺 展 山 河", cxz, H * 0.69f, new Color(0.86f, 0.82f, 0.72f, 0.9f), 1f, Align.center);
        InkUI.drawText(batch, Assets.b14, client != null ? "联机世界 · " + title : "卷宗 · " + title, cxz, H * 0.665f, new Color(0.86f, 0.83f, 0.76f, 0.66f), 1f, Align.center);
        InkUI.drawText(batch, Assets.t96, title == null ? "云昭·曦月" : title, cxz, H * 0.56f, InkUI.PAPER_HI, 1f, Align.center);
        ImageBrush: {
            float bw = 560f, bx = cxz - bw / 2f, by = H * 0.43f;
            InkUI.fillRound(batch, 6f, bx, by, bw, 10f, new Color(1f, 1f, 1f, 0.16f), 1f);
            batch.setColor(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 1f);
            batch.draw(InkUI.brushRegion, bx - 8f, by - 8f, Math.max(24f, (bw + 16f) * shownProgress), 26f);
        }
        int pct = (int) Math.round(Math.min(1f, shownProgress) * 100f);
        InkUI.drawText(batch, Assets.b22, pct + "%", cxz, H * 0.385f, InkUI.PAPER_HI, 1f, Align.center);
        String[] stages = {"研墨", "起稿", "皴擦", "点染", "题款"};
        int stage = Math.min(4, pct / 21);
        String stageLine = (client != null ? "同步好友的建造" : "唤醒大地与草木") + "  ·  " + stages[stage] + "  ·  区块 " + world.loadedCount(cx, cz, 2) + "/25";
        InkUI.drawText(batch, Assets.b16, stageLine, cxz, H * 0.35f, new Color(0.86f, 0.86f, 0.80f, 0.7f), 1f, Align.center);
        batch.setColor(1f, 1f, 1f, 1f);
        // tip card at bottom center
        float tw = Math.min(760f, W - 80f), th = 52f, tx = cxz - tw / 2f, ty = H * 0.10f;
        InkUI.fillRound(batch, 12f, tx, ty, tw, th, new Color(0.055f, 0.07f, 0.075f, 0.62f), 1f);
        InkUI.drawText(batch, Assets.b16, "小贴士 · " + tip, cxz, ty + th / 2f - 1f, new Color(0.92f, 0.90f, 0.84f, 0.9f), 1f, Align.center);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
    }
}
