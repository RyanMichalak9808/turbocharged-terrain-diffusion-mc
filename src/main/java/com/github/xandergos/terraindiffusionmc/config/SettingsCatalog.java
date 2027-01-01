package com.github.xandergos.terraindiffusionmc.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Every user-facing setting in {@code terrain-diffusion-mc.properties}, with its type, allowed range,
 * category and when a change takes effect. The in-game settings screen, the {@code /td-config}
 * chat menu and the presets all read this one list, so a new key only has to be added here (and
 * to the bundled properties file) to show up everywhere.
 */
public final class SettingsCatalog {

    public enum Type { BOOL, INT, DOUBLE, CHOICE }

    /** When a saved change reaches the running game. */
    public enum Applies {
        /** Applied as soon as it is saved (settings re-read and Turbine sessions rebuilt). */
        NOW("applies now"),
        /** Applied at once, but only chunks generated from now on look different. */
        NEW_CHUNKS("new chunks only"),
        /** Saved to the file; the running game keeps the old value until it restarts. */
        RESTART("needs restart"),
        /** Only read when a world is created; existing worlds keep the value they were made with. */
        NEW_WORLDS("new worlds only");

        public final String label;

        Applies(String label) {
            this.label = label;
        }
    }

    public record Category(String id, String title) {
    }

