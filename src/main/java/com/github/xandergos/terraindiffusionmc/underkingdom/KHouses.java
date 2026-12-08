package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.Random;

/** Packs timber-and-stone townhouses into the free ground, axis aligned, doors toward the nearest street. */
final class KHouses {
    final KGen g;
    final KCanvas c;
    final KCity city;
    final Random rnd;
    final int F;
    int count;

    KHouses(KGen g, KCity city) {
        this.g = g;
        this.c = g.c;
        this.city = city;
        this.rnd = new Random(g.seed * 31 + 7);
        this.F = g.F;
    }

    boolean free(int x0, int z0, int w, int d) {
        for (int x = x0; x < x0 + w; x++) for (int z = z0; z < z0 + d; z++) if (city.taken(x, z)) return false;
        return true;
    }

    /** Row-house packing: a raster sweep in random order of rows, houses touch along their sides, with an alley behind and the street in front. */
    void run() {
        int inner = g.rp + 3;
        int outer = g.Rc - 5;
        int blocked = 0;
        int n = 2 * outer + 1;
        // sweep candidate origins in a shuffled column-major raster; each tries several footprints
        int[] order = new int[n * n];
        for (int i = 0; i < order.length; i++) order[i] = i;
        for (int i = order.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        int[][] sizes = {{6, 7}, {7, 6}, {5, 6}, {6, 5}, {7, 8}, {8, 7}, {5, 7}, {7, 5}, {6, 6}, {5, 5}, {8, 9}, {9, 8}};
        for (int idx : order) {
            int u = idx % n - outer, v = idx / n - outer;
            double r = Math.hypot(u, v);
            if (r < inner || r > outer) continue;
            int x0 = g.cx + u, z0 = g.cz + v;
            if (city.taken(x0, z0)) continue;
            int start = rnd.nextInt(sizes.length);
            for (int k = 0; k < sizes.length; k++) {
                int[] sz = sizes[(start + k) % sizes.length];
                int w = sz[0], d = sz[1];
                if (!free(x0, z0, w, d)) continue;
                int cxh = x0 + w / 2, czh = z0 + d / 2;
                int dxc = g.cx - cxh, dzc = g.cz - czh;
                int f = Math.abs(dxc) > Math.abs(dzc) ? (dxc > 0 ? 1 : 3) : (dzc > 0 ? 2 : 0);
                double rc = Math.hypot(cxh - g.cx, czh - g.cz);
                int stories = rc > g.Rc * 0.7 && rnd.nextInt(3) > 0 ? 2 : 1 + rnd.nextInt(2);
                house(x0, z0, w, d, f, stories, idx);
                // reserve: footprint plus a one block alley on the door side and the back
                for (int x = x0 - (f == 3 ? 1 : 0) - (f == 1 ? 0 : 0); x < x0 + w + (f == 1 ? 1 : 0); x++)
                    for (int z = z0 - (f == 0 ? 1 : 0); z < z0 + d + (f == 2 ? 1 : 0); z++) city.mark(x, z);
                // back alley
                for (int x = x0 - (f == 1 ? 1 : 0); x < x0 + w + (f == 3 ? 1 : 0); x++)
                    for (int z = z0 - (f == 2 ? 1 : 0); z < z0 + d + (f == 0 ? 1 : 0); z++) city.mark(x, z);
                count++;
                break;
            }
        }
        gardens();
        System.out.println("   houses: " + count + " placed, " + gardens + " gardens, canal " + g.canalIn + ".." + g.canalOut + " depth " + city.canalDepth + " Rc " + g.Rc + " rp " + g.rp + " wallIn " + g.wallIn);
    }

    int gardens;

    /** Leftover pockets of free ground become small moss gardens with azalea trees, a lamp and a bench. */
    void gardens() {
        int outer = g.Rc - 5, inner = g.rp + 3;
        for (int u = -outer; u <= outer; u += 2) {
            for (int v = -outer; v <= outer; v += 2) {
                double r = Math.hypot(u, v);
                if (r < inner || r > outer) continue;
                int x0 = g.cx + u, z0 = g.cz + v;
                int w = 5, d = 5;
                if (!free(x0, z0, w, d)) continue;
                gardens++;
                for (int x = x0; x < x0 + w; x++) for (int z = z0; z < z0 + d; z++) {
                    boolean edge = x == x0 || x == x0 + w - 1 || z == z0 || z == z0 + d - 1;
                    c.set(x, F, z, edge ? "mossy_stone_bricks" : "moss_block");
                    for (int y = 1; y <= 4; y++) c.air(x, F + y, z);
                    city.mark(x, z);
                    if (!edge) {
                        float h = g.h3(x, 1, z, 9);
                        if (h < 0.35) c.set(x, F + 1, z, "moss_carpet");
                        else if (h < 0.5) c.set(x, F + 1, z, "azalea_leaves[persistent=true]");
                    }
                }
                int mx = x0 + 2, mz = z0 + 2;
                c.set(mx, F + 1, mz, "oak_log[axis=y]");
                c.set(mx, F + 2, mz, "flowering_azalea_leaves[persistent=true]");
                c.set(mx + 1, F + 2, mz, "azalea_leaves[persistent=true]");
                c.set(mx - 1, F + 2, mz, "flowering_azalea_leaves[persistent=true]");
                c.set(mx, F + 2, mz + 1, "azalea_leaves[persistent=true]");
                c.set(mx, F + 3, mz, "flowering_azalea_leaves[persistent=true]");
                c.set(mx, F + 2, mz - 1, "flowering_azalea_leaves[persistent=true]");
                c.set(x0, F + 1, z0, "polished_blackstone_brick_wall");
                c.set(x0, F + 2, z0, P.lantern(false));
            }
        }
    }

    String wallLow(int h, int x, int z) {
        return g.masonry(Math.min(h, 8), x, z);
    }

    void house(int x0, int z0, int w, int d, int f, int stories, int idx) {
        int top = stories == 1 ? 4 : 9;
        boolean ridgeX = w >= d;
        int tier = rnd.nextInt(3);
        // floor
        for (int x = x0; x < x0 + w; x++) for (int z = z0; z < z0 + d; z++) {
            c.set(x, F, z, "spruce_planks");
            for (int y = 1; y <= top + 1; y++) c.air(x, F + y, z);
        }
        // walls
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                boolean edge = x == x0 || x == x0 + w - 1 || z == z0 || z == z0 + d - 1;
                if (!edge) continue;
                boolean corner = (x == x0 || x == x0 + w - 1) && (z == z0 || z == z0 + d - 1);
                for (int y = 1; y <= top; y++) {
                    String m;
                    boolean upper = y >= 6;
                    boolean floorBand = y == 5;
                    if (y <= 4) {
                        m = corner ? "stripped_dark_oak_log[axis=y]" : wallLow(y, x, z);
                    } else if (floorBand) {
                        m = "dark_oak_planks";
                    } else {
                        boolean post = corner || ((x - x0 + z - z0) % 3 == 0);
                        m = post ? "dark_oak_log[axis=y]" : "mud_bricks";
                    }
                    c.set(x, F + y, z, m);
                }
            }
        }
        // ceiling / second floor
        for (int x = x0; x < x0 + w; x++) for (int z = z0; z < z0 + d; z++) {
            if (stories == 2) c.set(x, F + 5, z, "spruce_planks");
            c.set(x, F + top + 1, z, "dark_oak_planks");
        }
        // door on the facing side, windows on the others
        int mx = x0 + w / 2, mz = z0 + d / 2;
        for (int y = 1; y <= top; y++) {
            for (int x = x0; x < x0 + w; x++) {
                for (int z = z0; z < z0 + d; z++) {
                    boolean edge = x == x0 || x == x0 + w - 1 || z == z0 || z == z0 + d - 1;
                    if (!edge) continue;
                    boolean corner = (x == x0 || x == x0 + w - 1) && (z == z0 || z == z0 + d - 1);
                    if (corner) continue;
                    boolean win = (y == 3 || y == 8) && ((x - x0 + z - z0) % 3 == 1);
                    if (win) {
                        c.set(x, F + y, z, "glass_pane");
                    }
                }
            }
        }
        int dxs = f == 1 ? x0 + w - 1 : f == 3 ? x0 : mx, dzs = f == 2 ? z0 + d - 1 : f == 0 ? z0 : mz;
        c.set(dxs, F + 1, dzs, "spruce_door[facing=" + P.DIRS[f] + ",half=lower,hinge=left,open=false,powered=false]");
        c.set(dxs, F + 2, dzs, "spruce_door[facing=" + P.DIRS[f] + ",half=upper,hinge=left,open=false,powered=false]");
        int ox = f == 1 ? 1 : f == 3 ? -1 : 0, oz = f == 2 ? 1 : f == 0 ? -1 : 0;
        // lamp post beside the doorstep (never in front of the door)
        int lx = ox != 0 ? 0 : 1, lz = ox != 0 ? 1 : 0;
        c.set(dxs + ox + lx, F + 3, dzs + oz + lz, P.lantern(false));
        c.set(dxs + ox + lx, F + 2, dzs + oz + lz, "dark_oak_fence");
        c.set(dxs + ox + lx, F + 1, dzs + oz + lz, "dark_oak_fence");
        // steps to the street
        c.set(dxs + ox, F, dzs + oz, "polished_tuff");
        // interior
        c.set(mx, F + top, mz, P.lantern(true));
        c.set(mx, F + top + 1, mz, "dark_oak_planks");
        // 3.16.4: loot in every house (a chest and a barrel; the Underkingdom piece fills them from loot tables).
        // The bed sits in the far corner; the chest and barrel against the back wall, clear of the stair at x0+1.
        c.set(x0 + w - 2, F + 1, z0 + d - 2, "red_bed[facing=" + P.DIRS[(f + 2) & 3] + ",part=foot,occupied=false]");
        c.set(x0 + w - 2, F + 1, z0 + 1, "chest[facing=" + P.DIRS[f] + ",type=single,waterlogged=false]");
        c.set(x0 + w - 3, F + 1, z0 + 1, "barrel[facing=up,open=false]");
        // stair to the upper floor
        if (stories == 2) {
            for (int i = 0; i < 4; i++) {
                c.set(x0 + 1, F + 1 + i, z0 + 1 + i, "spruce_stairs[facing=south,half=bottom,shape=straight]");
                c.set(x0 + 1, F + 5, z0 + 1 + i, i < 3 ? "air" : "spruce_planks");
            }
            for (int i = 0; i < 4; i++) c.air(x0 + 1, F + 5, z0 + 1 + i);
            c.air(x0 + 1, F + 5, z0 + 5);
            c.set(x0 + 1, F + 5, z0 + 5, "spruce_planks");
        }
        if (stories == 2) {
            c.set(x0 + w - 2, F + 6, z0 + 1, "chest[facing=" + P.DIRS[f] + ",type=single,waterlogged=false]");
            if (rnd.nextBoolean()) c.set(x0 + w - 2, F + 6, z0 + d - 2, "barrel[facing=up,open=false]");
        }
        roof(x0, z0, w, d, top, ridgeX, tier);
        // a balcony on the street side of the upper floor
        if (stories == 2) {
            int bx0 = f == 0 || f == 2 ? x0 + 1 : (f == 1 ? x0 + w : x0 - 2);
            int bz0 = f == 1 || f == 3 ? z0 + 1 : (f == 2 ? z0 + d : z0 - 2);
            int bw = f == 0 || f == 2 ? w - 2 : 2, bd = f == 0 || f == 2 ? 2 : d - 2;
            for (int x = bx0; x < bx0 + bw; x++) for (int z = bz0; z < bz0 + bd; z++) {
                c.set(x, F + 5, z, "dark_oak_slab[type=top]");
                boolean rim = x == bx0 || x == bx0 + bw - 1 || z == bz0 || z == bz0 + bd - 1;
                boolean wallSide = (f == 0 && z == bz0 + bd - 1) || (f == 2 && z == bz0) || (f == 1 && x == bx0) || (f == 3 && x == bx0 + bw - 1);
                if (rim && !wallSide) c.set(x, F + 6, z, "dark_oak_fence");
            }
        }
    }

    void roof(int x0, int z0, int w, int d, int top, boolean ridgeX, int tier) {
        int across = ridgeX ? d : w, along = ridgeX ? w : d;
        int base = F + top + 1;
        int layers = (across + 1) / 2;
        for (int a = -1; a <= along; a++) {
            for (int j = 0; j <= layers; j++) {
                int lo = -1 + j, hi = across - j;  // across coordinates of the two stairs of this layer
                if (lo > hi) break;
                for (int side = 0; side < 2; side++) {
                    int k = side == 0 ? lo : hi;
                    if (side == 1 && lo == hi) continue;
                    int x = ridgeX ? x0 + a : x0 + k, z = ridgeX ? z0 + k : z0 + a;
                    // the stair's high side faces the ridge
                    int face;
                    if (ridgeX) face = side == 0 ? 2 : 0;
                    else face = side == 0 ? 1 : 3;
                    if (lo == hi) c.set(x, base + j, z, "waxed_" + (tier == 0 ? "oxidized" : tier == 1 ? "weathered" : "exposed") + "_cut_copper");
                    else c.set(x, base + j, z, g.copperStairs(tier, face, false));
                }
                // fill the roof underside so it reads as solid from below
                for (int k = lo + 1; k < hi; k++) {
                    int x = ridgeX ? x0 + a : x0 + k, z = ridgeX ? z0 + k : z0 + a;
                    if (j + 1 <= layers && a >= 0 && a < along) {
                        boolean gable = a == 0 || a == along - 1;
                        if (gable) c.set(x, base + j, z, "mud_bricks");
                    }
                }
            }
        }
    }
}
