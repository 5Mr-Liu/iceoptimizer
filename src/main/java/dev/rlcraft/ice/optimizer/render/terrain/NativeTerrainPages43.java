package dev.rlcraft.ice.optimizer.render.terrain;

import java.nio.ByteBuffer;
import org.lwjgl.opengl.ARBBufferStorage;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL44;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.opengl.GLSync;

/** Paired resident pages with a separate, bounded upload ring. */
final class NativeTerrainPages43 extends NativeTerrainPages {
    private static final int SLOT_BYTES = 4 * 1024 * 1024;
    private final GLSync[] fences = new GLSync[4];
    private final int stream;
    private int ring;
    private ByteBuffer mapped;
    private int slot, used, savedRead;

    NativeTerrainPages43(int stride, int pageVertices, boolean persistent) {
        super(stride, pageVertices);
        stream = GL15.glGenBuffers();
        if (persistent) {
            int binding = GL11.glGetInteger(GL31.GL_COPY_READ_BUFFER_BINDING);
            try {
                ring = GL15.glGenBuffers();
                GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, ring);
                long bytes = (long) SLOT_BYTES * fences.length;
                int flags = GL30.GL_MAP_WRITE_BIT | GL44.GL_MAP_PERSISTENT_BIT;
                if (GLContext.getCapabilities().OpenGL44)
                    GL44.glBufferStorage(GL31.GL_COPY_READ_BUFFER, bytes, flags);
                else ARBBufferStorage.glBufferStorage(GL31.GL_COPY_READ_BUFFER, bytes, flags);
                mapped = GL30.glMapBufferRange(GL31.GL_COPY_READ_BUFFER, 0, bytes,
                    flags | GL30.GL_MAP_FLUSH_EXPLICIT_BIT, null);
                if (mapped == null) {
                    GL15.glDeleteBuffers(ring);
                    ring = 0;
                }
            } finally { GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, binding); }
        }
    }

    boolean persistent() { return mapped != null; }

    @Override int beginTransfer(ByteBuffer source) {
        savedRead = GL11.glGetInteger(GL31.GL_COPY_READ_BUFFER_BINDING);
        int bytes = source.remaining();
        if (mapped != null && bytes <= SLOT_BYTES) {
            if (used + bytes > SLOT_BYTES) {
                fences[slot] = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
                slot = (slot + 1) % fences.length;
                used = 0;
            }
            if (slotReady()) {
                int offset = slot * SLOT_BYTES + used;
                int position = source.position();
                mapped.position(offset);
                mapped.put(source);
                source.position(position);
                used += (bytes + 15) & ~15;
                GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, ring);
                GL30.glFlushMappedBufferRange(GL31.GL_COPY_READ_BUFFER, offset, bytes);
                return offset;
            }
        }
        // Busy ring, oversized transfer or GL 4.3 without buffer_storage.
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, stream);
        GL15.glBufferData(GL31.GL_COPY_READ_BUFFER, source, GL15.GL_STREAM_DRAW);
        return 0;
    }

    private boolean slotReady() {
        GLSync fence = fences[slot];
        if (fence == null) return true;
        int status = GL32.glClientWaitSync(fence, 0, 0);
        if (status != GL32.GL_ALREADY_SIGNALED && status != GL32.GL_CONDITION_SATISFIED) return false;
        GL32.glDeleteSync(fence);
        fences[slot] = null;
        return true;
    }

    @Override void writeRange(ByteBuffer source, int from, long target) {
        GL31.glCopyBufferSubData(GL31.GL_COPY_READ_BUFFER, GL15.GL_ARRAY_BUFFER,
            from, target, source.remaining());
    }

    @Override void endTransfer() {
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, savedRead);
    }

    void uploadCommands(ByteBuffer source, NativeTerrainStorage target) {
        int array = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        try {
            int staged = beginTransfer(source);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, target.buffer);
            writeRange(source, staged, 0);
            target.markWritten(source.remaining());
        } finally {
            endTransfer();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, array);
        }
    }

    @Override void delete() {
        super.delete();
        for (GLSync fence : fences) if (fence != null) GL32.glDeleteSync(fence);
        if (ring != 0) GL15.glDeleteBuffers(ring); // Deleting also unmaps its storage.
        mapped = null;
        GL15.glDeleteBuffers(stream);
    }
}
