package com.github.xandergos.terraindiffusionmc.underlands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cliff-pinned scaffolding in tall caverns (3.10.0): a two-wide {@code minecraft:scaffolding}
 * tower against a sheer rock face, a cantilevered timber catwalk along the face at its top, pinned
 * into the rock with log beams, and an overhang winch crane (a log arm with a chain and a cargo
 * barrel) at the catwalk's end.
 *
 * <p>The rock face is found by walking from a cavern floor point toward each horizontal direction
 * (1-6 blocks); then outward wall-normal probes (1-6 blocks deep) up the tower's height must hit
 * rock over 60% of it, and the catwalk is pinned wherever its probe finds rock. Towers are capped at {@code min(96, 0.40 * localCavernHeight)} so they never
 * reach the ceiling. Everything stays within 14 blocks of the chunk centre.</p>
 */
public final class CaveScaffolding {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("TTD-Strata");
    /** Chance per chunk at {@code strata.scaffolding = 1}. */
    static final double BASE_CHANCE = 0.05;
    private static final int MIN_CAVERN = 24;
    private static final int REACH = 14;
    /** Farthest the rock may stand back from the catwalk (planks bridge the gap). */
    private static final int PIN_REACH = 3;

    private CaveScaffolding() {
    }

    /** Returns true when a scaffold was built. */
    /**
     * The first draw {@link #tryBuild} makes: whether this chunk tries for scaffolding at all. Call it
     * on a copy of the stream (same seed) so tryBuild still sees the same draws.
     */
    public static boolean wouldTry(RandomSource random, double rate) {
        return rate > 0 && random.nextDouble() < Math.min(1, BASE_CHANCE * rate);
    }

    public static boolean tryBuild(WorldGenLevel level, UnderlandsLayout layout, RandomSource random, int chunkX, int chunkZ, double rate) {
        if (!wouldTry(random, rate)) return false;
        int mx = chunkX + 8, mz = chunkZ + 8;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // Underlands caverns are wide, so walk a grid over the chunk's reach looking for a floor
        // point that stands close to a rock face.
        for (int attempt = 0; attempt < 48; attempt++) {
            int x = mx - 11 + random.nextInt(23), z = mz - 11 + random.nextInt(23);
            int[] run = tallestRun(level, p, x, z, layout.floorY(), layout.topY() + 8);
            if (run == null) continue;
            int floor = run[0], height = run[1];
            int towerH = Math.min(96, (int) (0.40 * height));
            if (towerH < 8) continue;
            for (Direction dir : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
                int d = probeWall(level, p, x, floor + 2, z, dir);
                if (d < 1) continue;
                if (!near(x + dir.getStepX() * (d - 1), z + dir.getStepZ() * (d - 1), mx, mz)) continue;
                if (!sheer(level, p, x, z, dir, d, floor, towerH)) continue;
                // Top out where the catwalk can still be pinned: the highest level (up to the cap)
                // whose wall-normal probe hits rock, with at least three pinnable cells beside it.
                int tx = x + dir.getStepX() * (d - 1), tz = z + dir.getStepZ() * (d - 1);
                int h = towerH;
                while (h >= 8 && !catwalkFits(level, p, tx, floor + h, tz, dir, mx, mz)) h--;
                if (h < 8) continue;
                if (!build(level, p, random, x, z, dir, d, floor, h, mx, mz, height)) continue;
                towerH = h;
                if (com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.telemetryLogStructures()) {
                    LOG.info("Cliff scaffolding at x={} y={} z={}: {} blocks tall in a {}-block cavern, face {} blocks {}",
                            x, floor + 1, z, towerH, height, d, dir.getName());
                }
                return true;
            }
        }
        return false;
    }

    /** {floorY, airHeight} of the tallest air run (24+ tall) in a column, or null. */
    private static int[] tallestRun(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int z, int lo, int hi) {
        int best = -1, bestH = 0, y = lo;
        while (y < hi) {
            if (!level.getBlockState(p.set(x, y, z)).isAir() && level.getBlockState(p.set(x, y + 1, z)).isAir()) {
                int top = y + 1;
                while (top < hi + 120 && level.getBlockState(p.set(x, top + 1, z)).isAir()) top++;
                int h = top - y;
                if (h > bestH) {
                    bestH = h;
                    best = y;
                }
                y = top + 1;
            } else {
                y++;
            }
        }
        return bestH >= MIN_CAVERN && solidGround(level.getBlockState(p.set(x, best, z))) ? new int[]{best, bestH} : null;
    }

    /** Wall-normal probe from a floor point: blocks (1-6) to the first natural rock along {@code dir}, or -1. */
    private static int probeWall(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, Direction dir) {
        for (int d = 1; d <= 6; d++) {
            BlockState s = level.getBlockState(p.set(x + dir.getStepX() * d, y, z + dir.getStepZ() * d));
            if (s.isAir()) continue;
            return isRock(s) ? d : -1;
        }
        return -1;
    }

