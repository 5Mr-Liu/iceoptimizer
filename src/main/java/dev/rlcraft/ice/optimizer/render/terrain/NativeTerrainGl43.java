package dev.rlcraft.ice.optimizer.render.terrain;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;
import net.minecraft.client.renderer.GlStateManager;

/** Page-local indirect commands with the original front-to-back or translucent order. */
final class NativeTerrainGl43 extends NativeTerrainBackend {
    final NativeTerrainPages43 pages;
    private final long[] regions = new long[256];
    private final NativeTerrainPages.Page[] regionPages = new NativeTerrainPages.Page[regions.length];
    private NativeTerrainPages.Page boundPage;
    private final NativeTerrainStorage commands = new NativeTerrainStorage(1);
    private ByteBuffer submissions = BufferUtils.createByteBuffer(32768);
    private IntBuffer submissionInts = submissions.asIntBuffer();
    private final NativeTerrainCommandData commandData = new NativeTerrainCommandData();
    private final boolean radialFogSupported;
    private int vao, program, vaoCommands;
    private int fogModeLocation, fogDistanceLocation;
    private boolean announced;

    NativeTerrainGl43(int stride) {
        this(stride, NativeTerrainPages.PAGE_VERTICES,
            GLContext.getCapabilities().OpenGL44 || GLContext.getCapabilities().GL_ARB_buffer_storage);
    }

