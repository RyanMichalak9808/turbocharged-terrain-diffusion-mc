package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.pipeline.FastNoiseLite;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;

/**
 * Biome Classifier V2's surface post-pass: zone palettes, stratified cliff faces with their rock-hardness bands,
 * talus aprons, and the non-tree meso-scatter (tors, nurse logs, frost polygons, termite mounds, cacti).
 *
 * <p>Runs on the chunk's block array right after the material pass (so on top of vanilla's grass, dirt and
 * sand), before decoration. Every decision is a function of world coordinates, the tile's tags and surface
 * heights, so chunk borders agree. A column the pass has nothing to say about costs one byte read.</p>
 */
public final class LithologySurfacePass {
    private LithologySurfacePass() {
    }

    /** The chunk's block array, as the material pass holds it. */
    public interface Cells {
        BlockState get(int column, int y);

        void set(int column, int y, BlockState state);

        /** First free Y above the highest non-air block of the column. */
        int top(int column);

        int base();

        int limit();
    }

    // ---- palettes -----------------------------------------------------------------------------

    private record Pal(int depth, Block sub, Block[] blocks, int[] cumulative) {
        /** Block for u in 0..99, or null to keep what is there. */
        Block pick(int u) {
            for (int i = 0; i < cumulative.length; i++) if (u < cumulative[i]) return blocks[i];
            return null;
        }
    }

    private static Pal pal(int depth, Block sub, Object... weighted) {
        int n = weighted.length / 2;
        Block[] b = new Block[n];
        int[] c = new int[n];
        int sum = 0;
        for (int i = 0; i < n; i++) {
            b[i] = (Block) weighted[2 * i];
            sum += (Integer) weighted[2 * i + 1];
            c[i] = sum;
        }
        return new Pal(depth, sub, b, c);
    }

    private static final class Palettes {
        static final EnumMap<Zone, Pal> MAP = new EnumMap<>(Zone.class);

        static Block dyed(DyeColor c) {
            return Blocks.DYED_TERRACOTTA.pick(c);
        }

