package com.github.xandergos.terraindiffusionmc.biomev2;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;

/**
 * {@code terrain-diffusion-mc:mod_layout}: runs {@code then_run} only in worlds where the biome mods place the biomes
 * ({@link ModLayout}). TTD's zones paint their own rock on badlands; without zones the full Overworld ground (terracotta
 * bands) has to come from the Overworld's own rule.
 */
public record ModLayoutRule(MaterialRule thenRun) implements MaterialRule {
    public static final MapCodec<ModLayoutRule> CODEC = MaterialRule.CODEC.fieldOf("then_run").xmap(ModLayoutRule::new, ModLayoutRule::thenRun);

    @Override
    public MapCodec<? extends MaterialRule> codec() {
        return CODEC;
    }

    @Override
    public RuleEvaluator compile(MaterialRuleContext context) {
        return ModLayout.active() ? thenRun.compile(context) : (x, y, z) -> null;
    }
}
