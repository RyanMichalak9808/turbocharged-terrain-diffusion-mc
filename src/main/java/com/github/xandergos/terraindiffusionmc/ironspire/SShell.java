package com.github.xandergos.terraindiffusionmc.ironspire;

/**
 * The outside of the black tower. Four square piers stand around a core, lean in toward each other all the way up and are
 * parted by deep grooves. Tier follows on tier, each of them under a ledge: ribbed walls, rows of arches, gables, then the
 * tall barred windows. Above them an eight-sided drum carries the platform, and four blades stand round it: seen from above
 * each is a thin line that runs out from the drum to the corner of its pier.
 *
 * <p>All heights are written for a tower of {@link #FULL} blocks and shrink with it where a world is not that high.</p>
 */
final class SShell {
    static final int FULL = 456;
    /** Heights of the full tower: top of the foot, pier roofs, platform, foot of the blades. */
    static final int FOOT = 54, WINDOWS = 226, GABLES = 288, ROOFS = 330, PLATFORM = 374, BLADES = 336;
    private static final double BASE = 36, LOW = 29, HIGH = 19.5, CROWN = 34;
    /** Half the width of the drum under the platform. */
    static final int DRUM = 17;

    /** Tops and kinds of the tiers from the foot up: r ribs, a arches, g gables, s slits, w the great windows. */
    private static final int[] TOPS = {FOOT, 64, 80, 88, 104, 112, 128, 144, 153, 168, 176, 192, 201, 216, WINDOWS, 278, GABLES, 312, 320, ROOFS};
    private static final String KINDS = "farargrsarasrarwrgsr";

    /** Height of the tips over the yard, and its share of the full height. */
    final int top;
    /** Share of the full height. A lower tower keeps its width, or the stair and the throne would not fit. */
    final double f;
    private final int[] tops = new int[TOPS.length];

    SShell(int top) {
        this.top = top;
        f = top / (double) FULL;
        for (int i = 0; i < tops.length; i++) tops[i] = y(TOPS[i]);
    }

    /** A height of the full tower in this one. */
    int y(double full) {
        return (int) Math.round(full * f);
    }

    private int tier(int y) {
        int i = 0;
        while (i < tops.length - 1 && y > tops[i]) i++;
        return i;
    }

    /** Half the width across the piers at a height, without ledges. */
    double half(int y) {
        if (y <= tops[0]) {
            double t = 1 - Math.max(0, y) / (double) tops[0];
            return LOW + (BASE - LOW) * (0.45 * t + 0.55 * t * t * t);
        }
        double at = (Math.min(tops[Math.max(0, tier(y) - 1)], tops[tops.length - 1]) - tops[0]) / (double) (tops[tops.length - 1] - tops[0]);
        return LOW + (HIGH - LOW) * at;
    }

    /** Half the width of the groove in the middle of a side. */
    static double groove(double h) {
        return h * 0.1 + 1.2;
    }

    /** How far the core between the piers reaches out. */
    static double core(double h) {
        return Math.max(15, h * 0.5 + 4.2);
    }

    static boolean drum(double u, double v, double r) {
        double a = Math.abs(u), b = Math.abs(v);
        return Math.max(Math.max(a, b), (a + b) * 0.7071 * 1.02) <= r;
    }

    private static final int WALL = 4;

    /** Whether a point is in the hollow between the walls: the core, the four piers, and the drum above them. */
    boolean inside(int u, int y, int v) {
        if (y > tops[tops.length - 1]) return drum(u, v, DRUM - 4);
        double h = half(y), g = groove(h), pier = (h - g) / 2, mid = g + pier;
        return core(h) - Math.max(Math.abs(u), Math.abs(v)) >= WALL || pier - Math.max(Math.abs(Math.abs(u) - mid), Math.abs(Math.abs(v) - mid)) >= WALL;
    }

    /** Distance of the middle of a pier from both axes. */
    int mid(int y) {
        double h = half(y), g = groove(h);
        return (int) Math.round(g + (h - g) / 2);
    }

    /** Half the width of the hollow in a pier. */
    int bay(int y) {
        double h = half(y);
        return (int) Math.floor((h - groove(h)) / 2 - WALL);
    }

    /** Half the width of the hollow in the core. */
    int hollow(int y) {
        return y > tops[tops.length - 1] ? (int) Math.floor(DRUM - 4) : (int) Math.floor(core(half(y)) - WALL);
    }

    void build(SCanvas c) {
        c.home();
        for (int y = -4; y <= tops[tops.length - 1]; y++) layer(c, y);
        int big = (int) BASE + 2;
        for (int u = -big; u <= big; u++) for (int v = -big; v <= big; v++) if (c.drawn(u, -4, v) != null) c.leg(u, -4, v, "@rough");
        roofs(c);
        drum(c);
        for (int q = 0; q < 4; q++) {
            c.at(0, 0, 0, q);
            claws(c);
            blade(c);
        }
        c.home();
    }

