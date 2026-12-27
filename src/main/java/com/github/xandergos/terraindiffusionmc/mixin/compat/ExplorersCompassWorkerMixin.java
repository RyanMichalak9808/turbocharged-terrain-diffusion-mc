package com.github.xandergos.terraindiffusionmc.mixin.compat;

import com.github.xandergos.terraindiffusionmc.compat.compass.StructureWorkerStep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sends all three of Explorer's Compass's workers through {@link ExplorersCompassBaseMixin} on TTD worlds. */
@Pseudo
@Mixin(targets = {
        "com.chaosthedude.explorerscompass.worker.RandomSpreadSearchWorker",
        "com.chaosthedude.explorerscompass.worker.ConcentricRingsSearchWorker",
        "com.chaosthedude.explorerscompass.worker.GenericSearchWorker"
}, remap = false)
public abstract class ExplorersCompassWorkerMixin {
    @Inject(method = "doWork", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$searchInBackground(CallbackInfoReturnable<Boolean> cir) {
        // false = nothing more to do this tick; the worker stays queued until it is finished.
        if (((StructureWorkerStep) this).terrainDiffusion$step()) cir.setReturnValue(false);
    }
}
