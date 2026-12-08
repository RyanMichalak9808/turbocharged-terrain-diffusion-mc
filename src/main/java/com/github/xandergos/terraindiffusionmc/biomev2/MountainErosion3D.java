package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.FastNoiseLite;
import com.github.xandergos.terraindiffusionmc.underlands.TurbineV3Kernel;
import com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout;

/**
 * Integrated 3D mountain erosion: breaks the 2.5D heightmap on steep ground. Runs in Turbine v3's block-fill
 * stage on the block array the kernel produced (so the GPU graph and the Java kernel give the same result),
 * after base terrain and caves, before the material pass and decoration.
 *
 * <p><b>Cost gate.</b> The first thing it does is look at the chunk's 256 tags (byte reads) and return if the
 * chunk is low or gentle: no noise is evaluated and nothing is allocated. Only steep, high chunks continue;
 * after that, each mechanic has its own per-column test before any 3D noise runs, and 3D noise only runs on
 * voxels that are within a few blocks of open air.</p>
 *
 * <p>Everything is a function of world coordinates, the tile's surface heights and the tags, so
 * neighbouring chunks agree about a feature that crosses their border. Carving only ever turns stone into
 * air, inside {@code [surface - 28, surface + 8]}, and never below {@code underlandsTop + 12}.</p>
 */
public final class MountainErosion3D {
    private MountainErosion3D() {
    }

    private static final int BAND_DOWN = 28, BAND_UP = 8;
    /** Margin of surface heights around the chunk: arches reach about 12 blocks, dolines 12, overhangs 5. */
    private static final int M = 24;
    private static final int GW = 16 + 2 * M;

    private static final FastNoiseLite RIDGE3D = noise(71001, FastNoiseLite.NoiseType.Perlin, 0.09f);
    private static final FastNoiseLite GULLY = noise(71002, FastNoiseLite.NoiseType.Perlin, 1f);
    private static final FastNoiseLite WOBBLE = noise(71003, FastNoiseLite.NoiseType.OpenSimplex2, 1f / 45f);
    private static final FastNoiseLite HONEY = new FastNoiseLite(71004);
    /** Domain warp that makes gullies meander, and an amplitude field that fades them in and out along their length. */
    private static final FastNoiseLite MEANDER = noise(71005, FastNoiseLite.NoiseType.OpenSimplex2, 1f / 23f);
    private static final FastNoiseLite GULLY_AMP = noise(71006, FastNoiseLite.NoiseType.OpenSimplex2, 1f / 55f);
    /** Lateral pinch-out of one rock bed: a bed that is a ledge here is flush a few dozen blocks away. */
    private static final FastNoiseLite BED_PINCH = noise(71007, FastNoiseLite.NoiseType.OpenSimplex2, 1f / 17f);
    private static final FastNoiseLite BED_SHIFT = noise(71008, FastNoiseLite.NoiseType.OpenSimplex2, 1f / 9f);

    static {
        HONEY.SetNoiseType(FastNoiseLite.NoiseType.Cellular);
        HONEY.SetCellularDistanceFunction(FastNoiseLite.CellularDistanceFunction.Euclidean);
        HONEY.SetCellularReturnType(FastNoiseLite.CellularReturnType.Distance);
        HONEY.SetFrequency(1f / 4.2f);
    }

    private static FastNoiseLite noise(int seed, FastNoiseLite.NoiseType type, float freq) {
        FastNoiseLite f = new FastNoiseLite(seed);
        f.SetNoiseType(type);
        f.SetFrequency(freq);
        return f;
    }

    /** Wobble of the strata at a column, shared with the surface pass so paint and hardness agree. */
    public static float wobble(int x, int z) {
        return WOBBLE.GetNoise(x, z);
    }

    private static final class Scratch {
        final int[] surf = new int[GW * GW];
        final float[] nx = new float[256], nz = new float[256];
        /** Surface Y of the 5 columns outward of each column, [col * 6 + k] for k = 1..5. */
        final int[] reach = new int[256 * 6];
        final boolean[] steep = new boolean[256];
        final int[] carvedLo = new int[256], carvedHi = new int[256];
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    /** Counters for the worldgen summary: chunks looked at, chunks that passed the gate. */
    private static final java.util.concurrent.atomic.AtomicLong looked = new java.util.concurrent.atomic.AtomicLong(),
            eroded = new java.util.concurrent.atomic.AtomicLong(), carved = new java.util.concurrent.atomic.AtomicLong();

    public static long[] counters() {
        return new long[]{looked.get(), eroded.get(), carved.get()};
    }

