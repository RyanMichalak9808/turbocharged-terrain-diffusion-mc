package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.biome.TerrainBiomeCatalog;

/**
 * The 62 specialised (+18 gap-filling, 19 baseline) ecological and geological zones of Biome Classifier V2.
 *
 * <p>A zone is not a Minecraft biome: every zone maps to one vanilla base biome ({@link #biome}),
 * which is what the client, mob spawning, weather, tints and structures see. The zone itself rides
 * along as a per-column tag ({@link TerrainTags}) so the surface pass can paint it. Ids are stable
 * save data (they are stored in tile tags only, never in the world), 0 means "no zone".</p>
 */
public enum Zone {
    NONE(0, "none", TerrainBiomeCatalog.PLAINS),
    ABYSSAL_TRENCH(1, "Abyssal Trench & Rift", TerrainBiomeCatalog.DEEP_COLD_OCEAN),
    ABYSSAL_PLAIN(2, "Bioluminescent Abyssal Plain", TerrainBiomeCatalog.DEEP_OCEAN),
    SEAMOUNT(3, "Volcanic Seamount / Guyot", TerrainBiomeCatalog.DEEP_LUKEWARM_OCEAN),
    DROP_OFF(4, "Continental Drop-Off", TerrainBiomeCatalog.DEEP_OCEAN),
    SUNLIT_SHELF(5, "Sunlit Shelf & Seagrass Meadow", TerrainBiomeCatalog.LUKEWARM_OCEAN),
    BARRIER_REEF(6, "Barrier Coral Reef & Atoll Rim", TerrainBiomeCatalog.WARM_OCEAN),
    KELP_FOREST(7, "Cold Kelp Forest", TerrainBiomeCatalog.COLD_OCEAN),
    POLAR_PACK_ICE(8, "Polar Pack Ice & Glacier Tongue", TerrainBiomeCatalog.DEEP_FROZEN_OCEAN),
    SEA_CLIFFS(9, "Sheer Sea Cliffs & Palisades", TerrainBiomeCatalog.STONY_SHORE),
    FJORD_WALLS(10, "Glacial Fjord Walls", TerrainBiomeCatalog.SNOWY_SLOPES),
    TIDAL_MUDFLATS(11, "Tidal Mudflats & Salt Marsh", TerrainBiomeCatalog.SWAMP),
    DUNE_SPIT(12, "Barrier Dune Spit", TerrainBiomeCatalog.BEACH),
    BLACK_SAND_BEACH(13, "Volcanic Black-Sand Beach", TerrainBiomeCatalog.STONY_SHORE),
    MANGROVE_COAST(14, "Tropical Mangrove Coast", TerrainBiomeCatalog.MANGROVE_SWAMP),
    TIDEPOOL_HEADLAND(15, "Rocky Tidepool Headland", TerrainBiomeCatalog.STONY_SHORE),
    ERG(16, "Erg Sand Sea", TerrainBiomeCatalog.DESERT),
    REG(17, "Reg Gravel Desert Pavement", TerrainBiomeCatalog.DESERT),
    SALT_PAN(18, "Endorheic Salt Pan", TerrainBiomeCatalog.DESERT),
    SAGEBRUSH_STEPPE(19, "Rain-Shadow Sagebrush Steppe", TerrainBiomeCatalog.SAVANNA),
    HOODOO_BADLANDS(20, "Eroded Hoodoo & Slot Badlands", TerrainBiomeCatalog.ERODED_BADLANDS),
    BAJADA(21, "Alluvial Fan & Desert Bajada", TerrainBiomeCatalog.DESERT),
    DRY_SAVANNA(22, "Dry Savanna & Kopje Outcrops", TerrainBiomeCatalog.SAVANNA),
    LOESS_PLAINS(23, "Fertile Loess Plains", TerrainBiomeCatalog.PLAINS),
    WILDFLOWER_MEADOW(24, "Sunflower & Wildflower Meadow", TerrainBiomeCatalog.SUNFLOWER_PLAINS),
    BROADLEAF_WOODLAND(25, "Temperate Broadleaf Woodland", TerrainBiomeCatalog.FOREST),
    BIRCH_UPLANDS(26, "Silver Birch Uplands", TerrainBiomeCatalog.OLD_GROWTH_BIRCH_FOREST),
    DARKWOOD_RAVINE(27, "Ancient Darkwood Ravine", TerrainBiomeCatalog.DARK_FOREST),
    PALE_HOLLOW(28, "Mist-Shrouded Pale Hollow", TerrainBiomeCatalog.PALE_GARDEN),
    BOREAL_TAIGA(29, "Boreal Spruce Taiga", TerrainBiomeCatalog.TAIGA),
    GIANT_CONIFER_BASIN(30, "Giant Old-Growth Conifer Basin", TerrainBiomeCatalog.OLD_GROWTH_PINE_TAIGA),
    PEAT_BOG(31, "Peat Bog & Fen Depression", TerrainBiomeCatalog.SWAMP),
    EQUATORIAL_RAINFOREST(32, "Equatorial Rainforest Basin", TerrainBiomeCatalog.JUNGLE),
    MONSOON_WOODLAND(33, "Monsoon Open Woodland", TerrainBiomeCatalog.SPARSE_JUNGLE),
    BAMBOO_FOOTHILLS(34, "Bamboo Foothill Thicket", TerrainBiomeCatalog.BAMBOO_JUNGLE),
    KARST_TOWER_JUNGLE(35, "Karst Tower Jungle", TerrainBiomeCatalog.JUNGLE),
    CLOUD_FOREST(36, "Montane Cloud Forest", TerrainBiomeCatalog.JUNGLE),
    CHERRY_TERRACES(37, "Foothill Cherry Terraces", TerrainBiomeCatalog.CHERRY_GROVE),
    MONTANE_CONIFER(38, "Montane Conifer Slope", TerrainBiomeCatalog.GROVE),
    KRUMMHOLZ(39, "Sub-Alpine Krummholz", TerrainBiomeCatalog.SNOWY_TAIGA),
    ALPINE_MEADOW(40, "Alpine Wildflower Meadow", TerrainBiomeCatalog.MEADOW),
    TUNDRA_FELLFIELD(41, "Periglacial Tundra & Fellfield", TerrainBiomeCatalog.SNOWY_PLAINS),
    GLACIAL_CIRQUE(42, "Glacial Cirque & Blue-Ice Field", TerrainBiomeCatalog.FROZEN_PEAKS),
    JAGGED_SUMMIT(43, "Jagged Summit / Volcanic Rim", TerrainBiomeCatalog.JAGGED_PEAKS),
    SAGUARO_SCRUB(44, "Saguaro & Cholla Cactus Scrub", TerrainBiomeCatalog.DESERT),
    SLICKROCK(45, "Red Rock Slickrock & Canyon", TerrainBiomeCatalog.BADLANDS),
    CHALK_BADLANDS(46, "Chalk & Gypsum White Badlands", TerrainBiomeCatalog.ERODED_BADLANDS),
    OASIS(47, "Artesian Oasis Spring Basin", TerrainBiomeCatalog.JUNGLE),
    LARCH_ASPEN(48, "Autumnal Larch & Aspen Highlands", TerrainBiomeCatalog.OLD_GROWTH_BIRCH_FOREST),
    COASTAL_RAINFOREST(49, "Coastal Temperate Rainforest", TerrainBiomeCatalog.OLD_GROWTH_SPRUCE_TAIGA),
    HEATHLAND(50, "Windswept Heathland & Moor", TerrainBiomeCatalog.MEADOW),
    ALVAR(51, "Karst Limestone Pavement", TerrainBiomeCatalog.PLAINS),
    DRUMLIN_FIELD(52, "Glacial Drumlin & Kettle Field", TerrainBiomeCatalog.TAIGA),
    GEOTHERMAL(53, "Geothermal Geyser & Sinter Terraces", TerrainBiomeCatalog.STONY_PEAKS),
    LAVA_FLOW(54, "Obsidian Lava Flow & Scoria Field", TerrainBiomeCatalog.STONY_PEAKS),
    ASH_WASTE(55, "Volcanic Ash & Pumice Wastes", TerrainBiomeCatalog.WINDSWEPT_GRAVELLY_HILLS),
    BASALT_COAST(56, "Basalt Column & Sea-Stack Coast", TerrainBiomeCatalog.STONY_SHORE),
    KELP_CATHEDRAL(57, "Bioluminescent Kelp Cathedral", TerrainBiomeCatalog.DEEP_LUKEWARM_OCEAN),
    BRINE_POOL(58, "Abyssal Brine Pool & Cold Seep", TerrainBiomeCatalog.DEEP_COLD_OCEAN),
    BLUE_HOLE(59, "Submerged Karst Blue Hole", TerrainBiomeCatalog.WARM_OCEAN),
    RAZORBACK(60, "Knife-Edge Ridge Razorback", TerrainBiomeCatalog.JAGGED_PEAKS),
    BLOCKFIELD(61, "Periglacial Blockfield", TerrainBiomeCatalog.SNOWY_SLOPES),
    CUSHION_SCREE(62, "Sub-Nival Cushion-Plant Scree", TerrainBiomeCatalog.MEADOW),
    // Baseline zones (3.11.0): plain vanilla-biome land that no specialised zone claims. They carry the
    // biome and tags but no special palette, so V2 covers every column and V1's rule engine is not needed.
    BASE_PLAINS(63, "Plains", TerrainBiomeCatalog.PLAINS),
    BASE_FOREST(64, "Forest", TerrainBiomeCatalog.FOREST),
    BASE_BIRCH(65, "Birch Forest", TerrainBiomeCatalog.BIRCH_FOREST),
    BASE_FLOWER_FOREST(66, "Flower Forest", TerrainBiomeCatalog.FLOWER_FOREST),
    BASE_TAIGA(67, "Taiga", TerrainBiomeCatalog.TAIGA),
    BASE_SNOWY_TAIGA(68, "Snowy Taiga", TerrainBiomeCatalog.SNOWY_TAIGA),
    BASE_SNOWY_PLAINS(69, "Snowy Plains", TerrainBiomeCatalog.SNOWY_PLAINS),
    BASE_DESERT(70, "Desert", TerrainBiomeCatalog.DESERT),
    BASE_SAVANNA(71, "Savanna", TerrainBiomeCatalog.SAVANNA),
    BASE_JUNGLE(72, "Jungle", TerrainBiomeCatalog.JUNGLE),
    BASE_SWAMP(73, "Swamp", TerrainBiomeCatalog.SWAMP),
    BASE_BADLANDS(74, "Badlands", TerrainBiomeCatalog.BADLANDS),
    BASE_WINDSWEPT(75, "Windswept Hills", TerrainBiomeCatalog.WINDSWEPT_HILLS),
    BASE_SNOWY_SLOPES(76, "Snowy Slopes", TerrainBiomeCatalog.SNOWY_SLOPES),
    BASE_STONY_PEAKS(77, "Stony Peaks", TerrainBiomeCatalog.STONY_PEAKS),
    ICE_SPIKE_FLATS(78, "Ice Spike Flats", TerrainBiomeCatalog.ICE_SPIKES),
    MUSHROOM_ISLE(79, "Mushroom Meadow", TerrainBiomeCatalog.MUSHROOM_FIELDS),
    BASE_OCEAN(80, "Open Ocean", TerrainBiomeCatalog.OCEAN),
    BASE_BEACH(81, "Beach", TerrainBiomeCatalog.BEACH),
    // Domain H: 18 gap-filling zones (the #63-#80 list), evaluated right before the baseline layer. Ids 82-99 because 63-81 are baseline zones.
    SHINGLE_BEACH(82, "Shingle & Cobble Storm Beach", TerrainBiomeCatalog.STONY_SHORE),
    COASTAL_STRAND(83, "Coastal Strand & Sea-Oat Flats", TerrainBiomeCatalog.BEACH),
    SHELTERED_COVE(84, "Sheltered Cove & Gravel Bar", TerrainBiomeCatalog.BEACH),
    SUBPOLAR_SHOAL(85, "Sub-Polar Pebbled Shoal", TerrainBiomeCatalog.COLD_OCEAN),
    TWILIGHT_SLOPE(86, "Twilight Pelagic Slope", TerrainBiomeCatalog.DEEP_OCEAN),
    TEMPERATE_RAINFOREST(87, "Temperate Moss & Fern Rainforest", TerrainBiomeCatalog.OLD_GROWTH_PINE_TAIGA),
    SHADED_FOOTHILL_WOODS(88, "Shaded Pole-Facing Foothill Woods", TerrainBiomeCatalog.DARK_FOREST),
    SUNLIT_OAK_HILLS(89, "Sunlit Terraced Oak & Meadow Hills", TerrainBiomeCatalog.MEADOW),
    CHAPARRAL(90, "Chaparral & Maquis Scrub Hills", TerrainBiomeCatalog.WINDSWEPT_SAVANNA),
    BRACKEN_UPLAND(91, "Bracken & Gorse Upland Slopes", TerrainBiomeCatalog.WINDSWEPT_HILLS),
    PIEDMONT_BENCH(92, "Alluvial Piedmont Bench", TerrainBiomeCatalog.PLAINS),
    LICHEN_TAIGA_ECOTONE(93, "Lichen-Tundra Taiga Ecotone", TerrainBiomeCatalog.SNOWY_TAIGA),
    CRYIC_STEPPE(94, "Cryic Steppe & Permafrost Barrens", TerrainBiomeCatalog.SNOWY_PLAINS),
    BOREAL_CARR(95, "Sub-Boreal Birch & Willow Carr", TerrainBiomeCatalog.TAIGA),
    THORNBUSH_FLATS(96, "Semi-Arid Thornbush & Mesquite Flats", TerrainBiomeCatalog.SAVANNA),
    MONTANE_SAVANNA(97, "Tropical Montane Savanna Plateau", TerrainBiomeCatalog.SAVANNA_PLATEAU),
    MONSOON_DECIDUOUS(98, "Monsoon Dry Deciduous Woodland", TerrainBiomeCatalog.SPARSE_JUNGLE),
    DESERT_PAVEMENT(99, "Caliche & Desert Pavement Flats", TerrainBiomeCatalog.DESERT),
    COLD_STEPPE(100, "Cold Steppe & Gravel Barrens", TerrainBiomeCatalog.PLAINS),
    HIGH_DESERT(101, "High Cold Desert", TerrainBiomeCatalog.WINDSWEPT_GRAVELLY_HILLS),
    BASE_DARK_FOREST(102, "Dark Forest", TerrainBiomeCatalog.DARK_FOREST);