    private void layer(SCanvas c, int y) {
        int k = tier(y), from = k == 0 ? 0 : tops[k - 1], rise = y - from, left = tops[k] - y, tall = tops[k] - from;
        char kind = KINDS.charAt(k);
        double h = half(y), g = groove(h), pier = (h - g) / 2, mid = g + pier, core = core(h);
        // the ledge that ends a tier stands out over two smaller courses
        double ledge = y < 0 || k == tops.length - 1 && left == 0 ? 0 : left == 0 ? 2.3 : left == 1 ? 1.4 : left == 2 ? 0.6 : 0;
        int r = (int) Math.ceil(h) + 4;
        for (int u = -r; u <= r; u++) for (int v = -r; v <= r; v++) {
            double a = Math.abs(u) - mid, b = Math.abs(v) - mid, d = pier - Math.max(Math.abs(a), Math.abs(b)), in = core - Math.max(Math.abs(u), Math.abs(v));
            boolean side = Math.abs(a) >= Math.abs(b);
            double along = side ? b : a;
            if (d < 0 && in >= 0) {
                // the back of the groove: dark and smooth, with a seam up the middle
                if (in < WALL) c.b(u, y, v, in >= 1 ? "@dark" : Math.min(Math.abs(u), Math.abs(v)) < 1 && y > 20 ? "polished_blackstone" : "black_concrete");
                continue;
            }
            String s = d < 0 ? out(kind, along, pier, -d, rise, left, tall, ledge) : d >= WALL || in >= WALL ? null : wall(kind, along, pier, d, rise, left, tall);
            if (s != null) c.b(u, y, v, s);
        }
    }

    /** What stands out from the face of a pier: ledges, the edges of gables. */
    private static String out(char kind, double o, double p, double d, int rise, int left, int tall, double ledge) {
        if (d <= ledge) return left == 0 ? "polished_blackstone" : "polished_blackstone_bricks";
        if (kind == 'g' && d <= 1.2 && rise > 1) {
            double line = line(o, p, tall);
            if (rise <= line && rise > line - 2.2) return "polished_blackstone";
        }
        return kind == 'w' && d <= 1.2 && frame(o, p, rise, tall) ? "polished_blackstone" : null;
    }

    /** Height of a row of steep gables over a pier, two to a side. */
    private static double line(double o, double p, int tall) {
        double w = p / 2, m = Math.abs(Math.abs(o) - w);
        return tall - 3 - m * (tall - 6) / w * 0.9;
    }

    /** Top of the great window at a distance from its middle. */
    private static double arch(double o, double p, int tall) {
        double w = p - 4.5, t = Math.abs(o) / w;
        return t > 1 ? -1 : tall - 7 - w * 1.5 * t * t;
    }

    private static boolean frame(double o, double p, int rise, int tall) {
        double a = arch(o, p, tall), w = p - 4.5;
        return rise > 3 && (Math.abs(o) > w && Math.abs(o) <= w + 1.6 && rise <= arch(w, p, tall) + 2 || a >= 0 && rise > a && rise <= a + 2.6);
    }

    private static String wall(char kind, double o, double p, double d, int rise, int left, int tall) {
        boolean post = Math.abs(o) > p - 2.4;
        int i = (int) Math.floor(Math.abs(o) + 0.5);
        if (!post && rise >= 0) switch (kind) {
            case 'f' -> {
                // the foot: deep flutes that close in points
                if (i % 4 >= 2 && left > 3 + (i % 8 >= 4 ? 5 : 0) && d < 2.5) return null;
            }
            case 'r' -> {
                if (i % 4 >= 2 && rise > 1 && left > 2 && d < 2) return null;
            }
            case 's' -> {
                if (i % 6 <= 1 && rise > 3 && left > (i % 6 == 0 ? 4 : 5) && d < 3) return null;
                if (i % 6 == 4 && rise > 1 && left > 2 && d < 1) return null;
            }
            case 'a' -> {
                int m = Math.abs(i % 5 - 2);
                if (m <= 1 && rise > 2 && left > 2 + m && d < 3) return null;
            }
            case 'g' -> {
                double line = line(o, p, tall) - 2;
                if (rise > 2 && rise < line - 1 && (i % 3 != 0 || rise > line - 4) && d < 2) return null;
                if (rise > line + 2 && left > 2 && i % 3 == 1 && d < 1) return null;
            }
            case 'w' -> {
                double a = arch(o, p, tall);
                if (rise > 4 && rise <= a && d < 3) return d >= 1 && d < 2 && (i % 3 == 0 || rise % 15 == 0) ? "polished_blackstone" : null;
            }
            default -> {
            }
        }
        if (d < 1) return post || left <= 2 ? "polished_blackstone_bricks" : "blackstone";
        return d < 4 ? "@dark" : "@core";
    }

