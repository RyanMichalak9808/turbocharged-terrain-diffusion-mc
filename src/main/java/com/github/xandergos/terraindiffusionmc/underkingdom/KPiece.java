package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The whole Underkingdom as one structure piece. It stores the measured cavern ({@link KModel}) and the seed; the city is a
 * deterministic function of those ({@link KGen}) and is built chunk by chunk from {@link KBuilt}.
 */
public class KPiece extends StructurePiece {
    private final KModel model;
    private final long seed;

    public KPiece(KModel model, long seed, int minY, int maxY) {
        super(KRegistry.PIECE, 0, boxOf(model, minY, maxY));
        this.model = model;
        this.seed = seed;
        this.setOrientation(null);
    }

    public KPiece(CompoundTag tag) {
        super(KRegistry.PIECE, tag);
        this.model = KModel.load(tag.getCompound("model").orElse(new CompoundTag()));
        this.seed = tag.getLongOr("seed", 0L);
        this.setOrientation(null);
    }

    static BoundingBox boxOf(KModel m, int minY, int maxY) {
        int r = Math.min(m.half - 2, m.cityRadius() + 14);
        return new BoundingBox(m.cx - r, minY, m.cz - r, m.cx + r, maxY, m.cz + r);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        CompoundTag m = new CompoundTag();
        model.save(m);
        tag.put("model", m);
        tag.putLong("seed", seed);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        KBuilt built;
        try {
            built = KBuilt.get(model, seed);
        } catch (Throwable t) {
            org.slf4j.LoggerFactory.getLogger("TTD-Underkingdom").warn("Underkingdom at {},{} could not be built: {}", model.cx, model.cz, t.toString());
            return;
        }
        KBuilt.ChunkData data = built.chunk(chunkPos.x(), chunkPos.z());
        if (data == null) return;
        int minX = chunkPos.getMinBlockX(), minZ = chunkPos.getMinBlockZ();
        int lo = level.getMinY() + 1, hi = level.getMaxY() - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        RandomSource rnd = RandomSource.create(seed ^ chunkPos.pack());
        BlockState[] cache = new BlockState[built.palette.length];
        for (int i = 0; i < data.pos().length; i++) {
            int code = data.pos()[i], val = data.val()[i];
            int x = minX + ((code >> 4) & 15), z = minZ + (code & 15), y = (code >> 8) - 2048;
            if (y < lo || y > hi) continue;
            int id = val & KCanvas.IDMASK;
            BlockState st = cache[id];
            if (st == null) st = cache[id] = id == 0 ? Blocks.AIR.defaultBlockState() : KBlocks.state(built.palette[id]);
            p.set(x, y, z);
            BlockState old = level.getBlockState(p);
            if (old.is(Blocks.BEDROCK)) continue;
            if ((val & KCanvas.SOFT) != 0 && !(old.isAir() || old.canBeReplaced() || !old.getFluidState().isEmpty())) continue;
            level.setBlock(p, st, 2);
            if ((val & KCanvas.DOWN) != 0) fillDown(level, p, st, lo);
            if (st.is(BlockTags.FENCES) || st.is(Blocks.IRON_BARS) || st.is(BlockTags.WALLS) || st.getBlock() instanceof StairBlock || st.is(Blocks.GLASS_PANE)) {
                level.getChunk(p).markPosForPostProcessing(p.immutable());
            }
            if (st.getBlock() instanceof ChestBlock) {
                RandomizableContainer.setBlockEntityLootTable(level, rnd, p.immutable(), rnd.nextInt(3) == 0
                        ? BuiltInLootTables.VILLAGE_TOOLSMITH : rnd.nextBoolean() ? BuiltInLootTables.VILLAGE_MASON : BuiltInLootTables.VILLAGE_PLAINS_HOUSE);
            }
        }
    }

    /** Continues {@code st} downward from {@code start} through loose ground (air, fluid, soil, plants) until real rock. */
    private static void fillDown(WorldGenLevel level, BlockPos start, BlockState st, int lo) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int y = start.getY() - 1, n = 0; y > lo && n < 90; y--, n++) {
            q.set(start.getX(), y, start.getZ());
            BlockState s = level.getBlockState(q);
            if (!loose(s)) break;
            level.setBlock(q, st, 2);
        }
    }

    static boolean loose(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced()) return true;
        return s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL) || s.is(BlockTags.DIRT) || s.is(Blocks.CLAY)
                || s.is(Blocks.MUD) || s.is(Blocks.PACKED_MUD) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)
                || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.SOUL_SAND) || s.is(Blocks.POINTED_DRIPSTONE);
    }
}
