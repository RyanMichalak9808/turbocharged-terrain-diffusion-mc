package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.compat.mc.McCompat;
import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who took which of the royal suits. A player claims a stand with two clicks and gets everything on it; the other stands of the
 * same kingdom are then closed to that player (setting kingdoms.royal_claims). A stand carries the name of its kingdom, so the
 * count stays right wherever it is, and it cannot be hurt. Creative players handle the stands like any others.
 */
public final class KClaims extends SavedData {
    private static final String TAG = "ttd_royal_stand:";
    /** Ticks without a click before the next one counts as a second click (a held button repeats every 4), and how long the offer stands. */
    private static final int PAUSE = 8, OFFER = 200;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

    /** Kingdom, then player, then how many suits. */
    private static final Codec<KClaims> CODEC = Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.INT)).xmap(KClaims::new, s -> s.taken);
    public static final SavedDataType<KClaims> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "royal_claims"), KClaims::new, CODEC, DataFixTypes.LEVEL);

    /** The stand a player has clicked once. */
    private record Offer(UUID stand, long made, long last) {
    }

    private static final Map<UUID, Offer> OFFERS = new HashMap<>();

    private final Map<String, Map<String, Integer>> taken = new HashMap<>();

    public KClaims() {
    }

    private KClaims(Map<String, Map<String, Integer>> loaded) {
        loaded.forEach((k, v) -> taken.put(k, new HashMap<>(v)));
    }

    /** Makes a stand one of a kingdom's royal ones. */
    static void mark(ArmorStand stand, String kingdom) {
        stand.addTag(TAG + kingdom);
        McCompat.neverHurt(stand);
        stand.setNoGravity(true);
    }

    private static String kingdom(ArmorStand stand) {
        for (String t : stand.entityTags()) if (t.startsWith(TAG)) return t.substring(TAG.length());
        return null;
    }

    static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer p) || !(entity instanceof ArmorStand stand) || p.isSpectator() || p.hasInfiniteMaterials()) return InteractionResult.PASS;
            String kingdom = kingdom(stand);
            if (kingdom == null) return InteractionResult.PASS;
            click(server, p, stand, kingdom);
            // whatever is in the player's hand stays there, and whatever is on the stand too
            return InteractionResult.CONSUME;
        });
    }

    private static void click(ServerLevel level, ServerPlayer p, ArmorStand stand, String kingdom) {
        List<ItemStack> set = new ArrayList<>();
        for (EquipmentSlot s : SLOTS) if (!stand.getItemBySlot(s).isEmpty()) set.add(stand.getItemBySlot(s));
        if (set.isEmpty()) {
            tell(p, "Someone has already claimed this suit.", ChatFormatting.GRAY);
            return;
        }
        KClaims claims = level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
        String id = p.getUUID().toString();
        int had = claims.taken.getOrDefault(kingdom, Map.of()).getOrDefault(id, 0), may = TerrainDiffusionConfig.royalClaims();
        if (had >= may) {
            OFFERS.remove(p.getUUID());
            tell(p, had == 0 ? "The royal suits cannot be claimed." : had == 1 ? "You have already claimed a suit in this kingdom." : "You have already claimed " + had + " suits in this kingdom.", ChatFormatting.RED);
            return;
        }
        long now = level.getGameTime();
        Offer offer = OFFERS.get(p.getUUID());
        String name = stand.getItemBySlot(EquipmentSlot.CHEST).getHoverName().getString().replace(" Chestplate", "") + " suit with " + stand.getMainHandItem().getHoverName().getString();
        if (offer == null || !offer.stand.equals(stand.getUUID()) || now - offer.made > OFFER || now < offer.last) {
            OFFERS.put(p.getUUID(), new Offer(stand.getUUID(), now, now));
            int left = may - had;
            p.sendSystemMessage(Component.literal("Claim " + name + "? ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal("You may claim " + (left == 1 ? had == 0 ? "only one suit" : "one more suit" : left + " more suits") + " in this kingdom. Right-click it again to take it.").withStyle(ChatFormatting.GRAY)));
            return;
        }
        if (now - offer.last < PAUSE) {
            OFFERS.put(p.getUUID(), new Offer(offer.stand, offer.made, now));
            return;
        }
        int free = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (s.isEmpty()) free++;
        if (free < set.size()) {
            OFFERS.put(p.getUUID(), new Offer(offer.stand, now, now));
            tell(p, "You need " + set.size() + " free slots in your inventory to take this suit.", ChatFormatting.RED);
            return;
        }
        OFFERS.remove(p.getUUID());
        claims.taken.computeIfAbsent(kingdom, k -> new HashMap<>()).merge(id, 1, Integer::sum);
        claims.setDirty();
        for (EquipmentSlot s : SLOTS) {
            ItemStack piece = stand.getItemBySlot(s);
            if (piece.isEmpty()) continue;
            stand.setItemSlot(s, ItemStack.EMPTY);
            if (!p.getInventory().add(piece)) net.minecraft.world.level.block.Block.popResource(level, p.blockPosition(), piece);
        }
        p.sendSystemMessage(Component.literal(name + " is yours now.").withStyle(ChatFormatting.GOLD));
        level.sendParticles(ParticleTypes.END_ROD, stand.getX(), stand.getY() + 1, stand.getZ(), 40, 0.4, 0.8, 0.4, 0.03);
        level.playSound(null, stand.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1f);
    }

    private static void tell(ServerPlayer p, String what, ChatFormatting colour) {
        p.sendOverlayMessage(Component.literal(what).withStyle(colour));
    }
}
