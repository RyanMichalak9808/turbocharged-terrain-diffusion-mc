package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.compat.mc.McCompat;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.placement.CavePlacements;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * Sculk belongs in a kingdom that lies in the deep dark. The kingdom is built after all natural decoration and would bury
 * it, so the deep dark's own patches (with their sensors, catalysts and shriekers) are grown once more over the finished chunk.
 */
final class KSculk {
    private KSculk() {
    }

    static void grow(WorldGenLevel level, ChunkGenerator generator, ChunkPos pos) {
        PlacedFeature patch = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).getValue(CavePlacements.SCULK_PATCH_DEEP_DARK);
        // the feature itself only grows where the biome is the deep dark
        if (patch != null) McCompat.placeWithBiomeCheck(patch, level, generator, RandomSource.create(level.getSeed() ^ pos.pack() * 31L + 7), pos.getWorldPosition());
    }
}
