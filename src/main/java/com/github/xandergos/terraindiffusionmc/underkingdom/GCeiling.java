package com.github.xandergos.terraindiffusionmc.underkingdom;

/** The roof of the outer cavern: hanging towers joined by bridges, the golden sun over the avenue, and glowing crystals and vines between them. */
final class GCeiling {
    /** Where the four groups of hanging towers are (u, v) and which way their first bridge leads. */
    static final int[][] GROUPS = {{352, 24, 0}, {262, -300, 1}, {-352, -14, 2}, {-308, 262, 3}};
    static final int ARM = 34;

    private GCeiling() {
    }

    static void layout(GPlan p) {
        for (int[] g : GROUPS) {
            int cu = g[0], cv = g[1], turn = g[2];
            p.add(GPart.local(p, "sky stair", cu, cv, turn, 12, 12, true, GCeiling::spire));
            int[] kinds = GHanging.KINDS[java.util.Arrays.asList(GROUPS).indexOf(g)];
            for (int k = 0; k < 4; k++) {
                int arm = k;
                int[] o = GMason.r(turn + k, 0, ARM);
                if (k == 3 && !GHanging.fits(p, cu + o[0], cv + o[1])) continue;
                p.add(GPart.local(p, "hanging tower", cu, cv, turn + k, -13, 6, 13, ARM + 14, false, c -> hanging(c, arm)));
            }
            for (int k = 0; k < 4; k++) {
                int[] o = GMason.r(turn + k, ARM, ARM), a = GMason.r(turn + k, 0, ARM), b = GMason.r(turn + k, ARM, 0);
                if (!GHanging.fits(p, cu + o[0], cv + o[1])) continue;
                boolean left = k < 3 || GHanging.fits(p, cu + a[0], cv + a[1]), back = k != 2 || GHanging.fits(p, cu + b[0], cv + b[1]);
                int kind = kinds[k], id = cu * 7 + k;
                if (left || back) p.add(GPart.local(p, GHanging.name(kind), cu, cv, turn + k, 9, 9, 50, 50, false, c -> GHanging.build(c, kind, id, left, back)));
            }
        }
        int sun = 296;
        for (int a = -1; a <= 0; a++) for (int b = -1; b <= 0; b++) {
            int u0 = a * 56, v0 = b * 56;
            p.add(GPart.local(p, "golden sun", 0, sun, 0, u0, v0, u0 + 55, v0 + 55, false, c -> sun(c, u0, v0)));
        }
        // the hollow over the keep is lit from end to end: whatever climbs down from above is seen against the light
        for (int gu = -10; gu <= 17; gu++) for (int gv = -13; gv <= 13; gv++) {
            int u = gu * 14 + ((gv & 1) == 0 ? 0 : 7) + (int) (KShape.hash(gu, 3, gv, (int) p.seed) * 7) - 3, v = gv * 13 + (int) (KShape.hash(gu, 4, gv, (int) p.seed) * 7) - 3;
            if (Math.hypot(u, v) < p.Rc + 4 || Math.hypot(u, v) > p.Rc + 52 && Math.hypot((u - 62) / 1.18, v - 6) > 150) continue;
            if (Math.hypot(u - GGardens.U, v - GGardens.V) < 50 || Math.hypot(u - GHalls.MAGE_U, v - GHalls.MAGE_V) < 24) continue;
            boolean built = false;
            for (int[] g : GROUPS) if (Math.hypot(u - g[0], v - g[1]) < 74) built = true;
            if (built) continue;
            p.add(GPart.local(p, "dome crystals", u, v, 0, 7, 7, false, GCeiling::light));
        }
        // crystals and vines on a loose grid
        int n = 24;
        for (int gu = -19; gu <= 19; gu++) for (int gv = -19; gv <= 19; gv++) {
            float r = KShape.hash(gu, 0, gv, (int) p.seed + 5), s = KShape.hash(gu, 1, gv, (int) p.seed + 5), t = KShape.hash(gu, 2, gv, (int) p.seed + 5);
            int u = gu * n + (int) (s * 18) - 9, v = gv * n + (int) (t * 18) - 9;
            double d = Math.hypot(u, v);
            if (d < p.Rc + 24 || d > p.Rw - 34 || Math.hypot(u, v - sun) < 62 || v > 0 && Math.abs(u) < 52 && v > p.Rw - 90 || Math.hypot(u - GGardens.U, v - GGardens.V) < 50 || Math.hypot(u - GHalls.MAGE_U, v - GHalls.MAGE_V) < 18) continue;
            // the sky over the quarry belongs to its cranes
            boolean near = Math.hypot(u - GPlan.QUARRY_U, v - GPlan.QUARRY_V) < GPlan.QUARRY_R + 34;
            for (int[] g : GROUPS) {
                if (Math.hypot(u - g[0], v - g[1]) < 74) near = true;
            }
            if (near) continue;
            if (r < 0.45) p.add(GPart.local(p, "crystals", u, v, 0, 7, 7, false, GCeiling::crystals));
            else if (r < 0.72) p.add(GPart.local(p, "glow vines", u, v, 0, 7, 7, false, GCeiling::vines));
        }
    }

