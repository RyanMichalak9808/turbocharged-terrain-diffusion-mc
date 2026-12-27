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
        int u0 = start(p), end = u0;
        while (end < p.Rw + 60 && p.inside(p.x(end, SIDE), p.z(end, SIDE)) > -6) end++;
        int last = end;
        for (int u = u0; u <= last; u += BUILD) {
            int a = u, b = Math.min(last, u + BUILD - 1);
            p.add(GPart.local(p, "aqueduct", 0, SIDE, 0, a - 1, -6, b + 1, 6, true, c -> run(c, a, b, u0, last)));
        }
        p.add(GPart.local(p, "aqueduct spring", last, SIDE, 0, -14, -14, 14, 14, true, GAqueduct::spring));
        p.add(GPart.local(p, "cistern", u0 - 10, SIDE, 0, 11, 11, true, GAqueduct::cistern));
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

    /** Where the water comes from: a shoulder of living rock from the ground to the roof, with a barred spring in its face. */
    private static void spring(GCanvas c) {
        for (int a = -14; a <= 14; a++) for (int v = -14; v <= 14; v++) {
            int u = a, x = c.x(u, v), z = c.z(u, v), g = c.ground(u, v), top = Math.max(c.roof(u, v), TOP + 9);
            double d = Math.hypot(u - 3, v), rough = 6 * (c.p.n2(x / 7.0, z / 7.0, 231) - 0.5);
            for (int y = Math.min(g, 0) - 2; y <= top; y++) {
                double foot = Math.max(0, 1 - (y - g) / 16.0), head = Math.max(0, 1 - (top - y) / 14.0);
                double ledge = 3 * (c.p.n2(x / 9.0 + y / 6.0, z / 9.0 - y / 8.0, 232) - 0.5);
                if (d > 9 + rough + ledge + 3 * foot * foot + 3 * head * head) continue;
                int av = Math.abs(v);
                if (av <= 2 && u <= 5 && y >= TOP - 1 && y <= TOP + 3 - (av == 2 ? 1 : 0)) {
                    c.b(u, y, v, y == TOP - 1 ? (v == 0 && Math.floorMod(u, 4) == 0 ? "sea_lantern" : "deepslate_tiles") : y == TOP ? "water[level=0]" : u == 1 && av != 1 ? "iron_bars" : "minecraft:air");
                } else c.b(u, y, v, "@wild");
            }
        }
        // the masons' arch in front of it
        for (int u = -10; u <= -8; u++) for (int v = -4; v <= 4; v++) for (int y = TOP - 1; y <= TOP + 6; y++) {
            boolean in = GCanvas.arch(v, y - TOP, 2, 2);
            if (in && y > TOP) c.b(u, y, v, "minecraft:air");
            else if (!in && y >= TOP && Math.hypot(v, Math.max(0, y - TOP - 2)) < 4.3) c.b(u, y, v, y == TOP + 6 || Math.abs(v) == 3 ? "polished_tuff" : "@tuff");
        }
        for (int s = -1; s <= 1; s += 2) c.lamp(-11, TOP + 2, 3 * s, true, false);
    }

    /** A round basin with pillars; the fall comes down on its far side. */
    private static void cistern(GCanvas c) {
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
        // a fountain figure in the middle: a rising pillar with a glowing crown
        c.ring(0, -3, 6, 0, -1, 1.5, "@tuff");
        c.ring(0, 7, 7, 0, -1, 2.6, "waxed_oxidized_cut_copper");
        c.ring(0, 8, 8, 0, -1, 1.5, "sea_lantern");
        c.b(0, 9, 0, "waxed_oxidized_cut_copper");
    }
}
