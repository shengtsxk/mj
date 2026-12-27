package inkrealm.net;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 1.8.0 远程联机大厅：读取「云昭·曦月 · 山河中枢」主服务器（InkMaster，默认 HTTP 8790）的 /api/rooms 世界房间列表，
 * 让手机 / 电脑端无需手记每个世界的端口，刷新即可选一个世界直接加入。
 * 纯 HttpURLConnection 实现（阻塞调用，请放在后台线程），桌面与 Android 通用。
 * 1.9.0：支持自动探测 Tailscale(100.64.0.0/10) 组网地址，并给出多个候选大厅地址自动尝试。
 */
public final class MasterLobby {
    public static final int DEFAULT_HTTP_PORT = 8790;
    public static final String DEFAULT_ADDRESS = "192.168.10.8:8790";

    private MasterLobby() {}

    public static class Room {
        public String id = "", name = "", worldType = "", worldName = "", mode = "", status = "", address = "", motd = "";
        public int port, httpPort, online, maxPlayers = 32, joins;
        public boolean running() { return "running".equalsIgnoreCase(status); }
        public String modeLabel() {
            if ("survival".equalsIgnoreCase(mode)) return "生存";
            if ("creative".equalsIgnoreCase(mode)) return "创造";
            return mode == null ? "" : mode;
        }
        public String statusLabel() {
            if ("running".equalsIgnoreCase(status)) return "运行中";
            if ("stopped".equalsIgnoreCase(status)) return "已停止";
            if ("starting".equalsIgnoreCase(status)) return "启动中";
            if ("stopping".equalsIgnoreCase(status)) return "停止中";
            if ("error".equalsIgnoreCase(status)) return "异常";
            return status == null ? "" : status;
        }
    }

    public static class Result {
        public boolean ok = false;
        public String error = "";
        public String serverName = "";
        public String base = "";
        public final List<Room> rooms = new ArrayList<Room>();
    }

    /**
     * 把玩家输入的大厅地址统一成 "http://host:port"：
     * "192.168.10.8:8790" / "192.168.10.8" / "http://host:8790" / "host:8790/api/rooms" / "https://域名" 均可。
     */
    public static String normalizeBase(String raw) {
        String a = raw == null ? "" : raw.trim();
        if (a.isEmpty()) return "";
        if (!a.regionMatches(true, 0, "http://", 0, 7) && !a.regionMatches(true, 0, "https://", 0, 8)) a = "http://" + a;
        int cut = a.indexOf("/api/");
        if (cut > 0) a = a.substring(0, cut);
        while (a.endsWith("/")) a = a.substring(0, a.length() - 1);
        boolean https = a.regionMatches(true, 0, "https://", 0, 8);
        String scheme = https ? a.substring(0, 8) : a.substring(0, 7);
        String rest = a.substring(scheme.length());
        int slash = rest.indexOf('/');
        if (slash >= 0) rest = rest.substring(0, slash);
        if (rest.isEmpty()) return "";
        boolean hasPort;
        if (rest.startsWith("[")) hasPort = rest.indexOf("]:") > 0;
        else hasPort = rest.lastIndexOf(':') > 0;
        if (!hasPort) rest = rest + ":" + DEFAULT_HTTP_PORT;
        return scheme + rest;
    }

