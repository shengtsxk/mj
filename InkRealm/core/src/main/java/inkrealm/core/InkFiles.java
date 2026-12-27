package inkrealm.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/**
 * Resource lookup helper.
 *
 * <p>On desktop the bundled fonts / images live on the classpath. On Android, libGDX's
 * {@code Gdx.files.classpath()} builds a handle without an {@link android.content.res.AssetManager},
 * so it always reports "File not found (Classpath)"; the very same files are packaged under
 * {@code assets/} in the APK and must be opened with {@code Gdx.files.internal()} instead.</p>
 */
public final class InkFiles {
    private InkFiles() {}

    private static boolean isAndroid() {
        try {
            return Gdx.app != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Android;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Opens a bundled resource (fonts/, ui/, audio/) on every platform. */
    public static FileHandle asset(String path) {
        if (isAndroid()) {
            // 1.10.12: 安卓热更包（inkrealm-hot.jar）可携带 hotassets/audio，AndroidPlatform 启动时解包到
            // files/hot/assets/；优先使用解包后的新版音频，旧 APK 热更后也能立即播放新配乐。
            if (path != null && path.startsWith("audio/")) {
                try {
                    FileHandle hot = Gdx.files.local("hot/assets/" + path);
                    if (hot.exists() && hot.length() > 0) return hot;
                } catch (Throwable ignored) {}
            }
            return Gdx.files.internal(path);
        }
        return Gdx.files.classpath(path);
    }
}