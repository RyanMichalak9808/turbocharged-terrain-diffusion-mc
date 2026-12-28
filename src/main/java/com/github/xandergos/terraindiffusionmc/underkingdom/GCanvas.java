package com.github.xandergos.terraindiffusionmc.underkingdom;

/**
 * A canvas for one building of a Great Kingdom, with its own origin and direction. In local coordinates {@code v} runs
 * forward, {@code u} to the right and {@code y} up from the plaza level; directions are 0 forward, 1 right, 2 back, 3 left.
 * Materials that start with {@code @} are mixes, picked by position.
 */
final class GCanvas extends KCanvas {
    final GPlan p;
    private int ox, oy, oz, rot;

    GCanvas(GPlan p) {
        super(null);
        this.p = p;
    }

    GCanvas at(int x, int y, int z, int rot) {
        ox = x;
        oy = y;
        oz = z;
        this.rot = rot & 3;
        return this;
    }

    /** Moves the origin within the current frame and turns it. */
    GCanvas shift(int u, int y, int v, int turn) {
        return at(x(u, v), oy + y, z(u, v), rot + turn);
    }

    int[] frame() {
        return new int[]{ox, oy, oz, rot};
    }

    @Override
    public boolean naturalAir(int x, int y, int z) {
        return p.carved(x, z) && y > p.ground(x, z) && y <= p.roof(x, z);
    }

    int x(int u, int v) {
        return ox + GPlan.DX[rot + 1 & 3] * u + GPlan.DX[rot] * v;
    }

    int y(int y) {
        return oy + y;
    }

    int z(int u, int v) {
        return oz + GPlan.DZ[rot + 1 & 3] * u + GPlan.DZ[rot] * v;
    }

    /** World direction name of a local one. */
    String dir(int local) {
        return P.DIRS[rot + local & 3];
    }

    /** Entity yaw that looks in a local direction. */
    int yaw(int local) {
        return ((rot + local & 3) + 2 & 3) * 90;
    }

    /** World axis letter of 'u' or 'v' ('y' stays). */
    char axis(char a) {
        return a == 'y' ? 'y' : a == 'u' == ((rot & 1) == 0) ? 'x' : 'z';
    }

    /** Ground level relative to the origin. */
    int ground(int u, int v) {
        return p.ground(x(u, v), z(u, v)) - oy;
    }

    int roof(int u, int v) {
        return p.roof(x(u, v), z(u, v)) - oy;
    }

    float rnd(int u, int y, int v, int s) {
        return p.h(x(u, v), oy + y, z(u, v), s);
    }

    // ---- materials ----

    static String mix(String m, float r) {
        return switch (m) {
            // fortress stone, dark
            case "@wall" -> r < 0.42 ? "deepslate_bricks" : r < 0.56 ? "cracked_deepslate_bricks" : r < 0.76 ? "deepslate_tiles" : r < 0.9 ? "polished_deepslate" : "cobbled_deepslate";
            // fortress stone, light
            case "@tuff" -> r < 0.5 ? "tuff_bricks" : r < 0.75 ? "polished_tuff" : r < 0.9 ? "tuff" : "chiseled_tuff_bricks";
            // statue stone
            case "@stat" -> r < 0.62 ? "polished_tuff" : r < 0.86 ? "tuff" : "polished_andesite";
            case "@armor" -> r < 0.7 ? "polished_deepslate" : "deepslate_tiles";
            case "@black" -> r < 0.6 ? "polished_blackstone_bricks" : r < 0.75 ? "cracked_polished_blackstone_bricks" : r < 0.92 ? "polished_blackstone" : "gilded_blackstone";
            case "@rough" -> r < 0.4 ? "deepslate" : r < 0.7 ? "cobbled_deepslate" : r < 0.9 ? "tuff" : "blackstone";
            case "@rubble" -> r < 0.4 ? "cobbled_deepslate" : r < 0.6 ? "gravel" : r < 0.8 ? "tuff" : "cobblestone";
            case "@floor" -> r < 0.45 ? "polished_deepslate" : r < 0.75 ? "deepslate_tiles" : r < 0.9 ? "polished_tuff" : "cracked_deepslate_tiles";
            case "@hot" -> r < 0.45 ? "magma_block" : r < 0.8 ? "polished_blackstone_bricks" : "gilded_blackstone";
            case "@plank" -> r < 0.7 ? "spruce_planks" : "dark_oak_planks";
            case "@shanty" -> r < 0.35 ? "spruce_planks" : r < 0.6 ? "oak_planks" : r < 0.8 ? "stripped_spruce_log[axis=y]" : "mud_bricks";
            case "@hay" -> r < 0.55 ? "tuff" : r < 0.8 ? "hay_block[axis=y]" : "gravel";
            case "@yard" -> r < 0.35 ? "tuff" : r < 0.6 ? "gravel" : r < 0.85 ? "cobbled_deepslate" : "deepslate";
            case "@green" -> r < 0.5 ? "tuff" : r < 0.75 ? "gravel" : r < 0.9 ? "cobbled_deepslate" : "hay_block[axis=y]";
            // rock that nobody shaped
            case "@wild" -> r < 0.62 ? "deepslate" : r < 0.8 ? "tuff" : r < 0.93 ? "cobbled_deepslate" : "blackstone";
            case "@isle" -> r < 0.55 ? "stone" : r < 0.78 ? "andesite" : r < 0.92 ? "cobblestone" : "tuff";
            default -> m;
        };
    }

