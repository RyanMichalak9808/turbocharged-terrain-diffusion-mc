package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The military base on the right of the avenue: a walled fort with a gatehouse, barracks above and below the ground, a great
 * training ground, an archery range, the works where siege engines are built (with a dock on the rail line to the depot), a
 * field hospital, the command keep, a stable for the war horses and, walled off from it, the beast pens.
 * Local frame: forward is toward the avenue, 100 blocks to each side and 92 front and back.
 */
final class GBase {
    static final int W = 100, D = 92, HIGH = 12;

    private GBase() {
    }

    private static void part(GPlan p, String name, int u0, int v0, int u1, int v1, java.util.function.Consumer<GCanvas> build) {
        p.add(GPart.local(p, name, GPlan.BASE_U, GPlan.BASE_V, 3, u0, v0, u1, v1, true, build));
    }

    static void layout(GPlan p) {
        // lights in the bare ground of the whole base; whatever is built over them afterwards takes their place
        for (int a = -1; a <= 0; a++) for (int b = -1; b <= 0; b++) {
            int u0 = a * 98, v0 = b * 90;
            p.add(GPart.local(p, "base ground", GPlan.BASE_U, GPlan.BASE_V, 3, u0, v0, u0 + 97, v0 + 89, false, c -> {
                for (int u = u0; u <= u0 + 97; u++) for (int v = v0; v <= v0 + 89; v++) {
                    int row = Math.floorDiv(v, 7);
                    if (Math.floorMod(v, 7) == 3 && Math.floorMod(u + (row & 1) * 5, 10) == 2 && c.p.road(c.p.u(c.x(u, v), c.z(u, v)), c.p.v(c.x(u, v), c.z(u, v))) > 0) c.b(u, c.ground(u, v), v, "waxed_copper_bulb[lit=true,powered=false]");
                }
            }));
        }
        // and in the open ring round the keep's own wall, where the crystals leave the ground free
        int ring = (int) p.Rc + 30;
        for (int a = -1; a <= 0; a++) for (int b = -1; b <= 0; b++) {
            int u0 = a * (ring + 1), v0 = b * (ring + 1);
            p.add(GPart.local(p, "base ground", 0, 0, 0, u0, v0, u0 + ring, v0 + ring, false, c -> {
                for (int u = u0; u <= u0 + ring; u++) for (int v = v0; v <= v0 + ring; v++) {
                    double r = Math.hypot(u, v);
                    int row = Math.floorDiv(v, 7);
                    if (r < c.p.Rc + 1 || r > ring || Math.floorMod(v, 7) != 3 || Math.floorMod(u + (row & 1) * 5, 10) != 2 || c.p.road(u, v) <= 0) continue;
                    int g = c.ground(u, v);
                    if (c.full(u, g, v)) c.b(u, g, v, "waxed_copper_bulb[lit=true,powered=false]");
                }
            }));
        }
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
        part(p, "base road", -8, -18, 8, D - 7, GBase::road);
        part(p, "training yard", -66, 4, -8, 84, GBase::yard);
        part(p, "archery range", 8, 4, 57, 84, GBase::range);
        part(p, "barracks", -96, -39, -68, 3, c -> barracks(c.shift(-83, 0, -18, 1), true));
        part(p, "barracks", -96, -85, -68, -43, c -> barracks(c.shift(-83, 0, -64, 1), false));
        part(p, "field hospital", -66, -89, -30, -39, c -> hospital(c.shift(-48, 0, -64, 0)));
        part(p, "command keep", -17, -56, 17, -17, c -> keep(c.shift(0, 0, -36, 0)));
        part(p, "war horses", 20, -76, 44, -26, c -> stable(c.shift(32, 0, -52, 0)));
        part(p, "stable yard", 8, -91, 45, -6, GBase::stableYard);
        part(p, "beast pens", 47, -88, 84, -40, c -> pens(c.shift(66, 0, -64, 0)));
        part(p, "base smithy", -61, -35, -23, -17, c -> smithy(c.shift(-42, 0, -26, 0)));
        part(p, "siege works", 58, -30, 97, 64, c -> siege(c.shift(78, 0, 20, 0)));
        part(p, "siege yard", 60, 66, 97, 86, GBase::siegeYard);
        if (p.dig(20) != 0) {
            int floor = p.dig(20);
            part(p, "underground barracks", -97, 6, -30, 88, c -> below(c, floor));
            GDeep.hide(p, GPlan.BASE_U, GPlan.BASE_V, 3, -95, 8, -32, 60, floor, floor + 9);
            part(p, "supply room", -34, 6, 23, 60, c -> supplies(c, floor));
            GDeep.hide(p, GPlan.BASE_U, GPlan.BASE_V, 3, -31, 8, 21, 58, floor, floor + 9);
        }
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

    private static void road(GCanvas c) {
        for (int v = -16; v <= D - 7; v++) for (int u = -7; u <= 7; u++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, Math.abs(u) == 7 ? "polished_blackstone_bricks" : Math.abs(u) <= 1 ? "polished_deepslate" : "@floor");
        }
        for (int s = -1; s <= 1; s += 2) for (int v = -4; v <= 80; v += 21) {
            GWall.bowl(c, 6 * s, 3, v, 2, 3);
            c.box(6 * s, 1, v, 6 * s, 2, v, "polished_blackstone_bricks");
        }
    }

