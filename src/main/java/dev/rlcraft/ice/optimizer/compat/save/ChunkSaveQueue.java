package dev.rlcraft.ice.optimizer.compat.save;

import java.util.Map;
import net.minecraft.world.storage.IThreadedFileIO;

/** One writer per Anvil loader, shared by File IO and synchronous flush. */
public final class ChunkSaveQueue {
    /** Only loaders with both writer entry points coordinated may be drained on world close. */
    public interface Coordinated { }

    private final IThreadedFileIO loader;
    private final Map<?, ?> pending;
    private final Object publicationLock;
    private Ticket active;

    public ChunkSaveQueue(IThreadedFileIO loader, Map<?, ?> pending) {
        this.loader = loader;
        this.pending = pending;
        // If an optional post-mixin hook could not run, MC-119971 owns a plain
        // HashMap and synchronizes its queue/fetch/reload methods on the loader.
        this.publicationLock = pending instanceof java.util.concurrent.ConcurrentMap ? pending : loader;
    }

    public void retire(Object position, Object snapshot) {
        synchronized (publicationLock) {
            if (pending.get(position) == snapshot) pending.remove(position);
        }
    }

    /**
     * Vanilla removes an idle IO object from its list AFTER writeNextIO returns false.
     * Reusing that object in the gap would make queueIO's contains check lose the wakeup.
     * All saves in a busy period share one ticket. Never wait for the writer here.
     */
    public IThreadedFileIO ticket() {
        synchronized (publicationLock) {
            if (active == null) active = new Ticket();
            return active;
        }
    }

    // Keep the loader monitor free: FermiumMixins uses it to enqueue and reload chunks.
    public synchronized boolean writeOne() {
        return loader.writeNextIO();
    }

    private final class Ticket implements IThreadedFileIO {
        @Override public boolean writeNextIO() {
            synchronized (ChunkSaveQueue.this) {
                synchronized (publicationLock) {
                    if (active != this) return false;
                }
                if (loader.writeNextIO()) return true;
                synchronized (publicationLock) {
                    // A producer may have obtained this ticket after the empty check.
                    if (!pending.isEmpty()) return true;
                    active = null;
                    return false;
                }
            }
        }
    }
}
