package dev.rlcraft.ice.hooks;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.common.io.ByteStreams;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import org.junit.Assume;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public final class OptifineDynamicLightsAdapterTest {
    @Test
    public void g5SkipsRefreshWhenUnloadingNonLuminousEntities() throws Exception {
        String jarPath = System.getProperty("ice.optifine.jar", "").trim();
        Assume.assumeFalse("run with -PoptifineJar=<jar>", jarPath.isEmpty());
        byte[] original;
        try (JarFile jar = new JarFile(jarPath);
             InputStream input = jar.getInputStream(jar.getJarEntry("net/optifine/DynamicLights.class"))) {
            original = ByteStreams.toByteArray(input);
        }
        byte[] bytes = new OptifineDynamicLightsAdapter(OptifineDynamicLightsAdapter.Part.LIGHTS)
            .transform(OptifineDynamicLightsAdapter.LIGHTS, original, null);
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(bytes).accept(node, 0);

        // Run the transformed G5 methods in isolation, without bootstrapping Minecraft.
        Map<String, String> names = new HashMap<String, String>();
        names.put(OptifineDynamicLightsAdapter.MAP, Type.getInternalName(LightMap.class));
        names.put(OptifineDynamicLightsAdapter.LIGHT, Type.getInternalName(Light.class));
        names.put(OptifineDynamicLightsAdapter.BRIDGE, Type.getInternalName(OptifineDynamicLightsAdapterTest.class));
        names.put("vg", Type.getInternalName(Entity.class));
        names.put("buy", "java/lang/Object");
        ClassWriter writer = new ClassWriter(0);
        ClassRemapper output = new ClassRemapper(writer, new SimpleRemapper(names));
        output.visit(node.version, Opcodes.ACC_PUBLIC, node.name, null, "java/lang/Object", null);
        output.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "mapDynamicLights",
            "L" + OptifineDynamicLightsAdapter.MAP + ";", null, null).visitEnd();
        int updateRefreshes = 0;
        for (MethodNode method : node.methods) {
            if ("entityRemoved".equals(method.name) || "clear".equals(method.name)
                || "removeLights".equals(method.name)) method.accept(output);
            if ("update".equals(method.name)) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) insn;
                    if (OptifineDynamicLightsAdapter.BRIDGE.equals(call.owner)
                        && "refresh".equals(call.name)) updateRefreshes++;
                }
            }
        }
        assertEquals(2, updateRefreshes); // Empty and populated map, excluding the 50 ms throttle.
        output.visitEnd();
        final byte[] isolated = writer.toByteArray();
        Class<?> lights = new ClassLoader(getClass().getClassLoader()) {
            Class<?> load() { return defineClass(null, isolated, 0, isolated.length); }
        }.load();
        LightMap map = new LightMap();
        lights.getField("mapDynamicLights").set(null, map);
        Method remove = lights.getMethod("entityRemoved", Entity.class, Object.class);
        Light light = new Light();
        map.values.add(light);
        for (int i = 0; i < 100; i++) remove.invoke(null, new Entity(i), null);
        assertEquals(0, map.refreshes);
        remove.invoke(null, new Entity(100), null);
        assertTrue(light.updated);
        assertEquals(1, map.refreshes);
        map.values.add(new Light());
        lights.getMethod("clear").invoke(null);
        assertEquals(2, map.refreshes);
        map.values.add(new Light());
        lights.getMethod("removeLights", Object.class).invoke(null, new Object());
        assertEquals(3, map.refreshes);
    }

    public static void refresh(Object value) {
        LightMap map = (LightMap) value;
        assertFalse(Thread.holdsLock(map));
        assertTrue(map.values.isEmpty());
        map.refreshes++;
    }

    public static final class Entity {
        private final int id;
        Entity(int id) { this.id = id; }
        public int S() { return id; }
    }

    public static final class Light {
        boolean updated;
        public void updateLitChunks(Object renderer) { updated = true; }
    }

    public static final class LightMap {
        final List<Light> values = new ArrayList<Light>();
        int refreshes;
        public Light remove(int id) { return id == 100 ? values.remove(0) : null; }
        public List<Light> valueList() { return values; }
        public void clear() { values.clear(); }
    }
}
