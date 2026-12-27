package inkrealm.launcher;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 桌面启动器访问「云昭·曦月 · 山河中枢」主服务器（InkMaster HTTP 8790）的轻量客户端：
 * 账号自动同步、在线状态心跳、好友列表/添加/删除、在线旅人列表。
 */
public final class MasterClient {
    public static class AuthResult {
        public boolean ok = false;
        public String token = "", user = "", error = "";
    }
    public static class Friend {
        public String name = "", room = "";
        public boolean online = false;
    }
    public static class OnlinePlayer {
        public String name = "", status = "", room = "";
    }
    public static class FriendsResult {
        public boolean ok = false;
        public String error = "";
        public final List<Friend> friends = new ArrayList<Friend>();
    }
    public static class OnlineResult {
        public boolean ok = false;
        public String error = "";
        public int count = 0;
        public final List<OnlinePlayer> players = new ArrayList<OnlinePlayer>();
    }
    public static class StatusResult {
        public boolean ok = false;
        public String error = "", name = "", version = "";
        public int onlinePlayers = 0, accounts = 0;
    }
    public static class Result {
        public boolean ok = false;
        public String error = "";
    }

    private MasterClient() {}

    /** 把用户输入整理成 http(s)://host:port；未写端口时默认 8790。 */
    public static String normalizeBase(String addr) {
        String a = addr == null ? "" : addr.trim();
        if (a.isEmpty()) return "";
        boolean https = a.regionMatches(true, 0, "https://", 0, 8);
        if (!https && !a.regionMatches(true, 0, "http://", 0, 7)) a = "http://" + a;
        int schemeEnd = a.indexOf("://") + 3;
        int slash = a.indexOf('/', schemeEnd);
        if (slash > 0) a = a.substring(0, slash);
        while (a.endsWith("/")) a = a.substring(0, a.length() - 1);
        String scheme = https ? "https://" : "http://";
        String rest = a.substring(schemeEnd);
        if (rest.isEmpty()) return "";
        if (rest.indexOf(':') < 0 && !https) a = a + ":8790";
        return a;
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            try { in.close(); } catch (Exception ignored) {}
        }
    }

    private static Map<String, Object> request(String method, String url, String token, String jsonBody) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(4500);
        c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "InkLauncher/1.9.1 (+friends)");
        c.setRequestProperty("Accept", "application/json");
        if (token != null && !token.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + token);
        if (jsonBody != null) {
            byte[] data = jsonBody.getBytes(StandardCharsets.UTF_8);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            OutputStream os = c.getOutputStream();
            try { os.write(data); } finally { try { os.close(); } catch (Exception ignored) {} }
        }
        int code = c.getResponseCode();
        String body = readAll(code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream());
        Map<String, Object> root;
        try { root = MiniJson.obj(MiniJson.parse(body)); } catch (Throwable t) { root = new LinkedHashMap<String, Object>(); }
        if (code < 200 || code >= 300 || !Boolean.TRUE.equals(root.get("ok"))) {
            String msg = MiniJson.str(root.get("error"), "");
            if (msg.isEmpty()) msg = code == 401 ? "登录已过期，请重新登录好友面板" : "服务器返回 HTTP " + code;
            throw new IOException(msg);
        }
        return root;
    }

    private static String json(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return MiniJson.stringify(m);
    }

    private static String friendly(Throwable e) {
        String m = e.getMessage() == null ? e.toString() : e.getMessage();
        if (m.contains("Connection refused") || m.contains("ConnectException")) return "无法连接山河中枢（请确认地址与主服务器已启动）";
        if (m.contains("timed out") || m.contains("Timeout")) return "连接山河中枢超时，请检查网络或地址";
        if (m.contains("UnknownHost")) return "找不到主机，请检查中枢地址";
        return m;
    }

    public static AuthResult loginOrRegister(String baseAddr, String user, String pass) {
        AuthResult out = new AuthResult();
        String base = normalizeBase(baseAddr);
        if (base.isEmpty()) { out.error = "请填写山河中枢地址（例如 192.168.10.8:8790）"; return out; }
        String firstErr = "";
        try {
            Map<String, Object> r = request("POST", base + "/api/auth/login", null, json("name", user, "password", pass));
            out.ok = true;
            out.token = MiniJson.str(r.get("token"), "");
            out.user = MiniJson.str(r.get("user"), user) + "";
            Map<String, Object> u = MiniJson.obj(r.get("user"));
            if (!u.isEmpty()) out.user = MiniJson.str(u.get("name"), user);
            return out;
        } catch (Exception e) { firstErr = friendly(e); }
        // 中枢里还没有同名账号时自动开户，密码与本机账号保持一致；若只是密码不对则原样返回错误。
        try {
            Map<String, Object> r = request("POST", base + "/api/auth/register", null, json("name", user, "password", pass));
            out.ok = true;
            out.token = MiniJson.str(r.get("token"), "");
            out.user = user;
            return out;
        } catch (Exception e2) {
            String second = friendly(e2);
            out.error = second.contains("已被注册") || second.contains("已存在") ? firstErr : second;
            return out;
        }
    }

    public static Result presence(String baseAddr, String token, String status, String room) {
        Result out = new Result();
        try {
            request("POST", normalizeBase(baseAddr) + "/api/presence", token, json("status", status == null ? "online" : status, "room", room == null ? "" : room, "client", "launcher"));
            out.ok = true;
        } catch (Exception e) { out.error = friendly(e); }
        return out;
    }

    public static FriendsResult listFriends(String baseAddr, String token) {
        FriendsResult out = new FriendsResult();
        try {
            Map<String, Object> r = request("GET", normalizeBase(baseAddr) + "/api/friends/list", token, null);
            out.ok = true;
            for (Object o : MiniJson.list(r.get("friends"))) {
                Map<String, Object> f = MiniJson.obj(o);
                Friend fr = new Friend();
                fr.name = MiniJson.str(f.get("name"), "");
                fr.online = Boolean.TRUE.equals(f.get("online"));
                fr.room = MiniJson.str(f.get("room"), "");
                if (!fr.name.isEmpty()) out.friends.add(fr);
            }
        } catch (Exception e) { out.error = friendly(e); }
        return out;
    }

    public static OnlineResult listOnline(String baseAddr) {
        OnlineResult out = new OnlineResult();
        try {
            Map<String, Object> r = request("GET", normalizeBase(baseAddr) + "/api/online", null, null);
            out.ok = true;
            out.count = (int) MiniJson.num(r.get("count"), 0);
            for (Object o : MiniJson.list(r.get("players"))) {
                Map<String, Object> p = MiniJson.obj(o);
                OnlinePlayer op = new OnlinePlayer();
                op.name = MiniJson.str(p.get("name"), "");
                op.status = MiniJson.str(p.get("status"), "");
                op.room = MiniJson.str(p.get("room"), "");
                if (!op.name.isEmpty()) out.players.add(op);
            }
        } catch (Exception e) { out.error = friendly(e); }
        return out;
    }

    public static Result addFriend(String baseAddr, String token, String name) {
        Result out = new Result();
        try {
            request("POST", normalizeBase(baseAddr) + "/api/friends/add", token, json("name", name));
            out.ok = true;
        } catch (Exception e) { out.error = friendly(e); }
        return out;
    }

    public static Result removeFriend(String baseAddr, String token, String name) {
        Result out = new Result();
        try {
            request("POST", normalizeBase(baseAddr) + "/api/friends/remove", token, json("name", name));
            out.ok = true;
        } catch (Exception e) { out.error = friendly(e); }
        return out;
    }

    public static StatusResult status(String baseAddr) {
        StatusResult out = new StatusResult();
        try {
            Map<String, Object> r = request("GET", normalizeBase(baseAddr) + "/api/status", null, null);
            out.ok = true;
            out.name = MiniJson.str(r.get("name"), "山河中枢");
            out.version = MiniJson.str(r.get("version"), "");
            out.onlinePlayers = (int) MiniJson.num(r.get("onlinePlayers"), 0);
            out.accounts = (int) MiniJson.num(r.get("accounts"), 0);
        } catch (Exception e) { out.error = friendly(e); }
        return out;
    }
}
