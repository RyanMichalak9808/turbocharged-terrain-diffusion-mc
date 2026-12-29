package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * What the kingdom lives on, behind walls: the logistics depot inside the great gate with storehouses under it, the food
 * compound with its granary, vaults and lamp-lit fields under the ground, the yard round the mouth of the great forge, and
 * the smelting yard beside the quarry. Their gates stand open.
 */
final class GStores {
    static final int FOOD_U = -330, FOOD_V = 92, DEPOT_U = -110, DEPOT_V = GPlan.GATE_LANE, SMELT_U = -262;
    private static final int FORGE_U = -158;

    private GStores() {
    }

    static void layout(GPlan p) {
        int deep = p.dig(24), vault = p.dig(20);
        // the depot
        p.add(GPart.local(p, "depot", DEPOT_U, DEPOT_V, 0, 43, 31, true, GStores::depot));
        GMason.compound(p, "depot", DEPOT_U, DEPOT_V, 0, 44, 32, 10, 2);
        if (deep <= -16) {
            p.add(GPart.local(p, "storehouses", DEPOT_U, DEPOT_V, 2, -44, STAIR + deep - STORE - 8, 44, STAIR + 5, false, c -> storehouses(c, deep)));
            GDeep.hide(p, DEPOT_U, DEPOT_V, 2, -42, STAIR + deep - STORE - 7, 42, STAIR, deep - 2, deep + 10);
        }
        // food
        p.add(GPart.local(p, "food yard", FOOD_U, FOOD_V, 0, 35, 35, true, GStores::food));
        GMason.compound(p, "food", FOOD_U, FOOD_V, 0, 36, 36, 11, 1);
        if (vault <= -16) {
            p.add(GPart.local(p, "food vaults", FOOD_U, FOOD_V, 0, -34, -34, 34, 34, false, c -> vaults(c, vault)));
            p.add(GPart.local(p, "deep farms", FOOD_U, FOOD_V, 0, -34, -84, 34, -29, false, c -> farms(c, vault)));
            GDeep.hide(p, FOOD_U, FOOD_V, 0, -34, -84, 34, 22, vault - 2, vault + 9);
        }
        // the forge yard
        p.add(GPart.local(p, "forge yard", FORGE_U, 0, 0, 55, 43, true, c -> forgeYard(c, p.lower() ? -FORGE_U - GForge.head(p) + p.u(p.cx - GPlan.FORGE_WEST, p.cz) : -99, p.v(p.cx - GPlan.FORGE_WEST, p.cz))));
        GMason.compound(p, "forge yard", FORGE_U, 0, 0, 56, 44, 11, 2);
        // the smelters
        p.add(GPart.local(p, "smelting yard", SMELT_U, GRail.SMELT_V, 0, 25, 25, true, GStores::smelters));
        GMason.compound(p, "smelting yard", SMELT_U, GRail.SMELT_V, 0, 26, 26, 10, 1);
    }

    private static void lamps(GCanvas c, int[]... at) {
        for (int[] a : at) GHouse.lampPost(c, a[0], a[1], false);
    }

    // ---- the depot ----

