package com.github.xandergos.terraindiffusionmc.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Whether this world uses Biome Classifier V2 (and the 3D erosion that rides on its tags). Decided once:
 * a world created now follows {@code worldgen.biome_classifier_v2}; a world that already existed
 * (made before 3.12.0) stays off so its unexplored land does not seam against what is already there.
 * Kept in its own saved-data file so it never touches the other per-world settings.
 */
public final class BiomeV2State extends SavedData {
    private static final Codec<BiomeV2State> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("decided", false).forGetter(s -> s.decided),
            Codec.BOOL.optionalFieldOf("enabled", false).forGetter(s -> s.enabled)
    ).apply(i, BiomeV2State::new));

    public static final SavedDataType<BiomeV2State> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("terrain-diffusion-mc", "biome_v2"),
            () -> new BiomeV2State(false, false), CODEC, DataFixTypes.LEVEL);

    private boolean decided, enabled;

    private BiomeV2State(boolean decided, boolean enabled) {
        this.decided = decided;
        this.enabled = enabled;
    }

    public boolean decided() {
        return decided;
    }

    public boolean enabled() {
        return enabled;
    }

    public void decide(boolean on) {
        this.decided = true;
        this.enabled = on;
        setDirty();
    }
}
