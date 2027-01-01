package com.github.xandergos.terraindiffusionmc.ironspire;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** {@code terrain-diffusion-mc:ironspire}: what /locate finds, in the chunk of the tower. */
public class SStructure extends Structure {
    public static final MapCodec<SStructure> CODEC = simpleCodec(SStructure::new);

    public SStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SRegistry.TYPE;
    }

    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext context) {
        return findGenerationPoint(context);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        SPlan p = SSites.towerIn(context.seed(), context.chunkPos().x(), context.chunkPos().z(), context.heightAccessor().getMinY(), context.heightAccessor().getMaxY());
        if (p == null) return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(p.cx, p.G + 1, p.cz), builder -> builder.addPiece(new SMark(p))));
    }
}
