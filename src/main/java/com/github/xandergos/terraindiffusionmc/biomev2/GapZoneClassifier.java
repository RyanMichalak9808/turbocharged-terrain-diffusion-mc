package com.github.xandergos.terraindiffusionmc.biomev2;

/**
 * Domain H: 18 gap-filling zones, evaluated after the 62 specialised rules and before the baseline layer, so they
 * only claim columns that would otherwise fall through to a generic baseline biome. No existing zone changes.
 */
final class GapZoneClassifier {
    private GapZoneClassifier() {
    }

    /** Underwater gaps; called only where {@code OceanCoastClassifier.ocean} found nothing. */
    static int ocean(TerrainContext c, int i) {
        float depth = c.depth[i], t = c.tempEff[i], s = c.slope[i];
        if (depth >= 1 && depth <= 12 && t >= -0.55f && t <= -0.10f) return Zone.SUBPOLAR_SHOAL.id;
        if (depth >= 28 && depth <= 45 && s >= 4f && s <= 22f) return Zone.TWILIGHT_SLOPE.id;
        return 0;
    }

    /** Land gaps; called right before the baseline layer. */
    static int land(TerrainContext c, int i) {
        float h = c.h[i], s = c.formSlope[i], t = c.tempEff[i], rain = c.rainEff[i];
        float cd = c.coastDist[i], tpi16 = c.tpi16[i], tpi64 = c.formTpi[i], asp = c.aspect[i], v = c.variant[i];
        boolean basalt = c.lith[i] == Lithology.VOLCANIC_BASALT.ordinal();
        if (h < 0.06f) {
            if (cd < 28f && s >= 4f && s <= 15f && t < 0.25f && tpi64 >= 0f) return Zone.SHINGLE_BEACH.id;
            if (cd < 36f && s < 6f && tpi16 >= -1f && tpi16 <= 1f && t >= 0.25f && !basalt) return Zone.COASTAL_STRAND.id;
            if (cd < 48f && tpi64 < -2f && rain >= 0.30f && rain <= 0.70f) return Zone.SHELTERED_COVE.id;
        }
        if (rain > 0.72f && h < 0.25f && t >= -0.2f && t <= 0.50f && tpi64 >= -4f && cd >= 96f) return Zone.TEMPERATE_RAINFOREST.id;
        if (h >= 0.15f && h <= 0.42f && s >= 8f && s <= 32f && t > -0.1f && t < 0.5f && asp < -0.15f) return Zone.SHADED_FOOTHILL_WOODS.id;
        if (h >= 0.15f && h <= 0.40f && s >= 8f && s <= 28f && t > -0.1f && t < 0.5f && asp >= -0.15f && rain >= 0.35f && c.moisture[i] < 1.7f) return Zone.SUNLIT_OAK_HILLS.id;
        if (h >= 0.12f && h <= 0.45f && s >= 10f && s <= 36f && t > 0.35f && c.moisture[i] >= 0.7f && c.moisture[i] <= 1.4f) return Zone.CHAPARRAL.id;
        if (h >= 0.22f && h <= 0.48f && s >= 12f && s <= 38f && t >= -0.35f && t <= 0f && rain >= 0.45f && rain <= 0.75f) return Zone.BRACKEN_UPLAND.id;
        if (h >= 0.12f && h <= 0.24f && s >= 4f && s <= 12f && tpi64 < -1.5f && t < 0.4f && rain >= 0.30f && c.moisture[i] < 1.7f) return Zone.PIEDMONT_BENCH.id;
        if (h < 0.45f && t < ClimateFit.SNOW_LINE && c.treeMargin[i] >= 0f && c.treeMargin[i] < 1.2f) return Zone.LICHEN_TAIGA_ECOTONE.id;
        if (h < 0.45f && t < ClimateFit.SNOW_LINE && c.moisture[i] < 1f) return Zone.CRYIC_STEPPE.id;
        if (h < 0.18f && t >= ClimateFit.SNOW_LINE && t <= -0.10f && rain > 0.65f && tpi64 < 0f) return Zone.BOREAL_CARR.id;
        if (h < 0.25f && t > 0.4f && c.moisture[i] >= 0.5f && c.moisture[i] < 1f && s < 10f) return Zone.THORNBUSH_FLATS.id;
        if (h >= 0.25f && h <= 0.48f && t > 0.4f && c.moisture[i] >= 0.8f && c.rainMm[i] < 1300f && s < 16f) return Zone.MONTANE_SAVANNA.id;
        if (h < 0.30f && t > 0.5f && c.rainMm[i] >= 1000f && c.rainMm[i] < 1500f) return Zone.MONSOON_DECIDUOUS.id;
        if (h < 0.22f && t > 0f && c.moisture[i] < 0.4f && s < 5f && v >= 0.35f && v <= 0.65f) return Zone.DESERT_PAVEMENT.id;
        return 0;
    }
}
