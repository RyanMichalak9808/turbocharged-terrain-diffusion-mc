package com.github.xandergos.terraindiffusionmc.ironspire;

/**
 * Below the plain: a great cavern of wheels and hammers, four pits with forge caves, two breeding pits open to the sky, the
 * stables with their ramp, a hidden laboratory, a row of armories, the tunnels between them, and under the tower the prison,
 * the treasury and rooms nobody talks about.
 */
final class SDeep {
    /** Floor under the tower, and the floor of the caves two blocks below it. */
    private static final int F = SPlan.DEEP, C = F - 2;
    /** Middles of the four pits. */
    static final int[][] PITS = {{150, -62}, {-150, -62}, {62, -150}, {-62, -150}};
    private static final int PIT_R = 10, CAVE_R = 24;
    /** The breeding pits. */
    static final int[][] CHASMS = {{150, -362}, {-150, -362}};
    private static final int CHASM_R = 28;
    /** The great cavern, the stables and the laboratory: u, v, radius, height over the walls, and of the dome on top. */
    private static final int[] GREAT = {0, -300, 52, 12, 20}, STABLE = {-345, 143, 36, 8, 12}, LAB = {345, 143, 30, 7, 10};
    /** Where there is hammering to be heard. */
    static final int[][] WORKS = {PITS[0], PITS[1], PITS[3], {GREAT[0] + 27, GREAT[1]}, {GREAT[0] - 27, GREAT[1]}, {GREAT[0], GREAT[1] - 24}, {GREAT[0], GREAT[1] + 22}};
    /** Stairs from the plain: u, v, how they are turned, and how far their way in reaches. */
    static final int[][] WELLS = {{150, -86, 0, 8}, {-150, -86, 0, 8}, {62, -174, 0, 8}, {-62, -174, 0, 8}, {36, -256, 2, 14}, {-36, -256, 2, 14},
            {-345, 187, 2, 12}, {345, 181, 2, 12}, {150, -322, 2, 16}, {-150, -322, 2, 16}};
    /** Where the ramp of the stables comes up, and the line it runs along. */
    static final int RAMP_TO = -215, RAMP_V = 143;
    /** Tunnels: from, to (plan coordinates). */
    private static final int[][] TUNNELS = {{150, -62, 62, -150}, {62, -150, -62, -150}, {-62, -150, -150, -62}, {46, 0, 150, -62}, {-25, 0, -150, -62}, {0, -150, 0, -300},
            {0, -300, 150, -362}, {0, -300, -150, -362}, {-150, -62, -345, 143}, {150, -62, 345, 143}, {0, -300, 0, -438}};
    /** Inside of the treasury, and its door in the lobby's wall: u and v from, to. */
    static final int[] TREASURY = {-6, 7, 6, 19}, DOOR = {-1, 4, 1, 6};

    private SDeep() {
    }

    static void build(SCanvas c) {
        c.home();
        // rock first, then everything that is hollow, so no wall ends up in a neighbour's room
        for (int pass = 0; pass < 2; pass++) {
            boolean rock = pass == 0;
            for (int[] p : PITS) cave(c, p[0], p[1], CAVE_R, 6, 12, rock);
            cave(c, GREAT[0], GREAT[1], GREAT[2], GREAT[3], GREAT[4], rock);
            cave(c, STABLE[0], STABLE[1], STABLE[2], STABLE[3], STABLE[4], rock);
            cave(c, LAB[0], LAB[1], LAB[2], LAB[3], LAB[4], rock);
            for (int[] p : CHASMS) chasm(c, p, rock);
            for (int[] t : TUNNELS) tunnel(c, t, rock);
            approaches(c, rock);
            row(c, rock);
            ramp(c, rock);
        }
        for (int i = 0; i < PITS.length; i++) {
            int[] p = PITS[i];
            pit(c, p, i);
            c.at(p[0], C, p[1], 0);
            switch (i) {
                case 0 -> furnaces(c);
                case 1 -> smithies(c);
                case 2 -> breeding(c);
                default -> wheels(c);
            }
            c.home();
        }
        c.at(GREAT[0], C, GREAT[1], 0);
        great(c);
        c.at(STABLE[0], C, STABLE[1], 0);
        stables(c);
        c.at(LAB[0], C, LAB[1], 0);
        lab(c);
        for (int i = 0; i < CHASMS.length; i++) {
            c.at(CHASMS[i][0], C, CHASMS[i][1], 0);
            nursery(c, i);
        }
        c.home();
        armories(c);
        for (int i = 0; i < WELLS.length; i++) well(c, WELLS[i], i);
        vaults(c);
        secrets(c);
    }

    private static void cave(SCanvas c, int cu, int cv, int radius, int low, int rise, boolean rock) {
        int R = radius + 3;
        for (int a = -R; a <= R; a++) for (int b = -R; b <= R; b++) {
            double r = Math.hypot(a, b), edge = radius - 2.5 * c.p.noise((cu + a) / 5.0, (cv + b) / 5.0, 61);
            if (r > R) continue;
            int u = cu + a, v = cv + b, top = C + (int) (low + rise * Math.sqrt(Math.max(0, 1 - r * r / (radius * radius))));
            if (rock) for (int y = C - 3; y <= top + 3; y++) c.b(u, y, v, y == C ? "@den" : "@deep");
            else if (r <= edge) c.clear(u, C + 1, v, u, top, v);
        }
    }

    private static void tunnel(SCanvas c, int[] t, boolean rock) {
        double len = Math.hypot(t[2] - t[0], t[3] - t[1]), du = (t[2] - t[0]) / len, dv = (t[3] - t[1]) / len;
        for (int u = Math.min(t[0], t[2]) - 6; u <= Math.max(t[0], t[2]) + 6; u++) for (int v = Math.min(t[1], t[3]) - 6; v <= Math.max(t[1], t[3]) + 6; v++) {
            double along = (u - t[0]) * du + (v - t[1]) * dv, side = Math.abs((u - t[0]) * dv - (v - t[1]) * du);
            if (along < 0 || along > len || side > 5.5) continue;
            if (rock) {
                for (int y = C - 2; y <= C + 8; y++) if (c.drawn(u, y, v) == null) c.b(u, y, v, y == C ? "@den" : "@deep");
                continue;
            }
            if (side > 2.6) continue;
            for (int y = C + 1; y <= C + 5 - (int) (side / 1.6); y++) c.e(u, y, v);
            if (side < 0.5 && Math.floorMod((int) along, 9) == 4 && !"air".equals(c.drawn(u, C + 6, v))) c.lamp(u, C + 5, v, true);
        }
    }

