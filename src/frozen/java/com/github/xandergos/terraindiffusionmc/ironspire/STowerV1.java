package com.github.xandergos.terraindiffusionmc.ironspire;

/**
 * The black tower: four piers that run all the way up and end in horns around a flat platform, ten levels of rooms between
 * them, one winding stair behind the rooms, and under it the way to the prison and the treasury.
 */
final class STowerV1 {
    private static final int IN = 11, OUT = 13;
    static final String[] NAMES = {"The Hall of the Hand", "The Armory", "The Storehouse", "The Mending Room", "The Quarters", "The Library", "The Rocket Workshop",
            "The Study", "The Hangar", "The Throne Room"};

    private STowerV1() {
    }

    static void build(SCanvasV1 c) {
        c.home();
        shell(c);
        horns(c);
        c.at(0, 0, SPlanV1.WELL_V, 0);
        SStairV1.build(c, SPlanV1.DEEP, SPlanV1.PLATFORM, SPlanV1.PLATFORM, "polished_blackstone_bricks", "polished_blackstone_brick");
        for (int l = 0; l < SPlanV1.LEVELS; l++) {
            SStairV1.front(c, SPlanV1.floor(l), 4, "polished_deepslate");
            SStairV1.grille(c, SPlanV1.floor(l), "polished_blackstone_bricks");
            for (int k = 1; k <= 3; k++) c.b(1, SPlanV1.floor(l) + k, 4, "polished_basalt[axis=y]");
        }
        SStairV1.front(c, SPlanV1.DEEP, 4, "polished_deepslate");
        platform(c);
        c.home();
        frontStair(c);
        for (int l = 0; l < SPlanV1.LEVELS; l++) {
            c.at(0, SPlanV1.floor(l), 0, 0);
            common(c, l);
            switch (l) {
                case 0 -> hall(c);
                case 1 -> armory(c);
                case 2 -> storage(c);
                case 3 -> mending(c);
                case 4 -> quarters(c);
                case 5 -> library(c);
                case 6 -> rockets(c);
                case 7 -> study(c);
                case 8 -> hangar(c);
                default -> throne(c);
            }
            garrison(c, l);
            c.goal("level " + l, 2, 1, -1);
        }
        c.home();
        c.goal("platform", 2, SPlanV1.PLATFORM + 1, 4);
    }

    private static double pier(int y) {
        return y < 6 ? 7.5 : y < 14 ? 6.5 : y < 90 ? 5.5 : 4.8;
    }

    private static void shell(SCanvasV1 c) {
        for (int u = -22; u <= 22; u++) for (int v = -22; v <= 22; v++) {
            int au = Math.abs(u), av = Math.abs(v), m = Math.max(au, av), a = Math.abs(au - 14), b = Math.abs(av - 14);
            for (int y = -3; y <= SPlanV1.PLATFORM; y++) {
                boolean inside = m <= IN && y > 0, pier = a + b <= pier(y) && Math.max(a, b) <= 5;
                if (inside) {
                    boolean floor = y % SPlanV1.TURN == 0;
                    c.b(u, y, v, floor || y < SPlanV1.TURN ? "@floor" : "air");
                } else if (pier) c.b(u, y, v, a + b >= pier(y) - 1 && (u + v & 1) == 0 ? "polished_basalt[axis=y]" : "@pier");
                else if (m <= OUT) c.b(u, y, v, m == OUT && Math.min(au, av) % 3 == 0 ? "polished_basalt[axis=y]" : "@tower");
                else if (m == OUT + 1 && Math.min(au, av) % 3 == 0) c.b(u, y, v, "polished_basalt[axis=y]");
                else if (m <= OUT + 4 - Math.max(0, y) / 3 && y < SPlanV1.TURN) c.b(u, y, v, "@tower");
            }
        }
        // a stone foot down to solid ground
        for (int u = -20; u <= 20; u++) for (int v = -20; v <= 20; v++) if (c.drawn(u, -3, v) != null) c.leg(u, -3, v, "@rough");
        for (int l = 0; l < SPlanV1.LEVELS; l++) for (int side = 0; side < 4; side++) {
            c.at(0, SPlanV1.floor(l), 0, side);
            for (int s = -8; s <= 8; s += 4) {
                if (side == 0 && l == 0 && Math.abs(s) < 4 || side == 2 && Math.abs(s) < 8) continue;
                for (int y = 3; y <= 7; y++) {
                    c.e(s, y, IN + 1);
                    c.b(s, y, OUT, "iron_bars");
                    if (c.drawn(s, y, OUT + 1) != null) c.e(s, y, OUT + 1);
                }
            }
        }
        c.home();
    }

