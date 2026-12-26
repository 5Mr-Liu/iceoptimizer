package dev.rlcraft.ice.hooks;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import dev.rlcraft.ice.optimizer.compat.chunk.TerrainVisibilityMaskAccessor;
import java.io.File;
import java.io.InputStream;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.junit.Assume;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import net.minecraft.util.EnumFacing;

public final class PrimitiveTerrainVisibilityAdapterTest {
    @Test public void nativeCapturedChunkPublishesBothCompiledAndDummyWrites() throws Exception {
        File captured = new File("C:/Users/32884/.codex/scratch/ice-fps-target/live-130-native-build3-coarse-v2/ice-benchmark/class-dump/net_minecraft_client_renderer_chunk_RenderChunk.class");
        Assume.assumeTrue("captured pack RenderChunk", captured.isFile());
        byte[] source = java.nio.file.Files.readAllBytes(captured.toPath());
        dev.rlcraft.ice.early.EarlyRendererOwnership.initialize(false, true);
        try {
            byte[] transformed = transform(PrimitiveTerrainVisibilityAdapter.Part.RENDER_CHUNK,
                PrimitiveTerrainVisibilityAdapter.RENDER_CHUNK, source);
            verify(transformed, PrimitiveTerrainVisibilityAdapter.RENDER_CHUNK);
            assertTrue(hasInterface(transformed,"dev/rlcraft/ice/optimizer/compat/chunk/NativeTerrainChunkAccessor"));
            assertTrue(hasMethod(transformed,"ice$nativeSection","()Ljava/lang/Object;"));
            assertTrue(hasMethod(transformed,"ice$nativeSection","(Ljava/lang/Object;)V"));
            final int[] writes = {0};
            new ClassReader(source).accept(new ClassVisitor(Opcodes.ASM5) {
                @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM5) {
                        @Override public void visitFieldInsn(int opcode,String owner,String name,String desc) {
                            if(opcode==Opcodes.PUTFIELD && name.equals("field_178590_b"))writes[0]++;
                        }
                    };
                }
            },ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
            assertTrue(writes[0]>=3);
            assertEquals(writes[0],countCalls(transformed,NativeTerrainFrameAdapter.RENDERER,"publish",
                "(Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/client/renderer/chunk/CompiledChunk;)V"));
            assertRepositionHook(transformed);
        } finally { dev.rlcraft.ice.early.EarlyRendererOwnership.initialize(false); }
    }

    private static void assertRepositionHook(byte[] transformed) {
        assertEquals(1, countCallsInMethod(transformed, "func_189562_a", NativeTerrainFrameAdapter.RENDERER,
            "onReposition", "(Lnet/minecraft/client/renderer/chunk/RenderChunk;II)V"));
    }

    @Test public void nativeSlotAndVisibilityHooksVerifyOnOptifineG5() throws Exception {
        try (OptifinePatchedClassSupport support = OptifinePatchedClassSupport.openOrSkip()) {
            byte[] chunk = support.patchAndRemap("bxr", "net.minecraft.client.renderer.chunk.RenderChunk");
            dev.rlcraft.ice.early.EarlyRendererOwnership.initialize(false, true);
            try {
                byte[] transformed = transform(PrimitiveTerrainVisibilityAdapter.Part.RENDER_CHUNK,
                    PrimitiveTerrainVisibilityAdapter.RENDER_CHUNK, chunk);
                verify(transformed, PrimitiveTerrainVisibilityAdapter.RENDER_CHUNK);
                assertRepositionHook(transformed);
                byte[] original = support.patchAndRemap("buy", "net.minecraft.client.renderer.RenderGlobal");
                byte[] global = transform(PrimitiveTerrainVisibilityAdapter.Part.RENDER_GLOBAL,
                    PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL, original);
                verify(global, PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL);
                assertEquals(1, countCallsInMethod(global, "func_174970_a", NativeTerrainFrameAdapter.RENDERER,
                    "beginFrame", "(Lnet/minecraft/client/renderer/RenderGlobal;)V"));
                assertNearSubmissionCleanup(global);
                assertEquals(countCallsInMethod(original, "func_174970_a",
                        "java/util/Set", "remove", "(Ljava/lang/Object;)Z"),
                    countCallsInMethod(global, NativeTerrainPauseAdapter.PREFIX + "func_174970_a",
                        "java/util/Set", "remove", "(Ljava/lang/Object;)Z"));
            } finally { dev.rlcraft.ice.early.EarlyRendererOwnership.initialize(false); }
        }
    }

    private static void assertNearSubmissionCleanup(byte[] global) {
        ClassNode type = new ClassNode();
        new ClassReader(global).accept(type, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        int guards = 0;
        for (MethodNode method : type.methods) {
            if (!"func_174970_a".equals(method.name)) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode) || !"func_178507_a".equals(((MethodInsnNode) insn).name)) continue;
                int slot = ((VarInsnNode) insn.getPrevious()).var;
                JumpInsnNode reject = (JumpInsnNode) insn.getNext();
                assertEquals(Opcodes.IFEQ, reject.getOpcode());
                java.util.List<String> cleaned = new java.util.ArrayList<>();
                // Rejection must skip the dirty flag clear AND both removals.
                for (AbstractInsnNode n = reject.getNext(); n != reject.label; n = n.getNext()) {
                    if (!(n instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) n;
                    assertEquals(slot, ((VarInsnNode) n.getPrevious()).var);
                    if ("func_188282_m".equals(call.name)) cleaned.add("clear");
                    else {
                        assertEquals("java/util/Set", call.owner);
                        assertEquals("remove", call.name);
                        cleaned.add(((FieldInsnNode) n.getPrevious().getPrevious()).name);
                    }
                }
                assertEquals(java.util.Arrays.asList("clear", "chunksToUpdatePrev", "chunksToUpdateForced"), cleaned);
                guards++;
            }
        }
        assertEquals(1, guards);
    }
    @Test public void nativeCapturedOptifineClassRetainsTheShaderTraversal() throws Exception {
        File captured = new File("C:/Users/32884/.codex/scratch/ice-fps-target/live-130-native-build3-coarse-v2/ice-benchmark/class-dump/net_minecraft_client_renderer_RenderGlobal.class");
        Assume.assumeTrue("captured pack RenderGlobal", captured.isFile());
        dev.rlcraft.ice.early.EarlyRendererOwnership.initialize(false, true);
        try {
            byte[] transformed = transform(PrimitiveTerrainVisibilityAdapter.Part.RENDER_GLOBAL,
                PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL, java.nio.file.Files.readAllBytes(captured.toPath()));
            verify(transformed, PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL);
            assertEquals(1, countCallsInMethod(transformed, "pauseChunkUpdates",
                "dev/rlcraft/ice/optimizer/client/ClientOptimizerRuntime", "beforeShaderPackChange", "()V"));
            assertTrue(hasMethod(transformed, NativeTerrainPauseAdapter.PREFIX + "func_174970_a",
                PrimitiveTerrainVisibilityAdapter.SETUP_TERRAIN_DESC));
            assertEquals(1,countCallsInMethod(transformed,NativeTerrainPauseAdapter.PREFIX + "func_174977_a",
                ModernTerrainAdapter.CONTAINER,"func_178002_a",
                "(Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/util/BlockRenderLayer;)V"));
            assertEquals(1,countCalls(transformed,NativeTerrainFrameAdapter.RENDERER,"beginFrame",
                "(Lnet/minecraft/client/renderer/RenderGlobal;)V"));
            assertEquals(1,countCalls(transformed,NativeTerrainFrameAdapter.RENDERER,"prepareLayer",
                "(Ljava/lang/Object;Ljava/lang/Object;Lnet/minecraft/util/BlockRenderLayer;)I"));
            assertEquals(1,countCalls(transformed,NativeTerrainFrameAdapter.VISIBILITY,"traverse",
                "(Ljava/lang/Object;Ljava/util/Queue;Ljava/lang/Object;Ljava/lang/Object;IZZILnet/minecraft/entity/Entity;D)V"));
            assertEquals(0,countCalls(transformed,PrimitiveTerrainVisibilityAdapter.BRIDGE,"tryTraverse",
                "(Ljava/lang/Object;Ljava/util/Queue;Ljava/lang/Object;Ljava/lang/Object;IZZIZ)Z"));
            assertEquals(1,countCallsInMethod(transformed,"func_174970_a","java/util/Deque","poll","()Ljava/lang/Object;"));
            assertEquals(0,countCallsInMethod(transformed,"func_174977_a",ModernTerrainAdapter.CONTAINER,"func_178002_a",
                "(Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/util/BlockRenderLayer;)V"));
            assertEquals(0,countCallsInMethod(transformed,"ice$appendRenderInfo","net/optifine/util/ChunkUtils",
                "hasEntities","(Lnet/minecraft/world/chunk/Chunk;)Z"));
            assertEquals(0,countCallsInMethod(transformed,"ice$appendRenderInfo",PrimitiveTerrainVisibilityAdapter.COMPILED_CHUNK,
                "func_178485_b","()Ljava/util/List;"));
            assertEquals(1,countCallsInMethod(transformed,"ice$appendRenderInfo","java/util/List","add","(Ljava/lang/Object;)Z"));
        } finally { dev.rlcraft.ice.early.EarlyRendererOwnership.initialize(false); }
    }

    @Test public void entityListRemainsWhenRenderLibDoesNotUnconditionallySkipItsConsumer() throws Exception {
        File captured = new File("C:/Users/32884/.codex/scratch/ice-fps-target/live-130-native-build3-coarse-v2/ice-benchmark/class-dump/net_minecraft_client_renderer_RenderGlobal.class");
        Assume.assumeTrue("captured pack RenderGlobal",captured.isFile());
        ClassNode node=new ClassNode(Opcodes.ASM5);
        new ClassReader(java.nio.file.Files.readAllBytes(captured.toPath())).accept(node,ClassReader.EXPAND_FRAMES);
        boolean changed=false;
        for(MethodNode method:node.methods) for(org.objectweb.asm.tree.AbstractInsnNode n:method.instructions.toArray()) {
            if(!(n instanceof org.objectweb.asm.tree.MethodInsnNode))continue;
            org.objectweb.asm.tree.MethodInsnNode call=(org.objectweb.asm.tree.MethodInsnNode)n;
            if(!call.owner.equals("meldexun/renderlib/renderer/EntityRenderManager") || !call.name.equals("renderEntities"))continue;
            org.objectweb.asm.tree.AbstractInsnNode zero=n.getNext();
            while(zero.getOpcode()<0)zero=zero.getNext();
            assertEquals(Opcodes.ICONST_0,zero.getOpcode());
            method.instructions.set(zero,new org.objectweb.asm.tree.InsnNode(Opcodes.ICONST_1));
            changed=true;
        }
        assertTrue(changed);
        ClassWriter writer=new ClassWriter(0);node.accept(writer);
        dev.rlcraft.ice.early.EarlyRendererOwnership.initialize(false,true);
        try {
            byte[] transformed=transform(PrimitiveTerrainVisibilityAdapter.Part.RENDER_GLOBAL,
                PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL,writer.toByteArray());
            verify(transformed,PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL);
            assertEquals(1,countCallsInMethod(transformed,"ice$appendRenderInfo","net/optifine/util/ChunkUtils",
                "hasEntities","(Lnet/minecraft/world/chunk/Chunk;)Z"));
            assertEquals(0,countCallsInMethod(transformed,"ice$appendRenderInfo",PrimitiveTerrainVisibilityAdapter.COMPILED_CHUNK,
                "func_178485_b","()Ljava/util/List;"));
        } finally {dev.rlcraft.ice.early.EarlyRendererOwnership.initialize(false);}
    }

    @Test
    public void syntheticSrgLoopGetsOneTransactionalDecisionAndCompletionHook() {
        byte[] transformed = transform(PrimitiveTerrainVisibilityAdapter.Part.RENDER_GLOBAL,
            PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL, syntheticRenderGlobal());
        assertTrue(hasInterface(transformed,
            PrimitiveTerrainVisibilityAdapter.GLOBAL_ACCESS));
        assertEquals(1, countCalls(transformed,
            PrimitiveTerrainVisibilityAdapter.BRIDGE, "tryTraverse",
            "(Ljava/lang/Object;Ljava/util/Queue;Ljava/lang/Object;Ljava/lang/Object;IZZIZ)Z"));
        assertEquals(1, countCalls(transformed,
            PrimitiveTerrainVisibilityAdapter.BRIDGE, "afterTraversal",
            "(Ljava/lang/Object;Z)V"));
        assertTrue(hasMethod(transformed, "ice$getRenderChunkOffset",
            "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;ZI)Ljava/lang/Object;"));
        assertTrue(hasMethod(transformed, "ice$isInFrustum",
            "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;I)Z"));
    }

    @Test
    public void realForgeSrgClassesAllAcceptTheCompleteVisibilityAdapter() throws Exception {
        String configured = System.getProperty("ice.minecraft.srg.jar", "").trim();
        Assume.assumeTrue("run with -PminecraftSrgJar=<forge-1.12.2-14.23.5.2860-srg.jar>",
            !configured.isEmpty());
        File file = new File(configured);
        Assume.assumeTrue(file.isFile());
        Map<PrimitiveTerrainVisibilityAdapter.Part, String> classes =
            new EnumMap<PrimitiveTerrainVisibilityAdapter.Part, String>(
                PrimitiveTerrainVisibilityAdapter.Part.class);
        classes.put(PrimitiveTerrainVisibilityAdapter.Part.RENDER_GLOBAL,
            PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL);
        classes.put(PrimitiveTerrainVisibilityAdapter.Part.RENDER_INFO,
            PrimitiveTerrainVisibilityAdapter.RENDER_INFO);
        classes.put(PrimitiveTerrainVisibilityAdapter.Part.RENDER_CHUNK,
            PrimitiveTerrainVisibilityAdapter.RENDER_CHUNK);
        classes.put(PrimitiveTerrainVisibilityAdapter.Part.COMPILED_CHUNK,
            PrimitiveTerrainVisibilityAdapter.COMPILED_CHUNK);
        classes.put(PrimitiveTerrainVisibilityAdapter.Part.SET_VISIBILITY,
            PrimitiveTerrainVisibilityAdapter.SET_VISIBILITY);
        JarFile jar = new JarFile(file);
        try {
            for (Map.Entry<PrimitiveTerrainVisibilityAdapter.Part, String> entry
                : classes.entrySet()) {
                byte[] transformed = transform(entry.getKey(), entry.getValue(),
                    read(jar, entry.getValue()));
                verify(transformed, entry.getValue());
            }
        } finally {
            jar.close();
        }
    }

    @Test
    public void reviewedOptifineDequeTraversalAndPackedRenderInfoAreFullyAdapted()
        throws Exception {
        OptifinePatchedClassSupport support = OptifinePatchedClassSupport.openOrSkip();
        try {
            byte[] global = support.patchAndRemap("buy",
                "net.minecraft.client.renderer.RenderGlobal");
            byte[] transformedGlobal = transform(
                PrimitiveTerrainVisibilityAdapter.Part.RENDER_GLOBAL,
                PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL, global);
            verify(transformedGlobal, PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL);
            assertEquals(1, countCalls(transformedGlobal,
                PrimitiveTerrainVisibilityAdapter.BRIDGE, "tryTraverse",
                "(Ljava/lang/Object;Ljava/util/Queue;Ljava/lang/Object;"
                    + "Ljava/lang/Object;IZZIZ)Z"));
            assertTrue(hasMethod(transformedGlobal, "ice$appendRenderInfo",
                "(Ljava/lang/Object;Ljava/lang/Object;)V"));
            assertTrue(hasMethod(transformedGlobal, "ice$renderInfosEntities",
                "()Ljava/util/List;"));
            assertEquals(1, countCallsInMethod(transformedGlobal, "ice$newRenderInfo",
                PrimitiveTerrainVisibilityAdapter.RENDER_CHUNK,
                "getRenderInfo", "()L" + PrimitiveTerrainVisibilityAdapter.RENDER_INFO
                    + ";"));
            assertEquals(1, countCallsInMethod(transformedGlobal, "ice$newRenderInfo",
                PrimitiveTerrainVisibilityAdapter.RENDER_INFO, "access$000",
                "(L" + PrimitiveTerrainVisibilityAdapter.RENDER_INFO + ";L"
                    + PrimitiveTerrainVisibilityAdapter.ENUM_FACING + ";I)V"));

            byte[] info = support.patchAndRemap("buy$a",
                "net.minecraft.client.renderer.RenderGlobal$ContainerLocalRenderInformation");
            byte[] transformedInfo = transform(
                PrimitiveTerrainVisibilityAdapter.Part.RENDER_INFO,
                PrimitiveTerrainVisibilityAdapter.RENDER_INFO, info);
            verify(transformedInfo, PrimitiveTerrainVisibilityAdapter.RENDER_INFO);
            assertTrue(hasInterface(transformedInfo,
                PrimitiveTerrainVisibilityAdapter.INFO_ACCESS));
            assertTrue(hasMethod(transformedInfo, "ice$pathDirections", "()B"));
            assertTrue(hasMethod(transformedInfo, "ice$counter", "()I"));
        } finally {
            support.close();
        }
    }

    @Test
    public void setVisibilityMirrorTracksSymmetricSetClearAndAllOperations()
        throws Exception {
        byte[] transformed = transform(PrimitiveTerrainVisibilityAdapter.Part.SET_VISIBILITY,
            PrimitiveTerrainVisibilityAdapter.SET_VISIBILITY, syntheticSetVisibility());
        Class<?> type = new ByteLoader(getClass().getClassLoader()).define(
            PrimitiveTerrainVisibilityAdapter.SET_VISIBILITY.replace('/', '.'), transformed);
        Object instance = type.newInstance();
        type.getMethod("func_178619_a", EnumFacing.class, EnumFacing.class,
            boolean.class).invoke(instance, EnumFacing.DOWN, EnumFacing.EAST, true);
        long expected = 1L << (EnumFacing.DOWN.ordinal() * 6 + EnumFacing.EAST.ordinal());
        expected |= 1L << (EnumFacing.EAST.ordinal() * 6 + EnumFacing.DOWN.ordinal());
        assertEquals(expected,
            ((TerrainVisibilityMaskAccessor) instance).ice$visibilityMask());
        type.getMethod("func_178619_a", EnumFacing.class, EnumFacing.class,
            boolean.class).invoke(instance, EnumFacing.DOWN, EnumFacing.EAST, false);
        assertEquals(0L, ((TerrainVisibilityMaskAccessor) instance).ice$visibilityMask());
        type.getMethod("func_178618_a", boolean.class).invoke(instance, true);
        assertEquals((1L << 36) - 1L,
            ((TerrainVisibilityMaskAccessor) instance).ice$visibilityMask());
        type.getMethod("func_178618_a", boolean.class).invoke(instance, false);
        assertEquals(0L, ((TerrainVisibilityMaskAccessor) instance).ice$visibilityMask());
    }

    private static byte[] transform(PrimitiveTerrainVisibilityAdapter.Part part,
                                    String className, byte[] original) {
        byte[] transformed = new PrimitiveTerrainVisibilityAdapter(part).transform(
            className, original, new TargetSpec(className, "modern-visibility-grid",
                "test", Collections.<String>emptySet()));
        new ClassReader(transformed);
        return transformed;
    }

    private static void verify(byte[] bytes, String expectedName) throws Exception {
        ClassNode expanded = new ClassNode(Opcodes.ASM5);
        new ClassReader(bytes).accept(expanded, ClassReader.EXPAND_FRAMES);
        assertEquals(expectedName, expanded.name);
        for (MethodNode method : expanded.methods) {
            Analyzer<BasicValue> analyzer = new Analyzer<BasicValue>(new BasicVerifier());
            analyzer.analyze(expanded.name, method);
        }
    }

    private static byte[] syntheticRenderGlobal() {
        String global = PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL;
        String info = PrimitiveTerrainVisibilityAdapter.RENDER_INFO;
        String chunk = PrimitiveTerrainVisibilityAdapter.RENDER_CHUNK;
        String facing = PrimitiveTerrainVisibilityAdapter.ENUM_FACING;
        String camera = PrimitiveTerrainVisibilityAdapter.CAMERA;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V1_6, Opcodes.ACC_PUBLIC, global, null,
            "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PRIVATE, "field_72755_R", "Ljava/util/List;",
            null, null).visitEnd();
        writer.visitField(Opcodes.ACC_PRIVATE, "field_175008_n",
            "L" + PrimitiveTerrainVisibilityAdapter.VIEW_FRUSTUM + ";", null, null)
            .visitEnd();
        MethodVisitor setup = writer.visitMethod(Opcodes.ACC_PUBLIC,
            PrimitiveTerrainVisibilityAdapter.SETUP_TERRAIN,
            PrimitiveTerrainVisibilityAdapter.SETUP_TERRAIN_DESC, null, null);
        setup.visitCode();
        setup.visitLdcInsn("iteration");
        setup.visitMethodInsn(Opcodes.INVOKESTATIC, "test/Profiler", "func_76320_a",
            "(Ljava/lang/String;)V", false);
        org.objectweb.asm.Label loop = new org.objectweb.asm.Label();
        org.objectweb.asm.Label exit = new org.objectweb.asm.Label();
        org.objectweb.asm.Label pathDone = new org.objectweb.asm.Label();
        setup.visitLabel(loop);
        setup.visitVarInsn(Opcodes.ALOAD, 23);
        setup.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Queue", "isEmpty",
            "()Z", true);
        setup.visitJumpInsn(Opcodes.IFNE, exit);
        setup.visitVarInsn(Opcodes.ALOAD, 23);
        setup.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Queue", "poll",
            "()Ljava/lang/Object;", true);
        setup.visitTypeInsn(Opcodes.CHECKCAST, info);
        setup.visitVarInsn(Opcodes.ASTORE, 25);
        setup.visitInsn(Opcodes.ACONST_NULL);
        setup.visitTypeInsn(Opcodes.CHECKCAST, chunk);
        setup.visitVarInsn(Opcodes.ASTORE, 27);
        setup.visitInsn(Opcodes.ACONST_NULL);
        setup.visitTypeInsn(Opcodes.CHECKCAST, facing);
        setup.visitVarInsn(Opcodes.ASTORE, 30);
        setup.visitVarInsn(Opcodes.ALOAD, 0);
        setup.visitVarInsn(Opcodes.ALOAD, 21);
        setup.visitVarInsn(Opcodes.ALOAD, 27);
        setup.visitVarInsn(Opcodes.ALOAD, 30);
        setup.visitMethodInsn(Opcodes.INVOKESPECIAL, global, "func_181562_a",
            "(Lnet/minecraft/util/math/BlockPos;L" + chunk + ";L" + facing
                + ";)L" + chunk + ";", false);
        setup.visitVarInsn(Opcodes.ASTORE, 28);
        setup.visitVarInsn(Opcodes.ILOAD, 24);
        setup.visitJumpInsn(Opcodes.IFEQ, pathDone);
        setup.visitVarInsn(Opcodes.ALOAD, 25);
        setup.visitVarInsn(Opcodes.ALOAD, 30);
        setup.visitMethodInsn(Opcodes.INVOKEVIRTUAL, facing, "func_176734_d",
            "()L" + facing + ";", false);
        setup.visitMethodInsn(Opcodes.INVOKEVIRTUAL, info, "func_189560_a",
            "(L" + facing + ";)Z", false);
        setup.visitInsn(Opcodes.POP);
        setup.visitLabel(pathDone);
        setup.visitVarInsn(Opcodes.ALOAD, 28);
        setup.visitVarInsn(Opcodes.ILOAD, 5);
        setup.visitMethodInsn(Opcodes.INVOKEVIRTUAL, chunk, "func_178577_a", "(I)Z",
            false);
        setup.visitInsn(Opcodes.POP);
        setup.visitVarInsn(Opcodes.ALOAD, 4);
        setup.visitVarInsn(Opcodes.ALOAD, 28);
        setup.visitFieldInsn(Opcodes.GETFIELD, chunk, "field_178591_c",
            "Lnet/minecraft/util/math/AxisAlignedBB;");
        setup.visitMethodInsn(Opcodes.INVOKEINTERFACE, camera, "func_78546_a",
            "(Lnet/minecraft/util/math/AxisAlignedBB;)Z", true);
        setup.visitInsn(Opcodes.POP);
        setup.visitJumpInsn(Opcodes.GOTO, loop);
        setup.visitLabel(exit);
        setup.visitInsn(Opcodes.RETURN);
        setup.visitMaxs(0, 31);
        setup.visitEnd();

        MethodVisitor offset = writer.visitMethod(Opcodes.ACC_PRIVATE, "func_181562_a",
            "(Lnet/minecraft/util/math/BlockPos;L" + chunk + ";L" + facing
                + ";)L" + chunk + ";", null, null);
        offset.visitCode();
        offset.visitInsn(Opcodes.ACONST_NULL);
        offset.visitInsn(Opcodes.ARETURN);
        offset.visitMaxs(1, 4);
        offset.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] syntheticSetVisibility() {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC,
            PrimitiveTerrainVisibilityAdapter.SET_VISIBILITY, null,
            "java/lang/Object", null);
        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>",
            "()V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>",
            "()V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(1, 1);
        constructor.visitEnd();
        MethodVisitor one = writer.visitMethod(Opcodes.ACC_PUBLIC, "func_178619_a",
            "(Lnet/minecraft/util/EnumFacing;Lnet/minecraft/util/EnumFacing;Z)V",
            null, null);
        one.visitCode();
        one.visitInsn(Opcodes.RETURN);
        one.visitMaxs(0, 4);
        one.visitEnd();
        MethodVisitor all = writer.visitMethod(Opcodes.ACC_PUBLIC, "func_178618_a",
            "(Z)V", null, null);
        all.visitCode();
        all.visitInsn(Opcodes.RETURN);
        all.visitMaxs(0, 2);
        all.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static boolean hasInterface(byte[] bytes, final String expected) {
        final boolean[] found = new boolean[1];
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM5) {
            @Override public void visit(int version, int access, String name,
                                        String signature, String superName,
                                        String[] interfaces) {
                if (interfaces != null) for (String value : interfaces) {
                    if (expected.equals(value)) found[0] = true;
                }
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return found[0];
    }

    private static boolean hasMethod(byte[] bytes, final String name,
                                     final String descriptor) {
        final boolean[] found = new boolean[1];
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM5) {
            @Override public MethodVisitor visitMethod(int access, String actual,
                                                       String desc, String signature,
                                                       String[] exceptions) {
                if (name.equals(actual) && descriptor.equals(desc)) found[0] = true;
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return found[0];
    }

    private static int countCalls(byte[] bytes, final String owner,
                                  final String name, final String descriptor) {
        return countCallsInMethod(bytes, null, owner, name, descriptor);
    }

    private static int countCallsInMethod(byte[] bytes, final String selected,
                                          final String owner, final String name,
                                          final String descriptor) {
        final int[] count = new int[1];
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM5) {
            @Override public MethodVisitor visitMethod(int access, String method,
                                                       String desc, String signature,
                                                       String[] exceptions) {
                if (selected != null && !selected.equals(method)) return null;
                return new MethodVisitor(Opcodes.ASM5) {
                    @Override public void visitMethodInsn(int opcode, String actualOwner,
                                                          String actualName,
                                                          String actualDesc, boolean itf) {
                        if (owner.equals(actualOwner) && name.equals(actualName)
                            && descriptor.equals(actualDesc)) count[0]++;
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return count[0];
    }

    private static byte[] read(JarFile jar, String className) throws Exception {
        JarEntry entry = jar.getJarEntry(className + ".class");
        if (entry == null) throw new IllegalStateException("missing " + className);
        InputStream input = jar.getInputStream(entry);
        try {
            byte[] bytes = new byte[(int) entry.getSize()];
            int offset = 0;
            while (offset < bytes.length) {
                int count = input.read(bytes, offset, bytes.length - offset);
                if (count < 0) throw new IllegalStateException("truncated " + className);
                offset += count;
            }
            return bytes;
        } finally {
            input.close();
        }
    }

    private static final class ByteLoader extends ClassLoader {
        private ByteLoader(ClassLoader parent) { super(parent); }
        private Class<?> define(String name, byte[] bytes) {
            return defineClass(name, bytes, 0, bytes.length);
        }
    }
}
