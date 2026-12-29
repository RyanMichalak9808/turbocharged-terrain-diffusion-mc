package com.github.xandergos.terraindiffusionmc.shaft;

import java.util.Arrays;

/**
 * Geometry of one mineshaft tower, shared by its pieces and by the encounter code.
 *
 * <p>The tower is 13x13 around ({@code cx}, {@code cz}); local offsets {@code dx, dz} run -6..6.</p>
 * <ul>
 *   <li>|d| = 6: outer wall.</li>
 *   <li>|d| = 4..5: the 2-wide stairway. It climbs 7 blocks along each side and turns on flat 2x2
 *   corner landings, 28 blocks per full turn. Corner C0 (+x, +z) has a landing at
 *   {@code s0 - 28 j} for every turn {@code j}; going up it continues to C1 (+x, -z), C2 (-x, -z)
 *   and C3 (-x, +z), 7 blocks higher each.</li>
 *   <li>|d| = 3: the inner guardrail ring (one fence above every step and landing edge).</li>
 *   <li>|d| <= 2: the 5x5 hoist void with four iron chains at (+-1, +-1) and a static 3x3 hoist cab
 *   at every guarded landing.</li>
 * </ul>
 * <p>Landings ("floors") are C0 landings: the surface headframe (j = 0), every second turn, the
 * station decks and the bottom. Station decks (Surface Headframe, Upper Caverns, Mid-Crust Shelf,
 * Deep Underlands Floor) open through the wall at C0 onto the rail incline, which runs along +x;
 * other C0 landings that stand in open cavern air get a doorway and balcony too ("exits").</p>
 *
 * @param limit nothing of the mine may be built below this height: an Underkingdom lies there ({@link Integer#MIN_VALUE} if none)
 */
public record ShaftLayout(int cx, int cz, int s0, int jBot, int[] floors, int[] stations, int[] exits, int limit) {
    public static final int CYCLE = 28;
    /** The ladder column beside every outside deck, from the tower centre. */
    public static final int DECK_DX = 8, DECK_DZ = 2;
    public static final int SIDE = 7;
    public static final int RADIUS = 6;
    /** Headframe height above the surface landing (walls, then the sheave beam). */
    public static final int HEAD = 14;

    public ShaftLayout {
        floors = floors.clone();
        stations = stations.clone();
        exits = exits.clone();
        Arrays.sort(floors);
        Arrays.sort(stations);
        Arrays.sort(exits);
    }

    /** Y of the C0 landing of turn {@code j}. */
    public int landingY(int j) {
        return s0 - CYCLE * j;
    }

    public int bottomY() {
        return landingY(jBot);
    }

    /** Lowest block of the tower (foundation under the bottom landing). */
    public int minY() {
        return bottomY() - 1;
    }

    /** Highest block (roof). */
    public int maxY() {
        return s0 + HEAD + 1;
    }

    public int floorCount() {
        return floors.length;
    }

    /** Y of guarded landing {@code f} (index into {@link #floors}). */
    public int floorY(int f) {
        return landingY(floors[f]);
    }

    public boolean isStation(int j) {
        return Arrays.binarySearch(stations, j) >= 0;
    }

    /** C0 landings that open onto a cavern (a doorway and a balcony), besides the stations. */
    public boolean isExit(int j) {
        return Arrays.binarySearch(exits, j) >= 0;
    }

    /** Whether the C0 landing of turn j has a doorway through the wall (surface, station or cavern exit). */
    public boolean hasDoor(int j) {
        return j == 0 || isStation(j) || isExit(j);
    }

    public boolean isFloor(int j) {
        return Arrays.binarySearch(floors, j) >= 0;
    }

    /** Index of the floor whose landing is at {@code y}, or -1. */
    public int floorAtY(int y) {
        if (Math.floorMod(y - s0, CYCLE) != 0) return -1;
        int j = (s0 - y) / CYCLE;
        return Arrays.binarySearch(floors, j) >= 0 ? Arrays.binarySearch(floors, j) : -1;
    }

