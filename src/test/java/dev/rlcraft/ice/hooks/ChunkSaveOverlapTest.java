package dev.rlcraft.ice.hooks;

import static dev.rlcraft.ice.hooks.ChunkSaveCompressionAdapter.*;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.Assert.*;

import com.google.common.io.ByteStreams;
import dev.rlcraft.ice.optimizer.ModuleCircuitBreaker;
import dev.rlcraft.ice.optimizer.OptimizationModule;
import dev.rlcraft.ice.optimizer.OptimizerRegistry;
import dev.rlcraft.ice.optimizer.compat.save.ChunkSaveCompressionBridge;
import dev.rlcraft.ice.optimizer.compat.save.ChunkSaveQueue;
import dev.rlcraft.ice.optimizer.compat.save.SaveFailureMonitor;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.FutureTask;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.RegionFile;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraft.world.storage.IThreadedFileIO;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;

/** Exercises Forge's pending map, writer and region files with the production ICE transformations. */
public class ChunkSaveOverlapTest {
    @Rule public final TemporaryFolder files = new TemporaryFolder(new File("build"));
    private Cases fixture;

    @Test public void continuousUpdatesDuringWritePersistOnlyTheLatestChest() throws Exception {
        open(true).overlap(Action.REPLACE);
    }

    @Test public void compressionDisabledStillProtectsTheLatestSnapshot() throws Exception {
        open(false).overlap(Action.REPLACE);
    }

    @Test public void flushWaitsEvenWhenOnlyAnInFlightWriteRemains() throws Exception {
        open(true).overlap(Action.FLUSH);
    }

    @Test public void reloadSeesAnIndependentCopyEvenBeforeDiskWriteCompletes() throws Exception {
        open(true).overlap(Action.RELOAD);
    }

    @Test public void samePositionInSeparateWorldsSurvivesOrdinaryFlush() throws Exception {
        open(true).separateWorlds(files.newFolder());
    }

    @Test public void newSaveAfterEmptyPollUsesADifferentQueueEntry() throws Exception {
        open(true).requeue();
    }

    @Test public void incompatibleRawWriterFallsBackToForgeWithoutLosingTheChest() throws Exception {
        Isolated isolated = new Isolated();
        isolated.mapped.put(REGION + "." + RAW_ACCESS_METHOD + REGION_WRITE_DESC, "missingRawWriter");
        open(isolated, true).fallback();
    }

    @Test public void finalWriteErrorsAndSwallowedRegionErrorsEachCountOnce() throws Exception {
        open(true).failedWrites();
    }

    @Test public void forgeWriterStillReportsFinalFailuresWithCompressionDisabled() throws Exception {
        open(false).failedWrites();
    }

    @Test public void publicationJustBeforeEmptyPollReturnsKeepsItsTicketAlive() {
        class Loader implements IThreadedFileIO {
            final Map<Integer, String> pending = new HashMap<>();
            final ChunkSaveQueue queue = new ChunkSaveQueue(this, pending);
            IThreadedFileIO published;

            @Override public boolean writeNextIO() {
                if (published != null) return pending.remove(0) != null;
                // A producer ran between observing an empty map and returning the poll result.
                pending.put(0, "new");
                published = queue.ticket();
                return false;
            }
        }
        Loader loader = new Loader();
        IThreadedFileIO first = loader.queue.ticket();
        assertTrue(first.writeNextIO());
        assertSame(first, loader.published);
        assertTrue(first.writeNextIO());
        assertFalse(first.writeNextIO());
        assertTrue(loader.pending.isEmpty());
    }

    private Cases open(boolean compress) throws Exception {
        return open(new Isolated(), compress);
    }

    private Cases open(Isolated isolated, boolean compress) throws Exception {
        fixture = (Cases) isolated.loadClass(Fixture.class.getName())
            .getConstructor(File.class, boolean.class).newInstance(files.newFolder(), compress);
        return fixture;
    }

