package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * One place in every square of a grid, like the game's own spread, but where the land fits instead of anywhere at random.
 * It is still that kind of placement, so /locate and map mods search through it as usual.
 */
public class SPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<SPlacement> CODEC = MapCodec.unit(SPlacement::new);

    private static final StructurePlacementType<SPlacement> TYPE = () -> CODEC;

    static void register() {
        Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "level_ground"), TYPE);
    }

    public SPlacement() {
        super(SSites.CELL, SSites.CELL - 1, RandomSpreadType.LINEAR, 905173331);
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int sourceX, int sourceZ) {
        return SSites.startChunk(seed, Math.floorDiv(sourceX, SSites.CELL), Math.floorDiv(sourceZ, SSites.CELL));
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int sourceX, int sourceZ) {
        return SSites.mayStartIn(state.getLevelSeed(), sourceX, sourceZ);
    }

    @Override
    public StructurePlacementType<?> type() {
        return TYPE;
    }
}
