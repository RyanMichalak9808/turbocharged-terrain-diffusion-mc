package com.github.xandergos.terraindiffusionmc.pass;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Mountain pass gatehouse, one piece. Coordinates: {@code w} runs along the route (through the gate), {@code u} along
 * the ridge (the wall). The wall spans the notch from cliff to cliff, 5 thick, with a level crest 7 above the pass floor;
 * both ends run into the mountain ({@link PassPlanner#end}); the gate is 3 wide and 4 high with a
 * chiselled lintel and a portcullis of iron bars; two hollow towers (ladder, lantern, door on the road side, opening onto
 * the walkway) flank it; a cobblestone road with lantern posts runs 28 blocks each way. Every block comes from code, and
 * each chunk builds only its own columns, so the result is identical whatever order chunks generate in.
 */
public class PassPiece extends StructurePiece {
    private final int sx, sy, sz, left, right;
    private final boolean alongX;
    private final long seed;

    public PassPiece(PassPlanner.Site s, long seed, int minY, int maxY) {
        super(PassRegistry.PIECE, 0, boxOf(s, minY, maxY));
        this.sx = s.x();
        this.sy = s.y();
        this.sz = s.z();
        this.alongX = s.routeAlongX();
        this.left = s.left();
        this.right = s.right();
        this.seed = seed;
        this.setOrientation(null);
    }

    public PassPiece(CompoundTag tag) {
        super(PassRegistry.PIECE, tag);
        this.sx = tag.getIntOr("sx", 0);
        this.sy = tag.getIntOr("sy", 64);
        this.sz = tag.getIntOr("sz", 0);
        this.alongX = tag.getBooleanOr("alongX", true);
        int half = tag.getIntOr("half", 20); // before 3.26.3 both sides were equally long
        this.left = tag.getIntOr("left", half);
        this.right = tag.getIntOr("right", half);
        this.seed = tag.getLongOr("seed", 0L);
        this.setOrientation(null);
    }

    private static BoundingBox boxOf(PassPlanner.Site s, int minY, int maxY) {
        int along = PassPlanner.ROAD + 4, low = s.left() + 4, high = s.right() + 4;
        return s.routeAlongX() ? new BoundingBox(s.x() - along, minY, s.z() - low, s.x() + along, maxY, s.z() + high)
                : new BoundingBox(s.x() - low, minY, s.z() - along, s.x() + high, maxY, s.z() + along);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("sx", sx);
        tag.putInt("sy", sy);
        tag.putInt("sz", sz);
        tag.putBoolean("alongX", alongX);
        tag.putInt("left", left);
        tag.putInt("right", right);
        tag.putLong("seed", seed);
    }

    private static final int TOWER_U = 6;

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        Build b = new Build(level, chunkBB);
        BoundingBox box = getBoundingBox();
        int x0 = Math.max(box.minX(), chunkBB.minX()), x1 = Math.min(box.maxX(), chunkBB.maxX());
        int z0 = Math.max(box.minZ(), chunkBB.minZ()), z1 = Math.min(box.maxZ(), chunkBB.maxZ());
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int u = alongX ? z - sz : x - sx, w = alongX ? x - sx : z - sz;
                if (Math.abs(w) <= 2 && u >= -left && u <= right) b.wallColumn(x, z, u, w);
                else if (Math.abs(u) <= 1 && Math.abs(w) <= PassPlanner.ROAD) b.road(x, z, w);
                else if (Math.abs(u) == 2 && Math.abs(w) > 3 && Math.abs(w) <= PassPlanner.ROAD && Math.floorMod(Math.abs(w), 8) == 4) b.lampPost(x, z);
            }
        }
    }

    private final class Build {
        final WorldGenLevel level;
        final BoundingBox chunk;
        final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        final Direction plusW = alongX ? Direction.EAST : Direction.SOUTH;

        Build(WorldGenLevel level, BoundingBox chunk) {
            this.level = level;
            this.chunk = chunk;
        }

        BlockState get(int x, int y, int z) {
            return level.getBlockState(p.set(x, y, z));
        }

        void set(int x, int y, int z, BlockState s) {
            if (y <= level.getMinY() || y >= level.getMaxY()) return;
            level.setBlock(p.set(x, y, z), s, 2);
            if (s.is(BlockTags.FENCES) || s.is(Blocks.IRON_BARS)) level.getChunk(p).markPosForPostProcessing(p.immutable());
        }

        int hash(int x, int y, int z) {
            int h = x * 0x27d4eb2d + y * 0x165667b1 + z * 0x9E3779B1 + (int) seed * 31;
            h ^= h >>> 15;
            h *= 0x2c1b3c6d;
            h ^= h >>> 12;
            return h & 0x7fffffff;
        }

        BlockState brick(int x, int y, int z) {
            int r = hash(x, y, z) % 100;
            return (r < 74 ? Blocks.STONE_BRICKS : r < 88 ? Blocks.MOSSY_STONE_BRICKS : r < 96 ? Blocks.CRACKED_STONE_BRICKS : Blocks.COBBLESTONE)
                    .defaultBlockState();
        }

        boolean loose(BlockState s) {
            return s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || !s.getFluidState().isEmpty();
        }

        /** Top solid ground: not air, water, plants, leaves or logs. */
        int ground(int x, int z) {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            for (; y > level.getMinY() + 1; y--) {
                BlockState s = get(x, y, z);
                if (loose(s)) continue;
                return y;
            }
            return y;
        }

        void clearAbove(int x, int z, int from, int to) {
            for (int y = from; y <= to; y++) {
                BlockState s = get(x, y, z);
                if (!s.isAir() && (loose(s) || s.is(Blocks.SNOW))) set(x, y, z, Blocks.AIR.defaultBlockState());
            }
        }

        void road(int x, int z, int w) {
            int g = ground(x, z);
            if (g < 63) return;
            int r = hash(x, 0, z) % 100;
            set(x, g, z, (r < 50 ? Blocks.COBBLESTONE : r < 75 ? Blocks.DIRT_PATH : r < 90 ? Blocks.GRAVEL : Blocks.MOSSY_COBBLESTONE).defaultBlockState());
            clearAbove(x, z, g + 1, g + 4);
        }

        void lampPost(int x, int z) {
            int g = ground(x, z);
            if (g < 63) return;
            set(x, g + 1, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
            set(x, g + 2, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
            set(x, g + 3, z, Blocks.LANTERN.defaultBlockState());
        }

        void wallColumn(int x, int z, int u, int w) {
            int g = ground(x, z);
            int au = Math.abs(u), aw = Math.abs(w);
            boolean gate = au <= 1;
            int crest = sy + 7;
            int tu = TOWER_U;
            boolean tower = Math.abs(au - tu) <= 2 && aw <= 2;
            if (g >= crest && !gate && !tower) return; // inside the mountain
            int uc = u < 0 ? -tu : tu;
            int top = tower ? crest + 6 : crest;
            int floor = Math.min(g, sy) - 3;
            // masonry body
            for (int y = Math.max(level.getMinY() + 2, floor); y <= top; y++) {
                BlockState cur = get(x, y, z);
                boolean inside = tower && Math.abs(u - uc) <= 1 && aw <= 1;
                BlockState put;
                if (gate && y >= sy && y <= sy + 3) {
                    put = Blocks.AIR.defaultBlockState();
                    if (w == 0 && y >= sy + 2) put = Blocks.IRON_BARS.defaultBlockState();
                } else if (gate && y == sy + 4) {
                    put = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                } else if (gate && y == sy - 1) {
                    put = Blocks.COBBLESTONE.defaultBlockState();
                } else if (inside && y >= sy && y < top) {
                    put = y == crest ? brick(x, y, z) : Blocks.AIR.defaultBlockState();
                } else if (inside && y == top) {
                    put = brick(x, y, z);
                } else {
                    put = brick(x, y, z);
                }
                if (y > g || gate || loose(cur) || !cur.getFluidState().isEmpty() || y >= g - 2 || y >= sy) set(x, y, z, put);
            }
            // tower: openings, ladder, lamp
            if (tower) {
                int du = u - uc;
                int doorSide = w > 0 ? 1 : 0;
                // door on the road side (+w face) and one opening to the walkway on the wall side
                if (w == 2 && du == 0) {
                    set(x, sy, z, Blocks.AIR.defaultBlockState());
                    set(x, sy + 1, z, Blocks.AIR.defaultBlockState());
                }
                int wallSide = u < 0 ? -1 : 1;
                if (w == 0 && du == 2 * wallSide) {
                    set(x, crest + 1, z, Blocks.AIR.defaultBlockState());
                    set(x, crest + 2, z, Blocks.AIR.defaultBlockState());
                }
                if (w == -1 && du == 0) {
                    BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, plusW);
                    for (int y = sy; y <= crest + 1; y++) {
                        if (y == crest) { set(x, y, z, Blocks.AIR.defaultBlockState()); }
                        set(x, y, z, ladder);
                    }
                }
                if (w == 1 && du == 0) set(x, sy, z, Blocks.LANTERN.defaultBlockState());
                if (w == 1 && du == 0) set(x, sy - 1, z, brick(x, sy - 1, z));
                // crenellated roof ring
                if ((Math.abs(du) == 2 || aw == 2) && ((x + z) & 1) == 0) set(x, top + 1, z, brick(x, top + 1, z));
            } else {
                // walkway: parapets on both faces, clear air above
                clearAbove(x, z, crest + 1, crest + 4);
                if (aw == 2 && ((Math.abs(u)) & 1) == 0) set(x, crest + 1, z, brick(x, crest + 1, z));
                else if (aw == 0 && hash(x, 1, z) % 40 == 0) set(x, crest + 1, z, Blocks.LANTERN.defaultBlockState());
            }
        }
    }
}
