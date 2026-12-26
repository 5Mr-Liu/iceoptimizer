package dev.rlcraft.ice.optimizer.compat.save;

import static org.junit.Assert.*;
import dev.rlcraft.ice.optimizer.OptimizationModule;
import dev.rlcraft.ice.optimizer.OptimizerRegistry;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.LongSupplier;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import sun.misc.Unsafe;

public class AutosaveBridgeTest {
    @Before public void enable() {
        OptimizerRegistry.breaker(OptimizationModule.VANILLA_AUTOSAVE_SLICES).configure(true, 3);
        OptimizerRegistry.breaker(OptimizationModule.VANILLA_AUTOSAVE_SLICES).patchInstalled("test", "test");
    }
    @After public void disable() { OptimizerRegistry.breaker(OptimizationModule.VANILLA_AUTOSAVE_SLICES).configure(false, 3); }
    @Test public void costlySnapshotsYieldAndFastTicksRecoverTheNormalBatchSize() throws Exception {
        Provider provider = provider(70);
        schedule(provider);
        AutosaveBridge.tick(provider, () -> provider.data * (AutosaveBridge.SLICE_BUDGET_NANOS / 4));
        assertEquals(4, provider.data);
        assertEquals(4, provider.extra);
        assertFalse(((TestChunk) provider.live.get(3)).dirty);
        assertTrue(((TestChunk) provider.live.get(4)).dirty);
        AutosaveBridge.tick(provider, () -> 0L);
        assertEquals(4 + AutosaveBridge.CHUNKS_PER_TICK, provider.data);
        AutosaveBridge.finish(provider);
        assertEquals(70, provider.data);
        assertEquals(70, provider.extra);
        assertNull(provider.cursor);
    }
    @Test public void deadlineTakesPriorityEvenWhenEverySnapshotExceedsTheBudget() throws Exception {
        Provider provider = provider(101);
        schedule(provider);
        LongSupplier slowClock = () -> provider.data * (AutosaveBridge.SLICE_BUDGET_NANOS + 1);
        AutosaveBridge.tick(provider, slowClock);
        assertEquals(2, provider.data);
        provider.canSave = false;
        for (int i = 0; i < 100; i++) AutosaveBridge.tick(provider, slowClock);
        assertEquals(2, provider.data);
        provider.canSave = true;
        for (int tick = 2; tick < 100; tick++) AutosaveBridge.tick(provider, slowClock);
        assertEquals(100, provider.data);
        assertNotNull(provider.cursor);
        AutosaveBridge.tick(provider, slowClock);
        assertNull(provider.cursor);
        assertEquals(101, provider.data);
        assertEquals(101, provider.extra);
    }
    @Test public void largePassCompletesByDeadlineAndNeverWritesOffTheCallingThread() throws Exception {
        Provider provider = provider(10001); schedule(provider);
        assertEquals(0, provider.data); assertNotNull(provider.cursor);
        for (int tick = 0; tick < 100; tick++) AutosaveBridge.tick(provider);
        assertNull(provider.cursor); assertEquals(10001, provider.data); assertEquals(10001, provider.extra);
        assertEquals(0, provider.original);
        for (Chunk c : provider.live) assertFalse(((TestChunk)c).dirty);
    }
    @Test public void unloadReplacementAndNewDirtyStateAreHandledAtSnapshotTime() throws Exception {
        Provider provider = provider(60); schedule(provider); AutosaveBridge.tick(provider, () -> 0L);
        TestChunk removed = (TestChunk) provider.live.remove(25);
        // The vanilla unload path has synchronously saved this old identity.
        provider.ice$saveChunkData(removed); provider.ice$saveChunkExtraData(removed);
        TestChunk newer = chunk(); provider.live.add(newer);
        TestChunk later = (TestChunk)provider.live.get(40); later.dirty = false;
        AutosaveBridge.tick(provider, () -> 0L); later.dirty = true;
        AutosaveBridge.finish(provider);
        assertNull(provider.cursor); assertEquals(59, provider.data); assertEquals(60, provider.extra);
        assertTrue(newer.dirty); // New chunks belong to the next normal save, as with vanilla's snapshot.
        assertTrue(later.dirty); // Changes after this chunk's turn remain dirty for the next save.
    }
    @Test public void explicitSaveFlushPauseAndExceptionsDoNotDiscardAcceptedWork() throws Exception {
        Provider provider = provider(70); schedule(provider); AutosaveBridge.tick(provider, () -> 0L);
        provider.canSave = false; AutosaveBridge.tick(provider); assertEquals(24, provider.data);
        provider.canSave = true; provider.throwData = true;
        try { AutosaveBridge.finish(provider); fail(); } catch (IllegalStateException expected) { }
        assertNotNull(provider.cursor); provider.throwData = false;
        AutosaveBridge.finish(provider); assertEquals(70, provider.data); assertNull(provider.cursor);
        provider = provider(70); schedule(provider); AutosaveBridge.tick(provider);
        assertTrue(AutosaveBridge.save(provider, true)); assertNull(provider.cursor);
        assertEquals(70, provider.data); assertEquals(1, provider.original);
        provider = provider(70); schedule(provider); disable(); AutosaveBridge.tick(provider);
        assertEquals(70, provider.data); assertNull(provider.cursor);
    }
    @Test public void explicitOtherProviderSaveDuringWorldCallbackCannotConsumeAutomaticIntent() throws Exception {
        Provider scheduled = provider(60), explicit = provider(40);
        Object server = new Object(), world = new Object();
        ThreadLocal<Object> permit = permit();
        try {
            permit.set(server);
            assertTrue(AutosaveBridge.takeAutomatic(server));
            assertFalse(AutosaveBridge.takeAutomatic(server));
            // The real WorldServer entry consumes this before saveLevel/event callbacks run.
            permit.set(world);
            assertTrue(AutosaveBridge.takeAutomatic(world));
            assertTrue(AutosaveBridge.save(explicit, true));
            assertNull(explicit.cursor); assertEquals(40, explicit.data); assertEquals(1, explicit.original);
            // Only the exact WorldServer -> provider call gets a new one-shot intent.
            permit.set(scheduled);
            assertTrue(AutosaveBridge.save(scheduled, true));
            assertEquals(0, scheduled.data); assertNotNull(scheduled.cursor);
            assertNull(permit.get());
            // Same-provider or other-provider explicit saves after the call are also complete.
            assertTrue(AutosaveBridge.save(scheduled, true));
            assertNull(scheduled.cursor); assertEquals(60, scheduled.data); assertEquals(1, scheduled.original);
        } finally { permit.remove(); }
    }
    @Test public void worldCloseDrainsOutstandingSlicesBeforeClosingTheRegionFiles() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true);
        TestWorld world = (TestWorld) ((Unsafe) f.get(null)).allocateInstance(TestWorld.class);
        ClosingLoader loader = new ClosingLoader();
        Provider provider = new Provider(loader);
        world.provider = provider;
        loader.provider = provider;
        for (int i = 0; i < 60; i++) provider.live.add(chunk());
        schedule(provider);
        AutosaveBridge.tick(provider, () -> 0L);
        assertEquals(24, provider.data);
        disable();
        AutosaveBridge.beforeWorldFlush(world);
        assertEquals(60, loader.snapshotsAtFlush);
        assertNull(provider.cursor);
    }
    @Test public void incompleteExplicitSaveCannotDiscardTheRemainderOfASlicedPass() throws Exception {
        Provider provider = provider(60);
        schedule(provider);
        AutosaveBridge.tick(provider);
        provider.complete = false;
        assertFalse(AutosaveBridge.save(provider, true));
        assertEquals(60, provider.data);
        assertNull(provider.cursor);
    }
    @SuppressWarnings("unchecked") private static ThreadLocal<Object> permit() throws Exception {
        Field field = AutosaveBridge.class.getDeclaredField("AUTOMATIC"); field.setAccessible(true);
        return (ThreadLocal<Object>) field.get(null);
    }
    @SuppressWarnings("unchecked") private static void schedule(Provider provider) throws Exception {
        ThreadLocal<Object> scope = permit();
        scope.set(provider);
        try { assertTrue(AutosaveBridge.save(provider, true)); } finally { scope.remove(); }
    }
    private static Provider provider(int count) throws Exception {
        Provider provider = new Provider(); for (int i = 0; i < count; i++) provider.live.add(chunk()); return provider;
    }
    private static TestChunk chunk() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true);
        TestChunk chunk = (TestChunk)((Unsafe)f.get(null)).allocateInstance(TestChunk.class);
        chunk.dirty = true; return chunk;
    }
    private static class TestChunk extends Chunk {
        boolean dirty;
        private TestChunk() { super(null, 0, 0); }
        @Override public boolean needsSaving(boolean all) { return dirty; }
        @Override public void setModified(boolean value) { dirty = value; }
    }
    private static class TestWorld extends WorldServer {
        Provider provider;
        private TestWorld() { super(null, null, null, 0, null); }
        @Override public ChunkProviderServer getChunkProvider() { return provider; }
    }
    private static class ClosingLoader extends AnvilChunkLoader implements ChunkSaveQueue.Coordinated {
        Provider provider;
        int snapshotsAtFlush;
        ClosingLoader() { super(null, null); }
        @Override public void flush() { snapshotsAtFlush = provider.data; }
    }
    private static class Provider extends ChunkProviderServer implements AutosaveAccess {
        Provider() { this(null); }
        Provider(ClosingLoader loader) { super(null, loader, null); }
        boolean complete = true;
        final List<Chunk> live = new ArrayList<Chunk>(); final Thread owner = Thread.currentThread();
        Object cursor; int data, extra, original; boolean canSave = true, throwData;
        public Object ice$autosaveCursor() { return cursor; }
        public void ice$autosaveCursor(Object value) { cursor = value; }
        public Collection<Chunk> ice$loadedChunks() { return live; }
        public boolean ice$isLoaded(Chunk c) { return live.contains(c); }
        public boolean ice$canSave() { return canSave; }
        public boolean ice$originalSaveChunks(boolean all) {
            original++;
            if (!complete) return false;
            for (Chunk c : live) { if (all) ice$saveChunkExtraData(c); if (c.needsSaving(all)) { ice$saveChunkData(c); c.setModified(false); } }
            return true;
        }
        public void ice$saveChunkData(Chunk c) { assertSame(owner, Thread.currentThread()); if (throwData) throw new IllegalStateException(); data++; }
        public void ice$saveChunkExtraData(Chunk c) { assertSame(owner, Thread.currentThread()); extra++; }
    }
}
