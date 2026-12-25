package inkrealm.core.mods;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import inkrealm.core.PlatformHost;
import inkrealm.sdk.BlockSpec;
import inkrealm.sdk.InkMod;
import inkrealm.world.BlockDef;
import inkrealm.world.Blocks;
import inkrealm.world.ModHooks;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Discovers ink mods in the mods/ folder. Data mods work on every platform; Java entry mods add code on desktop. */
public final class ModLoader {
    public static final Array<ModInfo> MODS = new Array<ModInfo>();
    private static boolean loaded = false;

    private ModLoader() {}

    public static void ensureDir(FileHandle dir) { if (dir != null && !dir.exists()) dir.mkdirs(); }

    public static FileHandle modsDir() { return PlatformHost.get().dataFile("mods"); }

    public static synchronized void loadAll() {
        if (loaded) return;
        loaded = true;
        Blocks.initCore();
        ModHooks.clear();
        MODS.clear();
        FileHandle dir = modsDir();
        ensureDir(dir);
        List<FileHandle> files = new ArrayList<FileHandle>();
        FileHandle[] list = dir.list();
        if (list != null) for (FileHandle f : list) {
            if (!f.isDirectory() && (f.name().endsWith(".jar") || f.name().endsWith(".jar.disabled"))) files.add(f);
        }
        files.sort(new Comparator<FileHandle>() { @Override public int compare(FileHandle a, FileHandle b) { return a.name().compareTo(b.name()); } });
        for (FileHandle f : files) {
            boolean enabled = f.name().endsWith(".jar");
            try {
                ModInfo info = readInfo(f, enabled);
                if (info == null) continue;
                MODS.add(info);
                if (enabled) enable(info);
            } catch (Throwable t) {
                System.err.println("[InkRealm] Failed to load mod " + f.name() + ": " + t);
            }
        }
    }

