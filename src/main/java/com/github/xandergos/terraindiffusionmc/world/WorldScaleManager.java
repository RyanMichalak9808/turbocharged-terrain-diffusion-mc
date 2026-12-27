package com.github.xandergos.terraindiffusionmc.world;

import net.minecraft.server.level.ServerLevel;

/**
 * Runtime access for world-scoped terrain scale.
 */
public final class WorldScaleManager {
    public static final int DEFAULT_SCALE = 2;
    private static final int MIN_SCALE = 1;
    public static final int MAX_SCALE = 6;

    private static volatile int currentScale = DEFAULT_SCALE;
    private static volatile int horizontalScale = DEFAULT_SCALE;

    private WorldScaleManager() {
    }

    /**
     * Loads or creates per-world scale settings and sets the active runtime value.
     *
     * <p>If the world has no explicit stored scale yet, this applies pending
     * world-creation selection when present, otherwise falls back to {@value #DEFAULT_SCALE}.
     */
    public static void initializeForWorld(ServerLevel serverWorld) {
        WorldScaleSettingsState worldScaleSettingsState = serverWorld.getDataStorage()
                .computeIfAbsent(WorldScaleSettingsState.TYPE);

        // A world without a stored scale is being created right now (worlds made by any TTD
        // version since per-world scale store one on their first load).
        boolean newWorld = !worldScaleSettingsState.hasExplicitScale();
        if (newWorld) {
            Integer pendingScale = WorldScaleSelectionState.consumePendingScale();
            int resolvedScale = pendingScale != null ? pendingScale : scaleFromDimensionType(serverWorld);
            worldScaleSettingsState.setScale(resolvedScale);
        }

        currentScale = clampScale(worldScaleSettingsState.getScale());

        Integer pendingHorizontal = WorldScaleSelectionState.consumePendingHorizontal();
        if (newWorld) {
            int h;
            if (pendingHorizontal != null) {
                h = pendingHorizontal;
            } else if (com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.newWorldCompressWorld()) {
                h = WorldCompression.horizontalForFactor(currentScale,
                        com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.newWorldCompression());
            } else {
                h = currentScale;
            }
            worldScaleSettingsState.setHorizontalScale(h);
        }
        horizontalScale = worldScaleSettingsState.getHorizontalScale();

        if (!worldScaleSettingsState.hasExplicitBiomes()) {
            WorldScaleSelectionState.BiomeChoice pending = WorldScaleSelectionState.consumePendingBiomes();
            if (newWorld) {
                // Create World screen choice first, then the config defaults (dedicated servers).
                boolean compress = pending != null ? pending.compress()
                        : com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.newWorldCompressBiomes();
                double scrunch = pending != null ? pending.scrunch()
                        : com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.newWorldBiomeScrunch();
                if (scrunch < BiomeCompression.MIN_FACTOR) scrunch = BiomeCompression.recommendedFactor(horizontalScale);
                worldScaleSettingsState.setBiomeCompression(compress, (float) scrunch);
            } else {
                // Made before biome compression existed: keep its biomes exactly as they were.
                worldScaleSettingsState.setBiomeCompression(false, BiomeCompression.recommendedFactor(currentScale));
            }
        } else {
            WorldScaleSelectionState.consumePendingBiomes();
        }
        BiomeCompression.set(worldScaleSettingsState.compressBiomes(), worldScaleSettingsState.biomeScrunch());

        // Erosion and cave style: Create World screen choice, then the config defaults; older worlds keep what they had.
        WorldScaleSelectionState.StyleChoice style = WorldScaleSelectionState.consumePendingStyle();
        if (worldScaleSettingsState.erosion() < 0 || worldScaleSettingsState.miningStrata() < 0
                || worldScaleSettingsState.shaftTowers() < 0) {
            boolean erosionOn = style != null ? style.erosion()
                    : com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.erosionEnabled();
            boolean strataOn = style != null ? style.miningStrata()
                    : !newWorld || com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.newWorldMiningStrata();
            // Older worlds had towers exactly when the config allowed them.
            boolean towersOn = style != null ? style.shaftTowers()
                    : com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.shaftTowersEnabled();
            worldScaleSettingsState.setStyle(erosionOn, strataOn, towersOn);
        }
        WorldStyle.set(worldScaleSettingsState.erosion() == 1, worldScaleSettingsState.miningStrata() == 1,
                worldScaleSettingsState.shaftTowers() == 1);

        // Biome Classifier V2: new worlds follow the config, worlds made before it existed stay off.
        BiomeV2State v2 = serverWorld.getDataStorage().computeIfAbsent(BiomeV2State.TYPE);
        if (!v2.decided()) {
            v2.decide(newWorld && com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.biomeClassifierV2());
        }
        com.github.xandergos.terraindiffusionmc.biomev2.BiomeClassifierV2.setEnabled(v2.enabled());

        // Biome layout: Create World choice, then the config default; worlds made before 3.18.2 keep the TTD zones.
        Boolean modLayout = WorldScaleSelectionState.consumePendingModLayout();
        if (worldScaleSettingsState.biomeLayout() < 0) {
            worldScaleSettingsState.setBiomeLayout(newWorld && (modLayout != null ? modLayout
                    : com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.newWorldModLayout()));
        }
        com.github.xandergos.terraindiffusionmc.biomev2.ModLayout.setWorldMode(worldScaleSettingsState.biomeLayout() == 1);
        // The mods' layout runs on V2's terrain analysis, so it needs the V2 path even when V2 zones are switched off.
        if (worldScaleSettingsState.biomeLayout() == 1) com.github.xandergos.terraindiffusionmc.biomev2.BiomeClassifierV2.setEnabled(true);
        if (worldScaleSettingsState.oceanGeography() < 0) {
            // New worlds follow oceans.geography; worlds made before 3.12.0 keep their sea floor.
            boolean on = newWorld && com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.newWorldOceanGeography();
            worldScaleSettingsState.setOceanGeography(on ? com.github.xandergos.terraindiffusionmc.ocean.OceanGeography.CURRENT : 0);
        }
        com.github.xandergos.terraindiffusionmc.ocean.OceanGeography.set(worldScaleSettingsState.oceanGeography());
    }

