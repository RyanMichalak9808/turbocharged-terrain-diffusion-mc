package com.github.xandergos.terraindiffusionmc.mixin.compat;

import com.github.xandergos.terraindiffusionmc.compat.compass.CompassItems;
import com.github.xandergos.terraindiffusionmc.compat.compass.StructureSearch;
import com.github.xandergos.terraindiffusionmc.compat.compass.StructureWorkerStep;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Explorer's Compass on a TTD world: the shared part of its three search workers hands the search to
 * {@link StructureSearch}. {@code ExplorersCompassWorkerMixin} calls {@link #terrainDiffusion$step()}
 * from each worker's {@code doWork}.
 */
@Pseudo
@Mixin(targets = "com.chaosthedude.explorerscompass.worker.StructureSearchWorker", remap = false)
public abstract class ExplorersCompassBaseMixin implements StructureWorkerStep {
    @Shadow protected ServerLevel level;
    @Shadow protected ItemStack stack;
    @Shadow protected BlockPos startPos;
    @Shadow protected BlockPos currentPos;
    @Shadow protected StructurePlacement placement;
    @Shadow protected List<Structure> structureSet;
    @Shadow protected int samples;
    @Shadow protected boolean finished;
    @Shadow protected List<BlockPos> prevPos;

    @Shadow protected abstract Pair<BlockPos, Structure> getStructureGeneratingAt(ChunkPos chunkPos);

    @Shadow protected abstract void succeed(BlockPos pos, Structure structure);

    @Shadow protected abstract void fail();

    @Shadow public abstract boolean shouldIgnore(BlockPos pos);

    @Unique private StructureSearch terrainDiffusion$search;

    @Override
    public boolean terrainDiffusion$step() {
        if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof TerrainDiffusionBiomeSource)) return false;
        if (finished) return true;
        if (terrainDiffusion$search == null) {
            terrainDiffusion$search = new StructureSearch(level, placement, structureSet, startPos,
                    CompassItems.explorersLimit("maxRadius", 10000), CompassItems.explorersLimit("maxSamples", 100000), prevPos);
            terrainDiffusion$search.start();
        }
        StructureSearch search = terrainDiffusion$search;
        if (!search.done()) {
            CompassItems.showRadius(stack, "explorerscompass", search.radius());
            return true;
        }
        samples = search.samples();
        ChunkPos chunk = search.result();
        if (chunk == null) {
            currentPos = new BlockPos(startPos.getX() + search.radius(), 0, startPos.getZ());
            fail();
            return true;
        }
        // The mod's own check has the last word: another structure of the same set may have won this chunk.
        Pair<BlockPos, Structure> pair = getStructureGeneratingAt(chunk);
        if (pair == null || shouldIgnore(pair.getFirst())) {
            search.start();
            return true;
        }
        currentPos = pair.getFirst();
        prevPos.add(pair.getFirst());
        succeed(pair.getFirst(), pair.getSecond());
        return true;
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void terrainDiffusion$cancelSearch(CallbackInfo ci) {
        if (terrainDiffusion$search != null) terrainDiffusion$search.cancel();
    }
}
