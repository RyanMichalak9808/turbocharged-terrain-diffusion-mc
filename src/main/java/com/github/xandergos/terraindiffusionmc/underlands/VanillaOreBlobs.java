package com.github.xandergos.terraindiffusionmc.underlands;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.world.TerrainDiffusionBiomeSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.AbstractOreFeature;
import net.minecraft.world.level.levelgen.feature.BlockReplacement;

/** Decides which vanilla ore blobs to skip in Terrain Diffusion worlds. */
public final class VanillaOreBlobs {
    private VanillaOreBlobs() {
    }

    public static boolean skip(AbstractOreFeature feature, ChunkGenerator generator, RandomSource random) {
        if (!(generator.getBiomeSource() instanceof TerrainDiffusionBiomeSource)) return false;
        if (!TerrainDiffusionConfig.motherlodesEnabled()) return false;
        String mode = TerrainDiffusionConfig.vanillaOreBlobs();
        if ("keep".equals(mode)) return false;
        int kind = kind(feature);
        if ((kind & ORE) == 0) return false;
        if ("off".equals(mode)) return true;
        // reduced: keep one in four, diamonds one in eight. Uses its own draw so the kept blobs stay
        // deterministic. Terrain Diffusion's deeper worlds fit vanilla's whole diamond height range
        // (it is cut off at Y -64 in vanilla), so one in four still gave about twice vanilla's diamonds
        // (3.8.5 test: ~7 per chunk at scale 3); one in eight is about vanilla's rate.
        return random.nextInt((kind & DIAMOND) != 0 ? 8 : 4) != 0;
    }

    private static final int ORE = 1, DIAMOND = 2;
    /**
     * What each ore feature places, worked out once: the registry lookups and string tests ran on
     * every placement attempt before (3.16.12). Features are fixed objects for a datapack load;
     * the map is dropped if it ever grows past a few reloads' worth.
     */
    private static final java.util.concurrent.ConcurrentHashMap<AbstractOreFeature, Integer> KINDS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static int kind(AbstractOreFeature feature) {
        Integer k = KINDS.get(feature);
        if (k != null) return k;
        int v = (placesOre(feature) ? ORE : 0) | (placesDiamond(feature) ? DIAMOND : 0);
        if (KINDS.size() > 4096) KINDS.clear();
        KINDS.put(feature, v);
        return v;
    }

    private static boolean placesDiamond(AbstractOreFeature feature) {
        for (BlockReplacement r : feature.targetStates()) {
            if (BuiltInRegistries.BLOCK.getKey(r.state().getBlock()).getPath().contains("diamond")) return true;
        }
        return false;
    }

    private static boolean placesOre(AbstractOreFeature feature) {
        for (BlockReplacement r : feature.targetStates()) {
            String path = BuiltInRegistries.BLOCK.getKey(r.state().getBlock()).getPath();
            if (path.endsWith("_ore") || path.equals("ancient_debris")) return true;
        }
        return false;
    }
}
