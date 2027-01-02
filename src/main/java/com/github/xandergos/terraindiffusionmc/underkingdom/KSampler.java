package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.function.IntBinaryOperator;

/**
 * Measures a cavern for the Underkingdom from the underlands cave field: finds the best chamber near a start point
 * (tall, wide, with solid roof above it), then samples its floor, ceiling and walls. Pure computation over a
 * {@link Field}, so the same code runs on the background site worker and in the offline preview.
 */
public final class KSampler {
    private KSampler() {
    }

    /** Cave field: {@code out[i] < 0} means air at ({@code x[i]}, {@code y[i]}, {@code z[i]}) under surface {@code surf[i]}. */
    public interface Field {
        void cave(int n, int[] x, float[] y, int[] z, float[] surf, float[] out);
    }

    // ---- thresholds (spec: 58 high, 72x72, 18 of roof) ----
    public static final int MIN_HEIGHT = 58;
    public static final int MIN_RADIUS = 36;
    public static final int MIN_ROOF = 18;
    /** The city may reach this far from the structure start (chunk reach limit is 8 chunks = 128). */
    public static final int MAX_RADIUS = 88;
    public static final int MAX_SHIFT = 24;

    private static final int COARSE = 8;
    private static final int CH = 4;

    record Spot(int cx, int cz, int f, int r0, int ceilMed) {
    }

    /** Cheap existence test for /locate: the chamber centre and level ({cx, cz, f, r0}), or null. */
    public static int[] locate(Field field, IntBinaryOperator surface, int sx, int sz, int layoutFloor, int layoutTop) {
        Spot s = coarse(field, surface, sx, sz, layoutFloor, layoutTop);
        return s == null ? null : new int[]{s.cx(), s.cz(), s.f(), s.r0()};
    }

    /** Finds a chamber near (sx, sz) and measures it, or returns null. */
    public static KModel find(Field field, IntBinaryOperator surface, int sx, int sz, int layoutFloor, int layoutTop) {
        Spot s = coarse(field, surface, sx, sz, layoutFloor, layoutTop);
        return s == null ? null : fine(field, surface, s, layoutTop);
    }

    // ---- a hall of its own on the lower cave level ----

    /** How many of the places in the grid that could hold a hall do, by world scale from 3 up. */
    private static final double[] SHARE = {0.34, 0.62, 0.76, 0.86};
    /** Part of the samples before the gate that has to be open cave, and the land a hall needs over its plaza. */
    private static final double OPEN = 0.5;
    private static final int COVER = 150;

    /**
     * Where a kingdom digs its hall on the lower cave level: {cx, cz, f, r0, gate, descent}, or null. The hall itself needs no
     * cave, only a good way out of its gate: a cave at the foot of the road, not too far down.
     */
    static int[] site(Field field, int sx, int sz, int scale, int minY) {
        if (KShape.hash(sx, 0, sz, 7331) >= SHARE[Math.max(0, Math.min(SHARE.length - 1, scale - 3))]) return null;
        int f = GPlan.lowPlaza(minY), lowest = Math.min(GPlan.MAX_DESCENT, f - (minY + 7 + 14)), steps = lowest / 2 + 1, high = 12;
        int[] far = {222, 232, 242, 252, 264, 278, 294}, side = {-20, -10, 0, 10, 20};
        int n = 3 * far.length * side.length * (steps + high / 2), k = 0;
        int[] px = new int[n], pz = new int[n];
        float[] py = new float[n], ps = new float[n], res = new float[n];
        for (int d = 0; d < 3; d++) for (int a : far) for (int s : side) for (int h = 0; h < steps + high / 2; h++) {
            px[k] = sx + GPlan.DX[d] * (480 + a) + GPlan.DX[d + 1] * s;
            pz[k] = sz + GPlan.DZ[d] * (480 + a) + GPlan.DZ[d + 1] * s;
            py[k] = f - lowest + 2 * h + 1;
            ps[k++] = 63;
        }
        field.cave(n, px, py, pz, ps, res);
        int per = far.length * side.length, run = steps + high / 2, best = -1, drop = 0;
        double most = OPEN;
        for (int d = 0; d < 3; d++) for (int down = 0; down <= lowest; down += 2) {
            // a cave to step into: open from the road up, with ground not far under it
            int open = 0, ground = 0;
            for (int c = 0; c < per; c++) {
                int base = (d * per + c) * run + (lowest - down) / 2;
                boolean clear = true;
                for (int h = 0; h < high / 2; h++) clear &= res[base + h] < 0f;
                if (!clear) continue;
                open++;
                for (int h = 1; h <= 4 && base - h >= (d * per + c) * run; h++) if (res[base - h] >= 0f) {
                    ground++;
                    break;
                }
            }
            double score = (0.45 * open + 0.55 * ground) / per - 0.002 * down;
            if (score > most) {
                most = score;
                best = d;
                drop = down;
            }
        }
        if (best < 0) return null;
        return new int[]{sx, sz, f, 66 + (int) (19 * KShape.hash(sx, 1, sz, 7331)), best, drop};
    }

