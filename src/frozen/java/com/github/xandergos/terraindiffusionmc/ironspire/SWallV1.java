package com.github.xandergos.terraindiffusionmc.ironspire;

/** The ring wall with its rooms, its arrow gallery and its walkway, the gate tunnel, and the stairs inside the wall. */
final class SWallV1 {
    /** Direction and place of the stairs along the ring: quarter turn, then the offset to the right. */
    private static final int[][] WELLS = {{0, -34, 138}, {0, 34, 138}, {1, 0, 143}, {2, 0, 143}, {3, 0, 143}, {0, 101, 101}, {0, -101, 101}, {2, 101, 101}, {2, -101, 101}};
    private static final int CHAMBERS = 24;
    /** Ends of the gate tunnel. */
    static final int GATE_IN = 136, GATE_OUT = 172;

    private SWallV1() {
    }

    static void build(SCanvasV1 c) {
        c.home();
        ring(c);
        gate(c);
        for (int[] w : WELLS) well(c, w);
        c.home();
        posts(c);
    }

    private static void ring(SCanvasV1 c) {
        int R = SPlanV1.RING_OUT + 7, W = SPlanV1.WALK, G = SPlanV1.GALLERY;
        for (int u = -R; u <= R; u++) for (int v = -R; v <= R; v++) {
            double r = Math.hypot(u, v);
            if (r < SPlanV1.RING_IN || r > R) continue;
            double a = Math.atan2(u, v) / (2 * Math.PI);
            a -= Math.floor(a);
            if (r > SPlanV1.RING_OUT) {
                // rough rock outside, higher and lower along the wall
                double out = (r - SPlanV1.RING_OUT) / 7, n = c.p.noise(u / 7.0, v / 7.0, 31);
                int top = (int) ((1 - out) * 23 * (0.45 + 0.75 * n));
                if (top > 0) {
                    for (int y = 1; y <= top; y++) c.b(u, y, v, "@rough");
                    c.leg(u, 0, v, "@rough");
                }
                continue;
            }
            double k = a * CHAMBERS, mid = Math.floor(k) + 0.5, arc = (k - mid) / CHAMBERS * 2 * Math.PI * 154;
            boolean passage = r >= 151 && r <= 156;
            for (int y = 1; y <= W; y++) {
                boolean room = passage && Math.abs(arc) <= 15 && y <= 7, gallery = passage && y > G && y <= G + 5;
                boolean door = r < 151 && Math.abs(arc) <= 1.2 && y <= 3;
                boolean slit = r > 156 && y >= G + 2 && y <= G + 3 && Math.abs(arc - Math.round(arc / 8) * 8) < 0.7;
                if (door || room || gallery || slit) c.e(u, y, v);
                else c.b(u, y, v, y == W || y == G ? "@floor" : r < 149 ? "polished_deepslate" : "@wall");
            }
            c.leg(u, 0, v, "@floor");
            if (r >= SPlanV1.RING_OUT - 1) {
                c.b(u, W + 1, v, "@wall");
                if (Math.floorMod((int) Math.round(a * 2 * Math.PI * 160), 4) < 2) c.b(u, W + 2, v, "@wall");
            } else if (r < SPlanV1.RING_IN + 1) c.b(u, W + 1, v, "deepslate_brick_wall");
        }
        // what stands in the rooms and the gallery, along the outer side of the passage
        for (int i = 0; i < CHAMBERS; i++) for (int s = -12; s <= 12; s += 3) {
            double a = ((i + 0.5) / CHAMBERS + s / (2 * Math.PI * 154)) * 2 * Math.PI;
            int u = (int) Math.round(Math.sin(a) * 155.3), v = (int) Math.round(Math.cos(a) * 155.3);
            if (!c.free(u, 1, v)) continue;
            switch (i % 4) {
                case 0 -> {
                    c.b(u, 1, v, "hay_block[axis=y]");
                    if (s % 6 == 0) c.b(u, 2, v, "brown_carpet");
                }
                case 1 -> c.barrel(u, 1, v, s == 0 ? "stores" : null);
                case 2 -> c.b(u, 1, v, s % 6 == 0 ? "smithing_table" : "stripped_dark_oak_log[axis=y]");
                default -> c.b(u, 1, v, s % 6 == 0 ? "crafting_table" : "dark_oak_fence");
            }
            if (s % 6 == 0) for (int f : new int[]{0, SPlanV1.GALLERY}) {
                int lu = (int) Math.round(Math.sin(a) * 153.5), lv = (int) Math.round(Math.cos(a) * 153.5), y = f == 0 ? 7 : f + 5;
                if (c.free(lu, y, lv)) c.fireLamp(lu, y, lv, true);
            }
        }
    }

