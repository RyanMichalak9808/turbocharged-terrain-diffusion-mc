package com.github.xandergos.terraindiffusionmc.underlands;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.mixin.LevelChunkSectionAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.BlockColumn;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.LongStream;

/**
 * Turbine v3, second half: the fused surface pass. For a chunk {@link TurbineV3} filled, vanilla's
 * {@code SurfaceSystem.buildSurface} would read every block of the column back out of the chunk
 * and write deepslate, ores, dirt, grass and so on one {@code setBlockState} at a time; profiling
 * showed that reading and writing is most of the "materials" time, not the rules.
 *
 * <p>This copies the chunk's sections into one block array, runs the same loop over it, calls the same
 * compiled surface rule with the same context values in the same order, and then packs each changed
 * section once into its final palette. Heightmaps are recomputed with vanilla's
 * {@code Heightmap.primeHeightmaps}. The result is the same chunk vanilla would make, which
 * {@code twinscroll.turbine.v3_verify=true} checks block by block against the vanilla pass.</p>
 */
public final class TurbineV3Materials {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Turbine");
    private static final Strategy<BlockState> STRATEGY = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** The two private vanilla extensions (eroded badlands pillars, frozen ocean icebergs), exposed by the mixin. */
    public interface Extensions {
        void ttd$erodedBadlands(BlockColumn column, int blockX, int blockZ, int height, LevelHeightAccessor protoChunk);

        void ttd$frozenOcean(int minSurfaceLevel, Biome surfaceBiome, BlockColumn column, BlockPos.MutableBlockPos blockPos,
                             int blockX, int blockZ, int height);
    }

    private static final ThreadLocal<ChunkAccess> PENDING = new ThreadLocal<>();
    private static final ThreadLocal<Work> WORK = ThreadLocal.withInitial(Work::new);
    /** Verify mode: the fused result waiting for vanilla's pass to finish on the same chunk. */
    private static final ThreadLocal<Work> VERIFY = new ThreadLocal<>();

    private static final AtomicLong chunks = new AtomicLong(), sectionsRepacked = new AtomicLong(),
            sectionsUnchanged = new AtomicLong(), writesOutside = new AtomicLong(),
            verified = new AtomicLong(), mismatched = new AtomicLong();

    private TurbineV3Materials() {
    }

    public static boolean enabled() {
        return TurbineV3.enabled();
    }

    /** Called by {@link TurbineV3#fill}. Unused on 26.2, where the surface pass is a later step and reads the chunk itself. */
    static void offer(ChunkAccess chunk, TurbineV3Kernel.Column column, int minY) {
    }

    /** Called right before the surface pass of a chunk without terrain adaptation: {@link #build} handles it. */
    public static void offer(ChunkAccess chunk) {
        PENDING.set(enabled() ? chunk : null);
    }

    /** Counters for the worldgen summary: fused chunks, repacked and unchanged sections, writes above the array, verified chunks, mismatching chunks. */
    public static long[] counters() {
        return new long[]{chunks.get(), sectionsRepacked.get(), sectionsUnchanged.get(), writesOutside.get(), verified.get(), mismatched.get()};
    }

    /** Per-thread state of one fused pass. */
    /** Most blocks an eroded-badlands pillar may rise above the terrain surface. */
    private static final int BADLANDS_PILLAR_CAP = 12;

    private static final class Work implements BlockColumn, com.github.xandergos.terraindiffusionmc.biomev2.LithologySurfacePass.Cells {
        BlockState[] states = new BlockState[0];
        boolean[] dirty = new boolean[0];
        final int[] surfaceTop = new int[256];
        int base, limit, sections, column, minBuildY, maxBuildY;
        boolean verify;
        ChunkAccess chunk;
        final BlockPos.MutableBlockPos columnPos = new BlockPos.MutableBlockPos();
        /** Verify mode: writes outside the array, as y, x/z column, state. */
        final List<Object[]> outside = new ArrayList<>();
        long outsideWrites;

        void load(ChunkAccess chunk, boolean verify) {
            this.chunk = chunk;
            this.verify = verify;
            this.sections = Math.max(1, chunk.getHighestFilledSectionIndex() + 1);
            this.base = chunk.getMinY();
            this.limit = base + sections * 16;
            this.minBuildY = chunk.getHeightAccessorForGeneration().getMinY();
            this.maxBuildY = chunk.getHeightAccessorForGeneration().getMaxY();
            int n = sections << 12;
            if (states.length < n) states = new BlockState[n];
            if (dirty.length < sections) dirty = new boolean[sections];
            Arrays.fill(dirty, 0, sections, false);
            for (int s = 0; s < sections; s++) {
                LevelChunkSection section = chunk.getSection(s);
                int at = s << 12;
                if (section.hasOnlyAir()) {
                    Arrays.fill(states, at, at + 4096, AIR);
                    continue;
                }
                PalettedContainer<BlockState> c = section.getStates();
                for (int i = 0; i < 4096; i++) states[at + i] = c.get(i & 15, i >> 8, (i >> 4) & 15);
            }
            outside.clear();
            outsideWrites = 0;
        }

