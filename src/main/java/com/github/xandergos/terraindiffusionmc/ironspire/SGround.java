package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.underkingdom.KBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;

/**
 * Builds one chunk of an Ironspire: levels the plain inside the ring, lets the ground outside run out to the land as it
 * is, and then sets the blocks that were drawn for the chunk. It runs after all natural decoration.
 */
final class SGround {
    /** Solid rock under the plain, so nothing stands on a thin shelf over a natural cave. */
    private static final int CRUST = 9;

    private SGround() {
    }

    static void place(WorldGenLevel level, ChunkPos pos, SPlan p) {
        terrain(level, pos, p);
        List<SBuilt.Drawn> built = SBuilt.get(p).at(pos.x(), pos.z());
        for (SBuilt.Drawn d : built) blocks(level, pos, p, d);
        for (SBuilt.Drawn d : built) for (SCanvas.Being b : d.beings) if (b.kind().equals("stand") && b.x() >> 4 == pos.x() && b.z() >> 4 == pos.z()) stand(level, p, b);
    }

    private static void stand(WorldGenLevel level, SPlan p, SCanvas.Being b) {
        ArmorStand s = EntityTypes.ARMOR_STAND.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (s == null) return;
        s.snapTo(b.x() + 0.5, b.y() + p.G, b.z() + 0.5, p.u(b.x(), b.z()) > 0 ? SPlan.YAW[p.gate + 3 & 3] : SPlan.YAW[p.gate + 1 & 3], 0);
        int kind = (int) (p.h(b.x(), b.y(), b.z(), 97) * 10);
        // suits of iron, one in five of chain; in the hangar some wear wings
        boolean chain = kind < 2;
        s.setItemSlot(EquipmentSlot.HEAD, new ItemStack(chain ? Items.CHAINMAIL_HELMET : Items.IRON_HELMET));
        s.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chain ? Items.CHAINMAIL_CHESTPLATE : Items.IRON_CHESTPLATE));
        s.setItemSlot(EquipmentSlot.LEGS, new ItemStack(chain ? Items.CHAINMAIL_LEGGINGS : Items.IRON_LEGGINGS));
        s.setItemSlot(EquipmentSlot.FEET, new ItemStack(chain ? Items.CHAINMAIL_BOOTS : Items.IRON_BOOTS));
        level.addFreshEntity(s);
    }

    private static boolean loose(BlockState s) {
        return s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || !s.isSolid();
    }

    private static void terrain(WorldGenLevel level, ChunkPos pos, SPlan p) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        int lo = level.getMinY() + 5, hi = level.getMaxY() - 1;
        BlockState[] skin = new BlockState[5];
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
            double r = Math.hypot(x - p.cx, z - p.cz);
            if (r > SPlan.REACH) continue;
            int top = Math.min(hi, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z)), g = top;
            boolean wet = false;
            while (g > lo) {
                BlockState s = level.getBlockState(q.set(x, g, z));
                if (!loose(s)) break;
                wet |= !s.getFluidState().isEmpty();
                g--;
            }
            boolean inside = r <= SPlan.RING_OUT + 2, road = Math.abs(p.u(x, z)) <= 6 && p.v(x, z) > SPlan.RING_OUT;
            int want = p.G;
            if (r > SPlan.LEVEL) {
                if (wet) continue;
                double t = (r - SPlan.LEVEL) / (SPlan.REACH - SPlan.LEVEL);
                want = (int) Math.round(p.G + (g - p.G) * t * t * (3 - 2 * t));
            }
            if (want == g && !inside && !road) continue;
            for (int k = 0; k < skin.length; k++) skin[k] = level.getBlockState(q.set(x, g - k, z));
            BlockState plant = level.getBlockState(q.set(x, g + 1, z));
            BlockState under = skin[4].isSolidRender() ? skin[4] : Blocks.STONE.defaultBlockState();
            for (int y = want + 1; y <= Math.max(top, g); y++) if (!level.getBlockState(q.set(x, y, z)).isAir()) level.setBlock(q, air, 2);
            for (int y = Math.max(lo, want - CRUST); y <= want; y++) {
                int depth = want - y;
                BlockState put;
                if (inside || depth == 0 && road) put = KBlocks.state(depth == 0 ? road ? SCanvas.mix("@road", p.h(x, 1, z, 77)) : cover(p, x, z) : depth < 3 ? "packed_mud" : "deepslate");
                else if (depth < skin.length - 1) put = skin[depth];
                else if (y > g || loose(level.getBlockState(q.set(x, y, z)))) put = under;
                else continue;
                level.setBlock(q.set(x, y, z), put, 2);
            }
            for (int y = want - CRUST - 1; y > Math.max(lo, g - 1); y--) level.setBlock(q.set(x, y, z), under, 2);
            if (!inside && !road && !plant.isAir() && plant.getFluidState().isEmpty() && plant.canBeReplaced() && plant.canSurvive(level, q.set(x, want + 1, z))) level.setBlock(q, plant, 2);
        }
    }

    /** Ash, gravel and trodden earth where the gardens were. */
    private static String cover(SPlan p, int x, int z) {
        double n = p.noise(x / 14.0, z / 14.0, 21);
        float r = p.h(x, 0, z, 22);
        if (n < 0.35) return r < 0.6 ? "gravel" : r < 0.9 ? "coarse_dirt" : "tuff";
        if (n > 0.7) return r < 0.5 ? "packed_mud" : r < 0.85 ? "coarse_dirt" : "rooted_dirt";
        return r < 0.55 ? "coarse_dirt" : r < 0.75 ? "tuff" : r < 0.9 ? "gravel" : "cobbled_deepslate";
    }

    private static void blocks(WorldGenLevel level, ChunkPos pos, SPlan p, SBuilt.Drawn built) {
        long[] data = built.chunkAt(pos.x(), pos.z());
        if (data == null) return;
        int lo = level.getMinY() + 1, hi = level.getMaxY() - 1, bx = pos.getMinBlockX(), bz = pos.getMinBlockZ();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        RandomSource rnd = RandomSource.create(p.seed ^ pos.pack());
        BlockState[] cache = new BlockState[built.palette.length];
        for (long d : data) {
            int y = (int) (d >>> 40) - 2048 + p.G, x = bx + (int) (d >>> 36 & 15), z = bz + (int) (d >>> 32 & 15), val = (int) d, id = val & SCanvas.ID;
            if (y < lo || y > hi) continue;
            BlockState st = cache[id];
            if (st == null) st = cache[id] = KBlocks.state(built.palette[id]);
            if (level.getBlockState(q.set(x, y, z)).is(Blocks.BEDROCK)) continue;
            level.setBlock(q, st, 2);
            if ((val & SCanvas.DOWN) != 0) for (int k = y - 1; k > lo && k > y - 60 && loose(level.getBlockState(q.set(x, k, z))); k--) level.setBlock(q, st, 2);
            q.set(x, y, z);
            if (st.is(BlockTags.FENCES) || st.is(Blocks.IRON_BARS) || st.is(BlockTags.WALLS) || st.getBlock() instanceof StairBlock) level.getChunk(q).markPosForPostProcessing(q.immutable());
            String name = built.palette[id];
            int tag = name.indexOf('#');
            if (tag >= 0) fill(level, q.immutable(), rnd, name.substring(tag + 1), p);
        }
    }

    static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("terrain-diffusion-mc", "ironspire/" + name));
    }

    private static void fill(WorldGenLevel level, BlockPos pos, RandomSource rnd, String tag, SPlan p) {
        BlockEntity be = level.getBlockEntity(pos);
        if (tag.startsWith("loot/")) RandomizableContainer.setBlockEntityLootTable(level, rnd, pos, loot(tag.substring(5)));
        else if (tag.startsWith("rack:") && be instanceof Container shelf) {
            String[] items = tag.substring(5).split(",");
            for (int i = 0; i < items.length && i < shelf.getContainerSize(); i++) shelf.setItem(i, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(items[i]))));
        } else if (tag.equals("vault") && be instanceof VaultBlockEntity vault) SKeys.configure(vault, p.id());
        else if (tag.equals("book") && be instanceof LecternBlockEntity lectern) lectern.setBook(SKeys.book());
        else if (tag.startsWith("relic:") && be instanceof Container box) box.setItem(13, SKeys.relic(tag.substring(6)));
        else if (tag.startsWith("sign:") && be instanceof SignBlockEntity sign) write(sign, level, tag.substring(5));
    }

    /** Pale letters on a sign, one line per part between {@code |}, that nobody can change. */
    private static void write(SignBlockEntity sign, WorldGenLevel level, String text) {
        String[] lines = text.split("\\|");
        int first = lines.length < 3 ? 1 : 0;
        ListTag messages = new ListTag();
        for (int i = 0; i < 4; i++) messages.add(StringTag.valueOf(i >= first && i - first < lines.length ? lines[i - first] : ""));
        CompoundTag front = new CompoundTag(), tag = new CompoundTag();
        front.put("messages", messages);
        front.putString("color", "white");
        front.putBoolean("has_glowing_text", true);
        tag.put("front_text", front);
        tag.putBoolean("is_waxed", true);
        sign.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
    }
}
