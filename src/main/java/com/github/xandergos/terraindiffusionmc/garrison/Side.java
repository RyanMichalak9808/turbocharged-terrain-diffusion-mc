package com.github.xandergos.terraindiffusionmc.garrison;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Who a soldier fights for. The side is a plain entity tag, so it is saved with the mob and an unmodded client never sees it. */
public enum Side {
    /** The army of an Ironspire: attacks every player on sight. */
    SPIRE("ttd_side_spire"),
    /** The guards of an Underkingdom: leave players alone until one of them is wanted. */
    KINGDOM("ttd_side_kingdom"),
    /** The dead of the royal tombs: attack every player. */
    TOMB("ttd_side_tomb"),
    /** Prisoners: nobody here hurts them. */
    CAPTIVE("ttd_side_captive");

    public final String tag;

    /** Players the kingdom's guards are after, and the game time until which they are. */
    /** Tag of riders whom fire or deep water keeps off for the moment: they pick nobody. */
    public static final String HELD = "ttd_held";
    private static final Map<UUID, Long> WANTED = new ConcurrentHashMap<>();

    Side(String tag) {
        this.tag = tag;
    }

    public static @Nullable Side of(Entity e) {
        Set<String> tags = e.entityTags();
        if (tags.isEmpty()) return null;
        return tags.contains(SPIRE.tag) ? SPIRE : tags.contains(KINGDOM.tag) ? KINGDOM : tags.contains(TOMB.tag) ? TOMB : tags.contains(CAPTIVE.tag) ? CAPTIVE : null;
    }

    public static void want(Player player, long until) {
        WANTED.merge(player.getUUID(), until, Math::max);
    }

    public static boolean wanted(Player player) {
        Long until = WANTED.get(player.getUUID());
        if (until == null) return false;
        if (player.level().getGameTime() < until) return true;
        WANTED.remove(player.getUUID());
        return false;
    }

    public static void forgive(Player player) {
        WANTED.remove(player.getUUID());
    }

    static void clear() {
        WANTED.clear();
    }

    /** Whether a mob must not pick this target. Called for every target check of every mob, so the common case is two empty tag sets. */
    public static boolean spares(Mob mob, LivingEntity target) {
        Side a = of(mob), b = of(target);
        if (a == null) return b == KINGDOM && mob instanceof IronGolem || b == CAPTIVE;
        if (a == b || b == CAPTIVE) return true;
        if (a != KINGDOM) return mob.entityTags().contains(HELD);
        if (target instanceof Player p) return !wanted(p);
        return b == null && (target instanceof AbstractVillager || target instanceof IronGolem);
    }

    /** Whether one may not hurt the other: arrows and blows that go astray among comrades. */
    static boolean friends(@Nullable Entity by, LivingEntity hurt) {
        if (by == null || by == hurt || by instanceof Player) return false;
        Side a = of(by), b = of(hurt);
        return a != null && (a == b || b == CAPTIVE || a == KINGDOM && b == null && (hurt instanceof AbstractVillager || hurt instanceof IronGolem));
    }
}
