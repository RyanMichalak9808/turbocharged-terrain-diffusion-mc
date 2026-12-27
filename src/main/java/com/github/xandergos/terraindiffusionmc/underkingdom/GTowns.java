package com.github.xandergos.terraindiffusionmc.underkingdom;

/** Where the common people live between the city and the outer wall: two villages, the slums against the back of the wall, and the travelers' inn by the great gate. */
final class GTowns {
    /** Distance of the middle of the slums from the centre, and the angles (degrees clockwise from the gate) they reach over. */
    static final int SLUM_FROM = 113, SLUM_TO = 162;
    private static final int[][] SLOTS = {{13, 13}, {13, 31}, {31, 13}, {31, 31}, {13, 48}, {48, 13}};
    private static final String[] TRADES = {"farmer", "shepherd", "fletcher", "leatherworker", "butcher", "fisherman", "mason", "cleric"};

    private GTowns() {
    }

    static double slum(GPlan p) {
        return p.Rw - 44;
    }

    static void layout(GPlan p) {
        village(p, -GPlan.QUARTER, GPlan.QUARTER, 1);
        village(p, GPlan.QUARTER, -GPlan.QUARTER, 2);
        slums(p);
        int iu = -50, iv = p.Rw - 52;
        p.add(GPart.local(p, "inn", iu, iv, 1, -14, -20, 10, 27, true, GTowns::inn));
        p.add(GPart.local(p, "inn stable", iu, iv, 1, 11, -20, 26, 12, true, c -> innStable(c.shift(18, 0, -7, 0))));
    }

    // ---- villages ----

