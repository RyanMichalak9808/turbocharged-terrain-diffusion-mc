package com.github.xandergos.terraindiffusionmc.ironspire;

/** The plain inside the ring: the road, the felled gardens, the steaming vents, the war camp and the riding pens. */
final class SGroundsV1 {
    /** Places of the vents: u, v and colour (0 red, 1 blue, 2 green). */
    static final int[][] VENTS = {{28, 60, 0}, {-30, 72, 1}, {34, 108, 2}, {-26, 118, 0}, {110, 20, 1}, {-112, 26, 2}, {118, -40, 0}, {-120, -44, 1}, {100, -72, 2}, {-98, -76, 0},
            {0, -58, 2}, {14, -118, 1}, {-12, -130, 0}, {36, 18, 1}, {-40, 22, 0}, {88, -108, 1}, {-90, -106, 2}, {130, 44, 0}, {-132, 50, 2}, {0, -96, 0}};

    private SGroundsV1() {
    }

    static void build(SCanvasV1 c) {
        c.home();
        road(c);
        camp(c);
        pens(c);
        for (int[] v : VENTS) vent(c, v[0], v[1], v[2]);
        gardens(c);
        posts(c);
    }

    private static void road(SCanvasV1 c) {
        int from = 30, to = SWallV1.GATE_IN - 1;
        for (int v = from; v <= to; v++) for (int u = -4; u <= 4; u++) c.b(u, 0, v, Math.abs(u) == 4 ? "polished_blackstone" : "@road");
        for (int v = from; v <= from + 3; v++) for (int u = -7; u <= 7; u++) c.b(u, 0, v, "@road");
        for (int s = -1; s <= 1; s += 2) for (int v = 36; v <= 132; v += 12) {
            c.box(6 * s, 1, v, 6 * s, 6, v, "polished_basalt[axis=y]");
            c.b(6 * s, 1, v, "chiseled_polished_blackstone");
            c.b(6 * s, 7, v, "chiseled_polished_blackstone");
            if (v < 132) for (int k = 1; k < 12; k++) {
                // the chains hang through a little between two pillars
                int y = k == 1 || k == 11 ? 6 : k == 2 || k == 10 ? 5 : 4;
                c.b(6 * s, y, v + k, "iron_chain[axis=" + c.axis('v') + "]");
                if (k == 1 || k == 2 || k == 10 || k == 9) c.b(6 * s, y - 1 + (k == 1 || k == 10 ? 0 : 1), v + k, "iron_chain[axis=" + (k == 1 || k == 10 ? "y" : c.axis('v')) + "]");
            }
        }
        // paved on through the slope outside
        for (int s = -1; s <= 1; s += 2) c.leg(5 * s, 1, SWallV1.GATE_OUT + 1, "@wall");
    }

    private static boolean keep(int u, int v) {
        double r = Math.hypot(u, v);
        if (r < 34 || r > 142 || Math.abs(u) <= 9 && v > 0) return false;
        for (int[] p : SPlanV1.PITS) if (Math.hypot(u - p[0], v - p[1]) < 15 || Math.abs(u - p[0]) < 8 && Math.abs(v - p[1] + 17) < 9) return false;
        if (Math.abs(u) > 34 && Math.abs(u) < 116 && v > 36 && v < 104) return false;
        for (int[] q : VENTS) if (Math.hypot(u - q[0], v - q[1]) < 6) return false;
        return Math.abs(v - 138) > 9 || Math.abs(Math.abs(u) - 34) > 9;
    }

