package com.github.xandergos.terraindiffusionmc.ironspire;

/**
 * The ring wall: a cliff a thousand blocks across that people live in. Three floors of rooms lie behind a passage with dark
 * doors and narrow windows to the valley, a walkway runs on top, and the gatehouse lets one road through. Most of it is
 * worked out around the ring: {@code s} blocks along it from the middle of a stretch, {@code d} blocks out from the inner face.
 */
final class SWall {
    /** Stretches of the wall, and the length of one along its middle. */
    static final int STRETCHES = 96;
    private static final double MID = 485, LONG = 2 * Math.PI * MID / STRETCHES;
    private static final int DEEP = SPlan.RING_OUT - SPlan.RING_IN, FLOOR = SPlan.TURN, FLOORS = 3;
    /** Ends of the gate tunnel, and half the width of the gatehouse. */
    static final int GATE_IN = 462, GATE_OUT = 508, GATE_W = 44;
    /** The ring is drawn in this many pieces. */
    static final int PIECES = 32;

    private SWall() {
    }

    /** Whether a stretch is a stair chamber. */
    static boolean stair(int i) {
        return Math.floorMod(i, 6) == 3;
    }

    static double angle(int i, double s) {
        return ((i + 0.5) * LONG + s) / MID;
    }

    /** What a room is for. */
    static int kind(SPlan p, int i, int floor) {
        int k = (int) (p.h(i, floor, 7, 91) * 12) % 12;
        if (i % 8 == 1 && floor == i / 8 % 3) return 9;
        return k == 10 && floor != 0 ? 0 : k == 11 && floor == 0 ? 5 : k;
    }

    static void piece(SCanvas c, int n) {
        c.home();
        int per = STRETCHES / PIECES, i0 = n * per, i1 = i0 + per;
        double a0 = i0 * LONG / MID, a1 = i1 * LONG / MID;
        int[] b = bounds(a0, a1);
        for (int u = b[0]; u <= b[2]; u++) for (int v = b[1]; v <= b[3]; v++) {
            double r = Math.hypot(u, v), d = r - SPlan.RING_IN;
            if (d < 0 || d > DEEP || v > 0 && Math.abs(u) <= GATE_W) continue;
            double a = Math.atan2(u, v);
            if (a < 0) a += 2 * Math.PI;
            if (a < a0 || a >= a1) continue;
            int i = Math.min(STRETCHES - 1, (int) (a * MID / LONG));
            column(c, u, v, i, a * MID - (i + 0.5) * LONG, d);
        }
        for (int i = i0; i < i1; i++) {
            if (stair(i)) well(c, i);
            else if (!gated(i)) for (int f = 0; f < FLOORS; f++) room(c, i, f);
        }
        guards(c, a0, a1);
    }

    /** Whether a stretch lies in the gatehouse, at least in part. */
    private static boolean gated(int i) {
        return i <= 1 || i >= STRETCHES - 2;
    }

    static int[] bounds(double a0, double a1) {
        int[] b = {9999, 9999, -9999, -9999};
        for (int k = 0; k <= 16; k++) for (double r : new double[]{SPlan.RING_IN - 1, SPlan.RING_OUT + 1}) {
            double a = a0 + (a1 - a0) * k / 16;
            int u = (int) Math.round(Math.sin(a) * r), v = (int) Math.round(Math.cos(a) * r);
            b[0] = Math.min(b[0], u - 2);
            b[1] = Math.min(b[1], v - 2);
            b[2] = Math.max(b[2], u + 2);
            b[3] = Math.max(b[3], v + 2);
        }
        return b;
    }

