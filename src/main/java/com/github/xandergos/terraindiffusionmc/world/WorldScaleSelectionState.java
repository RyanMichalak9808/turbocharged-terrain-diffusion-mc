package com.github.xandergos.terraindiffusionmc.world;

import java.util.concurrent.atomic.AtomicReference;

/**
 * In-memory handoff for world-creation scale selection.
 *
 * <p>In single-player, client and integrated server run in the same JVM, so this allows
 * the world-creation UI to pass an initial scale to server-side world initialization.
 */
public final class WorldScaleSelectionState {
    private static final AtomicReference<Integer> PENDING_SCALE = new AtomicReference<>();

    private WorldScaleSelectionState() {
    }

    /**
     * Stores a pending scale selected in world creation UI.
     */
    public static void setPendingScale(int selectedScale) {
        PENDING_SCALE.set(WorldScaleManager.clampScale(selectedScale));
    }

    /**
     * Returns and clears the pending scale, if any.
     */
    public static Integer consumePendingScale() {
        return PENDING_SCALE.getAndSet(null);
    }

    /**
     * Returns the currently selected pending scale, or the default if none is set.
     */
    public static int getPendingScaleOrDefault() {
        Integer pendingScale = PENDING_SCALE.get();
        return pendingScale != null ? pendingScale : WorldScaleManager.DEFAULT_SCALE;
    }

    /** Biome compression picked on the Create World screen. */
    public record BiomeChoice(boolean compress, float scrunch) {
    }

    private static final AtomicReference<BiomeChoice> PENDING_BIOMES = new AtomicReference<>();

    public static void setPendingBiomes(boolean compress, float scrunch) {
        PENDING_BIOMES.set(new BiomeChoice(compress, BiomeCompression.clampFactor(scrunch)));
    }

    /** Returns and clears the pending biome choice, if any. */
    public static BiomeChoice consumePendingBiomes() {
        return PENDING_BIOMES.getAndSet(null);
    }

    /** The pending choice without clearing it, or null. */
    public static BiomeChoice peekPendingBiomes() {
        return PENDING_BIOMES.get();
    }

    /** Whether the screen already stored a scale (so it can be shown again). */
    public static boolean hasPendingScale() {
        return PENDING_SCALE.get() != null;
    }

    /** Erosion and cave style picked on the Create World screen. */
    public record StyleChoice(boolean erosion, boolean miningStrata, boolean shaftTowers) {
    }

    private static final AtomicReference<StyleChoice> PENDING_STYLE = new AtomicReference<>();

    public static void setPendingStyle(boolean erosion, boolean miningStrata, boolean shaftTowers) {
        PENDING_STYLE.set(new StyleChoice(erosion, miningStrata, shaftTowers));
    }

    public static StyleChoice consumePendingStyle() {
        return PENDING_STYLE.getAndSet(null);
    }

    public static StyleChoice peekPendingStyle() {
        return PENDING_STYLE.get();
    }

    private static final AtomicReference<Boolean> PENDING_MOD_LAYOUT = new AtomicReference<>();

    /** Biome layout picked on the Create World screen: true = the biome mods' own table, false = TTD zones. */
    public static void setPendingModLayout(boolean modsLayout) {
        PENDING_MOD_LAYOUT.set(modsLayout);
    }

    public static Boolean consumePendingModLayout() {
        return PENDING_MOD_LAYOUT.getAndSet(null);
    }

    public static Boolean peekPendingModLayout() {
        return PENDING_MOD_LAYOUT.get();
    }

    private static final AtomicReference<Integer> PENDING_HORIZONTAL = new AtomicReference<>();

    /** Horizontal scale picked on the Create World screen (equal to the scale when not compressed). */
    public static void setPendingHorizontal(int horizontal) {
        PENDING_HORIZONTAL.set(Math.max(1, horizontal));
    }

    public static Integer consumePendingHorizontal() {
        return PENDING_HORIZONTAL.getAndSet(null);
    }

    public static Integer peekPendingHorizontal() {
        return PENDING_HORIZONTAL.get();
    }
}