    /** Whether there is land enough over the middle of a hall. Asked last: nothing takes longer than the height of land nobody has seen. */
    static boolean covered(IntBinaryOperator surface, int[] s) {
        for (int k = 0; k < 5; k++) {
            int x = s[0] + (k == 0 ? 0 : GPlan.DX[k - 1] * 70), z = s[1] + (k == 0 ? 0 : GPlan.DZ[k - 1] * 70);
            if (surface.applyAsInt(x, z) < s[2] + COVER) return false;
        }
        return true;
    }

    /** The model of such a hall: level ground from wall to wall, solid rock below. */
    static KModel hall(Field field, IntBinaryOperator surface, int sx, int sz, int scale, int minY) {
        int[] s = site(field, sx, sz, scale, minY);
        if (s == null || !covered(surface, s)) return null;
        int r = s[3];
        KModel m = KModel.blank(s[0], s[1], s[2], Math.max(56, Math.min(108, (r + 20) & ~1)));
        m.r0 = r;
        m.gate = s[4];
        m.hall = 1 + s[5];
        Arrays.fill(m.ray, r);
        Arrays.fill(m.thick, 40);
        KDome.open(m, surface);
        return m;
    }

    private static boolean[] air(Field field, int[] xs, int[] zs, int[] sur, int cols, int levels, int y0, int ystep) {
        int n = cols * levels;
        boolean[] out = new boolean[n];
        int batch = 32768;
        int[] px = new int[batch], pz = new int[batch];
        float[] py = new float[batch], ps = new float[batch], res = new float[batch];
        int m = 0, start = 0;
        for (int c = 0; c < cols; c++) {
            for (int l = 0; l < levels; l++) {
                px[m] = xs[c];
                pz[m] = zs[c];
                py[m] = y0 + l * ystep;
                ps[m] = sur[c];
                if (++m == batch) {
                    field.cave(m, px, py, pz, ps, res);
                    for (int i = 0; i < m; i++) out[start + i] = res[i] < 0f;
                    start += m;
                    m = 0;
                }
            }
        }
        if (m > 0) {
            field.cave(m, px, py, pz, ps, res);
            for (int i = 0; i < m; i++) out[start + i] = res[i] < 0f;
        }
        return out;
    }

