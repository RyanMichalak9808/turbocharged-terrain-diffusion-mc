package com.github.xandergos.terraindiffusionmc.underlands;

import com.github.xandergos.terraindiffusionmc.mountain.MountainCaves;
import com.github.xandergos.terraindiffusionmc.world.DensityVolume;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;

/**
 * The underlands field on the 4x8x4 cell-corner grid of a chunk.
 *
 * <p>The noise fill, Turbine v3 and the material rule all read the same grid. The first request
 * computes all four channels for the whole grid in one batch and keeps them in a per-thread cache, so
 * later requests are lookups. Points more than 8 blocks above the local surface are never computed:
 * there is nothing to carve there. The mining strata ({@link MiningStrata}) and then the surface
 * entrances ({@link CaveEntrances}) are applied to the cave channel right after Turbine.</p>
 */
public final class UnderlandsFields {
    public static final int CAVE = 0, LODE = 1, KIND = 2, RIVER = 3;
    /** Values for points that are not computed (high above the surface, or before a world is loaded). */
    static final float[] SKIPPED = {1.5f, -1f, 0f, 1f};

    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

    private UnderlandsFields() {
    }

    private static final class Cache {
        DensityVolume volume;
        UnderlandsSeed seed;
        float[][] values = new float[4][];
        // scratch
        float[] x = new float[0], y = new float[0], z = new float[0], s = new float[0];
        int[] index = new int[0], bx = new int[0], bz = new int[0];
    }

    /** Vertical range of the loaded world, for the corner grid of a chunk ({@link #chunkGrid}). */
    private static volatile int worldMinY = -64, worldHeight = 384;

    public static void setWorldHeight(int minY, int height) {
        worldMinY = minY;
        worldHeight = height;
    }

    /** The 4x8x4 cell-corner grid of the chunk that contains a block, the same one Turbine v3 uses. */
    static DensityVolume chunkGrid(int blockX, int blockZ) {
        return TurbineV3.cellVolume(new DensityVolume(16, worldHeight, 16, blockX & ~15, worldMinY, blockZ & ~15));
    }

    /**
     * One channel at one block. Minecraft 26.2 evaluates density functions point by point: a cell
     * corner computes (or finds) the whole corner grid of its chunk, so a chunk costs one batch.
     */
    public static float valueAt(int channel, int x, int y, int z) {
        UnderlandsSeed seed = Turbine.seed();
        if (seed == null) return SKIPPED[channel];
        Cache cache = CACHE.get();
        if (cache.seed == seed && cache.volume != null) {
            int i = cache.volume.indexOfBlock(x, y, z);
            if (i >= 0) return cache.values[channel][i];
        }
        DensityVolume grid = chunkGrid(x, z);
        int i = grid.indexOfBlock(x, y, z);
        if (i < 0) return samplePoint(x, y, z, TerrainColumns.surfaceY(x, z))[channel];
        compute(cache, seed, grid);
        return cache.values[channel][i];
    }

    /** One channel of a chunk, interpolated between cell corners as {@code minecraft:interpolated} does. */
    static final class ChunkChannel {
        private final int channel;
        private DensityVolume grid;
        private float[] v;

        ChunkChannel(int channel) {
            this.channel = channel;
        }

        float get(int x, int y, int z) {
            if (grid == null || (x & ~15) != grid.minBlockX() || (z & ~15) != grid.minBlockZ()) {
                grid = chunkGrid(x, z);
                float[] shared = cachedChannel(channel, grid);
                v = shared == null ? null : java.util.Arrays.copyOf(shared, grid.size());
            }
            if (v == null) return SKIPPED[channel];
            int dx = x - grid.minBlockX(), dy = y - grid.minBlockY(), dz = z - grid.minBlockZ();
            if (dy < 0 || dy >= (grid.sizeY() - 1) * 8) return SKIPPED[channel];
            float fx = (dx & 3) / 4f, fy = (dy & 7) / 8f, fz = (dz & 3) / 4f;
            int i00 = grid.indexUnchecked(dx >> 2, dy >> 3, dz >> 2);
            int i10 = i00 + grid.sizeY(), i01 = i00 + grid.sizeX() * grid.sizeY(), i11 = i01 + grid.sizeY();
            float a = lerp(fx, lerp(fy, v[i00], v[i00 + 1]), lerp(fy, v[i10], v[i10 + 1]));
            float b = lerp(fx, lerp(fy, v[i01], v[i01 + 1]), lerp(fy, v[i11], v[i11 + 1]));
            return lerp(fz, a, b);
        }

