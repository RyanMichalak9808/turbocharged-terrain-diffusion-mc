package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * The crown's own rooms and the city lights: a throne hall on the north side of the keep's top floor, the royal vault
 * under the plaza behind bedrock, the lanterns that hang over the city from the cavern roof, and the city watch.
 */
final class KRoyal {
    final KGen g;
    final KCanvas c;
    final int F, cx, cz, G3, a3, well, rh;
    private int hallEnd, lanterns, watch;

    KRoyal(KGen g) {
        this.g = g;
        this.c = g.c;
        F = g.F;
        cx = g.cx;
        cz = g.cz;
        G3 = g.G3;
        a3 = g.a3;
        well = g.well;
        rh = Math.min(9, Math.max(5, g.S / 2 + 1));
    }

    void run() {
        throneHall();
        vault();
        lanterns();
        watch();
    }

    // ---- throne hall: d = distance north of the centre, t = east of the axis ----

    private void put(int t, int y, int d, String m) {
        c.set(cx + t, F + G3 + y, cz - d, m);
    }

    private void clear(int t, int y, int d) {
        c.air(cx + t, F + G3 + y, cz - d);
    }

    private void throneHall() {
        int iw = Math.max(5, Math.min(8, (int) Math.round(0.4 * a3))), d0 = well + 2, eave = a3 + 2 - rh;
        // the longest hall that stays under the measured roof and off the ring wall
        int end = 0, wallH = 0;
        for (int e = Math.max(a3 + 3, Math.min(a3 + 14, g.wallIn - 4)); e >= a3 + 3 && end == 0; e--) {
            int lim = Integer.MAX_VALUE;
            for (int t = -iw - 2; t <= iw + 2; t++) for (int d = eave; d <= e + 2; d++) {
                int cy = g.m.ceilY(cx + t, cz - d);
                if (cy != Integer.MAX_VALUE) lim = Math.min(lim, cy);
            }
            for (int w = 7; w >= 5 && end == 0; w--) if (lim == Integer.MAX_VALUE || F + G3 + w + 3 + (iw + 1) / 2 < lim) {
                end = e;
                wallH = w;
            }
        }
        if (end == 0) return;
        hallEnd = end;
        for (int d = d0; d <= end + 1; d++) {
            for (int t = -iw - 1; t <= iw + 1; t++) {
                int at = Math.abs(t), roof = wallH + 1 + (iw + 1 - at) / 2;
                boolean side = at == iw + 1, back = d == end + 1;
                put(t, 0, d, at <= 1 ? "polished_blackstone" : ((t + d) & 1) == 0 ? "deepslate_tiles" : "polished_tuff");
                if (d < eave) {
                    // under the crown deck the hall is open to the attic on both sides
                    if (!side) for (int y = 1; y < rh; y++) clear(t, y, d);
                    continue;
                }
                for (int y = 1; y < roof; y++) {
                    boolean gable = d == eave && y >= rh;
                    if (side || back || gable) put(t, y, d, hallWall(t, y, d, iw, wallH, end, side));
                    else clear(t, y, d);
                }
                put(t, roof, d, at == 0 ? "waxed_cut_copper" : "waxed_weathered_cut_copper");
                if ((iw + 1 - at) % 2 == 0 && at > 0) put(t, roof + 1, d, "waxed_weathered_cut_copper_slab[type=bottom]");
                if (side) put(t + Integer.signum(t), wallH + 1, d, "waxed_oxidized_cut_copper_slab[type=bottom]");
            }
        }
        // doorways to the attic on both sides
        for (int s = -1; s <= 1; s += 2) for (int d = a3 - 4; d <= a3 - 3; d++) for (int y = 1; y <= 3; y++) clear(s * (iw + 1), y, d);
        // corbels that carry the overhang
        for (int k = 1; k <= 4; k++) {
            for (int d = a3; d <= a3 + 1 + (end - a3) * (5 - k) / 5; d++) for (int t = -iw - 1; t <= iw + 1; t++) {
                put(t, -k, d, k % 2 == 0 ? "polished_blackstone_bricks" : Math.abs(t) == iw + 1 ? "polished_tuff" : "deepslate_bricks");
            }
        }
        furnishHall(iw, d0, end, wallH);
    }