    /** The floor a player standing at block Y {@code feetY} is on (within 3 blocks above it), or -1. */
    public int floorForFeet(int feetY) {
        for (int f = 0; f < floors.length; f++) {
            int y = floorY(f);
            if (feetY >= y + 1 && feetY <= y + 3) return f;
        }
        return -1;
    }

    public boolean inFootprint(int x, int z) {
        return Math.abs(x - cx) <= RADIUS && Math.abs(z - cz) <= RADIUS;
    }

    /** Bell position of floor {@code f}: on the landing deck, local (3, 1). */
    public int bellX() {
        return cx + 3;
    }

    public int bellZ() {
        return cz + 1;
    }

    /** Short stable id for tags and saved state. */
    public String id() {
        return Math.floorDiv(cx, 16) + "_" + Math.floorDiv(cz, 16);
    }

    // ------------------------------------------------------------------------------------------
    // Stair geometry

    /** Corner landing offsets ({@code floorMod(y - s0, 28)}) for C0..C3. */
    static final int[] CORNER_OFFSET = {0, 7, 14, 21};
    /** Corner signs (x, z) for C0..C3. */
    static final int[][] CORNER_SIGN = {{1, 1}, {1, -1}, {-1, -1}, {-1, 1}};

    /** Which corner landing a cell belongs to (|dx|,|dz| both 4..5), or -1. */
    static int corner(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        if (ax < 4 || ax > 5 || az < 4 || az > 5) return -1;
        for (int c = 0; c < 4; c++) {
            if (Integer.signum(dx) == CORNER_SIGN[c][0] && Integer.signum(dz) == CORNER_SIGN[c][1]) return c;
        }
        return -1;
    }

    /**
     * Side of the stairway a cell lies on (side s climbs from corner s to corner s+1) and its step
     * index k (0..6) along that side, or null. {@code ring} is the ring radius of the cell (3 for
     * the guardrail line next to the stairs, 4..5 for the stairs themselves).
     */
    static int[] side(int dx, int dz, boolean guardrail) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        if (guardrail) {
            if (Math.max(ax, az) != 3) return null;
            // Ring cell next to the stairs: (3, 3-k), (3-k, -3), (-3, -3+k), (-3+k, 3).
            if (dx == 3 && dz >= -3 && dz <= 3) return new int[]{0, 3 - dz};
            if (dz == -3 && dx >= -3 && dx <= 3) return new int[]{1, 3 - dx};
            if (dx == -3 && dz >= -3 && dz <= 3) return new int[]{2, dz + 3};
            if (dz == 3 && dx >= -3 && dx <= 3) return new int[]{3, dx + 3};
            return null;
        }
        if (ax >= 4 && ax <= 5 && az <= 3) return dx > 0 ? new int[]{0, 3 - dz} : new int[]{2, dz + 3};
        if (az >= 4 && az <= 5 && ax <= 3) return dz < 0 ? new int[]{1, 3 - dx} : new int[]{3, dx + 3};
        return null;
    }

    /** Extra guardrail ring cells that belong to two sides (ring corners): the other side's k. */
    static int[] secondSide(int dx, int dz) {
        if (dx == 3 && dz == 3) return new int[]{3, 6};
        if (dx == 3 && dz == -3) return new int[]{1, 0};
        if (dx == -3 && dz == -3) return new int[]{2, 0};
        if (dx == -3 && dz == 3) return new int[]{3, 0};
        return null;
    }

    /** {@code floorMod(y - s0, 28)} of step k on side s. */
    static int stepResidue(int side, int k) {
        return Math.floorMod(CORNER_OFFSET[side] + 1 + k, CYCLE);
    }

    /** Whether the step of side s at height {@code stepY} exists (its run lies between the bottom and top landings). */
    boolean stepExists(int side, int k, int stepY) {
        int start = stepY - 1 - k; // landing the run climbs from
        return start >= bottomY() && start + SIDE <= s0;
    }

    /** Whether a corner landing at {@code y} exists. */
    boolean landingExists(int y) {
        return y >= bottomY() && y <= s0;
    }
}