    /**
     * Outward wall-normal probe: blocks (1-6) from a tower cell along {@code dir} to rock at height
     * {@code y}, or -1 when there is none that close.
     */
    private static int normalProbe(WorldGenLevel level, BlockPos.MutableBlockPos p, int tx, int y, int tz, Direction dir) {
        for (int k = 1; k <= 6; k++) {
            BlockState s = level.getBlockState(p.set(tx + dir.getStepX() * k, y, tz + dir.getStepZ() * k));
            if (isRock(s)) return k;
            if (!s.isAir()) return -1;
        }
        return -1;
    }

    /** Whether the probes find rock within 6 blocks of the tower from its foot up and over 80% of its height. */
    private static boolean sheer(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int z, Direction dir, int d, int floor, int h) {
        int solid = 0, total = 0;
        int tx = x + dir.getStepX() * (d - 1), tz = z + dir.getStepZ() * (d - 1);
        for (int dy = 2; dy <= h + 2; dy += 3) {
            total++;
            boolean hit = normalProbe(level, p, tx, floor + dy, tz, dir) > 0;
            // The face must rise from the floor: a bulge hanging from the ceiling is not a wall
            // (3.14.4: catwalks pinned to those looked like planks hanging from the roof).
            if (!hit && dy <= 5) return false;
            if (hit) solid++;
        }
        return solid >= total * 0.8;
    }

    /** Whether the tower cell and two cells to one side can all be pinned to rock at height y. */
    private static boolean catwalkFits(WorldGenLevel level, BlockPos.MutableBlockPos p, int tx, int y, int tz, Direction dir, int mx, int mz) {
        return sideFits(level, p, tx, y, tz, dir, dir.getClockWise(), mx, mz)
                || sideFits(level, p, tx, y, tz, dir, dir.getCounterClockWise(), mx, mz);
    }

    private static boolean sideFits(WorldGenLevel level, BlockPos.MutableBlockPos p, int tx, int y, int tz, Direction dir, Direction side, int mx, int mz) {
        for (int i = 0; i <= 3; i++) {
            int cx = tx + side.getStepX() * i, cz = tz + side.getStepZ() * i;
            if (!near(cx, cz, mx, mz) || !level.getBlockState(p.set(cx, y, cz)).isAir()) return false;
            int k = normalProbe(level, p, cx, y, cz, dir);
            if (k < 0 || k > PIN_REACH) return false;
        }
        return true;
    }

