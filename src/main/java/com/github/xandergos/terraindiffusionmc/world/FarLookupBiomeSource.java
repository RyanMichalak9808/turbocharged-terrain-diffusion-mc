package com.github.xandergos.terraindiffusionmc.world;

import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.function.Predicate;

/**
 * The part of the biome source whose method signatures differ between Minecraft versions: biome
 * searches and the per-position lookup. This is the 26.3 (26.2: {@code mc26.2/java}) version.
 */
abstract class FarLookupBiomeSource extends BiomeSource {
    /**
     * Biome searches (stronghold ring placement, {@code /locate biome}) probe far from anything
     * generated; answer them from the coarse map instead of building tiles. See
     * {@link LocalTerrainProvider#beginFarLookup()}.
     */
    @Override
    public Pair<BlockPos, Holder<Biome>> findBiomeHorizontal(int originX, int originY, int originZ, int searchRadius,
                                                             int skipSteps, Predicate<Holder<Biome>> allowed,
                                                             RandomSource random, boolean findClosest, RandomState randomState) {
        LocalTerrainProvider.beginFarLookup();
        try {
            return super.findBiomeHorizontal(originX, originY, originZ, searchRadius, skipSteps, allowed, random, findClosest, randomState);
        } finally {
            LocalTerrainProvider.endFarLookup();
        }
    }

    @Override
    public Pair<BlockPos, Holder<Biome>> findClosestBiome3d(BlockPos origin, int searchRadius, int sampleResolutionHorizontal,
                                                            int sampleResolutionVertical, Predicate<Holder<Biome>> allowed,
                                                            RandomState randomState, LevelReader level) {
        LocalTerrainProvider.beginFarLookup();
        try {
            return super.findClosestBiome3d(origin, searchRadius, sampleResolutionHorizontal, sampleResolutionVertical, allowed, randomState, level);
        } finally {
            LocalTerrainProvider.endFarLookup();
        }
    }

    @Override
    public BiomeResolver createResolver(Climate.Sampler sampler) {
        return this::getNoiseBiome;
    }

    /** The biome at a quart position. */
    public abstract Holder<Biome> getNoiseBiome(int x, int y, int z);
}