        static {
            MAP.put(Zone.ABYSSAL_TRENCH, pal(2, Blocks.BASALT, Blocks.BLACKSTONE, 55, Blocks.BASALT, 30, Blocks.MAGMA_BLOCK, 3, Blocks.OBSIDIAN, 2));
            MAP.put(Zone.ABYSSAL_PLAIN, pal(3, Blocks.TUFF, Blocks.TUFF, 35, Blocks.MUD, 30, Blocks.DEEPSLATE, 25));
            MAP.put(Zone.SEAMOUNT, pal(2, Blocks.TUFF, Blocks.BASALT, 45, Blocks.TUFF, 30, Blocks.COPPER_ORE, 4, Blocks.IRON_ORE, 3));
            MAP.put(Zone.SUNLIT_SHELF, pal(3, Blocks.SANDSTONE, Blocks.SAND, 90));
            MAP.put(Zone.BARRIER_REEF, pal(3, Blocks.SANDSTONE, Blocks.SAND, 70, Blocks.CALCITE, 10));
            MAP.put(Zone.KELP_FOREST, pal(2, Blocks.COBBLESTONE, Blocks.GRAVEL, 70, Blocks.COBBLESTONE, 20, Blocks.MOSSY_COBBLESTONE, 10));
            MAP.put(Zone.KELP_CATHEDRAL, pal(2, Blocks.TUFF, Blocks.TUFF, 60, Blocks.PRISMARINE, 10, Blocks.DEEPSLATE, 10));
            MAP.put(Zone.BRINE_POOL, pal(2, Blocks.DEEPSLATE, Blocks.DARK_PRISMARINE, 40, Blocks.DEEPSLATE, 35, Blocks.CALCITE, 10));
            MAP.put(Zone.BLUE_HOLE, pal(2, Blocks.SANDSTONE, Blocks.SAND, 55, Blocks.CALCITE, 30));
            MAP.put(Zone.FJORD_WALLS, pal(2, Blocks.STONE, Blocks.DIORITE, 35, Blocks.STONE, 35, Blocks.SNOW_BLOCK, 15));
            MAP.put(Zone.TIDAL_MUDFLATS, pal(3, Blocks.MUD, Blocks.MUD, 55, Blocks.PACKED_MUD, 20, Blocks.COARSE_DIRT, 15, Blocks.CLAY, 10));
            MAP.put(Zone.DUNE_SPIT, pal(4, Blocks.SANDSTONE, Blocks.SAND, 100));
            MAP.put(Zone.BLACK_SAND_BEACH, pal(3, Blocks.BASALT, Blocks.BLACKSTONE, 40, Blocks.SMOOTH_BASALT, 25, Blocks.BASALT, 15, Blocks.TUFF, 10));
            MAP.put(Zone.MANGROVE_COAST, pal(3, Blocks.MUD, Blocks.MUD, 85));
            MAP.put(Zone.TIDEPOOL_HEADLAND, pal(2, Blocks.STONE, Blocks.COBBLESTONE, 40, Blocks.MOSSY_COBBLESTONE, 25, Blocks.GRAVEL, 15, Blocks.STONE, 20));
            MAP.put(Zone.ERG, pal(6, Blocks.SANDSTONE, Blocks.SAND, 100));
            MAP.put(Zone.REG, pal(3, Blocks.SANDSTONE, Blocks.COARSE_DIRT, 40, Blocks.GRAVEL, 30, Blocks.SANDSTONE, 20));
            MAP.put(Zone.SALT_PAN, pal(2, Blocks.PACKED_MUD, Blocks.CALCITE, 55, Blocks.DIORITE, 25, dyed(DyeColor.WHITE), 15));
            MAP.put(Zone.SAGEBRUSH_STEPPE, pal(1, Blocks.DIRT, Blocks.COARSE_DIRT, 35, Blocks.PODZOL, 15));
            MAP.put(Zone.HOODOO_BADLANDS, pal(2, Blocks.RED_SANDSTONE, Blocks.RED_SAND, 35, dyed(DyeColor.ORANGE), 20));
            MAP.put(Zone.BAJADA, pal(3, Blocks.SANDSTONE, Blocks.GRAVEL, 35, Blocks.COARSE_DIRT, 35, Blocks.SANDSTONE, 15, Blocks.COBBLESTONE, 15));
            MAP.put(Zone.PEAT_BOG, pal(2, Blocks.MUD, Blocks.MOSS_BLOCK, 35, Blocks.MUD, 30, Blocks.SOUL_SOIL, 15));
            MAP.put(Zone.SAGUARO_SCRUB, pal(3, Blocks.SANDSTONE, Blocks.SAND, 45, Blocks.COARSE_DIRT, 30, Blocks.TERRACOTTA, 25));
            MAP.put(Zone.SLICKROCK, pal(3, Blocks.RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, 40, Blocks.TERRACOTTA, 20, dyed(DyeColor.ORANGE), 20, Blocks.RED_SANDSTONE, 20));
            MAP.put(Zone.CHALK_BADLANDS, pal(3, Blocks.TUFF, Blocks.CALCITE, 45, Blocks.DIORITE, 25, Blocks.TUFF, 15, dyed(DyeColor.WHITE), 15));
            MAP.put(Zone.OASIS, pal(1, Blocks.DIRT, Blocks.MOSS_BLOCK, 25, Blocks.GRASS_BLOCK, 75));
            MAP.put(Zone.GEOTHERMAL, pal(3, Blocks.TUFF, Blocks.CALCITE, 40, dyed(DyeColor.YELLOW), 25, Blocks.TUFF, 20, Blocks.SOUL_SAND, 10, Blocks.MAGMA_BLOCK, 3));
            MAP.put(Zone.LAVA_FLOW, pal(3, Blocks.BASALT, Blocks.BLACKSTONE, 40, Blocks.BASALT, 25, Blocks.OBSIDIAN, 10, Blocks.TUFF, 20, Blocks.MAGMA_BLOCK, 4));
            MAP.put(Zone.ASH_WASTE, pal(3, Blocks.TUFF, Blocks.TUFF, 50, Blocks.GRAVEL, 30, Blocks.ANDESITE, 20));
            MAP.put(Zone.DARKWOOD_RAVINE, pal(1, Blocks.DIRT, Blocks.PODZOL, 25, Blocks.MOSS_BLOCK, 10));
            MAP.put(Zone.PALE_HOLLOW, pal(1, Blocks.DIRT, Blocks.PALE_MOSS_BLOCK, 30));
            MAP.put(Zone.BOREAL_TAIGA, pal(1, Blocks.DIRT, Blocks.PODZOL, 15, Blocks.COARSE_DIRT, 5));
            MAP.put(Zone.GIANT_CONIFER_BASIN, pal(1, Blocks.DIRT, Blocks.PODZOL, 60, Blocks.MOSS_BLOCK, 8));
            MAP.put(Zone.LARCH_ASPEN, pal(1, Blocks.DIRT, Blocks.PODZOL, 40, Blocks.MOSS_BLOCK, 15, dyed(DyeColor.YELLOW), 8, dyed(DyeColor.ORANGE), 7));
            MAP.put(Zone.COASTAL_RAINFOREST, pal(1, Blocks.DIRT, Blocks.PODZOL, 40, Blocks.MOSS_BLOCK, 15));
            MAP.put(Zone.HEATHLAND, pal(1, Blocks.DIRT, Blocks.PODZOL, 30, Blocks.COARSE_DIRT, 25, Blocks.MOSS_BLOCK, 15));
            MAP.put(Zone.ALVAR, pal(2, Blocks.STONE, Blocks.STONE, 40, Blocks.CALCITE, 15, Blocks.ANDESITE, 20));
            MAP.put(Zone.DRUMLIN_FIELD, pal(1, Blocks.DIRT, Blocks.PODZOL, 30, Blocks.GRAVEL, 20));
            MAP.put(Zone.BAMBOO_FOOTHILLS, pal(1, Blocks.DIRT, Blocks.PODZOL, 60));
            MAP.put(Zone.CLOUD_FOREST, pal(1, Blocks.DIRT, Blocks.MOSS_BLOCK, 25));
            MAP.put(Zone.KRUMMHOLZ, pal(1, Blocks.DIRT, Blocks.MOSSY_COBBLESTONE, 12, Blocks.COBBLESTONE, 10, Blocks.PODZOL, 15));
            MAP.put(Zone.TUNDRA_FELLFIELD, pal(2, Blocks.GRAVEL, Blocks.GRAVEL, 25, Blocks.COBBLESTONE, 15, Blocks.MOSS_BLOCK, 15, Blocks.STONE, 10));
            MAP.put(Zone.GLACIAL_CIRQUE, pal(3, Blocks.PACKED_ICE, Blocks.BLUE_ICE, 25, Blocks.PACKED_ICE, 35, Blocks.SNOW_BLOCK, 25, Blocks.POWDER_SNOW, 8));
            MAP.put(Zone.BLOCKFIELD, pal(2, Blocks.COBBLESTONE, Blocks.COBBLESTONE, 30, Blocks.ANDESITE, 20, Blocks.TUFF, 20, Blocks.SNOW_BLOCK, 15));
            MAP.put(Zone.SHINGLE_BEACH, pal(3, Blocks.GRAVEL, Blocks.GRAVEL, 40, Blocks.COBBLESTONE, 25, Blocks.ANDESITE, 15, Blocks.STONE, 10));
            MAP.put(Zone.COASTAL_STRAND, pal(3, Blocks.SANDSTONE, Blocks.SAND, 80, Blocks.COARSE_DIRT, 8, Blocks.SMOOTH_SANDSTONE, 4));
            MAP.put(Zone.SHELTERED_COVE, pal(3, Blocks.SANDSTONE, Blocks.SAND, 55, Blocks.GRAVEL, 25, Blocks.MOSSY_COBBLESTONE, 5, Blocks.COBBLESTONE, 5));
            MAP.put(Zone.SUBPOLAR_SHOAL, pal(2, Blocks.CLAY, Blocks.GRAVEL, 40, Blocks.CLAY, 25, Blocks.DIORITE, 15, Blocks.COBBLESTONE, 10));
            MAP.put(Zone.TWILIGHT_SLOPE, pal(3, Blocks.CLAY, Blocks.CLAY, 35, Blocks.TUFF, 30, Blocks.DEEPSLATE, 15, Blocks.MUD, 10));
            MAP.put(Zone.TEMPERATE_RAINFOREST, pal(1, Blocks.DIRT, Blocks.PODZOL, 45, Blocks.MOSS_BLOCK, 25));
            MAP.put(Zone.SHADED_FOOTHILL_WOODS, pal(1, Blocks.DIRT, Blocks.PODZOL, 40, Blocks.MOSS_BLOCK, 10, Blocks.MOSSY_COBBLESTONE, 4));
            MAP.put(Zone.SUNLIT_OAK_HILLS, pal(1, Blocks.DIRT, Blocks.COARSE_DIRT, 8, Blocks.GRANITE, 5, Blocks.CALCITE, 4));
            MAP.put(Zone.CHAPARRAL, pal(1, Blocks.DIRT, Blocks.COARSE_DIRT, 40, Blocks.ROOTED_DIRT, 20, Blocks.STONE, 10));
            MAP.put(Zone.BRACKEN_UPLAND, pal(1, Blocks.DIRT, Blocks.MOSS_BLOCK, 25, Blocks.COARSE_DIRT, 25, Blocks.GRANITE, 12));
            MAP.put(Zone.PIEDMONT_BENCH, pal(1, Blocks.DIRT, Blocks.ROOTED_DIRT, 20, Blocks.ANDESITE, 8, Blocks.GRAVEL, 6));
            MAP.put(Zone.LICHEN_TAIGA_ECOTONE, pal(1, Blocks.DIRT, Blocks.MOSS_BLOCK, 30, Blocks.GRAVEL, 15, Blocks.PODZOL, 15, Blocks.SNOW_BLOCK, 8));
            MAP.put(Zone.CRYIC_STEPPE, pal(1, Blocks.GRAVEL, Blocks.GRAVEL, 30, Blocks.COARSE_DIRT, 25, Blocks.PACKED_ICE, 6, Blocks.SNOW_BLOCK, 15));
            MAP.put(Zone.BOREAL_CARR, pal(2, Blocks.MUD, Blocks.MOSS_BLOCK, 40, Blocks.MUD, 20, Blocks.PODZOL, 15));
            MAP.put(Zone.THORNBUSH_FLATS, pal(1, Blocks.DIRT, Blocks.PACKED_MUD, 25, Blocks.COARSE_DIRT, 30, Blocks.TERRACOTTA, 12));
            MAP.put(Zone.MONTANE_SAVANNA, pal(1, Blocks.DIRT, Blocks.COARSE_DIRT, 20, Blocks.STONE, 6, Blocks.TERRACOTTA, 4));
            MAP.put(Zone.MONSOON_DECIDUOUS, pal(1, Blocks.DIRT, Blocks.ROOTED_DIRT, 25, Blocks.PODZOL, 15, Blocks.COARSE_DIRT, 15));
            MAP.put(Zone.DESERT_PAVEMENT, pal(3, Blocks.SANDSTONE, Blocks.GRAVEL, 40, Blocks.SMOOTH_SANDSTONE, 25, Blocks.TUFF, 10, Blocks.TERRACOTTA, 12));
            MAP.put(Zone.COLD_STEPPE, pal(1, Blocks.DIRT, Blocks.COARSE_DIRT, 28, Blocks.GRAVEL, 14));
            MAP.put(Zone.HIGH_DESERT, pal(2, Blocks.DIRT, Blocks.GRAVEL, 35, Blocks.COARSE_DIRT, 25, Blocks.STONE, 20, Blocks.ANDESITE, 8));
            MAP.put(Zone.CUSHION_SCREE, pal(1, Blocks.DIRT, Blocks.MOSS_BLOCK, 45));
        }
    }

