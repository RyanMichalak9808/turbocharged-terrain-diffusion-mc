package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.biome.TerrainBiomeCatalog;

/**
 * Which climates each land zone may appear in, after how vegetation is spread over the real world.
 *
 * <ul>
 *   <li><b>Dry or not</b> depends on temperature as well as rain: the K&ouml;ppen threshold is {@code 20 T + 140} mm a year.
 *   Below half of it is desert, below all of it steppe. 400 mm is steppe at 18 degrees C and forest at 5.</li>
 *   <li><b>Tree line</b>: trees need a growing season (days above 0.9 degrees) of at least 94 days with a mean of 6.4 degrees
 *   (Paulsen and K&ouml;rner 2014). The model's seasonality gives both, so the tree line lies high in the tropics and
 *   reaches the plains in the far north.</li>
 *   <li><b>Snow line</b>: snow biomes start where the yearly mean falls below 0 degrees, which is where it freezes for more
 *   than half of the year.</li>
 * </ul>
 *
 * <p>Temperature falls steadily with altitude, so zones that need different climates end up apart by themselves.</p>
 */
final class ClimateFit {
    private ClimateFit() {
    }

    /** 0 degrees C in {@code tempEff} units. */
    static final float SNOW_LINE = -0.5f;
    private static final float TREE_SEASON_MEAN = 6.4f, TREE_SEASON_DAYS = 94f, SEASON_BASE = 0.9f;

    /** The driest climate that still carries taiga (Verkhoyansk has about 170 mm a year). */
    static final float DRIEST_TAIGA_MM = 150f;

    private enum Need {
        ANY, SNOW, SNOW_WOODS, GREEN, WOODS, BOREAL, MILD_WOODS, WET, DESERT, BADLANDS, SAVANNA, JUNGLE, SPARSE_JUNGLE, CLOUD, OASIS, MANGROVE
    }

    private static final Need[] NEED = new Need[128];

    static {
        java.util.Arrays.fill(NEED, Need.ANY);
        for (Zone z : Zone.values()) NEED[z.id] = need(z);
    }

    private static Need need(Zone z) {
        switch (z) {
            // Rock and shores: their own rules decide, and their biome follows the temperature.
            case NONE, JAGGED_SUMMIT, RAZORBACK, DUNE_SPIT, COASTAL_STRAND, SHELTERED_COVE, BASE_BEACH -> {
                return Need.ANY;
            }
            case CLOUD_FOREST -> {
                return Need.CLOUD;
            }
            case OASIS -> {
                return Need.OASIS;
            }
            default -> {
            }
        }
        return switch (z.baseBiome()) {
            case TerrainBiomeCatalog.SNOWY_PLAINS, TerrainBiomeCatalog.SNOWY_SLOPES, TerrainBiomeCatalog.FROZEN_PEAKS,
                 TerrainBiomeCatalog.JAGGED_PEAKS, TerrainBiomeCatalog.ICE_SPIKES -> Need.SNOW;
            case TerrainBiomeCatalog.SNOWY_TAIGA, TerrainBiomeCatalog.GROVE -> Need.SNOW_WOODS;
            case TerrainBiomeCatalog.TAIGA, TerrainBiomeCatalog.OLD_GROWTH_PINE_TAIGA, TerrainBiomeCatalog.OLD_GROWTH_SPRUCE_TAIGA -> Need.BOREAL;
            case TerrainBiomeCatalog.FOREST, TerrainBiomeCatalog.BIRCH_FOREST, TerrainBiomeCatalog.OLD_GROWTH_BIRCH_FOREST,
                 TerrainBiomeCatalog.CHERRY_GROVE -> Need.WOODS;
            case TerrainBiomeCatalog.DARK_FOREST, TerrainBiomeCatalog.FLOWER_FOREST, TerrainBiomeCatalog.PALE_GARDEN -> Need.MILD_WOODS;
            case TerrainBiomeCatalog.SWAMP -> Need.WET;
            case TerrainBiomeCatalog.DESERT -> Need.DESERT;
            case TerrainBiomeCatalog.BADLANDS, TerrainBiomeCatalog.ERODED_BADLANDS -> Need.BADLANDS;
            case TerrainBiomeCatalog.SAVANNA, TerrainBiomeCatalog.SAVANNA_PLATEAU, TerrainBiomeCatalog.WINDSWEPT_SAVANNA -> Need.SAVANNA;
            case TerrainBiomeCatalog.JUNGLE, TerrainBiomeCatalog.BAMBOO_JUNGLE -> Need.JUNGLE;
            case TerrainBiomeCatalog.SPARSE_JUNGLE -> Need.SPARSE_JUNGLE;
            case TerrainBiomeCatalog.MANGROVE_SWAMP -> Need.MANGROVE;
            case TerrainBiomeCatalog.STONY_SHORE, TerrainBiomeCatalog.BEACH -> Need.ANY;
            default -> Need.GREEN;
        };
    }

    static boolean fits(int zone, TerrainContext c, int i) {
        float t = c.tempC[i], dry = c.moisture[i], mm = c.rainMm[i];
        boolean trees = c.treeMargin[i] >= 0f;
        return switch (NEED[zone]) {
            case ANY -> true;
            case SNOW -> t < 0f;
            case SNOW_WOODS -> t < 0f && trees && mm >= DRIEST_TAIGA_MM;
            case GREEN -> t >= 0f;
            case WOODS -> t >= 0f && trees && dry >= 0.95f;
            case BOREAL -> t >= 0f && t < 11f && trees && dry >= 0.9f;
            case MILD_WOODS -> t >= 6f && trees && dry >= 1.2f;
            case WET -> t >= 3f && dry >= 1.6f;
            case DESERT -> t >= 9f && dry < 0.55f;
            case BADLANDS -> t >= 9f && dry < 0.85f;
            case SAVANNA -> t >= 17f && dry >= 0.35f && dry < 2.8f;
            case JUNGLE -> t >= 20f && mm >= 1500f;
            case SPARSE_JUNGLE -> t >= 19f && mm >= 1000f;
            case CLOUD -> t >= 11f && mm >= 1500f;
            case OASIS -> t >= 17f && dry < 0.55f;
            case MANGROVE -> t >= 19f && mm >= 900f;
        };
    }

    /**
     * How far a climate is on the right side of the tree line (0 or more: trees grow). The year is a sine wave around
     * the mean whose standard deviation is the model's temperature seasonality.
     */
    static float treeMargin(float meanC, float seasonSd) {
        float amp = Math.max(0.3f, 1.4142f * seasonSd);
        float x = (SEASON_BASE - meanC) / amp;
        if (x >= 1f) return -10f;
        float mean, days;
        if (x <= -1f) {
            mean = meanC;
            days = 365f;
        } else {
            double half = Math.acos(x);
            mean = meanC + amp * (float) (Math.sin(half) / half);
            days = (float) (365.0 * half / Math.PI);
        }
        return Math.min(mean - TREE_SEASON_MEAN, (days - TREE_SEASON_DAYS) / 10f);
    }

    /** Yearly rain over the K&ouml;ppen dryness threshold: under 0.5 desert, under 1 steppe. */
    static float moisture(float meanC, float mm) {
        return mm / Math.max(40f, 20f * meanC + 140f);
    }
}
