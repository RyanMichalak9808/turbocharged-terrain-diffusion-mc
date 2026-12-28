package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/**
 * 3.19.0: fits out the keep after {@link KPalace} has built it. A stair (or a ladder in a narrow keep) leads from the second
 * hall to an attic treasury under the copper roof, and a ladder from there to the crown deck. Both hold chests, and so do the
 * halls and the upper wall galleries. Halls get heraldic banners, carpets, chandeliers and themed furniture (armory,
 * library, feast hall, treasury, one per wing). Everything reads the canvas first, so it only takes free cells and only
 * hangs on solid masonry.
 */
final class KDecor {
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    private static final String TREASURE = ",type=single]", GUARD = ",waterlogged=false,type=single]";

    final KGen g;
    final KCanvas c;
    final int F, cx, cz, S, G1, G2, G3, a1, a3, well, rh;
    /** Columns kept clear on the second hall's floor (stair, ladder and their approaches). */
    private final HashSet<Long> keep = new HashSet<>();
    private boolean attic;
    private int banners, chests;

    KDecor(KGen g) {
        this.g = g;
        this.c = g.c;
        F = g.F;
        cx = g.cx;
        cz = g.cz;
        S = g.S;
        G1 = g.G1;
        G2 = g.G2;
        G3 = g.G3;
        a1 = g.a1;
        a3 = g.a3;
        well = g.well;
        rh = Math.min(9, Math.max(5, S / 2 + 1));
    }

    void run() {
        attic = a3 - 1 - (well + 1.5) >= 2 && (hallStair() || (a3 - 8 > well ? hallLadder() : portalLadder()));
        if (attic) {
            atticRoom();
            crown();
        }
        for (int s = 0; s < 2; s++) {
            int base = s == 0 ? G1 : G2, a = s == 0 ? a1 : a3;
            hallChests(base, a, s == 0 ? 3 : 2);
            chandeliers(base, a);
            furnish(base, a, s);
            carpet(base, a);
            hallBanners(base, a);
        }
        mapRoom();
        guardRoom();
        galleries();
    }

    // ---- canvas queries ----

    private boolean free(int x, int y, int z) {
        String p = c.planned(x, y, z);
        return p == null ? c.naturalAir(x, y, z) : KWalk.bare(p).equals("air");
    }

    /** A planned full masonry block: something a banner, ladder or chest can stand against. */
    private boolean full(int x, int y, int z) {
        String p = c.planned(x, y, z);
        if (p == null) return false;
        String n = KWalk.bare(p);
        return n.endsWith("bricks") || n.endsWith("tiles") || n.endsWith("planks") || n.endsWith("cut_copper")
                || n.endsWith("deepslate") || n.equals("polished_tuff") || n.equals("tuff") || n.equals("polished_blackstone") || n.equals("smooth_basalt");
    }

    /** The direction away from a wall that is solid at y0..y1 beside this column, or -1. */
    private int wall(int x, int z, int y0, int y1) {
        for (int f = 0; f < 4; f++) {
            boolean ok = true;
            for (int y = y0; y <= y1 && ok; y++) ok = full(x - DX[f], y, z - DZ[f]);
            if (ok) return f;
        }
        return -1;
    }