    @After public void close() { if (fixture != null) fixture.close(); }

    public enum Action { REPLACE, FLUSH, RELOAD }

    public interface Cases {
        void overlap(Action action) throws Exception;
        void separateWorlds(File second) throws Exception;
        void requeue() throws Exception;
        void fallback() throws Exception;
        void failedWrites() throws Exception;
        void close();
    }

    /** Capture the real queue entry instead of starting the process-wide, never-ending File IO Thread. */
    public static final class ManualIO {
        private static final ManualIO INSTANCE = new ManualIO();
        static volatile IThreadedFileIO queued;
        public static ManualIO getThreadedIOInstance() { return INSTANCE; }
        public void queueIO(IThreadedFileIO entry) { queued = entry; }
    }

    public static final class Fixture extends AnvilChunkLoader implements Cases {
        private static final ChunkPos POS = new ChunkPos(0, 0);
        private final ModuleCircuitBreaker breaker =
            OptimizerRegistry.breaker(OptimizationModule.VANILLA_CHUNK_COMPRESSION);
        private final boolean compress;

        public Fixture(File dir, boolean compress) {
            super(dir, null);
            this.compress = compress;
            breaker.configure(compress, 3);
            breaker.patchInstalled("test.AnvilChunkLoader", "test");
        }

        @Override public void overlap(Action action) throws Exception {
            RegionFile region = RegionFileCache.createOrLoadRegionFile(chunkSaveLocation, 0, 0);
            addChunkToPending(POS, chest(0));
            FutureTask<Boolean> write = new FutureTask<>(ManualIO.queued::writeNextIO);
            FutureTask<Void> drain = new FutureTask<>(this::flush, null);
            try {
                synchronized (region) {
                    Thread writer = start(write);
                    awaitLock(writer, Thread.currentThread());
                    if (action != Action.FLUSH) {
                        if (action == Action.RELOAD) assertReadable(0);
                        // Fermium's optional data fix synchronizes publication on the loader.
                        // Neither this monitor nor the producer may wait on disk.
                        FutureTask<Void> publish = new FutureTask<>(() -> {
                            synchronized (this) { addChunkToPending(POS, chest(6)); }
                            addChunkToPending(POS, chest(12));
                        }, null);
                        start(publish);
                        publish.get(5, SECONDS);
                        if (action == Action.RELOAD) assertReadable(12);
                    }
                    // Exercise immediate shutdown both with and without a newer pending snapshot.
                    if (action != Action.REPLACE) awaitLock(start(drain), writer);
                }
            } finally {
                assertTrue(write.get(5, SECONDS));
            }
            if (action == Action.REPLACE) start(drain);
            drain.get(5, SECONDS);
            assertPersisted(action == Action.FLUSH ? 0 : 12);
            assertEquals(compress, breaker.snapshot().getSuccesses() > 0);
        }

        private void assertReadable(int count) throws IOException {
            Object[] result = loadChunk__Async(null, 0, 0);
            assertNotNull("A chunk being written must remain readable", result);
            NBTTagCompound loaded = (NBTTagCompound) result[0];
            assertEquals(chest(count), loaded);
            loaded.getCompoundTag("Level").removeTag("TileEntities");
            assertEquals(chest(count), loadChunk__Async(null, 0, 0)[0]);
        }

        @Override public void separateWorlds(File dir) throws Exception {
            Fixture second = new Fixture(dir, compress);
            addChunkToPending(POS, chest(4));
            second.addChunkToPending(POS, chest(9));
            second.flush();
            flush();
            assertPersisted(4);
            second.assertPersisted(9);
        }

