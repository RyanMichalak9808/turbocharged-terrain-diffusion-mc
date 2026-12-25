package com.github.xandergos.terraindiffusionmc.pipeline;

/**
 * Port of terrain_diffusion/data/laplacian_encoder.py.
 *
 * <p>Implements laplacian_decode and laplacian_denoise used by WorldPipeline._compute_elev.
 * Uses bilinear interpolation and Gaussian blur on 2D float arrays.
 */
public final class LaplacianUtils {

    /**
     * laplacian_decode: upsample lowres to residual size (bilinear) and add residual.
     *
     * @param residual 2D array (H, W)
     * @param lowres   2D array (h, w) where h <= H
     * @return decoded array (H, W) = residual + bilinear_upsample(lowres, H, W)
     */
    public static float[][] laplacianDecode(float[][] residual, float[][] lowres) {
        int H = residual.length, W = residual[0].length;
        float[][] lowresUp = bilinearResize(lowres, H, W);
        float[][] result = new float[H][W];
        for (int r = 0; r < H; r++)
            for (int c = 0; c < W; c++)
                result[r][c] = residual[r][c] + lowresUp[r][c];
        return result;
    }

    /**
     * laplacian_denoise(residual, lowres, sigma) with extrapolate=True:
     * 1. decoded = laplacian_decode(residual, lowres, extrapolate=True)
     * 2. _, new_lowres = laplacian_encode(decoded, lowres.shape[-1], sigma)
     * Returns (residual unchanged, new_lowres)
     */
    public static float[][] laplacianDenoise(float[][] residual, float[][] lowres, float sigma) {
        int H = residual.length, W = residual[0].length;
        int lH = lowres.length, lW = lowres[0].length;

        // Step 1: decode with extrapolation
        float[][] lowresUpEx = bilinearResizeExtrapolated(lowres, H, W);
        float[][] decoded = new float[H][W];
        for (int r = 0; r < H; r++)
            for (int c = 0; c < W; c++)
                decoded[r][c] = residual[r][c] + lowresUpEx[r][c];

        // Step 2: laplacian_encode(decoded, lW, sigma)
        // = downsample to (lH, lW), blur, return blurred as new_lowres
        float[][] downsampled = bilinearResize(decoded, lH, lW);
        float[][] kernelSigma = gaussianKernel1D(sigma);
        float[][] newLowres = separableGaussianBlur(downsampled, kernelSigma);
        return newLowres;
    }

    /** Bilinear resize (align_corners=False, as in PyTorch). */
    public static float[][] bilinearResize(float[][] src, int dstH, int dstW) {
        int srcH = src.length, srcW = src[0].length;
        float[][] dst = new float[dstH][dstW];
        for (int r = 0; r < dstH; r++) {
            float srcR = ((r + 0.5f) * srcH / dstH) - 0.5f;
            int r0 = (int) Math.floor(srcR);
            int r1 = r0 + 1;
            float wr = srcR - r0;
            r0 = Math.max(0, Math.min(srcH - 1, r0));
            r1 = Math.max(0, Math.min(srcH - 1, r1));
            for (int c = 0; c < dstW; c++) {
                float srcC = ((c + 0.5f) * srcW / dstW) - 0.5f;
                int c0 = (int) Math.floor(srcC);
                int c1 = c0 + 1;
                float wc = srcC - c0;
                c0 = Math.max(0, Math.min(srcW - 1, c0));
                c1 = Math.max(0, Math.min(srcW - 1, c1));
                dst[r][c] = (1 - wr) * (1 - wc) * src[r0][c0]
                        + (1 - wr) * wc * src[r0][c1]
                        + wr * (1 - wc) * src[r1][c0]
                        + wr * wc * src[r1][c1];
            }
        }
        return dst;
    }

