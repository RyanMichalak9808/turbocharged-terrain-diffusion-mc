package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.List;

/**
 * The four districts: temple, market, smithies and library. Each takes a lot that opens onto one of the avenues, in a
 * quarter of its own where the cavern leaves room, before the houses fill the rest of the ground. Every workplace gets
 * the job block and the villager that belongs to it.
 */
final class KDistricts {
    private static final int TEMPLE = 0, MARKET = 1, SMITHS = 2, LIBRARY = 3;
    private static final String[] NAMES = {"temple", "market", "smithies", "library"};
    /** Lot sizes per district, largest first: length along the avenue, depth away from it. */
    private static final int[][][] SIZES = {
            {{11, 17}, {9, 15}, {9, 13}, {9, 11}, {7, 9}},
            {{15, 11}, {11, 11}, {11, 9}, {7, 7}},
            {{17, 9}, {13, 9}, {11, 8}, {9, 7}, {7, 7}},
            {{13, 13}, {11, 11}, {9, 9}, {9, 7}, {7, 7}}};
    private static final int EDGE = 7;

    final KGen g;
    final KCanvas c;
    final KCity city;
    final int F;
    /** Where the key to the royal vault is hidden ("temple" or "library"), or null when neither fits. */
    String keyPlace;
    private final List<String> built = new ArrayList<>();
    /** Ground the districts have taken. */
    private final java.util.HashSet<Long> lots = new java.util.HashSet<>();

    // the lot being built: along the avenue (a) and away from it (b)
    private boolean alongX;
    private int sx, sz, a0, L, W;

    KDistricts(KGen g, KCity city) {
        this.g = g;
        this.c = g.c;
        this.city = city;
        F = g.F;
    }

    void run() {
        int turn = (int) ((g.seed >>> 7) & 7);
        boolean[] quarter = new boolean[4];
        for (int kind = 0; kind < 4; kind++) {
            boolean done = false;
            // first a quarter without a district, then any free lot; where the ring is too narrow, the edge of the plaza
            for (int pass = 0; pass < 4 && !done; pass++) {
                for (int s = 0; s < SIZES[kind].length && !done; s++) {
                    for (int k = 0; k < 8 && !done; k++) {
                        int lot = (k * 3 + turn + kind * 2) & 7, q = lot >> 1;
                        if (pass % 2 == 0 && quarter[q]) continue;
                        if (!place(lot, SIZES[kind][s][0], SIZES[kind][s][1], pass >= 2)) continue;
                        quarter[q] = true;
                        ground();
                        switch (kind) {
                            case TEMPLE -> temple();
                            case MARKET -> market();
                            case SMITHS -> smiths();
                            default -> library();
                        }
                        built.add(NAMES[kind] + " " + L + "x" + W);
                        done = true;
                    }
                }
            }
        }
    }

    /** Finds the lot of this size nearest the plaza along one side of one avenue and reserves it. */
    private boolean place(int lot, int len, int depth, boolean plaza) {
        int q = lot >> 1;
        alongX = (lot & 1) == 0;
        sx = (q & 1) == 0 ? 1 : -1;
        sz = (q & 2) == 0 ? 1 : -1;
        L = len;
        W = depth;
        for (a0 = plaza ? Math.max(Math.min(g.a1, g.rp - 13), g.well + 1) + 2 : g.rp - 2; a0 + len <= g.Rc; a0++) {
            boolean ok = true;
            for (int a = -1; a <= len && ok; a++) for (int b = 0; b <= depth && ok; b++) ok = free(x(a, b), z(a, b), plaza) && g.m.open(x(a, b), z(a, b));
            if (!ok) continue;
            for (int a = -1; a <= len; a++) for (int b = 0; b <= depth; b++) {
                city.mark(x(a, b), z(a, b));
                lots.add(((long) x(a, b) << 32) ^ (z(a, b) & 0xFFFFFFFFL));
            }
            return true;
        }
        return false;
    }

