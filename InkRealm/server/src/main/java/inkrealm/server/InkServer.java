package inkrealm.server;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * InkRealm dedicated multiplayer server (TCP, line JSON protocol):
 * accounts (PBKDF2), shared deterministic world + edits, chat, friends, direct messages and voice relay.
 */
public final class InkServer {
    // ---------------- config / state
    private int port = 25570;
    private File dataDir = new File("server-data");
    private String serverName = "云昭·曦月 · 本地房间";
    private String motd = "松风入画，墨起山河。愿君在此方寸天地，筑亭听雨。";
    private long seed = 20261222L;
    private String worldType = "shanshui";
    private String mode = "creative";
    private volatile float timeOfDay = 0.34f;
    private String version = loadVersion();
    private int httpPort = 8788;          // HTTP status / health endpoint (0 disables)
    private String masterUrl = "";        // 山河中枢地址（统一账号验证；为空时退回单房间本地账号）
    private String configPath = "";
    private ServerSocket httpSocket;
    private final long startTime = System.currentTimeMillis();

    private final Object lock = new Object();
    private final Map<String, User> users = new LinkedHashMap<String, User>();
    private final Map<String, Client> online = new ConcurrentHashMap<String, Client>();
    /** 1.9.1: 房间房主（首个进入房间的旅人；离开时移交给下一位在线旅人），仅房主可开用作弊指令。 */
    private volatile String roomOwner = "";
    private final LinkedHashMap<Long, int[]> edits = new LinkedHashMap<Long, int[]>(); // key -> [x,y,z,id]
    private ServerSocket serverSocket;
    private volatile boolean running = true;
    private Thread acceptThread, tickThread, consoleThread;
    private final SecureRandom rng = new SecureRandom();

    /** Version comes from the bundled version.properties so hot-update builds can override it by replacing one entry. */
    private static String loadVersion() {
        try (java.io.InputStream in = InkServer.class.getResourceAsStream("/version.properties")) {
            if (in != null) {
                Properties p = new Properties();
                p.load(in);
                String v = p.getProperty("version", "").trim();
                if (!v.isEmpty()) return v;
            }
        } catch (Throwable ignored) {}
        return "1.9.0";
    }

    static final class User {
        String name, saltHex, hashHex;
        final List<String> friends = new ArrayList<String>();
        final List<String> requests = new ArrayList<String>();
        final List<String[]> inbox = new ArrayList<String[]>(); // [from, text, ts]
    }

    final class Client {
        final Socket socket;
        final BufferedReader in;
        final BufferedWriter out;
        volatile String name;
        volatile boolean authed = false;
        volatile boolean closed = false;
        volatile float x, y, z, yaw, pitch;
        volatile boolean moving = false, posKnown = false, moveDirty = false;
        volatile long lastSeen = System.currentTimeMillis();

        Client(Socket s) throws IOException {
            socket = s;
            in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
        }

        void send(String json) {
            if (closed) return;
            synchronized (this) {
                try { out.write(json); out.write('\n'); out.flush(); } catch (IOException e) { close(); }
            }
        }

        void close() {
            if (closed) return;
            closed = true;
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    public static void main(String[] args) {
        InkServer s = new InkServer();
        s.parseArgs(args);
        s.start();
    }

    private void parseArgs(String[] args) {
        // First locate --config (or fall back to ./conf/server.properties) and load its defaults; CLI flags win.
        for (int i = 0; i + 1 < args.length; i++) if ("--config".equals(args[i])) configPath = args[i + 1];
        if (configPath.isEmpty() && new File("conf/server.properties").isFile()) configPath = "conf/server.properties";
        if (!configPath.isEmpty()) loadConfig(new File(configPath));
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if (i + 1 >= args.length) break;
            String v = args[++i];
            if ("--port".equals(a)) port = parseInt(v, port);
            else if ("--http-port".equals(a)) httpPort = parseInt(v, httpPort);
            else if ("--config".equals(a)) { /* already loaded */ }
            else if ("--data".equals(a)) dataDir = new File(v);
            else if ("--seed".equals(a)) { try { seed = Long.parseLong(v); } catch (Exception ignored) {} }
            else if ("--world-type".equals(a)) worldType = v;
            else if ("--mode".equals(a)) mode = v;
            else if ("--name".equals(a)) serverName = v;
            else if ("--motd".equals(a)) motd = v;
            else if ("--time".equals(a)) { try { timeOfDay = Float.parseFloat(v); } catch (Exception ignored) {} }
            else if ("--version".equals(a)) version = v;
            else if ("--master".equals(a)) masterUrl = v == null ? "" : v.trim();
        }
    }

