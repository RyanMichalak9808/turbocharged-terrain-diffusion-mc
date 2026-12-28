package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The great forge under the royal vault: a domed hall of black stone where the kingdom's legendary weapons were made. A
 * sword as tall as a tower hangs from the vault's own casing with its tip in a crucible of lava; lava runs from four stone
 * beasts in the walls through channels in the floor, two colossal smiths stand watch over it, and the finest blades still
 * lie at the feet of their monuments. A vaulted stair leads down to it from a portal on the west road.
 *
 * <p>Parts are drawn with y = 0 at the floor of the hall and {@code v} toward the stair.</p>
 */
final class GForge {
    static final int R = GPlan.FORGE_R;
    /** Half length of a stair landing cycle: a landing of four after every sixteen steps. */
    private static final int FLIGHT = 16, REST = 4;

    private GForge() {
    }

    /** Height of the hall in its middle: its roof stays two blocks under the lowest part of the city and rises round the vault. */
    static int height(GPlan p) {
        return -17 - p.forgeFloor;
    }

    /** Roof (highest air block) of the hall at a distance from its middle. */
    static int cap(int H, double d) {
        double t = Math.max(0, Math.min(1, (d - 24) / (R - 24.0)));
        return (int) Math.round(H - Math.min(16, H * 0.3) * t * t);
    }

    /**
     * Distance of the stair's head from the middle of the hall. The forge always lies west of the city's middle, the gate looks
     * north, east or south, so the level way at the foot of the stair is as long as it takes to come up at the same place of the yard.
     */
    static int head(GPlan p) {
        return climb(p) + level(p);
    }

    private static int climb(GPlan p) {
        int d = -p.forgeFloor;
        return R + 6 + d + (d - 1) / FLIGHT * REST;
    }

    /** Length of the level way between the hall and the first step. */
    static int level(GPlan p) {
        int x = p.cx - GPlan.FORGE_WEST, z = p.cz;
        return Math.max(0, (p.v(x, z) == 0 ? 150 : 134) + p.u(x, z) - climb(p));
    }

    static void part(GPlan p, String name, int u0, int v0, int u1, int v1, boolean ground, java.util.function.Consumer<GCanvas> build) {
        int x = p.cx - GPlan.FORGE_WEST, z = p.cz, floor = p.forgeFloor;
        p.add(GPart.local(p, name, p.u(x, z), p.v(x, z), p.west(), u0, v0, u1, v1, ground, c -> GWall.shifted(c, 0, floor, 0, 0, build)));
    }

