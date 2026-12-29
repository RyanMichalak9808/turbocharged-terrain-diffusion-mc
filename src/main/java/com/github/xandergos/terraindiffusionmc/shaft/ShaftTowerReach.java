package com.github.xandergos.terraindiffusionmc.shaft;

import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

import java.util.ArrayList;
import java.util.List;

/**
 * Whether a mineshaft tower could reach a chunk at all, from placement math alone: no chunk is read
 * and nothing waits (3.16.12).
 *
 * <p>Towers come from a {@code random_spread} structure set: one candidate start chunk per spacing
 * cell, then {@code shafts.tower_rate} keeps a fraction of them. This works out every candidate start
 * whose tower (shaft, incline and lava margin, plus a 32-block safety margin) could cover the chunk,
 * and answers false when there is none, so the caller can skip reading structure references for
 * nearly every chunk. The placement is read from the structure set registry, so a datapack that
 * changes the spacing or salt is followed. Any placement that is not {@code random_spread} makes the
 * answer "maybe" (true): the caller then does its own exact check.</p>
 */
public final class ShaftTowerReach {
    /** Blocks beyond the tower's own box that still count as near (the caller's check covers 16). */
    private static final int MARGIN = 32;
    /** Tower box relative to the start chunk's centre block: shaft, incline lane and lava margin. */
    private static final int BOX_MIN_X = -ShaftLayout.RADIUS;
    private static final int BOX_MAX_X = ShaftInclinePiece.X1 + 2 + ShaftInclinePiece.LAVA_MARGIN;
    private static final int BOX_MIN_Z = Math.min(-ShaftLayout.RADIUS, 2 - ShaftInclinePiece.LAVA_MARGIN);
    private static final int BOX_MAX_Z = Math.max(ShaftLayout.RADIUS, 7 + ShaftInclinePiece.LAVA_MARGIN);

    private record Placements(Registry<StructureSet> registry, List<RandomSpreadStructurePlacement> spreads, boolean unknown) {
    }

    private static volatile Placements cached;

    private ShaftTowerReach() {
    }

    /** False only when no mineshaft tower can come within reach of {@code pos}. */
    public static boolean couldReach(WorldGenLevel level, ChunkPos pos) {
        Placements p = placements(level.registryAccess());
        if (p == null || p.unknown()) return true;
        if (p.spreads().isEmpty()) return false;
        long seed = level.getSeed();
        int cx = pos.x(), cz = pos.z();
        // Start chunks S whose tower box (centre 16S+8) plus the margin overlaps chunk C's blocks.
        int sMinX = cx + Math.floorDiv(-8 - BOX_MAX_X - MARGIN + 15, 16);
        int sMaxX = cx + Math.floorDiv(7 - BOX_MIN_X + MARGIN, 16);
        int sMinZ = cz + Math.floorDiv(-8 - BOX_MAX_Z - MARGIN + 15, 16);
        int sMaxZ = cz + Math.floorDiv(7 - BOX_MIN_Z + MARGIN, 16);
        for (RandomSpreadStructurePlacement spread : p.spreads()) {
            int spacing = spread.spacing();
            for (int gx = Math.floorDiv(sMinX, spacing); gx <= Math.floorDiv(sMaxX, spacing); gx++) {
                for (int gz = Math.floorDiv(sMinZ, spacing); gz <= Math.floorDiv(sMaxZ, spacing); gz++) {
                    ChunkPos start = spread.getPotentialStructureChunk(seed, gx * spacing, gz * spacing);
                    if (start.x() < sMinX || start.x() > sMaxX || start.z() < sMinZ || start.z() > sMaxZ) continue;
                    if (ShaftTowerStructure.keptByRate(seed, start)) return true;
                }
            }
        }
        return false;
    }

    /** False only when no mineshaft tower can come within reach of a block box. */
    public static boolean couldReach(WorldGenLevel level, int minX, int minZ, int maxX, int maxZ) {
        // couldReach covers a chunk plus a margin of 32 blocks, so every fourth chunk and the last ones are enough.
        for (int cx = minX >> 4; ; cx = Math.min(cx + 4, maxX >> 4)) {
            for (int cz = minZ >> 4; ; cz = Math.min(cz + 4, maxZ >> 4)) {
                if (couldReach(level, new ChunkPos(cx, cz))) return true;
                if (cz == maxZ >> 4) break;
            }
            if (cx == maxX >> 4) break;
        }
        return false;
    }

    /** Whether a mineshaft tower may stand within {@code reach} blocks of a place, for buildings that are to keep clear of its headframe. */
    public static boolean mayStandNear(RegistryAccess access, long seed, int x, int z, int reach) {
        Placements p = placements(access);
        if (p == null) return false;
        int x0 = x - reach - BOX_MAX_X - 8 >> 4, x1 = x + reach - BOX_MIN_X - 8 >> 4, z0 = z - reach - BOX_MAX_Z - 8 >> 4, z1 = z + reach - BOX_MIN_Z - 8 >> 4;
        for (RandomSpreadStructurePlacement spread : p.spreads()) {
            int spacing = spread.spacing();
            for (int gx = Math.floorDiv(x0, spacing); gx <= Math.floorDiv(x1, spacing); gx++) for (int gz = Math.floorDiv(z0, spacing); gz <= Math.floorDiv(z1, spacing); gz++) {
                ChunkPos start = spread.getPotentialStructureChunk(seed, gx * spacing, gz * spacing);
                if (start.x() >= x0 && start.x() <= x1 && start.z() >= z0 && start.z() <= z1 && ShaftTowerStructure.keptByRate(seed, start)) return true;
            }
        }
        return false;
    }

    /** Every structure set that can place a mineshaft tower, cached per registry. */
    private static Placements placements(RegistryAccess access) {
        Registry<StructureSet> registry;
        try {
            registry = access.lookupOrThrow(Registries.STRUCTURE_SET);
        } catch (RuntimeException e) {
            return null;
        }
        Placements p = cached;
        if (p != null && p.registry() == registry) return p;
        List<RandomSpreadStructurePlacement> spreads = new ArrayList<>();
        boolean unknown = false;
        for (StructureSet set : registry) {
            boolean tower = false;
            for (StructureSet.StructureSelectionEntry entry : set.structures()) {
                if (entry.structure().value() instanceof ShaftTowerStructure) tower = true;
            }
            if (!tower) continue;
            if (set.placement() instanceof RandomSpreadStructurePlacement spread) spreads.add(spread);
            else unknown = true;
        }
        p = new Placements(registry, List.copyOf(spreads), unknown);
        cached = p;
        return p;
    }
}
