package com.github.xandergos.terraindiffusionmc.shaft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.ArrayList;
import java.util.List;

/**
 * The switchback rail incline beside a mineshaft tower, and its station decks.
 *
 * <p>Two parallel lanes run along +x next to the tower (z = cz+4 and cz+5), {@value #LANE} cells
 * long. Each run descends 1:1 on powered rails (ascending rail shapes) between flat ends and turns
 * onto the other lane through a U-turn, so the track zigzags down from the surface headframe past
 * every station deck to the deep underlands floor. Every stop (the top bay, each station and the
 * bottom) has two brake rails (unpowered powered rails, with a lever beside them to send a cart
 * off) behind a plain rail that keeps the powered track's signal out, next to the deck. The
 * top ends in an unloader bay: a terminal rail over a hopper that empties hopper minecarts into a
 * chest. Every rail cell has a support block; in open caverns timber posts drop to the floor or,
 * when the floor is out of reach, beams pin the track to the nearest rock wall.</p>
 */
public class ShaftInclinePiece extends StructurePiece {
    /** Cells per lane run. */
    static final int LANE = 40;
    /** Lane x offsets from the tower centre. */
    static final int X0 = 11, X1 = X0 + LANE - 1;
    /** Most a single run descends (2 flat cells at each end). */
    static final int MAX_DROP = LANE - 4;
    /** Longest scaffolding ladder from a deck down to a cavern floor. */
    static final int MAX_LADDER = 64;
    /** Longest trestle post down to a cavern floor. */
    static final int MAX_POST = 240;
    /** Lava within this many blocks of the incline, decks and ladders is sealed (it set the wood on fire). */
    static final int LAVA_MARGIN = 10;

    final ShaftLayout layout;
    private List<Cell> cells;

    enum Kind { POWERED, RAIL, STOP }

    record Cell(int x, int y, int z, RailShape shape, Kind kind, boolean redstone) {
    }

    public ShaftInclinePiece(ShaftLayout layout) {
        super(ShaftRegistry.INCLINE_PIECE, 0, box(layout));
        this.layout = layout;
        this.setOrientation(null);
    }

    public ShaftInclinePiece(CompoundTag tag) {
        super(ShaftRegistry.INCLINE_PIECE, tag);
        this.layout = ShaftTowerPiece.read(tag);
        this.setOrientation(null);
    }

    static BoundingBox box(ShaftLayout l) {
        int[] st = l.stations();
        int low = l.landingY(st[st.length - 1]);
        return new BoundingBox(l.cx() + 7 - LAVA_MARGIN + 3, Math.max(low - MAX_LADDER - 2, Math.min(l.minY(), l.limit())), l.cz() + 2 - LAVA_MARGIN,
                l.cx() + X1 + 2 + LAVA_MARGIN, l.s0() + 6, l.cz() + 7 + LAVA_MARGIN);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        ShaftTowerPiece.write(layout, tag);
    }

    /** Station deck Ys, top to bottom. */
    int[] stationYs() {
        int[] st = layout.stations();
        int[] ys = new int[st.length];
        for (int i = 0; i < st.length; i++) ys[i] = layout.landingY(st[i]);
        return ys;
    }

