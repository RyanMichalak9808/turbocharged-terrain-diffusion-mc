package com.github.xandergos.terraindiffusionmc.continuity;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.jspecify.annotations.Nullable;

/**
 * The plan of a kingdom, as far as the land around it needs to know. The current plan and every frozen older one
 * (package {@code frozen}) implement it, so a kingdom begun by an older version is finished by that version's own code.
 */
public interface BegunKingdom {
    int centreX();

    int centreZ();

    /** World floor the kingdom was planned for. */
    int worldFloor();

    /** Whether anything of the kingdom reaches into a square area. */
    boolean reaches(int x0, int z0, int size);

    /**
     * The highest block of the kingdom's cavern under a square area, {@link Integer#MIN_VALUE} where there is none, or
     * {@link Integer#MAX_VALUE} where a way from the kingdom up to the surface runs through the area.
     */
    int roofUnder(int x0, int z0, int size);

    /** Height of the plaza. */
    int plaza();

    /** Top of the tallest thing a tile may hold. */
    int top();

    /** The piece that builds one tile. */
    StructurePiece tile(BoundingBox box);

    /**
     * The piece that builds the walled city, or null when the kingdom was saved before 3.26.8 and its cavern has to be
     * measured again.
     */
    @Nullable StructurePiece city(int minY, int maxY);

    /** A structure piece that knows the plan it belongs to. */
    interface Tile {
        BegunKingdom kingdom();
    }
}
