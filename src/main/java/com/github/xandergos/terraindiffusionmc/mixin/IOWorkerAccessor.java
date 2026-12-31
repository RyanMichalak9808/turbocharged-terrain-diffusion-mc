package com.github.xandergos.terraindiffusionmc.mixin;

import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** For {@link com.github.xandergos.terraindiffusionmc.continuity.SavedChunks}. */
@Mixin(IOWorker.class)
public interface IOWorkerAccessor {
    @Accessor("storage")
    RegionFileStorage terrainDiffusion$storage();
}
