package dev.rlcraft.ice.optimizer.render.terrain;

import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;

/** Normal-frame upload slice; task ownership and priority stay with the dispatcher. */
public final class NativeTerrainChunkScheduler {
    private static final long MAX_UPLOAD_SLICE_NANOS = 2_000_000L;
    private static final long SATURATED_SLICE_NANOS = 250_000L;

    private NativeTerrainChunkScheduler() { }

    public static long uploadDeadline(ChunkRenderDispatcher dispatcher, long frameDeadline) {
        if (frameDeadline == 0L) return 0L;
        return deadline(dispatcher, frameDeadline, System.nanoTime());
    }

    static long deadline(ChunkRenderDispatcher dispatcher, long frameDeadline, long now) {
        long remaining = frameDeadline - now;
        if (remaining >= MAX_UPLOAD_SLICE_NANOS) return now + MAX_UPLOAD_SLICE_NANOS;
        // A builder is returned only after all of its layer uploads finish.
        // When every builder is in use, a single upload per frame can stall
        // compilation. Keep badly overdue frames in the usual one-item mode.
        if (remaining < SATURATED_SLICE_NANOS && remaining > -MAX_UPLOAD_SLICE_NANOS
            && dispatcher.hasNoFreeRenderBuilders()) return now + SATURATED_SLICE_NANOS;
        return frameDeadline;
    }
}