    /** The training ground: four sparring rings round a mock fort that recruits storm, and a drill square. */
    private static void yard(GCanvas c) {
        for (int u = -66; u <= -8; u++) for (int v = 4; v <= 84; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, u == -66 || u == -8 || v == 4 || v == 84 ? "polished_blackstone_bricks" : "@yard");
        }
        int[][] rings = {{-52, 18}, {-22, 18}, {-52, 70}, {-22, 70}};
        for (int[] r : rings) {
            c.ring(r[0], 0, 0, r[1], 8.4, 9.6, "polished_blackstone_bricks");
            c.ring(r[0], 0, 0, r[1], -1, 8.4, "sand");
            for (int a = 0; a < 6; a++) {
                int u = r[0] + (int) Math.round(Math.cos(a * Math.PI / 3) * 9), v = r[1] + (int) Math.round(Math.sin(a * Math.PI / 3) * 9);
                c.b(u, 1, v, "polished_blackstone_brick_wall");
                c.lamp(u, 2, v, a % 2 == 0, false);
            }
            for (int a = 0; a < 3; a++) dummy(c, r[0] - 4 + a * 4, r[1] + (a == 1 ? 3 : -2), a);
        }
        // the mock fort: a stretch of wall with a breach, a tower to climb and ladders against it
        for (int u = -52; u <= -22; u++) for (int o = 0; o <= 2; o++) {
            int gap = Math.abs(u + 37), h = gap < 4 ? gap : 7;
            for (int y = 1; y <= h; y++) c.b(u, y, 43 + o, "@wall");
            if (h == 7 && o == 2 && (u & 1) == 0) c.b(u, 8, 45, "deepslate_bricks");
        }
        for (int s = -1; s <= 1; s += 2) {
            c.box(-37 + s * 17 - 2, 1, 42, -37 + s * 17 + 2, 9, 46, "@wall");
            for (int y = 1; y <= 9; y++) c.b(-37 + s * 17, y, 41, "ladder[facing=" + c.dir(2) + ",waterlogged=false]");
            c.lamp(-37 + s * 17, 10, 44, false, false);
            c.ladder(-37 + s * 9, 1, 7, 42, 2);
        }
        for (int k = 0; k < 4; k++) dummy(c, -46 + k * 6, 54, k);
        c.chest(-10, 1, 44, 3, "base");
        c.rack(-65, 2, 44, 1, "iron_sword,shield,iron_axe");
        c.b(-66, 1, 44, "@wall");
        c.b(-66, 2, 44, "@wall");
        c.being(-37, 1, 30, "city_guard");
    }

    /** The archery range: eight lanes with targets at three distances before a bank of earth-filled baskets, and a covered stand. */
    private static void range(GCanvas c) {
        for (int u = 8; u <= 57; u++) for (int v = 4; v <= 84; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            boolean lane = Math.floorMod(v - 8, 9) == 8;
            c.b(u, 0, v, u == 8 || u == 57 || v == 4 || v == 84 ? "polished_blackstone_bricks" : lane ? "polished_blackstone" : u % 10 == 0 ? "smooth_quartz" : "@yard");
        }
        for (int k = 0; k < 8; k++) {
            int v = 12 + k * 9, u = 34 + k % 3 * 9;
            for (int y = 1; y <= 3; y++) for (int o = -1; o <= 1; o++) c.b(u + 1, y, v + o, "hay_block[axis=" + c.axis('u') + "]");
            c.b(u, 2, v, "target");
            c.b(15, 1, v - 1, "dark_oak_fence");
            c.b(15, 1, v, "dark_oak_slab[type=top]");
            c.b(15, 1, v + 1, "dark_oak_fence");
            if (k % 3 == 0) c.rack(9, 2, v, 1, "bow,crossbow,arrow");
            if (k % 3 == 0) c.b(8, 2, v, "@wall");
            if (k % 3 == 0) c.b(8, 1, v, "@wall");
        }
        // the stand
        for (int v = 8; v <= 80; v++) for (int u = 9; u <= 15; u++) c.b(u, 5 + (15 - u) / 3, v, "dark_oak_slab[type=" + ((15 - u) % 3 == 2 ? "top" : "bottom") + "]");
        for (int v = 8; v <= 80; v += 9) {
            c.beam(15, 1, v, 15, 4, v, "stripped_dark_oak_log");
            c.beam(9, 1, v, 9, 6, v, "stripped_dark_oak_log");
            c.b(12, 5, v, "dark_oak_planks");
            c.lamp(12, 4, v, false, true);
        }
        for (int v = 6; v <= 82; v++) for (int y = 1; y <= 5; y++) c.b(56, y, v, y == 5 ? "deepslate_brick_slab[type=bottom]" : v % 6 == 0 ? "stripped_dark_oak_log[axis=y]" : "packed_mud");
        c.chest(10, 1, 44, 1, "base");
    }

    /** Where siege engines are built: a hall 40 blocks long with a siege tower, a ram and a catapult in it, and a loading floor on the rail line. */
    private static void siege(GCanvas c) {
        int w = 16, d = 38, h = 24;
        GMason.hall(c, w, d, h, "@wall", "deepslate_tiles", "orange_stained_glass", true);
        // wide doors for the engines at both ends
        for (int t = -1; t <= 1; t += 2) for (int v = d - 1; v <= d + 1; v++) for (int u = -8; u <= 8; u++) for (int y = 1; y <= 17; y++) {
            boolean in = GCanvas.arch(u, y - 1, 6, 9), frame = !in && GCanvas.arch(u, y - 1, 8, 9);
            if (in) c.e(u, y, t * v);
            else if (frame && v <= d) c.b(u, y, t * v, "polished_blackstone_bricks");
        }
        // the siege tower, planked on two sides only
        for (int y = 1; y <= 17; y++) for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
            int au = Math.abs(u), av = Math.abs(v), m = Math.max(au, av);
            boolean post = au == 4 && av == 4;
            String s = post ? "stripped_dark_oak_log[axis=y]" : y % 5 == 1 && m <= 4 && !(u == 3 && v == 0) ? "spruce_planks" : m == 4 && (u == -4 || v == 4 && y < 10) ? y % 5 == 3 && (u + v) % 3 == 0 ? null : "spruce_planks" : null;
            if (s != null) c.b(u, y + 1, v - 20, s);
        }
        c.ladder(3, 2, 17, -20, 3);
        for (int y = 2; y <= 17; y++) c.b(4, y, -20, "stripped_dark_oak_log[axis=y]");
        for (int su = -1; su <= 1; su += 2) for (int sv = -1; sv <= 1; sv += 2) wheel(c, 5 * su, 2, -20 + 3 * sv);
        // the ram under its roof
        for (int v = -5; v <= 7; v++) for (int u = -4; u <= 4; u++) {
            c.b(u, 7 - Math.abs(u) / 2, v, v % 2 == 0 ? "dark_oak_planks" : "spruce_planks");
            if (Math.abs(u) == 4 && Math.floorMod(v, 6) == 1) c.beam(u, 1, v, u, 4, v, "stripped_dark_oak_log");
        }
        for (int v = -8; v <= 10; v++) for (int u = -1; u <= 1; u++) c.b(u, 3, v, v > 7 ? "waxed_copper_block" : "stripped_spruce_wood");
        for (int v = -3; v <= 7; v += 5) {
            c.b(0, 4, v, "iron_chain[axis=y]");
            c.b(0, 5, v, "iron_chain[axis=y]");
            c.b(0, 6, v, "iron_chain[axis=y]");
        }
        GWall.shifted(c, 0, 25, GBase::catapult);
        // benches along the left wall, timber along the right
        for (int v = -34; v <= 34; v += 4) {
            c.b(-14, 1, v, v % 8 == 2 ? "smithing_table" : v % 12 == 0 ? "stonecutter[facing=" + c.dir(1) + "]" : "crafting_table");
            if (v < 6 || v > 16) GMason.goods(c, 12, 1, v, v % 8 == 2 ? 4 : 7);
        }
        c.chest(-14, 1, 0, 1, "base");
        c.chest(-14, 1, 24, 1, "smith");
        // the loading floor: a gallery level with the rail line, reached by a stair, its door on the line
        int deck = GRail.DECK;
        for (int v = 4; v <= 20; v++) for (int u = 8; u <= 14; u++) {
            c.b(u, deck, v, "spruce_planks");
            if (u == 8) c.b(u, deck + 1, v, "dark_oak_fence");
            for (int y = deck - 5; y < deck; y++) if ((u == 8 || u == 14) && v % 8 == 4) c.b(u, y, v, "stripped_dark_oak_log[axis=y]");
            if (u == 8 && v % 8 == 4) c.beam(u, 1, v, u, deck - 1, v, "stripped_dark_oak_log");
        }
        for (int k = 1; k <= deck; k++) for (int u = 11; u <= 13; u++) {
            int v = 20 + deck + 1 - k;
            c.stair(u, k, v, "dark_oak_planks", 2, false);
            c.b(u, k - 1, v, k > 1 ? "spruce_planks" : "@floor");
            for (int y = k + 1; y <= k + 3; y++) c.e(u, y, v);
        }
        for (int v = 9; v <= 15; v++) for (int u = 15; u <= 18; u++) for (int y = 1; y <= 5; y++) if (GCanvas.arch(v - 12, y - 1, 2, 2)) c.e(u, deck + y, v);
        c.chest(9, deck + 1, 18, 1, "base");
        GMason.goods(c, 10, deck + 1, 5, 0);
        // galleries along both walls at the same level, joined by a bridge at each end
        for (int v = -33; v <= 33; v++) for (int u = -14; u <= 14; u++) {
            boolean side = Math.abs(u) >= 12, bridge = Math.abs(v) >= 31, have = u >= 8 && v >= 4 && v <= 20;
            if (have || !side && !bridge) continue;
            boolean hole = u >= 11 && u <= 13 && v > 20 && v < 20 + deck - 1;
            if (hole) continue;
            c.b(u, deck, v, side && !bridge && v % 7 == 0 ? "stripped_dark_oak_log[axis=" + c.axis('u') + "]" : "spruce_planks");
            for (int y = 1; y <= 4; y++) c.e(u, deck + y, v);
            if (!side && (Math.abs(v) == 31 || Math.abs(v) == 33) || side && Math.abs(u) == 12 && Math.abs(v) < 31 && !(u > 0 && (v == 3 || v == 21))) c.b(u, deck + 1, v, "dark_oak_fence");
        }
        for (int v = -28; v <= 28; v += 7) {
            c.b(-14, deck + 1, v, v % 2 == 0 ? "barrel[facing=up,open=false]#plain" : "fletching_table");
            c.rack(-14, deck + 3, v + 2, 1, v % 2 == 0 ? "iron_axe,shears,iron_pickaxe" : "crossbow,arrow,bow");
            if (v < 0) c.b(14, deck + 1, v, v % 2 == 0 ? "loom[facing=" + c.dir(3) + "]" : "barrel[facing=up,open=false]#plain");
        }
        // the rafters: spare timber, wheels, bolts and sailcloth on planks over the tie beams
        for (int s = -1; s <= 1; s += 2) for (int v = -32; v <= 30; v++) {
            if (Math.floorMod(v + 33, 14) >= 8) continue;
            for (int a = 5; a <= 12; a++) {
                c.b(a * s, h + 1, v, "spruce_planks");
                if (a == 5) c.b(a * s, h + 2, v, "dark_oak_fence");
            }
        }
        int k0 = 0;
        for (int s = -1; s <= 1; s += 2) for (int v = -30; v <= 26; v += 14, k0++) {
            for (int a = 7; a <= 9; a++) for (int y = 0; y <= (k0 + a) % 2; y++) for (int o = -1; o <= 4; o++) c.b(a * s, h + 2 + y, v + o, k0 % 4 == 0 ? "stripped_spruce_log[axis=" + c.axis('v') + "]" : k0 % 4 == 1 ? (o % 2 == 0 ? "white_wool" : "red_wool") : k0 % 4 == 2 ? "hay_block[axis=" + c.axis('v') + "]" : "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
            c.b(6 * s, h + 2, v + 2, "lantern[hanging=false]");
        }
        // a ladder from the gallery to each side of the rafters
        for (int s = -1; s <= 1; s += 2) {
            for (int y = deck + 1; y <= h + 1; y++) {
                c.b(14 * s, y, -31, "stripped_dark_oak_log[axis=y]");
                c.b(13 * s, y, -31, "ladder[facing=" + c.dir(s > 0 ? 3 : 1) + ",waterlogged=false]");
            }
            for (int y = h + 2; y <= h + 3; y++) c.e(12 * s, y, -31);
        }
        // the great hoist over the middle: a beam with a trolley, its chain holding a ram's head
        c.beam(-13, h - 1, -10, 13, h - 1, -10, "stripped_dark_oak_log");
        c.box(-1, h - 2, -11, 1, h - 2, -9, "waxed_copper_block");
        c.chain(0, h - 9, h - 3, -10);
        c.box(-1, h - 11, -11, 1, h - 10, -9, "waxed_cut_copper");
    }

    private static void wheel(GCanvas c, int u, int y, int v) {
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) c.b(u, y + a, v + b, a == 0 && b == 0 ? "waxed_copper_block" : "spruce_planks");
    }

    /** Finished engines waiting outside the works. */
    private static void siegeYard(GCanvas c) {
        for (int u = 60; u <= 97; u++) for (int v = 66; v <= 86; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, "@yard");
        }
        GWall.shifted(c, 69, 76, GBase::catapult);
        GWall.shifted(c, 86, 76, GBase::catapult);
        for (int u = 62; u <= 94; u += 8) for (int v = 67; v <= 85; v += 18) GHouse.lampPost(c, u, v, false);
        for (int k = 0; k < 4; k++) for (int y = 1; y <= 3 - k % 2; y++) c.box(77, y, 70 + k * 3, 78, y, 71 + k * 3, "cobbled_deepslate");
    }

    /** Open ground between the buildings of the base: lamp posts wherever none of them stands. */
    static void lamps(GPlan p) {
        for (int u = -94; u <= 94; u += 9) for (int v = -86; v <= 86; v += 9) {
            int[] o = GMason.r(3, u, v);
            int pu = GPlan.BASE_U + o[0], pv = GPlan.BASE_V + o[1], x = p.x(pu, pv), z = p.z(pu, pv);
            boolean free = p.road(pu, pv) > 0;
            for (GPart a : p.parts) if (free && a.ground && a.near(x, z, a.name.equals("base wall") ? 0 : 1)) free = false;
            if (free) p.add(GPart.local(p, "base lamp", pu, pv, 0, 1, 1, true, c -> GHouse.lampPost(c, 0, 0, false)));
        }
    }

    /**
     * The field hospital: a ward with beds along the walls behind screens and two rows down the middle, a surgery and an
     * apothecary behind a partition, and a loft on the tie beams where the nurses sleep, herbs dry and linen hangs.
     */
    private static void hospital(GCanvas c) {
        int w = 14, d = 22, h = 9, top = h + 1;
        GMason.hall(c, w, d, h, "@tuff", "waxed_oxidized_cut_copper", "light_blue_stained_glass", false);
        String[] flowers = {"potted_blue_orchid", "potted_azure_bluet", "potted_allium", "potted_fern", "potted_oxeye_daisy"};
        // the floor: pale tiles with a runner down the middle
        for (int u = -12; u <= 12; u++) for (int v = -20; v <= 20; v++) c.b(u, 0, v, (u + v & 1) == 0 ? "polished_tuff" : "polished_andesite");
        for (int v = -13; v <= 20; v++) for (int u = -1; u <= 1; u++) c.b(u, 1, v, u == 0 ? "white_carpet" : "red_carpet");
        // beds along the walls, each in its own screened bay
        for (int s = -1; s <= 1; s += 2) for (int v = -13; v <= 18; v += 4) {
            if (s < 0 && v > 6) continue;
            int n = Math.floorDiv(v + 13, 4);
            c.bed(11 * s, 1, v, s > 0 ? 1 : 3, "white");
            c.b(12 * s, 1, v + 1, n % 3 == 0 ? "barrel[facing=up,open=false]#loot/barrel" : n % 3 == 1 ? "bookshelf" : "barrel[facing=up,open=false]#plain");
            c.b(12 * s, 2, v + 1, n % 2 == 0 ? "candle[candles=3,lit=true]" : flowers[n % 5]);
            for (int a = 10; a <= 12; a++) for (int y = 1; y <= 2; y++) if (v + 2 <= 19) c.b(a * s, y, v + 2, a == 10 ? "birch_fence" : n % 2 == 0 ? "white_wool" : "light_gray_wool");
            if (v + 2 <= 19) c.b(10 * s, 3, v + 2, "lantern[hanging=false]");
        }
        // two rows down the middle, a low cupboard behind every pair of heads
        for (int s = -1; s <= 1; s += 2) for (int v = -12; v <= 18; v += 3) {
            int n = Math.floorDiv(v + 12, 3);
            c.bed(5 * s, 1, v, s > 0 ? 3 : 1, n % 4 == 3 ? "light_blue" : "white");
            c.b(3 * s, 1, v, "barrel[facing=up,open=false]#" + (n % 5 == 2 ? "loot/barrel" : "plain"));
            c.b(3 * s, 2, v, n % 3 == 0 ? "candle[candles=4,lit=true]" : n % 3 == 1 ? flowers[(n + 2) % 5] : "brewing_stand");
            c.b(4 * s, 1, v + 1, n % 2 == 0 ? "birch_slab[type=top]" : "water_cauldron[level=3]");
        }
        // under the stair: wash place, linen, a stretcher
        for (int v = 9; v <= 19; v++) c.b(-12, 1, v, v % 3 == 0 ? "water_cauldron[level=3]" : v % 3 == 1 ? "white_wool" : "barrel[facing=up,open=false]#plain");
        for (int v = 9; v <= 19; v += 3) c.b(-12, 2, v + 1, v % 2 == 0 ? "light_gray_carpet" : "white_carpet");
        // the partition, glazed above the wainscot
        for (int u = -12; u <= 12; u++) for (int y = 1; y <= 6; y++) if (Math.abs(u) > 1 || y > 3) c.b(u, y, -15, y == 6 || y == 1 || Math.floorMod(u, 4) == 2 ? "stripped_birch_log[axis=y]" : y < 5 && Math.abs(u) > 2 ? "white_stained_glass" : "birch_planks");
        // surgery on the left
        for (int u = -8; u <= -6; u++) {
            c.b(u, 1, -18, "smooth_quartz");
            c.b(u, 2, -18, u == -7 ? "red_carpet" : "white_carpet");
        }
        for (int k = 8; k >= 6; k--) c.b(-7, k, -18, k == 6 ? "lantern[hanging=true]" : "iron_chain[axis=y]");
        c.b(-7, 9, -18, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
        c.rack(-9, 3, -20, 0, "shears,iron_axe,bone");
        c.rack(-7, 3, -20, 0, "iron_sword,spyglass,shears");
        c.rack(-5, 3, -20, 0, "glass_bottle,honey_bottle,glass_bottle");
        stock(c, -10, 1, -20, 0, "bandages");
        c.b(-4, 1, -20, "water_cauldron[level=3]");
        c.b(-3, 1, -20, "grindstone[face=floor,facing=" + c.dir(0) + "]");
        c.b(-12, 1, -16, "skeleton_skull[rotation=4]");
        c.b(-12, 1, -17, "bone_block[axis=y]");
        // the apothecary on the right
        for (int u = 4; u <= 10; u++) {
            c.b(u, 1, -18, "birch_planks");
            c.b(u, 2, -18, u % 3 == 1 ? "brewing_stand" : u % 3 == 2 ? "candle[candles=2,lit=true]" : flowers[u % 5]);
        }
        stock(c, 4, 1, -20, 0, "herbs");
        stock(c, 8, 1, -20, 0, "candles");
        for (int u = 7; u <= 12; u += 5) for (int y = 1; y <= 3; y++) c.b(u, y, -20, y == 2 ? "bookshelf" : "chiseled_bookshelf[facing=" + c.dir(0) + "]");
        c.b(12, 1, -17, "water_cauldron[level=3]");
        c.chest(12, 1, -16, 3, "house");
        // the loft: two galleries joined by two bridges, with a stair along the left row
        for (int v = -20; v <= 20; v++) for (int u = -9; u <= 9; u++) {
            boolean over = Math.abs(v + 10) <= 1 || Math.abs(v - 4) <= 1;
            if (Math.abs(u) < 3 && !over) continue;
            c.b(u, top, v, Math.abs(u) == 3 ? "stripped_dark_oak_log[axis=" + c.axis('v') + "]" : "spruce_planks");
            boolean edge = Math.abs(u) == 3 && !over || Math.abs(u) < 3 && (Math.abs(v + 10) == 1 || Math.abs(v - 4) == 1);
            if (edge) c.b(u, top + 1, v, "dark_oak_fence");
        }
        for (int k = 1; k <= top; k++) for (int u = -9; u <= -8; u++) {
            c.stair(u, k, 20 - k, "spruce_planks", 2, false);
            if (k > 1) c.b(u, k - 1, 20 - k, "spruce_slab[type=top]");
            for (int y = k + 1; y <= k + 3; y++) c.e(u, y, 20 - k);
        }
        for (int v = 11; v <= 14; v++) c.b(-7, top + 1, v, "dark_oak_fence");
        for (int u = -9; u <= -8; u++) c.b(u, top + 1, 14, "dark_oak_fence");
        // right gallery: the nurses' beds; left gallery: herbs and remedies
        for (int v = -18; v <= 18; v += 4) {
            c.bed(7, top + 1, v, 1, v % 8 == 2 ? "red" : "white");
            c.b(9, top + 1, v, "spruce_planks");
            c.b(8, top + 1, v + 1, "barrel[facing=up,open=false]#" + (v == 2 ? "loot/barrel" : "plain"));
            c.b(8, top + 2, v + 1, v % 8 == 2 ? "candle[candles=2,lit=true]" : flowers[Math.floorMod(v, 5)]);
            if (v < 9) {
                c.b(-8, top + 1, v, v % 8 == 2 ? "moss_block" : "composter[level=5]");
                c.b(-8, top + 2, v, v % 8 == 2 ? "azalea" : "minecraft:air");
                c.b(-8, top + 1, v + 1, "barrel[facing=up,open=false]#plain");
                c.b(-8, top + 2, v + 1, v % 8 == 2 ? "brown_mushroom" : "candle[candles=2,lit=true]");
            }
        }
        // linen on lines between the galleries, bundles of herbs on the collar beams
        for (int v = -17; v <= 17; v += 6) {
            if (Math.abs(v + 10) <= 2 || Math.abs(v - 4) <= 2) continue;
            for (int u = -4; u <= 4; u++) c.b(u, top + 6, v, "iron_chain[axis=" + c.axis('u') + "]");
            for (int s = -1; s <= 1; s += 2) c.b(5 * s, top + 6, v, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            for (int u = -3; u <= 3; u++) if (u % 2 != 0) for (int y = 4; y <= 5; y++) c.b(u, top + y, v, u % 3 == 0 ? "light_gray_wool" : "white_wool");
            for (int s = -1; s <= 1; s += 2) c.b(5 * s, top + 5, v, "hanging_roots");
        }
        c.being(0, 1, 8, "villager:cleric");
        c.being(-7, 1, -16, "villager:cleric");
        c.being(5, top + 1, 6, "villager:cleric");
        // a red cross over the door
        for (int k = -2; k <= 2; k++) {
            c.b(k, h + 2, d + 1, "red_wool");
            c.b(0, h + 2 + k, d + 1, "red_wool");
        }
    }

    /** A double chest of one kind of supplies from (u, v) to the right as seen from inside it. */
    private static void stock(GCanvas c, int u, int y, int v, int faces, String kind) {
        int to = faces + 1 & 3;
        c.b(u, y, v, "chest[facing=" + c.dir(faces) + ",type=left]#stock:" + kind);
        c.b(u + (to == 1 ? 1 : to == 3 ? -1 : 0), y, v + (to == 0 ? 1 : to == 2 ? -1 : 0), "chest[facing=" + c.dir(faces) + ",type=right]#stock:" + kind);
    }

    /** What stands in the racks of the supply room, kept together the way a quartermaster would. */
    private static final String[] STORES = {"swords", "axes", "spears", "shields", "bows", "arrows", "bolts", "fletching", "helmets", "plates", "greaves", "boots", "saddles", "leather", "cloth", "rope", "bandages", "herbs", "candles", "paper",
            "bread", "meat", "fish", "roots", "fruit", "grain", "buckets", "torches", "lanterns", "coal", "iron", "chains", "picks", "shovels", "powder", "stone", "bricks", "timber", "ladders", "glass"};

    /** The supply room of the whole army behind the armory: racks of chests, one kind of thing in each and its name on it, and the bulky goods between them. */
    private static void supplies(GCanvas c, int floor) {
        int u0 = -29, v0 = 10, u1 = 19, v1 = 56, h = 7, y = floor + 1;
        GMason.cellar(c, u0, v0, u1, v1, floor, h, "@wall");
        // the way in from the armory
        for (int u = -33; u <= -30; u++) for (int o = -3; o <= 3; o++) for (int k = 0; k <= 5; k++) {
            boolean in = GCanvas.arch(o, k - 1, 2, 2) && k > 0;
            c.b(u, floor + k, 21 + o, in ? "minecraft:air" : k == 0 ? "@floor" : "polished_blackstone_bricks");
        }
        int kind = 0;
        for (int line = 0; line < 6; line++) {
            int p = u0 + 4 + line * 8;
            for (int bay = 0; bay < 5; bay++) {
                int v = v0 + 4 + bay * 8;
                boolean way = bay == 0 && line == 0;
                if (line % 2 == 0) {
                    // a rack: chests on both sides of a frame, a sign and a sample over each
                    for (int a = 1; a <= 7; a++) {
                        for (int q = 0; q < 3; q++) c.b(p, y + q, v + a, a % 3 == 1 ? "stripped_dark_oak_log[axis=y]" : "spruce_planks");
                        c.b(p, y + 3, v + a, a == 4 ? "barrel[facing=up,open=false]#plain" : "spruce_slab[type=bottom]");
                    }
                    for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) {
                        String what = STORES[kind++ % STORES.length];
                        int a = v + 2 + k * 3;
                        stock(c, p + s, y, s < 0 ? a : a + 1, s < 0 ? 3 : 1, what);
                        c.sign(p + s, y + 1, a, s < 0 ? 3 : 1, "|" + KStock.label(what));
                        c.rack(p + s, y + 2, a, s < 0 ? 3 : 1, KStock.sample(what));
                        c.b(p + s, y + 2, a + 1, "minecraft:air");
                    }
                    for (int s = -1; s <= 1; s += 2) {
                        c.b(p + s, y, v + 4, "barrel[facing=up,open=false]#plain");
                        c.b(p + s, y + 1, v + 4, "candle[candles=3,lit=true]");
                        c.b(p + s, y, v + 1, "dark_oak_slab[type=bottom]");
                        c.b(p + s, y, v + 7, "dark_oak_slab[type=bottom]");
                    }
                } else if ((line + bay) % 3 == 0) {
                    // suits of armor in a row, ready to be handed out
                    for (int a = 2; a <= 6; a += 2) for (int s = -1; s <= 1; s += 2) c.being(p + s, y, v + a, "stand:iron:" + c.yaw(s < 0 ? 3 : 1));
                    for (int a = 1; a <= 7; a++) for (int q = 0; q < 3; q++) c.b(p, y + q, v + a, q == 0 ? "polished_blackstone" : "dark_oak_planks");
                    for (int a = 1; a <= 7; a += 2) for (int s = -1; s <= 1; s += 2) c.rack(p + s, y + 2, v + a, s < 0 ? 3 : 1, a % 4 == 1 ? "iron_sword,shield,iron_axe" : "crossbow,arrow,bow");
                } else {
                    // what does not go into a chest
                    for (int k = 0; k < 3; k++) {
                        GMason.goods(c, p - 1, y, v + 1 + k * 2 + (k > 0 ? 1 : 0), (line * 5 + bay + k * 4) % 9);
                    }
                }
            }
        }
        // crates and wool along the far walls, a hoist for the heavy ones
        for (int v = v0 + 1; v < v1 - 2; v += 4) GMason.goods(c, u1 - 2, y, v, v / 4 % 9);
        for (int u = u0 + 8; u < u1 - 4; u += 5) GMason.goods(c, u, y, v1 - 1, u + 40 >> 2);
        // the quartermaster at his desk by the door
        for (int v = 15; v <= 17; v++) c.b(-27, y, v, "dark_oak_planks");
        c.b(-27, y + 1, 15, "candle[candles=4,lit=true]");
        c.b(-27, y + 1, 17, "potted_blue_orchid");
        c.b(-28, y, 14, "lectern[facing=" + c.dir(1) + ",has_book=false,powered=false]");
        c.being(-28, y, 16, "villager:weaponsmith");
        c.sign(-29, y + 2, 16, 1, "|Quartermaster");
    }

    /** The underground barracks: a stair down from the yard to a vaulted hall of bunks, a mess and an armory, enough for a whole company. */
    private static void below(GCanvas c, int floor) {
        // mouth of the stair in a low gatehouse behind the first barracks
        for (int u = -90; u <= -78; u++) for (int v = 62; v <= 82; v++) {
            c.leg(u, 0, v, "@rough");
            boolean shell = u <= -89 || u >= -79 || v <= 63 || v >= 81;
            for (int y = 0; y <= 7; y++) c.b(u, y, v, y == 7 ? "@wall" : y == 0 ? "@floor" : !shell || v >= 81 && GCanvas.arch(u + 84, y - 1, 2, 3) ? "minecraft:air" : "@wall");
            if (shell) c.b(u, 8, v, (u + v & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall");
        }
        c.lamp(-81, 6, 78, false, true);
        c.lamp(-87, 6, 78, false, true);
        GMason.cellar(c, -93, 10, -34, 56, floor, 7, "@wall");
        int foot = GMason.descent(c, -84, 78, floor, "@wall");
        for (int v = foot - 1; v >= 55; v--) for (int o = -3; o <= 3; o++) for (int y = 0; y <= 5; y++) {
            boolean in = Math.abs(o) <= 2 && y > 0 && y < 5;
            if (in) c.e(-84 + o, floor + y, v);
            else if (v > 56) c.b(-84 + o, floor + y, v, "@wall");
            if (v > 56) c.b(-84 + o, floor - 1, v, "@wall");
        }
        // walls between dormitories, mess and armory
        for (int v = 10; v <= 56; v++) for (int y = 1; y <= 7; y++) if (Math.abs(v - 34) > 2 || y > 4) c.b(-62, floor + y, v, "@tuff");
        for (int u = -61; u <= -34; u++) for (int y = 1; y <= 7; y++) if (Math.abs(u + 48) > 2 || y > 4) c.b(u, floor + y, 33, "@tuff");
        // bunks back to back along every line of pillars, a soldier's locker between them
        for (int line = 0; line < 4; line++) for (int s = -1; s <= 1; s += 2) for (int v = 11; v <= 55; v++) {
            int p = -89 + line * 8, k = Math.floorMod(v - 14, 8);
            if (line == 3 && s > 0 || k == 0 || Math.abs(v - 34) <= 2 || v > 52 && line < 2) continue;
            if (s < 0) for (int y = 1; y <= 3; y++) c.b(p, floor + y, v, y == 3 ? "dark_oak_slab[type=bottom]" : "spruce_planks");
            if (line == 3 && s < 0 || s < 0) c.b(p, floor + 4, v, k == 4 ? "candle[candles=2,lit=true]" : "minecraft:air");
            if (k % 2 == 1) c.bunk(p + 2 * s, floor + 1, v, s < 0 ? 1 : 3, line % 2 == 0 ? "red" : "black");
            else {
                c.b(p + s, floor + 1, v, "barrel[facing=up,open=false]#" + (Math.floorMod(v + line * 3, 6) == 0 ? "stock:kit" : "plain"));
                c.b(p + s, floor + 2, v, k == 4 ? "candle[candles=3,lit=true]" : "minecraft:air");
                c.b(p + 2 * s, floor + 1, v, "dark_oak_slab[type=bottom]");
            }
        }
        // a bench and a rack on the walls at the ends of the rows
        for (int v = 13; v <= 53; v += 4) if (Math.abs(v - 34) > 3) c.rack(-93, floor + 3, v, 1, v % 8 == 5 ? "iron_sword,shield,iron_spear" : "iron_helmet,iron_chestplate,iron_boots");
        for (int u = -58; u <= -38; u += 6) for (int v = 38; v <= 52; v++) {
            c.b(u, floor + 1, v, "dark_oak_slab[type=top]");
            c.stair(u - 1, floor + 1, v, "dark_oak_planks", 3, false);
            c.stair(u + 1, floor + 1, v, "dark_oak_planks", 1, false);
            if (v % 5 == 0) c.b(u, floor + 2, v, "candle[candles=3,lit=true]");
        }
        for (int u = -60; u <= -36; u += 3) {
            c.rack(u, floor + 3, 10, 0, u % 2 == 0 ? "iron_sword,iron_spear,iron_axe" : "shield,crossbow,bow");
            c.b(u, floor + 1, 10, u % 2 == 0 ? "smithing_table" : "grindstone[face=floor,facing=" + c.dir(0) + "]");
        }
        c.chest(-36, floor + 1, 27, 3, "base");
        c.chest(-36, floor + 1, 29, 3, "base");
        // racks of arms in the middle of the armory, suits on both sides
        for (int k = 0; k < 2; k++) {
            int p = -53 + k * 8;
            for (int v = 15; v <= 29; v++) {
                if (Math.abs(v - 22) <= 1) continue;
                for (int y = 1; y <= 3; y++) c.b(p, floor + y, v, y == 1 ? "polished_blackstone" : v % 3 == 0 ? "stripped_dark_oak_log[axis=y]" : "spruce_planks");
                for (int s = -1; s <= 1; s += 2) {
                    if (v % 2 == 1) c.rack(p + s, floor + 3, v, s < 0 ? 3 : 1, v % 4 == 1 ? "iron_sword,shield,iron_axe" : "crossbow,arrow,iron_spear");
                    if (v % 4 == 0) c.being(p + s, floor + 1, v, "stand:iron:" + c.yaw(s < 0 ? 3 : 1));
                    if (v % 4 == 2) c.b(p + s, floor + 1, v, "barrel[facing=up,open=false]#stock:kit");
                }
            }
        }
        // the gatehouse in the yard is lit from all sides, the paving before it too
        for (int s = -1; s <= 1; s += 2) {
            GHouse.lampPost(c, -84 + 7 * s, 84, false);
            for (int v = 64; v <= 80; v += 4) c.b(-84 + 7 * s, 4, v, "wall_torch[facing=" + c.dir(s > 0 ? 1 : 3) + "]");
            c.b(-84 + 4 * s, 4, 83, "wall_torch[facing=" + c.dir(0) + "]");
            c.b(-84 + 4 * s, 4, 80, "wall_torch[facing=" + c.dir(2) + "]");
            c.lamp(-84 + 6 * s, 9, 82, false, false);
            c.b(-84 + 6 * s, 8, 82, "deepslate_bricks");
        }
        for (int v = 83; v <= 87; v++) for (int u = -87; u <= -81; u++) {
            c.leg(u, 0, v, "@rough");
            c.b(u, 0, v, Math.abs(u + 84) == 3 && v % 2 == 1 ? "waxed_copper_bulb[lit=true,powered=false]" : "@floor");
        }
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
            String cover = f == 0 ? "red" : "black";
            // bunk beds along both walls and in two double rows between them, heads together
            for (int v = -d + 2; v <= d - 2; v += 2) for (int s = -1; s <= 1; s += 2) {
                if (f == 0 && mess && s > 0) continue;
                boolean stair = s < 0 && v < -d + 8, corner = f == 1 && s > 0 && v == -d + 2;
                if (!stair && !corner) c.bunk(s * (w - 2), y + 1, v, s > 0 ? 1 : 3, cover);
                // the way up to the loft takes the place of the first beds on the left
                if (f == 0 || !stair) {
                    c.bunk(5 * s, y + 1, v, s > 0 ? 3 : 1, cover);
                    c.bunk(2 * s, y + 1, v, s > 0 ? 1 : 3, cover);
                }
                if (v == d - 2) continue;
                if (!stair && !corner) c.b(s * (w - 1), y + 1, v + 1, "barrel[facing=up,open=false]#" + ((v + f) % 6 == 0 ? "loot/barrel" : "plain"));
                if (f == 0 || !stair) for (int k = 3; k <= 4; k++) c.b(k * s, y + 1, v + 1, "dark_oak_slab[type=top]");
                if (Math.floorMod(v, 4) == 1 && (f == 0 || !stair)) c.b((v & 4) == 0 ? 3 * s : 4 * s, y + 2, v + 1, "candle[candles=2,lit=true]");
            }
            for (int v = -d + 4; v <= d - 3; v += 6) c.lamp(0, y + fh - 1, v, false, true);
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
        loft(c, w, d, 2 * fh, mess);
    }

    /** The officers' loft under the roof: their beds, a war table, and the company's best arms locked away from the men. */
    private static void loft(GCanvas c, int w, int d, int y, boolean first) {
        for (int u = -w + 1; u < w; u++) for (int v = -d + 1; v < d; v++) c.b(u, y, v, "dark_oak_planks");
        // straight up from the storey below, in the third row from the wall where the roof is high enough
        for (int k = 1; k <= 5; k++) {
            int v = -d + 1 + k;
            c.stair(-4, y - 5 + k, v, "dark_oak_planks", 0, false);
            for (int h = y - 4; h < y - 5 + k; h++) c.b(-4, h, v, "dark_oak_planks");
            for (int h = 1; h <= 3; h++) c.e(-4, y - 5 + k + h, v);
        }
        for (int v = -d + 2; v < -d + 6; v++) for (int s = -1; s <= 1; s += 2) c.b(-4 + s, y + 1, v, "dark_oak_fence");
        // low walls close off the corners under the eaves
        for (int v = -d + 1; v < d; v++) for (int s = -1; s <= 1; s += 2) for (int h = 1; h <= 2; h++) c.b(8 * s, y + h, v, h == 1 && v % 3 == 0 ? "barrel[facing=" + c.dir(s > 0 ? 3 : 1) + ",open=false]#plain" : "spruce_planks");
        for (int v = 5; v <= 9; v += 4) for (int s = -1; s <= 1; s += 2) {
            c.bed(6 * s, y + 1, v, s > 0 ? 1 : 3, first ? "blue" : "purple");
            c.b(6 * s, y + 1, v - 1, "bookshelf");
            c.b(6 * s, y + 2, v - 1, "candle[candles=2,lit=true]");
        }
        // the war table: the lands round the kingdom in cloth
        for (int u = -1; u <= 1; u++) for (int v = -2; v <= 2; v++) {
            c.b(u, y + 1, v, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
            c.b(u, y + 2, v, (u * 3 + v * 5 & 3) == 0 ? "gray_carpet" : (u + v & 1) == 0 ? "green_carpet" : "lime_carpet");
        }
        c.b(1, y + 2, -2, "candle[candles=3,lit=true]");
        for (int v = -1; v <= 1; v += 2) for (int s = -1; s <= 1; s += 2) c.stair(3 * s, y + 1, v, "dark_oak_planks", s > 0 ? 1 : 3, false);
        // two strongboxes and the officers' armor against the gable
        c.chest2(3, y + 1, -d + 1, 0, "officer");
        c.chest(6, y + 1, -d + 1, 0, "armory_bows");
        for (int k = 0; k < 2; k++) c.being(1 + 4 * k, y + 1, -d + 3, "stand:diamond:" + c.yaw(0));
        c.rack(1, y + 4, -d + 1, 0, "diamond_sword,shield,crossbow");
        c.rack(4, y + 4, -d + 1, 0, "golden_helmet,spyglass,bow");
        for (int v = -5; v <= 7; v += 6) {
            c.beam(-5, y + 5, v, 5, y + 5, v, "stripped_dark_oak_log");
            c.lamp(3, y + 4, v, false, true);
            c.lamp(-3, y + 4, v, false, true);
        }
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
        c.b(3, 9, -10, "crafting_table");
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

    /** The yard before the stable, the way from it to the road that leads to the gate of the base, and a smaller yard behind it. */
    private static void stableYard(GCanvas c) {
        GMason.pave(c, 20, -31, 44, -20);
        GMason.pave(c, 24, -84, 40, -73);
        for (int v = -20; v <= -8; v++) for (int u = 8; u <= 35; u++) {
            // out of the yard, then a turn toward the road
            boolean down = Math.abs(u - 32) <= 3, across = v >= -14 && u <= 32;
            if (!down && !across) continue;
            boolean edge = down ? u == 35 || v == -8 || u == 29 && v < -14 : v == -14 || v == -8;
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, edge ? "polished_blackstone_bricks" : Math.abs(down && v < -14 ? u - 32 : v + 11) <= 1 ? "polished_deepslate" : "@floor");
        }
        int[][] posts = {{21, -30}, {43, -30}, {21, -21}, {43, -21}, {28, -17}, {36, -17}, {36, -7}, {27, -15}, {27, -7}, {18, -15}, {18, -7}, {10, -15}, {10, -7}, {25, -83}, {39, -83}, {25, -74}, {39, -74}};
        for (int[] q : posts) {
            c.leg(q[0], 0, q[1], "@rough");
            c.b(q[0], 0, q[1], "polished_blackstone");
            GHouse.lampPost(c, q[0], q[1], false);
        }
        // hitching rails and a trough on both sides of the yard
        for (int s = -1; s <= 1; s += 2) {
            for (int v = -28; v <= -24; v++) c.b(32 + 10 * s, 1, v, "dark_oak_fence");
            for (int v = -28; v <= -26; v++) c.b(32 + 8 * s, 1, v, v == -27 ? "hay_block[axis=" + c.axis('v') + "]" : "water_cauldron[level=3]");
        }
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