    private static void village(GPlan p, int cu, int cv, int n) {
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int qa = a, qb = b;
            p.add(GPart.local(p, "village streets", cu, cv, 0, a == 0 ? -58 : 0, b == 0 ? -58 : 0, a == 0 ? -1 : 58, b == 0 ? -1 : 58, false, c -> streets(c, qa, qb)));
        }
        p.add(GPart.local(p, "village square", cu, cv, 0, 6, 6, true, n == 1 ? GTowns::well : GTowns::monument));
        for (int q = 0; q < 4; q++) for (int k = 0; k < SLOTS.length; k++) {
            int su = q % 2 == 0 ? 1 : -1, sv = q < 2 ? 1 : -1, u = SLOTS[k][0] * su, v = SLOTS[k][1] * sv, id = n * 100 + q * 10 + k;
            float r = p.h(id, 0, 0, 91), t = p.h(id, 1, 0, 91);
            // every house looks at the nearest street
            boolean alongV = SLOTS[k][0] < SLOTS[k][1] || SLOTS[k][0] == SLOTS[k][1] && t < 0.5;
            int face = alongV ? (su > 0 ? 3 : 1) : sv > 0 ? 2 : 0;
            String name;
            java.util.function.Consumer<GCanvas> build;
            if (k == 3 && q == n) {
                name = "windmill";
                build = GTowns::mill;
            } else if (k == 3 && q == 3 - n % 2) {
                name = "chapel";
                build = GTowns::chapel;
            } else if (r < 0.62) {
                int w = 3 + (int) (t * 2.99) / 2 + (r < 0.3 ? 1 : 0), d = 4 + (int) (r * 5) % 3, floors = t < 0.45 ? 1 : 2;
                GHouse.Style style = GHouse.VILLAGE[(int) (p.h(id, 2, 0, 91) * 2.999)];
                String folk = id % 3 == 0 ? "villager:" + TRADES[(int) (p.h(id, 3, 0, 91) * 7.99)] : null;
                name = "cottage";
                build = c -> GHouse.dwelling(c, Math.min(5, w), d, floors, style, id, "house", folk);
            } else if (r < 0.82) {
                name = "farm";
                int crop = (int) (t * 3.99);
                build = c -> farm(c, crop);
            } else {
                name = "paddock";
                String beast = t < 0.34 ? "animal:sheep" : t < 0.67 ? "animal:pig" : "animal:goat";
                build = c -> paddock(c, beast);
            }
            p.add(GPart.local(p, name, cu + u, cv + v, face, 9, 9, true, build));
        }
    }

    private static void streets(GCanvas c, int qa, int qb) {
        for (int u = qa == 0 ? -58 : 0; u <= (qa == 0 ? -1 : 58); u++) for (int v = qb == 0 ? -58 : 0; v <= (qb == 0 ? -1 : 58); v++) {
            double r = Math.hypot(u, v);
            if (r > 57) continue;
            int au = Math.abs(u), av = Math.abs(v);
            boolean street = au <= 2 || av <= 2 || r < 8 || (au == 22 || au == 21) && av <= 38 || (av == 22 || av == 21) && au <= 38;
            float x = c.rnd(u, 0, v, 92);
            c.b(u, 0, v, street ? x < 0.45 ? "gravel" : x < 0.75 ? "cobbled_deepslate" : "packed_mud" : x < 0.65 ? "moss_block" : x < 0.85 ? "rooted_dirt" : "coarse_dirt");
            if (!street && x > 0.94) c.s(u, 1, v, x > 0.98 ? "red_mushroom" : x > 0.96 ? "brown_mushroom" : "fern");
            if ((au == 4 && av % 14 == 9 || av == 4 && au % 14 == 9) && r < 54) GHouse.lampPost(c, u, v, false);
        }
    }

    private static void well(GCanvas c) {
        c.ring(0, 1, 1, 0, 2.2, 3.6, "@tuff");
        for (int y = -6; y <= 0; y++) c.ring(0, y, y, 0, 2.2, 3.6, "cobbled_deepslate");
        c.ring(0, -6, -6, 0, -1, 2.2, "cobbled_deepslate");
        c.ring(0, -5, -1, 0, -1, 2.2, "water[level=0]");
        c.ring(0, 0, 0, 0, -1, 2.2, "minecraft:air");
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) c.beam(2 * s, 2, 2 * t, 2 * s, 4, 2 * t, "stripped_dark_oak_log");
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            c.b(u, 5 + (3 - m) / 2, v, P.slab("deepslate_tiles", m % 2 == 0));
        }
        c.chain(0, 2, 5, 0);
        c.b(0, 1, 0, "cauldron");
        c.lamp(3, 2, 0, false, false);
        c.lamp(-3, 2, 0, false, false);
    }

    private static void monument(GCanvas c) {
        for (int y = 1; y <= 2; y++) c.ring(0, y, y, 0, -1, 4.6 - y, "@tuff");
        c.box(-1, 3, -1, 1, 8, 1, "@black");
        c.b(0, 9, 0, "waxed_cut_copper");
        c.box(0, 10, 0, 0, 12, 0, "sea_lantern");
        for (int k = 0; k < 4; k++) {
            c.b(GPlan.DX[k], 9, GPlan.DZ[k], P.stair("waxed_cut_copper", c.frame()[3] * 0 + (k + 2 & 3), false));
            c.lamp(3 * (k % 2 == 0 ? 1 : -1), 2, 3 * (k < 2 ? 1 : -1), true, false);
            c.b(3 * (k % 2 == 0 ? 1 : -1), 1, 3 * (k < 2 ? 1 : -1), "polished_blackstone");
        }
        c.b(0, 6, 2, "bell[attachment=single_wall,facing=" + c.dir(2) + ",powered=false]");
    }

    private static void farm(GCanvas c, int crop) {
        String plant = switch (crop) {
            case 0 -> "wheat[age=7]";
            case 1 -> "potatoes[age=7]";
            case 2 -> "carrots[age=7]";
            default -> "beetroots[age=3]";
        };
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            c.leg(u, -1, v, "coarse_dirt");
            c.b(u, -1, v, "coarse_dirt");
            if (m == 6) {
                c.b(u, 0, v, "coarse_dirt");
                boolean gate = u == 0 && v == 6, post = Math.abs(u) == 6 && Math.abs(v) == 6 || u == 0 || v == 0;
                c.b(u, 1, v, gate ? "spruce_fence_gate[facing=" + c.dir(0) + "]" : "spruce_fence");
                if (post && !gate) c.lamp(u, 2, v, false, false);
            } else if (u == 0) c.b(u, 0, v, "water[level=0]");
            else if (Math.abs(u) == 3 && Math.abs(v) == 3) {
                c.b(u, 0, v, "coarse_dirt");
                c.b(u, 1, v, "spruce_fence");
                c.lamp(u, 2, v, false, false);
            } else {
                c.b(u, 0, v, "farmland[moisture=7]");
                c.b(u, 1, v, plant);
            }
        }
        c.b(0, 0, 5, "spruce_planks");
        c.b(0, 0, 2, "spruce_slab[type=top,waterlogged=true]");
        c.b(5, 1, 5, "composter");
        c.b(5, 0, 5, "coarse_dirt");
    }

    private static void paddock(GCanvas c, String beast) {
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            c.b(u, 0, v, "@green");
            if (m == 6) c.b(u, 1, v, u == 0 && v == 6 ? "spruce_fence_gate[facing=" + c.dir(0) + "]" : "spruce_fence");
            if (Math.abs(u) == 6 && Math.abs(v) == 6) c.lamp(u, 2, v, false, false);
            if (u >= 1 && u < 6 && v <= -2 && v > -6) {
                c.b(u, 0, v, "@hay");
                c.b(u, 4, v, "spruce_slab[type=bottom]");
                if ((u == 1 || u == 5) && (v == -2 || v == -5)) for (int y = 1; y <= 3; y++) c.b(u, y, v, "stripped_spruce_log[axis=y]");
            }
        }
        c.b(3, 1, -5, "hay_block[axis=y]");
        c.b(-4, 1, -4, "water_cauldron[level=3]");
        c.lamp(3, 3, -3, false, true);
        c.being(0, 1, 0, beast);
        c.being(-2, 1, 2, beast);
    }

    /** A mill turned by the draught of the cavern. */
    private static void mill(GCanvas c) {
        int h = 17;
        for (int y = 0; y <= h; y++) {
            double r = 5.6 - y * 0.11;
            for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
                double d = Math.hypot(u, v);
                if (d > r) continue;
                boolean shell = d > r - 1.2, floor = y % 6 == 0;
                if (y == 0) c.leg(u, 0, v, "cobbled_deepslate");
                c.b(u, y, v, shell ? y < 4 ? "@tuff" : floor ? "stripped_dark_oak_log[axis=y]" : y % 6 == 3 && (u == 0 || v == 0) ? "orange_stained_glass" : "calcite" : floor ? "spruce_planks" : "minecraft:air");
            }
        }
        for (int k = 0; k <= 5; k++) c.ring(0, h + 1 + k, h + 1 + k, 0, -1, 5 - k, k == 5 ? "waxed_copper_block" : "deepslate_tiles");
        for (int y = 1; y <= 2; y++) for (int v = 3; v <= 6; v++) c.e(0, y, v);
        c.door(0, 1, 5, "dark_oak", 2);
        c.ladder(0, 1, 13, -3, 0);
        for (int y = 1; y <= 13; y++) c.b(0, y, -4, "stripped_dark_oak_log[axis=y]");
        for (int f = 0; f < 3; f++) c.lamp(1, f * 6 + 5, 1, false, true);
        c.b(0, 13, 4, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        for (int v = 5; v <= 7; v++) c.b(0, 13, v, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        for (int k = 0; k < 4; k++) for (int r = 1; r <= 9; r++) {
            int du = k == 0 ? 1 : k == 1 ? 0 : k == 2 ? -1 : 0, dy = k == 1 ? 1 : k == 3 ? -1 : 0;
            c.b(du * r, 13 + dy * r, 7, "stripped_spruce_log[axis=" + (dy != 0 ? 'y' : c.axis('u')) + "]");
            if (r > 2) for (int o = 1; o <= 2; o++) c.b(du * r - dy * o, 13 + dy * r + du * o, 7, o == 2 && r % 2 == 0 ? "spruce_fence" : "white_wool");
        }
        c.barrel(2, 1, -2, "barrel");
        c.b(-2, 1, -2, "hay_block[axis=y]");
        c.barrel(-2, 13, 0, "barrel");
    }

    private static void chapel(GCanvas c) {
        GHouse.shell(c, 4, 6, 1, 6, GHouse.STONE, true);
        for (int v = -1; v <= 3; v += 2) for (int s = -1; s <= 1; s += 2) for (int k = 1; k <= 2; k++) c.stair((k + 0) * s, 1, v, "dark_oak_planks", 2, false);
        c.b(0, 1, -4, "chiseled_polished_blackstone");
        c.soulFire(0, 1, -5);
        for (int s = -1; s <= 1; s += 2) {
            c.b(s, 1, -5, "polished_blackstone");
            c.b(s, 2, -5, "candle[candles=4,lit=true]");
            c.lamp(3 * s, 5, 0, true, true);
            c.b(3 * s, 6, 0, "dark_oak_planks");
        }
        c.b(0, 2, -4, "candle[candles=3,lit=true]");
        c.chest(3, 1, -5, 3, "house");
        c.being(0, 1, -2, "villager:cleric");
        // the steeple
        for (int y = 9; y <= 16; y++) for (int u = -1; u <= 1; u++) for (int v = 3; v <= 5; v++) c.b(u, y, v, y > 12 && y < 15 && (u == 0 || v == 4) ? "minecraft:air" : "@tuff");
        c.b(0, 14, 4, "bell[attachment=ceiling,facing=" + c.dir(0) + ",powered=false]");
        c.b(0, 15, 4, "@tuff");
        for (int u = -2; u <= 2; u++) for (int v = 2; v <= 6; v++) c.b(u, 17, v, P.slab("waxed_oxidized_cut_copper", false));
        c.box(0, 17, 4, 0, 19, 4, "waxed_oxidized_copper");
        c.b(0, 20, 4, "lightning_rod[facing=up]");
    }

    // ---- slums ----

    private static void slums(GPlan p) {
        double mid = slum(p);
        int n = 0;
        for (int ring = 0; ring < 2; ring++) {
            double r = mid - 8 + ring * 15.5;
            int count = (int) (Math.toRadians(SLUM_TO - SLUM_FROM) * r / 12.5);
            for (int k = 0; k < count; k++) {
                int id = 700 + n++;
                float a = p.h(id, 0, 0, 93), b = p.h(id, 1, 0, 93), e = p.h(id, 2, 0, 93);
                double w = Math.toRadians(SLUM_FROM + (SLUM_TO - SLUM_FROM) * (k + 0.3 + 0.35 * a) / count), rr = r + (b - 0.5) * 2;
                int u = (int) Math.round(Math.sin(w) * rr), v = (int) Math.round(Math.cos(w) * rr);
                int inward = Math.abs(u) > Math.abs(v) ? 3 : 0;
                int face = ring == 0 ? inward + 2 & 3 : inward;
                p.add(GPart.local(p, "shack", u, v, face, 6, 7, true, e < 0.14 ? c -> midden(c, id) : c -> shack(c, id, a, b, e)));
            }
        }
    }

    /** A crooked shack of whatever the city threw away, some with a second hut stacked on the first. */
    private static void shack(GCanvas c, int id, float a, float b, float e) {
        int w = 2 + (a < 0.4 ? 1 : 0), d = 2 + (int) (b * 2.5), tall = e > 0.6 ? 2 : 1;
        int g = 0;
        for (int f = 0; f < tall; f++) {
            int ou = f == 0 ? 0 : a < 0.5 ? 1 : -1, y0 = f * 4;
            for (int u = -w; u <= w; u++) for (int v = -d; v <= d; v++) {
                boolean side = Math.abs(u) == w, end = Math.abs(v) == d, corner = side && end;
                if (f == 0) c.leg(u, 0, v, "@rubble");
                c.b(u + ou, y0, v, f == 0 ? "@yard" : "@plank");
                for (int y = 1; y <= 3; y++) {
                    boolean window = !corner && y == 2 && (side ? v == 0 : v < 0 && u == 0);
                    boolean hole = c.rnd(u, y0 + y, v, 94) < 0.05 && !corner;
                    c.b(u + ou, y0 + y, v, !side && !end ? "minecraft:air" : corner ? "spruce_log[axis=y]" : window ? "spruce_trapdoor[facing=" + c.dir(side ? u > 0 ? 1 : 3 : 2) + ",half=bottom,open=true]" : hole ? "cobweb" : "@shanty");
                }
            }
        }
        int ou = tall == 1 ? 0 : a < 0.5 ? 1 : -1, top = tall * 4;
        for (int u = -w - 1; u <= w + 1; u++) for (int v = -d - 1; v <= d + 1; v++) {
            float r = c.rnd(u, top, v, 95);
            boolean rim = Math.abs(u) > w || Math.abs(v) > d;
            if (rim && r < 0.3) continue;
            c.b(u + ou, top, v, r < 0.35 ? "spruce_slab[type=bottom]" : r < 0.6 ? "oak_slab[type=bottom]" : r < 0.8 ? "mud_brick_slab[type=bottom]" : "waxed_oxidized_cut_copper_slab[type=bottom]");
        }
        for (int y = 1; y <= 2; y++) for (int k = 0; k <= 2; k++) c.e(0, y, d + k);
        if (e < 0.4) c.door(0, 1, d, "spruce", 2);
        if (tall == 2) for (int y = 1; y <= 4; y++) c.b(ou > 0 ? -w + 2 : w - 2, y, -d + 1, "ladder[facing=" + c.dir(0) + ",waterlogged=false]");
        c.bed(w - 1, (tall - 1) * 4 + 1, 0, 2, id % 2 == 0 ? "gray" : "brown");
        if (b < 0.5) c.barrel(-w + 1, 1, d - 1, "barrel");
        else c.b(-w + 1, 1, d - 1, "composter");
        c.lamp(0, tall * 4 - 1, 0, id % 4 == 0, true);
        c.b(0, tall * 4, 0, "spruce_planks");
        // a washing line or a stove outside
        if (a > 0.5) {
            c.b(-3, 1, d + 2, "dark_oak_fence");
            c.b(-3, 2, d + 2, "dark_oak_fence");
            c.b(3, 1, d + 2, "dark_oak_fence");
            c.b(3, 2, d + 2, "dark_oak_fence");
            for (int u = -3; u <= 3; u++) c.b(u, 3, d + 2, "iron_chain[axis=" + c.axis('u') + "]");
            for (int u = -2; u <= 2; u += 4) c.b(u, 2, d + 2, id % 3 == 0 ? "red_wool" : id % 3 == 1 ? "white_wool" : "brown_wool");
        }
        if (id % 7 == 0) c.being(0, 1, 0, "villager:nitwit");
    }

    /** A yard between the shacks: a fire barrel, rubbish and a hut's worth of planks. */
    private static void midden(GCanvas c, int id) {
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) if (Math.hypot(u, v) < 4.6) c.b(u, 0, v, "@yard");
        c.b(0, 1, 0, "campfire[lit=true,signal_fire=false,facing=" + c.dir(0) + "]");
        for (int s = -1; s <= 1; s += 2) c.b(2 * s, 1, 1, "stripped_spruce_log[axis=" + c.axis('v') + "]");
        c.barrel(3, 1, -2, "barrel");
        c.b(-3, 1, -2, "bone_block[axis=" + c.axis('u') + "]");
        c.b(-2, 1, -3, "hay_block[axis=y]");
        c.b(2, 1, -3, "spruce_planks");
        c.b(2, 2, -3, "spruce_slab[type=bottom]");
    }

    // ---- the inn ----

    private static void inn(GCanvas c) {
        for (int u = -14; u <= 10; u++) for (int v = 6; v <= 27; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, Math.abs(u) <= 3 ? "@floor" : "@yard");
        }
        GWall.shifted(c, 0, -7, k -> {
            int w = 9, d = 12, fh = 5;
            GHouse.shell(k, w, d, 2, fh, GHouse.TIMBER, true);
            GHouse.stair(k, w, d, 0, fh, "spruce_planks");
            // taproom
            for (int v = -8; v <= 0; v++) k.b(5, 1, v, v == 0 ? "barrel[facing=up,open=false]#plain" : "spruce_slab[type=top]");
            for (int v = -8; v <= -1; v += 2) {
                k.barrel(8, 1, v, v == -4 ? "inn" : "barrel");
                k.b(8, 2, v, "barrel[facing=" + k.dir(3) + ",open=false]#plain");
            }
            k.b(5, 2, -3, "candle[candles=3,lit=true]");
            k.being(7, 1, -5, "villager:butcher");
            for (int[] t : new int[][]{{-4, 3}, {4, 5}, {-4, 8}, {1, -4}}) {
                k.b(t[0], 1, t[1], "dark_oak_fence");
                k.b(t[0], 2, t[1], "dark_oak_pressure_plate");
                k.stair(t[0] - 1, 1, t[1], "spruce_planks", 3, false);
                k.stair(t[0] + 1, 1, t[1], "spruce_planks", 1, false);
            }
            // hearth against the back wall
            for (int u = -3; u <= 3; u++) for (int y = 1; y <= 4; y++) k.b(u, y, -d + 1, Math.abs(u) <= 1 && y <= 2 ? "minecraft:air" : "@tuff");
            for (int u = -1; u <= 1; u++) k.b(u, 1, -d + 1, "campfire[lit=true,signal_fire=false,facing=" + k.dir(0) + "]");
            for (int u = -1; u <= 1; u++) k.b(u, 0, -d + 1, "cobbled_deepslate");
            for (int y = 1; y <= 4; y++) for (int u = -2; u <= 2; u++) k.b(u, y, -d, "@tuff");
            for (int v = -6; v <= 6; v += 6) {
                k.lamp(-3, 4, v, false, true);
                k.lamp(3, 4, v, false, true);
                k.lamp(0, 9, v, false, true);
                k.b(0, 10, v, "stripped_dark_oak_log[axis=" + k.axis('u') + "]");
            }
            // guest rooms on both sides of a passage
            for (int s = -1; s <= 1; s += 2) for (int n = 0; n < 3; n++) {
                int v0 = -5 + n * 5;
                if (s < 0 && n == 0) continue;
                for (int v = v0; v <= v0 + 4; v++) for (int y = 6; y <= 9; y++) k.b(2 * s, y, v, "spruce_planks");
                for (int u = 2; u <= 8; u++) for (int y = 6; y <= 9; y++) {
                    k.b(u * s, y, v0 - 1, "spruce_planks");
                }
                k.door(2 * s, 6, v0 + 2, "spruce", s > 0 ? 3 : 1);
                k.bed(7 * s, 6, v0, s > 0 ? 1 : 3, n == 0 ? "red" : n == 1 ? "green" : "blue");
                k.chest(8 * s, 6, v0 + 2, s > 0 ? 3 : 1, "inn");
                k.lamp(5 * s, 9, v0 + 1, false, true);
                k.b(5 * s, 10, v0 + 1, "stripped_dark_oak_log[axis=" + k.axis('v') + "]");
            }
            k.being(-2, 1, 5, "villager:cartographer");
            k.being(2, 1, 2, "villager:cleric");
        });
        // the sign over the yard: a copper mug
        c.beam(-7, 1, 16, -7, 9, 16, "stripped_dark_oak_log");
        c.beam(-7, 9, 17, -7, 9, 22, "stripped_dark_oak_log");
        for (int v = 18; v <= 21; v++) for (int y = 5; y <= 8; y++) c.b(-7, y, v, y == 8 ? "white_wool" : v == 21 && y != 6 ? "minecraft:air" : v == 21 ? "waxed_cut_copper" : "waxed_copper_block");
        for (int s = -1; s <= 1; s += 2) for (int v = 10; v <= 24; v += 7) GHouse.lampPost(c, s * 5, v, false);
        c.b(-11, 1, 12, "water_cauldron[level=3]");
        c.box(-12, 1, 20, -10, 2, 22, "hay_block[axis=y]");
        c.barrel(-9, 1, 21, "barrel");
        // a traveller's cart
        for (int u = 6; u <= 9; u++) for (int v = 14; v <= 19; v++) c.b(u, 2, v, u == 6 || u == 9 ? "spruce_fence" : "spruce_planks");
        for (int u = 6; u <= 9; u += 3) for (int v = 15; v <= 18; v += 3) c.b(u, 1, v, "spruce_trapdoor[facing=" + c.dir(u == 6 ? 3 : 1) + ",half=bottom,open=true]");
        c.barrel(7, 3, 15, "inn");
        c.b(8, 3, 16, "hay_block[axis=y]");
        c.b(7, 3, 18, "melon");
    }

    private static void innStable(GCanvas c) {
        GHouse.shell(c, 6, 10, 1, 5, GHouse.TIMBER, false);
        for (int u = -2; u <= 2; u++) for (int y = 1; y <= 4; y++) c.e(u, y, 10);
        for (int v = -10; v <= 10; v++) for (int u = -1; u <= 1; u++) c.b(u, 0, v, "@yard");
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 4; k++) {
            int v = -9 + k * 5;
            for (int a = 2; a <= 5; a++) {
                for (int b = 0; b < 4; b++) c.b(s * a, 0, v + b, "@hay");
                if (k > 0) {
                    c.b(s * a, 1, v - 1, "spruce_planks");
                    c.b(s * a, 2, v - 1, "spruce_fence");
                }
            }
            for (int b = 0; b < 4; b++) c.b(s * 2, 1, v + b, b == 1 ? "spruce_fence_gate[facing=" + c.dir(1) + "]" : "spruce_fence");
            c.b(s * 5, 1, v, "hay_block[axis=y]");
            c.b(s * 5, 1, v + 3, "water_cauldron[level=3]");
            if ((k + s) % 4 == 0) c.being(s * 4, 1, v + 2, "animal:horse");
        }
        c.being(4, 1, 8, "animal:donkey");
        for (int v = -5; v <= 5; v += 5) {
            c.lamp(0, 4, v, false, true);
            c.b(0, 5, v, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
        }
        // the covered way to the inn
        for (int v = 2; v <= 5; v++) for (int u = -7; u <= -6; u++) c.b(u, 0, v, "@floor");
        for (int y = 1; y <= 3; y++) c.e(-6, y, 3);
        for (int y = 1; y <= 3; y++) c.e(-6, y, 4);
    }
}
