package inkrealm.launcher;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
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
 * 墨境 • InkRealm 水墨桌面启动器.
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
        String statusText = "准备就绪 • 点击「启动墨境」进入山河";
        float progress = -1f;
        Process gameProc, serverProc;
        int serverPort = 25570;
        String serverName = "墨境 • 本地房间";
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
        JTextField loginUserField, loginPassField;
        JCheckBox rememberBox;
        JLabel loginStatus;
        InkButton loginBtn, registerBtn;

        LauncherFrame(File home, String updateArg) {
            super("墨境 • InkRealm 启动器");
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
            addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent e) {
                    if (serverProc != null && serverProc.isAlive()) {
                        int r = JOptionPane.showConfirmDialog(LauncherFrame.this, "联机房间仍在运行，退出启动器会关闭它。继续退出？", "墨境启动器", JOptionPane.YES_NO_OPTION);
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
            newsLines.add("松风雅集、竹月园林两个数据模组已内置，可随时扩展");
            newsLines.add("联机房间、聊天、好友、私信与语音传音，一应俱全");
            newsLines.add("水墨光追 • 四类地貌 • 自动存档 • 增量热更新");
        }

        JPanel buildContent() {
            bg = new BgPanel();
            bg.setLayout(null);
            bg.setPreferredSize(new Dimension(1200, 720));

            InkButton launch = new InkButton("启 动 墨 境", title(35), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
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
                JOptionPane.showMessageDialog(this, "未找到 InkRealm.jar。\n请确认启动器位于完整发行包目录中。", "墨境启动器", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (gameProc != null && gameProc.isAlive()) {
                setStatus("墨境已在运行 • 请切换到游戏窗口", -1f);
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
                setStatus("山河已启 • 正在进入墨境（游戏日志 logs/game.log）", -1f);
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
                JOptionPane.showMessageDialog(this, "无法启动游戏：\n" + e.getMessage() + "\n\n请检查 Java 17 运行时与 InkRealm.jar / lib 是否完整。", "墨境启动器", JOptionPane.ERROR_MESSAGE);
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
            loginStatus.setBounds(124, 552, 340, 22);
            bg.add(loginStatus);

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
                loginStatus.setForeground(VERMILION);
                loginStatus.setText(r.message);
                return;
            }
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
            setStatus("欢迎，" + currentUser + " • 登录成功，点击「启动墨境」直接进入山河", -1f);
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
                JOptionPane.showMessageDialog(this, "游戏正在运行，请先关闭游戏再切换账号。", "墨境启动器", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            String prev = currentUser;
            if (currentUser != null && !currentUser.isEmpty()) LauncherAuth.revokeToken(home, currentUser);
            LauncherAuth.clearSession(home);
            loggedIn = false; currentUser = ""; launcherToken = null;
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
            final JDialog dlg = new JDialog(this, "墨境 • 人物建模", true);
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
            serverDialog = new JDialog(this, "墨境 • 联机大厅", true);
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
                    serverName = nameField.getText().trim().isEmpty() ? "墨境 • 本地房间" : nameField.getText().trim();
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
            final JDialog dlg = new JDialog(this, "墨境 • 热更新", true);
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
                                + (r.restartNeeded.isEmpty() ? " • 全部即时生效" : " • 重启游戏后生效");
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

        // ------------------------------------------------------------ settings & helpers
        void showSettingsDialog() {
            final JDialog dlg = new JDialog(this, "墨境 • 启动设置", true);
            dlg.setSize(560, 430); dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 12), 24, 24, 20, 24);
            JLabel title = new JLabel("启 动 设 置"); title.setFont(swingFont(true, 34)); title.setForeground(INK);
            root.add(title, java.awt.BorderLayout.NORTH);
            JPanel form = new JPanel(new java.awt.GridBagLayout()); form.setOpaque(false);
            java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
            gc.insets = new java.awt.Insets(7, 0, 7, 12); gc.anchor = java.awt.GridBagConstraints.WEST;
            final JComboBox<String> memBox = comboBox(new String[]{"2G", "3G", "4G", "6G", "8G"}, memory);
            final JComboBox<String> fsBox = comboBox(new String[]{"窗口模式 1280 × 720", "全屏模式"}, fullscreen ? "全屏模式" : "窗口模式 1280 × 720");
            final JTextField urlField = paperField(updateUrl, 340);
            gc.gridx = 0; gc.gridy = 0; form.add(paperLabel("游戏内存"), gc);
            gc.gridx = 1; gc.weightx = 1; gc.fill = java.awt.GridBagConstraints.HORIZONTAL; form.add(memBox, gc);
            gc.gridx = 0; gc.gridy = 1; gc.weightx = 0; gc.fill = java.awt.GridBagConstraints.NONE; form.add(paperLabel("显示方式"), gc);
            gc.gridx = 1; gc.weightx = 1; gc.fill = java.awt.GridBagConstraints.HORIZONTAL; form.add(fsBox, gc);
            gc.gridx = 0; gc.gridy = 2; gc.weightx = 0; gc.fill = java.awt.GridBagConstraints.NONE; form.add(paperLabel("更新源地址"), gc);
            gc.gridx = 1; gc.weightx = 1; gc.fill = java.awt.GridBagConstraints.HORIZONTAL; form.add(urlField, gc);
            gc.gridx = 0; gc.gridy = 3; gc.gridwidth = 2; gc.fill = java.awt.GridBagConstraints.HORIZONTAL;
            JLabel hint = new JLabel("<html>更新源可填 http(s)://…/update.json、file:///… 或本地路径。<br>默认指向 GitHub 仓库 shengtsxk/mj 的 update/update.json（随每次发布更新）。</html>");
            hint.setFont(swingFont(false, 14)); hint.setForeground(MUTED); form.add(hint, gc);
            root.add(form, java.awt.BorderLayout.CENTER);
            JPanel foot = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 10, 0)); foot.setOpaque(false);
            InkButton save = new InkButton("保 存 设 置", body(20), VERMILION, new Color(0xFA, 0xF3, 0xE6), false);
            save.setPreferredSize(new Dimension(160, 46));
            save.addActionListener(e -> {
                memory = String.valueOf(memBox.getSelectedItem());
                fullscreen = "全屏模式".equals(fsBox.getSelectedItem());
                String u = urlField.getText().trim();
                if (!u.isEmpty()) updateUrl = u;
                saveConfig();
                setStatus("设置已保存 • 内存 " + memory + " • " + (fullscreen ? "全屏" : "窗口") + " • 下次启动生效", -1f);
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
            JDialog dlg = new JDialog(this, "墨境 • 使用说明", true);
            dlg.setSize(680, 560); dlg.setLocationRelativeTo(this);
            JPanel root = paperPanel(new java.awt.BorderLayout(0, 10), 22, 24, 18, 24);
            JLabel title = new JLabel("使 用 说 明"); title.setFont(swingFont(true, 34)); title.setForeground(INK);
            root.add(title, java.awt.BorderLayout.NORTH);
            JTextArea ta = new JTextArea(
                    "一、登录与进入游戏\n" +
                    "  登录界面已移到启动器：首次打开先「注册」（2–16 位账号，密码至少 4 位），\n" +
                    "  登录后点「启动墨境」直接进入主菜单；勾选「下次自动登录」下次打开免密进入。\n" +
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
                g2.drawString("墨 境", 92, 132);
                // vermilion seal
                int sx = 344, sy = 70, ss = 54;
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
                    int lx = 96, ly = 246, lw = 380, lh = 372;
                    g2.setColor(new Color(20, 26, 26, 32));
                    g2.fillRoundRect(lx + 1, ly + 5, lw, lh, 22, 22);
                    g2.setColor(new Color(0xFC, 0xF9, 0xF1, 240));
                    g2.fillRoundRect(lx, ly, lw, lh, 22, 22);
                    g2.setColor(new Color(40, 50, 48, 45));
                    g2.setStroke(new BasicStroke(1.1f));
                    g2.drawRoundRect(lx, ly, lw - 1, lh - 1, 22, 22);
                    g2.setFont(title(38));
                    g2.setColor(INK);
                    g2.drawString("登 录 墨 境", lx + 28, ly + 48);
                    g2.setFont(body(14));
                    g2.setColor(MUTED);
                    g2.drawString("启动器通行证 • 登录后直接进入山河，无需在游戏内再次登录", lx + 28, ly + 74);
                    g2.setColor(new Color(0xB1, 0x39, 0x2A, 160));
                    g2.setStroke(new BasicStroke(2.2f));
                    g2.drawLine(lx + 28, ly + 86, lx + 150, ly + 86);
                    g2.setFont(body(13));
                    g2.setColor(MUTED);
                    g2.drawString("账号 2–16 位中英文/数字/下划线 • 密码至少 4 位", lx + 28, ly + 122);
                    g2.drawString("数据仅保存在本机 config/accounts.json 与 session.json", lx + 28, ly + 344);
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