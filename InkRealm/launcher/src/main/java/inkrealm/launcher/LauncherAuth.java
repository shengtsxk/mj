package inkrealm.launcher;

import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Launcher-side account registry, fully compatible with the game's inkrealm.core.AccountManager / Session files:
 *   config/accounts.json  {"users":{"名字":{"salt":B64,"hash":B64,"created":ms,"tokenHash":hex,"tokenIssuedAt":ms}}}
 *   config/session.json   {"username":"...","remember":true,"token":"url-safe-no-pad"}
 * Passwords are PBKDF2-HMAC-SHA256, 90000 iterations, 32 bytes. Only a salted SHA-256 token digest is stored.
 * After login the launcher writes session.json and starts the game with INKREALM_SKIP_LOGIN=1 / INKREALM_USER /
 * INKREALM_TOKEN, so the game boots straight into the world without showing its own login screen.
 */
public final class LauncherAuth {
    public static final class Result {
        public final boolean ok;
        public final String message;
        public Result(boolean ok, String message) { this.ok = ok; this.message = message; }
    }
    private static final int ITER = 90000;
    private static final SecureRandom RNG = new SecureRandom();
    private static final char[] STD = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();
    private static final char[] URL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray();

    private LauncherAuth() {}

    /** 账号名归一化键：去首尾空白、全半角统一（NFKC）、英文不区分大小写；防止 Alice / alice / Ａｌｉｃｅ 重名。 */
    public static String nameKey(String n) {
        if (n == null) return "";
        String s = n.trim();
        try { s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC); } catch (Throwable ignored) {}
        return s.toLowerCase(java.util.Locale.ROOT);
    }

    /** 查找已有账号原始键名：优先精确匹配，其次按归一化键匹配。 */
    private static String findUserName(Map<String, Object> users, String name) {
        if (name == null) return null;
        String raw = name.trim();
        if (users.containsKey(raw)) return raw;
        String k = nameKey(raw);
        for (String key : users.keySet()) if (nameKey(key).equals(k)) return key;
        return null;
    }

    public static String validate(String name, String pass) {
        if (name == null) return "请输入账号";
        name = name.trim();
        if (name.length() < 2 || name.length() > 16) return "账号长度需为 2–16 个字符";
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || (c >= 0x4e00 && c <= 0x9fff);
            if (!ok) return "账号仅支持中英文、数字与下划线";
        }
        if (pass == null || pass.length() < 4) return "密码至少 4 位";
        if (pass.length() > 40) return "密码过长";
        return null;
    }

    private static File accountsFile(File home) { return new File(home, "config/accounts.json"); }
    private static File sessionFile(File home) { return new File(home, "config/session.json"); }

    private static Map<String, Object> loadRoot(File home) {
        try {
            File f = accountsFile(home);
            if (!f.exists()) return new LinkedHashMap<String, Object>();
            Map<String, Object> root = MiniJson.obj(MiniJson.parse(HotUpdater.readText(f)));
            Map<String, Object> users = MiniJson.obj(root.get("users"));
            Map<String, Object> out = new LinkedHashMap<String, Object>();
            out.put("users", users);
            return out;
        } catch (Throwable t) { return new LinkedHashMap<String, Object>(); }
    }

    private static void saveRoot(File home, Map<String, Object> root) {
        try {
            File f = accountsFile(home);
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            HotUpdater.writeText(f, MiniJson.stringify(root));
        } catch (Throwable ignored) {}
    }

    public static synchronized Result authenticate(File home, String name, String pass, boolean register) {
        name = name == null ? "" : name.trim();
        String err = validate(name, pass);
        if (err != null) return new Result(false, err);
        try {
            Map<String, Object> root = loadRoot(home);
            Map<String, Object> users = MiniJson.obj(root.get("users"));
            String existingKey = findUserName(users, name);
            Map<String, Object> u = existingKey != null ? MiniJson.obj(users.get(existingKey)) : null;
            if (register) {
                if (u != null) return new Result(false, "该账号已存在（不区分大小写与全半角），请直接登录");
                byte[] salt = new byte[16];
                RNG.nextBytes(salt);
                byte[] hash = pbkdf2(pass.toCharArray(), salt, ITER, 32);
                Map<String, Object> obj = new LinkedHashMap<String, Object>();
                obj.put("salt", encode(salt, STD, true));
                obj.put("hash", encode(hash, STD, true));
                obj.put("created", System.currentTimeMillis());
                users.put(name, obj);
                root.put("users", users);
                saveRoot(home, root);
                return new Result(true, "注册成功，已自动登录");
            } else {
                if (u == null) return new Result(false, "账号不存在，请先注册");
                name = existingKey; // 登录统一落到注册时的原始账号名
                byte[] salt = decode(MiniJson.str(u.get("salt"), ""));
                byte[] want = decode(MiniJson.str(u.get("hash"), ""));
                byte[] got = pbkdf2(pass.toCharArray(), salt, ITER, want.length);
                if (!MessageDigest.isEqual(want, got)) return new Result(false, "密码不正确");
                return new Result(true, "登录成功");
            }
        } catch (Throwable t) {
            return new Result(false, "账号服务异常: " + t.getMessage());
        }
    }

    private static String tokenDigest(String name, String salt, String token) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((token + ":" + name + ":" + salt).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable t) { return null; }
    }

    private static String newToken() {
        byte[] b = new byte[24];
        RNG.nextBytes(b);
        return encode(b, URL, false);
    }

    /** Issues a fresh device token for the account and persists its salted digest. Returns the raw token or null. */
    public static synchronized String issueToken(File home, String name) {
        if (name == null || name.trim().isEmpty()) return null;
        name = name.trim();
        try {
            Map<String, Object> root = loadRoot(home);
            Map<String, Object> users = MiniJson.obj(root.get("users"));
            String key = findUserName(users, name);
            Map<String, Object> u = key == null ? null : MiniJson.obj(users.get(key));
            if (u == null) return null;
            name = key;
            String token = newToken();
            String digest = tokenDigest(name, MiniJson.str(u.get("salt"), ""), token);
            if (digest == null) return null;
            u.put("tokenHash", digest);
            u.put("tokenIssuedAt", System.currentTimeMillis());
            users.put(name, u);
            root.put("users", users);
            saveRoot(home, root);
            return token;
        } catch (Throwable t) { return null; }
    }

    public static synchronized boolean verifyToken(File home, String name, String token) {
        if (name == null || token == null || token.isEmpty()) return false;
        try {
            Map<String, Object> root = loadRoot(home);
            Map<String, Object> users = MiniJson.obj(root.get("users"));
            String key = findUserName(users, name);
            if (key == null) return false;
            Map<String, Object> u = MiniJson.obj(users.get(key));
            String want = MiniJson.str(u.get("tokenHash"), "");
            String got = tokenDigest(key, MiniJson.str(u.get("salt"), ""), token);
            if (want.isEmpty() || got == null) return false;
            return MessageDigest.isEqual(want.getBytes(StandardCharsets.UTF_8), got.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable t) { return false; }
    }

    public static synchronized void revokeToken(File home, String name) {
        if (name == null || name.trim().isEmpty()) return;
        try {
            Map<String, Object> root = loadRoot(home);
            Map<String, Object> users = MiniJson.obj(root.get("users"));
            String key = findUserName(users, name);
            if (key == null) return;
            Map<String, Object> u = MiniJson.obj(users.get(key));
            u.remove("tokenHash");
            u.remove("tokenIssuedAt");
            users.put(key, u);
            root.put("users", users);
            saveRoot(home, root);
        } catch (Throwable ignored) {}
    }

    /** Writes config/session.json compatible with the game's Session reader. */
    public static void writeSession(File home, String name, boolean remember, String token) {
        try {
            File f = sessionFile(home);
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            Map<String, Object> root = new LinkedHashMap<String, Object>();
            root.put("username", name == null ? "" : name);
            root.put("remember", remember);
            if (remember && token != null && !token.isEmpty()) root.put("token", token);
            HotUpdater.writeText(f, MiniJson.stringify(root));
        } catch (Throwable ignored) {}
    }

    public static void clearSession(File home) {
        try { sessionFile(home).delete(); } catch (Throwable ignored) {}
    }

    public static String savedToken(File home) {
        try {
            File f = sessionFile(home);
            if (!f.exists()) return "";
            Map<String, Object> m = MiniJson.obj(MiniJson.parse(HotUpdater.readText(f)));
            return Boolean.TRUE.equals(m.get("remember")) ? MiniJson.str(m.get("token"), "") : "";
        } catch (Throwable t) { return ""; }
    }

    public static String savedUsername(File home) {
        try {
            File f = sessionFile(home);
            if (!f.exists()) return "";
            Map<String, Object> m = MiniJson.obj(MiniJson.parse(HotUpdater.readText(f)));
            return MiniJson.str(m.get("username"), "");
        } catch (Throwable t) { return ""; }
    }

    /** Returns the remembered username when session.json holds a valid device token, otherwise "". */
    public static String tryAutoLogin(File home) {
        try {
            File f = sessionFile(home);
            if (!f.exists()) return "";
            Map<String, Object> m = MiniJson.obj(MiniJson.parse(HotUpdater.readText(f)));
            String name = MiniJson.str(m.get("username"), "").trim();
            String token = MiniJson.str(m.get("token"), "");
            boolean remember = Boolean.TRUE.equals(m.get("remember"));
            if (!name.isEmpty() && remember && !token.isEmpty() && verifyToken(home, name, token)) return name;
        } catch (Throwable ignored) {}
        return "";
    }

    // ---------------------------------------------------------------- account management (1.9.1)
    public static final class AccountInfo {
        public String name = "";
        public long created = 0L;
        public long tokenIssuedAt = 0L;
        public boolean remember = false;
        public boolean current = false;
    }

    /** Lists all locally registered accounts, marking the active account and remembered-token state. */
    public static synchronized java.util.List<AccountInfo> listAccounts(File home, String currentUser) {
        java.util.List<AccountInfo> out = new java.util.ArrayList<AccountInfo>();
        try {
            Map<String, Object> users = MiniJson.obj(loadRoot(home).get("users"));
            String curKey = currentUser == null || currentUser.trim().isEmpty() ? "" : nameKey(currentUser);
            for (Map.Entry<String, Object> e : users.entrySet()) {
                Map<String, Object> u = MiniJson.obj(e.getValue());
                AccountInfo a = new AccountInfo();
                a.name = e.getKey();
                a.created = MiniJson.num(u.get("created"), 0L);
                a.tokenIssuedAt = MiniJson.num(u.get("tokenIssuedAt"), 0L);
                a.remember = !MiniJson.str(u.get("tokenHash"), "").isEmpty();
                a.current = !curKey.isEmpty() && nameKey(a.name).equals(curKey);
                out.add(a);
            }
            java.util.Collections.sort(out, new java.util.Comparator<AccountInfo>() {
                @Override public int compare(AccountInfo x, AccountInfo y) {
                    if (x.created != y.created) return x.created < y.created ? -1 : 1;
                    return x.name.compareToIgnoreCase(y.name);
                }
            });
        } catch (Throwable ignored) {}
        return out;
    }

    private static boolean passwordMatches(Map<String, Object> u, String pass) {
        if (u == null || pass == null) return false;
        try {
            byte[] salt = decode(MiniJson.str(u.get("salt"), ""));
            byte[] want = decode(MiniJson.str(u.get("hash"), ""));
            byte[] got = pbkdf2(pass.toCharArray(), salt, ITER, want.length);
            return MessageDigest.isEqual(want, got);
        } catch (Throwable t) { return false; }
    }

    /** Changes a local account password after verifying the old password. Invalidates its saved auto-login token. */
    public static synchronized Result changePassword(File home, String name, String oldPass, String newPass) {
        name = name == null ? "" : name.trim();
        if (newPass == null || newPass.length() < 4) return new Result(false, "新密码至少 4 位");
        if (newPass.length() > 40) return new Result(false, "新密码过长");
        try {
            Map<String, Object> root = loadRoot(home);
            Map<String, Object> users = MiniJson.obj(root.get("users"));
            String key = findUserName(users, name);
            Map<String, Object> u = key == null ? null : MiniJson.obj(users.get(key));
            if (u == null) return new Result(false, "账号不存在");
            if (!passwordMatches(u, oldPass)) return new Result(false, "原密码不正确");
            byte[] salt = new byte[16];
            RNG.nextBytes(salt);
            byte[] hash = pbkdf2(newPass.toCharArray(), salt, ITER, 32);
            u.put("salt", encode(salt, STD, true));
            u.put("hash", encode(hash, STD, true));
            u.remove("tokenHash");
            u.remove("tokenIssuedAt");
            users.put(key, u);
            root.put("users", users);
            saveRoot(home, root);
            return new Result(true, "密码已修改");
        } catch (Throwable t) {
            return new Result(false, "修改密码失败：" + t.getMessage());
        }
    }

    /** Deletes a local account after verifying its password. */
    public static synchronized Result deleteAccount(File home, String name, String pass) {
        name = name == null ? "" : name.trim();
        try {
            Map<String, Object> root = loadRoot(home);
            Map<String, Object> users = MiniJson.obj(root.get("users"));
            String key = findUserName(users, name);
            Map<String, Object> u = key == null ? null : MiniJson.obj(users.get(key));
            if (u == null) return new Result(false, "账号不存在");
            if (!passwordMatches(u, pass)) return new Result(false, "密码不正确，无法注销账号");
            users.remove(key);
            root.put("users", users);
            saveRoot(home, root);
            String sess = savedUsername(home);
            if (!sess.isEmpty() && nameKey(sess).equals(nameKey(key))) clearSession(home);
            return new Result(true, "账号已注销");
        } catch (Throwable t) {
            return new Result(false, "注销账号失败：" + t.getMessage());
        }
    }

    // ---------------------------------------------------------------- crypto & base64
    public static byte[] pbkdf2(char[] pass, byte[] salt, int iterations, int bytes) throws Exception {
        try {
            PBEKeySpec spec = new PBEKeySpec(pass, salt, iterations, bytes * 8);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Throwable unsupported) {
            Mac mac = Mac.getInstance("HmacSHA256");
            byte[] key = new String(pass).getBytes(StandardCharsets.UTF_8);
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            int hLen = 32, blocks = (bytes + hLen - 1) / hLen;
            byte[] out = new byte[blocks * hLen];
            byte[] saltBlock = new byte[salt.length + 4];
            System.arraycopy(salt, 0, saltBlock, 0, salt.length);
            for (int b = 0; b < blocks; b++) {
                saltBlock[salt.length] = (byte) ((b + 1) >>> 24);
                saltBlock[salt.length + 1] = (byte) ((b + 1) >>> 16);
                saltBlock[salt.length + 2] = (byte) ((b + 1) >>> 8);
                saltBlock[salt.length + 3] = (byte) (b + 1);
                byte[] u = mac.doFinal(saltBlock), t = u.clone();
                for (int i = 1; i < iterations; i++) { u = mac.doFinal(u); for (int k = 0; k < t.length; k++) t[k] ^= u[k]; }
                System.arraycopy(t, 0, out, b * hLen, hLen);
            }
            byte[] r = new byte[bytes];
            System.arraycopy(out, 0, r, 0, bytes);
            return r;
        }
    }

    private static String encode(byte[] d, char[] table, boolean pad) {
        if (d == null) return "";
        StringBuilder sb = new StringBuilder((d.length + 2) / 3 * 4);
        int i = 0;
        while (i + 2 < d.length) {
            int n = ((d[i] & 0xff) << 16) | ((d[i + 1] & 0xff) << 8) | (d[i + 2] & 0xff);
            sb.append(table[(n >>> 18) & 63]).append(table[(n >>> 12) & 63]).append(table[(n >>> 6) & 63]).append(table[n & 63]);
            i += 3;
        }
        int rem = d.length - i;
        if (rem == 1) {
            int n = (d[i] & 0xff) << 16;
            sb.append(table[(n >>> 18) & 63]).append(table[(n >>> 12) & 63]);
            if (pad) sb.append("==");
        } else if (rem == 2) {
            int n = ((d[i] & 0xff) << 16) | ((d[i + 1] & 0xff) << 8);
            sb.append(table[(n >>> 18) & 63]).append(table[(n >>> 12) & 63]).append(table[(n >>> 6) & 63]);
            if (pad) sb.append('=');
        }
        return sb.toString();
    }

    private static byte[] decode(String s) {
        if (s == null) return new byte[0];
        int n = s.length();
        byte[] out = new byte[n * 3 / 4 + 3];
        int acc = 0, bits = 0, len = 0;
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            int v;
            if (c >= 'A' && c <= 'Z') v = c - 'A';
            else if (c >= 'a' && c <= 'z') v = c - 'a' + 26;
            else if (c >= '0' && c <= '9') v = c - '0' + 52;
            else if (c == '+' || c == '-') v = 62;
            else if (c == '/' || c == '_') v = 63;
            else continue;
            acc = (acc << 6) | v; bits += 6;
            if (bits >= 8) { bits -= 8; out[len++] = (byte) ((acc >>> bits) & 0xff); }
        }
        byte[] r = new byte[len];
        System.arraycopy(out, 0, r, 0, len);
        return r;
    }
}