    /** A long tunnel with iron doors in the middle and a guard room on both sides. */
    private static void gate(SCanvasV1 c) {
        int W = SPlanV1.WALK, mid = 154;
        for (int u = -18; u <= 18; u++) for (int v = GATE_IN; v <= GATE_OUT; v++) {
            int au = Math.abs(u);
            boolean edge = v == GATE_IN || v == GATE_OUT || au == 18;
            int top = W + (au >= 12 ? 8 : 2);
            for (int y = 1; y <= top; y++) c.b(u, y, v, edge && (u + v) % 3 == 0 ? "polished_basalt[axis=y]" : "@wall");
            c.leg(u, 0, v, "@floor");
            if (edge && Math.floorMod(u + v, 4) < 2) c.b(u, top + 1, v, "@wall");
            if (au <= 3) {
                c.b(u, 0, v, "@road");
                for (int y = 1; y <= 9 - Math.max(0, au - 1); y++) c.e(u, y, v);
            }
            // the walkway goes through the gatehouse
            if (v >= 151 && v <= 157) {
                c.b(u, W, v, "@floor");
                c.clear(u, W + 1, v, u, W + (au >= 12 ? 4 : 2), v);
                if (au < 12) c.clear(u, W + 3, v, u, W + 5, v);
            }
        }
        // the doors: a wall of iron with two leaves
        for (int u = -3; u <= 3; u++) for (int y = 1; y <= 9; y++) if (c.free(u, y, mid)) c.b(u, y, mid, y == 3 || y == 6 || Math.abs(u) == 2 && y > 3 ? "iron_block" : y > 6 ? "iron_bars" : "iron_block");
        for (int s = -1; s <= 1; s += 2) {
            c.ironDoor(s, 1, mid, 2, s < 0);
            for (int o = -1; o <= 1; o += 2) c.button(2 * s, 2, mid + o, o > 0 ? 0 : 2);
        }
        for (int v = GATE_IN + 4; v < GATE_OUT; v += 7) if (Math.abs(v - mid) > 2) c.lamp(0, 9, v, true);
        for (int s = -1; s <= 1; s += 2) {
            for (int v0 : new int[]{140, 158}) {
                for (int u = 6; u <= 15; u++) for (int v = v0; v <= v0 + 9; v++) c.clear(u * s, 1, v, u * s, 5, v);
                for (int u = 4; u <= 5; u++) c.clear(u * s, 1, v0 + 4, u * s, 2, v0 + 4);
                c.box(15 * s, 1, v0, 15 * s, 2, v0 + 1, "barrel[facing=up,open=false]");
                c.b(14 * s, 1, v0 + 9, "crafting_table");
                c.b(15 * s, 1, v0 + 8, "hay_block[axis=y]");
                c.b(15 * s, 1, v0 + 6, "hay_block[axis=y]");
                c.chest(8 * s, 1, v0 + 9, 2, "stores");
                c.fireLamp(10 * s, 5, v0 + 4, true);
                c.goal("guard room " + s + " " + v0, 9 * s, 1, v0 + 4);
            }
        }
        c.goal("gate, inside", 0, 1, GATE_IN - 3);
        c.goal("gate, outside", 0, 1, GATE_OUT - 2);
        // the white hand over both mouths
        for (int v : new int[]{GATE_IN, GATE_OUT}) {
            c.box(-1, 14, v, 1, 16, v, "white_concrete");
            for (int u = -2; u <= 2; u += 2) c.box(u, 17, v, u, 19 - Math.abs(u) / 2, v, "white_concrete");
            c.b(3, 15, v, "white_concrete");
        }
    }

    private static void well(SCanvasV1 c, int[] w) {
        int u = w[0] == 0 ? w[1] : w[0] == 1 ? w[2] : w[0] == 2 ? -w[1] : -w[2], v = w[0] == 0 ? w[2] : w[0] == 1 ? w[1] : w[0] == 2 ? -w[2] : w[1];
        int W = SPlanV1.WALK;
        c.at(u, 0, v, w[0]);
        SStairV1.build(c, 0, W, W + 5, "deepslate_bricks", "deepslate_brick");
        SStairV1.right(c, 0, 5, "polished_deepslate");
        for (int y : new int[]{SPlanV1.GALLERY, W}) for (int b = 4; b < 30; b++) {
            double r = c.radius(2, b);
            if (r > 154.5) break;
            for (int a = 2; a <= 3; a++) {
                c.b(a, y, b, "polished_deepslate");
                c.clear(a, y + 1, b, a, y + 3, b);
            }
            // where the way leaves the wall it has sides of its own
            for (int a : new int[]{1, 4}) if (c.radius(a, b) < SPlanV1.RING_IN + 1) {
                c.b(a, y, b, "deepslate_bricks");
                for (int k = 1; k <= (y == W ? 1 : 4); k++) c.b(a, y + k, b, "deepslate_bricks");
            }
            if (r < SPlanV1.RING_IN + 1 && y != W) for (int a = 1; a <= 4; a++) c.b(a, y + 4, b, "deepslate_bricks");
        }
        c.goal("wall stair " + u + " " + v, 5, 1, 2);
        c.goal("gallery " + u + " " + v, 2, SPlanV1.GALLERY + 1, 3);
        int out = 4;
        while (c.radius(2, out) < 154) out++;
        c.goal("walkway " + u + " " + v, 2, W + 1, out - 1);
        c.home();
    }

    private static void posts(SCanvasV1 c) {
        for (int i = 0; i < 20; i++) {
            double a = (i + 0.5) / 20 * 2 * Math.PI;
            boolean high = i % 2 == 0;
            c.being((int) Math.round(Math.sin(a) * 153), (high ? SPlanV1.WALK : SPlanV1.GALLERY) + 1, (int) Math.round(Math.cos(a) * 153), i % 4 == 2 ? "crossbow" : "archer", "wall");
        }
        for (int i = 0; i < CHAMBERS; i += 2) {
            double a = (i + 0.5) / CHAMBERS * 2 * Math.PI;
            c.being((int) Math.round(Math.sin(a) * 153), 1, (int) Math.round(Math.cos(a) * 153), i % 4 == 0 ? "foot" : "sword", "wall");
        }
        for (int s = -1; s <= 1; s += 2) {
            c.being(2 * s, 1, GATE_OUT - 4, "tank", "gate");
            c.being(2 * s, 1, GATE_IN + 6, "tank", "gate");
            c.being(10 * s, 1, 144, "foot", "gate");
            c.being(10 * s, 1, 162, "sword", "gate");
        }
    }
}
