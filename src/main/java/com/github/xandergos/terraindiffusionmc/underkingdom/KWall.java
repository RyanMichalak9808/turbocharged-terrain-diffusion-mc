package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The ring wall: the city's perimeter, built as a hollow three-story gallery building (arcaded ground story and two
 * galleries at the palace's floor levels) that is carved into the cavern rock wherever rock is behind it. Eight round
 * stair towers with copper cones, four great gates on the axes, a pitched copper roof, and a battered back face.
 */
final class KWall {
    final KGen g;
    final KCanvas c;
    final int F, cx, cz, S, G1, G2, G3, wallIn, wallT;

    KWall(KGen g) {
        this.g = g;
        this.c = g.c;
        F = g.F;
        cx = g.cx;
        cz = g.cz;
        S = g.S;
        G1 = g.G1;
        G2 = g.G2;
        G3 = g.G3;
        wallIn = g.wallIn;
        wallT = g.wallT;
    }

    /** Angular half-width of a cliff district around each axis (degrees); heights step down toward its ends. */
    static final double DISTRICT = 38.0;

    boolean gate(int u, int v) {
        return (Math.abs(v) <= 4 && Math.abs(u) > 0) || (Math.abs(u) <= 4 && Math.abs(v) > 0);
    }

    /** Degrees from the nearest axis. */
    static double alpha(int u, int v) {
        double th = Math.toDegrees(Math.atan2(v, u));
        double a = Math.abs(((th % 90) + 90) % 90);
        return Math.min(a, 90 - a);
    }

    /** Roof level (G1, G2 or G3) of the district at this angle, or 0 outside every district. */
    int topAt(double alpha) {
        if (alpha <= 22) return G3;
        if (alpha <= 31) return G2;
        if (alpha <= DISTRICT) return G1;
        return 0;
    }

    void run() {
        int R = g.Rc + 9;
        int bays = Math.max(8, (int) Math.round(2 * Math.PI * wallIn / 7.0));
        bays = (bays / 8) * 8;
        for (int u = -R; u <= R; u++) {
            for (int v = -R; v <= R; v++) {
                double r = Math.hypot(u, v);
                if (r < wallIn - 3.5 || r > R) continue;
                double al = alpha(u, v);
                int T = topAt(al);
                if (T == 0) continue;
                int x = cx + u, z = cz + v;
                int d = (int) Math.floor(r - wallIn);
                double th = Math.atan2(v, u);
                if (th < 0) th += 2 * Math.PI;
                double bp = th / (2 * Math.PI) * bays;
                int bayIdx = (int) Math.floor(bp);
                double bwE = 2 * Math.PI * wallIn / bays;
                double tpos = (bp - bayIdx) * bwE;
                boolean isGate = gate(u, v) && r >= wallIn - 1 && d >= 0 && al < 6;
                column(x, z, u, v, d, tpos, bwE, bayIdx, T, isGate, r);
            }
        }
        supplies();
        towers();
    }