    public record Setting(String key, Category category, String label, Type type, Applies applies,
                          double min, double max, List<String> choices, String help) {

        /** Returns the normalized value, or null when {@code raw} is not valid for this setting. */
        public String normalize(String raw) {
            if (raw == null) return null;
            String v = raw.trim();
            switch (type) {
                case BOOL -> {
                    String l = v.toLowerCase(Locale.ROOT);
                    if (l.equals("true") || l.equals("on") || l.equals("yes")) return "true";
                    if (l.equals("false") || l.equals("off") || l.equals("no")) return "false";
                    return null;
                }
                case INT -> {
                    try {
                        long n = Long.parseLong(v);
                        if (n < min || n > max) return null;
                        return Long.toString(n);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                }
                case DOUBLE -> {
                    try {
                        double d = Double.parseDouble(v);
                        if (!Double.isFinite(d) || d < min || d > max) return null;
                        return Double.toString(d);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                }
                case CHOICE -> {
                    for (String c : choices) {
                        if (c.equalsIgnoreCase(v)) return c;
                    }
                    return null;
                }
            }
            return null;
        }

        /** Human-readable range or choice list, for tooltips and error messages. */
        public String rangeText() {
            return switch (type) {
                case BOOL -> "true or false";
                case INT -> (long) min + " to " + (long) max;
                case DOUBLE -> trim(min) + " to " + trim(max);
                case CHOICE -> String.join(", ", choices);
            };
        }

        private static String trim(double d) {
            return d == Math.rint(d) ? Long.toString((long) d) : Double.toString(d);
        }
    }

    public static final Category PERFORMANCE = new Category("performance", "GPU & Performance");
    public static final Category TURBINE = new Category("turbine", "Turbine (caves engine)");
    public static final Category CAVES = new Category("caves", "Caves, Underlands & Ores");
    public static final Category WORLD = new Category("world", "Biomes & Spawn");
    public static final Category OVERBOOST = new Category("overboost", "Overboost Structures");
    public static final Category OCEANS = new Category("oceans", "Oceans & Harbors");
    public static final Category LOD = new Category("lod", "Distant Horizons, Voxy & BlueMap");
    public static final Category TRAVEL = new Category("travel", "Travel");
    public static final Category TELEMETRY = new Category("telemetry", "Logging & Tools");

    public static final List<Category> CATEGORIES = List.of(PERFORMANCE, TURBINE, CAVES, WORLD, OVERBOOST, OCEANS, LOD, TRAVEL, TELEMETRY);

    private static final Map<String, Setting> BY_KEY = new LinkedHashMap<>();

    static {
        // GPU & Performance
        choice("inference.device", PERFORMANCE, "Inference device", Applies.RESTART, List.of("gpu", "auto", "cpu"),
                "Where the terrain model runs. auto tries the GPU first, then falls back to the CPU. Ignored by the CPU build.");
        bool("inference.offload_models", PERFORMANCE, "Offload models from VRAM", Applies.RESTART,
                "On: only one terrain model sits in VRAM at a time (1.5-2 GB peak) but each stage switch reloads a session. Off: faster, needs about 2.5 GB free VRAM. Off is best on 6 GB+ cards.");
        choice("tile_size", PERFORMANCE, "Region tile size", Applies.RESTART, List.of("128", "256", "512", "1024"),
                "Blocks per generated region side. Bigger = more chunks per second in bulk, more memory and slower first chunks.");
        intSetting("worldgen.worker_threads", PERFORMANCE, "Biome classifier threads", Applies.RESTART, 0, 64,
                "CPU threads for the biome classifier. 0 = all logical CPUs except one.");
        intSetting("inference.gpu_concurrency", PERFORMANCE, "GPU runs at once", Applies.NOW, 0, 8,
                "Terrain model and Turbine runs allowed at the same time. 1 leaves room for shaders and LOD mods, 2 suits headless pre-generation, 0 = no limit.");
        intSetting("inference.diffusion.vram_limit_mb", PERFORMANCE, "Terrain model VRAM (MB)", Applies.NOW, 256, 16384,
                "VRAM reserved for the terrain model inside the ceiling below (reserved, not enforced).");
        intSetting("inference.turbine.vram_limit_mb", PERFORMANCE, "Turbine/Overboost VRAM (MB)", Applies.NOW, 128, 8192,
                "Hard VRAM cap for Turbine and Overboost sessions.");
        intSetting("inference.total_vram_ceiling_mb", PERFORMANCE, "Total VRAM ceiling (MB)", Applies.NOW, 0, 32768,
                "If the two limits above add up to more than this, both are scaled down to fit. 0 = no ceiling.");
        choice("inference.cuda.arena_extend_strategy", PERFORMANCE, "CUDA arena growth", Applies.NOW, List.of("kSameAsRequested", "kNextPowerOfTwo"),
                "kSameAsRequested keeps the smallest VRAM footprint.");
        choice("inference.cuda.cudnn_algo_search", PERFORMANCE, "cuDNN algorithm search", Applies.NOW, List.of("HEURISTIC", "DEFAULT", "EXHAUSTIVE"),
                "HEURISTIC starts fastest. EXHAUSTIVE benchmarks kernels on first use.");
        bool("inference.cuda.enable_cuda_graph", PERFORMANCE, "Try CUDA graphs", Applies.NOW,
                "ONNX Runtime 1.18's Java API cannot keep inputs on the GPU, so this falls back to normal launches. Leave off.");
        intSetting("twinscroll.device_id", PERFORMANCE, "GPU device index", Applies.RESTART, 0, 16,
                "Which GPU TTD's own models use, if you have more than one.");
        bool("validate_model", PERFORMANCE, "Verify model files", Applies.RESTART,
                "Check SHA-256 of downloaded model files at startup. Turn off only for custom models.");

        // Turbine
        choice("twinscroll.turbine.v3_kernel", TURBINE, "Turbine v3 kernel", Applies.NOW, List.of("auto", "gpu", "onnx-cpu", "java"),
                "Where the per-block step runs. All give identical worlds.");
        intSetting("twinscroll.turbine.v3_batch", TURBINE, "Turbine v3 chunks per batch", Applies.NOW, 1, 32,
                "4 for normal play, 8-16 for pre-generation.");
        intSetting("twinscroll.turbine.v3_window_us", TURBINE, "Turbine v3 batch wait (us)", Applies.NOW, 0, 20000,
                "How long the dispatcher waits to fill a batch.");
        choice("twinscroll.turbine.backend", TURBINE, "Turbine v3 cave field backend", Applies.NOW, List.of("auto", "gpu", "onnx-cpu", "java"),
                "Where the cave and ore field runs. All give identical worlds.");
        intSetting("twinscroll.turbine.gpu_batch", TURBINE, "Turbine v3 cave field max batch (points)", Applies.NOW, 4096, 262144,
                "32768 covers roughly 4-8 chunks.");
        intSetting("twinscroll.turbine.batch_window_us", TURBINE, "Turbine v3 cave field batch wait (us)", Applies.NOW, 0, 20000,
                "How long the dispatcher collects chunks from several worldgen threads.");
        intSetting("twinscroll.turbine.gpu_min_points", TURBINE, "Turbine v3 cave field GPU minimum", Applies.NOW, 0, 262144,
                "Requests smaller than this run in Java (single columns, structure probes).");

        // Caves, underlands, ores
        bool("caves.noise_caves", CAVES, "Underlands caves", Applies.NEW_CHUNKS,
                "The layered cave field and the underlands. Off = no noise caves at all.");
        doubleSetting("caves.entrances", CAVES, "Surface cave entrances", Applies.NEW_CHUNKS, 0, 2.5,
                "Tunnels and sinkholes into the first cave tier. 0.1 = default, 1 = ten times as many, 0 = off.");
        doubleSetting("caves.mountain_rooms", CAVES, "Mountain cave rooms", Applies.NEW_CHUNKS, 0, 1.25,
                "Crystal caverns, waterfall lakes and magma caves inside mountains. 1 = default, 0 = none.");
        doubleSetting("caves.small_finds", CAVES, "Small cave finds", Applies.NEW_CHUNKS, 0, 10,
                "Old mining camps, fossils and lost explorers on cave floors inside mountains. 1 = default, 0 = none.");
        bool("caves.vanilla_carvers", CAVES, "Vanilla carvers", Applies.NEW_CHUNKS,
                "Old worm caves plus other mods' carvers (never canyons). The next three only matter when on.");
        bool("caves.lift_carvers", CAVES, "Lift carvers into mountains", Applies.NEW_CHUNKS,
                "Move carver altitudes up into the taller world.");
        bool("caves.density_compensation", CAVES, "Carver density compensation", Applies.NEW_CHUNKS,
                "Raise lifted carvers' spawn chance so caves stay as common.");
        bool("caves.reach_summits", CAVES, "Carvers reach summits", Applies.NEW_CHUNKS,
                "Carver bands above sea level run to the top of the world.");
        bool("underlands.abyssal_vaults", CAVES, "Abyssal Vaults", Applies.NEW_CHUNKS,
                "Modular vaults on underlands cavern floors, assembled from 32 underground rooms.");
        doubleSetting("underlands.abyssal_vault_rate", CAVES, "Abyssal Vault rate", Applies.NEW_CHUNKS, 0, 20,
                "0.07 = default (about one try per 800 underlands chunks), 1 = one per 56. 0 = none.");
        bool("ores.motherlodes", CAVES, "Ore motherlodes", Applies.NEW_CHUNKS,
                "Rare 40-80 block deposits tied to the terrain above. Diamonds and emeralds come in a few small clusters per deposit.");
        choice("ores.vanilla_blobs", CAVES, "Vanilla ore blobs", Applies.NEW_CHUNKS, List.of("keep", "reduced", "off"),
                "reduced keeps one in four (diamonds one in eight).");

        bool("strata.upper_shelf", CAVES, "Upper crust shelf", Applies.NEW_CHUNKS,
                "No caves from sea level - 16 down to the underlands ceiling: solid stone and deepslate for "
                        + "branch mining. Entrances and shaft towers still cut through.");
        bool("strata.mid_shelf", CAVES, "Mid-crust shelf", Applies.NEW_CHUNKS,
                "A solid slab dividing the upper and deep underlands (u 0.42-0.56). Only where the underlands "
                        + "are 140+ blocks tall (scale 3 and up).");
        bool("strata.overhangs", CAVES, "Cavern overhangs and grottos", Applies.NEW_CHUNKS,
                "Rock ledges, recesses and lookout grottos on cavern walls at u 0.18-0.34 and 0.66-0.82.");
        bool("strata.alpine_ores", CAVES, "Alpine core ores", Applies.NEW_CHUNKS,
                "Iron, copper, emerald and deep-core gold seams inside thick peaks (h above 0.30, 18+ blocks of rock around).");
        doubleSetting("strata.scaffolding", CAVES, "Cliff scaffolding", Applies.NEW_CHUNKS, 0, 5,
                "Scaffolding towers, catwalks and winch cranes pinned to tall cavern cliffs. 1 = default, 0 = none.");
        bool("shafts.towers", OVERBOOST, "Mineshaft towers", Applies.NEW_WORLDS,
                "Default for new worlds (each world remembers its own choice on Create World > Customize), with either cave style. 13x13 shaft towers from a surface headframe down to the deep underlands floor: wrap-around "
                        + "stairway, static chain hoists, station decks and a switchback rail incline. /locate structure "
                        + "terrain-diffusion-mc:mineshaft_tower finds one.");
        doubleSetting("shafts.tower_rate", OVERBOOST, "Mineshaft tower rate", Applies.NEW_CHUNKS, 0, 1,
                "Chance that each tower candidate chunk (one per 44x44 chunks) holds a tower. 0.25 = default (4x rarer than "
                        + "before 3.16.4), 1 = every candidate, 0 = none.");
        bool("shafts.guards", OVERBOOST, "Shaft tower guards", Applies.NOW,
                "3-5 guards spawn once on each landing the first time a player reaches it. Clearing them unlocks the landing.");
        bool("shafts.hoist_bells", OVERBOOST, "Hoist Bell travel", Applies.NOW,
                "Right-click a landing's bell to ride down to the next cleared landing, sneak + right-click to ride up.");

        // Oceans & harbors (3.12.0)
        bool("oceans.geography", OCEANS, "Ocean geography (new worlds)", Applies.NEW_WORLDS,
                "Shelves and drop-offs, trenches, ridges, seamounts, atolls, sea stacks, barrier islands and salt marshes. "
                        + "Changes the sea floor, so existing worlds keep theirs; an operator can switch one with /td-ocean geography on|off.");
        bool("oceans.shelves", OCEANS, "Shelves and drop-offs", Applies.NEW_CHUNKS,
                "Shallow sunlit shelves (y 48-60) that end at a sheer drop into deep water.");
        bool("oceans.trenches", OCEANS, "Abyssal trenches", Applies.NEW_CHUNKS,
                "Rare rifts in deep basins, down to y -45 (higher on scale 1), with magma vents and basalt pillars.");
        bool("oceans.ridges", OCEANS, "Mid-ocean ridges", Applies.NEW_CHUNKS, "Long raised ridges with a rift valley along deep basins.");
        bool("oceans.seamounts", OCEANS, "Seamount chains", Applies.NEW_CHUNKS,
                "Chains of drowned volcanoes rising to 3-11 blocks under the surface, never breaking it.");
        bool("oceans.atolls", OCEANS, "Atolls", Applies.NEW_CHUNKS,
                "Warm water: a reef rim at sea level round a calm lagoon, with one channel to the open sea.");
        bool("oceans.fjords", OCEANS, "Fjords (drowned valleys)", Applies.NEW_CHUNKS,
                "Cold coasts get steep-walled valleys carved 34-50 blocks below sea level. They always start at the sea, get shallower inland and end in a valley head.");
        bool("oceans.sea_stacks", OCEANS, "Sea stack archipelagos", Applies.NEW_CHUNKS,
                "Clusters of narrow rock pillars in shallow water, some with sea arches and tidal caves.");
        bool("oceans.barrier_islands", OCEANS, "Barrier islands", Applies.NEW_CHUNKS,
                "Long sandy dunes along wide shelves with tidal inlets, enclosing calm sounds.");
        bool("oceans.marshes", OCEANS, "Salt marshes", Applies.NEW_CHUNKS,
                "Flat, wet, temperate coasts become mudflats cut by braided channels, with seagrass tussocks and driftwood.");
        bool("oceans.kelp_gyres", OCEANS, "Kelp gyres", Applies.NEW_CHUNKS,
                "Dense kelp forests to the surface with floating mats of lily pads, moss and driftwood.");
        bool("oceans.volcanic_coasts", OCEANS, "Volcanic coasts", Applies.NEW_CHUNKS,
                "Black sand beaches of basalt, blackstone and tuff with magma cracks, and pillow lava on the sea floor.");
        bool("oceans.decoration", OCEANS, "Ocean decoration", Applies.NEW_CHUNKS,
                "Master switch for the decoration pass below (materials, plants, vents, icebergs, sea caves).");
        bool("oceans.vents", OCEANS, "Hydrothermal vents and brine pools", Applies.NEW_CHUNKS,
                "Basalt chimneys, magma, bubble columns and glow lichen on deep floors, with a few ores.");
        bool("oceans.abyssal_glow", OCEANS, "Bioluminescent abyss", Applies.NEW_CHUNKS,
                "Sea pickles, glow lichen, sculk veins and glowing stalks on flat floors below y 20.");
        bool("oceans.icebergs", OCEANS, "Icebergs and pack ice", Applies.NEW_CHUNKS,
                "Cold seas: tiered packed and blue ice bergs with keels 30+ blocks deep, and pressure ridges.");
        bool("oceans.sea_caves", OCEANS, "Sea caves and blowholes", Applies.NEW_CHUNKS,
                "Wave-level caves in coastal cliffs with air pockets and dripstone, some with a blowhole to the top.");
        bool("oceans.coral_walls", OCEANS, "Coral canyon walls", Applies.NEW_CHUNKS,
                "Warm water: coral fans and sea pickles down drop-offs and trench walls.");
        bool("oceans.fjord_cliffs", OCEANS, "Fjord cliffs", Applies.NEW_CHUNKS,
                "Where steep slopes meet the sea, sand and gravel give way to diorite and andesite cliffs.");
        bool("oceans.fleet_graveyards", OCEANS, "Fleet graveyards", Applies.NEW_CHUNKS,
                "3-5 wrecks tangled together on a shallow sandbar. /locate structure terrain-diffusion-mc:fleet_graveyard finds one.");
        bool("kingdoms.enabled", CAVES, "Underkingdoms", Applies.NEW_CHUNKS,
                "A walled city with a hanging palace, causeways, canals and cliff galleries inside the biggest underlands caverns. "
                        + "/locate structure terrain-diffusion-mc:underkingdom finds one.");
        bool("kingdoms.grounds", CAVES, "Great Kingdom grounds", Applies.NEW_CHUNKS,
                "The land around each Underkingdom: a giant outer wall with a great gate and watchtowers, an avenue of kings, a military base, "
                        + "villages, a quarry and hanging towers, with the great forge and a dungeon below the city.");
        bool("kingdoms.titles", CAVES, "Underkingdom titles", Applies.NOW,
                "Players who have seen enough of an Underkingdom carry a title in front of their name (Guest, Citizen, Knight, Heir). Players who are already in a scoreboard team keep it.");
        intSetting("kingdoms.royal_claims", CAVES, "Royal suits per player", Applies.NOW, 0, 8,
                "How many of the eight royal suits, each with its weapon, one player may claim in each Underkingdom. 0 keeps them all in the vault.");
        intSetting("kingdoms.min_distance", CAVES, "Underkingdom distance from spawn", Applies.NEW_CHUNKS, 0, 100000,
                "No Underkingdom within this many blocks of 0,0, so a new world loads as quickly as before.");
        bool("kingdoms.guards", CAVES, "Underkingdom guards", Applies.NOW,
                "Gate wardens, wall archers, soldiers and patrols that leave visitors alone until somebody hits one of them, robs a chest in front of them or enters the vault. The Fallen King waits in the royal tombs.");
        bool("kingdoms.kings_curse", CAVES, "The King's Curse", Applies.NOW,
                "When the Fallen King is nearly dead he curses whoever hurt him most, and only another player can land the final hit. Always off in single player without guests.");
        bool("ironspire.enabled", OCEANS, "Ironspire", Applies.NEW_CHUNKS,
                "A black tower in a round wall on level ground near mountains, with forges below it, an army to beat and a sorcerer at the top. About one every 5,000 blocks. "
                        + "/locate structure terrain-diffusion-mc:ironspire finds one.");
        intSetting("ironspire.min_distance", OCEANS, "Ironspire distance from spawn", Applies.NEW_CHUNKS, 0, 100000,
                "No Ironspire within this many blocks of 0,0.");
        bool("passes.enabled", OCEANS, "Mountain pass gatehouses", Applies.NEW_CHUNKS,
                "A fortified gate with two towers and a curtain wall across mountain saddles, found with /locate structure terrain-diffusion-mc:pass_gatehouse.");
        intSetting("passes.min_distance", OCEANS, "Gatehouse distance from spawn", Applies.NEW_CHUNKS, 0, 100000,
                "No gatehouse within this many blocks of 0,0, so a new world loads as quickly as before.");
        bool("harbors.enabled", OCEANS, "Fortified harbors", Applies.NEW_CHUNKS, "Master switch for the two harbor structures below.");
        bool("harbors.bastion", OCEANS, "Bastion Harbors", Applies.NEW_CHUNKS,
                "Walled port towns round a natural cove: seawall, breakwaters, quays, piers, a lighthouse and a hillside town. "
                        + "/locate structure terrain-diffusion-mc:bastion_harbor finds one.");
        bool("harbors.citadel", OCEANS, "Sea-Gate Citadels", Applies.NEW_CHUNKS,
                "Military harbors on rocky headlands: curtain wall, chain-gate bastions, drydocks and a beacon brazier. "
                        + "/locate structure terrain-diffusion-mc:sea_gate_citadel finds one.");
        intSetting("harbors.min_distance", OCEANS, "Harbor distance from spawn", Applies.NEW_CHUNKS, 0, 100000,
                "No harbor within this many blocks of 0,0, so a new world loads as quickly as before.");

        // Biomes & spawn
        bool("worldgen.provinces", WORLD, "Provinces", Applies.NEW_CHUNKS,
                "Three large regions (Wildwood, Heartland, Highlands) with their own climate and favourite biomes.");
        bool("worldgen.biome_classifier_v2", WORLD, "Biome Classifier V2", Applies.NEW_WORLDS,
                "62 ecological and geological zones (reefs, trenches, sea cliffs, salt pans, cloud forests, arêtes ...) on vanilla base biomes, "
                        + "with strata, talus and surface scatter. Existing worlds keep their own setting (older ones are off).");
        bool("biomes.mod_layout", WORLD, "Biome mods' own layout", Applies.NEW_WORLDS,
                "New worlds: Terralith / Biomes O' Plenty place all biomes themselves, replacing the Biome Classifier. Off = TTD zones with mod biomes blended in.");
        bool("biomes.modded", WORLD, "Biome mod variants", Applies.RESTART,
                "With Terralith or Biomes O' Plenty installed, matching V2 zones also grow those mods' biomes. No effect without them.");
        doubleSetting("biomes.modded_share", WORLD, "Biome mod variant share", Applies.RESTART, 0, 1,
                "Share of each matching zone given to modded biomes. 0.5 = default, 0 = none, 1 = all.");
        intSetting("structures.modded_max_slope", WORLD, "Modded structures: steepest ground", Applies.NEW_CHUNKS, 0, 512,
                "Villages, towers and other surface structures of other mods are skipped where the ground around them rises or "
                        + "falls more than this many blocks. 40 = default, 0 = no limit.");
        doubleSetting("structures.modded_share", WORLD, "Modded structures: share", Applies.NEW_CHUNKS, 0, 1,
                "Share of other mods' structures to keep. 1 = as often as those mods want, 0.5 = half as many, 0 = none.");
        bool("terrain.high_canyons", WORLD, "Mountain and plateau canyons", Applies.NEW_CHUNKS,
                "Deep dry canyons where rivers would drop off mountains and high plateaus (land above about 900 m). They follow the slope of the land.");
        bool("erosion.enabled", WORLD, "3D mountain erosion", Applies.NEW_WORLDS,
                "Overhangs, couloirs, arches, honeycomb weathering and karst dolines on steep mountains. Flat chunks skip it. "
                        + "Only in worlds that use Biome Classifier V2. Each world remembers its own choice "
                        + "(Create World > Customize); this is the default for new worlds on a server.");
        bool("caves.mining_strata", CAVES, "Mining-strata caves", Applies.NEW_WORLDS,
                "On: the strip-mining friendly cave layout (crust shelves, ravines, alpine ores, cliff scaffolding, mineshaft towers). "
                        + "Off: the classic caverns from before 3.10.0. Each world remembers its own choice "
                        + "(Create World > Customize); this is the default for new worlds on a server.");
        doubleSetting("erosion.overhang_strength", WORLD, "Overhang strength", Applies.NEW_CHUNKS, 0, 2,
                "How deep soft rock bands erode under hard caprock (1 = default, 0 = none).");
        bool("erosion.arches", WORLD, "Natural arches", Applies.NEW_CHUNKS,
                "Punch windows and arches through thin rock fins on high ridges.");
        doubleSetting("erosion.couloirs", WORLD, "Couloirs", Applies.NEW_CHUNKS, 0, 2,
                "Depth of steep avalanche gullies on high mountain faces (1 = default, 0 = none).");
        doubleSetting("erosion.karst_dolines", WORLD, "Karst dolines", Applies.NEW_CHUNKS, 0, 2,
                "Share and size of collapse sinkholes on limestone plateaus (1 = default, 0 = none).");
        bool("worldgen.scale_aware_biomes", WORLD, "Scale-aware biomes", Applies.NEW_CHUNKS,
                "Biome patterns grow with the world scale.");
        bool("worldgen.compress_world", WORLD, "Compress world", Applies.NEW_WORLDS,
                "Squeezes the terrain sideways: mountains keep their height but get narrower and steeper, and "
                        + "everything is closer together. Singleplayer worlds set this on Create World > Customize; "
                        + "this is the default for worlds a server creates. Existing worlds keep their own setting.");
        doubleSetting("worldgen.world_compression", WORLD, "World compression factor", Applies.NEW_WORLDS, 0, 6,
                "How much narrower the terrain gets; slopes get this much steeper. Rounded to scale/N "
                        + "(scale 2: 2; scale 4: 1.33, 2, 4; scale 6: 1.2, 1.5, 2, 3, 6). 0 = recommended (about 1.5x; 2x at scale 2).");
        bool("worldgen.compress_biomes", WORLD, "Compress biomes", Applies.NEW_WORLDS,
                "Shrinks biome patches so more biomes fit in a small area. Mountains and slopes are unchanged. "
                        + "Singleplayer worlds set this on the Create World > Customize screen; this is the default "
                        + "for worlds a server creates. Existing worlds keep their own setting.");
        doubleSetting("worldgen.biome_scrunch", WORLD, "Biome scrunch factor", Applies.NEW_WORLDS, 0, 6,
                "How much smaller biomes get (1-6). 0 = recommended for the scale: 1->1.5, 2->3, 3->3.5, 4->4, 5->4.5, 6->5.");
        intSetting("spawn_search.initial_size", WORLD, "Spawn search start size", Applies.NOW, 4, 512,
                "Coarse pixels searched for land around (0,0) for a new world's spawn.");
        intSetting("spawn_search.max_size", WORLD, "Spawn search max size", Applies.NOW, 8, 2048,
                "Largest search area before giving up.");

        // Overboost
        bool("twinscroll.overboost.enabled", OVERBOOST, "Overboost mega-structures", Applies.NEW_CHUNKS,
                "Cliff fortresses, peak temples, valley bridges and underlands ruins.");
        choice("twinscroll.overboost.backend", OVERBOOST, "Overboost backend", Applies.NOW, List.of("auto", "gpu", "cpu"),
                "auto = GPU when available, else CPU (fast enough either way).");
        doubleSetting("twinscroll.overboost.underlands_share", OVERBOOST, "Underlands ruin share", Applies.NEW_CHUNKS, 0, 1,
                "Share of sites built as ruins in the cavern below. 0.02 = default (was 0.25); lowering it does not add surface buildings.");
        intSetting("twinscroll.overboost.min_modules", OVERBOOST, "Minimum modules", Applies.NEW_CHUNKS, 1, 200,
                "Smallest blueprint that gets built.");
        intSetting("twinscroll.overboost.bridge_min_depth", OVERBOOST, "Bridge valley depth", Applies.NEW_CHUNKS, 4, 256,
                "Valley depth (blocks) needed for a bridge.");
        intSetting("twinscroll.overboost.peak_min_prominence", OVERBOOST, "Temple peak prominence", Applies.NEW_CHUNKS, 4, 256,
                "Summit prominence (blocks) needed for a temple.");
        intSetting("twinscroll.overboost.cliff_min_step", OVERBOOST, "Fortress cliff step", Applies.NEW_CHUNKS, 2, 128,
                "Height change over 8 blocks needed for a cliff fortress.");
        bool("twinscroll.overboost.trails", OVERBOOST, "Switchback trails", Applies.NEW_CHUNKS,
                "A* dirt-path trails from the valley to each surface structure.");
        bool("twinscroll.overboost.trailhead_camps", OVERBOOST, "Trailhead explorer camps", Applies.NEW_CHUNKS,
                "Vast Structures places its explorer camp at the start of each fortress trail (needs td-vanilla-structures 1.1.0+).");
        intSetting("twinscroll.overboost.trail_min_radius", OVERBOOST, "Trailhead min distance", Applies.NEW_CHUNKS, 32, 1024,
                "Closest trailhead, in blocks from the structure.");
        intSetting("twinscroll.overboost.trail_max_radius", OVERBOOST, "Trailhead max distance", Applies.NEW_CHUNKS, 32, 1024,
                "Farthest trailhead, in blocks from the structure.");
        choice("twinscroll.overboost.trail_grid", OVERBOOST, "Trail grid (blocks)", Applies.NEW_CHUNKS, List.of("4", "2"),
                "A* grid spacing. 2 is finer and slower.");
        doubleSetting("twinscroll.overboost.trail_max_grade", OVERBOOST, "Trail max grade", Applies.NEW_CHUNKS, 0.1, 1.0,
                "Steepest rise/run a trail may take.");
        doubleSetting("twinscroll.overboost.trail_slope_penalty", OVERBOOST, "Trail slope penalty", Applies.NEW_CHUNKS, 0, 100,
                "Exponential cost near the grade ceiling.");
        doubleSetting("twinscroll.overboost.trail_turn_penalty", OVERBOOST, "Trail turn penalty", Applies.NEW_CHUNKS, 0, 100,
                "Cost of a 90 degree turn.");

        // LOD bridges
        bool("distant_horizons.enabled", LOD, "Distant Horizons bridge", Applies.RESTART,
                "Build DH LODs straight from the terrain model. Off = DH makes LODs its own way.");
        intSetting("distant_horizons.threads", LOD, "DH LOD threads", Applies.RESTART, 1, 32,
                "Background threads building DH LODs. Keep small so the GPU serves nearby chunks first.");
        bool("distant_horizons.include_underlands", LOD, "DH: include underlands", Applies.NOW,
                "Put coarse cavern air into DH LODs. Costs an extra cave pass per LOD.");
        bool("voxy.enabled", LOD, "Voxy bridge", Applies.RESTART,
                "Write far LODs into Voxy (single player or LAN host).");
        intSetting("voxy.threads", LOD, "Voxy LOD threads", Applies.RESTART, 1, 32,
                "Background threads building Voxy LODs.");
        intSetting("voxy.radius", LOD, "Voxy LOD radius (chunks)", Applies.NOW, 16, 1024,
                "How far out TTD fills Voxy LODs around each player.");

        bool("bluemap.markers", LOD, "BlueMap markers", Applies.RESTART,
                "With BlueMap installed, marks TTD's harbors, passes, fortresses, the Underkingdom and more on the web map once their chunks exist.");

        // Travel
        doubleSetting("travel.dirt_path_speed_boost", TRAVEL, "Dirt path speed boost", Applies.NOW, 0, 2,
                "Extra walking/riding speed on dirt paths. 0.3 = +30%, 0 = off.");
        doubleSetting("travel.minecart_max_speed", TRAVEL, "Minecart top speed", Applies.NOW, 1, 40,
                "Blocks per second on long straight track (vanilla 8).");

        // Telemetry & tools
        bool("telemetry.enabled", TELEMETRY, "Telemetry in latest.log", Applies.NOW,
                "Per-region timing and periodic summaries while terrain generates.");
        intSetting("telemetry.summary_seconds", TELEMETRY, "Summary every (seconds)", Applies.NOW, 10, 3600,
                "How often the summary is printed.");
        intSetting("telemetry.summary_tiles", TELEMETRY, "Summary every (tiles)", Applies.NOW, 10, 100000,
                "Or after this many generated tiles.");
        bool("telemetry.gpu_query", TELEMETRY, "Query nvidia-smi", Applies.NOW,
                "Add VRAM and GPU load to summaries on NVIDIA cards.");
        intSetting("telemetry.slow_chunk_ms", TELEMETRY, "Slow chunk warning (ms)", Applies.NOW, 0, 600000,
                "Warn when a chunk stage takes longer than this. 0 = off.");
        intSetting("telemetry.gc_pause_warn_ms", TELEMETRY, "GC pause warning (ms)", Applies.NOW, 0, 600000,
                "Warn on garbage-collection pauses longer than this. 0 = off.");
        bool("telemetry.low_memory_warning", TELEMETRY, "Low memory warning", Applies.NOW,
                "Tell you in chat when you join if Minecraft's memory limit is low for this world's scale.");
        bool("telemetry.log_structures", TELEMETRY, "Log each Abyssal Vault", Applies.NOW,
                "One log line per vault built.");
        intSetting("explorer.port", TELEMETRY, "Explorer web port", Applies.RESTART, 1024, 65535,
                "Port for the /td-explore map in your browser.");
    }

    private SettingsCatalog() {
    }

    private static void add(Setting s) {
        BY_KEY.put(s.key(), s);
    }

    private static void bool(String key, Category c, String label, Applies a, String help) {
        add(new Setting(key, c, label, Type.BOOL, a, 0, 1, List.of(), help));
    }

    private static void intSetting(String key, Category c, String label, Applies a, int min, int max, String help) {
        add(new Setting(key, c, label, Type.INT, a, min, max, List.of(), help));
    }

    private static void doubleSetting(String key, Category c, String label, Applies a, double min, double max, String help) {
        add(new Setting(key, c, label, Type.DOUBLE, a, min, max, List.of(), help));
    }

    private static void choice(String key, Category c, String label, Applies a, List<String> choices, String help) {
        add(new Setting(key, c, label, Type.CHOICE, a, 0, 0, List.copyOf(choices), help));
    }

    public static Setting get(String key) {
        return BY_KEY.get(key);
    }

    public static List<Setting> all() {
        return List.copyOf(BY_KEY.values());
    }

    public static List<Setting> in(Category category) {
        List<Setting> out = new ArrayList<>();
        for (Setting s : BY_KEY.values()) {
            if (s.category().equals(category)) out.add(s);
        }
        return out;
    }

    public static Category category(String id) {
        for (Category c : CATEGORIES) {
            if (c.id().equalsIgnoreCase(id)) return c;
        }
        return null;
    }

    /** Keys that only take effect after a restart; the running game keeps their startup values. */
    public static Set<String> restartKeys() {
        java.util.LinkedHashSet<String> keys = new java.util.LinkedHashSet<>();
        for (Setting s : BY_KEY.values()) {
            if (s.applies() == Applies.RESTART) keys.add(s.key());
        }
        return Collections.unmodifiableSet(keys);
    }
}
