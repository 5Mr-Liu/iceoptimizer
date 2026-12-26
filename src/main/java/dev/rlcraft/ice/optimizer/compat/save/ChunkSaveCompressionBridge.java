package dev.rlcraft.ice.optimizer.compat.save;

import dev.rlcraft.ice.optimizer.FatalErrors;
import dev.rlcraft.ice.optimizer.OptimizationModule;
import dev.rlcraft.ice.optimizer.bridge.OptimizerBridge;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.storage.RegionFile;
import net.minecraft.world.chunk.storage.RegionFileCache;

/**
 * Bounded post-snapshot chunk compression pipeline. NBT construction and all
 * RegionFile writes remain on vanilla's original threads and in original map
 * order; only pure serialization/Deflate work runs concurrently.
 */
public final class ChunkSaveCompressionBridge {
    private static final int MODULE = OptimizationModule.VANILLA_CHUNK_COMPRESSION.ordinal();
    private static final int COMPRESSION_BUFFER_BYTES = 64 * 1024;
    private static final int MAX_COMPRESSED_CHUNK_BYTES = 16 * 1024 * 1024;
    private static final int MAX_TRACKED_TASKS = 128;
    private static final int QUEUE_CAPACITY = 64;
    private static final int INITIAL_COMPRESSION_WORKERS = 1;
    private static final int MAX_COMPRESSION_WORKERS = 4;
    private static final Object LOCK = new Object();
    private static final IdentityHashMap<NBTTagCompound, CompressionTask> TASKS =
        new IdentityHashMap<NBTTagCompound, CompressionTask>();
    private static final AtomicLong RESULT_BYTES = new AtomicLong();
    private static final AtomicBoolean ACTIVATED = new AtomicBoolean();
    private static final AdaptiveWorkerPolicy WORKER_POLICY =
        new AdaptiveWorkerPolicy();
    private static final ThreadLocal<DeflaterHolder> DEFLATERS =
        new ThreadLocal<DeflaterHolder>() {
            @Override protected DeflaterHolder initialValue() {
                return new DeflaterHolder();
            }
        };
    private static volatile ThreadPoolExecutor executor;
    private static long generation = 1L;

    private ChunkSaveCompressionBridge() {
    }

    /** Forge and Fermium's MC-119971 redirect both publish into this one per-loader map. */
    public static ConcurrentMap<Object, Object> newPendingMap() {
        return new PendingMap();
    }

    private static final class PendingMap extends ConcurrentHashMap<Object, Object> {
        private static final long serialVersionUID = 1L;

        @Override public synchronized Object put(Object position, Object value) {
            if (value == null) throw new NullPointerException("snapshot");
            NBTTagCompound previous = (NBTTagCompound) get(position);
            if (previous == null) return publish(this, position, value);
            if (previous == value) return previous;

            // A worker that has not started can take the newest version in place.
            // Once it starts, stop speculating on this hot key. The final snapshot
            // uses the regular writer when polled. Never retarget a claimed write.
            NBTTagCompound snapshot = (NBTTagCompound) value;
            CompressionTask reused = replaceQueued(previous, snapshot);
            try {
                return super.put(position, snapshot);
            } catch (Throwable failure) {
                if (reused != null) cancel(snapshot, reused);
                throw failure;
            }
        }

        Object putFirst(Object position, Object value) {
            return super.put(position, value);
        }
    }

    private static CompressionTask replaceQueued(NBTTagCompound previous, NBTTagCompound latest) {
        CompressionTask old;
        synchronized (LOCK) {
            old = TASKS.remove(previous);
            if (old == null) return null;
            if (OptimizerBridge.isEnabled(MODULE) && !TASKS.containsKey(latest) && old.retarget(latest)) {
                TASKS.put(latest, old);
                return old;
            }
        }
        old.discard();
        return null;
    }

