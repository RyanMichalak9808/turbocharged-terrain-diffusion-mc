package com.github.xandergos.terraindiffusionmc.ocean.harbor;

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

import java.util.Comparator;
import java.util.List;

/**
 * The whole harbor as one structure piece: its plan ({@link HarborElement}s) is saved with it,
 * and each chunk builds only its own columns of every element ({@link HarborBuilder}). Every
 * block comes from code (no template files), so nothing needs a client mod.
 */
public class HarborPiece extends StructurePiece {
    private final int kind;
    private final int[] plan;
    private final long seed;
    private List<HarborElement> elements;

    public HarborPiece(HarborPlanner.Kind kind, List<HarborElement> elements, long seed, int minY, int maxY) {
        super(HarborRegistry.PIECE, 0, HarborElement.bounds(elements, minY, maxY));
        this.kind = kind.ordinal();
        this.elements = sorted(elements);
        this.plan = HarborElement.encode(this.elements);
        this.seed = seed;
        this.setOrientation(null);
    }

    public HarborPiece(CompoundTag tag) {
        super(HarborRegistry.PIECE, tag);
        this.kind = tag.getIntOr("kind", 0);
        this.plan = tag.getIntArray("plan").orElse(new int[0]);
        this.seed = tag.getLongOr("seed", 0L);
        this.elements = HarborElement.decode(plan);
        this.setOrientation(null);
    }

    static List<HarborElement> sorted(List<HarborElement> els) {
        return els.stream().sorted(Comparator.comparingInt(HarborElement::order)).toList();
    }

    public HarborPlanner.Kind kind() {
        return HarborPlanner.Kind.values()[Math.max(0, Math.min(1, kind))];
    }

    public List<HarborElement> elements() {
        return elements;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("kind", kind);
        tag.putIntArray("plan", plan);
        tag.putLong("seed", seed);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        HarborBuilder b = new HarborBuilder(level, chunkBB, seed ^ chunkPos.pack(), kind() == HarborPlanner.Kind.CITADEL);
        for (HarborElement e : elements) {
            int[] box = e.box();
            if (box[2] < chunkBB.minX() || box[0] > chunkBB.maxX() || box[3] < chunkBB.minZ() || box[1] > chunkBB.maxZ()) continue;
            b.build(e);
        }
        b.finish();
    }
}