    private static void depot(GCanvas c) {
        GMason.pave(c, -43, -31, 43, 31);
        // two warehouses across the back, a counting house by the gate
        for (int s = -1; s <= 1; s += 2) GWall.shifted(c, -26, 0, s * 15, 1, k -> {
            GMason.hall(k, 9, 13, 10, "@wall", "deepslate_tiles", "orange_stained_glass", false);
            for (int v = -10; v <= 8; v += 4) for (int t = -1; t <= 1; t += 2) {
                GMason.goods(k, t > 0 ? 4 : -6, 1, v, (v + 10) / 4 + (t > 0 ? 3 : 0));
            }
            k.chest(0, 1, -11, 0, "base");
            k.barrel(2, 1, -11, "barrel");
            k.barrel(-2, 1, -11, "barrel");
        });
        GWall.shifted(c, 28, 0, 20, 2, k -> {
            GHouse.shell(k, 7, 6, 2, 5, GHouse.STONE, true);
            GHouse.stair(k, 7, 6, 0, 5, "dark_oak_planks");
            for (int u = -4; u <= 0; u += 2) k.b(u, 1, 2, u == -2 ? "lectern[facing=" + k.dir(0) + ",has_book=false]" : "crafting_table");
            k.b(-4, 6, -3, "bookshelf");
            k.b(-3, 6, -3, "bookshelf");
            k.chest(-1, 6, -3, 0, "base");
            // the clerk's strongbox: the key to the store below
            k.b(1, 6, -3, "chest[facing=" + k.dir(0) + ",type=single]#key:store");
            k.lamp(0, 4, 0, false, true);
            k.lamp(0, 9, 0, false, true);
        });
        // goods waiting on the paving, under two open sheds along the line's side
        GWall.shifted(c, 27, 0, -22, 0, k -> {
            GMason.shed(k, 13, "deepslate_tiles", null);
            for (int u = -11; u <= 9; u += 5) GMason.goods(k, u, 1, -3, u + 11);
        });
        for (int u = -4; u <= 12; u += 8) for (int v = 6; v <= 24; v += 9) if (u > 4) GMason.goods(c, u, 1, v, u + v);
        for (int u = -4; u <= 12; u += 8) GMason.goods(c, u, 1, -8, u / 2 + 5);
        // handcarts
        for (int k = 0; k < 3; k++) {
            int u = 8 + k * 8, v = 4 - 4 * (k % 2);
            c.box(u, 1, v - 5, u + 2, 1, v - 5, "spruce_planks");
            c.b(u + 1, 2, v - 5, "barrel[facing=up,open=false]#plain");
        }
        lamps(c, new int[]{-8, 2}, new int[]{16, 4}, new int[]{34, 6}, new int[]{34, -6}, new int[]{-8, 28}, new int[]{14, 28}, new int[]{-40, 0}, new int[]{16, -14});
        c.being(6, 1, 1, "villager:librarian");
        c.being(-14, 1, 0, "villager:toolsmith");
    }

    /** Where the stair to the storehouses starts in the depot, drawn from the back toward the wall, and how far the store reaches. */
    private static final int STAIR = -12, STORE = 60;

