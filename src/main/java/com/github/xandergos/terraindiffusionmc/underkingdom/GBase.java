package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The military base on the right of the avenue: a walled fort with a gatehouse, barracks for the garrison, a training yard
 * with targets and siege engines, the command keep, a stable for the war horses and, walled off from it, the beast pens.
 * Local frame: forward is toward the avenue, 60 blocks to each side and 54 front and back.
 */
final class GBase {
    static final int W = 60, D = 54, HIGH = 12;

    private GBase() {
    }

    private static void part(GPlan p, String name, int u0, int v0, int u1, int v1, java.util.function.Consumer<GCanvas> build) {
        p.add(GPart.local(p, name, GPlan.QUARTER, GPlan.QUARTER, 3, u0, v0, u1, v1, true, build));
    }

    static void layout(GPlan p) {
        for (int s = -1; s <= 1; s += 2) {
            int side = s;
            part(p, "base wall", s > 0 ? W - 1 : -W - 3, -D + 7, s > 0 ? W + 3 : -W + 1, D - 7, c -> curtain(c, side));
            for (int t = -1; t <= 1; t += 2) {
                int end = t;
                part(p, "base wall", s > 0 ? 9 : -W + 7, t > 0 ? D - 1 : -D - 3, s > 0 ? W - 7 : -9, t > 0 ? D + 3 : -D + 1, c -> curtainEnd(c, side, end));
                part(p, "base tower", s * W - 10, t * D - 10, s * W + 10, t * D + 10, c -> tower(c.shift(side * W, 0, end * D, 0), side, end));
            }
        }
        part(p, "base wall", -8, -D - 3, 8, -D + 1, c -> run(c, -8, 8, -1));
        part(p, "base gate", -12, D - 6, 12, D + 8, GBase::gate);
        part(p, "training yard", -30, -12, 30, 44, GBase::yard);
        part(p, "barracks", -58, 4, -32, 44, c -> barracks(c.shift(-45, 0, 24, 1), true));
        part(p, "barracks", -58, -36, -32, 2, c -> barracks(c.shift(-45, 0, -17, 1), false));
        part(p, "command keep", -17, -52, 17, -16, c -> keep(c.shift(0, 0, -34, 0)));
        part(p, "war horses", 33, -2, 57, 45, c -> stable(c.shift(45, 0, 22, 0)));
        part(p, "beast pens", 20, -46, 57, 0, c -> pens(c.shift(39, 0, -23, 0)));
        part(p, "base smithy", -57, -53, -20, -37, c -> smithy(c.shift(-38, 0, -45, 0)));
    }

    // ---- walls ----

