package com.github.xandergos.terraindiffusionmc.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The per-world "compress world" setting.
 *
 * <p>The world scale sets two things that used to be locked together: how many metres one block of
 * height is ({@code 30 / scale}) and how many blocks wide one terrain pixel is ({@code scale}).
 * World compression keeps the first and lowers the second, so mountains keep their height but
 * get narrower and steeper, and everything else (valleys, coasts, rivers, biomes) is closer
 * together. The factor is {@code scale / horizontalScale}, with the horizontal scale a whole number
 * from 1 to the world scale, so the terrain is sampled exactly as at a smaller world scale: scale 2
 * compressed 2x has the layout of a scale-1 world with the heights of a scale-2 world.</p>
 *
 * <p>Stored per world ({@link WorldScaleSettingsState}); worlds made before 3.9.1 are uncompressed.</p>
 */
public final class WorldCompression {
    private WorldCompression() {
    }

    /** Horizontal scales a world of this scale can use, uncompressed first. */
    public static List<Integer> horizontalOptions(int scale) {
        List<Integer> out = new ArrayList<>();
        for (int h = WorldScaleManager.clampScale(scale); h >= 1; h--) out.add(h);
        return out;
    }

    /**
     * Recommended horizontal scale: the choice closest to 1.5x (2x at scale 2, its only option).
     * Measured on real terrain (3.9.1 changelog): 1.5x turns about 11-15% of ordinary hills steeper
     * than 45 degrees; 2x turns 25-40% of them, and most of a high massif becomes cliff.
     */
    public static int recommendedHorizontal(int scale) {
        int s = WorldScaleManager.clampScale(scale);
        if (s <= 1) return 1;
        return Math.max(1, Math.min(s - 1, Math.round(s / 1.5f)));
    }

    /** Nearest horizontal scale for a requested factor; 0 or less means the recommendation, 1 means off. */
    public static int horizontalForFactor(int scale, double factor) {
        int s = WorldScaleManager.clampScale(scale);
        if (!(factor > 0)) return recommendedHorizontal(s);
        if (factor <= 1.0) return s;
        return Math.max(1, Math.min(s, (int) Math.round(s / factor)));
    }

    public static float factor(int scale, int horizontal) {
        return (float) scale / Math.max(1, horizontal);
    }

    /** "2", "1.5", "1.33". */
    public static String format(int scale, int horizontal) {
        float f = factor(scale, horizontal);
        if (f == Math.rint(f)) return Integer.toString((int) f);
        String s = String.format(Locale.ROOT, "%.2f", f);
        return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
    }

    public static String describe(int scale, int horizontal) {
        return horizontal >= scale ? "terrain not compressed"
                : "terrain compressed x" + format(scale, horizontal) + " (" + horizontal + " blocks per terrain pixel)";
    }
}
