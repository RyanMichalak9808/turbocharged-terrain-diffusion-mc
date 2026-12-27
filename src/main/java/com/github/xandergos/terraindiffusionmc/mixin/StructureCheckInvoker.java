package com.github.xandergos.terraindiffusionmc.mixin;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The biome and terrain test for a structure start; reads no chunks, so any thread may call it. */
@Mixin(StructureCheck.class)
public interface StructureCheckInvoker {
    @Invoker("canCreateStructure")
    boolean terrainDiffusion$canCreateStructure(ChunkPos pos, Structure structure);
}