    void column(int x, int z, int u, int v, int d, double tpos, double bwE, int bayIdx, int T, boolean isGate, double r) {
        if (d < 0) {
            if (d == -1) c.set(x, F + 1, z, "polished_tuff_slab[type=bottom]");
            return;
        }
        boolean balcony = bayIdx % 2 == 0;
        boolean door = bayIdx % 2 == 1;
        boolean pierBay = tpos < 3.0;
        // rear skirt: battered rubble-masonry mass with buttresses, from the back wall outward
        int back0 = wallT - 3;
        int skirt = 0;
        for (int h = 1; h <= T; h++) {
            int y = F + h;
            int lim = back0 + (int) Math.round(5.0 * (1.0 - h / (double) T)) + (pierBay ? 3 : 0);
            if (d >= back0) {
                int lat = Math.min(Math.abs(u), Math.abs(v));
                if (al4(u, v) && lat <= 6 && h <= 15) {
                    // the gate goes right through the back of the wall, in a frame of dressed stone
                    if (h <= 7 ? lat <= 4 : KFacade.arch(lat, h - 7, 9)) {
                        c.air(x, y, z);
                        continue;
                    }
                    if (d <= lim + 2) c.set(x, y, z, lat <= 5 ? "polished_tuff" : "polished_blackstone_bricks");
                    continue;
                }
                if (d <= lim + 2) {
                    boolean solidMass = d <= lim;
                    boolean lit = !pierBay && d == lim && h > 8 && h < T - 5 && h % 9 >= 3 && h % 9 <= 6 && Math.abs(tpos - (3 + bwE) / 2) < 0.6;
                    if (solidMass) c.set(x, y, z, lit ? (h % 9 == 4 ? "shroomlight" : "orange_stained_glass") : h == T - 1 || h % 18 == 0 ? "polished_tuff" : rubble(h, x, z));
                    else if (d <= back0 + 2) c.set(x, y, z, g.masonry(h, x, z));
                    else c.air(x, y, z);
                }
                continue;
            }
            if (d > wallT + 9) continue;
            String mat;
            if (d <= 4) {
                if (isGate) mat = gateBlock(u, v, d, h);
                else if (h < G1) mat = KFacade.arcade(g, d, tpos, bwE, false, door, h, G1, h, x, z);
                else if (h < G2) mat = KFacade.story(g, d, tpos, bwE, false, balcony, h - G1, S, h, x, z);
                else if (h < G3) mat = KFacade.story(g, d, tpos, bwE, false, balcony, h - G2, S, h, x, z);
                else mat = null;
                if (h == T) mat = d <= 1 ? "tuff_brick_slab[type=top]" : "polished_tuff";
                if (mat == null) c.air(x, y, z);
                else c.set(x, y, z, mat);
                continue;
            }
            if (h == G1 || h == G2 || h == G3) {
                c.set(x, y, z, ((x + z) & 1) == 0 ? "deepslate_tiles" : "polished_tuff");
            } else if (alpha(u, v) >= STORES[0] - 0.6) {
                mat = store(u, v, d, h, T, tpos, bwE, r);
                if (mat == null) c.air(x, y, z);
                else c.set(x, y, z, mat);
            } else if (isGate && h < G1 - 3) {
                c.air(x, y, z);
            } else {
                c.air(x, y, z);
            }
        }
        if (d >= 5 && d < back0 && !isGate && Math.floorMod(u + 3 * v, 10) == 0) {
            for (int h = 6; h < T; h++) if (c.solid(x, F + h + 1, z) && !c.solid(x, F + h, z) && !c.solid(x, F + h - 3, z)) c.set(x, F + h, z, P.lantern(true));
        }
        terrace(x, z, d, T, bayIdx, tpos, back0);
    }

    private static boolean al4(int u, int v) {
        return alpha(u, v) < 6;
    }

    String rubble(int h, int x, int z) {
        float r = g.h3(x, h, z, 34);
        if (h < 10) return r < 0.4 ? "cobbled_deepslate" : r < 0.7 ? "deepslate_bricks" : "cracked_deepslate_bricks";
        return r < 0.35 ? "tuff_bricks" : r < 0.6 ? "deepslate_bricks" : r < 0.8 ? "polished_tuff" : "tuff";
    }

    /** Walls between the stores, in degrees from the axis; the roof steps down at the last two. */
    private static final double[] STORES = {8, 22, 31, DISTRICT};
    /** Height of the walk along the facade and of the stores behind it; lofts take the rest of every storey. */
    private static final int WALK = 7;

    /** Floors between two storeys, as heights: the ground storey is high enough for two lofts. */
    private int[] lofts(int base) {
        if (base > 0) return S - 1 - WALK >= 3 ? new int[]{base + WALK} : new int[0];
        return G1 - 1 - WALK >= 9 ? new int[]{WALK, WALK + (G1 - WALK) / 2} : new int[]{WALK};
    }

    /**
     * The inside of the ring wall: a low walk behind the facade, stores with one door each behind it and lofts on top of both,
     * where the arches outside have only windows. Null is air.
     */
    private String store(int u, int v, int d, int h, int T, double tpos, double bwE, double r) {
        int base = h < G1 ? 0 : h < G2 ? G1 : G2, hl = h - base;
        double al = alpha(u, v), arc = Math.toRadians(1) * r;
        for (int l : lofts(base)) if (l == h) return ((u + v) & 1) == 0 ? "dark_oak_planks" : "spruce_planks";
        boolean loft = hl > WALK, side = false;
        for (double p : STORES) side |= Math.abs(al - p) * arc < 0.6;
        if (loft && lofts(base).length == 0) loft = false;
        if (side && d >= (loft ? 5 : wallT >= 14 ? WALK : 99)) return hl % 6 == 0 ? "polished_tuff" : "deepslate_bricks";
        if (!loft) {
            // a thin wall has no room for a second one inside: there the goods stand along the walk
            if (d != WALK || wallT < 14) return null;
            for (int k = 0; k < 3; k++) if (hl <= 3 && Math.abs(al - (STORES[k] + STORES[k + 1]) / 2) * arc < (hl == 3 ? 0.6 : 1.1)) return null;
            return hl == 4 ? "polished_tuff" : g.masonry(h, u, v);
        }
        if (d != 5) return null;
        double mid = Math.abs(tpos - 1 - bwE / 2);
        boolean pane = mid < 1.1 && !solidFloor(base, h - 1) && !solidFloor(base, h + 1) && h != T - 1;
        return pane ? "yellow_stained_glass" : g.masonry(h, u, v);
    }

