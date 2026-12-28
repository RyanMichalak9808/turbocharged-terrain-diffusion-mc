package com.github.xandergos.terraindiffusionmc.biomev2;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The V2 surface pass for chunks that skip Turbine (they sit next to a terrain-adapting structure or blend with old
 * chunks and use vanilla's fill). Palettes, strata, talus and scatter are applied to the chunk's live blocks. Structure
 * pieces are placed later, in the features step, so their floors and walls are never painted. (Columns inside a
 * structure's box used to be skipped, which left bare rectangles around every camp, wall and village.)
 */
public final class StructureChunkSurface {
    private StructureChunkSurface() {
    }

    private static final ThreadLocal<ChunkAccess> PENDING = new ThreadLocal<>();

    /** Called when a Terrain Diffusion chunk falls back to vanilla's fill: the surface pass that follows paints it. */
    public static void mark(ChunkAccess chunk, StructureManager structures) {
        PENDING.set(chunk);
    }

    /** After vanilla's material pass. */
    public static void run(ChunkAccess chunk) {
        ChunkAccess marked = PENDING.get();
        PENDING.remove();
        if (marked != chunk || !BiomeClassifierV2.enabled()) return;
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        TileView tile = TileView.at(minX, minZ);
        if (tile == null) return;
        Cells cells = new Cells(chunk, minX, minZ);
        LithologySurfacePass.apply(cells, tile, minX, minZ);
    }

    private static final class Cells implements LithologySurfacePass.Cells {
        private final ChunkAccess chunk;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private final int minX, minZ;

        Cells(ChunkAccess chunk, int minX, int minZ) {
            this.chunk = chunk;
            this.minX = minX;
            this.minZ = minZ;
        }

        @Override
        public BlockState get(int column, int y) {
            return chunk.getBlockState(pos.set(minX + (column & 15), y, minZ + (column >> 4)));
        }

        @Override
        public void set(int column, int y, BlockState state) {
            chunk.setBlockState(pos.set(minX + (column & 15), y, minZ + (column >> 4)), state);
        }

        @Override
        public int top(int column) {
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
