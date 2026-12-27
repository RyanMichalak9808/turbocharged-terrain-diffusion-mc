package com.github.xandergos.terraindiffusionmc.underkingdom;

/** What grows and stands on the open land between the buildings, and most of its light: giant glowing mushrooms, crystals, boulders, lamp posts along the lanes. */
final class GWilds {
    private GWilds() {
    }

    static void layout(GPlan p) {
        int n = 17, k = p.Rw / n + 1;
        for (int gu = -k; gu <= k; gu++) for (int gv = -k; gv <= k; gv++) {
            float r = p.h(gu, 0, gv, 101), s = p.h(gu, 1, gv, 101), t = p.h(gu, 2, gv, 101);
            int u = gu * n + (int) (s * 9) - 4, v = gv * n + (int) (t * 9) - 4;
            if (Math.hypot(u, v) > p.Rw || !p.wild(u, v, 7)) continue;
            int seed = gu * 97 + gv;
            java.util.function.Consumer<GCanvas> build = r < 0.42 ? c -> mushroom(c, seed) : r < 0.6 ? c -> crystal(c, seed) : r < 0.8 ? c -> boulder(c, seed) : c -> grove(c, seed);
            p.add(GPart.local(p, "wilds", u, v, 0, 7, 7, false, build));
        }
        p.lamps((u, v) -> p.add(GPart.local(p, "lamp", u, v, 0, 1, 1, false, c -> {
            if (!c.full(0, c.ground(0, 0) + 1, 0)) GHouse.lampPost(c, 0, 0, Math.floorMod(u + v, 3) == 0);
        })));
    }

    private static void mushroom(GCanvas c, int seed) {
        int g = c.ground(0, 0), h = 7 + (int) (c.rnd(0, 1, 0, 102) * 9);
        double r = 3 + c.rnd(0, 2, 0, 102) * 3.2, lean = (c.rnd(0, 3, 0, 102) - 0.5) * 3;
        int kind = Math.floorMod(seed, 3);
        String cap = kind == 0 ? "red_mushroom_block" : kind == 1 ? "warped_wart_block" : "brown_mushroom_block", glow = kind == 1 ? "verdant_froglight[axis=y]" : "shroomlight";
        for (int y = g - 1; y <= g + h; y++) {
            int o = (int) Math.round(lean * (y - g) / h);
            c.b(o, y, 0, "mushroom_stem");
            if (h > 11 || y < g + 3) for (int d = 0; d < 4; d++) c.b(o + GPlan.DX[d], y, GPlan.DZ[d], "mushroom_stem");
        }
        int o = (int) Math.round(lean);
        for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) {
            double d = Math.hypot(u, v);
            if (d > r || Math.abs(o + u) > 7) continue;
            double up = 2.8 * Math.sqrt(1 - d * d / (r * r + 1));
            int y = g + h + (int) Math.round(up) - 1;
            c.b(o + u, y, v, cap);
            if (d > r - 1.1) c.b(o + u, y - 1, v, cap);
            else if ((u * 3 + v * 5 & 3) == 0) c.b(o + u, y - 1, v, glow);
        }
        for (int k = 0; k < 4; k++) {
            int u = (int) (c.rnd(k, 5, 0, 103) * 11) - 5, v = (int) (c.rnd(k, 6, 0, 103) * 11) - 5;
            c.s(u, c.ground(u, v) + 1, v, kind == 1 ? "warped_roots" : k % 2 == 0 ? "red_mushroom" : "brown_mushroom");
        }
    }

    private static void crystal(GCanvas c, int seed) {
        int g = c.ground(0, 0);
        boolean blue = (seed & 1) == 0;
        for (int k = 0; k < 4; k++) {
            double a = c.rnd(k, 0, 0, 104) * 6.28, len = k == 0 ? 8 : 3 + c.rnd(k, 1, 0, 104) * 4, out = k == 0 ? 1.5 : 3;
            c.limb(Math.cos(a) * 0.8, g - 1, Math.sin(a) * 0.8, Math.cos(a) * out, g + len, Math.sin(a) * out, k == 0 ? 1.7 : 1.2, 0.4, k == 0 ? blue ? "light_blue_stained_glass" : "purple_stained_glass" : blue ? "cyan_stained_glass" : "amethyst_block");
        }
        for (int y = g + 1; y <= g + 5; y++) c.b(0, y, 0, "sea_lantern");
        c.disc(0, g, 0, 3.2, blue ? "calcite" : "smooth_basalt");
    }

    private static void boulder(GCanvas c, int seed) {
        double r = 1.8 + c.rnd(0, 0, 0, 105) * 2;
        int g = c.ground(0, 0);
        c.ball(0, g + r * 0.4, 0, r * 1.3, r, r, (seed & 1) == 0 ? "@rough" : "tuff");
        c.s(0, g + (int) Math.round(r * 1.4) + 1, 0, "moss_carpet");
        for (int s = -1; s <= 1; s += 2) c.s(4 * s, c.ground(4 * s, 1) + 1, 1, "fern");
        int l = c.ground(-3, -3);
        c.s(-3, l + 1, -3, (seed & 2) == 0 ? "lantern[hanging=false]" : "soul_lantern[hanging=false]");
    }

    /** Moss, ferns and azaleas around a glowing stump. */
    private static void grove(GCanvas c, int seed) {
        for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) {
            if (Math.hypot(u, v) > 5.3) continue;
            int g = c.ground(u, v);
            float r = c.rnd(u, 0, v, 106);
            c.b(u, g, v, r < 0.8 ? "moss_block" : "rooted_dirt");
            if (r < 0.12) c.s(u, g + 1, v, "fern");
            else if (r < 0.2) c.s(u, g + 1, v, "moss_carpet");
            else if (r < 0.25) c.s(u, g + 1, v, r < 0.225 ? "flowering_azalea" : "azalea");
        }
        int g = c.ground(0, 0);
        c.box(0, g, 0, 0, g + 2, 0, "dark_oak_log[axis=y]");
        c.b(0, g + 3, 0, "shroomlight");
        for (int d = 0; d < 4; d++) c.b(GPlan.DX[d], g + 3, GPlan.DZ[d], "azalea_leaves[persistent=true]");
        c.b(0, g + 4, 0, "azalea_leaves[persistent=true]");
    }
}
