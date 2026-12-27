package com.github.xandergos.terraindiffusionmc.underkingdom;

/** The kings of the kingdom in stone: crowned, bearded and cloaked, each with the weapon of the reign. About 45 blocks tall with the plinth. */
final class GStatue {
    static final int SWORD = 0, HAMMER = 1, AXE = 2, SPEAR = 3, TRIDENT = 4;

    private GStatue() {
    }

    /** Origin at the middle of the plinth on the ground, looking forward. */
    static void king(GCanvas c, int weapon, int reign, boolean guard) {
        for (int u = -9; u <= 9; u++) for (int v = -9; v <= 9; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v)), s = Math.abs(u) + Math.abs(v);
            for (int y = 1; y <= 8; y++) {
                int lim = y <= 2 ? 9 : y == 3 ? 8 : y >= 7 ? 8 : 7;
                if (m > lim || s > 2 * lim - 2) continue;
                String b = y == 1 ? "@rough" : y == 3 || y == 7 ? "polished_tuff" : y == 8 ? "polished_deepslate"
                        : m == lim && y >= 4 && y <= 6 && Math.min(Math.abs(u), Math.abs(v)) <= 4 ? "polished_blackstone_bricks" : "deepslate_bricks";
                c.b(u, y, v, b);
            }
            if (m <= 9 && s <= 16) c.leg(u, 0, v, "@rough");
        }
        // the name plate: crossed bars of gilded stone around the reign's gem
        for (int k = -3; k <= 3; k++) {
            c.b(k, 5, 7, Math.abs(k) == 3 ? "chiseled_polished_blackstone" : "gilded_blackstone");
            if (Math.abs(k) <= 1) c.b(k, 5, 7, k == 0 ? "sea_lantern" : "waxed_cut_copper");
        }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) {
            c.b(8 * s, 9, 8 * t, "polished_blackstone_brick_wall");
            c.lamp(8 * s, 10, 8 * t, true, false);
        }
        GWall.shifted(c, 0, 8, 0, 0, k -> figure(k, weapon, reign, guard));
    }

    private static void figure(GCanvas c, int weapon, int reign, boolean guard) {
        boolean upright = weapon >= AXE;
        String cloak = guard ? "@armor" : reign % 3 == 0 ? "red_nether_bricks" : reign % 3 == 1 ? "polished_blackstone_bricks" : "dark_prismarine";
        String metal = "waxed_copper_block", robe = guard ? "@armor" : "@stat", skin = "polished_tuff";
        // cloak: falls from the shoulders and spreads on the plinth behind the figure
        for (int y = 1; y <= 27; y++) {
            double t = y / 27.0, half = 7.6 - 2.2 * t, back = -5.4 + 2.2 * t;
            for (int u = -8; u <= 8; u++) {
                if (Math.abs(u) > half) continue;
                double fold = 0.7 * Math.sin(u * 1.7 + y * 0.12);
                int v0 = (int) Math.round(back + fold + 0.05 * u * u);
                c.b(u, y, v0, cloak);
                c.b(u, y, v0 + 1, cloak);
                if (y == 1 || y == 2) c.b(u, y, v0, "waxed_cut_copper");
            }
        }
        // legs in greaves under a split robe
        for (int s = -1; s <= 1; s += 2) {
            c.limb(s * 2.7, 1, 0.6, s * 2.5, 13, 0, 2.3, 2.6, "@armor");
            c.ball(s * 2.7, 1.2, 2.4, 2.2, 1.6, 3.4, "@armor");
            c.ball(s * 2.6, 8, 1.8, 1.6, 1.8, 1.4, metal);
        }
        for (int y = 2; y <= 14; y++) {
            double t = 1 - y / 14.0, ru = 5 + 1.6 * t, rv = 3.4 + 1.2 * t;
            for (int u = -8; u <= 8; u++) for (int v = -6; v <= 6; v++) {
                double e = u * u / (ru * ru) + v * v / (rv * rv);
                if (e > 1.1 || e < 0.45) continue;
                if (v > 0 && Math.abs(u) <= 1.2 + 2.2 * t) continue;
                boolean pleat = Math.floorMod(u, 3) == 0;
                if (pleat && e > 0.96) continue;
                c.b(u, y, v, y == 2 ? "waxed_cut_copper" : robe);
            }
        }
        // belt, breastplate, collar
        c.limb(0, 14.5, 0, 0, 15.5, 0, 4.6, 4.6, metal);
        for (int y = 16; y <= 26; y++) {
            double t = (y - 16) / 10.0, ru = 4.4 + 1.7 * Math.sin(Math.min(1, t * 1.15) * Math.PI / 2), rv = 3 + 0.9 * Math.sin(t * Math.PI * 0.8);
            for (int u = -7; u <= 7; u++) for (int v = -5; v <= 5; v++) {
                if (u * u / (ru * ru) + v * v / (rv * rv) > 1) continue;
                c.b(u, y, v, "@armor");
            }
        }
        // the sun of the kingdom on the chest
        for (int u = -2; u <= 2; u++) for (int y = 19; y <= 23; y++) {
            int k = Math.abs(u) + Math.abs(y - 21);
            if (k <= 2) for (int v = 5; v >= 2; v--) if (c.full(u, y, v)) {
                c.b(u, y, v, k == 0 ? "sea_lantern" : "waxed_cut_copper");
                break;
            }
        }
        c.ball(0, 26.5, 0, 4.2, 1.8, 3.6, metal);
        // shoulders and arms
        for (int s = -1; s <= 1; s += 2) {
            c.ball(s * 7, 25, 0, 3.3, 2.8, 3.3, "@armor");
            c.ring(s * 7, 23, 23, 0, 2.2, 3.4, metal);
            boolean holds = upright && s > 0;
            if (holds) {
                c.limb(7.4, 24, 0, 9, 18.5, 2, 2, 1.8, robe);
                c.limb(9, 18.5, 2, 9.6, 21, 6.4, 1.8, 1.6, "@armor");
                c.ball(9.8, 21.4, 7, 1.8, 1.8, 1.6, skin);
            } else if (upright) {
                // the other hand rests on the belt
                c.limb(-7.4, 24, 0, -8.6, 17.5, 1, 2, 1.8, robe);
                c.limb(-8.6, 17.5, 1, -4, 15.5, 4.4, 1.8, 1.5, "@armor");
                c.ball(-3.6, 15.5, 4.8, 1.6, 1.5, 1.4, skin);
            } else {
                c.limb(s * 7.4, 24, 0, s * 7.6, 18.5, 2.6, 2, 1.8, robe);
                c.limb(s * 7.6, 18.5, 2.6, s * 1.4, 18.5, 7, 1.8, 1.5, "@armor");
                c.ball(s, 18.6, 7.4, 1.7, 1.6, 1.5, skin);
            }
        }
        // head: brow, eyes, beard, crown
        c.limb(0, 27, 0, 0, 29, 0, 2, 2, skin);
        c.ball(0, 32, 0.2, 3.4, 4, 3.5, skin);
        c.b(0, 32, 4, skin);
        c.b(0, 31, 4, skin);
        for (int u = -2; u <= 2; u++) c.b(u, 33, 4, u == 0 ? skin : "tuff_bricks");
        for (int s = -1; s <= 1; s += 2) {
            c.b(s * 2, 32, 3, "soul_lantern[hanging=false]");
            c.b(s, 32, 3, "sea_lantern");
            c.b(s * 2, 32, 3, "sea_lantern");
        }
        if (guard) {
            // a closed helm instead of a beard and crown
            for (int y = 28; y <= 36; y++) for (int u = -4; u <= 4; u++) for (int v = -4; v <= 5; v++) {
                double d = Math.hypot(u, v * 0.95);
                if (d > 4.3 || d < 3.1 && y < 36) continue;
                boolean slit = v > 1 && (y == 32 && Math.abs(u) <= 2 || u == 0 && y >= 28 && y <= 31);
                c.b(u, y, v, slit ? "sea_lantern" : "@armor");
            }
            c.limb(0, 37, 3, 0, 38, -4, 0.8, 1.4, cloak);
            c.limb(0, 38, -4, 0, 30, -5.5, 1.4, 0.8, cloak);
        } else {
            for (int y = 21; y <= 30; y++) {
                double half = Math.min(3.2, (y - 20) * 0.45);
                for (int u = -3; u <= 3; u++) if (Math.abs(u) <= half) {
                    int v1 = y >= 28 ? 4 : 5;
                    for (int v = 3; v <= v1; v++) if (y > 24 || v >= 4) c.b(u, y, v, (u + y & 1) == 0 ? "smooth_quartz" : "calcite");
                }
            }
            for (int u = -2; u <= 2; u++) if (u != 0) c.b(u, 30, 4, "calcite");
            c.ring(0, 28, 33, -0.6, 3, 4, "calcite");
            for (int y = 28; y <= 33; y++) for (int u = -2; u <= 2; u++) c.b(u, y, y > 30 ? 3 : 4, y > 30 ? (y == 32 && u != 0 ? "sea_lantern" : skin) : y == 30 && u != 0 || y < 30 ? "calcite" : skin);
            c.ring(0, 35, 36, 0, 2.8, 4.2, "gold_block");
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4 + Math.PI / 2;
                int u = (int) Math.round(Math.cos(a) * 3.7), v = (int) Math.round(Math.sin(a) * 3.7);
                c.b(u, 37, v, "gold_block");
                if (k % 2 == 0) {
                    c.b(u, 38, v, "gold_block");
                    c.b(u, 39, v, k == 0 ? "sea_lantern" : "waxed_cut_copper");
                }
            }
            c.disc(0, 36, 0, 2.8, "red_wool");
            c.disc(0, 37, 0, 1.8, "red_wool");
        }
        weapon(c, weapon);
    }

    /** Weapons as long as the king is tall; blades of pale stone with a glowing fuller. */
    private static void weapon(GCanvas c, int kind) {
        if (kind == SWORD) {
            for (int y = 1; y <= 16; y++) for (int u = -2; u <= 2; u++) {
                int half = y <= 2 ? y - 1 : 2;
                if (Math.abs(u) > half) continue;
                c.b(u, y, 8, u == 0 ? (y % 3 == 0 ? "sea_lantern" : "light_blue_stained_glass") : Math.abs(u) == 2 ? "smooth_quartz" : "polished_diorite");
            }
            for (int u = -6; u <= 6; u++) c.box(u, 17, 7, u, Math.abs(u) >= 5 ? 18 : 17, 8, "waxed_cut_copper");
            c.limb(0, 18, 8, 0, 21, 8, 0.8, 0.8, "polished_blackstone");
            c.ball(0, 22.5, 8, 1.6, 1.6, 1.3, "gold_block");
        } else if (kind == HAMMER) {
            for (int u = -5; u <= 5; u++) for (int y = 1; y <= 7; y++) for (int v = 6; v <= 10; v++) {
                boolean rim = Math.abs(u) >= 4, edge = (y == 1 || y == 7) && (v == 6 || v == 10);
                if (edge) continue;
                c.b(u, y, v, rim ? "polished_deepslate" : Math.abs(u) == 3 ? "waxed_cut_copper" : (v == 10 && y == 4 && Math.abs(u) <= 1) ? "sea_lantern" : "deepslate_tiles");
            }
            c.limb(0, 8, 8, 0, 21, 8, 0.9, 0.9, "stripped_dark_oak_log[axis=y]");
            for (int y = 9; y <= 21; y += 4) c.box(-1, y, 7, 1, y, 9, "waxed_cut_copper");
            c.ball(0, 22, 8, 1.5, 1.2, 1.5, "gold_block");
        } else {
            for (int y = 1; y <= 34; y++) {
                c.box(9, y, 7, 10, y, 8, y % 7 == 0 ? "waxed_cut_copper" : "stripped_dark_oak_log[axis=y]");
            }
            if (kind == AXE) {
                for (int s = -1; s <= 1; s += 2) for (int d = 1; d <= 6; d++) for (int y = -5; y <= 5; y++) {
                    double lim = 1.6 + d * 0.62;
                    if (Math.abs(y) > lim) continue;
                    int u = s > 0 ? 10 + d : 9 - d;
                    c.b(u, 30 + y, 7, d >= 5 ? "smooth_quartz" : d == 3 && y == 0 ? "sea_lantern" : "polished_diorite");
                    if (d < 5) c.b(u, 30 + y, 8, "polished_diorite");
                }
                c.box(9, 35, 7, 10, 37, 8, "smooth_quartz");
            } else if (kind == SPEAR) {
                for (int y = 0; y <= 11; y++) {
                    double half = y < 4 ? 0.5 + y * 0.9 : 3.6 * (1 - (y - 4) / 8.0) + 0.4;
                    for (int u = -3; u <= 4; u++) if (Math.abs(u - 0.5) <= half) c.b(9 + u, 35 + y, 7, (u == 0 || u == 1) && y < 9 ? "light_blue_stained_glass" : "smooth_quartz");
                    if (y < 9) c.box(9, 35 + y, 8, 10, 35 + y, 8, "sea_lantern");
                }
                c.box(7, 33, 7, 12, 34, 8, "waxed_cut_copper");
                for (int y = 32; y >= 24; y--) for (int u = 11; u <= 15; u++) if (u - 11 <= (y - 23) / 2.0) c.b(u, y, 7, "red_wool");
            } else {
                c.box(5, 33, 7, 14, 34, 8, "waxed_cut_copper");
                for (int u : new int[]{5, 9, 10, 13, 14, 6}) {
                    int len = u == 9 || u == 10 ? 11 : 8;
                    for (int y = 0; y < len; y++) c.b(u, 35 + y, 7, y == len - 1 ? "waxed_oxidized_cut_copper" : "prismarine_bricks");
                    c.b(u, 35 + len, 7, "lightning_rod[facing=up]");
                }
            }
        }
    }
}
