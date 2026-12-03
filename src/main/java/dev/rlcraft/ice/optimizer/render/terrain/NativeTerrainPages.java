package dev.rlcraft.ice.optimizer.render.terrain;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.TreeMap;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

/** Fixed paired VBO/index pages. Existing pages are never grown or copied. */
class NativeTerrainPages {
    static final int PAGE_VERTICES = NativeTerrainAllocation.PART_VERTICES * 2;
    private final int stride;
    final int pageVertices;
    private Page spare;
    private Page[] pages = new Page[16];
    private int nextId, livePages;
    private final ArrayDeque<Integer> vacantIds = new ArrayDeque<Integer>();
    private final TreeMap<Integer, LinkedHashSet<Page>> available = new TreeMap<Integer, LinkedHashSet<Page>>();

    NativeTerrainPages(int stride) { this(stride, PAGE_VERTICES); }

    NativeTerrainPages(int stride, int pageVertices) {
        this.stride = stride;
        this.pageVertices = pageVertices;
    }

    NativeTerrainAllocation upload(ByteBuffer source, int count) {
        return upload(source, count, null);
    }

    NativeTerrainAllocation upload(ByteBuffer source, int count, Page preferred) {
        if (count <= 0 || (count & 3) != 0 || source.remaining() != count * (long) stride)
            throw new IllegalArgumentException("Invalid terrain page upload");
        NativeTerrainAllocator.Range[] parts = new NativeTerrainAllocator.Range[(count - 1) / NativeTerrainAllocation.PART_VERTICES + 1];
        int binding = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int position = source.position(), limit = source.limit();
        boolean committed = false;
        try {
            int staged = beginTransfer(source);
            for (int part = 0, first = 0; part < parts.length; part++) {
                int vertices = Math.min(NativeTerrainAllocation.PART_VERTICES, count - first);
                NativeTerrainAllocator.Range range = allocate(vertices, preferred);
                parts[part] = range;
                Page page = page(range.first);
                preferred = page;
                source.limit(limit); source.position(position + first * stride);
                source.limit(source.position() + vertices * stride);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, page.vertices);
                writeRange(source, staged + first * stride, local(range.first) * (long) stride);
                first += vertices;
            }
            NativeTerrainAllocation result = new NativeTerrainAllocation(parts, count);
            committed = true;
            return result;
        } finally {
            endTransfer();
            if (!committed) for (NativeTerrainAllocator.Range range : parts) if (range != null) free(range, false);
            source.limit(limit); source.position(position);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, binding);
        }
    }

    int beginTransfer(ByteBuffer source) { return 0; }
    void endTransfer() { }
    void writeRange(ByteBuffer source, int from, long target) {
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, target, source);
    }

    private NativeTerrainAllocator.Range allocate(int count, Page preferred) {
        Page page = preferred;
        if (page == null || page.space < count) {
            Map.Entry<Integer, LinkedHashSet<Page>> entry = available.ceilingEntry(count);
            page = entry == null ? createPage() : entry.getValue().iterator().next();
        }
        if (page == spare) spare = null;
        removeAvailable(page);
        NativeTerrainAllocator.Range local = page.ranges.tryAllocate(count, pageVertices);
        if (local == null) throw new IllegalStateException("Terrain page allocator lost free space");
        page.allocations++;
        addAvailable(page);
        return new NativeTerrainAllocator.Range(page.id * pageVertices + local.first, count);
    }

    private Page createPage() {
        boolean fresh = vacantIds.isEmpty();
        int id = fresh ? nextId : vacantIds.peekFirst();
        if (id >= Integer.MAX_VALUE / pageVertices) throw new IllegalStateException("ICE terrain page address space exhausted");
        if (id >= pages.length) pages = Arrays.copyOf(pages, pages.length * 2);
        Page page = new Page(id);
        boolean committed = false;
        try {
            page.vertices = createBuffer(Math.multiplyExact(pageVertices, stride));
            page.indices = createBuffer(pageVertices * 2);
            pages[id] = page;
            if (fresh) nextId++; else vacantIds.removeFirst();
            livePages++;
            addAvailable(page);
            committed = true;
            return page;
        } finally {
            if (!committed) {
                if (page.vertices != 0) GL15.glDeleteBuffers(page.vertices);
                if (page.indices != 0) GL15.glDeleteBuffers(page.indices);
            }
        }
    }

    private static int createBuffer(int bytes) {
        int buffer = GL15.glGenBuffers();
        if (buffer == 0) throw new IllegalStateException("ICE terrain page creation failed");
        boolean committed = false;
        try {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) bytes, GL15.GL_STATIC_DRAW);
            int allocated = GL15.glGetBufferParameteri(GL15.GL_ARRAY_BUFFER, GL15.GL_BUFFER_SIZE);
            if (allocated != bytes) throw new IllegalStateException(
                "ICE terrain page size mismatch: requested=" + bytes + ", allocated=" + allocated);
            committed = true;
            return buffer;
        } finally { if (!committed) GL15.glDeleteBuffers(buffer); }
    }

    void uploadIndices(ByteBuffer source, int[] copies, int count) {
        int binding = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int position = source.position(), limit = source.limit(), bound = -1;
        try {
            int staged = beginTransfer(source);
            for (int slot = 0; slot < count * 3; slot += 3) {
                int from = copies[slot], address = copies[slot + 1], bytes = copies[slot + 2];
                Page page = page(address);
                int first = local(address);
                if (bytes < 0 || first + bytes / 2 > pageVertices || (bytes & 1) != 0)
                    throw new IllegalArgumentException("Terrain indices cross page boundary");
                source.limit(limit); source.position(from); source.limit(from + bytes);
                if (bound != page.indices) {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, page.indices); bound = page.indices;
                }
                writeRange(source, staged + from - position, first * 2L);
            }
        } finally {
            endTransfer();
            source.limit(limit); source.position(position);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, binding);
        }
    }

    void free(NativeTerrainAllocation mesh) {
        free(mesh, false);
    }

    void free(NativeTerrainAllocation mesh, boolean replacing) {
        if (mesh.pages == null) free(mesh.vertices, replacing);
        else for (NativeTerrainAllocator.Range range : mesh.pages) free(range, replacing);
    }

    private void free(NativeTerrainAllocator.Range range, boolean replacing) {
        Page page = page(range.first);
        removeAvailable(page);
        page.ranges.free(new NativeTerrainAllocator.Range(local(range.first), range.count));
        if (--page.allocations != 0) addAvailable(page);
        else if (replacing && spare == null) {
            spare = page;
            addAvailable(page);
        } else deletePage(page);
    }

    void finishReplacement() {
        if (spare == null) return;
        removeAvailable(spare);
        deletePage(spare);
        spare = null;
    }

    private void deletePage(Page page) {
        pages[page.id] = null;
        page.space = 0;
        livePages--;
        vacantIds.addFirst(page.id);
        GL15.glDeleteBuffers(page.vertices);
        GL15.glDeleteBuffers(page.indices);
    }

    private void addAvailable(Page page) {
        page.space = page.ranges.available(pageVertices);
        if (page.space == 0) return;
        LinkedHashSet<Page> bucket = available.get(page.space);
        if (bucket == null) available.put(page.space, bucket = new LinkedHashSet<Page>());
        bucket.add(page);
    }

    private void removeAvailable(Page page) {
        if (page.space == 0) return;
        LinkedHashSet<Page> bucket = available.get(page.space);
        bucket.remove(page);
        if (bucket.isEmpty()) available.remove(page.space);
    }

    Page page(int address) {
        int id = address / pageVertices;
        if (address < 0 || id >= pages.length || pages[id] == null)
            throw new IllegalStateException("Retired terrain page address: " + address);
        return pages[id];
    }

    int local(int address) { return address % pageVertices; }
    long geometryBytes() { return livePages * (long) pageVertices * stride; }
    long capacityBytes() { return livePages * (long) pageVertices * (stride + 2); }
    int pageCount() { return livePages; }

    void delete() {
        for (Page page : pages) if (page != null) {
            GL15.glDeleteBuffers(page.vertices); GL15.glDeleteBuffers(page.indices);
        }
        Arrays.fill(pages, null); available.clear(); vacantIds.clear(); nextId = livePages = 0;
    }

    static final class Page {
        final int id;
        final NativeTerrainAllocator ranges = new NativeTerrainAllocator();
        int vertices, indices, allocations, space;
        Page(int id) { this.id = id; }
    }
}