    /** Zones whose rock is bare lithology (strata everywhere, soil and snow stripped). */
    private static boolean bareRock(int zone) {
        return zone == Zone.JAGGED_SUMMIT.id || zone == Zone.RAZORBACK.id || zone == Zone.LAVA_FLOW.id
                || zone == Zone.SEA_CLIFFS.id || zone == Zone.BASALT_COAST.id || zone == Zone.KARST_TOWER_JUNGLE.id;
    }

    private static boolean paintable(Block b) {
        return b == Blocks.GRASS_BLOCK || b == Blocks.DIRT || b == Blocks.COARSE_DIRT || b == Blocks.PODZOL
                || b == Blocks.MUD || b == Blocks.SAND || b == Blocks.RED_SAND || b == Blocks.SANDSTONE
                || b == Blocks.RED_SANDSTONE || b == Blocks.GRAVEL || b == Blocks.CLAY || b == Blocks.SNOW_BLOCK
                || b == Blocks.STONE || b == Blocks.MOSS_BLOCK || b == Blocks.TERRACOTTA || b == Blocks.ROOTED_DIRT
                || b == Blocks.PACKED_ICE || b == Blocks.PACKED_MUD || b == Blocks.ANDESITE || b == Blocks.DIORITE
                || b == Blocks.GRANITE || b == Blocks.TUFF || b == Blocks.CALCITE || b == Blocks.DEEPSLATE
                || b == Blocks.POWDER_SNOW;
    }

