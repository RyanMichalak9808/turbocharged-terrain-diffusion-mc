package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.List;

/**
 * The great crossbows on the outer wall, one between every two towers, on turntables and aimed out over the moat. For now
 * they only stand there; {@link #places} says where each one is and which way it points, for the day somebody has to fire them.
 */
final class GBallista {
    /** Level of the stock, and how far the pivot stands outward from the middle of the wall. */
    static final int STOCK = GPlan.WALK + 4;
    static final double PIVOT = 1.5;

    private GBallista() {
    }

    /** One ballista: its pivot in the plan's local coordinates and the angle it is aimed at (0 toward the gate, clockwise). */
    record Place(double u, double v, double angle) {
    }

    static List<Place> places(GPlan p) {
        List<Place> all = new ArrayList<>();
        for (int k = 0; k < GWall.TOWERS; k++) {
            double a = 2 * Math.PI * (k + 0.5) / GWall.TOWERS, r = p.Rw + PIVOT;
            // the great gate has its own defences
            if (Math.cos(a) > 0 && Math.abs(Math.sin(a) * r) < GWall.GATE_U + 12) continue;
            all.add(new Place(Math.sin(a) * r, Math.cos(a) * r, a));
        }
        return all;
    }

    static void layout(GPlan p) {
        for (Place b : places(p)) {
            int u = (int) Math.round(b.u), v = (int) Math.round(b.v);
            p.add(GPart.local(p, "ballista", u, v, 0, 15, 15, false, c -> build(c, b.angle)));
        }
    }

    private static void build(GCanvas c, double angle) {
        Frame f = new Frame(c, Math.sin(angle), Math.cos(angle));
        int w = GPlan.WALK, y = STOCK;
        // the turntable on its ring, with a socket for the handspikes
        c.ring(0, w, w, 0, -1, 3.6, "polished_blackstone");
        c.ring(0, w, w, 0, 2.6, 3.6, "waxed_cut_copper");
        c.ring(0, w + 1, w + 1, 0, -1, 2.3, "dark_oak_planks");
        c.ring(0, w + 1, w + 1, 0, 1.6, 2.3, "waxed_exposed_cut_copper");
        c.ring(0, w + 2, w + 2, 0, -1, 1.2, "dark_oak_wood");
        c.b(0, w + 3, 0, "waxed_copper_block");
        // the stock, its slide and the iron-shod foot
        f.limb(-5, y, 0, 8.5, y, 0, 0.95, 0.95, "stripped_spruce_wood");
        f.limb(-5, y, 0, -4, y, 0, 1.1, 1.1, "dark_oak_wood");
        f.limb(3.4, y, 0, 4.8, y, 0, 1.5, 1.5, "waxed_exposed_copper");
        // the two arms bent back, bound in copper, their tips shod
        for (int s = -1; s <= 1; s += 2) {
            f.limb(4.4, y + 0.3, s, 5.2, y + 0.8, 4 * s, 1.05, 0.9, "dark_oak_wood");
            f.limb(5.2, y + 0.8, 4 * s, 3.4, y + 1.2, 8.5 * s, 0.9, 0.65, "stripped_dark_oak_wood");
            f.limb(3.2, y + 1.2, 8.6 * s, 2.8, y + 1.2, 9.2 * s, 0.75, 0.75, "waxed_cut_copper");
            f.limb(5.1, y + 0.8, 3.4 * s, 5.1, y + 0.8, 4.4 * s, 1.15, 1.15, "waxed_cut_copper");
            // the string, drawn back to the lock
            f.limb(2.6, y + 1.3, 8.4 * s, -3, y + 1.2, 0, 0.45, 0.45, "stripped_birch_wood");
        }
        // the bolt on the slide
        f.limb(-3, y + 1.6, 0, 9.5, y + 1.6, 0, 0.5, 0.5, "spruce_wood");
        f.limb(9.5, y + 1.6, 0, 11, y + 1.6, 0, 0.9, 0.5, "polished_deepslate");
        for (int s = -1; s <= 1; s += 2) f.limb(-3.4, y + 1.6, 0, -1.6, y + 1.6, 1.2 * s, 0.5, 0.5, "red_wool");
        // the windlass at the tail
        for (int s = -1; s <= 1; s++) f.b(-5.2, y, 1.6 * s, s == 0 ? "waxed_copper_block" : "waxed_copper_grate");
        // spare bolts and tools beside it, on the side of the city out of the way of the watch
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 2; k++) f.b(4.6 - k * 1.2, w + 1, 5.6 * s, k == 0 && s > 0 ? "barrel[facing=up,open=false]#loot/barrel" : "barrel[facing=up,open=false]#plain");
            f.b(4.6, w + 2, 5.6 * s, "lantern[hanging=false]");
            f.limb(5, w + 1, 7.4 * s, 5, w + 1, 9 * s, 0.6, 0.6, "spruce_wood");
        }
    }

    /** Draws along the aim: {@code d} outward, {@code o} to the right. */
    private record Frame(GCanvas c, double su, double sv) {
        void limb(double d0, double y0, double o0, double d1, double y1, double o1, double r0, double r1, String m) {
            c.limb(d0 * su + o0 * sv, y0, d0 * sv - o0 * su, d1 * su + o1 * sv, y1, d1 * sv - o1 * su, r0, r1, m);
        }

        void b(double d, int y, double o, String m) {
            c.b((int) Math.round(d * su + o * sv), y, (int) Math.round(d * sv - o * su), m);
        }
    }
}