    /** Loads key=value server configuration (port, http-port, data, name, motd, seed, world-type, mode, time). */
    private void loadConfig(File f) {
        if (f == null || !f.isFile()) {
            if (!configPath.isEmpty()) System.err.println("[InkServer] 配置文件不存在，使用默认值: " + f);
            return;
        }
        Properties p = new Properties();
        try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (Exception e) {
            System.err.println("[InkServer] 读取配置失败 " + f + ": " + e);
            return;
        }
        if (p.getProperty("port") != null) port = parseInt(p.getProperty("port").trim(), port);
        if (p.getProperty("http-port") != null) httpPort = parseInt(p.getProperty("http-port").trim(), httpPort);
        if (p.getProperty("data") != null && !p.getProperty("data").trim().isEmpty()) dataDir = new File(p.getProperty("data").trim());
        if (p.getProperty("name") != null) serverName = p.getProperty("name").trim();
        if (p.getProperty("motd") != null) motd = p.getProperty("motd").trim();
        if (p.getProperty("world-type") != null) worldType = p.getProperty("world-type").trim();
        if (p.getProperty("mode") != null) mode = p.getProperty("mode").trim();
        if (p.getProperty("time") != null) { try { timeOfDay = Float.parseFloat(p.getProperty("time").trim()); } catch (Exception ignored) {} }
        if (p.getProperty("seed") != null) { try { seed = Long.parseLong(p.getProperty("seed").trim()); } catch (Exception ignored) {} }
        if (p.getProperty("master-url") != null) masterUrl = p.getProperty("master-url").trim();
        System.out.println("[InkServer] 已加载配置: " + f.getPath());
    }

    private static int parseInt(String s, int def) { try { return Integer.parseInt(s); } catch (Exception e) { return def; } }

