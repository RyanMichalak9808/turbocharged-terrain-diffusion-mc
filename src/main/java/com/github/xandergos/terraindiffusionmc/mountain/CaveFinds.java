package com.github.xandergos.terraindiffusionmc.mountain;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Small finds on the cave floors inside mountains: an old mining camp, a half-buried fossil, or the
 * last stop of a lost explorer. Each fits within 7 blocks of its centre, follows the uneven floor, and
 * is built from blocks every client knows.
 */
public final class CaveFinds {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("TTD-Mountain");
    /** Chance per mountain chunk at {@code caves.small_finds = 1}; many of these find no floor. */
    static final double CHANCE = 0.05;
    /** Half the size of the floor patch a find needs. */
    private static final int HALF = 4;

    private static final ResourceKey<LootTable> MINER = loot("miner"), EXPLORER = loot("explorer"), FOSSIL_DIG = loot("fossil_dig");

    private static final BlockState FENCE = Blocks.SPRUCE_FENCE.defaultBlockState();
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
    private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();

    private static final String[][] NOTES = {
            {"Day 9", "The way back", "fell in.", "Going deeper."},
            {"Heard water", "to the east.", "Resting first.", ""},
            {"If you find this", "take the chest.", "I won't need", "it any more."},
            {"Lantern oil", "is almost out.", "Something is", "in the dark."},
            {"It glows down", "here. Purple.", "Nobody will", "believe me."},
            {"Do not dig", "straight down.", "", "I mean it."}};

