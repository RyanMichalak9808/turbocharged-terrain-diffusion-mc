package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.TreeMap;

/**
 * Supplies the way a quartermaster keeps them: every chest holds one kind of thing, sorted, in full stacks, with its name on
 * a sign. Only what an army uses up every day, nothing precious.
 */
final class KStock {
    /** What a kind of chest holds from the first slot to the last: an item, and after an x how many slots of it. */
    private static final Map<String, String> KINDS = new TreeMap<>(Map.ofEntries(
            Map.entry("bread", "bread x18,cooked_beef x9"), Map.entry("meat", "cooked_beef x9,cooked_porkchop x9,cooked_mutton x9"),
            Map.entry("fish", "cooked_cod x14,cooked_salmon x13"), Map.entry("roots", "baked_potato x12,carrot x9,beetroot x6"),
            Map.entry("fruit", "apple x12,sweet_berries x9,melon_slice x6"), Map.entry("grain", "hay_block x9,wheat x18"),
            Map.entry("swords", "iron_sword x18,stone_sword x9"), Map.entry("axes", "iron_axe x18,stone_axe x9"),
            Map.entry("spears", "iron_spear x18,stone_spear x9"), Map.entry("shields", "shield x27"),
            Map.entry("helmets", "iron_helmet x18,chainmail_helmet x9"), Map.entry("plates", "iron_chestplate x18,chainmail_chestplate x9"),
            Map.entry("greaves", "iron_leggings x18,chainmail_leggings x9"), Map.entry("boots", "iron_boots x18,chainmail_boots x9"),
            Map.entry("bows", "bow x18,crossbow x9"), Map.entry("arrows", "arrow x27"), Map.entry("bolts", "arrow x18,spectral_arrow x9"),
            Map.entry("fletching", "stick x9,feather x9,flint x9"), Map.entry("picks", "iron_pickaxe x18,stone_pickaxe x9"),
            Map.entry("shovels", "iron_shovel x18,shears x4,flint_and_steel x5"), Map.entry("torches", "torch x27"),
            Map.entry("lanterns", "lantern x18,soul_lantern x9"), Map.entry("coal", "coal x18,charcoal x9"),
            Map.entry("iron", "iron_ingot x9,iron_nugget x9,copper_ingot x9"), Map.entry("chains", "iron_chain x14,iron_bars x13"),
            Map.entry("stone", "cobbled_deepslate x14,deepslate_bricks x13"), Map.entry("bricks", "polished_blackstone_bricks x14,tuff_bricks x13"),
            Map.entry("timber", "dark_oak_log x9,spruce_log x9,dark_oak_planks x9"), Map.entry("ladders", "ladder x14,scaffolding x13"),
            Map.entry("glass", "glass x14,glass_pane x13"), Map.entry("leather", "leather x14,rabbit_hide x5,string x8"),
            Map.entry("cloth", "white_wool x9,red_wool x9,black_wool x9"), Map.entry("saddles", "saddle x9,lead x9,iron_horse_armor x9"),
            Map.entry("bandages", "paper x9,string x9,honey_bottle x9"), Map.entry("herbs", "glow_berries x9,brown_mushroom x9,sugar x9"),
            Map.entry("powder", "gunpowder x14,sand x13"), Map.entry("rope", "string x14,lead x13"), Map.entry("paper", "paper x14,book x7,feather x6"),
            Map.entry("candles", "candle x14,honeycomb x13"), Map.entry("buckets", "bucket x14,cauldron x4,bowl x9"),
            // one soldier's own things
            Map.entry("kit", "bread x2,torch x1,iron_sword x1,shield x1,iron_helmet x1,iron_boots x1,arrow x2,bow x1")));

    private KStock() {
    }

    /** Fills a chest with a kind; "bread/3" is a third of it. */
    static void fill(Container box, String kind, RandomSource rnd) {
        int cut = kind.indexOf('/'), share = cut < 0 ? 1 : kind.charAt(cut + 1) - '0';
        String spec = KINDS.get(cut < 0 ? kind : kind.substring(0, cut));
        if (spec == null) return;
        int slot = 0;
        for (String part : spec.split(",")) {
            int x = part.lastIndexOf(" x");
            var item = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(part.substring(0, x)));
            for (int n = Math.ceilDiv(Integer.parseInt(part.substring(x + 2)), share); n > 0 && slot < box.getContainerSize(); n--) {
                ItemStack stack = new ItemStack(item);
                stack.setCount(kind.equals("kit") ? Math.min(stack.getMaxStackSize(), 4 + rnd.nextInt(12)) : stack.getMaxStackSize());
                box.setItem(slot++, stack);
            }
        }
    }

    /** What is wrong with the kinds, for the offline check: an item that does not exist, or null. */
    static String check(String kind) {
        if (kind.indexOf('/') > 0) kind = kind.substring(0, kind.indexOf('/'));
        String spec = KINDS.get(kind);
        if (spec == null) return "no such stock " + kind;
        int slots = 0;
        for (String part : spec.split(",")) {
            String id = part.substring(0, part.lastIndexOf(" x"));
            if (!BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(id))) return "unknown item " + id;
            slots += Integer.parseInt(part.substring(part.lastIndexOf(" x") + 2));
        }
        return slots > 27 ? kind + " does not fit" : null;
    }

    static java.util.Set<String> kinds() {
        return KINDS.keySet();
    }

    /** What a shelf over such a chest shows. */
    static String sample(String kind) {
        String[] parts = KINDS.get(kind).split(",");
        String a = parts[0].substring(0, parts[0].lastIndexOf(" x")), b = parts[parts.length - 1];
        return a + "," + b.substring(0, b.lastIndexOf(" x")) + "," + a;
    }

    /** The word on its sign. */
    static String label(String kind) {
        return switch (kind) {
            case "plates" -> "Chestplates";
            case "greaves" -> "Leggings";
            case "bows" -> "Bows";
            case "stone" -> "Building stone";
            case "picks" -> "Pickaxes";
            case "roots" -> "Vegetables";
            default -> Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
        };
    }
}
