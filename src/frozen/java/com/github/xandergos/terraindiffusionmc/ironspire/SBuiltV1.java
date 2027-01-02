package com.github.xandergos.terraindiffusionmc.ironspire;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;

import java.lang.ref.SoftReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A finished Ironspire, split by chunk. It takes about a second to draw and is kept while memory allows. */
final class SBuiltV1 {
    private static final Map<Long, Slot> CACHE = new ConcurrentHashMap<>();

    private static final class Slot {
        SoftReference<SBuiltV1> built = new SoftReference<>(null);
    }

    final String[] palette;
    final List<SCanvasV1.Being> beings;
    /** Per chunk: y + 2048, x, z, id and flags packed into longs, lowest first. */
    private final Map<Long, long[]> chunks = new HashMap<>();

    private SBuiltV1(SCanvasV1 c) {
        palette = c.palette.toArray(new String[0]);
        beings = List.copyOf(c.beings);
        Map<Long, LongArrayList> tmp = new HashMap<>();
        for (Long2IntMap.Entry e : c.map.long2IntEntrySet()) {
            long k = e.getLongKey();
            int x = (int) (k >>> 38) - (1 << 25), z = (int) (k >>> 12 & 0x3FFFFFFL) - (1 << 25);
            tmp.computeIfAbsent(chunk(x >> 4, z >> 4), q -> new LongArrayList()).add((k & 0xFFFL) << 40 | (long) (x & 15) << 36 | (long) (z & 15) << 32 | e.getIntValue() & 0xFFFFFFFFL);
        }
        tmp.forEach((k, l) -> {
            long[] a = l.toLongArray();
            LongArrays.quickSort(a);
            chunks.put(k, a);
        });
    }

    private static long chunk(int cx, int cz) {
        return (long) cx << 32 ^ cz & 0xFFFFFFFFL;
    }

    long[] chunkAt(int cx, int cz) {
        return chunks.get(chunk(cx, cz));
    }

    static SCanvasV1 draw(SPlanV1 p) {
        SCanvasV1 c = new SCanvasV1(p);
        SWallV1.build(c);
        SGroundsV1.build(c);
        SDeepV1.build(c);
        STowerV1.build(c);
        return c;
    }

    static SBuiltV1 get(SPlanV1 p) {
        if (CACHE.size() > 16) CACHE.clear();
        Slot s = CACHE.computeIfAbsent(p.key(), k -> new Slot());
        SBuiltV1 b = s.built.get();
        if (b != null) return b;
        synchronized (s) {
            b = s.built.get();
            if (b == null) s.built = new SoftReference<>(b = new SBuiltV1(draw(p)));
            return b;
        }
    }

    /** The finished one, or null when it has to be drawn first. */
    static SBuiltV1 ready(SPlanV1 p) {
        Slot s = CACHE.get(p.key());
        return s == null ? null : s.built.get();
    }
}
