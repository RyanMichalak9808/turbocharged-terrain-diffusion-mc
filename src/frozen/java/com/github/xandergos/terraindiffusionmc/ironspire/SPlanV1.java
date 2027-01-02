package com.github.xandergos.terraindiffusionmc.ironspire;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * Where one Ironspire stands. Everything it is built from follows from these few numbers, so every chunk and every later
 * session works from the same plan. Local coordinates: {@code v} runs from the tower toward the gate, {@code u} to the
 * right of it, {@code y} up from the plain inside the ring (0 is its ground block).
 */
public final class SPlanV1 {
    static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    static final int[] YAW = {180, 270, 0, 90};
    static final String[] DIRS = {"north", "east", "south", "west"};

    /** Inner and outer face of the ring wall, and its walkway. */
    static final int RING_IN = 148, RING_OUT = 160, WALK = 24, GALLERY = 12;
    /** Everything up to here is as high as the plain; from there to {@link #REACH} the ground runs out to the land as it is. */
    static final int LEVEL = 174, REACH = 236;
    /** Floor of the caverns below the plain, and the deepest block anything is built at. */
    static final int DEEP = -36, BOTTOM = DEEP - 5;
    /** Height of one full turn of every stair, so also between two levels of the tower. */
    static final int TURN = 12;
    /** Levels of the tower; the first lies one turn above the plain. */
    static final int LEVELS = 10;
    /** The platform between the horns, and the tips of the horns. */
    static final int PLATFORM = TURN * (LEVELS + 1), TOP = PLATFORM + 27;
    /** Middles of the four pits. */
    static final int[][] PITS = {{72, -12}, {-72, -12}, {46, -92}, {-46, -92}};
    static final int PIT_R = 10, CAVE_R = 24;
    /** Behind the centre of the tower: the middle of its stairwell. */
    static final int WELL_V = -7;

    final int cx, cz, G, gate, minY;
    final long seed;

    SPlanV1(int cx, int cz, int G, int gate, int minY, long seed) {
        this.cx = cx;
        this.cz = cz;
        this.G = G;
        this.gate = gate & 3;
        this.minY = minY;
        this.seed = seed;
    }

    void save(CompoundTag t) {
        t.putIntArray("plan", new int[]{cx, cz, G, gate, minY});
        t.putLong("seed", seed);
    }

    static SPlanV1 load(CompoundTag t) {
        int[] p = t.getIntArray("plan").orElse(new int[5]);
        return new SPlanV1(p[0], p[1], p[2], p[3], p[4], t.getLongOr("seed", 0L));
    }

    /** Names this Ironspire in saved data and on its keys. */
    String id() {
        return cx + "_" + cz;
    }

    long key() {
        return ((long) cx << 32 ^ cz & 0xFFFFFFFFL) * 31 + G * 4L + gate + seed * 1_000_003L;
    }

    int u(double x, double z) {
        return (int) Math.floor((x - cx) * DX[gate + 1 & 3] + (z - cz) * DZ[gate + 1 & 3] + 0.5);
    }

    int v(double x, double z) {
        return (int) Math.floor((x - cx) * DX[gate] + (z - cz) * DZ[gate] + 0.5);
    }

    int x(int u, int v) {
        return cx + DX[gate + 1 & 3] * u + DX[gate] * v;
    }

    int z(int u, int v) {
        return cz + DZ[gate + 1 & 3] * u + DZ[gate] * v;
    }

    BlockPos at(int u, int y, int v) {
        return new BlockPos(x(u, v), G + y, z(u, v));
    }

    int u(BlockPos p) {
        return u(p.getX(), p.getZ());
    }

    int v(BlockPos p) {
        return v(p.getX(), p.getZ());
    }

    /** Floor of a level of the tower. */
    static int floor(int level) {
        return TURN * (level + 1);
    }

    /** The level of the tower somebody at this height is on; {@link #LEVELS} on the platform, -1 below the hall. */
    static int level(int y) {
        return Math.min(LEVELS, Math.floorDiv(y - 1, TURN) - 1);
    }

    /** Whether a point belongs to the tower, its stairwell or its horns. */
    static boolean tower(int u, int y, int v) {
        return Math.abs(u) <= 20 && Math.abs(v) <= 20 && y >= 1 && y <= TOP;
    }

    boolean reaches(int x0, int z0, int size) {
        int dx = Math.max(0, Math.max(x0 - cx, cx - x0 - size + 1)), dz = Math.max(0, Math.max(z0 - cz, cz - z0 - size + 1));
        return (long) dx * dx + (long) dz * dz <= (long) REACH * REACH;
    }

    /** A number from 0 to 1 that belongs to a place. */
    float h(int x, int y, int z, int salt) {
        long k = x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL + z * 0x165667B19E3779F9L + salt * 0x27D4EB2F165667C5L + seed;
        k = (k ^ k >>> 32) * 0xD6E8FEB86659FD93L;
        k = (k ^ k >>> 32) * 0xD6E8FEB86659FD93L;
        return ((k ^ k >>> 32) & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Smooth noise from 0 to 1. */
    double noise(double x, double z, int salt) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        double fx = x - xi, fz = z - zi;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = h(xi, 0, zi, salt) * (1 - fx) + h(xi + 1, 0, zi, salt) * fx, b = h(xi, 0, zi + 1, salt) * (1 - fx) + h(xi + 1, 0, zi + 1, salt) * fx;
        return a * (1 - fz) + b * fz;
    }
}
