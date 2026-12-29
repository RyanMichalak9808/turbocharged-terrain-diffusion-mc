package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * 3.26.5: the rooms of a wide keep. Every storey has a square corridor round the atrium, the four passages to the bridges and
 * eight rooms between them; a mezzanine halves the high storeys, so there are five floors of rooms and one more under the
 * roof. One of the eight places is a winding stair through all of them. The garrison, its armory and stores are at the
 * bottom, the halls and the household in the middle and the crown's own chambers at the top.
 *
 * Coordinates of a room: d = distance from the centre along its wing, t = distance from the axis of the wing, both positive.
 */
final class KRooms {
    /** Wing 0..3 = east, south, west, north; side 0/1 = toward the negative or the positive of the other axis. */
    private static final int[] DU = {1, 0, -1, 0}, DV = {0, 1, 0, -1};
    private static final int[] FACE_OUT = {1, 2, 3, 0};
    /** Where the door of every room is: this far beside the axis of the wing. */
    private static final int DOOR = 8;

    final KGen g;
    final KCanvas c;
    final int F, cx, cz, S, G1, G2, G3, a1, a3, well, rh, W, D0, M;
    /** Whether the first and the second storey are wide enough for rooms. */
    final boolean lower, upper;
    int rooms, beds, stocks;
    boolean keyPlaced;

    KRooms(KGen g) {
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
        W = well + 7;
        D0 = W + 1;
        M = (S - 1) / 2;
        upper = !g.pillarMode && fits(a3);
        lower = upper && fits(a1);
    }

    static boolean wide(KGen g, int a) {
        return !g.pillarMode && KShape.oct(g.well + 14, 11) <= a - 5 && KShape.oct(g.well + 14, 11) <= g.a3 - 5;
    }

    /** The smallest keep that has room for the stair and rooms beside it. */
    static int least(int well) {
        return (int) Math.ceil(KShape.oct(well + 14, 11)) + 5;
    }

    private boolean fits(int a) {
        return wide(g, a);
    }

    // ---- themes ----

    private static final String[] LOW = {"garrison", "", "armory", "garrison", "stores", "mess", "arsenal", "captain"};
    private static final String[] LOW_MEZZ = {"servants", "", "kitchen", "servants", "feast", "pantry", "bath", "laundry"};
    private static final String[] HIGH = {"council", "", "library", "chapel", "treasury", "music", "alchemy", "scribes"};
    private static final String[] HIGH_MEZZ = {"guest", "", "royalguard", "guest", "wardrobe", "study", "guest", "gallery"};
    private static final String[] HIGH_ONLY = {"garrison", "", "armory", "council", "library", "kitchen", "stores", "feast"};
    private static final String[] ATTIC = {"queen", "", "children", "royalbath", "sitting", "treasure", "dining", "king"};

    void run() {
        if (lower) storey(G1, a1);
        storey(G2, a3);
        attic();
        fillStrip(G2, a3 - 5);
        if (lower) fillStrip(G1, a1 - 5);
        stair();
        if (lower) {
            floor(G1, a1 - 5, 0, M - 1, LOW);
            floor(G1, a1 - 5, M, S - 2 - M, LOW_MEZZ);
        }
        floor(G2, a3 - 5, 0, M - 1, lower ? HIGH : HIGH_ONLY);
        floor(G2, a3 - 5, M, S - 2 - M, HIGH_MEZZ);
        floor(G3, a3 - 3, 0, rh - 1, ATTIC);
        corridors(G2, a3, true);
        if (lower) corridors(G1, a1, true);
        corridors(G3, a3, false);
    }

    // ---- the shell ----

    private void put(int u, int h, int v, String m) {
        c.set(cx + u, F + h, cz + v, m);
    }

    private boolean free(int u, int h, int v) {
        if (!c.solid(cx + u, F + h, cz + v)) return true;
        String p = c.planned(cx + u, F + h, cz + v);
        return p != null && p.endsWith("_carpet");
    }

    private static boolean onWest(int u, int v) {
        return u < 0 && Math.abs(v) <= 3;
    }

    private String wallStone(int h, int u, int v) {
        return h <= 1 ? "polished_blackstone_bricks" : Math.floorMod(u + v, 5) == 0 ? "polished_tuff" : g.masonry(G1 + h, cx + u, cz + v);
    }

    /** Walls, mezzanine and windows of one storey. */
    private void storey(int base, int a) {
        int lim = a - 5;
        for (int u = -a; u <= a; u++) for (int v = -a; v <= a; v++) {
            double rho = KShape.oct(u, v);
            int cheb = Math.max(Math.abs(u), Math.abs(v)), mn = Math.min(Math.abs(u), Math.abs(v));
            if (rho <= well + 0.5) continue;
            if (rho <= well + 3) {
                // the openings to the atrium get a floor and a rail at the mezzanine
                if (free(u, base + M, v)) {
                    put(u, base + M, v, "polished_tuff");
                    if (rho <= well + 1.7 && free(u, base + M + 1, v)) put(u, base + M + 1, v, "iron_bars");
                }
                continue;
            }
            if (rho > lim) {
                if (mn <= 5) continue;
                double in = a - rho;
                if (in < 3) continue;
                for (int hl = 1; hl < S - 1; hl++) {
                    if (hl == M) put(u, base + hl, v, "polished_tuff");
                    else if (in >= 4 && free(u, base + hl, v)) put(u, base + hl, v, hl % 4 == 1 ? "yellow_stained_glass" : "glass");
                }
                continue;
            }
            if (cheb < W) {
                if (onWest(u, v)) continue;
                put(u, base + M, v, ((u + v) & 1) == 0 ? "dark_oak_planks" : "spruce_planks");
                if (cheb == W - 1 && mn <= 3 || u < 0 && Math.abs(v) == 4 && Math.abs(u) == cheb) put(u, base + M + 1, v, "polished_blackstone_brick_wall");
            } else if (mn > 3) {
                boolean wall = cheb == W || mn == 4 || cheb == mn;
                for (int hl = 1; hl < S - 1; hl++) {
                    if (wall) put(u, base + hl, v, hl == M ? "chiseled_tuff_bricks" : wallStone(hl > M ? hl - M : hl, u, v));
                    else if (hl == M) put(u, base + hl, v, ((u + v) & 1) == 0 ? "spruce_planks" : "dark_oak_planks");
                    else c.air(cx + u, F + base + hl, cz + v);
                }
            }
        }
        rail(base);
    }

