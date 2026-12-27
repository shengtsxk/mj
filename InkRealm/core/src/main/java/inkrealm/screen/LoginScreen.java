package inkrealm.screen;

import inkrealm.core.InkFiles;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.AccountManager;
import inkrealm.core.CloudAuth;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.Session;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkUI;

/** In-game login / register screen (used on Android and when InkRealm is started directly). */
public class LoginScreen extends InkScreen {
    private Texture bg, icon;
    private final boolean portrait;
    private boolean registerMode = false;
    private TextField userField, passField, confirmField;
    private Table formCard;
    private com.badlogic.gdx.scenes.scene2d.ui.Label errorLabel;
    private inkrealm.ui.InkToggle rememberToggle;
    private boolean rememberLogin = true;
    private String usernameValue = "";
    private boolean busy = false;

    public LoginScreen(InkGame game) {
        super(game);
        portrait = Gdx.graphics.getHeight() > Gdx.graphics.getWidth();
        bg = new Texture(InkFiles.asset("ui/login_bg.jpg"));
        icon = new Texture(InkFiles.asset("ui/icon.png"));
        usernameValue = Session.username == null ? "" : Session.username;
        rememberLogin = game.settings.autoLogin;
        buildUi();
    }

    private void buildUi() {
        root.clearChildren();
        root.setFillParent(true);
        Table card = new Table();
        card.pad(26, 30, 24, 30);
        // paper card backdrop handled by wrapping container
        formCard = new Table();
        formCard.pad(26, 30, 24, 30);
        buildForm();
        Table cardHolder = new Table();
        cardHolder.setBackground(InkUI.patch22);
        cardHolder.setColor(1f, 1f, 1f, 1f);
        // We need paper background; NinePatchDrawable white, so tint via a wrapper Image behind.
        com.badlogic.gdx.scenes.scene2d.ui.Stack stack = new com.badlogic.gdx.scenes.scene2d.ui.Stack();
        Image paper = new Image(InkUI.patch22);
        paper.setColor(InkUI.PAPER_HI.r, InkUI.PAPER_HI.g, InkUI.PAPER_HI.b, 0.975f);
        stack.add(paper);
        stack.add(formCard);
        float cardW = portrait ? 560f : 452f;

        if (portrait) {
            root.top();
            Table header = new Table();
            header.add(new Image(icon)).size(92).padRight(18);
            Table titles = new Table();
            titles.add(InkUI.label("云昭·曦月", Assets.t64, InkUI.PAPER_HI)).left();
            titles.row();
            titles.add(InkUI.label("一笔开天地 · 方寸见山河", Assets.b19, new Color(0.90f, 0.87f, 0.79f, 1f))).left().padTop(2);
            header.add(titles).left();
            root.add(header).padTop(70).padBottom(26).row();
            stack.setSize(cardW, 520);
            root.add(stack).width(cardW).height(500).row();
            root.add(InkUI.label("云昭·曦月通行证 · 账号仅保存于本机并在联机时加密同步", Assets.b14, new Color(0.90f, 0.88f, 0.82f, 0.8f))).padTop(18);
        } else {
            root.left().top();
            Table left = new Table();
            left.left().top();
            left.padLeft(78).padTop(66);
            Table brand = new Table();
            brand.add(new Image(icon)).size(60).padRight(14);
            brand.add(InkUI.label("云昭·曦月", Assets.t64, InkUI.PAPER_HI)).left();
            left.add(brand).left().row();
            left.add(InkUI.label("一笔开天地，方寸见山河。", Assets.b22, new Color(0.92f, 0.88f, 0.80f, 1f))).left().padTop(8).padLeft(4).row();
            left.add(stack).width(cardW).height(478).left().padTop(26).row();
            left.add(InkUI.label("云昭·曦月通行证 · 账号仅保存于本机 · 联机时自动同步至服务器", Assets.b14, new Color(0.86f, 0.84f, 0.78f, 0.72f))).left().padTop(16).padLeft(6);
            root.add(left).expand().fill();
        }
        stage.addActor(root);
    }