    NativeTerrainGl43(int stride, int pageVertices, boolean persistent) {
        super(stride);
        pages = new NativeTerrainPages43(stride, pageVertices, persistent);
        radialFogSupported = NativeTerrainStartup.radialFogSupported();
        vao = GL30.glGenVertexArrays();
        // OptiFine owns the pack program, uniforms, textures and draw buffers.
        // The native arena must not replace it with ICE's unlit/fog program.
        if (shaderPack) return;
        program = NativeTerrainProgram.link(false);
        int previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL20.glUseProgram(program);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "iceAtlas"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "iceLightmap"), 1);
        fogModeLocation = GL20.glGetUniformLocation(program, "iceFogMode");
        fogDistanceLocation = GL20.glGetUniformLocation(program, "iceFogDistance");
        GL20.glUseProgram(previous);
    }

    @Override boolean retireBeforeUpload() { return true; }

    @Override NativeTerrainAllocation upload(ByteBuffer source, int count) {
        return upload(source, count, 0L);
    }

    @Override NativeTerrainAllocation upload(ByteBuffer source, int count, long region) {
        int hint = (Long.hashCode(region) * 0x9e3779b9) >>> 24;
        NativeTerrainPages.Page preferred = regions[hint] == region ? regionPages[hint] : null;
        try {
            NativeTerrainAllocation mesh = pages.upload(source, count, preferred);
            regions[hint] = region;
            regionPages[hint] = pages.page(mesh.vertexFirst(mesh.parts() - 1));
            return mesh;
        } finally { pages.finishReplacement(); }
    }

    @Override void free(NativeTerrainAllocation mesh) { pages.free(mesh); }
    @Override void freeForReplacement(NativeTerrainAllocation mesh) { pages.free(mesh, true); }
    @Override void uploadIndices(ByteBuffer source, int[] copies, int count) { pages.uploadIndices(source, copies, count); }
    @Override long geometryCapacityBytes() { return pages.geometryBytes(); }

    private void bindPage(NativeTerrainPages.Page page) {
        if (boundPage == page) return;
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, page.indices);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, page.vertices);
        if (shaderPack) NativeTerrainShaderPack.setupArrays();
        else {
            attribute(8, 3, GL11.GL_FLOAT, false, stride, 0L);
            attribute(9, 4, GL11.GL_UNSIGNED_BYTE, true, stride, 12L);
            attribute(10, 2, GL11.GL_FLOAT, false, stride, 16L);
            attribute(11, 2, GL11.GL_SHORT, false, stride, 24L);
        }
        boundPage = page;
    }

    private int pageRunEnd(int[] words, int base, int first, int end, NativeTerrainPages.Page page) {
        int last = first + 1;
        while (last < end && words[base + last * 5 + 3] / pages.pageVertices == page.id
            && (drawMaterials == null || drawMaterials[last] == drawMaterials[first])) last++;
        return last;
    }

    @Override void submit(int[] submissionWords, int commandBase, int start, int count) {
        if (shaderPack) {
            submitShaderPack(submissionWords, commandBase, start, count);
            return;
        }
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousArray = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int previousIndirect = GL11.glGetInteger(GL40.GL_DRAW_INDIRECT_BUFFER_BINDING);
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        boolean restart = GL11.glIsEnabled(GL31.GL_PRIMITIVE_RESTART);
        boolean fixedRestart = GL11.glIsEnabled(GL43.GL_PRIMITIVE_RESTART_FIXED_INDEX);
        NativeTerrainTextureState textures = drawMaterials == null ? null : new NativeTerrainTextureState();
        try {
            if (restart) GL11.glDisable(GL31.GL_PRIMITIVE_RESTART);
            if (fixedRestart) GL11.glDisable(GL43.GL_PRIMITIVE_RESTART_FIXED_INDEX);
            GL30.glBindVertexArray(vao);
            if (vaoCommands != commands.buffer) {
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, commands.buffer);
                attribute(12, 4, GL11.GL_FLOAT, false, 16, 0L);
                GL33.glVertexAttribDivisor(12, 1);
                vaoCommands = commands.buffer;
            }
            GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, commands.buffer);
            GL20.glUseProgram(program);
            GL20.glUniform1i(fogModeLocation,
                GL11.glIsEnabled(GL11.GL_FOG) ? GL11.glGetInteger(GL11.GL_FOG_MODE) : 0);
            GL20.glUniform1i(fogDistanceLocation,
                radialFogSupported && GL11.glGetInteger(0x855A) == 0x855B ? 1 : 0);
            for (int first = start, end = start + count; first < end;) {
                NativeTerrainPages.Page page = pages.page(submissionWords[commandBase + first * 5 + 3]);
                int last = pageRunEnd(submissionWords, commandBase, first, end, page);
                bindPage(page);
                if (textures != null) textures.bind(drawMaterials[first]);
                GL43.glMultiDrawElementsIndirect(GL11.GL_QUADS, GL11.GL_UNSIGNED_SHORT,
                    commandBase * 4L + first * 20L, last - first, 20);
                first = last;
            }
        } finally {
            if (textures != null) textures.close();
            if (restart) GL11.glEnable(GL31.GL_PRIMITIVE_RESTART);
            if (fixedRestart) GL11.glEnable(GL43.GL_PRIMITIVE_RESTART_FIXED_INDEX);
            GL20.glUseProgram(previousProgram);
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArray);
            GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, previousIndirect);
        }
        if (!announced) {
            announced = true;
            System.out.println("ICE_NATIVE_TERRAIN active: resident geometry, ordered MDI, ICE shaders; fixed pages; persistent upload=" + pages.persistent());
        }
    }

    private void submitShaderPack(int[] submissionWords, int commandBase, int start, int count) {
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousArray = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        boolean restart = GL11.glIsEnabled(GL31.GL_PRIMITIVE_RESTART);
        boolean fixedRestart = GL11.glIsEnabled(GL43.GL_PRIMITIVE_RESTART_FIXED_INDEX);
        try {
            if (restart) GL11.glDisable(GL31.GL_PRIMITIVE_RESTART);
            if (fixedRestart) GL11.glDisable(GL43.GL_PRIMITIVE_RESTART_FIXED_INDEX);
            GL30.glBindVertexArray(vao);
            for (int first = start, end = start + count; first < end;) {
                NativeTerrainPages.Page page = pages.page(submissionWords[commandBase + first * 5 + 3]);
                int last = pageRunEnd(submissionWords, commandBase, first, end, page);
                bindPage(page);
                NativeTerrainShaderPack.draw(submissionWords, commandBase, first, last - first, page.id * pages.pageVertices);
                first = last;
            }
        } finally {
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArray);
            if (restart) GL11.glEnable(GL31.GL_PRIMITIVE_RESTART);
            if (fixedRestart) GL11.glEnable(GL43.GL_PRIMITIVE_RESTART_FIXED_INDEX);
            GlStateManager.resetColor();
        }
        if (!announced) {
            announced = true;
            System.out.println("ICE_NATIVE_TERRAIN active: resident geometry, ordered indexed draws, OptiFine shader pack; fixed pages; persistent upload=" + pages.persistent());
        }
    }

    private static void attribute(int index, int size, int type, boolean normalized, int stride, long offset) {
        GL20.glEnableVertexAttribArray(index);
        GL20.glVertexAttribPointer(index, size, type, normalized, stride, offset);
    }

    @Override void prepare(int[] words, int bytes) {
        if (shaderPack || bytes == 0) return;
        int changed = commandData.changedBytes(words, bytes);
        if (changed == 0) return;
        if (submissions.capacity() < changed) {
            submissions = BufferUtils.createByteBuffer(
                (int) Math.max(changed, Math.min(Integer.MAX_VALUE - 8L, submissions.capacity() * 2L)));
            submissionInts = submissions.asIntBuffer();
        }
        submissions.clear();
        submissions.limit(changed);
        submissionInts.clear();
        submissionInts.put(words, 0, changed / 4);
        int commandBase = bytes / 36 * 4;
        for (int i = commandBase + 2; i < changed / 4; i += 5) {
            submissionInts.put(i, pages.local(words[i]));
            submissionInts.put(i + 1, pages.local(words[i + 1]));
        }
        // Stable resident commands, with orphaning confined to the copy stream.
        // Preserve the Intel workaround: never orphan an indirect/attribute
        // buffer. An unchanged command suffix remains resident on camera moves.
        commands.ensure(bytes);
        pages.uploadCommands(submissions, commands);
        commandData.uploaded(words, bytes, changed);
    }

    @Override void delete() {
        GL30.glDeleteVertexArrays(vao);
        commands.delete();
        pages.delete();
        if (program != 0) GL20.glDeleteProgram(program);
    }
}
