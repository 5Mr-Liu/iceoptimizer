package dev.rlcraft.ice.hooks;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.util.Textifier;
import org.objectweb.asm.util.TraceMethodVisitor;

/** Exercise the adapters directly so a whole-target filter cannot hide a disabled sub-hook. */
public class SharedPatchSwitchAdapterTest {
    @Rule public final TemporaryFolder temporary = new TemporaryFolder();

    @After public void resetPolicy() {
        OptimizerBootstrapPolicy.initialize(null);
    }

    @Test public void sharedRulePublisherInvalidatesOnlyTheSelectedCaches() throws Exception {
        byte[] both = rules("parasiteWeakToItems", "parasiteWeakToMobs", "parasiteWeakToElse",
            "blockBList", "blockBBiomeList");
        for (int mask = 1; mask <= 3; mask++) {
            configure("srpWeaknessRules", (mask & 1) != 0, "srpInfestationCache", (mask & 2) != 0);
            ClassNode node = transform(new SrpConfigRulesAdapter(), both);
            assertEquals((mask & 1) == 0 ? 0 : 6, calls(node, SrpWeaknessAdapter.BRIDGE, "invalidate"));
            assertEquals((mask & 2) == 0 ? 0 : 4, calls(node, SrpInfestationCacheAdapter.BRIDGE, "invalidate"));
        }
        configure("srpWeaknessRules", false, "srpInfestationCache", false);
        assertThrows(OptimizerAdapterSkippedException.class, () -> transform(new SrpConfigRulesAdapter(), both));
    }

    @Test public void separateInfestationPublisherNeedsNoSrpConfigPatch() throws Exception {
        byte[] current = rules("parasiteWeakToItems", "parasiteWeakToMobs", "parasiteWeakToElse");
        configure("srpWeaknessRules", false, "srpInfestationCache", true);
        assertThrows(OptimizerAdapterSkippedException.class, () -> transform(new SrpConfigRulesAdapter(), current));
        configure("srpWeaknessRules", true, "srpInfestationCache", true);
        assertEquals(6, calls(transform(new SrpConfigRulesAdapter(), current), SrpWeaknessAdapter.BRIDGE, "invalidate"));
    }

    @Test public void equipmentOnlyKeepsVanillaNbtEncodingAndTheSharedInterface() throws Exception {
        configure("vanillaEquipmentNbt", true, "vanillaChunkCompression", false);
        byte[] original = compound();
        ClassNode result = transform(new NbtCompoundAdapter(), original);
        assertTrue(result.interfaces.contains(NbtCompoundAdapter.ACCESS));
        assertEquals(0, calls(result, NbtCompoundAdapter.BRIDGE, "write"));
        MethodNode write = method(read(original), "write", "func_74734_a");
        MethodNode retained = method(result, write.name);
        assertEquals(write.access, retained.access);
        assertEquals(instructions(write), instructions(retained));
        assertEquals(1, calls(result, NbtCompoundAdapter.TARGET, write.name));
        for (String name : new String[] { "ice$tagMap", "ice$originalNbtWrite", "ice$writeNbtEntry" })
            new Analyzer<>(new BasicVerifier()).analyze(result.name, method(result, name));
    }

    @Test public void compressionAloneKeepsItsEncoderAndBothOffSkipTheClass() throws Exception {
        byte[] original = compound();
        configure("vanillaEquipmentNbt", false, "vanillaChunkCompression", true);
        ClassNode result = transform(new NbtCompoundAdapter(), original);
        assertTrue(result.interfaces.contains(NbtCompoundAdapter.ACCESS));
        assertEquals(1, calls(result, NbtCompoundAdapter.BRIDGE, "write"));
        configure("vanillaEquipmentNbt", false, "vanillaChunkCompression", false);
        assertThrows(OptimizerAdapterSkippedException.class, () -> transform(new NbtCompoundAdapter(), original));
    }

    private void configure(String a, boolean enabledA, String b, boolean enabledB) throws Exception {
        File root = temporary.newFolder();
        File file = new File(root, "config/ice-optimizer.cfg");
        assertTrue(file.getParentFile().mkdir());
        String config = "general {\nsettings {\nB:" + a + "=" + enabledA + "\nB:" + b + "=" + enabledB + "\n}\n}\n";
        Files.write(file.toPath(), config.getBytes(StandardCharsets.UTF_8));
        OptimizerBootstrapPolicy.initialize(Collections.<String, Object>singletonMap("mcLocation", root));
    }

    private static byte[] rules(String... fields) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        String owner = SrpConfigRulesAdapter.TARGET;
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, owner, null, "java/lang/Object", null);
        String type = "[Ljava/lang/String;";
        for (String field : fields) writer.visitField(Opcodes.ACC_STATIC, field, type, null, null).visitEnd();
        for (String method : new String[] { "<clinit>", "reload" }) {
            MethodVisitor mv = writer.visitMethod(Opcodes.ACC_STATIC, method, "()V", null, null);
            mv.visitCode();
            for (String field : fields) {
                mv.visitInsn(Opcodes.ACONST_NULL);
                mv.visitFieldInsn(Opcodes.PUTSTATIC, owner, field, type);
            }
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
        }
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] compound() throws Exception {
        try (java.io.InputStream input = SharedPatchSwitchAdapterTest.class
                .getResourceAsStream("/" + NbtCompoundAdapter.TARGET + ".class")) {
            assertNotNull(input);
            return new ClassReader(input).b;
        }
    }

    private static ClassNode transform(OptimizerBytecodeAdapter adapter, byte[] original) throws Exception {
        return read(adapter.transform(new ClassReader(original).getClassName().replace('/', '.'), original, null));
    }

    private static ClassNode read(byte[] data) {
        ClassNode node = new ClassNode();
        new ClassReader(data).accept(node, 0);
        return node;
    }

    private static String instructions(MethodNode method) {
        Textifier printer = new Textifier();
        method.accept(new TraceMethodVisitor(printer));
        return printer.getText().toString();
    }

    private static MethodNode method(ClassNode node, String... names) {
        for (MethodNode method : node.methods) for (String name : names)
            if (name.equals(method.name)) return method;
        throw new AssertionError(java.util.Arrays.toString(names));
    }

    private static int calls(ClassNode node, String owner, String name) {
        int count = 0;
        for (MethodNode method : node.methods) for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (owner.equals(call.owner) && name.equals(call.name)) count++;
        }
        return count;
    }
}
