package inkrealm.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.JsonValue;
import inkrealm.core.Assets;
import inkrealm.core.Session;
import inkrealm.net.NetClient;

/** Friends, requests, room roster and direct-message inbox overlay. */
public class SocialPanel extends StackHolder {
    public static final float PW = 940f, PH = 580f;
    /** 1.9.4: 点击好友/私信旁的「传音」按钮时，由游戏内聊天框预填 /w 名字 。 */
    public interface Whisper { void whisper(String name); }
    private final NetClient net;
    private final Runnable onClose;
    private final Whisper onWhisper;
    private float autoRefresh = 0f;
    private Table content;
    private TextField addField;
    private Label addStatus;
    private String lastSocialKey = "";

    public SocialPanel(NetClient net, Runnable onClose) {
        this(net, onClose, null);
    }

    public SocialPanel(NetClient net, Runnable onClose, Whisper onWhisper) {
        this.net = net; this.onClose = onClose; this.onWhisper = onWhisper;
        background(InkUI.patch28, new Color(1f, 0.985f, 0.955f, 0.97f), 1f);
        setSize(PW, PH);
        content = new Table();
        content.top().left();
        content.pad(22, 28, 20, 28);
        super.content(content);
        refresh();
    }

    private void shell() {
        content.clearChildren();
        Table head = new Table();
        head.add(InkUI.label("好 友 面 板", Assets.t46, InkUI.TEXT)).left().expandX();
        head.add(new InkButton("刷 新", InkButton.CELADON, 17, true, 82, 38, new Runnable() {
            @Override public void run() { lastSocialKey = ""; refresh(); }
        })).width(82).height(38).padRight(8);
        head.add(new InkButton("关 闭", InkButton.PAPER, 18, true, 92, 38, new Runnable() {
            @Override public void run() { if (onClose != null) onClose.run(); }
        })).width(92).height(38).right();
        content.add(head).width(880).padBottom(6).row();
        content.add(new ImageStroke(InkUI.CELADON_D)).width(170).height(8).left().padBottom(8).row();
    }

    @Override public void act(float delta) {
        super.act(delta);
        if (getStage() == null || net == null) return;
        autoRefresh += delta;
        if (autoRefresh < 1.6f) return;
        autoRefresh = 0f;
        // 正在输入好友账号时不打断用户；其余时间自动同步在线状态、房间旅人与收件箱
        if (addField != null && getStage().getKeyboardFocus() == addField) return;
        lastSocialKey = "";
        refresh();
    }

