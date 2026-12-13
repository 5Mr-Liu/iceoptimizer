package dev.rlcraft.ice.hooks;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.GeneratorAdapter;
import org.objectweb.asm.commons.Method;
import org.objectweb.asm.tree.*;

/** Hooks the audited OTG indev layer while retaining its original generator as a fallback. */
final class OtgIsleIndexAdapter implements OptimizerBytecodeAdapter, Opcodes {
    private static final String PACKAGE = "com/pg85/otg/generator/biome/layers/";
    private static final String OWNER = PACKAGE + "LayerBiomeInBiome";
    private static final String ISLE = OWNER + "$Isle";
    private static final String RNG = PACKAGE + "LayerRNG";
    private static final String INDEX = "dev/rlcraft/ice/optimizer/compat/otg/OtgIsleIndex";
    private static final String ACCESS = INDEX + "$LayerAccess";
    private static final String INDEX_TYPE = "L" + INDEX + ";";
    private static final String FIELD = "ice$isleIndex";
    private static final String ARRAYS_CACHE = "com/pg85/otg/generator/biome/ArraysCache";
    private static final String LOCAL_WORLD = "Lcom/pg85/otg/common/LocalWorld;";

    @Override
    public byte[] transform(String name, byte[] bytes, TargetSpec target) {
        String fingerprint = CoreClassFingerprint.sha256(bytes);
        if (!target.accepts(fingerprint)) {
            OptimizerDiscovery.dump(target, fingerprint, bytes);
            throw new OptimizerAdapterSkippedException("Unaudited OTG island layer fingerprint " + fingerprint);
        }
        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode(ASM5);
        reader.accept(node, ClassReader.EXPAND_FRAMES);
        node.interfaces.add(ACCESS);
        node.fields.add(new FieldNode(ACC_PRIVATE | ACC_SYNTHETIC, FIELD, INDEX_TYPE, null, null));

        MethodNode add = ModelStateBatchMethodProof.method(node, "addIsle",
            "(Lcom/pg85/otg/common/LocalBiome;I[ZZ)V");
        MethodNode generate = ModelStateBatchMethodProof.method(node, "getInts",
            "(" + LOCAL_WORLD + "L" + ARRAYS_CACHE + ";IIII)[I");
        addRegistration(add);
        addFastPath(generate);
        addBiomeAccessor(node);
        addRandomRoll(node);

        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
            @Override protected String getCommonSuperClass(String first, String second) {
                return "java/lang/Object";
            }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void addRegistration(MethodNode add) {
        AbstractInsnNode end = add.instructions.getLast();
        while (end.getOpcode() < 0) end = end.getPrevious();
        if (end.getOpcode() != RETURN) throw new IllegalStateException("Changed OTG island registration");
        InsnList hook = new InsnList();
        hook.add(new VarInsnNode(ALOAD, 0));
        hook.add(new InsnNode(DUP));
        hook.add(new FieldInsnNode(GETFIELD, OWNER, FIELD, INDEX_TYPE));
        hook.add(new VarInsnNode(ALOAD, 3));
        hook.add(new VarInsnNode(ILOAD, 4));
        hook.add(new VarInsnNode(ALOAD, 5));
        hook.add(new FieldInsnNode(GETFIELD, ISLE, "biomeId", "S"));
        hook.add(new MethodInsnNode(INVOKESTATIC, INDEX, "register",
            "(" + INDEX_TYPE + "[ZZI)" + INDEX_TYPE, false));
        hook.add(new FieldInsnNode(PUTFIELD, OWNER, FIELD, INDEX_TYPE));
        add.instructions.insertBefore(end, hook);
    }

    private static void addFastPath(MethodNode generate) {
        // Both paths use the original child request and ArraysCache checkout.
        for (AbstractInsnNode instruction : generate.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!call.owner.equals(ARRAYS_CACHE) || !call.name.equals("getArray") || !call.desc.equals("(I)[I")) continue;
            AbstractInsnNode store = call.getNext();
            while (store != null && store.getOpcode() < 0) store = store.getNext();
            if (!(store instanceof VarInsnNode) || store.getOpcode() != ASTORE || ((VarInsnNode) store).var != 12)
                throw new IllegalStateException("Changed OTG island array checkout");
            LabelNode vanilla = new LabelNode();
            InsnList hook = new InsnList();
            hook.add(new VarInsnNode(ALOAD, 0));
            hook.add(new FieldInsnNode(GETFIELD, OWNER, FIELD, INDEX_TYPE));
            hook.add(new VarInsnNode(ALOAD, 0));
            hook.add(new FieldInsnNode(GETFIELD, PACKAGE + "Layer", "defaultOceanId", "I"));
            hook.add(new MethodInsnNode(INVOKESTATIC, INDEX, "isEnabled", "(" + INDEX_TYPE + "I)Z", false));
            hook.add(new JumpInsnNode(IFEQ, vanilla));
            hook.add(new VarInsnNode(ALOAD, 0));
            hook.add(new FieldInsnNode(GETFIELD, OWNER, FIELD, INDEX_TYPE));
            hook.add(new VarInsnNode(ALOAD, 0));
            hook.add(new VarInsnNode(ALOAD, 11));
            hook.add(new VarInsnNode(ALOAD, 12));
            for (int arg = 3; arg <= 6; arg++) hook.add(new VarInsnNode(ILOAD, arg));
            hook.add(new MethodInsnNode(INVOKEVIRTUAL, INDEX, "generate", "(L" + ACCESS + ";[I[IIIII)[I", false));
            hook.add(new InsnNode(ARETURN));
            hook.add(vanilla);
            generate.instructions.insert(store, hook);
            return;
        }
        throw new IllegalStateException("Missing OTG island array checkout");
    }

