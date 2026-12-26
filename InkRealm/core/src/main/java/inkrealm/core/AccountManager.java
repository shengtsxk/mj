package inkrealm.core;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Local account registry used when the game is launched without the desktop launcher (e.g. Android). */
public final class AccountManager {
    public static final class Result {
        public final boolean ok;
        public final String message;
        public Result(boolean ok, String message) { this.ok = ok; this.message = message; }
    }
    private static final int ITER = 90000;
    private static final SecureRandom RNG = new SecureRandom();

    private AccountManager() {}

    /** 账号名归一化键：去首尾空白、全半角统一（NFKC）、英文不区分大小写；防止 Alice / alice / Ａｌｉｃｅ 重名。 */
    public static String nameKey(String n) {
        if (n == null) return "";
        String s = n.trim();
        try { s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC); } catch (Throwable ignored) {}
        return s.toLowerCase(java.util.Locale.ROOT);
    }

    /** 在本地账号表中查找已存在的账号，优先精确匹配，其次按归一化键匹配；返回原始键名或 null。 */
    private static String findUserName(Map<String, JsonValue> users, String name) {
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

    public static Result authenticate(String name, String pass, boolean register) {
        name = name == null ? "" : name.trim();
        String err = validate(name, pass);
        if (err != null) return new Result(false, err);
        try {
            Map<String, JsonValue> users = loadUsers();
            String existingKey = findUserName(users, name);
            JsonValue u = existingKey == null ? null : users.get(existingKey);
            if (register) {
                if (u != null) return new Result(false, "该账号已存在（不区分大小写与全半角），请直接登录");
                byte[] salt = new byte[16];
                RNG.nextBytes(salt);
                byte[] hash = pbkdf2(pass.toCharArray(), salt, ITER, 32);
                com.badlogic.gdx.utils.JsonValue obj = new com.badlogic.gdx.utils.JsonValue(JsonValue.ValueType.object);
                obj.addChild("salt", new JsonValue(B64.encode(salt)));
                obj.addChild("hash", new JsonValue(B64.encode(hash)));
                obj.addChild("created", new JsonValue(System.currentTimeMillis()));
                users.put(name, obj);
                saveUsers(users);
                return new Result(true, "注册成功");
            } else {
                if (u == null) return new Result(false, "账号不存在，请先注册");
                name = existingKey; // 登录统一落到注册时的原始账号名
                byte[] salt = B64.decode(u.getString("salt"));
                byte[] want = B64.decode(u.getString("hash"));
                byte[] got = pbkdf2(pass.toCharArray(), salt, ITER, want.length);
                if (!MessageDigest.isEqual(want, got)) return new Result(false, "密码不正确");
                return new Result(true, "登录成功");
            }
        } catch (Throwable t) {
            return new Result(false, "账号服务异常: " + t.getMessage());
        }
    }

    /** 已通过山河中枢验证的账号：在本机新建或更新密码档案（保留已有本地资料），返回规范化后的账号名。 */
    public static synchronized Result provisionCloud(String name, String pass) {
        name = name == null ? "" : name.trim();
        if (name.length() < 2 || name.length() > 16) return new Result(false, "账号长度需为 2–16 个字符");
        if (pass == null || pass.length() < 4) return new Result(false, "密码至少 4 位");
        try {
            Map<String, JsonValue> users = loadUsers();
            String existingKey = findUserName(users, name);
            String canonical = existingKey == null ? name : existingKey;
            JsonValue obj = existingKey == null ? null : users.get(existingKey);
            if (obj == null) obj = new com.badlogic.gdx.utils.JsonValue(JsonValue.ValueType.object);
            byte[] salt = new byte[16];
            RNG.nextBytes(salt);
            byte[] hash = pbkdf2(pass.toCharArray(), salt, ITER, 32);
            obj.remove("salt"); obj.remove("hash"); obj.remove("tokenHash"); obj.remove("tokenIssuedAt");
            obj.addChild("salt", new JsonValue(B64.encode(salt)));
            obj.addChild("hash", new JsonValue(B64.encode(hash)));
            if (!obj.has("created")) obj.addChild("created", new JsonValue(System.currentTimeMillis()));
            users.put(canonical, obj);
            saveUsers(users);
            return new Result(true, canonical);
        } catch (Throwable t) {
            return new Result(false, "本机账号建档失败: " + t.getMessage());
        }
    }

    private static Map<String, JsonValue> loadUsers() {
        Map<String, JsonValue> map = new LinkedHashMap<String, JsonValue>();
        try {
            com.badlogic.gdx.files.FileHandle f = PlatformHost.get().dataFile("config/accounts.json");
            if (!f.exists()) return map;
            JsonValue root = new JsonReader().parse(f.readString("UTF-8"));
            JsonValue users = root.get("users");
            if (users != null) for (JsonValue v = users.child; v != null; v = v.next) map.put(v.name, v);
        } catch (Throwable ignored) {}
        return map;
    }

    private static void saveUsers(Map<String, JsonValue> users) {
        com.badlogic.gdx.utils.JsonValue root = new com.badlogic.gdx.utils.JsonValue(JsonValue.ValueType.object);
        com.badlogic.gdx.utils.JsonValue us = new com.badlogic.gdx.utils.JsonValue(JsonValue.ValueType.object);
        for (Map.Entry<String, JsonValue> e : users.entrySet()) us.addChild(e.getKey(), e.getValue());
        root.addChild("users", us);
        try {
            com.badlogic.gdx.files.FileHandle f = PlatformHost.get().dataFile("config/accounts.json");
            f.parent().mkdirs();
            f.writeString(root.prettyPrint(JsonWriter.OutputType.json, 100), false, "UTF-8");
        } catch (Throwable ignored) {}
    }


    // ================================================================ account management
    public static final class AccountInfo {
        public String name = "";
        public long created = 0L;
        public boolean remember = false;
        public boolean current = false;
    }

    /** Lists locally saved accounts (newest creation last), marking the active session and auto-login state. */
    public static synchronized java.util.List<AccountInfo> listAccounts() {
        java.util.List<AccountInfo> out = new java.util.ArrayList<AccountInfo>();
        try {
            Map<String, JsonValue> users = loadUsers();
            String cur = Session.username == null ? "" : Session.username;
            String curKey = cur.isEmpty() ? "" : nameKey(cur);
            for (Map.Entry<String, JsonValue> e : users.entrySet()) {
                JsonValue u = e.getValue();
                AccountInfo a = new AccountInfo();
                a.name = e.getKey();
                a.created = u.getLong("created", 0L);
                a.remember = u.has("tokenHash") && !u.getString("tokenHash", "").isEmpty();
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

    private static boolean verifyStoredPassword(JsonValue u, String pass) {
        if (u == null || pass == null) return false;
        try {
            byte[] salt = B64.decode(u.getString("salt"));
            byte[] want = B64.decode(u.getString("hash"));
            byte[] got = pbkdf2(pass.toCharArray(), salt, ITER, want.length);
            return MessageDigest.isEqual(want, got);
        } catch (Throwable t) { return false; }
    }

    /** Changes an account password after verifying the old one; stored auto-login token is invalidated. */
    public static synchronized Result changePassword(String name, String oldPass, String newPass) {
        name = name == null ? "" : name.trim();
        if (newPass == null || newPass.length() < 4) return new Result(false, "新密码至少 4 位");
        if (newPass.length() > 40) return new Result(false, "新密码过长");
        try {
            Map<String, JsonValue> users = loadUsers();
            String key = findUserName(users, name);
            JsonValue u = key == null ? null : users.get(key);
            if (u == null) return new Result(false, "账号不存在");
            if (!verifyStoredPassword(u, oldPass)) return new Result(false, "原密码不正确");
            byte[] salt = new byte[16];
            RNG.nextBytes(salt);
            byte[] hash = pbkdf2(newPass.toCharArray(), salt, ITER, 32);
            u.remove("salt"); u.addChild("salt", new JsonValue(B64.encode(salt)));
            u.remove("hash"); u.addChild("hash", new JsonValue(B64.encode(hash)));
            u.remove("tokenHash"); u.remove("tokenIssuedAt");
            saveUsers(users);
            return new Result(true, "密码已修改，下次请使用新密码登录");
        } catch (Throwable t) {
            return new Result(false, "修改密码失败: " + t.getMessage());
        }
    }

    /** Deletes a local account after verifying its password. Active session must be cleared by caller. */
    public static synchronized Result deleteAccount(String name, String pass) {
        name = name == null ? "" : name.trim();
        try {
            Map<String, JsonValue> users = loadUsers();
            String key = findUserName(users, name);
            JsonValue u = key == null ? null : users.get(key);
            if (u == null) return new Result(false, "账号不存在");
            if (!verifyStoredPassword(u, pass)) return new Result(false, "密码不正确，无法删除账号");
            users.remove(key);
            saveUsers(users);
            return new Result(true, "账号已删除");
        } catch (Throwable t) {
            return new Result(false, "删除账号失败: " + t.getMessage());
        }
    }

    // ================================================================ auto-login device tokens
    private static final SecureRandom TOKEN_RNG = new SecureRandom();

    private static String tokenDigest(String name, String salt, String token) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((token + ":" + name + ":" + salt).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Issues (or re-issues) a device token for silent auto-login. Only a salted SHA-256 digest is persisted in
     * accounts.json; the raw token is returned to the caller and kept in the user's private session.json.
     * @param provided optional pre-generated token, or null to generate a fresh 192-bit token
     * @return the raw token, or null when the account does not exist locally
     */
    public static synchronized String issueToken(String name, String provided) {
        if (name == null || name.trim().isEmpty()) return null;
        name = name.trim();
        try {
            Map<String, JsonValue> users = loadUsers();
            String key = findUserName(users, name);
            if (key == null) return null;
            name = key;
            JsonValue u = users.get(name);
            if (u == null) return null;
            String token = provided;
            if (token == null || token.isEmpty()) {
                byte[] rnd = new byte[24];
                TOKEN_RNG.nextBytes(rnd);
                token = B64.encodeUrl(rnd);
            }
            String digest = tokenDigest(name, u.getString("salt", ""), token);
            if (digest == null) return null;
            u.remove("tokenHash");
            u.addChild("tokenHash", new JsonValue(digest));
            u.remove("tokenIssuedAt");
            u.addChild("tokenIssuedAt", new JsonValue(System.currentTimeMillis()));
            saveUsers(users);
            return token;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Verifies a stored device token against the salted digest bound to the account. */
    public static synchronized boolean verifyToken(String name, String token) {
        if (name == null || token == null || token.isEmpty()) return false;
        try {
            Map<String, JsonValue> users = loadUsers();
            String key = findUserName(users, name);
            if (key == null) return false;
            JsonValue u = users.get(key);
            if (u == null || !u.has("tokenHash")) return false;
            String want = u.getString("tokenHash", "");
            String got = tokenDigest(key, u.getString("salt", ""), token);
            if (want.isEmpty() || got == null) return false;
            return MessageDigest.isEqual(want.getBytes(java.nio.charset.StandardCharsets.UTF_8), got.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Throwable t) {
            return false;
        }
    }

    public static synchronized boolean hasToken(String name) {
        if (name == null) return false;
        try {
            Map<String, JsonValue> users = loadUsers();
            String key = findUserName(users, name);
            JsonValue u = key == null ? null : users.get(key);
            return u != null && u.has("tokenHash") && !u.getString("tokenHash", "").isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Revokes the device token (sign-out or opting out of auto-login). */
    public static synchronized void revokeToken(String name) {
        if (name == null || name.trim().isEmpty()) return;
        try {
            Map<String, JsonValue> users = loadUsers();
            String key = findUserName(users, name);
            JsonValue u = key == null ? null : users.get(key);
            if (u == null || !u.has("tokenHash")) return;
            u.remove("tokenHash");
            u.remove("tokenIssuedAt");
            saveUsers(users);
        } catch (Throwable ignored) {}
    }

    public static byte[] pbkdf2(char[] pass, byte[] salt, int iterations, int bytes) throws Exception {
        try {
            PBEKeySpec spec = new PBEKeySpec(pass, salt, iterations, bytes * 8);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return skf.generateSecret(spec).getEncoded();
        } catch (Throwable unsupported) {
            // Android 7 (API 24/25) does not ship PBKDF2WithHmacSHA256; compute the identical RFC 2898 output with Mac.
            return pbkdf2HmacSha256(pass, salt, iterations, bytes);
        }
    }

    /** Manual PBKDF2-HMAC-SHA256 (same output as SecretKeyFactory) for older Android runtimes. */
    private static byte[] pbkdf2HmacSha256(char[] pass, byte[] salt, int iterations, int bytes) throws Exception {
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        byte[] key = new String(pass).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        boolean allAscii = true;
        for (char c : pass) if (c > 0x7f) { allAscii = false; break; }
        if (allAscii) {
            key = new byte[pass.length];
            for (int i = 0; i < pass.length; i++) key[i] = (byte) pass[i];
        }
        mac.init(new javax.crypto.spec.SecretKeySpec(key, "HmacSHA256"));
        int hLen = 32;
        int blocks = (bytes + hLen - 1) / hLen;
        byte[] out = new byte[blocks * hLen];
        byte[] saltBlock = new byte[salt.length + 4];
        System.arraycopy(salt, 0, saltBlock, 0, salt.length);
        for (int b = 0; b < blocks; b++) {
            saltBlock[salt.length] = (byte) ((b + 1) >>> 24);
            saltBlock[salt.length + 1] = (byte) ((b + 1) >>> 16);
            saltBlock[salt.length + 2] = (byte) ((b + 1) >>> 8);
            saltBlock[salt.length + 3] = (byte) (b + 1);
            byte[] u = mac.doFinal(saltBlock);
            byte[] t = u.clone();
            for (int i = 1; i < iterations; i++) {
                u = mac.doFinal(u);
                for (int k = 0; k < t.length; k++) t[k] ^= u[k];
            }
            System.arraycopy(t, 0, out, b * hLen, hLen);
        }
        if (out.length == bytes) return out;
        byte[] r = new byte[bytes];
        System.arraycopy(out, 0, r, 0, bytes);
        return r;
    }
}
