package dev.rlcraft.ice.optimizer.render.terrain;

import com.google.common.util.concurrent.ListenableFutureTask;
import dev.rlcraft.ice.optimizer.OptimizerRegistry;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockRenderLayer;

/** CPU preparation travels with the dispatcher's existing cancellable upload. */
public final class NativeTerrainUploadTask {
    private static final ThreadLocal<Prepared> CURRENT = new ThreadLocal<Prepared>();
    private static final Prepared EMPTY = new Prepared(0, 0, null, null);
    private static final Field COMPILE_TASK = TerrainVertexSpace.field(
        RenderChunk.class, "compileTask", "field_178599_i");

    private NativeTerrainUploadTask() { }

    /** Called on the worker, before the original upload queue is locked. */
    public static ListenableFutureTask<Object> create(final Runnable upload, Object result,
            BlockRenderLayer layer, BufferBuilder builder, RenderChunk chunk, CompiledChunk compiled) {
        final long taskGeneration = NativeTerrainRenderer.generation();
        final boolean paused = OptimizerRegistry.isRuntimePaused();
        final ChunkCompileTaskGenerator owner = paused ? null : compileTask(chunk);
        final long position = paused ? 0L : chunk.getPosition().toLong();
        final Prepared prepared = paused ? null : tryPrepare(layer, builder, chunk, compiled);
        // Keep the SAME future in PendingUpload and the worker's cancellation
        // callback. Cancelling it prevents both publication and builder access.
        return ListenableFutureTask.create(new Runnable() {
            @Override public void run() {
                // The worker attaches its cancellation callback only after it
                // queues every layer. The render thread can recycle the slot
                // before that, including within the same OptiFine region.
                if (!paused) {
                    if (chunk.getPosition().toLong() != position) return;
                    if (COMPILE_TASK != null && (owner == null || owner != compileTask(chunk)
                            || owner.isFinished() || owner.getCompiledChunk() != compiled)) return;
                }
                // Only the original owner may request a rebuild after a reload.
                if (taskGeneration != NativeTerrainRenderer.generation()) {
                    chunk.setNeedsUpdate(false);
                    return;
                }
                if (!paused) requireCoordinates(prepared);
                CURRENT.set(prepared);
                try { upload.run(); }
                finally { CURRENT.remove(); }
            }
        }, result);
    }

    private static ChunkCompileTaskGenerator compileTask(RenderChunk chunk) {
        if (COMPILE_TASK == null) return null;
        try { return (ChunkCompileTaskGenerator) COMPILE_TASK.get(chunk); }
        catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
    }

    static Prepared take() {
        Prepared value = CURRENT.get();
        CURRENT.remove();
        return value;
    }

    /** Also used by direct uploads when the dispatcher has no worker threads. */
    static Prepared prepare(BlockRenderLayer layer, BufferBuilder builder,
                            RenderChunk chunk, CompiledChunk compiled) {
        return requireCoordinates(tryPrepare(layer, builder, chunk, compiled));
    }

    private static Prepared requireCoordinates(Prepared prepared) {
        if (prepared == null) throw new IllegalStateException("ICE terrain coordinate layout unavailable");
        return prepared;
    }

    private static Prepared tryPrepare(BlockRenderLayer layer, BufferBuilder builder,
                                       RenderChunk chunk, CompiledChunk compiled) {
        long generation = NativeTerrainRenderer.generation();
        // Empty transparency resorts can leave a pooled builder untouched.
        // Inspect neither its old layout nor its old vertex coordinates.
        int count = compiled.isLayerEmpty(layer) ? 0 : builder.getVertexCount();
        if (count == 0) return EMPTY;
        ByteBuffer source = builder.getByteBuffer();
        int stride = builder.getVertexFormat().getSize();
        if ((stride != 28 && stride != 56) || source.remaining() != count * (long) stride
            || count < 0 || (count & 3) != 0 || builder.getDrawMode() != 7)
            throw new IllegalStateException("ICE native terrain needs a block quad layout (28 or 56 bytes): stride="
                + stride + ", count=" + count + ", mode=" + builder.getDrawMode()
                + ", position=" + source.position() + ", limit=" + source.limit()
                + ", layer=" + layer + ", chunk=" + chunk.getPosition());
        TerrainVertexSpace space = TerrainVertexSpace.capture(builder, chunk);
        // Defer only the mutable slot's coordinate check until the upload
        // verifies ownership. Invalid vertex formats above still fail here.
        if (space == null) return null;
        // Shader packs may move vertices (foliage/water) and render back faces.
        // Static CPU face planes cannot reject geometry in those programs.
        NativeTerrainFaceIndex faces = stride == 56 || layer == BlockRenderLayer.TRANSLUCENT ? null
            : new NativeTerrainFaceIndex(source, space.scale, space.translation);
        return new Prepared(count, stride, space, faces, NativeTerrainMaterials.capture(builder, count, layer), generation);
    }

    /** No world, chunk or pooled vertex-buffer references survive in this value. */
    static final class Prepared {
        final NativeTerrainMaterials materials;
        final long generation;
        final int count;
        final int stride;
        final TerrainVertexSpace space;
        final NativeTerrainFaceIndex faces;
        Prepared(int count, int stride, TerrainVertexSpace space, NativeTerrainFaceIndex faces) {
            this(count,stride,space,faces,null,NativeTerrainRenderer.generation());
        }
        Prepared(int count, int stride, TerrainVertexSpace space, NativeTerrainFaceIndex faces,
                 NativeTerrainMaterials materials, long generation) {
            this.materials=materials; this.generation=generation;
            this.count = count;
            this.stride = stride;
            this.space = space;
            this.faces = faces;
        }
    }
}
