package dev.rlcraft.ice.optimizer.compat.entity;

import static org.junit.Assert.assertEquals;

import dev.rlcraft.ice.optimizer.ClientOptimizerConfig;
import dev.rlcraft.ice.optimizer.OptimizerConfig;
import dev.rlcraft.ice.optimizer.OptimizerRegistry;
import java.util.WeakHashMap;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Bootstrap;
import net.minecraft.world.World;
import org.junit.Test;

public class QuarkItemSyncBridgeTest {
    private final WeakHashMap<EntityItem, Integer> ages = new WeakHashMap<>();
    private final WeakHashMap<EntityItem, Integer> lifespans = new WeakHashMap<>();

    private int decision(EntityItem item, int age, int lifespan) {
        return QuarkItemSyncBridge.decision(item, age, lifespan, ages, lifespans);
    }

    @Test public void switchTransfersQuarkHistoryWithoutSynthesizingOrLosingAgeChanges() {
        boolean enabled = OptimizerConfig.settings.enabled;
        boolean module = OptimizerConfig.settings.quarkItemSync;
        boolean paused = OptimizerRegistry.isRuntimePaused();
        try {
            Bootstrap.register();
            configure(true);
            OptimizerRegistry.setRuntimePaused(false);
            EntityItem item = new EntityItem((World) null);
            assertEquals(QuarkItemSyncBridge.NO_SYNC, decision(item, 10, 6000));
            for (int age : new int[]{11, 14}) {
                OptimizerRegistry.setRuntimePaused(true);
                assertEquals(QuarkItemSyncBridge.USE_ORIGINAL, decision(item, age, 6000));
                assertEquals(Integer.valueOf(age - 1), ages.get(item));
                assertEquals(Integer.valueOf(6000), lifespans.get(item));
                // Simulate the two ordinary updates Quark performs while paused.
                ages.put(item, age);
                assertEquals(QuarkItemSyncBridge.USE_ORIGINAL, decision(item, age + 1, 6000));
                assertEquals(Integer.valueOf(age), ages.put(item, age + 1));
                OptimizerRegistry.setRuntimePaused(false);
                assertEquals(QuarkItemSyncBridge.NO_SYNC, decision(item, age + 2, 6000));
                assertEquals(0, ages.size());
                assertEquals(0, lifespans.size());
            }
            assertEquals(QuarkItemSyncBridge.SYNC, decision(item, 42, 5000));
            OptimizerRegistry.setRuntimePaused(true);
            assertEquals(QuarkItemSyncBridge.USE_ORIGINAL, decision(item, 43, 5000));
            assertEquals(Integer.valueOf(16), ages.get(item));
            assertEquals(Integer.valueOf(6000), lifespans.get(item));
            OptimizerRegistry.setRuntimePaused(false);
            assertEquals(QuarkItemSyncBridge.SYNC, decision(item, 44, 5000));
        } finally {
            OptimizerConfig.settings.enabled = enabled;
            OptimizerConfig.settings.quarkItemSync = module;
            OptimizerRegistry.configure(ClientOptimizerConfig.capture());
            OptimizerRegistry.setRuntimePaused(paused);
            QuarkItemSyncBridge.clearForTests();
        }
    }

    @Test
    public void preservesQuarksPersistentAgeAndLifespanChangeSemantics() {
        boolean oldGlobal = OptimizerConfig.settings.enabled;
        boolean oldModule = OptimizerConfig.settings.quarkItemSync;
        try {
            Bootstrap.register();
            configure(true);
            QuarkItemSyncBridge.clearForTests();
            EntityItem ageItem = new EntityItem((World) null);
            assertEquals(QuarkItemSyncBridge.NO_SYNC,
                decision(ageItem, 0, 6000));
            assertEquals(QuarkItemSyncBridge.NO_SYNC,
                decision(ageItem, 1, 6000));
            assertEquals(QuarkItemSyncBridge.SYNC,
                decision(ageItem, 20, 6000));
            assertEquals("Quark leaves the old age in its map after a discontinuity",
                QuarkItemSyncBridge.SYNC,
                decision(ageItem, 21, 6000));

            EntityItem lifespanItem = new EntityItem((World) null);
            assertEquals(QuarkItemSyncBridge.NO_SYNC,
                decision(lifespanItem, 0, 6000));
            assertEquals(QuarkItemSyncBridge.SYNC,
                decision(lifespanItem, 1, 5000));
            assertEquals("Quark never updates LIFESPAN_MAP after a change",
                QuarkItemSyncBridge.SYNC,
                decision(lifespanItem, 2, 5000));

            configure(false);
            assertEquals(QuarkItemSyncBridge.USE_ORIGINAL,
                decision(ageItem, 22, 6000));
        } finally {
            OptimizerConfig.settings.enabled = oldGlobal;
            OptimizerConfig.settings.quarkItemSync = oldModule;
            OptimizerRegistry.configure(ClientOptimizerConfig.capture());
            QuarkItemSyncBridge.clearForTests();
        }
    }

    private static void configure(boolean enabled) {
        OptimizerConfig.settings.enabled = true;
        OptimizerConfig.settings.quarkItemSync = enabled;
        OptimizerRegistry.configure(ClientOptimizerConfig.capture());
        if (enabled) {
            OptimizerRegistry.targetObserved("quark-item-sync", "test.Quark", repeat('b', 64), true);
            OptimizerRegistry.patchInstalled("quark-item-sync", "test.Quark", repeat('b', 64));
        }
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }
}