    private CaveFinds() {
    }

    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("terrain-diffusion-mc", "mountain/" + name));
    }

    /** The floor under a find: a level per cell of the patch around the centre, in the find's own axes. */
    private record Site(WorldGenLevel level, RandomSource random, int x, int y, int z, Direction forward, int[][] floor) {
        BlockPos at(int f, int s, int up) {
            Direction side = forward.getClockWise();
            int base = Math.abs(f) <= HALF && Math.abs(s) <= HALF ? floor[f + HALF][s + HALF] : Integer.MIN_VALUE;
            if (base == Integer.MIN_VALUE) return null;
            return new BlockPos(x + forward.getStepX() * f + side.getStepX() * s, base + up, z + forward.getStepZ() * f + side.getStepZ() * s);
        }

        /** Places a block {@code up} blocks above the floor of a cell (1 = standing on it) if there is room. */
        boolean put(int f, int s, int up, BlockState state) {
            BlockPos p = at(f, s, up);
            if (p == null) return false;
            BlockState old = level.getBlockState(p);
            if (up > 0 && !old.isAir() && !old.canBeReplaced()) return false;
            level.setBlock(p, state, 2);
            if (state.is(BlockTags.FENCES)) level.getChunk(p).markPosForPostProcessing(p);
            return true;
        }

        /** Places a block at a fixed height above the centre's floor, whatever the floor of its own cell. */
        boolean putLevel(int f, int s, int up, BlockState state) {
            Direction side = forward.getClockWise();
            BlockPos p = new BlockPos(x + forward.getStepX() * f + side.getStepX() * s, y + up, z + forward.getStepZ() * f + side.getStepZ() * s);
            if (!level.getBlockState(p).isAir()) return false;
            level.setBlock(p, state, 2);
            if (state.is(BlockTags.FENCES)) level.getChunk(p).markPosForPostProcessing(p);
            return true;
        }

        void container(int f, int s, BlockState state, ResourceKey<LootTable> table) {
            if (put(f, s, 1, state)) RandomizableContainer.setBlockEntityLootTable(level, random, at(f, s, 1), table);
        }
    }

    static boolean tryPlace(WorldGenLevel level, ChunkAccess chunk, RandomSource random, int cx, int cz, int low, int high) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 6; attempt++) {
            int x = cx + 4 + random.nextInt(8), z = cz + 4 + random.nextInt(8);
            int top = Math.min(high, chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x & 15, z & 15) - 10);
            // One of the column's cave floors, each with the same chance.
            int found = Integer.MIN_VALUE, count = 0;
            boolean solid = false;
            for (int y = low; y < top; y++) {
                BlockState s = chunk.getBlockState(p.set(x, y, z));
                if (solid && s.isAir() && random.nextInt(++count) == 0) found = y - 1;
                solid = !s.isAir() && s.getFluidState().isEmpty();
            }
            if (found == Integer.MIN_VALUE) continue;
            Direction forward = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            int[][] floor = floor(level, p, x, found, z, forward);
            if (floor == null) continue;
            Site site = new Site(level, random, x, found, z, forward, floor);
            int kind = random.nextInt(10);
            String name;
            if (kind < 4) {
                miningCamp(site);
                name = "mining camp";
            } else if (kind < 7) {
                fossil(site);
                name = "fossil";
            } else {
                explorer(site);
                name = "lost explorer";
            }
            if (TerrainDiffusionConfig.telemetryLogStructures()) LOG.info("Cave find: {} at {} {} {}", name, x, found + 1, z);
            return true;
        }
        return false;
    }

    /** Floor levels around a point, within 2 blocks of its own; null when under 80% of the patch is open, dry floor. */
    private static int[][] floor(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, Direction forward) {
        int size = 2 * HALF + 1, good = 0, flat = 0;
        int[][] out = new int[size][size];
        Direction side = forward.getClockWise();
        for (int f = -HALF; f <= HALF; f++) {
            for (int s = -HALF; s <= HALF; s++) {
                int bx = x + forward.getStepX() * f + side.getStepX() * s, bz = z + forward.getStepZ() * f + side.getStepZ() * s;
                int at = Integer.MIN_VALUE;
                for (int dy = 2; dy >= -2; dy--) {
                    BlockState below = level.getBlockState(p.set(bx, y + dy, bz));
                    if (below.isAir() || below.canBeReplaced()) continue;
                    if (below.getFluidState().isEmpty() && below.isFaceSturdy(level, p, Direction.UP)
                            && level.getBlockState(p.set(bx, y + dy + 1, bz)).isAir() && level.getBlockState(p.set(bx, y + dy + 2, bz)).isAir()
                            && level.getBlockState(p.set(bx, y + dy + 3, bz)).isAir()) at = y + dy;
                    break;
                }
                out[f + HALF][s + HALF] = at;
                if (at != Integer.MIN_VALUE) good++;
                if (Math.abs(at - y) <= 1) flat++;
            }
        }
        int cells = size * size;
        return good >= cells * 0.8 && flat >= cells * 0.65 && out[HALF][HALF] == y ? out : null;
    }

    // ------------------------------------------------------------------------------------------

    /** Pit props with a lantern, a short run of rails, a spoil heap, a workbench and the crew's chest. */
    private static void miningCamp(Site t) {
        RandomSource r = t.random;
        BlockState beam = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, t.forward.getClockWise().getAxis());
        for (int f : new int[]{-3, 1}) {
            for (int s : new int[]{-2, 2}) {
                BlockPos foot = t.at(f, s, 1);
                if (foot == null) continue;
                for (int y = foot.getY(); y <= t.y + 3; y++) t.putLevel(f, s, y - t.y, FENCE);
            }
            for (int s = -2; s <= 2; s++) t.putLevel(f, s, 4, beam);
            t.putLevel(f, f < 0 ? -1 : 1, 3, LANTERN.setValue(LanternBlock.HANGING, true));
        }
        RailShape along = t.forward.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
        for (int f = -HALF; f <= HALF; f++) {
            BlockPos p = t.at(f, 0, 1);
            if (p != null && r.nextFloat() < 0.8f && t.at(f, 0, 0).getY() == t.y) t.put(f, 0, 1, Blocks.RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, along));
        }
        t.container(-1, 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, t.forward.getCounterClockWise()), MINER);
        t.put(-2, 2, 1, Blocks.CRAFTING_TABLE.defaultBlockState());
        t.put(0, 2, 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        t.put(2, 3, 1, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, r.nextFloat() < 0.35f));
        t.put(3, 2, 1, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, t.forward.getAxis()));
        Block[] heap = {Blocks.COBBLESTONE, Blocks.COAL_ORE, Blocks.COBBLESTONE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.COBBLESTONE};
        for (int f = -2; f <= 1; f++) {
            for (int s = -4; s <= -3; s++) {
                if (r.nextFloat() < 0.75f && t.put(f, s, 1, heap[r.nextInt(heap.length)].defaultBlockState()) && s == -4 && r.nextFloat() < 0.35f) {
                    t.put(f, s, 2, Blocks.COBBLESTONE.defaultBlockState());
                }
            }
        }
        if (r.nextBoolean()) t.putLevel(-3, 2, 5, Blocks.COBWEB.defaultBlockState());
    }

    /** A spine with ribs and a skull, some of it worn away, over gravel worth brushing. */
    private static void fossil(Site t) {
        RandomSource r = t.random;
        BlockState spine = BONE.setValue(RotatedPillarBlock.AXIS, t.forward.getAxis());
        BlockState rib = BONE.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState cross = BONE.setValue(RotatedPillarBlock.AXIS, t.forward.getClockWise().getAxis());
        for (int f = -HALF; f <= 1; f++) {
            t.putLevel(f, 0, 3, spine);
            if ((f & 1) != 0) continue;
            for (int s = -1; s <= 1; s += 2) {
                boolean broken = r.nextFloat() < 0.25f;
                t.putLevel(f, s, 3, cross);
                if (!broken) t.putLevel(f, 2 * s, 2, rib);
                t.put(f, 2 * s, 1, rib);
            }
        }
        // Skull: two jaws and a brow, with gaps for the eyes; the neck slopes down to it.
        t.putLevel(2, 0, 2, spine);
        for (int s = -1; s <= 1; s++) {
            t.put(3, s, 1, spine);
            t.putLevel(3, s, 3, spine);
            t.putLevel(4, s, s == 0 ? 2 : 1, spine);
        }
        t.putLevel(3, 0, 2, spine);
        // Dig spots replace floor blocks that rest on solid rock, so the gravel stays put.
        int spots = 3 + r.nextInt(3);
        for (int i = 0; i < 12 && spots > 0; i++) {
            BlockPos p = t.at(r.nextInt(7) - 4, r.nextInt(5) - 2, 0);
            if (p == null || !t.level.getBlockState(p).is(BlockTags.BASE_STONE_OVERWORLD)
                    || !t.level.getBlockState(p.below()).isFaceSturdy(t.level, p.below(), Direction.UP)) continue;
            t.level.setBlock(p, Blocks.SUSPICIOUS_GRAVEL.defaultBlockState(), 2);
            if (t.level.getBlockEntity(p) instanceof BrushableBlockEntity brush) brush.setLootTable(FOSSIL_DIG, r.nextLong());
            spots--;
        }
        t.put(-1, 3, 1, Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.DOWN, true));
        t.put(1, -3, 1, Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.DOWN, true));
    }

    /** A bedroll, a skull, a lantern that is still burning, a last note and a chest. */
    private static void explorer(Site t) {
        RandomSource r = t.random;
        BlockState roll = Blocks.CARPET.pick(new DyeColor[]{DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.BROWN}[r.nextInt(4)]).defaultBlockState();
        t.put(0, 0, 1, roll);
        t.put(1, 0, 1, roll);
        t.put(2, 0, 1, Blocks.CARPET.pick(DyeColor.WHITE).defaultBlockState());
        t.put(-1, 0, 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, r.nextInt(16)));
        t.put(1, 1, 1, Blocks.SOUL_LANTERN.defaultBlockState());
        t.container(0, 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, t.forward.getCounterClockWise()), EXPLORER);
        t.put(-2, -2, 1, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        if (r.nextBoolean()) t.put(2, -2, 1, Blocks.COBWEB.defaultBlockState());
        // A trail of candles back the way they came.
        t.put(-3, 1, 1, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true).setValue(BlockStateProperties.CANDLES, 2));
        int facing = Math.floorMod(Math.round(t.forward.getCounterClockWise().toYRot() / 22.5f), 16);
        if (t.put(-1, 2, 1, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, facing))
                && t.level.getBlockEntity(t.at(-1, 2, 1)) instanceof SignBlockEntity sign) {
            String[] note = NOTES[r.nextInt(NOTES.length)];
            // As saved data: setText tells the level about the change, which fails while the chunk is still generating.
            ListTag lines = new ListTag();
            for (String line : note) lines.add(StringTag.valueOf(line));
            CompoundTag front = new CompoundTag(), tag = new CompoundTag();
            front.put("messages", lines);
            tag.put("front_text", front);
            sign.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, t.level.registryAccess(), tag));
        }
    }
}
