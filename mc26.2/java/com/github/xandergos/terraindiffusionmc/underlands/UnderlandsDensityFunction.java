package com.github.xandergos.terraindiffusionmc.underlands;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.List;

/**
 * {@code terrain-diffusion-mc:underlands}: one output channel of the underlands field
 * ({@code cave}, {@code lode}, {@code lode_kind} or {@code river}).
 *
 * <p>Meant to be wrapped in {@code minecraft:interpolated} (cell 4x8x4) so the field is read only at
 * cell corners. The first corner asked for computes the chunk's whole corner grid in one batch
 * ({@link UnderlandsFields#valueAt}), the rest are lookups.</p>
 */
public record UnderlandsDensityFunction(int channel) implements DensityFunction.SimpleFunction {
    private static final List<String> NAMES = List.of("cave", "lode", "lode_kind", "river");

    public static final MapCodec<UnderlandsDensityFunction> CODEC = Codec.STRING
            .comapFlatMap(name -> {
                int i = NAMES.indexOf(name);
                return i < 0 ? com.mojang.serialization.DataResult.error(() -> "unknown underlands channel " + name)
                        : com.mojang.serialization.DataResult.success(new UnderlandsDensityFunction(i));
            }, f -> NAMES.get(f.channel()))
            .fieldOf("channel");
    private static final KeyDispatchDataCodec<UnderlandsDensityFunction> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

    @Override
    public double compute(FunctionContext context) {
        return UnderlandsFields.valueAt(channel, context.blockX(), context.blockY(), context.blockZ());
    }

    @Override
    public double minValue() {
        return -1.5;
    }

    @Override
    public double maxValue() {
        return 1.5;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KEY_CODEC;
    }
}