    private static long col(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private boolean kept(int base, int x, int z) {
        return base == G2 && keep.contains(col(x, z));
    }

    /** The passages on the axes and the doorways of the wing partitions. */
    private static boolean traffic(int u, int v) {
        return Math.abs(u) <= 3 || Math.abs(v) <= 3 || Math.abs(Math.abs(u) - Math.abs(v)) <= 1;
    }

    private int toCentre(int u, int v) {
        return Math.abs(u) >= Math.abs(v) ? (u > 0 ? 3 : 1) : (v > 0 ? 0 : 2);
    }

    // ---- way up: second hall to attic ----

    /** Whether a quarter turn along the outer wall of a keep is long enough to climb one floor of height {@code s}. */
    static boolean stairFits(int a3, int s) {
        double r = a3 - 6;
        return r * 1.04 * (Math.PI / 2 - 2 * Math.atan2(4.5, r)) >= 1.2 * s;
    }

    /** A two-wide stair in half steps along the outer side of one wing, up through the ceiling of the second hall. */
    private boolean hallStair() {
        int lo = well + 3, hi = a3 - 5;
        if (hi - lo < 4 || !stairFits(a3, S)) return false;
        double p0 = Math.atan2(4.5, hi - 1), p1 = Math.PI / 2 - p0;
        for (int u = 4; u <= hi; u++) {
            for (int v = 4; v <= hi; v++) {
                double rho = KShape.oct(u, v);
                if (rho > hi + 0.01 || rho <= hi - 3) continue;
                double t = (Math.atan2(v, u) - p0) / (p1 - p0);
                if (t < -0.12 || t > 1.02) continue;
                int x = cx + u, z = cz + v;
                keep.add(col(x, z));
                boolean band = rho > hi - 2;
                if (t < 0) {
                    for (int h = 1; h <= 3; h++) c.air(x, F + G2 + h, z);
                    continue;
                }
                int half = Math.min(2 * S, 1 + (int) Math.floor(t * 2 * S));
                if (!band) {
                    // the inner edge: a balustrade round the opening in the attic floor
                    if (half >= 2 * (S - 4) && half < 2 * S - 2) c.set(x, F + G3 + 1, z, "polished_blackstone_brick_wall");
                    continue;
                }
                int h = half / 2;
                for (int y = Math.max(0, h - 2) + 1; y <= h; y++) c.set(x, F + G2 + y, z, y == h && (half & 1) == 0 ? "polished_tuff" : "deepslate_bricks");
                if ((half & 1) == 1) c.set(x, F + G2 + h + 1, z, P.slab("tuff_bricks", false));
                int feet = h + 1 + (half & 1);
                for (int y = feet; y <= Math.max(feet + 2, Math.min(S, h + 4)); y++) c.air(x, F + G2 + y, z);
            }
        }
        return true;
    }

    /** Narrow keeps: a ladder on the inner wall, through the ceiling into the attic. */
    private boolean hallLadder() {
        int best = -1, bx = 0, bz = 0, bf = 0;
        for (int u = -a3; u <= a3; u++) {
            for (int v = -a3; v <= a3; v++) {
                double rho = KShape.oct(u, v);
                if (rho <= well + 1.5 || rho > a3 - 2 || Math.abs(u) <= 3 || Math.abs(v) <= 3) continue;
                int x = cx + u, z = cz + v;
                boolean ok = full(x, F + G2, z);
                for (int h = 1; h <= S - 2 && ok; h++) ok = free(x, F + G2 + h, z);
                if (!ok) continue;
                int f = wall(x, z, F + G2 + 1, F + G3);
                if (f < 0 || !free(x + DX[f], F + G2 + 1, z + DZ[f]) || !free(x + DX[f], F + G2 + 2, z + DZ[f])) continue;
                int score = 1 + (int) (g.h3(x, G2, z, 81) * 1000);
                if (score > best) {
                    best = score;
                    bx = x;
                    bz = z;
                    bf = f;
                }
            }
        }
        if (best < 0) return false;
        for (int h = 1; h <= S; h++) c.set(bx, F + G2 + h, bz, "ladder[facing=" + P.DIRS[bf] + ",waterlogged=false]");
        for (int h = 1; h <= 2; h++) c.air(bx, F + G3 + h, bz);
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) keep.add(col(bx + a, bz + b));
        return true;
    }

    /** The smallest keeps have no hall beside the passages: a ladder on a pier inside the east portal, where the Sun Stair lands. */
    private boolean portalLadder() {
        int x = cx + a3 - 3;
        for (int h = 1; h < S; h++) c.set(x, F + G2 + h, cz + 4, h % 6 == 5 ? "chiseled_tuff_bricks" : "polished_tuff");
        if (!full(x, F + G3, cz + 4)) c.set(x, F + G3, cz + 4, "polished_tuff");
        for (int h = 1; h <= S; h++) c.set(x, F + G2 + h, cz + 3, "ladder[facing=north,waterlogged=false]");
        for (int h = 1; h <= 2; h++) c.air(x, F + G3 + h, cz + 3);
        for (int a = -1; a <= 1; a++) for (int d = 1; d <= 4; d++) keep.add(col(x + a, cz + d));
        return true;
    }

