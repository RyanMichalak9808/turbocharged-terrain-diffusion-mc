package com.github.xandergos.terraindiffusionmc.world;

/**
 * A regular grid of block positions: sizes in samples, the block position of the first sample, and
 * the step between samples in blocks. Minecraft 26.3 has a vanilla class for this; 26.2 does not, so
 * the 26.2 build carries its own with the same index order (Y fastest, then X, then Z).
 */
public record DensityVolume(int sizeX, int sizeY, int sizeZ, int minBlockX, int minBlockY, int minBlockZ,
                            int stepBlockX, int stepBlockY, int stepBlockZ) {
    public DensityVolume {
        if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) throw new IllegalArgumentException("Empty volume " + sizeX + "x" + sizeY + "x" + sizeZ);
        if (stepBlockX <= 0 || stepBlockY <= 0 || stepBlockZ <= 0) throw new IllegalArgumentException("Steps must be positive");
    }

    public DensityVolume(int sizeX, int sizeY, int sizeZ, int minBlockX, int minBlockY, int minBlockZ) {
        this(sizeX, sizeY, sizeZ, minBlockX, minBlockY, minBlockZ, 1, 1, 1);
    }

    public int size() {
        return sizeX * sizeY * sizeZ;
    }

    public int indexUnchecked(int x, int y, int z) {
        return (z * sizeX + x) * sizeY + y;
    }

    public int blockX(int x) {
        return minBlockX + x * stepBlockX;
    }

    public int blockY(int y) {
        return minBlockY + y * stepBlockY;
    }

    public int blockZ(int z) {
        return minBlockZ + z * stepBlockZ;
    }

    /** The sample index of a block position, or -1 when it is not a sample of this grid. */
    public int indexOfBlock(int blockX, int blockY, int blockZ) {
        int dx = blockX - minBlockX, dy = blockY - minBlockY, dz = blockZ - minBlockZ;
        if (dx < 0 || dy < 0 || dz < 0) return -1;
        if (dx % stepBlockX != 0 || dy % stepBlockY != 0 || dz % stepBlockZ != 0) return -1;
        int x = dx / stepBlockX, y = dy / stepBlockY, z = dz / stepBlockZ;
        return x < sizeX && y < sizeY && z < sizeZ ? indexUnchecked(x, y, z) : -1;
    }
}
