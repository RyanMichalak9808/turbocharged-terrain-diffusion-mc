package com.github.xandergos.terraindiffusionmc.pipeline;

import java.util.ArrayList;
import java.util.List;

/**
 * Deep dry canyons through mountains and high plateaus (3.26.2).
 *
 * <p>Real canyons are cut where a river drops off high ground, so these follow the drainage of the planetary map: every
 * coarse cell drains to the lowest of its eight neighbours, and the main stems (cells with enough others upstream) are
 * cut into the land. A canyon starts shallow, is deepest on high ground, and runs out where the land has come down to
 * {@link #LOW_M}. Some regions have none.</p>
 *
 * <p>Whether a cell belongs to a canyon depends only on cells within {@link #UPSTREAM} + 1 of it, so every tile sees the
 * same canyons.</p>
 */
final class HighCanyons {
    /** Metres of the planetary map below which nothing is cut, and from which canyons have their full depth. */
    static final float LOW_M = 900f, HIGH_M = 1500f;
    /** Generations of upstream cells counted, and how many cells make a main stem. */
    private static final int UPSTREAM = 3, STEM = 3;
    /** Cells of margin around the area that {@link #of} needs. */
    static final int MARGIN_CELLS = UPSTREAM + 4;
    private static final float REGION = 0f;

    /** One stretch of canyon between two cell nodes; {@code floor} in metres, {@code cut} 0..1 of the full depth. */
    private record Reach(float x0, float z0, float x1, float z1, float floor0, float floor1, float cut0, float cut1) {
    }

    private final List<Reach> reaches;
    private final FastNoiseLite warpX, warpZ, ledge;
    private final int horizontal;
    private final float metresPerBlock;

    private HighCanyons(List<Reach> reaches, long seed, int horizontal, float metresPerBlock) {
        this.reaches = reaches;
        this.horizontal = Math.max(1, horizontal);
        this.metresPerBlock = metresPerBlock;
        this.warpX = noise(seed, 0xCA2701, 1f / 420f, 3);
        this.warpZ = noise(seed, 0xCA2702, 1f / 420f, 3);
        this.ledge = noise(seed, 0xCA2703, 1f / 45f, 2);
    }