    /** Every rail cell of the incline, in absolute coordinates. */
    synchronized List<Cell> cells() {
        if (cells != null) return cells;
        List<Cell> out = new ArrayList<>();
        int cx = layout.cx(), cz = layout.cz();
        int zA = cz + 4, zB = cz + 5;
        int[] ys = stationYs();
        // Top: unloader bay terminal west of lane A's start.
        out.add(new Cell(cx + X0 - 1, ys[0] + 1, zA, RailShape.EAST_WEST, Kind.RAIL, false));
        for (int i = 0; i + 1 < ys.length; i++) {
            int h0 = ys[i] + 1, h1 = ys[i + 1] + 1, dy = h0 - h1;
            int n = Math.max(2, (dy + MAX_DROP - 1) / MAX_DROP);
            if ((n & 1) == 1) n++;
            int y = h0;
            for (int r = 0; r < n; r++) {
                int d = dy / n + (r < dy % n ? 1 : 0);
                boolean east = (r & 1) == 0;
                int z = east ? zA : zB;
                boolean lastRun = r == n - 1;
                for (int p = 0; p < LANE; p++) {
                    int x = east ? cx + X0 + p : cx + X1 - p;
                    int ry;
                    RailShape shape;
                    if (p < 2) {
                        ry = y;
                        shape = RailShape.EAST_WEST;
                    } else if (p <= d + 1) {
                        ry = y - (p - 1);
                        shape = east ? RailShape.ASCENDING_WEST : RailShape.ASCENDING_EAST;
                    } else {
                        ry = y - d;
                        shape = RailShape.EAST_WEST;
                    }
                    Kind kind = Kind.POWERED;
                    boolean rs = p >= 2 && (p - 2) % 6 == 0;
                    if (lastRun) {
                        // Station (and bottom) stop at the west end of the arriving run: two brake
                        // rails, so an arriving cart halts before it reaches the cart parked there,
                        // isolated from the powered track by a plain rail.
                        if (p >= LANE - 2) kind = Kind.STOP;
                        else if (p == LANE - 3) kind = Kind.RAIL;
                        if (p >= LANE - 3) rs = false;
                    }
                    if (i == 0 && r == 0) {
                        // Top stop at the unloader bay, the same way round: brakes on the two flat
                        // cells, a plain rail, and the powered climb starting one cell further on.
                        if (p < 2) kind = Kind.STOP;
                        else if (p == 2) kind = Kind.RAIL;
                        rs = p == 3 || (p > 3 && (p - 2) % 6 == 0);
                    }
                    out.add(new Cell(x, ry, z, shape, kind, rs));
                }
                y -= d;
                if (east) {
                    out.add(new Cell(cx + X1 + 1, y, zA, RailShape.SOUTH_WEST, Kind.RAIL, false));
                    out.add(new Cell(cx + X1 + 1, y, zB, RailShape.NORTH_WEST, Kind.RAIL, false));
                } else if (!lastRun || i + 2 < ys.length) {
                    out.add(new Cell(cx + X0 - 1, y, zB, RailShape.NORTH_EAST, Kind.RAIL, false));
                    out.add(new Cell(cx + X0 - 1, y, zA, RailShape.SOUTH_EAST, Kind.RAIL, false));
                } else {
                    // Bottom terminal.
                    out.add(new Cell(cx + X0 - 1, y, zB, RailShape.EAST_WEST, Kind.RAIL, false));
                }
            }
        }
        cells = out;
        return out;
    }

