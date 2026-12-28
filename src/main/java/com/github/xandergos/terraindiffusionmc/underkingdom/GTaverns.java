package com.github.xandergos.terraindiffusionmc.underkingdom;

/** The four taverns of the lane inside the great gate, each with its own trade: the soldiers' house, the miners', the sailors' and the one for people with money. */
final class GTaverns {
    private static final int W = 10, D = 12, FH = 5;
    private static final String[] TINT = {"orange", "yellow", "light_blue", "red"};
    private static final String[] NAME = {"THE COPPER MUG", "THE BLIND MINER", "THE KRAKEN'S REST", "THE GILDED CROWN"};
    private static final GHouse.Style[] LOOK = {GHouse.TIMBER, GHouse.BRICK, GHouse.STONE, GHouse.ARMY};

    private GTaverns() {
    }

    static void layout(GPlan p) {
        int[][] at = {{66, -19, 0}, {128, -19, 0}, {100, 19, 2}, {150, 19, 2}};
        for (int k = 0; k < 4; k++) {
            int n = k;
            p.add(GPart.local(p, "tavern", at[k][0], GPlan.GATE_LANE + at[k][1], at[k][2], 12, 17, true, c -> tavern(c, n)));
        }
    }

    // ---- pieces ----

    /** A round of seats at a table: a slab board on a post, a drink on it, stools on two or four sides. */
    private static void table(GCanvas c, int u, int y, int v, String wood, String on, boolean four) {
        c.b(u, y, v, wood + "_fence");
        c.b(u, y + 1, v, on);
        c.stair(u - 1, y, v, wood + "_planks", 3, false);
        c.stair(u + 1, y, v, wood + "_planks", 1, false);
        if (four) {
            c.stair(u, y, v - 1, wood + "_planks", 2, false);
            c.stair(u, y, v + 1, wood + "_planks", 0, false);
        }
    }

    /** A long board with benches on both sides, along v. */
    private static void board(GCanvas c, int u, int y, int v0, int v1, String wood, int seed) {
        String[] on = {"candle[candles=3,lit=true]", null, "cake[bites=2]", "flower_pot", null, "candle[candles=1,lit=true]", "decorated_pot[facing=" + c.dir(1) + "]"};
        for (int v = v0; v <= v1; v++) {
            c.b(u, y, v, wood + "_slab[type=top]");
            c.stair(u - 1, y, v, wood + "_planks", 3, false);
            c.stair(u + 1, y, v, wood + "_planks", 1, false);
            String s = on[Math.floorMod(v * 3 + seed, on.length)];
            if (s != null) c.b(u, y + 1, v, s);
        }
    }

    /** A hearth in the back wall: the fire burns behind bars, so nobody ever steps into it. */
    static void hearth(GCanvas c, int cu, int back, int high, String stone) {
        for (int u = cu - 2; u <= cu + 2; u++) for (int y = 0; y <= high; y++) for (int v = back; v <= back + 1; v++) {
            boolean open = v == back + 1 && Math.abs(u - cu) <= 1 && y >= 1 && y <= 2;
            c.b(u, y, v, open ? y == 1 ? "campfire[lit=true,signal_fire=false,facing=" + c.dir(0) + "]" : "minecraft:air" : stone);
        }
        for (int u = cu - 2; u <= cu + 2; u++) {
            c.b(u, 1, back + 2, Math.abs(u - cu) == 2 ? stone : "iron_bars");
            c.b(u, 2, back + 2, Math.abs(u - cu) == 2 ? stone : "iron_bars");
            c.b(u, 3, back + 2, "polished_tuff_slab[type=bottom]");
            c.b(u, 0, back + 2, stone);
        }
    }

    private static void kegs(GCanvas c, int u, int v0, int v1, int high, int faces, String loot) {
        for (int v = v0; v <= v1; v++) for (int y = 1; y <= high; y++) {
            boolean good = y == 1 && Math.floorMod(v - v0, 4) == 1;
            c.b(u, y, v, "barrel[facing=" + c.dir(faces) + ",open=false]#" + (good ? "loot/" + loot : "plain"));
        }
    }

