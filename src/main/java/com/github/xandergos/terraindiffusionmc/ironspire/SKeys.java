package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.garrison.Garrison;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The treasury of an Ironspire, its two keys and the sorcerer's staff. The keys fit only the Ironspire they were won in:
 * the spire key opens the door as often as its owner likes, the treasure key opens it too and pays out the vault inside
 * once. The door locks again behind whoever goes in, and from the inside it opens by hand.
 */
public final class SKeys {
    private static final String DOOR_TAG = "ttd_spire_key", LOOT_TAG = "ttd_spire_treasure", STAFF_TAG = "ttd_spire_staff";
    private static final int LEAST = 30, MOST = 200, STAFF_COOLDOWN = 12;
    private static final List<Open> OPEN = new ArrayList<>();

    private record Open(ServerLevel level, SPlan plan, long since, UUID who, boolean leaving) {
    }

    private SKeys() {
    }

    private static ItemStack item(net.minecraft.world.item.Item kind, String tag, String id, String name, Rarity rarity, String... lore) {
        ItemStack s = new ItemStack(kind);
        CompoundTag t = new CompoundTag();
        t.putString(tag, id);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        s.set(DataComponents.ITEM_NAME, Component.literal(name));
        s.set(DataComponents.RARITY, rarity);
        List<Component> lines = new ArrayList<>();
        for (String l : lore) lines.add(Component.literal(l).withStyle(lines.isEmpty() ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        s.set(DataComponents.LORE, new ItemLore(lines));
        return s;
    }

    private static String place(String id) {
        return "Fits the Ironspire at " + id.replace("_", ", ") + " only.";
    }

    static ItemStack spireKey(String id) {
        return item(Items.TRIAL_KEY, DOOR_TAG, id, "Spire Key", Rarity.RARE, "Opens the treasury under the tower. Never wears out.", place(id));
    }

    static ItemStack treasureKey(String id) {
        return item(Items.OMINOUS_TRIAL_KEY, LOOT_TAG, id, "Treasure Key", Rarity.EPIC, "Unlocks the treasure of Ironspire, one time.", place(id));
    }

    static ItemStack staff() {
        ItemStack s = item(Items.BREEZE_ROD, STAFF_TAG, "", "Staff of the White Sorcerer", Rarity.EPIC, "Use it to throw a blast of wind.", "Aim at the ground to be thrown up yourself.");
        s.set(DataComponents.MAX_STACK_SIZE, 1);
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    /** The two things the sorcerer hid better than his gold. */
    static ItemStack relic(String name) {
        if (name.equals("circlet")) {
            ItemStack s = item(Items.GOLDEN_HELMET, "ttd_relic", name, "Star Circlet", Rarity.EPIC, "A single white stone on a thin band.", "It was not his to keep.");
            s.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
            s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            return s;
        }
        return item(Items.GOLD_NUGGET, "ttd_relic", name, "Broken Gold Chain", Rarity.UNCOMMON, "The casket is empty.", "Whoever had it first has it no longer.");
    }

    private static String tagged(ItemStack s, String tag) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? null : d.copyTag().getString(tag).orElse(null);
    }

    static boolean opens(ItemStack s, String id) {
        return s.is(Items.TRIAL_KEY) && id.equals(tagged(s, DOOR_TAG)) || s.is(Items.OMINOUS_TRIAL_KEY) && id.equals(tagged(s, LOOT_TAG));
    }

    static void configure(VaultBlockEntity vault, String id) {
        vault.setConfig(new VaultConfig(SGround.loot("treasury"), 4.0, 4.5, treasureKey(id), Optional.empty()));
    }

    /** What lies open on the lectern in the study. */
    static ItemStack book() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Notes on a Conquest"), "The White Sorcerer", 0, List.of(
                Filterable.passThrough(Component.literal("Every level of the tower is held by its own guard. The grille to the next one is raised only when the last of them lies dead.\n\nLet them try.")),
                Filterable.passThrough(Component.literal("I shall come down to nobody. Whoever clears all ten levels will find me in the throne room, by the seeing stone.")),
                Filterable.passThrough(Component.literal("When the tanks stand beside me no blade can hurt me. Each fool who dies before me makes me stronger.")),
                Filterable.passThrough(Component.literal("The treasury lies under the tower, in stone no pick can break. I alone carry the keys.\n\nThe bells in the halls will take me up, or down if I crouch."))), true));
        return book;
    }

    static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.spawnAtLocation((ServerLevel) player.level(), stack);
    }

    private static final String OWED = "ironspire_keys";

    /** Writes down who gets keys; they are handed over as soon as each of them is there and alive. */
    static void owe(ServerLevel level, SPlan p, java.util.Set<UUID> who) {
        CompoundTag notes = Garrison.roll(level, OWED).notes;
        for (UUID id : who) {
            CompoundTag mine = notes.getCompoundOrEmpty(id.toString());
            mine.putBoolean(p.id(), true);
            notes.put(id.toString(), mine);
        }
        Garrison.changed(level);
        owed(level.getServer());
    }

    static void owed(net.minecraft.server.MinecraftServer server) {
        CompoundTag notes = Garrison.roll(server.overworld(), OWED).notes;
        if (notes.isEmpty()) return;
        for (net.minecraft.server.level.ServerPlayer pl : server.getPlayerList().getPlayers()) {
            String id = pl.getUUID().toString();
            if (!pl.isAlive() || !notes.contains(id)) continue;
            for (String spire : notes.getCompoundOrEmpty(id).keySet()) {
                give(pl, spireKey(spire));
                give(pl, treasureKey(spire));
            }
            notes.remove(id);
            Garrison.changed(server.overworld());
            SWar.award(pl, "sorcerer");
            pl.sendSystemMessage(Component.literal("You have the keys to the treasury of Ironspire.").withStyle(ChatFormatting.GOLD));
        }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!OPEN.isEmpty() && server.getTickCount() % 5 == 0) OPEN.removeIf(o -> close(o, false));
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            OPEN.forEach(o -> close(o, true));
            OPEN.clear();
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ServerLevel server) || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
            BlockState at = server.getBlockState(hit.getBlockPos());
            if (!at.is(Blocks.LODESTONE) && !at.is(Blocks.BEDROCK)) return InteractionResult.PASS;
            SPlan p = SSites.near(hit.getBlockPos().getX(), hit.getBlockPos().getZ(), 30);
            if (p == null || !door(p, hit.getBlockPos())) return InteractionResult.PASS;
            boolean inside = p.v(player.getX(), player.getZ()) > SDeep.DOOR[3];
            if (inside || opens(player.getItemInHand(hand), p.id())) return open(server, player, p, inside);
            server.playSound(null, hit.getBlockPos(), SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1f, 1f);
            player.sendOverlayMessage(Component.literal("The treasury is sealed. The White Sorcerer has the keys."));
            return InteractionResult.FAIL;
        });
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack s = player.getItemInHand(hand);
            if (!(level instanceof ServerLevel server) || player.isSpectator() || !s.is(Items.BREEZE_ROD) || tagged(s, STAFF_TAG) == null || player.getCooldowns().isOnCooldown(s)) return InteractionResult.PASS;
            player.getCooldowns().addCooldown(s, STAFF_COOLDOWN);
            Vec3 look = player.getLookAngle(), eye = player.getEyePosition();
            WindCharge blast = new WindCharge(player, server, eye.x + look.x, eye.y + look.y - 0.2, eye.z + look.z);
            blast.shoot(look.x, look.y, look.z, 1.7f, 0.5f);
            server.addFreshEntity(blast);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.7f, 1.2f);
            return InteractionResult.SUCCESS_SERVER;
        });
    }

    private static boolean door(SPlan p, BlockPos pos) {
        int u = p.u(pos), v = p.v(pos), y = pos.getY() - p.G, f = p.deep();
        int[] d = SDeep.DOOR;
        return u >= d[0] - 1 && u <= d[2] + 1 && v >= d[1] - 1 && v <= d[3] + 1 && y >= f && y <= f + 4;
    }

    private static List<BlockPos> doorway(SPlan p) {
        List<BlockPos> out = new ArrayList<>();
        int[] d = SDeep.DOOR;
        for (int u = d[0]; u <= d[2]; u++) for (int v = d[1]; v <= d[3]; v++) for (int y = 1; y <= 3; y++) out.add(p.at(u, p.deep() + y, v));
        return out;
    }

    private static InteractionResult open(ServerLevel level, Player player, SPlan p, boolean inside) {
        boolean closed = false;
        for (BlockPos q : doorway(p)) {
            closed |= level.getBlockState(q).is(Blocks.BEDROCK);
            level.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
        }
        if (!closed) return InteractionResult.PASS;
        OPEN.removeIf(o -> o.level == level && o.plan.id().equals(p.id()));
        OPEN.add(new Open(level, p, level.getGameTime(), player.getUUID(), inside));
        sound(level, p, true);
        player.sendOverlayMessage(Component.literal(inside ? "The door opens from the inside." : "The treasury opens. It locks behind you."));
        return InteractionResult.SUCCESS;
    }

    private static void sound(ServerLevel level, SPlan p, boolean open) {
        BlockPos mid = p.at(0, p.deep() + 2, SDeep.DOOR[1]);
        level.playSound(null, mid, open ? SoundEvents.VAULT_OPEN_SHUTTER : SoundEvents.VAULT_CLOSE_SHUTTER, SoundSource.BLOCKS, 2f, 0.6f);
        level.playSound(null, mid, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2f, 0.5f);
    }

    /** A door that stands open although nobody opened it, as after a crash, locks like any other. */
    static void watch(ServerLevel level, SPlan p) {
        for (Open o : OPEN) if (o.level == level && o.plan.id().equals(p.id())) return;
        BlockPos mid = p.at(0, p.deep() + 1, SDeep.DOOR[1] + 1);
        if (level.isLoaded(mid) && level.getBlockState(mid).isAir()) OPEN.add(new Open(level, p, level.getGameTime(), null, false));
    }

    private static boolean close(Open o, boolean now) {
        ServerLevel level = o.level;
        SPlan p = o.plan;
        int[] d = SDeep.DOOR;
        List<BlockPos> blocks = doorway(p);
        if (!level.isLoaded(blocks.getFirst()) || !level.isLoaded(blocks.getLast())) return now;
        long age = level.getGameTime() - o.since;
        // never onto somebody who stands in the way
        if (!level.getEntitiesOfClass(LivingEntity.class, AABB.encapsulatingFullBlocks(blocks.getFirst(), blocks.getLast()).inflate(0.1)).isEmpty()) return false;
        Player who = o.who == null ? null : level.getPlayerByUUID(o.who);
        int v = who == null ? 0 : p.v(who.getX(), who.getZ());
        boolean through = who == null || (o.leaving ? v < d[1] : v > d[3]);
        if (!now && (age < LEAST || age < MOST && !through)) return false;
        for (BlockPos q : blocks) level.setBlock(q, (p.v(q) == d[1] + 1 ? Blocks.BEDROCK : Blocks.LODESTONE).defaultBlockState(), 3);
        sound(level, p, false);
        return true;
    }
}
