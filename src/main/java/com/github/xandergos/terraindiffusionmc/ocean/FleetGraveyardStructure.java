package com.github.xandergos.terraindiffusionmc.ocean;

import com.github.xandergos.terraindiffusionmc.config.TerrainDiffusionConfig;
import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.structures.ShipwreckPieces;

import java.util.Optional;

/**
 * {@code terrain-diffusion-mc:fleet_graveyard}: three to five vanilla shipwrecks tangled together
 * on a shallow sandbar or reef, instead of one lonely wreck.
 *
 * <p>The site test reads only the terrain heights at the start chunk and four points 24 blocks
 * out (all 3-15 blocks under the surface), so it costs nothing extra during world loading. A
 * {@code /locate} search screens on the coarse map and runs the real test only near shallow water. The wrecks are vanilla's own shipwreck
 * pieces (vanilla templates, vanilla loot), so a vanilla client sees nothing unusual.</p>
 */
public class FleetGraveyardStructure extends Structure {
    public static final MapCodec<FleetGraveyardStructure> CODEC = simpleCodec(FleetGraveyardStructure::new);

    public FleetGraveyardStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return OceanRegistry.FLEET_GRAVEYARD;
    }

    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext context) {
        return findGenerationPoint(context);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!TerrainDiffusionConfig.fleetGraveyards() || !OceanBathymetry.active()) return Optional.empty();
        int cx = context.chunkPos().getMinBlockX() + 8, cz = context.chunkPos().getMinBlockZ() + 8;
        if (com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider.inFarLookup()) {
            // /locate: coarse screen first, then the real test (see HarborPlanner.exact).
            int approx = TerrainColumns.surfaceY(cx, cz);
            if (approx < 36 || approx > 66) return Optional.empty();
            if (System.nanoTime() - com.github.xandergos.terraindiffusionmc.pipeline.LocalTerrainProvider.farLookupOpenedNanos()
                    > com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner.LOCATE_BUDGET_NANOS) return Optional.empty();
        }
        boolean ok = com.github.xandergos.terraindiffusionmc.ocean.harbor.HarborPlanner.exact(() -> {
            TerrainColumns.Cursor c = new TerrainColumns.Cursor();
            int[][] probes = {{0, 0}, {24, 0}, {-24, 0}, {0, 24}, {0, -24}};
            for (int[] o : probes) {
                int s = c.surfaceY(cx + o[0], cz + o[1]);
                if (s < 48 || s > 60) return false;
            }
            return true;
        });
        if (!ok) return Optional.empty();
        TerrainColumns.Cursor cur = new TerrainColumns.Cursor();
        return Optional.of(new GenerationStub(new BlockPos(cx, 90, cz), builder -> {
            RandomSource r = RandomSource.create(context.seed() ^ (cx * 341873128712L) ^ (cz * 132897987541L) ^ 0xF1EE7L);
            int n = 3 + r.nextInt(3);
            Rotation base = Rotation.getRandom(r);
            for (int k = 0; k < n; k++) {
                // Wrecks lie roughly along one current, piled within ~30 blocks of each other.
                double ang = k * 2.39996 + r.nextDouble() * 0.6;
                int dist = k == 0 ? 0 : 10 + r.nextInt(18);
                int x = cx + (int) Math.round(Math.cos(ang) * dist);
                int z = cz + (int) Math.round(Math.sin(ang) * dist);
                Rotation rot = r.nextFloat() < 0.6f ? base.getRotated(r.nextBoolean() ? Rotation.NONE : Rotation.CLOCKWISE_180)
                        : Rotation.getRandom(r);
                boolean beached = cur.surfaceY(x, z) >= 58 && r.nextFloat() < 0.5f;
                ShipwreckPieces.addRandomPiece(context.structureTemplateManager(), new BlockPos(x, 90, z), rot, builder, r, beached);
            }
        }));
    }
}