    /** One column of the ring. */
    private static void column(SCanvas c, int u, int v, int i, double s, double d) {
        int W = SPlan.WALK;
        double as = Math.abs(s), n = c.p.noise(u / 9.0, v / 9.0, 31), fine = c.p.noise(u / 3.0, v / 3.0, 32);
        boolean stair = stair(i), gated = gated(i);
        for (int y = 1; y < W; y++) {
            // the outer side leans in and is broken like a cliff
            if (d > Math.max(24.7, DEEP - 0.5 - 3.0 * y / W - 3.0 * n * Math.min(1, y / 8.0) - 1.2 * fine)) break;
            int f = y / FLOOR, k = y % FLOOR;
            boolean open = false, face = d < 1.6;
            if (k > 0) {
                if (d >= 3 && d < 7.5) open = k <= 6 - (d < 4 || d > 6.5 ? 1 : 0);
                else if (stair) open = d >= 3 && d <= 23.5 && as < 14 && k <= 7;
                else if (!gated && d >= 8.6 && d <= 22.5 && as < LONG / 2 - 1) open = k <= 7 - (d < 9.6 || d > 21.5 || as > LONG / 2 - 2 ? 1 : 0);
                else if (!gated && d >= 7 && d < 9 && as < 1.3) open = k <= 3;
                else if (d < 3.2) {
                    // the dark doors, and the narrow windows over and beside them
                    if (f == 0 && as < 1.4) open = k <= 3;
                    else open = k >= 3 && k <= 5 && (Math.abs(as - 5) < 0.75 || Math.abs(as - 11) < 0.75);
                } else if (!gated && !stair && f > 0 && d > 22 && (as < 0.75 || Math.abs(as - 9) < 0.75)) open = k >= 2 && k <= 3;
            }
            if (open) continue;
            String m;
            if (face) {
                boolean frame = f == 0 && as < 3 && k <= 5 || k >= 2 && k <= 6 && (Math.abs(as - 5) < 1.8 || Math.abs(as - 11) < 1.8);
                m = frame ? "polished_deepslate" : k == 0 ? "deepslate_bricks" : d < 0.8 - fine * 1.2 + (k == 11 ? 0.8 : 0) ? null : "@rough";
            } else if (d > 24 || d > 1.6 && d < 2.6) m = "@rough";
            else m = k == 0 ? "@floor" : k > 8 ? "deepslate" : "@wall";
            if (m != null) c.b(u, y, v, m);
        }
        c.leg(u, 0, v, d > DEEP - 3 || d < 3 ? "@rough" : "@floor");
        // the walkway, a parapet to the valley, and crags for merlons on the other side
        if (d <= 24.5) {
            c.b(u, W, v, d < 1.6 || d > 22 ? "polished_deepslate" : "@floor");
            if (d < 1.2) c.b(u, W + 1, v, "deepslate_brick_wall");
        } else if (d <= 27) {
            int h = 2 + (int) (Math.max(0, n - 0.35) * 9 * (0.5 + fine));
            if (Math.floorMod((int) Math.round(s + 200), 5) < 2 && h < 4) h = 1;
            for (int y = W - 3; y <= W + h; y++) c.b(u, y, v, "@rough");
        }
    }

    // ---- placing things along the ring ----

    private static int u(int i, double s, double d) {
        return (int) Math.round(Math.sin(angle(i, s * MID / (SPlan.RING_IN + d))) * (SPlan.RING_IN + d));
    }

    private static int v(int i, double s, double d) {
        return (int) Math.round(Math.cos(angle(i, s * MID / (SPlan.RING_IN + d))) * (SPlan.RING_IN + d));
    }

    /** The quarter that comes closest to a direction along the ring: 0 out of it, 1 along it, 2 into the valley, 3 back along it. */
    private static int dir(int i, int way) {
        double a = angle(i, 0) + way * Math.PI / 2;
        return Math.floorMod((int) Math.round(a / (Math.PI / 2)), 4);
    }

    private static boolean put(SCanvas c, int i, double s, double d, int y, String m) {
        int u = u(i, s, d), v = v(i, s, d);
        if (!clear(c, u, y, v)) return false;
        c.b(u, y, v, m);
        return true;
    }

    /** Whether a spot is empty and has something under it. */
    private static boolean clear(SCanvas c, int u, int y, int v) {
        return STower.open(c, u, y, v) && c.drawn(u, y - 1, v) != null;
    }

