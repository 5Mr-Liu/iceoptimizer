package dev.rlcraft.ice.optimizer.compat.save;

import static org.junit.Assert.*;
import dev.rlcraft.ice.optimizer.ModuleCircuitBreaker;
import dev.rlcraft.ice.optimizer.OptimizationModule;
import dev.rlcraft.ice.optimizer.OptimizerRegistry;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.NextTickListEntry;
import net.minecraft.world.chunk.Chunk;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public final class PendingTickCompatibilityTest {
    private final ModuleCircuitBreaker module = OptimizerRegistry.breaker(OptimizationModule.VANILLA_SAVE_TICK_INDEX);
    private final Chunk chunk = new Chunk(null, 0, 0);
    private final World world = new World();

    @Before public void enable() {
        module.configure(true, 3);
        module.patchInstalled("test", "test");
        assertTrue(OptimizerRegistry.isOperational(OptimizationModule.VANILLA_SAVE_TICK_INDEX));
    }

    @After public void disable() {
        module.configure(false, 3);
    }

    @Test public void replacementTreeUsesOriginalEvenAfterIndexedRead() {
        NextTickListEntry tick = new NextTickListEntry(new BlockPos(3, 64, 4), null);
        world.tree.add(tick);
        assertSame(tick, SaveTickIndexBridge.pendingBlockUpdates(world, chunk, false).get(0));
        assertEquals(0, world.calls);
        world.tree = new TreeSet<>();
        assertOriginal(false);
    }

    @Test public void replacementCurrentListUsesOriginal() {
        world.current = new ArrayList<>();
        assertOriginal(false);
    }

    @Test public void replacementCollectionsPreserveNullResult() {
        world.tree = new TreeSet<>();
        world.current = new ArrayList<>();
        world.result = null;
        assertOriginal(false);
    }

    @Test public void removalAlwaysUsesOriginal() {
        assertOriginal(true);
    }

    @Test public void disabledIndexUsesOriginal() {
        disable();
        assertOriginal(false);
    }

    @Test public void logsExternalCollectionTypesOnlyOnceAcrossWorlds() throws Exception {
        Field field = SaveTickIndexBridge.class.getDeclaredField("COMPATIBILITY_LOGGED");
        field.setAccessible(true);
        AtomicBoolean logged = (AtomicBoolean) field.get(null);
        Logger logger = (Logger) LogManager.getLogger("ICE Optimizer");
        Level previousLevel = logger.getLevel();
        List<String> messages = new ArrayList<>();
        AbstractAppender capture = new AbstractAppender("tick-test", null, null, false, Property.EMPTY_ARRAY) {
            @Override public void append(LogEvent event) {
                messages.add(event.getMessage().getFormattedMessage());
            }
        };
        boolean previous = logged.getAndSet(false);
        try {
            capture.start();
            logger.addAppender(capture);
            logger.setLevel(Level.INFO);
            SaveTickIndexBridge.pendingBlockUpdates(world, chunk, false);
            world.tree = new TreeSet<>();
            SaveTickIndexBridge.pendingBlockUpdates(world, chunk, true);
            disable();
            SaveTickIndexBridge.pendingBlockUpdates(world, chunk, false);
            assertTrue(messages.isEmpty());
            enable();
            assertSame(world.result, SaveTickIndexBridge.pendingBlockUpdates(world, chunk, false));
            assertSame(world.result, SaveTickIndexBridge.pendingBlockUpdates(world, chunk, false));
            World other = new World();
            other.current = new ArrayList<>();
            assertSame(other.result, SaveTickIndexBridge.pendingBlockUpdates(other, chunk, false));
            assertEquals(4, world.calls);
            assertEquals(1, other.calls);
            assertEquals(1, messages.size());
            assertTrue(messages.get(0).contains("兼容查询路径"));
            assertTrue(messages.get(0).contains(TreeSet.class.getName()));
            assertTrue(messages.get(0).contains(SaveTickIndexBridge.TickList.class.getName()));
        } finally {
            logger.removeAppender(capture);
            logger.setLevel(previousLevel);
            capture.stop();
            logged.set(previous);
        }
    }

    @Test public void originalQueryFailureReachesChunkSaveHandler() {
        world.tree = new TreeSet<>();
        world.failure = new IllegalStateException("failed pending tick query");
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
            () -> SaveTickIndexBridge.pendingBlockUpdates(world, chunk, false));
        assertSame(world.failure, thrown);
        assertEquals(1, world.calls);
    }

    private void assertOriginal(boolean remove) {
        assertSame(world.result, SaveTickIndexBridge.pendingBlockUpdates(world, chunk, remove));
        assertEquals(1, world.calls);
        assertSame(chunk, world.seen);
        assertEquals(remove, world.remove);
    }

    private static final class World implements PendingTickAccessor {
        TreeSet<NextTickListEntry> tree = new SaveTickIndexBridge.TickTree();
        List<NextTickListEntry> current = new SaveTickIndexBridge.TickList();
        List<NextTickListEntry> result = new ArrayList<>();
        RuntimeException failure;
        int calls;
        Chunk seen;
        boolean remove;

        public Iterable<NextTickListEntry> ice$pendingTickTree() { return tree; }
        public List<NextTickListEntry> ice$pendingTicksThisTick() { return current; }
        public List<NextTickListEntry> ice$originalPendingBlockUpdates(Chunk chunk, boolean remove) {
            calls++;
            seen = chunk;
            this.remove = remove;
            if (failure != null) throw failure;
            return result;
        }
    }
}
