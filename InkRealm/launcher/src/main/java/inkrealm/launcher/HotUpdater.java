package inkrealm.launcher;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Incremental, hash-verified hot updater: fetches a manifest, downloads only changed files and applies them in place. */
public final class HotUpdater {
    static {
        // Windows 上改用系统根证书库：JDK 自带 cacerts 可能缺少系统/代理/网关安装的根证书，
        // 导致访问 GitHub 等 HTTPS 更新源时 PKIX 校验失败。
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win") && System.getProperty("javax.net.ssl.trustStoreType") == null) {
                System.setProperty("javax.net.ssl.trustStoreType", "WINDOWS-ROOT");
            }
        } catch (Exception ignored) {}
    }

    private HotUpdater() {}

    public interface Progress { void report(String phase, float fraction, String message); }

    public static class UpdateFile {
        public String path = "", url = "", sha256 = "";
        public long size = 0;
        public boolean hot = true;
    }

    public static class Manifest {
        public String version = "", title = "", notesText = "";
        public List<String> notes = new ArrayList<String>();
        public List<UpdateFile> files = new ArrayList<UpdateFile>();
        public Map<String, Object> raw = new LinkedHashMap<String, Object>();
    }

    public static Manifest parseManifest(String json) {
        Map<String, Object> root = MiniJson.obj(MiniJson.parse(json));
        Manifest m = new Manifest();
        m.raw = root;
        m.version = MiniJson.str(root.get("version"), "");
        m.title = MiniJson.str(root.get("title"), "云昭·曦月热更新 " + m.version);
        Object notesObj = root.get("notes");
        if (notesObj instanceof List) {
            for (Object n : MiniJson.list(notesObj)) m.notes.add(MiniJson.str(n, ""));
        } else if (notesObj != null) {
            for (String ln : MiniJson.str(notesObj, "").split("\\r?\\n")) if (!ln.trim().isEmpty()) m.notes.add(ln.trim());
        }
        m.notesText = String.join("\n", m.notes);
        for (Object fo : MiniJson.list(root.get("files"))) {
            Map<String, Object> f = MiniJson.obj(fo);
            UpdateFile uf = new UpdateFile();
            uf.path = MiniJson.str(f.get("path"), "").replace('\\', '/');
            while (uf.path.startsWith("/") || uf.path.startsWith("./")) uf.path = uf.path.substring(uf.path.startsWith("./") ? 2 : 1);
            uf.url = MiniJson.str(f.get("url"), uf.path);
            uf.sha256 = MiniJson.str(f.get("sha256"), "").toLowerCase();
            uf.size = MiniJson.num(f.get("size"), 0);
            uf.hot = !Boolean.FALSE.equals(f.get("hot"));
            if (!uf.path.isEmpty() && !uf.path.contains("..")) m.files.add(uf);
        }
        return m;
    }

    public static File configDir(File home) {
        File d = new File(home, "config");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static String installedVersion(File home) {
        File f = new File(configDir(home), "installed.json");
        if (f.exists()) {
            try {
                Map<String, Object> m = MiniJson.obj(MiniJson.parse(readText(f)));
                String v = MiniJson.str(m.get("version"), "");
                if (!v.isEmpty()) return v;
            } catch (Exception ignored) {}
        }
        File vf = new File(home, "VERSION");
        if (vf.exists()) {
            try { return readText(vf).trim(); } catch (Exception ignored) {}
        }
        return "1.9.1";
    }

    @SuppressWarnings("unchecked")
    public static Map<String, String> installedFiles(File home) {
        Map<String, String> out = new LinkedHashMap<String, String>();
        File f = new File(configDir(home), "installed.json");
        if (f.exists()) {
            try {
                Map<String, Object> m = MiniJson.obj(MiniJson.parse(readText(f)));
                for (Map.Entry<String, Object> e : MiniJson.obj(m.get("files")).entrySet()) {
                    out.put(e.getKey(), MiniJson.str(e.getValue(), ""));
                }
            } catch (Exception ignored) {}
        }
        return out;
    }

    /** 正在运行的启动器在 Windows 上会锁住 InkLauncher.jar：新启动器先落盘到 pending，重启时整体替换。 */
    public static File pendingLauncher(File home) {
        return new File(new File(new File(home, ".updates"), "pending"), "InkLauncher.jar");
    }

    public static boolean hasPendingLauncher(File home) {
        File p = pendingLauncher(home);
        return p.isFile() && p.length() > 0;
    }

    public static List<UpdateFile> plan(File home, Manifest m) {
        Map<String, String> inst = installedFiles(home);
        List<UpdateFile> out = new ArrayList<UpdateFile>();
        for (UpdateFile f : m.files) {
            if ("InkLauncher.jar".equals(f.path)) {
                // 已下载并校验过的新启动器等待重启替换：视为已是最新，避免每次启动重复提示。
                File pending = pendingLauncher(home);
                if (pending.isFile() && pending.length() > 0 && !f.sha256.isEmpty() && f.sha256.equalsIgnoreCase(sha256(pending))) continue;
            }
            File target = new File(home, f.path);
            if (!target.exists() || target.length() == 0) { out.add(f); continue; }
            String cur = sha256(target);
            // Only files whose current hash differs from the manifest are fetched again.
            if (f.sha256.isEmpty() || !cur.equalsIgnoreCase(f.sha256)) out.add(f);
            else inst.put(f.path, cur);
        }
        return out;
    }

    public static long planBytes(List<UpdateFile> plan) {
        long n = 0;
        for (UpdateFile f : plan) n += Math.max(0, f.size);
        return n;
    }

    public static String describePlan(File home, Manifest m, List<UpdateFile> plan) {
        long total = planBytes(plan);
        long full = 0;
        for (UpdateFile f : m.files) {
            File tf = new File(home, f.path);
            full += tf.exists() ? tf.length() : Math.max(0, f.size);
        }
        if (plan.isEmpty()) return "当前已是最新版本，无需下载。";
        long saved = Math.max(0, full - total);
        return "发现新版本 " + m.version + " · 需更新 " + plan.size() + "/" + m.files.size() + " 个文件 · 下载 "
                + humanSize(total) + (saved > 0 ? "（增量节省约 " + humanSize(saved) + "）" : "");
    }

    public static String resolveUrl(String manifestUrl, String rel) {
        if (rel.matches("(?i)^https?://.*") || rel.startsWith("file:")) return rel;
        String base = manifestUrl.trim();
        if (base.matches("(?i)^https?://.*")) {
            try {
                URL b = new URL(base);
                String prefix = base.substring(0, base.lastIndexOf('/') + 1);
                return prefix + encodePath(rel);
            } catch (Exception ignored) {}
        }
        File bf = base.startsWith("file:") ? new File(URI.create(base)) : new File(base);
        return new File(bf.getParentFile(), rel).getAbsolutePath();
    }

    private static String encodePath(String rel) {
        String[] parts = rel.split("/");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) b.append('/');
            try { b.append(URLEncoder.encode(parts[i], "UTF-8").replace("+", "%20")); }
            catch (Exception e) { b.append(parts[i]); }
        }
        return b.toString();
    }

    public static String fetchText(String url) throws IOException {
        byte[] data = readAll(open(url));
        return new String(data, StandardCharsets.UTF_8);
    }

    private static InputStream open(String url) throws IOException {
        if (url.matches("(?i)^https?://.*")) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "InkLauncher/1.0 (+hot-update)");
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code + " · " + url);
            return c.getInputStream();
        }
        if (url.startsWith("file:")) return new FileInputStream(new File(URI.create(url)));
        return new FileInputStream(url);
    }

    public static void download(String url, File tempDest) throws IOException {
        File parent = tempDest.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        InputStream in = open(url);
        FileOutputStream out = new FileOutputStream(tempDest);
        try {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try { in.close(); } catch (Exception ignored) {}
            try { out.close(); } catch (Exception ignored) {}
        }
    }

    public static class ApplyResult {
        public int applied = 0;
        public long bytes = 0, saved = 0;
        public boolean pendingLauncher = false;
        public List<String> restartNeeded = new ArrayList<String>();
    }

    /**
     * Downloads every planned file to a staging directory, verifies SHA-256, backs up overwritten files and then moves
     * the staged files in place. Any failure rolls back files already applied.
     */
    public static ApplyResult apply(File home, String manifestUrl, Manifest m, List<UpdateFile> plan, Progress cb) throws Exception {
        ApplyResult res = new ApplyResult();
        File stage = new File(home, ".updates/tmp");
        File backupRoot = new File(home, ".updates/backup/" + m.version.replaceAll("[^a-zA-Z0-9._-]", "_"));
        if (stage.exists()) deleteTree(stage);
        stage.mkdirs();
        backupRoot.mkdirs();
        long total = Math.max(1, planBytes(plan));
        long done = 0;
        int idx = 0;
        List<String> appliedPaths = new ArrayList<String>();
        List<String> backups = new ArrayList<String>();
        File pendingJarWritten = null;
        try {
            // 1) stage + verify
            for (UpdateFile f : plan) {
                idx++;
                if (cb != null) cb.report("下载", (float) done / total, "(" + idx + "/" + plan.size() + ") " + f.path);
                File staged = new File(stage, f.path);
                download(resolveUrl(manifestUrl, f.url), staged);
                String got = sha256(staged);
                if (!f.sha256.isEmpty() && !got.equalsIgnoreCase(f.sha256)) {
                    throw new IOException("校验失败：" + f.path + " 的 SHA-256 不匹配");
                }
                if (f.size > 0 && staged.length() != f.size) {
                    throw new IOException("文件大小不符：" + f.path + " (" + staged.length() + " ≠ " + f.size + ")");
                }
                done += Math.max(1, staged.length());
                res.bytes += staged.length();
            }
            // 2) backup + swap
            idx = 0;
            boolean launcherItself = false;
            for (UpdateFile f : plan) {
                idx++;
                File target = new File(home, f.path);
                File staged = new File(stage, f.path);
                if (cb != null) cb.report("写入", 0.8f + 0.2f * idx / plan.size(), "应用 " + f.path);
                if (target.exists()) {
                    File bak = new File(backupRoot, f.path);
                    File bp = bak.getParentFile();
                    if (bp != null && !bp.exists()) bp.mkdirs();
                    try { Files.copy(target.toPath(), bak.toPath(), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) {}
                    if (!"InkLauncher.jar".equals(f.path)) backups.add(f.path);
                }
                if ("InkLauncher.jar".equals(f.path) && target.exists()) {
                    // 正在运行的启动器 JAR 被 JVM 占用（Windows 无法覆盖），先放到 pending，重启时由助手替换。
                    File pending = pendingLauncher(home);
                    File pp = pending.getParentFile();
                    if (pp != null && !pp.exists()) pp.mkdirs();
                    Files.copy(staged.toPath(), pending.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    pendingJarWritten = pending;
                    res.pendingLauncher = true;
                    res.applied++;
                    res.restartNeeded.add(f.path);
                    launcherItself = true;
                    continue;
                }
                File tp = target.getParentFile();
                if (tp != null && !tp.exists()) tp.mkdirs();
                Files.move(staged.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                appliedPaths.add(f.path);
                res.applied++;
                boolean restart = !f.hot || f.path.endsWith("InkRealm.jar") || f.path.endsWith("InkLauncher.jar") || (f.path.startsWith("lib/inkrealm-core-") && f.path.endsWith(".jar"));
                if (restart) res.restartNeeded.add(f.path);
            }
            long full = 0;
            for (UpdateFile f : m.files) {
                File tf = new File(home, f.path);
                if (!plan.contains(f)) full += tf.exists() ? tf.length() : 0;
            }
            res.saved = Math.max(0, full - res.bytes);
            // 3) persist installed state
            Map<String, String> installed = installedFiles(home);
            for (UpdateFile f : m.files) installed.put(f.path, f.sha256);
            Map<String, Object> root = new LinkedHashMap<String, Object>();
            root.put("version", m.version);
            root.put("updatedAt", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date()));
            root.put("files", installed);
            writeText(new File(configDir(home), "installed.json"), MiniJson.stringify(root));
            Map<String, Object> rec = new LinkedHashMap<String, Object>();
            rec.put("version", m.version);
            rec.put("title", m.title);
            rec.put("notes", m.notes);
            rec.put("appliedAt", root.get("updatedAt"));
            rec.put("bytes", res.bytes);
            rec.put("saved", res.saved);
            rec.put("files", appliedPaths);
            writeText(new File(configDir(home), "last-update.json"), MiniJson.stringify(rec));
            writeText(new File(home, "VERSION"), m.version + "\n");
            if (cb != null) cb.report("完成", 1f, "已应用 " + res.applied + " 个文件 · " + humanSize(res.bytes));
        } catch (Exception e) {
            // roll back whatever was already moved in
            for (int k = appliedPaths.size() - 1; k >= 0; k--) {
                String p = appliedPaths.get(k);
                try {
                    File target = new File(home, p);
                    if (backups.contains(p)) Files.copy(new File(backupRoot, p).toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    else if (target.exists()) target.delete();
                } catch (Exception ignored) {}
            }
            if (pendingJarWritten != null) { try { pendingJarWritten.delete(); } catch (Exception ignored) {} }
            throw e;
        } finally {
            deleteTree(stage);
        }
        return res;
    }

    public static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        try { f.delete(); } catch (Exception ignored) {}
    }

    public static String readText(File f) throws IOException {
        return new String(readAll(new FileInputStream(f)), StandardCharsets.UTF_8);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        } finally {
            try { in.close(); } catch (Exception ignored) {}
        }
    }

    public static void writeText(File f, String text) throws IOException {
        File p = f.getParentFile();
        if (p != null && !p.exists()) p.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        try { out.write(text.getBytes(StandardCharsets.UTF_8)); } finally { out.close(); }
    }

    public static String sha256(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            FileInputStream in = new FileInputStream(f);
            try {
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            } finally { in.close(); }
            byte[] d = md.digest();
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02x", x & 0xff));
            return b.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String humanSize(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format("%.1f KB", n / 1024.0);
        return String.format("%.2f MB", n / 1024.0 / 1024.0);
    }
}