        private static float lerp(float t, float a, float b) {
            return a + t * (b - a);
        }
    }

    /**
     * The per-thread cached values of one channel over {@code volume} (computing them if needed),
     * indexed by {@link DensityVolume#indexUnchecked}. Shared and overwritten by the next call on this
     * thread: read it right away. Null before a world is loaded. Used by Turbine v3, which asks for the
     * same cell grid vanilla's interpolation would, so a material pass on the same thread hits the same cache.
     */
    public static float[] cachedChannel(int channel, DensityVolume volume) {
        UnderlandsSeed seed = Turbine.seed();
        if (seed == null) return null;
        Cache cache = CACHE.get();
        if (cache.seed != seed || cache.volume == null || !cache.volume.equals(volume)) compute(cache, seed, volume);
        return cache.values[channel];
    }

    private static void compute(Cache cache, UnderlandsSeed seed, DensityVolume volume) {
        int total = volume.size();
        for (int ch = 0; ch < 4; ch++) {
            if (cache.values[ch] == null || cache.values[ch].length < total) cache.values[ch] = new float[total];
        }
        if (cache.x.length < total) {
            cache.x = new float[total];
            cache.y = new float[total];
            cache.z = new float[total];
            cache.s = new float[total];
            cache.index = new int[total];
            cache.bx = new int[total];
            cache.bz = new int[total];
        }
        int n = 0;
        TerrainColumns.Cursor cursor = new TerrainColumns.Cursor();
        for (int zi = 0; zi < volume.sizeZ(); zi++) {
            int bz = volume.blockZ(zi);
            float wz = Math.floorMod(bz, UnderlandsProgram.WRAP);
            for (int xi = 0; xi < volume.sizeX(); xi++) {
                int bx = volume.blockX(xi);
                float wx = Math.floorMod(bx, UnderlandsProgram.WRAP);
                int surface = cursor.surfaceY(bx, bz);
                int base = volume.indexUnchecked(xi, 0, zi);
                for (int yi = 0; yi < volume.sizeY(); yi++) {
                    int by = volume.blockY(yi);
                    int idx = base + yi;
                    if (by > surface + 8) {
                        for (int ch = 0; ch < 4; ch++) cache.values[ch][idx] = SKIPPED[ch];
                        continue;
                    }
                    cache.x[n] = wx;
                    cache.y[n] = by;
                    cache.z[n] = wz;
                    cache.s[n] = surface;
                    cache.index[n] = idx;
                    cache.bx[n] = bx;
                    cache.bz[n] = bz;
                    n++;
                }
            }
        }
        if (n > 0) {
            float[][] out = new float[4][n];
            Turbine.evaluate(n, cache.x, cache.y, cache.z, cache.s, out);
            // Mining strata (shelves, overhangs, ravines): Java, after Turbine, before entrances.
            MiningStrata strata = MiningStrata.current();
            if (strata != null) strata.apply(n, cache.bx, cache.y, cache.bz, cache.s, out[0]);
            // Themed rooms inside mountains.
            MountainCaves rooms = MountainCaves.current();
            if (rooms != null) rooms.carve(n, cache.bx, cache.y, cache.bz, cache.s, out[0]);
            // Surface entrances: a separate Java step after Turbine, so both back ends agree.
            CaveEntrances entrances = CaveEntrances.current();
            if (entrances != null) entrances.carve(n, cache.bx, cache.y, cache.bz, cache.s, out[0], null);
            for (int i = 0; i < n; i++) {
                int idx = cache.index[i];
                cache.values[0][idx] = out[0][i];
                cache.values[1][idx] = out[1][i];
                cache.values[2][idx] = out[2][i];
                cache.values[3][idx] = out[3][i];
            }
        }
        cache.volume = volume;
        cache.seed = seed;
    }

