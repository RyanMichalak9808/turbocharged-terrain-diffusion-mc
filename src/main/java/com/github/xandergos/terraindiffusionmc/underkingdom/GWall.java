package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The outer wall: one ring at a fixed radius with its walkway at one level all the way round, cut into arcs that are
 * built on their own. An arc writes only the columns whose angle it owns, so neighbours meet without gap or overlap.
 * Towers stand on the joints and the great gate fills the arc left open for it.
 */
final class GWall {
    static final int ARCS = 72, TOWERS = 36;
    static final int IN = -5, OUT = 5, W = GPlan.WALK;
    /** Half width of the gatehouse. */
    static final int GATE_U = 48;

    private GWall() {
    }

    static void layout(GPlan p) {
        int R = p.Rw;
        for (int i = 0; i < ARCS; i++) {
            double a0 = 2 * Math.PI * i / ARCS, a1 = 2 * Math.PI * (i + 1) / ARCS;
            double u0 = 1e9, u1 = -1e9, v0 = 1e9, v1 = -1e9;
            for (int k = 0; k <= 8; k++) for (int s = -1; s <= 1; s += 2) {
                double a = a0 + (a1 - a0) * k / 8, r = R + s * 11;
                u0 = Math.min(u0, Math.sin(a) * r);
                u1 = Math.max(u1, Math.sin(a) * r);
                v0 = Math.min(v0, Math.cos(a) * r);
                v1 = Math.max(v1, Math.cos(a) * r);
            }
            int arc = i;
            p.add(GPart.local(p, "wall arc", 0, 0, 0, (int) Math.floor(u0) - 1, (int) Math.floor(v0) - 1, (int) Math.ceil(u1) + 1, (int) Math.ceil(v1) + 1, false, c -> arc(c, arc)));
        }
        for (int k = 1; k < TOWERS; k++) {
            double a = 2 * Math.PI * k / TOWERS;
            boolean great = k % 3 == 0;
            int tu = (int) Math.round(Math.sin(a) * R), tv = (int) Math.round(Math.cos(a) * R), n = k;
            p.add(GPart.local(p, great ? "great watchtower" : "wall tower", tu, tv, 0, 24, 24, false, c -> tower(c, tu, tv, great, n)));
        }
        GBallista.layout(p);
        p.add(GPart.local(p, "great gate", 0, R, 0, -GATE_U - 6, -30, GATE_U + 6, 82, false, GGate::gate));
        p.add(GPart.local(p, "inner gate", 0, R, 0, -46, -GGate.INNER - 16, 46, -14, false, GGate::inner));
        // lone watchtowers on the open ground
        int[][] posts = {{326, 96}, {-352, 214}, {356, -170}, {-70, -404}, {-372, -96}, {300, 300}};
        for (int[] t : posts) p.add(GPart.local(p, "watchtower", t[0], t[1], 0, 12, 12, true, c -> outpost(c)));
    }

    // ---- wall ----

    static void arc(GCanvas c, int arc) {
        GPlan p = c.p;
        int R = p.Rw;
        double a0 = 2 * Math.PI * arc / ARCS, a1 = 2 * Math.PI * (arc + 1) / ARCS;
        int lo = R - 11, hi = R + 12;
        double mid = (a0 + a1) / 2;
        int cu = (int) Math.round(Math.sin(mid) * R), cv = (int) Math.round(Math.cos(mid) * R);
        for (int u = cu - 40; u <= cu + 40; u++) for (int v = cv - 40; v <= cv + 40; v++) {
            double r = Math.hypot(u, v);
            if (r < lo || r > hi) continue;
            double a = Math.atan2(u, v);
            if (a < 0) a += 2 * Math.PI;
            if (Math.min(ARCS - 1, (int) (a / (2 * Math.PI) * ARCS)) != arc) continue;
            if (v > 0 && Math.abs(u) <= GATE_U) continue;
            column(c, u, v, r - R, a);
        }
    }

    /** Half the thickness of the reinforced heart of the wall that no pick gets through: three blocks in all. */
    static final double CORE = 1.5;

    /** How deep the heart goes under the plaza, so that nobody digs a way under the wall. */
    static final int ROOT = 64;

    /** The lowest block of the heart in the frame of a canvas on the plaza's level: never into the floor of the world. */
    static int p0(GCanvas c) {
        return Math.max(-ROOT, c.p.minY + 6 - c.p.F);
    }

    /** Bays per full circle; each bay is a buttress and a recessed blind arch. */
    static final int BAYS = 288;

