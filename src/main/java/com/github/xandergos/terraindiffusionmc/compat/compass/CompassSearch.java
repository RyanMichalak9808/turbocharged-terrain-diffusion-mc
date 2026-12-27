package com.github.xandergos.terraindiffusionmc.compat.compass;

import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * One search by a compass mod (Nature's Compass, Explorer's Compass) over TTD terrain, run off the
 * server thread.
 *
 * <p>Those mods look for a biome or structure on the server thread, a few milliseconds per tick. That
 * is fine when a biome lookup costs nothing, but in TTD the first lookup in a 256x256 area builds its
 * terrain with the diffusion model, so every step of the search would freeze the server. Here the
 * search first reads the coarse map ({@link LocalTerrainProvider#beginFarLookup}) and then checks the
 * few promising places on the real terrain, all at low priority behind chunk generation. The compass
 * polls {@link #done()} once per tick and shows "searching" meanwhile.</p>
 */
public abstract class CompassSearch<T> {
    static final Logger LOG = LoggerFactory.getLogger("TTD-Compass");
    /** A search gives up (as "not found") after this long, so a hopeless one can't run for hours. */
    static final long BUDGET_NANOS = TimeUnit.MINUTES.toNanos(10);

    /** Searches at once. They mostly wait for terrain, which is built one tile at a time anyway. */
    private static final int THREADS = 4;

    private static final Set<CompassSearch<?>> ACTIVE = ConcurrentHashMap.newKeySet();
    private static final ExecutorService WORKERS = workers();

    private volatile boolean running;
    private volatile boolean cancelled;
    private volatile @Nullable T found;
    protected volatile int radius;
    protected volatile int samples;
    /** Time spent searching; waiting for the server thread to confirm a candidate doesn't count. */
    private long spentNanos;
    private long startedNanos;

    private static ExecutorService workers() {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(THREADS, THREADS, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
            Thread t = new Thread(r, "TTD-Compass-Search");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY + 1);
            return t;
        });
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }

    /** Starts the search, or carries on after the last {@link #result()} turned out not to fit. */
    public final void start() {
        if (running || cancelled) return;
        if (!possible()) {
            found = null;
            return;
        }
        running = true;
        found = null;
        ACTIVE.add(this);
        WORKERS.execute(() -> {
            T result = null;
            startedNanos = System.nanoTime();
            try {
                if (!stopped()) result = LocalTerrainProvider.lowPriority(this::next);
            } catch (Throwable t) {
                if (!cancelled) LOG.warn("Compass search failed: {}", t.toString(), t);
            } finally {
                spentNanos += System.nanoTime() - startedNanos;
                found = cancelled ? null : result;
                ACTIVE.remove(this);
                running = false;
            }
        });
    }

    /** False when a quick look already says the search can't succeed; asked on the server thread. */
    protected boolean possible() {
        return true;
    }

    /** The next match in search order, or null when there is none. Runs on a search thread. */
    protected abstract @Nullable T next();

    protected final boolean stopped() {
        return cancelled || spentNanos + (System.nanoTime() - startedNanos) > BUDGET_NANOS;
    }

    public final boolean done() {
        return !running;
    }

    public final @Nullable T result() {
        return found;
    }

    public final int radius() {
        return radius;
    }

    public final int samples() {
        return samples;
    }

    public final void cancel() {
        cancelled = true;
    }

    /** Ends every search; called when the server stops. */
    public static void cancelAll() {
        for (CompassSearch<?> s : ACTIVE) s.cancel();
    }

    /** Runs {@code work} on the coarse map: terrain not in memory is approximated, never generated. */
    protected static <R> R coarse(java.util.function.Supplier<R> work) {
        LocalTerrainProvider.beginFarLookup();
        try {
            return work.get();
        } finally {
            LocalTerrainProvider.endFarLookup();
        }
    }

    /** Offsets of a square ring, nearest to the centre first. */
    static int[][] ring(int r) {
        if (r == 0) return new int[][]{{0, 0}};
        int[][] out = new int[8 * r][];
        int n = 0;
        for (int d = 0; d <= r; d++) {
            for (int s = -1; s <= 1; s += 2) {
                if (d == 0 && s > 0) continue;
                int a = d * s;
                out[n++] = new int[]{a, -r};
                out[n++] = new int[]{a, r};
                if (d < r) {
                    out[n++] = new int[]{-r, a};
                    out[n++] = new int[]{r, a};
                }
            }
        }
        return out;
    }
}
