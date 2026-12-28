package com.github.xandergos.terraindiffusionmc.ocean.harbor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * Builds harbor elements block by block, clipped to the chunk being generated.
 *
 * <p>The rule that keeps harbors from floating: every wall, tower, quay and bastion column is
 * extended downward by {@link #fillDownToStone} through water, sand, gravel, dirt, clay and mud
 * until it meets natural rock (stone, deepslate, andesite, tuff, granite and kin), with mossy and
 * cracked bricks within four blocks of the water line, and wall feet flare out one or two blocks
 * as stepped footings on the sea bed. Houses instead step with the hillside on stone basements.</p>
 */
final class HarborBuilder {
    static final int SEA = 63;
    static final int MAX_FOUNDATION = 110;

    private final WorldGenLevel level;
    private final BoundingBox chunk;
    private final RandomSource rnd;
    private final boolean citadel;
    private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

    HarborBuilder(WorldGenLevel level, BoundingBox chunk, long seed, boolean citadel) {
        this.level = level;
        this.chunk = chunk;
        this.rnd = RandomSource.create(seed);
        this.citadel = citadel;
    }

    /** Villagers wait until the whole piece is built, then stand only in clear interior air. */
    private final java.util.List<int[]> pendingVillagers = new java.util.ArrayList<>();

    void finish() {
        for (int[] v : pendingVillagers) {
            outer:
            for (int dy = 0; dy <= 1; dy++) {
                for (int r = 0; r <= 2; r++) {
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                            int x = v[0] + dx, y = v[1] + dy, z = v[2] + dz;
                            if (!in(x, z)) continue;
                            if (!get(x, y, z).isAir() || !get(x, y + 1, z).isAir() || !get(x, y + 2, z).isAir()) continue;
                            BlockState below = get(x, y - 1, z);
                            if (below.isAir() || !below.getFluidState().isEmpty() || !below.isFaceSturdy(level, new BlockPos(x, y - 1, z), Direction.UP)) continue;
                            placeVillager(x, y, z);
                            break outer;
                        }
                    }
                }
            }
        }
    }

    // ===========================================================================================
    // Primitives
    // ===========================================================================================

    boolean in(int x, int z) {
        return x >= chunk.minX() && x <= chunk.maxX() && z >= chunk.minZ() && z <= chunk.maxZ();
    }

    BlockState get(int x, int y, int z) {
        return level.getBlockState(p.set(x, y, z));
    }

    void set(int x, int y, int z, BlockState s) {
        if (!in(x, z) || y <= level.getMinY() || y >= level.getMaxY()) return;
        level.setBlock(p.set(x, y, z), s, 2);
        if (s.is(BlockTags.FENCES) || s.is(Blocks.IRON_BARS) || s.is(BlockTags.WALLS) || s.getBlock() instanceof StairBlock
                || s.is(Blocks.GLASS_PANE)) {
            level.getChunk(p).markPosForPostProcessing(p.immutable());
        }
    }

    static BlockState st(Block b) {
        return b.defaultBlockState();
    }

    /** Natural rock a foundation may stand on. */
    static boolean rock(BlockState s) {
        return s.is(Blocks.STONE) || s.is(Blocks.DEEPSLATE) || s.is(Blocks.ANDESITE) || s.is(Blocks.TUFF) || s.is(Blocks.GRANITE)
                || s.is(Blocks.DIORITE) || s.is(Blocks.CALCITE) || s.is(Blocks.BASALT) || s.is(Blocks.SMOOTH_BASALT)
                || s.is(Blocks.BLACKSTONE) || s.is(Blocks.BEDROCK) || s.is(Blocks.SANDSTONE) || s.is(Blocks.DRIPSTONE_BLOCK)
                || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.OBSIDIAN)
                || com.github.xandergos.terraindiffusionmc.compat.mc.McCompat.isOre(s);
    }

    /** Loose stuff a foundation pushes through: water, sediment, soil, plants, snow, ice, air. */
    static boolean loose(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced()) return true;
        return s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL) || s.is(BlockTags.DIRT) || s.is(Blocks.CLAY)
                || s.is(Blocks.MUD) || s.is(Blocks.PACKED_MUD) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE)
                || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS)
                || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(BlockTags.CORAL_BLOCKS) || s.is(BlockTags.CORALS)
                || s.is(Blocks.SEA_PICKLE) || s.is(Blocks.SUSPICIOUS_SAND) || s.is(Blocks.SUSPICIOUS_GRAVEL)
                || s.is(Blocks.BLUE_ICE) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.SOUL_SAND) || s.is(Blocks.BUBBLE_COLUMN)
                || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MUDDY_MANGROVE_ROOTS) || s.is(Blocks.MANGROVE_ROOTS);
    }

    /** Stonework for a foundation or wall at height y: weathered near the water line. */
    BlockState masonry(int y) {
        float r = rnd.nextFloat();
        if (Math.abs(y - (SEA - 1)) <= 4) {
            return r < 0.45f ? st(Blocks.MOSSY_STONE_BRICKS) : r < 0.75f ? st(Blocks.CRACKED_STONE_BRICKS)
                    : r < 0.88f ? st(Blocks.MOSSY_COBBLESTONE) : st(Blocks.STONE_BRICKS);
        }
        if (citadel) {
            if (y < SEA - 5) return r < 0.5f ? st(Blocks.DEEPSLATE_BRICKS) : r < 0.8f ? st(Blocks.STONE_BRICKS) : st(Blocks.COBBLED_DEEPSLATE);
            return r < 0.7f ? st(Blocks.STONE_BRICKS) : r < 0.85f ? st(Blocks.CRACKED_STONE_BRICKS) : st(Blocks.POLISHED_ANDESITE);
        }
        if (y < SEA - 5) return r < 0.55f ? st(Blocks.STONE_BRICKS) : r < 0.85f ? st(Blocks.COBBLESTONE) : st(Blocks.MOSSY_STONE_BRICKS);
        return r < 0.78f ? st(Blocks.STONE_BRICKS) : r < 0.9f ? st(Blocks.MOSSY_STONE_BRICKS) : st(Blocks.CRACKED_STONE_BRICKS);
    }

    /**
     * fillDownToStone: from just below {@code fromY}, replaces water, sediment, soil and air with
     * masonry until natural rock, at most {@value #MAX_FOUNDATION} blocks.
     */
    void fillDownToStone(int x, int z, int fromY) {
        if (!in(x, z)) return;
        int floor = level.getMinY() + 1;
        for (int y = fromY - 1, n = 0; y > floor && n < MAX_FOUNDATION; y--, n++) {
            BlockState s = get(x, y, z);
            if (rock(s)) return;
            if (!loose(s) && !s.is(Blocks.STONE_BRICKS) && n > 0) return;
            set(x, y, z, masonry(y));
        }
    }

    /** Fills from below {@code fromY} down to any solid ground (houses: stepping basements). */
    void fillToGround(int x, int z, int fromY, BlockState with) {
        if (!in(x, z)) return;
        for (int y = fromY - 1, n = 0; y > level.getMinY() + 1 && n < 40; y--, n++) {
            BlockState s = get(x, y, z);
            if (!s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS)) return;
            set(x, y, z, with);
        }
    }

    /** Clears natural blocks (terrain, plants, trees) from y0 to y1 inclusive; water below sea level stays water. */
    void clear(int x, int z, int y0, int y1) {
        if (!in(x, z)) return;
        for (int y = y0; y <= y1; y++) {
            BlockState s = get(x, y, z);
            if (s.isAir()) continue;
            if (!loose(s) && !rock(s)) continue; // keep other harbor blocks
            set(x, y, z, y < SEA ? st(Blocks.WATER) : st(Blocks.AIR));
        }
    }

    /** Top solid ground (not plants, leaves, logs, water). */
    int ground(int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        if (y <= level.getMinY()) y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        for (; y > level.getMinY() + 1; y--) {
            BlockState s = get(x, y, z);
            if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)
                    || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) || s.is(Blocks.BUBBLE_COLUMN)) continue;
            return y;
        }
        return y;
    }

    // ===========================================================================================
    // Dispatch
    // ===========================================================================================

    void build(HarborElement e) {
        int[] v = e.v();
        switch (e.type()) {
            case HarborElement.WALL -> wall(v[0], v[1], v[2], v[3], v[4], v[5]);
            case HarborElement.TOWER -> tower(v[0], v[1], v[2], v[3], v[4]);
            case HarborElement.QUAY -> quay(v[0], v[1], v[2], v[3], v[4], v[5]);
            case HarborElement.PIER -> pier(v[0], v[1], v[2], v[3]);
            case HarborElement.SHIP -> ship(v[0], v[1], v[2] / 100f, v[3] / 100f, v[4]);
            case HarborElement.HOUSE -> house(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7]);
            case HarborElement.STREET -> street(v[0], v[1], v[2], v[3]);
            case HarborElement.PLAZA -> plaza(v[0], v[1], v[2], v[3]);
            case HarborElement.CRANE -> crane(v[0], v[1], v[2] / 100f, v[3] / 100f);
            case HarborElement.SLIPWAY -> slipway(v[0], v[1], v[2], v[3]);
            case HarborElement.GATE -> gate(v[0], v[1], v[2] / 100f, v[3] / 100f, v[4]);
            case HarborElement.CHAIN_GATE -> chainGate(v[0], v[1], v[2], v[3], v[4]);
            case HarborElement.DRYDOCK -> drydock(v[0], v[1], v[2], v[3], v[4]);
            case HarborElement.CANNON -> cannon(v[0], v[1], v[2], v[3]);
            case HarborElement.BASIN -> basin(v[0], v[1], v[2], v[3]);
            default -> {
            }
        }
    }

    /**
     * Dredges the harbor basin: TTD coasts shelve gently, so a cove is often only 2-4 blocks deep.
     * Columns whose bed is under water (or at the waterline) are dug down to floorY, ramping up over
     * the outer 6 blocks, with a gravel and sand bed; dry land is never touched.
     */
    void basin(int cx, int cz, int radius, int floorY) {
        for (int x = Math.max(cx - radius, chunk.minX()); x <= Math.min(cx + radius, chunk.maxX()); x++) {
            for (int z = Math.max(cz - radius, chunk.minZ()); z <= Math.min(cz + radius, chunk.maxZ()); z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d > radius) continue;
                int g = ground(x, z);
                if (g > SEA - 1) continue;
                int target = floorY + (int) Math.max(0, Math.round((d - (radius - 6)) * (SEA - 2 - floorY) / 6.0));
                if (target >= g) continue;
                for (int y = target; y <= Math.min(g, SEA - 1); y++) set(x, y, z, Blocks.WATER.defaultBlockState());
                set(x, target - 1, z, ((x * 31 + z * 17) & 3) == 0 ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
            }
        }
    }

    /** Columns of the chunk within the element's box. */
    int x0(int[] box) {
        return Math.max(box[0], chunk.minX());
    }

    int x1(int[] box) {
        return Math.min(box[2], chunk.maxX());
    }

    int z0(int[] box) {
        return Math.max(box[1], chunk.minZ());
    }

    int z1(int[] box) {
        return Math.min(box[3], chunk.maxZ());
    }

    static float t(float x, float z, float x1, float z1, float x2, float z2) {
        float vx = x2 - x1, vz = z2 - z1;
        float l2 = vx * vx + vz * vz;
        return l2 <= 1e-6f ? 0f : Math.max(0f, Math.min(1f, ((x - x1) * vx + (z - z1) * vz) / l2));
    }

    // ===========================================================================================
    // Walls and towers
    // ===========================================================================================

    void wall(int ax, int az, int bx, int bz, int crest, int width) {
        float half = width / 2f;
        int[] box = {Math.min(ax, bx) - width - 3, Math.min(az, bz) - width - 3, Math.max(ax, bx) + width + 3, Math.max(az, bz) + width + 3};
        float len = (float) Math.max(1, Math.hypot(bx - ax, bz - az));
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float d = HarborPlanner.distToSeg(x + 0.5f, z + 0.5f, ax + 0.5f, az + 0.5f, bx + 0.5f, bz + 0.5f);
                if (d <= half) {
                    for (int y = Math.max(level.getMinY() + 2, SEA - 30); y <= crest; y++) {
                        BlockState s = get(x, y, z);
                        if (y < crest - 30 && rock(s)) continue;
                        if (loose(s) || rock(s) || s.isAir()) set(x, y, z, masonry(y));
                    }
                    fillDownToStone(x, z, Math.max(level.getMinY() + 2, SEA - 30));
                    clear(x, z, crest + 1, crest + 4);
                    // Crenellations on both edges, walkway in the middle.
                    if (d > half - 1f) {
                        float along = t(x + 0.5f, z + 0.5f, ax, az, bx, bz) * len;
                        if (((int) Math.floor(along)) % 3 != 0) set(x, crest + 1, z, masonry(crest + 1));
                    } else if (rnd.nextFloat() < 0.02f) {
                        set(x, crest + 1, z, st(Blocks.LANTERN));
                    }
                } else if (d <= half + 2f) {
                    // Stepped footing on the sea bed: 2 high next to the wall, 1 high beyond.
                    int g = ground(x, z);
                    if (g >= SEA - 1) continue;
                    int h = d <= half + 1f ? 2 : 1;
                    for (int y = g + 1; y <= Math.min(g + h, SEA - 2); y++) set(x, y, z, masonry(y));
                    fillDownToStone(x, z, g + 1);
                }
            }
        }
    }

    void tower(int cx, int cz, int r, int top, int kind) {
        boolean square = kind == HarborElement.TOWER_KEEP || kind == HarborElement.TOWER_BASTION;
        int[] box = {cx - r - 3, cz - r - 3, cx + r + 3, cz + r + 3};
        int walk = kind == HarborElement.TOWER_ROUND ? top - 5 : -1;
        int base = Integer.MAX_VALUE;
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float dx = x - cx, dz = z - cz;
                float d = square ? Math.max(Math.abs(dx), Math.abs(dz)) : (float) Math.sqrt(dx * dx + dz * dz);
                if (d > r + 0.5f) {
                    if (d <= r + 2.5f) {
                        int g = ground(x, z);
                        if (g < SEA - 1) {
                            for (int y = g + 1; y <= Math.min(g + (d <= r + 1.5f ? 2 : 1), SEA - 2); y++) set(x, y, z, masonry(y));
                            fillDownToStone(x, z, g + 1);
                        }
                    }
                    continue;
                }
                int g = ground(x, z);
                base = Math.min(base, g);
                boolean shell = d > r - 0.6f;
                int solidTo = Math.max(g, SEA + 1);
                for (int y = Math.min(g, SEA - 30); y <= top; y++) {
                    if (y <= solidTo || shell) {
                        BlockState s = get(x, y, z);
                        if (y <= g - 30 && rock(s)) continue;
                        set(x, y, z, masonry(y));
                    } else {
                        // Hollow interior with a floor every 6 blocks.
                        boolean floor = (y - solidTo) % 6 == 0;
                        set(x, y, z, floor ? st(Blocks.SPRUCE_PLANKS) : st(Blocks.AIR));
                    }
                }
                fillDownToStone(x, z, Math.min(g, SEA - 30));
                // Ladder on the east inner wall.
                if (!shell && Math.round(dx) == r - 1 && Math.round(dz) == 0) {
                    for (int y = solidTo + 1; y < top; y++) {
                        set(x, y, z, st(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.WEST));
                    }
                }
                // Parapet.
                if (shell && (Math.round(dx) + Math.round(dz)) % 2 == 0) set(x, top + 1, z, masonry(top + 1));
                // Doorways: onto the wall walk for wall towers, at street level for the others.
                boolean axis = Math.round(dx) == 0 || Math.round(dz) == 0;
                if (shell && axis) {
                    int dy = walk > 0 ? walk + 1 : Math.max(g, SEA) + 1;
                    if (walk > 0 || Math.round(dz) == 0) {
                        set(x, dy, z, st(Blocks.AIR));
                        set(x, dy + 1, z, st(Blocks.AIR));
                    }
                }
            }
        }
        // 3.16.4: guard chests (weapons and armor) on the floors of wall and bastion towers
        if (kind == HarborElement.TOWER_ROUND || kind == HarborElement.TOWER_BASTION || kind == HarborElement.TOWER_KEEP) {
            int solid = Math.max(ground(cx, cz), SEA + 1);
            int k = 0;
            for (int fy = solid + 6; fy < top - 2 && k < 3; fy += 6, k++) {
                chest(cx - 1, fy + 1, cz, k == 0 ? BuiltInLootTables.VILLAGE_WEAPONSMITH
                        : k == 1 ? BuiltInLootTables.VILLAGE_ARMORER : BuiltInLootTables.BASTION_OTHER, rnd);
            }
        }
        // Tops.
        switch (kind) {
            case HarborElement.TOWER_LIGHTHOUSE -> lanternRoom(cx, cz, top, Blocks.SEA_LANTERN);
            case HarborElement.TOWER_BEACON -> brazier(cx, cz, top);
            case HarborElement.TOWER_KEEP -> pyramidRoof(cx, cz, r, top + 1);
            default -> {
                if (in(cx, cz)) set(cx, top + 1, cz, st(Blocks.LANTERN));
            }
        }
    }

    /** Lighthouse lantern room: glass ring round a light, a slab cap. */
    void lanternRoom(int cx, int cz, int top, Block light) {
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                int d = Math.max(Math.abs(x - cx), Math.abs(z - cz));
                for (int y = top + 1; y <= top + 4; y++) {
                    if (d == 2) set(x, y, z, (Math.abs(x - cx) == 2 && Math.abs(z - cz) == 2) ? st(Blocks.STONE_BRICK_WALL) : st(Blocks.GLASS));
                    else set(x, y, z, st(Blocks.AIR));
                }
                set(x, top + 5, z, st(Blocks.STONE_BRICK_SLAB));
            }
        }
        set(cx, top + 1, cz, st(light));
        set(cx, top + 2, cz, st(Blocks.GLOWSTONE));
        set(cx, top + 3, cz, st(light));
    }

    /** Beacon brazier: an ever-burning fire on netherrack in a ring of campfires, visible far out to sea. */
    void brazier(int cx, int cz, int top) {
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                int d = Math.max(Math.abs(x - cx), Math.abs(z - cz));
                if (d <= 1) {
                    set(x, top + 1, z, st(Blocks.NETHERRACK));
                    set(x, top + 2, z, st(Blocks.FIRE));
                } else {
                    set(x, top + 1, z, st(Blocks.POLISHED_BLACKSTONE_BRICKS));
                    if ((x + z) % 2 == 0) set(x, top + 2, z, st(Blocks.CAMPFIRE));
                }
            }
        }
        set(cx + 3, top + 1, cz, st(Blocks.SHROOMLIGHT));
        set(cx - 3, top + 1, cz, st(Blocks.SHROOMLIGHT));
    }

    void pyramidRoof(int cx, int cz, int r, int y0) {
        for (int k = 0; k <= r; k++) {
            for (int x = cx - r + k; x <= cx + r - k; x++) {
                for (int z = cz - r + k; z <= cz + r - k; z++) {
                    set(x, y0 + k, z, st(Blocks.DEEPSLATE_TILES));
                }
            }
        }
        set(cx, y0 + r + 1, cz, st(Blocks.STONE_BRICK_WALL));
    }

    // ===========================================================================================
    // Waterfront
    // ===========================================================================================

    void quay(int ax, int az, int bx, int bz, int y, int width) {
        float half = width / 2f;
        int[] box = {Math.min(ax, bx) - width, Math.min(az, bz) - width, Math.max(ax, bx) + width, Math.max(az, bz) + width};
        float len = (float) Math.max(1, Math.hypot(bx - ax, bz - az));
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float d = HarborPlanner.distToSeg(x + 0.5f, z + 0.5f, ax + 0.5f, az + 0.5f, bx + 0.5f, bz + 0.5f);
                if (d > half) continue;
                boolean edge = d > half - 1f;
                set(x, y, z, edge ? st(Blocks.POLISHED_ANDESITE) : rnd.nextFloat() < 0.15f ? st(Blocks.CRACKED_STONE_BRICKS) : st(Blocks.STONE_BRICKS));
                fillDownToStone(x, z, y);
                clear(x, z, y + 1, y + 12);
                if (edge) {
                    float along = t(x + 0.5f, z + 0.5f, ax, az, bx, bz) * len;
                    int a = (int) Math.floor(along);
                    // Bollards and lamps on the water edge only.
                    boolean waterSide = false;
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        BlockState n = get(x + dir.getStepX(), SEA - 1, z + dir.getStepZ());
                        if (n.is(Blocks.WATER)) waterSide = true;
                    }
                    if (waterSide && a % 6 == 0) set(x, y + 1, z, st(Blocks.SPRUCE_FENCE));
                    if (waterSide && a % 12 == 3) {
                        set(x, y + 1, z, st(Blocks.SPRUCE_FENCE));
                        set(x, y + 2, z, st(Blocks.LANTERN));
                    }
                } else if (rnd.nextFloat() < 0.012f) {
                    set(x, y + 1, z, rnd.nextBoolean() ? st(Blocks.BARREL) : st(Blocks.HAY_BLOCK));
                }
            }
        }
    }

    void pier(int ax, int az, int bx, int bz) {
        int[] box = {Math.min(ax, bx) - 3, Math.min(az, bz) - 3, Math.max(ax, bx) + 3, Math.max(az, bz) + 3};
        float len = (float) Math.max(1, Math.hypot(bx - ax, bz - az));
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float d = HarborPlanner.distToSeg(x + 0.5f, z + 0.5f, ax + 0.5f, az + 0.5f, bx + 0.5f, bz + 0.5f);
                if (d > 1.6f) continue;
                float along = t(x + 0.5f, z + 0.5f, ax, az, bx, bz) * len;
                int a = (int) Math.floor(along);
                set(x, 64, z, st(Blocks.SPRUCE_PLANKS));
                clear(x, z, 65, 70);
                boolean edge = d > 0.9f;
                if (edge && a % 4 == 0) {
                    // Post down to the sea bed.
                    for (int y = 63; y > level.getMinY() + 2; y--) {
                        BlockState s = get(x, y, z);
                        if (!loose(s) || s.is(Blocks.SAND) || s.is(Blocks.GRAVEL) || s.is(BlockTags.DIRT)) break;
                        set(x, y, z, st(Blocks.SPRUCE_LOG));
                    }
                    set(x, 65, z, st(Blocks.SPRUCE_FENCE));
                    if (a % 8 == 0) set(x, 66, z, st(Blocks.LANTERN));
                } else if (edge && a % 4 == 2 && rnd.nextFloat() < 0.5f) {
                    set(x, 65, z, st(Blocks.SPRUCE_FENCE));
                }
            }
        }
    }

    /** A moored cog: planked hull, deck, stern castle with a chest, mast, yard and sail. */
    void ship(int cx, int cz, float dx, float dz, int length) {
        float l = (float) Math.max(0.01, Math.hypot(dx, dz));
        dx /= l;
        dz /= l;
        float px = -dz, pz = dx;
        int reach = length / 2 + 4;
        int[] box = {cx - reach, cz - reach, cx + reach, cz + reach};
        float halfLen = length / 2f;
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float rx = x + 0.5f - cx, rz = z + 0.5f - cz;
                float a = rx * dx + rz * dz, b = rx * px + rz * pz;
                if (a < -halfLen || a > halfLen) continue;
                float u = (a + halfLen) / length;
                float w = 2.6f * (float) Math.pow(Math.max(0, Math.sin(Math.PI * Math.min(0.98, u * 0.92 + 0.06))), 0.6);
                if (Math.abs(b) > w) continue;
                boolean side = Math.abs(b) > w - 1f;
                int keel = 59 + Math.round(Math.abs(b));
                for (int y = keel; y <= 62; y++) set(x, y, z, st(Blocks.SPRUCE_PLANKS));
                set(x, 63, z, side ? st(Blocks.SPRUCE_PLANKS) : st(Blocks.OAK_PLANKS));
                clear(x, z, 64, 76);
                if (side) set(x, 64, z, st(Blocks.SPRUCE_FENCE));
                // Stern castle over the back quarter.
                if (u < 0.22f) {
                    set(x, 64, z, side ? st(Blocks.SPRUCE_PLANKS) : st(Blocks.AIR));
                    set(x, 65, z, side ? st(Blocks.SPRUCE_PLANKS) : st(Blocks.AIR));
                    set(x, 66, z, st(Blocks.SPRUCE_PLANKS));
                    if (side) set(x, 67, z, st(Blocks.SPRUCE_FENCE));
                }
            }
        }
        // Mast, yard and sail amidships, chest in the stern castle.
        int mx = Math.round(cx + dx * 1.5f), mz = Math.round(cz + dz * 1.5f);
        for (int y = 64; y <= 75; y++) set(mx, y, mz, st(Blocks.SPRUCE_LOG));
        for (int k = -3; k <= 3; k++) {
            int sx = Math.round(mx + px * k), sz = Math.round(mz + pz * k);
            if (k != 0) set(sx, 74, sz, st(Blocks.SPRUCE_FENCE));
            int fx = Math.round(sx + dx), fz = Math.round(sz + dz);
            for (int y = 68; y <= 73; y++) {
                if (Math.abs(k) == 3 && (y == 68 || y == 73)) continue;
                set(fx, y, fz, st(Blocks.WOOL.pick(DyeColor.WHITE)));
            }
        }
        int sx = Math.round(cx - dx * (halfLen - 2.5f)), sz = Math.round(cz - dz * (halfLen - 2.5f));
        if (in(sx, sz)) {
            set(sx, 64, sz, st(Blocks.CHEST).setValue(ChestBlock.FACING, Direction.NORTH));
            RandomizableContainer.setBlockEntityLootTable(level, rnd, new BlockPos(sx, 64, sz), BuiltInLootTables.SHIPWRECK_SUPPLY);
        }
        int bx = Math.round(cx + dx * (halfLen + 0.5f)), bz = Math.round(cz + dz * (halfLen + 0.5f));
        set(bx, 64, bz, st(Blocks.SPRUCE_FENCE));
        set(bx, 65, bz, st(Blocks.SPRUCE_FENCE));
    }

    void crane(int x, int z, float dx, float dz) {
        int top = 73;
        for (int y = 65; y <= top; y++) set(x, y, z, st(Blocks.OAK_LOG));
        int ex = x, ez = z;
        for (int k = 1; k <= 4; k++) {
            ex = Math.round(x + dx * k);
            ez = Math.round(z + dz * k);
            Direction.Axis axis = Math.abs(dx) > Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z;
            set(ex, top, ez, st(Blocks.OAK_LOG).setValue(RotatedPillarBlock.AXIS, axis));
        }
        for (int y = top - 1; y >= 67; y--) set(ex, y, ez, st(Blocks.IRON_CHAIN));
        set(ex, 66, ez, st(Blocks.BARREL));
        set(Math.round(x - dx), 65, Math.round(z - dz), st(Blocks.BARREL));
        set(Math.round(x - dx), 66, Math.round(z - dz), st(Blocks.BARREL));
    }

    /** Drydock slipway: a stone ramp into the water carrying the ribs of a ship being built. */
    void slipway(int ax, int az, int bx, int bz) {
        int[] box = {Math.min(ax, bx) - 5, Math.min(az, bz) - 5, Math.max(ax, bx) + 5, Math.max(az, bz) + 5};
        float len = (float) Math.max(1, Math.hypot(bx - ax, bz - az));
        float dx = (bx - ax) / len, dz = (bz - az) / len;
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float d = HarborPlanner.distToSeg(x + 0.5f, z + 0.5f, ax + 0.5f, az + 0.5f, bx + 0.5f, bz + 0.5f);
                if (d > 3.5f) continue;
                float tt = t(x + 0.5f, z + 0.5f, ax, az, bx, bz);
                int y = 64 - Math.round(tt * 8);
                set(x, y, z, d > 2.5f ? st(Blocks.STONE_BRICK_WALL) : st(Blocks.SMOOTH_STONE));
                fillDownToStone(x, z, y);
                clear(x, z, y + 1, Math.max(y + 1, 70));
                if (y + 1 < SEA) for (int yy = y + 1; yy < SEA; yy++) set(x, yy, z, st(Blocks.WATER));
                // Ribs and keel of a hull under construction on the upper half.
                int a = (int) Math.floor(tt * len);
                if (tt < 0.55f && d < 0.6f) set(x, y + 1, z, st(Blocks.SPRUCE_LOG).setValue(RotatedPillarBlock.AXIS,
                        Math.abs(dx) > Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z));
                if (tt < 0.55f && a % 3 == 0 && d <= 2.5f && d > 0.6f) {
                    for (int k = 1; k <= 2 + Math.round(d); k++) set(x, y + k, z, st(Blocks.SPRUCE_FENCE));
                }
            }
        }
    }

    // ===========================================================================================
    // Town
    // ===========================================================================================

    void street(int ax, int az, int bx, int bz) {
        int[] box = {Math.min(ax, bx) - 3, Math.min(az, bz) - 3, Math.max(ax, bx) + 3, Math.max(az, bz) + 3};
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float d = HarborPlanner.distToSeg(x + 0.5f, z + 0.5f, ax + 0.5f, az + 0.5f, bx + 0.5f, bz + 0.5f);
                if (d > 1.7f) continue;
                int g = ground(x, z);
                if (g < SEA - 1) continue;
                BlockState top = get(x, g, z);
                if (!loose(top) && !rock(top)) continue; // already paved by something else
                clear(x, z, g + 1, g + 3);
                float r = rnd.nextFloat();
                set(x, g, z, r < 0.55f ? st(Blocks.COBBLESTONE) : r < 0.8f ? st(Blocks.DIRT_PATH) : r < 0.92f ? st(Blocks.GRAVEL) : st(Blocks.MOSSY_COBBLESTONE));
                fillToGround(x, z, g, st(Blocks.COBBLESTONE));
            }
        }
    }

    void plaza(int cx, int cz, int r, int y) {
        int[] box = {cx - r - 1, cz - r - 1, cx + r + 1, cz + r + 1};
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float d = (float) Math.hypot(x - cx, z - cz);
                if (d > r + 0.5f) continue;
                clear(x, z, y + 1, y + 8);
                boolean ring = ((int) d) % 3 == 0;
                set(x, y, z, ring ? st(Blocks.STONE_BRICKS) : st(Blocks.COBBLESTONE));
                fillToGround(x, z, y, st(Blocks.STONE_BRICKS));
                if (d > r - 0.5f) set(x, y, z, st(Blocks.POLISHED_ANDESITE));
            }
        }
        // Well in the middle, four market stalls round it.
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                boolean centre = x == cx && z == cz;
                set(x, y, z, centre ? st(Blocks.WATER) : st(Blocks.STONE_BRICKS));
                set(x, y + 1, z, centre ? st(Blocks.AIR) : st(Blocks.STONE_BRICK_WALL));
            }
        }
        set(cx, y - 1, cz, st(Blocks.STONE_BRICKS));
        DyeColor[] awnings = {DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.GREEN};
        int[][] stalls = {{r - 2, 0}, {-(r - 2), 0}, {0, r - 2}, {0, -(r - 2)}};
        for (int i = 0; i < 4; i++) {
            int sx = cx + stalls[i][0], sz = cz + stalls[i][1];
            for (int ox = -1; ox <= 1; ox += 2) {
                for (int oz = -1; oz <= 1; oz += 2) {
                    set(sx + ox, y + 1, sz + oz, st(Blocks.SPRUCE_FENCE));
                    set(sx + ox, y + 2, sz + oz, st(Blocks.SPRUCE_FENCE));
                }
            }
            for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) set(sx + ox, y + 3, sz + oz, st(Blocks.WOOL.pick(awnings[i])));
            set(sx, y + 1, sz, i % 2 == 0 ? st(Blocks.BARREL) : st(Blocks.SMOKER));
        }
    }

    /** Local (u, v) of a house to world x; front (door) side at v = d-1. */
    static int hx(int ox, int u, int v, int facing) {
        return switch (facing) {
            case 0 -> ox + u;
            case 1 -> ox - v;
            case 2 -> ox - u;
            default -> ox + v;
        };
    }

    static int hz(int oz, int u, int v, int facing) {
        return switch (facing) {
            case 0 -> oz + v;
            case 1 -> oz + u;
            case 2 -> oz - v;
            default -> oz - u;
        };
    }

    static Direction front(int facing) {
        return switch (facing) {
            case 0 -> Direction.SOUTH;
            case 1 -> Direction.WEST;
            case 2 -> Direction.NORTH;
            default -> Direction.EAST;
        };
    }

    /** u axis direction in the world. */
    static Direction side(int facing) {
        return switch (facing) {
            case 0 -> Direction.EAST;
            case 1 -> Direction.SOUTH;
            case 2 -> Direction.WEST;
            default -> Direction.NORTH;
        };
    }

    void house(int cx, int cz, int w, int d, int floorY, int facing, int kind, int hseed) {
        RandomSource hr = RandomSource.create(hseed * 31L + cx * 7L + cz);
        // Origin so the house is centred on (cx, cz).
        int ox = cx - (hx(0, w / 2, d / 2, facing) - 0), oz = cz - (hz(0, w / 2, d / 2, facing) - 0);
        boolean stone = kind == HarborElement.HOUSE_BARRACKS || kind == HarborElement.HOUSE_WAREHOUSE;
        boolean forge = kind == HarborElement.HOUSE_FORGE;
        int storeys = kind == HarborElement.HOUSE_TAVERN || kind == HarborElement.HOUSE_WAREHOUSE || (w >= 7 && hr.nextFloat() < 0.5f) ? 2 : 1;
        int wallTop = floorY + 4 * storeys;
        boolean timber = hr.nextFloat() < 0.6f;
        BlockState infill = stone ? st(Blocks.STONE_BRICKS) : timber ? st(Blocks.CALCITE) : st(Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE));
        BlockState frame = stone ? st(Blocks.POLISHED_ANDESITE) : st(hr.nextBoolean() ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.STRIPPED_DARK_OAK_LOG);
        Block roofStair = stone || hr.nextFloat() < 0.55f ? Blocks.DEEPSLATE_TILE_STAIRS : Blocks.SPRUCE_STAIRS;
        Block roofFull = roofStair == Blocks.DEEPSLATE_TILE_STAIRS ? Blocks.DEEPSLATE_TILES : Blocks.SPRUCE_PLANKS;
        Direction fr = front(facing), sd = side(facing);
        int roofLayers = (w + 1) / 2;
        for (int u = -1; u <= w; u++) {
            for (int v = -1; v <= d; v++) {
                int x = hx(ox, u, v, facing), z = hz(oz, u, v, facing);
                if (!in(x, z)) continue;
                boolean margin = u < 0 || u >= w || v < 0 || v >= d;
                // Terrace: basement below, cleared air above.
                clear(x, z, floorY + 1, wallTop + roofLayers + 2);
                if (margin) {
                    set(x, floorY, z, st(Blocks.COBBLESTONE));
                    fillToGround(x, z, floorY, st(Blocks.COBBLESTONE));
                    continue;
                }
                fillToGround(x, z, floorY, st(Blocks.STONE_BRICKS));
                set(x, floorY, z, stone ? st(Blocks.STONE_BRICKS) : st(Blocks.SPRUCE_PLANKS));
                boolean edgeU = u == 0 || u == w - 1, edgeV = v == 0 || v == d - 1;
                boolean wallCol = edgeU || edgeV;
                boolean corner = edgeU && edgeV;
                for (int y = floorY + 1; y <= wallTop; y++) {
                    int ly = (y - floorY - 1) % 4; // 0..3 within a storey
                    if (!wallCol) {
                        // Upper floor.
                        if (storeys == 2 && y == floorY + 4) set(x, y, z, st(Blocks.SPRUCE_PLANKS));
                        else set(x, y, z, st(Blocks.AIR));
                        continue;
                    }
                    if (forge && !corner && y <= floorY + 3) {
                        set(x, y, z, st(Blocks.AIR)); // open-sided smithy
                        continue;
                    }
                    BlockState b;
                    if (corner || ly == 3) {
                        b = corner || !frame.hasProperty(RotatedPillarBlock.AXIS) ? frame
                                : frame.setValue(RotatedPillarBlock.AXIS, edgeV ? sd.getAxis() : fr.getAxis());
                    } else {
                        b = infill;
                        // Windows in the middle of each wall run, at eye level.
                        int run = edgeV ? u : v;
                        int runLen = edgeV ? w : d;
                        if (ly == 1 && run > 0 && run < runLen - 1 && run % 2 == 1) b = st(Blocks.GLASS_PANE);
                    }
                    set(x, y, z, b);
                }
            }
        }
        // Door in the middle of the front.
        int du = w / 2, dv = d - 1;
        int dx = hx(ox, du, dv, facing), dz = hz(oz, du, dv, facing);
        if (in(dx, dz)) {
            set(dx, floorY + 1, dz, st(Blocks.SPRUCE_DOOR).setValue(DoorBlock.FACING, fr).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(dx, floorY + 2, dz, st(Blocks.SPRUCE_DOOR).setValue(DoorBlock.FACING, fr).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            if (kind == HarborElement.HOUSE_WAREHOUSE) {
                int ex = hx(ox, du + 1, dv, facing), ez = hz(oz, du + 1, dv, facing);
                set(ex, floorY + 1, ez, st(Blocks.AIR));
                set(ex, floorY + 2, ez, st(Blocks.AIR));
            }
            // Front step and a lantern over the door.
            int sx = dx + fr.getStepX(), sz = dz + fr.getStepZ();
            set(sx, floorY, sz, st(Blocks.COBBLESTONE));
            int lx = hx(ox, du - 1, dv, facing) + fr.getStepX(), lz = hz(oz, du - 1, dv, facing) + fr.getStepZ();
            set(lx, floorY + 3, lz, st(Blocks.LANTERN).setValue(LanternBlock.HANGING, false));
        }
        // Gable roof: ridge along v, slopes down to both u edges.
        for (int k = 0; k < roofLayers; k++) {
            int y = wallTop + 1 + k;
            for (int v = -1; v <= d; v++) {
                for (int u : new int[]{k - 1, w - k}) {
                    int x = hx(ox, u, v, facing), z = hz(oz, u, v, facing);
                    Direction up = u < w / 2f ? sd : sd.getOpposite();
                    set(x, y, z, st(roofStair).setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, Half.BOTTOM));
                }
                // Gable ends.
                if (v == 0 || v == d - 1) {
                    for (int u = k; u <= w - 1 - k; u++) {
                        set(hx(ox, u, v, facing), y, hz(oz, u, v, facing), stone ? st(Blocks.STONE_BRICKS) : st(Blocks.SPRUCE_PLANKS));
                    }
                }
            }
            if (k == roofLayers - 1 && w % 2 == 1) {
                for (int v = -1; v <= d; v++) set(hx(ox, w / 2, v, facing), y, hz(oz, w / 2, v, facing), st(roofFull));
            }
        }
        // Furnishing.
        furnish(ox, oz, w, d, floorY, facing, kind, hr);
    }

    private void furnish(int ox, int oz, int w, int d, int floorY, int facing, int kind, RandomSource hr) {
        int y = floorY + 1;
        Direction sd = side(facing);
        java.util.function.BiConsumer<int[], BlockState> put = (uv, s) -> {
            int px = hx(ox, uv[0], uv[1], facing), pz = hz(oz, uv[0], uv[1], facing);
            set(px, y, pz, s);
            // 3.16.4: barrels in harbor houses hold loot
            if (s.is(Blocks.BARREL) && in(px, pz)) {
                RandomizableContainer.setBlockEntityLootTable(level, hr, new BlockPos(px, y, pz), fishLoot(hr));
            }
        };
        switch (kind) {
            case HarborElement.HOUSE_WAREHOUSE -> {
                for (int v = 1; v < d - 2; v++) {
                    put.accept(new int[]{1, v}, hr.nextBoolean() ? st(Blocks.BARREL) : st(Blocks.HAY_BLOCK));
                    if (hr.nextFloat() < 0.5f) put.accept(new int[]{w - 2, v}, st(Blocks.BARREL));
                }
                chest(hx(ox, w - 2, 1, facing), y, hz(oz, w - 2, 1, facing), fishLoot(hr), hr);
            }
            case HarborElement.HOUSE_TAVERN -> {
                for (int v = 2; v < d - 2; v += 3) {
                    put.accept(new int[]{2, v}, st(Blocks.SPRUCE_FENCE));
                    put.accept(new int[]{w - 3, v}, st(Blocks.SPRUCE_FENCE));
                }
                put.accept(new int[]{1, 1}, st(Blocks.BARREL));
                put.accept(new int[]{2, 1}, st(Blocks.BARREL));
                put.accept(new int[]{w - 2, 1}, st(Blocks.SMOKER));
                chest(hx(ox, w - 2, d - 3, facing), y, hz(oz, w - 2, d - 3, facing), fishLoot(hr), hr);
                put.accept(new int[]{w / 2, d / 2}, st(Blocks.LANTERN));
                spawnVillager(hx(ox, w / 2, d / 2 + 1, facing), y, hz(oz, w / 2, d / 2 + 1, facing));
                spawnVillager(hx(ox, w / 2 - 1, 2, facing), y, hz(oz, w / 2 - 1, 2, facing));
            }
            case HarborElement.HOUSE_BARRACKS -> {
                for (int v = 1; v < d - 2; v += 2) bed(hx(ox, 1, v, facing), y, hz(oz, 1, v, facing), sd, DyeColor.RED);
                chest(hx(ox, w - 2, 1, facing), y, hz(oz, w - 2, 1, facing), BuiltInLootTables.VILLAGE_WEAPONSMITH, hr);
            }
            case HarborElement.HOUSE_FORGE -> {
                put.accept(new int[]{1, 1}, st(Blocks.BLAST_FURNACE));
                put.accept(new int[]{2, 1}, st(Blocks.ANVIL));
                put.accept(new int[]{w - 2, 1}, st(Blocks.SMITHING_TABLE));
                put.accept(new int[]{w - 2, 2}, st(Blocks.LAVA_CAULDRON));
                put.accept(new int[]{1, d - 3}, st(Blocks.GRINDSTONE));
                chest(hx(ox, 1, 3, facing), y, hz(oz, 1, 3, facing), BuiltInLootTables.VILLAGE_ARMORER, hr);
            }
            default -> {
                bed(hx(ox, 1, 1, facing), y, hz(oz, 1, 1, facing), sd, DyeColor.values()[hr.nextInt(16)]);
                BlockState job = switch (hr.nextInt(4)) {
                    case 0 -> st(Blocks.BARREL);
                    case 1 -> st(Blocks.SMOKER);
                    case 2 -> st(Blocks.CARTOGRAPHY_TABLE);
                    default -> st(Blocks.CRAFTING_TABLE);
                };
                put.accept(new int[]{w - 2, 1}, job);
                put.accept(new int[]{w - 2, d - 3}, st(Blocks.LANTERN));
                chest(hx(ox, w - 2, 2, facing), y, hz(oz, w - 2, 2, facing), fishLoot(hr), hr);
                if (hr.nextFloat() < 0.6f) spawnVillager(hx(ox, w / 2, d / 2, facing), y, hz(oz, w / 2, d / 2, facing));
            }
        }
    }

    void bed(int x, int y, int z, Direction along, DyeColor color) {
        int hx2 = x + along.getStepX(), hz2 = z + along.getStepZ();
        if (!in(x, z) || !in(hx2, hz2)) return;
        BlockState b = st(Blocks.BED.pick(color)).setValue(BedBlock.FACING, along);
        set(x, y, z, b.setValue(BedBlock.PART, BedPart.FOOT));
        set(hx2, y, hz2, b.setValue(BedBlock.PART, BedPart.HEAD));
    }

    /** Harbor house loot: fishing gear, catches and sea salvage (3.16.4). */
    static net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> fishLoot(RandomSource r) {
        int k = r.nextInt(12);
        if (k < 3) return BuiltInLootTables.VILLAGE_FISHER;
        if (k < 5) return BuiltInLootTables.FISHING_FISH;
        if (k < 6) return BuiltInLootTables.FISHING_TREASURE;
        if (k < 8) return BuiltInLootTables.FISHING;
        if (k < 10) return BuiltInLootTables.SHIPWRECK_SUPPLY;
        if (k < 11) return BuiltInLootTables.UNDERWATER_RUIN_BIG;
        return BuiltInLootTables.SHIPWRECK_TREASURE;
    }

    void chest(int x, int y, int z, net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot, RandomSource r) {
        if (!in(x, z)) return;
        // Warehouses may already have a loot barrel here. A chunk still being made keeps the old block's contents when one
        // container replaces another, and then drops them with the loot: the chest came out empty (before 3.26.2).
        if (get(x, y, z).hasBlockEntity()) set(x, y, z, st(Blocks.AIR));
        set(x, y, z, st(Blocks.CHEST));
        RandomizableContainer.setBlockEntityLootTable(level, r, new BlockPos(x, y, z), loot);
    }

    void spawnVillager(int x, int y, int z) {
        if (!in(x, z)) return;
        pendingVillagers.add(new int[]{x, y, z});
    }

    private void placeVillager(int x, int y, int z) {
        Villager v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (v == null) return;
        v.snapTo(x + 0.5, y, z + 0.5, rnd.nextFloat() * 360f, 0f);
        v.setPersistenceRequired();
        level.addFreshEntity(v);
    }

    void gate(int x, int z, float dx, float dz, int groundY) {
        float l = (float) Math.max(0.01, Math.hypot(dx, dz));
        dx /= l;
        dz /= l;
        float px = -dz, pz = dx;
        int y0 = Math.max(groundY, SEA + 1);
        // Passage through the wall: 3 wide, 4 tall, 9 deep, with a stone arch and a portcullis.
        for (int a = -5; a <= 5; a++) {
            for (int b = -2; b <= 2; b++) {
                int gx = Math.round(x + dx * a + px * b), gz = Math.round(z + dz * a + pz * b);
                if (!in(gx, gz)) continue;
                if (Math.abs(b) <= 1) {
                    set(gx, y0 - 1, gz, st(Blocks.COBBLESTONE));
                    fillToGround(gx, gz, y0 - 1, st(Blocks.COBBLESTONE));
                    for (int y = y0; y <= y0 + 3; y++) set(gx, y, gz, st(Blocks.AIR));
                    if (a == 0) for (int y = y0 + 2; y <= y0 + 3; y++) set(gx, y, gz, st(Blocks.IRON_BARS));
                } else if (Math.abs(a) <= 4) {
                    for (int y = y0; y <= y0 + 3; y++) {
                        BlockState s = get(gx, y, gz);
                        if (s.isAir() || loose(s)) set(gx, y, gz, masonry(y));
                    }
                }
                set(gx, y0 + 4, gz, Math.abs(b) <= 1 ? st(Blocks.CHISELED_STONE_BRICKS) : masonry(y0 + 4));
            }
        }
        // Flanking towers.
        for (int s = -1; s <= 1; s += 2) {
            tower(Math.round(x + px * 5 * s), Math.round(z + pz * 5 * s), 2, y0 + 11, HarborElement.TOWER_ROUND);
        }
    }

    /**
     * Chain-gate: two lines of iron chain slung just above the water between the bastions, and an
     * overhead stone arch with murder holes (iron bars over openings) high enough for ships.
     */
    void chainGate(int ax, int az, int bx, int bz, int archY) {
        int n = Math.max(Math.abs(bx - ax), Math.abs(bz - az));
        if (n == 0) return;
        Direction.Axis axis = Math.abs(bx - ax) >= Math.abs(bz - az) ? Direction.Axis.X : Direction.Axis.Z;
        float len = (float) Math.hypot(bx - ax, bz - az);
        float px = -(bz - az) / len, pz = (bx - ax) / len;
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            int cx = Math.round(ax + (bx - ax) * t), cz = Math.round(az + (bz - az) * t);
            // Chains sag a little in the middle.
            int sag = Math.round((float) Math.sin(Math.PI * t) * 1.5f);
            set(cx, 65 - sag, cz, st(Blocks.IRON_CHAIN).setValue(RotatedPillarBlock.AXIS, axis));
            set(cx, 68 - sag, cz, st(Blocks.IRON_CHAIN).setValue(RotatedPillarBlock.AXIS, axis));
            // Arch: deck at archY, ring dropping toward the bastions.
            int drop = Math.round((1f - (float) Math.sin(Math.PI * t)) * 9f);
            for (int w = -1; w <= 1; w++) {
                int x = Math.round(cx + px * w), z = Math.round(cz + pz * w);
                boolean hole = w == 0 && i % 4 == 2 && t > 0.15f && t < 0.85f;
                set(x, archY, z, hole ? st(Blocks.IRON_BARS) : masonry(archY));
                for (int y = archY - 1; y >= archY - 1 - drop; y--) {
                    if (hole && y == archY - 1) continue;
                    set(x, y, z, masonry(y));
                }
                if (w != 0) {
                    set(x, archY + 1, z, i % 2 == 0 ? masonry(archY + 1) : st(Blocks.STONE_BRICK_WALL));
                }
            }
        }
    }

    /** A dock basin cut into the rock shelf, stone-lined, with a timber ship-shed over it. */
    void drydock(int ax, int az, int bx, int bz, int width) {
        float half = width / 2f;
        int[] box = {Math.min(ax, bx) - width, Math.min(az, bz) - width, Math.max(ax, bx) + width, Math.max(az, bz) + width};
        float len = (float) Math.max(1, Math.hypot(bx - ax, bz - az));
        float dx = (bx - ax) / len, dz = (bz - az) / len;
        int roof = 75;
        for (int x = x0(box); x <= x1(box); x++) {
            for (int z = z0(box); z <= z1(box); z++) {
                float rx = x + 0.5f - ax, rz = z + 0.5f - az;
                float a = rx * dx + rz * dz, b = -rx * dz + rz * dx;
                if (a < -1 || a > len + 1.5f || Math.abs(b) > half + 1.5f) continue;
                boolean inner = Math.abs(b) <= half - 1 && a <= len - 1;
                if (inner) {
                    clear(x, z, 56, roof - 1);
                    for (int y = 56; y < SEA; y++) set(x, y, z, st(Blocks.WATER));
                    set(x, 55, z, st(Blocks.STONE_BRICKS));
                    fillDownToStone(x, z, 55);
                    if (a > len - 3 && a <= len - 1) set(x, 55, z, st(Blocks.STONE_BRICKS));
                } else {
                    for (int y = 55; y <= 64; y++) set(x, y, z, masonry(y));
                    fillDownToStone(x, z, 55);
                    clear(x, z, 65, roof - 1);
                    // Posts for the shed roof.
                    int ai = (int) Math.floor(a);
                    if (Math.abs(b) <= half + 0.5f && ai % 5 == 0) {
                        for (int y = 65; y < roof; y++) set(x, y, z, st(Blocks.SPRUCE_LOG));
                    }
                }
                if (Math.abs(b) <= half + 1.5f) {
                    set(x, roof, z, Math.abs(b) > half ? st(Blocks.SPRUCE_SLAB).setValue(SlabBlock.TYPE, SlabType.BOTTOM)
                            : st(Blocks.SPRUCE_PLANKS));
                }
            }
        }
    }

    void cannon(int x, int z, int y, int facing) {
        Direction out = front(facing).getOpposite();
        set(x, y, z, st(Blocks.DISPENSER).setValue(DispenserBlock.FACING, out));
        set(x - out.getStepX(), y, z - out.getStepZ(), st(Blocks.COAL_BLOCK));
        set(x - out.getStepX(), y + 1, z - out.getStepZ(), st(Blocks.POLISHED_BLACKSTONE_BUTTON));
    }
}
