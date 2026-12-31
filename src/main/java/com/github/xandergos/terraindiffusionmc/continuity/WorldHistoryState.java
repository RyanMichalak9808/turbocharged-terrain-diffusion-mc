package com.github.xandergos.terraindiffusionmc.continuity;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

/**
 * What {@link WorldHistory} remembers in the world save ({@code data/terrain-diffusion-mc/world_history.dat}): which
 * mods and which terrain made the land, which chunks existed when either last changed, and the measured seam.
 * Losing this file is harmless: the next start takes stock of the world again.
 */
final class WorldHistoryState extends SavedData {
    private static final Codec<Map<String, long[]>> LAND = Codec.unboundedMap(Codec.STRING,
            Codec.LONG_STREAM.xmap(LongStream::toArray, LongStream::of));
    private static final Codec<Map<String, int[]>> SEAMS = Codec.unboundedMap(Codec.STRING,
            Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of));
    private static final Codec<WorldHistoryState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("mods", "").forGetter(s -> s.mods),
            Codec.STRING.optionalFieldOf("terrain", "").forGetter(s -> s.terrain),
            LAND.optionalFieldOf("structure_land", Map.of()).forGetter(s -> new HashMap<>(s.structureLand)),
            LAND.optionalFieldOf("terrain_land", Map.of()).forGetter(s -> new HashMap<>(s.terrainLand)),
            SEAMS.optionalFieldOf("seams", Map.of()).forGetter(s -> new HashMap<>(s.seams)),
            Codec.INT.optionalFieldOf("format", 0).forGetter(s -> s.format)
    ).apply(i, WorldHistoryState::new));

    /** Raised when what an earlier version saved here can no longer be trusted. 1: 3.26.9. */
    static final int FORMAT = 1;

    static final SavedDataType<WorldHistoryState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "world_history"),
            WorldHistoryState::new, CODEC, DataFixTypes.LEVEL);

    volatile int format;
    /** Every loaded mod and its version, as a hash; empty for a world this record does not know yet. */
    volatile String mods = "";
    /** The terrain generator and the settings that shape it, as a hash. */
    volatile String terrain = "";
    /** Chunks saved when the mods last changed, by region: 1024 bits, or no longs at all for a full region. */
    final Map<String, long[]> structureLand = new ConcurrentHashMap<>();
    /** Chunks saved when the terrain last changed, the same way. */
    final Map<String, long[]> terrainLand = new ConcurrentHashMap<>();
    /** What was measured along the edge of {@link #terrainLand}; see {@link Seam}. */
    final Map<String, int[]> seams = new ConcurrentHashMap<>();

    WorldHistoryState() {
    }

    private WorldHistoryState(String mods, String terrain, Map<String, long[]> structureLand,
                              Map<String, long[]> terrainLand, Map<String, int[]> seams, int format) {
        this.format = format;
        this.mods = mods;
        this.terrain = terrain;
        this.structureLand.putAll(structureLand);
        this.terrainLand.putAll(terrainLand);
        this.seams.putAll(seams);
    }
}
