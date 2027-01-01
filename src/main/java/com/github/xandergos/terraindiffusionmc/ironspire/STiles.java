package com.github.xandergos.terraindiffusionmc.ironspire;

import com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * {@code terrain-diffusion-mc:ironspire_grounds}: the building itself. It is wider than a Minecraft structure may be, so
 * the world is covered by a grid of 8 by 8 chunk tiles, and a tile becomes a structure when an Ironspire reaches into it.
 */
public class STiles extends Structure {
    public static final MapCodec<STiles> CODEC = simpleCodec(STiles::new);
    private static final int SIZE = 8 * 16;

    public STiles(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SRegistry.TILES;
    }

    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext context) {
        return findGenerationPoint(context);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (LocalTerrainProvider.inFarLookup()) return Optional.empty();
        int x0 = context.chunkPos().getMinBlockX(), z0 = context.chunkPos().getMinBlockZ(), minY = context.heightAccessor().getMinY();
        SPlan p = SSites.reaching(context.seed(), x0, z0, SIZE, minY, context.heightAccessor().getMaxY());
        if (p == null) return Optional.empty();
        SSites.begin(p);
        int low = Math.max(minY + 1, p.G + SPlan.BOTTOM - 4), top = Math.min(context.heightAccessor().getMaxY() - 1, p.G + SPlan.TOP + 4);
        return Optional.of(new GenerationStub(new BlockPos(x0 + SIZE / 2, p.G, z0 + SIZE / 2), builder ->
                builder.addPiece(new SPiece(p, new BoundingBox(x0, low, z0, x0 + SIZE - 1, top, z0 + SIZE - 1)))));
    }
}
