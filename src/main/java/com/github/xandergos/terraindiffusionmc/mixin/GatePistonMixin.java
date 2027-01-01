package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.ironspire.SWar;
import com.github.xandergos.terraindiffusionmc.underkingdom.KGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No piston moves the drawbridge or the portcullises of a kingdom's great gate, or a block of an Ironspire's tower. */
@Mixin(PistonBaseBlock.class)
public abstract class GatePistonMixin {
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private static void terrainDiffusion$holdGate(BlockState state, Level level, BlockPos pos, Direction direction, boolean destroy, Direction piston, CallbackInfoReturnable<Boolean> cir) {
        if (KGuard.holds(level, pos, state) || SWar.holds(level, pos)) cir.setReturnValue(false);
    }
}
