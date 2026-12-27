package inkrealm.core;

import com.badlogic.gdx.Gdx;
import java.io.InputStream;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import inkrealm.gfx.BlockTextures;
import inkrealm.world.Blocks;

/**
 * 1.9.4 自定义资源包与光影包。
 * 目录：用户目录/InkRealm/packs/{resourcepacks,shaderpacks}/<包名>/
 *  - 资源包：textures/atlas.png（整张 128x512 图集）或 textures/<图集编号>.png（16x16 单格覆盖）
 *  - 光影包：pack.json 里的 saturation / contrast / brightness / warmth / vignette 调色参数
 * 两个包都支持 pack.json 里的调色字段；首次运行自动生成可直接使用的示例包与说明。
 */
public final class Packs {
    public static final class Grade {
        public float saturation = 1f, contrast = 1f, brightness = 1f, warmth = 0f, vignette = 0f;
    }

    private static volatile Grade activeGrade = new Grade();
    private static String activeResource = "";
    private static String activeShader = "";

    private Packs() {}

    public static String lastImportError = "";

    public static FileHandle root() {
        try {
            // 安卓端使用应用私有目录（无需外部存储权限，热更后仍可用）；电脑端保持 ~/InkRealm/packs。
            if (PlatformHost.get().isMobile()) return PlatformHost.get().dataFile("packs");
        } catch (Throwable ignored) {}
        try { return Gdx.files.external("InkRealm/packs"); } catch (Throwable t) { return null; }
    }

    public static Grade grade() { return activeGrade; }

    public static void ensureExamples() {
        FileHandle root = root();
        if (root == null) return;
        try {
            FileHandle rp = root.child("resourcepacks").child("青翠草木");
            FileHandle sp1 = root.child("shaderpacks").child("水墨柔光");
            FileHandle sp2 = root.child("shaderpacks").child("冷月清辉");
            rp.mkdirs(); sp1.mkdirs(); sp2.mkdirs();
            if (!rp.child("pack.json").exists()) rp.child("pack.json").writeString("{\n  \"name\": \"青翠草木\",\n  \"description\": \"示例资源包：更鲜亮的草地、泥土、青石与松针贴图\",\n  \"saturation\": 1.06,\n  \"contrast\": 1.03\n}\n", false);
            if (!sp1.child("pack.json").exists()) sp1.child("pack.json").writeString("{\n  \"name\": \"水墨柔光\",\n  \"description\": \"暖调柔光 · 略提饱和与对比，四周轻晕影\",\n  \"saturation\": 1.12,\n  \"contrast\": 1.06,\n  \"brightness\": 1.04,\n  \"warmth\": 0.35,\n  \"vignette\": 0.16\n}\n", false);
            if (!sp2.child("pack.json").exists()) sp2.child("pack.json").writeString("{\n  \"name\": \"冷月清辉\",\n  \"description\": \"清冷月色 · 降低饱和、偏青蓝，适合夜晚\",\n  \"saturation\": 0.92,\n  \"contrast\": 1.05,\n  \"brightness\": 1.02,\n  \"warmth\": -0.35,\n  \"vignette\": 0.20\n}\n", false);
            FileHandle tex = rp.child("textures");
            tex.mkdirs();
            if (!tex.child("0.png").exists()) writeSample(tex.child("0.png"), 0);
            if (!tex.child("2.png").exists()) writeSample(tex.child("2.png"), 2);
            if (!tex.child("3.png").exists()) writeSample(tex.child("3.png"), 3);
            if (!tex.child("7.png").exists()) writeSample(tex.child("7.png"), 7);
            FileHandle readme = root.child("使用说明.txt");
            if (!readme.exists()) readme.writeString(
                    "云昭·曦月 InkRealm 自定义资源包 / 光影包\n" +
                    "====================================\n" +
                    "本目录下有两个文件夹：\n" +
                    "1) resourcepacks/<包名>/  —— 资源包\n" +
                    "   pack.json：可填 name、description、saturation、contrast、brightness、warmth、vignette\n" +
                    "   textures/atlas.png：整张图集替换（128x512，8列x32行，每格16x16）\n" +
                    "   textures/<编号>.png：替换单格贴图，编号 0=草顶 1=草侧 2=泥土 3=青石 6=原木 7=松针 等\n" +
                    "2) shaderpacks/<包名>/  —— 光影包\n" +
                    "   pack.json 调色参数：saturation(饱和度 0~2)、contrast(对比度 0~2)、brightness(亮度 0~2)、\n" +
                    "   warmth(暖色 -1~1)、vignette(暗角 0~1)\n" +
                    "放入或修改后在 设置 → 操作·系统 中选择「光影包 / 资源包」即可实时生效。\n", false, "UTF-8");
        } catch (Throwable ignored) {}
    }

