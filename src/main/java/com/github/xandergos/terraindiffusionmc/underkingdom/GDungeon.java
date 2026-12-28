package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The dungeon under the great forge: up to three levels of seven by seven rooms, reached by a winding stair in the floor of
 * the forge. Prison cells and guard rooms lie on top, crypts and dens below, and at the bottom the bones of a dragon the
 * kings kept in chains, next to their treasury. A tunnel leads from the lowest level to the bottom of the quarry.
 */
final class GDungeon {
    /** Room pitch and half the size of a level. */
    static final int S = 15, HALF = 52, N = 3;
    private static final int STAIR = 0, CELLS = 1, GUARD = 2, DEN = 3, CRYPT = 4, RACK = 5, CISTERN = 6, LAB = 7, RUIN = 8, TREASURY = 9, POST = 10, HALL = 11, DOWN = 12;
    private static final String[][] SPAWN = {{"zombie", "skeleton"}, {"cave_spider", "bogged"}, {"stray", "skeleton"}};

    private GDungeon() {
    }

    static void layout(GPlan p) {
        int h = p.levelHeight, n = p.levels;
        for (int l = 0; l < n; l++) {
            int level = l, floor = p.dungeonFloor(l) - p.forgeFloor;
            GForge.part(p, "dungeon", -HALF, -HALF, HALF, HALF, false, c -> level(c.shift(0, floor, 0, 0), level, n, h, exit(p)));
        }
        if (n >= 3) GForge.part(p, "dragon", -22, -22, 22, 22, false, c -> dragon(c.shift(0, p.dungeonFloor(n - 1) - p.forgeFloor, 0, 0), 2 * h - 3));
        // winding stairs: forge to the first level, and on from level to level at alternating ends
        for (int l = 0; l < n; l++) {
            int up = l == 0 ? 0 : p.dungeonFloor(l - 1) - p.forgeFloor, down = p.dungeonFloor(l) - p.forgeFloor, v = l % 2 == 0 ? -2 * S : 2 * S;
            boolean first = l == 0;
            GForge.part(p, "dungeon stair", -7, v - 7, 7, v + 7, false, c -> stairs(c.shift(0, 0, v, 0), up, down, first));
        }
        tunnel(p);
    }

    /** Local direction, in the forge's frame, of the side that faces the quarry. */
    private static int exit(GPlan p) {
        return 2 - p.west() & 3;
    }

