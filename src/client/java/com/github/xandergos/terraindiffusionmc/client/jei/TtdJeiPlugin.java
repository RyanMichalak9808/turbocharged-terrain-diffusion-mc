package com.github.xandergos.terraindiffusionmc.client.jei;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/** Adds the ore depth page to JEI. JEI finds it through the {@code jei_mod_plugin} entry point. */
@JeiPlugin
public final class TtdJeiPlugin implements IModPlugin {
    private static final Logger LOG = LoggerFactory.getLogger(TtdJeiPlugin.class);

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new OreDepthCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        Integer minY = terrainDiffusionFloor();
        if (minY == null) return;
        try {
            registration.addRecipes(OreDepthCategory.TYPE, OreProfile.forWorld(minY));
        } catch (IOException | RuntimeException e) {
            LOG.warn("Terrain Diffusion's ore page in JEI is not available", e);
        }
    }

    /** The lowest block of this world if Terrain Diffusion made its Overworld, else null. */
    static Integer terrainDiffusionFloor() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel here = mc.level;
        // In single player the Overworld is known even when the player logs in from another dimension.
        Level overworld = mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().overworld()
                : here != null && here.dimension() == Level.OVERWORLD ? here : null;
        if (overworld == null) return null;
        boolean ours = overworld.dimensionTypeRegistration().unwrapKey()
                .filter(key -> key.identifier().getNamespace().equals(TerrainDiffusionMc.MOD_ID)).isPresent();
        return ours ? overworld.getMinY() : null;
    }
}
