package dev.rlcraft.ice.optimizer.compat.srp;

/** Candidate-index ownership follows the actual mutable block-state container. */
public interface SrpLightSectionAccess {
    /** Added to Block only when its light-level invalidation hook was installed. */
    interface BlockLightHook { }

    Object ice$lightCandidates();
    void ice$lightCandidates(Object value);
}
