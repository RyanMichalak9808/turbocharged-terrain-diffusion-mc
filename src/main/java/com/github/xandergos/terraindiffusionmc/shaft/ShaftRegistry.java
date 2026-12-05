package com.github.xandergos.terraindiffusionmc.shaft;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Registers the mineshaft tower structure type and its two pieces. */
public final class ShaftRegistry {
    public static final Identifier TOWER_ID = Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "mineshaft_tower");
    public static StructureType<ShaftTowerStructure> STRUCTURE_TYPE;
    public static StructurePieceType TOWER_PIECE;
    public static StructurePieceType INCLINE_PIECE;

    private ShaftRegistry() {
    }

    public static void register() {
        STRUCTURE_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, TOWER_ID, () -> ShaftTowerStructure.CODEC);
        TOWER_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "mineshaft_tower_core"),
                (StructurePieceType.ContextlessType) ShaftTowerPiece::new);
        INCLINE_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "mineshaft_tower_incline"),
                (StructurePieceType.ContextlessType) ShaftInclinePiece::new);
        ShaftEncounters.register();
        ShaftCommands.register();
    }
}
