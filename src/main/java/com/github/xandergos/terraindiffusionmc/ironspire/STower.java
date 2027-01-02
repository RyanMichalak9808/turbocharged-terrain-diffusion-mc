package com.github.xandergos.terraindiffusionmc.ironspire;

/**
 * The inside of the black tower and the way into it: twenty-seven flat steps up to the one high door, ten halls one over
 * the other, each with a middle and four bays in the piers, one winding stair, and the star floor between the blades.
 */
final class STower {
    static final String[] NAMES = {"The Hall of the Hand", "The Armory", "The Storehouse", "The Mending Room", "The Quarters", "The Library", "The Rocket Workshop",
            "The Study", "The Hangar", "The Throne Room"};
    /** Steps of the great stair, each half a block high and a block deep. */
    static final int STEPS = 27;
    /** The round plinth the tower stands on. */
    static final int DAIS = 60;

    private STower() {
    }

    static void build(SCanvas c) {
        SPlan p = c.p;
        SShell s = new SShell(p.top());
        s.build(c);
        c.home();
        halls(c, s);
        c.at(0, 0, SPlan.WELL_V, 0);
        SStair.build(c, SPlan.DEEP, p.platform(), p.platform(), "polished_blackstone_bricks", "polished_blackstone_brick");
        for (int l = 0; l < SPlan.LEVELS; l++) {
            SStair.front(c, p.floor(l), 4, "polished_deepslate");
            SStair.grille(c, p.floor(l), "polished_blackstone_bricks");
            for (int k = 1; k <= 3; k++) c.b(1, p.floor(l) + k, 4, "polished_basalt[axis=y]");
        }
        SStair.front(c, SPlan.DEEP, 4, "polished_deepslate");
        platform(c, s);
        greatStair(c, s);
        for (int l = 0; l < SPlan.LEVELS; l++) {
            int y = p.floor(l);
            c.at(0, y, 0, 0);
            if (l < SPlan.LEVELS - 1) bays(c, s, l, y);
            c.at(0, y, 0, 0);
            middle(c, s, l, y);
            common(c, s, l, y);
            garrison(c, l, s.hollow(y));
            c.goal("level " + l, 2, 1, -1);
        }
        c.home();
        c.goal("platform", 2, p.platform() + 1, 4);
    }

    /** Clears the hollow of the tower, lays its floors and breaks windows through the walls of the piers. */
    private static void halls(SCanvas c, SShell s) {
        SPlan p = c.p;
        int top = p.platform(), high = SPlan.TURN * p.turns;
        for (int y = 1; y < top; y++) {
            int r = y <= s.y(SShell.ROOFS) ? (int) Math.ceil(s.half(y)) : SShell.DRUM;
            int l = y < SPlan.HALL ? -1 : (y - SPlan.HALL) / high, k = y < SPlan.HALL ? 0 : (y - SPlan.HALL) % high;
            for (int u = -r; u <= r; u++) for (int v = -r; v <= r; v++) {
                if (!s.inside(u, y, v)) continue;
                if (l < 0) {
                    // solid under the hall, but for what shows
                    if (y > SPlan.HALL - 4) c.b(u, y, v, "deepslate");
                } else if (k == 0) c.b(u, y, v, tile(u, v));
                else if (k > high - 4 && rib(u, v, high - k)) c.b(u, y, v, "polished_blackstone_bricks");
                else if (c.drawn(u, y, v) != null) c.e(u, y, v);
            }
        }
        // ceilings: where the next floor is narrower than the hall below it
        for (int l = 1; l <= SPlan.LEVELS; l++) {
            int y = p.floor(l), r = (int) Math.ceil(s.half(Math.min(y, s.y(SShell.ROOFS)))) + 1;
            if (l < SPlan.LEVELS) for (int u = -r; u <= r; u++) for (int v = -r; v <= r; v++) if (c.drawn(u, y, v) == null && s.inside(u, y - 1, v)) c.b(u, y, v, "@floor");
        }
        for (int l = 0; l < SPlan.LEVELS - 1; l++) for (int q = 0; q < 4; q++) {
            int y = p.floor(l);
            c.at(0, 0, 0, q);
            for (int side = -1; side <= 1; side += 2) for (int o = -1; o <= 1; o++) for (int k = 5; k <= 15 - Math.abs(o) * 2; k++) {
                int u = side * s.mid(y) + o * (s.bay(y) > 9 ? 6 : 3);
                boolean open = false;
                for (int v = (int) s.half(y) + 4; v > 4 && !(open = s.inside(u, y + k, v)); v--) if (c.drawn(u, y + k, v) != null) c.e(u, y + k, v);
                if (!open) continue;
                int v = (int) Math.round(s.half(y + k)) - 2;
                c.b(u, y + k, v, "iron_bars");
            }
        }
        // the deep windows under the platform
        int y = p.floor(SPlan.LEVELS - 1);
        for (int q = 0; q < 4; q++) {
            c.at(0, y, 0, q);
            for (int side = -1; side <= 1; side += 2) for (int k = 4; k <= 13; k++) for (int v = SShell.DRUM - 5; v <= SShell.DRUM + 4; v++) {
                if (c.drawn(4 * side, k, v) != null) c.e(4 * side, k, v);
                if (v == SShell.DRUM - 2) c.b(4 * side, k, v, "iron_bars");
            }
        }
        c.home();
    }