    /** The piers end in steep roofs that lean against the drum. */
    private void roofs(SCanvas c) {
        int base = tops[tops.length - 1];
        double h = half(base), g = groove(h);
        int r = (int) Math.ceil(h), tall = y(26);
        for (int y = base + 1; y <= base + tall; y++) {
            double t = (y - base) / (double) tall, out = h - (h - DRUM * 0.8) * t, w = g + (h - g) * 0.16 * t;
            for (int u = -r; u <= r; u++) for (int v = -r; v <= r; v++) {
                double a = Math.abs(u), b = Math.abs(v);
                if (a > out || b > out || Math.min(a, b) < w) continue;
                boolean skin = Math.max(a, b) > out - 1.5;
                c.b(u, y, v, skin ? (int) (a + b) % 4 == 0 ? "polished_blackstone" : "blackstone" : "@dark");
            }
        }
    }

    private void drum(SCanvas c) {
        int low = tops[tops.length - 1] - 2, deck = y(PLATFORM);
        double R = DRUM;
        int r = (int) Math.ceil(R) + 3;
        for (int y = low; y <= deck + 2; y++) for (int u = -r; u <= r; u++) for (int v = -r; v <= r; v++) {
            double out = y == deck ? 1.6 : y == deck - 1 || y > deck ? 0.8 : 0;
            if (!drum(u, v, R + out)) continue;
            boolean skin = !drum(u, v, R + out - 1), inner = !drum(u, v, R - 4);
            if (y > deck) {
                // a low wall round the platform
                if (!drum(u, v, R + out - 1.3)) c.b(u, y, v, y == deck + 1 ? "polished_blackstone_bricks" : "polished_blackstone_wall");
            } else if (y == deck) c.b(u, y, v, skin ? "polished_blackstone" : "polished_deepslate");
            else if (inner) {
                int i = Math.min(Math.abs(u), Math.abs(v));
                if (skin && y < deck - 3 && i % 4 == 2) continue;
                c.b(u, y, v, skin ? "blackstone" : "@dark");
            }
        }
    }

    /** A claw that leaves the wall flat and ends upright in a point. */
    private static void claw(SCanvas c, double u, double y, double v, double ou, double ov, double out, double up, double thick) {
        int n = (int) Math.ceil((out + up) * 2);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, a = out * Math.sin(t * Math.PI / 2), h = up * (1 - Math.cos(t * Math.PI / 2)), r = Math.max(0.5, thick * (1 - t * t));
            double cu = u + ou * a, cy = y + h, cv = v + ov * a;
            for (int x = (int) Math.floor(cu - r); x <= Math.ceil(cu + r); x++) for (int z = (int) Math.floor(cv - r); z <= Math.ceil(cv + r); z++) for (int k = (int) Math.floor(cy - r); k <= Math.ceil(cy + r); k++) {
                if ((x - cu) * (x - cu) + (z - cv) * (z - cv) + (k - cy) * (k - cy) > r * r + 0.3) continue;
                if (c.drawn(x, k, z) == null) c.b(x, k, z, "polished_blackstone");
            }
        }
        int pu = (int) Math.round(u + ou * out), pv = (int) Math.round(v + ov * out), py = (int) Math.round(y + up);
        for (int k = 0; k < 3; k++) if (c.drawn(pu, py + k, pv) == null && c.drawn(pu, py + k - 1, pv) != null) c.b(pu, py + k, pv, "polished_blackstone_wall");
    }

    /** Few and big: two to a pier below the blades, and two low on the tower. */
    private void claws(SCanvas c) {
        int y = tops[tops.length - 1];
        double h = half(y), mid = (groove(h) + h) / 2;
        for (int s = -1; s <= 1; s += 2) claw(c, s * mid, y - 4 * f, h - 2, 0, 1, 11 * f, 24 * f, 2.3 * f);
        y = tops[4];
        h = half(y);
        mid = (groove(h) + h) / 2;
        for (int s = -1; s <= 1; s += 2) claw(c, s * mid, y, h - 1, 0, 1, 8 * f, 14 * f, 1.8 * f);
    }

    /** One of the four blades, a thin plate that stands on the diagonal between the drum and the corner of a pier. */
    private void blade(SCanvas c) {
        int y0 = y(BLADES), high = y(408);
        double in = DRUM - 1, far = CROWN;
        for (int y = y0; y <= top; y++) {
            double t = Math.max(0, (y - high) / (double) (top - high)), rise = Math.min(1, (y - y0) / (20 * f));
            // it swings out from under the roofs, goes up straight, and narrows from the inside to a needle
            double outer = far - 15 * Math.pow(1 - rise, 2), inner = Math.min(outer - 1, in + (far - in) * (1 - Math.pow(1 - t, 2.1)));
            double thin = Math.max(0.72, 1.75 * (1 - t) * 0.9);
            int r = (int) Math.ceil(far);
            for (int u = 0; u <= r; u++) for (int v = 0; v <= r; v++) {
                double a = (u + v) * 0.7071, b = Math.abs(u - v) * 0.7071;
                if (a < inner || a > outer || b > thin) continue;
                // sharper toward its edges
                double edge = Math.min(a - inner, outer - a);
                if (edge < 1.5 && b > 0.8) continue;
                c.b(u, y, v, edge < 2.2 ? "polished_blackstone" : "@blade");
            }
        }
    }
}
