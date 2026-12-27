package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.compat.structures.GuestStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Applies {@link GuestStructures} to the placement test that generation and searches share. */
@Mixin(Structure.class)
public abstract class GuestStructureMixin {
    @Inject(method = "findValidGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void terrainDiffusion$checkGround(Structure.GenerationContext context,
                                              CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        Optional<Structure.GenerationStub> stub = cir.getReturnValue();
        if (stub.isPresent() && !GuestStructures.allowed((Structure) (Object) this, context, stub.get().position())) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
