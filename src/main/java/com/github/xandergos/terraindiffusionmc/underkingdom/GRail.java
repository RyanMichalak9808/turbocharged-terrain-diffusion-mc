package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The kingdom's railway: two tracks side by side on a viaduct high enough to walk and drive under, from the siege works past
 * the depot inside the great gate to the yards of the forge and the smelters and on to the edge of the quarry. Each stop has
 * a platform that crosses the wall of its yard, a stair tower and a crane. The tracks are powered along their whole length.
 */
final class GRail {
    /** The line runs along v = BASE_V from the base, turns at u = LINE_U and goes on along that; DECK is the level of the tracks' bed. */
    static final int LINE_U = -225, BASE_V = 306, SMELT_V = -80, DECK = 15;
    private static final int START = 178, END = -134, STEP = 16;
    /** Length of the first leg to the corner and of the whole line. */
    private static final int TURN = START - LINE_U, LAST = BASE_V - END;

    private GRail() {
    }

    static void layout(GPlan p) {
        for (int t = 0; t < TURN - 3; t += 32) {
            int a = t, b = Math.min(TURN - 3, t + 32);
            p.add(GPart.local(p, "viaduct", START, BASE_V, 3, -3, a, 3, b - 1, true, c -> line(c, a, b, true)));
        }
        p.add(GPart.local(p, "viaduct bend", LINE_U, BASE_V, 0, 3, 3, true, GRail::bend));
        for (int t = 4; t <= LAST; t += 32) {
            int a = t, b = Math.min(LAST + 1, t + 32);
            p.add(GPart.local(p, "viaduct", LINE_U, BASE_V, 2, -3, a, 3, b - 1, true, c -> line(c, a, b, false)));
        }
        // the siege works open straight onto their platform
        stop(p, START - 158, true, -1, 0, 11, false);
        stop(p, START + 110, true, 1, 9, 14, true);
        stop(p, BASE_V, false, -1, 12, 12, true);
        stop(p, BASE_V - SMELT_V, false, 1, 6, 12, true);
        stop(p, BASE_V - END - 8, false, 1, 0, 7, true);
    }

    private static boolean pillar(GPlan p, int t, boolean first) {
        int u = first ? START - t : LINE_U, v = first ? BASE_V : BASE_V - t;
        if (Math.floorMod(t, STEP) != (first ? 0 : 8) || t < 0 || t > (first ? TURN - 8 : LAST)) return false;
        for (int o = -2; o <= 2; o += 2) if (p.road(first ? u : u + o, first ? v + o : v) < 2.5) return false;
        return true;
    }

    private static void line(GCanvas c, int from, int to, boolean first) {
        int end = first ? TURN - 3 : LAST;
        String along = "[shape=" + (c.axis('v') == 'z' ? "north_south" : "east_west") + "]";
        for (int t = from; t < to; t++) {
            int a = t, b = t;
            while (a > t - 40 && !pillar(c.p, a, first)) a--;
            while (b < t + 40 && !pillar(c.p, b, first)) b++;
            double span = (b - a) / 2.0, x = span == 0 ? 1 : (t - (a + b) / 2.0) / span;
            int under = DECK - 2 - (int) Math.round(5 * (1 - GCanvas.arc(x)));
            boolean leg = t - a <= 1 && pillar(c.p, a, first) || b - t <= 1 && pillar(c.p, b, first);
            for (int o = -2; o <= 2; o++) {
                int ao = Math.abs(o);
                for (int y = under; y < DECK; y++) c.b(o, y, t, y == DECK - 1 && ao == 2 ? "polished_tuff" : y == under && ao == 2 ? "tuff_bricks" : "@wall");
                if (leg) for (int y = under; y > c.ground(o, t) - 3; y--) c.b(o, y, t, y % 7 == 3 ? "polished_tuff" : "@wall");
                boolean power = t % 7 < 2;
                c.b(o, DECK, t, ao == 2 ? "polished_tuff" : ao == 1 ? power ? "redstone_block" : "spruce_planks" : t % 7 == 0 ? "waxed_cut_copper" : "polished_deepslate");
                for (int y = 1; y <= 4; y++) c.e(o, DECK + y, t);
                if (ao == 1) c.b(o, DECK + 1, t, power ? "powered_rail" + along.replace("]", ",powered=true]") : "rail" + along);
                if (ao == 2) {
                    c.b(o, DECK + 1, t, t % STEP == 0 ? "polished_blackstone_bricks" : "deepslate_brick_wall");
                    if (t % STEP == 0) c.lamp(o, DECK + 2, t, false, false);
                }
            }
            if (t == (first ? 0 : end)) for (int o = -1; o <= 1; o++) {
                c.b(o, DECK + 1, t, Math.abs(o) == 1 ? "waxed_copper_block" : "polished_blackstone_bricks");
                if (o == 0) c.b(o, DECK + 2, t, "deepslate_brick_slab[type=bottom]");
            }
        }
    }

