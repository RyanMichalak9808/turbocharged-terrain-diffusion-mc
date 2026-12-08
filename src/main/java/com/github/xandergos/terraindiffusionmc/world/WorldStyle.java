package com.github.xandergos.terraindiffusionmc.world;

/**
 * Per-world generation style switches, chosen on Create World > Customize (or by the server config for a new
 * dedicated-server world) and stored in the world save:
 * <ul>
 *   <li>{@code erosion}: 3D mountain erosion (overhangs, couloirs, arches, dolines) in Turbine v3;</li>
 *   <li>{@code miningStrata}: the strip-mining friendly cave layout (crust shelves, ravines, alpine ores, cliff scaffolding,
 *       mineshaft towers). Off gives the classic Turbine caverns from before the mining strata.</li>
 * </ul>
 */
public final class WorldStyle {
    private static volatile boolean erosion = true;
    private static volatile boolean miningStrata = true;

    private WorldStyle() {
    }

    public static void set(boolean erosionOn, boolean miningStrataOn) {
        erosion = erosionOn;
        miningStrata = miningStrataOn;
    }

    public static boolean erosion() {
        return erosion;
    }

    public static boolean miningStrata() {
        return miningStrata;
    }
}
