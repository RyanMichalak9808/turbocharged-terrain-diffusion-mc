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
        massif(level, pos, p);
        terrain(level, pos, p);
        if (p.hall > 0) cap(level, pos, p);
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

    /**
     * Shuts a hall of its own off from the upper cave level: whatever cave, lake or loose ground lies right over it becomes rock,
     * thick here and thin there, so that up there it is one more rise of the ground. Below the layer that parts the two cave
     * levels nothing is filled, so the caves beside the hall stay open to it. The underside gets uneven rock as well.
     */
    private static void cap(WorldGenLevel level, ChunkPos pos, GPlan p) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        BlockState rock = Blocks.DEEPSLATE.defaultBlockState(), other = Blocks.TUFF.defaultBlockState();
        int low = GPlan.lowerTop(p.minY) - 2, lo = level.getMinY() + 5, hi = level.getMaxY() - 1;
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
            int top = p.cap(x, z);
            if (top == Integer.MIN_VALUE) continue;
            boolean in = p.inside(x, z) > 0;
            int from = low;
            if (in) {
                int roof = p.roof(x, z);
                if (p.model != null && p.model.open(x, z) && Math.hypot(x - p.cx, z - p.cz) <= Math.max(KDome.KEEP, p.model.r0) + 2) roof = Math.max(roof, p.model.ceilY(x, z));
                from = Math.max(low, roof + 1);
                top = Math.max(top, roof + 5);
            }
            top = Math.min(top, Math.min(hi, p.land(x, z) - 4));
            for (int y = from; y <= top; y++) if (!KPiece.rock(level.getBlockState(q.set(x, y, z)))) level.setBlock(q, n3(x / 9.0, y / 5.0, z / 9.0, p, 198) < 0.6 ? rock : other, 2);
            if (!in) continue;
            int g = Math.min(p.F, p.ground(x, z)), deep = g - GGround.CRUST - (int) (14 * p.n2(x / 17.0, z / 17.0, 199) + 4 * p.n2(x / 5.0, z / 5.0, 200));
            for (int y = Math.max(lo, deep); y < g; y++) if (!KPiece.rock(level.getBlockState(q.set(x, y, z)))) level.setBlock(q, n3(x / 9.0, y / 5.0, z / 9.0, p, 198) < 0.6 ? rock : other, 2);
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

    static float n3(double x, double y, double z, GPlan p, int s) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
        double fx = x - xi, fy = y - yi, fz = z - zi, sum = 0;
        for (int k = 0; k < 8; k++) {
            int a = k & 1, b = k >> 1 & 1, c = k >> 2;
            sum += (a == 0 ? 1 - fx : fx) * (b == 0 ? 1 - fy : fy) * (c == 0 ? 1 - fz : fz) * p.h(xi + a, yi + b, zi + c, s);
        }
        return (float) sum;
    }

    /** Whether natural rock is wanted at a point (y above the plaza): near a hidden room, as far out as an uneven noise says. */
    static boolean hides(GPlan p, double[] r, int x, int y, int z) {
        double d;
        double dy = Math.max(0, Math.max(r[4] - y, y - r[5]));
        if (r[6] > 0) d = Math.max(0, Math.hypot(x - r[0], z - r[1]) - r[6]);
        else d = Math.hypot(Math.max(0, Math.max(r[0] - x, x - r[2])), Math.max(0, Math.max(r[1] - z, z - r[3])));
        d = Math.hypot(d, dy * 1.4);
        if (d <= 3) return true;
        if (d > MAX_HIDE) return false;
        return d < 3 + 26 * n3(x / 21.0, y / 13.0, z / 21.0, p, 191) - 5 + 8 * (n3(x / 6.0, y / 5.0, z / 6.0, p, 192) - 0.4);
    }

    private static final int MAX_HIDE = 30;

    /**
     * Fills the caves around every underground room with rock, thick here and thin there, with ledges and blind side caves left
     * open, so that no straight or round outline shows where a room is. The rock is whatever the cave's own floor is made of.
     */
    private static void shroud(WorldGenLevel level, ChunkPos pos, GPlan p) {
        int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ(), lo = level.getMinY() + 5;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (double[] r : p.hidden) {
            double m = r[6] + MAX_HIDE;
            if (x0 > r[2] + m || x0 + 15 < r[0] - m || z0 > r[3] + m || z0 + 15 < r[1] - m) continue;
            int y0 = Math.max(lo, p.F + (int) r[4] - 21), y1 = p.F + (int) r[5] + 21;
            for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
                int top = Math.min(y1, p.carved(x, z) ? p.ground(x, z) - 1 : Math.hypot(x - p.cx, z - p.cz) <= p.Rc + 2 ? p.F - 2 : y1);
                if (r.length > 7) top = Math.min(top, p.land(x, z) - 4);
                BlockState last = Blocks.DEEPSLATE.defaultBlockState();
                for (int y = y0; y <= top; y++) {
                    BlockState s = level.getBlockState(q.set(x, y, z));
                    if (s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)) {
                        last = s;
                        continue;
                    }
                    if (!s.getFluidState().isEmpty() || !KPiece.rock(s)) {
                        if (hides(p, r, x, y - p.F, z)) level.setBlock(q, last, 2);
                    }
                }
            }
        }
    }

    /**
     * The mountain the quarry is cut into. Whatever cave, lava or old building reaches near the pit is filled with solid rock,
     * far out to all sides and below the floor, so that one can dig on from every wall of the quarry.
     */
    private static void massif(WorldGenLevel level, ChunkPos pos, GPlan p) {
        int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ(), qx = p.x(GPlan.QUARRY_U, GPlan.QUARRY_V), qz = p.z(GPlan.QUARRY_U, GPlan.QUARRY_V);
        int far = GPlan.QUARRY_R + GPlan.MASSIF + GPlan.MASSIF_EDGE;
        double nx = Math.max(0, Math.max(x0 - qx, qx - x0 - 15)), nz = Math.max(0, Math.max(z0 - qz, qz - z0 - 15));
        if (Math.hypot(nx, nz) > far) return;
        int lo = level.getMinY() + 5, y0 = Math.max(lo, p.F + p.quarryFloor - GPlan.MASSIF_DEEP - GPlan.MASSIF_EDGE);
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
            if (!p.carved(x, z) || Math.hypot(x - qx, z - qz) > far) continue;
            int top = p.ground(x, z) - 1;
            for (int y = y0; y <= top; y++) {
                if (natural(level.getBlockState(q.set(x, y, z))) || !p.massif(x, y - p.F, z)) continue;
                level.setBlock(q, KBlocks.state(p.vein(x, y, z)), 2);
            }
        }
    }

    /** Rock, ore and firm earth that is as good as any other to dig through. */
    private static boolean natural(BlockState s) {
        if (s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)) return true;
        if (s.isAir() || !s.getFluidState().isEmpty()) return false;
        return s.is(Blocks.CALCITE) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.CLAY) || s.is(Blocks.GRAVEL) || s.is(Blocks.OBSIDIAN) || s.is(net.minecraft.tags.BlockTags.DIRT)
                || s.is(Blocks.RAW_IRON_BLOCK) || s.is(Blocks.RAW_COPPER_BLOCK) || s.is(Blocks.RAW_GOLD_BLOCK)
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().endsWith("_ore");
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
                int lava = p.moat(x, z) ? p.F + GPlan.LAVA : g;
                for (int y = g + 1; y <= lava; y++) level.setBlock(q.set(x, y, z), Blocks.LAVA.defaultBlockState(), 2);
                for (int y = lava + 1; y <= roof; y++) {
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
            // where the moat runs along the edge, its outer bank is solid whatever cave lies behind it
            boolean bank = r > p.Rw + 5 && r < p.Rw + GPlan.MOAT_OUT + 40;
            for (int y = p.F - 14; y <= Math.min(hi, p.F + 40); y++) {
                if (bank && y <= p.F + GPlan.LAVA + 1 && !KPiece.rock(level.getBlockState(q.set(x, y, z)))) level.setBlock(q, rock, 2);
                if (!level.getBlockState(q.set(x, y, z)).getFluidState().isEmpty()) level.setBlock(q, rock, 2);
            }
        }
    }
}
