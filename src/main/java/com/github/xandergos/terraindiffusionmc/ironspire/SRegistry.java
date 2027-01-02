package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Registers Ironspire: its structures, pieces and placement. */
public final class SRegistry {
    public static StructureType<SStructure> TYPE;
    public static StructureType<STiles> TILES;
    public static StructurePieceType PIECE;
    public static StructurePieceType MARK;

    private SRegistry() {
    }

    public static void register() {
        TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "ironspire"), () -> SStructure.CODEC);
        TILES = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "ironspire_grounds"), () -> STiles.CODEC);
        PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "ironspire_grounds_v2"), (StructurePieceType.ContextlessType) SPiece::new);
        MARK = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "ironspire_v2"), (StructurePieceType.ContextlessType) SMark::new);
        SPlacement.register();
        SSites.register();
        SKeys.register();
        SWar.register();
        SSorcerer.register();
    }
}
