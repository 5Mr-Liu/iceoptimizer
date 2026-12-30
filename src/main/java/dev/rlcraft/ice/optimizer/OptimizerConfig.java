package dev.rlcraft.ice.optimizer;

import dev.rlcraft.ice.IceMod;
import net.minecraftforge.common.config.Config;

@Config(modid = IceMod.MOD_ID, name = "ice-optimizer")
public final class OptimizerConfig {
    @Config.Comment("RLCraft-specific client and dedicated-server optimization runtime. Every patch is independently fail-open.")
    public static Settings settings = new Settings();

    @Config.Comment("The optimizer has no normal HUD. This controls its compact F3-only status.")
    public static Display display = new Display();

    private OptimizerConfig() {
    }

    public static final class Display {
        @Config.Comment("Append compact optimizer, chunk-pipeline and queue status lines only while Minecraft's F3 debug screen is open.")
        public boolean showF3Summary = true;
    }

    public static final class Settings {
        @Config.Comment("Master switch for all ICE optimization patches. Restart the game or server after changing patch settings.")
        @Config.RequiresMcRestart
        public boolean enabled = true;

        @Config.Comment({
            "Legacy compatibility option retained so existing configuration files continue to load.",
            "Since 0.8.0 RLCraft/Dregora versions and whole-JAR hashes never block a patch;",
            "each adapter instead validates the target method signatures and instruction graph."
        })
        public boolean strictPackLock = false;

        @Config.Comment({
            "Allow optimizer development artifacts on disk: unknown transformed classes under ice-optimizer/discovery",
            "and the diagnostic component snapshot in ice-optimizer/components-observed.properties. Disabled by default.",
            "Because class discovery runs before normal Forge config loading, changing this value takes effect on the next launch."
        })
        public boolean developmentDiskOutput = false;

        @Config.Comment({
            "Dedicated optimizer worker count. Zero selects one fixed safe worker; it never infers a tier from CPU topology.",
            "A positive value is an explicit user override, clamped to 1..12."
        })
        @Config.RangeInt(min = 0, max = 12)
        public int workerThreads = 0;

        @Config.RangeInt(min = 64, max = 16384)
        public int workerQueueCapacity = 1024;

        @Config.RangeInt(min = 64, max = 16384)
        public int renderQueueCapacity = 2048;

        @Config.RangeInt(min = 100, max = 10000)
        public int renderDrainBudgetMicros = 1500;

        @Config.RangeInt(min = 16, max = 2048)
        public int heapCacheBudgetMiB = 256;

        @Config.Comment("Limit for ICE caches that reserve direct memory. Native terrain GPU pages use separate storage.")
        @Config.RangeInt(min = 16, max = 2048)
        public int directCacheBudgetMiB = 192;

        @Config.RangeInt(min = 16, max = 4096)
        public int gpuCacheBudgetMiB = 256;

        @Config.RangeInt(min = 1, max = 20)
        public int circuitBreakerFailures = 3;

        @Config.Comment("Disable to skip all SRP and SRPMixins patches at startup, including their hooks in Minecraft classes.")
        @Config.RequiresMcRestart
        public boolean srpPatches = true;