    /** One column of the wall; {@code d} is the distance outward from its centre line. */
    private static void column(GCanvas c, int u, int v, double d, double a) {
        double bay = a / (2 * Math.PI) * BAYS;
        double t = (bay - Math.floor(bay)) * (2 * Math.PI * c.p.Rw / BAYS);
        double len = 2 * Math.PI * c.p.Rw / BAYS;
        boolean pier = t < 3;
        double off = t - 3 - (len - 3) / 2;
        int g = c.ground(u, v);
        int id = (int) Math.floor(d);
        double foot = d > 0 ? 1.0 : 0.6;
        for (int y = p0(c); y < g - 6 && Math.abs(d) <= CORE; y++) c.b(u, y, v, "reinforced_deepslate");
        for (int y = g - 6; y <= W; y++) {
            double batter = foot * 4 * Math.max(0, 1 - Math.max(0, y) / 16.0);
            double out = OUT + batter + (pier ? 2 : 0), in = IN - batter - (pier ? 1.5 : 0);
            if (d > out || d < in) continue;
            // blind arches between the buttresses
            boolean niche = !pier && y > 5 && y < 28 && (d > OUT - 0.8 && d > 0 || d < IN + 0.8 && d < 0) && GCanvas.arch(off, y - 6, (len - 3) / 2 - 1, 13);
            if (niche && y > 17) continue;
            String m = y == 16 || y == 31 ? "polished_tuff" : y == 30 ? "chiseled_deepslate" : niche ? "tuff_bricks" : y < 5 ? "@rough" : "@wall";
            // tall lights in the back of every blind arch, warm toward the kingdom and pale toward the outside, and one low in each buttress
            boolean slit = !pier && Math.abs(off) < 1.1 && y > 18 && y < 25 && (d > OUT - 1.9 && d <= OUT - 0.8 || d < IN + 1.9 && d >= IN + 0.8);
            if (slit) m = d > 0 ? y == 18 || y == 24 ? "polished_blackstone" : "sea_lantern" : "shroomlight";
            if (pier && Math.abs(t - 1.5) < 0.6 && (y == 9 || y == 10) && (d > out - 1.1 || d < in + 1.1)) m = d > 0 ? "sea_lantern" : "shroomlight";
            if (Math.abs(d) <= CORE && y < W - 1) m = "reinforced_deepslate";
            c.b(u, y, v, m);
        }
        // walkway and parapets on corbels
        if (d >= IN - 2 && d <= OUT + 3) {
            c.b(u, W, v, Math.abs(d) < 1 ? "polished_blackstone_bricks" : "polished_deepslate");
            if (d > OUT + 1 || d < IN - 1) c.b(u, W - 1, v, P.slab("deepslate_bricks", true));
            else if (d > OUT || d < IN) c.b(u, W - 1, v, "deepslate_bricks");
            for (int y = W + 1; y <= W + 5; y++) c.e(u, y, v);
            boolean outer = d > OUT + 1.5, inner = d < IN - 0.9;
            if (outer) {
                boolean merlon = (int) Math.floor(t / 2.8) % 2 == 0;
                c.b(u, W + 1, v, "deepslate_bricks");
                if (merlon) {
                    c.b(u, W + 2, v, "deepslate_bricks");
                    c.b(u, W + 3, v, "polished_blackstone_brick_slab[type=bottom]");
                }
            } else if (inner) {
                c.b(u, W + 1, v, "deepslate_brick_wall");
            }
        }
        // soul lanterns: on the merlon of every second bay and hanging under the corbels of the inner side
        if (pier && Math.abs(t - 1.5) < 0.5) {
            if (Math.floorMod((int) bay, 2) == 0 && id == IN - 2) c.lamp(u, W + 2, v, true, false);
            if (id == OUT + 1 && Math.floorMod((int) bay, 2) == 1) c.lamp(u, W + 1, v, true, false);
        }
    }

    // ---- towers on the wall ----

    static final double TR = 11.4, GR = 15.4;
    /** Level of the fighting deck that runs round every tower. */
    static final int DECK = W + 24;

    /** How far a pillar spreads where it meets the rock, {@code left} blocks under the roof. */
    static double flare(double left) {
        double t = Math.max(0, 1 - left / 18);
        return 6.5 * t * t;
    }

    /** The floor of the room a height is in: the ground floor is ten blocks high, all others eight, with the walkway and the fighting deck among them. */
    static int storey(int y) {
        return y < 10 ? 0 : 10 + (y - 10) / 8 * 8;
    }

