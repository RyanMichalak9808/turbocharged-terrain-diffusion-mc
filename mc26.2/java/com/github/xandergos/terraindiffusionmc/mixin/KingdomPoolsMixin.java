package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsDecorator;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.GeodeFeature;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.feature.LargeDripstoneFeature;
import net.minecraft.world.level.levelgen.feature.SpeleothemClusterFeature;
import net.minecraft.world.level.levelgen.feature.SpeleothemFeature;
import net.minecraft.world.level.levelgen.feature.VegetationPatchFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No clay pools, moss carpets, dripstone, geodes or lava lakes under the ground of an Underkingdom. A chunk that is
 * decorated after its neighbour spills these over the border, onto streets, stables and yards that are already built.
 */
@Mixin({GeodeFeature.class, LakeFeature.class, LargeDripstoneFeature.class, SpeleothemClusterFeature.class,
        SpeleothemFeature.class, VegetationPatchFeature.class})
public abstract class KingdomPoolsMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$notInKingdom(FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> cir) {
        if (UnderlandsDecorator.underKingdom(context.level(), context.origin())) cir.setReturnValue(false);
    }
}