        @Config.Comment("Enable all selected Lycanites Mobs patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean lycanitesPatches = true;

        @Config.Comment("Enable all selected Open Terrain Generator patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean otgPatches = true;

        @Config.Comment("Enable all selected Mo Bends patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean moBendsPatches = true;

        @Config.Comment("Enable all selected Ice and Fire patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean iceAndFirePatches = true;

        @Config.Comment("Enable all selected Xaero patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean xaeroPatches = true;

        @Config.Comment("Enable all selected Better Foliage patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean betterFoliagePatches = true;

        @Config.Comment("Enable all selected Recurrent Complex patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean recurrentPatches = true;

        @Config.Comment("Enable all selected OptiFine compatibility patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean optifinePatches = true;

        @Config.Comment("Enable all selected Fancy Block Particles patches. Disable to skip installation at startup.")
        @Config.RequiresMcRestart
        public boolean fbpPatches = true;

        @Config.Comment("Disable to skip vanilla chunk, entity, NBT and save patches. Also disables ICE native terrain rendering.")
        @Config.RequiresMcRestart
        public boolean vanillaPatches = true;

        @Config.Comment("Keep other Nothirium features intact when disabling the ICE fog patch.")
        public boolean nothiriumFogCompatibility = true;
        public boolean optifineItemAnimations = true;
        @Config.Comment("Allow the experimental framebuffer hook only when also requested by the JVM flag.")
        public boolean framebufferReuse = true;

        public boolean srpStaticMesh = true;

        @Config.Comment("Cache vanilla SRP walk-node classifications only for the duration of one PathFinder call.")
        public boolean srpPathNodeCache = true;

        @Config.Comment("Select SRP's nearest non-player target in linear time instead of sorting the whole private list.")
        public boolean srpTargetSearch = true;

        @Config.Comment("Reuse identical Heblu cosine expressions within one pose calculation, preserving limb arithmetic.")
        public boolean srpPoseCache = true;
        public boolean srpParticleCollision = true;

        @Config.Comment({
            "Compile SRPMixins spawn wrappers into primitive arrays and memoize repeated pure checks within one call.",
            "Result order and all dynamic SRP state checks remain unchanged."
        })
        public boolean srpSpawnFilter = true;

        @Config.Comment("Count SRPMixins mob-cap categories in one entity traversal per handler invocation.")
        public boolean srpMobCap = true;

        @Config.Comment("Cache pure SRPMixins infestation name-rule results, including non-matches.")
        public boolean srpInfestationCache = true;

        @Config.Comment("Reuse scan coordinates and select the nearest SRP light source in one pass.")
        public boolean srpLightSearch = true;

        @Config.Comment("Compile SRP weakness rules while preserving duplicate rule order and individual float multiplications.")
        public boolean srpWeaknessRules = true;

        @Config.Comment("Allocate translated entity collision boxes only after an intersection is found.")
        public boolean entityCollisionBoxes = true;

        @Config.Comment("Reuse RLTweaker nearest-query candidate storage while preserving query and selection callback order.")
        public boolean entityNearestQuery = true;

        @Config.Comment("Compare equipment NBT recursively in one pass when compound key order matches.")
        public boolean vanillaEquipmentNbt = true;

        @Config.Comment("Read PotionCore entity NBT values with one lookup while preserving event ordering.")
        public boolean potionCoreNbt = true;

        public boolean otgBo3Execution = true;
        @Config.Comment("Legacy registration hook retained for compatibility; files are now read only by the on-demand OTG cache.")
        public boolean otgObjectPreparation = true;
        public boolean otgColumnQueries = true;
        public boolean recurrentReflection = true;
        public boolean phosphorLocalPropagation = true;
        public boolean librarianCapabilityQuery = true;
        public boolean levelupProcessorSnapshot = true;
        public boolean nuclearcraftRadiationSnapshot = true;
        public boolean fishingBiomeQuery = true;
        public boolean srpArchitectQuery = true;
        public boolean nbtConstantKeys = true;
        @Config.Comment("Skip NBT records immediately discarded by RLTweaker's Recurrent Complex world-load cleanup.")
        public boolean recurrentCleanupNbt = true;
        public boolean soundFilters = true;
        public boolean vanillaAutosaveSlices = true;

        @Config.Comment({
            "Reserve CPU capacity for the client and integrated-server main threads instead of letting",
            "vanilla chunk rebuild workers consume every logical processor. The original priority queue",
            "and chunk results are unchanged; only worker and reusable builder counts are bounded."
        })
        public boolean vanillaChunkDispatch = true;

        @Config.Comment({
            "Replace BufferBuilder's boxed stable translucent-quad sort with an equivalent primitive stable sort.",
            "Distances, tie order and final vertex bytes remain identical."
        })
        public boolean vanillaChunkSort = true;

        @Config.Comment({
            "Use a bounded fenced staging ring and GPU buffer copies for chunk VBO uploads through OpenGL core or ARB extensions.",
            "Busy slots, unsupported drivers and any error immediately use vanilla glBufferData."
        })
        public boolean vanillaChunkVboUpload = true;

        @Config.Comment({
            "Publish OptiFine's existing 50 ms dynamic-light update as an immutable primitive snapshot.",
            "Lighting values and update timing are unchanged; chunk workers stop sharing the light-map lock."
        })
        public boolean optifineDynamicLights = true;

        @Config.Comment({
            "Canonicalize Rustic lattice connection states and reuse the 64 exact bounding boxes.",
            "All six neighbor queries and connection rules remain unchanged."
        })
        public boolean rusticLatticeStateCache = true;

        @Config.Comment({
            "Maintain ordered per-chunk scheduled-tick buckets at collection mutation time.",
            "When another mod replaces either collection, saves use the original query with that mod's changes.",
            "Removal queries always preserve the original path and ordering."
        })
        public boolean vanillaSaveTickIndex = true;

        @Config.Comment("Cache Lycanites block-state and node-type queries only inside one CreatureNodeProcessor search.")
        public boolean lycanitesPathNodeCache = true;

        @Config.Comment("Remove redundant containsKey plus get probes from Lycanites' hot block/effect registries.")
        public boolean lycanitesRegistryLookup = true;

        @Config.Comment({
            "Reduce temporary maps and duplicate pure block-state reads in the reviewed Lycanites spawn scan.",
            "Unreviewed subclasses, fluid blocks and unusual mutable configuration lists use the original reads."
        })
        public boolean lycanitesSpawnScan = true;

        @Config.Comment({
            "Index the standard Lycanites block-id list while preserving List order and mutation semantics.",
            "Nonstandard replacement lists keep their original contains implementation."
        })
        public boolean lycanitesBlockMembership = true;

        @Config.Comment("Cache stable Lycanites OBJ/VBO render groups in exact OpenGL display lists with bounded GPU accounting.")
        public boolean lycanitesObjRender = true;

        @Config.Comment("Remove identity GL operations, iterator allocation and repeated lowercase work from Lycanites models.")
        public boolean lycanitesModelAnimation = true;

        @Config.Comment("Resolve Lycanites' constant potion-effect names once instead of repeating registry normalization for every living entity tick.")
        public boolean lycanitesEffectCache = true;

        @Config.Comment("Decode Lycanites equipment parts once per attribute or tooltip calculation.")
        public boolean lycanitesEquipmentRead = true;

        @Config.Comment("Legacy option retained for existing configs; Trinkets scalar caching is not installed in this slim build.")
        public boolean trinketsStateNbt = false;

        @Config.Comment("Compare supported item capabilities directly and reuse immutable encodings in their copy snapshots.")
        public boolean capabilityStateNbt = true;

        @Config.Comment("Legacy option retained for existing configs; this slim build uses the original Trinkets network protocol.")
        public boolean trinketsSyncDelta = false;

        @Config.Comment("Cache Mo' Bends model parent topology and use indexed child traversal without changing transform or draw order.")
        public boolean moBendsModelRender = true;

        @Config.Comment("Reuse Mo' Bends quaternion matrices while all four raw float components remain unchanged.")
        public boolean moBendsQuaternionCache = true;

        @Config.Comment("Avoid Mo' Bends' three extra block-state reads for entities that are not climbing.")
        public boolean moBendsEntityAnimation = true;

        @Config.Comment("Reuse Ice and Fire Tabula pose lookups inside one exact animation pass.")
        public boolean iceAndFirePoseLookup = true;

        @Config.Comment("Reuse immutable empty particle argument arrays in reviewed Ice and Fire sea-serpent paths.")
        public boolean iceAndFireParticleScratch = true;

        @Config.Comment({
            "Cache Ice and Fire block-state and raw node-type queries only inside one synchronous PathFinder call.",
            "No world read or AI decision is moved off the authoritative thread or retained across searches."
        })
        public boolean iceAndFirePathNodeCache = true;

        @Config.Comment({
            "Use fenced PBO uploads only for large animated-texture batches through FoamFix's batch helper.",
            "Single mip levels, small sprites, busy slots and unsupported drivers keep the original upload path.",
            "Reuse unchanged filter/wrap parameters only within a reviewed FoamFix sprite's contiguous mip upload."
        })
        public boolean foamFixTextureUpload = true;
        @Config.Comment("Remove redundant FBP cube flushes and use the exact client-array layout without changing particle order or geometry.")
        public boolean fbpCubeSubmission = true;
        public boolean xaeroTextureUpload = true;
        public boolean xaeroGpuFence = true;
        public boolean renderLibVisibility = true;
        public boolean oreLibGlState = true;

        @Config.Comment("Reuse Better Foliage's per-worker ambient-occlusion scratch array and BitSet without changing AO calculations.")
        public boolean betterFoliageAoScratch = true;

        @Config.Comment("Reuse Dynamic Trees connection radii across repeated face queries for the same immutable extended block state.")
        public boolean dynamicTreesConnectionMemo = true;

        @Config.Comment({
            "Use primitive Better Caves noise tuples/columns, collapse interpolation temporaries,",
            "reuse duplicate corner-noise evaluations through exact deep copies, and replace per-column threshold HashMaps."
        })
        public boolean betterCavesNoisePipeline = true;

        @Config.Comment("Cache OptiFine's custom-color field lookup used by Better Foliage chunk mesh workers.")
        public boolean betterFoliageOptifineColors = true;

        @Config.Comment("Skip Quality Tools' full modifier teardown/rebuild for unchanged non-player equipment, with periodic verification.")
        public boolean qualityToolsEntityAttributes = true;

        @Config.Comment("Track Quark dropped-item age/lifespan changes without two WeakHashMaps and per-tick boxed Integers.")
        public boolean quarkItemSync = true;

        @Config.Comment({
            "Prevent OTG 9.7 from rewriting parsed BO4 source files during world generation.",
            "Parsing and generated content are unchanged; only the redundant WriteWithoutComments disk output is skipped."
        })
        public boolean otgBo4WriteSuppression = true;

        @Config.Comment("Use allocation-reduced, result-equivalent parsing for OTG configuration function arguments and names.")
        public boolean otgConfigParser = true;

        @Config.Comment("Reuse OTG BO4 block arrays inside one spawn and precompute immutable column offsets while loading a BO4.")
        public boolean otgBo4Layout = true;

        @Config.Comment("Clear only the requested biome-layer rectangle in OTG's reused arrays; retain the original pool and synchronization.")
        public boolean otgBiomeArrayClear = true;
        @Config.Comment("Index eligible island rules in the audited OTG v9.7-indev layer.")
        public boolean otgIsleIndex = true;

        @Config.Comment("Reuse exact IvToolkit field values at repeated coordinates within one Recurrent Complex cloud build.")
        public boolean recurrentCloudField = true;

        @Config.Comment("Reuse candidate and weight arrays in Recurrent Complex ruin interpolation, preserving calculation order.")
        public boolean recurrentValueWorkspace = true;

        @Config.Comment({
            "Cache only fully and stably read OTG settings and BO3 tile-entity NBT blueprints.",
            "Every hit revalidates canonical path, size, modification time, file key and OTG configuration generation;",
            "mutable NBT arrays and tag trees are deep-copied for every caller, while all world generation stays synchronous."
        })
        public boolean otgSynchronousFileCache = true;

        @Config.Comment({
            "Allow incomplete player-skull profiles to be resolved through Mojang/Authlib.",
            "False preserves profiles that already contain texture data, renders incomplete profiles with the default skin,",
            "and performs no synchronous or background profile lookup. Changing this value requires a client restart."
        })
        @Config.RequiresMcRestart
        public boolean allowIncompletePlayerSkullProfileLookup = false;

        @Config.Comment({
            "Resolve incomplete player-skull profiles away from the render thread with bounded positive, negative and in-flight caches.",
            "This setting is used only when allowIncompletePlayerSkullProfileLookup is true; false keeps vanilla synchronous lookup."
        })
        public boolean skullProfileAsync = true;

        @Config.Comment({
            "Build one resource-generation-scoped reverse index for Konkrete localization values.",
            "Unknown map implementations or reload races execute Konkrete's original reflective scan."
        })
        public boolean konkreteLocaleLookup = true;

        @Config.Comment({
            "Compress completed chunk NBT snapshots on a bounded dedicated worker pool, then write them",
            "from vanilla's file-I/O thread in the original order. Queue pressure or incompatibility falls back immediately."
        })
        public boolean vanillaChunkCompression = true;

        @Config.Comment({
            "Replace reviewed OptiFine Reflector light/AO calls with equivalent Forge virtual calls.",
            "The original reflective methods remain as fallback when a target shape or invocation fails."
        })
        public boolean forgeBlockStateDirectCalls = true;

        @Config.Comment({
            "Enable the complete capability-tested modern OpenGL hybrid renderer.",
            "Backends are selected by supported operations, not hardware model.",
            "Entity and tile-entity backends require output validation and a measured benefit over original drawing.",
            "Requires restart: disabling the renderer also omits its dedicated bytecode hooks."
        })
        @Config.RequiresMcRestart
        public boolean modernRenderer = true;

        @Config.Comment({
            "Use ICE's own resident terrain renderer without an external rendering mod.",
            "Enabled by default, including the first launch and older configs without this setting.",
            "Owns terrain storage and submission directly, without legacy VBO copies or runtime sampling.",
            "Selects OpenGL 4.3 or OpenGL 2.1 once after context creation; old nativeTerrainOpenGl21 settings are ignored.",
            "Requires restart. OptiFine G5 shader packs keep their original programs and hardware requirements."
        })
        @Config.RequiresMcRestart
        public boolean nativeTerrainRenderer = true;

        public boolean modernFrameCoordinator = true;
        public boolean modernTerrainBackend = true;
        @Config.Comment("Use ordered terrain face ranges with shared region transforms. The legacy config key is retained for compatibility. Requires restart.")
        @Config.RequiresMcRestart
        public boolean terrainShaderBatching = true;
        @Config.Comment("Skip back-facing groups of known one-sided solid terrain quads.")
        @Config.RequiresMcRestart
        public boolean terrainDirectionalCulling = true;
        @Config.Comment("Conservatively cull fully occluded solid meshes using current-view software depth before ordered terrain draws.")
        @Config.RequiresMcRestart
        public boolean terrainSoftwareOcclusion = true;
        @Config.Comment("Batch supported model parts with a GPU pose palette. Requires restart.")
        @Config.RequiresMcRestart
        public boolean modelPoseBatching = true;
        public boolean modernVisibilityHzb = true;
        public boolean modernEntityBackend = true;
        public boolean modernTesrBackend = true;
        public boolean modernParticleBackend = true;
        public boolean modernTextureStream = true;
        public boolean modernHudStream = true;
        public boolean optifineRegionBackend = true;
        public boolean optifineShaderBridge = true;
        public boolean legacyGlIsland = true;
        public boolean renderValidation = true;

        @Config.RangeInt(min = 64, max = 8192)
        public int skullProfileCacheEntries = 2048;

        @Config.RangeInt(min = 5, max = 1440)
        public int skullProfilePositiveTtlMinutes = 360;

        @Config.RangeInt(min = 10, max = 3600)
        public int skullProfileNegativeTtlSeconds = 300;

        @Config.RangeInt(min = 16, max = 1024)
        public int skullProfileQueueCapacity = 128;
    }
}