    /** Closes the edge of the atrium wherever the Sun Stair does not land. */
    private void rail(int base) {
        for (int u = -well - 2; u <= well + 2; u++) for (int v = -well - 2; v <= well + 2; v++) {
            double rho = KShape.oct(u, v);
            if (rho <= well + 0.5 || rho > well + 1.7 || u > 0 && Math.abs(v) <= 3) continue;
            if (free(u, base + 1, v)) put(u, base + 1, v, "polished_blackstone_brick_wall");
            if (free(u, base + 2, v)) put(u, base + 2, v, "iron_bars");
        }
    }

    /** The edge of a keep without rooms gets the same rail. */
    static void rails(KGen g) {
        KRooms r = new KRooms(g);
        r.rail(g.G1);
        r.rail(g.G2);
    }

    /** The passage ends at a wall in the middle of the keep, and on it hangs the map of the whole kingdom. */
    static void mapWall(KGen g) {
        KCanvas c = g.c;
        int[] at = KDecor.mapWall(g);
        for (int v = -4; v <= 4; v++) for (int h = 1; h <= g.S - 2; h++) for (int u = -g.well - 3; u <= -g.well - 1; u++) {
            if (KShape.oct(u, v) <= g.well + 0.5 || KShape.oct(u, v) > g.well + 3) continue;
            boolean face = u == -g.well - 3 && Math.abs(v) <= 3 && h <= 7;
            boolean frame = Math.abs(v) == 3 || h == 1 || h == 7;
            c.set(g.cx + u, g.F + g.G1 + h, g.cz + v, !face ? h % 5 == 0 ? "polished_tuff" : "polished_blackstone_bricks" : frame ? h == 1 ? "polished_blackstone" : "gilded_blackstone" : h == 4 && v == 0 ? "white_wool" : "smooth_quartz");
        }
        int x = at[0], y = g.F + g.G1;
        for (int s = -1; s <= 1; s += 2) {
            c.set(x, y + 1, g.cz + 3 * s, "chiseled_polished_blackstone");
            c.set(x, y + 2, g.cz + 3 * s, P.lantern(false));
        }
        c.set(x, y + 1, g.cz, "lectern[facing=west,has_book=true]#history:map");
    }

    /** The rooms under the roof: walls up to the slope, the passages stay open to the crown ladder and the throne hall. */
    private void attic() {
        int lim = a3 - 2, o = KPalace.chimney(g);
        for (int u = -lim; u <= lim; u++) for (int v = -lim; v <= lim; v++) {
            double rho = KShape.oct(u, v);
            if (rho <= well + 0.5 || rho > a3 - 1) continue;
            int cheb = Math.max(Math.abs(u), Math.abs(v)), mn = Math.min(Math.abs(u), Math.abs(v));
            if (rho <= well + 1.5) {
                if (free(u, G3 + 1, v)) put(u, G3 + 1, v, "polished_blackstone_brick_wall");
                continue;
            }
            int axis = axis(G3, v < 0 && -v == cheb ? 3 : 0);
            boolean stack = Math.abs(Math.abs(u) - o) <= 1 && Math.abs(Math.abs(v) - o) <= 1;
            boolean wall = cheb == W && mn >= axis || mn == axis && cheb >= W || cheb == mn && cheb >= W || rho > a3 - 3 && mn >= axis;
            for (int hl = 1; hl < rh; hl++) {
                if (!free(u, G3 + hl, v) || !wall && !stack) continue;
                put(u, G3 + hl, v, stack ? "deepslate_bricks" : rho > a3 - 3 ? "dark_oak_planks" : wallStone(hl, u, v));
            }
        }
    }

    /** Distance from the axis of a wing to the wall of its rooms; the throne hall under the roof is wider than the passages. */
    private int axis(int base, int wing) {
        return base == G3 && wing == 3 ? Math.max(5, Math.min(8, (int) Math.round(0.4 * a3))) + 1 : 4;
    }

    // ---- the winding stair ----

    private int su(int i) {
        return D0 + i;
    }

    /** A shaft in the east wing, seven by seven, whose stair goes round once from every floor to the next. */
    private void stair() {
        int from = lower ? G1 : G2, top = G3 + rh - 2;
        for (int i = -1; i <= 7; i++) for (int j = -1; j <= 7; j++) {
            boolean core = i >= 2 && i <= 4 && j >= 2 && j <= 4, wall = i < 0 || j < 0 || i > 6 || j > 6;
            for (int h = from + 1; h <= top; h++) {
                if (h > G3 && !free(su(i), h, 5 + j) && !wall && !core) continue;
                if (wall || core) put(su(i), h, 5 + j, core ? h % 4 == 2 && (i == 3 || j == 3) && i != j ? "shroomlight" : "polished_blackstone_bricks" : h % 6 == 0 ? "polished_tuff" : g.masonry(h, i, j));
                else c.air(cx + su(i), F + h, cz + 5 + j);
            }
        }
        List<Integer> floors = new ArrayList<>();
        if (lower) {
            floors.add(G1);
            floors.add(G1 + M);
        }
        floors.add(G2);
        floors.add(G2 + M);
        floors.add(G3);
        for (int n = 0; n < floors.size(); n++) {
            int at = floors.get(n);
            boolean last = n == floors.size() - 1;
            for (int i = 0; i <= 6; i++) for (int j = 0; j <= 6; j++) if (i <= 1 || n == 0) {
                if (i >= 2 && i <= 4 && j >= 2 && j <= 4) continue;
                put(su(i), at, 5 + j, i <= 1 ? "polished_blackstone_bricks" : "deepslate_tiles");
            }
            for (int j = 3; j <= 4; j++) for (int h = 1; h <= 3; h++) if (h < 3 || j == 3) c.air(cx + W, F + at + h, cz + 5 + j);
            sign(0, 1, W - 1, 5 + 5, at + 2, FACE_OUT[0] + 2 & 3, n + 1 < floors.size() ? "Stair|" + (n == 0 ? "up" : "up and down") : "Stair|down");
            // a store in the corner behind the stair
            c.air(cx + su(0), F + at + 1, cz + 12);
            c.air(cx + su(0), F + at + 2, cz + 12);
            if (last) {
                for (int j = 5; j <= 6; j++) put(su(2), G3 + 1, 5 + j, "polished_blackstone_brick_wall");
                break;
            }
            int rise = floors.get(n + 1) - at, done = 0;
            for (int k = 0; k < 9; k++) {
                int leg = k / 3, e = k % 3;
                // steps spread evenly over the nine places of the three legs
                boolean step = (k + 1) * rise / 9 > done;
                if (step) done++;
                for (int w = 0; w <= 1; w++) {
                    int i = leg == 0 ? 2 + e : leg == 1 ? 5 + w : 4 - e, j = leg == 0 ? 5 + w : leg == 1 ? 4 - e : w;
                    int face = leg == 0 ? 1 : leg == 1 ? 0 : 3;
                    tread(i, j, at + done, step ? face : -1);
                }
                if (e == 2 && leg < 2) for (int a = 5; a <= 6; a++) for (int b = 0; b <= 1; b++) tread(a, leg == 0 ? 5 + b : b, at + done, -1);
            }
        }
    }

