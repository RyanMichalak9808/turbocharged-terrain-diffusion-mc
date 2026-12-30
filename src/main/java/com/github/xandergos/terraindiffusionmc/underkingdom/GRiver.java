package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.List;

/**
 * The water road of a kingdom under the sea. On a rocky island is a cave the sea runs into; from there an underground river
 * goes down one block at a time, round and round in a square spiral, with a stair beside it all the way, to the port outside
 * the great gate. Boats float down, walkers can use the stair both ways.
 *
 * <p>The runs are listed upstream, from the port to the sea. All drops lie on straight runs, square to the current: a slanted
 * edge would let the water of one level fill up the next.</p>
 */
final class GRiver {
    static final int PORT_U = 95, PORT_V = 594, PORT_R = 44;
    private static final int MOUTH_U = 116, LINE_V = 606, HALF = 40, CENTRE_U = 200;
    /** Level stretch at both ends of a run, half width of the water, width of the stair, and how far the last run goes on at sea level. */
    private static final int REST = 16, HALF_WATER = 3, WALK = 3, CAVE = 34;

    /** One straight run: start, direction (0 toward the gate's side, 1 right, 2 back, 3 left), length, level of its start above the plaza. */
    record Run(int u, int v, int dir, int len, int y, int drops) {
        int u(int t) {
            return u + GMason.r(dir, 0, t)[0];
        }

        int v(int t) {
            return v + GMason.r(dir, 0, t)[1];
        }
    }

    /** 1 when the port lies right of the road outside the gate, -1 left; blocks between two drops. */
    final int side, step;
    final List<Run> runs = new ArrayList<>();
    /** Where the river leaves the island, local coordinates. */
    int seaU, seaV;

    /** For every fourth block along the river whether rock is wanted there; kept with the plan, see {@link #save}. */
    private java.util.BitSet risen;

    private GRiver(int side, int step) {
        this.side = side;
        this.step = step;
    }

    static GRiver find(GPlan p) {
        // only a kingdom under the sea has one; asked first above the plaza, where the terrain is known already, since every
        // look farther out costs a server without a graphics card seconds
        if (p.surface(p.cx, p.cz) > GPlan.SEA) return null;
        for (int step = 3; step <= 5; step++) for (int s = 1; s >= -1; s -= 2) {
            GRiver r = new GRiver(s, step);
            if (r.plot(p)) return r;
        }
        return null;
    }

    /**
     * What the river took from the terrain, so that a kingdom half built keeps the same river in a later version, and
     * loading one never has to ask for terrain.
     */
    static int[] save(GRiver r) {
        if (r == null) return new int[]{0};
        long[] bits = r.risen == null ? new long[0] : r.risen.toLongArray();
        int[] out = new int[2 + 2 * bits.length];
        out[0] = r.side;
        out[1] = r.step;
        for (int i = 0; i < bits.length; i++) {
            out[2 + 2 * i] = (int) bits[i];
            out[3 + 2 * i] = (int) (bits[i] >>> 32);
        }
        return out;
    }

    static GRiver load(GPlan p, int[] saved) {
        if (saved.length < 2) return null;
        GRiver r = new GRiver(saved[0], saved[1]);
        r.trace(p);
        long[] bits = new long[(saved.length - 2) / 2];
        for (int i = 0; i < bits.length; i++) bits[i] = saved[2 + 2 * i] & 0xFFFFFFFFL | (long) saved[3 + 2 * i] << 32;
        r.risen = java.util.BitSet.valueOf(bits);
        return r;
    }

    int level(Run r, int t) {
        return r.y + Math.max(0, Math.min(r.drops, Math.floorDiv(t - REST, step) + 1));
    }

    private void trace(GPlan p) {
        int top = GPlan.SEA - p.F, y = -1, u = side * MOUTH_U, v = LINE_V, k = 0;
        // upstream: right, toward +v, left, back, and round again (mirrored on the other side)
        int[] dirs = {side > 0 ? 1 : 3, 0, side > 0 ? 3 : 1, 2};
        while (y < top && k < 40) {
            int len = k == 0 ? CENTRE_U + HALF - MOUTH_U : 2 * HALF, dir = dirs[k & 3], drops = Math.min(top - y, (len - 2 * REST) / step);
            boolean last = y + drops == top;
            if (last) len = REST + drops * step + CAVE + 24;
            Run r = new Run(u, v, dir, len, y, drops);
            runs.add(r);
            y += drops;
            u = r.u(len);
            v = r.v(len);
            k++;
        }
        seaU = u;
        seaV = v;
    }

