package com.github.xandergos.terraindiffusionmc.mixin.compat;

import com.github.xandergos.terraindiffusionmc.compat.compass.BiomeSearch;
import com.github.xandergos.terraindiffusionmc.compat.compass.CompassItems;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Nature's Compass on a TTD world: its search worker hands the search to {@link BiomeSearch} and only
 * waits for the answer. The compass item, screen, costs and limits stay the mod's own.
 */
@Pseudo
@Mixin(targets = "com.chaosthedude.naturescompass.worker.BiomeSearchWorker", remap = false)
public abstract class NaturesCompassWorkerMixin {
    @Shadow private ServerLevel level;
    @Shadow private Identifier biomeId;
    @Shadow private BlockPos startPos;
    @Shadow private ItemStack stack;
    @Shadow private List<BlockPos> prevPos;
    @Shadow private int samples;
    @Shadow private int x;
    @Shadow private int z;
    @Shadow private boolean finished;
    @Shadow @Final private int maxRadius;

    @Shadow private void succeed() {
        throw new AssertionError();
    }

    @Shadow private void fail() {
        throw new AssertionError();
    }

    @Unique private BiomeSearch terrainDiffusion$search;

    @Inject(method = "doWork", at = @At("HEAD"), cancellable = true)
    private void terrainDiffusion$searchInBackground(CallbackInfoReturnable<Boolean> cir) {
        if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof TerrainDiffusionBiomeSource source)) return;
        // false = nothing more to do this tick; the worker stays queued until it is finished.
        cir.setReturnValue(false);
        if (finished) return;
        if (terrainDiffusion$search == null) {
            terrainDiffusion$search = new BiomeSearch(level, source, biomeId, startPos, maxRadius, prevPos);
            terrainDiffusion$search.start();
        }
        BiomeSearch search = terrainDiffusion$search;
        if (!search.done()) {
            CompassItems.showRadius(stack, "naturescompass", search.radius());
            return;
        }
        samples = search.samples();
        BlockPos found = search.result();
        if (found != null) {
            x = found.getX();
            z = found.getZ();
            prevPos.add(found);
            succeed();
        } else {
            x = startPos.getX() + search.radius();
            z = startPos.getZ();
            fail();
        }
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void terrainDiffusion$cancelSearch(CallbackInfo ci) {
        if (terrainDiffusion$search != null) terrainDiffusion$search.cancel();
    }
}
