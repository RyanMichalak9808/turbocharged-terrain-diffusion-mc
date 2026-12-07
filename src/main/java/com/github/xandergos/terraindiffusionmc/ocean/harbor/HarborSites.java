package com.github.xandergos.terraindiffusionmc.ocean.harbor;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.ocean.OceanBathymetry;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Background cove index for harbors (3.12.0), like the off-thread trail planner (3.8.6).
 *
 * <p>Harbor sites are the random-spread grid of the {@code terrain-diffusion-mc:harbor} structure
 * set. A low-priority worker runs the cove test and lays out the harbor for every site within
 * {@value #LOOKAHEAD_CHUNKS} chunks beyond each player's view, and for the neighbours of every site
 * generation reaches, so by the time a site chunk reaches the structure-starts step its answer is
 * normally ready and costs a map lookup. Its terrain reads queue behind every real chunk's
 * ({@link LocalTerrainProvider#lowPriority}). If generation gets there first (a fast flight, a
 * pre-generator with no player), the chunk computes the same answer itself rather than wait in
 * the worker's queue; the result is identical either way, since it depends only on the seed and
 * the terrain.</p>
 */
public final class HarborSites {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Harbors");
    public static final Identifier SET_ID = Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "harbor");
    static final int LOOKAHEAD_CHUNKS = 20;

    /** A finished index entry: the site (or none) and its layout. */
    public record Entry(HarborPlanner.@Nullable Site site, List<HarborElement> plan) {
    }

    private static final Entry NONE = new Entry(null, List.of());
    private static final Map<Long, CompletableFuture<Entry>> INDEX = new ConcurrentHashMap<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "TTD-Harbor-Index");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY + 1);
        return t;
    });

    private static volatile RandomSpreadStructurePlacement placement;
    private static volatile long seed;
    private static int tick;

    private HarborSites() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(HarborSites::onTick);
    }

    public static void bind(ServerLevel level) {
        seed = level.getSeed();
        INDEX.clear();
        StructureSet set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(SET_ID);
        placement = set != null && set.placement() instanceof RandomSpreadStructurePlacement p ? p : null;
        if (placement != null) LOG.info("Harbor sites: every {} chunks, indexed in the background", placement.spacing());
    }

    static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    private static boolean eligible(int chunkX, int chunkZ) {
        if (!TerrainDiffusionConfig.harborsEnabled() || !OceanBathymetry.active()) return false;
        long bx = chunkX * 16L + 8, bz = chunkZ * 16L + 8;
        long min = TerrainDiffusionConfig.harborMinDistance();
        return bx * bx + bz * bz >= min * min;
    }

    private static Entry compute(long worldSeed, int chunkX, int chunkZ) {
        HarborPlanner.Site s = HarborPlanner.site(worldSeed, chunkX, chunkZ);
        if (s == null) return NONE;
        List<HarborElement> plan = HarborPlanner.layout(s, HarborPlanner.terrain(), worldSeed);
        LOG.debug("Harbor site {} at {},{} ({} parts)", s.kind().id, s.cx(), s.cz(), plan.size());
        return new Entry(s, plan);
    }

    /** Queues the site at a site chunk on the worker (low priority), unless known or queued. */
    public static void prefetch(int chunkX, int chunkZ) {
        if (!eligible(chunkX, chunkZ)) return;
        long k = key(chunkX, chunkZ);
        if (INDEX.containsKey(k)) return;
        CompletableFuture<Entry> f = new CompletableFuture<>();
        if (INDEX.putIfAbsent(k, f) != null) return;
        long s = seed;
        WORKER.execute(() -> {
            if (f.isDone()) return;
            try {
                f.complete(LocalTerrainProvider.lowPriority(() -> compute(s, chunkX, chunkZ)));
            } catch (Throwable t) {
                LOG.warn("Harbor index failed at chunk {},{}: {}", chunkX, chunkZ, t.toString());
                f.complete(NONE);
            }
        });
    }

    /**
     * The entry for a site chunk, for the structure-starts step: the index's answer when ready,
     * otherwise computed right here (never queued behind the worker).
     */
    public static Entry get(long worldSeed, int chunkX, int chunkZ) {
        if (!eligible(chunkX, chunkZ)) return NONE;
        prefetchNeighbours(chunkX, chunkZ);
        long k = key(chunkX, chunkZ);
        CompletableFuture<Entry> f = INDEX.get(k);
        if (f != null && f.isDone()) return f.join();
        Entry e;
        try {
            e = compute(worldSeed, chunkX, chunkZ);
        } catch (Throwable t) {
            LOG.warn("Harbor site failed at chunk {},{}: {}", chunkX, chunkZ, t.toString());
            e = NONE;
        }
        if (f == null) {
            f = new CompletableFuture<>();
            CompletableFuture<Entry> prev = INDEX.putIfAbsent(k, f);
            if (prev != null) f = prev;
        }
        f.complete(e);
        if (INDEX.size() > 8192) INDEX.clear();
        return e;
    }

    /** A finished entry or null (for /locate, which must not wait). */
    public static @Nullable Entry ready(int chunkX, int chunkZ) {
        CompletableFuture<Entry> f = INDEX.get(key(chunkX, chunkZ));
        return f != null && f.isDone() ? f.join() : null;
    }

    private static void prefetchNeighbours(int chunkX, int chunkZ) {
        RandomSpreadStructurePlacement p = placement;
        if (p == null) return;
        int sp = p.spacing();
        int rx = Math.floorDiv(chunkX, sp), rz = Math.floorDiv(chunkZ, sp);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) continue;
                ChunkPos c = p.getPotentialStructureChunk(seed, (rx + a) * sp, (rz + b) * sp);
                prefetch(c.x(), c.z());
            }
        }
    }

    private static void onTick(MinecraftServer server) {
        if (++tick % 40 != 0) return;
        RandomSpreadStructurePlacement p = placement;
        if (p == null || !TerrainDiffusionConfig.harborsEnabled()) return;
        int sp = p.spacing();
        int reach = server.getPlayerList().getViewDistance() + LOOKAHEAD_CHUNKS;
        for (ServerPlayer pl : server.getPlayerList().getPlayers()) {
            int cx = pl.blockPosition().getX() >> 4, cz = pl.blockPosition().getZ() >> 4;
            for (int rx = Math.floorDiv(cx - reach, sp); rx <= Math.floorDiv(cx + reach, sp); rx++) {
                for (int rz = Math.floorDiv(cz - reach, sp); rz <= Math.floorDiv(cz + reach, sp); rz++) {
                    ChunkPos c = p.getPotentialStructureChunk(seed, rx * sp, rz * sp);
                    if (Math.abs(c.x() - cx) <= reach && Math.abs(c.z() - cz) <= reach) prefetch(c.x(), c.z());
                }
            }
        }
    }

    /** Site chunks (on the placement grid) within a block radius, nearest first, for the debug command. */
    public static List<ChunkPos> sitesNear(int x, int z, int radius) {
        List<ChunkPos> out = new java.util.ArrayList<>();
        RandomSpreadStructurePlacement p = placement;
        if (p == null) return out;
        int sp = p.spacing();
        int rc = (radius >> 4) + 1;
        int cx = x >> 4, cz = z >> 4;
        for (int rx = Math.floorDiv(cx - rc, sp); rx <= Math.floorDiv(cx + rc, sp); rx++) {
            for (int rz = Math.floorDiv(cz - rc, sp); rz <= Math.floorDiv(cz + rc, sp); rz++) {
                ChunkPos c = p.getPotentialStructureChunk(seed, rx * sp, rz * sp);
                if (Math.hypot(c.getMiddleBlockX() - x, c.getMiddleBlockZ() - z) <= radius) out.add(c);
            }
        }
        out.sort(java.util.Comparator.comparingDouble(c -> Math.hypot(c.getMiddleBlockX() - x, c.getMiddleBlockZ() - z)));
        return out;
    }

    static void shutdownForTests() {
        WORKER.shutdownNow();
        try {
            WORKER.awaitTermination(1, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
        }
    }

    static Optional<Entry> peek(int cx, int cz) {
        return Optional.ofNullable(ready(cx, cz));
    }
}
