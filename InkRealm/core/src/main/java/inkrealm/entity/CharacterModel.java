package inkrealm.entity;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Voxel character model made of colored boxes, defined in character space:
 * origin at the feet, +Y up, +Z forward (the direction the character faces), +X across.
 * Uploaded via the launcher (config/models/*.json, active one copied to config/character.json).
 */
public final class CharacterModel {
    public static final class Part {
        public String name = "";
        /** leg_l / leg_r / arm_l / arm_r / body / head / extra — decides the walk-cycle animation. */
        public String kind = "extra";
        public float px, py, pz;          // pivot (joint) position
        public float ox, oy, oz;          // box centre offset from the pivot
        public float sx = 0.2f, sy = 0.2f, sz = 0.2f;
        public float r = 0.5f, g = 0.5f, b = 0.5f;
        /** Optional explicit swing multiplier for extra parts (0 = infer from kind). */
        public float swing = 0f;

        public float anim(float walk) {
            if (Math.abs(swing) > 0.0001f) return walk * swing;
            if ("leg_l".equals(kind)) return walk;
            if ("leg_r".equals(kind)) return -walk;
            if ("arm_l".equals(kind)) return -walk * 0.8f;
            if ("arm_r".equals(kind)) return walk * 0.8f;
            if ("head".equals(kind)) return 0f;
            return 0f;
        }
    }

    public String name = "墨客";
    public final java.util.ArrayList<Part> parts = new java.util.ArrayList<Part>();

    public static final String[] PRESET_NAMES = {"墨客 · 斗笠游侠（默认）", "朱衣 · 江湖侠女", "青衫 · 寒窗书生", "墨狼 · 山野化身"};

    private static Part part(String name, String kind, float px, float py, float pz, float ox, float oy, float oz,
                             float sx, float sy, float sz, float r, float g, float b) {
        Part p = new Part();
        p.name = name; p.kind = kind; p.px = px; p.py = py; p.pz = pz;
        p.ox = ox; p.oy = oy; p.oz = oz; p.sx = sx; p.sy = sy; p.sz = sz; p.r = r; p.g = g; p.b = b;
        return p;
    }

    public static CharacterModel preset(int idx) {
        CharacterModel m = new CharacterModel();
        float[] pants = {0.16f, 0.18f, 0.20f};
        float[] skin = {0.89f, 0.84f, 0.75f};
        float[] hat = {0.45f, 0.38f, 0.28f};
        float[] darkHat = {0.30f, 0.25f, 0.19f};
        switch (Math.max(0, Math.min(3, idx))) {
            case 1: { // 朱衣侠女
                m.name = "朱衣侠女";
                float[] robe = {0.66f, 0.15f, 0.13f};
                float[] robeD = {0.52f, 0.11f, 0.10f};
                float[] hair = {0.09f, 0.08f, 0.09f};
                m.parts.add(part("左腿", "leg_l", -0.12f, 0.72f, 0, 0, -0.36f, 0, 0.21f, 0.72f, 0.23f, pants[0], pants[1], pants[2]));
                m.parts.add(part("右腿", "leg_r", 0.12f, 0.72f, 0, 0, -0.36f, 0, 0.21f, 0.72f, 0.23f, pants[0], pants[1], pants[2]));
                m.parts.add(part("长裙", "body", 0, 0.62f, 0, 0, 0.16f, 0, 0.56f, 0.44f, 0.34f, robe[0], robe[1], robe[2]));
                m.parts.add(part("衣身", "body", 0, 1.08f, 0, 0.015f, 0.06f, 0, 0.46f, 0.62f, 0.28f, robeD[0], robeD[1], robeD[2]));
                m.parts.add(part("交领", "body", 0, 1.34f, 0.14f, 0, 0, 0, 0.26f, 0.14f, 0.05f, 0.93f, 0.88f, 0.80f));
                m.parts.add(part("腰带", "body", 0, 0.86f, 0, 0, 0, 0.01f, 0.50f, 0.09f, 0.31f, 0.14f, 0.12f, 0.12f));
                m.parts.add(part("左臂", "arm_l", -0.32f, 1.32f, 0, 0, -0.29f, 0, 0.18f, 0.60f, 0.21f, robe[0], robe[1], robe[2]));
                m.parts.add(part("右臂", "arm_r", 0.32f, 1.32f, 0, 0, -0.29f, 0, 0.18f, 0.60f, 0.21f, robe[0], robe[1], robe[2]));
                m.parts.add(part("头", "head", 0, 1.58f, 0, 0, 0.19f, 0, 0.38f, 0.40f, 0.38f, skin[0], skin[1], skin[2]));
                m.parts.add(part("发髻", "head", 0, 1.80f, -0.04f, 0, 0.06f, 0, 0.24f, 0.22f, 0.24f, hair[0], hair[1], hair[2]));
                m.parts.add(part("长发", "head", 0, 1.60f, -0.16f, 0, -0.12f, 0, 0.36f, 0.62f, 0.12f, hair[0], hair[1], hair[2]));
                m.parts.add(part("发簪", "head", 0.10f, 1.88f, 0.02f, 0, 0, 0, 0.30f, 0.045f, 0.045f, 0.86f, 0.72f, 0.36f));
                break;
            }
            case 2: { // 青衫书生
                m.name = "青衫书生";
                float[] robe = {0.27f, 0.46f, 0.41f};
                float[] robeD = {0.20f, 0.36f, 0.33f};
                float[] black = {0.10f, 0.11f, 0.12f};
                m.parts.add(part("左腿", "leg_l", -0.13f, 0.74f, 0, 0, -0.37f, 0, 0.23f, 0.74f, 0.25f, pants[0], pants[1], pants[2]));
                m.parts.add(part("右腿", "leg_r", 0.13f, 0.74f, 0, 0, -0.37f, 0, 0.23f, 0.74f, 0.25f, pants[0], pants[1], pants[2]));
                m.parts.add(part("青衫", "body", 0, 1.06f, 0, 0.01f, 0.06f, 0, 0.52f, 0.70f, 0.31f, robe[0], robe[1], robe[2]));
                m.parts.add(part("下摆", "body", 0, 0.72f, 0, 0, 0.06f, 0, 0.56f, 0.36f, 0.34f, robeD[0], robeD[1], robeD[2]));
                m.parts.add(part("白领", "body", 0, 1.38f, 0.01f, 0, 0, 0, 0.30f, 0.12f, 0.33f, 0.92f, 0.90f, 0.84f));
                m.parts.add(part("左臂", "arm_l", -0.36f, 1.36f, 0, 0, -0.30f, 0, 0.20f, 0.62f, 0.23f, robeD[0], robeD[1], robeD[2]));
                m.parts.add(part("右臂", "arm_r", 0.36f, 1.36f, 0, 0, -0.30f, 0, 0.20f, 0.62f, 0.23f, robeD[0], robeD[1], robeD[2]));
                m.parts.add(part("头", "head", 0, 1.62f, 0, 0, 0.20f, 0, 0.42f, 0.42f, 0.42f, skin[0], skin[1], skin[2]));
                m.parts.add(part("方巾", "head", 0, 1.88f, -0.01f, 0, 0.09f, 0, 0.46f, 0.26f, 0.46f, black[0], black[1], black[2]));
                m.parts.add(part("束发带", "head", 0, 1.80f, 0.0f, 0, 0, 0, 0.44f, 0.05f, 0.44f, 0.78f, 0.74f, 0.60f));
                break;
            }
            case 3: { // 墨狼化身
                m.name = "墨狼";
                float[] fur = {0.19f, 0.20f, 0.23f};
                float[] furL = {0.29f, 0.30f, 0.34f};
                m.parts.add(part("左后腿", "leg_l", -0.16f, 0.70f, 0, 0, -0.35f, 0, 0.21f, 0.70f, 0.25f, fur[0], fur[1], fur[2]));
                m.parts.add(part("右后腿", "leg_r", 0.16f, 0.70f, 0, 0, -0.35f, 0, 0.21f, 0.70f, 0.25f, fur[0], fur[1], fur[2]));
                m.parts.add(part("躯干", "body", 0, 1.06f, 0, 0.01f, 0.04f, 0, 0.50f, 0.66f, 0.32f, fur[0], fur[1], fur[2]));
                m.parts.add(part("胸毛", "body", 0, 1.24f, 0.15f, 0, 0, 0, 0.32f, 0.36f, 0.08f, furL[0], furL[1], furL[2]));
                m.parts.add(part("左前爪", "arm_l", -0.34f, 1.32f, 0.04f, 0, -0.28f, 0, 0.19f, 0.58f, 0.23f, fur[0], fur[1], fur[2]));
                m.parts.add(part("右前爪", "arm_r", 0.34f, 1.32f, 0.04f, 0, -0.28f, 0, 0.19f, 0.58f, 0.23f, fur[0], fur[1], fur[2]));
                m.parts.add(part("头", "head", 0, 1.58f, 0.05f, 0, 0.18f, 0.02f, 0.42f, 0.38f, 0.44f, fur[0], fur[1], fur[2]));
                m.parts.add(part("吻部", "head", 0, 1.56f, 0.30f, 0, -0.02f, 0.08f, 0.22f, 0.18f, 0.22f, furL[0], furL[1], furL[2]));
                m.parts.add(part("左耳", "head", -0.15f, 1.82f, 0.02f, 0, 0.08f, 0, 0.11f, 0.22f, 0.06f, fur[0], fur[1], fur[2]));
                m.parts.add(part("右耳", "head", 0.15f, 1.82f, 0.02f, 0, 0.08f, 0, 0.11f, 0.22f, 0.06f, fur[0], fur[1], fur[2]));
                Part tail = part("尾巴", "extra", 0, 0.86f, -0.16f, 0, -0.22f, -0.20f, 0.16f, 0.56f, 0.18f, fur[0], fur[1], fur[2]);
                tail.swing = 0.55f;
                m.parts.add(tail);
                break;
            }
            default: { // 墨客（默认）
                m.name = "墨客";
                float[] robe = {0.64f, 0.24f, 0.18f};
                float[] robeD = {0.52f, 0.19f, 0.15f};
                m.parts.add(part("左腿", "leg_l", -0.14f, 0.78f, 0, 0, -0.39f, 0, 0.24f, 0.78f, 0.26f, pants[0], pants[1], pants[2]));
                m.parts.add(part("右腿", "leg_r", 0.14f, 0.78f, 0, 0, -0.39f, 0, 0.24f, 0.78f, 0.26f, pants[0], pants[1], pants[2]));
                m.parts.add(part("长袍", "body", 0, 1.12f, 0, 0, 0, 0, 0.52f, 0.74f, 0.30f, robe[0] * 0.94f, robe[1] * 0.94f, robe[2] * 0.94f));
                m.parts.add(part("内领", "body", 0, 1.42f, 0.035f, 0, 0, 0, 0.30f, 0.14f, 0.28f, skin[0], skin[1], skin[2]));
                m.parts.add(part("左臂", "arm_l", -0.37f, 1.40f, 0, 0, -0.32f, 0, 0.20f, 0.66f, 0.24f, robeD[0], robeD[1], robeD[2]));
                m.parts.add(part("右臂", "arm_r", 0.37f, 1.40f, 0, 0, -0.32f, 0, 0.20f, 0.66f, 0.24f, robeD[0], robeD[1], robeD[2]));
                m.parts.add(part("头", "head", 0, 1.66f, 0, 0, 0, 0, 0.42f, 0.44f, 0.42f, skin[0], skin[1], skin[2]));
                m.parts.add(part("斗笠", "head", 0, 1.89f, 0, 0, 0, 0, 0.82f, 0.075f, 0.82f, hat[0], hat[1], hat[2]));
                m.parts.add(part("笠顶", "head", 0, 1.96f, 0, 0, 0, 0, 0.40f, 0.16f, 0.40f, darkHat[0], darkHat[1], darkHat[2]));
                m.parts.add(part("飘带", "body", 0, 1.50f, 0.16f, 0, 0, 0, 0.16f, 0.10f, 0.06f, Math.min(1f, robe[0] + 0.15f), Math.min(1f, robe[1] + 0.12f), Math.min(1f, robe[2] + 0.10f)));
                break;
            }
        }
        return m;
    }

    public static CharacterModel defaultModel() { return preset(0); }

    /** Reads config/character.json; any missing/invalid file falls back to the default wanderer. */
    public static CharacterModel loadActive(FileHandle configDir) {
        try {
            if (configDir != null) {
                FileHandle f = configDir.child("character.json");
                if (f.exists()) {
                    CharacterModel m = parse(f.readString("UTF-8"));
                    if (m != null && !m.parts.isEmpty()) return m;
                }
            }
        } catch (Throwable ignored) {}
        return defaultModel();
    }

    public static CharacterModel parse(String json) {
        try {
            JsonValue root = new JsonReader().parse(json);
            if (root == null) return null;
            CharacterModel m = new CharacterModel();
            m.name = root.getString("name", "自定模型");
            JsonValue parts = root.get("parts");
            if (parts == null || !parts.isArray()) return null;
            for (JsonValue pv = parts.child; pv != null && m.parts.size() < 80; pv = pv.next) {
                Part p = new Part();
                p.name = pv.getString("name", "部件");
                p.kind = pv.getString("kind", "extra");
                JsonValue pv3 = pv.get("pivot");
                if (pv3 != null && pv3.size >= 3) { p.px = pv3.getFloat(0); p.py = pv3.getFloat(1); p.pz = pv3.getFloat(2); }
                JsonValue of = pv.get("offset");
                if (of != null && of.size >= 3) { p.ox = of.getFloat(0); p.oy = of.getFloat(1); p.oz = of.getFloat(2); }
                JsonValue sz = pv.get("size");
                if (sz != null && sz.size >= 3) {
                    p.sx = clamp(sz.getFloat(0), 0.02f, 3f); p.sy = clamp(sz.getFloat(1), 0.02f, 3f); p.sz = clamp(sz.getFloat(2), 0.02f, 3f);
                }
                JsonValue c = pv.get("color");
                if (c != null && c.size >= 3) { p.r = clamp(c.getFloat(0), 0f, 1f); p.g = clamp(c.getFloat(1), 0f, 1f); p.b = clamp(c.getFloat(2), 0f, 1f); }
                p.swing = pv.getFloat("swing", 0f);
                m.parts.add(p);
            }
            if (m.parts.isEmpty()) return null;
            return m;
        } catch (Throwable ignored) { return null; }
    }

    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }

    /** Serialises to the documented JSON format (pretty printed). */
    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"name\": \"").append(esc(name)).append("\",\n  \"parts\": [\n");
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            sb.append("    {")
              .append("\"name\": \"").append(esc(p.name)).append("\", ")
              .append("\"kind\": \"").append(esc(p.kind)).append("\", ")
              .append("\"pivot\": [").append(f(p.px)).append(", ").append(f(p.py)).append(", ").append(f(p.pz)).append("], ")
              .append("\"offset\": [").append(f(p.ox)).append(", ").append(f(p.oy)).append(", ").append(f(p.oz)).append("], ")
              .append("\"size\": [").append(f(p.sx)).append(", ").append(f(p.sy)).append(", ").append(f(p.sz)).append("], ")
              .append("\"color\": [").append(f(p.r)).append(", ").append(f(p.g)).append(", ").append(f(p.b)).append("]");
            if (Math.abs(p.swing) > 0.0001f) sb.append(", \"swing\": ").append(f(p.swing));
            sb.append("}").append(i < parts.size() - 1 ? ",\n" : "\n");
        }
        sb.append("  ]\n}\n");
        return sb.toString();
    }

    private static String f(float v) {
        String s = String.format(java.util.Locale.US, "%.3f", v);
        if (s.indexOf('.') >= 0) { while (s.endsWith("0")) s = s.substring(0, s.length() - 1); if (s.endsWith(".")) s = s.substring(0, s.length() - 1); }
        return s;
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}