    private boolean plot(GPlan p) {
        trace(p);
        if (Math.hypot(seaU, seaV) > GPlan.REACH - 24) return false;
        // open water in front of the cave and round the island
        Run r = runs.getLast();
        for (int t = r.len - 24; t <= r.len + 16; t += 8) for (int o = -16; o <= 16; o += 16) {
            int[] q = GMason.r(r.dir, o, t);
            if (p.surface(p.x(r.u + q[0], r.v + q[1]), p.z(r.u + q[0], r.v + q[1])) > GPlan.SEA - 5) return false;
        }
        return true;
    }

    /** Whether a point (local, y above the plaza) is on the water of the river. */
    boolean on(int u, int y, int v) {
        for (Run r : runs) {
            int[] f = GMason.r(4 - r.dir, u - r.u, v - r.v);
            if (f[1] >= 0 && f[1] < r.len && Math.abs(f[0]) <= HALF_WATER + 1 && Math.abs(y - level(r, f[1])) <= 3) return true;
        }
        return false;
    }

    void layout(GPlan p) {
        island(p);
        for (int k = 0; k < runs.size(); k++) {
            Run r = runs.get(k);
            boolean last = k == runs.size() - 1;
            int from = k == 0 ? 0 : 12, to = last ? r.len - 24 : r.len - 12;
            for (int t = from; t < to; t += 24) {
                int a = t, b = Math.min(to, t + 24) - 1;
                p.add(GPart.local(p, "river", r.u, r.v, r.dir, -13, a, 13, b, false, c -> run(c, r, a, b)));
                int y0 = level(r, a), y1 = level(r, b);
                GPart q = GPart.local(p, "", r.u, r.v, r.dir, -9, a, 9, b, false, null);
                if (k > 0 || a > 24) p.hidden.add(new double[]{q.x0, q.z0, q.x1, q.z1, y0 - 4, y1 + 10, 0, 1});
            }
            if (!last) {
                int y = level(r, r.len);
                p.add(GPart.local(p, "river bend", r.u(r.len), r.v(r.len), r.dir, 14, 14, false, c -> bend(c, y)));
            }
        }
        Run sea = runs.getLast();
        p.add(GPart.local(p, "river mouth", sea.u, sea.v, sea.dir, -16, sea.len - 26, 16, sea.len + 40, false, c -> mouth(c, sea)));
        light(p, sea);
        p.add(GPart.local(p, "port", side * PORT_U, PORT_V, 0, 46, 46, true, this::port));
    }

    /** The side the stair is on: always toward the inside of the spiral. */
    private int inner() {
        return -side;
    }

    private static double wobble(GCanvas c, int u, int y, int v, int s) {
        return 2.4 * (c.p.n2(c.x(u, v) / 6.0, c.z(u, v) / 6.0 + y * 0.31, s) - 0.35);
    }

