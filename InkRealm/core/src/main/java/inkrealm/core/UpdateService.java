package inkrealm.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * 每次启动自动检查更新：后台读取 GitHub 上的 update/update.json，比较版本号与构建号。
 * 桌面启动器会进一步自动热更新；手机端与直接启动的桌面版在主菜单弹出更新提示并打开下载页。
 */
public final class UpdateService {
    public static final String MANIFEST_URL = "https://raw.githubusercontent.com/shengtsxk/mj/main/update/update.json";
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
                    String rt = root.getString("title", "墨境新版本");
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

    public static void openDownload() {
        try { PlatformHost.get().openBrowser(downloadUrl()); } catch (Throwable ignored) {}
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
