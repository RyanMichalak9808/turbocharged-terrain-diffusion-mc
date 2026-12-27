package com.github.xandergos.terraindiffusionmc.compat.compass;

/** Added to Explorer's Compass's search workers. */
public interface StructureWorkerStep {
    /** Runs one tick of the TTD search; false when this isn't a TTD world and the mod should search itself. */
    boolean terrainDiffusion$step();
}
