package com.github.xandergos.terraindiffusionmc.compat.compass;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.WorldPipelineModelConfig;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds the nearest place a biome really grows.
 *
 * <p>Tile by tile outwards, the coarse map says where the biome could be; the tile is then built and
 * scanned, and only a column that has the biome counts. The coarse map has one biome per cell (hundreds
 * of blocks), so it never shows narrow ones such as beaches and rivers. When it shows none at all, the
 * search samples real tiles around the player instead.</p>
 */
public final class BiomeSearch extends CompassSearch<BlockPos> {
    /** Tiles built without success before the search leaves one coarse cell alone. */
    private static final int TRIES_PER_CELL = 2;
    /** Real tiles looked at when the coarse map never shows the biome. */
    private static final int SURVEY_TILES = 60;
    private static final int COARSE_STEP = 64;
    private static final int EXACT_STEP = 8;

    private final TerrainDiffusionBiomeSource source;
    private final ResourceKey<Biome> biome;
    private final BlockPos start;
    private final int maxRadius;
    private final List<BlockPos> known;
    private final int[] heights;
    private final int tile = TerrainDiffusionConfig.tileSize();
    private final int cell = 32 * WorldPipelineModelConfig.latentCompression() * Math.max(1, WorldScaleManager.getHorizontalScale());
    private final int knownGap;

    public BiomeSearch(ServerLevel level, TerrainDiffusionBiomeSource source, Identifier biome, BlockPos start,
                       int maxRadius, List<BlockPos> known) {
        this.source = source;
        this.biome = ResourceKey.create(Registries.BIOME, biome);
        this.start = start;
        this.maxRadius = maxRadius;
        this.known = List.copyOf(known);
        this.knownGap = Math.max(2 * tile, cell);
        // From the player's height outwards, close enough together not to step over a cave biome band.
        int step = 24, lo = level.getMinY() + 2, hi = level.getMaxY() - 2;
        java.util.List<Integer> ys = new java.util.ArrayList<>();
        int y0 = Math.max(lo, Math.min(hi, start.getY()));
        ys.add(y0);
        for (int d = step; y0 - d >= lo || y0 + d <= hi; d += step) {
            if (y0 + d <= hi) ys.add(y0 + d);
            if (y0 - d >= lo) ys.add(y0 - d);
        }
        this.heights = ys.stream().mapToInt(Integer::intValue).toArray();
    }

    /** A biome of another dimension, or of a mod TTD doesn't place, can't turn up however long we look. */
    @Override
    protected boolean possible() {
        for (Holder<Biome> h : source.possibleBiomes()) if (h.is(biome)) return true;
        return false;
    }

    @Override
    protected @Nullable BlockPos next() {
        int tx = Math.floorDiv(start.getX(), tile), tz = Math.floorDiv(start.getZ(), tile);
        int rings = maxRadius / tile + 1;
        Map<Long, Integer> tries = new HashMap<>();
        boolean seen = false;
        for (int r = 0; r <= rings; r++) {
            radius = Math.min(maxRadius, r * tile);
            for (int[] o : ring(r)) {
                if (stopped()) return null;
                int bx = (tx + o[0]) * tile, bz = (tz + o[1]) * tile;
                samples++;
                BlockPos rough = coarse(() -> scan(bx, bz, COARSE_STEP));
                if (rough == null) continue;
                seen = true;
                long key = ((long) Math.floorDiv(rough.getX(), cell) << 32) ^ (Math.floorDiv(rough.getZ(), cell) & 0xFFFFFFFFL);
                int n = tries.getOrDefault(key, 0);
                if (n >= TRIES_PER_CELL) continue;
                BlockPos exact = scan(bx, bz, EXACT_STEP);
                if (exact != null) return exact;
                tries.put(key, n + 1);
            }
        }
        if (seen) return null;

        // Every third tile, so the sample covers a wider area than the tiles themselves.
        for (int r = 0, n = 0; n < SURVEY_TILES; r++) {
            radius = Math.min(maxRadius, r * 3 * tile);
            for (int[] o : ring(r)) {
                if (stopped() || n++ >= SURVEY_TILES) return null;
                samples++;
                BlockPos exact = scan((tx + 3 * o[0]) * tile, (tz + 3 * o[1]) * tile, EXACT_STEP);
                if (exact != null) return exact;
            }
        }
        return null;
    }

    /** The matching column of one tile nearest to the player, or null. */
    private @Nullable BlockPos scan(int bx, int bz, int step) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = bx + step / 2; x < bx + tile; x += step) {
            for (int z = bz + step / 2; z < bz + tile; z += step) {
                double dx = x - start.getX(), dz = z - start.getZ(), d = dx * dx + dz * dz;
                if (d >= bestDistance || d > (double) maxRadius * maxRadius || alreadyKnown(x, z)) continue;
                for (int y : heights) {
                    if (source.getNoiseBiome(x >> 2, y >> 2, z >> 2).is(biome)) {
                        best = new BlockPos(x, y, z);
                        bestDistance = d;
                        break;
                    }
                }
            }
        }
        return best;
    }

    /** "Search for next" must lead somewhere new, not to the far side of the patch just found. */
    private boolean alreadyKnown(int x, int z) {
        for (BlockPos p : known) {
            double dx = x - p.getX(), dz = z - p.getZ();
            if (dx * dx + dz * dz < (double) knownGap * knownGap) return true;
        }
        return false;
    }
}