    // ---- attic treasury and crown deck ----

    private void atticRoom() {
        int y = F + G3 + 1;
        for (int u = -a3; u <= a3; u++) {
            for (int v = -a3; v <= a3; v++) {
                double rho = KShape.oct(u, v);
                int x = cx + u, z = cz + v;
                if (rho <= well + 0.5 || rho > a3 - 1 || !free(x, y, z) || !full(x, y - 1, z)) continue;
                if (rho <= well + 1.5) c.set(x, y, z, "polished_blackstone_brick_wall");
                else if (keep.contains(col(x, z))) continue;
                else if (rho > well + 2.5 && rho <= well + 3.5 && a3 - well > 8) c.set(x, y, z, "red_carpet");
            }
        }
        for (int k = 0; k < 8; k++) {
            int[] p = at(22.5 + 45 * k, well + 2.6);
            if (free(p[0], F + G3 + rh - 1, p[1])) c.set(p[0], F + G3 + rh - 1, p[1], P.lantern(true));
        }
        boolean key = g.keyPlace != null;
        // chests with a backdrop of treasure under the slope of the roof, clear of the stair (0-90 degrees), the ladder (180), the corner turrets and the chimneys
        for (double deg : new double[]{103, 167, 257, 283, 347}) {
            int[] p = at(deg, a3 - 3);
            int f = toCentre(p[0] - cx, p[1] - cz);
            if (!free(p[0], y, p[1]) || !free(p[0], y + 1, p[1]) || keep.contains(col(p[0], p[1]))) continue;
            chest(p[0], y, p[1], f, key ? TREASURE : TREASURE + "#key");
            key = true;
            for (int side = -1; side <= 1; side += 2) {
                int x = p[0] + DX[(f + 1) & 3] * side, z = p[1] + DZ[(f + 1) & 3] * side;
                if (!free(x, y, z) || !full(x, y - 1, z)) continue;
                boolean tall = free(x, y + 1, z) && g.h3(x, y, z, 82) < 0.5;
                c.set(x, y, z, tall ? "chiseled_polished_blackstone" : "decorated_pot[facing=" + P.DIRS[f] + "]");
                if (tall) c.set(x, y + 1, z, "candle[candles=3,lit=true]");
            }
        }
        for (int k = 0; k < 24; k++) {
            int[] p = at(k * 15 + 7, a3 - 4);
            int u = p[0] - cx, v = p[1] - cz;
            if (Math.abs(u) <= 2 || Math.abs(v) <= 2 || keep.contains(col(p[0], p[1]))) continue;
            if (KShape.oct(u, v) < well + 3.6) continue;
            piece(3, p[0], y, p[1], toCentre(u, v), 83);
        }
    }

    private void crown() {
        int deck = F + G3 + rh, ar = a3 + 1 - rh;
        // a ladder on a post on the west side, through the deck
        int rc = Math.max(well + 3, (well + ar) / 2);
        if (rc > ar - 1) rc = ar - 1;
        if (rc <= well + 1.5) return;
        int px = cx - rc;
        for (int y = F + G3 + 1; y < deck; y++) c.set(px, y, cz, y % 3 == 0 ? "chiseled_tuff_bricks" : "polished_tuff");
        c.set(px, deck, cz, "waxed_weathered_cut_copper");
        for (int y = F + G3 + 1; y <= deck; y++) c.set(px, y, cz + 1, "ladder[facing=south,waterlogged=false]");
        for (int y = 1; y <= 2; y++) c.air(px, deck + y, cz + 1);
        for (int y = F + G3 + 1; y <= F + G3 + 2; y++) c.air(px, y, cz + 2);
        for (double deg : new double[]{60, 300}) {
            int[] p = at(deg, (well + 1.5 + ar) / 2);
            int f = toCentre(p[0] - cx, p[1] - cz);
            String floor = c.planned(p[0], deck, p[1]);
            if (floor == null || !free(p[0], deck + 1, p[1])) continue;
            c.set(p[0], deck, p[1], "waxed_weathered_cut_copper");
            chest(p[0], deck + 1, p[1], f, TREASURE);
        }
        // standards on the parapet
        for (int u = -ar - 1; u <= ar + 1; u++) {
            for (int v = -ar - 1; v <= ar + 1; v++) {
                double rho = KShape.oct(u, v);
                if (rho > ar || rho <= ar - 1) continue;
                int t = Math.abs(u) > Math.abs(v) ? v : u;
                if (Math.abs(t) != 3) continue;
                int x = cx + u, z = cz + v;
                String p = c.planned(x, deck + 1, z);
                if (p == null || !p.endsWith("_wall") || !free(x, deck + 2, z) || !free(x, deck + 3, z)) continue;
                int out = (toCentre(u, v) + 2) & 3;  // facing away from the centre
                c.set(x, deck + 2, z, "orange_banner[rotation=" + new int[]{8, 12, 0, 4}[out] + "]");
                banners++;
            }
        }
    }

