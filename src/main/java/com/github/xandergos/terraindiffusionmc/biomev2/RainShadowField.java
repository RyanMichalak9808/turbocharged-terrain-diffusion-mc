package com.github.xandergos.terraindiffusionmc.biomev2;

/**
 * Upwind rain-shadow penalty (0..0.6) on the coarse planetary grid.
 *
 * <p>For every coarse cell the barrier is the highest terrain found 0.5, 0.75 and 1.0 reaches
 * upwind of it (reach = max(256 blocks, one cell), along a fixed wind vector), minus the cell's own
 * height; 1,500 m of barrier is the full 0.6. The grid is bilinearly interpolated, so the value is a
 * pure function of world position and agrees between tiles. Cells are far larger than a tile, so
 * this is cheap: it never touches block-resolution data.</p>
 */
public final class RainShadowField {
    /** Unit vector the prevailing wind blows along (west to east, drifting south). Upwind is its negative. */
    private static final float WIND_X = 0.9f, WIND_Z = 0.436f;
    private static final float MAX_SHADOW = 0.6f, FULL_BARRIER_M = 1500f;

    private final float[] shadow;
    private final int ci0, cj0, cH, cW, cellBlocks;

    /**
     * @param elevM  coarse cell elevations in metres, (cH x cW) row-major, cell (r, c) centred at
     *               block ((ci0 + r + 0.5) * cellBlocks) along Z and ((cj0 + c + 0.5) * cellBlocks) along X
     */
    public RainShadowField(float[] elevM, int ci0, int cj0, int cH, int cW, int cellBlocks) {
        this.ci0 = ci0;
        this.cj0 = cj0;
        this.cH = cH;
        this.cW = cW;
        this.cellBlocks = cellBlocks;
        this.shadow = new float[cH * cW];
        float reach = Math.max(256f, cellBlocks);
        for (int r = 0; r < cH; r++) {
            for (int c = 0; c < cW; c++) {
                float here = Math.max(0f, elevM[r * cW + c]);
                float barrier = 0f;
                for (int s = 1; s <= 3; s++) {
                    float d = reach * (0.25f + 0.25f * s) / cellBlocks;
                    float up = bilinear(elevM, r - WIND_Z * d, c - WIND_X * d);
                    barrier = Math.max(barrier, up - here);
                }
                shadow[r * cW + c] = elevM[r * cW + c] < 0f ? 0f
                        : MAX_SHADOW * Math.min(1f, Math.max(0f, barrier / FULL_BARRIER_M));
            }
        }
    }

    private float bilinear(float[] a, float rf, float cf) {
        rf = Math.max(0f, Math.min(cH - 1f, rf));
        cf = Math.max(0f, Math.min(cW - 1f, cf));
        int r = (int) rf, c = (int) cf;
        int r1 = Math.min(cH - 1, r + 1), c1 = Math.min(cW - 1, c + 1);
        float tr = rf - r, tc = cf - c;
        float top = a[r * cW + c] * (1 - tc) + a[r * cW + c1] * tc;
        float bot = a[r1 * cW + c] * (1 - tc) + a[r1 * cW + c1] * tc;
        return top * (1 - tr) + bot * tr;
    }

    /** Shadow at a world block (x, z). */
    public float at(float blockX, float blockZ) {
        float rf = blockZ / cellBlocks - 0.5f - ci0;
        float cf = blockX / cellBlocks - 0.5f - cj0;
        return bilinear(shadow, rf, cf);
    }
}
