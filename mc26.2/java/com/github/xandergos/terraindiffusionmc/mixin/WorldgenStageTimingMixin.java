package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.telemetry.WorldgenTelemetry;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Times the feature stage of Terrain Diffusion chunks for the worldgen summary in
 * {@code latest.log} (see {@link WorldgenTelemetry}). Measurement only: nothing is changed.
 * The biome stage is timed in {@link NoiseStageTimingMixin}: 26.2 overrides it in the noise generator.
 */
@Mixin(ChunkGenerator.class)
public abstract class WorldgenStageTimingMixin {
    @Shadow
    public abstract BiomeSource getBiomeSource();

    @Inject(method = "applyBiomeDecoration", at = @At("HEAD"))
    private void terrainDiffusion$featuresStart(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager, CallbackInfo ci) {
        if (getBiomeSource() instanceof TerrainDiffusionBiomeSource) WorldgenTelemetry.begin(WorldgenTelemetry.Stage.FEATURES);
    }

    @Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
    private void terrainDiffusion$featuresEnd(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager, CallbackInfo ci) {
        if (getBiomeSource() instanceof TerrainDiffusionBiomeSource) WorldgenTelemetry.end(WorldgenTelemetry.Stage.FEATURES, chunk.getPos());
    }
}