        int index(int y) {
            int r = y - base;
            return ((r >> 4) << 12) | ((r & 15) << 8) | column;
        }

        @Override
        public BlockState getBlock(int blockY) {
            if (blockY >= base && blockY < limit) return states[index(blockY)];
            return chunk.getBlockState(columnPos.setY(blockY));
        }

        @Override
        public void setBlock(int blockY, BlockState state) {
            if (blockY < minBuildY || blockY > maxBuildY) return;
            if (blockY >= base && blockY < limit) {
                states[index(blockY)] = state;
                dirty[(blockY - base) >> 4] = true;
                if (!verify && !state.getFluidState().isEmpty()) chunk.markPosForPostProcessing(columnPos.setY(blockY));
            } else {
                outsideWrites++;
                if (verify) {
                    outside.add(new Object[]{blockY, column, state});
                } else {
                    chunk.setBlockState(columnPos.setY(blockY), state);
                    if (!state.getFluidState().isEmpty()) chunk.markPosForPostProcessing(columnPos);
                }
            }
            // Keep the WORLD_SURFACE_WG top the loop reads in step with vanilla's live heightmap.
            int top = surfaceTop[column];
            if (!state.isAir()) {
                if (blockY + 1 > top) surfaceTop[column] = blockY + 1;
            } else if (blockY == top - 1) {
                int y = blockY - 1;
                while (y >= minBuildY && getBlock(y).isAir()) y--;
                surfaceTop[column] = y + 1;
            }
        }

        // ---- LithologySurfacePass.Cells: direct access by column, no outside-array writes ----
        @Override
        public BlockState get(int col, int y) {
            if (y < base || y >= limit) return AIR;
            int r = y - base;
            return states[((r >> 4) << 12) | ((r & 15) << 8) | col];
        }

        @Override
        public void set(int col, int y, BlockState state) {
            if (y < base || y >= limit) return;
            int r = y - base;
            states[((r >> 4) << 12) | ((r & 15) << 8) | col] = state;
            dirty[r >> 4] = true;
            if (!state.isAir() && y + 1 > surfaceTop[col]) surfaceTop[col] = y + 1;
        }

        @Override
        public int top(int col) {
            return surfaceTop[col];
        }

        @Override
        public int base() {
            return base;
        }

        @Override
        public int limit() {
            return limit;
        }

        @Override
        public String toString() {
            return "TurbineV3Column " + chunk.getPos();
        }
    }

    /**
     * Runs the fused material pass if Turbine v3 filled this chunk on this thread.
     *
     * @return true when the chunk was handled (vanilla's pass is skipped)
     */
    public static boolean build(SurfaceSystem system, RandomState randomState, BiomeManager biomeManager,
                                WorldGenerationContext generationContext, ChunkAccess protoChunk, NoiseChunk noiseChunk,
                                SurfaceRules.RuleSource ruleSource, @Nullable Set<Holder<Biome>> possibleBiomes) {
        ChunkAccess pending = PENDING.get();
        PENDING.remove();
        VERIFY.remove();
        if (pending != protoChunk || !(system instanceof Extensions ext)) return false;
        boolean verify = TerrainDiffusionConfig.turbineV3Verify();

        Work w = WORK.get();
        w.load(protoChunk, verify);
        run(w, ext, system, randomState, biomeManager, generationContext, protoChunk, noiseChunk, ruleSource, possibleBiomes);

        if (!verify && com.github.xandergos.terraindiffusionmc.biomev2.BiomeClassifierV2.enabled()) {
            // Biome Classifier V2 surface pass: zone palettes, strata, talus, scatter. Before packing, so each section is written once.
            var tile = com.github.xandergos.terraindiffusionmc.biomev2.TileView.at(
                    protoChunk.getPos().getMinBlockX(), protoChunk.getPos().getMinBlockZ());
            if (tile != null) {
                com.github.xandergos.terraindiffusionmc.biomev2.LithologySurfacePass.apply(w, tile,
                        protoChunk.getPos().getMinBlockX(), protoChunk.getPos().getMinBlockZ());
            }
        }

        if (verify) {
            // Leave the chunk alone; vanilla's pass runs next and verifyAfterVanilla compares.
            VERIFY.set(w);
            WORK.set(new Work());
            return false;
        }

        int repacked = 0, unchanged = 0;
        for (int s = 0; s < w.sections; s++) {
            if (!w.dirty[s]) {
                unchanged++;
                continue;
            }
            LevelChunkSection section = protoChunk.getSection(protoChunk.getSectionIndex(w.base + s * 16));
            writeSection(section, w.states, s << 12);
            repacked++;
        }
        EnumSet<Heightmap.Types> types = protoChunk.getPersistedStatus().heightmapsAfter();
        Heightmap.primeHeightmaps(protoChunk, types);

        chunks.incrementAndGet();
        sectionsRepacked.addAndGet(repacked);
        sectionsUnchanged.addAndGet(unchanged);
        writesOutside.addAndGet(w.outsideWrites);
        w.chunk = null;
        return true;
    }

