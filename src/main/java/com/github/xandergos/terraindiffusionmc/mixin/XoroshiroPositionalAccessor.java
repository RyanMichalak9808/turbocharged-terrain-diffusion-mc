package com.github.xandergos.terraindiffusionmc.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Seeds of a positional random factory, for {@link com.github.xandergos.terraindiffusionmc.world.GradientRandom}. */
@Mixin(targets = "net.minecraft.world.level.levelgen.XoroshiroRandomSource$XoroshiroPositionalRandomFactory")
public interface XoroshiroPositionalAccessor {
    @Accessor("seedLo")
    long ttd$seedLo();

    @Accessor("seedHi")
    long ttd$seedHi();
}
