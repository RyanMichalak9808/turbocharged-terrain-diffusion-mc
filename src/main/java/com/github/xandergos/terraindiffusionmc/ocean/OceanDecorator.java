package com.github.xandergos.terraindiffusionmc.ocean;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.telemetry.WorldgenTelemetry;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseCoralWallFanBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * Ocean decoration (3.12.0): runs after a chunk's biome features and dresses the sea floor and
 * coast that {@link OceanBathymetry} shaped, reading each column's {@link OceanTags} from the
 * terrain tile. Everything a pass places is decided from the column, the world seed and fixed
 * cells, so each chunk builds its own share of a multi-chunk feature (an iceberg, a vent field)
 * and the pieces line up.
 *
 * <p>Writes stay inside the chunk except sea caves, which may reach 8 blocks into a neighbour.</p>
 */
public final class OceanDecorator {
    private OceanDecorator() {
    }

    private static final int SEA = 63;
    /** Iceberg and vent cell sizes (blocks). */
    static final int BERG_CELL = 96;
    static final int VENT_CELL = 128;

    public static void decorate(WorldGenLevel level, ChunkAccess chunk) {
        if (!OceanBathymetry.active() || !TerrainDiffusionConfig.oceanDecoration()) return;
        WorldgenTelemetry.begin(WorldgenTelemetry.Stage.UNDERLANDS_DECOR);
        try {
            decorateChunk(level, chunk);
        } catch (RuntimeException e) {
            // Decoration is cosmetic: never let it fail a chunk.
            org.slf4j.LoggerFactory.getLogger("TTD-Oceans").warn("Ocean decoration failed at {}: {}", chunk.getPos(), e.toString());
        } finally {
            WorldgenTelemetry.end(WorldgenTelemetry.Stage.UNDERLANDS_DECOR, chunk.getPos());
        }
    }

