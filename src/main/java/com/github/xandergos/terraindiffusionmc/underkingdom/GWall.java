package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The outer wall: one ring at a fixed radius with its walkway at one level all the way round, cut into arcs that are
 * built on their own. An arc writes only the columns whose angle it owns, so neighbours meet without gap or overlap.
 * Towers stand on the joints and the great gate fills the arc left open for it.
 */
final class GWall {
    static final int ARCS = 48, TOWERS = 24;
    static final int IN = -5, OUT = 5, W = GPlan.WALK;
    /** Half width of the gatehouse. */
    static final int GATE_U = 36;

    private GWall() {
    }

    static void layout(GPlan p) {
        int R = p.Rw;
        for (int i = 0; i < ARCS; i++) {
            double a0 = 2 * Math.PI * i / ARCS, a1 = 2 * Math.PI * (i + 1) / ARCS;
            double u0 = 1e9, u1 = -1e9, v0 = 1e9, v1 = -1e9;
            for (int k = 0; k <= 8; k++) for (int s = -1; s <= 1; s += 2) {
                double a = a0 + (a1 - a0) * k / 8, r = R + s * 11;
                u0 = Math.min(u0, Math.sin(a) * r);
                u1 = Math.max(u1, Math.sin(a) * r);
                v0 = Math.min(v0, Math.cos(a) * r);
                v1 = Math.max(v1, Math.cos(a) * r);
            }
            int arc = i;
            p.add(GPart.local(p, "wall arc", 0, 0, 0, (int) Math.floor(u0) - 1, (int) Math.floor(v0) - 1, (int) Math.ceil(u1) + 1, (int) Math.ceil(v1) + 1, false, c -> arc(c, arc)));
        }
        for (int k = 1; k < TOWERS; k++) {
            double a = 2 * Math.PI * k / TOWERS;
            boolean great = k % 3 == 0;
            int tu = (int) Math.round(Math.sin(a) * R), tv = (int) Math.round(Math.cos(a) * R), n = k;
            p.add(GPart.local(p, great ? "great watchtower" : "wall tower", tu, tv, 0, 18, 18, false, c -> tower(c, tu, tv, great, n)));
        }
        p.add(GPart.local(p, "great gate", 0, R, 0, -GATE_U - 1, -24, GATE_U + 1, 36, false, GWall::gate));
        // lone watchtowers on the open ground
        int[][] posts = {{104, 268}, {-262, 100}, {262, -60}, {62, -258}, {-60, -258}};
        for (int[] t : posts) p.add(GPart.local(p, "watchtower", t[0], t[1], 0, 12, 12, true, c -> outpost(c)));
    }

    // ---- wall ----

    static void arc(GCanvas c, int arc) {
        GPlan p = c.p;
        int R = p.Rw;
        double a0 = 2 * Math.PI * arc / ARCS, a1 = 2 * Math.PI * (arc + 1) / ARCS;
        int lo = R - 11, hi = R + 12;
        double mid = (a0 + a1) / 2;
        int cu = (int) Math.round(Math.sin(mid) * R), cv = (int) Math.round(Math.cos(mid) * R);
        for (int u = cu - 40; u <= cu + 40; u++) for (int v = cv - 40; v <= cv + 40; v++) {
            double r = Math.hypot(u, v);
            if (r < lo || r > hi) continue;
            double a = Math.atan2(u, v);
            if (a < 0) a += 2 * Math.PI;
            if (Math.min(ARCS - 1, (int) (a / (2 * Math.PI) * ARCS)) != arc) continue;
            if (v > 0 && Math.abs(u) <= GATE_U) continue;
            column(c, u, v, r - R, a);
        }
    }

    /** Bays per full circle; each bay is a buttress and a recessed blind arch. */
    static final int BAYS = 192;

