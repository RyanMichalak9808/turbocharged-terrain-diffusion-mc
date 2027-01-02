package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsFields;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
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
 * Background cavern index for Underkingdoms, built like {@code PassSites} and {@code HarborSites}: a low-priority daemon
 * thread ("TTD-Kingdom-Index") measures the cavern for every site on the structure set's grid within
 * {@value #LOOKAHEAD_CHUNKS} chunks (and the size of the grounds) past each player's view distance. Its terrain reads queue behind every real chunk's, so it never stalls chunk generation or the first world load.
 * If generation reaches a site first it computes the same answer itself (the result depends only on the seed and the terrain).
 */
public final class KSites {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Underkingdom");
    public static final Identifier SET_ID = Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom");
    static final int LOOKAHEAD_CHUNKS = 24;
    /** With the grounds a kingdom reaches this many chunks from its centre. */
    private static final int GROUNDS_CHUNKS = 40;

    public record Entry(@Nullable KModel model) {
    }

    private static final Entry NONE = new Entry(null);
    private static final Map<Long, CompletableFuture<Entry>> INDEX = new ConcurrentHashMap<>();
    private static final Map<Long, int[]> LOCATE = new ConcurrentHashMap<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "TTD-Kingdom-Index");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY + 1);
        return t;
    });

    private static volatile RandomSpreadStructurePlacement placement;
    private static volatile long seed;
    private static int tick;

    private KSites() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(KSites::onTick);
    }

    public static void bind(ServerLevel level) {
        seed = level.getSeed();
        INDEX.clear();
        LOCATE.clear();
        OldKingdoms.clear();
        StructureSet set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(SET_ID);
        placement = set != null && set.placement() instanceof RandomSpreadStructurePlacement p ? p : null;
        if (placement != null) LOG.info("Underkingdom sites: every {} chunks, measured in the background", placement.spacing());
    }

    static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    private static boolean eligible(int chunkX, int chunkZ) {
        if (!TerrainDiffusionConfig.kingdomsEnabled()) return false;
        long bx = chunkX * 16L + 8, bz = chunkZ * 16L + 8;
        long min = TerrainDiffusionConfig.kingdomMinDistance();
        return bx * bx + bz * bz >= min * min;
    }

    /** Measures the cavern for the start chunk; run on any thread (terrain reads are low priority when asked). */
    static @Nullable KModel measure(int chunkX, int chunkZ) {
        UnderlandsLayout ul = UnderlandsLayout.current();
        TerrainColumns.Cursor cur = new TerrainColumns.Cursor();
        if (lower()) return KSampler.hall(UnderlandsFields::cavernBatch, cur::surfaceY, chunkX * 16 + 8, chunkZ * 16 + 8, ul.scale(), ul.minY());
        return KSampler.find(UnderlandsFields::caveBatch, cur::surfaceY, chunkX * 16 + 8, chunkZ * 16 + 8, ul.floorY(), ul.topY());
    }

    /** Whether the caves of this world have two levels; kingdoms then stand on the lower one, in halls they dug themselves. */
    private static boolean lower() {
        var strata = com.github.xandergos.terraindiffusionmc.underlands.MiningStrata.current();
        return strata != null && strata.hasMidShelf();
    }

    public static void prefetch(int chunkX, int chunkZ) {
        if (!eligible(chunkX, chunkZ)) return;
        long k = key(chunkX, chunkZ);
        if (INDEX.containsKey(k)) return;
        CompletableFuture<Entry> f = new CompletableFuture<>();
        if (INDEX.putIfAbsent(k, f) != null) return;
        WORKER.execute(() -> {
            if (f.isDone()) return;
            try {
                long t0 = System.nanoTime();
                KModel m = LocalTerrainProvider.lowPriority(() -> measure(chunkX, chunkZ));
                if (m != null) LOG.info("Underkingdom site at chunk {},{}: centre {},{} floor y {} radius {} (measured in {} ms)",
                        chunkX, chunkZ, m.cx, m.cz, m.f, m.r0, (System.nanoTime() - t0) / 1_000_000);
                f.complete(m == null ? NONE : new Entry(m));
            } catch (Throwable t) {
                LOG.warn("Underkingdom index failed at chunk {},{}: {}", chunkX, chunkZ, t.toString());
                f.complete(NONE);
            }
        });
    }

    /** The entry for a site chunk, for the structure-starts step: the index's answer when ready, otherwise computed right here. */
    public static Entry get(long worldSeed, int chunkX, int chunkZ) {
        if (!eligible(chunkX, chunkZ)) return NONE;
        return measured(chunkX, chunkZ);
    }

    static long citySeed(long worldSeed, KModel m) {
        return worldSeed ^ (m.cx * 31L + m.cz);
    }

    /** Whether a kingdom's grounds come within {@code reach} blocks of a place. Searches over land nobody has generated are not held up by it. */
    public static boolean kingdomNear(long worldSeed, int x, int z, int reach, int minY) {
        if (!TerrainDiffusionConfig.kingdomGrounds() || LocalTerrainProvider.inFarLookup()) return false;
        return kingdomAt(worldSeed, x - reach, z - reach, 2 * reach, minY) != null;
    }

    /**
     * The highest block of a kingdom's cavern under a square area, {@link Integer#MIN_VALUE} where there is none, or
     * {@link Integer#MAX_VALUE} where a way from the kingdom up to the surface runs through the area.
     */
    public static int roofUnder(long worldSeed, int x0, int z0, int size, int minY) {
        if (LocalTerrainProvider.inFarLookup()) return Integer.MIN_VALUE;
        var plan = kingdomAt(worldSeed, x0, z0, size, minY);
        return plan == null ? Integer.MIN_VALUE : plan.roofUnder(x0, z0, size);
    }

    /** The plan of the kingdom whose grounds reach into a square area, or null. Measures a site only when it is near enough to matter. */
    static com.github.xandergos.terraindiffusionmc.continuity.@Nullable BegunKingdom kingdomAt(long worldSeed, int x0, int z0, int size, int minY) {
        // one that was begun before the last update is finished from the plan it was begun with
        var begun = OldKingdoms.reaching(x0, z0, size, minY);
        return begun != null ? begun : groundsAt(worldSeed, x0, z0, size, minY);
    }

    private static @Nullable GPlan groundsAt(long worldSeed, int x0, int z0, int size, int minY) {
        RandomSpreadStructurePlacement p = placement;
        if (p == null) return null;
        int mx = x0 + size / 2, mz = z0 + size / 2, sp = p.spacing(), reach = GPlan.REACH + size / 2 + KSampler.MAX_SHIFT + 16;
        GPlan best = null;
        double near = 1e18;
        for (int rx = Math.floorDiv(mx - reach >> 4, sp); rx <= Math.floorDiv(mx + reach >> 4, sp); rx++) {
            for (int rz = Math.floorDiv(mz - reach >> 4, sp); rz <= Math.floorDiv(mz + reach >> 4, sp); rz++) {
                ChunkPos c = p.getPotentialStructureChunk(worldSeed, rx * sp, rz * sp);
                double dx = c.getMinBlockX() + 8 - mx, dz = c.getMinBlockZ() + 8 - mz, d = dx * dx + dz * dz;
                if (Math.abs(dx) > reach || Math.abs(dz) > reach || d >= near) continue;
                if (Math.hypot(dx, dz) > reach + size * 0.21) continue;
                if (!eligible(c.x(), c.z())) continue;
                KModel m = measured(c.x(), c.z()).model();
                if (m == null) continue;
                long citySeed = citySeed(worldSeed, m);
                GPlan plan = m.grounds;
                if (plan == null || plan.minY != minY || plan.seed != citySeed) {
                    plan = GGround.shared(GPlan.of(KGen.of(m, citySeed), m.gate, minY, TerrainColumns::surfaceY));
                    m.grounds = plan;
                }
                if (!plan.reaches(x0, z0, size) || OldKingdoms.cut(plan)) continue;
                best = plan;
                near = d;
            }
        }
        return best;
    }

    private static Entry measured(int chunkX, int chunkZ) {
        long k = key(chunkX, chunkZ);
        CompletableFuture<Entry> f = INDEX.get(k);
        if (f != null && f.isDone()) return f.join();
        Entry e;
        try {
            KModel m = measure(chunkX, chunkZ);
            e = m == null ? NONE : new Entry(m);
        } catch (Throwable t) {
            LOG.warn("Underkingdom site failed at chunk {},{}: {}", chunkX, chunkZ, t.toString());
            e = NONE;
        }
        if (f == null) {
            f = new CompletableFuture<>();
            CompletableFuture<Entry> prev = INDEX.putIfAbsent(k, f);
            if (prev != null) f = prev;
        }
        f.complete(e);
        if (INDEX.size() > 512) INDEX.clear();
        return e;
    }

    /**
     * For {@code /locate}: the model of a finished entry, or a cheap stand-in built from the coarse chamber search (same
     * answer as generation would give, without the fine measurement), tried only inside the locate time budget.
     */
    static @Nullable KModel locateModel(long worldSeed, int chunkX, int chunkZ) {
        if (!eligible(chunkX, chunkZ)) return null;
        CompletableFuture<Entry> f = INDEX.get(key(chunkX, chunkZ));
        if (f != null && f.isDone()) return f.join().model();
        long k = key(chunkX, chunkZ);
        int[] c = LOCATE.get(k);
        if (c == null) {
            if (System.nanoTime() - LocalTerrainProvider.farLookupOpenedNanos() > HarborPlanner.LOCATE_BUDGET_NANOS) return null;
            UnderlandsLayout ul = UnderlandsLayout.current();
            c = HarborPlanner.exact(() -> {
                if (lower()) {
                    int[] h = KSampler.site(UnderlandsFields::cavernBatch, chunkX * 16 + 8, chunkZ * 16 + 8, ul.scale(), ul.minY());
                    return h == null || !KSampler.covered(new TerrainColumns.Cursor()::surfaceY, h) ? new int[0] : h;
                }
                if (!hopeful(chunkX, chunkZ, ul)) return new int[0];
                TerrainColumns.Cursor cur = new TerrainColumns.Cursor();
                int[] r = KSampler.locate(UnderlandsFields::caveBatch, cur::surfaceY, chunkX * 16 + 8, chunkZ * 16 + 8, ul.floorY(), ul.topY());
                return r == null ? new int[0] : r;
            });
            if (LOCATE.size() > 2048) LOCATE.clear();
            LOCATE.put(k, c);
        }
        if (c.length == 0) return null;
        KModel m = KModel.blank(c[0], c[1], c[2], 56);
        m.r0 = c[3];
        return m;
    }

    /**
     * Whether there is a chamber under flat land of any likely height. The height of the land matters little to a cavern this
     * deep but is by far the slowest thing to ask for, so /locate passes over the sites that cannot work without asking.
     */
    private static boolean hopeful(int chunkX, int chunkZ, UnderlandsLayout ul) {
        for (int land : new int[]{90, 30, 160, 300}) {
            if (KSampler.locate(UnderlandsFields::cavernBatch, (x, z) -> land, chunkX * 16 + 8, chunkZ * 16 + 8, ul.floorY(), ul.topY()) != null) return true;
        }
        return false;
    }

    private static void onTick(MinecraftServer server) {
        if (++tick % 40 != 0) return;
        RandomSpreadStructurePlacement p = placement;
        if (p == null || !TerrainDiffusionConfig.kingdomsEnabled()) return;
        int sp = p.spacing();
        int reach = server.getPlayerList().getViewDistance() + LOOKAHEAD_CHUNKS + (TerrainDiffusionConfig.kingdomGrounds() ? GROUNDS_CHUNKS : 0);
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
