package com.github.xandergos.terraindiffusionmc.pass;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Registers the mountain pass gatehouse structure type and its piece. */
public final class PassRegistry {
    public static StructureType<PassStructure> STRUCTURE_TYPE;
    public static StructurePieceType PIECE;

    private PassRegistry() {
    }

    public static void register() {
        STRUCTURE_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "pass_gatehouse"), () -> PassStructure.CODEC);
        PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "pass_gatehouse"),
                (StructurePieceType.ContextlessType) PassPiece::new);
    }
}
