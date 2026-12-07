package com.github.xandergos.terraindiffusionmc.pass;

import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** {@code terrain-diffusion-mc:pass_gatehouse}: a fortified gate across a mountain saddle. Sites come from the terrain, not the biome. */
public class PassStructure extends Structure {
    public static final MapCodec<PassStructure> CODEC = simpleCodec(PassStructure::new);

    public PassStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return PassRegistry.STRUCTURE_TYPE;
    }

    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext context) {
        return findGenerationPoint(context);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int chunkX = context.chunkPos().x(), chunkZ = context.chunkPos().z();
        long seed = context.seed();
        PassPlanner.Site site;
        if (LocalTerrainProvider.inFarLookup()) site = PassPlanner.site(seed, chunkX, chunkZ);
        else site = PassSites.get(seed, chunkX, chunkZ).site();
        if (site == null) return Optional.empty();
        PassPlanner.Site s = site;
        return Optional.of(new GenerationStub(new BlockPos(s.x(), s.y(), s.z()), builder -> {
            int minY = Math.max(context.heightAccessor().getMinY() + 1, s.y() - 40);
            int maxY = Math.min(context.heightAccessor().getMaxY() - 1, s.y() + 30);
            builder.addPiece(new PassPiece(s, seed, minY, maxY));
        }));
    }
}