    /** Registers ownership before vanilla makes the snapshot visible to FILE_IO. */
    public static Object publish(Map<Object, Object> pending, Object position, Object value) {
        NBTTagCompound snapshot = (NBTTagCompound) value;
        CompressionTask task = register(snapshot);
        Object previous;
        try {
            // Only publication and retirement share this short critical section.
            // Neither compression nor the region write can block the producer.
            synchronized (pending) {
                previous = pending instanceof PendingMap
                    ? ((PendingMap) pending).putFirst(position, snapshot)
                    : pending.put(position, snapshot);
            }
        } catch (Throwable error) {
            cancel(snapshot, task);
            throw error;
        }
        if (previous != snapshot && previous instanceof NBTTagCompound) {
            cancel((NBTTagCompound) previous, null);
        }
        submit(task);
        return previous;
    }

    /** A newer, even byte-for-byte equal, snapshot may already own this position. */
    public static void retire(Map<?, ?> pending, Object position, Object written) {
        synchronized (pending) {
            if (pending.get(position) == written) pending.remove(position);
        }
    }

    /** Loading a queued chunk must not hand the writer's arrays to mutable game state. */
    public static NBTTagCompound copyForLoad(NBTTagCompound snapshot) {
        return snapshot == null ? null : snapshot.copy();
    }

    /** Also used by isolated pipeline tests; production registers through publish. */
    public static void schedule(NBTTagCompound snapshot) {
        submit(register(snapshot));
    }

    private static CompressionTask register(NBTTagCompound snapshot) {
        if (snapshot == null || !OptimizerBridge.isEnabled(MODULE)) return null;
        synchronized (LOCK) {
            if (TASKS.containsKey(snapshot) || TASKS.size() >= MAX_TRACKED_TASKS) return null;
            CompressionTask task = new CompressionTask(snapshot, generation);
            TASKS.put(snapshot, task);
            return task;
        }
    }

    private static void submit(CompressionTask task) {
        if (task == null || task.discarded) return;
        try {
            ThreadPoolExecutor pool;
            synchronized (LOCK) {
                // A pause/reset can land between registration and the pending map put.
                pool = task.taskGeneration == generation && OptimizerBridge.isEnabled(MODULE)
                    ? ensureExecutorLocked() : null;
            }
            if (pool == null) {
                cancel(task.snapshot, task);
                return;
            }
            pool.execute(task);
            observeExecutor(false, false);
        } catch (RejectedExecutionException saturated) {
            cancel(task.snapshot, task);
        } catch (Throwable error) {
            cancel(task.snapshot, task);
            FatalErrors.rethrowIfFatal(error);
            OptimizerBridge.failure(MODULE, error);
        }
    }

    private static void cancel(NBTTagCompound snapshot, CompressionTask expected) {
        CompressionTask task;
        synchronized (LOCK) {
            task = TASKS.get(snapshot);
            if (task != null && (expected == null || expected == task)) TASKS.remove(snapshot);
            else task = expected;
            ThreadPoolExecutor pool = executor;
            if (task != null && pool != null) pool.remove(task);
        }
        if (task != null) task.discard();
    }

