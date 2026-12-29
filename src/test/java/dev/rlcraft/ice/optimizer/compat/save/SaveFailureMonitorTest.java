package dev.rlcraft.ice.optimizer.compat.save;

import static org.junit.Assert.*;
import dev.rlcraft.ice.optimizer.compat.save.SaveFailureMonitor.FailureWindow;
import java.io.File;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

public class SaveFailureMonitorTest {
    private static final long SECOND = TimeUnit.SECONDS.toNanos(1);
    private final FailureWindow window = new FailureWindow();

    @Test public void thirdRecentFailureRequestsOneWarning() {
        assertTrue(window.record(0));
        assertFalse(window.record(SECOND));
        assertFalse(window.pending());
        assertTrue(window.record(10 * SECOND));
        assertTrue(window.pending());
        for (int i = 0; i < 500; i++) assertFalse(window.record(10 * SECOND));
        assertTrue(window.pending());
        window.delivered(11 * SECOND);
        assertFalse(window.pending());
    }

    @Test public void comparesTheMostRecentThreeFailuresAcrossWindowBoundaries() {
        window.record(0);
        window.record(9 * SECOND);
        window.record(11 * SECOND);
        assertFalse(window.pending());
        window.record(12 * SECOND);
        assertTrue(window.pending());
    }

    @Test public void cooldownLimitsAnOngoingFailureStorm() {
        for (int i = 0; i < 3; i++) window.record(0);
        window.delivered(0);
        for (int i = 1; i < 30; i++) {
            window.record(i * SECOND);
            assertFalse(window.pending());
        }
        window.record(30 * SECOND);
        assertTrue(window.pending());
        window.delivered(30 * SECOND);
        window.record(61 * SECOND);
        assertFalse(window.pending());
    }

    @Test public void sessionResetDiscardsWarningsHistoryAndCooldown() {
        for (int i = 0; i < 3; i++) window.record(0);
        window.reset();
        assertFalse(window.pending());
        window.record(1);
        assertFalse(window.pending());
        window.record(2);
        window.record(3);
        window.delivered(4);
        window.reset();
        for (int i = 0; i < 3; i++) window.record(5);
        assertTrue(window.pending());
    }

    @Test public void regionLocationsUseSignedChunkCoordinatesAndKeepCustomFileContext() {
        assertEquals("chunk=(-1,64)", SaveFailureMonitor.regionCoordinates(
            new File("world/region/r.-1.2.mca"), 31, 0));
        assertEquals("chunk=(6,-54)", SaveFailureMonitor.regionCoordinates(
            new File("r.0.-2.mca"), 6, 10));
        assertEquals("localChunk=(7,3)", SaveFailureMonitor.regionCoordinates(
            new File("r.my.map.mca"), 7, 3));
        assertEquals("localChunk=(1,2)", SaveFailureMonitor.regionCoordinates(null, 1, 2));
    }
}
