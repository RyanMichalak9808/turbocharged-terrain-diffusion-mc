package com.github.xandergos.terraindiffusionmc.biomev2;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.List;

/**
 * The V2 surface pass for chunks that skip Turbine (they sit next to a terrain-adapting structure or blend with old
 * chunks and use vanilla's fill). Palettes, strata, talus and scatter are applied to the chunk's live blocks, but
 * every column inside any StructureStart bounding box that touches the chunk is left alone, so structures keep their
 * own floors and no regional rock appears inside a village or fortress.
 */
public final class StructureChunkSurface {
    private StructureChunkSurface() {
    }

    private record Pending(ChunkAccess chunk, int[][] boxes) {
    }

    private static final ThreadLocal<Pending> PENDING = new ThreadLocal<>();

    /** Called when a Terrain Diffusion chunk falls back to vanilla's fill: remembers the structure boxes for the surface pass that follows. */
    public static void mark(ChunkAccess chunk, StructureManager structures) {
        List<int[]> boxes = new ArrayList<>();
        try {
            ChunkPos cp = chunk.getPos();
            for (StructureStart start : com.github.xandergos.terraindiffusionmc.compat.mc.McCompat.structureStarts(structures, cp)) {
                BoundingBox b = start.getBoundingBox();
                if (b.maxX() < cp.getMinBlockX() || b.minX() > cp.getMaxBlockX()
                        || b.maxZ() < cp.getMinBlockZ() || b.minZ() > cp.getMaxBlockZ()) continue;
                boxes.add(new int[]{b.minX(), b.minZ(), b.maxX(), b.maxZ()});
            }
        } catch (RuntimeException ignored) {
            // no starts readable: treat the whole chunk as structure-free rather than failing worldgen
        }
        PENDING.set(new Pending(chunk, boxes.toArray(new int[0][])));
    }

    /** After vanilla's material pass. */
    public static void run(ChunkAccess chunk) {
        Pending p = PENDING.get();
        PENDING.remove();
        if (p == null || p.chunk != chunk || !BiomeClassifierV2.enabled()) return;
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        TileView tile = TileView.at(minX, minZ);
        if (tile == null) return;
        Cells cells = new Cells(chunk, p.boxes, minX, minZ);
        LithologySurfacePass.apply(cells, tile, minX, minZ);
    }

    private static final class Cells implements LithologySurfacePass.Cells {
        private final ChunkAccess chunk;
        private final boolean[] masked = new boolean[256];
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private final int minX, minZ;

        Cells(ChunkAccess chunk, int[][] boxes, int minX, int minZ) {
            this.chunk = chunk;
            this.minX = minX;
            this.minZ = minZ;
            for (int[] b : boxes) {
                for (int z = Math.max(minZ, b[1]); z <= Math.min(minZ + 15, b[3]); z++) {
                    for (int x = Math.max(minX, b[0]); x <= Math.min(minX + 15, b[2]); x++) {
                        masked[((z - minZ) << 4) | (x - minX)] = true;
                    }
                }
            }
        }

        @Override
        public BlockState get(int column, int y) {
            return chunk.getBlockState(pos.set(minX + (column & 15), y, minZ + (column >> 4)));
        }

        @Override
        public void set(int column, int y, BlockState state) {
            if (masked[column]) return;
            chunk.setBlockState(pos.set(minX + (column & 15), y, minZ + (column >> 4)), state);
        }

        @Override
        public int top(int column) {
            if (masked[column]) return base();
            return chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, minX + (column & 15), minZ + (column >> 4)) + 1;
        }

        @Override
        public int base() {
            return chunk.getMinY();
        }

        @Override
        public int limit() {
            return chunk.getMaxY() + 1;
        }
    }
}
