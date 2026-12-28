package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.List;

/** What stands on the open land between the buildings, and most of its light: glowing crystals, rock the masons left standing, lamp posts along the lanes. */
final class GWilds {
    private GWilds() {
    }

    static void layout(GPlan p) {
        int n = 19, k = p.Rw / n + 1;
        for (int gu = -k; gu <= k; gu++) for (int gv = -k; gv <= k; gv++) {
            float r = p.h(gu, 0, gv, 101), s = p.h(gu, 1, gv, 101), t = p.h(gu, 2, gv, 101);
            int u = gu * n + (int) (s * 9) - 4, v = gv * n + (int) (t * 9) - 4;
            if (Math.hypot(u, v) > p.Rw || !p.wild(u, v, 7)) continue;
            int seed = gu * 97 + gv;
            java.util.function.Consumer<GCanvas> build = r < 0.3 ? c -> crystal(c, seed) : r < 0.72 ? c -> outcrop(c, seed) : c -> blocks(c, seed);
            p.add(GPart.local(p, "wilds", u, v, 0, 7, 7, false, build));
        }
        // small crystals sprout wherever the ground is open, so that nobody crosses it in the dark
        int m = 12, q = p.Rw / m + 1;
        for (int gu = -q; gu <= q; gu++) for (int gv = -q; gv <= q; gv++) {
            int u = gu * m + (int) (p.h(gu, 3, gv, 101) * 7) - 3, v = gv * m + (int) (p.h(gu, 4, gv, 101) * 7) - 3;
            if (Math.hypot(u, v) < p.Rw && p.bare(u, v)) p.add(GPart.local(p, "sprout", u, v, 0, 1, 1, false, GWilds::sprout));
        }
        List<int[]> lamps = new ArrayList<>();
        p.lamps((u, v, to) -> lamps.add(new int[]{u, v, to}));
        for (int[] l : lamps) p.add(GPart.local(p, "lamp", l[0], l[1], l[2], 2, 2, false, GWilds::streetLamp));
    }

    /** A street lamp: a post at the edge of a lane with one lantern on an arm over the lane and one that lights the land behind it. */
    private static void streetLamp(GCanvas c) {
        int g = c.ground(0, 0);
        for (int y = 1; y <= 5; y++) if (c.full(0, g + y, 0)) return;
        c.b(0, g, 0, "polished_blackstone");
        c.b(0, g + 1, 0, "polished_blackstone_brick_wall");
        for (int y = 2; y <= 4; y++) c.b(0, g + y, 0, "dark_oak_fence");
        c.b(0, g + 5, 0, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        for (int s = 2; s >= -1; s--) {
            if (s == 0 || c.full(0, g + 5, s)) continue;
            c.b(0, g + 5, s, "dark_oak_fence");
            if (s != 1 && !c.full(0, g + 4, s)) c.lamp(0, g + 4, s, false, true);
        }
    }

    /** A knee-high glowing crystal with a splinter or two beside it. */
    private static void sprout(GCanvas c) {
        int g = c.ground(0, 0), kind = (int) (c.rnd(0, 0, 0, 107) * 2.999);
        if (!c.full(0, g, 0) || c.full(0, g + 1, 0) || c.full(0, g + 3, 0)) return;
        String glass = kind == 0 ? "light_blue_stained_glass" : kind == 1 ? "purple_stained_glass" : "white_stained_glass";
        c.b(0, g, 0, "calcite");
        c.b(0, g + 1, 0, kind == 1 ? "pearlescent_froglight[axis=y]" : "sea_lantern");
        for (int y = 2; y <= 2 + (int) (c.rnd(0, 1, 0, 107) * 2); y++) c.s(0, g + y, 0, glass);
        for (int d = 0; d < 4; d++) {
            int u = GPlan.DX[d], v = GPlan.DZ[d], h = c.ground(u, v);
            if (h != g || c.rnd(u, 2, v, 107) > 0.4) continue;
            c.s(u, g + 1, v, kind == 1 ? "amethyst_cluster[facing=up]" : glass);
        }
    }

    /** A cluster of glowing crystals that broke through the rock: a few tall ones round a lit heart, splinters at their feet. */
    private static void crystal(GCanvas c, int seed) {
        int g = c.ground(0, 0), kind = Math.floorMod(seed, 3);
        String glass = kind == 0 ? "light_blue_stained_glass" : kind == 1 ? "purple_stained_glass" : "cyan_stained_glass", body = kind == 0 ? "prismarine_bricks" : kind == 1 ? "amethyst_block" : "dark_prismarine";
        String heart = kind == 1 ? "pearlescent_froglight[axis=y]" : "sea_lantern";
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
            if (Math.hypot(u, v) > 3.2 + 1.4 * c.rnd(u, 0, v, 104)) continue;
            c.b(u, c.ground(u, v), v, c.rnd(u, 1, v, 104) < 0.5 ? "smooth_basalt" : "calcite");
        }
        int n = 5 + (int) (c.rnd(0, 2, 0, 104) * 4);
        for (int k = 0; k < n; k++) {
            double a = k * 6.28 / n + c.rnd(k, 0, 0, 104), len = k == 0 ? 11 + 8 * c.rnd(k, 1, 0, 104) : 4 + c.rnd(k, 1, 0, 104) * 7, out = k == 0 ? 2 : 3 + 1.8 * c.rnd(k, 3, 0, 104);
            double tu = Math.cos(a) * out, tv = Math.sin(a) * out;
            c.limb(Math.cos(a) * 0.8, g - 1, Math.sin(a) * 0.8, tu, g + len, tv, k == 0 ? 2.4 : 1.5, 0.4, k % 2 == 0 ? glass : body);
            if (k > 0) c.b((int) Math.round(tu * 0.55), g + (int) Math.round(len * 0.5), (int) Math.round(tv * 0.55), heart);
        }
        for (int y = g + 1; y <= g + 7; y++) c.b(0, y, 0, heart);
        if (kind == 1) for (int k = 0; k < 4; k++) c.s(4 * GPlan.DX[k], c.ground(4 * GPlan.DX[k], 4 * GPlan.DZ[k]) + 1, 4 * GPlan.DZ[k], "amethyst_cluster[facing=up]");
    }