    /** What is left of the gardens: hundreds of stumps, piles of logs, and a few dead trees. */
    private static void gardens(SCanvasV1 c) {
        for (int gu = -144; gu <= 144; gu += 6) for (int gv = -144; gv <= 144; gv += 6) {
            int u = gu + (int) (c.rnd(gu, gv, 41) * 4), v = gv + (int) (c.rnd(gu, gv, 42) * 4);
            float r = c.rnd(gu, gv, 43);
            if (!keep(u, v) || !keep(u + 4, v + 3) || !keep(u - 3, v - 3)) continue;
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
            } else if (r < 0.425) {
                int h = 6 + (int) (c.rnd(gu, gv, 45) * 5);
                c.box(u, 1, v, u, h, v, wood + "[axis=y]");
                for (int d = 0; d < 4; d++) {
                    int y = h - 1 - d, du = d == 1 ? 1 : d == 3 ? -1 : 0, dv = d == 0 ? 1 : d == 2 ? -1 : 0;
                    for (int k = 1; k <= 2 + d % 2; k++) c.log(u + du * k, y, v + dv * k, wood, du != 0 ? 'u' : 'v');
                }
            }
        }
    }

    private static void vent(SCanvasV1 c, int u, int v, int colour) {
        for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) {
            double r = Math.hypot(a, b);
            if (r > 3.3) continue;
            c.b(u + a, 0, v + b, r < 1.6 ? "polished_blackstone" : "@hot");
            c.b(u + a, -1, v + b, "blackstone");
            if (r > 1.5 && r <= 2.3) c.b(u + a, 1, v + b, "polished_blackstone_wall");
        }
        if (colour == 0) {
            // the smoke rises from a fire, the glow comes from the lava under it
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) c.b(u + a, 0, v + b, a == 0 && b == 0 ? "hay_block[axis=y]" : "magma_block");
            c.b(u, 1, v, "campfire[facing=" + c.dir(0) + ",lit=true,signal_fire=true,waterlogged=false]");
        } else if (colour == 1) {
            c.b(u, 0, v, "hay_block[axis=y]");
            c.b(u, 1, v, "soul_campfire[facing=" + c.dir(0) + ",lit=true,signal_fire=true,waterlogged=false]");
        } else {
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (a != 0 || b != 0) c.b(u + a, 0, v + b, "verdant_froglight[axis=y]");
            c.b(u, 1, v, "waxed_copper_grate[waterlogged=false]");
            c.b(u, 2, v, "copper_torch");
        }
    }

    /** Right of the road: tents in rows, racks of pikes, siege ladders and the armory. */
    private static void camp(SCanvasV1 c) {
        for (int u = 40; u <= 110; u++) for (int v = 40; v <= 100; v++) c.b(u, 0, v, c.rnd(u, v, 51) < 0.5 ? "coarse_dirt" : c.rnd(u, v, 52) < 0.5 ? "gravel" : "packed_mud");
        for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) tent(c, 48 + i * 14, 46 + j * 13, (i + j) % 3);
        for (int k = 0; k < 6; k++) {
            int v = 44 + k * 9;
            for (int o = 0; o < 4; o++) {
                c.b(86, 1, v + o, "dark_oak_fence");
                c.b(86, 2, v + o, "lightning_rod[facing=up,powered=false,waterlogged=false]");
            }
        }
        // siege ladders, ready to be carried to somebody's wall
        for (int k = 0; k < 3; k++) {
            int u = 92 + k * 6;
            c.box(u, 1, 44, u + 1, 1, 56, "stripped_spruce_log[axis=" + c.axis('v') + "]");
            for (int v = 45; v <= 55; v += 2) c.b(u, 2, v, "spruce_trapdoor[facing=" + c.dir(0) + ",half=bottom,open=false]");
        }
        // the armory, a stone hall with its door to the west side
        c.at(99, 0, 82, 3);
        for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) for (int y = 0; y <= 7; y++) {
            boolean wall = Math.abs(u) == 7 || Math.abs(v) == 7;
            c.b(u, y, v, y == 0 ? "@floor" : y == 7 ? "@floor" : wall ? "@wall" : "air");
            if (wall && y == 7 && (u + v & 1) == 0) c.b(u, 8, v, "@wall");
        }
        for (int u = -1; u <= 1; u++) c.clear(u, 1, 7, u, 3, 7);
        for (int u = -5; u <= 5; u++) {
            c.rack(u, 2, -6, 0, Math.floorMod(u, 2) == 0 ? "iron_sword,iron_spear,iron_axe" : "iron_helmet,iron_chestplate,shield");
        }
        c.chest(-5, 1, -6, 0, "armory");
        c.chest(5, 1, -6, 0, "armory");
        c.b(-6, 1, 0, "smithing_table");
        c.facing(6, 1, 0, "anvil", 0);
        c.b(0, 1, 0, "crafting_table");
        for (int s = -1; s <= 1; s += 2) c.fireLamp(3 * s, 6, 0, true);
        c.goal("armory", 0, 1, 4);
        c.home();
        c.goal("war camp", 44, 1, 72);
    }

    private static void tent(SCanvasV1 c, int cu, int cv, int kind) {
        String cloth = kind == 0 ? "black_wool" : kind == 1 ? "gray_wool" : "brown_wool";
        for (int v = -4; v <= 4; v++) for (int o = -3; o <= 3; o++) {
            int y = 5 - Math.abs(o);
            c.b(cu + o, y, cv + v, cloth);
            if (Math.abs(o) < 3) c.b(cu + o, y - 1, cv + v, cloth);
            for (int k = 1; k < (Math.abs(o) < 3 ? y - 1 : y); k++) c.b(cu + o, k, cv + v, v == 4 && Math.abs(o) > 0 || v == -4 && o == 0 || Math.abs(o) == 3 ? cloth : "air");
        }
        for (int v = -4; v <= 4; v += 8) c.clear(cu, 1, cv + v, cu, 3, cv + v);
        for (int s = -1; s <= 1; s += 2) for (int v = -2; v <= 2; v += 4) c.b(cu + 2 * s, 1, cv + v, "hay_block[axis=" + c.axis('v') + "]");
        c.barrel(cu + 2, 1, cv, null);
    }

    /** Left of the road: the pens of the dead horses. */
    private static void pens(SCanvasV1 c) {
        for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
            int u0 = -106 + i * 34, v0 = 44 + j * 28;
            for (int u = u0; u <= u0 + 26; u++) for (int v = v0; v <= v0 + 20; v++) {
                boolean rim = u == u0 || u == u0 + 26 || v == v0 || v == v0 + 20;
                c.b(u, 0, v, c.rnd(u, v, 53) < 0.6 ? "coarse_dirt" : "packed_mud");
                if (rim) c.b(u, 1, v, "dark_oak_fence");
            }
            c.b(u0 + 13, 1, v0, "dark_oak_fence_gate[facing=" + c.dir(0) + ",open=false,powered=false,in_wall=false]");
            // a roof on posts over the feed
            for (int u = u0 + 2; u <= u0 + 10; u++) for (int v = v0 + 14; v <= v0 + 18; v++) {
                boolean post = (u == u0 + 2 || u == u0 + 10) && (v == v0 + 14 || v == v0 + 18);
                if (post) c.box(u, 1, v, u, 3, v, "dark_oak_log[axis=y]");
                c.b(u, 4, v, "dark_oak_slab[type=bottom]");
            }
            for (int u = u0 + 4; u <= u0 + 8; u += 2) c.b(u, 1, v0 + 17, "hay_block[axis=y]");
            c.b(u0 + 20, 1, v0 + 17, "water_cauldron[level=3]");
            for (int k = 0; k < 2; k++) c.being(u0 + 8 + k * 10, 1, v0 + 8, "horse", "pens");
        }
    }

    private static void posts(SCanvasV1 c) {
        for (int v = 42; v <= 126; v += 14) for (int s = -1; s <= 1; s += 2) c.being(3 * s, 1, v, v % 28 == 0 ? "sword" : "foot", "grounds");
        for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) c.being(55 + i * 14 - 14 * (i / 2), 1, 52 + j * 13, (i + j) % 4 == 3 ? "crossbow" : "foot", "grounds");
        for (int s = -1; s <= 1; s += 2) {
            c.being(3 * s, 1, 34, "tank", "grounds");
            c.being(26 * s, 1, -40, "foot", "grounds");
            c.being(112 * s, 1, 0, "foot", "grounds");
            c.being(116 * s, 1, -20, "sword", "grounds");
            c.being(20 * s, 1, -124, "foot", "grounds");
            c.being(104 * s, 1, -84, "foot", "grounds");
            c.being(124 * s, 1, 62, "archer", "grounds");
        }
        for (int[] p : SPlanV1.PITS) c.being(p[0] + 13, 1, p[1] + 6, "foot", "grounds");
        c.being(99, 1, 84, "tank", "grounds");
    }
}
