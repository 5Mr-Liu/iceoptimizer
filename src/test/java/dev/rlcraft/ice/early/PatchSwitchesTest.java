package dev.rlcraft.ice.early;

import static org.junit.Assert.*;

import dev.rlcraft.ice.optimizer.OptimizerConfig;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import org.junit.Test;

public class PatchSwitchesTest {
    @Test public void everyCatalogTargetHasValidForgeKeysAndRespectsEachVeto() throws Exception {
        Properties catalog = new Properties();
        try (InputStream stream = getClass().getResourceAsStream("/optimizer-targets.properties")) {
            catalog.load(stream);
        }
        OptimizerConfig.Settings defaults = new OptimizerConfig.Settings();
        PatchSwitches fresh = new PatchSwitches(Collections.<String, Boolean>emptyMap());
        int count = Integer.parseInt(catalog.getProperty("target.count"));
        assertTrue(count > 0);
        for (int i = 0; i < count; i++) {
            for (String module : catalog.getProperty("target." + i + ".module").split(",")) {
                String[] keys = PatchSwitches.options().get(module);
                assertNotNull(module, keys);
                Map<String, Boolean> flags = new HashMap<String, Boolean>();
                boolean enabled = true;
                for (String key : keys) {
                    Field field = OptimizerConfig.Settings.class.getField(key);
                    enabled &= field.getBoolean(defaults);
                    flags.put(key, true);
                }
                assertEquals(module, enabled, fresh.allows(module));
                assertTrue(module, new PatchSwitches(flags).allows(module));
                for (String key : keys) {
                    flags.put(key, false);
                    assertFalse(module + " / " + key, new PatchSwitches(flags).allows(module));
                    flags.put(key, true);
                }
            }
        }
    }
}
