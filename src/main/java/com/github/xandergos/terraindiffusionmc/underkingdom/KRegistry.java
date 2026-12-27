package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Registers the Underkingdom structure type and its piece. */
public final class KRegistry {
    public static StructureType<KStructure> STRUCTURE_TYPE;
    public static StructurePieceType PIECE;

    private KRegistry() {
    }

    public static void register() {
        STRUCTURE_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom"), () -> KStructure.CODEC);
        PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom"),
                (StructurePieceType.ContextlessType) KPiece::new);
        KVault.register();
    }
}
