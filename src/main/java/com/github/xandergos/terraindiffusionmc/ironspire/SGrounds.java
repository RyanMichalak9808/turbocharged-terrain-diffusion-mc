package com.github.xandergos.terraindiffusionmc.ironspire;

import java.util.ArrayList;
import java.util.List;

/**
 * The plain inside the ring: paved roads like the spokes of a wheel with chained pillars beside them, low domes over the
 * shafts like a field of graves, steaming vents, what is left of the gardens, and the army's camps and yards.
 */
final class SGrounds {
    /** Radius of the ring road, and half the widths of the roads. */
    static final int RING_ROAD = 250;
    private static final double MAIN = 6, SIDE = 4;
    /** Where the big yards are: u, v, radius. */
    static final int[][] YARDS = {{135, 325, 78}, {-135, 325, 78}, {330, 135, 66}, {-345, 135, 72}, {325, -135, 46}, {-325, -135, 62}, {SDeep.CHASMS[0][0], SDeep.CHASMS[0][1], 44}, {SDeep.CHASMS[1][0], SDeep.CHASMS[1][1], 44}};
    /** Vents: u, v, colour (0 red, 1 blue, 2 green). Domes: u, v, radius, kind (0 blocked, 1 vent, 2 a way down). */
    static final int[][] VENTS, DOMES;

    static {
        List<int[]> domes = new ArrayList<>(), vents = new ArrayList<>();
        for (int[] w : SDeep.WELLS) domes.add(new int[]{w[0], w[1], 8, 2});
        for (int i = 0; domes.size() < 54 && i < 900; i++) {
            double a = i * 2.399963, r = 104 + 340 * Math.sqrt((i % 200 + 0.5) / 200);
            int u = (int) Math.round(Math.sin(a) * r), v = (int) Math.round(Math.cos(a) * r), R = 6 + i % 3;
            if (taken(u, v, R + 3) || near(domes, u, v, 27)) continue;
            domes.add(new int[]{u, v, R, domes.size() % 2});
        }
        for (int i = 0; vents.size() < 80 && i < 2000; i++) {
            double a = i * 2.399963 + 1, r = 94 + 366 * Math.sqrt((i % 400 + 0.5) / 400);
            int u = (int) Math.round(Math.sin(a) * r), v = (int) Math.round(Math.cos(a) * r);
            if (taken(u, v, 5) || near(domes, u, v, 15) || near(vents, u, v, 18)) continue;
            vents.add(new int[]{u, v, vents.size() % 3});
        }
        DOMES = domes.toArray(new int[0][]);
        VENTS = vents.toArray(new int[0][]);
    }

    private SGrounds() {
    }

    private static boolean near(List<int[]> all, int u, int v, int d) {
        for (int[] q : all) if (Math.hypot(u - q[0], v - q[1]) < d) return true;
        return false;
    }

