package dev.rlcraft.ice.hooks;

import static org.junit.Assert.*;
import dev.rlcraft.ice.early.EarlyRendererOwnership;
import dev.rlcraft.ice.optimizer.ClientOptimizerConfig;
import dev.rlcraft.ice.optimizer.OptimizationModule;
import dev.rlcraft.ice.optimizer.ServerOptimizerConfig;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Properties;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class StartupPatchSwitchTest {
    @Rule public TemporaryFolder home = new TemporaryFolder();

    @After public void reset() { OptimizerBootstrapPolicy.initialize(null); }

    private void start(String flags) throws Exception {
        File file = new File(home.getRoot(), "config/ice-optimizer.cfg");
        Files.createDirectories(file.getParentFile().toPath());
        String cfg = "\uFEFFgeneral {\n settings {\n" + flags + "\n }\n}\n";
        Files.write(file.toPath(), cfg.getBytes(StandardCharsets.UTF_8));
        OptimizerBootstrapPolicy.initialize(Collections.<String, Object>singletonMap("mcLocation", home.getRoot()));
    }

    private boolean installs(String name, String adapter) {
        for (TargetSpec target : OptimizerTargetCatalog.findAll(name))
            if (target.adapterId.equals(adapter)) return OptimizerBootstrapPolicy.shouldInstall(target);
        throw new AssertionError(adapter);
    }

    @Test public void srpGroupAppliesToVanillaClassesAndRuntimeWithoutDroppingOtherOptimizations() throws Exception {
        start("B:srpPatches=false\nB:srpLightSearch=true");
        for (OptimizationModule module : OptimizationModule.values()) {
            if (module.getId().startsWith("srp-")) {
                assertFalse(module.getId(), OptimizerBootstrapPolicy.allows(module.getId()));
                assertFalse(ClientOptimizerConfig.capture().enabled(module));
                assertFalse(ServerOptimizerConfig.capture().enabled(module));
            }
        }
        String section = "net.minecraft.world.chunk.BlockStateContainer";
        assertFalse(installs(section, "srp-light-candidate-index"));
        assertTrue(installs(section, "minecraft-section-nbt-palette"));
        assertFalse(installs("net.minecraft.block.Block", "srp-light-candidate-index"));
        assertFalse(installs("net.minecraft.util.ClassInheritanceMultiMap", "srp-architect-bucket"));
        start("B:srpPatches=true\nB:srpLightSearch=false");
        assertFalse(installs(section, "srp-light-candidate-index"));
        assertTrue(installs("net.minecraft.util.ClassInheritanceMultiMap", "srp-architect-bucket"));
        start("");
        assertTrue(installs(section, "srp-light-candidate-index"));
    }

    @Test public void aDisabledGoalNeverEntersTheAdapterEvenWithOtherMalformedKeys() throws Exception {
        start("B:srpLightSearch=false\nB:srpMobCap=true\nB:srpMobCap=false\nB:srpSpawnFilter=?");
        String name = "com.dhanantry.scapeandrunparasites.entity.ai.EntityAIBlockLight";
        assertFalse(installs(name, "srp-light-search"));
        byte[] original = { 1, 2, 3 };
        assertSame(original, new IceOptimizerTransformer().transform(name, name, original));
        assertTrue(OptimizerBootstrapPolicy.allows("srp-target-search"));
    }

    @Test public void masterOffSkipsTheWholeCatalogIncludingSharedAndSpecialCases() throws Exception {
        start("B:enabled=false\nB:srpPatches=true\nB:nativeTerrainRenderer=true");
        Properties p = new Properties();
        try (java.io.InputStream input = getClass().getResourceAsStream("/optimizer-targets.properties")) {
            p.load(input);
        }
        IceOptimizerTransformer transformer = new IceOptimizerTransformer();
        byte[] original = { 1, 2, 3 };
        for (int i = 0; i < Integer.parseInt(p.getProperty("target.count")); i++) {
            String cls = p.getProperty("target." + i + ".class");
            assertFalse(cls, installs(cls, p.getProperty("target." + i + ".adapter")));
            assertSame(cls, original, transformer.transform(cls, cls, original));
        }
        assertFalse(OptimizerBootstrapPolicy.allows("srp-infestation-cache"));
        assertFalse(OptimizerBootstrapPolicy.allows("vanilla-chunk-compression"));
    }

    @Test public void nativeTerrainCannotStartWithMissingAccessors() throws Exception {
        for (String key : new String[] {"vanillaChunkVboUpload", "modernVisibilityHzb", "modernTerrainBackend", "vanillaPatches"}) {
            start("B:nativeTerrainRenderer=true\nB:" + key + "=false");
            assertFalse(key, EarlyRendererOwnership.hasNativeTerrainRenderer());
            assertFalse(key, ClientOptimizerConfig.capture().enabled(OptimizationModule.MODERN_TERRAIN_BACKEND));
            assertFalse(key, installs("net.minecraft.client.renderer.OpenGlHelper", "native-terrain-vbo-selection"));
        }
    }
}