    private void buildForm() {
        formCard.clearChildren();
        float fw = portrait ? 460f : 366f;
        Table tabs = new Table();
        InkButton tabLogin = new InkButton("登 录", registerMode ? InkButton.PAPER : InkButton.INK, 26, true, fw / 2f - 6, 46, new Runnable() { @Override public void run() { if (registerMode) { registerMode = false; buildForm(); } } });
        InkButton tabReg = new InkButton("注 册", registerMode ? InkButton.INK : InkButton.PAPER, 26, true, fw / 2f - 6, 46, new Runnable() { @Override public void run() { if (!registerMode) { registerMode = true; buildForm(); } } });
        if (userField != null) usernameValue = userField.getText();
        tabs.add(tabLogin).width(fw / 2f - 6).height(46).padRight(6);
        tabs.add(tabReg).width(fw / 2f - 6).height(46).padLeft(6);
        formCard.add(tabs).width(fw).padBottom(16).row();
        formCard.add(InkUI.label(registerMode ? "注册新的通行证" : "欢迎回来，旅人", Assets.t32, InkUI.TEXT)).left().padBottom(2).row();
        formCard.add(InkUI.label(registerMode ? "取一个雅号，开启你的山水卷轴" : "登录后继续你的山河旅程", Assets.b16, InkUI.TEXT_MUTED)).left().padBottom(10).row();

        userField = InkUI.textField("账号（2–16 位中英文 / 数字）", 20, fw, 46, false);
        userField.setText(usernameValue);
        userField.setMaxLength(16);
        formCard.add(userField).width(fw).height(46).padBottom(8).row();

        passField = InkUI.textField("密码（至少 4 位）", 20, fw, 46, true);
        formCard.add(passField).width(fw).height(46).padBottom(8).row();

        if (registerMode) {
            confirmField = InkUI.textField("再次输入密码", 20, fw, 46, true);
            formCard.add(confirmField).width(fw).height(46).padBottom(6).row();
        } else confirmField = null;

        rememberToggle = new inkrealm.ui.InkToggle("下次自动登录 · 本机免密续玩", rememberLogin, fw, new InkUI.BoolListener() {
            @Override public void changed(boolean v) { rememberLogin = v; }
        });
        formCard.add(rememberToggle).width(fw).height(32).padBottom(4).row();

        errorLabel = InkUI.label(" ", Assets.b16, InkUI.VERMILION);
        errorLabel.setAlignment(Align.left);
        formCard.add(errorLabel).width(fw).height(22).left().padBottom(4).row();

        InkButton submit = new InkButton(registerMode ? "注 册 并 启 程" : "登 录 并 启 程", InkButton.PRIMARY, 26, true, fw, 52, new Runnable() { @Override public void run() { submit(); } });
        formCard.add(submit).width(fw).height(52).padTop(0).row();

        InputListener enter = new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ENTER || keycode == com.badlogic.gdx.Input.Keys.NUMPAD_ENTER) { submit(); return true; }
                return false;
            }
        };
        userField.addListener(enter); passField.addListener(enter);
        if (confirmField != null) confirmField.addListener(enter);
        stage.setKeyboardFocus(userField);
    }

    private void submit() {
        if (busy) return;
        String u = userField.getText() == null ? "" : userField.getText().trim();
        String p = passField.getText() == null ? "" : passField.getText();
        usernameValue = u;
        if (registerMode && confirmField != null && !p.equals(confirmField.getText())) {
            errorLabel.setText("两次输入的密码不一致");
            return;
        }
        AccountManager.Result r;
        try {
            r = AccountManager.authenticate(u, p, registerMode);
        } catch (Throwable t) {
            System.err.println("[InkRealm] authenticate failed: " + t);
            errorLabel.setText("账号服务暂时不可用，请稍后重试");
            return;
        }
        if (!r.ok) {
            if (!registerMode && errorLabel != null && (r.message.contains("账号不存在") || r.message.contains("密码不正确"))) {
                // 本机没有这个账号（或本机密码不同）：去山河中枢验证已注册账号，成功后在本地自动建档
                startCloudLogin(u, p, r.message);
                return;
            }
            errorLabel.setText(r.message);
            if (Assets.audio != null) Assets.audio.sfx("open", 0.8f, 0.5f);
            return;
        }
        if (registerMode) syncCloudQuietly(u, p);
        finishLogin(u, p);
    }

    private void startCloudLogin(final String u, final String p, final String fallback) {
        busy = true;
        if (errorLabel != null) { errorLabel.setColor(InkUI.TEXT_MUTED); errorLabel.setText("正在向山河中枢验证账号，请稍候…"); }
        final String lastLobby = game.settings.lastLobby, lastServer = game.settings.lastServer;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                java.util.List<String> list = CloudAuth.candidates(lastLobby, lastServer);
                for (int i = 0; i < list.size(); i++) {
                    CloudAuth.Result cr = CloudAuth.loginOrRegister(list.get(i), u, p);
                    if (cr.ok) {
                        final CloudAuth.Result okr = cr;
                        Gdx.app.postRunnable(new Runnable() { @Override public void run() { onCloudDone(okr, u, p); } });
                        return;
                    }
                    if (cr.reachable) {
                        final String msg = (cr.message == null || cr.message.isEmpty()) ? "账号或密码错误" : cr.message;
                        Gdx.app.postRunnable(new Runnable() { @Override public void run() { onCloudFail(msg, fallback); } });
                        return;
                    }
                }
                Gdx.app.postRunnable(new Runnable() { @Override public void run() { onCloudFail(fallback, fallback); } });
            }
        }, "InkCloudLogin");
        t.setDaemon(true);
        t.start();
    }

    private void onCloudFail(String msg, String fallback) {
        busy = false;
        if (errorLabel != null) {
            errorLabel.setColor(InkUI.VERMILION);
            errorLabel.setText(msg == null || msg.isEmpty() ? fallback : msg);
        }
        if (Assets.audio != null) Assets.audio.sfx("open", 0.8f, 0.5f);
    }

    private void onCloudDone(CloudAuth.Result cr, String u, String p) {
        busy = false;
        AccountManager.Result pr = AccountManager.provisionCloud(cr.name, p);
        if (!pr.ok) { onCloudFail(pr.message, pr.message); return; }
        String canonical = (pr.message == null || pr.message.isEmpty()) ? cr.name : pr.message;
        try {
            game.settings.lastLobby = CloudAuth.hostPort(cr.base);
            game.settings.save();
        } catch (Throwable ignored) {}
        if (userField != null) userField.setText(canonical);
        if (errorLabel != null) { errorLabel.setColor(InkUI.VERMILION); errorLabel.setText(" "); }
        finishLogin(canonical, p);
    }

    /** 注册成功后后台同步到山河中枢，失败不影响本机注册；之后各房间会自动向中枢同步。 */
    private void syncCloudQuietly(final String u, final String p) {
        final String lastLobby = game.settings.lastLobby, lastServer = game.settings.lastServer;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                java.util.List<String> list = CloudAuth.candidates(lastLobby, lastServer);
                for (int i = 0; i < list.size(); i++) {
                    CloudAuth.Result cr = CloudAuth.loginOrRegister(list.get(i), u, p);
                    if (cr.ok || cr.reachable) return;
                }
            }
        }, "InkCloudSync");
        t.setDaemon(true);
        t.start();
    }

    private void finishLogin(String u, String p) {
        try {
            game.settings.autoLogin = rememberLogin;
            Session.rememberByDefault = rememberLogin;
            Session.login(u, p, rememberLogin);
            game.settings.playerName = u;
            game.settings.save();
            prewarmNameGlyphs(u);
        } catch (Throwable t) {
            System.err.println("[InkRealm] post-login save failed (continuing): " + t);
        }
        try { stage.setKeyboardFocus(null); } catch (Throwable ignored) {}
        try { if (Gdx.input.isPeripheralAvailable(com.badlogic.gdx.Input.Peripheral.OnscreenKeyboard)) Gdx.input.setOnscreenKeyboardVisible(false); } catch (Throwable ignored) {}
        // Build the main menu on the render thread after the fade, so a slow device or an IME still closing
        // never leaves a half-torn login screen; any failure is logged and falls back to the login screen.
        leaveToRunnable(new Runnable() {
            @Override public void run() {
                try {
                    game.setScreenNow(new MainMenuScreen(game));
                } catch (Throwable t) {
                    System.err.println("[InkRealm] main menu open failed: " + t);
                    try { game.setScreenNow(new LoginScreen(game)); } catch (Throwable ignored) {}
                }
            }
        });
    }

    /** Lazily rasterises the user's own characters while the login screen is still alive (avoids texture churn on phones). */
    private static void prewarmNameGlyphs(String name) {
        try {
            for (int i = 0; i < name.length(); i++) {
                char c = name.charAt(i);
                Assets.b19.getData().getGlyph(c);
                Assets.t24.getData().getGlyph(c);
            }
        } catch (Throwable ignored) {}
    }

    @Override protected void drawBackground(float delta) {
        Gdx.gl.glClearColor(0.05f, 0.065f, 0.07f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        if (portrait) {
            drawCover(batch, bg, 0, 0, W, H);
            batch.setColor(0.04f, 0.055f, 0.06f, 0.36f);
            batch.draw(InkUI.whiteRegion, 0, 0, W, H);
            batch.setColor(0.04f, 0.055f, 0.06f, 0.30f);
            batch.draw(InkUI.whiteRegion, 0, 0, W, H * 0.30f);
        } else {
            drawCover(batch, bg, 0, 0, W, H);
            batch.setColor(0.045f, 0.06f, 0.065f, 0.40f);
            batch.draw(InkUI.whiteRegion, 0, 0, W, H);
            // dark wash on the left so the form glows like ink on a night scroll
            float edge = W * 0.62f;
            for (int i = 0; i < 16; i++) {
                float t = i / 15f;
                batch.setColor(0.045f, 0.06f, 0.065f, 0.94f * (1f - t));
                batch.draw(InkUI.whiteRegion, edge * t, 0, edge / 15f + 1f, H);
            }
            batch.setColor(0.045f, 0.06f, 0.065f, 0.94f);
            batch.draw(InkUI.whiteRegion, 0, 0, edge, H);
        }
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    static void drawCover(Batch batch, Texture tex, float dx, float dy, float dw, float dh) {
        float srcAspect = tex.getWidth() / (float) tex.getHeight(), dstAspect = dw / dh;
        if (srcAspect > dstAspect) {
            float sw = tex.getHeight() * dstAspect, sx = (tex.getWidth() - sw) / 2f;
            batch.draw(tex, dx, dy, dw, dh, (int) sx, 0, (int) sw, tex.getHeight(), false, false);
        } else {
            float sh = tex.getWidth() / dstAspect, sy = (tex.getHeight() - sh) * 0.42f;
            batch.draw(tex, dx, dy, dw, dh, 0, (int) sy, tex.getWidth(), (int) sh, false, false);
        }
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_title");
        stage.setKeyboardFocus(userField);
    }

    @Override public void hide() {
        if (Gdx.input.isPeripheralAvailable(com.badlogic.gdx.Input.Peripheral.OnscreenKeyboard)) Gdx.input.setOnscreenKeyboardVisible(false);
        super.hide();
    }

    @Override public void dispose() {
        super.dispose();
        bg.dispose(); icon.dispose();
    }
}
