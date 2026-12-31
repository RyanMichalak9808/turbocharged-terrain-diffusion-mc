package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.continuity.BegunKingdom;
import com.github.xandergos.terraindiffusionmc.continuity.WorldHistory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kingdoms that lie across the edge of land from before the last update. Their plan is read back from the tiles saved in
 * the old land, so the rest is built to match, by the code of the version that began it and wherever a later version
 * would put its own kingdoms. The other way round, a kingdom that old land knows nothing about is not begun where that
 * land would cut it off.
 */
final class OldKingdoms {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Underkingdom");
    private static final String TILE = "terrain-diffusion-mc:underkingdom_grounds";
    private static final int STEP = GStructure.TILE * 16;
    /** Tiles whose saved start was looked at, by the tile's corner. */
    private static final Set<Long> LOOKED = ConcurrentHashMap.newKeySet();
    /** Every begun kingdom found so far, by its centre. */
    private static final Map<Long, BegunKingdom> FOUND = new ConcurrentHashMap<>();
    private static final Map<Long, Boolean> CUT = new ConcurrentHashMap<>();

    private OldKingdoms() {
    }

    static void clear() {
        LOOKED.clear();
        FOUND.clear();
        CUT.clear();
    }

    /** The kingdom begun in old land that reaches into a square area, or null. */
    static @Nullable BegunKingdom reaching(int x0, int z0, int size, int minY) {
        WorldHistory h = WorldHistory.current();
        if (h == null || !h.hasOldLand()) return null;
        int far = GPlan.REACH;
        int tx0 = Math.floorDiv(x0 - far, STEP), tx1 = Math.floorDiv(x0 + size + far, STEP), tz0 = Math.floorDiv(z0 - far, STEP), tz1 = Math.floorDiv(z0 + size + far, STEP);
        for (int pass = 0; pass < 2; pass++) for (int tx = tx0; tx <= tx1; tx++) for (int tz = tz0; tz <= tz1; tz++) {
            if (LOOKED.contains(KSites.key(tx, tz))) continue;
            if (pass == 0) h.prefetch(tx * GStructure.TILE, tz * GStructure.TILE);
            else look(h, tx, tz);
        }
        BegunKingdom best = null;
        double near = 1e18;
        for (BegunKingdom p : FOUND.values()) {
            double d = Math.hypot(p.centreX() - x0 - size / 2.0, p.centreZ() - z0 - size / 2.0);
            if (d < near && d <= GPlan.REACH + size && p.worldFloor() == minY && p.reaches(x0, z0, size)) {
                near = d;
                best = p;
            }
        }
        return best;
    }

    /** The kingdom begun in old land whose city belongs to a site chunk, or null. */
    static @Nullable BegunKingdom centredNear(int chunkX, int chunkZ, int minY) {
        BegunKingdom k = reaching(chunkX << 4, chunkZ << 4, 16, minY);
        int far = KSampler.MAX_SHIFT + 32;
        return k != null && Math.abs(k.centreX() - (chunkX << 4)) <= far && Math.abs(k.centreZ() - (chunkZ << 4)) <= far ? k : null;
    }

    private static void look(WorldHistory h, int tx, int tz) {
        CompoundTag start;
        try {
            start = h.oldStart(tx * GStructure.TILE, tz * GStructure.TILE, TILE);
        } catch (java.util.concurrent.CompletionException e) {
            LOG.warn("Could not look for a kingdom in old land yet: {}", e.getCause().getMessage());
            return;  // asked again the next time
        }
        CompoundTag tag = start == null ? null : start.getListOrEmpty("Children").getCompound(0).orElse(null);
        if (tag != null) {
            int[] plan = tag.getIntArray("plan").orElse(new int[0]);
            if (plan.length >= 2 && !FOUND.containsKey(KSites.key(plan[0], plan[1]))) {
                try {
                    // the piece's own type knows which version of the kingdom it is
                    Optional<StructurePieceType> type = BuiltInRegistries.STRUCTURE_PIECE.getOptional(Identifier.tryParse(tag.getStringOr("id", "")));
                    if (type.isPresent() && type.get().load(null, tag) instanceof BegunKingdom.Tile t) {
                        FOUND.putIfAbsent(KSites.key(plan[0], plan[1]), t.kingdom());
                        LOG.info("Kingdom at {},{} was begun before the last update and is finished from its first plan", plan[0], plan[1]);
                    }
                } catch (RuntimeException e) {
                    LOG.warn("The plan of the kingdom at {},{} could not be read: {}", plan[0], plan[1], e.toString());
                }
            }
        }
        LOOKED.add(KSites.key(tx, tz));
    }

    /** Whether a kingdom that nobody has begun would lie partly in old land. */
    static boolean cut(GPlan plan) {
        WorldHistory h = WorldHistory.current();
        if (h == null || !h.hasOldLand()) return false;
        Boolean known = CUT.get(plan.key());
        if (known != null) return known;
        int r = plan.Rw + 100;
        boolean cut = h.cutByOldLand(new BoundingBox(plan.cx - r, 0, plan.cz - r, plan.cx + r, 0, plan.cz + r));
        if (CUT.putIfAbsent(plan.key(), cut) == null && cut) LOG.info("No kingdom at {},{}: part of the land there is older than it", plan.cx, plan.cz);
        return cut;
    }
}
