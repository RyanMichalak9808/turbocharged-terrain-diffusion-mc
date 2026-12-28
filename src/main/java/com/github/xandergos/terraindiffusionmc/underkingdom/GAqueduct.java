package com.github.xandergos.terraindiffusionmc.underkingdom;

/** The aqueduct: two tiers of arches that carry water from a spring in the cavern wall over the outer wall to a great cistern beside the city. */
final class GAqueduct {
    static final int SIDE = -38, TOP = GPlan.WALK + 10, SPAN = 16, BUILD = 32;

    private GAqueduct() {
    }

    static int start(GPlan p) {
        double r = p.Rc + 38;
        return (int) Math.ceil(Math.sqrt(r * r - SIDE * SIDE)) + 10;
    }

    static void layout(GPlan p) {
        // it starts at a tower on the far bank of the moat, where the cavern's wall comes down
        double out = p.Rw + GPlan.MOAT_OUT + 6;
        int u0 = start(p), spring = (int) Math.round(Math.sqrt(out * out - SIDE * SIDE)), last = spring - 6;
        for (int u = u0; u <= last; u += BUILD) {
            int a = u, b = Math.min(last, u + BUILD - 1);
            p.add(GPart.local(p, "aqueduct", 0, SIDE, 0, a - 1, -6, b + 1, 6, true, c -> run(c, a, b, u0, last)));
        }
        p.add(GPart.local(p, "aqueduct spring", spring, SIDE, 0, -14, -14, 14, 14, true, GAqueduct::spring));
        p.add(GPart.local(p, "cistern", u0 - 10, SIDE, 0, 16, 16, true, GAqueduct::cistern));
    }

    private static void run(GCanvas c, int a, int b, int first, int last) {
        for (int u = a; u <= b; u++) {
            int k = Math.floorMod(u - first, SPAN);
            boolean pier = k <= 3;
            double off = k - 3 - (SPAN - 4) / 2.0 - 0.5;
            boolean wall = Math.abs(Math.hypot(u, SIDE) - c.p.Rw) < 13;
            for (int v = -4; v <= 4; v++) {
                int av = Math.abs(v), g = c.ground(u, v);
                for (int y = g + 1; y < TOP - 2; y++) {
                    if (wall && y <= GPlan.WALK + 5) continue;
                    boolean lower = y <= 20;
                    int w = lower ? 4 : 3;
                    if (av > w) continue;
                    double h = lower ? y : y - 20;
                    boolean open = !pier && GCanvas.arch(off, h, (SPAN - 4) / 2.0, lower ? 9 : 6);
                    boolean through = pier && !lower && av <= 1 && (k == 1 || k == 2) && y > 22 && y < 29;
                    if (open || through) continue;
                    c.b(u, y, v, y == 20 || y == 21 ? "polished_tuff" : pier && (k == 0 || k == 3) && av == w ? "@tuff" : y < 6 ? "@rough" : "@wall");
                }
                for (int y = TOP - 2; y <= TOP + 1; y++) {
                    String m;
                    if (av == 4) m = y == TOP - 2 ? "polished_tuff_slab[type=top]" : y == TOP - 1 ? "polished_tuff" : null;
                    else if (av == 3) m = y == TOP + 1 ? "tuff_brick_wall" : "tuff_bricks";
                    else m = y == TOP - 2 ? "deepslate_bricks" : y == TOP - 1 ? (Math.floorMod(u, 8) == 0 && v == 0 ? "sea_lantern" : "deepslate_tiles") : y == TOP ? "water[level=0]" : null;
                    if (m != null) c.b(u, y, v, m);
                    else c.e(u, y, v);
                }
                // where the roof comes down over the last arches it is cut back
                if (u > c.p.Rw) for (int y = TOP + 2; y <= TOP + 5; y++) c.e(u, y, v);
            }
            if (pier && k == 1 && !wall && u < last - 3) for (int s = -1; s <= 1; s += 2) c.lamp(s * 0 + u, TOP - 3, s * 4, true, true);
        }
        if (a == first) {
            // the end of the channel: a carved mouth the water falls from
            for (int v = -3; v <= 3; v++) for (int y = TOP - 4; y <= TOP + 3; y++) {
                if (Math.abs(v) <= 2 && y >= TOP) continue;
                if (Math.abs(v) == 3 || y < TOP) c.b(a - 1, y, v, y == TOP - 1 ? "waxed_oxidized_cut_copper" : "polished_tuff");
            }
            for (int v = -2; v <= 2; v++) c.b(a - 1, TOP, v, "water[level=0]");
        }
    }

