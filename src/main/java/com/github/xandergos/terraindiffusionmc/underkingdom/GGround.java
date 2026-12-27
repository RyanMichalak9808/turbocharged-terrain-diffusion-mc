package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds a Great Kingdom chunk by chunk: first the carved cavern with its ground, then every building of the plan that
 * reaches the chunk, in the plan's order. It runs after all natural decoration and after every other structure, so a
 * mineshaft or a cave that crosses the kingdom is cut off at its edge instead of cutting into it.
 */
final class GGround {
    private static final Logger LOG = LoggerFactory.getLogger("TTD-Underkingdom");
    /** Solid ground under the surface of the outer cavern, so nothing stands on a thin shelf over a natural cave. */
    static final int CRUST = 7;
    private static final Map<Long, GPlan> PLANS = new ConcurrentHashMap<>();

    private GGround() {
    }

    /** The shared instance of a plan (its buildings and its roof grid are cached with it). */
    static GPlan shared(GPlan p) {
        if (PLANS.size() > 32) PLANS.clear();
        GPlan have = PLANS.putIfAbsent(p.key(), p);
        return have == null ? p : have;
    }

    static void place(WorldGenLevel level, ChunkPos pos, GPlan p) {
        shroud(level, pos, p);
        terrain(level, pos, p);
        int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ(), x1 = pos.getMaxBlockX(), z1 = pos.getMaxBlockZ();
        for (int i = 0; i < p.parts.size(); i++) {
            GPart part = p.parts.get(i);
            if (!part.touches(x0, z0, x1, z1)) continue;
            try {
                KPiece.place(level, pos, KBuilt.part(p, i), p.seed + i * 7919L);
            } catch (Throwable t) {
                LOG.warn("Great Kingdom at {},{}: {} could not be built: {}", p.cx, p.cz, part.name, t.toString());
            }
        }
    }

    /** How deep a column near the quarry has to be solid: to just below the lowest ground within four blocks. */
    static int wallBase(GPlan p, int x, int z, int g) {
        int low = g - CRUST;
        for (int d = 0; d < 8; d++) {
            double a = d * Math.PI / 4;
            low = Math.min(low, p.ground(x + (int) Math.round(Math.cos(a) * 4), z + (int) Math.round(Math.sin(a) * 4)) - 3);
        }
        return low;
    }

    private static void shroud(WorldGenLevel level, ChunkPos pos, GPlan p) {
    }

    private static void terrain(WorldGenLevel level, ChunkPos pos, GPlan p) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState(), rock = Blocks.DEEPSLATE.defaultBlockState(), under = Blocks.TUFF.defaultBlockState();
        int lo = level.getMinY() + 5, hi = level.getMaxY() - 1;
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                if (!p.carved(x, z)) continue;
                int g = p.ground(x, z), roof = Math.min(hi, p.roof(x, z));
                BlockState top = KBlocks.state(p.cover(x, z));
                int u = p.u(x, z), v = p.v(x, z), base = g - CRUST;
                if (u < 0 && v < 0 && Math.hypot(u - GPlan.QUARRY_U, v - GPlan.QUARRY_V) < GPlan.QUARRY_R + 10) {
                    // the quarry: its walls are closed against natural caves and show their beds
                    for (int y = Math.max(lo, wallBase(p, x, z, g)); y < g; y++) level.setBlock(q.set(x, y, z), KBlocks.state(p.bed(x, y, z)), 2);
                } else for (int y = Math.max(lo, base); y < g; y++) level.setBlock(q.set(x, y, z), (x * 7 + y * 13 + z * 5 & 7) < 5 ? rock : under, 2);
                level.setBlock(q.set(x, g, z), top, 2);
                for (int y = g + 1; y <= roof; y++) {
                    if (!level.getBlockState(q.set(x, y, z)).isAir()) level.setBlock(q, air, 2);
                }
                // water and lava above or beside the cavern would pour in: it stops at the edge
                int sea = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                for (int y = roof + 1; y <= Math.min(sea, roof + 40); y++) {
                    if (!level.getBlockState(q.set(x, y, z)).getFluidState().isEmpty()) level.setBlock(q, rock, 2);
                }
                if (p.inside(x, z) < 3) for (int y = g; y <= roof; y++) {
                    for (int d = 0; d < 4; d++) {
                        q.set(x + GPlan.DX[d], y, z + GPlan.DZ[d]);
                        if (q.getX() >> 4 != pos.x() || q.getZ() >> 4 != pos.z() || p.carved(q.getX(), q.getZ())) continue;
                        if (!level.getBlockState(q).getFluidState().isEmpty()) level.setBlock(q, rock, 2);
                    }
                }
            }
        }
        // the same seal for columns just outside the edge
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
            double r = Math.hypot(x - p.cx, z - p.cz);
            if (r < p.Rw - 4) continue;
            double e = p.inside(x, z);
            if (e > 0 || e < -4) continue;
            for (int y = p.F - 14; y <= Math.min(hi, p.F + 40); y++) {
                if (!level.getBlockState(q.set(x, y, z)).getFluidState().isEmpty()) level.setBlock(q, rock, 2);
            }
        }
    }
}
