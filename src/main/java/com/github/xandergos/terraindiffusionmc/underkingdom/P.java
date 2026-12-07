package com.github.xandergos.terraindiffusionmc.underkingdom;

/** Block name helpers (all vanilla). */
final class P {
    private P() {
    }

    static String stem(String base) {
        if (base.endsWith("bricks")) return base.substring(0, base.length() - 1);
        if (base.endsWith("tiles")) return base.substring(0, base.length() - 1);
        if (base.endsWith("planks")) return base.substring(0, base.length() - 6);
        return base;
    }

    static final String[] DIRS = {"north", "east", "south", "west"};

    /** Facing: 0 north (-z), 1 east (+x), 2 south (+z), 3 west (-x). The stair's high side is toward {@code facing}. */
    static String stair(String base, int facing, boolean top) {
        return stem(base) + "_stairs[facing=" + DIRS[facing & 3] + ",half=" + (top ? "top" : "bottom") + ",shape=straight]";
    }

    static String slab(String base, boolean top) {
        return stem(base) + "_slab[type=" + (top ? "top" : "bottom") + "]";
    }

    static String slabFull(String base) {
        return stem(base) + "_slab[type=double]";
    }

    static String wall(String base) {
        return stem(base) + "_wall";
    }

    static String log(String name, char axis) {
        return name + "[axis=" + axis + "]";
    }

    static String trapdoor(String name, int facing, boolean top, boolean open) {
        return name + "[facing=" + DIRS[facing & 3] + ",half=" + (top ? "top" : "bottom") + ",open=" + open + "]";
    }

    static String lantern(boolean hanging) {
        return "lantern[hanging=" + hanging + "]";
    }

    static String chain(char axis) {
        return "iron_chain[axis=" + axis + "]";
    }
}
