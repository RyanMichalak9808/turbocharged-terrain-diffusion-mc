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
        boolean spire = g.pillarMode;
        if (spire) {
            // the natural pillar fills the middle: hollow the atrium out of it, up through the crown
            int rh0 = Math.min(9, Math.max(5, S / 2 + 1));
            int lim = well + 2;
            for (int u = -lim; u <= lim; u++) for (int v = -lim; v <= lim; v++) {
                if (KShape.oct(u, v) > well + 0.5) continue;
                for (int y = 1; y <= G3 + rh0 + 1; y++) c.air(cx + u, F + y, cz + v);
            }
            plinth();
        } else keel();
        story(0, G1, a1);
        story(1, G2, a3);
        if (spire) terrace();
        roof();
        forgeSun();
        flue();
        chimneys();
        if (spire) buttresses();
        else {
            trusses();
            anchors();
        }
        turrets(spire);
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
        boolean rooms = KRooms.wide(g, a);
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
                    // threshold of the portals: a continuous floor from the bridge to the hall
                    if (d <= 4 && hl == 0 && facet % 2 == 0 && Math.abs(sTan) <= 4.5) {
                        c.set(x, y, z, aq(sTan));
                        continue;
                    }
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
                            if (hl == 1 && rho <= well + 1.7 && bin % 4 != 0) c.set(x, y, z, "iron_bars");
                            else c.air(x, y, z);
                        } else c.set(x, y, z, hl >= S - 4 ? "polished_tuff" : g.masonry(base + hl, x, z));
                    } else if (!rooms && Math.abs(Math.abs(u) - Math.abs(v)) == 0 && rho > well + 4) {
                        // the wings meet under a high arch as wide as the hall, so nothing stands in the way
                        double edge = Math.min(rho - (well + 3.6), a - 4.6 - rho);
                        boolean door = hl >= 1 && hl <= S - 6 + Math.min(3, (int) edge);
                        if (door) c.air(x, y, z);
                        else c.set(x, y, z, "deepslate_bricks");
                    } else {
                        c.air(x, y, z);
                    }
                }
                // warm hanging light in the hall
                if (!rooms && d >= 6 && rho > well + 4 && ((u + 40) % 6 == 0) && ((v + 40) % 6 == 0)) {
                    c.set(x, F + base + S - 2, z, P.lantern(true));
                }
                // 3.16.4: treasury chests along the hall ring (palette string without "waterlogged" marks palace loot)
                // (against the outer wall, away from the passages: in the middle of a narrow hall they were in the way)
                if (!rooms && d == 5 && Math.abs(u) > 5 && Math.abs(v) > 5 && Math.abs(Math.abs(u) - Math.abs(v)) > 2 && g.h3(x, base, z, 77) < (s == 0 ? 0.05f : 0.09f)) {
                    c.set(x, F + base + 1, z, "chest[facing=" + P.DIRS[(int) (g.h3(x, base, z, 78) * 4) & 3] + ",type=single]");
                }
            }
        }
    }

    String aq(double sTan) {
        return Math.abs(sTan) < 1.0 ? "waxed_cut_copper" : "polished_blackstone_bricks";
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
        return F + G2 + S / 2 + 4;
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
        // never breach the roof: lava and water pockets sit in the rock above the cavern
        for (int y = y0; y <= yTop - 1; y++) {
            for (int u = -3; u <= 3; u++) {
                for (int v = -3; v <= 3; v++) {
                    double r = Math.hypot(u, v);
                    if (r > 3.2) continue;
                    boolean wall = r > 2.0;
                    int x = cx + u, z = cz + v;
                    int rel = y - y0;
                    if (wall) {
                        String mat = rel % 7 == 3 || rel % 7 == 4 ? "waxed_weathered_cut_copper" : "polished_blackstone_bricks";
                        if (y == yTop - 1) c.up(x, y, z, "polished_blackstone_bricks");
                        else c.set(x, y, z, mat);
                    } else if (rel == 0) {
                        c.set(x, y, z, "campfire[lit=true,signal_fire=true]");
                    } else {
                        c.air(x, y, z);
                    }
                }
            }
        }
        c.set(cx, yTop, cz, "polished_blackstone_bricks");
        // funnel where the flue meets the roof
        for (int j = 0; j < 4; j++) {
            int rr = 3 + j;
            for (int u = -rr; u <= rr; u++) {
                for (int v = -rr; v <= rr; v++) {
                    double r = Math.hypot(u, v);
                    if (r > rr + 0.3 || r < rr - 1.2) continue;
                    String mat = j % 2 == 0 ? "deepslate_tiles" : "polished_blackstone_bricks";
                    // 3.19.0: the walls run on to the real roof; the wide rings follow it over short gaps
                    if (r > 2.0 && r <= 3.2) c.up(cx + u, yTop - j, cz + v, mat);
                    else c.flare(cx + u, yTop - j, cz + v, mat);
                }
            }
        }
    }

    int ceilAt(int x, int z) {
        int cy = g.m.ceilY(x, z);
        if (cy == Integer.MAX_VALUE) cy = F + g.m.ceilMed;
        return cy;
    }

    /** How far the four chimneys stand from both axes: inside the slope of the roof. */
    static int chimney(KGen g) {
        return Math.max(g.well + 3, Math.min(g.a3 - 8, (int) ((g.a3 - 5) / 1.4143)));
    }

    void chimneys() {
        int o = chimney(g);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int x0 = cx + sx * o, z0 = cz + sz * o;
                int top = ceilAt(x0, z0);
                int y0 = F + G3 + (KRooms.wide(g, a3) ? 1 : 2);
                for (int y = y0; y <= top - 1; y++) {
                    int rel = y - y0;
                    for (int u = -1; u <= 1; u++) {
                        for (int v = -1; v <= 1; v++) {
                            boolean hollow = u == 0 && v == 0;
                            if (hollow) c.air(x0, y, z0);
                            else c.set(x0 + u, y, z0 + v, rel % 6 == 4 ? "waxed_oxidized_cut_copper" : "deepslate_bricks");
                        }
                    }
                }
                c.up(x0, top, z0, "polished_blackstone_bricks");
                // flare at the roof and a cap of smoke
                for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) {
                    if (Math.abs(u) < 2 && Math.abs(v) < 2) c.up(x0 + u, top - 1, z0 + v, "polished_blackstone_bricks");
                    else c.flare(x0 + u, top - 1, z0 + v, "polished_blackstone_bricks");
                }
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
                double r1 = Math.min(a3 + 18, g.Rc - 8);
                double x1 = cx + sx * r1 * 0.7071, z1 = cz + sz * r1 * 0.7071;
                int y1 = ceilAt((int) Math.round(x1), (int) Math.round(z1));
                collar((int) Math.round(x1), (int) Math.round(z1), y1);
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
                for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) for (int y = y1 - 1; y <= y1 + 3; y++) {
                    if (y < y1 + 3) c.set(ax + u, y, az + v, "polished_blackstone_bricks");
                    else if (Math.abs(u) < 2 && Math.abs(v) < 2) c.up(ax + u, y, az + v, "polished_blackstone_bricks");
                    else c.flare(ax + u, y, az + v, "polished_blackstone_bricks");
                }
            }
        }
    }

    /** Eight great chains from the foot of the keel out to the ring wall, so that the keep cannot swing. */
    private void anchors() {
        for (int k = 0; k < 8; k++) {
            double th = Math.toRadians(22.5 + 45 * k), ca = Math.cos(th), sa = Math.sin(th);
            double r0 = well + 4 + (a1 - well - 3) * 0.35, r1 = g.wallIn + 0.5, y0 = G1 - KEEL + 2, y1 = G1 + 3;
            for (int s = 0; s < 2; s++) {
                // plates bolted to the keel and to the wall
                double r = s == 0 ? r0 : r1, y = s == 0 ? y0 : y1;
                for (int a = -2; a <= 2; a++) for (int h = -2; h <= 2; h++) for (int o = 0; o <= (s == 0 ? 3 : 2); o++) {
                    if (Math.abs(a) == 2 && Math.abs(h) == 2) continue;
                    int out = s == 0 ? -o : o;
                    c.set(cx + (int) Math.round(ca * (r + out) - sa * a), F + (int) Math.round(y) + h, cz + (int) Math.round(sa * (r + out) + ca * a), Math.abs(a) == 2 || Math.abs(h) == 2 ? "waxed_oxidized_cut_copper" : "polished_blackstone_bricks");
                }
            }
            int n = (int) Math.round((r1 - r0) * 2);
            for (int i = 0; i <= n; i++) {
                double t = i / (double) n, r = r0 + (r1 - r0) * t, y = y0 + (y1 - y0) * t - 3.2 * 4 * t * (1 - t) * 0.5;
                // links in turn flat and upright, each six long and closed at both ends
                int at = (int) Math.floor(r - r0), link = Math.floorMod(at, 8);
                boolean flat = link < 5, close = link == 0 || link == 4, upright = link >= 4 || link == 0, shut = link == 4 || link == 0;
                String iron = "waxed_oxidized_cut_copper", dark = "polished_deepslate";
                for (int o = -1; o <= 1; o++) {
                    int x = cx + (int) Math.round(ca * r - sa * o), z = cz + (int) Math.round(sa * r + ca * o), yy = F + (int) Math.round(y);
                    if (flat && (o != 0 || close)) c.set(x, yy, z, dark);
                    if (upright && o == 0) for (int h = -1; h <= 1; h++) if (h != 0 || shut) c.set(x, yy + h, z, h == 0 ? dark : iron);
                }
            }
        }
    }

    /** Rough rock left standing round an anchor plate, so the beams go into the roof and not into a plate stuck to it. */
    private void collar(int x0, int z0, int y1) {
        for (int u = -8; u <= 8; u++) for (int v = -8; v <= 8; v++) {
            int x = x0 + u, z = z0 + v;
            double rough = KShape.hash(x / 2, y1, z / 2, 241), r = Math.hypot(u, v) + 2.2 * (rough - 0.5);
            if (r > 7.2) continue;
            int low = y1 + 2 - (int) Math.round(Math.max(0, 7.2 - Math.max(r, 2.6)) * (0.9 + 0.5 * rough));
            for (int y = low; y <= y1 + 1; y++) {
                double m = KShape.hash(x, y, z, 242);
                String mat = m < 0.5 ? "deepslate" : m < 0.8 ? "cobbled_deepslate" : "tuff";
                if (y == y1 + 1) c.up(x, y, z, mat);
                else if (c.naturalAir(x, y, z)) c.set(x, y, z, mat);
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
        // helical ramp, three phases that all meet the opening at +x (angle 0): two turns from the plaza to the first
        // floor (G1), one turn up to the second floor (G2). Its outer edge is the atrium rim, so each landing is flush with a hall floor.
        double rimR = well + 0.5;
        int lim = well + 2;
        for (int u = -lim; u <= lim; u++) {
            for (int v = -lim; v <= lim; v++) {
                double r = Math.hypot(u, v);
                if (r < 3.4 || KShape.oct(u, v) > rimR) continue;
                double th = Math.atan2(v, u);
                if (th < 0) th += 2 * Math.PI;
                for (int t = 0; t < 4; t++) {
                    double tau = th / (2 * Math.PI) + t;
                    int h = tau < 2 ? 1 + (int) Math.floor(tau * (G1 - 1) / 2.0) : G1 + (int) Math.floor((tau - 2) * S);
                    if (h > G2) continue;
                    int x = cx + u, z = cz + v;
                    c.set(x, F + h, z, ((u + v) & 1) == 0 ? "polished_tuff" : "tuff_bricks");
                    // balustrade on the outer edge, open at the landings
                    boolean landing = Math.abs(h - G1) <= 1 || Math.abs(h - G2) <= 1;
                    if (KShape.oct(u, v) > rimR - 1.0 && !landing) c.set(x, F + h + 1, z, "iron_bars");
                    // support below the first steps so it reads as heavy masonry
                    if (h < 4) for (int y = F + 1; y < F + h; y++) c.set(x, y, z, "polished_tuff");
                }
            }
        }
        // processional passages on the first floor: from the atrium rim out through each portal on the four axes
        for (int dir = 0; dir < 4; dir++) {
            int dx = dir == 0 ? 1 : dir == 2 ? -1 : 0, dz = dir == 1 ? 1 : dir == 3 ? -1 : 0;
            int lx = dz != 0 ? 1 : 0, lz = dx != 0 ? 1 : 0;
            for (int p = well; p <= a1 + 1; p++) {
                for (int q = -2; q <= 2; q++) {
                    int x = cx + dx * p + lx * q, z = cz + dz * p + lz * q;
                    c.set(x, F + G1, z, Math.abs(q) == 0 ? "waxed_cut_copper" : "polished_blackstone_bricks");
                    for (int h = 1; h <= S - 3; h++) c.air(x, F + G1 + h, z);
                }
            }
        }
    }

    // ---- spire variant (pillar-anchored) ----

    /** Solid battered plinth that wraps the rock column up to the first floor, with four pointed gates to the well. */
    void plinth() {
        int top = G1 - 1;
        for (int h = 1; h <= top; h++) {
            double ak = a1 + Math.max(0, (G1 / 2.0 - h) / 3.0);
            int lim = (int) Math.ceil(ak) + 1;
            for (int u = -lim; u <= lim; u++) {
                for (int v = -lim; v <= lim; v++) {
                    double rho = KShape.oct(u, v);
                    if (rho > ak || rho <= well + 0.5) continue;
                    int x = cx + u, z = cz + v;
                    boolean shell = rho > ak - 3.0;
                    String mat;
                    if (shell) {
                        double th = Math.atan2(v, u);
                        boolean band = h % 6 == 5;
                        float r = g.h3(x, h, z, 8);
                        mat = band ? "polished_blackstone_bricks" : h <= 3 ? (r < 0.3 ? "cracked_deepslate_bricks" : "deepslate_bricks") : g.masonry(h, x, z);
                        if (rho > ak - 1.0 && h % 6 == 2) mat = "chiseled_deepslate";
                    } else mat = "cobbled_deepslate";
                    c.set(x, F + h, z, mat);
                }
            }
        }
        // gates on the four cardinal facets: tunnel to the well
        for (int dir = 0; dir < 4; dir++) {
            int dx = dir == 0 ? 1 : dir == 2 ? -1 : 0, dz = dir == 1 ? 1 : dir == 3 ? -1 : 0;
            int lx = dz != 0 ? 1 : 0, lz = dx != 0 ? 1 : 0;
            for (int p = well; p <= a1 + 4; p++) {
                for (int q = -3; q <= 3; q++) {
                    for (int h = 1; h <= 9; h++) {
                        boolean open = KFacade.arch(Math.abs(q), h - 1, 7) && Math.abs(q) <= 2;
                        int x = cx + dx * p + lx * q, z = cz + dz * p + lz * q;
                        if (open) c.air(x, F + h, z);
                        else if (Math.abs(q) == 3 && h <= 8 && p >= a1 - 2) c.set(x, F + h, z, "polished_tuff");
                    }
                }
                for (int q = -2; q <= 2; q++) c.set(cx + dx * p + lx * q, F, cz + dz * p + lz * q, ((p + q) & 1) == 0 ? "polished_blackstone_bricks" : "polished_tuff");
            }
        }
    }

    /** Parapet and paving on the ledge where the wide lower tier is left open under the narrower one. */
    void terrace() {
        int y = F + G2;
        int lim = a1 + 1;
        for (int u = -lim; u <= lim; u++) {
            for (int v = -lim; v <= lim; v++) {
                double rho = KShape.oct(u, v);
                if (rho > a1 || rho <= a3 + 0.3) continue;
                int x = cx + u, z = cz + v;
                boolean gap = Math.abs(u) <= 4 || Math.abs(v) <= 4;  // the causeways cross the ledge here
                if (gap) continue;
                if (rho > a1 - 1.0) c.set(x, y, z, "polished_blackstone_brick_wall");
                else if (((u + v) & 7) == 0 && rho < a1 - 2) c.set(x, y, z, P.lantern(false));
            }
        }
    }

    /** Eight curved flying buttresses from outer piers to the lower tier's corners. */
    void buttresses() {
        for (int k = 0; k < 8; k++) {
            double th = Math.toRadians(22.5 + 45 * k);
            double ca = Math.cos(th), sa = Math.sin(th);
            double R0 = a1 * 1.0824 + 8, ra = a1 * 1.0824 - 1;
            int yTopPier = G1 + 5;
            int y1 = G2 - 2;
            // pier
            int px = cx + (int) Math.round(ca * R0), pz = cz + (int) Math.round(sa * R0);
            for (int y = 0; y <= yTopPier; y++) {
                double ph = y / (double) yTopPier;
                int rr = ph < 0.35 ? 2 : 1;
                for (int a = -rr; a <= rr; a++) for (int b = -rr; b <= rr; b++) c.down(px + a, F + y, pz + b, y % 5 == 4 ? "polished_blackstone_bricks" : (y < 4 ? "deepslate_bricks" : "deepslate_bricks"));
            }
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) c.set(px + a, F + yTopPier + 1, pz + b, "chiseled_deepslate");
            c.set(px, F + yTopPier + 2, pz, "polished_blackstone_brick_wall");
            c.set(px, F + yTopPier + 3, pz, P.lantern(false));
            // flyer
            double tx = -sa, tz = ca;
            int n = (int) (Math.abs(R0 - ra) * 4);
            for (int i = 0; i <= n; i++) {
                double t = i / (double) n;
                double r = R0 - (R0 - ra) * t;
                double y = yTopPier + 1 + (y1 - yTopPier - 1) * Math.pow(t, 1.8);
                for (int w = -1; w <= 1; w++) {
                    int x = cx + (int) Math.round(ca * r + tx * w), z = cz + (int) Math.round(sa * r + tz * w);
                    int yy = F + (int) Math.round(y);
                    String top = w == 0 ? "polished_tuff" : "tuff_bricks";
                    c.set(x, yy, z, top);
                    c.set(x, yy - 1, z, "deepslate_bricks");
                    if (Math.abs(w) == 1) c.set(x, yy + 1, z, "polished_blackstone_brick_wall");
                }
            }
        }
    }

    /** Corbelled, conical-roofed turrets on the eight corners of the top tier. */
    void turrets(boolean spire) {
        double R = a3 * 1.0824 - 1.5;
        for (int k = 0; k < 8; k++) {
            double th = Math.toRadians(22.5 + 45 * k);
            int tx = cx + (int) Math.round(Math.cos(th) * R), tz = cz + (int) Math.round(Math.sin(th) * R);
            int lim = ceilAt(tx, tz) - F - 4;
            int base = G2 + (spire ? 0 : -3);
            int rh = Math.min(9, Math.max(5, S / 2 + 1));
            int shaftTop = Math.min(G3 + rh + 6, lim - 9);
            int coneH = Math.min(12, lim - shaftTop - 1);
            if (shaftTop <= base + 4 || coneH < 4) continue;
            for (int y = base; y <= shaftTop; y++) {
                int rel = y - base;
                double rad = (!spire && rel < 3) ? 1.2 + rel * 0.6 : 2.6;
                for (int a = -4; a <= 4; a++) {
                    for (int b = -4; b <= 4; b++) {
                        double r = Math.hypot(a, b);
                        if (r > rad) continue;
                        int x = tx + a, z = tz + b;
                        boolean wall = r > rad - 1.1 || rel < 3;
                        if (wall) {
                            String m = rel % 7 == 6 ? "waxed_weathered_cut_copper" : (y > F + G3 ? "polished_tuff" : g.masonry(y, x, z));
                            boolean slit = rel % 6 == 3 && (a == 0 && Math.abs(b) >= 2 || b == 0 && Math.abs(a) >= 2);
                            if (slit) c.air(x, F + y, z);
                            else c.set(x, F + y, z, m);
                        } else if (rel % 6 == 0) {
                            c.set(x, F + y, z, "polished_tuff");
                        } else {
                            c.air(x, F + y, z);
                        }
                    }
                }
                if (rel % 6 == 4) c.set(tx, F + y, tz, P.lantern(true));
            }
            // cone
            for (int j = 0; j < coneH; j++) {
                double rad = 3.5 * Math.pow(1 - j / (double) coneH, 0.85);
                for (int a = -5; a <= 5; a++) {
                    for (int b = -5; b <= 5; b++) {
                        if (Math.hypot(a, b) > rad) continue;
                        c.set(tx + a, F + shaftTop + 1 + j, tz + b, j % 3 == 2 ? "waxed_oxidized_cut_copper" : "waxed_weathered_cut_copper");
                    }
                }
            }
            c.set(tx, F + shaftTop + 1 + coneH, tz, "lightning_rod");
        }
    }
}