        @Override public void requeue() throws Exception {
            addChunkToPending(POS, chest(2));
            IThreadedFileIO first = ManualIO.queued;
            addChunkToPending(POS, chest(3));
            assertSame(first, ManualIO.queued);
            assertTrue(first.writeNextIO());
            assertFalse(first.writeNextIO());
            // Forge still contains the old entry until processQueue removes it after this poll.
            addChunkToPending(POS, chest(7));
            IThreadedFileIO next = ManualIO.queued;
            assertNotSame(first, next);
            assertFalse(first.writeNextIO());
            assertTrue(next.writeNextIO());
            assertFalse(next.writeNextIO());
            assertPersisted(7);
        }

        @Override public void fallback() throws Exception {
            addChunkToPending(POS, chest(24));
            flush();
            assertEquals(1, breaker.snapshot().getFailures());
            assertPersisted(24);
            // A recovered attempt must not contribute to the three-failure warning.
            failRegionWrite();
            failRegionWrite();
            assertFalse(SaveFailureMonitor.INSTANCE.hasPendingWarning());
        }

        @Override public void failedWrites() throws Exception {
            // DataOutput.writeUTF rejects this value in both the compressor and the Forge fallback.
            NBTTagCompound broken = chest(4);
            broken.setString("oversized", new String(new char[65536]));
            addChunkToPending(POS, broken);
            flush();
            assertEquals(0, getPendingSaveCount());
            assertFalse(SaveFailureMonitor.INSTANCE.hasPendingWarning());
            failRegionWrite();
            assertFalse(SaveFailureMonitor.INSTANCE.hasPendingWarning());
            failRegionWrite();
            assertTrue(SaveFailureMonitor.INSTANCE.hasPendingWarning());
            addChunkToPending(POS, chest(7));
            flush();
            assertPersisted(7);
        }

        private void failRegionWrite() throws IOException {
            ChunkPos position = new ChunkPos(-34, 67);
            // RegionFile logs and consumes the resulting IOException before the loader sees it.
            RegionFileCache.createOrLoadRegionFile(chunkSaveLocation, position.x, position.z).close();
            addChunkToPending(position, chest(4));
            flush();
            assertEquals(0, getPendingSaveCount());
        }

        @Override protected Object[] checkedReadChunkFromNBT__Async(World world, int x, int z, NBTTagCompound data) {
            return new Object[] {data}; // Stop just before materializing a World and Chunk.
        }

        private void assertPersisted(int count) throws IOException {
            assertEquals(0, getPendingSaveCount());
            RegionFileCache.clearRegionFileReferences();
            try (DataInputStream in = RegionFileCache.getChunkInputStream(chunkSaveLocation, 0, 0)) {
                assertNotNull(in);
                assertEquals(chest(count), CompressedStreamTools.read(in));
            }
        }

        private static Thread start(Runnable action) {
            Thread thread = new Thread(action, "ICE chunk save test");
            thread.setDaemon(true);
            thread.start();
            return thread;
        }

        private static void awaitLock(Thread waiter, Thread owner) throws InterruptedException {
            // Verify actual lock contention rather than assuming the writer reached disk after a sleep.
            long deadline = System.nanoTime() + SECONDS.toNanos(5);
            while (waiter.isAlive() && System.nanoTime() < deadline) {
                ThreadInfo info = ManagementFactory.getThreadMXBean().getThreadInfo(waiter.getId());
                if (info != null && info.getLockOwnerId() == owner.getId()) return;
                Thread.sleep(1L);
            }
            fail("Expected the region write to block and flush to wait for the writer");
        }

        private static NBTTagCompound chest(int count) {
            NBTTagCompound root = new NBTTagCompound(), level = new NBTTagCompound(), chest = new NBTTagCompound();
            NBTTagList tiles = new NBTTagList(), items = new NBTTagList();
            root.setTag("Level", level);
            level.setTag("TileEntities", tiles);
            tiles.appendTag(chest);
            chest.setString("id", "minecraft:chest");
            chest.setTag("Items", items);
            if (count > 0) {
                NBTTagCompound item = new NBTTagCompound();
                item.setString("id", "minecraft:diamond");
                item.setByte("Slot", (byte) 0);
                item.setByte("Count", (byte) count);
                items.appendTag(item);
            }
            return root;
        }

