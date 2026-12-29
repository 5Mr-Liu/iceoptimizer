package dev.rlcraft.ice.optimizer.compat.save;

import dev.rlcraft.ice.optimizer.FatalErrors;
import java.io.File;
import java.util.concurrent.TimeUnit;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Observe final failures without changing the loader's retry, logging or exception handling. */
public final class SaveFailureMonitor {
    public static final SaveFailureMonitor INSTANCE = new SaveFailureMonitor();
    private static final Logger LOGGER = LogManager.getLogger("ICE Optimizer");
    private final FailureWindow failures = new FailureWindow();

    private SaveFailureMonitor() { }

    public static void record(World world, Chunk chunk, Throwable error) {
        try {
            String dimension = world == null || world.provider == null
                ? "?" : Integer.toString(world.provider.getDimension());
            report("dimension=" + dimension + " chunk="
                + (chunk == null ? "?" : coordinates(chunk.x, chunk.z)), error);
        } catch (Throwable monitorFailure) {
            FatalErrors.rethrowIfFatal(monitorFailure);
        }
    }

    public static void recordWrite(File directory, ChunkPos pos, Throwable error) {
        try {
            report("directory=" + directory + " chunk="
                + (pos == null ? "?" : coordinates(pos.x, pos.z)), error);
        } catch (Throwable monitorFailure) {
            FatalErrors.rethrowIfFatal(monitorFailure);
        }
    }

    public static void recordRegion(File file, int x, int z, Throwable error) {
        try {
            report("region=" + file + " " + regionCoordinates(file, x, z), error);
        } catch (Throwable monitorFailure) {
            FatalErrors.rethrowIfFatal(monitorFailure);
        }
    }

    private static String coordinates(int x, int z) {
        return "(" + x + "," + z + ")";
    }

    static String regionCoordinates(File file, int x, int z) {
        if (file != null) {
            String[] parts = file.getName().split("\\.");
            if (parts.length == 4 && "r".equals(parts[0]) && "mca".equals(parts[3])) {
                try {
                    return "chunk=" + coordinates(32 * Integer.parseInt(parts[1]) + x,
                        32 * Integer.parseInt(parts[2]) + z);
                } catch (NumberFormatException ignored) {
                    // A custom storage provider may not use region numbers.
                }
            }
        }
        return "localChunk=" + coordinates(x, z);
    }

    private static void report(String location, Throwable error) {
        // File IO can run concurrently with the server. Keep no references to worlds or errors.
        boolean detailed = INSTANCE.failures.record(System.nanoTime());
        String message = "ICE 区块保存失败 " + location;
        if (detailed) LOGGER.error(message, error);
        else LOGGER.error(message);
    }

    public boolean hasPendingWarning() {
        return failures.pending();
    }

    public void reset() {
        failures.reset();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !failures.pending()) return;
        try {
            MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
            if (server == null || server.getPlayerList() == null) return;
            boolean sent = false;
            for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
                if (player.connection == null) continue;
                TextComponentTranslation warning =
                    new TextComponentTranslation("message.iceoptimizer.chunk_save_failed");
                warning.getStyle().setColor(TextFormatting.RED).setBold(true);
                player.sendMessage(warning);
                sent = true;
            }
            if (sent) failures.delivered(System.nanoTime());
        } catch (Throwable notificationFailure) {
            FatalErrors.rethrowIfFatal(notificationFailure);
            failures.delivered(System.nanoTime());
            LOGGER.warn("ICE 无法发送区块保存告警", notificationFailure);
        }
    }

    /** Only the previous two failure times are needed for a sliding three-in-ten-second window. */
    static final class FailureWindow {
        static final long WINDOW = TimeUnit.SECONDS.toNanos(10);
        static final long COOLDOWN = TimeUnit.SECONDS.toNanos(30);
        private long older, latest, lastAlert;
        private int samples;
        private boolean coolingDown;
        private volatile boolean pending;

        // Return true when the log should include a stack in addition to the chunk coordinates.
        synchronized boolean record(long now) {
            boolean detailed = samples == 0 || now - latest > WINDOW;
            if (coolingDown && now - lastAlert >= COOLDOWN) coolingDown = false;
            if (!pending && !coolingDown && samples == 2 && now - older <= WINDOW) {
                pending = true;
                detailed = true;
            }
            older = latest;
            latest = now;
            if (samples < 2) samples++;
            return detailed;
        }

        synchronized void delivered(long now) {
            pending = false;
            coolingDown = true;
            lastAlert = now;
        }

        synchronized void reset() {
            samples = 0;
            coolingDown = false;
            pending = false;
        }

        boolean pending() { return pending; }
    }
}
