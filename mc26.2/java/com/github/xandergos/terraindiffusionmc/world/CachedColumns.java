package com.github.xandergos.terraindiffusionmc.world;

import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;

import java.util.Arrays;

/** Surface heights of the last few columns, for Minecraft 26.2's noise fill, which asks block by block. Not thread safe. */
final class CachedColumns {
    private final long[] keys = new long[256];
    private final int[] values = new int[256];
    private TerrainColumns.Cursor cursor = new TerrainColumns.Cursor();
    private int epoch = Integer.MIN_VALUE;

    int surfaceY(int x, int z) {
        int now = LocalTerrainProvider.cacheEpoch();
        if (now != epoch) {
            // Another world or cleared tiles: forget everything.
            Arrays.fill(keys, Long.MIN_VALUE);
            cursor = new TerrainColumns.Cursor();
            epoch = now;
        }
        int slot = (z & 15) << 4 | (x & 15);
        long key = (long) x << 32 | (z & 0xFFFFFFFFL);
        if (keys[slot] == key) return values[slot];
        int y = cursor.surfaceY(x, z);
        values[slot] = y;
        // Sea level is also the answer while a tile is missing, so it is always asked again.
        keys[slot] = y == ScaledAltitude.SEA_LEVEL ? Long.MIN_VALUE : key;
        return y;
    }
}