    /** The quarter turn. Here u runs right and v toward the gate; the tracks come from the right and leave toward the back. */
    private static void bend(GCanvas c) {
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) {
            if (Math.abs(u) > 2 && !(u == 3 && Math.abs(v) <= 2) || Math.abs(v) > 2 && !(v == -3 && Math.abs(u) <= 2)) continue;
            boolean rim = u == -2 || v == 2 || u >= 2 && v <= -2;
            for (int y = Math.abs(u) <= 2 && Math.abs(v) <= 2 ? c.ground(u, v) - 3 : DECK - 4; y < DECK; y++) c.b(u, y, v, y == DECK - 1 && rim ? "polished_tuff" : "@wall");
            c.b(u, DECK, v, rim ? "polished_tuff" : "polished_deepslate");
            for (int y = 1; y <= 4; y++) c.e(u, DECK + y, v);
            if (rim) c.b(u, DECK + 1, v, "deepslate_brick_wall");
        }
        String x = c.axis('u') == 'z' ? "north_south" : "east_west", z = c.axis('v') == 'z' ? "north_south" : "east_west";
        for (int s = -1; s <= 1; s += 2) {
            // outer track turns at (-1, 1), inner at (1, -1)
            String a = c.dir(1), b = c.dir(2);
            String shape = a.equals("north") || a.equals("south") ? a + "_" + b : b + "_" + a;
            c.b(-s, DECK + 1, s, "rail[shape=" + shape + "]");
            for (int u = -s + 1; u <= 3; u++) c.b(u, DECK + 1, s, "rail[shape=" + x + "]");
            for (int v = s - 1; v >= -3; v--) c.b(-s, DECK + 1, v, "rail[shape=" + z + "]");
        }
    }

    private static void stop(GPlan p, int t, boolean first, int side, int reach, int half, boolean tower) {
        int far = tower ? 14 + reach + 6 : 22;
        p.add(GPart.local(p, "rail stop", first ? START : LINE_U, BASE_V, first ? 3 : 2, side > 0 ? 1 : -far, t - half - 2, side > 0 ? far : -1, t + half + 2, true, c -> stop(c.shift(-3 * side, 0, t, 0), side, reach == 0 ? 0 : reach + 3, half, tower)));
    }

    private static void stop(GCanvas c, int s, int reach, int half, boolean tower) {
        int f = DECK;
        // platform with its columns and roof
        for (int v = -half; v <= half; v++) for (int o = 5; o <= 10; o++) {
            c.b(o * s, f, v, o == 5 ? "waxed_cut_copper" : "@floor");
            c.b(o * s, f - 1, v, "@wall");
            boolean post = o == 10 && Math.floorMod(v + half, 6) == 0, open = Math.abs(v) <= 2;
            if (post) {
                for (int y = f - 2; y > c.ground(o * s, v) - 2; y--) c.b(o * s, y, v, "@wall");
                for (int y = f - 4; y < f - 1; y++) c.b((o - 1) * s, y, v, y > f - 4 || true ? "@wall" : "@wall");
            }
            for (int y = 1; y <= 8; y++) c.b(o * s, f + y, v, o == 10 && post && !open && y < 7 ? "stripped_dark_oak_log[axis=y]" : o == 10 && !open && y == 1 || Math.abs(v) == half && y == 1 && o > 5 ? "dark_oak_fence" : "minecraft:air");
            c.b(o * s, f + 7 - (10 - o) / 3, v, "waxed_weathered_cut_copper");
            if (o == 7 && Math.floorMod(v + half, 6) == 3) c.lamp(o * s, f + 5, v, false, true);
        }
        GMason.goods(c, s > 0 ? 7 : -9, f + 1, half - 2, 0);
        GMason.goods(c, s > 0 ? 7 : -9, f + 1, -half + 1, 1);
        c.b(9 * s, f + 1, 4, "bell[attachment=floor,facing=" + c.dir(0) + ",powered=false]");
        // the way over the wall
        // all the way to the wall of the siege works, whose door it meets
        int to = tower ? 10 + reach : 25;
        for (int o = 11; o <= to; o++) for (int v = -2; v <= 2; v++) {
            c.b(o * s, f, v, Math.abs(v) == 2 ? "waxed_cut_copper" : "spruce_planks");
            c.b(o * s, f - 1, v, Math.abs(v) == 2 ? "stripped_dark_oak_log[axis=" + c.axis('u') + "]" : "minecraft:air");
            for (int y = 1; y <= 4; y++) c.e(o * s, f + y, v);
            if (Math.abs(v) == 2) c.b(o * s, f + 1, v, "dark_oak_fence");
        }
        if (!tower) return;
        int m = (14 + reach) * s;
        for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) {
            double d = Math.hypot(u, v);
            if (d > 5.4) continue;
            c.leg(m + u, 0, v, "@rough");
            c.b(m + u, 0, v, "@floor");
            boolean door = u * s < 0 && Math.abs(v) <= 1;
            for (int y = 1; y <= f + 6; y++) {
                boolean way = door && (y <= 3 || y > f && y <= f + 3);
                c.b(m + u, y, v, d > 4.2 && !way ? y % 6 == 4 && (u == 0 || v == 0) ? "shroomlight" : y == f || y == f + 6 ? "polished_tuff" : "@wall" : "minecraft:air");
            }
            for (int y = 0; y <= 5; y++) if (d <= 5.6 - y) c.b(m + u, f + 7 + y, v, "waxed_weathered_cut_copper");
        }
        c.spiral(m, 0, 1.2, 4.2, 0, f, f / 2.0, s > 0 ? 0.5 : 0, "polished_deepslate");
        c.ring(m, 0, f + 6, 0, -1, 1.2, "polished_blackstone_bricks");
        // a landing at the head of the stair
        for (int u = 2; u <= 4; u++) for (int v = -1; v <= 0; v++) if (Math.hypot(u, v) <= 4.2) {
            c.b(m - u * s, f, v * s, "polished_deepslate");
            for (int y = 1; y <= 3; y++) c.e(m - u * s, f + y, v * s);
        }
        // the crane lets goods down behind the wall
        int cv = 5, tip = m - 2 * s;
        for (int y = f + 1; y <= f + 9; y++) c.b(10 * s, y, cv, "stripped_dark_oak_log[axis=y]");
        if (reach > 0) {
            for (int o = 8; o <= 14 + reach; o++) c.b(o * s, f + 9, cv + 2, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            c.b(10 * s, f + 9, cv + 1, "dark_oak_planks");
            c.b(10 * s, f + 9, cv, "dark_oak_planks");
            for (int y = 5; y < f + 9; y++) c.b((13 + reach) * s, y, cv + 2, "iron_chain[axis=y]");
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) c.b((13 + reach) * s + a, 4, cv + 2 + b, "spruce_planks");
            c.b((13 + reach) * s, 4, cv + 2, "waxed_copper_block");
        }
    }
}
