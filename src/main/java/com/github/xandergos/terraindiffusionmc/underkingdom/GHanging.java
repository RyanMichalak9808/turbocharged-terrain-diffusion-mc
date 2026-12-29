package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.List;

/**
 * The quarter under the roof: houses, workshops, a tavern and gardens that hang between the towers of {@link GCeiling}, each
 * at the corner of two bridges. Some are timber houses on a king post that is let into the rock, some are cut out of a great
 * dripstone, and the gardens lie on open floors. Each is lived in and can be reached on foot from the stair in the pillar.
 */
final class GHanging {
    private static final int HOME = 0, TAVERN = 1, FORGE = 2, FLETCHER = 3, OBSERVATORY = 4, WATCH = 5, GARDEN = 6, WEAVER = 7;
    /** What hangs at the four corners of every group. */
    static final int[][] KINDS = {{TAVERN, GARDEN, HOME, FLETCHER}, {FORGE, GARDEN, WEAVER, WATCH}, {OBSERVATORY, HOME, GARDEN, TAVERN}, {FORGE, WEAVER, GARDEN, WATCH}};
    private static final int AT = GCeiling.ARM, WALL = 6;

    private GHanging() {
    }

    static String name(int kind) {
        return switch (kind) {
            case TAVERN -> "hanging tavern";
            case GARDEN -> "hanging garden";
            case FORGE, FLETCHER, WEAVER -> "hanging workshop";
            case WATCH, OBSERVATORY -> "hanging watch";
            default -> "hanging home";
        };
    }

    /** Whether there is room for something under the roof: clear of the wall's towers, the quarry's cranes, the aqueduct, the sun and the mage tower. */
    static boolean fits(GPlan p, int u, int v) {
        return Math.hypot(u, v) < p.Rw - 36 && Math.hypot(u, v) > p.Rc + 60 && Math.hypot(u - GPlan.QUARRY_U, v - GPlan.QUARRY_V) > GPlan.QUARRY_R + 26 && !(u > 0 && Math.abs(v - GAqueduct.SIDE) < 20)
                && Math.hypot(u, v - 296) > 72 && Math.hypot(u - GGardens.U, v - GGardens.V) > 60 && Math.hypot(u - GHalls.MAGE_U, v - GHalls.MAGE_V) > 34;
    }

    /** Origin at the pillar of the group; the building is at the corner (ARM, ARM), its doors look left and back. */
    static void build(GCanvas c, int kind, int id, boolean left, boolean back) {
        int deck = GCeiling.deck(c);
        if (deck == 0) return;
        int low = GCeiling.low(c, AT, AT);
        left &= GCeiling.low(c, 0, AT) >= deck + 10;
        back &= GCeiling.low(c, AT, 0) >= deck + 10;
        if (low < deck + 14 || !left && !back) return;
        boolean rock = kind == FORGE || kind == WATCH || kind == OBSERVATORY;
        if (left) bridge(c, deck, true);
        if (back) bridge(c, deck, false);
        int[] f = c.frame();
        c.shift(AT, deck, AT, 0);
        int roof = low - deck;
        if (kind == GARDEN) garden(c, id, left, back);
        else {
            shell(c, rock, roof, kind, left, back);
            rooms(c, rock, kind, id, left, back);
        }
        c.at(f[0], f[1], f[2], f[3]);
    }

    private static void bridge(GCanvas c, int deck, boolean left) {
        for (int t = 10; t <= AT - 8; t++) {
            double x = (t - (AT + 1) / 2.0) / 8;
            int depth = 1 + (int) Math.round(3 * x * x);
            for (int o = -2; o <= 2; o++) {
                int u = left ? t : AT + o, v = left ? AT + o : t;
                boolean edge = Math.abs(o) == 2;
                c.b(u, deck, v, edge ? "polished_blackstone_bricks" : "@floor");
                for (int k = 1; k <= depth; k++) c.b(u, deck - k, v, "deepslate_bricks");
                for (int y = 1; y <= 4; y++) c.e(u, deck + y, v);
                if (edge && t > 10 && t < AT - 8) {
                    c.b(u, deck + 1, v, t % 4 == 0 ? "polished_blackstone_bricks" : "deepslate_brick_wall");
                    if (t % 8 == 0) c.lamp(u, deck + 2, v, false, false);
                }
            }
        }
    }

