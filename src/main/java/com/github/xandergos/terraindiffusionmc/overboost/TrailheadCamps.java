package com.github.xandergos.terraindiffusionmc.overboost;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Soft hook for td-vanilla-structures: asks Vast Structures to place its explorer camp where a fortress trail
 * starts. Found by reflection, so TTD runs the same without it.
 *
 * <p>It adds no planning work: it runs from {@link TrailStamper} in the chunk that holds the trail's last sample,
 * which already needed the (cached) trail. The camp spot is chosen by the trail alone, so it does not depend on
 * which chunk loads first.</p>
 */
final class TrailheadCamps {
    private static final Logger LOG = LoggerFactory.getLogger(TrailheadCamps.class);
    private static final MethodHandle HOOK = find();

    private TrailheadCamps() {
    }

    private static MethodHandle find() {
        try {
            Class<?> c = Class.forName("io.github.tdvaststructures.world.ExplorerCampFeature");
            return MethodHandles.publicLookup().findStatic(c, "placeAtTrailhead", MethodType.methodType(boolean.class,
                    WorldGenLevel.class, RandomSource.class, int.class, int.class, float.class, float.class));
        } catch (Throwable t) {
            return null;
        }
    }

    static void place(WorldGenLevel level, ChunkPos cp, Trail trail) {
        if (HOOK == null || !TerrainDiffusionConfig.overboostTrailheadCamps()) return;
        int n = trail.length();
        if (n < 8) return;
        int hx = (int) Math.floor(trail.x[n - 1]), hz = (int) Math.floor(trail.z[n - 1]);
        if (hx >> 4 != cp.x() || hz >> 4 != cp.z()) return;
        // Heading of the last stretch (toward the trailhead), so the camp sits just past the trail's end.
        float dx = trail.x[n - 1] - trail.x[n - 8], dz = trail.z[n - 1] - trail.z[n - 8];
        float len = (float) Math.hypot(dx, dz);
        if (len < 0.01f) { dx = 1; dz = 0; } else { dx /= len; dz /= len; }
        RandomSource random = RandomSource.create(level.getSeed() ^ (hx * 341873128712L) ^ (hz * 132897987541L) ^ 0x7C4A9E1L);
        try {
            boolean ok = (boolean) HOOK.invokeExact(level, random, hx, hz, dx, dz);
            if (!ok) LOG.debug("No flat spot for a trailhead camp near {},{}", hx, hz);
        } catch (Throwable t) {
            LOG.warn("Trailhead camp hook failed at {},{}: {}", hx, hz, t.toString());
        }
    }
}
