package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** The pieces of the ironspire as released before e6a71daab was changed; written by tools/freeze-structure.py. */
public final class SRegistryV1 {
    static StructurePieceType PIECE;
    static StructurePieceType MARK;

    private SRegistryV1() {
    }

    public static void register() {
        PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "ironspire_grounds"), (StructurePieceType.ContextlessType) SPieceV1::new);
        MARK = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "ironspire"), (StructurePieceType.ContextlessType) SMarkV1::new);
    }
}