    private String hallWall(int t, int y, int d, int iw, int wallH, int end, boolean side) {
        if (side && d > a3 && d < end && y >= 3 && y <= wallH - 1 && (d - a3) % 4 == 2) return "red_stained_glass";
        if (d == end + 1 && !side && y >= 4) {
            // the sun window behind the throne
            double r = Math.hypot(t, y - wallH);
            if (r < 1.2) return "shroomlight";
            if (r < 3.6) return ((int) Math.floor((Math.atan2(y - wallH, t) + Math.PI) * 8 / Math.PI) & 1) == 0 ? "orange_stained_glass" : "yellow_stained_glass";
        }
        return y == 1 ? "chiseled_polished_blackstone" : g.masonry(G3 + y, cx + t, cz - d);
    }

    private void furnishHall(int iw, int d0, int end, int wallH) {
        // dais in two steps with a stair in the middle
        int dais = end - 3;
        for (int t = -iw; t <= iw; t++) for (int d = dais; d <= end; d++) put(t, 1, d, "polished_blackstone_bricks");
        for (int t = -2; t <= 2; t++) for (int d = end - 1; d <= end; d++) put(t, 2, d, "gilded_blackstone");
        for (int t = -1; t <= 1; t++) {
            put(t, 1, dais - 1, P.stair("polished_blackstone_bricks", 0, false));
            put(t, 2, end - 2, P.stair("polished_blackstone_bricks", 0, false));
        }
        // the throne
        put(0, 3, end - 1, P.stair("polished_blackstone_bricks", 0, false));
        for (int s = -1; s <= 1; s += 2) {
            put(s, 3, end - 1, "polished_blackstone_brick_wall");
            put(s, 3, end, "gilded_blackstone");
            put(s, 4, end, "gilded_blackstone");
            put(s, 5, end, "candle[candles=4,lit=true]");
        }
        for (int y = 3; y <= 5; y++) put(0, y, end, y == 4 ? "gold_block" : "gilded_blackstone");
        put(0, 6, end, "crying_obsidian");
        for (int d = d0; d < dais - 1; d++) for (int t = -1; t <= 1; t++) put(t, 1, d, t == 0 ? "red_carpet" : "black_carpet");
        // the guarded treasure and the steward's ledger
        put(-4, 2, end - 1, "chest[facing=south,type=single]#loot/throne");
        put(4, 2, end - 1, "lectern[facing=south,has_book=true]#ledger:" + (g.keyPlace == null ? "attic" : g.keyPlace));
        // long banners between the windows, chandeliers down the middle
        for (int d = a3 - 1; d <= end; d++) {
            boolean window = d > a3 && d < end && (d - a3) % 4 == 2;
            if (window || (d - a3) % 2 != 0) continue;
            for (int s = -1; s <= 1; s += 2) for (int y = wallH; y >= wallH - 2; y -= 2) put(s * iw, y, d, ((d - a3) % 4 == 0 ? "red" : "black") + "_wall_banner[facing=" + (s > 0 ? "west" : "east") + "]");
        }
        for (int d = a3 + 1; d < dais; d += 5) {
            int top = wallH + (iw + 1) / 2;
            put(0, top, d, P.chain('y'));
            put(0, top - 1, d, "waxed_cut_copper");
            for (int[] o : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (o[0] != 0 || o[1] != 0) put(o[0], top - 1, d + o[1], "dark_oak_fence");
                put(o[0], top - 2, d + o[1], P.lantern(true));
            }
        }
        // the royal guard
        int[][] posts = {{-3, dais - 2}, {3, dais - 2}, {2, d0 + 1}};
        for (int[] p : posts) c.mob(cx + p[0], F + G3 + 1, cz - p[1], "royal_guard");
    }

