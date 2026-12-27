package inkrealm.screen;

import inkrealm.core.InkFiles;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import inkrealm.core.Assets;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;
import inkrealm.core.Session;
import inkrealm.net.MasterLobby;
import inkrealm.net.NetClient;
import inkrealm.ui.InkButton;
import inkrealm.ui.InkUI;
import inkrealm.ui.StackHolder;

/**
 * 联机大厅（1.8.0 远程联机版）：
 *  - 左侧「加入山河」：直接填服务器地址（IP:端口）+ 通行证账号密码，连接并启程（会记住上次的地址）。
 *  - 右侧「远程联机大厅」（新增）：填云昭·曦月主服务器地址（InkMaster，默认 HTTP 8790），刷新出大厅里
 *    正在运行的世界列表，点一下目标世界即自动把它的联机地址填进左侧，再点「连接并启程」即可。
 *    手机端与电脑端都能用，同一 Wi-Fi / Tailscale 组网 / 内网穿透 均可。
 */
public class MultiplayerScreen extends InkScreen {
    private static final Color LOBBY_MUTED = new Color(0.84f, 0.82f, 0.74f, 0.78f);
    private static final Color LOBBY_OK = new Color(0.93f, 0.91f, 0.86f, 0.96f);
    private static final Color LOBBY_ERR = new Color(1f, 0.64f, 0.52f, 1f);
    private static final int MAX_ROOM_ROWS = 4;

    private Texture bg;
    private TextField addrField, userField, passField, lobbyField;
    private Label stateLabel, localStatus, lobbyState;
    private Table roomTable;
    private InkButton refreshBtn;
    private boolean connecting = false;
    private boolean serverStarting = false;
    private boolean fetching = false;
    private boolean autoConnected = false;
    private InkButton autoBtn;
    private String pendingRoomId = "", pendingRoomName = "";
    private final boolean mobile;

