package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.List;

/**
 * Homes that no surveyor planned: cottages along every lane and in loose hamlets between them, the townhouses round the
 * people's hall, and the slums, which filled the ground behind the wall one crooked shack at a time.
 */
final class GHomes {
    private static final String[] TRADES = {"farmer", "shepherd", "fletcher", "leatherworker", "butcher", "fisherman", "mason", "cleric"};
    /** The slums reach from here to the foot of the wall. */
    static final int SLUM_DEEP = 150;

    private GHomes() {
    }

    static void layout(GPlan p) {
        townhouses(p);
        slums(p);
        cottages(p);
    }

    // ---- round the people's hall ----

    private static void townhouses(GPlan p) {
        int hv = GHalls.CRAFT_V, id = 0;
        List<int[]> at = new ArrayList<>();
        for (int k = 0; k < 5; k++) {
            at.add(new int[]{-90 + k * 17, hv + 37, 2});
            at.add(new int[]{-90 + k * 17, hv - 37, 0});
        }
        for (int k = -1; k <= 1; k++) at.add(new int[]{-105, hv + 17 * k, 1});
        for (int[] a : at) {
            int n = id++;
            p.add(GPart.local(p, "townhouse", a[0], a[1], a[2], 8, 9, true, c -> home(c, 1200 + n, 2 + n % 2)));
        }
    }

    // ---- footpaths ----

    /** A trodden path from every door to the nearest lane or to a neighbour's path, with a lantern every few steps. */
    static void paths(GPlan p) {
        List<GPart> doors = new ArrayList<>(), solid = new ArrayList<>();
        for (GPart a : p.parts) {
            if (a.name.equals("home") || a.name.equals("shack") || a.name.equals("townhouse") || a.name.equals("sky stair")) doors.add(a);
            if (a.ground || a.name.equals("quarry camp")) solid.add(a);
        }
        List<int[]> lamps = new ArrayList<>();
        for (GPart a : doors) {
            int back = (int) Math.max(a.x1 - a.x0, a.z1 - a.z0) / 2, to = a.face;
            int mu = p.u((a.x0 + a.x1) / 2, (a.z0 + a.z1) / 2), mv = p.v((a.x0 + a.x1) / 2, (a.z0 + a.z1) / 2);
            // local directions: 0 toward the gate, 1 right, 2 back, 3 left
            int du = to == 1 ? 1 : to == 3 ? -1 : 0, dv = to == 0 ? 1 : to == 2 ? -1 : 0;
            double su = mu + du * (back - 2), sv = mv + dv * (back - 2);
            List<double[]> ends = new ArrayList<>();
            for (double[] r : p.roads) end(ends, su + du * 3, sv + dv * 3, r, 0);
            for (double[] r : p.paths) end(ends, su + du * 3, sv + dv * 3, r, 6);
            ends.sort(java.util.Comparator.comparingDouble(e -> e[2]));
            int tries = 0;
            for (double[] e : ends) {
                if (e[2] > 70 || ++tries > 14) break;
                double ku = su + du * 4, kv = sv + dv * 4, len = Math.hypot(e[0] - ku, e[1] - kv);
                if (!clear(p, solid, a, su, sv, ku, kv) || !clear(p, solid, a, ku, kv, e[0], e[1])) continue;
                p.path(new double[]{su, sv, ku, kv, 1.2});
                if (len > 1.5) p.path(new double[]{ku, kv, e[0], e[1], 1.2});
                int k = 0;
                for (double t = 0; t < len - 3; t += 7, k++) {
                    double cu = ku + (e[0] - ku) * t / len, cv = kv + (e[1] - kv) * t / len, ou = -(e[1] - kv) / len * (k % 2 == 0 ? 2.6 : -2.6), ov = (e[0] - ku) / len * (k % 2 == 0 ? 2.6 : -2.6);
                    lamps.add(new int[]{(int) Math.round(cu + ou), (int) Math.round(cv + ov), (int) Math.round(cu - ou), (int) Math.round(cv - ov), (int) Math.round(cu), (int) Math.round(cv)});
                }
                break;
            }
        }
        List<int[]> have = new ArrayList<>();
        for (int[] l : lamps) for (int side = 0; side < 3; side++) {
            // on one side of the path, on the other, or where the houses stand too close in the paving
            int u = l[side * 2], v = l[side * 2 + 1], x = p.x(u, v), z = p.z(u, v);
            boolean free = side == 2 || p.path(u, v) > 0.6 && p.road(u, v) > 3.2, near = false;
            // not in front of the one door under which the den lies
            if (p.hall > 0 && Math.abs(u - GDeep.DEN_U) < 7 && Math.abs(v - GDeep.DEN_V) < 8) continue;
            for (int i = 0; i < solid.size() && free; i++) free = !solid.get(i).near(x, z, 0);
            for (int[] o : have) if (Math.abs(o[0] - u) + Math.abs(o[1] - v) < 5) near = true;
            if (near) break;
            if (!free) continue;
            have.add(new int[]{u, v});
            p.add(GPart.local(p, "path lamp", u, v, 0, 1, 1, false, side == 2 ? c -> c.b(0, c.ground(0, 0), 0, "waxed_copper_bulb[lit=true,powered=false]") : GHomes::pathLamp));
            break;
        }
    }

