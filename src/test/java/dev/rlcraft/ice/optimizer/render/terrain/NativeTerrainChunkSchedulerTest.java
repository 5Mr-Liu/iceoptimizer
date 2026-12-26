package dev.rlcraft.ice.optimizer.render.terrain;

import java.lang.reflect.Field;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import org.junit.Test;
import sun.misc.Unsafe;
import static org.junit.Assert.assertEquals;

public class NativeTerrainChunkSchedulerTest {
    private static final class Dispatcher extends ChunkRenderDispatcher {
        boolean exhausted;
        int checks;
        @Override public boolean hasNoFreeRenderBuilders() { checks++; return exhausted; }
    }

    @Test public void keepsOneItemModeAndDoesNotExtendLongFramesOrPollWithSpareTime() throws Exception {
        Dispatcher dispatcher = dispatcher();
        dispatcher.exhausted = true;
        long now = 9_000_000L;
        assertEquals(0, NativeTerrainChunkScheduler.uploadDeadline(dispatcher, 0L));
        assertEquals(now - 2_000_000L, NativeTerrainChunkScheduler.deadline(dispatcher, now - 2_000_000L, now));
        assertEquals(now + 2_000_000L, NativeTerrainChunkScheduler.deadline(dispatcher, now + 100_000_000L, now));
        assertEquals(now + 300_000L, NativeTerrainChunkScheduler.deadline(dispatcher, now + 300_000L, now));
        assertEquals(0, dispatcher.checks);
    }

    @Test public void smallSliceOnlyWhileAllBuildersAreBusy() throws Exception {
        Dispatcher dispatcher = dispatcher();
        long now = 9_000_000L;
        for (long remaining : new long[]{-1_000_000L, -1, 0, 100_000L}) {
            dispatcher.exhausted = true;
            assertEquals(now + 250_000L, NativeTerrainChunkScheduler.deadline(dispatcher, now + remaining, now));
            dispatcher.exhausted = false;
            assertEquals(now + remaining, NativeTerrainChunkScheduler.deadline(dispatcher, now + remaining, now));
        }
    }

    private static Dispatcher dispatcher() throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (Dispatcher) ((Unsafe) field.get(null)).allocateInstance(Dispatcher.class);
    }
}