    /**
     * Where the water comes from: a tall round tower between the outer bank of the moat and the living rock of the cavern's wall.
     * The spring breaks out of the rock in its top chamber, fills a basin and leaves through a barred mouth into the channel; a
     * door on the bank and a ladder from floor to floor lead up to it. The city lies toward -u.
     */
    private static void spring(GCanvas c) {
        double R = 8.4, in = 5.4;
        int top = TOP + 9;
        for (int u = -14; u <= 14; u++) for (int v = -14; v <= 14; v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u) * 4 / Math.PI;
            int x = c.x(u, v), z = c.z(u, v), roof = c.roof(u, v), g = Math.min(c.ground(u, v), 0);
            if (d > 13.5) continue;
            boolean rib = Math.abs(a - Math.rint(a)) * d * Math.PI / 4 < 1.1, reached = false;
            for (int y = g - 3; y <= Math.max(roof, top); y++) {
                double out = R + 2.6 * Math.max(0, 1 - Math.max(0, y) / 16.0) + (rib && y < TOP - 4 ? 1 : 0) + (y > TOP + 5 ? Math.min(4.5, GWall.flare(Math.max(roof, top) - y)) + 1.4 * (c.p.n2((x + y) / 4.0, (z - y) / 4.0, 231) - 0.5) : 0);
                if (d > out) continue;
                reached = y >= roof - 1;
                if (d <= in && y > 0 && y <= TOP + 6 - (int) (d / 2.6)) {
                    boolean chamber = y > TOP, floor = y == 0 || y < TOP - 4 && y % 11 == 0;
                    if (y <= TOP && y >= TOP - 3) c.b(u, y, v, y == TOP ? "polished_tuff" : "prismarine_bricks");
                    else if (!chamber && floor) c.b(u, y, v, "@floor");
                    else c.e(u, y, v);
                    continue;
                }
                int storey = Math.floorMod(y, 11);
                boolean slit = !rib && y > 11 && y < TOP - 4 && storey >= 4 && storey <= 7 && Math.abs(Math.abs(a - Math.floor(a)) - 0.5) < 0.09 && u < 2 && y < roof - 3;
                c.b(u, y, v, y <= 0 ? "@rough" : slit ? d > R - 1.5 ? "light_blue_stained_glass" : "sea_lantern" : y > TOP + 7 ? "@wild"
                        : y == TOP - 4 || y == TOP + 6 ? "waxed_oxidized_cut_copper" : storey == 0 || y == TOP + 7 ? "polished_tuff" : rib && d > R - 1 ? "@tuff" : y < 6 ? "@rough" : "@wall");
            }
            if (reached) c.up(x, c.y(Math.max(roof, top)), z, "deepslate");
        }
        c.ring(0, 0, 0, 0, -1, in, "@floor");
        // the basin, and the fall that feeds it from a cleft in the rock at the back
        c.ring(0, TOP - 1, TOP - 1, 0, -1, 3.4, "sea_lantern");
        c.ring(0, TOP, TOP, 0, -1, 3.4, "water[level=0]");
        for (int v = -2; v <= 2; v++) for (int y = TOP - 1; y <= TOP + 6; y++) for (int u = 4; u <= 8; u++) {
            boolean cleft = u <= 6 && Math.abs(v) <= 1 && y >= TOP && y <= TOP + 4;
            c.b(u, y, v, !cleft ? "@wild" : u == 4 || y == TOP ? "water[level=" + (y == TOP ? 0 : 8) + "]" : y == TOP + 4 && u == 5 ? "water[level=0]" : "@wild");
        }
        for (int v = -1; v <= 1; v++) c.b(4, TOP + 4, v, "water[level=1]");
        // the mouth: a framed arch over the channel, with bars that keep out what lives in the springs
        for (int u = -11; u <= -3; u++) for (int v = -4; v <= 4; v++) for (int y = TOP - 1; y <= TOP + 5; y++) {
            int av = Math.abs(v);
            boolean way = av <= 2 && y >= TOP && y <= TOP + 3 - av / 2;
            if (way) c.b(u, y, v, y == TOP ? "water[level=0]" : u == -7 ? "iron_bars" : "minecraft:air");
            else if (av <= 2 && y == TOP - 1) c.b(u, y, v, "deepslate_tiles");
            else if (u <= -7 && u >= -9 && y >= TOP) c.b(u, y, v, y == TOP + 5 || av == 4 ? "polished_tuff" : "waxed_oxidized_cut_copper");
        }
        // ladder shaft on the side away from the fall
        for (int y = 1; y <= TOP; y++) {
            c.b(0, y, 5, "polished_blackstone_bricks");
            c.b(0, y, 4, "ladder[facing=" + c.dir(2) + ",waterlogged=false]");
        }
        for (int y = 0; y < TOP - 6; y += 11) {
            c.lamp(3, y + 1, -3, true, false);
            GMason.goods(c, -3, y + 1, -2, y / 11 * 3 + 5);
        }
        for (int s = -1; s <= 1; s += 2) c.lamp(-3, TOP + 1, 4 * s, true, false);
        // the door on the bank
        for (int v = 4; v <= 12; v++) for (int u = -1; u <= 4; u++) for (int y = 0; y <= 5; y++) {
            boolean way = y > 0 && GCanvas.arch(u - 2, y - 1, 1.4, 2);
            if (v == 4 && u < 1) continue;
            if (way) c.e(u, y, v);
            else if (y == 0 && u > 0 && u < 4) {
                c.leg(u, 0, v, "@rough");
                c.b(u, 0, v, "polished_tuff");
            } else if (v == 9) c.b(u, y, v, "polished_blackstone_bricks");
        }
        for (int s = -1; s <= 1; s += 2) c.lamp(2 + 2 * s, 1, 11, true, false);
    }

    /** A round basin with pillars on a paved court; the fall comes down on its far side, between two tall piers. */
    private static void cistern(GCanvas c) {
        for (int u = -16; u <= 16; u++) for (int v = -16; v <= 16; v++) {
            double d = Math.hypot(u, v);
            if (d <= 11 || d > 16 || u > 9 && Math.abs(v) <= 6) continue;
            c.b(u, 0, v, d > 15 ? "polished_tuff" : "@floor");
            c.leg(u, -1, v, "@rough");
            for (int y = 1; y <= 8; y++) c.e(u, y, v);
        }
        for (int u = -11; u <= 11; u++) for (int v = -11; v <= 11; v++) {
            double d = Math.hypot(u, v);
            if (d > 11) continue;
            for (int y = -4; y <= 2; y++) {
                boolean rim = d > 9;
                String m = rim ? y == 2 ? "polished_tuff_slab[type=bottom]" : y == 1 ? "tuff_bricks" : "@wall"
                        : y == -4 ? (Math.floorMod(u, 5) == 0 && Math.floorMod(v, 5) == 0 ? "sea_lantern" : "prismarine_bricks") : y <= 1 ? "water[level=0]" : null;
                if (m != null) c.b(u, y, v, m);
            }
        }
        for (int v = -2; v <= 2; v++) for (int y = TOP; y >= 2; y--) c.b(8, y, v, "water[level=8]");
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + 0.39;
            int u = (int) Math.round(Math.cos(a) * 10), v = (int) Math.round(Math.sin(a) * 10);
            for (int y = 2; y <= 6; y++) c.b(u, y, v, y == 6 ? "chiseled_tuff_bricks" : "polished_tuff");
            c.lamp(u, 7, v, true, false);
        }
        // the frame of the fall, up to the mouth of the channel
        for (int s = -1; s <= 1; s += 2) {
            for (int u = 6; u <= 9; u++) for (int o = 4; o <= 6; o++) for (int y = -4; y <= TOP + 4; y++) {
                boolean edge = (u == 6 || u == 9) && o != 5;
                if (edge && y > 6 && y < TOP + 2) continue;
                c.b(u, y, o * s, y == 6 || y == 21 || y == TOP - 1 ? "waxed_oxidized_cut_copper" : u == 6 && o == 5 && y > 8 && y % 8 >= 3 && y % 8 <= 5 && y < TOP - 2 ? "sea_lantern" : y == TOP + 4 ? "chiseled_tuff_bricks" : "@tuff");
            }
            c.lamp(6, TOP + 5, 5 * s, true, false);
            // benches on the court
            for (int k = -1; k <= 1; k++) c.stair(k - 6, 1, 13 * s, "polished_tuff", s > 0 ? 0 : 2, false);
            c.stair(-14, 1, 4 * s, "polished_tuff", 3, false);
        }
        for (int v = -3; v <= 3; v++) for (int y = TOP + 3; y <= TOP + 4; y++) c.b(8, y, v, y == TOP + 3 ? "polished_tuff" : "chiseled_tuff_bricks");
        // a fountain figure in the middle: a rising pillar with a glowing crown
        c.ring(0, -3, 6, 0, -1, 1.5, "@tuff");
        c.ring(0, 7, 7, 0, -1, 2.6, "waxed_oxidized_cut_copper");
        c.ring(0, 8, 8, 0, -1, 1.5, "sea_lantern");
        c.b(0, 9, 0, "waxed_oxidized_cut_copper");
    }
}
