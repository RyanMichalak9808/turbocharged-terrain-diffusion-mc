package com.github.xandergos.terraindiffusionmc.underlands;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.overboost.vault.VaultBuilder;
import com.github.xandergos.terraindiffusionmc.telemetry.WorldgenTelemetry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Post-decoration pass for Terrain Diffusion chunks: glow lichen on the host rock of exposed ore
 * motherlodes, cliff scaffolding in tall caverns ({@link CaveScaffolding}), and the Abyssal Vaults.
 */
public final class UnderlandsDecorator {
    private static final int LICHEN_ATTEMPTS = 192;
    /** About one chunk in this many that has an underlands floor gets a vault. */
    private static final int VAULT_RARITY = 56;
    /** Vaults may only start in chunks whose x and z are multiples of this. */
    private static final int VAULT_SPACING = 3;

    private UnderlandsDecorator() {
    }

    public static void decorate(WorldGenLevel level, ChunkAccess chunk) {
        UnderlandsSeed seed = Turbine.seed();
        if (seed == null) return;
        WorldgenTelemetry.begin(WorldgenTelemetry.Stage.UNDERLANDS_DECOR);
        try {
            decorate(level, chunk, seed);
        } finally {
            WorldgenTelemetry.end(WorldgenTelemetry.Stage.UNDERLANDS_DECOR, chunk.getPos());
        }
    }

    private static void decorate(WorldGenLevel level, ChunkAccess chunk, UnderlandsSeed seed) {
        UnderlandsLayout layout = seed.layout;
        int cx = chunk.getPos().getMinBlockX();
        int cz = chunk.getPos().getMinBlockZ();
        RandomSource random = RandomSource.create(UnderlandsSeed.mix(seed.seed ^ (cx * 341873128712L) ^ (cz * 132897987541L)));
        // Mountain rooms sit above sea level, far over any Underkingdom, so they come before its check.
        com.github.xandergos.terraindiffusionmc.mountain.MountainCaveDecor.decorate(level, chunk, layout, seed.seed);
        if (referencedNear(level, chunk, 0, st -> st instanceof net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure)) {
            com.github.xandergos.terraindiffusionmc.shaft.MineshaftLights.place(level, chunk, seed.seed);
        }
        // an Underkingdom is dressed by its own design: no scaffolding, vault or lichen clutter inside it
        if (inKingdom(level, chunk)) return;
        if (TerrainDiffusionConfig.motherlodesEnabled()) lichen(level, chunk, layout, random, cx, cz);
        double scaffolding = com.github.xandergos.terraindiffusionmc.world.WorldStyle.miningStrata() ? TerrainDiffusionConfig.strataScaffolding() : 0;
        if (scaffolding > 0) {
            // Own random stream, so vault placement is unchanged from 3.9.x.
            long scaffoldSeed = UnderlandsSeed.mix(seed.seed ^ 0x5CAFL ^ (cx * 341873128712L) ^ (cz * 132897987541L));
            // Cheapest test first (3.16.12): most chunks never roll for scaffolding, so they skip the
            // tower check entirely. The roll is made on a copy of the stream, and tryBuild gets a fresh
            // one with the same seed, so it sees exactly the draws it always did.
            if (CaveScaffolding.wouldTry(RandomSource.create(scaffoldSeed), scaffolding) && !nearShaftTower(level, chunk) && !com.github.xandergos.terraindiffusionmc.ironspire.SSites.around(cx >> 4, cz >> 4)) {
                CaveScaffolding.tryBuild(level, layout, RandomSource.create(scaffoldSeed), cx, cz, scaffolding);
            }
        }
        if (TerrainDiffusionConfig.abyssalVaultsEnabled() && rollVault(random, chunk.getPos().x(), chunk.getPos().z())) {
            // Overboost's vault assembler grows a modular vault over whatever open floor is here.
            VaultBuilder.Result built = VaultBuilder.tryPlace(level, layout, random.nextLong(), cx + 8, cz + 8);
            WorldgenTelemetry.vault(built, cx, cz);
        }
    }

    /**
     * Whether this chunk tries for a vault. A vault (up to 46 blocks across with its doorstep) can
     * only start in every third chunk along x and z, so two vaults never overlap even at high
     * rates; those chunks roll {@value #VAULT_SPACING}x{@value #VAULT_SPACING} times the base chance
     * of 1 in {@value #VAULT_RARITY}, scaled by {@code underlands.abyssal_vault_rate}, so the overall
     * number of vaults is the same as before 3.6.1.
     */
    static boolean rollVault(RandomSource random, int chunkX, int chunkZ) {
        double rate = TerrainDiffusionConfig.abyssalVaultRate();
        if (rate <= 0) return false;
        if (Math.floorMod(chunkX, VAULT_SPACING) != 0 || Math.floorMod(chunkZ, VAULT_SPACING) != 0) return false;
        return random.nextDouble() < rate * VAULT_SPACING * VAULT_SPACING / VAULT_RARITY;
    }

