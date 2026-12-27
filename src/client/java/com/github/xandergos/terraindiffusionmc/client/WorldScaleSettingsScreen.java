package com.github.xandergos.terraindiffusionmc.client;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.world.BiomeCompression;
import com.github.xandergos.terraindiffusionmc.world.WorldCompression;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleManager;
import com.github.xandergos.terraindiffusionmc.world.WorldScaleSelectionState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Create World > World > Customize screen for Terrain Diffusion worlds: world scale, biome
 * compression on/off and the scrunch factor. The choice is handed to the integrated server through
 * {@link WorldScaleSelectionState} and stored in the world, so it never changes after creation.
 * Dedicated servers get the same settings from {@code level-type} and the
 * {@code worldgen.compress_biomes} / {@code worldgen.biome_scrunch} config keys.
 */
public final class WorldScaleSettingsScreen extends Screen {
    private static final String MOD_ID = "terrain-diffusion-mc";
    private static final int LABEL_WIDTH = 110;
    private static final int CONTROL_WIDTH = 150;
    private static final int BUTTON_WIDTH = 80;
    private static final int ROW_HEIGHT = 24;
    private static final List<Integer> SCALES = List.of(1, 2, 3, 4, 5, 6);

    private final Screen parentScreen;
    private int scale;
    private boolean compress;
    private boolean erosion;
    private boolean miningStrata;
    private boolean shaftTowers;
    /** Biome layout: true = the biome mods' own table replaces the classifier. */
    private boolean modLayout;
    private float scrunch;
    /** True once the player moved the slider; until then it follows the recommendation for the scale. */
    private boolean scrunchTouched;
    private ScrunchSlider slider;
    private CycleButton<Integer> worldFactorButton;
    private Button recommendButton;
    private StringWidget infoLine1;
    private StringWidget infoLine2;
    private StringWidget worldLine;
    /** World compression: on/off and the chosen horizontal scale (blocks per terrain pixel). */
    private boolean compressWorld;
    private int horizontal;
    private boolean horizontalTouched;

    /** Height reserved at the bottom for the info lines and the Done/Cancel buttons. */
    private static final int FOOTER_HEIGHT = 62;
    private final List<AbstractWidget> scrollWidgets = new java.util.ArrayList<>();
    private final List<Integer> scrollBase = new java.util.ArrayList<>();
    private int scroll;
    private int maxScroll;
    private int contentHeight;
    private int viewTop;
    private int viewBottom;
    private int viewShift;

