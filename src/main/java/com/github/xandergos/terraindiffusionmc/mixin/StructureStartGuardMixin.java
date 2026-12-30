package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.continuity.WorldHistory;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * After an update, a structure that would reach into land from before it is not started: its part in the old chunks could
 * never be built, and it would stand there cut in half. This covers every mod's structures in a Terrain Diffusion world.
 */
@Mixin(ChunkGenerator.class)
public abstract class StructureStartGuardMixin {
    @Shadow
    public abstract BiomeSource getBiomeSource();

    // by name only: 26.3 passes a climate sampler that 26.2 does not
    @ModifyExpressionValue(method = "tryGenerateStructure", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/Structure;generate"))
    private StructureStart terrainDiffusion$notCutInHalf(StructureStart start) {
        if (!start.isValid() || !(getBiomeSource() instanceof TerrainDiffusionBiomeSource)) return start;
        WorldHistory history = WorldHistory.current();
        return history != null && history.cutByOldLand(start.getBoundingBox()) ? StructureStart.INVALID_START : start;
    }
}
