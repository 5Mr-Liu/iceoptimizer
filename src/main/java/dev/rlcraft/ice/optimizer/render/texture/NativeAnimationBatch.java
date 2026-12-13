package dev.rlcraft.ice.optimizer.render.texture;

import dev.rlcraft.ice.optimizer.FatalErrors;
import dev.rlcraft.ice.optimizer.bridge.UnsafeLegacyReplayException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Bounded CPU batch for reviewed animation uploads, with no additional GL resources. */
public final class NativeAnimationBatch {
    private static final int MAX_PIXELS = 64 * 1024;
    private static final int MAX_COMMANDS = 256;
    private static final int MAX_MIPS = 16;

    private final int[] pixels = new int[MAX_PIXELS];
    private final int[] lastByMip = new int[MAX_MIPS];
    private final List<Upload> commands = new ArrayList<Upload>(MAX_COMMANDS);
    private final int[] staging = new int[MAX_PIXELS];
    private int usedPixels;
    private int flags;
    private boolean flushing;
    private long captured;
    private long issued;
    private long identical;

    public NativeAnimationBatch() {
        Arrays.fill(lastByMip, -1);
    }

    public boolean offer(int mip, int[] data, int width, int height, int x, int y,
                         boolean blur, boolean clamp, boolean mipFilter) {
        if (flushing) return false;
        long size = (long) width * height;
        if (mip < 0 || mip >= MAX_MIPS || width <= 0 || height <= 0 || x < 0 || y < 0
            || size > MAX_PIXELS || data == null || data.length != size) {
            flush();
            return false;
        }
        int parameters = (blur ? 1 : 0) | (clamp ? 2 : 0) | (mipFilter ? 4 : 0);
        if (parameters != flags || usedPixels + size > MAX_PIXELS || commands.size() == MAX_COMMANDS) {
            flush();
        }
        flags = parameters;
        captured++;
        int last = lastByMip[mip];
        if (last >= 0) {
            Upload previous = commands.get(last);
            if (previous.x == x && previous.y == y && previous.width == width && previous.height == height
                && samePixels(data, previous.offset)) {
                identical++;
                return true;
            }
        }
        lastByMip[mip] = commands.size();
        commands.add(new Upload(mip, width, height, x, y, usedPixels));
        System.arraycopy(data, 0, pixels, usedPixels, (int) size);
        usedPixels += (int) size;
        return true;
    }

    public void flush() {
        if (commands.isEmpty() || flushing) return;
        flushing = true;
        try {
            for (int mip = 0; mip < MAX_MIPS; mip++) {
                if (lastByMip[mip] < 0) continue;
                Upload first = null;
                int width = 0;
                for (int index = 0; index < commands.size(); index++) {
                    Upload next = commands.get(index);
                    if (next.mip != mip) continue;
                    if (first != null && (first.y != next.y || first.height != next.height
                        || (long) first.x + width != next.x)) {
                        upload(first, width);
                        first = null;
                    }
                    if (first == null) {
                        first = next;
                        width = 0;
                    }
                    copyRows(next, width);
                    width += next.width;
                }
                if (first != null) upload(first, width);
            }
        } catch (Throwable failure) {
            FatalErrors.rethrowIfFatal(failure);
            throw new UnsafeLegacyReplayException("Animation atlas upload could not be replayed", failure);
        } finally {
            flushing = false;
            commands.clear();
            Arrays.fill(lastByMip, -1);
            usedPixels = 0;
        }
    }

    private boolean samePixels(int[] incoming, int offset) {
        for (int index = 0; index < incoming.length; index++) {
            if (incoming[index] != pixels[offset + index]) return false;
        }
        return true;
    }

    private void copyRows(Upload rectangle, int leftWidth) {
        int rowWidth = leftWidth + rectangle.width;
        for (int row = rectangle.height - 1; row >= 0; row--) {
            int rowStart = row * rowWidth;
            if (leftWidth != 0) {
                System.arraycopy(staging, row * leftWidth, staging, rowStart, leftWidth);
            }
            System.arraycopy(pixels, rectangle.offset + row * rectangle.width,
                staging, rowStart + leftWidth, rectangle.width);
        }
    }

    private void upload(Upload first, int width) throws Throwable {
        ExactTextureUpload.uploadLevel(first.mip, staging, width, first.height, first.x, first.y,
            (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0);
        issued++;
    }

    public String metrics() {
        return "captured=" + captured + " issued=" + issued + " identical=" + identical
            + " merged=" + (captured - issued - identical - commands.size());
    }

    private static final class Upload {
        final int mip, width, height, x, y, offset;

        Upload(int mip, int width, int height, int x, int y, int offset) {
            this.mip = mip;
            this.width = width;
            this.height = height;
            this.x = x;
            this.y = y;
            this.offset = offset;
        }
    }
}
