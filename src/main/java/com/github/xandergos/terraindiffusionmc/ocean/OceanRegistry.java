package com.github.xandergos.terraindiffusionmc.ocean;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Registers the ocean structure types (3.12.0). */
public final class OceanRegistry {
    public static StructureType<FleetGraveyardStructure> FLEET_GRAVEYARD;

    private OceanRegistry() {
    }

    public static void register() {
        FLEET_GRAVEYARD = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
                Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "fleet_graveyard"), () -> FleetGraveyardStructure.CODEC);
    }
}