    private static boolean build(WorldGenLevel level, BlockPos.MutableBlockPos p, RandomSource random, int x, int z,
                                 Direction dir, int d, int floor, int towerH, int mx, int mz, int cavernH) {
        // Tower cells: right in front of the face, two wide.
        int tx = x + dir.getStepX() * (d - 1), tz = z + dir.getStepZ() * (d - 1);
        int top = floor + towerH;
        Direction side = random.nextBoolean() ? dir.getClockWise() : dir.getCounterClockWise();
        if (!sideFits(level, p, tx, top, tz, dir, side, mx, mz)) side = side.getOpposite();
        BlockState scaffold = Blocks.SCAFFOLDING.defaultBlockState()
                .setValue(ScaffoldingBlock.DISTANCE, 0).setValue(ScaffoldingBlock.BOTTOM, false);
        // Ground under each of the two columns; nothing is built unless both stand on it.
        int[] bases = new int[2];
        for (int w = 0; w < 2; w++) {
            int sx = tx + side.getStepX() * w, sz = tz + side.getStepZ() * w;
            if (!near(sx, sz, mx, mz)) return false;
            int base = floor + 2;
            while (base > floor - 6 && level.getBlockState(p.set(sx, base, sz)).isAir()) base--;
            if (level.getBlockState(p.set(sx, base, sz)).isAir() || !level.getBlockState(p).getFluidState().isEmpty()) return false;
            bases[w] = base;
        }
        sealLava(level, p, tx, tz, floor - 3, floor + cavernH + 3, mx, mz);
        for (int w = 0; w < 2; w++) {
            int sx = tx + side.getStepX() * w, sz = tz + side.getStepZ() * w;
            // Climbable all the way: rock ledges and shelves the column passes are cut through
            // (3.14.4; they used to leave a gap you could not climb past).
            for (int y = bases[w] + 1; y <= top; y++) {
                BlockState here = level.getBlockState(p.set(sx, y, sz));
                if (here.isAir() || isRock(here) || !here.getFluidState().isEmpty()) level.setBlock(p, scaffold, 2);
            }
        }
        // A lantern on a plank every 14 blocks up the second column; the first stays climbable throughout.
        int lx = tx + side.getStepX(), lz = tz + side.getStepZ();
        for (int y = bases[1] + 3; y < top - 6; y += 14) {
            if (!level.getBlockState(p.set(lx, y, lz)).is(Blocks.SCAFFOLDING) || !level.getBlockState(p.set(lx, y + 1, lz)).is(Blocks.SCAFFOLDING)) continue;
            level.setBlock(p.set(lx, y, lz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
            level.setBlock(p.set(lx, y + 1, lz), Blocks.LANTERN.defaultBlockState(), 2);
        }
        // Catwalk along the face at the tower top, pinned into the rock every third cell.
        BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState fence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState pin = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, dir.getAxis());
        int len = 5 + random.nextInt(8);
        int endX = tx, endZ = tz, built = 0;
        for (int i = 0; i <= len; i++) {
            int cx = tx + side.getStepX() * i, cz = tz + side.getStepZ() * i;
            if (!near(cx, cz, mx, mz)) break;
            BlockState here = level.getBlockState(p.set(cx, top, cz));
            if (!here.isAir() && !here.is(Blocks.SCAFFOLDING)) break;
            int k = normalProbe(level, p, cx, top, cz, dir);
            if (k < 0 || k > PIN_REACH) break; // no rock close enough to pin into
            if (!here.is(Blocks.SCAFFOLDING)) level.setBlock(p.set(cx, top, cz), plank, 2);
            // Cantilever: planks out to the rock face when it stands back from the walkway.
            for (int b = 1; b < k; b++) level.setBlock(p.set(cx + dir.getStepX() * b, top, cz + dir.getStepZ() * b), plank, 2);
            int wx = cx + dir.getStepX() * k, wz = cz + dir.getStepZ() * k;
            int ox = cx - dir.getStepX(), oz = cz - dir.getStepZ();
            if (level.getBlockState(p.set(ox, top + 1, oz)).isAir()) {
                level.setBlock(p, fence, 2);
                level.getChunk(p).markPosForPostProcessing(p.immutable());
            }
            if (i % 3 == 0) {
                level.setBlock(p.set(wx, top, wz), pin, 2);
                level.setBlock(p.set(wx + dir.getStepX(), top, wz + dir.getStepZ()), pin, 2);
            }
            if (i % 5 == 2 && level.getBlockState(p.set(cx, top + 1, cz)).isAir()) {
                level.setBlock(p, Blocks.LANTERN.defaultBlockState(), 2);
            }
            endX = cx;
            endZ = cz;
            built = i;
        }
        if (built < 3) return true;
        // Winch crane at the end: a post, an arm reaching out over the cavern, a chain and a barrel.
        Direction out = dir.getOpposite();
        if (level.getBlockState(p.set(endX, top + 1, endZ)).isAir()) level.setBlock(p, fence, 2);
        if (level.getBlockState(p.set(endX, top + 2, endZ)).isAir()) level.setBlock(p, fence, 2);
        BlockState arm = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, out.getAxis());
        int ax = endX, az = endZ;
        for (int k = 0; k <= 3; k++) {
            ax = endX + out.getStepX() * k;
            az = endZ + out.getStepZ() * k;
            if (!near(ax, az, mx, mz) || !level.getBlockState(p.set(ax, top + 3, az)).isAir() && k > 0) return true;
            level.setBlock(p.set(ax, top + 3, az), arm, 2);
        }
        int drop = 3 + random.nextInt(5);
        for (int k = 1; k <= drop; k++) {
            if (!level.getBlockState(p.set(ax, top + 3 - k, az)).isAir()) return true;
            level.setBlock(p, Blocks.IRON_CHAIN.defaultBlockState(), 2);
        }
        if (level.getBlockState(p.set(ax, top + 2 - drop, az)).isAir()) level.setBlock(p, Blocks.BARREL.defaultBlockState(), 2);
        if (level.getBlockState(p.set(endX, top + 4, endZ)).isAir()) {
            level.setBlock(p, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 2);
        }
        return true;
    }

    /**
     * Seals lava around a scaffold (10 blocks across, floor to roof): ceiling lava dripping onto the
     * timber set it alight. Lava in open air is removed; lava in the rock becomes rock.
     */
    private static void sealLava(WorldGenLevel level, BlockPos.MutableBlockPos p, int tx, int tz, int y0, int y1, int mx, int mz) {
        int r = 10, lim = 23;
        for (int x = Math.max(tx - r, mx - lim); x <= Math.min(tx + r, mx + lim); x++) {
            for (int z = Math.max(tz - r, mz - lim); z <= Math.min(tz + r, mz + lim); z++) {
                for (int y = y0; y <= y1; y++) {
                    BlockState st = level.getBlockState(p.set(x, y, z));
                    if (!st.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) continue;
                    boolean open = level.getBlockState(p.set(x, y - 1, z)).isAir();
                    level.setBlock(p.set(x, y, z), open || !st.getFluidState().isSource() ? Blocks.AIR.defaultBlockState()
                            : y < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
    }

    private static boolean near(int x, int z, int mx, int mz) {
        return Math.abs(x - mx) <= REACH && Math.abs(z - mz) <= REACH;
    }

    private static boolean solidGround(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty();
    }

    /** Natural rock the scaffold may be pinned into: any full, dry, non-wooden block. */
    static boolean isRock(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced()) return false;
        if (s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.PLANKS)
                || s.is(net.minecraft.tags.BlockTags.FENCES) || s.is(Blocks.SCAFFOLDING)
                || s.is(Blocks.POINTED_DRIPSTONE)) return false;
        return s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || s.is(net.minecraft.tags.BlockTags.DIRT)
                || s.is(net.minecraft.tags.BlockTags.TERRACOTTA) || s.getBlock().defaultDestroyTime() >= 0.5f;
    }
}
