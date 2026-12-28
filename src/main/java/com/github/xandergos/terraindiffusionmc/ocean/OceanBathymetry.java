package com.github.xandergos.terraindiffusionmc.ocean;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.FastNoiseLite;
import com.github.xandergos.terraindiffusionmc.pipeline.WorldPipelineModelConfig;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;

/**
 * Ocean geography (3.12.0): reshapes the sea floor and the low coast of a terrain tile, after the
 * diffusion model and before the heights become blocks.
 *
 * <p>Every rule is a pure function of the block position, the model's own elevation and climate at
 * that column and the world seed, so a tile edge, a chunk edge, Distant Horizons, Voxy and a
 * {@code /locate} probe all see the same sea floor. It works in "surface Y" (the first non-solid
 * block of a column, sea level 63), converting with the same curve as
 * {@link com.github.xandergos.terraindiffusionmc.world.HeightConverter}: under the sea that curve
 * does not depend on the world scale, so ocean depths are the same at every scale.</p>
 *
 * <p>What it builds (each can be switched off, see {@code oceans.*}):</p>
 * <ul>
 *   <li>Continental shelves and drop-offs: water shallower than a wavy shelf break is flattened
 *   into a sunlit shelf (y 48-60); past the break the floor falls about 20 blocks within a few
 *   blocks of travel, so the seabed vanishes under a boat.</li>
 *   <li>Abyssal trenches and mid-ocean ridges along rare ridged-noise lines in deep basins
 *   (trenches to y -45, or less deep where the world floor is higher), and seamount chains that
 *   rise to 3-11 blocks under the surface without breaking it.</li>
 *   <li>Atolls in warm water: a coral rim at sea level round a shallow lagoon, with one channel.</li>
 *   <li>Sea stack archipelagos: clusters of narrow rock pillars out of shallow water.</li>
 *   <li>Barrier islands: long dunes along a depth contour on wide shelves, with tidal inlets,
 *   enclosing calm sounds.</li>
 *   <li>Salt marshes and mudflats on flat, wet, temperate coasts, cut by braided channels.</li>
 * </ul>
 *
 * <p>Each column also gets a tag ({@link OceanTags}) so the decoration pass knows what it is
 * standing on without recomputing anything.</p>
 */
public final class OceanBathymetry {
    private OceanBathymetry() {
    }

    static final float SEA = 63f;
    private static final float SQRT10 = (float) Math.sqrt(10.0);
    /** Shelf floor: the deepest a shelf gets (y 48). */
    static final float SHELF_DEPTH = 15f;

    // ---------------------------------------------------------------------------------------
    // Height curve (mirrors HeightConverter, continuous)
    // ---------------------------------------------------------------------------------------

    /** Continuous surface Y of a column from metres. */
    static float yOf(float m, float res) {
        if (m >= 0) return SEA + m / res;
        return SEA - 1f - ((float) Math.sqrt(-m + 10f) - SQRT10);
    }

    /** Metres for a continuous surface Y; aims at the middle of the block so rounding is stable. */
    static float mOf(float y, float res) {
        if (y >= SEA) return (float) (Math.floor(y) - SEA + 0.5f) * res;
        float d = (SEA - 1f - (float) Math.floor(y)) - 0.5f; // continuous depth inside that block
        float s = Math.max(0f, d) + SQRT10;
        return -(s * s - 10f);
    }

    // ---------------------------------------------------------------------------------------
    // Seeded noise (rebuilt when the seed changes)
    // ---------------------------------------------------------------------------------------

    private static volatile Noises noises;

    record Noises(long seed, FastNoiseLite shelf, FastNoiseLite trench, FastNoiseLite trenchMask,
                          FastNoiseLite ridge, FastNoiseLite ridgeMask, FastNoiseLite chain, FastNoiseLite warp,
                          FastNoiseLite barrier, FastNoiseLite inlet, FastNoiseLite braid, FastNoiseLite braid2,
                          FastNoiseLite marsh, FastNoiseLite gyre, FastNoiseLite volcanic, FastNoiseLite dune,
                          FastNoiseLite detail, FastNoiseLite fjordMask, FastNoiseLite fjordLine,
                          FastNoiseLite fjordWarp, FastNoiseLite fjordDepth) {
    }

