package dev.rlcraft.ice.optimizer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import dev.rlcraft.ice.early.EarlyRendererOwnership;
import org.junit.Test;

public final class OptimizerSideSelectionTest {
    @Test
    public void removingExternalBatchingRestoresOnlyUserEnabledOptions() {
        OptimizerConfig.Settings original = OptimizerConfig.settings;
        boolean external = EarlyRendererOwnership.hasExternalTerrainRenderer();
        boolean nativeOwner = EarlyRendererOwnership.hasNativeTerrainRenderer();
        boolean celeritas = EarlyRendererOwnership.hasCeleritas();
        boolean batching = EarlyRendererOwnership.hasSrpModelBatching();
        try {
            OptimizerConfig.settings = new OptimizerConfig.Settings();
            OptimizerConfig.settings.lycanitesObjRender = false;
            OptimizerConfig.settings.srpPoseCache = false;
            OptimizerConfig.settings.foamFixTextureUpload = false;
            EarlyRendererOwnership.initializeExternal(true, true);
            ClientOptimizerConfig batched = ClientOptimizerConfig.capture();
            assertFalse(batched.enabled(OptimizationModule.SRP_STATIC_MESH));
            assertTrue(OptimizerConfig.settings.srpStaticMesh);

            EarlyRendererOwnership.initializeExternal(false); // Nothirium only.
            assertFalse(EarlyRendererOwnership.hasSrpModelBatching());
            ClientOptimizerConfig nothirium = ClientOptimizerConfig.capture();
            assertTrue(nothirium.enabled(OptimizationModule.SRP_STATIC_MESH));
            assertTrue(nothirium.enabled(OptimizationModule.NOTHIRIUM_FOG_COMPATIBILITY));
            assertFalse(nothirium.enabled(OptimizationModule.LYCANITES_OBJ_RENDER));
            assertFalse(nothirium.enabled(OptimizationModule.SRP_POSE_CACHE));
            assertFalse(nothirium.enabled(OptimizationModule.FOAMFIX_TEXTURE_UPLOAD));
            assertFalse(batched.enabled(OptimizationModule.SRP_STATIC_MESH));

            OptimizerConfig.settings.srpStaticMesh = false;
            EarlyRendererOwnership.initializeExternal(true, true);
            assertFalse(ClientOptimizerConfig.capture().enabled(OptimizationModule.SRP_STATIC_MESH));
            EarlyRendererOwnership.initialize(false, true);
            assertFalse(EarlyRendererOwnership.hasSrpModelBatching());
            assertFalse(ClientOptimizerConfig.capture().enabled(OptimizationModule.SRP_STATIC_MESH));
            assertTrue(nothirium.enabled(OptimizationModule.SRP_STATIC_MESH));
        } finally {
            OptimizerConfig.settings = original;
            if (external) EarlyRendererOwnership.initializeExternal(celeritas, batching);
            else EarlyRendererOwnership.initialize(false, nativeOwner);
        }
    }

    @Test
    public void legacyTrueOptionsCannotReactivateRemovedSlimIntegrations() {
        OptimizerConfig.Settings settings = new OptimizerConfig.Settings();
        settings.trinketsStateNbt = true;
        settings.trinketsSyncDelta = true;
        for (OptimizerRuntimeSide side : OptimizerRuntimeSide.values()) {
            java.util.EnumSet<OptimizationModule> modules = OptimizerModuleSelection.capture(settings, side);
            assertFalse(modules.contains(OptimizationModule.TRINKETS_STATE_NBT));
            assertFalse(modules.contains(OptimizationModule.TRINKETS_SYNC_DELTA));
            assertTrue(modules.contains(OptimizationModule.VANILLA_EQUIPMENT_NBT));
            assertTrue(modules.contains(OptimizationModule.CAPABILITY_STATE_NBT));
        }
    }

