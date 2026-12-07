package com.github.xandergos.terraindiffusionmc.underkingdom;

/** Ring canal with quays and cranes, the four avenues with their canal bridges, lamp posts and the occupancy raster for houses. */
final class KCity {
    final KGen g;
    final KCanvas c;
    final int F, cx, cz;
    final int side, off;
    final boolean[] occ;
    int canalDepth;

    KCity(KGen g) {
        this.g = g;
        this.c = g.c;
        F = g.F;
        cx = g.cx;
        cz = g.cz;
        side = 2 * (g.Rc + 12) + 1;
        off = g.Rc + 12;
        occ = new boolean[side * side];
    }

    boolean taken(int x, int z) {
        int i = x - cx + off, j = z - cz + off;
        return i < 0 || j < 0 || i >= side || j >= side || occ[j * side + i];
    }

    void mark(int x, int z) {
        int i = x - cx + off, j = z - cz + off;
        if (i >= 0 && j >= 0 && i < side && j < side) occ[j * side + i] = true;
    }

    /** Keeps houses out of the farm wedge. */
    void markWedge(KFarm f) {
        for (int u = -g.Rc - 10; u <= g.Rc + 10; u++) for (int v = -g.Rc - 10; v <= g.Rc + 10; v++) if (f.inWedge(u, v)) mark(cx + u, cz + v);
    }

    void markDisc(double r) {
        for (int u = -(int) r - 1; u <= r + 1; u++) for (int v = -(int) r - 1; v <= r + 1; v++) if (Math.hypot(u, v) <= r) mark(cx + u, cz + v);
    }

    void run() {
        markDisc(g.rp + 1.5);
        // wall districts and everything around the avenues
        for (int u = -g.Rc - 10; u <= g.Rc + 10; u++) {
            for (int v = -g.Rc - 10; v <= g.Rc + 10; v++) {
                double r = Math.hypot(u, v);
                if (r >= g.wallIn - 4 && KWall.alpha(u, v) <= KWall.DISTRICT + 4) mark(cx + u, cz + v);
                if (r > g.Rc - 3) mark(cx + u, cz + v);
                if ((Math.abs(u) <= 6 || Math.abs(v) <= 6) && r > g.rp) mark(cx + u, cz + v);
                if (g.canalOut > 0 && r >= g.canalIn - 4 && r <= g.canalOut + 4 && KWall.alpha(u, v) <= 42) mark(cx + u, cz + v);
            }
        }
        if (g.canalOut > 0) canal();
        avenues();
    }

    // ---- canal ----

    void canal() {
        int under = Integer.MAX_VALUE;
        int ri = g.canalIn, ro = g.canalOut;
        for (int u = -ro - 2; u <= ro + 2; u++) for (int v = -ro - 2; v <= ro + 2; v++) {
            double r = Math.hypot(u, v);
            if (r >= ri - 1 && r <= ro + 1) under = Math.min(under, g.m.underAt(cx + u, cz + v));
        }
        canalDepth = Math.max(0, Math.min(3, under - 3));
        if (canalDepth < 1) {
            g.canalOut = g.canalIn = 0;
            return;
        }
        String fluid = g.lava ? "lava" : "water";
        for (int u = -ro - 3; u <= ro + 3; u++) {
            for (int v = -ro - 3; v <= ro + 3; v++) {
                double r = Math.hypot(u, v);
                int x = cx + u, z = cz + v;
                if (r < ri - 3 || r > ro + 3) continue;
                double al = KWall.alpha(u, v);
                if (al > 41.5) continue;
                if (al > 40.0) {
                    // end of the basin: a closing wall
                    if (r >= ri - 1 && r <= ro + 1) for (int k = -canalDepth - 1; k <= 1; k++) c.set(x, F + k, z, "deepslate_bricks");
                    continue;
                }
                boolean avenue = Math.abs(u) <= 6 || Math.abs(v) <= 6;
                if (r >= ri && r <= ro) {
                    if (avenue && (Math.abs(u) <= 5 || Math.abs(v) <= 5)) continue;  // the bridge handles it
                    c.air(x, F, z);
                    for (int k = 1; k <= canalDepth; k++) c.set(x, F - k, z, fluid);
                    c.set(x, F - canalDepth - 1, z, ((x + z) & 1) == 0 ? "deepslate_bricks" : "cracked_deepslate_bricks");
                } else if (r >= ri - 1 && r < ri || r > ro && r <= ro + 1) {
                    // quay wall, weathered at the water line
                    for (int k = -canalDepth - 1; k <= 0; k++) c.set(x, F + k, z, k >= -1 ? "mossy_stone_bricks" : g.h3(x, k, z, 2) < 0.4 ? "cracked_deepslate_bricks" : "deepslate_bricks");
                    c.set(x, F + 1, z, g.lava ? "iron_bars" : "tuff_brick_slab[type=bottom]");
                } else if (r >= ri - 3 && r < ri - 1 || r > ro + 1 && r <= ro + 3) {
                    // paved quay, stepped: the row at the wall is a half block up
                    float h = g.h3(x, 0, z, 3);
                    c.set(x, F, z, h < 0.5 ? "polished_tuff" : "tuff_bricks");
                }
            }
        }
        cranes();
    }

