package dev.rlcraft.ice.hooks;

import static dev.rlcraft.ice.hooks.asmutil2.ASMUtil.listOf;
import static dev.rlcraft.ice.hooks.asmutil2.ASMUtil.listWithLabel;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Keeps the original search for the user's runtime switch, exposing only SRP's name rule. */
final class SrpLightSearchAdapter implements OptimizerBytecodeAdapter {
    static final String TARGET = "com/dhanantry/scapeandrunparasites/entity/ai/EntityAIBlockLight";
    static final String BRIDGE = "dev/rlcraft/ice/optimizer/compat/srp/SrpLightSearchBridge";
    static final String CALLBACKS = "dev/rlcraft/ice/optimizer/compat/srp/SrpLightSearchCallbacks";
    static final String ORIGINAL = "ice$originalFindSource";
    static final String FIND_DESC = "()Lnet/minecraft/util/math/BlockPos;";
    static final String BRIDGE_DESC = "(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;II"
        + "Ljava/util/List;L" + CALLBACKS + ";)Lnet/minecraft/util/math/BlockPos;";
    private static final String PARASITE =
        "com/dhanantry/scapeandrunparasites/entity/ai/misc/EntityParasiteBase";
    private static final String CONFIG = "com/dhanantry/scapeandrunparasites/util/config/SRPConfig";

    @Override
    public byte[] transform(String name, byte[] bytes, TargetSpec target) {
        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode(Opcodes.ASM5);
        reader.accept(node, ClassReader.EXPAND_FRAMES);
        if (!TARGET.equals(node.name)) throw new IllegalStateException("SRP light task changed");
        MethodNode original = null;
        for (MethodNode method : node.methods) {
            if (!"findSource".equals(method.name) || !FIND_DESC.equals(method.desc)) continue;
            if (original != null || (method.access & Opcodes.ACC_PRIVATE) == 0
                || (method.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) {
                throw new IllegalStateException("Invalid or duplicate SRP findSource");
            }
            original = method;
        }
        if (original == null || node.interfaces.contains(CALLBACKS)) {
            throw new IllegalStateException("SRP light search missing or already adapted");
        }
        original.name = ORIGINAL;
        node.interfaces.add(CALLBACKS);
        node.methods.add(wrapper(node));
        node.methods.add(blockRule());
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static MethodNode wrapper(ClassNode owner) {
        MethodNode method = new MethodNode(Opcodes.ACC_PRIVATE, "findSource", FIND_DESC, null, null);
        method.instructions.add(listWithLabel(original -> listOf(
            new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "isEnabled", "()Z", false),
            new JumpInsnNode(Opcodes.IFEQ, original),
            new VarInsnNode(Opcodes.ALOAD, 0), readField(owner, "world", "Lnet/minecraft/world/World;"),
            new VarInsnNode(Opcodes.ALOAD, 0), readField(owner, "parent", "L" + PARASITE + ";"),
            new VarInsnNode(Opcodes.ALOAD, 0), readField(owner, "range", "I"),
            new VarInsnNode(Opcodes.ALOAD, 0), readField(owner, "lightTrigger", "I"),
            new VarInsnNode(Opcodes.ALOAD, 0), readField(owner, "cant", "Ljava/util/ArrayList;"),
            new VarInsnNode(Opcodes.ALOAD, 0),
            new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "findSource", BRIDGE_DESC, false),
            new InsnNode(Opcodes.ARETURN),
            original,
            new FrameNode(Opcodes.F_SAME, 0, null, 0, null),
            new VarInsnNode(Opcodes.ALOAD, 0),
            new MethodInsnNode(Opcodes.INVOKESPECIAL, TARGET, ORIGINAL, FIND_DESC, false),
            new InsnNode(Opcodes.ARETURN))));
        return method;
    }

    private static FieldInsnNode readField(ClassNode owner, String name, String descriptor) {
        for (FieldNode field : owner.fields) {
            if (name.equals(field.name) && descriptor.equals(field.desc) && (field.access & Opcodes.ACC_STATIC) == 0)
                return new FieldInsnNode(Opcodes.GETFIELD, TARGET, name, descriptor);
        }
        throw new IllegalStateException("Missing SRP light task field " + name + " " + descriptor);
    }

    private static MethodNode blockRule() {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC,
            "ice$lightBlocked", "(Ljava/lang/Object;)Z", null, null);
        method.instructions.add(listOf(
            new VarInsnNode(Opcodes.ALOAD, 1),
            new TypeInsnNode(Opcodes.CHECKCAST, "net/minecraft/block/Block"),
            new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/block/Block",
                "getRegistryName", "()Lnet/minecraft/util/ResourceLocation;", false),
            new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/util/ResourceLocation",
                "toString", "()Ljava/lang/String;", false),
            new FieldInsnNode(Opcodes.GETSTATIC, CONFIG, "parasiteGriefingBlackList", "[Ljava/lang/String;"),
            new FieldInsnNode(Opcodes.GETSTATIC, CONFIG, "parasiteGriefingWhite", "Z"),
            new MethodInsnNode(Opcodes.INVOKESTATIC,
                "com/dhanantry/scapeandrunparasites/util/ParasiteEventEntity", "checkName",
                "(Ljava/lang/String;[Ljava/lang/String;Z)Z", false),
            new InsnNode(Opcodes.IRETURN)));
        return method;
    }
}