    public final int id;
    public final String label;
    private final short biome;

    private static final Zone[] BY_ID = new Zone[128];
    static {
        for (Zone z : values()) BY_ID[z.id] = z;
    }

    Zone(int id, String label, short biome) {
        this.id = id;
        this.label = label;
        this.biome = biome;
    }

    public static Zone byId(int id) {
        return id >= 0 && id < BY_ID.length ? BY_ID[id] : NONE;
    }

    /** Lower-case snake name for commands, e.g. {@code glacial_cirque}. */
    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static Zone byKey(String key) {
        for (Zone z : values()) if (z != NONE && z.key().equals(key)) return z;
        return null;
    }

    /** The biome this zone maps to before any per-column choice. */
    short baseBiome() {
        return biome;
    }

    /** The vanilla base biome (a TerrainBiomeCatalog index) for a column of this zone. */
    public short biome(TerrainContext c, int i) {
        if (this == JAGGED_SUMMIT || this == RAZORBACK) {
            return c.tempEff[i] >= ClimateFit.SNOW_LINE ? TerrainBiomeCatalog.STONY_PEAKS : TerrainBiomeCatalog.JAGGED_PEAKS;
        }
        if (this == BASE_OCEAN) {
            float t = c.tempEff[i];
            boolean deep = c.depth[i] > 28f;
            if (t > 0.5f) return TerrainBiomeCatalog.WARM_OCEAN;
            if (t > 0.1f) return deep ? TerrainBiomeCatalog.DEEP_LUKEWARM_OCEAN : TerrainBiomeCatalog.LUKEWARM_OCEAN;
            if (t > -0.2f) return deep ? TerrainBiomeCatalog.DEEP_OCEAN : TerrainBiomeCatalog.OCEAN;
            if (t > -0.45f) return deep ? TerrainBiomeCatalog.DEEP_COLD_OCEAN : TerrainBiomeCatalog.COLD_OCEAN;
            return deep ? TerrainBiomeCatalog.DEEP_FROZEN_OCEAN : TerrainBiomeCatalog.FROZEN_OCEAN;
        }
        if (this == BASE_BEACH || this == DUNE_SPIT || this == COASTAL_STRAND || this == SHELTERED_COVE)
            return c.tempEff[i] < ClimateFit.SNOW_LINE ? TerrainBiomeCatalog.SNOWY_BEACH : TerrainBiomeCatalog.BEACH;
        return biome;
    }
}
