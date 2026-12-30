package dev.rlcraft.ice.hooks;

import dev.rlcraft.ice.early.EarlySaveOwnership;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Coordinates Anvil writes, post-snapshot compression and the RegionFile raw ABI. */
final class ChunkSaveCompressionAdapter implements OptimizerBytecodeAdapter {
    enum Part { ANVIL_PIPELINE, REGION_RAW_WRITE, GZIP_BUFFER }

    static final String ANVIL = "net/minecraft/world/chunk/storage/AnvilChunkLoader";
    static final String REGION = "net/minecraft/world/chunk/storage/RegionFile";
    static final String STREAM_TOOLS = "net/minecraft/nbt/CompressedStreamTools";
    static final String REGION_ACCESS =
        "dev/rlcraft/ice/optimizer/compat/save/RegionFileRawWriteAccessor";
    static final String BRIDGE =
        "dev/rlcraft/ice/optimizer/compat/save/ChunkSaveCompressionBridge";
    static final String CHUNK_POS = "net/minecraft/util/math/ChunkPos";
    static final String NBT = "net/minecraft/nbt/NBTTagCompound";
    static final String ADD_PENDING = "func_75824_a";
    static final String ADD_PENDING_DESC = "(L" + CHUNK_POS + ";L" + NBT + ";)V";
    static final String WRITE_DATA = "func_183013_b";
    static final String WRITE_DATA_DESC = ADD_PENDING_DESC;
    static final String ORIGINAL_WRITE = "ice$original$writeChunkData";
    static final String REGION_WRITE = "func_76706_a";
    static final String REGION_WRITE_DESC = "(II[BI)V";
    static final String REGION_OUTPUT = "func_76710_b";
    static final String REGION_OUTPUT_DESC = "(II)Ljava/io/DataOutputStream;";
    static final String RAW_ACCESS_METHOD = "ice$writeCompressed";
    private static final String SAVE_DIRECTORY = "field_75825_d";
    private static final String PENDING = "field_75828_a";
    private static final String IO = "net/minecraft/world/storage/IThreadedFileIO";
    private static final String QUEUE = "dev/rlcraft/ice/optimizer/compat/save/ChunkSaveQueue";
    private static final String QUEUE_FIELD = "ice$saveQueue";
    private final Part part;

    ChunkSaveCompressionAdapter(Part part) {
        this.part = part;
    }

