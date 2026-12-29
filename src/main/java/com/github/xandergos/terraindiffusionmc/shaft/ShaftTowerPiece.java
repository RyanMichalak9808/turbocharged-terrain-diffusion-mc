package com.github.xandergos.terraindiffusionmc.shaft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import org.jspecify.annotations.Nullable;

/**
 * The 13x13 core shaft of a mineshaft tower, from the foundation under the bottom landing up to
 * the headframe roof. See {@link ShaftLayout} for the geometry. Every block is placed
 * procedurally (no template files). The hoist is static: cabs and chains are ordinary blocks, so
 * an idle tower costs nothing per tick.
 */
public class ShaftTowerPiece extends StructurePiece {
    final ShaftLayout layout;

    public ShaftTowerPiece(ShaftLayout layout) {
        super(ShaftRegistry.TOWER_PIECE, 0, box(layout));
        this.layout = layout;
        this.setOrientation(null);
    }

    public ShaftTowerPiece(CompoundTag tag) {
        super(ShaftRegistry.TOWER_PIECE, tag);
        this.layout = read(tag);
        this.setOrientation(null);
    }

    static BoundingBox box(ShaftLayout l) {
        return new BoundingBox(l.cx() - ShaftLayout.RADIUS, l.minY(), l.cz() - ShaftLayout.RADIUS,
                l.cx() + ShaftLayout.RADIUS, l.maxY(), l.cz() + ShaftLayout.RADIUS);
    }

    static void write(ShaftLayout l, CompoundTag tag) {
        tag.putInt("cx", l.cx());
        tag.putInt("cz", l.cz());
        tag.putInt("s0", l.s0());
        tag.putInt("jbot", l.jBot());
        tag.putIntArray("floors", l.floors());
        tag.putIntArray("stations", l.stations());
        tag.putIntArray("exits", l.exits());
        tag.putInt("limit", l.limit());
    }

    static ShaftLayout read(CompoundTag tag) {
        return new ShaftLayout(tag.getIntOr("cx", 0), tag.getIntOr("cz", 0), tag.getIntOr("s0", 64),
                tag.getIntOr("jbot", 1), tag.getIntArray("floors").orElse(new int[]{0}),
                tag.getIntArray("stations").orElse(new int[]{0}), tag.getIntArray("exits").orElse(new int[0]),
                tag.getIntOr("limit", Integer.MIN_VALUE));
    }

