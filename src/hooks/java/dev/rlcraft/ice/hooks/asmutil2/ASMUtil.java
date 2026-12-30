/*
 * Copyright (c) 2021-present Meldexun
 * SPDX-License-Identifier: MIT
 * Relocated subset of ASMUtil 2.8.1 (849ab03066efc6fefc3581c8d082aeebcdc5b227).
 * See META-INF/LICENSE-ASMUtil.txt for the license.
 */
package dev.rlcraft.ice.hooks.asmutil2;

import java.util.function.Function;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LabelNode;

/** Keep just the instruction builders compatible with Forge's bundled ASM. */
public final class ASMUtil {
    private ASMUtil() { }

    public static InsnList listOf(AbstractInsnNode... insns) {
        InsnList list = new InsnList();
        for (AbstractInsnNode insn : insns) {
            list.add(insn);
        }
        return list;
    }

    public static InsnList listWithLabel(Function<LabelNode, InsnList> mappingFunction) {
        return mappingFunction.apply(new LabelNode());
    }
}
