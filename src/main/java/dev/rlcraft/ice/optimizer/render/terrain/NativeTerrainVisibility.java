package dev.rlcraft.ice.optimizer.render.terrain;

import dev.rlcraft.ice.optimizer.compat.chunk.TerrainRenderChunkIndexAccessor;
import dev.rlcraft.ice.optimizer.compat.chunk.TerrainRenderInfoAccessor;
import dev.rlcraft.ice.optimizer.compat.chunk.TerrainVisibilityAccessor;
import dev.rlcraft.ice.optimizer.compat.chunk.NativeTerrainWorldAccessor;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;

/** Camera-directed section BFS with merged entry-face visibility. */
public final class NativeTerrainVisibility {
    private static final EnumFacing[] FACES = EnumFacing.values();
    private static State state;

    private NativeTerrainVisibility() { }

    public static void traverse(Object owner, Queue seeds, Object origin, Object camera,
                                int frame, boolean occlusion, boolean fog, int maxChunkY,
                                Entity view, double partial) {
        TerrainVisibilityAccessor access = (TerrainVisibilityAccessor) owner;
        Object[] sections = access.ice$renderChunks();
        if (state == null || state.sections != sections) state = new State(sections);
        Vec3d offset = ActiveRenderInfo.getCameraPosition();
        double x = view.lastTickPosX + (view.posX - view.lastTickPosX) * partial + offset.x;
        double y = view.lastTickPosY + (view.posY - view.lastTickPosY) * partial + offset.y;
        double z = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partial + offset.z;
        state.traverse(access, seeds, origin, camera, frame, occlusion, fog, maxChunkY, x, y, z,
            NativeTerrainRenderer.beginVisibility());
    }

    private static void adjustCameraSeed(TerrainVisibilityAccessor access, Queue seeds, Object origin,
                                         int maxChunkY, double x, double y, double z) {
        if (seeds.size() != 1) return;
        RenderChunk seed = (RenderChunk) ((TerrainRenderInfoAccessor) seeds.peek()).ice$renderChunk();
        BlockPos position = seed.getPosition();
        int sectionY = MathHelper.floor(y) >> 4 << 4;
        if (position.getX() == (MathHelper.floor(x) >> 4 << 4) && position.getY() == sectionY
            && position.getZ() == (MathHelper.floor(z) >> 4 << 4)) return;
        // Above the terrain OptiFine seeds the top visible plane, sometimes
        // with just one section. Its offset lookup rejects neighbors above it.
        if (access.ice$isOptifineTraversal() && (sectionY > maxChunkY
            || position.getY() != (((BlockPos) origin).getY() >> 4 << 4))) return;
        RenderChunk root = (RenderChunk) ((NativeTerrainWorldAccessor) access).ice$cameraSection(new BlockPos(x, y, z));
        if (root != null) {
            seeds.clear();
            seeds.add(access.ice$newRenderInfo(root, null, 0));
        }
    }

    public static void reset() { state = null; }

    // From a single camera root, outward paths have the same Manhattan depth.
    // A plane of boundary roots can also reach a section later from the side.
    static int awayFaces(int x, int y, int z, double cameraX, double cameraY, double cameraZ) {
        return (cameraY >= y ? 1 : 0) | (cameraY <= y + 16 ? 2 : 0)
            | (cameraZ >= z ? 4 : 0) | (cameraZ <= z + 16 ? 8 : 0)
            | (cameraX >= x ? 16 : 0) | (cameraX <= x + 16 ? 32 : 0);
    }

    static int exits(long visibility, int entryFace) {
        return (int) (visibility >>> (entryFace * 6)) & 63;
    }

    static final class State {
        final Object[] sections;
        final RenderChunk[] byIndex;
        final int[] queue, visited;
        final byte[] exits;
        final long[] visibility;
        private long dummyMask;
        final Object[] infos;
        int epoch;

        State(Object[] sections) {
            this.sections = sections;
            int size = sections.length;
            queue = new int[size]; visited = new int[size];
            byIndex = new RenderChunk[size];
            // ViewFrustum's spatial array order need not equal its chunk IDs.
            for (Object section : sections) {
                RenderChunk chunk = (RenderChunk) section;
                byIndex[index(chunk)] = chunk;
            }
            exits = new byte[size]; infos = new Object[size];
            visibility = new long[size];
        }