    /**
     * Rows {@code r0..r0+H-1} and columns {@code c0..c0+W-1} of {@code bilinearResize(src, dstH, dstW)},
     * computed with the same arithmetic (so bit-for-bit the same values) without building the rest.
     */
    public static void bilinearResizeWindow(float[][] src, int dstH, int dstW, int r0, int c0, int H, int W,
                                            float[] out, int outOffset) {
        int srcH = src.length, srcW = src[0].length;
        int[] cc0 = new int[W], cc1 = new int[W];
        float[] wcs = new float[W];
        for (int k = 0; k < W; k++) {
            int c = c0 + k;
            float srcC = ((c + 0.5f) * srcW / dstW) - 0.5f;
            int a = (int) Math.floor(srcC);
            wcs[k] = srcC - a;
            cc0[k] = Math.max(0, Math.min(srcW - 1, a));
            cc1[k] = Math.max(0, Math.min(srcW - 1, a + 1));
        }
        for (int k = 0; k < H; k++) {
            int r = r0 + k;
            float srcR = ((r + 0.5f) * srcH / dstH) - 0.5f;
            int a = (int) Math.floor(srcR);
            float wr = srcR - a;
            float[] row0 = src[Math.max(0, Math.min(srcH - 1, a))];
            float[] row1 = src[Math.max(0, Math.min(srcH - 1, a + 1))];
            int o = outOffset + k * W;
            for (int j = 0; j < W; j++) {
                float wc = wcs[j];
                int x0 = cc0[j], x1 = cc1[j];
                out[o + j] = (1 - wr) * (1 - wc) * row0[x0]
                        + (1 - wr) * wc * row0[x1]
                        + wr * (1 - wc) * row1[x0]
                        + wr * wc * row1[x1];
            }
        }
    }

    /**
     * Bilinear resize with linear extrapolation padding (for laplacian_denoise extrapolate=True).
     * Pads by 1 pixel on each side using linear extrapolation before resizing.
     */
    static float[][] bilinearResizeExtrapolated(float[][] src, int dstH, int dstW) {
        // Pad with linear extrapolation
        int sH = src.length, sW = src[0].length;
        float[][] padded = new float[sH + 2][sW + 2];

        // Copy interior
        for (int r = 0; r < sH; r++)
            for (int c = 0; c < sW; c++)
                padded[r + 1][c + 1] = src[r][c];

        // Extrapolate rows
        for (int c = 1; c <= sW; c++) {
            padded[0][c] = (sH > 1) ? 2 * src[0][c - 1] - src[1][c - 1] : src[0][c - 1];
            padded[sH + 1][c] = (sH > 1) ? 2 * src[sH - 1][c - 1] - src[sH - 2][c - 1] : src[sH - 1][c - 1];
        }
        // Extrapolate cols (on already-padded rows)
        for (int r = 0; r < sH + 2; r++) {
            padded[r][0] = (sW > 1) ? 2 * padded[r][1] - padded[r][2] : padded[r][1];
            padded[r][sW + 1] = (sW > 1) ? 2 * padded[r][sW] - padded[r][sW - 1] : padded[r][sW];
        }

        // Resize padded array: scale by (dstH/sH) in each dim, crop center
        int newH = (int) Math.round(dstH + 2.0 * dstH / sH);
        int newW = (int) Math.round(dstW + 2.0 * dstW / sW);
        float[][] resized = bilinearResize(padded, newH, newW);

        int padH = (int) Math.round((double) dstH / sH);
        int padW = (int) Math.round((double) dstW / sW);
        float[][] cropped = new float[dstH][dstW];
        for (int r = 0; r < dstH; r++)
            for (int c = 0; c < dstW; c++)
                cropped[r][c] = resized[r + padH][c + padW];
        return cropped;
    }

    /** Build 1D Gaussian kernel for separable blur. */
    public static float[][] gaussianKernel1D(float sigma) {
        int ks = ((int) (sigma * 2) / 2) * 2 + 1;  // matches PyTorch gaussian_blur
        float[] k = new float[ks];
        float sum = 0;
        int half = ks / 2;
        for (int i = 0; i < ks; i++) {
            float x = i - half;
            k[i] = (float) Math.exp(-0.5 * x * x / (sigma * sigma));
            sum += k[i];
        }
        for (int i = 0; i < ks; i++) k[i] /= sum;
        return new float[][]{k};
    }

