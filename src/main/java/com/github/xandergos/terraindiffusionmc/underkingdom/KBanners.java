package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/** The Underkingdom's heraldry: one design per base colour, painted onto the placed banner. */
final class KBanners {
    private KBanners() {
    }

    /** Pattern and dye pairs, bottom layer first. */
    private static Object[] design(DyeColor base) {
        return switch (base) {
            // the Forge-Sun over the anvil flames
            case BLACK -> new Object[]{"gradient_up", DyeColor.RED, "triangles_bottom", DyeColor.ORANGE, "circle", DyeColor.YELLOW, "flower", DyeColor.ORANGE, "border", DyeColor.GRAY};
            // the crown of the keep
            case RED -> new Object[]{"half_horizontal_bottom", DyeColor.BLACK, "rhombus", DyeColor.YELLOW, "stripe_center", DyeColor.RED, "triangles_top", DyeColor.YELLOW, "curly_border", DyeColor.BLACK};
            // sunset standard
            case ORANGE -> new Object[]{"gradient", DyeColor.RED, "straight_cross", DyeColor.BLACK, "circle", DyeColor.YELLOW, "curly_border", DyeColor.BLACK};
            // the wall guard
            default -> new Object[]{"bricks", DyeColor.BLACK, "stripe_center", DyeColor.ORANGE, "skull", DyeColor.WHITE, "border", DyeColor.BLACK};
        };
    }

    static void paint(WorldGenLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BannerBlockEntity banner)) return;
        HolderGetter<BannerPattern> patterns = level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        BannerPatternLayers.Builder layers = new BannerPatternLayers.Builder();
        Object[] d = design(banner.getBaseColor());
        for (int i = 0; i < d.length; i += 2) {
            layers.addIfRegistered(patterns, ResourceKey.create(Registries.BANNER_PATTERN, Identifier.withDefaultNamespace((String) d[i])), (DyeColor) d[i + 1]);
        }
        ItemStack stack = new ItemStack(level.getBlockState(pos).getBlock());
        stack.set(DataComponents.BANNER_PATTERNS, layers.build());
        banner.applyComponentsFromItemStack(stack);
    }
}
