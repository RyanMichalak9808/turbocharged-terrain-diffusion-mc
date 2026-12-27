package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The hollow over the middle of a kingdom. Miners cut it to make room for the keep and never got it even: it leans to one
 * side, some faces are cut in half-finished terraces, others are raw overhangs, and it runs into the lower roof around it
 * without an edge. Depends only on the kingdom's centre and gate side, so the city and its grounds agree on it.
 */
final class KDome {
    /** The keep is at least this wide (radius of the open floor it is planned for). */
    static final int KEEP = 62;
    /** Highest the hollow goes above the plaza. */
    static final int TOP = 122;

    private KDome() {
    }

    private static double n2(double x, double z, int s, int salt) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        double fx = x - xi, fz = z - zi;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = KShape.hash(xi, s, zi, salt), b = KShape.hash(xi + 1, s, zi, salt), c = KShape.hash(xi, s, zi + 1, salt), d = KShape.hash(xi + 1, s, zi + 1, salt);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    /** Roof height above the plaza at a point, given the height the roof would have without the hollow. */
    static double raise(int cx, int cz, int gate, int x, int z, double roof) {
        int r = gate + 1 & 3, salt = cx * 31 + cz;
        double u = (x - cx) * GPlan.DX[r] + (z - cz) * GPlan.DZ[r], v = (x - cx) * GPlan.DX[gate] + (z - cz) * GPlan.DZ[gate];
        double wu = u - 62 + 44 * (n2(x / 47.0, z / 47.0, 201, salt) - 0.5), wv = v - 6 + 44 * (n2(x / 47.0, z / 47.0, 202, salt) - 0.5);
        double t = Math.hypot(wu / 1.18, wv) / (176 + 50 * (n2(x / 90.0, z / 90.0, 203, salt) - 0.5));
        // more room still where the world tree stands
        double g = Math.hypot(u - GGardens.U, v - GGardens.V) / (66 + 16 * (n2(x / 30.0, z / 30.0, 209, salt) - 0.5)), tree = g >= 1 ? 0 : 34 * (1 - g * g) + 7 * (n2(x / 9.0, z / 9.0, 210, salt) - 0.5) * Math.min(1, (1 - g) * 5);
        if (t >= 1) return roof + Math.max(0, tree);
        double k = 1 - t * t, lift = 50 * k * (0.55 + 0.45 * k) * Math.min(1, (1 - t) * 4);
        double raw = lift + 13 * (n2(x / 15.0, z / 15.0, 204, salt) - 0.5) * Math.min(1, lift / 14) + 5 * (n2(x / 5.0, z / 5.0, 205, salt) - 0.5) * Math.min(1, lift / 10);
        // terraces where the cutting was begun, raw rock where it was given up
        double cut = n2(x / 33.0, z / 33.0, 206, salt);
        if (cut > 0.52) {
            double step = 6, s = lift + 3 * (n2(x / 21.0, z / 21.0, 207, salt) - 0.5), f = s / step - Math.floor(s / step);
            double terrace = (Math.floor(s / step) + Math.max(0, (f - 0.72) / 0.28)) * step, w = Math.min(1, (cut - 0.52) / 0.06);
            raw = raw * (1 - w) + terrace * w;
        }
        return Math.min(TOP + Math.max(0, tree), Math.max(roof, roof + Math.max(0, Math.max(raw, tree) + Math.min(raw, tree) * 0.35)));
    }

    /** The roof without the hollow, for the city, which has no plan of its grounds at hand. */
    static double plain(int cx, int cz, int x, int z) {
        int salt = cx * 31 + cz;
        return GPlan.ROOF + 16 * (n2(x / 55.0, z / 55.0, 208, salt) - 0.5);
    }

    /**
     * Opens the measured cavern to the size the keep needs: level ground where rock stood in the way, and the hollow above it.
     * A rock column the palace is built around stays.
     */
    static void open(KModel m, java.util.function.IntBinaryOperator surface) {
        int cells = m.half, keep = Math.max(KEEP, m.r0) + 2;
        boolean spire = m.pillarR > 0 && Math.hypot(m.pillarX - m.cx, m.pillarZ - m.cz) <= 12;
        m.r0 = Math.max(KEEP, m.r0);
        int[] ceils = new int[cells * cells], ring = new int[cells * cells];
        int n = 0;
        for (int j = 0; j < cells; j++) for (int i = 0; i < cells; i++) {
            int x = m.cx - m.half + 2 * i + 1, z = m.cz - m.half + 2 * j + 1, c = j * cells + i;
            double d = Math.hypot(x - m.cx, z - m.cz);
            if (d > keep) continue;
            if (spire && m.floor[c] == KModel.CLOSED && Math.hypot(x - m.pillarX, z - m.pillarZ) <= m.pillarR + 3) continue;
            boolean was = m.floor[c] != KModel.CLOSED;
            int roof = (int) Math.floor(Math.min(raise(m.cx, m.cz, m.gate, x, z, plain(m.cx, m.cz, x, z)), surface.applyAsInt(x, z) - 18 - m.f));
            m.under[c] = was && m.floor[c] <= 0 ? m.under[c] : (byte) Math.min(30, (was ? m.under[c] : 24) + Math.max(0, was ? m.floor[c] : 0));
            m.floor[c] = was ? (byte) Math.min(0, m.floor[c]) : 0;
            m.ceil[c] = (byte) Math.max(40, Math.min(TOP + 4, Math.max(was ? m.ceil[c] : 0, roof + 1)));
            ceils[n++] = m.ceil[c];
        }
        if (n == 0) return;
        java.util.Arrays.sort(ceils, 0, n);
        m.ceilMin = ceils[0];
        m.ceilMed = ceils[n / 2];
        m.ceilLow = ceils[n / 10];
        int cc = (m.half / 2) * cells + m.half / 2;
        m.ceilCentre = m.floor[cc] == KModel.CLOSED ? m.ceilMed : m.ceil[cc];
    }
}
