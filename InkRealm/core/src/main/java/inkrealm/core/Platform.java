package inkrealm.core;

import com.badlogic.gdx.files.FileHandle;

/** Desktop / Android abstraction used by the shared game code. */
public interface Platform {
    boolean isMobile();
    FileHandle dataFile(String relativePath);
    VoiceService createVoiceService();
    /** Desktop only: open a native file chooser for a .jar mod; returns null when unsupported/cancelled. */
    FileHandle pickModFile();
    /** Desktop only: open a folder in the system file manager. */
    void openFolder(FileHandle dir);
    /** Desktop only: start the bundled InkServer process (used by the quick local room button). */
    boolean startLocalServer(int port);
    boolean isLocalServerRunning(int port);
    void shareText(String text);
    void setKeepScreenOn(boolean on);
    /** Desktop: switch between borderless fullscreen and a window. Android is always immersive fullscreen. */
    void setFullscreen(boolean on);
    /**
     * Desktop display mode switch. mode: 0 窗口, 1 无边框窗口, 2 独占全屏, 3 全屏; w/h <= 0 means follow monitor.
     * Android only re-applies immersive fullscreen.
     */
    void setDisplay(int mode, int w, int h);
    String getAppVersion();
    String getHomePath();
}
