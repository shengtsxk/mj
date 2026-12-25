package inkrealm.core;

/**
 * Dependency-free Base64 codec. Android API 24/25 lacks java.util.Base64, so the account, session and voice
 * code use this tiny implementation instead of the JDK class.
 */
public final class B64 {
    private static final char[] STD = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();
    private static final char[] URL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray();
    private B64() {}

    public static String encode(byte[] data) { return encode(data, STD, true); }
    public static String encodeUrl(byte[] data) { return encode(data, URL, false); }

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

    public static byte[] decode(String s) {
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
            else continue; // '=' padding and whitespace are ignored
            acc = (acc << 6) | v;
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                out[len++] = (byte) ((acc >>> bits) & 0xff);
            }
        }
        byte[] r = new byte[len];
        System.arraycopy(out, 0, r, 0, len);
        return r;
    }
}