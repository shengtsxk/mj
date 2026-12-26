package inkrealm.core;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 游戏内直登（手机/直接启动桌面版）使用的山河中枢统一账号验证：
 * 本机没有账号时，向山河中枢验证已注册账号并自动在本机建档，实现多设备/多房间同号登录。
 */
public final class CloudAuth {
    public static final class Result {
        public boolean ok = false;
        public boolean reachable = false;
        public String name = "";
        public String message = "";
        public String base = "";
    }

    private static final class Resp {
        boolean network = false;
        int code = 0;
        boolean ok = false;
        String name = "";
        String error = "";
    }

    private CloudAuth() {}

    public static String normalizeBase(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) return "";
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://" + s;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        int idx = s.indexOf("://");
        String scheme = s.substring(0, idx + 3), rest = s.substring(idx + 3);
        int slash = rest.indexOf('/');
        String host = slash >= 0 ? rest.substring(0, slash) : rest;
        if (!host.contains(":")) s = scheme + host + ":8790" + (slash >= 0 ? rest.substring(slash) : "");
        return s;
    }

    public static String hostPort(String base) {
        String s = normalizeBase(base);
        int idx = s.indexOf("://");
        if (idx < 0) return s;
        String rest = s.substring(idx + 3);
        int slash = rest.indexOf('/');
        return slash >= 0 ? rest.substring(0, slash) : rest;
    }

    /** 依次尝试：用户上次填写的中枢地址、最近房间同主机、本机/模拟器宿主、局域网与组网地址。 */
    public static List<String> candidates(String lastLobby, String lastServer) {
        List<String> out = new ArrayList<String>();
        add(out, lastLobby);
        if (lastServer != null) {
            String ls = lastServer.trim();
            int colon = ls.lastIndexOf(':');
            if (colon > 0) add(out, ls.substring(0, colon) + ":8790");
        }
        add(out, "127.0.0.1:8790");
        add(out, "10.0.2.2:8790");       // MuMu / 常见安卓模拟器访问宿主机的地址
        add(out, "192.168.10.4:8790");   // 本机局域网地址
        add(out, "26.56.115.133:8790");  // Radmin VPN 远程地址
        return out;
    }

    private static void add(List<String> out, String raw) {
        String n = normalizeBase(raw);
        if (n == null || n.isEmpty()) return;
        if (!out.contains(n)) out.add(n);
    }

    public static Result loginOrRegister(String rawBase, String user, String pass) {
        Result out = new Result();
        out.base = normalizeBase(rawBase);
        if (out.base.isEmpty()) { out.message = "未配置山河中枢地址"; return out; }
        Resp first = call(out.base, "login", user, pass);
        if (first.ok) {
            out.ok = true; out.reachable = true;
            out.name = (first.name == null || first.name.trim().isEmpty()) ? user : first.name.trim();
            return out;
        }
        if (!first.network) {
            out.reachable = false; out.message = first.error.isEmpty() ? "无法连接山河中枢" : first.error;
            return out;
        }
        out.reachable = true;
        if (first.error.contains("封禁") || first.error.contains("次数过多")) {
            out.message = first.error; return out;
        }
        // 中枢里还没有同名账号时自动开户（服务器端保证不会与已有账号重名）
        Resp second = call(out.base, "register", user, pass);
        if (second.ok) {
            out.ok = true;
            out.name = (second.name == null || second.name.trim().isEmpty()) ? user : second.name.trim();
            return out;
        }
        if (second.error.contains("已被注册") || second.error.contains("已存在")) {
            out.message = (first.error == null || first.error.isEmpty()) ? "账号或密码错误" : first.error;
        } else {
            out.message = (second.error == null || second.error.isEmpty()) ? "账号或密码错误" : second.error;
        }
        return out;
    }

    private static Resp call(String base, String action, String user, String pass) {
        Resp out = new Resp();
        HttpURLConnection c = null;
        try {
            URL url = new URL(base + "/api/auth/" + action);
            c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(1800);
            c.setReadTimeout(3500);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] body = ("{\"name\":\"" + esc(user) + "\",\"password\":\"" + esc(pass) + "\"}").getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = c.getOutputStream()) { os.write(body); }
            int code = c.getResponseCode();
            InputStream in = (code >= 200 && code < 300) ? c.getInputStream() : c.getErrorStream();
            String text = "";
            if (in != null) {
                try {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[2048]; int n;
                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                    text = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                } finally { try { in.close(); } catch (Throwable ignored) {} }
            }
            out.network = true;
            out.code = code;
            try {
                JsonValue j = new JsonReader().parse(text);
                if (j != null) {
                    out.ok = code >= 200 && code < 300 && j.getBoolean("ok", false);
                    out.error = j.getString("error", "");
                    JsonValue u = j.get("user");
                    if (u != null) out.name = u.getString("name", "");
                }
            } catch (Throwable ignored) {}
            if (!out.ok && out.error.isEmpty()) out.error = "账号或密码错误";
            return out;
        } catch (Throwable t) {
            out.network = false; out.ok = false; out.error = "无法连接山河中枢";
            return out;
        } finally {
            if (c != null) { try { c.disconnect(); } catch (Throwable ignored) {} }
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': b.append("\\\\"); break;
                case '"': b.append("\\\""); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.toString();
    }
}
