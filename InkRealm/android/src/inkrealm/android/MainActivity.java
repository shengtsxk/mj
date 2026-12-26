package inkrealm.android;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import inkrealm.core.InkGame;
import inkrealm.core.PlatformHost;

/** Android launcher activity for 墨境 · InkRealm. */
public class MainActivity extends AndroidApplication {
    private AndroidPlatform platform;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        platform = new AndroidPlatform(this);
        PlatformHost.set(platform);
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
        initialize(new InkGame(), config);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && platform != null) platform.immersive();
    }

    /** Back minimizes the ink world instead of killing the session; resume from recents continues where you left off. */
    @Override public void onBackPressed() {
        moveTaskToBack(true);
    }
}