package com.github.xandergos.terraindiffusionmc.biomev2;

/**
 * Domain G: the baseline land biomes (plains, forests, taiga, desert, savanna, jungle, swamp, hills and
 * snowy ground). These are what the V1 rule engine used to supply under the specialised zones; they run
 * last so every land column ends up with a zone and V1 is not evaluated on V2 worlds.
 */
final class BaselineClassifier {
    private BaselineClassifier() {
    }

    static int land(TerrainContext c, int i) {
        float t = c.tempEff[i], rain = c.rainEff[i], s = c.slope[i], v = c.variant[i], h = c.h[i];
        if (c.coastDist[i] < 12f && h < 0.04f && s < 22f) return Zone.BASE_BEACH.id;
        if (s > 38f && h >= 0.2f) return t < ClimateFit.SNOW_LINE ? Zone.BASE_SNOWY_SLOPES.id : Zone.BASE_STONY_PEAKS.id;
        if (h >= 0.22f && c.formSlope[i] > 20f && t >= ClimateFit.SNOW_LINE && t < 0.3f && c.moisture[i] >= 0.8f) return Zone.BASE_WINDSWEPT.id;
        // Rare flat patches (variant is a uniform 0..1 field with ~450 block features).
        if (t < -0.6f && s < 6f && h < 0.2f && v > 0.955f) return Zone.ICE_SPIKE_FLATS.id;
        if (t > 0.2f && t < 0.6f && rain > 0.7f && h < 0.1f && s < 8f && v > 0.975f) return Zone.MUSHROOM_ISLE.id;
        return byClimate(c, i);
    }

    /**
     * The plain biome of a climate, from temperature, rain and the tree line alone. It fits every climate it is given,
     * so it also stands in for a specialised zone that does not ({@link ClimateFit}).
     */
    static int byClimate(TerrainContext c, int i) {
        float t = c.tempC[i], mm = c.rainMm[i], m = c.moisture[i], s = c.formSlope[i], v = c.variant[i];
        boolean trees = c.treeMargin[i] >= 0f;
        if (t < 0f) return trees && m >= 0.8f && mm >= ClimateFit.DRIEST_TAIGA_MM ? Zone.BASE_SNOWY_TAIGA.id
                : c.h[i] >= 0.28f && s > 12f ? Zone.BASE_SNOWY_SLOPES.id : Zone.BASE_SNOWY_PLAINS.id;
        // Dry land just below the snow line is bare: gravel and frost-broken rock, as in the Pamirs or on the Altiplano.
        if (m < 0.8f && t < 4f) return Zone.HIGH_DESERT.id;
        // Cold deserts (Gobi, Ladakh) are gravel plains and bare hills with stretches of thin steppe between them.
        if (m < 0.4f && t < 9f && v < 0.5f) return Zone.HIGH_DESERT.id;
        if (m < 0.5f) return t < 9f ? Zone.COLD_STEPPE.id : t > 14f && v > 0.85f ? Zone.BASE_BADLANDS.id : Zone.BASE_DESERT.id;
        if (m < 1f) return t < 9f ? Zone.COLD_STEPPE.id : t < 17f ? Zone.BASE_PLAINS.id : Zone.BASE_SAVANNA.id;
        if (!trees) return s > 18f ? Zone.CUSHION_SCREE.id : Zone.ALPINE_MEADOW.id;
        if (t < 5f) return Zone.BASE_TAIGA.id;
        if (t >= 20f) {
            if (mm >= 2000f) return Zone.BASE_JUNGLE.id;
            if (mm >= 1300f) return Zone.MONSOON_WOODLAND.id;
            if (m < 1.8f) return Zone.BASE_SAVANNA.id;
        }
        if (mm > 1100f && t > 8f && c.formTpi[i] < -1f && s < 5f) return Zone.BASE_SWAMP.id;
        if (m < 1.25f) return Zone.BASE_PLAINS.id;
        // Which trees: broad stands a few hundred blocks across, within what the climate allows.
        if (v > 0.86f && t >= 7f) return Zone.BASE_FLOWER_FOREST.id;
        if (v > 0.70f && t >= 6f && m >= 1.6f) return Zone.BASE_DARK_FOREST.id;
        if (v < 0.24f && t < 16f) return Zone.BASE_BIRCH.id;
        return Zone.BASE_FOREST.id;
    }
}
