package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The central citadel: an inverted-stepped palace hanging 22 blocks above the plaza from four diagonal chain trusses
 * (or, around a natural rock column, rooted on it and braced by flying buttresses), an atrium around the Forge-Sun, the
 * Sun Stair that winds up from the plaza, copper roofs and four chimneys that run to the cavern roof.
 */
final class KPalace {
    final KGen g;
    final KCanvas c;
    final int F, cx, cz, S, G1, G2, G3, a1, a3, well;
    static final int KEEL = 10;

    KPalace(KGen g) {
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
    }

    void run() {
        keel();
        story(0, G1, a1);
        story(1, G2, a3);
        roof();
        forgeSun();
        flue();
        chimneys();
        trusses();
        sunStair();
    }

    // -------------------------------------------------------------------------------------------------------------

    void keel() {
        for (int i = 0; i < KEEL; i++) {
            int h = G1 - KEEL + i;
            double ak = well + 3 + (a1 - well - 3) * (i / (double) (KEEL - 1));
            int lim = (int) Math.ceil(ak) + 1;
            for (int u = -lim; u <= lim; u++) {
                for (int v = -lim; v <= lim; v++) {
                    double rho = KShape.oct(u, v);
                    if (rho > ak || rho <= well + 0.5) continue;
                    String mat = i % 3 == 0 ? "polished_blackstone_bricks" : (rho > ak - 1.2 ? "deepslate_tiles" : "deepslate_bricks");
                    if (i == KEEL - 1) mat = "chiseled_tuff_bricks";
                    c.set(cx + u, F + h, cz + v, mat);
                }
            }
        }
        // hanging lanterns around the keel rim, warm light for the plaza
        for (int k = 0; k < 8; k++) {
            double th = k * Math.PI / 4;
            double ak = well + 3;
            int x = cx + (int) Math.round(Math.cos(th) * (ak + 1.5)), z = cz + (int) Math.round(Math.sin(th) * (ak + 1.5));
            c.soft(x, F + G1 - KEEL - 1, z, P.lantern(true));
        }
    }