    @Override
    public byte[] transform(String transformedName, byte[] originalClass, TargetSpec target) {
        ClassReader reader = new ClassReader(originalClass);
        ClassNode node = new ClassNode(Opcodes.ASM5);
        reader.accept(node, ClassReader.EXPAND_FRAMES);
        if (part == Part.ANVIL_PIPELINE) {
            requireClass(node, transformedName, ANVIL);
            transformAnvil(node);
        } else if (part == Part.REGION_RAW_WRITE) {
            requireClass(node, transformedName, REGION);
            transformRegion(node);
        } else {
            requireClass(node, transformedName, STREAM_TOOLS);
            transformGzip(node);
        }
        ClassWriter writer = new SafeClassWriter(reader,
            ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void transformGzip(ClassNode node) {
        MethodNode write = requireMethod(node, "func_74799_a",
            "(L" + NBT + ";Ljava/io/OutputStream;)V");
        String gzip = "java/util/zip/GZIPOutputStream";
        MethodInsnNode constructor = uniqueCall(write, Opcodes.INVOKESPECIAL,
            gzip, "<init>", "(Ljava/io/OutputStream;)V");
        TypeInsnNode allocation = null;
        for (AbstractInsnNode instruction : write.instructions.toArray()) {
            if (instruction instanceof TypeInsnNode && instruction.getOpcode() == Opcodes.NEW
                && gzip.equals(((TypeInsnNode) instruction).desc)) {
                if (allocation != null) throw new IllegalStateException("Duplicate NBT gzip allocation");
                allocation = (TypeInsnNode) instruction;
            }
        }
        AbstractInsnNode duplicate = nextOpcode(allocation);
        if (allocation == null || duplicate == null || duplicate.getOpcode() != Opcodes.DUP) {
            throw new IllegalStateException("NBT gzip construction graph changed");
        }
        write.instructions.remove(allocation);
        write.instructions.remove(duplicate);
        write.instructions.set(constructor, new MethodInsnNode(Opcodes.INVOKESTATIC,
            "dev/rlcraft/ice/optimizer/compat/save/NbtGzipBufferBridge", "create",
            "(Ljava/io/OutputStream;)Ljava/io/OutputStream;", false));
    }

    private static void transformAnvil(ClassNode node) {
        rejectMethod(node, ORIGINAL_WRITE, WRITE_DATA_DESC);
        for (MethodNode method : node.methods) {
            if ("func_75816_a".equals(method.name) && (SaveFailureHooks.SAVE_PARAMETERS + ")V").equals(method.desc)) {
                SaveFailureHooks.onSave(node, method, 1);
            }
        }
        if (EarlySaveOwnership.hasThalliumFixes()) {
            // Thallium owns the pending map, worker and flush. Observe only escaping write failures.
            MethodNode write = requireMethod(node, WRITE_DATA, WRITE_DATA_DESC);
            LabelNode start = new LabelNode(), failed = new LabelNode();
            write.instructions.insert(start);
            write.instructions.add(failed);
            appendWriteFailure(write.instructions, write.maxLocals++);
            write.tryCatchBlocks.add(new TryCatchBlockNode(start, failed, failed, null));
            return;
        }
        MethodNode pending = requireMethod(node, ADD_PENDING, ADD_PENDING_DESC);
        installSaveQueue(node, pending);
        MethodInsnNode put = uniqueCall(pending, Opcodes.INVOKEINTERFACE,
            "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;");
        AbstractInsnNode discard = nextOpcode(put);
        if (discard == null || discard.getOpcode() != Opcodes.POP) {
            throw new IllegalStateException("AnvilChunkLoader pending map put 结果处理变化");
        }
        MethodNode write = requireMethod(node, WRITE_DATA, WRITE_DATA_DESC);
        if (countCalls(write, Opcodes.INVOKESTATIC,
            "net/minecraft/world/chunk/storage/RegionFileCache", "func_76552_d",
            "(Ljava/io/File;II)Ljava/io/DataOutputStream;") != 1
            || countCalls(write, Opcodes.INVOKESTATIC,
                "net/minecraft/nbt/CompressedStreamTools", "func_74800_a",
                "(L" + NBT + ";Ljava/io/DataOutput;)V") != 1) {
            throw new IllegalStateException("AnvilChunkLoader NBT 写入调用图变化");
        }
        int access = write.access;
        String signature = write.signature;
        @SuppressWarnings("unchecked")
        List<String> exceptionList = write.exceptions;
        String[] exceptions = exceptionList == null
            ? null : exceptionList.toArray(new String[exceptionList.size()]);
        write.name = ORIGINAL_WRITE;
        write.access = (write.access & ~(Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED))
            | Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC;

        MethodNode wrapper = new MethodNode(Opcodes.ASM5, access, WRITE_DATA,
            WRITE_DATA_DESC, signature, exceptions);
        LabelNode start = new LabelNode(), done = new LabelNode(), failed = new LabelNode();
        wrapper.instructions.add(start);
        wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        wrapper.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, ANVIL,
            SAVE_DIRECTORY, "Ljava/io/File;"));
        wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
        wrapper.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE,
            "tryWrite", "(Ljava/io/File;L" + CHUNK_POS + ";L" + NBT + ";)Z", false));
        wrapper.instructions.add(new JumpInsnNode(Opcodes.IFNE, done));
        wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        wrapper.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
        wrapper.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, ANVIL,
            ORIGINAL_WRITE, WRITE_DATA_DESC, false));
        wrapper.instructions.add(done);
        retireSnapshot(wrapper.instructions);
        wrapper.instructions.add(new InsnNode(Opcodes.RETURN));
        // Preserve Forge's error reporting without retrying a broken snapshot forever.
        wrapper.instructions.add(failed);
        retireSnapshot(wrapper.instructions);
        appendWriteFailure(wrapper.instructions, 3);
        wrapper.tryCatchBlocks.add(new TryCatchBlockNode(start, done, failed, null));
        node.methods.add(wrapper);
    }

    private static void appendWriteFailure(InsnList code, int error) {
        code.add(new VarInsnNode(Opcodes.ASTORE, error));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, ANVIL, SAVE_DIRECTORY, "Ljava/io/File;"));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new VarInsnNode(Opcodes.ALOAD, error));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SaveFailureHooks.MONITOR,
            "recordWrite", "(Ljava/io/File;L" + CHUNK_POS + ";Ljava/lang/Throwable;)V", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, error));
        code.add(new InsnNode(Opcodes.ATHROW));
    }

    private static void retireSnapshot(InsnList code) {
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, ANVIL, QUEUE_FIELD, "L" + QUEUE + ";"));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, QUEUE, "retire",
            "(Ljava/lang/Object;Ljava/lang/Object;)V", false));
    }

    private static void installSaveQueue(ClassNode node, MethodNode pending) {
        MethodNode init = requireMethod(node, "<init>", "(Ljava/io/File;Lnet/minecraft/util/datafix/DataFixer;)V");
        MethodNode next = requireMethod(node, "func_75814_c", "()Z");
        MethodNode flush = requireMethod(node, "func_75818_b", "()V");
        MethodNode load = requireMethod(node, "loadChunk__Async", "(Lnet/minecraft/world/World;II)[Ljava/lang/Object;");
        MethodInsnNode enqueue = uniqueCall(pending, Opcodes.INVOKEVIRTUAL,
            "net/minecraft/world/storage/ThreadedFileIOBase", "func_75735_a", "(L" + IO + ";)V");
        MethodInsnNode drain = uniqueCall(flush, Opcodes.INVOKEVIRTUAL, ANVIL, next.name, next.desc);
        MethodInsnNode take = uniqueCall(next, Opcodes.INVOKEINTERFACE, "java/util/Map", "remove",
            "(Ljava/lang/Object;)Ljava/lang/Object;");
        uniqueCall(next, Opcodes.INVOKESPECIAL, ANVIL, WRITE_DATA, WRITE_DATA_DESC);
        AbstractInsnNode snapshot = nextOpcode(take);
        if (!(snapshot instanceof TypeInsnNode) || snapshot.getOpcode() != Opcodes.CHECKCAST
            || !NBT.equals(((TypeInsnNode) snapshot).desc)) {
            throw new IllegalStateException("AnvilChunkLoader pending snapshot changed");
        }
        initializeQueue(node, init);
        allowOverlappingSaves(pending);
        // Keep the snapshot visible to reloads until the write (including fallback) finishes.
        take.name = "get";
        copyPendingLoad(load);

        // Both consumers enter through a private writer lock, outside the mixin's
        // cancellable writeNextIO head. A publisher only obtains the current ticket.
        pending.instructions.insertBefore(enqueue, new FieldInsnNode(Opcodes.GETFIELD,
            ANVIL, QUEUE_FIELD, "L" + QUEUE + ";"));
        pending.instructions.insertBefore(enqueue, new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
            QUEUE, "ticket", "()L" + IO + ";", false));
        flush.instructions.insertBefore(drain, new FieldInsnNode(Opcodes.GETFIELD,
            ANVIL, QUEUE_FIELD, "L" + QUEUE + ";"));
        drain.owner = QUEUE;
        drain.name = "writeOne";
    }

    private static void allowOverlappingSaves(MethodNode pending) {
        // Leave Set.contains and Map.get in place for FermiumMixins' MC-119971 redirects.
        // In unmodified Forge the guard must never suppress publication during a write.
        FieldInsnNode guard = null;
        for (AbstractInsnNode in : pending.instructions.toArray()) {
            if (in.getOpcode() != Opcodes.GETFIELD) continue;
            FieldInsnNode field = (FieldInsnNode) in;
            if (!ANVIL.equals(field.owner) || !"field_193415_c".equals(field.name)) continue;
            if (guard != null || !"Ljava/util/Set;".equals(field.desc)) {
                throw new IllegalStateException("AnvilChunkLoader save guard changed");
            }
            guard = field;
        }
        if (guard == null) throw new IllegalStateException("Missing AnvilChunkLoader save guard");
        pending.instructions.insertBefore(guard, new InsnNode(Opcodes.POP));
        pending.instructions.set(guard, new MethodInsnNode(Opcodes.INVOKESTATIC,
            "java/util/Collections", "emptySet", "()Ljava/util/Set;", false));
    }

    private static void copyPendingLoad(MethodNode load) {
        TypeInsnNode cast = null;
        for (AbstractInsnNode in : load.instructions.toArray()) {
            if (in.getOpcode() == Opcodes.CHECKCAST && NBT.equals(((TypeInsnNode) in).desc)) {
                if (cast != null) throw new IllegalStateException("Ambiguous pending chunk load");
                cast = (TypeInsnNode) in;
            }
        }
        if (cast == null) throw new IllegalStateException("Missing pending chunk load");
        load.instructions.insert(cast, new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE,
            "copyForLoad", "(L" + NBT + ";)L" + NBT + ";", false));
    }

    // Mixin 0.8.4 may append Fermium's @Shadow initializer AFTER the original
    // assignment. Only remove that exact redundant allocation. Keep both final
    // fields, the separate in-flight map and every injection point intact.
    static boolean repairFermiumPendingMap(ClassNode node) {
        if (!ANVIL.equals(node.name)) return false;
        for (FieldNode field : node.fields) {
            if (QUEUE_FIELD.equals(field.name) && ("L" + QUEUE + ";").equals(field.desc)) {
                return removeShadowInitializer(node, requireMethod(node, "<init>",
                    "(Ljava/io/File;Lnet/minecraft/util/datafix/DataFixer;)V"), BRIDGE, "newPendingMap");
            }
        }
        return false;
    }

    private static boolean removeShadowInitializer(ClassNode node, MethodNode init,
                                                   String owner, String name) {
        boolean hasInFlightMap = false;
        for (FieldNode field : node.fields) {
            if ("chunksInWrite".equals(field.name) && "Ljava/util/Map;".equals(field.desc)) {
                hasInFlightMap = true;
            }
        }
        if (!hasInFlightMap) return false;
        for (AbstractInsnNode in : init.instructions.toArray()) {
            if (!(in instanceof MethodInsnNode) || in.getOpcode() != Opcodes.INVOKESTATIC) continue;
            MethodInsnNode factory = (MethodInsnNode) in;
            if (!owner.equals(factory.owner) || !name.equals(factory.name)
                || !"()Ljava/util/concurrent/ConcurrentMap;".equals(factory.desc)) continue;
            AbstractInsnNode store = nextOpcode(factory);
            if (!storesMap(store, PENDING)) continue;
            AbstractInsnNode load = nextOpcode(store);
            AbstractInsnNode shadow = hashMapAssignment(load, PENDING);
            if (shadow == null || hashMapAssignment(nextOpcode(shadow), "chunksInWrite") == null) continue;
            // Keep line numbers and labels referred to by the merged constructor.
            for (AbstractInsnNode op = load; op != null;) {
                AbstractInsnNode next = nextOpcode(op);
                init.instructions.remove(op);
                if (op == shadow) break;
                op = next;
            }
            return true;
        }
        return false;
    }

    private static AbstractInsnNode hashMapAssignment(AbstractInsnNode load, String field) {
        if (!(load instanceof VarInsnNode) || load.getOpcode() != Opcodes.ALOAD
            || ((VarInsnNode) load).var != 0) return null;
        AbstractInsnNode allocation = nextOpcode(load);
        if (!(allocation instanceof TypeInsnNode) || allocation.getOpcode() != Opcodes.NEW
            || !"java/util/HashMap".equals(((TypeInsnNode) allocation).desc)) return null;
        AbstractInsnNode dup = nextOpcode(allocation);
        if (dup == null || dup.getOpcode() != Opcodes.DUP) return null;
        AbstractInsnNode call = nextOpcode(dup);
        if (!(call instanceof MethodInsnNode) || call.getOpcode() != Opcodes.INVOKESPECIAL) return null;
        MethodInsnNode ctor = (MethodInsnNode) call;
        if (!"java/util/HashMap".equals(ctor.owner) || !"<init>".equals(ctor.name)
            || !"()V".equals(ctor.desc)) return null;
        AbstractInsnNode store = nextOpcode(call);
        return storesMap(store, field) ? store : null;
    }

    private static boolean storesMap(AbstractInsnNode in, String name) {
        if (!(in instanceof FieldInsnNode) || in.getOpcode() != Opcodes.PUTFIELD) return false;
        FieldInsnNode field = (FieldInsnNode) in;
        return ANVIL.equals(field.owner) && name.equals(field.name) && "Ljava/util/Map;".equals(field.desc);
    }

    // MC-119971 redirects Set.contains and publishes from its own helper, skipping
    // the vanilla Map.put instruction. Both paths write to this same pending map.
    private static void installPendingMap(MethodNode init) {
        MethodInsnNode factory = null;
        for (AbstractInsnNode in : init.instructions.toArray()) {
            if (in.getOpcode() != Opcodes.PUTFIELD) continue;
            FieldInsnNode field = (FieldInsnNode) in;
            if (!ANVIL.equals(field.owner) || !PENDING.equals(field.name)) continue;
            // A merged mixin can initialise its shadow before Forge's
            // assignment. A later overwrite would bypass publication.
            if (factory != null || !"Ljava/util/Map;".equals(field.desc)) {
                throw new IllegalStateException("Ambiguous AnvilChunkLoader pending map");
            }
            AbstractInsnNode previous = in.getPrevious();
            while (previous != null && previous.getOpcode() < 0) previous = previous.getPrevious();
            if (!(previous instanceof MethodInsnNode) || previous.getOpcode() != Opcodes.INVOKESTATIC) continue;
            MethodInsnNode call = (MethodInsnNode) previous;
            if ("com/google/common/collect/Maps".equals(call.owner)
                && "newConcurrentMap".equals(call.name)
                && "()Ljava/util/concurrent/ConcurrentMap;".equals(call.desc)) factory = call;
        }
        if (factory == null) throw new IllegalStateException("AnvilChunkLoader pending map factory changed");
        factory.owner = BRIDGE;
        factory.name = "newPendingMap";
    }

    private static void initializeQueue(ClassNode node, MethodNode init) {
        boolean hasPending = false;
        for (FieldNode field : node.fields) {
            if (QUEUE_FIELD.equals(field.name)) throw new IllegalStateException("Duplicate Anvil save queue");
            if (PENDING.equals(field.name) && "Ljava/util/Map;".equals(field.desc)
                && (field.access & Opcodes.ACC_STATIC) == 0) hasPending = true;
        }
        if (!hasPending) throw new IllegalStateException("Missing AnvilChunkLoader pending map");
        removeShadowInitializer(node, init, "com/google/common/collect/Maps", "newConcurrentMap");
        installPendingMap(init);
        node.interfaces.add(QUEUE + "$Coordinated");
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL | Opcodes.ACC_SYNTHETIC,
            QUEUE_FIELD, "L" + QUEUE + ";", null, null));
        int exits = 0;
        for (AbstractInsnNode in : init.instructions.toArray()) {
            if (in.getOpcode() != Opcodes.RETURN) continue;
            InsnList code = new InsnList();
            code.add(new VarInsnNode(Opcodes.ALOAD, 0));
            code.add(new TypeInsnNode(Opcodes.NEW, QUEUE));
            code.add(new InsnNode(Opcodes.DUP));
            code.add(new VarInsnNode(Opcodes.ALOAD, 0));
            code.add(new VarInsnNode(Opcodes.ALOAD, 0));
            code.add(new FieldInsnNode(Opcodes.GETFIELD, ANVIL, PENDING, "Ljava/util/Map;"));
            code.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, QUEUE, "<init>",
                "(L" + IO + ";Ljava/util/Map;)V", false));
            code.add(new FieldInsnNode(Opcodes.PUTFIELD, ANVIL, QUEUE_FIELD, "L" + QUEUE + ";"));
            init.instructions.insertBefore(in, code);
            exits++;
        }
        if (exits != 1) throw new IllegalStateException("AnvilChunkLoader constructor changed");
    }

    private static void transformRegion(ClassNode node) {
        if (node.interfaces.contains(REGION_ACCESS)) {
            throw new IllegalStateException("RegionFile 已存在 ICE raw-write 接口");
        }
        rejectMethod(node, RAW_ACCESS_METHOD, REGION_WRITE_DESC);
        MethodNode raw = requireMethod(node, REGION_WRITE, REGION_WRITE_DESC);
        SaveFailureHooks.onSave(node, raw, 1);
        if (EarlySaveOwnership.hasThalliumFixes()) return;
        if ((raw.access & Opcodes.ACC_SYNCHRONIZED) == 0) {
            throw new IllegalStateException("RegionFile 原始写方法不再同步");
        }
        MethodNode output = requireMethod(node, REGION_OUTPUT, REGION_OUTPUT_DESC);
        TypeInsnNode allocation = null;
        MethodInsnNode constructor = null;
        int allocations = 0;
        int constructors = 0;
        for (AbstractInsnNode instruction : output.instructions.toArray()) {
            if (instruction instanceof TypeInsnNode && instruction.getOpcode() == Opcodes.NEW
                && "java/util/zip/DeflaterOutputStream".equals(((TypeInsnNode) instruction).desc)) {
                allocation = (TypeInsnNode) instruction;
                allocations++;
            }
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() == Opcodes.INVOKESPECIAL
                    && "java/util/zip/DeflaterOutputStream".equals(call.owner)
                    && "<init>".equals(call.name)
                    && "(Ljava/io/OutputStream;)V".equals(call.desc)) {
                    constructor = call;
                    constructors++;
                }
            }
        }
        if (allocations != 1 || constructors != 1 || allocation == null || constructor == null) {
            throw new IllegalStateException("RegionFile Deflater 构造图变化：new="
                + allocations + ", init=" + constructors);
        }
        AbstractInsnNode duplicate = nextOpcode(allocation);
        if (duplicate == null || duplicate.getOpcode() != Opcodes.DUP) {
            throw new IllegalStateException("RegionFile Deflater NEW/DUP 栈形状变化");
        }
        output.instructions.remove(allocation);
        output.instructions.remove(duplicate);
        output.instructions.set(constructor, new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE,
            "createDeflaterStream", "(Ljava/io/OutputStream;)Ljava/io/OutputStream;", false));

        node.interfaces.add(REGION_ACCESS);
        MethodNode accessor = new MethodNode(Opcodes.ASM5,
            Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SYNTHETIC,
            RAW_ACCESS_METHOD, REGION_WRITE_DESC, null, null);
        accessor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        accessor.instructions.add(new VarInsnNode(Opcodes.ILOAD, 1));
        accessor.instructions.add(new VarInsnNode(Opcodes.ILOAD, 2));
        accessor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 3));
        accessor.instructions.add(new VarInsnNode(Opcodes.ILOAD, 4));
        accessor.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, REGION,
            REGION_WRITE, REGION_WRITE_DESC, false));
        accessor.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(accessor);
    }

    private static void requireClass(ClassNode node, String transformedName, String expected) {
        if (!expected.equals(node.name)
            || !expected.equals(transformedName.replace('.', '/'))) {
            throw new IllegalStateException("区块保存目标类变化：" + node.name
                + "，期望 " + expected);
        }
    }

    private static MethodNode requireMethod(ClassNode node, String name, String descriptor) {
        MethodNode match = null;
        int count = 0;
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) {
                match = method;
                count++;
            }
        }
        if (count != 1 || match == null) {
            throw new IllegalStateException(node.name + '.' + name + descriptor
                + " 匹配数量应为 1，实际 " + count);
        }
        return match;
    }

    private static void rejectMethod(ClassNode node, String name, String descriptor) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) {
                throw new IllegalStateException(node.name + " 已存在 " + name);
            }
        }
    }

    private static MethodInsnNode uniqueCall(MethodNode method, int opcode,
                                             String owner, String name, String descriptor) {
        MethodInsnNode match = null;
        int count = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == opcode && owner.equals(call.owner)
                && name.equals(call.name) && descriptor.equals(call.desc)) {
                match = call;
                count++;
            }
        }
        if (count != 1 || match == null) {
            throw new IllegalStateException(method.name + " 中 " + owner + '.' + name
                + " 调用数量应为 1，实际 " + count);
        }
        return match;
    }

    private static int countCalls(MethodNode method, int opcode, String owner,
                                  String name, String descriptor) {
        int count = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == opcode && owner.equals(call.owner)
                && name.equals(call.name) && descriptor.equals(call.desc)) count++;
        }
        return count;
    }

    private static AbstractInsnNode nextOpcode(AbstractInsnNode instruction) {
        AbstractInsnNode current = instruction == null ? null : instruction.getNext();
        while (current != null && current.getOpcode() < 0) current = current.getNext();
        return current;
    }

    private static final class SafeClassWriter extends ClassWriter {
        private SafeClassWriter(ClassReader reader, int flags) { super(reader, flags); }
        @Override protected String getCommonSuperClass(String type1, String type2) {
            return "java/lang/Object";
        }
    }
}