    /** Vanilla's buildSurface loop, over the array column. Kept line for line with SurfaceSystem.buildSurface (26.2). */
    private static void run(Work w, Extensions ext, SurfaceSystem system, RandomState randomState, BiomeManager biomeManager,
                            WorldGenerationContext generationContext, ChunkAccess protoChunk, NoiseChunk noiseChunk,
                            SurfaceRules.RuleSource ruleSource, @Nullable Set<Holder<Biome>> possibleBiomes) {
        ChunkPos chunkPos = protoChunk.getPos();
        int minBlockX = chunkPos.getMinBlockX();
        int minBlockZ = chunkPos.getMinBlockZ();
        int minY = w.minBuildY;
        int maxY = w.maxBuildY;
        SurfaceRules.Context context = new SurfaceRules.Context(
                system, randomState, protoChunk, noiseChunk, biomeManager::getBiome, generationContext, possibleBiomes);
        SurfaceRules.SurfaceRule rule = ruleSource.apply(context);
        BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();

        Heightmap ws = protoChunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (int i = 0; i < 256; i++) w.surfaceTop[i] = ws.getFirstAvailable(i & 15, i >> 4);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int blockX = minBlockX + x;
                int blockZ = minBlockZ + z;
                w.column = (z << 4) | x;
                int startingHeight = w.surfaceTop[w.column];
                w.columnPos.setX(blockX).setZ(blockZ);
                Holder<Biome> surfaceBiome = biomeManager.getBiome(blockPos.set(blockX, startingHeight, blockZ));
                if (surfaceBiome.is(Biomes.ERODED_BADLANDS)) {
                    ext.ttd$erodedBadlands(w, blockX, blockZ, startingHeight, protoChunk);
                    // Vanilla builds these pillars up to an absolute altitude (about y 64 to 130), which assumes vanilla's
                    // flat terrain. On TTD terrain below that altitude it makes thin spikes 40+ blocks tall, so cap them.
                    int pillarTop = w.surfaceTop[w.column];
                    int capTop = startingHeight + BADLANDS_PILLAR_CAP;
                    if (pillarTop > capTop) {
                        for (int y = pillarTop - 1; y >= capTop; y--) w.setBlock(y, Blocks.AIR.defaultBlockState());
                    }
                }

                int height = w.surfaceTop[w.column];
                context.updateXZ(blockX, blockZ);
                int stoneAboveDepth = 0;
                int waterHeight = Integer.MIN_VALUE;
                int nextCeilingStoneY = Integer.MAX_VALUE;
                int endY = protoChunk.getMinY();

                for (int y = height; y >= endY; y--) {
                    BlockState old = w.getBlock(y);
                    if (old.isAir()) {
                        stoneAboveDepth = 0;
                        waterHeight = Integer.MIN_VALUE;
                    } else if (!old.getFluidState().isEmpty()) {
                        if (waterHeight == Integer.MIN_VALUE) {
                            waterHeight = y + 1;
                        }
                    } else {
                        if (nextCeilingStoneY >= y) {
                            nextCeilingStoneY = DimensionType.WAY_BELOW_MIN_Y;
                            for (int lookaheadY = y - 1; lookaheadY >= endY - 1; lookaheadY--) {
                                BlockState nextState = w.getBlock(lookaheadY);
                                if (nextState.isAir() || !nextState.getFluidState().isEmpty()) {
                                    nextCeilingStoneY = lookaheadY + 1;
                                    break;
                                }
                            }
                        }

                        stoneAboveDepth++;
                        int stoneBelowDepth = y - nextCeilingStoneY + 1;
                        context.updateY(stoneAboveDepth, stoneBelowDepth, waterHeight, y);
                        if (y >= minY && y <= maxY) {
                            BlockState state = rule.tryApply(blockX, y, blockZ);
                            if (state != null) {
                                w.setBlock(y, state);
                            }
                        }
                    }
                }

                if (surfaceBiome.is(Biomes.FROZEN_OCEAN) || surfaceBiome.is(Biomes.DEEP_FROZEN_OCEAN)) {
                    ext.ttd$frozenOcean(context.getMinSurfaceLevel(), surfaceBiome.value(), w, blockPos, blockX, blockZ, startingHeight);
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------

    private static final ThreadLocal<int[]> INDEX = ThreadLocal.withInitial(() -> new int[4096]);

    /** Replaces one fresh section's block states with the 4096 states at {@code base}, packed once. */
    private static void writeSection(LevelChunkSection section, BlockState[] states, int base) {
        List<BlockState> palette = new ArrayList<>(8);
        int[] index = INDEX.get();
        BlockState last = null;
        int lastIndex = -1;
        for (int i = 0; i < 4096; i++) {
            BlockState s = states[base + i];
            if (s != last) {
                int k = palette.indexOf(s);
                if (k < 0) {
                    k = palette.size();
                    palette.add(s);
                }
                last = s;
                lastIndex = k;
            }
            index[i] = lastIndex;
        }
        PalettedContainer<BlockState> container;
        if (palette.size() == 1) {
            container = new PalettedContainer<>(palette.get(0), STRATEGY);
        } else {
            int bits = Math.max(4, Mth.ceillog2(palette.size()));
            if (bits > 8) {
                // Over 256 distinct states (never seen in practice): let the section build its own palette.
                PalettedContainer<BlockState> c = section.getStates();
                for (int i = 0; i < 4096; i++) c.getAndSetUnchecked(i & 15, i >> 8, (i >> 4) & 15, states[base + i]);
                section.recalcBlockCounts();
                return;
            }
            int perLong = 64 / bits;
            int longs = (4096 + perLong - 1) / perLong;
            long[] data = new long[longs]; // becomes the section's storage (see ChunkColumnWriter.container)
            for (int i = 0; i < 4096; i++) {
                int cell = i / perLong;
                data[cell] |= (long) index[i] << ((i - cell * perLong) * bits);
            }
            container = ChunkColumnWriter.container(palette, data, bits);
        }
        ((LevelChunkSectionAccessor) section).ttd$setStates(container);
        section.recalcBlockCounts();
    }

    // ------------------------------------------------------------------------------------------

    /** Verify mode: compares vanilla's finished material pass with the fused result computed before it. */
    public static void verifyAfterVanilla(ChunkAccess chunk) {
        Work w = VERIFY.get();
        if (w == null) return;
        VERIFY.remove();
        if (w.chunk != chunk) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        int bad = 0;
        StringBuilder first = new StringBuilder();
        for (int s = 0; s < w.sections; s++) {
            for (int i = 0; i < 4096; i++) {
                int x = i & 15, z = (i >> 4) & 15, y = w.base + (s << 4) + (i >> 8);
                BlockState vanilla = chunk.getBlockState(pos.set(minX + x, y, minZ + z));
                BlockState fused = w.states[(s << 12) | i];
                if (vanilla != fused) {
                    if (bad++ < 3) first.append(" (").append(minX + x).append(' ').append(y).append(' ').append(minZ + z)
                            .append(": vanilla ").append(vanilla).append(", fused ").append(fused).append(')');
                }
            }
        }
        for (Object[] o : w.outside) {
            int y = (Integer) o[0], col = (Integer) o[1];
            BlockState vanilla = chunk.getBlockState(pos.set(minX + (col & 15), y, minZ + (col >> 4)));
            if (vanilla != o[2] && bad++ < 3) first.append(" (outside ").append(y).append(": vanilla ").append(vanilla).append(", fused ").append(o[2]).append(')');
        }
        // Heightmaps: what vanilla's live updates ended at, against a fresh scan of the fused blocks.
        int hmBad = 0;
        if (w.outside.isEmpty()) {
            for (Heightmap.Types type : chunk.getPersistedStatus().heightmapsAfter()) {
                if (!chunk.hasPrimedHeightmap(type)) continue;
                Heightmap hm = chunk.getOrCreateHeightmapUnprimed(type);
                for (int c = 0; c < 256; c++) {
                    w.column = c;
                    int expect = Integer.MIN_VALUE;
                    for (int y = w.limit - 1; y >= w.base; y--) {
                        if (type.isOpaque().test(w.states[w.index(y)])) {
                            expect = y + 1;
                            break;
                        }
                    }
                    if (expect != Integer.MIN_VALUE && hm.getFirstAvailable(c & 15, c >> 4) != expect) hmBad++;
                }
            }
        }
        verified.incrementAndGet();
        if (bad > 0 || hmBad > 0) {
            mismatched.incrementAndGet();
            LOG.warn("Turbine v3 verify: chunk {} differs from vanilla in {} blocks and {} heightmap columns{}", chunk.getPos(), bad, hmBad, first);
        }
        w.chunk = null;
    }
}
