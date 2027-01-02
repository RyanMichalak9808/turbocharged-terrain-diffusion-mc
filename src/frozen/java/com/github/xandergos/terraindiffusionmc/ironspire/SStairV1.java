package com.github.xandergos.terraindiffusionmc.ironspire;

/**
 * The one staircase every building of an Ironspire uses: a square well of nine by nine blocks with two blocks wide flights
 * around a solid core. One turn rises {@value SPlanV1#TURN}: three steps along each side, a flat landing in each corner. The
 * corner at the front right is the landing of a floor; doors open from it to the front or to the right, onto flat ground.
 */
final class SStairV1 {
    private SStairV1() {
    }

    /** Builds the well around the canvas's origin from the floor at {@code y0} up to the one at {@code y1}; the walls end at {@code wallTop}. */
    static void build(SCanvasV1 c, int y0, int y1, int wallTop, String brick, String step) {
        for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            for (int y = y0 - 1; y <= wallTop; y++) c.b(u, y, v, m == 4 || m <= 1 && y <= y1 || y <= y0 ? brick : "air");
        }
        for (int base = y0; base < y1; base += SPlanV1.TURN) {
            for (int k = 1; k <= SPlanV1.TURN; k++) {
                int side = (k - 1) / 3, n = (k - 1) % 3, y = base + k;
                // along the right side to the back, along the back to the left, and round to the front
                for (int w = 2; w <= 3; w++) {
                    int u = side == 0 ? w : side == 1 ? 1 - n : side == 2 ? -w : n - 1, v = side == 0 ? 1 - n : side == 1 ? -w : side == 2 ? n - 1 : w;
                    c.step(u, y, v, step, side == 0 ? 2 : side == 1 ? 3 : side == 2 ? 0 : 1);
                    under(c, u, y, v, base, y0, brick);
                }
                if (n == 2) for (int a = 2; a <= 3; a++) for (int b = 2; b <= 3; b++) {
                    int u = side == 0 || side == 3 ? a : -a, v = side < 2 ? -b : b;
                    c.b(u, y, v, brick);
                    // the landing of the next floor is the ceiling over the way in on this one
                    under(c, u, y, v, side == 3 ? y : base, y0, brick);
                }
            }
            for (int s = -1; s <= 1; s += 2) c.b(s, base + 3, s, "waxed_copper_bulb[lit=true,powered=false]");
            for (int s = -1; s <= 1; s += 2) c.b(s, base + 9, -s, "waxed_copper_bulb[lit=true,powered=false]");
        }
    }

    /** What carries a step: the whole way down in the lowest turn, one block above the heads of the turn below. */
    private static void under(SCanvasV1 c, int u, int y, int v, int base, int y0, String brick) {
        for (int k = y - 1; k >= (base == y0 ? y0 : y - 1); k--) c.b(u, k, v, brick);
    }

    /** A doorway from the landing of a floor straight ahead, {@code to} blocks deep. */
    static void front(SCanvasV1 c, int y, int to, String floor) {
        for (int v = 4; v <= to; v++) for (int u = 2; u <= 3; u++) {
            c.b(u, y, v, floor);
            c.clear(u, y + 1, v, u, y + 3, v);
        }
    }

    static void right(SCanvasV1 c, int y, int to, String floor) {
        for (int u = 4; u <= to; u++) for (int v = 2; v <= 3; v++) {
            c.b(u, y, v, floor);
            c.clear(u, y + 1, v, u, y + 3, v);
        }
    }

    /** The grille that closes the way up from a floor: bars over the first step, wall above them. */
    static void grille(SCanvasV1 c, int y, String brick) {
        for (int u = 2; u <= 3; u++) {
            for (int k = 2; k <= 4; k++) c.b(u, y + k, 1, "iron_bars");
            for (int k = 5; k < SPlanV1.TURN; k++) c.b(u, y + k, 1, brick);
        }
    }
}