    private void run(GCanvas c, Run r, int a, int b) {
        int in = inner(), wet = HALF_WATER;
        for (int t = a; t <= b; t++) {
            int h = level(r, t), next = level(r, t + 1), walk = level(r, t + 1), prev = level(r, t + 2);
            for (int o = -13; o <= 13; o++) {
                int i = o * in; // positive on the stair's side
                double mid = i - 1.5, half = 5.5 + wobble(c, o, 0, t, 221);
                for (int y = h - 4; y <= h + 12; y++) {
                    double up = y - h, lid = 8 + wobble(c, o, 9, t, 222) - Math.pow(Math.abs(mid) / 6.5, 2) * 3;
                    boolean open = up > 0 && up <= lid && Math.abs(mid) <= half + 0.8;
                    boolean water = Math.abs(i) <= wet, path = i > wet && i <= wet + WALK;
                    if (water && y <= h && y > h - 3) c.b(o, y, t, "water[level=0]");
                    else if (water && y == h + 1 && next > h) c.b(o, y, t, "water[level=1]");
                    else if (path && y <= walk) c.b(o, y, t, y == walk ? "@floor" : "@rough");
                    else if (path && y == walk + 1 && prev > walk) c.stair(o, y, t, "polished_deepslate", 0, false);
                    else if (open || path && up > 0 && up <= 5 || water && up > 0 && up <= 6) c.e(o, y, t);
                    else if (Math.abs(mid) <= half + 4 && up <= Math.max(lid, 6) + 4 && !c.naturalAir(c.x(o, t), c.y(y), c.z(o, t))) c.b(o, y, t, stone(c, o, y, t));
                }
            }
            if (t % 9 == 4) {
                // lamps on the wall side of the stair, a crystal in the wall across the water
                int w = in * (wet + WALK + 1);
                c.b(w, walk + 1, t, "@rough");
                c.b(w, walk + 2, t, "polished_blackstone_brick_wall");
                c.lamp(w, walk + 3, t, false, false);
                if (t % 18 == 4) {
                    c.b(-in * (wet + 1), h + 1, t, "amethyst_block");
                    c.b(-in * (wet + 1), h + 2, t, "pearlescent_froglight[axis=y]");
                    c.b(-in * (wet + 1), h, t, "@wild");
                }
            }
        }
    }

    /** Rock of the deep below the sea bed, grey stone in the island. */
    private static String stone(GCanvas c, int u, int y, int v) {
        return c.y(y) > c.p.land(c.x(u, v), c.z(u, v)) - 6 ? "@isle" : "@wild";
    }

    /** A level corner: a round pool, the stair turns on its inner side. In the frame of the run that arrives; the next one leaves to the left (or the right on the mirrored side). */
    private void bend(GCanvas c, int h) {
        int turn = side > 0 ? -1 : 1;
        for (int o = -14; o <= 14; o++) for (int t = -14; t <= 14; t++) {
            int i = o * turn; // positive toward the next run
            boolean armIn = t <= 0 && Math.abs(i) <= HALF_WATER, armOut = i >= 0 && Math.abs(t) <= HALF_WATER;
            boolean round = Math.hypot(i, t) <= 7.5 && !(i > HALF_WATER && t < -HALF_WATER);
            boolean water = armIn || armOut || round;
            boolean path = !water && i > HALF_WATER && t < -HALF_WATER && (i <= HALF_WATER + WALK || t >= -HALF_WATER - WALK);
            boolean open = water || path || Math.hypot(i, t) <= 9 + wobble(c, o, 0, t, 223) && !(i > 7 && t < -7);
            if ((o == -14 || o == 14 || t == -14 || t == 14) && !water && !path) {
                // the outermost ring only closes the bend
                open = false;
            }
            for (int y = h - 4; y <= h + 13; y++) {
                double up = y - h, lid = 9 + wobble(c, o, 9, t, 222);
                if (water && y <= h && y > h - 3) c.b(o, y, t, "water[level=0]");
                else if (path && y <= h) c.b(o, y, t, y == h ? "@floor" : "@rough");
                else if (open && up > 0 && up <= lid) c.e(o, y, t);
                else if (Math.hypot(i, t) <= 13.4 || armIn || armOut || Math.min(Math.abs(i), Math.abs(t)) <= 9 && (t < 0 || i > 0)) c.b(o, y, t, stone(c, o, y, t));
            }
        }
        // a great crystal in the outer wall lights the pool
        int cu = -turn * 8, cv = 8;
        c.limb(cu, h - 2, cv, cu + turn * 2, h + 7, cv - 2, 2.2, 0.8, "light_blue_stained_glass");
        c.limb(cu, h - 2, cv, cu + turn, h + 5, cv - 1, 0.9, 0.6, "sea_lantern");
        c.b(turn * 7, h + 1, -7, "polished_blackstone_brick_wall");
        c.lamp(turn * 7, h + 2, -7, false, false);
    }

    // ---- the island ----

