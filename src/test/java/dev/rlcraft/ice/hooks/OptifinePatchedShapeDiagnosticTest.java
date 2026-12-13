package dev.rlcraft.ice.hooks;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import dev.rlcraft.ice.early.EarlyRendererOwnership;
import java.util.Collections;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Assertive end-to-end regression for the reviewed OptiFine G5 patch shapes. */
public final class OptifinePatchedShapeDiagnosticTest {
    @Test
    public void shaderPackTakesTheIncomingVisibilityLoop() throws Exception {
        OptifinePatchedClassSupport support = OptifinePatchedClassSupport.openOrSkip();
        EarlyRendererOwnership.initialize(false, true);
        try {
            byte[] transformed = adapt(new PrimitiveTerrainVisibilityAdapter(
                    PrimitiveTerrainVisibilityAdapter.Part.RENDER_GLOBAL),
                PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL,
                support.patchAndRemap("buy", "net.minecraft.client.renderer.RenderGlobal"));
            ClassNode global = new ClassNode(Opcodes.ASM5);
            new ClassReader(transformed).accept(global, 0);
            MethodNode setup = global.methods.stream()
                .filter(method -> PrimitiveTerrainVisibilityAdapter.SETUP_TERRAIN.equals(method.name)
                    && PrimitiveTerrainVisibilityAdapter.SETUP_TERRAIN_DESC.equals(method.desc))
                .findFirst().get();
            for (AbstractInsnNode instruction : setup.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!NativeTerrainFrameAdapter.VISIBILITY.equals(call.owner)) continue;
                AbstractInsnNode skip = nextCode(call);
                assertEquals(Opcodes.GOTO, skip.getOpcode());
                for (AbstractInsnNode previous = call.getPrevious(); previous != null; previous = previous.getPrevious()) {
                    if (previous.getOpcode() != Opcodes.IFNE) continue;
                    JumpInsnNode guard = (JumpInsnNode) previous;
                    MethodInsnNode test = (MethodInsnNode) previous.getPrevious();
                    assertEquals("Config", test.owner);
                    assertEquals("isShaders", test.name);
                    assertEquals(Opcodes.ALOAD, nextCode(guard.label).getOpcode());
                    MethodInsnNode isEmpty = (MethodInsnNode) nextCode(nextCode(guard.label));
                    assertEquals("isEmpty", isEmpty.name);
                    assertTrue(setup.instructions.indexOf(((JumpInsnNode) skip).label)
                        > setup.instructions.indexOf(isEmpty));
                    return;
                }
            }
            throw new AssertionError("Shader visibility dispatch missing");
        } finally {
            EarlyRendererOwnership.initialize(false);
            support.close();
        }
    }

    private static AbstractInsnNode nextCode(AbstractInsnNode instruction) {
        do { instruction = instruction.getNext(); } while (instruction.getOpcode() < 0);
        return instruction;
    }

    @Test
    public void reviewedPostPatchShapesPassTheirProductionAdapters() throws Exception {
        OptifinePatchedClassSupport support = OptifinePatchedClassSupport.openOrSkip();
        try {
            byte[] container = adapt(new ModernTerrainAdapter(
                    ModernTerrainAdapter.Part.CONTAINER_ACCESS),
                ModernTerrainAdapter.CONTAINER,
                support.patchAndRemap("bun",
                    "net.minecraft.client.renderer.ChunkRenderContainer"));
            assertShape(container, ModernTerrainAdapter.CONTAINER,
                ModernTerrainAdapter.ACCESS);

            byte[] global = adapt(new PrimitiveTerrainVisibilityAdapter(
                    PrimitiveTerrainVisibilityAdapter.Part.RENDER_GLOBAL),
                PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL,
                support.patchAndRemap("buy",
                    "net.minecraft.client.renderer.RenderGlobal"));
            assertShape(global, PrimitiveTerrainVisibilityAdapter.RENDER_GLOBAL,
                PrimitiveTerrainVisibilityAdapter.GLOBAL_ACCESS);

            byte[] info = adapt(new PrimitiveTerrainVisibilityAdapter(
                    PrimitiveTerrainVisibilityAdapter.Part.RENDER_INFO),
                PrimitiveTerrainVisibilityAdapter.RENDER_INFO,
                support.patchAndRemap("buy$a",
                    "net.minecraft.client.renderer.RenderGlobal$ContainerLocalRenderInformation"));
            assertShape(info, PrimitiveTerrainVisibilityAdapter.RENDER_INFO,
                PrimitiveTerrainVisibilityAdapter.INFO_ACCESS);

            byte[] sprite = adapt(new AnimatedTextureAdapter(
                    AnimatedTextureAdapter.Part.SPRITE),
                AnimatedTextureAdapter.SPRITE,
                support.patchAndRemap("cdq",
                    "net.minecraft.client.renderer.texture.TextureAtlasSprite"));
            assertShape(sprite, AnimatedTextureAdapter.SPRITE, null);
        } finally {
            support.close();
        }
    }

    private static byte[] adapt(OptimizerBytecodeAdapter adapter, String className,
                                byte[] original) throws Exception {
        return adapter.transform(className, original,
            new TargetSpec(className, "optifine-g5-regression", "test",
                Collections.<String>emptySet()));
    }

    private static void assertShape(byte[] bytes, String name, String expectedInterface) {
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
        assertEquals(name, node.name);
        if (expectedInterface != null) assertTrue(node.interfaces.contains(expectedInterface));
    }
}
