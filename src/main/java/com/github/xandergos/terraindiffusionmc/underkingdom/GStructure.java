package com.github.xandergos.terraindiffusionmc.underkingdom;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * {@code terrain-diffusion-mc:underkingdom_grounds}: the land, the outer wall and the levels below an Underkingdom. A
 * Minecraft structure may only reach 8 chunks, so the world is covered by a fixed grid of 8 by 8 chunk tiles; a tile
 * becomes a structure when a kingdom's plan reaches into it. All tiles of a kingdom share one plan.
 */
public class GStructure extends Structure {
    public static final MapCodec<GStructure> CODEC = simpleCodec(GStructure::new);
    static final int TILE = 8;

    public GStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return KRegistry.GROUNDS_TYPE;
    }

    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext context) {
        return findGenerationPoint(context);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!TerrainDiffusionConfig.kingdomGrounds() || LocalTerrainProvider.inFarLookup()) return Optional.empty();
        int x0 = context.chunkPos().getMinBlockX(), z0 = context.chunkPos().getMinBlockZ(), size = TILE * 16;
        int minY = context.heightAccessor().getMinY();
        GPlan plan = KSites.groundsAt(context.seed(), x0, z0, size, minY);
        if (plan == null) return Optional.empty();
        int top = Math.min(context.heightAccessor().getMaxY() - 1, Math.max(plan.F + 140, plan.river == null ? 0 : GPlan.SEA + 40));
        return Optional.of(new GenerationStub(new BlockPos(x0 + size / 2, plan.F, z0 + size / 2), builder ->
                builder.addPiece(new GPiece(plan, new BoundingBox(x0, minY + 1, z0, x0 + size - 1, top, z0 + size - 1)))));
    }
}
