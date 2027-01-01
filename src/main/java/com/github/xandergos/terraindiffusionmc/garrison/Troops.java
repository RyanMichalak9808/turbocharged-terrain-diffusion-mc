package com.github.xandergos.terraindiffusionmc.garrison;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import org.jspecify.annotations.Nullable;

/** Makes soldiers out of Minecraft's own mobs: size, strength and gear that never drops, never breaks and keeps the sun off. */
public final class Troops {
    private Troops() {
    }

    public static <T extends Mob> @Nullable T make(ServerLevel level, EntityType<T> type, BlockPos pos, Side side) {
        T m = type.create(level, EntitySpawnReason.STRUCTURE);
        if (m == null) return null;
        m.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360f, 0f);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        if (m instanceof Zombie z) {
            z.setBaby(false);
            z.setCanBreakDoors(false);
            set(m, Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0);
        }
        if (m instanceof AbstractPiglin p) p.setImmuneToZombification(true);
        if (m.isPassenger()) {
            var mount = m.getVehicle();
            m.stopRiding();
            if (mount != null) mount.discard();
        }
        for (EquipmentSlot s : EquipmentSlot.values()) if (m.canUseSlot(s)) {
            m.setItemSlot(s, ItemStack.EMPTY);
            m.setDropChance(s, 0f);
        }
        m.setCanPickUpLoot(false);
        m.addTag(side.tag);
        return m;
    }

    public static void set(Mob m, Holder<Attribute> what, double value) {
        AttributeInstance a = m.getAttribute(what);
        if (a != null) a.setBaseValue(value);
    }

    /** Health, damage and speed (speed as a factor). */
    public static void strength(Mob m, double health, double damage, double speed) {
        // extras that the game rolled for a fresh zombie or its difficulty
        for (Holder<Attribute> h : java.util.List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.FOLLOW_RANGE, Attributes.KNOCKBACK_RESISTANCE)) {
            AttributeInstance a = m.getAttribute(h);
            if (a != null) a.removeModifiers();
        }
        set(m, Attributes.MAX_HEALTH, health);
        m.setHealth((float) health);
        set(m, Attributes.ATTACK_DAMAGE, damage);
        set(m, Attributes.FOLLOW_RANGE, 40);
        AttributeInstance v = m.getAttribute(Attributes.MOVEMENT_SPEED);
        if (v != null) v.setBaseValue(v.getBaseValue() * speed);
    }

    public static ItemStack gear(Item item) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        return s;
    }

    public static ItemStack dyed(Item item, int colour) {
        ItemStack s = gear(item);
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(colour));
        return s;
    }

    public static void wear(Mob m, EquipmentSlot slot, ItemStack stack) {
        m.setItemSlot(slot, stack);
        m.setDropChance(slot, 0f);
    }

    public static void dress(Mob m, ItemStack hand, ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        wear(m, EquipmentSlot.MAINHAND, hand);
        wear(m, EquipmentSlot.HEAD, head);
        wear(m, EquipmentSlot.CHEST, chest);
        wear(m, EquipmentSlot.LEGS, legs);
        wear(m, EquipmentSlot.FEET, feet);
    }
}
