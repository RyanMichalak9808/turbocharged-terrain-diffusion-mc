package com.github.xandergos.terraindiffusionmc.continuity;

/**
 * Registers the blueprints of earlier releases that existing worlds still have half built, under the piece ids those
 * worlds use. The classes are in {@code src/frozen/java}; {@code tools/freeze-structure.py} adds them here.
 */
public final class FrozenStructures {
    private FrozenStructures() {
    }

    public static void register() {
        com.github.xandergos.terraindiffusionmc.ironspire.SRegistryV1.register();
        // next
    }
}