    public ShaftLayout layout() {
        return layout;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        write(layout, tag);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        BoundingBox b = this.boundingBox;
        int x0 = Math.max(b.minX(), chunkBB.minX()), x1 = Math.min(b.maxX(), chunkBB.maxX());
        int z0 = Math.max(b.minZ(), chunkBB.minZ()), z1 = Math.min(b.maxZ(), chunkBB.maxZ());
        int y0 = Math.max(b.minY(), level.getMinY() + 1), y1 = Math.min(b.maxY(), level.getMaxY());
        if (x0 > x1 || z0 > z1) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int dx = x - layout.cx(), dz = z - layout.cz();
                for (int y = y0; y <= y1; y++) {
                    BlockState s = blockAt(dx, y, dz);
                    if (s == null) continue;
                    p.set(x, y, z);
                    BlockState old = level.getBlockState(p);
                    if (old == s) continue;
                    level.setBlock(p, s, 2);
                    if (s.getBlock() == Blocks.SPRUCE_FENCE || s.getBlock() == Blocks.IRON_BARS) {
                        level.getChunk(p).markPosForPostProcessing(p.immutable());
                    }
                }
            }
        }
        // Foundation pier: when the bottom landing stands above a cavern floor, fill down to the rock.
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int y = layout.minY() - 1, n = 0;
                while (n < 48 && y - n > Math.max(level.getMinY() + 1, layout.limit()) && level.getBlockState(p.set(x, y - n, z)).isAir()) n++;
                if (n == 0 || n >= 48) continue;
                for (int k = 0; k < n; k++) level.setBlock(p.set(x, y - k, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
            }
        }
        // Loot chests on the guarded landings.
        for (int f = 1; f < layout.floorCount(); f++) {
            int y = layout.floorY(f) + 1;
            p.set(layout.cx() + 1, y, layout.cz() + 3);
            if (chunkBB.isInside(p)) {
                level.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), 2);
                RandomizableContainer.setBlockEntityLootTable(level, random, p.immutable(), BuiltInLootTables.ABANDONED_MINESHAFT);
            }
        }
    }

    // ------------------------------------------------------------------------------------------

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState CHAIN = Blocks.IRON_CHAIN.defaultBlockState();
    private static final BlockState FENCE = Blocks.SPRUCE_FENCE.defaultBlockState();
    private static final BlockState LANTERN_HANGING = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
    private static final BlockState PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState CAB = Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState();
    private static final BlockState BEAM = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    private static final BlockState ROOF = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    private static final BlockState BELL = Blocks.BELL.defaultBlockState()
            .setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR).setValue(BellBlock.FACING, Direction.WEST);
    private static final Direction[] UP_DIR = {Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST};

    /** The block at a local cell, or null to leave the world's block. */
    @Nullable BlockState blockAt(int dx, int y, int dz) {
        ShaftLayout l = layout;
        int ax = Math.abs(dx), az = Math.abs(dz), r = Math.max(ax, az);
        if (r > ShaftLayout.RADIUS || y < l.minY() || y > l.maxY()) return null;
        int s0 = l.s0();
        boolean deep = y < 0;
        if (y == l.minY()) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        if (y == l.maxY()) return r == ShaftLayout.RADIUS ? wall(dx, y, dz) : ROOF;

        // Outer wall, with doorways at the surface and the stations, windows in the headframe.
        if (r == ShaftLayout.RADIUS) {
            if (dx == ShaftLayout.RADIUS && (dz == 4 || dz == 5)) {
                int f = Math.floorMod(y - 1 - s0, ShaftLayout.CYCLE);
                int landing = y - 1 - f;
                if (f <= 2 && l.landingExists(landing) && l.hasDoor((s0 - landing) / ShaftLayout.CYCLE)) return AIR;
            }
            if (y > s0 + 1 && y < s0 + ShaftLayout.HEAD - 1 && (ax == 0 || az == 0 || ax == 3 || az == 3) && (y - s0) % 4 != 1) {
                return Blocks.IRON_BARS.defaultBlockState();
            }
            return wall(dx, y, dz);
        }

        // Headframe above the surface landing.
        if (y > s0) return headframe(dx, y, dz, r);

        int bottom = l.bottomY();
        if (y < bottom) return AIR;
        if (y == bottom) return r <= 1 ? CAB : landing(deep);

        int off = Math.floorMod(y - s0, ShaftLayout.CYCLE);
        int j = off == 0 ? (s0 - y) / ShaftLayout.CYCLE : -1;
        boolean floor = j >= 0 && l.isFloor(j);
        int aboveFloor = floorBelow(y);

        // Landing deck and hoist cab on guarded landings.
        if (floor) {
            if (ax <= 1 && az <= 1) return CAB;
            if (dx >= 1 && dx <= 3 && dz >= 1 && dz <= 3) return landing(deep);
        }
        if (aboveFloor == 1 && dx == 3 && dz == 1) return BELL;
        if (aboveFloor >= 1 && aboveFloor <= 2 && dx >= 1 && dx <= 3 && dz >= 1 && dz <= 3) {
            if (dx == 1 && dz == 3 && aboveFloor == 1 && floorBelowIndex(y) > 0) return null; // loot chest
            if (ax <= 1 && az <= 1) return CHAIN;
            return AIR;
        }

        // Ground floor of the headframe: everything at the surface landing, except over the stairwell.
        if (y == s0 && r >= 3) {
            int[] st = ShaftLayout.side(dx, dz, false);
            if (st != null && st[0] == 3) return stairOrAir(st, dx, y, dz, deep);
            return landing(deep);
        }

        // Hoist void with its four chains.
        if (r <= 2) return ax == 1 && az == 1 ? CHAIN : AIR;

        // Guardrail ring.
        if (r == 3) return guardrail(dx, y, dz);

        // Stairway and corner landings.
        int c = ShaftLayout.corner(dx, dz);
        if (c >= 0) {
            int co = ShaftLayout.CORNER_OFFSET[c];
            if (off == co && l.landingExists(y)) return landing(deep);
            boolean outer = ax == 5 && az == 5;
            if (outer && off == Math.floorMod(co + 3, ShaftLayout.CYCLE) && l.landingExists(y - 3)) return LANTERN_HANGING;
            if (outer && off == Math.floorMod(co + 4, ShaftLayout.CYCLE) && l.landingExists(y - 4)) return support(deep);
            return AIR;
        }
        int[] st = ShaftLayout.side(dx, dz, false);
        return st == null ? AIR : stairOrAir(st, dx, y, dz, deep);
    }

    /** 1 or 2 when {@code y} is that many blocks above a guarded landing, else 0. */
    private int floorBelow(int y) {
        for (int d = 1; d <= 2; d++) {
            if (layout.floorAtY(y - d) >= 0) return d;
        }
        return 0;
    }

    private int floorBelowIndex(int y) {
        for (int d = 1; d <= 2; d++) {
            int f = layout.floorAtY(y - d);
            if (f >= 0) return f;
        }
        return -1;
    }

    private BlockState stairOrAir(int[] st, int dx, int y, int dz, boolean deep) {
        int side = st[0], k = st[1];
        int res = ShaftLayout.stepResidue(side, k);
        int off = Math.floorMod(y - layout.s0(), ShaftLayout.CYCLE);
        if (off == res && layout.stepExists(side, k, y)) return stair(UP_DIR[side], deep);
        if (Math.floorMod(off + 1, ShaftLayout.CYCLE) == res && layout.stepExists(side, k, y + 1)) return support(deep);
        return AIR;
    }

    private BlockState guardrail(int dx, int y, int dz) {
        int off = Math.floorMod(y - layout.s0(), ShaftLayout.CYCLE);
        int[] a = ShaftLayout.side(dx, dz, true);
        int[] b = ShaftLayout.secondSide(dx, dz);
        for (int[] st : new int[][]{a, b}) {
            if (st == null) continue;
            int res = ShaftLayout.stepResidue(st[0], st[1]);
            // Two fences over every step: one rail alone rises a block per step, so neighbouring
            // posts never met and players slipped between them; the second layer overlaps the next
            // post's first, and the fences join into a solid rail.
            if (Math.floorMod(off - 1, ShaftLayout.CYCLE) == res && layout.stepExists(st[0], st[1], y - 1)) return FENCE;
            if (Math.floorMod(off - 2, ShaftLayout.CYCLE) == res && layout.stepExists(st[0], st[1], y - 2)) return FENCE;
        }
        return AIR;
    }

    private BlockState headframe(int dx, int y, int dz, int r) {
        int s0 = layout.s0(), top = s0 + ShaftLayout.HEAD;
        int ax = Math.abs(dx), az = Math.abs(dz);
        if (y == top) return az <= 1 ? BEAM : AIR;
        // Counterweight under the sheave beam, at the centre.
        if (dx == 0 && dz == 0) {
            if (y >= top - 6) return CHAIN;
            if (y == top - 8) return Blocks.IRON_BLOCK.defaultBlockState();
            if (y == top - 7 || y == top - 9) return Blocks.DEEPSLATE_TILES.defaultBlockState();
            return AIR;
        }
        if (ax == 1 && az == 1) return CHAIN;
        if (r == 3 && y == s0 + 1 && !(dx >= 1 && dz >= 1)) return FENCE;
        // Corner lanterns (not on C0, which is the way in).
        if (ax == 5 && az == 5 && y == s0 + 1 && !(dx > 0 && dz > 0)) return LANTERN;
        if (dx == 3 && dz == 1 && y == s0 + 1) return BELL;
        return AIR;
    }

    private static BlockState wall(int dx, int y, int dz) {
        long h = (dx * 73856093L) ^ (y * 19349663L) ^ (dz * 83492791L);
        int v = (int) Math.floorMod(h ^ (h >>> 13), 16);
        if (Math.floorMod(y, ShaftLayout.SIDE) == 0) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        if (y < 0) {
            return v == 0 ? Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState()
                    : v < 3 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        }
        return v == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                : v < 3 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
    }

    private static BlockState landing(boolean deep) {
        return deep ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : PLANKS;
    }

    private static BlockState support(boolean deep) {
        return deep ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : PLANKS;
    }

    private static BlockState stair(Direction up, boolean deep) {
        Block b = deep ? Blocks.DEEPSLATE_BRICK_STAIRS : Blocks.SPRUCE_STAIRS;
        return b.defaultBlockState().setValue(StairBlock.FACING, up);
    }
}