    /** Level of the bridges of a group, or 0 when the roof is too low there. */
    static int deck(GCanvas c) {
        int low = 200;
        for (int k = 0; k < 4; k++) low = Math.min(low, c.roof(GPlan.DX[k] * 20, GPlan.DZ[k] * 20));
        int d = Math.min(50, low - 18);
        return d < 28 ? 0 : d;
    }

    // ---- the pillar with the stair up ----

    private static void spire(GCanvas c) {
        int deck = deck(c), g = c.ground(0, 0);
        if (deck == 0) return;
        double R = 6.6;
        for (int u = -11; u <= 11; u++) for (int v = -11; v <= 11; v++) {
            double d = Math.hypot(u, v);
            int roof = c.roof(u, v);
            for (int y = g - 3; y <= roof; y++) {
                double up = Math.max(0, y - deck - 8) / (double) Math.max(1, roof - deck - 8);
                double out = R + 3.4 * Math.max(0, 1 - (y - g) / 14.0) + 4 * up * up;
                if (d > out) continue;
                boolean inner = d < R - 2.3 && y > g && y <= deck + 5;
                boolean door = y > g && v > 0 && GCanvas.arch(u, y - g - 1, 1.4, 2) && y < g + 7;
                boolean gate = y > deck && y < deck + 6 && (GCanvas.arch(u, y - deck - 1, 1.4, 2) || GCanvas.arch(v, y - deck - 1, 1.4, 2));
                if (inner || door || gate) {
                    c.e(u, y, v);
                    continue;
                }
                double a = Math.atan2(v, u);
                boolean rib = Math.abs(Math.sin(a * 4)) > 0.92 && d > R - 1;
                double wind = (a / (2 * Math.PI) - (y - g) / 16.0) * 1;
                boolean band = d > R - 1.2 && Math.abs(wind - Math.rint(wind)) < 0.045 && y < deck;
                c.b(u, y, v, band ? "light_blue_stained_glass" : rib ? "polished_blackstone_bricks" : y < g + 5 ? "@rough" : y > deck + 12 ? "@rough" : "@tuff");
            }
            if (d < 10) c.up(c.x(u, v), c.y(roof), c.z(u, v), "deepslate");
        }
        c.ring(0, g, g, 0, -1, R - 2.3, "@floor");
        c.ring(0, g + 1, deck + 5, 0, -1, 1.1, "polished_blackstone_bricks");
        c.spiral(0, 0, 1.1, R - 2.3, g, deck, (deck - g) / Math.max(1.0, Math.rint((deck - g) / 8.0)), 0.25, "polished_tuff");
        GWall.landing(c, 0, 0, R - 2.3, deck, 0.25);
        for (int y = g + 7; y < deck - 3; y += 7) {
            c.b(0, y + 1, 2, "polished_blackstone_brick_slab[type=top]");
            c.lamp(0, y, 2, true, true);
        }
        // a balcony all round at the level of the bridges
        c.ring(0, deck - 1, deck - 1, 0, R - 0.5, R + 1.6, "deepslate_bricks");
        c.ring(0, deck, deck, 0, R - 0.5, R + 3.2, "@floor");
        for (int u = -10; u <= 10; u++) for (int v = -10; v <= 10; v++) {
            double d = Math.hypot(u, v);
            if (d > R + 2.2 && d <= R + 3.2 && !(Math.abs(u) <= 1 && v != 0 || Math.abs(v) <= 1 && u != 0)) c.b(u, deck + 1, v, "deepslate_brick_wall");
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) c.lamp(6 * s, deck + 2, 7 * t, true, false);
    }

