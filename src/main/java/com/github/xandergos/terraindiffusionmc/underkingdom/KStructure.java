package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** {@code terrain-diffusion-mc:underkingdom}: a walled city with a hanging palace in a big underlands cavern. Sites come from the cave field, not the biome. */
public class KStructure extends Structure {
    public static final MapCodec<KStructure> CODEC = simpleCodec(KStructure::new);

    public KStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return KRegistry.STRUCTURE_TYPE;
    }

    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext context) {
        return findGenerationPoint(context);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int chunkX = context.chunkPos().x(), chunkZ = context.chunkPos().z();
        long seed = context.seed();
        KModel m;
        if (LocalTerrainProvider.inFarLookup()) {
            // /locate: only the site matters, the cavern is never built
            m = KSites.locateModel(seed, chunkX, chunkZ);
        } else {
            m = KSites.get(seed, chunkX, chunkZ).model();
        }
        if (!LocalTerrainProvider.inFarLookup() && com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.kingdomGrounds()) {
            // a city begun before an update stands where its grounds expect it, as it was planned then
            var begun = OldKingdoms.centredNear(chunkX, chunkZ, context.heightAccessor().getMinY());
            if (begun != null) {
                int low = Math.max(context.heightAccessor().getMinY() + 1, begun.plaza() - 16), high = Math.min(context.heightAccessor().getMaxY() - 1, begun.plaza() + 136);
                if (begun.city(low, high) != null) {
                    return Optional.of(new GenerationStub(new BlockPos(begun.centreX(), begun.plaza(), begun.centreZ()), builder -> builder.addPiece(begun.city(low, high))));
                }
            } else if (m != null && KSites.kingdomAt(seed, m.cx - 8, m.cz - 8, 16, context.heightAccessor().getMinY()) == null) {
                return Optional.empty();  // no grounds, no city: old land would cut this kingdom off
            }
        }
        if (m == null) return Optional.empty();
        KModel model = m;
        return Optional.of(new GenerationStub(new BlockPos(model.cx, model.f, model.cz), builder -> {
            int minY = Math.max(context.heightAccessor().getMinY() + 1, model.f - 16);
            int maxY = Math.min(context.heightAccessor().getMaxY() - 1, model.f + 136);
            builder.addPiece(new KPiece(model, KSites.citySeed(seed, model), minY, maxY,
                    com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig.kingdomGrounds() ? context.heightAccessor().getMinY() : 0));
        }));
    }
}