    static Spot coarse(Field field, IntBinaryOperator surface, int sx, int sz, int layoutFloor, int layoutTop) {
        int span = MAX_SHIFT + MAX_RADIUS + COARSE;
        int cells = 2 * (span / COARSE) + 1;
        int[] xs = new int[cells * cells], zs = new int[cells * cells], sur = new int[cells * cells];
        int mid = cells / 2;
        for (int j = 0; j < cells; j++) {
            for (int i = 0; i < cells; i++) {
                int c = j * cells + i;
                xs[c] = sx + (i - mid) * COARSE;
                zs[c] = sz + (j - mid) * COARSE;
                sur[c] = surface.applyAsInt(xs[c], zs[c]);
            }
        }
        int y0 = layoutFloor, levels = (layoutTop + 12 - y0) / CH + 1;
        boolean[] air = air(field, xs, zs, sur, cells * cells, levels, y0, CH);
        int[] run = new int[air.length];
        for (int c = 0; c < cells * cells; c++) {
            int r = 0;
            for (int l = levels - 1; l >= 0; l--) {
                int i = c * levels + l;
                r = air[i] ? r + 1 : 0;
                run[i] = r;
            }
        }
        int need = (MIN_HEIGHT + CH - 1) / CH;
        Spot best = null;
        double bestScore = -1e9;
        int shiftCells = MAX_SHIFT / COARSE;
        for (int dj = -shiftCells; dj <= shiftCells; dj++) {
            for (int di = -shiftCells; di <= shiftCells; di++) {
                int cc = (mid + dj) * cells + mid + di;
                for (int l = 0; l < levels; l++) {
                    if (run[cc * levels + l] < need || (l > 0 && air[cc * levels + l - 1])) continue;
                    int radius = coverage(run, sur, cells, levels, mid + di, mid + dj, l, need, y0);
                    if (radius < MIN_RADIUS) continue;
                    double score = radius + 0.15 * Math.min(run[cc * levels + l] * CH, 110) - 0.25 * Math.hypot(di, dj) * COARSE
                            // room for the forge and the dungeon below the plaza
                            - 2.0 * Math.max(0, GPlan.LOWER_DEPTH - ((l - 1) * CH + com.github.xandergos.terraindiffusionmc.underlands.UnderlandsLayout.FLOOR_BUFFER));
                    if (score > bestScore) {
                        bestScore = score;
                        best = new Spot(xs[cc], zs[cc], y0 + (l - 1) * CH, radius, run[cc * levels + l] * CH);
                    }
                }
            }
        }
        return best;
    }

    /** Largest radius (multiple of 8) around a cell where 90% of cells have air over the slab and the roof is thick enough. */
    private static int coverage(int[] run, int[] sur, int cells, int levels, int ci, int cj, int l, int need, int y0) {
        int best = 0;
        for (int r = 16; r <= MAX_RADIUS; r += COARSE) {
            int rc = r / COARSE, total = 0, ok = 0, roofBad = 0;
            for (int dj = -rc; dj <= rc; dj++) {
                for (int di = -rc; di <= rc; di++) {
                    if (di * di + dj * dj > rc * rc) continue;
                    int ii = ci + di, jj = cj + dj;
                    if (ii < 0 || jj < 0 || ii >= cells || jj >= cells) return best;
                    total++;
                    int c = jj * cells + ii;
                    int rn = run[c * levels + l];
                    if (rn >= need) {
                        ok++;
                        if (sur[c] - (y0 + (l + rn) * CH) < MIN_ROOF) roofBad++;
                    }
                }
            }
            if (ok < 0.9 * total || roofBad > 0.04 * total) break;
            best = r;
        }
        return best;
    }

