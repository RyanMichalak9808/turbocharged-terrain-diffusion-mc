package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;

/** The people of an Underkingdom: villagers with a trade, iron golems as the city watch and piglin brutes as the royal guard. */
final class KPeople {
    /** Villagers with this age are adults that are years of play away from breeding, so the many beds cannot grow the city into a lag source. */
    private static final int NO_BREEDING = 1_000_000_000;

    private KPeople() {
    }

    private static void attribute(Mob mob, Holder<Attribute> what, double value) {
        var a = mob.getAttribute(what);
        if (a != null) a.setBaseValue(value);
    }

    static void spawn(WorldGenLevel level, BlockPos pos, String kind, float yaw) {
        if (kind.startsWith("stand:")) {
            KStands.place(level, pos, kind.substring(6));
            return;
        }
        Mob mob;
        if (kind.startsWith("villager:")) {
            Villager v = EntityTypes.VILLAGER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (v == null) return;
            var registries = level.registryAccess();
            v.setVillagerData(v.getVillagerData().withType(registries, VillagerType.TAIGA)
                    .withProfession(registries, ResourceKey.create(Registries.VILLAGER_PROFESSION, Identifier.withDefaultNamespace(kind.substring(9)))).withLevel(2));
            // a trader keeps its profession for good once it has experience
            v.setVillagerXp(10);
            v.setAge(NO_BREEDING);
            mob = v;
        } else if (kind.equals("city_guard")) {
            mob = EntityTypes.IRON_GOLEM.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (mob == null) return;
            mob.setCustomName(Component.literal("City Guard"));
            mob.setHomeTo(pos, 24);
        } else if (kind.equals("war_horse")) {
            var horse = EntityTypes.HORSE.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (horse == null) return;
            horse.setTamed(true);
            horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            horse.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.IRON_HORSE_ARMOR));
            horse.setAge(NO_BREEDING);
            // the best of the breed: as fast and as strong in the leg as a horse can be born, so every part of it matches its hearts
            var rnd = level.getRandom();
            attribute(horse, Attributes.MAX_HEALTH, 26 + rnd.nextInt(5));
            attribute(horse, Attributes.MOVEMENT_SPEED, 0.31 + rnd.nextDouble() * 0.0275);
            attribute(horse, Attributes.JUMP_STRENGTH, 0.88 + rnd.nextDouble() * 0.12);
            horse.setHealth(horse.getMaxHealth());
            mob = horse;
        } else if (kind.startsWith("animal:")) {
            var type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(kind.substring(7)));
            if (!(type.create(level.getLevel(), EntitySpawnReason.STRUCTURE) instanceof Mob m)) return;
            if (m instanceof net.minecraft.world.entity.monster.hoglin.Hoglin h) h.setImmuneToZombification(true);
            if (m instanceof net.minecraft.world.entity.AgeableMob a) a.setAge(NO_BREEDING);
            if (m instanceof AbstractHorse h) {
                // ordinary horses differ from each other like those that are born in the wild
                var rnd = level.getRandom();
                attribute(h, Attributes.MAX_HEALTH, 15 + rnd.nextInt(8) + rnd.nextInt(9));
                if (h instanceof Horse) {
                    attribute(h, Attributes.MOVEMENT_SPEED, (0.45 + (rnd.nextDouble() + rnd.nextDouble() + rnd.nextDouble()) * 0.3) * 0.25);
                    attribute(h, Attributes.JUMP_STRENGTH, 0.4 + (rnd.nextDouble() + rnd.nextDouble() + rnd.nextDouble()) * 0.2);
                }
                h.setHealth(h.getMaxHealth());
            }
            mob = m;
        } else if (!kind.equals("royal_guard")) {
            return;
        } else {
            PiglinBrute b = EntityTypes.PIGLIN_BRUTE.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (b == null) return;
            b.setImmuneToZombification(true);
            b.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_AXE));
            b.setCustomName(Component.literal("Royal Guard"));
            mob = b;
        }
        mob.setPersistenceRequired();
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
        level.addFreshEntity(mob);
    }
}
