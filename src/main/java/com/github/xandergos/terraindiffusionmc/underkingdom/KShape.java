package com.github.xandergos.terraindiffusionmc.underkingdom;

/** Geometry helpers over a {@link KCanvas}. */
final class KShape {
    private KShape() {
    }

    static void box(KCanvas c, int x0, int y0, int z0, int x1, int y1, int z1, String mat) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) c.set(x, y, z, mat);
    }

    static void boxSoft(KCanvas c, int x0, int y0, int z0, int x1, int y1, int z1, String mat) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) c.soft(x, y, z, mat);
    }

    static void clear(KCanvas c, int x0, int y0, int z0, int x1, int y1, int z1) {
        box(c, x0, y0, z0, x1, y1, z1, "minecraft:air");
    }

    /** Octagon "radius": the apothem of the regular octagon through the point (axis-aligned cardinal facets). */
    static double oct(double u, double v) {
        double au = Math.abs(u), av = Math.abs(v);
        return Math.max(Math.max(au, av), (au + av) * 0.70710678);
    }

    /** Square cross-section line, radius rad (0 = one block). */
    static void line(KCanvas c, double x0, double y0, double z0, double x1, double y1, double z1, String mat, int rad) {
        double len = Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0)));
        int n = (int) Math.ceil(len * 1.5) + 1;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            int x = (int) Math.round(x0 + (x1 - x0) * t), y = (int) Math.round(y0 + (y1 - y0) * t), z = (int) Math.round(z0 + (z1 - z0) * t);
            for (int a = -rad; a <= rad; a++)
                for (int b = -rad; b <= rad; b++)
                    for (int d = -rad; d <= rad; d++) c.set(x + a, y + d, z + b, mat);
        }
    }

    /** Stable pseudo-random value in [0, 1) for a position and a salt. */
    static float hash(int x, int y, int z, int salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L) ^ (salt * 0x27D4EB2F165667C5L);
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return ((h >>> 11) & 0xFFFFFFL) / (float) 0x1000000;
    }
}