    static KModel fine(Field field, IntBinaryOperator surface, Spot s, int layoutTop) {
        int half = Math.max(56, Math.min(108, (Math.max(KDome.KEEP, s.r0) + 20) & ~1));
        int cells = half;  // one cell per 2 blocks
        int y0 = s.f - 32, ymax = layoutTop + 10;
        int levels = (ymax - y0) / 2 + 1;
        int[] xs = new int[cells * cells], zs = new int[cells * cells], sur = new int[cells * cells];
        for (int j = 0; j < cells; j++) {
            for (int i = 0; i < cells; i++) {
                int c = j * cells + i;
                xs[c] = s.cx - half + 2 * i + 1;
                zs[c] = s.cz - half + 2 * j + 1;
                sur[c] = surface.applyAsInt(xs[c], zs[c]);
            }
        }
        boolean[] air = air(field, xs, zs, sur, cells * cells, levels, y0, 2);
        KModel m = KModel.blank(s.cx, s.cz, s.f, half);
        int refLo = s.f + 6, refHi = s.f + MIN_HEIGHT;
        int[] ceils = new int[cells * cells];
        int nCeil = 0;
        for (int c = 0; c < cells * cells; c++) {
            int bestOverlap = 19, bf = 0, bc = 0, bu = 0;
            boolean found = false;
            int l = 0;
            while (l < levels) {
                if (!air[c * levels + l]) {
                    l++;
                    continue;
                }
                int a = l;
                while (l < levels && air[c * levels + l]) l++;
                int bottom = y0 + a * 2, top = y0 + (l - 1) * 2;  // first and last air sample
                int ov = Math.min(top, refHi) - Math.max(bottom, refLo);
                if (ov > bestOverlap) {
                    bestOverlap = ov;
                    bf = bottom - 1;
                    bc = l >= levels ? ymax + 1 : top + 1;
                    bu = a;
                    found = true;
                }
            }
            if (found) {
                m.floor[c] = (byte) Math.max(-100, Math.min(120, bf - s.f));
                m.ceil[c] = (byte) Math.max(-100, Math.min(127, bc - s.f));
                if (m.floor[c] == KModel.CLOSED) m.floor[c] = -127;
                // solid below: walk down from the run's start to the next air sample
                int k = bu - 1, solid = 0;
                while (k >= 0 && !air[c * levels + k] && solid < 30) {
                    k--;
                    solid += 2;
                }
                m.under[c] = (byte) (k < 0 ? 30 : Math.min(30, solid));
            }
        }
        // ceiling statistics inside the covered radius
        int[] tmp = new int[cells * cells];
        for (int j = 0; j < cells; j++) {
            for (int i = 0; i < cells; i++) {
                int c = j * cells + i;
                int dx = 2 * i + 1 - half, dz = 2 * j + 1 - half;
                if (m.floor[c] != KModel.CLOSED && dx * dx + dz * dz <= s.r0 * s.r0) tmp[nCeil++] = m.ceil[c];
            }
        }
        Arrays.sort(tmp, 0, nCeil);
        // vertical budget: centre roof and the 10th percentile over the city ring (0.5..1 of r0)
        int[] ring = new int[cells * cells];
        int nRing = 0;
        for (int j = 0; j < cells; j++) {
            for (int i = 0; i < cells; i++) {
                int c = j * cells + i;
                double dd = Math.hypot(2 * i + 1 - half, 2 * j + 1 - half);
                if (m.floor[c] != KModel.CLOSED && dd <= s.r0 - 2) ring[nRing++] = m.ceil[c];
            }
        }
        Arrays.sort(ring, 0, nRing);
        m.ceilLow = nRing == 0 ? MIN_HEIGHT : ring[nRing / 10];
        int cc = (half / 2) * cells + half / 2;
        m.ceilCentre = m.floor[Math.min(cc, cells * cells - 1)] == KModel.CLOSED ? m.ceilMed : m.ceil[Math.min(cc, cells * cells - 1)];
        m.r0 = s.r0;
        m.ceilMin = nCeil == 0 ? MIN_HEIGHT : tmp[0];
        m.ceilMed = nCeil == 0 ? MIN_HEIGHT : tmp[nCeil / 2];
        scanRays(field, surface, m);
        findPillar(m);
        m.gate = gateSide(field, m, surface.applyAsInt(m.cx, m.cz));
        KDome.open(m, surface);
        return m;
    }

    /** The side (north, east or south; the west side has the way to the forge) with the most open cave where the great gate would open. */
    private static int gateSide(Field field, KModel m, int surface) {
        int[] far = {510, 526, 542, 560, 580, 600, 625, 650}, up = {3, 8, 14}, side = {-24, 0, 24};
        int n = 3 * far.length * up.length * side.length, k = 0;
        int[] px = new int[n], pz = new int[n];
        float[] py = new float[n], ps = new float[n], res = new float[n];
        for (int d = 0; d < 3; d++) for (int f : far) for (int h : up) for (int s : side) {
            px[k] = m.cx + GPlan.DX[d] * f + GPlan.DX[d + 1] * s;
            pz[k] = m.cz + GPlan.DZ[d] * f + GPlan.DZ[d + 1] * s;
            py[k] = m.f + h;
            ps[k++] = surface;
        }
        field.cave(n, px, py, pz, ps, res);
        int best = 0, most = -1;
        for (int d = 0; d < 3; d++) {
            int open = 0;
            for (int i = d * n / 3; i < (d + 1) * n / 3; i++) if (res[i] < 0f) open++;
            if (open > most) {
                most = open;
                best = d;
            }
        }
        return best;
    }

