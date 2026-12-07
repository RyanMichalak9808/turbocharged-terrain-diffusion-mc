package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The Great Cascade and Terraced Farms: one diagonal wedge of the city rises in curved terraces of mossy retaining wall.
 * Each terrace holds crop rows with an irrigation strip, lit from concealed ochre froglights behind open trapdoors. A
 * walled cascade shaft carries water down from a fissure in the cavern roof to the top terrace.
 */
final class KFarm {
    final KGen g;
    final KCanvas c;
    final KCity city;
    final int F, cx, cz, sx, sz;

    KFarm(KGen g, KCity city) {
        this.g = g;
        this.c = g.c;
        this.city = city;
        F = g.F;
        cx = g.cx;
        cz = g.cz;
        int q = (int) ((g.seed >>> 3) & 3);
        sx = (q & 1) == 0 ? 1 : -1;
        sz = (q & 2) == 0 ? 1 : -1;
    }

    boolean inWedge(int u, int v) {
        return u * sx > 0 && v * sz > 0 && KWall.alpha(u, v) >= KWall.DISTRICT + 3.5;
    }

    void run() {
        int r0 = g.rp + 5, r1 = g.Rc - 9;
        int bandW = 6;
        int top = 0;
        for (int u = -g.Rc; u <= g.Rc; u++) {
            for (int v = -g.Rc; v <= g.Rc; v++) {
                if (!inWedge(u, v)) continue;
                double r = Math.hypot(u, v);
                if (r < r0 || r > r1) continue;
                int x = cx + u, z = cz + v;
                if (city.taken(x, z) && r > g.Rc - 3) continue;
                int b = (int) ((r - r0) / bandW);
                double rr = (r - r0) - b * bandW;
                int h = 1 + 2 * b;
                top = Math.max(top, h);
                // retaining body (down to the street)
                for (int y = 1; y < h; y++) c.set(x, F + y, z, y == h - 1 && rr < 1 ? "mossy_stone_bricks" : (g.h3(x, y, z, 41) < 0.3 ? "mossy_cobblestone" : "stone_bricks"));
                int ir = (int) Math.floor(rr);
                String floor;
                if (ir == 0) floor = "moss_block";
                else if (ir == 3) floor = "stone_bricks";
                else floor = "farmland[moisture=7]";
                c.set(x, F + h, z, floor);
                for (int k = 1; k <= 3; k++) c.air(x, F + h + k, z);
                if (ir == 3) {
                    c.set(x, F + h, z, "water");
                    c.set(x, F + h - 1, z, "stone_bricks");
                } else if (ir == 0) {
                    float f = g.h3(x, h, z, 43);
                    if (f < 0.3) c.set(x, F + h + 1, z, "flowering_azalea");
                    else if (f < 0.5) c.set(x, F + h + 1, z, "azalea");
                } else {
                    String crop = ((u / 4 + v / 4) & 1) == 0 ? "wheat[age=7]" : ((u / 4 + v / 4) & 2) == 0 ? "carrots[age=7]" : "potatoes[age=7]";
                    c.set(x, F + h + 1, z, crop);
                }
                // face of the wall: concealed froglight behind an open trapdoor every few blocks
                if (rr < 1 && h > 1) {
                    int face = Math.abs(u) >= Math.abs(v) ? (u * sx > 0 ? 1 : 3) : (v * sz > 0 ? 2 : 0);
                    if ((x + z) % 5 == 0) {
                        c.set(x, F + h - 1, z, "ochre_froglight");
                    }
                }
            }
        }
        city.markWedge(this);
        cascade(r1, top);
    }

    /** A walled shaft in the outer corner of the wedge: water from the roof down to a basin on the top terrace. */
    void cascade(int r1, int topH) {
        double d = (r1 + 2) * 0.7071;
        int x0 = cx + (int) Math.round(sx * d), z0 = cz + (int) Math.round(sz * d);
        int roof = g.m.ceilY(x0, z0);
        if (roof == Integer.MAX_VALUE) roof = F + g.m.ceilMed;
        int yBase = F + topH + 1;
        // basin
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) {
            boolean rim = Math.abs(u) == 3 || Math.abs(v) == 3;
            c.set(x0 + u, yBase, z0 + v, "polished_tuff");
            if (rim) c.set(x0 + u, yBase + 1, z0 + v, "mossy_stone_bricks");
            else c.set(x0 + u, yBase + 1, z0 + v, "water");
            for (int k = 2; k <= 3; k++) c.air(x0 + u, yBase + k, z0 + v);
        }
        for (int y = F + 1; y < yBase; y++) for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) c.set(x0 + u, y, z0 + v, "stone_bricks");
        // shaft: stone walls with iron-bar windows, water inside
        for (int y = yBase + 2; y <= roof; y++) {
            for (int u = -1; u <= 1; u++) {
                for (int v = -1; v <= 1; v++) {
                    boolean inner = u == 0 && v == 0;
                    if (inner) c.set(x0, y, z0, "water");
                    else c.set(x0 + u, y, z0 + v, (y % 5 == 0 && (u == -sx || v == -sz)) ? "iron_bars" : g.h3(x0 + u, y, z0 + v, 44) < 0.35 ? "mossy_stone_bricks" : "stone_bricks");
                }
            }
        }
        // the fissure: a notch in the roof with the source
        for (int y = roof; y <= roof + 3; y++) c.set(x0, y, z0, y == roof + 3 ? "water" : "water");
        for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) c.set(x0 + u, roof + 4, z0 + v, "polished_blackstone_bricks");
        for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) c.soft(x0 + u, yBase + 2, z0 + v, "moss_carpet");
    }
}