    public MultiplayerScreen(InkGame game) {
        super(game);
        this.mobile = PlatformHost.get().isMobile();
        bg = new Texture(InkFiles.asset("ui/menu_bg.jpg"));
        buildUi();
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
        tt.add(InkUI.label("联 机 大 厅", Assets.t46, InkUI.TEXT)).left();
        tt.row();
        tt.add(InkUI.label("同游一幅山河 · 共享世界、聊天、好友与语音", Assets.b16, InkUI.TEXT_MUTED)).left();
        header.add(tt).left().expandX();
        root.add(header).growX().row();

        Table body = new Table();
        body.padLeft(46).padRight(46).padBottom(26).top();

        // ---------------- left: join card
        StackHolder card = new StackHolder();
        card.background(InkUI.patch22, new Color(1f, 0.985f, 0.955f, 0.94f), 1f);
        Table c = new Table();
        c.top().left(); c.pad(20, 28, 18, 28);
        c.add(InkUI.label("加 入 山 河", Assets.t32, InkUI.TEXT)).left().row();
        c.add(InkUI.label("首次进入某台服务器时，将用你输入的账号密码自动开户；再次进入则校验同一密码。", Assets.b14, InkUI.TEXT_MUTED, true)).width(540).left().padTop(2).padBottom(10).row();

        c.add(ffLabel("服务器地址")).left().padBottom(3).row();
        addrField = InkUI.textField(mobile ? "例如 192.168.10.8:25601（电脑 / 服务器 的 IP:端口）" : "例如 127.0.0.1:25570", 20, 540, 46, false);
        String last = game.settings.lastServer == null ? "" : game.settings.lastServer.trim();
        if (last.isEmpty() || (mobile && "127.0.0.1:25570".equals(last))) addrField.setText("");
        else addrField.setText(last);
        addrField.setMaxLength(64);
        c.add(addrField).width(540).height(46).left().padBottom(10).row();

        c.add(ffLabel("通行证账号")).left().padBottom(3).row();
        userField = InkUI.textField("2–16 位中英文 / 数字", 20, 540, 46, false);
        String preUser = Session.username != null && !Session.username.isEmpty() ? Session.username : (game.settings.playerName == null ? "" : game.settings.playerName);
        if (preUser == null || preUser.trim().isEmpty()) preUser = "墨客" + (100 + (int) (Math.random() * 900));
        userField.setText(preUser);
        userField.setMaxLength(16);
        c.add(userField).width(540).height(46).left().padBottom(10).row();

        c.add(ffLabel("通行证密码")).left().padBottom(3).row();
        passField = InkUI.textField("至少 4 位", 20, 540, 46, true);
        if (Session.password != null) passField.setText(Session.password);
        c.add(passField).width(540).height(46).left().padBottom(8).row();

        stateLabel = InkUI.label(" ", Assets.b16, InkUI.VERMILION);
        stateLabel.setAlignment(Align.left);
        c.add(stateLabel).width(540).height(24).left().padBottom(4).row();

        final InkButton connect = new InkButton("连 接 并 启 程", InkButton.PRIMARY, 28, true, 540, 56, new Runnable() {
            @Override public void run() { connect(); }
        });
        c.add(connect).width(540).height(56).padBottom(12).row();

        if (mobile) {
            // 手机端没有本地服务器，改为远程联机提示
            c.add(InkUI.label("手机远程联机提示：在右侧「远程联机大厅」刷新并点选世界；也可直接填服务器「IP:端口」，例如192.168.10.8:25601。", Assets.b16, InkUI.TEXT_MUTED, true)).width(540).left().padTop(2).row();
        } else {
            Table localRow = new Table();
            InkButton localBtn = new InkButton("开 启 本 地 服 务 器", InkButton.PAPER, 20, true, 236, 44, new Runnable() {
                @Override public void run() { startLocalServer(); }
            });
            localRow.add(localBtn).width(236).height(44).padRight(12);
            localStatus = InkUI.label("一键在本机开启联机房间", Assets.b16, InkUI.TEXT_MUTED, true);
            localRow.add(localStatus).width(292).left();
            c.add(localRow).width(540).left().padTop(2).row();
        }
        card.content(c);
        body.add(card).width(600).height(540).top().left().padRight(28);

        // ---------------- right: remote lobby card (1.8.0)
        StackHolder guide = new StackHolder();
        guide.background(InkUI.patch22, new Color(0.075f, 0.095f, 0.10f, 0.90f), 1f);
        Table g = new Table();
        g.top().left(); g.pad(18, 26, 14, 26);
        Image st = new Image(InkUI.brushRegion); st.setColor(InkUI.VERMILION_HI.r, InkUI.VERMILION_HI.g, InkUI.VERMILION_HI.b, 0.9f);
        g.add(st).width(130).height(10).left().padBottom(4).row();
        g.add(InkUI.label("远 程 联 机 大 厅", Assets.t46, InkUI.PAPER_HI)).left().padBottom(2).row();
        g.add(InkUI.label("填主服务器地址（山河中枢，端口默认 8790），刷新出大厅里正开着的世界，点一下即自动填入左侧地址。", Assets.b14, LOBBY_MUTED, true)).width(484).left().padBottom(8).row();

        Table lobbyRow = new Table();
        lobbyField = InkUI.textField("主服务器地址 例如 192.168.10.8:8790", 19, 320, 44, false);
        String lobby = game.settings.lastLobby == null ? "" : game.settings.lastLobby.trim();
        if (lobby.isEmpty()) lobby = MasterLobby.DEFAULT_ADDRESS;
        lobbyField.setText(lobby);
        lobbyField.setMaxLength(64);
        lobbyRow.add(lobbyField).width(320).height(44).padRight(10);
        refreshBtn = new InkButton("刷 新 房 间", InkButton.PAPER, 20, true, 154, 44, new Runnable() {
            @Override public void run() { refreshLobby(); }
        });
        lobbyRow.add(refreshBtn).width(154).height(44);
        g.add(lobbyRow).width(484).left().padBottom(4).row();

        lobbyState = InkUI.label("填入主服务器地址后点「刷新房间」", Assets.b16, LOBBY_MUTED);
        lobbyState.setAlignment(Align.left);
        g.add(lobbyState).width(484).height(24).left().padBottom(4).row();

        autoBtn = new InkButton(autoBtnText(), InkButton.PAPER, 16, false, 300, 32, new Runnable() {
            @Override public void run() {
                game.settings.autoConnect = !game.settings.autoConnect;
                game.settings.save();
                if (autoBtn != null) autoBtn.setText(autoBtnText());
                if (Assets.audio != null) Assets.audio.click();
            }
        });
        g.add(autoBtn).width(300).height(32).left().padBottom(6).row();

        roomTable = new Table();
        roomTable.top().left();
        g.add(roomTable).width(484).height(200).top().left().row();

        g.add(InkUI.label("同一 Wi-Fi 填电脑局域网 IP；异地填组网 IP（Tailscale 等）或穿透域名。", Assets.b14, LOBBY_MUTED, true)).width(484).left().padTop(4);
        guide.content(g);
        body.add(guide).width(536).height(540).top().left();

        root.add(body).expand().fill().top().row();
        root.addListener(new InputListener() {
            @Override public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == com.badlogic.gdx.Input.Keys.ESCAPE) { game.go(new MainMenuScreen(game)); return true; }
                if (keycode == com.badlogic.gdx.Input.Keys.ENTER) { connect(); return true; }
                return false;
            }
        });
        stage.addActor(root);
    }

    private Label ffLabel(String s) { return InkUI.label(s, Assets.b16, InkUI.TEXT_MUTED); }

    private String autoBtnText() {
        return game.settings.autoConnect ? "自动连服（上次世界）：开" : "自动连服（上次世界）：关";
    }

    private static String cut(String s, int max) {
        if (s == null) return "";
        s = s.trim();
        if (s.length() <= max) return s;
        return s.substring(0, Math.max(1, max - 1)) + "…";
    }

    private boolean parseAddress(String addr, String[] out, int defaultPort) {
        String a = addr == null ? "" : addr.trim();
        if (a.regionMatches(true, 0, "http://", 0, 7)) a = a.substring(7);
        else if (a.regionMatches(true, 0, "https://", 0, 8)) a = a.substring(8);
        int slash = a.indexOf('/');
        if (slash > 0) a = a.substring(0, slash);
        a = a.trim();
        if (a.isEmpty()) return false;
        String host = a; int port = defaultPort;
        int i = a.lastIndexOf(':');
        if (i > 0) {
            host = a.substring(0, i).trim();
            try { port = Integer.parseInt(a.substring(i + 1).trim()); } catch (Exception e) { return false; }
        }
        if (host.isEmpty() || port < 1 || port > 65535) return false;
        out[0] = host; out[1] = "" + port;
        return true;
    }

    private void connect() {
        if (connecting) return;
        final String addr = addrField.getText() == null ? "" : addrField.getText().trim();
        String[] hp = new String[2];
        int defPort = mobile ? 25601 : 25570;
        if (!parseAddress(addr, hp, defPort)) { stateLabel.setText("服务器地址格式应为 主机:端口，例如 " + (mobile ? "192.168.10.8:25601" : "127.0.0.1:25570")); return; }
        final String host = hp[0]; final int port = Integer.parseInt(hp[1]);
        final String u = userField.getText() == null ? "" : userField.getText().trim();
        final String p = passField.getText() == null ? "" : passField.getText();
        if (u.length() < 2 || u.length() > 16) { stateLabel.setText("账号长度需为 2–16 位"); return; }
        if (p.length() < 4) { stateLabel.setText("密码至少需要 4 位"); return; }
        connecting = true;
        stateLabel.setText("正在前往山河渡口 · " + host + ":" + port + " …");
        new Thread(new Runnable() {
            @Override public void run() {
                NetClient c = null; String err = null;
                try {
                    c = NetClient.connect(host, port, 4500);
                    c.auth(u, p, PlatformHost.get().getAppVersion());
                    NetClient.AuthResult r = c.awaitAuth(9000);
                    if (!r.ok) { err = r.message; c.disconnect(); c = null; }
                } catch (Throwable t) {
                    err = "无法连接 " + host + ":" + port + " — 请确认服务器已启动，且手机/电脑与它在同一 Wi-Fi、组网或穿透网络内";
                    if (c != null) c.disconnect(); c = null;
                }
                final NetClient fc = c; final String fe = err;
                Gdx.app.postRunnable(new Runnable() {
                    @Override public void run() {
                        connecting = false;
                        if (fc != null) {
                            game.settings.lastServer = host + ":" + port;
                            game.settings.playerName = u;
                            if (pendingRoomId != null && !pendingRoomId.isEmpty()) {
                                game.settings.lastRoomId = pendingRoomId;
                                game.settings.lastRoomName = pendingRoomName == null ? "" : pendingRoomName;
                            }
                            game.settings.save();
                            if (Assets.audio != null) Assets.audio.sfx("join", 1f, 0.9f);
                            game.startMultiWorld(fc);
                        } else {
                            stateLabel.setText(fe == null ? "连接失败，请稍后再试" : fe);
                            if (Assets.audio != null) Assets.audio.sfx("open", 0.8f, 0.6f);
                        }
                    }
                });
            }
        }, "InkConnect").start();
    }

    /** 1.9.0：向主服务器拉取世界房间列表；手填地址连不通时自动尝试本机 Tailscale 组网地址与 127.0.0.1。 */
    private void refreshLobby() {
        if (fetching) return;
        final String typed = lobbyField.getText() == null ? "" : lobbyField.getText().trim();
        if (typed.isEmpty()) {
            lobbyState.setColor(LOBBY_ERR);
            lobbyState.setText("请先填写主服务器地址，例如 " + MasterLobby.DEFAULT_ADDRESS);
            return;
        }
        fetching = true;
        refreshBtn.setDisabled(true);
        lobbyState.setColor(LOBBY_MUTED);
        lobbyState.setText("正在连接大厅 " + typed + " …");
        roomTable.clearChildren();
        new Thread(new Runnable() {
            @Override public void run() {
                final java.util.List<String> cands = MasterLobby.candidateAddresses(typed, true);
                MasterLobby.Result best = null;
                String used = typed;
                for (int i = 0; i < cands.size(); i++) {
                    final String c = cands.get(i);
                    if (i > 0) Gdx.app.postRunnable(new Runnable() {
                        @Override public void run() { lobbyState.setText("正在尝试组网 / 备用地址 " + c + " …"); }
                    });
                    MasterLobby.Result rr = MasterLobby.fetch(c);
                    if (rr.ok) { best = rr; used = c; break; }
                    if (best == null) best = rr;
                }
                final MasterLobby.Result res = best;
                final String usedAddr = used;
                Gdx.app.postRunnable(new Runnable() {
                    @Override public void run() {
                        fetching = false;
                        refreshBtn.setDisabled(false);
                        if (res != null && res.ok) {
                            String clean = usedAddr.replaceFirst("^https?://", "");
                            lobbyField.setText(clean);
                            game.settings.lastLobby = clean;
                            game.settings.save();
                            showRooms(res);
                        } else {
                            lobbyState.setColor(LOBBY_ERR);
                            lobbyState.setText(res == null ? "无法连接大厅" : res.error);
                        }
                    }
                });
            }
        }, "InkLobby").start();
    }

    private void showRooms(final MasterLobby.Result res) {
        int running = 0;
        for (int i = 0; i < res.rooms.size(); i++) if (res.rooms.get(i).running()) running++;
        String name = (res.serverName == null || res.serverName.isEmpty()) ? "云昭·曦月大厅" : res.serverName;
        lobbyState.setColor(LOBBY_OK);
        if (res.rooms.isEmpty()) {
            lobbyState.setText("已连接「" + name + "」· 大厅里还没有世界");
            roomTable.clearChildren();
            roomTable.add(InkUI.label("还没有世界。可打开网页后台（http://" + res.base.replaceFirst("^https?://", "") + "/admin）创建一个新世界。", Assets.b16, LOBBY_MUTED, true)).width(470).left().padTop(6);
            return;
        }
        int shown = Math.min(MAX_ROOM_ROWS, res.rooms.size());
        lobbyState.setText("已连接「" + name + "」· 共 " + res.rooms.size() + " 个世界 · " + running + " 个运行中" + (res.rooms.size() > shown ? "（显示前 " + shown + " 个）" : ""));
        roomTable.clearChildren();
        for (int i = 0; i < shown; i++) {
            final MasterLobby.Room r = res.rooms.get(i);
            roomTable.add(buildRoomRow(r)).width(484).height(50).left().padBottom(7).row();
        }
        autoConnectToLast(res);
    }

    /** 1.9.0：刷新成功后自动选中并连接「上次进入的世界」；没有记录则连第一个运行中的世界。 */
    private void autoConnectToLast(final MasterLobby.Result res) {
        if (!game.settings.autoConnect || autoConnected || connecting) return;
        MasterLobby.Room target = null;
        String lastId = game.settings.lastRoomId == null ? "" : game.settings.lastRoomId.trim();
        String lastName = game.settings.lastRoomName == null ? "" : game.settings.lastRoomName.trim();
        if (!lastId.isEmpty()) {
            for (int i = 0; i < res.rooms.size(); i++) {
                MasterLobby.Room r = res.rooms.get(i);
                if (r.running() && lastId.equals(r.id)) { target = r; break; }
            }
        }
        if (target == null && !lastName.isEmpty()) {
            for (int i = 0; i < res.rooms.size(); i++) {
                MasterLobby.Room r = res.rooms.get(i);
                if (r.running() && lastName.equals(r.name)) { target = r; break; }
            }
        }
        if (target == null) {
            for (int i = 0; i < res.rooms.size(); i++) {
                MasterLobby.Room r = res.rooms.get(i);
                if (r.running() && r.address != null && !r.address.isEmpty()) { target = r; break; }
            }
        }
        if (target == null) return;
        pendingRoomId = target.id == null ? "" : target.id;
        pendingRoomName = target.name == null ? "" : target.name;
        addrField.setText(target.address);
        game.settings.lastServer = target.address;
        game.settings.save();
        String u = userField.getText() == null ? "" : userField.getText().trim();
        String p = passField.getText() == null ? "" : passField.getText();
        if (u.length() < 2 || u.length() > 16 || p.length() < 4) {
            lobbyState.setText("已找到运行中的世界「" + cut(target.name, 12) + "」· 填好账号密码后点左侧「连接并启程」");
            return;
        }
        autoConnected = true;
        lobbyState.setText("自动连接「" + cut(target.name, 12) + "」· " + target.address + " …");
        if (Assets.audio != null) Assets.audio.sfx("join", 1f, 0.55f);
        connect();
    }

    private StackHolder buildRoomRow(final MasterLobby.Room r) {
        final boolean on = r.running();
        StackHolder row = new StackHolder();
        row.background(InkUI.patch12, on ? new Color(1f, 0.985f, 0.955f, 0.96f) : new Color(1f, 0.985f, 0.955f, 0.52f), 1f);
        Table t = new Table();
        t.pad(0, 16, 0, 14);
        Table info = new Table();
        info.left();
        info.add(InkUI.label(cut(r.name == null || r.name.isEmpty() ? r.id : r.name, 16), Assets.b19, on ? InkUI.TEXT : InkUI.TEXT_MUTED)).left().row();
        String world = (r.worldName == null || r.worldName.isEmpty()) ? r.worldType : r.worldName;
        String meta = cut(world, 8) + " · " + r.modeLabel()
                + (on ? (" · " + r.online + "/" + (r.maxPlayers <= 0 ? 32 : r.maxPlayers) + " 人在线") : (" · " + r.statusLabel()));
        info.add(InkUI.label(cut(meta, 30), Assets.b14, InkUI.TEXT_MUTED)).left().padTop(3).row();
        t.add(info).left().expandX().fillX();
        t.add(InkUI.label(on ? "进入 ›" : r.statusLabel(), Assets.b19, on ? InkUI.VERMILION : InkUI.TEXT_MUTED)).right().padLeft(6);
        row.content(t);
        row.setTouchable(Touchable.enabled);
        row.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event, float x, float y) {
                if (Assets.audio != null) Assets.audio.click();
                pickRoom(r);
            }
        });
        return row;
    }

    private void pickRoom(MasterLobby.Room r) {
        if (r.address == null || r.address.isEmpty()) {
            stateLabel.setText("这个世界没有可用的联机地址，请确认主服务器配置");
            return;
        }
        addrField.setText(r.address);
        pendingRoomId = r.id == null ? "" : r.id;
        pendingRoomName = r.name == null ? "" : r.name;
        game.settings.lastServer = r.address;
        game.settings.save();
        if (r.running()) stateLabel.setText("已选择「" + cut(r.name, 12) + "」· 点「连接并启程」进入");
        else stateLabel.setText("「" + cut(r.name, 12) + "」当前" + r.statusLabel() + "，请先让房主或管理员在后台启动它");
    }

    private void startLocalServer() {
        if (PlatformHost.get().isMobile()) { localStatus.setText("移动端请填写电脑 / 云服务器地址"); return; }
        String[] hp = new String[2];
        int port = 25570;
        if (parseAddress(addrField.getText(), hp, 25570)) port = Integer.parseInt(hp[1]);
        final int fport = port;
        if (serverStarting) return;
        if (PlatformHost.get().isLocalServerRunning(fport)) {
            localStatus.setText("本地服务器已在运行 ✓ 直接点击「连接并启程」");
            return;
        }
        serverStarting = true;
        localStatus.setText("正在启动本地服务器…");
        new Thread(new Runnable() {
            @Override public void run() {
                boolean started = false;
                try { started = PlatformHost.get().startLocalServer(fport); } catch (Throwable ignored) {}
                boolean up = false;
                long end = System.currentTimeMillis() + 9000;
                while (started && System.currentTimeMillis() < end) {
                    if (PlatformHost.get().isLocalServerRunning(fport)) { up = true; break; }
                    try { Thread.sleep(350); } catch (InterruptedException e) { break; }
                }
                final boolean fup = up;
                Gdx.app.postRunnable(new Runnable() {
                    @Override public void run() {
                        serverStarting = false;
                        if (fup) {
                            localStatus.setText("本地服务器已就绪 ✓ 端口 " + fport + "，点击「连接并启程」");
                            if (addrField.getText() == null || addrField.getText().trim().isEmpty()) addrField.setText("127.0.0.1:" + fport);
                            if (Assets.audio != null) Assets.audio.sfx("join", 1f, 0.7f);
                        } else {
                            localStatus.setText("未能启动本地服务器：请从发行包目录启动游戏（需 InkServer.jar）");
                        }
                    }
                });
            }
        }, "InkLocalServer").start();
    }

    @Override protected void onShown() {
        if (Assets.audio != null) Assets.audio.playMusic("bgm_title");
        stage.setKeyboardFocus(root);
        if (!PlatformHost.get().isMobile()) {
            String[] hp = new String[2];
            if (parseAddress(addrField.getText(), hp, 25570)) {
                int port = Integer.parseInt(hp[1]);
                try {
                    if (PlatformHost.get().isLocalServerRunning(port)) localStatus.setText("本地服务器已在运行 ✓ 直接点击「连接并启程」");
                } catch (Throwable ignored) {}
            }
        }
        // 1.9.0：手机 / 电脑进入联机大厅即自动刷新房间列表（连不通会自动尝试 Tailscale 组网地址与备用地址），随后自动连上次世界
        String lobby = lobbyField.getText() == null ? "" : lobbyField.getText().trim();
        if (lobby.isEmpty()) {
            String tn = MasterLobby.detectTailnetIp();
            lobby = tn.isEmpty() ? MasterLobby.DEFAULT_ADDRESS : (tn + ":" + MasterLobby.DEFAULT_HTTP_PORT);
            lobbyField.setText(lobby);
        }
        if (!autoConnected && !fetching) refreshLobby();
    }

    @Override protected void drawBackground(float delta) {
        Gdx.gl.glClearColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        Batch batch = stage.getBatch();
        float W = viewport.getWorldWidth(), H = viewport.getWorldHeight();
        batch.begin();
        batch.setProjectionMatrix(stage.getCamera().combined);
        batch.setColor(1f, 1f, 1f, 0.36f);
        LoginScreen.drawCover(batch, bg, 0, 0, W, H);
        batch.setColor(InkUI.PAPER.r, InkUI.PAPER.g, InkUI.PAPER.b, 0.85f);
        batch.draw(InkUI.whiteRegion, 0, 0, W, H);
        batch.setColor(0.35f, 0.44f, 0.42f, 0.055f);
        batch.draw(InkUI.circleRegion, W * 0.7f + (float) Math.sin(elapsed * 0.1f) * 24f, H * 0.45f, W * 0.5f, W * 0.5f);
        batch.setColor(1f, 1f, 1f, 1f);
        batch.end();
    }

    @Override public void dispose() {
        super.dispose();
        bg.dispose();
    }
}