        @Override public void close() {
            ChunkSaveCompressionBridge.shutdown();
            RegionFileCache.clearRegionFileReferences();
        }
    }

    /** Run the production SRG transformer on the mapped test dependency with private caches and module state. */
    private static final class Isolated extends ClassLoader {
        private final Map<String, String> srg = new HashMap<>(), mapped = new HashMap<>();

        Isolated() {
            super(ChunkSaveOverlapTest.class.getClassLoader());
            name(ANVIL, "addChunkToPending", ADD_PENDING, ADD_PENDING_DESC);
            name(ANVIL, "saveChunk", "func_75816_a", SaveFailureHooks.SAVE_PARAMETERS + ")V");
            name(ANVIL, "writeChunkData", WRITE_DATA, WRITE_DATA_DESC);
            name(ANVIL, "writeNextIO", "func_75814_c", "()Z");
            name(ANVIL, "flush", "func_75818_b", "()V");
            name(ANVIL, "chunkSaveLocation", "field_75825_d", "");
            name(ANVIL, "chunksToSave", "field_75828_a", "");
            name(ANVIL, "chunksBeingSaved", "field_193415_c", "");
            name(REGION, "write", REGION_WRITE, REGION_WRITE_DESC);
            name(REGION, "fileName", "field_76718_b", "");
            name(REGION, "getChunkDataOutputStream", REGION_OUTPUT, REGION_OUTPUT_DESC);
            name(REGION + "Cache", "getChunkOutputStream", "func_76552_d",
                "(Ljava/io/File;II)Ljava/io/DataOutputStream;");
            name(STREAM_TOOLS, "write", "func_74800_a", "(L" + NBT + ";Ljava/io/DataOutput;)V");
            String io = "net/minecraft/world/storage/ThreadedFileIOBase";
            name(io, "getThreadedIOInstance", "func_178779_a", "()L" + io + ";");
            name(io, "queueIO", "func_75735_a", "(Lnet/minecraft/world/storage/IThreadedFileIO;)V");
            mapped.put(io, ManualIO.class.getName().replace('.', '/'));
        }

        private void name(String owner, String source, String target, String desc) {
            srg.put(owner + "." + source + desc, target);
            mapped.put(owner + "." + target + desc, source);
        }

        @Override protected synchronized Class<?> loadClass(String name, boolean resolve)
                throws ClassNotFoundException {
            String owner = name.replace('.', '/');
            if (!owner.equals(ANVIL) && !owner.startsWith(REGION) && !name.equals(Fixture.class.getName())
                && !name.equals(ManualIO.class.getName()) && !name.startsWith("dev.rlcraft.ice.optimizer.")) {
                return super.loadClass(name, resolve);
            }
            Class<?> type = findLoadedClass(name);
            if (type == null) {
                try (InputStream in = getResourceAsStream(owner + ".class")) {
                    byte[] bytes = ByteStreams.toByteArray(in);
                    if (owner.equals(ANVIL) || owner.equals(REGION)) {
                        Part part = owner.equals(ANVIL) ? Part.ANVIL_PIPELINE : Part.REGION_RAW_WRITE;
                        bytes = new ChunkSaveCompressionAdapter(part).transform(owner, remap(bytes, srg), null);
                        bytes = remap(bytes, mapped);
                    }
                    type = defineClass(name, bytes, 0, bytes.length);
                } catch (IOException e) { throw new ClassNotFoundException(name, e); }
            }
            if (resolve) resolveClass(type);
            return type;
        }

        private byte[] remap(byte[] bytes, Map<String, String> names) {
            ClassWriter output = new ClassWriter(0);
            new ClassReader(bytes).accept(new ClassRemapper(output, new SimpleRemapper(names)), 0);
            return output.toByteArray();
        }
    }
}
