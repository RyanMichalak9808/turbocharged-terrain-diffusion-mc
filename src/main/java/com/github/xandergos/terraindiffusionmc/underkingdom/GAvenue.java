package com.github.xandergos.terraindiffusionmc.underkingdom;

/** The avenue of kings: the road from the great gate to the city between giant statues and bowls of soul fire, and the braziers along the other roads. */
final class GAvenue {
    /** Distance of the statues from the middle of the road, and between two pairs. */
    static final int SIDE = 24, STEP = 36;

    private GAvenue() {
    }

    static void layout(GPlan p) {
        int[] weapons = {GStatue.SWORD, GStatue.AXE, GStatue.HAMMER, GStatue.SPEAR, GStatue.TRIDENT};
        int first = p.Rc + 46, n = 0;
        for (int v = first; v <= p.Rw - 98; v += STEP) {
            // the lanes to the base and the village leave the road here
            for (int s = -1; s <= 1; s += 2) {
                if (Math.abs(v - GPlan.BASE_V) < 16 || Math.abs(v - GPlan.GATE_LANE) < 16 || Math.abs(v - GRail.BASE_V) < 16) continue;
                int weapon = weapons[(n + (s > 0 ? 0 : 2)) % weapons.length], reign = n * 2 + (s > 0 ? 1 : 0), side = s;
                p.add(GPart.local(p, "king", s * SIDE, v, s > 0 ? 3 : 1, 17, 11, true, c -> GStatue.king(c, weapon, reign, false)));
            }
            n++;
            int b = v + STEP / 2;
            if (b < p.Rw - 74 && Math.abs(b - GPlan.BASE_V) > 9 && Math.abs(b - GPlan.GATE_LANE) > 9 && Math.abs(b - GRail.BASE_V) > 9) for (int s = -1; s <= 1; s += 2) brazier(p, s * 15, b);
        }
        // two armoured guardians outside the gate
        for (int s = -1; s <= 1; s += 2) {
            int weapon = s < 0 ? GStatue.SPEAR : GStatue.AXE;
            p.add(GPart.local(p, "guardian", s * 28, p.Rw + 88, 0, 17, 11, true, c -> GStatue.king(c, weapon, 1, true)));
        }
        for (int k = 0; k < 2; k++) for (int s = -1; s <= 1; s += 2) brazier(p, s * 14, p.Rw + 104 + k * 22);
        // the back road
        for (int k = 0; k < 3; k++) {
            if (k != 1) continue;
            for (int r = p.Rc + 34; r <= 384; r += 44) for (int s = -1; s <= 1; s += 2) {
                int v = -r;
                if (Math.abs(v - GPlan.QUARRY_V) < 12 || Math.abs(v - GHalls.MARKET_V) < 36 || Math.abs(v - GHalls.CRAFT_V) < 12) continue;
                brazier(p, s * 10, v);
            }
        }
    }

    static void brazier(GPlan p, int u, int v) {
        p.add(GPart.local(p, "brazier", u, v, 0, 5, 5, true, GAvenue::brazier));
    }

    /** A bowl of soul fire on a stepped pedestal. */
    static void brazier(GCanvas c) {
        int g = c.ground(0, 0);
        for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++) {
            int s = Math.abs(u) + Math.abs(v);
            if (s == 4) continue;
            c.leg(u, g + 1, v, "@black");
            c.b(u, g + 1, v, "@black");
            if (s <= 2) for (int y = 2; y <= 4; y++) c.b(u, g + y, v, y == 3 && s == 2 ? "waxed_oxidized_cut_copper" : "polished_blackstone_bricks");
        }
        GWall.bowl(c, 0, g + 6, 0, 3.2, 4);
    }
}