    public static ModInfo readInfo(FileHandle f, boolean enabled) {
        try {
            ZipFile zip = new ZipFile(f.file());
            try {
                ZipEntry e = zip.getEntry("mod.json");
                if (e == null) e = zip.getEntry("assets/mod.json");
                if (e == null) return null;
                String json;
                InputStream in = zip.getInputStream(e);
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096]; int r;
                while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
                in.close();
                json = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                JsonValue root = new JsonReader().parse(json);
                ModInfo info = new ModInfo();
                info.id = root.getString("id", f.name().replace(".disabled", "").replace(".jar", "").replaceAll("[^a-zA-Z0-9_]", "_"));
                info.name = root.getString("name", info.id);
                info.version = root.getString("version", "1.0.0");
                info.author = root.getString("author", "未知作者");
                info.description = root.getString("description", "");
                info.entry = root.getString("entry", "");
                info.file = f;
                info.fileName = f.name();
                info.enabled = enabled;
                JsonValue blocks = root.get("blocks");
                if (blocks != null) for (JsonValue b = blocks.child; b != null; b = b.next) {
                    info.blockKeys.add(info.id + ":" + b.getString("key"));
                    info.blockNames.add(b.getString("name", b.getString("key")));
                }
                JsonValue pop = root.get("populate");
                info.populateCount = pop == null ? 0 : pop.size;
                return info;
            } finally { zip.close(); }
        } catch (Throwable t) {
            System.err.println("[InkRealm] Unreadable mod " + f.name() + ": " + t);
            return null;
        }
    }

    private static void enable(final ModInfo info) throws Exception {
        ZipFile zip = new ZipFile(info.file.file());
        JsonValue root;
        try {
            ZipEntry e = zip.getEntry("mod.json");
            InputStream in = zip.getInputStream(e);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int r;
            while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
            in.close();
            root = new JsonReader().parse(new String(bos.toByteArray(), StandardCharsets.UTF_8));
        } finally { zip.close(); }

        Map<String, Integer> localIds = new HashMap<String, Integer>();
        // Blocks first so population rules can resolve them
        JsonValue blocks = root.get("blocks");
        if (blocks != null) {
            for (JsonValue b = blocks.child; b != null; b = b.next) {
                String local = b.getString("key");
                BlockSpec spec = new BlockSpec(info.id + ":" + local, b.getString("name", local), b.getInt("tile", 24));
                spec.topTile = b.getInt("topTile", b.getInt("tile", 24));
                spec.bottomTile = b.getInt("bottomTile", b.getInt("tile", 24));
                spec.luminance = b.getFloat("luminance", 0f);
                spec.hardness = b.getFloat("hardness", 0.6f);
                spec.solid = b.getBoolean("solid", true);
                spec.liquid = b.getBoolean("liquid", false);
                spec.breakable = b.getBoolean("breakable", true);
                if (spec.tile < 24 || spec.tile > 31) spec.tile = 24;
                if (spec.topTile < 24 || spec.topTile > 31) spec.topTile = spec.tile;
                if (spec.bottomTile < 24 || spec.bottomTile > 31) spec.bottomTile = spec.tile;
                spec.key = info.id + ":" + local;
                int id = Blocks.registerMod(spec, info.id);
                localIds.put(local, id);
                if (!info.blockKeys.contains(spec.key, false)) { info.blockKeys.add(spec.key); info.blockNames.add(spec.name); }
            }
        }
        JsonValue pop = root.get("populate");
        if (pop != null) {
            for (JsonValue p = pop.child; p != null; p = p.next) {
                String local = p.getString("block", "");
                Integer id = localIds.get(local);
                if (id == null) id = Blocks.id(local.indexOf(':') >= 0 ? local : info.id + ":" + local);
                if (id == null || id == 0) continue;
                ModHooks.ScatterRule rule = new ModHooks.ScatterRule();
                rule.blockId = id;
                rule.count = p.getInt("count", 1);
                rule.chance = p.getFloat("chance", 1f);
                rule.minY = p.getInt("minY", 0);
                rule.maxY = p.getInt("maxY", 71);
                JsonValue on = p.get("on");
                if (on != null && on.isArray()) {
                    rule.on = new String[on.size];
                    int i = 0; for (JsonValue v = on.child; v != null; v = v.next) rule.on[i++] = v.asString();
                }
                JsonValue wt = p.get("worldTypes");
                if (wt != null && wt.isArray()) {
                    rule.worldTypes = new String[wt.size];
                    int i = 0; for (JsonValue v = wt.child; v != null; v = v.next) rule.worldTypes[i++] = v.asString();
                }
                ModHooks.SCATTERS.add(rule);
                info.populateCount++;
            }
        }

        // Optional JVM entry point (desktop). On Android the same jar still works as a data mod.
        if (info.entry != null && info.entry.length() > 0) {
            try {
                URLClassLoader cl = new URLClassLoader(new URL[]{ info.file.file().toURI().toURL() }, ModLoader.class.getClassLoader());
                Class<?> cls = Class.forName(info.entry, true, cl);
                Object obj = cls.getDeclaredConstructor().newInstance();
                if (obj instanceof InkMod) {
                    ((InkMod) obj).onEnable(new ModContextImpl(info));
                    info.classLoaded = true;
                    info.runtimeNote = PlatformHost.get().isMobile() ? "数据模式" : "JVM 扩展已启用";
                }
            } catch (Throwable t) {
                info.classLoaded = false;
                info.runtimeNote = "数据模式（JVM 扩展不可用）";
            }
        } else {
            info.runtimeNote = "数据模组";
        }
    }

    /** Rename between .jar and .jar.disabled. Takes effect on next launch. */
    public static boolean toggle(ModInfo info) {
        try {
            String n = info.file.name();
            boolean currentlyEnabled = n.endsWith(".jar");
            String target = currentlyEnabled ? n + ".disabled" : n.substring(0, n.length() - ".disabled".length());
            FileHandle dest = info.file.sibling(target);
            info.file.moveTo(dest);
            if (dest.exists()) {
                info.file = dest; info.fileName = target; info.enabled = !currentlyEnabled;
                return true;
            }
        } catch (Throwable t) {
            System.err.println("toggle mod failed: " + t);
        }
        return false;
    }

    /** Install/copy a jar mod into the mods folder. */
    public static void importMod(FileHandle source) {
        ensureDir(modsDir());
        source.copyTo(modsDir().child(source.name()));
    }

    public static int enabledCount() {
        int n = 0; for (ModInfo m : MODS) if (m.enabled) n++; return n;
    }
}
