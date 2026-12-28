package com.github.xandergos.terraindiffusionmc.pass;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner;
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

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Background saddle index for mountain pass gatehouses, built like {@code HarborSites} and the trail planner:
 * a low-priority daemon thread ("TTD-Pass-Index") runs the saddle search for every site on the structure set's grid
 * within {@value #LOOKAHEAD_CHUNKS} chunks past each player's view distance, and for the neighbours of every site
 * generation reaches. Its terrain reads queue behind every real chunk's, so it never stalls chunk generation or the
 * first world load. If generation reaches a site first it computes the same answer itself (the result only depends
 * on the seed and the terrain).
 */
public final class PassSites {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Passes");
    public static final Identifier SET_ID = Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "pass_gatehouse");
    static final int LOOKAHEAD_CHUNKS = 20;

    public record Entry(PassPlanner.@Nullable Site site) {
    }

    private static final Entry NONE = new Entry(null);
    private static final Map<Long, CompletableFuture<Entry>> INDEX = new ConcurrentHashMap<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "TTD-Pass-Index");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY + 1);
        return t;
    });

    private static volatile RandomSpreadStructurePlacement placement;
    private static volatile long seed;
    private static int tick;

    private PassSites() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(PassSites::onTick);
    }

    public static void bind(ServerLevel level) {
        seed = level.getSeed();
        INDEX.clear();
        StructureSet set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(SET_ID);
        placement = set != null && set.placement() instanceof RandomSpreadStructurePlacement p ? p : null;
        if (placement != null) LOG.info("Pass gatehouse sites: every {} chunks, indexed in the background", placement.spacing());
    }

    static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    /** The start chunk of a cell of the structure set's grid. */
    static @Nullable ChunkPos startIn(int cellX, int cellZ) {
        RandomSpreadStructurePlacement p = placement;
        return p == null ? null : p.getPotentialStructureChunk(seed, cellX * p.spacing(), cellZ * p.spacing());
    }

    static boolean eligible(int chunkX, int chunkZ) {
        if (!TerrainDiffusionConfig.passesEnabled()) return false;
        long bx = chunkX * 16L + 8, bz = chunkZ * 16L + 8;
        long min = TerrainDiffusionConfig.passMinDistance();
        return bx * bx + bz * bz >= min * min;
    }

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
                f.complete(LocalTerrainProvider.lowPriority(
                        () -> new Entry(PassPlanner.spaced(s, chunkX, chunkZ))));
            } catch (Throwable t) {
                LOG.warn("Pass index failed at chunk {},{}: {}", chunkX, chunkZ, t.toString());
                f.complete(NONE);
            }
        });
    }

    /** The entry for a site chunk, for the structure-starts step: the index's answer when ready, otherwise computed right here. */
    public static Entry get(long worldSeed, int chunkX, int chunkZ) {
        if (!eligible(chunkX, chunkZ)) return NONE;
        prefetchNeighbours(chunkX, chunkZ);
        long k = key(chunkX, chunkZ);
        CompletableFuture<Entry> f = INDEX.get(k);
        if (f != null && f.isDone()) return f.join();
        Entry e;
        try {
            e = new Entry(PassPlanner.site(worldSeed, chunkX, chunkZ));
        } catch (Throwable t) {
            LOG.warn("Pass site failed at chunk {},{}: {}", chunkX, chunkZ, t.toString());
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
        if (p == null || !TerrainDiffusionConfig.passesEnabled()) return;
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
}
