package dev.rlcraft.ice.hooks;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLContext;

public final class FramebufferReuse {
    private static final boolean REUSE = "on".equals(System.getProperty("ice.framebufferReuse"));
    private static final boolean PROBE = Boolean.getBoolean("ice.renderProbe");
    private static final ThreadLocal<State> STATE = ThreadLocal.withInitial(State::new);

    private FramebufferReuse() { }

    public static boolean skip(int target, int framebuffer) {
        State state = STATE.get();
        int previous = state.previous;
        state.previous = framebuffer;
        if (PROBE) state.calls++;
        // The previous argument is only a cheap filter. Raw GL calls by mods can
        // change either binding without going through OpenGlHelper.
        if (target != 0x8D40 || framebuffer <= 0 || previous != framebuffer || state.unavailable) return false;
        long start = PROBE ? System.nanoTime() : 0;
        try {
            if (!GLContext.getCapabilities().OpenGL30) return false;
            if (PROBE) state.queries++;
            boolean redundant = GL11.glGetInteger(0x8CA6) == framebuffer
                && GL11.glGetInteger(0x8CAA) == framebuffer;
            if (redundant && PROBE) state.redundant++;
            return redundant && REUSE;
        } catch (RuntimeException | LinkageError unavailable) {
            state.unavailable = true;
            return false;
        } finally {
            if (PROBE) state.queryNanos += System.nanoTime() - start;
        }
    }

    public static String metrics() {
        State state = STATE.get();
        return "calls=" + state.calls + " queries=" + state.queries + " redundant=" + state.redundant
            + " skipped=" + (REUSE ? state.redundant : 0) + " query_ns=" + state.queryNanos
            + " unavailable=" + state.unavailable;
    }

    private static final class State {
        int previous = -1;
        boolean unavailable;
        long calls;
        long queries;
        long redundant;
        long queryNanos;
    }
}
