package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.pipeline.BiomeClassifier;
import com.github.xandergos.terraindiffusionmc.pipeline.FastNoiseLite;

/**
 * Per-column input signals of Biome Classifier V2, as flat primitive arrays (index {@code r * W + c}).
 *
 * <p>Nothing here allocates per column: the halo, integral-image and distance scratch arrays are
 * reused per worker thread, and the result arrays are allocated once per tile (the tile keeps them
 * as tags). Physical geometry (height, depth, slope, TPI, coast distance, aspect) reads real world
 * positions so zones hug real cliffs and shorelines; climate, lithology and variant noise are sampled
 * at the compressed (scrunched) coordinates, like every other biome noise.</p>
 */
public final class TerrainContext {
    /** Metres of elevation that count as h = 1 ("scale max"). */
    public static final float H_MAX_M = 6000f;
    public static final float RAIN_FULL_MM = 2000f;
    /** Share of the rain lost per unit of rain shadow (which reaches 0.6). */
    private static final float SHADOW_RAIN_LOSS = 0.6f;
    private static final int VOLCANIC = Lithology.VOLCANIC_BASALT.ordinal();
    /** Blocks of altitude the snow line and every other climate line move up on sunny slopes and down on shaded ones. */
    private static final float ASPECT_SHIFT_BLOCKS = 12f;
    /** Reach of the TPI and coast-distance windows in blocks. */
    public static final int TPI_SMALL = 16, TPI_BIG = 64, COAST_CAP = 96, BROAD_RADIUS = 32;

    /** Inputs for one tile; arrays are not copied. */
    public record Input(int H, int W, int i0, int j0, int stride, float pixelSizeM,
                        float[] elevM, float[] halo, int pad,
                        float[] temp, float[] seasonSd, float[] precip, RainShadowField rain, boolean coarse) {
    }

    public final int H, W;
    public int stride;
    /** World block z (i0) and x (j0) of pixel (0, 0); pixel (r, col) is at x = j0 + col * stride, z = i0 + r * stride. */
    public int i0, j0;
    public boolean coarse;
    public final float[] h, depth, slope, tpi16, tpi64, coastDist, aspect, tempEff, rainShadow, rainEff, variant;
    /**
     * Land form over about 60 blocks: slope in degrees, and height of the 16-block mean above the 64-block mean. The
     * climate and vegetation zones read these; per-column {@link #slope} and {@link #tpi64} would paint every gully
     * and rib of a mountainside as its own biome. Cliffs, shores and the surface pass keep the per-column values.
     */
    public final float[] formSlope, formTpi;
    /**
     * The climate in real units, after sun, shade and rain shadow: yearly mean in degrees C, yearly rain in mm, rain over
     * the dryness threshold, and distance from the tree line ({@link ClimateFit}).
     */
    public final float[] tempC, rainMm, moisture, treeMargin;
    /** 1 in the middle of a volcanic province, falling to 0 towards its edge; 0 in every other rock province. */
    public final float[] volcanic;
    public final byte[] lith;
    /**
     * Extra smooth signals for the biome mods' layout ({@link ModLayout}), filled only while it is active: relief
     * of the land averaged over about 60 blocks, and tempEff without the sun-side shift.
     */
    public float[] broadRelief, plainTemp;
    /** Metres per block of height, for converting block heights back (erosion, talus). */
    public float pixelSizeM;
    /** Two spare float planes for the post-pass (talus), same size as the tile. */
    public final float[] spareA, spareB;
    /** Reused zone plane and its smoothing copy. */
    public final byte[] zonePlane, zoneCopy;

    private TerrainContext(int H, int W) {
        this.H = H;
        this.W = W;
        int n = H * W;
        spareA = new float[n];
        spareB = new float[n];
        zonePlane = new byte[n];
        zoneCopy = new byte[n];
        h = new float[n];
        depth = new float[n];
        slope = new float[n];
        tpi16 = new float[n];
        tpi64 = new float[n];
        coastDist = new float[n];
        aspect = new float[n];
        tempEff = new float[n];
        rainShadow = new float[n];
        rainEff = new float[n];
        variant = new float[n];
        lith = new byte[n];
        formSlope = new float[n];
        formTpi = new float[n];
        volcanic = new float[n];
        tempC = new float[n];
        rainMm = new float[n];
        moisture = new float[n];
        treeMargin = new float[n];
    }

    // ---- noise --------------------------------------------------------------------------------

    private static final FastNoiseLite VARIANT_NOISE = fbm(60221, 1f / 450f, 3, 0.5f);
    private static final FastNoiseLite LITH_CELLS = new FastNoiseLite(60222);
    /** Same cells as LITH_CELLS, but the distance to the cell's centre. */
    private static final FastNoiseLite LITH_CENTRE = new FastNoiseLite(60222);
    private static final FastNoiseLite LITH_WARP_X = fbm(60223, 1f / 2200f, 2, 0.5f);
    private static final FastNoiseLite LITH_WARP_Z = fbm(60224, 1f / 2200f, 2, 0.5f);
    /** Std-dev of the 3-octave Perlin field, so the CDF below spreads variant evenly over 0..1. */
    private static final float VARIANT_SIGMA = 0.24f;

