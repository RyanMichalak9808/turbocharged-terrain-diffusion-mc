package com.github.xandergos.terraindiffusionmc.mixin.compat;

import com.github.xandergos.terraindiffusionmc.continuity.SavedChunks;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Lets {@link SavedChunks} reach the region files C2ME really uses. */
@Pseudo
@Mixin(targets = "com.ishland.c2me.rewrites.chunkio.common.C2MEStorageThread", remap = false)
public abstract class C2meStorageThreadMixin implements SavedChunks.Holder {
    @Shadow(remap = false)
    @Final
    private RegionFileStorage storage;

    @Override
    public RegionFileStorage terrainDiffusion$regions() {
        return storage;
    }
}