    /** The way down opens toward the middle of the yard; from its foot a barred gate leads into the kingdom's reserve. */
    private static void storehouses(GCanvas c, int floor) {
        int v1 = STAIR + floor - 5, v0 = v1 - STORE;
        GMason.mouth(c, 0, STAIR);
        GMason.cellar(c, -40, v0, 40, v1, floor, 8, "@wall");
        GMason.wayDown(c, 0, STAIR, floor, v1, "@wall");
        // the gate, with its lock in the middle
        for (int u = -2; u <= 2; u++) for (int y = 1; y <= 4; y++) c.b(u, floor + y, v1 + 1, u == 0 && y == 2 ? "lodestone" : "iron_bars");
        // provisions fill the near half, stuffs of every kind the far one: long aisles between rows, a lane through the middle
        int n = 0;
        for (int u = -38; u <= 34; u += 8) for (int v = v0 + 2; v <= v1 - 5; v += 8, n++) {
            boolean food = v > v1 - STORE / 2;
            int kind = food ? new int[]{3, 0, 8, 0}[Math.floorMod(u / 8 + v / 8, 4)] : new int[]{1, 4, 2, 6, 5, 7}[Math.floorMod(u / 8 + v / 8, 6)];
            GMason.goods(c, u, floor + 1, v, kind);
            GMason.goods(c, u, floor + 1, v + 2, kind);
            if (n % 2 == 0) c.chest2(u + 4, floor + 1, v + 1, 1, food ? "farm" : "reserve");
            else c.barrel(u + 4, floor + 1, v + 1, food ? "armory_food" : "base");
        }
        // hams and herbs hang over the provisions
        for (int u = -32; u <= 32; u += 8) for (int v = v1 - 26; v < v1 - 2; v += 8) {
            c.b(u, floor + 8, v + 4, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
            c.b(u, floor + 7, v + 4, "iron_chain[axis=y]");
            c.b(u, floor + 6, v + 4, n++ % 2 == 0 ? "dried_kelp_block" : "hay_block[axis=y]");
        }
        // the best of it at the far end, on a step under lamps
        for (int u = -9; u <= 9; u++) for (int v = v0; v <= v0 + 3; v++) c.b(u, floor + 1, v, Math.abs(u) == 9 || v == v0 + 3 ? "polished_blackstone_brick_slab[type=bottom]" : "polished_blackstone_bricks");
        for (int u = -7; u <= 6; u += 3) c.chest2(u + 1, floor + 2, v0, 0, "reserve");
        for (int v = v0; v <= v1 + 2; v++) for (int u = -1; u <= 1; u++) c.b(u, floor, v, u == 0 ? "waxed_cut_copper" : "polished_deepslate");
        c.sign(4, 3, STAIR + 4, 0, "KINGDOM RESERVE|the clerk in the|counting house|has the key");
    }

    static void lock(GPlan p, java.util.List<KLocks.Lock> all) {
        int floor = p.dig(24);
        if (floor > -16) return;
        GCanvas c = new GCanvas(p).at(p.x(DEPOT_U, DEPOT_V), p.F, p.z(DEPOT_U, DEPOT_V), p.gate + 2);
        int v = STAIR + floor - 4;
        all.add(KLocks.lock(c, "store", -2, floor + 1, v, 2, floor + 4, v, p.F, 2));
    }

    // ---- food ----

    private static void food(GCanvas c) {
        GMason.pave(c, -35, -35, 35, 35);
        // granary, bakery and smokehouse round a yard with four silos
        GWall.shifted(c, -21, 0, -8, 1, k -> {
            GMason.hall(k, 11, 11, 11, "@tuff", "waxed_weathered_cut_copper", "yellow_stained_glass", false);
            for (int u = -8; u <= 5; u += 4) for (int v = -8; v <= 0; v += 4) if (Math.abs(u) > 1) GMason.goods(k, u, 1, v, 3);
            for (int s = -1; s <= 1; s += 2) k.chest(7 * s, 1, 6, 2, "farm");
        });
        GWall.shifted(c, 22, 0, 6, 3, k -> {
            GHouse.shell(k, 8, 8, 1, 6, GHouse.BRICK, true);
            for (int u = -5; u <= 5; u += 2) k.b(u, 1, -6, u % 4 == 1 ? "smoker[facing=" + k.dir(0) + ",lit=true]" : "bricks");
            for (int u = -5; u <= 5; u++) for (int y = 2; y <= 4; y++) k.b(u, y, -6, "bricks");
            for (int v = -2; v <= 4; v += 3) {
                k.b(-5, 1, v, "barrel[facing=up,open=false]#loot/farm");
                k.b(5, 1, v, "hay_block[axis=y]");
            }
            k.box(-2, 1, 0, 2, 1, 0, "smooth_stone_slab[type=top]");
            k.b(0, 2, 0, "cake[bites=0]");
            k.lamp(0, 5, 2, false, true);
        });
        GWall.shifted(c, 22, 0, -12, 3, k -> {
            GHouse.shell(k, 7, 8, 1, 7, GHouse.ARMY, true);
            for (int u = -3; u <= 3; u += 3) for (int v = -5; v <= 1; v += 3) {
                k.b(u, 1, v, "campfire[lit=true,signal_fire=false,facing=" + k.dir(0) + "]");
                k.b(u, 5, v, "iron_chain[axis=y]");
                k.b(u, 6, v, "iron_chain[axis=y]");
            }
            k.barrel(5, 1, 4, "farm");
            k.barrel(-5, 1, 4, "farm");
        });
        GMason.silo(c, -26, 24, 17, "hay_block[axis=y]");
        GMason.silo(c, -12, 26, 21, "hay_block[axis=y]");
        GMason.silo(c, -26, -27, 17, "hay_block[axis=y]");
        GMason.silo(c, 27, -27, 21, "hay_block[axis=y]");
        // the cattle pen's trough and a well house
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) if (Math.max(Math.abs(u), Math.abs(v)) >= 2) c.b(u, 1, 9 + v, Math.abs(u) == 3 && Math.abs(v) == 3 ? "polished_tuff" : Math.max(Math.abs(u), Math.abs(v)) == 3 ? "tuff_brick_wall" : "minecraft:air");
        c.b(0, 1, 9, "water_cauldron[level=3]");
        for (int k = 0; k < 4; k++) c.beam(k % 2 == 0 ? -3 : 3, 2, k < 2 ? 6 : 12, k % 2 == 0 ? -3 : 3, 4, k < 2 ? 6 : 12, "stripped_dark_oak_log");
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) c.b(u, 5 + (Math.max(Math.abs(u), Math.abs(v)) < 2 ? 1 : 0), 9 + v, "waxed_weathered_cut_copper");
        c.e(0, 1, 6);
        lamps(c, new int[]{5, 31}, new int[]{-5, 31}, new int[]{8, 2}, new int[]{-6, 2}, new int[]{30, 2}, new int[]{0, -32}, new int[]{12, -30});
        c.being(3, 1, 20, "villager:farmer");
        c.being(12, 1, 2, "villager:butcher");
    }

    private static void vaults(GCanvas c, int floor) {
        int m = 22, wall = m + floor - 1;
        // the stair goes down from the middle of the yard to the vaults under its back half
        GMason.mouth(c, 8, m);
        GMason.cellar(c, -30, -30, 30, wall, floor, 7, "@tuff");
        GMason.wayDown(c, 8, m, floor, wall, "@tuff");
        int n = 0;
        for (int u = -28; u <= 24; u += 8) for (int v = -29; v <= wall - 2; v += 8, n++) {
            if (u == 4) continue;
            GMason.goods(c, u, floor + 1, v, n % 3 == 0 ? 8 : n % 3 == 1 ? 0 : 3);
            if (n % 4 == 0) c.chest(u + 4, floor + 1, v, 0, "farm");
        }
    }

    /** Fields under the ground: beds of crops between water channels, bright under rows of lamps. */
    private static void farms(GCanvas c, int floor) {
        int v0 = -80, v1 = -36, h = 6;
        String[] crop = {"wheat[age=7]", "carrots[age=7]", "potatoes[age=7]", "beetroots[age=3]"};
        for (int u = -32; u <= 32; u++) for (int v = v0 - 2; v <= v1 + 2; v++) {
            boolean in = Math.abs(u) <= 30 && v >= v0 && v <= v1;
            int cu = Math.floorMod(u, 10), cv = Math.floorMod(v - v0, 11);
            for (int y = -2; y <= h + 2; y++) c.b(u, floor + y, v, in && y > 0 && y <= h ? "minecraft:air" : "@tuff");
            if (!in) continue;
            boolean path = cu <= 1 || cu == 9 || cv == 0 || cv == 10, ditch = cu == 5;
            c.b(u, floor, v, path ? "polished_tuff" : ditch ? "water[level=0]" : "farmland[moisture=7]");
            if (!path && !ditch) c.b(u, floor + 1, v, crop[Math.floorMod(Math.floorDiv(u, 10) + Math.floorDiv(v - v0, 11), 4)]);
            if (cu == 5 && cv % 3 == 2 || cu == 0 && cv == 5) c.b(u, floor + h + 1, v, "shroomlight");
            if (cu == 5 && cv % 3 == 2) c.b(u, floor + h, v, "waxed_copper_grate");
            if (cu == 0 && cv == 0) for (int y = 1; y <= h; y++) c.b(u, floor + y, v, "polished_basalt[axis=y]");
        }
        for (int s = -1; s <= 1; s += 2) for (int v = v0 + 5; v < v1; v += 11) c.b(30 * s, floor + 1, v, v % 2 == 0 ? "composter[level=5]" : "barrel[facing=up,open=false]#loot/farm");
        // the passage from the vaults
        for (int v = v1; v <= -29; v++) for (int o = -3; o <= 3; o++) for (int y = -1; y <= 5; y++) {
            boolean in = Math.abs(o) <= 2 && y > 0 && y < 5;
            if (in) c.e(o, floor + y, v);
            else if (v > v1 && v < -30) c.b(o, floor + y, v, y == 0 ? "@floor" : "@tuff");
        }
        c.being(1, floor + 1, -47, "villager:farmer");
    }

    // ---- the forge yard ----

    /** The yard over the forge; (su, sv) is the head of its stair in the yard, su -99 if there is no forge. */
    private static void forgeYard(GCanvas c, int su, int sv) {
        boolean aside = sv != 0;
        for (int u = -55; u <= 55; u++) for (int v = -43; v <= 43; v++) {
            // the stair house and the lift keep their own floors
            if (su > -99 && (u >= su - 14 && u <= su + 18 && Math.abs(v - sv) <= 11 || Math.abs(u - su - 4) <= 8 && Math.abs(v - sv - GDeep.LIFT_U) <= 8)) continue;
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, Math.abs(v) <= 3 && u > 10 ? "@floor" : (Math.floorDiv(u, 5) + Math.floorDiv(v, 5) & 1) == 0 ? "@floor" : "@yard");
        }
        // the hub: a hall where loads are counted, long sheds, bunkers of coal and ore, ingots by the lift
        GWall.shifted(c, -23, 0, 27, 2, k -> {
            GMason.hall(k, 11, 12, 11, "@wall", "waxed_weathered_cut_copper", "red_stained_glass", false);
            GMason.columns(k, 5, 7, 11, 7);
            for (int u = -2; u <= 2; u++) k.b(u, 1, -7, u % 2 == 0 ? "lectern[facing=" + k.dir(0) + ",has_book=false]" : "polished_blackstone");
            for (int s = -1; s <= 1; s += 2) for (int v = -9; v <= 7; v += 4) GMason.goods(k, s > 0 ? 7 : -9, 1, v, 1 + (v + 9) / 4 % 3);
            k.chest(4, 1, -9, 0, "smith");
            k.chest(-4, 1, -9, 0, "base");
        });
        GWall.shifted(c, -34, 0, -34, 0, k -> {
            GMason.shed(k, 17, "deepslate_tiles", "iron_pickaxe,iron_ingot,iron_axe");
            for (int u = -14; u <= 14; u += 4) k.b(u, 1, -3, u % 12 == -2 ? "blast_furnace[facing=" + k.dir(0) + ",lit=true]" : u % 8 == 2 ? "anvil[facing=" + k.dir(1) + "]" : "smithing_table");
            k.barrel(16, 1, -3, "smith");
        });
        GWall.shifted(c, 36, 0, 35, 2, k -> {
            GMason.shed(k, 14, "deepslate_tiles", "iron_shovel,iron_pickaxe,iron_shovel");
            for (int u = -12; u <= 9; u += 5) GMason.goods(k, u, 1, -3, u < 0 ? 2 : 1);
        });
        GWall.shifted(c, 14, 0, -36, 0, k -> {
            GMason.shed(k, 12, "deepslate_tiles", null);
            for (int u = -10; u <= 7; u += 5) GMason.goods(k, u, 1, -3, 7);
        });
        // open bunkers
        for (int b = 0; b < 3; b++) {
            int u0 = -30 + 0, v0 = -14 + b * 9;
            for (int u = 0; u <= 9; u++) for (int v = 0; v <= 7; v++) {
                boolean wall = u == 0 || v == 0 || v == 7;
                int h = wall ? 3 : (int) Math.round(3.4 - u * 0.4 + c.rnd(u, b, v, 173) - 0.5);
                for (int y = 1; y <= h; y++) c.b(u0 + u, y, v0 + v, wall ? "@rough" : b == 0 ? "coal_block" : b == 1 ? "raw_iron_block" : "raw_copper_block");
            }
        }
        // a clear way from the yard's gate to the lift, edged with copper and lamps
        if (su > -99) {
            int lu = su + 4, lv = sv + GDeep.LIFT_U, to = lv - 8;
            for (int u = lu - 3; u <= 33; u++) for (int v = to - 5; v <= to; v++) c.b(u, 0, v, v == to - 5 || u == lu - 3 ? "waxed_cut_copper" : "polished_blackstone_bricks");
            for (int v = Math.min(to - 5, 0); v <= Math.max(to, 0); v++) for (int u = 28; u <= 33; u++) c.b(u, 0, v, u == 28 || u == 33 ? "waxed_cut_copper" : "polished_blackstone_bricks");
        }
        lamps(c, new int[]{aside ? 8 : 36, 5}, new int[]{aside ? 8 : 36, -6}, new int[]{48, 6}, new int[]{48, -6}, new int[]{-16, 6}, new int[]{-16, -12}, new int[]{-44, 12}, new int[]{-38, 30}, new int[]{aside ? 14 : 24, aside ? 28 : 26}, new int[]{50, -34}, new int[]{4, -24}, new int[]{-50, -10});
        c.being(aside ? 6 : 30, 1, 2, "villager:armorer");
        c.being(-12, 1, 8, "villager:toolsmith");
    }

    // ---- the smelters ----

    private static void smelters(GCanvas c) {
        for (int u = -25; u <= 25; u++) for (int v = -25; v <= 25; v++) {
            c.leg(u, 0, v, "cobbled_deepslate");
            c.b(u, 0, v, c.rnd(u, 0, v, 174) < 0.12 ? "coal_block" : c.rnd(u, 0, v, 175) < 0.5 ? "@floor" : "@yard");
        }
        // four furnaces in two pairs with a casting floor between them
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            int cu = -8 + 11 * s, cv = 11 * t - 4;
            for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) for (int y = 1; y <= 22; y++) {
                double d = Math.max(Math.abs(u), Math.abs(v)) + (Math.min(Math.abs(u), Math.abs(v)) > 2 ? 0.6 : 0), r = y < 5 ? 5 : Math.max(2.4, 5 - (y - 4) * 0.22);
                if (d > r) continue;
                boolean hollow = d < r - 1.6;
                boolean hearth = -t * v >= 3 && Math.abs(u) <= 1 && y <= 3;
                c.b(cu + u, y, cv + v, hearth ? -t * v >= 4 ? "minecraft:air" : "blast_furnace[facing=" + c.dir(t > 0 ? 2 : 0) + ",lit=true]" : hollow ? y < 14 ? "magma_block" : y == 14 ? "campfire[lit=true,signal_fire=true,facing=north]" : "minecraft:air" : y % 7 == 5 ? "waxed_cut_copper" : y > 5 && y < 12 && Math.min(Math.abs(u), Math.abs(v)) == 0 && y % 3 == 1 ? "shroomlight" : y < 5 ? "@black" : "bricks");
            }
        }
        // moulds in the casting floor, full of cooling metal
        for (int u = -14; u <= -2; u += 3) for (int v = -5; v <= -3; v++) {
            c.b(u, 0, v, "magma_block");
            c.b(u + 1, 0, v, "waxed_cut_copper");
        }
        // ore bins and slag
        for (int k = 0; k < 4; k++) GMason.goods(c, 16 + (k % 2) * 4, 1, -20 + (k / 2) * 4, k % 2 == 0 ? 1 : 2);
        for (int u = 0; u < 9; u++) for (int v = 0; v < 9; v++) {
            double d = Math.hypot(u - 4, v - 4) + c.rnd(u, 0, v, 176);
            for (int y = 1; y <= 4.6 - d; y++) c.b(15 + u, y, 14 + v, c.rnd(u, y, v, 177) < 0.5 ? "blackstone" : "basalt[axis=y]");
        }
        c.chest(23, 1, -10, 3, "smith");
        c.barrel(23, 1, -8, "quarry");
        lamps(c, new int[]{8, 20}, new int[]{-6, 20}, new int[]{12, 4}, new int[]{-23, -4}, new int[]{8, -22}, new int[]{-23, 20});
        c.being(10, 1, 0, "villager:armorer");
    }
}
