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

    /** Half the width of the hall inside, where its south wall stands and how high its walls are; d of the front wall is hallEnd + 1. */
    private int iw, eave, wallH;
    /** The grand stair: first row, last row of its upper flights and the outer edge of the forecourt; 0 without one. */
    private int foot, head, brink;

    private void throneHall() {
        iw = Math.max(5, Math.min(8, (int) Math.round(0.4 * a3)));
        eave = a3 + 2 - rh;
        // the forecourt and the stair up to it from the bridge in front of the upper hall
        foot = a3 + 2;
        head = foot + 2 + g.S - (iw - 2);
        brink = Math.min(head + 8, g.wallIn - 2);
        int end = 0;
        if (brink >= head + 3 && head >= a3 + 8) {
            int lim = lowest(iw + 7, eave, brink + 1);
            for (int w = 7; w >= 5 && end == 0; w--) if (lim == Integer.MAX_VALUE || F + G3 + w + 3 + (iw + 1) / 2 < lim) {
                end = head - 3;
                wallH = w;
            }
        }
        boolean grand = end > 0;
        // without room for it: the longest hall that stays under the measured roof and off the ring wall
        for (int e = Math.max(a3 + 3, Math.min(a3 + 14, g.wallIn - 4)); e >= a3 + 3 && end == 0; e--) {
            int lim = lowest(iw + 2, eave, e + 2);
            for (int w = 7; w >= 5 && end == 0; w--) if (lim == Integer.MAX_VALUE || F + G3 + w + 3 + (iw + 1) / 2 < lim) {
                end = e;
                wallH = w;
            }
        }
        if (!grand) foot = head = brink = 0;
        if (end == 0) return;
        hallEnd = end;
        for (int d = well + 2; d <= end + 1; d++) {
            for (int t = -iw - 1; t <= iw + 1; t++) {
                int at = Math.abs(t), roof = wallH + 1 + (iw + 1 - at) / 2;
                boolean side = at == iw + 1;
                put(t, 0, d, at <= 1 ? "polished_blackstone" : ((t + d) & 1) == 0 ? "deepslate_tiles" : "polished_tuff");
                if (d < eave) {
                    // the robing room under the crown deck is open to the attic on both sides
                    if (!side) for (int y = 1; y < rh; y++) clear(t, y, d);
                    continue;
                }
                for (int y = 1; y < roof; y++) {
                    if (side || d == eave || d == end + 1) put(t, y, d, hallWall(t, y, d, end, side));
                    else clear(t, y, d);
                }
                put(t, roof, d, at == 0 ? "waxed_cut_copper" : "waxed_weathered_cut_copper");
                if ((iw + 1 - at) % 2 == 0 && at > 0) put(t, roof + 1, d, "waxed_weathered_cut_copper_slab[type=bottom]");
                if (side) put(t + Integer.signum(t), wallH + 1, d, "waxed_oxidized_cut_copper_slab[type=bottom]");
            }
        }
        // the sovereign's own doors beside the throne, to the robing room and the attic
        for (int s = -1; s <= 1; s += 2) for (int t = dais() + 1; t <= iw; t++) for (int y = 1; y <= 3; y++) clear(s * t, y, eave);
        // corbels that carry the overhang
        for (int k = 1; k <= 4; k++) {
            for (int d = a3; d <= a3 + 1 + (end - a3) * (5 - k) / 5; d++) for (int t = -iw - 1; t <= iw + 1; t++) {
                put(t, -k, d, k % 2 == 0 ? "polished_blackstone_bricks" : Math.abs(t) == iw + 1 ? "polished_tuff" : "deepslate_bricks");
            }
        }
        if (grand) {
            grandStair();
            portal(end);
        }
        furnishHall(end);
    }

    /** The lowest point of the roof over a stretch of the north side. */
    private int lowest(int w, int d0, int d1) {
        int lim = Integer.MAX_VALUE;
        for (int t = -w; t <= w; t++) for (int d = d0; d <= d1; d++) {
            int cy = g.m.ceilY(cx + t, cz - d);
            if (cy != Integer.MAX_VALUE) lim = Math.min(lim, cy);
        }
        return lim;
    }

    /** Half the width of the dais: one or two blocks beside it stay free for the doors. */
    private int dais() {
        return iw < 7 ? iw - 1 : iw - 2;
    }

    private String hallWall(int t, int y, int d, int end, boolean side) {
        if (side && d > a3 && d < end && y >= 3 && y <= wallH - 1 && (d - a3) % 4 == 2) return "red_stained_glass";
        if (!side) {
            // a sun of glass and light behind the throne, and another above the great door
            double r = Math.hypot(t, y - (d == eave ? wallH : wallH + 1.5));
            if (r < 1.2) return "shroomlight";
            if (r < (d == eave ? 3.6 : 2.7)) return ((int) Math.floor((Math.atan2(y - wallH, t) + Math.PI) * 8 / Math.PI) & 1) == 0 ? "orange_stained_glass" : "yellow_stained_glass";
        }
        return y == 1 ? "chiseled_polished_blackstone" : g.masonry(G3 + y, cx + t, cz - d);
    }

    /** The colours of the royal standards; {@link KBanners} paints the arms of one house on each. */
    private static final String[] ARMS = {"purple", "blue", "red", "white", "cyan", "yellow", "magenta", "green"};

    // ---- the way up: from the upper hall's north door two flights rise beside the bridge to a forecourt before the throne hall ----

    private void step(int t, int h, int d, String m) {
        c.set(cx + t, F + g.G2 + h, cz - d, m);
    }

    private void grandStair() {
        int G2 = g.G2, n = iw - 2, w0 = iw + 3, w1 = iw + 6, up = G3 - G2;
        // a level landing in front of the door, over the first arch of the bridge
        for (int d = a3 + 1; d <= foot + 2; d++) for (int t = -4; t <= 4; t++) {
            step(t, -1, d, "polished_blackstone_bricks");
            step(t, 0, d, t == 0 ? "waxed_cut_copper" : Math.abs(t) == 4 ? "polished_blackstone_bricks" : (t + d & 1) == 0 ? "polished_blackstone" : "polished_tuff");
            for (int h = 1; h <= 6; h++) c.air(cx + t, F + G2 + h, cz - d);
        }
        for (int t = -3; t <= 3; t++) step(t, 1, foot + 2, P.slab("polished_blackstone_bricks", false));
        for (int s = -1; s <= 1; s += 2) {
            // the lower flight, away from the bridge
            for (int i = 0; i < n; i++) for (int k = -1; k <= 3; k++) {
                int t = s * (5 + i), d = foot + k;
                boolean rail = k < 0 || k > 2;
                if (rail && k < 0 && c.solid(cx + t, F + G2 + i + 1, cz - d)) continue;
                for (int h = -2; h <= i; h++) if (h > i - 4) step(t, h, d, h == i - 3 ? "polished_tuff" : "deepslate_bricks");
                step(t, i + 1, d, rail ? "polished_blackstone_bricks" : P.stair(k == 1 ? "red_nether_bricks" : "polished_blackstone_bricks", s > 0 ? 1 : 3, false));
                if (rail) step(t, i + 2, d, "polished_blackstone_brick_wall");
                else for (int h = i + 2; h <= i + 7; h++) c.air(cx + t, F + G2 + h, cz - d);
            }
            // where it turns
            for (int d = foot - 1; d <= foot + 2; d++) for (int t = w0; t <= w1 + 1; t++) {
                boolean rail = d < foot || t > w1;
                if (d < foot && c.solid(cx + s * t, F + G2 + n + 1, cz - d)) continue;
                for (int h = n - 4; h <= n; h++) step(s * t, h, d, h == n ? rail ? "polished_blackstone_bricks" : t == w0 || t == w1 ? "polished_blackstone" : "red_nether_bricks" : h == n - 4 ? "polished_tuff" : "deepslate_bricks");
                if (rail) step(s * t, n + 1, d, "polished_blackstone_brick_wall");
                else for (int h = n + 1; h <= n + 7; h++) c.air(cx + s * t, F + G2 + h, cz - d);
            }
            step(s * (w1 + 1), n + 1, foot - 1, "chiseled_polished_blackstone");
            step(s * (w1 + 1), n + 2, foot - 1, P.lantern(false));
            // the upper flight, along the hall to the forecourt
            for (int d = foot + 3; d <= head; d++) for (int t = w0 - 1; t <= w1 + 1; t++) {
                int h = n + 1 + d - foot - 3;
                boolean rail = t < w0 || t > w1;
                for (int y = h - 4; y < h; y++) step(s * t, y, d, y == h - 4 ? "polished_tuff" : "deepslate_bricks");
                step(s * t, h, d, rail ? "polished_blackstone_bricks" : P.stair(t == w0 || t == w1 ? "polished_blackstone_bricks" : "red_nether_bricks", 0, false));
                if (rail) {
                    boolean post = (d - foot) % 4 == 3;
                    step(s * t, h + 1, d, post ? "chiseled_polished_blackstone" : "polished_blackstone_brick_wall");
                    if (post) step(s * t, h + 2, d, (d - foot) % 8 == 3 ? ARMS[d & 7] + "_banner[rotation=8]" : P.lantern(false));
                } else for (int y = h + 1; y <= h + 6; y++) c.air(cx + s * t, F + G2 + y, cz - d);
            }
            // piers under the turn, down to the plaza
            for (int d = foot; d <= foot + 2; d++) for (int t = w0; t <= w0 + 2; t++) for (int y = 1; y < G2 + n - 4; y++) {
                boolean core = t == w0 + 1 && d == foot + 1;
                c.set(cx + s * t, F + y, cz - d, y % 8 == 7 ? "chiseled_tuff_bricks" : core ? "polished_blackstone_bricks" : g.masonry(y, cx + s * t, cz - d));
            }
        }
        // the forecourt
        for (int d = hallEnd + 1; d <= brink; d++) for (int t = -w1 - 1; t <= w1 + 1; t++) {
            int at = Math.abs(t);
            if (d <= head && at > iw + 1) continue;
            boolean edge = d == brink || at == w1 + 1 && d > head;
            step(t, up - 1, d, "deepslate_bricks");
            if (d == brink || d % 4 == 0) step(t, up - 2, d, "polished_tuff");
            step(t, up, d, edge ? "polished_blackstone_bricks" : at <= 1 ? t == 0 ? "waxed_cut_copper" : "polished_blackstone" : ((t + d) & 1) == 0 ? "deepslate_tiles" : "polished_tuff");
            if (d > hallEnd + 1) for (int y = 1; y <= 6; y++) c.air(cx + t, F + G3 + y, cz - d);
            if (edge) {
                boolean post = (d == brink ? at : brink - d) % 5 == 0;
                step(t, up + 1, d, post ? "chiseled_polished_blackstone" : "polished_blackstone_brick_wall");
                if (post) step(t, up + 2, d, (d == brink ? at / 5 : d) % 2 == 1 ? ARMS[(at / 5 * 3 + d + (t > 0 ? 4 : 0)) & 7] + "_banner[rotation=8]" : P.lantern(false));
            }
        }
        // columns that carry it, on the parapets of the bridge
        for (int d : new int[]{head, brink - 1}) for (int s = -1; s <= 1; s += 2) {
            for (int y = 0; y < up - 1; y++) step(4 * s, y, d, y % 5 == 4 ? "chiseled_tuff_bricks" : "polished_blackstone_bricks");
            for (int k = 1; k <= 3; k++) for (int y = up - 1 - (4 - k); y < up - 1; y++) for (int q = -1; q <= 1; q += 2) {
                if (Math.abs(4 * s + k * q) >= 1) step(4 * s + k * q, y, d, "deepslate_bricks");
            }
            step(3 * s, up - 5, d, P.lantern(true));
        }
        for (int s = -1; s <= 1; s += 2) c.set(cx + s * 4, F + G2 + 1, cz - a3 - 1, "chiseled_polished_blackstone");
        for (int s = -1; s <= 1; s += 2) c.set(cx + s * 4, F + G2 + 2, cz - a3 - 1, P.lantern(false));
    }

    /** The great door of the hall: a pointed arch in a gilded frame between banners and fires. */
    private void portal(int end) {
        int top = wallH - 1;
        for (int t = -3; t <= 3; t++) for (int y = 1; y <= top + 1; y++) {
            int at = Math.abs(t);
            boolean open = at <= 2 && y <= top - (at == 2 ? 1 : 0);
            if (open) clear(t, y, end + 1);
            else put(t, y, end + 1, at == 3 && y == top + 1 ? "chiseled_polished_blackstone" : y > top ? "gilded_blackstone" : "polished_blackstone");
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int y = 5; y >= 3; y -= 2) put(s * 5, y, end + 2, (y == 5 ? "black" : "red") + "_wall_banner[facing=north]");
            put(s * 4, 1, end + 2, "chiseled_polished_blackstone");
            put(s * 4, 2, end + 2, "campfire[lit=true]");
            c.mob(cx + s * 3, F + G3 + 1, cz - end - 3, "royal_guard");
        }
        for (int d = end + 1; d <= brink - 2; d++) for (int t = -1; t <= 1; t++) put(t, 1, d, t == 0 ? "red_carpet" : "black_carpet");
    }

    private void furnishHall(int end) {
        // dais in two steps with a stair in the middle; the sovereign looks down the hall to the door
        int w = dais(), front = eave + 4;
        for (int t = -w; t <= w; t++) for (int d = eave + 1; d <= front; d++) put(t, 1, d, "polished_blackstone_bricks");
        for (int t = -2; t <= 2; t++) for (int d = eave + 1; d <= eave + 2; d++) put(t, 2, d, "gilded_blackstone");
        for (int t = -1; t <= 1; t++) {
            put(t, 1, front + 1, P.stair("polished_blackstone_bricks", 2, false));
            put(t, 2, eave + 3, P.stair("polished_blackstone_bricks", 2, false));
        }
        // the throne
        put(0, 3, eave + 2, P.stair("polished_blackstone_bricks", 2, false));
        for (int s = -1; s <= 1; s += 2) {
            put(s, 3, eave + 2, "polished_blackstone_brick_wall");
            put(s, 3, eave + 1, "gilded_blackstone");
            put(s, 4, eave + 1, "gilded_blackstone");
            put(s, 5, eave + 1, "candle[candles=4,lit=true]");
            put(s * w, 2, front, "black_banner[rotation=8]");
        }
        for (int y = 3; y <= 5; y++) put(0, y, eave + 1, y == 4 ? "gold_block" : "gilded_blackstone");
        put(0, 6, eave + 1, "crying_obsidian");
        for (int d = front + 2; d <= end; d++) for (int t = -1; t <= 1; t++) put(t, 1, d, t == 0 ? "red_carpet" : "black_carpet");
        // the guarded treasure and the steward's ledger
        int k = Math.min(4, w);
        put(-k, 2, eave + 2, "chest[facing=north,type=single]#loot/throne");
        put(k, 2, eave + 2, "lectern[facing=north,has_book=true]#ledger:" + (g.keyPlace == null ? "attic" : g.keyPlace));
        // the arms of eight houses between the windows, each hung twice, chandeliers down the middle
        for (int d = a3 - 2, i = 0; d <= end; d++) {
            boolean window = d > a3 && d < end && (d - a3) % 4 == 2;
            if (window || (d - a3) % 2 != 0) continue;
            for (int s = -1; s <= 1; s += 2, i++) for (int y = wallH; y >= wallH - 2; y -= 2) put(s * iw, y, d, ARMS[i & 7] + "_wall_banner[facing=" + (s > 0 ? "west" : "east") + "]");
        }
        for (int d = front + 3; d < end; d += 5) {
            int top = wallH + (iw + 1) / 2;
            put(0, top, d, P.chain('y'));
            put(0, top - 1, d, "waxed_cut_copper");
            for (int[] o : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (o[0] != 0 || o[1] != 0) put(o[0], top - 1, d + o[1], "dark_oak_fence");
                put(o[0], top - 2, d + o[1], P.lantern(true));
            }
        }
        // fire bowls along the walls, under the windows
        for (int d = a3 + 2; d < end; d += 4) for (int s = -1; s <= 1; s += 2) {
            put(s * iw, 1, d, "chiseled_polished_blackstone");
            put(s * iw, 2, d, P.lantern(false));
        }
        // the royal guard
        for (int s = -1; s <= 1; s += 2) c.mob(cx + 3 * s, F + G3 + 1, cz - front - 2, "royal_guard");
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
            // the armor of eight kings, on guard between the pillars
            for (int i = 0; i < 4; i++) {
                int x = cx - 12 - 5 * i;
                c.set(x, b0 + 1, cz + 5 * s, "chiseled_polished_blackstone");
                c.mob(x, b0 + 2, cz + 5 * s, "stand:royal:" + (s > 0 ? 180 : 0) + ":" + (i + (s > 0 ? 4 : 0)));
            }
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

    /** Bowls of light in copper rings all over the roof of the hollow, so that whoever comes down on the keep is seen; {@link GCeiling} goes on with them outside. */
    private void roofLights() {
        for (int gu = -6; gu <= 6; gu++) for (int gv = -6; gv <= 6; gv++) {
            int u = gu * 14 + ((gv & 1) == 0 ? 0 : 7) + (int) (g.h3(gu, 0, gv, 243) * 7) - 3, v = gv * 13 + (int) (g.h3(gu, 1, gv, 243) * 7) - 3;
            if (Math.hypot(u, v) > g.Rc || Math.hypot(u, v) < 9) continue;
            for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) {
                double d = Math.hypot(a, b);
                int x = cx + u + a, z = cz + v + b, top = g.m.ceilY(x, z);
                if (d > 3.3 || top == Integer.MAX_VALUE || c.solid(x, top - 1, z) || c.solid(x, top - 2, z)) continue;
                c.up(x, top - 1, z, d > 2.4 ? "waxed_weathered_cut_copper" : "ochre_froglight[axis=y]");
            }
        }
    }

    private void lanterns() {
        roofLights();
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