    private static void horns(SCanvasV1 c) {
        for (int su = -1; su <= 1; su += 2) for (int sv = -1; sv <= 1; sv += 2) for (int y = SPlanV1.PLATFORM + 1; y <= SPlanV1.TOP; y++) {
            double t = (y - SPlanV1.PLATFORM) / (double) (SPlanV1.TOP - SPlanV1.PLATFORM), mid = 14.5 + 2.2 * Math.sin(t * Math.PI * 0.8), r = 4.6 * (1 - t) + 0.45;
            for (int u = 8; u <= 22; u++) for (int v = 8; v <= 22; v++) {
                double a = Math.abs(u - mid), b = Math.abs(v - mid);
                if (a + b <= r) c.b(su * u, y, sv * v, a + b > r - 1 ? "polished_blackstone" : "@pier");
            }
        }
    }

    /** The platform: flat and unlit, with the head of the stair sunk into it. */
    private static void platform(SCanvasV1 c) {
        int P = SPlanV1.PLATFORM;
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
            boolean open = u <= -2 && u >= -3 && v >= -1 && v <= 3 || v >= 2 && v <= 3 && u >= -3 && u <= 1;
            if (!open) c.b(u, P, v, "@floor");
            c.clear(u, P + 1, v, u, P + 3, v);
        }
        c.b(5, P + 1, 0, "bell[attachment=floor,facing=" + c.dir(1) + ",powered=false]");
        // a low rim around the opening, except where the stair comes up
        for (int u = -4; u <= 1; u++) for (int v = -2; v <= 4; v++) {
            boolean rim = u == -4 || v == -2 && u <= -1 || v == 4 || u >= -1 && v == 1 || u == -1 && v < 1;
            if (rim) c.b(u, P + 1, v, "polished_blackstone_brick_wall");
        }
    }

    /** The steep stair up to the one high door. */
    private static void frontStair(SCanvasV1 c) {
        int F = SPlanV1.TURN;
        for (int v = OUT + 1; v <= OUT + 4; v++) for (int u = -4; u <= 4; u++) {
            for (int y = 1; y <= F; y++) c.b(u, y, v, "@tower");
            c.clear(u, F + 1, v, u, F + 8, v);
        }
        for (int k = 1; k <= F; k++) {
            int v = OUT + 4 + k, y = F + 1 - k;
            for (int u = -4; u <= 4; u++) {
                for (int d = 1; d < y; d++) c.b(u, d, v, "@tower");
                if (Math.abs(u) == 4) {
                    c.b(u, y, v, "@tower");
                    c.b(u, y + 1, v, "polished_blackstone_brick_wall");
                } else {
                    c.step(u, y, v, "polished_blackstone_brick", 2);
                    c.clear(u, y + 1, v, u, y + 6, v);
                }
            }
        }
        // the door: tall, narrow and always open
        for (int v = IN + 1; v <= OUT + 1; v++) for (int u = -2; u <= 2; u++) for (int y = 1; y <= 7; y++) {
            if (Math.abs(u) <= 1 && y <= 7 - Math.abs(u) || Math.abs(u) == 2 && y <= 4) c.e(u, F + y, v);
            else c.b(u, F + y, v, "polished_basalt[axis=y]");
            c.b(u, F, v, "polished_deepslate");
        }
        for (int s = -1; s <= 1; s += 2) {
            c.b(4 * s, F + 1, OUT + 2, "polished_blackstone_wall");
            c.lamp(4 * s, F + 2, OUT + 2, false);
        }
        c.b(0, F + 9, OUT + 1, "white_concrete");
        c.goal("foot of the tower", 0, 1, OUT + F + 6);
    }

    /** What every level has: the chest that opens when the level is cleared, the bell of the lift, its name, and light. */
    private static void common(SCanvasV1 c, int l) {
        c.chest(-10, 1, 10, 2, l < 3 ? "level_low" : l < 7 ? "level_mid" : "level_high");
        c.b(-2, 1, -1, "bell[attachment=floor,facing=" + c.dir(0) + ",powered=false]");
        c.sign(4, 2, -2, 0, NAMES[l]);
        for (int u = -7; u <= 7; u += 7) {
            c.chain(u, 8, SPlanV1.TURN - 1, 5);
            c.lamp(u, 7, 5, true);
        }
        for (int s = -1; s <= 1; s += 2) {
            c.chain(8 * s, 8, SPlanV1.TURN - 1, -7);
            c.lamp(8 * s, 7, -7, true);
        }
        for (int u = -IN; u <= IN; u++) for (int v = -IN; v <= IN; v++) if ((Math.abs(u) == IN || v == IN) && Math.floorMod(u + v, 6) == 0 && c.free(u, SPlanV1.TURN - 1, v)) c.b(u, SPlanV1.TURN - 1, v, "polished_basalt[axis=y]");
    }

    private static void garrison(SCanvasV1 c, int l) {
        String g = "L" + l;
        int[][] at = {{-6, 2}, {6, 2}, {-5, 7}, {5, 7}, {-5, 4}, {0, 2}};
        String[] who = l < 3 ? new String[]{"foot", "foot", "sword", "tank"} : l < 6 ? new String[]{"foot", "sword", "archer", "tank"}
                : l < 9 ? new String[]{"sword", "sword", "archer", "tank", "crossbow"} : new String[]{"tank", "sword", "sword", "archer", "crossbow", "tank"};
        for (int i = 0; i < who.length; i++) c.being(at[i][0], 1, at[i][1], who[i], g);
    }

    private static void carpet(SCanvasV1 c, int u0, int v0, int u1, int v1, String colour) {
        for (int u = u0; u <= u1; u++) for (int v = v0; v <= v1; v++) if (c.free(u, 1, v)) c.b(u, 1, v, colour + "_carpet");
    }

    private static void hall(SCanvasV1 c) {
        for (int s = -1; s <= 1; s += 2) for (int v = 1; v <= 9; v += 4) {
            c.box(6 * s, 1, v, 6 * s, 10, v, "polished_basalt[axis=y]");
            c.b(6 * s, 1, v, "chiseled_polished_blackstone");
            c.b(6 * s, 10, v, "chiseled_polished_blackstone");
        }
        for (int s = -1; s <= 1; s += 2) {
            c.box(10 * s, 1, -8, 10 * s, 3, -5, "polished_blackstone_bricks");
            c.b(10 * s, 4, -7, "soul_sand");
            c.b(10 * s, 5, -7, "soul_fire");
        }
        carpet(c, -1, 0, 1, 11, "black");
    }

    private static void armory(SCanvasV1 c) {
        for (int v = 1; v <= 8; v++) {
            c.rack(IN, 2, v, 3, "iron_sword,iron_axe,iron_spear");
            if (v % 2 == 0) c.rack(IN, 3, v, 3, "shield,bow,crossbow");
            if (v < 8) c.rack(-IN, 2, v, 1, "iron_helmet,iron_chestplate,iron_boots");
        }
        c.b(-9, 1, -8, "smithing_table");
        c.facing(-8, 1, -10, "grindstone[face=floor,", 0);
        c.facing(9, 1, -9, "anvil", 1);
        c.chest(8, 1, -IN, 0, "armory");
        for (int s = -1; s <= 1; s += 2) c.box(3 * s, 1, 5, 3 * s, 1, 6, "dark_oak_planks");
    }

    private static void storage(SCanvasV1 c) {
        for (int s = -1; s <= 1; s += 2) for (int v = 0; v <= 8; v += 2) {
            c.barrel(IN * s, 1, v, v == 4 ? "stores" : null);
            c.barrel(IN * s, 2, v, null);
            c.barrel(IN * s, 1, v + 1, null);
        }
        for (int u = 5; u <= 10; u++) for (int y = 1; y <= 3; y++) c.barrel(u, y, -IN, y == 1 && u == 7 ? "stores" : null);
        for (int u = -10; u <= -5; u++) c.facing(u, 1, -IN, "chest[type=single,", 0);
        c.box(-3, 1, 4, -2, 2, 5, "dried_kelp_block");
        c.box(2, 1, 5, 3, 1, 6, "hay_block[axis=y]");
    }

    private static void mending(SCanvasV1 c) {
        c.b(0, 1, 9, "enchanting_table");
        for (int u = -2; u <= 2; u++) for (int y = 1; y <= 2; y++) c.b(u, y, IN, "bookshelf");
        for (int s = -1; s <= 1; s += 2) for (int v = 9; v <= 10; v++) for (int y = 1; y <= 2; y++) c.b(3 * s, y, v, "bookshelf");
        c.facing(IN, 1, 3, "anvil", 0);
        c.facing(IN, 1, 5, "anvil", 0);
        c.facing(10, 1, -9, "grindstone[face=floor,", 0);
        c.b(8, 1, -IN, "smithing_table");
        c.facing(6, 1, -IN, "blast_furnace", 0);
        c.b(-IN, 1, 2, "lapis_block");
        c.b(-IN, 1, 4, "water_cauldron[level=3]");
        c.chest(-8, 1, -IN, 0, "smith");
    }

    private static void quarters(SCanvasV1 c) {
        for (int s = -1; s <= 1; s += 2) for (int v = 0; v <= 8; v += 3) {
            if (s < 0 && v > 6) continue;
            c.bed(9 * s, 1, v, s > 0 ? 1 : 3, s > 0 ? "black" : "gray");
            c.barrel(IN * s, 1, v + 1, null);
        }
        for (int s = -1; s <= 1; s += 2) {
            c.bed(7 * s, 1, -9, 2, "red");
            c.facing(9 * s, 1, -IN, "chest[type=single,", 0);
            c.b(5 * s, 1, -IN, "crafting_table");
        }
        c.box(-1, 1, 5, 1, 1, 6, "dark_oak_slab[type=top]");
        carpet(c, -4, 2, 4, 8, "gray");
    }

    private static void library(SCanvasV1 c) {
        for (int s = -1; s <= 1; s += 2) {
            for (int v = 1; v <= 8; v++) for (int y = 1; y <= 9; y++) if (v % 4 != 0) c.b(IN * s, y, v, "@books");
            for (int v = -10; v <= -5; v += 2) for (int y = 1; y <= 4; y++) for (int u = 8; u <= 10; u++) c.b(u * s, y, v, "@books");
            for (int y = 1; y <= 3; y++) for (int u = 4; u <= 5; u++) c.b(u * s, y, 5, "@books");
        }
        c.b(0, 1, 7, "lectern[facing=" + c.dir(2) + ",has_book=true]#book");
        for (int s = -1; s <= 1; s += 2) c.b(2 * s, 1, 7, "candle[candles=3,lit=true]");
        carpet(c, -2, 2, 2, 9, "purple");
    }

    private static void rockets(SCanvasV1 c) {
        for (int v = 1; v <= 7; v += 2) {
            c.b(IN, 1, v, "crafting_table");
            c.barrel(IN, 1, v + 1, v == 3 ? "rockets" : null);
            c.barrel(-IN, 1, v, null);
            c.barrel(-IN, 2, v, null);
        }
        for (int u = 5; u <= 10; u++) c.facing(u, 1, -IN, "chest[type=single,", 0);
        c.sign(7, 2, -IN, 0, "Gunpowder");
        for (int u = -10; u <= -5; u++) c.facing(u, 1, -IN, "chest[type=single,", 0);
        c.sign(-7, 2, -IN, 0, "Paper");
        c.b(-3, 1, 6, "cartography_table");
        c.b(3, 1, 6, "loom[facing=" + c.dir(2) + "]");
        c.rack(4, 2, IN, 2, "firework_rocket,paper,gunpowder");
    }

    private static void study(SCanvasV1 c) {
        c.box(-2, 1, 5, 2, 1, 7, "dark_oak_slab[type=top]");
        c.b(0, 2, 6, "candle[candles=4,lit=true]");
        c.b(-IN, 1, 3, "cartography_table");
        c.b(-IN, 1, 5, "cartography_table");
        c.b(IN, 1, 3, "brewing_stand");
        c.b(IN, 1, 5, "brewing_stand");
        c.b(IN, 1, 4, "water_cauldron[level=3]");
        for (int v = 1; v <= 7; v += 2) {
            c.rack(IN, 3, v, 3, v % 4 == 1 ? "glass_bottle,nether_wart,blaze_powder" : "spider_eye,sugar,ghast_tear");
            c.rack(-IN, 3, v, 1, "filled_map,compass,spyglass");
        }
        for (int s = -1; s <= 1; s += 2) for (int u = 6; u <= 9; u++) for (int y = 1; y <= 5; y++) c.b(u * s, y, -IN, "@books");
        c.chest(9, 1, -5, 3, "study");
        carpet(c, -5, 3, 5, 9, "blue");
    }

    private static void hangar(SCanvasV1 c) {
        for (int s = -1; s <= 1; s += 2) for (int v = 1; v <= 7; v += 3) {
            c.being(9 * s, 1, v, "stand", "things");
            c.facing(IN * s, 1, v + 1, "chest[type=single,", s > 0 ? 3 : 1);
        }
        for (int u = 5; u <= 10; u += 2) {
            c.barrel(u, 1, -IN, null);
            c.barrel(-u, 1, -IN, null);
        }
        for (int u = -3; u <= 3; u += 3) c.beam(u, SPlanV1.TURN - 1, 0, u, SPlanV1.TURN - 1, IN, "dark_oak_log");
    }

    private static void throne(SCanvasV1 c) {
        c.box(-3, 1, 9, 3, 1, 11, "polished_blackstone");
        for (int u = -3; u <= 3; u++) c.step(u, 1, 8, "polished_blackstone", 0);
        c.box(-1, 2, 11, 1, 5, 11, "@pier");
        c.b(0, 2, 10, c.stairs("polished_blackstone", 0, false));
        c.b(0, 6, 11, "white_concrete");
        for (int s = -1; s <= 1; s += 2) {
            c.b(-s, 2, 10, "polished_blackstone_wall");
            for (int v = 2; v <= 6; v += 4) {
                c.box(8 * s, 1, v, 8 * s, SPlanV1.TURN - 1, v, "polished_basalt[axis=y]");
                c.b(8 * s, 1, v, "chiseled_polished_blackstone");
            }
        }
        // the seeing stone
        c.b(0, 1, 4, "chiseled_polished_blackstone");
        c.b(0, 2, 4, "polished_blackstone_wall");
        c.b(0, 3, 4, "heavy_core[waterlogged=false]");
        carpet(c, -1, 6, 1, 7, "black");
    }
}