    private boolean solidFloor(int base, int h) {
        for (int l : lofts(base)) if (l == h) return true;
        return h == G1 || h == G2 || h == G3;
    }

    /** What lies in the stores: first index the store counted from the gate, then the storey. */
    private static final String[][] GOODS = {{"stone/bricks/timber/ladders", "swords/shields/helmets/plates/greaves/boots", "bows/arrows/bolts/fletching/spears"},
            {"bread/meat/fish/roots/grain", "torches/lanterns/coal/iron/chains", ""}, {"picks/shovels/buckets/rope", "", ""}};
    private static final String[] HEAPS = {"tuff_bricks", "dark_oak_log[axis=x]", "hay_block", "barrel[facing=up,open=false]#stock:bread", "cobbled_deepslate", "dried_kelp_block", "stripped_spruce_log[axis=z]"};

    /** Fills the stores and lofts along their back wall and puts a ladder into every one. */
    private void supplies() {
        int back0 = wallT - 3, R = wallIn + back0;
        for (int u = -R; u <= R; u++) for (int v = -R; v <= R; v++) {
            double r = Math.hypot(u, v), al = alpha(u, v), arc = Math.toRadians(1) * r;
            if ((int) Math.floor(r - wallIn) != back0 - 1 || al < STORES[0] || al > STORES[3]) continue;
            boolean alongU = Math.abs(u) > Math.abs(v);
            int ou = alongU ? Integer.signum(u) : 0, ov = alongU ? 0 : Integer.signum(v);
            if (Math.hypot(u + ou, v + ov) - wallIn < back0) continue;
            int k = al < STORES[1] ? 0 : al < STORES[2] ? 1 : 2;
            double from = Math.abs(al - STORES[k]) * arc, to = Math.abs(al - STORES[k + 1]) * arc;
            if (Math.min(from, to) < 1.2) continue;
            int T = topAt(al), along = (alongU ? v : u), face = alongU ? u > 0 ? 3 : 1 : v > 0 ? 0 : 2, x = cx + u, z = cz + v;
            boolean ladder = from >= 1.2 && from < 2.2;
            for (int s = 0; s < 3; s++) {
                int base = s == 0 ? 0 : s == 1 ? G1 : G2;
                if (base >= T) break;
                int[] lofts = lofts(base);
                if (ladder) {
                    if (lofts.length > 0) for (int h = base + 1; h <= lofts[lofts.length - 1]; h++) c.set(x, F + h, z, "ladder[facing=" + P.DIRS[face] + ",waterlogged=false]");
                    continue;
                }
                if (from < 3.4) continue;
                String[] kinds = GOODS[k][s].split("/");
                for (int f = 0; f <= lofts.length; f++) {
                    int h = (f == 0 ? base : lofts[f - 1]) + 1;
                    if (c.solid(x, F + h, z) || c.solid(x, F + h + 1, z)) continue;
                    int q = Math.floorMod(along + f, 3);
                    String what = kinds[Math.floorMod(Math.floorDiv(along + f, 3) + f * 2, kinds.length)];
                    if (q == 0 || kinds[0].isEmpty()) {
                        String heap = HEAPS[(int) (g.h3(x / 2, h, z / 2, 321) * HEAPS.length)];
                        for (int n = 0; n <= (int) (g.h3(x, h, z, 322) * 2); n++) c.set(x, F + h + n, z, heap);
                    } else if (q == 1) {
                        c.set(x, F + h, z, "chest[facing=" + P.DIRS[face] + ",type=single]#stock:" + what);
                        c.set(x, F + h + 1, z, "dark_oak_wall_sign[facing=" + P.DIRS[face] + ",waterlogged=false]#sign:" + KStock.label(what));
                    } else for (int n = 0; n < 2; n++) c.set(x, F + h + n, z, "barrel[facing=" + P.DIRS[face] + ",open=false]#stock:" + what);
                }
            }
        }
    }

