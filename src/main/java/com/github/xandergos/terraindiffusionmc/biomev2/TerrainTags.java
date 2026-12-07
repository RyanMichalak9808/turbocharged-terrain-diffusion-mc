package com.github.xandergos.terraindiffusionmc.biomev2;

/**
 * Per-column facts Biome Classifier V2 hands to the world builder, one byte each, row-major over a tile
 * (index {@code z * width + x}). The surface pass and the 3D erosion read these instead of recomputing
 * anything, so a chunk never needs a neighbour tile. About 7 bytes per column.
 */
public final class TerrainTags {
    public static final int FLAG_TALUS = 8;

    public final int width, rows;
    public final byte[] zone;
    /** Surface slope in degrees, 0..90. */
    public final byte[] slope;
    /** Topographic position over 16 blocks, clamped to -127..127 blocks. */
    public final byte[] tpi16;
    /** Lithology ordinal in bits 0-2, {@link #FLAG_TALUS} above. */
    public final byte[] lithFlags;
    /** tempEff * 100, -100..100. */
    public final byte[] temp;
    /** Distance to the shore in blocks, capped at 255. */
    public final byte[] coast;
    /** h * 255. */
    public final byte[] h255;

    public TerrainTags(int width, int rows) {
        this.width = width;
        this.rows = rows;
        int n = width * rows;
        zone = new byte[n];
        slope = new byte[n];
        tpi16 = new byte[n];
        lithFlags = new byte[n];
        temp = new byte[n];
        coast = new byte[n];
        h255 = new byte[n];
    }

    public int lith(int i) {
        return lithFlags[i] & 7;
    }

    public boolean talus(int i) {
        return (lithFlags[i] & FLAG_TALUS) != 0;
    }

    public float slopeDeg(int i) {
        return slope[i] & 0xff;
    }

    public float tempEff(int i) {
        return temp[i] / 100f;
    }

    public float h(int i) {
        return (h255[i] & 0xff) / 255f;
    }

    public int coastDist(int i) {
        return coast[i] & 0xff;
    }
}
