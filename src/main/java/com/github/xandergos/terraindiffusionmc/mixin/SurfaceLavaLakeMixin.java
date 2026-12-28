package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.world.SurfaceLava;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No lava pools in cold country or beside buildings; see {@link SurfaceLava}. */
@Mixin(LakeFeature.class)
public abstract class SurfaceLavaLakeMixin {
    @Shadow
    @Final
    private Holder<BlockStateProvider> fluid;

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$notHere(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin, CallbackInfoReturnable<Boolean> cir) {
        if (SurfaceLava.poolOutOfPlace(level, generator, origin)
                && fluid.value().getState(level, RandomSource.create(0L), origin).getFluidState().is(FluidTags.LAVA)) cir.setReturnValue(false);
    }
}