    // ------------------------------------------------------------------------------------------

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState POST = Blocks.SPRUCE_FENCE.defaultBlockState();

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int cx = layout.cx(), cz = layout.cz();
        List<Cell> cs = cells();
        int[] ys = stationYs();
        // 0. No lava near the timber.
        sealLava(level, chunkBB, p);
        // 1. Clearance: the tunnel over every rail, and the station rooms.
        for (Cell c : cs) {
            for (int z = cz + 3; z <= cz + 6; z++) {
                for (int y = c.y(); y <= c.y() + 3; y++) set(level, chunkBB, p.set(c.x(), y, z), AIR);
            }
        }
        for (int y : ys) {
            for (int x = cx + 7; x <= cx + 9; x++) {
                for (int z = cz + 3; z <= cz + 6; z++) {
                    for (int dy = 1; dy <= 4; dy++) set(level, chunkBB, p.set(x, y + dy, z), AIR);
                }
            }
        }
        // Cavern exits get a balcony like a station deck (no rail stop).
        int[] ex = layout.exits();
        for (int j : ex) {
            int y = layout.landingY(j);
            for (int x = cx + 7; x <= cx + 9; x++) {
                for (int z = cz + 3; z <= cz + 6; z++) {
                    for (int dy = 1; dy <= 3; dy++) set(level, chunkBB, p.set(x, y + dy, z), AIR);
                }
            }
        }
        int[] decks = new int[ys.length + ex.length];
        System.arraycopy(ys, 0, decks, 0, ys.length);
        for (int k = 0; k < ex.length; k++) decks[ys.length + k] = layout.landingY(ex[k]);
        // 2. Station decks and balconies, with a scaffolding ladder down to the floor when they hang in a cavern.
        for (int i = 0; i < decks.length; i++) {
            int y = decks[i];
            scaffoldDown(level, chunkBB, p, cx + ShaftLayout.DECK_DX, y, cz + ShaftLayout.DECK_DZ, cx, cz, layout.limit());
            for (int x = cx + 7; x <= cx + 9; x++) {
                for (int z = cz + 3; z <= cz + 6; z++) set(level, chunkBB, p.set(x, y, z), y < 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : PLANKS);
            }
            set(level, chunkBB, p.set(cx + 8, y + 4, cz + 6), PLANKS);
            set(level, chunkBB, p.set(cx + 8, y + 3, cz + 6), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // 3. Rails and their supports; redstone blocks keep the powered rails on.
        for (Cell c : cs) {
            BlockState support = c.redstone() ? Blocks.REDSTONE_BLOCK.defaultBlockState()
                    : c.y() <= 0 ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : PLANKS;
            set(level, chunkBB, p.set(c.x(), c.y() - 1, c.z()), support);
            BlockState rail = switch (c.kind()) {
                case POWERED -> Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE, c.shape())
                        .setValue(PoweredRailBlock.POWERED, true);
                case STOP -> Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE, c.shape())
                        .setValue(PoweredRailBlock.POWERED, false);
                case RAIL -> Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, c.shape());
            };
            set(level, chunkBB, p.set(c.x(), c.y(), c.z()), rail);
            if (c.kind() == Kind.STOP && c.x() == cx + X0) {
                // One lever per stop, on the outer side: it powers both brake rails to send a cart off.
                int lz = c.z() == cz + 4 ? cz + 3 : cz + 6;
                set(level, chunkBB, p.set(c.x(), c.y() - 1, lz), PLANKS);
                set(level, chunkBB, p.set(c.x(), c.y(), lz), Blocks.LEVER.defaultBlockState()
                        .setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.WEST));
            }
        }
        lights(level, chunkBB, p, cs);
        // 4. Timber trestle: posts down to the floor, or beams pinned into the nearest wall.
        for (Cell c : cs) {
            int rel = c.x() - cx;
            if (Math.floorMod(rel, 4) != 0 && rel != X0 - 1 && rel != X1 + 1) continue;
            if (!chunkBB.isInside(p.set(c.x(), c.y() - 2, c.z()))) continue;
            if (!level.getBlockState(p).isAir()) continue;
            // 3.16.4: no timber inside another run's rider envelope (posts used to drop right beside
            // the rails of the run below and block riding down or up).
            if (crossesOtherRun(c)) continue;
            // Posts reach the floor of even a huge cavern (3.14.4: up to 240 blocks, so the track no
            // longer hangs in mid-air); long ones are log columns.
            int drop = 0;
            while (drop < MAX_POST && level.getBlockState(p.set(c.x(), c.y() - 2 - drop, c.z())).isAir()
                    && p.getY() > Math.max(level.getMinY(), layout.limit())) drop++;
            boolean grounded = drop < MAX_POST && !level.getBlockState(p).isAir();
            if (grounded) {
                BlockState post = drop > 24 ? Blocks.SPRUCE_LOG.defaultBlockState() : POST;
                for (int k = 0; k < drop; k++) set(level, chunkBB, p.set(c.x(), c.y() - 2 - k, c.z()), post);
            } else {
                pinToWall(level, chunkBB, p, c);
            }
        }
        // 5. Unloader bay at the top: hopper under the terminal rail, emptying into a chest; bumpers.
        int top = ys[0];
        set(level, chunkBB, p.set(cx + X0 - 1, top, cz + 4), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH));
        set(level, chunkBB, p.set(cx + X0 - 1, top, cz + 3), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
        set(level, chunkBB, p.set(cx + 9, top + 1, cz + 4), Blocks.HAY_BLOCK.defaultBlockState());
        int bottom = ys[ys.length - 1];
        set(level, chunkBB, p.set(cx + 9, bottom + 1, cz + 5), Blocks.HAY_BLOCK.defaultBlockState());
        // 6. Carts: a hopper minecart parked in the bay, a minecart waiting at every station.
        spawnCart(level, chunkBB, true, cx + X0 - 1, top + 1, cz + 4);
        spawnCart(level, chunkBB, false, cx + X0, top + 1, cz + 4);
        for (int i = 1; i < ys.length; i++) spawnCart(level, chunkBB, false, cx + X0, ys[i] + 1, cz + 5);
    }

    /** Rail cells between two lanterns of a run: the track between them drops to about light 6, dim but never black. */
    static final int LIGHT_SPACING = 12;

    /**
     * Lanterns on fence posts along the outer side of every run. Before these the incline had no light at
     * all between its station decks. A post that would stand in the way of a cart on another run moves on
     * by a few cells, or is left out.
     */
    private void lights(WorldGenLevel level, BoundingBox chunkBB, BlockPos.MutableBlockPos p, List<Cell> cs) {
        int cx = layout.cx(), cz = layout.cz();
        int since = 0;
        Cell last = null;
        for (Cell c : cs) {
            // Cells come run by run; the count starts again on each one, a few cells in from the turn.
            if (last == null || last.z() != c.z() || Math.abs(last.x() - c.x()) > 1) since = LIGHT_SPACING - 4;
            last = c;
            int rel = c.x() - cx;
            if (++since < LIGHT_SPACING || rel < X0 + 2 || rel > X1 - 1) continue;
            int z = c.z() == cz + 4 ? cz + 3 : cz + 6;
            if (inOtherEnvelope(c, c.x(), c.y() - 1) || inOtherEnvelope(c, c.x(), c.y()) || inOtherEnvelope(c, c.x(), c.y() + 1)) continue;
            since = 0;
            set(level, chunkBB, p.set(c.x(), c.y() - 1, z), c.y() <= 0 ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : PLANKS);
            set(level, chunkBB, p.set(c.x(), c.y(), z), POST);
            set(level, chunkBB, p.set(c.x(), c.y() + 1, z), Blocks.LANTERN.defaultBlockState());
        }
    }

    /**
     * A scaffolding ladder beside a deck, flush with it, down to the cavern floor (up to
     * {@value #MAX_LADDER} blocks). The ladder is only built when its foot opens onto the floor: a
     * side cell with two blocks of headroom, or one carved through up to three blocks of rock.
     * Before 3.14.4 a ladder dropped into a crevice could leave you boxed in by rock at the bottom.
     */
    private static void scaffoldDown(WorldGenLevel level, BoundingBox chunkBB, BlockPos.MutableBlockPos p, int x, int deckY, int z,
                                     int cx, int cz, int limit) {
        if (!chunkBB.isInside(p.set(x, deckY, z))) return;
        int n = 0;
        while (n <= MAX_LADDER && level.getBlockState(p.set(x, deckY - 1 - n, z)).isAir()) n++;
        if (n < 2 || n > MAX_LADDER) return;
        int foot = deckY - n; // first scaffold block above the floor is at foot
        if (foot <= limit) return;
        // A way out at the foot: the nearest side opening, carving through at most 3 blocks.
        int[][] dirs = {{0, -1}, {1, 0}, {-1, 0}, {0, 1}};
        int bestDir = -1, bestK = 99;
        for (int d = 0; d < 4; d++) {
            for (int k = 1; k <= 4; k++) {
                int ox = x + dirs[d][0] * k, oz = z + dirs[d][1] * k;
                if (Math.abs(ox - cx) <= ShaftLayout.RADIUS && Math.abs(oz - cz) <= ShaftLayout.RADIUS) break; // tower wall
                if (level.getBlockState(p.set(ox, foot, oz)).isAir() && level.getBlockState(p.set(ox, foot + 1, oz)).isAir()) {
                    if (k < bestK && (k == 1 || chunkBB.isInside(p.set(x + dirs[d][0], foot, z + dirs[d][1])))) {
                        bestK = k;
                        bestDir = d;
                    }
                    break;
                }
            }
        }
        if (bestDir < 0) return; // a dead end: no ladder rather than a trap
        for (int k = 1; k < bestK; k++) {
            int ox = x + dirs[bestDir][0] * k, oz = z + dirs[bestDir][1] * k;
            set(level, chunkBB, p.set(ox, foot, oz), AIR);
            set(level, chunkBB, p.set(ox, foot + 1, oz), AIR);
        }
        BlockState sc = Blocks.SCAFFOLDING.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ScaffoldingBlock.DISTANCE, 0)
                .setValue(net.minecraft.world.level.block.ScaffoldingBlock.BOTTOM, false);
        // Flush with the deck, with headroom to step onto it.
        set(level, chunkBB, p.set(x, deckY + 1, z), AIR);
        set(level, chunkBB, p.set(x, deckY + 2, z), AIR);
        for (int y = deckY; y >= foot; y--) set(level, chunkBB, p.set(x, y, z), sc);
    }

    /**
     * Seals lava near the incline, its decks and ladders: lava under the cavern roof dripped onto
     * the timber and set it alight. Lava in open air is removed; lava in the rock becomes rock.
     */
    private void sealLava(WorldGenLevel level, BoundingBox chunkBB, BlockPos.MutableBlockPos p) {
        BoundingBox b = getBoundingBox();
        int x0 = Math.max(b.minX(), chunkBB.minX()), x1 = Math.min(b.maxX(), chunkBB.maxX());
        int z0 = Math.max(b.minZ(), chunkBB.minZ()), z1 = Math.min(b.maxZ(), chunkBB.maxZ());
        int y0 = Math.max(Math.max(b.minY(), layout.limit()), level.getMinY() + 1), y1 = Math.min(b.maxY() + 24, level.getMaxY() - 1);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    BlockState st = level.getBlockState(p.set(x, y, z));
                    if (!st.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) continue;
                    boolean open = level.getBlockState(p.set(x, y - 1, z)).isAir();
                    p.set(x, y, z);
                    level.setBlock(p, open || !st.getFluidState().isSource() ? AIR
                            : y < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
    }

    /** Extra air blocks kept above the 3-block rail tunnel of every run (3.16.4). */
    static final int RIDER_GAP = 3;

    /** Whether (x, y) lies in the rider envelope (rail tunnel plus RIDER_GAP) of a run cell other than {@code self}. */
    private boolean inOtherEnvelope(Cell self, int x, int y) {
        for (Cell o : cells()) {
            if (o == self || o.x() != x) continue;
            if (y >= o.y() && y <= o.y() + 3 + RIDER_GAP) return true;
        }
        return false;
    }

    /** Whether a post under {@code c} would pass through the rider envelope of a lower rail at the same x. */
    private boolean crossesOtherRun(Cell c) {
        for (Cell o : cells()) {
            if (o == c || o.x() != c.x() || o.y() >= c.y() - 1) continue;
            return true;
        }
        return false;
    }

    private void pinToWall(WorldGenLevel level, BoundingBox chunkBB, BlockPos.MutableBlockPos p, Cell c) {
        for (int dir : new int[]{-1, 1}) {
            int start = dir < 0 ? layout.cz() + 3 : layout.cz() + 6;
            for (int k = 0; k <= 6; k++) {
                int z = start + dir * k;
                p.set(c.x(), c.y() - 1, z);
                if (!chunkBB.isInside(p)) break;
                BlockState s = level.getBlockState(p);
                if (!s.isAir() && !s.is(Blocks.SPRUCE_LOG) && z != c.z()) {
                    int from = Math.min(z, c.z()), to = Math.max(z, c.z());
                    for (int zz = from; zz <= to; zz++) {
                        if (zz == z || zz == c.z()) continue;
                        if (level.getBlockState(p.set(c.x(), c.y() - 1, zz)).isAir() && !inOtherEnvelope(c, c.x(), c.y() - 1)) {
                            set(level, chunkBB, p, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                        }
                    }
                    return;
                }
            }
        }
    }

    private static void spawnCart(WorldGenLevel level, BoundingBox chunkBB, boolean hopper, int x, int y, int z) {
        if (!chunkBB.isInside(new BlockPos(x, y, z))) return;
        AbstractMinecart cart = hopper
                ? EntityTypes.HOPPER_MINECART.create(level.getLevel(), EntitySpawnReason.STRUCTURE)
                : EntityTypes.MINECART.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (cart == null) return;
        cart.setPos(x + 0.5, y + 0.0625, z + 0.5);
        level.addFreshEntity(cart);
    }

    private static void set(WorldGenLevel level, BoundingBox chunkBB, BlockPos.MutableBlockPos p, BlockState s) {
        if (!chunkBB.isInside(p) || p.getY() <= level.getMinY() || p.getY() >= level.getMaxY()) return;
        level.setBlock(p, s, 2);
        if (s.getBlock() == Blocks.SPRUCE_FENCE) level.getChunk(p).markPosForPostProcessing(p.immutable());
    }
}
