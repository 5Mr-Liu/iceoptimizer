package dev.rlcraft.ice.hooks;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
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
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class ChunkSaveCompressionAdapterTest {
    @Test
    public void externalSaveQueueKeepsOnlyWarningHooks() throws Exception {
        String configured = System.getProperty("ice.minecraft.srg.jar", "").trim();
        Assume.assumeTrue(!configured.isEmpty());
        dev.rlcraft.ice.early.EarlySaveOwnership.initialize(true);
        try (JarFile jar = new JarFile(configured)) {
            String anvil = "net.minecraft.world.chunk.storage.AnvilChunkLoader";
            String region = "net.minecraft.world.chunk.storage.RegionFile";
            String provider = "net.minecraft.world.gen.ChunkProviderServer";
            byte[] a = new ChunkSaveCompressionAdapter(ChunkSaveCompressionAdapter.Part.ANVIL_PIPELINE)
                .transform(anvil, read(jar, anvil), null);
            byte[] r = new ChunkSaveCompressionAdapter(ChunkSaveCompressionAdapter.Part.REGION_RAW_WRITE)
                .transform(region, read(jar, region), null);
            byte[] p = new MinecraftAutosaveAdapter().transform(provider, read(jar, provider), null);
            assertEquals(1, countCalls(a, "recordWrite"));
            assertEquals(1, countCalls(a, "record"));
            assertEquals(1, countCalls(r, "recordRegion"));
            assertEquals(3, countCalls(p, "record"));
            assertEquals(0, countCalls(a, "newPendingMap"));
            assertEquals(0, countCalls(a, "tryWrite"));
            assertEquals(0, countCalls(a, "retire"));
            assertEquals(0, countCalls(r, "createDeflaterStream"));
            assertEquals(0, countCalls(p, "ice$originalSaveChunks"));
            assertEquals(0, countCalls(p, "ice$autosaveCursor"));
        } finally {
            dev.rlcraft.ice.early.EarlySaveOwnership.initialize(false);
        }
    }

    @Test
    public void transformsForgeSrgSaveClassesWhenProvided() throws Exception {
        String configured = System.getProperty("ice.minecraft.srg.jar", "").trim();
        Assume.assumeTrue("run with -PminecraftSrgJar=<jar>", !configured.isEmpty());
        JarFile jar = new JarFile(new File(configured));
        try {
            verify(jar, "net.minecraft.world.chunk.storage.AnvilChunkLoader",
                new ChunkSaveCompressionAdapter(ChunkSaveCompressionAdapter.Part.ANVIL_PIPELINE),
                "newPendingMap", "tryWrite");
            verify(jar, "net.minecraft.world.chunk.storage.RegionFile",
                new ChunkSaveCompressionAdapter(ChunkSaveCompressionAdapter.Part.REGION_RAW_WRITE),
                "createDeflaterStream", ChunkSaveCompressionAdapter.RAW_ACCESS_METHOD);
            verify(jar, "net.minecraft.nbt.CompressedStreamTools",
                new ChunkSaveCompressionAdapter(ChunkSaveCompressionAdapter.Part.GZIP_BUFFER),
                "create", "func_74800_a");
        } finally {
            jar.close();
        }
    }

    @Test
    public void hooksOnlyThePendingMapAndRejectsAChangedFactory() throws Exception {
        String name = "net.minecraft.world.chunk.storage.AnvilChunkLoader";
        byte[] original = anvilBytes();
        ChunkSaveCompressionAdapter adapter = new ChunkSaveCompressionAdapter(
            ChunkSaveCompressionAdapter.Part.ANVIL_PIPELINE);
        byte[] transformed = adapter.transform(name, original, null);
        assertEquals(1, countCalls(transformed, "newPendingMap"));
        assertEquals(1, countCalls(transformed, "newConcurrentMap")); // backing set for chunksBeingSaved
        assertEquals(0, countCalls(transformed, "publish")); // every put, including Fermium's, enters via the map

        ClassNode node = new ClassNode();
        new ClassReader(original).accept(node, ClassReader.SKIP_DEBUG);
        MethodInsnNode factory = null;
        for (MethodNode method : node.methods) {
            if (!"<init>".equals(method.name)) continue;
            for (AbstractInsnNode in : method.instructions.toArray()) {
                if (in.getOpcode() == Opcodes.PUTFIELD && "field_75828_a".equals(((FieldInsnNode) in).name)) {
                    factory = (MethodInsnNode) in.getPrevious();
                }
            }
        }
        assertNotNull(factory);
        factory.owner = "compat/AnotherMapFactory";
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        IllegalStateException error = assertThrows(IllegalStateException.class,
            () -> adapter.transform(name, writer.toByteArray(), null));
        assertTrue(error.getMessage().contains("pending map factory"));
    }

    @Test
    public void lateFermiumOverwriteIsRepairedOnceAfterIce() throws Exception {
        ChunkSaveCompressionAdapter adapter = new ChunkSaveCompressionAdapter(
            ChunkSaveCompressionAdapter.Part.ANVIL_PIPELINE);
        ClassNode node = withFermiumInitializers(adapter.transform(ChunkSaveCompressionAdapter.ANVIL, anvilBytes(), null));
        assertTrue(ChunkSaveCompressionAdapter.repairFermiumPendingMap(node));
        assertPendingMapAndQueue(node);
    }

    @Test
    public void iceRepairsAlreadyMergedFermiumOverwriteDuringTransform() throws Exception {
        ChunkSaveCompressionAdapter adapter = new ChunkSaveCompressionAdapter(
            ChunkSaveCompressionAdapter.Part.ANVIL_PIPELINE);
        byte[] merged = bytes(withFermiumInitializers(anvilBytes()));
        ClassNode node = new ClassNode();
        new ClassReader(adapter.transform(ChunkSaveCompressionAdapter.ANVIL, merged, null)).accept(node, 0);
        assertPendingMapAndQueue(node);
    }

    private static byte[] anvilBytes() throws Exception {
        String configured = System.getProperty("ice.minecraft.srg.jar", "").trim();
        Assume.assumeTrue("run with -PminecraftSrgJar=<jar>", !configured.isEmpty());
        try (JarFile jar = new JarFile(configured)) {
            return read(jar, ChunkSaveCompressionAdapter.ANVIL);
        }
    }

    // Reproduce MC-119971's two initializers immediately after Forge's assignment.
    private static ClassNode withFermiumInitializers(byte[] input) {
        ClassNode node = new ClassNode();
        new ClassReader(input).accept(node, 0);
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL,
            "chunksInWrite", "Ljava/util/Map;", null, null));
        for (MethodNode method : node.methods) {
            if (!"<init>".equals(method.name)) continue;
            for (AbstractInsnNode in : method.instructions.toArray()) {
                if (in.getOpcode() != Opcodes.PUTFIELD || !"field_75828_a".equals(((FieldInsnNode) in).name)) continue;
                InsnList code = new InsnList();
                for (String field : new String[] {"field_75828_a", "chunksInWrite"}) {
                    code.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    code.add(new TypeInsnNode(Opcodes.NEW, "java/util/HashMap"));
                    code.add(new InsnNode(Opcodes.DUP));
                    code.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/util/HashMap", "<init>", "()V", false));
                    code.add(new FieldInsnNode(Opcodes.PUTFIELD, node.name, field, "Ljava/util/Map;"));
                }
                method.instructions.insert(in, code);
                return node;
            }
        }
        throw new AssertionError("Missing Forge pending map initializer");
    }

    private static byte[] bytes(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void assertPendingMapAndQueue(ClassNode node) throws Exception {
        assertFalse(ChunkSaveCompressionAdapter.repairFermiumPendingMap(node));
        byte[] output = bytes(node);
        assertEquals(1, countCalls(output, "newPendingMap"));
        // Counting factory calls alone misses a later assignment to the same field.
        Class<?> type = new ClassLoader(ChunkSaveCompressionAdapterTest.class.getClassLoader()) {
            Class<?> loadAnvil() { return defineClass(null, output, 0, output.length); }
        }.loadAnvil();
        Object loader = type.getConstructor(File.class, net.minecraft.util.datafix.DataFixer.class)
            .newInstance(null, null);
        Object pending = field(loader, "field_75828_a");
        assertEquals(ChunkSaveCompressionAdapter.BRIDGE.replace('/', '.') + "$PendingMap", pending.getClass().getName());
        assertSame(pending, field(field(loader, "ice$saveQueue"), "pending"));
        assertEquals(HashMap.class, field(loader, "chunksInWrite").getClass());
    }

    private static Object field(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static void verify(JarFile jar, String className,
                               OptimizerBytecodeAdapter adapter,
                               String firstCall, String secondCall) throws Exception {
        byte[] original = read(jar, className);
        TargetSpec target = OptimizerTargetCatalog.find(className);
        assertNotNull(target);
        byte[] transformed = adapter.transform(className, original, target);
        assertFalse(Arrays.equals(original, transformed));
        assertTrue(countCalls(transformed, firstCall) >= 1);
        assertTrue(countCalls(transformed, secondCall) >= 1);
        new ClassReader(transformed);
    }

    private static byte[] read(JarFile jar, String className) throws Exception {
        JarEntry entry = jar.getJarEntry(className.replace('.', '/') + ".class");
        assertNotNull(entry);
        InputStream input = jar.getInputStream(entry);
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) >= 0) output.write(buffer, 0, count);
            return output.toByteArray();
        } finally {
            input.close();
        }
    }

    private static int countCalls(byte[] bytes, final String name) {
        final int[] count = new int[1];
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM5) {
            @Override public MethodVisitor visitMethod(int access, String methodName,
                                                       String descriptor, String signature,
                                                       String[] exceptions) {
                if (name.equals(methodName)) count[0]++;
                return new MethodVisitor(Opcodes.ASM5) {
                    @Override public void visitMethodInsn(int opcode, String owner,
                                                          String method, String desc,
                                                          boolean itf) {
                        if (name.equals(method)) count[0]++;
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return count[0];
    }
}