    private static String facing(SCanvas c, int i, int way, String name) {
        return name + (name.indexOf('[') < 0 ? "[" : "") + "facing=" + c.dir(dir(i, way)) + "]";
    }

    private static String slab(String wood) {
        return wood + "_slab[type=top,waterlogged=false]";
    }

    private static void lamp(SCanvas c, int i, double s, double d, int y) {
        int u = u(i, s, d), v = v(i, s, d);
        if (c.drawn(u, y, v) == null && c.drawn(u, y + 1, v) != null) c.fireLamp(u, y, v, true);
    }

    private static void folk(SCanvas c, int i, double s, double d, int y, String kind, String group) {
        int u = u(i, s, d), v = v(i, s, d);
        if (clear(c, u, y, v) && STower.open(c, u, y + 1, v)) c.being(u, y, v, kind, group);
    }

    private static void bunk(SCanvas c, int i, double s, double d, int y, String colour) {
        int u = u(i, s, d), v = v(i, s, d), to = dir(i, 0), u1 = u + (to == 1 ? 1 : to == 3 ? -1 : 0), v1 = v + (to == 0 ? 1 : to == 2 ? -1 : 0);
        if (!clear(c, u, y, v) || !clear(c, u1, y, v1)) return;
        c.bed(u, y, v, to, colour);
    }

