package inkrealm.android;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.view.WindowManager;
import android.widget.Toast;
import com.badlogic.gdx.files.FileHandle;
import inkrealm.core.Platform;
import inkrealm.core.VoiceService;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Properties;

/**
 * Android implementation of the shared Platform interface.
 * All writable data (saves, accounts, settings, logs, mods) lives in the app's private files directory; bundled
 * mods/content are seeded there once on first launch from APK assets/bundled.
 */
public class AndroidPlatform implements Platform {
    private final Activity activity;
    private final Context appContext;
    private final File home;
    private String appVersion = "1.9.1";
    private int appBuild = 0;
    private static final int REQ_PICK_PACK = 9241;
    private volatile FileHandle pickedPackFile;
    private volatile boolean packPickerCancelled;

    public AndroidPlatform(Activity activity) {
        this.activity = activity;
        this.appContext = activity.getApplicationContext();
        this.home = appContext.getFilesDir();
        for (String d : new String[]{"mods", "config", "saves", "content", "logs", "server-data"}) {
            File dir = new File(home, d);
            if (!dir.exists()) dir.mkdirs();
        }
        loadVersion();
        extractHotAudio();
        seedBundled();
    }

    /**
     * 1.10.12：热更包（files/hot/inkrealm-hot.jar）内可携带 hotassets/audio/*.ogg。
     * 解包到 files/hot/assets/audio/，配合 InkFiles.asset 的 hot/assets 优先查找，
     * 让旧 APK 通过应用内热更新也能获得新版背景音乐与音效（无需重装 APK）。
     */
    private void extractHotAudio() {
        File hotJar = new File(home, "hot/inkrealm-hot.jar");
        if (!hotJar.isFile() || hotJar.length() < 1024) return;
        File outDir = new File(home, "hot/assets");
        java.util.zip.ZipFile zf = null;
        try {
            zf = new java.util.zip.ZipFile(hotJar);
            java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
            byte[] buf = new byte[16384];
            while (en.hasMoreElements()) {
                java.util.zip.ZipEntry e = en.nextElement();
                if (e == null || e.isDirectory()) continue;
                String name = e.getName();
                if (!name.startsWith("hotassets/") || !name.endsWith(".ogg")) continue;
                String rel = name.substring("hotassets/".length());
                if (rel.length() == 0 || rel.contains("..") || rel.startsWith("/")) continue;
                File out = new File(outDir, rel);
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                InputStream in = null;
                OutputStream os = null;
                try {
                    in = zf.getInputStream(e);
                    os = new FileOutputStream(out);
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    os.flush();
                } catch (Throwable ignored) {
                } finally {
                    try { if (in != null) in.close(); } catch (Throwable ignored) {}
                    try { if (os != null) os.close(); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (zf != null) zf.close(); } catch (Throwable ignored) {}
        }
    }

    private void loadVersion() {
        try {
            Properties p = new Properties();
            InputStream in = appContext.getAssets().open("version.properties");
            p.load(in);
            in.close();
            String v = p.getProperty("version", "").trim();
            if (!v.isEmpty()) appVersion = v;
            String b = p.getProperty("build", "").trim();
            if (!b.isEmpty()) { try { appBuild = Integer.parseInt(b); } catch (Throwable ignored) {} }
        } catch (Throwable ignored) {}
        // 1.10.11 安卓热更新：若应用内已下载更新的核心热更包，版本以热更包为准（高于内置 APK 时）。
        try {
            File hp = new File(home, "hot/hot.properties");
            if (hp.isFile() && hp.length() > 0) {
                Properties h = new Properties();
                InputStream in = new java.io.FileInputStream(hp);
                try { h.load(in); } catch (Throwable ignored) {} finally { try { in.close(); } catch (Throwable ignored) {} }
                String hv = h.getProperty("version", "").trim();
                int hb = 0;
                try { hb = Integer.parseInt(h.getProperty("build", "0").trim()); } catch (Throwable ignored) {}
                if (!hv.isEmpty() && hb > appBuild) { appVersion = hv; appBuild = hb; }
            }
        } catch (Throwable ignored) {}
        try { android.util.Log.i("InkRealmHot", "AndroidPlatform version=" + appVersion + " build=" + appBuild); } catch (Throwable ignored) {}
    }

    private void seedBundled() {
        copyAssetDir("bundled/mods", new File(home, "mods"));
        copyAssetDir("bundled/content", new File(home, "content"));
    }

    private void copyAssetDir(String assetDir, File destDir) {
        AssetManager am = appContext.getAssets();
        try {
            String[] names = am.list(assetDir);
            if (names == null) return;
            if (!destDir.exists()) destDir.mkdirs();
            for (String name : names) {
                String localName = name;
                if ("mods".equals(destDir.getName())) {
                    if ("songfeng.jar".equals(name)) localName = "松风雅集.jar";
                    else if ("zhuyue.jar".equals(name)) localName = "竹月园林.jar";
                }
                File out = new File(destDir, localName);
                if (out.exists() && out.length() > 0) continue; // never overwrite player data / mod state
                InputStream in = null;
                OutputStream os = null;
                try {
                    in = am.open(assetDir + "/" + name);
                    os = new FileOutputStream(out);
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                } catch (IOException ignored) {
                } finally {
                    try { if (in != null) in.close(); } catch (Exception ignored) {}
                    try { if (os != null) os.close(); } catch (Exception ignored) {}
                }
            }
        } catch (IOException ignored) {}
    }

    public void immersive() {
        try {
            activity.getWindow().getDecorView().setSystemUiVisibility(
                    android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                            | android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        } catch (Throwable ignored) {}
    }

    @Override public boolean isMobile() { return true; }

    @Override public FileHandle dataFile(String relativePath) { return new FileHandle(new File(home, relativePath)); }

    @Override public VoiceService createVoiceService() { return new AndroidVoiceService(activity, appContext); }

    @Override public FileHandle pickModFile() { return null; }

    @Override public FileHandle pickPackFile() {
        pickedPackFile = null; packPickerCancelled = false;
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/json", "text/plain", "*/*"});
            activity.startActivityForResult(i, REQ_PICK_PACK);
            toast("请选择资源包/光影包压缩包 (.zip) 或 pack.json");
        } catch (Throwable t) {
            toast("无法打开文件选择器：" + t.getClass().getSimpleName());
        }
        return null;
    }

    /** MainActivity.onActivityResult 通过反射调用：把用户选中的文件复制到应用私有 import_tmp 目录。 */
    public void onPackPickerResult(Intent data) {
        packPickerCancelled = true;
        try {
            if (data == null || data.getData() == null) return;
            android.net.Uri uri = data.getData();
            String ext = ".zip";
            try {
                String mime = appContext.getContentResolver().getType(uri);
                String last = uri.getLastPathSegment();
                if ((last != null && last.toLowerCase().endsWith(".json")) || (mime != null && mime.contains("json"))) ext = ".json";
            } catch (Throwable ignored) {}
            File dir = new File(home, "import_tmp");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, "pack_" + System.currentTimeMillis() + ext);
            InputStream in = null; FileOutputStream os = null;
            try {
                in = appContext.getContentResolver().openInputStream(uri);
                if (in == null) { toast("无法读取所选文件"); return; }
                os = new FileOutputStream(out);
                byte[] buf = new byte[16384];
                int n; while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                os.flush();
            } finally {
                try { if (in != null) in.close(); } catch (Throwable ignored) {}
                try { if (os != null) os.close(); } catch (Throwable ignored) {}
            }
            pickedPackFile = new FileHandle(out);
            packPickerCancelled = false;
        } catch (Throwable t) {
            toast("读取所选文件失败：" + t.getClass().getSimpleName());
        }
    }

    @Override public FileHandle takePickedPackFile() {
        FileHandle f = pickedPackFile;
        pickedPackFile = null;
        return f;
    }

    @Override public boolean isPackPickerFinished() { return pickedPackFile != null || packPickerCancelled; }

    @Override public void openFolder(FileHandle dir) {
        // Sandboxed app-private storage is not browsable by a system file manager; show its path instead.
        toast("目录：" + dir.path());
    }

    @Override public boolean startLocalServer(int port) { return false; }

    @Override public boolean isLocalServerRunning(int port) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress("127.0.0.1", port), 220);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            try { s.close(); } catch (Throwable ignored) {}
        }
    }

