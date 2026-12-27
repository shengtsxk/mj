package inkrealm.android;

import android.os.Bundle;
import android.util.Log;
import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;

/** Android launcher activity for 云昭·曦月 · InkRealm. */
public class MainActivity extends AndroidApplication {
    /** 可能是内置 AndroidPlatform（Object 类型），也可能是热更包内通过独立 ClassLoader 加载的平台实例。 */
    private Object platform;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ApplicationListener listener = null;
        // 1.10.11 应用内热更新：优先加载 files/hot/inkrealm-hot.jar；任何失败都自动回退内置 APK 的稳定版本。
        try {
            Object[] booted = HotBootstrap.boot(this);
            if (booted != null) {
                listener = (ApplicationListener) booted[0];
                platform = booted[1];
            }
        } catch (Throwable t) {
            Log.w("InkRealmHot", "HOT_BOOT_FAIL fallback to bundled APK", t);
            HotBootstrap.discardHot(this);
            listener = null;
            platform = null;
        }
        if (listener == null) {
            AndroidPlatform ap = new AndroidPlatform(this);
            PlatformHost.set(ap);
            platform = ap;
            listener = new InkGame();
        }
        // 麦克风权限不在启动时弹窗（只在游戏内按住语音时才申请），避免首次启动被权限弹窗打断。
        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        config.useAccelerometer = false;
        config.useGyroscope = false;
        config.useCompass = false;
        config.useImmersiveMode = true;
        config.useWakelock = false;
        config.numSamples = 0;
        config.depth = 16; // 1.9.2 Android perf: 16-bit depth backbuffer is enough for UI/post quad and saves mobile bandwidth
        config.stencil = 0;
        config.r = 8; config.g = 8; config.b = 8; config.a = 8;
        config.useGL30 = false; // all shaders are GLSL ES 1.0 compatible -> widest device support
        initialize(listener, config);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 9241 && platform != null) {
            try { platform.getClass().getMethod("onPackPickerResult", android.content.Intent.class).invoke(platform, data); }
            catch (Throwable t) { Log.w("InkRealmPack", "pack picker result failed", t); }
        }
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && platform != null) HotBootstrap.invokeImmersive(platform);
    }

    /** Back minimizes the ink world instead of killing the session; resume from recents continues where you left off. */
    @Override public void onBackPressed() {
        moveTaskToBack(true);
    }
}