    /** One story: outer facade (5 thick), hall ring, inner arcade wall, floor and ceiling slabs. */
    void story(int s, int base, int a) {
        int lim = a + 1;
        double facetLen = 2 * a * Math.tan(Math.PI / 8);
        int bays = Math.max(2, (int) Math.round(facetLen / 6.0));
        double bwE = facetLen / bays;
        for (int u = -lim; u <= lim; u++) {
            for (int v = -lim; v <= lim; v++) {
                double rho = KShape.oct(u, v);
                if (rho > a) continue;
                int x = cx + u, z = cz + v;
                int d = (int) Math.floor(a - rho + 1e-6);
                boolean inAtrium = rho <= well + 0.5;
                if (inAtrium) continue;
                // facet geometry for the facade rhythm
                double th = Math.atan2(v, u);
                int facet = (int) Math.round(th / (Math.PI / 4));
                double phi = facet * Math.PI / 4;
                double sTan = -u * Math.sin(phi) + v * Math.cos(phi);
                double tpos = ((sTan + facetLen / 2) / bwE);
                tpos = (tpos - Math.floor(tpos)) * bwE;
                boolean corner = Math.abs(sTan) > facetLen / 2 - 1.6;
                boolean pil = tpos < 2.0 || corner;
                double midW = bwE - 2.0;
                double rel = tpos - 2.0 - midW / 2;  // offset from the window axis
                boolean balcony = ((int) Math.floor((sTan + facetLen / 2) / bwE) + facet) % 2 == 0;
                for (int hl = 0; hl < S; hl++) {
                    int y = F + base + hl;
                    String mat = null;
                    boolean place = true;
                    boolean portal = (facet % 2 == 0) && Math.abs(sTan) <= 4.5 && d <= 4 && hl >= 1 && hl <= S - 2
                            && (hl <= 6 ? Math.abs(sTan) <= 4.5 : KFacade.arch(Math.abs(sTan), hl - 6, 9));
                    boolean portalFrame = (facet % 2 == 0) && Math.abs(sTan) <= 5.5 && d <= 4;
                    if (d <= 4 && portal) {
                        c.air(x, y, z);
                        continue;
                    }
                    if (d <= 4 && portalFrame && hl != 0 && hl != S - 1) {
                        c.set(x, y, z, "polished_tuff");
                        continue;
                    }
                    if (d <= 4) {
                        mat = facade(d, pil, corner, balcony, rel, midW, hl, base + hl, x, z);
                        if (mat == null) place = false;
                        if (place || (d <= 4)) {
                            if (mat == null) c.air(x, y, z);
                            else c.set(x, y, z, mat);
                        }
                        continue;
                    }
                    // interior
                    boolean innerWall = rho <= well + 3.0;
                    if (hl == 0) {
                        c.set(x, y, z, floorMat(x, z, rho));
                    } else if (hl == S - 1) {
                        c.set(x, y, z, ((x + z) & 1) == 0 ? "deepslate_tiles" : "polished_blackstone_bricks");
                    } else if (innerWall) {
                        int bin = (int) Math.floor((th + Math.PI) / (Math.PI / 8));
                        boolean opening = bin % 2 == 0 && hl <= S - 5;
                        if (opening) {
                            if (hl == 1 && rho <= well + 1.7) c.set(x, y, z, "iron_bars");
                            else c.air(x, y, z);
                        } else c.set(x, y, z, hl >= S - 4 ? "polished_tuff" : g.masonry(base + hl, x, z));
                    } else if (Math.abs(Math.abs(u) - Math.abs(v)) == 0 && rho > well + 4) {
                        // wing partitions along the diagonals, with a doorway
                        boolean door = rho > well + 5.5 && rho < well + 8.5 && hl >= 1 && hl <= 4;
                        if (door) c.air(x, y, z);
                        else c.set(x, y, z, "deepslate_bricks");
                    } else {
                        c.air(x, y, z);
                    }
                }
                // warm hanging light in the hall
                if (d >= 6 && rho > well + 4 && ((u + 40) % 6 == 0) && ((v + 40) % 6 == 0)) {
                    c.set(x, F + base + S - 2, z, P.lantern(true));
                }
            }
        }
    }

    String floorMat(int x, int z, double rho) {
        float h = g.h3(x, 3, z, 11);
        if (((x + z) & 1) == 0) return h < 0.15 ? "cracked_deepslate_tiles" : "deepslate_tiles";
        return "polished_tuff";
    }

    /** Facade block for depth d (0 outermost), or null for air. */
    String facade(int d, boolean pil, boolean corner, boolean balcony, double rel, double midW, int hl, int h, int x, int z) {
        if (hl == S - 1) {
            // cornice: projects at d 0..1 over the pilasters and the bays
            if (d <= 1) return "tuff_brick_slab[type=top]";
            return "polished_tuff";
        }
        if (hl == 0) {
            // floor slab / balcony: deeper bays get a cantilevered balcony deck
            if (d >= 3) return g.masonry(h, x, z);
            if (pil) return g.masonry(h, x, z);
            if (balcony && d <= 2) return d == 0 ? "deepslate_tile_slab[type=top]" : "polished_tuff";
            return d >= 2 ? "polished_tuff" : null;
        }
        if (pil) {
            if (hl == S - 2) return d == 0 ? "chiseled_tuff_bricks" : g.masonry(h, x, z);
            return d == 0 && !corner ? pilasterFace(h, x, z) : g.masonry(h, x, z);
        }
        // recessed bay
        if (d <= 2) {
            if (balcony && hl == 1 && d == 0) return "iron_bars";
            if (hl == S - 2 && d == 0) return null;
            return null;
        }
        // wall plane (d 3..4) with a pointed-arch window
        int w = (int) Math.max(2, Math.floor(midW - 2));
        double ox = Math.abs(rel);
        int spring = Math.max(5, S - 7);
        boolean open;
        if (hl < 2) open = false;
        else if (hl <= spring) open = ox <= w / 2.0 + 0.01;
        else {
            double hh = Math.sqrt(Math.max(0, w * w - (ox + w / 2.0) * (ox + w / 2.0)));
            open = ox <= w / 2.0 + 0.01 && (hl - spring) < hh;
        }
        if (open) {
            if (d == 4 && hl >= 2 && hl <= 3) return null;
            return null;
        }
        return (d == 3 && ox <= w / 2.0 + 1.1 && hl >= 1) ? "polished_tuff" : g.masonry(h, x, z);
    }

