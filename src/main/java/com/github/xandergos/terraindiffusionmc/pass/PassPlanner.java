package com.github.xandergos.terraindiffusionmc.pass;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner;
import com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner.Ground;
import com.github.xandergos.terraindiffusionmc.overboost.OverboostSites;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mountain Pass Gatehouses (3.13.0): finds a saddle on the terrain and describes the gatehouse that closes it.
 *
 * <p>A pass is a point P where the ground is the <em>highest</em> point of the route that crosses a ridge (it
 * falls away on both sides along the route axis) and the <em>lowest</em> point along the ridge (it climbs on
 * both sides along the ridge axis). The gatehouse is a curtain wall along the ridge axis, from cliff to cliff,
 * with a gate for the route and a tower either side. Only the two cardinal axes are tried, so the walls rasterise
 * cleanly. Every test is a handful of surface reads on an 8 block grid, so a site costs a few thousand reads
 * and runs on the background index worker ({@link PassSites}); {@code /locate} uses the coarse approximation
 * to pre-screen and stops after {@link HarborPlanner#LOCATE_BUDGET_NANOS}.</p>
 */
public final class PassPlanner {
    private PassPlanner() {
    }

    public static final int SEA = 63;
    /** The pass sits at least this far above sea level. */
    static final int MIN_ALTITUDE = 40;
    /** Search window half-size around the start chunk centre (blocks); everything built stays within 128. */
    static final int WINDOW = 64;
    /** Grid cell size in chunks (the structure set spacing); a saddle belongs to the cell it lies in, so two start chunks never pick the same pass. */
    static final int CELL_CHUNKS = 8;
    static final int MAX_HALF_WIDTH = 56;
    /** Highest pass. High ranges have most of the real passes, so this is only a limit against the bare summits. */
    static final int MAX_Y = 450;
    static final int ROAD = 28;
    /** Distance along the route at which the ground must already be lower. */
    static final int SPAN = 64;

    /** Two gatehouses are never closer to each other than this. */
    static final int SPACING = 320;
    /** No gatehouse is closer than this to the middle of an Overboost compound (fortress, temple or bridge). */
    static final int COMPOUND_SPACING = 240;

    /**
     * routeAlongX: the route (and gate passage) runs along X, the wall along Z. The wall reaches {@code left} blocks toward
     * the lower and {@code right} blocks toward the higher coordinate, to where both ends lie inside the rock.
     */
    public record Site(int x, int y, int z, boolean routeAlongX, int left, int right, float score) {
    }

    private static final Map<Long, Object> CACHE = new ConcurrentHashMap<>();
    private static final Object NONE = new Object();
    private static volatile long cacheSeed;

    public static @Nullable Site site(long seed, int chunkX, int chunkZ) {
        if (!TerrainDiffusionConfig.passesEnabled()) return null;
        int bx = chunkX * 16 + 8, bz = chunkZ * 16 + 8;
        int min = TerrainDiffusionConfig.passMinDistance();
        if ((long) bx * bx + (long) bz * bz < (long) min * min) return null;
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
        if (seed != cacheSeed) {
            CACHE.clear();
            cacheSeed = seed;
        }
        Object c = CACHE.get(key);
        if (c != null) return c == NONE ? null : (Site) c;
        Site s;
        if (LocalTerrainProvider.inFarLookup()) {
            PassSites.Entry e = PassSites.ready(chunkX, chunkZ);
            if (e != null) return e.site();
            if (System.nanoTime() - LocalTerrainProvider.farLookupOpenedNanos() > HarborPlanner.LOCATE_BUDGET_NANOS) return null;
            if (!highGround(HarborPlanner.terrain(), bx, bz)) {
                CACHE.put(key, NONE);
                return null;
            }
            s = HarborPlanner.exact(() -> spaced(seed, chunkX, chunkZ));
        } else {
            s = spaced(seed, chunkX, chunkZ);
        }
        if (CACHE.size() > 2048) CACHE.clear();
        CACHE.put(key, s == null ? NONE : s);
        return s;
    }

    private static final Map<Long, Object> FOUND = new ConcurrentHashMap<>();
    private static volatile long foundSeed;

    /** {@link #find} for a start chunk, remembered: a site is also asked for by the sites around it. */
    private static @Nullable Site found(long seed, int chunkX, int chunkZ) {
        if (seed != foundSeed || FOUND.size() > 4096) {
            FOUND.clear();
            foundSeed = seed;
        }
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
        Object c = FOUND.get(key);
        if (c == null) {
            Site s = find(HarborPlanner.terrain(), chunkX * 16 + 8, chunkZ * 16 + 8);
            FOUND.put(key, c = s == null ? NONE : s);
        }
        return c == NONE ? null : (Site) c;
    }

    /**
     * The site of a start chunk, unless a better pass lies within {@link #SPACING} blocks or an Overboost compound is near.
     * Most cells have no pass, so their neighbours are never looked at.
     */
    static @Nullable Site spaced(long seed, int chunkX, int chunkZ) {
        Site s = found(seed, chunkX, chunkZ);
        if (s == null || nearCompound(seed, s.x(), s.z())) return null;
        int size = CELL_CHUNKS * 16, cellX = Math.floorDiv(chunkX, CELL_CHUNKS), cellZ = Math.floorDiv(chunkZ, CELL_CHUNKS), reach = SPACING / size + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx == 0 && dz == 0) continue;
                int x0 = (cellX + dx) * size, z0 = (cellZ + dz) * size;
                int nx = Math.max(0, Math.max(x0 - s.x(), s.x() - x0 - size + 1)), nz = Math.max(0, Math.max(z0 - s.z(), s.z() - z0 - size + 1));
                if (nx * nx + nz * nz >= SPACING * SPACING) continue;
                ChunkPos c = PassSites.startIn(cellX + dx, cellZ + dz);
                if (c == null || !PassSites.eligible(c.x(), c.z())) continue;
                Site o = found(seed, c.x(), c.z());
                if (o != null && Math.hypot(o.x() - s.x(), o.z() - s.z()) < SPACING && outranks(o, s) && !nearCompound(seed, o.x(), o.z())) return null;
            }
        }
        return s;
    }

    private static boolean outranks(Site a, Site b) {
        if (a.score() != b.score()) return a.score() > b.score();
        return a.x() != b.x() ? a.x() > b.x() : a.z() > b.z();
    }

    private static boolean nearCompound(long seed, int x, int z) {
        return OverboostSites.compoundNear(seed, x, z, COMPOUND_SPACING - OverboostSites.HALF);
    }

    /** Coarse prescreen: mountains (well above the pass altitude) must be in the window. */
    static boolean highGround(Ground g, int bx, int bz) {
        for (int dx = -WINDOW; dx <= WINDOW; dx += 32) {
            for (int dz = -WINDOW; dz <= WINDOW; dz += 32) {
                if (g.surface(bx + dx, bz + dz) >= SEA + MIN_ALTITUDE) return true;
            }
        }
        return false;
    }

    /** The site test. Public for the debug command. */
    public static @Nullable Site find(Ground g, int bx, int bz) {
        Site best = null;
        float bestScore = Float.NEGATIVE_INFINITY;
        int cellX = Math.floorDiv(Math.floorDiv(bx, 16), CELL_CHUNKS), cellZ = Math.floorDiv(Math.floorDiv(bz, 16), CELL_CHUNKS);
        for (int ox = -WINDOW; ox <= WINDOW; ox += 8) {
            for (int oz = -WINDOW; oz <= WINDOW; oz += 8) {
                int x = bx + ox, z = bz + oz;
                if (Math.floorDiv(x, CELL_CHUNKS * 16) != cellX || Math.floorDiv(z, CELL_CHUNKS * 16) != cellZ) continue;
                int h = g.surface(x, z);
                if (h < SEA + MIN_ALTITUDE || h > MAX_Y) continue;
                for (int a = 0; a < 2; a++) {
                    boolean alongX = a == 0;
                    float s = test(g, x, z, h, alongX);
                    if (s == Float.NEGATIVE_INFINITY) continue;
                    s -= 0.15f * (float) Math.hypot(ox, oz);
                    if (s > bestScore) {
                        bestScore = s;
                        int rx = cz(alongX), rz = cx(alongX);
                        best = new Site(x, h, z, alongX, end(g, x, z, h, -rx, -rz), end(g, x, z, h, rx, rz), s);
                    }
                }
            }
        }
        return best;
    }

    private static int cx(boolean alongX) {
        return alongX ? 1 : 0;
    }

    private static int cz(boolean alongX) {
        return alongX ? 0 : 1;
    }

    /** Horizontal scale, which mountains grow with: a scale 3 pass is three times as long and as high as a scale 1 one. */
    private static int hs() {
        return Math.max(1, com.github.xandergos.terraindiffusionmc.world.WorldScaleManager.getHorizontalScale());
    }

    /** How far out the mountains either side, and the valleys before and behind, are looked for. */
    static int farSpan() {
        return Math.max(96, Math.min(224, 64 * hs()));
    }

    /** Highest (sign +1) or lowest (sign -1) ground between {@code SPAN / 2} and {@link #farSpan} in one direction. */
    private static int extreme(Ground g, int x, int z, int dx, int dz, int sign) {
        int best = sign > 0 ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (int k = SPAN / 2; k <= farSpan(); k += 16) {
            int y = g.surface(x + k * dx, z + k * dz);
            best = sign > 0 ? Math.max(best, y) : Math.min(best, y);
        }
        return best;
    }

    /**
     * Score of a saddle at (x, z) with the route along the given axis, or -inf when it is not one. A dip in rolling
     * ground is no pass: real mountains must stand on both sides, their flanks must close the notch within the wall's
     * length, and the road must go down into a valley both ways.
     */
    static float test(Ground g, int x, int z, int h, boolean alongX) {
        int cx = cx(alongX), cz = cz(alongX), rx = cz, rz = cx;
        // Local maximum along the route, falling away on both sides.
        if (g.surface(x + 8 * cx, z + 8 * cz) > h + 2 || g.surface(x - 8 * cx, z - 8 * cz) > h + 2) return Float.NEGATIVE_INFINITY;
        if (g.surface(x + SPAN * cx, z + SPAN * cz) > h - 4 || g.surface(x - SPAN * cx, z - SPAN * cz) > h - 4) return Float.NEGATIVE_INFINITY;
        // Local minimum along the ridge, climbing on both sides.
        for (int k = 1; k <= 3; k++) {
            if (g.surface(x + 8 * k * rx, z + 8 * k * rz) < h - 3 || g.surface(x - 8 * k * rx, z - 8 * k * rz) < h - 3) {
                return Float.NEGATIVE_INFINITY;
            }
        }
        if (end(g, x, z, h, rx, rz) > MAX_HALF_WIDTH || end(g, x, z, h, -rx, -rz) > MAX_HALF_WIDTH) return Float.NEGATIVE_INFINITY;
        int scale = Math.min(4, hs());
        int needRise = 12 + 5 * scale, needDrop = 5 + 3 * scale;
        int rise = Math.min(extreme(g, x, z, rx, rz, 1), extreme(g, x, z, -rx, -rz, 1)) - h;
        if (rise < needRise) return Float.NEGATIVE_INFINITY;
        int drop = h - Math.max(extreme(g, x, z, cx, cz, -1), extreme(g, x, z, -cx, -cz, -1));
        if (drop < needDrop) return Float.NEGATIVE_INFINITY;
        // The gate floor and the road each side must be dry.
        if (g.surface(x + ROAD * cx, z + ROAD * cz) < SEA || g.surface(x - ROAD * cx, z - ROAD * cz) < SEA) return Float.NEGATIVE_INFINITY;
        return drop + rise;
    }

    /** The ground must be this much higher than the pass where the wall ends: the wall is 7 high, so its end is inside the rock. */
    static final int WALL_RISE = 9;
    /** Behind its end the mountain has to climb on: this much more within {@link #FLANK} blocks. */
    static final int FLANK_RISE = 9, FLANK = 24;
    /** The wall is 5 thick, and its last blocks are all under the ground. */
    static final int BURIED = 4;

    /**
     * How far the wall has to go from the pass in one direction along the ridge until it is inside the mountain over its whole
     * thickness; beyond {@link #MAX_HALF_WIDTH} when it never is, or when it would only end in a hump one can walk around.
     */
    static int end(Ground g, int x, int z, int h, int rx, int rz) {
        for (int k = 8; k + BURIED <= MAX_HALF_WIDTH; k += 2) {
            if (!inRock(g, x + k * rx, z + k * rz, h, rx, rz) || !inRock(g, x + (k + BURIED) * rx, z + (k + BURIED) * rz, h, rx, rz)) continue;
            int far = k + BURIED + FLANK;
            return g.surface(x + far * rx, z + far * rz) >= h + WALL_RISE + FLANK_RISE ? Math.max(12, k + BURIED) : MAX_HALF_WIDTH + 1;
        }
        return MAX_HALF_WIDTH + 1;
    }

    private static boolean inRock(Ground g, int x, int z, int h, int rx, int rz) {
        for (int w = -2; w <= 2; w += 2) if (g.surface(x + w * rz, z + w * rx) < h + WALL_RISE) return false;
        return true;
    }
}