    private boolean free(int x, int z, boolean plaza) {
        if (!city.taken(x, z)) return true;
        return plaza && g.rad(x, z) <= g.rp + 1.5 && !lots.contains(((long) x << 32) ^ (z & 0xFFFFFFFFL));
    }

    // ---- lot coordinates ----

    private int x(int a, int b) {
        return g.cx + sx * (alongX ? a0 + a : EDGE + b);
    }

    private int z(int a, int b) {
        return g.cz + sz * (alongX ? EDGE + b : a0 + a);
    }

    private void set(int a, int y, int b, String m) {
        c.set(x(a, b), F + y, z(a, b), m);
    }

    private void air(int a, int y, int b) {
        c.air(x(a, b), F + y, z(a, b));
    }

    /** World direction of a step in lot coordinates. */
    private int dir(int da, int db) {
        int dx = sx * (alongX ? da : db), dz = sz * (alongX ? db : da);
        return dx > 0 ? 1 : dx < 0 ? 3 : dz > 0 ? 2 : 0;
    }

    private String facing(int da, int db) {
        return P.DIRS[dir(da, db)];
    }

    private void villager(int a, int b, String profession) {
        c.mob(x(a, b), F + 1, z(a, b), "villager:" + profession);
    }

    private void chest(int a, int y, int b, int da, int db, String loot) {
        set(a, y, b, "chest[facing=" + facing(da, db) + ",type=single]#" + loot);
    }

    /** Paves the lot, joins it to the avenue and clears the space above it. */
    private void ground() {
        for (int a = -1; a <= L; a++) {
            for (int b = -2; b <= W; b++) {
                if (b >= 0) for (int y = 1; y <= 12; y++) air(a, y, b);
                else for (int y = 1; y <= 4; y++) if (b == -1) air(a, y, b);
                set(a, 0, b, ((a + b) & 1) == 0 ? "polished_tuff" : "tuff_bricks");
            }
        }
    }

    // ---- market ----

    private void market() {
        String[][] trades = {{"barrel[facing=up,open=false]#plain", "fisherman"}, {"composter[level=8]", "farmer"}, {"smoker[facing=%s,lit=true]", "butcher"},
                {"loom[facing=%s]", "shepherd"}, {"fletching_table", "fletcher"}, {"lectern[facing=%s,has_book=false,powered=false]", "librarian"}};
        String[] wool = {"red", "orange", "yellow", "white", "black", "red"};
        int n = (L + 1) / 4, stall = 0;
        for (int row = 0; row < 2; row++) {
            if (row == 1 && W < 9) break;
            for (int i = 0; i < n && stall < trades.length; i++) {
                if (row == 1 && i == n / 2) continue;  // the way in from the avenue
                int a = i * 4, back = row == 0 ? W - 1 : 0, in = row == 0 ? -1 : 1;
                String[] t = trades[stall];
                for (int k = 0; k <= 2; k += 2) for (int d = 0; d <= 2; d += 2) for (int y = 1; y <= 3; y++) set(a + k, y, back + in * d, "dark_oak_fence");
                for (int k = 0; k <= 2; k++) for (int d = 0; d <= 2; d++) set(a + k, 4, back + in * d, (k & 1) == 0 ? wool[stall] + "_wool" : "white_wool");
                for (int k = 0; k <= 2; k++) if (k != 1) set(a + k, 5, back + in, P.lantern(false));
                set(a + 1, 1, back, String.format(t[0], facing(0, in)));
                set(a + 1, 3, back, P.lantern(true));
                set(a + 1, 1, back + in * 2, "dark_oak_slab[type=top]");
                set(a + 1, 2, back + in * 2, stall % 3 == 0 ? "cake" : stall % 3 == 1 ? "decorated_pot[facing=" + facing(0, in) + "]" : "candle[candles=3,lit=true]");
                if ((stall & 1) == 0) set(a + 2, 1, back + in, "barrel[facing=up,open=false]");
                else set(a + 2, 1, back + in, stall == 1 ? "pumpkin" : "hay_block[axis=y]");
                villager(a + 1, back + in, t[1]);
                stall++;
            }
        }
        int mid = n / 2 * 4 + 1, b = W >= 9 ? W / 2 : 2;
        set(mid, 0, b, "chiseled_polished_blackstone");
        set(mid, 1, b, "bell[attachment=floor,facing=" + facing(0, -1) + "]");
    }