    /** The stair of a tower from the ground to {@code last}: one full turn to every floor, so that it is level with each of them on the same side. */
    static void stairwell(GCanvas c, int cu, double core, int last, double turn) {
        c.spiral(cu, 0, 1.1, core, 0, 10, 10, turn, "polished_tuff");
        c.spiral(cu, 0, 1.1, core, 10, last, 8, turn, "polished_tuff");
        // a lantern under the middle step of every turn, high over the flight below
        int u = cu + (int) Math.round(-2.4 * Math.cos(turn * 2 * Math.PI)), v = (int) Math.round(-2.4 * Math.sin(turn * 2 * Math.PI));
        for (int y = 0; y < last; y = y == 0 ? 10 : y + 8) {
            int step = y + (y == 0 ? 5 : 4) + 1;
            for (int k = 0; k <= 1; k++) if (c.full(u, step - k, v)) {
                c.b(u, step - k, v, "polished_tuff_slab[type=double]");
                c.lamp(u, step - k - 1, v, false, true);
                break;
            }
        }
    }

    /** Whether a point of the wall round a stair is in the doorway on the side where the stair is level with the floors. */
    static boolean landing(int u, int v, double turn) {
        double cos = Math.cos(turn * 2 * Math.PI), sin = Math.sin(turn * 2 * Math.PI);
        return u * cos + v * sin > 0 && Math.abs(-u * sin + v * cos) <= 1.3;
    }

