package dev.rlcraft.ice.hooks;

import static org.junit.Assert.*;
import dev.rlcraft.ice.early.EarlyRendererOwnership;
import dev.rlcraft.ice.optimizer.ClientOptimizerConfig;
import dev.rlcraft.ice.optimizer.OptimizationModule;
import dev.rlcraft.ice.optimizer.OptimizerConfig;
import dev.rlcraft.ice.optimizer.ServerOptimizerConfig;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.EnumSet;
import java.util.jar.*;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ExternalTerrainRendererDiscoveryTest {
    private static final String CELERITAS = "org.taumc.celeritas.core.CeleritasLoadingPlugin";
    private static final String PLUGIN = CELERITAS.replace('.', '/') + ".class";
    private static final String RENDERER = "org/taumc/celeritas/impl/render/terrain/CeleritasWorldRenderer.class";
    private static final String SRP_REGISTRY = "org/taumc/celeritas/impl/render/model/SrpModelRegistry.class";
    private static final String GPU = "org/taumc/celeritas/impl/render/model/SrpGpuBatch.class";
    private static final String GPU_MIXIN = "org/taumc/celeritas/mixin/core/render/SrpModelRendererMixin.class";
    private static final String SHADER = "org/taumc/celeritas/impl/shaders/SrpShaderBatch.class";
    private static final String SHADER_MIXIN = "org/taumc/celeritas/mixin/shaders/compat/SrpShaderModelRendererMixin.class";
    private static final String MIXIN_PLUGIN = "org/taumc/celeritas/mixin/CeleritasVintageMixinPlugin.class";
    private static final String MIXIN_CONFIG = "{\"package\": \"org.taumc.celeritas.mixin\", \"client\": [],"
        + "\"plugin\": \"org.taumc.celeritas.mixin.CeleritasVintageMixinPlugin\"}";
    private static final String DISPATCHER = VanillaChunkRenderAdapter.DISPATCHER.replace('/', '.');
    private static final String THALLIUM = "me.landon9999.thalliumfixes.core.FixesLoadingPlugin";
    private static final String THALLIUM_PLUGIN = THALLIUM.replace('.', '/') + ".class";
    private static final String SAVE_MIXINS = "me/landon9999/thalliumfixes/mixin/server/save/";
    private static final String SAVE_JSON = "mixins.thalliumfixes.server.json";
    private static final EnumSet<OptimizationModule> CHUNK_MODULES = EnumSet.of(
        OptimizationModule.VANILLA_CHUNK_DISPATCH, OptimizationModule.VANILLA_CHUNK_SORT,
        OptimizationModule.VANILLA_CHUNK_VBO_UPLOAD);

    @Rule public final TemporaryFolder temporary = new TemporaryFolder();
    private OptimizerConfig.Settings previous;

    @Before public void defaults() {
        previous = OptimizerConfig.settings;
        OptimizerConfig.settings = new OptimizerConfig.Settings();
        OptimizerBootstrapPolicy.initialize(null);
    }

    @After public void restore() {
        OptimizerConfig.settings = previous;
        OptimizerBootstrapPolicy.initialize(null);
    }

    @Test public void detectsRenamedArchiveAndVersionDirectoryButNotDisabledFiles() throws Exception {
        File game = temporary.newFolder();
        File jar = new File(game, "mods/1.12.2/renamed-renderer.jar");
        write(jar, true, true);
        assertTrue(ExternalTerrainRendererDiscovery.present(game));
        Files.move(jar.toPath(), new File(jar.getParentFile(), "renamed-renderer.jar.disabled").toPath());
        assertFalse(ExternalTerrainRendererDiscovery.present(game));
    }

    @Test public void filenamesAndIncompleteArchivesAreNotOwnershipEvidence() throws Exception {
        File game = temporary.newFolder();
        File jar = new File(game, "mods/Nothirium.jar");
        write(jar, false, true);
        assertFalse(ExternalTerrainRendererDiscovery.present(game));
        write(jar, true, false);
        assertFalse(ExternalTerrainRendererDiscovery.present(game));
        Files.write(jar.toPath(), new byte[]{1,2,3});
        assertFalse(ExternalTerrainRendererDiscovery.present(game));
    }

    @Test public void bootstrapAndRuntimeAgreeWithoutRewritingUserSettings() throws Exception {
        File game = temporary.newFolder();
        write(new File(game, "mods/external.jar"), true, true);
        ClientOptimizerConfig external = assertExternalPolicy(game, false);
        assertAdapter("meldexun.nothirium.mc.util.FogUtil", "nothirium-fog-compatibility", true);
        OptimizerBootstrapPolicy.initialize(null);
        assertFalse(ClientOptimizerConfig.capture().usesExternalTerrainRenderer());
        assertTrue("captured decision stays immutable", external.usesExternalTerrainRenderer());
        assertTrue(ClientOptimizerConfig.capture().enabled(OptimizationModule.MODERN_TERRAIN_BACKEND));
    }

    @Test public void renamedVoxtaviumWinsOverForcedNativeAndRestoresConfigOnRemoval() throws Exception {
        File game = temporary.newFolder();
        File config = new File(game, "config/ice-optimizer.cfg");
        assertTrue(config.getParentFile().mkdir());
        byte[] settings = ("general {\nsettings {\nB:enabled=true\nB:nativeTerrainRenderer=true\n"
            + "B:modernRenderer=true\n}\n}\n").getBytes(StandardCharsets.UTF_8);
        Files.write(config.toPath(), settings);
        File jar = new File(game, "mods/1.12.2/renamed.jar");
        writeConfigured(jar, CELERITAS, true, null, MIXIN_CONFIG, PLUGIN, RENDERER, MIXIN_PLUGIN,
            SRP_REGISTRY, GPU, GPU_MIXIN, SHADER, SHADER_MIXIN);
        assertDiscovery(game, "Voxtavium");
        ClientOptimizerConfig external = assertExternalPolicy(game, true, true);
        assertArrayEquals(settings, Files.readAllBytes(config.toPath()));
        Files.move(jar.toPath(), new File(jar.getParent(), "renamed.jar.disabled").toPath());
        assertFalse(ExternalTerrainRendererDiscovery.present(game));
        ClientOptimizerConfig restored = bootstrap(game);
        assertFalse(EarlyRendererOwnership.hasCeleritas());
        assertFalse(restored.usesExternalTerrainRenderer());
        assertTrue(restored.usesNativeTerrainRenderer());
        assertAdapter(DISPATCHER, "native-terrain-vbo-selection", true);
        assertChunkAdapters(true);
        assertModelAdapters(false, false);
        assertTrue(restored.enabled(OptimizationModule.SRP_STATIC_MESH));
        assertTrue(restored.enabled(OptimizationModule.LYCANITES_OBJ_RENDER));
        assertFalse(external.enabled(OptimizationModule.SRP_STATIC_MESH));
        assertFalse(external.enabled(OptimizationModule.LYCANITES_OBJ_RENDER));
        for (OptimizationModule module : CHUNK_MODULES) {
            assertTrue(restored.enabled(module));
            assertFalse(external.enabled(module));
        }
        assertArrayEquals(settings, Files.readAllBytes(config.toPath()));
    }

    @Test public void srpBatchingRequiresACompleteRenderingPathWithinTheTerrainJar() throws Exception {
        File game = temporary.newFolder();
        File jar = new File(game, "mods/renamed.jar");
        writeConfigured(jar, CELERITAS, true, null, MIXIN_CONFIG, PLUGIN, RENDERER, MIXIN_PLUGIN, SRP_REGISTRY, GPU);
        writeConfigured(new File(game, "mods/1.12.2/incomplete.jar"), CELERITAS, true, null,
            MIXIN_CONFIG, PLUGIN, MIXIN_PLUGIN, SRP_REGISTRY, GPU, GPU_MIXIN);
        writeConfigured(new File(game, "mods/wrong-coremod.jar"), "unrelated.Plugin", true, null,
            MIXIN_CONFIG, PLUGIN, RENDERER, MIXIN_PLUGIN, SRP_REGISTRY, GPU, GPU_MIXIN);
        assertExternalPolicy(game, true);
        // Neither a mismatched mixin nor a missing registry counts, even with Voxtavium branding.
        writeConfigured(jar, CELERITAS, true, null, MIXIN_CONFIG, PLUGIN, RENDERER, MIXIN_PLUGIN,
            SRP_REGISTRY, GPU, SHADER_MIXIN);
        assertFalse(ExternalTerrainRendererDiscovery.scan(game).hasSrpModelBatching());
        writeConfigured(jar, CELERITAS, true, null, MIXIN_CONFIG, PLUGIN, RENDERER, MIXIN_PLUGIN, GPU, GPU_MIXIN);
        assertFalse(ExternalTerrainRendererDiscovery.scan(game).hasSrpModelBatching());

        // A functioning model path wins independently of optional display metadata or a second renderer.
        writeFamily(new File(game, "mods/1.12.2/other.jar"), CELERITAS, false, "Celeritas", PLUGIN, RENDERER);
        writeConfigured(jar, CELERITAS, false, null, MIXIN_CONFIG, PLUGIN, RENDERER, MIXIN_PLUGIN,
            SRP_REGISTRY, SHADER, SHADER_MIXIN);
        assertExternalPolicy(game, true, true);
        writeConfigured(jar, CELERITAS, false, "Celeritas", MIXIN_CONFIG, PLUGIN, RENDERER, MIXIN_PLUGIN,
            SRP_REGISTRY, GPU, GPU_MIXIN);
        assertExternalPolicy(game, true, true);
        Files.move(jar.toPath(), new File(jar.getParent(), "renamed.jar.disabled").toPath());
        assertExternalPolicy(game, true);
    }

    @Test public void missingOrMalformedMixinConfigurationKeepsTerrainButNotModelOwnership() throws Exception {
        File game = temporary.newFolder();
        File jar = new File(game, "mods/renamed.jar");
        writeConfigured(jar, CELERITAS, true, null, MIXIN_CONFIG, PLUGIN, RENDERER, SRP_REGISTRY, GPU, GPU_MIXIN);
        assertFalse(ExternalTerrainRendererDiscovery.scan(game).hasSrpModelBatching());
        for (String json : new String[]{null, "{", MIXIN_CONFIG + "invalid",
            MIXIN_CONFIG.replace("CeleritasVintageMixinPlugin", "OtherPlugin"),
            MIXIN_CONFIG.replace("mixin\"", "mixin.disabled\""), "{\"unrelated\":" + MIXIN_CONFIG + "}"}) {
            writeConfigured(jar, CELERITAS, true, null, json, PLUGIN, RENDERER, MIXIN_PLUGIN,
                SRP_REGISTRY, GPU, GPU_MIXIN);
            ExternalTerrainRendererDiscovery scan = ExternalTerrainRendererDiscovery.scan(game);
            assertTrue(scan.hasCeleritas());
            assertFalse(json, scan.hasSrpModelBatching());
        }
    }

    @Test public void celeritasPreservesOptOutAfterRestart() throws Exception {
        File game = temporary.newFolder();
        File config = new File(game, "config/ice-optimizer.cfg");
        assertTrue(config.getParentFile().mkdir());
        byte[] settings = "general {\nsettings {\nB:nativeTerrainRenderer=false\nB:modernRenderer=false\n}\n}\n"
            .getBytes(StandardCharsets.UTF_8);
        Files.write(config.toPath(), settings);
        OptimizerConfig.settings.nativeTerrainRenderer = false;
        OptimizerConfig.settings.modernRenderer = false;
        OptimizerConfig.settings.rusticLatticeStateCache = false;
        File jar = new File(game, "mods/alternate.jar");
        writeFamily(jar, CELERITAS, false, "Celeritas", PLUGIN, RENDERER);
        assertDiscovery(game, "Celeritas");
        assertTrue(bootstrap(game).usesExternalTerrainRenderer());
        assertFalse(ClientOptimizerConfig.capture().enabled(OptimizationModule.RUSTIC_LATTICE_STATE));
        Files.move(jar.toPath(), new File(game, "mods/alternate.jar.disabled").toPath());
        ClientOptimizerConfig restored = bootstrap(game);
        assertFalse(restored.usesExternalTerrainRenderer());
        assertFalse(restored.usesNativeTerrainRenderer());
        assertFalse(restored.enabled(OptimizationModule.MODERN_TERRAIN_BACKEND));
        assertFalse(restored.enabled(OptimizationModule.RUSTIC_LATTICE_STATE));
        assertAdapter(DISPATCHER, "native-terrain-vbo-selection", false);
        assertAdapter(DISPATCHER, "modern-terrain-upload-context", false);
        assertArrayEquals(settings, Files.readAllBytes(config.toPath()));
    }

    @Test public void metadataAndSplitEvidenceDoNotClaimTerrain() throws Exception {
        File game = temporary.newFolder();
        writeFamily(new File(game, "mods/voxtavium.jar"), CELERITAS, true, "Voxtavium", PLUGIN);
        writeFamily(new File(game, "mods/1.12.2/celeritas.jar"), CELERITAS, false, "Celeritas", RENDERER);
        writeFamily(new File(game, "mods/Thallium.jar"), "example.Bootstrap", true, "Voxtavium", PLUGIN, RENDERER);
        writeFamily(new File(game, "mods/disabled.jar.disabled"), CELERITAS, true, "Voxtavium", PLUGIN, RENDERER);
        writeFamily(new File(game, "mods/1.16.5/other.jar"), CELERITAS, true, null, PLUGIN, RENDERER);
        Files.write(new File(game, "mods/broken.jar").toPath(), new byte[]{1,2,3});
        assertFalse(ExternalTerrainRendererDiscovery.present(game));
        assertTrue(bootstrap(game).usesNativeTerrainRenderer());
        // An unreadable neighbour and missing branding must not hide a valid renderer.
        writeFamily(new File(game, "mods/actual.jar"), CELERITAS, false, null, PLUGIN, RENDERER);
        assertDiscovery(game, "Celeritas");
        assertExternalPolicy(game, true);
    }

    @Test public void multipleRenderersAreReportedIndividuallyAndApplyTheStricterPolicy() throws Exception {
        File game = temporary.newFolder();
        write(new File(game, "mods/first.jar"), true, true);
        writeFamily(new File(game, "mods/second.jar"), CELERITAS, false, "Voxtavium", PLUGIN, RENDERER);
        writeFamily(new File(game, "mods/1.12.2/third.jar"), CELERITAS, false, "Voxtavium", PLUGIN, RENDERER);
        ExternalTerrainRendererDiscovery scan = ExternalTerrainRendererDiscovery.scan(game);
        assertEquals(3, scan.size());
        for (String label : new String[]{"Nothirium", "Voxtavium", "first.jar", "second.jar", "third.jar"})
            assertTrue(scan.toString(), scan.toString().contains(label));
        assertExternalPolicy(game, true);
    }

    @Test public void realVoxtaviumArchive() throws Exception {
        assertRealArchive("voxtavium", "Voxtavium", true);
    }

    @Test public void realCeleritasArchive() throws Exception {
        assertRealArchive("celeritas", "Celeritas", false);
    }

    @Test public void thalliumSaveMixinsMustBeInOneActiveCoremodAndDoNotOwnTerrain() throws Exception {
        File game = temporary.newFolder();
        File jar = new File(game, "mods/1.12.2/renamed.jar");
        String anvil = SAVE_MIXINS + "AnvilChunkLoaderMixin.class";
        String server = SAVE_MIXINS + "MinecraftServerMixin.class";
        writeFamily(new File(game, "mods/ThalliumFixes.jar"), THALLIUM, false, null, THALLIUM_PLUGIN, SAVE_JSON, server);
        writeFamily(jar, THALLIUM, false, null, THALLIUM_PLUGIN, SAVE_JSON, anvil);
        assertSavePolicy(game, false);
        writeFamily(jar, THALLIUM, false, null, THALLIUM_PLUGIN, anvil, server);
        assertSavePolicy(game, false);
        writeFamily(jar, "example.UnrelatedPlugin", false, null, THALLIUM_PLUGIN, SAVE_JSON, anvil, server);
        assertSavePolicy(game, false);
        writeFamily(jar, THALLIUM, false, null, THALLIUM_PLUGIN, SAVE_JSON, anvil, server);
        assertSavePolicy(game, true);
        Files.move(jar.toPath(), new File(jar.getParentFile(), "renamed.jar.disabled").toPath());
        assertSavePolicy(game, false);
    }

    @Test public void realThalliumFixesArchive() throws Exception {
        String configured = System.getProperty("ice.thalliumfixes.jar", "").trim();
        Assume.assumeTrue("run with -PthalliumFixesJar=<jar>", !configured.isEmpty());
        File game = temporary.newFolder();
        File jar = new File(game, "mods/renamed.jar");
        assertTrue(jar.getParentFile().mkdirs());
        Files.copy(new File(configured).toPath(), jar.toPath());
        assertSavePolicy(game, true);
    }

    private static void assertSavePolicy(File game, boolean externalSaves) {
        ClientOptimizerConfig client = bootstrap(game);
        assertFalse(client.usesExternalTerrainRenderer());
        assertTrue(client.usesNativeTerrainRenderer());
        assertEquals(!externalSaves, client.enabled(OptimizationModule.VANILLA_AUTOSAVE_SLICES));
        assertEquals(!externalSaves, client.enabled(OptimizationModule.VANILLA_CHUNK_COMPRESSION));
        assertTrue(OptimizerConfig.settings.vanillaAutosaveSlices);
        assertTrue(OptimizerConfig.settings.vanillaChunkCompression);
        assertAdapter("net.minecraft.server.MinecraftServer", "minecraft-autosave-slices", !externalSaves);
        assertAdapter("net.minecraft.world.WorldServer", "minecraft-autosave-slices", !externalSaves);
        assertAdapter("net.minecraft.world.gen.ChunkProviderServer", "minecraft-autosave-slices", true);
        assertAdapter("net.minecraft.world.chunk.storage.RegionFile", "minecraft-region-compressed-write", true);
        assertAdapter("net.minecraft.world.WorldServer", "minecraft-pending-tick-index", true);
        assertAdapter("net.minecraft.world.chunk.storage.AnvilChunkLoader", "minecraft-chunk-compression-pipeline", true);
    }

    private void assertRealArchive(String key, String brand, boolean srpBatching) throws Exception {
        String configured = System.getProperty("ice." + key + ".jar", "").trim();
        Assume.assumeTrue("run with -P" + key + "Jar=<jar>", !configured.isEmpty());
        File game = temporary.newFolder();
        File jar = new File(game, "mods/renamed.jar");
        assertTrue(jar.getParentFile().mkdirs());
        Files.copy(new File(configured).toPath(), jar.toPath());
        assertDiscovery(game, brand);
        assertExternalPolicy(game, true, srpBatching);
    }

    private static void assertDiscovery(File game, String brand) {
        ExternalTerrainRendererDiscovery scan = ExternalTerrainRendererDiscovery.scan(game);
        assertEquals(1, scan.size());
        assertTrue(scan.hasCeleritas());
        assertTrue(scan.toString(), scan.toString().contains(brand));
    }

    private static ClientOptimizerConfig bootstrap(File game) {
        OptimizerBootstrapPolicy.initialize(Collections.<String,Object>singletonMap("mcLocation", game));
        return ClientOptimizerConfig.capture();
    }

    private static ClientOptimizerConfig assertExternalPolicy(File game, boolean celeritas) {
        return assertExternalPolicy(game, celeritas, false);
    }

    private static ClientOptimizerConfig assertExternalPolicy(File game, boolean celeritas, boolean srpBatching) {
        assertEquals(srpBatching, ExternalTerrainRendererDiscovery.scan(game).hasSrpModelBatching());
        OptimizerBootstrapPolicy.initialize(null);
        ClientOptimizerConfig before = ClientOptimizerConfig.capture();
        ServerOptimizerConfig serverBefore = ServerOptimizerConfig.capture();
        ClientOptimizerConfig external = bootstrap(game);
        assertTrue(EarlyRendererOwnership.hasExternalTerrainRenderer());
        assertEquals(celeritas, EarlyRendererOwnership.hasCeleritas());
        assertTrue(external.usesExternalTerrainRenderer());
        assertFalse(external.usesNativeTerrainRenderer());
        assertTrue(OptimizerConfig.settings.modernRenderer);
        assertTrue(OptimizerConfig.settings.nativeTerrainRenderer);
        assertTrue(OptimizerConfig.settings.lycanitesObjRender);
        assertTrue(OptimizerConfig.settings.srpStaticMesh);
        ServerOptimizerConfig serverAfter = ServerOptimizerConfig.capture();
        for (OptimizationModule module : OptimizationModule.values()) {
            boolean blocked = module.isRuntimeManagedRenderer()
                || (celeritas && (CHUNK_MODULES.contains(module) || module == OptimizationModule.LYCANITES_OBJ_RENDER))
                || (srpBatching && module == OptimizationModule.SRP_STATIC_MESH);
            assertEquals(module.getId(), !blocked && before.enabled(module), external.enabled(module));
            assertEquals(module.getId(), serverBefore.enabled(module), serverAfter.enabled(module));
        }
        assertAdapter("rustic.common.blocks.BlockLattice", "rustic-lattice-cache", true);
        assertAdapter("com.pg85.otg.generator.biome.layers.LayerBiomeInBiome", "otg-isle-index", true);
        assertAdapter("net.minecraft.world.WorldServer", "minecraft-pending-tick-index", true);
        assertAdapter("net.minecraft.world.chunk.storage.AnvilChunkLoader", "minecraft-chunk-compression-pipeline", true);
        assertAdapter("srpmixins.handlers.WorldMobCapHandler", "srpmixins-mob-cap", true);
        assertAdapter(DISPATCHER, "native-terrain-vbo-selection", false);
        assertAdapter(DISPATCHER, "modern-terrain-upload-context", false);
        assertAdapter("net.minecraft.client.renderer.RenderGlobal", "modern-visibility-render-global", false);
        assertChunkAdapters(!celeritas);
        assertModelAdapters(celeritas, srpBatching);
        String gl = GlStateTrackingAdapter.GL_STATE_MANAGER.replace('/', '.');
        assertAdapter(gl, "modern-gl-state-manager", false);
        byte[] original = GlStateTrackingAdapterTest.syntheticManager(GlStateTrackingAdapter.GL_STATE_MANAGER);
        IceOptimizerTransformer transformer = new IceOptimizerTransformer();
        assertSame(original, transformer.transform(gl, gl, original));
        if (celeritas) {
            byte[] dispatcher = VanillaChunkRenderAdapterTest.syntheticDispatcher(false, 0);
            assertSame(dispatcher, transformer.transform(DISPATCHER, DISPATCHER, dispatcher));
        }
        return external;
    }

    private static void assertModelAdapters(boolean celeritas, boolean srpBatching) {
        assertAdapter("com.dhanantry.scapeandrunparasites.client.model.entity.inborn.ModelMudo",
            "srp-model-static-branches", !srpBatching);
        assertAdapter("com.dhanantry.scapeandrunparasites.client.model.entity.derived.ModelHeblu",
            "srp-heblu-pose-local", true);
        assertAdapter("com.lycanitesmobs.client.obj.TessellatorModel", "lycanites-obj-display-list", !celeritas);
        assertAdapter("com.lycanitesmobs.client.obj.VBOModel", "lycanites-obj-display-list", !celeritas);
        assertAdapter("net.minecraft.client.renderer.texture.TextureUtil", "vanilla-texture-parameters", !celeritas);
        assertAdapter("pl.asie.foamfix.client.FastTextureAtlasSprite", "foamfix-pbo-upload", true);
    }

    private static void assertChunkAdapters(boolean install) {
        assertAdapter(DISPATCHER, "vanilla-chunk-dispatch-policy", install);
        assertAdapter(DISPATCHER, "vanilla-chunk-vbo-dispatch", install);
        assertAdapter("net.minecraft.client.renderer.BufferBuilder", "vanilla-chunk-primitive-sort", install);
        assertAdapter("net.minecraft.client.renderer.vertex.VertexBuffer", "vanilla-chunk-vbo-access", install);
    }

    private static void assertAdapter(String name, String adapter, boolean install) {
        for (TargetSpec target : OptimizerTargetCatalog.findAll(name)) {
            if (!adapter.equals(target.adapterId)) continue;
            assertEquals(adapter, install, OptimizerBootstrapPolicy.shouldInstall(target));
            return;
        }
        fail("Missing adapter " + adapter + " for " + name);
    }

    private static void writeFamily(File file, String plugin, boolean revision, String name, String... entries)
        throws Exception {
        writeConfigured(file, plugin, revision, name, null, entries);
    }

    private static void writeConfigured(File file, String plugin, boolean revision, String name,
                                        String mixins, String... entries) throws Exception {
        file.getParentFile().mkdirs();
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
        manifest.getMainAttributes().putValue("FMLCorePlugin", plugin);
        if (revision) manifest.getMainAttributes().putValue("Voxtavium-Git-Revision", "abcd1234");
        try (JarOutputStream out = new JarOutputStream(new FileOutputStream(file), manifest)) {
            if (mixins != null) {
                out.putNextEntry(new JarEntry("mixins.celeritas.json"));
                out.write(mixins.getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
            if (name != null) {
                out.putNextEntry(new JarEntry("mcmod.info"));
                out.write(("[{\"modid\":\"celeritas\",\"name\":\"" + name + "\"}]").getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
            for (String path : entries) {
                out.putNextEntry(new JarEntry(path));
                if (SAVE_JSON.equals(path)) {
                    out.write(("{\"package\":\"me.landon9999.thalliumfixes.mixin.server.save\","
                        + "\"mixins\":[\"AnvilChunkLoaderMixin\",\"MinecraftServerMixin\"]}").getBytes(StandardCharsets.UTF_8));
                } else {
                    // Java 21 class header only. Discovery must not parse or load foreign classes.
                    out.write(new byte[]{(byte)0xca, (byte)0xfe, (byte)0xba, (byte)0xbe, 0, 0, 0, 65});
                }
                out.closeEntry();
            }
        }
    }

    private static void write(File file, boolean manifestMatches, boolean classesPresent) throws Exception {
        file.getParentFile().mkdirs();
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
        manifest.getMainAttributes().putValue("FMLCorePlugin", manifestMatches
            ? "meldexun.nothirium.mc.asm.NothiriumPlugin" : "example.UnrelatedPlugin");
        try (JarOutputStream out = new JarOutputStream(new FileOutputStream(file), manifest)) {
            if (classesPresent) for (String path : new String[]{
                "meldexun/nothirium/mc/asm/NothiriumPlugin.class",
                "meldexun/nothirium/mc/renderer/ChunkRenderManager.class"}) {
                out.putNextEntry(new JarEntry(path)); out.write(0); out.closeEntry();
            }
        }
    }
}
