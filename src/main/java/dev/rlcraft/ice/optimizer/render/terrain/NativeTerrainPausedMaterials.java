package dev.rlcraft.ice.optimizer.render.terrain;

import dev.rlcraft.ice.optimizer.compat.chunk.ChunkVertexBufferAccessor;
import java.util.IdentityHashMap;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import org.lwjgl.opengl.GL11;

/** F6 uses ordinary per-chunk VBOs but still needs OptiFine's material semantics. */
public final class NativeTerrainPausedMaterials {
    private static final IdentityHashMap<VertexBuffer, NativeTerrainPausedMaterials> MESHES = new IdentityHashMap<>();
    private final RenderChunk chunk;
    private final NativeTerrainMaterials materials;

    NativeTerrainPausedMaterials(RenderChunk chunk, NativeTerrainMaterials materials) {
        this.chunk = chunk;
        this.materials = materials;
    }

    public static NativeTerrainPausedMaterials capture(BufferBuilder builder) {
        TerrainUploadContext.Value context = TerrainUploadContext.take();
        if (context == null) return null;
        NativeTerrainMaterials materials = NativeTerrainMaterials.capture(builder, builder.getVertexCount(), context.getLayer());
        if (materials == null) return null;
        materials.resolve();
        return new NativeTerrainPausedMaterials(context.getChunk(), materials);
    }

    public static void publish(VertexBuffer buffer, NativeTerrainPausedMaterials mesh) {
        if (mesh != null) MESHES.put(buffer, mesh);
        else release(buffer);
    }

    static void release(VertexBuffer buffer) { MESHES.remove(buffer); }

    static boolean reset(boolean rebuild) {
        if (MESHES.isEmpty()) return false;
        if (!rebuild) {
            MESHES.clear();
            return false;
        }
        // The VBO can survive a resource reload while its sprite IDs cannot.
        // Invalidate counts without issuing GL calls against a lost context.
        IdentityHashMap<RenderChunk, Boolean> chunks = new IdentityHashMap<>();
        MESHES.forEach((buffer, mesh) -> {
            ((ChunkVertexBufferAccessor) buffer).ice$setVertexCount(0);
            chunks.put(mesh.chunk, Boolean.TRUE);
        });
        MESHES.clear();
        for (RenderChunk chunk : chunks.keySet()) {
            chunk.stopCompileTask();
            chunk.setNeedsUpdate(false);
        }
        return true;
    }

    public static void draw(VertexBuffer buffer,int mode) {
        NativeTerrainPausedMaterials mesh = MESHES.get(buffer);
        if (mesh == null) { buffer.drawArrays(mode); return; }
        NativeTerrainMaterials materials = mesh.materials;
        NativeTerrainTextureState state=new NativeTerrainTextureState();
        try {for(int i=0;i<materials.first.length;i++){state.bind(materials.texture(i));GL11.glDrawArrays(mode,materials.first[i],materials.count[i]);}}
        finally {state.close();}
    }
}
