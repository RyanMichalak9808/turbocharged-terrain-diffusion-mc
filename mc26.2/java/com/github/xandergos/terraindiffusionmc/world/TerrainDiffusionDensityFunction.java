package com.github.xandergos.terraindiffusionmc.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code terrain-diffusion-mc:terrain_diffusion}: terrain density from the generated heightmap,
 * positive (solid) below the surface and negative (air) above it.
 *
 * <p>The value is a signed distance to the surface in units of {@value #SURFACE_FALLOFF_BLOCKS}
 * blocks, clamped to [-1, 1] (as in Terrain Diffusion Plus by Derek Vawdrey, MIT). That puts it on
 * the same scale as vanilla's terrain density, so vanilla's noise caves can be combined with it the
 * way the overworld does, and the beardifier can fill small gaps under structures.
 *
 * <p>Only chunks that keep vanilla's noise fill evaluate this; {@code TurbineV3} fills the rest.
 */
public final class TerrainDiffusionDensityFunction implements DensityFunction.SimpleFunction {
    public static final TerrainDiffusionDensityFunction INSTANCE = new TerrainDiffusionDensityFunction();
    public static final MapCodec<TerrainDiffusionDensityFunction> CODEC = MapCodec.unit(INSTANCE);
    private static final KeyDispatchDataCodec<TerrainDiffusionDensityFunction> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

    /** Distance over which the density ramps from 0 at the surface to +/-1. */
    public static final float SURFACE_FALLOFF_BLOCKS = 16.0f;

    private TerrainDiffusionDensityFunction() {
    }

    static float density(int surfaceY, int y) {
        float d = (surfaceY - y - 0.5f) / SURFACE_FALLOFF_BLOCKS;
        return d < -1.0f ? -1.0f : (d > 1.0f ? 1.0f : d);
    }

    /** One tile cursor per thread: Minecraft 26.2 asks for one block at a time, mostly walking through a chunk. */
    private static final ThreadLocal<CachedColumns> COLUMN = ThreadLocal.withInitial(CachedColumns::new);

    @Override
    public double compute(FunctionContext context) {
        return density(COLUMN.get().surfaceY(context.blockX(), context.blockZ()), context.blockY());
    }

    @Override
    public double minValue() {
        return -1.0;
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
