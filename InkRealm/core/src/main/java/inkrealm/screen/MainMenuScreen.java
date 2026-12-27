package inkrealm.screen;

import inkrealm.core.InkFiles;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.core.Session;
import inkrealm.core.UpdateService;
import inkrealm.core.mods.ModLoader;
import inkrealm.core.save.SaveManager;
import inkrealm.core.save.WorldMeta;
import inkrealm.gfx.RenderOptions;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkUI;
import inkrealm.ui.StackHolder;
import inkrealm.world.World;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Title screen with a live, slowly orbiting ink-wash voxel landscape behind the paper UI. */
public class MainMenuScreen extends InkScreen {
    private final World menuWorld;
    private final PerspectiveCamera cam;
    private final RenderOptions opt = new RenderOptions();
    private final Vector3 lookTarget = new Vector3();
    private final inkrealm.world.WorldCalendar.Sample menuSky = new inkrealm.world.WorldCalendar.Sample();
    private Texture iconTex;
    private float spawnX, spawnY, spawnZ;
    private float t = 0f;
    
    private InkButton updateBanner, checkUpdateBtn;
    private com.badlogic.gdx.scenes.scene2d.ui.Stack updateDialog;
    private Label updateHintLabel;
    private InkButton updateGoBtn;
    private int seenUpdateRev = -1;
    private boolean logoutArmed = false;
    private float logoutArmTime = 0f;
    private String newsTitle = "松风入画，墨起山河";
    private String newsText = "青绿山水、墨竹幽林、寒江雪岭与云梦群岛四卷山河已展开。带上好友，在水墨光追下共游方界。";
    private Array<WorldMeta> saves = new Array<WorldMeta>();

    public MainMenuScreen(InkGame game) {
        super(game);
        menuWorld = new World(20261222L ^ 0x494E4B4CL, "shanshui");
        menuWorld.timeOfDay = 0.335f;
        int[] sp = menuWorld.generator.findSpawn();
        spawnX = sp[0] + 0.5f; spawnY = sp[1]; spawnZ = sp[2] + 0.5f;
        cam = new PerspectiveCamera(60f, 1280f / 720f, 720f);
        cam.near = 0.1f; cam.far = 520f; cam.update();
        opt.cinematic = true; opt.drawHand = false; opt.drawOutline = false; opt.drawParticles = false;
        opt.viewDistance = 6; opt.timeOfDay = 0.335f;
        iconTex = new Texture(InkFiles.asset("ui/icon.png"));
        loadNews();
        buildUi();
    }

    private void loadNews() {
        try {
            com.badlogic.gdx.files.FileHandle f = PlatformHost.get().dataFile("content/news.json");
            if (f.exists()) {
                JsonValue root = new JsonReader().parse(f.readString("UTF-8"));
                if (root.has("title")) newsTitle = root.getString("title");
                if (root.has("text")) newsText = root.getString("text");
            }
        } catch (Throwable ignored) {}
    }

