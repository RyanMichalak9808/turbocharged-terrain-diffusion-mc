package com.github.xandergos.terraindiffusionmc.ocean.harbor;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds a natural cove for a fortified harbor and lays the harbor out.
 *
 * <p><b>Site test (cheap, deterministic).</b> TTD's own coarse map is 512+ blocks per cell, far too
 * coarse to see a cove, so the test reads the terrain heights on an 8-block grid around the
 * candidate chunk: one column first (it must be near sea level, which rejects almost every
 * candidate with a single lookup), then 49 basin candidates within 36 blocks, then 16 rays per
 * passing candidate. No search ever leaves the ~200 blocks around the chunk, so a harbor never
 * waits on far terrain while the world loads. Inside {@code /locate} the first column is read from
 * the coarse map approximation, and only candidates near a coast get the real test (which then
 * generates their terrain tiles), so {@code /locate} reports harbors that really exist.</p>
 *
 * <p>A good cove is water up to 24 blocks deep at the centre, land within 64 blocks on at least 6 of
 * the 16 rays, and a single mouth of 2-10 rays (a straight-to-concave coastline: TTD coasts are broad, so breakwater arms close the rest, and the basin is dredged). Gentle land behind it makes a
 * Bastion Harbor; steep, rocky land (or a strait open on two sides) makes a Sea-Gate Citadel.</p>
 */
public final class HarborPlanner {
    private HarborPlanner() {
    }

    public static final int SEA = 63;
    static final int RAYS = 16;
    static final int RAY_MAX = 64;
    /** TTD coastal water is often 1-2 blocks deep for 100+ blocks, so any water will do: the harbor dredges its basin (BASIN). */
    static final int MIN_DEPTH = 1;
    /** Everything stays within this distance of the basin centre, which is at most 36 blocks from the start chunk centre (structure reference limit is 128). */
    static final int MAX_EXTENT = 88;
    /** Nothing is built further than this from the start chunk's centre (structure reference limit is 128). */
    static final int REACH = 118;

    public enum Kind {
        BASTION("bastion_harbor"), CITADEL("sea_gate_citadel");
        public final String id;

        Kind(String id) {
            this.id = id;
        }

        public static Kind byId(String id) {
            for (Kind k : values()) if (k.id.equals(id)) return k;
            return BASTION;
        }
    }

    /** A chosen site: basin centre, ray distances to land (or -1 for open water) and the kind. */
    public record Site(Kind kind, int cx, int cz, int depth, int[] shore, int[] rise, int mouthStart, int mouthLen, boolean strait, int ox, int oz) {
        float dirX(int k) {
            return (float) Math.cos(k * 2 * Math.PI / RAYS);
        }

        float dirZ(int k) {
            return (float) Math.sin(k * 2 * Math.PI / RAYS);
        }

        boolean land(int k) {
            return shore[Math.floorMod(k, RAYS)] >= 0;
        }

        /** Ray pointing out of the mouth's middle. */
        int mouthRay() {
            return Math.floorMod(mouthStart + mouthLen / 2, RAYS);
        }

        /** Ray opposite the mouth (the back of the cove, where the main street climbs). */
        int backRay() {
            return Math.floorMod(mouthRay() + RAYS / 2, RAYS);
        }
    }

    /** Ground: first non-solid block Y of a column (sea level 63; water below 63). */
    public interface Ground {
        int surface(int x, int z);
    }

    public static Ground terrain() {
        TerrainColumns.Cursor cur = new TerrainColumns.Cursor();
        return cur::surfaceY;
    }

    private static final Map<Long, Object> CACHE = new ConcurrentHashMap<>();
    private static final Object NONE = new Object();
    private static volatile long cacheSeed;

    /** The site for the start chunk (cx, cz), cached; null when there is none. */
    public static @Nullable Site site(long seed, int chunkX, int chunkZ) {
        if (!TerrainDiffusionConfig.harborsEnabled()) return null;
        int bx = chunkX * 16 + 8, bz = chunkZ * 16 + 8;
        int min = TerrainDiffusionConfig.harborMinDistance();
        if ((long) bx * bx + (long) bz * bz < (long) min * min) return null;
        boolean far = LocalTerrainProvider.inFarLookup();
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
        if (seed != cacheSeed) {
            CACHE.clear();
            cacheSeed = seed;
        }
        Object c = CACHE.get(key);
        if (c != null) return c == NONE ? null : (Site) c;
        Site s;
        if (far) {
            // /locate. Use the background index when it already has the answer; otherwise screen on
            // the coarse-map approximation (a coast must be near: deep water and land in the window)
            // and run the real test only on the few candidates that pass. The real test generates
            // their terrain tiles, so the answer matches the world. A locate that has already spent
            // LOCATE_BUDGET on real tests stops testing (answers "no site here" without caching it),
            // so /locate never runs for minutes.
            HarborSites.Entry e = HarborSites.ready(chunkX, chunkZ);
            if (e != null) return e.site();
            // Past the budget even the coarse screen stops (on a CPU it can cost seconds per site).
            if (System.nanoTime() - LocalTerrainProvider.farLookupOpenedNanos() > LOCATE_BUDGET_NANOS) return null;
            if (!coastal(terrain(), bx, bz)) {
                CACHE.put(key, NONE);
                return null;
            }
            s = exact(() -> find(terrain(), bx, bz));
        } else {
            s = find(terrain(), bx, bz);
        }
        if (s != null && s.kind == Kind.BASTION && !TerrainDiffusionConfig.bastionHarbors()) s = null;
        if (s != null && s.kind == Kind.CITADEL && !TerrainDiffusionConfig.seaGateCitadels()) s = null;
        if (CACHE.size() > 2048) CACHE.clear();
        CACHE.put(key, s == null ? NONE : s);
        return s;
    }

