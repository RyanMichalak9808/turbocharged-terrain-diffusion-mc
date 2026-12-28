package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.world.SurfaceLava;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.SpringFeature;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No lava springs on open hillsides; see {@link SurfaceLava}. */
@Mixin(SpringFeature.class)
public abstract class SurfaceLavaMixin {
    @Shadow
    @Final
    private FluidState state;

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$notInTheOpen(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin, CallbackInfoReturnable<Boolean> cir) {
        if (state.is(FluidTags.LAVA) && SurfaceLava.inTheOpen(level, generator, origin)) cir.setReturnValue(false);
    }
}
