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
        for (int v = first; v <= p.Rw - 66; v += STEP) {
            // the lanes to the base and the village leave the road here
            for (int s = -1; s <= 1; s += 2) {
                if (Math.abs(v - GPlan.QUARTER) < 14) continue;
                int weapon = weapons[(n + (s > 0 ? 0 : 2)) % weapons.length], reign = n * 2 + (s > 0 ? 1 : 0), side = s;
                p.add(GPart.local(p, "king", s * SIDE, v, s > 0 ? 3 : 1, 17, 11, true, c -> GStatue.king(c, weapon, reign, false)));
            }
            n++;
            int b = v + STEP / 2;
            if (b < p.Rw - 30 && Math.abs(b - GPlan.QUARTER) > 8) for (int s = -1; s <= 1; s += 2) brazier(p, s * 15, b);
        }
        // two armoured guardians outside the gate
        for (int s = -1; s <= 1; s += 2) {
            int weapon = s < 0 ? GStatue.SPEAR : GStatue.AXE;
            p.add(GPart.local(p, "guardian", s * 26, p.Rw + 44, 0, 17, 11, true, c -> GStatue.king(c, weapon, 1, true)));
        }
        for (int k = 0; k < 2; k++) for (int s = -1; s <= 1; s += 2) brazier(p, s * 14, p.Rw + 64 + k * 26);
        // the other three roads
        int[][] ax = {{1, 0}, {0, -1}, {-1, 0}};
        for (int k = 0; k < 3; k++) {
            if (p.west() == k + 1) continue;
            for (int r = p.Rc + 34; r <= 232; r += 44) for (int s = -1; s <= 1; s += 2) {
                int u = ax[k][0] * r + (ax[k][0] == 0 ? s * 10 : 0), v = ax[k][1] * r + (ax[k][1] == 0 ? s * 10 : 0);
                if (k == 0 && s < 0) continue;  // the aqueduct's side
                brazier(p, u, v);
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
