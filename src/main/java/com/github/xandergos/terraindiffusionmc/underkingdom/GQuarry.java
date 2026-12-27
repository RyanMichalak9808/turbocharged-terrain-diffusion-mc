package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The great quarry the kingdom's stone was cut from. The pit itself (terraces on one side, a sheer face on the other) is
 * part of the ground; these are the stair that winds down its wall, the timber scaffolds on the face, the cranes, the
 * colossus the masons were cutting out of the rock and the camp at the bottom.
 */
final class GQuarry {
    private static final int C = GPlan.QUARTER, R = GPlan.QUARRY_R;
    /** Direction of the middle of the sheer face. */
    private static final double FACE = -Math.PI * 0.75;

    private GQuarry() {
    }

    static void layout(GPlan p) {
        int depth = -p.quarryFloor;
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int qa = a, qb = b;
            p.add(GPart.local(p, "quarry stair", -C, -C, 0, a == 0 ? -R - 6 : 0, b == 0 ? -R - 6 : 0, a == 0 ? -1 : R + 6, b == 0 ? -1 : R + 6, false, c -> stair(c, depth, qa, qb)));
        }
        if (depth >= 40) p.add(GPart.local(p, "quarry colossus", -C, -C, 0, -R - 8, -R - 8, -R / 2 + 12, -R / 2 + 12, false, c -> colossus(c, depth)));
        for (int s = -1; s <= 1; s += 2) {
            int side = s;
            double a = FACE + s * 0.72;
            int mu = (int) Math.round(Math.cos(a) * R), mv = (int) Math.round(Math.sin(a) * R);
            p.add(GPart.local(p, "quarry scaffold", -C, -C, 0, mu - 32, mv - 32, mu + 32, mv + 32, false, c -> scaffold(c, depth, side)));
        }
        p.add(GPart.local(p, "quarry crane", -C + 30, -C + R + 9, 2, -6, -16, 6, 42, true, c -> crane(c, 34, Math.min(depth - 14, 46))));
        p.add(GPart.local(p, "quarry crane", -C + R + 9, -C - 34, 3, -6, -16, 6, 42, true, c -> crane(c, 38, Math.min(depth - 10, 62))));
        p.add(GPart.local(p, "quarry crane", -C - 34, -C + R + 9, 2, -6, -16, 6, 42, true, c -> crane(c, 30, Math.min(depth - 20, 28))));
        p.add(GPart.local(p, "quarry camp", -C, -C, 0, -52, -52, 24, 24, false, c -> camp(c, depth)));
        p.add(GPart.local(p, "stone yard", -C + 58, -C + 62, 0, 13, 11, true, GQuarry::yard));
    }

    /** Radius of the pit wall at a depth, without the steps of the terraces. */
    private static double wall(double a, double y) {
        double t = GPlan.terraced(Math.cos(a), Math.sin(a));
        return Math.max(17, R + 1 - (0.35 + 4.4 * t) * y / GPlan.TERRACE * Math.min(1, t * 3) - 1.5 * t);
    }

    /** The stair: a ledge four wide that follows the wall round and down, one block for every three. */
    private static void stair(GCanvas c, int depth, int qa, int qb) {
        double a = -0.5, y = 0, turnAt = 0;
        int dir = 1, turns = 0;
        java.util.HashMap<Long, java.util.List<int[]>> top = new java.util.HashMap<>();
        for (int guard = 0; y < depth && guard < 6000; guard++) {
            // it stays on the terraced side: at each end it turns on a wide landing and goes on one ledge farther in
            boolean turning = turnAt > 0;
            double r = turns > 1 ? 14 : Math.max(16, wall(a, y) - 4.9 * turns), ds = 0.35, wide = turning ? 9.5 : 4.6;
            for (double w = -0.5; w <= wide; w += 0.35) {
                int u = (int) Math.floor(Math.cos(a) * (r - w)), v = (int) Math.floor(Math.sin(a) * (r - w));
                int half = (int) Math.floor(-y * 2);
                int rim = w > wide - 0.7 ? 1 : 0;
                // one ledge per column and height: where two overlap the upper one stays
                var here = top.computeIfAbsent(((long) (u + 512) << 32) + v + 512, z -> new java.util.ArrayList<>());
                if (here.isEmpty() || here.getLast()[2] - half > 14) here.add(new int[]{u, v, half, rim});
            }
            // a landing every sixteen blocks of depth
            boolean landing = y % 16 < 0.02 && y > 1;
            a += dir * ds / Math.max(8, r - 2);
            if (turning) {
                turnAt -= ds;
                if (turnAt <= 0) {
                    dir = -dir;
                    turns++;
                }
                continue;
            }
            if (turns < 2 && (dir > 0 ? a > 2.05 : a < -0.55)) turnAt = 5;
            y += landing ? 0.004 : ds / (turns == 0 ? 3.0 : 2.0);
        }
        for (var column : top.values()) for (int[] t : column) {
            int u = t[0], v = t[1];
            if ((u >= 0 ? 1 : 0) != qa || (v >= 0 ? 1 : 0) != qb) continue;
            int half = t[2], yy = Math.floorDiv(half + 1, 2);
            c.b(u, yy, v, half % 2 == 0 ? "polished_tuff" : "polished_tuff_slab[type=bottom]");
            for (int k = 1; k <= 4; k++) c.e(u, yy + k, v);
            // the ledge is cut from the rock and rests on corbels
            int g = c.ground(u, v);
            for (int k = 1; k <= (t[3] == 1 ? 2 : 3); k++) if (yy - k > g) c.b(u, yy - k, v, k == 1 ? "deepslate_bricks" : "cobbled_deepslate");
            if (yy - g <= 5) for (int k = yy - 1; k > g; k--) c.b(u, k, v, "cobbled_deepslate");
            if (t[3] == 1) {
                boolean post = Math.floorMod(u * 3 + v * 5, 11) == 0;
                c.b(u, yy + 1, v, post ? "stripped_dark_oak_log[axis=y]" : "dark_oak_fence");
                if (post) c.lamp(u, yy + 2, v, Math.floorMod(u + v, 3) == 0, false);
            }
        }
    }

    /** Timber scaffolds against the sheer face: posts, decks at every level, ladders between them, uneven tops. */
    private static void scaffold(GCanvas c, int depth, int side) {
        double from = FACE + (side < 0 ? -1.06 : 0.38), to = FACE + (side < 0 ? -0.38 : 1.06);
        int bays = (int) ((to - from) * R / 5);
        int levels = depth / 8;
        for (int b = 0; b <= bays; b++) {
            double a = from + (to - from) * b / bays;
            int high = levels - 1 - (int) (c.rnd(b / 3, 1, side, 41) * Math.min(5, levels - 2));
            int highPrev = b == 0 ? 0 : levels - 1 - (int) (c.rnd((b - 1) / 3, 1, side, 41) * Math.min(5, levels - 2));
            int h = Math.max(high, highPrev) * 8;
            for (double in : new double[]{1.5, 7.5}) {
                int u = (int) Math.round(Math.cos(a) * (R - in)), v = (int) Math.round(Math.sin(a) * (R - in));
                for (int y = 1; y <= h + 3; y++) c.b(u, -depth + y, v, y % 8 == 0 ? "dark_oak_log[axis=y]" : "stripped_spruce_log[axis=y]");
                if (in > 7 && b % 2 == 0) c.lamp(u, -depth + h + 4, v, false, false);
            }
            if (b == bays) continue;
            int n = 12;
            for (int l = 1; l <= high; l++) {
                int y = -depth + l * 8;
                for (int k = 0; k <= n; k++) for (double in = 0.4; in <= 8; in += 0.5) {
                    double aa = a + (to - from) / bays * k / n;
                    int u = (int) Math.round(Math.cos(aa) * (R - in)), v = (int) Math.round(Math.sin(aa) * (R - in));
                    if (c.full(u, y, v) && c.planned(c.x(u, v), c.y(y), c.z(u, v)) == null) continue;
                    float hole = c.rnd(u, y, v, 42);
                    boolean ladderWell = (b + l) % 4 == 0 && k >= 5 && k <= 7 && in > 5.2 && in < 7;
                    if (hole < 0.04 || ladderWell) continue;
                    if (in > 7.6) {
                        c.s(u, y + 1, v, "spruce_fence");
                        c.s(u, y, v, "stripped_spruce_log[axis=y]");
                    } else c.s(u, y, v, hole < 0.75 ? "spruce_slab[type=top]" : "oak_slab[type=top]");
                }
                // ladders on posts of their own, alternating from bay to bay
                if ((b + l) % 4 == 0) {
                    double aa = a + (to - from) / bays * 0.5;
                    int u = (int) Math.round(Math.cos(aa) * (R - 6.2)), v = (int) Math.round(Math.sin(aa) * (R - 6.2));
                    for (int k = y - 8 + 1; k <= y + 1; k++) {
                        c.b(u, k, v, "ladder[facing=" + c.dir(1) + ",waterlogged=false]");
                        c.b(u - 1, k, v, "stripped_spruce_log[axis=y]");
                    }
                }
                float extra = c.rnd(b, l, side, 43);
                int u = (int) Math.round(Math.cos(a + 0.03) * (R - 3)), v = (int) Math.round(Math.sin(a + 0.03) * (R - 3));
                if (extra < 0.12) c.barrel(u, y + 1, v, "barrel");
                else if (extra < 0.3) c.b(u, y + 1, v, extra < 0.2 ? "polished_tuff" : "stonecutter[facing=" + c.dir(0) + "]");
                else if (extra < 0.5) c.lamp(u, y - 1, v, false, true);
            }
        }
    }

    /** A tower crane at the rim; forward is over the pit. */
    static void crane(GCanvas c, int jib, int drop) {
        int h = 26;
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, "@floor");
            if (Math.max(Math.abs(u), Math.abs(v)) == 4) c.b(u, 1, v, "deepslate_brick_slab[type=bottom]");
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) c.beam(2 * s, 1, 2 * t, 2 * s, h, 2 * t, "dark_oak_log");
        for (int y = 1; y < h; y++) {
            // crossed braces on all four sides
            int k = Math.floorMod(y, 8), o = k < 4 ? k - 2 : 6 - k;
            for (int s = -1; s <= 1; s += 2) {
                if (Math.abs(o) < 2) {
                    c.b(o, y, 2 * s, "stripped_spruce_log[axis=y]");
                    c.b(2 * s, y, o, "stripped_spruce_log[axis=y]");
                }
            }
            if (y % 8 == 0) for (int d = -2; d <= 2; d++) for (int s = -1; s <= 1; s += 2) {
                c.b(d, y, 2 * s, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
                c.b(2 * s, y, d, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
            }
            c.b(0, y, -1, "ladder[facing=" + c.dir(2) + ",waterlogged=false]");
            c.b(0, y, 0, "stripped_spruce_log[axis=y]");
        }
        // cabin and jib
        for (int u = -3; u <= 3; u++) for (int v = -4; v <= 4; v++) if (!(u == 0 && v == -1)) c.b(u, h, v, "spruce_planks");
        c.ladder(0, h, h, -1, 2);
        for (int s = -1; s <= 1; s += 2) for (int v = -4; v <= 4; v++) c.b(3 * s, h + 1, v, "dark_oak_fence");
        for (int v = -12; v <= jib; v++) for (int s = -1; s <= 1; s += 2) {
            c.b(s, h + 4, v, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
            if (Math.floorMod(v, 3) == 0) c.b(0, h + 4, v, "spruce_slab[type=bottom]");
            int up = v < 0 ? 3 : (int) Math.round(6 * (1 - v / (double) jib));
            if (up > 0 && Math.floorMod(v, 4) == 0) c.b(0, h + 4 + up, v, "stripped_spruce_log[axis=" + c.axis('v') + "]");
        }
        for (int v = 0; v <= jib; v++) c.b(0, h + 4 + (int) Math.round(9 * (1 - v / (double) jib)), v, "iron_chain[axis=" + c.axis('v') + "]");
        for (int v = 0; v >= -12; v--) c.b(0, h + 4 + (int) Math.round(9 * (1 + v / 12.0)), v, "iron_chain[axis=" + c.axis('v') + "]");
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) c.beam(s, h + 1, t, s, h + 13, t, "dark_oak_log");
        for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) c.b(u, h + 14, v, P.slab("waxed_weathered_cut_copper", false));
        c.box(-2, h, -12, 2, h + 3, -9, "@rough");
        // hoist: a block of cut stone in a sling
        int at = jib - 3, low = h + 3 - drop;
        c.chain(0, low + 5, h + 3, at);
        for (int s = -1; s <= 1; s += 2) {
            c.b(2 * s, low + 3, at, "iron_chain[axis=y]");
            c.b(s, low + 4, at, "iron_chain[axis=" + c.axis('u') + "]");
            c.b(2 * s, low + 4, at, "waxed_cut_copper");
        }
        c.b(0, low + 4, at, "waxed_cut_copper");
        c.box(-2, low, at - 1, 2, low + 2, at + 1, "polished_tuff");
        c.lamp(0, h + 3, jib, false, true);
        c.lamp(0, h + 3, 4, false, true);
        c.lamp(-3, h + 2, -4, false, false);
        c.lamp(3, h + 2, 4, false, false);
    }

    /** A king half freed from the sheer face, so large that the scaffolds beside him only reach his shoulders. */
    private static void colossus(GCanvas c, int depth) {
        double du = Math.cos(FACE), dv = Math.sin(FACE);
        int h = Math.min(depth - 10, 84);
        double s = h / 84.0;
        // drawn in a turned frame: a = across the face, b = out of it
        for (int u = -R - 6; u <= -R / 2 + 8; u++) for (int v = -R - 6; v <= -R / 2 + 8; v++) {
            double out = R - 1 - (u * du + v * dv), across = -u * dv + v * du;
            if (out < -5 || out > 26 * s || Math.abs(across) > 27 * s) continue;
            double A = Math.abs(across) / s, b = out / s;
            for (int y = 0; y <= h; y++) {
                double k = y / s;
                boolean in;
                String m = "@stat";
                if (k < 14) {
                    // unfinished: a rough block he still stands in
                    in = A < 19 + 2 * c.rnd(u, y / 3, v, 44) && b < 15 - k * 0.15 + 2 * c.rnd(u, y / 4, v, 45);
                    m = "@rough";
                } else if (k < 46) {
                    double w = 15 - (k - 14) * 0.1, pleat = 1.1 * Math.sin(across / s * 1.5);
                    in = A * A / (w * w) + Math.pow(b / (10.5 + pleat), 2) < 1;
                } else if (k < 64) {
                    double w = 12 + 5 * Math.sin((k - 46) / 18 * Math.PI / 2);
                    in = A * A / (w * w) + Math.pow(b / 9.5, 2) < 1;
                    // arms folded over the hilt
                    double arm = Math.hypot(k - 55 + (A - 8) * 0.25, b - 9.5);
                    if (A < 15 && arm < 3.6) {
                        in = true;
                        m = "@armor";
                    }
                    if (Math.hypot(Math.hypot(A - 16.5, k - 60), b - 3) < 6.5) {
                        in = true;
                        m = "@armor";
                    }
                } else {
                    double e = Math.pow(A / 7.6, 2) + Math.pow((k - 73) / 9.0, 2) + Math.pow((b - 4) / 7.8, 2);
                    in = e < 1;
                    // beard, brow and nose
                    if (k < 71 && A < (k - 58) * 0.55 && b < 13.5 && b > 0) {
                        in = true;
                        m = "calcite";
                    }
                    if (Math.abs(k - 76.5) < 1.2 && A < 6 && b < 12.6 && b > 0) in = true;
                    if (k > 70 && k < 76 && A < 1.3 && b < 13.4 && b > 0) in = true;
                    if (Math.abs(k - 74.2) < 1 && A > 1.8 && A < 4.4 && b > 10 && b < 12) {
                        in = true;
                        m = "sea_lantern";
                    }
                    if (k > 79 && k < 83.5 + (Math.floorMod((int) (across / s), 5) == 2 ? 3 : 0) && Math.hypot(A, b - 4) < 8.6 && Math.hypot(A, b - 4) > 6.2) {
                        in = true;
                        m = "waxed_cut_copper";
                    }
                }
                // the sword down the front
                if (k > 6 && k < 50 && A < 2.4 && b > 9 && b < 12.5) {
                    in = true;
                    m = A < 0.8 ? "light_blue_stained_glass" : "smooth_quartz";
                    if (A < 0.8 && b < 11.4) m = "sea_lantern";
                }
                if (k >= 50 && k < 52 && A < 8 && b > 8 && b < 12.8) {
                    in = true;
                    m = "waxed_cut_copper";
                }
                if (in) c.b(u, -depth + y, v, m);
            }
        }
    }

    /** The bottom: a green pool, cut blocks in rows, tents, carts on rails. */
    private static void camp(GCanvas c, int depth) {
        int f = -depth;
        for (int u = -52; u <= 24; u++) for (int v = -52; v <= 24; v++) {
            if (c.ground(u, v) != f) continue;
            double wet = c.p.n2(c.x(u, v) / 11.0, c.z(u, v) / 11.0, 46);
            boolean rim = c.ground(u + 2, v) != f || c.ground(u - 2, v) != f || c.ground(u, v + 2) != f || c.ground(u, v - 2) != f;
            if (wet > 0.72 && !rim) c.b(u, f, v, "water[level=0]");
            else if (Math.floorMod(u, 13) == 0 && Math.floorMod(v, 13) == 0 && !rim) {
                c.b(u, f + 1, v, "dark_oak_fence");
                c.b(u, f + 2, v, "dark_oak_fence");
                c.lamp(u, f + 3, v, false, false);
            } else if (Math.floorMod(u, 13) >= 3 && Math.floorMod(u, 13) <= 8 && Math.floorMod(v, 13) >= 4 && Math.floorMod(v, 13) <= 6) {
                float pile = c.rnd(Math.floorDiv(u, 13), 0, Math.floorDiv(v, 13), 47);
                if (pile < 0.5 && !rim) for (int y = 1; y <= 1 + (int) (pile * 6); y++) if (Math.floorMod(u, 13) + y <= 9) c.b(u, f + y, v, pile < 0.25 ? "polished_tuff" : "polished_deepslate");
            }
        }
        for (int v = -40; v <= 18; v++) if (c.ground(6, v) == f && c.ground(7, v) == f) {
            c.b(6, f, v, "gravel");
            c.b(6, f + 1, v, "rail[shape=" + (c.axis('v') == 'z' ? "north_south" : "east_west") + "]");
        }
        for (int[] t : new int[][]{{-6, -8}, {-18, 2}, {-4, 10}}) {
            if (c.ground(t[0] - 4, t[1]) != f || c.ground(t[0] + 4, t[1]) != f) continue;
            for (int v = 0; v <= 6; v++) for (int u = -3; u <= 3; u++) {
                int h = 4 - Math.abs(u);
                c.b(t[0] + u, f + h, t[1] + v, (v & 1) == 0 ? "white_wool" : "light_gray_wool");
                for (int y = 1; y < h; y++) c.e(t[0] + u, f + y, t[1] + v);
                c.b(t[0] + u, f, t[1] + v, "coarse_dirt");
            }
            c.bed(t[0] - 1, f + 1, t[1] + 4, 0, "gray");
            c.barrel(t[0] + 1, f + 1, t[1] + 5, "quarry");
            c.b(t[0], f + 1, t[1] - 3, "campfire[lit=true,signal_fire=false,facing=" + c.dir(0) + "]");
        }
        c.chest(-2, f + 1, -14, 0, "quarry");
        c.being(2, f + 1, -10, "villager:mason");
        c.being(-14, f + 1, 0, "villager:toolsmith");
    }

    /** Masons' sheds at the rim where the lane arrives. */
    private static void yard(GCanvas c) {
        for (int u = -13; u <= 13; u++) for (int v = -11; v <= 11; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, "@yard");
            for (int y = 1; y <= 6; y++) c.e(u, y, v);
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int u = -11; u <= 11; u += 11) for (int v = 5; v <= 10; v += 5) c.beam(u, 1, s * v, u, 4, s * v, "stripped_dark_oak_log");
            for (int u = -12; u <= 12; u++) for (int v = 4; v <= 11; v++) c.b(u, 5 + (v < 8 ? v - 4 : 11 - v) / 2, s * v, (v + 1) / 2 % 2 == 0 ? "spruce_planks" : "dark_oak_planks");
            c.lamp(-5, 4, s * 7, false, true);
            c.b(-5, 5, s * 7, "dark_oak_planks");
            c.lamp(6, 4, s * 7, false, true);
            c.b(6, 5, s * 7, "dark_oak_planks");
        }
        for (int u = -9; u <= 9; u += 3) {
            c.b(u, 1, 8, u % 2 == 0 ? "stonecutter[facing=" + c.dir(2) + "]" : "polished_tuff");
            c.box(u, 1, -9, u + 1, 1 + Math.floorMod(u, 2), -8, u % 2 == 0 ? "polished_deepslate" : "calcite");
        }
        c.barrel(10, 1, 8, "quarry");
        c.chest(10, 1, -8, 0, "quarry");
        c.being(0, 1, 7, "villager:mason");
        c.being(4, 1, -6, "villager:mason");
    }
}
