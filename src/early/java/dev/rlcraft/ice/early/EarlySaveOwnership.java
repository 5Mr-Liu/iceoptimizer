package dev.rlcraft.ice.early;

/** Shared by the early transformer and both physical sides. Never loads foreign classes. */
public final class EarlySaveOwnership {
    private static volatile boolean thalliumFixes;

    private EarlySaveOwnership() { }

    public static void initialize(boolean external) { thalliumFixes = external; }
    public static boolean hasThalliumFixes() { return thalliumFixes; }
}