    /** Rock the masons left standing: a stepped stump with pick marks and one side cut clean, a lantern at its foot. */
    private static void outcrop(GCanvas c, int seed) {
        double r = 3 + c.rnd(0, 0, 0, 105) * 2.4, h = 2 + c.rnd(0, 1, 0, 105) * 6;
        int cut = Math.floorMod(seed, 4);
        for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) {
            double d = Math.hypot(u, v) + 1.6 * (c.rnd(Math.floorDiv(u, 2), 2, Math.floorDiv(v, 2), 105) - 0.5);
            int flat = u * GPlan.DX[cut] + v * GPlan.DZ[cut];
            if (d > r || flat > 1) continue;
            int g = c.ground(u, v), top = (int) Math.round(h * (1 - d / r * 0.75) / 2) * 2 + (c.rnd(u, 3, v, 105) < 0.3 ? 1 : 0);
            for (int y = 0; y <= top; y++) c.b(u, g + y, v, flat == 1 ? y % 3 == 0 ? "polished_deepslate" : "deepslate_bricks" : "@wild");
        }
        int lu = 5 * GPlan.DX[cut], lv = 5 * GPlan.DZ[cut], l = c.ground(lu, lv);
        c.b(lu, l, lv, "polished_blackstone");
        c.b(lu, l + 1, lv, "polished_blackstone_brick_wall");
        c.lamp(lu, l + 2, lv, (seed & 1) == 0, false);
    }

    /** Dressed blocks nobody came back for, and a lamp. */
    private static void blocks(GCanvas c, int seed) {
        String[] kinds = {"polished_deepslate", "polished_tuff", "deepslate_bricks", "smooth_basalt"};
        for (int k = 0; k < 5; k++) {
            int u = (int) (c.rnd(k, 0, 0, 106) * 9) - 5, v = (int) (c.rnd(k, 1, 0, 106) * 9) - 5, w = 1 + (int) (c.rnd(k, 2, 0, 106) * 2);
            for (int a = 0; a <= w; a++) for (int b = 0; b <= 1; b++) {
                int g = c.ground(u + a, v + b);
                for (int y = 1; y <= 1 + k % 2; y++) c.s(u + a, g + y, v + b, kinds[Math.floorMod(seed + k, 4)]);
            }
        }
        int g = c.ground(5, 5);
        c.b(5, g, 5, "polished_blackstone");
        c.b(5, g + 1, 5, "polished_blackstone_brick_wall");
        c.lamp(5, g + 2, 5, false, false);
    }
}
