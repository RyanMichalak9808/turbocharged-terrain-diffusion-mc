package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.underlands.VanillaOreBlobs;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.ScatteredOreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * In Terrain Diffusion worlds the ore motherlodes replace most of vanilla's small ore blobs
 * ({@code ores.vanilla_blobs}). Blobs of plain rock (granite, dirt, gravel, tuff...) are untouched.
 */
@Mixin({OreFeature.class, ScatteredOreFeature.class})
public abstract class VanillaOreBlobMixin {
    @Inject(method = "place(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$thinVanillaOres(FeaturePlaceContext<OreConfiguration> context, CallbackInfoReturnable<Boolean> cir) {
        if (VanillaOreBlobs.skip(context.config(), context.chunkGenerator(), context.random())) cir.setReturnValue(false);
    }
}