    /** Rock round every part of the river that lies above the sea bed, and the island over its mouth. */
    private void island(GPlan p) {
        List<double[]> spots = new ArrayList<>();
        int u0 = 9999, v0 = 9999, u1 = -9999, v1 = -9999;
        Run last = runs.getLast();
        int peak = REST + last.drops * step + 6;
        boolean ask = risen == null;
        java.util.BitSet up = ask ? new java.util.BitSet() : risen;
        int at = -1;
        for (Run r : runs) for (int t = 0; t <= (r == last ? r.len - 24 : r.len); t += 4) {
            int u = r.u(t), v = r.v(t), y = level(r, t) + p.F;
            at++;
            if (ask) up.set(at, y + 14 >= p.surface(p.x(u, v), p.z(u, v)) - 2);
            if (!up.get(at)) continue;
            boolean mount = r == last && t > peak - 26;
            spots.add(new double[]{u, v, y + (mount ? 17 : 14), mount ? 34 : 19, mount ? Math.abs(t - peak) : 0});
            u0 = Math.min(u0, u - 38);
            v0 = Math.min(v0, v - 38);
            u1 = Math.max(u1, u + 38);
            v1 = Math.max(v1, v + 38);
        }
        risen = up;
        for (int u = u0; u <= u1; u += 32) for (int v = v0; v <= v1; v += 32) {
            int a = u, b = v;
            p.add(GPart.local(p, "island", 0, 0, 0, a, b, a + 31, b + 31, false, c -> rock(c, spots, a, b)));
        }
    }

    /** The cave the sea runs into: it opens wider and wider until the island ends, deep enough for any boat. */
    private void mouth(GCanvas c, Run r) {
        int in = inner(), h = level(r, r.len), from = r.len - 26;
        for (int t = from; t <= r.len + 40; t++) for (int o = -16; o <= 16; o++) {
            int i = o * in;
            double far = Math.min(1, (t - from) / 40.0), half = HALF_WATER + 1 + 6 * far + 2 * wobble(c, o, 0, t, 224) * far, lid = 8 + 3 * far + wobble(c, o, 9, t, 230) - Math.pow(i / (half + 3), 2) * 4;
            boolean path = i > HALF_WATER && i <= HALF_WATER + WALK && t < from + 34;
            if (path) {
                c.b(o, h, t, "@floor");
                for (int y = h - 5; y < h; y++) c.b(o, y, t, "@isle");
            } else if (Math.abs(i) <= half) for (int y = h - 5; y <= h; y++) c.b(o, y, t, "water[level=0]");
            if (path || Math.abs(i) <= half) for (int y = h + 1; y <= h + Math.max(5, lid); y++) c.e(o, y, t);
        }
        for (int t = from + 4; t < from + 34; t += 9) {
            c.b(in * (HALF_WATER + WALK), h + 1, t, "cobblestone_wall");
            c.lamp(in * (HALF_WATER + WALK), h + 2, t, false, false);
        }
    }