    static void layout(GPlan p) {
        int H = height(p), D = -p.forgeFloor, end = head(p), level = level(p);
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int qa = a, qb = b;
            part(p, "forge hall", a == 0 ? -R - 4 : 0, b == 0 ? -R - 4 : 0, a == 0 ? -1 : R + 4, b == 0 ? -1 : R + 4, false, c -> hall(c, H, qa, qb));
        }
        part(p, "forge stair", -10, R - 4, 10, end + 12, true, c -> stairway(c, D, end, level));
        part(p, "forge crucible", -18, -18, 18, 18, false, c -> crucible(c, H));
        for (int s = -1; s <= 1; s += 2) {
            int side = s;
            if (H >= 44) part(p, "forge colossus", s * 34 - 17, -17, s * 34 + 17, 17, false, c -> GWall.shifted(c, 34 * side, -5, 0, side > 0 ? 3 : 1, k -> GStatue.king(k, GStatue.HAMMER, side + 1, false)));
            part(p, "forge armory", s > 0 ? 44 : -53, -9, s > 0 ? 53 : -44, 9, false, c -> armory(c, side));
            for (int t = -1; t <= 1; t += 2) {
                int end2 = t;
                part(p, "forge monument", s * 45 - 7, t * 18 - 7, s * 45 + 7, t * 18 + 7, false, c -> monument(c.shift(side * 45, 0, end2 * 18, side > 0 ? 3 : 1), (side + 1) + (end2 + 1) / 2, H));
                if (s > 0 && t > 0) continue;
                part(p, "forge workshop", s * 19 - 8, t > 0 ? 40 : -52, s * 19 + 8, t > 0 ? 52 : -40, false, c -> workshop(c.shift(side * 19, 0, end2 * 46, end2 > 0 ? 2 : 0), side * end2));
            }
            part(p, "giant anvil", s * 19 - 9, 20, s * 19 + 9, 37, false, c -> anvil(c.shift(side * 18, 0, 29, 0), side > 0));
            part(p, "smelter", s * 18 - 7, -40, s * 18 + 7, -25, false, c -> smelter(c.shift(side * 18, 0, -33, 0), cap(H, 37)));
        }
    }

    // ---- hall ----

    /** Middle line of the four channels: distance from the nearest diagonal. */
    private static double diagonal(int u, int v) {
        return Math.abs(Math.abs(u) - Math.abs(v)) / Math.sqrt(2);
    }

    private static void hall(GCanvas c, int H, int qa, int qb) {
        for (int u = qa == 0 ? -R - 4 : 0; u <= (qa == 0 ? -1 : R + 4); u++) for (int v = qb == 0 ? -R - 4 : 0; v <= (qb == 0 ? -1 : R + 4); v++) {
            double d = Math.hypot(u, v);
            if (d > R + 4) continue;
            int top = cap(H, Math.min(d, R));
            if (d > R) {
                // the wall: courses of dark brick between gilded bands, with glowing slits
                for (int y = -3; y <= top + 3; y++) c.b(u, y, v, wall(u, y, v, d));
                continue;
            }
            for (int y = top + 1; y <= top + 3; y++) c.b(u, y, v, dome(u, v, d));
            for (int y = 1; y <= top; y++) c.e(u, y, v);
            for (int y = -3; y < 0; y++) c.b(u, y, v, "polished_blackstone_bricks");
            c.b(u, 0, v, floor(c, u, v, d));
        }
        // pillars between the sixteen bays
        for (int k = 0; k < 16; k++) {
            double a = (k + 0.5) * Math.PI / 8;
            int pu = (int) Math.round(Math.sin(a) * 46), pv = (int) Math.round(Math.cos(a) * 46);
            if ((pu >= 0 ? 1 : 0) != qa || (pv >= 0 ? 1 : 0) != qb) continue;
            // none where the way from the lift comes in
            if (pu > 0 && pv > 0 && k == 1) continue;
            pillar(c, pu, pv, cap(H, 46), k);
        }
        // the stone beasts that pour the lava
        int su = qa == 0 ? -1 : 1, sv = qb == 0 ? -1 : 1, mouth = Math.min(24, H - 9);
        for (int i = 34; i <= R; i++) for (int j = 34; j <= R; j++) {
            double d = Math.hypot(i, j), off = (i - j) / Math.sqrt(2), y0;
            if (d > R + 1 || d < 46 || Math.abs(off) > 6) continue;
            for (int y = 1; y <= cap(H, d); y++) {
                double dy = y - mouth, ao = Math.abs(off);
                boolean head = Math.pow(ao / 5.6, 2) + Math.pow(dy / 6.2, 2) + Math.pow((d - 53) / 6.5, 2) < 1;
                boolean jaw = dy < 1 && dy > -3 && ao < 3 && d > 47;
                boolean horn = dy > 3 && dy < 9 && Math.abs(ao - 3.4 - (dy - 3) * 0.3) < 0.9 && d > 50.5;
                boolean butt = y < mouth - 4 && ao > 3 && ao < 5.4 && d > 51.5;
                String m = null;
                if (head || horn || butt) m = horn ? "waxed_cut_copper" : "@black";
                if (head && Math.abs(dy - 2.4) < 0.9 && Math.abs(ao - 2.4) < 0.9 && d < 50.5) m = "shroomlight";
                if (jaw && head) m = ao > 2 ? "polished_blackstone" : d < 50 ? null : "lava[level=0]";
                // behind the fall the whole shaft is full of it, up to the throat of the beast
                if (d >= 50 && d <= R && ao < 3 && (y < mouth - 2 || m == null && y < mouth)) m = "lava[level=8]";
                if (m != null) c.b(su * i, y, sv * j, m);
            }
            if (d >= 50 && d <= R && Math.abs(off) < 3) c.b(su * i, 0, sv * j, "lava[level=0]");
            // the fall, from the open mouth into the channel
            if (Math.abs(off) < 1.6 && d >= 47.4 && d < 50) for (int y = 0; y <= mouth - 1; y++) c.b(su * i, y, sv * j, y == 0 || y == mouth - 1 ? "lava[level=0]" : "lava[level=8]");
        }
        // lamps on long chains from the dome
        for (int i = 0; i < 2; i++) {
            int lu = su * (i == 0 ? 31 : 13), lv = sv * (i == 0 ? 13 : 31);
            int top = cap(H, Math.hypot(lu, lv)), low = Math.max(9, top - 14);
            c.chain(lu, low + 1, top, lv);
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                int m = Math.abs(a) + Math.abs(b);
                if (m == 0) c.b(lu, low, lv, "waxed_copper_block");
                else if (m <= 2 && (a == 0 || b == 0)) c.b(lu + a, low, lv + b, "iron_chain[axis=" + c.axis(a != 0 ? 'u' : 'v') + "]");
                else if (Math.abs(a) == 1 && Math.abs(b) == 1) c.lamp(lu + a, low - 1, lv + b, i == 1, true);
                if (Math.abs(a) == 1 && Math.abs(b) == 1) c.b(lu + a, low, lv + b, "waxed_cut_copper");
                if (m == 1) c.b(lu + a, low - 1, lv + b, "shroomlight");
            }
        }
    }

    private static String wall(int u, int y, int v, double d) {
        if (y < 0 || d > R + 1.5) return "@black";
        double a = Math.atan2(u, v) / (Math.PI / 8);
        double off = Math.abs(a - Math.rint(a));
        int m = Math.floorMod(y, 12);
        if (m == 0) return "waxed_cut_copper";
        if (m == 1 || m == 11) return "polished_blackstone";
        if (off < 0.08 && m > 2 && m < 10 && y > 12) return m < 9 ? "shroomlight" : "gilded_blackstone";
        if (off < 0.14 && m > 1 && y > 12) return "chiseled_polished_blackstone";
        return "@black";
    }

    private static String dome(int u, int v, double d) {
        int m = Math.floorMod((int) Math.round(d), 9);
        if (m == 0) return "waxed_weathered_cut_copper";
        double a = Math.atan2(u, v) / (Math.PI / 16);
        if (m == 4 && d > 16 && Math.abs(a - Math.rint(a)) * d < 4) return "shroomlight";
        return m == 1 || m == 8 ? "polished_blackstone" : "@black";
    }

    private static String floor(GCanvas c, int u, int v, double d) {
        double g = diagonal(u, v);
        boolean bridge = Math.abs(u) <= 4 || Math.abs(v) <= 4;
        if (d > 21.5 && d <= 24.5 && !bridge || g < 1.6 && d > 23 && d < 50) {
            // two crossings over every long channel
            if (g < 1.6 && d > 33 && d < 37) return "polished_blackstone_bricks";
            return "lava[level=0]";
        }
        if (d > 20.5 && d <= 25.5 && !bridge || g < 2.6 && d > 23 && d < 51) return "gilded_blackstone";
        if (d > 20.5 && d <= 25.5) return Math.abs(u) == 4 || Math.abs(v) == 4 ? "waxed_cut_copper" : "polished_blackstone";
        int ring = Math.floorMod((int) Math.round(d), 10);
        if (ring == 0) return "waxed_weathered_cut_copper";
        if (Math.min(Math.abs(u), Math.abs(v)) <= 3 && d > 24) return Math.min(Math.abs(u), Math.abs(v)) == 3 ? "chiseled_polished_blackstone" : (u + v & 1) == 0 ? "polished_deepslate" : "deepslate_tiles";
        return c.rnd(u, 0, v, 51) < 0.05 ? "magma_block" : (u + v & 1) == 0 ? "polished_blackstone_bricks" : "@floor";
    }

    private static void pillar(GCanvas c, int pu, int pv, int top, int k) {
        for (int y = 1; y <= top + 2; y++) {
            double r = y <= 2 ? 3.7 : y == 3 ? 3.2 : y > top - 5 ? 2.7 + (y - top + 5) * 0.5 : 2.7;
            for (int u = -6; u <= 6; u++) for (int v = -6; v <= 6; v++) {
                double d = Math.hypot(u, v);
                if (d > r) continue;
                int m = Math.floorMod(y, 12);
                boolean vein = y > 4 && y < top - 5 && m != 0 && (Math.abs(u) == 0 || Math.abs(v) == 0) && d > 1.5;
                c.b(pu + u, y, pv + v, m == 0 ? "waxed_cut_copper" : y == 3 ? "polished_blackstone" : vein ? (m % 3 == 0 ? "magma_block" : "shroomlight") : "@black");
            }
        }
        for (int d = 0; d < 4; d++) {
            int u = pu + GPlan.DX[d] * 3, v = pv + GPlan.DZ[d] * 3;
            c.b(u, 7, v, "polished_blackstone_brick_wall");
            c.lamp(u, 8, v, k % 2 == 0, false);
        }
    }

    // ---- the heart ----

    private static void crucible(GCanvas c, int H) {
        for (int y = 1; y <= 3; y++) {
            double r = 18.4 - y;
            for (int u = -18; u <= 18; u++) for (int v = -18; v <= 18; v++) {
                double d = Math.hypot(u, v);
                if (d > r) continue;
                boolean axis = Math.min(Math.abs(u), Math.abs(v)) <= 4 && d > r - 1;
                if (axis) c.stair(u, y, v, "polished_blackstone_bricks", Math.abs(u) <= 4 && Math.abs(v) > 4 ? v > 0 ? 2 : 0 : u > 0 ? 3 : 1, false);
                else c.b(u, y, v, d > r - 1 ? "gilded_blackstone" : y == 3 ? (int) Math.round(d) == 13 ? "waxed_cut_copper" : "polished_blackstone_bricks" : "@black");
            }
        }
        // the crucible: a great banded bowl
        int rim = H >= 30 ? 11 : 7;
        for (int y = 4; y <= rim; y++) {
            double t = (y - 4) / (double) (rim - 4), out = 7.4 + 2.6 * Math.sin(t * Math.PI / 2), in = out - 2;
            for (int u = -11; u <= 11; u++) for (int v = -11; v <= 11; v++) {
                double d = Math.hypot(u, v);
                if (d > out) continue;
                if (d > in || y == 4) c.b(u, y, v, y == rim ? "waxed_cut_copper" : y == 7 ? "waxed_copper_block" : (int) (Math.atan2(u, v) * 4 / Math.PI + 8) % 2 == 0 && y > 4 && y < rim - 1 ? "@hot" : "polished_blackstone_bricks");
                else if (y < rim) c.b(u, y, v, "lava[level=0]");
                else c.e(u, y, v);
            }
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) GWall.bowl(c, s * 11, 5, t * 11, 2.2, 3);
        if (H >= 30) {
            // the hood under the royal vault, with the clamp that holds the sword
            int low = H - 7;
            for (int y = low; y <= H + 1; y++) {
                double r = 8 + (y - low) * 1.1;
                for (int u = -18; u <= 18; u++) for (int v = -18; v <= 18; v++) {
                    double d = Math.hypot(u, v);
                    if (d > r || d < r - 2.2 && y < H - 1) continue;
                    c.b(u, y, v, y == low ? "waxed_cut_copper" : (y - low) % 3 == 0 ? "waxed_weathered_cut_copper" : "@black");
                }
            }
            sword(c, 8, H - 1);
            for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) c.b(4 * s, H - 2, 4 * t, "shroomlight");
            for (int s = -1; s <= 1; s += 2) {
                for (int k = 2; k <= 8; k++) c.log(s * k, low, 0, "polished_basalt", 'u');
                c.chain(s * 8, H - 16, H - 8, 0);
                for (int y = H - 16; y < H - 13; y++) c.b(s * 8, y, 0, "waxed_copper_block");
            }
        }
        // the last blade the masters finished waits before the crucible
        c.box(-1, 4, 14, 1, 4, 14, "chiseled_polished_blackstone");
        c.chest(0, 5, 14, 0, "forge_legend");
        c.soulFire(-3, 4, 14);
        c.soulFire(3, 4, 14);
        for (int s = -1; s <= 1; s += 2) {
            c.being(s * 12, 4, 0, "royal_guard");
            for (int t = -1; t <= 1; t += 2) c.being(s * 6, 4, t * 13, s == t ? "villager:armorer" : "villager:weaponsmith");
        }
    }

    /** The great sword, tip down: its lower third still glows from the crucible. */
    private static void sword(GCanvas c, int tip, int pommel) {
        int guard = pommel - 11;
        for (int y = tip; y < guard; y++) {
            double w = Math.min(3.4, 0.4 + (y - tip) * 0.45);
            for (int u = -3; u <= 3; u++) {
                if (Math.abs(u) > w) continue;
                boolean edge = Math.abs(u) + 1 > w, core = u == 0;
                int hot = y - tip;
                String m;
                if (hot < 7 + (u & 1)) m = core ? "shroomlight" : "orange_stained_glass";
                else if (hot < 13 + (u & 1)) m = core ? "shroomlight" : edge ? "orange_stained_glass" : "magma_block";
                else m = core ? "sea_lantern" : edge ? "smooth_quartz" : "light_blue_stained_glass";
                for (int v = -1; v <= 1; v++) if (v == 0 || !edge) c.b(u, y, v, v == 0 && !edge && hot >= 7 ? "sea_lantern" : m);
            }
        }
        for (int u = -10; u <= 10; u++) {
            int a = Math.abs(u), y = guard - (a > 6 ? a - 6 : 0);
            for (int k = 0; k <= (a > 8 ? 1 : 2); k++) for (int v = -1; v <= 1; v++) if (a < 9 || v == 0) c.b(u, y + k, v, a > 7 ? "waxed_copper_block" : "waxed_cut_copper");
        }
        c.ball(0, guard + 1, 0, 2.6, 2.6, 2.4, "waxed_copper_block");
        for (int s = -1; s <= 1; s += 2) for (int u = -1; u <= 1; u++) for (int y = 0; y <= 2; y++) if (Math.abs(u) + Math.abs(y - 1) < 2) c.b(u, guard + y, 2 * s, "sea_lantern");
        for (int y = guard + 3; y < pommel - 1; y++) for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) {
            if (Math.abs(u) + Math.abs(v) < 2) c.b(u, y, v, y % 2 == 0 ? "red_nether_bricks" : "polished_blackstone");
        }
        c.ball(0, pommel, 0, 2.4, 2, 2.4, "waxed_copper_block");
    }

    // ---- around the heart ----

    private static final String[][] ART = {
            {"....w....", "...www...", "...wbw...", "...wbw...", "...wbw...", "...wbw...", "...wbw...", "...wbw...", "...wbw...", "g..wbw..g", "ggggggggg", "....r....", "....r....", "....r....", "...ggg..."},
            {"...www...", ".wwwwwww.", "wwwbrbwww", "wwbbrbbww", "wwbbrbbww", "wwwbrbwww", ".ww.r.ww.", "....r....", "....r....", "....r....", "....r....", "....r....", "....r....", "....g....", "...ggg..."},
            {"ggggggggg", "gwwwwwwwg", "gwwbbbwwg", "gwwbbbwwg", "gwwwwwwwg", "ggggggggg", "....r....", "....r....", "....r....", "....r....", "....r....", "....r....", "....r....", "....g....", "...ggg..."},
            {"w...w...w", "w...w...w", "ww..w..ww", "bw..w..wb", "bw..b..wb", "bw..b..wb", "bww.b.wwb", ".wwwbwww.", "...ggg...", "....r....", "....r....", "....r....", "....r....", "....r....", "....g...."}};

    /** A black stele that shows a legendary weapon, and the weapon's chest between two soul fires. Forward is toward the middle of the hall. */
    private static void monument(GCanvas c, int which, int H) {
        int h = Math.min(15, H - 9);
        for (int u = -4; u <= 4; u++) for (int y = 1; y <= h + 5; y++) for (int v = -4; v <= -2; v++) {
            int a = Math.abs(u);
            if (y > h + 3 && a > 2 || y > h + 4 && a > 1) continue;
            c.b(u, y, v, y == 1 || y == h + 3 ? "waxed_cut_copper" : "polished_blackstone");
        }
        for (int r = 0; r < h; r++) for (int u = -4; u <= 4; u++) {
            char k = ART[which & 3][r * 15 / h].charAt(u + 4);
            if (k == '.') continue;
            c.b(u, h + 2 - r, -2, k == 'w' ? "smooth_quartz" : k == 'b' ? "sea_lantern" : k == 'g' ? "waxed_copper_block" : "red_nether_bricks");
        }
        for (int u = -3; u <= 3; u++) for (int v = -1; v <= 2; v++) c.b(u, 1, v, v == 2 || Math.abs(u) == 3 ? "polished_blackstone_brick_slab[type=bottom]" : "polished_blackstone_bricks");
        c.b(0, 2, 0, "chiseled_polished_blackstone");
        c.chest(0, 3, 0, 0, "forge_legend");
        for (int s = -1; s <= 1; s += 2) c.soulFire(2 * s, 2, 0);
    }

    private static void armory(GCanvas c, int side) {
        String[] rows = {"iron_sword,iron_axe,iron_sword", "iron_spear,crossbow,bow", "golden_sword,shield,golden_axe", "copper_sword,copper_spear,copper_axe", "diamond_sword,iron_axe,iron_spear"};
        for (int v = -8; v <= 8; v++) for (int y = 1; y <= 10; y++) {
            int u = side * 51;
            boolean post = Math.floorMod(v, 4) == 0;
            for (int k = 0; k <= 2; k++) c.b(u + side * k, y, v, y == 10 || y == 1 ? "waxed_cut_copper" : post ? "polished_basalt[axis=y]" : "@black");
            if (!post && y >= 3 && y <= 8 && y % 2 == 1) c.rack(u - side, y, v, side > 0 ? 3 : 1, rows[Math.floorMod(v * 3 + y, y == 5 && v == 1 ? 5 : 4)]);
            if (post && y == 9) c.lamp(u - side, y, v, true, false);
            if (post && y == 8) c.b(u - side, y, v, "polished_blackstone_brick_wall");
        }
        for (int t = -1; t <= 1; t += 2) c.chest(side * 50, 1, t * 6, side > 0 ? 3 : 1, "forge");
        c.being(side * 47, 1, 0, "royal_guard");
    }

    /** Benches of the smiths against the wall; forward is toward the middle. */
    private static void workshop(GCanvas c, int kind) {
        for (int u = -6; u <= 6; u++) for (int v = -4; v <= 3; v++) c.b(u, 0, v, (u + v & 1) == 0 ? "polished_deepslate" : "deepslate_tiles");
        for (int u = -6; u <= 6; u++) {
            boolean oven = Math.floorMod(u, 4) == 2;
            for (int y = 1; y <= 5; y++) c.b(u, y, -4, y == 5 ? "waxed_cut_copper" : oven && y == 3 ? "shroomlight" : "@black");
            if (oven) {
                c.b(u, 1, -3, "blast_furnace[facing=" + c.dir(0) + ",lit=true]");
                c.b(u, 2, -3, "polished_blackstone_brick_wall");
                c.lamp(u, 3, -3, false, false);
            } else if (Math.floorMod(u, 4) == 0) c.rack(u, 3, -3, 0, kind > 0 ? "iron_sword,copper_ingot,iron_axe" : "iron_spear,iron_ingot,shears");
            else c.b(u, 1, -3, u % 3 == 0 ? "smithing_table" : "coal_block");
        }
        for (int s = -1; s <= 1; s += 2) {
            c.b(3 * s, 1, 1, "polished_deepslate");
            c.b(3 * s, 2, 1, (s > 0 ? "anvil" : "chipped_anvil") + "[facing=" + c.dir(1) + "]");
            c.b(6 * s, 1, 1, s > 0 ? "water_cauldron[level=3]" : "lava_cauldron");
            c.b(6 * s, 1, -1, "grindstone[face=floor,facing=" + c.dir(0) + "]");
        }
        c.barrel(0, 1, 2, "forge");
        c.chest(0, 1, -2, 0, "forge");
        c.being(0, 1, 0, kind > 0 ? "villager:weaponsmith" : "villager:toolsmith");
        c.being(-4, 1, -1, "villager:armorer");
        c.being(4, 1, -1, kind > 0 ? "villager:toolsmith" : "villager:weaponsmith");
    }

    /** An anvil the size of a house, with a blade on it that is still glowing (or the hammer that shaped it). */
    private static void anvil(GCanvas c, boolean blade) {
        for (int v = -7; v <= 7; v++) for (int u = -4; u <= 4; u++) for (int y = 1; y <= 8; y++) {
            double hv = y <= 2 ? 5 : y == 3 ? 4 : y <= 5 ? 2.6 : 7, hu = y <= 2 ? 4 : y == 3 ? 3 : y <= 5 ? 1.6 : 3;
            if (y >= 6 && v > 2) hu = Math.min(3, (7.6 - v) * 0.62);
            if (Math.abs(u) > hu || Math.abs(v) > hv || y == 6 && v > 4) continue;
            c.b(u, y, v, y == 1 ? "gilded_blackstone" : y == 8 ? "polished_deepslate" : "black_concrete");
        }
        if (blade) for (int v = -7; v <= 6; v++) for (int u = -1; u <= 1; u++) {
            if (v > 4 && u != 0) continue;
            c.b(u, 9, v, u == 0 ? "shroomlight" : v < -4 ? "polished_blackstone" : "magma_block");
        } else {
            c.box(-2, 9, -4, 2, 12, 0, "@armor");
            c.box(-2, 10, -4, 2, 11, 0, "waxed_cut_copper");
            c.box(-1, 9, -3, 1, 12, -1, "@armor");
            c.beam(0, 10, 1, 0, 10, 7, "stripped_crimson_stem");
        }
        c.being(blade ? -4 : 4, 1, 7, blade ? "villager:weaponsmith" : "villager:toolsmith");
        // the stool to climb up to it
        for (int k = 0; k < 7; k++) c.stair(5 * (blade ? 1 : -1), 1 + k, -7 + k, "polished_blackstone_bricks", 0, false);
        for (int k = 1; k < 7; k++) c.box(5 * (blade ? 1 : -1), 1, -7 + k, 5 * (blade ? 1 : -1), k, -7 + k, "@black");
        c.box(4 * (blade ? 1 : -1), 7, 0, 5 * (blade ? 1 : -1), 7, 1, "polished_blackstone_bricks");
    }

    /** A tall furnace whose flue goes into the dome. */
    private static void smelter(GCanvas c, int top) {
        for (int y = 1; y <= top + 1; y++) {
            double r = y < 10 ? 6.2 : Math.max(3, 6.2 - (y - 10) * 0.35);
            for (int u = -7; u <= 7; u++) for (int v = -7; v <= 7; v++) {
                double d = Math.max(Math.hypot(u, v), (Math.abs(u) + Math.abs(v)) * 0.78);
                if (d > r) continue;
                boolean mouth = v > 1 && GCanvas.arch(u, y - 2, 2, 2) && y > 1;
                c.b(u, y, v, mouth ? v > 4 ? "minecraft:air" : v > 3 ? "shroomlight" : "@hot" : y % 7 == 0 ? "waxed_cut_copper" : d > r - 1 && (u * 3 + y * 5 + v * 7 & 31) == 0 ? "shroomlight" : "@black");
            }
        }
        for (int u = -2; u <= 2; u++) c.b(u, 2, 6, "iron_bars");
        for (int s = -1; s <= 1; s += 2) c.being(2 * s, 1, 8, s > 0 ? "villager:armorer" : "villager:mason");
        for (int s = -1; s <= 1; s += 2) c.box(5 * s, 1, 5, 6 * s, 1 + (s + 1) / 2, 6, "coal_block");
    }

    // ---- the way down ----

    /** Level of the stair at a distance from the middle of the hall. */
    static int step(int v, int level) {
        int k = v - (R + 6) - level;
        if (k < 0) return 0;
        int n = k / (FLIGHT + REST), r = k % (FLIGHT + REST);
        return n * FLIGHT + Math.min(FLIGHT, r);
    }

    private static void stairway(GCanvas c, int D, int end, int level) {
        int house = end - 16;
        for (int v = R - 1; v <= end + 1; v++) {
            int y = Math.min(D, step(v, level));
            boolean out = v >= house;
            int half = out ? 9 : 7, top = out ? D + 13 : y + 13;
            for (int u = -half; u <= half; u++) for (int h = y - 3; h <= top; h++) {
                if (v <= R + 3 && Math.hypot(u, v) <= R) continue;
                boolean open = h > y && GCanvas.arch(u, h - y, 4, 6);
                if (open) c.e(u, h, v);
                else if (!out && h > D - 1) continue;
                else c.b(u, h, v, h == y && Math.abs(u) <= 4 ? "polished_blackstone_bricks" : h > D && h == D + 9 ? "waxed_cut_copper" : h > D ? "@wall" : "@black");
            }
            boolean rise = v > R + 6 && step(v, level) > step(v - 1, level) && y <= D;
            for (int u = -4; u <= 4; u++) {
                String m = Math.abs(u) <= 1 ? "red_nether_bricks" : "polished_blackstone_bricks";
                if (rise) c.stair(u, y, v, m, 0, false);
                else c.b(u, y, v, Math.abs(u) == 2 ? "waxed_cut_copper" : m);
            }
            if (out && Math.floorMod(v - house, 5) == 3 && v < end) for (int s = -1; s <= 1; s += 2) for (int h = 3; h <= 7; h++) {
                c.b(9 * s, D + h, v, h == 7 ? "chiseled_polished_blackstone" : "shroomlight");
            }
            if (Math.floorMod(v, 6) == 0 && v < end - 1) for (int s = -1; s <= 1; s += 2) {
                c.b(5 * s, y + 3, v, "shroomlight");
                c.b(5 * s, y + 4, v, "shroomlight");
                c.b(5 * s, y + 5, v, "gilded_blackstone");
            }
        }
        // portal: battlements, a hammer over the arch, a copper hood and two bowls of fire
        for (int v = house; v <= end + 1; v++) for (int u = -9; u <= 9; u++) {
            if (Math.abs(u) == 9 || v == house || v == end + 1) c.b(u, D + 14, v, (u + v & 1) == 0 ? "deepslate_bricks" : "deepslate_brick_wall");
        }
        int front = end + 2;
        for (int h = 0; h < 15; h++) for (int u = -4; u <= 4; u++) {
            char k = ART[2][h].charAt(u + 4);
            if (k != '.') c.b(u, D + 25 - h, end - 3, k == 'w' ? "polished_deepslate" : k == 'b' ? "shroomlight" : k == 'g' ? "waxed_copper_block" : "red_nether_bricks");
        }
        for (int u = -10; u <= 10; u++) for (int v = front; v <= end + 12; v++) {
            c.b(u, D, v, Math.abs(u) == 10 || v == end + 12 ? "polished_blackstone" : (u + v & 1) == 0 ? "deepslate_tiles" : "polished_blackstone_bricks");
            for (int y = 1; y <= 12; y++) c.e(u, D + y, v);
        }
        for (int s = -1; s <= 1; s += 2) {
            GWall.bowl(c, 7 * s, D + 3, front + 3, 2.4, 3);
            c.box(7 * s, D + 1, front + 3, 7 * s, D + 2, front + 3, "polished_blackstone_bricks");
            c.lamp(6 * s, D + 1, end + 11, true, false);
            for (int u = -1; u <= 1; u++) for (int y = 4; y <= 11; y++) {
                if (y == 4 && u != 0) continue;
                c.b(7 * s + u, D + y, front, y == 11 ? "stripped_dark_oak_log[axis=" + c.axis('u') + "]" : u == 0 && y == 8 ? "yellow_wool" : u == 0 ? "red_wool" : "black_wool");
            }
        }
        c.being(0, D + 1, front + 6, "city_guard");
    }
}
