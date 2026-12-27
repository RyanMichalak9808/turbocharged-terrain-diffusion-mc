package com.github.xandergos.terraindiffusionmc.compat.compass;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Writes search progress onto a compass, in the component the compass mod's own HUD reads. */
public final class CompassItems {
    private static final int RADIUS_STEP = 250;

    private CompassItems() {
    }

    /** A limit from Explorer's Compass's own config, so its settings keep working. */
    public static int explorersLimit(String field, int fallback) {
        try {
            return Class.forName("com.chaosthedude.explorerscompass.config.ExplorersCompassConfig").getField(field).getInt(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return fallback;
        }
    }

    @SuppressWarnings("unchecked")
    public static void showRadius(ItemStack stack, String modId, int radius) {
        if (stack.isEmpty()) return;
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(
                Identifier.fromNamespaceAndPath(modId, "search_radius"));
        if (type == null || !(stack.get(type) instanceof Integer shown)) return;
        int rounded = radius / RADIUS_STEP * RADIUS_STEP;
        // Each change is sent to the client, so only whole steps are written.
        if (rounded != shown) stack.set((DataComponentType<Integer>) type, rounded);
    }
}
