package com.github.xandergos.terraindiffusionmc.compat.structures;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.underkingdom.KSites;
import com.github.xandergos.terraindiffusionmc.world.ScaledAltitude;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Placement rules for other mods' structures on TTD terrain (Towns and Towers, ChoiceTheorem's
 * Overhauled Village, Structory, Repurposed Structures and the like).
 *
 * <p>Those mods pick places by biome and assume vanilla's gentle ground. TTD has the same biomes on real
 * mountainsides, where a village ends up on stilts or cut into the slope. A surface structure from
 * another mod is therefore skipped where the ground around its start is too steep. The rule sits in the
 * placement test itself, so {@code /locate}, explorer maps and compasses agree with the world.</p>
 */
public final class GuestStructures {
    /** How far around the start the ground is measured: about the core of a village. */
    private static final int REACH = 32, STEP = 16;
    /** A start further than this from the ground is an underground or floating structure. */
    private static final int SURFACE_TOLERANCE = 24;

    private static volatile Set<Structure> guests = Set.of();
    /** Vanilla's ancient city: up to {@link #CITY_REACH} blocks to every side of its start, at the depth of the Underkingdoms. */
    private static volatile Structure ancientCity;
    /** Trial chambers, which lie just above the roof of an Underkingdom and reach down into it. */
    private static volatile Structure trialChambers;
    private static final int CITY_REACH = 120;

    private GuestStructures() {
    }

    /** Lists the loaded world's structures that come from other mods. */
    public static void bind(ServerLevel level) {
        Set<Structure> found = Collections.newSetFromMap(new IdentityHashMap<>());
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (Structure s : registry) {
            Identifier id = registry.getKey(s);
            if (id != null && isGuest(id.getNamespace())) found.add(s);
        }
        guests = found;
        ancientCity = registry.getValue(Identifier.withDefaultNamespace("ancient_city"));
        trialChambers = registry.getValue(Identifier.withDefaultNamespace("trial_chambers"));
    }

    /** Vanilla's and TTD's own structures, and those of its companion mods, know their ground already. */
    private static boolean isGuest(String namespace) {
        return !namespace.equals("minecraft") && !namespace.equals(TerrainDiffusionMc.MOD_ID) && !namespace.startsWith("td_");
    }

    /** Whether a structure that found a place at {@code start} may keep it. */
    public static boolean allowed(Structure structure, Structure.GenerationContext context, BlockPos start) {
        if ((structure == ancientCity || structure == trialChambers) && context.biomeSource() instanceof TerrainDiffusionBiomeSource) {
            // one that ran into a kingdom was cut open at the kingdom's edge or roof
            return !KSites.kingdomNear(context.seed(), start.getX(), start.getZ(), CITY_REACH, context.heightAccessor().getMinY());
        }
        if (!guests.contains(structure) || !(context.biomeSource() instanceof TerrainDiffusionBiomeSource)) return true;
        double share = TerrainDiffusionConfig.guestStructureShare();
        if (share < 1 && roll(context.seed(), context.chunkPos()) >= share) return false;
        int limit = TerrainDiffusionConfig.guestStructureMaxSlope();
        if (limit <= 0) return true;
        TerrainColumns.Cursor ground = new TerrainColumns.Cursor();
        int centre = ground.surfaceY(start.getX(), start.getZ());
        // Ships and sea towers stand on water, and buried or floating structures don't meet the slope.
        if (centre < ScaledAltitude.SEA_LEVEL || Math.abs(start.getY() - centre) > SURFACE_TOLERANCE) return true;
        int low = centre, high = centre;
        for (int dx = -REACH; dx <= REACH; dx += STEP) {
            for (int dz = -REACH; dz <= REACH; dz += STEP) {
                int y = Math.max(ScaledAltitude.SEA_LEVEL, ground.surfaceY(start.getX() + dx, start.getZ() + dz));
                low = Math.min(low, y);
                high = Math.max(high, y);
                if (high - low > limit) return false;
            }
        }
        return true;
    }

    /** 0-1, fixed per chunk and seed, so every check of the same place answers the same. */
    private static double roll(long seed, ChunkPos chunk) {
        long h = seed ^ chunk.x() * 0x9E3779B97F4A7C15L ^ chunk.z() * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) / (double) (1L << 53);
    }
}
