package inkrealm.launcher;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Character model format shared with the game (inkrealm.entity.CharacterModel):
 *   {"name":"...","parts":[{"name","kind","pivot":[x,y,z],"offset":[x,y,z],"size":[x,y,z],"color":[r,g,b],"swing"?}]}
 * Coordinates: origin at the feet, +Y up, +Z forward (facing direction), +X across.
 * The launcher validates imported files, keeps a library under config/models/ and copies the chosen model to
 * config/character.json, where the running game picks it up within a second.
 */
public final class LauncherModels {
    public static final class Part {
        String name, kind;
        float[] pivot, offset, size, color;
        float swing;
    }
    public static final class Model {
        String name;
        List<Part> parts = new ArrayList<Part>();
        String toJson() {
            StringBuilder sb = new StringBuilder();
            sb.append("{\n  \"name\": \"").append(esc(name)).append("\",\n  \"parts\": [\n");
            for (int i = 0; i < parts.size(); i++) {
                Part p = parts.get(i);
                sb.append("    {").append("\"name\": \"").append(esc(p.name)).append("\", ")
                  .append("\"kind\": \"").append(esc(p.kind)).append("\", ")
                  .append("\"pivot\": ").append(arr(p.pivot)).append(", ")
                  .append("\"offset\": ").append(arr(p.offset)).append(", ")
                  .append("\"size\": ").append(arr(p.size)).append(", ")
                  .append("\"color\": ").append(arr(p.color));
                if (Math.abs(p.swing) > 0.0001f) sb.append(", \"swing\": ").append(f(p.swing));
                sb.append("}").append(i < parts.size() - 1 ? ",\n" : "\n");
            }
            sb.append("  ]\n}\n");
            return sb.toString();
        }
    }

    private LauncherModels() {}

