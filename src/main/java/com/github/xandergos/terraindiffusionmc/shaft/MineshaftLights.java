package com.github.xandergos.terraindiffusionmc.shaft;

import com.github.xandergos.terraindiffusionmc.underlands.LodeRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A few more torches in ordinary abandoned mineshafts. Vanilla lights about one roof beam in ten, which
 * leaves long stretches black; this lights about {@value #SHARE} of the others, on the beam as vanilla does.
 */
public final class MineshaftLights {
    static final float SHARE = 0.4f;

    private MineshaftLights() {
    }

    /** Call only for chunks a mineshaft's bounds cover. */
    public static void place(WorldGenLevel level, ChunkAccess chunk, long seed) {
        int cx = chunk.getPos().getMinBlockX(), cz = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].hasOnlyAir() || !sections[i].maybeHas(s -> s.is(BlockTags.PLANKS))) continue;
            int y0 = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = Math.max(y0, chunk.getMinY() + 2); y < y0 + 16; y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        if (chunk.getBlockState(p.set(cx + x, y, cz + z)).is(BlockTags.PLANKS)
                                && y < chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 6
                                && LodeRules.hash01(seed ^ 0x544F5243L, cx + x, y, cz + z) < SHARE) beam(level, p, cx + x, y, cz + z);
                    }
                }
            }
        }
    }

    /** Puts a torch on the middle plank of a roof beam: planks and fence posts on both sides, open air below. */
    private static void beam(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z) {
        if (!level.getBlockState(p.set(x, y - 1, z)).isAir()) return;
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            int dx = axis == Direction.Axis.X ? 1 : 0, dz = 1 - dx;
            if (!post(level, p, x + dx, y, z + dz) || !post(level, p, x - dx, y, z - dz)) continue;
            Direction along = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
            for (Direction d : new Direction[]{along, along.getOpposite()}) {
                BlockState there = level.getBlockState(p.set(x + d.getStepX(), y, z + d.getStepZ()));
                if (there.is(Blocks.WALL_TORCH)) return;
                if (!there.isAir()) continue;
                level.setBlock(p, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, d), 2);
                return;
            }
            return;
        }
    }

    private static boolean post(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z) {
        return level.getBlockState(p.set(x, y, z)).is(BlockTags.PLANKS) && level.getBlockState(p.set(x, y - 1, z)).is(BlockTags.FENCES);
    }
}
