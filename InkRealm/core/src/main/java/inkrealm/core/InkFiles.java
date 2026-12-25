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
        return isAndroid() ? Gdx.files.internal(path) : Gdx.files.classpath(path);
    }
}