    /** Distance from the nearest edge of a road, negative on it. */
    static double road(double u, double v) {
        double r = Math.hypot(u, v), best = Math.abs(r - RING_ROAD) - SIDE;
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4, along = u * Math.sin(a) + v * Math.cos(a), side = Math.abs(u * Math.cos(a) - v * Math.sin(a));
            if (along > 0) best = Math.min(best, side - (k == 0 ? MAIN : SIDE));
        }
        return best;
    }

    /** Whether something else is already there: roads, yards, pits, the tower and the wall. */
    private static boolean taken(int u, int v, int size) {
        double r = Math.hypot(u, v);
        if (r < STower.DAIS + size + 2 || r > SPlan.RING_IN - size - 3 || road(u, v) < size + 4) return true;
        for (int[] y : YARDS) if (Math.hypot(u - y[0], v - y[1]) < y[2] + size) return true;
        for (int[] p : SDeep.PITS) if (Math.hypot(u - p[0], v - p[1]) < 18 + size) return true;
        return SDeep.RAMP_TO + 6 + size > u && u > SDeep.RAMP_TO - 40 - size && Math.abs(v - SDeep.RAMP_V) < 8 + size;
    }

    // ---- roads ----

    static void roads(SCanvas c) {
        c.home();
        for (int u = -SPlan.RING_IN; u <= SPlan.RING_IN; u++) for (int v = -SPlan.RING_IN; v <= SPlan.RING_IN; v++) {
            double r = Math.hypot(u, v), d;
            if (r <= STower.DAIS || r >= SPlan.RING_IN || (d = road(u, v)) > 0.5) continue;
            c.b(u, 0, v, d > -0.6 ? "polished_blackstone" : d > -1.6 ? "polished_deepslate" : "@road");
        }
        for (int v = 440; v <= SWall.GATE_IN; v++) for (int u = -6; u <= 6; u++) c.b(u, 0, v, "@road");
        for (int u = -6; u <= 6; u++) for (int v = SWall.GATE_OUT; v <= SPlan.LEVEL; v++) c.b(u, 0, v, "@road");
        for (int k = 0; k < 8; k++) for (int s = -1; s <= 1; s += 2) {
            double a = k * Math.PI / 4, side = (k == 0 ? MAIN : SIDE) + 2.5;
            int[] last = null;
            for (int r = 98; r <= 454; r += 16) {
                if (Math.abs(r - RING_ROAD) < 11) {
                    last = null;
                    continue;
                }
                int u = (int) Math.round(Math.sin(a) * r + Math.cos(a) * side * s), v = (int) Math.round(Math.cos(a) * r - Math.sin(a) * side * s);
                pillar(c, u, v, k % 3);
                if (last != null) chain(c, last[0], last[1], u, v);
                last = new int[]{u, v};
            }
        }
        c.goal("ring road", 0, 1, -RING_ROAD);
    }

    /** Marble, copper or iron, one kind to a road. */
    private static void pillar(SCanvas c, int u, int v, int kind) {
        String body = kind == 0 ? "quartz_pillar[axis=y]" : kind == 1 ? "waxed_weathered_cut_copper" : "iron_block", cap = kind == 0 ? "chiseled_quartz_block" : kind == 1 ? "waxed_weathered_chiseled_copper" : "polished_blackstone";
        for (int y = 1; y <= 8; y++) c.b(u, y, v, y == 1 || y == 8 ? cap : body);
        c.b(u, 9, v, "polished_blackstone_slab[type=bottom,waterlogged=false]");
    }

    private static void chain(SCanvas c, int u0, int v0, int u1, int v1) {
        int n = Math.max(Math.abs(u1 - u0), Math.abs(v1 - v0));
        boolean alongU = Math.abs(u1 - u0) >= Math.abs(v1 - v0);
        int pu = u0, pv = v0, py = 7;
        for (int k = 1; k < n; k++) {
            double t = k / (double) n;
            int u = (int) Math.round(u0 + (u1 - u0) * t), v = (int) Math.round(v0 + (v1 - v0) * t), y = (int) Math.round(7 - 4 * (1 - Math.pow(2 * t - 1, 2)) * 0.9);
            if (c.drawn(u, y, v) == null) c.b(u, y, v, "iron_chain[axis=" + c.axis(alongU ? 'u' : 'v') + "]");
            for (int w = Math.min(y, py) + (y < py ? 1 : 0); w < Math.max(y, py); w++) if (c.drawn(pu, w, pv) == null) c.b(pu, w, pv, "iron_chain[axis=y]");
            pu = u;
            pv = v;
            py = y;
        }
    }

    // ---- gardens ----

    private static boolean keep(int u, int v) {
        if (taken(u, v, 2)) return false;
        for (int[] d : DOMES) if (Math.hypot(u - d[0], v - d[1]) < d[2] + 6) return false;
        for (int[] q : VENTS) if (Math.hypot(u - q[0], v - q[1]) < 7) return false;
        return true;
    }

    /** What is left of the gardens: stumps, piles of logs, and a few dead trees. */
    static void gardens(SCanvas c) {
        c.home();
        for (int gu = -462; gu <= 462; gu += 8) for (int gv = -462; gv <= 462; gv += 8) {
            int u = gu + (int) (c.rnd(gu, gv, 41) * 5), v = gv + (int) (c.rnd(gu, gv, 42) * 5);
            float r = c.rnd(gu, gv, 43);
            if (r > 0.45 || !keep(u, v) || !keep(u + 4, v + 3) || !keep(u - 3, v - 3)) continue;
            String wood = c.rnd(gu, gv, 44) < 0.6 ? "dark_oak_log" : "spruce_log";
            if (r < 0.34) {
                c.b(u, 1, v, wood + "[axis=y]");
                if (r < 0.06) c.box(u, 1, v, u + 1, 1, v + 1, wood + "[axis=y]");
            } else if (r < 0.40) {
                char a = r < 0.37 ? 'u' : 'v';
                for (int k = 0; k < 5; k++) {
                    for (int n = 0; n < 3; n++) c.log(a == 'u' ? u + k - 2 : u + n - 1, 1, a == 'u' ? v + n - 1 : v + k - 2, wood, a);
                    c.log(a == 'u' ? u + k - 2 : u, 2, a == 'u' ? v : v + k - 2, wood, a);
                }
            } else {
                int h = 6 + (int) (c.rnd(gu, gv, 45) * 6);
                c.box(u, 1, v, u, h, v, wood + "[axis=y]");
                for (int d = 0; d < 4; d++) {
                    int y = h - 1 - d, du = d == 1 ? 1 : d == 3 ? -1 : 0, dv = d == 0 ? 1 : d == 2 ? -1 : 0;
                    for (int k = 1; k <= 2 + d % 2; k++) c.log(u + du * k, y, v + dv * k, wood, du != 0 ? 'u' : 'v');
                }
            }
        }
        // people on the roads and between the domes
        for (int v = 110; v <= 440; v += 36) for (int s = -1; s <= 1; s += 2) c.being(4 * s, 1, v, v % 72 == 38 ? "sword" : "foot", "grounds");
        for (int k = 1; k < 8; k++) for (int r = 150; r <= 430; r += 140) {
            double a = k * Math.PI / 4;
            c.being((int) Math.round(Math.sin(a) * r), 1, (int) Math.round(Math.cos(a) * r), r == 290 ? "sword" : k % 2 == 0 ? "foot" : "archer", "grounds");
        }
        for (int s = -1; s <= 1; s += 2) c.being(5 * s, 1, 78, "tank", "grounds");
    }

    static void vents(SCanvas c) {
        c.home();
        for (int[] v : VENTS) vent(c, v[0], v[1], v[2]);
    }

    private static void vent(SCanvas c, int u, int v, int colour) {
        for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) {
            double r = Math.hypot(a, b);
            if (r > 3.3) continue;
            c.b(u + a, 0, v + b, r < 1.6 ? "polished_blackstone" : "@hot");
            c.b(u + a, -1, v + b, "blackstone");
            if (r > 1.5 && r <= 2.3) c.b(u + a, 1, v + b, "polished_blackstone_wall");
        }
        glow(c, u, 0, v, colour);
    }

    /** The smoke rises from a fire, the glow comes from what lies round it. */
    private static void glow(SCanvas c, int u, int y, int v, int colour) {
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (a != 0 || b != 0) c.b(u + a, y, v + b, colour == 0 ? "magma_block" : colour == 1 ? "sea_lantern" : "verdant_froglight[axis=y]");
        c.b(u, y, v, "hay_block[axis=y]");
        c.b(u, y + 1, v, (colour == 1 ? "soul_campfire" : "campfire") + "[facing=" + c.dir(0) + ",lit=true,signal_fire=true,waterlogged=false]");
    }

    // ---- the domes ----

    /** A low dome over a shaft: a way down, a vent, or one that was walled up. */
    static void dome(SCanvas c, int i) {
        int[] d = DOMES[i];
        int R = d[2], kind = d[3], turn = Math.floorMod(Math.round((float) (Math.atan2(-d[0], -d[1]) / Math.PI * 2)), 4);
        c.at(d[0], 0, d[1], kind == 2 ? SDeep.WELLS[i][2] : turn);
        boolean way = kind == 2;
        for (int u = -R - 1; u <= R + 1; u++) for (int v = -R - 1; v <= R + 1; v++) {
            double r = Math.hypot(u, v);
            if (r > R + 1.3 || way && Math.max(Math.abs(u), Math.abs(v)) <= 4) continue;
            c.b(u, 0, v, r > R - 1 ? "polished_deepslate" : "@floor");
            int top = (int) Math.round((way ? 7 : R * 0.72) * Math.sqrt(Math.max(0, 1 - Math.pow(r / (R + 0.9), 2)))) + (way ? 1 : 0);
            int in = r > R - 1.2 ? 0 : (int) Math.round((way ? 6 : (R - 1.4) * 0.66) * Math.sqrt(Math.max(0, 1 - Math.pow(r / (R - 0.9), 2))));
            for (int y = Math.max(1, in + 1); y <= Math.max(top, r <= R + 0.5 ? 1 : 0); y++) c.b(u, y, v, c.rnd(u * 3 + y, v, 54) < 0.25 ? "tuff" : "@rough");
        }
        if (way) {
            SDeep.head(c, i);
            return;
        }
        if (kind == 1) {
            // open at the top, a shaft below, and its glow on the stone
            for (int u = -R; u <= R; u++) for (int v = -R; v <= R; v++) {
                double r = Math.hypot(u, v);
                if (r <= 2.3) for (int y = -13; y <= R; y++) if (y <= 0 || c.drawn(u, y, v) != null) c.e(u, y, v);
                if (r > 2.3 && r <= 3.6) for (int y = -14; y <= 0; y++) c.b(u, y, v, "@deep");
                if (r <= 3.6) c.b(u, -14, v, "@deep");
                if (r <= 2.3 && r > 1.5) c.b(u, 0, v, "waxed_oxidized_copper_grate[waterlogged=false]");
            }
            for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) c.b(u, 0, v, "waxed_oxidized_copper_grate[waterlogged=false]");
            glow(c, 0, -12, 0, Math.floorMod(d[0] + d[1], 3));
        } else {
            // walled up, and somebody tried to get in
            for (int y = 1; y <= 3; y++) for (int u = -1; u <= 1; u++) for (int v = R - 1; v <= R + 1; v++) c.b(u, y, v, y == 3 && v == R + 1 ? "polished_deepslate" : "cobbled_deepslate");
            if (c.rnd(3, 5, 55) < 0.4) c.b(1, 1, R + 1, "cobbled_deepslate_slab[type=bottom,waterlogged=false]");
        }
    }

    // ---- camps and yards ----

    private static void ground(SCanvas c, int R) {
        for (int u = -R; u <= R; u++) for (int v = -R; v <= R; v++) {
            double r = Math.hypot(u, v);
            if (r < R - 6 * c.rnd(u, v, 50) && !shaft(c, u, v)) {
                double n = 0.8 * c.p.noise(c.x(u, v) / 7.0, c.z(u, v) / 7.0, 51) + 0.2 * c.rnd(u, v, 52);
                c.b(u, 0, v, n < 0.33 ? "gravel" : n < 0.6 ? "coarse_dirt" : "packed_mud");
            }
        }
    }

    private static boolean shaft(SCanvas c, int u, int v) {
        int pu = c.p.u(c.x(u, v), c.z(u, v)), pv = c.p.v(c.x(u, v), c.z(u, v));
        for (int[] w : SDeep.WELLS) if (Math.max(Math.abs(pu - w[0]), Math.abs(pv - w[1])) <= 4) return true;
        return false;
    }

    /** Tents in rows around fires, racks of pikes, and an armory of stone. */
    static void camp(SCanvas c) {
        c.at(YARDS[0][0], 0, YARDS[0][1], 0);
        ground(c, 76);
        int n = 0;
        for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) {
            int u = i * 17, v = j * 16;
            if (Math.hypot(Math.abs(u) + 4, Math.abs(v) + 5) > 74 || Math.abs(i) <= 1 && Math.abs(j) == 0) continue;
            tent(c, u, v, (i + 2 * j + 9) % 3);
            if (n % 3 == 0) c.being(u + 7, 1, v, n % 4 == 3 ? "crossbow" : "foot", "grounds");
            n++;
        }
        fire(c, -6, 0);
        fire(c, 8, 2);
        c.being(0, 1, 4, "tank", "grounds");
        c.goal("war camp", 0, 1, 2);
    }

    /** A second camp and the yard where they are drilled. */
    static void drill(SCanvas c) {
        c.at(YARDS[1][0], 0, YARDS[1][1], 0);
        ground(c, 76);
        for (int i = -3; i <= 3; i++) for (int j = 0; j < 2; j++) if (Math.hypot(i * 17 + 4, 42 + j * 15) < 73) {
            tent(c, i * 17, 38 + j * 15, (i + j + 6) % 3);
            tent(c, i * 17, -38 - j * 15, (i + j + 7) % 3);
        }
        for (int u = -40; u <= 40; u++) for (int v = -22; v <= 22; v++) if ((Math.abs(u) == 40 || Math.abs(v) == 22) && Math.abs(u) > 3 && Math.abs(v) > 3) c.b(u, 1, v, "dark_oak_fence");
        for (int i = -3; i <= 3; i++) {
            // straw men to cut at, targets to shoot at
            c.b(i * 9, 1, -12, "dark_oak_fence");
            c.b(i * 9, 2, -12, "hay_block[axis=y]");
            c.b(i * 9, 3, -12, "carved_pumpkin[facing=" + c.dir(0) + "]");
            c.b(i * 9, 1, 18, "hay_block[axis=y]");
            c.b(i * 9, 2, 18, "target");
            if (i % 2 == 0) c.being(i * 9, 1, -8, i == 0 ? "sword" : "foot", "grounds");
            else c.being(i * 9, 1, 2, "archer", "grounds");
        }
        hall(c, 56, 0, 3, 7, 7);
        c.being(0, 1, 0, "tank", "grounds");
        c.goal("drill yard", 0, 1, -2);
        c.goal("camp armory", 53, 1, 0);
    }

    private static void fire(SCanvas c, int u, int v) {
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) c.b(u + a, 0, v + b, "cobbled_deepslate");
        c.b(u, 1, v, "campfire[facing=" + c.dir(0) + ",lit=true,signal_fire=false,waterlogged=false]");
        for (int s = -1; s <= 1; s += 2) c.log(u + 3 * s, 1, v, "dark_oak_log", 'v');
    }

    /** A small stone armory with its door to the right of where it is turned. */
    private static void hall(SCanvas c, int cu, int cv, int turn, int ru, int rv) {
        for (int u = -ru; u <= ru; u++) for (int v = -rv; v <= rv; v++) for (int y = 0; y <= 7; y++) {
            boolean wall = Math.abs(u) == ru || Math.abs(v) == rv;
            if (y == 0 || y == 7) c.b(cu + u, y, cv + v, "@floor");
            else if (wall && !(u == -ru && Math.abs(v) <= 1 && y <= 3)) c.b(cu + u, y, cv + v, "@wall");
            if (wall && y == 7 && (u + v & 1) == 0) c.b(cu + u, 8, cv + v, "@wall");
        }
        for (int v = -5; v <= 5; v++) c.rack(cu + ru - 1, 2, cv + v, 3, Math.floorMod(v, 2) == 0 ? "iron_sword,iron_spear,iron_axe" : "iron_helmet,iron_chestplate,shield");
        for (int s = -1; s <= 1; s += 2) {
            c.chest(cu + ru - 1, 1, cv + 6 * s, 3, "armory");
            c.fireLamp(cu, 6, cv + 3 * s, true);
            STower.stand(c, cu + 2, cv + 4 * s);
            STower.stand(c, cu - 2, cv + 5 * s);
        }
        c.b(cu, 1, cv - 6, "smithing_table");
        c.facing(cu, 1, cv + 6, "anvil", 0);
    }

    private static void tent(SCanvas c, int cu, int cv, int kind) {
        String cloth = kind == 0 ? "black_wool" : kind == 1 ? "gray_wool" : "brown_wool";
        for (int v = -4; v <= 4; v++) for (int o = -3; o <= 3; o++) {
            int y = 5 - Math.abs(o);
            c.b(cu + o, y, cv + v, cloth);
            if (Math.abs(o) < 3) c.b(cu + o, y - 1, cv + v, cloth);
            for (int k = 1; k < (Math.abs(o) < 3 ? y - 1 : y); k++) if (v == 4 && Math.abs(o) > 0 || v == -4 && o == 0 || Math.abs(o) == 3) c.b(cu + o, k, cv + v, cloth);
        }
        for (int v = -4; v <= 4; v += 8) c.clear(cu, 1, cv + v, cu, 3, cv + v);
        for (int s = -1; s <= 1; s += 2) for (int v = -2; v <= 2; v += 4) c.b(cu + 2 * s, 1, cv + v, "hay_block[axis=" + c.axis('v') + "]");
        c.barrel(cu + 2, 1, cv, c.rnd(cu, cv, 56) < 0.1 ? "stores" : null);
    }

    /** Towers on wheels, a ram, ladders and stacks of timber. */
    static void siege(SCanvas c) {
        c.at(YARDS[2][0], 0, YARDS[2][1], 0);
        ground(c, 64);
        for (int k = 0; k < 3; k++) {
            int u = -34 + k * 24, v = -18, high = 24 - k * 7;
            for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) for (int y = 2; y <= high; y++) {
                boolean post = Math.abs(a) == 4 && Math.abs(b) == 4, rim = Math.max(Math.abs(a), Math.abs(b)) == 4, deck = y % 6 == 2;
                if (post) c.b(u + a, y, v + b, "dark_oak_log[axis=y]");
                else if (deck && !(a == 2 && b == 2 && y > 2)) c.b(u + a, y, v + b, "@plank");
                else if (rim && y < high - 4 - 3 * c.rnd(u + a, v + b, 57) && !(b == 4 && Math.abs(a) <= 1 && y <= 5)) c.b(u + a, y, v + b, "spruce_planks");
            }
            for (int y = 3; y <= high - high % 6 + 2 && y <= high; y++) c.facing(u + 2, y, v + 2, "ladder[waterlogged=false,", 2);
            for (int y = 3; y <= high - high % 6 + 2 && y <= high; y++) c.b(u + 2, y, v + 3, "spruce_planks");
            for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) for (int o = -1; o <= 1; o++) for (int y = 0; y <= 2; y++) c.b(u + 5 * a, y + 1, v + 3 * b + o, y == 1 && o == 0 ? "iron_block" : "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            for (int a = -1; a <= 1; a++) c.step(u + a, 1, v + 6, "spruce", 2);
            for (int a = -1; a <= 1; a++) c.step(u + a, 2, v + 5, "spruce", 2);
            for (int a = -1; a <= 1; a++) c.b(u + a, 1, v + 5, "spruce_planks");
            c.goal("siege tower " + k, u, 3, v);
        }
        // the ram under its roof
        for (int v = -9; v <= 9; v++) {
            for (int s = -1; s <= 1; s += 2) {
                if (Math.abs(v) % 6 == 0) c.box(3 * s + 4, 1, 26 + v, 3 * s + 4, 5, 26 + v, "dark_oak_log[axis=y]");
                for (int k = 0; k < 4; k++) c.b(4 + s * (4 - k), 6 + k, 26 + v, c.stairs("dark_oak", s > 0 ? 3 : 1, false));
            }
            c.b(4, 10, 26 + v, "dark_oak_slab[type=bottom,waterlogged=false]");
            c.box(4, 3, 26 + v, 4, 3, 26 + v, v > 7 ? "iron_block" : "stripped_spruce_log[axis=" + c.axis('v') + "]");
            if (v == -6 || v == 6) c.chain(4, 4, 9, 26 + v);
        }
        for (int k = 0; k < 5; k++) {
            int u = -44 + k * 6;
            c.box(u, 1, 20, u + 1, 1, 34, "stripped_spruce_log[axis=" + c.axis('v') + "]");
            for (int v = 21; v <= 33; v += 2) c.b(u, 2, v, "spruce_trapdoor[facing=" + c.dir(0) + ",half=bottom,open=false,powered=false,waterlogged=false]");
        }
        for (int k = 0; k < 6; k++) for (int v = 18; v <= 26; v++) for (int y = 1; y <= 3; y++) c.log(30 + k, y, v, k % 2 == 0 ? "dark_oak_log" : "spruce_log", 'v');
        for (int[] q : new int[][]{{-20, 6}, {0, 6}, {20, 8}, {-34, 14}, {-12, 42}}) c.being(q[0], 1, q[1], q[0] == 0 ? "tank" : "foot", "grounds");
        c.goal("siege yard", 0, 1, 8);
    }

    /** Pens of the dead horses over the stables, with a gap where the ramp comes up. */
    static void pens(SCanvas c) {
        c.at(YARDS[3][0], 0, YARDS[3][1], 0);
        ground(c, 62);
        for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) {
            int u0 = -46 + i * 32, v0 = j == 0 ? -40 : 22;
            for (int u = u0; u <= u0 + 26; u++) for (int v = v0; v <= v0 + 20; v++) {
                boolean rim = u == u0 || u == u0 + 26 || v == v0 || v == v0 + 20;
                if (rim) c.b(u, 1, v, "dark_oak_fence");
            }
            c.b(u0 + 13, 1, j == 0 ? v0 + 20 : v0, "dark_oak_fence_gate[facing=" + c.dir(0) + ",open=false,powered=false,in_wall=false]");
            for (int u = u0 + 2; u <= u0 + 10; u++) for (int v = v0 + 8; v <= v0 + 12; v++) {
                boolean post = (u == u0 + 2 || u == u0 + 10) && (v == v0 + 8 || v == v0 + 12);
                if (post) c.box(u, 1, v, u, 3, v, "dark_oak_log[axis=y]");
                c.b(u, 4, v, "dark_oak_slab[type=bottom,waterlogged=false]");
            }
            for (int u = u0 + 4; u <= u0 + 8; u += 2) c.b(u, 1, v0 + 11, "hay_block[axis=y]");
            c.b(u0 + 20, 1, v0 + 16, "water_cauldron[level=3]");
            for (int k = 0; k < 2; k++) c.being(u0 + 16 + k * 6, 1, v0 + 6 + k * 5, "horse", "pens");
        }
        for (int[] q : new int[][]{{-30, 0}, {0, 2}, {30, -2}, {44, 10}}) c.being(q[0], 1, q[1], q[0] == 0 ? "tank" : "foot", "grounds");
        c.goal("pens", 0, 1, -8);
    }

    /** A sunken ring of sand with seats round it, where the beasts are set on each other. */
    static void arena(SCanvas c) {
        c.at(YARDS[4][0], 0, YARDS[4][1], 1);
        for (int u = -42; u <= 42; u++) for (int v = -42; v <= 42; v++) {
            double r = Math.hypot(u, v);
            if (r > 41) continue;
            boolean way = Math.abs(u) <= 2 && v > 0;
            if (r < 24) {
                c.b(u, 0, v, c.rnd(u, v, 58) < 0.15 ? "red_sand" : c.rnd(u, v, 59) < 0.3 ? "gravel" : "sand");
                c.b(u, -1, v, "sandstone");
            } else {
                int h = way ? 0 : r < 26 ? 4 : Math.min(8, 4 + (int) ((r - 26) / 2.5)) - (r > 39 ? -2 : 0);
                for (int y = 0; y <= h; y++) c.b(u, y, v, y == h && h > 0 ? "polished_deepslate" : "@rough");
                if (r < 25 && !way) c.b(u, 5, v, "iron_bars");
            }
        }
        for (int u = -2; u <= 2; u++) for (int y = 1; y <= 4; y++) if (Math.abs(u) == 2 || y == 4) c.b(u, y, 25, "iron_block");
        // a stair to the seats beside the way in
        for (int k = 1; k <= 8; k++) for (int w = 0; w < 2; w++) {
            int u = 4 + k;
            c.clear(u, k + 1, 41 + w, u, k + 4, 41 + w);
            for (int y = 1; y < k; y++) c.b(u, y, 41 + w, "@rough");
            c.step(u, k, 41 + w, "polished_deepslate", 1);
        }
        for (int k = 0; k < 4; k++) for (int v = 37; v <= 42; v++) {
            for (int y = 1; y <= 8; y++) c.b(13 + k, y, v, y == 8 ? "polished_deepslate" : "@rough");
            c.clear(13 + k, 9, v, 13 + k, 12, v);
        }
        for (int[] q : new int[][]{{8, 8}, {-8, -6}}) c.being(q[0], 1, q[1], "beast", "grounds");
        c.goal("arena", 0, 1, 10);
        c.goal("arena seats", 14, 9, 40);
    }

    /** Houses of the men who lived here before: roofless, black with soot. */
    static void ruins(SCanvas c) {
        c.at(YARDS[5][0], 0, YARDS[5][1], 0);
        int[][] houses = {{-34, -24, 7, 6}, {0, -32, 6, 8}, {32, -20, 8, 6}, {-38, 14, 6, 7}, {0, 4, 9, 7}, {34, 18, 6, 6}, {-10, 38, 7, 5}, {22, 42, 5, 6}};
        for (int[] h : houses) for (int u = -h[2]; u <= h[2]; u++) for (int v = -h[3]; v <= h[3]; v++) {
            int pu = h[0] + u, pv = h[1] + v;
            boolean wall = Math.abs(u) == h[2] || Math.abs(v) == h[3];
            c.b(pu, 0, pv, c.rnd(pu, pv, 46) < 0.4 ? "cobblestone" : c.rnd(pu, pv, 47) < 0.5 ? "coarse_dirt" : "mossy_cobblestone");
            if (!wall || v == h[3] && Math.abs(u) <= 1) continue;
            int top = (int) (6.5 * c.p.noise((pu + YARDS[5][0]) / 3.0, pv / 3.0, 48));
            boolean post = Math.abs(u) == h[2] && Math.abs(v) == h[3];
            for (int y = 1; y <= (post ? top + 2 : top); y++) c.b(pu, y, pv, post ? "dark_oak_log[axis=y]" : y < 3 ? "cobblestone" : c.rnd(pu, pv + y, 49) < 0.6 ? "stripped_oak_log[axis=y]" : "black_terracotta");
        }
        for (int[] h : houses) {
            c.box(h[0] - h[2] + 1, 1, h[1] - 1, h[0] - h[2] + 1, 4, h[1] + 1, "bricks");
            c.b(h[0] + h[2] - 2, 1, h[1] - h[3] + 2, "barrel[facing=up,open=false]" + (h[2] == 8 ? "#loot/stores" : ""));
        }
        c.box(14, 1, 20, 17, 1, 23, "cobblestone");
        c.box(15, 0, 21, 16, 1, 22, "water_cauldron[level=3]");
        for (int[] q : new int[][]{{-20, 0}, {16, -4}, {12, 30}, {-24, 30}}) c.being(q[0], 1, q[1], q[0] > 0 ? "sword" : "foot", "grounds");
        c.goal("old houses", 16, 1, 0);
    }
}
