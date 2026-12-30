package dev.rlcraft.ice.hooks;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.BasicVerifier;

public class SrpLightAsmUtilTest {
    private static final String LIST = "Ljava/util/ArrayList;";
    private static final int PRIVATE = Opcodes.ACC_PRIVATE;

    @Test public void disabledBranchJumpsStraightToTheOriginalSearch() throws Exception {
        byte[] patched = transform(task(PRIVATE, PRIVATE, LIST));
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(patched).accept(node, ClassReader.SKIP_FRAMES);
        MethodNode wrapper = node.methods.stream().filter(m -> "findSource".equals(m.name)).findFirst().get();
        new Analyzer<BasicValue>(new BasicVerifier()).analyze(node.name, wrapper);
        AbstractInsnNode enabled = wrapper.instructions.getFirst();
        assertEquals("isEnabled", ((MethodInsnNode) enabled).name);
        JumpInsnNode branch = (JumpInsnNode) enabled.getNext();
        assertEquals(Opcodes.IFEQ, branch.getOpcode());
        assertEquals(Opcodes.ARETURN, branch.label.getPrevious().getOpcode());
        assertEquals(Opcodes.ALOAD, branch.label.getNext().getOpcode());
        MethodInsnNode fallback = (MethodInsnNode) branch.label.getNext().getNext();
        assertEquals(Opcodes.INVOKESPECIAL, fallback.getOpcode());
        assertEquals(SrpLightSearchAdapter.ORIGINAL, fallback.name);
        assertEquals(Opcodes.ARETURN, fallback.getNext().getOpcode());
        assertThrows(IllegalStateException.class, () -> transform(patched));
    }

    @Test public void incompatibleFieldsFailBeforeEmittingInvalidReads() {
        for (byte[] input : new byte[][] {
            task(PRIVATE, PRIVATE, null),
            task(PRIVATE, PRIVATE, "Ljava/util/List;"),
            task(PRIVATE, PRIVATE | Opcodes.ACC_STATIC, LIST)
        }) {
            IllegalStateException error = assertThrows(IllegalStateException.class, () -> transform(input));
            assertTrue(error.getMessage().contains("cant"));
        }
    }

    @Test public void neverReplacesAnIncompatibleMethodWithAPrivateInstanceWrapper() {
        assertThrows(IllegalStateException.class, () -> transform(task(Opcodes.ACC_PUBLIC, PRIVATE, LIST)));
        assertThrows(IllegalStateException.class, () -> transform(task(PRIVATE | Opcodes.ACC_STATIC, PRIVATE, LIST)));
    }

    private static byte[] transform(byte[] input) {
        return new SrpLightSearchAdapter().transform(SrpLightSearchAdapter.TARGET, input, null);
    }

    private static byte[] task(int methodAccess, int fieldAccess, String cantType) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, SrpLightSearchAdapter.TARGET, null, "java/lang/Object", null);
        writer.visitField(PRIVATE, "world", "Lnet/minecraft/world/World;", null, null).visitEnd();
        writer.visitField(PRIVATE, "parent",
            "Lcom/dhanantry/scapeandrunparasites/entity/ai/misc/EntityParasiteBase;", null, null).visitEnd();
        writer.visitField(PRIVATE, "range", "I", null, null).visitEnd();
        writer.visitField(PRIVATE, "lightTrigger", "I", null, null).visitEnd();
        if (cantType != null) writer.visitField(fieldAccess, "cant", cantType, null, null).visitEnd();
        MethodVisitor method = writer.visitMethod(methodAccess, "findSource", SrpLightSearchAdapter.FIND_DESC, null, null);
        method.visitCode();
        method.visitInsn(Opcodes.ACONST_NULL);
        method.visitInsn(Opcodes.ARETURN);
        method.visitMaxs(1, 1);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }
}
