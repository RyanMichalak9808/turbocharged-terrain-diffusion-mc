package com.github.xandergos.terraindiffusionmc.continuity;

import com.github.xandergos.terraindiffusionmc.config.SettingsCatalog;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps a world whole when the mod that made it is updated. Land that is already there is never touched by Minecraft;
 * what can go wrong is the edge, where new land made by newer rules meets it. So this class remembers which chunks were
 * there when something last changed:
 * <ul>
 *   <li>when the <b>terrain</b> changed (the generator itself, a setting that shapes land, a biome mod), {@link Seam}
 *       bends new land to meet the old in height and biome;</li>
 *   <li>when <b>any mod</b> changed, no new structure is started that would reach into old land, because the part in the
 *       old chunks could never be built ({@link #cutByOldLand}).</li>
 * </ul>
 * Nothing here depends on a developer remembering to raise a number: the terrain is recognised by a hash of its source
 * code made at build time ({@code gradle/world-safety.gradle}), the mods by their versions. See WORLD_SAFETY.md.
 */
public final class WorldHistory {
    static final Logger LOG = LoggerFactory.getLogger("TTD-World-History");

    private static volatile @Nullable WorldHistory current;

    final ServerLevel level;
    final WorldHistoryState state;
    final TerrainDiffusionBiomeSource biomes;
    private final SavedChunks saved;
    /** Chunks read this session; the part of a chunk anyone asks for is worked out by the reader. */
    private final Map<Long, CompletableFuture<Optional<Seen>>> seen = new ConcurrentHashMap<>();

    /** What is kept of a chunk that was read: its stages, and its kingdom plan if a kingdom tile starts there. */
    record Seen(boolean terrain, boolean structures, Map<String, CompoundTag> starts) {
    }

    private WorldHistory(ServerLevel level, WorldHistoryState state, TerrainDiffusionBiomeSource biomes) {
        this.level = level;
        this.state = state;
        this.biomes = biomes;
        this.saved = new SavedChunks(level);
    }

    public static @Nullable WorldHistory current() {
        return current;
    }

    public static void close() {
        current = null;
        Seam.reset();
    }

    /** Takes stock of the world. Runs while the overworld loads, before any chunk is generated. */
    public static void open(ServerLevel level) {
        close();
        if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof TerrainDiffusionBiomeSource source)) return;
        try {
            WorldHistoryState st = level.getDataStorage().computeIfAbsent(WorldHistoryState.TYPE);
            String mods = hash(mods(false)), terrain = hash(terrain());
            boolean newMods = !mods.equals(st.mods), newTerrain = !terrain.equals(st.terrain);
            if (!newTerrain && st.format < WorldHistoryState.FORMAT) {
                // 3.26.8 could take old chunks for unfinished when reading them took too long, and saved that.
                newTerrain = !st.terrainLand.isEmpty();
                if (newTerrain) LOG.info("The edge of older land is measured again: 3.26.8 may have missed parts of it");
            }
            if (st.format != WorldHistoryState.FORMAT) {
                st.format = WorldHistoryState.FORMAT;
                st.setDirty();
            }
            if (newMods || newTerrain) {
                long t0 = System.nanoTime();
                Path folder = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT)).resolve("region");
                Map<String, long[]> land = LandMap.scan(folder);
                boolean known = !st.mods.isEmpty();
                if (newMods) {
                    st.structureLand.clear();
                    st.structureLand.putAll(land);
                }
                if (newTerrain) {
                    st.terrainLand.clear();
                    st.terrainLand.putAll(land);
                    st.seams.clear();
                }
                st.mods = mods;
                st.terrain = terrain;
                st.setDirty();
                if (!land.isEmpty()) {
                    LOG.info("{}: {} chunks in {} regions already exist and stay as they are ({}; read in {} ms)",
                            known ? "This world was last played with other mods or settings" : "This world is older than its history file",
                            LandMap.count(land), land.size(),
                            newTerrain ? "new land will be fitted to them" : "the terrain itself has not changed", (System.nanoTime() - t0) / 1_000_000);
                }
            }
            current = new WorldHistory(level, st, source);
        } catch (RuntimeException e) {
            // Never keep a world from loading over this.
            LOG.error("The world's history could not be read; new land may not line up with the old", e);
        }
    }

    private static String mods(boolean biomesOnly) {
        TreeSet<String> all = new TreeSet<>();
        FabricLoader.getInstance().getAllMods().forEach(m -> {
            String id = m.getMetadata().getId();
            if (!biomesOnly) all.add(id + "@" + m.getMetadata().getVersion().getFriendlyString());
            // Only mods that bring biomes change where the land's own biomes go.
            else if (m.findPath("data/" + id + "/worldgen/biome").isPresent() && !id.startsWith("fabric") && !id.equals("minecraft")
                    && !id.startsWith("terrain-diffusion")) all.add(id);
        });
        return String.join("\n", all);
    }

    private static String terrain() {
        StringBuilder s = new StringBuilder("code=");
        try (InputStream in = WorldHistory.class.getResourceAsStream("/world-safety.properties")) {
            Properties p = new Properties();
            if (in != null) p.load(in);
            s.append(p.getProperty("terrain", "unknown"));
        } catch (java.io.IOException e) {
            s.append("unknown");
        }
        for (SettingsCatalog.Setting set : SettingsCatalog.all()) {
            if (set.applies() != SettingsCatalog.Applies.NEW_CHUNKS) continue;
            String k = set.key();
            if (k.startsWith("oceans.") || k.startsWith("terrain.") || k.startsWith("worldgen.")) {
                s.append('\n').append(k).append('=').append(TerrainDiffusionConfig.runningValue(k));
            }
        }
        return s.append("\nbiome mods=").append(mods(true)).toString();
    }

    private static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d, 0, 12);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- reading old chunks ----

    /** Asks the storage for a chunk as it was saved. Never loads it into the world and never waits for the server
     *  thread or a chunk worker. Fails, instead of coming back empty, when the chunk may be there but cannot be had now. */
    CompletableFuture<Optional<OldChunk>> read(int chunkX, int chunkZ) {
        return saved.read(chunkX, chunkZ).thenApply(tag -> tag.map(OldChunk::new));
    }

    CompletableFuture<Optional<Seen>> look(int chunkX, int chunkZ) {
        if (seen.size() > 200_000) seen.clear();
        long key = ChunkPos.pack(chunkX, chunkZ);
        var known = seen.get(key);
        // one that could not be had is asked for again
        if (known != null && known.isCompletedExceptionally()) seen.remove(key, known);
        return seen.computeIfAbsent(key, k -> read(chunkX, chunkZ).thenApply(c -> c.map(chunk -> {
            Map<String, CompoundTag> starts = new LinkedHashMap<>();
            CompoundTag all = chunk.structureStarts();
            for (String id : all.keySet()) if (id.startsWith("terrain-diffusion-mc:underkingdom")) starts.put(id, all.getCompoundOrEmpty(id).copy());
            return new Seen(chunk.hasTerrain(), chunk.knowsStructures(), starts.isEmpty() ? Map.of() : starts);
        })));
    }

    // ---- structures ----

    /** Whether any land is older than the last update of a mod. */
    public boolean hasOldLand() {
        return !state.structureLand.isEmpty();
    }

    /** Whether a chunk was there, at any stage, when a mod last changed. */
    public boolean hadChunk(int chunkX, int chunkZ) {
        return !state.structureLand.isEmpty() && LandMap.has(state.structureLand, chunkX, chunkZ);
    }

    /**
     * Whether a structure that was only now planned reaches into land from before the last update. Those chunks asked for
     * their structures when they were made, and every start they were told about is saved beside them; one that is new
     * was unknown to them, so its part there would be missing.
     */
    public boolean cutByOldLand(BoundingBox box) {
        if (state.structureLand.isEmpty()) return false;
        java.util.List<CompletableFuture<Optional<Seen>>> asked = new java.util.ArrayList<>();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
            if (hadChunk(x, z)) asked.add(look(x, z));
        }
        for (var f : asked) {
            try {
                if (f.join().map(Seen::structures).orElse(false)) return true;
            } catch (CompletionException e) {
                // Better one structure fewer than one cut in half.
                LOG.warn("Not known whether a new structure would reach into old land, so it is left out: {}", e.getCause().getMessage());
                return true;
            }
        }
        return false;
    }

    /** The start of one of TTD's kingdom structures as it was saved in an old chunk, or null. */
    public @Nullable CompoundTag oldStart(int chunkX, int chunkZ, String structure) {
        return hadChunk(chunkX, chunkZ) ? look(chunkX, chunkZ).join().map(s -> s.starts().get(structure)).orElse(null) : null;
    }

    /** Starts reading an old chunk ahead of {@link #oldStart}. */
    public void prefetch(int chunkX, int chunkZ) {
        if (hadChunk(chunkX, chunkZ)) look(chunkX, chunkZ);
    }
}
