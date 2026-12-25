package com.github.xandergos.terraindiffusionmc.mixin;

import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsExclusionFunction;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla turns every open space below y=-54 into lava (the global lava level, which in a vanilla
 * world is the bottom 10 blocks). Terrain Diffusion worlds reach down to y=-464, so the lava level
 * follows the world floor instead: 10 blocks above {@code min_y}, inside the solid floor buffer.
 * Only applies to noise settings that use the underlands aquifer exclusion.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class UnderlandsFluidMixin {
    @Inject(method = "createFluidPicker", at = @At("RETURN"), cancellable = true)
    private static void terrainDiffusion$lavaAtWorldFloor(NoiseGeneratorSettings settings, CallbackInfoReturnable<Aquifer.FluidPicker> cir) {
        boolean ours = settings.aquifers().map(c -> c.exclusion() instanceof UnderlandsExclusionFunction).orElse(false);
        if (!ours) return;
        Aquifer.FluidStatus sea = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
        // The lava status is built once per world layout, not per query: the picker runs per block in
        // chunks that keep the vanilla fill (3.16.12).
        java.util.concurrent.atomic.AtomicReference<Object[]> lava = new java.util.concurrent.atomic.AtomicReference<>();
        cir.setReturnValue((x, y, z) -> {
            UnderlandsLayout layout = UnderlandsLayout.current();
            Object[] cached = lava.getAcquire();
            if (cached == null || cached[0] != layout) {
                int level = layout.minY() + 10;
                cached = new Object[]{layout, level, new Aquifer.FluidStatus(level, Blocks.LAVA.defaultBlockState())};
                lava.setRelease(cached);
            }
            return y < (Integer) cached[1] ? (Aquifer.FluidStatus) cached[2] : sea;
        });
    }
}
