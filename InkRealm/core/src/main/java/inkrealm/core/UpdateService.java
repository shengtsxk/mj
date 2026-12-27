package inkrealm.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 每次启动自动检查更新：后台读取 GitHub 上的 update/update.json，比较版本号与构建号。
 * 桌面启动器会进一步自动热更新；1.10.11 起安卓端下载并加载应用内核心热更包（files/hot/inkrealm-hot.jar），
 * 完成后自动重启游戏生效，不再跳转浏览器；仅当清单缺少安卓热更包时才回退打开 APK 下载页。
 */
public final class UpdateService {
    public static final String MANIFEST_URL = "https://raw.githubusercontent.com/shengtsxk/mj/main/update/update.json";
    /** update.json 所在目录，用于解析清单里的相对热更包路径。 */
    public static final String UPDATE_BASE = "https://raw.githubusercontent.com/shengtsxk/mj/main/update/";
    public static final String RELEASE_URL = "https://github.com/shengtsxk/mj/releases/latest";
    public static final String APK_URL = "https://github.com/shengtsxk/mj/releases/latest/download/InkRealm.apk";
    public static final String DESKTOP_URL = "https://github.com/shengtsxk/mj/releases/latest/download/InkRealm-Desktop.zip";
    /** 1.9.4 国内镜像：安卓更新清单与 APK 下载优先走这两家，全部失败才回退 GitHub 直连。 */
    public static final String[] MIRROR_PREFIXES = {"https://gh-proxy.com/", "https://ghproxy.net/", ""};

    public static String mirrorUrl(String url, int mirrorIndex) {
        if (url == null || url.isEmpty()) return url;
        if (mirrorIndex < 0 || mirrorIndex >= MIRROR_PREFIXES.length) mirrorIndex = MIRROR_PREFIXES.length - 1;
        String prefix = MIRROR_PREFIXES[mirrorIndex];
        if (prefix.isEmpty() || url.startsWith(prefix) || !(url.startsWith("https://github.com/") || url.startsWith("https://raw.githubusercontent.com/"))) return url;
        return prefix + url;
    }

    public static String domesticMirror(String url) { return mirrorUrl(url, 0); }

    public static volatile boolean checking = false;
    public static volatile boolean checked = false;
    public static volatile boolean available = false;
    public static volatile boolean failed = false;
    public static volatile boolean autoPrompted = false;
    public static volatile int revision = 0;
    public static volatile String title = "", latestVersion = "", latestNotes = "", error = "";
    public static volatile String apkUrl = APK_URL, desktopUrl = DESKTOP_URL;
    public static volatile int latestBuild = 0;

    /** 1.10.11 安卓应用内热更新清单字段与下载状态。 */
    public static volatile String androidHotUrl = "", androidHotSha256 = "", androidHotVersion = "";
    public static volatile int androidHotBuild = 0;
    public static volatile long androidHotSize = 0;
    public static volatile boolean hotDownloading = false, hotReady = false, hotFailed = false;
    public static volatile int hotProgress = 0;
    public static volatile String hotStatus = "";