    /** One column of the wall; {@code d} is the distance outward from its centre line. */
    private static void column(GCanvas c, int u, int v, double d, double a) {
        double bay = a / (2 * Math.PI) * BAYS;
        double t = (bay - Math.floor(bay)) * (2 * Math.PI * c.p.Rw / BAYS);
        double len = 2 * Math.PI * c.p.Rw / BAYS;
        boolean pier = t < 3;
        double off = t - 3 - (len - 3) / 2;
        int g = c.ground(u, v);
        int id = (int) Math.floor(d);
        double foot = d > 0 ? 1.0 : 0.6;
        for (int y = g - 2; y <= W; y++) {
            double batter = foot * 4 * Math.max(0, 1 - Math.max(0, y) / 16.0);
            double out = OUT + batter + (pier ? 2 : 0), in = IN - batter - (pier ? 1.5 : 0);
            if (d > out || d < in) continue;
            // blind arches between the buttresses
            boolean niche = !pier && y > 5 && y < 28 && (d > OUT - 0.8 && d > 0 || d < IN + 0.8 && d < 0) && GCanvas.arch(off, y - 6, (len - 3) / 2 - 1, 13);
            if (niche && y > 17) continue;
            String m = y == 16 || y == 31 ? "polished_tuff" : y == 30 ? "chiseled_deepslate" : niche ? "tuff_bricks" : y < 5 ? "@rough" : "@wall";
            // tall lights in the back of every blind arch, warm toward the kingdom and pale toward the outside, and one low in each buttress
            boolean slit = !pier && Math.abs(off) < 1.1 && y > 18 && y < 25 && (d > OUT - 1.9 && d <= OUT - 0.8 || d < IN + 1.9 && d >= IN + 0.8);
            if (slit) m = d > 0 ? y == 18 || y == 24 ? "polished_blackstone" : "sea_lantern" : "shroomlight";
            if (pier && Math.abs(t - 1.5) < 0.6 && (y == 9 || y == 10) && (d > out - 1.1 || d < in + 1.1)) m = d > 0 ? "sea_lantern" : "shroomlight";
            c.b(u, y, v, m);
        }
        // walkway and parapets on corbels
        if (d >= IN - 2 && d <= OUT + 3) {
            c.b(u, W, v, Math.abs(d) < 1 ? "polished_blackstone_bricks" : "polished_deepslate");
            if (d > OUT + 1 || d < IN - 1) c.b(u, W - 1, v, P.slab("deepslate_bricks", true));
            else if (d > OUT || d < IN) c.b(u, W - 1, v, "deepslate_bricks");
            for (int y = W + 1; y <= W + 5; y++) c.e(u, y, v);
            boolean outer = d > OUT + 1.5, inner = d < IN - 0.9;
            if (outer) {
                boolean merlon = (int) Math.floor(t / 2.8) % 2 == 0;
                c.b(u, W + 1, v, "deepslate_bricks");
                if (merlon) {
                    c.b(u, W + 2, v, "deepslate_bricks");
                    c.b(u, W + 3, v, "polished_blackstone_brick_slab[type=bottom]");
                }
            } else if (inner) {
                c.b(u, W + 1, v, "deepslate_brick_wall");
            }
        }
        // soul lanterns: on the merlon of every second bay and hanging under the corbels of the inner side
        if (pier && Math.abs(t - 1.5) < 0.5) {
            if (Math.floorMod((int) bay, 2) == 0 && id == IN - 2) c.lamp(u, W + 2, v, true, false);
            if (id == OUT + 1 && Math.floorMod((int) bay, 2) == 1) c.lamp(u, W + 1, v, true, false);
        }
    }

    // ---- towers on the wall ----

    static final double TR = 8.4, GR = 11.4;

