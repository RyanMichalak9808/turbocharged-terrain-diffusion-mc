package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.garrison.Side;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.PiglinBruteAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** Brutes hate wither skeletons and every player; the ones in a garrison tell friend from foe like the others do. */
@Mixin(PiglinBruteAi.class)
public abstract class GarrisonBruteMixin {
    @ModifyReturnValue(method = "findNearestValidAttackTarget", at = @At("RETURN"))
    private static Optional<? extends LivingEntity> terrainDiffusion$sides(Optional<? extends LivingEntity> found, ServerLevel level, AbstractPiglin body) {
        return found.isPresent() && Side.spares(body, found.get()) ? Optional.empty() : found;
    }
}
