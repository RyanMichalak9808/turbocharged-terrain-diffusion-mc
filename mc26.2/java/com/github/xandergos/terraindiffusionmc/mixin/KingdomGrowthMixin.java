package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsDecorator;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.MultifaceGrowthFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No wild lichen in an Underkingdom, where it covered the walls. Sculk is welcome there (see KSculk). */
@Mixin(MultifaceGrowthFeature.class)
public abstract class KingdomGrowthMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$notInKingdom(FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> cir) {
        if (UnderlandsDecorator.inKingdom(context.level(), context.level().getChunk(context.origin()))) cir.setReturnValue(false);
    }
}