    /**
     * @param surface pre-erosion surface Y per column of the chunk, index z * 16 + x
     * @return true when any block changed
     */
    public static boolean apply(TileView tile, int minX, int minZ, int[] surface, int minY, int sections,
                                TurbineV3Kernel.Column col) {
        if (tile == null) return false;
        looked.incrementAndGet();
        TerrainTags tg = tile.tags;
        // ---- the gate: 256 tag reads, nothing else ----
        float maxH = 0f, maxSlope = 0f, maxTpi = -127f;
        for (int z = 0; z < 16; z++) {
            int row = tile.index(minX, minZ + z);
            for (int x = 0; x < 16; x++) {
                int i = row + x;
                float h = (tg.h255[i] & 0xff) / 255f;
                if (h > maxH) maxH = h;
                float s = tg.slope[i] & 0xff;
                if (s > maxSlope) maxSlope = s;
                if (tg.tpi16[i] > maxTpi) maxTpi = tg.tpi16[i];
            }
        }
        if (maxH <= 0.18f || (maxSlope <= 28.0f && maxTpi <= 5.0f)) return false;
        if (!com.github.xandergos.terraindiffusionmc.world.WorldStyle.erosion()) return false;
        eroded.incrementAndGet();

        final float overhang = TerrainDiffusionConfig.erosionOverhangStrength();
        final boolean arches = TerrainDiffusionConfig.erosionArches();
        final float couloirs = TerrainDiffusionConfig.erosionCouloirs();
        final float dolines = TerrainDiffusionConfig.erosionKarstDolines();
        final int minCarveY = Math.max(minY, UnderlandsLayout.current().topY() + 12);
        final int maxY = minY + sections * 16 - 1;

        Scratch sc = SCRATCH.get();
        final int[] S = sc.surf;
        for (int gz = 0; gz < GW; gz++) {
            for (int gx = 0; gx < GW; gx++) S[gz * GW + gx] = tile.surface(minX + gx - M, minZ + gz - M);
        }
        java.util.Arrays.fill(sc.carvedLo, Integer.MAX_VALUE);
        java.util.Arrays.fill(sc.carvedHi, Integer.MIN_VALUE);

        int changed = 0;
        // ---- per-column set-up: outward direction and the surface along it ----
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int c = z * 16 + x;
                int g = (z + M) * GW + x + M;
                float gx = (S[g + 1] - S[g - 1]) * 0.5f, gz = (S[g + GW] - S[g - GW]) * 0.5f;
                float len = (float) Math.sqrt(gx * gx + gz * gz);
                if (len > 1e-3f) {
                    sc.nx[c] = -gx / len;
                    sc.nz[c] = -gz / len;
                } else {
                    sc.nx[c] = 0f;
                    sc.nz[c] = 0f;
                }
                for (int k = 1; k <= 5; k++) {
                    int px = x + M + Math.round(sc.nx[c] * k), pz = z + M + Math.round(sc.nz[c] * k);
                    sc.reach[c * 6 + k] = S[pz * GW + px];
                }
            }
        }

