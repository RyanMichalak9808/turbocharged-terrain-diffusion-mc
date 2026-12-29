package com.github.xandergos.terraindiffusionmc.compat.structures;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.overboost.OverboostSites;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.levelgen.GenerationStep;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.shaft.ShaftTowerReach;
import com.github.xandergos.terraindiffusionmc.underkingdom.KSites;
import com.github.xandergos.terraindiffusionmc.world.ScaledAltitude;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
import com.github.xandergos.terraindiffusionmc.world.WorldStyle;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Placement rules for the game's and other mods' structures on TTD terrain. None may crowd an Overboost compound, and no
 * village stands at the edge of a cliff or canyon. The rest is for other mods' structures (Towns and Towers, ChoiceTheorem's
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
    /** How far an ordinary mineshaft goes to every side of its start, and how far below the height of its start. */
    private static final int MINE_REACH = 88, MINE_DEPTH = 40;
    /** Villages of the game and of other mods, and everything else those put on the surface. */
    private static volatile Set<Structure> villages = Set.of(), onSurface = Set.of();
    /** Blocks between the start of a village and the square of a fortress, temple or bridge; and for any other building. */
    private static final int VILLAGE_GAP = 72, GAP = 24;
    /** Blocks between the start of a village, whose streets run up to 80 blocks out, and a mineshaft tower or its incline. */
    private static final int VILLAGE_MINE_GAP = 96;
    /** The land under a village is looked over this far out in steps of 8 blocks; one step may not be higher than {@link #CLIFF}. */
    private static final int VILLAGE_REACH = 64, CLIFF = 11;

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
        Set<Structure> towns = Collections.newSetFromMap(new IdentityHashMap<>()), others = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Structure s : registry) {
            Identifier id = registry.getKey(s);
            if (id == null || !id.getNamespace().equals("minecraft") && !isGuest(id.getNamespace())) continue;
            if (registry.wrapAsHolder(s).is(StructureTags.VILLAGE)) towns.add(s);
            else if (s.step() == GenerationStep.Decoration.SURFACE_STRUCTURES) others.add(s);
        }
        villages = towns;
        onSurface = others;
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
        if (structure instanceof MineshaftStructure && context.biomeSource() instanceof TerrainDiffusionBiomeSource) {
            // an ordinary mineshaft at the height of a kingdom would be cut off at its edge or roof
            int roof = KSites.roofUnder(context.seed(), start.getX() - MINE_REACH, start.getZ() - MINE_REACH, 2 * MINE_REACH, context.heightAccessor().getMinY());
            return roof == Integer.MIN_VALUE || start.getY() - MINE_DEPTH > roof;
        }
        if (context.biomeSource() instanceof TerrainDiffusionBiomeSource) {
            boolean village = villages.contains(structure);
            if ((village || onSurface.contains(structure)) && OverboostSites.compoundNear(context.seed(), start.getX(), start.getZ(), village ? VILLAGE_GAP : GAP)) return false;
            // the streets of a village used to run through the headframe of a mine and leave a layer of dirt under its deck
            if ((village || onSurface.contains(structure)) && WorldStyle.shaftTowers()
                    && ShaftTowerReach.mayStandNear(context.registryAccess(), context.seed(), start.getX(), start.getZ(), village ? VILLAGE_MINE_GAP : GAP)) return false;
            if (village && cliffNear(start.getX(), start.getZ())) return false;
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

    /** Whether a cliff or the edge of a canyon runs through the ground a village would stand on. */
    static boolean cliffNear(int x, int z) {
        TerrainColumns.Cursor ground = new TerrainColumns.Cursor();
        int n = 2 * VILLAGE_REACH / 8 + 1;
        int[] above = new int[n];
        for (int i = 0; i < n; i++) {
            int left = 0;
            for (int j = 0; j < n; j++) {
                int dx = j * 8 - VILLAGE_REACH, dz = i * 8 - VILLAGE_REACH;
                int y = Math.max(ScaledAltitude.SEA_LEVEL, ground.surfaceY(x + dx, z + dz));
                boolean step = j > 0 && Math.abs(y - left) > CLIFF || i > 0 && Math.abs(y - above[j]) > CLIFF;
                if (step && dx * dx + dz * dz <= (VILLAGE_REACH + 8) * (VILLAGE_REACH + 8)) return true;
                left = above[j] = y;
            }
        }
        return false;
    }

    /** 0-1, fixed per chunk and seed, so every check of the same place answers the same. */
    private static double roll(long seed, ChunkPos chunk) {
        long h = seed ^ chunk.x() * 0x9E3779B97F4A7C15L ^ chunk.z() * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) / (double) (1L << 53);
    }
}
