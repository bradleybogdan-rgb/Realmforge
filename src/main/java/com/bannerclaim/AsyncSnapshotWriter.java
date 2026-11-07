package com.bannerclaim;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Experimental bounded asynchronous output writer for detached, immutable
 * Realmforge simulation snapshots. No Minecraft object may be captured by a
 * submitted supplier. Every save()/SNBT conversion runs on the server thread
 * before this class is called. Only JSON encoding and disk IO run on workers.
 *
 * One daemon worker retains snapshot file order; at most four outstanding
 * writes bound allocations. With saturation the caller waits instead of
 * spawning threads or silently dropping snapshots. Disabled mode reproduces
 * the original synchronous write behavior.
 */
final class AsyncSnapshotWriter implements AutoCloseable {
    private static final int MAX_PENDING = 4;
    private static final ThreadMXBean THREAD_CPU = ManagementFactory.getThreadMXBean();
    private final boolean async;
    private final Semaphore capacity = new Semaphore(MAX_PENDING);
    private final ExecutorService executor;
    private final AtomicReference<Throwable> firstFailure = new AtomicReference<>();
    private final AtomicLong submitted = new AtomicLong();
    private final AtomicLong completed = new AtomicLong();
    private final AtomicLong backgroundCompleted = new AtomicLong();
    private final AtomicLong diskAndJsonNanos = new AtomicLong();
    private final AtomicLong workerCpuNanos = new AtomicLong();
    private final AtomicLong backpressureNanos = new AtomicLong();
    private volatile boolean closed;

    AsyncSnapshotWriter(boolean async) {
        this.async = async;
        executor = async ? Executors.newSingleThreadExecutor(r -> {
            Thread worker = new Thread(r, "realmforge-snapshot-json-io");
            worker.setDaemon(true);
            return worker;
        }) : null;
    }

    static boolean configuredAsync() {
        String option = System.getProperty("realmforge.asyncSnapshotIo");
        if (option == null) option = System.getenv("REALMFORGE_ASYNC_SNAPSHOT_IO");
        return "true".equalsIgnoreCase(option);
    }

    boolean async() { return async; }

    void write(Path path, Supplier<String> detachedJson) {
        Objects.requireNonNull(path);
        Objects.requireNonNull(detachedJson);
        if (closed) throw new IllegalStateException("Snapshot writer has closed");
        checkFailure();
        if (!async) {
            submitted.incrementAndGet();
            execute(path, detachedJson, false);
            checkFailure();
            return;
        }
        long queueStart = System.nanoTime();
        try {
            capacity.acquire();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted waiting for snapshot writer", interrupted);
        }
        backpressureNanos.addAndGet(System.nanoTime() - queueStart);
        try {
            checkFailure();
            submitted.incrementAndGet();
            executor.execute(() -> {
                try {
                    execute(path, detachedJson, true);
                } finally {
                    capacity.release();
                }
            });
        } catch (RuntimeException failure) {
            capacity.release();
            throw failure;
        }
    }

    private void execute(Path path, Supplier<String> detachedJson, boolean background) {
        long started = System.nanoTime();
        long cpuBefore = THREAD_CPU.isCurrentThreadCpuTimeSupported()
                ? THREAD_CPU.getCurrentThreadCpuTime() : -1;
        try {
            String json = detachedJson.get();
            Files.writeString(path, json, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            completed.incrementAndGet();
            if (background) backgroundCompleted.incrementAndGet();
        } catch (Throwable failure) {
            firstFailure.compareAndSet(null, failure);
        } finally {
            diskAndJsonNanos.addAndGet(System.nanoTime() - started);
            if (background && cpuBefore >= 0) {
                long after = THREAD_CPU.getCurrentThreadCpuTime();
                if (after >= cpuBefore) workerCpuNanos.addAndGet(after - cpuBefore);
            }
        }
    }

    /** Wait for all previously enqueued snapshots; never return a partial dump. */
    void drain() {
        if (async) {
            boolean acquired = false;
            try {
                capacity.acquire(MAX_PENDING);
                acquired = true;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted draining snapshot writer", interrupted);
            } finally {
                if (acquired) capacity.release(MAX_PENDING);
            }
        }
        checkFailure();
    }

    Map<String, Object> stats() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", async ? "async_one_worker" : "sync_main_thread");
        result.put("maxOutstanding", async ? MAX_PENDING : 0);
        result.put("submitted", submitted.get());
        result.put("completed", completed.get());
        result.put("backgroundCompleted", backgroundCompleted.get());
        result.put("outstanding", submitted.get() - completed.get());
        result.put("jsonAndDiskMs", diskAndJsonNanos.get() / 1_000_000.0);
        result.put("workerCpuMs", workerCpuNanos.get() / 1_000_000.0);
        result.put("submissionBackpressureMs", backpressureNanos.get() / 1_000_000.0);
        result.put("error", firstFailure.get() == null ? null : firstFailure.get().toString());
        return result;
    }

    private void checkFailure() {
        Throwable failure = firstFailure.get();
        if (failure != null) throw new IllegalStateException("Snapshot writing failed", failure);
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        RuntimeException pending = null;
        try {
            drain();
        } catch (RuntimeException failure) {
            pending = failure;
        } finally {
            if (executor != null) {
                executor.shutdown();
                try {
                    if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
                        executor.shutdownNow();
                        throw new IllegalStateException("Snapshot writer failed to stop in 60 seconds");
                    }
                } catch (InterruptedException interrupted) {
                    executor.shutdownNow();
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted shutting down snapshot writer", interrupted);
                }
            }
        }
        if (pending != null) throw pending;
    }
}
