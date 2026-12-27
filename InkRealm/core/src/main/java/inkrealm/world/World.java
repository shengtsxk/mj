package inkrealm.world;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.IntArray;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Chunked voxel world with async terrain generation and meshing. */
public class World implements Disposable {
    public final long seed;
    public final String worldType;
    public final WorldGen generator;
    public final ConcurrentHashMap<Long, Chunk> chunks = new ConcurrentHashMap<Long, Chunk>();
    /** Player/server edits relative to generated terrain, keyed by packed coordinates. */
    public final ConcurrentHashMap<Long, Integer> edits = new ConcurrentHashMap<Long, Integer>();
    public float timeOfDay = 0.34f;
    public int dayCount = 0;
    public boolean lockedTime = false;
    public float timeRate = 1f / 1200f; // full day in 20 minutes
    public int viewDistance = 7;
    /** 1.10.16 额外预加载的区块圈数（在视距外提前生成并建网，转向/前进时直接取用）。 */
    public int preloadDistance = 0;

    private final ExecutorService genPool;
    private final ExecutorService meshPool;
    /** 1.9.7: true while the camera is underground; deep (< y 0) cave meshes are built/uploaded only then. */
    private volatile boolean wantDeep = false;
    private final ConcurrentLinkedQueue<Long> newlyGenerated = new ConcurrentLinkedQueue<Long>();
    /** 1.9.7: recycled snapshot buffers (18*428*18 shorts each) so remeshing does not allocate 277KB per job. */
    private final ConcurrentLinkedQueue<short[]> snapPool = new ConcurrentLinkedQueue<short[]>();
    private final ConcurrentLinkedQueue<ChunkMesher.MeshData> meshResults = new ConcurrentLinkedQueue<ChunkMesher.MeshData>();
    private final ConcurrentHashMap<Long, Boolean> genPending = new ConcurrentHashMap<Long, Boolean>();
    private final AtomicInteger genJobs = new AtomicInteger();
    private final AtomicInteger meshJobs = new AtomicInteger();
    private final int genCap;
    private volatile boolean disposed = false;
    private int lastCx = Integer.MIN_VALUE, lastCz = Integer.MIN_VALUE;
    /** 1.9.6: chunk-gen scan runs every 4th frame — avoids ~300 boxed Long lookups per frame on Android. */
    private int genScanTick = 0;
    private int[][] offsets = new int[0][];
    private int offsetRadius = -1;
    private final VertexAttributes vertexAttributes;
    public int uploadedThisFrame = 0;
    /** 1.9.2 Android: one low-priority generator thread, smaller upload/mesh budgets, lighter 3D prop meshes. */
    private final boolean mobileLow;