    public static final long LOCATE_BUDGET_NANOS = 60_000_000_000L;

    /** Coarse prescreen: open water deeper than 6 and land above sea level within ~100 blocks. */
    static boolean coastal(Ground g, int bx, int bz) {
        int c = g.surface(bx, bz);
        if (c < 20 || c > 92) return false;
        boolean water = c < SEA - 6, land = c > SEA + 1;
        for (int dx = -96; dx <= 96 && !(water && land); dx += 48) {
            for (int dz = -96; dz <= 96; dz += 48) {
                int y = g.surface(bx + dx, bz + dz);
                if (y < SEA - 6) water = true;
                else if (y > SEA + 1) land = true;
            }
        }
        return water && land;
    }

    /** Runs {@code work} outside the caller's far-lookup scope, so terrain tiles are the real ones. */
    public static <T> T exact(java.util.function.Supplier<T> work) {
        if (!LocalTerrainProvider.inFarLookup()) return work.get();
        int depth = LocalTerrainProvider.suspendFarLookup();
        try {
            return work.get();
        } finally {
            LocalTerrainProvider.resumeFarLookup(depth);
        }
    }

    /** Why {@link #find} rejects a site, for the debug command. */
    public static String explain(Ground g, int bx, int bz) {
        int s0 = g.surface(bx, bz);
        if (s0 < 30 || s0 > 76) return "centre y " + s0;
        int inDepth = 0, bestEnc = -1, bestArcs = -1, bestLen = -1, tight = 0;
        for (int ox = -36; ox <= 36; ox += 12) {
            for (int oz = -36; oz <= 36; oz += 12) {
                int cx = bx + ox, cz = bz + oz;
                int depth = SEA - g.surface(cx, cz);
                if (depth < MIN_DEPTH || depth > 24) continue;
                inDepth++;
                int enc = 0, arcs = 0, len = 0;
                boolean[] land = new boolean[RAYS];
                for (int k = 0; k < RAYS; k++) {
                    double a = k * 2 * Math.PI / RAYS;
                    for (int r = 8; r <= RAY_MAX; r += 4) {
                        if (g.surface(cx + (int) Math.round(Math.cos(a) * r), cz + (int) Math.round(Math.sin(a) * r)) > SEA) {
                            if (r < 20) tight++;
                            land[k] = true;
                            enc++;
                            break;
                        }
                    }
                }
                for (int k = 0; k < RAYS; k++) if (!land[k] && land[Math.floorMod(k - 1, RAYS)]) {
                    arcs++;
                    int n = 0;
                    while (!land[Math.floorMod(k + n, RAYS)] && n < RAYS) n++;
                    len = Math.max(len, n);
                }
                if (enc > bestEnc) {
                    bestEnc = enc;
                    bestArcs = arcs;
                    bestLen = len;
                }
            }
        }
        return "centre y " + s0 + ", " + inDepth + " basins deep enough, best " + bestEnc + " land rays, "
                + bestArcs + " open arcs (widest " + bestLen + "), tight " + tight;
    }

    /** The site test. Public for the debug command. */
    public static @Nullable Site find(Ground g, int bx, int bz) {
        int s0 = g.surface(bx, bz);
        if (s0 < 30 || s0 > 76) return null; // not near a coast: one lookup and done
        Site best = null;
        float bestScore = Float.NEGATIVE_INFINITY;
        for (int ox = -36; ox <= 36; ox += 12) {
            for (int oz = -36; oz <= 36; oz += 12) {
                int cx = bx + ox, cz = bz + oz;
                int s = g.surface(cx, cz);
                int depth = SEA - s;
                if (depth < MIN_DEPTH || depth > 24) continue;
                Site site = evaluate(g, cx, cz, depth, bx, bz);
                if (site == null) continue;
                float score = score(site);
                if (score > bestScore) {
                    bestScore = score;
                    best = site;
                }
            }
        }
        return best == null ? null : roomy(g, best);
    }