    public WorldScaleSettingsScreen(Screen parentScreen) {
        super(Component.translatable("terrain-diffusion-mc.world_settings.title"));
        this.parentScreen = parentScreen;
        this.scale = WorldScaleSelectionState.getPendingScaleOrDefault();
        Integer pendingH = WorldScaleSelectionState.peekPendingHorizontal();
        if (pendingH != null) {
            this.compressWorld = pendingH < scale;
            this.horizontal = compressWorld ? pendingH : WorldCompression.recommendedHorizontal(scale);
            this.horizontalTouched = compressWorld && pendingH != WorldCompression.recommendedHorizontal(scale);
        } else {
            this.compressWorld = TerrainDiffusionConfig.newWorldCompressWorld() && scale > 1;
            double configured = TerrainDiffusionConfig.newWorldCompression();
            this.horizontalTouched = configured > 1.0;
            this.horizontal = WorldCompression.horizontalForFactor(scale, configured > 1.0 ? configured : 0);
        }
        if (horizontal >= scale) horizontal = WorldCompression.recommendedHorizontal(scale);
        WorldScaleSelectionState.StyleChoice style = WorldScaleSelectionState.peekPendingStyle();
        this.erosion = style != null ? style.erosion() : TerrainDiffusionConfig.erosionEnabled();
        this.miningStrata = style != null ? style.miningStrata() : TerrainDiffusionConfig.newWorldMiningStrata();
        this.shaftTowers = style != null ? style.shaftTowers() : TerrainDiffusionConfig.shaftTowersEnabled();
        Boolean pendingLayout = WorldScaleSelectionState.peekPendingModLayout();
        this.modLayout = pendingLayout != null ? pendingLayout : TerrainDiffusionConfig.newWorldModLayout();
        WorldScaleSelectionState.BiomeChoice pending = WorldScaleSelectionState.peekPendingBiomes();
        if (pending != null) {
            this.compress = pending.compress();
            this.scrunch = pending.scrunch();
            this.scrunchTouched = pending.scrunch() != BiomeCompression.recommendedFactor(effectiveHorizontal());
        } else {
            this.compress = TerrainDiffusionConfig.newWorldCompressBiomes();
            double configured = TerrainDiffusionConfig.newWorldBiomeScrunch();
            this.scrunchTouched = configured >= BiomeCompression.MIN_FACTOR;
            this.scrunch = scrunchTouched ? BiomeCompression.clampFactor(configured) : BiomeCompression.recommendedFactor(effectiveHorizontal());
        }
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int left = cx - (LABEL_WIDTH + CONTROL_WIDTH + 8) / 2;
        int x = left + LABEL_WIDTH + 8;
        scrollWidgets.clear();
        scrollBase.clear();
        viewTop = 34;
        viewBottom = Math.max(viewTop + 20, this.height - FOOTER_HEIGHT);
        int y = viewTop;

        addCentered(this.title.copy().withStyle(ChatFormatting.WHITE), cx, 20);

        addLabel("World Scale", left, y);
        CycleButton<Integer> scaleButton = CycleButton.builder(this::scaleText, scale)
                .withValues(SCALES)
                .displayOnlyValue()
                .create(x, y, CONTROL_WIDTH, 20, Component.literal("World Scale"), (b, v) -> onScaleChanged(v));
        scaleButton.setTooltip(Tooltip.create(Component.literal(
                "Blocks per terrain pixel. Higher = bigger, taller terrain (mountains up to ~"
                        + "590 blocks at scale 2). Scale 2 is the default.")));
        row(scaleButton);
        y += ROW_HEIGHT;

        addLabel("Compress World", left, y);
        CycleButton<Boolean> worldButton = CycleButton.onOffBuilder(compressWorld && scale > 1)
                .displayOnlyValue()
                .create(x, y, CONTROL_WIDTH, 20, Component.literal("Compress World"), (b, v) -> {
                    compressWorld = v;
                    followRecommendedScrunch();
                    refresh();
                });
        worldButton.setTooltip(Tooltip.create(Component.literal(scale <= 1
                ? "Scale 1 is already as compact as the terrain model goes. Pick a bigger scale to compress it."
                : "Squeezes the terrain sideways. Mountains keep the height of your world scale but get "
                        + "narrower and steeper, and valleys, coasts and biomes come closer together.")));
        worldButton.active = scale > 1;
        row(worldButton);
        y += ROW_HEIGHT;

        addLabel("World Compression", left, y);
        List<Integer> hs = new java.util.ArrayList<>(WorldCompression.horizontalOptions(scale));
        hs.remove(Integer.valueOf(scale));
        if (hs.isEmpty()) hs.add(1);
        if (!hs.contains(horizontal)) horizontal = hs.get(0);
        worldFactorButton = CycleButton.builder((Integer h) -> Component.literal(
                        WorldCompression.format(scale, h) + "x"
                                + (h == WorldCompression.recommendedHorizontal(scale) ? " (recommended)" : "")), horizontal)
                .withValues(hs)
                .displayOnlyValue()
                .create(x, y, CONTROL_WIDTH, 20, Component.literal("World Compression"), (b, v) -> {
                    horizontal = v;
                    horizontalTouched = true;
                    followRecommendedScrunch();
                    refresh();
                });
        worldFactorButton.setTooltip(Tooltip.create(Component.literal(
                "How many times narrower the terrain gets. Slopes get that many times steeper; heights don't "
                        + "change. The choices are your scale divided by a whole number, so the terrain is drawn "
                        + "exactly like a smaller world scale with this scale's heights.")));
        row(worldFactorButton);
        y += ROW_HEIGHT;

        addLabel("Compress Biomes", left, y);
        CycleButton<Boolean> compressButton = CycleButton.onOffBuilder(compress)
                .displayOnlyValue()
                .create(x, y, CONTROL_WIDTH, 20, Component.literal("Compress Biomes"), (b, v) -> {
                    compress = v;
                    refresh();
                });
        compressButton.setTooltip(Tooltip.create(Component.literal(
                "Shrinks biome patches so you meet more biomes without exploring huge areas. "
                        + "Only the climate and biome layout are scrunched: mountains, heights and slopes "
                        + "stay exactly as the world scale makes them.")));
        row(compressButton);
        y += ROW_HEIGHT;

        addLabel("Scrunch Factor", left, y);
        slider = new ScrunchSlider(x, y, CONTROL_WIDTH - 24, 20);
        slider.setTooltip(Tooltip.create(Component.literal(
                "How many times smaller biomes get (1-6). 3 means each biome is about a third as wide, "
                        + "so roughly 9x as many biomes fit in the same area. Above the recommendation biomes "
                        + "turn patchy and stop lining up with the land under them.")));
        row(slider);
        recommendButton = Button.builder(Component.literal("R"), b -> {
                    scrunchTouched = false;
                    scrunch = BiomeCompression.recommendedFactor(effectiveHorizontal());
                    slider.sync();
                    refresh();
                })
                .bounds(x + CONTROL_WIDTH - 20, y, 20, 20)
                .tooltip(Tooltip.create(Component.literal("Use the recommended factor for this world scale.")))
                .build();
        row(recommendButton);
        y += ROW_HEIGHT;

        addLabel("Biome Layout", left, y);
        CycleButton<Boolean> layoutButton = CycleButton.booleanBuilder(
                        Component.literal("Biome mods replace"), Component.literal("TTD + mods blended"), modLayout)
                .displayOnlyValue()
                .create(x, y, CONTROL_WIDTH, 20, Component.literal("Biome Layout"), (b, v) -> modLayout = v);
        layoutButton.setTooltip(Tooltip.create(Component.literal(
                "TTD + mods blended: TTD's biome classifier decides, and Terralith / Biomes O' Plenty biomes grow in the "
                        + "zones that suit them. Biome mods replace: Terralith / Biomes O' Plenty place every biome with "
                        + "their own layout, on TTD terrain. Without those mods, the second option uses vanilla's layout.")));
        row(layoutButton);
        y += ROW_HEIGHT;

        addLabel("Mountain Erosion", left, y);
        CycleButton<Boolean> erosionButton = CycleButton.onOffBuilder(erosion)
                .displayOnlyValue()
                .create(x, y, CONTROL_WIDTH, 20, Component.literal("Mountain Erosion"), (b, v) -> erosion = v);
        erosionButton.setTooltip(Tooltip.create(Component.literal(
                "3D erosion on steep mountains: overhangs, couloirs, natural arches and karst sinkholes. "
                        + "Off gives smooth heightmap mountains. Needs the Biome Classifier V2 (on by default).")));
        row(erosionButton);
        y += ROW_HEIGHT;

        addLabel("Caves", left, y);
        CycleButton<Boolean> cavesButton = CycleButton.booleanBuilder(
                        Component.literal("Mining strata"), Component.literal("Classic"), miningStrata)
                .displayOnlyValue()
                .create(x, y, CONTROL_WIDTH, 20, Component.literal("Caves"), (b, v) -> miningStrata = v);
        cavesButton.setTooltip(Tooltip.create(Component.literal(
                "Mining strata: a solid crust under the surface for branch and strip mining, with "
                        + "alpine ores, cliff scaffolding and mineshaft towers. Classic: the caverns from before "
                        + "the mining strata, with no crust shelf and no towers.")));
        row(cavesButton);
        y += ROW_HEIGHT;

        addLabel("Mineshaft Towers", left, y);
        CycleButton<Boolean> towersButton = CycleButton.onOffBuilder(shaftTowers)
                .displayOnlyValue()
                .create(x, y, CONTROL_WIDTH, 20, Component.literal("Mineshaft Towers"), (b, v) -> shaftTowers = v);
        towersButton.setTooltip(Tooltip.create(Component.literal(
                "13x13 shaft towers with an elevator-like Hoist Bell, guards and a rail incline, from a surface "
                        + "headframe down to the deep caverns. Work with either cave style.")));
        row(towersButton);
        y += ROW_HEIGHT;
        contentHeight = y - viewTop;
        maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        int shift = maxScroll == 0 ? Math.min(8, (viewBottom - viewTop - contentHeight) / 2) : 0;
        viewShift = shift;
        applyScroll();

        // Footer: pinned to the bottom so Done and Cancel stay on screen at any window size or GUI scale.
        int fy = this.height - FOOTER_HEIGHT + 4;
        worldLine = new StringWidget(0, fy, this.width, 9, Component.empty(), this.font);
        infoLine1 = new StringWidget(0, fy + 11, this.width, 9, Component.empty(), this.font);
        infoLine2 = new StringWidget(0, fy + 22, this.width, 9, Component.empty(), this.font);
        addRenderableWidget(worldLine);
        addRenderableWidget(infoLine1);
        addRenderableWidget(infoLine2);
        int by = this.height - 26;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onDonePressed())
                .bounds(cx - BUTTON_WIDTH - 5, by, BUTTON_WIDTH, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(cx + 5, by, BUTTON_WIDTH, 20)
                .build());
        refresh();
    }

    private Component scaleText(Integer value) {
        return Component.literal(value == WorldScaleManager.DEFAULT_SCALE ? value + " (default)" : value.toString());
    }

    private void onScaleChanged(int value) {
        scale = value;
        if (!horizontalTouched || horizontal >= scale) horizontal = WorldCompression.recommendedHorizontal(scale);
        if (scale <= 1) compressWorld = false;
        followRecommendedScrunch();
        rebuildWidgets();
    }

    /** Blocks per terrain pixel the world will use. */
    private int effectiveHorizontal() {
        return compressWorld && scale > 1 && horizontal < scale ? horizontal : scale;
    }

    private void followRecommendedScrunch() {
        if (!scrunchTouched) {
            scrunch = BiomeCompression.recommendedFactor(effectiveHorizontal());
            if (slider != null) slider.sync();
        }
    }

    /** Updates the slider state and the two explanation lines. */
    private void refresh() {
        slider.active = compress;
        recommendButton.active = compress;
        worldFactorButton.active = compressWorld && scale > 1;
        slider.sync();
        int h = effectiveHorizontal();
        Component wl;
        if (h >= scale) {
            wl = Component.literal("Terrain at natural size for scale " + scale + ".").withStyle(ChatFormatting.GRAY);
        } else {
            String f = WorldCompression.format(scale, h);
            wl = Component.literal("Terrain " + f + "x narrower, slopes " + f + "x steeper, same heights (scale "
                    + h + " layout).").withStyle(scale / (float) h > 2.5f ? ChatFormatting.GOLD : ChatFormatting.GRAY);
        }
        setCentered(worldLine, wl);
        float recommended = BiomeCompression.recommendedFactor(effectiveHorizontal());
        Component line1;
        Component line2;
        if (!compress) {
            line1 = Component.literal("Biomes at natural size for this terrain.").withStyle(ChatFormatting.GRAY);
            line2 = Component.literal("Turn on Compress Biomes to fit more biomes in a small area.").withStyle(ChatFormatting.DARK_GRAY);
        } else {
            int area = Math.round(scrunch * scrunch);
            line1 = Component.literal("Biomes " + BiomeCompression.format(scrunch) + "x narrower, about "
                    + area + "x as many per area. Terrain unchanged.").withStyle(ChatFormatting.GRAY);
            if (scrunch > recommended + 1.0f) {
                line2 = Component.literal("Above the recommended " + BiomeCompression.format(recommended)
                        + ": expect patchy biomes that ignore the terrain.").withStyle(ChatFormatting.GOLD);
            } else {
                line2 = Component.literal("Recommended here: " + BiomeCompression.format(recommended)
                        + "x").withStyle(ChatFormatting.DARK_GRAY);
            }
        }
        setCentered(infoLine1, line1);
        setCentered(infoLine2, line2);
    }

    private void setCentered(StringWidget widget, Component text) {
        int w = this.font.width(text);
        widget.setMessage(text);
        widget.setX(this.width / 2 - w / 2);
        widget.setWidth(w);
    }

    private void addLabel(String text, int x, int y) {
        row(new StringWidget(x, y + 6, LABEL_WIDTH, 9, Component.literal(text), this.font));
    }

    /** Adds a widget that scrolls with the option list. */
    private <T extends AbstractWidget> T row(T widget) {
        addRenderableWidget(widget);
        scrollWidgets.add(widget);
        scrollBase.add(widget.getY());
        return widget;
    }

    /** Moves every scrolling widget to its offset and hides those not fully inside the list area. */
    private void applyScroll() {
        for (int i = 0; i < scrollWidgets.size(); i++) {
            AbstractWidget w = scrollWidgets.get(i);
            int y = scrollBase.get(i) - scroll + viewShift;
            w.setY(y);
            w.visible = y >= viewTop && y + w.getHeight() <= viewBottom;
        }
    }

    private void scrollTo(int target) {
        int next = Math.max(0, Math.min(target, maxScroll));
        if (next != scroll) {
            scroll = next;
            applyScroll();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll > 0 && scrollY != 0) {
            scrollTo(scroll - (int) Math.signum(scrollY) * ROW_HEIGHT);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (maxScroll > 0) {
            int key = event.key();
            if (key == 267 /* Page Down */) { scrollTo(scroll + 3 * ROW_HEIGHT); return true; }
            if (key == 266 /* Page Up */) { scrollTo(scroll - 3 * ROW_HEIGHT); return true; }
        }
        return super.keyPressed(event);
    }

    private void addCentered(Component text, int centerX, int y) {
        int textWidth = this.font.width(text);
        addRenderableWidget(new StringWidget(centerX - textWidth / 2, y, textWidth, 9, text, this.font));
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreenAndShow(parentScreen);
        }
    }

    /** Stores the choice as the pending world-creation values and returns to Create World. */
    private void onDonePressed() {
        applyWorldHeightForScale(scale);
        WorldScaleSelectionState.setPendingScale(scale);
        WorldScaleSelectionState.setPendingHorizontal(effectiveHorizontal());
        WorldScaleSelectionState.setPendingBiomes(compress, scrunch);
        WorldScaleSelectionState.setPendingStyle(erosion, miningStrata, shaftTowers);
        WorldScaleSelectionState.setPendingModLayout(modLayout);
        onClose();
    }

    /** Slider over 1-6 in steps of 0.5. */
    private final class ScrunchSlider extends AbstractSliderButton {
        private static final double RANGE = BiomeCompression.MAX_FACTOR - BiomeCompression.MIN_FACTOR;

        ScrunchSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), (scrunch - BiomeCompression.MIN_FACTOR) / RANGE);
            updateMessage();
        }

        /** Moves the handle to the screen's current factor. */
        void sync() {
            this.value = (scrunch - BiomeCompression.MIN_FACTOR) / RANGE;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            String suffix = scrunch == BiomeCompression.recommendedFactor(effectiveHorizontal()) ? " (recommended)" : "";
            setMessage(Component.literal("Scrunch: " + BiomeCompression.format(scrunch) + "x" + suffix));
        }

        @Override
        protected void applyValue() {
            float next = BiomeCompression.clampFactor(BiomeCompression.MIN_FACTOR + this.value * RANGE);
            if (next != scrunch) {
                scrunch = next;
                scrunchTouched = true;
                refresh();
            }
        }
    }

    /**
     * Applies a pre-registered dimension type variant for the chosen scale.
     */
    private void applyWorldHeightForScale(int selectedScale) {
        if (!(parentScreen instanceof CreateWorldScreen createWorldScreen)) {
            return;
        }

        createWorldScreen.getUiState().updateDimensions((registryAccess, selectedDimensions) -> {
            WorldDimensions updatedDimensions =
                    updateOverworldDimensionType(registryAccess.lookupOrThrow(Registries.DIMENSION_TYPE),
                            selectedDimensions, selectedScale);
            return updatedDimensions == null ? selectedDimensions : updatedDimensions;
        });
    }

    /**
     * Replaces only the overworld dimension type entry with the scale-specific pre-registered one.
     */
    private WorldDimensions updateOverworldDimensionType(
            Registry<DimensionType> dimensionTypeRegistry,
            WorldDimensions selectedDimensions,
            int selectedScale
    ) {
        LevelStem overworldOptions = selectedDimensions.get(LevelStem.OVERWORLD).orElse(null);
        if (overworldOptions == null) {
            return null;
        }

        Identifier dimensionTypeId = Identifier.fromNamespaceAndPath(MOD_ID, "terrain_diffusion_scale_" + selectedScale);
        Holder.Reference<DimensionType> selectedDimensionTypeEntry = dimensionTypeRegistry.get(dimensionTypeId).orElse(null);
        if (selectedDimensionTypeEntry == null) {
            return null;
        }

        LevelStem updatedOverworldOptions = new LevelStem(
                selectedDimensionTypeEntry,
                overworldOptions.generator()
        );

        Map<ResourceKey<LevelStem>, LevelStem> updatedDimensionMap =
                new HashMap<>(selectedDimensions.dimensions());
        updatedDimensionMap.put(LevelStem.OVERWORLD, updatedOverworldOptions);
        return new WorldDimensions(updatedDimensionMap);
    }
}
