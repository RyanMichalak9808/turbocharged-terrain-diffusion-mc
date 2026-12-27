package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.biome.TerrainBiomeRegistry;
import com.github.xandergos.terraindiffusionmc.biome.TerrainBiomeSettlement;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.BiomeClassifier;
import com.github.xandergos.terraindiffusionmc.pipeline.FastNoiseLite;
import com.github.xandergos.terraindiffusionmc.platform.PlatformPaths;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

/**
 * Optional biome-mod variants for Biome Classifier V2 zones (Terralith, Biomes O' Plenty).
 *
 * <p>Every V2 zone still maps to its vanilla base biome. When a biome mod is installed, some zones
 * also list modded biomes that fit the same ecology (a cherry terrace may become a Terralith sakura
 * grove, a peat bog a Biomes O' Plenty bog). A coarse Voronoi patch field decides, per patch, whether a
 * column keeps the vanilla base or takes one of the zone's modded variants, so the mods' biomes come
 * in as large regional patches inside the zones that suit them. The terrain, the zone tags and the
 * zone surface palettes are unchanged; only the Minecraft biome of the column differs.</p>
 *
 * <p>Nothing changes without the mods: the table is filled only with variants whose catalog entry
 * survived its {@code requiredMods} gate and whose biome actually resolved in the server's biome
 * registry ({@link #install}). An empty table makes {@link #active()} false and {@link #pick} is never
 * called. The zone-to-variant list is {@code /ttd/modded_zone_biomes.json} in the jar, or
 * {@code config/terrain-diffusion-mc/modded_zone_biomes.json} when that file exists.</p>
 */
public final class ModdedBiomes {
    private static final Logger LOG = LoggerFactory.getLogger(ModdedBiomes.class);
    private static final String RESOURCE = "/ttd/modded_zone_biomes.json";
    private static final String CONFIG_FILE = "modded_zone_biomes.json";

    /** Patch field: cell value noise, roughly 350 noise units across, wobbled so cells are not polygons. */
    private static final FastNoiseLite PATCH;
    private static final FastNoiseLite WARP_X, WARP_Z;
    private static final float WARP = 140f;

    static {
        PATCH = new FastNoiseLite(70411);
        PATCH.SetNoiseType(FastNoiseLite.NoiseType.Cellular);
        PATCH.SetCellularReturnType(FastNoiseLite.CellularReturnType.CellValue);
        PATCH.SetCellularDistanceFunction(FastNoiseLite.CellularDistanceFunction.Euclidean);
        PATCH.SetFrequency(1f / 350f);
        WARP_X = perlin(91733);
        WARP_Z = perlin(12917);
    }

    private static FastNoiseLite perlin(int seed) {
        FastNoiseLite f = new FastNoiseLite(seed);
        f.SetNoiseType(FastNoiseLite.NoiseType.Perlin);
        f.SetFrequency(1f / 220f);
        f.SetFractalType(FastNoiseLite.FractalType.FBm);
        f.SetFractalOctaves(2);
        return f;
    }

    /** Per zone id, the catalog indices of its usable modded variants (null or empty = none). */
    private static volatile short[][] table = new short[128][];
    private static volatile boolean active = false;
    private static volatile float share = 0.5f;

    private ModdedBiomes() {
    }

    /** True when at least one zone has a usable modded variant and the feature is on. */
    public static boolean active() {
        return active;
    }

    /**
     * The biome for one column of zone {@code zone} at world block (x, z): {@code base} or one of the
     * zone's modded variants. Deterministic in (x, z), so tiles, far lookups and the explorer agree.
     */
    public static short pick(int zone, short base, int x, int z) {
        short[] variants = zone >= 0 && zone < 128 ? table[zone] : null;
        if (variants == null || variants.length == 0) return base;
        float k = BiomeClassifier.noiseCoordinateScale();
        float nx = x * k, nz = z * k;
        float wx = nx + WARP * WARP_X.GetNoise(nx, nz);
        float wz = nz + WARP * WARP_Z.GetNoise(nx, nz);
        float u = 0.5f * (PATCH.GetNoise(wx, wz) + 1f);
        float s = share;
        if (u >= s) return base;
        int idx = (int) (u / s * variants.length);
        return variants[Math.min(variants.length - 1, Math.max(0, idx))];
    }

    /**
     * Builds the table for this server. {@code resolves} says whether a catalog index's own biome key
     * (not its vanilla fallback) exists in the biome registry. Returns true when the table changed.
     */
    public static synchronized boolean install(IntPredicate resolves) {
        short[][] next = new short[128][];
        int zones = 0, variants = 0;
        boolean enabled = TerrainDiffusionConfig.moddedBiomesEnabled();
        if (enabled) {
            TerrainBiomeRegistry registry = TerrainBiomeRegistry.instance();
            for (Map.Entry<String, List<String>> e : loadTable().entrySet()) {
                Zone zone = Zone.byKey(e.getKey());
                if (zone == null) {
                    LOG.warn("modded_zone_biomes: unknown zone '{}'", e.getKey());
                    continue;
                }
                List<Short> ok = new ArrayList<>();
                for (String key : e.getValue()) {
                    TerrainBiomeSettlement s = registry.byKey(key);
                    if (s == null || !resolves.test(s.index())) continue;
                    if (!ok.contains(s.index())) ok.add(s.index());
                }
                if (ok.isEmpty()) continue;
                short[] arr = new short[ok.size()];
                for (int i = 0; i < arr.length; i++) arr[i] = ok.get(i);
                next[zone.id] = arr;
                zones++;
                variants += arr.length;
            }
        }
        boolean changed = !Arrays.deepEquals(next, table);
        share = (float) TerrainDiffusionConfig.moddedBiomesShare();
        table = next;
        active = zones > 0;
        if (active) {
            LOG.info("Modded biome variants on: {} variants across {} V2 zones (share {})", variants, zones, share);
        } else if (!enabled) {
            LOG.info("Modded biome variants off (biomes.modded=false)");
        }
        return changed;
    }

    private static Map<String, List<String>> loadTable() {
        var type = new TypeToken<LinkedHashMap<String, List<String>>>() {}.getType();
        Gson gson = new Gson();
        try {
            Path file = PlatformPaths.configDir().resolve("terrain-diffusion-mc").resolve(CONFIG_FILE);
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    Map<String, List<String>> m = gson.fromJson(r, type);
                    if (m != null) {
                        LOG.info("Using {} for modded biome variants", file);
                        return m;
                    }
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not read config/terrain-diffusion-mc/{}: {}; using the built-in table", CONFIG_FILE, e.toString());
        }
        try (InputStream is = ModdedBiomes.class.getResourceAsStream(RESOURCE)) {
            if (is == null) return Map.of();
            try (Reader r = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                Map<String, List<String>> m = gson.fromJson(r, type);
                return m == null ? Map.of() : m;
            }
        } catch (Exception e) {
            LOG.warn("Could not read {}: {}", RESOURCE, e.toString());
            return Map.of();
        }
    }
}
