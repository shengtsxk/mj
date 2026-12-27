package inkrealm.master;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.sun.management.OperatingSystemMXBean;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.GZIPOutputStream;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * 云昭·曦月 · InkRealm 大型单机主服务器（Master Server）
 * ------------------------------------------------------------
 * 一台电脑上的一体化网游中枢：
 *   · 账号系统（注册 / 登录 / 令牌会话 / PBKDF2 密码哈希 / 封禁 / 角色）
 *   · 大厅与世界房间调度（自动拉起、健康巡检、启停、重启、创建、销毁 InkServer 世界分片）
 *   · 社交（好友、世界频道聊天、在线状态心跳）
 *   · 内容分发（公告、更新源、资源仓库上传下载、云存档、排行榜）
 *   · 人物模型工坊（校验并托管自定义 JSON 模型，供启动器/游戏导入）
 *   · Web 管理后台 + 完整 REST API（见 docs/API接口文档.md）
 * 只依赖 JDK 17 与 lib/gdx-1.14.2.jar（JSON 读写），无需数据库，数据全部落在 data/ 目录。
 */
public final class MasterServer {
    static final String VERSION = "1.9.1";
    /** GitHub 仓库与 Release 稳定下载地址（每次发布覆盖同名资产，latest 永远指向最新版）。 */
    static final String GITHUB_REPO = "https://github.com/shengtsxk/mj";
    static final String GITHUB_DESKTOP_URL = GITHUB_REPO + "/releases/latest/download/InkRealm-Desktop.zip";
    static final String GITHUB_APK_URL = GITHUB_REPO + "/releases/latest/download/InkRealm.apk";
    static final SecureRandom RNG = new SecureRandom();
    static final JsonReader JSON = new JsonReader();
    static final String[] WORLD_TYPES = {"shanshui", "bamboo", "snow", "islands", "ocean", "desert", "jiangnan", "plateau", "mountains", "plains", "basin"};
    static final Map<String, String> WORLD_NAMES = new LinkedHashMap<>();
    static final Map<String, String> MODEL_KINDS = new LinkedHashMap<>();
    static {
        WORLD_NAMES.put("shanshui", "青绿山水");
        WORLD_NAMES.put("bamboo", "墨竹幽林");
        WORLD_NAMES.put("snow", "寒江雪岭");
        WORLD_NAMES.put("islands", "云梦群岛");
        WORLD_NAMES.put("ocean", "沧浪大洋");
        WORLD_NAMES.put("desert", "大漠孤烟");
        WORLD_NAMES.put("jiangnan", "江南水乡");
        WORLD_NAMES.put("plateau", "云上高原");
        WORLD_NAMES.put("mountains", "苍茫山脉");
        WORLD_NAMES.put("plains", "阡陌平原");
        WORLD_NAMES.put("basin", "栖霞盆地");
        for (String k : new String[]{"leg_l", "leg_r", "arm_l", "arm_r", "body", "head"}) MODEL_KINDS.put(k, k);
    }

    // ------------------------------------------------------------------ config / paths
    final File root;
    final File dataDir, webDir, logsDir, roomsWorldDir, modelsDir, resourcesDir, worldsDir;
    String bindHost = "0.0.0.0";
    int httpPort = 8790;
    String publicHost = "auto";
    String serverName = "云昭·曦月 · 山河中枢";
    String motd = "松风入画，墨起山河。";
    String adminUser = "admin";
    String adminPassword = "inkrealm-admin";
    String adminToken = "";
    String roomJavaOpts = "-Xmx512m";
    int roomPortStart = 25601;
    int roomHttpPortStart = 8801;
    int roomMax = 8;
    boolean roomAutostart = true;
    int assetLimitMb = 32;
    long sessionTtlMs = 7L * 24 * 3600 * 1000;

    // ------------------------------------------------------------------ state
    final Object LOCK = new Object();
    final long startMs = System.currentTimeMillis();
    HttpServer http;
    ScheduledExecutorService timer;

    JsonValue users;            // { "name": {salt,hash,role,banned,created,lastLogin,reason} }
    final Map<String, Session> sessions = new ConcurrentHashMap<>();
    final LinkedHashMap<String, RoomCfg> rooms = new LinkedHashMap<>();
    final Map<String, RoomRt> runtimes = new ConcurrentHashMap<>();
    final Map<String, Online> online = new ConcurrentHashMap<>();
    final Map<String, Integer> loginFails = new ConcurrentHashMap<>();

    JsonValue feed;             // {version, notes, downloadUrl, apkUrl, sha256, size, publishedAt, history:[...]}
    JsonValue announcements;    // [ {id,title,text,ts,pinned,author,level} ]
    JsonValue resourcesMeta;    // [ {id,name,desc,size,sha256,uploader,ts,downloads} ]
    JsonValue modelsMeta;       // [ {id,name,author,uploader,desc,ts,size,downloads,parts} ]
    JsonValue worldsMeta;       // [ {id,name,owner,seed,worldType,mode,size,ts,updatedAt,downloads} ]
    JsonValue leaderboard;      // { "user": {playtime,kills,blocks,deaths,score,updatedAt} }
    JsonValue social;           // { friends: { user: [names] } }
    JsonValue chat;             // [ {id,from,text,ts,room} ]
    final List<String> audit = Collections.synchronizedList(new ArrayList<>());
    final AtomicLong chatSeq = new AtomicLong(1), annSeq = new AtomicLong(1), idSeq = new AtomicLong(1);
    // 世界房间独立编号：从已有房间的最大编号续号，避免重启后新建世界撞上 r-1001/r-1002
    final AtomicLong roomSeq = new AtomicLong(1001);

    static final class Session {
        String token, user;
        long created, expires;
        boolean admin;
    }
    static final class Online {
        long lastSeen;
        String status = "online", room = "", client = "";
    }
    static final class RoomCfg {
        String id, name, worldType = "shanshui", mode = "creative", motd = "", owner = "system";
        int port, httpPort, maxPlayers = 32;
        long seed, createdAt, joins;
        boolean autoStart = true;
    }
    static final class RoomRt {
        volatile Process proc;
        volatile long startedAt;
        volatile String status = "stopped";
        volatile String lastError = "";
        volatile int online;
        volatile List<String> players = new ArrayList<>();
        volatile long lastPoll;
    }

    // ================================================================== bootstrap
    public static void main(String[] args) throws Exception {
        String configPath = null, dataPath = null;
        for (int i = 0; i < args.length; i++) {
            if ("--config".equals(args[i]) && i + 1 < args.length) configPath = args[++i];
            else if ("--data".equals(args[i]) && i + 1 < args.length) dataPath = args[++i];
            else if ("--port".equals(args[i]) && i + 1 < args.length) {
                try { System.setProperty("inkrealm.master.port", args[++i]); } catch (Exception ignored) {}
            } else if ("--version".equals(args[i])) { System.out.println("InkRealm MasterServer " + VERSION); return; }
        }
        File rootDir = new File(System.getProperty("inkrealm.master.home", ".")).getCanonicalFile();
        MasterServer m = new MasterServer(rootDir, configPath, dataPath);
        m.start();
    }

    MasterServer(File root, String configPath, String dataPath) {
        this.root = root;
        File conf = configPath != null ? new File(configPath) : new File(root, "conf/master.properties");
        loadConfig(conf);
        String p = System.getProperty("inkrealm.master.port");
        if (p != null) try { httpPort = Integer.parseInt(p.trim()); } catch (Exception ignored) {}
        if (dataPath != null) {
            dataDir = new File(dataPath).getAbsoluteFile();
        } else {
            String dp = System.getProperty("inkrealm.master.data");
            dataDir = dp != null ? new File(dp).getAbsoluteFile() : new File(root, "data");
        }
        webDir = new File(root, "web");
        logsDir = new File(root, "logs");
        roomsWorldDir = new File(dataDir, "rooms");
        modelsDir = new File(dataDir, "models");
        resourcesDir = new File(dataDir, "resources");
        worldsDir = new File(dataDir, "worlds");
        for (File d : new File[]{dataDir, logsDir, roomsWorldDir, modelsDir, resourcesDir, worldsDir}) d.mkdirs();
    }

    void loadConfig(File f) {
        if (!f.isFile()) return;
        java.util.Properties p = new java.util.Properties();
        try (InputStream in = new FileInputStream(f)) { p.load(new InputStreamReader(in, StandardCharsets.UTF_8)); } catch (Exception e) {
            System.err.println("[Master] 读取配置失败: " + e);
        }
        bindHost = p.getProperty("bind", bindHost).trim();
        httpPort = intProp(p, "http-port", httpPort);
        publicHost = p.getProperty("public-host", publicHost).trim();
        serverName = p.getProperty("server-name", serverName).trim();
        motd = p.getProperty("motd", motd).trim();
        adminUser = p.getProperty("admin-user", adminUser).trim();
        adminPassword = p.getProperty("admin-password", adminPassword).trim();
        adminToken = p.getProperty("admin-token", adminToken).trim();
        roomJavaOpts = p.getProperty("room-java-opts", roomJavaOpts).trim();
        roomPortStart = intProp(p, "room-port-start", roomPortStart);
        roomHttpPortStart = intProp(p, "room-http-port-start", roomHttpPortStart);
        roomMax = intProp(p, "room-max", roomMax);
        roomAutostart = !"false".equalsIgnoreCase(p.getProperty("room-autostart", "true").trim());
        assetLimitMb = intProp(p, "asset-limit-mb", assetLimitMb);
        sessionTtlMs = intProp(p, "session-ttl-hours", 168) * 3600_000L;
    }

    static int intProp(java.util.Properties p, String k, int def) {
        try { return Integer.parseInt(p.getProperty(k, String.valueOf(def)).trim()); } catch (Exception e) { return def; }
    }

    void load() {
        users = readJson(new File(dataDir, "accounts.json"), "{\"users\":{}}");
        if (!users.has("users")) users.addChild("users", new JsonValue(JsonValue.ValueType.object));
        JsonValue sess = readJson(new File(dataDir, "sessions.json"), "{\"sessions\":{}}");
        JsonValue sm = sess.has("sessions") ? sess.get("sessions") : null;
        if (sm != null) for (JsonValue v = sm.child; v != null; v = v.next) {
            Session s = new Session();
            s.token = v.name; s.user = v.getString("user", ""); s.created = v.getLong("created", 0);
            s.expires = v.getLong("expires", 0); s.admin = v.getBoolean("admin", false);
            if (s.expires > System.currentTimeMillis() && !s.user.isEmpty()) sessions.put(s.token, s);
        }
        loadRooms();
        feed = readJson(new File(dataDir, "feed.json"), defaultFeed());
        announcements = readJson(new File(dataDir, "announcements.json"), defaultAnnouncements());
        resourcesMeta = readJson(new File(dataDir, "resources.json"), "[]");
        modelsMeta = readJson(new File(dataDir, "models.json"), "[]");
        worldsMeta = readJson(new File(dataDir, "worlds.json"), "[]");
        leaderboard = readJson(new File(dataDir, "leaderboard.json"), "{}");
        social = readJson(new File(dataDir, "social.json"), "{\"friends\":{}}");
        if (!social.has("friends")) social.addChild("friends", new JsonValue(JsonValue.ValueType.object));
        chat = readJson(new File(dataDir, "chat.json"), "[]");
        JsonValue a = readJson(new File(dataDir, "audit.json"), "{\"log\":[]}");
        if (a.has("log")) for (JsonValue v = a.get("log").child; v != null; v = v.next) audit.add(v.asString());
        // sequence counters
        for (JsonValue v = chat.child; v != null; v = v.next) chatSeq.set(Math.max(chatSeq.get(), v.getLong("id", 0) + 1));
        for (JsonValue v = announcements.child; v != null; v = v.next) annSeq.set(Math.max(annSeq.get(), parseNum(v.getString("id", "0").replaceAll("[^0-9]", "")) + 1));
        for (JsonValue v = modelsMeta.child; v != null; v = v.next) idSeq.set(Math.max(idSeq.get(), parseNum(v.getString("id", "0").replaceAll("[^0-9]", "")) + 1));
        for (JsonValue v = resourcesMeta.child; v != null; v = v.next) idSeq.set(Math.max(idSeq.get(), parseNum(v.getString("id", "0").replaceAll("[^0-9]", "")) + 1));
        for (JsonValue v = worldsMeta.child; v != null; v = v.next) idSeq.set(Math.max(idSeq.get(), parseNum(v.getString("id", "0").replaceAll("[^0-9]", "")) + 1));
    }

    static long parseNum(String s) { try { return Long.parseLong(s); } catch (Exception e) { return 0; } }

    static String defaultFeed() {
        return "{\"version\":\"" + VERSION + "\",\"notes\":\"v" + VERSION + " 山河中枢：总览实时统计在线玩家与已注册账号数（每 3 秒刷新），账号注册与登录不区分大小写/全半角防重名；延续十一群系按气候概率交错随机刷新（新增云上高原/苍茫山脉/阡陌平原/栖霞盆地）、区块高度提升至 128、底层约 300 格基岩、新增桃树/柳树/樱花树、墨傀/白骨妖/山魈/赤魇四种怪物、真实满月贴图、去雾更清晰、强化光追、床与煤炭配方、手机点击放置/长按破坏与工具等级掉落、联机大厅自动连服与组网工具。\","
                + "\"downloadUrl\":\"" + GITHUB_DESKTOP_URL + "\",\"apkUrl\":\"" + GITHUB_APK_URL + "\",\"sha256\":\"\",\"size\":0,\"publishedAt\":" + System.currentTimeMillis() + ",\"history\":[]}";
    }
    static String defaultAnnouncements() {
        return "[{\"id\":\"ann-1\",\"title\":\"云昭·曦月主服务器已启动\",\"text\":\"欢迎来到云昭·曦月 · 山河中枢。更多世界正在开卷，愿君在此方寸天地筑亭听雨。\",\"ts\":" + System.currentTimeMillis() + ",\"pinned\":true,\"author\":\"system\",\"level\":\"info\"}]";
    }

