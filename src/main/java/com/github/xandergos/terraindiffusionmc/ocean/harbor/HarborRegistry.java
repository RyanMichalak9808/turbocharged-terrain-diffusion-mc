package com.github.xandergos.terraindiffusionmc.ocean.harbor;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Registers the harbor structure type (Bastion Harbor and Sea-Gate Citadel) and its piece. */
public final class HarborRegistry {
    public static StructureType<HarborStructure> STRUCTURE_TYPE;
    public static StructurePieceType PIECE;

    private HarborRegistry() {
    }

    public static void register() {
        STRUCTURE_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "harbor"), () -> HarborStructure.CODEC);
        PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "harbor"),
                (StructurePieceType.ContextlessType) HarborPiece::new);
    }
}
