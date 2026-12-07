package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * One facade rhythm for the whole city (3 blocks of relief): pilasters and corner piers project at depth 0, recessed bays
 * hold balconies at depth 0-2, and the wall plane at depth 3-4 carries tall pointed-arch windows. The ground story of
 * the ring wall is an arcade instead (a deep covered walk behind pointed arches).
 */
final class KFacade {
    private KFacade() {
    }

    /** Pointed (equilateral) arch: is the point at lateral offset {@code ox} and height {@code dy} above the spring inside an opening of width {@code w}? */
    static boolean arch(double ox, double dy, double w) {
        ox = Math.abs(ox);
        if (ox > w / 2.0 + 0.01) return false;
        double hh = Math.sqrt(Math.max(0, w * w - (ox + w / 2.0) * (ox + w / 2.0)));
        return dy < hh;
    }

    /**
     * Block of a story facade at depth {@code d} (0 outermost), bay position, and height {@code hl} within a story of
     * height {@code S}. Returns null for air.
     */
    static String story(KGen g, int d, double tpos, double bwE, boolean corner, boolean balcony, int hl, int S, int h, int x, int z) {
        boolean pil = tpos < 2.0 || corner;
        double midW = bwE - 2.0;
        double rel = tpos - 2.0 - midW / 2;
        if (hl == S - 1) {
            if (d <= 1) return "tuff_brick_slab[type=top]";
            return "polished_tuff";
        }
        if (hl == 0) {
            if (d >= 3 || pil) return g.masonry(h, x, z);
            if (balcony && d <= 2) return d == 0 ? "deepslate_tile_slab[type=top]" : "polished_tuff";
            return d >= 2 ? "polished_tuff" : null;
        }
        if (pil) {
            if (hl == S - 2) return d == 0 ? "chiseled_tuff_bricks" : g.masonry(h, x, z);
            if (d == 0 && !corner) return h > g.G1 + S ? (g.h3(x, h, z, 5) < 0.3 ? "polished_tuff" : "tuff_bricks")
                    : (g.h3(x, h, z, 5) < 0.2 ? "cracked_deepslate_bricks" : "deepslate_bricks");
            return g.masonry(h, x, z);
        }
        if (d <= 2) {
            if (balcony && hl == 1 && d == 0) return "iron_bars";
            return null;
        }
        int w = (int) Math.max(2, Math.floor(midW - 2));
        int spring = Math.max(5, S - 7);
        boolean open = hl >= 2 && (hl <= spring ? Math.abs(rel) <= w / 2.0 + 0.01 : arch(rel, hl - spring, w));
        if (open) return null;
        return (d == 3 && Math.abs(rel) <= w / 2.0 + 1.1 && hl >= 1) ? "polished_tuff" : g.masonry(h, x, z);
    }

    /** Ground-story arcade: deep arches in the recess, doors into the halls behind. */
    static String arcade(KGen g, int d, double tpos, double bwE, boolean corner, boolean door, int hl, int H, int h, int x, int z) {
        boolean pil = tpos < 2.0 || corner;
        double midW = bwE - 2.0;
        double rel = tpos - 2.0 - midW / 2;
        if (hl == H - 1) return d <= 1 ? "tuff_brick_slab[type=top]" : "polished_tuff";
        if (pil) {
            if (hl >= H - 3 && d == 0) return "chiseled_tuff_bricks";
            return g.masonry(h, x, z);
        }
        int w = (int) Math.max(3, Math.floor(midW));
        int spring = Math.max(6, H / 2 - 1);
        boolean open = hl <= spring ? Math.abs(rel) <= w / 2.0 + 0.01 : arch(rel, hl - spring, w);
        if (d <= 2) {
            if (hl == 0) return d >= 1 ? "polished_tuff" : g.masonry(h, x, z);
            return open ? null : g.masonry(h, x, z);
        }
        // wall plane behind the arcade
        if (hl == 0) return g.masonry(h, x, z);
        if (door) {
            boolean dopen = hl <= 5 ? Math.abs(rel) <= 1.6 : arch(rel, hl - 5, 3);
            if (dopen) return null;
        } else if (hl >= 3 && hl <= 7 && Math.abs(rel) <= 1.1) {
            return null;  // a window above a blank wall
        }
        return g.masonry(h, x, z);
    }
}
