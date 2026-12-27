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
                    // lamps in the bed make a water canal glow; lava does so by itself
                    boolean lamp = !g.lava && Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0;
                    c.set(x, F - canalDepth - 1, z, lamp ? "sea_lantern" : ((x + z) & 1) == 0 ? "deepslate_bricks" : "cracked_deepslate_bricks");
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
        docks();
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
                    if (aq == 4 && p % 8 == 4 && p < g.wallIn - 1) {
                        for (int k = 1; k <= 3; k++) c.set(x, F + k, z, "polished_blackstone_brick_wall");
                        c.set(x, F + 4, z, P.lantern(false));
                    }
                }
            }
        }
    }

    // ---- docks: jetties, drydock slips with ships under construction, harbour lights ----

    /** Jetties on the outer quay (only where the channel stays wide enough), eight slips cut into the inner side, lights at the basin ends. */
    void docks() {
        int cw = g.canalOut - g.canalIn + 1;
        String fluid = g.lava ? "lava" : "water";
        // jetties
        if (cw >= 5) {
            for (int deg = 3; deg < 360; deg += 9) {
                double th = Math.toRadians(deg);
                int u0 = (int) Math.round(Math.cos(th) * g.canalOut), v0 = (int) Math.round(Math.sin(th) * g.canalOut);
                double al = KWall.alpha(u0, v0);
                if (al < 12 || al > 33) continue;
                if (Math.abs(u0) <= 8 || Math.abs(v0) <= 8) continue;
                jetty(th);
            }
        }
        // harbour lights on the basin end walls
        double mid = (g.canalIn + g.canalOut) / 2.0;
        java.util.HashSet<Long> done = new java.util.HashSet<>();
        for (int u = -g.canalOut - 2; u <= g.canalOut + 2; u++) {
            for (int v = -g.canalOut - 2; v <= g.canalOut + 2; v++) {
                double r = Math.hypot(u, v), al = KWall.alpha(u, v);
                if (Math.abs(r - mid) > 0.6 || al <= 40.0 || al > 41.5) continue;
                if (!done.add((long) ((u >> 2) * 1000003L + (v >> 2)))) continue;
                for (int k = 1; k <= 7; k++) c.set(cx + u, F + k, cz + v, k <= 2 ? "deepslate_brick_wall" : "polished_blackstone_brick_wall");
                c.set(cx + u, F + 8, cz + v, "waxed_weathered_cut_copper");
                c.set(cx + u, F + 9, cz + v, P.lantern(false));
            }
        }
        // slips
        int under = canalDepth;
        int ri = g.canalIn;
        for (int q = 0; q < 4; q++) {
            int sx = (q & 1) == 0 ? 1 : -1, sz = (q & 2) == 0 ? 1 : -1;
            boolean alongX = q == 0 || q == 3;
            slip(alongX, sx, sz, (int) Math.round(ri * 0.42), fluid);
        }
    }

    void jetty(double th) {
        int lo = g.canalOut - 3, hi = g.canalOut;
        double ro = g.canalOut;
        for (int u = -hi - 2; u <= hi + 2; u++) {
            for (int v = -hi - 2; v <= hi + 2; v++) {
                double r = Math.hypot(u, v);
                if (r < lo - 0.5 || r > ro + 0.6) continue;
                double dth = Math.atan2(v, u) - th;
                dth = Math.atan2(Math.sin(dth), Math.cos(dth));
                double off = dth * r;
                if (Math.abs(off) > 1.2) continue;
                int x = cx + u, z = cz + v;
                boolean over = r < ro - 0.4;
                c.set(x, F, z, ((u + v) & 1) == 0 ? "dark_oak_planks" : "spruce_planks");
                // piles under the deck every 3 blocks
                if (over && (Math.abs(off) > 0.6) && ((int) Math.round(r) % 3 == 0)) {
                    for (int k = 1; k <= canalDepth; k++) c.set(x, F - k, z, "stripped_dark_oak_log[axis=y]");
                }
                if (r < lo + 0.6 && Math.abs(off) > 0.6) {
                    c.set(x, F + 1, z, "dark_oak_fence");
                    c.set(x, F + 2, z, P.lantern(false));
                }
            }
        }
    }

    /** A rectangular drydock cut into the inner quay with a half-built ship; (sx, sz) choose the quadrant. */
    void slip(boolean alongX, int sx, int sz, int off, String fluid) {
        int depth = Math.min(canalDepth, 3);
        int ri = g.canalIn;
        // local coordinates: a = long axis (pointing outward to the canal), b = across
        int len = 14, half = 4;
        // mouth position along the long axis at the centre line
        int aMouth = (int) Math.round(Math.sqrt(Math.max(1, (double) ri * ri - (double) off * off))) + 1;
        // check the ground
        for (int a = aMouth - len; a <= aMouth; a++) for (int b = -half - 2; b <= half + 2; b++) {
            int u = alongX ? sx * a : sz * (off + b * 0) + 0, v = alongX ? sz * (off + b) : sx * a;
            if (!alongX) {
                u = sz * (off + b);
                v = sx * a;
            }
            if (g.m.underAt(cx + u, cz + v) < depth + 2) return;
            if (Math.abs(u) <= 8 || Math.abs(v) <= 8) return;
        }
        for (int a = aMouth - len - 1; a <= aMouth; a++) {
            for (int b = -half - 1; b <= half + 1; b++) {
                int u, v;
                if (alongX) {
                    u = sx * a;
                    v = sz * (off + b);
                } else {
                    u = sz * (off + b);
                    v = sx * a;
                }
                double r = Math.hypot(u, v);
                if (r > ri - 0.5 && a < aMouth) continue;  // never overwrite the canal itself except the mouth cells
                int x = cx + u, z = cz + v;
                mark(x - 1, z - 1);
                for (int du = -2; du <= 2; du++) for (int dv = -2; dv <= 2; dv++) mark(x + du, z + dv);
                boolean sideWall = Math.abs(b) == half + 1, endWall = a == aMouth - len - 1;
                if (sideWall || endWall) {
                    for (int k = -depth - 1; k <= 1; k++) c.set(x, F + k, z, k >= 0 ? "tuff_bricks" : "mossy_stone_bricks");
                    if (k0(x, z)) c.set(x, F + 2, z, "polished_blackstone_brick_wall");
                    continue;
                }
                c.air(x, F, z);
                for (int k = 1; k <= depth; k++) c.set(x, F - k, z, fluid);
                c.set(x, F - depth - 1, z, ((x + z) & 1) == 0 ? "deepslate_bricks" : "cracked_deepslate_bricks");
                for (int y = 1; y <= 8; y++) c.air(x, F + y, z);
            }
        }
        // the ship: a keel along the long axis, ribs every two blocks, planked toward the stern
        int a0 = aMouth - len + 1, a1 = aMouth - 3;
        int L = a1 - a0 + 1;
        for (int a = a0; a <= a1; a++) {
            double t = (a - a0 + 0.5) / L;
            double w = 3.3 * Math.pow(Math.sin(Math.PI * Math.min(1, t * 1.05)), 0.55);
            int rise = (int) Math.round(1 + 3.2 * Math.pow(t, 2.0));
            for (int b = -half; b <= half; b++) {
                int u, v;
                if (alongX) {
                    u = sx * a;
                    v = sz * (off + b);
                } else {
                    u = sz * (off + b);
                    v = sx * a;
                }
                int x = cx + u, z = cz + v;
                int ab = Math.abs(b);
                if (ab == 0) c.set(x, F, z, "stripped_dark_oak_log[axis=" + (alongX ? "x" : "z") + "]");
                if (ab <= Math.round(w) && ab > 0 || ab == 0) {
                    boolean rib = (a - a0) % 2 == 0;
                    boolean planked = t < 0.55;
                    int yTop = (int) Math.round(rise * Math.min(1.0, ab / Math.max(1.0, w)) + 0.5);
                    int yBot = ab == 0 ? 0 : (int) Math.round(ab * 0.8);
                    if (ab >= Math.round(w) - 0 && ab > 0) {
                        for (int y = Math.max(1, yBot); y <= rise + 1; y++) if (rib || planked) c.set(x, F + y, z, planked ? "spruce_planks" : "dark_oak_log[axis=y]");
                    } else if (planked && ab > 0) {
                        c.set(x, F + Math.max(0, yBot - 1), z, "spruce_planks");
                    }
                }
            }
        }
        // mast with a lantern and the cranes' gantry over the mouth end
        int ma = (a0 + a1) / 2;
        for (int y = 1; y <= 9; y++) {
            int u = alongX ? sx * ma : sz * off, v = alongX ? sz * off : sx * ma;
            c.set(cx + u, F + y, cz + v, y == 9 ? P.lantern(false) : "stripped_oak_log[axis=y]");
        }
    }

    private boolean k0(int x, int z) {
        return ((x + z) & 3) == 0;
    }
}