        for (int z = 0; z < 16; z++) {
            int row = tile.index(minX, minZ + z);
            for (int x = 0; x < 16; x++) {
                int c = z * 16 + x, i = row + x;
                int wx = minX + x, wz = minZ + z;
                int s = surface[c];
                float slope = tg.slope[i] & 0xff;
                float h = (tg.h255[i] & 0xff) / 255f;
                float temp = tg.temp[i] / 100f;
                int lith = tg.lithFlags[i] & 7;
                int lo = Math.max(minCarveY, s - BAND_DOWN), hi = Math.min(maxY, s + BAND_UP);

                // 2. couloirs: lower the surface in down-gradient V-gullies
                if (couloirs > 0f && h > 0.35f && slope > 36f && (sc.nx[c] != 0f || sc.nz[c] != 0f)) {
                    float u = -wx * sc.nz[c] + wz * sc.nx[c];      // across the slope
                    float v = wx * sc.nx[c] + wz * sc.nz[c];       // along it
                    // meander: warp the across-slope coordinate with slow noise that changes along the gully
                    float uw = u + 7f * MEANDER.GetNoise(wx, wz) + 3f * MEANDER.GetNoise(wx * 2.3f + 91f, wz * 2.3f);
                    float amp = 0.5f + 0.5f * GULLY_AMP.GetNoise(wx, wz);       // 0..1 along and across
                    if (amp > 0.28f) {
                        float g = 1f - Math.abs(GULLY.GetNoise(uw * 0.085f, v * 0.016f));
                        float thr = 0.86f - 0.06f * amp;                      // wider where the gully is strong
                        if (g > thr) {
                            float t = (g - thr) / (1f - thr);
                            t = t * t * (3f - 2f * t);                          // rounded floor, no V crease
                            int depth = Math.round(t * (2f + 5f * amp) * couloirs + (hash01(wx, 0, wz, 17) - 0.5f) * 1.6f * t);
                            if (depth > 0) changed += carveRange(col, c, minY, Math.max(lo, s - depth + 1), Math.min(hi, s + BAND_UP), sc);
                        }
                    }
                }

                // 1. differential undercutting, 4. tafoni, 5. frost wedging: voxels near open air only
                boolean wall = slope > 42f;
                boolean tafoni = slope > 35f && (lith == Lithology.RED_SANDSTONE.ordinal()
                        || lith == Lithology.KARST_LIMESTONE.ordinal() || (tg.coast[i] & 0xff) < 32);
                boolean frost = temp >= -0.25f && temp <= 0.05f && h > 0.35f && slope > 30f;
                if ((wall && overhang > 0f) || tafoni || frost) {
                    float w = WOBBLE.GetNoise(wx, wz);
                    int hiV = Math.min(hi, s - 1);
                    for (int y = Math.max(lo, minCarveY); y <= hiV; y++) {
                        int id = col.ids[idx(y - minY, c)];
                        if (id != TurbineV3Kernel.STONE) continue;
                        // distance (1..5) along the outward normal to the first open-air column; 6 = none
                        int open = 6;
                        for (int k = 1; k <= 5; k++) {
                            if (y >= sc.reach[c * 6 + k]) {
                                open = k;
                                break;
                            }
                        }
                        if (open > 5) {
                            if (!frost) continue;
                        }
                        boolean cut = false;
                        if (wall && overhang > 0f && open <= 5) {
                            // beds are tilted and wavy (3D shift), blend into their neighbours instead of switching hard,
                            // and pinch out sideways so ledges do not repeat as a regular sawtooth up the cliff.
                            float yy = y + 5f * w + 3.5f * BED_SHIFT.GetNoise(wx, y * 1.7f, wz);
                            int yi = (int) Math.floor(yy);
                            float fr = yy - yi;
                            float hardA = Lithology.hardness(Lithology.bandOf(yi, 0f), hash01(wx >> 2, yi, wz >> 2, 11));
                            float hardB = Lithology.hardness(Lithology.bandOf(yi + 1, 0f), hash01(wx >> 2, yi + 1, wz >> 2, 11));
                            float sm = fr * fr * (3f - 2f * fr);
                            float hard = hardA + (hardB - hardA) * sm;
                            float pinch = 0.5f + 0.5f * BED_PINCH.GetNoise(wx * 1.3f, y * 0.35f, wz * 1.3f);
                            float ridge = 1f - Math.abs(RIDGE3D.GetNoise(wx * 0.6f, y * 0.5f, wz * 0.6f));
                            float erode = Math.max(0f, (1f - hard) - 0.15f) * 3.2f * overhang * pinch * (0.6f + 0.4f * ridge);
                            cut = open <= erode;
                        }
                        if (!cut && tafoni && open <= 4) {
                            float f = HONEY.GetNoise(wx, y, wz);
                            if (f < 0.30f) cut = open <= 2f + 2f * (1f - f / 0.30f);
                        }
                        if (!cut && frost) cut = frostCorner(S, g(x, z), tile, wx, y, wz, s);
                        if (cut) changed += carveRange(col, c, minY, y, y, sc);
                    }
                }
            }
        }

        // 3. arches: world-grid candidate centres over thin high ridge fins
        if (arches && maxTpi > 8) changed += arches(tile, minX, minZ, minY, maxY, minCarveY, S, col, sc);
        // 6. karst dolines on limestone plateaus
        if (dolines > 0f) changed += dolines(tile, minX, minZ, minY, maxY, minCarveY, surface, dolines, col, sc);