    // ---- a tavern ----

    private static void tavern(GCanvas c, int n) {
        String tint = TINT[n];
        GHouse.shell(c, W, D, 2, FH, LOOK[n], true);
        GHouse.stair(c, W, D, 0, FH, n == 1 ? "spruce_planks" : "dark_oak_planks");
        switch (n) {
            case 0 -> mug(c);
            case 1 -> miner(c);
            case 2 -> kraken(c);
            default -> crown(c);
        }
        for (int v = -8; v <= 8; v += 4) for (int s = -1; s <= 1; s += 2) if (n != 3 || Math.abs(v) > 4) c.lamp(3 * s, 4, v, false, true);
        // a terrace with tables, an awning and the sign
        for (int u = -W; u <= W; u++) for (int v = D + 1; v <= D + 4; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, "@floor");
        }
        for (int u = -W + 1; u <= W - 1; u++) if (Math.abs(u) > 2) for (int v = D + 1; v <= D + 3; v++) c.b(u, v == D + 1 ? 5 : 4, v, ((u & 1) == 0 ? tint : n == 3 ? "black" : "white") + "_wool");
        for (int s = -1; s <= 1; s += 2) {
            c.beam(9 * s, 1, D + 3, 9 * s, 3, D + 3, "stripped_dark_oak_log");
            table(c, 6 * s, 1, D + 2, "spruce", "candle[candles=2,lit=true]", false);
            c.lamp(4 * s, 3, D + 3, false, true);
        }
        c.beam(0, 8, D + 1, 0, 8, D + 4, "stripped_dark_oak_log");
        c.b(0, 7, D + 3, "iron_chain[axis=y]");
        c.b(0, 6, D + 3, new String[]{"waxed_copper_block", "raw_iron_block", "prismarine_bricks", "gold_block"}[n]);
        c.sign(-1, 3, D + 1, 0, "|" + NAME[n]);
    }

    /** The soldiers' house: a long bar, a row of kegs to the ceiling, a small stage. Guest rooms above. */
    private static void mug(GCanvas c) {
        for (int v = -9; v <= 2; v++) c.b(5, 1, v, v % 4 == 0 ? "barrel[facing=up,open=false]#plain" : "dark_oak_slab[type=top]");
        for (int u = 6; u <= 8; u++) c.b(u, 1, -9 + 11, u == 6 ? "dark_oak_fence_gate[facing=" + c.dir(0) + "]" : "dark_oak_slab[type=top]");
        for (int v = -8; v <= 0; v += 2) c.b(4, 1, v, "dark_oak_fence");
        for (int v = -8; v <= 0; v += 2) c.b(4, 2, v, "orange_carpet");
        kegs(c, 9, -10, 1, 3, 3, "inn");
        c.b(5, 2, -7, "candle[candles=3,lit=true]");
        c.b(5, 2, -3, "cake[bites=1]");
        c.b(5, 2, 1, "decorated_pot[facing=" + c.dir(3) + "]");
        c.being(7, 1, -4, "villager:butcher");
        hearth(c, -2, -D, 4, "bricks");
        table(c, -5, 1, -4, "spruce", "candle[candles=2,lit=true]", true);
        table(c, -1, 1, 0, "spruce", "orange_carpet", true);
        table(c, -6, 1, 1, "spruce", "orange_carpet", true);
        table(c, 6, 1, 7, "spruce", "candle[candles=3,lit=true]", true);
        // the stage in the corner by the window
        c.box(-9, 1, 6, -4, 1, 11, "spruce_slab[type=top]");
        for (int v = 7; v <= 10; v++) c.stair(-3, 1, v, "spruce_planks", 3, false);
        c.b(-8, 2, 10, "note_block");
        c.b(-7, 2, 10, "note_block");
        c.b(-8, 2, 7, "jukebox[has_record=false]");
        for (int y = 2; y <= 4; y++) c.b(-9, y, 6, "orange_wool");
        c.rack(-6, 3, 11, 2, "goat_horn,feather,bell");
        rooms(c, "orange", "red");
    }

    /** Four guest rooms on a passage, each with a bed, a chest or a desk, and a lamp. */
    private static void rooms(GCanvas c, String a, String b) {
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 3; k++) {
            if (s < 0 && k == 0) continue;
            int v0 = -11 + k * 8, v1 = Math.min(11, v0 + 7);
            for (int v = v0; v <= v1; v++) for (int y = 6; y <= 9; y++) c.b(2 * s, y, v, y == 9 ? "stripped_dark_oak_log[axis=" + c.axis('v') + "]" : "spruce_planks");
            for (int u = 2; u <= 9; u++) for (int y = 6; y <= 9; y++) if (v1 < 11) c.b(u * s, y, v1, "spruce_planks");
            if (s < 0 && k == 1) for (int u = 2; u <= 9; u++) for (int y = 6; y <= 9; y++) c.b(-u, y, v0 - 1, "spruce_planks");
            c.door(2 * s, 6, v0 + 3, "spruce", s > 0 ? 3 : 1);
            c.bed(8 * s, 6, v0 + 1, s > 0 ? 1 : 3, k % 2 == 0 ? a : b);
            if (k % 2 == 0) c.chest(9 * s, 6, v0 + 3, s > 0 ? 3 : 1, "inn");
            else c.barrel(9 * s, 6, v0 + 3, "inn");
            c.b(9 * s, 6, v0 + 5, "bookshelf");
            c.b(9 * s, 7, v0 + 5, k == 1 ? "potted_torchflower" : "candle[candles=2,lit=true]");
            c.stair(7 * s, 6, v0 + 5, "dark_oak_planks", s > 0 ? 3 : 1, false);
            for (int u = 4; u <= 6; u++) for (int v = v0 + 2; v <= v0 + 4; v++) c.b(u * s, 6, v, (k % 2 == 0 ? a : b) + "_carpet");
            c.b(5 * s, 10, v0 + 3, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            c.lamp(5 * s, 9, v0 + 3, false, true);
        }
        for (int v = -8; v <= 8; v += 8) {
            c.b(0, 10, v, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            c.lamp(0, 9, v, false, true);
        }
        for (int v = -5; v <= 10; v++) c.b(0, 6, v, a + "_carpet");
        c.b(0, 6, 11, "potted_red_tulip");
    }

    /** The miners' house: a bar all round its keeper in the middle, barrels for tables, ore on the shelves. A dormitory above. */
    private static void miner(GCanvas c) {
        for (int u = -2; u <= 4; u++) for (int v = -5; v <= 2; v++) {
            boolean rim = u == -2 || u == 4 || v == -5 || v == 2;
            if (rim) c.b(u, 1, v, u == 1 && v == 2 ? "spruce_fence_gate[facing=" + c.dir(0) + "]" : (u + v) % 4 == 0 ? "barrel[facing=up,open=false]#plain" : "polished_deepslate");
        }
        for (int v = -3; v <= 0; v++) for (int y = 1; y <= 3; y++) c.b(1, y, v, v == -3 || v == 0 ? "stripped_spruce_log[axis=y]" : "barrel[facing=" + c.dir(v == -2 ? 1 : 3) + ",open=false]#" + (y == 1 ? "loot/inn" : "plain"));
        c.b(-2, 2, -3, "candle[candles=3,lit=true]");
        c.b(4, 2, 0, "candle[candles=2,lit=true]");
        c.b(4, 2, -4, "cake[bites=0]");
        c.being(3, 1, -2, "villager:butcher");
        hearth(c, 6, -D, 4, "cobbled_deepslate");
        for (int[] t : new int[][]{{-6, -3}, {-6, 3}, {-5, 8}, {7, -4}, {7, 2}, {5, 8}}) {
            c.b(t[0], 1, t[1], "barrel[facing=up,open=false]#plain");
            c.b(t[0], 2, t[1], t[1] % 2 == 0 ? "yellow_carpet" : "candle[candles=2,lit=true]");
            for (int k = 0; k < 4; k++) if (k != 1 || t[0] < 7) c.b(t[0] + GPlan.DX[k], 1, t[1] + GPlan.DZ[k], "spruce_slab[type=bottom]");
        }
        c.rack(-9, 3, 1, 1, "iron_pickaxe,iron_shovel,iron_pickaxe");
        c.rack(-9, 3, 3, 1, "raw_copper,raw_iron,raw_gold");
        c.rack(-9, 3, 5, 1, "lantern,minecart,torch");
        for (int v = 9; v <= 11; v++) for (int y = 1; y <= 12 - v; y++) c.b(-9, y, v, v == 9 ? "raw_iron_block" : "coal_block");
        // a throwing board at the end of its lane
        c.b(9, 2, 10, "target");
        c.b(9, 1, 10, "stripped_spruce_log[axis=y]");
        // the dormitory
        for (int v = -9; v <= 9; v += 3) {
            if (v != 0) c.bunk(8, 6, v, 1, v % 2 == 0 ? "brown" : "gray");
            if (v > 0) c.bunk(-8, 6, v, 3, v % 2 == 0 ? "gray" : "brown");
            if (v % 2 == 0 && v != 0) c.barrel(9, 6, v + 1, "barrel");
        }
        table(c, 0, 6, 3, "spruce", "yellow_carpet", true);
        table(c, 0, 6, -4, "spruce", "candle[candles=3,lit=true]", true);
        c.chest(9, 6, 0, 3, "inn");
        c.b(8, 6, 0, "crafting_table");
        c.rack(0, 8, -11, 0, "iron_pickaxe,golden_helmet,iron_axe");
        c.rack(3, 8, -11, 0, "leather_boots,iron_shovel,lantern");
        c.box(-2, 6, 11, 2, 6, 11, "bookshelf");
        beams(c);
    }

    private static void beams(GCanvas c) {
        for (int v = -6; v <= 6; v += 6) {
            for (int u = -9; u <= 9; u++) c.b(u, 10, v, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            for (int s = -1; s <= 1; s += 2) c.lamp(4 * s, 9, v, false, true);
        }
    }

    /** The sailors' house: behind the bar a tank of sea water glows. Captains' cabins, hammocks and a chart table above. */
    private static void kraken(GCanvas c) {
        for (int u = -5; u <= 7; u++) for (int y = 1; y <= 4; y++) for (int v = -11; v <= -9; v++) {
            boolean glass = v == -9 && y > 1 && y < 4 && u > -5 && u < 7, water = v > -12 && v < -9 && y > 1 && y < 4 && u > -5 && u < 7;
            c.b(u, y, v, water ? "water[level=0]" : glass ? "light_blue_stained_glass" : y == 1 && (u & 3) == 1 && v > -11 ? "sea_lantern" : "dark_prismarine");
        }
        for (int u = -4; u <= 6; u += 2) c.b(u, 2, -10, new String[]{"brain_coral_block", "tube_coral_block", "horn_coral_block"}[Math.floorMod(u / 2, 3)]);
        for (int u = -3; u <= 7; u++) c.b(u, 1, -6, u % 3 == 0 ? "barrel[facing=up,open=false]#plain" : "prismarine_brick_slab[type=top]");
        c.b(-3, 1, -7, "spruce_fence_gate[facing=" + c.dir(1) + "]");
        c.b(-3, 1, -8, "prismarine_brick_slab[type=top]");
        c.barrel(8, 1, -7, "inn");
        c.barrel(8, 1, -8, "inn");
        c.b(8, 2, -8, "barrel[facing=" + c.dir(3) + ",open=false]#plain");
        c.b(0, 2, -6, "candle[candles=3,lit=true]");
        c.b(5, 2, -6, "lantern[hanging=false]");
        for (int u = -2; u <= 6; u += 2) c.b(u, 1, -5, "spruce_slab[type=bottom]");
        c.being(2, 1, -7, "villager:fisherman");
        board(c, 5, 1, -2, 4, "spruce", 1);
        board(c, 0, 1, -1, 7, "spruce", 4);
        table(c, -6, 1, 1, "dark_oak", "light_blue_carpet", true);
        table(c, -6, 1, 7, "dark_oak", "candle[candles=2,lit=true]", true);
        // a boat's bow over the door side, nets and floats
        for (int v = 8; v <= 11; v++) for (int u = 5; u <= 9; u++) if (Math.abs(u - 7) <= (v - 7) / 2) c.b(u, 1, v, "spruce_slab[type=top]");
        c.barrel(7, 2, 11, "inn");
        c.rack(9, 3, 0, 3, "fishing_rod,cod,salmon");
        c.rack(9, 3, 4, 3, "trident,nautilus_shell,spyglass");
        c.rack(-9, 3, 4, 1, "compass,heart_of_the_sea,clock");
        // above: two cabins at the back right, the chart room, hammocks to the left
        for (int k = 0; k < 2; k++) {
            int v0 = -11 + k * 8;
            for (int v = v0; v <= v0 + 7; v++) for (int y = 6; y <= 9; y++) c.b(3, y, v, "dark_oak_planks");
            for (int u = 3; u <= 9; u++) for (int y = 6; y <= 9; y++) c.b(u, y, v0 + 7, "dark_oak_planks");
            c.door(3, 6, v0 + 4, "dark_oak", 3);
            c.bed(8, 6, v0 + 1, 1, "light_blue");
            c.bed(8, 6, v0 + 2, 1, "light_blue");
            c.chest(9, 6, v0 + 5, 3, "inn");
            c.b(5, 6, v0 + 1, "cartography_table");
            c.b(6, 10, v0 + 3, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            c.lamp(6, 9, v0 + 3, false, true);
        }
        for (int u = 4; u <= 7; u++) for (int v = 7; v <= 9; v++) c.b(u, 6, v, "stripped_spruce_log[axis=" + c.axis('u') + "]");
        for (int u = 4; u <= 7; u++) for (int v = 7; v <= 9; v++) c.b(u, 7, v, (u + v & 1) == 0 ? "white_carpet" : "light_blue_carpet");
        c.lamp(7, 8, 8, false, false);
        c.b(7, 7, 8, "lodestone");
        for (int v = -2; v <= 9; v += 3) {
            c.b(-8, 7, v, "spruce_fence");
            c.b(-8, 6, v, "spruce_fence");
            c.b(-4, 7, v, "spruce_fence");
            c.b(-4, 6, v, "spruce_fence");
            for (int u = -7; u <= -5; u++) c.b(u, 7, v, "white_wool");
        }
        c.barrel(-9, 6, 10, "inn");
        c.b(-2, 6, 11, "bookshelf");
        c.b(-1, 6, 11, "bookshelf");
        c.b(0, 6, 11, "lectern[facing=" + c.dir(2) + ",has_book=false]");
        for (int v = -7; v <= 8; v += 5) {
            c.b(-1, 10, v, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            c.lamp(-1, 9, v, false, true);
        }
    }

    /** The house for people with money: the hall is open to the rafters, with a gallery for the gamblers all round it. */
    private static void crown(GCanvas c) {
        for (int u = -4; u <= 4; u++) for (int v = -5; v <= 5; v++) c.e(u, FH, v);
        for (int u = -5; u <= 5; u++) for (int v = -6; v <= 6; v++) {
            boolean rim = Math.abs(u) == 5 || Math.abs(v) == 6;
            if (rim) c.b(u, FH + 1, v, Math.abs(u) == 5 && Math.abs(v) == 6 ? "polished_blackstone_bricks" : "polished_blackstone_brick_wall");
            if (Math.abs(u) == 5 && Math.abs(v) == 6) {
                for (int y = 1; y < FH; y++) c.b(u, y, v, y == 1 || y == 4 ? "chiseled_polished_blackstone" : "polished_basalt[axis=y]");
                c.lamp(u, FH + 2, v, false, false);
            }
            if (!rim) c.b(u, 0, v, Math.abs(u) == 4 || Math.abs(v) == 5 ? "waxed_cut_copper" : (u + v & 1) == 0 ? "polished_blackstone" : "red_nether_bricks");
        }
        // a chandelier over the round table of the house
        for (int v = -1; v <= 1; v++) c.b(0, 14, v, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        for (int y = 9; y <= 13; y++) c.b(0, y, 0, "iron_chain[axis=y]");
        for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) {
            int m = Math.abs(u) + Math.abs(v);
            if (m == 2 || m == 0) c.b(u, 8, v, m == 0 ? "gold_block" : "waxed_copper_block");
            if (m == 1) c.b(u, 8, v, "waxed_cut_copper");
            if (m == 2) c.lamp(u, 7, v, false, true);
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) table(c, 2 * s, 1, 3 * t, "dark_oak", "candle[candles=4,lit=true]", true);
        // a bar of black stone at the back, bottles behind it
        for (int u = -4; u <= 7; u++) c.b(u, 1, -8, u % 3 == 0 ? "gilded_blackstone" : "polished_blackstone_bricks");
        for (int u = -4; u <= 8; u++) for (int y = 1; y <= 3; y++) c.b(u, y, -11, y == 1 ? "barrel[facing=" + c.dir(0) + ",open=false]#" + (u % 4 == 0 ? "loot/inn" : "plain") : y == 2 ? "chiseled_bookshelf[facing=" + c.dir(0) + "]" : "dark_oak_planks");
        c.b(-2, 2, -8, "brewing_stand");
        c.b(2, 2, -8, "candle[candles=3,lit=true]");
        c.b(5, 2, -8, "cake[bites=0]");
        c.being(2, 1, -10, "villager:cleric");
        // booths along both walls
        for (int s = -1; s <= 1; s += 2) for (int v = -3; v <= 7; v += 5) {
            if (s < 0 && v < 0) continue;
            for (int y = 1; y <= 3; y++) for (int u = 7; u <= 9; u++) c.b(u * s, y, v + 2, y == 3 ? "dark_oak_slab[type=bottom]" : u == 7 && y == 2 ? "red_wool" : "dark_oak_planks");
            c.b(8 * s, 1, v, "dark_oak_slab[type=top]");
            c.b(8 * s, 2, v, "candle[candles=2,lit=true]");
            c.stair(8 * s, 1, v - 1, "dark_oak_planks", 2, false);
            c.stair(8 * s, 1, v + 1, "dark_oak_planks", 0, false);
        }
        for (int v = 7; v <= 11; v++) c.b(0, 1, v, "red_carpet");
        // the gallery: card tables, a small bar, the owner's strongbox
        for (int[] t : new int[][]{{8, -3}, {8, 3}, {-7, 3}, {3, 9}, {-3, 9}}) {
            c.b(t[0], 6, t[1], "dark_oak_fence");
            c.b(t[0], 7, t[1], "green_carpet");
            c.stair(t[0], 6, t[1] - 1, "dark_oak_planks", 2, false);
            c.stair(t[0], 6, t[1] + 1, "dark_oak_planks", 0, false);
        }
        for (int u = 0; u <= 8; u++) c.b(u, 6, -9, u == 0 ? "dark_oak_fence_gate[facing=" + c.dir(0) + "]" : "polished_blackstone_bricks");
        for (int u = 2; u <= 8; u++) c.b(u, 6, -11, "barrel[facing=" + c.dir(0) + ",open=false]#" + (u == 5 ? "loot/inn" : "plain"));
        c.b(4, 7, -9, "candle[candles=3,lit=true]");
        c.chest(9, 6, 9, 3, "inn");
        c.chest(-9, 6, 9, 1, "inn");
        c.b(9, 6, 10, "gold_block");
        c.b(-9, 6, 10, "jukebox[has_record=false]");
        for (int s = -1; s <= 1; s += 2) for (int v = -8; v <= 8; v += 8) {
            c.b(7 * s, 10, v, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
            c.lamp(7 * s, 9, v, false, true);
        }
        for (int v = -4; v <= 4; v += 8) c.b(9, 8, v, "red_wall_banner[facing=" + c.dir(3) + "]");
    }
}
