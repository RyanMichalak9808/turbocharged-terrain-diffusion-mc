package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Where the generator writes: a sparse map of pending blocks over the measured cavern. The generator reads back through
 * {@link #air} / {@link #solid}, which see pending blocks first and the natural cavern (from the {@link KModel}) second.
 * Modes: hard (always placed), soft (only into air, fluid or plants; for decoration) and down (also fills downward
 * through loose ground until real rock, resolved against the actual blocks at build time), up (the same upward to the real
 * cavern roof) and flare (upward too, but only when the roof is a few blocks away). A block string may end in
 * {@code #tag}, which tells {@link KPiece} what to put in the block (a loot table, the royal key, a book).
 */
public final class KCanvas {
    public static final int SOFT = 1 << 30, DOWN = 1 << 29, UP = 1 << 28, FLARE = 1 << 27, IDMASK = (1 << 27) - 1;

    final KModel m;
    final KMap map = new KMap();
    final List<String> palette = new ArrayList<>();
    /** People and guards to spawn where the city is built: who, and where they stand. */
    final List<Being> mobs = new ArrayList<>();

    record Being(int x, int y, int z, String kind) {
    }

    private final HashMap<String, Integer> ids = new HashMap<>();
    int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
    int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

    public KCanvas(KModel m) {
        this.m = m;
        id("minecraft:air");
    }

    void mob(int x, int y, int z, String kind) {
        mobs.add(new Being(x, y, z, kind));
    }

    int id(String mat) {
        Integer i = ids.get(mat);
        if (i == null) {
            i = palette.size();
            palette.add(mat);
            ids.put(mat, i);
        }
        return i;
    }

    private void put(int x, int y, int z, String mat, int flags) {
        minX = Math.min(minX, x);
        minY = Math.min(minY, y);
        minZ = Math.min(minZ, z);
        maxX = Math.max(maxX, x);
        maxY = Math.max(maxY, y);
        maxZ = Math.max(maxZ, z);
        map.put(KMap.pack(x, y, z), id(mat) | flags);
    }

    public void set(int x, int y, int z, String mat) {
        put(x, y, z, mat, 0);
    }

    /** Only where the world has air, fluid or a replaceable plant (and nothing already planned there). */
    public void soft(int x, int y, int z, String mat) {
        if (!airOrSoft(x, y, z)) return;
        put(x, y, z, mat, SOFT);
    }

    public void air(int x, int y, int z) {
        put(x, y, z, "minecraft:air", 0);
    }

    /** Places {@code mat} at (x, y, z) and keeps filling downward while the real ground is loose. */
    public void down(int x, int y, int z, String mat) {
        put(x, y, z, mat, DOWN);
    }

    /** Places {@code mat} and continues it upward to the real cavern roof, however far the measured one was off. */
    public void up(int x, int y, int z, String mat) {
        put(x, y, z, mat, UP);
    }

    /** Like {@link #up}, but only over a short gap: for the wide rims of ceiling mounts. */
    public void flare(int x, int y, int z, String mat) {
        put(x, y, z, mat, FLARE);
    }

    /** The planned block name at a position, or null if nothing is planned. */
    public String planned(int x, int y, int z) {
        int v = map.get(KMap.pack(x, y, z), -1);
        return v < 0 ? null : palette.get(v & IDMASK);
    }

    /** Natural cavern air at a position (above the floor, below the roof, inside an open column). */
    public boolean naturalAir(int x, int y, int z) {
        int fy = m.floorY(x, z);
        return fy != Integer.MIN_VALUE && y > fy && y < m.ceilY(x, z);
    }

    /** True when nothing solid is planned or natural there. */
    public boolean air(int x, int y, int z, boolean unused) {
        return airOrSoft(x, y, z);
    }

    private boolean airOrSoft(int x, int y, int z) {
        int v = map.get(KMap.pack(x, y, z), -1);
        if (v >= 0) return (v & IDMASK) == 0;
        return naturalAir(x, y, z);
    }

    public boolean solid(int x, int y, int z) {
        return !airOrSoft(x, y, z);
    }
}