    private static boolean in(boolean rock, int u, int v) {
        return rock ? Math.hypot(u, v) <= 7.4 : Math.max(Math.abs(u), Math.abs(v)) <= 7;
    }

    /** Whether a cell is on the way in from one of the doors. */
    private static boolean lane(int u, int v, boolean left, boolean back) {
        return left && u < 0 && Math.abs(v) <= 1 || back && v < 0 && Math.abs(u) <= 1;
    }

    /** Walls, floors and what holds them up. Level 0 is the floor, {@link #WALL} + 1 the floor of the loft. */
    private static void shell(GCanvas c, boolean rock, int roof, int kind, boolean left, boolean back) {
        String post = kind == WEAVER || kind == HOME ? "stripped_dark_oak_log" : "stripped_spruce_log", fill = kind == TAVERN ? "red_terracotta" : kind == HOME ? "white_terracotta" : kind == WEAVER ? "light_gray_terracotta" : "mud_bricks";
        int loft = WALL + 1;
        for (int u = -15; u <= 15; u++) for (int v = -15; v <= 15; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            double d = Math.hypot(u, v);
            int over = Math.max(roof, c.roof(u, v));
            double n = 1.4 * (c.p.n2(c.x(u, v) / 4.0, c.z(u, v) / 4.0, 167) - 0.5);
            for (int y = -14; y <= over; y++) {
                if (rock) {
                    // a dripstone, hollow in the middle
                    double R = y < 0 ? 9 * Math.pow(Math.max(0, 1 + y / 15.0), 0.7) : y <= 15 ? 9.2 : 9.2 + 4.5 * (y - 15) / Math.max(1.0, roof - 14);
                    if (d > Math.min(14.4, R + (y == 0 ? 0 : n))) continue;
                    boolean room = d <= 7.4 && (y > 0 && y < loft || y > loft && y < loft + 6 && d <= 6.6);
                    double f = Math.atan2(v, u) * 8 / (2 * Math.PI), w = Math.abs(f - Math.rint(f));
                    boolean window = d > 7.4 && w < 0.07 && (y >= 3 && y <= 4 || y >= loft + 2 && y <= loft + 3) && !lane(u, v, left, back);
                    if (room) c.e(u, y, v);
                    else c.b(u, y, v, window ? "orange_stained_glass" : y == 0 || y == loft ? d <= 7.4 ? "@floor" : "polished_tuff" : d <= 8.3 && y > 0 && y < loft ? "@tuff" : "@wild");
                } else {
                    int top = loft + 9 - m;
                    if (y > 0 && y > top + 1 && d > 2.4 + (y > roof - 8 ? 3.5 * (y - roof + 8) / 8.0 : 0)) continue;
                    if (m > 9 || m == 9 && y != loft - 1 && y != loft || y < -1 && d > 7.5 + y * 0.9) continue;
                    String s;
                    if (y > top + 1) s = "@rough";
                    else if (m == 9) s = y == loft ? P.slab("dark_prismarine", false) : "minecraft:air";
                    else if (y < 0) s = y == -1 ? m == 8 ? post + "[axis=" + c.axis(Math.abs(u) == 8 ? 'v' : 'u') + "]" : "spruce_planks" : (y & 1) == 0 ? "dark_oak_planks" : "stripped_dark_oak_wood";
                    else if (y >= loft && y >= top) s = m == 8 && y == loft ? "dark_prismarine" : y == top + 1 ? P.slab("dark_prismarine", false) : "dark_prismarine";
                    else if (y == 0) s = m == 8 ? "polished_tuff" : "spruce_planks";
                    else if (y == loft) s = "spruce_planks";
                    else if (m == 8) {
                        int k = Math.abs(u) == 8 ? v : u;
                        s = Math.abs(k) == 8 || k % 4 == 0 && k != 0 ? post + "[axis=y]" : y == WALL ? post + "[axis=" + c.axis(Math.abs(u) == 8 ? 'v' : 'u') + "]" : (y == 3 || y == 4) && Math.floorMod(k, 4) != 0 && Math.abs(k) > 2 ? "orange_stained_glass" : y == 1 ? "spruce_planks" : fill;
                    } else s = "minecraft:air";
                    if (s.equals("minecraft:air") && m < 9) c.e(u, y, v);
                    else if (m < 9 || y == loft) c.b(u, y, v, s);
                }
            }
            if (d < (rock ? 12 : 5)) c.up(c.x(u, v), c.y(over), c.z(u, v), "deepslate");
        }
        // the king post goes down through the house and carries both floors
        for (int y = 1; y < loft + 6; y++) for (int u = 0; u <= 1; u++) for (int v = 0; v <= 1; v++) c.b(u, y, v, rock ? "polished_basalt[axis=y]" : post + "[axis=y]");
        for (int y = 1; y <= loft; y++) c.b(2, y, 1, "ladder[facing=" + c.dir(1) + ",waterlogged=false]");
        for (int k = 0; k < 2; k++) {
            if (!(k == 0 ? left : back)) continue;
            for (int t = 8; t <= 11; t++) for (int o = -1; o <= 1; o++) for (int y = 1; y <= 3; y++) {
                int u = k == 0 ? -t : o, v = k == 0 ? o : -t;
                if ((t < 10 || rock) && (y < 3 || o == 0 || !rock)) c.e(u, y, v);
            }
            for (int o = -2; o <= 2; o += 4) c.b(k == 0 ? -10 : o, 3, k == 0 ? o : -10, "minecraft:air");
        }
        // a lamp at the very bottom, seen from the ground
        int tip = rock ? -14 : -9;
        c.b(0, tip, 0, "polished_blackstone");
        c.b(0, tip - 1, 0, "iron_chain[axis=y]");
        c.lamp(0, tip - 2, 0, false, true);
    }

