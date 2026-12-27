package com.github.xandergos.terraindiffusionmc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps strongholds inside the world, for the reason given in {@link MineshaftDepthMixin}. */
@Mixin(StrongholdStructure.class)
public abstract class StrongholdDepthMixin {
    @WrapOperation(method = "generatePieces", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getMinY()I"))
    private static int terrainDiffusion$worldBottom(ChunkGenerator generator, Operation<Integer> original,
                                                      StructurePiecesBuilder builder, Structure.GenerationContext context) {
        return Math.max(original.call(generator), context.heightAccessor().getMinY());
    }
}