    /** One room. Everything keeps clear of the way from its door to the back wall. */
    private static void room(SCanvas c, int i, int f) {
        int y = f * FLOOR + 1;
        lamp(c, i, -6, 15, y + 6);
        lamp(c, i, 6, 15, y + 6);
        lamp(c, i, 0, 5, y + 5);
        String what = null, group = "folk", who = "servant";
        switch (kind(c.p, i, f)) {
            case 0 -> {
                for (int s = -13; s <= 13; s += 3) for (int d = 11; d <= 20; d += 5) if (Math.abs(s) > 1) bunk(c, i, s, d, y, d == 11 ? "gray" : "black");
                for (int s = -12; s <= 12; s += 6) put(c, i, s + 0.5, 14, y, "barrel[facing=up,open=false]");
                what = "bunks";
                who = f == 0 ? "foot" : "axe";
                group = "wall";
            }
            case 1 -> {
                for (int s = -13; s <= 13; s += 2) if (Math.abs(s) > 2) put(c, i, s, 21, y, s % 4 == 1 ? facing(c, i, 2, "smoker[lit=true,") : s % 4 == -3 ? "water_cauldron[level=3]" : facing(c, i, 2, "furnace[lit=false,"));
                for (int s = 4; s <= 11; s++) for (int o = -1; o <= 1; o += 2) put(c, i, s * o, 15, y, slab("spruce"));
                put(c, i, 6, 15, y + 1, "cake[bites=3]");
                put(c, i, -6, 15, y + 1, "potted_brown_mushroom");
                barrels(c, i, -13, 10, y, "stores");
                what = "kitchen";
            }
            case 2 -> {
                for (int d = 12; d <= 20; d += 4) for (int s = 4; s <= 12; s++) for (int o = -1; o <= 1; o += 2) {
                    put(c, i, s * o, d, y, slab("dark_oak"));
                    if (s % 2 == 0) put(c, i, s * o, d + 1, y, facing(c, i, 0, "dark_oak_stairs[half=bottom,shape=straight,"));
                    if (s == 8) put(c, i, s * o, d, y + 1, "candle[candles=3,lit=true]");
                }
                what = "mess";
                who = "foot";
                group = "wall";
            }
            case 3 -> {
                String[] m = {"crafting_table", "smithing_table", "fletching_table", "stripped_dark_oak_log[axis=y]", "loom", "stonecutter"};
                for (int s = -13; s <= 13; s += 3) for (int d = 12; d <= 21; d += 9) if (Math.abs(s) > 1) {
                    String w = m[Math.floorMod(s * 5 + d, m.length)];
                    put(c, i, s, d, y, w.equals("loom") || w.equals("stonecutter") ? facing(c, i, 2, w) : w);
                }
                barrels(c, i, 12, 16, y, "forge");
                what = "workshop";
            }
            case 4 -> {
                for (int s = -13; s <= 13; s += 2) for (int d = 11; d <= 21; d += 3) if (Math.abs(s) > 2 && c.rnd(i * 64 + s, d + f * 40, 92) < 0.55) put(c, i, s, d, y, c.rnd(s + i * 64, d, 93) < 0.5 ? "hay_block[axis=y]" : "brown_carpet");
                for (int s = -12; s <= 12; s += 8) put(c, i, s, 21.5, y + 2, "iron_chain[axis=y]");
                put(c, i, 5, 21, y, "water_cauldron[level=1]");
                what = "slaves";
            }
            case 5 -> {
                for (int s = -13; s <= 12; s += 5) for (int d = 11; d <= 20; d += 4) if (Math.abs(s) > 2) barrels(c, i, s, d, y, d == 15 && s == 7 ? "stores" : null);
                what = "store";
            }
            case 6 -> {
                for (int s = 4; s <= 11; s++) for (int o = -1; o <= 1; o += 2) for (int d = 13; d <= 18; d++) {
                    boolean rim = s == 4 || s == 11 || d == 13 || d == 18;
                    put(c, i, s * o, d, y, rim ? "polished_deepslate_slab[type=bottom,waterlogged=false]" : "water_cauldron[level=3]");
                }
                what = "wash";
            }
            case 7 -> {
                for (int d = 11; d <= 17; d += 2) for (int s = 3; s <= 9; s++) for (int o = -1; o <= 1; o += 2) put(c, i, s * o, d, y, facing(c, i, 2, "dark_oak_stairs[half=bottom,shape=straight,"));
                for (int s = -2; s <= 2; s++) put(c, i, s, 20, y, "polished_blackstone");
                put(c, i, 0, 20, y + 1, "white_concrete");
                for (int s = -2; s <= 2; s += 4) put(c, i, s, 20, y + 1, "soul_lantern[hanging=false]");
                what = "chapel";
            }
            case 8 -> {
                bunk(c, i, -10, 19, y, "red");
                for (int s = 5; s <= 8; s++) put(c, i, s, 14, y, slab("dark_oak"));
                put(c, i, 6, 14, y + 1, "candle[candles=4,lit=true]");
                put(c, i, 6, 16, y, facing(c, i, 0, "dark_oak_stairs[half=bottom,shape=straight,"));
                for (int s = 4; s <= 12; s++) for (int k = 0; k < 3; k++) put(c, i, s, 21, y + k, "@books");
                put(c, i, -5, 21, y, facing(c, i, 2, "chest[type=single,") + "#loot/stores");
                put(c, i, -12, 12, y, "cartography_table");
                what = "officer";
                who = "axe";
                group = "wall";
            }
            case 9 -> {
                armory(c, i, f, y);
                what = "armory";
                who = "crossbow";
                group = "wall";
            }
            case 10 -> {
                for (int o = -1; o <= 1; o += 2) for (int s = 4; s <= 13; s += 5) {
                    for (int d = 13; d <= 21; d++) put(c, i, s * o, d, y, "dark_oak_fence");
                    put(c, i, (s + 2) * o, 20, y, "hay_block[axis=y]");
                    put(c, i, (s + 3) * o, 20, y, "water_cauldron[level=3]");
                }
                folk(c, i, 6, 15, y, "horse", "pens");
                folk(c, i, -6, 15, y, "horse", "pens");
                what = "stable";
            }
            default -> {
                for (int s = -9; s <= 9; s += 9) put(c, i, s + 1, 20, y, "target");
                for (int s = -12; s <= 12; s += 8) put(c, i, s, 18, y, "barrel[facing=up,open=false]" + (s == 4 ? "#loot/arrows" : ""));
                put(c, i, -5, 12, y, "fletching_table");
                what = "lookout";
                who = "crossbow";
                group = "wall";
            }
        }
        if (group.equals("wall") ? (i + f) % 2 == 0 : (i * 3 + f) % 4 == 0) folk(c, i, 0, 14, y, who, group);
        if (what.equals("armory") || what.equals("chapel") || i % 16 == 5) c.goal(what + " " + i + "/" + f, u(i, 0, 13), y, v(i, 0, 13));
    }