    private static void rooms(GCanvas c, boolean rock, int kind, int id, boolean left, boolean back) {
        int loft = WALL + 1;
        String[] colours = {"red", "blue", "green", "orange", "purple", "cyan"};
        String colour = colours[Math.floorMod(id, 6)];
        List<int[]> wall = new ArrayList<>();
        for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) {
            if (!in(rock, u, v)) continue;
            boolean across = Math.abs(u) > Math.abs(v) || Math.abs(u) == Math.abs(v) && (u + v & 1) == 0;
            if (!in(rock, across ? u + Integer.signum(u) : u, across ? v : v + Integer.signum(v))) wall.add(new int[]{u, v, across ? u > 0 ? 3 : 1 : v > 0 ? 2 : 0});
            else if (Math.max(Math.abs(u), Math.abs(v)) == 3 && kind != FORGE) c.b(u, 1, v, colour + "_carpet");
        }
        wall.sort(java.util.Comparator.comparingDouble(a -> Math.atan2(a[1], a[0])));
        String[][] what = switch (kind) {
            case TAVERN -> new String[][]{{"barrel[facing=up,open=false]#plain", "barrel[facing=up,open=false]#plain"}, {"smoker[facing=@,lit=true]"}, {"barrel[facing=up,open=false]#loot/barrel", "cake[bites=0]"}, {"dark_oak_stairs[facing=!,half=bottom,shape=straight]"}, {"dark_oak_slab[type=top]", "candle[candles=3,lit=true]"}, {"dark_oak_stairs[facing=!,half=bottom,shape=straight]"}};
            case FORGE -> new String[][]{{"blast_furnace[facing=@,lit=true]", "polished_blackstone_brick_wall"}, {"anvil[facing=@]"}, {"smithing_table", null, "iron_chain,iron_ingot,iron_chain"}, {"barrel[facing=up,open=false]#loot/barrel"}, {"grindstone[face=floor,facing=@]"}, {"coal_block", "lantern[hanging=false]"}, {"water_cauldron[level=3]"}, {"iron_block".replace("iron_block", "raw_iron_block"), "raw_copper_block"}};
            case FLETCHER -> new String[][]{{"fletching_table", null, "arrow,feather,flint"}, {"hay_block[axis=y]", "target"}, {"barrel[facing=up,open=false]#loot/barrel", "candle[candles=2,lit=true]"}, {"stripped_spruce_log[axis=y]", "stripped_spruce_log[axis=y]"}, {"stonecutter[facing=@]", null, "bow,crossbow,arrow"}, {"barrel[facing=up,open=false]#plain"}};
            case OBSERVATORY -> new String[][]{{"bookshelf", "bookshelf", "bookshelf"}, {"lectern[facing=@,has_book=false,powered=false]"}, {"bookshelf", "bookshelf", "lantern[hanging=false]"}, {"cartography_table", null, "map,compass,spyglass"}, {"amethyst_block", "amethyst_cluster[facing=up]"}, {"brewing_stand"}};
            case WATCH -> new String[][]{{"polished_blackstone", null, "iron_sword,shield,iron_spear"}, {"polished_blackstone", null, "crossbow,arrow,bow"}, {"barrel[facing=up,open=false]#plain", "lantern[hanging=false]"}, {"polished_tuff_stairs[facing=!,half=bottom,shape=straight]"}, {"grindstone[face=floor,facing=@]"}, null};
            case WEAVER -> new String[][]{{"loom[facing=@]", null, "string,shears,string"}, {"white_wool", "red_wool"}, {"blue_wool", "yellow_wool"}, {"barrel[facing=up,open=false]#loot/barrel", "candle[candles=3,lit=true]"}, {"water_cauldron[level=3]"}, {"loom[facing=@]"}, {"green_wool", "white_wool", "light_gray_wool"}};
            default -> new String[][]{{"crafting_table", "potted_fern"}, {"furnace[facing=@,lit=true]", "polished_blackstone_brick_wall"}, {"barrel[facing=up,open=false]#loot/barrel", "candle[candles=2,lit=true]"}, {"bookshelf", "bookshelf"}, {"dark_oak_stairs[facing=!,half=bottom,shape=straight]"}, {"water_cauldron[level=3]"}, null};
        };
        int n = 0;
        for (int[] a : wall) {
            if (lane(a[0], a[1], left, back)) continue;
            String[] s = what[n++ % what.length];
            if (s == null) continue;
            for (int y = 0; y < s.length; y++) if (s[y] != null) {
                String b = s[y].replace("@", c.dir(a[2])).replace("!", c.dir(a[2] + 2));
                if (b.indexOf('[') < 0 && b.indexOf(',') > 0) c.rack(a[0], y + 1, a[1], a[2], b);
                else c.b(a[0], y + 1, a[1], b);
            }
        }
        // two tables with seats, away from the ways in
        if (kind != FORGE) for (int s = -1; s <= 1; s += 2) {
            int u = 4, v = 4 * s;
            c.b(u, 1, v, "dark_oak_slab[type=top]");
            c.b(u, 2, v, "candle[candles=4,lit=true]");
            c.stair(u - 1, 1, v, "dark_oak_planks", 3, false);
            c.stair(u + 1, 1, v, "dark_oak_planks", 1, false);
        } else {
            c.b(4, 1, 4, "anvil[facing=" + c.dir(0) + "]");
            for (int y = 3; y <= WALL; y++) c.b(4, y, -3, "iron_chain[axis=y]");
            for (int y = 4; y <= WALL; y++) c.b(-3, y, 4, "iron_chain[axis=y]");
        }
        // the loft: beds and what people keep beside them
        String cover = kind == WATCH ? "black" : colour;
        int r = 5;
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            if (kind == WATCH) c.bunk(4 * s, loft + 1, 3 * t, s > 0 ? 1 : 3, cover);
            else c.bed(4 * s, loft + 1, 3 * t, s > 0 ? 1 : 3, cover);
            c.b(r * s, loft + 1, 2 * t, "barrel[facing=up,open=false]#" + (s * t > 0 ? "loot/barrel" : "plain"));
            c.b(r * s, loft + 2, 2 * t, s > 0 ? "candle[candles=2,lit=true]" : "potted_blue_orchid");
        }
        c.chest(0, loft + 1, 5, 2, kind == WATCH ? "watch" : kind == TAVERN ? "tower" : "house");
        c.b(1, loft + 1, 5, "bookshelf");
        c.b(-1, loft + 1, 5, "bookshelf");
        String[] folk = switch (kind) {
            case TAVERN -> new String[]{"villager:butcher", "villager:fisherman", "city_guard"};
            case FORGE -> new String[]{"villager:toolsmith", "villager:armorer"};
            case FLETCHER -> new String[]{"villager:fletcher", "villager:leatherworker"};
            case OBSERVATORY -> new String[]{"villager:librarian", "villager:cleric"};
            case WATCH -> new String[]{"city_guard", "city_guard"};
            case WEAVER -> new String[]{"villager:shepherd", "villager:leatherworker"};
            default -> new String[]{"villager:mason", "villager:farmer"};
        };
        int[][] at = {{-2, -3}, {-3, 2}, {3, 2}};
        for (int i = 0; i < folk.length; i++) c.being(at[i][0], kind == FORGE ? 1 : 1, at[i][1], folk[i]);
        String sign = switch (kind) {
            case TAVERN -> "|The Hanging|Lantern";
            case FORGE -> "|Chainwright";
            case FLETCHER -> "|Fletcher";
            case OBSERVATORY -> "|Roof watchers";
            case WEAVER -> "|Weaver";
            case WATCH -> "|Upper Watch";
            default -> null;
        };
        if (sign != null) {
            // beside the door, outside
            if (left) c.sign(rock ? -10 : -9, 2, 2, 3, sign);
            else c.sign(2, 2, rock ? -10 : -9, 2, sign);
            if (rock) c.b(left ? -9 : 2, 2, left ? 2 : -9, "polished_tuff");
        }
    }

    /** A garden on an open floor of stone: beds of roots, mushrooms and berries round a basin, under a frame of beams that hangs from the rock. */
    private static void garden(GCanvas c, int id, boolean left, boolean back) {
        for (int u = -10; u <= 10; u++) for (int v = -10; v <= 10; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            double d = Math.hypot(u, v);
            if (d > 11.6) continue;
            boolean rim = d > 10.2, way = lane(u, v, left, back) || Math.abs(u) <= 1 && m <= 9 || Math.abs(v) <= 1 && m <= 9 || m == 9 || d > 8.8;
            for (int y = 1; y <= 5; y++) c.e(u, y, v);
            c.b(u, -1, v, rim ? "deepslate_brick_slab[type=top]" : "deepslate_bricks");
            for (int y = -2; y >= -7; y--) if (d <= 11 + y * 1.4) c.b(u, y, v, "@rough");
            boolean pool = d < 2.5;
            c.b(u, 0, v, rim ? "polished_blackstone_bricks" : pool ? "water[level=0]" : way ? "@floor" : Math.abs(u) % 4 == 0 && Math.abs(v) == 5 ? "water[level=0]" : u * v > 0 ? "farmland[moisture=7]" : (u > 0 ? "mycelium" : "moss_block"));
            if (pool) c.b(u, -2, v, "deepslate_bricks");
            if (rim && !lane(u, v, left, back)) c.b(u, 1, v, "deepslate_brick_wall");
            if (rim || way || pool || Math.abs(u) % 4 == 0 && Math.abs(v) == 5) continue;
            float r = c.rnd(u, 1, v, 168);
            if (u * v > 0) c.b(u, 1, v, u > 0 ? "potatoes[age=7]" : "carrots[age=7]");
            else if (u > 0) c.b(u, 1, v, r < 0.35 ? "brown_mushroom" : r < 0.7 ? "red_mushroom" : "minecraft:air");
            else c.b(u, 1, v, r < 0.3 ? "azalea" : r < 0.5 ? "flowering_azalea" : r < 0.75 ? "moss_carpet" : "minecraft:air");
        }
        // four piers of rock carry the floor, beams between them carry vines of glowing berries
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            int u = 7 * s, v = 7 * t;
            for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                for (int y = 0; y < 6; y++) c.b(u + a * s, y, v + b * t, "polished_basalt[axis=y]");
                c.hang(u + a * s, 6, v + b * t, "@rough");
            }
        }
        for (int s = -1; s <= 1; s += 2) for (int k = -6; k <= 6; k++) {
            c.b(k, 6, 7 * s, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            c.b(7 * s, 6, k, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
            if (k % 3 == 0 && k != 0) {
                c.b(k, 5, 7 * s, "cave_vines_plant[berries=true]");
                c.b(k, 4, 7 * s, "cave_vines[age=25,berries=true]");
                c.b(7 * s, 5, k, "cave_vines[age=25,berries=true]");
            }
            if (k == 0) {
                c.lamp(0, 5, 7 * s, false, true);
                c.lamp(7 * s, 5, 0, false, true);
            }
        }
        c.barrel(5, 1, 9, "barrel");
        c.b(-5, 1, 9, "composter[level=6]");
        c.b(9, 1, 4, "bee_nest[facing=" + c.dir(3) + ",honey_level=5]");
        c.being(2, 1, 5, "villager:farmer");
        c.being(-2, 1, 5, "villager:farmer");
    }
}