    private static void addBiomeAccessor(ClassNode node) {
        MethodNode method = new MethodNode(ACC_PUBLIC | ACC_FINAL | ACC_SYNTHETIC, "ice$biomeId", "(I)I", null, null);
        method.visitVarInsn(ALOAD, 0);
        method.visitVarInsn(ILOAD, 1);
        method.visitMethodInsn(INVOKEVIRTUAL, OWNER, "getBiomeFromLayer", "(I)I", false);
        method.visitInsn(IRETURN);
        node.methods.add(method);
    }

    private static void addRandomRoll(ClassNode node) {
        MethodNode method = new MethodNode(ACC_PUBLIC | ACC_FINAL | ACC_SYNTHETIC,
            "ice$rollIsle", "(IIIZZ)I", null, null);
        GeneratorAdapter code = new GeneratorAdapter(method, method.access, method.name, method.desc);
        Type isleType = Type.getObjectType(ISLE);
        Type rngType = Type.getObjectType(RNG);
        int candidate = code.newLocal(isleType);
        int random = code.newLocal(rngType);
        int chance = code.newLocal(Type.INT_TYPE);
        code.loadThis();
        Type list = Type.getObjectType("java/util/List");
        code.getField(Type.getObjectType(OWNER), "isles", list);
        code.loadArg(0);
        code.invokeInterface(list, new Method("get", "(I)Ljava/lang/Object;"));
        code.checkCast(isleType);
        code.storeLocal(candidate);
        code.loadLocal(candidate);
        code.getField(isleType, "rng", rngType);
        code.storeLocal(random);
        code.loadLocal(candidate);
        code.getField(isleType, "chance", Type.INT_TYPE);
        code.storeLocal(chance);

        code.loadLocal(random);
        code.loadArg(1);
        code.loadArg(2);
        code.invokeInterface(rngType, new Method("initChunkSeed", "(II)V"));
        // The ocean draw precedes the ordinary draw. Both share the same seeded RNG.
        for (int branch = 0; branch < 2; branch++) {
            org.objectweb.asm.Label next = code.newLabel();
            code.loadArg(3 + branch);
            code.ifZCmp(GeneratorAdapter.EQ, next);
            code.loadLocal(random);
            code.loadLocal(chance);
            code.invokeInterface(rngType, new Method("nextChunkInt", "(I)I"));
            code.ifZCmp(GeneratorAdapter.NE, next);
            code.push(branch + 1);
            code.returnValue();
            code.mark(next);
        }
        code.push(0);
        code.returnValue();
        code.endMethod();
        node.methods.add(method);
    }
}
