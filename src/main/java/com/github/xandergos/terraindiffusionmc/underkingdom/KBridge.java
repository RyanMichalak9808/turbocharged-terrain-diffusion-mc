package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The four Grand Radial Causeways: 9-wide parabolic arch bridges from the palace to the gate galleries on the axes, one at
 * each gallery floor (+G1 and +G2). Half-block steps keep them walkable, arched ribs carry the road, and brazier pillars
 * mark them every 12 blocks so they read as glowing lines from far away.
 */
final class KBridge {
    final KGen g;
    final KCanvas c;

    KBridge(KGen g) {
        this.g = g;
        this.c = g.c;
    }

    void run() {
        for (int dir = 0; dir < 4; dir++) {
            span(dir, g.G1, g.a1, 4);
            span(dir, g.G2, g.a3, 5);
        }
    }

    /** dir 0..3 = +x, +z, -x, -z. Deck surface at height h0 (above the floor Y) at both ends. */
    void span(int dir, int h0, int startR, int rise) {
        int dx = dir == 0 ? 1 : dir == 2 ? -1 : 0, dz = dir == 1 ? 1 : dir == 3 ? -1 : 0;
        int px = -dz == 0 ? 0 : 1, pz = dx == 0 ? 0 : 1;  // lateral axis
        int lx = dz != 0 ? 1 : 0, lz = dx != 0 ? 1 : 0;
        int r0 = startR + 1, r1 = g.wallIn + 3;
        int L = r1 - r0;
        rise = Math.min(rise, Math.max(1, L / 8));  // 3.22.0: short bridges stay walkable (at most half a block per step)
        for (int p = 0; p <= L; p++) {
            double t = p / (double) L;
            double yReal = h0 + rise * 4 * t * (1 - t);
            int s2 = (int) Math.round(yReal * 2);
            boolean half = (s2 & 1) == 1;
            int yTop = half ? (s2 - 1) / 2 : s2 / 2 - 1;
            double mid = 1 - 4 * t * (1 - t);
            int thick = 2 + (int) Math.round(4 * Math.pow(mid, 1.2));
            for (int q = -4; q <= 4; q++) {
                int x = g.cx + dx * (r0 + p) + lx * q, z = g.cz + dz * (r0 + p) + lz * q;
                int aq = Math.abs(q);
                // roadbed
                String top = aq == 4 ? "tuff_bricks" : aq == 0 ? "waxed_cut_copper" : (p % 4 == 0 ? "polished_blackstone_bricks" : "polished_blackstone_bricks");
                if (aq == 3 || aq == 1) top = ((p + aq) & 1) == 0 ? "polished_blackstone_bricks" : "polished_blackstone";
                if (half) c.set(x, g.F + yTop, z, aq >= 4 ? P.slab("tuff_bricks", false) : P.slab("polished_blackstone_bricks", false));
                else c.set(x, g.F + yTop, z, top);
                int under = half ? yTop - 1 : yTop - 1;
                // deck body
                c.set(x, g.F + under, z, aq >= 3 ? "tuff_bricks" : "deepslate_tiles");
                // ribs under the edges: the arch curve
                if (aq >= 3) {
                    for (int k = 2; k <= thick; k++) c.set(x, g.F + yTop - k, z, k == thick ? "polished_tuff" : "tuff_bricks");
                }
                // a middle spine rib, thinner
                if (aq == 0) for (int k = 2; k <= Math.max(2, thick - 2); k++) c.set(x, g.F + yTop - k, z, "deepslate_bricks");
                // headroom above the deck
                for (int k = 1; k <= 6; k++) if (aq < 4) c.air(x, g.F + yTop + k + (half ? 0 : 0), z);
                // parapet
                if (aq == 4) {
                    boolean pillar = (p % 12) == 6;
                    int yy = g.F + yTop + (half ? 1 : 1);
                    if (pillar) {
                        c.set(x, yy, z, "polished_blackstone_bricks");
                        c.set(x, yy + 1, z, "chiseled_polished_blackstone");
                        c.set(x, yy + 2, z, p % 24 == 6 ? "soul_campfire[lit=true]" : "campfire[lit=true]");
                    } else {
                        c.set(x, yy, z, "polished_blackstone_brick_wall");
                    }
                }
            }
            // cross arches (spandrel walls) every 9 blocks, with a round opening, between the ribs
            if (p % 9 == 4) {
                for (int q = -2; q <= 2; q++) {
                    int x = g.cx + dx * (r0 + p) + lx * q, z = g.cz + dz * (r0 + p) + lz * q;
                    for (int k = 2; k <= thick - 1; k++) {
                        boolean hole = Math.hypot(q, k - (thick + 1) / 2.0) < 1.5;
                        if (!hole) c.set(x, g.F + yTop - k, z, "tuff_bricks");
                    }
                }
            }
        }
    }
}