    /**
     * TTD coasts are mostly gentle curves, so the best basin often sits only 10-20 blocks off the
     * beach, which leaves no room for piers and a town. Walk the basin centre seaward (out of the
     * mouth) while the shore stays in reach, until the median land ray is about 28 blocks long.
     */
    static Site roomy(Ground g, Site s) {
        Site cur = s;
        for (int step = 0; step < 5 && medianShore(cur) < 28; step++) {
            int mr = cur.mouthRay();
            int nx = cur.cx + Math.round(cur.dirX(mr) * 8), nz = cur.cz + Math.round(cur.dirZ(mr) * 8);
            int depth = SEA - g.surface(nx, nz);
            if (depth < MIN_DEPTH || depth > 24) break;
            Site next = evaluate(g, nx, nz, depth, cur.ox(), cur.oz());
            if (next == null) break;
            cur = next;
        }
        return cur;
    }

    /** Longest distance along ray k (from the basin centre) that stays within REACH - margin of the start chunk. */
    static float reach(Site s, int k, int margin) {
        float dx = s.dirX(k), dz = s.dirZ(k);
        float best = 0;
        for (int r = 0; r <= 2 * REACH; r += 2) {
            if (Math.hypot(s.cx + dx * r - s.ox, s.cz + dz * r - s.oz) <= REACH - margin) best = r;
            else if (r > 0 && best > 0) break;
        }
        return best;
    }

    static int medianShore(Site s) {
        int[] v = java.util.Arrays.stream(s.shore).filter(r -> r >= 0).sorted().toArray();
        return v.length == 0 ? 0 : v[v.length / 2];
    }

    static float score(Site s) {
        int enclosed = 0;
        float rise = 0;
        for (int k = 0; k < RAYS; k++) {
            if (s.shore[k] >= 0) {
                enclosed++;
                rise += s.rise[k];
            }
        }
        rise /= Math.max(1, enclosed);
        float sc = enclosed * 10f - Math.abs(s.depth - 12);
        if (s.kind == Kind.BASTION) sc -= Math.abs(rise - 14) * 0.5f;
        return sc;
    }

    static @Nullable Site evaluate(Ground g, int cx, int cz, int depth, int ox, int oz) {
        int[] shore = new int[RAYS];
        int[] rise = new int[RAYS];
        int enclosed = 0;
        for (int k = 0; k < RAYS; k++) {
            double a = k * 2 * Math.PI / RAYS;
            float dx = (float) Math.cos(a), dz = (float) Math.sin(a);
            shore[k] = -1;
            for (int r = 8; r <= RAY_MAX; r += 4) {
                int s = g.surface(cx + Math.round(dx * r), cz + Math.round(dz * r));
                if (s > SEA) { // real land; tidal flats flush with the water are dredged or built over
                    // Hummocks close by are fine: the quays are built over them.
                    shore[k] = r;
                    break;
                }
            }
            if (shore[k] >= 0) {
                enclosed++;
                int r2 = Math.min(shore[k] + 40, MAX_EXTENT);
                rise[k] = g.surface(cx + Math.round(dx * r2), cz + Math.round(dz * r2)) - SEA;
            }
        }
        if (enclosed < 6 || enclosed == RAYS) return null;
        // Open arcs (runs of open rays, circular).
        int arcs = 0, start = -1, len = 0;
        int[] arcStart = new int[RAYS], arcLen = new int[RAYS];
        for (int k = 0; k < RAYS; k++) {
            boolean open = shore[k] < 0, prevOpen = shore[Math.floorMod(k - 1, RAYS)] < 0;
            if (open && !prevOpen) {
                int n = 0;
                while (shore[Math.floorMod(k + n, RAYS)] < 0 && n < RAYS) n++;
                arcStart[arcs] = k;
                arcLen[arcs] = n;
                arcs++;
            }
        }
        float avgRise = 0;
        for (int k = 0; k < RAYS; k++) if (shore[k] >= 0) avgRise += rise[k];
        avgRise /= enclosed;
        if (avgRise < 1) return null; // tidal flats only: nothing to build a town on
        boolean strait = false;
        if (arcs == 1) {
            start = arcStart[0];
            len = arcLen[0];
            if (len < 2 || len > 10) return null;
        } else if (arcs == 2 && Math.abs(arcLen[0] - arcLen[1]) <= 2
                && Math.abs(Math.floorMod(arcStart[0] - arcStart[1], RAYS) - RAYS / 2) <= 2 && arcLen[0] <= 4 && arcLen[1] <= 4) {
            // A strait: water out both ends, land on both sides.
            strait = true;
            start = arcStart[0];
            len = arcLen[0];
        } else {
            return null;
        }
        // The headlands must stay inside the structure's reach.
        for (int k = 0; k < RAYS; k++) {
            if (shore[k] < 0) continue;
            double a = k * 2 * Math.PI / RAYS;
            if (Math.hypot(cx + Math.cos(a) * shore[k] - ox, cz + Math.sin(a) * shore[k] - oz) > REACH - 24) return null;
        }
        Kind kind = strait || avgRise >= 26 ? Kind.CITADEL : Kind.BASTION;
        return new Site(kind, cx, cz, depth, shore, rise, start, len, strait, ox, oz);
    }

