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
        if (h >= 0.28f) {
            if (s > 38f || h > 0.5f) return t < -0.2f ? Zone.BASE_SNOWY_SLOPES.id : Zone.BASE_STONY_PEAKS.id;
            return t < -0.3f ? Zone.BASE_SNOWY_SLOPES.id : Zone.BASE_WINDSWEPT.id;
        }
        // Rare flat patches (variant is a uniform 0..1 field with ~450 block features).
        if (t < -0.5f && s < 6f && h < 0.2f && v > 0.955f) return Zone.ICE_SPIKE_FLATS.id;
        if (t > 0.2f && t < 0.6f && rain > 0.7f && h < 0.1f && s < 8f && v > 0.975f) return Zone.MUSHROOM_ISLE.id;
        if (t < -0.45f) return rain > 0.3f ? Zone.BASE_SNOWY_TAIGA.id : Zone.BASE_SNOWY_PLAINS.id;
        if (t < 0.05f) {
            if (rain > 0.25f) return Zone.BASE_TAIGA.id;
            return t < -0.25f ? Zone.BASE_SNOWY_PLAINS.id : Zone.BASE_PLAINS.id;
        }
        if (t < 0.5f) {
            if (rain > 0.8f && c.tpi64[i] < 0f && s < 8f) return Zone.BASE_SWAMP.id;
            if (rain > 0.55f) return v > 0.8f ? Zone.BASE_FLOWER_FOREST.id : v < 0.3f ? Zone.BASE_BIRCH.id : Zone.BASE_FOREST.id;
            if (rain > 0.28f) return Zone.BASE_PLAINS.id;
            return t > 0.35f ? Zone.BASE_SAVANNA.id : Zone.BASE_PLAINS.id;
        }
        if (rain < 0.15f) return Zone.BASE_DESERT.id;
        if (rain < 0.2f && v > 0.7f) return Zone.BASE_BADLANDS.id;
        if (rain < 0.4f) return Zone.BASE_SAVANNA.id;
        if (rain > 0.8f && c.tpi64[i] < 0f && s < 8f) return Zone.BASE_SWAMP.id;
        return Zone.BASE_JUNGLE.id;
    }
}