    private static void writeSample(FileHandle out, int kind) {
        try {
            int[][] palettes = {
                    {38, 112, 40}, {62, 148, 52}, {92, 172, 64},
                    {96, 68, 42}, {122, 88, 54}, {148, 110, 66},
                    {92, 100, 104}, {126, 134, 136}, {162, 168, 166},
                    {22, 82, 36}, {38, 112, 48}, {64, 142, 62}
            };
            int grp = Math.max(0, Math.min(3, kind == 0 ? 0 : kind == 2 ? 1 : kind == 3 ? 2 : 3));
            Pixmap p = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                int h = (x * 37 + y * 61 + kind * 113) & 31;
                int[] c = palettes[grp * 3 + (h % 3)];
                int r = Math.min(255, c[0] + (h % 5 - 2) * 6);
                int g = Math.min(255, c[1] + (h % 7 - 3) * 6);
                int b = Math.min(255, c[2] + (h % 3 - 1) * 5);
                p.drawPixel(x, y, (r << 24) | (g << 16) | (b << 8) | 0xff);
            }
            PixmapIO.writePNG(out, p);
            p.dispose();
        } catch (Throwable ignored) {}
    }

    /** Lists available pack folder names in this category; first entry is always "" (原版). */
    public static String[] list(boolean shader) {
        Array<String> names = new Array<String>();
        names.add("");
        FileHandle root = root();
        if (root != null) {
            try {
                FileHandle dir = root.child(shader ? "shaderpacks" : "resourcepacks");
                if (dir.exists() && dir.isDirectory()) {
                    for (FileHandle h : dir.list()) {
                        if (h.isDirectory() && h.child("pack.json").exists()) names.add(h.name());
                    }
                }
            } catch (Throwable ignored) {}
        }
        String[] out = new String[names.size];
        for (int i = 0; i < out.length; i++) out[i] = names.get(i);
        return out;
    }

    public static String displayName(String folderName) {
        if (folderName == null || folderName.isEmpty()) return "原版";
        String n = readString(folderName, true, "name");
        if (n == null || n.isEmpty()) n = readString(folderName, false, "name");
        return (n == null || n.trim().isEmpty()) ? folderName : n.trim();
    }

    public static String displayName(String folderName, boolean shader) {
        if (folderName == null || folderName.isEmpty()) return "原版";
        String n = readString(folderName, shader, "name");
        return (n == null || n.trim().isEmpty()) ? folderName : n.trim();
    }

    public static String description(String folderName, boolean shader) {
        if (folderName == null || folderName.isEmpty()) return "游戏原版样式";
        String d = readString(folderName, shader, "description");
        return (d == null || d.trim().isEmpty()) ? "（未填写描述）" : d.trim();
    }

    public static String summary(String folderName, boolean shader) {
        if (folderName == null || folderName.isEmpty()) return "原版 · 不加载自定义内容";
        FileHandle dir = packDir(folderName, shader);
        if (dir == null || !dir.exists()) return "目录不存在";
        int tex = 0;
        if (!shader) {
            FileHandle td = dir.child("textures");
            try {
                if (td.exists() && td.isDirectory()) for (FileHandle f : td.list()) {
                    String n = f.name().toLowerCase();
                    if (n.endsWith(".png")) tex++;
                }
            } catch (Throwable ignored) {}
        }
        String grade = gradeLine(folderName, shader);
        StringBuilder sb = new StringBuilder();
        if (shader) sb.append("光影包");
        else sb.append("资源包 · 覆盖贴图 ").append(tex).append(" 张");
        if (grade.length() > 0) sb.append(" · ").append(grade);
        return sb.append(" · 目录 ").append(shader ? "shaderpacks/" : "resourcepacks/").append(folderName).toString();
    }

    private static String gradeLine(String name, boolean shader) {
        Grade g = new Grade();
        mergeJson(g, name, shader);
        StringBuilder sb = new StringBuilder();
        if (Math.abs(g.saturation - 1f) > 0.001f) sb.append("饱和 ").append(fmt(g.saturation));
        if (Math.abs(g.contrast - 1f) > 0.001f) { if (sb.length() > 0) sb.append(" / "); sb.append("对比 ").append(fmt(g.contrast)); }
        if (Math.abs(g.brightness - 1f) > 0.001f) { if (sb.length() > 0) sb.append(" / "); sb.append("亮度 ").append(fmt(g.brightness)); }
        if (Math.abs(g.warmth) > 0.001f) { if (sb.length() > 0) sb.append(" / "); sb.append("暖度 ").append(fmt(g.warmth)); }
        if (Math.abs(g.vignette) > 0.001f) { if (sb.length() > 0) sb.append(" / "); sb.append("暗角 ").append(fmt(g.vignette)); }
        return sb.toString();
    }

    private static String fmt(float v) { return String.format(java.util.Locale.US, "%.2f", v); }

    private static FileHandle packDir(String folder, boolean shader) {
        FileHandle root = root();
        if (root == null || folder == null || folder.isEmpty()) return null;
        return root.child(shader ? "shaderpacks" : "resourcepacks").child(folder);
    }

    private static String readString(String folder, boolean shader, String key) {
        FileHandle dir = packDir(folder, shader);
        if (dir == null) return null;
        try {
            FileHandle f = dir.child("pack.json");
            if (!f.exists()) return null;
            JsonValue v = new JsonReader().parse(f);
            return v == null ? null : v.getString(key, null);
        } catch (Throwable ignored) { return null; }
    }

    /**
     * 1.10.15 导入资源包/光影包：支持 .zip 压缩包、pack.json 单文件或已有文件夹。
     * 解压到对应目录并自动改为合法文件夹名；成功返回新文件夹名，失败返回 null 并写入 lastImportError。
     */
    public static String importPack(FileHandle src, boolean shader) {
        lastImportError = "";
        if (src == null || !src.exists()) { lastImportError = "未选择文件"; return null; }
        ensureExamples();
        FileHandle root = root();
        if (root == null) { lastImportError = "无法访问资源包目录"; return null; }
        FileHandle baseDir = root.child(shader ? "shaderpacks" : "resourcepacks");
        try { baseDir.mkdirs(); } catch (Throwable ignored) {}
        FileHandle tmpRoot = root.child("_import_tmp_" + System.currentTimeMillis());
        try {
            FileHandle work;
            String name = src.name();
            String lower = name.toLowerCase();
            if (src.isDirectory()) {
                work = tmpRoot.child("src");
                if (!copyTree(src, work)) { lastImportError = "复制文件夹失败"; return null; }
            } else if (lower.endsWith(".zip")) {
                work = tmpRoot.child("src");
                if (!unzip(src, work)) return null;
            } else {
                work = tmpRoot.child("src");
                work.mkdirs();
                FileHandle dst = work.child("pack.json");
                src.copyTo(dst);
            }
            // 压缩包常带一层顶层目录（MyPack/pack.json），自动剥掉
            FileHandle desc = work;
            FileHandle topJson = work.child("pack.json");
            FileHandle textures = work.child("textures");
            if (!topJson.exists() && !textures.exists()) {
                FileHandle[] children = work.list();
                FileHandle onlyDir = null; int count = 0;
                if (children != null) for (FileHandle c : children) {
                    if (c.name().startsWith("__MACOSX") || c.name().startsWith(".")) continue;
                    count++;
                    if (c.isDirectory()) onlyDir = c;
                }
                if (count == 1 && onlyDir != null) desc = onlyDir;
            }
            // 校验并整理内容
            FileHandle pj = desc.child("pack.json");
            JsonValue jv = null;
            if (pj.exists()) {
                try { jv = new JsonReader().parse(pj); } catch (Throwable ignored) {}
                if (jv == null) { lastImportError = "pack.json 不是合法 JSON"; return null; }
            }
            if (!shader) {
                FileHandle td = desc.child("textures");
                if (!td.exists() && desc.child("atlas.png").exists()) {
                    td.mkdirs();
                    desc.child("atlas.png").copyTo(td.child("atlas.png"));
                }
                boolean hasTex = false;
                if (td.exists() && td.isDirectory()) {
                    FileHandle[] fs = td.list();
                    if (fs != null) for (FileHandle f : fs) if (f.name().toLowerCase().endsWith(".png")) { hasTex = true; break; }
                }
                if (!pj.exists() && !hasTex) {
                    lastImportError = "不是有效的云昭·曦月资源包：需要 pack.json 或 textures/*.png";
                    return null;
                }
            } else if (jv == null) {
                lastImportError = "不是有效的云昭·曦月光影包：压缩包内缺少 pack.json";
                return null;
            }
            // 起名：优先 pack.json 的 name，其次压缩包名；规避非法字符与重名
            String raw = jv != null ? jv.getString("name", "") : "";
            if (raw == null || raw.trim().isEmpty()) raw = name;
            int dot = raw.lastIndexOf('.');
            if (dot > 0) raw = raw.substring(0, dot);
            String folder = sanitizeName(raw);
            if (folder.isEmpty()) folder = shader ? "自定义光影" : "自定义资源包";
            // 资源包若缺少 pack.json，自动生成一份让列表可显示名称与描述
            if (!pj.exists() || !pj.equals(desc.child("pack.json"))) {
                // 确保 desc/pack.json 存在（若顶层被剥掉且子目录无 pack.json 的资源包）
            }
            if (!desc.child("pack.json").exists()) {
                FileHandle gf = desc.child("pack.json");
                gf.writeString("{\n  \"name\": \"" + esc(folder) + "\",\n  \"description\": \"导入的资源包\"\n}\n", false, "UTF-8");
            }
            String unique = folder;
            for (int n = 2; baseDir.child(unique).exists() && n < 999; n++) unique = folder + " (" + n + ")";
            FileHandle target = baseDir.child(unique);
            if (!copyTree(desc, target)) { lastImportError = "写入资源包目录失败"; return null; }
            return unique;
        } catch (Throwable t) {
            lastImportError = "导入失败：" + t.getClass().getSimpleName();
            return null;
        } finally {
            try { if (tmpRoot.exists()) tmpRoot.deleteDirectory(); } catch (Throwable ignored) {}
        }
    }

    private static String sanitizeName(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length() && sb.length() < 48; i++) {
            char c = s.charAt(i);
            if (c < 32 || "\\/:*?\"<>|".indexOf(c) >= 0) continue;
            sb.append(c);
        }
        return sb.toString().trim();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static boolean unzip(FileHandle zip, FileHandle outDir) {
        java.util.zip.ZipFile zf = null;
        try {
            outDir.mkdirs();
            String outCanon = outDir.file().getCanonicalPath();
            zf = new java.util.zip.ZipFile(zip.file());
            byte[] buf = new byte[16384];
            java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
            int files = 0;
            while (en.hasMoreElements()) {
                java.util.zip.ZipEntry e = en.nextElement();
                if (e == null || e.isDirectory()) continue;
                String n = e.getName().replace('\\', '/');
                if (n.startsWith("__MACOSX/") || n.contains("/__MACOSX/") || n.endsWith(".DS_Store")) continue;
                if (n.startsWith("/") || n.contains("..")) continue;
                java.io.File f = new java.io.File(outDir.file(), n);
                String canon = f.getCanonicalPath();
                if (!canon.startsWith(outCanon + java.io.File.separator)) continue;
                java.io.File parent = f.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                InputStream in = null; java.io.FileOutputStream os = null;
                try {
                    in = zf.getInputStream(e); os = new java.io.FileOutputStream(f);
                    int r; while ((r = in.read(buf)) > 0) os.write(buf, 0, r);
                    os.flush();
                } finally {
                    try { if (in != null) in.close(); } catch (Throwable ignored) {}
                    try { if (os != null) os.close(); } catch (Throwable ignored) {}
                }
                files++;
            }
            if (files == 0) { lastImportError = "压缩包是空的"; return false; }
            return true;
        } catch (Throwable t) {
            lastImportError = "无法解压：" + t.getClass().getSimpleName();
            return false;
        } finally { try { if (zf != null) zf.close(); } catch (Throwable ignored) {} }
    }

    private static boolean copyTree(FileHandle src, FileHandle dst) {
        try {
            if (src.isDirectory()) {
                dst.mkdirs();
                FileHandle[] fs = src.list();
                if (fs != null) for (FileHandle f : fs) {
                    if (f.name().startsWith("__MACOSX")) continue;
                    if (!copyTree(f, dst.child(f.name()))) return false;
                }
                return true;
            }
            FileHandle parent = dst.parent();
            if (parent != null) parent.mkdirs();
            src.copyTo(dst);
            return true;
        } catch (Throwable t) { return false; }
    }

    public static Grade loadGrade(String shaderName, String resourceName) {
        Grade g = new Grade();
        mergeJson(g, resourceName, false);
        mergeJson(g, shaderName, true);
        return g;
    }

    private static void mergeJson(Grade g, String name, boolean shader) {
        if (name == null || name.isEmpty()) return;
        FileHandle root = root();
        if (root == null) return;
        try {
            FileHandle f = root.child(shader ? "shaderpacks" : "resourcepacks").child(name).child("pack.json");
            if (!f.exists()) return;
            JsonValue v = new JsonReader().parse(f);
            if (v == null) return;
            g.saturation = v.getFloat("saturation", g.saturation);
            g.contrast = v.getFloat("contrast", g.contrast);
            g.brightness = v.getFloat("brightness", g.brightness);
            g.warmth = v.getFloat("warmth", g.warmth);
            g.vignette = v.getFloat("vignette", g.vignette);
        } catch (Throwable ignored) {}
    }

    /** Re-applies the selected resource pack onto the live atlas (no restart required). */
    public static void applyResourcePack(Texture atlas, String name) {
        if (atlas == null) return;
        try {
            // reset to procedurally generated base atlas first (dispose the temporary pixmap!)
            Pixmap base = BlockTextures.buildAtlasPixmap();
            try { atlas.draw(base, 0, 0); } finally { base.dispose(); }
        } catch (Throwable ignored) {}
        if (name == null || name.isEmpty()) return;
        FileHandle root = root();
        if (root == null) return;
        try {
            FileHandle texDir = root.child("resourcepacks").child(name).child("textures");
            if (!texDir.exists() || !texDir.isDirectory()) return;
            FileHandle full = texDir.child("atlas.png");
            if (full.exists()) {
                Pixmap pm = new Pixmap(full);
                try {
                    Pixmap scaled = scale(pm, Blocks.ATLAS_COLS * 16, Blocks.ATLAS_ROWS * 16);
                    atlas.draw(scaled, 0, 0);
                    scaled.dispose();
                } finally { pm.dispose(); }
                return;
            }
            for (FileHandle f : texDir.list()) {
                String nm = f.nameWithoutExtension();
                int tile = -1;
                if (nm.startsWith("tile_")) { try { tile = Integer.parseInt(nm.substring(5)); } catch (Throwable ignored) {} }
                else { try { tile = Integer.parseInt(nm); } catch (Throwable ignored) {} }
                if (tile < 0 || tile >= Blocks.ATLAS_COLS * Blocks.ATLAS_ROWS) continue;
                Pixmap pm = new Pixmap(f);
                try {
                    Pixmap s = scale(pm, 16, 16);
                    int col = tile % Blocks.ATLAS_COLS, row = tile / Blocks.ATLAS_COLS;
                    atlas.draw(s, col * 16, row * 16);
                    s.dispose();
                } finally { pm.dispose(); }
            }
        } catch (Throwable ignored) {}
    }

    private static Pixmap scale(Pixmap src, int w, int h) {
        if (src.getWidth() == w && src.getHeight() == h) {
            Pixmap c = new Pixmap(w, h, Pixmap.Format.RGBA8888);
            c.drawPixmap(src, 0, 0);
            return c;
        }
        Pixmap d = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        d.setFilter(Pixmap.Filter.BiLinear);
        d.drawPixmap(src, 0, 0, src.getWidth(), src.getHeight(), 0, 0, w, h);
        return d;
    }

    /** Called on startup and whenever the user selects a pack in Settings. */
    public static void apply(Texture atlas, String shaderName, String resourceName) {
        ensureExamples();
        String r = resourceName == null ? "" : resourceName;
        String s = shaderName == null ? "" : shaderName;
        if (!r.equals(activeResource)) {
            activeResource = r;
            applyResourcePack(atlas, r);
        }
        activeShader = s;
        activeGrade = loadGrade(s, r);
    }

    public static void resetCache() { activeResource = ""; activeShader = ""; }
}
