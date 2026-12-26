package dev.rlcraft.ice.optimizer.render.terrain;

import dev.rlcraft.ice.optimizer.compat.chunk.*;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;
import sun.misc.Unsafe;
import static org.junit.Assert.*;

public class NativeTerrainTraversalTest {
    @Test public void onlyTheSharedDummyUsesTheCachedVisibilityFallback() throws Exception {
        Owner owner = new Owner();
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        for (int id : new int[]{1, 2}) {
            owner.chunks[id].mask = -1L;
            owner.chunks[id].compiled = CompiledChunk.DUMMY;
        }
        run(state, owner);
        assertEquals(Arrays.asList(0, 2, 1), owner.output);
        owner.output.clear();
        owner.chunks[1].compiled = new CompiledChunk() {
            @Override public boolean isVisible(EnumFacing from, EnumFacing to) { return true; }
        };
        run(state, owner);
        assertTrue(owner.output.contains(3));
    }

    @Test public void disablingOcclusionIgnoresLastFramesMasksAndStillTestsTheFrustum() throws Exception {
        Owner owner = new Owner();
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        owner.chunks[3].mask = 0;
        run(state, owner);
        assertEquals(Arrays.asList(0, 2, 1, 3), owner.output);
        owner.output.clear();
        owner.hidden = 5;
        Queue<Object> seeds = new ArrayDeque<>();
        seeds.add(new Info(owner.chunks[0]));
        state.traverse(owner, seeds, BlockPos.ORIGIN, null, 124, false, false, 256, 8, 8, 8, null);
        assertEquals(Arrays.asList(0, 2, 1, 3, 4), owner.output);
        owner.output.clear();
        run(state, owner);
        assertEquals(Arrays.asList(0, 2, 1, 3), owner.output);
    }

