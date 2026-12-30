package com.github.xandergos.terraindiffusionmc.continuity;

import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider.HeightmapData;
import com.github.xandergos.terraindiffusionmc.world.HeightConverter;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Fits new land to land made by an earlier version of the terrain. Along the edge of the old land it compares the ground
 * and the biomes in the saved chunks with what today's generator would put in the same place. Where they agree nothing
 * happens. Where they differ, a new terrain tile takes over the difference at the edge and lets it fade out over
 * {@value #FADE} blocks, and the old biomes run on a little way with an uneven border.
 *
 * <p>It works on the tile itself ({@code LocalTerrainProvider}), so caves, structures, biomes and far-terrain mods all see
 * the same fitted land. Each stretch of edge is measured once and saved, so a tile that is built again is the same
 * tile, whatever players have dug or built in the meantime.
 *
 * <p>Inside old land a tile shows the ground that is really there, for everything that asks for heights without looking at
 * chunks: far terrain, structures on both sides of the edge, the roof of a kingdom.
 */
public final class Seam {
    /** Old and new land are one over this many blocks. */
    static final int FADE = 112;
    /** Samples farther than this have no say in a column. */
    private static final int REACH = 160;
    /** The edge is kept in squares of this many chunks. */
    private static final int GROUP = 16;
    /** A saved world ends in a belt of half-made chunks; the edge of the finished land lies within this many chunks of its rim. */
    private static final int BELT = 14;
    /** A difference of this many blocks or fewer is grass, snow or erosion, not another terrain. */
    private static final int SAME = 2;
    /** Old biomes run on this far, plus or minus {@link #BIOME_ROUGH}. */
    private static final int BIOME_RUN = 26, BIOME_ROUGH = 12;
    /** One chunk of edge: position in the group, whether biomes differ, 16 height differences, 16 biomes. */
    private static final int RECORD = 2 + 2 * OldChunk.SAMPLES;

    /** Old land is known to match today's terrain once this many chunks of a group were looked at. */
    private static final int[] PROBE = {2 * 16 + 2, 2 * 16 + 9, 6 * 16 + 13, 7 * 16 + 6, 9 * 16 + 1, 10 * 16 + 10, 13 * 16 + 5, 14 * 16 + 14};
    /** The last few groups of old land that were read as a whole. */
    private static final Map<String, List<int[]>> INSIDE = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<int[]>> e) {
            return size() > 24;
        }
    });

    /** Groups known to hold no edge at all; forgotten with the world. */
    private static final Set<String> CLEAR = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Today's terrain without any fitting, for a block area (z before x, as everywhere in the pipeline). */
    public interface Raw {
        HeightmapData at(int z0, int x0, int z1, int x1);
    }

    private Seam() {
    }

    static void reset() {
        CLEAR.clear();
        INSIDE.clear();
    }

    /** Fits a freshly built tile in place. Called on the inference thread only, so the edge is measured once. */
    public static void fit(HeightmapData tile, int z0, int x0, int z1, int x1, Raw raw) {
        WorldHistory h = WorldHistory.current();
        if (h == null || h.state.terrainLand.isEmpty()) return;
        try {
            List<int[]> groups = new ArrayList<>();
            boolean differs = false;
            int size = GROUP * 16;
            for (int gz = Math.floorDiv(z0 - REACH, size); gz <= Math.floorDiv(z1 + REACH, size); gz++) {
                for (int gx = Math.floorDiv(x0 - REACH, size); gx <= Math.floorDiv(x1 + REACH, size); gx++) {
                    int[] g = group(h, gx, gz, (a, b, c, d) -> a == z0 && b == x0 && c == z1 && d == x1 ? tile : raw.at(a, b, c, d));
                    if (g.length == 0) continue;
                    groups.add(new int[]{gx, gz});
                    groups.add(g);
                    differs |= g.length % RECORD == 0;
                }
            }
            // spots of old land under the tile: {x, z, height difference, biome}
            List<int[]> inside = new ArrayList<>();
            for (int gz = Math.floorDiv(z0, size); gz <= Math.floorDiv(z1 - 1, size); gz++) {
                for (int gx = Math.floorDiv(x0, size); gx <= Math.floorDiv(x1 - 1, size); gx++) {
                    inside.addAll(inside(h, gx, gz, (a, b, c, d) -> a == z0 && b == x0 && c == z1 && d == x1 ? tile : raw.at(a, b, c, d)));
                }
            }
            if (differs || !inside.isEmpty()) blend(tile, z0, x0, z1, x1, groups, inside);
        } catch (RuntimeException e) {
            WorldHistory.LOG.warn("Land at {},{} could not be fitted to the older land beside it: {}", x0, z0, e.toString());
        }
    }

    // ---- measuring the edge ----

    /**
     * The edge in one group: empty for none, a multiple of {@link #RECORD} numbers where the land differs, and otherwise
     * a 1 (padded so that the length can never be such a multiple) with the positions of the edge chunks that match.
     */
    private static int[] group(WorldHistory h, int gx, int gz, Raw raw) {
        String key = gx + "," + gz;
        int[] known = h.state.seams.get(key);
        if (known != null) return known;
        if (CLEAR.contains(key)) return new int[0];
        List<int[]> edge = edge(h, gx * GROUP, gz * GROUP);
        if (edge.isEmpty()) {
            CLEAR.add(key);
            return new int[0];
        }
        int[] g = measure(h, gx, gz, edge, raw);
        h.state.seams.put(key, g);
        h.state.setDirty();
        return g;
    }

    /** What the ground in old land really is, or nothing where today's terrain is the same. */
    private static List<int[]> inside(WorldHistory h, int gx, int gz, Raw raw) {
        Map<String, long[]> land = h.state.terrainLand;
        String key = "in " + gx + "," + gz;
        int[] verdict = h.state.seams.get(key);
        if (verdict != null && verdict[0] == 0) return List.of();
        List<int[]> known = INSIDE.get(key);
        if (known != null) return known;
        List<int[]> all = new ArrayList<>(), probe = new ArrayList<>();
        for (int i = 0; i < GROUP * GROUP; i++) if (LandMap.has(land, gx * GROUP + i % GROUP, gz * GROUP + i / GROUP)) all.add(new int[]{i % GROUP, i / GROUP});
        if (all.isEmpty()) return List.of();
        int size = GROUP * 16, bx = gx * size, bz = gz * size;
        HeightmapData now = raw.at(bz, bx, bz + size, bx + size);
        if (verdict == null) {
            for (int i : PROBE) if (LandMap.has(land, gx * GROUP + i % GROUP, gz * GROUP + i / GROUP)) probe.add(new int[]{i % GROUP, i / GROUP});
            Sample s = sample(h, gx, gz, probe, now);
            if (s.count == 0) s = sample(h, gx, gz, all, now);
            if (s.count == 0) return List.of();
            boolean same = s.flat && s.biomeChunks == 0;
            h.state.seams.put(key, new int[]{same ? 0 : 1});
            h.state.setDirty();
            if (same) return List.of();
        }
        List<int[]> out = new ArrayList<>();
        int[] rec = sample(h, gx, gz, all, now).out;
        for (int at = 0; at < rec.length; at += RECORD) {
            for (int s = 0; s < OldChunk.SAMPLES; s++) {
                int biome = rec[at + 2 + OldChunk.SAMPLES + s];
                if (biome < 0) continue;  // nothing was found there
                out.add(new int[]{bx + rec[at] % GROUP * 16 + OldChunk.AT[s & 3], bz + rec[at] / GROUP * 16 + OldChunk.AT[s >> 2], rec[at + 2 + s], biome});
            }
        }
        INSIDE.put(key, out);
        return out;
    }

    /** The finished chunks in a group that touch land which is not finished. */
    private static List<int[]> edge(WorldHistory h, int cx0, int cz0) {
        Map<String, long[]> land = h.state.terrainLand;
        int n = GROUP + 2 * BELT, ox = cx0 - BELT, oz = cz0 - BELT;
        boolean[] there = new boolean[n * n], finished = new boolean[n * n];
        boolean any = false, all = true;
        for (int i = 0; i < n * n; i++) {
            there[i] = LandMap.has(land, ox + i % n, oz + i / n);
            any |= there[i];
            all &= there[i];
        }
        if (!any || all) return List.of();
        // from the rim inward: a half-made chunk is new land like the empty space behind it
        Set<Integer> ask = new HashSet<>();
        for (int i = 0; i < n * n; i++) if (!there[i]) for (int j : around(i, n)) if (there[j]) ask.add(j);
        while (!ask.isEmpty()) {
            Map<Integer, CompletableFuture<Optional<WorldHistory.Seen>>> asked = new HashMap<>();
            for (int i : ask) asked.put(i, h.look(ox + i % n, oz + i / n));
            Set<Integer> next = new HashSet<>();
            for (var e : asked.entrySet()) {
                int i = e.getKey();
                if (e.getValue().join().map(WorldHistory.Seen::terrain).orElse(false)) {
                    finished[i] = true;
                    continue;
                }
                there[i] = false;
                // it will be finished by today's generator, so it never counts as old again
                LandMap.clear(land, ox + i % n, oz + i / n);
                h.state.setDirty();
                for (int j : around(i, n)) if (there[j] && !finished[j]) next.add(j);
            }
            ask = next;
        }
        List<int[]> out = new ArrayList<>();
        for (int z = 0; z < GROUP; z++) for (int x = 0; x < GROUP; x++) {
            if (finished[(z + BELT) * n + x + BELT]) out.add(new int[]{x, z});
        }
        return out;
    }

    private static int[] around(int i, int n) {
        int x = i % n, z = i / n;
        return java.util.stream.IntStream.of(x > 0 ? i - 1 : -1, x < n - 1 ? i + 1 : -1, z > 0 ? i - n : -1, z < n - 1 ? i + n : -1)
                .filter(j -> j >= 0).toArray();
    }

    /** Old chunks compared with today's terrain; {@code out} holds one {@link #RECORD} for each. */
    private record Sample(int[] out, int count, int same, int median, int biomeChunks, boolean flat) {
    }

    private static Sample sample(WorldHistory h, int gx, int gz, List<int[]> which, HeightmapData now) {
        List<CompletableFuture<Optional<OldChunk>>> chunks = new ArrayList<>();
        int[] out = new int[which.size() * RECORD];
        int count = 0, same = 0, biomeChunks = 0;
        List<Integer> spread = new ArrayList<>();
        for (int k = 0; k < which.size(); k++) {
            int[] c = which.get(k);
            int at = k * RECORD;
            out[at] = c[1] * GROUP + c[0];
            Arrays.fill(out, at + 2 + OldChunk.SAMPLES, at + RECORD, -1);
            // a few dozen at a time, so that a whole group of unpacked chunks never sits in memory
            for (int next = chunks.size(); next < Math.min(which.size(), k + 32); next++) {
                chunks.add(h.read(gx * GROUP + which.get(next)[0], gz * GROUP + which.get(next)[1]));
            }
            Optional<OldChunk> old = chunks.set(k, null).join();
            if (old.isEmpty() || !old.get().hasTerrain()) continue;
            int[] ground = old.get().ground();
            String[] biome = old.get().surfaceBiomes(ground);
            int other = 0, asked = 0;
            for (int s = 0; s < OldChunk.SAMPLES; s++) {
                if (ground[s] == OldChunk.NO_GROUND) continue;
                int lx = c[0] * 16 + OldChunk.AT[s & 3], lz = c[1] * 16 + OldChunk.AT[s >> 2];
                int d = ground[s] - HeightConverter.convertToMinecraftHeight(now.heightmap[lz][lx]);
                out[at + 2 + s] = d;
                spread.add(d);
                count++;
                if (Math.abs(d) <= SAME) same++;
                if (biome[s] == null) continue;
                String today = h.biomes.keyOf(now.biomeIds[lz & ~3][lx & ~3]);
                out[at + 2 + OldChunk.SAMPLES + s] = h.biomes.indexOf(biome[s]);
                asked++;
                if (!biome[s].equals(today)) other++;
            }
            if (asked > 0 && 2 * other > asked) {
                out[at + 1] = 1;
                biomeChunks++;
            }
        }
        spread.sort(null);
        int median = spread.isEmpty() ? 0 : spread.get(spread.size() / 2);
        boolean flat = count == 0 || Math.abs(median) <= SAME && 2 * same >= count;
        return new Sample(out, count, same, median, biomeChunks, flat);
    }

    private static int[] measure(WorldHistory h, int gx, int gz, List<int[]> edge, Raw raw) {
        int size = GROUP * 16, bx = gx * size, bz = gz * size;
        Sample m = sample(h, gx, gz, edge, raw.at(bz, bx, bz + size, bx + size));
        int[] out = m.out;
        int count = m.count, same = m.same, median = m.median, biomeChunks = m.biomeChunks;
        boolean flat = m.flat;
        WorldHistory.LOG.info("Edge of older land around {},{}: {} chunks, {} of {} spots match today's terrain (median {} blocks), {} chunks with other biomes{}",
                bx + size / 2, bz + size / 2, edge.size(), same, count, median, biomeChunks,
                flat && biomeChunks == 0 ? "; nothing to fit" : "; new land is fitted to it");
        if (flat && biomeChunks == 0) {
            int[] match = new int[1 + edge.size() + ((1 + edge.size()) % RECORD == 0 ? 1 : 0)];
            Arrays.fill(match, -1);
            match[0] = 1;
            for (int k = 0; k < edge.size(); k++) match[1 + k] = out[k * RECORD];
            return match;
        }
        for (int k = 0; k < edge.size(); k++) calm(out, k * RECORD + 2, flat);
        return out;
    }

    /** Takes single odd spots (a ravine, a hut's cellar, a boulder) out of a chunk's 16 differences. */
    private static void calm(int[] out, int at, boolean flat) {
        int[] d = Arrays.copyOfRange(out, at, at + OldChunk.SAMPLES), near = new int[9];
        for (int s = 0; s < OldChunk.SAMPLES; s++) {
            int n = 0;
            for (int z = Math.max(0, (s >> 2) - 1); z <= Math.min(3, (s >> 2) + 1); z++)
                for (int x = Math.max(0, (s & 3) - 1); x <= Math.min(3, (s & 3) + 1); x++) near[n++] = d[z * 4 + x];
            Arrays.sort(near, 0, n);
            int m = near[n / 2];
            // keep the exact value unless it stands out from everything around it
            int v = d[s] < near[0 + (n > 4 ? 1 : 0)] || d[s] > near[n - 1 - (n > 4 ? 1 : 0)] ? m : d[s];
            out[at + s] = flat || Math.abs(v) <= SAME ? 0 : v;
        }
    }

    // ---- bending new land ----

    private static void blend(HeightmapData tile, int z0, int x0, int z1, int x1, List<int[]> groups, List<int[]> inside) {
        // every spot along the edge near this tile: x, z, height difference, biome, whether the biome runs on
        List<int[]> spots = new ArrayList<>();
        for (int i = 0; i < groups.size(); i += 2) {
            int bx = groups.get(i)[0] * GROUP * 16, bz = groups.get(i)[1] * GROUP * 16;
            int[] g = groups.get(i + 1);
            boolean full = g.length % RECORD == 0;
            for (int at = full ? 0 : 1; at < g.length; at += full ? RECORD : 1) {
                if (g[at] < 0) continue;
                int cx = bx + g[at] % GROUP * 16, cz = bz + g[at] / GROUP * 16;
                if (cx + 15 < x0 - REACH || cx > x1 + REACH || cz + 15 < z0 - REACH || cz > z1 + REACH) continue;
                for (int s = 0; s < OldChunk.SAMPLES; s++) {
                    spots.add(new int[]{cx + OldChunk.AT[s & 3], cz + OldChunk.AT[s >> 2], full ? g[at + 2 + s] : 0,
                            full ? g[at + 2 + OldChunk.SAMPLES + s] : -1, full ? g[at + 1] : 0});
                }
            }
        }
        boolean any = false;
        for (int[] s : spots) any |= s[2] != 0 || s[4] != 0;
        if (!any && inside.isEmpty()) return;
        // chunks of old land, each with its own spots and its neighbours'
        Map<Long, List<int[]>> old = new HashMap<>();
        Set<Long> there = new HashSet<>();
        for (int[] s : inside) {
            there.add(ChunkPos.pack(s[0] >> 4, s[1] >> 4));
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                old.computeIfAbsent(ChunkPos.pack((s[0] >> 4) + dx, (s[1] >> 4) + dz), k -> new ArrayList<>()).add(s);
            }
        }
        int H = z1 - z0, W = x1 - x0;
        // the difference is worked out on a 4 block lattice in world coordinates, so neighbouring tiles agree
        int lx0 = Math.floorDiv(x0, 4), lz0 = Math.floorDiv(z0, 4), lw = Math.floorDiv(x1 - 1, 4) + 2 - lx0, lh = Math.floorDiv(z1 - 1, 4) + 2 - lz0;
        double[] lift = new double[lw * lh];
        int[] nearest = new int[lw * lh], ground = new int[lw * lh];
        java.util.Arrays.fill(ground, -1);
        double[] distance = new double[lw * lh];
        for (int j = 0; j < lh; j++) for (int i = 0; i < lw; i++) {
            int x = (lx0 + i) * 4, z = (lz0 + j) * 4;
            double sum = 0, weight = 0, best = 1e18;
            if (there.contains(ChunkPos.pack(x >> 4, z >> 4))) {
                for (int[] s : old.get(ChunkPos.pack(x >> 4, z >> 4))) {
                    double dx = s[0] - x, dz = s[1] - z, d2 = dx * dx + dz * dz, w = 1 / ((d2 + 0.5) * (d2 + 0.5));
                    if (d2 < best) {
                        best = d2;
                        ground[j * lw + i] = s[3];
                    }
                    sum += w * s[2];
                    weight += w;
                }
                lift[j * lw + i] = sum / weight;
                nearest[j * lw + i] = -1;
                continue;
            }
            int who = -1;
            for (int k = 0; k < spots.size(); k++) {
                int[] s = spots.get(k);
                double dx = s[0] - x, dz = s[1] - z, d2 = dx * dx + dz * dz;
                if (d2 < best) {
                    best = d2;
                    who = k;
                }
                if (d2 >= REACH * REACH) continue;
                double edge = 1 - Math.sqrt(d2) / REACH, w = edge * edge / ((d2 + 3) * (d2 + 3));
                sum += w * s[2];
                weight += w;
            }
            double d = Math.sqrt(best), t = Math.min(1, d / FADE), fade = 1 - t * t * (3 - 2 * t);
            lift[j * lw + i] = weight > 0 ? sum / weight * fade : 0;
            nearest[j * lw + i] = who;
            distance[j * lw + i] = d;
        }
        int scale = WorldScaleManager.getCurrentScale();
        for (int r = 0; r < H; r++) for (int c = 0; c < W; c++) {
            int x = x0 + c, z = z0 + r, i = Math.floorDiv(x, 4) - lx0, j = Math.floorDiv(z, 4) - lz0, k = j * lw + i;
            double fx = Math.floorMod(x, 4) / 4.0, fz = Math.floorMod(z, 4) / 4.0;
            double up = (lift[k] * (1 - fx) + lift[k + 1] * fx) * (1 - fz) + (lift[k + lw] * (1 - fx) + lift[k + lw + 1] * fx) * fz;
            int was = HeightConverter.convertToMinecraftHeight(tile.heightmap[r][c], scale), now = was + (int) Math.round(up);
            if (now != was) tile.heightmap[r][c] = metres(now, scale);
            if (ground[k] >= 0) {
                tile.biomeIds[r][c] = (short) ground[k];
                continue;
            }
            if (nearest[k] < 0) continue;
            int[] near = spots.get(nearest[k]);
            if (near[3] < 0) continue;
            // land lifted out of the sea, or sunk into it, cannot keep a biome made for the other
            boolean shore = was >= 63 != now >= 63;
            double run = BIOME_RUN + BIOME_ROUGH * rough(x >> 2, z >> 2);
            if (shore || near[4] != 0 && distance[k] < run) tile.biomeIds[r][c] = (short) near[3];
        }
    }

    /** Lowest pipeline height in metres that becomes the given block height. */
    static short metres(int y, int scale) {
        int lo = Short.MIN_VALUE, hi = Short.MAX_VALUE;
        while (lo < hi) {
            int mid = Math.floorDiv(lo + hi, 2);
            if (HeightConverter.convertToMinecraftHeight((short) mid, scale) >= y) hi = mid;
            else lo = mid + 1;
        }
        return (short) lo;
    }

    /** Smooth noise from -1 to 1 over a few dozen blocks. */
    private static double rough(int x, int z) {
        return 0.65 * wave(x, z, 6) + 0.35 * wave(x + 977, z - 331, 2);
    }

    private static double wave(int x, int z, int cell) {
        int cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
        double fx = Math.floorMod(x, cell) / (double) cell, fz = Math.floorMod(z, cell) / (double) cell;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        return (value(cx, cz) * (1 - fx) + value(cx + 1, cz) * fx) * (1 - fz) + (value(cx, cz + 1) * (1 - fx) + value(cx + 1, cz + 1) * fx) * fz;
    }

    private static double value(int x, int z) {
        long k = ChunkPos.pack(x, z) * 0x9E3779B97F4A7C15L;
        k = (k ^ k >>> 32) * 0xD6E8FEB86659FD93L;
        return ((k ^ k >>> 32) & 0xFFFF) / 32767.5 - 1;
    }
}
