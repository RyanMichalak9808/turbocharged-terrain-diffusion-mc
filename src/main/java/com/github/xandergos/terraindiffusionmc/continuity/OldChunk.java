package com.github.xandergos.terraindiffusionmc.continuity;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A saved chunk read straight from its NBT, without loading it into the world: how far it was generated, and where the
 * natural ground lies. Trees, plants, water and buildings are looked through, like Minecraft's own old-chunk blending does.
 */
final class OldChunk {
    /** Sample columns inside a chunk along each axis; the outermost ones touch the neighbours. */
    static final int[] AT = {0, 5, 10, 15};
    static final int SAMPLES = 16;
    static final int NO_GROUND = Integer.MIN_VALUE;

    /**
     * The stages before a chunk has blocks. Every other name means blocks: what follows is called differently in every few
     * versions of Minecraft (noise, surface, carvers; terrain), and an old chunk still has the old name.
     */
    private static final List<String> BEFORE_BLOCKS = List.of("empty", "structure_starts", "structure_references", "biomes");
    /** A column whose ground is not found this far down is left out. */
    private static final int LOOK_DOWN = 96;
    private static final Map<String, Boolean> GROUND = new ConcurrentHashMap<>();
    private static final Set<Block> EXTRA_GROUND = Set.of(Blocks.GRAVEL, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.SMOOTH_SANDSTONE,
            Blocks.SMOOTH_RED_SANDSTONE, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.CLAY, Blocks.CALCITE, Blocks.BASALT,
            Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.OBSIDIAN, Blocks.MAGMA_BLOCK, Blocks.SOUL_SAND, Blocks.SOUL_SOIL,
            Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.PACKED_MUD, Blocks.PACKED_ICE, Blocks.BLUE_ICE,
            Blocks.PRISMARINE, Blocks.DARK_PRISMARINE, Blocks.DRIPSTONE_BLOCK, Blocks.MOSS_BLOCK, Blocks.PALE_MOSS_BLOCK);

    private final CompoundTag tag;
    final int stage;

    OldChunk(CompoundTag tag) {
        this.tag = tag;
        String status = tag.getStringOr("Status", "empty");
        int colon = status.indexOf(':');
int at = BEFORE_BLOCKS.indexOf(colon < 0 ? status : status.substring(colon + 1));
        this.stage = at < 0 ? BEFORE_BLOCKS.size() : at;
    }

    /** Whether the chunk has blocks already, so that its ground cannot change any more. */
    boolean hasTerrain() {
        return stage == BEFORE_BLOCKS.size();
    }

    /** Whether the chunk has asked its surroundings which structures reach into it; a later answer never gets there. */
    boolean knowsStructures() {
        return stage >= BEFORE_BLOCKS.indexOf("structure_references");
    }

    CompoundTag structureStarts() {
        return tag.getCompoundOrEmpty("structures").getCompoundOrEmpty("starts");
    }

    private static boolean ground(String id) {
        return GROUND.computeIfAbsent(id, name -> {
            Identifier key = Identifier.tryParse(name);
            Block b = key == null ? null : BuiltInRegistries.BLOCK.getOptional(key).orElse(null);
            if (b == null) return false;
            Holder<Block> h = b.builtInRegistryHolder();
            return EXTRA_GROUND.contains(b) || h.is(BlockTags.BASE_STONE_OVERWORLD) || h.is(BlockTags.DIRT) || h.is(BlockTags.SAND)
                    || h.is(BlockTags.TERRACOTTA) || name.endsWith("_ore") || name.endsWith("dirt") || name.endsWith("grass_block")
                    || name.endsWith("podzol") || name.endsWith("mycelium") || name.endsWith("mud") || name.endsWith("terracotta");
        });
    }

    /** A paletted array as Minecraft saves it (a block is "id" since 26.3, "Name" before): names, and indices that never cross from one long into the next. */
    private record Palette(String[] names, long @Nullable [] data, int bits) {
        static Palette of(CompoundTag container, boolean blocks, int cells) {
            ListTag list = container.getListOrEmpty("palette");
            String[] names = new String[list.size()];
            for (int i = 0; i < names.length; i++) {
                int at = i;
                names[i] = blocks ? list.getCompound(i).map(c -> c.getStringOr("id", c.getStringOr("Name", ""))).orElseGet(() -> list.getStringOr(at, ""))
                        : list.getStringOr(i, "");
            }
            long[] data = container.getLongArray("data").orElse(null);
            int bits = Math.max(blocks ? 4 : 1, 32 - Integer.numberOfLeadingZeros(Math.max(1, names.length - 1)));
            if (data != null && data.length < Math.ceilDiv(cells, 64 / bits)) data = null;
            return new Palette(names, data, bits);
        }

        String get(int cell) {
            if (names.length == 0) return "";
            if (data == null) return names[0];
            int per = 64 / bits;
            int i = (int) (data[cell / per] >>> cell % per * bits & (1L << bits) - 1);
            return i < names.length ? names[i] : "";
        }
    }

    /** First free Y above the natural ground of each sample column ({@link #NO_GROUND} where none was found), row by row in z. */
    int[] ground() {
        Map<Integer, Palette> sections = new HashMap<>();
        int high = Integer.MIN_VALUE, low = Integer.MAX_VALUE;
        for (var t : tag.getListOrEmpty("sections")) {
            if (!(t instanceof CompoundTag s) || !s.contains("block_states")) continue;
            int y = s.getByteOr("Y", (byte) 0);
            Palette p = Palette.of(s.getCompoundOrEmpty("block_states"), true, 4096);
            low = Math.min(low, y);
            sections.put(y, p);
            boolean empty = true;
            for (String n : p.names) empty &= n.endsWith("air");
            if (!empty) high = Math.max(high, y);
        }
        int[] out = new int[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            int x = AT[i & 3], z = AT[i >> 2];
            out[i] = NO_GROUND;
            int first = NO_GROUND;
            for (int y = high * 16 + 15; high != Integer.MIN_VALUE && y >= low * 16; y--) {
                Palette p = sections.get(y >> 4);
                if (p == null) continue;
                String name = p.get((y & 15) << 8 | z << 4 | x);
                if (name.isEmpty() || name.endsWith(":air") || name.endsWith("cave_air")) continue;
                if (first == NO_GROUND) first = y;
                if (ground(name)) {
                    out[i] = y + 1;
                    break;
                }
                // Deep water is passed for free: a sea floor may lie far below the surface.
                if (name.equals("minecraft:water")) first = y;
                if (first - y > LOOK_DOWN) break;
            }
        }
        return out;
    }

    /** The biome on top of each sample column, at the 4 block cell it lies in. */
    String[] surfaceBiomes(int[] ground) {
        Map<Integer, Palette> sections = new HashMap<>();
        for (var t : tag.getListOrEmpty("sections")) {
            if (t instanceof CompoundTag s && s.contains("biomes")) {
                sections.put((int) s.getByteOr("Y", (byte) 0), Palette.of(s.getCompoundOrEmpty("biomes"), false, 64));
            }
        }
        String[] out = new String[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            if (ground[i] == NO_GROUND) continue;
            int y = ground[i] + 4;
            Palette p = sections.get(y >> 4);
            if (p != null) out[i] = p.get((y & 15) >> 2 << 4 | AT[i >> 2] >> 2 << 2 | AT[i & 3] >> 2);
        }
        return out;
    }
}
