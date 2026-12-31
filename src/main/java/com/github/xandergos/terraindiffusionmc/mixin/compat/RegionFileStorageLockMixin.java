package com.github.xandergos.terraindiffusionmc.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Minecraft only ever touches its list of open region files from one thread. {@code SavedChunks} reads from others, so the
 * list is locked; the files themselves already are. Left out with Intercooler, which has its own locks (see {@link CompatMixinPlugin}).
 */
@Mixin(RegionFileStorage.class)
public abstract class RegionFileStorageLockMixin {
    @WrapMethod(method = "getRegionFile")
    private RegionFile terrainDiffusion$oneAtATime(ChunkPos pos, boolean create, Operation<RegionFile> original) {
        synchronized (this) {
            return original.call(pos, create);
        }
    }

    @WrapMethod(method = "flush")
    private void terrainDiffusion$flushAlone(Operation<Void> original) {
        synchronized (this) {
            original.call();
        }
    }

    @WrapMethod(method = "close")
    private void terrainDiffusion$closeAlone(Operation<Void> original) {
        synchronized (this) {
            original.call();
        }
    }
}