    /** Switches the running world's ocean geography (operator command) and persists it. */
    public static void setOceanGeography(ServerLevel serverWorld, int version) {
        WorldScaleSettingsState st = serverWorld.getDataStorage().computeIfAbsent(WorldScaleSettingsState.TYPE);
        st.setOceanGeography(version);
        com.github.xandergos.terraindiffusionmc.ocean.OceanGeography.set(st.oceanGeography());
        com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider.clearCache();
    }

    /**
     * A dedicated server picks its scale through the world preset
     * ({@code level-type=terrain-diffusion-mc:terrain_diffusion_scale_N}), whose dimension type is
     * {@code terrain_diffusion_scale_N}. Anything else gets the default scale.
     */
    private static int scaleFromDimensionType(ServerLevel serverWorld) {
        String path = serverWorld.dimensionTypeRegistration().unwrapKey()
                .map(key -> key.identifier().getPath()).orElse("");
        int at = path.lastIndexOf("_scale_");
        if (at >= 0) {
            try {
                return clampScale(Integer.parseInt(path.substring(at + 7)));
            } catch (NumberFormatException ignored) {
            }
        }
        return DEFAULT_SCALE;
    }

    /**
     * Returns the currently active world scale.
     */
    public static int getCurrentScale() {
        return currentScale;
    }

    /**
     * Blocks per terrain pixel along X and Z. Equal to {@link #getCurrentScale()} unless the world
     * is compressed (see {@link WorldCompression}); heights always follow the world scale.
     */
    public static int getHorizontalScale() {
        return horizontalScale;
    }

    /**
     * Updates world scale for the currently loaded world and persists it immediately.
     */
    public static void setCurrentScale(ServerLevel serverWorld, int configuredScale) {
        int clampedScale = clampScale(configuredScale);
        WorldScaleSettingsState worldScaleSettingsState = serverWorld.getDataStorage()
                .computeIfAbsent(WorldScaleSettingsState.TYPE);
        worldScaleSettingsState.setScale(clampedScale);
        currentScale = clampedScale;
        horizontalScale = worldScaleSettingsState.getHorizontalScale();
    }

    /**
     * Clamps world scale to supported runtime bounds.
     */
    public static int clampScale(int configuredScale) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, configuredScale));
    }
}
