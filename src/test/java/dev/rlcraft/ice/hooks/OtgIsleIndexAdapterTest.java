package dev.rlcraft.ice.hooks;

import static org.junit.Assert.*;
import static org.objectweb.asm.Opcodes.*;

import dev.rlcraft.ice.optimizer.ModuleCircuitBreaker;
import dev.rlcraft.ice.optimizer.OptimizationModule;
import dev.rlcraft.ice.optimizer.OptimizerRegistry;
import dev.rlcraft.ice.optimizer.compat.otg.OtgIsleIndex;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Random;
import org.junit.Assume;
import org.junit.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import sun.misc.Unsafe;

public class OtgIsleIndexAdapterTest {
    private static final String PACKAGE = "com.pg85.otg.generator.biome.layers.";
    private static final String TARGET = PACKAGE + "LayerBiomeInBiome";
    private static final String INTERMEDIATE = PACKAGE + "IceTestLayer";
    private static final String WORLD = "com.pg85.otg.common.LocalWorld";
    private static final String CACHE = "com.pg85.otg.generator.biome.ArraysCache";
    private static final String BIOME = "com.pg85.otg.common.LocalBiome";
    private static final String IDS = "com.pg85.otg.util.BiomeIds";
    private static final String CLASS_ID = "d8efbcd616ef7f9ecd3d8b398e5ef48dd3c76808e24f839026baf55e1b747f8a";
    private static final String METHOD_DESCRIPTOR = "(L" + internal(WORLD) + ";L" + internal(CACHE) + ";IIII)[I";

    private static final int LAND_BIOME = 8388608 | 2048;
    private static final int ISLAND = 4096;

    @Test
    public void rejectedCornerSkipsHostLookupsButKeepsOceanRules() {
        OtgIsleIndex index = OtgIsleIndex.register(null, hosts(1), true, 2);
        CountingLayer layer = new CountingLayer(0);
        int land = LAND_BIOME | 3;
        assertEquals(land, layer.generate(index, land, land));
        assertEquals(1, layer.lookups);
        assertEquals(-1, layer.lastRoll);

        assertEquals(LAND_BIOME | ISLAND | 2, layer.generate(index, 0, 0));
        assertEquals(2, layer.lookups);
        assertEquals(1L, layer.oceanRolls);
        assertEquals(0L, layer.ordinaryRolls);
    }

    @Test
    public void unchangedCenterSharesOneHostLookupAcrossAll64Rules() {
        OtgIsleIndex index = null;
        for (int rule = 0; rule < 64; rule++) index = OtgIsleIndex.register(index, hosts(1), false, 1);
        CountingLayer layer = new CountingLayer(31);
        int center = LAND_BIOME | ISLAND | 1;
        assertEquals(center, layer.generate(index, LAND_BIOME | 1, center));
        assertEquals(5, layer.lookups);
        assertEquals(-1L, layer.ordinaryRolls);
        assertEquals(0L, layer.oceanRolls);
    }

    @Test
    public void oceanSuccessRemovesOceanDrawsAndRechecksLaterOrdinaryHosts() {
        OtgIsleIndex index = OtgIsleIndex.register(null, hosts(4), true, 2);
        index = OtgIsleIndex.register(index, hosts(4), true, 3);
        index = OtgIsleIndex.register(index, hosts(2, 4), true, 3);
        CountingLayer layer = new CountingLayer(0);
        assertEquals(LAND_BIOME | ISLAND | 2, layer.generate(index, 0, 0));
        assertEquals(6, layer.lookups);
        assertEquals(1L, layer.oceanRolls);
        assertEquals(5L, layer.ordinaryRolls);
    }

    @Test
    public void changedCenterAdmitsOnlyLaterRulesIncludingSignBit() {
        OtgIsleIndex index = OtgIsleIndex.register(null, hosts(1), false, 3);
        index = OtgIsleIndex.register(index, hosts(1, 2), false, 1);
        for (int rule = 2; rule < 63; rule++) index = OtgIsleIndex.register(index, hosts(2), false, 3);
        index = OtgIsleIndex.register(index, hosts(1), false, 3);
        CountingLayer layer = new CountingLayer(1);
        assertEquals(LAND_BIOME | ISLAND | 1, layer.generate(index, LAND_BIOME | 1, LAND_BIOME | 2));
        assertEquals(6, layer.lookups);
        assertEquals(Long.MIN_VALUE | 2L, layer.ordinaryRolls);
    }

