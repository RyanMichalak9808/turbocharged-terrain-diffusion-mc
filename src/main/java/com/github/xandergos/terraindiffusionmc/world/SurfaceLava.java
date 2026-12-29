package com.github.xandergos.terraindiffusionmc.world;

import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsDecorator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Where the game's own random lava does not belong on Terrain Diffusion land. Vanilla opens a lava spring in any rock or
 * earth face at any height; on real hillsides, and above all on slopes cut back for a building, those faces are out in the
 * open, so lava ran down meadows and castle walls. Volcanic country has lava of its own (the lava flow zone).
 */
public final class SurfaceLava {
    private static final int SURFACE = 6;
    /** Biomes below this temperature (taiga, windswept hills, meadows, everything with snow) have no lava pools. */
    private static final float COLD = 0.55f;

    private SurfaceLava() {
    }

    /** Whether a spring at this block would come out under the open sky, not in a cave. */
    public static boolean inTheOpen(WorldGenLevel level, ChunkGenerator generator, BlockPos pos) {
        if (!(generator.getBiomeSource() instanceof TerrainDiffusionBiomeSource)) return false;
        if (pos.getY() >= top(level, pos.getX(), pos.getZ()) - SURFACE) return true;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (pos.getY() >= top(level, pos.getX() + d.getStepX(), pos.getZ() + d.getStepZ())) return true;
        }
        return false;
    }

    /** Whether a lava pool started here would lie on the surface of cold country or within a chunk of a building. */
    public static boolean poolOutOfPlace(WorldGenLevel level, ChunkGenerator generator, BlockPos pos) {
        if (!(generator.getBiomeSource() instanceof TerrainDiffusionBiomeSource) || pos.getY() < top(level, pos.getX(), pos.getZ()) - SURFACE) return false;
        return level.getBiome(pos).value().getBaseTemperature() < COLD
                || UnderlandsDecorator.referencedNear(level, level.getChunk(pos), 1, s -> s.step() == GenerationStep.Decoration.SURFACE_STRUCTURES || s instanceof com.github.xandergos.terraindiffusionmc.shaft.ShaftTowerStructure);
    }

    /** First free block above the ground: the lower of the natural ground and what stands there now. */
    private static int top(WorldGenLevel level, int x, int z) {
        return Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
    }
}
