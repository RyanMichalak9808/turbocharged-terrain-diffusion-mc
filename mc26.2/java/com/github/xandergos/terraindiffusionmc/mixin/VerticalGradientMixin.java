package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.world.GradientRandom;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Bedrock and deepslate gradients draw one number per block. This gives the same number without the three objects vanilla
 * makes for each (see {@link GradientRandom}). Optional: if another mod changes the method, vanilla's way stays.
 */
@Mixin(targets = "net.minecraft.world.level.levelgen.SurfaceRules$VerticalGradientConditionSource$1VerticalGradientCondition")
public abstract class VerticalGradientMixin {
    /** The number for the block being tested; a condition belongs to one chunk on one thread. */
    @Unique
    private float ttd$first;

    @WrapOperation(method = "compute", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/PositionalRandomFactory;at(III)Lnet/minecraft/util/RandomSource;"))
    private RandomSource terrainDiffusion$noRandomSource(PositionalRandomFactory factory, int x, int y, int z, Operation<RandomSource> original) {
        if (!GradientRandom.supports(factory)) return original.call(factory, x, y, z);
        ttd$first = GradientRandom.firstFloat(factory, x, y, z);
        return null;
    }

    @WrapOperation(method = "compute", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextFloat()F"))
    private float terrainDiffusion$firstFloat(RandomSource random, Operation<Float> original) {
        return random == null ? ttd$first : original.call(random);
    }
}
