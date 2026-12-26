package dev.rlcraft.ice.optimizer.render.terrain;

import com.google.common.util.concurrent.ListenableFutureTask;
import dev.rlcraft.ice.optimizer.OptimizerRegistry;
import java.util.concurrent.ExecutionException;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class NativeTerrainUploadTaskTest {
    private static final BlockRenderLayer LAYER = BlockRenderLayer.TRANSLUCENT;
    private final CompiledChunk compiled = new CompiledChunk() {{ setLayerUsed(LAYER); }};
    private boolean paused;
    private TestChunk chunk;
    private int uploads;
    private NativeTerrainUploadTask.Prepared published;

    @Before public void start() {
        paused = OptimizerRegistry.isRuntimePaused();
        OptimizerRegistry.setRuntimePaused(false);
        boolean supported = OpenGlHelper.vboSupported;
        try {
            OpenGlHelper.vboSupported = false;
            chunk = new TestChunk();
        } finally {
            OpenGlHelper.vboSupported = supported;
        }
        chunk.start(compiled);
    }

    @After public void restore() { OptimizerRegistry.setRuntimePaused(paused); }

    @Test public void recycledBeforePreparationDoesNotFailOnTheOldTranslation() throws Exception {
        chunk.recycle();
        run(queue(quad(7), compiled));
        assertEquals(0, uploads);
    }

    @Test public void recycledAfterPreparationCannotPublishIntoTheNewSlot() throws Exception {
        ListenableFutureTask<Object> pending = queue(quad(7), compiled);
        chunk.recycle();
        chunk.start(new CompiledChunk());
        run(pending);
        assertEquals(0, uploads);
    }

    @Test public void reloadCannotRequeueTheReplacementOfAnOldUpload() throws Exception {
        ListenableFutureTask<Object> pending = queue(quad(7), compiled);
        NativeTerrainRenderer.invalidateMeshes(false);
        chunk.recycle();
        chunk.start(new CompiledChunk());
        chunk.clearNeedsUpdate();
        run(pending);
        assertEquals(0, uploads);
        assertFalse(chunk.needsUpdate());
    }

    @Test public void reloadCannotRequeueANewerResortAtTheSamePosition() throws Exception {
        ListenableFutureTask<Object> pending = queue(quad(7), compiled);
        NativeTerrainRenderer.invalidateMeshes(false);
        chunk.start(compiled);
        chunk.clearNeedsUpdate();
        run(pending);
        assertEquals(0, uploads);
        assertFalse(chunk.needsUpdate());
    }

    @Test public void reloadStillRequeuesCurrentOwnerInsteadOfUploadingStaleVertices() throws Exception {
        ListenableFutureTask<Object> pending = queue(quad(7), compiled);
        NativeTerrainRenderer.invalidateMeshes(false);
        chunk.clearNeedsUpdate();
        run(pending);
        assertEquals(0, uploads);
        assertTrue(chunk.needsUpdate());
    }

    @Test public void replacementResortCanReuseBothPositionAndCompiledChunk() throws Exception {
        ListenableFutureTask<Object> pending = queue(quad(7), compiled);
        chunk.start(compiled);
        run(pending);
        assertEquals(0, uploads);
        run(queue(quad(7), compiled));
        assertEquals(1, uploads);
        assertEquals(4, published.count);
    }

    @Test public void staleEmptyLayerCannotReleaseTheReplacement() throws Exception {
        CompiledChunk empty = new CompiledChunk();
        chunk.start(empty);
        ListenableFutureTask<Object> pending = queue(new BufferBuilder(256), empty);
        chunk.start(empty);
        run(pending);
        assertEquals(0, uploads);
        run(queue(new BufferBuilder(256), empty));
        assertEquals(1, uploads);
        assertEquals(0, published.count);
    }

    @Test public void liveCoordinateErrorsStillFailDirectAndQueuedUploads() throws Exception {
        BufferBuilder builder = quad(7);
        builder.setTranslation(-16, 0, 0);
        try {
            NativeTerrainUploadTask.prepare(LAYER, builder, chunk, compiled);
            fail("Invalid direct upload");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("coordinate layout"));
        }
        ListenableFutureTask<Object> pending = queue(builder, compiled);
        try {
            run(pending);
            fail("Invalid queued upload");
        } catch (ExecutionException expected) {
            assertTrue(expected.getCause() instanceof IllegalStateException);
            assertTrue(expected.getCause().getMessage().contains("coordinate layout"));
        }
        assertEquals(0, uploads);
    }

    @Test public void malformedQuadsStillFailDuringPreparation() {
        chunk.recycle();
        try {
            queue(quad(4), compiled);
            fail("Invalid draw mode");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("block quad layout"));
        }
    }

    @Test public void pausedDispatcherKeepsItsUnpreparedUpload() throws Exception {
        OptimizerRegistry.setRuntimePaused(true);
        run(queue(new BufferBuilder(256), compiled));
        assertEquals(1, uploads);
        assertNull(published);
    }

    private ListenableFutureTask<Object> queue(BufferBuilder builder, CompiledChunk source) {
        return NativeTerrainUploadTask.create(() -> {
            uploads++;
            published = NativeTerrainUploadTask.take();
        }, null, LAYER, builder, chunk, source);
    }

    private static void run(ListenableFutureTask<Object> future) throws Exception {
        future.run();
        future.get();
    }

    private static BufferBuilder quad(int mode) {
        BufferBuilder builder = new BufferBuilder(256);
        builder.begin(mode, DefaultVertexFormats.BLOCK);
        builder.addVertexData(new int[28]);
        builder.finishDrawing();
        return builder;
    }

    private static final class TestChunk extends RenderChunk {
        TestChunk() {
            super(null, null, 0);
            ((BlockPos.MutableBlockPos) getPosition()).setPos(0, 0, 0);
        }
        @Override protected double getDistanceSq() { return 0; }
        void start(CompiledChunk compiled) {
            setCompiledChunk(compiled);
            makeCompileTaskTransparency().setStatus(ChunkCompileTaskGenerator.Status.UPLOADING);
        }
        void recycle() {
            // The relevant part of setPosition, without touching the GL matrix.
            stopCompileTask();
            ((BlockPos.MutableBlockPos) getPosition()).setPos(16, 0, 0);
        }
    }
}
