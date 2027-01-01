package com.github.xandergos.terraindiffusionmc.compat.mc;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.biomev2.ModLayoutRule;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsDensityFunction;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsExclusionFunction;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsFields;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsMaterialRule;
import com.github.xandergos.terraindiffusionmc.world.NoiseCavesFlagDensityFunction;
import com.github.xandergos.terraindiffusionmc.world.OverworldSurfaceRule;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionDensityFunction;
import com.github.xandergos.terraindiffusionmc.world.TerrainSurfaceLevelFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.List;

/**
 * The small calls that differ between Minecraft 26.3 and 26.2. This is the 26.2 version; {@code src/main/java} holds the 26.3 one, with the same methods.
 */
public final class McCompat {
    private static final TagKey<Block> SAPLINGS = tag("saplings");
    private static final List<TagKey<Block>> ORES = List.of(tag("copper_ores"), tag("gold_ores"), tag("iron_ores"), tag("coal_ores"),
            tag("diamond_ores"), tag("emerald_ores"), tag("lapis_ores"), tag("redstone_ores"));

    private McCompat() {
    }

    /** Density functions and surface rules the shipped noise settings use. */
    public static void registerWorldgenTypes() {
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "terrain_diffusion"), TerrainDiffusionDensityFunction.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "surface_level"), TerrainSurfaceLevelFunction.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "noise_caves_enabled"), NoiseCavesFlagDensityFunction.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underlands"), UnderlandsDensityFunction.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underlands_exclusion"), UnderlandsExclusionFunction.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underlands"), UnderlandsMaterialRule.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "mod_layout"), ModLayoutRule.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "overworld_surface"), OverworldSurfaceRule.CODEC);
    }

    /** Called when the overworld (or its config) loads, before the cave field is configured. */
    public static void beforeUnderlands(ServerLevel world) {
        // The noise settings span y -464..2031; a world uses the part inside its own height.
        int minY = Math.max(world.getMinY(), -464), top = Math.min(world.getMaxY() + 1, 2032);
        UnderlandsFields.setWorldHeight(minY, top - minY);
    }

    public static List<StructureStart> structureStarts(StructureManager structures, ChunkPos pos) {
        return structures.startsForStructure(pos, s -> true);
    }

    /** For rules of play only. Never waits for a chunk: one that is not there yet holds nobody. */
    public static StructureStart structureWithPieceAt(StructureManager structures, BlockPos pos, Structure structure) {
        if (!((com.github.xandergos.terraindiffusionmc.mixin.StructureManagerAccessor) structures).terrainDiffusion$level().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return null;
        return structures.getStructureWithPieceAt(pos, structure);
    }

    /** Places a feature the way natural decoration does: only where the biome lists it. */
    public static void placeWithBiomeCheck(PlacedFeature feature, WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos pos) {
        feature.placeWithBiomeCheck(level, generator, random, pos);
    }

    public static boolean isSapling(BlockState state) {
        return state.is(SAPLINGS);
    }

    /** Sends the new speed of an entity to the clients, its own player included. */
    public static void sendSpeed(Entity entity) {
        entity.hurtMarked = true;
    }

    /** Ends the short time after a hit in which nothing else hurts a creature. */
    public static void endInvulnerableTime(Entity entity) {
        entity.invulnerableTime = 0;
    }

    /** Makes an entity that only creative players and commands can hurt. */
    public static void neverHurt(Entity entity) {
        entity.setInvulnerable(true);
    }

    /** Any overworld or Nether ore. */
    public static boolean isOre(BlockState state) {
        for (TagKey<Block> t : ORES) {
            if (state.is(t)) return true;
        }
        return state.is(Blocks.NETHER_QUARTZ_ORE);
    }

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace(path));
    }
}