    /**
     * Whether a mineshaft tower (shaft, stairway or rail incline, with its lava margin) reaches this
     * chunk or one of its eight neighbours, so it comes within 16 blocks of this chunk: cliff
     * scaffolding (which stays within 14 blocks of the chunk centre) built there could land inside
     * the shaft (3.16.4).
     */
    private static boolean nearShaftTower(WorldGenLevel level, ChunkAccess chunk) {
        // Placement math first (3.16.12): towers are at most one per 44x44-chunk cell, so for nearly
        // every chunk no tower start can be in reach and no chunk needs reading. Pure arithmetic: it
        // never reads or waits for another chunk.
        if (!com.github.xandergos.terraindiffusionmc.shaft.ShaftTowerReach.couldReach(level, chunk.getPos())) return false;
        return referencedNear(level, chunk, 1,
                st -> st instanceof com.github.xandergos.terraindiffusionmc.shaft.ShaftTowerStructure);
    }

    /** Whether an Underkingdom's bounds cover this chunk. */
    public static boolean inKingdom(WorldGenLevel level, ChunkAccess chunk) {
        return kingdom(level, chunk, 0);
    }

    /** Whether this chunk or one beside it belongs to an Underkingdom. */
    public static boolean nearKingdom(WorldGenLevel level, ChunkAccess chunk) {
        return kingdom(level, chunk, 1);
    }

    private static boolean kingdom(WorldGenLevel level, ChunkAccess chunk, int radius) {
        return referencedNear(level, chunk, radius,
                st -> st instanceof com.github.xandergos.terraindiffusionmc.underkingdom.KStructure
                        || st instanceof com.github.xandergos.terraindiffusionmc.underkingdom.GStructure);
    }

    /** Whether this spot is underground in a chunk of an Underkingdom; the land above one grows as anywhere else. */
    public static boolean underKingdom(WorldGenLevel level, net.minecraft.core.BlockPos pos) {
        return pos.getY() < level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ()) - 8
                && inKingdom(level, level.getChunk(pos));
    }

    /**
     * Whether a structure matching {@code wanted} has its bounding box over any chunk within
     * {@code radius} chunks of this one. It reads only the structure references those chunks
     * already carry (a reference marks every chunk a start's box covers), and only chunks this
     * generation region holds.
     *
     * <p>3.16.8 to 3.16.10 asked the region's StructureManager for starts two chunks out. The
     * region does not hold those chunks during the features step, so every call made Minecraft
     * build a full crash report (with system details) before the exception was caught. On Windows
     * with broken performance counters each report took about 6 s, all generation workers queued
     * behind it, and new worlds sat at "Preparing spawn area" for many minutes (3.16.11). The
     * level's own StructureManager is no answer either: it blocks the worker until the neighbours
     * exist (the 3.16.4 to 3.16.7 deadlock).</p>
     */
    public static boolean referencedNear(WorldGenLevel level, ChunkAccess chunk, int radius,
                                          java.util.function.Predicate<net.minecraft.world.level.levelgen.structure.Structure> wanted) {
        var cp = chunk.getPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                ChunkAccess c;
                if (dx == 0 && dz == 0) {
                    c = chunk;
                } else if (level instanceof net.minecraft.server.level.WorldGenRegion region
                        && region.hasChunk(cp.x() + dx, cp.z() + dz)) {
                    c = region.getChunk(cp.x() + dx, cp.z() + dz);
                } else {
                    continue;
                }
                if (c == null) continue;
                for (var e : c.getAllReferences().entrySet()) {
                    if (!e.getValue().isEmpty() && wanted.test(e.getKey())) return true;
                }
            }
        }
        return false;
    }

    private static boolean isHostRock(BlockState s) {
        return s.is(Blocks.CALCITE) || s.is(Blocks.TUFF) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.GRANITE);
    }

    private static void lichen(WorldGenLevel level, ChunkAccess chunk, UnderlandsLayout layout, RandomSource random, int cx, int cz) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos side = new BlockPos.MutableBlockPos();
        int minY = layout.minY() + 6;
        for (int i = 0; i < LICHEN_ATTEMPTS; i++) {
            int x = cx + random.nextInt(16);
            int z = cz + random.nextInt(16);
            int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x & 15, z & 15) - 8;
            if (top <= minY) continue;
            int y = minY + random.nextInt(top - minY);
            pos.set(x, y, z);
            if (!level.getBlockState(pos).isAir()) continue;
            for (Direction d : Direction.values()) {
                side.setWithOffset(pos, d);
                if (isHostRock(level.getBlockState(side))) {
                    level.setBlock(pos, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(d), true), 2);
                    break;
                }
            }
        }
    }
}
