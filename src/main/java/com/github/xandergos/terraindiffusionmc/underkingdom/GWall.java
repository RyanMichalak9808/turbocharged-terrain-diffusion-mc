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
        p.add(GPart.local(p, "great gate", 0, R, 0, -GATE_U - 6, -30, GATE_U + 6, 44, false, GWall::gate));
        p.add(GPart.local(p, "inner gate", 0, R, 0, -36, -INNER - 12, 36, -14, false, GWall::inner));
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
        for (int y = g - 2; y <= W; y++) {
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

    /** The floor of the room a height is in: every eight blocks, with the walkway and the fighting deck among them. */
    private static int storey(int y) {
        return y >= W ? W + (y - W) / 8 * 8 : Math.min(24, Math.floorDiv(y, 8) * 8);
    }

    /**
     * A tower that is also a pillar of the cavern: every column of it goes on into the rock above. The stair inside reaches the
     * walkway, the fighting deck round the outside and a lookout under the roof, and on every floor it opens into a furnished
     * room that runs round it. Every third tower is a garrison with wider rooms.
     */
    static void tower(GCanvas c, int tu, int tv, boolean great, int n) {
        double R = great ? GR : TR, core = great ? 5.4 : 3.9;
        double back = Math.atan2(-tv, -tu);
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
                        // doors from the stair to every room, one on each side
                        boolean way = storey >= 1 && storey <= 3 && Math.min(Math.abs(u), Math.abs(v)) <= 1 && storey(y) < top - 5;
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
                else c.b(u, y, v, y <= 0 ? "@floor" : y > top + 1 && d > R - 1 + rough ? "@wild" : y % 24 == 0 ? "polished_tuff" : y % 24 == 23 ? "chiseled_tuff_bricks" : y < 5 ? "@rough" : y > top - 5 ? "@rough" : "@wall");
            }
            // into the rock itself, however far above the measured roof it is
            if (reached) c.up(c.x(u, v), c.y(Math.max(roof, top + 1)), c.z(u, v), "deepslate");
        }
        // the stair winds from the ground through the walkway level and the deck to the lookout
        double ri2 = core;
        c.ring(0, 1, top - 1, 0, -1, 1.1, "polished_blackstone_bricks");
        double turn = Math.atan2(-tu, tv) / (2 * Math.PI);
        // one full turn is a whole number of blocks and the walkway level is reached exactly at the passage
        c.spiral(0, 0, 1.1, ri2, 0, W, W / 4.0, turn, "polished_tuff");
        landing(c, 0, 0, ri2, W, turn);
        passage(c, R, core, back);
        double in2 = core;
        c.spiral(0, 0, 1.1, in2, W, DECK, 8, turn, "polished_tuff");
        landing(c, 0, 0, ri2, DECK, turn);
        int last = DECK + (top - 6 - DECK) / 8 * 8;
        if (last > DECK) {
            c.spiral(0, 0, 1.1, in2, DECK, last, 8, turn, "polished_tuff");
            landing(c, 0, 0, ri2, last, turn);
        }
        for (int y = 0, k = 0; y < top - 5; y = y == 24 ? W : y + 8, k++) {
            int level = y;
            quarters(c, y, core + 1.3, R - 2.6, y == 0 || y == W ? GUARD : k + n, Math.min(y == 24 ? W - 24 : 8, top + 1 - y), n, (u, v) -> {
                // the ways through: to the city, along the wall, out to the deck
                double in = u * Math.cos(back) + v * Math.sin(back), side = Math.abs(-u * Math.sin(back) + v * Math.cos(back));
                return level == 0 ? in < 0 || side > 3 : level == W ? Math.abs(in) > 3 : level != DECK || side > 3;
            });
        }
        for (int y = 5; y < last - 2; y += 6) {
            int k = y / 6 & 3;
            if (y + 4 == W || y + 3 == W || y + 4 == DECK || y + 3 == DECK) continue;
            c.lamp(new int[]{1, 0, -1, 0}[k] * 2, y + 3, new int[]{0, 1, 0, -1}[k] * 2, true, true);
            c.b(new int[]{1, 0, -1, 0}[k] * 2, y + 4, new int[]{0, 1, 0, -1}[k] * 2, "polished_blackstone_brick_slab[type=top]");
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
            for (int y = 1; y <= 4; y++) if (d > core - 0.4) c.e(u, W + y, v);
        }
    }

    /** The room where the watch stands, on the ground floor and at the walkway; the other kinds of rooms are numbered from 0. */
    private static final int GUARD = 100, ROOMS = 8;
    private static final String[] COLOURS = {"red", "blue", "green", "gray", "purple", "cyan"};

    /**
     * One floor of a tower, {@code h} blocks high, in a ring round the stair: everything stands along the outer wall, so that
     * there is always a way round. {@code free} says where the floor is not needed for a way through.
     */
    private static void quarters(GCanvas c, int y, double in, double out, int kind, int h, int tower, java.util.function.BiPredicate<Integer, Integer> free) {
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

    private static String rack(GCanvas c, int faces, String items) {
        return "dark_oak_shelf[facing=" + c.dir(faces) + "]#rack:" + items;
    }

    /** The lowest roof over a spot and the blocks round it. */
    private static int roofOver(GCanvas c, int u, int v) {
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

    private static void sector(GCanvas c, int cu, int cv, double in, double out, int y, double turn, double part) {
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

    // ---- the great gate ----

    /** Local frame: origin in the middle of the gate passage, forward is out of the kingdom. */
    static void gate(GCanvas c) {
        int H = 58;
        // ground and moat walls under the bridge
        for (int u = -GATE_U; u <= GATE_U; u++) for (int v = -13; v <= 13; v++) {
            for (int y = -3; y <= 0; y++) c.b(u, y, v, y == 0 ? "@floor" : "@rough");
        }
        // curtain between the ring wall and the twin towers, with the walkway passing through
        for (int s = -1; s <= 1; s += 2) for (int u = 42; u <= GATE_U; u++) for (int v = -9; v <= 9; v++) {
            double d = Math.hypot(u, c.p.Rw + v) - c.p.Rw;
            for (int y = 1; y <= W; y++) if (d >= IN - 1 && d <= OUT + 1) c.b(s * u, y, v, y == 16 || y == 31 ? "polished_tuff" : "@wall");
            if (d >= IN - 2 && d <= OUT + 3) {
                c.b(s * u, W, v, "polished_deepslate");
                for (int y = W + 1; y <= W + 5; y++) c.e(s * u, y, v);
                if (d > OUT + 1.5) {
                    c.b(s * u, W + 1, v, "deepslate_bricks");
                    if (u % 5 < 3) c.b(s * u, W + 2, v, "deepslate_bricks");
                } else if (d < IN - 0.9) c.b(s * u, W + 1, v, "deepslate_brick_wall");
            }
        }
        body(c, H);
        for (int s = -1; s <= 1; s += 2) gateTower(c, s * TOWER_U, s);
        bridge(c);
        relief(c, H);
        // standards on the towers, outside and inside
        for (int s = -1; s <= 1; s += 2) {
            for (int o = -1; o <= 1; o += 2) standard(c, s * TOWER_U + o * 6, 46, 19, 1, s * o < 0);
        }
    }

    /** The block between the towers: passage, portcullis, guard hall at walkway level, fighting roof. */
    private static void body(GCanvas c, int H) {
        for (int u = -13; u <= 13; u++) for (int v = -11; v <= 11; v++) for (int y = 1; y <= H - 8; y++) {
            boolean passage = GCanvas.arch(u, y - 1, 7, 14);
            boolean frame = !passage && GCanvas.arch(u, y - 1, 9, 14);
            if (passage) {
                c.e(u, y, v);
                continue;
            }
            // stepped recess around the arch on both faces
            if (Math.abs(v) == 11 && frame) {
                c.e(u, y, v);
                continue;
            }
            if (y > W && y < H - 10 && Math.abs(v) <= 8 && Math.abs(u) <= 13) {
                c.e(u, y, v);
                continue;
            }
            boolean win = y > W + 2 && y < W + 9 && Math.abs(v) >= 9 && Math.abs(u) % 5 == 2 && Math.abs(u) < 11;
            String m = frame && Math.abs(v) >= 9 ? (Math.floorMod(y + Math.abs(u), 4) == 0 ? "gilded_blackstone" : "polished_blackstone_bricks")
                    : win ? "light_blue_stained_glass" : y == W ? "@floor" : y == 31 || y == H - 9 ? "polished_tuff" : "@wall";
            c.b(u, y, v, m);
        }
        // raised portcullises at both ends and the great leaves, folded back
        for (int v : new int[]{-8, 8}) for (int u = -7; u <= 7; u++) for (int y = 16; y <= 28; y++) {
            if (!GCanvas.arch(u, y - 1, 7, 14)) continue;
            boolean bar = u % 2 == 0 || y % 3 == 0;
            if (y == 16 ? u % 2 == 0 : bar) c.b(u, y, v, y == 16 ? "lightning_rod[facing=down]" : "waxed_oxidized_copper_grate");
        }
        for (int s = -1; s <= 1; s += 2) for (int v = -18; v <= -12; v++) for (int y = 1; y <= 21 - (v + 18) / 3; y++) {
            c.b(s * 8, y, v, y % 5 == 0 || v == -12 || v == -18 ? "waxed_oxidized_cut_copper" : "dark_oak_planks");
        }
        // passage light and murder holes
        for (int v = -5; v <= 5; v += 5) {
            c.chain(0, 21, 25, v);
            for (int[] o : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) c.b(o[0], 20, v + o[1], o[0] == 0 && o[1] == 0 ? "waxed_oxidized_cut_copper" : "dark_oak_fence");
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) c.lamp(o[0], 19, v + o[1], true, true);
        }
        // guard hall: tables, racks, the windlass of the portcullis
        for (int s = -1; s <= 1; s += 2) {
            c.rack(s * 6, W + 2, -8, 0, "iron_sword,iron_spear,iron_axe");
            c.rack(s * 8, W + 2, -8, 0, "crossbow,iron_sword,bow");
            c.box(s * 4, W + 1, 5, s * 7, W + 1, 6, "dark_oak_slab[type=top]");
            c.b(s * 5, W + 2, 5, "candle[candles=3,lit=true]");
            c.beam(s * 2, W + 3, 7, s * 6, W + 3, 7, "stripped_dark_oak_log");
            c.chain(s * 3, W + 1, W + 2, 7);
            c.chain(s * 6, W + 1, W + 2, 7);
            c.lamp(s * 6, H - 11, 0, true, true);
            c.lamp(s * 2, H - 11, 0, true, true);
        }
        c.chest(0, W + 1, -7, 0, "watch");
        c.being(3, W + 1, 0, "city_guard");
        // roof deck, reached from the tower stairs
        int t = H - 8;
        for (int u = -13; u <= 13; u++) for (int v = -13; v <= 13; v++) {
            c.b(u, t, v, "@floor");
            if (Math.abs(v) >= 12) {
                if (Math.abs(v) == 13) c.b(u, t - 1, v, P.slab("deepslate_bricks", true));
                else c.b(u, t - 1, v, "deepslate_bricks");
            }
            for (int y = t + 1; y <= t + 4; y++) c.e(u, y, v);
            if (Math.abs(v) == 13) {
                c.b(u, t + 1, v, "deepslate_bricks");
                if (Math.floorMod(u, 4) < 2) {
                    c.b(u, t + 2, v, "deepslate_bricks");
                    c.b(u, t + 3, v, "polished_blackstone_brick_slab[type=bottom]");
                }
            }
        }
        bowl(c, 0, t + 3, 0, 5.4, 8);
        c.ring(0, t + 1, t + 1, 0, -1, 3, "@black");
    }

    /** Middle line of the twin towers, and the distance of the inner gate behind the great one. */
    static final int TOWER_U = 27, INNER = 58;

    /**
     * One of the twin towers: 35 blocks across, bastion below and pillar of the cavern above, with a guard room, an armory, a
     * mess, bunks and arrow slits over the road on floors of their own round the stair.
     */
    private static void gateTower(GCanvas c, int cu, int s) {
        double R = 17, core = 5.4;
        int low = 400;
        for (int u = -17; u <= 17; u++) for (int v = -17; v <= 17; v++) if (Math.hypot(u, v) <= 17) low = Math.min(low, c.roof(cu + u, v));
        int top = Math.max(DECK + 5, low - 6);
        for (int u = -25; u <= 25; u++) for (int v = -25; v <= 25; v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u);
            if (d > 24.5) continue;
            int roof = c.roof(cu + u, v);
            boolean reached = false;
            double f = a * 8 / Math.PI, rib = Math.abs(f - Math.rint(f)) * d;
            for (int y = -2; y <= Math.max(roof, top + 1); y++) {
                double out = R + 4 * Math.max(0, 1 - Math.max(0, y) / 18.0) + (rib < 1.4 && y < DECK - 4 ? 1.3 : 0) + (y > DECK + 6 ? flare(roof - y) + 1.6 * (c.p.n2((c.x(cu + u, v) + y) / 4.0, (c.z(cu + u, v) - y) / 4.0, 151) - 0.5) : 0);
                if (d > out) continue;
                if (Math.abs(cu + u) <= 9 && y >= 1 && y < 30 || Math.abs(cu + u) <= 7) continue;  // never into the passage or its frame
                reached = y >= roof - 1;
                int storey = Math.floorMod(y, 12);
                boolean shell = d > R - 3, wallCore = d > core && d <= core + 1.3;
                if (!shell && y > 0 && y <= top) {
                    boolean way = storey >= 1 && storey <= 3 && Math.min(Math.abs(u), Math.abs(v)) <= 1 && y < top - 3;
                    if (wallCore && !way) c.b(cu + u, y, v, storey == 0 ? "polished_tuff" : "@wall");
                    else if (d > core && storey == 0 && y < top - 4 && y != W) c.b(cu + u, y, v, "@floor");
                    else c.e(cu + u, y, v);
                    continue;
                }
                boolean door = v < 0 && y >= 1 && GCanvas.arch(u, y - 1, 1.6, 3);
                boolean pass = y > W && y < W + 7 && GCanvas.arch(v, y - W - 1, 1.4, 2);
                boolean rear = v < 0 && y > W && y < W + 7 && GCanvas.arch(u, y - W - 1, 1.4, 2);
                boolean deck = y > DECK && y < DECK + 6 && GCanvas.arch(u, y - DECK - 1, 1.1, 2);
                double slit = a * 6 / Math.PI + 0.5;
                boolean window = y > 8 && y < Math.min(top - 2, roof - 4) && storey >= 3 && storey <= 8 && Math.abs(slit - Math.rint(slit)) < 0.06;
                if (y <= top && (door || pass || rear || deck)) c.e(cu + u, y, v);
                else if (window) {
                    c.b(cu + u, y, v, d > R - 1.6 ? (v < 0 ? "orange_stained_glass" : "light_blue_stained_glass") : v < 0 ? "shroomlight" : "sea_lantern");
                } else c.b(cu + u, y, v, y <= 0 ? "@floor" : y > top + 1 && d > R - 1 ? "@wild" : rib < 1.4 && y < DECK - 4 && d > R - 1 ? "polished_blackstone_bricks" : y % 24 == 23 ? "polished_tuff" : y % 24 == 22 ? "chiseled_deepslate" : "@wall");
            }
            if (reached) c.up(c.x(cu + u, v), c.y(Math.max(roof, top + 1)), c.z(cu + u, v), "deepslate");
        }
        double turn = s > 0 ? 0 : 0.5;
        int last = DECK + (top - 6 - DECK) / 8 * 8;
        c.ring(cu, 1, top - 1, 0, -1, 1.1, "polished_blackstone_bricks");
        c.spiral(cu, 0, 1.1, core, 0, W, W / 4.0, turn, "polished_tuff");
        landing(c, cu, 0, core, W, turn);
        // the walkway level is one open floor round the stair: here the ways from the wall, the guard hall and the inner yard meet
        c.ring(cu, W, W, 0, core, R - 3, "@floor");
        c.ring(cu, W - 1, W - 1, 0, core + 1.3, R - 3, "deepslate_bricks");
        c.ring(cu, W + 1, W + 2, 0, core, R - 3, "minecraft:air");
        c.ring(cu, W + 3, W + 5, 0, core + 1.3, R - 3, "minecraft:air");
        for (int k = 0; k < 4; k++) for (int o = -1; o <= 1; o++) for (int r = 5; r <= 7; r++) c.e(cu + GPlan.DX[k] * r + GPlan.DZ[k] * o, W + 3, GPlan.DZ[k] * r + GPlan.DX[k] * o);
        c.spiral(cu, 0, 1.1, core, W, DECK, 8, turn, "polished_tuff");
        landing(c, cu, 0, core, DECK, turn);
        if (last > DECK) {
            c.spiral(cu, 0, 1.1, core, DECK, last, 8, turn, "polished_tuff");
            landing(c, cu, 0, core, last, turn);
        }
        shifted(c, cu, 0, k -> {
            for (int y = 0; y < Math.min(DECK, top - 14); y += 12) if (y != 24 && y != 36) quarters(k, y, core + 1.3, R - 3, y / 12 + (s > 0 ? 0 : 1), 12, s + 1, (u, v) -> Math.min(Math.abs(u), Math.abs(v)) > 2);
            fighting(k, R, DECK, 14);
        });
        for (int y = 8; y < last - 2; y += 8) if (Math.abs(y - W) > 2 && Math.abs(y + 1 - DECK) > 1) {
            c.b(cu, y + 1, 2, "polished_blackstone_brick_slab[type=top]");
            c.lamp(cu, y, 2, true, true);
        }
    }

    // ---- the second gate ----

    /**
     * The inner gate and the yard before it: whoever forces the great gate stands between walls as high as the ring wall, under
     * walkways on both sides, before a second passage. The leaves stand open. Same origin as the great gate.
     */
    private static void inner(GCanvas c) {
        for (int s = -1; s <= 1; s += 2) for (int v = -INNER; v <= -14; v++) for (int o = -3; o <= 3; o++) {
            int u = s * (27 + o), k = Math.floorMod(v, 8);
            if (Math.hypot(27 + o - TOWER_U, v) < 17) continue;
            boolean pier = k < 2;
            c.leg(u, 0, v, "@rough");
            for (int y = 0; y <= W; y++) {
                boolean slit = !pier && k == 5 && (o == -3 || o == 3) && (y > 7 && y < 12 || y > 19 && y < 24);
                boolean niche = !pier && o == -3 && y > 3 && y < 28 && GCanvas.arch(k - 4.5, y - 4, 2.6, 18);
                if (niche && !slit) continue;
                c.b(u, y, v, slit ? o < 0 ? "polished_blackstone" : "shroomlight" : y == W ? "@floor" : y == 16 || y == 31 ? "polished_tuff" : y < 4 ? "@rough" : "@wall");
            }
            for (int y = 1; y <= 4; y++) c.e(u, W + y, v);
            if (Math.abs(o) == 3) {
                c.b(u, W + 1, v, "deepslate_bricks");
                if (o == -3 && k % 4 < 2) c.b(u, W + 2, v, "deepslate_bricks");
                if (k == 0) c.lamp(u, W + (o == -3 ? 3 : 2), v, true, false);
            }
        }
        // paving of the yard
        for (int v = -INNER + 6; v <= -14; v++) for (int u = -23; u <= 23; u++) {
            if (Math.abs(u) > 10) c.b(u, 0, v, (Math.floorDiv(u, 4) + Math.floorDiv(v, 4) & 1) == 0 ? "polished_deepslate" : "@floor");
        }
        int H = 52;
        for (int u = -31; u <= 31; u++) for (int v = -INNER - 8; v <= -INNER + 6; v++) {
            int w = v + INNER + 1, au = Math.abs(u);
            double d = Math.hypot(au - 20, w);
            boolean tower = d <= 9.4, body = au <= 20 && Math.abs(w) <= 6, wing = au > 20 && Math.abs(w) <= 4;
            if (!tower && !body && !wing) continue;
            c.leg(u, 0, v, "@rough");
            int h = tower ? H : wing ? W : 44;
            for (int y = 0; y <= h; y++) {
                boolean way = y > 0 && GCanvas.arch(u, y - 1, 7, 12);
                boolean frame = !way && y > 0 && GCanvas.arch(u, y - 1, 9, 12) && Math.abs(w) == 6;
                boolean hall = !tower && body && y > W && y < 42 && Math.abs(w) <= 4;
                boolean inside = tower && d < 6.8 && y > 0 && y < h && y != W && !(au < 11 && y < 26);
                boolean pass = y > W && y < W + 5 && Math.abs(w) <= 1 && au > 8;
                if (way || hall || inside || pass) {
                    c.e(u, y, v);
                    continue;
                }
                boolean slit = tower && y % 12 >= 4 && y % 12 <= 7 && (Math.abs(au - 20) < 1) && d > 7;
                c.b(u, y, v, y == 0 ? "@floor" : frame ? "polished_blackstone_bricks" : slit ? "light_blue_stained_glass" : y == W ? "@floor" : y == 31 || y == h - 1 ? "polished_tuff" : y % 16 == 14 && tower ? "chiseled_deepslate" : "@wall");
            }
            boolean rim = tower ? d > 8.2 : body && Math.abs(w) == 6 || wing && Math.abs(w) == 4;
            for (int y = h + 1; y <= h + 4; y++) c.e(u, y, v);
            if (rim) {
                c.b(u, h + 1, v, "deepslate_bricks");
                if ((u + v & 3) < 2) c.b(u, h + 2, v, "polished_blackstone_brick_slab[type=bottom]");
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            int tu = s * 20, tv = -INNER - 1, side = s;
            double turn = 0.25;
            for (int y = 1; y <= 4; y++) for (int o = -1; o <= 1; o++) for (int k = 6; k <= 10; k++) c.e(tu + o, y, tv - k);
            c.ring(tu, 1, H - 1, tv, -1, 1.1, "polished_blackstone_bricks");
            c.spiral(tu, tv, 1.1, 5, 0, W, W / 4.0, turn, "polished_tuff");
            c.ring(tu, W, W, tv, 5, 6.8, "@floor");
            landing(c, tu, tv, 6.8, W, turn);
            c.spiral(tu, tv, 1.1, 5, W, H, 9, turn, "polished_tuff");
            sector(c, tu, tv, 1.1, 6.8, H, turn, 0.52);
            c.ring(tu, H, H, tv, 5, 7, "@floor");
            for (int y = 9; y < H - 3; y += 9) if (Math.abs(y - W) > 3) {
                c.b(tu, y + 1, tv + 2, "polished_blackstone_brick_slab[type=top]");
                c.lamp(tu, y, tv + 2, true, true);
            }
            for (int o = 0; o < 4; o++) {
                int bu = tu + (o < 2 ? 6 : -6), bv = tv + (o % 2 == 0 ? 6 : -6);
                c.b(bu, H, bv, "polished_blackstone_bricks");
                c.b(bu, H + 1, bv, "chiseled_polished_blackstone");
                c.soulFire(bu, H + 2, bv);
            }
            standard(c, tu, 44, tv + 10, 1, side > 0);
            c.b(8 * s, 1, -INNER + 7, "polished_blackstone_brick_wall");
            c.lamp(8 * s, 2, -INNER + 7, true, false);
            // open leaves, folded back against the passage
            for (int v = -INNER - 14 + 6; v <= -INNER - 8; v++) for (int y = 1; y <= 14; y++) c.b(8 * s, y, v, y % 5 == 0 ? "waxed_oxidized_cut_copper" : "dark_oak_planks");
        }
        for (int u = -7; u <= 7; u++) for (int y = 14; y <= 22; y++) if (GCanvas.arch(u, y - 1, 7, 12) && (u % 2 == 0 || y % 3 == 0 && y > 14)) c.b(u, y, -INNER - 1, y == 14 ? "lightning_rod[facing=down]" : "waxed_oxidized_copper_grate");
        // a guard hall over the passage, open to both walkways
        for (int s = -1; s <= 1; s += 2) {
            c.rack(s * 5, W + 2, -INNER + 3, 2, "iron_sword,iron_spear,crossbow");
            c.lamp(s * 4, 41, -INNER - 1, false, true);
        }
        c.box(-2, W + 1, -INNER + 1, 2, W + 1, -INNER + 1, "dark_oak_slab[type=top]");
        c.b(0, W + 2, -INNER + 1, "candle[candles=3,lit=true]");
        c.chest(0, W + 1, -INNER - 5, 0, "watch");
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

    /** The bridge over the moat of lava, with a bowl of soul fire at each corner. */
    private static void bridge(GCanvas c) {
        for (int v = 12; v <= 38; v++) for (int u = -10; u <= 10; u++) {
            c.b(u, 0, v, Math.abs(u) == 10 ? "polished_blackstone_bricks" : Math.abs(u) == 9 ? "waxed_weathered_cut_copper" : "@floor");
            double t = (v - 17.5) / 6.0;
            int under = Math.abs(t) < 1 ? -1 - (int) Math.round(6 * (1 - GCanvas.arc(t))) : -10;
            for (int y = -1; y >= under; y--) c.b(u, y, v, "@wall");
            if (Math.abs(t) >= 1) c.leg(u, -1, v, "@wall");
            else for (int y = under - 1; y > c.ground(u, v); y--) c.b(u, y, v, y <= GPlan.LAVA ? "lava[level=0]" : "minecraft:air");
            for (int y = 1; y <= 5; y++) c.e(u, y, v);
            if (Math.abs(u) == 10) c.b(u, 1, v, v % 6 == 0 ? "chiseled_polished_blackstone" : "polished_blackstone_brick_wall");
        }
        for (int s = -1; s <= 1; s += 2) for (int v : new int[]{27, 38}) {
            for (int y = 0; y <= 4; y++) c.ring(s * 15, y, y, v, -1, y == 0 ? 3.4 : 2.2, "@black");
            for (int u = -3; u <= 3; u++) c.leg(s * 15 + u, -1, v, "@rough");
            bowl(c, s * 15, 5, v, 3.4, 4);
        }
    }

    /** The kingdom's sun over an anvil above the arch, in copper and glowing glass. */
    private static void relief(GCanvas c, int H) {
        for (int side = -1; side <= 1; side += 2) {
            int f = side * 12, cy = 40;
            for (int u = -9; u <= 9; u++) for (int y = 30; y <= 50; y++) {
                double du = u, dy = y - cy, r = Math.hypot(du, dy);
                double ray = Math.abs(Math.sin(Math.atan2(dy, du) * 6));
                if (y < H - 9 && r > 3.6 && r < 9 - 3.2 * ray && r > 4.4) c.b(u, y, f, "waxed_cut_copper");
                else if (r <= 4.4 && r > 3.2) c.b(u, y, f, "gold_block");
                else if (r <= 3.2) c.b(u, y, f, r < 1.6 ? "sea_lantern" : "waxed_copper_block");
            }
        }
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
