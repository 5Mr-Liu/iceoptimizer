package dev.rlcraft.ice.early;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * One list of prerequisites for the launch transformer and the Forge runtime.
 * The core plugin must be able to use it without loading Forge config or any game classes.
 */
public final class PatchSwitches {
    private static final Map<String, String[]> OPTIONS = new HashMap<String, String[]>();
    static {
        option("betterfoliage-optifine-colors", "betterFoliageOptifineColors", "betterFoliagePatches", "optifinePatches");
        option("chunk-mesh-ao", "betterFoliageAoScratch", "betterFoliagePatches");
        option("fbp-cube-submission", "fbpCubeSubmission", "fbpPatches");
        option("fbp-particle-adapter", "modernParticleBackend", "fbpPatches");
        option("iceandfire-particle-scratch", "iceAndFireParticleScratch", "iceAndFirePatches");
        option("iceandfire-path-node-cache", "iceAndFirePathNodeCache", "iceAndFirePatches");
        option("iceandfire-pose-lookup", "iceAndFirePoseLookup", "iceAndFirePatches");
        option("lycanites-block-membership", "lycanitesBlockMembership", "lycanitesPatches");
        option("lycanites-effect-cache", "lycanitesEffectCache", "lycanitesPatches");
        option("lycanites-equipment-read", "lycanitesEquipmentRead", "lycanitesPatches");
        option("lycanites-model-animation", "lycanitesModelAnimation", "lycanitesPatches");
        option("lycanites-obj-render", "lycanitesObjRender", "lycanitesPatches");
        option("lycanites-path-node-cache", "lycanitesPathNodeCache", "lycanitesPatches");
        option("lycanites-registry-lookup", "lycanitesRegistryLookup", "lycanitesPatches");
        option("lycanites-spawn-scan", "lycanitesSpawnScan", "lycanitesPatches");
        option("mobends-entity-animation", "moBendsEntityAnimation", "moBendsPatches");
        option("mobends-model-render", "moBendsModelRender", "moBendsPatches");
        option("mobends-quaternion-cache", "moBendsQuaternionCache", "moBendsPatches");
        option("forge-blockstate-direct-calls", "forgeBlockStateDirectCalls", "optifinePatches");
        option("optifine-dynamic-lights", "optifineDynamicLights", "optifinePatches");
        option("optifine-item-animations", "optifineItemAnimations", "optifinePatches");
        option("optifine-region-backend", "optifineRegionBackend", "optifinePatches");
        option("optifine-shader-activation", "optifineShaderBridge", "optifinePatches");
        option("optifine-shader-bridge", "optifineShaderBridge", "optifinePatches");
        option("optifine-shader-compile", "optifineShaderBridge", "optifinePatches");
        option("optifine-shader-image", "optifineShaderBridge", "optifinePatches");
        option("optifine-shader-state", "optifineShaderBridge", "optifinePatches");
        option("otg-biome-array-clear", "otgBiomeArrayClear", "otgPatches");
        option("otg-bo3-execution", "otgBo3Execution", "otgPatches");
        option("otg-bo4-io", "otgBo4WriteSuppression", "otgPatches");
        option("otg-bo4-layout", "otgBo4Layout", "otgPatches");
        option("otg-column-queries", "otgColumnQueries", "otgPatches");
        option("otg-config-parser", "otgConfigParser", "otgPatches");
        option("otg-isle-index", "otgIsleIndex", "otgPatches");
        option("otg-object-preparation", "otgObjectPreparation", "otgPatches");
        option("otg-sync-file-cache", "otgSynchronousFileCache", "otgPatches");
        option("recurrent-cleanup-nbt", "recurrentCleanupNbt", "recurrentPatches");
        option("recurrent-cloud-field", "recurrentCloudField", "recurrentPatches");
        option("recurrent-reflection", "recurrentReflection", "recurrentPatches");
        option("recurrent-value-workspace", "recurrentValueWorkspace", "recurrentPatches");
        option("srp-architect-query", "srpArchitectQuery", "srpPatches");
        option("srp-infestation-cache", "srpInfestationCache", "srpPatches");
        option("srp-light-search", "srpLightSearch", "srpPatches");
        option("srp-mob-cap", "srpMobCap", "srpPatches");
        option("srp-particle-collision", "srpParticleCollision", "srpPatches");
        option("srp-path-node-cache", "srpPathNodeCache", "srpPatches");
        option("srp-pose-cache", "srpPoseCache", "srpPatches");
        option("srp-spawn-filter", "srpSpawnFilter", "srpPatches");
        option("srp-static-mesh", "srpStaticMesh", "srpPatches");
        option("srp-target-search", "srpTargetSearch", "srpPatches");
        option("srp-weakness-rules", "srpWeaknessRules", "srpPatches");
        option("capability-state-nbt", "capabilityStateNbt", "vanillaPatches");
        option("entity-collision-boxes", "entityCollisionBoxes", "vanillaPatches");
        option("entity-nearest-query", "entityNearestQuery", "vanillaPatches");
        option("nbt-constant-keys", "nbtConstantKeys", "vanillaPatches");
        option("skull-profile-async", "skullProfileAsync", "allowIncompletePlayerSkullProfileLookup", "vanillaPatches");
        option("vanilla-autosave-slices", "vanillaAutosaveSlices", "vanillaPatches");
        option("vanilla-chunk-compression", "vanillaChunkCompression", "vanillaPatches");
        option("vanilla-chunk-dispatch", "vanillaChunkDispatch", "vanillaPatches");
        option("vanilla-chunk-sort", "vanillaChunkSort", "vanillaPatches");
        option("vanilla-chunk-vbo-upload", "vanillaChunkVboUpload", "vanillaPatches");
        option("vanilla-equipment-nbt", "vanillaEquipmentNbt", "vanillaPatches");
        option("vanilla-save-tick-index", "vanillaSaveTickIndex", "vanillaPatches");
        option("xaero-gpu-fence", "xaeroTextureUpload", "xaeroGpuFence", "xaeroPatches");
        option("xaero-texture-upload", "xaeroTextureUpload", "xaeroGpuFence", "xaeroPatches");
        option("better-caves-noise", "betterCavesNoisePipeline");
        option("chunk-mesh-dynamic-trees", "dynamicTreesConnectionMemo");
        option("fishing-biome-query", "fishingBiomeQuery");
        option("foamfix-texture-upload", "foamFixTextureUpload");
        option("framebuffer-reuse", "framebufferReuse");
        option("konkrete-locale-lookup", "konkreteLocaleLookup");
        option("legacy-gl-island", "legacyGlIsland");
        option("levelup-processor-snapshot", "levelupProcessorSnapshot");
        option("librarian-capability-query", "librarianCapabilityQuery");
        option("modern-entity-backend", "modernEntityBackend");
        option("modern-frame-coordinator", "modernFrameCoordinator");
        option("modern-hud-stream", "modernHudStream");
        option("modern-particle-backend", "modernParticleBackend");
        option("modern-terrain-backend", "modernTerrainBackend");
        option("modern-terrain-mdi", "modernTerrainBackend");
        option("modern-terrain-persistent-mapping", "modernTerrainBackend");
        option("modern-tesr-backend", "modernTesrBackend");
        option("modern-texture-persistent-ring", "modernTextureStream");
        option("modern-texture-stream", "modernTextureStream");
        option("modern-texture-visibility", "modernTextureStream");
        option("modern-visibility-grid", "modernVisibilityHzb");
        option("modern-visibility-hzb", "modernVisibilityHzb");
        option("nothirium-fog-compatibility", "nothiriumFogCompatibility");
        option("nuclearcraft-radiation-snapshot", "nuclearcraftRadiationSnapshot");
        option("orelib-gl-state", "oreLibGlState");
        option("phosphor-local-propagation", "phosphorLocalPropagation");
        option("potioncore-entity-nbt", "potionCoreNbt");
        option("qualitytools-attributes", "qualityToolsEntityAttributes");
        option("quark-item-sync", "quarkItemSync");
        option("render-validation", "renderValidation");
        option("renderlib-visibility", "renderLibVisibility");
        option("rustic-lattice-state", "rusticLatticeStateCache");
        option("sound-filters", "soundFilters");
    }