    private static String tile(int u, int v) {
        int a = Math.abs(u), b = Math.abs(v);
        return a % 8 == 0 && b % 8 == 0 ? "chiseled_polished_blackstone" : a % 8 == 0 || b % 8 == 0 ? "polished_blackstone" : "@floor";
    }

    private static boolean rib(int u, int v, int below) {
        int a = Math.abs(u) % 12, b = Math.abs(v) % 12;
        return below == 1 ? a <= 1 || b <= 1 : below == 2 && (a == 0 || b == 0);
    }

    /** Flat black stone with the night sky laid into it in gold and quartz: unlit. */
    private static void platform(SCanvas c, SShell s) {
        int P = c.p.platform();
        c.home();
        for (int u = -16; u <= 16; u++) for (int v = -16; v <= 16; v++) if (SShell.drum(u, v, 15.4) && !head(u, v - SPlan.WELL_V)) c.b(u, P, v, star(u, v));
        c.at(0, 0, SPlan.WELL_V, 0);
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
            if (head(u, v)) {
                // the last step stays
                if (u < 1) c.e(u, P, v);
            } else if (u >= -3 && u <= 1 && v >= -1) c.b(u, P, v, "@floor");
            c.clear(u, P + 1, v, u, P + 3, v);
        }
        c.b(5, P + 1, 0, "bell[attachment=floor,facing=" + c.dir(1) + ",powered=false]");
        for (int u = -4; u <= 1; u++) for (int v = -2; v <= 4; v++) {
            boolean rim = u == -4 || v == -2 && u <= -1 || v == 4 || u >= -1 && v == 1 || u == -1 && v < 1;
            if (rim) c.b(u, P + 1, v, "polished_blackstone_brick_wall");
        }
        c.home();
    }

    /** Where the stair comes up, seen from the middle of its well. */
    private static boolean head(int u, int v) {
        return u <= -2 && u >= -3 && v >= -1 && v <= 3 || v >= 2 && v <= 3 && u >= -3 && u <= 1;
    }

    /** One tile of the star floor: rings of the heavens, eight rays, the moon's faces, and stars between them. */
    private static String star(int u, int v) {
        double r = Math.hypot(u, v), a = Math.atan2(u, v);
        long ring = Math.round(r);
        if (ring == 14 || ring == 7) return "gold_block";
        if (ring == 11 && Math.abs(Math.sin(a * 6)) > 0.35) return "chiseled_quartz_block";
        if (r < 2.3) return r < 1.2 ? "gold_block" : "smooth_quartz";
        if (r > 7 && r < 14 && (Math.abs(u) < 1 || Math.abs(v) < 1 || Math.abs(u) == Math.abs(v))) return r < 11 ? "gold_block" : "quartz_bricks";
        for (int k = 0; k < 8; k++) {
            double m = (k + 0.5) * Math.PI / 4, du = u - Math.sin(m) * 12.4, dv = v - Math.cos(m) * 12.4;
            if (Math.hypot(du, dv) < 1.3) return "smooth_quartz";
        }
        return r > 2.3 && Math.floorMod(u * 7 + v * 13, 23) == 0 ? "quartz_bricks" : Math.floorMod(u + v, 2) == 0 ? "polished_blackstone" : "polished_deepslate";
    }

    /** The plinth, the twenty-seven steps in the front groove, and the one iron door at their head. */
    private static void greatStair(SCanvas c, SShell s) {
        c.home();
        for (int u = -DAIS; u <= DAIS; u++) for (int v = -DAIS; v <= DAIS; v++) {
            double r = Math.hypot(u, v);
            if (r > DAIS || c.drawn(u, 0, v) != null && r < DAIS - 8) continue;
            boolean line = r > DAIS - 2 || Math.abs(r - (DAIS - 10)) < 0.8 || Math.floorMod((int) Math.round(Math.atan2(u, v) / Math.PI * 24), 6) == 0 && Math.abs(Math.sin(Math.atan2(u, v) * 24)) < 0.25;
            c.b(u, 0, v, r > DAIS - 1 ? "chiseled_polished_blackstone" : line ? "polished_blackstone" : "@floor");
            c.b(u, -1, v, "polished_deepslate");
        }
        int F = SPlan.HALL, face = (int) Math.round(SShell.core(s.half(F))), sill = face + 7, w = Math.min(6, (int) Math.floor(SShell.groove(s.half(F))) - 1);
        for (int v = face - 1; v <= sill; v++) for (int u = -w - 1; u <= w + 1; u++) {
            for (int y = 1; y <= F; y++) c.b(u, y, v, y == F ? "polished_blackstone" : "@core");
            if (v > face) for (int y = F + 1; y <= F + 26; y++) if (c.drawn(u, y, v) != null) c.e(u, y, v);
        }
        for (int k = 1; k <= STEPS; k++) {
            int v = sill + k, half = 2 * (F + 1) - k, y = half / 2 - (half % 2 == 0 ? 1 : 0);
            for (int u = -w - 1; u <= w + 1; u++) {
                boolean cheek = Math.abs(u) == w + 1;
                for (int d = 1; d < y; d++) c.b(u, d, v, "@core");
                if (cheek) {
                    c.b(u, y, v, "polished_blackstone_bricks");
                    c.b(u, y + 1, v, k % 9 == 0 ? "polished_blackstone" : "polished_blackstone_brick_wall");
                    if (k % 9 == 0) c.lamp(u, y + 2, v, false);
                } else {
                    c.b(u, y, v, half % 2 == 0 ? "polished_blackstone" : "polished_blackstone_slab[type=bottom,waterlogged=false]");
                    for (int d = 1; d <= 12; d++) if (c.drawn(u, y + d, v) != null) c.e(u, y + d, v);
                }
            }
        }
        // the door: as high as four men, of iron, its leaves folded back
        for (int v = face - 8; v <= face + 1; v++) for (int u = -4; u <= 4; u++) for (int y = 1; y <= 16; y++) {
            int a = Math.abs(u), arch = 14 - a * a / 2;
            if (a <= 2 && y <= arch) {
                if (c.drawn(u, F + y, v) != null) c.e(u, F + y, v);
            } else if (v > face - 7 && (a <= 3 && y <= arch + 2)) c.b(u, F + y, v, v == face + 1 ? "polished_blackstone" : "polished_basalt[axis=y]");
            if (y == 1 && a <= 2) c.b(u, F, v, "polished_deepslate");
        }
        for (int q = -1; q <= 1; q += 2) for (int v = face - 6; v <= face - 4; v++) for (int y = 1; y <= 12; y++) c.b(2 * q, F + y, v, y % 4 == 0 ? "chiseled_polished_blackstone" : "iron_block");
        hand(c, 0, F + 19, face + 1, 1);
        c.goal("foot of the tower", 0, 1, sill + STEPS + 2);
        c.goal("head of the great stair", 0, F + 1, sill - 1);
    }

    /** The white hand, flat on a wall that looks forward; {@code k} doubles its size. */
    static void hand(SCanvas c, int u, int y, int v, int k) {
        String[] rows = {"1.1.1..", "1.1.1.1", "1.1.1.1", "1111111", "1111111", "111111.", ".11111.", "..111.."};
        for (int i = 0; i < rows.length; i++) for (int j = 0; j < 7; j++) if (rows[i].charAt(j) == '1')
            c.box(u + (j - 3) * k, y + (7 - i) * k, v, u + (j - 3) * k + k - 1, y + (7 - i) * k + k - 1, v, "white_concrete");
    }

    /** What every level has: the chest that opens when the level is cleared, the bell of the lift, its name, and light. */
    private static void common(SCanvas c, SShell s, int l, int y) {
        int high = SPlan.TURN * c.p.turns;
        c.chest(-9, 1, 9, 2, l < 3 ? "level_low" : l < 7 ? "level_mid" : "level_high");
        c.b(-2, 1, -1, "bell[attachment=floor,facing=" + c.dir(0) + ",powered=false]");
        c.sign(4, 2, -2, 0, NAMES[l]);
        int R = s.hollow(y);
        for (int q = -1; q <= 1; q += 2) {
            chandelier(c, q * (R * 2 / 3), R / 2, high, R > 20 ? 3 : 1);
            chandelier(c, q * (R * 2 / 3), -R * 2 / 3, high, R > 20 ? 3 : 1);
            if (R > 20) chandelier(c, 0, q * R * 3 / 4, high, 3);
        }
    }

    /** A wheel of dark wood on a chain, with lanterns under its rim. */
    private static void chandelier(SCanvas c, int u, int v, int high, int r) {
        int y = Math.min(high - 6, 11);
        c.chain(u, y + 1, high - 1, v);
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
            double d = Math.hypot(a, b);
            if (d > r + 0.4 || d < r - 0.7 && a != 0 && b != 0) continue;
            c.b(u + a, y, v + b, "dark_oak_planks");
            if (d > r - 0.5 && (a == 0 || b == 0 || Math.abs(a) == Math.abs(b) && r > 1)) c.lamp(u + a, y - 1, v + b, true);
        }
    }

    private static void garrison(SCanvas c, int l, int R) {
        String g = "L" + l;
        String[] who = l < 3 ? new String[]{"foot", "foot", "sword", "foot", "archer", "tank", "foot", "sword"}
                : l < 6 ? new String[]{"foot", "sword", "archer", "sword", "crossbow", "tank", "foot", "sword"}
                : l < 9 ? new String[]{"sword", "sword", "archer", "tank", "crossbow", "sword", "tank"}
                : new String[]{"tank", "sword", "sword", "archer", "crossbow", "tank"};
        for (int i = 0; i < who.length; i++) {
            double a = (i + 0.5) / who.length * Math.PI * 1.5 - Math.PI * 0.75, r = R * (i % 2 == 0 ? 0.55 : 0.8);
            int u = (int) Math.round(Math.sin(a) * r), v = (int) Math.round(Math.cos(a) * r);
            // whoever would stand in the furniture steps aside
            for (int k = 0; k < 40 && !(stands(c, u, v) && !(Math.abs(u) <= 5 && v <= -2 && v >= -12)); k++) {
                u += k % 4 == 0 ? k / 4 + 1 : k % 4 == 2 ? -k / 4 - 1 : 0;
                v += k % 4 == 1 ? k / 4 + 1 : k % 4 == 3 ? -k / 4 - 1 : 0;
            }
            c.being(u, 1, v, who[i], g);
        }
    }

    private static boolean stands(SCanvas c, int u, int v) {
        String f = c.drawn(u, 0, v);
        return f != null && !f.equals("air") && open(c, u, 1, v) && open(c, u, 2, v);
    }

    static boolean open(SCanvas c, int u, int y, int v) {
        String s = c.drawn(u, y, v);
        return s == null || s.equals("air") || s.endsWith("carpet");
    }

    private static void carpet(SCanvas c, int u0, int v0, int u1, int v1, String colour) {
        for (int u = u0; u <= u1; u++) for (int v = v0; v <= v1; v++) if (open(c, u, 1, v) && c.drawn(u, 0, v) != null) c.b(u, 1, v, colour + "_carpet");
    }

    /** A pillar of bundled basalt from the floor to the vault. */
    private static void pillar(SCanvas c, int u, int v, int high) {
        for (int y = 1; y < high; y++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            boolean cap = y <= 2 || y >= high - 3;
            if (Math.abs(a) + Math.abs(b) == 2 && !cap) continue;
            c.b(u + a, y, v + b, cap ? "chiseled_polished_blackstone" : "polished_basalt[axis=y]");
        }
    }

    // ---- the middle of each hall ----

    private static void middle(SCanvas c, SShell s, int l, int y) {
        int R = s.hollow(y), high = SPlan.TURN * c.p.turns;
        if (l == 0) for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) pillar(c, a * (R - 3), b * (R - 3), high);
        if (R >= 18) for (int a = -1; a <= 1; a += 2) for (int v = 2; v <= R - 9; v += 9) pillar(c, a * 11, v, high);
        switch (l) {
            case 0 -> {
                carpet(c, -2, -1, 2, R + 6, "black");
                for (int a = -1; a <= 1; a += 2) for (int v = 4; v < R - 3; v += 9) brazier(c, a * 6, v);
                for (int q = 1; q <= 3; q += 2) {
                    c.at(0, y, 0, q);
                    for (int k = -4; k <= 3; k++) for (int h = 14; h <= 27; h++) if (!open(c, k, h, R + 1)) c.b(k, h, R + 1, "black_concrete");
                    if (!open(c, 0, 20, R + 1)) hand(c, 0, 17, R + 1, 1);
                }
                c.at(0, y, 0, 0);
            }
            case 1 -> {
                for (int a = -1; a <= 1; a += 2) for (int v = 0; v <= R - 8; v += 3) stand(c, a * 6, v);
                for (int v = 2; v <= R - 8; v += 4) table(c, 0, v, 2);
                rackWall(c, -4, R - 3, 9, 2, "iron_sword,iron_spear,iron_axe", "shield,bow,crossbow");
            }
            case 2 -> {
                for (int a = -1; a <= 1; a += 2) for (int v = 0; v <= R - 8; v += 4) crates(c, a * 7, v, 2);
                crane(c, 0, 9, high);
            }
            case 3 -> {
                c.b(0, 1, 9, "enchanting_table");
                for (int u = -2; u <= 2; u++) for (int k = 1; k <= 2; k++) {
                    c.b(u, k, 11, "bookshelf");
                    if (Math.abs(u) == 2) for (int v = 9; v <= 10; v++) c.b(u, k, v, "bookshelf");
                }
                for (int a = -1; a <= 1; a += 2) {
                    c.facing(a * 6, 1, 4, "anvil", 0);
                    c.facing(a * 6, 1, 7, "anvil", 0);
                    c.b(a * 8, 1, 5, "smithing_table");
                }
                c.chest(7, 1, -4, 3, "smith");
            }
            case 4 -> {
                table(c, 0, 6, 5);
                table(c, 0, 10, 5);
                brazier(c, 7, 2);
                brazier(c, -7, 2);
                carpet(c, -7, 4, 7, 12, "gray");
            }
            case 5 -> {
                c.b(0, 1, 7, "lectern[facing=" + c.dir(2) + ",has_book=true]#book");
                for (int a = -1; a <= 1; a += 2) {
                    c.b(2 * a, 1, 7, "candle[candles=3,lit=true]");
                    for (int v = 2; v <= R - 3; v += 4) shelves(c, a * 7, v, 2, 0, 5);
                }
                carpet(c, -2, 1, 2, R - 2, "purple");
            }
            case 6 -> {
                for (int a = -1; a <= 1; a += 2) for (int v = 1; v <= 9; v += 2) {
                    c.b(a * 7, 1, v, "crafting_table");
                    c.barrel(a * 8, 1, v, a > 0 && v == 5 ? "rockets" : null);
                }
                c.b(-3, 1, 7, "cartography_table");
                c.b(3, 1, 7, "loom[facing=" + c.dir(2) + "]");
                c.rack(0, 2, R, 2, "firework_rocket,paper,gunpowder");
            }
            case 7 -> {
                c.box(-2, 1, 5, 2, 1, 7, "dark_oak_slab[type=top,waterlogged=false]");
                c.b(0, 2, 6, "candle[candles=4,lit=true]");
                c.b(-6, 1, 3, "cartography_table");
                c.b(-6, 1, 5, "cartography_table");
                c.chest(7, 1, -6, 3, "study");
                // what the sorcerer wrote down for himself
                c.b(4, 1, 8, "dark_oak_planks");
                c.sign(4, 1, 9, 0, "Behind the cells|knock where the|wall is smooth");
                c.b(-4, 1, 8, "dark_oak_planks");
                c.sign(-4, 1, 9, 0, "Under the wheels|the circlet lies|where no lamp is");
                c.b(0, 1, 9, "dark_oak_planks");
                c.sign(0, 1, 10, 0, "The casket:|past the cages|in the lab. EMPTY");
                carpet(c, -5, 2, 5, 11, "blue");
            }
            case 8 -> {
                for (int a = -1; a <= 1; a += 2) for (int v = 1; v <= 9; v += 4) {
                    c.being(7 * a, 1, v, "stand", "things");
                    c.facing(9 * a, 1, v, "chest[type=single,", a > 0 ? 3 : 1);
                }
            }
            default -> throne(c, high);
        }
    }

    private static void throne(SCanvas c, int high) {
        // the dais stands against the front of the drum
        c.box(-4, 1, 9, 4, 1, 12, "polished_blackstone");
        for (int u = -4; u <= 4; u++) c.step(u, 1, 8, "polished_blackstone", 0);
        for (int y = 2; y <= 22; y++) {
            int w = y < 12 ? 2 : y < 18 ? 1 : 0;
            for (int u = -w; u <= w; u++) c.b(u, y, 12, Math.abs(u) == w ? "polished_blackstone" : "black_concrete");
        }
        for (int a = -1; a <= 1; a += 2) for (int y = 2; y <= 12; y++) c.b(a * 4, y, 12, y == 12 ? "polished_blackstone_wall" : "polished_basalt[axis=y]");
        c.b(0, 2, 11, c.stairs("polished_blackstone", 0, false));
        for (int a = -1; a <= 1; a += 2) c.b(a, 2, 11, "polished_blackstone_wall");
        hand(c, 0, 5, 11, 1);
        for (int y = 2; y <= 4; y++) c.b(0, y == 2 ? 2 : y, y == 2 ? 11 : 12, y == 2 ? c.stairs("polished_blackstone", 0, false) : "black_concrete");
        for (int a = -1; a <= 1; a += 2) for (int v = -2; v <= 6; v += 8) {
            c.box(9 * a, 1, v, 9 * a, high - 1, v, "polished_basalt[axis=y]");
            c.b(9 * a, 1, v, "chiseled_polished_blackstone");
        }
        carpet(c, -1, -1, 1, 7, "black");
    }

    private static void brazier(SCanvas c, int u, int v) {
        c.b(u, 1, v, "polished_blackstone_wall");
        c.b(u, 2, v, "soul_sand");
        c.b(u, 3, v, "soul_fire");
    }

    private static void table(SCanvas c, int u, int v, int half) {
        for (int a = -half; a <= half; a++) c.b(u + a, 1, v, "dark_oak_slab[type=top,waterlogged=false]");
        for (int a = -half; a <= half; a += 2) c.b(u + a, 1, v + 1, c.stairs("dark_oak", 0, false));
        c.b(u, 2, v, "candle[candles=3,lit=true]");
    }

    static void stand(SCanvas c, int u, int v) {
        c.being(u, 1, v, "stand", "things");
    }

    /** A low wall of planks with shelves of gear on its front. */
    static void rackWall(SCanvas c, int u, int v, int wide, int faces, String low, String high) {
        int o = faces == 2 ? -1 : 1;
        for (int k = 0; k < wide; k++) {
            c.box(u + k, 1, v, u + k, 3, v, k == 0 || k == wide - 1 ? "dark_oak_log[axis=y]" : "@plank");
            if (k == 0 || k == wide - 1) continue;
            c.rack(u + k, 2, v + o, faces, low);
            c.rack(u + k, 3, v + o, faces, high);
        }
    }

    private static void crates(SCanvas c, int u, int v, int wide) {
        for (int a = 0; a < wide; a++) for (int b = 0; b < 2; b++) {
            int h = 1 + (int) (c.rnd(u + a, v + b, 71) * 3);
            for (int y = 1; y <= h; y++) c.b(u + a, y, v + b, c.rnd(u + a + y, v + b, 72) < 0.35 ? "spruce_planks" : "barrel[facing=up,open=false]" + (y == h && c.rnd(u + a, v + b, 73) < 0.12 ? "#loot/stores" : ""));
        }
    }

    private static void crane(SCanvas c, int u, int v, int high) {
        c.chain(u, 9, high - 1, v);
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) c.b(u + a, 8, v + b, "@plank");
        c.barrel(u + 1, 9, v, "stores");
        c.barrel(u - 1, 9, v, null);
    }

    private static void shelves(SCanvas c, int u, int v, int half, int deep, int tall) {
        for (int a = -half; a <= half; a++) for (int y = 1; y <= tall; y++) c.b(u + a, y, v, y == tall ? "dark_oak_slab[type=bottom,waterlogged=false]" : "@books");
    }

    // ---- the four bays in the piers ----

    private static void bays(SCanvas c, SShell s, int l, int y) {
        int high = SPlan.TURN * c.p.turns, m = s.mid(y), r = s.bay(y);
        // the piers lean in: nothing stands where the wall will be a little higher up
        int lean = s.mid(y + 6) + s.bay(y + 6);
        r = Math.min(r, lean - m) - 1;
        for (int q = 0; q < 4; q++) {
            c.at(0, y, 0, q);
            lamps(c, s, y, m, r);
            switch (l) {
                case 0 -> {
                    for (int a = -r + 4; a <= r - 5; a += 9) for (int b = -r + 2; b <= r - 2; b += 5) table(c, m + a + 2, m + b, 2);
                    brazier(c, m + r, m + r);
                }
                case 1 -> {
                    for (int b = -r + 1; b <= r - 1; b += 6) {
                        rackWall(c, m - r + 2, m + b, 2 * r - 3, 0, b % 4 == 0 ? "iron_sword,iron_axe,iron_spear" : "iron_helmet,iron_chestplate,iron_boots", "shield,bow,crossbow");
                        for (int a = -r + 3; a <= r - 2; a += 4) if (b + 3 <= r) stand(c, m + a, m + b + 3);
                    }
                    c.chest(m + r, 1, m + r, 2, "armory");
                }
                case 2 -> {
                    for (int a = -r; a <= r - 1; a += 5) for (int b = -r; b <= r - 1; b += 4) crates(c, m + a, m + b, 3);
                }
                case 3 -> {
                    for (int a = -r + 1; a <= r - 1; a += 4) for (int b = -r + 1; b <= r - 1; b += 4) switch (Math.floorMod(a * 3 + b + q, 7)) {
                        case 0 -> c.facing(m + a, 1, m + b, "anvil", 0);
                        case 1 -> c.b(m + a, 1, m + b, "smithing_table");
                        case 2 -> c.facing(m + a, 1, m + b, "blast_furnace", 2);
                        case 3 -> c.facing(m + a, 1, m + b, "grindstone[face=floor,", 0);
                        case 4 -> c.b(m + a, 1, m + b, "water_cauldron[level=3]");
                        case 5 -> stand(c, m + a, m + b);
                        default -> c.barrel(m + a, 1, m + b, a == b ? "forge" : null);
                    }
                }
                case 4 -> {
                    for (int a = -r + 1; a <= r - 2; a += 4) for (int b = -r + 1; b <= r - 2; b += 4) {
                        c.bed(m + a, 1, m + b, 0, q % 2 == 0 ? "black" : "gray");
                        c.barrel(m + a + 1, 1, m + b + 1, c.rnd(m + a, m + b, 74) < 0.1 ? "stores" : null);
                    }
                }
                case 5 -> {
                    for (int b = -r + 1; b <= r; b += 4) shelves(c, m, m + b, r - 2, 0, 7);
                }
                case 6 -> {
                    for (int b = -r + 1; b <= r; b += 4) for (int a = -r + 1; a <= r - 1; a += 2) {
                        if (Math.floorMod(a + b, 3) == 0) c.b(m + a, 1, m + b, "crafting_table");
                        else c.barrel(m + a, 1, m + b, null);
                    }
                    c.sign(m, 1, m + r + 1 - 1, 2, q == 0 ? "Gunpowder" : q == 1 ? "Paper" : q == 2 ? "Sticks" : "Stars");
                    c.b(m, 1, m + r, "barrel[facing=up,open=false]#loot/rockets");
                    c.sign(m, 1, m + r - 1, 2, q == 0 ? "Gunpowder" : q == 1 ? "Paper" : q == 2 ? "Sticks" : "Stars");
                }
                case 7 -> {
                    for (int b = -r + 1; b <= r; b += 3) {
                        c.b(m - r + 1, 1, m + b, b % 2 == 0 ? "brewing_stand" : "water_cauldron[level=3]");
                        c.b(m + r, 1, m + b, b % 2 == 0 ? "cartography_table" : "bookshelf");
                    }
                    shelves(c, m, m + r, r - 3, 0, 6);
                }
                default -> {
                    if (q == 1) seeing(c, m, r);
                    else for (int b = -r + 2; b <= r - 1; b += 4) {
                        stand(c, m, m + b);
                        c.barrel(m + r, 1, m + b, null);
                    }
                }
            }
        }
    }

    private static void lamps(SCanvas c, SShell s, int y, int m, int r) {
        int high = SPlan.TURN * c.p.turns, at = Math.min(high - 5, 9);
        int n = r > 12 ? 2 : 1, o = r > 12 ? r / 2 : 0;
        for (int a = 0; a < n; a++) for (int b = 0; b < n; b++) {
            int u = m + (a == 0 ? -o : o), v = m + (b == 0 ? -o : o), t = at;
            while (t < high - 1 && open(c, u, t + 1, v)) c.b(u, ++t, v, "iron_chain[axis=y]");
            c.fireLamp(u, at, v, true);
        }
    }

    /** A round table of black stone under a veil of chains, and on it the stone that sees far. */
    private static void seeing(SCanvas c, int m, int r) {
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (Math.hypot(a, b) < 2.5) c.b(m + a, 0, m + b, Math.hypot(a, b) > 1.6 ? "gold_block" : "black_concrete");
        c.b(m, 1, m, "chiseled_polished_blackstone");
        c.b(m, 2, m, "polished_blackstone_wall");
        c.b(m, 3, m, "heavy_core[waterlogged=false]");
        for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) c.b(m + 2 * a, 1, m + 2 * b, "candle[candles=2,lit=true]");
        c.sign(m, 1, m - 1, 2, "The stone sees|farther than|its master");
    }
}
