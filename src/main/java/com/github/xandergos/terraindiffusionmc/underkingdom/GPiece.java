package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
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

/** One 8 by 8 chunk tile of a Great Kingdom. It only stores the numbers the plan is made from. */
public class GPiece extends StructurePiece implements com.github.xandergos.terraindiffusionmc.continuity.BegunKingdom.Tile {
    private final GPlan plan;

    GPiece(GPlan plan, BoundingBox box) {
        super(KRegistry.GROUNDS_PIECE, 0, box);
        this.plan = GGround.shared(plan);
        this.setOrientation(null);
    }

    public GPiece(CompoundTag tag) {
        super(KRegistry.GROUNDS_PIECE, tag);
        this.plan = GGround.shared(GPlan.load(tag, TerrainColumns::surfaceY));
        this.setOrientation(null);
    }

    @Override
    public GPlan kingdom() {
        return plan;
    }

    GPlan plan() {
        return plan;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        plan.save(tag);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        // the city's own piece builds the chunks it covers, so the two never depend on the order they run in
        if (KPiece.covers(plan, chunkPos)) return;
        GGround.place(level, chunkPos, plan);
        KSculk.clear(level, chunkPos);
    }
}
