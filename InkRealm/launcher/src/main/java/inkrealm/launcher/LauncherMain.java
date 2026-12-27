package inkrealm.launcher;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 云昭·曦月 • InkRealm 水墨桌面启动器.
 *
 * Features: one-click launch, local multiplayer room hosting, mod folder, incremental hash-verified hot updates,
 * memory / fullscreen / update-source settings, and release news. It intentionally depends only on the JDK so the
 * launcher starts instantly and stays self-contained.
 */
public final class LauncherMain {
    static final Color INK = new Color(0x1B, 0x21, 0x22);
    static final Color INK_SOFT = new Color(0x3A, 0x44, 0x44);
    static final Color MUTED = new Color(0x5F, 0x69, 0x66);
    static final Color PAPER = new Color(0xF3, 0xEC, 0xDD);
    static final Color PAPER_HI = new Color(0xFA, 0xF6, 0xEC);
    static final Color VERMILION = new Color(0xB1, 0x39, 0x2A);
    static final Color VERMILION_HI = new Color(0xC9, 0x4A, 0x35);
    static final Color CELADON = new Color(0x4E, 0x77, 0x69);
    static final Color GOLD = new Color(0xBD, 0x96, 0x5A);
    static final Color DANGER = new Color(0x7A, 0x2A, 0x22);
    /** 默认热更新清单：GitHub 仓库主干 update/update.json（每次发布由发布脚本刷新）。 */
    static final String DEFAULT_UPDATE_URL = "https://raw.githubusercontent.com/shengtsxk/mj/main/update/update.json";
    /** 旧版发行包里的本地演示源；读到它时自动迁移到 GitHub 默认更新源。 */
    static final String LEGACY_UPDATE_URL = "http://127.0.0.1:8787/update.json";

    static Font baseTitle, baseBody;
    static BufferedImage appIcon, bgImage;

    public static void main(String[] args) {
        File home = resolveHome();
        String updateArg = null;
        for (int i = 0; i < args.length; i++) {
            if ("--home".equals(args[i]) && i + 1 < args.length) home = new File(args[++i]);
            else if ("--update-url".equals(args[i]) && i + 1 < args.length) updateArg = args[++i];
        }
        loadAssets();
        final File fhome = home.getAbsoluteFile();
        final String furl = updateArg;
        SwingUtilities.invokeLater(new Runnable() {
            @Override public void run() {
                LauncherFrame frame = new LauncherFrame(fhome, furl);
                frame.setVisible(true);
            }
        });
    }

