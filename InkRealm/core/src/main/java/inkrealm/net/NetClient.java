package inkrealm.net;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import inkrealm.core.Session;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Line-delimited JSON TCP client for InkRealm multiplayer (chat, friends, voice relay, world edits). */
public class NetClient {
    public static class AuthResult { public boolean ok; public String message = ""; }
    public static class MoveEvent { public String name; public float x, y, z, yaw, pitch; public boolean moving; }
    public static class ChatEvent { public String from, text; public long ts; }
    public static class DmEvent { public String from, text; public long ts; }
    public static class VoiceEvent { public String from, data; }
    public static class BlockEvent { public int x, y, z, id; }

    public interface Listener { void onDisconnected(String reason); }

    public final String host;
    public final int port;
    private Socket socket;
    private BufferedReader reader;
    private BufferedWriter writer;
    private Thread readThread;
    private volatile boolean clientClosed = false;
    public volatile boolean connected = false;
    public volatile Listener listener;

    private final Object authLock = new Object();
    public volatile int authState = 0; // 0 waiting, 1 ok, -1 error
    public volatile String authMsg = "";

    public volatile long seed = 1L;
    public volatile String worldType = "shanshui";
    public volatile float timeOfDay = 0.34f;
    public volatile String mode = "creative";
    public volatile String serverName = "云昭·曦月服务器";
    public volatile String motd = "";
    public volatile String username = "";
    /** 1.9.1: true when this client is the room owner (first to enter / inherited on owner leave). */
    public volatile boolean isOwner = false;
    public volatile JsonValue edits;
    public volatile JsonValue social;
    public volatile int socialVersion = 0;

    private final Array<String> players = new Array<String>();
    private final Array<MoveEvent> moveQueue = new Array<MoveEvent>();
    private final Array<ChatEvent> chatQueue = new Array<ChatEvent>();
    private final Array<DmEvent> dmQueue = new Array<DmEvent>();
    private final Array<VoiceEvent> voiceQueue = new Array<VoiceEvent>();
    private final Array<String> joinedQueue = new Array<String>();
    private final Array<String> leftQueue = new Array<String>();
    private final Array<String> friendReqQueue = new Array<String>();
    private final Array<String> friendEventQueue = new Array<String>();
    private final Array<BlockEvent> blockQueue = new Array<BlockEvent>();
    private volatile String kickMsg = "";
    private final Object lock = new Object();

    private NetClient(String host, int port, Socket socket) throws IOException {
        this.host = host; this.port = port; this.socket = socket;
        this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        this.connected = true;
    }