    String pilasterFace(int h, int x, int z) {
        float r = g.h3(x, h, z, 5);
        return h > G1 + S ? (r < 0.3 ? "polished_tuff" : "tuff_bricks") : (r < 0.2 ? "cracked_deepslate_bricks" : "deepslate_bricks");
    }

    // -------------------------------------------------------------------------------------------------------------

    void roof() {
        int rh = Math.min(9, Math.max(5, S / 2 + 1));
        int base = G3;
        for (int j = 0; j <= rh; j++) {
            int ar = a3 + 1 - j;
            int lim = ar + 1;
            for (int u = -lim; u <= lim; u++) {
                for (int v = -lim; v <= lim; v++) {
                    double rho = KShape.oct(u, v);
                    if (rho > ar || rho <= well + 0.5) continue;
                    int x = cx + u, z = cz + v;
                    boolean edge = rho > ar - 1.0;
                    if (j < rh) {
                        if (edge) {
                            int face = Math.abs(u) >= Math.abs(v) ? (u > 0 ? 3 : 1) : (v > 0 ? 0 : 2);
                            int tier = j < 3 ? 0 : j < 6 ? 1 : 2;
                            c.set(x, F + base + j, z, g.copperStairs(tier, face, false));
                        } else if (j == 0) {
                            c.set(x, F + base + j, z, "deepslate_tiles");
                        } else {
                            c.air(x, F + base + j, z);
                        }
                    } else {
                        // the crown deck with a parapet at the outer edge and around the atrium
                        boolean rim = edge || rho <= well + 1.5;
                        c.set(x, F + base + j, z, rim ? "waxed_weathered_cut_copper" : "waxed_exposed_cut_copper_slab[type=bottom]");
                        if (rim) c.set(x, F + base + j + 1, z, "polished_blackstone_brick_wall");
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------------------------------------------

    int sunY() {
        return F + G1 + S / 2 + 3;
    }

    void forgeSun() {
        int yc = sunY();
        double cr = 4.5;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dy = -7; dy <= 7; dy++) {
                for (int dz = -7; dz <= 7; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    int x = cx + dx, y = yc + dy, z = cz + dz;
                    if (d <= cr) {
                        float r = g.h3(x, y, z, 21);
                        c.set(x, y, z, d > 3.0 ? (r < 0.55 ? "magma_block" : "shroomlight") : "shroomlight");
                    } else if (d >= 5.4 && d <= 6.3) {
                        // shield: a lattice of tinted glass, open enough to let the light out
                        float r = g.h3(x, y, z, 22);
                        if (r < 0.5) c.set(x, y, z, "tinted_glass");
                    }
                }
            }
        }
        // three tilted rings
        double[][] ring = {{0, 0}, {Math.toRadians(58), 0}, {Math.toRadians(58), Math.toRadians(90)}};
        double rr = Math.min(well - 1.2, 6.8);
        for (int i = 0; i < 3; i++) {
            double tilt = ring[i][0], az = ring[i][1];
            // basis of the ring plane: e1 along (cos az, 0, sin az), e2 tilted from the other horizontal axis
            double[] e1 = {Math.cos(az), 0, Math.sin(az)};
            double[] h2 = {-Math.sin(az), 0, Math.cos(az)};
            double[] e2 = {h2[0] * Math.cos(tilt), Math.sin(tilt), h2[2] * Math.cos(tilt)};
            int n = (int) (rr * 14);
            for (int k = 0; k < n; k++) {
                double t = k * 2 * Math.PI / n;
                double px = rr * (Math.cos(t) * e1[0] + Math.sin(t) * e2[0]);
                double py = rr * (Math.cos(t) * e1[1] + Math.sin(t) * e2[1]);
                double pz = rr * (Math.cos(t) * e1[2] + Math.sin(t) * e2[2]);
                int x = cx + (int) Math.round(px), y = yc + (int) Math.round(py), z = cz + (int) Math.round(pz);
                boolean node = k % (n / 8) == 0;
                String mat = node ? "gilded_blackstone" : (k / 3) % 2 == 0 ? "waxed_cut_copper" : "polished_blackstone_bricks";
                c.set(x, y, z, mat);
                if (i == 0) c.set(x, y + 1, z, node ? "crying_obsidian" : "waxed_weathered_cut_copper");
            }
        }
    }

    /** The flue from the Forge-Sun to the cavern roof, with copper bands and a funnel into the rock. */
    void flue() {
        int yTop = ceilAt(cx, cz);
        int y0 = sunY() + 6;
        for (int y = y0; y <= yTop + 2; y++) {
            for (int u = -3; u <= 3; u++) {
                for (int v = -3; v <= 3; v++) {
                    double r = Math.hypot(u, v);
                    if (r > 3.2) continue;
                    boolean wall = r > 2.0;
                    int x = cx + u, z = cz + v;
                    int rel = y - y0;
                    if (wall) {
                        c.set(x, y, z, rel % 7 == 3 || rel % 7 == 4 ? "waxed_weathered_cut_copper" : "polished_blackstone_bricks");
                    } else if (rel == 0) {
                        c.set(x, y, z, "campfire[lit=true,signal_fire=true]");
                    } else {
                        c.air(x, y, z);
                    }
                }
            }
        }
        // funnel where the flue meets the roof
        for (int j = 0; j < 4; j++) {
            int rr = 3 + j;
            for (int u = -rr; u <= rr; u++) {
                for (int v = -rr; v <= rr; v++) {
                    double r = Math.hypot(u, v);
                    if (r > rr + 0.3 || r < rr - 1.2) continue;
                    c.set(cx + u, yTop - j, cz + v, j % 2 == 0 ? "deepslate_tiles" : "polished_blackstone_bricks");
                }
            }
        }
    }

    int ceilAt(int x, int z) {
        int cy = g.m.ceilY(x, z);
        if (cy == Integer.MAX_VALUE) cy = F + g.m.ceilMed;
        return cy;
    }

    void chimneys() {
        int o = a3 - 8;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int x0 = cx + sx * o, z0 = cz + sz * o;
                int top = ceilAt(x0, z0);
                int y0 = F + G3 + 2;
                for (int y = y0; y <= top + 2; y++) {
                    int rel = y - y0;
                    for (int u = -1; u <= 1; u++) {
                        for (int v = -1; v <= 1; v++) {
                            boolean hollow = u == 0 && v == 0;
                            if (hollow) c.air(x0, y, z0);
                            else c.set(x0 + u, y, z0 + v, rel % 6 == 4 ? "waxed_oxidized_cut_copper" : "deepslate_bricks");
                        }
                    }
                }
                // flare at the roof and a cap of smoke
                for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) c.set(x0 + u, top - 1, z0 + v, "polished_blackstone_bricks");
                c.set(x0, F + G3 + 3, z0, "campfire[lit=true]");
            }
        }
    }

