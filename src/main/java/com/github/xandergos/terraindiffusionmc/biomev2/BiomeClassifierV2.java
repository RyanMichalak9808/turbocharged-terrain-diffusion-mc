package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.biome.TerrainBiomeCatalog;
import com.github.xandergos.terraindiffusionmc.biome.TerrainBiomeRegistry;

/**
 * Biome Classifier V2: the priority router over the 62 zones.
 *
 * <p>Runs after the data-driven V1 rules and their smoothing. V1 stays the fallback wherever no zone
 * matches, and keeps rivers, mushroom islands and ice spikes. Strict short-circuit order:
 * underwater, coast, closed depressions, high peaks, montane band, then the climate / rain-shadow /
 * lithology matrix (arid, tropical, temperate). The post-pass (strata, talus, snowline, scatter) is
 * {@link LithologySurfacePass}; tags are produced here for it.</p>
 */
public final class BiomeClassifierV2 {
    private BiomeClassifierV2() {
    }

    /** Halo of block-resolution elevation (metres) the in-game tile builders pass so TPI and shore distance match across tile seams. */
    public static final int HALO = TerrainContext.COAST_CAP + 2;

    private static volatile boolean worldEnabled = true;

    /** Per world: new worlds on, worlds created before 3.11.0 off so their unexplored land does not seam. */
    public static boolean enabled() {
        return worldEnabled;
    }

    public static void setEnabled(boolean on) {
        worldEnabled = on;
    }

    /** The zone of one column, 0 when none applies. */
    public static int zoneOf(TerrainContext c, int i) {
        if (c.depth[i] > 0f) {
            int o = OceanCoastClassifier.ocean(c, i);
            if (o != 0) return o;
            o = GapZoneClassifier.ocean(c, i);
            return o != 0 ? o : Zone.BASE_OCEAN.id;
        }
        int z = OceanCoastClassifier.coast(c, i);
        if (z != 0) return z;
        float h = c.h[i], s = c.slope[i];
        if (c.tpi64[i] < -6 && s < 5) {
            z = AridVolcanicClassifier.depression(c, i);
            if (z != 0) return z;
            z = LowlandTropicalClassifier.bog(c, i);
            if (z != 0) return z;
        }
        if (h > 0.42f || (c.tpi64[i] > 16 && s > 42)) {
            z = MontaneAlpineClassifier.peaks(c, i);
            if (z != 0) return z;
        }
        if (h >= 0.22f) {
            z = AridVolcanicClassifier.volcanicFlank(c, i);
            if (z != 0) return z;
            z = MontaneAlpineClassifier.montane(c, i);
            if (z != 0) return z;
        }
        if (h < 0.28f) {
            if (h >= 0.15f) {
                z = MontaneAlpineClassifier.cherry(c, i);
                if (z != 0) return z;
            }
            z = AridVolcanicClassifier.arid(c, i);
            if (z != 0) return z;
            if (c.tempEff[i] > 0.5f && c.rainEff[i] > 0.32f) {
                z = LowlandTropicalClassifier.tropical(c, i);
                if (z != 0) return z;
            }
            z = LowlandTropicalClassifier.temperate(c, i);
            if (z != 0) return z;
        }
        z = GapZoneClassifier.land(c, i);
        if (z != 0) return z;
        return BaselineClassifier.land(c, i);
    }

    /** V1 results V2 never overrides. */
    private static boolean protectedBiome(short biome) {
        TerrainBiomeRegistry reg = TerrainBiomeRegistry.instance();
        return reg.isRiver(biome) || reg.isFrozenRiver(biome)
                || biome == TerrainBiomeCatalog.MUSHROOM_FIELDS || biome == TerrainBiomeCatalog.ICE_SPIKES;
    }

