package com.github.xandergos.terraindiffusionmc.underkingdom;

/** Levels the city ground, lays the plaza and the roads. */
final class KGround {
    final KGen g;
    final KCanvas c;

    KGround(KGen g) {
        this.g = g;
        this.c = g.c;
    }

    void run() {
        int R = g.Rc;
        for (int dx = -R - 2; dx <= R + 2; dx++) {
            for (int dz = -R - 2; dz <= R + 2; dz++) {
                int x = g.cx + dx, z = g.cz + dz;
                double r = Math.hypot(dx, dz);
                if (r > R + 1) continue;
                int fy = g.m.floorY(x, z);
                if (fy == Integer.MIN_VALUE) continue;
                // ground above the city floor is cut away; ground below is filled up to it
                for (int y = g.F + 1; y <= fy; y++) c.air(x, y, z);
                if (fy < g.F) c.down(x, g.F, z, ground(x, z, r));
                else c.set(x, g.F, z, ground(x, z, r));
            }
        }
    }

    String ground(int x, int z, double r) {
        int dx = x - g.cx, dz = z - g.cz;
        if (r <= g.rp) return plaza(dx, dz, r);
        float h = g.h3(x, 0, z, 7);
        return h < 0.5 ? "tuff_bricks" : h < 0.7 ? "polished_tuff" : h < 0.85 ? "cracked_deepslate_bricks" : "deepslate_bricks";
    }

    /** The Forge Plaza: a sun disc of radial rays in blackstone and tuff, copper inlay rings, a copper-lit core. */
    String plaza(int dx, int dz, double r) {
        double th = Math.atan2(dz, dx);
        int rays = 16;
        double sector = (th + Math.PI) / (2 * Math.PI) * rays;
        boolean ray = ((int) Math.floor(sector)) % 2 == 0;
        int ring = (int) Math.floor(r);
        if (r < g.well + 1) return (ring % 2 == 0) ? "waxed_cut_copper" : "polished_blackstone_bricks";
        if (ring == g.well + 1 || ring == g.rp - 1) return "waxed_weathered_cut_copper";
        if (ring == g.rp - 4 || ring == g.well + 6) return "gilded_blackstone";
        if (r < g.well + 6) return ray ? "polished_blackstone_bricks" : "tuff_bricks";
        return ray ? "polished_tuff" : "polished_blackstone_bricks";
    }
}
