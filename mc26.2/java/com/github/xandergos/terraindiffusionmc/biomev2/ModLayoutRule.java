package com.github.xandergos.terraindiffusionmc.biomev2;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * {@code terrain-diffusion-mc:mod_layout}: runs {@code then_run} only in worlds where the biome mods place the biomes
 * ({@link ModLayout}). This is the 26.2 version; {@code src/main/java} holds the 26.3 one.
 */
public record ModLayoutRule(SurfaceRules.RuleSource thenRun) implements SurfaceRules.RuleSource {
    public static final MapCodec<ModLayoutRule> CODEC = SurfaceRules.RuleSource.CODEC.fieldOf("then_run").xmap(ModLayoutRule::new, ModLayoutRule::thenRun);

    @Override
    public MapCodec<? extends SurfaceRules.RuleSource> codec() {
        return CODEC;
    }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
        return ModLayout.active() ? thenRun.apply(context) : (x, y, z) -> null;
    }
}
