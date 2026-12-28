package com.github.xandergos.terraindiffusionmc.ocean;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.PriorityQueue;

/**
 * How far a point of a fjord valley is from the sea, measured along the valley.
 *
 * <p>The valley lines are plain noise, so most of them never come near a coast. This walks a coarse, world-aligned
 * lattice inland from the sea of the planetary map, staying inside the valley band and on low land, and stops after
 * {@link #lengthBlocks}. The window has a margin of that length on every side, so the answer for a column does not
 * depend on which tile asked.</p>
 */
public final class FjordReach {
    /** Elevation in metres of the planetary map at a block position. */
    public interface Coarse {
        float metres(float x, float z);
    }

    private static final float BAND = 0.13f, MASK = 0.12f;

    private final int x0, z0, w, step;
    private final float[] dist;

    private FjordReach(int x0, int z0, int w, int step, float[] dist) {
        this.x0 = x0;
        this.z0 = z0;
        this.w = w;
        this.step = step;
        this.dist = dist;
    }

    /** Longest fjord, mouth to head, in blocks. */
    public static int lengthBlocks(int horizontal) {
        return 300 * Math.max(1, horizontal);
    }

    /** Null when no valley in the area is connected to the sea. */
    public static @Nullable FjordReach of(Coarse coarse, long seed, int xMin, int zMin, int xMax, int zMax,
                                          int worldScale, int horizontal, float metresPerPixel) {
        if (!OceanBathymetry.active() || !TerrainDiffusionConfig.oceanFjords()) return null;
        int step = 8 * Math.max(1, horizontal);
        float len = lengthBlocks(horizontal);
        int margin = (int) len + 2 * step;
        int x0 = Math.floorDiv(xMin - margin, step), z0 = Math.floorDiv(zMin - margin, step);
        int w = Math.floorDiv(xMax + margin, step) + 2 - x0, h = Math.floorDiv(zMax + margin, step) + 2 - z0;
        OceanBathymetry.Noises nz = OceanBathymetry.noises(seed);
        float macro = 2f / Math.max(1, horizontal), res = metresPerPixel / Math.max(1, worldScale);
        float[] dist = new float[w * h];
        boolean[] open = new boolean[w * h];
        Arrays.fill(dist, len);
        PriorityQueue<long[]> queue = new PriorityQueue<>((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        for (int r = 0; r < h; r++) {
            for (int c = 0; c < w; c++) {
                float x = (x0 + c) * step, z = (z0 + r) * step;
                if (nz.fjordMask().GetNoise(x * macro, z * macro) < MASK) continue;
                if (OceanBathymetry.fjordLine(nz, x * macro, z * macro) > BAND) continue;
                float m = coarse.metres(x, z);
                if (m / res > OceanBathymetry.FJORD_REACH) continue;
                int i = r * w + c;
                open[i] = true;
                if (m < 0f) {
                    dist[i] = 0f;
                    queue.add(new long[]{0, i});
                }
            }
        }
        if (queue.isEmpty()) return null;
        while (!queue.isEmpty()) {
            long[] q = queue.poll();
            int i = (int) q[1], r = i / w, c = i % w;
            if (q[0] > (long) (dist[i] * 16f)) continue;
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    int rr = r + dr, cc = c + dc;
                    if ((dr | dc) == 0 || rr < 0 || cc < 0 || rr >= h || cc >= w) continue;
                    int j = rr * w + cc;
                    float d = dist[i] + step * (dr != 0 && dc != 0 ? 1.4142f : 1f);
                    if (!open[j] || d >= dist[j]) continue;
                    dist[j] = d;
                    queue.add(new long[]{(long) (d * 16f), j});
                }
            }
        }
        for (int i = 0; i < dist.length; i++) dist[i] /= len;
        return new FjordReach(x0, z0, w, step, dist);
    }

    /** 0 at the sea, 1 at the head of the valley and everywhere the sea does not reach. */
    public float at(int x, int z) {
        float fx = x / (float) step - x0, fz = z / (float) step - z0;
        int c = (int) Math.floor(fx), r = (int) Math.floor(fz);
        if (c < 0 || r < 0 || c + 1 >= w || (r + 2) * w > dist.length) return 1f;
        float tx = fx - c, tz = fz - r;
        int i = r * w + c;
        return (dist[i] * (1 - tx) + dist[i + 1] * tx) * (1 - tz) + (dist[i + w] * (1 - tx) + dist[i + w + 1] * tx) * tz;
    }
}
