package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.continuity.WorldHistory;
import com.github.xandergos.terraindiffusionmc.infinitetensor.FloatTensor;
import com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.underkingdom.KSites;
import com.github.xandergos.terraindiffusionmc.world.HeightConverter;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Finds the place of an Ironspire in every square of {@value #CELL} by {@value #CELL} chunks: level ground near
 * mountains. The coarse map of the world names up to three spots per square, which costs next to nothing; only land near
 * one of them waits for a look at the real terrain there. A low-priority thread does both ahead of every player.
 *
 * <p>An Ironspire that was begun is remembered with the world, so an update that changes the land or the search never
 * leaves one half built.</p>
 */
public final class SSites {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Ironspire");
    /** Width of a square in chunks (5120 blocks). */
    static final int CELL = 320;
    private static final int BLOCKS = CELL * 16, EDGE = 840, STEP = 256, SPOTS = 3, SHIFT = 192;
    /** Half the width of the ground that has to be about level. */
    private static final int WIDE = 496;
    /** The ground inside the ring may differ by this much before it is levelled; a mountain nearby has to be higher than the plain by {@link #MOUNTAIN}. */
    private static final int UNEVEN = 72, MOUNTAIN = 110;

    /** One square: the spots, and the plan once somebody had to know. */
    private static final class Cell {
        /** Held while the real terrain is looked at, which takes long; whoever only needs the spots does not wait for it. */
        final Object search = new Object();
        volatile int[][] spots;
        volatile boolean known;
        /** Somebody waits for the answer, so the background search stops and leaves it to them. */
        volatile boolean urgent;
        volatile SPlan plan;
    }

    private static final Map<Long, Cell> CELLS = new ConcurrentHashMap<>();
    private static final Map<Long, SPlan> BEGUN = new ConcurrentHashMap<>();
    private static final java.util.Set<Long> ASKED = ConcurrentHashMap.newKeySet();
    /** The search can wait minutes for a quiet moment, so the drawing has a thread of its own. */
    private static final ExecutorService WORKER = thread("TTD-Ironspire-Index"), DRAWER = thread("TTD-Ironspire-Drawing");

    private static ExecutorService thread(String name) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY + 1);
            return t;
        });
    }

    private static volatile int floor, ceiling;
    private static volatile long worldSeed;
    private static volatile boolean bound;
    private static volatile boolean dirty;

    private static final String SEARCHED = "searched";
    /** Squares that were searched in an earlier session, as they were saved. */
    private static volatile CompoundTag found = new CompoundTag();

    /** What the result of a search depends on; with other rules every square is searched again. */
    private static String rules() {
        return TerrainDiffusionConfig.ironspireMinDistance() + "/" + WorldScaleManager.getHorizontalScale() + "/"
                + FabricLoader.getInstance().getModContainer(TerrainDiffusionMc.MOD_ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    /** The ones that were begun, and the squares that were searched, saved with the world. */
    static final class Begun extends SavedData {
        private static final Codec<Begun> CODEC = CompoundTag.CODEC.xmap(Begun::new, b -> {
            CompoundTag all = new CompoundTag();
            BEGUN.values().forEach(p -> {
                CompoundTag t = new CompoundTag();
                p.save(t);
                all.put(p.id(), t);
            });
            CompoundTag cells = new CompoundTag();
            CELLS.forEach((k, c) -> {
                if (!c.known) return;
                CompoundTag t = new CompoundTag();
                if (c.plan != null) c.plan.save(t);
                cells.put(Long.toString(k), t);
            });
            cells.putString("for", rules());
            all.put(SEARCHED, cells);
            return all;
        });
        static final SavedDataType<Begun> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "ironspires"), Begun::new, CODEC, DataFixTypes.LEVEL);

        Begun() {
        }

        private Begun(CompoundTag all) {
            for (String k : all.keySet()) if (!k.equals(SEARCHED)) all.getCompound(k).map(SPlan::load).ifPresent(p -> BEGUN.put(cellOf(p.cx, p.cz), p));
            found = all.getCompoundOrEmpty(SEARCHED);
        }
    }

    private SSites() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SSites::tick);
    }

    public static void bind(ServerLevel level) {
        CELLS.clear();
        ASKED.clear();
        BEGUN.clear();
        found = new CompoundTag();
        dirty = false;
        worldSeed = level.getSeed();
        floor = level.getMinY();
        ceiling = level.getMaxY();
        bound = level.getChunkSource().getGenerator().getBiomeSource() instanceof com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
        if (bound) level.getDataStorage().computeIfAbsent(Begun.TYPE);
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 ^ cz & 0xFFFFFFFFL;
    }

    private static long cellOf(int x, int z) {
        return key(Math.floorDiv(x, BLOCKS), Math.floorDiv(z, BLOCKS));
    }

    /** Remembers that the first tile of this one is made. */
    static void begin(SPlan p) {
        if (BEGUN.putIfAbsent(cellOf(p.cx, p.cz), p) == null) {
            dirty = true;
            LOG.info("Ironspire begun at {},{} (ground y {}, gate to the {})", p.cx, p.cz, p.G, SPlan.DIRS[p.gate]);
        }
    }

    /** The begun Ironspire whose middle is within {@code reach} blocks, or null. Cheap enough for every feature and every tick. */
    public static @Nullable SPlan near(double x, double z, double reach) {
        if (BEGUN.isEmpty()) return null;
        for (SPlan p : BEGUN.values()) {
            double dx = x - p.cx, dz = z - p.cz;
            if (dx * dx + dz * dz <= reach * reach) return p;
        }
        return null;
    }

    private static boolean inside(double x, double z, int more) {
        SPlan p = near(x, z, SPlan.REACH + more);
        return p != null && (!p.old() || near(x, z, p.reach() + more) != null);
    }

    /** Whether a chunk lies in or right beside a begun Ironspire, where cave finds would end up in its halls. */
    public static boolean around(int chunkX, int chunkZ) {
        return inside(chunkX * 16 + 8, chunkZ * 16 + 8, 24);
    }

    /** Whether trees and other tall growth stay away from a place. */
    public static boolean bare(net.minecraft.world.level.WorldGenLevel level, int x, int z) {
        // one that a player plants grows like anywhere else
        return !(level instanceof ServerLevel) && inside(x, z, 8);
    }

    static @Nullable SPlan reaching(long seed, int x0, int z0, int size, int minY, int maxY) {
        int mx = x0 + size / 2, mz = z0 + size / 2, a = Math.floorDiv(mx, BLOCKS), b = Math.floorDiv(mz, BLOCKS);
        SPlan begun = BEGUN.get(key(a, b));
        if (begun != null) return begun.reaches(x0, z0, size) ? begun : null;
        if (!TerrainDiffusionConfig.ironspireEnabled()) return null;
        Cell c = cell(a, b);
        if (c.known) return c.plan != null && c.plan.reaches(x0, z0, size) ? c.plan : null;
        boolean close = false;
        for (int[] s : spots(seed, a, b).spots) close |= Math.abs(mx - s[0]) <= SHIFT + SPlan.REACH + size / 2 && Math.abs(mz - s[1]) <= SHIFT + SPlan.REACH + size / 2;
        if (!close) return null;
        SPlan p = plan(seed, a, b, minY, maxY);
        return p != null && p.reaches(x0, z0, size) ? p : null;
    }

    /** Whether another structure would stand in an Ironspire (its ring and the slope outside, down to its caverns). */
    public static boolean blocks(BoundingBox box) {
        if (!bound || box.getXSpan() > 1300 || box.getZSpan() > 1300) return false;
        int size = Math.max(box.getXSpan(), box.getZSpan());
        SPlan p = reaching(worldSeed, box.minX(), box.minZ(), size, floor, ceiling);
        return p != null && box.maxY() >= p.G + p.bottom();
    }

    static boolean mayStartIn(long seed, int chunkX, int chunkZ) {
        int a = Math.floorDiv(chunkX, CELL), b = Math.floorDiv(chunkZ, CELL);
        SPlan begun = BEGUN.get(key(a, b));
        if (begun == null) {
            if (!bound || !TerrainDiffusionConfig.ironspireEnabled()) return false;
            boolean close = cell(a, b).known;
            if (!close) for (int[] s : spots(seed, a, b).spots) close |= Math.abs(chunkX * 16 - s[0]) <= SHIFT + 16 && Math.abs(chunkZ * 16 - s[1]) <= SHIFT + 16;
            if (!close) return false;
            begun = plan(seed, a, b, floor, ceiling);
        }
        return begun != null && begun.cx >> 4 == chunkX && begun.cz >> 4 == chunkZ;
    }

    /** The chunk of the tower in a square, or its corner when there is none (where the structure then does not start). */
    static ChunkPos startChunk(long seed, int a, int b) {
        ChunkPos none = new ChunkPos(a * CELL, b * CELL);
        if (!bound) return none;
        SPlan p = BEGUN.get(key(a, b));
        if (p == null) {
            if (!TerrainDiffusionConfig.ironspireEnabled()) return none;
            if (LocalTerrainProvider.inFarLookup() && !cell(a, b).known && System.nanoTime() - LocalTerrainProvider.farLookupOpenedNanos() > HarborPlanner.LOCATE_BUDGET_NANOS) return none;
            p = HarborPlanner.exact(() -> plan(seed, a, b, floor, ceiling));
        }
        return p == null ? none : new ChunkPos(p.cx >> 4, p.cz >> 4);
    }

    static @Nullable SPlan towerIn(long seed, int chunkX, int chunkZ, int minY, int maxY) {
        int a = Math.floorDiv(chunkX, CELL), b = Math.floorDiv(chunkZ, CELL);
        SPlan p = BEGUN.get(key(a, b));
        if (p == null) {
            Cell c = CELLS.get(key(a, b));
            if (c == null || !c.known) return null;
            p = c.plan;
        }
        return p != null && p.cx >> 4 == chunkX && p.cz >> 4 == chunkZ ? p : null;
    }

    // ---- the search ----

    private static Cell cell(int a, int b) {
        return CELLS.computeIfAbsent(key(a, b), k -> {
            Cell c = new Cell();
            String name = Long.toString(k);
            if (found.contains(name) && found.getStringOr("for", "").equals(rules())) {
                CompoundTag t = found.getCompoundOrEmpty(name);
                if (!t.isEmpty()) c.plan = SPlan.load(t);
                c.known = true;
            }
            return c;
        });
    }

    private static Cell spots(long seed, int a, int b) {
        Cell c = cell(a, b);
        if (c.spots == null) synchronized (c) {
            if (c.spots == null) {
                try {
                    c.spots = coarse(seed, a, b);
                } catch (Exception e) {
                    LOG.warn("No look at the coarse map for square {},{}: {}", a, b, e.toString());
                    c.spots = new int[0][];
                }
            }
        }
        return c;
    }

    private static @Nullable SPlan plan(long seed, int a, int b, int minY, int maxY) {
        Cell c = cell(a, b);
        if (c.known) return c.plan;
        c.urgent = true;
        spots(seed, a, b);
        synchronized (c.search) {
            if (!c.known) search(c, seed, minY, maxY, false);
            return c.plan;
        }
    }

    /** The same ahead of time, in the pauses between everything else that needs terrain. */
    private static void ahead(long seed, int a, int b) {
        Cell c = cell(a, b);
        if (c.known || !rest(c)) return;
        spots(seed, a, b);
        search(c, seed, floor, ceiling, true);
    }

    private static boolean rest(Cell c) {
        while (!c.urgent && !LocalTerrainProvider.quietFor(1500)) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                return false;
            }
        }
        return !c.urgent;
    }

    private static void search(Cell c, long seed, int minY, int maxY, boolean ahead) {
        long t0 = System.nanoTime();
        Ground ground = new Ground(ahead ? c : null);
        SPlan p = null;
        for (int[] s : c.spots) if ((p = look(ground, seed, s[0], s[1], minY, maxY)) != null) break;
        if (ground.stopped || c.known) return;
        if (p != null) LOG.info("Ironspire site at {},{} ground y {} ({} ms)", p.cx, p.cz, p.G, (System.nanoTime() - t0) / 1_000_000);
        c.plan = p != null && cut(p) ? null : p;
        c.known = true;
        dirty = true;
    }

    /** Heights of the land. The background search takes a rest before every tile and gives up when somebody else needs the answer. */
    private static final class Ground {
        final TerrainColumns.Cursor tiles = new TerrainColumns.Cursor();
        final Cell ahead;
        int lastX = Integer.MIN_VALUE, lastZ;
        boolean stopped;

        Ground(Cell ahead) {
            this.ahead = ahead;
        }

        int at(int x, int z) {
            if (stopped) return 0;
            if (ahead != null && (x >> 8 != lastX || z >> 8 != lastZ)) {
                lastX = x >> 8;
                lastZ = z >> 8;
                if (stopped = !rest(ahead)) return 0;
            }
            return tiles.surfaceY(x, z);
        }
    }

    private static boolean cut(SPlan p) {
        WorldHistory h = WorldHistory.current();
        int r = SPlan.REACH;
        return h != null && h.hasOldLand() && h.cutByOldLand(new BoundingBox(p.cx - r, 0, p.cz - r, p.cx + r, 0, p.cz + r));
    }

    /** The best spots of a square by the coarse map: dry, level as far as that map shows, with something high nearby. */
    private static int[][] coarse(long seed, int a, int b) throws Exception {
        int cell = 256 * Math.max(1, WorldScaleManager.getHorizontalScale()), x0 = a * BLOCKS, z0 = b * BLOCKS;
        int ci0 = Math.floorDiv(z0 - 1400, cell) - 1, cj0 = Math.floorDiv(x0 - 1400, cell) - 1, ci1 = Math.floorDiv(z0 + BLOCKS + 1400, cell) + 3, cj1 = Math.floorDiv(x0 + BLOCKS + 1400, cell) + 3;
        int H = ci1 - ci0, W = cj1 - cj0, plane = H * W;
        FloatTensor t = LocalTerrainProvider.getPipelineCoarse(ci0, cj0, ci1, cj1);
        double[] y = new double[plane];
        for (int i = 0; i < plane; i++) {
            float w = t.data[6 * plane + i], e = w > 1e-6f ? t.data[i] / w : 0f;
            y[i] = HeightConverter.convertToMinecraftHeight((short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.signum(e) * e * e)));
        }
        java.util.function.ToDoubleBiFunction<Integer, Integer> at = (x, z) -> {
            double fi = (z + 0.5) / cell - 0.5 - ci0, fj = (x + 0.5) / cell - 0.5 - cj0;
            int i = Math.max(0, Math.min(H - 2, (int) Math.floor(fi))), j = Math.max(0, Math.min(W - 2, (int) Math.floor(fj)));
            double di = Math.max(0, Math.min(1, fi - i)), dj = Math.max(0, Math.min(1, fj - j));
            return (y[i * W + j] * (1 - dj) + y[i * W + j + 1] * dj) * (1 - di) + (y[(i + 1) * W + j] * (1 - dj) + y[(i + 1) * W + j + 1] * dj) * di;
        };
        long min = TerrainDiffusionConfig.ironspireMinDistance();
        List<double[]> found = new ArrayList<>();
        SPlan dice = new SPlan(0, 0, 0, 0, 0, 0, seed);
        for (int x = x0 + EDGE; x <= x0 + BLOCKS - EDGE; x += STEP) for (int z = z0 + EDGE; z <= z0 + BLOCKS - EDGE; z += STEP) {
            if ((double) x * x + (double) z * z < (double) min * min) continue;
            double h = at.applyAsDouble(x, z);
            if (h < 66) continue;
            double low = h, high = h, peak = h;
            for (int d = 0; d < 8; d++) {
                double c = Math.cos(d * Math.PI / 4), s = Math.sin(d * Math.PI / 4);
                double n = at.applyAsDouble(x + (int) (480 * c), z + (int) (480 * s));
                low = Math.min(low, n);
                high = Math.max(high, n);
                peak = Math.max(peak, Math.max(at.applyAsDouble(x + (int) (850 * c), z + (int) (850 * s)), at.applyAsDouble(x + (int) (1250 * c), z + (int) (1250 * s))));
            }
            if (low < 62 || peak - h < 40) continue;
            found.add(new double[]{x, z, Math.min(200, peak - h) - 2.5 * (high - low) + 20 * dice.h(x, 1, z, 11)});
        }
        found.sort((p, q) -> Double.compare(q[2], p[2]));
        List<int[]> spots = new ArrayList<>();
        for (double[] f : found) {
            if (spots.size() >= SPOTS) break;
            boolean apart = true;
            for (int[] s : spots) apart &= Math.hypot(s[0] - f[0], s[1] - f[1]) >= 700;
            if (apart) spots.add(new int[]{(int) f[0], (int) f[1]});
        }
        return spots.toArray(new int[0][]);
    }

    /** The most level place around a spot in the real terrain, or null. */
    private static @Nullable SPlan look(Ground ground, long seed, int sx, int sz, int minY, int maxY) {
        int step = 32, half = (SHIFT + WIDE) / step, n = 2 * half + 1;
        int[] h = new int[n * n];
        Arrays.fill(h, Integer.MIN_VALUE);
        // what every place around this spot has in common comes first: most of them fail there already
        int core = (int) (WIDE - Math.ceil(SHIFT * Math.sqrt(2))) / step, least = Integer.MAX_VALUE, most = Integer.MIN_VALUE;
        for (int i = half - core; i <= half + core; i++) for (int j = half - core; j <= half + core; j++) {
            if ((i - half) * (i - half) + (j - half) * (j - half) > core * core) continue;
            int y = h[i * n + j] = ground.at(sx + (j - half) * step, sz + (i - half) * step);
            least = Math.min(least, y);
            most = Math.max(most, y);
            if (least < 64 || most - least > UNEVEN) return null;
        }
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (h[i * n + j] == Integer.MIN_VALUE) h[i * n + j] = ground.at(sx + (j - half) * step, sz + (i - half) * step);
        int R = WIDE / step;
        int[] best = null;
        for (int i = half - SHIFT / step; i <= half + SHIFT / step; i++) for (int j = half - SHIFT / step; j <= half + SHIFT / step; j++) {
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int a = -R; a <= R && high - low <= UNEVEN; a++) for (int b = -R; b <= R; b++) {
                if (a * a + b * b > R * R) continue;
                int y = h[(i + a) * n + j + b];
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
            if (low == Integer.MAX_VALUE || low < 64 || high - low > UNEVEN) continue;
            if (best == null || high - low < best[2]) best = new int[]{i, j, high - low};
        }
        if (best == null) return null;
        int cx = sx + (best[1] - half) * step, cz = sz + (best[0] - half) * step;
        List<Integer> all = new ArrayList<>();
        for (int a = -R; a <= R; a++) for (int b = -R; b <= R; b++) if (a * a + b * b <= R * R) all.add(h[(best[0] + a) * n + best[1] + b]);
        all.sort(null);
        int G = all.get(all.size() / 2) - 1;
        int turns = SPlan.turns(maxY - G);
        if (turns == 0 || G + SPlan.BOTTOM - 4 < minY) return null;
        int peak = G;
        for (int d = 0; d < 16 && peak - G < MOUNTAIN; d++) for (int r = 700; r <= 1300 && peak - G < MOUNTAIN; r += 100)
            peak = Math.max(peak, ground.at(cx + (int) (r * Math.cos(d * Math.PI / 8)), cz + (int) (r * Math.sin(d * Math.PI / 8))));
        if (peak - G < MOUNTAIN) return null;
        // the gate opens to the side where the land goes on most level
        int gate = 0, off = Integer.MAX_VALUE;
        for (int d = 0; d < 4; d++) {
            int worst = 0;
            for (int r = 520; r <= 640; r += 24) worst = Math.max(worst, Math.abs(ground.at(cx + SPlan.DX[d] * r, cz + SPlan.DZ[d] * r) - G));
            if (worst < off) {
                off = worst;
                gate = d;
            }
        }
        int under = KSites.roofUnder(seed, cx - SPlan.REACH, cz - SPlan.REACH, 2 * SPlan.REACH, minY);
        if (under != Integer.MIN_VALUE && under > G + SPlan.BOTTOM - 8) return null;
        return new SPlan(cx, cz, G, gate, minY, turns, seed ^ cx * 31L + cz);
    }

    /** Work for the background. */
    static void later(Runnable work) {
        DRAWER.execute(work);
    }

    private static void tick(MinecraftServer server) {
        if (!bound) return;
        if (dirty) {
            dirty = false;
            server.overworld().getDataStorage().computeIfAbsent(Begun.TYPE).setDirty();
        }
        if (server.getTickCount() % 40 != 11 || !TerrainDiffusionConfig.ironspireEnabled()) return;
        ServerLevel level = server.overworld();
        int reach = server.getPlayerList().getViewDistance() * 16 + 900;
        for (ServerPlayer pl : level.players()) {
            int x = pl.blockPosition().getX(), z = pl.blockPosition().getZ();
            for (int a = Math.floorDiv(x - reach, BLOCKS); a <= Math.floorDiv(x + reach, BLOCKS); a++) for (int b = Math.floorDiv(z - reach, BLOCKS); b <= Math.floorDiv(z + reach, BLOCKS); b++) {
                int ca = a, cb = b;
                if (BEGUN.containsKey(key(a, b)) || !ASKED.add(key(a, b))) continue;
                long seed = level.getSeed();
                WORKER.execute(() -> LocalTerrainProvider.lowPriority(() -> {
                    ahead(seed, ca, cb);
                    return null;
                }));
            }
        }
    }
}