    /** Separable Gaussian blur with reflect padding. */
    public static float[][] separableGaussianBlur(float[][] src, float[][] kernel1D) {
        float[] k = kernel1D[0];
        int ks = k.length;
        int pad = ks / 2;
        int H = src.length, W = src[0].length;

        // Horizontal pass
        float[][] tmp = new float[H][W];
        for (int r = 0; r < H; r++) {
            for (int c = 0; c < W; c++) {
                float sum = 0;
                for (int ki = 0; ki < ks; ki++) {
                    int cc = Math.max(0, Math.min(W - 1, c + ki - pad));
                    sum += src[r][cc] * k[ki];
                }
                tmp[r][c] = sum;
            }
        }

        // Vertical pass
        float[][] result = new float[H][W];
        for (int r = 0; r < H; r++) {
            for (int c = 0; c < W; c++) {
                float sum = 0;
                for (int ki = 0; ki < ks; ki++) {
                    int rr = Math.max(0, Math.min(H - 1, r + ki - pad));
                    sum += tmp[rr][c] * k[ki];
                }
                result[r][c] = sum;
            }
        }
        return result;
    }

    /**
     * Windowed weighted linear regression of T on elevation e to estimate lapse rate.
     * Port of postprocessing.local_baseline_temperature_torch.
     *
     * @param T   2D temperature map (H, W)
     * @param e   2D elevation map (H, W)
     * @param win window size (odd)
     * @param fallbackThreshold minimum land fraction to use regression (else fallback)
     * @return float[2][H - win + 1][W - win + 1]: [0] = T_sea, [1] = beta
     */
    public static float[][][] localBaselineTemperature(float[][] T, float[][] e, int win, float fallbackThreshold) {
        int H = T.length, W = T[0].length;
        int outH = H - win + 1, outW = W - win + 1;
        float[][][] result = new float[2][outH][outW];

        float fallbackBeta = -0.0065f;
        float betaMin = -0.012f, betaMax = 0.0f;
        float eps = 1e-6f;

        // Summed-area tables of the five per-cell terms (3.16.12): each window sum is four reads
        // instead of win*win. The per-cell products are the same float products as before and the
        // sums are still doubles, so results match the direct sums to within double rounding.
        int sw = W + 1;
        double[] sT = new double[(H + 1) * sw], sE = new double[(H + 1) * sw], sE2 = new double[(H + 1) * sw];
        double[] sET = new double[(H + 1) * sw], sW = new double[(H + 1) * sw];
        for (int r = 0; r < H; r++) {
            double rowT = 0, rowE = 0, rowE2 = 0, rowET = 0, rowW = 0;
            for (int c = 0; c < W; c++) {
                float ev = e[r][c], tv = T[r][c];
                float land = (ev > 0) ? 1.0f : 0.0f;
                rowT += tv * land;
                rowE += ev * land;
                rowE2 += ev * ev * land;
                rowET += ev * tv * land;
                rowW += land;
                int i = (r + 1) * sw + (c + 1), up = r * sw + (c + 1);
                sT[i] = sT[up] + rowT;
                sE[i] = sE[up] + rowE;
                sE2[i] = sE2[up] + rowE2;
                sET[i] = sET[up] + rowET;
                sW[i] = sW[up] + rowW;
            }
        }

        int n = win * win;
        int pad = (win - 1) / 2;
        for (int r = 0; r < outH; r++) {
            for (int c = 0; c < outW; c++) {
                int a = r * sw + c, b = r * sw + c + win, d = (r + win) * sw + c, f = (r + win) * sw + c + win;
                double sumW = sW[f] - sW[b] - sW[d] + sW[a];
                double muT = sT[f] - sT[b] - sT[d] + sT[a];
                double muE = sE[f] - sE[b] - sE[d] + sE[a];
                double muE2 = sE2[f] - sE2[b] - sE2[d] + sE2[a];
                double muET = sET[f] - sET[b] - sET[d] + sET[a];
                double den = sumW + eps;
                muT /= den; muE /= den; muE2 /= den; muET /= den;
                double varE = muE2 - muE * muE;
                double covET = muET - muE * muT;
                double beta = (varE < 1.0 || sumW < fallbackThreshold * n) ? fallbackBeta : (covET / (varE + eps));
                beta = Math.max(betaMin, Math.min(betaMax, beta));

                float Tc = T[r + pad][c + pad];
                float ec = e[r + pad][c + pad];
                result[0][r][c] = (float) (Tc - beta * ec);
                result[1][r][c] = (float) beta;
            }
        }
        return result;
    }
}