    /** 16 rays at three heights for wall distance, 48 sectors at mid height for the rock thickness behind the wall. */
    private static void scanRays(Field field, IntBinaryOperator surface, KModel m) {
        int steps = 70;  // 2 blocks each: 140 blocks
        int[] hs = {12, 28, 44};
        for (int pass = 0; pass < 2; pass++) {
            int rays = pass == 0 ? KModel.RAYS : KModel.SECTORS;
            int heights = pass == 0 ? 3 : 1;
            int n = rays * heights * steps;
            int[] px = new int[n], pz = new int[n];
            float[] py = new float[n], ps = new float[n], res = new float[n];
            int k = 0;
            for (int r = 0; r < rays; r++) {
                double a = (r + 0.0) * 2 * Math.PI / rays;
                for (int h = 0; h < heights; h++) {
                    int yy = m.f + (pass == 0 ? hs[h] : 28);
                    for (int st = 0; st < steps; st++, k++) {
                        px[k] = (int) Math.round(m.cx + Math.cos(a) * (2 + st * 2));
                        pz[k] = (int) Math.round(m.cz + Math.sin(a) * (2 + st * 2));
                        py[k] = yy;
                        ps[k] = surface.applyAsInt(px[k], pz[k]);
                    }
                }
            }
            field.cave(n, px, py, pz, ps, res);
            k = 0;
            for (int r = 0; r < rays; r++) {
                for (int h = 0; h < heights; h++) {
                    int base = k;
                    k += steps;
                    int st = 0;
                    // a pillar at the centre: skip the solid start
                    while (st < steps && res[base + st] >= 0f) st++;
                    int hit = st;
                    while (hit < steps && res[base + hit] < 0f) hit++;
                    int dist = hit * 2;
                    if (pass == 0) {
                        m.ray[r * KModel.LEVELS + h] = dist;
                    } else {
                        int t = hit;
                        while (t < steps && res[base + t] >= 0f) t++;
                        m.thick[r] = Math.min(40, (t - hit) * 2);
                    }
                }
            }
        }
    }

    /** A rock column near the centre that is enclosed by cavern air on all sides (stalagmite met stalactite). */
    private static void findPillar(KModel m) {
        int cells = m.half;
        boolean[] seen = new boolean[cells * cells];
        double bestD = 1e9;
        for (int c0 = 0; c0 < cells * cells; c0++) {
            if (seen[c0] || m.floor[c0] != KModel.CLOSED) continue;
            int i0 = c0 % cells, j0 = c0 / cells;
            double dx0 = 2 * i0 + 1 - m.half, dz0 = 2 * j0 + 1 - m.half;
            if (dx0 * dx0 + dz0 * dz0 > 34 * 34) continue;
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(c0);
            seen[c0] = true;
            int size = 0;
            long sx = 0, sz = 0;
            boolean escapes = false;
            while (!q.isEmpty()) {
                int c = q.poll();
                int i = c % cells, j = c / cells;
                size++;
                sx += 2 * i + 1;
                sz += 2 * j + 1;
                double dx = 2 * i + 1 - m.half, dz = 2 * j + 1 - m.half;
                if (dx * dx + dz * dz > 40 * 40) escapes = true;
                for (int d = 0; d < 4; d++) {
                    int ni = i + (d == 0 ? 1 : d == 1 ? -1 : 0), nj = j + (d == 2 ? 1 : d == 3 ? -1 : 0);
                    if (ni < 0 || nj < 0 || ni >= cells || nj >= cells) {
                        escapes = true;
                        continue;
                    }
                    int nc = nj * cells + ni;
                    if (m.floor[nc] == KModel.CLOSED && !seen[nc]) {
                        seen[nc] = true;
                        q.add(nc);
                    }
                }
            }
            if (escapes || size < 4 || size > 500) continue;
            double mx = sx / (double) size - m.half, mz = sz / (double) size - m.half;
            double d = Math.hypot(mx, mz);
            if (d < bestD && d <= 26) {
                bestD = d;
                m.pillarX = m.cx - m.half + (int) Math.round(sx / (double) size);
                m.pillarZ = m.cz - m.half + (int) Math.round(sz / (double) size);
                m.pillarR = (int) Math.round(Math.sqrt(size * 4 / Math.PI));
            }
        }
    }
}
