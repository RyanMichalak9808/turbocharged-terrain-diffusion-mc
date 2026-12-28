package com.github.xandergos.terraindiffusionmc.biomev2;

/** Domains A (oceans and bathymetry, 11 zones) and B (coastlines, 8 zones). Rules in spec order, first match wins. */
final class OceanCoastClassifier {
    private OceanCoastClassifier() {
    }

    /** Domain A: the column is underwater (depth &gt; 0). Returns 0 when no zone applies (vanilla ocean stays). */
    static int ocean(TerrainContext c, int i) {
        float depth = c.depth[i], tpi64 = c.tpi64[i], tpi16 = c.tpi16[i], slope = c.slope[i];
        float t = c.tempEff[i], variant = c.variant[i];
        boolean karst = c.lith[i] == Lithology.KARST_LIMESTONE.ordinal();
        if (depth > 55 && tpi64 < -12) return Zone.ABYSSAL_TRENCH.id;
        if (karst && depth >= 2 && depth <= 15 && tpi16 < -10) return Zone.BLUE_HOLE.id;
        if (depth > 50 && tpi16 < -5) return Zone.BRINE_POOL.id;
        if (depth >= 8 && depth <= 40 && tpi64 > 14) return Zone.SEAMOUNT.id;
        if (depth >= 18 && depth <= 55 && slope > 32) return Zone.DROP_OFF.id;
        if (t < -0.45f) return Zone.POLAR_PACK_ICE.id;
        if (depth >= 22 && depth <= 42 && t >= -0.1f && t <= 0.35f && variant > 0.78f) return Zone.KELP_CATHEDRAL.id;
        if (depth >= 1 && depth <= 14 && t > 0.45f && tpi16 > 2) return Zone.BARRIER_REEF.id;
        if (depth >= 4 && depth <= 28 && t >= -0.45f && t <= 0.1f) return Zone.KELP_FOREST.id;
        if (depth >= 1 && depth <= 18 && t > 0.1f) return Zone.SUNLIT_SHELF.id;
        if (depth > 45 && slope < 12) return Zone.ABYSSAL_PLAIN.id;
        return 0;
    }

    /** Domain B: land within 48 blocks of the shore and below h = 0.06. */
    static int coast(TerrainContext c, int i) {
        float cd = c.coastDist[i], slope = c.slope[i], h = c.h[i];
        if (cd >= 48f || h >= 0.06f) return 0;
        float t = c.tempEff[i];
        boolean basalt = c.lith[i] == Lithology.VOLCANIC_BASALT.ordinal();
        if (basalt && cd < 40 && slope > 30) return Zone.BASALT_COAST.id;
        if (slope > 35 && t < ClimateFit.SNOW_LINE) return Zone.FJORD_WALLS.id;
        if (cd < 32 && slope > 38) return Zone.SEA_CLIFFS.id;
        if (h < 0.02f && t > 0.5f && c.rainEff[i] > 0.55f) return Zone.MANGROVE_COAST.id;
        if (t > -0.1f && h < 0.015f && slope < 5 && c.tpi64[i] < 0) return Zone.TIDAL_MUDFLATS.id;
        if (cd < 24 && slope < 15 && basalt) return Zone.BLACK_SAND_BEACH.id;
        if (cd < 24 && slope < 12 && c.tpi16[i] > 1) return Zone.DUNE_SPIT.id;
        if (cd < 24 && slope >= 15 && slope <= 38) return Zone.TIDEPOOL_HEADLAND.id;
        return 0;
    }
}
