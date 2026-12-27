package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider.HeightmapData;
import com.github.xandergos.terraindiffusionmc.world.HeightConverter;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;

/**
 * Read-only view of the terrain tile a chunk lives in: surface heights and V2 tags by world column.
 * Lookups outside the tile clamp to its edge, so a chunk never forces a neighbouring tile to be built
 * just to place a few blocks (the only cost is a slightly softer feature right on a tile seam).
 */
public final class TileView {
    private final HeightmapData data;
    private final int startX, startZ;
    public final TerrainTags tags;

    private TileView(HeightmapData data, int startX, int startZ) {
        this.data = data;
        this.startX = startX;
        this.startZ = startZ;
        this.tags = data.tags;
    }

    /** For offline harnesses: a view over a tile built by hand. */
    public static TileView of(HeightmapData data, int startX, int startZ) {
        return new TileView(data, startX, startZ);
    }

    /** The tile holding block column (x, z); null when the world has no V2 tags there (old world, far lookup). */
    public static TileView at(int x, int z) {
        if (!BiomeClassifierV2.enabled()) return null;
        int size = TerrainDiffusionConfig.tileSize();
        int shift = Integer.numberOfTrailingZeros(size);
        int sx = (x >> shift) << shift, sz = (z >> shift) << shift;
        HeightmapData d = LocalTerrainProvider.getInstance().fetchHeightmap(sz, sx, sz + size, sx + size);
        if (d == null || d.tags == null || d.heightmap == null) return null;
        return new TileView(d, sx, sz);
    }

    /** Whether a column stands in a volcanic basalt province (false in worlds without V2 tags). */
    public static boolean volcanic(int x, int z) {
        TileView t = at(x, z);
        return t != null && Lithology.byId(t.tags.lith(t.index(x, z))) == Lithology.VOLCANIC_BASALT;
    }

    private int clampX(int x) {
        return Math.max(0, Math.min(data.width - 1, x - startX));
    }

    private int clampZ(int z) {
        return Math.max(0, Math.min(data.height - 1, z - startZ));
    }

    /** Pre-erosion surface Y of a column (clamped to the tile). */
    public int surface(int x, int z) {
        int y = HeightConverter.convertToMinecraftHeight(data.heightmap[clampZ(z)][clampX(x)]);
        return Math.min(y, TerrainColumns.MAX_SURFACE_Y);
    }

    /** Index into the tags for a column (clamped to the tile). */
    public int index(int x, int z) {
        return clampZ(z) * tags.width + clampX(x);
    }

    public boolean inside(int x, int z) {
        return x >= startX && z >= startZ && x < startX + data.width && z < startZ + data.height;
    }
}