    /** The light on top of the island, with a ladder down to the stair beside the river. */
    private void light(GPlan p, Run last) {
        int peak = REST + last.drops * step + 6, in = inner(), top = GPlan.SEA - p.F;
        int mu = last.u(peak) + GMason.r(last.dir, in, 0)[0], mv = last.v(peak) + GMason.r(last.dir, in, 0)[1];
        p.add(GPart.local(p, "island light", mu, mv, last.dir, 12, 12, false, c -> {
            // a square tower of rough stone with a fire on top, to be seen from far out
            int g = GPlan.SEA - c.p.F + 13;
            for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) if (Math.hypot(u, v) < 7.3) {
                for (int y = g - 3; y <= g; y++) c.b(u, y, v, y == g && c.rnd(u, y, v, 229) < 0.4 ? "moss_block" : "@isle");
                for (int y = g + 1; y <= g + 12; y++) c.e(u, y, v);
            }
            for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) {
                boolean wall = Math.max(Math.abs(u), Math.abs(v)) == 3;
                for (int y = g; y <= g + 11; y++) c.b(u, y, v, wall || y == g || y == g + 11 ? c.rnd(u, y, v, 225) < 0.25 ? "mossy_cobblestone" : c.rnd(u, y, v, 225) < 0.6 ? "stone_bricks" : "cobblestone" : "minecraft:air");
                if (wall) c.b(u, g + 12, v, (u + v & 1) == 0 ? "stone_bricks" : "cobblestone_wall");
            }
            for (int y = g + 1; y <= g + 2; y++) c.e(0, y, 3);
            c.box(2 * in, top - 4, 0, 2 * in, g + 11, 0, "stone_bricks");
            for (int y = top + 6; y < g; y++) for (int u = -1; u <= 1; u++) for (int v = 0; v <= 2; v++) if (u != 0 || v != 1) c.b(2 * in + u, y, 1 + v - 1, "@isle");
            c.box(2 * in, top - 4, 0, 2 * in, g + 11, 0, "stone_bricks");
            c.ladder(2 * in, top + 1, g + 11, 1, 0);
            c.box(-1, g + 12, -1, 1, g + 12, 1, "hay_block[axis=y]");
            c.b(0, g + 13, 0, "campfire[lit=true,signal_fire=true,facing=north]");
            for (int k = 0; k < 4; k++) c.lamp(3 * GCanvas.sgn(k & 1), g + 13, 3 * GCanvas.sgn(k >> 1), false, false);
            c.barrel(-2 * in, g + 1, -2, "barrel");
        }));
    }

    private static void rock(GCanvas c, List<double[]> spots, int a, int b) {
        int F = c.p.F;
        for (int u = a; u < a + 32; u++) for (int v = b; v < b + 32; v++) {
            double top = -999, wob = c.p.n2(c.x(u, v) / 11.0, c.z(u, v) / 11.0, 226), fine = c.p.n2(c.x(u, v) / 4.0, c.z(u, v) / 4.0, 227);
            for (double[] s : spots) {
                double d = Math.hypot(u - s[0], v - s[1]) + (s[3] > 20 ? 26 : 10) * (wob - 0.42) + 5 * (fine - 0.5), t = d / s[3];
                if (t >= 1.6) continue;
                top = Math.max(top, s[2] - s[4] * 0.35 - (s[3] > 20 ? 34 : 40) * Math.pow(Math.max(0, t - 0.35), 1.5) + 4 * (fine - 0.5));
            }
            int land = c.p.land(c.x(u, v), c.z(u, v)) - 3, h = (int) Math.floor(top);
            if (h <= land + 3) continue;
            for (int y = land; y <= h; y++) {
                float r = c.rnd(u, y, v, 228);
                c.b(u, y - F, v, y == h && y > GPlan.SEA + 3 && r < 0.35 ? "moss_block" : r < 0.6 ? "stone" : r < 0.8 ? "andesite" : r < 0.92 ? "cobblestone" : "tuff");
            }
        }
    }

    // ---- the port ----

    private void port(GCanvas c) {
        int s = side, pu = 9, pv = 8;
        for (int a = -40; a <= 40; a++) for (int v = -40; v <= 40; v++) {
            int u = a * s;
            double d = Math.hypot((a - pu) / 25.0, (v - pv) / 21.0), rim = (d - 1) * 22;
            if (rim < 0) {
                for (int y = -6; y <= 0; y++) c.b(u, y, v, y == -6 || y == -5 && rim > -3 ? "@rough" : y == 0 ? "minecraft:air" : "water[level=0]");
                if (d < 0.7 && Math.floorMod(a, 7) == 0 && Math.floorMod(v, 7) == 0) c.b(u, -6, v, "sea_lantern");
                for (int y = 1; y <= 9; y++) if (a > 20) c.e(u, y, v);
            } else if (rim < 5 && !(a > 25 && Math.abs(v - 12) <= 3)) {
                for (int y = -6; y < 0; y++) c.b(u, y, v, "@rough");
                c.b(u, 0, v, rim < 1.4 ? "polished_tuff" : "@floor");
                if (rim < 1.2 && Math.floorMod(a * 3 + v, 13) == 0) c.b(u, 1, v, "polished_blackstone_brick_wall");
            }
        }
        // jetties with lamps, on the side of the road
        for (int k = 0; k < 2; k++) for (int a = -17; a <= -3; a++) for (int o = 0; o <= 2; o++) {
            int v = 2 + k * 14 + o;
            c.b(a * s, 0, v, "spruce_planks");
            if (a % 4 == 0 && o != 1) for (int y = -5; y < 0; y++) c.b(a * s, y, v, "stripped_spruce_log[axis=y]");
            if (a == -3 && o != 1) {
                c.b(a * s, 1, v, "spruce_fence");
                c.lamp(a * s, 2, v, false, false);
            }
        }
        ship(c, 3 * s, 10, 0);
        ship(c, 12 * s, -3, 1);
        // warehouse, harbour master, crane, goods
        GWall.shifted(c, -30 * s, 0, 13, s > 0 ? 1 : 3, k -> {
            GMason.hall(k, 7, 8, 8, "@wall", "waxed_weathered_cut_copper", "orange_stained_glass", false);
            for (int v = -5; v <= 3; v += 4) for (int t = -1; t <= 1; t += 2) GMason.goods(k, t > 0 ? 2 : -4, 1, v, v + 6 + t);
            k.chest(0, 1, -6, 0, "base");
        });
        GWall.shifted(c, -9 * s, 0, -27, 0, k -> GHouse.dwelling(k, 5, 6, 2, GHouse.STONE, 811, "house", "villager:fisherman"));
        for (int y = 1; y <= 12; y++) c.b(-19 * s, y, -9, "stripped_dark_oak_log[axis=y]");
        for (int a = -22; a <= -8; a++) c.b(a * s, 13, -9, "stripped_dark_oak_log[axis=" + c.axis('u') + "]");
        c.b(-19 * s, 13, -9, "waxed_copper_block");
        for (int y = 4; y <= 12; y++) c.b(-8 * s, y, -9, "iron_chain[axis=y]");
        c.b(-8 * s, 3, -9, "barrel[facing=up,open=false]#plain");
        for (int k = 0; k < 4; k++) GMason.goods(c, s > 0 ? -24 : 22, 1, -14 + k * 4, k * 3);
        for (int[] l : new int[][]{{-20, -4}, {-21, 20}, {-6, -18}, {10, -19}, {24, -14}, {8, 32}}) GHouse.lampPost(c, l[0] * s, l[1], false);
    }

    /** A small cargo ship at anchor, its bow along v. */
    private static void ship(GCanvas c, int cu, int cv, int kind) {
        for (int v = -7; v <= 7; v++) {
            double w = v > 2 ? 3 - (v - 2) * 0.55 : v < -5 ? 2 : 3;
            for (int u = -3; u <= 3; u++) {
                if (Math.abs(u) > w) continue;
                boolean side = Math.abs(u) + 1 > w || v == -7;
                c.b(cu + u, -2, cv + v, side && Math.abs(v) > 5 ? "water[level=0]" : "dark_oak_planks");
                c.b(cu + u, -1, cv + v, side ? "dark_oak_planks" : "spruce_planks");
                c.b(cu + u, 0, cv + v, side ? "spruce_planks" : "minecraft:air");
                if (side && (v > 4 || v < -4)) c.b(cu + u, 1, cv + v, "spruce_slab[type=bottom]");
            }
        }
        for (int y = 0; y <= 10; y++) c.b(cu, y, cv, "stripped_spruce_log[axis=y]");
        for (int y = 4; y <= 9; y++) for (int u = -3; u <= 3; u++) if (u != 0 || y < 9) c.b(cu + u, y, cv + 1, y == 4 || y == 9 ? "stripped_spruce_log[axis=" + c.axis('u') + "]" : (y + (kind == 0 ? 0 : u)) % 2 == 0 ? "white_wool" : kind == 0 ? "red_wool" : "cyan_wool");
        c.lamp(cu, 0, cv - 6, false, false);
        c.b(cu - 1, 0, cv - 3, "barrel[facing=up,open=false]#loot/barrel");
        c.b(cu + 1, 0, cv - 3, "barrel[facing=up,open=false]#plain");
        c.b(cu + 1, 0, cv + 3, "hay_block[axis=y]");
    }
}
