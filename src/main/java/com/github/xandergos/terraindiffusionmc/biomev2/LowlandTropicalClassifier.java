package com.github.xandergos.terraindiffusionmc.biomev2;

/** Domains D (temperate, boreal and glacial lowlands, 14 zones) and E (tropical, 5 zones). */
final class LowlandTropicalClassifier {
    private LowlandTropicalClassifier() {
    }

    private static boolean karst(TerrainContext c, int i) {
        return c.lith[i] == Lithology.KARST_LIMESTONE.ordinal();
    }

    /** Peat bogs: waterlogged lowland bowls. */
    static int bog(TerrainContext c, int i) {
        float t = c.tempEff[i];
        if (t >= -0.25f && t <= 0.30f && c.rainEff[i] > 0.60f && c.formTpi[i] < -5 && c.formSlope[i] < 5) return Zone.PEAT_BOG.id;
        return 0;
    }

    /** High-country larch and aspen, called with the montane band. */
    static int larch(TerrainContext c, int i) {
        float t = c.tempEff[i], h = c.h[i];
        if (t >= ClimateFit.SNOW_LINE && t <= -0.1f && h >= 0.20f && h <= 0.40f && c.variant[i] > 0.72f) return Zone.LARCH_ASPEN.id;
        return 0;
    }

    /** Domain E, tropical and subtropical land. */
    static int tropical(TerrainContext c, int i) {
        float rain = c.rainEff[i], s = c.formSlope[i], h = c.h[i];
        if (karst(c, i) && s > 35 && c.tempEff[i] > 0.45f) return Zone.KARST_TOWER_JUNGLE.id;
        if (c.rainMm[i] >= 1500f && s >= 10 && s <= 28 && c.variant[i] > 0.60f) return Zone.BAMBOO_FOOTHILLS.id;
        if (c.rainMm[i] >= 2000f && h < 0.22f) return Zone.EQUATORIAL_RAINFOREST.id;
        if (c.rainMm[i] >= 1300f && h < 0.25f) return Zone.MONSOON_WOODLAND.id;
        return 0;
    }

    /** Cloud forests on wet windward flanks. */
    static int cloudForest(TerrainContext c, int i) {
        float h = c.h[i];
        if (h >= 0.25f && h <= 0.48f && c.rainEff[i] > 0.75f && c.tempEff[i] > 0.15f) return Zone.CLOUD_FOREST.id;
        return 0;
    }

    /** Domain D: the temperate, boreal and glacial lowlands, most specific rule first. */
    static int temperate(TerrainContext c, int i) {
        float t = c.tempEff[i], rain = c.rainEff[i], s = c.formSlope[i], v = c.variant[i];
        float tpi64 = c.formTpi[i], h = c.h[i];
        if (rain > 0.60f && tpi64 < -4 && t >= -0.1f && t <= 0.5f && v > 0.85f) return Zone.PALE_HOLLOW.id;
        if (rain > 0.65f && tpi64 < -4 && t >= 0f && t <= 0.35f) return Zone.DARKWOOD_RAVINE.id;
        int bog = bog(c, i);
        if (bog != 0) return bog;
        if (t >= ClimateFit.SNOW_LINE && t <= 0f && rain > 0.5f && tpi64 < 0) return Zone.GIANT_CONIFER_BASIN.id;
        if (c.coastDist[i] < 96 && rain > 0.75f && t >= 0f && t <= 0.30f) return Zone.COASTAL_RAINFOREST.id;
        if (rain >= 0.40f && rain <= 0.65f && t >= -0.05f && t <= 0.5f && tpi64 > 1 && v >= 0.45f && v <= 0.70f) return Zone.BIRCH_UPLANDS.id;
        if (t >= -0.30f && t <= 0.05f && rain >= 0.50f && rain <= 0.75f && h >= 0.12f && h <= 0.28f && s < 12 && v < 0.3f)
            return Zone.HEATHLAND.id;
        if (t >= ClimateFit.SNOW_LINE && t <= -0.2f && s < 10 && v >= 0.25f && v <= 0.45f) return Zone.DRUMLIN_FIELD.id;
        if (karst(c, i) && t >= 0f && t <= 0.45f && s < 6 && rain >= 0.30f && rain <= 0.55f) return Zone.ALVAR.id;
        if (t >= ClimateFit.SNOW_LINE && t <= -0.25f) return Zone.BOREAL_TAIGA.id;
        if (c.moisture[i] >= 1.6f && rain <= 0.72f && t >= -0.25f && t <= 0.45f && v >= 0.24f && v <= 0.70f) return Zone.BROADLEAF_WOODLAND.id;
        if (s < 8 && c.moisture[i] >= 0.8f && c.moisture[i] < 1.6f && t >= -0.1f && t <= 0.45f)
            return v > 0.78f ? Zone.WILDFLOWER_MEADOW.id : Zone.LOESS_PLAINS.id;
        return 0;
    }
}
