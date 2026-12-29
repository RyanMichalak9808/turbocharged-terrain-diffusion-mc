package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The whole Underkingdom as one structure piece. It stores the measured cavern ({@link KModel}) and the seed; the city is a
 * deterministic function of those ({@link KGen}) and is built chunk by chunk from {@link KBuilt}.
 */
public class KPiece extends StructurePiece {
    private final KModel model;
    private final long seed;
    /** World floor the kingdom's lower levels were planned for, or 0 when this city has no grounds around it. */
    private final int minY;
    private GPlan plan;

    public KPiece(KModel model, long seed, int minY, int maxY, int worldFloor) {
        super(KRegistry.PIECE, 0, boxOf(model, minY, maxY));
        this.minY = worldFloor;
        this.model = model;
        this.seed = seed;
        this.setOrientation(null);
    }

    public KPiece(CompoundTag tag) {
        super(KRegistry.PIECE, tag);
        this.model = KModel.load(tag.getCompound("model").orElse(new CompoundTag()));
        this.seed = tag.getLongOr("seed", 0L);
        this.minY = tag.getIntOr("world_floor", 0);
        this.setOrientation(null);
    }

    static BoundingBox boxOf(KModel m, int minY, int maxY) {
        int r = boxRadius(m);
        return new BoundingBox(m.cx - r, minY, m.cz - r, m.cx + r, maxY, m.cz + r);
    }

    static int boxRadius(KModel m) {
        return Math.min(m.half - 2, m.cityRadius() + 14);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        CompoundTag m = new CompoundTag();
        model.save(m);
        tag.put("model", m);
        tag.putLong("seed", seed);
        tag.putInt("world_floor", minY);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        KBuilt built;
        try {
            built = KBuilt.get(model, seed);
        } catch (Throwable t) {
            org.slf4j.LoggerFactory.getLogger("TTD-Underkingdom").warn("Underkingdom at {},{} could not be built: {}", model.cx, model.cz, t.toString());
            return;
        }
        sweepFluids(level, chunkPos, level.getMinY() + 1, level.getMaxY() - 1);
        hollow(level, chunkPos);
        if (minY != 0) GGround.place(level, chunkPos, grounds());
        place(level, chunkPos, built, seed);
        KSculk.clear(level, chunkPos);
    }

    private synchronized GPlan grounds() {
        if (plan == null) plan = GGround.shared(GPlan.of(KGen.of(model, seed), model.gate, minY, com.github.xandergos.terraindiffusionmc.world.TerrainColumns::surfaceY));
        return plan;
    }

    /** Whether the city piece of this kingdom builds a chunk (the grounds leave it to that piece). */
    static boolean covers(GPlan p, ChunkPos pos) {
        int r = p.cityBox;
        return pos.getMaxBlockX() >= p.boxX - r && pos.getMinBlockX() <= p.boxX + r && pos.getMaxBlockZ() >= p.boxZ - r && pos.getMinBlockZ() <= p.boxZ + r;
    }

    /** Writes one chunk of a generated building into the world, with its block contents, people and guards. */
    static void place(WorldGenLevel level, ChunkPos chunkPos, KBuilt built, long seed) {
        KBuilt.ChunkData data = built.chunk(chunkPos.x(), chunkPos.z());
        if (data == null) return;
        int minX = chunkPos.getMinBlockX(), minZ = chunkPos.getMinBlockZ();
        int lo = level.getMinY() + 1, hi = level.getMaxY() - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        RandomSource rnd = RandomSource.create(seed ^ chunkPos.pack());
        BlockState[] cache = new BlockState[built.palette.length];
        for (int i = 0; i < data.pos().length; i++) {
            int code = data.pos()[i], val = data.val()[i];
            int x = minX + ((code >> 4) & 15), z = minZ + (code & 15), y = (code >> 8) - 2048;
            if (y < lo || y > hi) continue;
            int id = val & KCanvas.IDMASK;
            BlockState st = cache[id];
            if (st == null) st = cache[id] = id == 0 ? Blocks.AIR.defaultBlockState() : KBlocks.state(built.palette[id]);
            p.set(x, y, z);
            BlockState old = level.getBlockState(p);
            if (old.is(Blocks.BEDROCK)) continue;
            if ((val & KCanvas.SOFT) != 0 && !(old.isAir() || old.canBeReplaced() || !old.getFluidState().isEmpty())) continue;
            level.setBlock(p, st, 2);
            if ((val & KCanvas.DOWN) != 0) fillDown(level, p, st, lo);
            if ((val & KCanvas.UP) != 0) fillUp(level, p, st, hi, 400);
            else if ((val & KCanvas.FLARE) != 0) fillUp(level, p, st, hi, 24);
            if (st.is(BlockTags.FENCES) || st.is(Blocks.IRON_BARS) || st.is(BlockTags.WALLS) || st.getBlock() instanceof StairBlock || st.is(Blocks.GLASS_PANE)) {
                level.getChunk(p).markPosForPostProcessing(p.immutable());
            }
            String ps = id == 0 ? "" : built.palette[id];
            int tag = ps.indexOf('#');
            if (tag >= 0) {
                fill(level, p, rnd, ps.substring(tag + 1));
            } else if (st.getBlock() instanceof ChestBlock) {
                // chest string variants set by the builders: "...type=single" alone = palace treasury,
                // "waterlogged=false,type=single" = wall tower guard chest, "type=single,waterlogged=false" = house
                var table = !ps.contains("waterlogged") ? PALACE_LOOT
                        : ps.contains("waterlogged=false,type") ? TOWER_LOOT : HOUSE_LOOT;
                RandomizableContainer.setBlockEntityLootTable(level, rnd, p.immutable(), table);
            } else if (st.getBlock() instanceof net.minecraft.world.level.block.BarrelBlock) {
                RandomizableContainer.setBlockEntityLootTable(level, rnd, p.immutable(), BARREL_LOOT);
            } else if (st.getBlock() instanceof net.minecraft.world.level.block.AbstractBannerBlock) {
                KBanners.paint(level, p);
            }
        }
        for (KCanvas.Being b : built.mobs(chunkPos.x(), chunkPos.z())) {
            KPeople.spawn(level, new BlockPos(b.x(), b.y(), b.z()), b.kind(), rnd.nextFloat() * 360f);
        }
    }