    private void buildUi() {
        setupStage();
        saves = SaveManager.list();
        root.setFillParent(true);
        root.left().top();

        // ---------- left column
        Table left = new Table();
        left.left().top();
        left.pad(38, 62, 34, 20);
        Table brand = new Table();
        brand.left();
        brand.add(new Image(iconTex)).size(66).padRight(10);
        brand.add(InkUI.label("云昭·曦月", Assets.t64, InkUI.PAPER_HI)).left();
        SealActor seal = new SealActor();
        Table sealHolder = new Table();
        sealHolder.add(seal).size(54);
        brand.add(sealHolder).padLeft(10).padBottom(8).bottom();
        left.add(brand).left().row();
        left.add(InkUI.label("一笔开天地，方寸见山河。", Assets.b22, new Color(0.93f, 0.89f, 0.81f, 1f))).left().padLeft(8).padTop(6).row();
        Image stroke = new Image(InkUI.brushRegion);
        stroke.setColor(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 0.9f);
        left.add(stroke).width(230).height(13).left().padLeft(10).padTop(4).padBottom(16).row();

        InkButton newBtn = new InkButton("开 启 新 的 世 界", InkButton.PRIMARY, 32, true, 352, 60, new Runnable() {
            @Override public void run() { game.go(new NewWorldScreen(game)); }
        });
        left.add(newBtn).width(352).height(60).left().padBottom(10).row();

        String continueSub = saves.size > 0 ? "上次： " + saves.first().name : "暂无存档 · 先开一卷新山河";
        InkButton contBtn = new InkButton("继 续 游 戏", InkButton.INK, 26, true, 352, 60, new Runnable() {
            @Override public void run() { game.go(new WorldSelectScreen(game)); }
        }).sub(continueSub);
        left.add(contBtn).width(352).height(60).left().padBottom(10).row();

        Table row2 = new Table();
        InkButton multiBtn = new InkButton("联 机 大 厅", InkButton.INK, 19, true, 168, 40, new Runnable() {
            @Override public void run() { game.go(new MultiplayerScreen(game)); }
        });
        InkButton modBtn = new InkButton("模 组 管 理", InkButton.INK, 19, true, 168, 40, new Runnable() {
            @Override public void run() { game.go(new ModsScreen(game, true)); }
        });
        row2.add(multiBtn).width(168).height(40).padRight(9);
        row2.add(modBtn).width(168).height(40);
        left.add(row2).left().padBottom(7).row();

        Table row2b = new Table();
        InkButton packBtn = new InkButton("光 影 资 源", InkButton.INK, 19, true, 168, 40, new Runnable() {
            @Override public void run() { game.go(new PacksScreen(game, false)); }
        });
        InkButton guideBtn = new InkButton("玩 法 介 绍", InkButton.CELADON, 19, true, 168, 40, new Runnable() {
            @Override public void run() { game.go(new GuideScreen(game)); }
        });
        row2b.add(packBtn).width(168).height(40).padRight(9);
        row2b.add(guideBtn).width(168).height(40);
        left.add(row2b).left().padBottom(10).row();

        Table row3 = new Table();
        InkButton settingsBtn = new InkButton("设 置", InkButton.GHOST, 21, true, 108, 42, new Runnable() {
            @Override public void run() { game.go(new SettingsScreen(game)); }
        });
        InkButton aboutBtn = new InkButton("关 于", InkButton.GHOST, 21, true, 108, 42, new Runnable() {
            @Override public void run() { game.go(new AboutScreen(game)); }
        });
        InkButton quitBtn = new InkButton("退 出", InkButton.GHOST, 21, true, 108, 42, new Runnable() {
            @Override public void run() { game.quit(); }
        });
        row3.add(settingsBtn).width(108).height(42).padRight(9);
        row3.add(aboutBtn).width(108).height(42).padRight(9);
        row3.add(quitBtn).width(108).height(42);
        left.add(row3).left().padBottom(16).row();

        int rt = game.settings.rtMode;
        String rtTxt = rt == 2 ? "光追·极致" : (rt == 1 ? "光追·标准" : "光追·关闭");
        left.add(InkUI.label("v" + PlatformHost.get().getAppVersion() + "   ·   " + rtTxt + "   ·   水墨体素沙盒", Assets.b14, new Color(0.86f, 0.83f, 0.76f, 0.62f))).left().padLeft(8);

        root.add(left).expandY().top().left();

        // ---------- right column
        Table right = new Table();
        right.top().right();
        right.padTop(26).padRight(34).padBottom(28);
        right.setFillParent(false);

        // account chip
        Table account = new Table();
        account.setBackground(InkUI.patch22);
        account.setColor(0.07f, 0.09f, 0.10f, 0.62f);
        com.badlogic.gdx.scenes.scene2d.ui.Stack accStack = new com.badlogic.gdx.scenes.scene2d.ui.Stack();
        Image accBg = new Image(InkUI.patch22); accBg.setColor(0.07f, 0.09f, 0.10f, 0.62f);
        Table accInner = new Table(); accInner.pad(8, 12, 8, 10);
        String uname = Session.username == null || Session.username.isEmpty() ? "旅人" : Session.username;
        String unameShow = uname.length() > 11 ? uname.substring(0, 10) + "…" : uname;
        char firstCh = uname.charAt(0);
        String initial = firstCh < 128 ? String.valueOf(firstCh).toUpperCase(Locale.ROOT) : "墨";
        Table avatarT = new Table(); avatarT.add(InkUI.label(initial, Assets.t24, InkUI.PAPER_HI)).center();
        com.badlogic.gdx.scenes.scene2d.ui.Stack av = new com.badlogic.gdx.scenes.scene2d.ui.Stack();
        Image avBg = new Image(InkUI.patch22); avBg.setColor(InkUI.VERMILION.r, InkUI.VERMILION.g, InkUI.VERMILION.b, 0.95f);
        av.add(avBg); av.add(avatarT);
        accInner.add(av).size(36).padRight(10);
        Table accNames = new Table();
        accNames.add(InkUI.label(unameShow, Assets.b19, InkUI.PAPER_HI)).left().height(26);
        accNames.row();
        String accSub = Session.autoLoginUsed ? "云昭·曦月通行证 · 已自动登录"
                : ((game.settings.autoLogin && Session.isRemembered()) ? "云昭·曦月通行证 · 自动登录已开启" : "云昭·曦月通行证 · 本次会话登录");
        accNames.add(InkUI.label(accSub, Assets.b14, new Color(0.80f, 0.80f, 0.74f, 0.72f))).left().padTop(3);
        accInner.add(accNames).left().padRight(18);
        final InkButton logoutBtn = new InkButton("登 出", InkButton.GHOST, 16, false, 64, 34, new Runnable() {
            @Override public void run() { onLogout(); }
        });
        final InkButton accManageBtn = new InkButton("账 号", InkButton.GHOST, 16, false, 64, 34, new Runnable() {
            @Override public void run() { game.go(new AccountScreen(game)); }
        });
        accInner.add(accManageBtn).width(64).height(34).padRight(6);
        accInner.add(logoutBtn).width(64).height(34);
        accStack.add(accBg); accStack.add(accInner);
        updateBanner = new InkButton("发现新版本", InkButton.PRIMARY, 16, true, 286, 36, new Runnable() {
            @Override public void run() { showUpdateDialog(); }
        });
        updateBanner.setVisible(false);
        right.add(updateBanner).width(286).height(38).right().padBottom(6).row();
        // 1.9.1: 常驻「检查更新」按钮（安卓/桌面主菜单均可手动检查并直接弹出下载对话框）
        checkUpdateBtn = new InkButton("检 查 更 新", InkButton.INK, 16, true, 286, 34, new Runnable() {
            @Override public void run() {
                if (UpdateService.checking) return;
                if (UpdateService.available) { showUpdateDialog(); return; }
                if (checkUpdateBtn != null) checkUpdateBtn.setText("正在检查更新…");
                UpdateService.checkAsync(new Runnable() {
                    @Override public void run() {
                        if (checkUpdateBtn == null) return;
                        if (UpdateService.available) {
                            checkUpdateBtn.setText("发现新版本 v" + (UpdateService.latestVersion == null ? "" : UpdateService.latestVersion) + " · 查看");
                            UpdateService.autoPrompted = true;
                            showUpdateDialog();
                        } else if (UpdateService.failed) {
                            checkUpdateBtn.setText("检查更新失败 · 点击重试");
                        } else {
                            checkUpdateBtn.setText("已是最新 v" + PlatformHost.get().getAppVersion() + " · 点击重查");
                        }
                    }
                });
            }
        });
        right.add(checkUpdateBtn).width(286).height(34).right().padBottom(8).row();
        right.add(accStack).right().row();
        right.add().expandY().row();

        // bottom news card
        StackHolder news = new StackHolder();
        Table newsInner = new Table();
        newsInner.pad(20, 24, 20, 24);
        newsInner.top().left();
        Table newsHead = new Table();
        newsHead.add(InkUI.label("卷 首 语", Assets.t32, InkUI.TEXT)).left().expandX();
        newsHead.add(InkUI.label("云昭·曦月 · 卷一", Assets.b14, InkUI.TEXT_MUTED)).right();
        newsInner.add(newsHead).width(342).row();
        Image nstroke = new Image(InkUI.brushRegion); nstroke.setColor(InkUI.CELADON_D.r, InkUI.CELADON_D.g, InkUI.CELADON_D.b, 0.8f);
        newsInner.add(nstroke).width(150).height(9).left().padTop(2).padBottom(8).row();
        Label nTitle = InkUI.label(newsTitle, Assets.b22, InkUI.TEXT, true);
        nTitle.setWidth(342);
        newsInner.add(nTitle).width(342).left().row();
        Label nText = InkUI.label(newsText, Assets.b16, InkUI.TEXT_MUTED, true);
        nText.setWidth(342);
        newsInner.add(nText).width(342).left().padTop(6).row();

        Table stats = new Table();
        stats.add(statBlock("" + saves.size, "世界存档")).width(112).left();
        stats.add(statBlock("" + ModLoader.enabledCount(), "启用模组")).width(112).left();
        stats.add(statBlock(rtTxt, "水墨光追")).width(112).left();
        newsInner.add(stats).width(342).left().padTop(10).row();
        news.setSize(390, 322);
        news.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.93f), 1f);
        news.content(newsInner);
        right.add(news).right().bottom().width(390).height(322);

        root.add(right).expand().fill().top().right();
        stage.addActor(root);

        // animate the account chip fade via alpha? already covered by veil fade-in.
    }

    private Table statBlock(String value, String caption) {
        Table t = new Table();
        t.add(InkUI.label(value, Assets.t24, InkUI.VERMILION)).left().row();
        t.add(InkUI.label(caption, Assets.b14, InkUI.TEXT_MUTED)).left();
        return t;
    }

    private com.badlogic.gdx.scenes.scene2d.ui.Stack logoutDialog;

    private void onLogout() {
        if (logoutDialog != null) return;
        final com.badlogic.gdx.scenes.scene2d.ui.Stack stack = new com.badlogic.gdx.scenes.scene2d.ui.Stack();
        stack.setFillParent(true);
        Image dim = new Image(InkUI.whiteRegion);
        dim.setColor(0.03f, 0.04f, 0.045f, 0.72f);
        stack.add(dim);
        StackHolder holder = new StackHolder();
        holder.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.98f), 1f);
        Table inner = new Table();
        inner.pad(24, 30, 22, 30);
        inner.add(InkUI.label("退 出 登 录", Assets.t32, InkUI.TEXT)).left().row();
        inner.add(InkUI.label("将退出当前通行证「" + (Session.username == null ? "" : Session.username) + "」，并清除本机自动登录凭证。", Assets.b16, InkUI.TEXT_MUTED, true)).width(420).left().padTop(6).padBottom(16).row();
        Table btns = new Table();
        InkButton cancel = new InkButton("取 消", InkButton.PAPER, 20, true, 150, 44, new Runnable() {
            @Override public void run() { if (logoutDialog != null) { logoutDialog.remove(); logoutDialog = null; } }
        });
        InkButton ok = new InkButton("确认登出", InkButton.PRIMARY, 20, true, 170, 44, new Runnable() {
            @Override public void run() {
                Session.logout();
                game.settings.autoLogin = false;
                game.settings.playerName = "";
                game.settings.save();
                leaveToScreen(new LoginScreen(game));
            }
        });
        btns.add(cancel).width(150).height(44).padRight(12);
        btns.add(ok).width(170).height(44);
        inner.add(btns).right();
        holder.content(inner);
        Table center = new Table();
        center.add(holder).width(480).height(224);
        stack.add(center);
        stage.addActor(stack);
        logoutDialog = stack;
    }

    /** 每次绘制时检查后台自动更新结果：在主菜单右上角显示更新按钮，并在首次发现新版本时弹出提示。 */
    private void updateUiTick() {
        // 1.10.11 安卓应用内热更新：下载期间实时刷新进度提示（不依赖 revision 变化）。
        if (updateHintLabel != null && UpdateService.hotDownloading) {
            updateHintLabel.setColor(InkUI.CELADON_D);
            updateHintLabel.setText("正在应用内下载热更新包 " + UpdateService.hotProgress + "% … 无需打开网页，完成后自动重启生效");
        }
        if (seenUpdateRev == UpdateService.revision) return;
        seenUpdateRev = UpdateService.revision;
        if (updateBanner != null) {
            if (UpdateService.available) {
                String v = UpdateService.latestVersion == null || UpdateService.latestVersion.isEmpty() ? "新版本" : "v" + UpdateService.latestVersion;
                updateBanner.setText("发现新版本 " + v + " · 查看");
                updateBanner.setVisible(true);
            } else {
                updateBanner.setVisible(false);
            }
        }
        if (UpdateService.available && !UpdateService.autoPrompted) {
            UpdateService.autoPrompted = true;
            showUpdateDialog();
        }
    }

    private void showUpdateDialog() {
        if (updateDialog != null) return;
        if (!UpdateService.available) return;
        final com.badlogic.gdx.scenes.scene2d.ui.Stack stack = new com.badlogic.gdx.scenes.scene2d.ui.Stack();
        stack.setFillParent(true);
        Image dim = new Image(InkUI.whiteRegion);
        dim.setColor(0.03f, 0.04f, 0.045f, 0.74f);
        stack.add(dim);
        StackHolder holder = new StackHolder();
        holder.background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.98f), 1f);
        Table inner = new Table();
        inner.top().left();
        inner.pad(22, 28, 20, 28);
        inner.add(InkUI.label("发 现 新 版 本", Assets.t46, InkUI.TEXT)).left().row();
        String v = UpdateService.latestVersion == null || UpdateService.latestVersion.isEmpty() ? "" : "v" + UpdateService.latestVersion;
        String head = v + "  ·  " + (UpdateService.title == null ? "" : UpdateService.title);
        inner.add(InkUI.label(head, Assets.b19, InkUI.VERMILION, true)).width(540).left().padTop(4).padBottom(8).row();
        String notes = UpdateService.latestNotes == null || UpdateService.latestNotes.trim().isEmpty() ? "本次更新带来新的体验，请前往下载最新版本。" : UpdateService.latestNotes.trim();
        if (notes.length() > 260) notes = notes.substring(0, 259) + "…";
        inner.add(InkUI.label(notes, Assets.b14, InkUI.TEXT, true)).width(540).left().padBottom(10).row();
        final boolean mobile = PlatformHost.get().isMobile();
        final boolean canHot = mobile && PlatformHost.get().supportsHotUpdate() && UpdateService.hasAndroidHotUpdate();
        String hintText;
        if (canHot) hintText = UpdateService.hotDownloading
                ? "正在应用内下载热更新包 " + UpdateService.hotProgress + "% … 无需打开网页，完成后自动重启生效"
                : "手机版将直接在应用内下载并热更新，完成后自动重启生效；不再跳转浏览器，账号与存档原样保留。";
        else if (mobile) hintText = "当前更新源暂未提供安卓热更包，将打开 APK 下载页；也可稍后重试检查更新。";
        else hintText = "桌面启动器会自动热更新；直接运行游戏时将打开桌面版下载页。";
        final Label hint = InkUI.label(hintText, Assets.b14, InkUI.TEXT_MUTED, true);
        inner.add(hint).width(540).left().padBottom(12).row();
        updateHintLabel = hint;
        Table btns = new Table();
        InkButton later = new InkButton("稍 后 再 说", InkButton.PAPER, 20, true, 150, 44, new Runnable() {
            @Override public void run() { closeUpdateDialog(); }
        });
        String goText = canHot ? (UpdateService.hotDownloading ? "热 更 新 中…" : "立 即 热 更 新")
                : (mobile ? "下 载 新 版 APK" : "前 往 下 载 新 版");
        InkButton go = new InkButton(goText, InkButton.PRIMARY, 20, true, 218, 44, new Runnable() {
            @Override public void run() {
                if (mobile && PlatformHost.get().supportsHotUpdate() && UpdateService.hasAndroidHotUpdate()) {
                    if (UpdateService.hotDownloading) return;
                    hint.setColor(InkUI.CELADON_D);
                    hint.setText("正在连接更新源并下载热更新包…");
                    if (updateGoBtn != null) updateGoBtn.setText("热 更 新 中…");
                    UpdateService.startHotUpdate(new Runnable() {
                        @Override public void run() {
                            if (UpdateService.hotReady) {
                                hint.setColor(InkUI.CELADON_D);
                                hint.setText("热更新下载并校验完成（v" + UpdateService.androidHotVersion + "），正在重启游戏生效…");
                                if (updateGoBtn != null) updateGoBtn.setText("即 将 生 效");
                                Thread restart = new Thread(new Runnable() {
                                    @Override public void run() {
                                        try { Thread.sleep(900L); } catch (Throwable ignored) {}
                                        if (Gdx.app != null) {
                                            Gdx.app.postRunnable(new Runnable() {
                                                @Override public void run() {
                                                    try { PlatformHost.get().restartApp(); } catch (Throwable ignored) {}
                                                }
                                            });
                                        }
                                    }
                                }, "InkHotRestart");
                                restart.setDaemon(true);
                                restart.start();
                            } else {
                                hint.setColor(InkUI.VERMILION);
                                hint.setText("热更新失败：" + (UpdateService.hotStatus == null ? "网络异常" : UpdateService.hotStatus) + "，请检查网络后重试。");
                                if (updateGoBtn != null) updateGoBtn.setText("重 试 热 更 新");
                            }
                        }
                    });
                    return;
                }
                UpdateService.openDownload();
                hint.setColor(InkUI.CELADON_D);
                hint.setText("已尝试打开浏览器下载；若未自动打开，请访问 GitHub Releases 页面。");
            }
        });
        updateGoBtn = go;
        btns.add(later).width(150).height(44).padRight(12);
        btns.add(go).width(218).height(44);
        inner.add(btns).right();
        holder.content(inner);
        Table center = new Table();
        center.add(holder).width(596).height(372);
        stack.add(center);
        stage.addActor(stack);
        updateDialog = stack;
    }

    private void closeUpdateDialog() {
        if (updateDialog != null) { updateDialog.remove(); updateDialog = null; }
        updateHintLabel = null;
        updateGoBtn = null;
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_title");
        Gdx.input.setCursorCatched(false);
    }

    @Override protected void drawBackground(float delta) {
        t += delta;
        updateUiTick();
        // Glide along the open valley side of the ridge, looking outward across the loaded landscape.
        // The camera stays inside the generated ring, while distance fog melts the far chunks into paper mist.
        float ang = 0.25f + 0.95f * (float) Math.sin(t * 0.022f);
        float radius = 9.5f + (float) Math.sin(t * 0.035f) * 1.8f;
        float ox = spawnX + MathUtils.cos(ang) * radius;
        float oz = spawnZ + MathUtils.sin(ang) * radius;
        menuWorld.update(spawnX + MathUtils.cos(ang) * 16f, spawnZ + MathUtils.sin(ang) * 16f, 7);
        cam.viewportWidth = viewport.getWorldWidth();
        cam.viewportHeight = viewport.getWorldHeight();
        float eyeY = Math.max(menuWorld.generator.heightAt((int) ox, (int) oz) + 5.8f, spawnY + 7.5f) + (float) Math.sin(t * 0.05f) * 0.7f;
        cam.position.set(ox, eyeY, oz);
        lookTarget.set(ox + MathUtils.cos(ang) * 36f, eyeY - 9.5f, oz + MathUtils.sin(ang) * 36f);
        cam.up.set(0, 1, 0);
        cam.lookAt(lookTarget);
        cam.update();
        opt.timeOfDay = 0.335f + 0.012f * (float) Math.sin(t * 0.024f);
        opt.rtMode = game.settings.rtMode;
        opt.rtStrength = game.settings.rtStrength;
        opt.gpuRt = inkrealm.core.GpuCaps.effectiveGpuRt(game.settings) ? 1 : 0;
        opt.upscaler = inkrealm.core.GpuCaps.effectiveUpscaler(game.settings);
        opt.aaMode = game.settings.aaMode;
        opt.viewDistance = 5;
        opt.renderScale = Math.min(1f, Math.max(0.65f, game.settings.renderScale));
        opt.inkStrength = game.settings.inkStrength;
        opt.cinematicBloom = game.settings.cinematicBloom;
        // showcase a mild summer afternoon with drifting fair-weather clouds on the title vista
        inkrealm.world.WorldCalendar.sample(120, opt.timeOfDay, "shanshui", 1, menuSky);
        opt.dayCount = 120;
        opt.season = menuSky.season;
        opt.dayOfYear = menuSky.dayOfYear;
        opt.weather = menuSky.weather;
        opt.cloud = menuSky.cloud;
        opt.precipitation = 0f;
        opt.snowfall = 0f;
        opt.thunder = 0f;
        opt.weatherFog = menuSky.fog;
        opt.wet = 0f;
        opt.windAngle = menuSky.windAngle;
        opt.windStrength = menuSky.windStrength;
        opt.moonPhase = menuSky.moonPhase;
        opt.bloodMoon = menuSky.bloodMoon;
        opt.skyExposure = 1f;
        opt.timeSeconds = t;
        Assets.renderer.render(menuWorld, cam, opt);

        // left & bottom ink wash so the menu reads clearly over the live vista
        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        float gw = Math.min(W * 0.58f, 760f);
        int strips = 18;
        for (int i = 0; i < strips; i++) {
            float k = i / (float) (strips - 1);
            float a = 0.86f * (1f - k) * (1f - k * 0.25f);
            batch.setColor(0.045f, 0.06f, 0.065f, a);
            batch.draw(InkUI.whiteRegion, gw * i / strips, 0, gw / strips + 1.5f, H);
        }
        for (int i = 0; i < 8; i++) {
            batch.setColor(0.045f, 0.06f, 0.065f, 0.16f * (1f - i / 8f));
            batch.draw(InkUI.whiteRegion, 0, H * i / 48f, W, H / 48f + 1f);
        }
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        menuWorld.dispose();
        if (iconTex != null) iconTex.dispose();
    }

    /** Vermilion seal stamp with two vertical glyphs. */
    private static class SealActor extends Actor {
        @Override public void draw(Batch batch, float parentAlpha) {
            float x = getX(), y = getY(), w = getWidth(), h = getHeight();
            InkUI.fillRound(batch, 8f, x, y, w, h, InkUI.VERMILION, parentAlpha);
            InkUI.fillRound(batch, 6f, x + 3f, y + 3f, w - 6f, h - 6f, InkUI.VERMILION_HI, parentAlpha);
            InkUI.drawText(batch, Assets.body(14), "山水", x + w / 2f, y + h * 0.68f, InkUI.PAPER_HI, parentAlpha, Align.center);
            InkUI.drawText(batch, Assets.body(14), "方界", x + w / 2f, y + h * 0.33f, InkUI.PAPER_HI, parentAlpha, Align.center);
        }
    }
}