    // ---- smithies ----

    private void smiths() {
        int front = W >= 9 ? 3 : 2, back = W - 1, h = 5, bays = L >= 13 ? 3 : 2;
        for (int a = 0; a < L; a++) {
            for (int b = front; b <= back; b++) {
                boolean wall = a == 0 || a == L - 1 || b == back;
                for (int y = 1; y <= h; y++) if (wall) set(a, y, b, y == h ? "polished_blackstone_bricks" : g.masonry(y, x(a, b), z(a, b)));
                set(a, 0, b, ((a + b) & 1) == 0 ? "deepslate_tiles" : "polished_blackstone_bricks");
                set(a, h + 1, b, b == front || a == 0 || a == L - 1 || b == back ? "waxed_weathered_cut_copper" : "waxed_oxidized_cut_copper");
            }
            set(a, h, front, "polished_blackstone_bricks");
            set(a, h, front - 1, "waxed_weathered_cut_copper_slab[type=top]");
        }
        String[] smith = {"armorer", "weaponsmith", "toolsmith"};
        for (int i = 0; i < bays; i++) {
            int lo = 1 + i * (L - 1) / bays, hi = (i + 1) * (L - 1) / bays - 1, m = (lo + hi) / 2;
            if (i > 0) for (int b = front; b < back; b++) for (int y = 1; y < h; y++) {
                if (b == front || b >= back - 1) set(lo - 1, y, b, "polished_tuff");
            }
            for (int y = 1; y < h; y++) {
                if (i == 0) set(0, y, front, "polished_tuff");
                if (i == bays - 1) set(L - 1, y, front, "polished_tuff");
            }
            String in = facing(0, -1);
            // forge: hearth, smoke stack and the job block beside it
            set(m, 1, back - 1, i == 1 ? "grindstone[face=floor,facing=" + in + "]" : i == 0 ? "blast_furnace[facing=" + in + ",lit=true]" : "smithing_table");
            set(m, 1, back, "polished_blackstone_bricks");
            set(m, 2, back, "magma_block");
            set(m, h + 1, back - 1, "campfire[lit=true]");
            set(m, h, back - 1, "polished_blackstone_bricks");
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int y = h + 1; y <= h + 3; y++) set(m + o[0], y, back - 1 + o[1], y == h + 2 ? "waxed_weathered_cut_copper" : "deepslate_bricks");
            air(m, h + 2, back - 1);
            air(m, h + 3, back - 1);
            if (m + 1 <= hi) set(m + 1, 1, back - 1, i == 1 ? "lava_cauldron" : "anvil[facing=" + facing(1, 0) + "]");
            if (m - 1 >= lo) chest(m - 1, 1, back - 1, 0, -1, "loot/smith");
            set(m, h - 1, back - 2, P.lantern(true));
            villager(m, back - 2, smith[i]);
        }
        for (int a = 1; a < L; a += 4) set(a, h - 1, front - 1, P.lantern(true));
    }

    // ---- library ----

    private void library() {
        int h = 7, mid = L / 2;
        shell(h, "tuff_bricks", "polished_tuff", "yellow_stained_glass");
        String lectern = "lectern[facing=" + facing(0, -1) + "]";
        for (int a = 1; a < L - 1; a++) {
            for (int b = 1; b < W - 1; b++) {
                boolean side = a == 1 || a == L - 2, end = b == W - 2;
                set(a, 0, b, ((a + b) & 1) == 0 ? "dark_oak_planks" : "spruce_planks");
                if (!side && !end || side && b == 1) continue;
                boolean gap = side && b % 3 == 2 && !end;  // reading nooks under the windows
                for (int y = 1; y <= 4; y++) if (!gap || y == 1) set(a, y, b, "bookshelf");
                if (gap) set(a, 2, b, "candle[candles=2,lit=true]");
            }
        }
        for (int b = 3; b <= W - 5; b += 3) {
            set(mid - 1, 1, b, "dark_oak_slab[type=top]");
            set(mid + 1, 1, b, "dark_oak_slab[type=top]");
            set(mid - 1, 2, b, "candle[candles=3,lit=true]");
        }
        set(mid - 2, 1, W - 3, lectern);
        set(mid + 2, 1, W - 3, lectern);
        villager(mid - 2, W - 4, "librarian");
        villager(mid + 2, W - 4, "librarian");
        chest(mid, 1, W - 3, 0, -1, "loot/library");
        set(mid, 2, W - 2, KHistory.shelf(dir(0, -1)));
        chandelier(mid, h, W / 2);
        if (keyPlace == null) {
            keyPlace = "library";
            chest(mid, 3, W - 2, 0, -1, "key");
        }
    }

    // ---- temple of the Forge-Sun ----

    private void temple() {
        int h = 8, mid = L / 2;
        shell(h, "polished_blackstone_bricks", "chiseled_polished_blackstone", "orange_stained_glass");
        for (int b = 1; b < W - 1; b++) {
            for (int a = 1; a < L - 1; a++) set(a, 0, b, a == mid ? "waxed_cut_copper" : ((a + b) & 1) == 0 ? "polished_blackstone" : "polished_tuff");
            if (b <= W - 6 && b >= 2) set(mid, 1, b, "red_carpet");
            if (b >= 2 && b <= W - 7 && b % 2 == 0) {
                for (int a = 2; a < L - 2; a++) if (Math.abs(a - mid) >= 2) set(a, 1, b, P.stair("polished_blackstone_bricks", dir(0, -1), false));
            }
        }
        // the altar: a small sun over a raised step, the priest's brewing stand and candles
        int al = W - 4;
        for (int a = mid - 1; a <= mid + 1; a++) set(a, 1, al, a == mid ? "gilded_blackstone" : "polished_blackstone_bricks");
        set(mid, 2, al, "brewing_stand");
        set(mid - 1, 2, al, "candle[candles=4,lit=true]");
        set(mid + 1, 2, al, "candle[candles=4,lit=true]");
        for (int a = -1; a <= 1; a++) for (int y = -1; y <= 1; y++) set(mid + a, 5 + y, W - 1, a == 0 && y == 0 ? "shroomlight" : Math.abs(a) + Math.abs(y) == 1 ? "ochre_froglight[axis=y]" : "gilded_blackstone");
        villager(mid, al - 1, "cleric");
        chest(1, 1, W - 2, 0, -1, "loot/throne");
        set(L - 2, 1, W - 2, "decorated_pot[facing=" + facing(0, -1) + "]");
        chandelier(mid, h, W / 2 - 1);
        crypt(mid);
        keyPlace = "temple";
    }

    /** The crypt with the key: under the altar, by a ladder below a carpet behind it. */
    private void crypt(int mid) {
        int b1 = W - 2, b0 = b1 - 4;
        for (int a = mid - 2; a <= mid + 2; a++) for (int b = b0 - 1; b <= b1 + 1; b++) for (int y = -5; y <= -1; y++) {
            boolean in = Math.abs(a - mid) <= 1 && b >= b0 && b <= b1 && y >= -4 && y <= -2;
            if (in) air(a, y, b);
            else set(a, y, b, y == -5 ? "polished_blackstone" : "deepslate_bricks");
        }
        for (int y = -4; y <= -1; y++) set(mid, y, b1, "ladder[facing=" + facing(0, -1) + ",waterlogged=false]");
        set(mid, 0, b1, "dark_oak_trapdoor[facing=" + facing(0, -1) + ",half=top,open=false]#secret");
        set(mid, 1, b1, "red_carpet");
        chest(mid, -4, b0, 0, 1, "key");
        set(mid - 1, -4, b0, "chiseled_polished_blackstone");
        set(mid - 1, -3, b0, "soul_lantern[hanging=false]");
        set(mid + 1, -4, b0, "chiseled_polished_blackstone");
        set(mid + 1, -3, b0, "skeleton_skull[rotation=" + new int[]{0, 4, 8, 12}[dir(0, 1)] + "]");
    }

    // ---- shared ----

    /** Walls with corner piers and tall lit windows, a three-wide arched entrance on the avenue and a hipped copper roof. */
    private void shell(int h, String wall, String pier, String glass) {
        int mid = L / 2;
        for (int a = 0; a < L; a++) {
            for (int b = 0; b < W; b++) {
                boolean ea = a == 0 || a == L - 1, eb = b == 0 || b == W - 1;
                if (!ea && !eb) continue;
                boolean corner = ea && eb || ea && b % 4 == 0;
                for (int y = 1; y <= h; y++) {
                    boolean window = !corner && y >= 3 && y <= h - 2 && (ea ? b % 4 == 2 : b == 0 ? Math.abs(a - mid) == 3 && a > 0 && a < L - 1 : false);
                    set(a, y, b, y == 1 || corner ? pier : window ? glass : wall);
                    if (window && y == 3) set(a + (a == 0 ? 0 : 0), h - 1, b, pier);
                }
            }
        }
        for (int a = mid - 1; a <= mid + 1; a++) for (int y = 1; y <= (a == mid ? 4 : 3); y++) air(a, y, 0);
        for (int s = -1; s <= 1; s += 2) {
            set(mid + 2 * s, 1, -1, "polished_blackstone_brick_wall");
            set(mid + 2 * s, 2, -1, "polished_blackstone_brick_wall");
            set(mid + 2 * s, 3, -1, P.lantern(false));
        }
        for (int j = 0; j <= Math.min(L, W) / 2 + 1; j++) {
            for (int a = j - 1; a <= L - j; a++) {
                for (int b = j - 1; b <= W - j; b++) {
                    boolean ea = a == j - 1 || a == L - j, eb = b == j - 1 || b == W - j;
                    if (!ea && !eb) continue;
                    int f = ea && (!eb || L <= W) ? dir(a == j - 1 ? 1 : -1, 0) : dir(0, b == j - 1 ? 1 : -1);
                    boolean ridge = L - 2 * j + 1 <= 0 || W - 2 * j + 1 <= 0;
                    set(a, h + 1 + j, b, ridge ? "waxed_weathered_cut_copper" : g.copperStairs(j < 2 ? 0 : j < 4 ? 1 : 2, f, false));
                }
            }
        }
        for (int a = 1; a < L - 1; a++) for (int b = 1; b < W - 1; b++) set(a, h, b, "dark_oak_planks");
        set(1, h - 1, 1, P.lantern(true));
        set(L - 2, h - 1, 1, P.lantern(true));
        set(1, h - 1, W - 2, P.lantern(true));
        set(L - 2, h - 1, W - 2, P.lantern(true));
    }

    private void chandelier(int a, int h, int b) {
        set(a, h - 1, b, "waxed_cut_copper");
        for (int[] o : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            if (o[0] != 0 || o[1] != 0) set(a + o[0], h - 1, b + o[1], "dark_oak_fence");
            set(a + o[0], h - 2, b + o[1], P.lantern(true));
        }
    }

    String summary() {
        return built + ", key in the " + keyPlace;
    }
}