    private void tread(int i, int j, int h, int face) {
        put(su(i), h, 5 + j, face >= 0 ? P.stair("polished_blackstone_bricks", face, false) : "polished_blackstone_bricks");
        if (face < 0 || c.planned(cx + su(i), F + h - 1, cz + 5 + j) == null || free(su(i), h - 1, 5 + j)) put(su(i), h - 1, 5 + j, "deepslate_bricks");
    }

    /** Whether the store behind the shaft reaches round its far corner; if not, the strip there is solid. */
    private boolean round(int lim) {
        return KShape.oct(D0 + 8, 13) <= lim;
    }

    private void fillStrip(int base, int lim) {
        if (round(lim)) return;
        for (int d = D0 + 7; d <= lim; d++) for (int t = 5; t < d; t++) for (int h = 1; h < S - 1; h++) if (KShape.oct(d, t) <= lim) put(d, base + h, t, g.masonry(h, d, t));
    }

    // ---- a room ----

    /** One room while it is furnished: which cells it has, which are taken, and how far each is from the walls. */
    private final class Room {
        final int wing, side, base, lim, H, axis;
        final boolean behind;
        final HashSet<Integer> taken = new HashSet<>();

        Room(int wing, int side, int base, int lim, int H) {
            this.wing = wing;
            this.side = side;
            this.base = base;
            this.lim = lim;
            this.H = H;
            axis = axis(base >= G3 ? G3 : base, wing);
            behind = wing == 0 && side == 1;
            for (int d = D0; d <= D0 + 2; d++) for (int t = door() - 1; t <= door() + 1; t++) taken.add(d * 64 + t);
            if (behind) {
                // the way round the shaft of the stair
                for (int d = D0; d <= D0 + 8; d++) taken.add(d * 64 + 13);
                for (int t = 1; t <= 13; t++) taken.add((D0 + 8) * 64 + t);
            }
        }

        int door() {
            return behind ? 99 : Math.max(DOOR, axis + 2);
        }

        boolean cell(int d, int t) {
            if (d < D0 || t <= axis || t >= d || KShape.oct(d, t) > lim) return false;
            if (behind && (d <= D0 + 7 && t <= 12 || d >= D0 + 7 && !round(lim))) return false;
            return base < G3 || Math.abs(d - KPalace.chimney(g)) > 1 || Math.abs(t - KPalace.chimney(g)) > 1;
        }

        int u(int d, int t) {
            return DU[wing] * d + (DU[wing] == 0 ? side == 1 ? t : -t : 0);
        }

        int v(int d, int t) {
            return DV[wing] * d + (DV[wing] == 0 ? side == 1 ? t : -t : 0);
        }

        /** The world direction of +d, +t, -d, -t for n = 0..3. */
        int face(int n) {
            if ((n & 1) == 0) return n == 0 ? FACE_OUT[wing] : FACE_OUT[wing] + 2 & 3;
            boolean plus = (n == 1) == (side == 1);
            return DU[wing] != 0 ? plus ? 2 : 0 : plus ? 1 : 3;
        }

        int dist(int d, int t) {
            for (int r = 1; r < 9; r++) for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) if (!cell(d + a, t + b)) return r;
            return 9;
        }

        boolean open(int d, int t) {
            return cell(d, t) && !taken.contains(d * 64 + t) && free(u(d, t), base + 1, v(d, t)) && !free(u(d, t), base, v(d, t));
        }

        void set(int d, int t, int h, String m) {
            if (!cell(d, t) || h > H || !free(u(d, t), base + h, v(d, t))) return;
            put(u(d, t), base + h, v(d, t), m);
            taken.add(d * 64 + t);
        }

        double chance(int d, int t, int salt) {
            return g.h3(cx + u(d, t), base, cz + v(d, t), salt);
        }

        void being(int d, int t, String kind) {
            if (cell(d, t)) c.mob(cx + u(d, t), F + base + 1, cz + v(d, t), kind);
        }

