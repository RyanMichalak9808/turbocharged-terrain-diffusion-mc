package com.github.xandergos.terraindiffusionmc.ocean;

import com.github.xandergos.terraindiffusionmc.world.TerrainColumns;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.Map;

/**
 * A vanilla shipwreck (vanilla templates and loot tables) whose seabed height comes from the
 * terrain tiles instead of {@code WorldGenLevel.getHeight}. Vanilla's shipwreck piece samples the
 * heightmap over its whole footprint, which reaches 2 chunks away from the chunk being generated;
 * that is an "unsafe terrain read" under C2ME. Reading the tiles has no such limit.
 */
public class FleetWreckPiece extends TemplateStructurePiece {
    private static final BlockPos PIVOT = new BlockPos(4, 0, 15);
    private static final String[] OCEAN = {"with_mast", "upsidedown_full", "upsidedown_fronthalf", "upsidedown_backhalf",
            "sideways_full", "sideways_fronthalf", "sideways_backhalf", "rightsideup_full", "rightsideup_fronthalf",
            "rightsideup_backhalf", "with_mast_degraded", "upsidedown_full_degraded", "upsidedown_fronthalf_degraded",
            "upsidedown_backhalf_degraded", "sideways_full_degraded", "sideways_fronthalf_degraded",
            "sideways_backhalf_degraded", "rightsideup_full_degraded", "rightsideup_fronthalf_degraded",
            "rightsideup_backhalf_degraded"};
    private static final String[] BEACHED = {"with_mast", "sideways_full", "sideways_fronthalf", "sideways_backhalf",
            "rightsideup_full", "rightsideup_fronthalf", "rightsideup_backhalf"};
    private static final Map<String, ResourceKey<LootTable>> LOOT = Map.of(
            "map_chest", BuiltInLootTables.SHIPWRECK_MAP,
            "treasure_chest", BuiltInLootTables.SHIPWRECK_TREASURE,
            "supply_chest", BuiltInLootTables.SHIPWRECK_SUPPLY);

    private final boolean beached;
    private boolean levelled;

    public FleetWreckPiece(StructureTemplateManager manager, Identifier template, BlockPos pos, Rotation rot, boolean beached) {
        super(OceanRegistry.WRECK_PIECE, 0, manager, template, template.toString(), settings(rot), pos);
        this.beached = beached;
    }

    public FleetWreckPiece(StructureTemplateManager manager, CompoundTag tag) {
        super(OceanRegistry.WRECK_PIECE, tag, manager,
                id -> settings(tag.read("Rot", Rotation.LEGACY_CODEC).orElseThrow()));
        this.beached = tag.getBooleanOr("isBeached", false);
        this.levelled = tag.getBooleanOr("levelled", false);
    }

    public static FleetWreckPiece random(StructureTemplateManager manager, BlockPos pos, Rotation rot, RandomSource r, boolean beached) {
        String[] names = beached ? BEACHED : OCEAN;
        Identifier id = Identifier.withDefaultNamespace("shipwreck/" + names[r.nextInt(names.length)]);
        return new FleetWreckPiece(manager, id, pos, rot, beached);
    }

    private static StructurePlaceSettings settings(Rotation rot) {
        return new StructurePlaceSettings().setRotation(rot).setMirror(Mirror.NONE).setRotationPivot(PIVOT)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putBoolean("isBeached", beached);
        tag.putBoolean("levelled", levelled);
        tag.store("Rot", Rotation.LEGACY_CODEC, placeSettings.getRotation());
    }

    @Override
    protected void handleDataMarker(String marker, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        ResourceKey<LootTable> loot = LOOT.get(marker);
        if (loot != null) RandomizableContainer.setBlockEntityLootTable(level, random, pos.below(), loot);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
        if (!levelled) {
            levelled = true;
            Vec3i size = template.getSize();
            TerrainColumns.Cursor c = new TerrainColumns.Cursor();
            int min = level.getMaxY() + 1;
            long sum = 0;
            int n = Math.max(1, size.getX() * size.getZ());
            for (int dx = 0; dx < size.getX(); dx++) {
                for (int dz = 0; dz < size.getZ(); dz++) {
                    // The tile surface reads one block above the placed sea floor, so a hull set on
                    // surfaceY + 1 floated a block or more over the seabed (3.16.10); vanilla sets
                    // it on the first free block above the floor.
                    int h = c.surfaceY(templatePosition.getX() + dx, templatePosition.getZ() + dz) + (beached ? 1 : 0);
                    if (beached) h = Math.max(h, 63);
                    min = Math.min(min, h);
                    sum += h;
                }
            }
            int y = beached ? min - size.getY() / 2 - random.nextInt(3) : (int) (sum / n);
            templatePosition = new BlockPos(templatePosition.getX(), y, templatePosition.getZ());
        }
        super.postProcess(level, structures, generator, random, chunkBB, chunkPos, referencePos);
    }
}