    private static File resolveHome() {
        String p = System.getProperty("inkrealm.launcher.home");
        if (p == null || p.trim().isEmpty()) p = System.getenv("INKREALM_LAUNCHER_HOME");
        if (p != null && !p.trim().isEmpty()) return new File(p.trim());
        try {
            File code = new File(LauncherMain.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File dir = code.isFile() ? code.getParentFile() : code;
            if (new File(dir, "InkRealm.jar").exists() || new File(dir, "mods").isDirectory()) return dir;
            if (dir.getParentFile() != null && new File(dir.getParentFile(), "InkRealm.jar").exists()) return dir.getParentFile();
        } catch (Throwable ignored) {}
        File cwd = new File(System.getProperty("user.dir", "."));
        if (new File(cwd, "InkRealm.jar").exists()) return cwd;
        if (new File(cwd, "desktop/target/InkRealm.jar").exists()) return cwd;
        return cwd;
    }

    private static void loadAssets() {
        try {
            InputStream t = LauncherMain.class.getResourceAsStream("/fonts/MaShanZheng-Regular.ttf");
            if (t != null) { baseTitle = Font.createFont(Font.TRUETYPE_FONT, t); t.close(); }
        } catch (Throwable ignored) {}
        try {
            InputStream b = LauncherMain.class.getResourceAsStream("/fonts/ZCOOLXiaoWei-Regular.ttf");
            if (b != null) { baseBody = Font.createFont(Font.TRUETYPE_FONT, b); b.close(); }
        } catch (Throwable ignored) {}
        if (baseTitle == null) baseTitle = new Font("Serif", Font.PLAIN, 24);
        if (baseBody == null) baseBody = new Font("SansSerif", Font.PLAIN, 16);
        try { InputStream in = LauncherMain.class.getResourceAsStream("/ui/icon.png"); if (in != null) { appIcon = ImageIO.read(in); in.close(); } } catch (Throwable ignored) {}
        try { InputStream in = LauncherMain.class.getResourceAsStream("/ui/launcher_bg.jpg"); if (in != null) { bgImage = ImageIO.read(in); in.close(); } } catch (Throwable ignored) {}
    }

    static Font title(float size) { return baseTitle.deriveFont(Font.PLAIN, size); }
    static Font body(float size) { return baseBody.deriveFont(Font.PLAIN, size); }

    static void installFonts(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    // ====================================================================== custom controls
    static class InkButton extends JButton {
        final Color baseColor, textColor;
        final boolean outline;
        final int radius;

        InkButton(String text, Font font, Color base, Color fg, boolean outline) {
            super(text);
            this.baseColor = base; this.textColor = fg; this.outline = outline;
            this.radius = outline ? 16 : 22;
            setFont(font);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            installFonts(g2);
            int w = getWidth(), h = getHeight();
            boolean hover = getModel().isRollover(), down = getModel().isPressed();
            boolean enabled = isEnabled();
            Color base = baseColor;
            if (outline) {
                base = new Color(0xFA, 0xF6, 0xEC, hover ? 246 : 214);
                if (hover) base = new Color(0xFF, 0xFB, 0xF0, 250);
            } else {
                if (hover) base = mix(base, Color.WHITE, 0.14f);
                if (down) base = mix(base, Color.BLACK, 0.14f);
                g2.setColor(new Color(20, 26, 26, hover ? 62 : 42));
                g2.fillRoundRect(2, 5, w - 4, h - 3, radius, radius);
            }
            if (!enabled) base = mix(base, new Color(0xBB, 0xBB, 0xB5), 0.5f);
            g2.setColor(base);
            if (outline) {
                g2.fillRoundRect(0, 1, w - 1, h - 3, radius, radius);
                g2.setStroke(new BasicStroke(1.3f));
                g2.setColor(hover ? new Color(VERMILION.getRed(), VERMILION.getGreen(), VERMILION.getBlue(), 190) : new Color(38, 48, 47, 135));
                g2.drawRoundRect(1, 2, w - 3, h - 5, radius, radius);
            } else {
                GradientPaint gp = new GradientPaint(0, 0, base, 0, h, mix(base, Color.BLACK, 0.10f));
                g2.setPaint(gp);
                g2.fillRoundRect(0, 1, w - 1, h - 5, radius, radius);
                g2.setColor(new Color(255, 240, 215, 26));
                g2.drawRoundRect(2, 3, w - 5, h - 10, radius - 2, radius - 2);
            }
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            String txt = getText();
            int tx = (w - fm.stringWidth(txt)) / 2;
            int ty = (h - 4 - fm.getHeight()) / 2 + fm.getAscent() + 1;
            if (!outline) { g2.setColor(new Color(20, 20, 20, 90)); g2.drawString(txt, tx + 1, ty + 2); }
            g2.setColor(enabled ? (outline ? (hover ? VERMILION : textColor) : textColor) : new Color(110, 110, 105));
            g2.drawString(txt, tx, ty);
            g2.dispose();
        }
    }

    static Color mix(Color a, Color b, float t) {
        return new Color(
                Math.max(0, Math.min(255, Math.round(a.getRed() + (b.getRed() - a.getRed()) * t))),
                Math.max(0, Math.min(255, Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t))),
                Math.max(0, Math.min(255, Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t))),
                Math.max(0, Math.min(255, Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t))));
    }

    /** Converts a JAR resource to Swing's non-AWT font family so every component can use it safely. */
    static Font swingFont(boolean titleFont, float size) {
        Font f = titleFont ? title(size) : body(size);
        return new Font(f.getFamily(), Font.PLAIN, Math.round(size * 0.82f));
    }

    // ====================================================================== frame
    static class LauncherFrame extends JFrame {
        final File home;
        final File configFile;
        String memory = "2G";
        boolean fullscreen = false;
        String updateUrl;
        String installedVersion;
        String newsTitle = "松风入画，墨起山河";
        final List<String> newsLines = new ArrayList<String>();
        String statusText = "准备就绪 • 点击「启动云昭·曦月」进入山河";
        float progress = -1f;
        Process gameProc, serverProc;
        int serverPort = 25570;
        String serverName = "云昭·曦月 • 本地房间";
        JDialog serverDialog;
        JLabel serverState;
        JTextArea serverLog;
        InkButton serverToggle;
        BgPanel bg;
        JProgressBar tinyProgress;
        JLabel statusLabel, sourceLabel, versionBadge;
        // ---- launcher-side login (登录界面已从游戏内移到启动器)
        boolean loggedIn = false;
        String currentUser = "";
        String launcherToken = null;
        boolean rememberLogin = true;
        // ---- 1.9.1: 每次启动自动检查更新 + 账号管理 + 好友面板
        boolean autoUpdate = true;
        boolean autoUpdateRunning = false;
        String masterUrl = "";
        String masterUser = "", masterToken = "", masterSyncError = "";
        boolean heartbeatStarted = false;
        javax.swing.Timer heartbeatTimer;
        JTextField loginUserField, loginPassField;
        JCheckBox rememberBox;
        JLabel loginStatus;
        InkButton loginBtn, registerBtn;

        LauncherFrame(File home, String updateArg) {
            super("云昭·曦月 • InkRealm 启动器");
            this.home = home;
            this.configFile = new File(home, "config/launcher.json");
            File d = new File(home, "mods"); if (!d.exists()) d.mkdirs();
            File c = new File(home, "config"); if (!c.exists()) c.mkdirs();
            File l = new File(home, "logs"); if (!l.exists()) l.mkdirs();
            loadConfig();
            this.updateUrl = updateArg != null ? updateArg : updateUrl;
            this.installedVersion = HotUpdater.installedVersion(home);
            refreshNewsFromDisk();
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            setResizable(false);
            setSize(1200, 720);
            setLocationRelativeTo(null);
            String auto = LauncherAuth.tryAutoLogin(home);
            if (!auto.isEmpty()) {
                currentUser = auto; loggedIn = true; launcherToken = LauncherAuth.savedToken(home); rememberLogin = true;
                setContentPane(buildContent());
            } else {
                setContentPane(buildLoginContent());
            }
            if (appIcon != null) setIconImage(appIcon);
            loadMasterSession();
            startHeartbeat();
            scheduleStartupTasks();
            addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent e) {
                    if (serverProc != null && serverProc.isAlive()) {
                        int r = JOptionPane.showConfirmDialog(LauncherFrame.this, "联机房间仍在运行，退出启动器会关闭它。继续退出？", "云昭·曦月启动器", JOptionPane.YES_NO_OPTION);
                        if (r != JOptionPane.YES_OPTION) { setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE); return; }
                        serverProc.destroy();
                    }
                    System.exit(0);
                }
            });
        }

        void loadConfig() {
            try {
                if (configFile.exists()) {
                    Map<String, Object> m = MiniJson.obj(MiniJson.parse(HotUpdater.readText(configFile)));
                    memory = MiniJson.str(m.get("memory"), "2G");
                    fullscreen = Boolean.TRUE.equals(m.get("fullscreen"));
                    updateUrl = MiniJson.str(m.get("updateUrl"), "");
                    autoUpdate = !Boolean.FALSE.equals(m.get("autoUpdate"));
                    masterUrl = MiniJson.str(m.get("masterUrl"), "");
                }
            } catch (Exception ignored) {}
            if (updateUrl == null || updateUrl.trim().isEmpty() || LEGACY_UPDATE_URL.equals(updateUrl.trim())) {
                File uf = new File(home, "config/update-source.txt");
                if (uf.exists()) {
                    try {
                        for (String ln : HotUpdater.readText(uf).split("\\r?\\n")) {
                            ln = ln.trim();
                            if (!ln.isEmpty() && !ln.startsWith("#")) { updateUrl = ln; break; }
                        }
                    } catch (Exception ignored) {}
                }
            }
            if (updateUrl == null || updateUrl.trim().isEmpty() || LEGACY_UPDATE_URL.equals(updateUrl.trim())) updateUrl = DEFAULT_UPDATE_URL;
        }

        void saveConfig() {
            try {
                Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
                m.put("memory", memory);
                m.put("fullscreen", fullscreen);
                m.put("updateUrl", updateUrl);
                m.put("autoUpdate", autoUpdate);
                m.put("masterUrl", masterUrl == null ? "" : masterUrl);
                HotUpdater.writeText(configFile, MiniJson.stringify(m));
            } catch (Exception ignored) {}
        }

        void refreshNewsFromDisk() {
            File last = new File(home, "config/last-update.json");
            if (last.exists()) {
                try {
                    Map<String, Object> m = MiniJson.obj(MiniJson.parse(HotUpdater.readText(last)));
                    String t = MiniJson.str(m.get("title"), "");
                    if (!t.isEmpty()) newsTitle = t;
                    List<String> ns = new ArrayList<String>();
                    for (Object o : MiniJson.list(m.get("notes"))) ns.add(MiniJson.str(o, ""));
                    if (!ns.isEmpty()) { newsLines.clear(); newsLines.addAll(ns); return; }
                } catch (Exception ignored) {}
            }
            newsLines.clear();
            newsLines.add("每次启动自动检查更新，发现新版增量热更新");
            newsLines.add("新增账号管理：修改密码、注销账号、切换与自动登录");
            newsLines.add("新增好友面板：在线状态、在线旅人、添加与删除好友");
        }

        JPanel buildContent() {
            bg = new BgPanel();
            bg.setLayout(null);
            bg.setPreferredSize(new Dimension(1200, 720));

            InkButton launch = new InkButton("启 动 云昭·曦月", title(35), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            launch.setBounds(96, 246, 356, 72);
            launch.addActionListener(e -> launchGame());
            bg.add(launch);

            InkButton server = new InkButton("联机大厅", body(19), PAPER, INK, true);
            server.setBounds(96, 366, 114, 42);
            server.addActionListener(e -> showServerDialog());
            bg.add(server);

            InkButton mods = new InkButton("模组目录", body(19), PAPER, INK, true);
            mods.setBounds(218, 366, 114, 42);
            mods.addActionListener(e -> openMods());
            bg.add(mods);

            InkButton update = new InkButton("检查更新", body(19), PAPER, INK, true);
            update.setBounds(340, 366, 114, 42);
            update.addActionListener(e -> checkUpdateInteractive());
            bg.add(update);

            InkButton settings = new InkButton("设 置", body(19), PAPER, INK, true);
            settings.setBounds(96, 416, 96, 40);
            settings.addActionListener(e -> showSettingsDialog());
            bg.add(settings);

            InkButton guide = new InkButton("使用说明", body(19), PAPER, INK, true);
            guide.setBounds(198, 416, 108, 40);
            guide.addActionListener(e -> showGuideDialog());
            bg.add(guide);

            InkButton folder = new InkButton("打开目录", body(19), PAPER, INK, true);
            folder.setBounds(312, 416, 108, 40);
            folder.addActionListener(e -> openFolder(home));
            bg.add(folder);

            InkButton model = new InkButton("人物建模", body(19), PAPER, INK, true);
            model.setBounds(426, 416, 114, 40);
            model.addActionListener(e -> showModelDialog());
            bg.add(model);

            InkButton friendsBtn = new InkButton("好友面板", body(15), new Color(0xE6, 0xEF, 0xE9), new Color(0x28, 0x5C, 0x4C), false);
            friendsBtn.setBounds(714, 44, 146, 34);
            friendsBtn.addActionListener(e -> showFriendsDialog());
            bg.add(friendsBtn);
            InkButton accountBtn = new InkButton("账号管理", body(15), new Color(0xE6, 0xEF, 0xE9), new Color(0x28, 0x5C, 0x4C), false);
            accountBtn.setBounds(869, 44, 146, 34);
            accountBtn.addActionListener(e -> showAccountDialog());
            bg.add(accountBtn);
            InkButton switchAcc = new InkButton("切换账号", body(15), INK, new Color(0xFA, 0xF3, 0xE6), false);
            switchAcc.setBounds(1024, 44, 146, 34);
            switchAcc.addActionListener(e -> switchAccount());
            bg.add(switchAcc);

            tinyProgress = new JProgressBar(0, 1000);
            tinyProgress.setBounds(96, 640, 372, 5);
            tinyProgress.setBorderPainted(false);
            tinyProgress.setForeground(VERMILION);
            tinyProgress.setBackground(new Color(40, 46, 45, 40));
            tinyProgress.setVisible(false);
            bg.add(tinyProgress);

            versionBadge = new JLabel();
            versionBadge.setFont(swingFont(false, 14));
            versionBadge.setForeground(new Color(0xF7, 0xF0, 0xE3));
            versionBadge.setOpaque(false);
            updateVersionBadge();
            bg.add(versionBadge);
            versionBadge.setBounds(934, 668, 232, 24);
            return bg;
        }

        void updateVersionBadge() {
            if (versionBadge == null) return;
            versionBadge.setText("v" + installedVersion + "  •  水墨光追  •  Java 17");
            versionBadge.setHorizontalAlignment(JLabel.RIGHT);
        }

        void setStatus(String s, float progressValue) {
            this.statusText = s; this.progress = progressValue;
            SwingUtilities.invokeLater(new Runnable() {
                @Override public void run() {
                    if (!loggedIn) { if (loginStatus != null) loginStatus.setText(statusText); return; }
                    syncStatus();
                }
            });
        }

        void syncStatus() {
            if (statusLabel != null) statusLabel.setText(statusText);
            if (tinyProgress != null) {
                if (progress < 0f) tinyProgress.setVisible(false);
                else {
                    tinyProgress.setVisible(true);
                    tinyProgress.setValue(Math.max(0, Math.min(1000, Math.round(progress * 1000))));
                }
            }
            if (sourceLabel != null) sourceLabel.setText("更新源  " + (updateUrl.length() > 52 ? updateUrl.substring(0, 49) + "…" : updateUrl));
            if (versionBadge != null) updateVersionBadge();
            if (bg != null) bg.repaint();
        }

        // ------------------------------------------------------------ launching
        String javaExe() {
            String exe = isWindows() ? "javaw.exe" : "java";
            File[] candidates = {
                    new File(home, "runtime-win/bin/" + exe),
                    new File(home, "runtime/bin/" + exe),
                    new File(System.getProperty("java.home", "."), "bin/" + exe),
                    new File(System.getProperty("java.home", "."), "bin/java.exe"),
                    new File(home, "runtime/bin/java"),
                    new File("/home/user/inkrealm_dl/jdk17/bin/java")
            };
            for (File c : candidates) if (c.isFile() && c.canExecute()) return c.getAbsolutePath();
            return isWindows() ? "javaw" : "java";
        }

        boolean isWindows() { return System.getProperty("os.name", "").toLowerCase().contains("win"); }

        void launchGame() {
            if (!loggedIn || currentUser == null || currentUser.trim().isEmpty()) {
                showLogin();
                return;
            }
            File jar = new File(home, "InkRealm.jar");
            if (!jar.exists()) {
                JOptionPane.showMessageDialog(this, "未找到 InkRealm.jar。\n请确认启动器位于完整发行包目录中。", "云昭·曦月启动器", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (gameProc != null && gameProc.isAlive()) {
                setStatus("云昭·曦月已在运行 • 请切换到游戏窗口", -1f);
                return;
            }
            List<String> cmd = new ArrayList<String>();
            cmd.add(javaExe());
            cmd.add("-Xmx" + memory);
            cmd.add("-Dfile.encoding=UTF-8");
            cmd.add("-jar"); cmd.add("InkRealm.jar");
            if (fullscreen) cmd.add("--fullscreen");
            try {
                // Refresh the device token/session so the game skips its own login screen and boots straight in.
                if (rememberLogin) {
                    if (launcherToken == null || launcherToken.isEmpty() || !LauncherAuth.verifyToken(home, currentUser, launcherToken)) {
                        launcherToken = LauncherAuth.issueToken(home, currentUser);
                    }
                    if (launcherToken != null) LauncherAuth.writeSession(home, currentUser, true, launcherToken);
                } else {
                    LauncherAuth.revokeToken(home, currentUser);
                    LauncherAuth.writeSession(home, currentUser, false, "");
                    launcherToken = null;
                }
                File log = new File(home, "logs/game.log");
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.directory(home);
                pb.environment().put("INKREALM_USER", currentUser);
                pb.environment().put("INKREALM_SKIP_LOGIN", "1");
                pb.environment().put("INKREALM_TOKEN", launcherToken == null ? "" : launcherToken);
                pb.redirectErrorStream(true);
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(log));
                gameProc = pb.start();
                setStatus("山河已启 • 正在进入云昭·曦月（游戏日志 logs/game.log）", -1f);
                if (serverProc == null || !serverProc.isAlive()) {
                    // No auto host: single-player starts offline; players can open 联机大厅 for a room.
                }
                Thread watcher = new Thread(new Runnable() {
                    @Override public void run() {
                        try {
                            int code = gameProc.waitFor();
                            setStatus(code == 0 ? "旅程暂歇 • 可再次点击启动" : "游戏已退出（退出码 " + code + "）• 详见 logs/game.log", -1f);
                        } catch (Exception e) {
                            setStatus("游戏进程状态未知 • 详见 logs/game.log", -1f);
                        }
                    }
                }, "InkGameWatch");
                watcher.setDaemon(true);
                watcher.start();
            } catch (Exception e) {
                setStatus("启动失败：" + e.getMessage(), -1f);
                JOptionPane.showMessageDialog(this, "无法启动游戏：\n" + e.getMessage() + "\n\n请检查 Java 17 运行时与 InkRealm.jar / lib 是否完整。", "云昭·曦月启动器", JOptionPane.ERROR_MESSAGE);
            }
        }

        // ------------------------------------------------------------ launcher-side login page
        JPanel buildLoginContent() {
            bg = new BgPanel();
            bg.setLayout(null);
            bg.setPreferredSize(new Dimension(1200, 720));

            loginUserField = new JTextField(LauncherAuth.savedUsername(home));
            loginUserField.setFont(swingFont(false, 18));
            loginUserField.setForeground(INK);
            loginUserField.setBackground(new Color(0xFC, 0xF9, 0xF1));
            loginUserField.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(70, 82, 80, 120)), BorderFactory.createEmptyBorder(6, 10, 6, 10)));
            loginUserField.setBounds(124, 356, 324, 42);
            bg.add(loginUserField);

            loginPassField = new JTextField();
            loginPassField.setFont(swingFont(false, 18));
            loginPassField.setForeground(INK);
            loginPassField.setBackground(new Color(0xFC, 0xF9, 0xF1));
            loginPassField.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(70, 82, 80, 120)), BorderFactory.createEmptyBorder(6, 10, 6, 10)));
            loginPassField.setBounds(124, 412, 324, 42);
            bg.add(loginPassField);

            rememberBox = new JCheckBox("下次自动登录（记住本机，免密进入）", true);
            rememberBox.setFont(swingFont(false, 15));
            rememberBox.setOpaque(false);
            rememberBox.setForeground(INK_SOFT);
            rememberBox.setFocusPainted(false);
            rememberBox.setBounds(118, 462, 330, 28);
            bg.add(rememberBox);

            loginBtn = new InkButton("登 录", body(21), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            loginBtn.setBounds(124, 498, 154, 46);
            loginBtn.addActionListener(e -> doAuth(false));
            bg.add(loginBtn);

            registerBtn = new InkButton("注 册", body(21), CELADON, new Color(0xFA, 0xF3, 0xE6), false);
            registerBtn.setBounds(294, 498, 154, 46);
            registerBtn.addActionListener(e -> doAuth(true));
            bg.add(registerBtn);

            loginStatus = new JLabel("请输入账号与密码；首次使用请点「注册」");
            loginStatus.setFont(swingFont(false, 14));
            loginStatus.setForeground(MUTED);
            loginStatus.setBounds(124, 600, 340, 22);
            bg.add(loginStatus);
            InkButton loginAccountBtn = new InkButton("账 号 管 理", body(16), PAPER, INK, true);
            loginAccountBtn.setBounds(124, 553, 324, 38);
            loginAccountBtn.addActionListener(e -> showAccountDialog());
            bg.add(loginAccountBtn);

            getRootPane().setDefaultButton(loginBtn);
            return bg;
        }

        void doAuth(boolean register) {
            String name = loginUserField == null ? "" : loginUserField.getText().trim();
            String pass = loginPassField == null ? "" : loginPassField.getText();
            if (name.isEmpty() || pass.isEmpty()) {
                loginStatus.setForeground(VERMILION);
                loginStatus.setText("请填写账号与密码");
                return;
            }
            LauncherAuth.Result r = LauncherAuth.authenticate(home, name, pass, register);
            if (!r.ok) {
                // 本机没有这个账号（或不是本机账号）时，去山河中枢验证已注册账号；通过后自动在本机建档并登录
                if (!register && loginStatus != null) {
                    final String fn = name, fp = pass;
                    final String server = effectiveMasterUrl();
                    loginStatus.setForeground(INK);
                    loginStatus.setText("正在向山河中枢验证账号，请稍候…");
                    Thread t = new Thread(new Runnable() {
                        @Override public void run() {
                            final MasterClient.AuthResult mr = MasterClient.loginOrRegister(server, fn, fp);
                            SwingUtilities.invokeLater(new Runnable() {
                                @Override public void run() {
                                    if (!mr.ok) {
                                        if (loginStatus != null) { loginStatus.setForeground(VERMILION); loginStatus.setText(mr.error == null || mr.error.isEmpty() ? "账号或密码错误" : mr.error); }
                                        return;
                                    }
                                    String canonical = (mr.user == null || mr.user.trim().isEmpty()) ? fn : mr.user.trim();
                                    LauncherAuth.Result r2 = LauncherAuth.authenticate(home, canonical, fp, true);
                                    if (!r2.ok) {
                                        if (loginStatus != null) { loginStatus.setForeground(VERMILION); loginStatus.setText(r2.message); }
                                        return;
                                    }
                                    if (loginUserField != null) loginUserField.setText(canonical);
                                    completeLogin(canonical, fp, mr, server);
                                }
                            });
                        }
                    }, "InkMasterLogin");
                    t.setDaemon(true);
                    t.start();
                    return;
                }
                loginStatus.setForeground(VERMILION);
                loginStatus.setText(r.message);
                return;
            }
            completeLogin(name, pass, null, null);
        }

        /** 本地账号校验通过（或已通过山河中枢验证并落本机）后，完成登录收尾。 */
        void completeLogin(String name, String pass, MasterClient.AuthResult pre, String server) {
            currentUser = name;
            loggedIn = true;
            rememberLogin = rememberBox == null || rememberBox.isSelected();
            if (rememberLogin) {
                launcherToken = LauncherAuth.issueToken(home, currentUser);
                LauncherAuth.writeSession(home, currentUser, true, launcherToken);
            } else {
                LauncherAuth.revokeToken(home, currentUser);
                LauncherAuth.writeSession(home, currentUser, false, "");
                launcherToken = null;
            }
            syncAutoLoginSetting(rememberLogin);
            showMain();
            setStatus("欢迎，" + currentUser + " • 登录成功，点击「启动云昭·曦月」直接进入山河", -1f);
            masterUser = ""; masterToken = ""; masterSyncError = "";
            saveMasterSession();
            if (pre != null && pre.ok) {
                masterUrl = server; masterUser = (pre.user == null || pre.user.isEmpty()) ? currentUser : pre.user; masterToken = pre.token; masterSyncError = "";
                saveMasterSession();
                sendPresenceAsync();
            } else {
                syncMasterAsync(name, pass);
            }
        }

        void syncAutoLoginSetting(boolean on) {
            try {
                File sf = new File(home, "config/settings.json");
                if (!sf.exists()) return;
                String txt = HotUpdater.readText(sf);
                String out = txt.replaceAll("\"autoLogin\"\\s*:\\s*(true|false)", "\"autoLogin\": " + on);
                if (!out.equals(txt)) HotUpdater.writeText(sf, out);
            } catch (Throwable ignored) {}
        }

        void showLogin() {
            getRootPane().setDefaultButton(null);
            bg = null;
            setContentPane(buildLoginContent());
            revalidate();
            repaint();
        }

        void showMain() {
            getRootPane().setDefaultButton(null);
            bg = null;
            setContentPane(buildContent());
            revalidate();
            repaint();
        }

        void switchAccount() {
            if (gameProc != null && gameProc.isAlive()) {
                JOptionPane.showMessageDialog(this, "游戏正在运行，请先关闭游戏再切换账号。", "云昭·曦月启动器", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            String prev = currentUser;
            if (currentUser != null && !currentUser.isEmpty()) LauncherAuth.revokeToken(home, currentUser);
            LauncherAuth.clearSession(home);
            loggedIn = false; currentUser = ""; launcherToken = null;
            masterToken = ""; masterUser = ""; masterSyncError = ""; saveMasterSession();
            showLogin();
            if (loginStatus != null) { loginStatus.setForeground(MUTED); loginStatus.setText("已退出 " + prev + "，请登录其他账号或重新登录"); }
            if (loginUserField != null) loginUserField.setText(prev);
        }

        // ------------------------------------------------------------ character model manager (人物建模)
        static class ModelEntry {
            String title; File file; LauncherModels.Model model; boolean preset;
            @Override public String toString() { return (preset ? "内置 • " : "自定义 • ") + title; }
        }

        List<ModelEntry> listModels() {
            List<ModelEntry> out = new ArrayList<ModelEntry>();
            for (LauncherModels.Model m : LauncherModels.presets()) {
                ModelEntry e = new ModelEntry(); e.title = m.name; e.model = m; e.preset = true; out.add(e);
            }
            File dir = new File(home, "config/models");
            File[] fs = dir.listFiles();
            if (fs != null) {
                java.util.Arrays.sort(fs, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                for (File f : fs) {
                    if (!f.isFile() || !f.getName().toLowerCase().endsWith(".json")) continue;
                    try {
                        LauncherModels.Model m = LauncherModels.parse(HotUpdater.readText(f));
                        ModelEntry e = new ModelEntry(); e.title = m.name + "（" + f.getName() + "）"; e.model = m; e.file = f; e.preset = false; out.add(e);
                    } catch (Throwable ignored) {}
                }
            }
            return out;
        }

        String activeModelName() {
            try {
                File cf = new File(home, "config/character.json");
                if (cf.exists()) {
                    Map<String, Object> m = MiniJson.obj(MiniJson.parse(HotUpdater.readText(cf)));
                    return MiniJson.str(m.get("name"), "");
                }
            } catch (Throwable ignored) {}
            return "";
        }

        void writeActiveModel(LauncherModels.Model m) {
            try {
                File cf = new File(home, "config/character.json");
                if (cf.getParentFile() != null) cf.getParentFile().mkdirs();
                HotUpdater.writeText(cf, m.toJson());
            } catch (Throwable t) {
                JOptionPane.showMessageDialog(this, "写入模型失败：" + t.getMessage(), "人物建模", JOptionPane.ERROR_MESSAGE);
            }
        }

        String safeFileName(String s) {
            String r = s.replaceAll("[^0-9A-Za-z_\\-\\u4e00-\\u9fff]", "_");
            return r.isEmpty() ? "model" : r;
        }

        void showModelDialog() {
            final JDialog dlg = new JDialog(this, "云昭·曦月 • 人物建模", true);
            dlg.setSize(860, 620);
            dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(14, 8), 20, 22, 14, 22);
            JLabel title = new JLabel("人 物 建 模");
            title.setFont(swingFont(true, 34)); title.setForeground(INK);
            JLabel sub = new JLabel("内置四套造型 • 支持上传自定义体素模型（JSON）• 游戏内按 F5 切换第三人称，保存后 1 秒内热替换");
            sub.setFont(swingFont(false, 14)); sub.setForeground(MUTED);
            JPanel head = new JPanel(new java.awt.BorderLayout(0, 2)); head.setOpaque(false);
            head.add(title, java.awt.BorderLayout.NORTH); head.add(sub, java.awt.BorderLayout.SOUTH);
            root.add(head, java.awt.BorderLayout.NORTH);

            final ModelPreview preview = new ModelPreview();
            preview.setPreferredSize(new Dimension(330, 440));
            JPanel pvWrap = new JPanel(new java.awt.BorderLayout()); pvWrap.setOpaque(false);
            pvWrap.setBorder(BorderFactory.createLineBorder(new Color(60, 70, 68, 90)));
            pvWrap.add(preview, java.awt.BorderLayout.CENTER);
            root.add(pvWrap, java.awt.BorderLayout.WEST);

            JPanel side = new JPanel();
            side.setOpaque(false);
            side.setLayout(new javax.swing.BoxLayout(side, javax.swing.BoxLayout.Y_AXIS));
            JLabel lbl1 = new JLabel("选择模型（内置预设 / 自定义上传）");
            lbl1.setFont(swingFont(false, 15)); lbl1.setForeground(INK_SOFT); lbl1.setAlignmentX(0f);
            side.add(lbl1);
            side.add(javax.swing.Box.createVerticalStrut(6));

            final List<ModelEntry> models = listModels();
            final JComboBox<ModelEntry> combo = new JComboBox<ModelEntry>(models.toArray(new ModelEntry[0]));
            combo.setFont(swingFont(false, 16)); combo.setForeground(INK); combo.setBackground(new Color(0xFC, 0xF9, 0xF1));
            combo.setMaximumSize(new Dimension(460, 36)); combo.setAlignmentX(0f);
            side.add(combo);
            side.add(javax.swing.Box.createVerticalStrut(8));

            final JLabel activeLbl = new JLabel("当前使用：" + (activeModelName().isEmpty() ? "墨客（默认）" : activeModelName()));
            activeLbl.setFont(swingFont(false, 15)); activeLbl.setForeground(VERMILION); activeLbl.setAlignmentX(0f);
            side.add(activeLbl);
            side.add(javax.swing.Box.createVerticalStrut(8));

            final String[] curJson = {"", ""};
            final String[] activeJson = {""};
            // remember the serialized form of the active model so the right entry is preselected
            try {
                File cf = new File(home, "config/character.json");
                if (cf.exists()) activeJson[0] = HotUpdater.readText(cf);
            } catch (Throwable ignored) {}

            final Runnable syncPreview = new Runnable() {
                @Override public void run() {
                    ModelEntry e = (ModelEntry) combo.getSelectedItem();
                    if (e == null) return;
                    preview.setModel(e.model);
                    curJson[0] = e.model.toJson();
                }
            };
            int pre = 0;
            String actName = activeModelName();
            for (int i = 0; i < models.size(); i++) {
                LauncherModels.Model m = models.get(i).model;
                if (!activeJson[0].isEmpty() && LauncherModels.parse(activeJson[0]).toJson().equals(m.toJson())) { pre = i; break; }
                if (!actName.isEmpty() && actName.equals(m.name)) { pre = i; if (models.get(i).preset) break; }
            }
            combo.setSelectedIndex(pre);
            combo.addActionListener(e -> syncPreview.run());
            syncPreview.run();

            JPanel btns1 = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0)); btns1.setOpaque(false); btns1.setAlignmentX(0f);
            InkButton use = new InkButton("使用此模型", body(18), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            use.setPreferredSize(new Dimension(150, 42));
            use.addActionListener(e -> {
                ModelEntry en = (ModelEntry) combo.getSelectedItem();
                if (en == null) return;
                writeActiveModel(en.model);
                activeLbl.setText("当前使用：" + en.model.name);
                LauncherStatus("已应用人物模型「" + en.model.name + "」，进入游戏按 F5 或开启第三人称即可查看");
            });
            InkButton restore = new InkButton("恢复默认", body(18), PAPER, INK, true);
            restore.setPreferredSize(new Dimension(130, 42));
            restore.addActionListener(e -> {
                LauncherModels.Model dm = LauncherModels.presets().get(0);
                writeActiveModel(dm);
                combo.setSelectedIndex(0);
                activeLbl.setText("当前使用：" + dm.name);
                LauncherStatus("已恢复默认模型「墨客 • 斗笠游侠」");
            });
            btns1.add(use); btns1.add(javax.swing.Box.createHorizontalStrut(10)); btns1.add(restore);
            side.add(btns1);
            side.add(javax.swing.Box.createVerticalStrut(8));

            JPanel btns2 = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0)); btns2.setOpaque(false); btns2.setAlignmentX(0f);
            InkButton imp = new InkButton("导入自定义模型 (.json)", body(18), CELADON, new Color(0xFA, 0xF3, 0xE6), false);
            imp.setPreferredSize(new Dimension(220, 42));
            imp.addActionListener(e -> {
                JFileChooser fc = new JFileChooser();
                fc.setDialogTitle("选择人物模型 JSON 文件");
                File modelsDir = new File(home, "config/models"); if (!modelsDir.exists()) modelsDir.mkdirs();
                fc.setCurrentDirectory(modelsDir);
                if (fc.showOpenDialog(dlg) != JFileChooser.APPROVE_OPTION) return;
                File f = fc.getSelectedFile();
                try {
                    LauncherModels.Model m = LauncherModels.parse(HotUpdater.readText(f));
                    File dst = new File(modelsDir, safeFileName(m.name) + ".json");
                    HotUpdater.writeText(dst, m.toJson());
                    reloadModelCombo(combo, models, dst.getAbsolutePath());
                    syncPreview.run();
                    activeLbl.setText("已导入（尚未应用）：" + m.name + " • 点击「使用此模型」生效");
                } catch (Throwable t) {
                    JOptionPane.showMessageDialog(dlg, "导入失败：" + t.getMessage() + "\n\n" + LauncherModels.template(), "人物建模", JOptionPane.ERROR_MESSAGE);
                }
            });
            InkButton tpl = new InkButton("导出模板", body(18), PAPER, INK, true);
            tpl.setPreferredSize(new Dimension(120, 42));
            tpl.addActionListener(e -> {
                try {
                    File modelsDir = new File(home, "config/models"); if (!modelsDir.exists()) modelsDir.mkdirs();
                    File dst = new File(modelsDir, "模板_自定角色.json");
                    HotUpdater.writeText(dst, LauncherModels.template());
                    reloadModelCombo(combo, models, dst.getAbsolutePath());
                    syncPreview.run();
                    JOptionPane.showMessageDialog(dlg, "模板已导出到：\n" + dst.getAbsolutePath() + "\n\n用任意文本编辑器修改颜色/尺寸/位置后，再点「导入自定义模型」。", "人物建模", JOptionPane.INFORMATION_MESSAGE);
                } catch (Throwable t) {
                    JOptionPane.showMessageDialog(dlg, "导出模板失败：" + t.getMessage(), "人物建模", JOptionPane.ERROR_MESSAGE);
                }
            });
            btns2.add(imp); btns2.add(javax.swing.Box.createHorizontalStrut(10)); btns2.add(tpl);
            side.add(btns2);
            side.add(javax.swing.Box.createVerticalStrut(8));

            JPanel btns3 = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0)); btns3.setOpaque(false); btns3.setAlignmentX(0f);
            InkButton del = new InkButton("删除所选模型", body(18), PAPER, new Color(0x8A, 0x2A, 0x20), true);
            del.setPreferredSize(new Dimension(150, 38));
            del.addActionListener(e -> {
                ModelEntry en = (ModelEntry) combo.getSelectedItem();
                if (en == null) return;
                if (en.preset) { JOptionPane.showMessageDialog(dlg, "内置预设不可删除。", "人物建模", JOptionPane.INFORMATION_MESSAGE); return; }
                int r = JOptionPane.showConfirmDialog(dlg, "删除自定义模型「" + en.title + "」？", "人物建模", JOptionPane.YES_NO_OPTION);
                if (r != JOptionPane.YES_OPTION) return;
                if (en.file != null && en.file.delete()) {
                    reloadModelCombo(combo, models, null);
                    syncPreview.run();
                }
            });
            InkButton openDir = new InkButton("打开模型目录", body(18), PAPER, INK, true);
            openDir.setPreferredSize(new Dimension(150, 38));
            openDir.addActionListener(e -> {
                File modelsDir = new File(home, "config/models"); if (!modelsDir.exists()) modelsDir.mkdirs();
                openFolder(modelsDir);
            });
            btns3.add(del); btns3.add(javax.swing.Box.createHorizontalStrut(10)); btns3.add(openDir);
            side.add(btns3);
            side.add(javax.swing.Box.createVerticalStrut(8));

            JTextArea info = new JTextArea(
                    "模型格式（config/character.json，游戏会热读取）：\n" +
                    "{\"name\":\"我的角色\",\"parts\":[{\"name\":\"衣身\",\"kind\":\"body\",\n" +
                    "  \"pivot\":[0,1.12,0],\"offset\":[0,0,0],\"size\":[0.52,0.74,0.30],\n" +
                    "  \"color\":[0.25,0.42,0.55]}]}\n" +
                    "• kind：leg_l / leg_r / arm_l / arm_r / body / head / extra（按名字自动摆腿摆臂）\n" +
                    "• 坐标：原点在脚底，+Y 向上，+Z 朝前，+X 左右；size 最大 3，color 为 0–1 的 RGB\n" +
                    "• 最多 80 个部件；导入时自动校验与修正越界数值\n" +
                    "• 游戏内按 F5（或设置 → 操作•系统 的第三人称）查看自己的模型");
            info.setEditable(false); info.setFont(swingFont(false, 13)); info.setForeground(INK_SOFT);
            info.setBackground(new Color(0xEF, 0xE8, 0xD8)); info.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
            info.setLineWrap(true); info.setWrapStyleWord(true); info.setFocusable(false);
            info.setMaximumSize(new Dimension(460, 170)); info.setAlignmentX(0f);
            side.add(info);
            side.add(javax.swing.Box.createVerticalGlue());

            root.add(side, java.awt.BorderLayout.CENTER);

            InkButton close = new InkButton("关 闭", body(19), INK, new Color(0xFA, 0xF3, 0xE6), false);
            close.setPreferredSize(new Dimension(130, 40));
            close.addActionListener(e -> dlg.dispose());
            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 0, 0)); foot.setOpaque(false); foot.add(close);
            root.add(foot, java.awt.BorderLayout.SOUTH);
            dlg.setContentPane(root);
            dlg.setVisible(true);
        }

        void LauncherStatus(String msg) {
            setStatus(msg, -1f);
        }

        void reloadModelCombo(JComboBox<ModelEntry> combo, List<ModelEntry> models, String selectPath) {
            models.clear();
            models.addAll(listModels());
            combo.removeAllItems();
            int idx = 0;
            for (int i = 0; i < models.size(); i++) {
                combo.addItem(models.get(i));
                if (selectPath != null && models.get(i).file != null && models.get(i).file.getAbsolutePath().equals(selectPath)) idx = i;
            }
            if (models.isEmpty()) return;
            combo.setSelectedIndex(Math.max(0, Math.min(idx, models.size() - 1)));
        }

        /** Simple front-view voxel character preview (orthographic, depth-sorted boxes). */
        static class ModelPreview extends JPanel {
            LauncherModels.Model model;
            ModelPreview() { setOpaque(true); setBackground(new Color(0x12, 0x18, 0x1a)); }
            void setModel(LauncherModels.Model m) { this.model = m; repaint(); }
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                installFonts(g2);
                int w = getWidth(), h = getHeight();
                // ink-wash backdrop: subtle vertical gradient + faint grid
                g2.setPaint(new GradientPaint(0, 0, new Color(0x1b, 0x27, 0x29), 0, h, new Color(0x0b, 0x10, 0x12)));
                g2.fillRect(0, 0, w, h);
                g2.setColor(new Color(255, 255, 255, 12));
                for (int y = 0; y < h; y += 28) g2.drawLine(0, y, w, y);
                for (int x = 0; x < w; x += 28) g2.drawLine(x, 0, x, h);
                if (model == null) { g2.dispose(); return; }
                int groundY = h - 58;
                float scale = Math.min((h - 120) / 2.15f, (w - 80) / 1.15f);
                if (scale > 170f) scale = 170f;
                // ground shadow
                g2.setColor(new Color(0, 0, 0, 110));
                g2.fillOval((int) (w / 2f - 0.55f * scale), groundY - 8, (int) (1.1f * scale), 22);
                g2.setColor(new Color(255, 255, 255, 40));
                g2.drawLine((int) (w * 0.15f), groundY + 2, (int) (w * 0.85f), groundY + 2);
                List<LauncherModels.Part> sorted = new ArrayList<LauncherModels.Part>(model.parts);
                sorted.sort((a, b) -> Float.compare(a.pivot[2] + a.offset[2], b.pivot[2] + b.offset[2]));
                for (LauncherModels.Part p : sorted) {
                    float cx = p.pivot[0] + p.offset[0];
                    float cy = p.pivot[1] + p.offset[1];
                    float cz = p.pivot[2] + p.offset[2];
                    int rw = Math.max(2, Math.round(p.size[0] * scale));
                    int rh = Math.max(2, Math.round(p.size[1] * scale));
                    int rx = Math.round(w / 2f + cx * scale - rw / 2f);
                    int ry = Math.round(groundY - cy * scale - rh / 2f);
                    Color base = new Color(clamp01(p.color[0]), clamp01(p.color[1]), clamp01(p.color[2]));
                    float depthShade = 0.86f + 0.20f * clamp01((cz + 0.3f) / 0.6f);
                    Color c0 = scaleColor(base, depthShade);
                    g2.setColor(new Color(0, 0, 0, 55));
                    g2.fillRect(rx + 3, ry + 3, rw, rh);
                    g2.setColor(c0);
                    g2.fillRect(rx, ry, rw, rh);
                    // top / side bevel for a voxel feel
                    g2.setColor(scaleColor(c0, 1.18f));
                    g2.fillRect(rx, ry, rw, Math.max(2, rh / 7));
                    g2.setColor(scaleColor(c0, 0.72f));
                    g2.fillRect(rx + rw - Math.max(2, rw / 7), ry, Math.max(2, rw / 7), rh);
                    g2.setColor(new Color(8, 10, 10, 170));
                    g2.drawRect(rx, ry, rw, rh);
                }
                g2.setColor(new Color(0xEE, 0xF0, 0xEA));
                g2.setFont(body(18));
                String nm = model.name == null ? "" : model.name;
                g2.drawString(nm, 16, 28);
                g2.setFont(body(13));
                g2.setColor(new Color(0xA7, 0xAE, 0xA8));
                g2.drawString(model.parts.size() + " 个部件 • 正面预览 • 原点在脚底", 16, 48);
                g2.dispose();
            }
            private static float clamp01(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }
            private static Color scaleColor(Color c, float k) {
                return new Color(Math.min(255, Math.round(c.getRed() * k)), Math.min(255, Math.round(c.getGreen() * k)), Math.min(255, Math.round(c.getBlue() * k)));
            }
        }

        // ------------------------------------------------------------ server hosting
        boolean portOpen(int port) {
            Socket s = new Socket();
            try { s.connect(new InetSocketAddress("127.0.0.1", port), 280); return true; }
            catch (Exception e) { return false; }
            finally { try { s.close(); } catch (Exception ignored) {} }
        }

        void showServerDialog() {
            if (serverDialog != null && serverDialog.isDisplayable()) { serverDialog.toFront(); refreshServerState(); return; }
            serverDialog = new JDialog(this, "云昭·曦月 • 联机大厅", true);
            serverDialog.setSize(640, 500);
            serverDialog.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 10), 24, 24, 20, 24);
            JLabel title = new JLabel("联 机 大 厅");
            title.setFont(swingFont(true, 34));
            title.setForeground(INK);
            JLabel sub = new JLabel("一键在本机开启房间，好友通过「部署地址:端口」加入同一幅山河");
            sub.setFont(swingFont(false, 14));
            sub.setForeground(MUTED);
            JPanel head = new JPanel(new java.awt.GridLayout(2, 1, 0, 2));
            head.setOpaque(false); head.add(title); head.add(sub);
            root.add(head, java.awt.BorderLayout.NORTH);

            JPanel form = new JPanel(new java.awt.GridBagLayout());
            form.setOpaque(false);
            java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
            gc.insets = new java.awt.Insets(4, 0, 4, 10); gc.anchor = java.awt.GridBagConstraints.WEST;
            JTextField portField = paperField(String.valueOf(serverPort), 90);
            JTextField nameField = paperField(serverName, 280);
            gc.gridx = 0; gc.gridy = 0; form.add(paperLabel("端口"), gc);
            gc.gridx = 1; form.add(portField, gc);
            gc.gridx = 2; gc.weightx = 1; gc.fill = java.awt.GridBagConstraints.HORIZONTAL; form.add(new JLabel(), gc);
            gc.gridx = 0; gc.gridy = 1; gc.weightx = 0; gc.fill = java.awt.GridBagConstraints.NONE; form.add(paperLabel("房间名"), gc);
            gc.gridx = 1; gc.gridwidth = 2; form.add(nameField, gc);

            JPanel formWrap = new JPanel(new java.awt.BorderLayout(0, 8));
            formWrap.setOpaque(false);
            formWrap.add(form, java.awt.BorderLayout.CENTER);
            serverState = new JLabel("房间状态：未启动");
            serverState.setFont(swingFont(false, 17));
            serverState.setForeground(INK_SOFT);
            formWrap.add(serverState, java.awt.BorderLayout.SOUTH);

            serverLog = new JTextArea();
            serverLog.setEditable(false);
            serverLog.setFont(new Font("Monospaced", Font.PLAIN, 12));
            serverLog.setForeground(new Color(0xEA, 0xE4, 0xD6));
            serverLog.setBackground(new Color(0x1E, 0x26, 0x26));
            serverLog.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
            JScrollPane scroll = new JScrollPane(serverLog);
            scroll.setBorder(BorderFactory.createLineBorder(new Color(30, 40, 40, 70)));

            JPanel center = new JPanel(new java.awt.BorderLayout(0, 10));
            center.setOpaque(false);
            center.add(formWrap, java.awt.BorderLayout.NORTH);
            center.add(scroll, java.awt.BorderLayout.CENTER);
            root.add(center, java.awt.BorderLayout.CENTER);

            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
            foot.setOpaque(false);
            serverToggle = new InkButton("启 动 房 间", body(20), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            serverToggle.setPreferredSize(new Dimension(160, 46));
            serverToggle.addActionListener(e -> {
                if (serverProc != null && serverProc.isAlive()) stopServer();
                else {
                    try { serverPort = Integer.parseInt(portField.getText().trim()); } catch (Exception ex) { serverPort = 25570; }
                    serverName = nameField.getText().trim().isEmpty() ? "云昭·曦月 • 本地房间" : nameField.getText().trim();
                    startServer();
                }
            });
            InkButton copy = new InkButton("复制联机地址", body(18), PAPER, INK, true);
            copy.setPreferredSize(new Dimension(146, 46));
            copy.addActionListener(e -> {
                String addr = "127.0.0.1:" + serverPort;
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(addr), null);
                setStatus("已复制联机地址 " + addr + " • 好友在游戏「联机大厅」填入即可", -1f);
            });
            InkButton close = new InkButton("关 闭", body(18), PAPER, INK, true);
            close.setPreferredSize(new Dimension(92, 46));
            close.addActionListener(e -> serverDialog.dispose());
            foot.add(serverToggle); foot.add(copy); foot.add(close);
            root.add(foot, java.awt.BorderLayout.SOUTH);

            serverDialog.setContentPane(root);
            refreshServerState();
            serverDialog.setVisible(true);
        }

        void startServer() {
            if (portOpen(serverPort)) {
                refreshServerState();
                return;
            }
            File jar = new File(home, "InkServer.jar");
            if (!jar.exists()) {
                serverState.setForeground(VERMILION); serverState.setText("未找到 InkServer.jar • 请使用完整发行包");
                return;
            }
            try {
                File log = new File(home, "logs/server.log");
                List<String> cmd = new ArrayList<String>();
                cmd.add(javaExe()); cmd.add("-Dfile.encoding=UTF-8"); cmd.add("-jar"); cmd.add("InkServer.jar");
                cmd.add("--port"); cmd.add(String.valueOf(serverPort));
                cmd.add("--data"); cmd.add(new File(home, "server-data").getAbsolutePath());
                cmd.add("--name"); cmd.add(serverName);
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.directory(home);
                pb.redirectErrorStream(true);
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(log));
                serverProc = pb.start();
                serverState.setForeground(GOLD); serverState.setText("房间正在搭建… 端口 " + serverPort);
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        boolean up = false;
                        long end = System.currentTimeMillis() + 9000;
                        while (System.currentTimeMillis() < end) {
                            if (portOpen(serverPort)) { up = true; break; }
                            try { Thread.sleep(220); } catch (InterruptedException e) { break; }
                        }
                        final boolean ok = up;
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                refreshServerState();
                                if (ok) setStatus("联机房间已开启 • 127.0.0.1:" + serverPort + " • 等待旅人加入", -1f);
                            }
                        });
                    }
                }, "InkLauncherServerProbe");
                t.setDaemon(true); t.start();
                saveConfig();
            } catch (Exception e) {
                serverState.setForeground(VERMILION); serverState.setText("启动失败：" + e.getMessage());
            }
        }

        void stopServer() {
            if (serverProc != null && serverProc.isAlive()) { serverProc.destroy(); }
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    long end = System.currentTimeMillis() + 2500;
                    while (System.currentTimeMillis() < end && portOpen(serverPort)) {
                        try { Thread.sleep(150); } catch (InterruptedException ignored) {}
                    }
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override public void run() {
                            refreshServerState();
                            setStatus("联机房间已关闭", -1f);
                        }
                    });
                }
            });
            t.setDaemon(true); t.start();
        }

        void refreshServerState() {
            if (serverState == null || serverDialog == null || !serverDialog.isDisplayable()) return;
            boolean running = portOpen(serverPort);
            boolean mine = serverProc != null && serverProc.isAlive();
            if (running) {
                serverState.setForeground(CELADON);
                serverState.setText("房间运行中 • 127.0.0.1:" + serverPort + "  「" + serverName + "」" + (mine ? " • 本机托管" : " • 检测到已有房间"));
            } else {
                serverState.setForeground(MUTED);
                serverState.setText("房间状态：未启动 • 点击下方「启动房间」");
            }
            if (serverToggle != null) {
                serverToggle.setText(running ? "停 止 房 间" : "启 动 房 间");
            }
            try {
                File log = new File(home, "logs/server.log");
                if (log.exists() && serverLog != null) {
                    String all = HotUpdater.readText(log);
                    if (all.length() > 5000) all = "…\n" + all.substring(all.length() - 5000);
                    serverLog.setText(all);
                    serverLog.setCaretPosition(serverLog.getDocument().getLength());
                }
            } catch (Exception ignored) {}
        }

        // ------------------------------------------------------------ hot update
        void checkUpdateInteractive() {
            setStatus("正在连接更新源…", 0f);
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        String json = HotUpdater.fetchText(updateUrl);
                        final HotUpdater.Manifest m = HotUpdater.parseManifest(json);
                        final List<HotUpdater.UpdateFile> plan = HotUpdater.plan(home, m);
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                setStatus(plan.isEmpty() ? "已是最新版本 v" + installedVersion : "发现新版本 " + m.version, -1f);
                                showUpdateDialog(m, plan, null);
                            }
                        });
                    } catch (final Exception e) {
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                setStatus("未能连接更新源 • 离线可正常游玩", -1f);
                                showUpdateDialog(null, null, e);
                            }
                        });
                    }
                }
            }, "InkUpdateCheck");
            t.setDaemon(true); t.start();
        }

        void showUpdateDialog(final HotUpdater.Manifest m, final List<HotUpdater.UpdateFile> plan, final Exception error) {
            final JDialog dlg = new JDialog(this, "云昭·曦月 • 热更新", true);
            dlg.setSize(640, 520); dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 10), 24, 24, 20, 24);
            JLabel title = new JLabel("检 查 更 新");
            title.setFont(swingFont(true, 34)); title.setForeground(INK);
            JLabel info = new JLabel();
            info.setFont(swingFont(false, 15)); info.setForeground(error != null ? VERMILION : INK_SOFT);
            JPanel top = new JPanel(new java.awt.GridLayout(2, 1, 0, 2)); top.setOpaque(false);
            top.add(title); top.add(info);
            root.add(top, java.awt.BorderLayout.NORTH);

            JTextArea text = new JTextArea();
            text.setEditable(false); text.setLineWrap(true); text.setWrapStyleWord(true);
            text.setFont(swingFont(false, 17)); text.setForeground(INK);
            text.setBackground(new Color(0xFA, 0xF6, 0xEC)); text.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
            StringBuilder sb = new StringBuilder();
            if (error != null) {
                sb.append("无法获取更新清单\n\n").append(error.getMessage() == null ? error.toString() : error.getMessage()).append("\n\n");
                sb.append("更新源：").append(updateUrl).append("\n\n");
                sb.append("说明：单机与联机功能完全不受影响，可继续启动游戏。\n");
                sb.append("默认更新源为 GitHub 仓库 shengtsxk/mj 的 update/update.json，\n");
                sb.append("无法连接时请检查网络，或在「设置 → 更新源地址」改为可用镜像。\n");
                info.setText("更新源未就绪 • 仍可离线游玩");
            } else {
                sb.append(m.title).append("\n");
                sb.append("版本：").append(m.version).append("   当前：v").append(installedVersion).append("\n");
                sb.append(HotUpdater.describePlan(home, m, plan)).append("\n\n");
                if (!m.notes.isEmpty()) {
                    sb.append("【更新内容】\n");
                    for (String n : m.notes) sb.append("  • ").append(n).append("\n");
                    sb.append("\n");
                }
                if (!plan.isEmpty()) {
                    sb.append("【本次增量文件】\n");
                    for (HotUpdater.UpdateFile f : plan) {
                        sb.append("  • ").append(f.path).append("  ").append(HotUpdater.humanSize(f.size)).append("\n");
                    }
                    sb.append("\n");
                    sb.append("热更新只下载有变化的文件，逐个校验 SHA-256，\n旧文件自动备份到 .updates/backup/，写入失败会整体回滚。\n");
                }
                info.setText(plan.isEmpty() ? "当前已是最新版本 v" + installedVersion : "发现新版本 v" + m.version + " • 增量热更新");
            }
            text.setText(sb.toString());
            text.setCaretPosition(0);
            text.setFocusable(false);
            text.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
            JScrollPane tsp = new JScrollPane(text);
            tsp.setBorder(BorderFactory.createLineBorder(new Color(60, 70, 68, 80)));
            root.add(tsp, java.awt.BorderLayout.CENTER);

            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 10, 0)); foot.setOpaque(false);
            final JProgressBar bar = new JProgressBar(0, 1000);
            bar.setPreferredSize(new Dimension(330, 8));
            bar.setForeground(VERMILION); bar.setBackground(new Color(40, 46, 45, 36)); bar.setBorderPainted(false);
            bar.setVisible(false);
            foot.add(bar);
            if (error == null && plan != null && !plan.isEmpty()) {
                final InkButton doUpdate = new InkButton("立 即 热 更 新", body(20), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
                doUpdate.setPreferredSize(new Dimension(164, 46));
                doUpdate.addActionListener(e -> {
                    doUpdate.setEnabled(false);
                    bar.setVisible(true);
                    doUpdateUpdate(dlg, m, plan, bar, info, doUpdate);
                });
                foot.add(doUpdate);
            }
            InkButton later = new InkButton("关 闭", body(18), PAPER, INK, true);
            later.setPreferredSize(new Dimension(92, 46));
            later.addActionListener(e -> dlg.dispose());
            foot.add(later);
            root.add(foot, java.awt.BorderLayout.SOUTH);
            dlg.setContentPane(root);
            dlg.setVisible(true);
        }

        void doUpdateUpdate(final JDialog dlg, final HotUpdater.Manifest m, final List<HotUpdater.UpdateFile> plan,
                            final JProgressBar bar, final JLabel info, final InkButton button) {
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        HotUpdater.ApplyResult r = HotUpdater.apply(home, updateUrl, m, plan, new HotUpdater.Progress() {
                            @Override public void report(final String phase, final float fraction, final String message) {
                                SwingUtilities.invokeLater(new Runnable() {
                                    @Override public void run() {
                                        bar.setValue(Math.max(0, Math.min(1000, Math.round(fraction * 1000))));
                                        info.setText(phase + " • " + message);
                                    }
                                });
                                setStatus("热更新中 • " + phase + " • " + message, fraction);
                            }
                        });
                        installedVersion = HotUpdater.installedVersion(home);
                        refreshNewsFromDisk();
                        final String done = "热更新完成 • v" + m.version + " • 已应用 " + r.applied + " 个文件（"
                                + HotUpdater.humanSize(r.bytes) + "）" + (r.saved > 0 ? "，增量节省 " + HotUpdater.humanSize(r.saved) : "")
                                + (r.pendingLauncher ? " • 启动器已下载，重启启动器后生效" : (r.restartNeeded.isEmpty() ? " • 全部即时生效" : " • 重启游戏后生效"));
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                bar.setValue(1000);
                                info.setForeground(CELADON);
                                info.setText(done);
                                button.setEnabled(false);
                                button.setText("已 完 成");
                                sourceLabel.setText("更新源  " + updateUrl);
                                updateVersionBadge();
                                setStatus(done, -1f);
                                bg.repaint();
                                if (r.pendingLauncher) {
                                    int ans = JOptionPane.showConfirmDialog(dlg, "新版本已下载完成，启动器自身已更新。\n是否立即重启启动器使新版本生效？", "云昭·曦月 • 热更新完成", JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
                                    if (ans == JOptionPane.YES_OPTION) { dlg.dispose(); restartWithPendingUpdate(); }
                                }
                            }
                        });
                    } catch (final Exception e) {
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                info.setForeground(VERMILION);
                                info.setText("热更新失败，已回滚：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
                                button.setEnabled(true);
                                setStatus("热更新失败，旧文件已恢复", -1f);
                            }
                        });
                    }
                }
            }, "InkHotUpdate");
            t.setDaemon(true); t.start();
        }

        // ------------------------------------------------------------ 1.9.1: 自动检查更新 / 账号管理 / 好友面板
        void scheduleStartupTasks() {
            javax.swing.Timer t = new javax.swing.Timer(1100, new java.awt.event.ActionListener() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                    ((javax.swing.Timer) e.getSource()).stop();
                    if (autoUpdate) autoCheckUpdate();
                }
            });
            t.setRepeats(false);
            t.start();
        }

        /** 每次启动自动检查更新：发现新版本即后台下载并热更新；启动器自身更新则自动重启完成替换。 */
        void autoCheckUpdate() {
            if (autoUpdateRunning) return;
            autoUpdateRunning = true;
            if (HotUpdater.hasPendingLauncher(home)) {
                setStatus("已下载新版本 • 正在重启启动器完成更新…", 0.9f);
                SwingUtilities.invokeLater(new Runnable() { @Override public void run() { restartWithPendingUpdate(); } });
                return;
            }
            setStatus("每次启动自动检查更新 • 正在连接更新源…", 0.0f);
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        String json = HotUpdater.fetchText(updateUrl);
                        final HotUpdater.Manifest m = HotUpdater.parseManifest(json);
                        final List<HotUpdater.UpdateFile> plan = HotUpdater.plan(home, m);
                        if (plan.isEmpty()) {
                            installedVersion = HotUpdater.installedVersion(home);
                            autoUpdateRunning = false;
                            SwingUtilities.invokeLater(new Runnable() {
                                @Override public void run() {
                                    updateVersionBadge();
                                    setStatus("已自动检查更新 • 当前已是最新版本 v" + m.version, -1f);
                                    if (bg != null) bg.repaint();
                                }
                            });
                            return;
                        }
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() { setStatus("发现新版本 v" + m.version + " • 正在自动热更新…", 0.02f); }
                        });
                        final HotUpdater.ApplyResult r = HotUpdater.apply(home, updateUrl, m, plan, new HotUpdater.Progress() {
                            @Override public void report(String phase, float fraction, String message) {
                                setStatus("自动热更新 • " + phase + " • " + message, fraction);
                            }
                        });
                        installedVersion = HotUpdater.installedVersion(home);
                        refreshNewsFromDisk();
                        autoUpdateRunning = false;
                        final String done = "已自动更新到 v" + m.version + " • 应用 " + r.applied + " 个文件（" + HotUpdater.humanSize(r.bytes) + "）"
                                + (r.saved > 0 ? " • 增量节省 " + HotUpdater.humanSize(r.saved) : "");
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                updateVersionBadge();
                                if (bg != null) bg.repaint();
                                if (r.pendingLauncher) {
                                    setStatus(done + " • 重启启动器后生效", 1f);
                                    int ans = JOptionPane.showConfirmDialog(LauncherFrame.this,
                                            done + "\n\n启动器自身已更新，需要重启启动器才能生效。\n是否现在立即重启启动器？",
                                            "云昭·曦月 • 自动更新完成", JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
                                    if (ans == JOptionPane.YES_OPTION) restartWithPendingUpdate();
                                    else setStatus(done + " • 关闭并重新打开启动器会自动完成更新", -1f);
                                } else {
                                    setStatus(done + " • 已即时生效", 1f);
                                    JOptionPane.showMessageDialog(LauncherFrame.this,
                                            done + "\n\n本次更新已完成并即时生效，可直接启动游戏。",
                                            "云昭·曦月 • 自动更新完成", JOptionPane.INFORMATION_MESSAGE);
                                }
                            }
                        });
                    } catch (final Exception e) {
                        autoUpdateRunning = false;
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                setStatus("自动检查更新未完成（离线可正常游玩）• 可点「检查更新」重试", -1f);
                            }
                        });
                    }
                }
            }, "InkAutoUpdate");
            t.setDaemon(true); t.start();
        }

        static String psQuote(String x) { return "'" + (x == null ? "" : x.replace("'", "''")) + "'"; }
        static String shQuote(String x) { return "'" + (x == null ? "" : x.replace("'", "'\\''")) + "'"; }

        /** 启动独立助手脚本：等待当前启动器退出 → 用 pending 中的新 InkLauncher.jar 覆盖 → 重新启动启动器。 */
        void restartWithPendingUpdate() {
            if (!HotUpdater.hasPendingLauncher(home)) {
                setStatus("未发现已下载的新版启动器，请重新打开启动器或点「检查更新」", -1f);
                return;
            }
            if (gameProc != null && gameProc.isAlive()) {
                JOptionPane.showMessageDialog(this, "游戏正在运行，请先关闭游戏再重启启动器完成更新。\n新版本已下载，下次打开启动器会自动完成更新。", "云昭·曦月启动器", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            if (!new File(home, "InkLauncher.jar").isFile()) {
                JOptionPane.showMessageDialog(this, "新版本已下载，当前不是从 InkLauncher.jar 启动，请重新打开启动器完成更新。", "云昭·曦月启动器", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            try {
                String pid = java.lang.management.ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
                String javaBin = javaExe();
                File upd = new File(home, ".updates"); if (!upd.exists()) upd.mkdirs();
                String token = Long.toHexString(System.currentTimeMillis());
                if (isWindows()) {
                    File ps = new File(upd, "apply-pending-" + token + ".ps1");
                    String content = "$ErrorActionPreference = 'SilentlyContinue'\r\n"
                            + "Wait-Process -Id " + pid + " -Timeout 60 -ErrorAction SilentlyContinue\r\n"
                            + "Start-Sleep -Milliseconds 700\r\n"
                            + "$homeDir = " + psQuote(home.getAbsolutePath()) + "\r\n"
                            + "$pending = Join-Path $homeDir '.updates\\pending\\InkLauncher.jar'\r\n"
                            + "$target = Join-Path $homeDir 'InkLauncher.jar'\r\n"
                            + "if (Test-Path -LiteralPath $pending) {\r\n"
                            + "  Copy-Item -LiteralPath $pending -Destination $target -Force\r\n"
                            + "  Remove-Item -LiteralPath $pending -Force -ErrorAction SilentlyContinue\r\n"
                            + "  Set-Location -LiteralPath $homeDir\r\n"
                            + "  $j = " + psQuote(javaBin) + "\r\n"
                            + "  Start-Process -FilePath $j -ArgumentList @('-Dfile.encoding=UTF-8', ('-Dinkrealm.launcher.home=' + $homeDir), '-jar', $target) -WorkingDirectory $homeDir\r\n"
                            + "}\r\n";
                    // UTF-8 with BOM，确保中文目录在 Windows PowerShell 5 中正确读取。
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(ps);
                    try {
                        fos.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
                        fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    } finally { fos.close(); }
                    new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-File", ps.getAbsolutePath())
                            .directory(home).start();
                } else {
                    File sh = new File(upd, "apply-pending-" + token + ".sh");
                    String content = "#!/bin/sh\n"
                            + "while kill -0 " + pid + " 2>/dev/null; do sleep 0.3; done\n"
                            + "sleep 0.5\n"
                            + "if [ -f " + shQuote(new File(upd, "pending/InkLauncher.jar").getAbsolutePath()) + " ]; then\n"
                            + "  mv -f " + shQuote(new File(upd, "pending/InkLauncher.jar").getAbsolutePath()) + " " + shQuote(new File(home, "InkLauncher.jar").getAbsolutePath()) + "\n"
                            + "  cd " + shQuote(home.getAbsolutePath()) + " || exit 1\n"
                            + "  nohup " + shQuote(javaBin) + " -Dfile.encoding=UTF-8 " + shQuote("-Dinkrealm.launcher.home=" + home.getAbsolutePath()) + " -jar InkLauncher.jar >/dev/null 2>&1 &\n"
                            + "fi\n";
                    HotUpdater.writeText(sh, content);
                    try { sh.setExecutable(true, false); } catch (Throwable ignored) {}
                    new ProcessBuilder("/bin/sh", sh.getAbsolutePath()).directory(home).start();
                }
                System.exit(0);
            } catch (Exception e) {
                setStatus("自动重启失败，请手动重新打开启动器完成更新", -1f);
                JOptionPane.showMessageDialog(this, "无法自动重启启动器：" + e.getMessage() + "\n\n新版本已下载，请关闭后重新打开启动器完成更新。", "云昭·曦月启动器", JOptionPane.WARNING_MESSAGE);
            }
        }

        // ------------------------------------------------------------ 好友中枢会话与心跳
        String effectiveMasterUrl() {
            String u = masterUrl == null ? "" : masterUrl.trim();
            if (u.isEmpty()) {
                try {
                    File sf = new File(home, "config/settings.json");
                    if (sf.exists()) {
                        Map<String, Object> sm = MiniJson.obj(MiniJson.parse(HotUpdater.readText(sf)));
                        String lobby = MiniJson.str(sm.get("lastLobby"), "");
                        if (!lobby.trim().isEmpty()) u = lobby.trim();
                    }
                } catch (Throwable ignored) {}
            }
            if (u.isEmpty()) u = "http://127.0.0.1:8790";
            return MasterClient.normalizeBase(u);
        }

        File masterSessionFile() { return new File(home, "config/friends.json"); }

        void loadMasterSession() {
            try {
                File f = masterSessionFile();
                if (!f.exists()) return;
                Map<String, Object> m = MiniJson.obj(MiniJson.parse(HotUpdater.readText(f)));
                String server = MiniJson.str(m.get("server"), "");
                if (!server.trim().isEmpty() && (masterUrl == null || masterUrl.trim().isEmpty())) masterUrl = server;
                String u = MiniJson.str(m.get("user"), "");
                String tk = MiniJson.str(m.get("token"), "");
                if (loggedIn && !tk.isEmpty() && !u.isEmpty() && u.equalsIgnoreCase(currentUser)) {
                    masterUser = u; masterToken = tk; masterSyncError = "";
                }
            } catch (Throwable ignored) {}
        }

        void saveMasterSession() {
            try {
                Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
                m.put("server", effectiveMasterUrl());
                m.put("user", masterToken.isEmpty() ? "" : masterUser);
                m.put("token", masterToken);
                HotUpdater.writeText(masterSessionFile(), MiniJson.stringify(m));
            } catch (Throwable ignored) {}
        }

        void startHeartbeat() {
            if (heartbeatStarted) return;
            heartbeatStarted = true;
            heartbeatTimer = new javax.swing.Timer(20000, new java.awt.event.ActionListener() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { sendPresenceAsync(); }
            });
            heartbeatTimer.setRepeats(true);
            heartbeatTimer.start();
            sendPresenceAsync();
        }

        void sendPresenceAsync() {
            if (!loggedIn || currentUser == null || currentUser.isEmpty() || masterToken == null || masterToken.isEmpty()) return;
            final String server = effectiveMasterUrl();
            final String token = masterToken;
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    boolean gameOn = gameProc != null && gameProc.isAlive();
                    MasterClient.Result r = MasterClient.presence(server, token, gameOn ? "游戏中" : "在线", gameOn ? "游戏内" : "启动器");
                    if (!r.ok && (r.error.contains("登录") || r.error.contains("过期") || r.error.contains("401") || r.error.contains("未授权"))) {
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                if (token.equals(masterToken)) { masterToken = ""; masterUser = ""; saveMasterSession(); }
                            }
                        });
                    }
                }
            }, "InkPresence");
            t.setDaemon(true); t.start();
        }

        /** 本地登录/注册成功后，用同一昵称与密码在中枢自动登录或开户，供好友面板使用（失败不影响本地登录）。 */
        void syncMasterAsync(final String user, final String pass) {
            if (user == null || user.isEmpty() || pass == null) return;
            final String server = effectiveMasterUrl();
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    final MasterClient.AuthResult r = MasterClient.loginOrRegister(server, user, pass);
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override public void run() {
                            if (!loggedIn || currentUser == null || !currentUser.equals(user)) return;
                            if (r.ok) {
                                masterUrl = server; masterUser = r.user; masterToken = r.token; masterSyncError = "";
                                saveMasterSession();
                                sendPresenceAsync();
                            } else {
                                masterToken = ""; masterUser = ""; masterSyncError = r.error;
                                saveMasterSession();
                            }
                        }
                    });
                }
            }, "InkMasterSync");
            t.setDaemon(true); t.start();
        }

        // ------------------------------------------------------------ 账号管理面板
        static String fmtTime(long ms) {
            if (ms <= 0) return "—";
            try { return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).format(new java.util.Date(ms)); } catch (Throwable ignored) { return "—"; }
        }

        JButton linkButton(String text, Color color, java.awt.event.ActionListener l) {
            JButton b = new JButton(text);
            b.setFont(swingFont(false, 14));
            b.setForeground(color);
            b.setContentAreaFilled(false);
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setOpaque(false);
            b.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            b.setMargin(new java.awt.Insets(2, 4, 2, 4));
            b.addActionListener(l);
            return b;
        }

        void showAccountDialog() {
            final JDialog dlg = new JDialog(this, "云昭·曦月 • 账号管理", true);
            dlg.setSize(860, 590);
            dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 10), 20, 24, 16, 24);
            JPanel head = new JPanel(new java.awt.BorderLayout()); head.setOpaque(false);
            JLabel title = new JLabel("账 号 管 理"); title.setFont(swingFont(true, 32)); title.setForeground(INK);
            JLabel sub = new JLabel("查看本机全部账号、修改密码、注销账号；账号仅保存在本机 config/accounts.json");
            sub.setFont(swingFont(false, 14)); sub.setForeground(MUTED);
            head.add(title, java.awt.BorderLayout.NORTH); head.add(sub, java.awt.BorderLayout.SOUTH);
            root.add(head, java.awt.BorderLayout.NORTH);

            final DefaultListModel<String> model = new DefaultListModel<String>();
            final JList<String> list = new JList<String>(model);
            list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            list.setFont(swingFont(false, 16)); list.setForeground(INK); list.setBackground(new Color(0xFC, 0xF9, 0xF1));
            list.setFixedCellHeight(38);
            list.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
            JScrollPane sp = new JScrollPane(list);
            sp.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(60, 70, 68, 70)), BorderFactory.createEmptyBorder(0, 0, 0, 0)));

            final JPanel left = new JPanel(new java.awt.BorderLayout(0, 8)); left.setOpaque(false);
            JLabel lt = new JLabel("本 机 账 号"); lt.setFont(swingFont(true, 20)); lt.setForeground(INK); left.add(lt, java.awt.BorderLayout.NORTH);
            left.add(sp, java.awt.BorderLayout.CENTER);
            final JLabel countLbl = new JLabel(""); countLbl.setFont(swingFont(false, 13)); countLbl.setForeground(MUTED);
            left.add(countLbl, java.awt.BorderLayout.SOUTH);
            left.setPreferredSize(new Dimension(320, 440));

            final JPanel right = paperPanel(new java.awt.BorderLayout(0, 10), 16, 18, 16, 18);
            right.setBackground(new Color(0xFA, 0xF6, 0xEC));
            right.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(60, 70, 68, 70)), BorderFactory.createEmptyBorder(16, 18, 16, 18)));
            final JLabel dName = new JLabel("请选择一个账号"); dName.setFont(swingFont(true, 26)); dName.setForeground(INK);
            final JLabel dMeta = new JLabel(" "); dMeta.setFont(swingFont(false, 14)); dMeta.setForeground(INK_SOFT);
            right.add(dName, java.awt.BorderLayout.NORTH);
            right.add(dMeta, java.awt.BorderLayout.CENTER);

            final InkButton useBtn = new InkButton("使 用 此 账 号", body(18), CELADON, new Color(0xFA, 0xF3, 0xE6), false);
            final InkButton pwdBtn = new InkButton("修 改 密 码", body(18), PAPER, INK, true);
            final InkButton outBtn = new InkButton("退 出 当 前 账 号", body(18), INK, new Color(0xFA, 0xF3, 0xE6), false);
            final InkButton delBtn = new InkButton("注 销 账 号", body(18), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            JPanel actions = new JPanel(new java.awt.GridLayout(2, 2, 12, 10)); actions.setOpaque(false);
            actions.setPreferredSize(new Dimension(380, 98));
            actions.add(useBtn); actions.add(pwdBtn); actions.add(outBtn); actions.add(delBtn);
            right.add(actions, java.awt.BorderLayout.SOUTH);

            JPanel center = new JPanel(new java.awt.BorderLayout(16, 0)); center.setOpaque(false);
            center.add(left, java.awt.BorderLayout.WEST);
            center.add(right, java.awt.BorderLayout.CENTER);
            root.add(center, java.awt.BorderLayout.CENTER);

            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0)); foot.setOpaque(false);
            InkButton close = new InkButton("关 闭", body(18), PAPER, INK, true);
            close.setPreferredSize(new Dimension(104, 42));
            close.addActionListener(e -> dlg.dispose());
            foot.add(close);
            root.add(foot, java.awt.BorderLayout.SOUTH);

            final List<LauncherAuth.AccountInfo> accounts = new ArrayList<LauncherAuth.AccountInfo>();
            final Runnable[] refreshRef = new Runnable[1];
            final Runnable updateDetail = new Runnable() {
                @Override public void run() {
                    int i = list.getSelectedIndex();
                    LauncherAuth.AccountInfo a = (i >= 0 && i < accounts.size()) ? accounts.get(i) : null;
                    boolean has = a != null;
                    useBtn.setEnabled(has); pwdBtn.setEnabled(has); delBtn.setEnabled(has);
                    if (!has) {
                        dName.setText("请选择一个账号");
                        dMeta.setText("<html>本机还没有账号，请先注册。</html>");
                        return;
                    }
                    dName.setText(a.name + (a.current ? "   · 当前登录" : ""));
                    String st = a.current ? "当前正在使用此账号" : (loggedIn ? "未登录（点击左侧按钮切换）" : "未登录（点击左侧按钮填入登录框）");
                    String rem = a.remember ? "已开启自动登录，本机保存有登录令牌" : "未开启自动登录";
                    dMeta.setText("<html><body style='width:330px'>"
                            + "状态：" + st + "<br>自动登录：" + rem + "<br>创建时间：" + fmtTime(a.created) + "<br>最近记住：" + fmtTime(a.tokenIssuedAt)
                            + "<br><br><span style='color:#7a7f7b'>提示：修改密码或注销账号都需要验证当前密码；修改密码后需重新登录以更新自动登录令牌。<br>好友面板与本地账号共用同一昵称和密码，登录启动器时会自动同步到山河中枢（若已配置中枢地址）。</span>"
                            + "</body></html>");
                }
            };
            refreshRef[0] = new Runnable() {
                @Override public void run() {
                    accounts.clear();
                    accounts.addAll(LauncherAuth.listAccounts(home, loggedIn ? currentUser : ""));
                    String keep = null;
                    int sel = list.getSelectedIndex();
                    if (sel >= 0 && sel < model.size()) keep = model.get(sel);
                    model.clear();
                    int select = 0;
                    for (int i = 0; i < accounts.size(); i++) {
                        LauncherAuth.AccountInfo a = accounts.get(i);
                        String line = (a.current ? "● " : "○ ") + a.name + (a.current ? "    当前登录" : "") + (a.remember ? "    已记住" : "");
                        model.addElement(line);
                        if (a.current) select = i;
                        if (keep != null && a.name.equals(keep)) select = i;
                    }
                    countLbl.setText("共 " + accounts.size() + " 个本机账号" + (accounts.isEmpty() ? "" : " · 点击选择"));
                    if (!accounts.isEmpty()) list.setSelectedIndex(select);
                    updateDetail.run();
                    outBtn.setEnabled(loggedIn);
                }
            };
            list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) updateDetail.run(); });
            refreshRef[0].run();

            useBtn.addActionListener(e -> {
                int i = list.getSelectedIndex();
                if (i < 0 || i >= accounts.size()) return;
                final String target = accounts.get(i).name;
                dlg.dispose();
                if (!loggedIn) {
                    if (loginUserField != null) loginUserField.setText(target);
                    if (loginPassField != null) { loginPassField.setText(""); loginPassField.requestFocusInWindow(); }
                    if (loginStatus != null) { loginStatus.setForeground(MUTED); loginStatus.setText("已填入账号「" + target + "」，请输入密码登录"); }
                } else if (target.equalsIgnoreCase(currentUser)) {
                    setStatus("当前已登录「" + currentUser + "」", -1f);
                } else {
                    if (JOptionPane.showConfirmDialog(LauncherFrame.this, "切换账号会先退出当前账号「" + currentUser + "」。\n是否切换到「" + target + "」？", "云昭·曦月 • 切换账号", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                        switchToAccount(target);
                    }
                }
            });
            pwdBtn.addActionListener(e -> {
                int i = list.getSelectedIndex();
                if (i < 0 || i >= accounts.size()) return;
                LauncherAuth.AccountInfo a = accounts.get(i);
                promptChangePassword(a.name, a.current, refreshRef[0]);
            });
            delBtn.addActionListener(e -> {
                int i = list.getSelectedIndex();
                if (i < 0 || i >= accounts.size()) return;
                LauncherAuth.AccountInfo a = accounts.get(i);
                if (a.current && gameProc != null && gameProc.isAlive()) {
                    JOptionPane.showMessageDialog(dlg, "游戏正在运行，请先关闭游戏再注销当前账号。", "云昭·曦月 • 账号管理", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
                promptDeleteAccount(a.name, a.current, dlg, refreshRef[0]);
            });
            outBtn.addActionListener(e -> { dlg.dispose(); switchAccount(); });
            outBtn.setEnabled(loggedIn);

            dlg.setContentPane(root);
            dlg.setVisible(true);
        }

        void promptChangePassword(final String name, final boolean isCurrent, final Runnable after) {
            final JDialog dlg = new JDialog(this, "修改密码 • " + name, true);
            dlg.setSize(500, 420); dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 10), 20, 24, 16, 24);
            JLabel title = new JLabel("修 改 密 码"); title.setFont(swingFont(true, 28)); title.setForeground(INK);
            JLabel sub = new JLabel("账号：" + name + " · 修改后旧密码立即失效");
            sub.setFont(swingFont(false, 14)); sub.setForeground(MUTED);
            JPanel north = new JPanel(new java.awt.GridLayout(2, 1, 0, 3)); north.setOpaque(false); north.add(title); north.add(sub);
            root.add(north, java.awt.BorderLayout.NORTH);
            JPanel form = new JPanel(new java.awt.GridBagLayout()); form.setOpaque(false);
            java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
            gc.insets = new java.awt.Insets(6, 0, 6, 10); gc.anchor = java.awt.GridBagConstraints.WEST;
            final JPasswordField oldF = new JPasswordField(18), newF = new JPasswordField(18), cfmF = new JPasswordField(18);
            for (JPasswordField f : new JPasswordField[]{oldF, newF, cfmF}) { f.setFont(swingFont(false, 16)); f.setPreferredSize(new Dimension(300, 36)); }
            gc.gridx = 0; gc.gridy = 0; form.add(paperLabel("原密码"), gc); gc.gridx = 1; form.add(oldF, gc);
            gc.gridx = 0; gc.gridy = 1; form.add(paperLabel("新密码"), gc); gc.gridx = 1; form.add(newF, gc);
            gc.gridx = 0; gc.gridy = 2; form.add(paperLabel("确认新密码"), gc); gc.gridx = 1; form.add(cfmF, gc);
            gc.gridx = 0; gc.gridy = 3; gc.gridwidth = 2;
            final JLabel hint = new JLabel("新密码至少 4 位，不能与原密码相同。");
            hint.setFont(swingFont(false, 14)); hint.setForeground(MUTED); form.add(hint, gc);
            root.add(form, java.awt.BorderLayout.CENTER);
            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0)); foot.setOpaque(false);
            InkButton save = new InkButton("确 认 修 改", body(18), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            save.setPreferredSize(new Dimension(150, 42));
            InkButton cancel = new InkButton("取 消", body(18), PAPER, INK, true);
            cancel.setPreferredSize(new Dimension(92, 42));
            cancel.addActionListener(e -> dlg.dispose());
            save.addActionListener(e -> {
                String oldP = new String(oldF.getPassword()), newP = new String(newF.getPassword()), cfm = new String(cfmF.getPassword());
                if (newP.length() < 4) { hint.setForeground(VERMILION); hint.setText("新密码至少 4 位"); return; }
                if (!newP.equals(cfm)) { hint.setForeground(VERMILION); hint.setText("两次输入的新密码不一致"); return; }
                if (newP.equals(oldP)) { hint.setForeground(VERMILION); hint.setText("新密码不能与原密码相同"); return; }
                LauncherAuth.Result r = LauncherAuth.changePassword(home, name, oldP, newP);
                if (!r.ok) { hint.setForeground(VERMILION); hint.setText(r.message == null ? "修改失败" : r.message); return; }
                if (isCurrent && loggedIn && name.equalsIgnoreCase(currentUser)) {
                    if (rememberLogin) {
                        launcherToken = LauncherAuth.issueToken(home, currentUser);
                        LauncherAuth.writeSession(home, currentUser, true, launcherToken);
                    } else {
                        launcherToken = null;
                    }
                }
                dlg.dispose();
                JOptionPane.showMessageDialog(LauncherFrame.this, "「" + name + "」密码已修改成功。" + (rememberLogin ? "\n已重新保存本机自动登录。" : ""), "云昭·曦月 • 修改密码", JOptionPane.INFORMATION_MESSAGE);
                if (after != null) after.run();
            });
            foot.add(save); foot.add(cancel);
            root.add(foot, java.awt.BorderLayout.SOUTH);
            dlg.setContentPane(root);
            dlg.getRootPane().setDefaultButton(save);
            dlg.setVisible(true);
        }

        void promptDeleteAccount(final String name, final boolean isCurrent, final JDialog parent, final Runnable after) {
            final JDialog dlg = new JDialog(this, "注销账号 • " + name, true);
            dlg.setSize(480, 300); dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 10), 20, 24, 16, 24);
            JLabel title = new JLabel("注 销 账 号"); title.setFont(swingFont(true, 28)); title.setForeground(VERMILION);
            root.add(title, java.awt.BorderLayout.NORTH);
            JPanel body = new JPanel(new java.awt.BorderLayout(0, 10)); body.setOpaque(false);
            JLabel warn = new JLabel("<html>即将注销本机账号「" + name + "」。<br>此操作不可恢复，仅删除本机登录账号，不影响游戏存档与服务器数据。<br>请输入该账号密码以确认：</html>");
            warn.setFont(swingFont(false, 15)); warn.setForeground(INK_SOFT);
            body.add(warn, java.awt.BorderLayout.NORTH);
            final JPasswordField passF = new JPasswordField(18); passF.setFont(swingFont(false, 16)); passF.setPreferredSize(new Dimension(300, 36));
            body.add(passF, java.awt.BorderLayout.CENTER);
            root.add(body, java.awt.BorderLayout.CENTER);
            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0)); foot.setOpaque(false);
            InkButton del = new InkButton("确 认 注 销", body(18), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            del.setPreferredSize(new Dimension(150, 42));
            InkButton cancel = new InkButton("取 消", body(18), PAPER, INK, true);
            cancel.setPreferredSize(new Dimension(92, 42));
            cancel.addActionListener(e -> dlg.dispose());
            del.addActionListener(e -> {
                String pass = new String(passF.getPassword());
                LauncherAuth.Result r = LauncherAuth.deleteAccount(home, name, pass);
                if (!r.ok) {
                    JOptionPane.showMessageDialog(dlg, r.message == null ? "注销失败" : r.message, "云昭·曦月 • 注销账号", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                dlg.dispose();
                if (isCurrent) {
                    if (parent != null) parent.dispose();
                    loggedIn = false; currentUser = ""; launcherToken = null;
                    masterToken = ""; masterUser = ""; masterSyncError = ""; saveMasterSession();
                    showLogin();
                    if (loginStatus != null) { loginStatus.setForeground(CELADON); loginStatus.setText("账号「" + name + "」已注销，请注册新账号或登录其他账号"); }
                } else {
                    JOptionPane.showMessageDialog(LauncherFrame.this, "账号「" + name + "」已注销。", "云昭·曦月 • 注销账号", JOptionPane.INFORMATION_MESSAGE);
                    if (after != null) after.run();
                }
            });
            foot.add(del); foot.add(cancel);
            root.add(foot, java.awt.BorderLayout.SOUTH);
            dlg.setContentPane(root);
            dlg.setVisible(true);
        }

        void switchToAccount(String target) {
            if (gameProc != null && gameProc.isAlive()) {
                JOptionPane.showMessageDialog(this, "游戏正在运行，请先关闭游戏再切换账号。", "云昭·曦月启动器", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            String prev = currentUser;
            if (currentUser != null && !currentUser.isEmpty()) LauncherAuth.revokeToken(home, currentUser);
            LauncherAuth.clearSession(home);
            loggedIn = false; currentUser = ""; launcherToken = null;
            masterToken = ""; masterUser = ""; masterSyncError = ""; saveMasterSession();
            showLogin();
            if (loginStatus != null) { loginStatus.setForeground(MUTED); loginStatus.setText("已退出 " + prev + "，请输入「" + target + "」的密码登录"); }
            if (loginUserField != null) loginUserField.setText(target);
            if (loginPassField != null) { loginPassField.setText(""); loginPassField.requestFocusInWindow(); }
        }

        // ------------------------------------------------------------ 好友面板（山河中枢）
        class FriendsDialogController {
            final JDialog dlg;
            final JTextField serverField, addField;
            final JPasswordField passField;
            final JLabel stateLabel, friendsTitle, onlineTitle, loginHint;
            final JPanel loginBar, friendsRows, onlineRows;
            javax.swing.Timer timer;
            boolean busy = false;
            List<MasterClient.Friend> lastFriends = new ArrayList<MasterClient.Friend>();
            List<MasterClient.OnlinePlayer> lastOnline = new ArrayList<MasterClient.OnlinePlayer>();

            FriendsDialogController() {
                dlg = new JDialog(LauncherFrame.this, "云昭·曦月 • 好友面板", true);
                dlg.setSize(920, 650);
                dlg.setLocationRelativeTo(LauncherFrame.this);
                JPanel root = paperPanel(new java.awt.BorderLayout(0, 10), 18, 24, 14, 24);

                JPanel north = new JPanel(new java.awt.BorderLayout(0, 8)); north.setOpaque(false);
                JPanel titles = new JPanel(new java.awt.BorderLayout()); titles.setOpaque(false);
                JLabel title = new JLabel("好 友 面 板"); title.setFont(swingFont(true, 32)); title.setForeground(INK);
                stateLabel = new JLabel("准备连接山河中枢…"); stateLabel.setFont(swingFont(false, 14)); stateLabel.setForeground(MUTED);
                stateLabel.setHorizontalAlignment(JLabel.RIGHT);
                titles.add(title, java.awt.BorderLayout.WEST);
                titles.add(stateLabel, java.awt.BorderLayout.CENTER);
                JLabel sub = new JLabel("当前账号：" + currentUser + "  ·  连接山河中枢查看好友在线状态、在线旅人，添加或删除好友；游戏内按 O 或点右上角「友」打开房间好友面板");
                sub.setFont(swingFont(false, 14)); sub.setForeground(MUTED);
                titles.add(sub, java.awt.BorderLayout.SOUTH);
                north.add(titles, java.awt.BorderLayout.NORTH);

                JPanel bar = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 2)); bar.setOpaque(false);
                JLabel sl = new JLabel("中枢地址"); sl.setFont(swingFont(false, 15)); sl.setForeground(INK_SOFT);
                serverField = paperField(effectiveMasterUrl(), 260);
                bar.add(sl); bar.add(serverField);
                InkButton refreshBtn = new InkButton("刷 新", body(15), PAPER, INK, true);
                refreshBtn.setPreferredSize(new Dimension(84, 34));
                refreshBtn.addActionListener(e -> refresh(true));
                bar.add(refreshBtn);
                loginBar = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 2)); loginBar.setOpaque(false);
                passField = new JPasswordField(12); passField.setFont(swingFont(false, 15)); passField.setPreferredSize(new Dimension(150, 34));
                InkButton syncBtn = new InkButton("登录 / 同步好友中枢", body(15), CELADON, new Color(0xFA, 0xF3, 0xE6), false);
                syncBtn.setPreferredSize(new Dimension(190, 34));
                syncBtn.addActionListener(e -> doMasterLogin());
                loginHint = new JLabel(masterSyncError == null || masterSyncError.isEmpty() ? "输入本机账号密码即可同步好友" : masterSyncError);
                loginHint.setFont(swingFont(false, 13)); loginHint.setForeground(VERMILION);
                loginBar.add(passField); loginBar.add(syncBtn); loginBar.add(loginHint);
                bar.add(loginBar);
                north.add(bar, java.awt.BorderLayout.SOUTH);
                root.add(north, java.awt.BorderLayout.NORTH);

                JPanel center = new JPanel(new java.awt.GridLayout(1, 2, 16, 0)); center.setOpaque(false);
                // left card: friends
                JPanel lc = new JPanel(new java.awt.BorderLayout(0, 6)); lc.setOpaque(false);
                JPanel lh = paperPanel(new java.awt.BorderLayout(), 10, 14, 10, 14);
                friendsTitle = new JLabel("我的好友（0）"); friendsTitle.setFont(swingFont(true, 19)); friendsTitle.setForeground(INK);
                lh.add(friendsTitle, java.awt.BorderLayout.WEST);
                lc.add(lh, java.awt.BorderLayout.NORTH);
                friendsRows = new JPanel(); friendsRows.setLayout(new javax.swing.BoxLayout(friendsRows, javax.swing.BoxLayout.Y_AXIS)); friendsRows.setOpaque(false);
                JScrollPane lsp = new JScrollPane(friendsRows);
                lsp.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(60, 70, 68, 70)), BorderFactory.createEmptyBorder(0, 0, 0, 0)));
                lc.add(lsp, java.awt.BorderLayout.CENTER);
                center.add(lc);
                // right card: online players + add friend
                JPanel rc = new JPanel(new java.awt.BorderLayout(0, 6)); rc.setOpaque(false);
                JPanel rh = paperPanel(new java.awt.BorderLayout(), 10, 14, 10, 14);
                onlineTitle = new JLabel("在线旅人（0）"); onlineTitle.setFont(swingFont(true, 19)); onlineTitle.setForeground(INK);
                rh.add(onlineTitle, java.awt.BorderLayout.WEST);
                rc.add(rh, java.awt.BorderLayout.NORTH);
                onlineRows = new JPanel(); onlineRows.setLayout(new javax.swing.BoxLayout(onlineRows, javax.swing.BoxLayout.Y_AXIS)); onlineRows.setOpaque(false);
                JScrollPane rsp = new JScrollPane(onlineRows);
                rsp.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(60, 70, 68, 70)), BorderFactory.createEmptyBorder(0, 0, 0, 0)));
                rc.add(rsp, java.awt.BorderLayout.CENTER);
                JPanel addBar = paperPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 6), 6, 12, 6, 12);
                JLabel al = new JLabel("按名字加好友"); al.setFont(swingFont(false, 14)); al.setForeground(INK_SOFT);
                addField = paperField("", 170);
                InkButton addBtn = new InkButton("加为好友", body(15), CELADON, new Color(0xFA, 0xF3, 0xE6), false);
                addBtn.setPreferredSize(new Dimension(104, 34));
                addBtn.addActionListener(e -> {
                    String n = addField.getText() == null ? "" : addField.getText().trim();
                    if (n.isEmpty()) { stateLabel.setForeground(VERMILION); stateLabel.setText("请输入对方的中枢昵称"); return; }
                    addFriendByName(n);
                });
                addBar.add(al); addBar.add(addField); addBar.add(addBtn);
                rc.add(addBar, java.awt.BorderLayout.SOUTH);
                center.add(rc);
                root.add(center, java.awt.BorderLayout.CENTER);

                JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0)); foot.setOpaque(false);
                JLabel tip = new JLabel("● 在线    ○ 离线    ·    好友数据保存在山河中枢，可在任意电脑登录同一账号查看");
                tip.setFont(swingFont(false, 13)); tip.setForeground(MUTED);
                InkButton close = new InkButton("关 闭", body(17), PAPER, INK, true);
                close.setPreferredSize(new Dimension(100, 40));
                close.addActionListener(e -> dlg.dispose());
                foot.add(tip); foot.add(close);
                root.add(foot, java.awt.BorderLayout.SOUTH);

                dlg.setContentPane(root);
                timer = new javax.swing.Timer(12000, new java.awt.event.ActionListener() {
                    @Override public void actionPerformed(java.awt.event.ActionEvent e) { refresh(false); }
                });
                timer.setRepeats(true);
                dlg.addWindowListener(new WindowAdapter() {
                    @Override public void windowClosed(WindowEvent e) { if (timer != null) timer.stop(); }
                });
                loginBar.setVisible(!hasMasterToken());
                if (!hasMasterToken() && masterSyncError != null && !masterSyncError.isEmpty()) {
                    stateLabel.setForeground(VERMILION);
                    stateLabel.setText("尚未同步好友账号：" + masterSyncError);
                }
            }

            boolean hasMasterToken() {
                return masterToken != null && !masterToken.isEmpty() && currentUser != null && currentUser.equalsIgnoreCase(masterUser);
            }

            void open() {
                dlg.setVisible(true);
            }

            void showState(String text, Color color) { stateLabel.setForeground(color); stateLabel.setText(text); }

            void doMasterLogin() {
                final String server = MasterClient.normalizeBase(serverField.getText());
                if (server.isEmpty()) { loginHint.setForeground(VERMILION); loginHint.setText("请填写中枢地址"); return; }
                final String pass = new String(passField.getPassword());
                if (pass.isEmpty()) { loginHint.setForeground(VERMILION); loginHint.setText("请输入该账号的密码"); return; }
                serverField.setText(server);
                loginHint.setForeground(MUTED); loginHint.setText("正在登录好友中枢…");
                final String user = currentUser;
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        final MasterClient.AuthResult r = MasterClient.loginOrRegister(server, user, pass);
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                if (r.ok) {
                                    masterUrl = server; masterUser = r.user; masterToken = r.token; masterSyncError = "";
                                    saveMasterSession(); passField.setText(""); loginBar.setVisible(false);
                                    sendPresenceAsync(); refresh(true);
                                } else {
                                    loginHint.setForeground(VERMILION); loginHint.setText(r.error == null ? "登录失败" : r.error);
                                }
                            }
                        });
                    }
                }, "InkMasterLogin");
                t.setDaemon(true); t.start();
            }

            void commitServerField() {
                String s = MasterClient.normalizeBase(serverField.getText());
                if (s.isEmpty()) return;
                String old = effectiveMasterUrl();
                if (!s.equalsIgnoreCase(old)) {
                    masterUrl = s; masterToken = ""; masterUser = ""; masterSyncError = "";
                    saveMasterSession();
                    loginBar.setVisible(true);
                }
                serverField.setText(s);
            }

            void refresh(final boolean manual) {
                if (busy) return;
                if (!loggedIn || currentUser == null || currentUser.isEmpty()) { showState("请先登录启动器账号", VERMILION); return; }
                commitServerField();
                if (!hasMasterToken()) {
                    loginBar.setVisible(true);
                    showState("尚未同步好友账号，请输入密码登录好友中枢", MUTED);
                    return;
                }
                busy = true;
                showState("正在连接山河中枢…", MUTED);
                final String server = effectiveMasterUrl();
                final String token = masterToken;
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        boolean gameOn = gameProc != null && gameProc.isAlive();
                        MasterClient.presence(server, token, gameOn ? "游戏中" : "在线", gameOn ? "游戏内" : "启动器");
                        final MasterClient.FriendsResult fr = MasterClient.listFriends(server, token);
                        final MasterClient.OnlineResult or = MasterClient.listOnline(server);
                        final MasterClient.StatusResult sr = MasterClient.status(server);
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                busy = false;
                                if (!fr.ok) {
                                    boolean expired = fr.error.contains("登录") || fr.error.contains("过期") || fr.error.contains("401") || fr.error.contains("未授权");
                                    if (expired && token.equals(masterToken)) {
                                        masterToken = ""; masterUser = ""; masterSyncError = fr.error;
                                        saveMasterSession(); loginBar.setVisible(true);
                                        if (loginHint != null) { loginHint.setForeground(VERMILION); loginHint.setText("登录已过期，请重新输入密码"); }
                                    }
                                    showState(fr.error == null || fr.error.isEmpty() ? "无法连接山河中枢" : fr.error, VERMILION);
                                    if (!expired) rebuildRows(null, null);
                                    return;
                                }
                                lastFriends = fr.friends;
                                lastOnline = or.ok ? or.players : new ArrayList<MasterClient.OnlinePlayer>();
                                rebuildRows(lastFriends, lastOnline);
                                String conn = sr.ok ? (sr.name + (sr.version.isEmpty() ? "" : " v" + sr.version)) : "山河中枢";
                                String extra = or.ok ? (" · 在线 " + or.count + " 人") : "";
                                showState("已连接 " + conn + " · 好友 " + lastFriends.size() + " 人" + extra + (manual ? " · 已刷新" : ""), CELADON);
                            }
                        });
                    }
                }, "InkFriendsRefresh");
                t.setDaemon(true); t.start();
            }

            JPanel emptyRow(String text) {
                JPanel p = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 12)); p.setOpaque(false);
                JLabel l = new JLabel(text); l.setFont(swingFont(false, 15)); l.setForeground(MUTED); p.add(l); p.setMaximumSize(new Dimension(420, 46));
                return p;
            }

            void rebuildRows(List<MasterClient.Friend> friends, List<MasterClient.OnlinePlayer> online) {
                friendsRows.removeAll();
                onlineRows.removeAll();
                final List<String> friendKeys = new ArrayList<String>();
                if (friends == null) {
                    friendsRows.add(emptyRow("连接成功后显示好友列表"));
                    onlineRows.add(emptyRow("连接成功后显示在线旅人"));
                    friendsTitle.setText("我的好友（-）"); onlineTitle.setText("在线旅人（-）");
                } else {
                    List<MasterClient.Friend> fs = friends == null ? new ArrayList<MasterClient.Friend>() : friends;
                    for (MasterClient.Friend f : fs) friendKeys.add(f.name.toLowerCase(java.util.Locale.ROOT));
                    friendsTitle.setText("我的好友（" + fs.size() + "）");
                    int onlineCount = 0;
                    for (int i = 0; i < fs.size(); i++) {
                        final MasterClient.Friend f = fs.get(i);
                        if (f.online) onlineCount++;
                        JPanel row = new JPanel(new java.awt.BorderLayout(6, 0)); row.setOpaque(true); row.setBackground(i % 2 == 0 ? new Color(250, 247, 240) : Color.WHITE);
                        row.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 8)); row.setMaximumSize(new Dimension(460, 46));
                        JLabel dot = new JLabel(f.online ? "●" : "○"); dot.setFont(swingFont(false, 15)); dot.setForeground(f.online ? CELADON : new Color(0x9A, 0x9F, 0x9A));
                        row.add(dot, java.awt.BorderLayout.WEST);
                        JPanel tx = new JPanel(new java.awt.GridLayout(2, 1, 0, 0)); tx.setOpaque(false);
                        JLabel nm = new JLabel(f.name); nm.setFont(swingFont(true, 16)); nm.setForeground(INK);
                        String st = f.online ? (f.room == null || f.room.trim().isEmpty() ? "在线" : "在线 · " + f.room) : "离线";
                        JLabel stl = new JLabel(st); stl.setFont(swingFont(false, 13)); stl.setForeground(f.online ? CELADON : MUTED);
                        tx.add(nm); tx.add(stl); row.add(tx, java.awt.BorderLayout.CENTER);
                        JButton del = linkButton("删除", VERMILION, new java.awt.event.ActionListener() {
                            @Override public void actionPerformed(java.awt.event.ActionEvent e) { removeFriendByName(f.name); }
                        });
                        row.add(del, java.awt.BorderLayout.EAST);
                        friendsRows.add(row);
                    }
                    if (fs.isEmpty()) friendsRows.add(emptyRow("还没有好友：在右侧「在线旅人」或下方按名字添加"));
                    friendsTitle.setText("我的好友（" + fs.size() + (fs.isEmpty() ? "" : " · 在线 " + onlineCount) + "）");
                    List<MasterClient.OnlinePlayer> os = online == null ? new ArrayList<MasterClient.OnlinePlayer>() : online;
                    int otherOnline = 0;
                    for (MasterClient.OnlinePlayer op : os) if (!op.name.equalsIgnoreCase(currentUser)) otherOnline++;
                    onlineTitle.setText("在线旅人（" + otherOnline + "）");
                    for (int i = 0; i < os.size(); i++) {
                        final MasterClient.OnlinePlayer p = os.get(i);
                        if (p.name.equalsIgnoreCase(currentUser)) continue;
                        JPanel row = new JPanel(new java.awt.BorderLayout(6, 0)); row.setOpaque(true); row.setBackground(i % 2 == 0 ? new Color(250, 247, 240) : Color.WHITE);
                        row.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 8)); row.setMaximumSize(new Dimension(460, 46));
                        JLabel dot = new JLabel("●"); dot.setFont(swingFont(false, 15)); dot.setForeground(CELADON);
                        row.add(dot, java.awt.BorderLayout.WEST);
                        JPanel tx = new JPanel(new java.awt.GridLayout(2, 1, 0, 0)); tx.setOpaque(false);
                        JLabel nm = new JLabel(p.name); nm.setFont(swingFont(true, 16)); nm.setForeground(INK);
                        String st = (p.status == null || p.status.isEmpty() ? "在线" : p.status) + (p.room == null || p.room.isEmpty() ? "" : " · " + p.room);
                        JLabel stl = new JLabel(st); stl.setFont(swingFont(false, 13)); stl.setForeground(CELADON);
                        tx.add(nm); tx.add(stl); row.add(tx, java.awt.BorderLayout.CENTER);
                        boolean isFriend = friendKeys.contains(p.name.toLowerCase(java.util.Locale.ROOT));
                        JButton add = linkButton(isFriend ? "已是好友" : "加好友", isFriend ? MUTED : VERMILION, new java.awt.event.ActionListener() {
                            @Override public void actionPerformed(java.awt.event.ActionEvent e) { if (!isFriend) addFriendByName(p.name); }
                        });
                        add.setEnabled(!isFriend);
                        row.add(add, java.awt.BorderLayout.EAST);
                        onlineRows.add(row);
                    }
                    if (onlineRows.getComponentCount() == 0) onlineRows.add(emptyRow("目前没有其他在线旅人（打开好友面板或启动器的人会显示在线）"));
                }
                friendsRows.revalidate(); friendsRows.repaint();
                onlineRows.revalidate(); onlineRows.repaint();
            }

            void addFriendByName(final String name) {
                if (!hasMasterToken()) { loginBar.setVisible(true); showState("请先登录 / 同步好友中枢", VERMILION); return; }
                final String server = effectiveMasterUrl(); final String token = masterToken;
                showState("正在添加好友「" + name + "」…", MUTED);
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        final MasterClient.Result r = MasterClient.addFriend(server, token, name);
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                if (r.ok) { addField.setText(""); refresh(false); showState("已添加好友「" + name + "」", CELADON); }
                                else showState(r.error == null || r.error.isEmpty() ? "添加好友失败" : r.error, VERMILION);
                            }
                        });
                    }
                }, "InkAddFriend");
                t.setDaemon(true); t.start();
            }

            void removeFriendByName(final String name) {
                if (JOptionPane.showConfirmDialog(dlg, "确定要删除好友「" + name + "」吗？", "云昭·曦月 • 删除好友", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
                final String server = effectiveMasterUrl(); final String token = masterToken;
                showState("正在删除好友「" + name + "」…", MUTED);
                Thread t = new Thread(new Runnable() {
                    @Override public void run() {
                        final MasterClient.Result r = MasterClient.removeFriend(server, token, name);
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override public void run() {
                                if (r.ok) { refresh(false); showState("已删除好友「" + name + "」", CELADON); }
                                else showState(r.error == null || r.error.isEmpty() ? "删除好友失败" : r.error, VERMILION);
                            }
                        });
                    }
                }, "InkRemoveFriend");
                t.setDaemon(true); t.start();
            }
        }

        void showFriendsDialog() {
            if (!loggedIn || currentUser == null || currentUser.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this, "请先登录后再打开好友面板。", "云昭·曦月 • 好友面板", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            FriendsDialogController c = new FriendsDialogController();
            if (c.hasMasterToken()) {
                // 延迟一帧让对话框显示后立即刷新
                javax.swing.Timer once = new javax.swing.Timer(120, new java.awt.event.ActionListener() {
                    @Override public void actionPerformed(java.awt.event.ActionEvent e) { ((javax.swing.Timer) e.getSource()).stop(); c.refresh(true); }
                });
                once.setRepeats(false); once.start();
            }
            c.open();
        }

        // ------------------------------------------------------------ settings & helpers
        void showSettingsDialog() {
            final JDialog dlg = new JDialog(this, "云昭·曦月 • 启动设置", true);
            dlg.setSize(640, 530); dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 12), 24, 24, 20, 24);
            JLabel title = new JLabel("启 动 设 置"); title.setFont(swingFont(true, 34)); title.setForeground(INK);
            root.add(title, java.awt.BorderLayout.NORTH);
            JPanel form = new JPanel(new java.awt.GridBagLayout()); form.setOpaque(false);
            java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
            gc.insets = new java.awt.Insets(6, 0, 6, 12); gc.anchor = java.awt.GridBagConstraints.WEST;
            final JComboBox<String> memBox = comboBox(new String[]{"2G", "3G", "4G", "6G", "8G"}, memory);
            final JComboBox<String> fsBox = comboBox(new String[]{"窗口模式 1280 × 720", "全屏模式"}, fullscreen ? "全屏模式" : "窗口模式 1280 × 720");
            final JTextField urlField = paperField(updateUrl, 360);
            final JCheckBox autoBox = new JCheckBox("每次启动自动检查更新，发现新版本自动热更新（推荐）", autoUpdate);
            autoBox.setOpaque(false); autoBox.setFont(swingFont(false, 16)); autoBox.setForeground(INK);
            final JTextField masterField = paperField(effectiveMasterUrl(), 360);
            gc.gridx = 0; gc.gridy = 0; form.add(paperLabel("游戏内存"), gc);
            gc.gridx = 1; gc.weightx = 1; gc.fill = java.awt.GridBagConstraints.HORIZONTAL; form.add(memBox, gc);
            gc.gridx = 0; gc.gridy = 1; gc.weightx = 0; gc.fill = java.awt.GridBagConstraints.NONE; form.add(paperLabel("显示方式"), gc);
            gc.gridx = 1; gc.weightx = 1; gc.fill = java.awt.GridBagConstraints.HORIZONTAL; form.add(fsBox, gc);
            gc.gridx = 0; gc.gridy = 2; gc.weightx = 0; gc.fill = java.awt.GridBagConstraints.NONE; form.add(paperLabel("更新源地址"), gc);
            gc.gridx = 1; gc.weightx = 1; gc.fill = java.awt.GridBagConstraints.HORIZONTAL; form.add(urlField, gc);
            gc.gridx = 0; gc.gridy = 3; gc.gridwidth = 2; gc.weightx = 0; gc.fill = java.awt.GridBagConstraints.HORIZONTAL;
            form.add(autoBox, gc);
            gc.gridx = 0; gc.gridy = 4; gc.gridwidth = 1; gc.fill = java.awt.GridBagConstraints.NONE; form.add(paperLabel("好友中枢地址"), gc);
            gc.gridx = 1; gc.weightx = 1; gc.fill = java.awt.GridBagConstraints.HORIZONTAL; form.add(masterField, gc);
            gc.gridx = 0; gc.gridy = 5; gc.gridwidth = 2; gc.weightx = 0; gc.fill = java.awt.GridBagConstraints.HORIZONTAL;
            JLabel hint = new JLabel("<html>更新源默认指向 GitHub 仓库 shengtsxk/mj 的 update/update.json；每次启动自动检查。<br>好友中枢填「山河中枢」主服务器地址（如 http://192.168.10.8:8790），留空则读取联机大厅地址；本机主服务器可用 http://127.0.0.1:8790。</html>");
            hint.setFont(swingFont(false, 13)); hint.setForeground(MUTED); form.add(hint, gc);
            root.add(form, java.awt.BorderLayout.CENTER);
            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 10, 0)); foot.setOpaque(false);
            InkButton save = new InkButton("保 存 设 置", body(20), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            save.setPreferredSize(new Dimension(160, 46));
            save.addActionListener(e -> {
                memory = String.valueOf(memBox.getSelectedItem());
                fullscreen = "全屏模式".equals(fsBox.getSelectedItem());
                String u = urlField.getText().trim();
                if (!u.isEmpty()) updateUrl = u;
                autoUpdate = autoBox.isSelected();
                String newMaster = MasterClient.normalizeBase(masterField.getText());
                if (newMaster.isEmpty()) newMaster = "http://127.0.0.1:8790";
                if (!newMaster.equalsIgnoreCase(effectiveMasterUrl())) {
                    masterUrl = newMaster; masterToken = ""; masterUser = ""; masterSyncError = ""; saveMasterSession();
                } else masterUrl = newMaster;
                saveConfig();
                setStatus("设置已保存 • 内存 " + memory + " • " + (fullscreen ? "全屏" : "窗口") + " • " + (autoUpdate ? "已开启每次启动自动检查更新" : "已关闭自动检查更新") + "（下次启动生效）", -1f);
                dlg.dispose();
            });
            InkButton cancel = new InkButton("取 消", body(18), PAPER, INK, true);
            cancel.setPreferredSize(new Dimension(92, 46));
            cancel.addActionListener(e -> dlg.dispose());
            foot.add(save); foot.add(cancel);
            root.add(foot, java.awt.BorderLayout.SOUTH);
            dlg.setContentPane(root);
            dlg.setVisible(true);
        }

        void showGuideDialog() {
            JDialog dlg = new JDialog(this, "云昭·曦月 • 使用说明", true);
            dlg.setSize(680, 560); dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 10), 22, 24, 18, 24);
            JLabel title = new JLabel("使 用 说 明"); title.setFont(swingFont(true, 34)); title.setForeground(INK);
            root.add(title, java.awt.BorderLayout.NORTH);
            JTextArea ta = new JTextArea(
                    "一、登录与进入游戏\n" +
                    "  登录界面已移到启动器：首次打开先「注册」（2–16 位账号，密码至少 4 位），\n" +
                    "  登录后点「启动云昭·曦月」直接进入主菜单；勾选「下次自动登录」下次打开免密进入。\n" +
                    "  右上角可「切换账号 / 登出」。手机端仍在游戏内登录/注册。\n\n" +
                    "  进入主菜单后：开启新的世界 / 继续游戏 / 联机大厅 / 模组管理 / 设置。\n\n" +
                    "二、联机同游\n" +
                    "  在「联机大厅」启动房间（默认 TCP 25570）。好友在游戏「联机大厅」\n" +
                    "  填写 你的IP:25570 与通行证即可加入，同一房间共享世界、聊天与语音。\n" +
                    "  公网联机请在路由器 / 云主机放行 TCP 25570，或使用联机版服务器。\n\n" +
                    "三、热更新\n" +
                    "  「检查更新」读取增量清单，仅下载 SHA-256 变化的文件并原子替换，\n" +
                    "  失败自动回滚；模组、配置、文案等热内容立即生效，核心程序下次启动生效。\n" +
                    "  随包附带演示源：python3 tools/update-server.py 后点击检查更新。\n\n" +
                    "四、模组\n" +
                    "  将模组 .jar 放入 mods 目录，在游戏「模组管理」中启用或禁用。\n" +
                    "  已内置「松风雅集」「竹月园林」两个数据模组，含 7 个新方块。\n\n" +
                    "五、人物建模（F5 第三人称）\n" +
                    "  启动器点「人物建模」：可选 4 套内置造型、导入自定义 JSON 模型、导出模板、\n" +
                    "  预览并「使用此模型」。游戏运行中保存后约 1 秒内热替换；游戏内按 F5 切换第三人称。\n" +
                    "  模型格式见「人物建模」窗口说明或 config/models/模板_自定角色.json。\n\n" +
                    "六、服务器部署与好友联机\n" +
                    "  云服务器：上传发行包 → 运行 deploy/install-systemd.sh（或 docker compose up -d），\n" +
                    "  安全组放行 TCP 25570（游戏）与 8788（状态页）。好友在游戏「联机大厅」填 服务器IP:25570。\n" +
                    "  家庭宽带：需公网 IP + 路由器端口转发 25570，或使用 FRP / 内网穿透；\n" +
                    "  也可在启动器「联机大厅」一键开本地房。详细步骤见《部署与联机指南.md》。\n\n" +
                    "七、操作（电脑）\n" +
                    "  WASD 行走 • 空格 跳跃/上浮 • Shift 潜行/下降 • F 飞行(创造)\n" +
                    "  左键 破坏 • 右键 放置 • 滚轮/1–9 切换方块 • E 方块图鉴\n" +
                    "  Enter/T 聊天 • O 社交好友 • 按住 V 语音 • Esc 暂停 • F3 调试\n" +
                    "  手机端：左下摇杆行走，右侧滑动视角，按钮跳跃、飞行、破坏、放置、聊天、语音。\n",
                    0, 0);
            ta.setEditable(false); ta.setFont(swingFont(false, 16)); ta.setForeground(INK);
            ta.setBackground(new Color(0xFA, 0xF6, 0xEC)); ta.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
            ta.setFocusable(false);
            ta.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
            JScrollPane gsp = new JScrollPane(ta);
            gsp.setBorder(BorderFactory.createLineBorder(new Color(60, 70, 68, 80)));
            root.add(gsp, java.awt.BorderLayout.CENTER);
            InkButton close = new InkButton("知 道 了", body(19), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            close.setPreferredSize(new Dimension(140, 44));
            close.addActionListener(e -> dlg.dispose());
            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 0, 0)); foot.setOpaque(false); foot.add(close);
            root.add(foot, java.awt.BorderLayout.SOUTH);
            dlg.setContentPane(root); dlg.setVisible(true);
        }

        void openMods() {
            File dir = new File(home, "mods"); if (!dir.exists()) dir.mkdirs();
            int enabled = 0, disabled = 0;
            File[] fs = dir.listFiles();
            if (fs != null) for (File f : fs) {
                if (f.getName().endsWith(".jar")) enabled++;
                else if (f.getName().endsWith(".jar.disabled")) disabled++;
            }
            openFolder(dir);
            setStatus("模组目录 • 已启用 " + enabled + " 个模组" + (disabled > 0 ? "，已停用 " + disabled + " 个" : "") + "（重启游戏生效）", -1f);
        }

        void openFolder(File dir) {
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) Desktop.getDesktop().open(dir);
                else new ProcessBuilder("xdg-open", dir.getAbsolutePath()).start();
            } catch (Throwable ignored) {}
        }

        JPanel paperPanel(java.awt.LayoutManager lm, int top, int left, int bottom, int right) {
            JPanel p = new JPanel(lm);
            p.setBackground(PAPER);
            p.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
            return p;
        }

        JLabel paperLabel(String s) {
            JLabel l = new JLabel(s); l.setFont(swingFont(false, 17)); l.setForeground(INK_SOFT); return l;
        }

        JTextField paperField(String text, int width) {
            JTextField f = new JTextField(text);
            f.setFont(swingFont(false, 16)); f.setForeground(INK); f.setBackground(new Color(0xFC, 0xF9, 0xF1));
            f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(60, 70, 68, 80)), BorderFactory.createEmptyBorder(7, 9, 7, 9)));
            f.setPreferredSize(new Dimension(width, 38));
            return f;
        }

        JComboBox<String> comboBox(String[] items, String selected) {
            JComboBox<String> box = new JComboBox<String>(items);
            box.setFont(swingFont(false, 16)); box.setForeground(INK); box.setBackground(new Color(0xFC, 0xF9, 0xF1));
            box.setSelectedItem(selected);
            return box;
        }

        // ------------------------------------------------------------ background painter
        class BgPanel extends JPanel {
            BgPanel() { setOpaque(true); }

            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                installFonts(g2);
                int w = getWidth(), h = getHeight();
                g2.setColor(PAPER); g2.fillRect(0, 0, w, h);
                if (bgImage != null) {
                    double sc = Math.max(w / (double) bgImage.getWidth(), h / (double) bgImage.getHeight());
                    int iw = (int) Math.ceil(bgImage.getWidth() * sc), ih = (int) Math.ceil(bgImage.getHeight() * sc);
                    int ix = w - iw, iy = (h - ih) / 2;
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g2.drawImage(bgImage, ix, iy, iw, ih, null);
                }
                // soft paper veil on the left so text always stays crisp over the artwork
                GradientPaint veil = new GradientPaint(0, 0, new Color(250, 246, 238, 232), 720, 0, new Color(250, 246, 238, 0));
                g2.setPaint(veil);
                g2.fillRect(0, 0, w, h);

                // ---------- brand block
                g2.setColor(INK);
                g2.setFont(title(94));
                String brandTxt = "云昭·曦月";
                g2.drawString(brandTxt, 92, 132);
                // vermilion seal（随新标题宽度自适应定位）
                int sx = 92 + g2.getFontMetrics().stringWidth(brandTxt) + 18, sy = 70, ss = 54;
                g2.setColor(new Color(0xB1, 0x39, 0x2A, 235));
                g2.fillRoundRect(sx, sy, ss, ss, 8, 8);
                g2.setColor(new Color(0xFA, 0xF1, 0xE2, 235));
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(sx + 3, sy + 3, ss - 6, ss - 6, 5, 5);
                g2.setFont(body(15));
                FontMetrics sfm = g2.getFontMetrics();
                String[] sealLines = {"山水", "方界"};
                for (int i = 0; i < 2; i++) {
                    int tw = sfm.stringWidth(sealLines[i]);
                    g2.drawString(sealLines[i], sx + (ss - tw) / 2, sy + 22 + i * 18);
                }
                g2.setFont(body(18));
                g2.setColor(INK_SOFT);
                drawSpaced(g2, "INKREALM  •  水墨体素沙盒  •  光追联机", 100, 170, 1.2f);
                g2.setFont(title(24));
                g2.setColor(new Color(0x2C, 0x35, 0x35));
                g2.drawString("一笔开天地，方寸见山河。", 100, 208);
                g2.setColor(new Color(0xB1, 0x39, 0x2A, 210));
                g2.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(102, 220, 312, 219);

                // ---------- hint under launch button
                g2.setFont(body(14));
                g2.setColor(MUTED);
                if (loggedIn) {
                    g2.drawString("已登录：" + currentUser + " • 登录界面已移至启动器，点击启动直接进入山河", 100, 344);
                }

                if (!loggedIn) {
                    // ---------- login card (账号、密码、按钮由 Swing 子组件叠放在此处)
                    int lx = 96, ly = 246, lw = 380, lh = 412;
                    g2.setColor(new Color(20, 26, 26, 32));
                    g2.fillRoundRect(lx + 1, ly + 5, lw, lh, 22, 22);
                    g2.setColor(new Color(0xFC, 0xF9, 0xF1, 240));
                    g2.fillRoundRect(lx, ly, lw, lh, 22, 22);
                    g2.setColor(new Color(40, 50, 48, 45));
                    g2.setStroke(new BasicStroke(1.1f));
                    g2.drawRoundRect(lx, ly, lw - 1, lh - 1, 22, 22);
                    g2.setFont(title(38));
                    g2.setColor(INK);
                    g2.drawString("登 录 云昭·曦月", lx + 28, ly + 48);
                    g2.setFont(body(14));
                    g2.setColor(MUTED);
                    g2.drawString("启动器通行证 • 登录后直接进入山河，无需在游戏内再次登录", lx + 28, ly + 74);
                    g2.setColor(new Color(0xB1, 0x39, 0x2A, 160));
                    g2.setStroke(new BasicStroke(2.2f));
                    g2.drawLine(lx + 28, ly + 86, lx + 150, ly + 86);
                    g2.setFont(body(13));
                    g2.setColor(MUTED);
                    g2.drawString("账号 2–16 位中英文/数字/下划线 • 密码至少 4 位", lx + 28, ly + 122);
                    g2.drawString("数据仅保存在本机 config/accounts.json 与 session.json", lx + 28, ly + 386);
                } else {
                    // ---------- account badge (top-right, above 切换账号 button)
                    g2.setColor(new Color(18, 24, 24, 168));
                    g2.fillRoundRect(792, 88, 378, 32, 16, 16);
                    g2.setFont(body(15));
                    g2.setColor(new Color(0xF6, 0xEF, 0xE2));
                    rightText(g2, "当前账号：" + currentUser + "  |  启动器已登录", 1158, 110);
                }

                // ---------- news card
                if (loggedIn) {
                int cx = 96, cy = 480, cw = 372, ch = 142;
                g2.setColor(new Color(20, 26, 26, 26));
                g2.fillRoundRect(cx + 1, cy + 4, cw, ch, 20, 20);
                g2.setColor(new Color(0xFC, 0xF9, 0xF1, 236));
                g2.fillRoundRect(cx, cy, cw, ch, 20, 20);
                g2.setColor(new Color(40, 50, 48, 40));
                g2.setStroke(new BasicStroke(1.1f));
                g2.drawRoundRect(cx, cy, cw - 1, ch - 1, 20, 20);
                g2.setFont(title(27));
                g2.setColor(INK);
                g2.drawString("卷首语", cx + 20, cy + 36);
                g2.setFont(body(13));
                g2.setColor(MUTED);
                rightText(g2, "第 " + shortVersion() + " 卷", cx + cw - 18, cy + 34);
                g2.setColor(new Color(0xB1, 0x39, 0x2A, 150));
                g2.setStroke(new BasicStroke(2f));
                g2.drawLine(cx + 20, cy + 46, cx + 102, cy + 46);
                g2.setFont(title(21));
                g2.setColor(INK);
                g2.drawString(safe(newsTitle), cx + 20, cy + 71);
                g2.setFont(body(14));
                g2.setColor(new Color(0x45, 0x50, 0x4E));
                int yy = cy + 92;
                int shown = 0;
                for (String line : newsLines) {
                    for (String part : wrap(g2.getFontMetrics(), "• " + line, cw - 52)) {
                        if (shown >= 3) break;
                        g2.drawString(shown == 0 || part.startsWith("• ") ? part : "   " + part, cx + 20, yy);
                        yy += 18; shown++;
                    }
                    if (shown >= 3) break;
                }

                } // end loggedIn-only cards

                // ---------- status + footer
                g2.setFont(body(15));
                g2.setColor(INK_SOFT);
                if (loggedIn) g2.drawString(safe(statusText), 96, 665);
                else g2.drawString(safe("v" + installedVersion + "  •  水墨光追  •  七种地貌与海洋  •  人物建模  •  厂商显卡检测"), 96, 665);
                g2.setFont(body(12));
                g2.setColor(new Color(0x6B, 0x75, 0x72));
                String src = safe("更新源  " + updateUrl);
                if (src.length() > 60) src = src.substring(0, 59) + "…";
                g2.drawString(loggedIn ? src : safe("首次使用请先注册账号；勾选「下次自动登录」后再次打开启动器将免密进入"), 96, 695);
                g2.setFont(body(13));
                g2.setColor(new Color(0x7A, 0x82, 0x7E));
                rightText(g2, "水墨为骨 • 体素为形 • 热更同行", 1170, 695);

                // ---------- bottom-right version pill
                g2.setFont(body(13));
                String vb = "v" + installedVersion + "  •  水墨光追  •  Java 17";
                int vw = g2.getFontMetrics().stringWidth(vb) + 26;
                int vx = 1170 - vw, vy = 652;
                g2.setColor(new Color(25, 32, 32, 150));
                g2.fillRoundRect(vx, vy, vw, 28, 14, 14);
                g2.setColor(new Color(0xF6, 0xEF, 0xE2));
                g2.drawString(vb, vx + 13, vy + 19);

                // ---------- version badge child alignment (keeps setText but transparent on top of painter pill)
                if (versionBadge != null) versionBadge.setVisible(false);
                if (statusLabel != null) statusLabel.setVisible(false);
                if (sourceLabel != null) sourceLabel.setVisible(false);
                g2.dispose();
            }
        }

        String safe(String s) {
            if (s == null) return "";
            return s.replace('•', '•').replace('→', '/');
        }

        String shortVersion() {
            String[] p = installedVersion.split("\\.");
            if (p.length >= 2) return p[0] + "." + p[1];
            return installedVersion;
        }

        void drawSpaced(Graphics2D g2, String text, int x, int y, float gap) {
            float cx = x;
            for (int i = 0; i < text.length(); i++) {
                String ch = text.substring(i, i + 1);
                g2.drawString(ch, cx, y);
                cx += g2.getFontMetrics().stringWidth(ch) + gap;
            }
        }

        void rightText(Graphics2D g2, String text, int rightX, int y) {
            int tw = g2.getFontMetrics().stringWidth(text);
            g2.drawString(text, rightX - tw, y);
        }

        List<String> wrap(FontMetrics fm, String text, int maxWidth) {
            List<String> lines = new ArrayList<String>();
            StringBuilder cur = new StringBuilder();
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                cur.append(c);
                if (fm.stringWidth(cur.toString()) > maxWidth) {
                    cur.deleteCharAt(cur.length() - 1);
                    if (cur.length() > 0) lines.add(cur.toString());
                    cur.setLength(0);
                    cur.append(c == ' ' ? "" : String.valueOf(c));
                }
            }
            if (cur.length() > 0) lines.add(cur.toString());
            return lines;
        }
    }
}