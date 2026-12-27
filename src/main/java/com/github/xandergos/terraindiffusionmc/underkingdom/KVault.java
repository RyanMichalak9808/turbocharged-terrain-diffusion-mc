package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.TerrainDiffusionMc;
import com.github.xandergos.terraindiffusionmc.compat.mc.McCompat;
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
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.List;
import java.util.Optional;

/**
 * The royal vault's key and lock. The key is a vanilla trial key with its own name and data, so an unmodded client shows
 * and uses it, and an anvil cannot forge one. The door in the bedrock opens for good when it is used with a key, which it
 * does not consume. The reward vault inside is Minecraft's own vault block: one key and one reward per player.
 */
public final class KVault {
    private static final String TAG = "ttd_royal_key";
    static final int KEYS = 4;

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
                Component.literal("Opens the royal vault of an Underkingdom.").withStyle(ChatFormatting.GRAY),
                Component.literal("Under the plaza: behind the cracked bricks").withStyle(ChatFormatting.DARK_GRAY),
                Component.literal("at the foot of the Sun Stair.").withStyle(ChatFormatting.DARK_GRAY))));
        return key;
    }

    static boolean isKey(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return stack.is(Items.OMINOUS_TRIAL_KEY) && data != null && data.copyTag().contains(TAG);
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
                Filterable.passThrough(Component.literal(where + "\n\nFour keys were made, one for each heir. The door opens once and stays open. The vault inside pays each heir one time.")),
                Filterable.passThrough(Component.literal("The way down is at the foot of the Sun Stair, on the west side of its column. Look for the cracked bricks."))), true));
        return book;
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ServerLevel server) || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
            boolean key = isKey(player.getItemInHand(hand));
            BlockPos pos = hit.getBlockPos();
            if (!key && !server.getBlockState(pos).is(Blocks.LODESTONE)) return InteractionResult.PASS;
            int[] door = doorAt(server, pos);
            if (door == null) return InteractionResult.PASS;
            return key ? open(server, player, door) : refuse(server, player, pos);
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
        for (BlockPos p : BlockPos.betweenClosed(d[0], d[1], d[2], d[3], d[4], d[5])) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        BlockPos mid = new BlockPos(d[3], d[1] + 1, d[2] + 1);
        level.playSound(null, mid, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 2f, 0.6f);
        level.playSound(null, mid, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2f, 0.5f);
        player.sendOverlayMessage(Component.literal("The royal vault opens. Your key also fits the vault inside."));
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult refuse(ServerLevel level, Player player, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1f, 1f);
        player.sendOverlayMessage(Component.literal("The royal vault is sealed. It needs a Royal Key."));
        return InteractionResult.PASS;
    }
}