    @Test public void shuffledSpatialArrayKeepsBfsOrderAndMergesBothDiamondEntries() throws Exception {
        Owner owner = new Owner();
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        run(state, owner);
        assertEquals(Arrays.asList(0, 2, 1, 3, 5, 4), owner.output);
        assertEquals(1, owner.frustumCalls[3]);
    }
    @Test public void frustumRejectionIsVisitedOnceAndEpochWrapDoesNotRetainIt() throws Exception {
        Owner owner = new Owner();
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        owner.hidden = 3; run(state, owner);
        assertEquals(Arrays.asList(0, 2, 1), owner.output);
        assertEquals(1, owner.frustumCalls[3]);
        owner.hidden = -1; state.epoch = Integer.MAX_VALUE;
        owner.output.clear(); Arrays.fill(owner.frustumCalls, 0); run(state, owner);
        assertEquals(Arrays.asList(0, 2, 1, 3, 5, 4), owner.output);
        assertEquals(1, state.epoch);
    }
    @Test public void highCameraPreservesOptifineBoundarySeedsEvenIfOnlyOneSurvives() throws Exception {
        Owner owner = new Owner();
        owner.chunks[0].position = new BlockPos(0, 160, 0);
        owner.chunks[1].position = new BlockPos(16, 96, 0);
        owner.chunks[2].position = new BlockPos(0, 96, 16);
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        Queue<Object> seeds = new ArrayDeque<Object>();
        for (int count = 1; count <= 2; count++) {
            owner.output.clear();
            for (int i = 1; i <= count; i++) seeds.add(new Info(owner.chunks[i]));
            state.traverse(owner, seeds, new BlockPos(8, 168, 8), null, 1, true, false, 96, 8, 168, 8, null);
            assertEquals(Arrays.asList(1, 2).subList(0, count), owner.output);
        }
    }
    @Test public void lateSideEntryFromAnotherRootOpensTheShaftWithoutDuplicateDraws() throws Exception {
        Owner owner = new Owner();
        // Two roof sections above the same passage. The left column's top
        // blocks entry from above, but its east side leads into a shaft.
        int[][] positions = {{0,96},{16,96},{0,80},{16,80},{0,64},{0,48}};
        for (int i = 0; i < positions.length; i++) {
            Chunk chunk = owner.chunks[i];
            chunk.position = new BlockPos(positions[i][0], positions[i][1], 0);
            NativeTerrainRenderer.Section section = new NativeTerrainRenderer.Section(chunk);
            section.put(NativeTerrainSectionTest.mesh(section, 0));
            section.activeMask = 1;
            chunk.ice$nativeSection(section);
        }
        owner.chunks[2].mask = passage(EnumFacing.EAST, EnumFacing.DOWN);
        owner.chunks[3].mask = passage(EnumFacing.UP, EnumFacing.WEST);
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        for (int first : new int[] {0, 1}) {
            owner.output.clear();
            Arrays.fill(owner.frustumCalls, 0);
            NativeTerrainDrawQueue draws = new NativeTerrainDrawQueue();
            Queue<Object> seeds = new ArrayDeque<>();
            seeds.add(new Info(owner.chunks[first]));
            seeds.add(new Info(owner.chunks[1 - first]));
            state.traverse(owner, seeds, new BlockPos(24, 168, 8), null, 1, true, false, 96, 24, 168, 8, draws);
            assertEquals(Arrays.asList(first, 1 - first, 2 + first, 3 - first, 4, 5), owner.output);
            assertArrayEquals(new int[] {0, 0, 1, 1, 1, 1}, owner.frustumCalls);
            assertEquals(6, draws.counts[0]);
            for (int i = 0; i < 6; i++)
                assertSame(owner.chunks[owner.output.get(i)], draws.layers[0][i].section.chunk);
        }
    }
    @Test public void lateEntryCannotReviveAFrustumRejectedSection() throws Exception {
        Owner owner = new Owner();
        owner.hidden = 3;
        Queue<Object> seeds = new ArrayDeque<>();
        seeds.add(new Info(owner.chunks[1]));
        seeds.add(new Info(owner.chunks[2]));
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        state.traverse(owner, seeds, BlockPos.ORIGIN, null, 1, true, false, 256, 8, 8, 8, null);
        assertEquals(Arrays.asList(1, 2), owner.output);
        assertEquals(1, owner.frustumCalls[3]);
    }
    private static long passage(EnumFacing from, EnumFacing to) {
        return 1L << (from.ordinal() * 6 + to.ordinal()) | 1L << (to.ordinal() * 6 + from.ordinal());
    }
    @Test public void cameraOffsetCannotMoveTheSeedAboveOptifinesHeightLimit() throws Exception {
        Owner owner = new Owner();
        owner.chunks[0].position = new BlockPos(0, 96, 0);
        owner.chunks[1].position = new BlockPos(0, 112, 0);
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        Queue<Object> seeds = new ArrayDeque<Object>();
        seeds.add(new Info(owner.chunks[0]));
        state.traverse(owner, seeds, new BlockPos(8, 111, 8), null, 1, true, false, 96, 8, 113, 8, null);
        assertEquals(Collections.singletonList(0), owner.output);
    }
    @Test public void normalCameraOffsetStillCorrectsSingleSeed() throws Exception {
        Owner owner = new Owner();
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        Queue<Object> seeds = new ArrayDeque<Object>();
        seeds.add(new Info(owner.chunks[0]));
        state.traverse(owner, seeds, new BlockPos(15, 8, 8), null, 1, true, false, 256, 17, 8, 8, null);
        assertEquals(Integer.valueOf(1), owner.output.get(0));
    }
    @Test public void enclosedCameraAlreadyInRenderInfosIsDrawnWithoutExpandingNeighbors() throws Exception {
        Owner owner = new Owner();
        Chunk chunk = owner.chunks[0];
        NativeTerrainRenderer.Section section = new NativeTerrainRenderer.Section(chunk);
        section.put(NativeTerrainSectionTest.mesh(section, 0));
        section.activeMask = 1;
        chunk.ice$nativeSection(section);
        owner.visible.add(new Info(chunk));
        NativeTerrainDrawQueue draws = new NativeTerrainDrawQueue();
        NativeTerrainVisibility.State state = new NativeTerrainVisibility.State(owner.spatial);
        state.traverse(owner, new ArrayDeque<>(), BlockPos.ORIGIN, null, 1, true, false, 0, 8, 8, 8, draws);
        assertTrue(owner.output.isEmpty());
        assertArrayEquals(new int[]{1, 0, 0, 0}, draws.counts);
        assertSame(section.layers[0], draws.layers[0][0]);
    }
    private static void run(NativeTerrainVisibility.State state, Owner owner) {
        Queue<Object> seeds = new ArrayDeque<Object>(); seeds.add(new Info(owner.chunks[0]));
        state.traverse(owner, seeds, BlockPos.ORIGIN, null, 123, true, false, 256, 8, 8, 8, null);
    }
    private static final class Chunk extends RenderChunk implements TerrainRenderChunkIndexAccessor, NativeTerrainChunkAccessor {
        int id; BlockPos position; long mask;
        Object section;
        @Override public Object ice$nativeSection() { return section; }
        @Override public void ice$nativeSection(Object section) { this.section = section; }
        private Chunk() { super(null, null, 0); }
        @Override public BlockPos getPosition() { return position; }
        @Override public int ice$renderChunkIndex() { return id; }
        @Override public boolean ice$setFrameIndex(int frame) { throw new AssertionError("redundant vanilla tracking"); }
        @Override public Object ice$bounds() { return null; }
        @Override public long ice$visibilityMask() { return mask; }
        CompiledChunk compiled;
        @Override public CompiledChunk getCompiledChunk() { return compiled; }
        @Override public boolean ice$isVisible(Object from, Object to) {
            if (compiled == null || compiled == CompiledChunk.DUMMY) throw new AssertionError("mask available");
            return compiled.isVisible((EnumFacing) from, (EnumFacing) to);
        }
    }
    private static final class Info implements TerrainRenderInfoAccessor {
        final Chunk chunk; Info(Chunk chunk) { this.chunk = chunk; }
        public Object ice$renderChunk() { return chunk; }
        public Object ice$incomingDirection() { return null; }
        public byte ice$pathDirections() { return 0; }
        public int ice$counter() { return 0; }
        public void ice$setDirection(byte previous, Object direction) { }
        public boolean ice$isCanonicalRenderInfo() { return true; }
    }
    private static final class Owner implements TerrainVisibilityAccessor, NativeTerrainWorldAccessor {
        final Chunk[] chunks = new Chunk[6];
        final Object[] spatial = new Object[6];
        final List<Integer> output = new ArrayList<Integer>();
        final List<Info> visible = new ArrayList<Info>();
        final int[] frustumCalls = new int[6];
        int hidden = -1;
        Owner() throws Exception {
            Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
            Unsafe unsafe = (Unsafe) field.get(null);
            int[][] positions = {{0,0},{16,0},{0,16},{16,16},{32,16},{16,32}};
            for (int i=0;i<6;i++) {
                Chunk chunk = (Chunk) unsafe.allocateInstance(Chunk.class);
                chunk.id=i;chunk.position=new BlockPos(positions[i][0],0,positions[i][1]);chunk.mask=(1L<<36)-1;
                chunks[i]=chunk;spatial[5-i]=chunk;
            }
            chunks[3].mask = 1L << (EnumFacing.WEST.ordinal()*6+EnumFacing.EAST.ordinal())
                | 1L << (EnumFacing.NORTH.ordinal()*6+EnumFacing.SOUTH.ordinal());
        }
        public Object ice$cameraSection(Object position) {
            BlockPos pos = (BlockPos) position;
            BlockPos wanted = new BlockPos(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
            for (Chunk chunk : chunks) if (chunk.position.equals(wanted)) return chunk;
            return null;
        }
        public List ice$renderInfos() { return visible; }
        public List ice$renderInfosEntities() { return null; }
        public List ice$renderInfosTileEntities() { return null; }
        public boolean ice$isOptifineTraversal() { return true; }
        public void ice$appendRenderInfo(Object info,Object chunk) { assertSame(chunk,((Info)info).chunk);output.add(((Chunk)chunk).id); }
        public Object[] ice$renderChunks() { return spatial; }
        public Object[] ice$directions() { return EnumFacing.values(); }
        public Object ice$getRenderChunkOffset(Object origin,Object chunk,Object direction,boolean fog,int distance) {
            BlockPos wanted=((Chunk)chunk).position.offset((EnumFacing)direction,16);
            if (wanted.getY() > distance) return null;
            for(Chunk candidate:chunks)if(candidate.position.equals(wanted))return candidate;
            return null;
        }
        public Object ice$oppositeDirection(Object direction) { return ((EnumFacing)direction).getOpposite(); }
        public Object ice$newRenderInfo(Object chunk,Object direction,int counter) { return new Info((Chunk)chunk); }
        public boolean ice$isInFrustum(Object chunk,Object camera,Object bounds,int frame) {
            int id=((Chunk)chunk).id;frustumCalls[id]++;return id!=hidden;
        }
    }
}
