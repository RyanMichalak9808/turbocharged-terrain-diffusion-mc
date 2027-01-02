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
public class SPiece extends StructurePiece {
    private final SPlan plan;

    SPiece(SPlan plan, BoundingBox box) {
        super(SRegistry.PIECE, 0, box);
        this.plan = plan;
        this.setOrientation(null);
    }

    public SPiece(CompoundTag tag) {
        super(SRegistry.PIECE, tag);
        this.plan = SPlan.load(tag);
        this.setOrientation(null);
    }

    SPlan plan() {
        return plan;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        plan.save(tag);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        if (plan.old()) SGroundV1.place(level, chunkPos, plan.v1());
        else SGround.place(level, chunkPos, plan);
    }
}
