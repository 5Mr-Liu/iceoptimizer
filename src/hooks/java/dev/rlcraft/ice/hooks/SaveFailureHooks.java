package dev.rlcraft.ice.hooks;

import java.util.HashSet;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Observe the terminal Forge save handlers without changing their control flow or logging. */
final class SaveFailureHooks {
    static final String MONITOR = "dev/rlcraft/ice/optimizer/compat/save/SaveFailureMonitor";
    static final String SAVE_PARAMETERS = "(Lnet/minecraft/world/World;Lnet/minecraft/world/chunk/Chunk;";
    private static final String FILE = "Ljava/io/File;";
    private static final String FAILURE = "Ljava/lang/Throwable;)V";

    private SaveFailureHooks() { }

    static void onSave(ClassNode owner, MethodNode method, int expected) {
        boolean region = ChunkSaveCompressionAdapter.REGION.equals(owner.name);
        boolean provider = MinecraftAutosaveAdapter.PROVIDER.equals(owner.name);
        FieldNode context = null;
        for (FieldNode field : owner.fields) {
            if (region && "field_76718_b".equals(field.name) && FILE.equals(field.desc)
                || provider && "field_73251_h".equals(field.name) && "Lnet/minecraft/world/WorldServer;".equals(field.desc)) {
                if ((field.access & Opcodes.ACC_STATIC) == 0) context = field;
            }
        }
        // Forge splits the RegionFile write range around an early return. Both entries
        // refer to the very same IOException handler and must notify only once.
        Set<AbstractInsnNode> observed = new HashSet<>();
        for (TryCatchBlockNode block : method.tryCatchBlocks) {
            if (block.type == null || ((region || provider) && context == null)) continue;
            AbstractInsnNode start = next(block.handler);
            if (!(start instanceof VarInsnNode) || start.getOpcode() != Opcodes.ASTORE
                || observed.contains(start)) continue;
            int error = ((VarInsnNode) start).var;
            AbstractInsnNode log = terminalLog(start, error, region);
            if (log == null) continue;
            observed.add(start);
            InsnList code = new InsnList();
            if (context != null) {
                code.add(new VarInsnNode(Opcodes.ALOAD, 0));
                code.add(new FieldInsnNode(Opcodes.GETFIELD, owner.name, context.name, context.desc));
            }
            if (region) {
                code.add(new VarInsnNode(Opcodes.ILOAD, 1));
                code.add(new VarInsnNode(Opcodes.ILOAD, 2));
            } else if (provider) {
                code.add(new VarInsnNode(Opcodes.ALOAD, 1));
            } else {
                code.add(new VarInsnNode(Opcodes.ALOAD, 1));
                code.add(new VarInsnNode(Opcodes.ALOAD, 2));
            }
            code.add(new VarInsnNode(Opcodes.ALOAD, error));
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MONITOR,
                region ? "recordRegion" : "record", (region ? "(" + FILE + "II" : SAVE_PARAMETERS) + FAILURE, false));
            method.instructions.insert(log, code);
        }
        // Unknown logging layouts must never disable the save queue or autosave hooks.
        if (observed.size() != expected) {
            LogManager.getLogger("ICE Optimizer").warn(
                "ICE 区块保存告警仅识别 {}.{} 的 {}/{} 个异常处理位置",
                owner.name, method.name, observed.size(), expected);
        }
    }

    /** Only instrument catches that consume the failure and return. A rethrow belongs to the caller. */
    private static AbstractInsnNode terminalLog(AbstractInsnNode start, int error, boolean region) {
        AbstractInsnNode load = next(start);
        if (!region) {
            if (!(load instanceof FieldInsnNode) || load.getOpcode() != Opcodes.GETSTATIC) return null;
            AbstractInsnNode message = next(load);
            if (!(message instanceof LdcInsnNode)) return null;
            load = next(message);
        }
        if (!(load instanceof VarInsnNode) || load.getOpcode() != Opcodes.ALOAD
            || ((VarInsnNode) load).var != error || !(next(load) instanceof MethodInsnNode)) return null;
        MethodInsnNode log = (MethodInsnNode) next(load);
        if (region) {
            if (!"printStackTrace".equals(log.name) || !"()V".equals(log.desc)) return null;
        } else if (!"org/apache/logging/log4j/Logger".equals(log.owner) || !"error".equals(log.name)
            || !"(Ljava/lang/String;Ljava/lang/Throwable;)V".equals(log.desc)) return null;
        AbstractInsnNode end = next(log);
        if (end instanceof JumpInsnNode && end.getOpcode() == Opcodes.GOTO) end = next(((JumpInsnNode) end).label);
        return end != null && end.getOpcode() == Opcodes.RETURN ? log : null;
    }

    private static AbstractInsnNode next(AbstractInsnNode node) {
        do { node = node.getNext(); } while (node != null && node.getOpcode() < 0);
        return node;
    }
}
