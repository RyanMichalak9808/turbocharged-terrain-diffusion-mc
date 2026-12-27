package com.github.xandergos.terraindiffusionmc.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Persisted per-world settings for terrain diffusion.
 *
 * <p>This is stored in the world save via Minecraft's saved-data storage.
 */
public final class WorldScaleSettingsState extends SavedData {
    private static final Codec<WorldScaleSettingsState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("scale", WorldScaleManager.DEFAULT_SCALE).forGetter(WorldScaleSettingsState::getScale),
            Codec.BOOL.optionalFieldOf("explicit_scale", false).forGetter(WorldScaleSettingsState::hasExplicitScale),
            // Since 3.9.0. Worlds saved before have none of these and load as "not compressed".
            Codec.BOOL.optionalFieldOf("compress_biomes", false).forGetter(WorldScaleSettingsState::compressBiomes),
            Codec.FLOAT.optionalFieldOf("biome_scrunch", 1.0f).forGetter(WorldScaleSettingsState::biomeScrunch),
            Codec.BOOL.optionalFieldOf("explicit_biomes", false).forGetter(WorldScaleSettingsState::hasExplicitBiomes),
            // Since 3.9.1: blocks per terrain pixel (0 = the world scale, i.e. not compressed).
            Codec.INT.optionalFieldOf("horizontal_scale", 0).forGetter(st -> st.horizontalScale),
            // Since 3.12.0: ocean geography version (-1 = world saved before it existed).
            Codec.INT.optionalFieldOf("ocean_geography", -1).forGetter(st -> st.oceanGeography),
            // Since 3.16.0: 3D mountain erosion and mining-strata caves (-1 = not decided yet, 0 = off, 1 = on).
            Codec.INT.optionalFieldOf("erosion", -1).forGetter(st -> st.erosion),
            Codec.INT.optionalFieldOf("mining_strata", -1).forGetter(st -> st.miningStrata),
            Codec.INT.optionalFieldOf("shaft_towers", -1).forGetter(st -> st.shaftTowers),
            // Since 3.19.0: who places the biomes (-1 = not decided yet, 0 = TTD zones, 1 = the biome mods' own table).
            Codec.INT.optionalFieldOf("biome_layout", -1).forGetter(st -> st.biomeLayout)
    ).apply(instance, WorldScaleSettingsState::new));

    private int scale;
    private boolean explicitScale;
    private boolean compressBiomes;
    private float biomeScrunch;
    private boolean explicitBiomes;
    private int horizontalScale;
    private int oceanGeography;
    private int erosion;
    private int miningStrata;
    private int shaftTowers;
    private int biomeLayout;

    private WorldScaleSettingsState(int configuredScale, boolean hasExplicitScale,
                                    boolean compressBiomes, float biomeScrunch, boolean explicitBiomes,
                                    int horizontalScale, int oceanGeography,
                                    int erosion, int miningStrata, int shaftTowers, int biomeLayout) {
        this.biomeLayout = biomeLayout;
        this.shaftTowers = shaftTowers;
        this.erosion = erosion;
        this.miningStrata = miningStrata;
        this.horizontalScale = Math.max(0, horizontalScale);
        this.oceanGeography = oceanGeography;
        this.scale = WorldScaleManager.clampScale(configuredScale);
        this.explicitScale = hasExplicitScale;
        this.compressBiomes = compressBiomes;
        this.biomeScrunch = BiomeCompression.clampFactor(biomeScrunch);
        this.explicitBiomes = explicitBiomes;
    }

    /**
     * Creates a default state for worlds that do not yet have saved terrain diffusion settings.
     */
    public static WorldScaleSettingsState createDefault() {
        return new WorldScaleSettingsState(WorldScaleManager.DEFAULT_SCALE, false, false, 1.0f, false, 0, -1, -1, -1, -1, -1);
    }

    /**
     * Type descriptor used by the saved-data storage.
     */
    public static final SavedDataType<WorldScaleSettingsState> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath("terrain-diffusion-mc", "terrain_diffusion_world_settings"),
                    WorldScaleSettingsState::createDefault,
                    CODEC,
                    DataFixTypes.LEVEL);

    /**
     * Returns the currently persisted world scale.
     */
    public int getScale() {
        return scale;
    }

    /**
     * Returns whether this world has an explicitly chosen scale.
     */
    public boolean hasExplicitScale() {
        return explicitScale;
    }

    /**
     * Applies a new persisted world scale and marks the state dirty.
     */
    public void setScale(int configuredScale) {
        this.scale = WorldScaleManager.clampScale(configuredScale);
        this.explicitScale = true;
        setDirty();
    }

    public boolean compressBiomes() {
        return compressBiomes;
    }

    public float biomeScrunch() {
        return biomeScrunch;
    }

    /** Whether this world's biome compression was decided (at creation, or on first load after 3.9.0). */
    public boolean hasExplicitBiomes() {
        return explicitBiomes;
    }

    /** Stores this world's biome compression and marks the state dirty. */
    public void setBiomeCompression(boolean compress, float scrunch) {
        this.compressBiomes = compress;
        this.biomeScrunch = BiomeCompression.clampFactor(scrunch);
        this.explicitBiomes = true;
        setDirty();
    }

    /** Blocks per terrain pixel: the world scale unless the world was compressed. */
    public int getHorizontalScale() {
        return horizontalScale <= 0 ? scale : Math.max(1, Math.min(scale, horizontalScale));
    }

    public void setHorizontalScale(int horizontal) {
        this.horizontalScale = Math.max(1, Math.min(scale, horizontal));
        setDirty();
    }

    /** Ocean geography version, or -1 when the world was saved before 3.12.0. */
    public int oceanGeography() {
        return oceanGeography;
    }

    /** 3D mountain erosion: -1 not decided, 0 off, 1 on. */
    public int erosion() {
        return erosion;
    }

    /** Mining-strata caves: -1 not decided, 0 off (classic caves), 1 on. */
    public int miningStrata() {
        return miningStrata;
    }

    /** Mineshaft towers: -1 not decided, 0 off, 1 on. */
    public int shaftTowers() {
        return shaftTowers;
    }

    public void setStyle(boolean erosionOn, boolean miningStrataOn, boolean shaftTowersOn) {
        this.shaftTowers = shaftTowersOn ? 1 : 0;
        this.erosion = erosionOn ? 1 : 0;
        this.miningStrata = miningStrataOn ? 1 : 0;
        setDirty();
    }

    /** Biome layout: -1 not decided, 0 TTD zones, 1 the biome mods' own table. */
    public int biomeLayout() {
        return biomeLayout;
    }

    public void setBiomeLayout(boolean modsLayout) {
        this.biomeLayout = modsLayout ? 1 : 0;
        setDirty();
    }

    public void setOceanGeography(int version) {
        this.oceanGeography = Math.max(0, version);
        setDirty();
    }
}