    /** Rock a cliff band may replace: everything paintable plus the stone family; never ores, bedrock, fluids. */
    private static boolean cliffReplaceable(Block b) {
        return paintable(b) || b == Blocks.COBBLESTONE || b == Blocks.COBBLED_DEEPSLATE || b == Blocks.BASALT
                || b == Blocks.BLACKSTONE || b == Blocks.TERRACOTTA;
    }

    private static final FastNoiseLite PATCH = patch();

    private static FastNoiseLite patch() {
        FastNoiseLite f = new FastNoiseLite(72001);
        f.SetNoiseType(FastNoiseLite.NoiseType.Perlin);
        f.SetFrequency(0.13f);
        return f;
    }

    private static int hash(int x, int y, int z, int salt) {
        int h = x * 0x27d4eb2d + y * 0x165667b1 + z * 0x9E3779B1 + salt * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        h *= 0x297a2d39;
        h ^= h >>> 15;
        return h;
    }

    /** Percent 0..99 for a column: low-frequency patches blended with a per-column hash, so palettes come in 3-6 block patches. */
    private static int percent(int wx, int wz, int salt) {
        float p = 0.5f + PATCH.GetNoise(wx + salt * 31f, wz) * 1.3f;
        p = Math.max(0f, Math.min(0.999f, p));
        int h = (hash(wx, salt, wz, 9) & 0xffff) % 100;
        return Math.min(99, (int) ((p * 0.65f + h / 100f * 0.35f) * 100f));
    }

    // ---- the pass -----------------------------------------------------------------------------

