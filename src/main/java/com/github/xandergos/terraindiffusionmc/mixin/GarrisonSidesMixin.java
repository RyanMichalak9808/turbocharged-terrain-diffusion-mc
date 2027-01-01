package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.garrison.Side;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Soldiers of one side never pick each other as a target, and the kingdom's guards only go for players who gave them a reason. */
@Mixin(Mob.class)
public abstract class GarrisonSidesMixin {
    @Inject(method = "canAttack", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$sides(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (Side.spares((Mob) (Object) this, target)) cir.setReturnValue(false);
    }
}