    /** The nearest point of a way, with its distance; {@code more} makes a way less welcome. */
    private static void end(List<double[]> ends, double u, double v, double[] r, double more) {
        double du = r[2] - r[0], dv = r[3] - r[1], l = du * du + dv * dv, t = l == 0 ? 0 : Math.max(0, Math.min(1, ((u - r[0]) * du + (v - r[1]) * dv) / l));
        double eu = r[0] + t * du, ev = r[1] + t * dv, d = Math.hypot(u - eu, v - ev);
        if (d < 70) ends.add(new double[]{eu, ev, d + more});
    }

    private static boolean clear(GPlan p, List<GPart> solid, GPart own, double u0, double v0, double u1, double v1) {
        int n = Math.max(1, (int) Math.hypot(u1 - u0, v1 - v0)), x0 = Math.min(p.x((int) u0, (int) v0), p.x((int) u1, (int) v1)), x1 = Math.max(p.x((int) u0, (int) v0), p.x((int) u1, (int) v1));
        int z0 = Math.min(p.z((int) u0, (int) v0), p.z((int) u1, (int) v1)), z1 = Math.max(p.z((int) u0, (int) v0), p.z((int) u1, (int) v1));
        for (GPart a : solid) {
            if (a == own || !a.touches(x0 - 1, z0 - 1, x1 + 1, z1 + 1)) continue;
            for (int k = 0; k <= n; k++) {
                int u = (int) Math.round(u0 + (u1 - u0) * k / n), v = (int) Math.round(v0 + (v1 - v0) * k / n);
                if (a.near(p.x(u, v), p.z(u, v), 0) && p.road(u, v) > 0) return false;
            }
        }
        for (int k = 0; k <= n; k += 3) {
            int u = (int) Math.round(u0 + (u1 - u0) * k / n), v = (int) Math.round(v0 + (v1 - v0) * k / n);
            if (u < 0 && v < 0 && p.pit(u, v) > 0) return false;
        }
        return true;
    }

    /** A lantern on a short post beside a footpath. */
    private static void pathLamp(GCanvas c) {
        int g = c.ground(0, 0);
        for (int y = 1; y <= 3; y++) if (c.full(0, g + y, 0)) return;
        c.b(0, g, 0, "polished_blackstone");
        c.b(0, g + 1, 0, "polished_blackstone_brick_wall");
        c.b(0, g + 2, 0, "dark_oak_fence");
        c.lamp(0, g + 3, 0, false, false);
    }

    // ---- cottages ----

    private static void cottages(GPlan p) {
        int step = 11, n = p.Rw / step + 1;
        for (int gu = -n; gu <= n; gu++) for (int gv = -n; gv <= n; gv++) {
            int id = 2000 + (gu + n) * 197 + gv + n;
            int u = gu * step + (int) (p.h(id, 0, 0, 96) * 8) - 4, v = gv * step + (int) (p.h(id, 1, 0, 96) * 8) - 4;
            double r = Math.hypot(u, v);
            if (r > p.Rw - 42 || r < p.Rc + 36) continue;
            double way = p.road(u, v);
            // most of them stand along the lanes, the others in hamlets
            double want = way < 34 ? 0.9 : p.n2(u / 70.0, v / 70.0, 97) > 0.45 ? 0.6 : 0.1;
            if (way < 10 || p.h(id, 2, 0, 96) > want || !p.open(u, v, 6, true)) continue;
            int face = 0;
            double best = 1e9;
            for (int k = 0; k < 4; k++) {
                double d = p.road(u + 8 * GPlan.DX[k], v - 8 * GPlan.DZ[k]);
                if (d < best) {
                    best = d;
                    face = k;
                }
            }
            if (way > 45) face = (int) (p.h(id, 3, 0, 96) * 3.99);
            p.homes.add(new double[]{u, v, 12, 0});
            p.add(GPart.local(p, "home", u, v, face, 8, 9, true, c -> home(c, id, 0)));
        }
    }