    public World(long seed, String worldType) {
        Blocks.initCore();
        this.seed = seed;
        this.worldType = worldType == null ? "shanshui" : worldType;
        boolean mob = false;
        try { mob = inkrealm.core.PlatformHost.get().isMobile(); } catch (Throwable ignored) {}
        this.mobileLow = mob;
        ChunkMesher.liteProps = mob;
        this.generator = new WorldGen(seed, this.worldType);
        final boolean mobLow = mob;
        // 1.9.8 Android: 6+ core phones get a second generator thread (there is plenty of idle cores while the
        // render thread is the bottleneck); weaker devices keep one quiet low-priority thread. Desktop unchanged.
        int cores = Runtime.getRuntime().availableProcessors();
        int threads = mobLow ? (cores >= 6 ? 2 : 1) : Math.max(1, Math.min(2, cores - 1));
        this.genCap = threads * 3;
        this.genPool = Executors.newFixedThreadPool(threads, r -> { Thread t = new Thread(r, "InkRealm-Gen"); t.setDaemon(true); if (mobLow) { try { t.setPriority(Thread.NORM_PRIORITY - 1); } catch (Throwable ignored) {} } return t; });
        this.meshPool = Executors.newFixedThreadPool(1, r -> { Thread t = new Thread(r, "InkRealm-Mesh"); t.setDaemon(true); if (mobLow) { try { t.setPriority(Thread.NORM_PRIORITY - 1); } catch (Throwable ignored) {} } return t; });
        this.vertexAttributes = new VertexAttributes(
                new VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
                new VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, "a_texCoord0"),
                new VertexAttribute(VertexAttributes.Usage.ColorUnpacked, 4, "a_color"));
    }

    public static long key(int cx, int cz) { return (((long) cx) << 32) ^ (cz & 0xFFFFFFFFL); }
    public static long posKey(int x, int y, int z) {
        // 1.9.0: y 范围 -300..127，16 位无符号偏置编码（y + 512 始终为正）
        return (((long) x & 0xFFFFFFL) << 40) | (((long) z & 0xFFFFFFL) << 16) | ((y + 512) & 0xFFFFL);
    }
    public static int keyX(long k) { return (int) (k >> 40); }
    public static int keyY(long k) { return (int) (k & 0xFFFFL) - 512; }
    public static int keyZ(long k) { return (int) ((k >> 16) << 40 >> 40); }

    private void ensureOffsets(int radius) {
        if (radius == offsetRadius) return;
        offsetRadius = radius;
        List<int[]> list = new ArrayList<int[]>();
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++)
                if (dx * dx + dz * dz <= (radius + 0.5f) * (radius + 0.5f)) list.add(new int[]{dx, dz});
        list.sort(new Comparator<int[]>() {
            @Override public int compare(int[] a, int[] b) {
                return Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]);
            }
        });
        offsets = list.toArray(new int[0][]);
    }

    /**
     * 1.9.5 性能：主线程高频方块访问的 64 槽直接映射区块缓存，避免 ConcurrentHashMap<Long,...> 每次查询都装箱 Long。
     * 只缓存非空区块；区块卸载时清空缓存，保证不会持有过期区块。生成线程新发布的区块会自动在下次未命中时装入。
     */
    private static final int CHUNK_CACHE_MASK = 63;
    private final long[] chunkCacheKeys = new long[CHUNK_CACHE_MASK + 1];
    private final Chunk[] chunkCacheVals = new Chunk[CHUNK_CACHE_MASK + 1];

    public Chunk getChunk(int cx, int cz) {
        int slot = ((cx * 73856093) ^ (cz * 19349663)) & CHUNK_CACHE_MASK;
        long k = key(cx, cz);
        Chunk c = chunkCacheVals[slot];
        if (c != null && chunkCacheKeys[slot] == k) return c;
        c = chunks.get(k);
        if (c != null) { chunkCacheKeys[slot] = k; chunkCacheVals[slot] = c; }
        return c;
    }

    public void clearChunkCache() {
        for (int i = 0; i < chunkCacheVals.length; i++) chunkCacheVals[i] = null;
    }

    public Chunk getChunkAt(int x, int z) { return getChunk(x >> Chunk.SHIFT, z >> Chunk.SHIFT); }

    public int getBlock(int x, int y, int z) {
        if (y < Chunk.MIN_Y || y >= Chunk.MAX_Y) return 0;
        Chunk c = getChunkAt(x, z);
        if (c == null) return 0;
        return c.get(x & Chunk.MASK, y, z & Chunk.MASK);
    }

    public boolean isSolidAt(int x, int y, int z) { return Blocks.isSolid(getBlock(x, y, z)); }
    public boolean isWaterAt(int x, int y, int z) { return Blocks.isLiquid(getBlock(x, y, z)); }

    /** Main-thread block edit; records the change for saves/network. */
    /** 1.9.5 性能：记录已编辑区域内的电路方块数量，没有电路时完全跳过每 0.2 秒一次的电路求解。 */
    private int circuitBlockCount = -1;

    public static boolean isCircuitBlockId(int id) {
        return id == Blocks.COPPER_WIRE || id == Blocks.CIRCUIT_BOARD || id == Blocks.MICROCHIP || id == Blocks.BLADE_SWITCH
                || id == Blocks.BLADE_SWITCH_ON || id == Blocks.SIGNAL_LAMP || id == Blocks.SIGNAL_LAMP_ON || id == Blocks.PRESSURE_PLATE
                || id == Blocks.BATTERY || id == Blocks.SOLAR_PANEL || id == Blocks.WATER_WHEEL || id == Blocks.HAND_CRANK
                || id == Blocks.PISTON || id == Blocks.EMITTER || id == Blocks.DELAY_BLOCK || id == Blocks.INFRARED || id == Blocks.THRESHOLD
                || id == Blocks.ELECTRIC_MOTOR;
    }

    public boolean hasCircuitBlocks() {
        if (circuitBlockCount < 0) {
            int n = 0;
            for (Integer v : edits.values()) if (v != null && isCircuitBlockId(v.intValue())) n++;
            circuitBlockCount = n;
        }
        return circuitBlockCount > 0;
    }

    public boolean setBlock(int x, int y, int z, int id, boolean record) {
        if (y < Chunk.MIN_Y || y >= Chunk.MAX_Y) return false;
        if (record) edits.put(posKey(x, y, z), id);
        Chunk c = getChunkAt(x, z);
        if (c == null) return false;
        int lx = x & Chunk.MASK, lz = z & Chunk.MASK;
        int oldId;
        synchronized (c) {
            oldId = c.get(lx, y, lz);
            if (oldId == id) return false;
            c.set(lx, y, lz, id);
            c.version++;
            c.meshDirty = true;
        }
        boolean oldLight = isLightBlock(oldId), newLight = isLightBlock(id);
        if (oldLight || newLight) c.updateLightIndex(lx, y, lz, newLight ? id : 0);
        if (circuitBlockCount >= 0) {
            boolean oc = isCircuitBlockId(oldId), nc = isCircuitBlockId(id);
            if (oc != nc) circuitBlockCount = Math.max(0, circuitBlockCount + (nc ? 1 : -1));
        }
        if (lx == 0) markDirty(c.cx - 1, c.cz);
        if (lx == 15) markDirty(c.cx + 1, c.cz);
        if (lz == 0) markDirty(c.cx, c.cz - 1);
        if (lz == 15) markDirty(c.cx, c.cz + 1);
        return true;
    }

    public void applyEdit(int x, int y, int z, int id) { setBlock(x, y, z, id, true); }

    private static boolean isLightBlock(int id) {
        if (id <= 0) return false;
        BlockDef d = Blocks.def(id);
        return d != null && d.luminance > 0.5f;
    }

    public void setTimeFromServer(float t) {
        if (!Float.isNaN(t)) { timeOfDay = ((t % 1f) + 1f) % 1f; dayCount = (int) (t); }
    }

    /** Called by the renderer each frame; dropping to surface releases deep cave meshes to free mobile GPU memory. */
    public void setWantDeep(boolean want) {
        if (wantDeep == want) return;
        wantDeep = want;
        if (!want) {
            for (Chunk c : chunks.values()) {
                if (c.deepMesh != null) { c.deepMesh.dispose(); c.deepMesh = null; }
                c.deepVersion = -1;
            }
        }
    }

    private void markDirty(int cx, int cz) {
        Chunk c = getChunk(cx, cz);
        if (c != null) { synchronized (c) { c.version++; c.meshDirty = true; } }
    }

    private void scheduleGen(final int cx, final int cz) {
        final long k = key(cx, cz);
        if (chunks.containsKey(k) || genPending.putIfAbsent(k, Boolean.TRUE) != null) return;
        genJobs.incrementAndGet();
        try {
            genPool.submit(new Runnable() {
                @Override public void run() {
                    try {
                        Chunk c = new Chunk(cx, cz);
                        generator.generate(c);
                        // apply edits that belong to this chunk before publishing it
                        for (java.util.Map.Entry<Long, Integer> e : edits.entrySet()) {
                            long pk = e.getKey();
                            int px = keyX(pk), pz = keyZ(pk);
                            if ((px >> Chunk.SHIFT) == cx && (pz >> Chunk.SHIFT) == cz) {
                                int py = keyY(pk);
                                if (py >= Chunk.MIN_Y && py < Chunk.MAX_Y) c.set(px & Chunk.MASK, py, pz & Chunk.MASK, e.getValue());
                            }
                        }
                        c.rebuildLightIndex();
                        c.version = 1;
                        c.meshDirty = true;
                        chunks.put(k, c);
                        newlyGenerated.add(k);
                    } catch (Throwable t) {
                        System.err.println("[InkRealm] chunk gen failed: " + t);
                    } finally {
                        genPending.remove(k);
                        genJobs.decrementAndGet();
                    }
                }
            });
        } catch (Exception e) {
            genPending.remove(k); genJobs.decrementAndGet();
        }
    }

    private boolean neighborhoodReady(int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            Chunk c = getChunk(cx + dx, cz + dz);
            if (c == null || !c.generated) return false;
        }
        return true;
    }

    /** Reused 9-slot scratch for snapshot(): [cz-1 group L,M,R][cz group L,M,R][cz+1 group L,M,R]. Mesh worker only. */
    private final short[][] snapSrc = new short[9][];

    /**
     * 1.9.9: layer-major snapshot copy. The old loop walked 18x18 columns and wrote snap with a 324-short stride,
     * causing poor cache locality on phones. Now every 16-block source row is copied with one System.arraycopy
     * into a contiguous destination row (written sequentially layer by layer), and each of the 9 source chunks is
     * synced only once. The returned snapshot contents are identical to the previous implementation.
     */
    private short[] snapshot(int cx, int cz, boolean withDeep) {
        short[] snap = snapPool.poll();
        if (snap == null) snap = new short[18 * Chunk.SY * 18];
        final short[][] refs = snapSrc;
        for (int g = 0; g < 3; g++) {
            for (int ox = 0; ox < 3; ox++) {
                Chunk c = chunks.get(key(cx + ox - 1, cz + g - 1));
                refs[g * 3 + ox] = c == null ? null : lockBlocks(c);
            }
        }
        // y < 0 layers are only needed when deep meshing; all 18x18 columns of the copied layers are overwritten.
        final int yiStart = withDeep ? 0 : -Chunk.MIN_Y;
        for (int yi = yiStart; yi < Chunk.SY; yi++) {
            final int srcBase = yi * 256, dstBase = yi * 324;
            for (int r = 0; r < 18; r++) {
                final int gi = r == 0 ? 0 : (r <= 16 ? 3 : 6);
                final int lz = r == 0 ? 15 : (r == 17 ? 0 : r - 1);
                final short[] bl = refs[gi], bm = refs[gi + 1], br = refs[gi + 2];
                final int src = srcBase + lz * 16, dst = dstBase + r * 18;
                snap[dst] = bl == null ? 0 : bl[src + 15];
                if (bm != null) System.arraycopy(bm, src, snap, dst + 1, 16);
                else for (int k = 1; k <= 16; k++) snap[dst + k] = 0;
                snap[dst + 17] = br == null ? 0 : br[src];
            }
        }
        return snap;
    }

    private static short[] lockBlocks(Chunk c) {
        synchronized (c) { return c.blocks; }
    }

    private void scheduleMesh(final int cx, final int cz) {
        final Chunk c = getChunk(cx, cz);
        if (c == null || !c.generated || c.meshing) return;
        if (!neighborhoodReady(cx, cz)) return;
        final int version;
        synchronized (c) {
            boolean needDeep = wantDeep && c.deepVersion != c.version;
            if (!c.meshDirty && c.uploadedVersion == c.version && !needDeep) return;
            c.meshing = true;
            version = c.version;
        }
        final boolean withDeep = wantDeep;
        meshJobs.incrementAndGet();
        try {
            meshPool.submit(new Runnable() {
                @Override public void run() {
                    short[] snap = null;
                    try {
                        // 1.10.16: 快照拷贝（~82KB）移出渲染线程，避免每帧派发区块网格时卡一下
                        snap = snapshot(cx, cz, withDeep);
                        ChunkMesher.MeshData data = ChunkMesher.build(snap, cx, cz, version, withDeep);
                        meshResults.add(data);
                    } catch (Throwable t) {
                        System.err.println("[InkRealm] mesh build failed: " + t);
                        c.meshing = false;
                        meshJobs.decrementAndGet();
                    } finally {
                        if (snap != null && snapPool.size() < 4) snapPool.offer(snap);
                    }
                }
            });
        } catch (Exception e) {
            c.meshing = false; meshJobs.decrementAndGet();
        }
    }

    private Mesh makeMesh(float[] data) {
        if (data == null || data.length == 0) return null;
        Mesh m = new Mesh(false, data.length / ChunkMesher.FLOATS_PER_VERTEX, 0, vertexAttributes);
        m.setVertices(data);
        return m;
    }

    /** Called once per frame on the GL thread. Keeps a bubble of chunks around the player. */
    public void update(float playerX, float playerZ, int radius) {
        update(playerX, playerZ, radius, 0);
    }

    /**
     * 1.10.16 区块预加载：在渲染视距之外再提前生成 + 建网 preload 圈区块。
     * 生成/网格仍走后台线程与逐帧上传预算（视距内优先，预加载区每帧极小预算），
     * 这样玩家前进或转头时，新进入视野的区块早已就绪，不再因临时生成/上传而掉帧抖动。
     */
    public void update(float playerX, float playerZ, int radius, int preload) {
        uploadedThisFrame = 0;
        if (disposed) return;
        preload = Math.max(0, Math.min(8, preload));
        viewDistance = radius;
        preloadDistance = preload;
        int loadRadius = radius + preload;
        ensureOffsets(loadRadius + 1);
        int pcx = (int) Math.floor(playerX) >> Chunk.SHIFT, pcz = (int) Math.floor(playerZ) >> Chunk.SHIFT;

        // drain generated chunks and mark neighbors for remeshing
        Long nk;
        while ((nk = newlyGenerated.poll()) != null) {
            int gx = (int) (nk >> 32), gz = (int) (long) nk.intValue();
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) markDirty(gx + dx, gz + dz);
        }

        // upload a small budget of meshes per frame for stable frame times
        // 1.10.16: 预加载区（渲染圈之外）的网格上传单独限速（每帧最多 1 块 + ~2ms），
        // 避免后台预加载把 GPU 上传尖峰打进正在操作的主画面；视距内的网格仍优先上传。
        long start = System.nanoTime();
        final int uploadCap = mobileLow ? 2 : 3;
        final long uploadBudget = mobileLow ? 4_500_000L : 7_000_000L;
        final int farCap = 1;
        final long farBudget = mobileLow ? 1_500_000L : 2_000_000L;
        int nearCount = 0, farCount = 0;
        long nearNs = 0L, farNs = 0L;
        float renderBubble2 = (radius + 1.5f) * (radius + 1.5f);
        int pendingThisFrame = meshResults.size();
        for (int qi = 0; qi < pendingThisFrame; qi++) {
            ChunkMesher.MeshData md = meshResults.poll();
            if (md == null) break;
            float ddx = md.cx - pcx, ddz = md.cz - pcz;
            boolean urgent = ddx * ddx + ddz * ddz <= renderBubble2;
            if (urgent) {
                if (nearCount >= uploadCap || (nearNs > uploadBudget && nearCount > 0)) { meshResults.add(md); continue; }
            } else {
                if (farCount >= farCap || farNs > farBudget) { meshResults.add(md); continue; }
            }
            long t0 = System.nanoTime();
            meshJobs.decrementAndGet();
            Chunk c = getChunk(md.cx, md.cz);
            if (c == null) continue;
            c.meshing = false;
            if (md.version != c.version) { c.meshDirty = true; continue; }
            Mesh oldO = c.opaqueMesh, oldW = c.waterMesh, oldD = c.deepMesh;
            c.opaqueMesh = makeMesh(md.opaque);
            c.waterMesh = makeMesh(md.water);
            boolean keepDeep = md.builtDeep && wantDeep;
            c.deepMesh = keepDeep ? makeMesh(md.deep) : null;
            c.deepVersion = keepDeep ? md.version : -1;
            if (oldO != null) oldO.dispose();
            if (oldW != null) oldW.dispose();
            if (oldD != null) oldD.dispose();
            c.uploadedVersion = md.version;
            c.meshDirty = false;
            uploadedThisFrame++;
            long spent = System.nanoTime() - t0;
            if (urgent) { nearCount++; nearNs += spent; }
            else { farCount++; farNs += spent; }
        }

        // request generation in rings (limited in-flight jobs); throttled to every 4th frame
        // 1.9.8: with two mobile generator threads scan every 2nd frame so both stay fed during startup/travel.
        if ((genScanTick++ & (mobileLow && genCap > 3 ? 1 : 3)) == 0 && genJobs.get() < genCap) {
            for (int[] o : offsets) {
                if (genJobs.get() >= genCap) break;
                int cx = pcx + o[0], cz = pcz + o[1];
                if (!chunks.containsKey(key(cx, cz)) && !genPending.containsKey(key(cx, cz))) {
                    scheduleGen(cx, cz);
                }
            }
        }

        // schedule meshing for loaded chunks (nearest first)
        int meshCap = mobileLow ? 1 : 2;
        if (meshJobs.get() < meshCap) {
            for (int[] o : offsets) {
                if (meshJobs.get() >= meshCap) break;
                int cx = pcx + o[0], cz = pcz + o[1];
                Chunk c = getChunk(cx, cz);
                if (c == null || c.meshing) continue;
                if (!c.meshDirty && c.uploadedVersion == c.version && !(wantDeep && c.deepVersion != c.version)) continue;
                scheduleMesh(cx, cz);
            }
        }

        // unload distant chunks
        if (pcx != lastCx || pcz != lastCz) {
            lastCx = pcx; lastCz = pcz;
            int limit = radius + preload + 3;
            boolean cleared = false;
            for (java.util.Map.Entry<Long, Chunk> e : chunks.entrySet()) {
                Chunk c = e.getValue();
                if (Math.abs(c.cx - pcx) > limit || Math.abs(c.cz - pcz) > limit) {
                    chunks.remove(e.getKey(), c);
                    cleared = true;
                    disposeChunkMesh(c);
                }
            }
            if (cleared) clearChunkCache();
        }
        if (disposed) clearChunkCache();
    }

    private void disposeChunkMesh(Chunk c) {
        // safe on main thread
        if (c.opaqueMesh != null) { c.opaqueMesh.dispose(); c.opaqueMesh = null; }
        if (c.waterMesh != null) { c.waterMesh.dispose(); c.waterMesh = null; }
        if (c.deepMesh != null) { c.deepMesh.dispose(); c.deepMesh = null; }
        c.deepVersion = -1;
        c.uploadedVersion = -1;
    }

    /** Number of chunk columns that are generated & meshed around a point, used by loading screens. */
    public int loadedCount(int centerCx, int centerCz, int radius) {
        int n = 0;
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            Chunk c = getChunk(centerCx + dx, centerCz + dz);
            if (c != null && c.generated) n++;
        }
        return n;
    }

    public boolean centerReady(int centerCx, int centerCz) {
        Chunk c = getChunk(centerCx, centerCz);
        return c != null && c.generated && c.uploadedVersion == c.version && (c.opaqueMesh != null || c.deepMesh != null);
    }

    public BlockHit raycast(Vector3 origin, Vector3 dir, float maxDist) {
        return raycast(origin, dir, maxDist, new BlockHit());
    }

    /**
     * 1.9.6 性能：复用调用方提供的 BlockHit 实例，瞄准射线每帧不再分配新对象（安卓 GC 友好）。
     * 返回 null 表示未命中；命中时返回传入的 out 并写入结果。
     */
    public BlockHit raycast(Vector3 origin, Vector3 dir, float maxDist, BlockHit out) {
        float dx = dir.x, dy = dir.y, dz = dir.z;
        int x = (int) Math.floor(origin.x), y = (int) Math.floor(origin.y), z = (int) Math.floor(origin.z);
        int stepX = dx > 0 ? 1 : (dx < 0 ? -1 : 0);
        int stepY = dy > 0 ? 1 : (dy < 0 ? -1 : 0);
        int stepZ = dz > 0 ? 1 : (dz < 0 ? -1 : 0);
        float tDeltaX = stepX == 0 ? Float.MAX_VALUE : Math.abs(1f / dx);
        float tDeltaY = stepY == 0 ? Float.MAX_VALUE : Math.abs(1f / dy);
        float tDeltaZ = stepZ == 0 ? Float.MAX_VALUE : Math.abs(1f / dz);
        float tMaxX = stepX == 0 ? Float.MAX_VALUE : (stepX > 0 ? (x + 1 - origin.x) : (origin.x - x)) * tDeltaX;
        float tMaxY = stepY == 0 ? Float.MAX_VALUE : (stepY > 0 ? (y + 1 - origin.y) : (origin.y - y)) * tDeltaY;
        float tMaxZ = stepZ == 0 ? Float.MAX_VALUE : (stepZ > 0 ? (z + 1 - origin.z) : (origin.z - z)) * tDeltaZ;
        int px = x, py = y, pz = z, face = -1;
        float t = 0f;
        for (int i = 0; i < 256 && t <= maxDist; i++) {
            int id = getBlock(x, y, z);
            if (id != 0 && id != Blocks.WATER) {
                BlockDef def = Blocks.def(id);
                if (def != null) {
                    out.x = x; out.y = y; out.z = z; out.px = px; out.py = py; out.pz = pz;
                    out.face = face; out.distance = t;
                    return out;
                }
            }
            px = x; py = y; pz = z;
            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                t = tMaxX; tMaxX += tDeltaX; x += stepX; face = stepX > 0 ? 1 : 0;
            } else if (tMaxY < tMaxZ) {
                t = tMaxY; tMaxY += tDeltaY; y += stepY; face = stepY > 0 ? 3 : 2;
            } else {
                t = tMaxZ; tMaxZ += tDeltaZ; z += stepZ; face = stepZ > 0 ? 5 : 4;
            }
            if (y < Chunk.MIN_Y - 1 || y > Chunk.MAX_Y + 1) break;
        }
        return null;
    }

    // ================================================================== 1.3.0 circuits (switch / wire / PCB / chip / lamp)
    private static final int[] CIRCUIT_DX = {1, -1, 0, 0, 0, 0};
    private static final int[] CIRCUIT_DY = {0, 0, 1, -1, 0, 0};
    private static final int[] CIRCUIT_DZ = {0, 0, 0, 0, 1, -1};

    private static boolean isWire(int id) {
        return id == Blocks.COPPER_WIRE || id == Blocks.CIRCUIT_BOARD || id == Blocks.MICROCHIP || id == Blocks.BLADE_SWITCH_ON;
    }
    private static boolean isSwitch(int id) { return id == Blocks.BLADE_SWITCH || id == Blocks.BLADE_SWITCH_ON; }

    /** Number of signal lamps currently glowing (for the F3 overlay). */
    public volatile int circuitLitLamps = 0;
    /** Number of powered conductor/source positions in the last circuit solve. */
    public volatile int circuitPoweredCount = 0;

    // ================================================================== 1.6.0 power grid, signs & machine state
    public static final int[] FDX = {0, 1, 0, -1}, FDZ = {-1, 0, 1, 0};
    public final java.util.concurrent.ConcurrentHashMap<Long, String> signs = new java.util.concurrent.ConcurrentHashMap<Long, String>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Integer> blockFacing = new java.util.concurrent.ConcurrentHashMap<Long, Integer>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Integer> thresholdLevel = new java.util.concurrent.ConcurrentHashMap<Long, Integer>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Integer> circuitSignal = new java.util.concurrent.ConcurrentHashMap<Long, Integer>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Float> batteryCharge = new java.util.concurrent.ConcurrentHashMap<Long, Float>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Float> crankSpin = new java.util.concurrent.ConcurrentHashMap<Long, Float>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Float> emitterCd = new java.util.concurrent.ConcurrentHashMap<Long, Float>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Boolean> delayState = new java.util.concurrent.ConcurrentHashMap<Long, Boolean>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Boolean> delayTarget = new java.util.concurrent.ConcurrentHashMap<Long, Boolean>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Float> delayTimer = new java.util.concurrent.ConcurrentHashMap<Long, Float>();
    public final java.util.concurrent.ConcurrentHashMap<Long, Boolean> pistonOut = new java.util.concurrent.ConcurrentHashMap<Long, Boolean>();
    /** 1.7.0 electric motor pulse phase (0..1.2s): first half of every cycle energises the output side. */
    public volatile float motorPhase = 0f;
    /** Entity feet positions [x,y,z] for pressure plates / proximity sensor / infrared ray. Refreshed by GameScreen. */
    public volatile java.util.List<float[]> powerEntities = java.util.Collections.emptyList();
    /** Emitter shots produced by the solver; GameScreen consumes them to spawn particles and hurt mobs. */
    public final java.util.concurrent.ConcurrentLinkedQueue<float[]> emitterHits = new java.util.concurrent.ConcurrentLinkedQueue<float[]>();

    public int facingAt(int x, int y, int z) {
        Integer f = blockFacing.get(posKey(x, y, z));
        return f == null ? 0 : f;
    }
    public void setFacing(int x, int y, int z, int f) { blockFacing.put(posKey(x, y, z), f & 3); }
    public float batteryOf(int x, int y, int z) { return batteryCharge.getOrDefault(posKey(x, y, z), 320f); }
    public int threatLevelAt(int x, int y, int z) { return thresholdLevel.getOrDefault(posKey(x, y, z), 8); }
    public int signalAtPos(int x, int y, int z) { return circuitSignal.getOrDefault(posKey(x, y, z), 0); }
    public String signAt(int x, int y, int z) { return signs.get(posKey(x, y, z)); }
    public void setSign(int x, int y, int z, String text) {
        long k = posKey(x, y, z);
        if (text == null || text.trim().isEmpty()) signs.remove(k); else signs.put(k, text.trim());
    }
    public boolean isPoweredAt(int x, int y, int z) {
        for (int d = 0; d < 6; d++) {
            int ny = y + CIRCUIT_DY[d];
            if (ny < Chunk.MIN_Y || ny >= Chunk.MAX_Y) continue;
            if (signalAtPos(x + CIRCUIT_DX[d], ny, z + CIRCUIT_DZ[d]) >= 1) return true;
        }
        return false;
    }

    public void recomputeCircuit(float px, float py, float pz) { recomputeCircuit(px, py, pz, 0.2f); }

    /**
     * 1.6.0 power-network solver: signal levels 1..15 flow through copper wire / PCB / microchip / closed blades.
     * Sources: closed switch, active pressure plate, proximity sensor, infrared beam, hand crank (timed),
     * solar panel (daytime), water wheel (adjacent water), charged battery (12), delayed/threshold outputs.
     * Consumers: signal lamps, piston, emitter, and batteries charge from connected generators.
     */
    public void recomputeCircuit(final float px, final float py, final float pz, float delta) {
        if (disposed) return;
        if (!hasCircuitBlocks()) return;
        if (delta <= 0f || delta > 1f) delta = 0.2f;
        final java.util.HashMap<Long, Integer> sig = new java.util.HashMap<Long, Integer>();
        final java.util.PriorityQueue<long[]> pq = new java.util.PriorityQueue<long[]>(64, new java.util.Comparator<long[]>() {
            @Override public int compare(long[] a, long[] b) { return Integer.compare((int) b[1], (int) a[1]); }
        });
        final java.util.ArrayList<Long> lamps = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> batteries = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> solars = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> wheels = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> cranks = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> sensors = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> infrareds = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> thresholds = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> delays = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> pistons = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> emitters = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> motors = new java.util.ArrayList<Long>();
        final java.util.ArrayList<Long> plates = new java.util.ArrayList<Long>();
        final java.util.ArrayList<float[]> ents = new java.util.ArrayList<float[]>();
        java.util.List<float[]> pe = powerEntities;
        if (pe != null) ents.addAll(pe);
        ents.add(new float[]{px, py, pz});
        for (java.util.Map.Entry<Long, Integer> e : edits.entrySet()) {
            long pk = e.getKey();
            int id = e.getValue() == null ? 0 : e.getValue();
            if (id == Blocks.PRESSURE_PLATE) plates.add(pk);
            else if (id == Blocks.SIGNAL_LAMP || id == Blocks.SIGNAL_LAMP_ON) lamps.add(pk);
            else if (id == Blocks.BATTERY) batteries.add(pk);
            else if (id == Blocks.SOLAR_PANEL) solars.add(pk);
            else if (id == Blocks.WATER_WHEEL) wheels.add(pk);
            else if (id == Blocks.HAND_CRANK) cranks.add(pk);
            else if (id == Blocks.INFRARED) infrareds.add(pk);
            else if (id == Blocks.THRESHOLD) thresholds.add(pk);
            else if (id == Blocks.DELAY_BLOCK) delays.add(pk);
            else if (id == Blocks.PISTON) pistons.add(pk);
            else if (id == Blocks.EMITTER) emitters.add(pk);
            else if (id == Blocks.ELECTRIC_MOTOR) motors.add(pk);
        }
        motorPhase += delta;
        while (motorPhase >= 1.2f) motorPhase -= 1.2f;
        final boolean motorPulse = motorPhase < 0.6f;
        final boolean day = timeOfDay > 0.20f && timeOfDay < 0.80f;

        // --- evaluate entity sensors (pressure plate / proximity sensor use PRESSURE_PLATE; infrared scans a ray)
        final java.util.HashSet<Long> activeSensors = new java.util.HashSet<Long>();
        for (long pk : plates) {
            int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
            if (entityNear(ents, x + 0.5f, y, z + 0.5f, 0.95f, 1.45f)) activeSensors.add(pk);
        }
        final java.util.HashSet<Long> activeInfrared = new java.util.HashSet<Long>();
        for (long pk : infrareds) {
            int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
            int f = facingAt(x, y, z);
            for (int step = 1; step <= 8; step++) {
                int bx = x + FDX[f] * step, bz = z + FDZ[f] * step;
                int bid = getBlock(bx, y, bz);
                if (bid != Blocks.AIR && Blocks.def(bid) != null && Blocks.def(bid).solid) break;
                if (entityNear(ents, bx + 0.5f, y, bz + 0.5f, 0.95f, 1.8f)) { activeInfrared.add(pk); break; }
            }
        }
        // --- countdown timers
        final java.util.HashMap<Long, Float> spinNow = new java.util.HashMap<Long, Float>();
        for (long pk : cranks) {
            float cs = crankSpin.getOrDefault(pk, 0f);
            if (cs > 0f) { cs = Math.max(0f, cs - delta); crankSpin.put(pk, cs); }
            spinNow.put(pk, cs);
        }
        // --- seed sources into priority queue
        final java.util.HashSet<Long> sourceCells = new java.util.HashSet<Long>();
        for (java.util.Map.Entry<Long, Integer> e : edits.entrySet()) {
            long pk = e.getKey();
            int id = e.getValue() == null ? 0 : e.getValue();
            if (id == Blocks.BLADE_SWITCH_ON) { sourceCells.add(pk); injectSource(sig, pq, sourceCells, pk, 15); }
        }
        for (long pk : activeSensors) injectSource(sig, pq, sourceCells, pk, 15);
        for (long pk : activeInfrared) injectSource(sig, pq, sourceCells, pk, 15);
        for (long pk : cranks) if (spinNow.get(pk) > 0f) injectSource(sig, pq, sourceCells, pk, 15);
        for (long pk : solars) if (day) injectSource(sig, pq, sourceCells, pk, 13);
        for (long pk : wheels) {
            int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
            if (getBlock(x + 1, y, z) == Blocks.WATER || getBlock(x - 1, y, z) == Blocks.WATER
                    || getBlock(x, y, z + 1) == Blocks.WATER || getBlock(x, y, z - 1) == Blocks.WATER
                    || getBlock(x, y + 1, z) == Blocks.WATER) injectSource(sig, pq, sourceCells, pk, 14);
        }
        for (long pk : batteries) {
            float ch = batteryCharge.getOrDefault(pk, 320f);
            if (ch > 0.5f) injectSource(sig, pq, sourceCells, pk, 12);
        }
        for (long pk : delays) if (Boolean.TRUE.equals(delayState.get(pk))) {
            int f = facingAt(keyX(pk), keyY(pk), keyZ(pk));
            injectSource(sig, pq, sourceCells, posKey(keyX(pk) + FDX[f], keyY(pk), keyZ(pk) + FDZ[f]), 15);
        }
        propagate(sig, pq);
        // --- threshold detectors, electric motors & delay blocks (2 refinement passes)
        for (int pass = 0; pass < 2; pass++) {
            for (long pk : motors) {
                int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
                boolean powered = isPoweredAt(x, y, z) || signalAtPos(x, y, z) >= 1;
                if (powered && motorPulse) {
                    int f = facingAt(x, y, z);
                    injectSource(sig, pq, sourceCells, pk, 15);
                    injectSource(sig, pq, sourceCells, posKey(x + FDX[f], y, z + FDZ[f]), 15);
                }
            }
            for (long pk : thresholds) {
                int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
                int f = facingAt(x, y, z);
                int bx = x - FDX[f], bz = z - FDZ[f];
                int in = sig.containsKey(posKey(bx, y, bz)) ? sig.get(posKey(bx, y, bz)) : 0;
                int th = thresholdLevel.getOrDefault(pk, 8);
                if (in >= th) injectSource(sig, pq, sourceCells, posKey(x + FDX[f], y, z + FDZ[f]), 15);
            }
            for (long pk : delays) {
                int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
                int f = facingAt(x, y, z);
                int bk = 0;
                long bkey = posKey(x - FDX[f], y, z - FDZ[f]);
                Integer bs = sig.get(bkey); if (bs != null) bk = bs;
                boolean in = bk >= 1;
                Boolean tgt = delayTarget.get(pk);
                if (tgt == null || tgt.booleanValue() != in) { delayTarget.put(pk, in); delayTimer.put(pk, 1.2f); tgt = in; }
                float tm = delayTimer.getOrDefault(pk, 1.2f) - delta;
                if (tm <= 0f) {
                    boolean cur = Boolean.TRUE.equals(delayState.get(pk));
                    if (cur != tgt) {
                        delayState.put(pk, tgt);
                        if (tgt) injectSource(sig, pq, sourceCells, posKey(x + FDX[f], y, z + FDZ[f]), 15);
                    }
                    delayTimer.put(pk, 0f);
                } else delayTimer.put(pk, tm);
            }
            propagate(sig, pq);
        }
        // --- publish signals
        circuitSignal.clear();
        circuitSignal.putAll(sig);
        int poweredCount = 0;
        for (java.util.Map.Entry<Long, Integer> e : sig.entrySet()) if (e.getValue() >= 1) poweredCount++;
        circuitPoweredCount = poweredCount;

        // --- lamps
        int lit = 0;
        for (long pk : lamps) {
            int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
            boolean on = isPoweredAt(x, y, z);
            if (on) lit++;
            int cur = getBlock(x, y, z);
            int want = on ? Blocks.SIGNAL_LAMP_ON : Blocks.SIGNAL_LAMP;
            if ((cur == Blocks.SIGNAL_LAMP || cur == Blocks.SIGNAL_LAMP_ON) && cur != want) setBlock(x, y, z, want, false);
        }
        circuitLitLamps = lit;

        // --- pistons
        for (long pk : pistons) {
            int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
            boolean on = isPoweredAt(x, y, z);
            boolean ext = Boolean.TRUE.equals(pistonOut.get(pk));
            int f = facingAt(x, y, z);
            int fx = x + FDX[f], fz = z + FDZ[f];
            int front = getBlock(fx, y, fz);
            BlockDef fd = Blocks.def(front);
            boolean replaceable = front == Blocks.AIR || front == Blocks.WATER || (fd != null && !fd.solid && !fd.liquid);
            if (on && !ext) {
                if (replaceable && setBlock(fx, y, fz, Blocks.PISTON_HEAD, false)) pistonOut.put(pk, Boolean.TRUE);
            } else if (!on && ext) {
                if (front == Blocks.PISTON_HEAD) setBlock(fx, y, fz, Blocks.AIR, false);
                pistonOut.put(pk, Boolean.FALSE);
            }
        }

        // --- emitters
        for (long pk : emitters) {
            int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
            boolean on = isPoweredAt(x, y, z);
            float cd = Math.max(0f, emitterCd.getOrDefault(pk, 0f) - delta);
            if (on && cd <= 0f) {
                int f = facingAt(x, y, z);
                emitterHits.add(new float[]{x + 0.5f, y + 0.6f, z + 0.5f, FDX[f], 0f, FDZ[f]});
                cd = 1.4f;
            }
            emitterCd.put(pk, cd);
        }

        // --- battery charge: connected generators add, connected consumers drain
        for (long pk : batteries) {
            int bx = keyX(pk), by = keyY(pk), bz = keyZ(pk);
            float[] rn = batteryNetStats(bx, by, bz, sig, day, spinNow);
            float charge = batteryCharge.getOrDefault(pk, 320f) + rn[0] * delta;
            charge = Math.max(0f, Math.min(1000f, charge));
            batteryCharge.put(pk, charge);
        }
    }

    private static boolean entityNear(java.util.List<float[]> ents, float cx, float cy, float cz, float r, float ry) {
        for (float[] e : ents) {
            if (Math.abs(e[0] - cx) <= r && Math.abs(e[2] - cz) <= r && e[1] >= cy - 0.6f && e[1] <= cy + ry) return true;
        }
        return false;
    }

    private static void injectSource(java.util.HashMap<Long, Integer> sig, java.util.PriorityQueue<long[]> pq,
                                     java.util.HashSet<Long> sources, long pk, int level) {
        sources.add(pk);
        Integer cur = sig.get(pk);
        if (cur == null || cur < level) {
            sig.put(pk, level);
            pq.add(new long[]{pk, level});
        }
    }

    private void propagate(java.util.HashMap<Long, Integer> sig, java.util.PriorityQueue<long[]> pq) {
        int guard = 0;
        while (!pq.isEmpty() && guard++ < 20000) {
            long[] cur = pq.poll();
            long pk = cur[0]; int lvl = (int) cur[1];
            Integer best = sig.get(pk);
            if (best != null && best > lvl) continue;
            int x = keyX(pk), y = keyY(pk), z = keyZ(pk);
            if (lvl <= 1) continue;
            for (int d = 0; d < 6; d++) {
                int nx = x + CIRCUIT_DX[d], ny = y + CIRCUIT_DY[d], nz = z + CIRCUIT_DZ[d];
                if (ny < Chunk.MIN_Y || ny >= Chunk.MAX_Y) continue;
                long nk = posKey(nx, ny, nz);
                int nid = getBlock(nx, ny, nz);
                if (!isWire(nid)) continue;
                int nl = lvl - 1;
                Integer old = sig.get(nk);
                if (old == null || old < nl) { sig.put(nk, nl); pq.add(new long[]{nk, nl}); }
            }
        }
    }


    /** Returns {netChargePerSecond} for a battery network: solar/water/crank generation minus lamp/machine drain. */
    private float[] batteryNetStats(int bx, int by, int bz, java.util.HashMap<Long, Integer> sig, boolean day, java.util.HashMap<Long, Float> spinNow) {
        float rate = 0f, drain = 0f;
        java.util.HashSet<Long> seen = new java.util.HashSet<Long>();
        java.util.ArrayDeque<long[]> q = new java.util.ArrayDeque<long[]>();
        long start = posKey(bx, by, bz);
        seen.add(start); q.add(new long[]{bx, by, bz});
        int guard = 0;
        while (!q.isEmpty() && guard++ < 900) {
            long[] p = q.poll();
            int x = (int) p[0], y = (int) p[1], z = (int) p[2];
            for (int d = 0; d < 6; d++) {
                int nx = x + CIRCUIT_DX[d], ny = y + CIRCUIT_DY[d], nz = z + CIRCUIT_DZ[d];
                if (ny < Chunk.MIN_Y || ny >= Chunk.MAX_Y) continue;
                long nk = posKey(nx, ny, nz);
                if (!seen.add(nk)) continue;
                int nid = getBlock(nx, ny, nz);
                if (nid == Blocks.AIR) continue;
                boolean traverse = isWire(nid) || nid == Blocks.BATTERY || nid == Blocks.SOLAR_PANEL || nid == Blocks.WATER_WHEEL
                        || nid == Blocks.HAND_CRANK || nid == Blocks.SIGNAL_LAMP || nid == Blocks.SIGNAL_LAMP_ON
                        || nid == Blocks.EMITTER || nid == Blocks.PISTON || nid == Blocks.DELAY_BLOCK || nid == Blocks.THRESHOLD
                        || nid == Blocks.INFRARED || nid == Blocks.BLADE_SWITCH || nid == Blocks.BLADE_SWITCH_ON
                        || nid == Blocks.ELECTRIC_MOTOR;
                if (!traverse) { seen.remove(nk); continue; }
                if (nid == Blocks.SOLAR_PANEL && day) rate += 3.2f;
                else if (nid == Blocks.WATER_WHEEL) {
                    if (getBlock(nx + 1, ny, nz) == Blocks.WATER || getBlock(nx - 1, ny, nz) == Blocks.WATER
                            || getBlock(nx, ny, nz + 1) == Blocks.WATER || getBlock(nx, ny, nz - 1) == Blocks.WATER
                            || getBlock(nx, ny + 1, nz) == Blocks.WATER) rate += 5.0f;
                } else if (nid == Blocks.HAND_CRANK) {
                    Float cs = spinNow.get(nk); if (cs != null && cs > 0f) rate += 8.0f;
                } else if (nid == Blocks.SIGNAL_LAMP_ON) drain += 0.35f;
                else if (nid == Blocks.EMITTER && isPoweredAt(nx, ny, nz)) drain += 1.0f;
                else if (nid == Blocks.PISTON && isPoweredAt(nx, ny, nz)) drain += 0.8f;
                else if (nid == Blocks.ELECTRIC_MOTOR && isPoweredAt(nx, ny, nz)) drain += 1.2f;
                else if (nid == Blocks.DELAY_BLOCK) drain += 0.15f;
                else if (nid == Blocks.THRESHOLD || nid == Blocks.INFRARED) drain += 0.10f;
                q.add(new long[]{nx, ny, nz});
            }
        }
        return new float[]{rate - drain};
    }

    @Override public void dispose() {
        disposed = true;
        genPool.shutdownNow();
        meshPool.shutdownNow();
        if (Gdx.app != null && Gdx.gl != null) {
            for (Chunk c : chunks.values()) disposeChunkMesh(c);
        }
        chunks.clear();
        clearChunkCache();
        meshResults.clear();
        newlyGenerated.clear();
    }
}
