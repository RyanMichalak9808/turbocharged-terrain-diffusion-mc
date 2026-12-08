package com.github.xandergos.terraindiffusionmc.world;

/**
 * Per-world generation style switches, chosen on Create World > Customize (or by the server config for a new
 * dedicated-server world) and stored in the world save:
 * <ul>
 *   <li>{@code erosion}: 3D mountain erosion (overhangs, couloirs, arches, dolines) in Turbine v3;</li>
 *   <li>{@code shaftTowers}: mineshaft towers, with either cave style;</li>
 *   <li>{@code miningStrata}: the strip-mining friendly cave layout (crust shelves, ravines, alpine ores, cliff scaffolding,
 *       cliff scaffolding). Off gives the classic Turbine caverns from before the mining strata.</li>
 * </ul>
 */
public final class WorldStyle {
    private static volatile boolean erosion = true;
    private static volatile boolean miningStrata = true;
    private static volatile boolean shaftTowers = true;

    private WorldStyle() {
    }

    public static void set(boolean erosionOn, boolean miningStrataOn, boolean shaftTowersOn) {
        erosion = erosionOn;
        miningStrata = miningStrataOn;
        shaftTowers = shaftTowersOn;
    }

    /** Mineshaft towers (the elevators); independent of the cave style. */
    public static boolean shaftTowers() {
        return shaftTowers;
    }

    public static boolean erosion() {
        return erosion;
    }

    public static boolean miningStrata() {
        return miningStrata;
    }
}
