package inkrealm.core;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import java.security.SecureRandom;

/**
 * Login session with optional silent auto-login.
 *
 * When the player enables "下次自动登录", a random 192-bit device token is stored in config/session.json and only
 * its SHA-256 digest is kept in config/accounts.json. Passwords are never written to disk: on the next launch the
 * token is verified locally and the session resumes without asking for the password again.
 */
public final class Session {
    public static String username = "";
    public static String password = "";
    public static boolean loggedIn = false;
    /** True when this session was resumed from a saved device token instead of a typed password. */
    public static boolean autoLoginUsed = false;
    private static final SecureRandom RNG = new SecureRandom();

    private Session() {}

    /** Called at game start; the desktop launcher passes credentials through environment variables. */
    public static void initFromEnvironment() { initFromEnvironment(true); }

    public static void initFromEnvironment(boolean allowAutoLogin) {
        username = ""; password = ""; loggedIn = false; autoLoginUsed = false;
        String u = System.getenv("INKREALM_USER");
        String p = System.getenv("INKREALM_PASS");
        // 1.5.0: desktop launcher performs the login itself (launcher login page) and hands over a verified
        // account + device token, so the game boots straight into the main menu without its own login screen.
        String skip = System.getenv("INKREALM_SKIP_LOGIN");
        String tok = System.getenv("INKREALM_TOKEN");
        if (u != null && !u.trim().isEmpty() && "1".equals(skip) && tok != null && !tok.isEmpty()) {
            username = u.trim();
            password = "";
            loggedIn = true;
            autoLoginUsed = true;
            lastToken = tok;
            return;
        }
        if (u != null && !u.trim().isEmpty() && p != null) {
            username = u.trim();
            password = p;
            loggedIn = true;
            // Launcher-supplied credentials also arm silent auto-login for the next direct start.
            String t = AccountManager.issueToken(username, newToken());
            if (t != null) { lastToken = t; writeSession(username, true, t); }
            else writeSession(username, false, "");
            return;
        }
        JsonValue saved = readSession();
        if (saved != null) {
            String name = saved.getString("username", "").trim();
            String token = saved.getString("token", "");
            boolean remember = saved.getBoolean("remember", false);
            if (!name.isEmpty()) username = name;
            if (allowAutoLogin && remember && !name.isEmpty() && !token.isEmpty() && AccountManager.verifyToken(name, token)) {
                username = name;
                password = "";
                loggedIn = true;
                autoLoginUsed = true;
                lastToken = token;
            }
        }
    }

    private static String lastToken = "";

    private static String newToken() {
        byte[] b = new byte[24];
        RNG.nextBytes(b);
        return B64.encodeUrl(b);
    }

    private static JsonValue readSession() {
        try {
            com.badlogic.gdx.files.FileHandle f = PlatformHost.get().dataFile("config/session.json");
            if (!f.exists()) return null;
            return new JsonReader().parse(f.readString("UTF-8"));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void writeSession(String name, boolean remember, String token) {
        try {
            JsonValue root = new JsonValue(JsonValue.ValueType.object);
            root.addChild("username", new JsonValue(name == null ? "" : name));
            root.addChild("remember", new JsonValue(remember));
            if (remember && token != null && !token.isEmpty()) root.addChild("token", new JsonValue(token));
            com.badlogic.gdx.files.FileHandle f = PlatformHost.get().dataFile("config/session.json");
            f.parent().mkdirs();
            f.writeString(root.prettyPrint(JsonWriter.OutputType.json, 90), false, "UTF-8");
        } catch (Throwable ignored) {}
    }

    /** Standard login that honours the current "auto login" switch in settings. */
    public static void login(String name, String pass) {
        login(name, pass, rememberByDefault);
    }

    /** Mirrors the "下次自动登录" preference in GameSettings so login() without an explicit flag behaves consistently. */
    public static boolean rememberByDefault = true;

    /**
     * @param remember when true a fresh device token is issued so the next launch can sign in silently.
     */
    public static void login(String name, String pass, boolean remember) {
        username = name; password = pass; loggedIn = true; autoLoginUsed = false;
        if (remember) {
            String t = AccountManager.issueToken(name, null);
            if (t != null) {
                lastToken = t;
                writeSession(name, true, t);
                return;
            }
        }
        AccountManager.revokeToken(name);
        lastToken = "";
        writeSession(name, false, "");
    }

    /** Changes the remember-me preference and (re)issues or revokes the device token for the active account. */
    public static void setRemember(boolean remember) {
        if (!loggedIn || username == null || username.isEmpty()) return;
        if (remember) {
            String t = lastToken;
            if (t == null || t.isEmpty() || !AccountManager.verifyToken(username, t)) {
                t = AccountManager.issueToken(username, null);
            }
            if (t != null) {
                lastToken = t;
                writeSession(username, true, t);
            }
        } else {
            AccountManager.revokeToken(username);
            lastToken = "";
            writeSession(username, false, "");
        }
    }

    public static boolean isRemembered() {
        JsonValue v = readSession();
        return v != null && v.getBoolean("remember", false) && v.has("token");
    }

    /** Temporarily step away from the session (used when switching accounts) without revoking the remembered account. */
    public static void clearInMemory() {
        loggedIn = false; password = ""; username = ""; autoLoginUsed = false;
    }

    /** Full sign-out: revoke the saved device token and delete the session file. */
    public static void logout() {
        if (username != null && !username.isEmpty()) AccountManager.revokeToken(username);
        loggedIn = false; password = ""; username = ""; autoLoginUsed = false; lastToken = "";
        try {
            PlatformHost.get().dataFile("config/session.json").delete();
        } catch (Throwable ignored) {}
    }
}