    void trusses() {
        // four diagonal trusses from the upper tier to anchors in the roof
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                double r0 = a3 * 0.92;
                double x0 = cx + sx * r0 * 0.7071, z0 = cz + sz * r0 * 0.7071;
                int y0 = F + G2 + 4;
                double r1 = a3 + 18;
                double x1 = cx + sx * r1 * 0.7071, z1 = cz + sz * r1 * 0.7071;
                int y1 = ceilAt((int) Math.round(x1), (int) Math.round(z1));
                // lateral offset for the paired beams
                double tx = -sz * 0.7071, tz = sx * 0.7071;
                for (int side = -1; side <= 1; side += 2) {
                    double ox = tx * side * 3, oz = tz * side * 3;
                    KShape.line(c, x0 + ox, y0, z0 + oz, x1 + ox * 0.6, y1, z1 + oz * 0.6, "deepslate_bricks", 0);
                    KShape.line(c, x0 + ox, y0 + 1, z0 + oz, x1 + ox * 0.6, y1 + 1, z1 + oz * 0.6, "polished_blackstone_bricks", 0);
                }
                // lacing and chain hangers
                int n = 9;
                for (int i = 0; i < n; i++) {
                    double t0 = i / (double) n, t1 = (i + 1) / (double) n;
                    double ax = x0 + (x1 - x0) * t0, az = z0 + (z1 - z0) * t0, ay = y0 + (y1 - y0) * t0;
                    double bx = x0 + (x1 - x0) * t1, bz = z0 + (z1 - z0) * t1, by = y0 + (y1 - y0) * t1;
                    KShape.line(c, ax + tx * -3, ay, az + tz * -3, bx + tx * 3 * 0.6 * 1.0, by, bz + tz * 3 * 0.6, "iron_bars", 0);
                }
                // anchor plate in the rock
                int ax = (int) Math.round(x1), az = (int) Math.round(z1);
                for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) for (int y = y1 - 1; y <= y1 + 3; y++) c.set(ax + u, y, az + v, "polished_blackstone_bricks");
            }
        }
    }

    /** A spiral stair that winds around the Forge Column from the plaza up to the first palace floor. */
    void sunStair() {
        int turns = 2;
        int rise = G1;  // blocks to climb (plaza surface to the floor slab top)
        // newel column from the plaza to the underside of the Forge-Sun
        int top = sunY() - 6;
        for (int y = F + 1; y <= top; y++) {
            for (int u = -2; u <= 2; u++) {
                for (int v = -2; v <= 2; v++) {
                    double r = Math.hypot(u, v);
                    if (r > 2.3) continue;
                    int rel = y - F;
                    c.set(cx + u, y, cz + v, rel % 6 == 2 ? "waxed_weathered_cut_copper" : "polished_blackstone_bricks");
                }
            }
        }
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
            double r = Math.hypot(u, v);
            if (r <= 4.3) c.set(cx + u, F + 1, cz + v, "polished_blackstone_bricks");
            if (r <= 3.3) c.set(cx + u, F + 2, cz + v, "polished_blackstone_bricks");
        }
        // helical ramp: height by angle, one full turn per rise/turns blocks
        double turnH = rise / (double) turns;
        for (int u = -7; u <= 7; u++) {
            for (int v = -7; v <= 7; v++) {
                double r = Math.hypot(u, v);
                if (r < 3.4 || r > 5.7) continue;
                double th = Math.atan2(v, u);
                if (th < 0) th += 2 * Math.PI;
                // two turns: height from the angle plus the turn index
                for (int t = 0; t < turns; t++) {
                    int h = 1 + (int) Math.floor((th / (2 * Math.PI) + t) * turnH);
                    if (h > rise) continue;
                    int x = cx + u, z = cz + v;
                    c.set(x, F + h, z, ((u + v) & 1) == 0 ? "polished_tuff" : "tuff_bricks");
                    // balustrade on the outer edge
                    if (r > 5.0) c.set(x, F + h + 1, z, "iron_bars");
                    // support below the first steps so it reads as heavy masonry
                    if (h < 4) for (int y = F + 1; y < F + h; y++) c.set(x, y, z, "polished_tuff");
                }
            }
        }
    }
}
