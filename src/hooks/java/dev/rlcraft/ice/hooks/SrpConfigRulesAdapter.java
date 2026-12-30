package dev.rlcraft.ice.hooks;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.*;

/** Reset compiled rules at their real configuration publication points, never by polling. */
final class SrpConfigRulesAdapter implements OptimizerBytecodeAdapter {
    static final String TARGET = "com/dhanantry/scapeandrunparasites/util/config/SRPConfig";

    @Override public byte[] transform(String name, byte[] bytes, TargetSpec spec) {
        boolean weakness = OptimizerBootstrapPolicy.allows("srp-weakness-rules");
        boolean infestation = OptimizerBootstrapPolicy.allows("srp-infestation-cache");
        if (!weakness && !infestation) throw new OptimizerAdapterSkippedException("SRP rule caches disabled");
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        List<String> weaknessFields = Arrays.asList(SrpWeaknessAdapter.FIELDS);
        Set<String> published = new HashSet<String>();
        reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override public MethodVisitor visitMethod(int access, String method, String desc,
                    String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM5, super.visitMethod(access, method, desc, signature, exceptions)) {
                    @Override public void visitFieldInsn(int opcode, String owner, String field, String type) {
                        super.visitFieldInsn(opcode, owner, field, type);
                        if (opcode != Opcodes.PUTSTATIC || !TARGET.equals(owner) || !"[Ljava/lang/String;".equals(type)) return;
                        String bridge = null;
                        if (weakness && weaknessFields.contains(field)) bridge = SrpWeaknessAdapter.BRIDGE;
                        if (infestation && (field.equals("blockBList") || field.equals("blockBBiomeList")))
                            bridge = SrpInfestationCacheAdapter.BRIDGE;
                        if (bridge != null) {
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge, "invalidate", "()V", false);
                            published.add(field);
                        }
                    }
                };
            }
        }, 0);
        // SRP 1.9.21 publishes infestation arrays in SRPConfigSystems and SRPConfigWorld.
        // Its six assignments here cover only the three weakness fields, each written twice.
        if (published.isEmpty()) throw new OptimizerAdapterSkippedException("No selected rules published in SRPConfig");
        if (weakness && !published.containsAll(weaknessFields))
            throw new IllegalStateException("SRP weakness assignments changed");
        return writer.toByteArray();
    }
}