    String gateBlock(int u, int v, int d, int h) {
        int lat = Math.abs(u) > Math.abs(v) ? Math.abs(v) : Math.abs(u);
        if (h < G1) {
            boolean open = h <= 7 ? lat <= 4 : KFacade.arch(lat, h - 7, 9);
            if (open) return null;
            return (lat <= 5 || h > 12) ? "polished_tuff" : g.masonry(h, 0, 0);
        }
        int hl = h < G2 ? h - G1 : h - G2;
        boolean portal = hl >= 1 && (hl <= 6 ? lat <= 4 : KFacade.arch(lat, hl - 6, 9)) && hl < S - 1;
        if (portal) return null;
        if (hl == 0 || hl == S - 1) return "polished_tuff";
        return lat <= 5 ? "polished_tuff" : g.masonry(h, 0, 0);
    }

    /** Flat terrace roof with crenellations at the front and back edges. */
    void terrace(int x, int z, int d, int T, int bayIdx, double tpos, int back0) {
        if (d < 0 || d > back0 + 2) return;
        boolean edge = d <= 1 || d >= back0 - 1;
        c.set(x, F + T, z, d <= 1 ? "tuff_brick_slab[type=top]" : ((x + z) & 1) == 0 ? "deepslate_tiles" : "polished_tuff");
        if (d == 0 || d == back0 + 1) {
            boolean merlon = ((int) Math.floor(tpos * 1.0)) % 2 == 0;
            c.set(x, F + T + 1, z, merlon ? "polished_blackstone_bricks" : "polished_blackstone_brick_wall");
        }
        // a lantern post every other bay on the terrace
        if (d == 3 && tpos >= 3.0 && tpos < 4.0 && bayIdx % 2 == 0) {
            c.set(x, F + T + 1, z, "polished_blackstone_brick_wall");
            c.set(x, F + T + 2, z, "polished_blackstone_brick_wall");
            c.set(x, F + T + 3, z, P.lantern(false));
        }
    }

