package inkrealm.core;

import com.badlogic.gdx.files.FileHandle;

/** Desktop / Android abstraction used by the shared game code. */
public interface Platform {
    boolean isMobile();
    FileHandle dataFile(String relativePath);
    VoiceService createVoiceService();
    /** Desktop only: open a native file chooser for a .jar mod; returns null when unsupported/cancelled. */
    FileHandle pickModFile();
    /** Open a picker for a resource/shader pack (.zip or pack.json). Android returns null immediately and later exposes takePickedPackFile(). */
    FileHandle pickPackFile();
    /** Android async picker result (null if none yet); desktop always null. */
    FileHandle takePickedPackFile();
    /** 移动端异步文件选择是否已结束（含用户取消）；桌面端同步返回恒为 true。 */
    default boolean isPackPickerFinished() { return true; }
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
    /** 递增构建号（同一版本号内的重新打包，用于自动检查更新时识别新构建）。 */
    int getAppBuild();
    /** 在系统浏览器中打开下载/更新页面。 */
    void openBrowser(String url);
    /** 是否支持应用内热更新（安卓端下载新版核心包并重启生效，不再跳转浏览器）。 */
    boolean supportsHotUpdate();
    /** 应用内热更新落盘后重启当前游戏界面（安卓端重建 Activity 并加载新热更包）。 */
    void restartApp();
    String getHomePath();
}
