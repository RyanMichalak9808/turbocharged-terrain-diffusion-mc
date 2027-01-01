package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.ironspire.SSites;
import net.minecraft.world.level.levelgen.feature.FallenTreeFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No tree grows by itself on the plain of an Ironspire or on the slope around it: all of them were cut down for the furnaces. */
@Mixin({TreeFeature.class, FallenTreeFeature.class})
public abstract class IronspireTreesMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$cutDown(FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> cir) {
        if (SSites.bare(context.level(), context.origin().getX(), context.origin().getZ())) cir.setReturnValue(false);
    }
}