    private static void option(String module, String... keys) {
        if (OPTIONS.put(module, keys) != null) throw new IllegalStateException("Duplicate patch " + module);
    }

    private static volatile PatchSwitches startup;
    private final boolean enabled;
    private final Set<String> skipped = new HashSet<String>();

    public PatchSwitches(Map<String, Boolean> values) {
        enabled = !Boolean.FALSE.equals(values.get("enabled"));
        for (Map.Entry<String, String[]> option : OPTIONS.entrySet()) {
            for (String key : option.getValue()) {
                Boolean value = values.get(key);
                // Resolving incomplete profiles is opt-in, including on first launch.
                if (Boolean.FALSE.equals(value) || (value == null && "allowIncompletePlayerSkullProfileLookup".equals(key))) {
                    skipped.add(option.getKey());
                    break;
                }
            }
        }
    }

    public boolean allows(String module) {
        return enabled && !skipped.contains(module);
    }

    /** A runtime reload or F6 resume cannot restore bytecode omitted at launch. */
    public static void setStartup(PatchSwitches installed) {
        startup = installed;
    }

    public static boolean allowedAtStartup(String module) {
        PatchSwitches installed = startup;
        return installed == null || installed.allows(module);
    }

    static Map<String, String[]> options() {
        return Collections.unmodifiableMap(OPTIONS);
    }
}
