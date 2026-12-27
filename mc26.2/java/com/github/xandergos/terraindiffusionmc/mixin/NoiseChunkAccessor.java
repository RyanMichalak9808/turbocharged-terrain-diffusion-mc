package com.github.xandergos.terraindiffusionmc.mixin;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a chunk's noise state was built with: its structure terrain adaptation and its surface height function. */
@Mixin(NoiseChunk.class)
public interface NoiseChunkAccessor {
    @Accessor("beardifier")
    DensityFunctions.BeardifierOrMarker ttd$beardifier();

    @Accessor("preliminarySurfaceLevel")
    DensityFunction ttd$preliminarySurfaceLevel();
}