        void traverse(TerrainVisibilityAccessor access, Queue seeds, Object origin, Object camera,
                      int frame, boolean occlusion, boolean fog, int maxChunkY,
                      double cameraX, double cameraY, double cameraZ, NativeTerrainDrawQueue drawQueue) {
            if (seeds.isEmpty()) {
                // In an enclosed section vanilla appends the camera directly
                // to renderInfos without starting a traversal.
                if (drawQueue != null) {
                    List<?> visible = access.ice$renderInfos();
                    for (int i = 0; i < visible.size(); i++)
                        drawQueue.add((RenderChunk) ((TerrainRenderInfoAccessor) visible.get(i)).ice$renderChunk());
                }
                return;
            }
            adjustCameraSeed(access, seeds, origin, maxChunkY, cameraX, cameraY, cameraZ);
            if (++epoch <= 0) { Arrays.fill(visited, 0); epoch = 1; }
            int head = 0, tail = 0;
            Object seed;
            while ((seed = seeds.poll()) != null) {
                RenderChunk chunk = (RenderChunk) ((TerrainRenderInfoAccessor) seed).ice$renderChunk();
                int index = index(chunk);
                if (visited[index] == epoch) continue;
                visited[index] = epoch;
                exits[index] = 63;
                visibility[index] = (1L << 36) - 1; // A second seed may reach this one before it is dequeued.
                infos[index] = seed;
                queue[tail++] = index;
            }
            boolean multipleRoots = occlusion && tail > 1;
            dummyMask = -1L;
            int pending = 0;
            while (head < tail || pending != 0) {
                boolean firstVisit = head < tail;
                int currentIndex = firstVisit ? queue[head++] : queue[--pending];
                RenderChunk current = byIndex[currentIndex];
                visited[currentIndex] = -epoch;
                if (firstVisit) {
                    access.ice$appendRenderInfo(infos[currentIndex], current);
                    if (drawQueue != null) drawQueue.add(current);
                }
                BlockPos pos = current.getPosition();
                int directions = (occlusion ? exits[currentIndex] : 63)
                    & awayFaces(pos.getX(), pos.getY(), pos.getZ(), cameraX, cameraY, cameraZ);
                while (directions != 0) {
                    int direction = Integer.numberOfTrailingZeros(directions);
                    directions &= directions - 1;
                    RenderChunk next = (RenderChunk) access.ice$getRenderChunkOffset(origin, current,
                        FACES[direction], fog, maxChunkY);
                    if (next == null) continue;
                    int nextIndex = index(next);
                    int mark = visited[nextIndex];
                    if (mark == -epoch) {
                        if (!multipleRoots || exits[nextIndex] == 63) continue;
                    } else if (mark != epoch) {
                        TerrainRenderChunkIndexAccessor nextAccess = (TerrainRenderChunkIndexAccessor) next;
                        visited[nextIndex] = epoch;
                        if (!access.ice$isInFrustum(next, camera, nextAccess.ice$bounds(), frame)) {
                            // A rejected section must never accept a late entry.
                            exits[nextIndex] = 63;
                            visited[nextIndex] = -epoch;
                            continue;
                        }
                        infos[nextIndex] = access.ice$newRenderInfo(next, FACES[direction], 0);
                        queue[tail++] = nextIndex;
                        if (occlusion) {
                            exits[nextIndex] = 0;
                            visibility[nextIndex] = nextAccess.ice$visibilityMask();
                        }
                    }
                    if (!occlusion) continue;
                    int incoming = direction ^ 1;
                    long mask = visibility[nextIndex];
                    int allowed = mask >= 0 ? exits(mask, incoming) : fallbackExits(next, nextIndex, incoming);
                    if (mark == -epoch && (allowed & ~exits[nextIndex]) != 0) {
                        // Reuse the consumed prefix of the FIFO. Only previously
                        // emitted sections can enter this stack, at most once at
                        // a time. Each revisit adds at least one of six exits.
                        visited[nextIndex] = epoch;
                        queue[pending++] = nextIndex;
                    }
                    exits[nextIndex] |= allowed;
                }
            }
        }

        private int fallbackExits(RenderChunk section, int index, int incoming) {
            // Only the shared sentinel can reuse face rules across sections.
            if (section.getCompiledChunk() == CompiledChunk.DUMMY) {
                if (dummyMask < 0) dummyMask = dummyVisibility();
                visibility[index] = dummyMask;
                return exits(dummyMask, incoming);
            }
            TerrainRenderChunkIndexAccessor access = (TerrainRenderChunkIndexAccessor) section;
            int allowed = 0;
            for (int to = 0; to < 6; to++)
                if (access.ice$isVisible(FACES[incoming], FACES[to])) allowed |= 1 << to;
            return allowed;
        }

        private static long dummyVisibility() {
            long mask = 0L;
            for (int from = 0; from < 6; from++) for (int to = 0; to < 6; to++)
                if (CompiledChunk.DUMMY.isVisible(FACES[from], FACES[to])) mask |= 1L << (6 * from + to);
            return mask;
        }

        private static int index(RenderChunk chunk) {
            return ((TerrainRenderChunkIndexAccessor) chunk).ice$renderChunkIndex();
        }
    }
}