    /** Eight round stair towers (a helical ramp inside, doors at each gallery) with copper cones. */
    void towers() {
        for (int q = 0; q < 4; q++) {
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                double th = Math.toRadians(q * 90 + sgn * (DISTRICT + 2.5));
                int px = cx + (int) Math.round(Math.cos(th) * (wallIn + 1.0)), pz = cz + (int) Math.round(Math.sin(th) * (wallIn + 1.0));
                tower(px, pz, th, sgn);
            }
        }
    }

    void tower(int px, int pz, double th, int sgn) {
        int R = 5;
        // the gallery corridor target: a point inside the district behind the facade, nearer the axis
        double thG = th - sgn * Math.toRadians(7.5);
        double rG = wallIn + 8;
        int pxG = cx + (int) Math.round(Math.cos(thG) * rG), pzG = cz + (int) Math.round(Math.sin(thG) * rG);
        int top = G3 + 3;
        for (int u = -R - 1; u <= R + 1; u++) {
            for (int v = -R - 1; v <= R + 1; v++) {
                double r = Math.hypot(u, v);
                if (r > R + 0.4) continue;
                boolean shell = r > R - 1.2;
                for (int h = 1; h <= top; h++) {
                    int y = F + h;
                    int x = px + u, z = pz + v;
                    if (shell) {
                        // arrow slits and a door facing the city at gallery levels
                        double ang = Math.atan2(v, u);
                        double toCentre = Math.atan2(cz - pz, cx - px);
                        double dd = Math.abs(Math.atan2(Math.sin(ang - toCentre), Math.cos(ang - toCentre)));
                        boolean doorSide = dd < 0.32;
                        boolean level = h == G1 + 1 || h == G1 + 2 || h == G2 + 1 || h == G2 + 2 || h == 1 || h == 2;
                        boolean slit = (h % 7 == 4 || h % 7 == 5) && Math.abs(ang * 4 / Math.PI - Math.rint(ang * 4 / Math.PI)) < 0.25;
                        if ((doorSide && level) || slit) c.air(x, y, z);
                        else if (h % 8 == 0) c.set(x, y, z, "chiseled_tuff_bricks");
                        else if (h % 8 == 7 && r > R - 0.6) c.set(x, y, z, "polished_tuff");
                        else c.set(x, y, z, g.masonry(h, x, z));
                    } else {
                        c.air(x, y, z);
                    }
                }
                if (shell) {
                    c.set(px + u, F + top + 1, pz + v, "chiseled_tuff_bricks");
                }
            }
        }
        // helical ramp: all phases meet the gallery corridor angle aC, so the landing at each gallery floor is flush
        double aC = Math.atan2(pzG - pz, pxG - px);
        for (int u = -R; u <= R; u++) {
            for (int v = -R; v <= R; v++) {
                double r = Math.hypot(u, v);
                if (r < 1.6 || r > R - 1.3) continue;
                double a = Math.atan2(v, u) - aC;
                a = ((a % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI);
                for (int t = 0; t < 4; t++) {
                    double tau = a / (2 * Math.PI) + t;
                    int h = tau < 2 ? 1 + (int) Math.floor(tau * (G1 - 1) / 2.0) : tau < 3 ? G1 + (int) Math.floor((tau - 2) * S) : G2 + (int) Math.floor((tau - 3) * S);
                    if (h > G3) continue;
                    c.set(px + u, F + h, pz + v, ((u + v) & 1) == 0 ? "polished_tuff" : "deepslate_tiles");
                    if (h < 4) for (int y = F + 1; y < F + h; y++) c.set(px + u, y, pz + v, "polished_tuff");
                }
            }
        }
        // 3.16.4: guard chests on both gallery landings (palette order "waterlogged=false,type" marks wall tower loot: weapons and armor)
        for (int gl = 0; gl < 2; gl++) {
            double ca = aC + 0.7;
            int u = (int) Math.round(Math.cos(ca) * 3), v = (int) Math.round(Math.sin(ca) * 3);
            double a = Math.atan2(v, u) - aC;
            a = ((a % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI);
            double tau = a / (2 * Math.PI) + (gl == 0 ? 2 : 3);
            int h = gl == 0 ? G1 + (int) Math.floor((tau - 2) * S) : G2 + (int) Math.floor((tau - 3) * S);
            if (h < G3) c.set(px + u, F + h + 1, pz + v, "chest[facing=" + P.DIRS[(gl * 2 + 1) & 3] + ",waterlogged=false,type=single]");
        }
        // corbelled gallery below the roof, with a lantern at each quarter
        for (int u = -R - 1; u <= R + 1; u++) for (int v = -R - 1; v <= R + 1; v++) {
            double r = Math.hypot(u, v);
            if (r > R + 1.2 && r <= R + 1.9) c.set(px + u, F + top, pz + v, "deepslate_tile_slab[type=top]");
            if (r > R + 0.5 && r <= R + 1.3 && (Math.abs(u) <= 0 || Math.abs(v) <= 0)) c.set(px + u, F + top - 1, pz + v, P.lantern(true));
        }
        // newel
        for (int h = 1; h <= top; h++) for (int u = -1; u <= 0; u++) for (int v = -1; v <= 0; v++) c.set(px + u, F + h, pz + v, "polished_blackstone_bricks");
        // conical copper roof
        for (int j = 0; j <= R + 2; j++) {
            double rr = R + 0.6 - j * 0.85;
            if (rr < 0.4) {
                c.set(px, F + top + 2 + j, pz, "lightning_rod");
                break;
            }
            for (int u = -R - 1; u <= R + 1; u++) {
                for (int v = -R - 1; v <= R + 1; v++) {
                    double r = Math.hypot(u, v);
                    if (r <= rr && r > rr - 1.15) c.set(px + u, F + top + 2 + j, pz + v, j < 3 ? "waxed_oxidized_cut_copper" : "waxed_weathered_cut_copper");
                }
            }
        }
        corridor(px, pz, pxG, pzG);
    }

    /** A three wide passage from the tower to the gallery interior at both gallery floors, with its own floor. */
    void corridor(int px, int pz, int tx, int tz) {
        double len = Math.hypot(tx - px, tz - pz);
        double ux = (tx - px) / len, uz = (tz - pz) / len, nx = -uz, nz = ux;
        for (int lv : new int[]{G1, G2}) {
            for (double s = 0; s <= len + 2; s += 0.5) {
                for (int w = -1; w <= 1; w++) {
                    int x = (int) Math.round(px + ux * s + nx * w), z = (int) Math.round(pz + uz * s + nz * w);
                    c.set(x, F + lv, z, "polished_tuff");
                    for (int h = 1; h <= 4; h++) c.air(x, F + lv + h, z);
                }
            }
        }
        // a floor in the tower's ground level
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) if (Math.hypot(u, v) <= 3.8 && c.planned(px + u, F, pz + v) == null) c.set(px + u, F, pz + v, "polished_tuff");
    }
}