    // ===========================================================================================
    // Layout
    // ===========================================================================================

    /** Builds the element list of a harbor. Reads terrain heights only near the site. */
    public static List<HarborElement> layout(Site s, Ground g, long seed) {
        List<HarborElement> out = new ArrayList<>();
        java.util.Random rnd = new java.util.Random(seed ^ (s.cx * 341873128712L) ^ (s.cz * 132897987541L) ^ 0xA4B04L);
        // Dredged basin first (shelving TTD coasts are often only a few blocks deep).
        out.add(HarborElement.basin(s.cx, s.cz, basinRadius(s), SEA - 7));
        if (s.kind == Kind.BASTION) bastion(s, g, rnd, out);
        else citadel(s, g, rnd, out);
        return out;
    }

    static int px(Site s, int k, float r) {
        return s.cx + Math.round(s.dirX(k) * r);
    }

    static int pz(Site s, int k, float r) {
        return s.cz + Math.round(s.dirZ(k) * r);
    }

    /** Highest terrain surface along a segment (every 3 blocks). */
    static int maxGround(Ground g, int x1, int z1, int x2, int z2) {
        int n = Math.max(1, (int) Math.ceil(Math.hypot(x2 - x1, z2 - z1) / 3));
        int best = Integer.MIN_VALUE;
        for (int i = 0; i <= n; i++) {
            best = Math.max(best, g.surface(x1 + (x2 - x1) * i / n, z1 + (z2 - z1) * i / n));
        }
        return best;
    }

    /** The land rays in angular order starting after the mouth (so the polyline never crosses it). */
    static List<Integer> landOrder(Site s) {
        List<Integer> ks = new ArrayList<>();
        int first = Math.floorMod(s.mouthStart + s.mouthLen, RAYS);
        for (int i = 0; i < RAYS; i++) {
            int k = Math.floorMod(first + i, RAYS);
            if (s.land(k)) ks.add(k);
        }
        return ks;
    }

