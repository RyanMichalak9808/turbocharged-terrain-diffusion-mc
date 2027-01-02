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

/** One 8 by 8 chunk tile of an Ironspire. It stores only the numbers the plan is made from. */
public class SPieceV1 extends StructurePiece {
    private final SPlanV1 plan;

    SPieceV1(SPlanV1 plan, BoundingBox box) {
        super(SRegistryV1.PIECE, 0, box);
        this.plan = plan;
        this.setOrientation(null);
    }

    public SPieceV1(CompoundTag tag) {
        super(SRegistryV1.PIECE, tag);
        this.plan = SPlanV1.load(tag);
        this.setOrientation(null);
    }

    SPlanV1 plan() {
        return plan;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        plan.save(tag);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        SGroundV1.place(level, chunkPos, plan);
    }
}