    // ---- a tower that hangs from the roof ----

    /** The lowest rock over a building that hangs at a point. */
    static int low(GCanvas c, int cu, int cv) {
        int low = 300;
        for (int u = -10; u <= 10; u += 5) for (int v = -10; v <= 10; v += 5) low = Math.min(low, c.roof(cu + u, cv + v));
        return low;
    }

    /** Origin at the pillar; the tower is {@link #ARM} blocks ahead, at the far end of its bridge. */
    private static void hanging(GCanvas c, int n) {
        int deck = deck(c);
        if (deck == 0) return;
        int low = low(c, 0, ARM);
        if (low < deck + 10) return;
        int tip = deck - 24, body = Math.min(low - 2, deck + 26);
        for (int u = -13; u <= 13; u++) for (int v = -13; v <= 13; v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u);
            int roof = c.roof(u, ARM + v);
            for (int y = tip; y <= roof; y++) {
                // three stories narrowing downward, then a carved spike; above the body it flares into the rock
                double R = y >= deck + 9 ? 9.4 : y >= deck - 1 ? 8.2 : y >= deck - 10 ? 6 : 5.6 * Math.pow((y - tip + 1) / (double) (deck - 10 - tip + 1), 0.8);
                if (y > body) R += 3.5 * (y - body) / Math.max(1.0, roof - body + 1);
                if (d > R + (y == deck + 8 || y == deck - 2 || y == deck - 11 ? 1.2 : 0)) continue;
                int floor = y > deck + 8 ? deck + 9 : y > deck - 2 ? deck : deck - 9;
                boolean room = d < R - 1.7 && y > floor && y < body && y > deck - 9 && y != deck + 8 && y != deck + 9 && y != deck - 1 && y != deck;
                if (y > deck + 9 && (y - deck - 9) % 9 == 0) room = false;
                boolean door = v < 0 && y > deck && y < deck + 7 && GCanvas.arch(u, y - deck - 1, 1.4, 2);
                if (room || door) {
                    c.e(u, y, ARM + v);
                    continue;
                }
                double f = a * 8 / (2 * Math.PI);
                boolean window = d > R - 1.7 && y < body - 1 && y > deck - 8 && Math.abs(f - Math.rint(f)) < 0.09 && Math.floorMod(y - deck, 9) >= 3 && Math.floorMod(y - deck, 9) <= 6;
                boolean band = y == deck + 8 || y == deck - 2 || y == deck - 11 || y == body;
                boolean rib = Math.abs(f - Math.rint(f)) > 0.4;
                c.b(u, y, ARM + v, window ? (n % 2 == 0 ? "orange_stained_glass" : "yellow_stained_glass") : band ? "waxed_weathered_cut_copper"
                        : y > body ? "@rough" : rib && d > R - 1 ? "polished_blackstone_bricks" : y < deck - 11 ? (Math.floorMod(y, 4) == 0 ? "waxed_oxidized_cut_copper" : "@wall") : "@tuff");
            }
            if (d < 12) c.up(c.x(u, ARM + v), c.y(roof), c.z(u, ARM + v), "deepslate");
        }
        // floors are joined by a ladder in the back corner of each room
        for (int y = deck - 8; y <= body - 2; y++) {
            c.b(0, y, ARM + 4, "polished_tuff");
            c.b(0, y, ARM + 3, "ladder[facing=" + c.dir(2) + ",waterlogged=false]");
        }
        for (int f = deck - 9; f < body - 5; f += 9) {
            for (int s = -1; s <= 1; s += 2) {
                if (f != deck) c.lamp(s * 3, f + 7, ARM, false, true);
                if (f != deck && !c.full(s * 3, f + 8, ARM)) c.b(s * 3, f + 8, ARM, "polished_tuff");
            }
            c.b(3, f + 1, ARM + 2, "bookshelf");
            c.b(3, f + 2, ARM + 2, "candle[candles=3,lit=true]");
        }
        c.lamp(3, deck + 7, ARM, false, true);
        c.lamp(-3, deck + 7, ARM, false, true);
        c.chest(-3, deck + 1, ARM + 2, 2, "watch");
        c.bed(-3, deck + 10, ARM - 1, 0, "red");
        c.barrel(3, deck - 8, ARM - 1, "barrel");
        // blue fire at the tip
        c.b(0, tip - 1, ARM, "waxed_oxidized_cut_copper");
        c.b(0, tip - 2, ARM, "sea_lantern");
        c.b(0, tip - 3, ARM, "lightning_rod[facing=down]");
        for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) c.lamp(o[0], tip + 1, ARM + o[1], true, true);
        // a balcony with a railing under the windows of the middle story
        for (int u = -12; u <= 12; u++) for (int v = -12; v <= 12; v++) {
            double d = Math.hypot(u, v);
            if (d <= 8.2 || d > 10.6) continue;
            c.b(u, deck, ARM + v, "@floor");
            if (d <= 9.4) c.b(u, deck - 1, ARM + v, "deepslate_brick_slab[type=top]");
            for (int y = 1; y <= 4; y++) c.e(u, deck + y, ARM + v);
            if (d > 9.6 && !(v < 0 && Math.abs(u) <= 1)) c.b(u, deck + 1, ARM + v, "deepslate_brick_wall");
        }
        // the bridge back to the pillar
        for (int v = 8; v <= ARM - 9; v++) {
            double t = (v - (ARM - 1) / 2.0) / ((ARM - 17) / 2.0);
            int depth = 1 + (int) Math.round(3 * t * t);
            for (int u = -2; u <= 2; u++) {
                boolean edge = Math.abs(u) == 2;
                if (v > 9 && v < ARM - 10) {
                    c.b(u, deck, v, edge ? "polished_blackstone_bricks" : "@floor");
                    for (int k = 1; k <= depth; k++) c.b(u, deck - k, v, "deepslate_bricks");
                    if (edge) c.b(u, deck + 1, v, v % 4 == 0 ? "polished_blackstone_bricks" : "deepslate_brick_wall");
                }
                for (int y = edge && v > 9 && v < ARM - 10 ? 2 : 1; y <= 4; y++) c.e(u, deck + y, v);
                if (edge && v % 8 == 0 && v > 9 && v < ARM - 10) c.lamp(u, deck + 2, v, true, false);
            }
        }
    }

    // ---- the golden sun ----

    /** How deep the sun is cut at a point: a lopsided bowl with crooked rays of different lengths, never even. */
    private static double cut(GCanvas c, int u, int v) {
        GPlan p = c.p;
        int x = c.x(u, v), z = c.z(u, v);
        double wu = u + 3 * (p.n2(x / 11.0, z / 11.0, 161) - 0.5), wv = v + 3 * (p.n2(x / 11.0, z / 11.0, 162) - 0.5), r = Math.hypot(wu, wv), a = Math.atan2(wv, wu);
        double turn = (a / (2 * Math.PI) + 0.5) * 17, rim = 20 + 1.8 * Math.sin(a * 2 + 0.7) + 1.1 * Math.sin(a * 5 + 2);
        if (r < rim) return 2.2 + 7 * Math.pow(1 - r / rim, 0.7) + 1.6 * (p.n2(x / 3.0, z / 3.0, 163) - 0.5);
        int k = (int) Math.floor(turn);
        float len = KShape.hash(k, 3, 0, (int) p.seed + 9), off = KShape.hash(k, 4, 0, (int) p.seed + 9), wide = KShape.hash(k, 5, 0, (int) p.seed + 9);
        double tip = (k % 2 == 0 ? 42 : 30) + 11 * len, side = Math.abs(turn - k - 0.42 - 0.16 * off) * r / 17 * 2 * Math.PI, half = (2.3 + 1.2 * wide) * (tip - r) / (tip - rim) + 0.4;
        if (r > tip || side > half) return 0;
        // the rays break off here and there and run out in cracks
        if (p.n2(x / 4.0, z / 4.0, 164) < 0.1 + 0.3 * (r - rim) / (tip - rim)) return 0;
        return 0.8 + 3.4 * (tip - r) / (tip - rim) * (1 - 0.6 * side / Math.max(0.4, half));
    }

    /** A quarter of the sun the first masons cut up into the roof: gold and light at the back of the cuts, broken rock around them. */
    private static void sun(GCanvas c, int u0, int v0) {
        for (int u = u0; u <= u0 + 55; u++) for (int v = v0; v <= v0 + 55; v++) {
            double r = Math.hypot(u, v);
            if (r > 55) continue;
            int roof = c.roof(u, v), deep = (int) Math.round(cut(c, u, v));
            if (roof < 40) continue;
            boolean near = deep > 0;
            for (int d = 0; d < 4 && !near; d++) near = cut(c, u + GPlan.DX[d], v + GPlan.DZ[d]) > 0.5;
            if (!near) continue;
            for (int y = 1; y <= deep; y++) c.e(u, roof + y, v);
            float k = c.rnd(u, 0, v, 165), w = (float) c.p.n2(c.x(u, v) / 3.5, c.z(u, v) / 3.5, 166);
            String m;
            if (deep == 0) m = k < 0.12 ? "raw_gold_block" : "@wild";
            else if (r < 20) m = w > 0.62 ? "shroomlight" : w > 0.45 ? "ochre_froglight[axis=y]" : k < 0.35 ? "gold_block" : k < 0.75 ? "raw_gold_block" : "honeycomb_block";
            else m = k < 0.42 ? "ochre_froglight[axis=y]" : k < 0.62 ? "raw_gold_block" : k < 0.75 ? "gold_block" : k < 0.88 ? "yellow_terracotta" : "@wild";
            c.b(u, roof + deep + 1, v, m);
            for (int y = deep + 2; y <= 13; y++) c.b(u, roof + y, v, "@wild");
            c.up(c.x(u, v), c.y(roof + 13), c.z(u, v), "deepslate");
        }
    }

    // ---- crystals and vines ----

    /** Glowing crystals in the hollow over the keep, thick enough to light it from end to end. */
    private static void light(GCanvas c) {
        int x = c.x(0, 0), z = c.z(0, 0);
        KCrystal.cluster(c, (a, b) -> {
            int top = c.p.roof(a, b);
            return top < c.p.F + 40 ? Integer.MIN_VALUE : top;
        }, x, z, 7 + (int) (c.rnd(0, 0, 0, 33) * 6), 7, (a, b) -> c.p.h(x + a, b, z, 34));
    }

    private static void crystals(GCanvas c) {
        int n = 3 + (int) (c.rnd(0, 0, 0, 31) * 4);
        boolean blue = c.rnd(0, 1, 0, 31) < 0.45;
        for (int i = 0; i < n; i++) {
            int u = (int) (c.rnd(i, 2, 0, 31) * 9) - 4, v = (int) (c.rnd(i, 3, 0, 31) * 9) - 4;
            int top = c.roof(u, v), len = 5 + (int) (c.rnd(i, 4, 0, 31) * 9);
            if (top < 40) return;
            double lu = (c.rnd(i, 5, 0, 31) - 0.5) * 0.5, lv = (c.rnd(i, 6, 0, 31) - 0.5) * 0.5;
            for (int k = 0; k <= len; k++) {
                double r = 1.7 * (1 - k / (len + 1.0)) + 0.35;
                int x = u + (int) Math.round(lu * k), z = v + (int) Math.round(lv * k);
                for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                    double d = Math.hypot(a, b);
                    if (d > r || Math.abs(x + a) > 7 || Math.abs(z + b) > 7) continue;
                    c.b(x + a, top - k, z + b, d < 0.5 && r > 1.05 ? "pearlescent_froglight[axis=y]".replace("pearlescent", blue ? "verdant" : "pearlescent") : blue ? (k > len - 3 ? "light_blue_stained_glass" : "prismarine_bricks") : k > len - 3 ? "purple_stained_glass" : "amethyst_block");
                }
                if (k == len) c.b(x, top - k - 1, z, blue ? "sea_lantern" : "amethyst_cluster[facing=down]");
            }
            c.hang(u, top + 1, v, "@rough");
        }
    }

    private static void vines(GCanvas c) {
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            if (c.rnd(u, 0, v, 32) > 0.13 * (1.4 - Math.hypot(u, v) / 8)) continue;
            int top = c.roof(u, v);
            if (top < 30) continue;
            int len = 4 + (int) (c.rnd(u, 1, v, 32) * 14);
            c.b(u, top, v, "moss_block");
            c.hang(u, top + 1, v, "@rough");
            for (int k = 1; k <= len; k++) {
                String lit = "[berries=" + (c.rnd(u, k + 2, v, 32) < 0.4 || k == len) + "]";
                c.b(u, top - k, v, k == len ? "cave_vines[age=25,berries=true]" : "cave_vines_plant" + lit);
            }
        }
    }
}
