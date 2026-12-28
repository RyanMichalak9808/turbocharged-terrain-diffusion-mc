package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * The kingdom's lesser locks: the barred gate of the storehouses under the depot and the one between the quarry and the
 * dungeon's tunnel. Each has a key of its own in a chest nearby. A gate stands open for a few seconds and locks again; the
 * key is never used up. Unlike the royal vault they are only bars, so a pickaxe gets through as well.
 */
final class KLocks {
    /** A gate in world coordinates; from the side of ({@code hx}, {@code hz}) it opens by hand, if {@code hand} is set. */
    record Lock(String id, int x0, int y0, int z0, int x1, int y1, int z1, boolean hand, int hx, int hz) {
        boolean near(BlockPos p, int by) {
            return p.getX() >= x0 - by && p.getX() <= x1 + by && p.getY() >= y0 - by && p.getY() <= y1 + by && p.getZ() >= z0 - by && p.getZ() <= z1 + by;
        }

        BlockPos middle() {
            return new BlockPos((x0 + x1) / 2, y0 + 1, (z0 + z1) / 2);
        }

        /** Whether somebody stands on the side that needs no key. */
        boolean free(Player who) {
            return hand && (hx != 0 ? (who.getX() - (x0 + x1 + 1) / 2.0) * hx > 0 : (who.getZ() - (z0 + z1 + 1) / 2.0) * hz > 0);
        }
    }

    private record Open(ServerLevel level, Lock lock, BlockState[] blocks, long since) {
    }

    private static final String TAG = "ttd_key";
    private static final int STAYS = 120;
    private static final List<Open> OPEN = new ArrayList<>();

    private KLocks() {
    }

    /** A gate given in the frame of a canvas; {@code inside} is the direction in which it opens by hand, or -1. */
    static Lock lock(GCanvas c, String id, int u0, int y0, int v0, int u1, int y1, int v1, int floor, int inside) {
        int ax = c.x(u0, v0), az = c.z(u0, v0), bx = c.x(u1, v1), bz = c.z(u1, v1);
        int du = inside < 0 ? 0 : GPlan.DX[inside], dv = inside < 0 ? 0 : -GPlan.DZ[inside];
        return new Lock(id, Math.min(ax, bx), floor + y0, Math.min(az, bz), Math.max(ax, bx), floor + y1, Math.max(az, bz), inside >= 0,
                c.x(u0 + du, v0 + dv) - ax, c.z(u0 + du, v0 + dv) - az);
    }

    static ItemStack key(String id, int count) {
        boolean store = id.equals("store");
        ItemStack key = new ItemStack(Items.TRIAL_KEY, count);
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, id);
        key.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        key.set(DataComponents.ITEM_NAME, Component.literal(store ? "Storehouse Key" : "Tunnel Gate Key"));
        key.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal(store ? "Opens the kingdom's reserve under the depot." : "Opens the gate at the bottom of the quarry.").withStyle(ChatFormatting.GRAY),
                Component.literal(store ? "Down the stair in the middle of the yard." : "Keep it shut: the dungeon lies behind it.").withStyle(ChatFormatting.DARK_GRAY))));
        return key;
    }

    private static boolean fits(ItemStack stack, String id) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && stack.is(Items.TRIAL_KEY) && data.copyTag().getStringOr(TAG, "").equals(id);
    }

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!OPEN.isEmpty() && server.getTickCount() % 5 == 0) OPEN.removeIf(o -> close(o, false));
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            OPEN.forEach(o -> close(o, true));
            OPEN.clear();
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!(level instanceof ServerLevel server) || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
            BlockPos pos = hit.getBlockPos();
            BlockState state = server.getBlockState(pos);
            if (!state.is(Blocks.IRON_BARS) && !state.is(Blocks.LODESTONE)) return InteractionResult.PASS;
            GPlan p = KDeeds.planAt(server, pos);
            if (p == null) return InteractionResult.PASS;
            for (Lock l : p.locks()) if (l.near(pos, 0)) return use(server, player, l, player.getItemInHand(hand));
            return InteractionResult.PASS;
        });
    }

    private static InteractionResult use(ServerLevel level, Player player, Lock l, ItemStack held) {
        BlockPos mid = l.middle();
        if (!l.free(player) && !fits(held, l.id)) {
            level.playSound(null, mid, SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1f, 1f);
            player.sendOverlayMessage(Component.literal(l.id.equals("store") ? "Locked. The clerk of the depot keeps the key in the counting house." : "Locked. The key lies in a chest of the quarry camp."));
            return InteractionResult.SUCCESS;
        }
        open(level, l);
        player.sendOverlayMessage(Component.literal("The gate opens. It locks again by itself."));
        return InteractionResult.SUCCESS;
    }

    static void open(ServerLevel level, Lock l) {
        List<BlockState> blocks = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(l.x0, l.y0, l.z0, l.x1, l.y1, l.z1)) blocks.add(level.getBlockState(p));
        for (BlockPos p : BlockPos.betweenClosed(l.x0, l.y0, l.z0, l.x1, l.y1, l.z1)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        OPEN.add(new Open(level, l, blocks.toArray(new BlockState[0]), level.getGameTime()));
        level.playSound(null, l.middle(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2f, 0.6f);
        level.playSound(null, l.middle(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5f, 0.6f);
    }

    private static boolean close(Open o, boolean now) {
        Lock l = o.lock;
        if (!o.level.isLoaded(l.middle()) || !now && o.level.getGameTime() - o.since < STAYS) return false;
        // never onto somebody who stands in the way
        if (!now && !o.level.getEntitiesOfClass(LivingEntity.class, new AABB(l.x0, l.y0, l.z0, l.x1 + 1, l.y1 + 1, l.z1 + 1).inflate(0.2)).isEmpty()) return false;
        int i = 0;
        for (BlockPos p : BlockPos.betweenClosed(l.x0, l.y0, l.z0, l.x1, l.y1, l.z1)) o.level.setBlock(p, o.blocks[i++], 2 | 16);
        o.level.playSound(null, l.middle(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2f, 0.6f);
        return true;
    }
}
