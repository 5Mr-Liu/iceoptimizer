package dev.rlcraft.ice.early;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Startup-only ownership decision shared by hooks and the immutable client configuration. */
public final class EarlyRendererOwnership {
    private static final Set<String> MODULES = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
        "modern-frame-coordinator", "modern-terrain-backend", "modern-terrain-mdi",
        "modern-terrain-persistent-mapping", "modern-visibility-hzb", "modern-visibility-grid",
        "modern-entity-backend", "modern-tesr-backend", "modern-particle-backend",
        "modern-texture-stream", "modern-texture-persistent-ring", "modern-texture-visibility",
        "modern-hud-stream", "optifine-region-backend", "optifine-shader-bridge",
        "legacy-gl-island", "render-validation", "fbp-particle-adapter")));
    // Publish the terrain and model decisions together. Reinitializing cannot retain stale capabilities.
    private enum Owner { NONE, DISABLED, NATIVE, EXTERNAL, CELERITAS, CELERITAS_WITH_SRP }
    private static volatile Owner owner = Owner.NONE;

    private EarlyRendererOwnership() { }
    public static void initialize(boolean external) { initialize(external, false); }
    public static void initialize(boolean external, boolean nativeRenderer) {
        owner = external ? Owner.EXTERNAL : nativeRenderer ? Owner.NATIVE : Owner.NONE;
    }
    public static void disableTerrain() { owner = Owner.DISABLED; }
    public static boolean isTerrainDisabled() { return owner == Owner.DISABLED; }
    public static void initializeExternal(boolean celeritas) {
        initializeExternal(celeritas, false);
    }
    public static void initializeExternal(boolean celeritas, boolean srpModelBatching) {
        owner = !celeritas ? Owner.EXTERNAL
            : srpModelBatching ? Owner.CELERITAS_WITH_SRP : Owner.CELERITAS;
    }
    public static boolean hasExternalTerrainRenderer() {
        Owner current = owner;
        return current == Owner.EXTERNAL || current == Owner.CELERITAS || current == Owner.CELERITAS_WITH_SRP;
    }
    public static boolean hasNativeTerrainRenderer() { return owner == Owner.NATIVE; }
    public static boolean hasDedicatedTerrainRenderer() { return owner != Owner.NONE && owner != Owner.DISABLED; }
    public static boolean hasCeleritas() {
        Owner current = owner;
        return current == Owner.CELERITAS || current == Owner.CELERITAS_WITH_SRP;
    }
    public static boolean hasSrpModelBatching() { return owner == Owner.CELERITAS_WITH_SRP; }
    public static boolean isRendererModule(String module) { return MODULES.contains(module); }

    /** The Celeritas family also replaces the vanilla chunk pipeline. Keep both VBO hooks together. */
    public static boolean skipsVanillaChunkModule(String module) {
        return hasCeleritas() && ("vanilla-chunk-dispatch".equals(module)
            || "vanilla-chunk-sort".equals(module) || "vanilla-chunk-vbo-upload".equals(module));
    }

    /** Shared by the transformer and runtime selection, including F6 resume. */
    public static boolean skipsClientModule(String module) {
        return skipsVanillaChunkModule(module)
            || (hasCeleritas() && "lycanites-obj-render".equals(module))
            || (hasSrpModelBatching() && "srp-static-mesh".equals(module));
    }
}
