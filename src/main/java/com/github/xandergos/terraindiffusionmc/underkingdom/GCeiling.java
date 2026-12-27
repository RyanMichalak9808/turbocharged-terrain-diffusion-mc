package com.github.xandergos.terraindiffusionmc.underkingdom;

/** The roof of the outer cavern: hanging towers joined by bridges, the golden sun over the avenue, and glowing crystals and vines between them. */
final class GCeiling {
    /** Where the four groups of hanging towers are: degrees clockwise from the gate, seen from the city, and distance. */
    private static final int[][] GROUPS = {{78, 226}, {157, 226}, {203, 226}, {282, 226}};
    private static final int ARM = 34;

    private GCeiling() {
    }

    static void layout(GPlan p) {
        for (int[] g : GROUPS) {
            double a = Math.toRadians(g[0]);
            int cu = (int) Math.round(Math.sin(a) * g[1]), cv = (int) Math.round(Math.cos(a) * g[1]);
            int turn = g[0] / 90;
            p.add(GPart.local(p, "sky stair", cu, cv, turn, 12, 12, true, GCeiling::spire));
            for (int k = 0; k < 3; k++) {
                int arm = k;
                p.add(GPart.local(p, "hanging tower", cu, cv, turn + k, -13, 6, 13, ARM + 14, false, c -> hanging(c, arm)));
            }
        }
        int sun = (p.Rc + p.Rw) / 2 + 8;
        for (int a = -1; a <= 0; a++) for (int b = -1; b <= 0; b++) {
            int u0 = a * 44, v0 = b * 44;
            p.add(GPart.local(p, "golden sun", 0, sun, 0, u0, v0, u0 + 43, v0 + 43, false, c -> sun(c, u0, v0)));
        }
        // crystals and vines on a loose grid
        int n = 24;
        for (int gu = -13; gu <= 13; gu++) for (int gv = -13; gv <= 13; gv++) {
            float r = KShape.hash(gu, 0, gv, (int) p.seed + 5), s = KShape.hash(gu, 1, gv, (int) p.seed + 5), t = KShape.hash(gu, 2, gv, (int) p.seed + 5);
            int u = gu * n + (int) (s * 18) - 9, v = gv * n + (int) (t * 18) - 9;
            double d = Math.hypot(u, v);
            if (d < p.Rc + 24 || d > p.Rw - 8 || Math.hypot(u, v - sun) < 50) continue;
            boolean near = false;
            for (int[] g : GROUPS) {
                double a = Math.toRadians(g[0]);
                if (Math.hypot(u - Math.sin(a) * g[1], v - Math.cos(a) * g[1]) < 54) near = true;
            }
            if (near) continue;
            if (r < 0.45) p.add(GPart.local(p, "crystals", u, v, 0, 7, 7, false, GCeiling::crystals));
            else if (r < 0.72) p.add(GPart.local(p, "glow vines", u, v, 0, 7, 7, false, GCeiling::vines));
        }
    }

    /** Level of the bridges of a group, or 0 when the roof is too low there. */
    private static int deck(GCanvas c) {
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

    /** Origin at the pillar; the tower is {@link #ARM} blocks ahead, at the far end of its bridge. */
    private static void hanging(GCanvas c, int n) {
        int deck = deck(c);
        if (deck == 0) return;
        int low = 300;
        for (int u = -10; u <= 10; u += 5) for (int v = -10; v <= 10; v += 5) low = Math.min(low, c.roof(u, ARM + v));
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

    /** A quarter of the sun: a glowing face with copper rings and long rays, 84 blocks across, set flush in the rock. */
    private static void sun(GCanvas c, int u0, int v0) {
        int low = 300;
        for (int u = -36; u <= 36; u += 6) for (int v = -36; v <= 36; v += 6) if (Math.hypot(u, v) < 40) low = Math.min(low, c.roof(u, v));
        int y = Math.min(low, 78);
        if (y < 50) return;
        for (int u = u0; u <= u0 + 43; u++) for (int v = v0; v <= v0 + 43; v++) {
            double r = Math.hypot(u, v), a = Math.atan2(v, u) / (2 * Math.PI) * 16;
            double k = Math.abs(a - Math.rint(a)) * 2;  // 0 in the middle of a ray, 1 between two
            boolean longRay = Math.floorMod((int) Math.rint(a), 2) == 0;
            double tip = longRay ? 42 : 34;
            boolean ray = r > 21 && r < tip && k < 0.72 * (tip - r) / (tip - 21);
            if (r > 20.5 && !ray) continue;
            String m;
            if (r < 3) m = "shroomlight";
            else if (r < 5) m = "waxed_cut_copper";
            else if (r < 13) m = k < 0.42 ? "ochre_froglight[axis=y]" : (r < 9 ? "yellow_terracotta" : "waxed_copper_block");
            else if (r < 14.5) m = "gold_block";
            else if (r < 18.5) m = Math.floorMod((int) Math.floor(a * 3), 2) == 0 ? "waxed_cut_copper" : "honeycomb_block";
            else if (r <= 20.5) m = "waxed_exposed_cut_copper";
            else m = k < 0.2 ? "ochre_froglight[axis=y]" : "waxed_cut_copper";
            int drop = r < 5 ? 3 : r < 14.5 ? 2 : r <= 20.5 ? 1 : 0;
            c.b(u, y - drop, v, m);
            c.hang(u, y - drop + 1, v, "@rough");
        }
    }

    // ---- crystals and vines ----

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
