package com.github.xandergos.terraindiffusionmc.underlands;

import java.util.ArrayList;
import java.util.List;

/**
 * Offline measurement for the Underkingdom (3.14.0): how often does the underlands cave field contain a chamber
 * of a given height and footprint? Run with {@code ./gradlew underlandsKernelCheck -PuseCpu=true -PkernelMode=kingdom}.
 */
final class UnderkingdomScan {
    private UnderkingdomScan() {
    }

    /** air[(cz*cells+cx)*levels+l] for a square area, step 4 in XZ and Y, over a flat surface. */
    static boolean[] sample(UnderlandsSeed seed, MiningStrata strata, int ox, int oz, int cells, int surface, int y0, int levels) {
        boolean[] air = new boolean[cells * cells * levels];
        int batch = 65536;
        float[] fx = new float[batch], fy = new float[batch], fz = new float[batch], fs = new float[batch];
        int[] ix = new int[batch], iz = new int[batch], at = new int[batch];
        int n = 0;
        for (int cz = 0; cz < cells; cz++) {
            for (int cx = 0; cx < cells; cx++) {
                for (int l = 0; l < levels; l++) {
                    int bx = ox + cx * 4, bz = oz + cz * 4;
                    fx[n] = Math.floorMod(bx, UnderlandsProgram.WRAP);
                    fz[n] = Math.floorMod(bz, UnderlandsProgram.WRAP);
                    fy[n] = y0 + l * 4;
                    fs[n] = surface;
                    ix[n] = bx;
                    iz[n] = bz;
                    at[n] = (cz * cells + cx) * levels + l;
                    if (++n == batch) {
                        flush(seed, strata, n, fx, fy, fz, fs, ix, iz, at, air);
                        n = 0;
                    }
                }
            }
        }
        if (n > 0) flush(seed, strata, n, fx, fy, fz, fs, ix, iz, at, air);
        return air;
    }

    private static void flush(UnderlandsSeed seed, MiningStrata strata, int n, float[] fx, float[] fy, float[] fz, float[] fs,
                              int[] ix, int[] iz, int[] at, boolean[] air) {
        float[][] out = new float[4][n];
        Turbine.evaluateJava(seed, n, fx, fy, fz, fs, out);
        if (strata != null) strata.apply(n, ix, fy, iz, fs, out[0]);
        for (int i = 0; i < n; i++) air[at[i]] = out[0][i] < 0f;
    }

    static void run() {
        int cells = 384;
        for (int scale : new int[]{2, 3, 4, 6}) {
            UnderlandsLayout layout = UnderlandsLayout.of(scale, UnderlandsLayout.minYForScale(scale));
            UnderlandsSeed seed = new UnderlandsSeed(12345L, layout, true);
            final int surface = 100;
            MiningStrata strata = new MiningStrata(12345L, layout, MiningStrata.Options.ALL, (x, z) -> surface);
            int y0 = layout.floorY(), levels = (layout.topY() + 24 - y0) / 4;
            long t0 = System.nanoTime();
            boolean[] air = sample(seed, strata, 20000, 31000, cells, surface, y0, levels);
            double secs = (System.nanoTime() - t0) / 1e9;
            int[] run = new int[air.length];  // consecutive air levels from l upward
            long airCount = 0;
            for (int c = 0; c < cells * cells; c++) {
                int r = 0;
                for (int l = levels - 1; l >= 0; l--) {
                    int i = c * levels + l;
                    if (air[i]) {
                        r++;
                        airCount++;
                    } else r = 0;
                    run[i] = r;
                }
            }
            System.out.printf("scale %d: underlands %d..%d, %d levels, area %dx%d, air %.1f%% (%.0fs)%n", scale, layout.floorY(), layout.topY(),
                    levels, cells * 4, cells * 4, 100.0 * airCount / air.length, secs);
            int[][] specs = {{58, 72}, {48, 64}, {40, 56}, {32, 48}};
            for (int[] sp : specs) {
                int k = (sp[0] + 3) / 4, w = sp[1] / 4;
                List<int[]> hits = windows(run, cells, levels, k, w, 0.9f);
                List<int[]> picked = suppress(hits, 24);  // 24 cells = 96 blocks apart
                double km2 = (cells * 4.0 / 1000) * (cells * 4.0 / 1000);
                int maxDiam = 0;
                System.out.printf("   height>=%d footprint>=%dx%d (90%% of columns): %d windows, %d separate sites = %.1f per km2%n",
                        sp[0], sp[1], sp[1], hits.size(), picked.size(), picked.size() / km2);
            }
            // columns whose longest run is tall
            for (int h : new int[]{32, 48, 58, 70, 90}) {
                int k = (h + 3) / 4;
                int cols = 0;
                for (int c = 0; c < cells * cells; c++) {
                    int best = 0;
                    for (int l = 0; l < levels; l++) best = Math.max(best, run[c * levels + l]);
                    if (best >= k) cols++;
                }
                System.out.printf("   columns with an air run >= %d: %.1f%%%n", h, 100.0 * cols / (cells * cells));
            }
        }
    }

    /** Window origins (cx, cz, f) where >= frac of the w x w columns have air over levels f..f+k-1. */
    static List<int[]> windows(int[] run, int cells, int levels, int k, int w, float frac) {
        List<int[]> out = new ArrayList<>();
        int[] sum = new int[(cells + 1) * (cells + 1)];
        for (int f = 0; f + k <= levels; f++) {
            for (int z = 0; z < cells; z++) {
                int row = 0;
                for (int x = 0; x < cells; x++) {
                    if (run[(z * cells + x) * levels + f] >= k) row++;
                    sum[(z + 1) * (cells + 1) + x + 1] = sum[z * (cells + 1) + x + 1] + row;
                }
            }
            for (int z = 0; z + w <= cells; z += 2) {
                for (int x = 0; x + w <= cells; x += 2) {
                    int s = sum[(z + w) * (cells + 1) + x + w] - sum[z * (cells + 1) + x + w] - sum[(z + w) * (cells + 1) + x] + sum[z * (cells + 1) + x];
                    if (s >= frac * w * w) out.add(new int[]{x + w / 2, z + w / 2, f});
                }
            }
        }
        return out;
    }

    static List<int[]> suppress(List<int[]> hits, int radius) {
        List<int[]> out = new ArrayList<>();
        for (int[] h : hits) {
            boolean near = false;
            for (int[] o : out) {
                if (Math.abs(o[0] - h[0]) < radius && Math.abs(o[1] - h[1]) < radius) {
                    near = true;
                    break;
                }
            }
            if (!near) out.add(h);
        }
        return out;
    }
}