        if (changed > 0) {
            carved.addAndGet(changed);
            refresh(col, minY, sections, sc);
        }
        return changed > 0;
    }

    private static int g(int x, int z) {
        return (z + M) * GW + x + M;
    }

    private static int idx(int r, int c) {
        return ((r >> 4) << 12) | ((r & 15) << 8) | c;
    }

    private static float hash01(int x, int y, int z, int salt) {
        return (hash(x, y, z, salt) & 0xffff) / 65536f;
    }

    private static int hash(int x, int y, int z, int salt) {
        int h = x * 0x27d4eb2d + y * 0x165667b1 + z * 0x9E3779B1 + salt * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        h *= 0x297a2d39;
        h ^= h >>> 15;
        return h;
    }

    /** A rock corner: exposed on two or more faces (up and the four sides, from the surface map), picked out by blocky 3D cells. */
    private static boolean frostCorner(int[] S, int g, TileView tile, int wx, int y, int wz, int s) {
        int faces = 0;
        if (y >= s - 1) faces++;
        if (y >= S[g - 1]) faces++;
        if (y >= S[g + 1]) faces++;
        if (y >= S[g - GW]) faces++;
        if (y >= S[g + GW]) faces++;
        if (faces < 2) return false;
        return BED_SHIFT.GetNoise(wx * 1.9f, y * 1.9f, wz * 1.9f) > 0.42f;
    }

    /** Turns stone into air for y in [from, to] of one column; returns the count. */
    private static int carveRange(TurbineV3Kernel.Column col, int c, int minY, int from, int to, Scratch sc) {
        int n = 0;
        for (int y = from; y <= to; y++) {
            int k = idx(y - minY, c);
            if (col.ids[k] == TurbineV3Kernel.STONE) {
                col.ids[k] = TurbineV3Kernel.AIR;
                n++;
                if (y < sc.carvedLo[c]) sc.carvedLo[c] = y;
                if (y > sc.carvedHi[c]) sc.carvedHi[c] = y;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------------------------------

    private static int arches(TileView tile, int minX, int minZ, int minY, int maxY, int minCarveY, int[] S,
                              TurbineV3Kernel.Column col, Scratch sc) {
        final int CELL = 14, R = 12;
        int n = 0;
        int cx0 = Math.floorDiv(minX - R, CELL), cx1 = Math.floorDiv(minX + 15 + R, CELL);
        int cz0 = Math.floorDiv(minZ - R, CELL), cz1 = Math.floorDiv(minZ + 15 + R, CELL);
        for (int cz = cz0; cz <= cz1; cz++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                int hs = hash(cx, 0, cz, 301);
                if ((hs & 0xff) > 150) continue;
                int wx = cx * CELL + (hs >>> 8 & 0xff) % CELL, wz = cz * CELL + (hs >>> 16 & 0xff) % CELL;
                if (!tile.inside(wx, wz)) continue;
                int ti = tile.index(wx, wz);
                if (tile.tags.tpi16[ti] <= 8) continue;
                int s = tile.surface(wx, wz);
                // width of the fin along X and Z: columns still within 6 blocks of the crest
                int wX = 1 + run(tile, wx, wz, 1, 0, s) + run(tile, wx, wz, -1, 0, s);
                int wZ = 1 + run(tile, wx, wz, 0, 1, s) + run(tile, wx, wz, 0, -1, s);
                boolean thinX = wX < wZ;
                int thin = Math.min(wX, wZ), len = Math.max(wX, wZ);
                if (thin < 6 || thin > 18 || len < 14) continue;
                // both flanks must really fall away
                int dx = thinX ? 1 : 0, dz = thinX ? 0 : 1;
                int reach = thin / 2 + 4;
                if (tile.surface(wx + dx * reach, wz + dz * reach) > s - 8
                        || tile.surface(wx - dx * reach, wz - dz * reach) > s - 8) continue;
                int below = 6 + (hs >>> 24 & 0xff) % 9;
                int cy = s - below;
                float rt = thin / 2f + 2f, ra = 3f + (hs >>> 5 & 3), ry = 3f + (hs >>> 9 & 3);
                n += carveEllipsoid(minX, minZ, minY, maxY, minCarveY, col, sc, wx, cy, wz, thinX, rt, ra, ry);
            }
        }
        return n;
    }

    private static int run(TileView tile, int x, int z, int dx, int dz, int crest) {
        int n = 0;
        for (int k = 1; k <= 24; k++) {
            if (tile.surface(x + dx * k, z + dz * k) < crest - 6) break;
            n++;
        }
        return n;
    }

    private static int carveEllipsoid(int minX, int minZ, int minY, int maxY, int minCarveY, TurbineV3Kernel.Column col, Scratch sc,
                                      int cx, int cy, int cz, boolean thinX, float rt, float ra, float ry) {
        int n = 0;
        int reachX = (int) Math.ceil(thinX ? rt : ra), reachZ = (int) Math.ceil(thinX ? ra : rt), reachY = (int) Math.ceil(ry);
        for (int x = Math.max(minX, cx - reachX); x <= Math.min(minX + 15, cx + reachX); x++) {
            for (int z = Math.max(minZ, cz - reachZ); z <= Math.min(minZ + 15, cz + reachZ); z++) {
                float ex = (x - cx) / (thinX ? rt : ra), ez = (z - cz) / (thinX ? ra : rt);
                float plane = ex * ex + ez * ez;
                if (plane >= 1f) continue;
                int c = (z - minZ) * 16 + (x - minX);
                int half = (int) (ry * Math.sqrt(1f - plane));
                n += carveRange(col, c, minY, Math.max(minCarveY, cy - half), Math.min(maxY, cy + half), sc);
            }
        }
        return n;
    }

    private static int dolines(TileView tile, int minX, int minZ, int minY, int maxY, int minCarveY, int[] surface, float strength,
                               TurbineV3Kernel.Column col, Scratch sc) {
        final int CELL = 64, R = 13;
        int n = 0;
        int cx0 = Math.floorDiv(minX - R, CELL), cx1 = Math.floorDiv(minX + 15 + R, CELL);
        int cz0 = Math.floorDiv(minZ - R, CELL), cz1 = Math.floorDiv(minZ + 15 + R, CELL);
        for (int cz = cz0; cz <= cz1; cz++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                int hs = hash(cx, 1, cz, 401);
                if ((hs & 0xff) / 255f > 0.45f * Math.min(1f, strength)) continue;
                int wx = cx * CELL + (hs >>> 8 & 0xff) % CELL, wz = cz * CELL + (hs >>> 16 & 0xff) % CELL;
                if (!tile.inside(wx, wz)) continue;
                int ti = tile.index(wx, wz);
                float h = (tile.tags.h255[ti] & 0xff) / 255f;
                if ((tile.tags.lithFlags[ti] & 7) != Lithology.KARST_LIMESTONE.ordinal()
                        || (tile.tags.slope[ti] & 0xff) >= 14 || h < 0.10f || h > 0.35f) continue;
                float radius = 5f + (hs >>> 24 & 0xff) / 255f * 7f * Math.min(1.3f, strength);
                float depth = 15f + (hs >>> 4 & 0xff) / 255f * 25f * Math.min(1.3f, strength);
                int s = tile.surface(wx, wz);
                int r = (int) Math.ceil(radius);
                for (int x = Math.max(minX, wx - r); x <= Math.min(minX + 15, wx + r); x++) {
                    for (int z = Math.max(minZ, wz - r); z <= Math.min(minZ + 15, wz + r); z++) {
                        float d = (float) Math.sqrt((x - wx) * (x - wx) + (z - wz) * (z - wz)) / radius;
                        if (d >= 1f) continue;
                        // bowl with a steep rim: vertical walls near the edge, rounded floor
                        float prof = (float) Math.sqrt(1f - d * d * d * d);
                        int floor = s - Math.round(depth * prof);
                        int c = (z - minZ) * 16 + (x - minX);
                        int colTop = surface[c];
                        n += carveRange(col, c, minY, Math.max(minCarveY, floor), Math.min(maxY, colTop + BAND_UP), sc);
                    }
                }
            }
        }
        return n;
    }

    /** Recomputes the two heightmaps and the per-section uniform / non-empty counts for what was carved. */
    private static void refresh(TurbineV3Kernel.Column col, int minY, int sections, Scratch sc) {
        int rows = sections * 16;
        int secLo = Integer.MAX_VALUE, secHi = Integer.MIN_VALUE;
        for (int c = 0; c < 256; c++) {
            if (sc.carvedHi[c] == Integer.MIN_VALUE) continue;
            secLo = Math.min(secLo, (sc.carvedLo[c] - minY) >> 4);
            secHi = Math.max(secHi, (sc.carvedHi[c] - minY) >> 4);
            float ws = TurbineV3Kernel.NO_HEIGHT, of = TurbineV3Kernel.NO_HEIGHT;
            for (int r = rows - 1; r >= 0; r--) {
                int id = col.ids[idx(r, c)];
                if (ws == TurbineV3Kernel.NO_HEIGHT && id != TurbineV3Kernel.AIR) ws = minY + r + 1f;
                if (id == TurbineV3Kernel.STONE) {
                    of = minY + r + 1f;
                    break;
                }
            }
            col.heightmaps[c] = (short) ws;
            col.heightmaps[256 + c] = (short) of;
        }
        for (int s = Math.max(0, secLo); s <= Math.min(sections - 1, secHi); s++) {
            int base = s << 12;
            int first = col.ids[base], count = 0;
            boolean uniform = true;
            for (int i = 0; i < 4096; i++) {
                int v = col.ids[base + i];
                if (v != first) uniform = false;
                if (v != TurbineV3Kernel.AIR) count++;
            }
            col.uniform[s] = (short) (uniform ? first : -1);
            col.nonEmpty[s] = (short) count;
        }
    }
}
