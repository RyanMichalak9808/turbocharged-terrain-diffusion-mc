package com.github.xandergos.terraindiffusionmc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps mineshafts inside the world. Vanilla picks their depth from the generator's lowest y, and all
 * world scales share one set of noise settings whose lowest y is that of scale 6 (-464). At smaller
 * scales many mineshafts were therefore placed below the bedrock, where nothing is built.
 */
@Mixin(MineshaftStructure.class)
public abstract class MineshaftDepthMixin {
    @WrapOperation(method = "generatePiecesAndAdjust", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getMinY()I"))
    private int terrainDiffusion$worldBottom(ChunkGenerator generator, Operation<Integer> original,
                                               StructurePiecesBuilder builder, Structure.GenerationContext context) {
        return Math.max(original.call(generator), context.heightAccessor().getMinY());
    }
}
