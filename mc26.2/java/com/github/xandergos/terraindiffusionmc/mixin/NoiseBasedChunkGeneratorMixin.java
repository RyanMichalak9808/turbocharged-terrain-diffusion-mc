package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.world.ScaledCarvers;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.carver.CanyonWorldCarver;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Runs whatever carvers the pack's biomes list, moved up to where the terrain is, or none at all
 * when {@code caves.vanilla_carvers} is off (the default). Canyon (ravine) carvers are always dropped.
 * Ported from Terrain Diffusion Plus (derekvawdrey/terrain-diffusion-plus, MIT).
 *
 * <p>The biome's carver list is intercepted rather than the carving step itself: a mod that
 * replaces the step outright never calls this, which is the correct outcome.</p>
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin {

    @Redirect(method = "applyCarvers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/BiomeGenerationSettings;getCarvers()Ljava/lang/Iterable;"))
    private Iterable<Holder<ConfiguredWorldCarver<?>>> terrainDiffusion$liftCarversToTerrain(BiomeGenerationSettings settings) {
        Iterable<Holder<ConfiguredWorldCarver<?>>> carvers = settings.getCarvers();
        ChunkGenerator self = (ChunkGenerator) (Object) this;
        if (!(self.getBiomeSource() instanceof TerrainDiffusionBiomeSource)) return carvers;
        if (!TerrainDiffusionConfig.vanillaCarversEnabled()) return java.util.List.of();
        // 3.16.14: no ravines anywhere, so canyon carvers (vanilla or another mod's) never run in TTD worlds
        java.util.List<Holder<ConfiguredWorldCarver<?>>> kept = new java.util.ArrayList<>();
        for (Holder<ConfiguredWorldCarver<?>> h : carvers) if (!(h.value().worldCarver() instanceof CanyonWorldCarver)) kept.add(h);
        return ScaledCarvers.lift(kept, WorldScaleManager.getCurrentScale());
    }
}