    /** Tags of the 16x16 columns of a chunk, or null when the tile has none (old world, approximate tile). */
    static int[] chunkTags(int x0, int z0) {
        int size = TerrainDiffusionConfig.tileSize();
        int shift = Integer.numberOfTrailingZeros(size);
        int tx = (x0 >> shift) << shift, tz = (z0 >> shift) << shift;
        LocalTerrainProvider.HeightmapData data = LocalTerrainProvider.getInstance().fetchHeightmap(tz, tx, tz + size, tx + size);
        if (data == null || data.oceanTags == null) return null;
        int[] out = new int[256];
        boolean any = false;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int t = data.oceanTag(z0 - tz + dz, x0 - tx + dx);
                out[dz * 16 + dx] = t;
                any |= t != 0;
            }
        }
        return any ? out : null;
    }

    private static void decorateChunk(WorldGenLevel level, ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        int[] tags = chunkTags(x0, z0);
        if (tags == null) return;
        long seed = LocalTerrainProvider.getSeed();
        RandomSource rnd = RandomSource.create(OceanBathymetry.hash(seed, x0 >> 4, z0 >> 4, 0x0CEA4DL));
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int[] floor = new int[256];
        boolean anyCold = false, anyDeep = false, anyCoast = false, anyStack = false;
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i & 15), z = z0 + (i >> 4);
            floor[i] = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            int t = tags[i], f = OceanTags.feature(t);
            anyCold |= OceanTags.has(t, OceanTags.COLD) && floor[i] < SEA - 1;
            anyDeep |= f == OceanTags.DEEP || f == OceanTags.ABYSS || f == OceanTags.TRENCH || f == OceanTags.RIDGE;
            anyCoast |= f == OceanTags.COAST || f == OceanTags.FJORD || f == OceanTags.NONE && floor[i] >= SEA;
            anyStack |= f == OceanTags.STACK;
        }

        // Per-column materials and small dressings.
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i & 15), z = z0 + (i >> 4);
            int t = tags[i];
            int f = OceanTags.feature(t);
            int y = floor[i];
            if (f == OceanTags.NONE && y < SEA - 1) continue;
            switch (f) {
                case OceanTags.STACK -> stackColumn(level, p, x, y, z, rnd);
                case OceanTags.MARSH -> marshColumn(level, p, x, y, z, rnd);
                case OceanTags.BARRIER -> barrierColumn(level, p, x, y, z, rnd);
                case OceanTags.ATOLL_RIM, OceanTags.ATOLL_LAGOON -> atollColumn(level, p, x, y, z, rnd, f == OceanTags.ATOLL_RIM);
                case OceanTags.GYRE -> {
                    if (TerrainDiffusionConfig.oceanKelpGyres()) gyreColumn(level, p, x, y, z, rnd);
                }
                case OceanTags.SEAMOUNT -> rockTop(level, p, x, y, z, rnd, OceanTags.has(t, OceanTags.WARM));
                case OceanTags.RIDGE -> ridgeColumn(level, p, x, y, z, rnd);
                case OceanTags.TRENCH -> trenchColumn(level, p, x, y, z, rnd, OceanTags.has(t, OceanTags.WARM));
                case OceanTags.DROPOFF -> dropoffColumn(level, p, x, y, z, rnd, OceanTags.has(t, OceanTags.WARM));
                case OceanTags.ABYSS -> {
                    if (TerrainDiffusionConfig.oceanAbyssalGlow()) abyssColumn(level, p, x, y, z, rnd);
                }
                default -> {
                }
            }
            if (OceanTags.has(t, OceanTags.VOLCANIC) && TerrainDiffusionConfig.oceanVolcanicCoasts()) {
                volcanicColumn(level, p, x, y, z, rnd, f);
            }
        }
        if (anyCoast && TerrainDiffusionConfig.oceanFjordCliffs()) cliffFaces(level, p, x0, z0, floor, tags);
        if (anyStack && TerrainDiffusionConfig.oceanSeaStacks()) arches(level, p, x0, z0, seed);
        if (anyCold && TerrainDiffusionConfig.oceanIcebergs()) icebergs(level, p, x0, z0, seed, tags, floor);
        if (anyDeep && TerrainDiffusionConfig.oceanVents()) vents(level, p, x0, z0, seed, tags, floor);
        if (anyCoast && TerrainDiffusionConfig.oceanSeaCaves()) seaCave(level, p, x0, z0, seed, floor, tags);
    }

    // -------------------------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------------------------

    static boolean water(BlockState s) {
        return s.is(Blocks.WATER);
    }

    /** Loose sediment and soil the passes may replace. */
    static boolean soft(BlockState s) {
        return s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.DIRT) || s.is(Blocks.GRASS_BLOCK)
                || s.is(Blocks.CLAY) || s.is(Blocks.MUD) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.SANDSTONE) || s.is(Blocks.PODZOL)
                || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.MYCELIUM) || s.is(Blocks.SUSPICIOUS_SAND) || s.is(Blocks.SUSPICIOUS_GRAVEL);
    }

    static boolean solidRock(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !soft(s) && s.isSolid();
    }

    static BlockState wl(Block b) {
        BlockState s = b.defaultBlockState();
        return s.hasProperty(BlockStateProperties.WATERLOGGED) ? s.setValue(BlockStateProperties.WATERLOGGED, true) : s;
    }

    static void set(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState s) {
        level.setBlock(p.set(x, y, z), s, 2);
    }

    /** Clears plants above (x, y, z) so a replaced surface never holds floating grass. */
    static void clearAbove(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z) {
        for (int k = 1; k <= 2; k++) {
            BlockState s = level.getBlockState(p.set(x, y + k, z));
            if (s.isAir() || !s.getFluidState().isEmpty() && !s.is(Blocks.SEAGRASS) && !s.is(Blocks.TALL_SEAGRASS)) return;
            if (s.canBeReplaced() || s.is(BlockTags.FLOWERS) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS)) {
                level.setBlock(p, y + k < SEA ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            } else {
                return;
            }
        }
    }

    // -------------------------------------------------------------------------------------------
    // Column passes
    // -------------------------------------------------------------------------------------------

    private static final BlockState[] KARST = {
            Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.CALCITE.defaultBlockState(),
            Blocks.STONE.defaultBlockState(), Blocks.TUFF.defaultBlockState(), Blocks.DIORITE.defaultBlockState()};

    /** Sea stacks: banded rock all the way up, a cap of moss or grass, never sand pillars. */
    private static void stackColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd) {
        if (!TerrainDiffusionConfig.oceanSeaStacks()) return;
        int bottom = Math.max(level.getMinY() + 1, y - 40);
        for (int yy = y; yy >= bottom; yy--) {
            BlockState s = level.getBlockState(p.set(x, yy, z));
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            if (!soft(s) && !s.is(Blocks.STONE) && !s.is(Blocks.DEEPSLATE)) {
                if (yy < y - 6) break;
                continue;
            }
            int band = Math.floorMod(yy + (int) (OceanBathymetry.u01(x * 31L + z, 0) * 2), 9) / 2;
            set(level, p, x, yy, z, KARST[Math.min(KARST.length - 1, band + (yy % 3 == 0 ? 1 : 0))]);
        }
        if (y >= SEA + 2) {
            clearAbove(level, p, x, y, z);
            set(level, p, x, y, z, rnd.nextFloat() < 0.55f ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
            if (rnd.nextFloat() < 0.18f && level.getBlockState(p.set(x, y + 1, z)).isAir()) {
                set(level, p, x, y + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
            }
        }
    }

    /** Salt marsh: mud, packed mud and coarse dirt, seagrass in the channels, tussocks and driftwood. */
    private static void marshColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd) {
        if (!TerrainDiffusionConfig.oceanMarshes()) return;
        BlockState top = level.getBlockState(p.set(x, y, z));
        if (!soft(top) && !top.is(Blocks.STONE)) return;
        clearAbove(level, p, x, y, z);
        boolean wet = water(level.getBlockState(p.set(x, y + 1, z)));
        float n = OceanBathymetry.u01(OceanBathymetry.hash(0, x >> 2, z >> 2, 0xB0B), 0);
        BlockState s = wet ? Blocks.MUD.defaultBlockState()
                : n < 0.45f ? Blocks.MUD.defaultBlockState()
                : n < 0.7f ? Blocks.PACKED_MUD.defaultBlockState()
                : n < 0.85f ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        set(level, p, x, y, z, s);
        set(level, p, x, y - 1, z, Blocks.MUD.defaultBlockState());
        if (wet) {
            if (rnd.nextFloat() < 0.35f) set(level, p, x, y + 1, z, Blocks.SEAGRASS.defaultBlockState());
            return;
        }
        float r = rnd.nextFloat();
        if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.MUD)) {
            if (r < 0.10f && level.getBlockState(p.set(x, y + 2, z)).isAir()) {
                set(level, p, x, y + 1, z, Blocks.TALL_GRASS.defaultBlockState());
                set(level, p, x, y + 2, z, Blocks.TALL_GRASS.defaultBlockState()
                        .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            } else if (r < 0.30f) {
                set(level, p, x, y + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
            }
        }
        if (r > 0.994f) driftwood(level, p, x, y + 1, z, rnd, false);
    }

    /** A fallen log of 2-4 blocks, optionally floating at the water line, sometimes mossy. */
    private static void driftwood(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd, boolean floating) {
        boolean alongX = rnd.nextBoolean();
        int len = 2 + rnd.nextInt(3);
        Block log = rnd.nextBoolean() ? Blocks.STRIPPED_OAK_LOG : (rnd.nextBoolean() ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.MANGROVE_LOG);
        BlockState s = log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
        int cx = x & ~15, cz = z & ~15;
        for (int k = 0; k < len; k++) {
            int xx = alongX ? x + k : x, zz = alongX ? z : z + k;
            if ((xx & ~15) != cx || (zz & ~15) != cz) break;
            BlockState here = level.getBlockState(p.set(xx, y, zz));
            if (floating ? !water(here) : !here.isAir() && !here.canBeReplaced()) break;
            set(level, p, xx, y, zz, s);
            if (rnd.nextFloat() < 0.5f && level.getBlockState(p.set(xx, y + 1, zz)).isAir()) {
                set(level, p, xx, y + 1, zz, Blocks.MOSS_CARPET.defaultBlockState());
            }
        }
    }

    private static void barrierColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd) {
        if (!TerrainDiffusionConfig.oceanBarrierIslands()) return;
        BlockState top = level.getBlockState(p.set(x, y, z));
        if (!soft(top)) return;
        clearAbove(level, p, x, y, z);
        for (int k = 0; k < 4; k++) {
            BlockState s = level.getBlockState(p.set(x, y - k, z));
            if (soft(s) || s.is(Blocks.STONE)) set(level, p, x, y - k, z, k < 3 ? Blocks.SAND.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState());
        }
        if (y >= SEA && level.getBlockState(p.set(x, y + 1, z)).isAir()) {
            float r = rnd.nextFloat();
            if (r < 0.04f) set(level, p, x, y + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
            else if (r < 0.045f) driftwood(level, p, x, y + 1, z, rnd, false);
        }
    }

    private static final Block[] CORAL_BLOCKS = {Blocks.BRAIN_CORAL_BLOCK, Blocks.TUBE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK,
            Blocks.FIRE_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK};
    private static final Block[] CORAL_WALL_FANS = {Blocks.BRAIN_CORAL_WALL_FAN, Blocks.TUBE_CORAL_WALL_FAN,
            Blocks.HORN_CORAL_WALL_FAN, Blocks.FIRE_CORAL_WALL_FAN, Blocks.BUBBLE_CORAL_WALL_FAN};
    private static final Block[] CORALS = {Blocks.BRAIN_CORAL, Blocks.TUBE_CORAL, Blocks.HORN_CORAL, Blocks.FIRE_CORAL,
            Blocks.BUBBLE_CORAL, Blocks.BRAIN_CORAL_FAN, Blocks.TUBE_CORAL_FAN};

    /** Atoll: a sand rim with coral on its flanks, a sandy lagoon with seagrass and sea pickles. */
    private static void atollColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd, boolean rim) {
        if (!TerrainDiffusionConfig.oceanAtolls()) return;
        BlockState top = level.getBlockState(p.set(x, y, z));
        if (!soft(top) && !top.is(Blocks.STONE)) return;
        clearAbove(level, p, x, y, z);
        boolean underwater = y < SEA - 1;
        if (rim && underwater && rnd.nextFloat() < 0.6f) {
            set(level, p, x, y, z, CORAL_BLOCKS[rnd.nextInt(CORAL_BLOCKS.length)].defaultBlockState());
            if (rnd.nextFloat() < 0.4f && water(level.getBlockState(p.set(x, y + 1, z)))) {
                set(level, p, x, y + 1, z, wl(CORALS[rnd.nextInt(CORALS.length)]));
            }
            return;
        }
        set(level, p, x, y, z, Blocks.SAND.defaultBlockState());
        set(level, p, x, y - 1, z, Blocks.SAND.defaultBlockState());
        if (underwater && water(level.getBlockState(p.set(x, y + 1, z)))) {
            float r = rnd.nextFloat();
            if (r < 0.25f) set(level, p, x, y + 1, z, Blocks.SEAGRASS.defaultBlockState());
            else if (r < 0.30f) set(level, p, x, y + 1, z, wl(Blocks.SEA_PICKLE).setValue(SeaPickleBlock.PICKLES, 1 + rnd.nextInt(4)));
        } else if (!underwater && rnd.nextFloat() < 0.03f && level.getBlockState(p.set(x, y + 1, z)).isAir()) {
            set(level, p, x, y + 1, z, Blocks.DEAD_BUSH.defaultBlockState());
        }
    }

    /** Kelp gyre: kelp to the surface, seagrass, lily pads and floating mats of mossy driftwood. */
    private static void gyreColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd) {
        if (!water(level.getBlockState(p.set(x, y + 1, z)))) return;
        float r = rnd.nextFloat();
        if (r < 0.62f) {
            int topY = SEA - 1 - (rnd.nextFloat() < 0.3f ? 1 : 0);
            for (int yy = y + 1; yy <= topY; yy++) {
                if (!water(level.getBlockState(p.set(x, yy, z)))) return;
                set(level, p, x, yy, z, yy == topY ? Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, 25)
                        : Blocks.KELP_PLANT.defaultBlockState());
            }
        } else if (r < 0.80f) {
            set(level, p, x, y + 1, z, Blocks.SEAGRASS.defaultBlockState());
        }
        float m = rnd.nextFloat();
        if (m < 0.10f) {
            if (water(level.getBlockState(p.set(x, SEA - 1, z))) && level.getBlockState(p.set(x, SEA, z)).isAir()) {
                set(level, p, x, SEA, z, Blocks.LILY_PAD.defaultBlockState());
            }
        } else if (m < 0.106f) {
            driftwood(level, p, x, SEA - 1, z, rnd, true);
        }
    }

    /** Volcanic rock on seamounts: tuff, basalt and andesite; coral where the water is warm and shallow. */
    private static void rockTop(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd, boolean warm) {
        for (int k = 0; k < 3; k++) {
            BlockState s = level.getBlockState(p.set(x, y - k, z));
            if (!soft(s)) break;
            float r = rnd.nextFloat();
            set(level, p, x, y - k, z, r < 0.4f ? Blocks.TUFF.defaultBlockState() : r < 0.75f ? Blocks.BASALT.defaultBlockState() : Blocks.ANDESITE.defaultBlockState());
        }
        if (warm && y > SEA - 16 && rnd.nextFloat() < 0.3f && water(level.getBlockState(p.set(x, y + 1, z)))) {
            set(level, p, x, y, z, CORAL_BLOCKS[rnd.nextInt(CORAL_BLOCKS.length)].defaultBlockState());
            if (rnd.nextFloat() < 0.5f) set(level, p, x, y + 1, z, wl(CORALS[rnd.nextInt(CORALS.length)]));
        }
    }

    private static void ridgeColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd) {
        BlockState s = level.getBlockState(p.set(x, y, z));
        if (s.isAir() || !s.getFluidState().isEmpty()) return;
        float r = rnd.nextFloat();
        set(level, p, x, y, z, r < 0.05f ? Blocks.MAGMA_BLOCK.defaultBlockState()
                : r < 0.55f ? Blocks.BASALT.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState());
        set(level, p, x, y - 1, z, Blocks.BASALT.defaultBlockState());
    }

    /** Trench floors: basalt and blackstone, magma vents with rising plumes, basalt and obsidian pillars. */
    private static void trenchColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd, boolean warm) {
        BlockState s = level.getBlockState(p.set(x, y, z));
        if (s.isAir() || !s.getFluidState().isEmpty()) return;
        if (!water(level.getBlockState(p.set(x, y + 1, z)))) {
            if (warm && TerrainDiffusionConfig.oceanCoralWalls()) coralWall(level, p, x, y, z, rnd);
            return;
        }
        float r = rnd.nextFloat();
        if (r < 0.015f) {
            // Hydrothermal plume: soul sand lifts a bubble column to the surface.
            set(level, p, x, y, z, Blocks.SOUL_SAND.defaultBlockState());
            plume(level, p, x, y + 1, z);
            return;
        }
        if (r < 0.022f) {
            int h = 4 + rnd.nextInt(11);
            BlockState pillar = rnd.nextFloat() < 0.25f ? Blocks.OBSIDIAN.defaultBlockState()
                    : Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
            for (int k = 1; k <= h; k++) {
                if (!water(level.getBlockState(p.set(x, y + k, z)))) break;
                set(level, p, x, y + k, z, pillar);
            }
            return;
        }
        set(level, p, x, y, z, r < 0.08f ? Blocks.MAGMA_BLOCK.defaultBlockState()
                : r < 0.5f ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState());
    }

    /** A bubble column from (x, y, z) up to the surface, through water only. */
    static void plume(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z) {
        BlockState up = Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false);
        for (int yy = y; yy < SEA; yy++) {
            if (!water(level.getBlockState(p.set(x, yy, z)))) break;
            set(level, p, x, yy, z, up);
        }
    }

    /**
     * Drop-offs: the wall below the shelf edge turns to calcite and diorite ("limestone"), with coral
     * fans and sea pickles down it in warm water.
     */
    private static void dropoffColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd, boolean warm) {
        int lo = Math.max(level.getMinY() + 2, y - 28);
        for (int yy = y; yy >= lo; yy--) {
            BlockState s = level.getBlockState(p.set(x, yy, z));
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            boolean exposed = false;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (water(level.getBlockState(p.set(x + d.getStepX(), yy, z + d.getStepZ())))) {
                    exposed = true;
                    break;
                }
            }
            if (!exposed && yy != y) continue;
            float n = OceanBathymetry.u01(x * 7919L + yy * 31L + z, 1);
            set(level, p, x, yy, z, n < 0.6f ? Blocks.CALCITE.defaultBlockState() : n < 0.85f ? Blocks.DIORITE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        }
        if (warm && TerrainDiffusionConfig.oceanCoralWalls()) coralWall(level, p, x, y, z, rnd);
    }

    /** Coral fans on the water side of a column's exposed faces, down to 30 blocks below its top. */
    private static void coralWall(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd) {
        int lo = Math.max(level.getMinY() + 2, y - 30);
        int cx = x & ~15, cz = z & ~15;
        for (int yy = y; yy >= lo; yy--) {
            BlockState s = level.getBlockState(p.set(x, yy, z));
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int nx = x + d.getStepX(), nz = z + d.getStepZ();
                if ((nx & ~15) != cx || (nz & ~15) != cz) continue;
                if (!water(level.getBlockState(p.set(nx, yy, nz)))) continue;
                float r = rnd.nextFloat();
                if (r < 0.22f) {
                    set(level, p, nx, yy, nz, wl(CORAL_WALL_FANS[rnd.nextInt(CORAL_WALL_FANS.length)]).setValue(BaseCoralWallFanBlock.FACING, d));
                } else if (r < 0.27f) {
                    set(level, p, x, yy, z, CORAL_BLOCKS[rnd.nextInt(CORAL_BLOCKS.length)].defaultBlockState());
                }
            }
        }
        if (water(level.getBlockState(p.set(x, y + 1, z))) && rnd.nextFloat() < 0.15f) {
            set(level, p, x, y + 1, z, wl(Blocks.SEA_PICKLE).setValue(SeaPickleBlock.PICKLES, 1 + rnd.nextInt(4)));
        }
    }

    /** Bioluminescent abyssal plain: glow lichen, sea pickles, sculk veins, rare glowing stalks. */
    private static void abyssColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(x, y + 1, z);
        if (!water(level.getBlockState(q))) return;
        BlockState floorState = level.getBlockState(p.set(x, y, z));
        if (floorState.isAir() || !floorState.getFluidState().isEmpty()) return;
        // Patchy: glow comes in fields, not evenly.
        float patch = OceanBathymetry.u01(OceanBathymetry.hash(0, x >> 3, z >> 3, 0x6107), 0);
        if (patch > 0.55f) return;
        float r = rnd.nextFloat();
        if (r < 0.10f) {
            set(level, p, x, y + 1, z, wl(Blocks.GLOW_LICHEN).setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true));
        } else if (r < 0.16f) {
            set(level, p, x, y + 1, z, wl(Blocks.SEA_PICKLE).setValue(SeaPickleBlock.PICKLES, 2 + rnd.nextInt(3)));
        } else if (r < 0.22f) {
            set(level, p, x, y + 1, z, wl(Blocks.SCULK_VEIN).setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true));
        } else if (r < 0.225f) {
            // Glowing stalk: a thin prismarine stem with a sea lantern bulb.
            int h = 3 + rnd.nextInt(6);
            for (int k = 1; k <= h; k++) {
                if (!water(level.getBlockState(p.set(x, y + k, z)))) return;
                set(level, p, x, y + k, z, k == h ? Blocks.SEA_LANTERN.defaultBlockState() : wl(Blocks.PRISMARINE_WALL));
            }
        } else if (r < 0.30f) {
            set(level, p, x, y, z, rnd.nextBoolean() ? Blocks.MUD.defaultBlockState() : Blocks.CLAY.defaultBlockState());
        }
    }

    private static final Block[] BLACK_SAND = {Blocks.CONCRETE_POWDER.pick(net.minecraft.world.item.DyeColor.BLACK), Blocks.BLACKSTONE, Blocks.BASALT, Blocks.TUFF,
            Blocks.CONCRETE_POWDER.pick(net.minecraft.world.item.DyeColor.BLACK), Blocks.GRAVEL};

    /** Black sand beaches, magma cracks and underwater pillow lava where the coast is volcanic. */
    private static void volcanicColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, RandomSource rnd, int f) {
        if (y > SEA + 8) return;
        BlockState top = level.getBlockState(p.set(x, y, z));
        if (!soft(top)) return;
        clearAbove(level, p, x, y, z);
        boolean underwater = y < SEA - 1;
        if (underwater && (f == OceanTags.SHELF || f == OceanTags.DROPOFF || f == OceanTags.SEAMOUNT)) {
            // Pillow lava: rounded basalt lumps on the floor.
            set(level, p, x, y, z, rnd.nextFloat() < 0.1f ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState());
            if (rnd.nextFloat() < 0.12f && water(level.getBlockState(p.set(x, y + 1, z)))) set(level, p, x, y + 1, z, Blocks.SMOOTH_BASALT.defaultBlockState());
            return;
        }
        for (int k = 0; k < 3; k++) {
            BlockState s = level.getBlockState(p.set(x, y - k, z));
            if (!soft(s)) break;
            set(level, p, x, y - k, z, BLACK_SAND[rnd.nextInt(BLACK_SAND.length)].defaultBlockState());
        }
        // Thin steaming cracks of magma along a noise line.
        float crack = Math.abs((float) Math.sin(x * 0.21 + Math.sin(z * 0.13) * 2.0) + (float) Math.sin(z * 0.17) * 0.4f);
        if (!underwater && crack < 0.05f) set(level, p, x, y, z, Blocks.MAGMA_BLOCK.defaultBlockState());
    }

    /**
     * Steep coasts: sand, gravel and grass on cliff faces next to the sea become diorite, andesite
     * and stone, so mountains meet the water as rock walls rather than sand slopes.
     */
    private static void cliffFaces(WorldGenLevel level, BlockPos.MutableBlockPos p, int x0, int z0, int[] floor, int[] tags) {
        for (int i = 0; i < 256; i++) {
            int lx = i & 15, lz = i >> 4;
            int y = floor[i];
            if (y < SEA - 4 || y > SEA + 60) continue;
            int steep = 0;
            if (lx > 0) steep = Math.max(steep, Math.abs(y - floor[i - 1]));
            if (lx < 15) steep = Math.max(steep, Math.abs(y - floor[i + 1]));
            if (lz > 0) steep = Math.max(steep, Math.abs(y - floor[i - 16]));
            if (lz < 15) steep = Math.max(steep, Math.abs(y - floor[i + 16]));
            if (steep < 4) continue;
            // Only near the water: a sea column within 6 blocks in the chunk.
            boolean sea = false;
            for (int k = 0; k < 256 && !sea; k += 1) {
                int ox = k & 15, oz = k >> 4;
                if (Math.abs(ox - lx) > 6 || Math.abs(oz - lz) > 6) continue;
                sea = floor[k] < SEA - 2;
            }
            if (!sea) continue;
            int x = x0 + lx, z = z0 + lz;
            for (int k = 0; k < 5; k++) {
                BlockState s = level.getBlockState(p.set(x, y - k, z));
                if (!soft(s)) continue;
                float n = OceanBathymetry.u01(x * 31L + (y - k) * 17L + z, 2);
                if (k == 0) clearAbove(level, p, x, y, z);
                set(level, p, x, y - k, z, n < 0.45f ? Blocks.DIORITE.defaultBlockState() : n < 0.8f ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState());
            }
        }
    }

    // -------------------------------------------------------------------------------------------
    // Cell features
    // -------------------------------------------------------------------------------------------

    /** Sea arches and tidal caves through some of the stacks whose centre is in this chunk. */
    private static void arches(WorldGenLevel level, BlockPos.MutableBlockPos p, int x0, int z0, long seed) {
        int scale = WorldScaleManager.getCurrentScale();
        List<OceanBathymetry.Pillar> pillars = OceanBathymetry.pillars(seed, x0 - 8, z0 - 8, x0 + 23, z0 + 23, scale);
        for (OceanBathymetry.Pillar pl : pillars) {
            if (pl.r() < 3.4f || OceanBathymetry.u01(pl.hash(), 9) > 0.45f) continue;
            float ang = OceanBathymetry.u01(pl.hash(), 10) * 6.2832f;
            float dx = (float) Math.cos(ang), dz = (float) Math.sin(ang);
            boolean cave = OceanBathymetry.u01(pl.hash(), 11) < 0.4f;
            int half = (int) Math.ceil(pl.r() + 3);
            int yBot = SEA - 3, yTop = SEA + 3 + (int) (OceanBathymetry.u01(pl.hash(), 12) * 3);
            for (int x = (int) pl.x() - half; x <= (int) pl.x() + half; x++) {
                for (int z = (int) pl.z() - half; z <= (int) pl.z() + half; z++) {
                    if (x < x0 || x > x0 + 15 || z < z0 || z > z0 + 15) continue;
                    float rx = x + 0.5f - pl.x(), rz = z + 0.5f - pl.z();
                    float along = rx * dx + rz * dz, across = -rx * dz + rz * dx;
                    float rad = (float) Math.sqrt(rx * rx + rz * rz);
                    for (int y = yBot; y <= yTop + 2; y++) {
                        float vy = (y - (yBot + yTop) * 0.5f) / ((yTop - yBot) * 0.5f + 0.5f);
                        boolean tunnel = Math.abs(across) < 1.7f * Math.sqrt(Math.max(0, 1 - vy * vy)) + 0.2f && Math.abs(vy) <= 1f;
                        boolean chamber = cave && rad < pl.r() - 1.2f && Math.abs(vy) < 0.9f;
                        if (!tunnel && !chamber) continue;
                        BlockState s = level.getBlockState(p.set(x, y, z));
                        if (s.isAir() || !s.getFluidState().isEmpty()) continue;
                        set(level, p, x, y, z, y < SEA ? Blocks.WATER.defaultBlockState() : Blocks.CAVE_AIR.defaultBlockState());
                    }
                    if (Math.abs(along) > half) continue;
                }
            }
        }
    }

    /** Icebergs in cold seas: tiered packed-ice bergs with blue ice veins and deep keels. */
    private static void icebergs(WorldGenLevel level, BlockPos.MutableBlockPos p, int x0, int z0, long seed, int[] tags, int[] floor) {
        int gx0 = Math.floorDiv(x0 - 40, BERG_CELL), gx1 = Math.floorDiv(x0 + 55, BERG_CELL);
        int gz0 = Math.floorDiv(z0 - 40, BERG_CELL), gz1 = Math.floorDiv(z0 + 55, BERG_CELL);
        for (int gx = gx0; gx <= gx1; gx++) {
            for (int gz = gz0; gz <= gz1; gz++) {
                long h = OceanBathymetry.hash(seed, gx, gz, 0x1CEBL);
                if (OceanBathymetry.u01(h, 0) > 0.4f) continue;
                float R = 7f + 15f * OceanBathymetry.u01(h, 3);
                float px = (gx + 0.5f) * BERG_CELL + (OceanBathymetry.u01(h, 1) - 0.5f) * (BERG_CELL - 2 * R - 8);
                float pz = (gz + 0.5f) * BERG_CELL + (OceanBathymetry.u01(h, 2) - 0.5f) * (BERG_CELL - 2 * R - 8);
                int lxC = (int) px - x0, lzC = (int) pz - z0;
                // The berg needs cold open water at its centre; decided from this chunk only if the centre is here,
                // otherwise from the column of this chunk nearest to it (both chunks agree when the centre is cold sea).
                if (!coldSeaAt(px, pz, seed)) continue;
                float H = 6f + 16f * OceanBathymetry.u01(h, 4);
                float tier = 3f + 2f * OceanBathymetry.u01(h, 5);
                float stretch = 0.7f + 0.6f * OceanBathymetry.u01(h, 6);
                float rot = OceanBathymetry.u01(h, 7) * 3.1416f;
                float cs = (float) Math.cos(rot), sn = (float) Math.sin(rot);
                for (int i = 0; i < 256; i++) {
                    int x = x0 + (i & 15), z = z0 + (i >> 4);
                    float rx = x + 0.5f - px, rz = z + 0.5f - pz;
                    float ax = (rx * cs + rz * sn) / stretch, az = -rx * sn + rz * cs;
                    float ang = (float) Math.atan2(az, ax);
                    float wob = 1f + 0.18f * (float) Math.sin(3 * ang + 7 * OceanBathymetry.u01(h, 8)) + 0.1f * (float) Math.sin(7 * ang);
                    float q = (float) Math.sqrt(ax * ax + az * az) / (R * wob);
                    if (q >= 1f) continue;
                    if (floor[i] >= SEA - 2) continue;
                    float above = H * (1f - (float) Math.pow(q, 1.4f));
                    above = (float) Math.floor(above / tier) * tier + (q < 0.3f ? 2 : 0);
                    int top = SEA - 1 + Math.max(1, Math.round(above));
                    int keel = Math.max(10, (int) ((32f + H) * (1f - q * q)));
                    int bottom = Math.max(floor[i] + 1, SEA - 1 - keel);
                    for (int y = bottom; y <= top; y++) {
                        BlockState s = level.getBlockState(p.set(x, y, z));
                        if (!s.isAir() && !water(s) && !s.is(Blocks.ICE) && !s.is(Blocks.SNOW)) continue;
                        float vein = OceanBathymetry.u01(OceanBathymetry.hash(h, x >> 1, (z >> 1) + (y >> 2) * 977, 0xB1E), 0);
                        BlockState b = vein < 0.12f ? Blocks.BLUE_ICE.defaultBlockState()
                                : y == top && above > 2 ? Blocks.SNOW_BLOCK.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState();
                        set(level, p, x, y, z, b);
                    }
                }
                if (lxC < -40 || lzC < -40) continue;
            }
        }
        // Pressure ridges: low walls of packed ice on the frozen surface of shallow cold water.
        for (int i = 0; i < 256; i++) {
            int t = tags[i];
            if (!OceanTags.has(t, OceanTags.COLD) || OceanTags.feature(t) != OceanTags.SHELF) continue;
            int x = x0 + (i & 15), z = z0 + (i >> 4);
            float ridge = Math.abs((float) Math.sin(x * 0.05 + Math.sin(z * 0.031) * 3.0 + seed % 97));
            if (ridge > 0.04f) continue;
            int hgt = 1 + (int) (OceanBathymetry.u01(x * 131L + z, 4) * 3);
            for (int y = SEA - 1; y < SEA - 1 + hgt; y++) {
                BlockState s = level.getBlockState(p.set(x, y, z));
                if (s.isAir() || water(s) || s.is(Blocks.ICE)) set(level, p, x, y, z, Blocks.PACKED_ICE.defaultBlockState());
            }
        }
    }

    /** Whether the terrain tile says the column at (px, pz) is cold open sea (used to place a berg). */
    static boolean coldSeaAt(float px, float pz, long seed) {
        int x = (int) Math.floor(px), z = (int) Math.floor(pz);
        int size = TerrainDiffusionConfig.tileSize();
        int shift = Integer.numberOfTrailingZeros(size);
        int tx = (x >> shift) << shift, tz = (z >> shift) << shift;
        LocalTerrainProvider.HeightmapData data = LocalTerrainProvider.getInstance().fetchHeightmap(tz, tx, tz + size, tx + size);
        if (data == null || data.oceanTags == null) return false;
        int t = data.oceanTag(z - tz, x - tx);
        int f = OceanTags.feature(t);
        return OceanTags.has(t, OceanTags.COLD) && (f == OceanTags.SHELF || f == OceanTags.DEEP || f == OceanTags.DROPOFF
                || f == OceanTags.ABYSS || f == OceanTags.RIDGE || f == OceanTags.SEAMOUNT);
    }

    /** Hydrothermal vent fields and brine pools on deep floors. */
    private static void vents(WorldGenLevel level, BlockPos.MutableBlockPos p, int x0, int z0, long seed, int[] tags, int[] floor) {
        int gx0 = Math.floorDiv(x0 - 16, VENT_CELL), gx1 = Math.floorDiv(x0 + 31, VENT_CELL);
        int gz0 = Math.floorDiv(z0 - 16, VENT_CELL), gz1 = Math.floorDiv(z0 + 31, VENT_CELL);
        for (int gx = gx0; gx <= gx1; gx++) {
            for (int gz = gz0; gz <= gz1; gz++) {
                long h = OceanBathymetry.hash(seed, gx, gz, 0x7E47L);
                if (OceanBathymetry.u01(h, 0) > 0.3f) continue;
                float px = (gx + 0.2f + 0.6f * OceanBathymetry.u01(h, 1)) * VENT_CELL;
                float pz = (gz + 0.2f + 0.6f * OceanBathymetry.u01(h, 2)) * VENT_CELL;
                float R = 5f + 5f * OceanBathymetry.u01(h, 3);
                boolean brine = OceanBathymetry.u01(h, 4) < 0.45f;
                for (int i = 0; i < 256; i++) {
                    int x = x0 + (i & 15), z = z0 + (i >> 4);
                    float dx = x + 0.5f - px, dz = z + 0.5f - pz;
                    float q = (float) Math.sqrt(dx * dx + dz * dz) / R;
                    if (q > 1.6f) continue;
                    int f = OceanTags.feature(tags[i]);
                    if (f != OceanTags.DEEP && f != OceanTags.ABYSS && f != OceanTags.TRENCH && f != OceanTags.RIDGE) continue;
                    int y = floor[i];
                    if (y > SEA - 25 || !water(level.getBlockState(p.set(x, y + 1, z)))) continue;
                    long ch = OceanBathymetry.hash(h, x, z, 0xC0L);
                    float r = OceanBathymetry.u01(ch, 0);
                    if (brine) {
                        if (q < 1f) {
                            // Basin: two blocks down, dark floor, magma heart, soul sand ring lifting plumes.
                            set(level, p, x, y, z, Blocks.WATER.defaultBlockState());
                            BlockState bed = q < 0.25f ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                    : q < 0.55f && r < 0.25f ? Blocks.SOUL_SAND.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState();
                            set(level, p, x, y - 1, z, bed);
                            set(level, p, x, y - 2, z, Blocks.BLACKSTONE.defaultBlockState());
                            if (bed.is(Blocks.SOUL_SAND)) plume(level, p, x, y, z);
                        } else {
                            BlockState rim = r < 0.04f ? Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState()
                                    : r < 0.10f ? Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState()
                                    : r < 0.13f ? Blocks.DEEPSLATE_LAPIS_ORE.defaultBlockState()
                                    : r < 0.6f ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState();
                            set(level, p, x, y, z, rim);
                            if (r > 0.85f) set(level, p, x, y + 1, z, wl(Blocks.GLOW_LICHEN).setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true));
                        }
                    } else {
                        // Vent field: basalt chimneys topped with magma, blackstone floor, plumes, lichen.
                        set(level, p, x, y, z, r < 0.5f ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState());
                        if (q < 1f && r < 0.07f) {
                            int hgt = 3 + (int) (OceanBathymetry.u01(ch, 1) * 9 * (1.2f - q));
                            for (int k = 1; k <= hgt; k++) {
                                if (!water(level.getBlockState(p.set(x, y + k, z)))) break;
                                set(level, p, x, y + k, z, k == hgt ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                        : Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                            }
                        } else if (q < 1f && r < 0.11f) {
                            set(level, p, x, y, z, Blocks.SOUL_SAND.defaultBlockState());
                            plume(level, p, x, y + 1, z);
                        } else if (r < 0.2f) {
                            set(level, p, x, y + 1, z, wl(Blocks.GLOW_LICHEN).setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true));
                        } else if (q < 0.7f && r < 0.215f) {
                            set(level, p, x, y, z, r < 0.205f ? Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState() : Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState());
                        }
                    }
                }
            }
        }
    }

    /**
     * Sea caves: about one coastal chunk in 12 with a cliff at the water line gets a wave-cut cave,
     * flooded below sea level with an air pocket above, dripstone on the ceiling and sometimes a
     * blowhole shaft up to the cliff top with a bubble plume under it.
     */
    private static void seaCave(WorldGenLevel level, BlockPos.MutableBlockPos p, int x0, int z0, long seed, int[] floor, int[] tags) {
        long h = OceanBathymetry.hash(seed, x0 >> 4, z0 >> 4, 0x5EACAL);
        if (OceanBathymetry.u01(h, 0) > 0.09f) return;
        // A cliff column: land at least 9 above the sea with open water within 3 blocks.
        int best = -1;
        int dirX = 0, dirZ = 0;
        for (int i = 0; i < 256 && best < 0; i++) {
            int lx = i & 15, lz = i >> 4;
            if (floor[i] < SEA + 9) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int k = 3;
                int nx = lx + d.getStepX() * k, nz = lz + d.getStepZ() * k;
                if (nx < 0 || nx > 15 || nz < 0 || nz > 15) continue;
                if (floor[nz * 16 + nx] < SEA - 2) {
                    best = i;
                    dirX = -d.getStepX();
                    dirZ = -d.getStepZ();
                    break;
                }
            }
        }
        if (best < 0) return;
        int sx = x0 + (best & 15), sz = z0 + (best >> 4);
        int len = 10 + (int) (OceanBathymetry.u01(h, 1) * 9);
        int rw = 3, rh = 3;
        int cy = SEA + 1;
        int minX = x0 - 8, maxX = x0 + 23, minZ = z0 - 8, maxZ = z0 + 23;
        RandomSource rnd = RandomSource.create(h);
        for (int s = -2; s <= len; s++) {
            int ax = sx + dirX * s, az = sz + dirZ * s;
            float taper = s > len - 4 ? (len - s) / 4f + 0.3f : 1f;
            for (int w = -rw - 1; w <= rw + 1; w++) {
                int x = ax + (dirZ != 0 ? w : 0), z = az + (dirX != 0 ? w : 0);
                if (x < minX || x > maxX || z < minZ || z > maxZ) continue;
                for (int dy = -rh; dy <= rh + 1; dy++) {
                    float ex = w / (rw * taper + 0.5f), ey = dy / (rh * taper + 0.5f);
                    if (ex * ex + ey * ey > 1f) continue;
                    int y = cy + dy;
                    BlockState st = level.getBlockState(p.set(x, y, z));
                    if (st.isAir() || st.is(Blocks.BEDROCK)) continue;
                    set(level, p, x, y, z, y < SEA ? Blocks.WATER.defaultBlockState() : Blocks.CAVE_AIR.defaultBlockState());
                }
                // Ceiling dripstone.
                int ceil = cy + rh + 1;
                if (s > 2 && rnd.nextFloat() < 0.12f && Math.abs(w) < rw) {
                    BlockState above = level.getBlockState(p.set(x, ceil + 1, z));
                    if (!above.isAir() && above.getFluidState().isEmpty() && level.getBlockState(p.set(x, ceil, z)).isAir()) {
                        set(level, p, x, ceil + 1, z, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
                        set(level, p, x, ceil, z, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN));
                    }
                }
            }
        }
        // Blowhole: a narrow shaft from the cave's back up through the cliff, with a plume beneath.
        if (OceanBathymetry.u01(h, 2) < 0.45f) {
            int bx = sx + dirX * (len - 3), bz = sz + dirZ * (len - 3);
            if (bx < minX || bx > maxX || bz < minZ || bz > maxZ) return;
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz);
            for (int y = cy; y <= top; y++) {
                for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                    BlockState st = level.getBlockState(p.set(bx + a, y, bz + b));
                    if (st.is(Blocks.BEDROCK)) continue;
                    set(level, p, bx + a, y, bz + b, Blocks.CAVE_AIR.defaultBlockState());
                }
            }
            int fy = cy - rh - 1;
            set(level, p, bx, fy, bz, Blocks.SOUL_SAND.defaultBlockState());
            plume(level, p, bx, fy + 1, bz);
        }
    }
}
