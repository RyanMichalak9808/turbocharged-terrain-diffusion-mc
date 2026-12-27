package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Counts the Terrain Diffusion overworld as a stable dimension.
 *
 * <p>Minecraft marks every world whose overworld is not the vanilla one as experimental. That mark is the only
 * reason for the "experimental settings" warning when a Terrain Diffusion world is created, and for the backup
 * prompt each time it is opened. Only the Terrain Diffusion overworld is exempted: other custom dimensions and
 * experimental feature flags still show the warnings.
 */
@Mixin(WorldDimensions.class)
public class WorldDimensionsStabilityMixin {

    @Inject(method = "isStableOverworld", at = @At("HEAD"), cancellable = true)
    private static void terrainDiffusionMc$stableOverworld(LevelStem stem, CallbackInfoReturnable<Boolean> cir) {
        if (stem.generator().getBiomeSource() instanceof TerrainDiffusionBiomeSource) {
            cir.setReturnValue(true);
        }
    }
}