    public static NetClient connect(String host, int port, int timeoutMs) throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), timeoutMs);
        s.setTcpNoDelay(true);
        s.setSoTimeout(0);
        NetClient c = new NetClient(host, port, s);
        c.startReader();
        return c;
    }

    private void startReader() {
        readThread = new Thread(new Runnable() { @Override public void run() { readLoop(); } }, "InkNetReader");
        readThread.setDaemon(true);
        readThread.start();
    }

    private void readLoop() {
        String reason = "与服务器的连接已断开";
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) continue;
                JsonValue msg;
                try { msg = new JsonReader().parse(line); } catch (Throwable t) { continue; }
                if (msg != null) handle(msg);
                if (clientClosed) break;
            }
        } catch (Throwable t) {
            if (!clientClosed) reason = "网络连接中断";
        } finally {
            if (!clientClosed && kickMsg != null && !kickMsg.isEmpty()) reason = kickMsg;
            connected = false;
            boolean notify = false;
            synchronized (authLock) {
                if (authState == 0) { authState = -1; authMsg = clientClosed ? "已取消连接" : reason; notify = true; authLock.notifyAll(); }
            }
            if (!clientClosed) {
                final String r = reason;
                if (listener != null && Gdx.app != null) {
                    Gdx.app.postRunnable(new Runnable() { @Override public void run() { if (listener != null) listener.onDisconnected(r); } });
                } else if (listener != null) listener.onDisconnected(r);
            }
        }
    }

    private void handle(JsonValue m) {
        String t = m.getString("t", "");
        if ("auth_ok".equals(t)) {
            username = m.getString("name", username);
            serverName = m.getString("server", serverName);
            seed = m.getLong("seed", 1L);
            worldType = m.getString("worldType", "shanshui");
            timeOfDay = m.getFloat("time", 0.34f);
            mode = m.getString("mode", "creative");
            motd = m.getString("motd", "");
            edits = m.get("edits");
            social = m.get("social");
            isOwner = m.getBoolean("owner", false);
            socialVersion++;
            synchronized (lock) {
                players.clear();
                JsonValue pl = m.get("players");
                if (pl != null && pl.isArray()) for (JsonValue p = pl.child; p != null; p = p.next) players.add(p.asString());
            }
            synchronized (authLock) { authState = 1; authLock.notifyAll(); }
        } else if ("auth_err".equals(t)) {
            authMsg = m.getString("msg", "验证失败");
            synchronized (authLock) { authState = -1; authLock.notifyAll(); }
        } else if ("owner".equals(t)) {
            String n = m.getString("name", "");
            isOwner = n.equals(username) || n.equals(Session.username);
        } else if ("join".equals(t)) {
            String n = m.getString("name", "");
            synchronized (lock) { if (n.length() > 0 && !players.contains(n, false)) players.add(n); joinedQueue.add(n); }
        } else if ("leave".equals(t)) {
            String n = m.getString("name", "");
            synchronized (lock) { players.removeValue(n, false); leftQueue.add(n); }
        } else if ("block".equals(t)) {
            BlockEvent e = new BlockEvent();
            e.x = m.getInt("x", 0); e.y = m.getInt("y", 0); e.z = m.getInt("z", 0); e.id = m.getInt("id", 0);
            synchronized (lock) { blockQueue.add(e); while (blockQueue.size > 2000) blockQueue.removeIndex(0); }
        } else if ("kick".equals(t)) {
            kickMsg = m.getString("msg", "你已被移出房间");
            try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
        } else if ("time".equals(t)) {
            timeOfDay = m.getFloat("v", m.getFloat("time", timeOfDay));
        } else if ("moves".equals(t)) {
            JsonValue arr = m.get("list");
            if (arr != null && arr.isArray()) {
                synchronized (lock) {
                    for (JsonValue v = arr.child; v != null; v = v.next) {
                        MoveEvent e = new MoveEvent();
                        e.name = v.getString("n", "");
                        e.x = v.getFloat("x", 0); e.y = v.getFloat("y", 0); e.z = v.getFloat("z", 0);
                        e.yaw = v.getFloat("yaw", 0); e.pitch = v.getFloat("pitch", 0);
                        e.moving = v.getBoolean("m", false);
                        moveQueue.add(e);
                    }
                    while (moveQueue.size > 600) moveQueue.removeIndex(0);
                }
            }
        } else if ("chat".equals(t)) {
            ChatEvent e = new ChatEvent();
            e.from = m.getString("from", ""); e.text = m.getString("text", ""); e.ts = m.getLong("ts", System.currentTimeMillis());
            synchronized (lock) { chatQueue.add(e); while (chatQueue.size > 200) chatQueue.removeIndex(0); }
        } else if ("dm".equals(t)) {
            DmEvent e = new DmEvent();
            e.from = m.getString("from", ""); e.text = m.getString("text", ""); e.ts = m.getLong("ts", System.currentTimeMillis());
            synchronized (lock) { dmQueue.add(e); while (dmQueue.size > 100) dmQueue.removeIndex(0); }
        } else if ("voice".equals(t)) {
            VoiceEvent e = new VoiceEvent();
            e.from = m.getString("from", ""); e.data = m.getString("data", "");
            if (e.data != null && !e.data.isEmpty()) synchronized (lock) { voiceQueue.add(e); while (voiceQueue.size > 60) voiceQueue.removeIndex(0); }
        } else if ("social".equals(t)) {
            social = m.get("social");
            isOwner = m.getBoolean("owner", false);
            socialVersion++;
        } else if ("friend_req".equals(t)) {
            String from = m.getString("from", "");
            synchronized (lock) { friendReqQueue.add(from); }
        } else if ("friend_event".equals(t)) {
            synchronized (lock) { friendEventQueue.add(m.getString("text", "")); }
        }
    }

    public synchronized boolean sendRaw(String line) {
        if (writer == null || clientClosed) return false;
        try {
            writer.write(line); writer.write('\n'); writer.flush();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.toString();
    }

    public void auth(String user, String pass, String version) {
        sendRaw("{\"t\":\"auth\",\"user\":\"" + esc(user) + "\",\"pass\":\"" + esc(pass) + "\",\"ver\":\"" + esc(version) + "\"}");
    }

    public AuthResult awaitAuth(long timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        synchronized (authLock) {
            while (authState == 0) {
                long remain = end - System.currentTimeMillis();
                if (remain <= 0) break;
                try { authLock.wait(Math.min(remain, 400)); } catch (InterruptedException ignored) {}
                if (!connected && authState == 0) { authState = -1; authMsg = "无法连接服务器"; break; }
            }
        }
        AuthResult r = new AuthResult();
        r.ok = authState == 1;
        r.message = r.ok ? "" : (authMsg == null || authMsg.isEmpty() ? "等待服务器响应超时" : authMsg);
        return r;
    }

    public void ping() { sendRaw("{\"t\":\"ping\",\"ts\":" + System.currentTimeMillis() + "}"); }

    public void sendMove(float x, float y, float z, float yaw, float pitch, boolean moving) {
        sendRaw(String.format(Locale.US, "{\"t\":\"move\",\"x\":%.3f,\"y\":%.3f,\"z\":%.3f,\"yaw\":%.1f,\"pitch\":%.1f,\"m\":%s}", x, y, z, yaw, pitch, moving ? "true" : "false"));
    }

    public void sendBlock(int x, int y, int z, int id) {
        sendRaw("{\"t\":\"block\",\"x\":" + x + ",\"y\":" + y + ",\"z\":" + z + ",\"id\":" + id + "}");
    }

    public void sendChat(String text) { sendRaw("{\"t\":\"chat\",\"text\":\"" + esc(text) + "\"}"); }
    public void sendDm(String to, String text) { sendRaw("{\"t\":\"dm\",\"to\":\"" + esc(to) + "\",\"text\":\"" + esc(text) + "\"}"); }
    public void friendReq(String name) { sendRaw("{\"t\":\"friend_req\",\"name\":\"" + esc(name) + "\"}"); }
    public void friendAccept(String name) { sendRaw("{\"t\":\"friend_accept\",\"name\":\"" + esc(name) + "\"}"); }
    public void friendRemove(String name) { sendRaw("{\"t\":\"friend_remove\",\"name\":\"" + esc(name) + "\"}"); }
    public void sendVoice(String b64) { sendRaw("{\"t\":\"voice\",\"data\":\"" + b64 + "\"}"); }

    public String[] playersSnapshot() {
        synchronized (lock) { return players.toArray(String.class); }
    }

    public Array<MoveEvent> drainMoves() { synchronized (lock) { Array<MoveEvent> o = new Array<MoveEvent>(moveQueue); moveQueue.clear(); return o; } }
    public Array<ChatEvent> drainChats() { synchronized (lock) { Array<ChatEvent> o = new Array<ChatEvent>(chatQueue); chatQueue.clear(); return o; } }
    public Array<DmEvent> drainDms() { synchronized (lock) { Array<DmEvent> o = new Array<DmEvent>(dmQueue); dmQueue.clear(); return o; } }
    public Array<VoiceEvent> drainVoices() { synchronized (lock) { Array<VoiceEvent> o = new Array<VoiceEvent>(voiceQueue); voiceQueue.clear(); return o; } }
    public Array<String> drainJoined() { synchronized (lock) { Array<String> o = new Array<String>(joinedQueue); joinedQueue.clear(); return o; } }
    public Array<String> drainLeft() { synchronized (lock) { Array<String> o = new Array<String>(leftQueue); leftQueue.clear(); return o; } }
    public Array<String> drainFriendRequests() { synchronized (lock) { Array<String> o = new Array<String>(friendReqQueue); friendReqQueue.clear(); return o; } }
    public Array<String> drainFriendEvents() { synchronized (lock) { Array<String> o = new Array<String>(friendEventQueue); friendEventQueue.clear(); return o; } }
    public Array<BlockEvent> drainBlocks() { synchronized (lock) { Array<BlockEvent> o = new Array<BlockEvent>(blockQueue); blockQueue.clear(); return o; } }

    public synchronized void disconnect() {
        clientClosed = true;
        connected = false;
        try { if (writer != null) { writer.write("{\"t\":\"leave\"}\n"); writer.flush(); } } catch (Throwable ignored) {}
        try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
        synchronized (authLock) { if (authState == 0) { authState = -1; authMsg = "已取消连接"; authLock.notifyAll(); } }
    }
}