        /** Someone who stands in the free middle of the room. */
        void somebody(String... kinds) {
            int n = 0;
            for (int d = D0 + 1; d <= lim && n < kinds.length; d++) for (int t = axis + 2; t < d && n < kinds.length; t += 3) {
                if (dist(d, t) < 2 || !cell(d, t) || !free(u(d, t), base + 1, v(d, t)) || chance(d, t, 301) > 0.3) continue;
                being(d, t, kinds[n++]);
                d++;
                break;
            }
        }
    }

    private static final int[] ND = {1, 0, -1, 0}, NT = {0, 1, 0, -1};

    /** Furnishes the eight rooms of one floor. h0 = its floor above the storey's, H = free height. */
    private void floor(int storey, int lim, int h0, int H, String[] themes) {
        for (int k = 0; k < 8; k++) {
            int wing = k >> 1, side = k & 1;
            Room r = new Room(wing, side, storey + h0, lim, H);
            String theme = r.behind ? storey == G3 ? "linen" : h0 == 0 ? "stores" : "linen" : themes[k];
            if (!r.behind) door(r, theme);
            carpet(r, theme);
            furnish(r, theme);
            light(r);
            rooms++;
        }
    }

    private void door(Room r, String theme) {
        int t = r.door();
        boolean broad = "council feast library chapel mess stores armory".contains(theme);
        for (int a = 0; a <= (broad ? 1 : 0); a++) for (int h = 1; h <= (broad ? 3 : 2); h++) c.air(cx + r.u(W, t + a), F + r.base + h, cz + r.v(W, t + a));
        if (!broad) for (int h = 1; h <= 2; h++) put(r.u(W, t), r.base + h, r.v(W, t), "dark_oak_door[facing=" + P.DIRS[r.face(0)] + ",half=" + (h == 1 ? "lower" : "upper") + ",hinge=left,open=false,powered=false]");
        String name = switch (theme) {
            case "garrison" -> "Guard|garrison";
            case "captain" -> "Captain of|the guard";
            case "royalguard" -> "Royal guard";
            case "royalbath" -> "Royal bath";
            case "treasure" -> "Privy|treasury";
            case "king" -> "The king's|chamber";
            case "queen" -> "The queen's|chamber";
            case "children" -> "The royal|children";
            case "servants" -> "Servants";
            case "guest" -> "Guest|chamber";
            case "council" -> "Council|chamber";
            case "stores" -> "Provisions";
            case "alchemy" -> "Alchemist";
            case "music" -> "Music room";
            case "mess" -> "Guards'|mess";
            case "feast" -> "Feast hall";
            default -> Character.toUpperCase(theme.charAt(0)) + theme.substring(1);
        };
        sign(r.wing, r.side, W - 1, t - 1, r.base + 2, r.face(2), name);
    }

    private void sign(int wing, int side, int d, int t, int h, int face, String text) {
        int u = DU[wing] * d + (DU[wing] == 0 ? side == 1 ? t : -t : 0), v = DV[wing] * d + (DV[wing] == 0 ? side == 1 ? t : -t : 0);
        if (free(u, h, v)) put(u, h, v, "dark_oak_wall_sign[facing=" + P.DIRS[face & 3] + ",waterlogged=false]#sign:" + text);
    }

    /** Lanterns under the ceiling every four blocks; where it is high they hang on chains. */
    private void light(Room r) {
        for (int d = D0; d <= r.lim; d++) for (int t = r.axis + 1; t < d; t++) {
            boolean spot = d % 4 == 2 && t % 4 == 3 || r.behind && (d == D0 && t == 14);
            if (!spot || !r.cell(d, t)) continue;
            int u = r.u(d, t), v = r.v(d, t), top = 0;
            while (top < r.H && free(u, r.base + top + 1, v)) top++;
            if (top < 3 || free(u, r.base + top + 1, v)) {
                // over a tall piece of furniture there is no lamp, but a candle fits on most
                continue;
            }
            int hang = Math.min(top, 5);
            for (int h = top; h > hang; h--) put(u, r.base + h, v, P.chain('y'));
            put(u, r.base + hang, v, P.lantern(true));
        }
    }

    private void carpet(Room r, String theme) {
        String[] col = switch (theme) {
            case "king" -> new String[]{"red", "yellow"};
            case "queen" -> new String[]{"purple", "white"};
            case "children" -> new String[]{"light_blue", "yellow"};
            case "guest" -> new String[]{"green", "white"};
            case "sitting", "dining", "council", "feast" -> new String[]{"red", "black"};
            case "royalguard" -> new String[]{"purple", "black"};
            case "music", "chapel" -> new String[]{"blue", "yellow"};
            case "library", "study", "scribes" -> new String[]{"brown", "red"};
            case "wardrobe", "gallery", "treasure", "treasury" -> new String[]{"red", "yellow"};
            case "captain" -> new String[]{"black", "red"};
            default -> null;
        };
        if (col == null) return;
        for (int d = D0; d <= r.lim; d++) for (int t = r.axis + 1; t < d; t++) {
            int q = r.cell(d, t) ? r.dist(d, t) : 0;
            if (q >= 3 && free(r.u(d, t), r.base + 1, r.v(d, t))) put(r.u(d, t), r.base + 1, r.v(d, t), col[q == 3 ? 1 : 0] + "_carpet");
        }
    }

    // ---- furniture ----

    /** Places along the walls, one after the other; each entry of the plan is taken in turn. */
    private void walls(Room r, String... plan) {
        List<int[]> spots = new ArrayList<>();
        for (int n = 0; n < 4; n++) for (int d = D0; d <= r.lim; d++) for (int t = r.axis + 1; t < d; t++) {
            // n is the way into the room; the cell behind is wall
            if (r.cell(d, t) && !r.cell(d - ND[n], t - NT[n]) && r.cell(d + ND[n], t + NT[n])) spots.add(new int[]{n, d, t});
        }
        int next = 0;
        for (int[] s : spots) {
            if (!r.open(s[1], s[2])) continue;
            if (!r.cell(s[1] + NT[s[0]], s[2] + ND[s[0]]) || !r.cell(s[1] - NT[s[0]], s[2] - ND[s[0]])) {
                // corners, and the steps of a slanting wall
                int q = (s[1] + s[2] >> 1) % 4;
                module(r, q == 0 ? "lamp" : q == 1 ? "decorated_pot[facing=~]" : q == 2 ? "candles" : "gap", s[0], s[1], s[2]);
                continue;
            }
            for (int tries = 0; tries < 3; tries++) if (module(r, plan[next % plan.length], s[0], s[1], s[2])) {
                next++;
                break;
            } else if (tries < 2 && plan.length > 1) next++;
        }
    }

    private boolean module(Room r, String kind, int n, int d, int t) {
        String f = P.DIRS[r.face(n)], back = P.DIRS[r.face(n + 2 & 3)];
        int d1 = d + ND[n], t1 = t + NT[n], sd = Math.abs(NT[n]), st = Math.abs(ND[n]);
        int colon = kind.indexOf(':');
        String arg = colon < 0 ? "" : kind.substring(colon + 1);
        // whatever is opened needs somewhere to stand in front of it
        if ((kind.startsWith("stock") || kind.startsWith("barrel") || kind.startsWith("loot")) && !free(r.u(d1, t1), r.base + 1, r.v(d1, t1))) return false;
        switch (colon < 0 ? kind : kind.substring(0, colon)) {
            case "bunk" -> {
                if (!r.open(d1, t1) || r.H < 4) return false;
                for (int h = 1; h <= 3; h += 2) {
                    r.set(d1, t1, h, arg + "_bed[facing=" + back + ",part=foot,occupied=false]");
                    r.set(d, t, h, arg + "_bed[facing=" + back + ",part=head,occupied=false]");
                }
                r.set(d1, t1, 2, "dark_oak_slab[type=top]");
                r.set(d, t, 2, "dark_oak_slab[type=top]");
                beds += 2;
            }
            case "bed" -> {
                if (!r.open(d1, t1)) return false;
                r.set(d1, t1, 1, arg + "_bed[facing=" + back + ",part=foot,occupied=false]");
                r.set(d, t, 1, arg + "_bed[facing=" + back + ",part=head,occupied=false]");
                beds++;
            }
            case "canopy" -> {
                // a bed for two between four posts under a cloth
                if (n >= 2) return false;
                for (int a = 0; a < 4; a++) for (int o = 0; o < 3; o++) if (!r.open(d + a * sd + o * ND[n], t + a * st + o * NT[n])) return false;
                for (int a = 0; a < 4; a++) for (int o = 0; o < 3; o++) {
                    int x = d + a * sd + o * ND[n], z = t + a * st + o * NT[n];
                    boolean post = (a == 0 || a == 3) && o != 1;
                    if (post) for (int h = 1; h <= 3; h++) r.set(x, z, h, "dark_oak_fence");
                    else if (o < 2 && a > 0 && a < 3) r.set(x, z, 1, arg + "_bed[facing=" + back + ",part=" + (o == 0 ? "head" : "foot") + ",occupied=false]");
                    if (r.H >= 4) r.set(x, z, 4, (a == 0 || a == 3 || o == 2 ? "yellow" : arg) + "_carpet");
                    r.set(x, z, 3, post ? "dark_oak_fence" : "dark_oak_slab[type=top]");
                }
                beds += 2;
            }
            case "stock" -> {
                // a double chest under its sign, with a sample of what is in it on the wall
                if (!r.open(d + sd, t + st) || !free(r.u(d1 + sd, t1 + st), r.base + 1, r.v(d1 + sd, t1 + st)) || r.cell(d + sd - ND[n], t + st - NT[n])) return false;
                String[] kinds = arg.split("/");
                String what = kinds[(int) (r.chance(d, t, 302) * kinds.length) % kinds.length];
                // the left half has the other one on its clockwise side
                boolean cw = r.face(st == 1 ? 1 : 0) == (r.face(n) + 1 & 3);
                r.set(d, t, 1, "chest[facing=" + f + ",type=" + (cw ? "left" : "right") + "]#stock:" + what);
                r.set(d + sd, t + st, 1, "chest[facing=" + f + ",type=" + (cw ? "right" : "left") + "]#stock:" + what);
                r.set(d, t, 2, "dark_oak_wall_sign[facing=" + f + ",waterlogged=false]#sign:" + KStock.label(what));
                r.set(d + sd, t + st, 2, "dark_oak_shelf[facing=" + f + "]#rack:" + KStock.sample(what));
                stocks += 2;
                r.taken.add(d1 * 64 + t1);
                r.taken.add((d1 + sd) * 64 + t1 + st);
            }
            case "barrels" -> {
                String[] kinds = arg.split("/");
                String what = kinds[(int) (r.chance(d, t, 303) * kinds.length) % kinds.length];
                for (int h = 1; h <= Math.min(3, r.H - 1); h++) r.set(d, t, h, "barrel[facing=" + f + ",open=false]#" + (h == 1 ? "stock:" + what : "plain"));
                stocks++;
                r.taken.add(d1 * 64 + t1);
            }
            case "rack" -> {
                r.set(d, t, 1, "dark_oak_planks");
                for (int h = 2; h <= 3; h++) r.set(d, t, h, "dark_oak_shelf[facing=" + f + "]#rack:" + (h == 2 ? arg : arg.contains("sword") ? "iron_helmet,shield,iron_helmet" : arg));
            }
            case "loot" -> {
                r.set(d, t, 1, "chest[facing=" + f + ",type=single]" + (arg.isEmpty() ? "" : "#" + arg));
                if (arg.equals("key")) keyPlaced = true;
                r.taken.add(d1 * 64 + t1);
            }
            case "stand" -> {
                r.set(d, t, 1, "polished_blackstone_slab[type=bottom]");
                r.being(d, t, "stand:" + arg + ":" + (r.face(n) + 2 & 3) * 90);
            }
            case "books" -> {
                boolean own = r.chance(d, t, 304) < 0.25;
                for (int h = 1; h <= Math.min(4, r.H - 1); h++) r.set(d, t, h, own && h == 2 ? KHistory.shelf(r.face(n)) : "bookshelf");
            }
            case "desk" -> {
                r.set(d, t, 1, "dark_oak_slab[type=top]");
                r.set(d, t, 2, r.chance(d, t, 305) < 0.5 ? "candle[candles=3,lit=true]" : "potted_azure_bluet");
                if (r.open(d1, t1)) r.set(d1, t1, 1, P.stair("dark_oak_planks", r.face(n), false));
            }
            case "lamp" -> {
                r.set(d, t, 1, "chiseled_polished_blackstone");
                r.set(d, t, 2, P.lantern(false));
            }
            case "candles" -> {
                r.set(d, t, 1, "dark_oak_planks");
                r.set(d, t, 2, "candle[candles=4,lit=true]");
            }
            case "gap" -> r.taken.add(d * 64 + t);
            case "plush" -> r.set(d, t, 1, P.stair("dark_oak_planks", r.face(n + 2 & 3), false));
            case "water" -> r.set(d, t, 1, "water_cauldron[level=3]");
            case "banner" -> {
                if (r.H < 3) return false;
                r.set(d, t, 3, arg + "_wall_banner[facing=" + f + "]");
            }
            // a block, or several on top of each other
            default -> {
                String[] pile = kind.split("\\+");
                for (int h = 0; h < pile.length; h++) r.set(d, t, h + 1, pile[h].replace("~", f));
            }
        }
        return true;
    }

    /** The middle of a room, a free way of two or more away from everything on the walls. */
    private interface Middle {
        void at(int d, int t, int edge);
    }

    private void middle(Room r, int away, Middle m) {
        for (int d = D0; d <= r.lim; d++) for (int t = r.axis + 1; t < d; t++) {
            if (!r.cell(d, t) || r.taken.contains(d * 64 + t)) continue;
            int q = r.dist(d, t);
            if (q >= away) m.at(d, t, q - away);
        }
    }

    /** Puts something in the middle, in place of the carpet there. */
    private void mid(Room r, int d, int t, int h, String m) {
        if (!r.cell(d, t)) return;
        int u = r.u(d, t), v = r.v(d, t);
        String have = c.planned(cx + u, F + r.base + h, cz + v);
        if (have != null && !have.equals("minecraft:air") && !have.endsWith("_carpet")) return;
        put(u, r.base + h, v, m);
        r.taken.add(d * 64 + t);
    }

    /** Long tables with benches on both sides, laid for a meal or for work. */
    private void tables(Room r, int away, String... top) {
        middle(r, away, (d, t, edge) -> {
            int row = Math.floorMod(t - r.axis - away, 5);
            if (row == 1) {
                mid(r, d, t, 1, "dark_oak_slab[type=top]");
                if (r.chance(d, t, 306) < 0.55) mid(r, d, t, 2, top[(int) (r.chance(d, t, 307) * top.length)]);
            } else if (row == 0 || row == 2) mid(r, d, t, 1, P.stair("spruce_planks", r.face(row == 0 ? 3 : 1), false));
        });
    }

    private void bunkRows(Room r, String colour) {
        // two beds head to head and a way of two between the rows
        middle(r, 5, (d, t, edge) -> {
            int row = Math.floorMod(t - r.axis - 5, 6);
            if (row != 0 || !r.cell(d, t + 3) || r.dist(d, t + 3) < 4 || (d & 1) == 1 && r.H < 4) return;
            for (int k = 0; k < 2; k++) {
                int foot = t + (k == 0 ? 0 : 3), head = t + (k == 0 ? 1 : 2);
                String f = P.DIRS[r.face(k == 0 ? 1 : 3)];
                for (int h = 1; h <= (r.H >= 4 ? 3 : 1); h += 2) {
                    mid(r, d, foot, h, colour + "_bed[facing=" + f + ",part=foot,occupied=false]");
                    mid(r, d, head, h, colour + "_bed[facing=" + f + ",part=head,occupied=false]");
                    beds++;
                }
                if (r.H >= 4) for (int q : new int[]{foot, head}) mid(r, d, q, 2, "dark_oak_slab[type=top]");
            }
        });
    }

    /** Crates, sacks and timber in square heaps with ways between them. */
    private void heaps(Room r, String... goods) {
        middle(r, 4, (d, t, edge) -> {
            int a = Math.floorMod(d - D0 - 3, 4), b = Math.floorMod(t - r.axis - 4, 4);
            if (a > 1 || b > 1) return;
            int heap = (d - D0 - 3 - a) * 31 + t - b;
            String what = goods[(int) (KShape.hash(heap, r.base, r.wing * 2 + r.side, 308) * goods.length)];
            int high = 1 + (int) (r.chance(d, t, 309) * 2.99);
            for (int h = 1; h <= Math.min(high, r.H - 1); h++) mid(r, d, t, h, what);
        });
    }

    private static final String SWORDS = "iron_sword,shield,iron_sword", BOWS = "bow,arrow,crossbow";

    private void furnish(Room r, String theme) {
        switch (theme) {
            case "garrison" -> {
                walls(r, "bunk:red", "bunk:red", "barrel[facing=~,open=false]#stock:kit+candle[candles=2,lit=true]", "bunk:red", "bunk:red", "rack:" + SWORDS);
                bunkRows(r, "red");
                r.somebody("villager:weaponsmith", "villager:none", "villager:none");
            }
            case "servants" -> {
                walls(r, "bunk:brown", "bunk:brown", "barrel[facing=~,open=false]+candle[candles=2,lit=true]", "bunk:gray", "crafting_table+potted_fern", "bunk:gray", "water");
                bunkRows(r, "brown");
                r.somebody("villager:none", "villager:none");
            }
            case "royalguard" -> {
                walls(r, "bunk:purple", "bunk:purple", "loot:loot/officer", "bunk:purple", "stand:golden", "rack:golden_axe,shield,golden_axe");
                bunkRows(r, "purple");
                r.somebody("royal_guard", "royal_guard");
            }
            case "armory" -> {
                walls(r, "stock:swords", "stand:iron", "stock:shields", "rack:" + SWORDS, "stock:helmets", "stand:chainmail", "stock:plates", "stock:greaves", "stand:iron", "stock:boots", "stock:axes", "rack:iron_axe,shield,iron_axe", "stock:spears");
                middle(r, 4, (d, t, edge) -> {
                    if (Math.floorMod(t - r.axis, 4) == 1 && d % 3 == 0) mid(r, d, t, 1, (d / 3 & 1) == 0 ? "smithing_table" : "anvil[facing=" + P.DIRS[r.face(0)] + "]");
                    else if (Math.floorMod(t - r.axis, 4) == 1 && d % 3 == 1) mid(r, d, t, 1, "grindstone[face=floor,facing=" + P.DIRS[r.face(1)] + "]");
                });
                r.somebody("villager:weaponsmith", "villager:armorer");
            }
            case "arsenal" -> {
                walls(r, "stock:bows", "rack:" + BOWS, "stock:arrows", "stock:bolts", "fletching_table+lantern[hanging=false]", "stock:fletching", "stock:arrows", "rack:" + BOWS, "stock:powder");
                heaps(r, "target", "hay_block", "stripped_dark_oak_log[axis=x]");
                r.somebody("villager:fletcher");
            }
            case "stores", "pantry" -> {
                boolean war = theme.equals("stores");
                walls(r, war ? "stock:bread" : "stock:roots", "barrels:roots/grain", war ? "stock:meat" : "stock:fruit", war ? "stock:torches" : "stock:fish", "barrels:bread/fish", war ? "stock:stone" : "stock:grain", war ? "stock:iron" : "stock:herbs", "barrels:fruit/coal", war ? "stock:lanterns" : "stock:candles", war ? "stock:timber" : "stock:buckets", war ? "stock:ladders" : "stock:bread", "stock:cloth");
                heaps(r, "hay_block", "barrel[facing=up,open=false]", war ? "dark_oak_log" : "melon", war ? "tuff_bricks" : "dried_kelp_block", war ? "iron_block" : "pumpkin");
                r.somebody(war ? "villager:mason" : "villager:farmer");
            }
            case "linen" -> walls(r, "stock:cloth", "barrels:cloth/candles", "stock:candles", "white_wool+white_wool", "stock:leather", "barrels:paper/buckets");
            case "mess", "feast" -> {
                boolean feast = theme.equals("feast");
                walls(r, "barrel[facing=~,open=false]+barrel[facing=~,open=false]", "smoker[facing=~,lit=true]", "candles", feast ? "banner:red" : "gap", "dark_oak_planks+cake", "stock:bread", "gap", "lamp");
                tables(r, 3, "candle[candles=3,lit=true]", "cake", "potted_red_tulip", "flower_pot", "candle[candles=2,lit=true]");
                r.somebody("villager:butcher", "villager:none", "villager:none");
            }
            case "kitchen" -> {
                walls(r, "furnace[facing=~,lit=true]+hopper[facing=down]", "smoker[facing=~,lit=true]+hopper[facing=down]", "water", "barrels:roots/meat", "crafting_table+cake", "smoker[facing=~,lit=true]", "stock:meat", "composter", "dark_oak_planks+potted_brown_mushroom", "rack:cooked_beef,bread,cooked_cod");
                middle(r, 4, (d, t, edge) -> {
                    if (Math.floorMod(t - r.axis, 4) < 2) {
                        mid(r, d, t, 1, "polished_blackstone_slab[type=top]");
                        if (r.chance(d, t, 310) < 0.4) mid(r, d, t, 2, r.chance(d, t, 311) < 0.5 ? "cake" : "candle[candles=2,lit=true]");
                    }
                });
                r.somebody("villager:butcher", "villager:farmer");
            }
            case "bath", "royalbath", "laundry" -> {
                String rim = theme.equals("royalbath") ? "smooth_quartz" : "polished_blackstone";
                walls(r, "water", "white_wool+white_carpet", "gap", "lamp", "plush", "potted_fern", "barrel[facing=~,open=false]+candle[candles=3,lit=true]", "gap");
                middle(r, 3, (d, t, edge) -> {
                    if (theme.equals("laundry") && Math.floorMod(t, 5) != 0 && edge > 0) {
                        if (Math.floorMod(t, 5) == 2) mid(r, d, t, 1, (d & 1) == 0 ? "white_wool" : "water_cauldron[level=3]");
                        return;
                    }
                    mid(r, d, t, 1, edge == 0 || theme.equals("laundry") ? (d + t) % 6 == 0 && edge == 0 ? "sea_lantern" : rim : "water[level=0]");
                });
                r.somebody("villager:none");
            }
            case "captain" -> {
                walls(r, "canopy:red", "loot:loot/officer", "rack:" + SWORDS, "books", "stand:iron", "desk", "banner:red", "books", "stand:diamond", "gap", "lamp");
                table(r, "polished_blackstone_button[face=floor,facing=south,powered=false]");
                r.somebody("villager:cartographer".replace("cartographer", "librarian"));
            }
            case "council" -> {
                walls(r, "banner:red", "books", "gap", "lamp", "books", "banner:black", "lectern[facing=~,has_book=true]#history:map", "gap");
                table(r, "deepslate_brick_wall");
                r.somebody("villager:librarian", "villager:cleric");
            }
            case "library", "study", "scribes" -> {
                walls(r, theme.equals("scribes") ? "desk" : "books", "books", theme.equals("study") ? "desk" : "books", "candles", "books", "lectern[facing=~,has_book=true]#history:people", "books", "gap", "books");
                if (theme.equals("library")) middle(r, 4, (d, t, edge) -> {
                    if (Math.floorMod(t - r.axis, 4) == 1) for (int h = 1; h <= Math.min(3, r.H - 1); h++) mid(r, d, t, h, h == 2 && d % 4 == 0 ? KHistory.shelf(r.face(1)) : "bookshelf");
                });
                else tables(r, 4, "candle[candles=2,lit=true]", "potted_azure_bluet", "candle[candles=4,lit=true]");
                r.somebody("villager:librarian", "villager:librarian");
            }
            case "chapel" -> {
                walls(r, "lamp", "banner:yellow", "gap", "candles", "books", "banner:white", "gap");
                int end = r.lim - 1;
                middle(r, 2, (d, t, edge) -> {
                    if (d >= end - 1 && d <= end && t >= r.axis + 3 && t <= r.axis + 7) {
                        mid(r, d, t, 1, "gilded_blackstone");
                        if (d == end) mid(r, d, t, 2, t == r.axis + 5 ? "shroomlight" : "candle[candles=4,lit=true]");
                    } else if (d > D0 + 3 && d < end - 3 && (d & 1) == 0 && t != r.axis + 6) mid(r, d, t, 1, P.stair("dark_oak_planks", r.face(2), false));
                });
                r.somebody("villager:cleric");
            }
            case "treasury", "treasure" -> {
                boolean crown = theme.equals("treasure");
                if (crown && g.keyPlace == null) walls(r, "loot:key");
                walls(r, crown ? "loot" : "stock:iron", "decorated_pot[facing=~]", "rack:gold_ingot,emerald,gold_ingot", "chiseled_polished_blackstone+amethyst_cluster[facing=up]", "gap", crown ? "loot" : "decorated_pot[facing=~]", "waxed_copper_block+waxed_exposed_copper_golem_statue[facing=~]", "lamp", "rack:golden_sword,golden_helmet,golden_sword", "gap", "gap");
                middle(r, 4, (d, t, edge) -> {
                    if (d % 3 == 0 || t % 3 == 0) return;
                    double q = r.chance(d, t, 312);
                    mid(r, d, t, 1, q < 0.06 ? "gold_block" : q < 0.4 ? "waxed_copper_block" : q < 0.7 ? "waxed_cut_copper" : "polished_blackstone");
                    if (q > 0.7) mid(r, d, t, 2, q < 0.85 ? "decorated_pot[facing=" + P.DIRS[r.face(0)] + "]" : "candle[candles=3,lit=true]");
                });
            }
            case "music" -> {
                walls(r, "note_block", "banner:blue", "plush", "plush", "gap", "jukebox+lantern[hanging=false]", "gap", "books", "lamp");
                middle(r, 4, (d, t, edge) -> {
                    if (Math.floorMod(t, 3) == 0) mid(r, d, t, 1, d % 2 == 0 ? "note_block" : P.stair("dark_oak_planks", r.face(0), false));
                });
                r.somebody("villager:none", "villager:cleric");
            }
            case "alchemy" -> {
                walls(r, "dark_oak_planks+brewing_stand", "water", "books", "stock:herbs", "polished_blackstone+amethyst_cluster[facing=up]", "stock:bandages", "books", "crafting_table+potted_red_mushroom", "lamp", "rack:honey_bottle,glow_berries,honey_bottle");
                tables(r, 4, "brewing_stand", "potted_crimson_fungus", "potted_warped_fungus", "candle[candles=2,lit=true]");
                r.somebody("villager:cleric");
            }
            case "guest", "king", "queen" -> {
                String col = theme.equals("guest") ? "green" : theme.equals("king") ? "red" : "purple";
                walls(r, "canopy:" + col, "candles", theme.equals("guest") ? "barrel[facing=~,open=false]" : "loot", "desk", "books", "potted_white_tulip", "gap", "banner:" + col, theme.equals("king") ? "stand:golden" : "decorated_pot[facing=~]", "books", "lamp", "gap");
                table(r, "candle[candles=4,lit=true]");
                if (!theme.equals("guest")) r.somebody(theme.equals("queen") ? "villager:none" : "royal_guard");
                else r.somebody("villager:none");
            }
            case "children" -> {
                walls(r, "bed:light_blue", "candles", "bed:yellow", "books", "bed:pink", "note_block", "gap", "white_wool+orange_carpet", "bed:lime", "loot", "potted_poppy", "gap");
                middle(r, 4, (d, t, edge) -> {
                    double q = r.chance(d, t, 313);
                    if (q < 0.14) mid(r, d, t, 1, new String[]{"red_wool", "yellow_wool", "cake", "waxed_copper_golem_statue[facing=" + P.DIRS[r.face(2)] + "]"}[(int) (q / 0.14 * 4)]);
                });
                r.somebody("villager:none");
            }
            case "sitting", "dining" -> {
                walls(r, "books", "plush", "plush", "candles", "gap", "banner:red", "potted_red_tulip", "lamp", "gap", "decorated_pot[facing=~]");
                if (theme.equals("dining")) tables(r, 4, "candle[candles=4,lit=true]", "cake", "potted_white_tulip", "candle[candles=3,lit=true]");
                else table(r, "potted_azure_bluet");
                r.somebody("villager:none");
            }
            case "wardrobe" -> {
                walls(r, "stand:leather", "stock:cloth", "stand:golden", "loom[facing=~]+candle[candles=2,lit=true]", "stand:leather", "stock:leather", "red_wool+white_wool+blue_wool", "stand:chainmail", "lamp");
                table(r, "white_carpet");
                r.somebody("villager:leatherworker");
            }
            case "gallery" -> {
                walls(r, "stand:golden", "banner:purple", "decorated_pot[facing=~]", "stand:iron", "banner:cyan", "waxed_copper_block+waxed_oxidized_copper_golem_statue[facing=~]", "stand:chainmail", "banner:white", "lamp", "gap");
                middle(r, 4, (d, t, edge) -> {
                    if (d % 4 == 0 && t % 4 == 0) {
                        mid(r, d, t, 1, "chiseled_polished_blackstone");
                        mid(r, d, t, 2, (d + t) % 8 == 0 ? "amethyst_cluster[facing=up]" : "decorated_pot[facing=" + P.DIRS[r.face(2)] + "]");
                    }
                });
            }
            default -> {
            }
        }
    }

    /** One great table in the middle with chairs round it. */
    private void table(Room r, String top) {
        middle(r, 5, (d, t, edge) -> {
            if (edge == 0) {
                for (int n = 0; n < 4; n++) if (r.cell(d + ND[n], t + NT[n]) && r.dist(d + ND[n], t + NT[n]) > 5 && ((d + t) & 1) == 0) {
                    mid(r, d, t, 1, P.stair("dark_oak_planks", r.face(n + 2 & 3), false));
                    return;
                }
            } else {
                mid(r, d, t, 1, "dark_oak_slab[type=top]");
                if ((d * 3 + t) % 4 == 0) mid(r, d, t, 2, top);
            }
        });
    }

    // ---- corridors and passages ----

    private void corridors(int base, int a, boolean high) {
        int top = high ? S - 2 : rh - 1;
        for (int u = -a; u <= a; u++) for (int v = -a; v <= a; v++) {
            double rho = KShape.oct(u, v);
            int cheb = Math.max(Math.abs(u), Math.abs(v)), mn = Math.min(Math.abs(u), Math.abs(v));
            if (rho <= well + 3 || rho > (high ? a - 5 : a - 3)) continue;
            if (cheb < W) {
                // lamps over the middle of the corridor on both floors, a runner of carpet under them
                boolean lane = cheb == W - 2 || cheb == W - 1 && mn == cheb;
                if (cheb == W - 2 && Math.floorMod(u + v, 5) == 0) {
                    if (high) {
                        hang(u, base + M - 1, v, 1);
                        hang(u, base + S - 2, v, S - 2 - M > 6 ? 3 : 1);
                    } else hang(u, base + rh - 1, v, Math.max(1, rh - 5));
                }
                if (lane) for (int h : high ? new int[]{0, M} : new int[]{0}) if (!free(u, base + h, v) && free(u, base + h + 1, v)) put(u, base + h + 1, v, "red_carpet");
            } else if (mn == 0 && !(high ? false : v < 0)) {
                int d = cheb;
                if (d % 5 == 2 && !(u < 0 && base == G1 && d < W + 6)) chandelier(u, base, v, top);
                if (free(u, base + 1, v) && high) put(u, base + 1, v, "red_carpet");
            } else if (mn == 3 && cheb % 5 == 4 && (high || v > -W)) {
                // lanterns and banners along the passages
                if (free(u, base + 1, v) && free(u, base + 2, v)) {
                    put(u, base + 1, v, "chiseled_polished_blackstone");
                    put(u, base + 2, v, P.lantern(false));
                }
            } else if (mn == 3 && cheb % 5 == 2 && high) {
                int f = Math.abs(u) > Math.abs(v) ? v > 0 ? 0 : 2 : u > 0 ? 3 : 1;
                for (int h : new int[]{5, S - 3}) if (free(u, base + h, v) && free(u, base + h - 1, v)) put(u, base + h, v, (h == 5 ? "red" : "black") + "_wall_banner[facing=" + P.DIRS[f] + "]");
            }
        }
    }

    private void hang(int u, int h, int v, int chain) {
        if (free(u, h + 1, v)) return;
        for (int k = 0; k < chain; k++) if (!free(u, h - k, v)) return;
        for (int k = 0; k < chain - 1; k++) put(u, h - k, v, P.chain('y'));
        put(u, h - chain + 1, v, P.lantern(true));
    }

    private void chandelier(int u, int base, int v, int top) {
        int low = Math.min(top, 6);
        for (int h = top; h >= low; h--) if (!free(u, base + h, v)) return;
        if (free(u, base + top + 1, v)) return;
        for (int h = top; h > low; h--) put(u, base + h, v, P.chain('y'));
        put(u, base + low, v, "waxed_cut_copper");
        put(u, base + low - 1, v, P.lantern(true));
        for (int n = 0; n < 4; n++) if (free(u + DU[n], base + low, v + DV[n]) && free(u + DU[n], base + low - 1, v + DV[n])) {
            put(u + DU[n], base + low, v + DV[n], "dark_oak_fence");
            put(u + DU[n], base + low - 1, v + DV[n], P.lantern(true));
        }
    }

    String summary() {
        return (lower ? "five floors and the attic" : "two floors and the attic") + ", " + rooms + " rooms, " + beds + " beds, " + stocks + " stocked containers, key " + (keyPlaced ? "in the privy treasury" : g.keyPlace);
    }
}