    private static boolean[] hosts(int... ids) {
        boolean[] hosts = new boolean[2048];
        for (int id : ids) hosts[id] = true;
        return hosts;
    }

    private static final class CountingLayer implements OtgIsleIndex.LayerAccess {
        final int success;
        int lookups, lastRoll = -1;
        long oceanRolls, ordinaryRolls;

        CountingLayer(int success) { this.success = success; }

        int generate(OtgIsleIndex index, int corner, int center) {
            int[] source = {corner, 0, corner, 0, center, 0, corner, 0, corner};
            return index.generate(this, source, new int[1], -17, 31, 1, 1)[0];
        }

        @Override public int ice$biomeId(int packed) {
            lookups++;
            return (packed & LAND_BIOME) == LAND_BIOME ? packed & 2047 : 4;
        }

        @Override public int ice$rollIsle(int index, int x, int z, boolean ocean, boolean ordinary) {
            assertEquals(-17, x);
            assertEquals(31, z);
            assertTrue(index > lastRoll);
            assertTrue(ocean || ordinary);
            lastRoll = index;
            if (ocean) oceanRolls |= 1L << index;
            if (ordinary) ordinaryRolls |= 1L << index;
            return index != success ? 0 : ocean ? 1 : 2;
        }
    }

    @Test
    public void realIndevLayerProducesIdenticalPackedCells() throws Exception {
        File otg = new File(System.getProperty("ice.otg.indev.jar", ""));
        Assume.assumeTrue("Pass -PotgIndevJar to exercise the installed OTG binary", otg.isFile());
        OptimizationModule module = OptimizationModule.OTG_ISLE_INDEX;
        ModuleCircuitBreaker breaker = OptimizerRegistry.breaker(module);
        boolean paused = OptimizerRegistry.isRuntimePaused();
        breaker.resetRuntimeState();
        try (OtgLoader vanilla = new OtgLoader(otg, false); OtgLoader optimized = new OtgLoader(otg, true)) {
            breaker.configure(true, 3);
            OptimizerRegistry.setRuntimePaused(false);
            OptimizerRegistry.patchInstalled(module.getId(), TARGET, CLASS_ID);
            assertTrue(OptimizerRegistry.isOperational(module));
            Random random = new Random(876271);
            for (int version : new int[] {8, 9}) {
                for (int count : new int[] {0, 1, 32, 64, 65}) {
                    Fixture original = new Fixture(vanilla, version);
                    Fixture patched = new Fixture(optimized, version);
                    for (int index = 0; index < count; index++) {
                        boolean[] hosts = new boolean[2048];
                        for (int host = 0; host <= 4; host++) hosts[host] = random.nextInt(4) != 0;
                        boolean ocean = (index & 1) != 0;
                        int id = index % 5;
                        int chance = 1 + random.nextInt(8);
                        original.addRule(id, hosts, ocean, chance);
                        patched.addRule(id, hosts, ocean, chance);
                    }
                    assertEquals(count > 0 && count <= 64, patched.indexEnabled());
                    for (int pass = 0; pass < 20; pass++) {
                        int width = 17, height = 13;
                        int[] input = new int[(width + 2) * (height + 2)];
                        for (int cell = 0; cell < input.length; cell++) {
                            int biome = random.nextInt(5);
                            int flags = random.nextInt(4) == 0 ? 0 : 8388608 | 2048;
                            input[cell] = flags | biome | (random.nextInt(4) << 21) | (random.nextBoolean() ? 8192 : 0);
                            if ((pass & 3) == 0) input[cell] &= ~2048;
                        }
                        int x = random.nextInt(4000) - 2000;
                        int z = random.nextInt(4000) - 2000;
                        assertArrayEquals(original.generate(input, x, z, width, height),
                            patched.generate(input, x, z, width, height));
                    }
                }
            }
        } finally {
            breaker.resetRuntimeState();
            OptimizerRegistry.setRuntimePaused(paused);
        }
    }

    private static final class Fixture {
        private final OtgLoader loader;
        private final Object instance;
        private final Object cache;
        private final Object child;
        private final Method add;
        private final Method generate;
        private final Method release;
        private final Constructor<?> ids;