    /**
     * The full cave channel (Turbine, then mining strata, then surface entrances) for scattered points, as the chunk
     * generator would carve it: {@code out[i] < 0} is air. Block coordinates in {@code x} and {@code z}; for planners that
     * need the real cavern shape (Underkingdoms) rather than a column-by-column volume.
     */
    public static void caveBatch(int n, int[] bx, float[] y, int[] bz, float[] s, float[] out) {
        caves(n, bx, y, bz, s, out, true);
    }

    /** Like {@link #caveBatch} but only the big caverns: no mountain rooms and no surface entrances, which ask for the terrain around them. */
    public static void cavernBatch(int n, int[] bx, float[] y, int[] bz, float[] s, float[] out) {
        caves(n, bx, y, bz, s, out, false);
    }

    private static void caves(int n, int[] bx, float[] y, int[] bz, float[] s, float[] out, boolean whole) {
        UnderlandsSeed seed = Turbine.seed();
        if (seed == null) {
            java.util.Arrays.fill(out, 0, n, 1.5f);
            return;
        }
        float[] fx = new float[n], fz = new float[n];
        for (int i = 0; i < n; i++) {
            fx[i] = Math.floorMod(bx[i], UnderlandsProgram.WRAP);
            fz[i] = Math.floorMod(bz[i], UnderlandsProgram.WRAP);
        }
        float[][] o = new float[4][n];
        Turbine.evaluate(n, fx, y, fz, s, o);
        MiningStrata strata = MiningStrata.current();
        if (strata != null) strata.apply(n, bx, y, bz, s, o[0]);
        MountainCaves rooms = whole ? MountainCaves.current() : null;
        if (rooms != null) rooms.carve(n, bx, y, bz, s, o[0]);
        CaveEntrances entrances = whole ? CaveEntrances.current() : null;
        if (entrances != null) entrances.carve(n, bx, y, bz, s, o[0], null);
        System.arraycopy(o[0], 0, out, 0, n);
    }

    /** The cave field without mountain rooms or entrances (Java only), for planning the rooms. */
    public static MountainCaves.Field beforeRooms(UnderlandsSeed seed) {
        return (x, y, z) -> {
            float s = TerrainColumns.surfaceY(x, z);
            float[][] out = new float[4][1];
            Turbine.evaluateJava(seed, 1,
                    new float[]{Math.floorMod(x, UnderlandsProgram.WRAP)}, new float[]{y},
                    new float[]{Math.floorMod(z, UnderlandsProgram.WRAP)}, new float[]{s}, out);
            MiningStrata strata = MiningStrata.current();
            if (strata != null) strata.apply(1, new int[]{x}, new float[]{y}, new int[]{z}, new float[]{s}, out[0]);
            return out[0][0];
        };
    }

    /** Single point, for code outside the volume path (vault placement, debug). Java only. */
    public static float[] samplePoint(int x, int y, int z, int surface) {
        UnderlandsSeed seed = Turbine.seed();
        if (seed == null || y > surface + 8) return SKIPPED.clone();
        float[][] out = new float[4][1];
        Turbine.evaluateJava(seed, 1,
                new float[]{Math.floorMod(x, UnderlandsProgram.WRAP)}, new float[]{y},
                new float[]{Math.floorMod(z, UnderlandsProgram.WRAP)}, new float[]{surface}, out);
        MiningStrata strata = MiningStrata.current();
        if (strata != null) strata.apply(1, new int[]{x}, new float[]{y}, new int[]{z}, new float[]{surface}, out[0]);
        MountainCaves rooms = MountainCaves.current();
        if (rooms != null) rooms.carve(1, new int[]{x}, new float[]{y}, new int[]{z}, new float[]{surface}, out[0]);
        CaveEntrances entrances = CaveEntrances.current();
        if (entrances != null) {
            entrances.carve(1, new int[]{x}, new float[]{y}, new int[]{z}, new float[]{surface}, out[0], null);
        }
        return new float[]{out[0][0], out[1][0], out[2][0], out[3][0]};
    }
}
