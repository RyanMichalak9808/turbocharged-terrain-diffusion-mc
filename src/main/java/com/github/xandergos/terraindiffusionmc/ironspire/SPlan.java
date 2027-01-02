package com.github.xandergos.terraindiffusionmc.ironspire;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * Where one Ironspire stands. Everything it is built from follows from these few numbers, so every chunk and every later
 * session works from the same plan. Local coordinates: {@code v} runs from the tower toward the gate, {@code u} to the
 * right of it, {@code y} up from the plain inside the ring (0 is its ground block).
 */
public final class SPlan {
    static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    static final int[] YAW = {180, 270, 0, 90};
    static final String[] DIRS = {"north", "east", "south", "west"};

    /** Inner and outer face of the ring wall, and its walkway. */
    static final int RING_IN = 470, RING_OUT = 500, WALK = 36;
    /** Everything up to here is as high as the plain; from there to {@link #REACH} the ground runs out to the land as it is. */
    static final int LEVEL = 524, REACH = 620;
    /** Floor of the caverns below the plain, and the deepest block anything is built at. */
    static final int DEEP = -46, BOTTOM = DEEP - 13;
    /** Height of one full turn of every stair. */
    static final int TURN = 12;
    /** Levels of the tower. */
    static final int LEVELS = 10;
    /** The lowest floor of the tower, at the head of the great stair. */
    static final int HALL = 14;
    /** Behind the centre of the tower: the middle of its stairwell. */
    static final int WELL_V = -7;

    final int cx, cz, G, gate, minY;
    /** Turns of the stair between two levels of the tower; 0 for a fortress of 3.27, which keeps the shape it was begun with. */
    final int turns;
    final long seed;

    SPlan(int cx, int cz, int G, int gate, int minY, int turns, long seed) {
        this.cx = cx;
        this.cz = cz;
        this.G = G;
        this.gate = gate & 3;
        this.minY = minY;
        this.turns = turns;
        this.seed = seed;
    }

    void save(CompoundTag t) {
        t.putIntArray("plan", turns == 0 ? new int[]{cx, cz, G, gate, minY} : new int[]{cx, cz, G, gate, minY, turns});
        t.putLong("seed", seed);
    }

    static SPlan load(CompoundTag t) {
        int[] p = t.getIntArray("plan").orElse(new int[5]);
        return new SPlan(p[0], p[1], p[2], p[3], p[4], p.length > 5 ? p[5] : 0, t.getLongOr("seed", 0L));
    }

    /** Names this Ironspire in saved data and on its keys. */
    String id() {
        return cx + "_" + cz;
    }

    long key() {
        return ((long) cx << 32 ^ cz & 0xFFFFFFFFL) * 31 + G * 4L + gate + turns * 7919L + seed * 1_000_003L;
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

    boolean old() {
        return turns == 0;
    }

    /** The fortress as 3.27 built it. */
    SPlanV1 v1() {
        return new SPlanV1(cx, cz, G, gate, minY, seed);
    }

    /** How many turns fit between two levels when the ground lies this far below the top of the world; 0 when not even a low tower fits. */
    static int turns(int room) {
        for (int t = 3; t > 1; t--) if (top(t) + 8 <= room) return t;
        return 0;
    }

    private static int top(int turns) {
        return Math.round(SShell.FULL * (HALL + LEVELS * TURN * turns) / (float) SShell.PLATFORM);
    }

    /** Height of the tips of the blades. */
    int top() {
        return old() ? SPlanV1.TOP : top(turns);
    }

    /** The platform between the blades. */
    int platform() {
        return floor(LEVELS);
    }

    /** Floor of a level of the tower. */
    int floor(int level) {
        return old() ? SPlanV1.floor(level) : HALL + TURN * turns * level;
    }

    /** The level of the tower somebody at this height is on; {@link #LEVELS} on the platform, -1 below the hall. */
    int level(int y) {
        return old() ? SPlanV1.level(y) : Math.min(LEVELS, Math.floorDiv(y - 1 - HALL, TURN * turns));
    }

    /** Floor of the caverns, the prison and the treasury. */
    int deep() {
        return old() ? SPlanV1.DEEP : DEEP;
    }

    int bottom() {
        return old() ? SPlanV1.BOTTOM : BOTTOM;
    }

    int ringIn() {
        return old() ? SPlanV1.RING_IN : RING_IN;
    }

    int ringOut() {
        return old() ? SPlanV1.RING_OUT : RING_OUT;
    }

    int reach() {
        return old() ? SPlanV1.REACH : REACH;
    }

    /** Half the width of the tower at its foot, with its ledges. */
    int foot() {
        return old() ? 22 : 66;
    }

    /** Whether a point belongs to the tower, its stairwell or its horns. */
    boolean tower(int u, int y, int v) {
        int w = old() ? 20 : 64;
        return Math.abs(u) <= w && Math.abs(v) <= w && y >= 1 && y <= top();
    }

    boolean reaches(int x0, int z0, int size) {
        int dx = Math.max(0, Math.max(x0 - cx, cx - x0 - size + 1)), dz = Math.max(0, Math.max(z0 - cz, cz - z0 - size + 1));
        return (long) dx * dx + (long) dz * dz <= (long) reach() * reach();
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
