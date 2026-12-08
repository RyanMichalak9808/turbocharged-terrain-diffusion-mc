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
        sweepFluids(level, chunkPos, lo, hi);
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
                String ps = built.palette[id];
                // chest string variants set by the builders: "...type=single" alone = palace treasury,
                // "waterlogged=false,type=single" = wall tower guard chest, "type=single,waterlogged=false" = house
                var table = !ps.contains("waterlogged") ? palaceLoot(rnd)
                        : ps.contains("waterlogged=false,type") ? towerLoot(rnd) : houseLoot(rnd);
                RandomizableContainer.setBlockEntityLootTable(level, rnd, p.immutable(), table);
            } else if (st.getBlock() instanceof net.minecraft.world.level.block.BarrelBlock) {
                RandomizableContainer.setBlockEntityLootTable(level, rnd, p.immutable(),
                        rnd.nextInt(3) == 0 ? BuiltInLootTables.SIMPLE_DUNGEON : rnd.nextBoolean() ? BuiltInLootTables.VILLAGE_BUTCHER : BuiltInLootTables.VILLAGE_TANNERY);
            }
        }
    }

    /** Palace treasury: the best tables in the game, a few of them end-game grade. */
    private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> palaceLoot(RandomSource rnd) {
        int r = rnd.nextInt(14);
        if (r < 3) return BuiltInLootTables.BASTION_TREASURE;
        if (r < 5) return BuiltInLootTables.END_CITY_TREASURE;
        if (r < 8) return BuiltInLootTables.ANCIENT_CITY;
        if (r < 10) return BuiltInLootTables.WOODLAND_MANSION;
        if (r < 12) return BuiltInLootTables.BASTION_OTHER;
        if (r < 13) return BuiltInLootTables.STRONGHOLD_LIBRARY;
        return BuiltInLootTables.DESERT_PYRAMID;
    }

    /** Wall tower guard chests: weapons and armor. */
    private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> towerLoot(RandomSource rnd) {
        int r = rnd.nextInt(8);
        if (r < 2) return BuiltInLootTables.VILLAGE_WEAPONSMITH;
        if (r < 4) return BuiltInLootTables.VILLAGE_ARMORER;
        if (r < 7) return BuiltInLootTables.BASTION_OTHER;
        return BuiltInLootTables.BASTION_TREASURE;
    }

    /** Houses: village trade goods with a good chance of dungeon, mineshaft or bastion grade finds. */
    private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> houseLoot(RandomSource rnd) {
        int r = rnd.nextInt(12);
        if (r == 0) return BuiltInLootTables.ANCIENT_CITY;
        if (r == 1) return BuiltInLootTables.BASTION_OTHER;
        if (r == 2) return BuiltInLootTables.WOODLAND_MANSION;
        if (r < 5) return BuiltInLootTables.SIMPLE_DUNGEON;
        if (r < 7) return BuiltInLootTables.ABANDONED_MINESHAFT;
        if (r < 9) return BuiltInLootTables.VILLAGE_TOOLSMITH;
        if (r < 10) return BuiltInLootTables.VILLAGE_MASON;
        if (r < 11) return BuiltInLootTables.VILLAGE_WEAPONSMITH;
        return BuiltInLootTables.VILLAGE_PLAINS_HOUSE;
    }

    /**
     * The cavern's own lava and water falls and pools would pour over the city: inside its footprint every natural fluid is
     * cleared (the city's own canals and farms are placed afterwards) and a fluid just under the roof is sealed with rock.
     */
    private void sweepFluids(WorldGenLevel level, ChunkPos chunkPos, int lo, int hi) {
        int r = model.cityRadius() + 8;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        BlockState rock = Blocks.DEEPSLATE.defaultBlockState();
        for (int x = chunkPos.getMinBlockX(); x <= chunkPos.getMaxBlockX(); x++) {
            for (int z = chunkPos.getMinBlockZ(); z <= chunkPos.getMaxBlockZ(); z++) {
                int dx = x - model.cx, dz = z - model.cz;
                if (dx * dx + dz * dz > r * r) continue;
                int ceil = model.ceilY(x, z);
                if (ceil == Integer.MAX_VALUE) continue;
                int top = Math.min(hi, model.f + 140);
                // 3.16.4: water standing on the sea floor (or lava on the surface) is not cave fluid. Sealing it with
                // deepslate left a solid disc on the sea floor of a city under deep ocean. Only fluid below the surface goes.
                top = Math.min(top, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1);
                for (int y = Math.max(lo, model.f + 1); y <= top; y++) {
                    q.set(x, y, z);
                    BlockState st = level.getBlockState(q);
                    if (st.getFluidState().isEmpty()) continue;
                    level.setBlock(q, y >= ceil ? rock : Blocks.AIR.defaultBlockState(), 2);
                }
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
