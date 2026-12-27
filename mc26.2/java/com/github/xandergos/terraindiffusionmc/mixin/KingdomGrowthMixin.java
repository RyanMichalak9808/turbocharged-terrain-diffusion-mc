package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsDecorator;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.MultifaceGrowthFeature;
import net.minecraft.world.level.levelgen.feature.SculkPatchFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No sculk patches, sculk veins or wild lichen in an Underkingdom. A city can lie in the deep dark, where they covered
 * the plaza and left shriekers that call a Warden into the streets.
 */
@Mixin({SculkPatchFeature.class, MultifaceGrowthFeature.class})
public abstract class KingdomGrowthMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$notInKingdom(FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> cir) {
        if (UnderlandsDecorator.inKingdom(context.level(), context.level().getChunk(context.origin()))) cir.setReturnValue(false);
    }
}