    /** One column of the curtain wall; {@code o} runs from the inside (-1) to the outer face (3), {@code k} along the wall. */
    private static void column(GCanvas c, int u, int v, int o, int k) {
        boolean pier = Math.floorMod(k, 9) == 0;
        if (o == 3 && !pier) {
            c.b(u, HIGH, v, "deepslate_brick_slab[type=top]");
            c.b(u, HIGH + 1, v, (k & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall");
            if (Math.floorMod(k, 9) == 4) c.b(u, HIGH - 5, v, "soul_lantern[hanging=true]");
            if (Math.floorMod(k, 9) == 4) c.b(u, HIGH - 4, v, "polished_blackstone");
            return;
        }
        c.leg(u, 0, v, "@rough");
        for (int y = 0; y <= HIGH; y++) c.b(u, y, v, y == 0 ? "@rough" : y == 4 || y == HIGH ? "polished_tuff" : o == 2 && Math.floorMod(k, 9) == 4 && y > 5 && y < 9 ? "polished_blackstone" : "@wall");
        if (o == 3) c.b(u, HIGH + 1, v, "deepslate_bricks");
        if (o == 3) c.b(u, HIGH + 2, v, "deepslate_brick_slab[type=bottom]");
        if (o == -1) {
            c.b(u, HIGH + 1, v, "deepslate_brick_wall");
            if (pier) c.lamp(u, HIGH + 2, v, false, false);
        }
    }

    private static void curtain(GCanvas c, int s) {
        for (int v = -D + 7; v <= D - 7; v++) for (int o = -1; o <= 3; o++) column(c, s * (W + o), v, o, v);
    }

    private static void curtainEnd(GCanvas c, int s, int t) {
        run(c, s > 0 ? 9 : -W + 7, s > 0 ? W - 7 : -9, t);
    }

    private static void run(GCanvas c, int u0, int u1, int t) {
        for (int u = u0; u <= u1; u++) for (int o = -1; o <= 3; o++) column(c, u, t * (D + o), o, u);
    }

    private static void tower(GCanvas c, int s, int t) {
        int top = 21;
        for (int u = -8; u <= 8; u++) for (int v = -8; v <= 8; v++) {
            double d = Math.hypot(u, v);
            if (d > 7.6) continue;
            c.leg(u, 0, v, "@rough");
            for (int y = 0; y <= top; y++) {
                boolean shell = d > 5.4 || y == 0 || y == HIGH || y == top;
                c.b(u, y, v, !shell ? "minecraft:air" : y == 0 ? "@rough" : y % 12 == 4 || y == HIGH ? "polished_tuff" : d > 5.4 && (Math.abs(u) < 1 || Math.abs(v) < 1) && y % 6 == 3 ? "shroomlight" : "@wall");
            }
        }
        c.spiral(0, 0, 1.2, 4.6, 0, HIGH, 12, s * t > 0 ? 0.25 : 0.75, "polished_deepslate");
        c.spiral(0, 0, 1.2, 4.6, HIGH, top, 9, s * t > 0 ? 0.25 : 0.75, "polished_deepslate");
        c.ring(0, 1, top, 0, -1, 1.2, "polished_blackstone_bricks");
        // doors: into the yard below, onto both walls at walkway level
        for (int y = 1; y <= 3; y++) for (int k = 5; k <= 8; k++) for (int o = -1; o <= 1; o++) {
            c.e(o, y, -t * k);
            c.e(o - s, HIGH + y, -t * k);
            c.e(-s * k, HIGH + y, o - t);
        }
        GWall.crown(c, 7.6, top, false, s * t > 0 ? 0.25 : 0.75, 4.6);
        GWall.bowl(c, 0, top + 3, 0, 2.6, 4);
        c.ring(0, top + 1, top + 2, 0, -1, 1.2, "polished_blackstone_bricks");
    }

    private static void gate(GCanvas c) {
        int h = 19;
        for (int u = -12; u <= 12; u++) for (int v = D - 4; v <= D + 5; v++) {
            c.leg(u, 0, v, "@rough");
            for (int y = 0; y <= h; y++) {
                boolean open = y > 0 && GCanvas.arch(u, y, 3, 6), tower = Math.abs(u) > 6;
                if (!tower && (v < D - 2 || v > D + 3)) {
                    if (y > 0) c.e(u, y, v);
                    else c.b(u, 0, v, "@floor");
                    continue;
                }
                boolean walk = v >= D - 1 && v <= D + 1 && y > HIGH && y <= HIGH + 3;
                if (y > 16 && !tower) continue;
                c.b(u, y, v, open || walk ? "minecraft:air" : y == 0 ? "@floor" : y % 6 == 4 ? "polished_tuff" : tower && Math.abs(Math.abs(u) - 9) < 1 && y % 6 == 1 && y > 6 && (v == D + 5 || v == D - 4) ? "shroomlight" : "@wall");
                if (open && y > 6) c.b(u, y, D + 2, "iron_bars");
            }
            boolean rim = Math.abs(u) == 12 || Math.abs(u) == 7 || v == D - 4 || v == D + 5;
            if (Math.abs(u) > 6 && rim) c.b(u, h + 1, v, (u + v & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall");
        }
        for (int s = -1; s <= 1; s += 2) {
            GWall.bowl(c, 9 * s, h + 3, D, 2, 3);
            c.box(9 * s, h + 1, D, 9 * s, h + 2, D, "polished_blackstone_bricks");
            c.being(5 * s, 1, D + 6, "city_guard");
            for (int k = 0; k < 9; k++) for (int u = -1; u <= 1; u++) if (k < 8 || u == 0) c.b(9 * s + u, 15 - k, D + 6, k == 0 ? "stripped_dark_oak_log[axis=" + c.axis('u') + "]" : u == 0 ? k == 3 ? "yellow_wool" : "red_wool" : "black_wool");
        }
        // crossed swords over the arch
        for (int k = -4; k <= 4; k++) for (int s = -1; s <= 1; s += 2) c.b(k * s, 12 + (k + 4) / 2, D + 4, k < -2 ? "waxed_copper_block" : "smooth_quartz");
    }

    // ---- training yard ----

    private static void yard(GCanvas c) {
        for (int u = -30; u <= 30; u++) for (int v = -12; v <= 44; v++) {
            if (u > 19 && v < 1) continue;
            c.leg(u, 0, v, "cobbled_deepslate");
            boolean road = Math.abs(u) <= 3 || v < -7;
            boolean rim = Math.abs(u) == 30 || v == 44 || Math.abs(u) == 4 && v >= -7;
            c.b(u, 0, v, rim && Math.abs(u) > 3 ? "polished_blackstone_bricks" : road ? "@floor" : "@yard");
        }
        // left: sparring rings with training figures; right: the archery range
        for (int k = 0; k < 2; k++) {
            int cv = 5 + k * 26;
            c.ring(-17, 0, 0, cv, 7.4, 8.6, "polished_blackstone_bricks");
            c.ring(-17, 0, 0, cv, -1, 7.4, "sand");
            for (int a = 0; a < 6; a++) {
                int u = -17 + (int) Math.round(Math.cos(a * Math.PI / 3) * 8), v = cv + (int) Math.round(Math.sin(a * Math.PI / 3) * 8);
                c.b(u, 1, v, "polished_blackstone_brick_wall");
                c.lamp(u, 2, v, a % 2 == 0, false);
            }
            for (int a = 0; a < 3; a++) dummy(c, -21 + a * 4, cv + (a == 1 ? 3 : -2), a);
        }
        for (int k = 0; k < 4; k++) {
            int v = 3 + k * 6;
            for (int b = 8; b <= 26; b++) if (b % 6 == 2) c.b(b, 0, v + 3, "polished_blackstone");
            for (int y = 1; y <= 3; y++) for (int o = -1; o <= 1; o++) c.b(27, y, v + o, "hay_block[axis=" + c.axis('u') + "]");
            c.b(26, 2, v, "target");
            c.b(9, 1, v, "dark_oak_fence");
            c.b(9, 2, v, "lantern[hanging=false]");
            c.b(9, 1, v + 1, "dark_oak_fence");
            c.b(9, 1, v - 1, "dark_oak_fence");
        }
        c.chest(8, 1, 25, 3, "base");
        catapult(c.shift(17, 0, 34, 0));
        c.shift(-17, 0, -34, 0);
        for (int s = -1; s <= 1; s += 2) for (int v = -5; v <= 41; v += 23) {
            GWall.bowl(c, 5 * s + s, 3, v, 2.2, 3);
            c.box(6 * s, 1, v, 6 * s, 2, v, "polished_blackstone_bricks");
        }
        c.being(-17, 1, 18, "city_guard");
    }

    private static void dummy(GCanvas c, int u, int v, int k) {
        c.b(u, 1, v, "dark_oak_fence");
        c.b(u, 2, v, "hay_block[axis=y]");
        c.b(u - 1, 2, v, "dark_oak_fence");
        c.b(u + 1, 2, v, "dark_oak_fence");
        c.b(u, 3, v, "carved_pumpkin[facing=" + c.dir(k) + "]");
    }

    private static void catapult(GCanvas c) {
        for (int s = -1; s <= 1; s += 2) {
            c.beam(3 * s, 2, -6, 3 * s, 2, 6, "stripped_dark_oak_log");
            for (int v = -5; v <= 5; v += 10) {
                c.ring(4 * s, 0, 0, v, -1, 0, "@yard");
                for (int a = -1; a <= 1; a++) for (int y = 1; y <= 3; y++) c.b(4 * s, y, v + a, a == 0 && y == 2 ? "waxed_copper_block" : "spruce_planks");
            }
            c.beam(3 * s, 3, 0, 3 * s, 7, 0, "stripped_dark_oak_log");
        }
        c.beam(-3, 2, -6, 3, 2, -6, "stripped_dark_oak_log");
        c.beam(-3, 2, 6, 3, 2, 6, "stripped_dark_oak_log");
        c.beam(-3, 7, 0, 3, 7, 0, "dark_oak_log");
        c.limb(0, 3.6, -7, 0, 11, 5, 0.6, 0.6, "stripped_spruce_wood");
        for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) c.b(u, 3, -7 + v, u == 0 && v == 0 ? "spruce_planks" : "spruce_fence");
        c.b(0, 4, -7, "magma_block");
        c.box(-1, 11, 5, 1, 13, 7, "cobbled_deepslate");
        c.chain(0, 5, 6, 0);
    }

    // ---- buildings ----

    private static void barracks(GCanvas c, boolean mess) {
        int w = 10, d = 11, fh = 5;
        GHouse.shell(c, w, d, 2, fh, GHouse.ARMY, true);
        GHouse.stair(c, w, d, 0, fh, "dark_oak_planks");
        for (int f = 0; f < 2; f++) {
            int y = f * fh;
            for (int s = -1; s <= 1; s += 2) for (int v = -d + (s < 0 ? 8 : 3); v <= d - 3; v += 3) {
                if (f == 0 && mess && s > 0) continue;
                // bunks: a bed below, a bed above on a plank
                int u = s * (w - 2);
                c.bed(u, y + 1, v, s > 0 ? 1 : 3, f == 0 ? "red" : "black");
                c.b(u, y + 2, v + 1, "dark_oak_fence");
                c.b(u - s, y + 1, v, "minecraft:air");
                c.b(u, y + 1, v + 1, "barrel[facing=up,open=false]#" + ((v + f) % 2 == 0 ? "loot/barrel" : "plain"));
            }
            for (int v = -d + 4; v <= d - 3; v += 6) {
                c.lamp(0, y + fh - 1, v, false, true);
                if (f == 1) c.beam(-w + 1, y + fh, v, w - 1, y + fh, v, "stripped_dark_oak_log");
            }
        }
        if (mess) {
            for (int v = -6; v <= 6; v++) {
                c.b(5, 1, v, "dark_oak_slab[type=top]");
                c.stair(4, 1, v, "dark_oak_planks", 3, false);
                c.stair(6, 1, v, "dark_oak_planks", 1, false);
                if (v % 4 == 0) c.b(5, 2, v, "candle[candles=2,lit=true]");
            }
            c.b(8, 1, -9, "smoker[facing=" + c.dir(3) + ",lit=true]");
            c.barrel(8, 1, -8, "barrel");
        }
        c.chest(8, fh + 1, -9, 3, "base");
        c.rack(0, 3, -d + 1, 0, "iron_sword,shield,iron_axe");
        c.rack(3, 3, -d + 1, 0, "crossbow,bow,iron_spear");
    }

    /** The command keep: a square tower house with a war room above the armory and a beacon of soul fire on its roof. */
    private static void keep(GCanvas c) {
        int w = 13, d = 13, h = 24;
        for (int u = -w - 2; u <= w + 2; u++) for (int v = -d - 2; v <= d + 2; v++) {
            int a = Math.abs(u), b = Math.abs(v), m = Math.max(a, b);
            boolean turret = Math.hypot(a - w, b - d) <= 3.2;
            if (m > w && !turret) continue;
            c.leg(u, 0, v, "@rough");
            boolean shell = m >= w - 1 || turret;
            for (int y = 0; y <= h + (turret ? 6 : 0); y++) {
                boolean floor = y % 8 == 0 && !turret;
                boolean window = m == w && !turret && Math.floorMod(u == w || u == -w ? v : u, 5) == 0 && y % 8 >= 3 && y % 8 <= 5;
                boolean inner = m == w - 1 && !turret && Math.floorMod(a == w - 1 ? v : u, 5) == 0 && y % 8 >= 3 && y % 8 <= 5;
                c.b(u, y, v, !shell && !floor ? "minecraft:air" : !shell ? "@floor" : window || inner ? inner ? "shroomlight" : "orange_stained_glass" : y % 8 == 0 && y > 0 ? "polished_tuff" : "@wall");
            }
            if (m == w || turret && Math.hypot(a - w, b - d) > 2.2) c.b(u, h + (turret ? 7 : 1), v, (u + v & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall");
        }
        for (int v = d - 1; v <= d; v++) for (int u = -2; u <= 2; u++) for (int y = 1; y <= 5; y++) if (GCanvas.arch(u, y, 2, 3)) c.e(u, y, v);
        c.box(-2, 0, d + 1, 2, 0, d + 4, "@floor");
        // stairs along the left wall, storey by storey
        for (int f = 0; f < 3; f++) for (int k = 1; k <= 8; k++) {
            int v = f % 2 == 0 ? -6 + k : 5 - k, y = f * 8 + k;
            for (int o = 0; o <= 1; o++) {
                int u = -w + 2 + o;
                c.stair(u, y, v, "polished_blackstone_bricks", f % 2 == 0 ? 0 : 2, false);
                if (k > 1) c.b(u, y - 1, v, "polished_blackstone_bricks");
                for (int q = 1; q <= 3; q++) c.e(u, y + q, v);
            }
        }
        // armory
        for (int v = -9; v <= 9; v += 3) c.rack(w - 2, 3, v, 3, v % 2 == 0 ? "iron_sword,iron_spear,iron_axe" : "shield,crossbow,bow");
        for (int s = -1; s <= 1; s += 2) {
            c.chest(6 * s, 1, -w + 2, 0, "base");
            c.box(5 * s, 1, 2, 5 * s, 7, 2, "polished_basalt[axis=y]");
            c.box(5 * s, 9, 2, 5 * s, 15, 2, "polished_basalt[axis=y]");
            c.lamp(4 * s, 7, -4, false, true);
            c.lamp(4 * s, 15, -4, false, true);
            c.lamp(4 * s, 23, -4, false, true);
        }
        // war room: a map of the kingdom on a great table
        for (int u = -4; u <= 5; u++) for (int v = -5; v <= 5; v++) {
            double r = Math.hypot(u - 0.5, v);
            c.b(u, 9, v, r < 1.6 ? "waxed_cut_copper" : Math.abs(r - 4) < 0.6 ? "polished_deepslate" : v > 0 && u == 0 ? "polished_tuff" : u < 0 && v < -2 ? "gravel" : "moss_block");
            if (r < 1) c.b(u, 10, v, "candle[candles=4,lit=true]");
        }
        c.b(8, 9, 0, "lectern[facing=" + c.dir(3) + ",has_book=false,powered=false]");
        for (int v = -9; v <= 9; v++) if (Math.abs(v) > 2) c.b(w - 2, 9, v, "bookshelf");
        c.b(3, 9, -10, "cartography_table");
        // the commander's room
        c.bed(8, 17, -9, 2, "red");
        c.chest(6, 17, -10, 0, "watch");
        c.chest(9, 17, 8, 3, "base");
        c.box(2, 16, -4, 7, 16, 4, "red_wool");
        c.b(3, 17, 9, "smithing_table");
        c.being(3, 17, 0, "royal_guard");
        // beacon
        c.ring(0, h + 1, h + 3, 0, -1, 3, "@black");
        GWall.bowl(c, 0, h + 5, 0, 4.2, 7);
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) GWall.bowl(c, w * s, h + 8, d * t, 2, 3);
    }

    /** The stable of the war horses: two rows of stalls under one long roof with a loft of hay. */
    private static void stable(GCanvas c) {
        int w = 10, d = 19, fh = 6;
        GHouse.shell(c, w, d, 1, fh, GHouse.ARMY, false);
        for (int t = -1; t <= 1; t += 2) for (int u = -2; u <= 2; u++) for (int y = 1; y <= 4; y++) c.e(u, y, t * d);
        for (int v = -d; v <= d; v++) for (int u = -2; u <= 2; u++) c.b(u, 0, v, "@yard");
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 7; k++) {
            int v = -16 + k * 5, su = s;
            boolean horse = (k + (s > 0 ? 1 : 0)) % 2 == 0 && k < 6;
            for (int a = 3; a <= 9; a++) {
                for (int b = 0; b <= 4; b++) c.b(su * a, 0, v + b, "@hay");
                c.b(su * a, 1, v - 1, "spruce_planks");
                c.b(su * a, 2, v - 1, a == 3 ? "stripped_dark_oak_log[axis=y]" : "spruce_fence");
            }
            for (int y = 1; y <= fh; y++) c.b(su * 3, y, v - 1, "stripped_dark_oak_log[axis=y]");
            for (int b = 0; b <= 3; b++) c.b(su * 3, 1, v + b, b == 1 ? "spruce_fence_gate[facing=" + c.dir(1) + "]" : "spruce_fence");
            c.b(su * 9, 1, v, "hay_block[axis=y]");
            c.b(su * 9, 1, v + 2, "water_cauldron[level=3]");
            if (horse) c.being(su * 6, 1, v + 1, "war_horse");
            c.lamp(su * 3 - su, 5, v - 1, false, true);
            c.b(su * 2, 6, v - 1, "dark_oak_planks");
        }
        for (int v = -d + 1; v < d; v++) for (int u = -9; u <= 9; u++) if (Math.abs(u) > 5) {
            c.b(u, fh, v, "spruce_planks");
            if (c.rnd(u, 7, v, 81) < 0.35 && Math.abs(u) < 9) c.b(u, fh + 1, v, "hay_block[axis=y]");
        }
        c.ladder(-5, 1, fh, -d + 1, 0);
        c.b(-5, fh, -d + 1, "ladder[facing=" + c.dir(0) + ",waterlogged=false]");
        c.chest(-7, fh + 1, -d + 1, 0, "base");
        c.rack(4, 3, -d + 1, 0, "saddle,lead,iron_horse_armor");
    }

    /** Beast pens: deep barred enclosures on both sides of a walled aisle, with a keeper's hut. */
    private static void pens(GCanvas c) {
        for (int u = -18; u <= 17; u++) for (int v = -22; v <= 22; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, Math.abs(u) <= 2 ? "@floor" : "@yard");
            boolean rim = u == -18 || u == 17 || Math.abs(v) == 22;
            boolean gate = Math.abs(u) <= 1 && v == 22;
            for (int y = 1; y <= 8; y++) {
                if (gate && y <= 4) c.e(u, y, v);
                else if (rim && y <= 7) c.b(u, y, v, y == 7 ? (u + v & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall" : y == 6 ? "polished_tuff" : "@wall");
                else c.e(u, y, v);
            }
        }
        String[] who = {"animal:ravager", "animal:hoglin", "animal:polar_bear", "animal:hoglin", "animal:goat", "animal:polar_bear"};
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 3; k++) {
            int v0 = -21 + k * 14, u0 = 3 * s;
            for (int v = v0; v <= v0 + 14; v++) for (int a = 3; a <= 17; a++) {
                int u = a * s;
                boolean front = a == 3, cross = v == v0 || v == v0 + 14;
                if (cross && v < 21 && v > -21 || cross && front) for (int y = 1; y <= 6; y++) c.b(u, y, v, y == 6 ? "waxed_cut_copper" : y <= 1 || a % 5 == 3 ? "@wall" : "iron_bars");
                else if (front) for (int y = 1; y <= 6; y++) c.b(u, y, v, y == 6 ? "waxed_cut_copper" : y == 1 || v % 5 == 0 ? "@wall" : "iron_bars");
                // a grid over the whole pen
                if (a > 3 && !(cross && v < 21 && v > -21) && u > -18 && u < 17 && Math.abs(v) < 22 && (a % 4 == 0 || Math.floorMod(v, 4) == 0)) c.b(u, 6, v, "iron_bars");
            }
            int m = v0 + 7;
            for (int y = 1; y <= 2; y++) c.b(u0, y, m, "iron_door[facing=" + c.dir(s > 0 ? 1 : 3) + ",half=" + (y == 1 ? "lower" : "upper") + ",hinge=left,open=false,powered=false]");
            c.b(2 * s, 1, m + 1, "stone_button[face=floor,facing=" + c.dir(0) + ",powered=false]");
            c.box(12 * s, 1, m - 2, 14 * s, 1, m + 2, "@hay");
            c.b(9 * s, 0, m + 4, "water[level=0]");
            c.b(10 * s, 0, m + 4, "water[level=0]");
            c.b(9 * s, -1, m + 4, "cobbled_deepslate");
            c.b(10 * s, -1, m + 4, "cobbled_deepslate");
            for (int q = 0; q < 4; q++) c.b((6 + q * 2) * s, 1, m - 5 + q % 2, "bone_block[axis=" + (q % 2 == 0 ? 'x' : 'z') + "]");
            c.chain(10 * s, 5, 5, m);
            c.lamp(10 * s, 4, m, true, true);
            c.b(10 * s, 6, m, "waxed_cut_copper");
            c.b(10 * s, 5, m, "iron_chain[axis=y]");
            c.being(8 * s, 1, m, who[k * 2 + (s > 0 ? 1 : 0)]);
            c.b(2 * s, 1, v0 + 1, "polished_blackstone_brick_wall");
            c.lamp(2 * s, 2, v0 + 1, false, false);
        }
        c.barrel(-2, 1, 19, "base");
        c.barrel(2, 1, 19, "barrel");
    }

    private static void smithy(GCanvas c) {
        GHouse.shell(c, 6, 6, 1, 5, GHouse.ARMY, true);
        for (int u = -4; u <= 4; u += 2) c.b(u, 1, -5, u % 4 == 0 ? "blast_furnace[facing=" + c.dir(0) + ",lit=true]" : "smithing_table");
        c.b(-3, 1, 1, "anvil[facing=" + c.dir(1) + "]");
        c.b(3, 1, 1, "grindstone[face=floor,facing=" + c.dir(0) + "]");
        c.b(5, 1, 3, "water_cauldron[level=3]");
        c.rack(-5, 3, -2, 1, "iron_sword,iron_axe,iron_spear");
        c.chest(5, 1, -4, 3, "smith");
        c.lamp(0, 4, 0, false, true);
        c.b(0, 5, 0, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
        c.being(0, 1, 2, "villager:armorer");
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 3; k++) {
            int u = s * (10 + k * 2);
            c.box(u, 1, -2, u, 1 + (k & 1), -1, k == 1 ? "coal_block" : "stripped_dark_oak_log[axis=y]");
        }
    }
}
