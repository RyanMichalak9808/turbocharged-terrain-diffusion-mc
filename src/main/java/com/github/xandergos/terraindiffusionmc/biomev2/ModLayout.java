package com.github.xandergos.terraindiffusionmc.biomev2;

import com.github.xandergos.terraindiffusionmc.biome.TerrainBiomeRegistry;
import com.github.xandergos.terraindiffusionmc.biome.TerrainBiomeSettlement;
import com.github.xandergos.terraindiffusionmc.platform.PlatformMods;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * "Biome mods' layout" (per world, Create World &gt; Customize &gt; Biome Layout): instead of the Biome Classifier V2
 * zones, the installed biome mods place the biomes themselves, from climate values that TTD derives from its own
 * terrain.
 *
 * <p>The Overworld biome table is the server's {@code minecraft:overworld} multi-noise parameter list, which is
 * Terralith's full table when Terralith (with Lithostitched) is installed and vanilla's otherwise. When TerraBlender is
 * installed (Biomes O' Plenty), its regions are initialised on a private copy of that list for the world seed, so
 * Biomes O' Plenty's regions take part exactly as they do in a normal world. Each column gets a climate target point:
 * temperature and humidity from TTD's climate model, continentalness from sea depth, distance to the coast and height,
 * erosion from height and slope, weirdness from the local relief (peaks and valleys), depth 0 (the surface).</p>
 *
 * <p>TerraBlender is reached by reflection only, so TTD has no dependency on it. Rivers keep TTD's own river biomes
 * so they follow TTD's river network. Zone tags are cleared on such columns, so TTD's zone palettes do not paint over
 * the mods' surfaces.</p>
 */
public final class ModLayout {
    private static final Logger LOG = LoggerFactory.getLogger(ModLayout.class);
    private static final String[] BIOME_MODS = {"terralith", "biomesoplenty"};

    /** Whether the current world uses the mods' layout (set per world at load). */
    private static volatile boolean worldWantsIt = false;
    private static volatile Climate.ParameterList<Holder<Biome>> table = null;
    /** TerraBlender's findValuePositional(TargetPoint, int, int, int) on {@link #table}, or null. */
    private static volatile Method positional = null;
    private static volatile Map<Holder<Biome>, Short> indexOf = Map.of();
    private static volatile String source = "none";

    private ModLayout() {
    }

    /** True when the current world picks its biomes from the mods' table. */
    public static boolean active() {
        return worldWantsIt && table != null;
    }

    public static void setWorldMode(boolean modsLayout) {
        worldWantsIt = modsLayout;
        if (modsLayout) LOG.info("Biome layout for this world: biome mods' own layout ({})", source);
    }

    public static String describe() {
        return source;
    }

    /**
     * Called once per server start, before any world loads: reads the Overworld biome table, prepares TerraBlender's
     * regions for the seed and gives every Overworld biome of Terralith / Biomes O' Plenty a TTD biome index.
     */
    public static synchronized void prepare(RegistryAccess access, long seed) {
        table = null;
        positional = null;
        indexOf = Map.of();
        source = "none";
        try {
            Registry<MultiNoiseBiomeSourceParameterList> lists = access.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST);
            Optional<Holder.Reference<MultiNoiseBiomeSourceParameterList>> ow =
                    lists.get(ResourceKey.create(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST, Identifier.withDefaultNamespace("overworld")));
            if (ow.isEmpty()) {
                LOG.warn("No minecraft:overworld biome table; the biome mods' layout is unavailable");
                return;
            }
            Climate.ParameterList<Holder<Biome>> list = ow.get().value().parameters();
            boolean terralith = false;
            for (var pair : list.values()) {
                if (pair.getSecond().unwrapKey().map(k -> k.identifier().getNamespace().equals("terralith")).orElse(false)) {
                    terralith = true;
                    break;
                }
            }
            StringBuilder src = new StringBuilder(terralith ? "Terralith table" : "vanilla table");
            if (PlatformMods.isLoaded("terrablender")) {
                Climate.ParameterList<Holder<Biome>> tb = terraBlenderCopy(list, access, seed);
                if (tb != null) {
                    list = tb;
                    enableMaterialRules(access);
                    src.append(" + TerraBlender regions (Biomes O' Plenty)");
                }
            }
            Registry<Biome> biomes = access.lookupOrThrow(Registries.BIOME);
            indexOf = buildIndex(biomes);
            table = list;
            source = src.toString();
            LOG.info("Biome mods' layout ready: {}, {} biomes mapped", source, indexOf.size());
        } catch (Throwable t) {
            LOG.warn("Biome mods' layout unavailable: {}", t.toString());
            table = null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Climate.ParameterList<Holder<Biome>> terraBlenderCopy(Climate.ParameterList<Holder<Biome>> list,
                                                                       RegistryAccess access, long seed) {
        try {
            Class<?> ext = Class.forName("terrablender.worldgen.IExtendedParameterList");
            if (!ext.isInstance(list)) return null;
            Class<?> regionType = Class.forName("terrablender.api.RegionType");
            Object overworld = regionType.getField("OVERWORLD").get(null);
            Climate.ParameterList<Holder<Biome>> copy = (Climate.ParameterList<Holder<Biome>>) ext.getMethod("clone").invoke(list);
            ext.getMethod("initializeForTerraBlender", RegistryAccess.class, regionType, long.class).invoke(copy, access, overworld, seed);
            positional = ext.getMethod("findValuePositional", Climate.TargetPoint.class, int.class, int.class, int.class);
            return copy;
        } catch (Throwable t) {
            LOG.warn("TerraBlender regions not available for the biome mods' layout: {}", t.toString());
            positional = null;
            return null;
        }
    }

    /** Lets TerraBlender mods' own surface blocks apply on their biomes in the TTD dimension (TTD's rules handle the rest). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void enableMaterialRules(RegistryAccess access) {
        try {
            Object settings = access.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS,
                    Identifier.fromNamespaceAndPath("terrain-diffusion-mc", "terrain_diffusion"))).value();
            Class<?> ext = Class.forName("terrablender.worldgen.IExtendedNoiseGeneratorSettings");
            Class category;
            try {
                category = Class.forName("terrablender.api.MaterialRuleManager$RuleCategory");
            } catch (ClassNotFoundException e) {
                category = Class.forName("terrablender.api.SurfaceRuleManager$RuleCategory"); // TerraBlender for Minecraft 26.2
            }
            ext.getMethod("setRuleCategory", category).invoke(settings, Enum.valueOf(category, "OVERWORLD"));
        } catch (Throwable t) {
            LOG.warn("TerraBlender surface rules not available: {}", t.toString());
        }
    }

    /**
     * TTD biome index for every biome the layout can return. Catalog biomes keep their index. Overworld biomes of the
     * biome mods that the catalog lacks get new runtime entries (only when such a mod is installed, so a vanilla
     * install's catalog is untouched).
     */
    private static Map<Holder<Biome>, Short> buildIndex(Registry<Biome> biomes) {
        TerrainBiomeRegistry reg = TerrainBiomeRegistry.instance();
        boolean anyMod = false;
        for (String m : BIOME_MODS) anyMod |= PlatformMods.isLoaded(m);
        int next = Math.max(200, reg.indexUpperBound());
        boolean added = false;
        Map<Holder<Biome>, Short> out = new HashMap<>();
        for (Holder.Reference<Biome> h : biomes.listElements().toList()) {
            String key = h.key().identifier().toString();
            TerrainBiomeSettlement s = reg.byKey(key);
            if (s != null) {
                out.put(h, s.index());
                continue;
            }
            String ns = h.key().identifier().getNamespace();
            if (!anyMod || !List.of(BIOME_MODS).contains(ns)) continue;
            if (h.is(BiomeTags.IS_NETHER) || h.is(BiomeTags.IS_END)) continue;
            short idx = (short) next++;
            reg.register(new TerrainBiomeSettlement(idx, key, "minecraft:plains", "OVERWORLD", key.hashCode() & 0xffffff | 0x404040,
                    false, false, false, false, true, List.of()));
            out.put(h, idx);
            added = true;
        }
        if (added) reg.rebuild();
        return out;
    }

    /** The biome index for one column, or {@code fallback} when the table returns a biome TTD cannot place. */
    @SuppressWarnings("unchecked")
    public static short pick(TerrainContext c, int i, int x, int z, short fallback) {
        Climate.ParameterList<Holder<Biome>> t = table;
        if (t == null) return fallback;
        Climate.TargetPoint p = target(c, i);
        Holder<Biome> b;
        Method m = positional;
        try {
            b = m != null ? (Holder<Biome>) m.invoke(t, p, x >> 2, 16, z >> 2) : t.findValue(p);
        } catch (Throwable e) {
            b = t.findValue(p);
        }
        Short idx = indexOf.get(b);
        return idx != null ? idx : fallback;
    }

    /** Vanilla-style climate target for column i of the tile, from TTD's terrain and climate. */
    static Climate.TargetPoint target(TerrainContext c, int i) {
        // Temperature: tempEff is (T - 10 C) / 20, so vanilla's frozen / cold / temperate / warm / hot bands
        // (-0.45 / -0.15 / 0.2 / 0.55) fall at about 1 C, 7 C, 14 C and 21 C.
        float temperature = clamp(c.plainTemp[i], -1f, 1f);
        // Humidity: rainEff is precipitation / 2000 mm, minus rain shadow; bands -0.35 / -0.1 / 0.1 / 0.3 fall at
        // about 650, 900, 1100 and 1300 mm.
        float humidity = clamp(c.rainEff[i] * 2f - 1f, -1f, 1f);
        // The hot band (> 0.55) is desert at any humidity in vanilla-style tables, and jungles sit in the warm band.
        // Hot land with enough rain therefore stays warm; only hot and dry land goes over the line.
        if (temperature > 0.5f) temperature = 0.5f + (temperature - 0.5f) * clamp((-0.05f - humidity) * 4f, 0f, 1f);
        float continentalness;
        float erosion;
        float depth = c.depth[i];
        if (depth > 0f) {
            // Ocean below about 28 blocks of water is deep ocean (< -0.455).
            continentalness = -0.2f - 0.85f * Math.min(1f, depth / 80f);
            erosion = 0.2f;
        } else {
            float coast = c.coastDist[i];
            continentalness = clamp(-0.17f + 0.07f * Math.min(1f, coast / 6f) + 0.25f * Math.min(1f, coast / 96f)
                    + 1.2f * c.h[i], -0.19f, 1f);
            erosion = clamp(0.6f - 4f * c.h[i] - c.broadSlope[i] / 60f, -1f, 1f);
        }
        // Weirdness: vanilla's peaks-and-valleys value PV = 1 - |3|W| - 2|. Ridges and high ground ask for high PV
        // (peaks), hollows for low but never the river slice (|W| < 0.05), which would put river biomes off rivers.
        float relief = clamp(c.broadRelief[i] / 18f, -1f, 1f);
        float pv = clamp(0.35f + 0.65f * relief, -0.2f, 1f);
        float a = Math.min(1f, (3f - pv) / 3f);
        float weirdness = c.variant[i] >= 0.5f ? a : -a;
        return Climate.target(temperature, humidity, continentalness, erosion, 0f, weirdness);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
