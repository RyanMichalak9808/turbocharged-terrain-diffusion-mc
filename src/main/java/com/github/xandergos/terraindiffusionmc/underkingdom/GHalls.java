package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * Places of the common people and of the crown between the walls: the night market on the back road with the royal bank
 * beside it, the craftsmen's quarter and the people's hall behind them, the row of taverns inside the great gate and the
 * tower of the court mage.
 */
final class GHalls {
    static final int MARKET_V = -168, BANK_U = 62, CRAFT_U = 118, CRAFT_V = -325, MAGE_U = 290, MAGE_V = -105;
    private static final String[] CLOTH = {"red", "orange", "yellow", "lime", "cyan", "light_blue", "purple", "magenta"};

    private GHalls() {
    }

    static void layout(GPlan p) {
        p.add(GPart.local(p, "night market", 0, MARKET_V, 0, 34, 34, true, GHalls::market));
        p.add(GPart.local(p, "royal bank", BANK_U, MARKET_V, 3, 17, 24, true, GHalls::bank));
        p.add(GPart.local(p, "people's hall", -54, CRAFT_V, 1, 17, 28, true, GHalls::people));
        p.add(GPart.local(p, "mage tower", MAGE_U, MAGE_V, 2, 23, 23, true, GHalls::mage));
        for (int k = 0; k < 10; k++) {
            int n = k, s = k < 5 ? 1 : -1, u = CRAFT_U - 34 + k % 5 * 17;
            p.add(GPart.local(p, "workshop", u, CRAFT_V + 15 * s, s > 0 ? 2 : 0, 8, 12, true, c -> workshop(c, n)));
        }
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 3; k++) {
            int n = k + (s > 0 ? 3 : 0);
            p.add(GPart.local(p, "craftsman's house", CRAFT_U - 26 + k * 26, CRAFT_V + 39 * s, s > 0 ? 0 : 2, 7, 9, true, c -> GHouse.dwelling(c, 5, 6, 2, GHouse.VILLAGE[n % 3], 700 + n, "house", null)));
        }
        // lamps down the middle of both lanes
        for (int k = 0; k < 4; k++) lamp(p, CRAFT_U - 25 + k * 17, CRAFT_V + (k % 2 == 0 ? 2 : -2));
        for (int k = 0; k < 6; k++) lamp(p, 47 + k * 23, GPlan.GATE_LANE + (k % 2 == 0 ? 1 : -1));
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 5; k++) lamp(p, -84 + k * 17, CRAFT_V + 23 * s);
        for (int k = -1; k <= 1; k++) lamp(p, -94, CRAFT_V + 12 * k);
        GTaverns.layout(p);
        // homes and shops fill the row between the taverns
        for (int[] a : new int[][]{{88, -17, 0}, {106, -17, 0}, {150, -17, 0}, {125, 17, 2}, {76, 17, 2}}) {
            int id = 760 + a[0];
            if (a[0] != 76) p.add(GPart.local(p, "row house", a[0], GPlan.GATE_LANE + a[1], a[2], 7, 9, true, c -> GHouse.dwelling(c, 5, 7, 2, GHouse.VILLAGE[id % 3], id, "house", null)));
        }
    }

    /** A tall lamp with four arms. */
    private static void lamp(GPlan p, int u, int v) {
        p.add(GPart.local(p, "lane lamp", u, v, 0, 1, 1, true, c -> {
            c.b(0, 0, 0, "polished_blackstone");
            c.b(0, 1, 0, "chiseled_polished_blackstone");
            for (int y = 2; y <= 6; y++) c.b(0, y, 0, "polished_blackstone_brick_wall");
            c.b(0, 7, 0, "waxed_copper_block");
            for (int k = 0; k < 4; k++) {
                c.b(GPlan.DX[k], 7, GPlan.DZ[k], "waxed_cut_copper");
                c.lamp(GPlan.DX[k], 6, GPlan.DZ[k], false, true);
            }
            c.b(0, 8, 0, "shroomlight");
        }));
    }

    // ---- the night market ----

    private static void market(GCanvas c) {
        for (int u = -33; u <= 33; u++) for (int v = -33; v <= 33; v++) {
            double d = Math.hypot(u, v);
            if (d > 33) continue;
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, Math.abs(d - 32) < 1 || Math.abs(d - 20) < 0.8 ? "waxed_weathered_cut_copper" : (u + v & 1) == 0 ? "polished_deepslate" : "deepslate_tiles");
        }
        // two rings of stalls, the middle of the road stays free
        int id = 0;
        for (int ring = 0; ring < 2; ring++) {
            int n = ring == 0 ? 8 : 14, r = ring == 0 ? 14 : 27;
            for (int k = 0; k < n; k++) {
                double a = (k + 0.5) * Math.PI * 2 / n;
                int u = (int) Math.round(Math.sin(a) * r), v = (int) Math.round(Math.cos(a) * r);
                if (Math.abs(u) < 7 || u > 18 && Math.abs(v) < 6) continue;
                // the counter looks at the middle of the ring road
                int face = Math.abs(u) > Math.abs(v) ? u > 0 ? 3 : 1 : v > 0 ? 2 : 0;
                int no = id++;
                GWall.shifted(c, u, 0, v, ring == 0 ? face + 2 : face, q -> stall(q, no));
            }
        }
        // poles with strings of lanterns across the square
        int[][] pole = new int[8][];
        for (int k = 0; k < 8; k++) {
            double a = (k + 0.25) * Math.PI / 4;
            pole[k] = new int[]{(int) Math.round(Math.sin(a) * 21), (int) Math.round(Math.cos(a) * 21)};
            c.beam(pole[k][0], 1, pole[k][1], pole[k][0], 11, pole[k][1], "stripped_dark_oak_log");
            c.b(pole[k][0], 12, pole[k][1], "waxed_copper_block");
            c.b(pole[k][0], 0, pole[k][1], "polished_blackstone");
        }
        c.beam(0, 1, 0, 0, 14, 0, "stripped_dark_oak_log");
        c.b(0, 15, 0, "waxed_copper_block");
        c.b(0, 16, 0, "lightning_rod[facing=up]");
        for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) if (Math.abs(u) + Math.abs(v) <= 3) c.b(u, 1, v, u == 0 && v == 0 ? "stripped_dark_oak_log[axis=y]" : Math.max(Math.abs(u), Math.abs(v)) == 2 ? "polished_blackstone_brick_slab[type=bottom]" : "polished_blackstone_bricks");
        for (int k = 0; k < 8; k++) {
            rope(c, 0, 14, 0, pole[k][0], 11, pole[k][1], k);
            rope(c, pole[k][0], 11, pole[k][1], pole[(k + 1) % 8][0], 11, pole[(k + 1) % 8][1], k + 3);
        }
        c.being(3, 1, 8, "villager:fisherman");
        c.being(-4, 1, -9, "villager:shepherd");
    }

    /** A sagging rope of fence rails with a lantern on every third block. */
    private static void rope(GCanvas c, int u0, int y0, int v0, int u1, int y1, int v1, int seed) {
        int n = Math.max(Math.abs(u1 - u0), Math.abs(v1 - v0));
        for (int i = 1; i < n; i++) {
            double t = i / (double) n;
            int u = (int) Math.round(u0 + (u1 - u0) * t), v = (int) Math.round(v0 + (v1 - v0) * t), y = (int) Math.round(y0 + (y1 - y0) * t - 2.4 * 4 * t * (1 - t));
            c.b(u, y, v, i % 3 == 1 ? CLOTH[(i / 3 + seed) % 8] + "_wool" : "dark_oak_slab[type=top]");
            if (i % 3 == 1) c.lamp(u, y - 1, v, (i / 3 + seed) % 4 == 3, true);
        }
    }

    private static void stall(GCanvas c, int id) {
        String a = CLOTH[id % 8], b = id % 2 == 0 ? "white" : CLOTH[(id + 3) % 8];
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) for (int y = 1; y <= 3; y++) c.b(2 * s, y, t, "spruce_fence");
        for (int u = -3; u <= 3; u++) for (int v = -2; v <= 2; v++) c.b(u, v == -2 || v == 2 ? 4 : v == 0 ? 5 : 4, v, (u & 1) == 0 ? a + "_wool" : b + "_wool");
        for (int u = -3; u <= 3; u++) for (int v = -1; v <= 1; v += 2) c.b(u, 5, v, (u & 1) == 0 ? a + "_carpet" : b + "_carpet");
        c.lamp(0, 4, 0, false, true);
        for (int u = -1; u <= 1; u++) c.b(u, 1, 1, "barrel[facing=up,open=false]#" + (u == 0 && id % 3 == 0 ? "loot/barrel" : "plain"));
        String[] goods = {"potted_torchflower", "candle[candles=4,lit=true]", "decorated_pot[facing=" + c.dir(0) + "]", "melon", "pumpkin", "amethyst_cluster[facing=up]", "cake[bites=0]", "potted_blue_orchid", "brewing_stand", "honeycomb_block", "white_carpet", "potted_cactus"};
        for (int u = -1; u <= 1; u++) c.b(u, 2, 1, goods[Math.floorMod(id * 3 + u * 5, goods.length)]);
        if (id % 2 == 0) c.rack(0, 3, -1, 0, id % 4 == 0 ? "bread,apple,cookie" : "amethyst_shard,clock,compass");
        if (id % 2 == 0) {
            c.b(0, 3, -2, "spruce_planks");
            c.b(0, 1, -2, "spruce_fence");
            c.b(0, 2, -2, "spruce_fence");
        }
        c.b(-2, 1, 0, a + "_wool");
        c.b(2, 1, 0, id % 2 == 0 ? "loom[facing=" + c.dir(0) + "]" : "composter[level=0]");
    }

    // ---- the royal bank ----

    /** Every thief's first idea: a temple of money with a strong door that stands open and very little behind it. */
    private static void bank(GCanvas c) {
        int w = 13, d = 17, h = 14;
        for (int u = -w - 2; u <= w + 2; u++) for (int v = -d - 1; v <= d + 5; v++) {
            c.leg(u, 0, v, "@rough");
            boolean stepped = v > d + 2 || Math.abs(u) > w + 1;
            c.b(u, 0, v, "@floor");
            if (!stepped) c.b(u, 1, v, Math.abs(u) == w + 1 || v == d + 2 || v == -d - 1 ? "polished_tuff" : (u + v & 1) == 0 ? "polished_deepslate" : "calcite");
            else if (v == d + 3) c.stair(u, 1, v, "polished_tuff", 2, false);
            for (int y = 2; y <= h + 1; y++) if (!stepped) c.e(u, y, v);
        }
        for (int u = -w; u <= w; u++) for (int v = -d; v <= d - 6; v++) {
            boolean side = Math.abs(u) == w, end = v == -d || v == d - 6;
            if (!side && !end) continue;
            for (int y = 2; y <= h; y++) {
                boolean door = v == d - 6 && GCanvas.arch(u, y - 2, 3, 5), window = side && Math.floorMod(v, 6) < 2 && y > 5 && y < 11;
                c.b(u, y, v, door ? "minecraft:air" : window ? "yellow_stained_glass" : y == 12 || y == 3 ? "waxed_cut_copper" : "@tuff");
            }
        }
        // the portico and the pediment
        for (int u = -12; u <= 12; u += 6) for (int y = 2; y <= h; y++) for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) c.b(u + (u > 0 ? -a : a), y, d - b, y == 2 || y == h ? "chiseled_tuff_bricks" : "quartz_pillar[axis=y]");
        for (int u = -w - 1; u <= w + 1; u++) for (int v = -d - 1; v <= d + 1; v++) {
            int rise = (w + 1 - Math.abs(u)) / 2;
            boolean end = v == d || v == -d;
            c.b(u, h + 1, v, "polished_tuff");
            for (int y = 1; y <= rise; y++) if (end) c.b(u, h + 1 + y, v, Math.hypot(u, y - 3) < 2.3 ? "gold_block" : "@tuff");
            c.b(u, h + 2 + rise, v, (w + 1 - Math.abs(u)) % 2 == 0 ? P.slab("waxed_cut_copper", false) : "waxed_cut_copper");
            if ((w + 1 - Math.abs(u)) % 2 == 0) c.b(u, h + 1 + rise, v, rise == 0 ? "polished_tuff" : "waxed_cut_copper");
        }
        // counters with bars, a red carpet, lamps
        for (int v = -4; v <= 9; v++) c.b(0, 2, v, "red_carpet");
        for (int s = -1; s <= 1; s += 2) {
            for (int v = -3; v <= 7; v++) {
                c.b(6 * s, 2, v, "polished_blackstone_bricks");
                c.b(6 * s, 3, v, v % 3 == 0 ? "polished_blackstone_brick_wall" : "iron_bars");
                c.b(6 * s, 4, v, v % 3 == 0 ? "waxed_copper_block" : "iron_bars");
            }
            for (int v = -1; v <= 5; v += 3) c.b(9 * s, 2, v, v == 2 ? "lectern[facing=" + c.dir(s > 0 ? 3 : 1) + ",has_book=false]" : "bookshelf");
            for (int v = -2; v <= 8; v += 5) {
                c.chain(3 * s, 11, h, v);
                c.lamp(3 * s, 10, v, false, true);
                c.chain(9 * s, 11, h, v);
                c.lamp(9 * s, 10, v, false, true);
            }
            GWall.bowl(c, 10 * s, 4, d + 4, 2, 2);
            c.b(10 * s, 1, d + 4, "polished_blackstone_bricks");
            c.b(10 * s, 2, d + 4, "polished_blackstone_bricks");
        }
        // the strong room: a wall of iron and a round door of copper that nobody closed
        for (int u = -w + 1; u < w; u++) for (int y = 2; y <= h; y++) {
            double r = Math.hypot(u, y - 5);
            if (r < 2.6 || y == 2 && Math.abs(u) <= 1) c.b(u, y, -7, "minecraft:air");
            else c.b(u, y, -7, r < 3.8 ? "waxed_copper_block" : r < 6 || y % 4 == 0 ? "iron_block" : "polished_deepslate");
        }
        for (int v = -6; v <= -3; v++) for (int y = 3; y <= 7; y++) if (Math.hypot(v + 4.5, y - 5) < 2.6) c.b(-4, y, v, Math.hypot(v + 4.5, y - 5) < 1 ? "waxed_chiseled_copper" : "iron_block");
        for (int s = -1; s <= 1; s += 2) {
            for (int v = -15; v <= -9; v += 3) {
                c.chest(11 * s, 2, v, s > 0 ? 3 : 1, "bank");
                c.b(11 * s, 2, v + 1, "decorated_pot[facing=" + c.dir(s > 0 ? 3 : 1) + "]");
                for (int y = 4; y <= 6; y++) c.b(12 * s, y, v, "waxed_copper_trapdoor[facing=" + c.dir(s > 0 ? 3 : 1) + ",half=bottom,open=true]");
            }
            c.b(4 * s, 2, -14, "gold_block");
            c.b(3 * s, 2, -14, "iron_block");
            c.b(4 * s, 3, -14, "iron_block");
            c.lamp(6 * s, 2, -11, false, false);
        }
        c.chain(0, 11, h, -12);
        c.lamp(0, 10, -12, false, true);
        c.being(8, 2, 2, "villager:librarian");
        c.being(-8, 2, 2, "villager:librarian");
    }

    // ---- the people's hall ----

    private static void people(GCanvas c) {
        int w = 15, d = 22, h = 15;
        GMason.hall(c, w, d, h, "@wall", "waxed_weathered_cut_copper", "orange_stained_glass", false);
        GMason.columns(c, 9, 15, h, 6);
        // a platform for speakers, benches for everyone else, the banners of the guilds
        c.box(-8, 1, -20, 8, 1, -14, "polished_blackstone_bricks");
        for (int u = -8; u <= 8; u++) c.stair(u, 1, -13, "polished_blackstone_bricks", 2, false);
        c.b(0, 2, -15, "lectern[facing=" + c.dir(0) + ",has_book=true]#history:people");
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 3; k++) c.stair(s * (3 + 2 * k), 2, -18, "dark_oak_planks", 2, false);
            for (int v = -9; v <= 12; v += 3) for (int u = 2; u <= 7; u++) c.stair(u * s, 1, v, "spruce_planks", 0, false);
            for (int v = -15; v <= 15; v += 6) {
                c.b(8 * s, 9, v, CLOTH[Math.floorMod(v + s, 8)] + "_wall_banner[facing=" + c.dir(s > 0 ? 3 : 1) + "]");
                c.b(8 * s, 5, v, "lantern[hanging=false]");
                c.b(8 * s, 4, v, "polished_blackstone_brick_wall");
            }
            for (int v = -12; v <= 12; v += 6) c.b(12 * s, 1, v, v % 12 == 0 ? "barrel[facing=up,open=false]#loot/barrel" : "potted_torchflower");
            c.b(7 * s, 2, -19, "chiseled_polished_blackstone");
            c.b(7 * s, 3, -19, "polished_blackstone_brick_wall");
            c.lamp(7 * s, 4, -19, true, false);
        }
        for (int v = -16; v <= 16; v++) c.b(0, 1, v, v > -13 ? "red_carpet" : v == -13 ? "polished_blackstone_brick_stairs[facing=" + c.dir(2) + ",half=bottom]" : "polished_blackstone_bricks");
        // the bell that calls them, in an arch over the door
        for (int s = -1; s <= 1; s += 2) c.box(3 * s, h + w - 2, d, 3 * s, h + w + 7, d, "@wall");
        c.box(-3, h + w + 8, d, 3, h + w + 8, d, "polished_tuff");
        for (int u = -2; u <= 2; u++) for (int y = h + w + 2; y <= h + w + 7; y++) c.b(u, y, d, "minecraft:air");
        c.b(0, h + w + 7, d, "bell[attachment=ceiling,facing=" + c.dir(0) + ",powered=false]");
        for (int s = -1; s <= 1; s += 2) for (int v = 24; v <= 27; v += 3) if (v == 27) GHouse.lampPost(c, 7 * s, v, false);
        c.being(4, 1, 0, "villager:cleric");
    }

    // ---- the craftsmen's quarter ----

    private static void workshop(GCanvas c, int n) {
        GHouse.Style[] st = {GHouse.TIMBER, GHouse.STONE, GHouse.BRICK, GHouse.ARMY};
        GHouse.shell(c, 6, 8, 2, 5, st[n * 3 % 4], true);
        GHouse.stair(c, 6, 8, 0, 5, "spruce_planks");
        String[][] kit = {
                {"loom", "white_wool", "red_wool", "villager:shepherd"}, {"stonecutter", "polished_tuff", "calcite", "villager:mason"}, {"smithing_table", "iron_block", "waxed_copper_block", "villager:weaponsmith"},
                {"fletching_table", "spruce_planks", "stripped_birch_log[axis=y]", "villager:fletcher"}, {"crafting_table", "bookshelf", "bookshelf", "villager:librarian"}, {"furnace", "orange_stained_glass", "light_blue_stained_glass", "villager:mason"},
                {"cauldron", "brown_wool", "stripped_oak_log[axis=y]", "villager:leatherworker"}, {"crafting_table", "terracotta", "white_glazed_terracotta[facing=north]", "villager:toolsmith"}, {"blast_furnace", "gold_block", "amethyst_block", "villager:armorer"}, {"smoker", "honeycomb_block", "yellow_wool", "villager:butcher"}};
        String[] k = kit[n];
        String tool = k[0].equals("loom") || k[0].equals("stonecutter") ? k[0] + "[facing=" + c.dir(3) + "]" : k[0].contains("furnace") || k[0].equals("smoker") ? k[0] + "[facing=" + c.dir(3) + ",lit=true]" : k[0];
        // benches along the right wall, stock along the back, a counter to the street
        for (int v = -5; v <= 3; v += 2) {
            c.b(5, 1, v, v % 4 == -1 ? tool : "spruce_slab[type=top]");
            c.b(5, 1, v + 1, v < 2 ? k[1] : "crafting_table");
        }
        for (int u = -2; u <= 4; u++) for (int y = 1; y <= 1 + (u & 1); y++) c.b(u, y, -7, (u + y & 1) == 0 ? k[1] : k[2]);
        c.barrel(-2, 1, -6, "barrel");
        c.chest(-5, 1, 6, 1, n == 2 || n == 8 ? "smith" : "house");
        c.lamp(0, 4, -3, false, true);
        c.lamp(0, 4, 4, false, true);
        c.bed(4, 6, -6, 2, CLOTH[n % 8]);
        c.b(4, 6, 0, "bookshelf");
        c.b(4, 6, 2, "crafting_table");
        c.lamp(0, 9, 0, false, true);
        c.b(0, 10, 0, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
        c.being(1, 1, 0, k[3]);
        // stock and an awning in front, the guild's sign on an arm
        for (int u = 2; u <= 6; u++) for (int v = 9; v <= 11; v++) c.b(u, 4 - (v - 9) / 2, v, ((u & 1) == 0 ? CLOTH[n % 8] : "white") + "_wool");
        c.beam(6, 1, 11, 6, 2, 11, "stripped_dark_oak_log");
        for (int u = 3; u <= 5; u++) {
            c.leg(u, 0, 9, "cobbled_deepslate");
            c.b(u, 0, 9, "@floor");
            c.b(u, 1, 9, u == 4 ? k[2] : k[1]);
        }
        c.beam(-4, 7, 9, -4, 7, 11, "stripped_dark_oak_log");
        c.b(-4, 6, 11, "iron_chain[axis=y]");
        c.b(-4, 5, 11, k[1]);
        c.b(-4, 6, 10, "iron_chain[axis=y]");
        c.b(-4, 5, 10, k[2]);
    }

    // ---- the mage's tower ----

    /** Outer radius of the tower at a height: slender in the middle, wide at the head. The stair inside stays as narrow as it can be. */
    private static double girth(int y, int top) {
        double t = y / (double) top;
        return 13.4 - 2.2 * Math.sin(Math.min(1, t * 1.25) * Math.PI) + (y > top - 14 ? (y - top + 14) * 0.18 : 0);
    }

    private static final double WELL = 3.7;

    private static void mage(GCanvas c) {
        int top = Math.min(62, c.roof(0, 0) - 32);
        for (int u = -22; u <= 22; u++) for (int v = -22; v <= 22; v++) {
            double d = Math.hypot(u, v);
            if (d > 22) continue;
            c.leg(u, 0, v, "@rough");
            c.b(u, 0, v, Math.abs(d - 18.5) < 0.6 ? "amethyst_block" : d > 21 ? "polished_blackstone" : (Math.floorMod((int) Math.round(Math.atan2(u, v) * 8 / Math.PI), 2) == 0) == d < 16 ? "polished_deepslate" : "smooth_basalt");
        }
        for (int y = 1; y <= top; y++) {
            double r = girth(y, top);
            boolean floor = y % 12 == 0 && y < top - 6;
            for (int u = -17; u <= 17; u++) for (int v = -17; v <= 17; v++) {
                double d = Math.hypot(u, v);
                if (d > r + 0.4) continue;
                if (d > r - 1.1) {
                    double wind = Math.atan2(u, v) / (2 * Math.PI) - y / 26.0;
                    wind -= Math.floor(wind);
                    boolean door = v > 0 && GCanvas.arch(u, y - 1, 1, 3), window = (wind > 0.48 && wind < 0.55 || wind > 0.8 && wind < 0.85) && y % 4 != 0 && y > 5;
                    c.b(u, y, v, door ? "minecraft:air" : wind < 0.045 ? "amethyst_block" : window ? y % 4 == 2 ? "pearlescent_froglight[axis=y]" : "purple_stained_glass" : y % 12 == 0 ? "waxed_weathered_cut_copper" : "@wall");
                } else if (d <= 1.1) c.b(u, y, v, "polished_blackstone_bricks");
                else c.b(u, y, v, floor && d > WELL ? d > r - 2.2 ? "polished_blackstone_bricks" : Math.floorMod((int) Math.round(d), 4) == 0 ? "purple_glazed_terracotta[facing=north]" : "dark_oak_planks" : "minecraft:air");
            }
        }
        c.spiral(0, 0, 1.1, WELL, 0, top, 6, 0.25, "polished_blackstone_bricks");
        c.disc(0, 0, 0, 12, "@floor");
        for (int f = 0, y = 0; y < top - 6; f++, y += 12) study(c, f, y, girth(y + 1, top) - 1.9);
        // the observatory: a floor, open arches, a lens on a brass ring, the roof
        for (int u = -17; u <= 17; u++) for (int v = -17; v <= 17; v++) {
            double d = Math.hypot(u, v);
            if (d > 16.4) continue;
            if (d > WELL) c.b(u, top, v, d > 14.5 ? "waxed_weathered_cut_copper" : Math.abs(d - 9) < 0.6 ? "amethyst_block" : "polished_blackstone_bricks");
            for (int y = 1; y <= 8; y++) {
                boolean post = d > 14.4 && d <= 15.8 && Math.abs(Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(u, v))), 45) - 22) > 17;
                c.b(u, top + y, v, post ? "polished_basalt[axis=y]" : y == 1 && d > 14.8 && d <= 15.8 ? "polished_blackstone_brick_wall" : y == 8 && d > 14 ? "waxed_weathered_cut_copper" : "minecraft:air");
            }
            for (int y = 0; y <= 20; y++) if (Math.abs(d - 16.4 * Math.pow(1 - y / 21.0, 1.25)) < 1.2) c.b(u, top + 9 + y, v, y % 6 == 5 ? "amethyst_block" : "waxed_oxidized_cut_copper");
        }
        c.b(0, top + 30, 0, "lightning_rod[facing=up]");
        for (int k = 0; k < 8; k++) {
            int u = (int) Math.round(Math.cos(k * Math.PI / 4) * 11.6), v = (int) Math.round(Math.sin(k * Math.PI / 4) * 11.6);
            c.b(u, top + 10, v, "pearlescent_froglight[axis=y]");
            c.b(u, top + 11, v, "waxed_oxidized_cut_copper");
        }
        c.chest2(10, top + 1, 2, 3, "library");
        c.b(8, top + 1, -7, "lectern[facing=" + c.dir(0) + ",has_book=true]#history:mage");
        c.b(-8, top + 1, -7, "enchanting_table");
        for (int k = 0; k < 3; k++) c.b(-11, top + 1, -2 + 2 * k, k == 1 ? "cauldron" : "brewing_stand");
        for (int u = 7; u <= 11; u++) c.b(u, top + 1, 7, u % 2 == 1 ? "cartography_table" : "bookshelf");
        for (int k = 0; k < 40; k++) {
            int u = (int) Math.round(Math.cos(k * Math.PI / 20) * 4.4), y = (int) Math.round(Math.sin(k * Math.PI / 20) * 4.4);
            if (y > -5) c.b(u, top + 6 + y, -10, "waxed_cut_copper");
        }
        for (int u = -3; u <= 3; u++) for (int y = 3; y <= 9; y++) if (Math.hypot(u, y - 6) < 3.2) c.b(u, top + y, -10, Math.hypot(u, y - 6) < 1.2 ? "sea_lantern" : "light_blue_stained_glass");
        // crystals that hang in the air round the tower
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + 0.4;
            int u = (int) Math.round(Math.cos(a) * 19.4), v = (int) Math.round(Math.sin(a) * 19.4), y = 10 + (k * 17) % Math.max(20, top - 18);
            c.ball(u, y, v, 1.4, 3, 1.4, "amethyst_block");
            c.b(u, y, v, "pearlescent_froglight[axis=y]");
        }
        for (int s = -1; s <= 1; s += 2) c.lamp(3 * s, 1, 16, true, false);
        c.being(0, 1, 18, "villager:librarian");
    }

    /** One storey of the tower: a wide round room, with its furniture along the wall and in the middle of the floor. */
    private static void study(GCanvas c, int f, int y, double wall) {
        // {bookcases, bench, thing on the bench, thing between}
        String[][] kit = {{"bookshelf", "dark_oak_slab[type=top]", "candle[candles=3,lit=true]", "potted_blue_orchid"}, {"barrel[facing=up,open=false]#plain", "polished_blackstone_slab[type=top]", "brewing_stand", "water_cauldron[level=3]"},
                {"bookshelf", "bookshelf", "candle[candles=4,lit=true]", "chiseled_bookshelf[facing=north]"}, {"bookshelf", "cartography_table", "lantern[hanging=false]", "amethyst_block"}, {"bookshelf", "dark_oak_planks", "decorated_pot[facing=north]", "potted_wither_rose"}};
        String[] m = kit[f % 5];
        for (int k = 0; k < 28; k++) {
            double a = k * Math.PI / 14;
            int u = (int) Math.round(Math.sin(a) * wall), v = (int) Math.round(Math.cos(a) * wall);
            if (f == 0 && v > 5 && Math.abs(u) < 4 || c.full(u, y + 1, v)) continue;
            int s = k % 7;
            if (s < 3) for (int h = 1; h <= (f == 1 ? 2 : 4); h++) c.b(u, y + h, v, h == 4 ? "dark_oak_slab[type=bottom]" : m[0]);
            else if (s < 6) {
                c.b(u, y + 1, v, m[1]);
                if (s == 4 || f == 1) c.b(u, y + 2, v, m[2]);
            } else c.b(u, y + 1, v, m[3]);
        }
        // lamps under the ceiling and a carpet ring
        for (int k = 0; k < 8; k++) {
            int u = (int) Math.round(Math.cos(k * Math.PI / 4 + 0.4) * 7), v = (int) Math.round(Math.sin(k * Math.PI / 4 + 0.4) * 7);
            c.b(u, y + 11, v, "pearlescent_froglight[axis=y]");
            c.b(u, y + 10, v, "end_rod[facing=down]");
        }
        switch (f % 5) {
            case 0 -> {
                // where visitors wait: a desk, chairs, a star in a cage of copper
                for (int v = -3; v <= 3; v++) c.b(-7, y + 1, v, "dark_oak_slab[type=top]");
                c.b(-7, y + 2, 0, "candle[candles=4,lit=true]");
                c.b(-7, y + 2, 2, "lectern[facing=" + c.dir(1) + ",has_book=false]");
                for (int v = -2; v <= 2; v += 2) c.stair(7, y + 1, v, "dark_oak_planks", 1, false);
            }
            case 1 -> {
                // the laboratory: a table with a still on it
                for (int u = 6; u <= 7; u++) for (int v = -3; v <= 3; v++) c.b(u, y + 1, v, "polished_blackstone_slab[type=top]");
                for (int v = -3; v <= 3; v += 2) c.b(6 + (v & 2) / 2, y + 2, v, v == 1 ? "candle[candles=2,lit=true]" : "brewing_stand");
                c.ball(-7, y + 2, 0, 1.6, 1.8, 1.6, "waxed_copper_block");
                c.b(-7, y + 4, 0, "lightning_rod[facing=up]");
                c.barrel(-6, y + 1, 4, "library");
            }
            case 2 -> {
                // the enchanting table inside its ring of books
                c.b(0, y + 1, -7, "enchanting_table");
                for (int u = -2; u <= 2; u++) for (int v = -9; v <= -5; v++) if (Math.max(Math.abs(u), Math.abs(v + 7)) == 2 && !(v == -5 && Math.abs(u) < 2)) for (int h = 1; h <= 2; h++) c.b(u, y + h, v, "bookshelf");
                c.b(6, y + 1, 5, "lectern[facing=" + c.dir(2) + ",has_book=false]");
                c.chest(-7, y + 1, 4, 1, "library");
            }
            case 3 -> {
                // a globe of the world, and charts on the floor
                c.ball(0, y + 4, -7, 2.4, 2.4, 2.4, "blue_concrete");
                for (int k = 0; k < 14; k++) {
                    double a = k * 2.4, h = -1 + k / 7.0;
                    c.b((int) Math.round(Math.cos(a) * 2 * Math.sqrt(1 - h * h * 0.9)), y + 4 + (int) Math.round(h * 2), -7 + (int) Math.round(Math.sin(a) * 2 * Math.sqrt(1 - h * h * 0.9)), k % 3 == 0 ? "calcite" : "green_concrete");
                }
                c.b(0, y + 1, -7, "waxed_copper_block");
                for (int u = -9; u <= -6; u++) for (int v = -2; v <= 2; v++) c.b(u, y + 1, v, (u + v & 1) == 0 ? "white_carpet" : "light_blue_carpet");
                c.rack(0, y + 3, 0, 0, "spyglass,compass,clock");
            }
            default -> {
                // the mage's own room
                c.bed(6, y + 1, -4, 1, "purple");
                c.bed(6, y + 1, -3, 1, "purple");
                for (int u = 4; u <= 8; u++) for (int v = 0; v <= 4; v++) c.b(u, y + 1, v, (u + v & 1) == 0 ? "purple_carpet" : "magenta_carpet");
                c.chest(-7, y + 1, 0, 1, "library");
                c.stair(-6, y + 1, 4, "dark_oak_planks", 1, false);
                c.b(-7, y + 1, -3, "ender_chest[facing=" + c.dir(1) + "]");
            }
        }
    }
}
