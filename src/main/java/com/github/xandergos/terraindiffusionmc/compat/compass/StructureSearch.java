package com.github.xandergos.terraindiffusionmc.compat.compass;

import com.github.xandergos.terraindiffusionmc.mixin.StructureCheckInvoker;
import com.github.xandergos.terraindiffusionmc.mixin.StructureManagerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Finds the nearest chunk where one of the wanted structures can start: every chunk the placement
 * allows, nearest first, tested on the coarse map and then on the real terrain. The caller still
 * confirms the chunk on the server thread, which is quick by then because its terrain is in memory;
 * {@link #start()} again carries on from there.
 */
public final class StructureSearch extends CompassSearch<ChunkPos> {
    private final StructureCheckInvoker check;
    private final ChunkGeneratorStructureState state;
    private final StructurePlacement placement;
    private final List<Structure> structures;
    private final BlockPos start;
    private final int maxRadius, maxSamples;
    private final List<BlockPos> known;

    private final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
    private int ring;
    private boolean ringsListed;

    public StructureSearch(ServerLevel level, StructurePlacement placement, List<Structure> structures,
                           BlockPos start, int maxRadius, int maxSamples, List<BlockPos> known) {
        this.check = (StructureCheckInvoker) ((StructureManagerAccessor) level.structureManager()).terrainDiffusion$structureCheck();
        this.state = level.getChunkSource().getGeneratorState();
        this.placement = placement;
        this.structures = List.copyOf(structures);
        this.start = start;
        this.maxRadius = maxRadius;
        this.maxSamples = maxSamples;
        this.known = List.copyOf(known);
    }

    @Override
    protected @Nullable ChunkPos next() {
        while (!stopped() && samples < maxSamples) {
            ChunkPos c = queue.poll();
            if (c == null) {
                if (!fillQueue()) return null;
                continue;
            }
            samples++;
            if (known.contains(placement.getLocatePos(c)) || !placement.isStructureChunk(state, c.x(), c.z())) continue;
            for (Structure s : structures) {
                if (stopped()) return null;
                if (coarse(() -> check.terrainDiffusion$canCreateStructure(c, s))
                        && check.terrainDiffusion$canCreateStructure(c, s)) return c;
            }
        }
        return null;
    }

    /** Queues the next ring of candidate chunks; false when the search area is used up. */
    private boolean fillQueue() {
        List<ChunkPos> chunks = new ArrayList<>();
        if (placement instanceof ConcentricRingsStructurePlacement rings) {
            // Strongholds: the world's whole list is known up front.
            if (ringsListed) return false;
            ringsListed = true;
            List<ChunkPos> all = state.getRingPositionsFor(rings);
            if (all != null) chunks.addAll(all);
        } else {
            int spacing = placement instanceof RandomSpreadStructurePlacement spread ? spread.spacing() : 1;
            int cx = start.getX() >> 4, cz = start.getZ() >> 4;
            int reached = Math.max(0, ring - 1) * spacing * 16;
            if (reached > maxRadius) return false;
            radius = Math.min(maxRadius, reached);
            for (int[] o : ring(ring)) {
                int x = cx + o[0] * spacing, z = cz + o[1] * spacing;
                chunks.add(placement instanceof RandomSpreadStructurePlacement spread
                        ? spread.getPotentialStructureChunk(state.getLevelSeed(), x, z) : new ChunkPos(x, z));
            }
            ring++;
        }
        chunks.sort(Comparator.comparingDouble(this::distanceSquared));
        for (ChunkPos c : chunks) {
            if (placement instanceof ConcentricRingsStructurePlacement
                    || distanceSquared(c) <= (double) maxRadius * maxRadius) queue.add(c);
        }
        return true;
    }

    private double distanceSquared(ChunkPos c) {
        double dx = c.getMiddleBlockX() - start.getX(), dz = c.getMiddleBlockZ() - start.getZ();
        return dx * dx + dz * dz;
    }
}