    /** What a tagged block holds: "loot/x" a loot table, "key" the keys of the royal vault, "royal" the reward vault, "ledger:place" the hint book. */
    private static void fill(WorldGenLevel level, BlockPos pos, RandomSource rnd, String tag) {
        var be = level.getBlockEntity(pos);
        if (tag.startsWith("loot/")) RandomizableContainer.setBlockEntityLootTable(level, rnd, pos.immutable(), loot(tag.substring(5)));
        else if (tag.equals("key") && be instanceof net.minecraft.world.Container box) {
            box.setItem(12, KVault.doorKey(KVault.KEYS));
            box.setItem(14, KVault.key(KVault.KEYS));
        }
        else if (tag.startsWith("key:") && be instanceof net.minecraft.world.Container box) {
            box.setItem(13, KLocks.key(tag.substring(4), 4));
            box.setItem(11, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 6));
            box.setItem(15, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TORCH, 24));
        }
        else if (tag.equals("royal") && be instanceof net.minecraft.world.level.block.entity.vault.VaultBlockEntity vault) KVault.configure(vault);
        else if (tag.startsWith("spawner:") && be instanceof net.minecraft.world.level.block.entity.SpawnerBlockEntity spawner) {
            spawner.setEntityId(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(tag.substring(8))), rnd);
        } else if (tag.startsWith("rack:") && be instanceof net.minecraft.world.Container shelf) {
            String[] items = tag.substring(5).split(",");
            for (int i = 0; i < items.length && i < shelf.getContainerSize(); i++) shelf.setItem(i, new net.minecraft.world.item.ItemStack(
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(items[i]))));
        } else if (tag.startsWith("stock:") && be instanceof net.minecraft.world.Container box) KStock.fill(box, tag.substring(6), rnd);
        else if (tag.startsWith("history:")) KHistory.fill(be, tag.substring(8));
        else if (tag.startsWith("sign:") && be != null) KSigns.write(be, level.registryAccess(), tag.substring(5));
        else if (tag.startsWith("ledger:") && be instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) lectern.setBook(KVault.ledger(tag.substring(7)));
    }

    /** The city's plan (positions only, nothing generated). */
    KGen plan() {
        return KGen.of(model, seed);
    }

    /**
     * 3.16.14: the Underkingdom's own loot tables (data/terrain-diffusion-mc/loot_table/underkingdom). Each keeps the
     * old mix of vanilla tables as its first pool and adds cooked food, iron, diamonds, golden apples, enchanted
     * diamond gear, max-level enchanted books and armor trims on top.
     */
    static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> PALACE_LOOT = loot("palace"),
            TOWER_LOOT = loot("tower"), HOUSE_LOOT = loot("house"), BARREL_LOOT = loot("barrel");

    static net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot(String name) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("terrain-diffusion-mc", "underkingdom/" + name));
    }

    /**
     * The cavern's own lava and water falls and pools would pour over the city: inside its footprint every natural fluid is
     * cleared (the city's own canals and farms are placed afterwards) and a fluid just under the roof is sealed with rock.
     */
    private void sweepFluids(WorldGenLevel level, ChunkPos chunkPos, int lo, int hi) {
        int r = model.cityRadius() + 8;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        BlockState rock = Blocks.DEEPSLATE.defaultBlockState();
        for (int x = chunkPos.getMinBlockX(); x <= chunkPos.getMaxBlockX(); x++) {
            for (int z = chunkPos.getMinBlockZ(); z <= chunkPos.getMaxBlockZ(); z++) {
                int dx = x - model.cx, dz = z - model.cz;
                if (dx * dx + dz * dz > r * r) continue;
                int ceil = model.ceilY(x, z);
                if (ceil == Integer.MAX_VALUE) continue;
                int top = Math.min(hi, model.f + 140);
                // 3.16.4: water standing on the sea floor (or lava on the surface) is not cave fluid. Sealing it with
                // deepslate left a solid disc on the sea floor of a city under deep ocean. Only fluid below the surface goes.
                top = Math.min(top, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1);
                for (int y = Math.max(lo, model.f + 1); y <= top; y++) {
                    q.set(x, y, z);
                    BlockState st = level.getBlockState(q);
                    if (st.getFluidState().isEmpty()) continue;
                    level.setBlock(q, y >= ceil ? rock : Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    /** Cuts the room the keep needs out of the rock: the city's own circle, up to the rough hollow above it ({@link KDome}). */
    private void hollow(WorldGenLevel level, ChunkPos chunkPos) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState(), rock = Blocks.DEEPSLATE.defaultBlockState();
        double r = Math.max(KDome.KEEP, model.r0) + 2;
        int hi = level.getMaxY() - 1;
        for (int x = chunkPos.getMinBlockX(); x <= chunkPos.getMaxBlockX(); x++) for (int z = chunkPos.getMinBlockZ(); z <= chunkPos.getMaxBlockZ(); z++) {
            if (Math.hypot(x - model.cx, z - model.cz) > r || !model.open(x, z)) continue;
            int floor = model.floorY(x, z), ceil = Math.min(hi, model.ceilY(x, z));
            for (int y = floor - 3; y <= floor; y++) if (loose(level.getBlockState(q.set(x, y, z)))) level.setBlock(q, rock, 2);
            for (int y = floor + 1; y < ceil; y++) if (!level.getBlockState(q.set(x, y, z)).isAir()) level.setBlock(q, air, 2);
            // nothing that flows or falls may lie open over the city
            for (int y = ceil; y < Math.min(hi, ceil + 4); y++) {
                BlockState s = level.getBlockState(q.set(x, y, z));
                if (!s.getFluidState().isEmpty() || s.is(Blocks.GRAVEL)) level.setBlock(q, rock, 2);
            }
        }
    }

    /** Continues {@code st} downward from {@code start} through loose ground (air, fluid, soil, plants) until real rock. */
    private static void fillDown(WorldGenLevel level, BlockPos start, BlockState st, int lo) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int y = start.getY() - 1, n = 0; y > lo && n < 90; y--, n++) {
            q.set(start.getX(), y, start.getZ());
            BlockState s = level.getBlockState(q);
            if (!loose(s)) break;
            level.setBlock(q, st, 2);
        }
    }

    /**
     * Continues {@code st} upward from {@code start} into the real cavern roof, if rock is within {@code max} blocks. The
     * measured roof is a 2-block grid cut off at the height scan's limit, so mounts built to it could end short of the rock.
     * Whatever hangs from the roof (vines, crystals, dripstone) is no roof: the fill goes through it, and two blocks into the
     * rock behind.
     */
    private static void fillUp(WorldGenLevel level, BlockPos start, BlockState st, int hi, int max) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        int y = start.getY() + 1, end = Math.min(hi, start.getY() + max + 1);
        while (y <= end && !rock(level.getBlockState(q.set(start.getX(), y, start.getZ())))) y++;
        if (y > end) return;
        int stop = Math.min(hi, y + 1);
        for (int k = start.getY() + 1; k <= stop; k++) {
            q.set(start.getX(), k, start.getZ());
            if (!level.getBlockState(q).is(Blocks.BEDROCK)) level.setBlock(q, st, 2);
        }
    }

    /** Whether a block is part of the cavern's rock (or a building joined to it) and not something that hangs from it. */
    static boolean rock(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced()) return false;
        return s.isSolidRender() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS) && !s.is(Blocks.AMETHYST_BLOCK) && !s.is(Blocks.BUDDING_AMETHYST) && !s.is(Blocks.SEA_LANTERN)
                && !s.is(Blocks.PRISMARINE_BRICKS) && !s.is(Blocks.MOSS_BLOCK) && !s.is(Blocks.SHROOMLIGHT) && !s.is(Blocks.PEARLESCENT_FROGLIGHT) && !s.is(Blocks.VERDANT_FROGLIGHT) && !s.is(Blocks.OCHRE_FROGLIGHT);
    }

    static boolean loose(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced()) return true;
        return s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL) || s.is(BlockTags.DIRT) || s.is(Blocks.CLAY)
                || s.is(Blocks.MUD) || s.is(Blocks.PACKED_MUD) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)
                || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.SOUL_SAND) || s.is(Blocks.POINTED_DRIPSTONE);
    }
}