    static {
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win") && System.getProperty("javax.net.ssl.trustStoreType") == null) {
                System.setProperty("javax.net.ssl.trustStoreType", "WINDOWS-ROOT");
            }
        } catch (Throwable ignored) {}
    }

    private UpdateService() {}

    /** 每次启动调用一次；后台线程检查，不阻塞游戏启动。 */
    public static void checkOnLaunch() {
        if (checking) return;
        checkAsync(null);
    }

    public static void checkAsync(final Runnable onDone) {
        if (checking) return;
        checking = true;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String json = fetchTextMirrored(MANIFEST_URL);
                    JsonValue root = new JsonReader().parse(json);
                    if (root == null) throw new IllegalStateException("更新清单为空");
                    String rv = root.getString("version", "").trim();
                    String rt = root.getString("title", "云昭·曦月新版本");
                    int rb = root.getInt("build", 0);
                    StringBuilder notes = new StringBuilder();
                    JsonValue ns = root.get("notes");
                    if (ns != null && ns.isArray()) {
                        for (JsonValue n = ns.child; n != null; n = n.next) {
                            if (notes.length() > 0) notes.append('\n');
                            notes.append("• ").append(n.asString());
                        }
                    } else if (ns != null && ns.isString()) notes.append(ns.asString());
                    Platform p = PlatformHost.get();
                    String lv = p.getAppVersion();
                    int lb = p.getAppBuild();
                    int cmp = compareVersion(rv, lv);
                    title = rt; latestVersion = rv; latestBuild = rb; latestNotes = notes.toString();
                    apkUrl = domesticMirror(root.getString("apkUrl", APK_URL));
                    desktopUrl = root.getString("downloadUrl", DESKTOP_URL);
                    String ah = root.getString("androidHotUrl", "").trim();
                    if (!ah.isEmpty() && !ah.startsWith("http://") && !ah.startsWith("https://")) {
                        while (ah.startsWith("/")) ah = ah.substring(1);
                        ah = UPDATE_BASE + ah;
                    }
                    androidHotUrl = ah;
                    androidHotSha256 = root.getString("androidHotSha256", "").trim().toLowerCase();
                    androidHotSize = root.getLong("androidHotSize", 0L);
                    androidHotVersion = root.getString("androidHotVersion", rv).trim();
                    androidHotBuild = root.getInt("androidHotBuild", rb);
                    available = (cmp > 0) || (cmp == 0 && rb > lb);
                    failed = false; error = "";
                } catch (Throwable e) {
                    failed = true; error = e.getMessage() == null ? e.toString() : e.getMessage();
                    available = false;
                } finally {
                    checking = false; checked = true; revision++;
                    if (onDone != null) {
                        if (Gdx.app != null) Gdx.app.postRunnable(onDone);
                        else onDone.run();
                    }
                }
            }
        }, "InkUpdateCheck");
        t.setDaemon(true);
        t.start();
    }

    public static String downloadUrl() {
        Platform p = PlatformHost.get();
        if (p != null && p.isMobile()) return (apkUrl == null || apkUrl.isEmpty()) ? APK_URL : apkUrl;
        return (desktopUrl == null || desktopUrl.isEmpty()) ? DESKTOP_URL : desktopUrl;
    }

    /** 安卓端当前更新是否可走应用内热更新（清单含有效热更包，且平台支持）。 */
    public static boolean hasAndroidHotUpdate() {
        try {
            Platform p = PlatformHost.get();
            return p != null && p.isMobile() && p.supportsHotUpdate()
                    && androidHotUrl != null && !androidHotUrl.isEmpty()
                    && androidHotSha256 != null && !androidHotSha256.isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    /** 点击更新：安卓优先应用内热更新；不支持或清单缺失时才打开下载页。 */
    public static void openDownload() {
        try {
            Platform p = PlatformHost.get();
            if (p != null && p.isMobile() && hasAndroidHotUpdate()) {
                startHotUpdate(null);
                return;
            }
            p.openBrowser(downloadUrl());
        } catch (Throwable ignored) {}
    }

    /**
     * 应用内下载安卓核心热更包（核心/SDK/Android 胶水类 dex）：国内镜像依次回退，边下边算 SHA-256，
     * 完整校验通过后原子替换 files/hot/inkrealm-hot.jar 并写入 hot.properties（版本/构建号/哈希），
     * 重启界面后由 HotBootstrap 以独立 ClassLoader 加载新核心，全程不跳浏览器、不重装 APK。
     * 完成后在 GL 线程回调 onDone（成功 hotReady=true，失败 hotFailed=true 且 hotStatus 为原因）。
     */
    public static void startHotUpdate(final Runnable onDone) {
        if (hotDownloading) return;
        if (!hasAndroidHotUpdate()) {
            hotFailed = true; hotReady = false; hotStatus = "当前更新源未提供安卓热更包";
            if (onDone != null) {
                if (Gdx.app != null) Gdx.app.postRunnable(onDone); else onDone.run();
            }
            return;
        }
        hotDownloading = true; hotReady = false; hotFailed = false; hotProgress = 0; hotStatus = "准备下载热更新包…";
        final String rawUrl = androidHotUrl;
        final String expectSha = androidHotSha256;
        final long expectSize = androidHotSize;
        final String targetVersion = androidHotVersion;
        final int targetBuild = androidHotBuild;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                Throwable last = null;
                File tmp = null;
                try {
                    Platform p = PlatformHost.get();
                    File hotDir = new File(p.dataFile("hot/inkrealm-hot.jar").file().getParent());
                    if (!hotDir.exists() && !hotDir.mkdirs()) throw new IllegalStateException("无法创建热更新目录");
                    tmp = new File(hotDir, "inkrealm-hot.jar.part");
                    String okMirror = null;
                    for (int i = 0; i < MIRROR_PREFIXES.length; i++) {
                        String url = mirrorUrl(rawUrl, i);
                        try {
                            downloadToFile(url, tmp, expectSha, expectSize);
                            okMirror = url;
                            break;
                        } catch (Throwable e) {
                            last = e;
                            try { if (tmp.exists()) tmp.delete(); } catch (Throwable ignored) {}
                        }
                    }
                    if (okMirror == null) throw (last != null ? last : new IllegalStateException("所有更新源均不可用"));
                    if (tmp.length() < 1024) throw new IllegalStateException("热更包内容异常");
                    // 原子替换热更包：先删旧包再改名，最后写 hot.properties（HotBootstrap 只认 properties 指向的新包）。
                    File jar = new File(hotDir, "inkrealm-hot.jar");
                    if (jar.exists() && !jar.delete() && jar.exists()) throw new IllegalStateException("无法替换旧热更包");
                    if (!tmp.renameTo(jar)) throw new IllegalStateException("无法写入热更包");
                    try { jar.setReadOnly(); } catch (Throwable ignored) {}
                    File props = new File(hotDir, "hot.properties");
                    File propsTmp = new File(hotDir, "hot.properties.part");
                    FileOutputStream fos = new FileOutputStream(propsTmp);
                    try {
                        String txt = "version=" + targetVersion + "\n"
                                + "build=" + targetBuild + "\n"
                                + "sha256=" + expectSha + "\n"
                                + "size=" + jar.length() + "\n"
                                + "url=" + okMirror.replace("\n", "").replace("\r", "") + "\n";
                        fos.write(txt.getBytes(StandardCharsets.UTF_8));
                        fos.flush();
                    } finally { try { fos.close(); } catch (Throwable ignored) {} }
                    if (props.exists() && !props.delete() && props.exists()) throw new IllegalStateException("无法更新热更新配置");
                    if (!propsTmp.renameTo(props)) throw new IllegalStateException("无法写入热更新配置");
                    hotProgress = 100;
                    hotReady = true; hotFailed = false; hotStatus = "热更新包校验完成";
                    hotDownloading = false;
                    available = false;
                    revision++;
                } catch (Throwable e) {
                    hotReady = false; hotFailed = true;
                    String m = e.getMessage();
                    hotStatus = (m == null || m.isEmpty()) ? e.getClass().getSimpleName() : m;
                    hotDownloading = false;
                    try { if (tmp != null && tmp.exists()) tmp.delete(); } catch (Throwable ignored) {}
                } finally {
                    if (onDone != null) {
                        if (Gdx.app != null) Gdx.app.postRunnable(onDone);
                        else onDone.run();
                    }
                }
            }
        }, "InkHotUpdate");
        t.setDaemon(true);
        t.start();
    }

    /** 下载单个镜像到临时文件，同时校验大小与 SHA-256；失败抛异常供上层尝试下一个镜像。 */
    private static void downloadToFile(String url, File out, String expectSha, long expectSize) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "InkRealm/1.10.11 (+android-hot-update)");
        c.setRequestProperty("Accept", "application/octet-stream,*/*");
        try {
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
            long total = c.getContentLength();
            if (total <= 0) total = expectSize;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            InputStream in = c.getInputStream();
            OutputStream os = new FileOutputStream(out);
            long got = 0;
            try {
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (got + n > 80L * 1024L * 1024L) throw new IllegalStateException("热更包过大");
                    os.write(buf, 0, n);
                    md.update(buf, 0, n);
                    got += n;
                    if (total > 0) {
                        int pct = (int) Math.min(99L, got * 100L / total);
                        if (pct > hotProgress) hotProgress = pct;
                    }
                }
                os.flush();
            } finally {
                try { os.close(); } catch (Throwable ignored) {}
                try { in.close(); } catch (Throwable ignored) {}
            }
            if (expectSize > 0 && got != expectSize) throw new IllegalStateException("热更包大小不符 " + got + "/" + expectSize);
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte x : d) sb.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
            String actual = sb.toString();
            if (!expectSha.equalsIgnoreCase(actual)) throw new IllegalStateException("热更包校验失败");
        } finally {
            try { c.disconnect(); } catch (Throwable ignored) {}
        }
    }

    public static int compareVersion(String a, String b) {
        try {
            String[] x = (a == null ? "" : a.trim()).replaceAll("[^0-9.]", "").split("\\.");
            String[] y = (b == null ? "" : b.trim()).replaceAll("[^0-9.]", "").split("\\.");
            int n = Math.max(x.length, y.length);
            for (int i = 0; i < n; i++) {
                int xi = i < x.length && !x[i].isEmpty() ? Integer.parseInt(x[i]) : 0;
                int yi = i < y.length && !y[i].isEmpty() ? Integer.parseInt(y[i]) : 0;
                if (xi != yi) return xi > yi ? 1 : -1;
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    /** Tries gh-proxy → ghproxy.net → GitHub raw; returns the first successful response. */
    private static String fetchTextMirrored(String rawUrl) throws Exception {
        Exception last = null;
        for (int i = 0; i < MIRROR_PREFIXES.length; i++) {
            try { return fetchText(mirrorUrl(rawUrl, i)); }
            catch (Exception e) { last = e; }
        }
        throw last != null ? last : new IllegalStateException("更新服务不可用");
    }

    private static String fetchText(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "InkRealm/1.9.4 (+auto-update-check)");
        c.setRequestProperty("Accept", "application/json,text/plain,*/*");
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
        InputStream in = c.getInputStream();
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally { try { in.close(); } catch (Throwable ignored) {} }
    }
}