    /** Mooring cranes on the outer quay: a post, an arm, chains and a hook with a lantern. */
    void cranes() {
        int n = 6;
        for (int k = 0; k < n; k++) {
            double th = (k + 0.5) * 2 * Math.PI / n + 0.3;
            if (Math.abs(Math.sin(th * 2)) > 0.97) continue;
            int rr = g.canalOut + 2;
            int x = cx + (int) Math.round(Math.cos(th) * rr), z = cz + (int) Math.round(Math.sin(th) * rr);
            if (Math.abs(x - cx) <= 6 || Math.abs(z - cz) <= 6) continue;
            int hgt = 8;
            for (int y = 1; y <= hgt; y++) c.set(x, F + y, z, y <= 2 ? "deepslate_brick_wall" : "stripped_dark_oak_log[axis=y]");
            // arm toward the water
            int ax = (int) Math.signum(cx - x) * 0, az = 0;
            double dxr = (cx - x), dzr = (cz - z);
            int sx, sz;
            if (Math.abs(dxr) > Math.abs(dzr)) {
                sx = (int) Math.signum(dxr);
                sz = 0;
            } else {
                sx = 0;
                sz = (int) Math.signum(dzr);
            }
            for (int i = 1; i <= 5; i++) c.set(x + sx * i, F + hgt, z + sz * i, "stripped_dark_oak_log[axis=" + (sx != 0 ? "x" : "z") + "]");
            for (int i = 1; i <= 3; i++) c.set(x + sx * 4, F + hgt - i, z + sz * 4, "iron_chain[axis=y]");
            c.set(x + sx * 4, F + hgt - 4, z + sz * 4, "lantern[hanging=true]");
            // brace
            c.set(x + sx, F + hgt - 1, z + sz, "dark_oak_stairs[facing=" + P.DIRS[sx == 1 ? 3 : sx == -1 ? 1 : sz == 1 ? 0 : 2] + ",half=top,shape=straight]");
        }
    }

    // ---- avenues ----

    void avenues() {
        for (int dir = 0; dir < 4; dir++) {
            int dx = dir == 0 ? 1 : dir == 2 ? -1 : 0, dz = dir == 1 ? 1 : dir == 3 ? -1 : 0;
            int lx = dz != 0 ? 1 : 0, lz = dx != 0 ? 1 : 0;
            int r0 = g.rp, r1 = g.wallIn + 3;
            for (int p = r0; p <= r1; p++) {
                for (int q = -4; q <= 4; q++) {
                    int x = cx + dx * p + lx * q, z = cz + dz * p + lz * q;
                    int aq = Math.abs(q);
                    boolean bridge = g.canalOut > 0 && p >= g.canalIn - 3 && p <= g.canalOut + 3 && canalDepth > 0;
                    int hump = 0;
                    if (bridge) {
                        double t = (p - (g.canalIn - 3)) / (double) (g.canalOut - g.canalIn + 6);
                        double yReal = 2.0 * 4 * t * (1 - t);
                        int s2 = (int) Math.round(yReal * 2);
                        boolean half = (s2 & 1) == 1;
                        int yTop = half ? (s2 - 1) / 2 : s2 / 2;
                        // keep the deck above the fluid: top block at yTop (h=0 is street level), half step => slab
                        for (int k = 1; k <= 3; k++) c.air(x, F + yTop + k, z);
                        if (half) c.set(x, F + yTop + 1, z, aq == 4 ? P.slab("tuff_bricks", false) : P.slab("polished_blackstone_bricks", false));
                        else c.set(x, F + yTop, z, aq == 0 ? "waxed_cut_copper" : "polished_blackstone_bricks");
                        // arch beneath
                        for (int k = yTop - 1; k >= -1 && k > yTop - 4; k--) {
                            boolean hollow = aq <= 2 && k >= -canalDepth;
                            if (!hollow) c.set(x, F + k, z, "tuff_bricks");
                        }
                        if (aq == 4) {
                            c.set(x, F + yTop + (half ? 2 : 1), z, "polished_blackstone_brick_wall");
                        }
                        continue;
                    }
                    String m = aq == 4 ? "tuff_bricks" : aq == 0 ? "waxed_cut_copper" : ((p + q) & 1) == 0 ? "polished_blackstone_bricks" : "polished_tuff";
                    c.set(x, F, z, m);
                    // lamp posts at the edges
                    if (aq == 5 && p % 9 == 4) {
                        for (int k = 1; k <= 3; k++) c.set(x, F + k, z, "polished_blackstone_brick_wall");
                        c.set(x, F + 4, z, P.lantern(false));
                    }
                }
            }
        }
    }
}
