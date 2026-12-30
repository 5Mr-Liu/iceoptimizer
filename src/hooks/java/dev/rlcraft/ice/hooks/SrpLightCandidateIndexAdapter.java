package dev.rlcraft.ice.hooks;

import static dev.rlcraft.ice.hooks.asmutil2.ASMUtil.listOf;

import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import net.minecraftforge.fml.relauncher.Side;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Maintains candidate bits at actual storage mutations, with no periodic rescans. */
final class SrpLightCandidateIndexAdapter implements OptimizerBytecodeAdapter {
    static final String SECTION = "net/minecraft/world/chunk/BlockStateContainer";
    static final String BLOCK = "net/minecraft/block/Block";
    static final String ACCESS = "dev/rlcraft/ice/optimizer/compat/srp/SrpLightSectionAccess";
    static final String BLOCK_HOOK = ACCESS + "$BlockLightHook";
    static final String BRIDGE = "dev/rlcraft/ice/optimizer/compat/srp/SrpLightCandidateIndex";
    private static final String FIELD = "ice$lightCandidates";

    @Override public byte[] transform(String name, byte[] bytes, TargetSpec target) {
        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode(Opcodes.ASM5);
        reader.accept(node, 0);
        if (SECTION.equals(node.name)) section(node, FMLLaunchHandler.side() == Side.SERVER);
        else if (BLOCK.equals(node.name)) block(node);
        else throw new IllegalStateException("Unexpected light index target " + node.name);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    static void section(ClassNode node, boolean dedicatedServer) {
        if (node.interfaces.contains(ACCESS)) throw new IllegalStateException("Light index already injected");
        MethodNode setter = mutation(node, "set", "func_186014_b",
            "(ILnet/minecraft/block/state/IBlockState;)V", true);
        MethodNode nbt = mutation(node, "setDataFromNBT", "func_186019_a",
            "([BLnet/minecraft/world/chunk/NibbleArray;Lnet/minecraft/world/chunk/NibbleArray;)V", true);
        // Forge strips the client-only packet reader on dedicated servers. If a merged
        // class retains it, it must still invalidate the index just as on a client.
        MethodNode packet = mutation(node, "read", "func_186010_a",
            "(Lnet/minecraft/network/PacketBuffer;)V", !dedicatedServer);
        node.interfaces.add(ACCESS);
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT | Opcodes.ACC_SYNTHETIC,
            FIELD, "Ljava/lang/Object;", null, null));
        for (AbstractInsnNode insn : setter.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.RETURN) continue;
            setter.instructions.insertBefore(insn, listOf(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "changed",
                    "(L" + SECTION + ";ILnet/minecraft/block/state/IBlockState;)V", false)));
        }
        invalidateBefore(nbt);
        if (packet != null) invalidateBefore(packet);
        MethodNode get = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SYNTHETIC,
            FIELD, "()Ljava/lang/Object;", null, null);
        get.instructions.add(listOf(
            new VarInsnNode(Opcodes.ALOAD, 0),
            new FieldInsnNode(Opcodes.GETFIELD, SECTION, FIELD, "Ljava/lang/Object;"),
            new InsnNode(Opcodes.ARETURN)));
        node.methods.add(get);
        MethodNode set = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SYNTHETIC,
            FIELD, "(Ljava/lang/Object;)V", null, null);
        set.instructions.add(listOf(
            new VarInsnNode(Opcodes.ALOAD, 0),
            new VarInsnNode(Opcodes.ALOAD, 1),
            new FieldInsnNode(Opcodes.PUTFIELD, SECTION, FIELD, "Ljava/lang/Object;"),
            new InsnNode(Opcodes.RETURN)));
        node.methods.add(set);
    }

    private static MethodNode mutation(ClassNode node, String name, String srg, String desc, boolean required) {
        MethodNode match = null;
        for (MethodNode method : node.methods) {
            if (!desc.equals(method.desc) || !(name.equals(method.name) || srg.equals(method.name))) continue;
            if (match != null || (method.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) {
                throw new IllegalStateException("Invalid or duplicate light mutation " + node.name + "." + name);
            }
            match = method;
        }
        if (required && match == null) throw new IllegalStateException("Missing light mutation " + node.name + "." + name);
        return match;
    }

    private static void invalidateBefore(MethodNode loader) {
        loader.instructions.insert(listOf(
            new VarInsnNode(Opcodes.ALOAD, 0),
            new InsnNode(Opcodes.ACONST_NULL),
            new FieldInsnNode(Opcodes.PUTFIELD, SECTION, FIELD, "Ljava/lang/Object;")));
    }

    private static void block(ClassNode node) {
        if (node.interfaces.contains(BLOCK_HOOK)) throw new IllegalStateException("Block light hook already injected");
        MethodNode setter = mutation(node, "setLightLevel", "func_149715_a", "(F)Lnet/minecraft/block/Block;", true);
        for (AbstractInsnNode insn : setter.instructions.toArray()) {
            if (insn.getOpcode() == Opcodes.ARETURN) setter.instructions.insertBefore(insn,
                new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "blockLightChanged", "()V", false));
        }
        node.interfaces.add(BLOCK_HOOK);
    }
}
