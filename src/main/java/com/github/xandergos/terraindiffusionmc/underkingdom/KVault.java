package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.compat.mc.McCompat;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The royal vault's key and lock. The key is a vanilla trial key with its own name and data, so an unmodded client shows
 * and uses it, and an anvil cannot forge one. The door in the bedrock opens to it, or to the vault door key, and consumes
 * neither; it locks again behind whoever goes in and opens from the inside without a key. The reward vault inside is
 * Minecraft's own vault block, one royal key and one reward per player; the door key does not fit it, so it stays.
 */
public final class KVault {
    private static final String TAG = "ttd_royal_key";
    private static final String DOOR_TAG = "ttd_vault_door_key";
    static final int KEYS = 4;
    /** Ticks a door stays open: at least the first, and at most the second when whoever opened it does not go through. */
    private static final int LEAST = 30, MOST = 200;
    /** Doors that stand open, with the blocks they are made of. */
    private static final List<Open> OPEN = new ArrayList<>();

    private record Open(ServerLevel level, int[] door, BlockState[] blocks, long since, UUID who, boolean leaving) {
    }

    private KVault() {
    }

    static ItemStack key(int count) {
        ItemStack key = new ItemStack(Items.OMINOUS_TRIAL_KEY, count);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(TAG, true);
        key.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        key.set(DataComponents.ITEM_NAME, Component.literal("Royal Key"));
        key.set(DataComponents.RARITY, Rarity.EPIC);
        key.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Unlocks the reward in the royal vault, one time.").withStyle(ChatFormatting.GRAY),
                Component.literal("Under the plaza: behind the cracked bricks").withStyle(ChatFormatting.DARK_GRAY),
                Component.literal("at the foot of the Sun Stair.").withStyle(ChatFormatting.DARK_GRAY))));
        return key;
    }

    /** The key that is never used up: it opens the door of the vault as often as its owner likes, and nothing else. */
    static ItemStack doorKey(int count) {
        ItemStack key = new ItemStack(Items.TRIAL_KEY, count);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(DOOR_TAG, true);
        key.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        key.set(DataComponents.ITEM_NAME, Component.literal("Vault Door Key"));
        key.set(DataComponents.RARITY, Rarity.RARE);
        key.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Opens the door of the royal vault. Never wears out.").withStyle(ChatFormatting.GRAY),
                Component.literal("Does not fit the reward inside.").withStyle(ChatFormatting.DARK_GRAY))));
        return key;
    }

    /** Whether an item opens the door of the vault. */
    static boolean isKey(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && (stack.is(Items.OMINOUS_TRIAL_KEY) && data.copyTag().contains(TAG) || stack.is(Items.TRIAL_KEY) && data.copyTag().contains(DOOR_TAG));
    }

    static void configure(VaultBlockEntity vault) {
        vault.setConfig(new VaultConfig(KPiece.loot("royal_vault"), 4.0, 4.5, key(1), Optional.empty()));
    }

    /** The steward's ledger beside the throne: where the key is and where it fits. */
    static ItemStack ledger(String place) {
        String where = switch (place) {
            case "temple" -> "The key lies in the crypt of the temple. Lift the carpet behind the altar.";
            case "library" -> "The key stands among the books at the far wall of the library.";
            default -> "The key lies in the attic below the copper roof of this keep.";
        };
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Steward's Ledger"), "The Steward", 0, List.of(
                Filterable.passThrough(Component.literal("The crown's treasure is not in this hall.\n\nIt rests in a vault under the plaza, behind stone that no pick can break.")),
                Filterable.passThrough(Component.literal(where + "\n\nEach heir has two keys. The door key opens the vault as often as they like. The royal key pays its heir one time.")),
                Filterable.passThrough(Component.literal("The door locks behind whoever goes in. From the inside it opens by hand, so nobody is ever shut in.")),
                Filterable.passThrough(Component.literal("The way down is at the foot of the Sun Stair, on the west side of its column. Look for the cracked bricks."))), true));
        return book;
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
            boolean key = isKey(player.getItemInHand(hand));
            BlockPos pos = hit.getBlockPos();
            if (!key && !server.getBlockState(pos).is(Blocks.LODESTONE) && !server.getBlockState(pos).is(Blocks.BEDROCK)) return InteractionResult.PASS;
            int[] door = doorAt(server, pos);
            if (door == null) return InteractionResult.PASS;
            return key || player.getX() < door[0] ? open(server, player, door) : refuse(server, player, pos);
        });
    }

    /** The door of the vault whose doorway this block belongs to, or null. */
    private static int[] doorAt(ServerLevel level, BlockPos pos) {
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Identifier.fromNamespaceAndPath(TerrainDiffusionMc.MOD_ID, "underkingdom"));
        if (structure == null) return null;
        StructureStart start = McCompat.structureWithPieceAt(level.structureManager(), pos, structure);
        if (!start.isValid() || !(start.getPieces().getFirst() instanceof KPiece piece)) return null;
        int[] d = KRoyal.door(piece.plan());
        boolean in = pos.getX() >= d[0] - 1 && pos.getX() <= d[3] + 1 && pos.getY() >= d[1] - 1 && pos.getY() <= d[4] + 1 && pos.getZ() >= d[2] - 1 && pos.getZ() <= d[5] + 1;
        return in ? d : null;
    }

    private static InteractionResult open(ServerLevel level, Player player, int[] d) {
        boolean closed = false;
        for (BlockPos p : BlockPos.betweenClosed(d[0], d[1], d[2], d[3], d[4], d[5])) closed |= level.getBlockState(p).is(Blocks.BEDROCK);
        if (!closed) return InteractionResult.PASS;
        List<BlockState> blocks = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(d[0], d[1], d[2], d[3], d[4], d[5])) {
            blocks.add(level.getBlockState(p));
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        OPEN.add(new Open(level, d, blocks.toArray(new BlockState[0]), level.getGameTime(), player.getUUID(), player.getX() < d[0]));
        BlockPos mid = new BlockPos(d[3], d[1] + 1, d[2] + 1);
        level.playSound(null, mid, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 2f, 0.6f);
        level.playSound(null, mid, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2f, 0.5f);
        player.sendOverlayMessage(Component.literal(player.getX() < d[0] ? "The door opens from the inside." : "The royal vault opens. It locks behind you."));
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult refuse(ServerLevel level, Player player, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1f, 1f);
        player.sendOverlayMessage(Component.literal("The royal vault is sealed. It needs a Vault Door Key or a Royal Key."));
        return InteractionResult.PASS;
    }

    /** Called for a player inside the vault: a door that was left open, as after a crash, locks like any other. */
    static void watch(ServerLevel level, KGen g) {
        int[] d = KRoyal.door(g);
        for (Open o : OPEN) if (o.level == level && Arrays.equals(o.door, d)) return;
        BlockState[] blocks = new BlockState[(d[3] - d[0] + 1) * (d[4] - d[1] + 1) * (d[5] - d[2] + 1)];
        int i = 0;
        for (BlockPos p : BlockPos.betweenClosed(d[0], d[1], d[2], d[3], d[4], d[5])) {
            if (!level.getBlockState(p).isAir()) return;
            blocks[i++] = (p.getX() == d[0] || p.getX() == d[3] ? Blocks.LODESTONE : Blocks.BEDROCK).defaultBlockState();
        }
        OPEN.add(new Open(level, d, blocks, level.getGameTime(), null, false));
    }

    /** Locks a door again once somebody has gone through, or nobody came. True when it is done with. */
    private static boolean close(Open o, boolean now) {
        ServerLevel level = o.level;
        int[] d = o.door;
        BlockPos mid = new BlockPos(d[3], d[1] + 1, d[2] + 1);
        if (!level.isLoaded(mid) || !level.isLoaded(mid.west(d[3] - d[0]))) return false;
        long age = level.getGameTime() - o.since;
        // never onto somebody who stands in the way
        if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(d[0], d[1], d[2], d[3] + 1, d[4] + 1, d[5] + 1).inflate(0.1)).isEmpty()) return false;
        Player who = o.who == null ? null : level.getPlayerByUUID(o.who);
        boolean through = who == null || (o.leaving ? who.getX() > d[3] + 1 : who.getX() < d[0]);
        if (!now && (age < LEAST || age < MOST && !through)) return false;
        int i = 0;
        for (BlockPos p : BlockPos.betweenClosed(d[0], d[1], d[2], d[3], d[4], d[5])) level.setBlock(p, o.blocks[i++], 3);
        level.playSound(null, mid, SoundEvents.VAULT_CLOSE_SHUTTER, SoundSource.BLOCKS, 2f, 0.6f);
        level.playSound(null, mid, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2f, 0.5f);
        return true;
    }
}
