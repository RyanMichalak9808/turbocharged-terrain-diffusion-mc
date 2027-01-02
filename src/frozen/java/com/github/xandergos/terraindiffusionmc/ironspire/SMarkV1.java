package com.github.xandergos.terraindiffusionmc.ironspire;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Marks the tower, so that /locate and map mods find it. The tiles build it. */
public class SMarkV1 extends StructurePiece {
    SMarkV1(SPlanV1 p) {
        super(SRegistryV1.MARK, 0, new BoundingBox(p.cx - 20, p.G, p.cz - 20, p.cx + 20, p.G + SPlanV1.TOP, p.cz + 20));
        this.setOrientation(null);
    }

    public SMarkV1(CompoundTag tag) {
        super(SRegistryV1.MARK, tag);
        this.setOrientation(null);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
    }
}
