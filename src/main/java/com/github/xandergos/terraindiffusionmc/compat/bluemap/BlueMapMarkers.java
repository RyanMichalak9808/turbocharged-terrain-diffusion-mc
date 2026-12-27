package com.github.xandergos.terraindiffusionmc.compat.bluemap;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.BlueMapMap;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.markers.POIMarker;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** The part that talks to BlueMap's API; only loaded when BlueMap is installed. */
final class BlueMapMarkers {
    private static final String SURFACE = "ttd-structures", UNDERGROUND = "ttd-underground";

    private static final Map<String, String> NAMES = Map.of(
            "overboost_cliffside_fortress", "Cliffside Fortress",
            "overboost_mountain_temple", "Mountain Temple",
            "overboost_valley_bridge", "Valley Bridge",
            "overboost_underlands_ruin", "Underlands Ruin",
            "pass_gatehouse", "Mountain Pass Gatehouse");

    private static volatile MinecraftServer server;
    private static final Consumer<BlueMapAPI> ON_ENABLE = BlueMapMarkers::showAll;

    private BlueMapMarkers() {
    }

    static void bind(MinecraftServer s) {
        server = s;
        // Runs now if BlueMap is already up, and again after every /bluemap reload (which drops markers).
        BlueMapAPI.onEnable(ON_ENABLE);
    }

    static void unbind() {
        BlueMapAPI.unregisterListener(ON_ENABLE);
        server = null;
    }

    private static void showAll(BlueMapAPI api) {
        MinecraftServer s = server;
        if (s == null || !TerrainDiffusionConfig.blueMapMarkers()) return;
        ServerLevel level = s.overworld();
        // BlueMap calls this from its own thread; the saved data belongs to the server thread.
        s.execute(() -> {
            List<BuiltStructures.Site> sites = level.getDataStorage().computeIfAbsent(BuiltStructures.TYPE).all();
            for (BuiltStructures.Site site : sites) add(api, level, site);
        });
    }

    static void show(BuiltStructures.Site site) {
        MinecraftServer s = server;
        if (s == null || !TerrainDiffusionConfig.blueMapMarkers()) return;
        BlueMapAPI.getInstance().ifPresent(api -> add(api, s.overworld(), site));
    }

    private static void add(BlueMapAPI api, ServerLevel level, BuiltStructures.Site site) {
        boolean deep = site.id().equals("underkingdom") || site.id().equals("overboost_underlands_ruin");
        api.getWorld(level).ifPresent(world -> {
            for (BlueMapMap map : world.getMaps()) {
                MarkerSet set = map.getMarkerSets().computeIfAbsent(deep ? UNDERGROUND : SURFACE, k -> MarkerSet.builder()
                        .label(deep ? "Underground structures" : "Terrain Diffusion structures")
                        .toggleable(true).defaultHidden(false).build());
                set.getMarkers().put(site.key(), POIMarker.builder()
                        .label(name(site.id())).position(site.x() + 0.5, site.y(), site.z() + 0.5).build());
            }
        });
    }

    /** {@code bastion_harbor} -> "Bastion Harbor". */
    private static String name(String id) {
        String known = NAMES.get(id);
        if (known != null) return known;
        StringBuilder b = new StringBuilder();
        for (String word : id.split("_")) {
            if (!b.isEmpty()) b.append(' ');
            b.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return b.toString();
    }
}