    private static FastNoiseLite noise(long seed, int salt, float freq, int octaves) {
        FastNoiseLite n = new FastNoiseLite((int) (seed ^ (seed >>> 32)) ^ salt);
        n.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2);
        n.SetFrequency(freq);
        n.SetFractalType(FastNoiseLite.FractalType.FBm);
        n.SetFractalOctaves(octaves);
        return n;
    }

    /** How far the noise bends a canyon away from the straight line between two nodes, in blocks. */
    private float warpBlocks() {
        return 55f * horizontal;
    }

    /** Deepest cut in blocks. */
    private float depthBlocks() {
        return 24f + 1800f / Math.max(6f, metresPerBlock * 3f);
    }

    /**
     * @param elev  metres per coarse cell, {@code cH * cW}, first cell ({@code ci0}, {@code cj0}), rows along z
     * @param cell  blocks per coarse cell
     * @return the canyons that can touch the block area, or null for none
     */
    static HighCanyons of(float[] elev, int ci0, int cj0, int cH, int cW, int cell, long seed, int horizontal, float metresPerBlock,
                          int xMin, int zMin, int xMax, int zMax) {
        FastNoiseLite region = noise(seed, 0xCA2700, 1f / 9f, 2);      // in cells
        List<Reach> out = new ArrayList<>();
        HighCanyons canyons = new HighCanyons(out, seed, horizontal, metresPerBlock);
        float pad = canyons.warpBlocks() * 1.2f + canyons.depthBlocks() + 16f * horizontal;
        int edge = UPSTREAM + 2;
        for (int r = edge; r < cH - edge; r++) {
            for (int c = edge; c < cW - edge; c++) {
                int i = r * cW + c, down = downstream(elev, i, cW);
                if (down < 0 || elev[i] < LOW_M) continue;
                int stem = upstream(elev, i, cW, UPSTREAM);
                if (stem < STEM) continue;
                if (region.GetNoise(cj0 + c, ci0 + r) < REGION) continue;
                float x0 = nodeX(seed, ci0 + r, cj0 + c, cell), z0 = nodeZ(seed, ci0 + r, cj0 + c, cell);
                int dr = down / cW, dc = down % cW;
                float x1 = nodeX(seed, ci0 + dr, cj0 + dc, cell), z1 = nodeZ(seed, ci0 + dr, cj0 + dc, cell);
                if (Math.max(x0, x1) < xMin - pad || Math.min(x0, x1) > xMax + pad
                        || Math.max(z0, z1) < zMin - pad || Math.min(z0, z1) > zMax + pad) continue;
                // The head of a canyon starts at the surface: a cell whose own feeders are too small has no reach above it.
                boolean head = !fed(elev, i, cW, region, ci0, cj0);
                boolean on = elev[down] >= LOW_M && downstream(elev, down, cW) >= 0
                        && region.GetNoise(cj0 + dc, ci0 + dr) >= REGION;
                float cut0 = head ? 0f : cut(elev[i]), cut1 = on ? cut(elev[down]) : 0f;
                if (cut0 <= 0f && cut1 <= 0f) continue;
                out.add(new Reach(x0, z0, x1, z1, elev[i], elev[down], cut0, cut1));
            }
        }
        return out.isEmpty() ? null : canyons;
    }

    private static float cut(float metres) {
        return smooth(LOW_M, HIGH_M, metres);
    }

    /** The lowest of the eight neighbours, or -1 in a hollow. */
    private static int downstream(float[] e, int i, int w) {
        int best = -1;
        float low = e[i];
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                int j = i + dr * w + dc;
                if (e[j] < low) {
                    low = e[j];
                    best = j;
                }
            }
        }
        return best;
    }

    /** Cells that drain into {@code i} within {@code depth} steps, itself included. */
    private static int upstream(float[] e, int i, int w, int depth) {
        int n = 1;
        if (depth == 0) return n;
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                int j = i + dr * w + dc;
                if (e[j] > e[i] && downstream(e, j, w) == i) n += upstream(e, j, w, depth - 1);
            }
        }
        return n;
    }

    /** Whether another reach of a canyon ends at this cell. */
    private static boolean fed(float[] e, int i, int w, FastNoiseLite region, int ci0, int cj0) {
        for (int dr = -1; dr <= 1; dr++) {
            for (int dc = -1; dc <= 1; dc++) {
                int j = i + dr * w + dc;
                if (e[j] > e[i] && downstream(e, j, w) == i && upstream(e, j, w, UPSTREAM) >= STEM
                        && region.GetNoise(cj0 + j % w, ci0 + j / w) >= REGION) return true;
            }
        }
        return false;
    }

    private static float nodeX(long seed, int ci, int cj, int cell) {
        return (cj + 0.25f + 0.5f * rnd(seed, ci, cj, 1)) * cell;
    }

    private static float nodeZ(long seed, int ci, int cj, int cell) {
        return (ci + 0.25f + 0.5f * rnd(seed, ci, cj, 2)) * cell;
    }

    private static float rnd(long seed, int a, int b, int salt) {
        long h = seed ^ a * 0xD6E8FEB86659FD93L ^ Long.rotateLeft(b * 0xBF58476D1CE4E5B9L, 29) ^ salt * 0x9E3779B97F4A7C15L;
        h = (h ^ (h >>> 31)) * 0x94D049BB133111EBL;
        h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
        return ((h ^ (h >>> 32)) >>> 40) * 0x1.0p-24f;
    }

    /**
     * Cuts the canyons into a field of metres in place. The result at a block depends only on its position and its own
     * height, so a tile, its border and its halo agree.
     */
    void carve(float[] elev, int i1, int j1, int H, int W) {
        final float reachOut = warpBlocks() * 1.2f + depthBlocks() + 16f * horizontal;
        List<Reach> near = new ArrayList<>();
        for (Reach a : reaches) {
            if (Math.max(a.x0, a.x1) < j1 - reachOut || Math.min(a.x0, a.x1) > j1 + W + reachOut
                    || Math.max(a.z0, a.z1) < i1 - reachOut || Math.min(a.z0, a.z1) > i1 + H + reachOut) continue;
            near.add(a);
        }
        if (near.isEmpty()) return;
        final float scale = 2f / horizontal, warp = warpBlocks(), deep = depthBlocks();
        for (int r = 0; r < H; r++) {
            for (int c = 0; c < W; c++) {
                int idx = r * W + c;
                float surface = elev[idx] / metresPerBlock;
                if (elev[idx] < LOW_M * 0.5f) continue;
                float x = j1 + c, z = i1 + r;
                float wx = x + warp * warpX.GetNoise(x * scale, z * scale), wz = z + warp * warpZ.GetNoise(x * scale, z * scale);
                float best = surface;
                for (Reach a : near) {
                    float dx = a.x1 - a.x0, dz = a.z1 - a.z0;
                    float t = Math.max(0f, Math.min(1f, ((wx - a.x0) * dx + (wz - a.z0) * dz) / Math.max(1f, dx * dx + dz * dz)));
                    float ox = wx - a.x0 - t * dx, oz = wz - a.z0 - t * dz;
                    float d2 = ox * ox + oz * oz;
                    float cut = a.cut0 + (a.cut1 - a.cut0) * t;
                    float limit = 6f * horizontal + deep;
                    if (cut <= 0.02f || d2 > limit * limit) continue;
                    float d = (float) Math.sqrt(d2);
                    // Down to a floor that follows the river down the coarse map, but never deeper than the cap.
                    float bed = (a.floor0 + (a.floor1 - a.floor0) * t) / metresPerBlock - 0.5f * deep;
                    float depth = Math.min(deep * cut, surface - bed);
                    if (depth <= 1f) continue;
                    float flat = (2f + 2.2f * horizontal) * (0.5f + 0.5f * cut);
                    float up = Math.max(0f, d - flat);
                    // Walls rise two blocks per block in cliffs with a ledge between them, as layered rock does.
                    float rise = up * 1.5f + (float) Math.sin(up * 0.42f + 2f * ledge.GetNoise(x, z)) * Math.min(3f, up * 0.4f)
                            + 0.012f * d * d / horizontal * Math.min(1f, d / (flat + 1f));
                    best = Math.min(best, surface - depth + Math.max(0f, rise));
                }
                if (best < surface) elev[idx] = best * metresPerBlock;
            }
        }
    }

    private static float smooth(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }
}