        Fixture(OtgLoader loader, int version) throws Exception {
            this.loader = loader;
            Class<?> layer = loader.loadClass(PACKAGE + "Layer");
            Class<?> target = loader.loadClass(TARGET);
            Class<?> cacheClass = loader.loadClass(CACHE);
            Class<?> childClass = loader.loadClass(INTERMEDIATE);
            Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
            instance = unsafe.allocateInstance(target);
            child = unsafe.allocateInstance(childClass);
            cache = cacheClass.getConstructor().newInstance();
            field(layer, "defaultOceanId").set(instance, 4);
            field(layer, "child").set(instance, child);
            field(target, "worldSeed").set(instance, -9318271237312L);
            Object save = loader.loadClass("com.pg85.otg.worldsave.WorldSaveData")
                .getConstructor(int.class).newInstance(version);
            field(target, "worldSaveData").set(instance, save);
            field(target, "isles").set(instance, new ArrayList<Object>());
            add = target.getDeclaredMethod("addIsle", loader.loadClass(BIOME), int.class, boolean[].class, boolean.class);
            add.setAccessible(true);
            generate = target.getMethod("getInts", loader.loadClass(WORLD), cacheClass,
                int.class, int.class, int.class, int.class);
            release = cacheClass.getDeclaredMethod("release");
            release.setAccessible(true);
            ids = loader.loadClass(IDS).getConstructor(int.class, int.class, boolean.class);
        }

        void addRule(int id, boolean[] hosts, boolean ocean, int chance) throws Exception {
            Object biomeIds = ids.newInstance(id, id, false);
            Object biome = Proxy.newProxyInstance(loader, new Class<?>[] {loader.loadClass(BIOME)},
                (proxy, method, args) -> method.getName().equals("getIds") ? biomeIds : "ice_differential_test");
            add.invoke(instance, biome, chance, hosts, ocean);
        }

        boolean indexEnabled() throws Exception {
            Object index = field(instance.getClass(), "ice$isleIndex").get(instance);
            return OtgIsleIndex.isEnabled((OtgIsleIndex) index, 4);
        }

        int[] generate(int[] input, int x, int z, int width, int height) throws Exception {
            field(child.getClass(), "input").set(child, input);
            int[] output = (int[]) generate.invoke(instance, null, cache, x, z, width, height);
            int[] copy = java.util.Arrays.copyOf(output, width * height);
            release.invoke(cache);
            return copy;
        }
    }

    private static final class OtgLoader extends URLClassLoader {
        private final boolean optimized;

        OtgLoader(File file, boolean optimized) throws Exception {
            super(new URL[] {file.toURI().toURL()}, OtgIsleIndexAdapterTest.class.getClassLoader());
            this.optimized = optimized;
        }

        @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!name.startsWith("com.pg85.otg.")) return super.loadClass(name, resolve);
            Class<?> type = findLoadedClass(name);
            if (type == null) {
                if (name.equals(INTERMEDIATE)) {
                    byte[] code = childLayer();
                    type = defineClass(name, code, 0, code.length);
                } else if (optimized && name.equals(TARGET)) {
                    URL resource = findResource(internal(name) + ".class");
                    try (InputStream input = resource.openStream()) {
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        byte[] buffer = new byte[4096];
                        for (int read; (read = input.read(buffer)) != -1;) out.write(buffer, 0, read);
                        byte[] original = out.toByteArray();
                        assertTrue(OptimizerTargetCatalog.find(TARGET).accepts(CoreClassFingerprint.sha256(original)));
                        byte[] code = new IceOptimizerTransformer().transform(name, name, original);
                        assertNotSame(original, code);
                        type = defineClass(name, code, 0, code.length);
                    } catch (java.io.IOException failure) {
                        throw new ClassNotFoundException(name, failure);
                    }
                } else type = findClass(name);
            }
            if (resolve) resolveClass(type);
            return type;
        }
    }

    private static byte[] childLayer() {
        ClassWriter writer = new ClassWriter(0);
        String child = internal(INTERMEDIATE);
        writer.visit(V1_8, ACC_PUBLIC | ACC_SUPER, child, null, internal(PACKAGE + "Layer"), null);
        writer.visitField(ACC_PUBLIC, "input", "[I", null, null).visitEnd();
        MethodVisitor get = writer.visitMethod(ACC_PUBLIC, "getInts", METHOD_DESCRIPTOR, null, null);
        get.visitCode();
        get.visitVarInsn(ALOAD, 0);
        get.visitFieldInsn(GETFIELD, child, "input", "[I");
        get.visitInsn(ARETURN);
        get.visitMaxs(1, 7);
        get.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static String internal(String name) {
        return name.replace('.', '/');
    }
}