    /**
     * @param tile the chunk's tile (never null here)
     */
    public static void apply(Cells cells, TileView tile, int minX, int minZ) {
        TerrainTags tg = tile.tags;
        final int base = cells.base(), limit = cells.limit();
        for (int z = 0; z < 16; z++) {
            int row = tile.index(minX, minZ + z);
            for (int x = 0; x < 16; x++) {
                int i = row + x, col = (z << 4) | x;
                int zone = tg.zone[i];
                float slope = tg.slope[i] & 0xff;
                boolean talus = (tg.lithFlags[i] & TerrainTags.FLAG_TALUS) != 0;
                boolean strata = slope > 40f || (zone == Zone.DROP_OFF.id && slope > 32f) || bareRock(zone) && slope > 20f;
                Pal pal = zone == 0 ? null : Palettes.MAP.get(Zone.byId(zone));
                if (pal == null && !strata && !talus) continue;

                int wx = minX + x, wz = minZ + z;
                int top = cells.top(col) - 1;
                if (top >= limit) top = limit - 1;
                // first solid block under air and water
                int y = top;
                while (y >= base) {
                    BlockState st = cells.get(col, y);
                    if (!st.isAir() && st.getFluidState().isEmpty()) break;
                    y--;
                }
                if (y < base) continue;
                int surfaceY = y;
                Lithology lith = Lithology.byId(tg.lithFlags[i] & 7);

                if (strata) {
                    strataColumn(cells, col, wx, wz, surfaceY, base, lith, zone);
                } else if (talus) {
                    int u = percent(wx, wz, 3);
                    for (int d = 0; d < 3 && surfaceY - d >= base; d++) {
                        BlockState st = cells.get(col, surfaceY - d);
                        if (!paintable(st.getBlock())) break;
                        Block b = u < 45 ? Blocks.GRAVEL : u < 70 ? Blocks.COBBLESTONE : u < 80 ? Blocks.MOSSY_COBBLESTONE
                                : lith.block(Lithology.SOFT, hash(wx, d, wz, 4));
                        cells.set(col, surfaceY - d, b.defaultBlockState());
                    }
                } else {
                    paintColumn(cells, col, wx, wz, surfaceY, base, pal, zone, tg, i);
                }
            }
        }
        scatter(cells, tile, minX, minZ);
    }

    private static void paintColumn(Cells cells, int col, int wx, int wz, int surfaceY, int base, Pal pal, int zone,
                                    TerrainTags tg, int i) {
        int u = percent(wx, wz, zone);
        // zone-specific position rules
        if (zone == Zone.DRY_SAVANNA.id && tg.tpi16[i] > 5) u = 5;
        if (zone == Zone.BRINE_POOL.id && tg.tpi16[i] >= -8) u = 60;
        Block top = pal.pick(u);
        for (int d = 0; d < pal.depth() && surfaceY - d >= base; d++) {
            BlockState st = cells.get(col, surfaceY - d);
            if (!paintable(st.getBlock())) break;
            Block b = d == 0 ? top : pal.sub();
            if (b == null) {
                if (d == 0) break;
                continue;
            }
            if (b == st.getBlock()) continue;
            cells.set(col, surfaceY - d, b.defaultBlockState());
        }
    }

    /** Cliff faces: horizontal bands of the province's rock, tilted by simplex wobble, down the exposed skin of the column. */
    private static void strataColumn(Cells cells, int col, int wx, int wz, int surfaceY, int base, Lithology lith, int zone) {
        float wobble = MountainErosion3D.wobble(wx, wz);
        Lithology l = zone == Zone.KARST_TOWER_JUNGLE.id ? Lithology.KARST_LIMESTONE : lith;
        for (int d = 0; d < 6 && surfaceY - d >= base; d++) {
            int y = surfaceY - d;
            BlockState st = cells.get(col, y);
            if (!cliffReplaceable(st.getBlock())) break;
            int band = Lithology.bandOf(y, wobble);
            Block b = l.block(band, hash(wx >> 1, y, wz >> 1, 5));
            if (b != st.getBlock()) cells.set(col, y, b.defaultBlockState());
        }
    }

    // ---- meso-scatter -------------------------------------------------------------------------

    private static final int CELL = 16, RS = 6;

