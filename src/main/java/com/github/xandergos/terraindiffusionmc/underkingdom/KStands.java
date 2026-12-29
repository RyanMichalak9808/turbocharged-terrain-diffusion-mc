package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.level.WorldGenLevel;

/** Suits of armor on stands: plain ones for the garrison, and in the royal vault the suits that eight great warriors wore. */
final class KStands {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};

    /** The name of a suit, its trim (pattern and material) and the weapon it holds. */
    private record Suit(String name, String base, String pattern, String metal, String weapon, KLegend.Arm arm) {
    }

    private static final Suit[] ROYAL = {
            new Suit("Halvard's", "netherite", "wayfinder", "copper", "mace", KLegend.Arm.MOUNTAINFALL),
            new Suit("Aldric's", "netherite", "silence", "redstone", "netherite_sword", KLegend.Arm.LAST_SILENCE),
            new Suit("Maera's", "diamond", "bolt", "netherite", "trident", KLegend.Arm.UNDERTOW),
            new Suit("Brand's", "netherite", "ward", "amethyst", "netherite_axe", KLegend.Arm.EMBERFELL),
            new Suit("Ysmay's", "diamond", "spire", "gold", "bow", KLegend.Arm.DAWNKEEPER),
            new Suit("Torvald's", "netherite", "rib", "lapis", "netherite_pickaxe", KLegend.Arm.STONEBREAKER),
            new Suit("Edda's", "diamond", "vex", "quartz", "crossbow", KLegend.Arm.WINTERFANG),
            new Suit("Corwin's", "netherite", "eye", "emerald", "netherite_spear", KLegend.Arm.KINGSREACH)};

    private KStands() {
    }

    /** {@code kind} is a material or "royal", then the direction it faces, then the number of the royal suit and its kingdom. */
    static void place(WorldGenLevel level, BlockPos pos, String kind) {
        String[] k = kind.split(":");
        ArmorStand stand = EntityTypes.ARMOR_STAND.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (stand == null) return;
        stand.setShowArms(true);
        stand.setNoBasePlate(true);
        boolean royal = k[0].equals("royal");
        Suit suit = royal ? ROYAL[Integer.parseInt(k[2]) % ROYAL.length] : null;
        for (int i = 0; i < 4; i++) {
            ItemStack piece = item((royal ? suit.base : k[0]) + "_" + PIECES[i]);
            if (royal) {
                piece.set(DataComponents.CUSTOM_NAME, Component.literal(suit.name + " " + Character.toUpperCase(PIECES[i].charAt(0)) + PIECES[i].substring(1)).withStyle(net.minecraft.ChatFormatting.GOLD));
                enchant(level, piece, "protection", 4);
                enchant(level, piece, "unbreaking", 3);
                enchant(level, piece, "mending", 1);
                if (i == 0) {
                    enchant(level, piece, "respiration", 3);
                    enchant(level, piece, "aqua_affinity", 1);
                } else if (i == 1) enchant(level, piece, "thorns", 3);
                else if (i == 2) enchant(level, piece, "swift_sneak", 3);
                else {
                    enchant(level, piece, "feather_falling", 4);
                    enchant(level, piece, "depth_strider", 3);
                }
                var materials = level.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).get(ResourceKey.create(Registries.TRIM_MATERIAL, Identifier.withDefaultNamespace(suit.metal)));
                var patterns = level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).get(ResourceKey.create(Registries.TRIM_PATTERN, Identifier.withDefaultNamespace(suit.pattern)));
                if (materials.isPresent() && patterns.isPresent()) piece.set(DataComponents.TRIM, new ArmorTrim(materials.get(), patterns.get()));
            }
            stand.setItemSlot(SLOTS[i], piece);
        }
        ItemStack weapon = item(royal ? suit.weapon : k[0] + "_sword");
        if (royal) {
            KLegend.forge(weapon, suit.arm, KHistory.owner(suit.name));
            String own = suit.weapon;
            if (own.endsWith("pickaxe")) {
                enchant(level, weapon, "efficiency", 8);
                enchant(level, weapon, "fortune", 3);
            } else if (own.equals("bow")) {
                enchant(level, weapon, "power", 5);
                enchant(level, weapon, "punch", 2);
                enchant(level, weapon, "flame", 1);
                enchant(level, weapon, "infinity", 1);
            } else if (own.equals("crossbow")) {
                // the highest level that still loads: the string is drawn at once
                enchant(level, weapon, "quick_charge", 5);
                enchant(level, weapon, "multishot", 1);
            } else if (own.equals("trident")) {
                enchant(level, weapon, "impaling", 5);
                enchant(level, weapon, "loyalty", 3);
            } else if (own.equals("mace")) {
                enchant(level, weapon, "density", 5);
                enchant(level, weapon, "wind_burst", 3);
                ItemStack shield = item("shield");
                KLegend.forge(shield, KLegend.Arm.WALLKEEPER, KHistory.owner(suit.name));
                shield.set(DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.ORANGE);
                stand.setItemSlot(EquipmentSlot.OFFHAND, shield);
            } else {
                enchant(level, weapon, "sharpness", 5);
                if (!own.endsWith("axe")) enchant(level, weapon, "looting", 3);
            }
        } else stand.setItemSlot(EquipmentSlot.OFFHAND, item("shield"));
        stand.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        if (royal) KClaims.mark(stand, k.length > 3 ? k[3] : "");
        stand.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Float.parseFloat(k[1]), 0f);
        level.addFreshEntity(stand);
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)));
    }

    private static void enchant(WorldGenLevel level, ItemStack stack, String id, int strength) {
        level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace(id)))
                .ifPresent((Holder<Enchantment> h) -> stack.enchant(h, strength));
    }
}
