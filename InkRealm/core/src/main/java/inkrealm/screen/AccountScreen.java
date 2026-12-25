package inkrealm.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.AccountManager;
import inkrealm.core.Assets;
import inkrealm.core.InkFiles;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.core.Session;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkUI;
import inkrealm.ui.StackHolder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 账号管理：查看当前账号与本机账号列表，修改密码，退出/切换账号。桌面启动器与手机端通用。 */
public class AccountScreen extends InkScreen {
    private Texture bg;
    private final boolean mobile;
    private TextField oldField, newField, confirmField;
    private Label statusLabel;

    public AccountScreen(InkGame game) {
        super(game);
        mobile = PlatformHost.get().isMobile();
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        buildUi();
    }

    private static String dateText(long ms) {
        if (ms <= 0) return "—";
        try { return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(new Date(ms)); } catch (Throwable ignored) { return "—"; }
    }

    private void buildUi() {
        root.setFillParent(true);
        root.top();
        Table header = new Table();
        header.pad(12, 40, 8, 40);
        InkButton back = new InkButton("‹ 返 回", InkButton.PAPER, 20, true, 116, 42, new Runnable() {
            @Override public void run() { game.go(new MainMenuScreen(game)); }
        });
        header.add(back).width(116).height(42).padRight(20).bottom();
        Table tt = new Table();
        tt.add(InkUI.label("账 号 管 理", Assets.t46, InkUI.TEXT)).left();
        tt.row();
        tt.add(InkUI.label("当前账号 · 本机账号列表 · 修改密码 · 退出或切换账号", Assets.b16, InkUI.TEXT_MUTED)).left();
        header.add(tt).left().expandX();
        root.add(header).growX().row();

        Table body = new Table();
        body.padLeft(46).padRight(46).padBottom(26).top();

        // ---------------- left: current account + local account list
        StackHolder accCard = new StackHolder();
        accCard.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.95f), 1f);
        Table a = new Table();
        a.top().left(); a.pad(20, 28, 18, 28);
        a.add(InkUI.label("当 前 账 号", Assets.t32, InkUI.TEXT)).left().padBottom(10).row();
        final String uname = Session.username == null || Session.username.isEmpty() ? "未登录" : Session.username;
        String unameShow = uname.length() > 13 ? uname.substring(0, 12) + "…" : uname;
        char firstCh = uname.charAt(0);
        String initial = firstCh < 128 ? String.valueOf(firstCh).toUpperCase(Locale.ROOT) : "墨";
        Table nameRow = new Table();
        Table avatarT = new Table(); avatarT.add(InkUI.label(initial, Assets.t32, InkUI.PAPER_HI)).center();
        com.badlogic.gdx.scenes.scene2d.ui.Stack av = new com.badlogic.gdx.scenes.scene2d.ui.Stack();
        Image avBg = new Image(InkUI.patch22); avBg.setColor(InkUI.VERMILION.r, InkUI.VERMILION.g, InkUI.VERMILION.b, 0.95f);
        av.add(avBg); av.add(avatarT);
        nameRow.add(av).size(54).padRight(14);
        Table nt = new Table();
        nt.add(InkUI.label(unameShow, Assets.t32, InkUI.TEXT)).left().row();
        boolean remembered = Session.isRemembered();
        nt.add(InkUI.label(remembered ? "已开启下次自动登录 · 本机免密" : "本次会话登录 · 未保存自动登录", Assets.b16, remembered ? InkUI.CELADON_D : InkUI.TEXT_MUTED, true)).left().padTop(3);
        nameRow.add(nt).left();
        a.add(nameRow).width(440).left().padBottom(10).row();
        Image st = new Image(InkUI.brushRegion); st.setColor(InkUI.CELADON_D.r, InkUI.CELADON_D.g, InkUI.CELADON_D.b, 0.75f);
        a.add(st).width(150).height(8).left().padBottom(8).row();
        String regLine = "账号仅保存在本机 config/accounts.json；联机时用同一昵称密码进入世界，首次自动开户。";
        a.add(InkUI.label(regLine, Assets.b14, InkUI.TEXT_MUTED, true)).width(440).left().padBottom(10).row();

        Table actRow = new Table();
        InkButton logoutBtn = new InkButton("退 出 当 前 账 号", InkButton.DANGER, 18, false, 212, 42, new Runnable() {
            @Override public void run() { doLogout(); }
        });
        InkButton switchBtn = new InkButton("切 换 账 号", InkButton.CELADON, 18, true, 212, 42, new Runnable() {
            @Override public void run() { doLogout(); }
        });
        actRow.add(logoutBtn).width(212).height(42).padRight(12);
        actRow.add(switchBtn).width(212).height(42);
        a.add(actRow).width(440).left().padBottom(12).row();

        a.add(InkUI.label("本 机 账 号", Assets.t32, InkUI.TEXT)).left().padBottom(6).row();
        List<AccountManager.AccountInfo> list = AccountManager.listAccounts();
        int shown = 0;
        for (AccountManager.AccountInfo info : list) {
            if (shown >= 5) break;
            shown++;
            Table row = new Table();
            row.add(InkUI.label(info.name, Assets.b19, InkUI.TEXT)).left().padRight(8);
            if (info.current) row.add(InkUI.label("当前", Assets.b14, InkUI.VERMILION)).left().padRight(6);
            if (info.remember) row.add(InkUI.label("已记住", Assets.b14, InkUI.CELADON_D)).left();
            row.add().expandX();
            row.add(InkUI.label(dateText(info.created), Assets.b14, InkUI.TEXT_MUTED)).right();
            a.add(row).width(440).left().padBottom(5).row();
        }
        if (shown == 0) a.add(InkUI.label("暂无已保存的本机账号。", Assets.b16, InkUI.TEXT_MUTED)).left().row();
        if (list.size() > shown) a.add(InkUI.label("还有 " + (list.size() - shown) + " 个更早的账号（桌面启动器「账号管理」可查看全部）。", Assets.b14, InkUI.TEXT_MUTED, true)).width(440).left().padTop(4).row();
        accCard.content(a);
        body.add(accCard).width(520).height(520).top().left().padRight(26);

        // ---------------- right: change password
        StackHolder pwCard = new StackHolder();
        pwCard.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.95f), 1f);
        Table p = new Table();
        p.top().left(); p.pad(20, 28, 18, 28);
        p.add(InkUI.label("修 改 密 码", Assets.t32, InkUI.TEXT)).left().padBottom(4).row();
        p.add(InkUI.label("修改后旧密码立即失效，已记住的自动登录令牌会作废；需要重新登录一次以记住新密码。", Assets.b14, InkUI.TEXT_MUTED, true)).width(446).left().padBottom(14).row();
        p.add(InkUI.label("原密码", Assets.b16, InkUI.TEXT_MUTED)).left().padBottom(4).row();
        oldField = InkUI.textField("输入当前密码", 20, 446, 44, true);
        oldField.setMaxLength(40);
        p.add(oldField).width(446).height(44).left().padBottom(10).row();
        p.add(InkUI.label("新密码（至少 4 位）", Assets.b16, InkUI.TEXT_MUTED)).left().padBottom(4).row();
        newField = InkUI.textField("输入新密码", 20, 446, 44, true);
        newField.setMaxLength(40);
        p.add(newField).width(446).height(44).left().padBottom(10).row();
        p.add(InkUI.label("确认新密码", Assets.b16, InkUI.TEXT_MUTED)).left().padBottom(4).row();
        confirmField = InkUI.textField("再次输入新密码", 20, 446, 44, true);
        confirmField.setMaxLength(40);
        p.add(confirmField).width(446).height(44).left().padBottom(8).row();
        statusLabel = InkUI.label(" ", Assets.b16, InkUI.VERMILION);
        statusLabel.setAlignment(Align.left);
        p.add(statusLabel).width(446).height(24).left().padBottom(6).row();
        InkButton submit = new InkButton("确 认 修 改", InkButton.PRIMARY, 22, true, 446, 48, new Runnable() {
            @Override public void run() { doChangePassword(); }
        });
        p.add(submit).width(446).height(48).left().row();
        p.add(InkUI.label("安全提示：请勿把密码告诉他人；忘记密码时，无法从本机找回，请注册新账号重新开始。", Assets.b14, InkUI.TEXT_MUTED, true)).width(446).left().padTop(18).row();
        pwCard.content(p);
        body.add(pwCard).width(520).height(520).top().left();

        root.add(body).expand().fill().top().row();
        root.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ESCAPE) { game.go(new MainMenuScreen(game)); return true; }
                return false;
            }
        });
        stage.addActor(root);
    }

    private void doLogout() {
        Session.logout();
        game.go(new LoginScreen(game));
    }

    private void doChangePassword() {
        if (oldField == null || newField == null || confirmField == null) return;
        String oldP = oldField.getText() == null ? "" : oldField.getText();
        String newP = newField.getText() == null ? "" : newField.getText();
        String cfm = confirmField.getText() == null ? "" : confirmField.getText();
        if (newP.length() < 4) { statusLabel.setColor(InkUI.VERMILION); statusLabel.setText("新密码至少 4 位"); return; }
        if (!newP.equals(cfm)) { statusLabel.setColor(InkUI.VERMILION); statusLabel.setText("两次输入的新密码不一致"); return; }
        if (newP.equals(oldP)) { statusLabel.setColor(InkUI.VERMILION); statusLabel.setText("新密码不能与原密码相同"); return; }
        AccountManager.Result r = AccountManager.changePassword(Session.username, oldP, newP);
        if (!r.ok) { statusLabel.setColor(InkUI.VERMILION); statusLabel.setText(r.message == null ? "修改失败" : r.message); return; }
        // Re-issue the remembered token for the new salt so auto-login keeps working.
        boolean remember = game.settings.autoLogin && Session.isRemembered();
        if (remember) {
            Session.password = newP;
            Session.login(Session.username, newP, true);
        }
        oldField.setText(""); newField.setText(""); confirmField.setText("");
        statusLabel.setColor(InkUI.CELADON_D);
        statusLabel.setText("密码已修改" + (remember ? "，已重新保存自动登录" : ""));
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_title");
        stage.setKeyboardFocus(root);
    }

    @Override protected void drawBackground(float delta) {
        Gdx.gl.glClearColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        batch.setColor(1f, 1f, 1f, 0.34f);
        LoginScreen.drawCover(batch, bg, 0, 0, W, H);
        batch.setColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 0.86f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        if (bg != null) bg.dispose();
    }
}