    static {
        LITH_CELLS.SetNoiseType(FastNoiseLite.NoiseType.Cellular);
        LITH_CELLS.SetCellularReturnType(FastNoiseLite.CellularReturnType.CellValue);
        LITH_CELLS.SetCellularJitter(1.0f);
        LITH_CELLS.SetFrequency(1f / 3500f);
        LITH_CENTRE.SetNoiseType(FastNoiseLite.NoiseType.Cellular);
        LITH_CENTRE.SetCellularReturnType(FastNoiseLite.CellularReturnType.Distance);
        LITH_CENTRE.SetCellularJitter(1.0f);
        LITH_CENTRE.SetFrequency(1f / 3500f);
    }

    private static FastNoiseLite fbm(int seed, float freq, int oct, float gain) {
        FastNoiseLite f = new FastNoiseLite(seed);
        f.SetNoiseType(FastNoiseLite.NoiseType.Perlin);
        f.SetFrequency(freq);
        f.SetFractalType(FastNoiseLite.FractalType.FBm);
        f.SetFractalOctaves(oct);
        f.SetFractalGain(gain);
        return f;
    }

    /** Province of a world position given in biome-noise coordinates (already scrunched). */
    public static int lithologyAt(float nx, float nz) {
        float wx = nx + 700f * LITH_WARP_X.GetNoise(nx, nz);
        float wz = nz + 700f * LITH_WARP_Z.GetNoise(nx, nz);
        float v = LITH_CELLS.GetNoise(wx, wz);            // cell value, -1..1, uniform
        return Math.min(4, Math.max(0, (int) ((v * 0.5f + 0.5f) * 5f)));
    }

    /** How close a position is to the middle of its rock province: 1 at the centre, 0 from about half way out. */
    public static float provinceCore(float nx, float nz) {
        float wx = nx + 700f * LITH_WARP_X.GetNoise(nx, nz);
        float wz = nz + 700f * LITH_WARP_Z.GetNoise(nx, nz);
        float d = (float) Math.sqrt(Math.max(0f, LITH_CENTRE.GetNoise(wx, wz) + 1f));      // cells from the centre (the noise gives the square)
        return Math.max(0f, Math.min(1f, 1f - d / 0.5f));
    }

    /** Variant 0..1 at biome-noise coordinates, roughly uniform. */
    public static float variantAt(float nx, float nz) {
        float n = VARIANT_NOISE.GetNoise(nx, nz);
        return 0.5f * (1f + erf(n / (VARIANT_SIGMA * 1.41421356f)));
    }

    private static float erf(float x) {
        float t = 1f / (1f + 0.3275911f * Math.abs(x));
        float y = 1f - (((((1.061405429f * t - 1.453152027f) * t) + 1.421413741f) * t - 0.284496736f) * t + 0.254829592f) * t
                * (float) Math.exp(-x * x);
        return x >= 0 ? y : -y;
    }

    // ---- elevation conversions -----------------------------------------------------------------

    /** Signed block height above sea level for an elevation in metres (the same curve as HeightConverter). */
    public static float blocks(float meters, float pixelSizeM) {
        return meters >= 0f ? meters / pixelSizeM : -depthOf(meters);
    }

    /** Blocks below sea level of a negative elevation in metres. */
    public static float depthOf(float meters) {
        return meters >= 0f ? 0f : (float) (Math.sqrt(-meters + 10.0) - 3.1622777 + 1.0);
    }

    // ---- scratch (per worker thread) -----------------------------------------------------------

    private static final class Scratch {
        float[] yb = new float[0];
        float[] dist = new float[0];
        double[] sum = new double[0];
        float[] padded = new float[0];

        void ensure(int n, int ns) {
            if (yb.length < n) {
                yb = new float[n];
                dist = new float[n];
                padded = new float[n];
            }
            if (sum.length < ns) sum = new double[ns];
        }
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);
    /** One context per worker thread, reused tile after tile when the size matches (it always does in game). */
    private static final ThreadLocal<TerrainContext> POOL = new ThreadLocal<>();

