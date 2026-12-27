package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
import com.github.xandergos.terraindiffusionmc.world.TerrainSurfaceLevelFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft 26.2 estimates "how deep do surface rules reach" from the terrain height at the four
 * corners of a 16x16 cell, blended in between. On steep generated terrain that is dozens of blocks
 * off, which leaves bare stone on slopes. Terrain Diffusion knows the exact height of every column, so
 * it is used directly, as Minecraft 26.3 does.
 */
@Mixin(SurfaceRules.Context.class)
public abstract class SurfaceContextMixin {
    @Shadow
    @Final
    private NoiseChunk noiseChunk;
    @Shadow
    private int blockX;
    @Shadow
    private int blockZ;
    @Shadow
    private int surfaceDepth;

    @Unique
    private TerrainColumns.Cursor terrainDiffusion$cursor;
    @Unique
    private int terrainDiffusion$lastX = Integer.MIN_VALUE, terrainDiffusion$lastZ, terrainDiffusion$surface;

    @Inject(method = "getMinSurfaceLevel", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$exactSurface(CallbackInfoReturnable<Integer> cir) {
        if (!(((NoiseChunkAccessor) noiseChunk).ttd$preliminarySurfaceLevel() instanceof TerrainSurfaceLevelFunction)) return;
        if (terrainDiffusion$cursor == null) terrainDiffusion$cursor = new TerrainColumns.Cursor();
        if (blockX != terrainDiffusion$lastX || blockZ != terrainDiffusion$lastZ) {
            terrainDiffusion$surface = terrainDiffusion$cursor.surfaceY(blockX, blockZ);
            terrainDiffusion$lastX = blockX;
            terrainDiffusion$lastZ = blockZ;
        }
        cir.setReturnValue(terrainDiffusion$surface + surfaceDepth - 8);
    }
}