    public void refresh() {
        String key = net == null ? "offline" : (net.social == null ? "empty" : net.social.toString()) + "|" + net.playersSnapshot().length;
        if (key.equals(lastSocialKey) && content.getChildren().size > 0) return;
        lastSocialKey = key;
        String draft = addField == null ? "" : (addField.getText() == null ? "" : addField.getText());
        shell();
        if (net == null) {
            content.add(InkUI.label("单机模式", Assets.t32, InkUI.TEXT)).left().padTop(30).row();
            content.add(InkUI.label("联机进入好友的山河后，可在此添加好友、处理好友请求与查看私信。\n游戏内按 Enter 输入 /w 好友名 消息 可发送私信。", Assets.b19, InkUI.TEXT_MUTED, true)).width(860).left().padTop(8).row();
            return;
        }
        String me = net.username == null ? Session.username : net.username;
        JsonValue social = net.social;
        Table cols = new Table();
        cols.top();
        Table left = new Table();
        left.top().left();
        int onlineCount = 0, totalFriends = 0;
        java.util.List<String> onlineNames = new java.util.ArrayList<String>();
        java.util.List<String> offlineNames = new java.util.ArrayList<String>();
        if (social != null && social.has("friends")) {
            JsonValue fs = social.get("friends");
            for (JsonValue f = fs.child; f != null; f = f.next) {
                String fn0 = f.isObject() ? f.getString("name", "") : f.asString();
                if (fn0 == null || fn0.isEmpty()) continue;
                totalFriends++;
                if (f.isObject() && f.getBoolean("online", false)) { onlineCount++; onlineNames.add(fn0); }
                else offlineNames.add(fn0);
            }
        }
        left.add(InkUI.label("好 友 列 表（在线 " + onlineCount + " / 共 " + totalFriends + "）", Assets.t32, InkUI.TEXT)).left().padBottom(6).row();
        boolean hasFriend = false;
        java.util.List<String> sorted = new java.util.ArrayList<String>(onlineNames);
        sorted.addAll(offlineNames);
        for (final String fn : sorted) {
            boolean online = onlineNames.contains(fn);
            hasFriend = true;
            Table row = new Table();
            row.add(InkUI.label(online ? "●" : "○", Assets.b16, online ? InkUI.CELADON_D : InkUI.TEXT_MUTED)).padRight(8);
            row.add(InkUI.label(fn, Assets.b22, InkUI.TEXT)).left().padRight(8);
            row.add(InkUI.label(online ? "在线" : "离线", Assets.b14, online ? InkUI.CELADON_D : InkUI.TEXT_MUTED)).left().expandX();
            row.add(new InkButton("私信", InkButton.CELADON, 15, online, 64, 32, new Runnable() {
                @Override public void run() {
                    if (onWhisper != null) onWhisper.whisper(fn);
                    else setStatus("在聊天框输入 /w " + fn + " 消息 即可私信");
                }
            })).width(64).height(32).padRight(5);
            row.add(new InkButton("删除", InkButton.DANGER, 15, false, 64, 32, new Runnable() {
                @Override public void run() { net.friendRemove(fn); }
            })).width(64).height(32);
            left.add(row).width(500).left().padBottom(6).row();
        }
        if (!hasFriend) left.add(InkUI.label("还没有好友 · 在下方输入旅人名字发送请求，或在右侧房间列表中邀请。", Assets.b16, InkUI.TEXT_MUTED, true)).width(500).left().padBottom(6).row();
        left.add().height(8).row();
        left.add(InkUI.label("好 友 请 求", Assets.t32, InkUI.TEXT)).left().padBottom(6).row();
        boolean hasReq = false;
        if (social != null && social.has("requests")) {
            JsonValue rs = social.get("requests");
            for (JsonValue r = rs.child; r != null; r = r.next) {
                final String rn = r.asString();
                if (rn == null || rn.isEmpty()) continue;
                hasReq = true;
                Table row = new Table();
                row.add(InkUI.label(rn, Assets.b22, InkUI.TEXT)).left().expandX();
                row.add(new InkButton("接受", InkButton.CELADON, 16, true, 80, 34, new Runnable() {
                    @Override public void run() { net.friendAccept(rn); }
                })).width(80).height(34).padRight(6);
                row.add(new InkButton("忽略", InkButton.PAPER, 16, false, 76, 34, new Runnable() {
                    @Override public void run() { net.friendRemove(rn); }
                })).width(76).height(34);
                left.add(row).width(500).left().padBottom(6).row();
            }
        }
        if (!hasReq) left.add(InkUI.label("暂无待处理的好友请求。", Assets.b16, InkUI.TEXT_MUTED)).left().padBottom(6).row();
        left.add().height(4).row();
        left.add(InkUI.label("添 加 好 友", Assets.t32, InkUI.TEXT)).left().padBottom(6).row();
        Table addRow = new Table();
        addField = InkUI.textField("输入旅人的通行证账号", 18, 330, 44, false);
        addField.setMaxLength(16);
        if (draft != null && !draft.isEmpty()) { addField.setText(draft); addField.setCursorPosition(draft.length()); }
        addRow.add(addField).width(330).height(44).padRight(10);
        addRow.add(new InkButton("发送请求", InkButton.PRIMARY, 18, true, 140, 44, new Runnable() {
            @Override public void run() { doAdd(); }
        })).width(140).height(44);
        left.add(addRow).width(500).left().padBottom(4).row();
        addStatus = InkUI.label(" ", Assets.b16, InkUI.VERMILION);
        left.add(addStatus).width(500).left();
        cols.add(left).width(520).top().left().padRight(24);

        Table right = new Table();
        right.top().left();
        right.add(InkUI.label("房 间 旅 人", Assets.t32, InkUI.TEXT)).left().padBottom(6).row();
        String[] ps = net.playersSnapshot();
        int shown = 0;
        for (final String p : ps) {
            if (p == null || p.equals(me)) continue;
            shown++;
            Table row = new Table();
            row.add(InkUI.label(p, Assets.b19, InkUI.TEXT)).left().expandX();
            row.add(new InkButton("加好友", InkButton.PAPER, 15, false, 78, 32, new Runnable() {
                @Override public void run() { net.friendReq(p); setStatus("已向 " + p + " 发送好友请求"); }
            })).width(78).height(32);
            right.add(row).width(320).left().padBottom(5).row();
        }
        if (shown == 0) right.add(InkUI.label("此刻房间里只有你一位旅人。", Assets.b16, InkUI.TEXT_MUTED, true)).width(320).left().padBottom(6).row();
        right.add().height(10).row();
        right.add(InkUI.label("私 信 收 件 箱", Assets.t32, InkUI.TEXT)).left().padBottom(6).row();
        boolean hasMail = false;
        if (social != null && social.has("inbox")) {
            JsonValue inbox = social.get("inbox");
            int n = 0;
            for (JsonValue m = inbox.child; m != null && n < 6; m = m.next, n++) {
                String from = m.getString("from", "");
                String text = m.getString("text", "");
                if (from.isEmpty()) continue;
                hasMail = true;
                final String rep = from;
                Label l = InkUI.label(from + "：" + text, Assets.b16, InkUI.TEXT_MUTED, true);
                right.add(l).width(320).left().padBottom(2).row();
                right.add(new InkButton("回复 " + from, InkButton.CELADON, 14, true, 110, 28, new Runnable() {
                    @Override public void run() {
                        if (onWhisper != null) onWhisper.whisper(rep);
                    }
                })).width(110).height(28).left().padBottom(6).row();
            }
        }
        if (!hasMail) right.add(InkUI.label("暂无新私信。聊天框输入 /w 名字 内容 即可私信好友。", Assets.b16, InkUI.TEXT_MUTED, true)).width(320).left().row();
        right.add().expandY().row();
        right.add(InkUI.label("语音对讲：按住 V（手机为麦克风键）向房间内所有旅人传音；O 键开关此面板。", Assets.b14, InkUI.TEXT_MUTED, true)).width(320).left().padTop(8).row();
        cols.add(right).width(330).top().left();
        content.add(cols).width(880).top().row();
    }

    private void setStatus(String s) {
        if (addStatus != null) addStatus.setText(s == null ? " " : s);
    }

    private void doAdd() {
        if (addField == null) return;
        String n = addField.getText() == null ? "" : addField.getText().trim();
        if (n.length() < 2) { setStatus("请输入 2–16 位的好友账号"); return; }
        if (n.equals(net.username)) { setStatus("不能添加自己为好友"); return; }
        net.friendReq(n);
        addField.setText("");
        setStatus("已发送好友请求给 " + n);
    }

    /** Small brush-stroke rectangle used as section rule. */
    public static class ImageStroke extends com.badlogic.gdx.scenes.scene2d.Actor {
        private final Color c;
        public ImageStroke(Color c) { this.c = c; }
        @Override public void draw(com.badlogic.gdx.graphics.g2d.Batch batch, float pa) {
            batch.setColor(c.r, c.g, c.b, 0.85f * pa);
            batch.draw(InkUI.brushRegion, getX(), getY(), getWidth(), getHeight());
            batch.setColor(Color.WHITE);
        }
    }
}