    /** From the lobby under the tower out to the tunnels, with two steps down. */
    private static void approaches(SCanvas c, boolean rock) {
        for (int s = -1; s <= 1; s += 2) {
            int from = s > 0 ? 31 : 9, to = s > 0 ? 47 : 26;
            for (int k = from; k <= to; k++) for (int v = -5; v <= 5; v++) for (int y = C - 2; y <= F + 8; y++) {
                int floor = k <= to - 5 ? F : k == to - 4 ? F - 1 : C;
                boolean open = Math.abs(v) <= 2 && y > floor && y <= F + 4;
                if (rock) c.b(s * k, y, v, y == floor ? "@floor" : "@wall");
                else if (open) c.e(s * k, y, v);
            }
            if (!rock) for (int v = -2; v <= 2; v++) for (int k = 0; k < 2; k++) c.step(s * (to - 4 + k), F - k, v, "polished_blackstone_brick", s > 0 ? 3 : 1);
        }
    }

    // ---- open to the sky ----

    private static void chasm(SCanvas c, int[] p, boolean rock) {
        int R = CHASM_R + 4;
        for (int a = -R; a <= R; a++) for (int b = -R; b <= R; b++) {
            double r = Math.hypot(a, b);
            if (r > R) continue;
            int u = p[0] + a, v = p[1] + b;
            for (int y = C - 3; y <= 0; y++) {
                // ragged walls that lean out toward the top
                double edge = CHASM_R - 5 * c.p.noise((u + y) / 6.0, (v - y) / 6.0, 65) + 2.0 * (y - C) / -C - (y < C + 5 ? (C + 5 - y) * 0.5 : 0);
                if (rock) c.b(u, y, v, y == C ? "@mud" : y > -4 ? "packed_mud" : "@deep");
                else if (y > C && r < edge) c.e(u, y, v);
            }
            if (!rock && r < R && r >= R - 1.2 && Math.floorMod(a * 3 + b * 5, 11) != 0) c.b(u, 1, v, "dark_oak_fence");
        }
    }

    /** Mud, and cocoons in it and on the walls; some of them are still breathing. */
    private static void nursery(SCanvas c, int i) {
        for (int k = 0; k < 46; k++) {
            double a = k * 2.399963, r = 5 + 19 * Math.sqrt(c.rnd(k, i, 66));
            int u = (int) Math.round(Math.sin(a) * r), v = (int) Math.round(Math.cos(a) * r);
            if (v > 12 && Math.abs(u) < 7 || Math.hypot(u, v) < 5 || i == 0 && u < -12 && Math.abs(v - 9) < 6 || i == 1 && u > 12 && Math.abs(v - 9) < 6) continue;
            cocoon(c, u, 1, v, 1 + k % 3);
        }
        // whoever breaks out of them: on the first free spot beside every sixth one
        for (int k = 0; k < 46; k += 6) {
            double a = k * 2.399963, r = 5 + 19 * Math.sqrt(c.rnd(k, i, 66));
            int u = (int) Math.round(Math.sin(a) * r), v = (int) Math.round(Math.cos(a) * r);
            if (v > 12 && Math.abs(u) < 7 || Math.hypot(u, v) < 5) continue;
            for (int[] q : new int[][]{{2, 2}, {-2, 2}, {2, -2}, {-2, -2}, {3, 0}, {0, 3}, {-3, 0}, {0, -3}}) {
                int x = u + q[0], y = v + q[1];
                if (Math.hypot(x, y) > 23 || !STower.open(c, x, 1, y) || !STower.open(c, x, 2, y)) continue;
                c.being(x, 1, y, k % 12 == 0 ? "tank" : "foot", "cocoon");
                break;
            }
        }
        // rows of them hang from beams across the pit
        for (int y = 16; y <= 32; y += 8) for (int u = -30; u <= 30; u++) {
            int v = y - 26;
            if (Math.hypot(u, v) > 31) continue;
            if (c.free(u, y, v)) c.log(u, y, v, "dark_oak_log", 'u');
            if (Math.floorMod(u + y, 7) == 0 && Math.hypot(u, v) < 23) {
                c.chain(u, y - 3, y - 1, v);
                cocoon(c, u, y - 7, v, 1);
            }
        }
        for (int k = 0; k < 5; k++) {
            double a = k * 1.2566 + 0.4;
            c.b((int) Math.round(Math.sin(a) * 15), 1, (int) Math.round(Math.cos(a) * 15), "shroomlight");
        }
        c.being(0, 1, 2, "tank", "deep");
        c.being(3, 1, -2, "axe", "deep");
        c.goal("breeding pit " + i, 0, 1, 0);
    }

