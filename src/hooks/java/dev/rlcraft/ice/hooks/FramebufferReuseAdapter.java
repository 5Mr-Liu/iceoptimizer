package dev.rlcraft.ice.hooks;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Guards only the core GL binding inside OpenGlHelper. */
final class FramebufferReuseAdapter implements OptimizerBytecodeAdapter {
    @Override
    public byte[] transform(String name, byte[] original, TargetSpec target) {
        ClassReader reader = new ClassReader(original);
        ClassNode node = new ClassNode(Opcodes.ASM5);
        reader.accept(node, ClassReader.EXPAND_FRAMES);
        MethodInsnNode bind = null;
        MethodNode helper = null;
        for (MethodNode method : node.methods) {
            if (!"func_153171_g".equals(method.name) || !"(II)V".equals(method.desc)) continue;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() != Opcodes.INVOKESTATIC || !"org/lwjgl/opengl/GL30".equals(call.owner)
                    || !"glBindFramebuffer".equals(call.name) || !"(II)V".equals(call.desc)) continue;
                if (bind != null) throw new IllegalStateException("Multiple core framebuffer bindings");
                bind = call;
                helper = method;
            }
        }
        if (bind == null) throw new IllegalStateException("Core framebuffer binding missing");

        LabelNode originalBind = new LabelNode();
        LabelNode done = new LabelNode();
        InsnList guard = new InsnList();
        guard.add(new InsnNode(Opcodes.DUP2));
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "dev/rlcraft/ice/hooks/FramebufferReuse",
            "skip", "(II)Z", false));
        guard.add(new JumpInsnNode(Opcodes.IFEQ, originalBind));
        guard.add(new InsnNode(Opcodes.POP2));
        guard.add(new JumpInsnNode(Opcodes.GOTO, done));
        guard.add(originalBind);
        helper.instructions.insertBefore(bind, guard);
        helper.instructions.insert(bind, done);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        node.accept(writer);
        return writer.toByteArray();
    }
}
