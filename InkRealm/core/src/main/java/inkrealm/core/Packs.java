package inkrealm.core;

import com.badlogic.gdx.Gdx;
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

    public static FileHandle root() {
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
                    "墨境 InkRealm 自定义资源包 / 光影包\n" +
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
        return folderName;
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
