package com.github.xandergos.terraindiffusionmc.ironspire;

/** Below the plain: four pits, the forge caverns they open into, the tunnels between them, the prison and the treasury. */
final class SDeepV1 {
    private static final int F = SPlanV1.DEEP;
    /** Tunnels: from, to (plan coordinates). */
    private static final int[][] TUNNELS = {{72, -12, 46, -92}, {46, -92, -46, -92}, {-46, -92, -72, -12}, {72, 0, 30, 0}, {-72, 0, -6, 0}};
    /** Inside of the treasury, and its door in the lobby's wall: u and v from, to. */
    static final int[] TREASURY = {-6, 7, 6, 19}, DOOR = {-1, 4, 1, 6};

    private SDeepV1() {
    }

    private static int dome(double r) {
        return (int) (6 + 12 * Math.sqrt(Math.max(0, 1 - r * r / (SPlanV1.CAVE_R * SPlanV1.CAVE_R))));
    }

    static void build(SCanvasV1 c) {
        c.home();
        // rock first, then everything that is hollow, so no wall ends up in a neighbour's room
        for (int[] p : SPlanV1.PITS) cave(c, p, true);
        for (int[] t : TUNNELS) tunnel(c, t, true);
        for (int[] p : SPlanV1.PITS) cave(c, p, false);
        for (int[] t : TUNNELS) tunnel(c, t, false);
        for (int i = 0; i < SPlanV1.PITS.length; i++) {
            int[] p = SPlanV1.PITS[i];
            pit(c, p, i);
            c.at(p[0], F, p[1], 0);
            switch (i) {
                case 0 -> furnaces(c);
                case 1 -> smithies(c);
                case 2 -> breeding(c);
                default -> wheels(c);
            }
            c.home();
            well(c, p, i);
        }
        vaults(c);
    }

    private static void cave(SCanvasV1 c, int[] p, boolean rock) {
        int R = SPlanV1.CAVE_R + 3;
        for (int a = -R; a <= R; a++) for (int b = -R; b <= R; b++) {
            double r = Math.hypot(a, b), edge = SPlanV1.CAVE_R - 2.5 * c.p.noise((p[0] + a) / 5.0, (p[1] + b) / 5.0, 61);
            if (r > R) continue;
            int u = p[0] + a, v = p[1] + b, top = F + dome(r);
            if (rock) for (int y = F - 3; y <= top + 3; y++) c.b(u, y, v, y == F ? "@den" : "@deep");
            else if (r <= edge) c.clear(u, F + 1, v, u, top, v);
        }
    }

    private static void tunnel(SCanvasV1 c, int[] t, boolean rock) {
        double len = Math.hypot(t[2] - t[0], t[3] - t[1]), du = (t[2] - t[0]) / len, dv = (t[3] - t[1]) / len;
        for (int u = Math.min(t[0], t[2]) - 6; u <= Math.max(t[0], t[2]) + 6; u++) for (int v = Math.min(t[1], t[3]) - 6; v <= Math.max(t[1], t[3]) + 6; v++) {
            double along = (u - t[0]) * du + (v - t[1]) * dv, side = Math.abs((u - t[0]) * dv - (v - t[1]) * du);
            if (along < 0 || along > len || side > 5.5) continue;
            if (rock) {
                for (int y = F - 2; y <= F + 8; y++) c.b(u, y, v, y == F ? "@den" : "@deep");
                continue;
            }
            if (side > 2.6) continue;
            c.clear(u, F + 1, v, u, F + 5 - (int) (side / 1.6), v);
            if (side < 0.5 && Math.floorMod((int) along, 9) == 4) c.lamp(u, F + 5, v, true);
        }
    }