    String pick(String m, int x, int y, int z) {
        return m.charAt(0) == '@' ? mix(m, p.h(x, y, z, 77)) : m;
    }

    // ---- drawing in local coordinates ----

    void b(int u, int y, int v, String m) {
        int x = x(u, v), z = z(u, v);
        set(x, oy + y, z, pick(m, x, oy + y, z));
    }

    /** Only where nothing solid is planned or natural. */
    void s(int u, int y, int v, String m) {
        int x = x(u, v), z = z(u, v);
        if (solid(x, oy + y, z)) return;
        set(x, oy + y, z, pick(m, x, oy + y, z));
    }

    void e(int u, int y, int v) {
        air(x(u, v), oy + y, z(u, v));
    }

    boolean full(int u, int y, int v) {
        return solid(x(u, v), oy + y, z(u, v));
    }

    void box(int u0, int y0, int v0, int u1, int y1, int v1, String m) {
        for (int u = Math.min(u0, u1); u <= Math.max(u0, u1); u++)
            for (int v = Math.min(v0, v1); v <= Math.max(v0, v1); v++)
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) b(u, y, v, m);
    }

    void clear(int u0, int y0, int v0, int u1, int y1, int v1) {
        box(u0, y0, v0, u1, y1, v1, "minecraft:air");
    }

    /** Walls, floor and roof of one material around an empty inside. */
    void room(int u0, int y0, int v0, int u1, int y1, int v1, String m) {
        for (int u = u0; u <= u1; u++) for (int v = v0; v <= v1; v++) for (int y = y0; y <= y1; y++) {
            boolean shell = u == u0 || u == u1 || v == v0 || v == v1 || y == y0 || y == y1;
            b(u, y, v, shell ? m : "minecraft:air");
        }
    }

    /** Continues a block down to the ground. */
    void leg(int u, int y, int v, String m) {
        for (int g = ground(u, v); y > g; y--) b(u, y, v, m);
    }

    /** Continues a block up to the real roof of the cavern. */
    void hang(int u, int y, int v, String m) {
        int x = x(u, v), z = z(u, v), top = p.roof(x, z);
        for (int h = oy + y; h < top; h++) set(x, h, z, pick(m, x, h, z));
        int h = Math.max(top, oy + y);
        up(x, h, z, pick(m, x, h, z));
    }

    void disc(double cu, int y, double cv, double r, String m) {
        ring(cu, y, y, cv, -1, r, m);
    }

    /** Upright cylinder or tube: distance from the axis above {@code in} and at most {@code out}. */
    void ring(double cu, int y0, int y1, double cv, double in, double out, String m) {
        for (int u = (int) Math.floor(cu - out); u <= Math.ceil(cu + out); u++)
            for (int v = (int) Math.floor(cv - out); v <= Math.ceil(cv + out); v++) {
                double d = Math.hypot(u - cu, v - cv);
                if (d > out || d <= in) continue;
                for (int y = y0; y <= y1; y++) b(u, y, v, m);
            }
    }

    void ball(double cu, double cy, double cv, double ru, double ry, double rv, String m) {
        for (int u = (int) Math.floor(cu - ru); u <= Math.ceil(cu + ru); u++)
            for (int v = (int) Math.floor(cv - rv); v <= Math.ceil(cv + rv); v++)
                for (int y = (int) Math.floor(cy - ry); y <= Math.ceil(cy + ry); y++) {
                    double a = (u - cu) / ru, b = (y - cy) / ry, c = (v - cv) / rv;
                    if (a * a + b * b + c * c <= 1) b(u, y, v, m);
                }
    }

    /** A round limb between two points whose radius changes along the way. */
    void limb(double u0, double y0, double v0, double u1, double y1, double v1, double r0, double r1, String m) {
        double len = Math.max(1e-6, Math.sqrt((u1 - u0) * (u1 - u0) + (y1 - y0) * (y1 - y0) + (v1 - v0) * (v1 - v0)));
        double R = Math.max(r0, r1);
        for (int u = (int) Math.floor(Math.min(u0, u1) - R); u <= Math.ceil(Math.max(u0, u1) + R); u++)
            for (int v = (int) Math.floor(Math.min(v0, v1) - R); v <= Math.ceil(Math.max(v0, v1) + R); v++)
                for (int y = (int) Math.floor(Math.min(y0, y1) - R); y <= Math.ceil(Math.max(y0, y1) + R); y++) {
                    double t = ((u - u0) * (u1 - u0) + (y - y0) * (y1 - y0) + (v - v0) * (v1 - v0)) / (len * len);
                    t = Math.max(0, Math.min(1, t));
                    double a = u - u0 - t * (u1 - u0), b = y - y0 - t * (y1 - y0), c = v - v0 - t * (v1 - v0);
                    double r = r0 + (r1 - r0) * t;
                    if (a * a + b * b + c * c <= r * r) b(u, y, v, m);
                }
    }

    // ---- parts of buildings ----

    /** A stair whose high side is toward the local direction. */
    void stair(int u, int y, int v, String base, int to, boolean top) {
        b(u, y, v, P.stair(base, rot + to & 3, top));
    }

    void slab(int u, int y, int v, String base, boolean top) {
        b(u, y, v, P.slab(base, top));
    }

    void log(int u, int y, int v, String name, char a) {
        b(u, y, v, name + "[axis=" + axis(a) + "]");
    }

    /** A straight run of logs along u, y or v. */
    void beam(int u0, int y0, int v0, int u1, int y1, int v1, String name) {
        char a = u0 != u1 ? 'u' : v0 != v1 ? 'v' : 'y';
        box(u0, y0, v0, u1, y1, v1, name + "[axis=" + axis(a) + "]");
    }

    void chain(int u, int y0, int y1, int v) {
        for (int y = y0; y <= y1; y++) b(u, y, v, "iron_chain[axis=y]");
    }

    void chest(int u, int y, int v, int faces, String loot) {
        b(u, y, v, "chest[facing=" + dir(faces) + ",type=single]#loot/" + loot);
    }

    /** A double chest from (u, v) on to the right as seen from inside it, {@code faces} its front. */
    void chest2(int u, int y, int v, int faces, String loot) {
        int to = faces + 1 & 3;
        b(u, y, v, "chest[facing=" + dir(faces) + ",type=left]#loot/" + loot);
        b(u + (to == 1 ? 1 : to == 3 ? -1 : 0), y, v + (to == 0 ? 1 : to == 2 ? -1 : 0), "chest[facing=" + dir(faces) + ",type=right]#loot/" + loot);
    }

    /** Two beds one above the other, feet at (u, v) and heads toward {@code to}. */
    void bunk(int u, int y, int v, int to, String colour) {
        int hu = u + (to == 1 ? 1 : to == 3 ? -1 : 0), hv = v + (to == 0 ? 1 : to == 2 ? -1 : 0);
        bed(u, y, v, to, colour);
        b(u, y + 1, v, "dark_oak_slab[type=top]");
        b(hu, y + 1, hv, "dark_oak_slab[type=top]");
        bed(u, y + 2, v, to, colour);
    }

    /** A sign on the wall behind it, with up to four lines parted by |. */
    void sign(int u, int y, int v, int faces, String text) {
        b(u, y, v, "dark_oak_wall_sign[facing=" + dir(faces) + ",waterlogged=false]#sign:" + text);
    }

    void barrel(int u, int y, int v, String loot) {
        b(u, y, v, "barrel[facing=up,open=false]#" + (loot == null ? "plain" : "loot/" + loot));
    }

    void door(int u, int y, int v, String wood, int faces) {
        b(u, y, v, wood + "_door[facing=" + dir(faces) + ",half=lower,hinge=left,open=false,powered=false]");
        b(u, y + 1, v, wood + "_door[facing=" + dir(faces) + ",half=upper,hinge=left,open=false,powered=false]");
    }

    void ladder(int u, int y0, int y1, int v, int faces) {
        for (int y = y0; y <= y1; y++) b(u, y, v, "ladder[facing=" + dir(faces) + ",waterlogged=false]");
    }

    void bed(int u, int y, int v, int to, String colour) {
        int du = to == 1 ? 1 : to == 3 ? -1 : 0, dv = to == 0 ? 1 : to == 2 ? -1 : 0;
        b(u, y, v, colour + "_bed[facing=" + dir(to) + ",part=foot,occupied=false]");
        b(u + du, y, v + dv, colour + "_bed[facing=" + dir(to) + ",part=head,occupied=false]");
    }

    void lamp(int u, int y, int v, boolean soul, boolean hanging) {
        b(u, y, v, (soul ? "soul_lantern" : "lantern") + "[hanging=" + hanging + "]");
    }

    /** A shelf on a wall behind it that shows up to three items. */
    void rack(int u, int y, int v, int faces, String items) {
        b(u, y, v, "dark_oak_shelf[facing=" + dir(faces) + "]#rack:" + items);
    }

    void spawner(int u, int y, int v, String entity) {
        b(u, y, v, "spawner#spawner:" + entity);
    }

    void being(int u, int y, int v, String kind) {
        mob(x(u, v), oy + y, z(u, v), kind);
    }

    /** Soul fire on its own bed of soul sand. */
    void soulFire(int u, int y, int v) {
        b(u, y, v, "soul_sand");
        b(u, y + 1, v, "soul_fire");
    }

    /**
     * A winding stair of half steps between two radii, from {@code y0} up to {@code y1} (levels of the floors it joins);
     * {@code turn} is where it starts (0 to 1, clockwise from the right), {@code rise} the height of one full turn.
     */
    void spiral(double cu, double cv, double in, double out, int y0, int y1, double rise, double turn, String base) {
        for (int u = (int) Math.floor(cu - out); u <= Math.ceil(cu + out); u++)
            for (int v = (int) Math.floor(cv - out); v <= Math.ceil(cv + out); v++) {
                double d = Math.hypot(u - cu, v - cv);
                if (d > out || d <= in) continue;
                double a = Math.atan2(v - cv, u - cu) / (2 * Math.PI) - turn;
                a -= Math.floor(a);
                for (double t = a; ; t += 1) {
                    int half = (int) Math.floor(t * rise * 2) + 1;
                    if (half > (y1 - y0) * 2) break;
                    int y = y0 + (half + 1) / 2;
                    b(u, y, v, P.slab(base, half % 2 == 0));
                    for (int k = 1; k <= 3; k++) if (y + k <= y1 + 3) e(u, y + k, v);
                }
            }
    }

    /** Whether a point is in a pointed arch opening: half width {@code w}, straight up to {@code spring}, then pointed. */
    static boolean arch(double off, double y, double w, double spring) {
        off = Math.abs(off);
        if (off > w) return false;
        return y <= spring || KFacade.arch(off, y - spring, 2 * w);
    }

    static double arc(double t) {
        return Math.sqrt(Math.max(0, 1 - t * t));
    }

    static int sgn(int k) {
        return k == 0 ? -1 : 1;
    }
}
