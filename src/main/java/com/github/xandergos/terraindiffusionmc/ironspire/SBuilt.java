package com.github.xandergos.terraindiffusionmc.ironspire;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;

import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * An Ironspire in its parts. It is several million blocks, so each part is drawn by itself when the first chunk it touches
 * is made, split by chunk, and kept while memory allows. Where parts overlap the later one counts.
 */
final class SBuilt {
    private static final Map<Long, SBuilt> CACHE = new ConcurrentHashMap<>();

    /** A part and the area it may draw in (plan coordinates). */
    static final class Part {
        final String name;
        final int u0, v0, u1, v1;
        private final Consumer<SCanvas> draw;
        private SoftReference<Drawn> drawn = new SoftReference<>(null);

        private Part(String name, int u0, int v0, int u1, int v1, Consumer<SCanvas> draw) {
            this.name = name;
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
            this.draw = draw;
        }

        SCanvas canvas(SPlan p) {
            SCanvas c = new SCanvas(p);
            draw.accept(c);
            return c;
        }

        private synchronized Drawn get(SPlan p) {
            Drawn d = drawn.get();
            if (d == null) drawn = new SoftReference<>(d = new Drawn(canvas(p)));
            return d;
        }
    }

    /** The blocks of a part. */
    static final class Drawn {
        final String[] palette;
        final List<SCanvas.Being> beings;
        /** Per chunk: y + 2048, x, z, id and flags packed into longs, lowest first. */
        private final Map<Long, long[]> chunks = new HashMap<>();

        private Drawn(SCanvas c) {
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

        long[] chunkAt(int cx, int cz) {
            return chunks.get(chunk(cx, cz));
        }
    }

    final SPlan p;
    final List<Part> parts = new ArrayList<>();
    private volatile List<SCanvas.Being> beings;

    private SBuilt(SPlan p) {
        this.p = p;
        int R = SPlan.RING_OUT + 2, in = SPlan.RING_IN;
        part("caverns", -400, -450, 400, 200, SDeep::build);
        part("roads", -in, -in, in, SPlan.LEVEL, SGrounds::roads);
        part("gardens", -in, -in, in, in, SGrounds::gardens);
        part("vents", -in, -in, in, in, SGrounds::vents);
        yard(0, SGrounds::camp);
        yard(1, SGrounds::drill);
        yard(2, SGrounds::siege);
        yard(3, SGrounds::pens);
        yard(4, SGrounds::arena);
        yard(5, SGrounds::ruins);
        for (int i = 0; i < SGrounds.DOMES.length; i++) {
            int k = i;
            int[] d = SGrounds.DOMES[i];
            part("dome", d[0] - 11, d[1] - 11, d[0] + 11, d[1] + 11, c -> SGrounds.dome(c, k));
        }
        for (int n = 0; n < SWall.PIECES; n++) {
            int k = n;
            int[] b = SWall.bounds(2 * Math.PI * n / SWall.PIECES, 2 * Math.PI * (n + 1) / SWall.PIECES);
            part("ring wall", b[0] - 6, b[1] - 6, b[2] + 6, b[3] + 6, c -> SWall.piece(c, k));
        }
        part("gatehouse", -SWall.GATE_W - 2, SWall.GATE_IN - 3, SWall.GATE_W + 2, R + 12, SWall::gate);
        part("white hand", -40, 500, 0, 530, SWall::stoneHand);
        part("tower", -STower.DAIS - 2, -STower.DAIS - 2, STower.DAIS + 2, STower.DAIS + 2, STower::build);
    }

    private void part(String name, int u0, int v0, int u1, int v1, Consumer<SCanvas> draw) {
        parts.add(new Part(name, u0, v0, u1, v1, draw));
    }

    private void yard(int i, Consumer<SCanvas> draw) {
        int[] y = SGrounds.YARDS[i];
        part("yard " + i, y[0] - 80, y[1] - 80, y[0] + 80, y[1] + 80, draw);
    }

    private static long chunk(int cx, int cz) {
        return (long) cx << 32 ^ cz & 0xFFFFFFFFL;
    }

    static SBuilt get(SPlan p) {
        if (CACHE.size() > 16) CACHE.clear();
        return CACHE.computeIfAbsent(p.key(), k -> new SBuilt(p));
    }

    /** The parts that reach into a chunk, in the order they are built. */
    List<Drawn> at(int cx, int cz) {
        int x = cx * 16, z = cz * 16, u0 = Integer.MAX_VALUE, v0 = u0, u1 = Integer.MIN_VALUE, v1 = u1;
        for (int k = 0; k < 4; k++) {
            int u = p.u(x + (k & 1) * 15, z + (k >> 1) * 15), v = p.v(x + (k & 1) * 15, z + (k >> 1) * 15);
            u0 = Math.min(u0, u);
            u1 = Math.max(u1, u);
            v0 = Math.min(v0, v);
            v1 = Math.max(v1, v);
        }
        List<Drawn> out = new ArrayList<>();
        for (Part q : parts) if (q.u0 <= u1 && q.u1 >= u0 && q.v0 <= v1 && q.v1 >= v0) out.add(q.get(p));
        return out;
    }

    /** Everybody who belongs here, in an order that never changes. The first time this draws the whole fortress. */
    List<SCanvas.Being> beings() {
        List<SCanvas.Being> b = beings;
        if (b != null) return b;
        synchronized (this) {
            if (beings == null) {
                List<SCanvas.Being> all = new ArrayList<>();
                for (Part q : parts) {
                    Drawn d = q.drawn.get();
                    all.addAll(d != null ? d.beings : q.canvas(p).beings);
                }
                beings = List.copyOf(all);
            }
            return beings;
        }
    }
}
