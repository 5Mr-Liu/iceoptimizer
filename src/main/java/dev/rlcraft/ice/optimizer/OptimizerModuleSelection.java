package dev.rlcraft.ice.optimizer;

import dev.rlcraft.ice.early.EarlyRendererOwnership;
import dev.rlcraft.ice.early.EarlySaveOwnership;
import dev.rlcraft.ice.early.PatchSwitches;
import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

/** Captures Forge's mutable module switches into a side-filtered immutable set. */
final class OptimizerModuleSelection {
    private OptimizerModuleSelection() { }

    static EnumSet<OptimizationModule> capture(OptimizerConfig.Settings source, OptimizerRuntimeSide side) {
        EnumSet<OptimizationModule> result = EnumSet.noneOf(OptimizationModule.class);
        if (!source.enabled) return result;
        PatchSwitches switches = settings(source);
        for (OptimizationModule module : OptimizationModule.values()) {
            String id = module.getId();
            if (!module.supports(side) || !switches.allows(id) || !PatchSwitches.allowedAtStartup(id)) continue;
            if (side == OptimizerRuntimeSide.CLIENT && EarlyRendererOwnership.skipsClientModule(id)) continue;
            if (!source.modernRenderer && (EarlyRendererOwnership.isRendererModule(id)
                    || module.isRuntimeManagedRenderer())) continue;
            if (EarlySaveOwnership.hasThalliumFixes() && (module == OptimizationModule.VANILLA_AUTOSAVE_SLICES
                    || module == OptimizationModule.VANILLA_CHUNK_COMPRESSION)) continue;
            // These integrations are absent from the slim startup catalog.
            if (module != OptimizationModule.TRINKETS_STATE_NBT && module != OptimizationModule.TRINKETS_SYNC_DELTA)
                result.add(module);
        }
        return result;
    }

    // The public field names are the Forge configuration keys. Read them only when
    // capturing a configuration snapshot, never on an entity tick or a render path.
    private static PatchSwitches settings(OptimizerConfig.Settings source) {
        Map<String, Boolean> values = new HashMap<String, Boolean>();
        try {
            for (Field field : OptimizerConfig.Settings.class.getFields()) {
                if (field.getType() == boolean.class) values.put(field.getName(), field.getBoolean(source));
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot read public ICE settings", e);
        }
        return new PatchSwitches(values);
    }
}
