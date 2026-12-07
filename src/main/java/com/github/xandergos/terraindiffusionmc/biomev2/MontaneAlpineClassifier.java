package com.github.xandergos.terraindiffusionmc.biomev2;

/** Domain F: montane, sub-alpine and high-peak zones (10 zones). */
final class MontaneAlpineClassifier {
    private MontaneAlpineClassifier() {
    }

    /** Peaks, arêtes, glaciers and the frost-shattered ground just below them (h above ~0.42). */
    static int peaks(TerrainContext c, int i) {
        float h = c.h[i], s = c.slope[i], t = c.tempEff[i], tpi16 = c.tpi16[i], tpi64 = c.tpi64[i], rain = c.rainEff[i];
        if (h > 0.58f && tpi64 < -4 && t < -0.35f) return Zone.GLACIAL_CIRQUE.id;
        if (h > 0.45f && tpi16 > 9 && s > 48) return Zone.RAZORBACK.id;
        if (h > 0.65f || (tpi64 > 16 && s > 42)) return Zone.JAGGED_SUMMIT.id;
        if (h > 0.48f && s >= 12 && s <= 28 && t < -0.25f) return Zone.BLOCKFIELD.id;
        if (((h >= 0.50f && h <= 0.68f) || (t < -0.55f && h >= 0.15f)) && s < 26) return Zone.TUNDRA_FELLFIELD.id;
        if (h >= 0.45f && h <= 0.60f && c.aspect[i] > 0.25f && rain > 0.40f) return Zone.CUSHION_SCREE.id;
        return 0;
    }

    /** Montane and sub-alpine band (h 0.22 to 0.55), in the spec's order. */
    static int montane(TerrainContext c, int i) {
        float h = c.h[i], s = c.slope[i], t = c.tempEff[i];
        int z = LowlandTropicalClassifier.cloudForest(c, i);
        if (z != 0) return z;
        if (h >= 0.30f && h <= 0.52f && s < 16 && c.aspect[i] > 0f && c.rainEff[i] > 0.35f) return Zone.ALPINE_MEADOW.id;
        if (h >= 0.42f && h <= 0.58f && t >= -0.45f && t <= -0.15f && s < 32) return Zone.KRUMMHOLZ.id;
        if (h >= 0.25f && h <= 0.48f && t >= -0.25f && t <= 0.10f && s < 36) return Zone.MONTANE_CONIFER.id;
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