    private void start() {
        try {
            dataDir.mkdirs();
            loadWorld();
            loadUsers();
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(port));
        } catch (Exception e) {
            System.err.println("[InkServer] 启动失败: " + e);
            System.exit(1);
        }
        System.out.println("==============================================");
        System.out.println(" 云昭·曦月 · InkRealm 联机服务器 v" + version);
        System.out.println(" 房间名称 : " + serverName);
        System.out.println(" 监听端口 : " + port + " (TCP 联机协议)");
        System.out.println(" 状态接口 : " + (httpPort > 0 ? "http://0.0.0.0:" + httpPort + "/health  /status" : "已关闭"));
        System.out.println(" 存档目录 : " + dataDir.getAbsolutePath());
        System.out.printf(Locale.US, " 世界种子 : %d (%s / %s)  已有改动 %d 处%n", seed, worldType, mode, edits.size());
        System.out.println("==============================================");
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() { @Override public void run() { shutdown(); } }));

        acceptThread = new Thread(new Runnable() { @Override public void run() { acceptLoop(); } }, "InkAccept");
        acceptThread.setDaemon(false);
        acceptThread.start();
        tickThread = new Thread(new Runnable() { @Override public void run() { tickLoop(); } }, "InkTick");
        tickThread.setDaemon(true);
        tickThread.start();
        startHttp();
        startConsole();
    }

    // ================================================================== HTTP status / health endpoint
    private void startHttp() {
        if (httpPort <= 0) return;
        try {
            httpSocket = new ServerSocket();
            httpSocket.setReuseAddress(true);
            httpSocket.bind(new InetSocketAddress(httpPort));
        } catch (Exception e) {
            System.err.println("[InkServer] HTTP 状态端口 " + httpPort + " 启动失败（不影响联机）: " + e);
            httpSocket = null;
            return;
        }
        Thread ht = new Thread(new Runnable() { @Override public void run() { httpLoop(); } }, "InkHttp");
        ht.setDaemon(true);
        ht.start();
    }

    private void httpLoop() {
        while (running && httpSocket != null && !httpSocket.isClosed()) {
            Socket s = null;
            try {
                s = httpSocket.accept();
                s.setSoTimeout(1800);
                handleHttp(s);
            } catch (Exception e) {
                if (running && !(e instanceof java.net.SocketTimeoutException)) { /* keep serving */ }
            } finally {
                if (s != null) try { s.close(); } catch (Exception ignored) {}
            }
        }
    }

    private void handleHttp(Socket s) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        String req = in.readLine();
        if (req == null) return;
        String line;
        int guard = 0;
        while ((line = in.readLine()) != null && !line.isEmpty() && guard++ < 64) { /* drain headers */ }
        String[] parts = req.split(" ");
        String method = parts.length > 0 ? parts[0].toUpperCase(Locale.ROOT) : "GET";
        String rawPath = parts.length > 1 ? parts[1] : "/";
        int q = rawPath.indexOf('?');
        String path = q >= 0 ? rawPath.substring(0, q) : rawPath;
        OutputStream out = s.getOutputStream();
        if ("OPTIONS".equals(method)) {
            writeHttp(out, 204, "text/plain; charset=utf-8", new byte[0]);
            return;
        }
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            writeHttp(out, 405, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"method not allowed\"}".getBytes(StandardCharsets.UTF_8));
            return;
        }
        if ("/health".equals(path) || "/status".equals(path) || "/api/status".equals(path)) {
            byte[] body = statusJson("/status".equals(path) || "/api/status".equals(path)).getBytes(StandardCharsets.UTF_8);
            writeHttp(out, 200, "application/json; charset=utf-8", "HEAD".equals(method) ? new byte[0] : body);
        } else if ("/motd".equals(path)) {
            byte[] body = (motd == null ? "" : motd).getBytes(StandardCharsets.UTF_8);
            writeHttp(out, 200, "text/plain; charset=utf-8", "HEAD".equals(method) ? new byte[0] : body);
        } else if ("/".equals(path) || "/index.html".equals(path)) {
            String html = "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                    + "<title>云昭·曦月 · InkRealm 服务器</title><style>body{margin:0;background:#f2ebdd;color:#1b2122;font-family:system-ui,'PingFang SC','Microsoft YaHei',sans-serif}"
                    + ".wrap{max-width:640px;margin:8vh auto;padding:34px 38px;background:#faf5ea;border-radius:18px;box-shadow:0 12px 40px rgba(20,30,30,.14)}"
                    + "h1{font-size:30px;margin:0 0 6px}p{color:#626b68;line-height:1.7}.tag{display:inline-block;padding:3px 10px;border-radius:99px;background:#3f5f55;color:#faf5ea;font-size:13px}"
                    + "code{background:#e9e0cf;padding:2px 7px;border-radius:6px}</style></head><body><div class=\"wrap\"><span class=\"tag\">● 运行中 · v" + esc(version) + "</span>"
                    + "<h1>云昭·曦月 · " + esc(serverName) + "</h1><p>" + esc(motd) + "</p><p>当前在线 <b>" + online.size() + "</b> 位旅人 ｜ 世界："
                    + esc(worldType) + " / " + esc(mode) + " ｜ 房间改动 " + edits.size() + " 处</p>"
                    + "<p>游戏内联机地址：<code>服务器IP:" + port + "</code><br>健康检查：<code>GET /health</code> ｜ 详细状态：<code>GET /status</code></p></div></body></html>";
            writeHttp(out, 200, "text/html; charset=utf-8", "HEAD".equals(method) ? new byte[0] : html.getBytes(StandardCharsets.UTF_8));
        } else {
            writeHttp(out, 404, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"not found\",\"endpoints\":[\"/\",\"/health\",\"/status\",\"/motd\"]}".getBytes(StandardCharsets.UTF_8));
        }
    }

    private String statusJson(boolean detailed) {
        long up = Math.max(0, (System.currentTimeMillis() - startTime) / 1000);
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"status\":\"ok\",\"ok\":true")
                .append(",\"name\":\"").append(esc(serverName)).append('"')
                .append(",\"version\":\"").append(esc(version)).append('"')
                .append(",\"online\":").append(online.size())
                .append(",\"uptimeSeconds\":").append(up)
                .append(",\"port\":").append(port)
                .append(",\"httpPort\":").append(httpPort)
                .append(",\"worldType\":\"").append(esc(worldType)).append('"')
                .append(",\"mode\":\"").append(esc(mode)).append('"')
                .append(",\"seed\":").append(seed)
                .append(",\"edits\":").append(edits.size())
                .append(",\"motd\":\"").append(esc(motd)).append('"');
        if (detailed) {
            sb.append(",\"players\":[");
            boolean first = true;
            for (String n : online.keySet()) {
                if (!first) sb.append(','); first = false;
                sb.append('"').append(esc(n)).append('"');
            }
            sb.append(']');
        }
        sb.append('}');
        return sb.toString();
    }

    private void writeHttp(OutputStream out, int code, String type, byte[] body) throws IOException {
        String reason = code == 200 ? "OK" : (code == 204 ? "No Content" : (code == 404 ? "Not Found" : (code == 405 ? "Method Not Allowed" : "OK")));
        String head = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Access-Control-Allow-Origin: *\r\n"
                + "Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.UTF_8));
        if (body.length > 0) out.write(body);
        out.flush();
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket s = serverSocket.accept();
                s.setTcpNoDelay(true);
                final Client c = new Client(s);
                Thread t = new Thread(new Runnable() { @Override public void run() { clientLoop(c); } }, "InkClient");
                t.setDaemon(true);
                t.start();
            } catch (Exception e) {
                if (running) System.err.println("[InkServer] accept: " + e);
            }
        }
    }

    // ================================================================== protocol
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

    private void clientLoop(Client c) {
        try {
            String line;
            while (running && !c.closed && (line = c.in.readLine()) != null) {
                c.lastSeen = System.currentTimeMillis();
                if (line.isEmpty()) continue;
                JsonValue m;
                try { m = new JsonReader().parse(line); } catch (Throwable t) { continue; }
                if (m == null) continue;
                handle(c, m);
            }
        } catch (Throwable ignored) {
        } finally {
            disconnect(c);
        }
    }

    private void handle(Client c, JsonValue m) {
        String t = m.getString("t", "");
        if ("ping".equals(t)) { c.send("{\"t\":\"pong\",\"ts\":" + m.getLong("ts", 0) + "}"); return; }
        if ("auth".equals(t)) { handleAuth(c, m); return; }
        if (!c.authed) return;
        switch (t) {
            case "move": {
                c.x = m.getFloat("x", c.x); c.y = m.getFloat("y", c.y); c.z = m.getFloat("z", c.z);
                c.yaw = m.getFloat("yaw", c.yaw); c.pitch = m.getFloat("pitch", c.pitch);
                c.moving = m.getBoolean("m", false);
                c.posKnown = true; c.moveDirty = true;
                break;
            }
            case "chat": {
                String text = clean(m.getString("text", ""), 160).trim();
                if (!text.isEmpty()) broadcast("{\"t\":\"chat\",\"from\":\"" + esc(c.name) + "\",\"text\":\"" + esc(text) + "\",\"ts\":" + System.currentTimeMillis() + "}");
                break;
            }
            case "block": {
                int x = m.getInt("x", 0), y = m.getInt("y", -1), z = m.getInt("z", 0), id = m.getInt("id", 0);
                if (y < 0 || y > 71 || id < 0 || id > 255 || Math.abs(x) > 8000000 || Math.abs(z) > 8000000) break;
                recordEdit(x, y, z, id);
                broadcastExcept(c, "{\"t\":\"block\",\"x\":" + x + ",\"y\":" + y + ",\"z\":" + z + ",\"id\":" + id + "}");
                break;
            }
            case "voice": {
                String data = m.getString("data", "");
                if (data != null && data.length() > 8 && data.length() <= 6000) broadcastExcept(c, "{\"t\":\"voice\",\"from\":\"" + esc(c.name) + "\",\"data\":\"" + data + "\"}");
                break;
            }
            case "friend_req": handleFriendReq(c, clean(m.getString("name", ""), 16).trim()); break;
            case "friend_accept": handleFriendAccept(c, clean(m.getString("name", ""), 16).trim()); break;
            case "friend_remove": handleFriendRemove(c, clean(m.getString("name", ""), 16).trim()); break;
            case "dm": handleDm(c, clean(m.getString("to", ""), 16).trim(), clean(m.getString("text", ""), 160).trim()); break;
            case "leave": c.close(); break;
            default: break;
        }
    }

    private static String clean(String s, int max) {
        if (s == null) return "";
        s = s.replace("\u0000", "");
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** 账号名归一化键：去首尾空白、全半角统一（NFKC）、英文不区分大小写。用于防止大小写/全半角重名。 */
    private static String nameKey(String n) {
        if (n == null) return "";
        String s = n.trim();
        try { s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC); } catch (Throwable ignored) {}
        return s.toLowerCase(Locale.ROOT);
    }

    /** 查找已注册账号：精确匹配优先，其次按归一化键匹配，保证 Alice / alice / Ａｌｉｃｅ 视为同一个账号。 */
    private User findUser(String raw) {
        if (raw == null) return null;
        User exact = users.get(raw);
        if (exact != null) return exact;
        String k = nameKey(raw);
        for (User u : users.values()) if (nameKey(u.name).equals(k)) return u;
        return null;
    }

    private static final class MasterAuthResult {
        boolean reachable, ok;
        String name = "", error = "";
    }

    /** 向山河中枢 /api/auth/login|register 验证账号；返回 reachable=是否连上中枢，ok=验证是否通过。 */
    private MasterAuthResult masterAuth(String action, String rawName, String pass) {
        MasterAuthResult out = new MasterAuthResult();
        if (masterUrl == null || masterUrl.trim().isEmpty()) return out;
        String base = masterUrl.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        java.net.HttpURLConnection conn = null;
        try {
            java.net.URL url = new java.net.URL(base + "/api/auth/" + action);
            conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(4500);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] body = ("{\"name\":\"" + esc(rawName) + "\",\"password\":\"" + esc(pass) + "\"}").getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(body.length);
            try (OutputStream os = conn.getOutputStream()) { os.write(body); }
            int code = conn.getResponseCode();
            java.io.InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String text = "";
            if (is != null) {
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096]; int n;
                while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                is.close();
                text = new String(bos.toByteArray(), StandardCharsets.UTF_8);
            }
            out.reachable = true;
            try {
                JsonValue j = new JsonReader().parse(text);
                if (j != null) {
                    out.ok = code >= 200 && code < 300 && j.getBoolean("ok", false);
                    out.error = j.getString("error", "");
                    JsonValue uj = j.get("user");
                    if (uj != null) out.name = uj.getString("name", "");
                }
            } catch (Exception ignored) {}
            if (out.ok && (out.name == null || out.name.isEmpty())) out.name = rawName;
            return out;
        } catch (Exception e) {
            out.reachable = false;
            out.ok = false;
            return out;
        } finally {
            if (conn != null) { try { conn.disconnect(); } catch (Exception ignored) {} }
        }
    }

    private User makeLocalUser(String uname, String pass) {
        User u = new User();
        u.name = uname;
        byte[] salt = new byte[16]; rng.nextBytes(salt);
        u.saltHex = hex(salt);
        u.hashHex = hex(pbkdf2(pass.toCharArray(), salt, 90000, 32));
        users.put(uname, u);
        saveUsers();
        return u;
    }

    private void handleAuth(Client c, JsonValue m) {
        if (c.authed) return;
        String inputName = clean(m.getString("user", ""), 16).trim();
        String name = inputName;
        String pass = m.getString("pass", "");
        String ver = clean(m.getString("ver", ""), 16);
        if (name.length() < 2 || name.length() > 16) { c.send("{\"t\":\"auth_err\",\"msg\":\"账号长度需为 2–16 位\"}"); return; }
        if (pass.length() < 4) { c.send("{\"t\":\"auth_err\",\"msg\":\"密码至少需要 4 位\"}"); return; }
        User u;
        boolean masterOk = false;
        String masterName = inputName;
        User existing = null;
        boolean localPassOk = false;
        synchronized (lock) {
            existing = findUser(inputName);
            if (existing != null) {
                byte[] salt = unhex(existing.saltHex);
                byte[] h = pbkdf2(pass.toCharArray(), salt, 90000, 32);
                localPassOk = MessageDigest.isEqual(h, unhex(existing.hashHex));
            }
        }
        if (!localPassOk && masterUrl != null && !masterUrl.isEmpty()) {
            // 房间本地没有该账号，或本地密码不匹配时，统一到山河中枢验证（实现同账号全服/多端登录）
            MasterAuthResult mr = masterAuth("login", inputName, pass);
            if (!mr.ok && mr.reachable && existing == null) {
                MasterAuthResult rr = masterAuth("register", inputName, pass);
                if (rr.ok) mr = rr;
                else if (mr.error.isEmpty() || (rr.error != null && rr.error.contains("已被注册"))) {
                    if (mr.error.isEmpty()) mr.error = rr.error;
                }
            }
            if (mr.ok) {
                masterOk = true;
                if (mr.name != null && !mr.name.trim().isEmpty()) masterName = mr.name.trim();
            } else if (mr.reachable) {
                String em = mr.error == null ? "" : mr.error.trim();
                if (!(em.contains("封禁") || em.contains("次数过多") || em.contains("昵称") || em.contains("密码长度"))) em = "通行证或密码不正确";
                c.send("{\"t\":\"auth_err\",\"msg\":\"" + esc(em) + "\"}");
                log("认证失败: " + inputName + " (山河中枢验证未通过)");
                return;
            }
            // 中枢不可达：已有账号走本地校验，新账号保留旧的自动开户兜底
        }
        synchronized (lock) {
            u = findUser(inputName);
            if (u == null) {
                if (masterOk) {
                    u = makeLocalUser(masterName, pass);
                    name = u.name;
                    log("旅人「" + u.name + "」已通过山河中枢验证并同步到本房间");
                } else if (existing != null) {
                    c.send("{\"t\":\"auth_err\",\"msg\":\"通行证或密码不正确\"}");
                    return;
                } else {
                    u = makeLocalUser(inputName, pass);
                    name = u.name;
                    log("新旅人「" + u.name + "」首次到访，已自动开户");
                }
            } else {
                name = u.name; // 登录统一归到注册时的原始名字，防止大小写/全半角重名
                if (masterOk) {
                    // 保留账号原本的昵称与社交数据，只把密码更新为中枢验证通过的凭证
                    byte[] salt = new byte[16]; rng.nextBytes(salt);
                    u.saltHex = hex(salt);
                    u.hashHex = hex(pbkdf2(pass.toCharArray(), salt, 90000, 32));
                    saveUsers();
                } else if (!localPassOk) {
                    c.send("{\"t\":\"auth_err\",\"msg\":\"通行证或密码不正确（若首次来访，请换一个未被注册的账号）\"}");
                    log("认证失败: " + inputName + " (与「" + u.name + "」重名或密码不匹配)");
                    return;
                }
            }
            if (online.containsKey(name)) {
                c.send("{\"t\":\"auth_err\",\"msg\":\"该通行证已在别处进入本房间\"}");
                return;
            }
            c.name = name; c.authed = true;
            online.put(name, c);
            if (roomOwner == null || roomOwner.isEmpty() || !online.containsKey(roomOwner)) roomOwner = name;
        }
        // build auth_ok
        StringBuilder sb = new StringBuilder(1024 + edits.size() * 22);
        sb.append("{\"t\":\"auth_ok\",\"name\":\"").append(esc(name)).append("\",\"server\":\"").append(esc(serverName))
          .append("\",\"seed\":").append(seed).append(",\"worldType\":\"").append(esc(worldType))
          .append("\",\"mode\":\"").append(esc(mode)).append("\",\"motd\":\"").append(esc(motd)).append("\",\"ver\":\"").append(esc(version)).append("\"")
          .append(",\"owner\":").append(name.equals(roomOwner) ? "true" : "false");
        sb.append(String.format(Locale.US, ",\"time\":%.4f", timeOfDay));
        sb.append(",\"players\":[");
        boolean first = true;
        for (String n : online.keySet()) {
            if (n.equals(name)) continue;
            if (!first) sb.append(','); first = false;
            sb.append('"').append(esc(n)).append('"');
        }
        sb.append("],\"edits\":[");
        synchronized (lock) {
            first = true;
            for (int[] e : edits.values()) {
                if (!first) sb.append(','); first = false;
                sb.append('[').append(e[0]).append(',').append(e[1]).append(',').append(e[2]).append(',').append(e[3]).append(']');
            }
        }
        sb.append("],\"social\":").append(socialJson(u));
        sb.append('}');
        c.send(sb.toString());
        // send current positions of players already in the room
        ArrayPositionsSnapshot snap = new ArrayPositionsSnapshot(online.values(), name);
        if (!snap.json.isEmpty()) c.send(snap.json);
        broadcastExcept(c, "{\"t\":\"join\",\"name\":\"" + esc(name) + "\"}");
        log("旅人「" + name + "」踏入山河（在线 " + online.size() + " 人）");
    }

    private static final class ArrayPositionsSnapshot {
        final String json;
        ArrayPositionsSnapshot(java.util.Collection<Client> cs, String exclude) {
            StringBuilder sb = new StringBuilder();
            boolean first = true;
            sb.append("{\"t\":\"moves\",\"list\":[");
            for (Client o : cs) {
                if (o == null || !o.authed || !o.posKnown || o.name.equals(exclude)) continue;
                if (!first) sb.append(','); first = false;
                sb.append(moveJson(o));
            }
            sb.append("]}");
            json = first ? "" : sb.toString();
        }
    }

    private static String moveJson(Client o) {
        return String.format(Locale.US, "{\"n\":\"%s\",\"x\":%.3f,\"y\":%.3f,\"z\":%.3f,\"yaw\":%.1f,\"pitch\":%.1f,\"m\":%s}",
                esc(o.name), o.x, o.y, o.z, o.yaw, o.pitch, o.moving ? "true" : "false");
    }

    private void disconnect(Client c) {
        c.close();
        if (c.authed && c.name != null) {
            boolean removed = online.remove(c.name, c);
            if (removed) {
                broadcast("{\"t\":\"leave\",\"name\":\"" + esc(c.name) + "\"}");
                if (c.name.equals(roomOwner)) {
                    roomOwner = online.isEmpty() ? "" : online.keySet().iterator().next();
                    if (!roomOwner.isEmpty()) broadcast("{\"t\":\"owner\",\"name\":\"" + esc(roomOwner) + "\"}");
                }
                log("旅人「" + c.name + "」暂别山河（在线 " + online.size() + " 人）");
            }
        }
    }

    private void broadcast(String json) {
        for (Client c : online.values()) if (c != null && c.authed) c.send(json);
    }

    private void broadcastExcept(Client except, String json) {
        for (Client c : online.values()) if (c != null && c != except && c.authed) c.send(json);
    }

    // ================================================================== social
    private String socialJson(User u) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"friends\":[");
        boolean first = true;
        synchronized (lock) {
            for (String f : u.friends) {
                if (!first) sb.append(','); first = false;
                boolean on = online.containsKey(f);
                sb.append("{\"name\":\"").append(esc(f)).append("\",\"online\":").append(on ? "true" : "false").append('}');
            }
            sb.append("],\"requests\":[");
            first = true;
            for (String r : u.requests) {
                if (!first) sb.append(','); first = false;
                sb.append('"').append(esc(r)).append('"');
            }
            sb.append("],\"inbox\":[");
            int start = Math.max(0, u.inbox.size() - 8);
            first = true;
            for (int i = start; i < u.inbox.size(); i++) {
                String[] msg = u.inbox.get(i);
                if (!first) sb.append(','); first = false;
                sb.append("{\"from\":\"").append(esc(msg[0])).append("\",\"text\":\"").append(esc(msg[1])).append("\",\"ts\":").append(msg[2]).append('}');
            }
            sb.append("]}");
        }
        return sb.toString();
    }

    private void pushSocial(String name) {
        Client c = online.get(name);
        User u;
        synchronized (lock) { u = users.get(name); }
        if (c != null && c.authed && u != null) c.send("{\"t\":\"social\",\"social\":" + socialJson(u) + "}");
    }

    private void friendEvent(String name, String text) {
        Client c = online.get(name);
        if (c != null && c.authed) c.send("{\"t\":\"friend_event\",\"text\":\"" + esc(text) + "\"}");
    }

    private void handleFriendReq(Client c, String targetName) {
        if (targetName.isEmpty() || targetName.equals(c.name)) { friendEvent(c.name, "不能添加自己为好友"); return; }
        boolean targetOnline = false; String note;
        synchronized (lock) {
            User me = users.get(c.name), target = users.get(targetName);
            if (target == null) { note = "找不到旅人「" + targetName + "」"; }
            else if (me.friends.contains(targetName)) note = "你们已经是好友了";
            else if (target.friends.contains(c.name)) note = "你们已经是好友了";
            else if (target.requests.contains(c.name)) note = "已发送过请求，等待对方接受";
            else {
                target.requests.add(c.name);
                saveUsers();
                note = "已向「" + targetName + "」发送好友请求";
                targetOnline = true;
            }
        }
        friendEvent(c.name, note);
        if (targetOnline) {
            Client tc = online.get(targetName);
            if (tc != null && tc.authed) tc.send("{\"t\":\"friend_req\",\"from\":\"" + esc(c.name) + "\"}");
            pushSocial(targetName);
        }
    }

    private void handleFriendAccept(Client c, String fromName) {
        boolean ok = false, other = false;
        synchronized (lock) {
            User me = users.get(c.name), from = users.get(fromName);
            if (me != null && from != null && me.requests.remove(fromName)) {
                if (!me.friends.contains(fromName)) me.friends.add(fromName);
                if (!from.friends.contains(c.name)) from.friends.add(c.name);
                saveUsers();
                ok = true; other = true;
            }
        }
        if (ok) {
            friendEvent(c.name, "你与「" + fromName + "」成为好友");
            friendEvent(fromName, "「" + c.name + "」接受了你的好友请求，你们成为好友");
            pushSocial(c.name); if (other) pushSocial(fromName);
        } else friendEvent(c.name, "没有来自「" + fromName + "」的待处理请求");
    }

    private void handleFriendRemove(Client c, String name) {
        boolean changed = false, hadRequest = false;
        synchronized (lock) {
            User me = users.get(c.name), other = users.get(name);
            if (me != null) {
                if (me.friends.remove(name)) changed = true;
                if (me.requests.remove(name)) { hadRequest = true; changed = true; }
                if (other != null) {
                    if (other.friends.remove(c.name)) changed = true;
                    other.requests.remove(c.name);
                }
                if (changed) saveUsers();
            }
        }
        if (changed) {
            friendEvent(c.name, hadRequest ? "已忽略「" + name + "」的好友请求" : "已将「" + name + "」移出好友列表");
            pushSocial(c.name); pushSocial(name);
        }
    }

    private void handleDm(Client c, String to, String text) {
        if (to.isEmpty() || text.isEmpty()) return;
        boolean isFriend, exists;
        synchronized (lock) {
            User me = users.get(c.name), target = users.get(to);
            isFriend = me != null && target != null && me.friends.contains(to);
            exists = target != null;
            if (isFriend) {
                target.inbox.add(new String[]{c.name, text, String.valueOf(System.currentTimeMillis())});
                while (target.inbox.size() > 30) target.inbox.remove(0);
                saveUsers();
            }
        }
        if (!exists) { friendEvent(c.name, "找不到旅人「" + to + "」"); return; }
        if (!isFriend) { friendEvent(c.name, "只能给好友发送私信 · 先按 O 添加对方为好友"); return; }
        Client tc = online.get(to);
        if (tc != null && tc.authed) {
            tc.send("{\"t\":\"dm\",\"from\":\"" + esc(c.name) + "\",\"text\":\"" + esc(text) + "\",\"ts\":" + System.currentTimeMillis() + "}");
            pushSocial(to);
        } else friendEvent(c.name, "「" + to + "」不在线，私信已存入对方的信箱");
    }

    // ================================================================== world state & tick
    private static long editKey(int x, int y, int z) {
        return (((long) x & 0xFFFFFFL) << 40) | (((long) y & 0xFFL) << 32) | ((long) z & 0xFFFFFFL);
    }

    private void recordEdit(int x, int y, int z, int id) {
        synchronized (lock) {
            edits.put(editKey(x, y, z), new int[]{x, y, z, id});
            try {
                Files.write(new File(dataDir, "edits.txt").toPath(),
                        (x + " " + y + " " + z + " " + id + "\n").getBytes(StandardCharsets.UTF_8),
                        java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
            } catch (Exception ignored) {}
        }
    }

    private void tickLoop() {
        long lastTimeSync = 0, lastWorldSave = System.currentTimeMillis();
        long lastTick = System.nanoTime();
        while (running) {
            try { Thread.sleep(50); } catch (InterruptedException e) { break; }
            long now = System.nanoTime();
            double dt = Math.min(0.2, (now - lastTick) / 1e9);
            lastTick = now;
            // advance shared clock (full day 20 minutes)
            timeOfDay += (float) (dt * (1.0 / 1200.0));
            if (timeOfDay >= 1f) timeOfDay -= 1f;
            // collect dirty movements
            List<Client> dirty = new ArrayList<Client>();
            for (Client c : online.values()) if (c != null && c.authed && c.posKnown && c.moveDirty) { dirty.add(c); c.moveDirty = false; }
            if (!dirty.isEmpty()) {
                for (Client recv : online.values()) {
                    if (recv == null || !recv.authed) continue;
                    StringBuilder sb = new StringBuilder(128);
                    sb.append("{\"t\":\"moves\",\"list\":[");
                    boolean first = true;
                    for (Client d : dirty) {
                        if (d.name.equals(recv.name)) continue;
                        if (!first) sb.append(','); first = false;
                        sb.append(moveJson(d));
                    }
                    sb.append("]}");
                    if (!first) recv.send(sb.toString());
                }
            }
            long ms = System.currentTimeMillis();
            if (ms - lastTimeSync > 900) {
                lastTimeSync = ms;
                broadcast(String.format(Locale.US, "{\"t\":\"time\",\"v\":%.4f}", timeOfDay));
            }
            if (ms - lastWorldSave > 30000) { lastWorldSave = ms; synchronized (lock) { saveWorld(); } }
            // prune dead clients whose sockets died silently
            for (Iterator<Map.Entry<String, Client>> it = online.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<String, Client> e = it.next();
                Client c = e.getValue();
                if (c == null || c.closed || c.socket.isClosed()) { it.remove(); broadcast("{\"t\":\"leave\",\"name\":\"" + esc(e.getKey()) + "\"}"); }
            }
        }
    }

    private void loadWorld() {
        File wf = new File(dataDir, "world.json");
        if (wf.exists()) {
            try {
                JsonValue root = new JsonReader().parse(new String(Files.readAllBytes(wf.toPath()), StandardCharsets.UTF_8));
                seed = root.getLong("seed", seed);
                worldType = root.getString("worldType", worldType);
                mode = root.getString("mode", mode);
                timeOfDay = root.getFloat("time", timeOfDay);
            } catch (Exception e) { System.err.println("[InkServer] world.json 读取失败: " + e); }
        }
        File ef = new File(dataDir, "edits.txt");
        if (ef.exists()) {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(ef), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String[] p = line.trim().split("\\s+");
                    if (p.length < 4) continue;
                    try {
                        int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]), z = Integer.parseInt(p[2]), id = Integer.parseInt(p[3]);
                        edits.put(editKey(x, y, z), new int[]{x, y, z, id});
                    } catch (Exception ignored) {}
                }
            } catch (Exception e) { System.err.println("[InkServer] edits.txt 读取失败: " + e); }
        }
    }

    private void saveWorld() {
        try {
            String json = String.format(Locale.US, "{\n  \"seed\": %d,\n  \"worldType\": \"%s\",\n  \"mode\": \"%s\",\n  \"time\": %.4f,\n  \"name\": \"%s\"\n}\n",
                    seed, esc(worldType), esc(mode), timeOfDay, esc(serverName));
            Files.write(new File(dataDir, "world.json").toPath(), json.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { System.err.println("[InkServer] saveWorld: " + e); }
    }

    private void loadUsers() {
        File f = new File(dataDir, "users.json");
        if (!f.exists()) return;
        try {
            JsonValue root = new JsonReader().parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            JsonValue us = root.get("users");
            if (us == null) return;
            for (JsonValue uj = us.child; uj != null; uj = uj.next) {
                User u = new User();
                u.name = uj.name;
                u.saltHex = uj.getString("salt", "");
                u.hashHex = uj.getString("hash", "");
                JsonValue fr = uj.get("friends"); if (fr != null) for (JsonValue v = fr.child; v != null; v = v.next) u.friends.add(v.asString());
                JsonValue rq = uj.get("requests"); if (rq != null) for (JsonValue v = rq.child; v != null; v = v.next) u.requests.add(v.asString());
                JsonValue ib = uj.get("inbox");
                if (ib != null) for (JsonValue v = ib.child; v != null; v = v.next) u.inbox.add(new String[]{v.getString("from", ""), v.getString("text", ""), String.valueOf(v.getLong("ts", 0))});
                users.put(u.name, u);
            }
        } catch (Exception e) { System.err.println("[InkServer] users.json 读取失败: " + e); }
    }

    private void saveUsers() {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\"users\":{\n");
        boolean first = true;
        for (User u : users.values()) {
            if (!first) sb.append(",\n"); first = false;
            sb.append("  \"").append(esc(u.name)).append("\":{\"salt\":\"").append(u.saltHex).append("\",\"hash\":\"").append(u.hashHex).append("\",\"friends\":[");
            for (int i = 0; i < u.friends.size(); i++) { if (i > 0) sb.append(','); sb.append('"').append(esc(u.friends.get(i))).append('"'); }
            sb.append("],\"requests\":[");
            for (int i = 0; i < u.requests.size(); i++) { if (i > 0) sb.append(','); sb.append('"').append(esc(u.requests.get(i))).append('"'); }
            sb.append("],\"inbox\":[");
            for (int i = 0; i < u.inbox.size(); i++) {
                String[] m = u.inbox.get(i);
                if (i > 0) sb.append(',');
                sb.append("{\"from\":\"").append(esc(m[0])).append("\",\"text\":\"").append(esc(m[1])).append("\",\"ts\":").append(m[2]).append('}');
            }
            sb.append("]}");
        }
        sb.append("\n}}\n");
        try {
            File tmp = new File(dataDir, "users.json.tmp");
            Files.write(tmp.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
            File target = new File(dataDir, "users.json");
            if (target.exists()) target.delete();
            if (!tmp.renameTo(target)) Files.write(target.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { System.err.println("[InkServer] saveUsers: " + e); }
    }

    // ================================================================== console & shutdown
    private void startConsole() {
        consoleThread = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    BufferedReader br = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
                    String line;
                    while (running && (line = br.readLine()) != null) {
                        String cmd = line.trim();
                        if (cmd.isEmpty()) continue;
                        if ("stop".equals(cmd) || "exit".equals(cmd) || "quit".equals(cmd)) { shutdown(); break; }
                        else if ("list".equals(cmd)) {
                            System.out.println("[InkServer] 在线 " + online.size() + " 人: " + online.keySet());
                        } else if (cmd.startsWith("say ")) {
                            String text = clean(cmd.substring(4), 160);
                            broadcast("{\"t\":\"chat\",\"from\":\"系统\",\"text\":\"" + esc(text) + "\",\"ts\":" + System.currentTimeMillis() + "}");
                            log("系统公告: " + text);
                        } else {
                            System.out.println("[InkServer] 控制台命令: list | say <消息> | stop");
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }, "InkConsole");
        consoleThread.setDaemon(true);
        consoleThread.start();
    }

    private void log(String msg) {
        System.out.println("[InkServer] " + msg);
    }

    private void shutdown() {
        if (!running) return;
        running = false;
        System.out.println("[InkServer] 正在保存并关闭房间…");
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        try { if (httpSocket != null) httpSocket.close(); } catch (Exception ignored) {}
        synchronized (lock) { saveWorld(); saveUsers(); }
        for (Client c : online.values()) { if (c != null) { try { c.send("{\"t\":\"kick\",\"msg\":\"服务器已关闭\"}"); } catch (Throwable ignored) {} c.close(); } }
        online.clear();
        System.out.println("[InkServer] 已安全关闭。");
    }

    // ================================================================== crypto
    private static byte[] pbkdf2(char[] pass, byte[] salt, int iters, int bytes) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pass, salt, iters, bytes * 8);
            SecretKeyFactory f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return f.generateSecret(spec).getEncoded();
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02x", x & 0xFF));
        return sb.toString();
    }

    private static byte[] unhex(String s) {
        if (s == null) return new byte[0];
        int n = s.length() / 2;
        byte[] out = new byte[n];
        for (int i = 0; i < n; i++) out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        return out;
    }
}
