package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.world.SurfaceLava;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No lava pools in cold country or beside buildings; see {@link SurfaceLava}. */
@Mixin(LakeFeature.class)
public abstract class SurfaceLavaLakeMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$notHere(FeaturePlaceContext<LakeFeature.Configuration> context, CallbackInfoReturnable<Boolean> cir) {
        if (SurfaceLava.poolOutOfPlace(context.level(), context.chunkGenerator(), context.origin())
                && context.config().fluid().getState(context.level(), RandomSource.create(0L), context.origin()).getFluidState().is(FluidTags.LAVA)) cir.setReturnValue(false);
    }
}