    private static void cocoon(SCanvas c, int u, int y, int v, int r) {
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) for (int k = 0; k <= 2 * r + 1; k++) {
            double e = (a * a + b * b) / (r * r + 0.3) + Math.pow((k - r - 0.5) / (r + 1.0), 2);
            if (e > 1) continue;
            if (!c.free(u + a, y + k, v + b)) continue;
            float n = c.rnd(u * 7 + a + k * 3, v * 5 + b, 67);
            c.b(u + a, y + k, v + b, e < 0.3 ? "shroomlight" : n < 0.45 ? "muddy_mangrove_roots[axis=y]" : n < 0.8 ? "packed_mud" : "brown_mushroom_block");
        }
    }

    /** The way the packs ride out: a ramp wide enough for five horses, one block up for every two. */
    private static void ramp(SCanvas c, boolean rock) {
        int from = RAMP_TO + 2 * C;
        for (int u = from - 6; u <= RAMP_TO; u++) for (int v = RAMP_V - 7; v <= RAMP_V + 7; v++) {
            int half = 2 * C + Math.max(0, u - from), w = Math.abs(v - RAMP_V), y = Math.floorDiv(half + 1, 2);
            for (int k = y - 3; k <= Math.min(0, y + 11); k++) {
                if (rock) {
                    if (c.drawn(u, k, v) == null) c.b(u, k, v, "@deep");
                } else if (w <= 4 && k > y && k <= y + 8 - w / 2) c.e(u, k, v);
            }
            if (rock) continue;
            if (w <= 4) c.b(u, y, v, half % 2 == 0 ? "@floor" : "polished_deepslate_slab[type=bottom,waterlogged=false]");
            if (y > -11 && w <= 4) for (int k = y + 1; k <= 0; k++) c.e(u, k, v);
            if (y > -11 && w == 5) {
                c.b(u, 0, v, "polished_deepslate");
                c.b(u, 1, v, "deepslate_brick_wall");
            }
            if (w == 4 && Math.floorMod(u, 12) == 0 && y < -12 && !c.free(u, y + 7, v)) c.lamp(u, y + 6, v, true);
        }
        if (!rock) c.goal("ramp", RAMP_TO - 40, -19, RAMP_V);
    }

    private static void stables(SCanvas c) {
        for (int k = 0; k < 14; k++) {
            double a = (k + 0.5) / 14 * 2 * Math.PI;
            int u = (int) Math.round(Math.sin(a) * 25), v = (int) Math.round(Math.cos(a) * 25);
            if (u > 14 && Math.abs(v) < 10 || v > 18 && Math.abs(u) < 9 || u > 10 && v < -10) continue;
            for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++) {
                if (Math.max(Math.abs(i), Math.abs(j)) != 4 || !c.free(u + i, 1, v + j)) continue;
                c.b(u + i, 1, v + j, "dark_oak_fence");
            }
            c.b(u + 2, 1, v + 2, "hay_block[axis=y]");
            c.b(u + 2, 1, v - 2, "water_cauldron[level=3]");
            c.being(u, 1, v, "horse", "pens");
        }
        // a feeding pit in the middle, and the tack room's shelves round its posts
        for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) {
            double r = Math.hypot(u, v);
            if (r < 4.5) c.b(u, 0, v, c.rnd(u, v, 68) < 0.3 ? "bone_block[axis=y]" : "@mud");
            else if (r < 5.5) c.b(u, 1, v, "deepslate_brick_wall");
        }
        c.being(0, 1, 0, "beast", "pens");
        for (int s = -1; s <= 1; s += 2) {
            int u = 11 * s;
            for (int v = -2; v <= 2; v++) {
                c.box(u, 1, v, u, 3, v, Math.abs(v) == 2 ? "dark_oak_log[axis=y]" : "@plank");
                if (Math.abs(v) < 2) for (int o = -1; o <= 1; o += 2) c.rack(u + o, 2, v, o > 0 ? 1 : 3, v == 0 ? "iron_horse_armor,saddle,lead" : "iron_spear,iron_spear,saddle");
            }
            c.barrel(u, 4, 0, null);
        }
        c.chest(-11, 1, 4, 0, "stores");
        for (int[] q : new int[][]{{8, 6}, {-8, 7}, {7, -9}, {-6, -10}, {14, 2}, {-15, 0}}) c.being(q[0], 1, q[1], q[0] == 14 ? "tank" : q[0] < 0 ? "axe" : "foot", "deep");
        for (int k = 0; k < 6; k++) hang(c, (int) Math.round(Math.sin(k * 1.047) * 15), (int) Math.round(Math.cos(k * 1.047) * 15), 7);
        c.goal("stables", 8, 1, 8);
    }

    /** A lantern on a chain from the roof of a cave. */
    private static void hang(SCanvas c, int u, int v, int y) {
        if (!c.free(u, y, v)) return;
        int top = y;
        while (top < 40 && c.free(u, top + 1, v)) top++;
        if (top < 40) c.chain(u, y + 1, top, v);
        c.fireLamp(u, y, v, true);
    }

    /** Wheels as high as houses, hammers, a wall of furnaces and the storehouse. */
    private static void great(SCanvas c) {
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) {
            int cu = s * 27, cv = k == 0 ? -17 : 15;
            for (int b = -11; b <= 11; b++) for (int y = -11; y <= 11; y++) {
                double r = Math.hypot(b, y);
                boolean rim = r <= 11.4 && r > 9.6, spoke = r <= 10 && (b == 0 || y == 0 || Math.abs(b) == Math.abs(y)), hub = r < 2.3;
                if (y + 12 < 1 || !(rim || spoke || hub)) continue;
                for (int w = 0; w < (rim ? 2 : 1); w++) c.b(cu + w, 12 + y, cv + b, hub ? "waxed_cut_copper" : rim ? c.rnd(b, y, 69) < 0.3 ? "iron_block" : "polished_blackstone" : "iron_bars");
                if (rim && Math.floorMod((int) Math.round(Math.atan2(y, b) * 12 / Math.PI), 2) == 0) c.b(cu - 1, 12 + y, cv + b, "waxed_copper_block");
            }
            for (int w = -2; w <= 3; w += 5) for (int b = -1; b <= 1; b++) c.box(cu + w, 1, cv + b * 2, cu + w, 12 - Math.abs(b) * 4, cv + b * 2, "stripped_dark_oak_log[axis=y]");
            for (int w = -2; w <= 3; w++) c.log(cu + w, 12, cv, "iron_block".isEmpty() ? "" : "stripped_dark_oak_log", 'u');
        }
        // four great hammers over their anvils
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) {
            int u = s * 12, v = k == 0 ? -24 : 22;
            for (int a = -3; a <= 3; a += 6) c.box(u + a, 1, v, u + a, 13, v, "dark_oak_log[axis=y]");
            c.beam(u - 3, 14, v, u + 3, 14, v, "stripped_dark_oak_log");
            int drop = (s + k & 1) == 0 ? 3 : 6;
            c.box(u - 1, drop, v - 1, u + 1, drop + 3, v + 1, "iron_block");
            c.chain(u, drop + 4, 13, v);
            c.box(u - 1, 1, v - 1, u + 1, 1, v + 1, "polished_blackstone");
            c.b(u, 2, v, "iron_block");
        }
        // furnaces in the side walls
        for (int s = -1; s <= 1; s += 2) {
            for (int v = -8; v <= 8; v++) for (int y = 1; y <= 12; y++) for (int d = 0; d < 5; d++) {
                int u = s * (39 + d);
                boolean grate = d == 0 && Math.abs(v) % 6 != 0 && y >= 2 && y <= 8 && y != 5, shell = d == 0 || d == 4 || Math.abs(v) == 8 || y == 12 || y == 1;
                c.b(u, y, v, grate ? "iron_bars" : shell ? y == 5 || y == 12 ? "polished_blackstone" : "polished_blackstone_bricks" : y <= 3 ? "lava[level=0]" : y < 5 ? "air" : y < 7 ? "magma_block" : "air");
            }
            for (int v = -6; v <= 6; v += 3) c.facing(s * 38, 1, v, "blast_furnace", s > 0 ? 3 : 1);
        }
        // the casting basin, and the ladle over it on its chains
        for (int a = -6; a <= 6; a++) for (int b = -6; b <= 6; b++) {
            double e = Math.hypot(a, b);
            int u = a, v = b - 25;
            if (e <= 5.4) for (int y = 1; y <= 2; y++) c.b(u, y, v, e > 4.3 ? "polished_blackstone_bricks" : y == 1 ? "lava[level=0]" : "air");
            for (int y = 9; y <= 14; y++) {
                double w = y == 9 ? 2.3 : y == 10 ? 3.3 : 4.2;
                if (e <= w) c.b(u, y, v, y == 9 || e > w - 1.1 ? (a * 3 + y) % 4 == 0 ? "iron_block" : "polished_blackstone" : y < 14 ? "magma_block" : "air");
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            int top = 15;
            while (top < 40 && c.free(4 * s, top + 1, -25)) top++;
            if (top < 40) c.chain(4 * s, 15, top, -25);
        }
        for (int k = 0; k < 4; k++) c.facing(-6 + k * 4, 1, -6, "anvil", 1);
        for (int k = 0; k < 4; k++) c.b(-6 + k * 4, 1, 6, k % 2 == 0 ? "smithing_table" : "water_cauldron[level=3]");
        for (int a = 0; a < 5; a++) for (int b = 0; b < 3; b++) for (int y = 1; y <= 1 + (a + b) % 3; y++) c.barrel(14 + a, y, -42 + b, a == 2 && b == 1 && y == 1 ? "forge" : null);
        for (int a = 0; a < 5; a++) for (int b = 0; b < 3; b++) for (int y = 1; y <= 1 + (a * b) % 3; y++) c.b(-18 + a, y, -42 + b, y == 2 ? "raw_iron_block" : a % 2 == 0 ? "coal_block" : "iron_block");
        c.chest(-12, 1, -36, 0, "forge");
        for (int k = 0; k < 9; k++) hang(c, (int) Math.round(Math.sin(k * 0.698 + 0.3) * 20), (int) Math.round(Math.cos(k * 0.698 + 0.3) * 20), 10);
        for (int[] q : new int[][]{{4, 0}, {-5, 1}, {8, 12}, {-9, -13}, {18, -30}, {-19, 29}, {32, 0}, {-32, 2}, {6, -33}, {-4, 34}}) c.being(q[0], 1, q[1], q[0] % 4 == 0 ? q[0] == 4 ? "tank" : "sword" : "foot", "deep");
        c.being(0, 1, -14, "beast", "deep");
        c.being(0, 1, 15, "tank", "deep");
        c.goal("great cavern", 2, 1, 2);
    }

    /** Benches, drawings, things in cages: where the sorcerer works out what comes next. */
    private static void lab(SCanvas c) {
        for (int u = -28; u <= 28; u++) for (int v = -28; v <= 28; v++) if (c.free(u, 1, v) && !c.free(u, 0, v)) c.b(u, 0, v, Math.floorMod(u, 7) == 0 || Math.floorMod(v, 7) == 0 ? "waxed_cut_copper" : "polished_deepslate");
        // drawing tables and alchemy in rows
        for (int k = -2; k <= 2; k++) {
            int v = k * 4;
            c.b(-10, 1, v, "cartography_table");
            c.b(-9, 1, v, "dark_oak_slab[type=top,waterlogged=false]");
            c.b(-8, 1, v, k % 2 == 0 ? "brewing_stand" : "lectern[facing=" + c.dir(2) + ",has_book=false,powered=false]");
            c.b(-6, 1, v, k % 2 == 0 ? "water_cauldron[level=3]" : "crafting_table");
            c.rack(-12, 2, v, 1, k % 2 == 0 ? "glass_bottle,nether_wart,spider_eye" : "filled_map,spyglass,compass");
            c.box(-13, 1, v, -13, 3, v, "@plank");
        }
        // armor that is only half done
        for (int k = 0; k < 4; k++) c.being(-2 + k * 3, 1, -9, "stand", "things");
        c.facing(-2, 1, -12, "anvil", 0);
        c.b(1, 1, -12, "smithing_table");
        c.facing(4, 1, -12, "blast_furnace", 0);
        // vats with something green in them, joined by pipes
        for (int k = 0; k < 5; k++) {
            int cu = -21, cv = -13 + k * 6;
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                int e = a * a + b * b;
                if (e > 5) continue;
                for (int y = 1; y <= 8; y++) c.b(cu + a, y, cv + b, y == 1 || y == 8 ? "waxed_cut_copper" : e >= 4 ? "green_stained_glass" : e == 0 && y < 6 ? "verdant_froglight[axis=y]" : y > 5 ? "air" : "slime_block");
            }
            c.b(cu, 9, cv, "waxed_copper_block");
            c.b(cu + 3, 1, cv, k % 2 == 0 ? "crafting_table" : "cauldron");
        }
        for (int v = -13; v <= 11; v++) c.b(-21, 10, v, "waxed_copper_block");
        // an engine that is to bore through walls, half built: ribs, plates and the iron tip
        for (int u = -13; u <= 11; u++) for (int y = 1; y <= 9; y++) for (int b = -4; b <= 4; b++) {
            double e = Math.hypot(y - 5, b), w = u > 3 ? 4.2 - (u - 3) * 0.5 : 4.2;
            if (e > w || e <= w - 1.1 && u != 3) continue;
            boolean done = u >= -4, rib = Math.floorMod(u, 4) == 1;
            if (!done && !rib && !(y == 1 || u < -8 && y < 4)) continue;
            c.b(u, y, -20 + b, u > 3 ? Math.floorMod(u + y + b, 3) == 0 ? "waxed_cut_copper" : "iron_block" : rib ? "stripped_dark_oak_log[axis=" + c.axis('u') + "]" : "polished_blackstone");
        }
        for (int s = -1; s <= 1; s += 2) for (int u = -11; u <= 2; u += 4) c.box(u, 1, -20 + 5 * s, u, 3, -20 + 5 * s, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        // the test range
        for (int k = 0; k < 3; k++) {
            c.b(0 + k * 4, 1, 20, "hay_block[axis=y]");
            c.b(0 + k * 4, 2, 20, "target");
            c.b(0 + k * 4, 1, 11, "dark_oak_fence");
        }
        // the cages
        for (int k = 0; k < 3; k++) {
            int v = -10 + k * 9;
            for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) for (int y = 1; y <= 5; y++) {
                boolean rim = Math.abs(a) == 3 || Math.abs(b) == 3;
                if (y == 5) c.b(17 + a, y, v + b, "iron_block");
                else if (rim) c.b(17 + a, y, v + b, Math.abs(a) == 3 && Math.abs(b) == 3 ? "polished_blackstone" : "iron_bars");
            }
            c.being(17, 1, v, k == 1 ? "beast" : "experiment", "pens");
        }
        // broken out
        for (int b = -1; b <= 1; b++) c.clear(14, 1, 8 + b, 14, 3, 8 + b);
        c.b(13, 1, 10, "iron_bars");
        c.chest(-5, 1, 14, 2, "study");
        c.barrel(-3, 1, 15, "rockets");
        for (int k = 0; k < 6; k++) {
            int u = (int) Math.round(Math.sin(k * 1.047 + 0.5) * 13), v = (int) Math.round(Math.cos(k * 1.047 + 0.5) * 13);
            hang(c, u, v, 7);
        }
        for (int[] q : new int[][]{{0, 0}, {5, 5}, {-3, -5}, {8, -4}}) c.being(q[0], 1, q[1], q[0] == 0 ? "tank" : q[0] == 5 ? "sword" : "crossbow", "deep");
        c.goal("laboratory", 1, 1, 2);
    }

    // ---- the row of armories behind the great cavern ----

    private static final int[] DOORS = {-368, -392, -416};

    private static void row(SCanvas c, boolean rock) {
        for (int v0 : DOORS) for (int s = -1; s <= 1; s += 2) for (int u = 3; u <= 26; u++) for (int v = -10; v <= 10; v++) for (int y = C - 2; y <= C + 9; y++) {
            boolean room = u >= 7 && u <= 23 && Math.abs(v) <= 8 && y <= C + 6, way = u < 7 && Math.abs(v) <= 1 && y <= C + 3;
            if (rock) c.b(s * u, y, v0 + v, y == C ? "@floor" : "@wall");
            else if ((room || way) && y > C) c.e(s * u, y, v0 + v);
        }
    }

    private static void armories(SCanvas c) {
        String[][] gear = {{"iron_sword,iron_sword,iron_sword", "iron_axe,iron_sword,iron_axe"}, {"iron_spear,iron_spear,iron_spear", "shield,iron_spear,shield"}, {"bow,bow,bow", "crossbow,arrow,bow"},
                {"iron_helmet,iron_chestplate,iron_boots", "iron_leggings,iron_chestplate,iron_helmet"}, {"shield,shield,shield", "iron_sword,shield,iron_axe"}, {"iron_axe,iron_axe,iron_axe", "iron_spear,iron_axe,iron_sword"}};
        String[] name = {"Swords", "Spears", "Bows", "Suits", "Shields", "Axes"};
        for (int i = 0; i < 6; i++) {
            int s = i % 2 == 0 ? 1 : -1;
            // forward leads from the door into the room
            c.at(s * 15, C, DOORS[i / 2], s > 0 ? 1 : 3);
            for (int a = -7; a <= 7; a++) {
                if (Math.abs(a) == 7) continue;
                c.rack(a, 2, 8, 2, gear[i][0]);
                c.rack(a, 3, 8, 2, gear[i][1]);
            }
            for (int b = -3; b <= 5; b += 4) for (int a = -6; a <= 6; a += 4) STower.stand(c, a, b);
            for (int o = -1; o <= 1; o += 2) {
                c.chest(7 * o, 1, -7, 0, "armory");
                for (int k = 0; k < 3; k++) c.barrel((6 - k) * o, 1, -8, k == 0 ? "arrows" : null);
                c.fireLamp(5 * o, 6, 2, true);
            }
            c.sign(3, 2, -12, 2, name[i]);
            c.being(0, 1, -1, i % 3 == 0 ? "tank" : "sword", "deep");
            c.goal("armory row " + i, 0, 1, 1);
        }
        c.home();
    }

    private static void pit(SCanvas c, int[] p, int i) {
        int R = PIT_R;
        for (int a = -R - 3; a <= R + 3; a++) for (int b = -R - 3; b <= R + 3; b++) {
            double r = Math.hypot(a, b);
            int u = p[0] + a, v = p[1] + b;
            if (r <= R) c.clear(u, C + 12, v, u, 6, v);
            else if (r <= R + 2.5) {
                for (int y = C + 17; y <= 0; y++) c.b(u, y, v, y == 0 ? "@wall" : y % 6 == 0 ? "polished_basalt[axis=y]" : "@deep");
                if (r <= R + 1.2) c.b(u, 1, v, "deepslate_brick_wall");
            }
            // a gallery of planks halfway down
            if (r <= R && r > R - 3) c.b(u, -SPlan.TURN, v, "@plank");
            if (r <= R - 3 && r > R - 4 && Math.floorMod(a * 3 + b, 2) == 0) c.b(u, 1 - SPlan.TURN, v, "dark_oak_fence");
        }
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) {
            int a = k == 0 ? 9 * s : 0, b = k == 0 ? 0 : 9 * s;
            if (b != -9) c.box(p[0] + a, C + 1, p[1] + b, p[0] + a, -SPlan.TURN - 1, p[1] + b, "dark_oak_log[axis=y]");
        }
        // one bridge across, and the ladder down from it
        for (int b = -R; b <= R; b++) for (int a = -1; a <= 1; a++) c.b(p[0] + a, -SPlan.TURN, p[1] + b, "@plank");
        c.clear(p[0] - 1, 1 - SPlan.TURN, p[1] - R, p[0] + 1, 3 - SPlan.TURN, p[1] + R);
        c.goal("scaffold " + i, p[0], 1 - SPlan.TURN, p[1]);
        // a crane over the edge
        int s = p[0] > 0 ? 1 : -1;
        c.box(p[0] + 13 * s, 1, p[1] + 4, p[0] + 13 * s, 7, p[1] + 4, "dark_oak_log[axis=y]");
        c.beam(p[0] + 13 * s, 8, p[1] + 4, p[0] + 4 * s, 8, p[1] + 4, "stripped_dark_oak_log");
        c.chain(p[0] + 4 * s, -6, 7, p[1] + 4);
        c.barrel(p[0] + 4 * s, -7, p[1] + 4, null);
    }

    /** One of the stairs under the domes. */
    private static void well(SCanvas c, int[] w, int i) {
        c.at(w[0], 0, w[1], w[2]);
        SStair.build(c, C, 0, 5, "deepslate_bricks", "deepslate_brick");
        c.box(-4, 5, -4, 4, 5, 4, "deepslate_tiles");
        passage(c, C, w[3]);
        if (i < PITS.length) {
            passage(c, -SPlan.TURN, 15);
            SStair.front(c, -SPlan.TURN, 15, "@plank");
        }
        c.goal("foot of dome stair " + i, 2, C + 1, 6);
        c.home();
    }

    /** The way out from the head of a stair through its dome. */
    static void head(SCanvas c, int i) {
        SStair.right(c, 0, 10, "@road");
        for (int u = 5; u <= 9; u++) for (int v = 1; v <= 4; v++) if (v == 1 || v == 4) c.box(u, 1, v, u, 3, v, "deepslate_bricks");
        for (int u = 5; u <= 9; u++) c.box(u, 4, 1, u, 4, 4, "deepslate_bricks");
        c.fireLamp(3, 4, 3, true);
        c.goal("dome stair " + i, 9, 1, 2);
    }

    /** From the landing of a stair through the rock into whatever lies before it. */
    private static void passage(SCanvas c, int y, int to) {
        for (int v = 5; v <= to; v++) for (int u = 1; u <= 4; u++) for (int k = 0; k <= 4; k++) {
            boolean open = u >= 2 && u <= 3 && k >= 1 && k <= 3;
            if (!open && (k == 0 || !c.free(u, y + k, v))) c.b(u, y + k, v, k == 0 ? "@floor" : "deepslate_bricks");
        }
        SStair.front(c, y, to, "@floor");
    }

    /** The furnace hall: furnaces several stories high with lava behind their grates. */
    private static void furnaces(SCanvas c) {
        for (int turn = 0; turn < 3; turn++) {
            int[] o = turn == 0 ? new int[]{15, 2} : turn == 1 ? new int[]{-2, 16} : new int[]{-15, -8};
            c.at(PITS[0][0] + o[0], C, PITS[0][1] + o[1], turn == 0 ? 3 : turn == 1 ? 2 : 1);
            for (int u = -4; u <= 4; u++) for (int v = -5; v <= 1; v++) for (int y = 0; y <= 10; y++) {
                boolean shell = Math.abs(u) == 4 || v == -5 || v == 1 || y == 0 || y == 10;
                boolean grate = v == 1 && Math.abs(u) <= 2 && y >= 2 && y <= 7 && y != 4;
                c.b(u, y, v, grate ? "iron_bars" : shell ? y == 4 || Math.abs(u) == 4 && v == 1 ? "polished_blackstone" : "polished_blackstone_bricks" : y <= 2 ? "lava[level=0]" : y == 3 ? "air" : y <= 5 ? "magma_block" : "air");
            }
            for (int s = -1; s <= 1; s += 2) for (int y = 1; y <= 2; y++) c.facing(3 * s, y, 2, "blast_furnace", 0);
            c.box(-1, 11, -3, 1, 14, -1, "polished_blackstone_bricks");
        }
        c.at(PITS[0][0], C, PITS[0][1], 0);
        for (int k = 0; k < 3; k++) c.facing(-3 + k * 3, 1, 2, "anvil", 1);
        c.barrel(9, 1, -12, "forge");
        c.chest(-8, 1, 13, 2, "forge");
        for (int[] q : new int[][]{{5, 5}, {-6, 5}, {6, -6}, {-5, -3}, {10, 9}}) c.being(q[0], 1, q[1], q[0] > 5 ? "tank" : "foot", "deep");
        c.being(0, 1, 7, "beast", "deep");
    }

    /** Smithies and armories along the wall. */
    private static void smithies(SCanvas c) {
        for (int k = 0; k < 10; k++) {
            double a = (k + 0.5) / 10 * 2 * Math.PI;
            int u = (int) Math.round(Math.sin(a) * 16), v = (int) Math.round(Math.cos(a) * 16);
            if (Math.abs(u) < 7 && v < 0 || Math.abs(v - 12) < 5 && u > 0 || Math.abs(v) < 6 && u > 0) continue;
            switch (k % 5) {
                case 0 -> {
                    c.facing(u, 1, v, "anvil", 0);
                    c.b(u + 1, 1, v, "water_cauldron[level=3]");
                }
                case 1 -> c.facing(u, 1, v, "blast_furnace", 2);
                case 2 -> c.b(u, 1, v, "smithing_table");
                case 3 -> c.facing(u, 1, v, "grindstone[face=floor,", 0);
                default -> c.chest(u, 1, v, 0, "smith");
            }
        }
        // the armory: racks between posts
        for (int s = 0; s < 3; s++) {
            int v = 8 + s * 4;
            c.box(-12, 1, v, -12, 3, v, "dark_oak_log[axis=y]");
            c.box(-7, 1, v, -7, 3, v, "dark_oak_log[axis=y]");
            c.box(-11, 1, v, -8, 3, v, "@plank");
            for (int u = -11; u <= -8; u++) c.rack(u, 2, v - 1, 2, u % 2 == 0 ? "iron_sword,iron_axe,iron_spear" : "iron_chestplate,shield,iron_helmet");
        }
        c.chest(-13, 1, 12, 1, "armory");
        // a little treasury behind bars
        for (int v = -4; v <= 0; v++) for (int y = 1; y <= 3; y++) c.b(-15, y, v, v == -2 && y < 3 ? "air" : "iron_bars");
        c.chest(-18, 1, -2, 1, "hoard");
        c.b(-18, 1, -1, "@gold");
        c.b(-18, 1, -3, "raw_gold_block");
        for (int[] q : new int[][]{{4, 4}, {-5, 2}, {3, -5}, {-6, -6}, {-3, 12}}) c.being(q[0], 1, q[1], q[0] == 4 ? "tank" : "sword", "deep");
    }

    /** Muddy holes the brutes are dug out of. */
    private static void breeding(SCanvas c) {
        for (int u = -23; u <= 23; u++) for (int v = -23; v <= 23; v++) if (Math.hypot(u, v) < 22 && c.free(u, 1, v) && c.rnd(u, v, 62) < 0.8 && !(Math.abs(u) < 6 && v < -9)) c.b(u, 0, v, "@mud");
        int[][] holes = {{10, 6}, {-11, 5}, {2, 13}, {12, -5}, {-13, -6}, {-4, 4}};
        for (int[] h : holes) {
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                double r = Math.hypot(a, b);
                if (r > 2.5) continue;
                if (r > 1.5) c.b(h[0] + a, 1, h[1] + b, c.rnd(h[0] + a, h[1] + b, 63) < 0.6 ? "packed_mud" : "muddy_mangrove_roots[axis=y]");
                else c.b(h[0] + a, 0, h[1] + b, "soul_sand");
            }
            c.e(h[0], 1, h[1] - 2);
            c.being(h[0], 1, h[1], h[0] == 2 || h[0] == -4 ? "tank" : "foot", "deep");
        }
        c.being(5, 1, -4, "beast", "deep");
        c.barrel(-9, 1, 14, "stores");
    }

    /** Giant wheels, chains and lifts. */
    private static void wheels(SCanvas c) {
        for (int k = 0; k < 2; k++) {
            int cu = k == 0 ? 14 : -14, cv = k == 0 ? 6 : 5;
            for (int b = -6; b <= 6; b++) for (int y = -6; y <= 6; y++) {
                double r = Math.hypot(b, y);
                boolean rim = r <= 6.4 && r > 5, spoke = r <= 5 && (b == 0 || y == 0 || Math.abs(b) == Math.abs(y)), hub = r < 1.6;
                if (y + 7 >= 1 && (rim || spoke || hub)) c.b(cu, 7 + y, cv + b, hub ? "waxed_cut_copper" : rim ? "iron_block" : "iron_bars");
                if (rim && (Math.abs(b) == 4 || b == 0 || y == 0) && y > -5) c.b(cu + (k == 0 ? 1 : -1), 7 + y, cv + b, "waxed_copper_block");
            }
            for (int s = -1; s <= 1; s += 2) c.box(cu + s, 1, cv, cu + s, 7, cv, "stripped_dark_oak_log[axis=y]");
        }
        // a lift on four chains, halfway up the pit
        for (int u = -2; u <= 2; u++) for (int v = 4; v <= 7; v++) c.b(u, 14, v, "@plank");
        for (int u = -2; u <= 2; u += 4) for (int v = 4; v <= 7; v += 3) c.chain(u, 15, 35, v);
        c.barrel(1, 15, 6, "forge");
        c.chest(-8, 1, 15, 2, "forge");
        for (int[] q : new int[][]{{4, 2}, {-5, -2}, {6, -8}, {0, 10}}) c.being(q[0], 1, q[1], q[0] == 0 ? "tank" : q[0] == 4 ? "archer" : "foot", "deep");
        c.being(-4, 1, -7, "beast", "deep");
    }

    /** Under the tower: a lobby at the foot of the stair, the cells to the right of it, and the treasury ahead. */
    private static void vaults(SCanvas c) {
        // the lobby and the passage to the cells
        for (int u = -9; u <= 33; u++) for (int v = -5; v <= 6; v++) for (int y = F - 2; y <= F + 8; y++) {
            boolean well = Math.abs(u) <= 4 && v <= -3, lobby = u >= -6 && u <= 30 ? v >= -2 && v <= 3 : Math.abs(v) <= 2;
            if (well || u < -6 && v > 3) continue;
            c.b(u, y, v, lobby && y > F && y <= F + 5 ? "air" : y == F && lobby ? "@floor" : "@wall");
        }
        // the cells
        for (int k = 0; k < 4; k++) {
            int u = 10 + k * 5;
            for (int a = -3; a <= 3; a++) for (int v = 4; v <= 10; v++) for (int y = F - 1; y <= F + 5; y++) c.b(u + a, y, v, Math.abs(a) <= 1 && v >= 5 && v <= 8 && y > F && y <= F + 3 ? "air" : y == F ? "@floor" : "@wall");
            for (int a = -1; a <= 1; a++) for (int y = F + 1; y <= F + 3; y++) c.b(u + a, y, 4, "iron_bars");
            c.ironDoor(u, F + 1, 4, 2, false);
            c.b(u, F + 3, 4, "iron_block");
            c.b(u + 1, F + 2, 4, "polished_deepslate");
            c.b(u + 1, F + 2, 3, "lever[face=wall,facing=" + c.dir(2) + ",powered=false]");
            c.b(u - 1, F + 1, 8, "hay_block[axis=y]");
            c.being(u, F + 1, 7, "captive", "prison");
            c.lamp(u - 2, F + 5, 1, true);
        }
        c.being(20, F + 1, 0, "tank", "deep");
        c.being(8, F + 1, 0, "sword", "deep");
        c.being(-4, F + 1, 1, "sword", "deep");
        // the treasury: nobody digs into this
        int[] t = TREASURY;
        for (int u = t[0] - 3; u <= t[2] + 3; u++) for (int v = t[1] - 3; v <= t[3] + 3; v++) for (int y = F - 3; y <= F + 10; y++) {
            int d = Math.max(Math.max(Math.max(t[0] - u, u - t[2]), Math.max(t[1] - v, v - t[3])), Math.max(F + 1 - y, y - F - 7));
            if (d > 3) continue;
            c.b(u, y, v, d <= 0 ? "air" : d == 2 ? "bedrock" : d == 1 && y == F ? "polished_blackstone" : "reinforced_deepslate");
        }
        for (int u = DOOR[0]; u <= DOOR[2]; u++) for (int v = DOOR[1]; v <= DOOR[3]; v++) {
            for (int y = F + 1; y <= F + 3; y++) c.b(u, y, v, v == DOOR[1] + 1 ? "bedrock" : "lodestone");
            c.b(u, F, v, v == DOOR[1] + 1 ? "bedrock" : "reinforced_deepslate");
        }
        c.b(0, F + 1, 15, "vault[facing=" + c.dir(2) + ",ominous=true,vault_state=inactive]#vault");
        for (int s = -1; s <= 1; s += 2) {
            for (int v = 9; v <= 18; v++) for (int u = 4; u <= 6; u++) {
                int h = (int) (c.rnd(u * s, v, 64) * (u - 2.4));
                for (int y = 1; y <= h; y++) c.b(u * s, F + y, v, "@gold");
            }
            c.lamp(3 * s, F + 7, 11, true);
            c.lamp(3 * s, F + 7, 16, true);
        }
        c.goal("lobby", 0, F + 1, 1);
        c.goal("cells", 25, F + 1, 1);
    }

    /** Three rooms without a door. Who reads the sorcerer's notes knows where to dig. */
    private static void secrets(SCanvas c) {
        // behind the cells: the smooth wall
        vault(c, 15, F, 16, 4, 3);
        for (int u = 14; u <= 16; u++) for (int y = F + 1; y <= F + 3; y++) for (int v = 9; v <= 12; v++) c.b(u, y, v, v == 9 ? "smooth_basalt" : "tuff");
        c.chest(15, F + 1, 18, 2, "vault");
        c.chest(13, F + 1, 18, 2, "vault");
        // under the wheels of the great cavern
        int u0 = GREAT[0] + 27, v0 = GREAT[1] - 1, low = C - 9;
        vault(c, u0, low, v0, 4, 4);
        for (int y = low + 1; y <= C - 1; y++) c.facing(u0, y, v0 - 4, "ladder[waterlogged=false,", 0);
        for (int y = low + 6; y <= C - 1; y++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (a != 0 || b != 0) c.b(u0 + a, y, v0 - 4 + b, "@deep");
        c.b(u0, C, v0 - 4, "smooth_basalt");
        c.box(u0 - 1, low + 1, v0 + 2, u0 + 1, low + 1, v0 + 3, "polished_blackstone");
        c.b(u0, low + 2, v0 + 2, "chest[facing=" + c.dir(2) + ",type=single]#relic:circlet");
        for (int s = -1; s <= 1; s += 2) c.chest(u0 + 3 * s, low + 1, v0 + 3, 2, "vault");
        // past the cages of the laboratory
        int lu = LAB[0] + 36, lv = LAB[1] - 10;
        vault(c, lu, C, lv, 3, 3);
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) c.b(lu + a, C, lv + b, "gold_block");
        c.b(lu, C + 1, lv, "gold_block");
        c.b(lu, C + 2, lv, "chest[facing=" + c.dir(3) + ",type=single]#relic:casket");
        c.chest(lu, C + 1, lv + 3, 2, "vault");
        for (int u = LAB[0] + 26; u < lu - 3; u++) for (int y = C + 1; y <= C + 2; y++) c.b(u, y, lv, "smooth_basalt");
    }

    private static void vault(SCanvas c, int u, int y, int v, int ru, int rv) {
        for (int a = -ru - 1; a <= ru + 1; a++) for (int b = -rv - 1; b <= rv + 1; b++) for (int k = 0; k <= 5; k++) {
            boolean in = Math.abs(a) <= ru && Math.abs(b) <= rv && k > 0 && k < 5;
            c.b(u + a, y + k, v + b, in ? "air" : k == 0 ? "gilded_blackstone" : "polished_blackstone_bricks");
        }
        for (int s = -1; s <= 1; s += 2) {
            c.lamp(u + ru * s, y + 1, v - rv, false);
            for (int k = 1; k <= 2; k++) c.b(u + (ru) * s, y + k, v, k == 1 ? "gold_block" : "raw_gold_block");
        }
    }
}