    /**
     * Classifies the tile and overwrites {@code biomes} (V1's result) where a zone applies.
     *
     * @return the per-column tags, or null when the tile has no zones worth keeping
     */
    public static TerrainTags apply(TerrainContext c, short[] biomes) {
        final int H = c.H, W = c.W, n = H * W;
        byte[] zones = c.zonePlane;
        for (int i = 0; i < n; i++) {
            zones[i] = protectedBiome(biomes[i]) ? 0 : (byte) zoneOf(c, i);
        }
        smooth(c, zones);
        TerrainTags tags = new TerrainTags(W, H);
        final boolean modded = ModdedBiomes.active();
        System.arraycopy(zones, 0, tags.zone, 0, n);
        for (int i = 0; i < n; i++) {
            int z = zones[i];
            if (z != 0) {
                short base = Zone.byId(z).biome(c, i);
                biomes[i] = modded ? ModdedBiomes.pick(z, base, c.j0 + (i % W) * c.stride, c.i0 + (i / W) * c.stride) : base;
            }
            tags.slope[i] = (byte) Math.min(90, Math.round(c.slope[i]));
            tags.tpi16[i] = (byte) Math.max(-127, Math.min(127, Math.round(c.tpi16[i])));
            tags.lithFlags[i] = c.lith[i];
            tags.temp[i] = (byte) Math.round(c.tempEff[i] * 100f);
            tags.coast[i] = (byte) Math.min(255, Math.round(c.coastDist[i]));
            tags.h255[i] = (byte) Math.round(c.h[i] * 255f);
        }
        markTalus(c, tags);
        return tags;
    }

    /** Removes single-column speckle: a column outvoted 5+ to 2 by one other zone on the same side of the shore joins it. */
    private static void smooth(TerrainContext c, byte[] zones) {
        final int H = c.H, W = c.W;
        if (H < 3 || W < 3) return;
        byte[] src = c.zoneCopy;
        System.arraycopy(zones, 0, src, 0, zones.length);
        int[] count = new int[128];
        byte[] touched = new byte[9];
        for (int r = 1; r < H - 1; r++) {
            for (int col = 1; col < W - 1; col++) {
                int i = r * W + col;
                byte cur = src[i];
                int nt = 0, same = 0;
                boolean water = c.depth[i] > 0f;
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        int j = i + dr * W + dc;
                        if ((c.depth[j] > 0f) != water) continue;
                        byte z = src[j];
                        if (z == cur) same++;
                        if (count[z]++ == 0) touched[nt++] = z;
                    }
                }
                byte best = cur;
                int bestCount = 0;
                for (int t = 0; t < nt; t++) {
                    if (count[touched[t]] > bestCount) {
                        bestCount = count[touched[t]];
                        best = touched[t];
                    }
                }
                for (int t = 0; t < nt; t++) count[touched[t]] = 0;
                if (best != cur && same <= 2 && bestCount >= 5) zones[i] = best;
            }
        }
    }

    /** Talus aprons: slope 18-38 degrees within 8 blocks below a cliff (slope over 42 degrees) that stands 4+ blocks higher. */
    private static void markTalus(TerrainContext c, TerrainTags tags) {
        final int H = c.H, W = c.W;
        final int rad = Math.max(1, Math.round(8f / c.stride));
        float[] cliff = c.spareA;
        float[] tmp = c.spareB;
        for (int i = 0; i < H * W; i++) cliff[i] = c.slope[i] > 42f ? c.h[i] : -1f;
        for (int r = 0; r < H; r++) {
            for (int col = 0; col < W; col++) {
                float m = -1f;
                for (int d = -rad; d <= rad; d++) {
                    int cc = col + d;
                    if (cc >= 0 && cc < W) m = Math.max(m, cliff[r * W + cc]);
                }
                tmp[r * W + col] = m;
            }
        }
        float need = 4f * c.pixelSizeM / TerrainContext.H_MAX_M;
        for (int r = 0; r < H; r++) {
            for (int col = 0; col < W; col++) {
                int i = r * W + col;
                if (c.slope[i] < 18f || c.slope[i] > 38f) continue;
                float m = -1f;
                for (int d = -rad; d <= rad; d++) {
                    int rr = r + d;
                    if (rr >= 0 && rr < H) m = Math.max(m, tmp[rr * W + col]);
                }
                if (m - c.h[i] >= need) tags.lithFlags[i] |= TerrainTags.FLAG_TALUS;
            }
        }
    }
}
