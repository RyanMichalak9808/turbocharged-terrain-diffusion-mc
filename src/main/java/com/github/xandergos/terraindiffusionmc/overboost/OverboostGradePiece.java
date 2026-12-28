package com.github.xandergos.terraindiffusionmc.overboost;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.List;

/**
 * The building ground of a surface compound, placed before its modules. A module's template only replaces the blocks
 * inside its own 8x8 box, so where the hill stood higher than the floors, the rest of the hill used to stay around and
 * on top of the buildings. This piece takes the hill away above every module's floor, leaves a level way of two blocks
 * around the walls and slopes the ground up from there to the natural surface, which keeps its grass, snow or rock.
 * Nothing is taken away under a floor, and each chunk works on its own columns only.
 */
public class OverboostGradePiece extends StructurePiece {
    /** How far around the modules the slope may reach. */
    static final int MARGIN = 20;
    private static final int G = Overboost.GRID, CELL = Overboost.CELL, NONE = Integer.MIN_VALUE;

    private final int originX, originZ;
    /** Floor Y per grid cell, or {@link #NONE}. */
    private final int[] floors;

    public OverboostGradePiece(OverboostPlanner.Plan plan, int maxY) {
        super(OverboostRegistry.GRADE_PIECE, 0, boxOf(plan, maxY));
        this.originX = plan.originX();
        this.originZ = plan.originZ();
        this.floors = new int[G * G];
        java.util.Arrays.fill(floors, NONE);
        for (Blueprint.Module m : plan.modules()) floors[m.cellZ() * G + m.cellX()] = plan.floorY(m);
        this.setOrientation(null);
    }

    public OverboostGradePiece(CompoundTag tag) {
        super(OverboostRegistry.GRADE_PIECE, tag);
        this.originX = tag.getIntOr("ox", 0);
        this.originZ = tag.getIntOr("oz", 0);
        int[] f = tag.getIntArray("floors").orElse(new int[0]);
        if (f.length != G * G) {
            f = new int[G * G];
            java.util.Arrays.fill(f, NONE);
        }
        this.floors = f;
        this.setOrientation(null);
    }

    private static BoundingBox boxOf(OverboostPlanner.Plan plan, int maxY) {
        List<Blueprint.Module> modules = plan.modules();
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE, y0 = Integer.MAX_VALUE;
        for (Blueprint.Module m : modules) {
            x0 = Math.min(x0, plan.cellMinX(m));
            z0 = Math.min(z0, plan.cellMinZ(m));
            x1 = Math.max(x1, plan.cellMinX(m) + CELL - 1);
            z1 = Math.max(z1, plan.cellMinZ(m) + CELL - 1);
            y0 = Math.min(y0, plan.floorY(m));
        }
        return new BoundingBox(x0 - MARGIN, y0, z0 - MARGIN, x1 + MARGIN, Math.max(y0 + 1, maxY), z1 + MARGIN);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("ox", originX);
        tag.putInt("oz", originZ);
        tag.putIntArray("floors", floors);
    }

    /** Height the ground may keep above a floor at a distance from its wall: level for 2 blocks, then steeper and steeper. */
    static int rise(float dist) {
        float d = dist - 2f;
        return d <= 0f ? 0 : Math.round(d + d * d / 8f);
    }

    /** The highest Y natural ground may keep in a column, or {@code Integer.MAX_VALUE} where it is left alone. */
    int ceiling(int x, int z) {
        int lx = x - originX, lz = z - originZ;
        if (lx >= 0 && lz >= 0 && lx < G * CELL && lz < G * CELL) {
            int own = floors[(lz / CELL) * G + lx / CELL];
            if (own != NONE) return own;
        }
        int best = Integer.MAX_VALUE;
        int c0 = Math.max(0, Math.floorDiv(lx - MARGIN, CELL)), c1 = Math.min(G - 1, Math.floorDiv(lx + MARGIN, CELL));
        int r0 = Math.max(0, Math.floorDiv(lz - MARGIN, CELL)), r1 = Math.min(G - 1, Math.floorDiv(lz + MARGIN, CELL));
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                int f = floors[r * G + c];
                if (f == NONE) continue;
                int dx = Math.max(Math.max(c * CELL - lx, lx - (c * CELL + CELL - 1)), 0);
                int dz = Math.max(Math.max(r * CELL - lz, lz - (r * CELL + CELL - 1)), 0);
                float d = (float) Math.sqrt(dx * dx + dz * dz);
                if (d <= MARGIN) best = Math.min(best, f + rise(d));
            }
        }
        return best;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        BoundingBox b = this.boundingBox;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = Math.max(b.minX(), chunkBB.minX()); x <= Math.min(b.maxX(), chunkBB.maxX()); x++) {
            for (int z = Math.max(b.minZ(), chunkBB.minZ()); z <= Math.min(b.maxZ(), chunkBB.maxZ()); z++) {
                int ceiling = ceiling(x, z);
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                if (ceiling >= top) continue;
                // What the hill was covered with goes back on the new slope.
                int y = top;
                while (y > ceiling && !FoundationProcessor.isGround(level.getBlockState(p.set(x, y, z)))) y--;
                BlockState skin = level.getBlockState(p.set(x, y, z));
                BlockState cover = y < top ? level.getBlockState(p.set(x, y + 1, z)) : air;
                BlockState under = level.getBlockState(p.set(x, y - 1, z));
                for (int k = top; k > ceiling; k--) {
                    p.set(x, k, z);
                    if (!level.getBlockState(p).isAir()) level.setBlock(p, air, 2);
                }
                if (!FoundationProcessor.isGround(skin) || !FoundationProcessor.isGround(level.getBlockState(p.set(x, ceiling, z)))) continue;
                level.setBlock(p, skin, 2);
                for (int k = 1; k <= 2; k++) {
                    p.set(x, ceiling - k, z);
                    if (FoundationProcessor.isGround(under) && FoundationProcessor.isGround(level.getBlockState(p))) level.setBlock(p, under, 2);
                }
                if (cover.is(Blocks.SNOW)) level.setBlock(p.set(x, ceiling + 1, z), cover, 2);
            }
        }
    }
}