    /** 同步请求主服务器 /api/rooms；失败时 Result.error 为可直接展示给玩家的中文提示。 */
    public static Result fetch(String lobbyAddr) {
        final Result r = new Result();
        final String base = normalizeBase(lobbyAddr);
        r.base = base;
        if (base.isEmpty()) { r.error = "请先填写主服务器地址，例如 " + DEFAULT_ADDRESS; return r; }
        HttpURLConnection conn = null;
        try {
            URL url = new URL(base + "/api/rooms");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(3500);
            conn.setReadTimeout(4500);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "InkRealm-Lobby/1.9");
            int code = conn.getResponseCode();
            InputStream in = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            String body = "";
            if (in != null) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n, total = 0;
                while ((n = in.read(buf)) > 0) { bos.write(buf, 0, n); total += n; if (total > 262144) break; }
                try { in.close(); } catch (Throwable ignored) {}
                body = new String(bos.toByteArray(), "UTF-8");
            }
            if (code != 200) { r.error = "大厅返回 HTTP " + code + "，请确认填的是云昭·曦月主服务器地址（默认端口 8790）"; return r; }
            JsonValue root = new JsonReader().parse(body);
            if (root == null) { r.error = "大厅返回了无法解析的内容：" + base; return r; }
            if (!root.getBoolean("ok", true)) { r.error = "大厅拒绝了请求：" + root.getString("error", "未知错误"); return r; }
            r.serverName = root.getString("name", "");
            JsonValue arr = root.get("rooms");
            if (arr != null && arr.isArray()) {
                for (JsonValue jv = arr.child; jv != null; jv = jv.next) {
                    Room rm = new Room();
                    rm.id = jv.getString("id", "");
                    rm.name = jv.getString("name", rm.id);
                    rm.worldType = jv.getString("worldType", "");
                    rm.worldName = jv.getString("worldName", rm.worldType);
                    rm.mode = jv.getString("mode", "");
                    rm.status = jv.getString("status", "");
                    rm.address = jv.getString("address", "");
                    rm.motd = jv.getString("motd", "");
                    rm.port = jv.getInt("port", 0);
                    rm.httpPort = jv.getInt("httpPort", 0);
                    rm.online = jv.getInt("online", 0);
                    rm.maxPlayers = jv.getInt("maxPlayers", 32);
                    rm.joins = jv.getInt("joins", 0);
                    if ((rm.address == null || rm.address.isEmpty()) && rm.port > 0) {
                        String h = jv.getString("host", "");
                        if (!h.isEmpty()) rm.address = h + ":" + rm.port;
                    }
                    r.rooms.add(rm);
                }
            }
            // 运行中的世界排在前面，其次按房间编号
            Collections.sort(r.rooms, new Comparator<Room>() {
                @Override public int compare(Room a, Room b) {
                    if (a.running() != b.running()) return a.running() ? -1 : 1;
                    return (a.id == null ? "" : a.id).compareTo(b.id == null ? "" : b.id);
                }
            });
            r.ok = true;
            return r;
        } catch (UnknownHostException e) {
            r.error = "找不到主机 " + base.replaceFirst("^https?://", "") + "，请检查大厅地址";
        } catch (SocketTimeoutException e) {
            r.error = "连接大厅超时 " + base + "（请检查网络，或主服务器是否已启动）";
        } catch (ConnectException e) {
            r.error = "无法连接大厅 " + base + "（请确认主服务器已启动、地址与端口正确）";
        } catch (Throwable t) {
            String msg = t.getMessage();
            r.error = "无法连接大厅 " + base + (msg == null || msg.isEmpty() ? "" : "（" + msg + "）");
        } finally {
            if (conn != null) { try { conn.disconnect(); } catch (Throwable ignored) {} }
        }
        return r;
    }

    /** 1.9.0：探测本机是否已接入 Tailscale 组网，返回 100.64.0.0/10 网段的 IPv4（未接入返回空串）。 */
    public static String detectTailnetIp() {
        try {
            java.util.Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis != null && nis.hasMoreElements()) {
                NetworkInterface ni = nis.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                java.util.Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (!(a instanceof Inet4Address) || a.isLoopbackAddress()) continue;
                    byte[] b = a.getAddress();
                    int b0 = b[0] & 0xff, b1 = b[1] & 0xff;
                    if (b0 == 100 && b1 >= 64 && b1 <= 127) return a.getHostAddress();
                    try {
                        // 部分 Android 设备会把组网地址挂在 tun0 网卡上，同样识别
                        if (b0 == 100 && b1 >= 64 && b1 <= 127 && ni.getName().startsWith("tun")) return a.getHostAddress();
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
        return "";
    }

    /** 1.9.0：组装大厅候选地址（去重）：手填地址 → 本机 Tailscale IP → 默认局域网地址 → 127.0.0.1。 */
    public static List<String> candidateAddresses(String typed, boolean includeLoopback) {
        List<String> out = new ArrayList<String>();
        String t = typed == null ? "" : typed.trim();
        if (!t.isEmpty()) out.add(t);
        String tn = detectTailnetIp();
        if (!tn.isEmpty()) out.add(tn + ":" + DEFAULT_HTTP_PORT);
        if (!out.contains(DEFAULT_ADDRESS)) out.add(DEFAULT_ADDRESS);
        if (includeLoopback) {
            String lo = "127.0.0.1:" + DEFAULT_HTTP_PORT;
            if (!out.contains(lo)) out.add(lo);
        }
        return out;
    }
}