    private static void stairs(GCanvas c, int up, int down, boolean first) {
        c.ring(0, down + 1, up, 0, -1, 5.4, "@black");
        c.ring(0, down + 1, up, 0, 1.3, 4.5, "minecraft:air");
        // the first stair always comes out at the opening of its cage, whatever its height
        c.spiral(0, 0, 1.3, 4.5, down, up, 9, first ? 0.75 + (13 - up + down) / 9.0 : 0.75, "polished_blackstone_bricks");
        c.ring(0, down + 1, up + 3, 0, -1, 1.3, "polished_blackstone_bricks");
        // doors at the bottom, on the two sides of the room
        for (int d = -1; d <= 1; d += 2) for (int v = 4; v <= 6; v++) for (int u = -1; u <= 1; u++) for (int y = 1; y <= 3; y++) c.e(u, down + y, d * v);
        for (int k = 0; k < 4; k++) for (int y = down + 4; y < up; y += 5) c.b(5 * GPlan.DX[k], y, 5 * GPlan.DZ[k], "shroomlight");
        if (!first) {
            for (int k = 0; k < 16; k++) {
                int u = (int) Math.round(Math.cos(k * Math.PI / 8) * 5.2), v = (int) Math.round(Math.sin(k * Math.PI / 8) * 5.2);
                if (Math.abs(u) > 1) c.b(u, up + 1, v, "polished_blackstone_brick_wall");
            }
            return;
        }
        // a cage of dark iron round the mouth in the forge floor, open toward the crucible
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            double d = Math.hypot(u, v);
            if (d > 6.3 || d < 5.2) continue;
            boolean door = v > 0 && Math.abs(u) <= 2, post = Math.floorMod(u * 5 + v * 3, 7) == 0;
            if (!door) for (int y = 1; y <= 4; y++) c.b(u, up + y, v, post ? "polished_blackstone" : "iron_bars");
            c.b(u, up + 5, v, "waxed_cut_copper");
        }
        c.box(-1, up + 6, 6, 1, up + 7, 6, "polished_blackstone");
        c.b(0, up + 7, 6, "skeleton_skull[rotation=" + (c.frame()[3] * 4 + 8) % 16 + "]");
        for (int s = -1; s <= 1; s += 2) c.lamp(3 * s, up + 6, 5, true, false);
    }

    // ---- levels ----

    private static int type(GCanvas c, int i, int j, int level, int n, int exit) {
        if (i == 0 && j == -2 || i == 0 && j == 2 && n > 1) return STAIR;
        if (n >= 3 && level > 0 && Math.abs(i) <= 1 && Math.abs(j) <= 1) return HALL;
        if (level == n - 1 && i == 2 && j == 1 && GDeep.tombsBelow(c.p)) return DOWN;
        if (level == n - 1) {
            int[] e = {GPlan.DX[exit] * N, -GPlan.DZ[exit] * N};
            if (i == e[0] && j == e[1]) return POST;
            int t = exit == 1 ? 3 : 1;
            if (i == GPlan.DX[t] * N && j == -GPlan.DZ[t] * N) return TREASURY;
        }
        float r = c.p.h(i, level, j, 61);
        if (level == 0) return Math.abs(i) == 1 ? CELLS : i == 0 ? GUARD : r < 0.3 ? CELLS : r < 0.55 ? RACK : r < 0.8 ? DEN : CISTERN;
        return r < 0.24 ? CRYPT : r < 0.46 ? DEN : r < 0.6 ? LAB : r < 0.74 ? CISTERN : r < 0.86 ? RACK : RUIN;
    }

    /** Whether the wall between a room and its neighbour toward +u ({@code a} = 0) or +v (1) has a way through. */
    private static boolean open(GCanvas c, int i, int j, int a, int level) {
        // a tree that joins every room: along the rows to the middle column and along that column
        if (a == 0 || i == 0) return true;
        return c.p.h(i, level * 7 + 3, j, 62) < 0.7;
    }

    private static void level(GCanvas c, int level, int n, int h, int exit) {
        int H = h - 3;
        String brick = level == 0 ? "@wall" : level == 1 ? "@tuff" : "@black";
        for (int u = -HALF; u <= HALF; u++) for (int v = -HALF; v <= HALF; v++) for (int y = 0; y < h; y++) {
            boolean hall = n >= 3 && level > 0 && Math.max(Math.abs(u), Math.abs(v)) <= 21;
            if (hall && level == 1 && y <= H && Math.max(Math.abs(u), Math.abs(v)) < 18) {
                c.e(u, y, v);
                continue;
            }
            if (hall && level == n - 1 && y > H && Math.max(Math.abs(u), Math.abs(v)) < 18) {
                c.e(u, y, v);
                continue;
            }
            int ku = Math.floorMod(u + 7, S) - 7, kv = Math.floorMod(v + 7, S) - 7;
            boolean wall = !hall && (Math.abs(ku) == 7 || Math.abs(kv) == 7);
            if (y == 0) c.b(u, y, v, wall ? brick : c.rnd(u, 0, v, 63) < 0.12 ? "gravel" : level == 1 ? "@tuff" : "@floor");
            else if (y > H || wall) c.b(u, y, v, brick);
            else c.e(u, y, v);
        }
        if (n >= 3 && level > 0) for (int u = -21; u <= 21; u++) for (int v = -21; v <= 21; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v)), k = Math.min(Math.abs(u), Math.abs(v));
            if (level == 1 && m == 18) c.b(u, 1, v, k % 6 == 0 ? "polished_blackstone" : "polished_blackstone_brick_wall");
            if (level == 1 && m == 18 && k % 6 == 0) c.lamp(u, 2, v, true, false);
            if (level == 1 && m == 17) c.b(u, 0, v, "waxed_cut_copper");
        }
        for (int i = -N; i <= N; i++) for (int j = -N; j <= N; j++) {
            int t = type(c, i, j, level, n, exit);
            for (int a = 0; a < 2; a++) {
                if ((a == 0 ? i : j) == N || !open(c, i, j, a, level)) continue;
                int t2 = type(c, i + 1 - a, j + a, level, n, exit);
                if (t == HALL && t2 == HALL || a == 0 && (t == STAIR || t2 == STAIR)) {
                    if (t == HALL || a == 1) continue;
                }
                doorway(c, i * S + (a == 0 ? 7 : 0), j * S + (a == 1 ? 7 : 0), a, H, c.p.h(i, level, j * 2 + a, 64), t == TREASURY || t2 == TREASURY, wide(t) && wide(t2));
            }
            if (t == HALL || t == STAIR || t == DOWN) continue;
            int li = i, lj = j;
            GWall.shifted(c, i * S, 0, j * S, 0, k -> room(k, t, level, H, li, lj));
        }
    }

    /** Rooms that stand wide open to each other; cells, stairs, the guard post and the treasury keep narrow doorways that few men can hold. */
    private static boolean wide(int type) {
        return type != CELLS && type != TREASURY && type != POST && type != STAIR && type != DOWN && type != CISTERN;
    }

    /** A pointed opening through the two walls between rooms; {@code a} = 0 leads along u. */
    private static void doorway(GCanvas c, int u, int v, int a, int H, float r, boolean strong, boolean wide) {
        int half = wide ? 2 : 1;
        for (int k = 0; k <= 1; k++) for (int o = -half - 1; o <= half + 1; o++) for (int y = 0; y <= Math.min(4 + half, H); y++) {
            int x = a == 0 ? u + k : u + o, z = a == 0 ? v + o : v + k;
            boolean in = y > 0 && Math.abs(o) <= half && y <= Math.min(H - 1, 3 + half - Math.abs(o));
            if (in) c.b(x, y, z, "minecraft:air");
            else c.b(x, y, z, Math.abs(o) == half + 1 && y == 3 ? "chiseled_polished_blackstone" : "polished_blackstone_bricks");
            if (in && strong && k == 0) c.b(x, y, z, o == 0 && y < 3 ? "minecraft:air" : "iron_bars");
            if (in && !strong && !wide && k == 0 && r < 0.25 && (o != 0 || y > 2)) c.b(x, y, z, "iron_bars");
        }
    }

    // ---- rooms (centre at 0,0; the floor is y = 0; six blocks to each wall) ----

    private static void room(GCanvas c, int type, int level, int H, int i, int j) {
        switch (type) {
            case CELLS -> cells(c, H);
            case GUARD -> guard(c, H);
            case DEN -> den(c, level, H, i + j & 1);
            case CRYPT -> crypt(c, H);
            case RACK -> rack(c, H);
            case CISTERN -> cistern(c, H);
            case LAB -> lab(c, H);
            case TREASURY -> treasury(c, H);
            case POST -> guard(c, H);
            default -> ruin(c, H);
        }
        if (type != TREASURY && type != DEN) corners(c, H, level > 0);
    }

    private static void corners(GCanvas c, int H, boolean soul) {
        for (int s = -1; s <= 1; s += 2) {
            c.chain(5 * s, H, H, 3 * s);
            c.lamp(5 * s, H - 1, 3 * s, soul, true);
        }
        c.s(-6, H, 6, "cobweb");
        c.s(6, H, -6, "cobweb");
    }

    /** Whether a cell holds a barrel of loot; its door always stands open. */
    private static boolean barrel(GCanvas c, int s, int t) {
        float r = c.rnd(s, 2, t, 66);
        return r >= 0.5 && r < 0.75;
    }

    /** Six cells along an aisle, some with a skeleton still in chains. */
    private static void cells(GCanvas c, int H) {
        c.lamp(0, H, 0, false, true);
        for (int s = -1; s <= 1; s += 2) {
            for (int v = -6; v <= 6; v++) for (int y = 1; y <= H; y++) {
                // the aisle that crosses to the next rooms stays open
                boolean gap = Math.abs(v) <= 1;
                if (gap) continue;
                // each door stands between the side wall and a pier, with its lever on the pier
                boolean gate = Math.abs(v) == 3 && y <= 2;
                boolean open = c.rnd(s, 1, v, 65) < 0.3 || barrel(c, s, Integer.signum(v));
                c.b(3 * s, y, v, y > 3 || Math.abs(v) == 4 || Math.abs(v) == 3 && y == 3 ? "@wall" : gate ? "iron_door[facing=" + c.dir(s > 0 ? 1 : 3) + ",half=" + (y == 1 ? "lower" : "upper") + ",hinge=" + (s * v > 0 ? "right" : "left") + ",open=" + open + ",powered=" + open + "]" : "iron_bars");
                if (Math.abs(v) == 4 && y == 2) c.b(2 * s, y, v, "lever[face=wall,facing=" + c.dir(s > 0 ? 3 : 1) + ",powered=" + open + "]");
            }
            for (int t = -1; t <= 1; t += 2) {
                for (int u = 3; u <= 6; u++) for (int y = 1; y <= H; y++) c.b(s * u, y, 2 * t, "@wall");
                float r = barrel(c, s, t) ? 0.6f : c.rnd(s, 2, t, 66);
                c.b(6 * s, 1, 6 * t, "hay_block[axis=y]");
                c.b(5 * s, 1, 6 * t, "gray_carpet");
                c.chain(6 * s, 3, H, 4 * t);
                if (r < 0.5) {
                    c.b(6 * s, 1, 4 * t, "bone_block[axis=y]");
                    c.b(6 * s, 2, 4 * t, "skeleton_skull[rotation=" + (c.frame()[3] * 4 + (s > 0 ? 12 : 4)) % 16 + "]");
                } else if (r < 0.61) c.barrel(6 * s, 1, 3 * t, "dungeon");
                else c.b(6 * s, 1, 3 * t, "cauldron");
            }
        }
    }

    private static void guard(GCanvas c, int H) {
        c.box(-1, 1, 3, 1, 1, 4, "dark_oak_slab[type=top]");
        c.b(0, 2, 3, "candle[candles=3,lit=true]");
        for (int s = -1; s <= 1; s += 2) {
            c.stair(2 * s, 1, 3, "dark_oak_planks", s > 0 ? 1 : 3, false);
            c.rack(3 * s, 3, -6, 0, s > 0 ? "iron_sword,iron_axe,shield" : "crossbow,iron_spear,iron_sword");
            c.bed(6 * s, 1, 5, 0, "red");
        }
        c.chest(-5, 1, -6, 0, "dungeon");
        c.barrel(5, 1, -6, "barrel");
        c.b(-6, 1, -5, "smoker[facing=" + c.dir(1) + ",lit=true]");
    }

    private static void den(GCanvas c, int level, int H, int pick) {
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            float r = c.rnd(u, 1, v, 67);
            if (Math.min(Math.abs(u), Math.abs(v)) <= 1) continue;
            if (r < 0.1) c.b(u, 1, v, "cobweb");
            else if (r < 0.16) c.b(u, H, v, "cobweb");
            else if (r < 0.22) c.b(u, 1, v, "bone_block[axis=" + (r < 0.19 ? "x" : "z") + "]");
            if (r > 0.6) c.b(u, 0, v, r < 0.8 ? "mossy_cobblestone" : "@rubble");
        }
        c.spawner(3, 1, 3, SPAWN[Math.min(level, 2)][pick]);
        c.chest(5, 1, 5, 2, "dungeon");
        c.chest(-5, 1, -5, 0, "dungeon");
        c.b(-4, 1, 4, "soul_torch");
    }

    private static void crypt(GCanvas c, int H) {
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            // sarcophagi and walls of skulls
            c.box(3 * s, 1, 3 * t, 5 * s, 1, 4 * t, "polished_tuff");
            c.box(3 * s, 2, 3 * t, 5 * s, 2, 4 * t, "polished_tuff_slab[type=bottom]");
            for (int u = 2; u <= 6; u++) for (int y = 1; y <= 4; y++) c.b(u * s, y, 6 * t, y == 4 ? "tuff_bricks" : (u + y) % 2 == 0 ? "chiseled_bookshelf[facing=" + c.dir(t > 0 ? 2 : 0) + "]" : "bone_block[axis=y]");
            c.b(2 * s, 1, 2 * t, "candle[candles=" + (2 + (s + t + 2) / 4) + ",lit=true]");
        }
        c.chest(6, 1, 3, 3, "dungeon");
    }

    private static void rack(GCanvas c, int H) {
        // a pit of lava under a grate, cages above it
        for (int u = 2; u <= 5; u++) for (int v = 2; v <= 5; v++) {
            boolean in = u > 2 && u < 5 && v > 2 && v < 5;
            c.b(u, 0, v, in ? "waxed_copper_grate" : "polished_blackstone");
            c.b(u, -1, v, in ? "lava[level=0]" : "polished_blackstone");
            c.b(u, -2, v, "polished_blackstone");
        }
        for (int[] q : new int[][]{{-4, 4}, {-4, -4}}) {
            c.chain(q[0], 5, H, q[1]);
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                for (int y = 2; y <= 3; y++) if (a != 0 || b != 0) c.b(q[0] + a, y, q[1] + b, "iron_bars");
                c.b(q[0] + a, 1, q[1] + b, "waxed_cut_copper_slab[type=top]");
                c.b(q[0] + a, 4, q[1] + b, "waxed_cut_copper_slab[type=bottom]");
            }
            c.b(q[0], 2, q[1], "skeleton_skull[rotation=6]");
        }
        c.b(5, 1, -5, "anvil[facing=" + c.dir(0) + "]");
        c.b(4, 1, -6, "water_cauldron[level=2]");
        c.rack(3, 3, -6, 0, "shears,iron_axe,iron_chain");
        c.barrel(6, 1, -4, "dungeon");
    }

    private static void cistern(GCanvas c, int H) {
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            boolean walk = Math.min(Math.abs(u), Math.abs(v)) <= 1;
            c.b(u, -1, v, "tuff_bricks");
            c.b(u, 0, v, walk ? "polished_tuff" : "water[level=0]");
            if (!walk && c.rnd(u, 0, v, 68) < 0.12) c.b(u, 1, v, "lily_pad");
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            c.box(4 * s, 0, 4 * t, 4 * s, H, 4 * t, "tuff_bricks");
            c.b(4 * s, 3, 4 * t, "sea_lantern");
        }
    }

    private static void lab(GCanvas c, int H) {
        for (int u = -5; u <= 5; u++) if (Math.abs(u) > 1) {
            c.b(u, 1, -6, u % 3 == 0 ? "bookshelf" : "dark_oak_slab[type=top]");
            c.b(u, 1, 6, "bookshelf");
            c.b(u, 2, 6, u % 2 == 0 ? "bookshelf" : "chiseled_bookshelf[facing=" + c.dir(2) + "]");
            if (u % 3 != 0) c.b(u, 2, -6, u == 5 || u == -5 ? "potted_wither_rose" : u % 2 == 0 ? "brewing_stand" : "candle[candles=2,lit=true]");
        }
        c.b(-4, 1, 3, "water_cauldron[level=3]");
        c.b(4, 1, 3, "enchanting_table");
        c.b(4, 0, 3, "crying_obsidian");
        c.chest(5, 1, -3, 3, "library");
        c.barrel(-6, 1, -3, "dungeon");
    }

    private static void ruin(GCanvas c, int H) {
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            if (Math.min(Math.abs(u), Math.abs(v)) <= 1) continue;
            int h = (int) (c.p.n2(c.x(u, v) / 4.0, c.z(u, v) / 4.0, 69) * H * 0.9) - 1;
            for (int y = 1; y <= h; y++) c.b(u, y, v, "@rubble");
            float r = c.rnd(u, 3, v, 70);
            if (h >= 0 && h < H && r < 0.12) c.b(u, Math.max(0, h) + 1, v, r < 0.06 ? "cobweb" : "bone_block[axis=x]");
        }
        c.chest(0, 1, 6, 2, "dungeon");
    }

    /** The treasury of the kings: gilded pillars, racks of arms and chests between piles of copper and gold. */
    private static void treasury(GCanvas c, int H) {
        for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
            c.b(u, 0, v, (u + v & 1) == 0 ? "gilded_blackstone" : "polished_blackstone");
            if (Math.abs(u) >= 4 && Math.abs(v) >= 4) {
                int h = Math.min(3, Math.abs(u) + Math.abs(v) - 8);
                for (int y = 1; y <= h; y++) c.b(u, y, v, c.rnd(u, y, v, 71) < 0.1 ? "raw_gold_block" : c.rnd(u, y, v, 71) < 0.5 ? "waxed_copper_block" : "waxed_cut_copper");
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            c.chest(3 * s, 1, 5, 2, s > 0 ? "forge_legend" : "palace");
            c.chest(3 * s, 1, -5, 0, "forge");
            c.b(2 * s, 1, 2, "polished_blackstone");
            c.soulFire(2 * s, 2, 2);
            c.b(2 * s, 1, -2, "polished_blackstone");
            c.soulFire(2 * s, 2, -2);
        }
        c.lamp(0, H, 0, true, true);
    }

    // ---- the dragon ----

    /** Bones of a dragon curled on the floor of a hall two levels high, its neck and wings in chains. */
    private static void dragon(GCanvas c, int H) {
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            for (int y = 1; y <= H; y++) c.ring(15 * s, y, y, 15 * t, -1, y < 3 || y > H - 3 ? 2.6 : 1.8, y % 7 == 0 ? "waxed_cut_copper" : "@black");
            for (int k = 0; k < 4; k++) {
                c.b(15 * s + 2 * GPlan.DX[k], 5, 15 * t + 2 * GPlan.DZ[k], "polished_blackstone");
                c.b(15 * s + 2 * GPlan.DX[k], 6, 15 * t + 2 * GPlan.DZ[k], "soul_lantern[hanging=false]");
            }
        }
        for (int u = -13; u <= 13; u++) for (int v = -13; v <= 13; v++) {
            double d = Math.hypot(u, v);
            if (d < 13.5) c.b(u, 0, v, d > 12.4 ? "waxed_cut_copper" : c.rnd(u, 0, v, 72) < 0.35 ? "soul_soil" : c.rnd(u, 0, v, 72) < 0.5 ? "bone_block[axis=y]" : "polished_blackstone");
        }
        GWall.bowl(c, 15, 2, 0, 2.4, 3);
        GWall.bowl(c, -15, 2, 0, 2.4, 3);
        GWall.bowl(c, 0, 2, 16, 2.4, 3);
        String bone = "bone_block[axis=y]";
        // spine: a spiral from the tail tip outside round to the neck, which rises over the middle
        double[] last = null;
        for (int k = 0; k <= 110; k++) {
            double t = k / 110.0, a = -0.6 + t * 4.9, r = 11.5 - 2.5 * Math.max(0, t - 0.6) * 2.5 - Math.max(0, t - 0.8) * 30;
            double y = 1.4 + 4.2 * Math.sin(Math.min(1, t * 1.6) * Math.PI / 2) * Math.min(1, t * 2) + Math.max(0, t - 0.78) * 24;
            double[] now = {Math.cos(a) * r, y, Math.sin(a) * r};
            double thick = t < 0.35 ? 0.6 + t * 1.4 : t < 0.75 ? 1.25 : 1.1;
            if (last != null) c.limb(last[0], last[1], last[2], now[0], now[1], now[2], thick, thick, bone);
            if (k % 3 == 0 && t < 0.95) c.b((int) Math.round(now[0]), (int) Math.round(y + thick + 0.6), (int) Math.round(now[2]), "bone_block[axis=y]");
            // ribs of the chest, inward and outward down to the floor
            if (t > 0.34 && t < 0.72 && k % 4 == 0) for (int s = -1; s <= 1; s += 2) for (int q = 0; q <= 12; q++) {
                double w = q / 12.0 * Math.PI * 0.86, out = Math.sin(w) * 3.8 * (1 - 1.6 * Math.abs(t - 0.53)), dn = y - (1 - Math.cos(w)) * (y - 0.6) / 1.9;
                c.b((int) Math.round(Math.cos(a) * (r + s * out)), Math.max(1, (int) Math.round(dn)), (int) Math.round(Math.sin(a) * (r + s * out)), bone);
            }
            last = now;
        }
        // skull: jaws open toward the door
        double hy = last[1];
        int hu = (int) Math.round(last[0]), hv = (int) Math.round(last[2]), y0 = (int) Math.round(hy);
        c.ball(hu, y0 + 0.5, hv, 2.6, 2.2, 3, bone);
        c.limb(hu, y0 + 0.4, hv + 2, hu, y0 - 0.2, hv + 8, 2, 1.1, bone);
        c.limb(hu, y0 - 1.5, hv + 1, hu, y0 - 4, hv + 6.5, 1.3, 0.7, bone);
        for (int s = -1; s <= 1; s += 2) {
            c.b(hu + 2 * s, y0 + 1, hv + 2, "sea_lantern");
            c.limb(hu + 1.6 * s, y0 + 2, hv - 1, hu + 4 * s, y0 + 4.4, hv - 5, 0.8, 0.5, bone);
            for (int k = 3; k <= 7; k += 2) c.b(hu + s, y0 - 2, hv + k, "pointed_dripstone[vertical_direction=down,thickness=tip]");
            // chains from the roof to the horns and the neck
            c.chain(hu + 4 * s, y0 + 5, H, hv - 5);
            // wing: an arm and three fingers leaning on the pillars
            double wu = 4 * s, wv = -9;
            c.limb(wu, 5, wv, 13 * s, 12, -11, 0.9, 0.7, bone);
            for (int f = 0; f < 3; f++) c.limb(13 * s, 12, -11, (16 - f * 2) * s, 1, -4 + f * 6, 0.6, 0.45, bone);
            c.chain(13 * s, 13, H, -11);
        }
        c.chain(hu, y0 + 3, H, hv);
        c.spawner(-16, 1, -4, "stray");
        c.spawner(16, 1, 4, "skeleton");
        c.chest(0, 1, 0, 0, "dungeon");
    }

    // ---- way out ----

    /** From the guard post of the lowest level to the bottom of the quarry: along the plan's back axis, then toward the pit. */
    private static void tunnel(GPlan p) {
        int fu = p.u(p.cx - GPlan.FORGE_WEST, p.cz), fv = p.v(p.cx - GPlan.FORGE_WEST, p.cz);
        int from = p.dungeonFloor(p.levels - 1), to = p.quarryFloor, start = fv - HALF, bend = GPlan.QUARRY_V, end = mouth(p);
        p.add(GPart.local(p, "tunnel", fu, start, 2, -4, -8, 4, start - bend + 4, false, c -> {
            int len = start - bend;
            for (int v = -8; v <= len + 3; v++) bore(c, v, step(from, to, v - 6), v < 1 ? 1 : v > len + 1 ? 2 : 0, v > len - 3);
        }));
        p.add(GPart.local(p, "tunnel", fu, bend, 3, -4, 2, 4, fu - end, false, c -> {
            for (int v = 2; v <= fu - end; v++) bore(c, v, to, 0, false);
            // a barred gate just inside the mouth, so that nobody leaves the dungeon this way
            int at = fu - end - GATE_IN;
            for (int u = -2; u <= 2; u++) for (int y = 1; y <= 4; y++) if (Math.abs(u) < 2 || y < 4) c.b(u, to + y, at, u == 0 && y == 2 ? "lodestone" : "iron_bars");
            for (int s = -1; s <= 1; s += 2) c.b(3 * s, to + 3, at + 2, "shroomlight");
            c.sign(2, to + 2, at + 1, 0, "DUNGEON TUNNEL|keep locked|key: camp chest");
        }));
    }

    /** How far inside the mouth of the tunnel its gate stands. */
    private static final int GATE_IN = 3;

    /** The u at which the tunnel comes out of the wall of the pit. */
    private static int mouth(GPlan p) {
        for (int u = GPlan.QUARRY_U + 14; u < GPlan.QUARRY_U + GPlan.QUARRY_R; u++) {
            boolean rock = true;
            for (int o = -4; o <= 4 && rock; o++) rock = p.ground(p.x(u, GPlan.QUARRY_V + o), p.z(u, GPlan.QUARRY_V + o)) > p.F + p.quarryFloor + 6;
            if (rock) return u;
        }
        return GPlan.QUARRY_U + 14;
    }

    static void lock(GPlan p, java.util.List<KLocks.Lock> all) {
        GCanvas c = new GCanvas(p).at(p.x(0, GPlan.QUARRY_V), p.F, p.z(0, GPlan.QUARRY_V), p.gate + 3);
        int at = -mouth(p) - GATE_IN;
        all.add(KLocks.lock(c, "quarry", -2, p.quarryFloor + 1, at, 2, p.quarryFloor + 4, at, p.F, -1));
    }

    private static int step(int from, int to, int v) {
        return Math.max(to, from - Math.max(0, v));
    }

    /** One slice of a timbered tunnel; {@code mode} 1 only cuts the wall of the dungeon, 2 closes the end. */
    private static void bore(GCanvas c, int v, int floor, int mode, boolean bend) {
        for (int u = -4; u <= 4; u++) for (int y = floor - 2; y <= floor + 6; y++) {
            boolean in = Math.abs(u) <= 2 && y > floor && y <= floor + (Math.abs(u) == 2 ? 3 : 4);
            if (bend && Math.abs(u) > 2 && y > floor && y <= floor + 3 && mode != 2) in = true;
            if (mode == 1) {
                if (Math.abs(u) <= 1 && in && y <= floor + 3 && v >= -1) c.e(u, y, v);
                continue;
            }
            if (mode == 2) in = false;
            c.b(u, y, v, in ? "minecraft:air" : y == floor ? "gravel" : "@rough");
        }
        if (mode != 0 || bend) return;
        if (Math.floorMod(v, 6) == 0) {
            for (int s = -1; s <= 1; s += 2) for (int y = 1; y <= 3; y++) c.b(2 * s, floor + y, v, y == 3 ? "stripped_dark_oak_log[axis=" + c.axis('u') + "]" : "dark_oak_fence");
            c.beam(-1, floor + 4, v, 1, floor + 4, v, "stripped_dark_oak_log");
            c.lamp(0, floor + 3, v, false, true);
        }
    }
}