    /** Column at an angle (degrees) and octagon distance from the centre. */
    private int[] at(double deg, double rho) {
        double th = Math.toRadians(deg), ca = Math.cos(th), sa = Math.sin(th), k = rho / KShape.oct(ca, sa);
        return new int[]{cx + (int) Math.round(ca * k), cz + (int) Math.round(sa * k)};
    }

    // ---- halls ----

    private void chest(int x, int y, int z, int f, String kind) {
        c.set(x, y, z, "chest[facing=" + P.DIRS[f & 3] + kind);
        chests++;
    }

    /** Extra treasury chests against the walls of a hall, spread out. */
    private void hallChests(int base, int a, int n) {
        int y = F + base + 1;
        List<int[]> spots = new ArrayList<>();
        for (int u = -a; u <= a; u++) {
            for (int v = -a; v <= a; v++) {
                double rho = KShape.oct(u, v);
                int x = cx + u, z = cz + v;
                if (rho <= well + 1.7 || rho > a - 3 || traffic(u, v) || kept(base, x, z)) continue;
                if (!full(x, y - 1, z) || !free(x, y, z) || !free(x, y + 1, z)) continue;
                int f = wall(x, z, y, y);
                if (f < 0 || !free(x + DX[f], y, z + DZ[f]) || !full(x + DX[f], y - 1, z + DZ[f])) continue;
                spots.add(new int[]{x, z, f, (int) (g.h3(x, base, z, 84) * 1e6)});
            }
        }
        spots.sort(Comparator.comparingInt(s -> s[3]));
        List<int[]> got = new ArrayList<>();
        for (int[] s : spots) {
            if (got.size() >= n) break;
            boolean far = true;
            for (int[] o : got) far &= Math.hypot(o[0] - s[0], o[1] - s[1]) >= Math.max(8, a * 0.7);
            if (!far) continue;
            got.add(s);
            chest(s[0], y, s[1], s[2], TREASURE);
        }
    }

    private void chandeliers(int base, int a) {
        int lo = well + 3, hi = a - 5;
        if (hi - lo < 3) return;
        int top = F + base + S - 2;
        for (int k = 0; k < 8; k++) {
            int[] p = at(22.5 + 45 * k, (lo + hi + 1) / 2.0);
            int x = p[0], z = p[1];
            if (kept(base, x, z) || !free(x, top, z) || !free(x, top - 1, z) || !free(x, top - 2, z)) continue;
            c.set(x, top, z, P.chain('y'));
            c.set(x, top - 1, z, P.chain('y'));
            c.set(x, top - 2, z, "waxed_cut_copper");
            c.set(x, top - 3, z, P.lantern(true));
            for (int f = 0; f < 4; f++) {
                int ax = x + DX[f], az = z + DZ[f];
                if (!free(ax, top - 2, az) || !free(ax, top - 3, az) || kept(base, ax, az)) continue;
                c.set(ax, top - 2, az, "dark_oak_fence");
                c.set(ax, top - 3, az, P.lantern(true));
            }
        }
    }

