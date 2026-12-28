package com.github.xandergos.terraindiffusionmc.biomev2;

/** Domain F: montane, sub-alpine and high-peak zones (10 zones). */
final class MontaneAlpineClassifier {
    private MontaneAlpineClassifier() {
    }

    /** Peaks, arêtes, glaciers and the frost-shattered ground just below them (h above ~0.42). */
    static int peaks(TerrainContext c, int i) {
        float h = c.h[i], s = c.slope[i], t = c.tempEff[i], tpi16 = c.tpi16[i], tpi64 = c.tpi64[i];
        if (t < -0.65f && h > 0.25f && tpi64 < -4) return Zone.GLACIAL_CIRQUE.id;
        if (h > 0.45f && tpi16 > 9 && s > 48) return Zone.RAZORBACK.id;
        if ((h > 0.65f && (t < ClimateFit.SNOW_LINE - 0.15f || c.formSlope[i] > 20f)) || (tpi64 > 16 && s > 42)) return Zone.JAGGED_SUMMIT.id;
        if (h > 0.25f && t < ClimateFit.SNOW_LINE && c.treeMargin[i] < 0f && c.formSlope[i] >= 12 && s <= 34) return Zone.BLOCKFIELD.id;
        if (t < ClimateFit.SNOW_LINE && c.treeMargin[i] < 0f && c.moisture[i] >= 1f && c.formSlope[i] < 26) return Zone.TUNDRA_FELLFIELD.id;
        return 0;
    }

    /**
     * Montane and sub-alpine band (h from 0.18). What grows follows the temperature, so going uphill the woods give
     * way to snowy conifers, then krummholz, then bare snow, in that order on every mountain.
     */
    static int montane(TerrainContext c, int i) {
        float s = c.formSlope[i], t = c.tempEff[i];
        int z = LowlandTropicalClassifier.cloudForest(c, i);
        if (z != 0) return z;
        float trees = c.treeMargin[i];
        if (trees >= 0f && t < ClimateFit.SNOW_LINE && c.moisture[i] >= 1f) {
            return trees < 1.2f ? Zone.KRUMMHOLZ.id : s < 10 ? Zone.BASE_SNOWY_TAIGA.id : Zone.MONTANE_CONIFER.id;
        }
        if (trees < 1f && t >= ClimateFit.SNOW_LINE && c.moisture[i] >= 0.9f) {
            // Above the trees and below the snow: meadows on gentle ground, moss and scree on the slopes.
            return s < 18 ? Zone.ALPINE_MEADOW.id : Zone.CUSHION_SCREE.id;
        }
        z = LowlandTropicalClassifier.larch(c, i);
        if (z != 0) return z;
        return cherry(c, i);
    }

    /** Sun-facing foothill shelves; reachable from the lowland band too (h from 0.15). */
    static int cherry(TerrainContext c, int i) {
        float h = c.h[i], t = c.tempEff[i];
        if (h >= 0.15f && h <= 0.32f && t >= 0.05f && t <= 0.35f && c.aspect[i] > 0.2f && c.variant[i] > 0.75f)
            return Zone.CHERRY_TERRACES.id;
        return 0;
    }
}
