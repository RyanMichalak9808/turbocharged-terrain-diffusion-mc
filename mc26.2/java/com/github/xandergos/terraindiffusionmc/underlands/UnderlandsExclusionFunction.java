package com.github.xandergos.terraindiffusionmc.underlands;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * {@code terrain-diffusion-mc:underlands_exclusion}: the aquifer exclusion. Positive (no aquifer
 * flooding) from the bottom of the world up to 24 blocks above the underlands ceiling, otherwise
 * vanilla's constant -0.225.
 *
 * <p>Minecraft 26.2 has no separate exclusion slot: its aquifer skips flooding where the noise
 * router's {@code erosion} is below -0.225 and its {@code depth} is above 0.9 (the deep dark test).
 * The shipped noise settings therefore use a constant erosion of -1 and this function as depth.
 *
 * <p>Without it, the aquifer would fill parts of a 300-block cavern with stacked 40-block cells of
 * water and lava held up by floating barrier walls, and everything below y=-54 that floods would be
 * lava. The underlands get their lava from the rivers and falls of the material rule instead.</p>
 */
public final class UnderlandsExclusionFunction implements DensityFunction.SimpleFunction {
    public static final UnderlandsExclusionFunction INSTANCE = new UnderlandsExclusionFunction();
    public static final MapCodec<UnderlandsExclusionFunction> CODEC = MapCodec.unit(INSTANCE);
    private static final KeyDispatchDataCodec<UnderlandsExclusionFunction> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

    private static final float VANILLA = -0.225f;

    private UnderlandsExclusionFunction() {
    }

    static float value(int blockY) {
        return blockY < UnderlandsLayout.current().topY() + 24 ? 1.0f : VANILLA;
    }

    @Override
    public double compute(FunctionContext context) {
        return value(context.blockY());
    }

    @Override
    public double minValue() {
        return VANILLA;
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