    private static String f(float v) {
        String s = String.format(java.util.Locale.US, "%.3f", v);
        if (s.indexOf('.') >= 0) { while (s.endsWith("0")) s = s.substring(0, s.length() - 1); if (s.endsWith(".")) s = s.substring(0, s.length() - 1); }
        return s;
    }
    private static String esc(String s) { return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\""); }
    private static String arr(float[] a) { return "[" + f(a[0]) + ", " + f(a[1]) + ", " + f(a[2]) + "]"; }
    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }

    private static Part part(String name, String kind, float px, float py, float pz, float ox, float oy, float oz,
                             float sx, float sy, float sz, float r, float g, float b) {
        Part p = new Part();
        p.name = name; p.kind = kind; p.pivot = new float[]{px, py, pz}; p.offset = new float[]{ox, oy, oz};
        p.size = new float[]{sx, sy, sz}; p.color = new float[]{r, g, b};
        return p;
    }

    /** Four built-in presets identical to inkrealm.entity.CharacterModel.preset(0..3). */
    public static List<Model> presets() {
        List<Model> out = new ArrayList<Model>();
        float[] pants = {0.16f, 0.18f, 0.20f};
        float[] skin = {0.89f, 0.84f, 0.75f};
        float[] hat = {0.45f, 0.38f, 0.28f};
        float[] darkHat = {0.30f, 0.25f, 0.19f};

        Model m0 = new Model(); m0.name = "墨客 • 斗笠游侠";
        float[] robe = {0.64f, 0.24f, 0.18f};
        m0.parts.add(part("左腿", "leg_l", -0.14f, 0.78f, 0, 0, -0.39f, 0, 0.24f, 0.78f, 0.26f, pants[0], pants[1], pants[2]));
        m0.parts.add(part("右腿", "leg_r", 0.14f, 0.78f, 0, 0, -0.39f, 0, 0.24f, 0.78f, 0.26f, pants[0], pants[1], pants[2]));
        m0.parts.add(part("长袍", "body", 0, 1.12f, 0, 0, 0, 0, 0.52f, 0.74f, 0.30f, robe[0] * 0.94f, robe[1] * 0.94f, robe[2] * 0.94f));
        m0.parts.add(part("内领", "body", 0, 1.42f, 0.035f, 0, 0, 0, 0.30f, 0.14f, 0.28f, skin[0], skin[1], skin[2]));
        m0.parts.add(part("左臂", "arm_l", -0.37f, 1.40f, 0, 0, -0.32f, 0, 0.20f, 0.66f, 0.24f, robe[0] * 0.82f, robe[1] * 0.82f, robe[2] * 0.82f));
        m0.parts.add(part("右臂", "arm_r", 0.37f, 1.40f, 0, 0, -0.32f, 0, 0.20f, 0.66f, 0.24f, robe[0] * 0.82f, robe[1] * 0.82f, robe[2] * 0.82f));
        m0.parts.add(part("头", "head", 0, 1.66f, 0, 0, 0, 0, 0.42f, 0.44f, 0.42f, skin[0], skin[1], skin[2]));
        m0.parts.add(part("斗笠", "head", 0, 1.89f, 0, 0, 0, 0, 0.82f, 0.075f, 0.82f, hat[0], hat[1], hat[2]));
        m0.parts.add(part("笠顶", "head", 0, 1.96f, 0, 0, 0, 0, 0.40f, 0.16f, 0.40f, darkHat[0], darkHat[1], darkHat[2]));
        m0.parts.add(part("飘带", "body", 0, 1.50f, 0.16f, 0, 0, 0, 0.16f, 0.10f, 0.06f, Math.min(1f, robe[0] + 0.15f), Math.min(1f, robe[1] + 0.12f), Math.min(1f, robe[2] + 0.10f)));
        out.add(m0);

        Model m1 = new Model(); m1.name = "朱衣 • 江湖侠女";
        float[] r1 = {0.66f, 0.15f, 0.13f}; float[] r1d = {0.52f, 0.11f, 0.10f}; float[] hair = {0.09f, 0.08f, 0.09f};
        m1.parts.add(part("左腿", "leg_l", -0.12f, 0.72f, 0, 0, -0.36f, 0, 0.21f, 0.72f, 0.23f, pants[0], pants[1], pants[2]));
        m1.parts.add(part("右腿", "leg_r", 0.12f, 0.72f, 0, 0, -0.36f, 0, 0.21f, 0.72f, 0.23f, pants[0], pants[1], pants[2]));
        m1.parts.add(part("长裙", "body", 0, 0.62f, 0, 0, 0.16f, 0, 0.56f, 0.44f, 0.34f, r1[0], r1[1], r1[2]));
        m1.parts.add(part("衣身", "body", 0, 1.08f, 0, 0.015f, 0.06f, 0, 0.46f, 0.62f, 0.28f, r1d[0], r1d[1], r1d[2]));
        m1.parts.add(part("交领", "body", 0, 1.34f, 0.14f, 0, 0, 0, 0.26f, 0.14f, 0.05f, 0.93f, 0.88f, 0.80f));
        m1.parts.add(part("腰带", "body", 0, 0.86f, 0, 0, 0, 0.01f, 0.50f, 0.09f, 0.31f, 0.14f, 0.12f, 0.12f));
        m1.parts.add(part("左臂", "arm_l", -0.32f, 1.32f, 0, 0, -0.29f, 0, 0.18f, 0.60f, 0.21f, r1[0], r1[1], r1[2]));
        m1.parts.add(part("右臂", "arm_r", 0.32f, 1.32f, 0, 0, -0.29f, 0, 0.18f, 0.60f, 0.21f, r1[0], r1[1], r1[2]));
        m1.parts.add(part("头", "head", 0, 1.58f, 0, 0, 0.19f, 0, 0.38f, 0.40f, 0.38f, skin[0], skin[1], skin[2]));
        m1.parts.add(part("发髻", "head", 0, 1.80f, -0.04f, 0, 0.06f, 0, 0.24f, 0.22f, 0.24f, hair[0], hair[1], hair[2]));
        m1.parts.add(part("长发", "head", 0, 1.60f, -0.16f, 0, -0.12f, 0, 0.36f, 0.62f, 0.12f, hair[0], hair[1], hair[2]));
        m1.parts.add(part("发簪", "head", 0.10f, 1.88f, 0.02f, 0, 0, 0, 0.30f, 0.045f, 0.045f, 0.86f, 0.72f, 0.36f));
        out.add(m1);

        Model m2 = new Model(); m2.name = "青衫 • 寒窗书生";
        float[] r2 = {0.27f, 0.46f, 0.41f}; float[] r2d = {0.20f, 0.36f, 0.33f}; float[] black = {0.10f, 0.11f, 0.12f};
        m2.parts.add(part("左腿", "leg_l", -0.13f, 0.74f, 0, 0, -0.37f, 0, 0.23f, 0.74f, 0.25f, pants[0], pants[1], pants[2]));
        m2.parts.add(part("右腿", "leg_r", 0.13f, 0.74f, 0, 0, -0.37f, 0, 0.23f, 0.74f, 0.25f, pants[0], pants[1], pants[2]));
        m2.parts.add(part("青衫", "body", 0, 1.06f, 0, 0.01f, 0.06f, 0, 0.52f, 0.70f, 0.31f, r2[0], r2[1], r2[2]));
        m2.parts.add(part("下摆", "body", 0, 0.72f, 0, 0, 0.06f, 0, 0.56f, 0.36f, 0.34f, r2d[0], r2d[1], r2d[2]));
        m2.parts.add(part("白领", "body", 0, 1.38f, 0.01f, 0, 0, 0, 0.30f, 0.12f, 0.33f, 0.92f, 0.90f, 0.84f));
        m2.parts.add(part("左臂", "arm_l", -0.36f, 1.36f, 0, 0, -0.30f, 0, 0.20f, 0.62f, 0.23f, r2d[0], r2d[1], r2d[2]));
        m2.parts.add(part("右臂", "arm_r", 0.36f, 1.36f, 0, 0, -0.30f, 0, 0.20f, 0.62f, 0.23f, r2d[0], r2d[1], r2d[2]));
        m2.parts.add(part("头", "head", 0, 1.62f, 0, 0, 0.20f, 0, 0.42f, 0.42f, 0.42f, skin[0], skin[1], skin[2]));
        m2.parts.add(part("方巾", "head", 0, 1.88f, -0.01f, 0, 0.09f, 0, 0.46f, 0.26f, 0.46f, black[0], black[1], black[2]));
        m2.parts.add(part("束发带", "head", 0, 1.80f, 0.0f, 0, 0, 0, 0.44f, 0.05f, 0.44f, 0.78f, 0.74f, 0.60f));
        out.add(m2);

        Model m3 = new Model(); m3.name = "墨狼 • 山野化身";
        float[] fur = {0.19f, 0.20f, 0.23f}; float[] furL = {0.29f, 0.30f, 0.34f};
        m3.parts.add(part("左后腿", "leg_l", -0.16f, 0.70f, 0, 0, -0.35f, 0, 0.21f, 0.70f, 0.25f, fur[0], fur[1], fur[2]));
        m3.parts.add(part("右后腿", "leg_r", 0.16f, 0.70f, 0, 0, -0.35f, 0, 0.21f, 0.70f, 0.25f, fur[0], fur[1], fur[2]));
        m3.parts.add(part("躯干", "body", 0, 1.06f, 0, 0.01f, 0.04f, 0, 0.50f, 0.66f, 0.32f, fur[0], fur[1], fur[2]));
        m3.parts.add(part("胸毛", "body", 0, 1.24f, 0.15f, 0, 0, 0, 0.32f, 0.36f, 0.08f, furL[0], furL[1], furL[2]));
        m3.parts.add(part("左前爪", "arm_l", -0.34f, 1.32f, 0.04f, 0, -0.28f, 0, 0.19f, 0.58f, 0.23f, fur[0], fur[1], fur[2]));
        m3.parts.add(part("右前爪", "arm_r", 0.34f, 1.32f, 0.04f, 0, -0.28f, 0, 0.19f, 0.58f, 0.23f, fur[0], fur[1], fur[2]));
        m3.parts.add(part("头", "head", 0, 1.58f, 0.05f, 0, 0.18f, 0.02f, 0.42f, 0.38f, 0.44f, fur[0], fur[1], fur[2]));
        m3.parts.add(part("吻部", "head", 0, 1.56f, 0.30f, 0, -0.02f, 0.08f, 0.22f, 0.18f, 0.22f, furL[0], furL[1], furL[2]));
        m3.parts.add(part("左耳", "head", -0.15f, 1.82f, 0.02f, 0, 0.08f, 0, 0.11f, 0.22f, 0.06f, fur[0], fur[1], fur[2]));
        m3.parts.add(part("右耳", "head", 0.15f, 1.82f, 0.02f, 0, 0.08f, 0, 0.11f, 0.22f, 0.06f, fur[0], fur[1], fur[2]));
        Part tail = part("尾巴", "extra", 0, 0.86f, -0.16f, 0, -0.22f, -0.20f, 0.16f, 0.56f, 0.18f, fur[0], fur[1], fur[2]);
        tail.swing = 0.55f;
        m3.parts.add(tail);
        out.add(m3);
        return out;
    }

    /** Parses & validates an uploaded model JSON; throws IllegalArgumentException with a readable reason on error. */
    public static Model parse(String json) {
        Object rootObj = MiniJson.parse(json);
        if (!(rootObj instanceof Map)) throw new IllegalArgumentException("JSON 顶层必须是对象 { ... }");
        Map<String, Object> root = MiniJson.obj(rootObj);
        Object partsObj = root.get("parts");
        if (!(partsObj instanceof List)) throw new IllegalArgumentException("缺少 parts 数组");
        List<Object> list = MiniJson.list(partsObj);
        if (list.isEmpty()) throw new IllegalArgumentException("parts 不能为空");
        if (list.size() > 80) throw new IllegalArgumentException("部件过多（最多 80 个）");
        Model m = new Model();
        m.name = MiniJson.str(root.get("name"), "自定模型").trim();
        if (m.name.isEmpty()) m.name = "自定模型";
        if (m.name.length() > 24) m.name = m.name.substring(0, 24);
        for (int i = 0; i < list.size(); i++) {
            Object po = list.get(i);
            if (!(po instanceof Map)) throw new IllegalArgumentException("第 " + (i + 1) + " 个部件不是对象");
            Map<String, Object> pm = MiniJson.obj(po);
            Part p = new Part();
            p.name = MiniJson.str(pm.get("name"), "部件" + (i + 1));
            p.kind = MiniJson.str(pm.get("kind"), "extra");
            if (!isKind(p.kind)) p.kind = "extra";
            p.pivot = vec3(pm.get("pivot"), 0, 0, 0, "pivot", i);
            p.offset = vec3(pm.get("offset"), 0, 0, 0, "offset", i);
            p.size = vec3(pm.get("size"), 0.2f, 0.2f, 0.2f, "size", i);
            p.color = vec3(pm.get("color"), 0.6f, 0.6f, 0.6f, "color", i);
            for (int k = 0; k < 3; k++) {
                p.size[k] = clamp(p.size[k], 0.02f, 3f);
                p.color[k] = clamp(p.color[k], 0f, 1f);
                p.pivot[k] = clamp(p.pivot[k], -4f, 5f);
                p.offset[k] = clamp(p.offset[k], -4f, 4f);
            }
            p.swing = clamp((float) MiniJson.num(pm.get("swing"), 0), -3f, 3f);
            m.parts.add(p);
        }
        return m;
    }

    private static boolean isKind(String k) {
        return "leg_l".equals(k) || "leg_r".equals(k) || "arm_l".equals(k) || "arm_r".equals(k)
                || "body".equals(k) || "head".equals(k) || "extra".equals(k);
    }

    private static float[] vec3(Object o, float dx, float dy, float dz, String field, int idx) {
        if (o == null) return new float[]{dx, dy, dz};
        if (!(o instanceof List)) throw new IllegalArgumentException("第 " + (idx + 1) + " 个部件的 " + field + " 必须是 [x,y,z] 数组");
        List<Object> l = MiniJson.list(o);
        if (l.size() < 3) throw new IllegalArgumentException("第 " + (idx + 1) + " 个部件的 " + field + " 需要 3 个数字");
        float[] r = new float[3];
        for (int k = 0; k < 3; k++) {
            if (!(l.get(k) instanceof Number)) throw new IllegalArgumentException("第 " + (idx + 1) + " 个部件的 " + field + " 含非数字");
            r[k] = ((Number) l.get(k)).floatValue();
        }
        return r;
    }

    /** Default uploaded-file template shown in the model manager help text. */
    public static String template() {
        Model m = new Model();
        m.name = "我的角色";
        float[] skin = {0.89f, 0.84f, 0.75f}, robe = {0.25f, 0.42f, 0.55f}, pants = {0.16f, 0.18f, 0.20f};
        m.parts.add(part("左腿", "leg_l", -0.14f, 0.78f, 0, 0, -0.39f, 0, 0.24f, 0.78f, 0.26f, pants[0], pants[1], pants[2]));
        m.parts.add(part("右腿", "leg_r", 0.14f, 0.78f, 0, 0, -0.39f, 0, 0.24f, 0.78f, 0.26f, pants[0], pants[1], pants[2]));
        m.parts.add(part("衣身", "body", 0, 1.12f, 0, 0, 0, 0, 0.52f, 0.74f, 0.30f, robe[0], robe[1], robe[2]));
        m.parts.add(part("左臂", "arm_l", -0.37f, 1.40f, 0, 0, -0.32f, 0, 0.20f, 0.66f, 0.24f, robe[0] * 0.82f, robe[1] * 0.82f, robe[2] * 0.82f));
        m.parts.add(part("右臂", "arm_r", 0.37f, 1.40f, 0, 0, -0.32f, 0, 0.20f, 0.66f, 0.24f, robe[0] * 0.82f, robe[1] * 0.82f, robe[2] * 0.82f));
        m.parts.add(part("头", "head", 0, 1.66f, 0, 0, 0, 0, 0.42f, 0.44f, 0.42f, skin[0], skin[1], skin[2]));
        return m.toJson();
    }

    /** Utility kept for callers that want a map-shaped JSON object (unused by the model pipeline). */
    public static Map<String, Object> toMap(Model m) {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("name", m.name);
        r.put("parts", m.parts.size());
        return r;
    }
}