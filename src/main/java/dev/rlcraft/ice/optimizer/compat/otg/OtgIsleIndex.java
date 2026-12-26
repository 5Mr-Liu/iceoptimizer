package dev.rlcraft.ice.optimizer.compat.otg;

import dev.rlcraft.ice.optimizer.OptimizationModule;
import dev.rlcraft.ice.optimizer.bridge.OptimizerBridge;

/** Inverts an OTG layer's island rules into masks indexed by the host biome. */
public final class OtgIsleIndex {
    private static final int MODULE = OptimizationModule.OTG_ISLE_INDEX.ordinal();
    private static final int BIOME_COUNT = 2048;
    private static final int LAND = 2048;
    private static final int ISLAND = 4096;
    private static final int BIOME_PRESENT = 8388608;
    private static final int PRESERVED_FLAGS = 8192 | 6291456;

    private final long[] byHost = new long[BIOME_COUNT];
    private final int[] biomeIds = new int[Long.SIZE];
    private long inOcean;
    private int count;
    private boolean supported = true;

    public interface LayerAccess {
        int ice$biomeId(int packed);
        int ice$rollIsle(int index, int x, int z, boolean ocean, boolean ordinary);
    }

    private OtgIsleIndex() { }

    public static OtgIsleIndex register(OtgIsleIndex index, boolean[] hosts, boolean ocean, int biomeId) {
        if (index == null) index = new OtgIsleIndex();
        if (index.supported) index.add(hosts, ocean, biomeId);
        return index;
    }

    private void add(boolean[] hosts, boolean ocean, int biomeId) {
        if (count == Long.SIZE || hosts == null || hosts.length != BIOME_COUNT
            || biomeId < 0 || biomeId >= BIOME_COUNT) {
            supported = false;
            return;
        }
        long bit = 1L << count;
        for (int host = 0; host < hosts.length; host++) {
            if (hosts[host]) byHost[host] |= bit;
        }
        if (ocean) inOcean |= bit;
        biomeIds[count++] = biomeId;
    }

    public static boolean isEnabled(OtgIsleIndex index, int defaultOceanId) {
        return index != null && index.supported && defaultOceanId >= 0 && defaultOceanId < BIOME_COUNT
            && OptimizerBridge.isEnabled(MODULE);
    }

    public int[] generate(LayerAccess layer, int[] source, int[] output, int x, int z, int width, int height) {
        int stride = width + 2;
        for (int row = 0; row < height; row++) {
            int north = row * stride;
            int middle = north + stride + 1;
            int south = north + stride * 2;
            for (int col = 0; col < width; col++) {
                int nw = source[north + col];
                int ne = source[north + col + 2];
                int sw = source[south + col];
                int se = source[south + col + 2];
                int center = source[middle + col];
                long corners = byHost[layer.ice$biomeId(nw)];
                if (corners != 0) corners &= byHost[layer.ice$biomeId(ne)];
                if (corners != 0) corners &= byHost[layer.ice$biomeId(sw)];
                if (corners != 0) corners &= byHost[layer.ice$biomeId(se)];
                // Ocean rules can still match even if no ordinary rule accepts all four corners.
                long ocean = ((nw | ne | sw | se | center) & LAND) == 0 ? inOcean : 0;
                output[row * width + col] = (corners | ocean) == 0 ? center
                    : place(layer, center, corners, ocean, x + col, z + row);
            }
        }
        return output;
    }

    private int place(LayerAccess layer, int center, long corners, long ocean, int x, int z) {
        long ordinary = matchingHosts(layer, center, corners);
        long mask = ordinary | ocean;
        while (mask != 0) {
            long bit = Long.lowestOneBit(mask);
            int index = Long.numberOfTrailingZeros(bit);
            int result = layer.ice$rollIsle(index, x, z, (ocean & bit) != 0, (ordinary & bit) != 0);
            mask ^= bit;
            if (result != 0) {
                int next = (center & (PRESERVED_FLAGS | LAND)) | BIOME_PRESENT | ISLAND | biomeIds[index];
                if (result == 1) next |= LAND;
                if (next != center) {
                    center = next;
                    // Success can admit or exclude later rules. Earlier rules never get another draw.
                    long later = ~((bit - 1) | bit);
                    ordinary = matchingHosts(layer, center, corners & later);
                    // Placing an island can set LAND but never clears it.
                    if ((center & LAND) != 0) ocean = 0;
                    mask = ordinary | (ocean & later);
                }
            }
        }
        return center;
    }

    private long matchingHosts(LayerAccess layer, int center, long corners) {
        return corners == 0 ? 0 : corners & byHost[layer.ice$biomeId(center)];
    }
}