    /** A house with what its people keep round it: a lean-to, a garden bed, firewood, a bench, a rack to dry things on. */
    private static void home(GCanvas c, int id, int floors) {
        float a = c.p.h(id, 4, 0, 96), b = c.p.h(id, 5, 0, 96), e = c.p.h(id, 6, 0, 96);
        int w = a < 0.35 ? 3 : a < 0.75 ? 4 : 5, d = 4 + (int) (b * 2.99);
        if (floors == 0) floors = e < 0.4 ? 1 : 2;
        GHouse.Style style = GHouse.VILLAGE[(int) (c.p.h(id, 7, 0, 96) * 2.999)];
        for (int u = -7; u <= 7; u++) for (int v = d + 1; v <= 9; v++) if (Math.abs(u) <= 1 || c.rnd(u, 0, v, 98) < 0.35) c.b(u, 0, v, c.rnd(u, 1, v, 98) < 0.5 ? "tuff_bricks" : "cobbled_deepslate");
        GHouse.dwelling(c, w, d, floors, style, id, id % 3 == 0 ? "house" : null, id % 3 == 0 ? "villager:" + TRADES[Math.floorMod(id / 3, 8)] : null);
        // a chimney on the back wall
        int top = floors * 4 + w + 2;
        for (int y = 0; y <= top; y++) c.b(-w + 2, y, -d - 1, y == top ? "brick_wall" : y % 5 == 4 ? "mud_bricks" : "bricks");
        c.leg(-w + 2, 0, -d - 1, "bricks");
        int s = id % 2 == 0 ? 1 : -1, x = w + 1;
        if (e < 0.35) {
            // a lean-to with firewood
            for (int v = -2; v <= 2; v++) for (int k = 0; k <= 2; k++) if (x + k <= 8) {
                c.b((x + k) * s, 0, v, "cobbled_deepslate");
                c.b((x + k) * s, 3, v, "spruce_slab[type=" + (k == 0 ? "top" : "bottom") + "]");
                if (k == 0 && v < 2) for (int y = 1; y <= 2; y++) c.b(x * s, y, v, "stripped_spruce_log[axis=" + c.axis('u') + "]");
            }
            for (int v = -2; v <= 2; v += 4) for (int y = 1; y <= 2; y++) c.b((x + 2) * s, y, v, "spruce_fence");
        } else if (e < 0.7) {
            // a bed of roots behind a low fence
            String crop = id % 4 == 0 ? "carrots[age=7]" : id % 4 == 1 ? "potatoes[age=7]" : "beetroots[age=3]";
            for (int v = -3; v <= 3; v++) for (int k = 0; k <= 2; k++) if (x + k <= 8) {
                boolean rim = k == 2 || Math.abs(v) == 3;
                c.b((x + k) * s, 0, v, rim ? "tuff_bricks" : v == 0 && k == 0 ? "water[level=0]" : "farmland[moisture=7]");
                if (rim) c.b((x + k) * s, 1, v, "spruce_fence");
                else if (v != 0 || k != 0) c.b((x + k) * s, 1, v, crop);
            }
            c.lamp(Math.min(8, x + 2) * s, 2, 3, false, false);
        } else {
            c.barrel(x * s, 1, 1, "barrel");
            c.b(x * s, 1, 2, "composter[level=3]");
            c.b(x * s, 1, 0, "hay_block[axis=y]");
        }
        // a bench by the door
        for (int k = 2; k <= 3; k++) if (w > 3) c.stair(-k, 1, d + 1, "spruce_planks", 2, false);
        c.lamp(-w - 1, 1, d + 1, false, false);
    }

    // ---- the slums ----

    private static void slums(GPlan p) {
        List<double[]> at = new ArrayList<>();
        int made = 0;
        for (int k = 0; k < 2400 && made < 250; k++) {
            int id = 5000 + k;
            double w = Math.toRadians(GTowns.SLUM_FROM + (GTowns.SLUM_TO - GTowns.SLUM_FROM) * p.h(id, 0, 0, 93)), r = p.Rw - 33 - (SLUM_DEEP - 36) * Math.pow(p.h(id, 1, 0, 93), 1.25);
            int u = (int) Math.round(Math.sin(w) * r), v = (int) Math.round(Math.cos(w) * r);
            // some lean on each other, some keep a yard
            double room = 9.4 + 5 * p.h(id, 2, 0, 93) * p.h(id, 3, 0, 93) * 1.6;
            boolean free = Math.hypot(u - GDeep.DEN_U, v - GDeep.DEN_V) > 12 && p.road(u, v) > 6;
            for (double[] o : at) if (free && Math.max(Math.abs(o[0] - u), Math.abs(o[1] - v)) < Math.min(room, o[2])) free = false;
            if (!free || !p.open(u, v, 6, false)) continue;
            at.add(new double[]{u, v, room});
            float a = p.h(id, 4, 0, 93), b = p.h(id, 5, 0, 93), e = p.h(id, 6, 0, 93);
            int kind = p.h(id, 7, 0, 93) < 0.1 ? 1 : 0;
            p.homes.add(new double[]{u, v, 7, 0});
            made++;
            p.add(GPart.local(p, "shack", u, v, (int) (p.h(id, 8, 0, 93) * 3.999), 6, 7, true, kind == 1 ? c -> GTowns.midden(c, id) : c -> GTowns.shack(c, id, a, b, e)));
        }
    }
}
