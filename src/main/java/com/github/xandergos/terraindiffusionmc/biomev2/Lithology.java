package com.github.xandergos.terraindiffusionmc.biomev2;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Macro geological provinces (2,500-4,500 block patches) and their rock strata.
 *
 * <p>Each province has three kinds of band: hard caprock (hardness 0.85-1.0), medium rock
 * (0.50-0.75) and soft matrix (0.20-0.45). {@link LithologySurfacePass} paints the bands onto cliff
 * faces and {@link MountainErosion3D} reads the same hardness so a cliff erodes where its paint is
 * soft. Both call {@link #bandOf}, so the colour and the hardness of a block always agree.</p>
 */
public enum Lithology {
    GRANITE_ANDESITE, KARST_LIMESTONE, RED_SANDSTONE, VOLCANIC_BASALT, SLATE_DEEPSLATE;

    public static final int CAPROCK = 0, MEDIUM = 1, SOFT = 2;
    private static final Lithology[] ALL = values();

    public static Lithology byId(int id) {
        return ALL[Math.floorMod(id, ALL.length)];
    }

    /**
     * Which kind of band the rock at height {@code y} belongs to. {@code wobble} is the low-frequency
     * simplex value (-1..1) at the column, which tilts the strata a few blocks so they do not read
     * as ruler-straight shelves. Bands are 3-7 blocks thick, 20 % caprock, 40 % medium, 40 % soft.
     */
    public static int bandOf(int y, float wobble) {
        int shifted = Math.round(y + 4f * wobble);
        int thick = 3 + (Math.floorDiv(shifted, 21) & 3);          // thickness drifts 3..6 per 21 blocks
        int band = Math.floorDiv(shifted, thick);
        int h = band * 0x9E3779B1;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        int r = (h & 0x7fffffff) % 10;
        return r < 2 ? CAPROCK : r < 6 ? MEDIUM : SOFT;
    }

    /** Hardness score 0.2..1.0 of a band; {@code jitter} (0..1) picks the spot inside the band's range. */
    public static float hardness(int band, float jitter) {
        return switch (band) {
            case CAPROCK -> 0.85f + 0.15f * jitter;
            case MEDIUM -> 0.50f + 0.25f * jitter;
            default -> 0.20f + 0.25f * jitter;
        };
    }

    /** The block a band is painted with; {@code pick} is any per-position hash. */
    public Block block(int band, int pick) {
        Block[] set = Blocks_.TABLE[ordinal()][band];
        return set[Math.floorMod(pick, set.length)];
    }

    /** Block tables, in their own class so the enum itself loads without Minecraft's registries (offline harnesses). */
    private static final class Blocks_ {
        static final Block[][][] TABLE = {
                {{Blocks.GRANITE, Blocks.POLISHED_ANDESITE, Blocks.ANDESITE}, {Blocks.STONE}, {Blocks.COBBLESTONE, Blocks.GRAVEL}},
                {{Blocks.CALCITE, Blocks.SMOOTH_STONE}, {Blocks.DIORITE}, {Blocks.TUFF, Blocks.COBBLESTONE}},
                {{Blocks.TERRACOTTA, Blocks.DYED_TERRACOTTA.pick(DyeColor.RED), Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE)},
                        {Blocks.RED_SANDSTONE}, {Blocks.DRIPSTONE_BLOCK, Blocks.COARSE_DIRT}},
                {{Blocks.BASALT, Blocks.OBSIDIAN}, {Blocks.BLACKSTONE, Blocks.DEEPSLATE}, {Blocks.TUFF, Blocks.GRAVEL}},
                {{Blocks.DEEPSLATE, Blocks.DYED_TERRACOTTA.pick(DyeColor.GRAY)}, {Blocks.TUFF},
                        {Blocks.COBBLED_DEEPSLATE, Blocks.GRAVEL}}};
    }
}
