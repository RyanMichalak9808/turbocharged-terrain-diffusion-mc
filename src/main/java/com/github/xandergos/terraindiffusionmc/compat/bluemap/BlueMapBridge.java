package com.github.xandergos.terraindiffusionmc.compat.bluemap;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Notes TTD structures as their chunks load and, when BlueMap is installed, shows them as markers.
 * Only structures in generated chunks are listed, so the map gives away nothing that isn't on it.
 */
public final class BlueMapBridge {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-BlueMap");
    private static boolean installed;

    private BlueMapBridge() {
    }

    public static void init() {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            if (level.dimension().equals(Level.OVERWORLD)) note(level, chunk);
        });
        if (!FabricLoader.getInstance().isModLoaded("bluemap")) return;
        installed = true;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> guarded(() -> BlueMapMarkers.bind(server)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> guarded(BlueMapMarkers::unbind));
    }

    private static void note(ServerLevel level, LevelChunk chunk) {
        if (chunk.getAllStarts().isEmpty()) return;
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        chunk.getAllStarts().forEach((structure, start) -> {
            if (!(start instanceof StructureStart s) || !s.isValid()) return;
            Identifier id = registry.getKey(structure);
            if (id == null || !id.getNamespace().equals(TerrainDiffusionMc.MOD_ID)) return;
            if (id.getPath().equals("underkingdom_grounds")) return;  // tiles of a kingdom that already has its marker
            BoundingBox box = s.getBoundingBox();
            BuiltStructures.Site site = new BuiltStructures.Site(id.getPath(),
                    (box.minX() + box.maxX()) / 2, (box.minY() + box.maxY()) / 2, (box.minZ() + box.maxZ()) / 2);
            if (level.getDataStorage().computeIfAbsent(BuiltStructures.TYPE).add(site) && installed) {
                guarded(() -> BlueMapMarkers.show(site));
            }
        });
    }

    /** BlueMap's API may change or fail; that must never reach the server. */
    private static void guarded(Runnable work) {
        try {
            work.run();
        } catch (Throwable t) {
            LOG.warn("BlueMap markers are off: {}", t.toString());
            installed = false;
        }
    }
}
