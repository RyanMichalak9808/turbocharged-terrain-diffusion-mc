package com.github.xandergos.terraindiffusionmc.biomev2;

/** Domain C: arid, steppe, rain-shadow and volcanic land (14 zones). */
final class AridVolcanicClassifier {
    private AridVolcanicClassifier() {
    }

    private static boolean lith(TerrainContext c, int i, Lithology l) {
        return c.lith[i] == l.ordinal();
    }

    /** Volcanic ground covers the middle of a volcanic province; lava and hot springs only its very heart. */
    private static final float ASH_CORE = 0.5f, VENT_CORE = 0.7f;

    /** Closed basins the router tests before anything else (salt pans, oases, geothermal terraces). */
    static int depression(TerrainContext c, int i) {
        float t = c.tempEff[i], m = c.moisture[i];
        if (c.volcanic[i] > VENT_CORE && t > 0f && c.formTpi[i] < -3 && c.variant[i] > 0.6f) return Zone.GEOTHERMAL.id;
        if (m >= 0.5f || t < 0f) return 0;     // dry basins of the cold lands are steppe, not desert
        if (t > 0.35f && c.formTpi[i] < -6 && c.formSlope[i] < 7 && c.variant[i] > 0.94f) return Zone.OASIS.id;
        if (c.formTpi[i] < -6 && c.formSlope[i] < 4) return Zone.SALT_PAN.id;
        return 0;
    }

    /** Lava flows on volcanic flanks, tested with the montane band. */
    static int volcanicFlank(TerrainContext c, int i) {
        float h = c.h[i], s = c.formSlope[i];
        if (c.volcanic[i] > VENT_CORE && c.tempEff[i] > 0f && h >= 0.22f && h <= 0.55f && s >= 10 && s <= 32) return Zone.LAVA_FLOW.id;
        return 0;
    }

    /** The rest of Domain C, for land with h &lt; 0.28. */
    static int arid(TerrainContext c, int i) {
        float m = c.moisture[i];         // under 0.5 is desert, under 1 steppe
        if (m >= 1f) return 0;
        float t = c.tempEff[i], s = c.formSlope[i], v = c.variant[i];
        int z = depression(c, i);
        if (z != 0) return z;
        if (c.volcanic[i] > ASH_CORE && t > -0.1f && s < 15) return Zone.ASH_WASTE.id;
        if (lith(c, i, Lithology.RED_SANDSTONE) && m < 0.8f && s > 18 && v <= 0.45f) return Zone.HOODOO_BADLANDS.id;
        if (lith(c, i, Lithology.RED_SANDSTONE) && m < 0.8f && s >= 12) return Zone.SLICKROCK.id;
        if (lith(c, i, Lithology.KARST_LIMESTONE) && m < 0.7f && s > 20) return Zone.CHALK_BADLANDS.id;
        if (m < 0.5f && t > 0.2f && c.formTpi[i] < -3 && s >= 6 && s <= 18) return Zone.BAJADA.id;
        if (t > 0.4f && m < 0.2f && s < 22) return Zone.ERG.id;
        if (m < 0.35f && v > 0.55f) return Zone.REG.id;
        if (t > 0.4f && m >= 0.3f && m < 0.55f) return Zone.SAGUARO_SCRUB.id;
        if (t > 0.4f && m >= 0.5f) return Zone.DRY_SAVANNA.id;
        if (t > 0.35f && m >= 0.5f) return Zone.SAGEBRUSH_STEPPE.id;
        return 0;
    }
}
