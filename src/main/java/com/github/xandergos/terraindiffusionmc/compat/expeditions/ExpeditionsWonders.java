package com.github.xandergos.terraindiffusionmc.compat.expeditions;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.Map;

/**
 * Soft hook into Terrain Diffusion Expeditions (td-vanilla-structures) for the explorer's wonder layer.
 *
 * <p>TTD never links against Expeditions: the wonder sites are read by reflection from
 * {@code io.github.tdexpeditions.api.WonderSitesApi}, which returns plain Java lists and maps. With Expeditions absent
 * (or too old to have that class) {@link #available()} is false and nothing else here does anything.
 *
 * <p>Also holds the server's on/off switch for the layer ({@code /td-explore-bonus}). It is off at every server start,
 * so wonder locations are only ever shown after an operator turns the layer on.
 */
public final class ExpeditionsWonders {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Expeditions");
    public static final String MOD_ID = "td_expeditions";
    private static final String API_CLASS = "io.github.tdexpeditions.api.WonderSitesApi";

    private static volatile boolean probed;
    private static volatile MethodHandle snapshot;
    private static volatile String unavailableReason = "Expeditions is not installed";
    private static volatile boolean enabled;

    private ExpeditionsWonders() {
    }

    /** True when Expeditions is installed and has the wonder sites API this layer reads. */
    public static boolean available() {
        probe();
        return snapshot != null;
    }

    /** Why the layer can't work, for chat; only meaningful when {@link #available()} is false. */
    public static String unavailableReason() {
        probe();
        return unavailableReason;
    }

    public static boolean enabled() {
        return enabled && available();
    }

    public static void setEnabled(boolean on) {
        enabled = on && available();
    }

    /**
     * The wonders as Expeditions reports them (see its {@code WonderSitesApi#snapshot}); empty when unavailable or on
     * any error, so a broken or changed Expeditions can never take the explorer down.
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> snapshot(MinecraftServer server) {
        if (!available() || server == null) {
            return List.of();
        }
        try {
            Object result = snapshot.invoke(server);
            return result instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
        } catch (Throwable t) {
            LOG.warn("Reading wonder sites from Expeditions failed: {}", t.toString());
            return List.of();
        }
    }

    private static synchronized void probe() {
        if (probed) {
            return;
        }
        probed = true;
        if (!FabricLoader.getInstance().isModLoaded(MOD_ID)) {
            unavailableReason = "Terrain Diffusion Expeditions is not installed";
            return;
        }
        try {
            Class<?> api = Class.forName(API_CLASS, true, ExpeditionsWonders.class.getClassLoader());
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            int version = (int) lookup.findStatic(api, "apiVersion", MethodType.methodType(int.class)).invoke();
            if (version < 1) {
                unavailableReason = "this Expeditions version is too old for the wonder map (needs 1.4.2+)";
                return;
            }
            snapshot = lookup.findStatic(api, "snapshot", MethodType.methodType(List.class, MinecraftServer.class));
            LOG.info("Expeditions wonder sites API v{} found; /td-explore-bonus is available", version);
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            unavailableReason = "this Expeditions version is too old for the wonder map (needs 1.4.2+)";
        } catch (Throwable t) {
            unavailableReason = "Expeditions' wonder sites API could not be loaded (" + t + ")";
            LOG.warn("Expeditions wonder sites API could not be loaded", t);
        }
    }
}