    @Override public void shareText(final String text) {
        try {
            ClipboardManager cm = (ClipboardManager) appContext.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("云昭·曦月", text));
        } catch (Throwable ignored) {}
        toast("已复制：" + text);
    }

    private void toast(final String msg) {
        activity.runOnUiThread(new Runnable() {
            @Override public void run() {
                try { Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
            }
        });
    }

    @Override public void setKeepScreenOn(final boolean on) {
        activity.runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    if (on) activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    else activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } catch (Throwable ignored) {}
            }
        });
    }

    @Override public void setFullscreen(boolean on) { if (on) immersive(); }

    @Override public void setDisplay(int mode, int w, int h) { immersive(); }

    @Override public String getAppVersion() { return appVersion; }

    @Override public int getAppBuild() { return appBuild; }

    @Override public void openBrowser(final String url) {
        try {
            if (url == null || url.trim().isEmpty()) return;
            Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url.trim()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        } catch (Throwable t) { toast("无法打开浏览器：" + t.getMessage()); }
    }

    @Override public String getHomePath() { return home.getAbsolutePath(); }

    @Override public boolean supportsHotUpdate() { return true; }

    @Override public void restartApp() {
        try {
            activity.runOnUiThread(new Runnable() {
                @Override public void run() {
                    try { activity.recreate(); }
                    catch (Throwable t) { toast("请手动关闭并重新打开云昭·曦月以应用热更新"); }
                }
            });
        } catch (Throwable ignored) {}
    }
}