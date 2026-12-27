package com.github.xandergos.terraindiffusionmc.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * {@code terrain-diffusion-mc:overworld_surface}: whatever surface rule {@code minecraft:overworld} has
 * in this datapack stack, so a biome mod that ships its own (Terralith) dresses its biomes here too.
 * Minecraft 26.3 can reference surface rules by name; in 26.2 they only exist inside noise settings.
 */
public record OverworldSurfaceRule(Holder.Reference<NoiseGeneratorSettings> overworld) implements SurfaceRules.RuleSource {
    public static final MapCodec<OverworldSurfaceRule> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            RegistryOps.<NoiseGeneratorSettings, OverworldSurfaceRule>retrieveElement(NoiseGeneratorSettings.OVERWORLD)
    ).apply(i, OverworldSurfaceRule::new));

    @Override
    public MapCodec<? extends SurfaceRules.RuleSource> codec() {
        return CODEC;
    }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
        return overworld.value().surfaceRule().apply(context);
    }
}
