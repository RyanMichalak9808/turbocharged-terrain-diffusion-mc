package com.github.xandergos.terraindiffusionmc.telemetry;

import com.github.xandergos.terraindiffusionmc.config.ConfigService;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * Warns when the memory limit (-Xmx) is low for the world's scale, before the player starts a long
 * pre-generation run: in the log when the world opens, and in chat to whoever can change settings.
 *
 * <p>A higher scale makes the world taller, and a loaded chunk costs memory for every 16 blocks of
 * height, so the same limit that is comfortable at scale 2 can run out at scale 6. The recommendation is what the game uses besides
 * chunks plus {@link #CHUNKS_HELD} finished chunks, with room left for garbage collection.</p>
 */
public final class MemoryAdvisor {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Telemetry");

    /**
     * Heap that is still in use after garbage collection per finished chunk: about 500 KB in an 880 block tall
     * world (scale 2) and 700 KB in a 2496 block tall one (scale 6), measured from heap histograms of a
     * test server holding 300 to 400 finished chunks.
     */
    private static final int CHUNK_BASE_KB = 400;
    private static final int BLOCKS_OF_HEIGHT_PER_KB = 8;
    /**
     * Estimates, not measurements: finished chunks held at once while a GPU pre-generates faster than chunks are
     * saved and unloaded, what the server and the game client use besides chunks, and the share of the heap that
     * may be in use before garbage collection starts to slow the game down.
     */
    private static final int CHUNKS_HELD = 4000;
    private static final int SERVER_MB = 512, CLIENT_MB = 2048;
    private static final double USABLE_SHARE = 0.7;

    private MemoryAdvisor() {
    }

    /** Recommended memory limit in GB for a world this tall. */
    static int recommendedGb(int worldHeight, boolean singlePlayer) {
        double chunksMb = CHUNKS_HELD * (CHUNK_BASE_KB + (double) worldHeight / BLOCKS_OF_HEIGHT_PER_KB) / 1024;
        double usedMb = SERVER_MB + (singlePlayer ? CLIENT_MB : 0) + chunksMb;
        return (int) Math.round(usedMb / USABLE_SHARE / 1024);
    }

    private static int limitMb() {
        return (int) Math.min(Integer.MAX_VALUE, Runtime.getRuntime().maxMemory() >> 20);
    }

    private static int recommendedGb(MinecraftServer server) {
        return recommendedGb(server.overworld().getHeight(), !server.isDedicatedServer());
    }

    /** The JVM reports slightly less than -Xmx with some collectors, hence the 5% margin. */
    private static boolean isLow(MinecraftServer server) {
        return isTerrainDiffusionWorld(server) && limitMb() < recommendedGb(server) * 1024 * 0.95;
    }

    private static boolean isTerrainDiffusionWorld(MinecraftServer server) {
        return server.overworld().getChunkSource().getGenerator().getBiomeSource() instanceof TerrainDiffusionBiomeSource;
    }

    private static String message(MinecraftServer server) {
        int gb = recommendedGb(server);
        return "Low memory: Minecraft may use " + gb(limitMb()) + " GB, but " + gb + " GB is recommended for world scale "
                + WorldScaleManager.getCurrentScale() + ". Pre-generating a large area (Chunky) can slow to a crawl or crash. "
                + "Raise the maximum memory in your launcher to " + gb + " GB (-Xmx" + gb + "G), or use a lower world scale.";
    }

    private static String gb(int mb) {
        return mb % 1024 == 0 ? String.valueOf(mb / 1024) : String.format(Locale.ROOT, "%.1f", mb / 1024.0);
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (isLow(server)) LOG.warn(message(server));
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (TerrainDiffusionConfig.lowMemoryWarning() && ConfigService.canEdit(server, handler.player) && isLow(server)) {
                handler.player.sendSystemMessage(Component.literal("[Terrain Diffusion] " + message(server))
                        .withStyle(ChatFormatting.GOLD));
            }
        });
    }
}
