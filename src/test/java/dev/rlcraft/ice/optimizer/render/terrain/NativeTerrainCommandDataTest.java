package dev.rlcraft.ice.optimizer.render.terrain;

import java.util.Arrays;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class NativeTerrainCommandDataTest {
    @Test public void cameraOnlyUploadsPrefixAndUnchangedFramesUploadNothing() {
        NativeTerrainCommandData data = new NativeTerrainCommandData();
        int[] words = new int[18];
        assertEquals(72, data.changedBytes(words, 72));
        // Planning an upload must not publish it before the driver succeeds.
        assertEquals(72, data.changedBytes(words, 72));
        data.uploaded(words, 72, 72);
        assertEquals(0, data.changedBytes(words, 72));
        words[7] = Float.floatToRawIntBits(-0.0F);
        assertEquals(32, data.changedBytes(words, 72));
        data.uploaded(words, 72, 32);
        assertEquals(0, data.changedBytes(words, 72));
        words[17]++;
        assertEquals(72, data.changedBytes(words, 72));
        assertEquals(36, data.changedBytes(words, 36));
    }

    @Test public void partialUploadsReconstructExactPacketsAcrossMotionReorderShrinkAndGrowth() {
        NativeTerrainCommandData data = new NativeTerrainCommandData();
        Random random = new Random(51390);
        int[] words = new int[900], gpu = new int[900];
        int count = 40;
        for (int frame = 0; frame < 2000; frame++) {
            if (frame % 17 == 0) count = 1 + random.nextInt(100);
            int size = count * 9, offsets = count * 4;
            if (frame % 5 == 0) words[random.nextInt(size)] = random.nextInt();
            else if (frame % 3 != 0) words[random.nextInt(offsets)] = random.nextInt();
            int bytes = size * 4;
            int changed = data.changedBytes(words, bytes);
            if (changed != 0) {
                System.arraycopy(words, 0, gpu, 0, changed / 4);
                data.uploaded(words, bytes, changed);
            }
            assertArrayEquals("frame " + frame, Arrays.copyOf(words, size), Arrays.copyOf(gpu, size));
            assertEquals(0, data.changedBytes(words, bytes));
        }
    }

    @Test public void gradualGrowthReusesCommandAndMaterialArrays() throws Exception {
        NativeTerrainCommandData commands = new NativeTerrainCommandData();
        NativeTerrainFrameData frame = new NativeTerrainFrameData();
        java.lang.reflect.Field resident = NativeTerrainCommandData.class.getDeclaredField("resident");
        resident.setAccessible(true);
        int[] words = new int[300 * 9];
        int[] lastCommands = null, lastMaterials = null;
        int commandAllocations = 0, materialAllocations = 0;
        for (int i = 0; i < 300; i++) {
            frame.add(0, 4, 4 * i, 0, 0, 0, 0, 1, i);
            if (i < 255) continue;
            frame.pack(words);
            int bytes = frame.size() * 36;
            assertEquals(bytes, commands.changedBytes(words, bytes));
            commands.uploaded(words, bytes, bytes);
            assertEquals(0, commands.changedBytes(words, bytes));
            assertEquals(i, frame.materials()[i]);
            int[] current = (int[]) resident.get(commands);
            if (lastCommands != current) commandAllocations++;
            if (lastMaterials != frame.materials()) materialAllocations++;
            lastCommands = current;
            lastMaterials = frame.materials();
        }
        assertTrue(commandAllocations <= 2);
        assertTrue(materialAllocations <= 2);
    }
}
