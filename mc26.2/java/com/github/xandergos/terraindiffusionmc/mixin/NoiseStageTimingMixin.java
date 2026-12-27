package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.telemetry.WorldgenTelemetry;
import com.github.xandergos.terraindiffusionmc.telemetry.WorldgenTelemetry.Stage;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Times the biome step and the three parts of 26.2's terrain steps for Terrain Diffusion chunks: the noise fill
 * (density, caves, aquifers), the material pass (surface blocks, deepslate, ore motherlodes, cave
 * lighting) and the carvers. Measurement only.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseStageTimingMixin {
    @Unique
    private static final String TTD_SURFACE = "buildSurface(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/world/level/levelgen/blending/Blender;Ljava/util/Set;)V";

    private boolean terrainDiffusion$ours() {
        return ((ChunkGenerator) (Object) this).getBiomeSource() instanceof TerrainDiffusionBiomeSource;
    }

    @Inject(method = "doCreateBiomes", at = @At("HEAD"))
    private void terrainDiffusion$biomesStart(CallbackInfo ci) {
        if (terrainDiffusion$ours()) WorldgenTelemetry.begin(Stage.BIOMES);
    }

    @Inject(method = "doCreateBiomes", at = @At("RETURN"))
    private void terrainDiffusion$biomesEnd(Blender blender, RandomState randomState, StructureManager structureManager,
                                            ChunkAccess chunk, CallbackInfo ci) {
        if (terrainDiffusion$ours()) WorldgenTelemetry.end(Stage.BIOMES, chunk.getPos());
    }

    @Inject(method = "doFill", at = @At("HEAD"))
    private void terrainDiffusion$fillStart(CallbackInfoReturnable<ChunkAccess> cir) {
        if (terrainDiffusion$ours()) WorldgenTelemetry.begin(Stage.NOISE);
    }

    @Inject(method = "doFill", at = @At("RETURN"))
    private void terrainDiffusion$fillEnd(Blender blender, StructureManager structureManager, RandomState randomState,
                                          ChunkAccess chunk, int cellMinY, int cellCountY, CallbackInfoReturnable<ChunkAccess> cir) {
        if (terrainDiffusion$ours()) WorldgenTelemetry.end(Stage.NOISE, chunk.getPos());
    }

    @Inject(method = TTD_SURFACE, at = @At("HEAD"))
    private void terrainDiffusion$surfaceStart(CallbackInfo ci) {
        if (terrainDiffusion$ours()) WorldgenTelemetry.begin(Stage.MATERIALS);
    }

    @Inject(method = TTD_SURFACE, at = @At("RETURN"))
    private void terrainDiffusion$surfaceEnd(CallbackInfo ci) {
        if (terrainDiffusion$ours()) WorldgenTelemetry.end(Stage.MATERIALS, null);
    }

    @Inject(method = "applyCarvers", at = @At("HEAD"))
    private void terrainDiffusion$carversStart(CallbackInfo ci) {
        if (terrainDiffusion$ours()) WorldgenTelemetry.begin(Stage.CARVERS);
    }

    @Inject(method = "applyCarvers", at = @At("RETURN"))
    private void terrainDiffusion$carversEnd(CallbackInfo ci) {
        if (terrainDiffusion$ours()) WorldgenTelemetry.end(Stage.CARVERS, null);
    }
}
