package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The royal gardens and the world tree. Green is something only the crown has down here: beds of glowing flowers behind a
 * wall with a gate, fountains on the diagonals and, in the middle, a tree older than the kingdom, more than a hundred blocks
 * tall where the roof allows it, whose roots reach the walls of the dungeon.
 */
final class GGardens {
    static final int U = 180, V = 28, R = 46;

    private GGardens() {
    }

    static void layout(GPlan p) {
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int qa = a, qb = b;
            p.add(GPart.local(p, "royal gardens", U, V, 0, a == 0 ? -R - 3 : 0, b == 0 ? -R - 3 : 0, a == 0 ? -1 : R + 3, b == 0 ? -1 : R + 3, true, c -> garden(c, qa, qb)));
        }
        p.add(GPart.local(p, "garden gate", U - R, 0, 1, 9, 6, true, GGardens::gate));
        p.add(GPart.local(p, "world tree", U, V, 0, 56, 56, false, GGardens::tree));
        if (!p.lower()) return;
        // three roots that go on down to the dungeon
        for (int k = 0; k < 3; k++) {
            int level = Math.min(p.levels - 1, k), v1 = -31 + k * 30;
            double[] from = {U - 10, -8, V - 8 + k * 8}, to = {GDungeon.HALF - 9, p.dungeonFloor(level) + 5, v1};
            int n = 6;
            double[][] at = new double[n + 1][];
            for (int i = 0; i <= n; i++) {
                double t = i / (double) n, w = i == 0 || i >= n - 1 ? 0 : 1, sink = Math.pow(t, 0.75);
                at[i] = new double[]{from[0] + (to[0] - from[0]) * t, from[1] + (to[1] - from[1]) * sink + w * 6 * (p.h(k, i, 0, 211) - 0.5), from[2] + (to[2] - from[2]) * t + w * 14 * (p.h(k, i, 1, 211) - 0.5)};
            }
            at[n - 1] = new double[]{to[0] + 14, to[1] + 1, to[2]};
            for (int i = 0; i < n; i++) {
                double[] a = at[i], b = at[i + 1];
                double ra = 3.4 - 2.2 * i / n, rb = 3.4 - 2.2 * (i + 1) / n;
                p.add(GPart.local(p, "deep root", 0, 0, 0, (int) Math.min(a[0], b[0]) - 6, (int) Math.min(a[2], b[2]) - 6, (int) Math.max(a[0], b[0]) + 6, (int) Math.max(a[2], b[2]) + 6, false, c -> {
                    c.limb(a[0], a[1], a[2], b[0], b[1], b[2], ra, rb, "dark_oak_wood[axis=y]");
                    c.limb(a[0] + 1, a[1] - 1.5, a[2] + 2, b[0], b[1] - 1, b[2] + 1.5, ra * 0.5, rb * 0.6, "stripped_dark_oak_wood[axis=y]");
                }));
            }
        }
    }

    private static final String[] FLOWER = {"torchflower", "open_eyeblossom", "allium", "blue_orchid", "lily_of_the_valley", "cornflower"};

    private static void garden(GCanvas c, int qa, int qb) {
        for (int u = qa == 0 ? -R - 3 : 0; u <= (qa == 0 ? -1 : R + 3); u++) for (int v = qb == 0 ? -R - 3 : 0; v <= (qb == 0 ? -1 : R + 3); v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u);
            if (d > R + 1.5) continue;
            c.leg(u, 0, v, "cobbled_deepslate");
            boolean gate = u < 0 && Math.abs(v + V) <= 5;
            if (d > R - 1.5) {
                // the wall: a stone foot, bars between piers
                double t = a * R;
                boolean pier = Math.floorMod((int) Math.floor(t), 8) < 2;
                c.b(u, 0, v, "@rough");
                if (gate) {
                    c.b(u, 0, v, "@floor");
                    continue;
                }
                for (int y = 1; y <= (pier ? 8 : 7); y++) c.b(u, y, v, y <= 2 ? "@tuff" : pier ? "@tuff" : y == 7 ? "polished_tuff_slab[type=bottom]" : d > R - 0.5 && d < R + 0.6 ? "waxed_copper_bars" : "minecraft:air");
                if (pier && Math.floorMod((int) Math.floor(t), 8) == 0 && d < R + 0.5) c.lamp(u, 9, v, false, false);
                continue;
            }
            // paths: a ring round the tree, a ring in the middle of the beds, the way in and three more spokes
            double spoke = Math.min(Math.abs(u), Math.abs(v)), way = u < 0 ? GPlan.segment(u, v, new double[]{-R, -V, -14, -4}) : 99;
            boolean path = d < 17 || Math.abs(d - 30) < 1.8 || d > R - 4 || spoke < 1.8 || way < 3;
            double f = Math.min(Math.hypot(Math.abs(u) - 21.5, Math.abs(v) - 21.5), 99);
            if (f < 6.5) {
                fountain(c, u, v, f);
                continue;
            }
            if (path) {
                c.b(u, 0, v, d < 17 && d > 15 ? "waxed_oxidized_cut_copper" : (u + v & 1) == 0 ? "polished_tuff" : "@floor");
                continue;
            }
            boolean rim = Math.min(Math.min(Math.abs(d - 30) - 1.8, spoke - 1.8), Math.min(Math.min(d - 17, R - 4 - d), Math.min(way - 3, f - 6.5))) < 1;
            if (rim) {
                c.b(u, 0, v, "tuff_bricks");
                c.b(u, 1, v, c.rnd(u, 1, v, 212) < 0.05 ? "polished_tuff" : "polished_tuff_slab[type=bottom]");
                continue;
            }
            float r = c.rnd(u, 0, v, 212), k = c.p.n2(c.x(u, v) / 6.0, c.z(u, v) / 6.0, 213);
            c.b(u, 0, v, "grass_block[snowy=false]");
            boolean hedge = Math.floorMod((int) Math.floor(d), 9) == 4 && Math.floorMod((int) Math.floor(a * d), 11) > 2;
            if (hedge) {
                c.b(u, 1, v, "dark_oak_leaves[persistent=true,distance=7,waterlogged=false]");
                if (r < 0.75) c.b(u, 2, v, "dark_oak_leaves[persistent=true,distance=7,waterlogged=false]");
            } else if (r < 0.045) c.b(u, 0, v, "verdant_froglight[axis=y]");
            else if (r < 0.62) c.b(u, 1, v, FLOWER[(int) (k * 5.99)]);
            else if (r < 0.75) c.b(u, 1, v, "short_grass");
        }
    }

    private static void fountain(GCanvas c, int u, int v, double f) {
        boolean rim = f > 5;
        c.b(u, -1, v, "tuff_bricks");
        c.b(u, 0, v, rim ? "tuff_bricks" : f > 3.4 && f < 4.2 ? "sea_lantern" : "prismarine_bricks");
        if (rim) c.b(u, 1, v, f > 5.8 ? "tuff_brick_wall" : "polished_tuff");
        else if (f > 1.2) c.b(u, 1, v, "water[level=0]");
        if (f <= 1.2) for (int y = 1; y <= 5; y++) c.b(u, y, v, f < 0.8 ? y == 5 ? "waxed_oxidized_copper_grate" : "polished_tuff" : y == 5 || y == 1 ? "waxed_oxidized_cut_copper" : "polished_tuff");
    }

    private static void gate(GCanvas c) {
        // drawn at the point where the road from the keep meets the wall; forward leads into the garden
        for (int u = -7; u <= 7; u++) for (int v = -1; v <= 5; v++) {
            boolean tower = Math.abs(u) >= 5;
            if (!tower && (v < 1 || v > 3)) continue;
            c.leg(u, 0, v + 1, "@rough");
            for (int y = 0; y <= (tower ? 14 : 12); y++) {
                boolean open = y > 0 && Math.abs(u) <= 4 && GCanvas.arch(u, y - 1, 4, 5);
                c.b(u, y, v + 1, open ? "minecraft:air" : y == 0 ? "@floor" : y == 11 || y == 3 && tower ? "waxed_oxidized_cut_copper" : tower && y == 7 && v == 2 && Math.abs(u) == 6 ? "verdant_froglight[axis=y]" : "@tuff");
            }
            if (tower) for (int y = 15; y <= 19; y++) if (Math.max(Math.abs(Math.abs(u) - 6), Math.abs(v - 2) - 1) <= (19 - y) / 2) c.b(u, y, v + 1, "waxed_oxidized_cut_copper");
        }
    }

    // ---- the tree ----

    private static void leaf(GCanvas c, double cu, double cy, double cv, double r, double h) {
        for (int u = (int) Math.floor(cu - r); u <= Math.ceil(cu + r); u++) for (int v = (int) Math.floor(cv - r); v <= Math.ceil(cv + r); v++) for (int y = (int) Math.floor(cy - h); y <= Math.ceil(cy + h); y++) {
            double q = Math.pow((u - cu) / r, 2) + Math.pow((v - cv) / r, 2) + Math.pow((y - cy) / (y < cy ? h * 0.5 : h), 2), n = c.rnd(u, y, v, 214);
            if (q > 1.05 - 0.4 * n || c.full(u, y, v) || c.y(y) >= c.p.roof(c.x(u, v), c.z(u, v)) - 1) continue;
            c.b(u, y, v, n < 0.012 ? "shroomlight" : (n < 0.5 ? "dark_oak_leaves" : n < 0.85 ? "oak_leaves" : "jungle_leaves") + "[persistent=true,distance=7,waterlogged=false]");
            // glow berries hang from the underside
            if (q > 0.5 && y < cy && n > 0.9 && !c.full(u, y - 1, v)) {
                int len = 2 + (int) (c.rnd(u, y, v, 215) * 7);
                for (int k = 1; k <= len; k++) if (!c.full(u, y - k, v)) c.b(u, y - k, v, k == len ? "cave_vines[age=25,berries=true]" : "cave_vines_plant[berries=" + (c.rnd(u, y - k, v, 216) < 0.5) + "]");
                else {
                    if (k > 1) c.b(u, y - k + 1, v, "cave_vines[age=25,berries=true]");
                    break;
                }
            }
        }
    }

    private static void tree(GCanvas c) {
        int H = 200;
        for (int u = -6; u <= 6; u += 3) for (int v = -6; v <= 6; v += 3) H = Math.min(H, c.roof(u, v) - 5);
        H = Math.max(48, Math.min(124, H));
        String wood = "dark_oak_wood[axis=y]";
        double turn = 5.2, bend = 3.5;
        // the trunk: seven strands wound round each other, with light in the cracks between them
        double top = H * 0.72;
        for (int k = 0; k < 7; k++) {
            double a0 = k * Math.PI * 2 / 7;
            double pu = 0, pv = 0, py = -6, pr = 0;
            for (double y = -6; y <= top; y += 3) {
                double t = Math.max(0, y) / top, flare = y < 16 ? Math.pow((16 - Math.max(0, y)) / 16, 2) * 6 : 0;
                double out = 5.2 * (1 - 0.62 * t) + flare, a = a0 + t * turn, r = 3.6 * (1 - 0.55 * t);
                double u = Math.cos(a) * out + bend * Math.sin(t * 5), v = Math.sin(a) * out + bend * (Math.cos(t * 4) - 1);
                if (y > -6) c.limb(pu, py, pv, u, y, v, pr, r, k % 3 == 1 ? "dark_oak_log[axis=y]" : wood);
                pu = u;
                pv = v;
                py = y;
                pr = r;
            }
        }
        for (int y = 1; y < top; y++) {
            double t = y / top, cu = bend * Math.sin(t * 5), cv = bend * (Math.cos(t * 4) - 1);
            c.ball(cu, y, cv, 4.4 * (1 - 0.6 * t), 1, 4.4 * (1 - 0.6 * t), y % 9 < 5 ? "shroomlight" : "stripped_dark_oak_wood[axis=y]");
        }
        // roots over the ground, arching once before they go under
        for (int k = 0; k < 9; k++) {
            double a = k * Math.PI * 2 / 9 + 0.3 * c.rnd(k, 0, 0, 217), len = 15 + 7 * c.rnd(k, 1, 0, 217), kink = 0.5 * (c.rnd(k, 2, 0, 217) - 0.5);
            double u0 = Math.cos(a) * 8, v0 = Math.sin(a) * 8, u1 = Math.cos(a + kink) * len * 0.72, v1 = Math.sin(a + kink) * len * 0.72, u2 = Math.cos(a + kink * 1.6) * len, v2 = Math.sin(a + kink * 1.6) * len;
            c.limb(u0, 7, v0, u1, 1.6, v1, 2.6, 1.8, wood);
            c.limb(u1, 1.6, v1, u2, -3, v2, 1.8, 1, wood);
        }
        // the boughs
        int n = 11;
        for (int k = 0; k < n; k++) {
            double t = 0.4 + 0.55 * k / n, y = H * 0.72 * t, a = k * 2.4 + c.rnd(k, 3, 0, 217), len = 36 - 15 * Math.max(0, t - 0.6) / 0.4 + 6 * c.rnd(k, 4, 0, 217), rise = 9 + 9 * c.rnd(k, 5, 0, 217);
            double tu = bend * Math.sin(t * 5), tv = bend * (Math.cos(t * 4) - 1);
            double mu = tu + Math.cos(a) * len * 0.5, mv = tv + Math.sin(a) * len * 0.5, my = y + rise * 0.35;
            double eu = tu + Math.cos(a + 0.35) * len, ev = tv + Math.sin(a + 0.35) * len, ey = y + rise;
            c.limb(tu, y - 3, tv, mu, my, mv, 3.2, 2.2, wood);
            c.limb(mu, my, mv, eu, ey, ev, 2.2, 0.9, wood);
            for (int s = 0; s < 4; s++) {
                double b = a + (s - 1.5) * 0.75, l = 9 + 5 * c.rnd(k, 6, s, 217), su = mu + (eu - mu) * (0.1 + s * 0.27), sv = mv + (ev - mv) * (0.1 + s * 0.27), sy = my + (ey - my) * (0.1 + s * 0.27);
                double qu = su + Math.cos(b) * l, qv = sv + Math.sin(b) * l, qy = sy + 5;
                if (Math.hypot(qu, qv) > 45) continue;
                c.limb(su, sy, sv, qu, qy, qv, 1.2, 0.6, wood);
                leaf(c, qu, qy + 1, qv, 7 + 2 * c.rnd(k, 7, s, 217), 4.5);
            }
            leaf(c, eu, ey + 2, ev, 8.5, 5.5);
            leaf(c, mu, my + 6, mv, 7, 4);
        }
        // the crown
        double ku = bend * Math.sin(5), kv = bend * (Math.cos(4) - 1);
        for (int k = 0; k < 7; k++) {
            double a = k * Math.PI * 2 / 7, l = 13 + 5 * c.rnd(k, 8, 0, 217), y = top + 7 + 9 * c.rnd(k, 9, 0, 217);
            c.limb(ku, top - 4, kv, ku + Math.cos(a) * l, y, kv + Math.sin(a) * l, 2.4, 0.8, wood);
            leaf(c, ku + Math.cos(a) * l, y + 2, kv + Math.sin(a) * l, 10, 6);
        }
        c.limb(ku, top - 4, kv, ku, H - 6, kv, 2.6, 0.8, wood);
        leaf(c, ku, H - 6, kv, 11, 6);
        leaf(c, ku, top + 10, kv, 12, 7);
        // lamps on long chains below the lower boughs
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6 + 0.2;
            int u = (int) Math.round(Math.cos(a) * (14 + k % 3 * 7)), v = (int) Math.round(Math.sin(a) * (14 + k % 3 * 7)), y = 14;
            while (y < H && !c.full(u, y, v)) y++;
            if (y >= H - 4) continue;
            int low = Math.max(12, y - 14 - k % 4 * 4);
            for (int h = low + 1; h < y; h++) c.b(u, h, v, "iron_chain[axis=y]");
            c.lamp(u, low, v, k % 2 == 0, true);
        }
    }
}