    private static void barrels(SCanvas c, int i, double s, double d, int y, String loot) {
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int h = 1 + (int) (c.rnd(u(i, s, d) + a, v(i, s, d) + b + y, 94) * 3);
            for (int k = 0; k < h; k++) put(c, i, s + a, d + b, y + k, "barrel[facing=up,open=false]" + (loot != null && a + b + k == 0 ? "#loot/" + loot : ""));
        }
    }

    /** Suits of iron on stands, and the weapons beside them. Everything is there to be taken. */
    private static void armory(SCanvas c, int i, int f, int y) {
        int mode = (i / 8 + f) % 4;
        String[] low = {"iron_helmet,iron_chestplate,iron_boots", "iron_spear,iron_spear,iron_spear", "iron_sword,iron_axe,iron_sword", "bow,arrow,bow"};
        String[] high = {"iron_leggings,shield,iron_helmet", "shield,iron_spear,shield", "iron_axe,iron_sword,iron_axe", "crossbow,bow,crossbow"};
        for (int s = -13; s <= 13; s++) {
            if (Math.abs(s) < 3) continue;
            put(c, i, s, 21, y, "@plank");
            for (int k = 1; k <= 2; k++) put(c, i, s, 21, y + k, facing(c, i, 2, "dark_oak_shelf") + "#rack:" + (k == 1 ? low : high)[mode]);
        }
        for (int s = -12; s <= 12; s += 4) for (int d = 13; d <= 17; d += 4) if (Math.abs(s) > 2) folk(c, i, s, d, y, "stand", "things");
        for (int o = -1; o <= 1; o += 2) put(c, i, 10 * o, 10, y, facing(c, i, 0, "chest[type=single,") + "#loot/armory");
        for (int s = 4; s <= 7; s++) put(c, i, s, 10, y, "barrel[facing=up,open=false]" + (s == 5 ? "#loot/arrows" : ""));
    }

    /** A chamber with one of the stairs to the walkway. */
    private static void well(SCanvas c, int i) {
        int u = u(i, 0, 14), v = v(i, 0, 14), W = SPlan.WALK, rot = dir(i, 1);
        c.at(u, 0, v, rot);
        SStair.build(c, 0, W, W + 6, "deepslate_bricks", "deepslate_brick");
        for (int f = 0; f <= FLOORS; f++) {
            SStair.front(c, f * FLOOR, 6, "@floor");
            c.goal((f == FLOORS ? "walkway " : "wall stair ") + i + "/" + f, 2, f * FLOOR + 1, 6);
        }
        // a squat tower over it
        for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) {
            boolean rim = Math.abs(a) == 5 || Math.abs(b) == 5;
            c.b(a, W + 7, b, rim ? "polished_deepslate" : "@floor");
            if (rim && (a + b & 1) == 0) c.b(a, W + 8, b, "deepslate_bricks");
            if (Math.abs(a) + Math.abs(b) < 8) for (int k = 0; k <= 5 - Math.max(Math.abs(a), Math.abs(b)); k++) c.b(a, W + 8 + k, b, "deepslate_tiles");
        }
        c.b(0, W + 5, 4, "deepslate_bricks");
        c.b(5, W + 5, 0, "deepslate_bricks");
        c.home();
        for (int f = 0; f < FLOORS; f++) for (int o = -1; o <= 1; o += 2) lamp(c, i, 10 * o, 14, f * FLOOR + 7);
        for (int f = 0; f < FLOORS; f++) folk(c, i, f == 1 ? -10 : 10, 12, f * FLOOR + 1, f == 1 ? "crossbow" : "axe", "wall");
        folk(c, i, 10, 5, W + 1, "crossbow", "wall");
    }

    /** One pillager every forty blocks of the walkway. */
    private static void guards(SCanvas c, double a0, double a1) {
        int n = (int) Math.round(2 * Math.PI * MID / 40);
        for (int k = 0; k < n; k++) {
            double a = (k + 0.5) / n * 2 * Math.PI;
            if (a < a0 || a >= a1) continue;
            int u = (int) Math.round(Math.sin(a) * (SPlan.RING_IN + 20)), v = (int) Math.round(Math.cos(a) * (SPlan.RING_IN + 20));
            if (v > 0 && Math.abs(u) <= GATE_W) v = 484;
            c.being(u, SPlan.WALK + 1, v, "crossbow", "walk");
        }
    }

    // ---- the gatehouse ----

    static void gate(SCanvas c) {
        c.home();
        int W = SPlan.WALK;
        for (int u = -GATE_W; u <= GATE_W; u++) for (int v = GATE_IN; v <= GATE_OUT; v++) {
            int au = Math.abs(u);
            boolean tower = au >= 14 && au <= 32, edge = v == GATE_IN || v == GATE_OUT;
            // the two towers stand out, the rest keeps to the line of the wall
            if (!tower && au > 12 && (v < GATE_IN + 5 || v > GATE_OUT - 6)) continue;
            int top = tower ? W + 22 : au < 14 ? W + 8 : W + 1;
            for (int y = 1; y <= top; y++) {
                if (hollow(au, y, v)) continue;
                boolean rim = edge || au == 14 || au == 32, pier = edge && (tower ? (au - 14) % 9 == 0 : au == 13 || au == 9);
                if (edge && !pier && au > 6 && slit(au, y)) continue;
                c.b(u, y, v, pier ? "polished_basalt[axis=y]" : rim && y % FLOOR == 0 ? "polished_deepslate" : rim ? "@wall" : y % 12 == 0 ? "@floor" : au > 34 ? "@rough" : "@wall");
            }
            c.leg(u, 0, v, au <= 6 ? "@road" : "@floor");
            if (!tower && edge && Math.floorMod(u, 4) < 2) c.b(u, top + 1, v, "polished_deepslate");
        }
        // the heads of the towers stand out over their walls, and their feet spread
        for (int s = -1; s <= 1; s += 2) {
            for (int au = 12; au <= 34; au++) for (int v = GATE_IN - 2; v <= GATE_OUT + 2; v++) {
                int out = Math.max(Math.max(14 - au, au - 32), Math.max(GATE_IN - v, v - GATE_OUT)), top = W + 22;
                if (out == 2 || out == 1) {
                    for (int y = top - 4 + out; y <= top + 1; y++) c.b(s * au, y, v, y == top - 4 + out ? "polished_blackstone" : "@wall");
                    if (out == 2) for (int y = 2; y <= (Math.floorMod(au + v, 5) < 3 ? 4 : 1); y++) c.b(s * au, top + y, v, y == 4 ? "polished_deepslate" : "@wall");
                    if ((v > GATE_OUT || v < GATE_IN) && au > 14) for (int y = 1; y <= 10 - 4 * out; y++) c.b(s * au, y, v, y == 10 - 4 * out ? "polished_deepslate" : "@wall");
                    if ((v > GATE_OUT || v < GATE_IN) && au > 14) c.leg(s * au, 0, v, "@floor");
                }
            }
            // a horn on each corner
            for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) for (int y = 0; y < 13; y++) {
                int w = y < 5 ? 1 : 0;
                for (int e = 0; e <= w; e++) for (int f = 0; f <= w; f++)
                    c.b(s * (a == 0 ? 12 + e : 34 - e), W + 24 + y, b == 0 ? GATE_IN - 2 + f : GATE_OUT + 2 - f, "polished_blackstone");
            }
        }
        // a wall of iron at either end, each with two small leaves
        for (int end = 0; end < 2; end++) {
            int v = end == 0 ? GATE_IN + 2 : GATE_OUT - 2;
            for (int u = -6; u <= 6; u++) for (int y = 1; y <= 15; y++) if (hollow(Math.abs(u), y, v))
                c.b(u, y, v, u == 0 || y % 5 == 0 || Math.abs(u) == 6 ? "polished_blackstone" : y > 12 ? "iron_bars" : "gray_concrete");
            for (int s = -1; s <= 1; s += 2) {
                c.ironDoor(s, 1, v, 2, s < 0);
                for (int o = -1; o <= 1; o += 2) c.button(2 * s, 2, v + o, o > 0 ? 0 : 2);
            }
            hand(c, end);
        }
        for (int v = GATE_IN + 7; v < GATE_OUT - 4; v += 8) c.lamp(0, tunnel(0), v, true);
        for (int s = -1; s <= 1; s += 2) lodge(c, s);
        c.goal("gate, inside", 0, 1, GATE_IN - 3);
        c.goal("gate, outside", 0, 1, GATE_OUT + 4);
        for (int s = -1; s <= 1; s += 2) {
            c.being(3 * s, 1, GATE_OUT - 6, "tank", "gate");
            c.being(3 * s, 1, GATE_IN + 8, "tank", "gate");
            c.being(3 * s, 1, GATE_IN + 20, "foot", "gate");
            c.being(3 * s, 1, GATE_OUT + 5, "crossbow", "gate");
            c.being(20 * s, 1, 487, "crossbow", "gate");
            c.being(20 * s, 1, 490, "axe", "gate");
            c.being(20 * s, 13, 484, "crossbow", "gate");
            c.being(20 * s, 25, 484, "crossbow", "gate");
        }
    }

    /** Narrow windows in the gate towers, one row for each floor. */
    private static boolean slit(int au, int y) {
        return y > 1 && y < SPlan.WALK && y % FLOOR >= 3 && y % FLOOR <= 6 && (au == 18 || au == 28) || au == 23 && y > SPlan.WALK + 15 && y < SPlan.WALK + 20;
    }

    /** Height of the tunnel at a distance from its middle. */
    private static int tunnel(int au) {
        return au <= 2 ? 15 - au / 2 : 15 - au;
    }

    private static boolean hollow(int au, int y, int v) {
        int W = SPlan.WALK, k = y % FLOOR;
        if (au <= 6) {
            if (y <= tunnel(au)) return true;
            // the way over the tunnel
            return v >= 474 && v <= 494 && y > W && y <= W + 6;
        }
        boolean room = au >= 15 && au <= 31 && v >= 470 && v <= 500;
        if (y < W) {
            if (room && k > 0 && k <= 8) return true;
            // watch windows and a door to the tunnel
            if (y < FLOOR && au < 15) return Math.abs(v - 485) <= 1 && y <= 3 || (Math.abs(v - 476) <= 1 || Math.abs(v - 494) <= 1) && y >= 3 && y <= 4 && au != 10;
            // to the passage of the wall
            return au > 31 && v >= 473 && v <= 476 && k > 0 && k <= 4;
        }
        if (y == W) return false;
        // the walkway goes through the towers
        return v >= 474 && v <= 494 && y <= W + 6 && (au > 15 && au < 31 || Math.abs(v - 484) <= 2 && y <= W + 4 || au > 32 || au < 14);
    }

    /** What is in a gate tower: guard rooms with a stair, and the porter's lodge on the ground. */
    private static void lodge(SCanvas c, int s) {
        int W = SPlan.WALK;
        c.at(s * 23, 0, 477, 2);
        SStair.build(c, 0, W, W + 6, "deepslate_bricks", "deepslate_brick");
        for (int y = 0; y <= W; y += FLOOR) SStair.right(c, y, 5, "@floor");
        c.home();
        for (int f = 0; f < FLOORS; f++) {
            int y = f * FLOOR + 1;
            for (int o = -5; o <= 5; o += 10) c.fireLamp(s * 23 + o, y + 7, 488, true);
            c.b(s * 30, y, 499, "crafting_table");
            for (int v = 486; v <= 498; v += 3) {
                int u = s * 30;
                if (f == 1) c.bed(u - s, y, v, s > 0 ? 1 : 3, "gray");
                else c.barrel(u, y, v, v == 492 ? "stores" : null);
            }
            for (int u = 18; u <= 22; u++) c.b(s * u, y, 494, slab("dark_oak"));
            c.b(s * 20, y + 1, 494, "candle[candles=3,lit=true]");
            c.goal("gate tower " + s + " " + f, s * 18, y, 488);
        }
        c.chest(s * 27, 1, 499, 2, "stores");
        c.goal("over the gate " + s, 0, W + 1, 484);
        c.goal("walkway at the gate " + s, s * 38, W + 1, 484);
    }

    private static void hand(SCanvas c, int end) {
        int v = end == 0 ? GATE_IN : GATE_OUT, out = end == 0 ? -1 : 1;
        // black cloth with the white hand, over the mouth and down both towers
        for (int u = -9; u <= 9; u++) for (int y = 20; y <= 41; y++) if (y > 21 + Math.abs(u) % 3) c.b(u, y, v + out, "black_wool");
        STower.hand(c, 0, 24, v + 2 * out, 2);
        for (int s = -1; s <= 1; s += 2) {
            for (int u = 18; u <= 28; u++) for (int y = 20; y <= 50; y++) if (y > 21 + Math.abs(u - 23) % 3) c.b(s * u, y, v + out, "black_wool");
            STower.hand(c, s * 23, 32, v + 2 * out, 1);
        }
        for (int u = -4; u <= 4; u++) c.b(u, 18 - Math.abs(u) / 2, v, "polished_blackstone");
    }

    /** The pillar before the gate: a long white hand, closed but for the finger that points at the gate. */
    static void stoneHand(SCanvas c) {
        c.home();
        int u = -24, v = 519;
        for (int a = -6; a <= 6; a++) for (int b = -6; b <= 6; b++) if (Math.hypot(a, b) < 6.4) {
            c.leg(u + a, 0, v + b, "polished_blackstone_bricks");
            c.b(u + a, 1, v + b, "polished_blackstone_bricks");
            if (Math.hypot(a, b) < 5) c.b(u + a, 2, v + b, "polished_blackstone");
        }
        // the arm
        for (int y = 3; y <= 20; y++) {
            double r = 3.6 - 1.2 * Math.sin((y - 3) / 17.0 * Math.PI) + (y > 17 ? 0.4 : 0);
            for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) if (Math.hypot(a * 0.85, b) <= r) white(c, u + a, y, v + b);
        }
        // the fist, and the thumb over it
        for (int a = -5; a <= 5; a++) for (int b = -4; b <= 4; b++) for (int y = 19; y <= 30; y++) {
            double e = Math.pow(a / 4.6, 2) + Math.pow(b / 3.4, 2) + Math.pow((y - 24.5) / 5.4, 2);
            if (e <= 1) white(c, u + a, y, v + b);
        }
        double l = Math.hypot(-u, GATE_OUT - v), du = -u / l, dv = (GATE_OUT - v) / l;
        for (double t = 3; t <= 14; t += 0.4) {
            double r = t < 12 ? 1.5 : 1.1;
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int k = -2; k <= 2; k++) if (a * a + b * b + k * k <= r * r) white(c, (int) Math.round(u + du * t) + a, 27 + k, (int) Math.round(v + dv * t) + b);
            if (t < 7) for (int f = 0; f < 3; f++) for (int a = -1; a <= 1; a++) for (int k = 0; k <= 1; k++) white(c, (int) Math.round(u + du * Math.min(t, 5.5)) + a, 25 - 2 * f - k, (int) Math.round(v + dv * Math.min(t, 5.5)));
        }
        c.goal("white hand", u + 9, 1, v);
    }

    private static void white(SCanvas c, int u, int y, int v) {
        float r = c.rnd(u * 3 + y, v * 5 - y, 95);
        c.b(u, y, v, r < 0.6 ? "calcite" : r < 0.9 ? "smooth_quartz" : "diorite");
    }
}
