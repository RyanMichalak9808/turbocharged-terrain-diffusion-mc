package com.github.xandergos.terraindiffusionmc.ocean.harbor;

import com.github.xandergos.terraindiffusionmc.ocean.OceanBathymetry;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.List;
import java.util.Optional;

/**
 * {@code terrain-diffusion-mc:bastion_harbor} and {@code terrain-diffusion-mc:sea_gate_citadel}.
 * Both share one structure set; {@link HarborPlanner} reads the cove and decides which one a site
 * gets, and only the matching structure answers, so {@code /locate structure} finds each kind.
 */
public class HarborStructure extends Structure {
    public static final MapCodec<HarborStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("kind").forGetter(s -> s.kind.id)
    ).apply(i, (settings, kind) -> new HarborStructure(settings, HarborPlanner.Kind.byId(kind))));

    final HarborPlanner.Kind kind;

    public HarborStructure(StructureSettings settings, HarborPlanner.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    public StructureType<?> type() {
        return HarborRegistry.STRUCTURE_TYPE;
    }

    /** Sites come from the shape of the coast, not the biome. */
    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext context) {
        return findGenerationPoint(context);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!OceanBathymetry.active()) return Optional.empty();
        int chunkX = context.chunkPos().x(), chunkZ = context.chunkPos().z();
        long seed = context.seed();
        HarborPlanner.Site site;
        List<HarborElement> plan;
        if (LocalTerrainProvider.inFarLookup()) {
            // /locate: only the site matters, the layout is never built.
            site = HarborPlanner.site(seed, chunkX, chunkZ);
            plan = null;
        } else {
            // Chunk generation: normally answered by the background index (HarborSites).
            HarborSites.Entry e = HarborSites.get(seed, chunkX, chunkZ);
            site = e.site();
            plan = e.plan();
        }
        if (site == null || site.kind() != kind) return Optional.empty();
        BlockPos start = new BlockPos(site.cx(), HarborPlanner.SEA, site.cz());
        HarborPlanner.Site s = site;
        List<HarborElement> p0 = plan;
        return Optional.of(new GenerationStub(start, builder -> {
            List<HarborElement> p = p0 != null ? p0 : HarborPlanner.layout(s, HarborPlanner.terrain(), seed);
            if (p.isEmpty()) return;
            int minY = Math.max(context.heightAccessor().getMinY() + 1, HarborPlanner.SEA - 110);
            int maxY = Math.min(context.heightAccessor().getMaxY() - 1, HarborPlanner.SEA + 120);
            builder.addPiece(new HarborPiece(kind, p, seed ^ (s.cx() * 31L + s.cz()), minY, maxY));
        }));
    }
}
