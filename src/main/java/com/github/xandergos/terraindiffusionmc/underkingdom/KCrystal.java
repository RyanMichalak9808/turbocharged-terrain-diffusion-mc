package com.github.xandergos.terraindiffusionmc.underkingdom;

/** Glowing crystals that grow down out of a cavern roof: clear shards with light in their hearts, on a crust of pale rock. */
final class KCrystal {
    private static final String[][] KINDS = {
            // shell, darker facets, heart
            {"light_blue_stained_glass", "blue_ice", "sea_lantern"},
            {"purple_stained_glass", "amethyst_block", "pearlescent_froglight[axis=y]"},
            {"white_stained_glass", "calcite", "sea_lantern"},
            {"magenta_stained_glass", "amethyst_block", "pearlescent_froglight[axis=y]"}};

    private KCrystal() {
    }

    /** Position noise in 0..1. */
    interface Rnd {
        float at(int a, int b);
    }

    /** Highest air block of a roof column, or {@code Integer.MIN_VALUE} where nothing may hang. */
    interface Roof {
        int at(int x, int z);
    }

    /**
     * A cluster round (x, z): one long shard and a few shorter ones that lean away from it.
     *
     * @param longest length of the long shard in blocks
     * @param reach   nothing is placed farther than this from the middle
     */
    static void cluster(KCanvas c, Roof roof, int x, int z, int longest, int reach, Rnd rnd) {
        String[] kind = KINDS[(int) (rnd.at(0, 0) * 3.999)];
        int n = 4 + (int) (rnd.at(0, 1) * 3);
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / (n - 1) + rnd.at(i, 2), out = i == 0 ? 0 : 2.2 + 1.2 * rnd.at(i, 3);
            int len = i == 0 ? longest : 3 + (int) (longest * (0.25 + 0.35 * rnd.at(i, 4)));
            shard(c, roof, x, z, x + Math.cos(a) * out, z + Math.sin(a) * out, i == 0 ? 0 : Math.cos(a) * 0.22, i == 0 ? 0 : Math.sin(a) * 0.22, len, i == 0 ? 1.9 : 1.2, reach, kind, rnd, i);
        }
    }

    private static void shard(KCanvas c, Roof roof, int cx, int cz, double x, double z, double leanX, double leanZ, int len, double r, int reach, String[] kind, Rnd rnd, int id) {
        int top = roof.at((int) Math.round(x), (int) Math.round(z));
        if (top == Integer.MIN_VALUE) return;
        // the crust it grows from follows the roof, column by column
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
            int px = (int) Math.round(x) + a, pz = (int) Math.round(z) + b, t = roof.at(px, pz);
            if (Math.hypot(a, b) > r + 0.7 || Math.abs(px - cx) > reach || Math.abs(pz - cz) > reach || t == Integer.MIN_VALUE || c.solid(px, t, pz)) continue;
            c.up(px, t, pz, rnd.at(a * 7 + b, 20 + id) < 0.5 ? "calcite" : "smooth_basalt");
        }
        for (int k = 1; k <= len; k++) {
            double w = r * (1 - k / (len + 1.0)) + 0.35;
            double mx = x + leanX * k, mz = z + leanZ * k;
            int hx = (int) Math.round(mx), hz = (int) Math.round(mz);
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                int px = hx + a, pz = hz + b;
                boolean heart = a == 0 && b == 0;
                if (!heart && Math.hypot(px - mx, pz - mz) > w || Math.abs(px - cx) > reach || Math.abs(pz - cz) > reach || c.solid(px, top - k, pz)) continue;
                c.set(px, top - k, pz, heart ? k > len - 2 ? kind[0] : kind[2] : k <= len / 3 && rnd.at(a * 5 + b, 40 + id) < 0.4 ? kind[1] : kind[0]);
            }
        }
    }
}