    /** Furniture along both walls of a hall that is wide enough to keep a clear way between them. */
    private void furnish(int base, int a, int s) {
        int lo = well + 3, hi = a - 5, y = F + base + 1;
        if (hi - lo < 4) return;
        for (int u = -hi; u <= hi; u++) {
            for (int v = -hi; v <= hi; v++) {
                double rho = KShape.oct(u, v);
                int x = cx + u, z = cz + v;
                if (rho <= lo || rho > hi || rho > lo + 1 && rho <= hi - 1) continue;
                if (traffic(u, v) || kept(base, x, z) || !full(x, y - 1, z)) continue;
                int f = wall(x, z, y, y + 1);
                if (f < 0 || (Math.abs(f % 2 == 0 ? u : v) & 1) != 0) continue;
                int wing = Math.abs(u) > Math.abs(v) ? (u > 0 ? 0 : 2) : (v > 0 ? 1 : 3);
                if (s == 1 && wing >= 2) continue; // the map room and the royal guard
                piece(s == 1 && wing == 1 ? 1 : (wing + 2 * s) & 3, x, y, z, f, 85);
            }
        }
    }

    /** One piece of furniture for a theme: 0 armory, 1 library, 2 feast hall, 3 treasury. Needs three free blocks. */
    private void piece(int theme, int x, int y, int z, int f, int salt) {
        for (int h = 0; h < 3; h++) if (!free(x, y + h, z)) return;
        String d = "[facing=" + P.DIRS[f] + "]";
        String[][] t = switch (theme) {
            case 0 -> new String[][]{{"anvil" + d}, {"smithing_table", "candle[candles=2,lit=true]"}, {"grindstone[face=floor,facing=" + P.DIRS[f] + "]"},
                    {"chiseled_polished_blackstone", "waxed_exposed_copper_golem_statue" + d}, {"blast_furnace[facing=" + P.DIRS[f] + ",lit=true]"}};
            case 1 -> new String[][]{{"bookshelf", KHistory.shelf(f), "bookshelf"}, {"bookshelf", "bookshelf", "candle[candles=4,lit=true]"},
                    {"bookshelf", "bookshelf", "bookshelf"}, {"lectern" + d}, {"crafting_table", "candle[candles=1,lit=true]"}};
            case 2 -> new String[][]{{"dark_oak_fence", "red_carpet"}, {"smoker[facing=" + P.DIRS[f] + ",lit=true]"}, {"crafting_table", "cake"},
                    {"barrel[facing=up,open=false]"}, {"dark_oak_planks", "candle[candles=3,lit=true]"}};
            default -> new String[][]{{"decorated_pot" + d}, {"chiseled_polished_blackstone", "amethyst_cluster[facing=up]"}, {"gilded_blackstone", "soul_lantern[hanging=false]"},
                    {"chiseled_polished_blackstone", "decorated_pot" + d}, {"polished_blackstone", "waxed_weathered_copper_golem_statue" + d}};
        };
        String[] p = t[Math.min(t.length - 1, (int) (g.h3(x, y, z, salt) * t.length))];
        for (int h = 0; h < p.length; h++) c.set(x, y + h, z, p[h]);
    }

    private void carpet(int base, int a) {
        int lo = well + 3, hi = a - 5, y = F + base + 1;
        if (hi - lo < 3) return;
        double mid = Math.floor((lo + hi + 1) / 2.0);
        for (int u = -hi; u <= hi; u++) {
            for (int v = -hi; v <= hi; v++) {
                double rho = KShape.oct(u, v);
                if (rho <= mid - 0.5 || rho > mid + 0.5) continue;
                int x = cx + u, z = cz + v;
                if (!kept(base, x, z) && free(x, y, z) && full(x, y - 1, z)) c.set(x, y, z, "red_carpet");
            }
        }
    }

    /** Wall banners: two rows in the hall, one row round the atrium and one on the outer face, only on solid wall two blocks high. */
    private void hallBanners(int base, int a) {
        for (int u = -a - 2; u <= a + 2; u++) {
            for (int v = -a - 2; v <= a + 2; v++) {
                double rho = KShape.oct(u, v);
                boolean outer = rho > a && rho <= a + 1.5, atrium = rho > well - 1 && rho <= well + 0.5, hall = rho > well + 3 && rho <= a - 3;
                if (!outer && !atrium && !hall) continue;
                int x = cx + u, z = cz + v;
                int[] rows = hall ? new int[]{5, S - 3} : new int[]{S - 3};
                for (int hl : rows) {
                    int y = F + base + hl;
                    if (!free(x, y, z) || !free(x, y - 1, z)) continue;
                    int f = wall(x, z, y - 1, y);
                    if (f < 0) continue;
                    int t = Math.abs(f % 2 == 0 ? u : v);
                    if (t % 4 != 3 || kept(base, x, z)) continue;
                    String colour = outer ? "black" : atrium ? "orange" : ((t >> 2) & 1) == 0 ? "red" : "black";
                    banner(x, y, z, f, colour);
                }
            }
        }
    }

