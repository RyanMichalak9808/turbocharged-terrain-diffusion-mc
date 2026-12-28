package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * No sculk in a kingdom, also not in one that lies in the deep dark. KingdomGrowthMixin keeps new patches out; this takes
 * away what was there before the kingdom was built: patches that spread in from outside and the remains of other structures.
 */
final class KSculk {
    private KSculk() {
    }

    private static boolean sculk(BlockState s) {
        Block b = s.getBlock();
        return b == Blocks.SCULK || b == Blocks.SCULK_VEIN || b == Blocks.SCULK_SENSOR || b == Blocks.CALIBRATED_SCULK_SENSOR
                || b == Blocks.SCULK_SHRIEKER || b == Blocks.SCULK_CATALYST;
    }

    static void clear(WorldGenLevel level, ChunkPos pos) {
        ChunkAccess chunk = level.getChunk(pos.x(), pos.z());
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            LevelChunkSection section = chunk.getSection(i);
            if (section.hasOnlyAir() || !section.maybeHas(KSculk::sculk)) continue;
            int y0 = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int k = 0; k < 4096; k++) {
                int x = k & 15, z = k >> 4 & 15, y = k >> 8;
                BlockState s = section.getBlockState(x, y, z);
                if (!sculk(s)) continue;
                BlockState now = s.is(Blocks.SCULK) || s.is(Blocks.SCULK_CATALYST) ? Blocks.DEEPSLATE.defaultBlockState() : s.getFluidState().createLegacyBlock();
                level.setBlock(q.set(pos.getMinBlockX() + x, y0 + y, pos.getMinBlockZ() + z), now, 2);
            }
        }
    }
}