    // ---- royal vault: b0 = its floor, everything runs west from the shaft in the newel of the Sun Stair ----

    /** Depth of the vault floor under the plaza. */
    static final int DEPTH = 12;

    /** The door as {x0, y0, z0, x1, y1, z1}: four blocks thick, three wide and three high. */
    static int[] door(KGen g) {
        return new int[]{g.cx - 10, g.F - DEPTH + 1, g.cz - 1, g.cx - 7, g.F - DEPTH + 3, g.cz + 1};
    }

    /** What lies on the shelves of the vault; three items on each. */
    private static final String[] SHOW = {"gold_ingot,golden_helmet,gold_ingot", "emerald,golden_sword,emerald", "amethyst_shard,diamond,amethyst_shard", "raw_gold,clock,raw_gold",
            "golden_apple,gold_ingot,golden_apple", "lapis_lazuli,golden_horse_armor,lapis_lazuli", "golden_boots,emerald,golden_leggings", "gold_nugget,golden_chestplate,gold_nugget", "quartz,spyglass,quartz", "gold_ingot,diamond,gold_ingot"};

    private void vault() {
        int b0 = F - DEPTH;
        // antechamber
        KShape.box(c, cx - 7, b0, cz - 3, cx + 1, b0 + 5, cz + 3, "deepslate_bricks");
        KShape.clear(c, cx - 6, b0 + 1, cz - 2, cx - 1, b0 + 4, cz + 2);
        // shaft from the base of the newel down to it
        for (int y = b0 + 5; y <= F; y++) for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) c.set(cx + u, y, cz + v, "deepslate_bricks");
        for (int y = b0 + 1; y <= F + 4; y++) c.set(cx, y, cz, "ladder[facing=west,waterlogged=false]");
        for (int y = b0 + 1; y <= F + 4; y++) c.set(cx + 1, y, cz, "polished_blackstone_bricks");
        for (int y = F + 3; y <= F + 4; y++) {
            c.air(cx - 1, y, cz);
            c.set(cx - 2, y, cz, "cracked_polished_blackstone_bricks#secret");
        }
        // the shell: reinforced deepslate outside, two layers of bedrock, reinforced deepslate as the inner lining
        for (int x = cx - 35; x <= cx - 7; x++) for (int z = cz - 14; z <= cz + 14; z++) for (int y = b0 - 3; y <= b0 + 10; y++) {
            int out = Math.max(Math.max(cx - 31 - x, x - (cx - 11)), Math.max(Math.abs(z - cz) - 10, Math.max(b0 + 1 - y, y - (b0 + 6))));
            if (out <= 0) c.air(x, y, z);
            else c.set(x, y, z, out == 2 || out == 3 ? "bedrock" : "reinforced_deepslate");
        }
        int[] d = door(g);
        for (int z = d[2]; z <= d[5]; z++) for (int y = d[1]; y <= d[4]; y++) {
            boolean lock = z == cz && y == d[1] + 1;
            c.set(d[3], y, z, lock ? "lodestone" : "waxed_oxidized_copper");
            for (int x = d[0] + 1; x < d[3]; x++) c.set(x, y, z, "bedrock");
            c.set(d[0], y, z, lock ? "lodestone" : "waxed_oxidized_copper");
        }
        c.set(cx - 5, b0 + 4, cz - 2, "soul_lantern[hanging=true]");
        c.set(cx - 5, b0 + 4, cz + 2, "soul_lantern[hanging=true]");
        for (int s = -1; s <= 1; s += 2) {
            c.set(cx - 6, b0 + 1, cz + 2 * s, "chiseled_polished_blackstone");
            c.set(cx - 6, b0 + 2, cz + 2 * s, "candle[candles=3,lit=true]");
            c.set(cx - 3, b0 + 3, cz + 2 * s, "black_wall_banner[facing=" + (s > 0 ? "north" : "south") + "]");
        }
        // inside: a gilded way between two rows of pillars to a dais with the reward vault, side aisles full of the crown's wealth
        for (int x = cx - 31; x <= cx - 11; x++) for (int z = cz - 10; z <= cz + 10; z++) {
            int w = Math.abs(z - cz);
            c.set(x, b0, z, w <= 1 ? "gilded_blackstone" : w == 2 ? "gold_block" : (x + z & 1) == 0 ? "polished_blackstone" : "polished_deepslate");
        }
        for (int x = cx - 29; x <= cx - 25; x++) for (int z = cz - 3; z <= cz + 3; z++) c.set(x, b0 + 1, z, x == cx - 25 ? P.stair("polished_blackstone_bricks", 3, false) : "gilded_blackstone");
        c.set(cx - 27, b0 + 2, cz, "vault[facing=east,ominous=true,vault_state=inactive]#royal");
        for (int s = -1; s <= 1; s += 2) {
            String in = s > 0 ? "north" : "south";
            for (int x = cx - 14; x >= cx - 30; x -= 5) {
                for (int y = 1; y <= 6; y++) c.set(x, b0 + y, cz + 5 * s, y == 1 || y == 6 ? "chiseled_polished_blackstone" : "polished_basalt[axis=y]");
                c.set(x, b0 + 4, cz + 4 * s, "red_wall_banner[facing=" + in + "]");
            }
            c.set(cx - 28, b0 + 2, cz + 3 * s, "gold_block");
            c.set(cx - 28, b0 + 3, cz + 3 * s, "candle[candles=4,lit=true]");
            for (int x : new int[]{cx - 13, cx - 21, cx - 29}) {
                c.set(x, b0 + 1, cz + 10 * s, "chest[facing=" + in + ",type=single]#loot/royal_chest");
                c.set(x - 1, b0 + 1, cz + 10 * s, "chiseled_polished_blackstone");
                c.set(x - 1, b0 + 2, cz + 10 * s, "amethyst_cluster[facing=up]");
                c.set(x + 1, b0 + 1, cz + 10 * s, "decorated_pot[facing=" + in + "]");
            }
            for (int x : new int[]{cx - 17, cx - 25}) {
                // heaps of gold and copper against the walls
                for (int a = -2; a <= 2; a++) for (int k = 0; k <= 2; k++) {
                    int h = 3 - Math.abs(a) - k + (int) (g.h3(x + a, k, cz * s, 171) * 1.6);
                    for (int y = 1; y <= Math.min(3, h); y++) c.set(x + a, b0 + y, cz + (10 - k) * s, g.h3(x + a, y, cz + k * s, 172) < 0.3 ? "gold_block" : g.h3(x + a, y, cz + k * s, 172) < 0.65 ? "waxed_copper_block" : "waxed_cut_copper");
                }
                c.set(x, b0 + 6, cz + 7 * s, P.lantern(true));
            }
            c.set(cx - 21, b0 + 6, cz + 2 * s, P.lantern(true));
            // the crown's valuables on show along both long walls, between gilded panels
            for (int x = cx - 30; x <= cx - 12; x++) for (int y = 4; y <= 5; y++) {
                boolean shelf = (x - cx + y & 1) == 0;
                c.set(x, b0 + y, cz + 10 * s, shelf ? "dark_oak_shelf[facing=" + in + "]#rack:" + SHOW[(int) (g.h3(x, y, cz * s, 173) * SHOW.length)] : "gilded_blackstone");
            }
        }
        // the regalia behind the dais
        for (int z = -4; z <= 4; z++) for (int y = 3; y <= 5; y++) {
            boolean shelf = (z + y & 1) == 0;
            c.set(cx - 31, b0 + y, cz + z, shelf ? "dark_oak_shelf[facing=east]#rack:" + (y == 4 ? "golden_sword,golden_helmet,golden_sword" : z == 0 ? "emerald,diamond,emerald" : "gold_ingot,golden_chestplate,gold_ingot") : "gold_block");
        }
    }

    // ---- lanterns over the city ----

    private void lanterns() {
        double r = (g.rp + g.wallIn) / 2.0 + 2;
        int n = g.Rc >= 60 ? 12 : 8;
        for (int k = 0; k < n; k++) {
            double th = 2 * Math.PI * (k + 0.5) / n, rr = r + (k % 2 == 0 ? 0 : g.Rc / 12.0);
            for (int e = 0; e < 5; e++) {
                double a = th + (e + 1) / 2 * (e % 2 == 0 ? 0.08 : -0.08);
                if (lantern(cx + (int) Math.round(Math.cos(a) * rr), cz + (int) Math.round(Math.sin(a) * rr))) {
                    lanterns++;
                    break;
                }
            }
        }
    }

    /** A copper lantern five blocks wide on a chain from the roof, if the air around it is free. */
    private boolean lantern(int x, int z) {
        int top = g.m.ceilY(x, z);
        if (top == Integer.MAX_VALUE) return false;
        int y = Math.min(F + g.G2 + 2, top - 14);
        if (y < F + 20) return false;
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) for (int h = -2; h <= 7; h++) if (c.solid(x + u, y + h, z + v)) return false;
        for (int h = y + 7; h < top; h++) if (c.solid(x, h, z)) return false;
        for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v)), s = Math.abs(u) + Math.abs(v);
            if (m <= 1) c.set(x + u, y, z + v, "waxed_cut_copper");
            for (int h = 1; h <= 3; h++) {
                if (m <= 1) c.set(x + u, y + h, z + v, "ochre_froglight[axis=y]");
                else if (s == 4) c.set(x + u, y + h, z + v, "waxed_weathered_cut_copper");
                else if (h == 2 || s == 2) c.set(x + u, y + h, z + v, "orange_stained_glass");
            }
            c.set(x + u, y + 4, z + v, s == 4 ? "waxed_weathered_cut_copper_slab[type=bottom]" : "waxed_weathered_cut_copper");
            if (m <= 1) c.set(x + u, y + 5, z + v, "waxed_cut_copper");
        }
        c.set(x, y - 1, z, P.lantern(true));
        for (int h = y + 6; h < top; h++) {
            if (h == top - 1) c.up(x, h, z, P.chain('y'));
            else c.set(x, h, z, P.chain('y'));
        }
        return true;
    }

    // ---- the watch ----

    /** Iron golems on the lower bridges and in the gate galleries of the ring wall. */
    private void watch() {
        int[] dx = {1, 0, -1, 0}, dz = {0, 1, 0, -1};
        int mid = (g.a1 + g.wallIn + 4) / 2;
        for (int k = 0; k < 4; k++) {
            if (guard(cx + dx[k] * (g.wallIn + 7) + dz[k] * 2, cz + dz[k] * (g.wallIn + 7) + dx[k] * 2, F + g.G1 - 1, F + g.G1 + 3)) watch++;
            if (g.wallIn - g.a1 > 14 && guard(cx + dx[k] * mid, cz + dz[k] * mid, F + g.G1 - 1, F + g.G1 + 10)) watch++;
        }
    }

    private boolean guard(int x, int z, int y0, int y1) {
        for (int y = y1; y >= y0; y--) {
            if (!c.solid(x, y - 1, z)) continue;
            boolean free = true;
            for (int u = -1; u <= 1 && free; u++) for (int v = -1; v <= 1 && free; v++) for (int h = u == 0 && v == 0 ? 0 : 1; h < 3 && free; h++) free = !c.solid(x + u, y + h, z + v);
            if (!free) continue;
            c.mob(x, y, z, "city_guard");
            return true;
        }
        return false;
    }

    String summary() {
        return "throne hall " + (hallEnd > 0 ? "to " + hallEnd : "none") + ", " + lanterns + " great lanterns, " + watch + " city guards, " + c.mobs.size() + " people and guards";
    }
}
