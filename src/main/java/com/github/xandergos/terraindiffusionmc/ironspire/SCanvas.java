package com.github.xandergos.terraindiffusionmc.ironspire;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the builders of an Ironspire draw, in the plan's own coordinates. Directions are 0 forward (to the gate), 1 right,
 * 2 back, 3 left. Materials that start with {@code @} are mixes, picked by position. {@code #tag} behind a block says what
 * is put into it.
 */
final class SCanvas {
    /** Flag of a block that continues down to solid ground. */
    static final int DOWN = 1 << 29, ID = (1 << 29) - 1;

    /** Somebody who stands here: a troop, a captive or an animal, and the group it belongs to. */
    record Being(int x, int y, int z, String kind, String group) {
    }

    final SPlan p;
    final Long2IntOpenHashMap map = new Long2IntOpenHashMap(1 << 12);
    final List<String> palette = new ArrayList<>();
    final List<Being> beings = new ArrayList<>();
    /** Steps somebody is meant to walk on (world positions), for the check of the staircases. */
    final List<int[]> steps = new ArrayList<>();
    /** Places that have to be reachable on foot from the gate, with a name. */
    final Map<String, int[]> goals = new java.util.LinkedHashMap<>();
    private final Map<String, Integer> ids = new HashMap<>();
    private int ou, oy, ov, rot;

    SCanvas(SPlan p) {
        this.p = p;
        map.defaultReturnValue(-1);
        id("air");
    }

    /** Moves the origin to a point of the plan, turned by quarter turns to the right. */
    SCanvas at(int u, int y, int v, int turn) {
        ou = u;
        oy = y;
        ov = v;
        rot = turn & 3;
        return this;
    }

    SCanvas home() {
        return at(0, 0, 0, 0);
    }

    private int pu(int u, int v) {
        return ou + (rot == 0 ? u : rot == 1 ? v : rot == 2 ? -u : -v);
    }

    private int pv(int u, int v) {
        return ov + (rot == 0 ? v : rot == 1 ? -u : rot == 2 ? -v : u);
    }

    int x(int u, int v) {
        return p.x(pu(u, v), pv(u, v));
    }

    int z(int u, int v) {
        return p.z(pu(u, v), pv(u, v));
    }

    String dir(int local) {
        return SPlan.DIRS[p.gate + rot + local & 3];
    }

    char axis(char a) {
        return a == 'y' ? 'y' : a == 'u' == ((p.gate + rot & 1) == 0) ? 'x' : 'z';
    }

    static long pack(int x, int y, int z) {
        return ((long) (x + (1 << 25)) & 0x3FFFFFFL) << 38 | ((long) (z + (1 << 25)) & 0x3FFFFFFL) << 12 | y + 2048 & 0xFFFL;
    }

    int id(String m) {
        Integer i = ids.get(m);
        if (i == null) {
            ids.put(m, i = palette.size());
            palette.add(m);
        }
        return i;
    }

    static String mix(String m, float r) {
        return switch (m) {
            case "@tower" -> r < 0.42 ? "polished_blackstone_bricks" : r < 0.66 ? "deepslate_tiles" : r < 0.84 ? "polished_blackstone" : r < 0.94 ? "black_concrete" : "cracked_polished_blackstone_bricks";
            case "@dark" -> r < 0.75 ? "black_concrete" : "blackstone";
            case "@core" -> r < 0.6 ? "polished_blackstone_bricks" : r < 0.85 ? "polished_blackstone" : "deepslate_tiles";
            case "@blade" -> "blackstone";
            case "@pier" -> r < 0.5 ? "black_concrete" : r < 0.8 ? "polished_blackstone" : "deepslate_tiles";
            case "@floor" -> r < 0.55 ? "polished_deepslate" : r < 0.9 ? "deepslate_tiles" : "cracked_deepslate_tiles";
            case "@wall" -> r < 0.74 ? "deepslate_bricks" : r < 0.84 ? "cracked_deepslate_bricks" : "deepslate_tiles";
            case "@rough" -> r < 0.3 ? "blackstone" : r < 0.62 ? "deepslate" : r < 0.8 ? "cobbled_deepslate" : "tuff";
            case "@deep" -> r < 0.26 ? "blackstone" : r < 0.66 ? "deepslate" : r < 0.84 ? "cobbled_deepslate" : "smooth_basalt";
            case "@den" -> r < 0.35 ? "cobbled_deepslate" : r < 0.6 ? "blackstone" : r < 0.8 ? "gravel" : "packed_mud";
            case "@mud" -> r < 0.55 ? "mud" : r < 0.8 ? "packed_mud" : "muddy_mangrove_roots[axis=y]";
            case "@road" -> r < 0.45 ? "polished_deepslate" : r < 0.75 ? "deepslate_tiles" : r < 0.9 ? "cracked_deepslate_tiles" : "cobbled_deepslate";
            case "@plank" -> r < 0.7 ? "dark_oak_planks" : "spruce_planks";
            case "@gold" -> r < 0.6 ? "gold_block" : r < 0.85 ? "raw_gold_block" : "gilded_blackstone";
            case "@books" -> r < 0.85 ? "bookshelf" : "chiseled_bookshelf";
            case "@hot" -> r < 0.5 ? "magma_block" : "polished_blackstone_bricks";
            default -> m;
        };
    }

    private void put(int u, int y, int v, String m, int flag) {
        int x = x(u, v), z = z(u, v);
        y += oy;
        if (m.charAt(0) == '@') {
            float r = p.h(x, y, z, 77);
            // rock changes in patches and layers, not block by block
            if (m.equals("@rough") || m.equals("@deep") || m.equals("@den") || m.equals("@mud")) r = (float) (0.8 * p.noise(x / 9.0 + y * 0.31, z / 9.0 - y * 0.27, 78) + 0.2 * r);
            m = mix(m, r);
        }
        map.put(pack(x, y, z), id(m) | flag);
    }

    void b(int u, int y, int v, String m) {
        put(u, y, v, m, 0);
    }

    /** A block that goes on down to the ground. */
    void leg(int u, int y, int v, String m) {
        put(u, y, v, m, DOWN);
    }

    void e(int u, int y, int v) {
        put(u, y, v, "air", 0);
    }

    /** What is drawn at a point, or null. */
    String drawn(int u, int y, int v) {
        int i = map.get(pack(x(u, v), y + oy, z(u, v)));
        return i < 0 ? null : palette.get(i & ID);
    }

    boolean free(int u, int y, int v) {
        return "air".equals(drawn(u, y, v));
    }

    void box(int u0, int y0, int v0, int u1, int y1, int v1, String m) {
        for (int u = Math.min(u0, u1); u <= Math.max(u0, u1); u++)
            for (int v = Math.min(v0, v1); v <= Math.max(v0, v1); v++)
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) b(u, y, v, m);
    }

    void clear(int u0, int y0, int v0, int u1, int y1, int v1) {
        box(u0, y0, v0, u1, y1, v1, "air");
    }

    // ---- furniture ----

    String stairs(String base, int to, boolean top) {
        return base + "_stairs[facing=" + dir(to) + ",half=" + (top ? "top" : "bottom") + ",shape=straight]";
    }

    /** A step to walk on, rising toward {@code to}, on solid ground. */
    void step(int u, int y, int v, String base, int to) {
        b(u, y, v, stairs(base, to, false));
        steps.add(new int[]{x(u, v), y + oy, z(u, v), p.gate + rot + to & 3});
    }

    void log(int u, int y, int v, String name, char a) {
        b(u, y, v, name + "[axis=" + axis(a) + "]");
    }

    void beam(int u0, int y0, int v0, int u1, int y1, int v1, String name) {
        box(u0, y0, v0, u1, y1, v1, name + "[axis=" + axis(u0 != u1 ? 'u' : v0 != v1 ? 'v' : 'y') + "]");
    }

    void chain(int u, int y0, int y1, int v) {
        for (int y = y0; y <= y1; y++) b(u, y, v, "iron_chain[axis=y]");
    }

    void lamp(int u, int y, int v, boolean hanging) {
        b(u, y, v, "soul_lantern[hanging=" + hanging + "]");
    }

    void fireLamp(int u, int y, int v, boolean hanging) {
        b(u, y, v, "lantern[hanging=" + hanging + "]");
    }

    void chest(int u, int y, int v, int faces, String loot) {
        b(u, y, v, "chest[facing=" + dir(faces) + ",type=single]#loot/" + loot);
    }

    void barrel(int u, int y, int v, String loot) {
        b(u, y, v, "barrel[facing=up,open=false]" + (loot == null ? "" : "#loot/" + loot));
    }

    void facing(int u, int y, int v, String name, int faces) {
        b(u, y, v, name + (name.indexOf('[') < 0 ? "[" : "") + "facing=" + dir(faces) + "]");
    }

    void bed(int u, int y, int v, int to, String colour) {
        int du = to == 1 ? 1 : to == 3 ? -1 : 0, dv = to == 0 ? 1 : to == 2 ? -1 : 0;
        b(u, y, v, colour + "_bed[facing=" + dir(to) + ",part=foot,occupied=false]");
        b(u + du, y, v + dv, colour + "_bed[facing=" + dir(to) + ",part=head,occupied=false]");
    }

    void ironDoor(int u, int y, int v, int faces, boolean right) {
        for (int k = 0; k < 2; k++) b(u, y + k, v, "iron_door[facing=" + dir(faces) + ",half=" + (k == 0 ? "lower" : "upper") + ",hinge=" + (right ? "right" : "left") + ",open=false,powered=false]");
    }

    void button(int u, int y, int v, int faces) {
        b(u, y, v, "polished_blackstone_button[face=wall,facing=" + dir(faces) + ",powered=false]");
    }

    void rack(int u, int y, int v, int faces, String items) {
        b(u, y, v, "dark_oak_shelf[facing=" + dir(faces) + "]#rack:" + items);
    }

    void sign(int u, int y, int v, int faces, String text) {
        b(u, y, v, "dark_oak_wall_sign[facing=" + dir(faces) + ",waterlogged=false]#sign:" + text);
    }

    void being(int u, int y, int v, String kind, String group) {
        beings.add(new Being(x(u, v), y + oy, z(u, v), kind, group));
    }

    void goal(String name, int u, int y, int v) {
        goals.put(name, new int[]{x(u, v), y + oy, z(u, v)});
    }

    /** Distance of a local point from the middle of the ring. */
    double radius(int u, int v) {
        return Math.hypot(pu(u, v), pv(u, v));
    }

    float rnd(int u, int v, int salt) {
        return p.h(pu(u, v), 0, pv(u, v), salt);
    }
}