    private static TerrainContext obtain(int H, int W, int stride, boolean coarse, float pixelSizeM) {
        TerrainContext c = POOL.get();
        if (c == null || c.H != H || c.W != W) {
            c = new TerrainContext(H, W);
            POOL.set(c);
        }
        c.stride = stride;
        c.coarse = coarse;
        c.pixelSizeM = pixelSizeM;
        java.util.Arrays.fill(c.slope, 0f);
        java.util.Arrays.fill(c.tpi16, 0f);
        java.util.Arrays.fill(c.tpi64, 0f);
        java.util.Arrays.fill(c.aspect, 0f);
        java.util.Arrays.fill(c.formSlope, 0f);
        java.util.Arrays.fill(c.formTpi, 0f);
        if (ModLayout.active()) {
            if (c.broadRelief == null) {
                c.broadRelief = new float[H * W];
                c.plainTemp = new float[H * W];
            }
            java.util.Arrays.fill(c.broadRelief, 0f);
        } else {
            c.broadRelief = c.plainTemp = null;
        }
        return c;
    }

    // ---- build ---------------------------------------------------------------------------------

    public static TerrainContext build(Input in) {
        final int H = in.H(), W = in.W(), stride = Math.max(1, in.stride());
        // Callers pass metres per PIXEL (the explorer's pixel spans `stride` blocks); everything here wants metres per block.
        final float metersPerBlock = in.pixelSizeM() / stride;
        TerrainContext c = obtain(H, W, stride, in.coarse(), metersPerBlock);
        c.i0 = in.i0();
        c.j0 = in.j0();
        final float k = BiomeClassifier.noiseCoordinateScale();
        final int r16 = Math.max(1, Math.round(TPI_SMALL / (float) stride));
        final int r64 = Math.max(1, Math.round(TPI_BIG / (float) stride));
        final int coastPx = Math.max(2, Math.round(COAST_CAP / (float) stride));
        final int need = Math.max(r64, coastPx) + 2;

        // Climate and noise fields first: they do not need the halo.
        for (int r = 0; r < H; r++) {
            for (int col = 0; col < W; col++) {
                int i = r * W + col;
                float e = in.elevM()[i];
                float wx = in.j0() + col * stride, wz = in.i0() + r * stride;
                float nx = wx * k, nz = wz * k;
                c.h[i] = Math.min(1f, Math.max(0f, e / H_MAX_M));
                c.depth[i] = depthOf(e);
                c.variant[i] = variantAt(nx, nz);
                c.lith[i] = (byte) lithologyAt(nx, nz);
                c.volcanic[i] = c.lith[i] == VOLCANIC ? provinceCore(nx, nz) : 0f;
                c.tempEff[i] = Math.max(-1f, Math.min(1f, (in.temp()[i] - 10f) / 20f));
                float shadow = in.rain() != null && e >= 0f ? in.rain().at(wx, wz) : 0f;
                c.rainShadow[i] = shadow;
                // The model's rain comes from real climate maps and is already low behind mountains, so the shadow
                // only sharpens that. It used to take off up to 1,200 mm and made deserts out of forest climates.
                float mm = Math.max(0f, in.precip()[i]) * (1f - SHADOW_RAIN_LOSS * shadow);
                c.tempC[i] = in.temp()[i];
                c.rainMm[i] = mm;
                c.rainEff[i] = Math.min(1f, mm / RAIN_FULL_MM);
            }
        }

        final boolean broad = c.broadRelief != null;
        if (broad) System.arraycopy(c.tempEff, 0, c.plainTemp, 0, H * W);

        if (in.coarse()) {
            c.deriveClimate(in.seasonSd());
            // One coarse cell per pixel: no sub-cell geometry exists, so flat ground, far from any shore.
            java.util.Arrays.fill(c.coastDist, 1000f);
            return c;
        }

        // Halo (replicated edge when the caller has none), as block heights.
        final int pad = in.halo() != null ? in.pad() : need;
        final int Hh = H + 2 * pad, Wh = W + 2 * pad;
        Scratch s = SCRATCH.get();
        s.ensure(Hh * Wh, (Hh + 1) * (Wh + 1));
        final float[] yb = s.yb;
        final float[] meters = in.halo() != null ? in.halo() : s.padded;
        if (in.halo() == null) {
            for (int r = 0; r < Hh; r++) {
                int sr = Math.max(0, Math.min(H - 1, r - pad));
                for (int col = 0; col < Wh; col++) {
                    meters[r * Wh + col] = in.elevM()[sr * W + Math.max(0, Math.min(W - 1, col - pad))];
                }
            }
        }
        final float px = metersPerBlock;
        for (int i = 0; i < Hh * Wh; i++) yb[i] = blocks(meters[i], px);

        // Integral image of block heights for the two TPI windows.
        final double[] sum = s.sum;
        final int SW = Wh + 1;
        java.util.Arrays.fill(sum, 0, (Hh + 1) * SW, 0.0);
        for (int r = 0; r < Hh; r++) {
            double row = 0;
            for (int col = 0; col < Wh; col++) {
                row += yb[r * Wh + col];
                sum[(r + 1) * SW + col + 1] = sum[r * SW + col + 1] + row;
            }
        }

        // Distance to the nearest water cell, 3-4 chamfer, in pixels * 3.
        final float[] d = s.dist;
        final float INF = 1e9f;
        for (int i = 0; i < Hh * Wh; i++) d[i] = meters[i] < 0f ? 0f : INF;
        for (int r = 0; r < Hh; r++) {
            for (int col = 0; col < Wh; col++) {
                int i = r * Wh + col;
                float v = d[i];
                if (r > 0) {
                    v = Math.min(v, d[i - Wh] + 3f);
                    if (col > 0) v = Math.min(v, d[i - Wh - 1] + 4f);
                    if (col < Wh - 1) v = Math.min(v, d[i - Wh + 1] + 4f);
                }
                if (col > 0) v = Math.min(v, d[i - 1] + 3f);
                d[i] = v;
            }
        }
        for (int r = Hh - 1; r >= 0; r--) {
            for (int col = Wh - 1; col >= 0; col--) {
                int i = r * Wh + col;
                float v = d[i];
                if (r < Hh - 1) {
                    v = Math.min(v, d[i + Wh] + 3f);
                    if (col > 0) v = Math.min(v, d[i + Wh - 1] + 4f);
                    if (col < Wh - 1) v = Math.min(v, d[i + Wh + 1] + 4f);
                }
                if (col < Wh - 1) v = Math.min(v, d[i + 1] + 3f);
                d[i] = v;
            }
        }

        final int rb = Math.max(1, Math.round(BROAD_RADIUS / (float) stride));
        final float broadInv = 1f / (2f * rb * stride);
        final float inv = 1f / (2f * stride);
        final float shiftBase = 0.0065f * px / 20f;      // tempEff per block of snowline shift
        for (int r = 0; r < H; r++) {
            int hr = r + pad;
            for (int col = 0; col < W; col++) {
                int hc = col + pad;
                int hi = hr * Wh + hc;
                int i = r * W + col;
                float gx = (yb[hi + 1] - yb[hi - 1]) * inv;
                float gz = (yb[hi + Wh] - yb[hi - Wh]) * inv;
                float g = (float) Math.sqrt(gx * gx + gz * gz);
                float deg = (float) Math.toDegrees(Math.atan(g));
                c.slope[i] = deg;
                // Sun and shade follow the whole hillside, not its single ribs, and shift the climate smoothly: a jump
                // here would draw stripes of snow and grass at the same altitude.
                float bx = (boxMean(sum, SW, hr, hc + rb, rb) - boxMean(sum, SW, hr, hc - rb, rb)) * broadInv;
                float bz = (boxMean(sum, SW, hr + rb, hc, rb) - boxMean(sum, SW, hr - rb, hc, rb)) * broadInv;
                float bg = (float) Math.sqrt(bx * bx + bz * bz);
                float bdeg = (float) Math.toDegrees(Math.atan(bg));
                c.formSlope[i] = bdeg;
                if (bg > 1e-6f) {
                    float a = -bz / bg * Math.min(1f, bdeg / 12f);
                    c.aspect[i] = a;
                    if (in.elevM()[i] >= 0f) {
                        c.tempC[i] += a * ASPECT_SHIFT_BLOCKS * shiftBase * 20f;
                        c.tempEff[i] = Math.max(-1f, Math.min(1f, (c.tempC[i] - 10f) / 20f));
                    }
                }
                c.tpi16[i] = yb[hi] - boxMean(sum, SW, hr, hc, r16);
                float mean64 = boxMean(sum, SW, hr, hc, r64);
                c.tpi64[i] = yb[hi] - mean64;
                c.formTpi[i] = boxMean(sum, SW, hr, hc, r16) - mean64;
                if (broad) {
                    c.broadRelief[i] = boxMean(sum, SW, hr, hc, rb) - boxMean(sum, SW, hr, hc, r64);
                }
                c.coastDist[i] = in.elevM()[i] < 0f ? 0f : Math.min(1000f, d[hi] / 3f * stride);
            }
        }
        c.deriveClimate(in.seasonSd());
        return c;
    }

    private void deriveClimate(float[] seasonSd) {
        for (int i = 0; i < tempC.length; i++) {
            moisture[i] = ClimateFit.moisture(tempC[i], rainMm[i]);
            treeMargin[i] = ClimateFit.treeMargin(tempC[i], seasonSd == null ? 7f : seasonSd[i]);
        }
    }

    private static float boxMean(double[] sum, int SW, int r, int c, int rad) {
        int r0 = r - rad, r1 = r + rad + 1, c0 = c - rad, c1 = c + rad + 1;
        double total = sum[r1 * SW + c1] - sum[r0 * SW + c1] - sum[r1 * SW + c0] + sum[r0 * SW + c0];
        int n = (2 * rad + 1) * (2 * rad + 1);
        return (float) (total / n);
    }
}