    private void banner(int x, int y, int z, int f, String colour) {
        c.set(x, y, z, colour + "_wall_banner[facing=" + P.DIRS[f] + "]");
        banners++;
    }

    // ---- the map room and the royal guard's barracks, both on the second floor ----

    /** Places a block in a wing at t across and d out from the middle, if the cell is free and off the stair. */
    private void room(int wing, int t, int h, int d, String m) {
        int x = cx + (wing == 3 ? t : -d), z = cz + (wing == 3 ? -d : t);
        if (KShape.oct(t, d) > a3 - 5 || kept(G2, x, z) || !free(x, F + G2 + 1 + h, z)) {
            String have = c.planned(x, F + G2 + 1 + h, z);
            if (have == null || !have.endsWith("carpet")) return;
        }
        c.set(x, F + G2 + 1 + h, z, m);
    }

    /** Where the map of the kingdom hangs: x of the wall's face, y of its middle, z of its middle; the wall is three wide along z. */
    static int[] mapWall(KGen g) {
        return new int[]{g.cx + 8, g.F + g.G2 + 3, g.cz - g.well - 6};
    }

    private boolean mapFits() {
        return KShape.oct(8, well + 7) <= a3 - 5;
    }

    /** The kingdom in miniature on a table, its map on a wall (hung by {@link KDeeds} when somebody first comes in), charts and books. */
    private void mapRoom() {
        int m = well + 6, back = a3 - 5;
        // the miniature stands against the outer wall, out of the way between the wings and the doors
        for (int d = back - 2; d <= back; d++) for (int t = -9; t <= -5; t++) {
            int a = t + 7, b = d - back + 1;
            boolean rim = Math.abs(a) == 2 || Math.abs(b) == 1;
            room(3, t, 0, d, rim ? "dark_oak_planks" : "stripped_dark_oak_log[axis=y]");
            room(3, t, 1, d, a == 0 && b == 0 ? "waxed_copper_block" : a == 1 && b == 0 ? "potted_dark_oak_sapling" : a == -1 && b == 0 ? "gray_carpet"
                    : a == 0 && b == -1 ? "polished_blackstone_button[face=floor,facing=south,powered=false]" : "deepslate_brick_wall");
        }
        if (mapFits()) for (int d = m - 1; d <= m + 1; d++) for (int h = 0; h < 5; h++) room(3, 9, h, d, h == 0 || h == 4 ? "dark_oak_planks" : "white_wool");
        for (int s = -1; s <= 1; s += 2) {
            if (s < 0) room(3, -4, 0, back, "lectern[facing=south,has_book=true]#history:map");
            else {
                room(3, 5, 0, back, "crafting_table");
                room(3, 6, 0, back, "lectern[facing=south,has_book=false]");
                room(3, 7, 0, back, KHistory.shelf(2));
                room(3, 7, 1, back, "candle[candles=3,lit=true]");
            }
            room(3, 5 * s, 0, well + 4, KHistory.shelf(0));
            room(3, 5 * s, 1, well + 4, "lantern[hanging=false]");
            for (int h = S - 2; h >= 4; h--) room(3, 7 * s, h, m - (s > 0 ? 3 : 0), h == 4 ? "lantern[hanging=true]" : "iron_chain[axis=y]");
        }
    }