    /** Adds wall segments (with a tower at every joint) along a polyline. Crest follows the ground. */
    static void wallLine(List<int[]> pts, Ground g, int width, int above, int waterCrest, int towerRadius, int towerAbove,
                         List<HarborElement> out, boolean towersAtEnds) {
        for (int i = 0; i + 1 < pts.size(); i++) {
            int[] a = pts.get(i), b = pts.get(i + 1);
            // Split long segments so the crest steps with the slope.
            int n = Math.max(1, (int) Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1]) / 14));
            for (int j = 0; j < n; j++) {
                int x1 = a[0] + (b[0] - a[0]) * j / n, z1 = a[1] + (b[1] - a[1]) * j / n;
                int x2 = a[0] + (b[0] - a[0]) * (j + 1) / n, z2 = a[1] + (b[1] - a[1]) * (j + 1) / n;
                int ground = maxGround(g, x1, z1, x2, z2);
                int crest = Math.max(waterCrest, ground - 1 + above);
                out.add(HarborElement.wall(x1, z1, x2, z2, crest, width));
            }
        }
        for (int i = 0; i < pts.size(); i++) {
            if (!towersAtEnds && (i == 0 || i == pts.size() - 1)) continue;
            int[] p = pts.get(i);
            int ground = g.surface(p[0], p[1]);
            int top = Math.max(waterCrest, ground - 1 + above) + towerAbove;
            out.add(HarborElement.tower(p[0], p[1], towerRadius, top, HarborElement.TOWER_ROUND));
        }
    }

    // -------------------------------------------------------------------------------------------
    // Bastion Harbor
    // -------------------------------------------------------------------------------------------

    static void bastion(Site s, Ground g, java.util.Random rnd, List<HarborElement> out) {
        List<Integer> land = landOrder(s);
        int townDepth = 46 + rnd.nextInt(12);
        // Quays: a terraced stone band along the shore at y 64.
        List<int[]> quay = new ArrayList<>();
        for (int k : land) quay.add(new int[]{px(s, k, s.shore[k] - 2), pz(s, k, s.shore[k] - 2)});
        for (int i = 0; i + 1 < quay.size(); i++) {
            int[] a = quay.get(i), b = quay.get(i + 1);
            out.add(HarborElement.quay(a[0], a[1], b[0], b[1], 64, 7));
        }
        // Town wall: landward perimeter, then down each headland and out as a breakwater arm.
        List<int[]> wall = new ArrayList<>();
        for (int k : land) {
            float r = Math.min(s.shore[k] + townDepth, reach(s, k, 6));
            wall.add(new int[]{px(s, k, r), pz(s, k, r)});
        }
        int kFirst = land.get(0), kLast = land.get(land.size() - 1);
        int[] h1 = {px(s, kFirst, s.shore[kFirst] + 2), pz(s, kFirst, s.shore[kFirst] + 2)};
        int[] h2 = {px(s, kLast, s.shore[kLast] + 2), pz(s, kLast, s.shore[kLast] + 2)};
        // Breakwater arms toward the mouth middle, leaving a 14-block entrance.
        float mx = (h1[0] + h2[0]) * 0.5f, mz = (h1[1] + h2[1]) * 0.5f;
        float gx = h1[0] - h2[0], gz = h1[1] - h2[1];
        float gl = (float) Math.max(1, Math.hypot(gx, gz));
        gx /= gl;
        gz /= gl;
        int half = 9;
        int[] a1 = {Math.round(mx + gx * half), Math.round(mz + gz * half)};
        int[] a2 = {Math.round(mx - gx * half), Math.round(mz - gz * half)};
        // Push the arms' ends a little seaward so the entrance sits in the mouth.
        int mr = s.mouthRay();
        a1[0] += Math.round(s.dirX(mr) * 6);
        a1[1] += Math.round(s.dirZ(mr) * 6);
        a2[0] += Math.round(s.dirX(mr) * 6);
        a2[1] += Math.round(s.dirZ(mr) * 6);

        List<int[]> ring = new ArrayList<>();
        ring.add(a1);
        ring.add(h1);
        ring.addAll(wall);
        ring.add(h2);
        ring.add(a2);
        if (gl > 2 * half + 6) {
            wallLine(ring, g, 5 + rnd.nextInt(3), 7, 67, 3, 5, out, false);
        } else {
            ring.remove(0);
            ring.remove(ring.size() - 1);
            wallLine(ring, g, 5 + rnd.nextInt(3), 7, 67, 3, 5, out, false);
        }
        // Breakwater heads: a lighthouse on one, a watchtower on the other.
        out.add(HarborElement.tower(ring.get(0)[0], ring.get(0)[1], 4, 67 + 20, HarborElement.TOWER_LIGHTHOUSE));
        int[] last = ring.get(ring.size() - 1);
        out.add(HarborElement.tower(last[0], last[1], 4, 67 + 8, HarborElement.TOWER_ROUND));

        // Gate in the landward wall at the back of the cove, and the main street down to the quay.
        int back = s.backRay();
        int gateK = nearestLand(s, back);
        float gateR = Math.min(s.shore[gateK] + townDepth, reach(s, gateK, 6));
        int gxp = px(s, gateK, gateR), gzp = pz(s, gateK, gateR);
        out.add(HarborElement.gate(gxp, gzp, Math.round(s.dirX(gateK) * 100), Math.round(s.dirZ(gateK) * 100), g.surface(gxp, gzp)));
        int qx = px(s, gateK, s.shore[gateK] + 2), qz = pz(s, gateK, s.shore[gateK] + 2);
        List<int[]> streets = new ArrayList<>();
        streets.add(new int[]{qx, qz, gxp, gzp});
        // Ring street a little above the quay, and two side streets.
        List<int[]> ringSt = new ArrayList<>();
        for (int k : land) ringSt.add(new int[]{px(s, k, s.shore[k] + 22), pz(s, k, s.shore[k] + 22)});
        for (int i = 0; i + 1 < ringSt.size(); i++) streets.add(new int[]{ringSt.get(i)[0], ringSt.get(i)[1], ringSt.get(i + 1)[0], ringSt.get(i + 1)[1]});
        for (int dk : new int[]{-3, 3}) {
            int k = Math.floorMod(gateK + dk, RAYS);
            if (!s.land(k)) continue;
            float r2 = Math.min(s.shore[k] + townDepth - 6, reach(s, k, 10));
            streets.add(new int[]{px(s, k, s.shore[k] + 3), pz(s, k, s.shore[k] + 3), px(s, k, r2), pz(s, k, r2)});
        }
        for (int[] st : streets) out.add(HarborElement.street(st[0], st[1], st[2], st[3]));
        // Fish market square where the main street meets the ring street.
        int sqx = px(s, gateK, s.shore[gateK] + 22), sqz = pz(s, gateK, s.shore[gateK] + 22);
        int sqY = g.surface(sqx, sqz);
        out.add(HarborElement.plaza(sqx, sqz, 6, Math.max(64, sqY), HarborElement.PLAZA_MARKET));

        // Piers, moored cogs and cranes off the quay, and one drydock slipway.
        List<Integer> pierRays = new ArrayList<>();
        for (int k : land) {
            int d = Math.abs(Math.floorMod(k - gateK + RAYS / 2, RAYS) - RAYS / 2);
            if ((d == 1 || d == 3 || d == 5) && s.shore[k] >= 26) pierRays.add(k);
        }
        int slip = -1;
        for (int k : pierRays) {
            if (slip < 0 && Math.abs(Math.floorMod(k - gateK + RAYS / 2, RAYS) - RAYS / 2) == 5) {
                slip = k;
                int sx1 = px(s, k, s.shore[k] - 1), sz1 = pz(s, k, s.shore[k] - 1);
                int sx2 = px(s, k, s.shore[k] - 18), sz2 = pz(s, k, s.shore[k] - 18);
                out.add(HarborElement.slipway(sx1, sz1, sx2, sz2));
                continue;
            }
            int len = Math.min(20, s.shore[k] - 10);
            int x1 = px(s, k, s.shore[k] - 4), z1 = pz(s, k, s.shore[k] - 4);
            int x2 = px(s, k, s.shore[k] - 4 - len), z2 = pz(s, k, s.shore[k] - 4 - len);
            out.add(HarborElement.pier(x1, z1, x2, z2));
            // A cog moored alongside, 4 blocks to one side.
            float sx = -s.dirZ(k), sz = s.dirX(k);
            int side = rnd.nextBoolean() ? 1 : -1;
            int cxm = Math.round((x1 + x2) * 0.5f + sx * 5 * side), czm = Math.round((z1 + z2) * 0.5f + sz * 5 * side);
            if (g.surface(cxm, czm) <= SEA - 4 || Math.hypot(cxm - s.cx, czm - s.cz) < basinRadius(s) - 6) {
                out.add(HarborElement.ship(cxm, czm, Math.round(s.dirX(k) * 100), Math.round(s.dirZ(k) * 100), 13 + rnd.nextInt(5)));
            }
            out.add(HarborElement.crane(px(s, k, s.shore[k] - 1) + Math.round(sx * 3 * -side),
                    pz(s, k, s.shore[k] - 1) + Math.round(sz * 3 * -side), Math.round(-s.dirX(k) * 100), Math.round(-s.dirZ(k) * 100)));
        }

        // Houses on lots between the quay and the wall, stepping with the slope.
        List<int[]> placed = new ArrayList<>();
        boolean tavern = false, keep = false;
        int warehouses = 0;
        // The harbor master's keep on the highest lot just inside the wall.
        int keepK = -1, keepY = Integer.MIN_VALUE;
        for (int k : land) {
            float r = Math.min(s.shore[k] + townDepth - 9, reach(s, k, 15));
            int y = g.surface(px(s, k, r), pz(s, k, r));
            if (y > keepY && k != gateK) {
                keepY = y;
                keepK = k;
            }
        }
        if (keepK >= 0) {
            float r = Math.min(s.shore[keepK] + townDepth - 9, reach(s, keepK, 15));
            int kx = px(s, keepK, r), kz = pz(s, keepK, r);
            out.add(HarborElement.tower(kx, kz, 5, keepY + 16, HarborElement.TOWER_KEEP));
            placed.add(new int[]{kx, kz, 7});
        }
        for (int[] st : streets) placed.add(new int[]{Integer.MIN_VALUE, 0, 0, st[0], st[1], st[2], st[3]});
        placed.add(new int[]{sqx, sqz, 8});
        // The town wall's segments are off limits too.
        for (HarborElement e : out) {
            if (e.type() == HarborElement.WALL) placed.add(new int[]{Integer.MIN_VALUE, 4, 0, e.v()[0], e.v()[1], e.v()[2], e.v()[3]});
        }
        // Lots on a 4-block grid in the band between the quay and the wall, nearest the water first.
        List<int[]> lots = new ArrayList<>();
        for (int ox = -2 * REACH; ox <= 2 * REACH; ox += 4) {
            for (int oz = -2 * REACH; oz <= 2 * REACH; oz += 4) {
                float r = (float) Math.hypot(ox, oz);
                float sh = shoreAt(s, ox, oz);
                if (sh < 0 || r < sh + 6 || r > sh + townDepth - 7) continue;
                if (Math.hypot(s.cx + ox - s.ox, s.cz + oz - s.oz) > REACH - 12) continue;
                lots.add(new int[]{s.cx + ox, s.cz + oz, Math.round(r - sh)});
            }
        }
        lots.sort(java.util.Comparator.comparingInt(l -> l[2]));
        for (int[] lot : lots) {
            int hx = lot[0], hz = lot[1];
            float dx = hx - s.cx, dz = hz - s.cz;
            float dl = (float) Math.max(1, Math.hypot(dx, dz));
            dx /= dl;
            dz /= dl;
            boolean wh = lot[2] < 12 && warehouses < 3;
            int w = wh ? 7 : 5 + 2 * rnd.nextInt(2);
            int d = wh ? 11 : 7 + 2 * rnd.nextInt(2);
            int kind = wh ? HarborElement.HOUSE_WAREHOUSE : HarborElement.HOUSE_TOWNHOUSE;
            if (!wh && !tavern && Math.hypot(hx - sqx, hz - sqz) < 26) {
                kind = HarborElement.HOUSE_TAVERN;
                w = 9;
                d = 11;
            }
            int rad = (Math.max(w, d) + 3) / 2 + 1;
            if (!free(placed, hx, hz, rad)) continue;
            int floorY = Math.max(64, g.surface(hx, hz));
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int[] o : new int[][]{{-rad, -rad}, {rad, -rad}, {-rad, rad}, {rad, rad}}) {
                int y = g.surface(hx + o[0], hz + o[1]);
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
            }
            if (hi - lo > 12 || lo < SEA - 1 && !wh) continue;
            if (wh) warehouses++;
            if (kind == HarborElement.HOUSE_TAVERN) tavern = true;
            // Faces the water: the door side points back to the basin centre.
            out.add(HarborElement.house(hx, hz, w, d, floorY, facing(-dx, -dz), kind, rnd.nextInt(1 << 16)));
            placed.add(new int[]{hx, hz, rad});
        }
        if (!keep) keep = true;
    }

    /** Shore distance in the direction of (ox, oz), interpolated between the two rays around it; -1 over open water. */
    static float shoreAt(Site s, int ox, int oz) {
        double a = Math.atan2(oz, ox);
        double f = Math.floorMod((long) Math.floor(a / (2 * Math.PI) * RAYS * 1000), RAYS * 1000L) / 1000.0;
        int k0 = (int) Math.floor(f), k1 = (k0 + 1) % RAYS;
        if (!s.land(k0) || !s.land(k1)) return -1;
        float t = (float) (f - k0);
        return s.shore[k0] * (1 - t) + s.shore[k1] * t;
    }

    /** Radius of the dredged basin: out to the average shore and a little beyond. */
    static int basinRadius(Site s) {
        int n = 0, sum = 0;
        for (int k = 0; k < RAYS; k++) if (s.shore[k] >= 0) {
            n++;
            sum += s.shore[k];
        }
        int room = (int) (REACH + 8 - Math.hypot(s.cx - s.ox, s.cz - s.oz));
        return Math.max(16, Math.min(Math.min(56, room), sum / Math.max(1, n) + 4));
    }

    static int nearestLand(Site s, int k) {
        for (int d = 0; d < RAYS / 2; d++) {
            if (s.land(k + d)) return Math.floorMod(k + d, RAYS);
            if (s.land(k - d)) return Math.floorMod(k - d, RAYS);
        }
        return k;
    }

    /** 0 = +z (south), 1 = -x (west), 2 = -z (north), 3 = +x (east): the side the door is on. */
    static int facing(float dx, float dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? 3 : 1;
        return dz > 0 ? 0 : 2;
    }

    static boolean free(List<int[]> placed, int x, int z, int rad) {
        for (int[] p : placed) {
            if (p[0] == Integer.MIN_VALUE) {
                if (distToSeg(x, z, p[3], p[4], p[5], p[6]) < rad + 2 + p[1]) return false;
            } else if (Math.hypot(x - p[0], z - p[1]) < rad + p[2] + 1) {
                return false;
            }
        }
        return true;
    }

    public static float distToSeg(float x, float z, float x1, float z1, float x2, float z2) {
        float vx = x2 - x1, vz = z2 - z1;
        float l2 = vx * vx + vz * vz;
        float t = l2 <= 1e-6f ? 0f : Math.max(0f, Math.min(1f, ((x - x1) * vx + (z - z1) * vz) / l2));
        float ex = x1 + t * vx - x, ez = z1 + t * vz - z;
        return (float) Math.sqrt(ex * ex + ez * ez);
    }

    // -------------------------------------------------------------------------------------------
    // Sea-Gate Citadel
    // -------------------------------------------------------------------------------------------

    static void citadel(Site s, Ground g, java.util.Random rnd, List<HarborElement> out) {
        List<Integer> land = landOrder(s);
        // Outer curtain wall on the rocky shoreline itself.
        List<int[]> curtain = new ArrayList<>();
        for (int k : land) curtain.add(new int[]{px(s, k, s.shore[k] + 3), pz(s, k, s.shore[k] + 3)});
        int kFirst = land.get(0), kLast = land.get(land.size() - 1);
        // Chain-gate bastions flanking the deep-water entrance.
        int[] h1 = curtain.get(0), h2 = curtain.get(curtain.size() - 1);
        float mx = (h1[0] + h2[0]) * 0.5f, mz = (h1[1] + h2[1]) * 0.5f;
        float gx = h1[0] - h2[0], gz = h1[1] - h2[1];
        float gl = (float) Math.max(1, Math.hypot(gx, gz));
        gx /= gl;
        gz /= gl;
        int half = Math.min(14, Math.max(9, Math.round(gl / 2) - 6));
        int[] b1 = {Math.round(mx + gx * half), Math.round(mz + gz * half)};
        int[] b2 = {Math.round(mx - gx * half), Math.round(mz - gz * half)};
        List<int[]> ring = new ArrayList<>();
        ring.add(b1);
        ring.addAll(curtain);
        ring.add(b2);
        wallLine(ring, g, 5, 9, 70, 4, 5, out, false);
        int bastionTop = 78;
        out.add(HarborElement.tower(b1[0], b1[1], 6, bastionTop, HarborElement.TOWER_BASTION));
        out.add(HarborElement.tower(b2[0], b2[1], 6, bastionTop, HarborElement.TOWER_BASTION));
        out.add(HarborElement.chainGate(b1[0], b1[1], b2[0], b2[1], bastionTop - 3));
        if (s.strait) {
            // The far end of a strait gets a second pair of bastions on the other open arc.
            int other = Math.floorMod(s.mouthStart + RAYS / 2, RAYS);
            int kk = nearestLand(s, other);
            int ox = px(s, kk, s.shore[kk] + 3), oz = pz(s, kk, s.shore[kk] + 3);
            out.add(HarborElement.tower(ox, oz, 5, 76, HarborElement.TOWER_BASTION));
        }
        // Cannon emplacements along the curtain.
        for (int i = 0; i + 1 < curtain.size(); i++) {
            int[] a = curtain.get(i), b = curtain.get(i + 1);
            int ground = maxGround(g, a[0], a[1], b[0], b[1]);
            int crest = Math.max(70, ground - 1 + 9);
            int mxp = (a[0] + b[0]) / 2, mzp = (a[1] + b[1]) / 2;
            float ox = mxp - s.cx, oz = mzp - s.cz;
            out.add(HarborElement.cannon(mxp, mzp, crest + 1, facing(-ox, -oz)));
        }
        // Inner keep wall round the highest ground behind the curtain, with the beacon keep.
        int bestX = 0, bestZ = 0, bestY = Integer.MIN_VALUE;
        for (int k : land) {
            for (int r = s.shore[k] + 18; r <= Math.min(s.shore[k] + 48, reach(s, k, 18)); r += 6) {
                int x = px(s, k, r), z = pz(s, k, r);
                int y = g.surface(x, z);
                if (y > bestY) {
                    bestY = y;
                    bestX = x;
                    bestZ = z;
                }
            }
        }
        if (bestY > Integer.MIN_VALUE) {
            int hw = 13;
            int[][] sq = {{bestX - hw, bestZ - hw}, {bestX + hw, bestZ - hw}, {bestX + hw, bestZ + hw}, {bestX - hw, bestZ + hw}, {bestX - hw, bestZ - hw}};
            List<int[]> inner = new ArrayList<>(List.of(sq));
            wallLine(inner, g, 4, 8, 0, 3, 4, out, true);
            out.add(HarborElement.tower(bestX, bestZ, 5, bestY + 26, HarborElement.TOWER_BEACON));
            float ix = s.cx - bestX, iz = s.cz - bestZ;
            int f = facing(ix, iz);
            int gxp = bestX + (f == 3 ? hw : f == 1 ? -hw : 0), gzp = bestZ + (f == 0 ? hw : f == 2 ? -hw : 0);
            out.add(HarborElement.gate(gxp, gzp, f == 3 ? 100 : f == 1 ? -100 : 0, f == 0 ? 100 : f == 2 ? -100 : 0, g.surface(gxp, gzp)));
        }
        // Carved drydocks on the two land rays nearest the back of the harbor, with ship-sheds and a forge.
        int back = nearestLand(s, s.backRay());
        int docks = 0;
        for (int dk : new int[]{-2, 2, -4, 4}) {
            if (docks >= 2) break;
            int k = Math.floorMod(back + dk, RAYS);
            if (!s.land(k) || s.shore[k] < 24) continue;
            int x1 = px(s, k, s.shore[k] - 6), z1 = pz(s, k, s.shore[k] - 6);
            int x2 = px(s, k, s.shore[k] + 18), z2 = pz(s, k, s.shore[k] + 18);
            out.add(HarborElement.drydock(x1, z1, x2, z2, 9));
            docks++;
        }
        // Quay along the back of the basin.
        for (int dk = -1; dk < 1; dk++) {
            int k1 = Math.floorMod(back + dk, RAYS), k2 = Math.floorMod(back + dk + 1, RAYS);
            if (!s.land(k1) || !s.land(k2)) continue;
            out.add(HarborElement.quay(px(s, k1, s.shore[k1] - 2), pz(s, k1, s.shore[k1] - 2),
                    px(s, k2, s.shore[k2] - 2), pz(s, k2, s.shore[k2] - 2), 64, 6));
        }
        // A few stone barracks between the curtain and the keep.
        List<int[]> placed = new ArrayList<>();
        placed.add(new int[]{bestX, bestZ, 18});
        int n = 0;
        for (int k : land) {
            if (n >= 6) break;
            float r = s.shore[k] + 12;
            int hx = px(s, k, r), hz = pz(s, k, r);
            if (!free(placed, hx, hz, 7)) continue;
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int[] o : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
                int y = g.surface(hx + o[0], hz + o[1]);
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
            }
            if (hi - lo > 12 || lo < SEA) continue;
            out.add(HarborElement.house(hx, hz, 7, 11, g.surface(hx, hz), facing(s.cx - hx, s.cz - hz),
                    n == 0 ? HarborElement.HOUSE_FORGE : HarborElement.HOUSE_BARRACKS, rnd.nextInt(1 << 16)));
            placed.add(new int[]{hx, hz, 7});
            n++;
        }
        if (kFirst == kLast) return;
    }
}