    void loadRooms() {
        JsonValue arr = readJson(new File(dataDir, "rooms.json"), "null");
        boolean firstRun = arr == null || arr.child == null;
        if (!firstRun) {
            for (JsonValue v = arr.child; v != null; v = v.next) {
                RoomCfg c = cfgFromJson(v);
                rooms.put(c.id, c);
            }
        }
        for (RoomCfg c0 : rooms.values()) {
            long n = parseNum(c0.id.replaceAll("[^0-9]", ""));
            if (n >= 1000) roomSeq.set(Math.max(roomSeq.get(), n + 1));
        }
        if (rooms.isEmpty()) { // first run seed: two ready-to-play world shards
            RoomCfg a = newCfg("r-" + roomSeq.getAndIncrement(), "云昭·曦月 · 山河一区", "shanshui", "creative", roomPortStart, roomHttpPortStart, 20261222L, "system");
            a.motd = "松风入画，墨起山河。青绿山水世界欢迎你。";
            RoomCfg b = newCfg("r-" + roomSeq.getAndIncrement(), "云昭·曦月 · 沧浪之滨", "ocean", "survival", roomPortStart + 1, roomHttpPortStart + 1, 20261224L, "system");
            b.motd = "无垠沧浪，深海盆地与零星岛屿相连，海面下沙洲起伏。";
            rooms.put(a.id, a); rooms.put(b.id, b);
            saveRooms();
        }
    }

    RoomCfg newCfg(String id, String name, String type, String mode, int port, int httpPort, long seed, String owner) {
        RoomCfg c = new RoomCfg();
        c.id = id; c.name = name; c.worldType = type; c.mode = mode; c.port = port; c.httpPort = httpPort;
        c.seed = seed; c.owner = owner; c.createdAt = System.currentTimeMillis(); c.autoStart = true;
        return c;
    }

