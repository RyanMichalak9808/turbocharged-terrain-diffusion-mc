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
                if (!doorstepClear(x0, z0, w, d, f)) continue;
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

    /** 3.16.14: a house only goes where the block in front of its door is open (not a wall, rubble or a stair). */
    boolean doorstepClear(int x0, int z0, int w, int d, int f) {
        int mx = x0 + w / 2, mz = z0 + d / 2;
        int dxs = f == 1 ? x0 + w - 1 : f == 3 ? x0 : mx, dzs = f == 2 ? z0 + d - 1 : f == 0 ? z0 : mz;
        int ox = f == 1 ? 1 : f == 3 ? -1 : 0, oz = f == 2 ? 1 : f == 0 ? -1 : 0;
        for (int y = F + 1; y <= F + 2; y++) {
            String p = c.planned(dxs + ox, y, dzs + oz);
            if (p != null ? !(p.equals("air") || p.equals("minecraft:air")) : !c.naturalAir(dxs + ox, y, dzs + oz)) return false;
        }
        return true;
    }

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
                        c.set(x, F + y, z, g.h3(x, F + y, z, 61) < 0.5f ? "yellow_stained_glass_pane" : "glass_pane");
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
        // 3.16.14: the interior is laid out around the door. The cell just inside the door and the one behind it stay
        // free, the stair to the upper floor runs along a wall clear of them (a ladder in small houses), and the
        // furniture only takes cells nothing has to walk through. Before, the stair could start right inside a west
        // door and the barrel could sit inside a north door.
        int inX = dxs - ox, inZ = dzs - oz;
        boolean[][] used = new boolean[w][d];
        boolean[][] hole = new boolean[w][d];
        markUsed(used, x0, z0, w, d, inX, inZ);
        markUsed(used, x0, z0, w, d, inX - ox, inZ - oz);
        if (stories == 2) {
            upstairs(x0, z0, w, d, used, hole);
            // light behind the ground floor windows too, clear of the stairwell
            if (!hole[mx - x0][mz - z0]) c.set(mx, F + 4, mz, P.lantern(true));
        }
        // bed in a far corner against a wall, then the chest and the barrel against walls
        int[] bed = pickBed(x0, z0, w, d, used, inX, inZ);
        if (bed != null) {
            c.set(bed[2], F + 1, bed[3], "red_bed[facing=" + P.DIRS[bed[4]] + ",part=head,occupied=false]");
            c.set(bed[0], F + 1, bed[1], "red_bed[facing=" + P.DIRS[bed[4]] + ",part=foot,occupied=false]");
        }
        int[] ch = pickWallCell(x0, z0, w, d, used, inX, inZ);
        if (ch != null) c.set(ch[0], F + 1, ch[1], "chest[facing=" + P.DIRS[ch[2]] + ",type=single,waterlogged=false]");
        int[] br = pickWallCell(x0, z0, w, d, used, inX, inZ);
        if (br != null) c.set(br[0], F + 1, br[1], "barrel[facing=up,open=false]");
        if (stories == 2) {
            // upper floor: nothing over the stairwell, and the cells at the top of the stair stay free
            boolean[][] up = new boolean[w][d];
            for (int i = 0; i < w; i++) for (int j = 0; j < d; j++) up[i][j] = hole[i][j] || landing[i][j];
            int[] uc = pickWallCell(x0, z0, w, d, up, inX, inZ);
            if (uc != null) c.set(uc[0], F + 6, uc[1], "chest[facing=" + P.DIRS[uc[2]] + ",type=single,waterlogged=false]");
            if (rnd.nextBoolean()) {
                int[] ub = pickWallCell(x0, z0, w, d, up, inX, inZ);
                if (ub != null) c.set(ub[0], F + 6, ub[1], "barrel[facing=up,open=false]");
            }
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

    /** Cells at the top of the stair or ladder on the upper floor, kept free of furniture. */
    boolean[][] landing = new boolean[0][0];

    static void markUsed(boolean[][] used, int x0, int z0, int w, int d, int x, int z) {
        int i = x - x0, j = z - z0;
        if (i >= 0 && j >= 0 && i < w && j < d) used[i][j] = true;
    }

    static boolean interior(int x0, int z0, int w, int d, int x, int z) {
        return x > x0 && x < x0 + w - 1 && z > z0 && z < z0 + d - 1;
    }

    /**
     * A straight four-step stair along an inner wall with its landing on the upper floor, on the first wall run whose
     * cells (and the cell where the climb starts) are all free; otherwise a ladder in a free cell against a wall.
     */
    void upstairs(int x0, int z0, int w, int d, boolean[][] used, boolean[][] hole) {
        landing = new boolean[w][d];
        int[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        int start = rnd.nextInt(4);
        for (int k = 0; k < 16; k++) {
            int corner = (start + k / 4) & 3, di = (start + k) & 3;
            int sx = corner == 0 || corner == 3 ? x0 + 1 : x0 + w - 2;
            int sz = corner == 0 || corner == 1 ? z0 + 1 : z0 + d - 2;
            int ddx = dirs[di][0], ddz = dirs[di][1];
            boolean ok = !isUsed(used, x0, z0, w, d, sx - ddx, sz - ddz) || !interior(x0, z0, w, d, sx - ddx, sz - ddz);
            // the run must hug a wall: the cell beside it on one side is the house wall
            boolean hug = ddx != 0 ? (sz == z0 + 1 || sz == z0 + d - 2) : (sx == x0 + 1 || sx == x0 + w - 2);
            if (!hug) continue;
            for (int i = 0; i <= 4 && ok; i++) {
                int x = sx + ddx * i, z = sz + ddz * i;
                if (!interior(x0, z0, w, d, x, z) || isUsed(used, x0, z0, w, d, x, z)) ok = false;
            }
            // the climb starts from inside the house or from the wall corner (stepping on from the side)
            if (!ok) continue;
            for (int i = 0; i < 4; i++) {
                int x = sx + ddx * i, z = sz + ddz * i;
                c.set(x, F + 1 + i, z, "spruce_stairs[facing=" + P.DIRS[di] + ",half=bottom,shape=straight]");
                for (int y = F + 2 + i; y <= F + 4; y++) c.air(x, y, z);
                c.air(x, F + 5, z);
                markUsed(used, x0, z0, w, d, x, z);
                hole[x - x0][z - z0] = true;
            }
            int lx = sx + ddx * 4, lz = sz + ddz * 4;
            markUsed(used, x0, z0, w, d, lx, lz);
            landing[lx - x0][lz - z0] = true;
            // keep the cell in front of the bottom step free too, when it is inside
            markUsed(used, x0, z0, w, d, sx - ddx, sz - ddz);
            return;
        }
        // small house: a ladder against a wall, in a free interior cell (never next to the door)
        for (int i = 1; i < w - 1; i++) for (int j = 1; j < d - 1; j++) {
            if (used[i][j]) continue;
            int x = x0 + i, z = z0 + j;
            int face = j == 1 ? 2 : j == d - 2 ? 0 : i == 1 ? 1 : i == w - 2 ? 3 : -1;
            if (face < 0) continue;
            for (int y = F + 1; y <= F + 5; y++) c.set(x, y, z, "ladder[facing=" + P.DIRS[face] + ",waterlogged=false]");
            used[i][j] = true;
            hole[i][j] = true;
            int fx = x + (face == 1 ? 1 : face == 3 ? -1 : 0), fz = z + (face == 2 ? 1 : face == 0 ? -1 : 0);
            markUsed(used, x0, z0, w, d, fx, fz);
            if (interior(x0, z0, w, d, fx, fz)) landing[fx - x0][fz - z0] = true;
            return;
        }
    }

    static boolean isUsed(boolean[][] used, int x0, int z0, int w, int d, int x, int z) {
        int i = x - x0, j = z - z0;
        return i < 0 || j < 0 || i >= w || j >= d || used[i][j];
    }

    /** The free interior cell against a wall farthest from the door: {x, z, facing away from that wall}. Marks it used. */
    int[] pickWallCell(int x0, int z0, int w, int d, boolean[][] used, int inX, int inZ) {
        int best = -1, bx = 0, bz = 0, bf = 0;
        for (int i = 1; i < w - 1; i++) for (int j = 1; j < d - 1; j++) {
            if (used[i][j]) continue;
            int face = j == d - 2 ? 0 : j == 1 ? 2 : i == w - 2 ? 3 : i == 1 ? 1 : -1;
            if (face < 0) continue;
            int x = x0 + i, z = z0 + j;
            int dist = Math.abs(x - inX) + Math.abs(z - inZ);
            if (dist > best) {
                best = dist;
                bx = x;
                bz = z;
                bf = face;
            }
        }
        if (best < 0) return null;
        used[bx - x0][bz - z0] = true;
        return new int[]{bx, bz, bf};
    }

    /** A bed: the head against a wall, the foot one cell into the room, both free, far from the door. {fx, fz, hx, hz, facing}. */
    int[] pickBed(int x0, int z0, int w, int d, boolean[][] used, int inX, int inZ) {
        int best = -1;
        int[] out = null;
        int[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int i = 1; i < w - 1; i++) for (int j = 1; j < d - 1; j++) {
            if (used[i][j]) continue;
            for (int f = 0; f < 4; f++) {
                int hx = x0 + i, hz = z0 + j;
                // the head's wall side is the facing direction
                if (!(f == 0 && j == 1 || f == 2 && j == d - 2 || f == 1 && i == w - 2 || f == 3 && i == 1)) continue;
                int fx = hx - dirs[f][0], fz = hz - dirs[f][1];
                if (isUsed(used, x0, z0, w, d, fx, fz) || !interior(x0, z0, w, d, fx, fz)) continue;
                int dist = Math.abs(hx - inX) + Math.abs(hz - inZ);
                if (dist > best) {
                    best = dist;
                    out = new int[]{fx, fz, hx, hz, f};
                }
            }
        }
        if (out != null) {
            used[out[0] - x0][out[1] - z0] = true;
            used[out[2] - x0][out[3] - z0] = true;
        }
        return out;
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
