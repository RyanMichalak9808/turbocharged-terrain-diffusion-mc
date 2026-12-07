package com.github.xandergos.terraindiffusionmc.biomev2;

/** Domain C: arid, steppe, rain-shadow and volcanic land (14 zones). */
final class AridVolcanicClassifier {
    private AridVolcanicClassifier() {
    }

    private static boolean lith(TerrainContext c, int i, Lithology l) {
        return c.lith[i] == l.ordinal();
    }

    /** Closed basins the router tests before anything else (salt pans, oases, geothermal terraces). */
    static int depression(TerrainContext c, int i) {
        if (lith(c, i, Lithology.VOLCANIC_BASALT) && c.tpi64[i] < -3 && c.variant[i] > 0.75f) return Zone.GEOTHERMAL.id;
        if (c.rainEff[i] < 0.22f && c.tpi16[i] < -6 && c.variant[i] > 0.88f) return Zone.OASIS.id;
        if (c.rainEff[i] < 0.22f && c.tpi64[i] < -8 && c.slope[i] < 4) return Zone.SALT_PAN.id;
        return 0;
    }

    /** Lava flows on volcanic flanks, tested with the montane band. */
    static int volcanicFlank(TerrainContext c, int i) {
        float h = c.h[i], s = c.slope[i];
        if (lith(c, i, Lithology.VOLCANIC_BASALT) && h >= 0.25f && h <= 0.55f && s >= 10 && s <= 30) return Zone.LAVA_FLOW.id;
        return 0;
    }

    /** The rest of Domain C, for land with h &lt; 0.28. */
    static int arid(TerrainContext c, int i) {
        float rain = c.rainEff[i];
        if (rain >= 0.35f) return 0;
        float t = c.tempEff[i], s = c.slope[i], v = c.variant[i];
        int z = depression(c, i);
        if (z != 0) return z;
        if (lith(c, i, Lithology.VOLCANIC_BASALT) && s < 15) return Zone.ASH_WASTE.id;
        if (rain >= 0.32f) return 0;
        if (lith(c, i, Lithology.RED_SANDSTONE) && rain < 0.25f && s >= 15 && s <= 40 && v > 0.45f) return Zone.SLICKROCK.id;
        if (lith(c, i, Lithology.RED_SANDSTONE) && rain < 0.22f && s > 18) return Zone.HOODOO_BADLANDS.id;
        if (lith(c, i, Lithology.KARST_LIMESTONE) && rain < 0.25f && s > 20) return Zone.CHALK_BADLANDS.id;
        if (rain < 0.25f && c.tpi64[i] < -3 && s >= 6 && s <= 18) return Zone.BAJADA.id;
        if (t > 0.5f && rain < 0.12f && s < 22) return Zone.ERG.id;
        if (t > 0.35f && rain < 0.18f && v > 0.55f) return Zone.REG.id;
        if (t > 0.55f && rain >= 0.15f && rain <= 0.28f) return Zone.SAGUARO_SCRUB.id;
        if (t > 0.35f && rain >= 0.18f) return Zone.DRY_SAVANNA.id;
        if (c.rainShadow[i] > 0.25f && t >= -0.1f && t <= 0.45f) return Zone.SAGEBRUSH_STEPPE.id;
        return 0;
    }
}