    /** Bunks, chests and racks for the royal guard; nobody has moved in yet. */
    private void guardRoom() {
        for (int s = -1; s <= 1; s += 2) for (int t = 5; t <= 14; t += 3) for (int k = 0; k < 2; k++) {
            int d = k == 0 ? well + 5 : a3 - 7;
            if (k == 1 && d < well + 9 || KShape.oct(t + 1, d + 1) > a3 - 5 || KShape.oct(t, d) <= well + 3.5 || Math.abs(t - d) <= 2) continue;
            int x = cx - d, z = cz + t * s;
            if (!free(x, F + G2 + 1, z) || !free(x - 1, F + G2 + 1, z) || kept(G2, x, z) || kept(G2, x - 1, z) || !full(x, F + G2, z) || !full(x - 1, F + G2, z)) continue;
            c.set(x, F + G2 + 1, z, "red_bed[facing=west,part=foot,occupied=false]");
            c.set(x - 1, F + G2 + 1, z, "red_bed[facing=west,part=head,occupied=false]");
            room(2, (t + 1) * s, 0, d + 1, t % 2 == 0 ? "barrel[facing=up,open=false]" : "chiseled_polished_blackstone");
            room(2, (t + 1) * s, 1, d + 1, t % 2 == 0 ? "candle[candles=2,lit=true]" : "lantern[hanging=false]");
        }
        // weapon racks on every free stretch of wall
        for (int d = well + 4; d <= a3 - 5; d++) for (int t = -d; t <= d; t++) {
            if (Math.abs(t) < 5 || (t & 1) == 0) continue;
            int x = cx - d, z = cz + t, y = F + G2 + 3;
            if (!free(x, y, z) || kept(G2, x, z)) continue;
            int f = wall(x, z, y, y);
            if (f >= 0) c.set(x, y, z, "dark_oak_shelf[facing=" + P.DIRS[f] + "]#rack:" + (t % 3 == 0 ? "golden_helmet,iron_sword,shield" : t % 3 == 1 ? "iron_axe,shield,iron_axe" : "crossbow,iron_sword,spectral_arrow"));
        }
    }

    // ---- wall galleries ----

    /** The two upper galleries of the ring wall: guard chests against the back wall and a row of guard banners. */
    private void galleries() {
        double rBack = g.wallIn + g.wallT - 3;
        for (int lv : new int[]{G1, G2}) {
            int y = F + lv + 1;
            for (int u = (int) -rBack; u <= rBack; u++) {
                for (int v = (int) -rBack; v <= rBack; v++) {
                    double r = Math.hypot(u, v);
                    if (r < rBack - 1.5 || r >= rBack || KWall.alpha(u, v) < 7) continue;
                    int x = cx + u, z = cz + v, by = y + 5;
                    if (((int) Math.floor((Math.atan2(v, u) + Math.PI) * rBack)) % 6 != 0) continue;
                    if (!free(x, by, z) || !free(x, by - 1, z)) continue;
                    int f = wall(x, z, by - 1, by);
                    if (f >= 0) banner(x, by, z, f, "gray");
                }
            }
            for (int q = 0; q < 4; q++) {
                for (int sgn = -1; sgn <= 1; sgn += 2) {
                    if (lv == G1 && (q & 1) == (sgn > 0 ? 0 : 1)) continue;
                    double th = Math.toRadians(q * 90 + sgn * 13);
                    int tx = cx + (int) Math.round(Math.cos(th) * (rBack - 1)), tz = cz + (int) Math.round(Math.sin(th) * (rBack - 1));
                    double best = 99;
                    int[] at = null;
                    for (int a = -4; a <= 4; a++) {
                        for (int b = -4; b <= 4; b++) {
                            int x = tx + a, z = tz + b;
                            double dist = Math.hypot(a, b);
                            if (dist >= best || Math.hypot(x - cx, z - cz) >= rBack || !full(x, y - 1, z) || !free(x, y, z) || !free(x, y + 1, z)) continue;
                            int f = wall(x, z, y, y);
                            if (f < 0 || !free(x + DX[f], y, z + DZ[f])) continue;
                            best = dist;
                            at = new int[]{x, z, f};
                        }
                    }
                    if (at != null) chest(at[0], y, at[1], at[2], GUARD);
                }
            }
        }
    }

    String summary() {
        return "attic " + (attic ? a3 - 8 > well ? keep.size() > 9 ? "by stair" : "by ladder" : "by portal ladder" : "none") + ", " + chests + " new chests, " + banners + " banners";
    }
}
