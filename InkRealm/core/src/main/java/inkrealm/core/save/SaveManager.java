package inkrealm.core.save;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import inkrealm.core.PlatformHost;
import inkrealm.world.World;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Save files store meta + player state + compressed block edits relative to the seeded terrain. */
public final class SaveManager {
    public static final class Loaded {
        public WorldMeta meta;
        public World world;
        public PlayerState player;
    }

    private SaveManager() {}

    public static FileHandle savesDir() {
        FileHandle d = PlatformHost.get().dataFile("saves");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static Array<WorldMeta> list() {
        Array<WorldMeta> out = new Array<WorldMeta>();
        FileHandle[] dirs = savesDir().list();
        if (dirs == null) return out;
        Json json = new Json();
        for (FileHandle d : dirs) {
            if (!d.isDirectory()) continue;
            FileHandle mf = d.child("meta.json");
            if (!mf.exists()) continue;
            try {
                WorldMeta m = json.fromJson(WorldMeta.class, mf.readString("UTF-8"));
                if (m != null) { if (m.id == null || m.id.isEmpty()) m.id = d.name(); out.add(m); }
            } catch (Throwable ignored) {}
        }
        out.sort(new Comparator<WorldMeta>() {
            @Override public int compare(WorldMeta a, WorldMeta b) { return Long.compare(b.lastPlayed, a.lastPlayed); }
        });
        return out;
    }

    public static WorldMeta create(String name, long seed, String worldType, String mode) {
        WorldMeta m = new WorldMeta();
        m.id = "w" + Long.toString(System.currentTimeMillis(), 36) + Integer.toString((int)(Math.random() * 46656), 36);
        m.name = (name == null || name.trim().isEmpty()) ? "无题山水" : name.trim();
        if (m.name.length() > 24) m.name = m.name.substring(0, 24);
        m.seed = seed;
        m.worldType = worldType;
        m.mode = mode;
        m.created = System.currentTimeMillis();
        m.lastPlayed = m.created;
        FileHandle dir = savesDir().child(m.id);
        dir.mkdirs();
        writeMeta(m, dir);
        return m;
    }

    public static void touchMeta(WorldMeta m) {
        try { FileHandle dir = savesDir().child(m.id); dir.mkdirs(); writeMeta(m, dir); } catch (Throwable ignored) {}
    }

    private static void writeMeta(WorldMeta m, FileHandle dir) {
        try {
            Json j = new Json();
            j.setOutputType(JsonWriter.OutputType.json);
            dir.child("meta.json").writeString(j.prettyPrint(m), false, "UTF-8");
        } catch (Throwable t) { System.err.println("save meta failed: " + t); }
    }

    public static void save(World world, WorldMeta meta, PlayerState ps) {
        try {
            meta.lastPlayed = System.currentTimeMillis();
            meta.gameVersion = PlatformHost.get().getAppVersion();
            FileHandle dir = savesDir().child(meta.id);
            dir.mkdirs();
            writeMeta(meta, dir);
            Json j = new Json(); j.setOutputType(JsonWriter.OutputType.json);
            dir.child("player.json").writeString(j.toJson(ps), false, "UTF-8");
            // edits snapshot + gzip
            FileHandle tmp = dir.child("edits.bin.gz.tmp");
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(new FileOutputStream(tmp.file()))));
            out.writeInt(0x494E4B32); // "INK2" (1.9.0: int y, 16-bit block ids, 428-high world)
            out.writeInt(world.edits.size());
            for (Map.Entry<Long, Integer> e : world.edits.entrySet()) {
                long k = e.getKey();
                out.writeInt(World.keyX(k));
                out.writeInt(World.keyY(k));
                out.writeInt(World.keyZ(k));
                out.writeInt(e.getValue());
            }
            out.close();
            FileHandle target = dir.child("edits.bin.gz");
            if (target.exists()) target.delete();
            tmp.moveTo(target);
            // 1.6.0 sign text store
            StringBuilder sb = new StringBuilder("{");
            boolean firstSign = true;
            for (Map.Entry<Long, String> e : world.signs.entrySet()) {
                if (!firstSign) sb.append(',');
                firstSign = false;
                sb.append('"').append(e.getKey()).append("\":\"").append(JsonEsc(e.getValue())).append('"');
            }
            sb.append('}');
            dir.child("signs.json").writeString(sb.toString(), false, "UTF-8");
        } catch (Throwable t) {
            System.err.println("[InkRealm] save failed: " + t);
        }
    }

    public static Loaded load(WorldMeta meta) {
        Loaded l = new Loaded();
        l.meta = meta;
        World world = new World(meta.seed, meta.worldType);
        world.timeOfDay = 0.34f;
        FileHandle dir = savesDir().child(meta.id);
        // edits
        FileHandle ef = dir.child("edits.bin.gz");
        if (ef.exists()) {
            try {
                DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(ef.file()))));
                int magic = in.readInt();
                if (magic != 0x494E4B31 && magic != 0x494E4B32) throw new IllegalStateException("bad edits magic");
                int count = in.readInt();
                for (int i = 0; i < count; i++) {
                    if (magic == 0x494E4B32) {
                        int x = in.readInt(); int y = in.readInt(); int z = in.readInt(); int id = in.readInt();
                        world.edits.put(World.posKey(x, y, z), id);
                    } else {
                        int x = in.readInt(); int y = in.readUnsignedByte(); int z = in.readInt(); int id = in.readUnsignedByte();
                        world.edits.put(World.posKey(x, y, z), id);
                    }
                }
                in.close();
            } catch (Throwable t) {
                System.err.println("[InkRealm] edits load failed: " + t);
            }
        }
        FileHandle sf = dir.child("signs.json");
        if (sf.exists()) {
            try {
                JsonValue sv = new JsonReader().parse(sf.readString("UTF-8"));
                for (JsonValue e = sv.child; e != null; e = e.next) {
                    try { world.signs.put(Long.parseLong(e.name), e.asString()); } catch (Throwable ignored) {}
                }
            } catch (Throwable t) { System.err.println("[InkRealm] signs load failed: " + t); }
        }
        PlayerState ps = null;
        FileHandle pf = dir.child("player.json");
        if (pf.exists()) {
            try { ps = new Json().fromJson(PlayerState.class, pf.readString("UTF-8")); } catch (Throwable ignored) {}
        }
        if (ps == null) {
            ps = "survival".equals(meta.mode) ? PlayerState.survivalDefault() : PlayerState.creativeDefault();
        }
        ps.creative = !"survival".equals(meta.mode);
        if (!ps.hasPosition) {
            int[] sp = world.generator.findSpawn();
            ps.x = sp[0] + 0.5f; ps.y = sp[1]; ps.z = sp[2] + 0.5f; ps.yaw = 35f; ps.pitch = -10f; ps.hasPosition = true;
        }
        ps.flying = ps.creative && ps.flying;
        l.world = world;
        l.player = ps;
        return l;
    }

    public static boolean delete(WorldMeta meta) {
        try {
            FileHandle dir = savesDir().child(meta.id);
            if (dir.exists()) return dir.deleteDirectory();
        } catch (Throwable ignored) {}
        return false;
    }

    private static String JsonEsc(String v) {
        if (v == null) return "";
        return v.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }

    public static void importEdits(World world, JsonValue editsArray) {
        if (editsArray == null) return;
        for (JsonValue e = editsArray.child; e != null; e = e.next) {
            int x = e.getInt(0), y = e.getInt(1), z = e.getInt(2), id = e.getInt(3);
            world.edits.put(World.posKey(x, y, z), id);
        }
    }
}