    static void tower(GCanvas c, int tu, int tv, boolean great, int n) {
        double R = great ? GR : TR;
        int top = great ? 66 : 50;
        double back = Math.atan2(-tv, -tu);
        int g = c.ground(0, 0);
        int ri = (int) Math.floor(R + 5);
        for (int u = -ri; u <= ri; u++) for (int v = -ri; v <= ri; v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u);
            double rel = Math.abs(Math.atan2(Math.sin(a - back), Math.cos(a - back)));
            // the walkway runs through at right angles to the way back to the city
            double along = Math.abs(rel - Math.PI / 2);
            for (int y = g - 3; y <= top; y++) {
                double out = R + 3.2 * Math.max(0, 1 - Math.max(0, y) / 14.0);
                if (d > out) break;
                boolean shell = d > R - 2.6;
                if (!shell && y > 0) {
                    c.e(u, y, v);
                    continue;
                }
                double lat = d * Math.sin(Math.min(rel, Math.PI / 2)), side = d * Math.sin(Math.min(along, Math.PI / 2));
                boolean door = y >= 1 && GCanvas.arch(lat, y - 1, 1.4, 2) && rel < 1;
                boolean pass = y > W && GCanvas.arch(side, y - W - 1, 1.4, 2) && along < 1;
                double slit = a * 4 / Math.PI + 0.5;
                boolean window = y > 6 && y % 9 >= 3 && y % 9 <= 5 && Math.abs(slit - Math.rint(slit)) < 0.09 && along > 0.4;
                if (door || pass) c.e(u, y, v);
                else if (window && d > R - 1.6) c.b(u, y, v, "light_blue_stained_glass");
                else if (window) c.e(u, y, v);
                else c.b(u, y, v, y <= 0 ? "@floor" : y % 18 == 0 ? "polished_tuff" : y % 18 == 17 ? "chiseled_tuff_bricks" : y < 5 ? "@rough" : "@wall");
            }
        }
        // the stair winds from the ground through the walkway level to the top
        double ri2 = R - 2.6;
        c.ring(0, 1, top - 1, 0, -1, 1.1, "polished_blackstone_bricks");
        double turn = Math.atan2(-tu, tv) / (2 * Math.PI);
        // one full turn is a whole number of blocks and the walkway level is reached exactly at the passage
        c.spiral(0, 0, 1.1, ri2, 0, W, W / 4.0, turn, "polished_tuff");
        landing(c, 0, 0, ri2, W, turn);
        c.spiral(0, 0, 1.1, 3.3, W, top, (top - W) / 2.0, turn, "polished_tuff");
        for (int y = 5; y < top - 2; y += 6) {
            int k = y / 6 & 3;
            if (y + 4 != W && y + 3 != W) c.lamp(new int[]{1, 0, -1, 0}[k] * 2, y + 3, new int[]{0, 1, 0, -1}[k] * 2, true, true);
            if (y + 4 != W && y + 3 != W) c.b(new int[]{1, 0, -1, 0}[k] * 2, y + 4, new int[]{0, 1, 0, -1}[k] * 2, "polished_blackstone_brick_slab[type=top]");
        }
        crown(c, R, top, great, turn, 3.4);
        // a guard's chest on the walkway landing
        int cu = (int) Math.round(Math.cos(back) * (R - 3.2)), cv = (int) Math.round(Math.sin(back) * (R - 3.2));
        c.b(cu, W, cv, "polished_tuff");
        c.chest(cu, W + 1, cv, 0, great || n % 2 == 0 ? "watch" : "tower");
        for (int k = 1; k <= 3; k++) if (k > 1) c.e(cu, W + k, cv);
    }

    /** The open top: a fighting deck on corbels, merlons, and a great bowl of soul fire on eight pillars. */
    static void crown(GCanvas c, double R, int top, boolean great, double turn, double well) {
        double o = R + 2.4;
        c.ring(0, top - 3, top - 3, 0, R - 1, R + 0.8, "polished_deepslate");
        c.ring(0, top - 2, top - 2, 0, R - 1, R + 1.6, "polished_deepslate");
        c.ring(0, top - 1, top - 1, 0, R - 1, o, "deepslate_bricks");
        c.ring(0, top, top, 0, well, o, "@floor");
        sector(c, 0, 0, 1.1, well, top, turn, 0.52);
        for (int u = -14; u <= 14; u++) for (int v = -14; v <= 14; v++) {
            double d = Math.hypot(u, v);
            if (d > o || d < o - 1.3) continue;
            double s = (Math.atan2(v, u) + Math.PI) * o / 2.4;
            c.b(u, top + 1, v, "deepslate_bricks");
            if (((int) Math.floor(s) & 1) == 0) {
                c.b(u, top + 2, v, "deepslate_bricks");
                c.b(u, top + 3, v, "polished_blackstone_brick_slab[type=bottom]");
            }
        }
        // the bowl stands over the stair on pillars
        int h = top + 7;
        double br = great ? 5.6 : 4.6, pr = br - 0.4;
        for (int k = 0; k < 8; k++) {
            int u = (int) Math.round(Math.cos(k * Math.PI / 4) * pr), v = (int) Math.round(Math.sin(k * Math.PI / 4) * pr);
            for (int y = top + 1; y < h; y++) c.b(u, y, v, "polished_blackstone_brick_wall");
        }
        bowl(c, 0, h, 0, br, great ? 7 : 5);
    }

    /** The floor of a level the stair passes: solid on the first part of the turn above it, open over the flight that arrives. */
    static void landing(GCanvas c, int cu, int cv, double r, int y, double turn) {
        sector(c, cu, cv, 1.1, r, y, turn, 0.56);
    }

    private static void sector(GCanvas c, int cu, int cv, double in, double out, int y, double turn, double part) {
        int k = (int) Math.ceil(out);
        for (int u = -k; u <= k; u++) for (int v = -k; v <= k; v++) {
            double d = Math.hypot(u, v), a = Math.atan2(v, u) / (2 * Math.PI) - turn;
            a -= Math.floor(a);
            if (d > in && d <= out && a < part) c.b(cu + u, y, cv + v, "@floor");
        }
    }

    /** A bowl of soul fire; its flames are glass and froglight tongues above the living fire. */
    static void bowl(GCanvas c, int cu, int y, int cv, double r, int flame) {
        c.ring(cu, y - 1, y - 1, cv, -1, r - 1.5, "polished_blackstone_bricks");
        c.ring(cu, y, y, cv, -1, r - 0.4, "@black");
        c.ring(cu, y + 1, y + 1, cv, r - 1.2, r + 0.4, "waxed_oxidized_cut_copper");
        c.ring(cu, y + 1, y + 1, cv, -1, r - 1.2, "soul_sand");
        c.ring(cu, y + 2, y + 2, cv, -1, r - 1.2, "soul_fire");
        for (int k = 0; k < 4; k++) {
            int u = cu + (int) Math.round(Math.cos(k * Math.PI / 2 + 0.785) * (r + 0.6)), v = cv + (int) Math.round(Math.sin(k * Math.PI / 2 + 0.785) * (r + 0.6));
            c.b(u, y + 1, v, "waxed_oxidized_cut_copper");
            c.b(u, y + 2, v, "waxed_weathered_cut_copper");
            c.b(u, y + 3, v, "lightning_rod[facing=up]");
        }
        for (int k = 0; k <= flame; k++) {
            double fr = (r - 2.2) * (1 - k / (double) (flame + 1)) * (k == 0 ? 0.8 : 1);
            for (int u = -5; u <= 5; u++) for (int v = -5; v <= 5; v++) {
                double d = Math.hypot(u, v);
                if (d > fr) continue;
                c.b(cu + u, y + 2 + k, cv + v, d < fr - 1.1 ? "sea_lantern" : k < flame / 2 ? "light_blue_stained_glass" : "cyan_stained_glass");
            }
        }
    }

    /** A free-standing watchtower: slim, stepped, with its own bowl of soul fire. */
    static void outpost(GCanvas c) {
        int g = c.ground(0, 0);
        c = c.shift(0, g, 0, 0);
        double R = 6.4;
        int top = 40;
        for (int u = -11; u <= 11; u++) for (int v = -11; v <= 11; v++) {
            double d = Math.hypot(u, v);
            for (int y = -5; y <= top; y++) {
                double out = R + 3.5 * Math.max(0, 1 - Math.max(0, y) / 12.0);
                if (d > out) break;
                boolean shell = d > R - 2.4;
                boolean door = v > 0 && y >= 1 && GCanvas.arch(u, y - 1, 1.4, 2) && d > 1.2;
                if (!shell && y > 0 || door) {
                    c.e(u, y, v);
                    continue;
                }
                boolean window = y > 5 && y % 8 >= 4 && y % 8 <= 6 && (u == 0 || v == 0);
                c.b(u, y, v, window ? "light_blue_stained_glass" : y <= 0 ? "@floor" : y % 16 == 0 ? "polished_tuff" : y < 6 ? "@rough" : "@wall");
            }
        }
        c.ring(0, 1, top - 1, 0, -1, 1.1, "polished_blackstone_bricks");
        c.spiral(0, 0, 1.1, R - 2.4, 0, top, 8, 0.25, "polished_tuff");
        crown(c, R, top, false, 0.25, R - 2.4);
        for (int y = 7; y < top - 2; y += 8) {
            c.b(2, y + 1, 0, "polished_blackstone_brick_slab[type=top]");
            c.lamp(2, y, 0, true, true);
        }
        c.chest(4, top + 1, 0, 3, "watch");
        // a level way to the door through a rise or over a dip in the ground
        for (int v = 7; v <= 12; v++) for (int u = -1; u <= 1; u++) {
            int k = Math.max(-Math.max(0, v - 8), Math.min(Math.max(0, v - 8), c.ground(0, v)));
            for (int y = k + 1; y <= k + 4; y++) c.e(u, y, v);
            c.leg(u, k, v, "@rough");
            c.b(u, k, v, "@floor");
        }
    }

    // ---- the great gate ----

    /** Local frame: origin in the middle of the gate passage, forward is out of the kingdom. */
    static void gate(GCanvas c) {
        int H = 58;
        // ground and moat walls under the bridge
        for (int u = -GATE_U; u <= GATE_U; u++) for (int v = -13; v <= 13; v++) {
            for (int y = -3; y <= 0; y++) c.b(u, y, v, y == 0 ? "@floor" : "@rough");
        }
        // curtain between the ring wall and the twin towers, with the walkway passing through
        for (int s = -1; s <= 1; s += 2) for (int u = 26; u <= GATE_U; u++) for (int v = -6; v <= 6; v++) {
            double d = Math.hypot(u, c.p.Rw + v) - c.p.Rw;
            for (int y = 1; y <= W; y++) if (d >= IN - 1 && d <= OUT + 1) c.b(s * u, y, v, y == 16 || y == 31 ? "polished_tuff" : "@wall");
            if (d >= IN - 2 && d <= OUT + 3) {
                c.b(s * u, W, v, "polished_deepslate");
                for (int y = W + 1; y <= W + 5; y++) c.e(s * u, y, v);
                if (d > OUT + 1.5) {
                    c.b(s * u, W + 1, v, "deepslate_bricks");
                    if (u % 5 < 3) c.b(s * u, W + 2, v, "deepslate_bricks");
                } else if (d < IN - 0.9) c.b(s * u, W + 1, v, "deepslate_brick_wall");
            }
        }
        body(c, H);
        for (int s = -1; s <= 1; s += 2) gateTower(c, s * 20, s);
        bridge(c);
        relief(c, H);
        // standards on the towers, outside and inside
        for (int s = -1; s <= 1; s += 2) {
            standard(c, s * 20, 44, 14, 1, s < 0);
            standard(c, s * 20, 44, -14, -1, s > 0);
        }
    }

    /** The block between the towers: passage, portcullis, guard hall at walkway level, fighting roof. */
    private static void body(GCanvas c, int H) {
        for (int u = -13; u <= 13; u++) for (int v = -11; v <= 11; v++) for (int y = 1; y <= H - 8; y++) {
            boolean passage = GCanvas.arch(u, y - 1, 7, 14);
            boolean frame = !passage && GCanvas.arch(u, y - 1, 9, 14);
            if (passage) {
                c.e(u, y, v);
                continue;
            }
            // stepped recess around the arch on both faces
            if (Math.abs(v) == 11 && frame) {
                c.e(u, y, v);
                continue;
            }
            if (y > W && y < H - 10 && Math.abs(v) <= 8 && Math.abs(u) <= 13) {
                c.e(u, y, v);
                continue;
            }
            boolean win = y > W + 2 && y < W + 9 && Math.abs(v) >= 9 && Math.abs(u) % 5 == 2 && Math.abs(u) < 11;
            String m = frame && Math.abs(v) >= 9 ? (Math.floorMod(y + Math.abs(u), 4) == 0 ? "gilded_blackstone" : "polished_blackstone_bricks")
                    : win ? "light_blue_stained_glass" : y == W ? "@floor" : y == 31 || y == H - 9 ? "polished_tuff" : "@wall";
            c.b(u, y, v, m);
        }
        // raised portcullises at both ends and the great leaves, folded back
        for (int v : new int[]{-8, 8}) for (int u = -7; u <= 7; u++) for (int y = 16; y <= 28; y++) {
            if (!GCanvas.arch(u, y - 1, 7, 14)) continue;
            boolean bar = u % 2 == 0 || y % 3 == 0;
            if (y == 16 ? u % 2 == 0 : bar) c.b(u, y, v, y == 16 ? "lightning_rod[facing=down]" : "waxed_oxidized_copper_grate");
        }
        for (int s = -1; s <= 1; s += 2) for (int v = -18; v <= -12; v++) for (int y = 1; y <= 21 - (v + 18) / 3; y++) {
            c.b(s * 8, y, v, y % 5 == 0 || v == -12 || v == -18 ? "waxed_oxidized_cut_copper" : "dark_oak_planks");
        }
        // passage light and murder holes
        for (int v = -5; v <= 5; v += 5) {
            c.chain(0, 21, 25, v);
            for (int[] o : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) c.b(o[0], 20, v + o[1], o[0] == 0 && o[1] == 0 ? "waxed_oxidized_cut_copper" : "dark_oak_fence");
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) c.lamp(o[0], 19, v + o[1], true, true);
        }
        // guard hall: tables, racks, the windlass of the portcullis
        for (int s = -1; s <= 1; s += 2) {
            c.rack(s * 6, W + 2, -8, 0, "iron_sword,iron_spear,iron_axe");
            c.rack(s * 8, W + 2, -8, 0, "crossbow,iron_sword,bow");
            c.box(s * 4, W + 1, 5, s * 7, W + 1, 6, "dark_oak_slab[type=top]");
            c.b(s * 5, W + 2, 5, "candle[candles=3,lit=true]");
            c.beam(s * 2, W + 3, 7, s * 6, W + 3, 7, "stripped_dark_oak_log");
            c.chain(s * 3, W + 1, W + 2, 7);
            c.chain(s * 6, W + 1, W + 2, 7);
            c.lamp(s * 6, H - 11, 0, true, true);
            c.lamp(s * 2, H - 11, 0, true, true);
        }
        c.chest(0, W + 1, -7, 0, "watch");
        c.being(3, W + 1, 0, "city_guard");
        // roof deck, reached from the tower stairs
        int t = H - 8;
        for (int u = -13; u <= 13; u++) for (int v = -13; v <= 13; v++) {
            c.b(u, t, v, "@floor");
            if (Math.abs(v) >= 12) {
                if (Math.abs(v) == 13) c.b(u, t - 1, v, P.slab("deepslate_bricks", true));
                else c.b(u, t - 1, v, "deepslate_bricks");
            }
            for (int y = t + 1; y <= t + 4; y++) c.e(u, y, v);
            if (Math.abs(v) == 13) {
                c.b(u, t + 1, v, "deepslate_bricks");
                if (Math.floorMod(u, 4) < 2) {
                    c.b(u, t + 2, v, "deepslate_bricks");
                    c.b(u, t + 3, v, "polished_blackstone_brick_slab[type=bottom]");
                }
            }
        }
        bowl(c, 0, t + 3, 0, 5.4, 8);
        c.ring(0, t + 1, t + 1, 0, -1, 3, "@black");
    }

    /** One of the twin towers, tall and round, with doors to the walkway and to the guard hall. */
    private static void gateTower(GCanvas c, int cu, int s) {
        double R = 10.5;
        int top = 70;
        for (int u = -14; u <= 14; u++) for (int v = -14; v <= 14; v++) {
            double d = Math.hypot(u, v);
            for (int y = -2; y <= top; y++) {
                double out = R + 3 * Math.max(0, 1 - Math.max(0, y) / 12.0);
                if (d > out) break;
                if (Math.abs(cu + u) <= 9 && y >= 1 && y < 30) continue;  // never into the passage or its frame
                boolean shell = d > R - 2.7;
                if (!shell && y > 0) {
                    c.e(cu + u, y, v);
                    continue;
                }
                boolean door = v < 0 && y >= 1 && GCanvas.arch(u, y - 1, 1.4, 2);
                boolean pass = (y > W || y > 50) && (GCanvas.arch(v, y - W - 1, 1.4, 2) || y > 50 && u * s < 0 && GCanvas.arch(v, y - 51, 1.4, 2));
                boolean rib = Math.abs(Math.sin(Math.atan2(v, u) * 4)) < 0.24 && d > R - 1;
                boolean window = y > 8 && y % 10 >= 3 && y % 10 <= 6 && (v > 0 || y > 40) && Math.abs(u) < 1;
                if (door || pass) c.e(cu + u, y, v);
                else if (window) c.b(cu + u, y, v, "light_blue_stained_glass");
                else c.b(cu + u, y, v, y <= 0 ? "@floor" : y % 16 == 15 ? "polished_tuff" : y % 16 == 14 ? "chiseled_deepslate" : rib ? "polished_blackstone_bricks" : "@wall");
            }
        }
        double ri = R - 2.7, turn = s > 0 ? 0 : 0.5;
        c.ring(cu, 1, top - 1, 0, -1, 1.1, "polished_blackstone_bricks");
        c.spiral(cu, 0, 1.1, ri, 0, W, W / 4.0, turn, "polished_tuff");
        landing(c, cu, 0, ri, W, turn);
        c.spiral(cu, 0, 1.1, 4.2, W, 50, 16 / 1.5, turn, "polished_tuff");
        landing(c, cu, 0, ri, 50, turn + 0.5);
        c.spiral(cu, 0, 1.1, 4.2, 50, top, 10, turn + 0.5, "polished_tuff");
        for (int y = 8; y < top - 2; y += 8) {
            c.b(cu, y + 1, 2, "polished_blackstone_brick_slab[type=top]");
            c.lamp(cu, y, 2, true, true);
        }
        shifted(c, cu, 0, k -> crown(k, R, top, true, turn + 0.5, 4.3));
    }

    /** Runs a builder with the origin moved to (u, v), then moves it back. */
    static void shifted(GCanvas c, int u, int v, java.util.function.Consumer<GCanvas> build) {
        shifted(c, u, 0, v, 0, build);
    }

    static void shifted(GCanvas c, int u, int y, int v, int turn, java.util.function.Consumer<GCanvas> build) {
        int[] at = c.frame();
        build.accept(c.shift(u, y, v, turn));
        c.at(at[0], at[1], at[2], at[3]);
    }

    /** The bridge over the dry moat, with a bowl of soul fire at each corner. */
    private static void bridge(GCanvas c) {
        for (int v = 12; v <= 30; v++) for (int u = -10; u <= 10; u++) {
            c.b(u, 0, v, Math.abs(u) == 10 ? "polished_blackstone_bricks" : Math.abs(u) == 9 ? "waxed_weathered_cut_copper" : "@floor");
            double t = (v - 17.5) / 6.0;
            int under = Math.abs(t) < 1 ? -1 - (int) Math.round(6 * (1 - GCanvas.arc(t))) : -10;
            for (int y = -1; y >= under; y--) c.b(u, y, v, "@wall");
            if (Math.abs(t) >= 1) c.leg(u, -1, v, "@wall");
            else for (int y = under - 1; y > c.ground(u, v); y--) c.e(u, y, v);
            for (int y = 1; y <= 5; y++) c.e(u, y, v);
            if (Math.abs(u) == 10) c.b(u, 1, v, v % 6 == 0 ? "chiseled_polished_blackstone" : "polished_blackstone_brick_wall");
        }
        for (int s = -1; s <= 1; s += 2) for (int v : new int[]{13, 31}) {
            for (int y = 0; y <= 4; y++) c.ring(s * 14, y, y, v, -1, y == 0 ? 3.4 : 2.2, "@black");
            for (int u = -3; u <= 3; u++) c.leg(s * 14 + u, -1, v, "@rough");
            bowl(c, s * 14, 5, v, 3.4, 4);
        }
    }

    /** The kingdom's sun over an anvil above the arch, in copper and glowing glass. */
    private static void relief(GCanvas c, int H) {
        for (int side = -1; side <= 1; side += 2) {
            int f = side * 12, cy = 40;
            for (int u = -9; u <= 9; u++) for (int y = 30; y <= 50; y++) {
                double du = u, dy = y - cy, r = Math.hypot(du, dy);
                double ray = Math.abs(Math.sin(Math.atan2(dy, du) * 6));
                if (y < H - 9 && r > 3.6 && r < 9 - 3.2 * ray && r > 4.4) c.b(u, y, f, "waxed_cut_copper");
                else if (r <= 4.4 && r > 3.2) c.b(u, y, f, "gold_block");
                else if (r <= 3.2) c.b(u, y, f, r < 1.6 ? "sea_lantern" : "waxed_copper_block");
            }
        }
    }

    /** A tall cloth standard on a tower face: a field, a border and the sun. */
    static void standard(GCanvas c, int cu, int topY, int v, int out, boolean red) {
        String field = red ? "red_wool" : "black_wool", trim = "yellow_wool";
        c.beam(cu - 4, topY + 1, v, cu + 4, topY + 1, v, "stripped_dark_oak_log");
        c.b(cu, topY + 1, v - out, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        for (int k = 1; k <= 2; k++) if (!c.full(cu, topY + 1, v - out * k)) c.b(cu, topY + 1, v - out * k, "stripped_dark_oak_log[axis=" + c.axis('v') + "]");
        for (int y = topY; y > topY - 20; y--) for (int u = -3; u <= 3; u++) {
            int left = y - (topY - 20);
            if (left <= 3 && Math.abs(u) > left - (u == 0 ? 0 : 1)) continue;
            double r = Math.hypot(u, y - (topY - 7));
            boolean sun = r < 1.3 || r > 1.9 && r < 2.6;
            c.b(cu + u, y, v, Math.abs(u) == 3 ? (red ? "black_wool" : "red_wool") : sun ? trim : field);
        }
    }
}
