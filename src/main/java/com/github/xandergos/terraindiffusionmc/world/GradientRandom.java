package com.github.xandergos.terraindiffusionmc.world;

import com.github.xandergos.terraindiffusionmc.mixin.XoroshiroPositionalAccessor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

/**
 * The first {@code nextFloat()} of {@code factory.at(x, y, z)} without making the random source. Vanilla's vertical
 * gradients (bedrock, deepslate) make three objects per block for that one number, which was the largest single source of
 * throwaway memory in the material pass.
 */
public final class GradientRandom {
    private GradientRandom() {
    }

    /** Whether {@link #firstFloat} can stand in for this factory. */
    public static boolean supports(PositionalRandomFactory factory) {
        return factory instanceof XoroshiroPositionalAccessor;
    }

    public static float firstFloat(PositionalRandomFactory factory, int x, int y, int z) {
        XoroshiroPositionalAccessor f = (XoroshiroPositionalAccessor) factory;
        return firstFloat(Mth.getSeed(x, y, z) ^ f.ttd$seedLo(), f.ttd$seedHi());
    }

    /** Xoroshiro128++ seeded with (lo, hi): the top 24 bits of its first output, as {@code XoroshiroRandomSource.nextFloat} does. */
    static float firstFloat(long lo, long hi) {
        if ((lo | hi) == 0L) {
            lo = -7046029254386353131L;
            hi = 7640891576956012809L;
        }
        long first = Long.rotateLeft(lo + hi, 17) + lo;
        return (first >>> 40) * 5.9604645E-8F;
    }
}