    private static FastNoiseLite fnl(long seed, int salt, float freq, int octaves) {
        FastNoiseLite n = new FastNoiseLite((int) (seed ^ (seed >>> 32)) ^ salt);
        n.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2);
        n.SetFrequency(freq);
        if (octaves > 1) {
            n.SetFractalType(FastNoiseLite.FractalType.FBm);
            n.SetFractalOctaves(octaves);
            n.SetFractalGain(0.5f);
            n.SetFractalLacunarity(2f);
        }
        return n;
    }

    static Noises noises(long seed) {
        Noises n = noises;
        if (n != null && n.seed == seed) return n;
        n = new Noises(seed,
                fnl(seed, 0x0C5E1F, 1f / 700f, 3),
                fnl(seed, 0x7E3C41, 1f / 2200f, 2),
                fnl(seed, 0x7E3C42, 1f / 7000f, 1),
                fnl(seed, 0x41D6E5, 1f / 2600f, 2),
                fnl(seed, 0x41D6E6, 1f / 8000f, 1),
                fnl(seed, 0x5EA3A7, 1f / 3200f, 2),
                fnl(seed, 0x3A2B91, 1f / 900f, 2),
                fnl(seed, 0xBA2215, 1f / 2600f, 2),
                fnl(seed, 0x1A1E75, 1f / 260f, 2),
                fnl(seed, 0xB2A1D0, 1f / 90f, 2),
                fnl(seed, 0xB2A1D1, 1f / 55f, 1),
                fnl(seed, 0x3A25C4, 1f / 1800f, 2),
                fnl(seed, 0x6E2E5A, 1f / 2400f, 2),
                fnl(seed, 0x701CA0, 1f / 5000f, 2),
                fnl(seed, 0xD00E5E, 1f / 24f, 2),
                fnl(seed, 0xDE7A11, 1f / 11f, 1),
                fnl(seed, 0xF10D01, 1f / 5200f, 1),
                fnl(seed, 0xF10D02, 1f / 1500f, 1),
                fnl(seed, 0xF10D03, 1f / 600f, 2),
                fnl(seed, 0xF10D04, 1f / 350f, 2));
        noises = n;
        return n;
    }

    // ---------------------------------------------------------------------------------------
    // Hash helpers for cell features
    // ---------------------------------------------------------------------------------------

    static long hash(long seed, int cx, int cz, long salt) {
        long h = seed ^ salt * 0x9E3779B97F4A7C15L;
        h ^= (long) cx * 0xD6E8FEB86659FD93L;
        h = Long.rotateLeft(h, 29) ^ (long) cz * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 31)) * 0x94D049BB133111EBL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        return h ^ (h >>> 32);
    }

    static float u01(long h, int k) {
        long v = h * (0x9E3779B97F4A7C15L + 2L * k + 1) ;
        v ^= v >>> 33;
        v *= 0xFF51AFD7ED558CCDL;
        v ^= v >>> 33;
        return (v >>> 40) * 0x1.0p-24f;
    }

    static float smooth(float e0, float e1, float x) {
        float t = clamp01((x - e0) / (e1 - e0));
        return t * t * (3f - 2f * t);
    }

    static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    // ---------------------------------------------------------------------------------------
    // Feature parameters
    // ---------------------------------------------------------------------------------------

    /** Seamount cells (blocks). */
    static final int SEAMOUNT_CELL = 176;
    /** Atoll cells (blocks). */
    static final int ATOLL_CELL = 256;
    /** Sea stack archipelago cells (blocks) and stack cells inside a cluster. */
    static final int STACK_CLUSTER_CELL = 320;
    static final int STACK_CELL = 15;

    /** Whether the per-world ocean geography is on for the running world. */
    public static boolean active() {
        return OceanGeography.version() >= 1;
    }

    /**
     * Reshapes a tile in place.
     *
     * @param elev       metres, H*W, row = z (i), column = x (j); changed in place
     * @param model      the model's smoothed elevation in metres for the same pixels (rules key on it, so
     *                   the result does not depend on the detail noise), H*W
     * @param padded     smoothed metres with a one-pixel border, (H+2)*(W+2), for slopes; may be null
     * @param climate    4*H*W climate (temperature C first, precipitation mm third) or null
     * @param tags       out, H*W, may be null
     * @param worldScale vertical world scale; {@code horizontal} blocks per terrain pixel
     * @param fjords     which valleys the sea reaches here, or null for none
     */
    public static void apply(float[] elev, float[] model, float[] padded, float[] climate, byte[] tags,
                             int i1, int j1, int H, int W, long seed, int worldScale, int horizontal, FjordReach fjords) {
        if (!active()) return;
        final float res = WorldPipelineModelConfig.nativeResolution() / Math.max(1, worldScale);
        // Quick out: nothing at or below a low coast in this tile.
        float lowest = Float.MAX_VALUE;
        for (float v : model) lowest = Math.min(lowest, v);
        Flags f = Flags.current();
        final float reach = f.fjords ? FJORD_REACH : 6f;
        if (yOf(lowest, res) > SEA + reach) return;

        Noises nz = noises(seed);
        int trenchFloor = Math.max(-45, UnderlandsLayout.current().floorY() + 28);
        // Macro features follow the terrain (sampled at reference scale 2, like the biome noise).
        float macro = 2f / Math.max(1, horizontal);
        int plane = H * W;
        int pW = W + 2;
        boolean[] lagoon = new boolean[1];

        for (int r = 0; r < H; r++) {
            int z = i1 + r;
            for (int c = 0; c < W; c++) {
                int idx = r * W + c;
                int x = j1 + c;
                float y0 = yOf(model[idx], res);
                if (y0 > SEA + reach) continue; // well inland: untouched
                float yDetail = yOf(elev[idx], res);
                float temp = climate != null ? climate[idx] : 12f;
                float precip = climate != null ? climate[2 * plane + idx] : 600f;
                float mx = x * macro, mz = z * macro;

                // Slope of the model surface, in blocks of height per block, from the padded grid.
                float grad = 0f;
                if (padded != null) {
                    int pi = (r + 1) * pW + (c + 1);
                    float dx = yOf(padded[pi + 1], res) - yOf(padded[pi - 1], res);
                    float dz = yOf(padded[pi + pW], res) - yOf(padded[pi - pW], res);
                    grad = (float) Math.sqrt(dx * dx + dz * dz) * 0.5f / Math.max(1, horizontal);
                }

                int climateBits = 0;
                if (temp >= 22f) climateBits |= OceanTags.WARM;
                if (temp <= 0f) climateBits |= OceanTags.COLD;
                float volc = nz.volcanic.GetNoise(mx, mz);
                if (f.volcanic && volc > 0.42f) climateBits |= OceanTags.VOLCANIC;

                int feature = OceanTags.NONE;
                float y = yDetail;

                if (y0 >= SEA) {
                    if (f.fjords && y0 <= SEA + FJORD_REACH) {
                        float fy = fjord(nz, x, z, mx, mz, y0, temp, y, fjords);
                        if (fy < y) {
                            y = fy;
                            if (tags != null) tags[idx] = (byte) ((y < SEA ? OceanTags.FJORD : OceanTags.COAST) | climateBits);
                            elev[idx] = mOf(y, res);
                            continue;
                        }
                    }
                    if (y0 > SEA + 6f) continue;
                    // Low land: salt marshes and mudflats on flat, wet, temperate coasts.
                    if (f.marshes && y0 <= SEA + 3f && grad < 0.06f && temp > 4f && temp < 25f && precip > 650f
                            && nz.marsh.GetNoise(mx, mz) > 0.15f) {
                        float braid = Math.abs(nz.braid.GetNoise(x, z));
                        float braid2 = Math.abs(nz.braid2.GetNoise(x + 913f, z - 377f));
                        y = (braid < 0.07f || braid2 < 0.045f) ? SEA - 2f : SEA;
                        feature = OceanTags.MARSH;
                    } else if (y0 <= SEA + 4f) {
                        feature = OceanTags.COAST;
                    }
                    if (tags != null) tags[idx] = (byte) (feature | climateBits);
                    if (y != yDetail) elev[idx] = mOf(y, res);
                    continue;
                }

                float d0 = SEA - y0; // depth of the model's floor, >= 0

                // 1. Shelf and drop-off.
                float d = d0;
                if (f.shelves) {
                    float breakD = 21f + 7f * nz.shelf.GetNoise(mx, mz);
                    if (d0 <= breakD) {
                        float t = d0 / breakD;
                        d = SHELF_DEPTH * (1f - (float) Math.pow(1f - t, 1.6f));
                        feature = OceanTags.SHELF;
                    } else {
                        float extra = 14f * (1f - smooth(42f, 70f, d0));
                        float deep = d0 + extra;
                        float t = smooth(0f, 3f, d0 - breakD);
                        d = lerp(SHELF_DEPTH, deep, t);
                        feature = t < 0.98f ? OceanTags.DROPOFF : OceanTags.DEEP;
                    }
                } else {
                    feature = d0 < 18f ? OceanTags.SHELF : OceanTags.DEEP;
                }
                y = SEA - d;

                float deepW = smooth(28f, 44f, d0);

                // 2. Mid-ocean ridges (raise) and trenches (cut), deep basins only.
                if (f.ridges && deepW > 0f) {
                    float rm = smooth(0.4f, 0.65f, nz.ridgeMask.GetNoise(mx, mz));
                    if (rm > 0f) {
                        float rr = 1f - Math.abs(nz.ridge.GetNoise(mx + 5000f, mz));
                        float s = smooth(0.945f, 0.993f, rr) * rm * deepW;
                        if (s > 0f) {
                            float rift = smooth(0.994f, 0.999f, rr);
                            y += 22f * s - 8f * rift * rm * deepW;
                            if (s > 0.15f) feature = OceanTags.RIDGE;
                        }
                    }
                }
                if (f.trenches && deepW > 0f) {
                    float tm = smooth(0.25f, 0.5f, nz.trenchMask.GetNoise(mx, mz));
                    if (tm > 0f) {
                        float wx = mx + 180f * nz.warp.GetNoise(mx, mz), wz = mz + 180f * nz.warp.GetNoise(mz + 777f, mx);
                        float tr = 1f - Math.abs(nz.trench.GetNoise(wx, wz));
                        float s = smooth(0.92f, 0.99f, tr) * tm * deepW;
                        if (s > 0f) {
                            float target = trenchFloor + 6f * nz.detail.GetNoise(x * 0.3f, z * 0.3f);
                            if (target < y) {
                                y = lerp(y, target, (float) Math.pow(s, 0.55f));
                                if (s > 0.08f) feature = OceanTags.TRENCH;
                            }
                        }
                    }
                }

                // 3. Seamount chains (never break the surface).
                if (f.seamounts && deepW > 0f) {
                    float best = seamount(seed, x, z, y, nz, macro);
                    if (best > y + 0.5f) {
                        y = lerp(y, best, smooth(0f, 0.5f, deepW));
                        if (best > y - 1f && deepW > 0.3f) feature = OceanTags.SEAMOUNT;
                    }
                }

                // 4. Atolls in warm water.
                if (f.atolls && temp >= 21f && d0 >= 6f && d0 <= 48f) {
                    float a = atoll(seed, x, z, y, nz, lagoon);
                    if (!Float.isNaN(a)) {
                        y = a;
                        if (a >= SEA - 1f) feature = OceanTags.ATOLL_RIM;
                        else if (lagoon[0]) feature = OceanTags.ATOLL_LAGOON;
                    }
                }

                // 5. Sea stack archipelagos.
                if (f.seaStacks && d0 >= 2f && d0 <= 30f && temp > -4f) {
                    float s = stack(seed, x, z, y, worldScale, nz);
                    if (s > y) {
                        y = s;
                        feature = OceanTags.STACK;
                    }
                }

                // 6. Barrier islands on wide, gentle shelves.
                if (f.barrierIslands && temp >= 6f && d0 >= 4f && d0 <= 12f && grad < 0.09f) {
                    float bm = nz.barrier.GetNoise(mx, mz);
                    if (bm > 0.2f) {
                        float band = 7.5f + 2.5f * nz.shelf.GetNoise(mx + 900f, mz - 900f);
                        float half = 0.75f + 0.5f * smooth(0.2f, 0.5f, bm);
                        float k = 1f - Math.abs(d0 - band) / half;
                        boolean inlet = nz.inlet.GetNoise(mx, mz) > 0.62f;
                        if (k > 0f && !inlet) {
                            float dune = 1.2f + 2.3f * (0.5f + 0.5f * nz.dune.GetNoise(x, z));
                            float top = SEA + dune * smooth(0f, 0.6f, k) - 1.5f * (1f - smooth(0f, 0.35f, k));
                            if (top > y) {
                                y = top;
                                feature = OceanTags.BARRIER;
                            }
                        }
                    }
                }

                // 6b. Drowned glacial valleys continue across the shelf.
                if (f.fjords && d0 <= 24f) {
                    float fy = fjord(nz, x, z, mx, mz, y0, temp, y, fjords);
                    if (fy < y - 0.75f) {
                        y = fy;
                        feature = OceanTags.FJORD;
                    }
                }

                // 7. Kelp gyres: the floor is untouched, the decoration pass plants the forest.
                if (f.kelpGyres && feature == OceanTags.SHELF && temp > 6f && temp < 23f && d >= 6f
                        && nz.gyre.GetNoise(mx, mz) > 0.38f) {
                    feature = OceanTags.GYRE;
                }

                // Abyssal plains: deep, flat floor.
                if ((feature == OceanTags.DEEP) && y < 20f && grad < 0.25f) feature = OceanTags.ABYSS;

                if (tags != null) tags[idx] = (byte) (feature | climateBits);
                if (y != yDetail) elev[idx] = mOf(y, res);
            }
        }
    }

    /**
     * Reshapes a tile's smooth field in place (with tags) and returns its padded copy reshaped the
     * same way (one-pixel border). Both the classifier and the detail noise then read the new sea
     * floor. Returns {@code padded} unchanged when ocean geography is off.
     */
    public static float[] reshape(float[] smooth, float[] padded, float[] climate, byte[] tags,
                                  int i1, int j1, int H, int W, long seed, int worldScale, int horizontal, FjordReach fjords) {
        if (!active()) return padded;
        float[] model = smooth.clone();
        apply(smooth, model, padded, climate, tags, i1, j1, H, W, seed, worldScale, horizontal, fjords);
        if (padded == null) return null;
        float[] out = padded.clone();
        // The border has no climate of its own here: borrow the nearest interior column's.
        float[] padClimate = null;
        if (climate != null) {
            int pH = H + 2, pW = W + 2, plane = H * W, pplane = pH * pW;
            padClimate = new float[4 * pplane];
            for (int ch = 0; ch < 4; ch++)
                for (int r = 0; r < pH; r++)
                    for (int c = 0; c < pW; c++) {
                        int rr = Math.max(0, Math.min(H - 1, r - 1)), cc = Math.max(0, Math.min(W - 1, c - 1));
                        padClimate[ch * pplane + r * pW + c] = climate[ch * plane + rr * W + cc];
                    }
        }
        apply(out, padded, null, padClimate, null, i1 - 1, j1 - 1, H + 2, W + 2, seed, worldScale, horizontal, fjords);
        return out;
    }

    /**
     * Reshapes a halo (the tile plus {@code P} columns on every side, as Biome Classifier V2 reads
     * it) the same way, so V2's depth, slope and topographic position see the new sea floor. The
     * halo has no climate of its own: each column borrows the nearest interior column's.
     */
    public static float[] reshapeHalo(float[] halo, int P, float[] climate, int i1, int j1, int H, int W,
                                      long seed, int worldScale, int horizontal, FjordReach fjords) {
        if (!active() || halo == null) return halo;
        int hH = H + 2 * P, hW = W + 2 * P, plane = H * W, hplane = hH * hW;
        float[] hc = null;
        if (climate != null) {
            hc = new float[4 * hplane];
            for (int ch = 0; ch < 4; ch++)
                for (int r = 0; r < hH; r++)
                    for (int c = 0; c < hW; c++) {
                        int rr = Math.max(0, Math.min(H - 1, r - P)), cc = Math.max(0, Math.min(W - 1, c - P));
                        hc[ch * hplane + r * hW + c] = climate[ch * plane + rr * W + cc];
                    }
        }
        float[] out = halo.clone();
        apply(out, halo, null, hc, null, i1 - P, j1 - P, hH, hW, seed, worldScale, horizontal, fjords);
        return out;
    }

    // ---------------------------------------------------------------------------------------
    // Cell features
    // ---------------------------------------------------------------------------------------

    /** Highest seamount surface over (x, z), or {@code y} when none is near. */
    static float seamount(long seed, int x, int z, float y, Noises nz, float macro) {
        int gx = Math.floorDiv(x, SEAMOUNT_CELL), gz = Math.floorDiv(z, SEAMOUNT_CELL);
        float best = y;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                int cx = gx + a, cz = gz + b;
                long h = hash(seed, cx, cz, 0x5EA3L);
                if (u01(h, 0) > 0.5f) continue;
                float px = (cx + 0.2f + 0.6f * u01(h, 1)) * SEAMOUNT_CELL;
                float pz = (cz + 0.2f + 0.6f * u01(h, 2)) * SEAMOUNT_CELL;
                // Chains: only cells whose centre sits on a ridged-noise line keep their seamount.
                float chain = 1f - Math.abs(nz.chain.GetNoise(px * macro - 3100f, pz * macro + 1700f));
                if (u01(h, 0) > 0.5f * smooth(0.86f, 0.95f, chain)) continue;
                float radius = 26f + 26f * u01(h, 3);
                float dx = x - px, dz = z - pz;
                float q = (float) Math.sqrt(dx * dx + dz * dz) / radius;
                if (q > 2.2f) continue;
                float peak = SEA - 3f - 8f * u01(h, 4);
                float bump = (float) Math.exp(-q * q * 1.6f);
                if (q < 0.22f) bump = Math.min(bump, 0.93f); // a small caldera on top
                float s = y + (peak - y) * bump;
                best = Math.max(best, Math.min(s, SEA - 3f));
            }
        }
        return best;
    }

    /** Atoll surface at (x, z), or NaN when no atoll is here; {@code lagoon[0]} says whether it is inside the ring. */
    static float atoll(long seed, int x, int z, float y, Noises nz, boolean[] lagoon) {
        lagoon[0] = false;
        int gx = Math.floorDiv(x, ATOLL_CELL), gz = Math.floorDiv(z, ATOLL_CELL);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                int cx = gx + a, cz = gz + b;
                long h = hash(seed, cx, cz, 0xA7011L);
                if (u01(h, 0) > 0.20f) continue;
                float R = 36f + 34f * u01(h, 3);
                float px = (cx + 0.5f) * ATOLL_CELL + (u01(h, 1) - 0.5f) * (ATOLL_CELL - 2.4f * R);
                float pz = (cz + 0.5f) * ATOLL_CELL + (u01(h, 2) - 0.5f) * (ATOLL_CELL - 2.4f * R);
                float dx = x - px, dz = z - pz;
                float dist = (float) Math.sqrt(dx * dx + dz * dz);
                float ang = (float) Math.atan2(dz, dx);
                // A lumpy, not perfectly round ring.
                float wob = 1f + 0.12f * (float) Math.sin(3 * ang + 6.28f * u01(h, 5)) + 0.06f * (float) Math.sin(5 * ang + 6.28f * u01(h, 6));
                float rr = R * wob;
                float rim = 4.5f + 3f * u01(h, 4);
                float outer = rr + rim * 0.5f;
                if (dist > outer + 22f) continue;
                float chAng = 6.2832f * u01(h, 7) - 3.1416f;
                float dAng = Math.abs((float) Math.IEEEremainder(ang - chAng, 6.2832));
                boolean channel = dAng * rr < 3.5f;
                float lagoonY = SEA - 4f - 3f * u01(h, 8);
                if (dist < rr - rim * 0.5f) {
                    lagoon[0] = true;
                    float t = smooth(rr - rim * 0.5f, rr - rim * 0.5f - 6f, dist);
                    return lerp(SEA - 2f, lagoonY, t);
                }
                if (dist <= outer) {
                    if (channel) return lagoonY - 1f;
                    float islet = 0.5f + 0.5f * nz.dune.GetNoise(x * 0.7f, z * 0.7f);
                    return islet > 0.45f ? SEA + (islet > 0.75f ? 1f : 0f) : SEA - 1f;
                }
                // Outer reef slope: falls fast into the surrounding water.
                float t = smooth(outer, outer + 22f, dist);
                float s = lerp(SEA - 2f, y, t);
                return Math.max(s, y);
            }
        }
        return Float.NaN;
    }

    /** One sea stack: centre, radius, top surface Y and its hash (for arches). */
    public record Pillar(float x, float z, float r, float top, long hash) {
    }

    /** The archipelago cluster around (x, z): {cx, cz, radius}, or null when none is near. */
    static float[] cluster(long seed, int x, int z) {
        int gx = Math.floorDiv(x, STACK_CLUSTER_CELL), gz = Math.floorDiv(z, STACK_CLUSTER_CELL);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                int cx = gx + a, cz = gz + b;
                long h = hash(seed, cx, cz, 0x57AC5L);
                if (u01(h, 0) > 0.16f) continue;
                float px = (cx + 0.3f + 0.4f * u01(h, 1)) * STACK_CLUSTER_CELL;
                float pz = (cz + 0.3f + 0.4f * u01(h, 2)) * STACK_CLUSTER_CELL;
                float r = 60f + 50f * u01(h, 3);
                float dx = x - px, dz = z - pz;
                if (dx * dx + dz * dz < (r + 12f) * (r + 12f)) return new float[]{px, pz, r};
            }
        }
        return null;
    }

    /** The pillar of stack cell (sx, sz) in a cluster, or null when that cell has none. */
    static Pillar pillar(long seed, int sx, int sz, float[] cl, int worldScale) {
        long h = hash(seed, sx, sz, 0x57ACCL);
        float px = (sx + 0.25f + 0.5f * u01(h, 1)) * STACK_CELL;
        float pz = (sz + 0.25f + 0.5f * u01(h, 2)) * STACK_CELL;
        float cdx = px - cl[0], cdz = pz - cl[1];
        float edge = (float) Math.sqrt(cdx * cdx + cdz * cdz) / cl[2];
        if (edge > 1f || u01(h, 0) > 0.55f * (1f - edge * edge)) return null;
        float heightScale = (float) Math.sqrt(Math.max(1, worldScale) / 2.0);
        float r = 2.5f + 3f * u01(h, 3);
        float top = SEA + (7f + 17f * u01(h, 4) * (1f - 0.5f * edge)) * heightScale;
        return new Pillar(px, pz, r, top, h);
    }

    /** Pillars whose centre lies in the box (blocks, inclusive), for the decoration pass. */
    public static java.util.List<Pillar> pillars(long seed, int minX, int minZ, int maxX, int maxZ, int worldScale) {
        java.util.List<Pillar> out = new java.util.ArrayList<>();
        float[] cl = cluster(seed, (minX + maxX) / 2, (minZ + maxZ) / 2);
        if (cl == null) return out;
        for (int sx = Math.floorDiv(minX, STACK_CELL); sx <= Math.floorDiv(maxX, STACK_CELL); sx++) {
            for (int sz = Math.floorDiv(minZ, STACK_CELL); sz <= Math.floorDiv(maxZ, STACK_CELL); sz++) {
                Pillar p = pillar(seed, sx, sz, cl, worldScale);
                if (p != null && p.x >= minX && p.x <= maxX + 1 && p.z >= minZ && p.z <= maxZ + 1) out.add(p);
            }
        }
        return out;
    }

    /** Sea stack surface at (x, z) ({@code y} when none). */
    static float stack(long seed, int x, int z, float y, int worldScale, Noises nz) {
        float[] cl = cluster(seed, x, z);
        if (cl == null) return y;
        int sx = Math.floorDiv(x, STACK_CELL), sz = Math.floorDiv(z, STACK_CELL);
        float best = y;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                Pillar p = pillar(seed, sx + a, sz + b, cl, worldScale);
                if (p == null) continue;
                float dx = x - p.x, dz = z - p.z;
                float dist = (float) Math.sqrt(dx * dx + dz * dz);
                float rr = p.r * (1f + 0.25f * nz.detail.GetNoise(x, z));
                float s;
                if (dist <= rr) {
                    s = p.top - 2f * (dist / rr) * (dist / rr);
                } else if (dist <= rr + 3f) {
                    s = lerp(SEA - 1f, SEA - 4f, (dist - rr) / 3f); // wave-cut skirt
                } else {
                    continue;
                }
                best = Math.max(best, s);
            }
        }
        return best;
    }

    /** Land this far above sea level (blocks) is never carved by a fjord: they are cut only through the coastal band. */
    static final float FJORD_REACH = 120f;

    /** The centre line of the valley network: 0 on the line, growing to either side. {@code mx, mz} in reference blocks. */
    static float fjordLine(Noises nz, float mx, float mz) {
        float wx = mx + 260f * nz.fjordWarp.GetNoise(mx, mz);
        float wz = mz + 260f * nz.fjordWarp.GetNoise(mz + 311f, mx - 97f);
        return Math.abs(nz.fjordLine.GetNoise(wx, wz));
    }

    /**
     * Drowned glacial valley (fjord). Cold coasts only, inside rare regions. A fjord is a warped ridged-noise line
     * carved to a U-section, and only the part of a line that the sea can reach along the line itself counts
     * ({@link FjordReach}): it is deepest at the mouth, gets shallower inland and ends in a dry valley head. A line
     * that never meets the sea carves nothing.
     *
     * @param reach distance from the sea along the valley, 0 at the coast to 1 at the head; null means no fjords
     * @return the carved surface Y, or {@code y} when the column is not in a fjord
     */
    static float fjord(Noises nz, int x, int z, float mx, float mz, float y0, float temp, float y, FjordReach reach) {
        if (reach == null || temp > 13f) return y;
        float along = reach.at(x, z);
        if (along >= 1f) return y;
        float mask = nz.fjordMask.GetNoise(mx, mz);
        if (mask < 0.12f) return y;
        float region = smooth(0.12f, 0.3f, mask);
        float n = fjordLine(nz, mx, mz);
        if (n > 0.12f) return y;
        float depth = 34f + 16f * (0.5f + 0.5f * nz.fjordDepth.GetNoise(mx, mz)) * region;
        // The floor climbs from the mouth to sea level at two thirds of the way, and on to meet the land at the head.
        float floor = SEA - depth * (1f - along * 1.5f);
        float wall = floor + 220f * smooth(0.035f, 0.1f, n);
        float k = (1f - smooth(80f, FJORD_REACH, y0 - SEA)) * (region > 0.5f ? 1f : region * 2f)
                * (1f - smooth(0.6f, 1f, along)) * (1f - smooth(10f, 13f, temp));
        return lerp(y, Math.min(y, wall), k);
    }

    /** Feature switches, read once per tile. */
    record Flags(boolean shelves, boolean trenches, boolean ridges, boolean seamounts, boolean atolls,
                 boolean seaStacks, boolean barrierIslands, boolean marshes, boolean kelpGyres, boolean volcanic, boolean fjords) {
        static Flags current() {
            return new Flags(TerrainDiffusionConfig.oceanShelves(), TerrainDiffusionConfig.oceanTrenches(),
                    TerrainDiffusionConfig.oceanRidges(), TerrainDiffusionConfig.oceanSeamounts(),
                    TerrainDiffusionConfig.oceanAtolls(), TerrainDiffusionConfig.oceanSeaStacks(),
                    TerrainDiffusionConfig.oceanBarrierIslands(), TerrainDiffusionConfig.oceanMarshes(),
                    TerrainDiffusionConfig.oceanKelpGyres(), TerrainDiffusionConfig.oceanVolcanicCoasts(),
                    TerrainDiffusionConfig.oceanFjords());
        }
    }
}
