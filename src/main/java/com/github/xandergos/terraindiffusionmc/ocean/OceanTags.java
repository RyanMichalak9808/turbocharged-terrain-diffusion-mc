package com.github.xandergos.terraindiffusionmc.ocean;

/**
 * Per-column ocean tag written by {@link OceanBathymetry}: a feature in the low four bits and
 * climate flags in the high bits. Stored with each terrain tile so the decoration pass and the
 * structures know what a column is without recomputing the noise.
 */
public final class OceanTags {
    private OceanTags() {
    }

    public static final int NONE = 0;
    public static final int SHELF = 1;
    public static final int DROPOFF = 2;
    public static final int DEEP = 3;
    public static final int ABYSS = 4;
    public static final int TRENCH = 5;
    public static final int RIDGE = 6;
    public static final int SEAMOUNT = 7;
    public static final int ATOLL_RIM = 8;
    public static final int ATOLL_LAGOON = 9;
    public static final int STACK = 10;
    public static final int BARRIER = 11;
    public static final int MARSH = 12;
    public static final int GYRE = 13;
    /** Low land within a few blocks of sea level (beaches, coastal cliffs' feet). */
    public static final int COAST = 14;
    /** A drowned glacial valley (3.13.0). */
    public static final int FJORD = 15;

    public static final int FEATURE_MASK = 0x0F;
    public static final int WARM = 0x10;
    public static final int COLD = 0x20;
    public static final int VOLCANIC = 0x40;

    public static int feature(int tag) {
        return tag & FEATURE_MASK;
    }

    public static boolean has(int tag, int flag) {
        return (tag & flag) != 0;
    }

    static final String[] NAMES = {"none", "shelf", "dropoff", "deep", "abyss", "trench", "ridge", "seamount",
            "atoll_rim", "atoll_lagoon", "stack", "barrier", "marsh", "gyre", "coast", "fjord"};

    public static String name(int tag) {
        String s = NAMES[feature(tag)];
        if (has(tag, WARM)) s += "+warm";
        if (has(tag, COLD)) s += "+cold";
        if (has(tag, VOLCANIC)) s += "+volcanic";
        return s;
    }

    /** Feature id by name, or -1. */
    public static int byName(String name) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
        return -1;
    }
}
