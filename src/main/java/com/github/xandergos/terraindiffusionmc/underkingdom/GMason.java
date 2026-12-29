package com.github.xandergos.terraindiffusionmc.underkingdom;

/** The shapes the kingdom's masons used again and again: great halls, walled compounds, vaulted cellars and the stairs down to them, piles of goods. */
final class GMason {
    private GMason() {
    }

    /**
     * A tall stone hall under a gabled roof, its ridge along v: buttresses, long windows, a pointed door in the front (v = d)
     * and, when {@code back} is set, one in the back. The inside reaches from -w+2 to w-2 and -d+2 to d-2.
     */
    static void hall(GCanvas c, int w, int d, int h, String wall, String roof, String glass, boolean back) {
        for (int u = -w - 1; u <= w + 1; u++) for (int v = -d - 1; v <= d + 1; v++) {
            int au = Math.abs(u), av = Math.abs(v);
            boolean side = au >= w - 1, end = av >= d - 1, butt = au == w + 1 && Math.floorMod(v + d, 7) <= 1 && av <= d || av == d + 1 && Math.floorMod(au, 7) <= 1 && au > 4 && au <= w;
            if (au > w || av > d) {
                if (butt) {
                    c.leg(u, 0, v, "@rough");
                    for (int y = 0; y <= h - 3; y++) c.b(u, y, v, y == h - 3 ? "polished_tuff_slab[type=bottom]" : y == 4 ? "polished_tuff" : wall);
                }
                continue;
            }
            c.leg(u, 0, v, "@rough");
            int rise = w + 1 - au;
            c.b(u, 0, v, side || end ? "@rough" : "@floor");
            for (int y = 1; y <= h + (end ? rise - 1 : 0); y++) {
                if (!side && !end) {
                    c.e(u, y, v);
                    continue;
                }
                boolean door = end && (v > 0 || back) && GCanvas.arch(u, y - 1, 2, 3);
                int k = side ? Math.floorMod(v + d, 7) : Math.floorMod(au, 7);
                boolean window = !(side && end) && y > 3 && y < h - 1 && (side ? k == 4 || k == 5 : k == 4 && au < w - 2);
                boolean rose = end && Math.hypot(u, y - h - 2) < 2.3 && w > 6;
                if (door) c.e(u, y, v);
                else c.b(u, y, v, rose ? "shroomlight" : window ? (side ? au == w : av == d) ? glass : "minecraft:air" : y == h || y == 3 ? "polished_tuff" : wall);
            }
            if (!side && !end) for (int y = h + 1; y < h + rise; y++) c.e(u, y, v);
        }
        for (int u = -w - 1; u <= w + 1; u++) for (int v = -d - 1; v <= d + 1; v++) {
            int y = h + w + 1 - Math.abs(u);
            if (u == 0) c.b(u, y, v, P.slab(roof, false));
            else c.stair(u, y - 1, v, roof, u < 0 ? 1 : 3, false);
            if (u != 0 && Math.abs(u) <= w && y - 2 > h) c.b(u, y - 2, v, "dark_oak_planks");
            if (u == 0) c.beam(0, y - 1, v, 0, y - 1, v + 0, "stripped_dark_oak_log");
        }
        // a torch on the outer face of every buttress
        for (int v = -d; v <= d; v++) if (Math.floorMod(v + d, 7) == 0) for (int s = -1; s <= 1; s += 2) c.b((w + 2) * s, 4, v, "wall_torch[facing=" + c.dir(s > 0 ? 1 : 3) + "]");
        // tie beams with lamps
        for (int v = -d + 5; v <= d - 5; v += 7) {
            for (int u = -w + 2; u <= w - 2; u++) c.b(u, h + 1, v, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            for (int s = -1; s <= 1; s++) if (w > 8 || s == 0) {
                c.chain(s * (w / 2), h - 1, h, v);
                c.lamp(s * (w / 2), h - 2, v, false, true);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            c.leg(3 * s, 0, d + 2, "@rough");
            c.b(3 * s, 0, d + 2, "polished_blackstone");
            c.b(3 * s, 1, d + 2, "polished_blackstone_brick_wall");
            c.lamp(3 * s, 2, d + 2, false, false);
        }
        for (int o = -2; o <= 2; o++) for (int v = d + 1; v <= d + 2; v++) {
            c.leg(o, 0, v, "@rough");
            c.b(o, 0, v, "@floor");
        }
    }

    /** A row of pillars along each side of a hall. */
    static void columns(GCanvas c, int u, int d, int h, int step) {
        for (int v = -d; v <= d; v += step) for (int s = -1; s <= 1; s += 2) {
            for (int y = 1; y <= h; y++) c.b(u * s, y, v, y == 1 || y == h ? "chiseled_polished_blackstone" : "polished_basalt[axis=y]");
        }
    }

    /**
     * A walled yard: a wall two thick with a walkway, round turrets on the corners and pointed gates that stand open.
     * {@code gates} has one bit per side (1 front, 2 right, 4 back, 8 left); {@code only} is the side this part draws, 4 for the corners.
     */
    static void compound(GPlan p, String name, int cu, int cv, int rot, int w, int d, int h, int gates) {
        int[][] side = {{-w, d, w, d}, {w, -d, w, d}, {-w, -d, w, -d}, {-w, -d, -w, d}};
        for (int k = 0; k < 4; k++) {
            int[] s = side[k];
            boolean gate = (gates >> k & 1) != 0, alongU = k % 2 == 0;
            int out = k == 0 || k == 1 ? 1 : -1;
            p.add(GPart.local(p, name + " wall", cu, cv, rot, s[0] - 3, s[1] - 3, s[2] + 3, s[3] + 3, true, c -> {
                int half = alongU ? w : d;
                for (int t = -half + 3; t <= half - 3; t++) for (int o = -1; o <= 1; o++) {
                    int a = alongU ? t : s[0] + o * out, b = alongU ? s[1] + o * out : t;
                    boolean pier = Math.floorMod(t, 8) == 0;
                    c.leg(a, 0, b, "@rough");
                    boolean tall = gate && Math.abs(t) <= 6;
                    for (int y = 0; y <= (tall ? h + 5 : h); y++) {
                        if (gate && y > 0 && GCanvas.arch(t, y - 1, 3, 4)) {
                            c.e(a, y, b);
                            continue;
                        }
                        c.b(a, y, b, y == 0 ? "@floor" : gate && Math.abs(t) <= 4 && y < 10 ? "polished_blackstone_bricks" : y == h - 1 || y == 3 ? "polished_tuff" : pier && y < h ? "@tuff" : "@wall");
                    }
                    int t0 = tall ? h + 5 : h;
                    if (o == 1) {
                        c.b(a, t0 + 1, b, "deepslate_bricks");
                        if (Math.floorMod(t, 4) < 2) c.b(a, t0 + 2, b, "polished_blackstone_brick_slab[type=bottom]");
                    }
                    if (o == -1 && pier && !tall) c.lamp(a, t0 + 1, b, false, false);
                    if (gate && Math.abs(t) == 5 && o != 0) {
                        c.b(a, 6, b, "shroomlight");
                        if (o == 1) c.soulFire(a, t0 + 1, b);
                    }
                }
            }));
        }
        for (int su = -1; su <= 1; su += 2) for (int sv = -1; sv <= 1; sv += 2) {
            p.add(GPart.local(p, name + " turret", cu + r(rot, w * su, d * sv)[0], cv + r(rot, w * su, d * sv)[1], rot, 6, 6, true, c -> {
                int top = h + 5;
                for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) {
                    double q = Math.hypot(u, v);
                    if (q > 4.6) continue;
                    c.leg(u, 0, v, "@rough");
                    for (int y = 0; y <= top; y++) c.b(u, y, v, y % 5 == 3 && (u == 0 || v == 0) && q > 3.5 ? "shroomlight" : y == h || y == top ? "polished_tuff" : "@wall");
                    if (q > 3.4) c.b(u, top + 1, v, (u + v & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall");
                }
                GWall.bowl(c, 0, top + 2, 0, 2, 3);
                c.b(0, top + 1, 0, "polished_blackstone_bricks");
            }));
        }
    }

    /** Offset (u, v) of a point given in a frame turned by {@code rot}. */
    static int[] r(int rot, int u, int v) {
        return switch (rot & 3) {
            case 0 -> new int[]{u, v};
            case 1 -> new int[]{v, -u};
            case 2 -> new int[]{-u, -v};
            default -> new int[]{-v, u};
        };
    }

    /** A vaulted room under the ground: thick floor, walls and roof of its own, pillars with lamps on a grid of eight. */
    static void cellar(GCanvas c, int u0, int v0, int u1, int v1, int floor, int h, String brick) {
        for (int u = u0 - 2; u <= u1 + 2; u++) for (int v = v0 - 2; v <= v1 + 2; v++) for (int y = floor - 2; y <= floor + h + 2; y++) {
            int cu = Math.floorMod(u - u0 - 4, 8), cv = Math.floorMod(v - v0 - 4, 8);
            boolean in = u >= u0 && u <= u1 && v >= v0 && v <= v1 && y > floor && y <= floor + h;
            boolean pillar = cu == 0 && cv == 0;
            // vaults spring from pillar to pillar
            double a = Math.min(Math.min(cu, 8 - cu), Math.min(cv, 8 - cv)), up = floor + h - Math.max(0, 2 - a);
            if (in && !pillar && y <= up) c.e(u, y, v);
            else c.b(u, y, v, in && pillar ? y == floor + 1 || y == floor + h - 2 ? "chiseled_polished_blackstone" : "polished_basalt[axis=y]" : y == floor ? "@floor" : brick);
        }
        for (int u = u0 + 4; u <= u1; u += 8) for (int v = v0 + 4; v <= v1; v += 8) for (int k = 0; k < 4; k++) {
            int a = u + GPlan.DX[k], b = v + GPlan.DZ[k];
            if (a < u0 || a > u1 || b < v0 || b > v1) continue;
            c.b(a, floor + 3, b, "polished_blackstone_brick_wall");
            c.lamp(a, floor + 4, b, false, false);
        }
    }

    /** A straight vaulted stair down along -v: its mouth at (u, v) on level 0, five wide, one down for each block forward. Returns the v of its foot. */
    static int descent(GCanvas c, int u, int v, int floor, String brick) {
        int len = -floor;
        for (int k = 0; k <= len + 2; k++) {
            int y = Math.max(floor, -k), z = v - k;
            for (int o = -3; o <= 3; o++) for (int h = -1; h <= 6; h++) {
                boolean in = Math.abs(o) <= 2 && h > 0 && h <= 4 + (Math.abs(o) < 2 ? 1 : 0);
                if (in) c.e(u + o, y + h, z);
                else if (y + h < 0 || y + h == 0 && Math.abs(o) == 3) c.b(u + o, y + h, z, h == 0 && Math.abs(o) < 3 ? "polished_deepslate" : brick);
            }
            if (k > 0 && k <= len) for (int o = -2; o <= 2; o++) c.stair(u + o, y + 1, z, "polished_deepslate", 0, false);
            if (k % 6 == 3) for (int s = -1; s <= 1; s += 2) c.b(u + 3 * s, y + 3, z, "shroomlight");
        }
        return v - len;
    }

    /** A stack of goods on a square of three. */
    static void goods(GCanvas c, int u, int y, int v, int kind) {
        String[][] k = {{"barrel[facing=up,open=false]#plain", "barrel[facing=up,open=false]#loot/barrel"}, {"raw_iron_block", "raw_copper_block"}, {"coal_block", "coal_block"}, {"hay_block[axis=y]", "hay_block[axis=x]"},
                {"spruce_planks", "stripped_spruce_log[axis=x]"}, {"polished_tuff", "polished_deepslate"}, {"white_wool", "red_wool"}, {"waxed_copper_block", "waxed_cut_copper"}, {"pumpkin", "melon"}};
        String[] m = k[Math.floorMod(kind, k.length)];
        for (int a = 0; a < 3; a++) for (int b = 0; b < 2; b++) {
            int h = 1 + (int) (c.rnd(u + a, y, v + b, 171) * 2.4);
            for (int q = 0; q < h; q++) c.b(u + a, y + q, v + b, m[c.rnd(u + a, y + q, v + b, 172) < 0.75 ? 0 : 1]);
        }
    }

    /** Paving for a yard; keeps what stands on it. */
    static void pave(GCanvas c, int u0, int v0, int u1, int v1) {
        for (int u = u0; u <= u1; u++) for (int v = v0; v <= v1; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, (Math.floorDiv(u, 5) + Math.floorDiv(v, 5) & 1) == 0 ? "@floor" : "@yard");
        }
    }

    /** A small house over the mouth of a {@link #descent}: solid sides, an open arch in front, battlements and two lamps. */
    static void mouth(GCanvas c, int u, int v) {
        for (int a = -5; a <= 5; a++) for (int b = -9; b <= 3; b++) {
            boolean shell = Math.abs(a) >= 4 || b <= -8, front = b >= 2;
            c.leg(u + a, 0, v + b, "@rough");
            c.b(u + a, 0, v + b, "@floor");
            for (int y = 1; y <= 8; y++) {
                boolean in = front ? GCanvas.arch(a, y - 1, 2, 3) : !shell && y < 8;
                c.b(u + a, y, v + b, in ? "minecraft:air" : y == 8 ? "polished_tuff" : Math.abs(a) == 5 && y == 4 && b == -3 ? "shroomlight" : "@wall");
            }
            if (Math.abs(a) == 5 || b == -9 || b == 3) c.b(u + a, 9, v + b, (a + b & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall");
        }
        for (int s = -1; s <= 1; s += 2) {
            c.b(u + 4 * s, 1, v + 4, "polished_blackstone_brick_wall");
            c.lamp(u + 4 * s, 2, v + 4, false, false);
            c.leg(u + 4 * s, 0, v + 4, "@rough");
            c.b(u + 4 * s, 0, v + 4, "polished_blackstone");
        }
    }

    /** Stair from a {@link #mouth} at (u, v) into a cellar whose near wall is at {@code wall}: the last stretch is a level passage. */
    static void wayDown(GCanvas c, int u, int v, int floor, int wall, String brick) {
        int foot = descent(c, u, v, floor, brick);
        for (int b = foot - 1; b >= wall - 3; b--) for (int o = -3; o <= 3; o++) for (int y = -1; y <= 6; y++) {
            boolean in = Math.abs(o) <= 2 && y > 0 && y < 5;
            if (in) c.e(u + o, floor + y, b);
            else if (b > wall) c.b(u + o, floor + y, b, y == 0 && Math.abs(o) < 3 ? "@floor" : brick);
        }
    }

    /** An open shed along u, its back wall at v = -5 and its eaves at v = 4: posts, a pitched roof, lamps, tools on the back wall. */
    static void shed(GCanvas c, int half, String roof, String tools) {
        for (int u = -half; u <= half; u++) for (int v = -5; v <= 4; v++) {
            c.leg(u, 0, v, "@rough");
            c.b(u, 0, v, "@floor");
            boolean post = Math.floorMod(u + half, 7) == 0 || u == half;
            for (int y = 1; y <= 6 - (v + 5) / 4; y++) c.b(u, y, v, v == -5 ? y < 3 ? "@rough" : post ? "stripped_dark_oak_log[axis=y]" : "@plank" : (v == 3 || v == -1) && post ? "stripped_dark_oak_log[axis=y]" : "minecraft:air");
            c.b(u, 7 - (v + 5) / 4, v, roof);
            if (v == 3 && Math.floorMod(u + half, 7) == 3) c.lamp(u, 4, v, false, true);
            if (v == -4 && Math.floorMod(u + half, 7) == 4 && tools != null) c.rack(u, 3, v, 0, tools);
        }
    }

    /** A round store tower with a copper cone, bands and a hatch on its front. */
    static void silo(GCanvas c, int cu, int cv, int h, String fill) {
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            double d = Math.hypot(u, v);
            if (d > 6.4) continue;
            for (int y = 0; y <= h; y++) {
                boolean wall = d > 4.6 && d <= 5.6;
                if (y == 0) {
                    c.leg(cu + u, 0, cv + v, "@rough");
                    if (d <= 5.6) c.b(cu + u, 0, cv + v, "@floor");
                } else if (d > 5.6) continue;
                else if (wall) c.b(cu + u, y, cv + v, v > 0 && u == 0 && y <= 2 ? "minecraft:air" : y % 6 == 0 ? "waxed_cut_copper" : y % 6 == 3 && (u == 0 || v == 0) ? "shroomlight" : "@tuff");
                else c.b(cu + u, y, cv + v, y < h - 5 && y != 1 && y != 2 && v < 2 ? fill : "minecraft:air");
            }
            for (int y = 0; y <= 8; y++) if (d <= 6.4 - y * 0.8 && d > 6.4 - y * 0.8 - 1.7) c.b(cu + u, h + 1 + y, cv + v, "waxed_weathered_cut_copper");
        }
        c.b(cu, h + 9, cv, "lightning_rod[facing=up]");
        c.door(cu, 1, cv + 5, "spruce", 2);
    }
}
