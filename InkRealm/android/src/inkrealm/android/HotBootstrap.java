package inkrealm.android;

import android.app.Activity;
import android.content.res.AssetManager;
import android.util.Log;
import dalvik.system.DexClassLoader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Properties;

/**
 * 1.10.11 安卓应用内热更新启动器：
 * 若私有目录 files/hot/inkrealm-hot.jar 是通过校验的新版核心包（hot.properties 的 build 高于内置 APK），
 * 用自定义 child-first DexClassLoader 加载热更包内的 inkrealm.* 类（核心 + AndroidPlatform + 语音服务），
 * 通过反射注入 PlatformHost 并构造 InkGame 交给 libGDX；加载失败自动丢弃热更包并回退内置 APK 版本。
 * 普通桌面 JVM 不使用本类。
 */
public final class HotBootstrap {
    private static final String TAG = "InkRealmHot";

    private HotBootstrap() {}

    /** 仅对 inkrealm.* 热更包类做 child-first，其余（libGDX / Android / AndroidX）全走父加载器保持类型一致。 */
    static final class HotClassLoader extends DexClassLoader {
        HotClassLoader(String dexPath, String optimizedDir, ClassLoader parent) {
            super(dexPath, optimizedDir, null, parent);
        }

        @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.startsWith("inkrealm.")
                    && !name.equals("inkrealm.android.MainActivity")
                    && !name.equals("inkrealm.android.HotBootstrap")) {
                Class<?> c = findLoadedClass(name);
                if (c == null) {
                    try {
                        c = findClass(name);
                    } catch (ClassNotFoundException e) {
                        c = super.loadClass(name, false);
                    }
                }
                if (resolve) resolveClass(c);
                return c;
            }
            return super.loadClass(name, resolve);
        }
    }

    /**
     * 尝试从已下载的热更包装载游戏与平台实现。
     * @return 成功时返回 { ApplicationListener 游戏实例, Platform 平台实例 }；无热更包时返回 null。
     */
    public static Object[] boot(Activity activity) throws Throwable {
        File home = activity.getFilesDir();
        File hotDir = new File(home, "hot");
        File jar = new File(hotDir, "inkrealm-hot.jar");
        File propsFile = new File(hotDir, "hot.properties");
        if (!jar.isFile() || jar.length() < 1024 || !propsFile.isFile()) return null;

        Properties hp = new Properties();
        InputStream pin = new FileInputStream(propsFile);
        try { hp.load(pin); } finally { try { pin.close(); } catch (Throwable ignored) {} }
        String hv = hp.getProperty("version", "").trim();
        int hb = 0;
        try { hb = Integer.parseInt(hp.getProperty("build", "0").trim()); } catch (Throwable ignored) {}
        String sha = hp.getProperty("sha256", "").trim().toLowerCase();

        int baseBuild = readBaseBuild(activity);
        if (hb <= baseBuild) {
            Log.i(TAG, "HOT_DISCARD stale hot build=" + hb + " base=" + baseBuild);
            discardHot(activity);
            return null;
        }
        if (!sha.isEmpty()) {
            String actual = sha256(jar);
            if (!sha.equals(actual)) {
                Log.w(TAG, "HOT_DISCARD sha mismatch expected=" + sha + " actual=" + actual);
                discardHot(activity);
                return null;
            }
        }
        try { jar.setReadOnly(); } catch (Throwable ignored) {}

        File codeCache = activity.getCodeCacheDir();
        File optDir = new File(codeCache, "hot-" + (sha.length() >= 8 ? sha.substring(0, 8) : "pkg"));
        if (!optDir.exists() && !optDir.mkdirs()) {
            optDir = new File(hotDir, "opt-" + System.currentTimeMillis());
            optDir.mkdirs();
        }

        ClassLoader parent = HotBootstrap.class.getClassLoader();
        HotClassLoader cl = new HotClassLoader(jar.getAbsolutePath(), optDir.getAbsolutePath(), parent);
        Class<?> platformIface = Class.forName("inkrealm.core.Platform", true, cl);
        Class<?> hostCls = Class.forName("inkrealm.core.PlatformHost", true, cl);
        Class<?> platformCls = Class.forName("inkrealm.android.AndroidPlatform", true, cl);
        Object platform = platformCls.getConstructor(Activity.class).newInstance(activity);
        hostCls.getMethod("set", platformIface).invoke(null, platform);

        Class<?> gameCls = Class.forName("inkrealm.core.InkGame", true, cl);
        Object game = gameCls.getConstructor().newInstance();
        Log.i(TAG, "HOT_BOOT_OK version=" + hv + " build=" + hb + " jar=" + jar.length() + " sha=" + (sha.length() >= 12 ? sha.substring(0, 12) : sha));
        return new Object[]{game, platform};
    }

    /** 启动失败或热更包过期时清理，回退到内置 APK 的核心代码。 */
    public static void discardHot(Activity activity) {
        try {
            File hotDir = new File(activity.getFilesDir(), "hot");
            delete(new File(hotDir, "hot.properties"));
            delete(new File(hotDir, "hot.properties.part"));
            delete(new File(hotDir, "inkrealm-hot.jar"));
            delete(new File(hotDir, "inkrealm-hot.jar.part"));
        } catch (Throwable ignored) {}
    }

    public static void invokeImmersive(Object platform) {
        if (platform == null) return;
        try {
            platform.getClass().getMethod("immersive").invoke(platform);
        } catch (Throwable ignored) {}
    }

    private static int readBaseBuild(Activity activity) {
        int b = 0;
        try {
            AssetManager am = activity.getAssets();
            InputStream in = am.open("version.properties");
            Properties p = new Properties();
            try { p.load(in); } finally { try { in.close(); } catch (Throwable ignored) {} }
            b = Integer.parseInt(p.getProperty("build", "0").trim());
        } catch (Throwable ignored) {}
        return b;
    }

    private static void delete(File f) {
        try { if (f != null && f.exists()) f.delete(); } catch (Throwable ignored) {}
    }

    private static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        InputStream in = new FileInputStream(f);
        try {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        } finally { try { in.close(); } catch (Throwable ignored) {} }
        byte[] d = md.digest();
        StringBuilder sb = new StringBuilder(d.length * 2);
        for (byte x : d) sb.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
        return sb.toString();
    }
}