    /**
     * Runs on vanilla's save consumer, including explicit synchronous flush.
     * Writes retain AnvilChunkLoader's original order.
     */
    public static boolean tryWrite(java.io.File saveDirectory, ChunkPos position,
                                   NBTTagCompound snapshot) {
        if (saveDirectory == null || position == null || snapshot == null) return false;
        CompressionTask task;
        synchronized (LOCK) {
            task = TASKS.remove(snapshot);
        }
        if (task == null) return false;
        CompressedResult result = null;
        boolean written = false;
        try {
            boolean waitedForCompression = !task.isDone();
            task.await();
            observeExecutor(waitedForCompression, false);
            result = task.takeResult();
            if (result == null) return false;
            RegionFile region = RegionFileCache.createOrLoadRegionFile(
                saveDirectory, position.x, position.z);
            if (!(region instanceof RegionFileRawWriteAccessor)) return false;
            ((RegionFileRawWriteAccessor) region).ice$writeCompressed(
                position.x & 31, position.z & 31, result.bytes, result.length);
            written = true;
            if (!ACTIVATED.get() && ACTIVATED.compareAndSet(false, true)) {
                OptimizerBridge.activate(MODULE,
                    "区块 NBT 已在有界专用 Worker 并行压缩，并由原 FILE_IO 顺序写盘");
            }
            OptimizerBridge.success(MODULE);
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (RuntimeException | LinkageError error) {
            // A failed optional path must leave the original writer a chance to save.
            // Do not replay an already completed write if only telemetry failed.
            FatalErrors.rethrowIfFatal(error);
            OptimizerBridge.failure(MODULE, error);
            return written;
        } catch (Error error) {
            OptimizerBridge.failure(MODULE, error);
            throw error;
        } finally {
            if (result != null) result.release();
            task.discard();
        }
    }

    /** RegionFile fallback path: same zlib format, reusable native Deflater. */
    public static OutputStream createDeflaterStream(OutputStream output) {
        if (output == null) throw new NullPointerException("output");
        if (!OptimizerBridge.isEnabled(MODULE)) return new DeflaterOutputStream(output);
        try {
            return pooledDeflaterStream(output);
        } catch (Throwable error) {
            OptimizerBridge.failure(MODULE, error);
            return new DeflaterOutputStream(output);
        }
    }

    /** Invalidates optional work without changing vanilla's pending-save map. */
    public static void reset() {
        CompressionTask[] discarded;
        synchronized (LOCK) {
            generation++;
            discarded = TASKS.values().toArray(new CompressionTask[TASKS.size()]);
            TASKS.clear();
            WORKER_POLICY.reset();
            ThreadPoolExecutor pool = executor;
            if (pool != null && !pool.isShutdown()) {
                resizeExecutorLocked(pool, INITIAL_COMPRESSION_WORKERS);
            }
        }
        for (CompressionTask task : discarded) task.discard();
    }

    public static void shutdown() {
        reset();
        ThreadPoolExecutor pool;
        synchronized (LOCK) {
            pool = executor;
            executor = null;
        }
        if (pool != null) {
            for (Runnable queued : pool.shutdownNow()) {
                // FILE_IO may have claimed this task from TASKS before it
                // left the executor queue, so reset() could not discard it.
                // shutdownNow() prevents run() from releasing its waiter.
                if (queued instanceof CompressionTask) ((CompressionTask) queued).discard();
            }
        }
    }

    /** F6 stops accepting new work; vanilla still consumes already accepted saves. */
    public static void pause() {
        ThreadPoolExecutor pool;
        synchronized (LOCK) {
            pool = executor;
            executor = null;
        }
        if (pool != null) pool.shutdown();
    }

    static int initialWorkerCountForTest() {
        return INITIAL_COMPRESSION_WORKERS;
    }

    static byte[] compressForTest(NBTTagCompound value) throws IOException {
        CompressedResult result = compress(value);
        try { return Arrays.copyOf(result.bytes, result.length); }
        finally { result.release(); }
    }

    static boolean discardedTaskCompletesForTest() throws InterruptedException {
        CompressionTask task = new CompressionTask(new NBTTagCompound(), generation);
        task.discard();
        return task.completed.await(0L, TimeUnit.NANOSECONDS);
    }

    private static ThreadPoolExecutor ensureExecutorLocked() {
        ThreadPoolExecutor known = executor;
        if (known != null && !known.isShutdown()) return known;
        WORKER_POLICY.reset();
        known = new ThreadPoolExecutor(INITIAL_COMPRESSION_WORKERS,
            MAX_COMPRESSION_WORKERS, 15L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<Runnable>(QUEUE_CAPACITY), new CompressionThreadFactory(),
            new ThreadPoolExecutor.AbortPolicy());
        known.allowCoreThreadTimeOut(true);
        executor = known;
        return known;
    }

    /**
     * Adjusts only from observed work pressure.  Hardware identity, processor
     * count and maximum heap never select a worker tier.
     */
    private static void observeExecutor(boolean fileIoWaited,
                                        boolean rejectedByResultPressure) {
        synchronized (LOCK) {
            ThreadPoolExecutor pool = executor;
            if (pool == null || pool.isShutdown()) return;
            long maximum = maximumResultBytes();
            long retained = RESULT_BYTES.get();
            boolean resultPressure = rejectedByResultPressure
                || retained >= maximum - maximum / 4L;
            int target = WORKER_POLICY.observe(pool.getQueue().size(),
                pool.getActiveCount(), fileIoWaited, resultPressure);
            resizeExecutorLocked(pool, target);
        }
    }

    private static void resizeExecutorLocked(ThreadPoolExecutor pool,
                                             int target) {
        int bounded = Math.max(INITIAL_COMPRESSION_WORKERS,
            Math.min(MAX_COMPRESSION_WORKERS, target));
        if (pool.getCorePoolSize() == bounded) return;
        try {
            pool.setCorePoolSize(bounded);
        } catch (Throwable resizeFailure) {
            FatalErrors.rethrowIfFatal(resizeFailure);
            WORKER_POLICY.forceTarget(pool.getCorePoolSize());
            OptimizerBridge.failure(MODULE, resizeFailure);
        }
    }

    private static CompressedResult compress(NBTTagCompound snapshot) throws IOException {
        ChunkOutput bytes = new ChunkOutput();
        try {
            PooledDeflaterOutputStream compressed = pooledDeflaterStream(bytes);
            try (DataOutputStream data = new DataOutputStream(
                new BorrowedBufferedOutputStream(compressed, compressed.inputBuffer()))) {
                CompressedStreamTools.write(snapshot, data);
            }
            return bytes.takeResult();
        } finally {
            bytes.release();
        }
    }

    private static PooledDeflaterOutputStream pooledDeflaterStream(OutputStream output) {
        DeflaterHolder holder = DEFLATERS.get();
        if (holder.deflater == null) holder.deflater = new Deflater();
        DeflaterLease lease;
        if (!holder.inUse) {
            holder.inUse = true;
            lease = new DeflaterLease(holder, holder.deflater, false);
        } else {
            lease = new DeflaterLease(null, new Deflater(), true);
        }
        try {
            return new PooledDeflaterOutputStream(output, lease);
        } catch (Throwable error) {
            Throwable failure = error;
            try { lease.release(); }
            catch (Throwable cleanupFailure) {
                failure = appendFailure(failure, cleanupFailure);
            }
            rethrowUnchecked(failure);
            return null;
        }
    }

    static OutputStream pooledStreamForTest(OutputStream output,
                                            Deflater deflater) {
        return new PooledDeflaterOutputStream(output,
            new DeflaterLease(null, deflater, true));
    }

    private static Throwable appendFailure(Throwable first, Throwable next) {
        if (first == null) return next;
        Throwable nextFatal = FatalErrors.findFatal(next);
        if (nextFatal != null && FatalErrors.findFatal(first) == null) {
            if (nextFatal != first) nextFatal.addSuppressed(first);
            return nextFatal;
        }
        if (next != null && first != next) first.addSuppressed(next);
        return first;
    }

    private static void rethrowUnchecked(Throwable failure) {
        FatalErrors.rethrowIfFatal(failure);
        if (failure instanceof RuntimeException) {
            throw (RuntimeException) failure;
        }
        if (failure instanceof Error) throw (Error) failure;
        throw new IllegalStateException("chunk compression cleanup failed",
            failure);
    }

    private static void throwCloseFailure(Throwable failure)
        throws IOException {
        FatalErrors.rethrowIfFatal(failure);
        if (failure instanceof IOException) throw (IOException) failure;
        if (failure instanceof RuntimeException) {
            throw (RuntimeException) failure;
        }
        if (failure instanceof Error) throw (Error) failure;
        throw new IOException("chunk compression stream close failed",
            failure);
    }

    private static boolean reserveResultBytes(int bytes) {
        long maximum = maximumResultBytes();
        while (true) {
            long current = RESULT_BYTES.get();
            if (bytes < 0 || current > maximum - bytes) return false;
            if (RESULT_BYTES.compareAndSet(current, current + bytes)) return true;
        }
    }

    private static long maximumResultBytes() {
        return Math.max(32L * 1024L * 1024L,
            Math.min(128L * 1024L * 1024L,
                Runtime.getRuntime().maxMemory() / 32L));
    }

    private static final class CompressionTask implements Runnable {
        private volatile NBTTagCompound snapshot;
        private final long taskGeneration;
        private final CountDownLatch completed = new CountDownLatch(1);
        private volatile boolean discarded;
        private volatile CompressedResult result;
        private boolean running;

        private CompressionTask(NBTTagCompound snapshot, long taskGeneration) {
            this.snapshot = snapshot;
            this.taskGeneration = taskGeneration;
        }

        private synchronized boolean retarget(NBTTagCompound latest) {
            if (running || discarded || isDone()) return false;
            snapshot = latest;
            return true;
        }

        @Override public void run() {
            NBTTagCompound value;
            synchronized (this) {
                if (discarded || running || completed.getCount() == 0L) return;
                running = true;
                value = snapshot;
            }
            CompressedResult compressed = null;
            try {
                if (!discarded && value != null) {
                    compressed = compress(value);
                    boolean current;
                    synchronized (LOCK) {
                        current = !discarded && taskGeneration == generation;
                    }
                    synchronized (this) {
                        if (current && !discarded) {
                            result = compressed;
                            compressed = null;
                        }
                    }
                }
            } catch (OutputLimitException expectedLargeChunk) {
                // Oversized chunks and result-budget pressure use the original stream.
            } catch (Throwable error) {
                FatalErrors.rethrowIfFatal(error);
                if (!discarded) OptimizerBridge.failure(MODULE, error);
            } finally {
                if (compressed != null) compressed.release();
                synchronized (this) {
                    snapshot = null;
                    running = false;
                    completed.countDown();
                }
                observeExecutor(false, false);
            }
        }

        private void await() throws InterruptedException {
            completed.await();
        }

        private synchronized CompressedResult takeResult() {
            CompressedResult owned = result;
            result = null;
            return owned;
        }

        private boolean isDone() {
            return completed.getCount() == 0L;
        }

        private synchronized void discard() {
            discarded = true;
            snapshot = null;
            if (result != null) result.release();
            result = null;
            // reset()/shutdown() can remove a queued Runnable before run() gets
            // its finally block. Never strand vanilla's FILE_IO fallback.
            completed.countDown();
        }

    }

    private static final class CompressionThreadFactory implements ThreadFactory {
        private int sequence;
        @Override public synchronized Thread newThread(Runnable runnable) {
            Thread thread = new Thread(new CompressionWorker(runnable),
                "ICE Chunk Compressor " + (++sequence));
            thread.setDaemon(true);
            thread.setPriority(Math.max(Thread.MIN_PRIORITY, Thread.NORM_PRIORITY - 1));
            return thread;
        }
    }

    /** Ensures a timed-out/replaced pool thread does not defer native zlib cleanup to GC. */
    private static final class CompressionWorker implements Runnable {
        private final Runnable delegate;

        private CompressionWorker(Runnable delegate) {
            this.delegate = delegate;
        }

        @Override public void run() {
            Throwable failure = null;
            try {
                delegate.run();
            } catch (Throwable error) {
                failure = error;
            }
            try {
                releaseThreadDeflater();
            } catch (Throwable cleanupFailure) {
                failure = appendFailure(failure, cleanupFailure);
            }
            if (failure != null) rethrowUnchecked(failure);
        }
    }

    private static void releaseThreadDeflater() {
        DeflaterHolder holder = DEFLATERS.get();
        Deflater value = holder.deflater;
        holder.deflater = null;
        holder.inUse = false;
        DEFLATERS.remove();
        if (value != null) value.end();
    }

    /** Hysteretic, bounded queue/consumer-pressure controller. */
    static final class AdaptiveWorkerPolicy {
        private static final int SCALE_UP_SCORE = 8;
        private static final int SCALE_DOWN_SCORE = 24;
        private int targetWorkers = INITIAL_COMPRESSION_WORKERS;
        private int pressureScore;
        private int reliefScore;

        int observe(int queuedTasks, int activeWorkers,
                    boolean fileIoWaited, boolean resultPressure) {
            int queued = Math.max(0, queuedTasks);
            int active = Math.max(0, activeWorkers);
            boolean saturated = queued >= targetWorkers
                && active >= targetWorkers;
            if (resultPressure) {
                pressureScore = 0;
                reliefScore = saturatingAdd(reliefScore, 4,
                    SCALE_DOWN_SCORE);
            } else if (fileIoWaited || saturated) {
                pressureScore = saturatingAdd(pressureScore,
                    fileIoWaited ? 2 : 1, SCALE_UP_SCORE);
                reliefScore = 0;
            } else if (queued == 0) {
                pressureScore = Math.max(0, pressureScore - 1);
                reliefScore = saturatingAdd(reliefScore, 1,
                    SCALE_DOWN_SCORE);
            } else {
                pressureScore = Math.max(0, pressureScore - 1);
                reliefScore = Math.max(0, reliefScore - 1);
            }

            if (pressureScore >= SCALE_UP_SCORE
                && targetWorkers < MAX_COMPRESSION_WORKERS) {
                targetWorkers++;
                pressureScore = 0;
                reliefScore = 0;
            } else if (reliefScore >= SCALE_DOWN_SCORE
                && targetWorkers > INITIAL_COMPRESSION_WORKERS) {
                targetWorkers--;
                pressureScore = 0;
                reliefScore = 0;
            }
            return targetWorkers;
        }

        int targetWorkers() {
            return targetWorkers;
        }

        void reset() {
            targetWorkers = INITIAL_COMPRESSION_WORKERS;
            pressureScore = 0;
            reliefScore = 0;
        }

        void forceTarget(int workers) {
            targetWorkers = Math.max(INITIAL_COMPRESSION_WORKERS,
                Math.min(MAX_COMPRESSION_WORKERS, workers));
            pressureScore = 0;
            reliefScore = 0;
        }

        private static int saturatingAdd(int current, int increment,
                                         int maximum) {
            return current >= maximum - increment
                ? maximum : current + increment;
        }
    }

    private static final class DeflaterHolder {
        private Deflater deflater;
        private boolean inUse;
        private final byte[] outputBuffer = new byte[COMPRESSION_BUFFER_BYTES];
        private final byte[] inputBuffer = new byte[COMPRESSION_BUFFER_BYTES];
    }

    private static final class DeflaterLease {
        private final DeflaterHolder holder;
        private Deflater deflater;
        private final boolean disposable;
        private boolean released;

        private DeflaterLease(DeflaterHolder holder, Deflater deflater, boolean disposable) {
            this.holder = holder;
            this.deflater = deflater;
            this.disposable = disposable;
        }

        private void release() {
            if (released) return;
            released = true;
            Deflater value = deflater;
            deflater = null;
            if (value == null) return;
            if (disposable) {
                value.end();
                return;
            }
            try {
                value.reset();
            } catch (Throwable broken) {
                FatalErrors.rethrowIfFatal(broken);
                try { value.end(); }
                catch (Throwable ignored) {
                    FatalErrors.rethrowIfFatal(ignored);
                }
                holder.deflater = new Deflater();
            } finally {
                holder.inUse = false;
            }
        }
    }

    private static final class PooledDeflaterOutputStream extends DeflaterOutputStream {
        private final DeflaterLease lease;
        private boolean closed;

        private PooledDeflaterOutputStream(OutputStream output, DeflaterLease lease) {
            super(output, lease.deflater, 1);
            this.lease = lease;
            this.buf = lease.holder == null ? new byte[COMPRESSION_BUFFER_BYTES]
                : lease.holder.outputBuffer;
        }

        private byte[] inputBuffer() {
            return lease.holder == null ? new byte[COMPRESSION_BUFFER_BYTES]
                : lease.holder.inputBuffer;
        }

        @Override public void close() throws IOException {
            if (closed) return;
            closed = true;
            Throwable failure = null;
            try {
                super.close();
            }
            catch (Throwable closeFailure) { failure = closeFailure; }
            try { lease.release(); }
            catch (Throwable cleanupFailure) {
                failure = appendFailure(failure, cleanupFailure);
            }
            if (failure != null) throwCloseFailure(failure);
        }
    }

    private static final class BorrowedBufferedOutputStream extends BufferedOutputStream {
        private BorrowedBufferedOutputStream(OutputStream output, byte[] buffer) {
            super(output, 1);
            this.buf = buffer;
        }
    }

    /** Power-of-two output buffers. Idle storage is bounded to 8 * (4+8+16+32+64) KiB. */
    private static final class OutputBuffers {
        static final int MIN_SIZE = 4096;
        private static final int CLASSES = 5;
        @SuppressWarnings("unchecked")
        private static final ArrayBlockingQueue<byte[]>[] FREE = new ArrayBlockingQueue[CLASSES];
        static {
            for (int i = 0; i < CLASSES; i++) FREE[i] = new ArrayBlockingQueue<byte[]>(8);
        }

        private static int index(int size) {
            return Integer.numberOfTrailingZeros(size) - Integer.numberOfTrailingZeros(MIN_SIZE);
        }

        static byte[] acquire(int size) {
            if (!reserveResultBytes(size)) throw new OutputLimitException();
            try {
                int slot = index(size);
                byte[] buffer = slot < CLASSES ? FREE[slot].poll() : null;
                return buffer == null ? new byte[size] : buffer;
            } catch (Throwable failure) {
                RESULT_BYTES.addAndGet(-size);
                throw failure;
            }
        }

        static void release(byte[] buffer) {
            int slot = index(buffer.length);
            if (slot < CLASSES) FREE[slot].offer(buffer);
            RESULT_BYTES.addAndGet(-buffer.length);
        }
    }

    /** Charge only acquired storage, including both arrays during a resize. */
    private static final class ChunkOutput extends OutputStream {
        private byte[] buf = OutputBuffers.acquire(OutputBuffers.MIN_SIZE);
        private int count;

        @Override public void write(int value) {
            ensureCapacityBounded(1);
            buf[count++] = (byte) value;
        }

        @Override public void write(byte[] source, int offset, int length) {
            if (source == null) throw new NullPointerException("source");
            if (offset < 0 || length < 0 || offset > source.length - length) {
                throw new IndexOutOfBoundsException();
            }
            ensureCapacityBounded(length);
            System.arraycopy(source, offset, buf, count, length);
            count += length;
        }

        private void ensureCapacityBounded(int additional) {
            if (additional < 0 || count > MAX_COMPRESSED_CHUNK_BYTES - additional) {
                throw new OutputLimitException();
            }
            int required = count + additional;
            if (required <= buf.length) return;
            int target = Integer.highestOneBit(required - 1) << 1;
            byte[] grown = OutputBuffers.acquire(target);
            System.arraycopy(buf, 0, grown, 0, count);
            OutputBuffers.release(buf);
            buf = grown;
        }

        CompressedResult takeResult() {
            CompressedResult result = new CompressedResult(buf, count);
            buf = null;
            return result;
        }

        void release() {
            if (buf != null) OutputBuffers.release(buf);
        }
    }

    private static final class CompressedResult {
        private final byte[] bytes;
        private final int length;
        private CompressedResult(byte[] bytes, int length) {
            this.bytes = bytes;
            this.length = length;
        }

        private void release() {
            OutputBuffers.release(bytes);
        }
    }

    private static final class OutputLimitException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
