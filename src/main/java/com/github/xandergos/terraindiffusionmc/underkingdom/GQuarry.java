package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The great quarry the kingdom's stone was cut from. The pit itself (terraces on one side, a sheer face on the other) is
 * part of the ground; these are the stair that winds down its wall, the timber scaffolds on the face, the cranes, the
 * colossus the masons were cutting out of the rock and the camp at the bottom.
 */
final class GQuarry {
    private static final int CU = GPlan.QUARRY_U, CV = GPlan.QUARRY_V, R = GPlan.QUARRY_R;
    /** Radius of the wall that keeps common people away from the pit. */
    static final int RING = 96;
    /** Direction of the middle of the sheer face. */
    private static final double FACE = -Math.PI * 0.75;

    private GQuarry() {
    }

    static void layout(GPlan p) {
        int depth = -p.quarryFloor;
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int qa = a, qb = b;
            p.add(GPart.local(p, "quarry stair", CU, CV, 0, a == 0 ? -R - 6 : 0, b == 0 ? -R - 6 : 0, a == 0 ? -1 : R + 6, b == 0 ? -1 : R + 6, false, c -> stair(c, depth, qa, qb)));
        }
        if (depth >= 40) p.add(GPart.local(p, "quarry colossus", CU, CV, 0, -R - 8, -R - 8, -R / 2 + 12, -R / 2 + 12, false, c -> colossus(c, depth)));
        for (int s = -1; s <= 1; s += 2) {
            int side = s;
            double a = FACE + s * 0.72;
            int mu = (int) Math.round(Math.cos(a) * R), mv = (int) Math.round(Math.sin(a) * R);
            p.add(GPart.local(p, "quarry scaffold", CU, CV, 0, mu - 32, mv - 32, mu + 32, mv + 32, false, c -> scaffold(c, depth, side)));
        }
        p.add(GPart.local(p, "quarry crane", CU + 30, CV + R + 9, 2, -6, -16, 6, 42, true, c -> crane(c, 34, Math.min(depth - 14, 46))));
        p.add(GPart.local(p, "quarry crane", CU + R + 9, CV - 34, 3, -6, -16, 6, 42, true, c -> crane(c, 38, Math.min(depth - 10, 62))));
        p.add(GPart.local(p, "quarry crane", CU - 34, CV + R + 9, 2, -6, -16, 6, 42, true, c -> crane(c, 30, Math.min(depth - 20, 28))));
        p.add(GPart.local(p, "quarry camp", CU, CV, 0, -52, -52, 24, 24, false, c -> camp(c, depth)));
        // the way in: worn rock, then the masons' yard, then the wall with its gate, then the pit
        p.add(GPart.local(p, "stone yard", -112, CV, 0, 22, 27, true, GQuarry::approach));
        for (int k = 0; k < 24; k++) {
            int n = k;
            double a = (k + 0.5) * Math.PI / 12;
            int mu = (int) Math.round(Math.cos(a) * RING), mv = (int) Math.round(Math.sin(a) * RING);
            p.add(GPart.local(p, "quarry wall", CU, CV, 0, mu - 16, mv - 16, mu + 16, mv + 16, false, c -> ring(c, n)));
        }
        p.add(GPart.local(p, "quarry gate", CU + RING, CV, 1, 14, 6, true, GQuarry::gate));
        p.add(GPart.local(p, "cart track", 0, CV, 0, CU + R + 8, -9, -14, -7, false, c -> {
            for (int u = CU + R + 8; u <= -14; u++) {
                if (Math.abs(u - CU - RING) < 4) c.b(u, 0, -8, "polished_deepslate");
                float r = c.rnd(u, 0, 0, 48);
                if (u > -90 && r > 0.55 + (u + 90) / 250.0) continue;
                c.b(u, 0, -8, "gravel");
                c.b(u, 1, -8, "rail[shape=" + (c.axis('u') == 'z' ? "north_south" : "east_west") + "]");
            }
        }));
    }

    /** A twenty-fourth of the wall round the pit: rough stone, uneven on top, with lamps; open where the lane and the rail line come in. */
    private static void ring(GCanvas c, int n) {
        for (int u = -RING - 4; u <= RING + 4; u++) for (int v = -RING - 4; v <= RING + 4; v++) {
            double r = Math.hypot(u, v), wob = 1.5 * (c.p.n2(c.x(u, v) / 13.0, c.z(u, v) / 13.0, 49) - 0.5);
            if (Math.abs(r + wob - RING) > 1.6) continue;
            double a = Math.atan2(v, u);
            if (a < 0) a += 2 * Math.PI;
            if ((int) (a / (Math.PI / 12)) != n || u > 0 && Math.abs(v) <= 13) continue;
            double t = a * RING;
            boolean post = Math.floorMod((int) t, 12) < 2;
            int g = c.ground(u, v), h = (post ? 9 : 7) + (int) (c.p.n2(c.x(u, v) / 5.0, c.z(u, v) / 5.0, 50) * 2);
            boolean rail = Math.abs(CU + u - GRail.LINE_U) <= 2 && v > 0;
            for (int y = -2; y <= h; y++) if (!(rail && y > 0 && y < 7 && Math.abs(CU + u - GRail.LINE_U) <= 1)) c.b(u, g + y, v, post ? "@tuff" : y < 3 ? "@rough" : y == h ? "cobbled_deepslate" : "@wall");
            if (post && Math.floorMod((int) t, 12) == 0) c.lamp(u, g + h + 1, v, false, false);
        }
    }

    /** The gate in the quarry wall: two squat towers and a wide arch that carts fit through. Forward leads out. */
    private static void gate(GCanvas c) {
        for (int u = -14; u <= 14; u++) for (int v = -4; v <= 4; v++) {
            boolean tower = Math.abs(u) > 9;
            if (!tower && Math.abs(v) > 2) continue;
            c.leg(u, 0, v, "@rough");
            int h = tower ? 15 : 13;
            for (int y = 0; y <= h; y++) c.b(u, y, v, y > 0 && GCanvas.arch(u, y - 1, 9, 2) && Math.abs(u) <= 9 && y < 10 ? "minecraft:air" : y == 0 ? "@floor" : y == 10 || y == h ? "polished_tuff" : tower && y % 5 == 3 && Math.abs(u) == 12 && Math.abs(v) == 4 ? "shroomlight" : "@wall");
            if (tower ? Math.abs(u) == 14 || Math.abs(u) == 10 || Math.abs(v) == 4 : Math.abs(v) == 2) c.b(u, h + 1, v, (u + v & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall");
        }
        for (int s = -1; s <= 1; s += 2) {
            GWall.bowl(c, 12 * s, 18, 0, 2, 3);
            c.box(12 * s, 16, 0, 12 * s, 17, 0, "polished_blackstone_bricks");
        }
        // a pick and a hammer over the arch
        for (int k = -3; k <= 3; k++) c.b(k, 12, 3, k == 0 ? "waxed_copper_block" : "polished_deepslate");
    }

    /** The masons' yard: rows of cut blocks, tool sheds, benches and a saw frame. */
    private static void approach(GCanvas c) {
        for (int u = -22; u <= 22; u++) for (int v = -27; v <= 27; v++) {
            if (Math.hypot(Math.max(0, Math.abs(u) - 14), Math.max(0, Math.abs(v) - 19)) > 8 + 2 * c.rnd(u, 0, v, 47)) continue;
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, Math.abs(v) <= 5 ? "@floor" : "@yard");
        }
        for (int s = -1; s <= 1; s += 2) GWall.shifted(c, 0, 0, s * 17, s > 0 ? 2 : 0, k -> {
            for (int u = -18; u <= 18; u += 9) for (int v = -8; v <= 0; v += 8) k.beam(u, 1, v, u, 5, v, "stripped_dark_oak_log");
            for (int u = -19; u <= 19; u++) for (int v = -9; v <= 1; v++) {
                k.b(u, 6 - (v + 9) / 4, v, (u & 3) == 0 ? "dark_oak_planks" : "deepslate_tiles");
                if (v == -9) for (int y = 1; y <= 5; y++) k.b(u, y, v, y < 3 ? "@rough" : "spruce_planks");
            }
            for (int u = -16; u <= 16; u += 4) {
                k.b(u, 1, -7, u % 8 == 0 ? "stonecutter[facing=" + k.dir(0) + "]" : "smithing_table");
                if (u % 8 == 4) k.rack(u, 3, -8, 0, "iron_pickaxe,iron_shovel,iron_pickaxe");
            }
            for (int u = -13; u <= 13; u += 9) k.lamp(u, 4, -4, false, true);
            for (int u = -13; u <= 13; u += 9) k.b(u, 5, -4, "dark_oak_planks");
            k.barrel(17, 1, -7, "quarry");
            k.chest(-17, 1, -7, 0, "quarry");
        });
        for (int u = -18; u <= 15; u += 7) for (int s = -1; s <= 1; s += 2) {
            int h = 1 + (int) (c.rnd(u, 1, s, 47) * 3);
            c.box(u, 1, s * 8, u + 3, h, s * 10, c.rnd(u, 2, s, 47) < 0.5 ? "polished_tuff" : "polished_deepslate");
        }
        c.being(0, 1, 12, "villager:mason");
        c.being(4, 1, -12, "villager:mason");
    }

    /** Radius of the pit wall at a depth, without the steps of the terraces. */
    private static double wall(double a, double y) {
        double t = GPlan.terraced(Math.cos(a), Math.sin(a));
        return Math.max(17, R + 1 - (0.35 + 4.4 * t) * y / GPlan.TERRACE * Math.min(1, t * 3) - 1.5 * t);
    }

    /** The stair: a ledge four wide that follows the wall round and down, one block for every three. */
    private static void stair(GCanvas c, int depth, int qa, int qb) {
        double a = -0.56, y = 0, turnAt = 0, level = 0;
        int dir = 1, turns = 0;
        java.util.HashMap<Long, java.util.List<int[]>> top = new java.util.HashMap<>();
        for (int guard = 0; y < depth && guard < 6000; guard++) {
            // it stays on the terraced side: at each end it turns on a wide landing and goes on one ledge farther in
            boolean turning = turnAt > 0;
            double r = turns > 1 ? 14 : Math.max(16, wall(a, y) - 4.9 * turns), ds = 0.35, wide = turning ? 9.5 : 4.6;
            // the first steps are a platform that reaches back to the rim, however ragged that is
            boolean top0 = turns == 0 && !turning && a < -0.5;
            for (double w = top0 ? -7 : -0.5; w <= wide; w += 0.35) {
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
                    // it goes back over the landing first; sinking there would leave a drop at the landing's edge
                    if (c.p.hall > 0) level = 7;
                }
                continue;
            }
            if (turns < 2 && (dir > 0 ? a > 2.05 : a < -0.55)) turnAt = 5;
            if (level > 0) {
                level -= ds;
                continue;
            }
            y += top0 ? 0 : landing ? 0.004 : ds / (turns == 0 ? 3.0 : 2.0);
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
        // rows of tents round their fires, wherever the floor of the pit is wide enough
        int n = 0;
        for (int[] t : new int[][]{{-6, -8}, {-18, 2}, {-4, 10}, {-16, -10}, {-28, -8}, {-28, 4}, {-14, 13}, {-6, -22}, {-18, -22}, {-30, -20}, {-40, -14}, {-16, -34}, {-28, -32}, {14, -8}, {14, 4}, {-40, 0}}) {
            boolean level = true;
            for (int u = -4; u <= 4 && level; u += 2) for (int v = -4; v <= 7 && level; v++) level = c.ground(t[0] + u, t[1] + v) == f;
            if (!level) continue;
            String[] cloth = n % 3 == 0 ? new String[]{"white_wool", "light_gray_wool"} : n % 3 == 1 ? new String[]{"brown_wool", "white_wool"} : new String[]{"gray_wool", "light_gray_wool"};
            for (int v = -4; v <= 7; v++) for (int u = -4; u <= 4; u++) for (int y = 1; y <= 4; y++) c.e(t[0] + u, f + y, t[1] + v);
            for (int v = 0; v <= 6; v++) for (int u = -3; u <= 3; u++) {
                int h = 4 - Math.abs(u);
                c.b(t[0] + u, f + h, t[1] + v, v == 6 && h > 1 || (v & 1) == 0 ? cloth[0] : cloth[1]);
                for (int y = 1; y < h; y++) if (v == 6) c.b(t[0] + u, f + y, t[1] + v, cloth[0]);
                c.b(t[0] + u, f, t[1] + v, "packed_mud");
            }
            for (int s = -1; s <= 1; s += 2) c.bed(t[0] + s, f + 1, t[1] + 4, 0, n % 2 == 0 ? "gray" : "brown");
            c.lamp(t[0], f + 3, t[1] + 3, false, true);
            if (n % 2 == 0) c.barrel(t[0] + 1, f + 1, t[1] + 2, "quarry");
            else c.b(t[0] - 1, f + 1, t[1] + 2, n % 4 == 1 ? "crafting_table" : "stonecutter[facing=" + c.dir(1) + "]");
            c.b(t[0], f + 1, t[1] - 3, n % 2 == 0 ? "campfire[lit=true,signal_fire=false,facing=" + c.dir(0) + "]" : "stripped_spruce_log[axis=" + c.axis('u') + "]");
            n++;
        }
        // the foreman's chest with the key to the tunnel's gate
        c.b(0, f + 1, -14, "chest[facing=" + c.dir(0) + ",type=single]#key:quarry");
        c.b(-1, f + 1, -14, "crafting_table");
        c.chest(-2, f + 1, -14, 0, "quarry");
        c.being(2, f + 1, -10, "villager:mason");
        c.being(-14, f + 1, 0, "villager:toolsmith");
    }
}
