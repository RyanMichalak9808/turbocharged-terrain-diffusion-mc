package com.github.xandergos.terraindiffusionmc.underkingdom;

/** Open-addressing map from a packed block position to an int, for the generator's pending blocks. */
final class KMap {
    private static final int INITIAL = 1 << 16;
    /** Allocated by the first {@link #put}: a plan of the grounds makes a generator only for its measurements and never writes a block. */
    private long[] keys;
    private int[] vals;
    private boolean[] used;
    private int size;

    static long pack(int x, int y, int z) {
        return ((long) (x + (1 << 25)) & 0x3FFFFFFL) << 38 | ((long) (z + (1 << 25)) & 0x3FFFFFFL) << 12 | ((y + 2048) & 0xFFFL);
    }

    static int ux(long k) {
        return (int) (k >>> 38) - (1 << 25);
    }

    static int uz(long k) {
        return (int) ((k >>> 12) & 0x3FFFFFFL) - (1 << 25);
    }

    static int uy(long k) {
        return (int) (k & 0xFFFL) - 2048;
    }

    int size() {
        return size;
    }

    private static int hash(long k) {
        k ^= k >>> 33;
        k *= 0xff51afd7ed558ccdL;
        k ^= k >>> 33;
        return (int) k;
    }

    int get(long key, int none) {
        if (keys == null) return none;
        int mask = keys.length - 1;
        int i = hash(key) & mask;
        while (used[i]) {
            if (keys[i] == key) return vals[i];
            i = (i + 1) & mask;
        }
        return none;
    }

    void put(long key, int val) {
        if (keys == null) {
            keys = new long[INITIAL];
            vals = new int[INITIAL];
            used = new boolean[INITIAL];
        }
        if (size * 2 >= keys.length) grow();
        int mask = keys.length - 1;
        int i = hash(key) & mask;
        while (used[i]) {
            if (keys[i] == key) {
                vals[i] = val;
                return;
            }
            i = (i + 1) & mask;
        }
        used[i] = true;
        keys[i] = key;
        vals[i] = val;
        size++;
    }

    private void grow() {
        long[] ok = keys;
        int[] ov = vals;
        boolean[] ou = used;
        keys = new long[ok.length * 2];
        vals = new int[ok.length * 2];
        used = new boolean[ok.length * 2];
        size = 0;
        for (int i = 0; i < ok.length; i++) if (ou[i]) put(ok[i], ov[i]);
    }

    interface Visitor {
        void visit(long key, int val);
    }

    void forEach(Visitor v) {
        if (keys == null) return;
        for (int i = 0; i < keys.length; i++) if (used[i]) v.visit(keys[i], vals[i]);
    }
}
