package com.github.xandergos.terraindiffusionmc.underkingdom;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * One generated Underkingdom, split by chunk. Generation takes a fraction of a second and the result is a pure function of
 * the cavern model and the seed, so it is computed once when the first chunk of the structure is built (chunks generate on
 * several threads) and kept for the other chunks; if a chunk is generated in a later session the same result is rebuilt.
 */
public final class KBuilt {
    /** Block positions of one chunk: low byte = local x (4 bits) and z (4 bits), above it y + 2048; values are palette id | flags. */
    public record ChunkData(int[] pos, int[] val) {
    }

    private static final int KEEP = 3;
    private static final Map<Long, CompletableFuture<KBuilt>> CACHE = new LinkedHashMap<>();

    public final String[] palette;
    private final Map<Long, ChunkData> chunks;
    private final List<KCanvas.Being> mobs;

    private KBuilt(String[] palette, Map<Long, ChunkData> chunks, List<KCanvas.Being> mobs) {
        this.palette = palette;
        this.chunks = chunks;
        this.mobs = mobs;
    }

    /** The people that stand in a chunk. */
    List<KCanvas.Being> mobs(int chunkX, int chunkZ) {
        return mobs.stream().filter(m -> m.x() >> 4 == chunkX && m.z() >> 4 == chunkZ).toList();
    }

    public ChunkData chunk(int chunkX, int chunkZ) {
        return chunks.get(((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL));
    }

    public static KBuilt get(KModel m, long seed) {
        long key = (m.cx * 73856093L) ^ (m.cz * 19349663L) ^ (seed * 83492791L) ^ m.f;
        CompletableFuture<KBuilt> f;
        boolean mine = false;
        synchronized (CACHE) {
            f = CACHE.get(key);
            if (f == null) {
                f = new CompletableFuture<>();
                CACHE.put(key, f);
                mine = true;
                while (CACHE.size() > KEEP) {
                    Long oldest = CACHE.keySet().iterator().next();
                    CACHE.remove(oldest);
                }
            }
        }
        if (mine) {
            try {
                f.complete(build(KGen.generate(m, seed)));
            } catch (Throwable t) {
                synchronized (CACHE) {
                    CACHE.remove(key);
                }
                f.completeExceptionally(t);
            }
        }
        return f.join();
    }

    private static final int KEEP_PARTS = 96;
    private static final Map<Long, CompletableFuture<KBuilt>> PARTS = new LinkedHashMap<>(64, 0.75f, true);

    /** One building of a Great Kingdom, generated when a chunk first needs it. */
    static KBuilt part(GPlan plan, int index) {
        long key = plan.key() * 1009 + index;
        CompletableFuture<KBuilt> f;
        boolean mine = false;
        synchronized (PARTS) {
            f = PARTS.get(key);
            if (f == null) {
                PARTS.put(key, f = new CompletableFuture<>());
                mine = true;
                if (PARTS.size() > KEEP_PARTS) PARTS.remove(PARTS.keySet().iterator().next());
            }
        }
        if (mine) {
            try {
                GCanvas c = new GCanvas(plan);
                GPart part = plan.parts.get(index);
                part.build.accept(c);
                GLight.part(c, part.name);
                f.complete(build(c));
            } catch (Throwable t) {
                synchronized (PARTS) {
                    PARTS.remove(key);
                }
                f.completeExceptionally(t);
            }
        }
        return f.join();
    }

    static KBuilt build(KCanvas canvas) {
        Map<Long, List<long[]>> tmp = new HashMap<>();
        canvas.map.forEach((key, val) -> {
            int x = KMap.ux(key), y = KMap.uy(key), z = KMap.uz(key);
            long ck = ((long) (x >> 4) << 32) ^ ((z >> 4) & 0xFFFFFFFFL);
            tmp.computeIfAbsent(ck, k -> new ArrayList<>()).add(new long[]{(long) (y + 2048) << 8 | (x & 15) << 4 | (z & 15), val});
        });
        Map<Long, ChunkData> out = new HashMap<>();
        for (Map.Entry<Long, List<long[]>> e : tmp.entrySet()) {
            List<long[]> l = e.getValue();
            // bottom-up so fills and foundations resolve in a stable order
            l.sort((a, b) -> Long.compare(a[0], b[0]));
            int[] pos = new int[l.size()], val = new int[l.size()];
            for (int i = 0; i < pos.length; i++) {
                pos[i] = (int) l.get(i)[0];
                val[i] = (int) l.get(i)[1];
            }
            out.put(e.getKey(), new ChunkData(pos, val));
        }
        return new KBuilt(canvas.palette.toArray(new String[0]), out, List.copyOf(canvas.mobs));
    }
}
