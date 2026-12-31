package com.github.xandergos.terraindiffusionmc.continuity;

import com.github.xandergos.terraindiffusionmc.mixin.IOWorkerAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.channels.ClosedChannelException;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Reads chunks as they are on disk without any help from the threads that make chunks.
 *
 * <p>The usual way ({@code ChunkMap.read}) must not be used while terrain is being made. Every chunk worker may be waiting
 * for the terrain tile that needs the old chunk, and the usual way needs a worker: C2ME unpacks each chunk it reads on
 * one, behind all other work, and both C2ME and Minecraft hold back reads for a chunk being saved, which a worker does.
 * So that wait never ended. Here the region files are read directly, on threads that do nothing else. A save still under
 * way is not seen, which is right: the chunk as it was before is what is asked for.
 */
public final class SavedChunks {
    /** Something that owns the region files in use; put on C2ME's storage thread by a mixin. */
    public interface Holder {
        RegionFileStorage terrainDiffusion$regions();
    }

    /** The chunk may well be there, but it could not be had now. Never a reason to take it for missing. */
    static final class NotNow extends RuntimeException {
        NotNow(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Only for a storage mod that is not known here: how long to wait for the usual way. */
    private static final int FOREIGN_SECONDS = 30;
    private static final int THREADS = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 4);
    private static final ThreadPoolExecutor READERS = new ThreadPoolExecutor(THREADS, THREADS, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
        Thread t = new Thread(r, "TTD old chunk reader");
        t.setDaemon(true);
        return t;
    });

    static {
        READERS.allowCoreThreadTimeOut(true);
    }

    private final ServerLevel level;
    private final @Nullable RegionFileStorage regions;

    SavedChunks(ServerLevel level) {
        this.level = level;
        Object worker = level.getChunkSource().chunkMap.chunkScanner();
        this.regions = regions(worker);
        if (regions == null) {
            WorldHistory.LOG.warn("Unknown chunk storage {}; old chunks are read the slow way", worker.getClass().getName());
        }
    }

    private static @Nullable RegionFileStorage regions(Object worker) {
        if (worker.getClass() == IOWorker.class) return ((IOWorkerAccessor) worker).terrainDiffusion$storage();
        // C2ME's worker extends Minecraft's, whose own region files then lie idle: look for the ones behind it.
        try {
            for (Field f : worker.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                if (f.get(worker) instanceof Holder h) return h.terrainDiffusion$regions();
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            WorldHistory.LOG.debug("No region files behind {}", worker.getClass().getName(), e);
        }
        return null;
    }

    /** The saved chunk, or empty if there is none or it is damaged. Fails with {@link NotNow} if that cannot be told. */
    CompletableFuture<Optional<CompoundTag>> read(int chunkX, int chunkZ) {
        ChunkPos pos = new ChunkPos(chunkX, chunkZ);
        if (regions != null) return CompletableFuture.supplyAsync(() -> load(pos), READERS);
        return level.getChunkSource().chunkMap.read(pos).orTimeout(FOREIGN_SECONDS, TimeUnit.SECONDS).exceptionally(e -> {
            Throwable cause = e instanceof java.util.concurrent.CompletionException && e.getCause() != null ? e.getCause() : e;
            if (cause instanceof java.util.concurrent.TimeoutException || cause instanceof CancellationException) throw notNow(pos, cause);
            return damaged(pos, cause);
        });
    }

    private Optional<CompoundTag> load(ChunkPos pos) {
        for (int attempt = 1; ; attempt++) {
            try {
                return Optional.ofNullable(regions.read(pos));
            } catch (ClosedChannelException e) {
                // Only so many region files stay open; this one was closed to make room between finding and reading it.
                if (attempt == 5) throw notNow(pos, e);
            } catch (IOException | RuntimeException e) {
                return damaged(pos, e);
            }
        }
    }

    private static NotNow notNow(ChunkPos pos, Throwable cause) {
        return new NotNow("old chunk " + pos.x() + "," + pos.z() + " could not be read in time (" + cause + ")", cause);
    }

    private static Optional<CompoundTag> damaged(ChunkPos pos, Throwable cause) {
        WorldHistory.LOG.warn("Old chunk {},{} could not be read: {}", pos.x(), pos.z(), cause.toString());
        return Optional.empty();
    }
}