    private static void scatter(Cells cells, TileView tile, int minX, int minZ) {
        TerrainTags tg = tile.tags;
        int cx0 = Math.floorDiv(minX - RS, CELL), cx1 = Math.floorDiv(minX + 15 + RS, CELL);
        int cz0 = Math.floorDiv(minZ - RS, CELL), cz1 = Math.floorDiv(minZ + 15 + RS, CELL);
        for (int cz = cz0; cz <= cz1; cz++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                int hs = hash(cx, 7, cz, 501);
                int wx = cx * CELL + (hs >>> 4 & 0xff) % CELL, wz = cz * CELL + (hs >>> 12 & 0xff) % CELL;
                if (!tile.inside(wx, wz)) continue;
                int i = tile.index(wx, wz);
                int zone = tg.zone[i];
                if (zone == 0) continue;
                float slope = tg.slope[i] & 0xff;
                if (slope >= 12f) continue;
                int sy = tile.surface(wx, wz);
                int roll = (hs >>> 20) & 0xff;
                Zone zn = Zone.byId(zone);
                switch (zn) {
                    case LOESS_PLAINS, WILDFLOWER_MEADOW, HEATHLAND, BOREAL_TAIGA, DRUMLIN_FIELD, GIANT_CONIFER_BASIN -> {
                        if (tg.tpi16[i] > 1 && roll < 70) tor(cells, minX, minZ, wx, sy, wz, hs);
                        else if (roll >= 70 && roll < 120 && zn != Zone.HEATHLAND && zn != Zone.LOESS_PLAINS
                                && zn != Zone.WILDFLOWER_MEADOW) nurseLog(cells, tile, minX, minZ, wx, wz, hs, zn);
                    }
                    case BROADLEAF_WOODLAND, BIRCH_UPLANDS, DARKWOOD_RAVINE, COASTAL_RAINFOREST, LARCH_ASPEN -> {
                        if (roll < 62) nurseLog(cells, tile, minX, minZ, wx, wz, hs, zn);
                    }
                    case TUNDRA_FELLFIELD -> {
                        if (roll < 120) polygon(cells, tile, minX, minZ, wx, wz, hs);
                    }
                    case DRY_SAVANNA -> {
                        if (tg.tpi16[i] > 5) tor(cells, minX, minZ, wx, sy, wz, hs);
                        else if (roll < 90) termiteMound(cells, tile, minX, minZ, wx, wz, hs);
                    }
                    case LAVA_FLOW, GEOTHERMAL -> {
                        if (roll < 36) obsidianSpire(cells, tile, minX, minZ, wx, wz, hs);
                    }
                    case SAGUARO_SCRUB -> {
                        if (roll < 140) {
                            if (roll % 4 == 0) cactus(cells, tile, minX, minZ, wx, wz, hs);
                            else saguaro(cells, tile, minX, minZ, wx, wz, hs);
                        }
                    }
                    case KELP_CATHEDRAL, ABYSSAL_PLAIN, BRINE_POOL, BLUE_HOLE, TWILIGHT_SLOPE -> {
                        if (roll < 90) glowLichen(cells, minX, minZ, wx, wz, hs);
                    }
                    case TEMPERATE_RAINFOREST, SHADED_FOOTHILL_WOODS, BOREAL_CARR, SHINGLE_BEACH -> {
                        if (roll < 62) nurseLog(cells, tile, minX, minZ, wx, wz, hs, zn);
                    }
                    case CHAPARRAL, BRACKEN_UPLAND, PIEDMONT_BENCH, SUNLIT_OAK_HILLS -> {
                        if (roll < 40 && (zn != Zone.SUNLIT_OAK_HILLS || tg.tpi16[i] > 1)) tor(cells, minX, minZ, wx, sy, wz, hs);
                    }
                    case THORNBUSH_FLATS, MONTANE_SAVANNA -> {
                        if (roll < 50) termiteMound(cells, tile, minX, minZ, wx, wz, hs);
                    }
                    case CRYIC_STEPPE, LICHEN_TAIGA_ECOTONE -> {
                        if (roll < 60) polygon(cells, tile, minX, minZ, wx, wz, hs);
                    }
                    default -> {
                    }
                }
            }
        }
    }

    private static boolean inChunk(int minX, int minZ, int x, int z) {
        return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16;
    }

    /** Sets a block if the position is in this chunk and the array and (when {@code airOnly}) is currently air. */
    private static void put(Cells cells, int minX, int minZ, int x, int y, int z, Block b, boolean airOnly) {
        if (!inChunk(minX, minZ, x, z) || y < cells.base() || y >= cells.limit()) return;
        int col = ((z - minZ) << 4) | (x - minX);
        if (airOnly && !cells.get(col, y).isAir()) return;
        cells.set(col, y, b.defaultBlockState());
    }

    /** Weathered boulder outcrop: a stack of 2-3 overlapping ellipsoids of stone, andesite and mossy cobble. */
    private static void tor(Cells cells, int minX, int minZ, int cx, int sy, int cz, int hs) {
        int n = 2 + (hs & 1);
        for (int k = 0; k < n; k++) {
            int ox = ((hs >>> (3 + k * 4)) & 3) - 1, oz = ((hs >>> (5 + k * 4)) & 3) - 1;
            int bx = cx + ox, bz = cz + oz, by = sy + k * 2;
            float rx = 2.2f + ((hs >>> (9 + k)) & 1), ry = 1.7f + ((hs >>> (11 + k)) & 1) * 0.6f;
            for (int x = bx - 4; x <= bx + 4; x++) {
                for (int z = bz - 4; z <= bz + 4; z++) {
                    if (!inChunk(minX, minZ, x, z)) continue;
                    for (int y = by - 1; y <= by + 3; y++) {
                        float dx = (x - bx) / rx, dz = (z - bz) / rx, dy = (y - by) / ry;
                        if (dx * dx + dz * dz + dy * dy > 1f) continue;
                        int pick = hash(x, y, z, 6) & 7;
                        Block b = pick < 4 ? Blocks.STONE : pick < 6 ? Blocks.ANDESITE : Blocks.MOSSY_COBBLESTONE;
                        put(cells, minX, minZ, x, y, z, b, false);
                    }
                }
            }
        }
    }

    /** A fallen nurse log: 5-9 stripped logs lying along X or Z with moss, ferns or mushrooms on top. */
    private static void nurseLog(Cells cells, TileView tile, int minX, int minZ, int cx, int cz, int hs, Zone zone) {
        boolean alongX = (hs & 1) == 0;
        int len = 5 + (hs >>> 1 & 3) * 4 / 3 + (hs >>> 3 & 1);
        Block log = zone == Zone.BOREAL_TAIGA || zone == Zone.GIANT_CONIFER_BASIN || zone == Zone.COASTAL_RAINFOREST
                || zone == Zone.TEMPERATE_RAINFOREST ? Blocks.STRIPPED_SPRUCE_LOG
                : zone == Zone.SHINGLE_BEACH ? Blocks.STRIPPED_OAK_LOG : zone == Zone.BIRCH_UPLANDS || zone == Zone.LARCH_ASPEN || zone == Zone.BOREAL_CARR
                ? Blocks.STRIPPED_BIRCH_LOG : zone == Zone.DARKWOOD_RAVINE ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.STRIPPED_OAK_LOG;
        BlockState state = log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
        for (int k = 0; k < len; k++) {
            int x = cx + (alongX ? k - len / 2 : 0), z = cz + (alongX ? 0 : k - len / 2);
            if (!inChunk(minX, minZ, x, z)) continue;
            int y = tile.surface(x, z);
            int col = ((z - minZ) << 4) | (x - minX);
            if (y < cells.base() + 1 || y + 1 >= cells.limit()) continue;
            if (cells.get(col, y - 1).isAir() || !cells.get(col, y - 1).getFluidState().isEmpty() || !cells.get(col, y).isAir()) continue;
            cells.set(col, y, state);
            int r = hash(x, y, z, 12) & 15;
            Block top = r < 8 ? Blocks.MOSS_CARPET : r < 11 ? Blocks.FERN : r < 12 ? Blocks.BROWN_MUSHROOM : null;
            if (top != null && cells.get(col, y + 1).isAir()) cells.set(col, y + 1, top.defaultBlockState());
        }
    }

    /** Frost-heaved stone polygon: a raised moss centre ringed with gravel and cobble. */
    private static void polygon(Cells cells, TileView tile, int minX, int minZ, int cx, int cz, int hs) {
        for (int x = cx - 4; x <= cx + 4; x++) {
            for (int z = cz - 4; z <= cz + 4; z++) {
                if (!inChunk(minX, minZ, x, z)) continue;
                float d = (float) Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
                if (d >= 3.5f) continue;
                int y = tile.surface(x, z) - 1;
                int col = ((z - minZ) << 4) | (x - minX);
                if (y < cells.base() || y >= cells.limit() || !paintable(cells.get(col, y).getBlock())) continue;
                Block b = d < 2.2f ? Blocks.MOSS_BLOCK : (hash(x, 0, z, 13) & 1) == 0 ? Blocks.GRAVEL : Blocks.COBBLESTONE;
                cells.set(col, y, b.defaultBlockState());
            }
        }
    }

    /** 3-6 block tapered spire of terracotta and packed mud. */
    private static void termiteMound(Cells cells, TileView tile, int minX, int minZ, int cx, int cz, int hs) {
        int h = 3 + (hs >>> 2 & 3) * 3 / 3;
        int sy = tile.surface(cx, cz);
        for (int l = 0; l < h; l++) {
            int r = l < h / 2 ? 2 : l < h - 1 ? 1 : 0;
            for (int x = cx - r; x <= cx + r; x++) {
                for (int z = cz - r; z <= cz + r; z++) {
                    if ((x - cx) * (x - cx) + (z - cz) * (z - cz) > r * r + 1) continue;
                    Block b = (hash(x, l, z, 14) & 3) == 0 ? Blocks.TERRACOTTA : Blocks.PACKED_MUD;
                    put(cells, minX, minZ, x, sy + l, z, b, false);
                }
            }
        }
    }

    /** 5-11 block tapering spire of obsidian with a blackstone foot and the odd magma block at its base. */
    private static void obsidianSpire(Cells cells, TileView tile, int minX, int minZ, int cx, int cz, int hs) {
        int h = 5 + (hs >>> 3 & 7) % 7;
        int sy = tile.surface(cx, cz);
        for (int l = 0; l < h; l++) {
            int r = l < 2 ? 2 : l < h * 2 / 3 ? 1 : 0;
            for (int x = cx - r; x <= cx + r; x++) {
                for (int z = cz - r; z <= cz + r; z++) {
                    if (r == 2 && Math.abs(x - cx) == 2 && Math.abs(z - cz) == 2) continue;
                    Block b = l < 2 ? ((hash(x, l, z, 15) & 3) == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE) : Blocks.OBSIDIAN;
                    put(cells, minX, minZ, x, sy + l, z, b, false);
                }
            }
        }
    }

    /** A plain 2-4 block cactus on sand, only where all four sides stay free (cacti break against neighbours). */
    private static void cactus(Cells cells, TileView tile, int minX, int minZ, int cx, int cz, int hs) {
        if (cx - minX < 1 || cx - minX > 14 || cz - minZ < 1 || cz - minZ > 14) return;
        int y = tile.surface(cx, cz);
        int col = ((cz - minZ) << 4) | (cx - minX);
        if (y < cells.base() + 1 || y + 4 >= cells.limit()) return;
        Block ground = cells.get(col, y - 1).getBlock();
        if (ground != Blocks.SAND && ground != Blocks.RED_SAND) return;
        int h = 2 + (hs >>> 6 & 3) % 3;
        for (int k = 0; k < h; k++) {
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int c2 = ((cz + d[1] - minZ) << 4) | (cx + d[0] - minX);
                if (!cells.get(c2, y + k).isAir()) return;
            }
        }
        for (int k = 0; k < h; k++) {
            if (!cells.get(col, y + k).isAir()) return;
            cells.set(col, y + k, Blocks.CACTUS.defaultBlockState());
        }
    }

    /**
     * Multi-arm saguaro. A vanilla cactus breaks when anything solid touches its side, so the trunk, elbows and arms
     * are green terracotta and only the tips are real cactus (air on all four sides). All in world coordinates and
     * clipped per chunk, so neighbouring chunks agree; extent is at most 4 blocks from the base (inside the scatter margin).
     */
    private static void saguaro(Cells cells, TileView tile, int minX, int minZ, int cx, int cz, int hs) {
        int y = tile.surface(cx, cz);
        if (!tile.inside(cx, cz) || !inChunkSafe(cells, y)) return;
        int h = 5 + ((hs >>> 5) & 3) * 2 / 2 + ((hs >>> 8) & 1);
        int arms = (hs >>> 9) & 3;
        if (arms == 3) arms = 2;
        Block trunk = Palettes.dyed(DyeColor.GREEN);
        // ground check (only when the base column lies in this chunk)
        if (inChunk(minX, minZ, cx, cz)) {
            int col = ((cz - minZ) << 4) | (cx - minX);
            Block ground = cells.get(col, y - 1).getBlock();
            if (ground != Blocks.SAND && ground != Blocks.RED_SAND && ground != Blocks.TERRACOTTA && ground != Blocks.COARSE_DIRT) return;
        }
        for (int k = 0; k < h; k++) put(cells, minX, minZ, cx, y + k, cz, trunk, false);
        put(cells, minX, minZ, cx, y + h, cz, Blocks.CACTUS, true);
        if (((hs >>> 11) & 1) == 0) put(cells, minX, minZ, cx, y + h + 1, cz, Blocks.CACTUS, true);
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int d0 = (hs >>> 12) & 3;
        for (int a = 0; a < arms; a++) {
            int[] d = dirs[(d0 + a * 2 + (a > 0 ? 0 : 0)) & 3];
            if (a == 1) d = dirs[(d0 + 1) & 3] ; // second arm on a different side
            int run = 1 + ((hs >>> (14 + a * 3)) & 1);
            int ay = y + 2 + ((hs >>> (15 + a * 3)) & 1) + a;
            if (ay > y + h - 2) ay = y + h - 2;
            int up = 2 + ((hs >>> (16 + a * 3)) & 1);
            int ex = cx + d[0] * run, ez = cz + d[1] * run;
            for (int r = 1; r <= run; r++) put(cells, minX, minZ, cx + d[0] * r, ay, cz + d[1] * r, trunk, false);
            for (int k = 1; k <= up; k++) put(cells, minX, minZ, ex, ay + k, ez, trunk, false);
            put(cells, minX, minZ, ex, ay + up + 1, ez, Blocks.CACTUS, true);
        }
    }

    /**
     * Glow lichen patch on the sea floor: a face state per touched direction (MultifaceBlock), waterlogged. Each lichen
     * block clings to the floor (DOWN) and to any solid block beside it at its own height.
     */
    private static void glowLichen(Cells cells, int minX, int minZ, int cx, int cz, int hs) {
        int n = 3 + (hs & 3);
        for (int k = 0; k < n; k++) {
            int x = cx + ((hs >>> (4 + k * 3)) & 3) - 1, z = cz + ((hs >>> (6 + k * 3)) & 3) - 1;
            if (!inChunk(minX, minZ, x, z)) continue;
            int col = ((z - minZ) << 4) | (x - minX);
            int y = Math.min(cells.top(col), cells.limit()) - 1;
            while (y >= cells.base() && (cells.get(col, y).isAir() || !cells.get(col, y).getFluidState().isEmpty())) y--;
            if (y < cells.base() + 1 || y + 2 >= cells.limit()) continue;
            Block floor = cells.get(col, y).getBlock();
            if (floor == Blocks.GLOW_LICHEN) continue;
            if (cells.get(col, y + 1).getBlock() != Blocks.WATER) continue;
            BlockState st = Blocks.GLOW_LICHEN.defaultBlockState()
                    .setValue(BlockStateProperties.WATERLOGGED, true)
                    .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int nx = x + d.getStepX(), nz = z + d.getStepZ();
                if (!inChunk(minX, minZ, nx, nz)) continue;
                BlockState nb = cells.get(((nz - minZ) << 4) | (nx - minX), y + 1);
                if (!nb.isAir() && nb.getFluidState().isEmpty() && nb.isSolid()) {
                    st = st.setValue(MultifaceBlock.getFaceProperty(d), true);
                }
            }
            cells.set(col, y + 1, st);
        }
    }

    private static boolean inChunkSafe(Cells cells, int y) {
        return y >= cells.base() + 1 && y + 14 < cells.limit();
    }
}
