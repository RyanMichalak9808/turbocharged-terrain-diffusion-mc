package com.github.xandergos.terraindiffusionmc.world;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code terrain-diffusion-mc:noise_caves_enabled}: 1.0 when noise caves are on, 0.0 when they are off.
 * The shipped {@code cave_density} function tests it before evaluating the cave noises, so turning
 * caves off in the properties costs nothing per block.
 *
 * <p>Ported from Terrain Diffusion Plus (derekvawdrey/terrain-diffusion-plus, MIT) to the 26.2
 * density function API.</p>
 */
public final class NoiseCavesFlagDensityFunction implements DensityFunction.SimpleFunction {
    public static final NoiseCavesFlagDensityFunction INSTANCE = new NoiseCavesFlagDensityFunction();
    public static final MapCodec<NoiseCavesFlagDensityFunction> CODEC = MapCodec.unit(INSTANCE);
    private static final KeyDispatchDataCodec<NoiseCavesFlagDensityFunction> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

    private NoiseCavesFlagDensityFunction() {
    }

    private static float value() {
        return TerrainDiffusionConfig.noiseCavesEnabled() ? 1.0f : 0.0f;
    }

    @Override
    public double compute(FunctionContext context) {
        return value();
    }

    @Override
    public double minValue() {
        return 0.0;
    }

    @Override
    public double maxValue() {
        return 1.0;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KEY_CODEC;
    }
}
