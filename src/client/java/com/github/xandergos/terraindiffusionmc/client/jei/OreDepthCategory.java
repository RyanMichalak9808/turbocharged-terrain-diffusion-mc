package com.github.xandergos.terraindiffusionmc.client.jei;

import com.github.xandergos.terraindiffusionmc.world.ScaledAltitude;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** JEI page with an ore's depth chart in this Terrain Diffusion world. */
final class OreDepthCategory extends AbstractRecipeCategory<OreProfile> {
    static final IRecipeType<OreProfile> TYPE = IRecipeType.create("terrain-diffusion-mc", "ore_depth", OreProfile.class);

    private static final int WIDTH = 170, HEIGHT = 96;
    private static final int CHART_X = 26, CHART_Y = 24, CHART_W = 140, CHART_H = 42;
    private static final int TEXT = 0xFF404040, BAR = 0xFF5B7FA6, BEST = 0xFFD08A2E, AXIS = 0xFF606060, SEA = 0xFF3F9BD8;

    OreDepthCategory(IGuiHelper gui) {
        super(TYPE, Component.literal("Ore depth in TTD"), gui.createDrawableItemLike(Items.DIAMOND_ORE), WIDTH, HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, OreProfile ore, IFocusGroup focuses) {
        builder.addOutputSlot(1, 2).add(ore.ore()).setStandardSlotBackground();
        builder.addOutputSlot(20, 2).add(ore.deepslateOre()).setStandardSlotBackground();
    }

    @Override
    public void draw(OreProfile ore, IRecipeSlotsView slots, GuiGraphicsExtractor g, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        int[] best = ore.best();
        g.text(font, "Best: Y " + best[0] + " to " + best[1], 44, 1, TEXT, false);
        int[] any = ore.found();
        g.text(font, "Found: Y " + any[0] + " to " + any[1], 44, 11, TEXT, false);

        float max = ore.highest();
        int bottom = CHART_Y + CHART_H;
        for (int px = 0; px < CHART_W; px++) {
            int i = index(ore, px);
            int h = max == 0 ? 0 : Math.round(ore.share()[i] / max * CHART_H);
            int y = ore.minY() + i * ore.step();
            if (h > 0) g.fill(CHART_X + px, bottom - h, CHART_X + px + 1, bottom, y >= best[0] && y <= best[1] ? BEST : BAR);
        }
        int top = ore.minY() + ore.share().length * ore.step();
        int sea = CHART_X + (ScaledAltitude.SEA_LEVEL - ore.minY()) * CHART_W / (top - ore.minY());
        g.fill(sea, CHART_Y, sea + 1, bottom, SEA);
        g.fill(CHART_X - 1, CHART_Y, CHART_X, bottom + 1, AXIS);
        g.fill(CHART_X - 1, bottom, CHART_X + CHART_W, bottom + 1, AXIS);

        String scale = share(max);
        g.text(font, scale, CHART_X - 3 - font.width(scale), CHART_Y, TEXT, false);
        g.text(font, String.valueOf(ore.minY()), CHART_X - 1, bottom + 3, TEXT, false);
        String high = String.valueOf(top);
        g.text(font, high, CHART_X + CHART_W - font.width(high), bottom + 3, TEXT, false);
        String level = "sea";
        g.text(font, level, sea - font.width(level) / 2, bottom + 3, SEA, false);
        g.text(font, "Ores per 1,000 blocks of rock", 1, bottom + 15, TEXT, false);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, OreProfile ore, IRecipeSlotsView slots, double mouseX, double mouseY) {
        int px = (int) Math.floor(mouseX) - CHART_X;
        if (px < 0 || px >= CHART_W || mouseY < CHART_Y || mouseY > CHART_Y + CHART_H) return;
        int i = index(ore, px);
        int y = ore.minY() + i * ore.step();
        tooltip.add(Component.literal("Y " + y + " to " + (y + ore.step() - 1) + ": " + share(ore.share()[i]) + " per 1,000"));
        tooltip.add(Component.literal("Default settings, motherlodes not counted"));
    }

    private static int index(OreProfile ore, int px) {
        return px * ore.share().length / CHART_W;
    }

    private static String share(float v) {
        return String.format(Locale.ROOT, v >= 9.95f ? "%.0f" : v >= 0.1f || v == 0 ? "%.1f" : "%.2f", v);
    }
}
