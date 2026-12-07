package com.github.xandergos.terraindiffusionmc.ocean;

/**
 * The ocean geography version of the running world, stored per world
 * ({@link com.github.xandergos.terraindiffusionmc.world.WorldScaleSettingsState}).
 *
 * <p>Ocean geography changes the shape of the sea floor and coast, so a world made before 3.12.0
 * keeps version 0 (vanilla Terrain Diffusion oceans): new chunks next to old ones would otherwise
 * not match. A world created on 3.12.0 or later gets version 1 unless {@code oceans.geography}
 * is false. Operators can switch an existing world with {@code /td-ocean geography on|off}.</p>
 */
public final class OceanGeography {
    private OceanGeography() {
    }

    public static final int CURRENT = 1;

    private static volatile int version = 0;

    public static int version() {
        return version;
    }

    public static void set(int v) {
        version = Math.max(0, Math.min(CURRENT, v));
    }
}
