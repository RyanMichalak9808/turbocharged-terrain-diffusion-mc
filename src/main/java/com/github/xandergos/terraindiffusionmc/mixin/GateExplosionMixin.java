package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.ironspire.SWar;
import com.github.xandergos.terraindiffusionmc.underkingdom.KGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** An explosion leaves the drawbridge and the portcullises of a kingdom's great gate whole, and the tower of an Ironspire too. */
@Mixin(ServerExplosion.class)
public abstract class GateExplosionMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @Inject(method = "calculateExplodedPositions", at = @At("RETURN"))
    private void terrainDiffusion$spareGate(CallbackInfoReturnable<List<BlockPos>> cir) {
        List<BlockPos> hit = cir.getReturnValue();
        if (!hit.isEmpty()) hit.removeIf(pos -> SWar.holds(this.level, pos) || KGuard.holds(this.level, pos, this.level.getBlockState(pos)));
    }
}