    // ================================================================== start
    void start() throws Exception {
        load();
        http = HttpServer.create(new InetSocketAddress(bindHost, httpPort), 64);
        http.createContext("/", this::handle);
        http.setExecutor(Executors.newFixedThreadPool(Math.max(8, Runtime.getRuntime().availableProcessors() * 2)));
        http.start();
        timer = Executors.newScheduledThreadPool(2, r -> { Thread t = new Thread(r, "InkMasterTimer"); t.setDaemon(true); return t; });
        timer.scheduleWithFixedDelay(this::pollRooms, 1200, 2000, TimeUnit.MILLISECONDS);
        timer.scheduleWithFixedDelay(this::housekeeping, 15, 15, TimeUnit.SECONDS);
        audit("master.start", "system", "v" + VERSION + " port=" + httpPort);
        banner();
        if (roomAutostart) {
            for (RoomCfg c : rooms.values()) if (c.autoStart) {
                try { startRoom(c.id, "autostart"); } catch (Exception e) { log("自动启动房间失败 " + c.id + ": " + e); }
            }
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log("收到退出信号，正在停止所有世界房间…");
            for (RoomCfg c : rooms.values()) stopRoom(c.id, "shutdown", true);
            try { saveAll(); } catch (Exception ignored) {}
        }, "InkMasterShutdown"));
    }

    void banner() {
        System.out.println("================================================================");
        System.out.println("  " + serverName + "   v" + VERSION);
        System.out.println("  管理后台 : http://127.0.0.1:" + httpPort + "/admin");
        System.out.println("  开放接口 : http://<本机IP>:" + httpPort + "/api/status");
        System.out.println("  数据目录 : " + dataDir);
        System.out.println("  房间端口 : " + roomPortStart + " ~ " + (roomPortStart + roomMax - 1) + " (最多 " + roomMax + " 个世界)");
        System.out.println("  管理员   : " + adminUser + "（密码见 conf/master.properties）");
        System.out.println("================================================================");
    }

    // ================================================================== persistence helpers
    JsonValue readJson(File f, String def) {
        if (!f.isFile()) return new JsonReader().parse(def);
        try {
            String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            if (s.trim().isEmpty()) return new JsonReader().parse(def);
            JsonValue v = JSON.parse(s);
            return v == null ? new JsonReader().parse(def) : v;
        } catch (Exception e) {
            log("读取 " + f.getName() + " 失败，将备份并使用默认值: " + e);
            try { Files.copy(f.toPath(), new File(f.getParentFile(), f.getName() + ".broken-" + System.currentTimeMillis()).toPath()); } catch (Exception ignored) {}
            return new JsonReader().parse(def);
        }
    }

    void writeJson(File f, JsonValue v) {
        try {
            File dir = f.getParentFile(); if (dir != null) dir.mkdirs();
            Path tmp = new File(f.getParentFile(), f.getName() + ".tmp").toPath();
            Files.write(tmp, v.prettyPrint(JsonWriter.OutputType.json, 110).getBytes(StandardCharsets.UTF_8));
            try { Files.move(tmp, f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (Exception e) { Files.move(tmp, f.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        } catch (Exception e) { log("写入 " + f.getName() + " 失败: " + e); }
    }

    void saveAccounts() { writeJson(new File(dataDir, "accounts.json"), users); }
    void saveSessions() {
        JsonValue o = new JsonValue(JsonValue.ValueType.object);
        JsonValue m = new JsonValue(JsonValue.ValueType.object);
        for (Session s : sessions.values()) {
            JsonValue v = new JsonValue(JsonValue.ValueType.object);
            v.addChild("user", new JsonValue(s.user)); v.addChild("created", new JsonValue(s.created));
            v.addChild("expires", new JsonValue(s.expires)); v.addChild("admin", new JsonValue(s.admin));
            m.addChild(s.token, v);
        }
        o.addChild("sessions", m); writeJson(new File(dataDir, "sessions.json"), o);
    }
    void saveRooms() {
        JsonValue arr = new JsonValue(JsonValue.ValueType.array);
        for (RoomCfg c : rooms.values()) {
            JsonValue v = new JsonValue(JsonValue.ValueType.object);
            v.addChild("id", new JsonValue(c.id)); v.addChild("name", new JsonValue(c.name));
            v.addChild("worldType", new JsonValue(c.worldType)); v.addChild("mode", new JsonValue(c.mode));
            v.addChild("motd", new JsonValue(c.motd)); v.addChild("owner", new JsonValue(c.owner));
            v.addChild("port", new JsonValue(c.port)); v.addChild("httpPort", new JsonValue(c.httpPort));
            v.addChild("maxPlayers", new JsonValue(c.maxPlayers)); v.addChild("seed", new JsonValue(c.seed));
            v.addChild("createdAt", new JsonValue(c.createdAt)); v.addChild("joins", new JsonValue(c.joins));
            v.addChild("autoStart", new JsonValue(c.autoStart));
            arr.addChild(v);
        }
        writeJson(new File(dataDir, "rooms.json"), arr);
    }
    RoomCfg cfgFromJson(JsonValue v) {
        RoomCfg c = new RoomCfg();
        c.id = v.getString("id", "r-0"); c.name = v.getString("name", "云昭·曦月世界");
        c.worldType = v.getString("worldType", "shanshui"); c.mode = v.getString("mode", "creative");
        c.motd = v.getString("motd", ""); c.owner = v.getString("owner", "system");
        c.port = v.getInt("port", roomPortStart); c.httpPort = v.getInt("httpPort", roomHttpPortStart);
        c.maxPlayers = v.getInt("maxPlayers", 32); c.seed = v.getLong("seed", 1L);
        c.createdAt = v.getLong("createdAt", 0L); c.joins = v.getLong("joins", 0L);
        c.autoStart = v.getBoolean("autoStart", true);
        return c;
    }
    void saveFeed() { writeJson(new File(dataDir, "feed.json"), feed); }
    void saveAnnouncements() { writeJson(new File(dataDir, "announcements.json"), announcements); }
    void saveResources() { writeJson(new File(dataDir, "resources.json"), resourcesMeta); }
    void saveModels() { writeJson(new File(dataDir, "models.json"), modelsMeta); }
    void saveWorlds() { writeJson(new File(dataDir, "worlds.json"), worldsMeta); }
    void saveLeaderboard() { writeJson(new File(dataDir, "leaderboard.json"), leaderboard); }
    void saveSocial() { writeJson(new File(dataDir, "social.json"), social); }
    void saveChat() { writeJson(new File(dataDir, "chat.json"), chat); }
    void saveAll() { saveAccounts(); saveSessions(); saveRooms(); saveFeed(); saveAnnouncements(); saveResources(); saveModels(); saveWorlds(); saveLeaderboard(); saveSocial(); saveChat(); }

    void log(String s) {
        String line = "[" + nowStr() + "] " + s;
        System.out.println(line);
        try { Files.write(new File(logsDir, "master.log").toPath(), (line + "\n").getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND); } catch (Exception ignored) {}
    }

    void audit(String action, String actor, String detail) {
        String line = nowStr() + " | " + action + " | " + actor + " | " + detail;
        audit.add(line);
        synchronized (audit) { while (audit.size() > 1500) audit.remove(0); }
    }

    static String nowStr() { SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"); f.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai")); return f.format(new Date()); }

    void housekeeping() {
        long now = System.currentTimeMillis();
        try {
            sessions.entrySet().removeIf(e -> e.getValue().expires < now);
            online.entrySet().removeIf(e -> now - e.getValue().lastSeen > 90_000L);
            // trim chat history to 600 messages
            synchronized (LOCK) {
                int n = 0; for (JsonValue v = chat.child; v != null; v = v.next) n++;
                if (n > 600) {
                    JsonValue arr = new JsonValue(JsonValue.ValueType.array);
                    int skip = n - 600, i = 0;
                    for (JsonValue v = chat.child; v != null; v = v.next, i++) if (i >= skip) arr.addChild(new JsonValue(v));
                    chat = arr; saveChat();
                }
            }
            saveSessions();
        } catch (Exception e) { log("housekeeping: " + e); }
    }

    // ================================================================== room management
    String javaExe() {
        boolean win = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        String env = System.getenv("INKREALM_JAVA");
        List<File> cands = new ArrayList<>();
        if (env != null && !env.trim().isEmpty()) cands.add(new File(env.trim()));
        if (win) {
            cands.add(new File(root, "runtime-win/bin/java.exe"));
            cands.add(new File(root, "runtime/bin/java.exe"));
        }
        cands.add(new File(root, "runtime/bin/java"));
        cands.add(new File(root, "runtime-win/bin/java.exe"));
        String jh = System.getProperty("java.home", "");
        cands.add(new File(jh, win ? "bin/java.exe" : "bin/java"));
        for (File f : cands) if (f.isFile()) return f.getAbsolutePath();
        return win ? "java.exe" : "java";
    }

    File roomWorldDir(String id) { return new File(roomsWorldDir, id + "/world"); }
    File roomLog(String id) { return new File(logsDir, "room-" + id + ".log"); }

    String startRoom(String id, String by) {
        RoomCfg c;
        synchronized (LOCK) {
            c = rooms.get(id);
            if (c == null) return "{\"ok\":false,\"error\":\"房间不存在\"}";
            RoomRt rt = runtimes.computeIfAbsent(id, k -> new RoomRt());
            if (rt.proc != null && rt.proc.isAlive()) return "{\"ok\":true,\"message\":\"房间已在运行\",\"status\":\"" + rt.status + "\"}";
            if (!waitPortFree(c.port, 2500)) { rt.status = "error"; rt.lastError = "游戏端口 " + c.port + " 被占用"; return "{\"ok\":false,\"error\":\"" + esc(rt.lastError) + "\"}"; }
            if (!waitPortFree(c.httpPort, 2500)) { rt.status = "error"; rt.lastError = "状态端口 " + c.httpPort + " 被占用"; return "{\"ok\":false,\"error\":\"" + esc(rt.lastError) + "\"}"; }
            File world = roomWorldDir(id); world.mkdirs();
            File jar = new File(root, "InkServer.jar");
            if (!jar.isFile()) { rt.status = "error"; rt.lastError = "缺少 InkServer.jar"; return "{\"ok\":false,\"error\":\"缺少 InkServer.jar\"}"; }
            List<String> cmd = new ArrayList<>();
            cmd.add(javaExe());
            for (String opt : roomJavaOpts.split("\\s+")) if (!opt.trim().isEmpty()) cmd.add(opt.trim());
            cmd.add("-Dfile.encoding=UTF-8");
            cmd.add("-jar"); cmd.add(jar.getAbsolutePath());
            cmd.add("--port"); cmd.add(String.valueOf(c.port));
            cmd.add("--http-port"); cmd.add(String.valueOf(c.httpPort));
            cmd.add("--data"); cmd.add(world.getAbsolutePath());
            cmd.add("--world-type"); cmd.add(c.worldType);
            cmd.add("--mode"); cmd.add(c.mode);
            cmd.add("--name"); cmd.add(c.name);
            cmd.add("--motd"); cmd.add(c.motd == null ? "" : c.motd);
            cmd.add("--seed"); cmd.add(String.valueOf(c.seed));
            cmd.add("--master"); cmd.add("http://127.0.0.1:" + httpPort);
            try {
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.directory(root);
                pb.redirectErrorStream(true);
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(roomLog(id)));
                Process p = pb.start();
                rt.proc = p; rt.startedAt = System.currentTimeMillis(); rt.status = "starting"; rt.lastError = ""; rt.online = 0; rt.players = new ArrayList<>();
                p.onExit().thenAccept(proc -> {
                    RoomRt r = runtimes.get(id);
                    if (r != null && r.proc == proc) {
                        if ("running".equals(r.status) || "starting".equals(r.status)) {
                            r.status = "error"; r.lastError = "世界进程已退出（退出码 " + proc.exitValue() + "）";
                            log("房间 " + id + " 进程退出 code=" + proc.exitValue());
                        }
                        r.online = 0; r.players = new ArrayList<>();
                    }
                });
                audit("room.start", by, id + " port=" + c.port + " type=" + c.worldType);
                log("启动世界房间 " + id + " [" + c.name + "] 端口 " + c.port + " / 状态 " + c.httpPort);
                return "{\"ok\":true,\"message\":\"正在启动\"}";
            } catch (Exception e) {
                rt.status = "error"; rt.lastError = "启动失败: " + e.getMessage();
                log("启动房间失败 " + id + ": " + e);
                return "{\"ok\":false,\"error\":\"" + esc(rt.lastError) + "\"}";
            }
        }
    }

    String stopRoom(String id, String by, boolean quiet) {
        RoomCfg c = rooms.get(id);
        if (c == null) return "{\"ok\":false,\"error\":\"房间不存在\"}";
        RoomRt rt = runtimes.computeIfAbsent(id, k -> new RoomRt());
        Process p = rt.proc;
        if (p != null && p.isAlive()) {
            rt.status = "stopping";
            p.destroy();
            try { if (!p.waitFor(4, TimeUnit.SECONDS)) { p.destroyForcibly(); p.waitFor(2, TimeUnit.SECONDS); } } catch (Exception ignored) {}
            audit("room.stop", by, id);
            if (!quiet) log("停止世界房间 " + id + " [" + c.name + "]");
        }
        rt.status = "stopped"; rt.online = 0; rt.players = new ArrayList<>(); rt.lastError = ""; rt.proc = null;
        waitPortFree(c.port, 2500); waitPortFree(c.httpPort, 2500);
        return "{\"ok\":true,\"message\":\"已停止\"}";
    }

    static boolean portFree(int port) {
        try (ServerSocket ss = new ServerSocket()) {
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress("0.0.0.0", port), 1);
            return true;
        } catch (Exception e) { return false; }
    }

    // 等待端口释放（Windows 上刚刚结束的进程，其监听端口可能延迟几十毫秒才真正释放）
    static boolean waitPortFree(int port, long ms) {
        long end = System.currentTimeMillis() + ms;
        while (true) {
            if (portFree(port)) return true;
            if (System.currentTimeMillis() >= end) return false;
            try { Thread.sleep(120); } catch (InterruptedException e) { return false; }
        }
    }

    void pollRooms() {
        for (Map.Entry<String, RoomCfg> en : rooms.entrySet()) {
            RoomCfg c = en.getValue();
            RoomRt rt = runtimes.get(en.getKey());
            if (rt == null) continue;
            Process p = rt.proc;
            if (p == null || !p.isAlive()) continue;
            HttpURLConnection con = null;
            try {
                URL u = new URL("http://127.0.0.1:" + c.httpPort + "/status");
                con = (HttpURLConnection) u.openConnection(Proxy.NO_PROXY);
                con.setConnectTimeout(600); con.setReadTimeout(900);
                if (con.getResponseCode() == 200) {
                    String body = new String(readAll(con.getInputStream(), 64 * 1024), StandardCharsets.UTF_8);
                    JsonValue v = JSON.parse(body);
                    rt.online = v.getInt("online", 0);
                    List<String> ps = new ArrayList<>();
                    if (v.has("players")) for (JsonValue n = v.get("players").child; n != null; n = n.next) ps.add(n.asString());
                    rt.players = ps;
                    rt.status = "running";
                    rt.lastError = "";
                }
            } catch (Exception ignored) {
            } finally { if (con != null) con.disconnect(); }
        }
    }

    int allocPort() {
        for (int i = 0; i < roomMax; i++) {
            int port = roomPortStart + i;
            boolean used = false;
            for (RoomCfg c : rooms.values()) if (c.port == port) { used = true; break; }
            if (!used) return port;
        }
        return -1;
    }

    String publicHostFor(HttpExchange ex) {
        String ph = publicHost;
        if (ph == null || ph.isEmpty() || "auto".equalsIgnoreCase(ph)) {
            String h = ex.getRequestHeaders().getFirst("Host");
            if (h != null && !h.isEmpty()) {
                if (h.startsWith("[")) { int e = h.indexOf(']'); if (e > 0) return h.substring(0, e + 1); }
                int idx = h.lastIndexOf(':');
                return idx > 0 ? h.substring(0, idx) : h;
            }
            try { return InetAddress.getLocalHost().getHostAddress(); } catch (Exception e) { return "127.0.0.1"; }
        }
        return ph;
    }

    String roomJson(RoomCfg c, String host, boolean detailed) {
        RoomRt rt = runtimes.get(c.id);
        String status = rt == null ? "stopped" : rt.status;
        int on = rt == null ? 0 : rt.online;
        long up = (rt != null && rt.startedAt > 0 && !"stopped".equals(rt.status)) ? Math.max(0, (System.currentTimeMillis() - rt.startedAt) / 1000) : 0;
        StringBuilder sb = new StringBuilder(320);
        sb.append("{\"id\":").append(q(c.id)).append(",\"name\":").append(q(c.name))
                .append(",\"worldType\":").append(q(c.worldType)).append(",\"worldName\":").append(q(worldName(c.worldType)))
                .append(",\"mode\":").append(q(c.mode)).append(",\"motd\":").append(q(c.motd))
                .append(",\"owner\":").append(q(c.owner)).append(",\"port\":").append(c.port).append(",\"httpPort\":").append(c.httpPort)
                .append(",\"host\":").append(q(host)).append(",\"address\":").append(q(host + ":" + c.port))
                .append(",\"seed\":").append(c.seed).append(",\"maxPlayers\":").append(c.maxPlayers)
                .append(",\"autoStart\":").append(c.autoStart).append(",\"createdAt\":").append(c.createdAt).append(",\"joins\":").append(c.joins)
                .append(",\"status\":").append(q(status)).append(",\"online\":").append(on).append(",\"uptimeSeconds\":").append(up)
                .append(",\"lastError\":").append(q(rt == null ? "" : rt.lastError));
        if (detailed) {
            sb.append(",\"players\":[");
            if (rt != null) for (int i = 0; i < rt.players.size(); i++) { if (i > 0) sb.append(','); sb.append(q(rt.players.get(i))); }
            sb.append("],\"logTail\":").append(q(tail(roomLog(c.id), 40)));
            sb.append(",\"worldDir\":").append(q(roomWorldDir(c.id).getAbsolutePath()));
        }
        sb.append('}');
        return sb.toString();
    }

    static String worldName(String t) { return WORLD_NAMES.getOrDefault(t, t); }

    String tail(File f, int lines) {
        if (f == null || !f.isFile()) return "";
        try {
            List<String> all = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
            int from = Math.max(0, all.size() - lines);
            StringBuilder sb = new StringBuilder();
            for (int i = from; i < all.size(); i++) sb.append(all.get(i)).append('\n');
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    // ================================================================== auth helpers
    static String hex(byte[] b) { StringBuilder sb = new StringBuilder(b.length * 2); for (byte x : b) sb.append(String.format("%02x", x)); return sb.toString(); }
    static String hashPw(String pw, String saltHex) {
        try {
            byte[] salt = fromHex(saltHex);
            PBEKeySpec spec = new PBEKeySpec(pw.toCharArray(), salt, 90_000, 256);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return hex(skf.generateSecret(spec).getEncoded());
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    static byte[] fromHex(String s) { byte[] b = new byte[s.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16); return b; }
    static String newToken() { byte[] b = new byte[24]; RNG.nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    static String newSalt() { byte[] b = new byte[16]; RNG.nextBytes(b); return hex(b); }

    static boolean validName(String n) {
        if (n == null) return false;
        n = n.trim();
        if (n.length() < 2 || n.length() > 16) return false;
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            boolean ok = Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '·';
            if (!ok) return false;
        }
        return true;
    }

    Session auth(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("Authorization");
        String tok = null;
        if (h != null && h.toLowerCase(Locale.ROOT).startsWith("bearer ")) tok = h.substring(7).trim();
        if (tok == null || tok.isEmpty()) tok = ex.getRequestHeaders().getFirst("X-Auth-Token");
        if (tok == null || tok.isEmpty()) return null;
        Session s = sessions.get(tok);
        if (s == null) return null;
        if (s.expires < System.currentTimeMillis()) { sessions.remove(tok); return null; }
        return s;
    }

    boolean isAdmin(HttpExchange ex, Session s) {
        if (s != null && s.admin) return true;
        String t = ex.getRequestHeaders().getFirst("X-Admin-Token");
        return t != null && !adminToken.isEmpty() && t.equals(adminToken);
    }

    String userRole(String name) {
        JsonValue u = users.get("users").get(name);
        return u == null ? "" : u.getString("role", "user");
    }

    boolean isAdminOrOwner(Session s, RoomCfg c) {
        if (s == null) return false;
        return s.admin || "admin".equals(userRole(s.user)) || s.user.equals(c.owner) || "system".equals(c.owner) && s.admin;
    }

    // ================================================================== HTTP entry
    void handle(HttpExchange ex) {
        try {
            String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);
            String path = ex.getRequestURI().getPath();
            if (path == null || path.isEmpty()) path = "/";
            if ("OPTIONS".equals(method)) { send(ex, 204, "text/plain", new byte[0]); return; }
            if (path.equals("/api") || path.startsWith("/api/")) handleApi(ex, method, path);
            else serveStatic(ex, method, path);
        } catch (Exception e) {
            log("HTTP " + ex.getRequestURI() + " 出错: " + e);
            try { json(ex, 500, "{\"ok\":false,\"error\":\"服务器内部错误\"}"); } catch (Exception ignored) {}
        } finally { try { ex.close(); } catch (Exception ignored) {} }
    }

    static List<String> segs(String path) {
        List<String> out = new ArrayList<>();
        for (String p : path.split("/")) if (!p.isEmpty()) out.add(urlDec(p));
        return out;
    }
    static String urlDec(String s) { try { return URLDecoder.decode(s, "UTF-8"); } catch (Exception e) { return s; } }
    static String urlEnc(String s) { try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (Exception e) { return s; } }

    Map<String, String> query(HttpExchange ex) {
        Map<String, String> m = new LinkedHashMap<>();
        String q = ex.getRequestURI().getRawQuery();
        if (q == null || q.isEmpty()) return m;
        for (String kv : q.split("&")) {
            int i = kv.indexOf('=');
            if (i < 0) m.put(urlDec(kv), "");
            else m.put(urlDec(kv.substring(0, i)), urlDec(kv.substring(i + 1)));
        }
        return m;
    }

    // ================================================================== API router
    void handleApi(HttpExchange ex, String method, String path) throws IOException {
        List<String> p = segs(path); // ["api", ...]
        if (p.size() < 2) { json(ex, 200, "{\"ok\":true,\"name\":" + q(serverName) + ",\"version\":" + q(VERSION) + "}"); return; }
        String a = p.get(1);
        Map<String, String> qy = query(ex);
        switch (a) {
            case "ping": case "health":
                json(ex, 200, "{\"ok\":true,\"status\":\"ok\",\"name\":" + q(serverName) + ",\"version\":" + q(VERSION) + ",\"time\":" + System.currentTimeMillis() + "}");
                return;
            case "status": apiStatus(ex); return;
            case "auth": apiAuth(ex, method, p); return;
            case "presence": apiPresence(ex, method); return;
            case "online": apiOnline(ex); return;
            case "friends": apiFriends(ex, method, p); return;
            case "chat": apiChat(ex, method, qy); return;
            case "rooms": apiRooms(ex, method, p, qy); return;
            case "announcements": apiAnnouncements(ex, method, p); return;
            case "update": apiUpdate(ex, qy); return;
            case "resources": apiResources(ex, method, p, qy); return;
            case "models": apiModels(ex, method, p, qy); return;
            case "worlds": apiWorlds(ex, method, p, qy); return;
            case "leaderboard": apiLeaderboard(ex, method, qy); return;
            case "server": apiServerInfo(ex); return;
            case "admin": apiAdmin(ex, method, p, qy); return;
            default: json(ex, 404, "{\"ok\":false,\"error\":\"未知接口\",\"path\":" + q(path) + "}");
        }
    }

    void apiStatus(HttpExchange ex) throws IOException {
        int running = 0;
        for (RoomCfg c : rooms.values()) {
            RoomRt rt = runtimes.get(c.id);
            if (rt != null && "running".equals(rt.status)) running++;
        }
        LiveStat ls = collectLiveStats();
        int onlineInRooms = ls.roomPlayers, userCount = ls.accounts;
        StringBuilder sb = new StringBuilder(600);
        sb.append("{\"ok\":true,\"name\":").append(q(serverName)).append(",\"motd\":").append(q(motd))
                .append(",\"version\":").append(q(VERSION)).append(",\"uptimeSeconds\":").append((System.currentTimeMillis() - startMs) / 1000)
                .append(",\"accounts\":").append(userCount).append(",\"onlinePlayers\":").append(ls.onlinePlayers).append(",\"socialOnline\":").append(ls.socialOnline)
                .append(",\"roomsTotal\":").append(rooms.size()).append(",\"roomsRunning\":").append(running).append(",\"roomOnline\":").append(onlineInRooms)
                .append(",\"chatMessages\":").append(countChildren(chat)).append(",\"models\":").append(countChildren(modelsMeta))
                .append(",\"resources\":").append(countChildren(resourcesMeta)).append(",\"worlds\":").append(countChildren(worldsMeta))
                .append(",\"latestVersion\":").append(q(feed.getString("version", VERSION)))
                .append(",\"publicHost\":").append(q(publicHost)).append(",\"httpPort\":").append(httpPort)
                .append(",\"worldTypes\":[");
        int i = 0;
        for (Map.Entry<String, String> e : WORLD_NAMES.entrySet()) { if (i++ > 0) sb.append(','); sb.append("{\"id\":").append(q(e.getKey())).append(",\"name\":").append(q(e.getValue())).append('}'); }
        sb.append("]}");
        json(ex, 200, sb.toString());
    }

    static int countChildren(JsonValue v) { int n = 0; if (v != null) for (JsonValue c = v.child; c != null; c = c.next) n++; return n; }

    /** 账号名归一化键：去首尾空白、全半角统一（NFKC）、英文不区分大小写。用于防重名与登录匹配。 */
    static String nameKey(String n) {
        if (n == null) return "";
        String s = n.trim();
        try { s = Normalizer.normalize(s, Normalizer.Form.NFKC); } catch (Exception ignored) {}
        return s.toLowerCase(Locale.ROOT);
    }

    /** 按归一化键查找已注册账号的原始键名；优先精确匹配。 */
    String findUserKey(String name) {
        if (name == null) return null;
        JsonValue us = users.get("users");
        if (us == null) return null;
        String raw = name.trim();
        if (us.has(raw)) return raw;
        String key = nameKey(raw);
        for (JsonValue v = us.child; v != null; v = v.next) if (nameKey(v.name).equals(key)) return v.name;
        return null;
    }

    static final class LiveStat {
        int onlinePlayers, roomPlayers, socialOnline, accounts, accountsMaster, accountsRoom;
        final List<String[]> onlineList = new ArrayList<>();
    }

    /** 实时汇总：在线玩家来自各运行中房间的 /status 名单 + 大厅在线心跳；已注册账号为中枢账号与全部世界房间 users.json 去重后的总数。 */
    LiveStat collectLiveStats() {
        LiveStat st = new LiveStat();
        LinkedHashMap<String, String[]> seen = new LinkedHashMap<>();
        int namedInRooms = 0;
        for (RoomCfg c : rooms.values()) {
            RoomRt rt = runtimes.get(c.id);
            if (rt == null || !"running".equals(rt.status)) continue;
            st.roomPlayers += rt.online;
            if (rt.players != null) for (String p : rt.players) {
                if (p == null || p.trim().isEmpty()) continue;
                namedInRooms++;
                String k = nameKey(p);
                if (!seen.containsKey(k)) seen.put(k, new String[]{p.trim(), c.name});
            }
        }
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Online> e : online.entrySet()) {
            Online o = e.getValue();
            if (o == null || now - o.lastSeen >= 90_000L) continue;
            st.socialOnline++;
            String k = nameKey(e.getKey());
            if (!seen.containsKey(k)) {
                String room = (o.room == null || o.room.trim().isEmpty()) ? "大厅" : o.room.trim();
                seen.put(k, new String[]{e.getKey(), room});
            }
        }
        st.onlineList.addAll(seen.values());
        st.onlinePlayers = seen.size() + Math.max(0, st.roomPlayers - namedInRooms);
        Set<String> allNames = new LinkedHashSet<>(), roomNames = new HashSet<>();
        synchronized (LOCK) {
            for (JsonValue v = users.get("users").child; v != null; v = v.next) {
                st.accountsMaster++;
                allNames.add(nameKey(v.name));
            }
        }
        roomNames.addAll(roomAccountKeys());
        allNames.addAll(roomNames);
        st.accountsRoom = roomNames.size();
        st.accounts = allNames.size();
        return st;
    }

    /** 读取全部世界房间 users.json 里的账号名归一化键（用于跨房间去重统计与注册防重名）。 */
    Set<String> roomAccountKeys() {
        Set<String> out = new HashSet<>();
        File[] rds = roomsWorldDir.listFiles();
        if (rds != null) for (File rd : rds) {
            if (rd == null || !rd.isDirectory()) continue;
            File[] candidates = new File[]{new File(rd, "world/users.json"), new File(rd, "users.json")};
            Set<String> seenFiles = new HashSet<>();
            for (File uf : candidates) {
                try {
                    if (!uf.isFile() || !seenFiles.add(uf.getCanonicalPath())) continue;
                    if (uf.length() > 8 * 1024 * 1024) continue;
                    String txt = new String(Files.readAllBytes(uf.toPath()), StandardCharsets.UTF_8);
                    JsonValue root = JSON.parse(txt);
                    JsonValue us = root == null ? null : root.get("users");
                    if (us == null) continue;
                    for (JsonValue v = us.child; v != null; v = v.next) {
                        String k = nameKey(v.name);
                        if (!k.isEmpty()) out.add(k);
                    }
                } catch (Exception ignored) {}
            }
        }
        return out;
    }

    static final class RoomCred { String name, salt, hash; }

    /** 在全部世界房间 users.json 中查找同名账号的盐与哈希（供中枢登录时迁移/验证房间旧账号）。 */
    RoomCred findRoomCredential(String name) {
        String key = nameKey(name);
        File[] rds = roomsWorldDir.listFiles();
        if (rds == null) return null;
        for (File rd : rds) {
            if (rd == null || !rd.isDirectory()) continue;
            File[] candidates = new File[]{new File(rd, "world/users.json"), new File(rd, "users.json")};
            Set<String> seenFiles = new HashSet<>();
            for (File uf : candidates) {
                try {
                    if (!uf.isFile() || !seenFiles.add(uf.getCanonicalPath())) continue;
                    if (uf.length() > 8 * 1024 * 1024) continue;
                    String txt = new String(Files.readAllBytes(uf.toPath()), StandardCharsets.UTF_8);
                    JsonValue root = JSON.parse(txt);
                    JsonValue us = root == null ? null : root.get("users");
                    if (us == null) continue;
                    for (JsonValue v = us.child; v != null; v = v.next) {
                        if (!nameKey(v.name).equals(key)) continue;
                        String salt = v.getString("salt", ""), hash = v.getString("hash", "");
                        if (salt.isEmpty() || hash.isEmpty()) continue;
                        RoomCred rc = new RoomCred(); rc.name = v.name; rc.salt = salt; rc.hash = hash;
                        return rc;
                    }
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    int activeSocialOnline() {
        long now = System.currentTimeMillis();
        int n = 0;
        for (Online o : online.values()) if (o != null && now - o.lastSeen < 90_000L) n++;
        return n;
    }

    void apiServerInfo(HttpExchange ex) throws IOException {
        List<String> ips = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            while (en != null && en.hasMoreElements()) {
                NetworkInterface ni = en.nextElement();
                if (ni.isLoopback() || !ni.isUp()) continue;
                Enumeration<InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    InetAddress ia = as.nextElement();
                    if (!ia.isLoopbackAddress() && !ia.isLinkLocalAddress() && ia.getAddress().length == 4) ips.add(ia.getHostAddress());
                }
            }
        } catch (Exception ignored) {}
        StringBuilder sb = new StringBuilder(360);
        sb.append("{\"ok\":true,\"name\":").append(q(serverName)).append(",\"version\":").append(q(VERSION))
                .append(",\"motd\":").append(q(motd)).append(",\"httpPort\":").append(httpPort)
                .append(",\"roomPortStart\":").append(roomPortStart).append(",\"roomMax\":").append(roomMax)
                .append(",\"publicHost\":").append(q(publicHost)).append(",\"lanAddresses\":[");
        for (int i = 0; i < ips.size(); i++) { if (i > 0) sb.append(','); sb.append(q(ips.get(i))); }
        sb.append("],\"rooms\":[");
        String host = publicHostFor(ex);
        int k = 0;
        for (RoomCfg c : rooms.values()) { if (k++ > 0) sb.append(','); sb.append("{\"id\":").append(q(c.id)).append(",\"name\":").append(q(c.name)).append(",\"port\":").append(c.port).append(",\"address\":").append(q(host + ":" + c.port)).append(",\"status\":").append(q(roomStatus(c.id))).append('}'); }
        sb.append("]}");
        json(ex, 200, sb.toString());
    }

    String roomStatus(String id) { RoomRt rt = runtimes.get(id); return rt == null ? "stopped" : rt.status; }

    // ------------------------------------------------------------------ auth
    void apiAuth(HttpExchange ex, String method, List<String> p) throws IOException {
        if (p.size() == 2) { json(ex, 404, "{\"ok\":false,\"error\":\"not found\"}"); return; }
        String act = p.get(2);
        if ("register".equals(act) && "POST".equals(method)) {
            JsonValue b = parseBody(ex, 16 * 1024);
            if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"请求不是合法 JSON\"}"); return; }
            String name = b.getString("name", "").trim(), pw = b.getString("password", "");
            String err = null;
            synchronized (LOCK) {
                if (!validName(name)) err = "昵称需为 2–16 位中文、字母、数字、下划线或短横线";
                else if (pw.length() < 4 || pw.length() > 64) err = "密码长度需为 4–64 位";
                else if (findUserKey(name) != null || roomAccountKeys().contains(nameKey(name))) err = "该昵称已被注册（不区分大小写与全半角，请换一个名字或直接登录）";
                else {
                    String salt = newSalt();
                    JsonValue u = new JsonValue(JsonValue.ValueType.object);
                    u.addChild("salt", new JsonValue(salt)); u.addChild("hash", new JsonValue(hashPw(pw, salt)));
                    u.addChild("role", new JsonValue("user")); u.addChild("banned", new JsonValue(false));
                    u.addChild("created", new JsonValue(System.currentTimeMillis())); u.addChild("lastLogin", new JsonValue(System.currentTimeMillis()));
                    u.addChild("reason", new JsonValue(""));
                    users.get("users").addChild(name, u);
                    saveAccounts();
                    audit("auth.register", name, "ip=" + ex.getRemoteAddress().getAddress().getHostAddress());
                }
            }
            if (err != null) { json(ex, 400, "{\"ok\":false,\"error\":" + q(err) + "}"); return; }
            Session s = createSession(name, false, sessionTtlMs);
            json(ex, 200, "{\"ok\":true,\"user\":" + userJson(name) + ",\"token\":" + q(s.token) + ",\"expires\":" + s.expires + "}");
            return;
        }
        if ("login".equals(act) && "POST".equals(method)) {
            JsonValue b = parseBody(ex, 16 * 1024);
            if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"请求不是合法 JSON\"}"); return; }
            String name = b.getString("name", "").trim(), pw = b.getString("password", "");
            String ip = ex.getRemoteAddress().getAddress().getHostAddress();
            int fails = loginFails.getOrDefault(name, 0);
            if (fails >= 8) { json(ex, 429, "{\"ok\":false,\"error\":\"尝试次数过多，请稍后再试\"}"); return; }
            boolean ok = false, admin = false, banned = false; String reason = "";
            String loginName = name;
            synchronized (LOCK) {
                String key = findUserKey(name);
                JsonValue u = key == null ? null : users.get("users").get(key);
                if (u != null) {
                    loginName = key;
                    String h = hashPw(pw, u.getString("salt", ""));
                    ok = MessageDigest.isEqual(h.getBytes(StandardCharsets.UTF_8), u.getString("hash", "").getBytes(StandardCharsets.UTF_8));
                    admin = "admin".equals(u.getString("role", "user"));
                    banned = u.getBoolean("banned", false); reason = u.getString("reason", "");
                    if (ok && !banned) { u.remove("lastLogin"); u.addChild("lastLogin", new JsonValue(System.currentTimeMillis())); saveAccounts(); }
                } else {
                    // 中枢里还没有该账号：尝试从世界房间 users.json 迁移验证（旧房间自动开户的账号也能在中枢/启动器/任意房间登录）
                    RoomCred rc = findRoomCredential(name);
                    if (rc != null) {
                        String h = hashPw(pw, rc.salt);
                        if (MessageDigest.isEqual(h.getBytes(StandardCharsets.UTF_8), rc.hash.getBytes(StandardCharsets.UTF_8))) {
                            JsonValue nu = new JsonValue(JsonValue.ValueType.object);
                            nu.addChild("salt", new JsonValue(rc.salt)); nu.addChild("hash", new JsonValue(rc.hash));
                            nu.addChild("role", new JsonValue("user")); nu.addChild("banned", new JsonValue(false));
                            nu.addChild("created", new JsonValue(System.currentTimeMillis())); nu.addChild("lastLogin", new JsonValue(System.currentTimeMillis()));
                            nu.addChild("reason", new JsonValue(""));
                            users.get("users").addChild(rc.name, nu);
                            saveAccounts();
                            loginName = rc.name; ok = true; admin = false; banned = false; reason = "";
                            audit("auth.import_room", rc.name, "ip=" + ip);
                        }
                    }
                }
            }
            if (!ok) { loginFails.put(name, fails + 1); json(ex, 401, "{\"ok\":false,\"error\":\"账号或密码错误\"}"); return; }
            if (banned) { json(ex, 403, "{\"ok\":false,\"error\":" + q("账号已被封禁" + (reason.isEmpty() ? "" : "：" + reason)) + "}"); return; }
            loginFails.remove(name);
            Session s = createSession(loginName, admin, sessionTtlMs);
            audit("auth.login", loginName, "ip=" + ip);
            json(ex, 200, "{\"ok\":true,\"user\":" + userJson(loginName) + ",\"token\":" + q(s.token) + ",\"expires\":" + s.expires + "}");
            return;
        }
        if ("logout".equals(act) && "POST".equals(method)) {
            Session s = auth(ex);
            if (s != null) { sessions.remove(s.token); saveSessions(); }
            json(ex, 200, "{\"ok\":true}");
            return;
        }
        if ("me".equals(act) && "GET".equals(method)) {
            Session s = auth(ex);
            if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"未登录或令牌已过期\"}"); return; }
            synchronized (LOCK) { json(ex, 200, "{\"ok\":true,\"user\":" + userJson(s.user) + ",\"admin\":" + s.admin + ",\"expires\":" + s.expires + "}"); }
            return;
        }
        json(ex, 404, "{\"ok\":false,\"error\":\"未知认证接口\"}");
    }

    Session createSession(String user, boolean admin, long ttl) {
        Session s = new Session();
        s.token = newToken(); s.user = user; s.admin = admin; s.created = System.currentTimeMillis(); s.expires = s.created + ttl;
        sessions.put(s.token, s); saveSessions();
        return s;
    }

    String userJson(String name) {
        JsonValue u = users.get("users").get(name);
        if (u == null) return "{\"name\":" + q(name) + ",\"role\":\"user\"}";
        Online on = online.get(name);
        return "{\"name\":" + q(name) + ",\"role\":" + q(u.getString("role", "user")) + ",\"banned\":" + u.getBoolean("banned", false)
                + ",\"created\":" + u.getLong("created", 0) + ",\"lastLogin\":" + u.getLong("lastLogin", 0)
                + ",\"online\":" + (on != null && System.currentTimeMillis() - on.lastSeen < 90_000) + "}";
    }

    // ------------------------------------------------------------------ presence / friends / chat
    void apiPresence(HttpExchange ex, String method) throws IOException {
        if (!"POST".equals(method)) { json(ex, 405, "{\"ok\":false,\"error\":\"method\"}"); return; }
        Session s = auth(ex);
        if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"未登录\"}"); return; }
        JsonValue b = parseBody(ex, 8 * 1024);
        Online o = online.computeIfAbsent(s.user, k -> new Online());
        o.lastSeen = System.currentTimeMillis();
        if (b != null) {
            o.status = clip(b.getString("status", "online"), 16);
            o.room = clip(b.getString("room", ""), 32);
            o.client = clip(b.getString("client", ""), 32);
        }
        json(ex, 200, "{\"ok\":true,\"online\":" + activeSocialOnline() + "}");
    }

    void apiOnline(HttpExchange ex) throws IOException {
        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder("{\"ok\":true,\"count\":");
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, Online> e : online.entrySet()) if (now - e.getValue().lastSeen < 90_000) names.add(e.getKey());
        sb.append(names.size()).append(",\"players\":[");
        for (int i = 0; i < names.size(); i++) {
            Online o = online.get(names.get(i));
            if (i > 0) sb.append(',');
            sb.append("{\"name\":").append(q(names.get(i))).append(",\"status\":").append(q(o.status)).append(",\"room\":").append(q(o.room)).append('}');
        }
        sb.append("]}");
        json(ex, 200, sb.toString());
    }

    void apiFriends(HttpExchange ex, String method, List<String> p) throws IOException {
        Session s = auth(ex);
        if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"未登录\"}"); return; }
        String act = p.size() > 2 ? p.get(2) : "list";
        if ("list".equals(act)) {
            synchronized (LOCK) {
                JsonValue fr = social.get("friends").get(s.user);
                StringBuilder sb = new StringBuilder("{\"ok\":true,\"friends\":[");
                int i = 0; long now = System.currentTimeMillis();
                if (fr != null) for (JsonValue n = fr.child; n != null; n = n.next) {
                    String fn = n.asString(); Online on = online.get(fn);
                    if (i++ > 0) sb.append(',');
                    sb.append("{\"name\":").append(q(fn)).append(",\"online\":").append(on != null && now - on.lastSeen < 90_000).append(",\"room\":").append(q(on == null ? "" : on.room)).append('}');
                }
                sb.append("]}");
                json(ex, 200, sb.toString());
            }
            return;
        }
        if (!"POST".equals(method)) { json(ex, 405, "{\"ok\":false,\"error\":\"method\"}"); return; }
        JsonValue b = parseBody(ex, 8 * 1024);
        if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"bad json\"}"); return; }
        String target = b.getString("name", "").trim();
        if ("add".equals(act)) {
            String err = null;
            synchronized (LOCK) {
                if (target.equals(s.user)) err = "不能添加自己为好友";
                else if (!users.get("users").has(target)) err = "对方账号不存在";
                else {
                    addFriend(s.user, target); addFriend(target, s.user); saveSocial();
                    audit("friends.add", s.user, target);
                }
            }
            if (err != null) { json(ex, 400, "{\"ok\":false,\"error\":" + q(err) + "}"); return; }
            json(ex, 200, "{\"ok\":true}");
            return;
        }
        if ("remove".equals(act)) {
            synchronized (LOCK) { removeFriend(s.user, target); removeFriend(target, s.user); saveSocial(); }
            json(ex, 200, "{\"ok\":true}");
            return;
        }
        json(ex, 404, "{\"ok\":false,\"error\":\"not found\"}");
    }

    void addFriend(String a, String b) {
        JsonValue f = social.get("friends").get(a);
        if (f == null) { f = new JsonValue(JsonValue.ValueType.array); social.get("friends").addChild(a, f); }
        for (JsonValue n = f.child; n != null; n = n.next) if (b.equals(n.asString())) return;
        f.addChild(new JsonValue(b));
    }
    void removeFriend(String a, String b) {
        JsonValue f = social.get("friends").get(a);
        if (f == null) return;
        for (JsonValue n = f.child; n != null; n = n.next) if (b.equals(n.asString())) { n.remove(); break; }
    }

    void apiChat(HttpExchange ex, String method, Map<String, String> qy) throws IOException {
        if ("GET".equals(method)) {
            int limit = Math.min(200, Math.max(1, parseInt(qy.get("limit"), 60)));
            long since = parseNum(qy.getOrDefault("since", "0"));
            List<JsonValue> all = new ArrayList<>();
            synchronized (LOCK) { for (JsonValue v = chat.child; v != null; v = v.next) if (v.getLong("id", 0) > since) all.add(v); }
            if (all.size() > limit) all = all.subList(all.size() - limit, all.size());
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"messages\":[");
            for (int i = 0; i < all.size(); i++) { if (i > 0) sb.append(','); sb.append(chatJson(all.get(i))); }
            sb.append("]}");
            json(ex, 200, sb.toString());
            return;
        }
        if ("POST".equals(method)) {
            Session s = auth(ex);
            if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"请先登录后再发言\"}"); return; }
            JsonValue b = parseBody(ex, 8 * 1024);
            if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"bad json\"}"); return; }
            String text = b.getString("text", "").trim();
            if (text.isEmpty() || text.length() > 300) { json(ex, 400, "{\"ok\":false,\"error\":\"消息长度需为 1–300 字\"}"); return; }
            synchronized (LOCK) {
                JsonValue u = users.get("users").get(s.user);
                if (u != null && u.getBoolean("banned", false)) { json(ex, 403, "{\"ok\":false,\"error\":\"账号已被封禁\"}"); return; }
                JsonValue m = new JsonValue(JsonValue.ValueType.object);
                long id = chatSeq.getAndIncrement();
                m.addChild("id", new JsonValue(id)); m.addChild("from", new JsonValue(s.user)); m.addChild("text", new JsonValue(text));
                m.addChild("ts", new JsonValue(System.currentTimeMillis())); m.addChild("room", new JsonValue(clip(b.getString("room", ""), 24)));
                chat.addChild(m); saveChat();
                json(ex, 200, "{\"ok\":true,\"message\":" + chatJson(m) + "}");
            }
            return;
        }
        json(ex, 405, "{\"ok\":false,\"error\":\"method\"}");
    }

    String chatJson(JsonValue m) {
        return "{\"id\":" + m.getLong("id", 0) + ",\"from\":" + q(m.getString("from", "")) + ",\"text\":" + q(m.getString("text", ""))
                + ",\"ts\":" + m.getLong("ts", 0) + ",\"room\":" + q(m.getString("room", "")) + "}";
    }

    // ------------------------------------------------------------------ rooms
    void apiRooms(HttpExchange ex, String method, List<String> p, Map<String, String> qy) throws IOException {
        String host = publicHostFor(ex);
        if (p.size() == 2) {
            if ("GET".equals(method)) {
                boolean all = "1".equals(qy.get("all")) || "true".equals(qy.get("all"));
                StringBuilder sb = new StringBuilder("{\"ok\":true,\"host\":" + q(host) + ",\"rooms\":[");
                synchronized (LOCK) {
                    int i = 0;
                    for (RoomCfg c : rooms.values()) { if (i++ > 0) sb.append(','); sb.append(roomJson(c, host, all)); }
                }
                sb.append("]}");
                json(ex, 200, sb.toString());
                return;
            }
            if ("POST".equals(method)) {
                Session s = auth(ex);
                if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"请先登录后再创建世界\"}"); return; }
                JsonValue b = parseBody(ex, 16 * 1024);
                if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"bad json\"}"); return; }
                synchronized (LOCK) {
                    JsonValue u = users.get("users").get(s.user);
                    if (u != null && u.getBoolean("banned", false)) { json(ex, 403, "{\"ok\":false,\"error\":\"账号已被封禁\"}"); return; }
                    if (rooms.size() >= roomMax) { json(ex, 409, "{\"ok\":false,\"error\":\"世界数量已达上限(" + roomMax + ")，请先销毁不用的世界\"}"); return; }
                    int owned = 0; for (RoomCfg c0 : rooms.values()) if (s.user.equals(c0.owner)) owned++;
                    if (!s.admin && owned >= 3) { json(ex, 429, "{\"ok\":false,\"error\":\"每位旅人最多创建 3 个世界\"}"); return; }
                    String type = b.getString("worldType", "shanshui");
                    if (!WORLD_NAMES.containsKey(type)) { json(ex, 400, "{\"ok\":false,\"error\":\"未知地貌类型\"}"); return; }
                    String mode = b.getString("mode", "creative");
                    if (!"creative".equals(mode) && !"survival".equals(mode)) { json(ex, 400, "{\"ok\":false,\"error\":\"未知游戏模式\"}"); return; }
                    String name = clip(b.getString("name", "").trim(), 24);
                    if (name.isEmpty()) name = "云昭·曦月 · " + worldName(type);
                    String motd = clip(b.getString("motd", "").trim(), 80);
                    int port = allocPort();
                    if (port < 0) { json(ex, 409, "{\"ok\":false,\"error\":\"端口池已分配完\"}"); return; }
                    long seed = b.has("seed") ? Math.abs(b.getLong("seed", 0L)) : Math.abs(RNG.nextLong() % 900000000L) + 100000000L;
                    if (seed == 0) seed = 20261224L;
                    String id = "r-" + roomSeq.getAndIncrement();
                    while (rooms.containsKey(id)) id = "r-" + roomSeq.getAndIncrement();
                    RoomCfg c = newCfg(id, name, type, mode, port, roomHttpPortStart + (port - roomPortStart), seed, s.user);
                    c.motd = motd; c.autoStart = b.getBoolean("autoStart", true);
                    rooms.put(id, c); saveRooms();
                    audit("room.create", s.user, id + " " + name + " " + type + "/" + mode + " port=" + port);
                    boolean start = b.getBoolean("start", true);
                    String sres = start ? startRoom(id, s.user) : null;
                    JsonValue sj = sres == null ? null : JSON.parse(sres);
                    boolean okStart = sj == null || sj.getBoolean("ok", false);
                    json(ex, 200, "{\"ok\":true,\"room\":" + roomJson(c, host, true) + ",\"started\":" + okStart + "}");
                }
                return;
            }
            json(ex, 405, "{\"ok\":false,\"error\":\"method\"}");
            return;
        }
        String id = p.get(2);
        RoomCfg c;
        synchronized (LOCK) { c = rooms.get(id); }
        if (c == null) { json(ex, 404, "{\"ok\":false,\"error\":\"房间不存在\"}"); return; }
        if (p.size() == 3) {
            if ("GET".equals(method)) { json(ex, 200, "{\"ok\":true,\"room\":" + roomJson(c, host, true) + "}"); return; }
            if ("DELETE".equals(method)) {
                Session s = auth(ex);
                if (!isAdminOrOwner(s, c)) { json(ex, 403, "{\"ok\":false,\"error\":\"只有房主或管理员可以销毁世界\"}"); return; }
                stopRoom(id, s.user, false);
                synchronized (LOCK) {
                    rooms.remove(id); runtimes.remove(id); saveRooms();
                    deleteRec(new File(roomsWorldDir, id));
                    audit("room.delete", s.user, id);
                }
                json(ex, 200, "{\"ok\":true,\"message\":\"世界已销毁\"}");
                return;
            }
            json(ex, 405, "{\"ok\":false,\"error\":\"method\"}");
            return;
        }
        String act = p.get(3);
        if ("join".equals(act) && ("POST".equals(method) || "GET".equals(method))) {
            JsonValue b = "POST".equals(method) ? parseBody(ex, 4096) : null;
            String status;
            synchronized (LOCK) {
                RoomRt rt = runtimes.get(id);
                if (rt == null || !"running".equals(rt.status)) {
                    if (c.autoStart) startRoom(id, "join");
                }
                c.joins++; saveRooms();
                status = roomStatus(id);
            }
            audit("room.join", b != null ? clip(b.getString("user", "guest"), 24) : "guest", id + " host=" + host);
            json(ex, 200, "{\"ok\":true,\"host\":" + q(host) + ",\"port\":" + c.port + ",\"address\":" + q(host + ":" + c.port)
                    + ",\"status\":" + q(status) + ",\"room\":" + roomJson(c, host, false) + "}");
            return;
        }
        if ("start".equals(act) || "stop".equals(act) || "restart".equals(act)) {
            if (!"POST".equals(method)) { json(ex, 405, "{\"ok\":false,\"error\":\"method\"}"); return; }
            Session s = auth(ex);
            if (!isAdminOrOwner(s, c)) { json(ex, 403, "{\"ok\":false,\"error\":\"只有房主或管理员可以操作世界\"}"); return; }
            String actor = s == null ? "admin-token" : s.user;
            if ("stop".equals(act)) { json(ex, 200, stopRoom(id, actor, false)); return; }
            if ("restart".equals(act)) stopRoom(id, actor, false);
            json(ex, 200, startRoom(id, actor));
            return;
        }
        if ("config".equals(act) && "POST".equals(method)) {
            Session s = auth(ex);
            if (!isAdminOrOwner(s, c)) { json(ex, 403, "{\"ok\":false,\"error\":\"只有房主或管理员可以修改世界\"}"); return; }
            JsonValue b = parseBody(ex, 16 * 1024);
            if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"bad json\"}"); return; }
            synchronized (LOCK) {
                if (b.has("name")) c.name = clip(b.getString("name", c.name).trim(), 24);
                if (b.has("motd")) c.motd = clip(b.getString("motd", c.motd), 80);
                if (b.has("mode") && ("creative".equals(b.getString("mode")) || "survival".equals(b.getString("mode")))) c.mode = b.getString("mode");
                if (b.has("autoStart")) c.autoStart = b.getBoolean("autoStart", c.autoStart);
                if (b.has("maxPlayers")) c.maxPlayers = Math.max(2, Math.min(200, b.getInt("maxPlayers", c.maxPlayers)));
                saveRooms(); audit("room.config", s == null ? "admin-token" : s.user, id);
            }
            json(ex, 200, "{\"ok\":true,\"room\":" + roomJson(c, host, true) + "}");
            return;
        }
        if ("logs".equals(act) && "GET".equals(method)) {
            Session s = auth(ex);
            if (!isAdminOrOwner(s, c) && !isAdmin(ex, s)) { json(ex, 403, "{\"ok\":false,\"error\":\"forbidden\"}"); return; }
            json(ex, 200, "{\"ok\":true,\"id\":" + q(id) + ",\"log\":" + q(tail(roomLog(id), 120)) + "}");
            return;
        }
        json(ex, 404, "{\"ok\":false,\"error\":\"not found\"}");
    }

    static void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) { File[] ch = f.listFiles(); if (ch != null) for (File c : ch) deleteRec(c); }
        f.delete();
    }

    // ------------------------------------------------------------------ announcements / update
    void apiAnnouncements(HttpExchange ex, String method, List<String> p) throws IOException {
        if ("GET".equals(method)) {
            List<JsonValue> list = new ArrayList<>();
            synchronized (LOCK) { for (JsonValue v = announcements.child; v != null; v = v.next) list.add(v); }
            list.sort((a, b) -> {
                boolean pa = a.getBoolean("pinned", false), pb = b.getBoolean("pinned", false);
                if (pa != pb) return pa ? -1 : 1;
                return Long.compare(b.getLong("ts", 0), a.getLong("ts", 0));
            });
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
            for (int i = 0; i < list.size(); i++) { if (i > 0) sb.append(','); sb.append(annJson(list.get(i))); }
            sb.append("]}");
            json(ex, 200, sb.toString());
            return;
        }
        json(ex, 405, "{\"ok\":false,\"error\":\"method\"}");
    }

    String annJson(JsonValue v) {
        return "{\"id\":" + q(v.getString("id", "")) + ",\"title\":" + q(v.getString("title", "")) + ",\"text\":" + q(v.getString("text", ""))
                + ",\"ts\":" + v.getLong("ts", 0) + ",\"pinned\":" + v.getBoolean("pinned", false) + ",\"author\":" + q(v.getString("author", "")) + ",\"level\":" + q(v.getString("level", "info")) + "}";
    }

    void apiUpdate(HttpExchange ex, Map<String, String> qy) throws IOException {
        String platform = qy.getOrDefault("platform", "desktop");
        String url = "android".equalsIgnoreCase(platform) ? feed.getString("apkUrl", "") : feed.getString("downloadUrl", "");
        json(ex, 200, "{\"ok\":true,\"version\":" + q(feed.getString("version", VERSION)) + ",\"notes\":" + q(feed.getString("notes", ""))
                + ",\"url\":" + q(url) + ",\"downloadUrl\":" + q(feed.getString("downloadUrl", "")) + ",\"apkUrl\":" + q(feed.getString("apkUrl", ""))
                + ",\"sha256\":" + q(feed.getString("sha256", "")) + ",\"size\":" + feed.getLong("size", 0) + ",\"publishedAt\":" + feed.getLong("publishedAt", 0) + "}");
    }

    // ------------------------------------------------------------------ resources
    void apiResources(HttpExchange ex, String method, List<String> p, Map<String, String> qy) throws IOException {
        if (p.size() == 2 && "GET".equals(method)) {
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
            synchronized (LOCK) {
                int i = 0;
                for (JsonValue v = resourcesMeta.child; v != null; v = v.next) { if (i++ > 0) sb.append(','); sb.append(resourceJson(v, "", false)); }
            }
            sb.append("]}");
            json(ex, 200, sb.toString());
            return;
        }
        if (p.size() == 3 && "upload".equals(p.get(2)) && "POST".equals(method)) {
            Session s = auth(ex);
            if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"请先登录\"}"); return; }
            String name = clip(qy.getOrDefault("name", "").trim(), 80), desc = clip(qy.getOrDefault("desc", "").trim(), 200);
            if (name.isEmpty()) { json(ex, 400, "{\"ok\":false,\"error\":\"缺少 name 参数\"}"); return; }
            int max = assetLimitMb * 1024 * 1024;
            byte[] body = readBody(ex, max);
            if (body == null) { json(ex, 413, "{\"ok\":false,\"error\":\"文件超过上限 " + assetLimitMb + "MB\"}"); return; }
            if (body.length == 0) { json(ex, 400, "{\"ok\":false,\"error\":\"文件为空\"}"); return; }
            String id = "res-" + (1000 + idSeq.getAndIncrement());
            File out = new File(resourcesDir, id + ".bin");
            Files.write(out.toPath(), body);
            JsonValue m = new JsonValue(JsonValue.ValueType.object);
            m.addChild("id", new JsonValue(id)); m.addChild("name", new JsonValue(name)); m.addChild("desc", new JsonValue(desc));
            m.addChild("size", new JsonValue(body.length)); m.addChild("sha256", new JsonValue(sha256(body)));
            m.addChild("uploader", new JsonValue(s.user)); m.addChild("ts", new JsonValue(System.currentTimeMillis())); m.addChild("downloads", new JsonValue(0));
            synchronized (LOCK) { resourcesMeta.addChild(m); saveResources(); }
            audit("resource.upload", s.user, id + " " + name + " " + body.length + "B");
            json(ex, 200, "{\"ok\":true,\"item\":" + resourceJson(m, publicHostFor(ex), false) + "}");
            return;
        }
        if (p.size() >= 3) {
            String id = p.get(2);
            JsonValue meta = null;
            synchronized (LOCK) { for (JsonValue v = resourcesMeta.child; v != null; v = v.next) if (id.equals(v.getString("id", ""))) { meta = v; break; } }
            if (meta == null) { json(ex, 404, "{\"ok\":false,\"error\":\"资源不存在\"}"); return; }
            if (p.size() == 4 && "download".equals(p.get(3))) {
                File f = new File(resourcesDir, id + ".bin");
                if (!f.isFile()) { json(ex, 404, "{\"ok\":false,\"error\":\"文件丢失\"}"); return; }
                synchronized (LOCK) { meta.remove("downloads"); meta.addChild("downloads", new JsonValue(meta.getLong("downloads", 0) + 1)); saveResources(); }
                Headers h = ex.getResponseHeaders();
                String type = qy.containsKey("inline") ? "application/octet-stream" : "application/octet-stream";
                h.set("Content-Type", type);
                h.set("Content-Disposition", "attachment; filename*=UTF-8''" + urlEnc(meta.getString("name", id)));
                byte[] data = Files.readAllBytes(f.toPath());
                h.set("Content-Length", String.valueOf(data.length));
                h.set("Access-Control-Allow-Origin", "*");
                ex.sendResponseHeaders(200, data.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(data); }
                return;
            }
            if (p.size() == 3 && "DELETE".equals(method)) {
                Session s = auth(ex);
                if (s == null || (!s.admin && !s.user.equals(meta.getString("uploader", "")))) { json(ex, 403, "{\"ok\":false,\"error\":\"只有上传者或管理员可以删除\"}"); return; }
                synchronized (LOCK) { meta.remove(); saveResources(); }
                new File(resourcesDir, id + ".bin").delete();
                audit("resource.delete", s.user, id);
                json(ex, 200, "{\"ok\":true}");
                return;
            }
        }
        json(ex, 404, "{\"ok\":false,\"error\":\"not found\"}");
    }

    String resourceJson(JsonValue v, String host, boolean detailed) {
        return "{\"id\":" + q(v.getString("id", "")) + ",\"name\":" + q(v.getString("name", "")) + ",\"desc\":" + q(v.getString("desc", ""))
                + ",\"size\":" + v.getLong("size", 0) + ",\"sha256\":" + q(v.getString("sha256", "")) + ",\"uploader\":" + q(v.getString("uploader", ""))
                + ",\"ts\":" + v.getLong("ts", 0) + ",\"downloads\":" + v.getLong("downloads", 0)
                + ",\"downloadUrl\":" + q("/api/resources/" + v.getString("id", "") + "/download") + "}";
    }

    // ------------------------------------------------------------------ character models
    void apiModels(HttpExchange ex, String method, List<String> p, Map<String, String> qy) throws IOException {
        if (p.size() == 2 && "GET".equals(method)) {
            List<JsonValue> list = new ArrayList<>();
            synchronized (LOCK) { for (JsonValue v = modelsMeta.child; v != null; v = v.next) list.add(v); }
            list.sort((a, b) -> Long.compare(b.getLong("ts", 0), a.getLong("ts", 0)));
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
            for (int i = 0; i < list.size(); i++) { if (i > 0) sb.append(','); sb.append(modelJson(list.get(i))); }
            sb.append("]}");
            json(ex, 200, sb.toString());
            return;
        }
        if (p.size() == 2 && "POST".equals(method)) {
            Session s = auth(ex);
            if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"请先登录后再上传模型\"}"); return; }
            byte[] raw = readBody(ex, 512 * 1024);
            if (raw == null) { json(ex, 413, "{\"ok\":false,\"error\":\"模型文件过大（上限 512KB）\"}"); return; }
            JsonValue model;
            try { model = JSON.parse(new String(raw, StandardCharsets.UTF_8)); } catch (Exception e) { model = null; }
            if (model == null) { json(ex, 400, "{\"ok\":false,\"error\":\"模型不是合法 JSON\"}"); return; }
            String verr = validateModel(model);
            if (verr != null) { json(ex, 400, "{\"ok\":false,\"error\":" + q(verr) + "}"); return; }
            synchronized (LOCK) {
                int mine = 0; for (JsonValue v = modelsMeta.child; v != null; v = v.next) if (s.user.equals(v.getString("uploader", ""))) mine++;
                if (mine >= 30) { json(ex, 429, "{\"ok\":false,\"error\":\"每位作者最多上传 30 个模型\"}"); return; }
                String id = "mdl-" + (1000 + idSeq.getAndIncrement());
                String mname = clip(model.getString("name", "未命名模型").trim(), 32);
                model.remove("name"); model.addChild("name", new JsonValue(mname));
                File out = new File(modelsDir, id + ".json");
                writeJson(out, model);
                JsonValue meta = new JsonValue(JsonValue.ValueType.object);
                meta.addChild("id", new JsonValue(id)); meta.addChild("name", new JsonValue(mname));
                meta.addChild("author", new JsonValue(clip(qy.getOrDefault("author", s.user).trim(), 24)));
                meta.addChild("uploader", new JsonValue(s.user)); meta.addChild("desc", new JsonValue(clip(qy.getOrDefault("desc", "").trim(), 160)));
                meta.addChild("ts", new JsonValue(System.currentTimeMillis())); meta.addChild("size", new JsonValue(raw.length));
                meta.addChild("downloads", new JsonValue(0)); meta.addChild("parts", new JsonValue(countChildren(model.get("parts"))));
                modelsMeta.addChild(meta); saveModels();
                audit("model.upload", s.user, id + " " + mname + " parts=" + meta.getInt("parts", 0));
                json(ex, 200, "{\"ok\":true,\"item\":" + modelJson(meta) + "}");
            }
            return;
        }
        if (p.size() >= 3) {
            String id = p.get(2);
            JsonValue meta = null;
            synchronized (LOCK) { for (JsonValue v = modelsMeta.child; v != null; v = v.next) if (id.equals(v.getString("id", ""))) { meta = v; break; } }
            if (meta == null) { json(ex, 404, "{\"ok\":false,\"error\":\"模型不存在\"}"); return; }
            if (p.size() == 4 && "download".equals(p.get(3))) {
                File f = new File(modelsDir, id + ".json");
                if (!f.isFile()) { json(ex, 404, "{\"ok\":false,\"error\":\"模型文件丢失\"}"); return; }
                synchronized (LOCK) { meta.remove("downloads"); meta.addChild("downloads", new JsonValue(meta.getLong("downloads", 0) + 1)); saveModels(); }
                byte[] data = Files.readAllBytes(f.toPath());
                Headers h = ex.getResponseHeaders();
                h.set("Content-Type", "application/json; charset=utf-8");
                h.set("Content-Disposition", "attachment; filename=\"" + id + ".json\"; filename*=UTF-8''" + urlEnc(meta.getString("name", "model") + ".json"));
                h.set("Content-Length", String.valueOf(data.length));
                h.set("Access-Control-Allow-Origin", "*");
                ex.sendResponseHeaders(200, data.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(data); }
                return;
            }
            if (p.size() == 3 && "DELETE".equals(method)) {
                Session s = auth(ex);
                if (s == null || (!s.admin && !s.user.equals(meta.getString("uploader", "")))) { json(ex, 403, "{\"ok\":false,\"error\":\"只有作者或管理员可以删除\"}"); return; }
                synchronized (LOCK) { meta.remove(); saveModels(); }
                new File(modelsDir, id + ".json").delete();
                audit("model.delete", s.user, id);
                json(ex, 200, "{\"ok\":true}");
                return;
            }
        }
        json(ex, 404, "{\"ok\":false,\"error\":\"not found\"}");
    }

    static String validateModel(JsonValue model) {
        if (model == null || !model.isObject()) return "模型必须是 JSON 对象";
        String name = model.getString("name", "");
        if (name.trim().isEmpty() || name.length() > 32) return "模型名称需为 1–32 字";
        JsonValue parts = model.get("parts");
        if (parts == null || !parts.isArray()) return "缺少 parts 部件数组";
        int n = 0;
        for (JsonValue p = parts.child; p != null; p = p.next) {
            n++;
            if (n > 40) return "部件数量超过 40 个";
            if (!MODEL_KINDS.containsKey(p.getString("kind", ""))) return "第 " + n + " 个部件 kind 非法（仅支持 leg_l/leg_r/arm_l/arm_r/body/head）";
            for (String key : new String[]{"pivot", "offset", "size", "color"}) {
                JsonValue a = p.get(key);
                if (a == null || !a.isArray() || countChildren(a) != 3) return "第 " + n + " 个部件缺少长度为 3 的 " + key;
                for (JsonValue x = a.child; x != null; x = x.next) {
                    float f = x.asFloat();
                    if (Float.isNaN(f) || Float.isInfinite(f)) return "第 " + n + " 个部件 " + key + " 含非法数字";
                    if ("size".equals(key) && (f < 0f || f > 6f)) return "第 " + n + " 个部件 size 超出 0–6";
                    if ("color".equals(key) && (f < 0f || f > 1.01f)) return "第 " + n + " 个部件 color 需在 0–1";
                    if (("pivot".equals(key) || "offset".equals(key)) && Math.abs(f) > 8f) return "第 " + n + " 个部件坐标超出 ±8";
                }
            }
            if (p.has("name") && p.getString("name", "").length() > 24) return "第 " + n + " 个部件名称过长";
        }
        if (n < 1) return "至少需要 1 个部件";
        return null;
    }

    String modelJson(JsonValue v) {
        return "{\"id\":" + q(v.getString("id", "")) + ",\"name\":" + q(v.getString("name", "")) + ",\"author\":" + q(v.getString("author", ""))
                + ",\"uploader\":" + q(v.getString("uploader", "")) + ",\"desc\":" + q(v.getString("desc", "")) + ",\"parts\":" + v.getInt("parts", 0)
                + ",\"size\":" + v.getLong("size", 0) + ",\"ts\":" + v.getLong("ts", 0) + ",\"downloads\":" + v.getLong("downloads", 0)
                + ",\"downloadUrl\":" + q("/api/models/" + v.getString("id", "") + "/download") + "}";
    }

    // ------------------------------------------------------------------ cloud worlds
    void apiWorlds(HttpExchange ex, String method, List<String> p, Map<String, String> qy) throws IOException {
        if (p.size() == 2 && "GET".equals(method)) {
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
            synchronized (LOCK) {
                int i = 0;
                for (JsonValue v = worldsMeta.child; v != null; v = v.next) { if (i++ > 0) sb.append(','); sb.append(worldJson(v)); }
            }
            sb.append("]}");
            json(ex, 200, sb.toString());
            return;
        }
        if (p.size() == 3 && "upload".equals(p.get(2)) && "POST".equals(method)) {
            Session s = auth(ex);
            if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"请先登录\"}"); return; }
            byte[] raw = readBody(ex, 16 * 1024 * 1024);
            if (raw == null) { json(ex, 413, "{\"ok\":false,\"error\":\"云存档超过 16MB 上限\"}"); return; }
            if (raw.length == 0) { json(ex, 400, "{\"ok\":false,\"error\":\"存档为空\"}"); return; }
            String name = clip(qy.getOrDefault("name", "未命名山河").trim(), 32);
            String type = qy.getOrDefault("worldType", "shanshui"); if (!WORLD_NAMES.containsKey(type)) type = "shanshui";
            String mode = "survival".equals(qy.get("mode")) ? "survival" : "creative";
            String id = "w-" + (1000 + idSeq.getAndIncrement());
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (GZIPOutputStream gz = new GZIPOutputStream(bos)) { gz.write(raw); }
            byte[] gzBytes = bos.toByteArray();
            Files.write(new File(worldsDir, id + ".gz").toPath(), gzBytes);
            JsonValue meta = new JsonValue(JsonValue.ValueType.object);
            meta.addChild("id", new JsonValue(id)); meta.addChild("name", new JsonValue(name)); meta.addChild("owner", new JsonValue(s.user));
            meta.addChild("seed", new JsonValue(parseNum(qy.getOrDefault("seed", "0")))); meta.addChild("worldType", new JsonValue(type));
            meta.addChild("mode", new JsonValue(mode)); meta.addChild("size", new JsonValue(raw.length)); meta.addChild("gzSize", new JsonValue(gzBytes.length));
            meta.addChild("sha256", new JsonValue(sha256(raw))); meta.addChild("ts", new JsonValue(System.currentTimeMillis()));
            meta.addChild("downloads", new JsonValue(0));
            synchronized (LOCK) { worldsMeta.addChild(meta); saveWorlds(); }
            audit("world.upload", s.user, id + " " + name + " raw=" + raw.length + " gz=" + gzBytes.length);
            json(ex, 200, "{\"ok\":true,\"item\":" + worldJson(meta) + "}");
            return;
        }
        if (p.size() >= 3) {
            String id = p.get(2);
            JsonValue meta = null;
            synchronized (LOCK) { for (JsonValue v = worldsMeta.child; v != null; v = v.next) if (id.equals(v.getString("id", ""))) { meta = v; break; } }
            if (meta == null) { json(ex, 404, "{\"ok\":false,\"error\":\"云存档不存在\"}"); return; }
            if (p.size() == 4 && "download".equals(p.get(3))) {
                File f = new File(worldsDir, id + ".gz");
                if (!f.isFile()) { json(ex, 404, "{\"ok\":false,\"error\":\"文件丢失\"}"); return; }
                synchronized (LOCK) { meta.remove("downloads"); meta.addChild("downloads", new JsonValue(meta.getLong("downloads", 0) + 1)); saveWorlds(); }
                Headers h = ex.getResponseHeaders();
                h.set("Content-Type", "application/gzip");
                h.set("Content-Disposition", "attachment; filename=\"" + id + ".json.gz\"; filename*=UTF-8''" + urlEnc(meta.getString("name", "world") + ".json.gz"));
                byte[] data = Files.readAllBytes(f.toPath());
                h.set("Content-Length", String.valueOf(data.length));
                h.set("Access-Control-Allow-Origin", "*");
                ex.sendResponseHeaders(200, data.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(data); }
                return;
            }
            if (p.size() == 3 && "DELETE".equals(method)) {
                Session s = auth(ex);
                if (s == null || (!s.admin && !s.user.equals(meta.getString("owner", "")))) { json(ex, 403, "{\"ok\":false,\"error\":\"只有存档所有者或管理员可以删除\"}"); return; }
                synchronized (LOCK) { meta.remove(); saveWorlds(); }
                new File(worldsDir, id + ".gz").delete();
                audit("world.delete", s.user, id);
                json(ex, 200, "{\"ok\":true}");
                return;
            }
        }
        json(ex, 404, "{\"ok\":false,\"error\":\"not found\"}");
    }

    String worldJson(JsonValue v) {
        return "{\"id\":" + q(v.getString("id", "")) + ",\"name\":" + q(v.getString("name", "")) + ",\"owner\":" + q(v.getString("owner", ""))
                + ",\"seed\":" + v.getLong("seed", 0) + ",\"worldType\":" + q(v.getString("worldType", "shanshui")) + ",\"worldName\":" + q(worldName(v.getString("worldType", "shanshui")))
                + ",\"mode\":" + q(v.getString("mode", "creative")) + ",\"size\":" + v.getLong("size", 0) + ",\"gzSize\":" + v.getLong("gzSize", 0)
                + ",\"sha256\":" + q(v.getString("sha256", "")) + ",\"ts\":" + v.getLong("ts", 0) + ",\"downloads\":" + v.getLong("downloads", 0)
                + ",\"downloadUrl\":" + q("/api/worlds/" + v.getString("id", "") + "/download") + "}";
    }

    // ------------------------------------------------------------------ leaderboard
    void apiLeaderboard(HttpExchange ex, String method, Map<String, String> qy) throws IOException {
        if ("GET".equals(method)) {
            int limit = Math.min(100, Math.max(1, parseInt(qy.get("limit"), 20)));
            List<Map.Entry<String, JsonValue>> list = new ArrayList<>();
            synchronized (LOCK) { for (JsonValue v = leaderboard.child; v != null; v = v.next) list.add(new java.util.AbstractMap.SimpleEntry<>(v.name, v)); }
            list.sort((a, b) -> Double.compare(b.getValue().getFloat("score", 0f), a.getValue().getFloat("score", 0f)));
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
            for (int i = 0; i < Math.min(limit, list.size()); i++) {
                Map.Entry<String, JsonValue> e = list.get(i); JsonValue v = e.getValue();
                if (i > 0) sb.append(',');
                sb.append("{\"rank\":").append(i + 1).append(",\"name\":").append(q(e.getKey()))
                        .append(",\"playtime\":").append(v.getLong("playtime", 0)).append(",\"kills\":").append(v.getLong("kills", 0))
                        .append(",\"blocks\":").append(v.getLong("blocks", 0)).append(",\"deaths\":").append(v.getLong("deaths", 0))
                        .append(",\"score\":").append(v.getFloat("score", 0f)).append(",\"updatedAt\":").append(v.getLong("updatedAt", 0)).append('}');
            }
            sb.append("]}");
            json(ex, 200, sb.toString());
            return;
        }
        if ("POST".equals(method)) {
            Session s = auth(ex);
            if (s == null) { json(ex, 401, "{\"ok\":false,\"error\":\"请先登录\"}"); return; }
            JsonValue b = parseBody(ex, 4096);
            if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"bad json\"}"); return; }
            long play = clampL(b.getLong("playtime", 0), 0, 10_000_000), kills = clampL(b.getLong("kills", 0), 0, 10_000_000);
            long blocks = clampL(b.getLong("blocks", 0), 0, 100_000_000), deaths = clampL(b.getLong("deaths", 0), 0, 10_000_000);
            synchronized (LOCK) {
                JsonValue v = leaderboard.get(s.user);
                if (v == null) { v = new JsonValue(JsonValue.ValueType.object); leaderboard.addChild(s.user, v); }
                long p0 = Math.max(play, v.getLong("playtime", 0)), k0 = Math.max(kills, v.getLong("kills", 0));
                long b0 = Math.max(blocks, v.getLong("blocks", 0)), d0 = Math.max(deaths, v.getLong("deaths", 0));
                float score = p0 * 1.0f + k0 * 10f + b0 * 2f - d0 * 2f;
                v.remove("playtime"); v.addChild("playtime", new JsonValue(p0));
                v.remove("kills"); v.addChild("kills", new JsonValue(k0));
                v.remove("blocks"); v.addChild("blocks", new JsonValue(b0));
                v.remove("deaths"); v.addChild("deaths", new JsonValue(d0));
                v.remove("score"); v.addChild("score", new JsonValue(score));
                v.remove("updatedAt"); v.addChild("updatedAt", new JsonValue(System.currentTimeMillis()));
                saveLeaderboard();
            }
            json(ex, 200, "{\"ok\":true}");
            return;
        }
        json(ex, 405, "{\"ok\":false,\"error\":\"method\"}");
    }

    static long clampL(long v, long lo, long hi) { return Math.max(lo, Math.min(hi, v)); }
    static int parseInt(String s, int def) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; } }
    static String clip(String s, int max) { if (s == null) return ""; s = s.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "").trim(); return s.length() > max ? s.substring(0, max) : s; }

    // ------------------------------------------------------------------ admin
    void apiAdmin(HttpExchange ex, String method, List<String> p, Map<String, String> qy) throws IOException {
        String act = p.size() > 2 ? p.get(2) : "";
        if ("login".equals(act) && "POST".equals(method)) {
            JsonValue b = parseBody(ex, 4096);
            if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"bad json\"}"); return; }
            String u = b.getString("user", "").trim(), pw = b.getString("password", "");
            String ip = ex.getRemoteAddress().getAddress().getHostAddress();
            int fails = loginFails.getOrDefault("admin:" + ip, 0);
            if (fails >= 10) { json(ex, 429, "{\"ok\":false,\"error\":\"尝试过多，请稍后再试\"}"); return; }
            boolean ok = false; boolean admin = true;
            String adminLoginName = u;
            if (u.equals(adminUser) && pw.equals(adminPassword)) ok = true;
            else {
                synchronized (LOCK) {
                    String key = findUserKey(u);
                    JsonValue acc = key == null ? null : users.get("users").get(key);
                    if (acc != null && "admin".equals(acc.getString("role", "user")) && !acc.getBoolean("banned", false)) {
                        String h = hashPw(pw, acc.getString("salt", ""));
                        ok = MessageDigest.isEqual(h.getBytes(StandardCharsets.UTF_8), acc.getString("hash", "").getBytes(StandardCharsets.UTF_8));
                        if (ok) adminLoginName = key;
                    }
                }
            }
            if (!ok) { loginFails.put("admin:" + ip, fails + 1); json(ex, 401, "{\"ok\":false,\"error\":\"管理员账号或密码错误\"}"); return; }
            loginFails.remove("admin:" + ip);
            Session s = createSession(ok && adminLoginName.equals(adminUser) ? adminUser : adminLoginName, true, 12 * 3600_000L);
            audit("admin.login", adminLoginName, "ip=" + ip);
            json(ex, 200, "{\"ok\":true,\"token\":" + q(s.token) + ",\"expires\":" + s.expires + ",\"user\":" + q(s.user) + "}");
            return;
        }
        Session s = auth(ex);
        if (!isAdmin(ex, s)) { json(ex, 401, "{\"ok\":false,\"error\":\"需要管理员身份\"}"); return; }
        String actor = s != null ? s.user : "admin-token";
        if ("overview".equals(act)) { adminOverview(ex); return; }
        if ("users".equals(act) && p.size() == 3) {
            String q = qy.getOrDefault("q", "").trim().toLowerCase(Locale.ROOT);
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"users\":[");
            synchronized (LOCK) {
                int i = 0;
                for (JsonValue v = users.get("users").child; v != null; v = v.next) {
                    if (!q.isEmpty() && !v.name.toLowerCase(Locale.ROOT).contains(q)) continue;
                    if (i++ > 0) sb.append(',');
                    Online on = online.get(v.name);
                    sb.append("{\"name\":").append(q(v.name)).append(",\"role\":").append(q(v.getString("role", "user")))
                            .append(",\"banned\":").append(v.getBoolean("banned", false)).append(",\"reason\":").append(q(v.getString("reason", "")))
                            .append(",\"created\":").append(v.getLong("created", 0)).append(",\"lastLogin\":").append(v.getLong("lastLogin", 0))
                            .append(",\"online\":").append(on != null && System.currentTimeMillis() - on.lastSeen < 90_000).append('}');
                }
            }
            sb.append("]}");
            json(ex, 200, sb.toString());
            return;
        }
        if ("users".equals(act) && p.size() >= 5) {
            String uname = p.get(3);
            if ("ban".equals(p.get(4)) && "POST".equals(method)) {
                JsonValue b = parseBody(ex, 4096);
                boolean banned = b != null && b.getBoolean("banned", true);
                String reason = b == null ? "" : clip(b.getString("reason", ""), 80);
                String err = null;
                synchronized (LOCK) {
                    JsonValue u = users.get("users").get(uname);
                    if (u == null) err = "用户不存在";
                    else if ("admin".equals(u.getString("role", "user"))) err = "不能封禁管理员账号";
                    else {
                        u.remove("banned"); u.addChild("banned", new JsonValue(banned));
                        u.remove("reason"); u.addChild("reason", new JsonValue(reason));
                        saveAccounts();
                        if (banned) { for (Session se : sessions.values()) if (uname.equals(se.user) && !se.admin) sessions.remove(se.token); saveSessions(); }
                        audit(banned ? "user.ban" : "user.unban", actor, uname + " " + reason);
                    }
                }
                if (err != null) { json(ex, 400, "{\"ok\":false,\"error\":" + q(err) + "}"); return; }
                json(ex, 200, "{\"ok\":true}");
                return;
            }
            if ("role".equals(p.get(4)) && "POST".equals(method)) {
                JsonValue b = parseBody(ex, 4096);
                String role = b == null ? "user" : b.getString("role", "user");
                if (!"admin".equals(role) && !"user".equals(role)) { json(ex, 400, "{\"ok\":false,\"error\":\"角色仅支持 user / admin\"}"); return; }
                synchronized (LOCK) {
                    JsonValue u = users.get("users").get(uname);
                    if (u == null) { json(ex, 404, "{\"ok\":false,\"error\":\"用户不存在\"}"); return; }
                    u.remove("role"); u.addChild("role", new JsonValue(role)); saveAccounts();
                    audit("user.role", actor, uname + " -> " + role);
                }
                json(ex, 200, "{\"ok\":true}");
                return;
            }
        }
        if ("rooms".equals(act) && p.size() >= 4) {
            String rid = p.get(3);
            if (p.size() >= 5 && "logs".equals(p.get(4))) {
                File f = roomLog(rid);
                json(ex, 200, "{\"ok\":true,\"id\":" + q(rid) + ",\"log\":" + q(tail(f, 150)) + "}");
                return;
            }
        }
        if ("announcements".equals(act)) {
            if ("POST".equals(method)) {
                JsonValue b = parseBody(ex, 16 * 1024);
                if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"bad json\"}"); return; }
                String title = clip(b.getString("title", "").trim(), 40), text = clip(b.getString("text", "").trim(), 600);
                if (title.isEmpty() || text.isEmpty()) { json(ex, 400, "{\"ok\":false,\"error\":\"标题和内容不能为空\"}"); return; }
                String level = b.getString("level", "info"); if (!"info".equals(level) && !"warn".equals(level) && !"hot".equals(level)) level = "info";
                JsonValue m = new JsonValue(JsonValue.ValueType.object);
                String id = "ann-" + annSeq.getAndIncrement();
                m.addChild("id", new JsonValue(id)); m.addChild("title", new JsonValue(title)); m.addChild("text", new JsonValue(text));
                m.addChild("ts", new JsonValue(System.currentTimeMillis())); m.addChild("pinned", new JsonValue(b.getBoolean("pinned", false)));
                m.addChild("author", new JsonValue(actor)); m.addChild("level", new JsonValue(level));
                synchronized (LOCK) { announcements.addChild(m); saveAnnouncements(); }
                audit("announcement.create", actor, id + " " + title);
                json(ex, 200, "{\"ok\":true,\"item\":" + annJson(m) + "}");
                return;
            }
            if (p.size() >= 4 && "DELETE".equals(method)) {
                String id = p.get(3);
                synchronized (LOCK) {
                    for (JsonValue v = announcements.child; v != null; v = v.next) if (id.equals(v.getString("id", ""))) { v.remove(); break; }
                    saveAnnouncements();
                }
                audit("announcement.delete", actor, id);
                json(ex, 200, "{\"ok\":true}");
                return;
            }
        }
        if ("feed".equals(act) && "POST".equals(method)) {
            JsonValue b = parseBody(ex, 16 * 1024);
            if (b == null) { json(ex, 400, "{\"ok\":false,\"error\":\"bad json\"}"); return; }
            String ver = clip(b.getString("version", "").trim(), 16);
            if (!ver.matches("\\d+\\.\\d+(\\.\\d+)?")) { json(ex, 400, "{\"ok\":false,\"error\":\"版本号格式应类似 1.5.0\"}"); return; }
            synchronized (LOCK) {
                JsonValue old = new JsonValue(JsonValue.ValueType.object);
                old.addChild("version", new JsonValue(feed.getString("version", "")));
                old.addChild("notes", new JsonValue(feed.getString("notes", "")));
                old.addChild("downloadUrl", new JsonValue(feed.getString("downloadUrl", "")));
                old.addChild("apkUrl", new JsonValue(feed.getString("apkUrl", "")));
                old.addChild("publishedAt", new JsonValue(feed.getLong("publishedAt", 0)));
                JsonValue hist = feed.get("history"); if (hist == null) { hist = new JsonValue(JsonValue.ValueType.array); feed.addChild("history", hist); }
                hist.addChild(old);
                while (countChildren(hist) > 20) hist.child.remove();
                feed.remove("version"); feed.addChild("version", new JsonValue(ver));
                feed.remove("notes"); feed.addChild("notes", new JsonValue(clip(b.getString("notes", ""), 2000)));
                feed.remove("downloadUrl"); feed.addChild("downloadUrl", new JsonValue(clip(b.getString("downloadUrl", "").trim(), 500)));
                feed.remove("apkUrl"); feed.addChild("apkUrl", new JsonValue(clip(b.getString("apkUrl", "").trim(), 500)));
                feed.remove("sha256"); feed.addChild("sha256", new JsonValue(clip(b.getString("sha256", "").trim(), 128)));
                feed.remove("size"); feed.addChild("size", new JsonValue(Math.max(0, b.getLong("size", 0))));
                feed.remove("publishedAt"); feed.addChild("publishedAt", new JsonValue(System.currentTimeMillis()));
                saveFeed();
            }
            audit("feed.publish", actor, ver);
            json(ex, 200, "{\"ok\":true}");
            return;
        }
        if ("feed".equals(act) && "GET".equals(method)) {
            json(ex, 200, "{\"ok\":true,\"feed\":" + feed.toJson(JsonWriter.OutputType.json) + "}");
            return;
        }
        if ("audit".equals(act)) {
            int limit = Math.min(500, Math.max(1, parseInt(qy.get("limit"), 120)));
            List<String> copy; synchronized (audit) { copy = new ArrayList<>(audit); }
            StringBuilder sb = new StringBuilder("{\"ok\":true,\"items\":[");
            int from = Math.max(0, copy.size() - limit);
            for (int i = copy.size() - 1; i >= from; i--) { if (i < copy.size() - 1) sb.append(','); sb.append(q(copy.get(i))); }
            sb.append("]}");
            json(ex, 200, sb.toString());
            return;
        }
        if ("masterlog".equals(act) && "GET".equals(method)) {
            int limit = Math.min(500, Math.max(1, parseInt(qy.get("lines"), 120)));
            json(ex, 200, "{\"ok\":true,\"log\":" + q(tail(new File(logsDir, "master.log"), limit)) + "}");
            return;
        }
        if ("save".equals(act) && "POST".equals(method)) {
            synchronized (LOCK) { saveAll(); }
            json(ex, 200, "{\"ok\":true,\"message\":\"已落盘\"}");
            return;
        }
        json(ex, 404, "{\"ok\":false,\"error\":\"未知管理接口\"}");
    }

    void adminOverview(HttpExchange ex) throws IOException {
        double cpuLoad = -1, memTotal = 0, memFree = 0;
        try {
            OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            cpuLoad = os.getCpuLoad();
            memTotal = os.getTotalMemorySize(); memFree = os.getFreeMemorySize();
        } catch (Throwable ignored) {}
        if (memTotal <= 0) { try { memTotal = ((OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getTotalPhysicalMemorySize(); memFree = ((OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getFreePhysicalMemorySize(); } catch (Throwable ignored) {} }
        File disk = dataDir;
        long diskTotal = disk.getTotalSpace(), diskFree = disk.getUsableSpace();
        Runtime rt = Runtime.getRuntime();
        int running = 0;
        for (RoomCfg c : rooms.values()) { RoomRt r = runtimes.get(c.id); if (r != null && "running".equals(r.status)) running++; }
        LiveStat ls = collectLiveStats();
        StringBuilder sb = new StringBuilder(1200);
        sb.append("{\"ok\":true,\"name\":").append(q(serverName)).append(",\"version\":").append(q(VERSION))
                .append(",\"uptime\":").append((System.currentTimeMillis() - startMs) / 1000)
                .append(",\"time\":").append(System.currentTimeMillis())
                .append(",\"os\":").append(q(System.getProperty("os.name", "") + " " + System.getProperty("os.version", "") + " / " + System.getProperty("os.arch", "")))
                .append(",\"java\":").append(q(System.getProperty("java.version", "")))
                .append(",\"cores\":").append(rt.availableProcessors())
                .append(",\"cpuLoad\":").append(Math.round(cpuLoad * 1000) / 1000.0)
                .append(",\"memTotal\":").append((long) memTotal).append(",\"memFree\":").append((long) memFree)
                .append(",\"diskTotal\":").append(diskTotal).append(",\"diskFree\":").append(diskFree)
                .append(",\"heapUsed\":").append(rt.totalMemory() - rt.freeMemory()).append(",\"heapMax\":").append(rt.maxMemory())
                .append(",\"counts\":{\"accounts\":").append(ls.accounts).append(",\"accountsMaster\":").append(ls.accountsMaster).append(",\"accountsRoom\":").append(ls.accountsRoom)
                .append(",\"onlinePlayers\":").append(ls.onlinePlayers).append(",\"socialOnline\":").append(ls.socialOnline)
                .append(",\"rooms\":").append(rooms.size()).append(",\"roomsRunning\":").append(running).append(",\"roomPlayers\":").append(ls.roomPlayers)
                .append(",\"chat\":").append(countChildren(chat)).append(",\"models\":").append(countChildren(modelsMeta))
                .append(",\"resources\":").append(countChildren(resourcesMeta)).append(",\"worlds\":").append(countChildren(worldsMeta)).append('}')
                .append(",\"onlineList\":[");
        for (int oi = 0; oi < ls.onlineList.size(); oi++) {
            String[] on = ls.onlineList.get(oi);
            if (oi > 0) sb.append(',');
            sb.append("{\"name\":").append(q(on[0])).append(",\"room\":").append(q(on[1])).append('}');
        }
        sb.append(']')
                .append(",\"statsAt\":").append(System.currentTimeMillis())
                .append(",\"httpPort\":").append(httpPort).append(",\"publicHost\":").append(q(publicHost))
                .append(",\"lanAddresses\":[");
        List<String> ips = localIps();
        for (int i = 0; i < ips.size(); i++) { if (i > 0) sb.append(','); sb.append(q(ips.get(i))); }
        sb.append("],\"feed\":").append(feed.toJson(JsonWriter.OutputType.json)).append('}');
        json(ex, 200, sb.toString());
    }

    List<String> localIps() {
        List<String> ips = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            while (en != null && en.hasMoreElements()) {
                NetworkInterface ni = en.nextElement();
                if (ni.isLoopback() || !ni.isUp()) continue;
                Enumeration<InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    InetAddress ia = as.nextElement();
                    if (!ia.isLoopbackAddress() && !ia.isLinkLocalAddress() && ia.getAddress().length == 4) ips.add(ia.getHostAddress());
                }
            }
        } catch (Exception ignored) {}
        return ips;
    }

    // ================================================================== static web
    void serveStatic(HttpExchange ex, String method, String path) throws IOException {
        if (!"GET".equals(method) && !"HEAD".equals(method)) { send(ex, 405, "text/plain", "method not allowed".getBytes(StandardCharsets.UTF_8)); return; }
        if (path.equals("/health") || path.equals("/status")) { apiStatus(ex); return; }
        if (path.equals("/motd")) { send(ex, 200, "text/plain; charset=utf-8", (motd == null ? "" : motd).getBytes(StandardCharsets.UTF_8)); return; }
        String rel = path;
        if (rel.equals("/") || rel.equals("/admin") || rel.equals("/admin/") || rel.equals("/index.html")) rel = "/index.html";
        else if (rel.startsWith("/assets/")) rel = rel.substring(7);
        if (rel.contains("..") || rel.contains("\\")) { send(ex, 400, "text/plain", "bad path".getBytes(StandardCharsets.UTF_8)); return; }
        File f = new File(webDir, rel.substring(1));
        if (!f.isFile()) { json(ex, 404, "{\"ok\":false,\"error\":\"not found\"}"); return; }
        byte[] data = Files.readAllBytes(f.toPath());
        String type = mime(f.getName());
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", type);
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Cache-Control", "no-cache");
        if ("HEAD".equals(method)) { ex.sendResponseHeaders(200, -1); ex.close(); return; }
        ex.sendResponseHeaders(200, data.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(data); }
    }

    static String mime(String n) {
        String l = n.toLowerCase(Locale.ROOT);
        if (l.endsWith(".html")) return "text/html; charset=utf-8";
        if (l.endsWith(".css")) return "text/css; charset=utf-8";
        if (l.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (l.endsWith(".json")) return "application/json; charset=utf-8";
        if (l.endsWith(".svg")) return "image/svg+xml";
        if (l.endsWith(".png")) return "image/png";
        if (l.endsWith(".jpg") || l.endsWith(".jpeg")) return "image/jpeg";
        if (l.endsWith(".ico")) return "image/x-icon";
        if (l.endsWith(".txt") || l.endsWith(".md")) return "text/plain; charset=utf-8";
        return "application/octet-stream";
    }

    // ================================================================== low-level HTTP helpers
    static void send(HttpExchange ex, int code, String type, byte[] body) throws IOException {
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", type);
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Admin-Token, X-Auth-Token");
        h.set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) { ex.sendResponseHeaders(204, -1); ex.close(); return; }
        if (body == null || body.length == 0) { ex.sendResponseHeaders(code, -1); ex.close(); return; }
        ex.sendResponseHeaders(code, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }

    static void json(HttpExchange ex, int code, String s) throws IOException {
        ex.getResponseHeaders().set("Cache-Control", "no-store, no-cache, must-revalidate");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        send(ex, code, "application/json; charset=utf-8", s.getBytes(StandardCharsets.UTF_8));
    }

    byte[] readBody(HttpExchange ex, int max) throws IOException { return readAll(ex.getRequestBody(), max); }

    static byte[] readAll(InputStream in, int max) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n, total = 0;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > max) return null;
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    JsonValue parseBody(HttpExchange ex, int max) {
        try {
            byte[] b = readBody(ex, max);
            if (b == null || b.length == 0) return null;
            return JSON.parse(new String(b, StandardCharsets.UTF_8));
        } catch (Exception e) { return null; }
    }

    static String sha256(byte[] data) {
        try { return hex(MessageDigest.getInstance("SHA-256").digest(data)); } catch (Exception e) { return ""; }
    }

    static String esc(String s) { return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\""); }

    /** JSON string literal (quotes + full escaping). */
    static String q(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder(s.length() + 16).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }
}