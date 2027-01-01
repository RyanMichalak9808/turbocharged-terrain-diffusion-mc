package com.github.xandergos.terraindiffusionmc.mountain;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.mountain.MountainCaves.Crystal;
import com.github.xandergos.terraindiffusionmc.mountain.MountainCaves.Room;
import com.github.xandergos.terraindiffusionmc.mountain.MountainCaves.Theme;
import com.github.xandergos.terraindiffusionmc.underlands.LodeRules;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * Places the blocks of the {@link MountainCaves} rooms that touch a chunk, dresses the plain caves
 * around them, and rolls for {@link CaveFinds}. Runs after the chunk's features.
 *
 * <p>Each chunk builds only its own columns from the room's plan. Lakes carry their own bed and rim, so
 * they hold water whatever caves lie next to them; falls are placed already flowing (a source block in
 * the roof over falling blocks that end in the lake), so nothing has to tick or spread.</p>
 */
public final class MountainCaveDecor {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("TTD-Mountain");
    /** Rock above sea level a column needs before its caves count as mountain caves. */
    static final int MOUNTAIN = 28;
    private static final int ACCENT_ATTEMPTS = 40;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
    private static final BlockState TUFF = Blocks.TUFF.defaultBlockState();
    private static final BlockState SMOOTH_BASALT = Blocks.SMOOTH_BASALT.defaultBlockState();
    private static final BlockState BASALT = Blocks.BASALT.defaultBlockState();
    private static final BlockState BLACKSTONE = Blocks.BLACKSTONE.defaultBlockState();
    /** Side of the grid cells that hold at most one lava vent each. */
    private static final int VENTS = 10;
    private static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
    private static final BlockState OBSIDIAN = Blocks.OBSIDIAN.defaultBlockState();
    private static final BlockState AMETHYST = Blocks.AMETHYST_BLOCK.defaultBlockState();
    private static final BlockState BUDDING = Blocks.BUDDING_AMETHYST.defaultBlockState();
    private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
    private static final BlockState MOSS_CARPET = Blocks.MOSS_CARPET.defaultBlockState();
    private static final BlockState CLAY = Blocks.CLAY.defaultBlockState();
    private static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();
    private static final BlockState PRISMARINE = Blocks.PRISMARINE.defaultBlockState();
    private static final BlockState GLOW_WATER = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState GLOW_GREEN = Blocks.VERDANT_FROGLIGHT.defaultBlockState();
    private static final BlockState GLOW_CRYSTAL = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
    private static final BlockState PICKLE = Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.WATERLOGGED, true);
    private static final BlockState[] BUDS = {Blocks.SMALL_AMETHYST_BUD.defaultBlockState(), Blocks.MEDIUM_AMETHYST_BUD.defaultBlockState(),
            Blocks.LARGE_AMETHYST_BUD.defaultBlockState(), Blocks.AMETHYST_CLUSTER.defaultBlockState()};
    /** Crystal shells, one pair of glass colours per palette. */
    private static final BlockState[][] GLASS = {
            glass(DyeColor.PURPLE, DyeColor.MAGENTA), glass(DyeColor.LIGHT_BLUE, DyeColor.CYAN),
            glass(DyeColor.MAGENTA, DyeColor.PINK), glass(DyeColor.BLUE, DyeColor.PURPLE)};

    private MountainCaveDecor() {
    }

    private static BlockState[] glass(DyeColor a, DyeColor b) {
        return new BlockState[]{Blocks.STAINED_GLASS.pick(a).defaultBlockState(), Blocks.STAINED_GLASS.pick(b).defaultBlockState()};
    }

    public static void decorate(WorldGenLevel level, ChunkAccess chunk, UnderlandsLayout layout, long worldSeed) {
        MountainCaves caves = MountainCaves.current();
        double finds = TerrainDiffusionConfig.caveFinds();
        if (caves == null && finds <= 0) return;
        int cx = chunk.getPos().getMinBlockX(), cz = chunk.getPos().getMinBlockZ();
        int low = layout.seaLevel() + 1, high = Integer.MIN_VALUE;
        for (int x = 1; x < 16; x += 7) {
            for (int z = 1; z < 16; z += 7) high = Math.max(high, chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z));
        }
        if (high < layout.seaLevel() + 12) return;
        List<Room> near = caves == null ? List.of() : caves.near(cx, cz, cx + 15, cz + 15);
        Room home = null;
        for (Room r : near) {
            if (r.maxX < cx || r.minX > cx + 15 || r.maxZ < cz || r.minZ > cz + 15) continue;
            room(level, chunk, r, cx, cz);
            if (home == null || r.theme != Theme.MAGMA) home = r;
        }
        if (high < layout.seaLevel() + MOUNTAIN) return;
        // Own random stream, so nothing else in the chunk changes when these are turned off.
        RandomSource random = RandomSource.create(MountainCaves.Rng.mix(worldSeed ^ 0x6361_7665L ^ (cx * 341873128712L) ^ (cz * 132897987541L)));
        if (caves != null) accents(level, chunk, near, random, cx, cz, low, high - 10);
        if (finds > 0 && random.nextDouble() < CaveFinds.CHANCE * finds * (home != null ? 2.5 : 1) && !com.github.xandergos.terraindiffusionmc.ironspire.SSites.around(cx >> 4, cz >> 4)) {
            CaveFinds.tryPlace(level, chunk, random, cx, cz, low, high - 10);
        }
    }

    // ------------------------------------------------------------------------------------------
    // Rooms

    private static void room(WorldGenLevel level, ChunkAccess chunk, Room r, int cx, int cz) {
        int x0 = Math.max(cx, r.minX), x1 = Math.min(cx + 15, r.maxX), z0 = Math.max(cz, r.minZ), z1 = Math.min(cz + 15, r.maxZ);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                float h = r.spread(x, z);
                if (h > 1.3f) continue;
                shell(level, r, p, x, z);
                if (r.theme == Theme.MAGMA) columns(level, r, p, x, z, h);
                if (r.hasLake()) lake(level, r, p, x, z);
                if (r.theme == Theme.MAGMA && h < 1.02f) vent(level, r, p, x, z);
            }
        }
        for (int[] f : r.falls) {
            if (f[0] >= cx && f[0] <= cx + 15 && f[1] >= cz && f[1] <= cz + 15) fall(level, r, p, f[0], f[1]);
        }
        for (Crystal c : r.crystals) crystal(level, r, c, p, cx, cz);
        if (r.theme == Theme.CRYSTAL) sprouts(level, r, p, x0, x1, z0, z1);
        if (r.theme == Theme.WATERFALL) greenery(level, r, p, x0, x1, z0, z1);
        if (cx <= r.x && r.x <= cx + 15 && cz <= r.z && r.z <= cz + 15 && TerrainDiffusionConfig.telemetryLogStructures()) {
            LOG.info("Mountain room: {}", r.describe());
        }
    }

    /** Repaints the plain rock around the room in the theme's stone. Ores stay visible. */
    private static void shell(WorldGenLevel level, Room r, BlockPos.MutableBlockPos p, int x, int z) {
        int top = (int) (r.floorY + r.height + 5);
        for (int y = r.floorY - 5; y <= top; y++) {
            float d = r.distance(x, y, z);
            if (d < -4 || d > 3) continue;
            BlockState s = level.getBlockState(p.set(x, y, z));
            if (!s.is(BlockTags.BASE_STONE_OVERWORLD) && !frozen(s) && !(r.theme == Theme.MAGMA && s.is(Blocks.DRIPSTONE_BLOCK))) continue;
            BlockState t = skin(r, x, y, z);
            if (t != null && t != s) level.setBlock(p, t, 2);
        }
    }

    /** Cold mountains cover their cave floors with snow and ice, which has no place in these rooms. */
    private static boolean frozen(BlockState s) {
        return s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW) || s.is(BlockTags.ICE);
    }

    private static BlockState skin(Room r, int x, int y, int z) {
        float h = hash(r, x, y, z);
        // Patches 6-10 blocks across, tilted, so the walls do not look like static.
        float patch = (float) (Math.sin(x * 0.55f + y * 0.31f + r.phase1) + Math.sin(z * 0.49f - y * 0.37f + r.phase2) + Math.sin((x + z) * 0.23f + y * 0.6f));
        switch (r.theme) {
            case CRYSTAL -> {
                if (patch > 1.3f) return h < 0.012f ? BUDDING : AMETHYST;
                if (patch > 0.2f) return h < 0.9f ? CALCITE : AMETHYST;
                return h < 0.7f ? SMOOTH_BASALT : null;
            }
            case WATERFALL -> {
                if (patch > 1.2f) return y < r.floorY + 6 ? MOSS : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                if (patch < -1.1f) return h < 0.75f ? PRISMARINE : TUFF;
                return h < 0.35f ? TUFF : h < 0.4f ? CALCITE : null;
            }
            default -> {
                if (patch > 1.2f && h < 0.55f) return MAGMA;
                if (patch > 0.1f) return h < 0.75f ? BLACKSTONE : SMOOTH_BASALT;
                return h < 0.8f ? BASALT : BLACKSTONE;
            }
        }
    }

    /** A lake column: bed, liquid and clear air above it; or the rim that holds it in. */
    private static void lake(WorldGenLevel level, Room r, BlockPos.MutableBlockPos p, int x, int z) {
        float s = r.lakeSpread(x, z);
        float rim = 1 + 3f / r.lakeRadius;
        if (s > rim) return;
        boolean water = r.theme == Theme.WATERFALL;
        int depth = s >= 1 ? 0 : 1 + (int) (r.lakeDepth * (1 - s * s));
        int bed = r.lakeY - depth;
        for (int y = r.lakeY - (int) r.lakeDepth - 4; y <= bed; y++) {
            BlockState old = level.getBlockState(p.set(x, y, z));
            BlockState want = null;
            if (y > bed - 2 && depth > 0) want = bed(r, x, y, z, y == bed, water);
            else if (s >= 1 && y == bed) want = water ? hash(r, x, y, z) < 0.6f ? MOSS : CLAY : hash(r, x, y, z) < 0.35f ? MAGMA : BLACKSTONE;
            else if (old.isAir() || !old.getFluidState().isEmpty() || old.canBeReplaced()) want = water ? STONE : BLACKSTONE;
            if (want != null && want != old) level.setBlock(p, want, 2);
        }
        for (int y = bed + 1; y <= r.lakeY; y++) level.setBlock(p.set(x, y, z), water ? WATER : LAVA, 2);
        if (s >= 1) return;
        if (water && depth > 1 && hash(r, x, 7, z) < 0.05f) {
            level.setBlock(p.set(x, bed + 1, z), PICKLE.setValue(SeaPickleBlock.PICKLES, 1 + (int) (hash(r, x, 8, z) * 4)), 2);
        }
        for (int y = r.lakeY + 1; y <= r.floorY + 3; y++) {
            if (!level.getBlockState(p.set(x, y, z)).isAir()) level.setBlock(p, AIR, 2);
        }
    }

    private static BlockState bed(Room r, int x, int y, int z, boolean top, boolean water) {
        float h = hash(r, x, y, z);
        if (!water) return h < 0.4f ? MAGMA : h < 0.6f ? OBSIDIAN : BLACKSTONE;
        // Gravel only on top of a solid layer, so it can never fall and drain the lake.
        if (!top) return STONE;
        float glow = (float) (Math.sin(x * 0.7f + r.phase2) + Math.sin(z * 0.8f + r.phase1));
        if (glow > 1.1f && h < 0.4f) return h < 0.22f ? GLOW_WATER : GLOW_GREEN;
        return h < 0.5f ? CLAY : h < 0.8f ? GRAVEL : PRISMARINE;
    }

    /** Small holes with glowing lava in the floor of a magma cave, ringed with magma, so its far side is not black. */
    private static void vent(WorldGenLevel level, Room r, BlockPos.MutableBlockPos p, int x, int z) {
        if (r.lakeSpread(x, z) < 1 + 5f / r.lakeRadius) return;
        int gx = Math.floorDiv(x, VENTS), gz = Math.floorDiv(z, VENTS);
        if (hash(r, gx, 21, gz) > 0.6f) return;
        float dx = x - gx * VENTS - 2.5f - hash(r, gx, 22, gz) * (VENTS - 6), dz = z - gz * VENTS - 2.5f - hash(r, gx, 23, gz) * (VENTS - 6);
        float d = dx * dx + dz * dz;
        if (d > 5) return;
        int y = r.floorY + 2;
        while (y > r.floorY - 4 && level.getBlockState(p.set(x, y, z)).isAir()) y--;
        if (y == r.floorY + 2 || y == r.floorY - 4) return;
        BlockState ground = level.getBlockState(p);
        if (!ground.is(BlockTags.BASE_STONE_OVERWORLD) && !ground.is(BlockTags.BASE_STONE_NETHER)
                && !ground.is(Blocks.SMOOTH_BASALT) && !ground.is(Blocks.MAGMA_BLOCK)) return;
        boolean held = d < 1.3f && level.getBlockState(p.set(x, y - 1, z)).isSolidRender();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!held) break;
            BlockState s = level.getBlockState(p.set(x + side.getStepX(), y, z + side.getStepZ()));
            held = s.isSolidRender() || s.is(Blocks.LAVA);
        }
        level.setBlock(p.set(x, y, z), held ? LAVA : MAGMA, 2);
    }

    /** One column of a fall: a source in the roof, sealed by rock at its sides, then falling liquid to the lake. */
    private static void fall(WorldGenLevel level, Room r, BlockPos.MutableBlockPos p, int x, int z) {
        if (r.lakeSpread(x, z) > 0.92f) return;
        int limit = (int) (r.floorY + r.height + 16), y = r.lakeY + 1;
        while (y < limit && level.getBlockState(p.set(x, y, z)).isAir()) y++;
        BlockState roof = level.getBlockState(p);
        if (y >= limit || y < r.floorY + 6 || roof.canBeReplaced() || !roof.getFluidState().isEmpty()) return;
        boolean water = r.theme == Theme.WATERFALL;
        BlockState source = water ? WATER : LAVA, falling = source.setValue(LiquidBlock.LEVEL, 8);
        BlockState seal = water ? STONE : BLACKSTONE;
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN) continue;
            BlockState side = level.getBlockState(p.set(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ()));
            if (side.isAir()) level.setBlock(p, seal, 2);
        }
        level.setBlock(p.set(x, y, z), source, 2);
        for (int k = y - 1; k > r.lakeY; k--) level.setBlock(p.set(x, k, z), falling, 2);
    }

    /** Basalt columns: stepped, taller toward the walls, with a few hanging from the roof. */
    private static void columns(WorldGenLevel level, Room r, BlockPos.MutableBlockPos p, int x, int z, float h) {
        if (r.lakeSpread(x, z) < 1 + 4f / r.lakeRadius || h > 1.02f) return;
        // Nearest of the jittered points of a 3-block grid: irregular, tightly packed columns.
        int gx = Math.floorDiv(x, 3), gz = Math.floorDiv(z, 3), bx = 0, bz = 0;
        float best = Float.MAX_VALUE;
        for (int i = gx - 1; i <= gx + 1; i++) {
            for (int j = gz - 1; j <= gz + 1; j++) {
                float dx = i * 3 + 3 * hash(r, i, 1, j) - x, dz = j * 3 + 3 * hash(r, i, 2, j) - z, d = dx * dx + dz * dz;
                if (d < best) {
                    best = d;
                    bx = i;
                    bz = j;
                }
            }
        }
        float v = hash(r, bx, 3, bz);
        float grow = Math.max(0, h - 0.62f) / 0.38f;
        int tall = Math.round(grow * grow * r.height * 0.45f * (0.4f + v) + (v > 0.8f ? 2 : 0));
        if (tall > 0) {
            int floor = r.floorY + 3;
            while (floor > r.floorY - 4 && level.getBlockState(p.set(x, floor, z)).isAir()) floor--;
            if (!level.getBlockState(p).isAir()) {
                for (int y = floor + 1; y <= floor + tall && level.getBlockState(p.set(x, y, z)).isAir(); y++) {
                    level.setBlock(p, y == floor + tall && v > 0.5f ? SMOOTH_BASALT : BASALT, 2);
                }
            }
        }
        float hang = hash(r, bx, 4, bz);
        if (hang > 0.86f && h < 0.9f) {
            int y = r.floorY + 4, limit = (int) (r.floorY + r.height + 8);
            while (y < limit && level.getBlockState(p.set(x, y, z)).isAir()) y++;
            if (y < limit && y > r.floorY + 9) {
                for (int k = 1; k <= 2 + (hang - 0.86f) * 30 && y - k > r.floorY + 6; k++) level.setBlock(p.set(x, y - k, z), BASALT, 2);
            }
        }
    }

    private static void crystal(WorldGenLevel level, Room r, Crystal c, BlockPos.MutableBlockPos p, int cx, int cz) {
        float ex = c.x() + c.dx() * c.length(), ey = c.y() + c.dy() * c.length(), ez = c.z() + c.dz() * c.length(), pad = c.radius() + 1;
        int x0 = Math.max(cx, (int) Math.floor(Math.min(c.x(), ex) - pad)), x1 = Math.min(cx + 15, (int) Math.ceil(Math.max(c.x(), ex) + pad));
        int z0 = Math.max(cz, (int) Math.floor(Math.min(c.z(), ez) - pad)), z1 = Math.min(cz + 15, (int) Math.ceil(Math.max(c.z(), ez) + pad));
        int y0 = (int) Math.floor(Math.min(c.y(), ey) - pad), y1 = (int) Math.ceil(Math.max(c.y(), ey) + pad);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    float t = c.along(x, y, z);
                    if (t < 0) continue;
                    BlockState old = level.getBlockState(p.set(x, y, z));
                    if (!old.isAir() && !old.canBeReplaced() && !old.is(BlockTags.BASE_STONE_OVERWORLD) && old != CALCITE && old != SMOOTH_BASALT) continue;
                    float axis = c.axisDistance(x, y, z);
                    BlockState s;
                    if (t < 3.5f) s = AMETHYST;
                    else if (c.radius() > 1.25f && axis < 0.75f && t < c.length() * 0.75f) s = Math.floorMod(y, 3) == 0 ? GLOW_CRYSTAL : AMETHYST;
                    else if (c.radius() <= 1.25f && axis < 0.6f && t < 6) s = Math.floorMod(x * 7 + z * 13, 5) == 0 && t >= 4 ? GLOW_CRYSTAL : AMETHYST;
                    else s = GLASS[c.palette()][t > c.length() * 0.6f ? 1 : 0];
                    level.setBlock(p, s, 2);
                }
            }
        }
    }

    /** Amethyst buds on amethyst floors, roofs and crystals. */
    private static void sprouts(WorldGenLevel level, Room r, BlockPos.MutableBlockPos p, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean below = false;
                for (int y = r.floorY - 4; y <= r.floorY + r.height + 4; y++) {
                    BlockState s = level.getBlockState(p.set(x, y, z));
                    boolean amethyst = s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST);
                    float h = hash(r, x, y, z);
                    if (below && s.isAir() && h < 0.2f) bud(level, p, Direction.UP, h / 0.2f);
                    if (amethyst && !below && h < 0.16f && level.getBlockState(p.set(x, y - 1, z)).isAir()) bud(level, p, Direction.DOWN, h / 0.16f);
                    below = amethyst;
                }
            }
        }
    }

    private static void bud(WorldGenLevel level, BlockPos.MutableBlockPos p, Direction facing, float h) {
        level.setBlock(p, BUDS[Math.min(3, (int) (h * 4))].setValue(AmethystClusterBlock.FACING, facing), 2);
    }

    /** Moss carpet, glow lichen on the roof and hanging glow berries around a waterfall lake. */
    private static void greenery(WorldGenLevel level, Room r, BlockPos.MutableBlockPos p, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                float h = hash(r, x, 11, z);
                if (h < 0.3f && r.lakeSpread(x, z) > 1) {
                    for (int y = r.floorY + 3; y > r.floorY - 4; y--) {
                        if (level.getBlockState(p.set(x, y, z)).isAir()) continue;
                        if (level.getBlockState(p).is(Blocks.MOSS_BLOCK) && level.getBlockState(p.set(x, y + 1, z)).isAir()) level.setBlock(p, MOSS_CARPET, 2);
                        break;
                    }
                }
                if (h < 0.86f) continue;
                int y = r.floorY + 4, limit = (int) (r.floorY + r.height + 8);
                while (y < limit && level.getBlockState(p.set(x, y, z)).isAir()) y++;
                if (y >= limit || y < r.floorY + 7 || !level.getBlockState(p).isFaceSturdy(level, p, Direction.DOWN)) continue;
                if (h < 0.96f) {
                    level.setBlock(p.set(x, y - 1, z), lichen(Direction.UP), 2);
                } else {
                    int len = 2 + (int) ((h - 0.96f) * 150);
                    for (int k = 1; k <= len && y - k > r.floorY + 4; k++) {
                        boolean tip = k == len || y - k - 1 <= r.floorY + 4;
                        level.setBlock(p.set(x, y - k, z), (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                                .setValue(BlockStateProperties.BERRIES, hash(r, x, k, z) < 0.45f), 2);
                    }
                }
            }
        }
    }

    static BlockState lichen(Direction attachedTo) {
        return Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(attachedTo), true);
    }

    // ------------------------------------------------------------------------------------------
    // Plain mountain caves

    /**
     * Small touches in the ordinary caves of a mountain: near a room they follow its theme (amethyst,
     * moss and drips, basalt and magma), elsewhere dripstone, calcite veins and glow lichen.
     */
    private static void accents(WorldGenLevel level, ChunkAccess chunk, List<Room> near, RandomSource random, int cx, int cz, int low, int high) {
        if (high <= low) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // The same number of tries per block of rock in low and tall mountains.
        int attempts = Math.min(ACCENT_ATTEMPTS * 4, ACCENT_ATTEMPTS * (high - low) / 80 + 4);
        for (int i = 0; i < attempts; i++) {
            int x = cx + random.nextInt(16), y = low + random.nextInt(high - low), z = cz + random.nextInt(16);
            float kind = random.nextFloat(), size = random.nextFloat();
            if (y >= chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x & 15, z & 15) - 6) continue;
            if (!chunk.getBlockState(p.set(x, y, z)).isAir()) continue;
            Direction side = Direction.values()[random.nextInt(6)];
            int k = 0;
            while (k < 7 && chunk.getBlockState(p).isAir()) {
                p.move(side);
                if ((p.getX() >> 4) != (cx >> 4) || (p.getZ() >> 4) != (cz >> 4)) break;
                k++;
            }
            if ((p.getX() >> 4) != (cx >> 4) || (p.getZ() >> 4) != (cz >> 4)) continue;
            if (!chunk.getBlockState(p).is(BlockTags.BASE_STONE_OVERWORLD)) continue;
            Theme theme = themeNear(near, p.getX(), p.getY(), p.getZ());
            BlockPos wall = p.immutable();
            Direction out = side.getOpposite();
            if (theme == Theme.CRYSTAL) {
                patch(level, wall, random, AMETHYST, CALCITE, 2);
                set(level, wall.relative(out), BUDS[Math.min(3, (int) (size * 4))].setValue(AmethystClusterBlock.FACING, out));
            } else if (theme == Theme.MAGMA) {
                patch(level, wall, random, kind < 0.4f ? MAGMA : BASALT, BLACKSTONE, 2);
            } else if (theme == Theme.WATERFALL && kind < 0.6f) {
                patch(level, wall, random, MOSS, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
                if (side == Direction.DOWN) set(level, wall.above(), MOSS_CARPET);
                else set(level, wall.relative(out), lichen(side));
            } else if (side.getAxis() == Direction.Axis.Y && kind < 0.6f) {
                spike(level, wall, out, 1 + (int) (size * 4));
            } else if (kind < 0.8f) {
                set(level, wall.relative(out), lichen(side));
            } else {
                patch(level, wall, random, CALCITE, TUFF, 2);
            }
        }
    }

    /** The theme of a room within about 24 blocks, or null. */
    private static Theme themeNear(List<Room> near, int x, int y, int z) {
        for (Room r : near) {
            if (y > r.floorY - 20 && y < r.floorY + r.height + 20 && r.spread(x, z) < 1 + 24f / Math.min(r.radiusX, r.radiusZ)) return r.theme;
        }
        return null;
    }

    private static void patch(WorldGenLevel level, BlockPos c, RandomSource random, BlockState core, BlockState edge, int radius) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int d = dx * dx + dy * dy + dz * dz;
                    if (d > radius * radius + 1 || d > 1 && random.nextFloat() < 0.35f) continue;
                    if (level.getBlockState(p.setWithOffset(c, dx, dy, dz)).is(BlockTags.BASE_STONE_OVERWORLD)) level.setBlock(p, d <= 2 ? core : edge, 2);
                }
            }
        }
    }

    /** A dripstone spike of up to {@code length} blocks on a dripstone base. */
    private static void spike(WorldGenLevel level, BlockPos base, Direction dir, int length) {
        int n = 0;
        while (n < length && level.getBlockState(base.relative(dir, n + 1)).isAir()) n++;
        if (n == 0) return;
        level.setBlock(base, Blocks.DRIPSTONE_BLOCK.defaultBlockState(), 2);
        for (int k = 1; k <= n; k++) {
            SpeleothemThickness t = k == n ? SpeleothemThickness.TIP : k == n - 1 ? SpeleothemThickness.FRUSTUM
                    : k == 1 ? SpeleothemThickness.BASE : SpeleothemThickness.MIDDLE;
            level.setBlock(base.relative(dir, k), Blocks.POINTED_DRIPSTONE.defaultBlockState()
                    .setValue(BlockStateProperties.VERTICAL_DIRECTION, dir).setValue(BlockStateProperties.SPELEOTHEM_THICKNESS, t), 2);
        }
    }

    private static void set(WorldGenLevel level, BlockPos p, BlockState s) {
        if (level.getBlockState(p).isAir()) level.setBlock(p, s, 2);
    }

    /** Deterministic per-block random in [0, 1) for a room, the same from every chunk. */
    private static float hash(Room r, int x, int y, int z) {
        return LodeRules.hash01(r.seed, x, y, z);
    }
}