    private static void pit(SCanvasV1 c, int[] p, int i) {
        int R = SPlanV1.PIT_R;
        for (int a = -R - 3; a <= R + 3; a++) for (int b = -R - 3; b <= R + 3; b++) {
            double r = Math.hypot(a, b);
            int u = p[0] + a, v = p[1] + b;
            if (r <= R) c.clear(u, F + 12, v, u, 6, v);
            else if (r <= R + 2.5) {
                for (int y = F + 17; y <= 0; y++) c.b(u, y, v, y == 0 ? "@wall" : y % 6 == 0 ? "polished_basalt[axis=y]" : "@deep");
                if (r <= R + 1.2) c.b(u, 1, v, "deepslate_brick_wall");
            }
            // a gallery of planks halfway down
            if (r <= R && r > R - 3) c.b(u, -SPlanV1.TURN, v, "@plank");
            if (r <= R - 3 && r > R - 4 && Math.floorMod(a * 3 + b, 2) == 0) c.b(u, 1 - SPlanV1.TURN, v, "dark_oak_fence");
        }
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) {
            int a = k == 0 ? 9 * s : 0, b = k == 0 ? 0 : 9 * s;
            if (b != -9) c.box(p[0] + a, F + 1, p[1] + b, p[0] + a, -SPlanV1.TURN - 1, p[1] + b, "dark_oak_log[axis=y]");
        }
        // one bridge across, and the ladder down from it
        for (int b = -R; b <= R; b++) for (int a = -1; a <= 1; a++) c.b(p[0] + a, -SPlanV1.TURN, p[1] + b, "@plank");
        c.clear(p[0] - 1, 1 - SPlanV1.TURN, p[1] - R, p[0] + 1, 3 - SPlanV1.TURN, p[1] + R);
        c.goal("scaffold " + i, p[0], 1 - SPlanV1.TURN, p[1]);
        // a crane over the edge
        int s = p[0] > 0 ? 1 : -1;
        c.box(p[0] + 13 * s, 1, p[1] + 4, p[0] + 13 * s, 7, p[1] + 4, "dark_oak_log[axis=y]");
        c.beam(p[0] + 13 * s, 8, p[1] + 4, p[0] + 4 * s, 8, p[1] + 4, "stripped_dark_oak_log");
        c.chain(p[0] + 4 * s, -6, 7, p[1] + 4);
        c.barrel(p[0] + 4 * s, -7, p[1] + 4, null);
    }

    /** The staircase beside a pit, with a hut over its head. */
    private static void well(SCanvasV1 c, int[] p, int i) {
        c.at(p[0], 0, p[1] - 17, 0);
        SStairV1.build(c, F, 0, 5, "deepslate_bricks", "deepslate_brick");
        c.box(-4, 5, -4, 4, 5, 4, "deepslate_tiles");
        SStairV1.front(c, F, 6, "@den");
        for (int a = 1; a <= 4; a++) for (int v = 5; v <= 7; v++) for (int y = -SPlanV1.TURN; y <= 4 - SPlanV1.TURN; y++) c.b(a, y, v, "deepslate_bricks");
        SStairV1.front(c, -SPlanV1.TURN, 8, "@plank");
        SStairV1.right(c, 0, 6, "@road");
        c.fireLamp(3, 4, 3, true);
        c.goal("pit stair " + i, 5, 1, 2);
        c.goal("cavern " + i, 2, F + 1, 6);
        c.home();
    }

    /** The furnace hall: furnaces several stories high with lava behind their grates. */
    private static void furnaces(SCanvasV1 c) {
        for (int turn = 0; turn < 3; turn++) {
            int[] o = turn == 0 ? new int[]{15, 2} : turn == 1 ? new int[]{-2, 16} : new int[]{-15, -8};
            c.at(SPlanV1.PITS[0][0] + o[0], F, SPlanV1.PITS[0][1] + o[1], turn == 0 ? 3 : turn == 1 ? 2 : 1);
            for (int u = -4; u <= 4; u++) for (int v = -5; v <= 1; v++) for (int y = 0; y <= 10; y++) {
                boolean shell = Math.abs(u) == 4 || v == -5 || v == 1 || y == 0 || y == 10;
                boolean grate = v == 1 && Math.abs(u) <= 2 && y >= 2 && y <= 7 && y != 4;
                c.b(u, y, v, grate ? "iron_bars" : shell ? y == 4 || Math.abs(u) == 4 && v == 1 ? "polished_blackstone" : "polished_blackstone_bricks" : y <= 2 ? "lava[level=0]" : y == 3 ? "air" : y <= 5 ? "magma_block" : "air");
            }
            for (int s = -1; s <= 1; s += 2) for (int y = 1; y <= 2; y++) c.facing(3 * s, y, 2, "blast_furnace", 0);
            c.box(-1, 11, -3, 1, 14, -1, "polished_blackstone_bricks");
        }
        c.at(SPlanV1.PITS[0][0], F, SPlanV1.PITS[0][1], 0);
        for (int k = 0; k < 3; k++) c.facing(-3 + k * 3, 1, 2, "anvil", 1);
        c.barrel(9, 1, -12, "forge");
        c.chest(-8, 1, 13, 2, "forge");
        for (int[] q : new int[][]{{5, 5}, {-6, 5}, {6, -6}, {-5, -3}, {10, 9}}) c.being(q[0], 1, q[1], q[0] > 5 ? "tank" : "foot", "deep");
        c.being(0, 1, 7, "beast", "deep");
    }

    /** Smithies and armories along the wall. */
    private static void smithies(SCanvasV1 c) {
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
    private static void breeding(SCanvasV1 c) {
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
    private static void wheels(SCanvasV1 c) {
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
    private static void vaults(SCanvasV1 c) {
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
}