    @Test
    public void dedicatedServerEnablesOnlyReviewedCommonHotPaths() {
        ServerOptimizerConfig server = ServerOptimizerConfig.capture();
        assertTrue(server.enabled(OptimizationModule.CORE_RUNTIME));
        assertTrue(server.enabled(OptimizationModule.SRP_PATH_NODE_CACHE));
        assertTrue(server.enabled(OptimizationModule.SRP_TARGET_SEARCH));
        assertTrue(server.enabled(OptimizationModule.VANILLA_SAVE_TICK_INDEX));
        assertTrue(server.enabled(OptimizationModule.RUSTIC_LATTICE_STATE));
        assertTrue(server.enabled(OptimizationModule.LYCANITES_PATH_NODE_CACHE));
        assertTrue(server.enabled(OptimizationModule.LYCANITES_REGISTRY_LOOKUP));
        assertTrue(server.enabled(OptimizationModule.LYCANITES_SPAWN_SCAN));
        assertTrue(server.enabled(OptimizationModule.LYCANITES_BLOCK_MEMBERSHIP));
        assertTrue(server.enabled(OptimizationModule.SRP_SPAWN_FILTER));
        assertTrue(server.enabled(OptimizationModule.LYCANITES_EFFECT_CACHE));
        assertTrue(server.enabled(OptimizationModule.ICEANDFIRE_PARTICLE_SCRATCH));
        assertTrue(server.enabled(OptimizationModule.ICEANDFIRE_PATH_NODE_CACHE));
        assertTrue(server.enabled(OptimizationModule.OTG_BO4_IO));
        assertTrue(server.enabled(OptimizationModule.OTG_CONFIG_PARSER));
        assertTrue(server.enabled(OptimizationModule.OTG_BO4_LAYOUT));
        assertTrue(server.enabled(OptimizationModule.OTG_SYNC_FILE_CACHE));
        assertTrue(server.enabled(OptimizationModule.BETTER_CAVES_NOISE));
        assertTrue(server.enabled(OptimizationModule.QUALITY_TOOLS_ATTRIBUTES));
        assertTrue(server.enabled(OptimizationModule.QUARK_ITEM_SYNC));
        assertTrue(server.enabled(OptimizationModule.VANILLA_CHUNK_COMPRESSION));

        assertFalse(server.enabled(OptimizationModule.SRP_STATIC_MESH));
        assertFalse(server.enabled(OptimizationModule.VANILLA_CHUNK_DISPATCH));
        assertFalse(server.enabled(OptimizationModule.VANILLA_CHUNK_SORT));
        assertFalse(server.enabled(OptimizationModule.VANILLA_CHUNK_VBO_UPLOAD));
        assertFalse(server.enabled(OptimizationModule.OPTIFINE_DYNAMIC_LIGHTS));
        assertFalse(server.enabled(OptimizationModule.LYCANITES_OBJ_RENDER));
        assertFalse(server.enabled(OptimizationModule.MOBENDS_MODEL_RENDER));
        assertFalse(server.enabled(OptimizationModule.FOAMFIX_TEXTURE_UPLOAD));
        assertFalse(server.enabled(OptimizationModule.XAERO_GPU_FENCE));
        assertFalse(server.enabled(OptimizationModule.RENDERLIB_VISIBILITY));
        assertFalse(server.enabled(OptimizationModule.ORELIB_GL_STATE));
        assertFalse(server.enabled(OptimizationModule.CHUNK_MESH_AO));
        assertFalse(server.enabled(OptimizationModule.CHUNK_MESH_DYNAMIC_TREES));
        assertFalse(server.enabled(OptimizationModule.BETTER_FOLIAGE_OPTIFINE_COLORS));
        assertFalse(server.enabled(OptimizationModule.SKULL_PROFILE_ASYNC));
        assertFalse(server.enabled(OptimizationModule.KONKRETE_LOCALE_LOOKUP));
        assertFalse(server.enabled(OptimizationModule.FORGE_BLOCKSTATE_DIRECT_CALLS));
        assertFalse(server.enabled(OptimizationModule.RENDER_SUBMISSION));
    }

    @Test
    public void clientKeepsClientAndIntegratedServerOptimizations() {
        ClientOptimizerConfig client = ClientOptimizerConfig.capture();
        assertTrue(client.enabled(OptimizationModule.SRP_STATIC_MESH));
        assertTrue(client.enabled(OptimizationModule.SRP_PATH_NODE_CACHE));
        assertTrue(client.enabled(OptimizationModule.VANILLA_CHUNK_DISPATCH));
        assertTrue(client.enabled(OptimizationModule.VANILLA_CHUNK_SORT));
        assertTrue(client.enabled(OptimizationModule.VANILLA_CHUNK_VBO_UPLOAD));
        assertTrue(client.enabled(OptimizationModule.OPTIFINE_DYNAMIC_LIGHTS));
        assertTrue(client.enabled(OptimizationModule.RUSTIC_LATTICE_STATE));
        assertTrue(client.enabled(OptimizationModule.VANILLA_SAVE_TICK_INDEX));
        assertTrue(client.enabled(OptimizationModule.LYCANITES_SPAWN_SCAN));
        assertTrue(client.enabled(OptimizationModule.LYCANITES_BLOCK_MEMBERSHIP));
        assertTrue(client.enabled(OptimizationModule.SRP_SPAWN_FILTER));
        assertTrue(client.enabled(OptimizationModule.LYCANITES_OBJ_RENDER));
        assertTrue(client.enabled(OptimizationModule.ICEANDFIRE_PATH_NODE_CACHE));
        assertTrue(client.enabled(OptimizationModule.OTG_BO4_LAYOUT));
        assertTrue(client.enabled(OptimizationModule.OTG_SYNC_FILE_CACHE));
        assertTrue(client.enabled(OptimizationModule.BETTER_CAVES_NOISE));
        assertTrue(client.enabled(OptimizationModule.BETTER_FOLIAGE_OPTIFINE_COLORS));
        assertTrue(client.enabled(OptimizationModule.QUALITY_TOOLS_ATTRIBUTES));
        assertTrue(client.enabled(OptimizationModule.QUARK_ITEM_SYNC));
        assertFalse(client.enabled(OptimizationModule.SKULL_PROFILE_ASYNC));
        assertTrue(client.enabled(OptimizationModule.KONKRETE_LOCALE_LOOKUP));
        assertTrue(client.enabled(OptimizationModule.VANILLA_CHUNK_COMPRESSION));
        assertTrue(client.enabled(OptimizationModule.FORGE_BLOCKSTATE_DIRECT_CALLS));
        assertTrue(client.enabled(OptimizationModule.RENDER_SUBMISSION));
    }
}
