package com.github.xandergos.terraindiffusionmc.world;

import com.github.xandergos.terraindiffusionmc.pipeline.WorldPipelineModelConfig;

public class HeightConverter {
    private static final int SEA_LEVEL = 63;
    private static final short MAX_PIPELINE_METERS = 10_000;

    private static float getResolutionForScale(int configuredScale) {
        return WorldPipelineModelConfig.nativeResolution() / WorldScaleManager.clampScale(configuredScale);
    }

    public static int convertToMinecraftHeight(short meters) {
        return convertToMinecraftHeight(meters, WorldScaleManager.getCurrentScale());
    }

    /**
     * Every possible answer per world scale, built on first use (256 KB per scale): the conversion
     * runs per block column and per biome cell, and the underwater branch takes a square root
     * (3.16.12). Same arithmetic as {@link #compute}, so the same heights.
     */
    private static final java.util.concurrent.atomic.AtomicReferenceArray<int[]> TABLES =
            new java.util.concurrent.atomic.AtomicReferenceArray<>(WorldScaleManager.MAX_SCALE + 1);

    public static int convertToMinecraftHeight(short meters, int configuredScale) {
        int scale = WorldScaleManager.clampScale(configuredScale);
        int[] table = TABLES.get(scale);
        if (table == null) {
            table = new int[65536];
            for (int m = Short.MIN_VALUE; m <= Short.MAX_VALUE; m++) table[m - Short.MIN_VALUE] = compute((short) m, scale);
            TABLES.set(scale, table);
        }
        return table[meters - Short.MIN_VALUE];
    }

    private static int compute(short meters, int configuredScale) {
        int baseY;
        float resolution = getResolutionForScale(configuredScale);

        if (meters >= 0) {
            baseY = (int) (meters / resolution);
        } else {
            baseY = (int) (-Math.sqrt(Math.abs(meters) + 10) + Math.sqrt(10.0)) - 1;
        }

        return baseY + SEA_LEVEL;
    }

    /**
     * Returns the highest generated block Y expected from pipeline output for a given scale.
     */
    public static int getMaxGeneratedYForScale(int configuredScale) {
        return convertToMinecraftHeight(MAX_PIPELINE_METERS, configuredScale);
    }
}