    /**
     * A tower that is also a pillar of the cavern: every column of it goes on into the rock above. The stair inside reaches the
     * walkway, the fighting deck round the outside and a lookout under the roof, and on every floor it opens into a furnished
     * room that runs round it. Every third tower is a garrison with wider rooms.
     */
    static void tower(GCanvas c, int tu, int tv, boolean great, int n) {
        double R = great ? GR : TR, core = great ? 5.4 : 3.9;
        double back = Math.atan2(-tv, -tu), turn = Math.atan2(-tu, tv) / (2 * Math.PI);
        int g = c.ground(0, 0), ri = (int) Math.floor(R + 7), low = 400;
        for (int u = -ri; u <= ri; u++) for (int v = -ri; v <= ri; v++) if (Math.hypot(u, v) <= R + 1) low = Math.min(low, c.roof(u, v));
        int top = Math.max(DECK + 5, low - 6);
        for (int u = -ri; u <= ri; u++) for (int v = -ri; v <= ri; v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u);
            int roof = c.roof(u, v);
            if (d > R + 6.5) continue;
            double rel = Math.abs(Math.atan2(Math.sin(a - back), Math.cos(a - back)));
            // the walkway runs through at right angles to the way back to the city
            double along = Math.abs(rel - Math.PI / 2);
            boolean reached = false;
            if (d > R - 1.7 && d <= R - 0.8) for (int y = p0(c); y < g - 3; y++) c.b(u, y, v, "reinforced_deepslate");
            for (int y = g - 3; y <= Math.max(roof, top + 1); y++) {
                double batter = 3.2 * Math.max(0, 1 - Math.max(0, y) / 14.0), rough = y > top - 14 ? 1.6 * (c.p.n2((c.x(u, v) + y) / 4.0, (c.z(u, v) - y) / 4.0, 151) - 0.5) : 0;
                double out = R + batter + (y > DECK + 6 ? flare(roof - y) + rough : 0);
                if (d > out) continue;
                reached = y >= roof - 1;
                boolean shell = d > R - 2.6, inCore = d <= core, wallCore = !inCore && d <= core + 1.3;
                int storey = y - storey(y);
                if (!shell && y > 0 && y <= top) {
                    if (inCore) {
                        c.e(u, y, v);
                        continue;
                    }
                    if (wallCore) {
                        // a door from the stair to every room, where the stair is level with the floor
                        boolean way = storey >= 1 && storey <= 3 && landing(u, v, turn) && storey(y) < top - 5;
                        if (way) c.e(u, y, v);
                        else c.b(u, y, v, storey == 0 ? "polished_tuff" : "@wall");
                        continue;
                    }
                    if (storey == 0 && y < top - 5) c.b(u, y, v, "@floor");
                    else c.e(u, y, v);
                    continue;
                }
                double lat = d * Math.sin(Math.min(rel, Math.PI / 2)), side = d * Math.sin(Math.min(along, Math.PI / 2));
                boolean door = y >= 1 && y < 8 && GCanvas.arch(lat, y - 1, 1.4, 2) && rel < 1;
                boolean pass = y > W && y < W + 7 && GCanvas.arch(side, y - W - 1, 1.4, 2) && along < 1;
                boolean deck = y > DECK && y < DECK + 6 && (GCanvas.arch(lat, y - DECK - 1, 1.1, 2) && (rel < 1 || rel > 2.1));
                double slit = a * (great ? 6 : 4) / Math.PI + 0.5;
                boolean window = y > 6 && y < Math.min(top - 2, roof - 4) && storey >= 3 && storey <= 6 && Math.abs(slit - Math.rint(slit)) < (great ? 0.07 : 0.09) && along > 0.4;
                if (y <= top && (door || pass || deck)) c.e(u, y, v);
                else if (window) c.b(u, y, v, d > R - 1.6 ? (rel < 1.2 ? "orange_stained_glass" : "light_blue_stained_glass") : rel < 1.2 ? "shroomlight" : "sea_lantern");
                else if (y <= DECK && d > R - 1.7 && d <= R - 0.8) c.b(u, y, v, "reinforced_deepslate");
                else c.b(u, y, v, y <= 0 ? "@floor" : y > top + 1 && d > R - 1 + rough ? "@wild" : y % 24 == 0 ? "polished_tuff" : y % 24 == 23 ? "chiseled_tuff_bricks" : y < 5 ? "@rough" : y > top - 5 ? "@rough" : "@wall");
            }
            // into the rock itself, however far above the measured roof it is
            if (reached) c.up(c.x(u, v), c.y(Math.max(roof, top + 1)), c.z(u, v), "deepslate");
        }
        // the stair winds from the ground through the walkway level and the deck to the lookout
        double ri2 = core;
        c.ring(0, 1, top - 1, 0, -1, 1.1, "polished_blackstone_bricks");
        int last = DECK + (top - 6 - DECK) / 8 * 8;
        stairwell(c, 0, ri2, last, turn);
        landing(c, 0, 0, ri2, W, turn);
        passage(c, R, core, back);
        landing(c, 0, 0, ri2, DECK, turn);
        if (last > DECK) landing(c, 0, 0, ri2, last, turn);
        for (int y = 0, k = 0; y < top - 5; y = storey(y + 10), k++) {
            int level = y;
            quarters(c, y, core + 1.3, R - 2.6, y == 0 || y == W ? GUARD : k + n, Math.min(y == 0 ? 10 : 8, top + 1 - y), n, (u, v) -> {
                // the ways through: to the city, along the wall, out to the deck
                double in = u * Math.cos(back) + v * Math.sin(back), side = Math.abs(-u * Math.sin(back) + v * Math.cos(back));
                return level == 0 ? in < 0 || side > 3 : level == W ? Math.abs(in) > 3 : level != DECK || side > 3;
            });
        }
        fighting(c, R, DECK, great ? 12 : 8);
        // a guard's chest on the walkway landing
        double cr = core - 1.4;
        int cu = (int) Math.round(Math.cos(back) * cr), cv = (int) Math.round(Math.sin(back) * cr);
        c.b(cu, W, cv, "polished_tuff");
        c.chest(cu, W + 1, cv, 0, great || n % 2 == 0 ? "watch" : "tower");
        for (int k = 2; k <= 3; k++) c.e(cu, W + k, cv);
    }

    /** The walkway through a garrison tower: a straight vaulted way on both sides of the stair. */
    private static void passage(GCanvas c, double R, double core, double back) {
        for (int u = -16; u <= 16; u++) for (int v = -16; v <= 16; v++) {
            double d = Math.hypot(u, v);
            if (d > R - 2.6 || d < 1.2) continue;
            double off = Math.abs(u * Math.cos(back) + v * Math.sin(back));
            if (off > 1.6) continue;
            if (d > core) c.b(u, W, v, "@floor");
            // the wall round the stair stays whole: its doorway is on the side where the stair is level
            for (int y = 1; y <= 4; y++) if (d > core + 1.3) c.e(u, W + y, v);
        }
    }

    /** The room where the watch stands, on the ground floor and at the walkway; the other kinds of rooms are numbered from 0. */
    static final int GUARD = 100, ROOMS = 8;
    private static final String[] COLOURS = {"red", "blue", "green", "gray", "purple", "cyan"};

    /**
     * One floor of a tower, {@code h} blocks high, in a ring round the stair: everything stands along the outer wall, so that
     * there is always a way round. {@code free} says where the floor is not needed for a way through.
     */
    static void quarters(GCanvas c, int y, double in, double out, int kind, int h, int tower, java.util.function.BiPredicate<Integer, Integer> free) {
        int r = (int) Math.ceil(out), room = kind == GUARD ? GUARD : Math.floorMod(kind, ROOMS);
        String colour = COLOURS[Math.floorMod(tower, COLOURS.length)];
        java.util.List<int[]> wall = new java.util.ArrayList<>();
        for (int u = -r; u <= r; u++) for (int v = -r; v <= r; v++) {
            double d = Math.hypot(u, v);
            if (d > out || d <= in) continue;
            boolean across = Math.abs(u) > Math.abs(v);
            if (Math.hypot(across ? u + Integer.signum(u) : u, across ? v : v + Integer.signum(v)) > out) wall.add(new int[]{u, v});
            else if (d < in + 2.2 && d > in + 0.7 && room != 5 && room != 4) c.b(u, y + 1, v, colour + "_carpet");
        }
        wall.sort(java.util.Comparator.comparingDouble(a -> Math.atan2(a[1], a[0])));
        boolean chest = false;
        for (int i = 0; i < wall.size(); i++) {
            int u = wall.get(i)[0], v = wall.get(i)[1];
            if (!free.test(u, v)) continue;
            // the way into the room, and to the wall behind
            int to = Math.abs(u) > Math.abs(v) ? u > 0 ? 3 : 1 : v > 0 ? 2 : 0, out1 = to + 2 & 3;
            String[] stack = switch (room) {
                case GUARD -> switch (i % 9) {
                    case 0 -> new String[]{"polished_blackstone", rack(c, to, "iron_sword,shield,iron_spear")};
                    case 1 -> new String[]{"polished_blackstone", rack(c, to, "crossbow,arrow,bow")};
                    case 3 -> new String[]{"polished_tuff_stairs[facing=" + c.dir(out1) + ",half=bottom,shape=straight]"};
                    case 4 -> new String[]{"polished_tuff_stairs[facing=" + c.dir(out1) + ",half=bottom,shape=straight]"};
                    case 6 -> new String[]{"barrel[facing=up,open=false]#plain", "lantern[hanging=false]"};
                    case 8 -> i == 8 ? new String[]{"polished_blackstone", "bell[attachment=floor,facing=" + c.dir(to) + ",powered=false]"} : new String[]{"polished_deepslate_wall", "decorated_pot[facing=" + c.dir(to) + "]"};
                    default -> null;
                };
                case 0 -> switch (i % 4) {
                    case 0 -> {
                        int fu = u + (to == 1 ? 1 : to == 3 ? -1 : 0), fv = v + (to == 0 ? 1 : to == 2 ? -1 : 0);
                        c.bed(fu, y + 1, fv, out1, colour);
                        yield null;
                    }
                    case 2 -> new String[]{"barrel[facing=up,open=false]#" + (i % 16 == 2 ? "loot/barrel" : "plain"), i % 8 == 2 ? "candle[candles=2,lit=true]" : "potted_blue_orchid"};
                    default -> null;
                };
                case 1 -> switch (i % 6) {
                    case 0, 1 -> new String[]{"polished_blackstone", rack(c, to, i % 12 < 6 ? "iron_sword,iron_axe,iron_spear" : "iron_helmet,iron_chestplate,iron_boots"), rack(c, to, i % 12 < 6 ? "shield,mace,shield" : "chainmail_helmet,chainmail_chestplate,chainmail_leggings")};
                    case 3 -> new String[]{i % 12 < 6 ? "smithing_table" : "anvil[facing=" + c.dir(to + 1) + "]"};
                    case 4 -> new String[]{i % 12 < 6 ? "grindstone[face=floor,facing=" + c.dir(to) + "]" : "blast_furnace[facing=" + c.dir(to) + ",lit=true]"};
                    default -> null;
                };
                case 2 -> switch (i % 7) {
                    case 0 -> new String[]{"smoker[facing=" + c.dir(to) + ",lit=true]", "polished_blackstone_brick_wall"};
                    case 1 -> new String[]{"water_cauldron[level=3]"};
                    case 2 -> new String[]{"barrel[facing=up,open=false]#" + (i % 14 == 2 ? "loot/barrel" : "plain"), "cake[bites=0]"};
                    case 4 -> new String[]{"dark_oak_stairs[facing=" + c.dir(out1) + ",half=bottom,shape=straight]"};
                    case 5 -> new String[]{"dark_oak_slab[type=top]", "candle[candles=3,lit=true]"};
                    case 6 -> new String[]{"dark_oak_stairs[facing=" + c.dir(out1) + ",half=bottom,shape=straight]"};
                    default -> null;
                };
                case 3 -> switch (i % 8) {
                    case 0, 1, 2 -> new String[]{"bookshelf", "bookshelf", i % 8 == 1 ? "lantern[hanging=false]" : "dark_oak_slab[type=bottom]"};
                    case 4 -> new String[]{"cartography_table", null, rack(c, to, "map,compass,spyglass")};
                    case 5 -> new String[]{"dark_oak_slab[type=top]", "candle[candles=2,lit=true]"};
                    case 6 -> new String[]{"lectern[facing=" + c.dir(to) + ",has_book=false]"};
                    default -> null;
                };
                case 4 -> switch (i % 7) {
                    case 0 -> new String[]{"hay_block[axis=y]", "target"};
                    case 1 -> new String[]{"fletching_table", rack(c, to, "bow,arrow,crossbow")};
                    case 2, 3 -> new String[]{"barrel[facing=up,open=false]#" + (i % 14 == 2 ? "loot/barrel" : "plain"), "barrel[facing=" + c.dir(to) + ",open=false]#plain", i % 7 == 3 ? "lantern[hanging=false]" : null};
                    case 5 -> new String[]{"polished_blackstone", rack(c, to, "arrow,spectral_arrow,arrow"), rack(c, to, "bow,crossbow,bow")};
                    default -> null;
                };
                case 5 -> switch (i % 9) {
                    case 0 -> new String[]{"hay_block[axis=y]", "hay_block[axis=" + c.axis('u') + "]"};
                    case 1 -> new String[]{"hay_block[axis=" + c.axis('v') + "]"};
                    case 3 -> new String[]{"barrel[facing=" + c.dir(to) + ",open=false]#plain", "barrel[facing=" + c.dir(to) + ",open=false]#plain", "barrel[facing=" + c.dir(to) + ",open=false]#plain"};
                    case 4 -> new String[]{"barrel[facing=up,open=false]#" + (i < 9 ? "loot/farm" : "plain"), "melon"};
                    case 5 -> new String[]{"composter[level=5]"};
                    case 7 -> new String[]{"decorated_pot[facing=" + c.dir(to) + "]"};
                    case 8 -> new String[]{"spruce_planks", "pumpkin"};
                    default -> null;
                };
                case 6 -> switch (i % 6) {
                    // a shrine for the dead of the watch
                    case 0 -> new String[]{"chiseled_polished_blackstone", "gilded_blackstone", rack(c, to, "iron_helmet,golden_sword,iron_helmet"), "polished_blackstone_brick_slab[type=bottom]"};
                    case 1, 5 -> new String[]{"polished_blackstone", "candle[candles=4,lit=true]"};
                    case 3 -> new String[]{"polished_blackstone_brick_wall", "soul_lantern[hanging=false]"};
                    default -> null;
                };
                default -> switch (i % 7) {
                    // the signallers: lights for the other towers, glasses to see theirs
                    case 0 -> new String[]{"waxed_copper_block", "waxed_copper_bulb[lit=true,powered=false]", "waxed_cut_copper_slab[type=bottom]"};
                    case 2 -> new String[]{"dark_oak_slab[type=top]", rack(c, to, "spyglass,clock,compass")};
                    case 3 -> new String[]{"loom[facing=" + c.dir(to) + "]", colour + "_wool"};
                    case 5 -> new String[]{"note_block", "bell[attachment=floor,facing=" + c.dir(to) + ",powered=false]"};
                    default -> null;
                };
            };
            if (stack == null && room == 1 && !chest && i > 4) {
                c.chest(u, y + 1, v, to, "watch");
                chest = true;
            }
            for (int k = 0; stack != null && k < stack.length; k++) if (stack[k] != null) c.b(u, y + 1 + k, v, stack[k]);
        }
        int o = (int) Math.round((in + out) / 2 * 0.707);
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            c.chain(o * s, y + h - 2, y + h - 1, o * t);
            c.lamp(o * s, y + h - 3, o * t, room == 6, true);
        }
    }

    static String rack(GCanvas c, int faces, String items) {
        return "dark_oak_shelf[facing=" + c.dir(faces) + "]#rack:" + items;
    }

    /** The lowest roof over a spot and the blocks round it. */
    static int roofOver(GCanvas c, int u, int v) {
        int low = 400;
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) low = Math.min(low, c.roof(u + a, v + b));
        return low;
    }

    /** The fighting deck: a ring on corbels round the outside of a pillar, merlons, and bowls of soul fire at its rim. */
    static void fighting(GCanvas c, double R, int y, int fires) {
        double o = R + 4.6;
        c.ring(0, y - 4, y - 4, 0, R - 0.5, R + 1, "polished_deepslate");
        c.ring(0, y - 3, y - 3, 0, R - 0.5, R + 2, "polished_deepslate");
        c.ring(0, y - 2, y - 2, 0, R - 0.5, R + 3.2, "deepslate_bricks");
        c.ring(0, y - 1, y - 1, 0, R - 0.5, o, "deepslate_bricks");
        c.ring(0, y, y, 0, R, o, "@floor");
        int k = (int) Math.ceil(o);
        for (int u = -k; u <= k; u++) for (int v = -k; v <= k; v++) {
            double d = Math.hypot(u, v);
            if (d <= R || d > o) continue;
            if (d <= o - 1.3) {
                for (int h = 1; h <= 4; h++) c.e(u, y + h, v);
                continue;
            }
            c.b(u, y + 1, v, "deepslate_bricks");
            if (((int) Math.floor((Math.atan2(v, u) + Math.PI) * o / 2.4) & 1) == 0) {
                c.b(u, y + 2, v, "deepslate_bricks");
                c.b(u, y + 3, v, "polished_blackstone_brick_slab[type=bottom]");
            }
        }
        for (int i = 0; i < fires; i++) {
            double a = (i + 0.5) * 2 * Math.PI / fires;
            int u = (int) Math.round(Math.cos(a) * (o - 0.6)), v = (int) Math.round(Math.sin(a) * (o - 0.6));
            // no fire where the rock comes down to the deck
            if (roofOver(c, u, v) < y + 9) continue;
            c.b(u, y - 1, v, "polished_blackstone_bricks");
            c.b(u, y, v, "polished_blackstone_bricks");
            c.b(u, y + 1, v, "chiseled_polished_blackstone");
            c.b(u, y + 2, v, "waxed_oxidized_cut_copper");
            c.soulFire(u, y + 3, v);
            c.lamp(u, y - 2, v, true, true);
        }
    }

    /** The open top: a fighting deck on corbels, merlons, and a great bowl of soul fire on eight pillars. */
    static void crown(GCanvas c, double R, int top, boolean great, double turn, double well) {
        double o = R + 2.4;
        c.ring(0, top - 3, top - 3, 0, R - 1, R + 0.8, "polished_deepslate");
        c.ring(0, top - 2, top - 2, 0, R - 1, R + 1.6, "polished_deepslate");
        c.ring(0, top - 1, top - 1, 0, R - 1, o, "deepslate_bricks");
        c.ring(0, top, top, 0, well, o, "@floor");
        sector(c, 0, 0, 1.1, well, top, turn, 0.52);
        for (int u = -14; u <= 14; u++) for (int v = -14; v <= 14; v++) {
            double d = Math.hypot(u, v);
            if (d > o || d < o - 1.3) continue;
            double s = (Math.atan2(v, u) + Math.PI) * o / 2.4;
            c.b(u, top + 1, v, "deepslate_bricks");
            if (((int) Math.floor(s) & 1) == 0) {
                c.b(u, top + 2, v, "deepslate_bricks");
                c.b(u, top + 3, v, "polished_blackstone_brick_slab[type=bottom]");
            }
        }
        // the bowl stands over the stair on pillars
        int h = top + 7;
        double br = great ? 5.6 : 4.6, pr = br - 0.4;
        for (int k = 0; k < 8; k++) {
            int u = (int) Math.round(Math.cos(k * Math.PI / 4) * pr), v = (int) Math.round(Math.sin(k * Math.PI / 4) * pr);
            for (int y = top + 1; y < h; y++) c.b(u, y, v, "polished_blackstone_brick_wall");
        }
        bowl(c, 0, h, 0, br, great ? 7 : 5);
    }

    /** The floor of a level the stair passes: solid on the first part of the turn above it, open over the flight that arrives. */
    static void landing(GCanvas c, int cu, int cv, double r, int y, double turn) {
        sector(c, cu, cv, 1.1, r, y, turn, 0.56);
    }

    static void sector(GCanvas c, int cu, int cv, double in, double out, int y, double turn, double part) {
        int k = (int) Math.ceil(out);
        for (int u = -k; u <= k; u++) for (int v = -k; v <= k; v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u) / (2 * Math.PI) - turn;
            a -= Math.floor(a);
            if (d > in && d <= out && a < part) c.b(cu + u, y, cv + v, "@floor");
        }
    }

    /** A bowl of soul fire; its flames are glass and froglight tongues above the living fire. */
    static void bowl(GCanvas c, int cu, int y, int cv, double r, int flame) {
        flame = Math.min(flame, roofOver(c, cu, cv) - y - 5);
        c.ring(cu, y - 1, y - 1, cv, -1, r - 1.5, "polished_blackstone_bricks");
        c.ring(cu, y, y, cv, -1, r - 0.4, "@black");
        c.ring(cu, y + 1, y + 1, cv, r - 1.2, r + 0.4, "waxed_oxidized_cut_copper");
        c.ring(cu, y + 1, y + 1, cv, -1, r - 1.2, "soul_sand");
        c.ring(cu, y + 2, y + 2, cv, -1, r - 1.2, "soul_fire");
        for (int k = 0; k < 4; k++) {
            int u = cu + (int) Math.round(Math.cos(k * Math.PI / 2 + 0.785) * (r + 0.6)), v = cv + (int) Math.round(Math.sin(k * Math.PI / 2 + 0.785) * (r + 0.6));
            c.b(u, y + 1, v, "waxed_oxidized_cut_copper");
            c.b(u, y + 2, v, "waxed_weathered_cut_copper");
            c.b(u, y + 3, v, "lightning_rod[facing=up]");
        }
        for (int k = 0; k <= flame; k++) {
            double fr = (r - 2.2) * (1 - k / (double) (flame + 1)) * (k == 0 ? 0.8 : 1);
            for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) {
                double d = Math.hypot(u, v);
                if (d > fr) continue;
                c.b(cu + u, y + 2 + k, cv + v, d < fr - 1.1 ? "sea_lantern" : k < flame / 2 ? "light_blue_stained_glass" : "cyan_stained_glass");
            }
        }
    }

    /** A free-standing watchtower: slim, stepped, with its own bowl of soul fire. */
    static void outpost(GCanvas c) {
        int g = c.ground(0, 0);
        c = c.shift(0, g, 0, 0);
        double R = 6.4;
        int top = 40;
        for (int u = -11; u <= 11; u++) for (int v = -11; v <= 11; v++) {
            double d = Math.hypot(u, v);
            for (int y = -5; y <= top; y++) {
                double out = R + 3.5 * Math.max(0, 1 - Math.max(0, y) / 12.0);
                if (d > out) break;
                boolean shell = d > R - 2.4;
                boolean door = v > 0 && y >= 1 && GCanvas.arch(u, y - 1, 1.4, 2) && d > 1.2;
                if (!shell && y > 0 || door) {
                    c.e(u, y, v);
                    continue;
                }
                boolean window = y > 5 && y % 8 >= 4 && y % 8 <= 6 && (u == 0 || v == 0);
                c.b(u, y, v, window ? "light_blue_stained_glass" : y <= 0 ? "@floor" : y % 16 == 0 ? "polished_tuff" : y < 6 ? "@rough" : "@wall");
            }
        }
        c.ring(0, 1, top - 1, 0, -1, 1.1, "polished_blackstone_bricks");
        c.spiral(0, 0, 1.1, R - 2.4, 0, top, 8, 0.25, "polished_tuff");
        crown(c, R, top, false, 0.25, R - 2.4);
        for (int y = 7; y < top - 2; y += 8) {
            c.b(2, y + 1, 0, "polished_blackstone_brick_slab[type=top]");
            c.lamp(2, y, 0, true, true);
        }
        c.chest(4, top + 1, 0, 3, "watch");
        // a level way to the door through a rise or over a dip in the ground
        for (int v = 7; v <= 12; v++) for (int u = -1; u <= 1; u++) {
            int k = Math.max(-Math.max(0, v - 8), Math.min(Math.max(0, v - 8), c.ground(0, v)));
            for (int y = k + 1; y <= k + 4; y++) c.e(u, y, v);
            c.leg(u, k, v, "@rough");
            c.b(u, k, v, "@floor");
        }
    }

    /** Runs a builder with the origin moved to (u, v), then moves it back. */
    static void shifted(GCanvas c, int u, int v, java.util.function.Consumer<GCanvas> build) {
        shifted(c, u, 0, v, 0, build);
    }

    static void shifted(GCanvas c, int u, int y, int v, int turn, java.util.function.Consumer<GCanvas> build) {
        int[] at = c.frame();
        build.accept(c.shift(u, y, v, turn));
        c.at(at[0], at[1], at[2], at[3]);
    }

    /** A tall cloth standard on a tower face: a field, a border and the sun. */
    static void standard(GCanvas c, int cu, int topY, int v, int out, boolean red) {
        String field = red ? "red_wool" : "black_wool", trim = "yellow_wool";
        c.beam(cu - 4, topY + 1, v, cu + 4, topY + 1, v, "stripped_dark_oak_log");
        c.b(cu, topY + 1, v - out, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        for (int k = 1; k <= 2; k++) if (!c.full(cu, topY + 1, v - out * k)) c.b(cu, topY + 1, v - out * k, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        for (int y = topY; y > topY - 20; y--) for (int u = -3; u <= 3; u++) {
            int left = y - (topY - 20);
            if (left <= 3 && Math.abs(u) > left - (u == 0 ? 0 : 1)) continue;
            double r = Math.hypot(u, y - (topY - 7));
            boolean sun = r < 1.3 || r > 1.9 && r < 2.6;
            c.b(cu + u, y, v, Math.abs(u) == 3 ? (red ? "black_wool" : "red_wool") : sun ? trim : field);
        }
    }
}
