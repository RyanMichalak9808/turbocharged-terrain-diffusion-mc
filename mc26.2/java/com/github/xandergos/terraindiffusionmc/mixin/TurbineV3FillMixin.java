package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.biomev2.StructureChunkSurface;
import com.github.xandergos.terraindiffusionmc.underlands.TurbineV3;
import com.github.xandergos.terraindiffusionmc.underlands.TurbineV3Materials;
import com.github.xandergos.terraindiffusionmc.world.DensityVolume;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/**
 * Turbine v3: Terrain Diffusion chunks skip vanilla's per-block noise fill and get their terrain
 * written directly ({@link TurbineV3#fill}). Chunks next to terrain-adapting structures (a non-empty
 * beardifier) or blended with old chunks keep the vanilla fill, since those adjust the density.
 *
 * <p>In Minecraft 26.2 the fill and the surface pass are separate generation steps that may run on
 * different threads with other chunks in between (26.3 runs them back to back). Both steps therefore
 * decide from the chunk's own noise state, and nothing is carried over between them.</p>
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class TurbineV3FillMixin {
    @Shadow
    private NoiseChunk createNoiseChunk(ChunkAccess chunk, StructureManager structureManager, Blender blender, RandomState randomState) {
        throw new AssertionError();
    }

    @Unique
    private static boolean terrainDiffusion$plain(NoiseChunk noiseChunk, Blender blender) {
        if (!blender.isEmpty()) return false;
        DensityFunctions.BeardifierOrMarker beard = ((NoiseChunkAccessor) noiseChunk).ttd$beardifier();
        if (!(beard instanceof Beardifier b)) return false;
        BeardifierAccessor a = (BeardifierAccessor) b;
        return b == Beardifier.EMPTY || (a.ttd$pieces().isEmpty() && a.ttd$junctions().isEmpty());
    }

    @Unique
    private boolean terrainDiffusion$ours() {
        return TurbineV3.enabled() && ((ChunkGenerator) (Object) this).getBiomeSource() instanceof TerrainDiffusionBiomeSource;
    }

    @Inject(method = "doFill", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$turbineV3Fill(Blender blender, StructureManager structureManager, RandomState randomState,
                                                ChunkAccess chunk, int cellMinY, int cellCountY, CallbackInfoReturnable<ChunkAccess> cir) {
        if (!terrainDiffusion$ours()) return;
        NoiseChunk noiseChunk = chunk.getOrCreateNoiseChunk(c -> createNoiseChunk(c, structureManager, blender, randomState));
        if (!terrainDiffusion$plain(noiseChunk, blender)) {
            TurbineV3.countVanillaFallback();
            return;
        }
        // Cells are 4x8x4 in the shipped noise settings.
        TurbineV3.fill(chunk, new DensityVolume(16, cellCountY * 8, 16,
                chunk.getPos().getMinBlockX(), cellMinY * 8, chunk.getPos().getMinBlockZ()));
        cir.setReturnValue(chunk);
    }

    /** Right before the surface pass: fused for plain chunks, vanilla's (with the V2 palettes after it) near structures. */
    @Inject(method = "buildSurface(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/world/level/levelgen/blending/Blender;Ljava/util/Set;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/RandomState;surfaceSystem()Lnet/minecraft/world/level/levelgen/SurfaceSystem;"))
    private void terrainDiffusion$chooseSurfacePass(ChunkAccess chunk, WorldGenerationContext context, RandomState randomState,
                                                    StructureManager structureManager, BiomeManager biomeManager, Blender blender,
                                                    Set<Holder<Biome>> possibleBiomes, CallbackInfo ci, @Local NoiseChunk noiseChunk) {
        if (!terrainDiffusion$ours()) return;
        if (terrainDiffusion$plain(noiseChunk, blender)) {
            TurbineV3Materials.offer(chunk);
        } else {
            StructureChunkSurface.mark(chunk, structureManager);
        }
    }
}
