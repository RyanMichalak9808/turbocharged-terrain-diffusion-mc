package com.github.xandergos.terraindiffusionmc.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code terrain-diffusion-mc:surface_level}: the generated surface Y of each column (no Y dependence).
 * Used as the noise router's {@code preliminary_surface_level}, which aquifers, surface rules and
 * structure height checks read.
 */
public final class TerrainSurfaceLevelFunction implements DensityFunction.SimpleFunction {
    public static final TerrainSurfaceLevelFunction INSTANCE = new TerrainSurfaceLevelFunction();
    public static final MapCodec<TerrainSurfaceLevelFunction> CODEC = MapCodec.unit(INSTANCE);
    private static final KeyDispatchDataCodec<TerrainSurfaceLevelFunction> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

    private TerrainSurfaceLevelFunction() {
    }

    @Override
    public double compute(FunctionContext context) {
        return TerrainColumns.surfaceY(context.blockX(), context.blockZ());
    }

    @Override
    public double minValue() {
        return TerrainColumns.MIN_SURFACE_Y;
    }

    @Override
    public double maxValue() {
        return TerrainColumns.MAX_SURFACE_Y;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KEY_CODEC;
    }
}
